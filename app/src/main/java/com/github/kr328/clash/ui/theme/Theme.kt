package com.github.kr328.clash.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Global no-op indication factory so Material ripple never appears anywhere in the iOS-styled UI.
 */
private object NoRippleIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node(), DrawModifierNode {
            override fun ContentDrawScope.draw() {
                drawContent()
            }
        }

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 0
}

enum class ClashThemeMode(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色"),
}

/** Matches iOS AppAccent (AppPreferences.swift:87-118) & ClashAccentRole (ClashAccentRole.swift:3-25). */
enum class ClashAccent(val label: String, val color: Color) {
    Blue("系统蓝", Color(0xFF007AFF)),
    Indigo("靛蓝", Color(0xFF5856D6)),
    Purple("紫色", Color(0xFFAF52DE)),
    Green("绿色", Color(0xFF34C759)),
    Orange("橙色", Color(0xFFFF9500)),
    Pink("粉红", Color(0xFFFF2D55)),
    Teal("青绿", Color(0xFF009688)),
}

/**
 * Spacing & radius tokens measured directly from iOS ClashTheme.swift:
 * - ClashClientUI/Sources/ClashClientUI/Design/ClashTheme.swift:9-19, 106-148, 281-317
 */
object ClashMetrics {
    val SpacingTight = 4.dp
    val SpacingCompact = 8.dp
    val SpacingCardGap = 10.dp
    val SpacingRow = 12.dp
    val SpacingStandard = 16.dp
    val SpacingSection = 24.dp

    val RadiusControl = 8.dp
    val RadiusIcon = 9.dp
    val RadiusHomeCard = 24.dp        // ClashTheme.Radius.liquidGlassCard
    val RadiusGroupedCard = 26.dp     // ClashTheme.Radius.card / groupedSection (iOS 26+)
    val RadiusGroupIcon = 6.dp        // ClashTheme.Layout.proxyGroupIconCornerRadius

    val MinimumHitTarget = 44.dp      // ClashTheme.Control.minimumHitTarget
    val IconWellSize = 29.dp          // ClashTheme.Layout.destinationRowIconSize
    val SidebarWidth = 256.dp         // ClashTheme.Regular.Sidebar.width (iPad)
    val SidebarTopInset = 32.dp       // ClashTheme.Regular.Sidebar.topInset
    val DetailMaxWidth = 1120.dp      // ClashTheme.Regular.Detail.maximumContentWidth
    val DetailHorizontalInset = 56.dp // ClashTheme.Regular.Detail.horizontalInset
}

/**
 * Semantic colors aligned with iOS UIKit system colors (ClashClient/Sources/ClashTheme.swift:31-75)
 * and Activity protocol badge palette (ClashActivityBadgeStyle.swift:19-39).
 */
object ClashColors {
    // Light palette (UIColor.systemGroupedBackground / secondarySystemGroupedBackground)
    val CanvasLight = Color(0xFFF2F2F7)
    // Exact iPad NavigationSplitView sidebar tint measured from iOS reference (#E1E6F0; no vertical divider needed)
    val SidebarLight = Color(0xFFE1E6F0)
    val CardLight = Color(0xFFFFFFFF)
    val RaisedFillLight = Color(0x1F767680) // UIColor.tertiarySystemFill
    // iOS ClashCardSurface: separator (rgba(60,60,67,0.29)) * 0.16 ≈ 0.046 alpha (eliminates plastic outline)
    val CardHairlineLight = Color(0x0C3C3C43)
    val DividerLight = Color(0x243C3C43)
    val SelectedHighlightLight = Color(0x14000000) // iOS .quaternary / regularSidebarSelection 0.08
    val ModeBandLight = Color(0xFFE2E2E7)
    val CapsuleSelectedLight = Color(0x14000000)
    val TextPrimaryLight = Color(0xFF000000)
    val TextSecondaryLight = Color(0xFF6E6E73)
    val TextTertiaryLight = Color(0xFFC7C7CC)

    // Dark palette (UIColor.systemGroupedBackground dark / secondarySystemGroupedBackground dark)
    val CanvasDark = Color(0xFF0B0B0D)
    val CanvasPureBlack = Color(0xFF000000)
    val SidebarDark = Color(0xFF16161A)
    val CardDark = Color(0xFF1C1C1E)
    val RaisedFillDark = Color(0xFF2C2C2E)
    val CardHairlineDark = Color(0x1FFFFFFF)
    val DividerDark = Color(0x3D545458)
    val SelectedHighlightDark = Color(0x1AFFFFFF)
    val ModeBandDark = Color(0xFF2C2C2E)
    val CapsuleSelectedDark = Color(0x1FFFFFFF)
    val TextPrimaryDark = Color(0xFFFFFFFF)
    val TextSecondaryDark = Color(0xFF98989F)
    val TextTertiaryDark = Color(0xFF545458)

    // System status & latency palette (ClashProxiesSnapshot.swift:165-171)
    val StatusGreen = Color(0xFF34C759)
    val StatusYellowLight = Color(0xFFC78A00) // readable iOS yellow on white
    val StatusYellowDark = Color(0xFFFFD60A)
    val StatusOrange = Color(0xFFFF9500)
    val StatusRed = Color(0xFFFF3B30)
    val StatusBlue = Color(0xFF007AFF)

    // Icon well badge colors (ClashAccentRole.swift)
    val BadgeCyan = Color(0xFF32ADE6)
    val BadgeTeal = Color(0xFF30B0C7)
    val BadgeOrange = Color(0xFFFF9500)
    val BadgeIndigo = Color(0xFF5856D6)
    val BadgeBlue = Color(0xFF007AFF)
    val BadgeGreen = Color(0xFF34C759)
    val BadgePurple = Color(0xFFAF52DE)
    val BadgePink = Color(0xFFFF2D55)

    // Exact iOS Activity protocol pill colors (ClashActivityBadgeStyle.swift:19-39)
    val TcpBgLight = Color(0xFFD6F4F1); val TcpFgLight = Color(0xFF00857A)
    val TcpBgDark = Color(0xFF214B48); val TcpFgDark = Color(0xFF2ED8C8)

    val HttpsBgLight = Color(0xFFF8EED0); val HttpsFgLight = Color(0xFF9A7400)
    val HttpsBgDark = Color(0xFF655123); val HttpsFgDark = Color(0xFFFFBC00)

    val HttpBgLight = Color(0xFFE5F7E8); val HttpFgLight = Color(0xFF1E8844)
    val HttpBgDark = Color(0xFF2E4933); val HttpFgDark = Color(0xFF23C060)

    val QuicBgLight = Color(0xFFFCEBD9); val QuicFgLight = Color(0xFFB25A00)
    val QuicBgDark = Color(0xFF634227); val QuicFgDark = Color(0xFFFF9F3D)

    val UdpBgLight = Color(0xFFF0E4F9); val UdpFgLight = Color(0xFF7E3DB0)
    val UdpBgDark = Color(0xFF4B3862); val UdpFgDark = Color(0xFFC88BFF)

    val NeutralBgLight = Color(0xFFEFEEEF); val NeutralFgLight = Color(0xFF636366)
    val NeutralBgDark = Color(0xFF434344); val NeutralFgDark = Color(0xFFAEAEB2)

    val RefusedBgLight = Color(0xFFFADDE0); val RefusedFgLight = Color(0xFFCC3752)
    val RefusedBgDark = Color(0xFF633C42); val RefusedFgDark = Color(0xFFFF5271)
}

@Immutable
data class ClashPalette(
    val isDark: Boolean = false,
    val canvas: Color = ClashColors.CanvasLight,
    val sidebar: Color = ClashColors.SidebarLight,
    val card: Color = ClashColors.CardLight,
    val raisedFill: Color = ClashColors.RaisedFillLight,
    val cardBorder: Color = ClashColors.CardHairlineLight,
    val divider: Color = ClashColors.DividerLight,
    val selectedHighlight: Color = ClashColors.SelectedHighlightLight,
    val modeBand: Color = ClashColors.ModeBandLight,
    val capsuleSelected: Color = ClashColors.CapsuleSelectedLight,
    val textPrimary: Color = ClashColors.TextPrimaryLight,
    val textSecondary: Color = ClashColors.TextSecondaryLight,
    val textTertiary: Color = ClashColors.TextTertiaryLight,
    val latencyYellow: Color = ClashColors.StatusYellowLight,
    val accent: Color = ClashAccent.Blue.color,
)

val LocalClashPalette = staticCompositionLocalOf { ClashPalette() }

/**
 * Typography mapped from iOS Dynamic Type defaults (SF Pro / PingFang SC):
 * title2=22, title3=20, headline/body=17, subheadline=15, footnote=13, caption=12, caption2=11.
 */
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
    themeMode: ClashThemeMode = ClashThemeMode.System,
    pureBlackDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ClashThemeMode.System -> isSystemInDarkTheme()
        ClashThemeMode.Light -> false
        ClashThemeMode.Dark -> true
    }

    val palette = if (dark) {
        ClashPalette(
            isDark = true,
            canvas = if (pureBlackDark) ClashColors.CanvasPureBlack else ClashColors.CanvasDark,
            sidebar = if (pureBlackDark) Color(0xFF0A0A0C) else ClashColors.SidebarDark,
            card = ClashColors.CardDark,
            raisedFill = ClashColors.RaisedFillDark,
            cardBorder = ClashColors.CardHairlineDark,
            divider = ClashColors.DividerDark,
            selectedHighlight = ClashColors.SelectedHighlightDark,
            modeBand = ClashColors.ModeBandDark,
            capsuleSelected = ClashColors.CapsuleSelectedDark,
            textPrimary = ClashColors.TextPrimaryDark,
            textSecondary = ClashColors.TextSecondaryDark,
            textTertiary = ClashColors.TextTertiaryDark,
            latencyYellow = ClashColors.StatusYellowDark,
            accent = accent.color,
        )
    } else {
        ClashPalette(
            isDark = false,
            accent = accent.color,
        )
    }

    val colorScheme = if (dark) {
        darkColorScheme(
            primary = accent.color,
            onPrimary = Color.White,
            secondary = ClashColors.BadgeIndigo,
            onSecondary = Color.White,
            background = palette.canvas,
            onBackground = palette.textPrimary,
            surface = palette.card,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.raisedFill,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            error = ClashColors.StatusRed,
        )
    } else {
        lightColorScheme(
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
    }

    CompositionLocalProvider(LocalClashPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClashTypography,
        ) {
            CompositionLocalProvider(LocalIndication provides NoRippleIndication) {
                content()
            }
        }
    }
}
