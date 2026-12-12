package com.sukisu.ultra.ui.component.modulepreflash

import androidx.compose.runtime.Composable
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.ModulePreflashResult

@Composable
fun ModulePreflashDialog(
    show: Boolean,
    results: List<ModulePreflashResult>,
    isInspecting: Boolean,
    hasError: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    val content: @Composable () -> Unit = {
        ModulePreflashDialogMaterial(
            show = true,
            results = results,
            isInspecting = isInspecting,
            hasError = hasError,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
        )
    }
    when (LocalUiMode.current) {
        UiMode.Material -> content()
        UiMode.Miuix -> MiuixSkinMaterialTheme { content() }
    }
}
