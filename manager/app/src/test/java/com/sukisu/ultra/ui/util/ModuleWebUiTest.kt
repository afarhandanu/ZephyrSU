package com.sukisu.ultra.ui.util

import com.sukisu.ultra.data.model.Module
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModuleWebUiTest {
    private fun module(
        id: String,
        hasWebUi: Boolean = true,
        enabled: Boolean = true,
        remove: Boolean = false,
        update: Boolean = false,
    ) = Module(
        id = id,
        name = id,
        author = "",
        version = "",
        versionCode = 0L,
        description = "",
        enabled = enabled,
        update = update,
        remove = remove,
        updateJson = "",
        hasWebUi = hasWebUi,
        hasActionScript = false,
        metamodule = false,
        actionIconPath = null,
        webUiIconPath = null,
    )

    @Test
    fun picksLastInstalledWebUiModule() {
        val modules = listOf(module("first"), module("second"), module("other"))
        assertEquals(
            "second",
            selectHotInstalledWebUiModuleId(listOf("first", "second"), modules),
        )
    }

    @Test
    fun skipsModulesWithoutLiveWebUi() {
        val modules = listOf(
            module("live"),
            module("no_web", hasWebUi = false),
            module("disabled", enabled = false),
            module("removing", remove = true),
            module("pending_update", update = true),
        )
        assertEquals(
            "live",
            selectHotInstalledWebUiModuleId(
                listOf("live", "no_web", "disabled", "removing", "pending_update"),
                modules,
            ),
        )
    }

    @Test
    fun nullWhenNothingQualifies() {
        assertNull(selectHotInstalledWebUiModuleId(emptyList(), listOf(module("a"))))
        assertNull(selectHotInstalledWebUiModuleId(listOf("missing"), listOf(module("a"))))
        assertNull(
            selectHotInstalledWebUiModuleId(
                listOf("a"),
                listOf(module("a", hasWebUi = false)),
            )
        )
    }
}
