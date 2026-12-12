package com.sukisu.ultra.ui.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.sukisu.ultra.Natives
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.LocalMainPagerState
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.bottombar.BottomBarDestination
import com.sukisu.ultra.ui.component.dialog.rememberConfirmDialog
import com.sukisu.ultra.ui.component.material.SegmentedColumn
import com.sukisu.ultra.ui.component.material.SegmentedListItem
import com.sukisu.ultra.ui.component.material.TonalCard
import com.sukisu.ultra.ui.component.statustag.StatusTag
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolPanel
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolSelection
import com.sukisu.ultra.ui.screen.kerneltools.KernelToolSusIcon
import com.sukisu.ultra.ui.theme.LocalCardBackgroundAlpha
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.CrashLogHelper
import com.sukisu.ultra.ui.util.CustomTextKey
import com.sukisu.ultra.ui.util.LocalCustomTexts
import com.sukisu.ultra.ui.util.customText
import com.sukisu.ultra.ui.util.drawPainterCover
import com.sukisu.ultra.ui.util.formatCustomText
import com.sukisu.ultra.ui.util.getRootShell
import com.sukisu.ultra.ui.util.getSuSFSStatus
import com.sukisu.ultra.ui.util.getSuSFSVersion
import com.sukisu.ultra.wallpaper.LocalFolkWallpaperTokens
import com.sukisu.ultra.wallpaper.WallpaperConfig
import com.topjohnwu.superuser.ShellUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * BentoUI home layout: MidoriSU's bento dashboard (midori01/KernelSU, GPL-3.0; ab624444c,
 * 3ab08a105, 5ac1ac135, 9df6dcbe0, 4a8d23978) on ZephyrSU's data.
 *
 * The composables follow MidoriSU's HomeMaterial.kt tile for tile: smart pill, status card, the
 * Superuser / Module count tiles, the quick kernel tool tile, the system health tile and the
 * "Hardware & System Specs" list with Copy Report. They read ZephyrSU's own [HomeUiState] and
 * helpers; nothing here has its own engine.
 *
 * MidoriSU replaces its whole home with the dashboard. Here it is one selectable home layout:
 * [BentoHomeContent] takes the place of the status card and stats row, [BentoHomeSpecs] takes
 * the place of the info card, and the notices the dashboard already carries (updates, root
 * warning, pending reboot, driver update) are not repeated by the shared cards.
 *
 * Fields the running kernel does not report (hook type, SuSFS version, driver name, OEM unlock
 * state) are simply not shown. Both UI modes draw the same Material 3 tiles; under Miuix they
 * are wrapped in [MiuixSkinMaterialTheme].
 */

private val BentoSpacing = 12.dp
private val BentoHeroShape = RoundedCornerShape(28.dp)
private val BentoTileShape = RoundedCornerShape(22.dp)
private val BentoPillShape = RoundedCornerShape(18.dp)

private const val PREF_SPECS_EXPANDED = "bento_specs_expanded"

/** Material 3 theme for the tiles: the app's own in Material mode, the Miuix skin's under Miuix. */
@Composable
private fun BentoTheme(content: @Composable () -> Unit) {
    when (LocalUiMode.current) {
        UiMode.Material -> content()
        UiMode.Miuix -> MiuixSkinMaterialTheme(content)
    }
}

/** Smart pill, status card and the four tiles. */
@Composable
internal fun BentoHomeContent(
    state: HomeUiState,
    actions: HomeActions,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    // Re-read the crash state when Home is shown again, e.g. after the Analyzer marked it read.
    var refreshTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refreshTick++ }
    val backStackSize = navigator.backStackSize()
    // Reads pstore through the root shell, so it stays off the main thread and off without root.
    val hasCrash by produceState(initialValue = false, state.isRootAvailable, refreshTick, backStackSize) {
        value = state.isRootAvailable && withContext(Dispatchers.IO) {
            runCatching { CrashLogHelper.hasUnreadCrash(context) }.getOrDefault(false)
        }
    }
    val oemUnlock by produceState(initialValue = "", state.isRootAvailable) {
        value = if (state.isRootAvailable) withContext(Dispatchers.IO) { loadOemUnlockState() } else ""
    }
    val onOpenCrashLog = { navigator.push(Route.CrashLog) }

    BentoTheme {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BentoSpacing),
        ) {
            BentoSmartPill(
                state = state,
                actions = actions,
                hasCrash = hasCrash,
                onOpenCrashLog = onOpenCrashLog,
            )
            BentoHeroCard(state = state, actions = actions, oemUnlock = oemUnlock)
            BentoTilesGrid(
                state = state,
                actions = actions,
                hasCrash = hasCrash,
                onOpenCrashLog = onOpenCrashLog,
            )
        }
    }
}

/** The "Hardware & System Specs" list; takes the place of the shared info card. */
@Composable
internal fun BentoHomeSpecs(
    state: HomeUiState,
    modifier: Modifier = Modifier,
) {
    val facts by produceState(initialValue = BentoKernelFacts(), state.ksuVersion, state.isRootAvailable) {
        value = withContext(Dispatchers.IO) { loadBentoKernelFacts(state) }
        // The kernel tool switcher offers SuSFS only when the running kernel reports it.
        KernelToolSelection.susfsSupported = value.susfsVersion.isNotEmpty()
    }
    BentoTheme {
        BentoDeviceSpecsCard(state = state, facts = facts, modifier = modifier.fillMaxWidth())
    }
}

/** Facts read outside [HomeUiState]; each stays blank when the device or kernel does not report it. */
private data class BentoKernelFacts(
    val hookType: String = "",
    val susfsVersion: String = "",
    val socInfo: String = "",
)

private fun loadBentoKernelFacts(state: HomeUiState): BentoKernelFacts {
    val socInfo = loadSocInfo()
    if (state.ksuVersion == null || !state.isRootAvailable) return BentoKernelFacts(socInfo = socInfo)
    val hookType = runCatching { Natives.getHookType() }.getOrNull().orEmpty().trim()
        .takeUnless { it.equals("Unknown", ignoreCase = true) || it == "N/A" }.orEmpty()
    val susfsVersion = runCatching {
        if (getSuSFSStatus().equals("true", ignoreCase = true)) getSuSFSVersion().trim() else ""
    }.getOrDefault("")
    return BentoKernelFacts(hookType = hookType, susfsVersion = susfsVersion, socInfo = socInfo)
}

/** "Mediatek MT6878"-style SoC name from the system properties, or blank. */
private fun loadSocInfo(): String = runCatching {
    val clazz = Class.forName("android.os.SystemProperties")
    val method = clazz.getMethod("get", String::class.java, String::class.java)
    val manufacturer = (method.invoke(null, "ro.soc.manufacturer", "") as? String)?.trim().orEmpty()
    val model = (method.invoke(null, "ro.soc.model", "") as? String)?.trim().orEmpty()
    listOf(manufacturer, model).filter { it.isNotEmpty() }.joinToString(" ")
}.getOrDefault("")

/** "Unlocked", "Locked", or blank when the device does not tell. Needs the root shell. */
private fun loadOemUnlockState(): String = runCatching {
    val result = ShellUtils.fastCmd(
        getRootShell(),
        "dumpsys persistent_data_block 2>/dev/null | grep 'OEM unlock state' | awk '{print \$NF}'",
    ).trim()
    when (result) {
        "true" -> "Unlocked"
        "false" -> "Locked"
        else -> ""
    }
}.getOrDefault("")

private fun Int.toRoman(): String {
    if (this <= 0) return "N"
    val values = intArrayOf(100, 90, 50, 40, 10, 9, 5, 4, 1)
    val symbols = arrayOf("C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
    var num = this
    return buildString {
        for (i in values.indices) {
            while (num >= values[i]) {
                append(symbols[i])
                num -= values[i]
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, content: String, toastRes: Int) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, content))
    // Android 13+ shows its own clipboard confirmation.
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
        Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
    }
}

private data class BentoPillData(
    val icon: ImageVector,
    val text: String,
    val containerColor: Color,
    val contentColor: Color,
    val onClick: (() -> Unit)? = null,
)

/** The user's custom text for [key] when one is set (Settings > Custom text), [default] otherwise. */
@Composable
private fun bentoText(key: CustomTextKey, default: String, vararg args: Any): String {
    val custom = LocalCustomTexts.current[key.key]
    return if (custom.isNullOrBlank()) default else formatCustomText(custom, args.toList())
}

/**
 * The lines above the status card, one per thing that needs attention, most urgent first:
 * panic, root warning, manager update, CI build, driver update. Hidden when there is nothing.
 */
@Composable
private fun BentoSmartPill(
    state: HomeUiState,
    actions: HomeActions,
    hasCrash: Boolean,
    onOpenCrashLog: () -> Unit,
) {
    val hasRootWarn = state.showRootWarning
    val hasAppUpdate = state.checkUpdateEnabled && state.hasUpdate
    val ciInfo = state.ciLatestVersionInfo
    val hasCiUpdate = state.checkUpdateEnabled && state.checkCiUpdateEnabled &&
        ciInfo.versionCode > state.currentManagerVersionCode
    // The loaded LKM driver is older than the one this manager carries.
    val hasDriverUpdate = !state.hideHomeWarnings && state.showLkmUpdate && state.showFullStatus
    // The health tile shows the panic first, so pending reboots move up here while one is unread.
    val pending = state.pendingReboot
    val hasPendingPill = hasCrash && pending.isNotEmpty()

    val updateDialog = rememberConfirmDialog(onConfirm = { actions.onReleaseUpdateClick() })
    val ciDialog = rememberConfirmDialog(onConfirm = actions.onCiUpdateClick)
    val showPendingRebootDialog = rememberPendingRebootDialog(pending)
    val changelogTitle = stringResource(R.string.module_changelog)
    val updateText = stringResource(R.string.module_update)

    val pills = buildList {
        if (hasCrash) {
            add(
                BentoPillData(
                    icon = Icons.Rounded.BugReport,
                    text = stringResource(R.string.bento_smart_pill_panic),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = onOpenCrashLog,
                )
            )
        }
        if (hasRootWarn) {
            add(
                BentoPillData(
                    icon = Icons.Rounded.Warning,
                    text = customText(CustomTextKey.HOME_WARN_ROOT_FAILED),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = null,
                )
            )
        }
        if (hasAppUpdate) {
            add(
                BentoPillData(
                    icon = Icons.Rounded.SystemUpdate,
                    text = bentoText(
                        CustomTextKey.HOME_UPDATE_NEW_VERSION,
                        stringResource(
                            R.string.bento_smart_pill_update,
                            state.latestVersionInfo.versionCode.toString(),
                        ),
                        state.latestVersionInfo.versionCode,
                    ),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        when {
                            state.ciUpdateBusy -> Unit
                            state.latestVersionInfo.changelog.isEmpty() -> actions.onReleaseUpdateClick()
                            else -> updateDialog.showConfirm(
                                title = changelogTitle,
                                content = state.latestVersionInfo.changelog,
                                markdown = true,
                                confirm = updateText,
                            )
                        }
                    },
                )
            )
        }
        if (hasCiUpdate) {
            add(
                BentoPillData(
                    icon = Icons.Rounded.SystemUpdate,
                    text = if (state.ciUpdateBusy) {
                        bentoText(
                            CustomTextKey.HOME_CI_UPDATE_BUSY,
                            stringResource(R.string.bento_smart_pill_ci_busy),
                        )
                    } else {
                        bentoText(
                            CustomTextKey.HOME_CI_UPDATE_AVAILABLE,
                            stringResource(R.string.bento_smart_pill_ci_update, ciInfo.versionCode.toString()),
                            ciInfo.versionCode,
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        if (!state.ciUpdateBusy) {
                            if (ciInfo.changelog.isEmpty()) {
                                actions.onCiUpdateClick()
                            } else {
                                ciDialog.showConfirm(
                                    title = changelogTitle,
                                    content = ciInfo.changelog,
                                    markdown = true,
                                    confirm = updateText,
                                )
                            }
                        }
                    },
                )
            )
        }
        if (hasDriverUpdate) {
            add(
                BentoPillData(
                    icon = Icons.Rounded.SystemUpdate,
                    text = bentoText(
                        CustomTextKey.HOME_WARN_LKM_UPDATE,
                        stringResource(
                            R.string.bento_smart_pill_driver_update,
                            state.currentManagerVersionCode.toString(),
                        ),
                    ),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = actions.onInstallClick,
                )
            )
        }
        if (hasPendingPill) {
            add(
                BentoPillData(
                    icon = Icons.Rounded.RestartAlt,
                    text = stringResource(R.string.pending_reboot_card_title, pending.size),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = showPendingRebootDialog,
                )
            )
        }
    }

    AnimatedVisibility(
        visible = pills.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = shrinkVertically() + fadeOut(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pills.forEach { pillData -> BentoPill(pillData) }
        }
    }
}

@Composable
private fun BentoPill(pillData: BentoPillData) {
    TonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = BentoPillShape,
        containerColor = pillData.containerColor,
        contentColor = pillData.contentColor,
        onClick = pillData.onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = pillData.icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = pillData.contentColor,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = pillData.text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (pillData.onClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = pillData.contentColor.copy(alpha = 0.7f),
                )
            }
        }
    }
}

/** The wide status card: state, version, working-mode tags, and the way into the installer. */
@Composable
private fun BentoHeroCard(
    state: HomeUiState,
    actions: HomeActions,
    oemUnlock: String,
) {
    val ksuActive = state.ksuVersion != null
    // Same rule as CircleUI: any kernel new enough to carry the driver gets the Install entry.
    val notInstalled = !ksuActive && state.kernelVersion.isSupported()

    val workingMode = when {
        !ksuActive -> ""
        !state.kernelVersion.isGKI() ->
            if (Build.SUPPORTED_64_BIT_ABIS.isEmpty()) "BUILT-IN <32-BIT>" else "BUILT-IN <NON-GKI>"
        state.lkmMode == true -> "LKM <GKI>"
        state.lkmMode == false -> "BUILT-IN <GKI>"
        else -> ""
    }

    // The home card photo (Settings > Home card image), when one is set, covers the card.
    val cardImagePainter = state.homeCardImagePath.takeIf { it.isNotEmpty() }?.let { path ->
        rememberAsyncImagePainter(
            model = ImageRequest.Builder(LocalContext.current)
                .data(File(path))
                .crossfade(true)
                .build(),
            contentScale = ContentScale.Crop,
        )
    }
    val hasPhoto = cardImagePainter != null

    val containerColor = when {
        ksuActive -> MaterialTheme.colorScheme.secondaryContainer
        notInstalled -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (hasPhoto) Color.White else contentColorFor(containerColor)
    val canClickCard = !state.isLateLoadMode && (ksuActive || notInstalled)
    // The home card photo settings, as on the CircleUI card: they only apply while it works.
    val hideStatusText = ksuActive && hasPhoto && state.hideHomeCardStatusText
    val hideDecoration = ksuActive && hasPhoto && state.hideHomeCardDecoration
    // The Working-card opacity slider (Settings > Wallpaper > Work card), as on the CircleUI
    // card: it multiplies the alpha the card already has, so the default 1.0 changes nothing.
    val workCardOpacity = WallpaperConfig.workingCardOpacity
    val cardBackgroundAlpha = LocalCardBackgroundAlpha.current

    CompositionLocalProvider(LocalCardBackgroundAlpha provides cardBackgroundAlpha * workCardOpacity) {
        TonalCard(
            modifier = if (cardImagePainter != null) {
                Modifier
                    .fillMaxWidth()
                    .clip(BentoHeroShape)
                    .drawPainterCover(cardImagePainter)
            } else {
                Modifier.fillMaxWidth()
            },
            shape = BentoHeroShape,
            containerColor = if (hasPhoto) {
                Color.Transparent
            } else {
                containerColor.copy(alpha = containerColor.alpha * workCardOpacity)
            },
            contentColor = contentColor,
            onClick = if (canClickCard) actions.onInstallClick else null,
        ) {
            // The tags and buttons inside keep the normal card alpha.
            CompositionLocalProvider(LocalCardBackgroundAlpha provides cardBackgroundAlpha) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // A dark veil keeps the status text readable on any photo.
                        .then(if (hasPhoto) Modifier.background(Color.Black.copy(alpha = 0.35f)) else Modifier)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val statusIcon = when {
                                ksuActive -> Icons.Rounded.CheckCircle
                                notInstalled -> Icons.Rounded.Warning
                                else -> Icons.Rounded.Block
                            }
                            val statusIconTint = when {
                                hasPhoto -> Color.White
                                ksuActive -> MaterialTheme.colorScheme.primary
                                notInstalled -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.error
                            }

                            if (!hideDecoration) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(color = statusIconTint.copy(alpha = 0.14f), shape = CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp),
                                        tint = statusIconTint,
                                    )
                                }

                                Spacer(Modifier.width(14.dp))
                            }

                            if (!hideStatusText) Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = when {
                                            ksuActive -> customText(CustomTextKey.HOME_STATUS_WORKING)
                                            notInstalled -> stringResource(R.string.home_not_installed)
                                            else -> stringResource(R.string.home_unsupported)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor,
                                    )
                                    if (oemUnlock.isNotEmpty()) {
                                        Spacer(Modifier.width(8.dp))
                                        val unlocked = oemUnlock == "Unlocked"
                                        Icon(
                                            imageVector = if (unlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                            contentDescription = stringResource(
                                                if (unlocked) R.string.bento_oem_unlocked else R.string.bento_oem_locked
                                            ),
                                            modifier = Modifier.size(18.dp),
                                            tint = contentColor.copy(alpha = 0.6f),
                                        )
                                    }
                                }

                                if (ksuActive) {
                                    val uapi = state.kernelUAPIVersion?.toRoman() ?: "N"
                                    Text(
                                        text = stringResource(R.string.home_working_version, "${state.ksuVersion}-$uapi"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = contentColor.copy(alpha = 0.75f),
                                    )
                                } else {
                                    Text(
                                        text = if (notInstalled) {
                                            customText(CustomTextKey.HOME_STATUS_INSTALL_HINT)
                                        } else {
                                            stringResource(R.string.home_unsupported_reason)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = contentColor.copy(alpha = 0.75f),
                                    )
                                }
                            }
                        }

                        if (ksuActive &&
                            (workingMode.isNotEmpty() || state.showCustomLkmBadge || state.isSafeMode || state.isLateLoadMode)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (workingMode.isNotEmpty()) {
                                    StatusTag(
                                        label = workingMode,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        backgroundColor = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (state.showCustomLkmBadge) {
                                    StatusTag(
                                        label = customText(CustomTextKey.HOME_TAG_LKM),
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    )
                                }
                                if (state.isSafeMode) {
                                    StatusTag(
                                        label = customText(CustomTextKey.HOME_TAG_SAFEMODE),
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        backgroundColor = MaterialTheme.colorScheme.errorContainer,
                                    )
                                }
                                if (state.isLateLoadMode) {
                                    StatusTag(
                                        label = stringResource(R.string.jailbreak_mode),
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        backgroundColor = MaterialTheme.colorScheme.errorContainer,
                                    )
                                }
                            }
                        }

                        if (notInstalled && state.isSELinuxPermissive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = actions.onJailbreakClick,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(stringResource(R.string.home_jailbreak))
                                }
                            }
                        }
                    }

                    if (canClickCard) {
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(color = contentColor.copy(alpha = 0.12f), shape = CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = contentColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The 38dp round icon holder every tile starts with. */
@Composable
private fun BentoTileIcon(
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .background(color = background, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Title and one-line summary at the bottom of a tile. */
@Composable
private fun BentoTileLabels(
    title: String,
    summary: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    summaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = summaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A count tile: icon and number on top, name and summary below. */
@Composable
private fun BentoCountTile(
    icon: ImageVector,
    count: Int?,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TonalCard(
        modifier = modifier
            .heightIn(min = 106.dp)
            .fillMaxHeight(),
        shape = BentoTileShape,
        containerColor = MaterialTheme.colorScheme.surfaceBright,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BentoTileIcon {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    // The counts come through the root shell; a dash stands in until they load.
                    text = count?.toString() ?: "–",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            BentoTileLabels(title = title, summary = summary)
        }
    }
}

@Composable
private fun BentoTilesGrid(
    state: HomeUiState,
    actions: HomeActions,
    hasCrash: Boolean,
    onOpenCrashLog: () -> Unit,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    // The count pages need the ZephyrSU kernel; the kernel tools and crash log only the root shell.
    val countsAvailable = Natives.isFullFeatured() && state.isRootAvailable
    val toolsAvailable = state.isRootAvailable
    if (!countsAvailable && !toolsAvailable) return
    val mainPagerState = LocalMainPagerState.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BentoSpacing),
    ) {
        // Row 1: Superuser and Module counts.
        if (countsAvailable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(BentoSpacing),
            ) {
                BentoCountTile(
                    icon = Icons.Rounded.Security,
                    count = state.superuserCount,
                    title = customText(CustomTextKey.HOME_STATS_SUPERUSER),
                    summary = stringResource(R.string.bento_active_superusers),
                    onClick = actions.onSuperuserClick,
                    modifier = Modifier.weight(1f),
                )
                BentoCountTile(
                    icon = Icons.Rounded.Extension,
                    count = state.moduleCount,
                    title = customText(CustomTextKey.HOME_STATS_MODULE),
                    summary = stringResource(R.string.bento_active_modules),
                    onClick = actions.onModuleClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Row 2: quick kernel tool and system health.
        if (toolsAvailable) {
            val currentTool = KernelToolSelection.current
            val onCycleKernelTool: (Boolean) -> Unit = { forward ->
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                KernelToolSelection.cycle(context, forward)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(BentoSpacing),
            ) {
                TonalCard(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 106.dp)
                        .fillMaxHeight(),
                    shape = BentoTileShape,
                    containerColor = MaterialTheme.colorScheme.surfaceBright,
                    onClick = { navigator.push(currentTool.route) },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BentoTileIcon {
                                AnimatedContent(
                                    targetState = currentTool,
                                    transitionSpec = {
                                        (fadeIn(animationSpec = tween(220, delayMillis = 50)) +
                                            scaleIn(initialScale = 0.92f, animationSpec = tween(220, delayMillis = 50)))
                                            .togetherWith(fadeOut(animationSpec = tween(120)))
                                    },
                                    label = "BentoKernelToolIcon",
                                ) { tool ->
                                    Icon(
                                        imageVector = tool.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            // Up / down switcher: tap an arrow or drag over it to change the tool.
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(11.dp),
                                    )
                                    .pointerInput(currentTool) {
                                        var totalDragY = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { totalDragY = 0f },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                totalDragY += dragAmount
                                            },
                                            onDragEnd = {
                                                val threshold = 12.dp.toPx()
                                                if (totalDragY < -threshold) {
                                                    onCycleKernelTool(true)
                                                } else if (totalDragY > threshold) {
                                                    onCycleKernelTool(false)
                                                }
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceEvenly,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clickable { onCycleKernelTool(false) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = stringResource(R.string.bento_kernel_tool_previous),
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clickable { onCycleKernelTool(true) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = stringResource(R.string.bento_kernel_tool_next),
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Column {
                            AnimatedContent(
                                targetState = currentTool,
                                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                                label = "BentoKernelToolTitle",
                            ) { tool ->
                                Text(
                                    text = stringResource(tool.label),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = stringResource(R.string.bento_kernel_tool),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                val pending = state.pendingReboot
                val hasPending = !hasCrash && pending.isNotEmpty()
                val showPendingRebootDialog = rememberPendingRebootDialog(pending)
                TonalCard(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 106.dp)
                        .fillMaxHeight(),
                    shape = BentoTileShape,
                    containerColor = if (hasCrash) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceBright
                    },
                    onClick = { if (hasPending) showPendingRebootDialog() else onOpenCrashLog() },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BentoTileIcon(
                                background = when {
                                    hasCrash -> MaterialTheme.colorScheme.errorContainer
                                    hasPending -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            ) {
                                Icon(
                                    imageVector = when {
                                        hasCrash -> Icons.Rounded.BugReport
                                        hasPending -> Icons.Rounded.RestartAlt
                                        else -> Icons.Rounded.CheckCircle
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = when {
                                        hasCrash -> MaterialTheme.colorScheme.error
                                        hasPending -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                )
                            }

                            if (hasCrash) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.error,
                                ) {
                                    Text(
                                        text = stringResource(R.string.bento_panic_badge),
                                        color = MaterialTheme.colorScheme.onError,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            } else if (hasPending) {
                                Text(
                                    text = pending.size.toString(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        BentoTileLabels(
                            title = when {
                                hasCrash -> stringResource(R.string.bento_crash_detected)
                                hasPending -> stringResource(R.string.bento_pending_reboot_title)
                                else -> stringResource(R.string.bento_system_healthy)
                            },
                            summary = when {
                                hasCrash -> stringResource(R.string.bento_view_panic)
                                hasPending -> stringResource(R.string.bento_pending_reboot_desc)
                                else -> stringResource(R.string.bento_no_crashes)
                            },
                            titleColor = if (hasCrash) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            summaryColor = when {
                                hasCrash -> MaterialTheme.colorScheme.error
                                hasPending -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        // Row 3: KPM modules, only on kernels that support KPM. One wide tile keeps the 2x2 above.
        val kpmCount = state.kpmCount
        if (countsAvailable && kpmCount != null) {
            val kpmTabShown = BottomBarDestination.Kpm in mainPagerState.destinations
            TonalCard(
                modifier = Modifier.fillMaxWidth(),
                shape = BentoTileShape,
                containerColor = MaterialTheme.colorScheme.surfaceBright,
                onClick = if (kpmTabShown) {
                    { mainPagerState.animateToDestination(BottomBarDestination.Kpm) }
                } else {
                    null
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BentoTileIcon {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        BentoTileLabels(
                            title = stringResource(R.string.kpm_title),
                            summary = stringResource(R.string.bento_loaded_kpm),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = kpmCount.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** One spec: what it is called, its value, and the icon in front of it. */
private class BentoSpec(
    val key: String,
    val label: String,
    val value: String,
    val expandedOnly: Boolean,
    val icon: @Composable () -> Unit,
)

/** The specs list: four rows always, the rest behind Expand; a tap copies a row. */
@Composable
private fun BentoDeviceSpecsCard(
    state: HomeUiState,
    facts: BentoKernelFacts,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var isExpanded by rememberSaveable { mutableStateOf(prefs.getBoolean(PREF_SPECS_EXPANDED, false)) }
    val systemInfo = state.systemInfo

    val selinuxDisplay = when (systemInfo.selinuxStatus) {
        "Enforcing" -> stringResource(R.string.selinux_status_enforcing)
        "Permissive" -> stringResource(R.string.selinux_status_permissive)
        "Disabled" -> stringResource(R.string.selinux_status_disabled)
        else -> stringResource(R.string.selinux_status_unknown)
    }
    val seccompDisplay = when (systemInfo.seccompStatus) {
        -1 -> stringResource(R.string.seccomp_status_not_supported)
        0 -> stringResource(R.string.seccomp_status_disabled)
        1 -> stringResource(R.string.seccomp_status_strict)
        2 -> stringResource(R.string.seccomp_status_filter)
        else -> stringResource(R.string.seccomp_status_unknown)
    }
    val hookDisplay = when (facts.hookType) {
        "Manual" -> stringResource(R.string.manual_hook)
        "Inline" -> stringResource(R.string.inline_hook)
        "Tracepoint" -> stringResource(R.string.tracepoint_hook)
        else -> facts.hookType
    }
    val codename = when (Build.VERSION.SDK_INT) {
        37 -> "Cinnamon Bun"
        36 -> "Baklava"
        35 -> "Vanilla Ice Cream"
        34 -> "Upside Down Cake"
        33 -> "Tiramisu"
        32 -> "Snow Cone v2"
        31 -> "Snow Cone"
        30 -> "Red Velvet Cake"
        29 -> "Q"
        else -> ""
    }
    val androidVersion = buildString {
        append(Build.VERSION.RELEASE)
        if (codename.isNotEmpty()) {
            append(" ($codename, SDK ${Build.VERSION.SDK_INT})")
        } else {
            append(" (SDK ${Build.VERSION.SDK_INT})")
        }
        Build.VERSION.SECURITY_PATCH.takeIf { it.isNotBlank() }?.let { append(" • SPL $it") }
    }
    val modelText = if (facts.socInfo.isNotEmpty()) {
        "${systemInfo.deviceModel} (${facts.socInfo})"
    } else {
        systemInfo.deviceModel
    }
    val mountValue = homeMountValue(state.mount)
    val driverVersionLabel = customText(CustomTextKey.HOME_INFO_KERNEL_FULL)

    val specs = buildList {
        add(BentoSpec("model", customText(CustomTextKey.HOME_INFO_DEVICE_MODEL), modelText, false) {
            Icon(Icons.Filled.Smartphone, null)
        })
        add(BentoSpec("kernel", customText(CustomTextKey.HOME_INFO_KERNEL), systemInfo.kernelVersion, false) {
            Icon(Icons.Filled.DeveloperBoard, null)
        })
        add(BentoSpec("android", stringResource(R.string.bento_android), androidVersion, false) {
            Icon(Icons.Outlined.Android, null)
        })
        add(BentoSpec("manager", customText(CustomTextKey.HOME_INFO_MANAGER_VERSION), systemInfo.managerVersion, false) {
            Icon(
                painter = painterResource(R.drawable.ic_launcher_monochrome),
                contentDescription = null,
                modifier = Modifier
                    .size(24.dp)
                    .wrapContentSize(unbounded = true)
                    .requiredSize(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        })
        add(BentoSpec("fingerprint", customText(CustomTextKey.HOME_INFO_FINGERPRINT), systemInfo.fingerprint, true) {
            Icon(Icons.Filled.Fingerprint, null)
        })
        if (state.showFullStatus) {
            systemInfo.kernelFullVersion?.takeIf { it.isNotBlank() }?.let { full ->
                add(BentoSpec("driver", driverVersionLabel, full, true) {
                    Icon(Icons.Outlined.Tag, null)
                })
            }
            if (hookDisplay.isNotEmpty()) {
                add(BentoSpec("hook", customText(CustomTextKey.HOME_INFO_HOOK_TYPE), hookDisplay, true) {
                    Icon(Icons.Outlined.Link, null)
                })
            }
        }
        add(BentoSpec("selinux", customText(CustomTextKey.HOME_INFO_SELINUX), selinuxDisplay, true) {
            Icon(Icons.Filled.Security, null)
        })
        add(BentoSpec("seccomp", customText(CustomTextKey.HOME_INFO_SECCOMP), seccompDisplay, true) {
            Icon(Icons.Filled.FilterList, null)
        })
        if (state.showFullStatus) {
            if (facts.susfsVersion.isNotEmpty()) {
                add(BentoSpec("susfs", stringResource(R.string.home_susfs_version), facts.susfsVersion, true) {
                    Icon(KernelToolSusIcon, null)
                })
            }
            systemInfo.zygiskImplementation?.takeIf { it.isNotBlank() }?.let { zygisk ->
                add(BentoSpec("zygisk", customText(CustomTextKey.HOME_INFO_ZYGISK), zygisk, true) {
                    Icon(Icons.Outlined.Hub, null)
                })
            }
            if (mountValue != null) {
                add(BentoSpec("mount", stringResource(R.string.home_mount_implementation), mountValue, true) {
                    Icon(Icons.Outlined.Layers, null)
                })
            }
        }
    }
    val reportTitle = stringResource(R.string.bento_report_title)
    val statusLine = state.ksuVersion?.let { version ->
        val uapi = state.kernelUAPIVersion?.toRoman() ?: "N"
        "$version-$uapi"
    }
    val statusLabel = stringResource(R.string.bento_report_driver)

    // Over a wallpaper the heading sits on the shared group material; without one nothing is added.
    val headingColor = LocalFolkWallpaperTokens.current?.group?.contentColor ?: MaterialTheme.colorScheme.onSurface
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KernelToolPanel(
            modifier = Modifier.fillMaxWidth(),
            innerPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.bento_device_specs),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = headingColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )

                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        val report = buildString {
                            appendLine("### $reportTitle")
                            if (statusLine != null) appendLine("- **$statusLabel**: $statusLine")
                            specs.forEach { spec -> appendLine("- **${spec.label}**: ${spec.value}") }
                        }
                        copyToClipboard(context, reportTitle, report, R.string.bento_report_copied)
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.bento_copy_report),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }

        SegmentedColumn(modifier = Modifier.fillMaxWidth()) {
            specs.forEach { spec ->
                item(key = spec.key, visible = !spec.expandedOnly || isExpanded) {
                    SegmentedListItem(
                        onClick = { copyToClipboard(context, spec.label, spec.value, R.string.bento_copied) },
                        headlineContent = { Text(spec.label) },
                        supportingContent = { Text(spec.value) },
                        leadingContent = spec.icon,
                    )
                }
            }

            item(key = "toggle") {
                SegmentedListItem(
                    onClick = {
                        val next = !isExpanded
                        isExpanded = next
                        prefs.edit().putBoolean(PREF_SPECS_EXPANDED, next).apply()
                    },
                    headlineContent = {
                        Text(
                            text = stringResource(if (isExpanded) R.string.collapse else R.string.expand),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    trailingContent = {
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
            }
        }
    }
}
