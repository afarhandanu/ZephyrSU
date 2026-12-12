package com.sukisu.ultra.ui.screen.kallsyms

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
import androidx.compose.material.icons.Icons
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
import com.sukisu.ultra.ui.util.exportKallsymsToFile
import com.sukisu.ultra.ui.viewmodel.KallsymsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Kernel symbol viewer ported from MidoriSU (midori01/KernelSU, f87b9b8). The
// loading, search and export logic is MidoriSU's; the page itself is written
// against ZephyrSU's Material components.
@Composable
fun KallsymsScreen() {
    // Material page; the Miuix skin provides no Material theme (see MiuixSkinMaterialTheme).
    when (LocalUiMode.current) {
        UiMode.Material -> KallsymsContent()
        UiMode.Miuix -> MiuixSkinMaterialTheme { KallsymsContent() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KallsymsContent() {
    val viewModel = viewModel<KallsymsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()

    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { KernelToolTitle(KernelTool.Kallsyms) { Text(stringResource(R.string.kallsyms_title)) } },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                actions = {
                    IconButton(onClick = viewModel::loadKallsyms) {
                        Icon(Icons.Outlined.Refresh, stringResource(R.string.kallsyms_reload))
                    }
                    IconButton(
                        enabled = uiState.shareReady,
                        onClick = {
                            val entries = uiState.filteredEntries
                            scope.launch {
                                try {
                                    val uri = exportKallsymsToFile(context, entries) ?: return@launch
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
                        Icon(Icons.Outlined.Share, stringResource(R.string.kallsyms_share))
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
                    placeholder = { Text(stringResource(R.string.kallsyms_search)) },
                )
                Text(
                    text = stringResource(
                        R.string.kallsyms_count,
                        uiState.filteredEntries.size,
                        uiState.entries.size,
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

                    error != null -> KallsymsMessage(stringResource(R.string.kallsyms_load_failed) + "\n" + error)

                    uiState.entries.isEmpty() -> KallsymsMessage(stringResource(R.string.kallsyms_load_failed))

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        itemsIndexed(uiState.filteredEntries) { _, entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { copyKallsymsLine(context, entry.rawLine) },
                                    )
                                    .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = entry.name,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = entry.address + "  " + entry.type +
                                        (entry.module?.let { "  [$it]" } ?: ""),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = kernelToolSupportingColor(),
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
private fun KallsymsMessage(text: String) {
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

private fun copyKallsymsLine(context: Context, line: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("kallsyms", line))
    Toast.makeText(context, R.string.kallsyms_copied, Toast.LENGTH_SHORT).show()
}
