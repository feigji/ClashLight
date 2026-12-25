package com.github.kr328.clash.ui.screens

import android.net.Uri
import android.os.Debug
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.core.model.Provider
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashRowDivider
import com.github.kr328.clash.ui.components.ClashSegmentedControl
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosActionItem
import com.github.kr328.clash.ui.components.IosActionSheet
import com.github.kr328.clash.ui.components.IosBorderlessTextField
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosBounceLazyColumn
import com.github.kr328.clash.ui.components.IosCircleIconButton
import com.github.kr328.clash.ui.components.IosIconTapButton
import com.github.kr328.clash.ui.components.IosInlineFieldRow
import com.github.kr328.clash.ui.components.IosModalSheet
import com.github.kr328.clash.ui.components.IosPrimaryButton
import com.github.kr328.clash.ui.components.IosSwitch
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.CoreConnectionItem
import com.github.kr328.clash.ui.state.CoreRequestHistoryItem
import com.github.kr328.clash.ui.state.LiveTrafficState
import com.github.kr328.clash.ui.state.LogRedactor
import com.github.kr328.clash.ui.state.TrafficFormat
import kotlinx.coroutines.flow.StateFlow
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exact iOS LAN Proxy Share replica (1000005951_7_aqhk.png & ProxyShareView.swift):
 * - Segmented control: 配置端口 | 原生共享 (honest Android explanation on Native Share)
 * - 允许局域网连接 toggle card (来自配置 / 在这里改过)
 * - 监听 grouped card: 本机 127.0.0.1, Wi-Fi IP, 混合代理端口, HTTP 代理端口, SOCKS 代理端口, 监听地址 dropdown
 * - 访问控制 grouped card: 代理账号 (connected to real ConfigurationOverride.authentication)
 */
@Composable
fun LanShareScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSave: (
        allowLan: Boolean,
        mixedPort: String,
        httpPort: String,
        socksPort: String,
        bindAddress: String,
        authentication: List<String>,
    ) -> Unit,
    onCopied: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val clipboard = LocalClipboardManager.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var allowLan by remember(state.lanShare) { mutableStateOf(state.lanShare.allowLan) }
    var mixedPort by remember(state.lanShare) { mutableStateOf(state.lanShare.mixedPort) }
    var httpPort by remember(state.lanShare) { mutableStateOf(state.lanShare.httpPort) }
    var socksPort by remember(state.lanShare) { mutableStateOf(state.lanShare.socksPort) }
    var bindAddress by remember(state.lanShare) { mutableStateOf(state.lanShare.bindAddress) }
    var authAccounts by remember(state.lanShare) { mutableStateOf(state.lanShare.authentication) }

    var showBindMenu by remember { mutableStateOf(false) }
    var showCustomBindDialog by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }

    // Periodically refresh local interface addresses while open (ProxyShareView.swift:208-213)
    LaunchedEffect(Unit) {
        onRefresh()
        while (true) {
            delay(3000L)
            onRefresh()
        }
    }

    fun commitChanges(
        nextAllowLan: Boolean = allowLan,
        nextMixed: String = mixedPort,
        nextHttp: String = httpPort,
        nextSocks: String = socksPort,
        nextBind: String = bindAddress,
        nextAuth: List<String> = authAccounts,
    ) {
        onSave(nextAllowLan, nextMixed, nextHttp, nextSocks, nextBind, nextAuth)
    }

    val effectivePort = mixedPort.toIntOrNull()?.takeIf { it in 1..65535 }
        ?: httpPort.toIntOrNull()?.takeIf { it in 1..65535 }
        ?: socksPort.toIntOrNull()?.takeIf { it in 1..65535 }
        ?: 7890

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "局域网代理共享",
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
                    // Segmented Control: 配置端口 | 原生共享 (1000005951_7_aqhk.png)
                    ClashSegmentedControl(
                        options = listOf("配置端口", "原生共享"),
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                    )

                    if (selectedTab == 1) {
                        // Honest Android adaptation — no fabricated server!
                        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lan,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = "Android 通过内核配置端口共享",
                                        color = palette.textPrimary,
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = "iOS「原生共享」是为规避苹果 Network Extension 内存与套接字限制提供的独立共享模式。Android 版由 mihomo 内核直接监听配置端口（支持混合/HTTP/SOCKS5 及账号认证），请使用「配置端口」标签页完成共享设置。",
                                    color = palette.textSecondary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                IosPrimaryButton(
                                    text = "前往配置端口",
                                    onClick = { selectedTab = 0 },
                                )
                            }
                        }
                    } else {
                        // Card 1: 允许局域网连接 (1000005951_7_aqhk.png)
                        ClashGroupedSection(
                            footer = "默认按配置。在这里改只影响覆写层。端口留空或填 0 即关闭；下次连接生效。",
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "允许局域网连接",
                                        color = palette.textPrimary,
                                        fontSize = 16.5.sp,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (state.lanShare.allowLanOverridden) "在这里改过" else "来自配置",
                                        color = palette.textSecondary,
                                        fontSize = 12.5.sp,
                                    )
                                }
                                IosSwitch(
                                    checked = allowLan,
                                    onCheckedChange = { checked ->
                                        allowLan = checked
                                        val nextMixed = if (checked && mixedPort.isBlank() && httpPort.isBlank() && socksPort.isBlank()) {
                                            "7890"
                                        } else mixedPort
                                        mixedPort = nextMixed
                                        commitChanges(nextAllowLan = checked, nextMixed = nextMixed)
                                    },
                                )
                            }
                        }

                        // Section 2: 监听 (1000005951_7_aqhk.png)
                        ClashGroupedSection(
                            title = "监听",
                            footer = "在另一台设备上把 HTTP 或 SOCKS5 代理指向以上任一地址与端口（点按地址可复制）。",
                        ) {
                            // Localhost row: 本机 -> 127.0.0.1
                            LanValueRow(
                                label = "本机",
                                value = "127.0.0.1",
                                onClick = {
                                    val ep = "127.0.0.1:$effectivePort"
                                    clipboard.setText(AnnotatedString(ep))
                                    onCopied("已复制 $ep")
                                },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)

                            // Wi-Fi / Hotspot rows
                            state.lanShare.localAddresses.forEach { (ifaceLabel, ip) ->
                                LanValueRow(
                                    label = ifaceLabel,
                                    value = ip,
                                    onClick = {
                                        val ep = "$ip:$effectivePort"
                                        clipboard.setText(AnnotatedString(ep))
                                        onCopied("已复制 $ep")
                                    },
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)
                            }

                            // 混合代理端口
                            LanPortInputRow(
                                label = "混合代理端口",
                                value = mixedPort,
                                onValueChange = { mixedPort = it.filter(Char::isDigit).take(5) },
                                onCommit = { commitChanges() },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)

                            // HTTP 代理端口
                            LanPortInputRow(
                                label = "HTTP 代理端口",
                                value = httpPort,
                                onValueChange = { httpPort = it.filter(Char::isDigit).take(5) },
                                onCommit = { commitChanges() },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)

                            // SOCKS 代理端口
                            LanPortInputRow(
                                label = "SOCKS 代理端口",
                                value = socksPort,
                                onValueChange = { socksPort = it.filter(Char::isDigit).take(5) },
                                onCommit = { commitChanges() },
                            )
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)

                            // 监听地址 picker (ProxyShareListenAddressRow)
                            Box {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .iosRowClickable { showBindMenu = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "监听地址",
                                        color = palette.textPrimary,
                                        fontSize = 16.5.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = when (bindAddress.trim()) {
                                            "", "*" -> "全部地址"
                                            "127.0.0.1" -> "仅本机 (127.0.0.1)"
                                            else -> bindAddress
                                        },
                                        color = palette.accent,
                                        fontSize = 15.5.sp,
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.UnfoldMore,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // Section 3: 访问控制 (connected to real ConfigurationOverride.authentication)
                        ClashGroupedSection(
                            title = "访问控制",
                            footer = if (allowLan && authAccounts.isEmpty()) {
                                "未设置代理账号时，同一局域网下的任意设备均可使用该代理。"
                            } else {
                                "代理账号采用 user:password 格式，直接写入内核覆写层。"
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .iosRowClickable { showAuthDialog = true }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "代理账号",
                                    color = palette.textPrimary,
                                    fontSize = 16.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (authAccounts.isEmpty()) "不需要" else "${authAccounts.size} 个账号",
                                    color = palette.textSecondary,
                                    fontSize = 15.5.sp,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = palette.textTertiary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }

                        // Explicit save button for port edits
                        IosPrimaryButton(
                            text = "应用端口与共享设置",
                            onClick = { commitChanges() },
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }

    if (showBindMenu) {
        val currentBind = bindAddress.trim()
        IosActionSheet(
            title = "监听地址",
            items = listOf(
                IosActionItem(
                    title = "全部地址 (*)",
                    selected = currentBind.isEmpty() || currentBind == "*",
                    onClick = {
                        bindAddress = "*"
                        commitChanges(nextBind = "*")
                    },
                ),
                IosActionItem(
                    title = "仅本机 (127.0.0.1)",
                    selected = currentBind == "127.0.0.1",
                    onClick = {
                        bindAddress = "127.0.0.1"
                        commitChanges(nextBind = "127.0.0.1")
                    },
                ),
                IosActionItem(
                    title = "自定义地址…",
                    selected = currentBind.isNotEmpty() && currentBind != "*" && currentBind != "127.0.0.1",
                    onClick = { showCustomBindDialog = true },
                ),
            ),
            onDismiss = { showBindMenu = false },
        )
    }

    if (showCustomBindDialog) {
        var draft by remember { mutableStateOf(bindAddress) }
        IosModalSheet(
            title = "自定义监听地址",
            cancelText = "取消",
            confirmText = "完成",
            onDismiss = { showCustomBindDialog = false },
            onConfirm = {
                showCustomBindDialog = false
                bindAddress = draft.trim().ifBlank { "*" }
                commitChanges(nextBind = bindAddress)
            },
        ) {
            ClashGroupedSection(
                title = "绑定地址",
                footer = "可填写 *、0.0.0.0 或具体局域网 IP 地址。",
            ) {
                IosBorderlessTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = "例如 * 或 0.0.0.0",
                    singleLine = true,
                    monospace = true,
                )
            }
        }
    }

    if (showAuthDialog) {
        var newUser by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        val hasDraft = newUser.isNotBlank() && newPass.isNotBlank()
        IosModalSheet(
            title = "代理账号管理",
            cancelText = "关闭",
            confirmText = if (hasDraft) "添加" else "完成",
            onDismiss = { showAuthDialog = false },
            onConfirm = {
                if (hasDraft) {
                    val next = authAccounts + "${newUser.trim()}:${newPass.trim()}"
                    authAccounts = next
                    commitChanges(nextAuth = next)
                    newUser = ""
                    newPass = ""
                } else {
                    showAuthDialog = false
                }
            },
        ) {
            ClashGroupedSection(title = "已配置账号") {
                if (authAccounts.isEmpty()) {
                    Text(
                        text = "当前未配置账号认证",
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    authAccounts.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.substringBefore(":"),
                                color = palette.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f),
                            )
                            IosIconTapButton(
                                onClick = {
                                    val next = authAccounts.toMutableList().apply { removeAt(idx) }
                                    authAccounts = next
                                    commitChanges(nextAuth = next)
                                },
                                size = 32.dp,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除",
                                    tint = ClashColors.StatusRed,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (idx < authAccounts.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.5.dp,
                                color = palette.divider,
                            )
                        }
                    }
                }
            }

            ClashGroupedSection(
                title = "新增账号",
                footer = "填写用户名与密码后点击右上角「添加」即可保存。",
            ) {
                IosInlineFieldRow(
                    label = "用户名",
                    value = newUser,
                    onValueChange = { newUser = it.filterNot { c -> c == ':' || c.isWhitespace() } },
                    placeholder = "输入用户名",
                    monospace = true,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = palette.divider,
                )
                IosInlineFieldRow(
                    label = "密码",
                    value = newPass,
                    onValueChange = { newPass = it.filterNot { c -> c.isWhitespace() } },
                    placeholder = "输入密码",
                    monospace = true,
                )
            }
        }
    }
}

@Composable
private fun LanValueRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosRowClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 16.5.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = palette.textSecondary,
            fontSize = 15.5.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun LanPortInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onCommit: () -> Unit,
) {
    val palette = LocalClashPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 16.5.sp,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier.width(88.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (value.isEmpty() || value == "0") {
                Text(
                    text = "关闭",
                    color = palette.textTertiary,
                    fontSize = 15.5.sp,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.End,
                ),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onCommit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Exact iOS Activity Page replica (ClashActivityPageView.swift + ClashActivityBadgeStyle.swift + ClashLogLineStyler.swift):
 * - Three-segment lens: 连接 (N) | 请求 (M) | 日志
 * - Exact iOS protocol pill hex colors (TCP/UDP/HTTPS/HTTP/QUIC/REJECT)
 * - Live connection list with 1.2s auto-refresh, search filter, single-close & close-all
 * - Requests lens built by diffing periodic mihomo connection snapshots to retain closed request history
 * - Live monospaced color-coded Log stream (replaces legacy LogsActivity/LogcatActivity)
 */
@Composable
fun ActivityScreen(
    state: ClashUiState,
    initialTab: Int = 0,
    onBack: (() -> Unit)?,
    onRefreshConnections: () -> Unit,
    onCloseConnection: (String) -> Unit,
    onCloseAllConnections: () -> Unit,
    onClearRequestHistory: () -> Unit,
    onToggleActivityRecording: (Boolean) -> Unit,
    onStartLogs: () -> Unit,
    onStopLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onExportLogsToUri: (Uri) -> Unit,
    onShareLogs: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showExportSheet by remember { mutableStateOf(false) }

    val saveLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            onExportLogsToUri(uri)
        }
    }

    // Poll live connections ONLY when activity recording is enabled and VPN is running
    LaunchedEffect(selectedTab, state.isRunning, state.activityRecordingEnabled) {
        if ((selectedTab == 0 || selectedTab == 1) && state.isRunning && state.activityRecordingEnabled) {
            while (true) {
                onRefreshConnections()
                delay(1200L)
            }
        }
    }

    // Subscribe to live core logcat while on Logs (2) lens
    DisposableEffect(selectedTab) {
        if (selectedTab == 2) {
            onStartLogs()
        }
        onDispose {
            onStopLogs()
        }
    }

    val filteredConnections = remember(state.connections, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) state.connections
        else state.connections.filter { c ->
            c.host.contains(q, ignoreCase = true) ||
                c.dstIP.contains(q, ignoreCase = true) ||
                c.rule.contains(q, ignoreCase = true) ||
                c.rulePayload.contains(q, ignoreCase = true) ||
                c.chains.any { it.contains(q, ignoreCase = true) }
        }
    }

    val filteredRequests = remember(state.requestHistory, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) state.requestHistory
        else state.requestHistory.filter { item ->
            val c = item.connection
            c.host.contains(q, ignoreCase = true) ||
                c.dstIP.contains(q, ignoreCase = true) ||
                c.rule.contains(q, ignoreCase = true) ||
                c.rulePayload.contains(q, ignoreCase = true) ||
                c.chains.any { it.contains(q, ignoreCase = true) }
        }
    }

    val filteredLogs = remember(state.liveLogs, searchQuery) {
        val q = searchQuery.trim()
        val list = state.liveLogs.asReversed()
        if (q.isEmpty()) list
        else list.filter { it.message.contains(q, ignoreCase = true) || it.level.name.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "活动",
            onBack = onBack,
            centeredTitle = onBack != null,
            maxContentWidth = layout.detailMaxWidth,
            actions = {
                when (selectedTab) {
                    0 -> {
                        IosCircleIconButton(onClick = onRefreshConnections) {
                            Icon(Icons.Rounded.Refresh, "刷新连接", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        IosCircleIconButton(onClick = { showExportSheet = true }) {
                            Icon(Icons.Rounded.IosShare, "导出脱敏日志", tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                        if (state.connections.isNotEmpty()) {
                            IosCircleIconButton(onClick = onCloseAllConnections) {
                                Icon(Icons.Rounded.DeleteSweep, "关闭全部连接", tint = ClashColors.StatusRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    1 -> {
                        IosCircleIconButton(onClick = onRefreshConnections) {
                            Icon(Icons.Rounded.Refresh, "刷新请求", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        IosCircleIconButton(onClick = { showExportSheet = true }) {
                            Icon(Icons.Rounded.IosShare, "导出脱敏日志", tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                        if (state.requestHistory.isNotEmpty()) {
                            IosCircleIconButton(onClick = onClearRequestHistory) {
                                Icon(Icons.Rounded.DeleteSweep, "清空请求历史", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    else -> {
                        IosCircleIconButton(onClick = { showExportSheet = true }) {
                            Icon(Icons.Rounded.IosShare, "导出脱敏日志", tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                        IosCircleIconButton(onClick = onClearLogs) {
                            Icon(Icons.Rounded.DeleteSweep, "清空日志", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
        )

        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layout.horizontalPadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ClashSegmentedControl(
                    options = listOf(
                        "连接 (${state.connections.size})",
                        "请求 (${state.requestHistory.size})",
                        "日志",
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                )

                Surface(
                    shape = CircleShape,
                    color = palette.card,
                    border = BorderStroke(0.5.dp, palette.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = if (selectedTab == 2) "搜索日志内容" else "搜索目标域名、路由或规则",
                                    color = palette.textSecondary,
                                    fontSize = 14.5.sp,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.5.sp),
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
                                    .size(17.dp)
                                    .clip(CircleShape)
                                    .iosPressScaleClickable(pressedScale = 0.85f) { searchQuery = "" },
                            )
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (!state.activityRecordingEnabled) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("活动记录已关闭", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "已停止连接轮询与请求历史记录以节省电量与内存。需要排查连接时可随时开启。",
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
                            )
                            IosPrimaryButton(
                                text = "开启活动记录",
                                onClick = { onToggleActivityRecording(true) },
                            )
                        }
                    }
                } else if (!state.isRunning) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("启动连接后查看实时活动连接", color = palette.textSecondary, fontSize = 14.5.sp)
                    }
                } else if (filteredConnections.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("当前无活动连接", color = palette.textSecondary, fontSize = 14.5.sp)
                    }
                } else {
                    IosBounceLazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = layout.bottomBarClearance),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filteredConnections, key = { it.id }) { conn ->
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                    ActivityConnectionCard(
                                        conn = conn,
                                        isActive = true,
                                        closedAtMillis = null,
                                        onClose = { onCloseConnection(conn.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (!state.activityRecordingEnabled && filteredRequests.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("活动记录已关闭", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "开启活动记录后将通过连接快照差分追踪实时与已关闭请求。",
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
                            )
                            IosPrimaryButton(
                                text = "开启活动记录",
                                onClick = { onToggleActivityRecording(true) },
                            )
                        }
                    }
                } else if (filteredRequests.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (state.isRunning) "暂无请求记录" else "启动连接后记录实时与已关闭请求",
                                color = palette.textSecondary,
                                fontSize = 14.5.sp,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "基于内核实时连接快照差分追踪，展示活动及已关闭请求（最多保留 300 条）。",
                                color = palette.textTertiary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                } else {
                    IosBounceLazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = layout.bottomBarClearance),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filteredRequests, key = { it.id }) { req ->
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                    ActivityConnectionCard(
                                        conn = req.connection,
                                        isActive = req.isActive,
                                        closedAtMillis = req.closedAtMillis,
                                        onClose = if (req.isActive) ({ onCloseConnection(req.id) }) else null,
                                    )
                                }
                            }
                        }
                        item(key = "requests_snapshot_footer") {
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Text(
                                    text = if (state.activityRecordingEnabled) {
                                        "请求历史由内核活动连接快照差分生成（最多保留 300 条）；极短时连接在两次采样间隙结束时可能不被内核保留。"
                                    } else {
                                        "活动记录已关闭，以上为关闭前保留的历史快照。"
                                    },
                                    color = palette.textTertiary,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = layout.horizontalPadding + 6.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                if (filteredLogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                state.persistOverride.logLevel == LogMessage.Level.Silent ->
                                    "内核日志已设为关闭 (Silent)，可在「工具 → 内核日志级别」重新开启"
                                state.isRunning -> "等待内核日志输出…"
                                else -> "启动连接后将实时显示内核日志"
                            },
                            color = palette.textSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp,
                        )
                    }
                } else {
                    IosBounceLazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            start = layout.horizontalPadding,
                            end = layout.horizontalPadding,
                            top = 6.dp,
                            bottom = layout.bottomBarClearance,
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filteredLogs) { log ->
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                LogLineItem(log = log)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportSheet) {
        IosActionSheet(
            title = "导出脱敏日志（已自动隐藏订阅链接、令牌与凭证）",
            items = listOf(
                IosActionItem(
                    title = "系统分享…",
                    subtitle = "通过系统分享面板发送 .log 文件",
                    icon = Icons.Rounded.Share,
                    onClick = onShareLogs,
                ),
                IosActionItem(
                    title = "保存到文件…",
                    subtitle = "选择目录保存为 ${LogRedactor.suggestedFileName()}",
                    icon = Icons.Rounded.Download,
                    onClick = { saveLogLauncher.launch(LogRedactor.suggestedFileName()) },
                ),
            ),
            onDismiss = { showExportSheet = false },
        )
    }
}

/**
 * Matches iOS ClashActivityCompactRow & ClashActivityBadgeStyle (exact hex pairs!).
 * Shared by both Connections (live) and Requests (live + closed snapshot-diff history) lenses.
 */
@Composable
private fun ActivityConnectionCard(
    conn: CoreConnectionItem,
    isActive: Boolean = true,
    closedAtMillis: Long? = null,
    onClose: (() -> Unit)? = null,
) {
    val palette = LocalClashPalette.current
    val proto = remember(conn.network, conn.type, conn.dstPort) {
        when {
            conn.network.equals("udp", true) && conn.dstPort == 443 -> "QUIC"
            conn.network.equals("tcp", true) && conn.dstPort == 443 -> "HTTPS"
            conn.network.equals("tcp", true) && conn.dstPort == 80 -> "HTTP"
            conn.network.isNotBlank() -> conn.network.uppercase()
            else -> conn.type.uppercase().ifBlank { "CONN" }
        }
    }
    val (badgeBg, badgeFg) = activityProtocolColors(proto, palette.isDark)
    val displayHost = remember(conn.host, conn.dstIP, conn.dstPort, proto) {
        val base = conn.host.ifBlank { conn.dstIP }.ifBlank { "未知目标" }
        val hidePort = (proto == "HTTPS" && conn.dstPort == 443) ||
            (proto == "QUIC" && conn.dstPort == 443) ||
            (proto == "HTTP" && conn.dstPort == 80) ||
            conn.dstPort <= 0
        if (hidePort) base else "$base:${conn.dstPort}"
    }
    val routeChain = remember(conn.chains) {
        conn.chains.asReversed().joinToString(" → ")
    }
    val isRejected = conn.chains.any { it.equals("REJECT", ignoreCase = true) || it.equals("REJECT-DROP", ignoreCase = true) }
    val closedTimeLabel = remember(closedAtMillis) {
        closedAtMillis?.let { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(it)) }
    }

    ClashCard(cornerRadius = 18.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = if (onClose != null) 8.dp else 14.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Line 1: Active/Closed dot + Protocol Pill + Host (+ Closed timestamp badge)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isActive) ClashColors.StatusOrange else palette.textTertiary),
                    )
                    ActivityBadgePill(text = proto, bg = badgeBg, fg = badgeFg)
                    Text(
                        text = displayHost,
                        color = if (isActive) palette.textPrimary else palette.textPrimary.copy(alpha = 0.78f),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!isActive && closedTimeLabel != null) {
                        val closedBg = if (palette.isDark) ClashColors.NeutralBgDark else ClashColors.NeutralBgLight
                        val closedFg = if (palette.isDark) ClashColors.NeutralFgDark else ClashColors.NeutralFgLight
                        ActivityBadgePill(text = "已关闭 $closedTimeLabel", bg = closedBg, fg = closedFg)
                    }
                }

                // Line 2: Rule kind pill + payload
                if (conn.rule.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val ruleBg = if (palette.isDark) ClashColors.NeutralBgDark else ClashColors.NeutralBgLight
                        val ruleFg = if (palette.isDark) ClashColors.NeutralFgDark else ClashColors.NeutralFgLight
                        ActivityBadgePill(text = conn.rule, bg = ruleBg, fg = ruleFg)
                        if (conn.rulePayload.isNotBlank()) {
                            Text(
                                text = conn.rulePayload,
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Line 3: Route chain + Traffic
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isRejected) {
                        val rejBg = if (palette.isDark) ClashColors.RefusedBgDark else ClashColors.RefusedBgLight
                        val rejFg = if (palette.isDark) ClashColors.RefusedFgDark else ClashColors.RefusedFgLight
                        ActivityBadgePill(text = "REJECT", bg = rejBg, fg = rejFg)
                    } else {
                        Text(
                            text = routeChain.ifBlank { "DIRECT" },
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "↓ ${TrafficFormat.formatBytes(conn.download)}  ↑ ${TrafficFormat.formatBytes(conn.upload)}",
                        color = palette.textSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }

            if (onClose != null) {
                IosIconTapButton(
                    onClick = onClose,
                    size = 34.dp,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "断开连接",
                        tint = palette.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityBadgePill(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
        )
    }
}

private fun activityProtocolColors(proto: String, isDark: Boolean): Pair<Color, Color> = when (proto) {
    "TCP" -> if (isDark) ClashColors.TcpBgDark to ClashColors.TcpFgDark else ClashColors.TcpBgLight to ClashColors.TcpFgLight
    "HTTPS" -> if (isDark) ClashColors.HttpsBgDark to ClashColors.HttpsFgDark else ClashColors.HttpsBgLight to ClashColors.HttpsFgLight
    "HTTP" -> if (isDark) ClashColors.HttpBgDark to ClashColors.HttpFgDark else ClashColors.HttpBgLight to ClashColors.HttpFgLight
    "QUIC" -> if (isDark) ClashColors.QuicBgDark to ClashColors.QuicFgDark else ClashColors.QuicBgLight to ClashColors.QuicFgLight
    "UDP" -> if (isDark) ClashColors.UdpBgDark to ClashColors.UdpFgDark else ClashColors.UdpBgLight to ClashColors.UdpFgLight
    else -> if (isDark) ClashColors.NeutralBgDark to ClashColors.NeutralFgDark else ClashColors.NeutralBgLight to ClashColors.NeutralFgLight
}

@Composable
private fun LogLineItem(log: LogMessage) {
    val palette = LocalClashPalette.current
    val timeText = remember(log.time) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(log.time)
    }
    val levelColor = when (log.level) {
        LogMessage.Level.Error -> ClashColors.StatusRed
        LogMessage.Level.Warning -> ClashColors.StatusOrange
        LogMessage.Level.Info -> ClashColors.StatusBlue
        LogMessage.Level.Debug -> palette.textSecondary
        else -> palette.textTertiary
    }
    ClashCard(cornerRadius = 12.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = log.level.name.uppercase(),
                    color = levelColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = timeText,
                    color = palette.textTertiary,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Text(
                text = log.message,
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 16.5.sp,
            )
        }
    }
}

/**
 * Real DNS Query & Cache Flush tool backed by core thin bridge (`mihomo/component/resolver`).
 */
@Composable
fun DnsQueryScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onQueryDns: (host: String, recordType: String) -> Unit,
    onFlushCache: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    var domain by rememberSaveable { mutableStateOf("www.google.com") }
    var recordTypeIndex by rememberSaveable { mutableIntStateOf(0) }
    val recordTypes = listOf("A", "AAAA", "ALL")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "DNS 查询",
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
                    ClashGroupedSection(title = "域名解析测试") {
                        IosBorderlessTextField(
                            value = domain,
                            onValueChange = { domain = it },
                            label = "目标域名",
                            placeholder = "www.google.com",
                            singleLine = true,
                            monospace = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { onQueryDns(domain, recordTypes[recordTypeIndex]) },
                            ),
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ClashSegmentedControl(
                                options = listOf("A (IPv4)", "AAAA (IPv6)", "全部"),
                                selectedIndex = recordTypeIndex,
                                onSelect = { recordTypeIndex = it },
                            )
                            IosPrimaryButton(
                                text = "立即查询",
                                isLoading = state.isQueryingDns,
                                onClick = { onQueryDns(domain, recordTypes[recordTypeIndex]) },
                            )
                        }
                    }

                    state.dnsQueryResult?.let { result ->
                        ClashGroupedSection(
                            title = "解析结果 · ${result.recordType}",
                            trailingHeader = "${result.elapsedMs} ms",
                        ) {
                            if (result.error.isNotBlank()) {
                                Text(
                                    text = result.error,
                                    color = ClashColors.StatusRed,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(16.dp),
                                )
                            } else if (result.addresses.isEmpty()) {
                                Text(
                                    text = "未返回解析记录",
                                    color = palette.textSecondary,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(16.dp),
                                )
                            } else {
                                result.addresses.forEachIndexed { idx, addr ->
                                    Text(
                                        text = addr,
                                        color = palette.textPrimary,
                                        fontSize = 15.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    )
                                    if (idx < result.addresses.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            thickness = 0.5.dp,
                                            color = palette.divider,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ClashGroupedSection(
                        title = "缓存维护",
                        footer = "清空 mihomo 内置 DNS 缓存与 Fake-IP 地址池。",
                    ) {
                        ClashGroupedRow(
                            icon = Icons.Rounded.CleaningServices,
                            iconColor = ClashColors.BadgeTeal,
                            title = "清空 DNS 缓存",
                            subtitle = "立即重置域名解析缓存与 Fake-IP 映射",
                            showChevron = false,
                            onClick = onFlushCache,
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

/**
 * Core Runtime Diagnostics screen powered by real Go runtime.MemStats + Goroutines thin bridge.
 * Zero dev/stage text!
 */
@Composable
fun RuntimeStatusScreen(
    state: ClashUiState,
    trafficState: StateFlow<LiveTrafficState>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onForceGc: () -> Unit,
    onRestartCore: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val traffic by trafficState.collectAsState()
    var uiPssKb by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        onRefresh()
        val memInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(memInfo)
        uiPssKb = memInfo.totalPss
    }

    val rt = state.runtimeStats

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "核心运行状况",
            onBack = onBack,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
            actions = {
                IosCircleIconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, "刷新", tint = palette.accent, modifier = Modifier.size(18.dp))
                }
            },
        )

        IosBounceColumn(modifier = Modifier.weight(1f)) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                ) {
                    ClashGroupedSection(title = "核心状态") {
                        ClashGroupedRow(
                            title = "服务状态",
                            trailingText = if (state.isRunning) "运行中" else "已停止",
                            trailingColor = if (state.isRunning) ClashColors.StatusGreen else palette.textSecondary,
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "内核版本",
                            trailingText = state.coreVersion,
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "本次运行时长",
                            trailingText = if (state.isRunning) traffic.elapsedText else "—",
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "活动连接",
                            trailingText = if (state.isRunning) "${state.connections.size}" else "—",
                            showChevron = false,
                        )
                    }

                    ClashGroupedSection(title = "内存与协程") {
                        ClashGroupedRow(
                            title = "核心堆内存 (HeapInuse)",
                            trailingText = if (rt.heapInuseBytes > 0) TrafficFormat.formatBytes(rt.heapInuseBytes) else "—",
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "核心常驻内存 (RSS)",
                            trailingText = if (rt.rssBytes > 0) TrafficFormat.formatBytes(rt.rssBytes) else "—",
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "Go 协程数 (Goroutines)",
                            trailingText = if (rt.goroutines > 0) rt.goroutines.toString() else "—",
                            showChevron = false,
                        )
                        ClashRowDivider(startIndent = 16.dp)
                        ClashGroupedRow(
                            title = "界面进程内存 (PSS)",
                            trailingText = if (uiPssKb > 0) "${uiPssKb / 1024} MB" else "—",
                            showChevron = false,
                        )
                    }

                    ClashGroupedSection(title = "维护操作") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.Memory,
                            iconColor = ClashColors.BadgeIndigo,
                            title = "释放核心内存",
                            subtitle = "触发 Go runtime GC 回收闲置堆内存",
                            showChevron = false,
                            onClick = onForceGc,
                        )
                        ClashRowDivider()
                        ClashGroupedRow(
                            icon = Icons.Rounded.RestartAlt,
                            iconColor = ClashColors.BadgeOrange,
                            title = "重启核心服务",
                            subtitle = "短暂停顿后重新拉起 VPN 隧道",
                            showChevron = false,
                            onClick = onRestartCore,
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

/**
 * External Proxy & Rule Providers screen in iOS grouped card style.
 */
@Composable
fun ProvidersScreen(
    state: ClashUiState,
    onBack: () -> Unit,
    onUpdateProvider: (Provider) -> Unit,
    onUpdateAll: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "外部资源",
            onBack = onBack,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
            actions = {
                if (state.providers.isNotEmpty()) {
                    IosCircleIconButton(onClick = onUpdateAll) {
                        Icon(Icons.Rounded.Refresh, "全部更新", tint = palette.accent, modifier = Modifier.size(18.dp))
                    }
                }
            },
        )

        if (state.providers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Inventory2, null, tint = palette.textTertiary, modifier = Modifier.size(40.dp))
                    Text("暂无外部资源提供者", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("当前配置未声明 proxy-providers 或 rule-providers", color = palette.textSecondary, fontSize = 13.sp)
                }
            }
        } else {
            val proxyProviders = state.providers.filter { it.type == Provider.Type.Proxy }
            val ruleProviders = state.providers.filter { it.type == Provider.Type.Rule }

            IosBounceColumn(modifier = Modifier.weight(1f)) {
                ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                    ) {
                        if (proxyProviders.isNotEmpty()) {
                            ClashGroupedSection(title = "代理提供者 (${proxyProviders.size})") {
                                proxyProviders.forEachIndexed { idx, provider ->
                                    ProviderRow(
                                        provider = provider,
                                        updating = "${provider.type}:${provider.name}" in state.updatingProviders,
                                        updatedText = if (provider.updatedAt > 0L) dateFormat.format(Date(provider.updatedAt)) else "未更新",
                                        onUpdate = { onUpdateProvider(provider) },
                                    )
                                    if (idx < proxyProviders.lastIndex) ClashRowDivider(startIndent = 16.dp)
                                }
                            }
                        }

                        if (ruleProviders.isNotEmpty()) {
                            ClashGroupedSection(title = "规则提供者 (${ruleProviders.size})") {
                                ruleProviders.forEachIndexed { idx, provider ->
                                    ProviderRow(
                                        provider = provider,
                                        updating = "${provider.type}:${provider.name}" in state.updatingProviders,
                                        updatedText = if (provider.updatedAt > 0L) dateFormat.format(Date(provider.updatedAt)) else "未更新",
                                        onUpdate = { onUpdateProvider(provider) },
                                    )
                                    if (idx < ruleProviders.lastIndex) ClashRowDivider(startIndent = 16.dp)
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

@Composable
private fun ProviderRow(
    provider: Provider,
    updating: Boolean,
    updatedText: String,
    onUpdate: () -> Unit,
) {
    val palette = LocalClashPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = provider.name,
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${provider.vehicleType.name} · 更新于 $updatedText",
                color = palette.textSecondary,
                fontSize = 12.5.sp,
            )
        }
        if (updating) {
            LatencySpinningArc(size = 18.dp, color = palette.accent)
        } else {
            IosCircleIconButton(onClick = onUpdate) {
                Icon(Icons.Rounded.Refresh, "更新", tint = palette.accent, modifier = Modifier.size(17.dp))
            }
        }
    }
}
