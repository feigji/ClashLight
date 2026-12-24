package com.github.kr328.clash.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette

@Composable
fun ToolsScreen(
    state: ClashUiState,
    listState: LazyListState = rememberLazyListState(),
    onOpenActivity: () -> Unit,
    onOpenDnsQuery: () -> Unit,
    onOpenLanShare: () -> Unit,
    onOpenRuntimeStatus: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenLogs: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val lanSubtitle = if (state.lanShare.allowLan) {
        val port = state.lanShare.mixedPort.ifBlank { state.lanShare.httpPort.ifBlank { "7890" } }
        val ip = state.lanShare.localAddresses.firstOrNull()?.second
        if (ip != null) "已开启 · $ip:$port" else "已开启 · 局域网 HTTP 与 SOCKS 代理"
    } else {
        "局域网 HTTP 与 SOCKS 代理"
    }

    ClashAdaptiveContainer(
        maxWidth = layout.listMaxWidth,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = layout.horizontalPadding,
                end = layout.horizontalPadding,
                top = if (layout.isTabletLandscape) 20.dp else 12.dp,
                bottom = layout.bottomBarClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
        ) {
            item(key = "tools_title") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = if (layout.isTabletLandscape) Alignment.CenterStart else Alignment.Center,
                ) {
                    Text(
                        text = "工具",
                        color = palette.textPrimary,
                        fontSize = if (layout.isTabletLandscape) layout.sp(24f) else layout.sp(18f),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

        item(key = "section_session") {
            ClashGroupedSection(title = "本次连接") {
                ClashGroupedRow(
                    icon = Icons.Rounded.MonitorHeart,
                    iconColor = ClashColors.BadgeCyan,
                    title = "活动",
                    subtitle = if (state.isRunning) "活动连接与实时流量诊断（阶段 2 接入连接列表）" else "当前未运行 · 点进查看说明与日志入口",
                    onClick = onOpenActivity,
                )
            }
        }

        item(key = "section_network_tools") {
            ClashGroupedSection(title = "网络工具") {
                ClashGroupedRow(
                    icon = Icons.Rounded.Lan,
                    iconColor = ClashColors.BadgeOrange,
                    title = "局域网代理共享",
                    subtitle = lanSubtitle,
                    trailingText = if (state.lanShare.allowLan) "已开启" else null,
                    onClick = onOpenLanShare,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Search,
                    iconColor = ClashColors.BadgeTeal,
                    title = "DNS 查询",
                    subtitle = "查询域名解析与清除 DNS / Fake-IP 缓存",
                    onClick = onOpenDnsQuery,
                )
            }
        }

        item(key = "section_runtime") {
            ClashGroupedSection(title = "运行状况与报告") {
                ClashGroupedRow(
                    icon = Icons.Rounded.Memory,
                    iconColor = ClashColors.BadgeIndigo,
                    title = "运行状况",
                    subtitle = "内核版本 ${state.coreVersion}、内存占用与核心控制",
                    onClick = onOpenRuntimeStatus,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Inventory2,
                    iconColor = ClashColors.BadgeOrange,
                    title = "外部资源",
                    subtitle = if (state.providers.isNotEmpty()) {
                        "共 ${state.providers.size} 项代理来源与规则集"
                    } else {
                        "此配置的代理来源与规则集的运行状态"
                    },
                    onClick = onOpenProviders,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Article,
                    iconColor = ClashColors.BadgeBlue,
                    title = "日志",
                    subtitle = "实时抓包日志流与历史日志管理导出",
                    onClick = onOpenLogs,
                )
            }
        }
    }
    }
}
