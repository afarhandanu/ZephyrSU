# Installation

ZephyrSU has two parts: the manager app and the kernel side. Both must be present, and the kernel driver must recognize the manager (package `com.kucingbalap1644.zephyrsu`).

## 1. Install the manager

Download the APK from this repository:

- [Latest release](https://github.com/afarhandanu/ZephyrSU/releases/latest) — universal APK
- [`manager-ci`](https://github.com/afarhandanu/ZephyrSU/releases/tag/manager-ci) — rolling CI builds, one APK per ABI; the in-app updater follows this

## 2. Provide the kernel side

| Device | Method |
|--------|--------|
| GKI (kernel 5.10+) | LKM mode: let the manager patch your boot image with the module for your device's KMI. Alternatively flash a kernel with the `main` driver integrated. |
| Non-GKI / older kernel | Build your own kernel with the `builtin` branch integrated. Manual hooks must be patched into the kernel source; see [how-to-integrate.md](how-to-integrate.md). |

This repository does not provide prebuilt kernels. Kernels built by third parties for other KernelSU forks will generally not recognize the ZephyrSU manager.

> [!WARNING]
> Flashing boot images and custom kernels can brick a device. Keep a known-good boot image and a way to restore it (fastboot / recovery) before you start.
