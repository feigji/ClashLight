package com.github.kr328.clash.ui.screens

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Process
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.core.model.Provider
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashIconBadge
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LanShareScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSave: (allowLan: Boolean, mixedPort: String, httpPort: String, socksPort: String, bindAddress: String) -> Unit,
    onCopied: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current
    var allowLan by remember(state.lanShare) { mutableStateOf(state.lanShare.allowLan) }
    var mixedPort by remember(state.lanShare) { mutableStateOf(state.lanShare.mixedPort) }
    var httpPort by remember(state.lanShare) { mutableStateOf(state.lanShare.httpPort) }
    var socksPort by remember(state.lanShare) { mutableStateOf(state.lanShare.socksPort) }
    var bindAddress by remember(state.lanShare) { mutableStateOf(state.lanShare.bindAddress) }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val effectivePort = mixedPort.ifBlank { httpPort.ifBlank { "7890" } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "局域网代理共享",
            onBack = onBack,
            actions = {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "刷新局域网地址",
                        tint = palette.accent,
                    )
                }
            },
        )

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
                ClashGroupedSection(title = "共享开关") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Lan,
                        iconColor = ClashColors.BadgeOrange,
                        title = "允许局域网连接 (allow-lan)",
                        subtitle = "同一 Wi-Fi 或热点下其他设备可通过本机代理上网",
                        showChevron = false,
                        trailingContent = {
                            Switch(
                                checked = allowLan,
                                onCheckedChange = {
                                    allowLan = it
                                    onSave(it, mixedPort, httpPort, socksPort, bindAddress)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = ClashColors.StatusGreen,
                                    checkedThumbColor = Color.White,
                                ),
                            )
                        },
                    )
                }
            }

            item {
                ClashGroupedSection(title = "本机局域网地址（点击复制）") {
                    if (state.lanShare.localAddresses.isEmpty()) {
                        ClashGroupedRow(
                            title = "未检测到 Wi-Fi 或热点 IPv4 地址",
                            subtitle = "请确认设备已连接局域网 Wi-Fi 或开启个人热点",
                            showChevron = false,
                        )
                    } else {
                        state.lanShare.localAddresses.forEachIndexed { idx, (iface, ip) ->
                            val endpoint = "$ip:$effectivePort"
                            ClashGroupedRow(
                                title = endpoint,
                                subtitle = iface,
                                showChevron = false,
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "复制",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("proxy", endpoint))
                                    onCopied("已复制 $endpoint")
                                },
                            )
                            if (idx < state.lanShare.localAddresses.lastIndex) {
                                ClashRowDivider(startIndent = 16.dp)
                            }
                        }
                    }
                }
            }

            item {
                ClashGroupedSection(title = "端口与绑定覆写（与配置覆写同步）") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = mixedPort,
                            onValueChange = { mixedPort = it.filter { c -> c.isDigit() } },
                            label = { Text("混合端口 (mixed-port，推荐 7890)") },
                            placeholder = { Text("留空沿用配置文件") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = httpPort,
                                onValueChange = { httpPort = it.filter { c -> c.isDigit() } },
                                label = { Text("HTTP 端口") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = socksPort,
                                onValueChange = { socksPort = it.filter { c -> c.isDigit() } },
                                label = { Text("SOCKS 端口") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = bindAddress,
                            onValueChange = { bindAddress = it },
                            label = { Text("绑定地址 (bind-address)") },
                            placeholder = { Text("* 表示监听全部网卡") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { onSave(allowLan, mixedPort, httpPort, socksPort, bindAddress) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            Text("保存端口设置", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun RuntimeStatusScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onForceGc: () -> Unit,
    onRestartCore: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val context = LocalContext.current

    val uiProcessPssKb = remember(state.isRunning, state.elapsedText) {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.getProcessMemoryInfo(intArrayOf(Process.myPid())).firstOrNull()?.totalPss ?: 0
        }.getOrDefault(0)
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
            title = "运行状况",
            onBack = onBack,
            actions = {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = palette.accent)
                }
            },
        )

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
                ClashGroupedSection(title = "内核与服务") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.Memory,
                        iconColor = ClashColors.BadgeIndigo,
                        title = "运行状态",
                        subtitle = if (state.isRunning) "运行中 · 已持续 ${state.elapsedText}" else "已停止",
                        trailingText = if (state.isRunning) "正常" else "停止",
                        showChevron = false,
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        title = "mihomo 内核版本",
                        subtitle = "经由 :background 独立进程 IPC 获取（UI 进程不加载 libclash.so）",
                        trailingText = state.coreVersion,
                        showChevron = false,
                    )
                    ClashRowDivider(startIndent = 16.dp)
                    ClashGroupedRow(
                        title = "UI 进程内存 (PSS)",
                        subtitle = "划掉最近任务卡片后 UI 进程可被系统回收，仅留服务进程",
                        trailingText = TrafficFormat.formatBytes(uiProcessPssKb * 1024L),
                        showChevron = false,
                    )
                }
            }

            item {
                ClashGroupedSection(title = "核心维护") {
                    ClashGroupedRow(
                        icon = Icons.Rounded.CleaningServices,
                        iconColor = ClashColors.BadgeGreen,
                        title = "触发内核内存回收 (Force GC)",
                        subtitle = "释放 Go 运行时闲置堆内存",
                        onClick = onForceGc,
                    )
                    ClashRowDivider()
                    ClashGroupedRow(
                        icon = Icons.Rounded.RestartAlt,
                        iconColor = ClashColors.BadgeOrange,
                        title = "重启核心服务",
                        subtitle = "重新拉起 TUN 与配置加载",
                        onClick = onRestartCore,
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.card,
                ) {
                    Text(
                        text = "阶段 2 将在薄桥接完成后补充 Go 堆内存实时 RSS、Goroutines 与路由诊断信息。",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
        }
    }
}

@Composable
fun ProvidersScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onUpdateProvider: (Provider) -> Unit,
    onUpdateAll: () -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val proxyProviders = remember(state.providers) {
        state.providers.filter { it.type == Provider.Type.Proxy }
    }
    val ruleProviders = remember(state.providers) {
        state.providers.filter { it.type == Provider.Type.Rule }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "外部资源",
            onBack = onBack,
            actions = {
                if (state.providers.isNotEmpty()) {
                    IconButton(onClick = onUpdateAll) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "全部更新",
                            tint = palette.accent,
                        )
                    }
                }
            },
        )

        if (state.providers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state.isRunning) "当前配置未定义 proxy-providers 或 rule-providers" else "启动连接后查看并更新外部资源",
                    color = palette.textSecondary,
                    fontSize = 15.sp,
                )
            }
        } else {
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
                if (proxyProviders.isNotEmpty()) {
                    item {
                        ClashGroupedSection(title = "代理提供者 (${proxyProviders.size})") {
                            proxyProviders.forEachIndexed { idx, provider ->
                                ProviderRow(
                                    provider = provider,
                                    isUpdating = "${provider.type}:${provider.name}" in state.updatingProviders,
                                    onUpdate = { onUpdateProvider(provider) },
                                )
                                if (idx < proxyProviders.lastIndex) ClashRowDivider()
                            }
                        }
                    }
                }
                if (ruleProviders.isNotEmpty()) {
                    item {
                        ClashGroupedSection(title = "规则集 (${ruleProviders.size})") {
                            ruleProviders.forEachIndexed { idx, provider ->
                                ProviderRow(
                                    provider = provider,
                                    isUpdating = "${provider.type}:${provider.name}" in state.updatingProviders,
                                    onUpdate = { onUpdateProvider(provider) },
                                )
                                if (idx < ruleProviders.lastIndex) ClashRowDivider()
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ProviderRow(
    provider: Provider,
    isUpdating: Boolean,
    onUpdate: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val updatedText = if (provider.updatedAt > 0L) {
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(provider.updatedAt))
    } else {
        "未更新"
    }

    ClashGroupedRow(
        icon = Icons.Rounded.Inventory2,
        iconColor = ClashColors.BadgeOrange,
        title = provider.name,
        subtitle = "${provider.vehicleType} · 更新于 $updatedText",
        showChevron = false,
        trailingContent = {
            if (isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent,
                )
            } else {
                IconButton(onClick = onUpdate) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "更新",
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    )
}

@Composable
fun StagePlaceholderScreen(
    title: String,
    stageBadge: String,
    description: String,
    icon: ImageVector,
    iconColor: Color,
    onBack: (() -> Unit)?,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = title, onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = layout.horizontalPadding, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ClashCard(cornerRadius = layout.cardCornerRadius) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ClashIconBadge(
                            icon = icon,
                            backgroundColor = iconColor,
                            size = 56.dp,
                            iconSize = 32.dp,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(
                            shape = CircleShape,
                            color = palette.accent.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = stageBadge,
                                color = palette.accent,
                                fontSize = layout.sp(12f),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = title,
                            color = palette.textPrimary,
                            fontSize = layout.sp(20f),
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = description,
                            color = palette.textSecondary,
                            fontSize = layout.sp(14f),
                            lineHeight = layout.sp(20f),
                        )
                        if (!actionLabel.isNullOrBlank() && onAction != null) {
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = onAction,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                            ) {
                                Text(actionLabel, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
