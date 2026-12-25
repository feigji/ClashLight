package com.github.kr328.clash.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashIconBadge
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette

/**
 * Matches iOS ClashMoreView / ClashUtilitiesCatalog (ClashProductDestinationCard 2-col grid + grouped rows):
 * - 10pt cardGap between 2-column destination cards (88pt min height, 29pt icon well)
 * - Zero dev/stage placeholder strings
 */
@Composable
fun ToolsScreen(
    state: ClashUiState,
    onOpenActivity: (initialTab: Int) -> Unit,
    onOpenLanShare: () -> Unit,
    onOpenDnsQuery: () -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenRuntime: () -> Unit,
    onOpenProviders: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "工具",
            onBack = null,
            centeredTitle = false,
            maxContentWidth = layout.detailMaxWidth,
        )

        IosBounceColumn(modifier = Modifier.weight(1f)) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                ) {
                    // Section 1: 本次连接 (Matches iOS "Current Session": Activity row + 2-col Runtime/Providers cards)
                    Column(verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCardGap)) {
                        ClashGroupedSection(title = "本次连接") {
                            ClashGroupedRow(
                                icon = Icons.Rounded.MonitorHeart,
                                iconColor = ClashColors.BadgeCyan,
                                title = "活动",
                                subtitle = "实时连接与内核日志",
                                trailingText = if (state.isRunning) "${state.connections.size} 个连接" else "未运行",
                                onClick = { onOpenActivity(0) },
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCardGap),
                        ) {
                            ToolDestinationCard(
                                icon = Icons.Rounded.Memory,
                                iconColor = ClashColors.BadgeIndigo,
                                title = "核心运行状况",
                                subtitle = if (state.isRunning) "运行中 · ${state.coreVersion}" else "已停止",
                                onClick = onOpenRuntime,
                                modifier = Modifier.weight(1f),
                            )
                            ToolDestinationCard(
                                icon = Icons.Rounded.Inventory2,
                                iconColor = ClashColors.BadgeOrange,
                                title = "外部资源",
                                subtitle = "${state.providers.size} 项提供者",
                                onClick = onOpenProviders,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Section 2: 网络工具 (2-col iOS destination cards)
                    Column(verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCompact)) {
                        Text(
                            text = "网络工具",
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCardGap),
                        ) {
                            ToolDestinationCard(
                                icon = Icons.Rounded.Lan,
                                iconColor = ClashColors.BadgeOrange,
                                title = "局域网代理共享",
                                subtitle = if (state.lanShare.allowLan) "已开启" else "已关闭",
                                onClick = onOpenLanShare,
                                modifier = Modifier.weight(1f),
                            )
                            ToolDestinationCard(
                                icon = Icons.Rounded.Search,
                                iconColor = ClashColors.BadgeTeal,
                                title = "DNS 查询",
                                subtitle = "解析诊断与清缓存",
                                onClick = onOpenDnsQuery,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCardGap),
                        ) {
                            ToolDestinationCard(
                                icon = Icons.Rounded.Dns,
                                iconColor = ClashColors.BadgeBlue,
                                title = "DNS 设置",
                                subtitle = if (state.persistOverride.dns.enable == true) "已自定义" else "跟随配置",
                                onClick = onOpenDnsSettings,
                                modifier = Modifier.weight(1f),
                            )
                            ToolDestinationCard(
                                icon = Icons.Rounded.Terminal,
                                iconColor = ClashColors.BadgePurple,
                                title = "内核日志",
                                subtitle = "实时分级日志流",
                                onClick = { onOpenActivity(1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

/**
 * Exact replica of iOS ClashProductDestinationCard (ClashProductRootPage.swift:1078-1107):
 * padding(top: 14, horizontal: 16, bottom: 13), minHeight 88pt, 29pt icon well.
 */
@Composable
private fun ToolDestinationCard(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    ClashCard(
        modifier = modifier,
        cornerRadius = ClashMetrics.RadiusGroupedCard,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ClashIconBadge(icon = icon, backgroundColor = iconColor)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
