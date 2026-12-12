package com.sukisu.ultra.ui.screen.home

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
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.Natives
import com.sukisu.ultra.R
import com.sukisu.ultra.ui.component.statustag.StatusTag
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.theme.FolkType

/**
 * Bento home layout, after MidoriSU's bento dashboard (midori01/KernelSU, 3ab08a1 and ab62444).
 *
 * MidoriSU replaces its whole home with the dashboard. Here it is one more selectable home
 * layout next to CircleUI and GridUI: it only replaces the status card and the stats row, and
 * the warnings, info card and links below stay the ones every layout shares. The tiles are
 * written with ZephyrSU's own [HomeCard] and count cards and are Material3 in both UI modes,
 * the same as the grid layout.
 */

private val BentoSpacing = 12.dp

@Composable
internal fun BentoHomeContent(
    state: HomeUiState,
    actions: HomeActions,
) {
    val navigator = LocalNavigator.current
    val countsAvailable = Natives.isFullFeatured() && state.isRootAvailable
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BentoSpacing),
    ) {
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
                icon = Icons.Outlined.MonitorHeart,
                title = stringResource(R.string.bento_system_health),
                summary = stringResource(R.string.bento_system_health_summary),
                onClick = { navigator.push(Route.CrashLog) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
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
    val contentColor = contentColorFor(containerColor)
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
        modifier = Modifier.fillMaxWidth(),
        containerColor = containerColor,
        contentColor = contentColor,
        onClick = { if (!state.isLateLoadMode) actions.onInstallClick() },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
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
