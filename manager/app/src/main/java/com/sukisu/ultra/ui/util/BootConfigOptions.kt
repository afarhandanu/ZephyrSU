package com.sukisu.ultra.ui.util

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Kernel features ksud can lock at boot via `boot-patch --force-feature`.
 * [cliName] must match `parse_feature_id` in userspace/ksud/src/feature_id.rs;
 * note ZephyrSU's mount filter is `mount_hide` (FinaSU calls its equivalent
 * `mount_view_filter`, which ZephyrSU's ksud would reject).
 */
internal enum class BootConfigFeature(val cliName: String) {
    SuCompat("su_compat"),
    KernelUmount("kernel_umount"),
    Sulog("sulog"),
    AdbRoot("adb_root"),
    SelinuxHide("selinux_hide"),
    AvcSpoof("avc_spoof"),
    ShellSuAdbOnly("shell_su_adb_only"),
    UtsView("uts_view"),
    MountHide("mount_hide"),
}

private val bootConfigFeatureNames = BootConfigFeature.entries.mapTo(hashSetOf()) { it.cliName }

/**
 * Boot-patch options that only rewrite the ramdisk `ksu_config`, ported from
 * FinaSU 385da21ce (the block-modules / allow-shell / adbd / backup options
 * already existed here). ksud applies these as the full state of each entry:
 * omitting a flag on a later patch removes the entry again, so re-patching
 * with the defaults clears a previously locked configuration.
 */
@Parcelize
data class BootConfigOptions(
    /** `--no-install`: keep the existing kernel/init/module, only update config. */
    val noInstall: Boolean = false,
    /** `--no-preinit`: skip module preinit actions at boot. */
    val noPreinit: Boolean = false,
    /** `--no-custom-rc`: skip module-provided init.rc files at boot. */
    val noCustomRc: Boolean = false,
    /** `--force-feature name=0|1` entries, at most one per feature. */
    val forcedFeatures: List<String> = emptyList(),
) : Parcelable {

    /** CLI flags for ksud, or null if [forcedFeatures] holds an invalid entry. */
    fun commandOptions(): String? = buildString {
        if (noInstall) append(" --no-install")
        if (noPreinit) append(" --no-preinit")
        if (noCustomRc) append(" --no-custom-rc")
        val seen = hashSetOf<String>()
        for (entry in forcedFeatures) {
            val name = entry.substringBefore('=')
            val value = entry.substringAfter('=', "")
            if (name !in bootConfigFeatureNames || (value != "0" && value != "1") || !seen.add(name)) {
                return null
            }
            append(" --force-feature ").append(entry)
        }
    }

    /** The forced value for [feature]: 1, 0, or null when unlocked. */
    internal fun forcedValue(feature: BootConfigFeature): Int? = when {
        "${feature.cliName}=1" in forcedFeatures -> 1
        "${feature.cliName}=0" in forcedFeatures -> 0
        else -> null
    }

    /** Copy with [feature] forced to [value] (1/0), or unlocked when null. */
    internal fun withForcedFeature(feature: BootConfigFeature, value: Int?): BootConfigOptions {
        val others = forcedFeatures.filterNot { it.substringBefore('=') == feature.cliName }
        return copy(forcedFeatures = if (value == null) others else others + "${feature.cliName}=$value")
    }
}
