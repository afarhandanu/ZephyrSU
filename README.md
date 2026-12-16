# ZephyrSU

<img align="right" src="manager/app/src/main/res/drawable-xxxhdpi/ic_launcher_foreground_windspirit.png" width="180" alt="ZephyrSU Wind Spirit logo">

A kernel-based root solution for Android: kernel driver, `ksud` userspace daemon, and manager app in one repository.

ZephyrSU is a fork in the KernelSU family — [tiann/KernelSU](https://github.com/tiann/KernelSU) → SukiSU (SukiSU-Nova base) → ZephyrSU — maintained independently. On top of that base it combines features adapted from other forks ([FinaSU](https://github.com/LyraVoid/FinaSU), [MidoriSU](https://github.com/midori01/KernelSU), [BakaSU](https://github.com/Baka-SU/BakaSU)) and selected upstream KernelSU fixes, without duplicate implementations of the same feature.

[![Latest release](https://img.shields.io/github/v/release/afarhandanu/ZephyrSU?label=Release&logo=github)](https://github.com/afarhandanu/ZephyrSU/releases/latest)
[![Manager CI](https://img.shields.io/badge/Manager%20CI-rolling%20build-blue?logo=github)](https://github.com/afarhandanu/ZephyrSU/releases/tag/manager-ci)
[![License](https://img.shields.io/github/license/afarhandanu/ZephyrSU?logo=gnu)](LICENSE)

- Manager package: `com.kucingbalap1644.zephyrsu`
- Kernel UAPI: 7 (the manager and `ksud` also accept UAPI 6 kernels)
- Latest release: [v4.4.0](https://github.com/afarhandanu/ZephyrSU/releases/tag/v4.4.0). Newer manager builds are published continuously to the rolling [`manager-ci`](https://github.com/afarhandanu/ZephyrSU/releases/tag/manager-ci) prerelease, which the in-app updater follows.

## Branches

| Branch | What it is |
|--------|------------|
| `main` | GKI driver (kprobes / syscall tracepoint, no kernel source hooks to add), `ksud`, and the manager app. |
| `builtin` | Non-GKI kernel driver only (`kernel/` + `uapi/`, no manager). Manual/inline hooks patched into the kernel source; see that branch's README. |

## Features

Kernel / `ksud`:

- Kernel-based `su` with per-app root profiles and allowlist
- Module system with metamodule support (including NoMount), module pre-flash safety inspection, optional hot install, pending-reboot notice, export of an installed module as a flashable zip
- KPM (KernelPatch module) support with `CONFIG_KPM=y`
- SuSFS management UI (the SuSFS kernel patch itself is external and applied by the kernel builder)
- Dynamic managers: the trusted manager can authorize additional manager apps (up to 16, persisted)
- Kernel hiding / mount hiding, umount paths, SELinux hide, version and CPU spoofing
- Built-in Zygisk, plugin system (Lua plugins run in `ksud`) with a plugin store
- App lock, BootGuard, network isolation, managed `.ko` kernel modules

Manager:

- Material and Miuix interfaces; CircleUI, GridUI, and BentoUI home layouts
- Wallpaper, background music, and sound personalization (Material mode), `.fpt` themes, personalization backup/restore
- Kernel tools: dmesg / kallsyms / kernel config viewers, crash (pstore) analyzer, payload.bin extractor and boot-image analyzer, direct boot-partition flashing, TCP tuning, KSU Toolkit
- Settings search, module store with multiple sources, in-app updater

## Compatibility

- `main` targets Android GKI 2.0 devices (kernel 5.10+), built in or loaded as an LKM.
- Non-GKI devices use the `builtin` branch, integrated into a kernel you build yourself. It is developed and tested against 4.19 kernels (Xiaomi Mi 89x7 "Aero" and Poco F4 / sm8250 embeds).
- Manager APKs are published per ABI (arm64-v8a, armeabi-v7a, x86_64, riscv64) on `manager-ci`; the tagged release APK is universal.

Compatibility beyond the devices actually tested here is not guaranteed; this project has evolved independently from KernelSU and SukiSU.

## Installation

1. Install the manager APK from the [latest release](https://github.com/afarhandanu/ZephyrSU/releases/latest) or the rolling [`manager-ci`](https://github.com/afarhandanu/ZephyrSU/releases/tag/manager-ci) build.
2. Provide the kernel side, one of:
   - GKI: let the manager patch your boot image (LKM mode), or flash a kernel with the `main` driver integrated.
   - Non-GKI: build your kernel with the `builtin` branch integrated (manual hooks required).

See [`docs/guide/installation.md`](docs/guide/installation.md) for the overview and [`docs/guide/how-to-integrate.md`](docs/guide/how-to-integrate.md) for integrating the driver into a kernel tree.

> [!WARNING]
> Flashing boot images and custom kernels can brick a device. Keep a known-good boot image and a way to restore it before you start.

## Integrating into a kernel

From the root of your kernel source tree:

```sh
curl -LSs "https://raw.githubusercontent.com/afarhandanu/ZephyrSU/main/kernel/setup.sh" | bash -s main
```

Use `builtin` instead of `main` for the non-GKI branch. Details, required configs, and the manual-hook list are in [`docs/guide/how-to-integrate.md`](docs/guide/how-to-integrate.md).

## License

- Files in the `kernel` directory are under [GPL-2.0-only](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html).
- Except for the files or directories mentioned here, all other parts are under [GPL-3.0 or later](https://www.gnu.org/licenses/gpl-3.0.html) (see [`LICENSE`](LICENSE)).
- Launcher icon artwork is licensed separately; see [`LICENSE_icon_English`](LICENSE_icon_English) and [`LICENSE_icon_SC`](LICENSE_icon_SC).

## Credit

- [KernelSU](https://github.com/tiann/KernelSU) — upstream
- [SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova) — the base this fork grew from
- [FinaSU](https://github.com/LyraVoid/FinaSU), [MidoriSU](https://github.com/midori01/KernelSU), [BakaSU](https://github.com/Baka-SU/BakaSU), [KOWX712/KernelSU](https://github.com/KOWX712/KernelSU) — features adapted from these forks
- [susfs](https://gitlab.com/simonpunk/susfs4ksu) — root-hiding kernel patches and userspace tooling (external)
- [KernelPatch](https://github.com/bmax121/KernelPatch) — KPM is based on it
- [Magisk](https://github.com/topjohnwu/Magisk) — the original powerful root tool
