package com.sukisu.ultra.ui.screen.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sukisu.ultra.R
import com.sukisu.ultra.data.repository.isSoftRebootPreferred
import com.sukisu.ultra.ui.component.dialog.rememberConfirmDialog
import com.sukisu.ultra.ui.util.PendingChange
import com.sukisu.ultra.ui.util.reboot

/** Returns a callback that lists the module changes waiting for a reboot and offers to reboot. */
@Composable
fun rememberPendingRebootDialog(changes: List<PendingChange>): () -> Unit {
    val context = LocalContext.current
    val title = stringResource(R.string.pending_reboot_dialog_title)
    val confirm = stringResource(if (isSoftRebootPreferred()) R.string.reboot_soft else R.string.reboot)
    val dismiss = stringResource(android.R.string.cancel)
    val confirmDialog = rememberConfirmDialog(onConfirm = {
        reboot(if (isSoftRebootPreferred()) "soft_reboot" else "")
    })
    return {
        val content = changes.joinToString("\n") {
            "- **${it.name}** · ${context.getString(it.type.labelRes)}"
        }
        confirmDialog.showConfirm(
            title = title,
            content = content,
            markdown = true,
            confirm = confirm,
            dismiss = dismiss,
        )
    }
}
