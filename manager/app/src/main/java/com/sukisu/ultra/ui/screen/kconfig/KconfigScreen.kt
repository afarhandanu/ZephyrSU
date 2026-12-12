package com.sukisu.ultra.ui.screen.kconfig

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.ultra.ui.screen.kerneltools.KernelTool
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolPanel
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolTitle
import com.sukisu.ultra.BuildConfig
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.TopBarBackButton
import com.sukisu.ultra.ui.component.material.expressiveTopAppBarColors
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.screen.kerneltools.kernelToolSupportingColor
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.newExportFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Kernel config viewer ported from MidoriSU (midori01/KernelSU, 336fd8c). The
// parser, categories, filters and export are MidoriSU's; the page itself is
// written against ZephyrSU's Material components.
@Composable
fun KconfigScreen() {
    // Material page; the Miuix skin provides no Material theme (see MiuixSkinMaterialTheme).
    when (LocalUiMode.current) {
        UiMode.Material -> KconfigContent()
        UiMode.Miuix -> MiuixSkinMaterialTheme { KconfigContent() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KconfigContent() {
    val viewModel = viewModel<KconfigViewModel>()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val grouped = remember(items) { items.groupBy { it.category } }

    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { KernelToolTitle(KernelTool.Kconfig) { Text(stringResource(R.string.kconfig_title)) } },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Outlined.Refresh, stringResource(R.string.kconfig_reload))
                    }
                    IconButton(
                        enabled = items.isNotEmpty(),
                        onClick = { shareKconfigItems(context, scope, items) },
                    ) {
                        Icon(Icons.Outlined.Share, stringResource(R.string.kconfig_share))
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
                    value = query,
                    onValueChange = viewModel::search,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text(stringResource(R.string.kconfig_search)) },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val filters = listOf(
                        stringResource(R.string.kconfig_filter_all) to "",
                        "=y" to "=y",
                        "=m" to "=m",
                        stringResource(R.string.kconfig_filter_other) to "other",
                    )
                    filters.forEach { (label, value) ->
                        FilterChip(
                            selected = query == value,
                            onClick = { viewModel.search(if (query == value) "" else value) },
                            label = { Text(label) },
                        )
                    }
                }
                Text(
                    text = if (items.isEmpty() && query.isEmpty()) {
                        stringResource(R.string.kconfig_empty)
                    } else {
                        stringResource(R.string.kconfig_item_count, items.size)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = kernelToolSupportingColor(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                ) {
                    grouped.forEach { (category, list) ->
                        item(key = "header-" + category.name) {
                            Text(
                                text = stringResource(category.titleRes),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                        items(list) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { copyKconfigItem(context, item) },
                                    )
                                    .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = item.key,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "= " + item.value,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = when (item.value) {
                                        "y" -> MaterialTheme.colorScheme.primary
                                        "m" -> MaterialTheme.colorScheme.tertiary
                                        else -> kernelToolSupportingColor()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyKconfigItem(context: Context, item: KconfigItem) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("kconfig", item.key + "=" + item.value))
    Toast.makeText(context, R.string.kconfig_copied, Toast.LENGTH_SHORT).show()
}

private fun shareKconfigItems(context: Context, scope: CoroutineScope, items: List<KconfigItem>) {
    scope.launch {
        try {
            val uri = withContext(Dispatchers.IO) {
                val file = newExportFile(context, "kconfig_export")
                file.bufferedWriter().use { writer ->
                    items.forEach {
                        writer.write(it.key + "=" + it.value)
                        writer.newLine()
                    }
                }
                FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".fileprovider", file)
            }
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
}
