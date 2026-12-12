package com.sukisu.ultra.ui.screen.kerneltools

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.R
import com.sukisu.ultra.ksuApp
import com.sukisu.ultra.data.model.HomeLayoutStyle
import com.sukisu.ultra.ui.navigation3.LocalNavigator
import com.sukisu.ultra.ui.navigation3.Route
import com.sukisu.ultra.ui.screen.home.LocalHomeLayoutStyle
import com.sukisu.ultra.ui.theme.MiuixSkinMaterialTheme
import com.sukisu.ultra.ui.util.getSuSFSStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/*
 * Kernel tool switcher, after MidoriSU (midori01/KernelSU, 4a8d23978 and 07f2033b8).
 *
 * MidoriSU keeps one kernel tool in its bottom bar and lets the Home tile and the title of each
 * tool screen change which one. ZephyrSU does not add a bottom bar tab for it (the saved start
 * page is a destination ordinal), so here the selected tool is what the BentoUI Home tile opens,
 * and the title of a tool screen becomes a menu that jumps straight to another tool.
 *
 * Everything in this file is used only while BentoUI is the selected home layout.
 */

internal val KernelToolSusIcon: ImageVector = ImageVector.Builder(
    name = "Sus",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 400f,
    viewportHeight = 400f
).apply {
    group(pivotX = 200f, pivotY = 200f, scaleX = 0.85f, scaleY = 0.85f) {
        addPath(
            pathData = addPathNodes("M226.5 4c9 0 14.5 0.4 14.5 1 0 0.5 1.9 1 4.3 1 2.3 0 6.9 0.7 10.2 1.6 3.3 0.8 8.5 2.4 11.5 3.6 3 1.2 7.5 3.3 10 4.6 2.5 1.4 6.8 4.2 9.5 6.2 2.8 2.1 6.1 4.9 7.5 6.2 1.4 1.3 3.9 4.4 5.6 6.8 1.7 2.5 4.3 6.8 5.7 9.5 1.4 2.8 3.5 7.7 4.7 11 1.2 3.3 3 7.9 4.1 10.3 1 2.3 1.9 5 1.9 5.9 0.1 1 0.6 3 1.3 4.5 0.7 1.5 4.2 5.8 7.8 9.5 3.6 3.7 8.1 9 9.9 11.8 1.9 2.7 4.6 7.7 6.1 11 1.5 3.3 3.7 9.8 5 14.5 1.3 4.9 2.2 11.7 2.3 16 0 4.7 -0.6 9.5 -1.7 13 -1 3 -3.5 8 -5.6 11 -2.1 3 -6.5 7.7 -9.9 10.5 -5.5 4.5 -6.1 5.3 -5.7 8 0.2 1.7 1.1 11.3 2 21.5 0.8 10.2 1.5 29.8 1.5 43.5 0 13.7 -0.7 33.6 -1.4 44 -0.8 10.4 -2.2 23.1 -3.1 28 -0.9 4.9 -2.3 11.9 -3.2 15.5 -0.8 3.6 -2.6 9.6 -4 13.5 -1.3 3.9 -3.3 8.4 -4.3 10 -1 1.6 -3.1 4.1 -4.6 5.5 -1.6 1.4 -5.6 3.8 -8.9 5.4 -3.3 1.6 -10.3 3.8 -15.5 4.9 -7 1.4 -12 1.8 -19 1.4 -5.2 -0.3 -12 -1.3 -15 -2.3 -3 -1 -7.1 -2.8 -9 -4 -1.9 -1.2 -4.5 -3.1 -5.7 -4.3 -1.3 -1.2 -3.4 -3.8 -4.7 -5.9 -1.3 -2 -3.5 -7.3 -5 -11.7 -1.7 -5 -3 -11.4 -4.1 -26l-9.5 -0.5v8.2c0 4.6 -0.7 15 -1.4 23.3 -0.8 8.2 -2.2 17.2 -3.1 20 -0.9 2.7 -2.4 6.6 -3.3 8.5 -0.8 1.9 -3 4.9 -4.7 6.5 -1.8 1.6 -5.6 3.8 -8.6 4.7 -3 1 -6.5 1.8 -8 1.8 -1.4 0 -2.9 0.5 -3.5 1 -0.5 0.7 -7.1 0.9 -17.4 0.7 -9.1 -0.2 -18.3 -0.8 -20.5 -1.3 -2.2 -0.6 -6 -2 -8.5 -3.2 -2.5 -1.1 -6.2 -3.7 -8.3 -5.6 -2 -2 -5 -6.2 -6.5 -9.4 -2.4 -4.7 -3.2 -8.7 -5 -23.2 -1.2 -9.6 -2.7 -22.8 -3.4 -29.4 -0.7 -6.5 -1.6 -12 -2 -12.2 -0.5 -0.2 -5.9 -0.8 -12 -1.3 -6.2 -0.5 -13.5 -1.7 -16.3 -2.8 -2.9 -1 -6.9 -3.7 -9.6 -6.3 -2.5 -2.5 -5.5 -6.3 -6.6 -8.5 -1.2 -2.2 -3.2 -7.4 -4.6 -11.5 -1.4 -4.1 -3.2 -11.8 -4 -17 -0.9 -5.2 -2.1 -14.4 -2.6 -20.5 -0.6 -6.1 -1.1 -22 -1.1 -35.5 0 -15.3 0.6 -29 1.5 -36.5 0.8 -6.6 2.2 -14.3 3 -17 0.9 -2.8 3 -7.9 4.8 -11.4 1.8 -3.6 5.6 -8.8 8.7 -11.9 3 -3 7.8 -6.5 10.5 -7.7 2.8 -1.3 9.9 -3.6 16 -5.2 10.4 -2.7 11 -2.9 11.6 -5.8 0.4 -1.7 1.5 -6.4 2.4 -10.5 0.9 -4.1 3.5 -12.9 5.7 -19.5 2.2 -6.6 5.2 -14.7 6.7 -18 1.5 -3.3 4.8 -9.3 7.4 -13.3 2.6 -3.9 7.5 -9.9 11 -13.3 3.4 -3.4 9.8 -8.4 14.2 -11.3 4.4 -2.8 9.6 -5.9 11.5 -6.8 1.9 -0.9 5.1 -2.3 7 -3.2 1.9 -0.8 6 -2.4 9 -3.5 3 -1.1 8.9 -3 13 -4.1 4.1 -1.1 9.6 -2 12.3 -2 2.6 0 4.7 -0.5 4.7 -1 0 -0.6 5.5 -1 14.5 -1zm-21 22.6c-4.4 0.8 -10.5 2.3 -13.5 3.2 -3 0.9 -9.6 3.6 -14.5 6 -4.9 2.4 -11.7 6.3 -15 8.6 -3.3 2.4 -8.4 7 -11.3 10.2 -3.2 3.6 -7 9.5 -9.7 14.9 -2.3 4.9 -5.6 13 -7.3 18 -1.6 4.9 -4.1 13.9 -5.5 20 -1.4 6 -3.3 15.9 -4.2 22 -0.9 6.1 -2.1 19.6 -2.5 30 -0.5 10.4 -0.5 34.7 0 54 0.4 19.2 1.5 43.3 2.4 53.5 0.9 10.2 2.5 26.4 3.6 36 1.1 9.6 2.6 23.8 3.4 31.5 0.8 7.7 1.8 16.9 2.1 20.5 0.4 3.6 1.5 8.4 2.6 10.7 1.5 3.4 2.9 4.8 6.7 6.5 4.2 2.1 6.2 2.3 19.2 2.3 8.7 0 16.3 -0.5 19 -1.3 2.7 -0.7 5 -2.1 5.7 -3.5 0.7 -1.2 2 -5.6 2.8 -9.7 1.1 -5 1.8 -14.7 2.1 -29 0.3 -11.8 0.7 -22.4 0.9 -23.5 0.4 -1.9 1.2 -2 26.2 -2 21 -0.1 27.4 -0.4 34.3 -1.9 4.7 -1 11.4 -2.4 15 -3.2 3.6 -0.8 6.6 -1.2 6.8 -0.9 0.1 0.3 -1.5 2.3 -3.5 4.6 -2.1 2.2 -5.8 5.2 -8.3 6.5 -2.5 1.4 -8.9 4.2 -14.3 6.2 -8.8 3.3 -9.8 4 -9.7 6.2 0 1.4 1.1 6.8 2.5 12 2 7.6 3.2 10.4 6.3 14 2.2 2.5 5.4 5.4 7.3 6.5 2.9 1.7 5.2 2 15.4 2 10.5 0 12.8 -0.3 18.4 -2.5 3.5 -1.4 7.3 -3.4 8.5 -4.5 1.2 -1.1 3.3 -5.4 4.7 -9.5 1.5 -4.1 3.6 -11.8 4.7 -17 1.2 -5.2 2.8 -15.6 3.6 -23 1.2 -10 1.6 -23.9 1.6 -54 0 -22.3 -0.5 -44.3 -1 -49 -0.6 -4.7 -1.3 -9.3 -1.5 -10.3 -0.4 -1.4 -0.9 -1.5 -3.2 -0.6 -1.6 0.6 -6.2 1.9 -10.3 2.9 -4.1 1 -11.1 2.4 -15.5 3.1 -4.4 0.7 -13.4 1.2 -20 1.2 -6.6 0 -15.6 -0.6 -20 -1.2 -4.4 -0.7 -10.7 -1.9 -14 -2.8 -3.3 -0.8 -8.5 -2.4 -11.5 -3.5 -3 -1.1 -8.6 -3.6 -12.5 -5.6 -3.8 -1.9 -10.1 -5.7 -14 -8.4 -3.8 -2.6 -8.8 -6.5 -11 -8.6 -2.2 -2 -5.6 -5.8 -7.6 -8.2 -2 -2.5 -4.4 -6.1 -5.4 -8 -1 -1.9 -2.4 -6 -3.2 -9 -0.8 -3 -1.5 -8.7 -1.5 -12.5 -0.1 -3.8 0.4 -9.5 1.1 -12.5 0.8 -3 2.7 -8 4.3 -11 1.6 -3 4 -6.8 5.3 -8.5 1.2 -1.7 4 -4.7 6.1 -6.7 2.2 -2.1 5.3 -4.9 6.9 -6.3 1.7 -1.4 3.3 -2.5 3.8 -2.5 0.4 0 1.9 -0.8 3.5 -1.8 1.5 -1 6.5 -3.3 11.2 -5.2 4.7 -1.8 12.8 -4.4 18 -5.7 8.3 -2 11.9 -2.3 28.5 -2.3 14.3 0 22.1 0.5 31.5 2 6.9 1.2 12.6 1.8 12.8 1.5 0.1 -0.3 -1.2 -4 -3 -8.3 -1.7 -4.2 -4.4 -9.6 -6 -12 -1.5 -2.3 -5.2 -6 -8 -8.3 -2.9 -2.2 -8 -5.4 -11.3 -6.9 -3.3 -1.6 -9.8 -3.8 -14.5 -5 -5.1 -1.2 -13.1 -2.2 -20 -2.5 -6.3 -0.2 -12.6 -0.2 -14 0.1 -1.4 0.3 -6.1 1.1 -10.5 2zm9.5 61.9c-3 1 -8.4 3.2 -12 5 -3.6 1.8 -8.7 5.3 -11.5 7.7 -2.7 2.5 -6.3 6.9 -8 9.9 -2.7 4.9 -3 6.2 -3 14.9 0 7.3 0.5 10.3 1.9 13 1 1.9 4.1 5.8 7 8.5 2.8 2.8 7.8 6.9 11.1 9.1 3.3 2.2 8 5.2 10.5 6.6 2.5 1.4 7.2 3.5 10.5 4.6 3.3 1.1 9.9 3 14.8 4.1 6.9 1.7 12 2.1 24.5 2.1 12.5 0 17.6 -0.4 24.7 -2.1 4.9 -1.2 11.7 -3 15 -4.1 3.3 -1.1 7.6 -2.9 9.5 -4 1.9 -1.2 5.1 -3.1 7 -4.4 1.9 -1.2 5.1 -4.4 7 -7.1 3.5 -4.8 3.5 -4.9 3.4 -14.8 -0.1 -9.1 -0.5 -10.8 -3.8 -18.5 -2.5 -6 -5.6 -10.8 -10.4 -16.5 -4.3 -5.1 -8.4 -8.8 -11.2 -10.2 -2.5 -1.2 -8.1 -3.1 -12.5 -4.1 -4.4 -1.1 -12.9 -2.4 -19 -3.1 -6.1 -0.6 -17.1 -1 -24.5 -1 -7.4 0.1 -16.2 0.7 -19.5 1.3 -3.3 0.7 -8.5 2.1 -11.5 3.1zm-131.5 47.1c-1.6 1 -4.2 3 -5.7 4.6 -1.6 1.5 -4.4 6.1 -6.3 10 -2.1 4.5 -4.1 10.8 -5.1 16.3 -1 5.8 -1.7 17.9 -2.1 34 -0.4 19.6 -0.2 28.5 1.2 41 0.9 8.8 2.8 20.7 4.1 26.5 1.4 5.8 3.7 13 5.2 16 2 3.9 3.9 6.2 7.2 8.2 3.9 2.4 6 2.9 14.9 3.6l10.5 0.7c-1 -7 -1.8 -14.6 -2.3 -21.5 -0.6 -6.9 -1.5 -19.9 -2.1 -29 -0.5 -9.1 -1.3 -30.2 -1.6 -47 -0.4 -19.6 -0.2 -35 0.5 -43 0.6 -6.9 1.3 -15.5 1.5 -19.3 0.4 -6.7 0.4 -6.7 -2.3 -6.6 -1.4 0 -5.3 0.9 -8.6 1.9 -3.3 1.1 -7.3 2.7 -9 3.6z"),
            fill = SolidColor(Color.Black)
        )
    }
}.build()

/** The kernel tools the switcher offers, in MidoriSU's order; Flash boot image is ZephyrSU's own. */
enum class KernelTool(
    val id: String,
    @get:StringRes val label: Int,
    val icon: ImageVector,
    val route: Route,
) {
    Payload("payload", R.string.payload_extract_title, Icons.Rounded.Unarchive, Route.Payload),
    Kconfig("kconfig", R.string.kconfig_title, Icons.Rounded.Tune, Route.Kconfig),
    Dmesg("dmesg", R.string.dmesg_title, Icons.Rounded.Terminal, Route.Dmesg),
    CrashLog("analyzer", R.string.crash_analyzer_title, Icons.Rounded.BugReport, Route.CrashLog),
    Kallsyms("kallsyms", R.string.kallsyms_title, Icons.Rounded.DataObject, Route.Kallsyms),
    KernelModule("kmod", R.string.kernel_modules, Icons.Rounded.ViewModule, Route.KmodRegistry),
    Tcp("tcp", R.string.tcp_title, Icons.Rounded.NetworkCheck, Route.Tcp),
    Toolkit("toolkit", R.string.toolkit_title, Icons.Rounded.Build, Route.Toolkit),
    Susfs("susfs", R.string.extension_susfs_title, KernelToolSusIcon, Route.SuSFS()),
    BootFlash("bootflash", R.string.flash_boot_img, Icons.Rounded.Memory, Route.BootFlash);

    companion object {
        const val PREF_KEY = "bottom_bar_kernel_tool"

        fun fromId(id: String?): KernelTool = entries.firstOrNull { it.id == id } ?: Payload
    }
}

/** The selected tool and what the running kernel supports, shared by Home and the tool screens. */
object KernelToolSelection {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private var selected by mutableStateOf(KernelTool.fromId(prefs(ksuApp).getString(KernelTool.PREF_KEY, null)))

    /** SuSFS is offered only once the running kernel has reported it. */
    var susfsSupported by mutableStateOf(false)

    private var susfsChecked = false

    /** Asks the kernel once, for a tool screen opened before Home has reported it. */
    suspend fun ensureSusfsChecked() {
        if (susfsChecked) return
        susfsChecked = true
        val supported = withContext(Dispatchers.IO) {
            runCatching { getSuSFSStatus().equals("true", ignoreCase = true) }.getOrDefault(false)
        }
        if (supported) susfsSupported = true
    }

    val available: List<KernelTool>
        get() = KernelTool.entries.filter { it != KernelTool.Susfs || susfsSupported }

    /** The tool the Home tile opens; falls back to the first one while the saved one is not offered. */
    val current: KernelTool
        get() = selected.takeIf { it in available } ?: available.first()

    fun select(context: Context, tool: KernelTool) {
        selected = tool
        prefs(context).edit().putString(KernelTool.PREF_KEY, tool.id).apply()
    }

    /** The tool after or before the current one, wrapping around. */
    fun cycle(context: Context, forward: Boolean) {
        val tools = available
        val index = tools.indexOf(current).coerceAtLeast(0)
        val next = if (forward) (index + 1) % tools.size else (index - 1 + tools.size) % tools.size
        select(context, tools[next])
    }
}

/**
 * Title of a kernel tool screen. With any home layout but BentoUI it draws [fallback], the title
 * the screen always had. With BentoUI it is a menu of the kernel tools; picking one replaces
 * the open tool screen with it and makes it the tool of the Home tile.
 */
@Composable
fun KernelToolTitle(
    tool: KernelTool,
    fallback: @Composable () -> Unit,
) {
    if (LocalHomeLayoutStyle.current != HomeLayoutStyle.BENTO) {
        fallback()
        return
    }
    KernelToolTitleDropdown(tool)
}

@Composable
private fun KernelToolTitleDropdown(currentTool: KernelTool) {
    var showMenu by remember { mutableStateOf(false) }

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { showMenu = true }
                .padding(vertical = 4.dp, horizontal = 2.dp),
        ) {
            Text(
                text = stringResource(currentTool.label),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.kernel_tools_title),
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        KernelToolMenu(currentTool, showMenu) { showMenu = false }
    }
}

/**
 * The kernel tool switch for a top bar whose title is a plain string (the native Miuix pages):
 * an arrow button in the bar's actions that opens the same menu. Draws nothing unless BentoUI
 * is the selected home layout.
 */
@Composable
fun KernelToolSwitchAction(tool: KernelTool) {
    if (LocalHomeLayoutStyle.current != HomeLayoutStyle.BENTO) return
    var showMenu by remember { mutableStateOf(false) }
    Box {
        MiuixIconButton(onClick = { showMenu = true }) {
            MiuixIcon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.kernel_tools_title),
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
        // The arrow sits at a different place in each bar, so the menu is pinned to the end of
        // the screen under the bar instead of to the arrow: it opens at the same spot everywhere.
        val density = LocalDensity.current
        val position = remember(density) {
            with(density) {
                ScreenEndMenuPosition(MenuScreenEndMargin.roundToPx(), MenuScreenBottomMargin.roundToPx())
            }
        }
        // The menu is a Material one; the Miuix skin provides no Material theme.
        MiuixSkinMaterialTheme {
            KernelToolMenu(tool, showMenu, position) { showMenu = false }
        }
    }
}

/** Lines the menu up with the end edge of the page's cards. */
private val MenuScreenEndMargin = 16.dp
private val MenuScreenBottomMargin = 48.dp

/** Places the menu right below its anchor, against the end edge of the screen. */
private class ScreenEndMenuPosition(
    private val endMargin: Int,
    private val bottomMargin: Int,
) : DropdownMenuPopupPositionProvider {
    override var transformOrigin by mutableStateOf(TransformOrigin(1f, 0f))
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val endX = if (layoutDirection == LayoutDirection.Ltr) {
            windowSize.width - endMargin - popupContentSize.width
        } else {
            endMargin
        }
        val x = endX.coerceIn(0, maxX)
        val maxY = (windowSize.height - bottomMargin - popupContentSize.height).coerceAtLeast(0)
        val y = anchorBounds.bottom.coerceIn(0, maxY)
        // Grow out of the arrow.
        val pivotX = if (popupContentSize.width > 0) {
            ((anchorBounds.center.x - x).toFloat() / popupContentSize.width).coerceIn(0f, 1f)
        } else {
            1f
        }
        transformOrigin = TransformOrigin(pivotX, 0f)
        return IntOffset(x, y)
    }
}

@Composable
private fun KernelToolMenu(
    currentTool: KernelTool,
    expanded: Boolean,
    positionProvider: DropdownMenuPopupPositionProvider =
        MenuDefaults.rememberDropdownMenuPopupPositionProvider(MenuAnchorPosition.Below),
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    // The open tool is always listed, even one the Home tile would not offer.
    LaunchedEffect(Unit) { KernelToolSelection.ensureSusfsChecked() }
    val tools = KernelToolSelection.available.let { if (currentTool in it) it else it + currentTool }

    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismiss,
        popupPositionProvider = positionProvider,
    ) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
            tools.forEachIndexed { index, tool ->
                val isSelected = tool == currentTool
                SelectableDropdownMenuItem(
                    selected = isSelected,
                    onClick = {
                        onDismiss()
                        if (tool != currentTool) {
                            KernelToolSelection.select(context, tool)
                            navigator.replace(tool.route)
                        }
                    },
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = tool.icon,
                                contentDescription = null,
                                modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(tool.label),
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                    shapes = MenuDefaults.itemShape(index = index, count = tools.size),
                )
            }
        }
    }
}
