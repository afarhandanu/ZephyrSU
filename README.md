# ZephyrSU — `builtin` branch (non-GKI)

The non-GKI kernel driver of [ZephyrSU](https://github.com/afarhandanu/ZephyrSU). This branch contains only `kernel/` and `uapi/` — no manager app and no `ksud`. The manager and `ksud` come from the [`main`](https://github.com/afarhandanu/ZephyrSU/tree/main) branch and pair with this driver.

Unlike `main` (GKI, kprobes / syscall tracepoint registered at runtime), this branch registers no kprobes. The kernel source must call ZephyrSU's hook entry points directly (manual/inline hooks), which is what makes it work on non-GKI kernels where kprobes are unavailable or unreliable.

Developed and tested against 4.19 kernels: Xiaomi Mi 89x7 ("Aero") builds with SuSFS, and a Poco F4 / sm8250 embed (compile-verified). Other kernels/versions are not guaranteed.

## Identity defaults

- Manager package: `com.kucingbalap1644.zephyrsu` (`KSU_PACKAGE_NAME` in `kernel/Makefile`, still overridable with `?=`).
- The built-in signature table (`kernel/manager/apk_sign.c`) contains only the ZephyrSU manager signature, so only that manager is crowned by default.
- Other managers can still be authorized afterwards through the dynamic manager feature (up to 16 entries, persisted, each signature-verified) from the ZephyrSU manager app.

## UAPI

Kernel UAPI version 7, matching `main`: UID policy snapshot (ioctl 24) and UID policy change events (ioctl 33) included. Existing ioctl numbers are unchanged; the ZephyrSU extension hub stays at ioctl 300.

## Hook checker

A compile-time check (`kernel/tools/hook_check.mk`, adapted from [BakaSU](https://github.com/Baka-SU/BakaSU)) verifies the manual hooks were actually integrated, and fails the build naming the missing file instead of producing a silent no-root or bootlooping kernel:

- Always required: `ksu_handle_execveat` (`fs/exec.c`), `ksu_handle_faccessat` (`fs/open.c`), `ksu_handle_stat` + `ksu_handle_vfs_fstat` (`fs/stat.c`), `ksu_handle_sys_read` (`fs/read_write.c`), `ksu_handle_sys_reboot` (`kernel/reboot.c`)
- `ksu_handle_setresuid` (`kernel/sys.c`) only with `CONFIG_KSU_SUSFS=y`; without SuSFS the LSM hook covers setuid
- Input needs no source hook; the driver registers an `input_handler` internally

Builders that patch hooks in after the Makefile is parsed can opt out with `KSU_SKIP_HOOK_CHECK=1`.

## SuSFS

SuSFS is external: this branch carries the `CONFIG_KSU_SUSFS` options and expects the matching [susfs](https://gitlab.com/simonpunk/susfs4ksu) kernel patch for your kernel version to be applied by your builder. It is not vendored here and not pinned to a version.

## Integrating into a kernel

From the root of your kernel source tree:

```sh
curl -LSs "https://raw.githubusercontent.com/afarhandanu/ZephyrSU/main/kernel/setup.sh" | bash -s builtin
```

The script clones this repository, checks out `builtin`, links `kernel/` into `drivers/kernelsu`, and adds the `drivers/Makefile` / `drivers/Kconfig` entries (`--cleanup` undoes it). Then:

1. Patch the manual hooks listed above into your kernel source (the SuSFS patch inserts several of them).
2. Enable `CONFIG_KSU=y` (this branch is built-in only, not a module). Optional: `CONFIG_KSU_SUSFS=y`, `CONFIG_KPM=y` (64-bit only).
3. Build, flash, and install the manager from the [`main` branch releases](https://github.com/afarhandanu/ZephyrSU/releases).

> [!WARNING]
> A wrong hook or a bad embed can bootloop the device. Keep a known-good boot image and a way to restore it before flashing.

## License

GPL-2.0-only for the `kernel` directory; see [`LICENSE`](LICENSE) and [`kernel/LICENSE`](kernel/LICENSE).
