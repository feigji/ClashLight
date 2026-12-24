package com.github.kr328.clash.ui.screens

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.github.kr328.clash.RestartReceiver
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.store.UiStore.Companion.mainActivityAlias
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashIconBadge
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.SpeedUnit
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashAccent
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VpnSettingsScreen(
    state: ClashUiState,
    uiStore: UiStore,
    serviceStore: ServiceStore,
    onBack: () -> Unit,
    onOpenAccessControl: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    var enableVpn by remember { mutableStateOf(uiStore.enableVpn) }
    var bypassPrivate by remember { mutableStateOf(serviceStore.bypassPrivateNetwork) }
    var dnsHijacking by remember { mutableStateOf(serviceStore.dnsHijacking) }
    var allowBypass by remember { mutableStateOf(serviceStore.allowBypass) }
    var allowIpv6 by remember { mutableStateOf(serviceStore.allowIpv6) }
    var systemProxy by remember { mutableStateOf(serviceStore.systemProxy) }
    var tunStack by remember { mutableStateOf(serviceStore.tunStackMode) }
    val stacks = listOf("system", "gvisor", "mixed", "mips")
    val editable = !state.isRunning

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = "VPN 与网络", onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    horizontal = layout.horizontalPadding,
                    vertical = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
            ) {
            if (state.isRunning) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ClashColors.StatusOrange.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "VPN 正在运行，部分隧道参数需停止服务后修改生效。",
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            item {
                ClashGroupedSection(title = "路由与隧道") {
                    ToggleRow(
                        title = "启用 VPN 模式",
                        subtitle = "关闭后仅运行代理服务（需手动配置代理端口）",
                        checked = enableVpn,
                        enabled = editable,
                        onCheckedChange = {
                            enableVpn = it
                            uiStore.enableVpn = it
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ToggleRow(
                        title = "绕过私有网络",
                        subtitle = "局域网与保留地址不经过 TUN 虚拟网卡",
                        checked = bypassPrivate,
                        enabled = editable && enableVpn,
                        onCheckedChange = {
                            bypassPrivate = it
                            serviceStore.bypassPrivateNetwork = it
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ToggleRow(
                        title = "DNS 劫持",
                        subtitle = "拦截 53 端口 DNS 请求交由 Clash 内核解析",
                        checked = dnsHijacking,
                        enabled = editable && enableVpn,
                        onCheckedChange = {
                            dnsHijacking = it
                            serviceStore.dnsHijacking = it
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ToggleRow(
                        title = "允许应用绕过 VPN",
                        subtitle = "允许系统及特定应用主动绕过 VPN 隧道",
                        checked = allowBypass,
                        enabled = editable && enableVpn,
                        onCheckedChange = {
                            allowBypass = it
                            serviceStore.allowBypass = it
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ToggleRow(
                        title = "允许 IPv6",
                        subtitle = "为 TUN 网卡分配 IPv6 地址与路由",
                        checked = allowIpv6,
                        enabled = editable && enableVpn,
                        onCheckedChange = {
                            allowIpv6 = it
                            serviceStore.allowIpv6 = it
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ToggleRow(
                        title = "系统 HTTP 代理",
                        subtitle = "将本地 HTTP 代理同步附加到 Android VPN（API 29+）",
                        checked = systemProxy,
                        enabled = editable && enableVpn,
                        onCheckedChange = {
                            systemProxy = it
                            serviceStore.systemProxy = it
                        },
                    )
                }
            }

            item {
                ClashGroupedSection(title = "TUN 协议栈模式") {
                    stacks.forEachIndexed { idx, mode ->
                        val selected = tunStack == mode
                        ClashGroupedRow(
                            title = mode.uppercase(Locale.US),
                            subtitle = when (mode) {
                                "system" -> "系统原生协议栈（低开销）"
                                "gvisor" -> "用户态 gVisor 协议栈（兼容性好）"
                                "mixed" -> "混合协议栈（TCP system + UDP gVisor）"
                                else -> "CMFA 默认兼容栈 (mips)"
                            },
                            showChevron = false,
                            trailingContent = {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选",
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                            onClick = if (editable) {
                                {
                                    tunStack = mode
                                    serviceStore.tunStackMode = mode
                                }
                            } else {
                                null
                            },
                        )
                        if (idx < stacks.lastIndex) ClashRowDivider(startIndent = 16.dp)
                    }
                }
            }

            item {
                ClashGroupedSection(title = "应用分流") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.SwapHoriz,
                        iconColor = ClashColors.BadgeGreen,
                        title = "按应用分流（访问控制）",
                        subtitle = "设置全部允许 / 仅允许所选 / 不允许所选应用",
                        onClick = onOpenAccessControl,
                    )
                }
            }
        }
        }
    }
}

@Composable
fun ClientSettingsScreen(
    state: ClashUiState,
    uiStore: UiStore,
    serviceStore: ServiceStore,
    onBack: () -> Unit,
    onSetSpeedUnit: (SpeedUnit) -> Unit,
    onHideFromRecentsChanged: (Boolean) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current
    val restartComponent = remember { ComponentName(context, RestartReceiver::class.java) }

    var autoRestart by remember {
        mutableStateOf(
            context.packageManager.getComponentEnabledSetting(restartComponent) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        )
    }
    var dynamicNotification by remember { mutableStateOf(serviceStore.dynamicNotification) }
    var hideFromRecents by remember { mutableStateOf(uiStore.hideFromRecents) }
    var hideAppIcon by remember { mutableStateOf(uiStore.hideAppIcon) }

    val notificationGranted = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
    val ignoringBatteryOpt = remember {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = "客户端设置", onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    horizontal = layout.horizontalPadding,
                    vertical = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
            ) {
            item {
                ClashGroupedSection(title = "运行与后台保活") {
                    ToggleRow(
                        title = "开机 / 更新后自动恢复",
                        subtitle = "若重启前 VPN 处于开启状态则自动恢复服务",
                        checked = autoRestart,
                        onCheckedChange = { enabled ->
                            autoRestart = enabled
                            context.packageManager.setComponentEnabledSetting(
                                restartComponent,
                                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP,
                            )
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ToggleRow(
                        title = "通知栏实时网速通知",
                        subtitle = "开启后在通知栏每秒刷新上下行速度，关闭更省电",
                        checked = dynamicNotification,
                        onCheckedChange = {
                            dynamicNotification = it
                            serviceStore.dynamicNotification = it
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ToggleRow(
                        title = "从最近任务卡片隐藏",
                        subtitle = "返回桌面后自动不留卡片，避免误划杀进程（日常配合磁贴启停）",
                        checked = hideFromRecents,
                        onCheckedChange = {
                            hideFromRecents = it
                            uiStore.hideFromRecents = it
                            onHideFromRecentsChanged(it)
                        },
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ClashGroupedRow(
                        icon = Icons.Rounded.Notifications,
                        iconColor = if (notificationGranted) ClashColors.BadgeGreen else ClashColors.BadgeOrange,
                        title = "通知权限状态",
                        subtitle = if (notificationGranted) "已允许 · 状态栏保留 VPN 运行图标" else "未开启 · 点击前往系统应用通知设置",
                        trailingText = if (notificationGranted) "已开启" else "去开启",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconColor = if (ignoringBatteryOpt) ClashColors.BadgeGreen else ClashColors.BadgeOrange,
                        title = "省电策略自检（红米 / HyperOS 建议无限制）",
                        subtitle = if (ignoringBatteryOpt) "已放行电池优化" else "建议在应用管理中将省电策略设为「无限制」",
                        trailingText = if (ignoringBatteryOpt) "已放行" else "查看",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                    )
                }
            }

            item {
                ClashGroupedSection(title = "隐私与快捷") {
                    ToggleRow(
                        title = "隐藏桌面应用图标",
                        subtitle = "隐藏后可在系统拨号盘输入 *#*#252745444#*#* 重新打开 ClashLight",
                        checked = hideAppIcon,
                        onCheckedChange = { hidden ->
                            hideAppIcon = hidden
                            uiStore.hideAppIcon = hidden
                            context.packageManager.setComponentEnabledSetting(
                                context.mainActivityAlias,
                                if (hidden) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                                else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                PackageManager.DONT_KILL_APP,
                            )
                            if (hidden) {
                                onFeedback("已隐藏图标，拨号 *#*#252745444#*#* 可唤起")
                            }
                        },
                    )
                }
            }

            item {
                ClashGroupedSection(title = "流量速度单位") {
                    SpeedUnit.entries.forEachIndexed { idx, unit ->
                        val selected = state.speedUnit == unit
                        ClashGroupedRow(
                            icon = Icons.Rounded.Speed,
                            iconColor = ClashColors.BadgeBlue,
                            title = unit.label,
                            showChevron = false,
                            trailingContent = {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选",
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                            onClick = { onSetSpeedUnit(unit) },
                        )
                        if (idx < SpeedUnit.entries.lastIndex) ClashRowDivider()
                    }
                }
            }
        }
        }
    }
}

@Composable
fun AppearanceScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onSelectAccent: (ClashAccent) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = "外观", onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    horizontal = layout.horizontalPadding,
                    vertical = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
            ) {
            item {
                ClashGroupedSection(title = "强调色") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ClashAccent.entries.forEach { accent ->
                                val selected = state.accent == accent
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(accent.color)
                                        .clickable { onSelectAccent(accent) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = accent.label,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "当前强调色：${state.accent.label}",
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            item {
                ClashGroupedSection(title = "主题与深色模式") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Contrast,
                        iconColor = ClashColors.BadgeIndigo,
                        title = "浅色外观",
                        subtitle = "阶段 1 默认浅灰画布 + 白色大圆角卡片；深色模式与纯黑外观将在阶段 3 完整接入",
                        trailingText = "阶段 3",
                        showChevron = false,
                    )
                }
            }
        }
        }
    }
}

@Composable
fun GeoResourcesScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onOpenLegacyGeoImport: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    LaunchedEffect(Unit) { onRefresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = "Geo 资源", onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    horizontal = layout.horizontalPadding,
                    vertical = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
            ) {
            item {
                ClashGroupedSection(title = "本地已安装数据库") {
                    state.geoFiles.forEachIndexed { idx, geo ->
                        val detail = if (geo.exists) {
                            val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                .format(Date(geo.lastModified))
                            "${geo.fileName} · ${TrafficFormat.formatBytes(geo.sizeBytes)} · $date"
                        } else {
                            "${geo.fileName} · 未安装（${geo.description}）"
                        }
                        ClashGroupedRow(
                            icon = Icons.Rounded.Public,
                            iconColor = if (geo.exists) ClashColors.BadgeGreen else ClashColors.BadgeIndigo,
                            title = geo.title,
                            subtitle = detail,
                            showChevron = false,
                        )
                        if (idx < state.geoFiles.lastIndex) ClashRowDivider()
                    }
                }
            }

            item {
                ClashGroupedSection(title = "导入与管理") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Settings,
                        iconColor = ClashColors.BadgeBlue,
                        title = "从本地导入 GeoIP / GeoSite / Country / ASN",
                        subtitle = "打开兼容导入界面（阶段 3 将升级为原生在线一键同步）",
                        onClick = onOpenLegacyGeoImport,
                    )
                }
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
    onOpenProfiles: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val stats = state.storageStats
    LaunchedEffect(Unit) { onRefresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = "存储空间", onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    horizontal = layout.horizontalPadding,
                    vertical = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
            ) {
            item {
                ClashGroupedSection(title = "占用明细（总计 ${TrafficFormat.formatBytes(stats.totalBytes)}）") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Storage,
                        iconColor = ClashColors.BadgeBlue,
                        title = "已导入配置 (imported)",
                        trailingText = TrafficFormat.formatBytes(stats.importedBytes),
                        showChevron = false,
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.Public,
                        iconColor = ClashColors.BadgeGreen,
                        title = "Geo 数据库与核心目录 (clash)",
                        trailingText = TrafficFormat.formatBytes(stats.geoBytes),
                        showChevron = false,
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.Description,
                        iconColor = ClashColors.BadgeOrange,
                        title = "历史日志缓存 (logs)",
                        trailingText = TrafficFormat.formatBytes(stats.logsBytes),
                        showChevron = false,
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.CleaningServices,
                        iconColor = ClashColors.BadgePurple,
                        title = "未提交临时缓存 (pending)",
                        trailingText = TrafficFormat.formatBytes(stats.pendingBytes),
                        showChevron = false,
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.Shield,
                        iconColor = ClashColors.BadgeIndigo,
                        title = "本地数据库 (databases)",
                        trailingText = TrafficFormat.formatBytes(stats.dbBytes),
                        showChevron = false,
                    )
                }
            }

            item {
                ClashGroupedSection(title = "安全清理") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.CleaningServices,
                        iconColor = ClashColors.BadgeOrange,
                        title = "清理历史日志缓存",
                        subtitle = "释放 cacheDir/logs 下的历史日志文件",
                        onClick = onClearLogs,
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.CleaningServices,
                        iconColor = ClashColors.BadgePurple,
                        title = "清理未提交配置缓存",
                        subtitle = "释放 filesDir/pending 下的临时文件",
                        onClick = onClearPending,
                    )
                }
            }

            item {
                ClashGroupedSection(title = "备份与恢复") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Description,
                        iconColor = ClashColors.BadgeBlue,
                        title = "配置文件导入 / 导出",
                        subtitle = "已启用 Android 系统自动备份（full_backup_content.xml）；点击进入订阅管理可逐份浏览导出配置",
                        onClick = onOpenProfiles,
                    )
                }
            }
        }
        }
    }
}

@Composable
fun AboutScreen(
    state: ClashUiState,
    onBack: (() -> Unit)?,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current
    val appVersion = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${info.longVersionCode})"
        }.getOrDefault("2.11.39")
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = "关于 ClashLight", onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    horizontal = layout.horizontalPadding,
                    vertical = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
            ) {
            item {
                ClashCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ClashIconBadge(
                            icon = Icons.Rounded.Shield,
                            backgroundColor = palette.accent,
                            size = 64.dp,
                            iconSize = 36.dp,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "ClashLight",
                            color = palette.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "版本 $appVersion · 内核 ${state.coreVersion}",
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "包名：${context.packageName}",
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            item {
                ClashGroupedSection(title = "帮助与文档") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Description,
                        iconColor = ClashColors.BadgeBlue,
                        title = "Mihomo / Clash Meta 文档",
                        subtitle = "wiki.metacubex.one",
                        onClick = { openUrl("https://wiki.metacubex.one/") },
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.Code,
                        iconColor = ClashColors.BadgeIndigo,
                        title = "ClashMetaForAndroid 上游仓库",
                        subtitle = "github.com/MetaCubeX/ClashMetaForAndroid",
                        onClick = { openUrl("https://github.com/MetaCubeX/ClashMetaForAndroid") },
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.Code,
                        iconColor = ClashColors.BadgeGreen,
                        title = "mihomo 内核源码",
                        subtitle = "github.com/MetaCubeX/mihomo",
                        onClick = { openUrl("https://github.com/MetaCubeX/mihomo") },
                    )
                }
            }

            item {
                ClashGroupedSection(title = "开源许可与致谢") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Info,
                        iconColor = ClashColors.BadgePurple,
                        title = "GPL-3.0 开源协议",
                        subtitle = "基于 MetaCubeX/ClashMetaForAndroid 与 mihomo 内核构建，UI 设计语言参考 ProjectClash/Clash-Client。",
                        showChevron = false,
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    ClashGroupedRow(
        title = title,
        subtitle = subtitle,
        showChevron = false,
        trailingContent = {
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = ClashColors.StatusGreen,
                    checkedThumbColor = Color.White,
                ),
            )
        },
    )
}
