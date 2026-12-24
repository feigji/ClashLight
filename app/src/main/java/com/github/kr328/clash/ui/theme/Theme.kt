package com.github.kr328.clash.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class ClashAccent(val label: String, val color: Color) {
    Blue("系统蓝", Color(0xFF007AFF)),
    Indigo("靛蓝", Color(0xFF5856D6)),
    Purple("紫色", Color(0xFFAF52DE)),
    Green("绿色", Color(0xFF34C759)),
    Orange("橙色", Color(0xFFFF9500)),
    Pink("粉红", Color(0xFFFF2D55)),
    Teal("青绿", Color(0xFF009688)),
}

object ClashColors {
    val CanvasLight = Color(0xFFF2F2F7)
    val CardLight = Color(0xFFFFFFFF)
    val CardBorderLight = Color(0x14000000)
    val DividerLight = Color(0x28000000)
    val SelectedHighlightLight = Color(0xFFE5E5EA)
    val CapsulePillSelectedLight = Color(0x14000000)
    val TextPrimaryLight = Color(0xFF1C1C1E)
    val TextSecondaryLight = Color(0xFF8E8E93)
    val TextTertiaryLight = Color(0xFFC7C7CC)

    val StatusGreen = Color(0xFF34C759)
    val StatusOrange = Color(0xFFFF9500)
    val StatusRed = Color(0xFFFF3B30)
    val StatusBlue = Color(0xFF007AFF)

    // Badge colors matching iOS screenshots and design spec
    val BadgeCyan = Color(0xFF00BCD4)
    val BadgeTeal = Color(0xFF009688)
    val BadgeOrange = Color(0xFFFF9500)
    val BadgeIndigo = Color(0xFF5856D6)
    val BadgeBlue = Color(0xFF007AFF)
    val BadgeGreen = Color(0xFF34C759)
    val BadgePurple = Color(0xFFAF52DE)
    val BadgePink = Color(0xFFFF2D55)
}

data class ClashPalette(
    val canvas: Color = ClashColors.CanvasLight,
    val card: Color = ClashColors.CardLight,
    val cardBorder: Color = ClashColors.CardBorderLight,
    val divider: Color = ClashColors.DividerLight,
    val selectedHighlight: Color = ClashColors.SelectedHighlightLight,
    val capsuleSelected: Color = ClashColors.CapsulePillSelectedLight,
    val textPrimary: Color = ClashColors.TextPrimaryLight,
    val textSecondary: Color = ClashColors.TextSecondaryLight,
    val textTertiary: Color = ClashColors.TextTertiaryLight,
    val accent: Color = ClashAccent.Blue.color,
)

val LocalClashPalette = staticCompositionLocalOf { ClashPalette() }

private val ClashTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun ClashLightTheme(
    accent: ClashAccent = ClashAccent.Blue,
    content: @Composable () -> Unit,
) {
    val palette = ClashPalette(accent = accent.color)
    val colorScheme = lightColorScheme(
        primary = accent.color,
        onPrimary = Color.White,
        secondary = ClashColors.BadgeIndigo,
        onSecondary = Color.White,
        background = palette.canvas,
        onBackground = palette.textPrimary,
        surface = palette.card,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.canvas,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.divider,
        error = ClashColors.StatusRed,
    )

    CompositionLocalProvider(LocalClashPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClashTypography,
            content = content,
        )
    }
}
