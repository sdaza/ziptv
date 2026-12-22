package com.sdaza.iptv.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon

object Palette {
    val Background = Color(0xFF0D0F14)
    val Panel = Color(0xFF12151C)
    val Surface = Color(0xFF181C25)
    val Raised = Color(0xFF1E2330)
    val Highlight = Color(0xFF242A3A)
    val Divider = Color(0xFF1F2430)
    val Accent = Color(0xFF5B8CFF)
    val TextPrimary = Color(0xFFE9ECF2)
    val TextSecondary = Color(0xFF9BA3B4)
    val TextMuted = Color(0xFF7D8596)
    val Error = Color(0xFFFF6B6B)
    val Selected = Color(0xFF1E2230)
    val LogoTile = Color(0xFF1A1D24)
}

@Composable
fun IptvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Accent,
            onPrimary = Palette.Background,
            background = Palette.Background,
            onBackground = Palette.TextPrimary,
            surface = Palette.Surface,
            onSurface = Palette.TextPrimary,
            surfaceVariant = Palette.Highlight,
            onSurfaceVariant = Palette.TextSecondary,
            outline = Palette.TextMuted,
            error = Palette.Error,
        ),
    ) {
        // Plain text otherwise stays black: the color scheme only applies inside a surface.
        Surface(color = Palette.Background, contentColor = Palette.TextPrimary, content = content)
    }
}

fun Modifier.hand(): Modifier = pointerHoverIcon(PointerIcon.Hand)

@Composable
fun Modifier.consumeClick(): Modifier {
    val source = remember { MutableInteractionSource() }
    return clickable(interactionSource = source, indication = null) {}
}