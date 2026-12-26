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
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import com.github.kr328.clash.ui.components.ClashWarningBannerCard
import com.github.kr328.clash.ui.components.IosBorderlessTextField
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosBounceLazyColumn
import com.github.kr328.clash.ui.components.IosCircleIconButton
import com.github.kr328.clash.ui.components.IosConfirmSheet
import com.github.kr328.clash.ui.components.IosIconTapButton
import com.github.kr328.clash.ui.components.IosInlineFieldRow
import com.github.kr328.clash.ui.components.IosModalSheet
import com.github.kr328.clash.ui.components.IosOptionItem
import com.github.kr328.clash.ui.components.IosOptionSheet
import com.github.kr328.clash.ui.components.IosPrimaryButton
import com.github.kr328.clash.ui.components.IosSwitch
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.ClashViewModel
import com.github.kr328.clash.ui.state.CoreConnectionItem
import com.github.kr328.clash.ui.state.CoreRequestHistoryItem
import com.github.kr328.clash.ui.state.LiveTrafficState
import com.github.kr328.clash.ui.state.LogEntry
import com.github.kr328.clash.ui.state.LogRedactor
import com.github.kr328.clash.ui.state.LogRetention
import com.github.kr328.clash.ui.state.LogSeverityFilter
import com.github.kr328.clash.ui.state.TrafficFormat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exact iOS LAN Proxy Share replica (ProxyShareView.swift Profile Port layout):
 * - No segmented picker (Android listens directly on mihomo profile ports; no iOS-only secondary tab)
 * - 允许局域网连接 toggle card (来自配置 / 在这里改过)
 * - 监听 grouped card: 本机 127.0.0.1, Wi-Fi IP, 混合代理端口, HTTP 代理端口, SOCKS 代理端口, 监听地址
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

    var allowLan by remember(state.lanShare) { mutableStateOf(state.lanShare.allowLan) }
    var mixedPort by remember(state.lanShare) { mutableStateOf(state.lanShare.mixedPort) }
    var httpPort by remember(state.lanShare) { mutableStateOf(state.lanShare.httpPort) }
    var socksPort by remember(state.lanShare) { mutableStateOf(state.lanShare.socksPort) }
    var bindAddress by remember(state.lanShare) { mutableStateOf(state.lanShare.bindAddress) }
    var authAccounts by remember(state.lanShare) { mutableStateOf(state.lanShare.authentication) }

    var showBindMenu by remember { mutableStateOf(false) }
    var showCustomBindDialog by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current

    // Periodically refresh local interface addresses while open & in STARTED lifecycle
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                onRefresh()
                delay(3000L)
            }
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
                    if (state.persistOverrideCorrupted) {
                        ClashWarningBannerCard(
                            title = "覆写文件已损坏",
                            message = "检测到覆写文件（override.json）无法解析，当前按默认显示并已保留原文件；修改保存前将自动备份原文件，也可前往「配置覆写」清空重置。",
                            accentColor = ClashColors.StatusRed,
                        )
                    }

                    // Card 1: 允许局域网连接
                    ClashGroupedSection(
                        footer = "默认按配置。在这里改只影响覆写层。端口留空或填 0 即关闭；下次连接时生效。",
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

                    // Section 2: 监听
                    ClashGroupedSection(
                        title = "监听",
                        footer = "在另一台设备上把 HTTP 或 SOCKS5 代理指向以上任一地址与端口（点按地址可复制）。",
                    ) {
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

                        LanPortInputRow(
                            label = "混合代理端口",
                            value = mixedPort,
                            onValueChange = { mixedPort = it.filter(Char::isDigit).take(5) },
                            onCommit = { commitChanges() },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)

                        LanPortInputRow(
                            label = "HTTP 代理端口",
                            value = httpPort,
                            onValueChange = { httpPort = it.filter(Char::isDigit).take(5) },
                            onCommit = { commitChanges() },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)

                        LanPortInputRow(
                            label = "SOCKS 代理端口",
                            value = socksPort,
                            onValueChange = { socksPort = it.filter(Char::isDigit).take(5) },
                            onCommit = { commitChanges() },
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = palette.divider)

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

                    // Section 3: 访问控制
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

                    IosPrimaryButton(
                        text = "应用端口与共享设置",
                        onClick = { commitChanges() },
                    )

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }

    if (showBindMenu) {
        val currentBind = bindAddress.trim()
        IosOptionSheet(
            title = "监听地址",
            items = listOf(
                IosOptionItem(
                    title = "全部地址 (*)",
                    selected = currentBind.isEmpty() || currentBind == "*",
                    onClick = {
                        bindAddress = "*"
                        commitChanges(nextBind = "*")
                    },
                ),
                IosOptionItem(
                    title = "仅本机 (127.0.0.1)",
                    selected = currentBind == "127.0.0.1",
                    onClick = {
                        bindAddress = "127.0.0.1"
                        commitChanges(nextBind = "127.0.0.1")
                    },
                ),
                IosOptionItem(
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

private enum class ActivityConnectionSort(val label: String) {
    Recent("最近"),
    Traffic("流量"),
    Destination("目标"),
}

private data class ChainTotalSummary(
    val chain: String,
    val count: Int,
    val download: Long,
    val upload: Long,
)

private fun matchesSeverityFilter(level: LogMessage.Level, filter: LogSeverityFilter): Boolean = when (filter) {
    LogSeverityFilter.All -> true
    LogSeverityFilter.Debug -> true
    LogSeverityFilter.Info -> level == LogMessage.Level.Info || level == LogMessage.Level.Warning || level == LogMessage.Level.Error
    LogSeverityFilter.Warning -> level == LogMessage.Level.Warning || level == LogMessage.Level.Error
    LogSeverityFilter.Error -> level == LogMessage.Level.Error
}

/**
 * Exact iOS Activity Page replica (ClashActivityPageView.swift + ClashActivityDetailViews.swift + LogsView.swift):
 * - Three-segment lens: 连接 | 请求 | 日志 (unified entry — no separate Kernel Log entry in Tools/Sidebar)
 * - Connections: Chain Totals summary + live sorted connections + detail sheet + Close All confirm sheet
 * - Requests: Pause/Resume & Clear + live/closed history + detail sheet
 * - Logs: Severity filter + redacted Export + More(Log Settings / Clear) + Log Settings sheet
 *   (Record Logs default false + Retention 1/7/30 days + Log Level full-width sheet) + Start Recording CTA
 */
@Composable
fun ActivityScreen(
    state: ClashUiState,
    liveLogsFlow: StateFlow<List<LogEntry>>,
    initialTab: Int = 0,
    onBack: (() -> Unit)?,
    onRefreshConnections: () -> Unit,
    onCloseConnection: (String) -> Unit,
    onCloseAllConnections: () -> Unit,
    onToggleRequestsPaused: (Boolean) -> Unit,
    onClearRequestHistory: () -> Unit,
    onToggleLogRecording: (Boolean) -> Unit,
    onSelectLogRetention: (LogRetention) -> Unit,
    onSelectLogSeverityFilter: (LogSeverityFilter) -> Unit,
    onSelectKernelLogLevel: (LogMessage.Level?) -> Unit,
    onEnsureLogsLoaded: () -> Unit,
    onStartLogs: () -> Unit,
    onStopLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onExportLogsToUri: (Uri) -> Unit,
    onShareLogs: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val liveLogs by liveLogsFlow.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var connectionSort by rememberSaveable { mutableStateOf(ActivityConnectionSort.Recent) }
    var showAllChains by rememberSaveable { mutableStateOf(false) }

    var showSortSheet by remember { mutableStateOf(false) }
    var showCloseAllConfirm by remember { mutableStateOf(false) }
    var showClearRequestsConfirm by remember { mutableStateOf(false) }
    var showSeveritySheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showLogsMoreSheet by remember { mutableStateOf(false) }
    var showLogSettingsSheet by remember { mutableStateOf(false) }
    var showLogRetentionSheet by remember { mutableStateOf(false) }
    var showLogLevelSheet by remember { mutableStateOf(false) }
    var inspectConnection by remember { mutableStateOf<Pair<CoreConnectionItem, Boolean>?>(null) }

    val saveLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            onExportLogsToUri(uri)
        }
    }

    // Poll live connections & requests only while STARTED and tunnel is running (no background accumulation)
    LaunchedEffect(lifecycleOwner, selectedTab, state.isRunning) {
        if ((selectedTab == 0 || selectedTab == 1) && state.isRunning) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    onRefreshConnections()
                    delay(1200L)
                }
            }
        }
    }

    // Ensure bounded persisted logs are loaded & live logs subscribed while viewing Logs tab & recording is enabled
    DisposableEffect(selectedTab, state.logRecordingEnabled, state.isRunning) {
        if (selectedTab == 2 && state.logRecordingEnabled) {
            onEnsureLogsLoaded()
            if (state.isRunning) {
                onStartLogs()
            }
        }
        onDispose {
            if (!state.logRecordingEnabled) {
                onStopLogs()
            }
        }
    }

    val filteredConnections = remember(state.connections, searchQuery, connectionSort) {
        val q = searchQuery.trim()
        val matched = if (q.isEmpty()) state.connections
        else state.connections.filter { c ->
            c.host.contains(q, ignoreCase = true) ||
                c.dstIP.contains(q, ignoreCase = true) ||
                c.rule.contains(q, ignoreCase = true) ||
                c.rulePayload.contains(q, ignoreCase = true) ||
                c.chains.any { it.contains(q, ignoreCase = true) }
        }
        when (connectionSort) {
            ActivityConnectionSort.Recent -> matched.sortedByDescending { it.startMillis }
            ActivityConnectionSort.Traffic -> matched.sortedByDescending { it.download + it.upload }
            ActivityConnectionSort.Destination -> matched.sortedBy { it.host.ifBlank { it.dstIP }.lowercase() }
        }
    }

    val chainTotals = remember(filteredConnections) {
        filteredConnections
            .groupBy { c -> c.chains.asReversed().joinToString(" → ").ifBlank { "DIRECT" } }
            .map { (chain, list) ->
                ChainTotalSummary(
                    chain = chain,
                    count = list.size,
                    download = list.sumOf { it.download },
                    upload = list.sumOf { it.upload },
                )
            }
            .sortedByDescending { it.download + it.upload }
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

    val filteredLogs = remember(liveLogs, searchQuery, state.logSeverityFilter) {
        val q = searchQuery.trim()
        liveLogs.asReversed().filter { entry ->
            val log = entry.message
            matchesSeverityFilter(log.level, state.logSeverityFilter) &&
                (q.isEmpty() || log.message.contains(q, ignoreCase = true) || log.level.name.contains(q, ignoreCase = true))
        }
    }

    val currentLogLevel = state.persistOverride.logLevel

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        ClashTopBar(
            title = "活动",
            onBack = onBack,
            centeredTitle = onBack != null,
            maxContentWidth = layout.detailMaxWidth,
            actions = {
                // Exact iOS ControlGroup toolbar capsule matching ClashActivityDetailViews.swift
                Surface(
                    shape = CircleShape,
                    color = palette.card,
                    border = BorderStroke(0.5.dp, palette.cardBorder),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(36.dp)
                            .padding(horizontal = 4.dp),
                    ) {
                        when (selectedTab) {
                            0 -> {
                                IosIconTapButton(onClick = { showSortSheet = true }, size = 34.dp) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = "排序",
                                        tint = if (connectionSort != ActivityConnectionSort.Recent) palette.accent else palette.textPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (state.connections.isNotEmpty()) {
                                    Box(modifier = Modifier.width(0.5.dp).height(16.dp).background(palette.divider))
                                    IosIconTapButton(onClick = { showCloseAllConfirm = true }, size = 34.dp) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "关闭全部连接",
                                            tint = ClashColors.StatusRed,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            1 -> {
                                IosIconTapButton(
                                    onClick = { onToggleRequestsPaused(!state.requestsPaused) },
                                    size = 34.dp,
                                ) {
                                    Icon(
                                        imageVector = if (state.requestsPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = if (state.requestsPaused) "继续更新" else "暂停更新",
                                        tint = if (state.requestsPaused) palette.accent else palette.textPrimary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                Box(modifier = Modifier.width(0.5.dp).height(16.dp).background(palette.divider))
                                IosIconTapButton(
                                    onClick = { showClearRequestsConfirm = true },
                                    enabled = state.requestHistory.isNotEmpty(),
                                    size = 34.dp,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "清空请求历史",
                                        tint = if (state.requestHistory.isNotEmpty()) ClashColors.StatusRed else palette.textTertiary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            else -> {
                                IosIconTapButton(onClick = { showSeveritySheet = true }, size = 34.dp) {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
                                        contentDescription = "日志级别筛选",
                                        tint = if (state.logSeverityFilter != LogSeverityFilter.All) palette.accent else palette.textPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Box(modifier = Modifier.width(0.5.dp).height(16.dp).background(palette.divider))
                                IosIconTapButton(
                                    onClick = { showExportSheet = true },
                                    enabled = liveLogs.isNotEmpty() || state.connections.isNotEmpty() || state.requestHistory.isNotEmpty(),
                                    size = 34.dp,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.IosShare,
                                        contentDescription = "导出日志",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Box(modifier = Modifier.width(0.5.dp).height(16.dp).background(palette.divider))
                                IosIconTapButton(onClick = { showLogsMoreSheet = true }, size = 34.dp) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = "日志更多选项",
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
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
                // Exact iOS 3-segment lens (ClashActivityPageView.swift:272-298)
                ClashSegmentedControl(
                    options = listOf("连接", "请求", "日志"),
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
                                    text = if (selectedTab == 2) "搜索日志" else "目标域名、路由或规则",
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

                // Active severity filter chip on Logs tab (matches iOS ClashLogsView)
                if (selectedTab == 2 && state.logSeverityFilter != LogSeverityFilter.All) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.accent.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .iosPressScaleClickable(pressedScale = 0.94f) {
                                    onSelectLogSeverityFilter(LogSeverityFilter.All)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "级别：${state.logSeverityFilter.label}",
                                    color = palette.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清除筛选",
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (!state.isRunning) {
                    ActivityEmptyState(
                        icon = Icons.Rounded.Bolt,
                        title = "Clash 未连接",
                        message = "启动连接后查看实时活跃连接与路由流量汇总。",
                    )
                } else if (filteredConnections.isEmpty()) {
                    ActivityEmptyState(
                        icon = if (searchQuery.isNotBlank()) Icons.Rounded.Search else Icons.Rounded.Layers,
                        title = if (searchQuery.isNotBlank()) "无匹配结果" else "无活跃连接",
                        message = if (searchQuery.isNotBlank()) "尝试更换搜索关键词。" else "当前没有正在进行的网络连接。",
                    )
                } else {
                    val displayedChains = if (showAllChains) chainTotals else chainTotals.take(3)
                    IosBounceLazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = layout.bottomBarClearance),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (chainTotals.isNotEmpty() && searchQuery.isBlank()) {
                            item(key = "chain_totals") {
                                ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                    Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                        ClashGroupedSection(
                                            title = "路由汇总",
                                            trailingHeader = "${filteredConnections.size} 个连接",
                                        ) {
                                            displayedChains.forEachIndexed { idx, summary ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = summary.chain,
                                                            color = palette.textPrimary,
                                                            fontSize = 14.5.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = "${summary.count} 个连接",
                                                            color = palette.textSecondary,
                                                            fontSize = 12.sp,
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "↓ ${TrafficFormat.formatBytes(summary.download)}  ↑ ${TrafficFormat.formatBytes(summary.upload)}",
                                                        color = palette.textSecondary,
                                                        fontSize = 12.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                    )
                                                }
                                                if (idx < displayedChains.lastIndex || chainTotals.size > 3) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(horizontal = 16.dp),
                                                        thickness = 0.5.dp,
                                                        color = palette.divider,
                                                    )
                                                }
                                            }
                                            if (chainTotals.size > 3) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .iosRowClickable { showAllChains = !showAllChains }
                                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = if (showAllChains) "收起路由汇总" else "显示全部 ${chainTotals.size} 条路由",
                                                        color = palette.accent,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(filteredConnections, key = { it.id }) { conn ->
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                    ActivityConnectionCard(
                                        conn = conn,
                                        isActive = true,
                                        closedAtMillis = null,
                                        onClick = { inspectConnection = conn to true },
                                        onClose = { onCloseConnection(conn.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (filteredRequests.isEmpty()) {
                    ActivityEmptyState(
                        icon = if (searchQuery.isNotBlank()) Icons.Rounded.Search else Icons.Rounded.ReceiptLong,
                        title = if (searchQuery.isNotBlank()) "无匹配结果" else "暂无请求记录",
                        message = when {
                            searchQuery.isNotBlank() -> "尝试更换搜索关键词。"
                            state.requestsPaused -> "请求历史更新已暂停，点击右上角继续按钮恢复。"
                            state.isRunning -> "新的网络请求将实时记录于此（断开连接后仍保留）。"
                            else -> "启动连接后记录本次会话的实时与已关闭请求。"
                        },
                    )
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
                                        onClick = { inspectConnection = req.connection to req.isActive },
                                        onClose = if (req.isActive) ({ onCloseConnection(req.id) }) else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val isFiltered = searchQuery.isNotBlank() || state.logSeverityFilter != LogSeverityFilter.All
                if (filteredLogs.isEmpty()) {
                    val offerStartRecording = !state.logRecordingEnabled && !isFiltered
                    ActivityEmptyState(
                        icon = if (isFiltered) Icons.Rounded.Search else Icons.AutoMirrored.Rounded.FormatAlignLeft,
                        title = when {
                            isFiltered -> "无匹配结果"
                            offerStartRecording -> "未开启记录"
                            currentLogLevel == LogMessage.Level.Silent -> "日志级别已设为关闭"
                            else -> "暂无日志"
                        },
                        message = when {
                            isFiltered -> "尝试更换搜索关键词或清除级别筛选。"
                            offerStartRecording -> "日志记录已关闭。先前保留的日志不会丢失；重新开启后将记录新日志。"
                            currentLogLevel == LogMessage.Level.Silent -> "当前日志级别为关闭 (Silent)，请在日志设置中切换级别。"
                            state.isRunning -> "尚未记录到日志。当前保留 ${state.logRetention.label}（每日上限 20 MB）。"
                            else -> "连接运行时将自动记录日志，并在断开后继续保留 ${state.logRetention.label}（每日上限 20 MB）。"
                        },
                        actionText = when {
                            offerStartRecording -> "开始记录"
                            currentLogLevel == LogMessage.Level.Silent && !isFiltered -> "打开日志设置"
                            else -> null
                        },
                        onAction = when {
                            offerStartRecording -> ({ onToggleLogRecording(true) })
                            currentLogLevel == LogMessage.Level.Silent && !isFiltered -> ({ showLogSettingsSheet = true })
                            else -> null
                        },
                    )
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
                        items(filteredLogs, key = { it.id }) { entry ->
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                LogLineItem(log = entry.message)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        IosOptionSheet(
            title = "排序方式",
            items = ActivityConnectionSort.entries.map { option ->
                IosOptionItem(
                    title = option.label,
                    selected = connectionSort == option,
                    onClick = { connectionSort = option },
                )
            },
            onDismiss = { showSortSheet = false },
        )
    }

    if (showCloseAllConfirm) {
        IosConfirmSheet(
            title = "关闭全部活跃连接？",
            message = "应用可能会自动重新建立连接。",
            confirmText = "关闭全部连接",
            isDestructive = true,
            onDismiss = { showCloseAllConfirm = false },
            onConfirm = onCloseAllConnections,
        )
    }

    if (showClearRequestsConfirm) {
        IosConfirmSheet(
            title = "清空请求历史？",
            message = "将清除当前会话中已记录的全部请求。",
            confirmText = "清空",
            isDestructive = true,
            onDismiss = { showClearRequestsConfirm = false },
            onConfirm = onClearRequestHistory,
        )
    }

    if (showSeveritySheet) {
        IosOptionSheet(
            title = "显示日志级别",
            subtitle = "仅筛选当前页面显示的日志条目，不影响内核日志输出级别。",
            items = LogSeverityFilter.entries.map { option ->
                IosOptionItem(
                    title = option.label,
                    selected = state.logSeverityFilter == option,
                    onClick = { onSelectLogSeverityFilter(option) },
                )
            },
            onDismiss = { showSeveritySheet = false },
        )
    }

    if (showExportSheet) {
        val exportSubtitle = buildString {
            append("导出文件将自动脱敏订阅链接、节点凭证、令牌与密钥。")
            if (!state.logRecordingEnabled) {
                append("\n当前日志记录已关闭，导出内容不包含关闭期间的新日志。")
            }
        }
        IosOptionSheet(
            title = "导出脱敏日志",
            subtitle = exportSubtitle,
            items = listOf(
                IosOptionItem(
                    title = "系统分享…",
                    subtitle = "通过系统分享面板发送 .log 文件",
                    icon = Icons.Rounded.Share,
                    onClick = onShareLogs,
                ),
                IosOptionItem(
                    title = "保存到文件…",
                    subtitle = "保存为 ${LogRedactor.suggestedFileName()}",
                    icon = Icons.Rounded.Download,
                    onClick = { saveLogLauncher.launch(LogRedactor.suggestedFileName()) },
                ),
            ),
            onDismiss = { showExportSheet = false },
        )
    }

    if (showLogsMoreSheet) {
        IosOptionSheet(
            title = "日志选项",
            items = listOf(
                IosOptionItem(
                    title = "日志设置",
                    subtitle = "${if (state.logRecordingEnabled) "记录中" else "未记录"} · 保留 ${state.logRetention.label} · ${ClashViewModel.localizeKernelLogLevel(currentLogLevel)}",
                    icon = Icons.Rounded.Settings,
                    onClick = { showLogSettingsSheet = true },
                ),
                IosOptionItem(
                    title = "清空日志",
                    icon = Icons.Rounded.DeleteOutline,
                    destructive = true,
                    onClick = onClearLogs,
                ),
            ),
            onDismiss = { showLogsMoreSheet = false },
        )
    }

    // Exact iOS LogSettingsView sheet (LogsView.swift:93-189)
    if (showLogSettingsSheet) {
        IosModalSheet(
            title = "日志设置",
            cancelText = "完成",
            onDismiss = { showLogSettingsSheet = false },
        ) {
            ClashGroupedSection(
                footer = "开启日志记录以协助排查问题。按保留时长自动清理（每日上限 20 MB）。",
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .iosRowClickable { onToggleLogRecording(!state.logRecordingEnabled) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "记录日志",
                        color = palette.textPrimary,
                        fontSize = 16.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    IosSwitch(
                        checked = state.logRecordingEnabled,
                        onCheckedChange = onToggleLogRecording,
                    )
                }
                ClashRowDivider(startIndent = 16.dp)
                ClashGroupedRow(
                    title = "保留时长",
                    trailingText = state.logRetention.label,
                    onClick = { showLogRetentionSheet = true },
                )
                ClashRowDivider(startIndent = 16.dp)
                ClashGroupedRow(
                    title = "日志级别",
                    trailingText = ClashViewModel.localizeKernelLogLevel(currentLogLevel),
                    onClick = { showLogLevelSheet = true },
                )
            }
        }
    }

    if (showLogRetentionSheet) {
        IosOptionSheet(
            title = "保留时长",
            items = LogRetention.entries.map { option ->
                IosOptionItem(
                    title = option.label,
                    selected = state.logRetention == option,
                    onClick = { onSelectLogRetention(option) },
                )
            },
            onDismiss = { showLogRetentionSheet = false },
        )
    }

    // Full-width Apple sheet for Kernel Log Level selection (Item 3)
    if (showLogLevelSheet) {
        val options: List<LogMessage.Level?> = listOf(
            null,
            LogMessage.Level.Silent,
            LogMessage.Level.Error,
            LogMessage.Level.Warning,
            LogMessage.Level.Info,
            LogMessage.Level.Debug,
        )
        IosOptionSheet(
            title = "日志级别",
            subtitle = "写入内核覆写层，下次连接时生效；设为「关闭 (Silent)」即停止内核日志输出。",
            items = options.map { lv ->
                IosOptionItem(
                    title = ClashViewModel.localizeKernelLogLevel(lv),
                    selected = currentLogLevel == lv,
                    onClick = { onSelectKernelLogLevel(lv) },
                )
            },
            onDismiss = { showLogLevelSheet = false },
        )
    }

    // Connection / Request Details Sheet (matching iOS Connection Details / Request Details)
    inspectConnection?.let { (conn, isActive) ->
        IosModalSheet(
            title = if (isActive) "连接详情" else "请求详情",
            cancelText = "完成",
            onDismiss = { inspectConnection = null },
        ) {
            ClashGroupedSection(title = "目标") {
                ClashGroupedRow(
                    title = "主机",
                    trailingText = conn.host.ifBlank { conn.dstIP }.ifBlank { "—" },
                    showChevron = false,
                )
                if (conn.dstIP.isNotBlank() && conn.dstIP != conn.host) {
                    ClashRowDivider(startIndent = 16.dp)
                    ClashGroupedRow(title = "目标 IP", trailingText = conn.dstIP, showChevron = false)
                }
                if (conn.dstPort > 0) {
                    ClashRowDivider(startIndent = 16.dp)
                    ClashGroupedRow(title = "端口", trailingText = conn.dstPort.toString(), showChevron = false)
                }
                ClashRowDivider(startIndent = 16.dp)
                ClashGroupedRow(
                    title = "协议 / 类型",
                    trailingText = listOf(conn.network.uppercase(), conn.type).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" },
                    showChevron = false,
                )
            }

            ClashGroupedSection(title = "路由与流量") {
                ClashGroupedRow(
                    title = "路由链",
                    trailingText = conn.chains.asReversed().joinToString(" → ").ifBlank { "DIRECT" },
                    showChevron = false,
                )
                if (conn.rule.isNotBlank()) {
                    ClashRowDivider(startIndent = 16.dp)
                    ClashGroupedRow(
                        title = "命中规则",
                        trailingText = listOf(conn.rule, conn.rulePayload).filter { it.isNotBlank() }.joinToString(" · "),
                        showChevron = false,
                    )
                }
                ClashRowDivider(startIndent = 16.dp)
                ClashGroupedRow(title = "下载流量", trailingText = TrafficFormat.formatBytes(conn.download), showChevron = false)
                ClashRowDivider(startIndent = 16.dp)
                ClashGroupedRow(title = "上传流量", trailingText = TrafficFormat.formatBytes(conn.upload), showChevron = false)
            }

            if (isActive) {
                IosPrimaryButton(
                    text = "断开此连接",
                    containerColor = ClashColors.StatusRed,
                    onClick = {
                        inspectConnection = null
                        onCloseConnection(conn.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun ActivityEmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = LocalClashPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                color = palette.textSecondary,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            if (!actionText.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                IosPrimaryButton(
                    text = actionText,
                    onClick = onAction,
                    modifier = Modifier.width(180.dp),
                )
            }
        }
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
    onClick: (() -> Unit)? = null,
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

    ClashCard(cornerRadius = 18.dp, onClick = onClick) {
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
    val traffic by trafficState.collectAsStateWithLifecycle()
    var uiPssKb by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        onRefresh()
        uiPssKb = withContext(Dispatchers.IO) {
            val memInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memInfo)
            memInfo.totalPss
        }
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
