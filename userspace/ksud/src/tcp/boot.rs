use super::config::{Key, lock, save};
use super::ops::Paths;
use anyhow::Result;
use serde::{Deserialize, Serialize};
use std::time::{Duration, SystemTime, UNIX_EPOCH};

/// The boot re-check runs until the device has been up this long. Some kernels put their own
/// default congestion control back several times during the first ~100 s of uptime.
const GUARD_UNTIL: Duration = Duration::from_secs(180);
const GUARD_INTERVAL: Duration = Duration::from_secs(5);

#[derive(Serialize, Deserialize)]
pub(super) struct BootRecord {
    time: u64,
    applied: usize,
    failed: usize,
    pub errors: Vec<BootErrorItem>,
}

#[derive(Serialize, Deserialize)]
pub(super) struct BootErrorItem {
    item: String,
    error: String,
}

impl BootRecord {
    fn failure(&mut self, item: &str, err: &anyhow::Error) {
        log::warn!("TCP tuning {item}: {err:#}");
        self.failed += 1;
        self.errors.push(BootErrorItem {
            item: item.to_owned(),
            error: format!("{err:#}"),
        });
    }
}

pub(super) fn apply(paths: &Paths, nonblocking: bool) -> Result<()> {
    let _guard = lock(&paths.data, nonblocking)?;
    let mut record = BootRecord {
        time: SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .unwrap_or_default()
            .as_secs(),
        applied: 0,
        failed: 0,
        errors: Vec::new(),
    };
    match (paths.capture_baseline(), paths.config()) {
        (Ok(baseline), Ok(config)) => {
            let module = paths.module_enabled();
            for key in Key::ALL {
                if key == Key::Congestion && module {
                    continue;
                }
                if let Some(value) = config.selected(key) {
                    match paths.apply_key(key, &value, &baseline) {
                        Ok(()) => record.applied += 1,
                        Err(err) => record.failure(key.name(), &err),
                    }
                }
            }
        }
        (Err(err), _) => record.failure("baseline", &err),
        (_, Err(err)) => record.failure("config", &err),
    }
    save(&paths.data, "boot.json", &record)
}

pub fn on_post_fs_data() {
    if crate::utils::is_safe_mode() {
        log::info!("TCP tuning skipped post-fs-data in safe mode");
        return;
    }
    // ZephyrSU: stay inert until something was saved from the TCP tuning page.
    let paths = Paths::device();
    if !paths.data.join("config.json").exists() {
        return;
    }
    if let Err(err) = apply(&paths, true) {
        log::warn!("TCP tuning post-fs-data: {err:#}");
    }
}

fn uptime() -> Option<Duration> {
    let mut ts = unsafe { std::mem::zeroed::<libc::timespec>() };
    if unsafe { libc::clock_gettime(libc::CLOCK_BOOTTIME, &raw mut ts) } != 0 {
        return None;
    }
    u64::try_from(ts.tv_sec).ok().map(Duration::from_secs)
}

/// Starts the boot re-check in a detached process, so boot-completed never waits for it.
pub fn on_boot_completed() {
    use std::os::unix::process::CommandExt;
    use std::process::{Command, Stdio};

    if !Paths::device().data.join("config.json").exists() {
        return;
    }
    match crate::utils::create_daemon(true) {
        Ok(false) => {}
        Ok(true) => {
            let err = Command::new("/proc/self/exe")
                .args(["tcp", "boot-guard"])
                .stdin(Stdio::null())
                .stdout(Stdio::null())
                .stderr(Stdio::null())
                .current_dir("/")
                .exec();
            log::error!("failed to exec TCP tuning boot re-check: {err:#}");
            unsafe {
                libc::_exit(1);
            }
        }
        Err(err) => log::warn!("TCP tuning boot re-check not started: {err:#}"),
    }
}

/// Puts the saved settings back while something else still overwrites them after boot.
/// Reads the saved settings again every round, writes only when a live value differs, and
/// ends once the uptime limit is reached or nothing is selected any more.
pub(super) fn guard(paths: &Paths) {
    if crate::utils::is_safe_mode() {
        return;
    }
    loop {
        if !paths.data.join("config.json").exists() {
            return;
        }
        match paths.pending() {
            None => return,
            Some(true) => {
                if let Err(err) = apply(paths, true) {
                    log::warn!("TCP tuning boot re-check: {err:#}");
                }
            }
            Some(false) => {}
        }
        if uptime().is_none_or(|up| up >= GUARD_UNTIL) {
            return;
        }
        std::thread::sleep(GUARD_INTERVAL);
    }
}
