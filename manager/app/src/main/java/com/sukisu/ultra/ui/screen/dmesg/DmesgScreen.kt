package com.sukisu.ultra.ui.screen.dmesg

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sukisu.ultra.ui.util.exportDmesgToFile
import com.sukisu.ultra.ui.viewmodel.DmesgOrder
import com.sukisu.ultra.ui.viewmodel.DmesgViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Kernel log viewer ported from MidoriSU (midori01/KernelSU, 040492e). The log
// loading, live mode, search and export logic is MidoriSU's; the page itself is
// written against ZephyrSU's Material components.
@Composable
fun DmesgScreen() {
    // Material page; the Miuix skin provides no Material theme (see MiuixSkinMaterialTheme).
    when (LocalUiMode.current) {
        UiMode.Material -> DmesgContent()
        UiMode.Miuix -> MiuixSkinMaterialTheme { DmesgContent() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DmesgContent() {
    val viewModel = viewModel<DmesgViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val descending = uiState.order == DmesgOrder.DESCENDING

    // Live mode in ascending order follows the newest line.
    LaunchedEffect(uiState.filteredLines.size, uiState.isLiveMode, descending) {
        if (uiState.isLiveMode && !descending && uiState.filteredLines.isNotEmpty()) {
            listState.scrollToItem(uiState.filteredLines.lastIndex)
        }
    }

    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { KernelToolTitle(KernelTool.Dmesg) { Text(stringResource(R.string.dmesg_title)) } },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                actions = {
                    IconButton(onClick = viewModel::toggleLiveMode) {
                        Icon(
                            imageVector = if (uiState.isLiveMode) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(
                                if (uiState.isLiveMode) R.string.dmesg_live_stop else R.string.dmesg_live_start
                            ),
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.setOrder(if (descending) DmesgOrder.ASCENDING else DmesgOrder.DESCENDING)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = stringResource(
                                if (descending) R.string.dmesg_sort_desc else R.string.dmesg_sort_asc
                            ),
                        )
                    }
                    IconButton(onClick = viewModel::loadDmesg, enabled = !uiState.isLiveMode) {
                        Icon(Icons.Outlined.Refresh, stringResource(R.string.dmesg_reload))
                    }
                    IconButton(
                        enabled = uiState.shareReady,
                        onClick = {
                            val lines = uiState.filteredLines
                            scope.launch {
                                try {
                                    val uri = exportDmesgToFile(context, lines) ?: return@launch
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, null))
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.message ?: e.toString(), Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Share, stringResource(R.string.dmesg_share))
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
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text(stringResource(R.string.dmesg_search)) },
                )
                Text(
                    text = stringResource(
                        if (descending) R.string.dmesg_status_desc else R.string.dmesg_status_asc,
                        uiState.filteredLines.size,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = kernelToolSupportingColor(),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                val error = uiState.errorMessage
                when {
                    uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }

                    error != null && uiState.lines.isEmpty() -> DmesgMessage(error)

                    uiState.filteredLines.isEmpty() -> DmesgMessage(stringResource(R.string.dmesg_empty))

                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        itemsIndexed(uiState.filteredLines) { _, line ->
                            Text(
                                text = line,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { copyDmesgLine(context, line) },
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

@Composable
private fun DmesgMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = kernelToolSupportingColor(),
        )
    }
}

private fun copyDmesgLine(context: Context, line: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("dmesg", line))
    Toast.makeText(context, R.string.dmesg_copied, Toast.LENGTH_SHORT).show()
}
