package com.sukisu.ultra.ui.screen.settings.tools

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
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import com.sukisu.ultra.ui.util.customText
import com.sukisu.ultra.ui.util.CustomTextKey
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.component.KsuIsValid
import com.sukisu.ultra.ui.component.dialog.rememberConfirmDialog
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.IconTile
import com.sukisu.ultra.ui.component.material.SegmentedColumn
import com.sukisu.ultra.ui.component.material.SegmentedListItem
import com.sukisu.ultra.ui.component.material.TopBarBackButton
import com.sukisu.ultra.ui.component.material.expressiveTopAppBarColors
import com.sukisu.ultra.ui.util.getSELinuxStatusRaw

@Composable
fun ToolsMaterial(
    state: ToolsUiState,
    actions: ToolsActions,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(customText(CustomTextKey.PAGE_TOOLS)) },
                navigationIcon = {
                    TopBarBackButton(onClick = actions.onBack)
                },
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
                KsuIsValid {
                    SelinuxToggleSectionMaterial(
                        selinuxEnforcing = state.selinuxEnforcing,
                        selinuxLoading = state.selinuxLoading,
                        onSelinuxToggle = actions.onSelinuxToggle
                    )

                    KernelModulesSectionMaterial(
                        onOpen = actions.onOpenKernelModules
                    )

                    UtsViewSectionMaterial(
                        onOpen = actions.onOpenUtsView
                    )

                    NomountSectionMaterial(
                        onOpen = actions.onOpenNomount
                    )

                    PluginSectionMaterial(
                        onOpen = actions.onOpenPlugin
                    )

                    KmodRegistrySectionMaterial(
                        onOpen = actions.onOpenKmodRegistry
                    )

                    NetIsolateSectionMaterial(
                        onOpen = actions.onOpenNetIsolate
                    )

                    KernelToolsSectionMaterial(
                        onOpen = actions.onOpenKernelTools
                    )

                    AllowlistBackupSectionMaterial(
                        onBackup = actions.onBackupAllowlist,
                        onRestore = actions.onRestoreAllowlist
                    )
                }
            }
        }
    }
}

@Composable
private fun SelinuxToggleSectionMaterial(
    selinuxEnforcing: Boolean,
    selinuxLoading: Boolean,
    onSelinuxToggle: (Boolean) -> Unit
) {
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            val statusLabel = getSELinuxStatusRaw()
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.tools_selinux_toggle)) },
                supportingContent = { Text(stringResource(R.string.tools_selinux_summary, statusLabel)) },
                leadingContent = {
                    IconTile(Icons.Rounded.Security, stringResource(id = R.string.tools_selinux_toggle))
                },
                trailingContent = {
                    Switch(
                        checked = selinuxEnforcing,
                        enabled = !selinuxLoading,
                        onCheckedChange = onSelinuxToggle
                    )
                }
            )
        })
    )
}

@Composable
private fun KernelModulesSectionMaterial(
    onOpen: () -> Unit,
) {
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            val title = customText(CustomTextKey.PAGE_KERNEL_MODULES)
            SegmentedListItem(
                headlineContent = { Text(title) },
                supportingContent = { Text(stringResource(R.string.tools_kernel_modules_summary)) },
                leadingContent = {
                    IconTile(
                        Icons.Rounded.Memory,
                        title,
                    )
                },
                onClick = onOpen,
            )
        })
    )
}

@Composable
private fun KernelToolsSectionMaterial(
    onOpen: () -> Unit,
) {
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.kernel_tools_title)) },
                supportingContent = { Text(stringResource(R.string.kernel_tools_summary)) },
                leadingContent = {
                    IconTile(
                        Icons.Outlined.Terminal,
                        stringResource(R.string.kernel_tools_title),
                    )
                },
                onClick = onOpen,
            )
        })
    )
}

@Composable
private fun UtsViewSectionMaterial(
    onOpen: () -> Unit,
) {
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.settings_uts_view)) },
                supportingContent = { Text(stringResource(R.string.settings_uts_view_summary)) },
                leadingContent = {
                    IconTile(
                        Icons.Rounded.TextFields,
                        stringResource(R.string.settings_uts_view),
                    )
                },
                onClick = onOpen,
            )
        })
    )
}

@Composable
private fun NomountSectionMaterial(
    onOpen: () -> Unit,
) {
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.settings_nomount)) },
                supportingContent = { Text(stringResource(R.string.settings_nomount_summary)) },
                leadingContent = {
                    IconTile(
                        Icons.Filled.Layers,
                        stringResource(R.string.settings_nomount),
                    )
                },
                onClick = onOpen,
            )
        })
    )
}

@Composable
private fun PluginSectionMaterial(
    onOpen: () -> Unit,
) {
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.plugin)) },
                supportingContent = { Text(stringResource(R.string.settings_plugin_summary)) },
                leadingContent = {
                    IconTile(
                        Icons.Outlined.Widgets,
                        stringResource(R.string.plugin),
                    )
                },
                onClick = onOpen,
            )
        })
    )
}

@Composable
private fun KmodRegistrySectionMaterial(
    onOpen: () -> Unit,
) {
    val helpDialog = rememberConfirmDialog()
    val helpTitle = stringResource(R.string.kernel_modules)
    val helpText = stringResource(R.string.kernel_modules_entry_long_press)
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.kernel_modules)) },
                supportingContent = { Text(stringResource(R.string.kernel_modules_entry_hint)) },
                leadingContent = {
                    IconTile(
                        Icons.Outlined.Memory,
                        stringResource(R.string.kernel_modules),
                    )
                },
                onClick = onOpen,
                onLongClick = {
                    helpDialog.showConfirm(title = helpTitle, content = helpText)
                },
            )
        })
    )
}

@Composable
private fun NetIsolateSectionMaterial(
    onOpen: () -> Unit,
) {
    SegmentedColumn(
        modifier = Modifier.padding(top = 12.dp),
        content = listOf({
            SegmentedListItem(
                headlineContent = { Text(stringResource(R.string.settings_netisolate)) },
                supportingContent = { Text(stringResource(R.string.settings_netisolate_summary)) },
                leadingContent = {
                    IconTile(
                        Icons.Outlined.WifiOff,
                        stringResource(R.string.settings_netisolate),
                    )
                },
                onClick = onOpen,
            )
        })
    )
}

@Composable
private fun AllowlistBackupSectionMaterial(
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    SegmentedColumn(
        modifier = Modifier.padding(vertical = 12.dp),
        content = listOf(
            {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.allowlist_backup_title)) },
                    supportingContent = { Text(stringResource(R.string.allowlist_backup_summary_picker)) },
                    leadingContent = {
                        IconTile(Icons.Rounded.Backup, stringResource(R.string.allowlist_backup_title))
                    },
                    onClick = onBackup
                )
            },
            {
                SegmentedListItem(
                    headlineContent = { Text(stringResource(R.string.allowlist_restore_title)) },
                    supportingContent = { Text(stringResource(R.string.allowlist_restore_summary_picker)) },
                    leadingContent = {
                        IconTile(Icons.Rounded.Restore, stringResource(R.string.allowlist_restore_title))
                    },
                    onClick = onRestore
                )
            }
        )
    )
}
