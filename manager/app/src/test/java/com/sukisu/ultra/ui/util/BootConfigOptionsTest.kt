package com.sukisu.ultra.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BootConfigOptionsTest {
    @Test
    fun emptyOptionsProduceNoFlags() {
        assertEquals("", BootConfigOptions().commandOptions())
        assertEquals("", bootPatchFlags(false, false, false, "", BootConfigOptions()))
    }

    @Test
    fun individualOptionsProduceTheirFlags() {
        assertEquals(" --no-install", BootConfigOptions(noInstall = true).commandOptions())
        assertEquals(" --no-preinit", BootConfigOptions(noPreinit = true).commandOptions())
        assertEquals(" --no-custom-rc", BootConfigOptions(noCustomRc = true).commandOptions())
        assertEquals(" --allow-shell", bootPatchFlags(true, false, false, "", BootConfigOptions()))
        assertEquals(" --enable-adbd", bootPatchFlags(false, true, false, "", BootConfigOptions()))
        assertEquals(" --backup", bootPatchFlags(false, false, true, "", BootConfigOptions()))
    }

    @Test
    fun configOnlySuppressesStockBackup() {
        val options = BootConfigOptions(
            noPreinit = true,
            noCustomRc = true,
            forcedFeatures = listOf("sulog=1", "kernel_umount=0"),
        )
        assertEquals(
            " --allow-shell --enable-adbd --backup --block-module vr,mkp" +
                " --no-preinit --no-custom-rc --force-feature sulog=1 --force-feature kernel_umount=0",
            bootPatchFlags(true, true, true, "vr,mkp", options),
        )
        assertEquals(
            " --allow-shell --enable-adbd --block-module vr,mkp" +
                " --no-install --no-preinit --no-custom-rc" +
                " --force-feature sulog=1 --force-feature kernel_umount=0",
            bootPatchFlags(true, true, true, "vr,mkp", options.copy(noInstall = true)),
        )
    }

    @Test
    fun validatesForceFeatureNamesAndValues() {
        // ZephyrSU ksud feature names (userspace/ksud/src/feature_id.rs);
        // FinaSU's mount_view_filter is mount_hide here.
        for (name in listOf(
            "su_compat", "kernel_umount", "sulog", "adb_root", "selinux_hide",
            "avc_spoof", "shell_su_adb_only", "uts_view", "mount_hide",
        )) {
            for (value in listOf(0, 1)) {
                val entry = "$name=$value"
                assertEquals(
                    " --force-feature $entry",
                    BootConfigOptions(forcedFeatures = listOf(entry)).commandOptions(),
                )
            }
        }
        for (invalid in listOf(
            "sulog", "sulog=2", "sulog=01", "sulog=0=1", "sulog=1 ", "SULOG=0",
            "2=1", "unknown=0", "mount_view_filter=1",
        )) {
            assertNull(invalid, BootConfigOptions(forcedFeatures = listOf(invalid)).commandOptions())
        }
        val duplicate = BootConfigOptions(forcedFeatures = listOf("sulog=1", "sulog=0"))
        assertNull(duplicate.commandOptions())
        assertNull(bootPatchFlags(false, false, false, "", duplicate))
    }

    @Test
    fun withForcedFeatureReplacesAndUnlocks() {
        val locked = BootConfigOptions().withForcedFeature(BootConfigFeature.Sulog, 0)
        assertEquals(listOf("sulog=0"), locked.forcedFeatures)
        assertEquals(0, locked.forcedValue(BootConfigFeature.Sulog))
        assertNull(locked.forcedValue(BootConfigFeature.AdbRoot))

        val relocked = locked.withForcedFeature(BootConfigFeature.Sulog, 1)
        assertEquals(listOf("sulog=1"), relocked.forcedFeatures)

        val unlocked = relocked.withForcedFeature(BootConfigFeature.Sulog, null)
        assertEquals(emptyList<String>(), unlocked.forcedFeatures)
        assertNull(unlocked.forcedValue(BootConfigFeature.Sulog))
    }
}
