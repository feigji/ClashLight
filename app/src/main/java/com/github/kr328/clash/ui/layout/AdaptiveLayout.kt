package com.github.kr328.clash.ui.layout

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.ui.components.ClashCatCircleIcon
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette

enum class ClashShellLayoutMode {
    /** Phone portrait, phone landscape, tablet portrait, and narrow split-screen windows. */
    CompactPhone,

    /** Wide landscape window (widthDp >= 840 && heightDp >= 480 && width > height). */
    TabletLandscape,
}

@Immutable
data class ClashAdaptiveLayout(
    val windowWidth: Dp = 412.dp,
    val windowHeight: Dp = 915.dp,
    val mode: ClashShellLayoutMode = ClashShellLayoutMode.CompactPhone,
) {
    val isTabletLandscape: Boolean
        get() = mode == ClashShellLayoutMode.TabletLandscape

    /** Tablet held in portrait (keeps phone layout per requirement). */
    val isTabletPortrait: Boolean
        get() = !isTabletLandscape && windowWidth >= 600.dp && windowHeight >= 600.dp

    val isWideCompact: Boolean
        get() = !isTabletLandscape && windowWidth >= 600.dp

    /** ClashTheme.Regular.Sidebar.width = 256pt (ClashTheme.swift:208). */
    val sidebarWidth: Dp
        get() = ClashMetrics.SidebarWidth

    /** ClashTheme.Regular.Detail.maximumContentWidth = 1120pt (ClashTheme.swift:221). */
    val detailMaxWidth: Dp
        get() = when {
            isTabletLandscape -> ClashMetrics.DetailMaxWidth
            isWideCompact -> 680.dp
            else -> Dp.Unspecified
        }

    val gridMaxWidth: Dp
        get() = detailMaxWidth

    val listMaxWidth: Dp
        get() = detailMaxWidth

    /**
     * ClashTheme.Regular.Detail.horizontalInset = 56pt on iPad landscape (ClashTheme.swift:222),
     * ClashTheme.Spacing.standard = 16pt on phone (ClashTheme.swift:17).
     */
    val horizontalPadding: Dp
        get() = when {
            isTabletLandscape -> ClashMetrics.DetailHorizontalInset
            isWideCompact -> 24.dp
            else -> ClashMetrics.SpacingStandard
        }

    /** ClashTheme.Spacing.section = 24pt (ClashTheme.swift:18, ClashHomeView.swift:250). */
    val sectionSpacing: Dp
        get() = ClashMetrics.SpacingSection

    /** ClashTheme.Spacing.section = 24pt between home primary cards. */
    val cardSpacing: Dp
        get() = ClashMetrics.SpacingSection

    /** ClashHomeView.swift:292-298: contentTopInset = 48pt (iPad) / 24pt (phone). */
    val homeContentTopInset: Dp
        get() = if (isTabletLandscape) 40.dp else 24.dp

    /** ClashTheme.Radius.liquidGlassCard = 24pt for Home primary cards. */
    val cardCornerRadius: Dp
        get() = ClashMetrics.RadiusHomeCard

    /** ClashTheme.Radius.groupedSection = 26pt for grouped cards (ClashTheme.swift:141). */
    val groupedCardCornerRadius: Dp
        get() = ClashMetrics.RadiusGroupedCard

    /** ClashProductCardMetrics.rowHeight: 52pt compact / 56pt regular (ClashProductRootPage.swift:891). */
    val rowMinHeight: Dp
        get() = if (isTabletLandscape) 56.dp else 52.dp

    val rowHorizontalPadding: Dp
        get() = ClashMetrics.SpacingStandard

    /** ClashTheme.Layout.destinationRowIconSize = 29pt (ClashTheme.swift:281). */
    val iconBadgeSize: Dp
        get() = ClashMetrics.IconWellSize

    val iconBadgeGlyphSize: Dp
        get() = 17.dp

    val textScale: Float
        get() = if (isTabletLandscape) 1.03f else 1.0f

    val bottomBarClearance: Dp
        get() = if (isTabletLandscape) 36.dp else 110.dp

    fun sp(baseSp: Float): TextUnit = (baseSp * textScale).sp
}

fun computeClashAdaptiveLayout(maxWidth: Dp, maxHeight: Dp): ClashAdaptiveLayout {
    val isTabletLandscape = maxWidth >= 840.dp && maxHeight >= 480.dp && maxWidth > maxHeight
    return ClashAdaptiveLayout(
        windowWidth = maxWidth,
        windowHeight = maxHeight,
        mode = if (isTabletLandscape) {
            ClashShellLayoutMode.TabletLandscape
        } else {
            ClashShellLayoutMode.CompactPhone
        },
    )
}

val LocalClashAdaptiveLayout = compositionLocalOf { ClashAdaptiveLayout() }

@Composable
fun ClashAdaptiveContainer(
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val innerModifier = if (maxWidth != Dp.Unspecified) {
            Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth)
        } else {
            Modifier.fillMaxWidth()
        }
        Box(modifier = innerModifier, content = content)
    }
}

/**
 * Exact iPad sidebar destinations matching 1000005939_1_22ae.png & ClashPresentationPolicy.swift:
 * Primary: 首页
 * 连接: 代理 / 规则 / 活动
 * 配置: 配置
 * Pinned bottom: 工具 / 更多 / --- / 关于
 */
enum class SidebarDestination(
    val title: String,
    val icon: ImageVector,
) {
    Home("首页", Icons.Rounded.Home),
    Proxies("代理", Icons.Rounded.Dns),
    Rules("规则", Icons.Rounded.Rule),
    Activity("活动", Icons.Rounded.MonitorHeart),
    Profiles("配置", Icons.Rounded.Inventory2),
    Tools("工具", Icons.Rounded.Work),
    More("更多", Icons.Rounded.MoreHoriz),
    About("关于", Icons.Rounded.Info),
}

/**
 * Exact iPad sidebar shell matching 1000005939_1_22ae.png & ClashRegularClientShell.swift:
 * - 256dp width, 32dp top inset, NO brand header block
 * - Starts directly with 首页 capsule pill (0.08 alpha fill, cat-in-circle icon)
 * - Soft iOS sidebar surface (#EBF0F6 light / #141417 dark)
 */
@Composable
fun ClashTabletSidebar(
    selected: SidebarDestination,
    isRunning: Boolean,
    activeProfileName: String?,
    onSelect: (SidebarDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    Row(
        modifier = modifier
            .width(layout.sidebarWidth)
            .fillMaxHeight()
            .background(palette.sidebar),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = ClashMetrics.SidebarTopInset, bottom = 12.dp),
        ) {
            // Scrollable top groups (Primary -> 连接 -> 配置)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SidebarNavRow(
                    destination = SidebarDestination.Home,
                    selected = selected == SidebarDestination.Home,
                    onClick = { onSelect(SidebarDestination.Home) },
                )

                SidebarSectionHeader("连接")
                SidebarNavRow(
                    destination = SidebarDestination.Proxies,
                    selected = selected == SidebarDestination.Proxies,
                    onClick = { onSelect(SidebarDestination.Proxies) },
                )
                SidebarNavRow(
                    destination = SidebarDestination.Rules,
                    selected = selected == SidebarDestination.Rules,
                    onClick = { onSelect(SidebarDestination.Rules) },
                )
                SidebarNavRow(
                    destination = SidebarDestination.Activity,
                    selected = selected == SidebarDestination.Activity,
                    onClick = { onSelect(SidebarDestination.Activity) },
                )

                SidebarSectionHeader("配置")
                SidebarNavRow(
                    destination = SidebarDestination.Profiles,
                    selected = selected == SidebarDestination.Profiles,
                    onClick = { onSelect(SidebarDestination.Profiles) },
                )
            }

            // Pinned bottom hub + footer (ClashRegularClientShell.swift:1174-1219)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                SidebarNavRow(
                    destination = SidebarDestination.Tools,
                    selected = selected == SidebarDestination.Tools,
                    onClick = { onSelect(SidebarDestination.Tools) },
                )
                SidebarNavRow(
                    destination = SidebarDestination.More,
                    selected = selected == SidebarDestination.More,
                    onClick = { onSelect(SidebarDestination.More) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                    thickness = 0.5.dp,
                    color = palette.divider,
                )
                SidebarNavRow(
                    destination = SidebarDestination.About,
                    selected = selected == SidebarDestination.About,
                    onClick = { onSelect(SidebarDestination.About) },
                )
            }
        }

        VerticalDivider(
            thickness = 0.5.dp,
            color = palette.divider.copy(alpha = 0.6f),
        )
    }
}

@Composable
private fun SidebarSectionHeader(title: String) {
    val palette = LocalClashPalette.current
    Text(
        text = title,
        color = palette.textSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp),
    )
}

/**
 * Matches iOS ClashRootSidebarRow.swift:8-131:
 * - minHeight 44pt, horizontalPadding 8pt, icon 22pt, spacing 12pt
 * - Selection background: Capsule filled with primary.opacity(0.08)
 */
@Composable
private fun SidebarNavRow(
    destination: SidebarDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.selectedHighlight else Color.Transparent,
        animationSpec = tween(160),
        label = "sidebarRowBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.textPrimary,
        animationSpec = tween(160),
        label = "sidebarRowColor",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.textSecondary,
        animationSpec = tween(160),
        label = "sidebarIconColor",
    )
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ClashMetrics.MinimumHitTarget)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (destination == SidebarDestination.Home) {
            ClashCatCircleIcon(tint = iconColor, size = 22.dp)
        } else {
            Icon(
                imageVector = destination.icon,
                contentDescription = destination.title,
                tint = iconColor,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(ClashMetrics.SpacingRow))
        Text(
            text = destination.title,
            color = contentColor,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
