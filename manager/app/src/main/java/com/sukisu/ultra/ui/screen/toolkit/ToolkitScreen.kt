package com.sukisu.ultra.ui.screen.toolkit

import android.os.Process
import android.system.Os
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import com.sukisu.ultra.Natives
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.IconTile
import com.sukisu.ultra.ui.component.material.SegmentedColumn
import com.sukisu.ultra.ui.component.material.SegmentedListItem
import com.sukisu.ultra.ui.component.material.SegmentedSwitchItem
import com.sukisu.ultra.ui.component.material.TopBarBackButton
import com.sukisu.ultra.ui.component.material.expressiveTopAppBarColors
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.screen.kerneltools.KernelTool
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolPanel
import com.sukisu.ultra.ui.screen.kerneltools.kernelToolSupportingColor
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolTitle
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.ToolkitStatus
import com.sukisu.ultra.ui.viewmodel.ToolkitUiState
import com.sukisu.ultra.ui.viewmodel.ToolkitViewModel

/**
 * KSU Toolkit, laid out like MidoriSU's toolkit page (midori01/KernelSU).
 *
 * Manager switching, KSU version, uname, the umount list and the SU log
 * already exist in ZephyrSU, so those rows open the existing screens.
 * New here: kernel flag overrides, the Zygisk umount-provider hint and the
 * benchmark.
 */
@Composable
fun ToolkitScreen() {
    val model = viewModel<ToolkitViewModel>()
    val state by model.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(model, lifecycleOwner, context) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            model.refresh()
            model.mutationErrors.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        }
    }
    // Material page; the Miuix skin provides no Material theme (see MiuixSkinMaterialTheme).
    when (LocalUiMode.current) {
        UiMode.Material -> ToolkitContent(state, model)
        UiMode.Miuix -> MiuixSkinMaterialTheme { ToolkitContent(state, model) }
    }
}

private enum class KernelFlag(val bit: Int, val label: Int) {
    Lkm(1, R.string.toolkit_lkm),
    Manager(2, R.string.toolkit_flag_manager),
    LateLoad(4, R.string.toolkit_late_load),
    PrBuild(8, R.string.toolkit_pr_build),
    Bundled(16, R.string.toolkit_bundled),
    Preinit(32, R.string.toolkit_preinit),
}

@Composable
private fun flagsSummary(flags: Int): String {
    val hex = "0x" + flags.toString(16)
    val labels = KernelFlag.entries.filter { flags and it.bit != 0 }.map { stringResource(it.label) }
    return if (labels.isEmpty()) hex else stringResource(R.string.toolkit_flags_summary, hex, labels.joinToString(", "))
}

@Composable
private fun ToolkitContent(state: ToolkitUiState, model: ToolkitViewModel) {
    val navigator = LocalNavigator.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val status = state.status
    var showFlags by rememberSaveable { mutableStateOf(false) }

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    KernelToolTitle(KernelTool.Toolkit) { Text(stringResource(R.string.toolkit_title)) }
                },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                scrollBehavior = scrollBehavior,
                colors = expressiveTopAppBarColors(),
            )
        },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 16.dp),
            contentPadding = innerPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                if (state.busy || state.refreshing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                } else {
                    Box(Modifier.padding(top = 12.dp))
                }
            }
            if (status == null && state.error != null) item {
                KernelToolPanel(innerPadding = PaddingValues(16.dp)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.toolkit_error), style = MaterialTheme.typography.titleMedium)
                        Text(
                            state.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = kernelToolSupportingColor(),
                        )
                        TextButton(onClick = { model.refresh() }) { Text(stringResource(R.string.toolkit_retry)) }
                    }
                }
            }
            if (status != null && status.benchRecovered) item {
                KernelToolPanel(innerPadding = PaddingValues(vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.toolkit_bench_recovered),
                        style = MaterialTheme.typography.bodySmall,
                        color = kernelToolSupportingColor(),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            item { ManagerGroup() }
            item { SpoofingGroup(status, onEditFlags = { showFlags = true }) }
            item { UmountGroup(status, enabled = !state.busy && !state.refreshing, model = model) }
            item { DiagnosticsGroup(Modifier.padding(bottom = 16.dp)) }
        }
    }

    if (showFlags && status != null && status.flagsSupported) {
        FlagsDialog(
            status = status,
            onApply = { if (model.setFlags(it)) showFlags = false },
            onReset = { if (model.resetFlags()) showFlags = false },
            onDismiss = { showFlags = false },
        )
    }
}

@Composable
private fun ManagerGroup() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val label = remember(context) { context.applicationInfo.loadLabel(context.packageManager).toString() }
    val appId = Process.myUid() % 100000
    SegmentedColumn(
        title = stringResource(R.string.toolkit_manager),
        content = listOf(
            {
                // The manager the kernel is talking to right now: this app.
                SegmentedListItem(
                    headlineContent = { Text(label) },
                    supportingContent = {
                        Text(stringResource(R.string.toolkit_package_uid, context.packageName, appId))
                    },
                )
            },
            {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.toolkit_switch_manager)) },
                    supportingContent = { Text(stringResource(R.string.toolkit_switch_manager_summary)) },
                    onClick = { navigator.push(Route.DynamicManagers) },
                )
            },
        ),
    )
}

@Composable
private fun SpoofingGroup(status: ToolkitStatus?, onEditFlags: () -> Unit) {
    val navigator = LocalNavigator.current
    val release = remember { runCatching { Os.uname().release }.getOrNull().orEmpty() }
    val unsupported = stringResource(R.string.toolkit_unsupported)
    SegmentedColumn(
        title = stringResource(R.string.toolkit_spoofing),
        content = listOf(
            {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.toolkit_ksu_version)) },
                    supportingContent = {
                        Text(stringResource(R.string.toolkit_ksu_version_summary, Natives.version))
                    },
                    onClick = { navigator.push(Route.VersionSpoof) },
                )
            },
            {
                val summary = when {
                    status == null -> ""
                    !status.flagsSupported ->
                        stringResource(R.string.toolkit_flags_unsupported, flagsSummary(status.realFlags))
                    status.flags != status.realFlags -> stringResource(
                        R.string.toolkit_flags_actual, flagsSummary(status.flags), flagsSummary(status.realFlags),
                    )
                    else -> flagsSummary(status.flags)
                }
                val editable = status != null && status.flagsSupported
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.toolkit_flags)) },
                    supportingContent = { Text(summary) },
                    enabled = editable,
                    onClick = if (editable) onEditFlags else null,
                )
            },
            {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.toolkit_uname)) },
                    supportingContent = { Text(stringResource(R.string.toolkit_uname_summary, release)) },
                    onClick = { navigator.push(Route.UtsView) },
                )
            },
            {
                // Needs the getpriority hook of the KowSU kernel base, which ZephyrSU does not carry.
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.toolkit_fgetpriority)) },
                    supportingContent = { Text(unsupported) },
                    enabled = false,
                )
            },
        ),
    )
}

@Composable
private fun UmountGroup(status: ToolkitStatus?, enabled: Boolean, model: ToolkitViewModel) {
    val navigator = LocalNavigator.current
    val provider = when (status?.provider) {
        "zygisknext" -> stringResource(R.string.toolkit_provider_hint, stringResource(R.string.toolkit_zygisknext))
        "neozygisk" -> stringResource(R.string.toolkit_provider_hint, stringResource(R.string.toolkit_neozygisk))
        "rezygisk" -> stringResource(R.string.toolkit_rezygisk)
        else -> null
    }
    val supported = status?.kernelUmountSupported == true
    // Saving features while a benchmark runs must wait: the benchmark holds some at temporary values.
    val benchRunning = status?.benchRunning == true
    LaunchedEffect(benchRunning) {
        while (benchRunning) {
            delay(5000)
            model.refresh()
        }
    }
    SegmentedColumn(
        title = stringResource(R.string.toolkit_umount),
        content = listOf(
            {
                SegmentedSwitchItem(
                    title = stringResource(R.string.toolkit_kernel_umount),
                    summary = when {
                        status != null && !supported -> stringResource(R.string.toolkit_unsupported)
                        benchRunning -> stringResource(R.string.toolkit_bench_wait)
                        else -> provider
                    },
                    checked = status?.kernelUmount == true,
                    enabled = enabled && supported && !benchRunning,
                    onCheckedChange = { model.setKernelUmount(it) },
                )
            },
            {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.toolkit_umount_list)) },
                    supportingContent = { Text(stringResource(R.string.toolkit_umount_list_summary)) },
                    onClick = { navigator.push(Route.UmountManager) },
                )
            },
        ),
    )
}

@Composable
private fun DiagnosticsGroup(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    SegmentedColumn(
        modifier = modifier,
        title = stringResource(R.string.toolkit_diagnostics),
        content = listOf(
            {
                val title = stringResource(R.string.toolkit_sulog)
                SegmentedListItem(
                    headlineContent = { Text(title) },
                    supportingContent = { Text(stringResource(R.string.toolkit_sulog_summary)) },
                    leadingContent = { IconTile(Icons.AutoMirrored.Outlined.List, title) },
                    onClick = { navigator.push(Route.Sulog) },
                )
            },
            {
                val title = stringResource(R.string.toolkit_bench)
                SegmentedListItem(
                    headlineContent = { Text(title) },
                    supportingContent = { Text(stringResource(R.string.toolkit_bench_summary)) },
                    leadingContent = { IconTile(Icons.Outlined.Speed, title) },
                    onClick = { navigator.push(Route.ToolkitBench) },
                )
            },
        ),
    )
}

@Composable
private fun FlagsDialog(status: ToolkitStatus, onApply: (Int) -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(status.flags and status.flagsEditable) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.toolkit_flags)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SegmentedColumn(
                    content = KernelFlag.entries.filter { status.flagsEditable and it.bit != 0 }.map { flag ->
                        {
                            SegmentedSwitchItem(
                                title = stringResource(flag.label),
                                checked = selected and flag.bit != 0,
                                onCheckedChange = { on ->
                                    selected = if (on) selected or flag.bit else selected and flag.bit.inv()
                                },
                            )
                        }
                    },
                )
                Text(
                    stringResource(R.string.toolkit_flags_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onApply(selected) }) { Text(stringResource(R.string.toolkit_apply)) } },
        dismissButton = {
            TextButton(onClick = onReset) { Text(stringResource(R.string.toolkit_reset)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.toolkit_cancel)) }
        },
    )
}
