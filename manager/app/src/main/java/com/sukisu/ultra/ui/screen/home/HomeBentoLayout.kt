package com.sukisu.ultra.ui.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.sukisu.ultra.Natives
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.component.dialog.rememberConfirmDialog
import com.sukisu.ultra.ui.component.statustag.StatusTag
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.theme.FolkType
import com.sukisu.ultra.ui.util.CrashLogHelper
import com.sukisu.ultra.ui.util.drawPainterCover
import com.sukisu.ultra.ui.util.getSuSFSStatus
import com.sukisu.ultra.ui.util.getSuSFSVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Bento home layout, after MidoriSU's bento dashboard (midori01/KernelSU, 3ab08a1 and ab62444).
 *
 * MidoriSU replaces its whole home with the dashboard. Here it is one more selectable home
 * layout next to CircleUI and GridUI: it only replaces the status card and the stats row, and
 * the warnings, info card and links below stay the ones every layout shares. The tiles are
 * written with ZephyrSU's own [HomeCard] and count cards and are Material3 in both UI modes,
 * the same as the grid layout.
 *
 * Also after MidoriSU's dashboard: the smart pill above the status tile, the crash state on the
 * System health tile, the home card photo on the status tile and the device card with Copy
 * report. Hook type and SUSFS version appear only when the running kernel reports them.
 */

private val BentoSpacing = 12.dp

@Composable
internal fun BentoHomeContent(
    state: HomeUiState,
    actions: HomeActions,
) {
    val navigator = LocalNavigator.current
    val countsAvailable = Natives.isFullFeatured() && state.isRootAvailable
    val context = LocalContext.current
    // Reads pstore through the root shell, so it stays off the main thread and off without root.
    val hasCrash by produceState(initialValue = false, state.isRootAvailable) {
        value = state.isRootAvailable && withContext(Dispatchers.IO) {
            runCatching { CrashLogHelper.hasUnreadCrash(context) }.getOrDefault(false)
        }
    }
    val kernelFacts by produceState(initialValue = BentoKernelFacts(), state.ksuVersion, state.isRootAvailable) {
        value = withContext(Dispatchers.IO) { loadBentoKernelFacts(state) }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BentoSpacing),
    ) {
        BentoSmartPill(
            state = state,
            actions = actions,
            hasCrash = hasCrash,
            onOpenCrashLog = { navigator.push(Route.CrashLog) },
        )
        BentoHeroCard(state = state, actions = actions)
        CountCardPair(
            superuserCount = state.superuserCount ?: 0,
            moduleEnabledCount = state.moduleCount ?: 0,
            onOpenSuperUser = actions.onSuperuserClick,
            onOpenModule = actions.onModuleClick,
            layout = CountCardLayout.Horizontal,
            pairSpacing = BentoSpacing,
            emphasis = CountCardEmphasis.Value,
            available = countsAvailable,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(BentoSpacing),
        ) {
            BentoTile(
                icon = Icons.Outlined.Build,
                title = stringResource(R.string.kernel_tools_title),
                summary = stringResource(R.string.bento_kernel_tools_summary),
                onClick = { navigator.push(Route.KernelTools) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            BentoTile(
                icon = if (hasCrash) Icons.Rounded.BugReport else Icons.Outlined.MonitorHeart,
                title = stringResource(
                    if (hasCrash) R.string.bento_crash_detected else R.string.bento_system_health
                ),
                summary = stringResource(
                    if (hasCrash) R.string.bento_view_crash else R.string.bento_system_health_summary
                ),
                onClick = { navigator.push(Route.CrashLog) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                containerColor = if (hasCrash) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceBright
                },
            )
        }
        BentoDeviceCard(state = state, facts = kernelFacts)
    }
}

/** Hook type and SUSFS version as the running kernel reports them; blank when it does not. */
private data class BentoKernelFacts(
    val hookType: String = "",
    val susfsVersion: String = "",
)

private fun loadBentoKernelFacts(state: HomeUiState): BentoKernelFacts {
    if (state.ksuVersion == null || !state.isRootAvailable) return BentoKernelFacts()
    val hookType = runCatching { Natives.getHookType() }.getOrNull().orEmpty().trim()
        .takeUnless { it.equals("Unknown", ignoreCase = true) || it == "N/A" }.orEmpty()
    val susfsVersion = runCatching {
        if (getSuSFSStatus().equals("true", ignoreCase = true)) getSuSFSVersion().trim() else ""
    }.getOrDefault("")
    return BentoKernelFacts(hookType = hookType, susfsVersion = susfsVersion)
}

/** One line above the status tile for the thing that needs attention first; hidden otherwise. */
@Composable
private fun BentoSmartPill(
    state: HomeUiState,
    actions: HomeActions,
    hasCrash: Boolean,
    onOpenCrashLog: () -> Unit,
) {
    val hasUpdate = state.checkUpdateEnabled && state.hasUpdate
    if (!hasCrash && !hasUpdate) return
    val updateDialog = rememberConfirmDialog(onConfirm = { actions.onReleaseUpdateClick() })
    val changelogTitle = stringResource(R.string.module_changelog)
    val updateText = stringResource(R.string.module_update)
    val containerColor = if (hasCrash) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    HomeCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = containerColor,
        contentColor = contentColorFor(containerColor),
        onClick = {
            when {
                hasCrash -> onOpenCrashLog()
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
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (hasCrash) Icons.Rounded.BugReport else Icons.Rounded.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = if (hasCrash) {
                    stringResource(R.string.bento_smart_pill_crash)
                } else {
                    stringResource(R.string.bento_smart_pill_update, state.latestVersionInfo.versionCode.toString())
                },
                style = FolkType.Summary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Device and system facts at a glance, with one button that copies them as a text report. */
@Composable
private fun BentoDeviceCard(
    state: HomeUiState,
    facts: BentoKernelFacts,
) {
    val context = LocalContext.current
    val info = state.systemInfo
    val android = buildString {
        append(Build.VERSION.RELEASE)
        append(" (API ").append(Build.VERSION.SDK_INT).append(')')
        Build.VERSION.SECURITY_PATCH.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
    }
    val rows = buildList {
        add(stringResource(R.string.home_device_model) to info.deviceModel)
        add(stringResource(R.string.bento_android) to android)
        add(stringResource(R.string.home_kernel) to info.kernelVersion)
        add(stringResource(R.string.home_selinux_status) to info.selinuxStatus)
        if (facts.hookType.isNotEmpty()) add(stringResource(R.string.bento_hook_type) to facts.hookType)
        if (facts.susfsVersion.isNotEmpty()) add(stringResource(R.string.home_susfs_version) to facts.susfsVersion)
    }
    val reportTitle = stringResource(R.string.bento_report_title)
    val reportCopied = stringResource(R.string.bento_report_copied)
    val managerLabel = stringResource(R.string.home_manager_version)
    val fingerprintLabel = stringResource(R.string.home_fingerprint)
    val versionLabel = state.ksuVersion?.let { version ->
        listOf(version.toString(), state.workingModeLabel).filter { it.isNotEmpty() }.joinToString(" ")
    }

    HomeCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.bento_device_specs),
                    style = FolkType.Summary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = {
                        val report = buildString {
                            appendLine(reportTitle)
                            versionLabel?.let { appendLine("ZephyrSU: $it") }
                            appendLine("$managerLabel: ${info.managerVersion}")
                            rows.forEach { (label, value) -> appendLine("$label: $value") }
                            append("$fingerprintLabel: ${info.fingerprint}")
                        }
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText(reportTitle, report))
                        // Android 13+ shows its own clipboard confirmation.
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                            Toast.makeText(context, reportCopied, Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.bento_copy_report),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            rows.forEach { (label, value) ->
                Column(modifier = Modifier.padding(end = 10.dp)) {
                    Text(text = label, style = FolkType.Caption)
                    Text(text = value, style = FolkType.Summary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The wide status tile: state, working mode and versions, with the status icon in the corner. */
@Composable
private fun BentoHeroCard(
    state: HomeUiState,
    actions: HomeActions,
) {
    val ksuActive = state.ksuVersion != null
    val notInstalled = !ksuActive && state.kernelVersion.isGKI()
    val containerColor = when {
        ksuActive -> MaterialTheme.colorScheme.primaryContainer
        notInstalled -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceBright
    }
    // The home card photo (Settings > Home card image), when one is set, covers the tile.
    val cardImagePainter = state.homeCardImagePath.takeIf { it.isNotEmpty() }?.let { path ->
        rememberAsyncImagePainter(
            model = ImageRequest.Builder(LocalContext.current)
                .data(File(path))
                .crossfade(true)
                .build(),
            contentScale = ContentScale.Crop,
        )
    }
    val contentColor = if (cardImagePainter != null) Color.White else contentColorFor(containerColor)
    val statusIcon = when {
        ksuActive -> Icons.Rounded.CheckCircle
        notInstalled -> Icons.Rounded.Warning
        else -> Icons.Rounded.Block
    }
    val statusTitle = when {
        ksuActive -> stringResource(R.string.home_working)
        notInstalled -> stringResource(R.string.home_not_installed)
        else -> stringResource(R.string.home_unsupported)
    }
    val workingMode = state.workingModeLabel

    HomeCard(
        modifier = if (cardImagePainter != null) {
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .drawPainterCover(cardImagePainter)
        } else {
            Modifier.fillMaxWidth()
        },
        containerColor = if (cardImagePainter != null) Color.Transparent else containerColor,
        contentColor = contentColor,
        onClick = { if (!state.isLateLoadMode) actions.onInstallClick() },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                // A dark veil keeps the status text readable on any photo.
                .then(if (cardImagePainter != null) Modifier.background(Color.Black.copy(alpha = 0.35f)) else Modifier)
                .padding(18.dp),
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = statusTitle,
                tint = contentColor,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(44.dp),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = statusTitle, style = FolkType.Title)
                if (ksuActive) {
                    Text(
                        text = stringResource(R.string.bento_version, state.ksuVersion.toString()),
                        style = FolkType.Summary,
                    )
                    if (workingMode.isNotEmpty()) {
                        StatusTag(
                            label = workingMode,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            backgroundColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = state.systemInfo.kernelVersion,
                    style = FolkType.Caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** One square-ish action tile: icon on top, title and a one-line summary under it. */
@Composable
private fun BentoTile(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceBright,
) {
    HomeCard(
        modifier = modifier,
        containerColor = containerColor,
        contentColor = contentColorFor(containerColor),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Text(text = title, style = FolkType.Summary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = summary, style = FolkType.Caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
