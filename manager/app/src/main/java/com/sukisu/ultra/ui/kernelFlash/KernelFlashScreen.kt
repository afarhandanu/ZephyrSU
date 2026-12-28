package com.sukisu.ultra.ui.kernelFlash

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.sukisu.ultra.ui.kernelFlash.state.FlashState
import com.sukisu.ultra.ui.kernelFlash.state.HorizonKernelState
import com.sukisu.ultra.ui.kernelFlash.state.HorizonKernelWorker
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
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
import androidx.lifecycle.viewmodel.compose.viewModel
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

    // Saved-state mirror of the session: if the process died in the
    // background, the restored screen shows the result instead of flashing
    // the kernel again. See KernelFlashViewModel.
    val viewModel = viewModel<KernelFlashViewModel>()
    val fingerprint = "$kernelUri|$selectedSlot|$kpmPatchEnabled|$kpmUndoPatch"

    val horizonKernelState = remember(kernelUri, selectedSlot, kpmPatchEnabled, kpmUndoPatch) {
        if (KernelFlashStateHolder.currentState != null &&
            KernelFlashStateHolder.currentUri == kernelUri &&
            KernelFlashStateHolder.currentSlot == selectedSlot &&
            KernelFlashStateHolder.currentKpmPatchEnabled == kpmPatchEnabled &&
            KernelFlashStateHolder.currentKpmUndoPatch == kpmUndoPatch) {
            KernelFlashStateHolder.currentState!!
        } else {
            HorizonKernelState(viewModel.restoredState(fingerprint) ?: FlashState()).also {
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

    // Mirror the session into saved state as it runs, so a process death in
    // the background restores the result instead of re-flashing.
    LaunchedEffect(fingerprint, flashState) {
        viewModel.persist(fingerprint, flashState)
    }

    // Deliberately leaving (entry gone from the back stack: back gesture,
    // swipe-dismiss, top-bar back) ends the session, so re-entering the same
    // zip flashes again; the top-bar onBack alone used to clear the holder,
    // so a gesture-back left the finished state behind and blocked a
    // deliberate re-flash. Rotation/recreation and being covered keep the
    // entry on the stack. A still-running flash is never cleared: the
    // worker writes a shared session folder.
    DisposableEffect(horizonKernelState, fingerprint) {
        onDispose {
            val route = Route.KernelFlash(kernelUri, selectedSlot, kpmPatchEnabled, kpmUndoPatch)
            val current = horizonKernelState.state.value
            if (navigator.backStack.none { it == route } &&
                (current.isCompleted || current.error.isNotEmpty())
            ) {
                if (KernelFlashStateHolder.currentState === horizonKernelState) {
                    KernelFlashStateHolder.clear()
                }
                viewModel.leave()
            }
        }
    }

    LaunchedEffect(horizonKernelState) {
        if (horizonKernelState.tryStartFlashing()) {
            viewModel.markStarted(fingerprint)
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
                viewModel.leave()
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
