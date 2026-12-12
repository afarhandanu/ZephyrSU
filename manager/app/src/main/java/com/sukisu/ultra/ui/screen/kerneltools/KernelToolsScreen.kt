package com.sukisu.ultra.ui.screen.kerneltools

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.IconTile
import com.sukisu.ultra.ui.component.material.SegmentedColumn
import com.sukisu.ultra.ui.component.material.SegmentedListItem
import com.sukisu.ultra.ui.component.material.TopBarBackButton
import com.sukisu.ultra.ui.component.material.expressiveTopAppBarColors
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme

/** One row of the kernel tools list. */
private class KernelToolEntry(
    val title: Int,
    val summary: Int,
    val icon: ImageVector,
    val route: Route,
)

// Kernel tools ported from MidoriSU (midori01/KernelSU). Each tool adds one row here.
private val kernelToolEntries = listOf(
    KernelToolEntry(R.string.dmesg_title, R.string.dmesg_summary, Icons.Outlined.Terminal, Route.Dmesg),
    KernelToolEntry(R.string.kallsyms_title, R.string.kallsyms_summary, Icons.Outlined.DataObject, Route.Kallsyms),
    KernelToolEntry(R.string.kconfig_title, R.string.kconfig_summary, Icons.Outlined.Tune, Route.Kconfig),
    KernelToolEntry(R.string.crash_analyzer_title, R.string.crash_analyzer_summary, Icons.Outlined.BugReport, Route.CrashLog),
    KernelToolEntry(R.string.flash_boot_img, R.string.flash_boot_img_summary, Icons.Outlined.Memory, Route.BootFlash),
    KernelToolEntry(R.string.payload_extract_title, R.string.payload_extract_summary, Icons.Outlined.Unarchive, Route.Payload),
    KernelToolEntry(R.string.tcp_title, R.string.tcp_tools_summary, Icons.Outlined.Speed, Route.Tcp),
    KernelToolEntry(R.string.toolkit_title, R.string.toolkit_tools_summary, Icons.Outlined.Build, Route.Toolkit),
)

@Composable
fun KernelToolsScreen() {
    // Material page; the Miuix skin provides no Material theme (see MiuixSkinMaterialTheme).
    when (LocalUiMode.current) {
        UiMode.Material -> KernelToolsContent()
        UiMode.Miuix -> MiuixSkinMaterialTheme { KernelToolsContent() }
    }
}

@Composable
private fun KernelToolsContent() {
    val navigator = LocalNavigator.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.kernel_tools_title)) },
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
        ) {
            item {
                SegmentedColumn(
                    modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
                    content = kernelToolEntries.map { entry ->
                        {
                            val title = stringResource(entry.title)
                            SegmentedListItem(
                                headlineContent = { Text(title) },
                                supportingContent = { Text(stringResource(entry.summary)) },
                                leadingContent = { IconTile(entry.icon, title) },
                                onClick = { navigator.push(entry.route) },
                            )
                        }
                    },
                )
            }
        }
    }
}
