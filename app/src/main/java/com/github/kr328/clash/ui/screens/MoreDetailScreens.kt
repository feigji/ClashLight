package com.github.kr328.clash.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.pm.PackageInfoCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.BuildConfig
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.store.UiStore.Companion.mainActivityAlias
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashCatCircleIcon
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashSegmentedControl
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.ClashWarningBannerCard
import com.github.kr328.clash.ui.components.IosBorderlessTextField
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosPrimaryButton
import com.github.kr328.clash.ui.components.IosToggleRow
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.Ipv6CombinationAdvisor
import com.github.kr328.clash.ui.state.SpeedUnit
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashAccent
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.ClashThemeMode
import com.github.kr328.clash.ui.theme.LocalClashPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VpnSettingsScreen(
    state: ClashUiState,
    serviceStore: ServiceStore,
    onBack: () -> Unit,
    onSavedMessage: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    var bypassPrivate by remember { mutableStateOf(serviceStore.bypassPrivateNetwork) }
    var dnsHijacking by remember { mutableStateOf(serviceStore.dnsHijacking) }
    var systemProxy by remember { mutableStateOf(serviceStore.systemProxy) }
    var allowBypass by remember { mutableStateOf(serviceStore.allowBypass) }
    var allowIpv6 by remember { mutableStateOf(serviceStore.allowIpv6) }
    var tunStack by remember { mutableStateOf(serviceStore.tunStackMode) }

    val ipv6Warnings = remember(
        allowIpv6,
        state.persistOverride.ipv6,
        state.persistOverride.dns.enable,
        state.persistOverride.dns.ipv6,
        state.activeProfileIpv6Facts,
    ) {
        Ipv6CombinationAdvisor.evaluateWarnings(
            allowIpv6 = allowIpv6,
            overrideCoreIpv6 = state.persistOverride.ipv6,
            overrideDnsEnable = state.persistOverride.dns.enable,
            overrideDnsIpv6 = state.persistOverride.dns.ipv6,
            profileFacts = state.activeProfileIpv6Facts,
        )
    }

    val stacks = listOf("mips", "gvisor", "system", "mixed")
    val stackOptions = listOf("MIPS", "gVisor", "System", "Mixed")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "VPN",
            onBack = onBack,
            centeredTitle = true,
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
                    ClashGroupedSection(
                        title = "路由与隧道",
                        footer = "修改 VPN 隧道选项后，在下次启动连接时生效。",
                    ) {
                        IosToggleRow(
                            title = "绕过私有网络",
                            subtitle = "局域网与内网地址不经过 VPN 隧道",
                            checked = bypassPrivate,
                            onCheckedChange = {
                                bypassPrivate = it
                                serviceStore.bypassPrivateNetwork = it
                                onSavedMessage("已更新路由设置，下次连接生效")
                            },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "DNS 劫持",
                            subtitle = "自动接管 VPN 内的 DNS 请求并交由内核解析",
                            checked = dnsHijacking,
                            onCheckedChange = {
                                dnsHijacking = it
                                serviceStore.dnsHijacking = it
                                onSavedMessage("已更新 DNS 劫持设置")
                            },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "附加 HTTP 系统代理",
                            subtitle = "为兼容应用提供本机代理信息（Android 10+）",
                            checked = systemProxy,
                            onCheckedChange = {
                                systemProxy = it
                                serviceStore.systemProxy = it
                            },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "允许应用绕过 VPN",
                            subtitle = "允许声明绕过权限的本机应用直连网络",
                            checked = allowBypass,
                            onCheckedChange = {
                                allowBypass = it
                                serviceStore.allowBypass = it
                            },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "允许 IPv6",
                            subtitle = "为虚拟网卡分配 IPv6 地址与路由",
                            checked = allowIpv6,
                            onCheckedChange = {
                                allowIpv6 = it
                                serviceStore.allowIpv6 = it
                                onSavedMessage("已更新 IPv6 设置，下次连接生效")
                            },
                        )
                    }

                    ipv6Warnings.forEach { warning ->
                        ClashWarningBannerCard(
                            title = warning.title,
                            message = warning.message,
                        )
                    }

                    ClashGroupedSection(
                        title = "TUN 协议栈",
                        footer = "默认使用 MIPS（MetaCubeX mipstack）；如遇网络兼容问题，可切换 gVisor、System 或 Mixed（下次连接生效）。",
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ClashSegmentedControl(
                                options = stackOptions,
                                // Matches Go native/tun/tun.go:20-23 (unknown values fall back to TunSystem -> index 2).
                                selectedIndex = stacks.indexOf(tunStack.lowercase()).let { if (it >= 0) it else 2 },
                                onSelect = { idx ->
                                    tunStack = stacks[idx]
                                    serviceStore.tunStackMode = tunStack
                                    onSavedMessage("已切换 TUN 协议栈为 ${stackOptions[idx]}，下次连接生效")
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

@Composable
fun ClientSettingsScreen(
    state: ClashUiState,
    uiStore: UiStore,
    onBack: () -> Unit,
    onSelectSpeedUnit: (SpeedUnit) -> Unit,
    onCloseConnectionsOnSwitchChange: (Boolean) -> Unit,
    onSaveDelayTestUrl: (String) -> Unit,
    onHideFromRecentsChanged: (Boolean) -> Unit = {},
    onFeedback: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current

    var hideAppIcon by remember { mutableStateOf(uiStore.hideAppIcon) }
    var hideFromRecents by remember { mutableStateOf(uiStore.hideFromRecents) }
    var delayUrlDraft by remember(state.delayTestUrl) { mutableStateOf(state.delayTestUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "客户端设置",
            onBack = onBack,
            centeredTitle = true,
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
                    ClashGroupedSection(
                        footer = "切换节点或出站模式时立即断开旧连接，避免长连接继续沿用原线路。",
                    ) {
                        IosToggleRow(
                            title = "切换节点或模式时关闭连接",
                            checked = state.closeConnectionsOnSwitch,
                            onCheckedChange = onCloseConnectionsOnSwitchChange,
                        )
                    }

                    ClashGroupedSection(title = "流量统计") {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "速率单位",
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                            )
                            val units = SpeedUnit.entries
                            ClashSegmentedControl(
                                options = units.map { it.label },
                                selectedIndex = units.indexOf(state.speedUnit).coerceAtLeast(0),
                                onSelect = { idx -> onSelectSpeedUnit(units[idx]) },
                            )
                        }
                    }

                    ClashGroupedSection(
                        title = "延迟测试地址",
                        footer = "用于单节点延迟测试（URLTest），默认使用 Google 204 接口。",
                    ) {
                        IosBorderlessTextField(
                            value = delayUrlDraft,
                            onValueChange = { delayUrlDraft = it },
                            placeholder = "https://www.gstatic.com/generate_204",
                            singleLine = true,
                            monospace = true,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            IosPrimaryButton(
                                text = "保存测速地址",
                                onClick = {
                                    onSaveDelayTestUrl(delayUrlDraft)
                                    onFeedback("已更新延迟测试地址")
                                },
                            )
                        }
                    }

                    ClashGroupedSection(
                        title = "桌面与隐私",
                        footer = "隐藏桌面图标后，可在系统拨号盘输入 *#*#252745444#*#* 重新打开 Clash Light。",
                    ) {
                        IosToggleRow(
                            title = "从最近任务列表中隐藏",
                            subtitle = "划卡或切换任务时不显示应用卡片（VPN 仍正常保活）",
                            checked = hideFromRecents,
                            onCheckedChange = { hidden ->
                                hideFromRecents = hidden
                                uiStore.hideFromRecents = hidden
                                onHideFromRecentsChanged(hidden)
                            },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "隐藏应用桌面图标",
                            subtitle = "仅保留快捷开关磁贴与拨号盘入口",
                            checked = hideAppIcon,
                            onCheckedChange = { hidden ->
                                hideAppIcon = hidden
                                uiStore.hideAppIcon = hidden
                                runCatching {
                                    context.packageManager.setComponentEnabledSetting(
                                        context.mainActivityAlias,
                                        if (hidden) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                                        else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                        PackageManager.DONT_KILL_APP,
                                    )
                                }
                                onFeedback(if (hidden) "已隐藏桌面图标" else "已恢复桌面图标")
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

/**
 * Matches iOS AppSettingsViews.swift (Appearance):
 * - Theme Mode: System / Light / Dark
 * - Pure Black in Dark Mode toggle
 * - 7 Accent Colors with live preview
 */
@Composable
fun AppearanceScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onSelectThemeMode: (ClashThemeMode) -> Unit,
    onPureBlackDarkChange: (Boolean) -> Unit,
    onSelectAccent: (ClashAccent) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val themeModes = ClashThemeMode.entries

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "外观",
            onBack = onBack,
            centeredTitle = true,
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
                    ClashGroupedSection(
                        title = "主题",
                        footer = "「深色模式下使用纯黑」适合 OLED 屏幕，将背景画布切换为纯黑色。",
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "外观模式",
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                            )
                            ClashSegmentedControl(
                                options = themeModes.map { it.label },
                                selectedIndex = themeModes.indexOf(state.themeMode).coerceAtLeast(0),
                                onSelect = { idx -> onSelectThemeMode(themeModes[idx]) },
                            )
                        }
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "深色模式下使用纯黑",
                            checked = state.pureBlackDark,
                            onCheckedChange = onPureBlackDarkChange,
                        )
                    }

                    ClashGroupedSection(title = "强调色") {
                        ClashAccent.entries.forEachIndexed { idx, accent ->
                            val selected = accent == state.accent
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .iosRowClickable { onSelectAccent(accent) }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(accent.color),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = accent.label,
                                    color = palette.textPrimary,
                                    fontSize = 16.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选中",
                                        tint = accent.color,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            if (idx < ClashAccent.entries.lastIndex) {
                                ClashRowDivider(startIndent = 44.dp)
                            }
                        }
                    }

                    ClashGroupedSection {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "文字大小自动跟随系统字体缩放设置。",
                                color = palette.textSecondary,
                                fontSize = 13.5.sp,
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
 * Pure Compose iOS-style Geo Databases screen with direct SAF import (replaces legacy XML jump, zero dev text!).
 */
@Composable
fun GeoResourcesScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onImportGeoFile: (fileName: String, uri: android.net.Uri) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    var pendingFileName by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val targetName = pendingFileName
        pendingFileName = null
        if (uri != null && targetName != null) {
            onImportGeoFile(targetName, uri)
        }
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "Geo 数据库",
            onBack = onBack,
            centeredTitle = true,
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
                    ClashGroupedSection(
                        title = "已安装数据库",
                        footer = "点按任意条目可从本地文件直接导入并替换对应 Geo 数据库文件，下次连接生效。",
                    ) {
                        state.geoFiles.forEachIndexed { idx, file ->
                            val statusSub = if (file.exists) {
                                "${TrafficFormat.formatBytes(file.sizeBytes)} · 更新于 ${dateFormat.format(Date(file.lastModified))}"
                            } else {
                                "尚未安装 · 点按选择本地 ${file.fileName} 导入"
                            }
                            ClashGroupedRow(
                                icon = Icons.Rounded.Public,
                                iconColor = if (file.exists) ClashColors.BadgeGreen else palette.textTertiary,
                                title = file.title,
                                subtitle = statusSub,
                                trailingText = if (file.exists) "替换" else "导入",
                                trailingColor = palette.accent,
                                onClick = {
                                    pendingFileName = file.fileName
                                    filePicker.launch(arrayOf("*/*"))
                                },
                            )
                            if (idx < state.geoFiles.lastIndex) {
                                ClashRowDivider()
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

@Composable
fun StorageScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onClearLogs: () -> Unit,
    onClearPending: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val stats = state.storageStats

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "存储空间",
            onBack = onBack,
            centeredTitle = true,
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
                    ClashGroupedSection(title = "本机占用") {
                        ClashGroupedRow(
                            title = "总占用空间",
                            trailingText = TrafficFormat.formatBytes(stats.totalBytes),
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "已导入配置与订阅",
                            trailingText = TrafficFormat.formatBytes(stats.importedBytes),
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "Geo 与核心缓存",
                            trailingText = TrafficFormat.formatBytes(stats.geoBytes),
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "本地数据库",
                            trailingText = TrafficFormat.formatBytes(stats.dbBytes),
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "历史日志缓存",
                            trailingText = TrafficFormat.formatBytes(stats.logsBytes),
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "临时待提交目录",
                            trailingText = TrafficFormat.formatBytes(stats.pendingBytes),
                            showChevron = false,
                        )
                    }

                    ClashGroupedSection(title = "清理") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.DeleteOutline,
                            iconColor = ClashColors.BadgeOrange,
                            title = "清理历史日志缓存",
                            subtitle = "释放 ${TrafficFormat.formatBytes(stats.logsBytes)}",
                            showChevron = false,
                            onClick = onClearLogs,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.DeleteOutline,
                            iconColor = ClashColors.BadgeBlue,
                            title = "清理未提交临时文件",
                            subtitle = "释放 ${TrafficFormat.formatBytes(stats.pendingBytes)}",
                            showChevron = false,
                            onClick = onClearPending,
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

private const val CLASH_LIGHT_REPO_URL = "https://github.com/feigji/ClashLight"

private data class AboutExternalLink(
    val title: String,
    val subtitle: String,
    val url: String,
)

private val ABOUT_ACKNOWLEDGMENTS = listOf(
    AboutExternalLink(
        title = "ProjectClash / Clash-Client",
        subtitle = "品牌猫咪图标资产与界面交互设计参考（GPL-3.0）",
        url = "https://github.com/ProjectClash/Clash-Client",
    ),
    AboutExternalLink(
        title = "ClashMeta for Android",
        subtitle = "Android VPN 服务、核心桥接与配置数据库基础（GPL-3.0）",
        url = "https://github.com/MetaCubeX/ClashMetaForAndroid",
    ),
    AboutExternalLink(
        title = "MetaCubeX / mihomo",
        subtitle = "高性能规则代理核心引擎（GPL-3.0）",
        url = "https://github.com/MetaCubeX/mihomo",
    ),
    AboutExternalLink(
        title = "MetaCubeX / meta-rules-dat",
        subtitle = "内置 GeoIP、GeoSite、ASN 与规则集数据",
        url = "https://github.com/MetaCubeX/meta-rules-dat",
    ),
)

private data class OpenSourceLicenseEntry(
    val name: String,
    val description: String,
    val license: String,
    val url: String? = null,
)

private data class OpenSourceLicenseSection(
    val title: String,
    val footer: String? = null,
    val entries: List<OpenSourceLicenseEntry>,
)

private val OPEN_SOURCE_LICENSE_SECTIONS = listOf(
    OpenSourceLicenseSection(
        title = "内置组件",
        entries = listOf(
            OpenSourceLicenseEntry(
                name = "Clash Light",
                description = "本应用客户端源码与界面实现",
                license = "GPL-3.0",
                url = CLASH_LIGHT_REPO_URL,
            ),
            OpenSourceLicenseEntry(
                name = "MetaCubeX / mihomo",
                description = "内置代理核心引擎（libclash.so，含 gVisor TUN 栈与规则路由）",
                license = "GPL-3.0",
                url = "https://github.com/MetaCubeX/mihomo",
            ),
            OpenSourceLicenseEntry(
                name = "ClashMeta for Android",
                description = "Android VPN 服务框架、Go/JNI 桥接、核心进程与本地数据库基础",
                license = "GPL-3.0",
                url = "https://github.com/MetaCubeX/ClashMetaForAndroid",
            ),
            OpenSourceLicenseEntry(
                name = "ProjectClash / Clash-Client",
                description = "品牌猫咪图标资产（ic_launcher_cat / ic_status_cat）与界面设计参考",
                license = "GPL-3.0",
                url = "https://github.com/ProjectClash/Clash-Client",
            ),
            OpenSourceLicenseEntry(
                name = "MetaCubeX / meta-rules-dat",
                description = "内置 GeoIP、GeoSite、GeoLite2-ASN 与规则集数据文件",
                license = "见上游仓库",
                url = "https://github.com/MetaCubeX/meta-rules-dat",
            ),
        ),
    ),
    OpenSourceLicenseSection(
        title = "框架",
        entries = listOf(
            OpenSourceLicenseEntry(
                name = "Kotlin & kotlinx",
                description = "Kotlin 2.1 标准库、kotlinx.coroutines 与 kotlinx.serialization",
                license = "Apache-2.0",
                url = "https://github.com/JetBrains/kotlin",
            ),
            OpenSourceLicenseEntry(
                name = "Jetpack Compose",
                description = "Compose UI、Foundation、Animation、Material 3 与 Navigation Compose",
                license = "Apache-2.0",
                url = "https://developer.android.com/compose",
            ),
            OpenSourceLicenseEntry(
                name = "AndroidX（Core / Activity / Lifecycle / Room）",
                description = "Core KTX、Activity Compose、Lifecycle 与 Room 本地配置数据库",
                license = "Apache-2.0",
                url = "https://developer.android.com/jetpack/androidx",
            ),
            OpenSourceLicenseEntry(
                name = "kaidl",
                description = "跨进程 Binder / AIDL 接口代码生成与运行时",
                license = "MIT",
                url = "https://github.com/Kr328/kaidl",
            ),
            OpenSourceLicenseEntry(
                name = "RikkaX MultiProcess Preference",
                description = "多进程共享偏好设置存储（界面与 VPN 服务配置同步）",
                license = "MIT",
                url = "https://github.com/RikkaApps/RikkaX",
            ),
            OpenSourceLicenseEntry(
                name = "Quickie（quickie-bundled）",
                description = "配置中心二维码扫描导入组件",
                license = "MIT",
                url = "https://github.com/G00fY2/quickie",
            ),
            OpenSourceLicenseEntry(
                name = "Go Runtime & 标准库",
                description = "用于编译与运行 mihomo 核心本地库（libclash.so）",
                license = "BSD-3-Clause",
                url = "https://go.dev/",
            ),
        ),
    ),
    OpenSourceLicenseSection(
        title = "系统框架",
        entries = listOf(
            OpenSourceLicenseEntry(
                name = "Android Open Source Project (AOSP) / Android SDK",
                description = "VpnService 虚拟网卡隧道、TileService 快捷开关磁贴、FileProvider 与系统通知接口",
                license = "Apache-2.0",
                url = "https://source.android.com/",
            ),
        ),
    ),
)

private fun openExternalBrowser(
    context: Context,
    url: String,
    onError: (String) -> Unit,
) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onError("无法打开链接：$url")
    }
}

/**
 * Matches iOS ClashAboutView.swift:
 * - 64x64 ProjectClash cat icon + "Clash Light" + version + core version
 * - Clickable repository link & verified upstream acknowledgments with external-link icons
 * - Navigation entry pushing right-to-left into OpenSourceLicensesScreen
 */
@Composable
fun AboutScreen(
    state: ClashUiState,
    onBack: (() -> Unit)?,
    onOpenLicenses: () -> Unit,
    onFeedback: (String, Boolean) -> Unit = { _, _ -> },
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current
    val (pkgVersionName, pkgVersionCode) = remember(context) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val name = info.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
            val code = PackageInfoCompat.getLongVersionCode(info)
            name to code
        }.getOrElse {
            BuildConfig.VERSION_NAME to BuildConfig.VERSION_CODE.toLong()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "关于 Clash Light",
            onBack = onBack,
            centeredTitle = onBack != null,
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
                    // Header card (ClashAboutView.swift:248-358: 64x64 icon + title2 SemiBold)
                    ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ClashCatCircleIcon(tint = palette.accent, size = 64.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Clash Light",
                                    color = palette.textPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "基于 ClashMeta / mihomo 内核构建",
                                    color = palette.textSecondary,
                                    fontSize = 14.sp,
                                )
                                Text(
                                    text = "版本 $pkgVersionName ($pkgVersionCode)",
                                    color = palette.textSecondary,
                                    fontSize = 13.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }

                    ClashGroupedSection(title = "组件") {
                        ClashGroupedRow(
                            title = "mihomo 内核",
                            subtitle = "完整保留 ClashMeta 规则、策略组与协议能力",
                            trailingText = state.coreVersion,
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "应用包名",
                            trailingText = BuildConfig.APPLICATION_ID,
                            showChevron = false,
                        )
                    }

                    ClashGroupedSection(title = "开源仓库") {
                        ExternalLinkRow(
                            title = "Clash Light 仓库",
                            subtitle = CLASH_LIGHT_REPO_URL,
                            onClick = {
                                openExternalBrowser(context, CLASH_LIGHT_REPO_URL) { msg ->
                                    onFeedback(msg, true)
                                }
                            },
                        )
                    }

                    ClashGroupedSection(title = "致谢") {
                        ABOUT_ACKNOWLEDGMENTS.forEachIndexed { idx, item ->
                            ExternalLinkRow(
                                title = item.title,
                                subtitle = item.subtitle,
                                onClick = {
                                    openExternalBrowser(context, item.url) { msg ->
                                        onFeedback(msg, true)
                                    }
                                },
                            )
                            if (idx < ABOUT_ACKNOWLEDGMENTS.lastIndex) {
                                ClashRowDivider(startIndent = 16.dp)
                            }
                        }
                    }

                    ClashGroupedSection(
                        title = "法律与许可",
                        footer = "本软件依据 GNU General Public License v3.0 (GPL-3.0) 开源发布。",
                    ) {
                        ClashGroupedRow(
                            title = "开源许可",
                            subtitle = "查看内置组件、框架、系统框架与商标声明",
                            showChevron = true,
                            onClick = onOpenLicenses,
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

@Composable
private fun ExternalLinkRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    ClashGroupedRow(
        title = title,
        subtitle = subtitle,
        showChevron = false,
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "在浏览器中打开",
                tint = palette.textTertiary,
                modifier = Modifier.size(17.dp),
            )
        },
        onClick = onClick,
    )
}

/**
 * iOS-styled Open Source Licenses screen matching Apple's grouped structure:
 * 内置组件 / 框架 / 系统框架 / 商标.
 */
@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
    onFeedback: (String, Boolean) -> Unit = { _, _ -> },
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "开源许可",
            onBack = onBack,
            centeredTitle = true,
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
                    OPEN_SOURCE_LICENSE_SECTIONS.forEach { section ->
                        ClashGroupedSection(
                            title = section.title,
                            footer = section.footer,
                        ) {
                            section.entries.forEachIndexed { idx, entry ->
                                LicenseEntryRow(
                                    entry = entry,
                                    onClick = entry.url?.let { targetUrl ->
                                        {
                                            openExternalBrowser(context, targetUrl) { msg ->
                                                onFeedback(msg, true)
                                            }
                                        }
                                    },
                                )
                                if (idx < section.entries.lastIndex) {
                                    ClashRowDivider(startIndent = 16.dp)
                                }
                            }
                        }
                    }

                    ClashGroupedSection(
                        title = "商标",
                        footer = "完整的许可证正文与第三方版权声明亦随源代码仓库 LICENSE 与 NOTICE 文件一并分发。",
                    ) {
                        TrademarkNoticeRow(
                            title = "Android、Jetpack Compose 与 Google",
                            body = "Android、Jetpack Compose 与 Google 为 Google LLC 的商标或注册商标，本应用与 Google 无从属或赞助关系。",
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        TrademarkNoticeRow(
                            title = "Kotlin",
                            body = "Kotlin 为 Kotlin Foundation 的商标。",
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        TrademarkNoticeRow(
                            title = "图标与项目归属声明",
                            body = "Clash Light 依据 GNU General Public License v3.0 (GPL-3.0) 分发；品牌猫咪图标资产源自 ProjectClash / Clash-Client（GPL-3.0）。所有第三方项目名称与徽标归其各自版权所有者所有。",
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

@Composable
private fun LicenseEntryRow(
    entry: OpenSourceLicenseEntry,
    onClick: (() -> Unit)?,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val rowModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .iosRowClickable(onClick = onClick)
    } else {
        Modifier.fillMaxWidth()
    }

    Row(
        modifier = rowModifier.padding(
            horizontal = layout.rowHorizontalPadding,
            vertical = if (layout.isTabletLandscape) 13.dp else 11.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                color = palette.textPrimary,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = entry.description,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 17.5.sp,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = entry.license,
                color = palette.textSecondary,
                fontSize = 13.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
            if (onClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "在浏览器中打开",
                    tint = palette.textTertiary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun TrademarkNoticeRow(
    title: String,
    body: String,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = layout.rowHorizontalPadding,
                vertical = if (layout.isTabletLandscape) 13.dp else 11.dp,
            ),
    ) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            color = palette.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
    }
}
