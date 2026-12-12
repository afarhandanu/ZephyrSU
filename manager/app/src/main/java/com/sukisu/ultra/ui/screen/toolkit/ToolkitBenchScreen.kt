package com.sukisu.ultra.ui.screen.toolkit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Button
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolPanel
import com.sukisu.ultra.ui.screen.kerneltools.kernelToolSupportingColor
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.SegmentedColumn
import com.sukisu.ultra.ui.component.material.SegmentedListItem
import com.sukisu.ultra.ui.component.material.SegmentedRadioItem
import com.sukisu.ultra.ui.component.material.TopBarBackButton
import com.sukisu.ultra.ui.component.material.expressiveTopAppBarColors
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.ToolkitBenchResult
import com.sukisu.ultra.ui.viewmodel.ToolkitBenchUiState
import com.sukisu.ultra.ui.viewmodel.ToolkitViewModel
import java.util.Locale

/** sucompat system call overhead benchmark (ported from MidoriSU's KSU Toolkit). */
@Composable
fun ToolkitBenchScreen() {
    val model = viewModel<ToolkitViewModel>()
    val state by model.benchUiState.collectAsStateWithLifecycle()
    when (LocalUiMode.current) {
        UiMode.Material -> ToolkitBenchContent(state, model)
        UiMode.Miuix -> MiuixSkinMaterialTheme { ToolkitBenchContent(state, model) }
    }
}

@Composable
private fun ToolkitBenchContent(state: ToolkitBenchUiState, model: ToolkitViewModel) {
    val navigator = LocalNavigator.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val result = state.result

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.toolkit_bench)) },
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
                SegmentedColumn(
                    modifier = Modifier.padding(top = 12.dp),
                    title = stringResource(R.string.toolkit_bench_mode),
                    content = listOf(
                        {
                            SegmentedRadioItem(
                                title = stringResource(R.string.toolkit_fast),
                                summary = stringResource(R.string.toolkit_fast_summary),
                                selected = !state.stable,
                                enabled = !state.running,
                                onClick = { model.setBenchMode(false) },
                            )
                        },
                        {
                            SegmentedRadioItem(
                                title = stringResource(R.string.toolkit_stable),
                                summary = stringResource(R.string.toolkit_stable_summary),
                                selected = state.stable,
                                enabled = !state.running,
                                onClick = { model.setBenchMode(true) },
                            )
                        },
                    ),
                )
            }
            item {
                KernelToolPanel(innerPadding = PaddingValues(vertical = 12.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(R.string.toolkit_bench_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = kernelToolSupportingColor(),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Button(onClick = { model.runBench() }, enabled = !state.running) {
                            Text(stringResource(if (state.running) R.string.toolkit_running else R.string.toolkit_run))
                        }
                        if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (state.error != null) {
                            Text(
                                state.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
            if (result != null) {
                item { BenchSummary(result) }
                item { BenchLatency(result, Modifier.padding(bottom = 16.dp)) }
            }
        }
    }
}

private fun formatNs(value: Long) = String.format(Locale.US, "%,d", value)

@Composable
private fun BenchRow(title: String, value: String) {
    SegmentedListItem(
        headlineContent = { Text(title) },
        trailingContent = { Text(value, style = MaterialTheme.typography.bodyMedium) },
    )
}

@Composable
private fun BenchSummary(result: ToolkitBenchResult) {
    val on = result.rounds.firstOrNull { it.sucompat }
    val off = result.rounds.firstOrNull { !it.sucompat }
    val mode = stringResource(if (result.mode == "stable") R.string.toolkit_stable else R.string.toolkit_fast)
    val cpu = stringResource(R.string.toolkit_bench_cpu, result.cpu, mode) +
        (result.freqMhz?.let { " · " + stringResource(R.string.toolkit_mhz, it) } ?: "")
    val rows = buildList<@Composable () -> Unit> {
        add {
            SegmentedListItem(
                headlineContent = { Text(result.kernel) },
                supportingContent = {
                    Text(cpu + "\n" + stringResource(R.string.toolkit_bench_iterations, result.iterations, result.seccomp))
                },
            )
        }
        if (on != null) add {
            BenchRow(stringResource(R.string.toolkit_sucompat_on), stringResource(R.string.toolkit_ns, formatNs(on.totalNs)))
        }
        if (off != null) add {
            BenchRow(stringResource(R.string.toolkit_sucompat_off), stringResource(R.string.toolkit_ns, formatNs(off.totalNs)))
        }
        if (on != null && off != null) {
            val delta = on.totalNs - off.totalNs
            add { BenchRow(stringResource(R.string.toolkit_delta), stringResource(R.string.toolkit_ns, formatNs(delta))) }
            if (off.totalNs > 0) add {
                BenchRow(
                    stringResource(R.string.toolkit_overhead),
                    String.format(Locale.US, "%+.1f%%", delta * 100.0 / off.totalNs),
                )
            }
        }
    }
    SegmentedColumn(title = stringResource(R.string.toolkit_bench_result), content = rows)
}

@Composable
private fun testLabel(test: Int): String = when (test) {
    1 -> stringResource(R.string.toolkit_test_null)
    2 -> stringResource(R.string.toolkit_test_dev_null)
    3 -> stringResource(R.string.toolkit_test_su)
    4 -> stringResource(R.string.toolkit_test_unaligned)
    else -> test.toString()
}

@Composable
private fun BenchLatency(result: ToolkitBenchResult, modifier: Modifier = Modifier) {
    val on = result.rounds.firstOrNull { it.sucompat } ?: return
    val off = result.rounds.firstOrNull { !it.sucompat }
    val rows = on.results.map { sample ->
        val other = off?.results?.firstOrNull { it.test == sample.test && it.syscall == sample.syscall }
        val row: @Composable () -> Unit = {
            SegmentedListItem(
                headlineContent = { Text(sample.syscall + " · " + testLabel(sample.test)) },
                supportingContent = if (sample.tracked) null else {
                    { Text(stringResource(R.string.toolkit_untracked)) }
                },
                trailingContent = {
                    Row {
                        Text(
                            if (other == null) formatNs(sample.ns) else stringResource(
                                R.string.toolkit_latency_row,
                                formatNs(sample.ns),
                                formatNs(other.ns),
                                String.format(Locale.US, "%+d", sample.ns - other.ns),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                },
            )
        }
        row
    }
    SegmentedColumn(modifier = modifier, title = stringResource(R.string.toolkit_latency), content = rows)
}
