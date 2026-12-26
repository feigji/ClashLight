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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.github.kr328.clash.BuildConfig
import com.github.kr328.clash.service.model.AccessControlMode
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Matches iOS ClashMoreView (ClashMoreCatalog.swift) adapted for Clash Light:
 * - Zero dev/stage placeholder text
 * - All Android-only entries open native iOS-styled Compose screens
 */
@Composable
fun MoreScreen(
    state: ClashUiState,
    serviceStore: ServiceStore,
    onOpenVpnSettings: () -> Unit,
    onOpenAccessControl: () -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenOverrides: () -> Unit,
    onOpenClientSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenGeoResources: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var accessControlSummary by remember { mutableStateOf("全部应用") }

    LaunchedEffect(lifecycleOwner, serviceStore) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            accessControlSummary = withContext(Dispatchers.IO) {
                when (serviceStore.accessControlMode) {
                    AccessControlMode.AcceptAll -> "全部应用"
                    AccessControlMode.AcceptSelected -> "仅允许 ${serviceStore.accessControlPackages.size} 个"
                    AccessControlMode.DenySelected -> "已排除 ${serviceStore.accessControlPackages.size} 个"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "更多",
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
                    ClashGroupedSection(title = "连接与路由") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.VpnKey,
                            iconColor = ClashColors.BadgeBlue,
                            title = "VPN",
                            subtitle = "私有网络绕过、系统代理、TUN 栈与 IPv6",
                            onClick = onOpenVpnSettings,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Apps,
                            iconColor = ClashColors.BadgeCyan,
                            title = "按应用分流",
                            subtitle = "指定经过或绕过代理的本机应用",
                            trailingText = accessControlSummary,
                            onClick = onOpenAccessControl,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Dns,
                            iconColor = ClashColors.BadgeTeal,
                            title = "DNS 设置",
                            subtitle = "上游服务器、Fake-IP 与本地 Hosts 覆写",
                            trailingText = if (state.persistOverride.dns.enable == true) "已覆写" else "默认",
                            onClick = onOpenDnsSettings,
                        )
                    }

                    ClashGroupedSection(title = "配置与覆写") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Inventory2,
                            iconColor = ClashColors.BadgeIndigo,
                            title = "配置中心",
                            subtitle = "管理订阅链接、用量、更新与本地配置",
                            trailingText = "${state.profiles.size} 份",
                            onClick = onOpenProfiles,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Tune,
                            iconColor = ClashColors.BadgeOrange,
                            title = "配置覆写",
                            subtitle = "统一延迟、TCP 并发、嗅探与外部控制",
                            onClick = onOpenOverrides,
                        )
                    }

                    ClashGroupedSection(title = "设置") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Settings,
                            iconColor = ClashColors.BadgePurple,
                            title = "客户端设置",
                            subtitle = "速率单位、测速地址与切换行为",
                            onClick = onOpenClientSettings,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Palette,
                            iconColor = ClashColors.BadgeIndigo,
                            title = "外观",
                            subtitle = "主题模式、纯黑深色与强调色",
                            trailingText = state.themeMode.label,
                            onClick = onOpenAppearance,
                        )
                    }

                    ClashGroupedSection(title = "数据与资源") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Public,
                            iconColor = ClashColors.BadgeGreen,
                            title = "Geo 数据库",
                            subtitle = "GeoIP、GeoSite、Country 与 ASN 文件管理",
                            trailingText = "${state.geoFiles.count { it.exists }}/${state.geoFiles.size}",
                            onClick = onOpenGeoResources,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Storage,
                            iconColor = ClashColors.BadgeIndigo,
                            title = "存储空间",
                            subtitle = "本机配置、Geo 与缓存占用清理",
                            trailingText = TrafficFormat.formatBytes(state.storageStats.totalBytes),
                            onClick = onOpenStorage,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.Backup,
                            iconColor = ClashColors.BadgeBlue,
                            title = "备份与恢复",
                            subtitle = "导出或恢复应用偏好、覆写与订阅清单",
                            onClick = onOpenBackup,
                        )
                    }

                    ClashGroupedSection {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Info,
                            iconColor = ClashColors.BadgeBlue,
                            title = "关于 Clash Light",
                            trailingText = "v${BuildConfig.VERSION_NAME}",
                            onClick = onOpenAbout,
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}
