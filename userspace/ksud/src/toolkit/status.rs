use super::bench;
use crate::defs::{ADB_DIR, DISABLE_FILE_NAME, MODULE_DIR, REMOVE_FILE_NAME};
use crate::extension_id::ExtensionId;
use crate::feature_id::FeatureId;
use crate::{ksu_uapi, ksucalls};
use anyhow::{Context, Result, ensure};
use serde::Serialize;
use std::fs;
use std::io::Read;
use std::path::Path;
use std::process::{Command, Stdio};
use std::thread;
use std::time::{Duration, Instant};

/// `zygiskd status` asks a daemon; a daemon that does not answer must not hang the status call.
const ZYGISKD_TIMEOUT: Duration = Duration::from_secs(2);

/// KSU_GET_INFO_FLAG_LKM | KSU_GET_INFO_FLAG_LATE_LOAD | KSU_GET_INFO_FLAG_PR_BUILD,
/// same value as KSU_VERSION_SPOOF_FLAGS_EDITABLE in uapi/extension.h.
const EDITABLE_FLAGS: u32 = ksu_uapi::KSU_GET_INFO_FLAG_LKM
    | ksu_uapi::KSU_GET_INFO_FLAG_LATE_LOAD
    | ksu_uapi::KSU_GET_INFO_FLAG_PR_BUILD;

#[derive(Serialize)]
pub(super) struct Status {
    kernel: Kernel,
    flags: Flags,
    umount: Umount,
    /// True when feature values left by an interrupted benchmark were put back.
    bench_recovered: bool,
    /// True while a benchmark holds sulog, adb_root and su_compat at temporary values.
    bench_running: bool,
}

#[derive(Serialize)]
struct Kernel {
    version: u32,
    /// Flags as root sees them, i.e. never overridden.
    flags: u32,
    uapi: u32,
}

#[derive(Serialize)]
struct Flags {
    /// Whether the running kernel has the flag override ops.
    supported: bool,
    mask: u32,
    value: u32,
    editable: u32,
}

#[derive(Serialize)]
struct Umount {
    #[serde(rename = "kernel_umount")]
    enabled: bool,
    kernel_umount_supported: bool,
    provider: &'static str,
}

fn flags_cmd(op: u32, value: u32, mask: u32) -> Result<ksu_uapi::ksu_version_spoof_cmd> {
    let mut cmd = ksu_uapi::ksu_version_spoof_cmd {
        op,
        mask: 0,
        working_version: value,
        uapi_version: mask,
        full_version: [0; 255],
        default_working_version: 0,
        default_uapi_version: 0,
        default_full_version: [0; 255],
    };
    // SAFETY: cmd uses the generated extension UAPI layout and stays alive for the call.
    unsafe { ksucalls::extension_io(ExtensionId::VersionSpoof as u32, &raw mut cmd) }?;
    Ok(cmd)
}

fn flags() -> Flags {
    let current = flags_cmd(ksu_uapi::KSU_VERSION_SPOOF_IO_GET_FLAGS, 0, 0);
    Flags {
        supported: current.is_ok(),
        mask: current.as_ref().map_or(0, |cmd| cmd.uapi_version),
        value: current.as_ref().map_or(0, |cmd| cmd.working_version),
        editable: EDITABLE_FLAGS,
    }
}

pub(super) fn set_flags(value: u32) -> Result<()> {
    let editable = EDITABLE_FLAGS;
    ensure!(
        value & !editable == 0,
        "only the LKM, late load and PR build flags can be overridden"
    );
    flags_cmd(ksu_uapi::KSU_VERSION_SPOOF_IO_SET_FLAGS, value, editable)
        .context("flag override unavailable on this kernel")?;
    Ok(())
}

pub(super) fn reset_flags() -> Result<()> {
    flags_cmd(ksu_uapi::KSU_VERSION_SPOOF_IO_RESET_FLAGS, 0, 0)
        .context("flag override unavailable on this kernel")?;
    Ok(())
}

fn module_enabled(path: &Path) -> bool {
    path.join("module.prop").exists()
        && !path.join(DISABLE_FILE_NAME).exists()
        && !path.join(REMOVE_FILE_NAME).exists()
}

fn zygisknext_enforces() -> bool {
    module_enabled(&Path::new(MODULE_DIR).join("zygisksu"))
        && Path::new(ADB_DIR)
            .join("zygisksu/denylist_enforce")
            .exists()
}

fn zygisknext_status(module: &Path) -> Option<bool> {
    let mut child = Command::new(module.join("bin/zygiskd"))
        .arg("status")
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::null())
        .spawn()
        .ok()?;
    let deadline = Instant::now() + ZYGISKD_TIMEOUT;
    let status = loop {
        match child.try_wait() {
            Ok(Some(status)) => break status,
            Ok(None) if Instant::now() < deadline => thread::sleep(Duration::from_millis(20)),
            _ => {
                let _ = child.kill();
                let _ = child.wait();
                return None;
            }
        }
    };
    if !status.success() {
        return None;
    }
    let mut stdout = Vec::new();
    child.stdout.take()?.read_to_end(&mut stdout).ok()?;
    String::from_utf8_lossy(&stdout).lines().find_map(|line| {
        let (_, value) = line.split_once("enforce_denylist")?;
        let n = value
            .split(|c: char| !c.is_ascii_digit())
            .find(|s| !s.is_empty())?
            .parse::<u32>()
            .ok()?;
        Some(n != 0)
    })
}

/// Which Zygisk implementation is likely handling the module umount.
fn umount_provider() -> &'static str {
    let Ok(modules) = fs::read_dir(MODULE_DIR) else {
        return "none";
    };
    let mut neo = false;
    let mut re = false;
    for module in modules.flatten() {
        let path = module.path();
        if !module_enabled(&path) {
            continue;
        }
        let name = module.file_name().to_string_lossy().to_ascii_lowercase();
        let mut next = name == "zygisksu" || name.contains("zygisknext");
        neo |= name.contains("neozygisk");
        re |= name.contains("rezygisk");
        if let Ok(props) = fs::read_to_string(path.join("module.prop")) {
            for line in props
                .lines()
                .filter(|line| line.starts_with("id=") || line.starts_with("name="))
            {
                let line = line.to_ascii_lowercase();
                next |= line.contains("zygisk next") || line.contains("zygisknext");
                neo |= line.contains("neozygisk");
                re |= line.contains("rezygisk");
            }
        }
        if next && zygisknext_status(&path).unwrap_or_else(zygisknext_enforces) {
            return "zygisknext";
        }
    }
    if neo {
        "neozygisk"
    } else if re {
        "rezygisk"
    } else {
        "none"
    }
}

pub(super) fn status() -> Status {
    let bench_recovered = match bench::recover() {
        Ok(recovered) => recovered,
        Err(err) => {
            log::warn!("toolkit: benchmark recovery failed: {err:#}");
            false
        }
    };
    let info = ksucalls::get_info();
    let kernel_umount = ksucalls::get_feature(FeatureId::KernelUmount as u32);
    Status {
        kernel: Kernel {
            version: info.version,
            flags: info.flags,
            uapi: info.uapi_version,
        },
        flags: flags(),
        umount: Umount {
            enabled: kernel_umount.as_ref().is_ok_and(|state| state.value != 0),
            kernel_umount_supported: kernel_umount.as_ref().is_ok_and(|state| state.supported),
            provider: umount_provider(),
        },
        bench_recovered,
        bench_running: bench::running(),
    }
}
