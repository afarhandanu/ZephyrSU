package com.sukisu.ultra.ui.screen.kerneltools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sukisu.ultra.ui.LocalUiMode
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.component.material.FolkWallpaperSurface
import com.sukisu.ultra.ui.theme.LocalBackgroundImagePath
import com.sukisu.ultra.ui.theme.LocalCardBackgroundAlpha
import com.sukisu.ultra.ui.component.material.LocalWallpaperSupportingColor
import com.sukisu.ultra.wallpaper.LocalFolkWallpaperTokens
import com.sukisu.ultra.wallpaper.WallpaperSurfaceRole

/**
 * Backing panel for kernel-tool content that would otherwise sit bare on the wallpaper.
 *
 * In wallpaper mode it draws the shared group material (the same fill the list rows and cards use,
 * following the Surface opacity setting) behind [content]. Under a custom background image (which
 * has no wallpaper tokens, notably in Miuix) it draws the mode's native card fill at the card
 * background alpha instead, so content never sits bare on the image. With no background image it
 * adds nothing: [outerPadding] and [innerPadding] are skipped, so the page keeps its original
 * layout.
 */
@Composable
internal fun KernelToolPanel(
    modifier: Modifier = Modifier,
    outerPadding: PaddingValues = PaddingValues(0.dp),
    innerPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable () -> Unit,
) {
    if (LocalFolkWallpaperTokens.current == null) {
        if (LocalBackgroundImagePath.current.isEmpty()) {
            Box(modifier) { content() }
            return
        }
        val fill = when (LocalUiMode.current) {
            UiMode.Miuix -> top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surfaceContainer
            UiMode.Material -> MaterialTheme.colorScheme.surfaceContainer
        }.copy(alpha = LocalCardBackgroundAlpha.current)
        Box(
            modifier
                .padding(outerPadding)
                .background(fill, RoundedCornerShape(24.dp))
                .padding(innerPadding)
        ) { content() }
        return
    }
    FolkWallpaperSurface(
        role = WallpaperSurfaceRole.Group,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.padding(outerPadding),
    ) {
        Box(Modifier.padding(innerPadding)) { content() }
    }
}

/** Secondary text colour: the panel's supporting colour in wallpaper mode, `onSurfaceVariant` otherwise. */
@Composable
internal fun kernelToolSupportingColor(): Color =
    LocalWallpaperSupportingColor.current ?: MaterialTheme.colorScheme.onSurfaceVariant

/** Card fill: the shared group material in wallpaper mode, [fallback] otherwise. */
@Composable
internal fun kernelToolCardColor(fallback: Color): Color =
    LocalFolkWallpaperTokens.current?.group?.fill ?: fallback

/** Secondary text colour inside a card filled with [kernelToolCardColor]. */
@Composable
internal fun kernelToolCardSupportingColor(): Color =
    LocalFolkWallpaperTokens.current?.group?.supportingColor ?: MaterialTheme.colorScheme.onSurfaceVariant
