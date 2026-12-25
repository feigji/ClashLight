package com.github.kr328.clash.ui.screens

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.service.model.AccessControlMode
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashSegmentedControl
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosBounceLazyColumn
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.Dispatchers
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
                                            .clickable { searchQuery = "" },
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
                                Switch(
                                    checked = showSystemApps,
                                    onCheckedChange = { showSystemApps = it },
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = palette.accent,
                                        checkedThumbColor = Color.White,
                                    ),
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
                                        .clickable {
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
                                    Switch(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            val next = if (isChecked) selectedPackages + entry.packageName else selectedPackages - entry.packageName
                                            selectedPackages = next
                                            serviceStore.accessControlPackages = next
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedTrackColor = palette.accent,
                                            checkedThumbColor = Color.White,
                                        ),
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
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedTextField(
                                    value = nameserversText,
                                    onValueChange = { nameserversText = it },
                                    label = { Text("Nameserver（例如 https://dns.alidns.com/dns-query）") },
                                    minLines = 2,
                                    maxLines = 5,
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.5.sp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = fallbackText,
                                    onValueChange = { fallbackText = it },
                                    label = { Text("Fallback（可选，每行一个）") },
                                    minLines = 2,
                                    maxLines = 4,
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.5.sp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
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

                    Button(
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
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text("保存 DNS 设置", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }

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
    var logLevel by remember(o) { mutableStateOf(o.logLevel ?: LogMessage.Level.Info) }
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
                        Box {
                            ClashGroupedRow(
                                title = "日志级别",
                                trailingText = logLevel.name,
                                onClick = { showLogLevelMenu = true },
                            )
                            DropdownMenu(
                                expanded = showLogLevelMenu,
                                onDismissRequest = { showLogLevelMenu = false },
                            ) {
                                listOf(
                                    LogMessage.Level.Silent,
                                    LogMessage.Level.Error,
                                    LogMessage.Level.Warning,
                                    LogMessage.Level.Info,
                                    LogMessage.Level.Debug,
                                ).forEach { lv ->
                                    DropdownMenuItem(
                                        text = { Text(lv.name) },
                                        onClick = {
                                            logLevel = lv
                                            showLogLevelMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        ClashRowDivider(startIndent = 16.dp)
                        Box {
                            ClashGroupedRow(
                                title = "进程匹配模式",
                                trailingText = findProcessMode.name,
                                onClick = { showProcessMenu = true },
                            )
                            DropdownMenu(
                                expanded = showProcessMenu,
                                onDismissRequest = { showProcessMenu = false },
                            ) {
                                ConfigurationOverride.FindProcessMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.name) },
                                        onClick = {
                                            findProcessMode = mode
                                            showProcessMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    ClashGroupedSection(title = "外部控制接口 (External Controller)") {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = externalController,
                                onValueChange = { externalController = it },
                                label = { Text("监听地址（例如 127.0.0.1:9090，留空关闭）") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = secret,
                                onValueChange = { secret = it },
                                label = { Text("访问密钥 (Secret，可选)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Button(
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
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text("保存配置覆写", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }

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

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("清空配置覆写") },
            text = { Text("确定清除全部已保存的覆写参数吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onClearOverride()
                    },
                ) { Text("清空", color = ClashColors.StatusRed) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("取消") }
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
            .clickable { onCheckedChange(!checked) }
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = palette.accent,
                checkedThumbColor = Color.White,
            ),
        )
    }
}
