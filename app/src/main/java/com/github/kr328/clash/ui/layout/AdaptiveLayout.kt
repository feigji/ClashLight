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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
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
import com.github.kr328.clash.ui.theme.ClashColors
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

    /** Tablet held in portrait (wide & tall, but portrait -> keeps phone bottom capsule + 1-col). */
    val isTabletPortrait: Boolean
        get() = !isTabletLandscape && windowWidth >= 600.dp && windowHeight >= 600.dp

    /** Compact shell with wide viewport (tablet portrait or phone landscape) needing max card width. */
    val isWideCompact: Boolean
        get() = !isTabletLandscape && windowWidth >= 600.dp

    /** Matches iOS ClashTheme.Regular.Sidebar (min 220, default 256, max 272). */
    val sidebarWidth: Dp
        get() = when {
            windowWidth >= 960.dp -> 256.dp
            else -> 236.dp
        }

    /** Centered envelope width for 2-column dashboard / proxy node grids. */
    val gridMaxWidth: Dp
        get() = when {
            isTabletLandscape -> 980.dp
            isWideCompact -> 680.dp
            else -> Dp.Unspecified
        }

    /** Centered envelope width for single-column grouped settings / rule / profile lists. */
    val listMaxWidth: Dp
        get() = when {
            isTabletLandscape -> 800.dp
            isWideCompact -> 660.dp
            else -> Dp.Unspecified
        }

    val horizontalPadding: Dp
        get() = when {
            isTabletLandscape -> 28.dp
            isWideCompact -> 20.dp
            else -> 16.dp
        }

    val sectionSpacing: Dp
        get() = when {
            isTabletLandscape -> 22.dp
            isTabletPortrait -> 20.dp
            else -> 18.dp
        }

    val cardSpacing: Dp
        get() = when {
            isTabletLandscape -> 16.dp
            isTabletPortrait -> 16.dp
            else -> 14.dp
        }

    /** Matches iOS ClashTheme.Radius.card (26 on modern regular, 24 on compact). */
    val cardCornerRadius: Dp
        get() = if (isTabletLandscape) 26.dp else 24.dp

    /** Matches iOS ClashTheme.Regular.Detail.destinationRowMinHeight (64-68 vs compact 56). */
    val rowMinHeight: Dp
        get() = when {
            isTabletLandscape -> 64.dp
            isTabletPortrait -> 58.dp
            else -> 56.dp
        }

    val rowHorizontalPadding: Dp
        get() = if (isTabletLandscape) 18.dp else 16.dp

    val iconBadgeSize: Dp
        get() = when {
            isTabletLandscape -> 34.dp
            isTabletPortrait -> 32.dp
            else -> 30.dp
        }

    val iconBadgeGlyphSize: Dp
        get() = when {
            isTabletLandscape -> 20.dp
            isTabletPortrait -> 19.dp
            else -> 18.dp
        }

    val textScale: Float
        get() = when {
            isTabletLandscape -> 1.07f
            isTabletPortrait -> 1.03f
            else -> 1.0f
        }

    val bottomBarClearance: Dp
        get() = if (isTabletLandscape) 32.dp else 112.dp

    fun sp(baseSp: Float): TextUnit = (baseSp * textScale).sp
}

fun computeClashAdaptiveLayout(maxWidth: Dp, maxHeight: Dp): ClashAdaptiveLayout {
    // Tablet landscape requires BOTH:
    // 1. Expanded width (widthDp >= 840.dp, Material 3 Expanded breakpoint)
    // 2. Non-compact height (heightDp >= 480.dp, excludes tall phones in landscape ~360-430dp)
    // 3. Landscape window geometry (maxWidth > maxHeight, excludes portrait tablets & split-screen)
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
 * Mirrors iOS ClashRootSidebarGroup / ClashRootDestination in
 * ClashClientUI/Navigation/ClashPresentationPolicy.swift, adapted for ClashLight's 3-tab structure.
 */
enum class SidebarDestination(
    val title: String,
    val icon: ImageVector,
) {
    Home("首页", Icons.Rounded.Home),
    Proxies("代理", Icons.Rounded.Dns),
    Rules("规则", Icons.Rounded.Rule),
    Activity("活动", Icons.Rounded.MonitorHeart),
    Profiles("订阅与配置", Icons.Rounded.Layers),
    Tools("工具", Icons.Rounded.Work),
    More("更多", Icons.Rounded.MoreHoriz),
    About("关于 ClashLight", Icons.Rounded.Info),
}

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
            .background(palette.card),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 18.dp, bottom = 12.dp),
        ) {
            // Brand header with live status indicator
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "ClashLight",
                        color = palette.textPrimary,
                        fontSize = layout.sp(20f),
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isRunning) ClashColors.StatusGreen else palette.textTertiary),
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (isRunning) {
                        activeProfileName?.let { "运行中 · $it" } ?: "运行中"
                    } else {
                        activeProfileName ?: "未运行"
                    },
                    color = palette.textSecondary,
                    fontSize = layout.sp(12f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable primary + session + configuration groups (matches iOS sidebarScrollingList)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SidebarNavRow(
                    destination = SidebarDestination.Home,
                    selected = selected == SidebarDestination.Home,
                    onClick = { onSelect(SidebarDestination.Home) },
                )

                SidebarSectionHeader("本次连接")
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

            // Pinned bottom hub + footer (matches iOS ClashRegularClientShell.sidebarFoot)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Spacer(modifier = Modifier.height(6.dp))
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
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
            color = palette.cardBorder,
        )
    }
}

@Composable
private fun SidebarSectionHeader(title: String) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    Text(
        text = title,
        color = palette.textSecondary,
        fontSize = layout.sp(12f),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 12.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun SidebarNavRow(
    destination: SidebarDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.accent.copy(alpha = 0.11f) else Color.Transparent,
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
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = destination.title,
            tint = iconColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = destination.title,
            color = contentColor,
            fontSize = layout.sp(15f),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
