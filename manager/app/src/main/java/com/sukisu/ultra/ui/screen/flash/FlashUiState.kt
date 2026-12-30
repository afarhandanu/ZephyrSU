package com.sukisu.ultra.ui.screen.flash

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.sukisu.ultra.ui.util.ModulePreflashResult

@Immutable
data class FlashUiState(
    val text: String,
    val showRebootAction: Boolean,
    val flashingStatus: FlashingStatus,
    val showJailbreakWarning: Boolean,
    @param:StringRes val rebootLabelRes: Int,
    val actionInProgress: Boolean = false,
    val showPreflashDialog: Boolean = false,
    val preflashResults: List<ModulePreflashResult> = emptyList(),
    val isPreflashInspecting: Boolean = false,
    val preflashError: Boolean = false,
    /** When set, the success action opens this module's WebUI instead of Close. */
    val webUiModuleId: String? = null,
)

@Immutable
data class FlashScreenActions(
    val onBack: () -> Unit,
    val onSaveLog: () -> Unit,
    val onReboot: () -> Unit,
    val onClose: () -> Unit = {},
    val onOpenWebUi: () -> Unit = {},
    val onConfirmJailbreakWarning: () -> Unit,
    val onDismissJailbreakWarning: () -> Unit,
    val onConfirmPreflash: () -> Unit = {},
    val onDismissPreflash: () -> Unit = {},
)
