package com.github.kr328.clash.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.common.util.grantPermissions
import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.design.model.File as ProfileDocFile
import com.github.kr328.clash.remote.FilesClient
import com.github.kr328.clash.service.model.AccessControlMode
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashSegmentedControl
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosActionItem
import com.github.kr328.clash.ui.components.IosActionSheet
import com.github.kr328.clash.ui.components.IosAlertDialog
import com.github.kr328.clash.ui.components.IosBorderlessTextField
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosBounceLazyColumn
import com.github.kr328.clash.ui.components.IosMotion
import com.github.kr328.clash.ui.components.IosPrimaryButton
import com.github.kr328.clash.ui.components.IosSwitch
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.ClashViewModel
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val icon: ImageBitmap?,
)

/**
 * Android-only Per-App Split Tunneling screen completely redrawn in iOS design language.
 * Replaces legacy XML AccessControlActivity — preserves 100% of ServiceStore.accessControlMode/Packages.
 */
@Composable
fun AccessControlScreen(
    serviceStore: ServiceStore,
    onBack: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current

    val modes = listOf(
        AccessControlMode.AcceptAll,
        AccessControlMode.AcceptSelected,
        AccessControlMode.DenySelected,
    )
    var selectedMode by remember { mutableStateOf(serviceStore.accessControlMode) }
    var selectedPackages by remember { mutableStateOf(serviceStore.accessControlPackages) }
    var showSystemApps by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val selfPkg = context.packageName
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { it.packageName != selfPkg }
                .map { info ->
                    val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                    val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val bitmap = runCatching { drawableToBitmap(pm.getApplicationIcon(info)) }.getOrNull()
                    InstalledAppEntry(info.packageName, label, isSys, bitmap?.asImageBitmap())
                }
                .sortedWith(compareByDescending<InstalledAppEntry> { it.packageName in selectedPackages }.thenBy { it.label.lowercase() })
        }
        apps = loaded
        isLoading = false
    }

    val visibleApps = remember(apps, showSystemApps, searchQuery, selectedPackages) {
        val q = searchQuery.trim()
        apps.filter { app ->
            (showSystemApps || !app.isSystem || app.packageName in selectedPackages) &&
                (q.isEmpty() || app.label.contains(q, ignoreCase = true) || app.packageName.contains(q, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "按应用分流",
            onBack = onBack,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layout.horizontalPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ClashSegmentedControl(
                    options = listOf("全部应用", "仅允许选中", "排除选中"),
                    selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0),
                    onSelect = { idx ->
                        selectedMode = modes[idx]
                        serviceStore.accessControlMode = selectedMode
                        onFeedback("已切换分流模式，下次启动连接生效")
                    },
                )

                if (selectedMode != AccessControlMode.AcceptAll) {
                    ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Search, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text("搜索应用名称或包名", color = palette.textSecondary, fontSize = 15.sp)
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "清除",
                                        tint = palette.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .iosPressScaleClickable(pressedScale = 0.85f) { searchQuery = "" },
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 0.5.dp, color = palette.divider)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "显示系统应用（已选 ${selectedPackages.size} 个）",
                                    color = palette.textSecondary,
                                    fontSize = 13.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                IosSwitch(
                                    checked = showSystemApps,
                                    onCheckedChange = { showSystemApps = it },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedMode == AccessControlMode.AcceptAll) {
            IosBounceColumn(modifier = Modifier.weight(1f)) {
                ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                    Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding, vertical = 10.dp)) {
                        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("所有应用均经过代理", color = palette.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "如需仅让部分应用走 VPN，或排除网银、局域网工具等应用直连，请在上方切换为「仅允许选中」或「排除选中」。",
                                    color = palette.textSecondary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    }
                }
            }
        } else if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LatencySpinningArc(size = 24.dp, color = palette.accent)
                    Text("正在读取已安装应用…", color = palette.textSecondary, fontSize = 14.sp)
                }
            }
        } else {
            IosBounceLazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = layout.horizontalPadding,
                    end = layout.horizontalPadding,
                    top = 4.dp,
                    bottom = layout.bottomBarClearance,
                ),
            ) {
                item(key = "apps_list_card") {
                    ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                            visibleApps.forEachIndexed { idx, entry ->
                                val checked = entry.packageName in selectedPackages
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .iosRowClickable {
                                            val next = if (checked) selectedPackages - entry.packageName else selectedPackages + entry.packageName
                                            selectedPackages = next
                                            serviceStore.accessControlPackages = next
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (entry.icon != null) {
                                        Image(
                                            bitmap = entry.icon,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.raisedFill),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Apps, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.label,
                                            color = palette.textPrimary,
                                            fontSize = 15.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = entry.packageName,
                                            color = palette.textSecondary,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IosSwitch(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            val next = if (isChecked) selectedPackages + entry.packageName else selectedPackages - entry.packageName
                                            selectedPackages = next
                                            serviceStore.accessControlPackages = next
                                        },
                                    )
                                }
                                if (idx < visibleApps.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = palette.divider,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return Bitmap.createScaledBitmap(drawable.bitmap, 72, 72, true)
    }
    val bmp = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}

/**
 * iOS-style DNS Settings Screen (ClashDNSView.swift) bound directly to ConfigurationOverride.dns & hosts.
 */
@Composable
fun DnsSettingsScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onOpenDnsQuery: () -> Unit,
    onSaveOverride: ((ConfigurationOverride) -> Unit, String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val dns = state.persistOverride.dns

    var enableOverride by remember(state.persistOverride) { mutableStateOf(dns.enable ?: false) }
    var preferH3 by remember(state.persistOverride) { mutableStateOf(dns.preferH3 ?: false) }
    var dnsIpv6 by remember(state.persistOverride) { mutableStateOf(dns.ipv6 ?: false) }
    var useHosts by remember(state.persistOverride) { mutableStateOf(dns.useHosts ?: true) }
    var appendSystemDns by remember(state.persistOverride) { mutableStateOf(state.persistOverride.app.appendSystemDns ?: true) }
    var enhancedMode by remember(state.persistOverride) { mutableStateOf(dns.enhancedMode ?: ConfigurationOverride.DnsEnhancedMode.FakeIp) }
    var nameserversText by remember(state.persistOverride) {
        mutableStateOf(dns.nameServer?.joinToString("\n").orEmpty())
    }
    var fallbackText by remember(state.persistOverride) {
        mutableStateOf(dns.fallback?.joinToString("\n").orEmpty())
    }

    val enhancedModes = listOf(
        ConfigurationOverride.DnsEnhancedMode.FakeIp,
        ConfigurationOverride.DnsEnhancedMode.Mapping,
        ConfigurationOverride.DnsEnhancedMode.None,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "DNS 设置",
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
                        footer = "开启后将为所有配置应用下方自定义 DNS 覆写；关闭则完全遵循配置原设。",
                    ) {
                        IosToggleRow(
                            title = "覆写 DNS",
                            subtitle = "为全部配置自定义 DNS 解析策略",
                            checked = enableOverride,
                            onCheckedChange = { enableOverride = it },
                        )
                    }

                    if (enableOverride) {
                        ClashGroupedSection(title = "增强模式") {
                            Column(modifier = Modifier.padding(16.dp)) {
                                ClashSegmentedControl(
                                    options = listOf("Fake-IP", "Redir-Host", "普通"),
                                    selectedIndex = enhancedModes.indexOf(enhancedMode).coerceAtLeast(0),
                                    onSelect = { enhancedMode = enhancedModes[it] },
                                )
                            }
                        }

                        ClashGroupedSection(
                            title = "上游服务器 (Nameserver)",
                            footer = "每行一个地址，留空则沿用配置文件。",
                        ) {
                            IosBorderlessTextField(
                                value = nameserversText,
                                onValueChange = { nameserversText = it },
                                label = "Nameserver",
                                placeholder = "https://dns.alidns.com/dns-query",
                                singleLine = false,
                                minLines = 2,
                                maxLines = 5,
                                monospace = true,
                                showClearButton = false,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.5.dp,
                                color = palette.divider,
                            )
                            IosBorderlessTextField(
                                value = fallbackText,
                                onValueChange = { fallbackText = it },
                                label = "Fallback（可选，每行一个）",
                                placeholder = "https://1.1.1.1/dns-query",
                                singleLine = false,
                                minLines = 2,
                                maxLines = 4,
                                monospace = true,
                                showClearButton = false,
                            )
                        }

                        ClashGroupedSection(title = "高级选项") {
                            IosToggleRow(
                                title = "DNS IPv6 解析",
                                subtitle = "允许内核返回 AAAA 记录",
                                checked = dnsIpv6,
                                onCheckedChange = { dnsIpv6 = it },
                            )
                            ClashRowDivider(startIndent = 16.dp)
                            IosToggleRow(
                                title = "优先 HTTP/3 (DoH3)",
                                subtitle = "对支持 H3 的 DoH 上游优先启用 QUIC",
                                checked = preferH3,
                                onCheckedChange = { preferH3 = it },
                            )
                            ClashRowDivider(startIndent = 16.dp)
                            IosToggleRow(
                                title = "启用本地 Hosts 映射",
                                subtitle = "读取配置中的 hosts 静态绑定",
                                checked = useHosts,
                                onCheckedChange = { useHosts = it },
                            )
                            ClashRowDivider(startIndent = 16.dp)
                            IosToggleRow(
                                title = "追加系统 DNS",
                                subtitle = "自动附加当前网络分配的系统 DNS",
                                checked = appendSystemDns,
                                onCheckedChange = { appendSystemDns = it },
                            )
                        }
                    }

                    IosPrimaryButton(
                        text = "保存 DNS 设置",
                        onClick = {
                            val nsList = nameserversText.lines().map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }
                            val fbList = fallbackText.lines().map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }
                            onSaveOverride({ o ->
                                o.dns.enable = if (enableOverride) true else null
                                if (enableOverride) {
                                    o.dns.enhancedMode = enhancedMode
                                    o.dns.ipv6 = dnsIpv6
                                    o.dns.preferH3 = preferH3
                                    o.dns.useHosts = useHosts
                                    o.dns.nameServer = nsList
                                    o.dns.fallback = fbList
                                    o.app.appendSystemDns = appendSystemDns
                                } else {
                                    o.dns.enhancedMode = null
                                    o.dns.nameServer = null
                                    o.dns.fallback = null
                                }
                            }, "DNS 覆写设置已保存")
                        },
                    )

                    ClashGroupedSection(
                        title = "诊断",
                        footer = "测试域名解析结果或清空 DNS / Fake-IP 缓存。",
                    ) {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Search,
                            iconColor = ClashColors.BadgeTeal,
                            title = "DNS 查询与缓存管理",
                            onClick = onOpenDnsQuery,
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

/**
 * Pure Compose iOS-style Configuration Override screen (replaces legacy OverrideSettingsActivity XML).
 */
@Composable
fun OverrideSettingsScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onSaveOverride: ((ConfigurationOverride) -> Unit, String) -> Unit,
    onClearOverride: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val o = state.persistOverride

    var ipv6 by remember(o) { mutableStateOf(o.ipv6 ?: false) }
    var unifiedDelay by remember(o) { mutableStateOf(o.unifiedDelay ?: true) }
    var tcpConcurrent by remember(o) { mutableStateOf(o.tcpConcurrent ?: true) }
    var geodataMode by remember(o) { mutableStateOf(o.geodataMode ?: false) }
    var snifferEnable by remember(o) { mutableStateOf(o.sniffer.enable ?: false) }
    var externalController by remember(o) { mutableStateOf(o.externalController.orEmpty()) }
    var secret by remember(o) { mutableStateOf(o.secret.orEmpty()) }
    var logLevel by remember(o) { mutableStateOf<LogMessage.Level?>(o.logLevel) }
    var findProcessMode by remember(o) { mutableStateOf(o.findProcessMode ?: ConfigurationOverride.FindProcessMode.Strict) }
    var showLogLevelMenu by remember { mutableStateOf(false) }
    var showProcessMenu by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "配置覆写",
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
                        title = "内核行为覆写",
                        footer = "覆写项会在加载任意配置时合并到运行时参数中。",
                    ) {
                        IosToggleRow(
                            title = "IPv6 流量支持",
                            subtitle = "允许内核处理与转发 IPv6 连接",
                            checked = ipv6,
                            onCheckedChange = { ipv6 = it },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "统一延迟 (Unified Delay)",
                            subtitle = "剔除握手差异，反映更真实的节点延迟",
                            checked = unifiedDelay,
                            onCheckedChange = { unifiedDelay = it },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "TCP 并发连接",
                            subtitle = "对多 IP 目标并发尝试以降低建连时延",
                            checked = tcpConcurrent,
                            onCheckedChange = { tcpConcurrent = it },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "GeoData 模式",
                            subtitle = "启用 .dat 格式的 GeoIP / GeoSite 规则库",
                            checked = geodataMode,
                            onCheckedChange = { geodataMode = it },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        IosToggleRow(
                            title = "域名嗅探 (Sniffer)",
                            subtitle = "从 TLS / HTTP 流量中还原真实目标域名",
                            checked = snifferEnable,
                            onCheckedChange = { snifferEnable = it },
                        )
                    }

                    ClashGroupedSection(title = "日志与进程匹配") {
                        ClashGroupedRow(
                            title = "日志级别",
                            trailingText = ClashViewModel.localizeKernelLogLevel(logLevel),
                            onClick = { showLogLevelMenu = true },
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "进程匹配模式",
                            trailingText = findProcessMode.name,
                            onClick = { showProcessMenu = true },
                        )
                    }

                    ClashGroupedSection(title = "外部控制接口 (External Controller)") {
                        IosBorderlessTextField(
                            value = externalController,
                            onValueChange = { externalController = it },
                            label = "监听地址（留空关闭）",
                            placeholder = "127.0.0.1:9090",
                            singleLine = true,
                            monospace = true,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )
                        IosBorderlessTextField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = "访问密钥 (Secret，可选)",
                            placeholder = "未设置",
                            singleLine = true,
                            monospace = true,
                        )
                    }

                    IosPrimaryButton(
                        text = "保存配置覆写",
                        onClick = {
                            onSaveOverride({ target ->
                                target.ipv6 = ipv6
                                target.unifiedDelay = unifiedDelay
                                target.tcpConcurrent = tcpConcurrent
                                target.geodataMode = geodataMode
                                target.sniffer.enable = snifferEnable
                                target.logLevel = logLevel
                                target.findProcessMode = findProcessMode
                                target.externalController = externalController.trim().ifBlank { null }
                                target.secret = secret.trim().ifBlank { null }
                            }, "配置覆写已保存")
                        },
                    )

                    ClashGroupedSection(title = "重置") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.DeleteForever,
                            iconColor = ClashColors.StatusRed,
                            title = "清空全部配置覆写",
                            subtitle = "恢复所有端口、DNS 与内核参数为配置文件默认值",
                            showChevron = false,
                            onClick = { showResetConfirm = true },
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }

    if (showLogLevelMenu) {
        val options: List<LogMessage.Level?> = listOf(
            null,
            LogMessage.Level.Silent,
            LogMessage.Level.Error,
            LogMessage.Level.Warning,
            LogMessage.Level.Info,
            LogMessage.Level.Debug,
        )
        IosActionSheet(
            title = "日志级别",
            items = options.map { lv ->
                IosActionItem(
                    title = ClashViewModel.localizeKernelLogLevel(lv),
                    selected = logLevel == lv,
                    onClick = { logLevel = lv },
                )
            },
            onDismiss = { showLogLevelMenu = false },
        )
    }

    if (showProcessMenu) {
        IosActionSheet(
            title = "进程匹配模式",
            items = ConfigurationOverride.FindProcessMode.entries.map { mode ->
                IosActionItem(
                    title = mode.name,
                    selected = findProcessMode == mode,
                    onClick = { findProcessMode = mode },
                )
            },
            onDismiss = { showProcessMenu = false },
        )
    }

    if (showResetConfirm) {
        IosAlertDialog(
            title = "清空配置覆写",
            message = "确定清除全部已保存的覆写参数吗？",
            confirmText = "清空",
            isDestructive = true,
            onDismiss = { showResetConfirm = false },
            onConfirm = {
                showResetConfirm = false
                onClearOverride()
            },
        )
    }
}

/**
 * iOS-style Local Backup & Restore screen (BackupRestoreView.swift).
 */
@Composable
fun BackupRestoreScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "备份与恢复",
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
                        title = "本地文件备份",
                        footer = "备份文件包含外观偏好、客户端设置、配置覆写及订阅链接清单，请妥善保管，勿随意分享给他人。",
                    ) {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Backup,
                            iconColor = ClashColors.BadgeBlue,
                            title = "导出备份文件",
                            subtitle = "保存为 JSON 文件（${state.profiles.size} 份配置元数据）",
                            onClick = { exportLauncher.launch("clash-light-backup.json") },
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.CloudDownload,
                            iconColor = ClashColors.BadgeGreen,
                            title = "从备份文件恢复",
                            subtitle = "导入外观、客户端设置与覆写参数",
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

@Composable
private fun IosToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalClashPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosRowClickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.textPrimary, fontSize = 16.5.sp)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, color = palette.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

/**
 * Pure Compose iOS-style Profile Files browser (replaces legacy Material FilesActivity).
 */
@Composable
fun ProfileFilesScreen(
    profile: Profile?,
    onBack: () -> Unit,
    onFeedback: (String, Boolean) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember(context) { FilesClient(context) }

    val rootId = profile?.uuid?.toString().orEmpty()
    val isEditable = profile != null && profile.type != Profile.Type.Url
    var pathStack by remember(rootId) { mutableStateOf(listOf(rootId)) }
    var files by remember(rootId) { mutableStateOf<List<ProfileDocFile>>(emptyList()) }
    var isLoading by remember(rootId) { mutableStateOf(true) }
    var selectedFile by remember { mutableStateOf<ProfileDocFile?>(null) }
    var pendingExportDocId by remember { mutableStateOf<String?>(null) }
    var pendingReplaceDocId by remember { mutableStateOf<String?>(null) }
    var deleteFileTarget by remember { mutableStateOf<ProfileDocFile?>(null) }

    val currentDocId = pathStack.lastOrNull().orEmpty()

    // Intercept system back / edge-swipe to step up directory stack before popping ProfileFilesScreen
    BackHandler(enabled = pathStack.size > 1) {
        pathStack = pathStack.dropLast(1)
    }

    suspend fun reload() {
        if (currentDocId.isBlank()) {
            files = emptyList()
            isLoading = false
            return
        }
        isLoading = true
        files = runCatching { client.list(currentDocId) }.getOrElse { emptyList() }
        isLoading = false
    }

    LaunchedEffect(currentDocId) {
        reload()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val docId = pendingExportDocId
        pendingExportDocId = null
        if (uri != null && docId != null) {
            scope.launch {
                runCatching { client.copyDocument(uri, docId) }
                    .onSuccess { onFeedback("文件已导出", false) }
                    .onFailure { onFeedback("导出失败: ${it.message}", true) }
            }
        }
    }

    val replaceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val docId = pendingReplaceDocId
        pendingReplaceDocId = null
        if (uri != null && docId != null) {
            scope.launch {
                runCatching { client.copyDocument(docId, uri) }
                    .onSuccess {
                        onFeedback("已替换文件内容", false)
                        reload()
                    }
                    .onFailure { onFeedback("替换失败: ${it.message}", true) }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = profile?.name?.let { "$it · 文件" } ?: "配置文件",
            onBack = {
                if (pathStack.size > 1) {
                    pathStack = pathStack.dropLast(1)
                } else {
                    onBack()
                }
            },
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        AnimatedContent(
            targetState = pathStack,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val isPush = targetState.size >= initialState.size
                if (isPush) {
                    ContentTransform(
                        targetContentEnter = slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = IosMotion.navigationPushTween(),
                        ),
                        initialContentExit = slideOutHorizontally(
                            targetOffsetX = { -it / 4 },
                            animationSpec = IosMotion.navigationPushTween(),
                        ) + fadeOut(
                            animationSpec = IosMotion.navigationPushTween(),
                            targetAlpha = IosMotion.NavigationParallaxDimAlpha,
                        ),
                        targetContentZIndex = 1f,
                    )
                } else {
                    ContentTransform(
                        targetContentEnter = slideInHorizontally(
                            initialOffsetX = { -it / 4 },
                            animationSpec = IosMotion.navigationPushTween(),
                        ) + fadeIn(
                            animationSpec = IosMotion.navigationPushTween(),
                            initialAlpha = IosMotion.NavigationParallaxDimAlpha,
                        ),
                        initialContentExit = slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = IosMotion.navigationPushTween(),
                        ),
                        targetContentZIndex = 0f,
                    )
                }
            },
            label = "profileFilesDirTransition",
        ) { stackSnapshot ->
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LatencySpinningArc(size = 24.dp, color = palette.accent)
                }
            } else {
                IosBounceColumn(modifier = Modifier.fillMaxSize()) {
                    ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                        ) {
                            ClashGroupedSection(
                                title = if (stackSnapshot.size == 1) "配置目录" else "子目录",
                                trailingHeader = "${files.size} 项",
                                footer = if (isEditable) "点按文件可打开、导出、替换或删除。" else "订阅配置的配置文件支持打开与导出。",
                            ) {
                                if (files.isEmpty()) {
                                    Text(
                                        text = "此目录为空",
                                        color = palette.textSecondary,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                } else {
                                    files.forEachIndexed { idx, file ->
                                        ClashGroupedRow(
                                            icon = if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                            iconColor = if (file.isDirectory) ClashColors.BadgeBlue else ClashColors.BadgeIndigo,
                                            title = file.name,
                                            subtitle = if (file.isDirectory) "文件夹" else TrafficFormat.formatBytes(file.size),
                                            onClick = {
                                                if (file.isDirectory) {
                                                    pathStack = pathStack + file.id
                                                } else {
                                                    selectedFile = file
                                                }
                                            },
                                        )
                                        if (idx < files.lastIndex) {
                                            ClashRowDivider()
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                        }
                    }
                }
            }
        }
    }

    selectedFile?.let { file ->
        val actions = buildList {
            add(
                IosActionItem(
                    title = "使用外部应用打开",
                    icon = Icons.Rounded.OpenInNew,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(client.buildDocumentUri(file.id), "text/plain")
                                    .grantPermissions(),
                            )
                        }.onFailure {
                            onFeedback("未找到可打开文本文件的应用", true)
                        }
                    },
                ),
            )
            add(
                IosActionItem(
                    title = "导出副本",
                    icon = Icons.Rounded.Download,
                    onClick = {
                        pendingExportDocId = file.id
                        exportLauncher.launch(file.name)
                    },
                ),
            )
            if (isEditable) {
                add(
                    IosActionItem(
                        title = "从本地文件替换",
                        icon = Icons.Rounded.UploadFile,
                        onClick = {
                            pendingReplaceDocId = file.id
                            replaceLauncher.launch(arrayOf("*/*"))
                        },
                    ),
                )
                if (!file.id.endsWith("config.yaml")) {
                    add(
                        IosActionItem(
                            title = "删除文件",
                            icon = Icons.Rounded.DeleteOutline,
                            destructive = true,
                            onClick = { deleteFileTarget = file },
                        ),
                    )
                }
            }
        }
        IosActionSheet(
            title = file.name,
            items = actions,
            onDismiss = { selectedFile = null },
        )
    }

    deleteFileTarget?.let { file ->
        IosAlertDialog(
            title = "删除文件",
            message = "确定删除「${file.name}」吗？此操作无法撤销。",
            confirmText = "删除",
            isDestructive = true,
            onDismiss = { deleteFileTarget = null },
            onConfirm = {
                deleteFileTarget = null
                scope.launch {
                    runCatching { client.deleteDocument(file.id) }
                        .onSuccess {
                            onFeedback("已删除 ${file.name}", false)
                            reload()
                        }
                        .onFailure { onFeedback("删除失败: ${it.message}", true) }
                }
            },
        )
    }
}
