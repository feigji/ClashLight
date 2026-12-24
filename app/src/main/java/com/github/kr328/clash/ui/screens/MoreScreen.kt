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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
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
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette

@Composable
fun MoreScreen(
    state: ClashUiState,
    listState: LazyListState = rememberLazyListState(),
    onOpenVpnSettings: () -> Unit,
    onOpenAccessControl: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenOverrides: () -> Unit,
    onOpenMetaFeatures: () -> Unit,
    onOpenClientSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenGeoResources: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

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
            item(key = "more_title") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = if (layout.isTabletLandscape) Alignment.CenterStart else Alignment.Center,
                ) {
                    Text(
                        text = "更多",
                        color = palette.textPrimary,
                        fontSize = if (layout.isTabletLandscape) layout.sp(24f) else layout.sp(18f),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

        item(key = "section_connection") {
            ClashGroupedSection(title = "连接行为") {
                ClashGroupedRow(
                    icon = Icons.Rounded.SwapHoriz,
                    iconColor = ClashColors.BadgeBlue,
                    title = "VPN 与网络",
                    subtitle = "TUN 栈、绕过局域网、DNS 劫持与系统代理",
                    onClick = onOpenVpnSettings,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Apps,
                    iconColor = ClashColors.BadgeGreen,
                    title = "按应用分流",
                    subtitle = "黑白名单访问控制与已安装应用管理",
                    onClick = onOpenAccessControl,
                )
            }
        }

        item(key = "section_profiles_override") {
            ClashGroupedSection(title = "配置与覆写") {
                ClashGroupedRow(
                    icon = Icons.Rounded.Layers,
                    iconColor = ClashColors.BadgeBlue,
                    title = "订阅与配置",
                    subtitle = if (state.profiles.isNotEmpty()) {
                        "已保存 ${state.profiles.size} 份配置 · 当前：${state.activeProfile?.name ?: "未选"}"
                    } else {
                        "导入订阅链接、本地文件、扫码与定时更新"
                    },
                    onClick = onOpenProfiles,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Tune,
                    iconColor = ClashColors.BadgePurple,
                    title = "配置覆写",
                    subtitle = "常规端口、外部控制器、日志与 DNS 覆写",
                    onClick = onOpenOverrides,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.AutoAwesome,
                    iconColor = ClashColors.BadgeIndigo,
                    title = "Meta 高级特性",
                    subtitle = "统一延迟、流量嗅探 Sniffer 与 Age 密钥助手",
                    onClick = onOpenMetaFeatures,
                )
            }
        }

        item(key = "section_app_settings") {
            ClashGroupedSection(title = "应用设置") {
                ClashGroupedRow(
                    icon = Icons.Rounded.Settings,
                    iconColor = ClashColors.BadgePurple,
                    title = "客户端设置",
                    subtitle = "自动重启、动态通知、最近任务隐藏与保活自检",
                    onClick = onOpenClientSettings,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Contrast,
                    iconColor = ClashColors.BadgeIndigo,
                    title = "外观",
                    subtitle = "强调色、语言与深色外观（深色模式阶段 3）",
                    trailingText = state.accent.label,
                    onClick = onOpenAppearance,
                )
            }
        }

        item(key = "section_data_resources") {
            ClashGroupedSection(title = "数据与资源") {
                ClashGroupedRow(
                    icon = Icons.Rounded.Public,
                    iconColor = ClashColors.BadgeGreen,
                    title = "Geo 资源",
                    subtitle = "GeoIP、GeoSite、Country 与 ASN 数据管理",
                    onClick = onOpenGeoResources,
                )
                ClashRowDivider()
                ClashGroupedRow(
                    icon = Icons.Rounded.Storage,
                    iconColor = ClashColors.BadgeIndigo,
                    title = "存储空间",
                    subtitle = "配置、数据、缓存与备份恢复",
                    trailingText = TrafficFormat.formatBytes(state.storageStats.totalBytes),
                    onClick = onOpenStorage,
                )
            }
        }

        item(key = "section_about") {
            ClashGroupedSection(title = "关于") {
                ClashGroupedRow(
                    icon = Icons.Rounded.Info,
                    iconColor = ClashColors.BadgeBlue,
                    title = "关于 ClashLight",
                    subtitle = "版本、内核、帮助文档与开源协议",
                    onClick = onOpenAbout,
                )
            }
        }
    }
    }
}
