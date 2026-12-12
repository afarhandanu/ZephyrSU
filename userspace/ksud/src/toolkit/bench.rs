//! sucompat system call overhead benchmark, ported from MidoriSU
//! (midori01/KernelSU, userspace/ksud/src/toolkit/bench.rs).
//!
//! The run turns sulog and adb_root off, toggles su_compat and pins the CPU
//! frequency. The previous values are written to a restore file first, so an
//! interrupted run is repaired by the next `toolkit status` or `toolkit bench`.
//! The file carries the boot id: after a reboot the kernel is back on its
//! persisted values and the file is dropped instead of applied.

use crate::defs::TOOLKIT_DIR;
use crate::{feature_id::FeatureId, ksucalls};
use anyhow::{Context, Result, bail, ensure};
use libc::c_long;
use serde::{Deserialize, Serialize};
use std::ffi::CStr;
use std::fs::{self, File, OpenOptions};
use std::io;
use std::os::fd::AsRawFd;
use std::os::unix::fs::{OpenOptionsExt, PermissionsExt};
use std::path::{Path, PathBuf};
use std::process::Command;
use std::time::{Duration, SystemTime};

const ITERATIONS: u32 = 500_000;
const RESTORE_FILE: &str = "bench.restore";
const BOOT_ID_PATH: &str = "/proc/sys/kernel/random/boot_id";
const FEATURES: [FeatureId; 3] = [FeatureId::Sulog, FeatureId::AdbRoot, FeatureId::SuCompat];

#[derive(Serialize, Deserialize)]
pub(super) struct Sample {
    pub test: usize,
    pub syscall: String,
    pub ns: u64,
    pub tracked: bool,
}

#[derive(Serialize, Deserialize)]
pub(super) struct Round {
    pub sucompat: bool,
    pub total_ns: u64,
    pub results: Vec<Sample>,
}

#[derive(Serialize)]
pub(super) struct Report {
    kernel: String,
    cpu: u32,
    mode: &'static str,
    freq_mhz: Option<u32>,
    iterations: u32,
    seccomp: i32,
    rounds: [Round; 2],
}

struct Frequency {
    path: PathBuf,
    value: String,
    mode: u32,
    applied: bool,
}

impl Frequency {
    fn pin(&mut self, khz: u32) -> Result<u32> {
        self.applied = true;
        fs::set_permissions(&self.path, fs::Permissions::from_mode(self.mode | 0o200))?;
        fs::write(&self.path, format!("{khz}\n"))?;
        fs::set_permissions(&self.path, fs::Permissions::from_mode(0o444))?;
        Ok(fs::read_to_string(&self.path)?.trim().parse::<u32>()? / 1000)
    }

    fn restore(&mut self) -> Result<()> {
        restore_frequency(&self.path, &self.value, self.mode)?;
        self.applied = false;
        Ok(())
    }

    fn saved(&self) -> SavedFrequency {
        SavedFrequency {
            path: self.path.clone(),
            value: self.value.clone(),
            mode: self.mode,
        }
    }
}

fn restore_frequency(path: &Path, value: &str, mode: u32) -> Result<()> {
    let restore_value = fs::set_permissions(path, fs::Permissions::from_mode(mode | 0o200))
        .and_then(|()| fs::write(path, value));
    let restore_mode = fs::set_permissions(path, fs::Permissions::from_mode(mode));
    restore_value
        .and(restore_mode)
        .context("restore CPU frequency and mode")
}

/// `scaling_max_freq` as it was before the benchmark pinned it.
#[derive(Serialize, Deserialize)]
struct SavedFrequency {
    path: PathBuf,
    value: String,
    mode: u32,
}

impl SavedFrequency {
    fn restore(&self) -> Result<()> {
        ensure!(
            self.path.starts_with("/sys/devices/system/cpu")
                && self.path.ends_with("cpufreq/scaling_max_freq"),
            "unexpected cpufreq path {}",
            self.path.display()
        );
        restore_frequency(&self.path, &self.value, self.mode)
    }
}

/// Contents of the restore file, written before the benchmark changes anything.
#[derive(Serialize, Deserialize)]
struct Saved {
    boot_id: String,
    features: [u64; 3],
    #[serde(default)]
    freq: Option<SavedFrequency>,
}

#[derive(Default)]
struct Restore {
    freq: Option<Frequency>,
    features: [Option<u64>; 3],
}

impl Restore {
    fn restore(&mut self) -> Result<()> {
        let mut errors = Vec::new();
        for (id, saved) in FEATURES.into_iter().zip(&mut self.features).rev() {
            if let Some(value) = *saved {
                match ksucalls::set_feature(id as u32, value) {
                    Ok(()) => *saved = None,
                    Err(err) => errors.push(format!("restore {}: {err}", id.name())),
                }
            }
        }
        if let Some(freq) = &mut self.freq
            && freq.applied
            && let Err(err) = freq.restore()
        {
            errors.push(format!("{err:#}"));
        }
        ensure!(errors.is_empty(), "{}", errors.join(", "));
        Ok(())
    }
}

impl Drop for Restore {
    fn drop(&mut self) {
        if let Err(err) = self.restore() {
            log::error!("toolkit bench: {err:#}");
        }
    }
}

fn frequency(cpu: u32, stable: bool) -> Result<Option<(Frequency, u32)>> {
    let dir = PathBuf::from(format!("/sys/devices/system/cpu/cpu{cpu}/cpufreq"));
    let path = dir.join("scaling_max_freq");
    let read = || -> Result<_> {
        let available = fs::read_to_string(dir.join("scaling_available_frequencies"))?;
        let value = fs::read_to_string(&path)?;
        let mode = fs::metadata(&path)?.permissions().mode() & 0o7777;
        Ok((available, value, mode))
    };
    let (available, value, mode) = match read() {
        Err(err)
            if err
                .downcast_ref::<io::Error>()
                .is_some_and(|e| e.kind() == io::ErrorKind::NotFound) =>
        {
            return Ok(None);
        }
        result => result.context("read cpufreq settings")?,
    };
    let mut available = available
        .split_whitespace()
        .map(str::parse::<u32>)
        .collect::<Result<Vec<_>, _>>()?;
    available.sort_unstable();
    let khz = if stable {
        available.first()
    } else {
        available.last()
    };
    Ok(khz.copied().map(|khz| {
        (
            Frequency {
                path,
                value,
                mode,
                applied: false,
            },
            khz,
        )
    }))
}

fn seccomp() -> i32 {
    unsafe { libc::syscall(libc::SYS_prctl, libc::PR_GET_SECCOMP, 0, 0, 0, 0) as i32 }
}

fn wait_child(pid: libc::pid_t) -> io::Result<i32> {
    let mut status = 0;
    loop {
        if unsafe { libc::waitpid(pid, &raw mut status, 0) } == pid {
            return Ok(status);
        }
        let err = io::Error::last_os_error();
        if err.kind() != io::ErrorKind::Interrupted {
            return Err(err);
        }
    }
}

fn probe(syscall: c_long, [first, second, third, fourth, fifth]: [c_long; 5]) -> bool {
    let pid = unsafe { libc::fork() };
    if pid == 0 {
        unsafe {
            libc::signal(libc::SIGSYS, libc::SIG_DFL);
            let ret = libc::syscall(syscall, first, second, third, fourth, fifth);
            let unsupported =
                ret == -1 && io::Error::last_os_error().raw_os_error() == Some(libc::ENOSYS);
            libc::_exit(i32::from(unsupported));
        }
    }
    pid > 0
        && wait_child(pid)
            .is_ok_and(|status| libc::WIFEXITED(status) && libc::WEXITSTATUS(status) == 0)
}

fn highest_allowed_cpu() -> Result<u32> {
    let mut affinity = unsafe { std::mem::zeroed::<libc::cpu_set_t>() };
    if unsafe { libc::sched_getaffinity(0, size_of_val(&affinity), &raw mut affinity) } != 0 {
        return Err(io::Error::last_os_error()).context("read CPU affinity");
    }
    (0..libc::CPU_SETSIZE)
        .rev()
        .find(|&cpu| unsafe { libc::CPU_ISSET(cpu, &affinity) })
        .map(|cpu| cpu as u32)
        .context("no allowed CPUs")
}

fn pin_process(cpu: u32) -> Result<()> {
    ensure!(cpu < libc::CPU_SETSIZE as u32, "invalid CPU {cpu}");
    let mut affinity = unsafe { std::mem::zeroed::<libc::cpu_set_t>() };
    unsafe { libc::CPU_SET(cpu as usize, &mut affinity) };
    if unsafe { libc::sched_setaffinity(0, size_of_val(&affinity), &raw const affinity) } != 0 {
        return Err(io::Error::last_os_error()).with_context(|| format!("pin to CPU {cpu}"));
    }
    if unsafe { libc::setpriority(libc::PRIO_PROCESS, 0, -20) } != 0 {
        return Err(io::Error::last_os_error()).context("set benchmark priority");
    }
    Ok(())
}

fn time_ns() -> Result<u64> {
    let mut time = [0 as c_long; 2];
    if unsafe {
        libc::syscall(
            libc::SYS_clock_gettime,
            libc::CLOCK_MONOTONIC_RAW,
            time.as_mut_ptr(),
        )
    } != 0
    {
        return Err(io::Error::last_os_error()).context("read benchmark clock");
    }
    Ok(time[0] as u64 * 1_000_000_000 + time[1] as u64)
}

fn measure(
    test: usize,
    name: &str,
    syscall: c_long,
    [first, second, third, fourth, fifth]: [c_long; 5],
    tracked: bool,
) -> Result<Sample> {
    let start = time_ns()?;
    for _ in 0..ITERATIONS {
        unsafe { libc::syscall(syscall, first, second, third, fourth, fifth) };
    }
    let ns = (time_ns()? - start) / u64::from(ITERATIONS);
    Ok(Sample {
        test,
        syscall: name.to_owned(),
        ns,
        tracked,
    })
}

fn round(cpu: u32, sucompat: bool) -> Result<Round> {
    let at = c_long::from(libc::AT_FDCWD);
    let devnull = c"/dev/null".as_ptr() as c_long;
    let has_execveat = probe(libc::SYS_execveat, [at, devnull, 0, 0, 0]);
    #[cfg(target_arch = "aarch64")]
    let has_faccessat2 = probe(libc::SYS_faccessat2, [at, devnull, 0, 0, 0]);
    pin_process(cpu)?;
    let mut warm = 0;
    for i in 0..50_000 {
        warm = std::hint::black_box(warm + i);
    }

    #[cfg(target_pointer_width = "32")]
    let stat_syscall = libc::SYS_fstatat64;
    #[cfg(target_arch = "x86_64")]
    let stat_syscall = libc::SYS_newfstatat;
    #[cfg(any(target_arch = "aarch64", target_arch = "riscv64"))]
    let stat_syscall: c_long = 79; // Android libc omits __NR_newfstatat here.
    // Keep enough aligned space for the kernel's stat or stat64 output.
    let mut stat = [0_u64; 32];
    let stat = stat.as_mut_ptr() as c_long;
    let notsu = c"/system/bin/su_".as_ptr();
    let paths = [0, devnull, notsu as c_long, unsafe { notsu.add(3) }
        as c_long];
    let mut results = Vec::new();
    for (test, path) in (1..).zip(paths) {
        results.push(measure(
            test,
            "execve",
            libc::SYS_execve,
            [path, 0, 0, 0, 0],
            true,
        )?);
        if has_execveat {
            results.push(measure(
                test,
                "execveat",
                libc::SYS_execveat,
                [at, path, 0, 0, 0],
                true,
            )?);
        }
        results.push(measure(
            test,
            "newfstatat",
            stat_syscall,
            [at, path, stat, c_long::from(libc::AT_SYMLINK_NOFOLLOW), 0],
            true,
        )?);
        results.push(measure(
            test,
            "faccessat",
            libc::SYS_faccessat,
            [at, path, 0, 0, 0],
            true,
        )?);
        #[cfg(target_arch = "aarch64")]
        if has_faccessat2 {
            results.push(measure(
                test,
                "faccessat2",
                libc::SYS_faccessat2,
                [at, path, 0, 0, 0],
                false,
            )?);
        }
        #[cfg(target_pointer_width = "32")]
        results.push(measure(
            test,
            "access",
            libc::SYS_access,
            [path, 0, 0, 0, 0],
            false,
        )?);
    }
    let total_ns = results
        .iter()
        .filter(|test| test.tracked)
        .map(|test| test.ns)
        .sum();
    Ok(Round {
        sucompat,
        total_ns,
        results,
    })
}

fn toolkit_dir() -> Result<&'static Path> {
    let dir = Path::new(TOOLKIT_DIR);
    fs::create_dir_all(dir).context("create toolkit directory")?;
    fs::set_permissions(dir, fs::Permissions::from_mode(0o700))?;
    Ok(dir)
}

/// Take the benchmark lock. `Ok(None)` means another benchmark holds it.
fn try_lock_bench() -> Result<Option<File>> {
    let file = OpenOptions::new()
        .write(true)
        .create(true)
        .truncate(false)
        .mode(0o600)
        .open(toolkit_dir()?.join("bench.lock"))?;
    if unsafe { libc::flock(file.as_raw_fd(), libc::LOCK_EX | libc::LOCK_NB) } != 0 {
        let err = io::Error::last_os_error();
        if err.kind() == io::ErrorKind::WouldBlock {
            return Ok(None);
        }
        return Err(err).context("lock toolkit benchmark");
    }
    Ok(Some(file))
}

fn restore_path() -> PathBuf {
    Path::new(TOOLKIT_DIR).join(RESTORE_FILE)
}

fn boot_id() -> String {
    fs::read_to_string(BOOT_ID_PATH)
        .unwrap_or_default()
        .trim()
        .to_owned()
}

/// Whether `path` was last written after the kernel booted.
fn written_this_boot(path: &Path) -> bool {
    let Ok(modified) = fs::metadata(path).and_then(|meta| meta.modified()) else {
        return false;
    };
    let mut uptime = unsafe { std::mem::zeroed::<libc::timespec>() };
    if unsafe { libc::clock_gettime(libc::CLOCK_BOOTTIME, &raw mut uptime) } != 0 {
        return false;
    }
    SystemTime::now()
        .checked_sub(Duration::from_secs(uptime.tv_sec as u64))
        .is_some_and(|booted| modified >= booted)
}

/// Read the restore file. `None` when there is none, it cannot be parsed or
/// it was written during an earlier boot.
fn read_saved() -> Option<Saved> {
    let path = restore_path();
    let text = fs::read_to_string(&path).ok()?;
    let current = boot_id();
    if let Ok(saved) = serde_json::from_str::<Saved>(&text) {
        return (saved.boot_id == current).then_some(saved);
    }
    // Files written before the boot id was recorded hold the three feature values only.
    let features = serde_json::from_str::<[u64; 3]>(&text).ok()?;
    written_this_boot(&path).then_some(Saved {
        boot_id: current,
        features,
        freq: None,
    })
}

/// Feature values a running or interrupted benchmark is going to put back.
/// `feature save` persists these instead of the benchmark's temporary values.
#[must_use]
pub fn pending_features() -> Vec<(u32, u64)> {
    read_saved().map_or_else(Vec::new, |saved| {
        FEATURES
            .into_iter()
            .map(|id| id as u32)
            .zip(saved.features)
            .collect()
    })
}

/// Whether a benchmark is running right now.
pub(super) fn running() -> bool {
    matches!(try_lock_bench(), Ok(None))
}

/// Put back feature values and the CPU frequency left behind by a benchmark
/// that was killed. Does nothing while a benchmark is running or when nothing
/// is pending.
pub(super) fn recover() -> Result<bool> {
    let path = restore_path();
    if !path.exists() {
        return Ok(false);
    }
    let Some(_lock) = try_lock_bench()? else {
        return Ok(false);
    };
    recover_locked()
}

fn recover_locked() -> Result<bool> {
    let saved = read_saved();
    // One attempt only: a file that is stale, truncated or cannot be applied
    // must not block every later status read and benchmark.
    let _ = fs::remove_file(restore_path());
    let Some(saved) = saved else {
        return Ok(false);
    };
    let mut errors = Vec::new();
    for (id, value) in FEATURES.into_iter().zip(saved.features).rev() {
        if let Err(err) = ksucalls::set_feature(id as u32, value) {
            errors.push(format!("restore {}: {err}", id.name()));
        }
    }
    if let Some(freq) = &saved.freq
        && let Err(err) = freq.restore()
    {
        errors.push(format!("{err:#}"));
    }
    ensure!(errors.is_empty(), "{}", errors.join(", "));
    Ok(true)
}

fn kernel_release() -> Result<String> {
    let mut uname: libc::utsname = unsafe { std::mem::zeroed() };
    if unsafe { libc::uname(&raw mut uname) } != 0 {
        return Err(io::Error::last_os_error()).context("read uname");
    }
    Ok(unsafe { CStr::from_ptr(uname.release.as_ptr()) }
        .to_string_lossy()
        .into_owned())
}

fn detach_supervisor() -> Result<()> {
    let _ = unsafe { libc::setsid() };
    for signal in [libc::SIGHUP, libc::SIGINT, libc::SIGTERM, libc::SIGPIPE] {
        if unsafe { libc::signal(signal, libc::SIG_IGN) } == libc::SIG_ERR {
            return Err(io::Error::last_os_error()).context("set benchmark signal disposition");
        }
    }
    Ok(())
}

pub(super) fn run_worker(cpu: u32) -> Result<Round> {
    let state = ksucalls::get_feature(FeatureId::SuCompat as u32)?;
    ensure!(state.supported, "su_compat is unavailable");
    round(cpu, state.value != 0)
}

fn run_round(cpu: u32, sucompat: bool) -> Result<Round> {
    let output = Command::new("/proc/self/exe")
        .args(["toolkit", "bench-worker", "--cpu"])
        .arg(cpu.to_string())
        .output()
        .context("start benchmark worker")?;
    ensure!(
        output.status.success(),
        "benchmark worker {}: {}",
        output.status,
        String::from_utf8_lossy(&output.stderr).trim()
    );
    let round: Round =
        serde_json::from_slice(&output.stdout).context("read benchmark worker result")?;
    ensure!(
        round.sucompat == sucompat,
        "su_compat changed during benchmark"
    );
    Ok(round)
}

pub(super) fn run(stable: bool, cpu: Option<u32>) -> Result<Report> {
    let Some(_lock) = try_lock_bench()? else {
        bail!("benchmark already running");
    };
    if let Err(err) = recover_locked() {
        log::warn!("toolkit bench: recovery failed: {err:#}");
    }
    detach_supervisor()?;
    let cpu = match cpu {
        Some(cpu) => cpu,
        None => highest_allowed_cpu()?,
    };
    ensure!(cpu < libc::CPU_SETSIZE as u32, "invalid CPU {cpu}");
    let kernel = kernel_release()?;
    let seccomp = seccomp();
    let states = FEATURES
        .map(|id| ksucalls::get_feature(id as u32).with_context(|| format!("read {}", id.name())));
    let [sulog, adb_root, sucompat] = states;
    let states = [sulog?, adb_root?, sucompat?];
    for (id, state) in FEATURES.into_iter().zip(states) {
        ensure!(
            state.supported && !state.forced,
            "{} cannot be changed",
            id.name()
        );
    }

    let mut restore = Restore::default();
    let result = (|| -> Result<Report> {
        let target = frequency(cpu, stable)?;
        let saved = Saved {
            boot_id: boot_id(),
            features: [states[0].value, states[1].value, states[2].value],
            freq: target.as_ref().map(|(freq, _)| freq.saved()),
        };
        // Written under another name first so a reader never sees half a file.
        let staged = restore_path().with_extension("tmp");
        fs::write(&staged, serde_json::to_string(&saved)?)
            .and_then(|()| fs::rename(&staged, restore_path()))
            .context("write benchmark restore file")?;
        let freq_mhz = if let Some((freq, khz)) = target {
            Some(
                restore
                    .freq
                    .insert(freq)
                    .pin(khz)
                    .context("pin CPU frequency")?,
            )
        } else {
            None
        };
        for ((saved, id), state) in restore.features.iter_mut().zip(FEATURES).zip(states) {
            *saved = Some(state.value);
            ksucalls::set_feature(id as u32, u64::from(id == FeatureId::SuCompat))?;
        }
        let enabled = run_round(cpu, true)?;
        ksucalls::set_feature(FeatureId::SuCompat as u32, 0)?;
        let disabled = run_round(cpu, false)?;
        Ok(Report {
            kernel,
            cpu,
            mode: if stable { "stable" } else { "fast" },
            freq_mhz,
            iterations: ITERATIONS,
            seccomp,
            rounds: [enabled, disabled],
        })
    })();
    let restored = restore.restore();
    if restored.is_ok() {
        let _ = fs::remove_file(restore_path());
    }
    match (result, restored) {
        (Ok(report), Ok(())) => Ok(report),
        (Err(err), Ok(())) | (Ok(_), Err(err)) => Err(err),
        (Err(err), Err(restore)) => bail!("{err:#}, {restore:#}"),
    }
}
