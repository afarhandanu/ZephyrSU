package com.sukisu.ultra.ui.kernelFlash

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.screen.install.InstallMethod

@Composable
fun rememberAnyKernel3State(
    installMethodState: MutableState<InstallMethod?>,
    preselectedKernelUri: String?,
    horizonKernelSummary: String,
    // Null while AB detection (a root-shell probe) is still running. Treating
    // "unknown" as non-AB used to let a zip picked quickly skip slot choice
    // for good and flash the active slot.
    isAbDevice: Boolean?
): AnyKernel3State {
    var showSlotSelectionDialog by rememberSaveable { mutableStateOf(false) }
    // Zip whose slot choice is still pending. It is only committed to
    // installMethodState once a slot is picked (or the device turns out
    // non-AB), so cancelling the dialog aborts the selection and leaves any
    // previous selection untouched — the same cancel semantics on every
    // entry path (picker, preselected zip, reopening to change slot).
    var tempKernelUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    // True when tempKernelUri was already committed without a slot before AB
    // was known (restored/parked selection). Cancelling then clears that
    // selection instead of leaving a slot-less zip Next could flash.
    var tempWasCommitted by rememberSaveable { mutableStateOf(false) }
    var handledPreselectedUri by rememberSaveable { mutableStateOf<String?>(null) }

    fun commit(uri: Uri, slot: String?) {
        installMethodState.value = InstallMethod.HorizonKernel(
            uri = uri,
            slot = slot,
            summary = horizonKernelSummary
        )
        tempKernelUri = null
        tempWasCommitted = false
        showSlotSelectionDialog = false
    }

    val onHorizonKernelSelected: (InstallMethod.HorizonKernel) -> Unit = { method ->
        method.uri?.let { uri ->
            if (method.slot == null && isAbDevice != false) {
                // AB: ask now. Unknown: hold the zip uncommitted; the effect
                // below asks (or commits) as soon as detection lands.
                tempKernelUri = uri
                tempWasCommitted = false
                showSlotSelectionDialog = isAbDevice == true
            } else {
                commit(uri, method.slot)
            }
        }
    }
    val onReopenSlotDialog: (InstallMethod.HorizonKernel) -> Unit = { method ->
        method.uri?.takeIf { isAbDevice == true }?.let { uri ->
            tempKernelUri = uri
            tempWasCommitted = method.slot == null
            showSlotSelectionDialog = true
        }
    }
    val onSlotSelected: (String) -> Unit = { slot ->
        val uri = tempKernelUri ?: (installMethodState.value as? InstallMethod.HorizonKernel)?.uri
        uri?.let { commit(it, slot) }
    }
    val onDismissSlotDialog = {
        if (tempWasCommitted) {
            val current = installMethodState.value as? InstallMethod.HorizonKernel
            if (current?.uri == tempKernelUri && current?.slot == null) {
                installMethodState.value = null
            }
        }
        tempKernelUri = null
        tempWasCommitted = false
        showSlotSelectionDialog = false
    }

    // A zip picked while detection was running: once it lands, show the slot
    // choice on AB devices instead of silently keeping the active slot, or
    // commit straight away on non-AB devices.
    LaunchedEffect(isAbDevice, tempKernelUri, showSlotSelectionDialog) {
        val uri = tempKernelUri
        if (uri != null && !showSlotSelectionDialog && isAbDevice != null) {
            if (isAbDevice) {
                showSlotSelectionDialog = true
            } else {
                commit(uri, null)
            }
        }
    }

    // A selection committed without a slot before AB was known (e.g. parked
    // on the other tab, or restored) must still get its slot choice.
    val committedMethod = installMethodState.value as? InstallMethod.HorizonKernel
    LaunchedEffect(isAbDevice, committedMethod?.uri, committedMethod?.slot, tempKernelUri, showSlotSelectionDialog) {
        if (isAbDevice == true && committedMethod?.uri != null && committedMethod.slot == null &&
            tempKernelUri == null && !showSlotSelectionDialog
        ) {
            tempKernelUri = committedMethod.uri
            tempWasCommitted = true
            showSlotSelectionDialog = true
        }
    }

    LaunchedEffect(preselectedKernelUri, isAbDevice) {
        val uriString = preselectedKernelUri ?: return@LaunchedEffect
        // Wait for detection instead of guessing non-AB, and handle each
        // preselected zip once so cancelling (or picking a slot) is not
        // undone when detection or the summary changes later.
        if (isAbDevice == null || handledPreselectedUri == uriString) return@LaunchedEffect
        handledPreselectedUri = uriString
        runCatching { uriString.toUri() }.getOrNull()?.let { uri ->
            if (isAbDevice) {
                tempKernelUri = uri
                tempWasCommitted = false
                showSlotSelectionDialog = true
            } else {
                commit(uri, null)
            }
        }
    }

    return AnyKernel3State(
        showSlotSelectionDialog = showSlotSelectionDialog,
        onHorizonKernelSelected = onHorizonKernelSelected,
        onSlotSelected = onSlotSelected,
        onDismissSlotDialog = onDismissSlotDialog,
        onReopenSlotDialog = onReopenSlotDialog
    )
}

@Composable
fun KpmPatchSelectionDialog(
    show: Boolean,
    currentOption: KpmPatchOption,
    onDismiss: () -> Unit,
    onOptionSelected: (KpmPatchOption) -> Unit
) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> KpmPatchSelectionDialogMiuix(
            show = show,
            currentOption = currentOption,
            onDismiss = onDismiss,
            onOptionSelected = onOptionSelected
        )
        UiMode.Material -> KpmPatchSelectionDialogMaterial(
            show = show,
            currentOption = currentOption,
            onDismiss = onDismiss,
            onOptionSelected = onOptionSelected
        )
    }
}


