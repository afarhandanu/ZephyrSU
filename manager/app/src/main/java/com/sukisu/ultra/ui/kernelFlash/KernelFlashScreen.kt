package com.sukisu.ultra.ui.kernelFlash

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.kernelFlash.state.HorizonKernelState
import com.sukisu.ultra.ui.kernelFlash.state.HorizonKernelWorker
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.util.DownloadDestination
import com.sukisu.ultra.ui.util.reboot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

@Composable
fun KernelFlashScreen(
    kernelUri: Uri,
    selectedSlot: String? = null,
    kpmPatchEnabled: Boolean = false,
    kpmUndoPatch: Boolean = false,
    onBackEnabledChange: (Boolean) -> Unit = {}
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var rebootInProgress by remember { mutableStateOf(false) }

    val horizonKernelState = remember(kernelUri, selectedSlot, kpmPatchEnabled, kpmUndoPatch) {
        if (KernelFlashStateHolder.currentState != null &&
            KernelFlashStateHolder.currentUri == kernelUri &&
            KernelFlashStateHolder.currentSlot == selectedSlot &&
            KernelFlashStateHolder.currentKpmPatchEnabled == kpmPatchEnabled &&
            KernelFlashStateHolder.currentKpmUndoPatch == kpmUndoPatch) {
            KernelFlashStateHolder.currentState!!
        } else {
            HorizonKernelState().also {
                KernelFlashStateHolder.currentState = it
                KernelFlashStateHolder.currentUri = kernelUri
                KernelFlashStateHolder.currentSlot = selectedSlot
                KernelFlashStateHolder.currentKpmPatchEnabled = kpmPatchEnabled
                KernelFlashStateHolder.currentKpmUndoPatch = kpmUndoPatch
            }
        }
    }

    val flashState by horizonKernelState.state.collectAsStateWithLifecycle()

    // The worker writes a shared session folder, so leaving mid-flash (swipe,
    // back gesture/button, top-bar back) could let a second flash start over
    // the first. Block every exit until the flash finishes or fails, like
    // the module flash screen. Gating on completed/error (not !isFlashing)
    // also covers the moment before the worker starts.
    val backEnabled = flashState.isCompleted || flashState.error.isNotEmpty()
    SideEffect { onBackEnabledChange(backEnabled) }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = !backEnabled,
        onBackCompleted = {},
    )

    val flashComplete = stringResource(R.string.horizon_flash_complete)

    val logText = remember(flashState.logs, flashState.error, flashState.isCompleted, flashComplete) {
        buildString {
            append(flashState.logs.joinToString("\n"))
            if (flashState.error.isNotEmpty()) {
                append("\n${flashState.error}\n")
            } else if (flashState.isCompleted) {
                append("\n$flashComplete\n")
            }
        }
    }

    LaunchedEffect(horizonKernelState) {
        if (horizonKernelState.tryStartFlashing()) {
            try {
                HorizonKernelWorker(
                    context = context.applicationContext,
                    state = horizonKernelState,
                    uri = kernelUri,
                    slot = selectedSlot,
                    kpmPatchEnabled = kpmPatchEnabled,
                    kpmUndoPatch = kpmUndoPatch
                ).start()
            } catch (e: Exception) {
                horizonKernelState.setError(e.message ?: resources.getString(R.string.horizon_unknown_error))
            }
        }
    }

    val actions = KernelFlashActions(
        onBack = {
            val current = horizonKernelState.state.value
            if (current.isCompleted || current.error.isNotEmpty()) {
                KernelFlashStateHolder.clear()
                navigator.pop()
            }
        },
        onSaveLog = { logContentValue ->
            scope.launch(Dispatchers.IO) {
                val format = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault())
                val date = format.format(Date())
                // Scoped storage (Android 11+) blocks direct java.io.File writes to
                // public Downloads, so the old File.writeText() here always threw
                // EACCES and failed silently with no feedback. Use the app's
                // MediaStore helper instead — the file lands in Downloads with
                // no permission needed.
                val fileName = "ZephyrSU_kernel_flash_log_${date}.log"
                try {
                    val destination = DownloadDestination.create(context, fileName, "text/plain")
                    try {
                        destination.openOutputStream().use { stream ->
                            stream.write(logContentValue.toByteArray(Charsets.UTF_8))
                        }
                        destination.publish()
                    } catch (e: Exception) {
                        destination.delete()
                        throw e
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Log saved to Downloads/$fileName", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Failed to save log: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        },
        onReboot = {
            if (!rebootInProgress) {
                rebootInProgress = true
                scope.launch {
                    withContext(Dispatchers.IO) {
                        reboot()
                    }
                }
            }
        }
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> KernelFlashMiuix(
            state = flashState,
            actions = actions,
            logText = logText,
            kpmPatchEnabled = kpmPatchEnabled,
            kpmUndoPatch = kpmUndoPatch
        )

        UiMode.Material -> KernelFlashMaterial(
            state = flashState,
            actions = actions,
            logText = logText,
            kpmPatchEnabled = kpmPatchEnabled,
            kpmUndoPatch = kpmUndoPatch
        )
    }
}
