package com.sukisu.ultra.ui.screen.install

import androidx.compose.runtime.Immutable
import com.sukisu.ultra.ui.kernelFlash.KpmPatchOption
import com.sukisu.ultra.ui.util.LkmSelection

internal enum class InstallMode {
    Lkm,
    AnyKernel,
}

@Immutable
internal data class InstallUiState(
    val installMode: InstallMode,
    val installMethod: InstallMethod?,
    val anyKernelAvailable: Boolean,
    val anyKernelZipName: String? = null,
    val lkmSelection: LkmSelection,
    val partitionSelectionIndex: Int,
    val displayPartitions: List<String>,
    val remotePartitionSelectionIndex: Int,
    val remoteDisplayPartitions: List<String>,
    val currentKmi: String,
    val slotSuffix: String,
    val installMethodOptions: List<InstallMethod>,
    val canSelectPartition: Boolean,
    val advancedOptionsShown: Boolean,
    val allowShell: Boolean,
    val enableAdb: Boolean,
    val forceBackup: Boolean,
    val canForceBackup: Boolean,
    val kpmPatchOption: KpmPatchOption,
    val kpmBootExpanded: Boolean,
    val kpmBootUri: android.net.Uri?,
    val canPatchKpm: Boolean,
    val blockModulesEnabled: Boolean,
    val blockModules: String,
    val blockModulesValid: Boolean,
    // Null while AB detection is still running; slot choice must not be
    // skipped just because detection has not landed yet.
    val isAbDevice: Boolean? = null,
    val spoofEnabled: Boolean = false,
    val spoofRelease: String,
    val spoofVersion: String,
) {
    val kpmEnabled: Boolean get() = kpmPatchOption.enabled
    val canInstall: Boolean
        get() = when (val method = installMethod) {
            null -> canPatchKpm && kpmEnabled
            // A method without its payload (no file picked yet, download not
            // probed) would make Next a dead button, or worse, fall through
            // to direct install. Gate on the payload being present.
            is InstallMethod.SelectFile -> blockModulesValid && method.uri != null
            is InstallMethod.HorizonKernel ->
                blockModulesValid && method.uri != null &&
                    // On an AB device (or while that is still unknown) a
                    // kernel zip without a chosen slot must not flash the
                    // active slot by default.
                    (isAbDevice == false || method.slot != null)
            is InstallMethod.DownloadFile ->
                blockModulesValid && method.url != null && method.partition != null
            else -> blockModulesValid
        }
    val canSelectKpmBoot: Boolean
        get() = kpmEnabled && installMethod !is InstallMethod.HorizonKernel
}

@Immutable
internal data class InstallScreenActions(
    val onBack: () -> Unit,
    val onSelectMode: (InstallMode) -> Unit,
    val onDownloadFile: () -> Unit,
    val onSelectMethod: (InstallMethod) -> Unit,
    val onSelectBootImage: (InstallMethod) -> Unit,
    val onUploadLkm: () -> Unit,
    val onClearLkm: () -> Unit,
    val onSelectPartition: (Int) -> Unit,
    val onNext: () -> Unit,
    val onAdvancedOptionsClicked: () -> Unit,
    val onPatchKpmFile: () -> Unit,
    val onKpmOptionChange: (KpmPatchOption) -> Unit,
    val onToggleKpmBoot: () -> Unit,
    val onClearKpmBoot: () -> Unit,
    val onSelectAllowShell: (Boolean) -> Unit,
    val onSelectEnableAdb: (Boolean) -> Unit,
    val onSelectForceBackup: (Boolean) -> Unit,
    val onHorizonKernelSelected: (InstallMethod.HorizonKernel) -> Unit = {},
    val onReopenSlotDialog: (InstallMethod.HorizonKernel) -> Unit = {},
    val onSelectBlockModules: (Boolean) -> Unit,
    val onBlockModulesChange: (String) -> Unit,
    val onSpoofEnabledChange: (Boolean) -> Unit,
    val onSpoofReleaseChange: (String) -> Unit,
    val onSpoofVersionChange: (String) -> Unit,
)
