package com.sukisu.ultra.ui.screen.kerneltools

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.R
import com.sukisu.ultra.data.model.HomeLayoutStyle
import com.sukisu.ultra.ui.screen.home.LocalHomeLayoutStyle
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Top bar of a native Miuix kernel tool page. With any home layout but BentoUI it is the plain
 * Miuix bar. With BentoUI the title becomes the kernel tool menu, as on the Material pages: an
 * arrow sits right after the title, both on the large title and on the small one shown once the
 * page is scrolled, and the menu drops below the title.
 *
 * The Miuix bar (0.9.4) only takes its titles as strings, so here it is given empty ones and the
 * two titles are drawn over it, laid out the way the bar itself lays them out.
 */
@Composable
fun KernelToolMiuixTopAppBar(
    tool: KernelTool,
    title: String,
    color: Color,
    scrollBehavior: ScrollBehavior?,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (LocalHomeLayoutStyle.current != HomeLayoutStyle.BENTO) {
        TopAppBar(
            color = color,
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
        )
        return
    }

    var navigationWidth by remember { mutableIntStateOf(0) }
    var actionsWidth by remember { mutableIntStateOf(0) }
    var showMenu by remember { mutableStateOf(false) }
    var menuOnLargeTitle by remember { mutableStateOf(true) }
    // The bar swaps the large title for the small one at a third of the way.
    val largeTitleShown by remember(scrollBehavior) {
        derivedStateOf { (scrollBehavior?.state?.collapsedFraction ?: 0f) * 3f < 1f }
    }
    val smallTitleAlpha by animateFloatAsState(if (largeTitleShown) 0f else 1f, label = "KernelToolSmallTitle")
    val arrowDescription = stringResource(R.string.kernel_tools_title)

    Box {
        TopAppBar(
            color = color,
            title = "",
            largeTitle = "",
            navigationIcon = {
                Box(Modifier.onSizeChanged { navigationWidth = it.width }) { navigationIcon() }
            },
            actions = {
                Row(
                    modifier = Modifier.onSizeChanged { actionsWidth = it.width },
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            },
            scrollBehavior = scrollBehavior,
        )

        Box(
            Modifier
                .matchParentSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                .clipToBounds(),
        ) {
            // Small title: centred between the back button and the actions, like the bar's own.
            Layout(
                content = {
                    Box(
                        Modifier.graphicsLayer {
                            alpha = smallTitleAlpha
                            translationY = (1f - smallTitleAlpha) * 20f
                        },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !largeTitleShown) {
                                    menuOnLargeTitle = false
                                    showMenu = true
                                },
                        ) {
                            Spacer(Modifier.width(TopAppBarDefaults.TitlePadding))
                            Text(
                                text = title,
                                modifier = Modifier.weight(1f, fill = false),
                                color = MiuixTheme.colorScheme.onSurface,
                                fontSize = MiuixTheme.textStyles.title3.fontSize,
                                fontWeight = FontWeight.Medium,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                            // The arrow takes the title's end padding, so the text stays where it was.
                            Box(
                                modifier = Modifier.width(TopAppBarDefaults.TitlePadding),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = arrowDescription,
                                    modifier = Modifier.padding(start = 2.dp).size(18.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        MiuixSkinMaterialTheme {
                            KernelToolMenu(tool, showMenu && !menuOnLargeTitle) { showMenu = false }
                        }
                    }
                },
            ) { measurables, constraints ->
                val barHeight = TopAppBarDefaults.CollapsedHeight.roundToPx()
                val start = navigationWidth + TopAppBarDefaults.NavigationIconPadding.roundToPx()
                val end = actionsWidth + TopAppBarDefaults.ActionIconPadding.roundToPx()
                val maxTitleWidth = ((constraints.maxWidth - start - end).coerceAtLeast(0) * 0.9f).roundToInt()
                val placeable = measurables.first().measure(
                    constraints.copy(minWidth = 0, maxWidth = maxTitleWidth, minHeight = 0),
                )
                var x = (constraints.maxWidth - placeable.width) / 2
                if (x < start) {
                    x = start
                } else if (x + placeable.width > constraints.maxWidth - end) {
                    x = constraints.maxWidth - end - placeable.width
                }
                layout(constraints.maxWidth, barHeight) {
                    placeable.placeRelative(x, (barHeight - placeable.height) / 2)
                }
            }

            // Large title: under the bar row, moving up and fading out with the scroll.
            Box(
                Modifier
                    .padding(top = TopAppBarDefaults.CollapsedHeight)
                    .offset {
                        val offset = scrollBehavior?.state?.heightOffset ?: 0f
                        IntOffset(0, if (offset.isNaN()) 0 else offset.roundToInt())
                    }
                    .graphicsLayer {
                        val fraction = scrollBehavior?.state?.collapsedFraction ?: 0f
                        alpha = 1f - (fraction * 3f).coerceIn(0f, 1f)
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(start = TopAppBarDefaults.TitlePadding - LargeTitleTouchPadding, end = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = largeTitleShown) {
                            menuOnLargeTitle = true
                            showMenu = true
                        }
                        .padding(horizontal = LargeTitleTouchPadding),
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f, fill = false),
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = MiuixTheme.textStyles.title1.fontSize,
                        fontWeight = FontWeight.Normal,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = arrowDescription,
                        modifier = Modifier.size(22.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                MiuixSkinMaterialTheme {
                    KernelToolMenu(tool, showMenu && menuOnLargeTitle) { showMenu = false }
                }
            }
        }
    }
}

private val LargeTitleTouchPadding = 8.dp
