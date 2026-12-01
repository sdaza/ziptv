package com.sdaza.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sdaza.iptv.ui.isTelevision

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
    val SelectedChip = Color(0xFF2A3142)
    val Focus = Color(0xFF434B5E)
    val FocusLight = Color(0xFFEEF1F6)
    val OnFocusLight = Color(0xFF0D0F14)
    val TextFocused = Color(0xFFC9CFDA)
    val LogoTile = Color(0xFF1A1D24)
}

@Composable
fun IptvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Accent,
            onPrimary = Palette.Background,
            primaryContainer = Palette.Highlight,
            onPrimaryContainer = Palette.TextPrimary,
            secondary = Palette.Accent,
            onSecondary = Palette.Background,
            secondaryContainer = Palette.Highlight,
            onSecondaryContainer = Palette.TextPrimary,
            background = Palette.Background,
            onBackground = Palette.TextPrimary,
            surface = Palette.Surface,
            onSurface = Palette.TextPrimary,
            surfaceVariant = Palette.Highlight,
            onSurfaceVariant = Palette.TextSecondary,
            surfaceTint = Palette.Surface,
            surfaceContainerLowest = Palette.Background,
            surfaceContainerLow = Palette.Panel,
            surfaceContainer = Palette.Surface,
            surfaceContainerHigh = Palette.Raised,
            surfaceContainerHighest = Palette.Highlight,
            inverseSurface = Palette.Highlight,
            inverseOnSurface = Palette.TextPrimary,
            inversePrimary = Palette.Accent,
            outline = Palette.TextMuted,
            outlineVariant = Palette.Divider,
            error = Palette.Error,
        ),
        typography = if (isTelevision()) TvTypography else Typography(),
        content = content,
    )
}

/** Read from across a room: nothing below 13sp, and digits of one width so clocks and times don't jitter. */
private val TvTypography = Typography().run {
    copy(
        headlineSmall = headlineSmall.tv(32, 40, FontWeight.SemiBold),
        titleLarge = titleLarge.tv(26, 32, FontWeight.SemiBold),
        titleMedium = titleMedium.tv(20, 26, FontWeight.SemiBold),
        titleSmall = titleSmall.tv(16, 22),
        bodyLarge = bodyLarge.tv(17, 24),
        bodyMedium = bodyMedium.tv(15, 21),
        bodySmall = bodySmall.tv(14, 19),
        labelLarge = labelLarge.tv(15, 20),
        labelMedium = labelMedium.tv(13, 18),
        labelSmall = labelSmall.tv(13, 18),
    )
}

private fun TextStyle.tv(size: Int, line: Int, weight: FontWeight? = fontWeight) =
    copy(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = "tnum")
