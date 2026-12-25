package com.github.kr328.clash.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette

/**
 * iOS grouped-list Tools page (real-device iOS baseline):
 * - Pure inset-grouped list rows under three section headers:
 *   本次连接 / 网络工具 / 运行状况与报告
 * - Every row: 29dp colored icon badge + title + subtitle + trailing summary + chevron
 * - Android-only utilities (DNS 设置 / 内核日志) integrated seamlessly as grouped list rows
 * - Zero grid cards; preserves full-width horizontal cards on tablet landscape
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
                    // 分组 1：本次连接
                    ClashGroupedSection(title = "本次连接") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.MonitorHeart,
                            iconColor = ClashColors.BadgeCyan,
                            title = "活动",
                            subtitle = "实时连接、请求历史与流量监控",
                            trailingText = if (state.isRunning) "${state.connections.size} 个连接" else "未运行",
                            onClick = { onOpenActivity(0) },
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Terminal,
                            iconColor = ClashColors.BadgePurple,
                            title = "内核日志",
                            subtitle = "实时分级日志流",
                            trailingText = if (state.liveLogs.isNotEmpty()) "${state.liveLogs.size} 条" else null,
                            onClick = { onOpenActivity(2) },
                        )
                    }

                    // 分组 2：网络工具
                    ClashGroupedSection(title = "网络工具") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Lan,
                            iconColor = ClashColors.BadgeOrange,
                            title = "局域网代理共享",
                            subtitle = "向同一局域网设备共享代理端口",
                            trailingText = if (state.lanShare.allowLan) "已开启" else "已关闭",
                            trailingColor = if (state.lanShare.allowLan) ClashColors.StatusGreen else null,
                            onClick = onOpenLanShare,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Search,
                            iconColor = ClashColors.BadgeTeal,
                            title = "DNS 查询",
                            subtitle = "域名解析诊断与清空 DNS 缓存",
                            onClick = onOpenDnsQuery,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Dns,
                            iconColor = ClashColors.BadgeBlue,
                            title = "DNS 设置",
                            subtitle = "上游服务器、Fake-IP 与本地 Hosts 覆写",
                            trailingText = if (state.persistOverride.dns.enable == true) "已自定义" else "跟随配置",
                            onClick = onOpenDnsSettings,
                        )
                    }

                    // 分组 3：运行状况与报告
                    ClashGroupedSection(title = "运行状况与报告") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Memory,
                            iconColor = ClashColors.BadgeIndigo,
                            title = "核心运行状况",
                            subtitle = if (state.isRunning) state.coreVersion else "启动连接后查看内存与协程指标",
                            trailingText = if (state.isRunning) "运行中" else "已停止",
                            trailingColor = if (state.isRunning) ClashColors.StatusGreen else null,
                            onClick = onOpenRuntime,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Inventory2,
                            iconColor = ClashColors.BadgeOrange,
                            title = "外部资源",
                            subtitle = "代理集合与规则集合更新",
                            trailingText = "${state.providers.size} 项",
                            onClick = onOpenProviders,
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}
