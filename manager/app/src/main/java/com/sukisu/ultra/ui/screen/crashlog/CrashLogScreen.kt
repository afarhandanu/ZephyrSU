package com.sukisu.ultra.ui.screen.crashlog

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.ultra.ui.screen.kerneltools.KernelTool
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolPanel
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolTitle
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.TopBarBackButton
import com.sukisu.ultra.ui.component.material.expressiveTopAppBarColors
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.screen.kerneltools.kernelToolSupportingColor
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.CrashLogHelper
import com.sukisu.ultra.ui.util.PanicAnalysis
import com.sukisu.ultra.ui.viewmodel.CrashLogViewModel
import kotlinx.coroutines.launch

// Kernel panic / crash log analyzer ported from MidoriSU (midori01/KernelSU,
// 95c2602). Source discovery (pstore, last_kmsg), the panic analysis, delete,
// clear and export are MidoriSU's; the page itself is written against
// ZephyrSU's Material components.
@Composable
fun CrashLogScreen() {
    // Material page; the Miuix skin provides no Material theme (see MiuixSkinMaterialTheme).
    when (LocalUiMode.current) {
        UiMode.Material -> CrashLogContent()
        UiMode.Miuix -> MiuixSkinMaterialTheme { CrashLogContent() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CrashLogContent() {
    val viewModel = viewModel<CrashLogViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmClearAll by rememberSaveable { mutableStateOf(false) }
    val selected = uiState.selectedSource
    val analysis = uiState.panicAnalysis

    if (confirmDelete && selected != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.crash_delete_confirm, selected.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteSource(selected) {
                        Toast.makeText(context, R.string.crash_delete_success, Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            text = { Text(stringResource(R.string.crash_clear_all_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearAll = false
                    viewModel.clearAll { failed ->
                        val message = when {
                            failed == 0 -> context.getString(R.string.crash_clear_all_success)
                            failed > 0 -> context.getString(R.string.crash_clear_all_partial_failed, failed)
                            else -> context.getString(R.string.crash_clear_all_failed)
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { KernelToolTitle(KernelTool.CrashLog) { Text(stringResource(R.string.crash_analyzer_title)) } },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                actions = {
                    IconButton(onClick = { viewModel.loadSources(selected?.id) }) {
                        Icon(Icons.Outlined.Refresh, stringResource(R.string.crash_reload))
                    }
                    IconButton(
                        enabled = selected?.isDeletable == true,
                        onClick = { confirmDelete = true },
                    ) {
                        Icon(Icons.Outlined.Delete, stringResource(R.string.crash_delete_current))
                    }
                    IconButton(
                        enabled = uiState.availableSources.any { it.isDeletable },
                        onClick = { confirmClearAll = true },
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.crash_clear_all))
                    }
                    IconButton(
                        enabled = selected != null && uiState.filteredLines.isNotEmpty(),
                        onClick = {
                            val uri = CrashLogHelper.exportCrashLogToFile(
                                context, uiState.filteredLines, selected?.name.orEmpty(),
                            )
                            if (uri != null) {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, null))
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Share, stringResource(R.string.crash_share))
                    }
                },
                colors = expressiveTopAppBarColors(),
            )
        },
    ) { innerPadding ->
        KernelToolPanel(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            outerPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 8.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val error = uiState.errorMessage
                when {
                    uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }

                    error != null -> CrashLogMessage(
                        stringResource(R.string.crash_error_title),
                        error,
                    )

                    selected == null -> CrashLogMessage(
                        stringResource(R.string.crash_empty_sources),
                        stringResource(R.string.crash_empty_desc),
                    )

                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                        ) {
                            items(uiState.availableSources) { source ->
                                FilterChip(
                                    selected = source.id == selected.id,
                                    onClick = { viewModel.selectSource(source) },
                                    label = { Text(source.name) },
                                )
                            }
                        }
                        CrashAnalysisCard(
                            analysis = analysis,
                            onJump = {
                                // The crash line index refers to the unfiltered log.
                                viewModel.setSearchQuery("")
                                scope.launch { listState.scrollToItem(analysis.panicLineIndex.coerceAtLeast(0)) }
                            },
                        )
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Outlined.Search, null) },
                            placeholder = { Text(stringResource(R.string.crash_search)) },
                        )
                        Text(
                            text = stringResource(R.string.crash_lines_count, uiState.filteredLines.size) +
                                "  ·  " + stringResource(selected.sourceType.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = kernelToolSupportingColor(),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        val unfiltered = uiState.searchQuery.isBlank()
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            itemsIndexed(uiState.filteredLines) { index, line ->
                                val isCrashLine = unfiltered && analysis.hasPanic && index == analysis.panicLineIndex
                                Text(
                                    text = line,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = if (isCrashLine) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isCrashLine) MaterialTheme.colorScheme.errorContainer else Color.Transparent
                                        )
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = { copyCrashLine(context, line) },
                                        )
                                        .padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrashAnalysisCard(analysis: PanicAnalysis, onJump: () -> Unit) {
    val container = if (analysis.hasPanic) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (analysis.hasPanic) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(
                    if (analysis.hasPanic) R.string.crash_detected_title else R.string.crash_not_detected_title
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            if (!analysis.hasPanic) {
                Text(
                    text = stringResource(R.string.crash_not_detected_desc),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else {
                val details = buildList {
                    analysis.panicType?.let { add(it) }
                    analysis.panicMessage?.let { add(stringResource(R.string.crash_reason, it)) }
                    analysis.faultingInstruction?.let { add(stringResource(R.string.crash_pc, it)) }
                    analysis.returnAddress?.let { add(stringResource(R.string.crash_lr, it)) }
                    analysis.processInfo?.let { add(stringResource(R.string.crash_process, it)) }
                    analysis.taintedFlags?.let { add(stringResource(R.string.crash_taint, it)) }
                }
                details.forEach { detail ->
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                analysis.callTraceLines.take(8).forEach { trace ->
                    Text(
                        text = trace,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (analysis.panicLineIndex >= 0) {
                    TextButton(onClick = onJump, modifier = Modifier.padding(top = 4.dp)) {
                        Text(stringResource(R.string.crash_jump_to_panic), color = content)
                    }
                }
            }
        }
    }
}

@Composable
private fun CrashLogMessage(title: String, text: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = kernelToolSupportingColor(),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private fun copyCrashLine(context: Context, line: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("crash log", line))
    Toast.makeText(context, R.string.crash_copied, Toast.LENGTH_SHORT).show()
}
