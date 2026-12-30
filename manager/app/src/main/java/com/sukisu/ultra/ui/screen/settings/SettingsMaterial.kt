package com.sukisu.ultra.ui.screen.settings

import android.net.Uri
import com.sukisu.ultra.ui.component.profile.TemporaryRootPreferences
import com.sukisu.ultra.ui.util.customText
import com.sukisu.ultra.ui.util.CustomTextKey
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Adb
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Fence
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import com.sukisu.ultra.ui.component.Storefront
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.R
import com.sukisu.ultra.data.model.HomeLayoutStyle
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.KsuIsValid
import com.sukisu.ultra.ui.component.material.ExpressiveScaffold
import com.sukisu.ultra.ui.component.material.IconTile
import com.sukisu.ultra.ui.component.material.SearchAppBar
import com.sukisu.ultra.ui.component.bottombar.NavIconAnimation
import com.sukisu.ultra.ui.component.bottombar.NavIconAnimationConfig
import com.sukisu.ultra.ui.component.material.SegmentedColumn
import com.sukisu.ultra.ui.component.material.SegmentedDropdownItem
import com.sukisu.ultra.ui.component.material.SegmentedListItem
import com.sukisu.ultra.ui.component.material.SegmentedSwitchItem
import com.sukisu.ultra.ui.component.material.SendLogBottomSheet
import com.sukisu.ultra.ui.component.material.SnackBarHost
import com.sukisu.ultra.ui.screen.settings.search.SettingsHubAction
import com.sukisu.ultra.ui.screen.settings.search.SettingsSearchResults
import com.sukisu.ultra.ui.screen.settings.search.SettingsSearchShortcuts
import com.sukisu.ultra.ui.screen.settings.search.SettingsSearchTarget
import com.sukisu.ultra.ui.screen.settings.search.rememberSettingsSearchEntries
import com.sukisu.ultra.ui.screen.settings.search.settingsSearchGroups
import com.sukisu.ultra.ui.component.rebootlistpopup.rememberRebootAction
import com.sukisu.ultra.ui.component.rebootlistpopup.rememberRebootChoices
import com.sukisu.ultra.ui.screen.builtinzygisk.problemMessage
import com.sukisu.ultra.ui.screen.builtinzygisk.problemTitle
import com.sukisu.ultra.ui.theme.isBackgroundActive
import android.os.Build
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Shield
import com.sukisu.ultra.ui.component.settings.ProfileConfig
import com.sukisu.ultra.ui.component.settings.ProfileEditSheet
import com.sukisu.ultra.ui.component.settings.ProfileHeader
import com.sukisu.ultra.ui.util.LocaleHelper
import android.content.Intent
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Settings
import com.sukisu.ultra.ui.component.uninstalldialog.UninstallDialog
import com.sukisu.ultra.ui.viewmodel.MainPageRequest
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author weishu
 * @date 2023/1/1.
 */
@Composable
fun SettingPagerMaterial(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
    sectionRequest: MainPageRequest? = null,
    onSectionConsumed: (Long) -> Unit = {},
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val anchorRequesters = remember { mutableMapOf<String, BringIntoViewRequester>() }

    LaunchedEffect(sectionRequest?.token) {
        val request = sectionRequest ?: return@LaunchedEffect
        delay(120.milliseconds)
        val anchor = SettingsSection.normalize(request.section)
        val requester = anchorRequesters[SettingsSection.cardFor(anchor)]
            ?: anchorRequesters[SettingsSection.GENERAL]
        requester?.bringIntoView()
        onSectionConsumed(request.token)
    }
    val snackBarHost = remember { SnackbarHostState() }
    val showUninstallDialog = rememberSaveable { mutableStateOf(false) }
    var showProfileEditor by remember { mutableStateOf(false) }
    var showSelinuxModeDialog by remember { mutableStateOf(false) }
    var showBottomSheet by remember { mutableStateOf(false) }

    // Settings search (M3.1): the query lives here so the top bar and the result
    // list share it; tapping a result either opens its page, opens the dialog the
    // page itself owns, or scrolls the page to its section's card.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchEntries = rememberSettingsSearchEntries()
    val searchGroups = settingsSearchGroups(searchQuery, uiState, searchEntries)
    var pendingSearchAnchor by remember { mutableStateOf<Pair<String, Long>?>(null) }
    fun onSearchTarget(target: SettingsSearchTarget) {
        when (target) {
            is SettingsSearchTarget.Section ->
                pendingSearchAnchor = target.anchor to System.nanoTime()
            is SettingsSearchTarget.Page -> actions.onOpenRoute(target.route)
            is SettingsSearchTarget.Hub -> when (target.action) {
                SettingsHubAction.SEND_LOG -> showBottomSheet = true
                SettingsHubAction.UNINSTALL -> showUninstallDialog.value = true
            }
        }
    }

    LaunchedEffect(pendingSearchAnchor) {
        val pending = pendingSearchAnchor ?: return@LaunchedEffect
        // The search overlay collapses first; scrolling only after it is gone.
        delay(300.milliseconds)
        val anchor = SettingsSection.normalize(pending.first)
        val requester = anchorRequesters[SettingsSection.cardFor(anchor)]
            ?: anchorRequesters[SettingsSection.GENERAL]
        requester?.bringIntoView()
        pendingSearchAnchor = null
    }

    UninstallDialog(
        show = showUninstallDialog.value,
        onDismissRequest = { showUninstallDialog.value = false }
    )
    if (showProfileEditor) {
        ProfileEditSheet(onDismiss = { showProfileEditor = false })
    }
    if (showSelinuxModeDialog) {
        SELinuxModeDialog(
            currentMode = uiState.selinuxMode,
            onDismiss = { showSelinuxModeDialog = false },
            onConfirm = actions.onSetSELinuxMode,
        )
    }

    // ksud finishes the handover in the background; the dialog only asks how to finish it,
    // with the same reboot entries the Home page's menu offers. The action is created out
    // here so a late-load confirmation outlives this dialog.
    val rebootAction = rememberRebootAction()
    val rebootChoices = rememberRebootChoices()
    uiState.builtinZygiskProblem?.let { problem ->
        AlertDialog(
            onDismissRequest = actions.onDismissBuiltinZygiskFailure,
            title = { Text(stringResource(problemTitle(problem))) },
            text = { Text(stringResource(problemMessage(problem))) },
            confirmButton = {
                Row {
                    rebootChoices.forEach { choice ->
                        TextButton(
                            onClick = {
                                rebootAction(choice.reason)
                                actions.onDismissBuiltinZygiskFailure()
                            }
                        ) {
                            Text(stringResource(choice.labelRes))
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissBuiltinZygiskFailure) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }

    ExpressiveScaffold(
        containerColor = if (isBackgroundActive()) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            SearchAppBar(
                title = { Text(customText(CustomTextKey.PAGE_SETTINGS)) },
                searchText = searchQuery,
                onSearchTextChange = { searchQuery = it },
                onClearClick = { searchQuery = "" },
                snackbarHostState = snackBarHost,
                scrollBehavior = scrollBehavior,
                defaultContent = { bottomPadding, closeSearch ->
                    SettingsSearchShortcuts(
                        onOpenSection = { anchor ->
                            closeSearch()
                            pendingSearchAnchor = anchor to System.nanoTime()
                        },
                        contentPadding = PaddingValues(bottom = bottomPadding),
                    )
                },
                searchContent = { bottomPadding, closeSearch ->
                    SettingsSearchResults(
                        groups = searchGroups,
                        onSelect = { entry ->
                            closeSearch()
                            onSearchTarget(entry.target)
                        },
                        contentPadding = PaddingValues(bottom = bottomPadding),
                    )
                },
            )
        },
        snackbarHost = { SnackBarHost(hostState = snackBarHost, modifier = Modifier.padding(bottom = bottomInnerPadding)) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
        ) {
            ProfileHeader(
                nickname = ProfileConfig.nickname.ifBlank { ProfileConfig.DEFAULT_NICKNAME },
                signature = ProfileConfig.signature,
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                avatarUri = ProfileConfig.avatarUri,
                avatarOpacity = ProfileConfig.avatarOpacity,
                onAvatarClick = { showProfileEditor = true },
            )

            SettingsAnchor(SettingsSection.TOP, anchorRequesters) {
                Column {
            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
            ) {
                item(key = "zephyr_font") {
                    val t = stringResource(R.string.font_title)
                    SegmentedListItem(
                        onClick = actions.onOpenFont,
                        headlineContent = { Text(t) },
                        leadingContent = { IconTile(Icons.Filled.FontDownload, t) },
                    )
                }
                item(key = "zephyr_multimedia") {
                    val t = stringResource(R.string.media_music)
                    SegmentedListItem(
                        onClick = actions.onOpenMultimedia,
                        headlineContent = { Text(t) },
                        leadingContent = { IconTile(Icons.Filled.MusicNote, t) },
                    )
                }
            }

            KsuIsValid {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                ) {
                    item(key = "zephyr_boothide") {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.PhonelinkLock,
                            title = stringResource(R.string.settings_zephyrsu_hide),
                            summary = stringResource(R.string.settings_zephyrsu_hide_summary),
                            checked = uiState.isBootHideEnabled,
                            onCheckedChange = actions.onSetBootHideEnabled,
                        )
                    }
                    item(key = "zephyr_selinux_mode") {
                        val t = stringResource(R.string.settings_selinux_mode)
                        val modeLabel = when (uiState.selinuxMode) {
                            "Enforcing" -> stringResource(R.string.settings_selinux_mode_enforcing)
                            "Permissive" -> stringResource(R.string.settings_selinux_mode_permissive)
                            else -> uiState.selinuxMode
                        }
                        SegmentedListItem(
                            onClick = { showSelinuxModeDialog = true },
                            enabled = !uiState.isSELinuxModeWriting && (uiState.selinuxMode == "Enforcing" || uiState.selinuxMode == "Permissive"),
                            headlineContent = { Text(t) },
                            supportingContent = if (modeLabel.isNotBlank()) { { Text(stringResource(R.string.settings_selinux_current_mode, modeLabel)) } } else null,
                            leadingContent = { IconTile(Icons.Filled.Shield, t) },
                        )
                    }
                }
            }
                }
            }

            SettingsAnchor(SettingsSection.GENERAL, anchorRequesters) {
            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                content = buildList {
                    add {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.DisplaySettings,
                            title = customText(CustomTextKey.SETTING_UI_MODE),
                            summary = stringResource(id = R.string.settings_ui_mode_summary),
                            items = UiMode.entries.map { it.name },
                            selectedIndex = if (uiState.uiMode == UiMode.Material.value) 1 else 0,
                            onItemSelected = actions.onSetUiModeIndex
                        )
                    }
                    add {
                        val languageSystemLabel = stringResource(id = R.string.settings_language_system)
                        val languageTags = remember { listOf(LocaleHelper.SYSTEM) + LocaleHelper.SUPPORTED_TAGS }
                        val languageNames = remember(languageSystemLabel) {
                            languageTags.map { if (it.isEmpty()) languageSystemLabel else LocaleHelper.displayName(it) }
                        }
                        SegmentedDropdownItem(
                            icon = Icons.Rounded.Language,
                            title = customText(CustomTextKey.SETTING_LANGUAGE),
                            summary = stringResource(id = R.string.settings_language_summary),
                            items = languageNames,
                            selectedIndex = languageTags.indexOf(uiState.appLanguage).coerceAtLeast(0),
                            onItemSelected = { index -> actions.onSetLanguage(languageTags[index]) }
                        )
                    }
                    add {
                        val themeTitle = customText(CustomTextKey.PAGE_APPEARANCE)
                        SegmentedListItem(
                            onClick = actions.onOpenTheme,
                            headlineContent = { Text(themeTitle) },
                            supportingContent = { Text(stringResource(id = R.string.settings_theme_summary)) },
                            leadingContent = { IconTile(Icons.Filled.Palette, themeTitle) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                    add {
                        val themeStoreTitle = customText(CustomTextKey.PAGE_THEME_STORE)
                        SegmentedListItem(
                            onClick = actions.onOpenThemeStore,
                            headlineContent = { Text(themeStoreTitle) },
                            supportingContent = { Text(stringResource(id = R.string.theme_store_summary)) },
                            leadingContent = { IconTile(Icons.Filled.Storefront, themeStoreTitle) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                    add {
                        SegmentedListItem(
                            onClick = actions.onOpenWallpaper,
                            headlineContent = { Text(stringResource(id = R.string.wallpaper_title)) },
                            supportingContent = { Text(stringResource(id = R.string.settings_wallpaper_summary)) },
                            leadingContent = { IconTile(Icons.Filled.Wallpaper, stringResource(id = R.string.wallpaper_title)) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                    add {
                        SegmentedListItem(
                            onClick = actions.onOpenWallpaperGallery,
                            headlineContent = { Text(stringResource(id = R.string.settings_wallpaper_gallery)) },
                            supportingContent = { Text(stringResource(id = R.string.settings_wallpaper_gallery_summary)) },
                            leadingContent = { IconTile(Icons.Filled.Collections, stringResource(id = R.string.settings_wallpaper_gallery)) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                    add {
                        // M5.3: only the layouts that exist are offered — Circle (Nova home)
                        // and GridUI. Focus/Dashboard/Stats are not ported yet.
                        val supportedHomeLayouts = listOf(HomeLayoutStyle.CIRCLE, HomeLayoutStyle.GRID, HomeLayoutStyle.BENTO)
                        val homeLayoutItems = supportedHomeLayouts.map { style ->
                            stringResource(
                                when (style) {
                                    HomeLayoutStyle.GRID -> R.string.settings_home_layout_grid
                                    HomeLayoutStyle.BENTO -> R.string.settings_home_layout_bento
                                    else -> R.string.settings_home_layout_circle
                                }
                            )
                        }
                        val selectedHomeLayout =
                            supportedHomeLayouts.indexOf(uiState.homeLayoutStyle).coerceAtLeast(0)
                        SegmentedDropdownItem(
                            icon = Icons.Filled.GridView,
                            title = stringResource(id = R.string.settings_home_layout),
                            summary = stringResource(id = R.string.settings_home_layout_summary),
                            items = homeLayoutItems,
                            selectedIndex = selectedHomeLayout,
                            onItemSelected = { index ->
                                actions.onSetHomeLayoutStyle(
                                    supportedHomeLayouts.getOrElse(index) { HomeLayoutStyle.DEFAULT }
                                )
                            }
                        )
                    }

                }
            )
            }

            // M5.4: bottom-bar destination visibility + floating-bar hide behaviour.
            SettingsAnchor(SettingsSection.NAVIGATION, anchorRequesters) {
            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                content = buildList {
                    add {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Memory,
                            title = stringResource(id = R.string.settings_nav_show_kpm),
                            summary = stringResource(id = R.string.settings_nav_show_kpm_summary),
                            checked = uiState.showNavKpm,
                            onCheckedChange = actions.onSetShowNavKpm,
                        )
                    }
                    add {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.GridView,
                            title = stringResource(id = R.string.settings_nav_show_plugin),
                            summary = stringResource(id = R.string.settings_nav_show_plugin_summary),
                            checked = uiState.showNavPlugin,
                            onCheckedChange = actions.onSetShowNavPlugin,
                        )
                    }
                    add {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Shield,
                            title = stringResource(id = R.string.settings_nav_show_superuser),
                            summary = stringResource(id = R.string.settings_nav_show_superuser_summary),
                            checked = uiState.showNavSuperuser,
                            onCheckedChange = actions.onSetShowNavSuperuser,
                        )
                    }
                    add {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Extension,
                            title = stringResource(id = R.string.settings_nav_show_module),
                            summary = stringResource(id = R.string.settings_nav_show_module_summary),
                            checked = uiState.showNavModule,
                            onCheckedChange = actions.onSetShowNavModule,
                        )
                    }
                    add {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.VerticalAlignBottom,
                            title = stringResource(id = R.string.settings_bottom_bar_docked),
                            summary = stringResource(id = R.string.settings_bottom_bar_docked_summary),
                            checked = uiState.materialBottomBarDocked,
                            onCheckedChange = actions.onSetMaterialBottomBarDocked,
                        )
                    }
                    add {
                        // Nav icon animation (FinaSU 60a6572): Morph keeps the outlined
                        // glyph and collapses its contours; Fade cross-fades into the
                        // filled glyph. Read live from NavIconAnimationConfig so the
                        // bar recomposes immediately on change.
                        val iconAnimationRevision by NavIconAnimationConfig.revision.collectAsState()
                        val iconAnimation = remember(iconAnimationRevision) { NavIconAnimationConfig.animation }
                        val iconAnimations = NavIconAnimation.entries
                        val iconAnimationLabels = listOf(
                            stringResource(R.string.settings_nav_icon_animation_morph),
                            stringResource(R.string.settings_nav_icon_animation_fade),
                        )
                        SegmentedDropdownItem(
                            icon = Icons.Rounded.Animation,
                            title = stringResource(R.string.settings_nav_icon_animation),
                            summary = stringResource(R.string.settings_nav_icon_animation_summary),
                            items = iconAnimationLabels,
                            selectedIndex = iconAnimations.indexOf(iconAnimation).coerceAtLeast(0),
                            onItemSelected = { NavIconAnimationConfig.animation = iconAnimations[it] },
                        )
                    }
                    add {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Timer,
                            title = stringResource(id = R.string.settings_floating_auto_hide),
                            summary = stringResource(id = R.string.settings_floating_auto_hide_summary),
                            checked = uiState.floatingAutoHide,
                            onCheckedChange = actions.onSetFloatingAutoHide,
                        )
                    }
                    add {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.SwapVert,
                            title = stringResource(id = R.string.settings_floating_swipe_hide),
                            summary = stringResource(id = R.string.settings_floating_swipe_hide_summary),
                            checked = uiState.floatingSwipeHide,
                            onCheckedChange = actions.onSetFloatingSwipeHide,
                        )
                    }
                }
            )
            }

            val profileTemplate = customText(CustomTextKey.PAGE_TEMPLATE)
            KsuIsValid {
                SettingsAnchor(SettingsSection.PROFILE_TEMPLATES, anchorRequesters) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf {
                        SegmentedListItem(
                            onClick = actions.onOpenProfileTemplate,
                            headlineContent = { Text(profileTemplate) },
                            supportingContent = { Text(stringResource(id = R.string.settings_profile_template_summary)) },
                            leadingContent = { IconTile(Icons.Filled.Description, profileTemplate) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                )
                }
                SettingsAnchor(SettingsSection.EXTENSIONS, anchorRequesters) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf {
                        val extensionsTitle = customText(CustomTextKey.PAGE_EXTENSIONS)
                        SegmentedListItem(
                            onClick = actions.onOpenExtensions,
                            headlineContent = { Text(extensionsTitle) },
                            supportingContent = { Text(stringResource(R.string.extension_section_summary)) },
                            leadingContent = { IconTile(Icons.Filled.Memory, extensionsTitle) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                )
                }
                val toolsTitle = customText(CustomTextKey.PAGE_TOOLS)
                SettingsAnchor(SettingsSection.TOOLS, anchorRequesters) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf {
                        SegmentedListItem(
                            onClick = actions.onOpenTools,
                            headlineContent = { Text(toolsTitle) },
                            supportingContent = { Text(stringResource(id = R.string.settings_tools_summary)) },
                            leadingContent = { IconTile(Icons.Filled.Fence, toolsTitle) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                )
                }
                SettingsAnchor(SettingsSection.TEMPORARY_ROOT, anchorRequesters) {
                    TemporaryRootPreferences()
                }
            }

            KsuIsValid {
                val suCompatModeItems = listOf(
                    stringResource(id = R.string.settings_mode_enable_by_default),
                    stringResource(id = R.string.settings_mode_disable_until_reboot),
                    stringResource(id = R.string.settings_mode_disable_always),
                )

                if (uiState.externalFeatureChanges.isNotEmpty()) {
                    SegmentedColumn(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                        content = listOf {
                            SegmentedListItem(
                                leadingContent = { Icon(Icons.Filled.Warning, null) },
                                headlineContent = { Text(stringResource(R.string.feature_external_changes_title)) },
                                supportingContent = {
                                    val details = mutableListOf<String>()
                                    for (change in uiState.externalFeatureChanges) {
                                        details += "${featureChangeLabel(change.name)}: " +
                                            "${featureChangeValue(change.expected)} → ${featureChangeValue(change.actual)}"
                                    }
                                    Text(
                                        "${details.joinToString("\n")}\n\n" +
                                            stringResource(R.string.feature_external_changes_summary),
                                    )
                                },
                            )
                        },
                    )
                }

                SettingsAnchor(SettingsSection.SECURITY, anchorRequesters) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            val suSummary = when (uiState.suCompatStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_sucompat_summary)
                            }
                            SegmentedDropdownItem(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = customText(CustomTextKey.SETTING_SUCOMPAT),
                                summary = suSummary,
                                items = suCompatModeItems,
                                enabled = uiState.suCompatStatus == "supported",
                                selectedIndex = uiState.suCompatMode,
                                onItemSelected = actions.onSetSuCompatMode
                            )
                        },
                        {
                            val umountSummary = when (uiState.kernelUmountStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_kernel_umount_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.LayersClear,
                                title = customText(CustomTextKey.SETTING_KERNEL_UMOUNT),
                                summary = umountSummary,
                                enabled = uiState.kernelUmountStatus == "supported",
                                checked = uiState.isKernelUmountEnabled,
                                onCheckedChange = actions.onSetKernelUmountEnabled
                            )
                        },
                        {
                            val selinuxHideSummary = when (uiState.selinuxHideStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_selinux_hide_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Security,
                                title = customText(CustomTextKey.SETTING_SELINUX_HIDE),
                                summary = selinuxHideSummary,
                                enabled = uiState.selinuxHideStatus == "supported",
                                checked = uiState.isSelinuxHideEnabled,
                                onCheckedChange = actions.onSetSelinuxHideEnabled
                            )
                        },
                        {
                            val summary = when (uiState.avcSpoofStatus) {
                                "unsupported" -> stringResource(R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(R.string.feature_status_managed_summary)
                                "forced" -> stringResource(R.string.feature_status_forced_summary)
                                else -> stringResource(R.string.settings_avc_spoof_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Security,
                                title = customText(CustomTextKey.SETTING_AVC_SPOOF),
                                summary = summary,
                                enabled = uiState.avcSpoofStatus == "supported",
                                checked = uiState.isAvcSpoofEnabled,
                                onCheckedChange = actions.onSetAvcSpoofEnabled
                            )
                        },
                        {
                            val mountHideSummary = when (uiState.mountHideStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_mount_hide_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Policy,
                                title = customText(CustomTextKey.SETTING_MOUNT_HIDE),
                                summary = mountHideSummary,
                                enabled = uiState.mountHideStatus == "supported",
                                checked = uiState.isMountHideEnabled,
                                onCheckedChange = actions.onSetMountHideEnabled
                            )
                        },
                        {
                            val sulogSummary = when (uiState.sulogStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_sulog_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.AutoMirrored.Filled.Article,
                                title = customText(CustomTextKey.SETTING_SULOG),
                                summary = sulogSummary,
                                enabled = uiState.sulogStatus == "supported",
                                checked = uiState.isSulogEnabled,
                                onCheckedChange = actions.onSetSulogEnabled
                            )
                        },
                        {
                            val adbRootSummary = when (uiState.adbRootStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_adb_root_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Adb,
                                title = customText(CustomTextKey.SETTING_ADB_ROOT),
                                summary = adbRootSummary,
                                enabled = uiState.adbRootStatus == "supported",
                                checked = uiState.isAdbRootEnabled,
                                onCheckedChange = actions.onSetAdbRootEnabled
                            )
                        },
                        {
                            val shellSuAdbOnlySummary = when (uiState.shellSuAdbOnlyStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_shell_su_adb_only_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.VerifiedUser,
                                title = customText(CustomTextKey.SETTING_SHELL_SU),
                                summary = shellSuAdbOnlySummary,
                                enabled = uiState.shellSuAdbOnlyStatus == "supported",
                                checked = uiState.isShellSuAdbOnlyEnabled,
                                onCheckedChange = actions.onSetShellSuAdbOnlyEnabled
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.RestartAlt,
                                title = customText(CustomTextKey.SETTING_SOFT_REBOOT),
                                summary = stringResource(id = R.string.settings_soft_reboot_summary),
                                enabled = !uiState.isLateLoadMode,
                                checked = uiState.isLateLoadMode || uiState.useSoftReboot,
                                onCheckedChange = actions.onSetUseSoftReboot
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Security,
                                title = stringResource(R.string.auto_safe_mode),
                                summary = stringResource(when {
                                    uiState.isLateLoadMode -> R.string.auto_safe_mode_late_load
                                    uiState.autoSafeMode == null && !uiState.autoSafeModeBusy -> R.string.auto_safe_mode_read_failed
                                    else -> R.string.auto_safe_mode_summary
                                }),
                                checked = uiState.autoSafeMode == true,
                                enabled = !uiState.isLateLoadMode && uiState.autoSafeMode != null && !uiState.autoSafeModeBusy,
                                onCheckedChange = actions.onSetAutoSafeMode
                            )
                        },
                        {
                            // Module pre-flash inspection (ported from MidoriSU).
                            val preflashContext = androidx.compose.ui.platform.LocalContext.current
                            var modulePreflash by remember {
                                mutableStateOf(com.sukisu.ultra.ui.util.isModulePreflashEnabled(preflashContext))
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Security,
                                title = stringResource(R.string.settings_module_preflash),
                                summary = stringResource(R.string.settings_module_preflash_summary),
                                checked = modulePreflash,
                                onCheckedChange = {
                                    modulePreflash = it
                                    com.sukisu.ultra.ui.util.setModulePreflashEnabled(preflashContext, it)
                                }
                            )
                        },
                        {
                            // Apply compatible modules without a reboot (ported from MidoriSU). Off by default.
                            val hotInstallContext = androidx.compose.ui.platform.LocalContext.current
                            var moduleAutoHotInstall by remember {
                                mutableStateOf(com.sukisu.ultra.ui.util.isModuleAutoHotInstallEnabled(hotInstallContext))
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Bolt,
                                title = stringResource(R.string.settings_module_auto_hot_install),
                                summary = stringResource(R.string.settings_module_auto_hot_install_summary),
                                checked = moduleAutoHotInstall,
                                onCheckedChange = {
                                    moduleAutoHotInstall = it
                                    com.sukisu.ultra.ui.util.setModuleAutoHotInstallEnabled(hotInstallContext, it)
                                }
                            )
                        },
                        {
                            // App Lock (ported from FinaSU, Milestone 2).
                            SegmentedListItem(
                                onClick = actions.onOpenAuthentication,
                                headlineContent = { Text(stringResource(R.string.settings_category_authentication)) },
                                supportingContent = { Text(stringResource(R.string.security_default_method_summary)) },
                                leadingContent = { IconTile(Icons.Filled.Security, stringResource(R.string.settings_category_authentication)) },
                            )
                        },
                    )
                )

                }
                SettingsAnchor(SettingsSection.MODULE_BEHAVIOUR, anchorRequesters) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            SegmentedSwitchItem(
                                icon = Icons.AutoMirrored.Filled.Rule,
                                title = customText(CustomTextKey.SETTING_UMOUNT_MODULES_DEFAULT),
                                summary = stringResource(id = R.string.settings_umount_modules_default_summary),
                                checked = uiState.isDefaultUmountModules,
                                onCheckedChange = actions.onSetDefaultUmountModules
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Delete,
                                title = customText(CustomTextKey.SETTING_AUTO_DELETE_MODULE_ZIP),
                                summary = stringResource(id = R.string.settings_auto_delete_module_zip_summary),
                                checked = uiState.autoDeleteModuleZip,
                                onCheckedChange = actions.onSetAutoDeleteModuleZip
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Delete,
                                title = customText(CustomTextKey.SETTING_AUTO_DELETE_UPDATE_APK),
                                summary = stringResource(id = R.string.settings_auto_delete_update_apk_summary),
                                checked = uiState.autoDeleteUpdateApk,
                                onCheckedChange = actions.onSetAutoDeleteUpdateApk
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.DeveloperMode,
                                title = customText(CustomTextKey.SETTING_WEB_DEBUGGING),
                                summary = stringResource(id = R.string.enable_web_debugging_summary),
                                checked = uiState.enableWebDebugging,
                                onCheckedChange = actions.onSetEnableWebDebugging
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.FlashOn,
                                title = customText(CustomTextKey.SETTING_AUTO_JAILBREAK),
                                summary = stringResource(id = R.string.settings_auto_jailbreak_summary),
                                enabled = uiState.isLateLoadMode,
                                checked = uiState.autoJailbreak,
                                onCheckedChange = actions.onSetAutoJailbreak
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Extension,
                                title = customText(CustomTextKey.ZYGISK_SETTINGS_TITLE),
                                summary = stringResource(id = R.string.settings_builtin_zygisk_summary),
                                checked = uiState.builtinZygisk,
                                onCheckedChange = {
                                    actions.onSetBuiltinZygisk(it)
                                }
                            )
                        },
                        *(if (uiState.builtinZygisk) arrayOf<@Composable () -> Unit>({
                            SegmentedListItem(
                                onClick = actions.onOpenBuiltinZygisk,
                                headlineContent = { Text(customText(CustomTextKey.ZYGISK_DASHBOARD_TITLE)) },
                                supportingContent = { Text(stringResource(id = R.string.settings_builtin_zygisk_dashboard_summary)) },
                                leadingContent = { IconTile(Icons.Filled.Settings, stringResource(id = R.string.settings_builtin_zygisk_dashboard)) }
                            )
                        }) else emptyArray())
                    )
                )

                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                ) {
                    suiStatusItems(uiState, actions)
                }

                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                ) {
                    item {
                        folkMountItem(uiState, actions)
                    }
                }

                ModuleBannerSettingsSection()
                }
            }

            // Local backup (ported from FinaSU, Milestone 4.5).
            SettingsAnchor(SettingsSection.BACKUP, anchorRequesters) {
                BackupSettingsContent()
            }

            if (uiState.isLkmMode) {
                SettingsAnchor(SettingsSection.UNINSTALL, anchorRequesters) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            val uninstall = customText(CustomTextKey.SETTING_UNINSTALL)
                            SegmentedListItem(
                                onClick = { showUninstallDialog.value = true },
                                enabled = !uiState.isLateLoadMode,
                                headlineContent = { Text(uninstall) },
                                leadingContent = { IconTile(Icons.Filled.Delete, uninstall) }
                            )
                        }
                    )
                )
                }
            }

            SettingsAnchor(SettingsSection.DIAGNOSTICS, anchorRequesters) {
            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                content = listOf(
                    {
                        SegmentedListItem(
                            onClick = { showBottomSheet = true },
                            headlineContent = { Text(customText(CustomTextKey.SETTING_SEND_LOG)) },
                            leadingContent = {
                                IconTile(
                                    Icons.Filled.BugReport,
                                    customText(CustomTextKey.SETTING_SEND_LOG)
                                )
                            },
                        )
                    },
                    {
                        val aboutTitle = customText(CustomTextKey.PAGE_ABOUT)
                        SegmentedListItem(
                            onClick = actions.onOpenAbout,
                            headlineContent = { Text(aboutTitle) },
                            leadingContent = {
                                IconTile(
                                    Icons.Filled.Info,
                                    aboutTitle
                                )
                            },
                        )
                    }
                )
            )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (showBottomSheet) {
                SendLogBottomSheet(
                    onDismiss = { showBottomSheet = false },
                    snackbarHostState = snackBarHost,
                )
            }
            Spacer(modifier = Modifier.height(bottomInnerPadding))
        }
    }
}

@Composable
private fun SettingsAnchor(
    anchor: String,
    registry: MutableMap<String, BringIntoViewRequester>,
    content: @Composable () -> Unit,
) {
    val requester = remember { BringIntoViewRequester() }
    SideEffect { registry[anchor] = requester }
    // NOTE: this must be a Column, not a Box. A Box stacks all of its children at the
    // same position, and several anchors emit more than one section here (MODULE_BEHAVIOUR
    // holds the behaviour list + Sui status + Folk Mount + Module banner; BACKUP holds the
    // four columns emitted by BackupSettingsContent). With a Box those sections pile on
    // top of each other — the "Module banner" label over "Folk Mount" and the backup
    // action rows over the partition checkboxes (see screenshots 2026-11-18).
    Column(modifier = Modifier.fillMaxWidth().bringIntoViewRequester(requester)) {
        content()
    }
}
