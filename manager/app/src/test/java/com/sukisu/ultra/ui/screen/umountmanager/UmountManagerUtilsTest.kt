package com.sukisu.ultra.ui.screen.umountmanager

import org.junit.Assert.assertEquals
import org.junit.Test

class UmountManagerUtilsTest {

    @Test
    fun parseUmountPathsDropsDuplicatePaths() {
        val output = """
            header
            header
            /data/adb 0
            /system 2
            /data/adb 2
        """.trimIndent()

        assertEquals(
            listOf(
                UmountPathEntry("/data/adb", 0),
                UmountPathEntry("/system", 2),
            ),
            parseUmountPaths(output),
        )
    }
}
