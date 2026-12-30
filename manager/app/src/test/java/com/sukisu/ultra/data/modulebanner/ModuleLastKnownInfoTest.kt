package com.sukisu.ultra.data.modulebanner

import com.sukisu.ultra.data.model.Module
import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleLastKnownInfoTest {

    @Test
    fun blankPropRestoresLastKnownValues() {
        val stored = LastKnownModuleInfo(
            name = "Real Name",
            version = "1.2.3",
            author = "Someone",
            description = "Does things",
        )
        val blanked = module(name = "", version = "Unknown", author = "Unknown", description = "")

        val restored = stored.mergedWith(blanked).restore(blanked)

        assertEquals("Real Name", restored.name)
        assertEquals("1.2.3", restored.version)
        assertEquals("Someone", restored.author)
        assertEquals("Does things", restored.description)
    }

    @Test
    fun blankListingNeverOverwritesStoredValues() {
        val stored = LastKnownModuleInfo(name = "Real Name", version = "1.2.3")
        val blanked = module(name = "  ", version = "", author = "Unknown", description = "")

        assertEquals(stored, stored.mergedWith(blanked))
    }

    @Test
    fun freshValuesWinAndUpdateTheStore() {
        val stored = LastKnownModuleInfo(name = "Old Name", version = "1.0", author = "Old")
        val updated = module(name = "New Name", version = "2.0", author = "Unknown", description = "")

        val merged = stored.mergedWith(updated)
        val restored = merged.restore(updated)

        assertEquals("New Name", merged.name)
        assertEquals("2.0", merged.version)
        // Author went Unknown in the new prop: keep the last known one.
        assertEquals("Old", merged.author)
        assertEquals("New Name", restored.name)
        assertEquals("Old", restored.author)
    }

    @Test
    fun neverSeenBlankModuleStaysBlank() {
        val blanked = module(name = "", version = "Unknown", author = "Unknown", description = "")

        val restored = LastKnownModuleInfo.Empty.mergedWith(blanked).restore(blanked)

        assertEquals("", restored.name)
        assertEquals("Unknown", restored.version)
        assertEquals("Unknown", restored.author)
    }

    private fun module(
        name: String,
        version: String,
        author: String,
        description: String,
    ) = Module(
        id = "some_module",
        name = name,
        author = author,
        version = version,
        versionCode = 1,
        description = description,
        enabled = true,
        update = false,
        remove = false,
        updateJson = "",
        hasWebUi = false,
        hasActionScript = false,
        metamodule = false,
        actionIconPath = null,
        webUiIconPath = null,
    )
}
