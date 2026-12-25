package com.github.kr328.clash.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.core.model.Provider
import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.core.model.ProxyGroup
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashSegmentedControl
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceLazyColumn
import com.github.kr328.clash.ui.components.IosIconTapButton
import com.github.kr328.clash.ui.components.IosModalSheet
import com.github.kr328.clash.ui.components.IosMotion
import com.github.kr328.clash.ui.components.IosSwitch
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.ClashViewModel
import com.github.kr328.clash.ui.state.ProxyRowDensity
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Exact iOS Proxies page replica (ClashProxiesSystemList.swift + ClashProxiesView.swift):
 * - Inset-grouped section card per proxy group (26dp radius, 24dp section gap)
 * - Keeps 1 group open on entry (proxiesKeepsOneGroupOpen), tap header toggles with 200ms easeInOut
 * - Group header: name (17sp SemiBold), kind · activeNode (11.5sp), live delay, Locate/Test/Count/Chevron
 * - Node rows: 18dp checkmark gutter, Standard (2-line with protocol) or Compact (1-line), trailing 36dp+ latency button
 * - Exact iOS latency thresholds: <800ms Green, 800..1599ms Yellow, >=1600ms Orange, timeout = 8dp red dot
 * - Toolbar: Test-All sweep with live progress, Fold/Unfold, Refresh, Display Options sheet
 */
@Composable
fun ProxiesScreen(
    state: ClashUiState,
    onBack: (() -> Unit)?,
    onSelectProxy: (groupName: String, proxyName: String) -> Unit,
    onTestGroup: (groupName: String) -> Unit,
    onTestSingleNode: (groupName: String, proxyName: String) -> Unit,
    onSweepAll: () -> Unit,
    onRefresh: () -> Unit,
    onFollowRefreshDelays: suspend () -> Unit,
    onUpdateProvider: (Provider) -> Unit,
    onSortChange: (ProxySort) -> Unit,
    onDensityChange: (ProxyRowDensity) -> Unit,
    onExcludeNotSelectableChange: (Boolean) -> Unit,
    isScreenVisible: Boolean = true,
    isSheetClose: Boolean = false,
    showSheetGrabber: Boolean = false,
    headerDragModifier: Modifier = Modifier,
    initialFocusGroup: String? = null,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnFollowRefreshDelays by rememberUpdatedState(onFollowRefreshDelays)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var expandedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastExpandedGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var userFoldedAll by rememberSaveable { mutableStateOf(false) }
    var showDisplayOptions by remember { mutableStateOf(false) }

    val visibleGroupNames = state.proxyGroupNames
    val isSearching = searchQuery.isNotBlank()
    val shouldFollowDelays = isScreenVisible &&
        state.isRunning &&
        state.outboundMode != TunnelState.Mode.Direct

    // Follow kernel background health-check history every 10s while proxy list is visible & STARTED
    // (mirrors iOS NodesModel.followHealthChecksWhileVisible; read-only, never triggers active probes)
    LaunchedEffect(lifecycleOwner, shouldFollowDelays) {
        if (!shouldFollowDelays) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                latestOnFollowRefreshDelays()
                delay(ClashViewModel.PROXY_DELAY_FOLLOW_INTERVAL_MS)
            }
        }
    }

    // ClashPlatformLayout.proxiesKeepsOneGroupOpen = true on iOS (ClashProxiesView.swift:2842-2863;
    // HomePresentation.swift:799-803 globalToOpen opens GLOBAL in Global mode)
    LaunchedEffect(visibleGroupNames, state.outboundMode, initialFocusGroup) {
        if (!isSearching && !userFoldedAll && visibleGroupNames.isNotEmpty()) {
            val requested = initialFocusGroup?.takeIf { it in visibleGroupNames }
            if (requested != null) {
                expandedGroups = setOf(requested)
                lastExpandedGroup = requested
            } else if (state.outboundMode == TunnelState.Mode.Global && "GLOBAL" in visibleGroupNames && "GLOBAL" !in expandedGroups && lastExpandedGroup == null) {
                expandedGroups = setOf("GLOBAL")
                lastExpandedGroup = "GLOBAL"
            } else if (expandedGroups.none { it in visibleGroupNames }) {
                val preferred = if (state.outboundMode == TunnelState.Mode.Global && "GLOBAL" in visibleGroupNames) {
                    "GLOBAL"
                } else {
                    lastExpandedGroup?.takeIf { it in visibleGroupNames }
                        ?: visibleGroupNames.firstOrNull { !it.equals("GLOBAL", ignoreCase = true) }
                        ?: visibleGroupNames.first()
                }
                expandedGroups = setOf(preferred)
                lastExpandedGroup = preferred
            }
        }
    }

    val filteredGroups = remember(
        visibleGroupNames,
        state.proxyGroups,
        searchQuery,
        state.proxySort,
        state.singleNodeDelays,
        state.testingNodes,
    ) {
        val q = searchQuery.trim()
        visibleGroupNames.mapNotNull { name ->
            val group = state.proxyGroups[name] ?: return@mapNotNull null
            val sorted = sortGroupMembers(
                proxies = group.proxies,
                sort = state.proxySort,
                singleNodeDelays = state.singleNodeDelays,
                testingNodes = state.testingNodes,
            )
            if (q.isEmpty()) {
                name to group.copy(proxies = sorted)
            } else {
                val groupMatches = name.contains(q, ignoreCase = true)
                val matchingMembers = if (groupMatches) {
                    sorted
                } else {
                    sorted.filter { p ->
                        p.name.contains(q, ignoreCase = true) ||
                            p.title.contains(q, ignoreCase = true) ||
                            localizeProxyDisplayName(p).contains(q, ignoreCase = true) ||
                            p.type.contains(q, ignoreCase = true)
                    }
                }
                if (matchingMembers.isEmpty() && !groupMatches) null
                else name to group.copy(proxies = matchingMembers)
            }
        }
    }

    val proxyProviders = remember(state.providers) {
        state.providers.filter { it.type == Provider.Type.Proxy }
    }

    val anyExpanded = expandedGroups.any { it in visibleGroupNames }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .imePadding(),
    ) {
        val sweep = state.sweepProgress
        ClashTopBar(
            title = "代理",
            onBack = onBack,
            centeredTitle = false,
            maxContentWidth = layout.detailMaxWidth,
            isSheetClose = isSheetClose,
            showSheetGrabber = showSheetGrabber,
            headerDragModifier = headerDragModifier,
            titleTrailing = if (sweep != null) {
                {
                    Surface(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(CircleShape)
                            .iosPressScaleClickable(pressedScale = 0.92f, onClick = onSweepAll),
                        shape = CircleShape,
                        color = palette.card,
                        border = BorderStroke(0.5.dp, palette.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            LatencySpinningArc(size = 12.dp, color = palette.accent)
                            Text(
                                text = "${sweep.first}/${sweep.second}",
                                color = palette.textSecondary,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                null
            },
            actions = {
                // iOS ControlGroup capsule matching ClashProxiesToolbar.swift (never overlaps title on any width)
                Surface(
                    modifier = Modifier
                        .height(36.dp)
                        .shadow(
                            elevation = if (palette.isDark) 0.dp else 4.dp,
                            shape = CircleShape,
                            ambientColor = Color(0x14000000),
                            spotColor = Color(0x10000000),
                        ),
                    shape = CircleShape,
                    color = palette.card,
                    border = BorderStroke(0.5.dp, palette.cardBorder),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    ) {
                        if (sweep == null) {
                            IosIconTapButton(onClick = onSweepAll, size = 34.dp) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "全部测速",
                                    tint = if (state.isRunning) palette.accent else palette.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(0.5.dp)
                                    .height(16.dp)
                                    .background(palette.divider),
                            )
                        }

                        IosIconTapButton(
                            size = 34.dp,
                            onClick = {
                                if (anyExpanded) {
                                    lastExpandedGroup = expandedGroups.firstOrNull { it in visibleGroupNames }
                                    expandedGroups = emptySet()
                                    userFoldedAll = true
                                } else {
                                    val target = lastExpandedGroup?.takeIf { it in visibleGroupNames }
                                        ?: visibleGroupNames.firstOrNull()
                                    if (target != null) {
                                        expandedGroups = setOf(target)
                                        lastExpandedGroup = target
                                        userFoldedAll = false
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (anyExpanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                                contentDescription = if (anyExpanded) "折叠全部" else "展开分组",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .height(16.dp)
                                .background(palette.divider),
                        )

                        IosIconTapButton(onClick = onRefresh, size = 34.dp) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "刷新",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(17.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .height(16.dp)
                                .background(palette.divider),
                        )

                        IosIconTapButton(onClick = { showDisplayOptions = true }, size = 34.dp) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "显示选项",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            },
        )

        // Search Bar (ClashProxiesView .searchable prompt "搜索代理")
        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layout.horizontalPadding, vertical = 8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.card,
                    border = BorderStroke(0.5.dp, palette.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "搜索代理",
                                    color = palette.textSecondary,
                                    fontSize = 15.sp,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = palette.textPrimary,
                                    fontSize = 15.sp,
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除搜索",
                                tint = palette.textSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .iosPressScaleClickable(pressedScale = 0.85f) { searchQuery = "" },
                            )
                        }
                    }
                }
            }
        }

        // Empty / Direct / Disconnected states (ClashProxiesSystemList.swift:153-253)
        when {
            state.outboundMode == TunnelState.Mode.Direct -> {
                ProxyEmptyStateBox(
                    icon = Icons.AutoMirrored.Rounded.CompareArrows,
                    title = "直连模式",
                    message = "当前未使用代理。切换到「规则」或「全局」模式即可选择节点。",
                )
            }
            visibleGroupNames.isEmpty() && !state.isRunning -> {
                ProxyEmptyStateBox(
                    icon = Icons.Rounded.Dns,
                    title = "启动连接以查看代理",
                    message = "连接启动后将实时加载策略分组与节点延迟。",
                )
            }
            visibleGroupNames.isEmpty() -> {
                ProxyEmptyStateBox(
                    icon = Icons.Rounded.Dns,
                    title = "暂无代理",
                    message = "当前配置尚未包含可用代理分组或节点。",
                )
            }
            filteredGroups.isEmpty() && isSearching -> {
                ProxyEmptyStateBox(
                    icon = Icons.Rounded.Search,
                    title = "未找到「$searchQuery」",
                    message = "请尝试其他节点名称或协议关键词。",
                )
            }
            else -> {
                val navBarBottom = WindowInsets.navigationBars
                    .exclude(WindowInsets.ime)
                    .asPaddingValues()
                    .calculateBottomPadding()
                IosBounceLazyColumn(
                    modifier = Modifier.weight(1f),
                    state = listState,
                    contentPadding = PaddingValues(
                        top = ClashMetrics.SpacingCompact,
                        bottom = if (isSheetClose) 32.dp + navBarBottom else layout.bottomBarClearance + navBarBottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                ) {
                    if (!state.isRunning) {
                        item(key = "offline_notice") {
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Text(
                                    text = "连接后测速可获得实时延迟",
                                    color = palette.textSecondary,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(horizontal = layout.horizontalPadding + 4.dp),
                                )
                            }
                        }
                    }

                    items(
                        items = filteredGroups,
                        key = { (groupName, _) -> "group:$groupName" },
                    ) { (groupName, group) ->
                        val isOpen = isSearching || groupName in expandedGroups
                        val isGroupTesting = groupName in state.testingGroups

                        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                            Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                ProxyGroupSectionCard(
                                    groupName = groupName,
                                    group = group,
                                    allGroups = state.proxyGroups,
                                    isOpen = isOpen,
                                    isRunning = state.isRunning,
                                    isGroupTesting = isGroupTesting,
                                    testingNodes = state.testingNodes,
                                    singleNodeDelays = state.singleNodeDelays,
                                    density = state.proxyRowDensity,
                                    onToggleExpand = {
                                        if (groupName in expandedGroups) {
                                            expandedGroups = expandedGroups - groupName
                                            if (expandedGroups.isEmpty()) userFoldedAll = true
                                        } else {
                                            expandedGroups = expandedGroups + groupName
                                            lastExpandedGroup = groupName
                                            userFoldedAll = false
                                        }
                                    },
                                    onLocateCurrent = {
                                        if (groupName !in expandedGroups) {
                                            expandedGroups = expandedGroups + groupName
                                            lastExpandedGroup = groupName
                                            userFoldedAll = false
                                        }
                                        val idx = filteredGroups.indexOfFirst { it.first == groupName }
                                        if (idx >= 0) {
                                            scope.launch {
                                                delay(180)
                                                listState.animateScrollToItem(idx)
                                            }
                                        }
                                    },
                                    onTestGroup = { onTestGroup(groupName) },
                                    onSelectProxy = { proxyName -> onSelectProxy(groupName, proxyName) },
                                    onTestNode = { proxyName -> onTestSingleNode(groupName, proxyName) },
                                )
                            }
                        }
                    }

                    // Proxy Providers section (ClashProxiesSystemList.swift:448-524)
                    if (proxyProviders.isNotEmpty() && !isSearching) {
                        item(key = "proxy_providers") {
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = layout.horizontalPadding),
                                ) {
                                    Text(
                                        text = "代理集合 (${proxyProviders.size})",
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                                    )
                                    ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                                        proxyProviders.forEachIndexed { idx, provider ->
                                            val updating = "${provider.type}:${provider.name}" in state.updatingProviders
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = provider.name,
                                                        color = palette.textPrimary,
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = provider.vehicleType.name,
                                                        color = palette.textSecondary,
                                                        fontSize = 12.sp,
                                                    )
                                                }
                                                if (updating) {
                                                    LatencySpinningArc(size = 16.dp, color = palette.accent)
                                                } else {
                                                    IosIconTapButton(
                                                        onClick = { onUpdateProvider(provider) },
                                                        size = 34.dp,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Refresh,
                                                            contentDescription = "更新代理集合",
                                                            tint = palette.accent,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            if (idx < proxyProviders.lastIndex) {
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
                        }
                    }
                }
            }
        }
    }

    // iOS Display Options Sheet (ClashProxiesDisplayOptionsView, ClashProxiesView.swift:4156-4345)
    if (showDisplayOptions) {
        IosModalSheet(
            title = "显示选项",
            cancelText = "完成",
            onDismiss = { showDisplayOptions = false },
        ) {
            ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "排序",
                            color = palette.textSecondary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val sortOptions = listOf(ProxySort.Default, ProxySort.Delay, ProxySort.Title)
                        ClashSegmentedControl(
                            options = listOf("默认", "延迟", "名称"),
                            selectedIndex = sortOptions.indexOf(state.proxySort).coerceAtLeast(0),
                            onSelect = { idx -> onSortChange(sortOptions[idx]) },
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "节点行样式",
                            color = palette.textSecondary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val densities = listOf(ProxyRowDensity.Standard, ProxyRowDensity.Compact)
                        ClashSegmentedControl(
                            options = densities.map { it.label },
                            selectedIndex = densities.indexOf(state.proxyRowDensity).coerceAtLeast(0),
                            onSelect = { idx -> onDensityChange(densities[idx]) },
                        )
                    }
                }
            }

            ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .iosRowClickable { onExcludeNotSelectableChange(!state.proxyExcludeNotSelectable) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "隐藏不可切换分组",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "仅显示支持手动选节点的策略组",
                            color = palette.textSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    IosSwitch(
                        checked = state.proxyExcludeNotSelectable,
                        onCheckedChange = onExcludeNotSelectableChange,
                    )
                }
            }
        }
    }
}

/**
 * Inset-grouped section card for one Proxy Group (ClashProxiesSystemList.swift:256-346, 1414-1848).
 */
@Composable
private fun ProxyGroupSectionCard(
    groupName: String,
    group: ProxyGroup,
    allGroups: Map<String, ProxyGroup>,
    isOpen: Boolean,
    isRunning: Boolean,
    isGroupTesting: Boolean,
    testingNodes: Set<String>,
    singleNodeDelays: Map<String, Int>,
    density: ProxyRowDensity,
    onToggleExpand: () -> Unit,
    onLocateCurrent: () -> Unit,
    onTestGroup: () -> Unit,
    onSelectProxy: (String) -> Unit,
    onTestNode: (String) -> Unit,
) {
    val palette = LocalClashPalette.current
    val activeMember = remember(group, singleNodeDelays) {
        group.proxies.firstOrNull { it.name == group.now }
    }
    val activeDelay = remember(activeMember, singleNodeDelays, allGroups) {
        if (activeMember == null || ClashViewModel.isNonTestableBuiltinProxy(activeMember)) null
        else resolveDisplayDelay(activeMember, singleNodeDelays, allGroups)
    }
    val countLabel = if (group.proxies.size > 999) "999+" else group.proxies.size.toString()
    val kindLabel = localizeGroupKind(group.type)
    val activeNowLabel = localizeProxyNameLabel(group.now)

    ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
        // Group Header Row (ClashProxyGroupHeaderRow)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .iosRowClickable(onClick = onToggleExpand)
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = groupName,
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (activeNowLabel.isNotBlank()) "$kindLabel · $activeNowLabel" else "$kindLabel · 无节点",
                        color = palette.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (activeDelay != null && activeDelay > 0) {
                        Text(
                            text = "$activeDelay ms",
                            color = latencyColor(activeDelay, palette.latencyYellow),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            // Trailing header action slots (ClashProxiesSystemList.swift:1528-1650)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (group.now.isNotBlank()) {
                    IosIconTapButton(
                        onClick = onLocateCurrent,
                        size = 34.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "定位当前节点",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .iosPressScaleClickable(
                            enabled = isRunning && !isGroupTesting,
                            pressedScale = 0.88f,
                            onClick = onTestGroup,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isGroupTesting) {
                        LatencySpinningArc(size = 13.dp, color = palette.textSecondary)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "分组测速",
                            tint = if (isRunning) palette.accent else palette.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.padding(start = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = countLabel,
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = if (isOpen) Icons.Rounded.KeyboardArrowDown
                        else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Member rows with iOS 0.2s easeInOut fold/unfold (ClashProxiesView.swift:2823)
        AnimatedVisibility(
            visible = isOpen && group.proxies.isNotEmpty(),
            enter = expandVertically(IosMotion.groupFoldTween()) + fadeIn(IosMotion.groupFoldTween()),
            exit = shrinkVertically(IosMotion.groupFoldTween()) + fadeOut(IosMotion.groupFoldTween()),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = palette.divider,
                )
                group.proxies.forEachIndexed { idx, proxy ->
                    val isSelected = proxy.name == group.now
                    val isNonTestable = ClashViewModel.isNonTestableBuiltinProxy(proxy)
                    val isNodeTesting = !isNonTestable && (isGroupTesting || proxy.name in testingNodes)
                    val effectiveDelay = if (isNonTestable) null else resolveDisplayDelay(proxy, singleNodeDelays, allGroups)
                    val subGroupRoute = if (proxy.isGroup) allGroups[proxy.name]?.now?.let(::localizeProxyNameLabel) else null

                    ProxyMemberRow(
                        proxy = proxy,
                        subGroupRoute = subGroupRoute,
                        isSelected = isSelected,
                        isRunning = isRunning,
                        isNonTestable = isNonTestable,
                        isTesting = isNodeTesting,
                        effectiveDelay = effectiveDelay,
                        density = density,
                        onSelect = { onSelectProxy(proxy.name) },
                        onTest = { onTestNode(proxy.name) },
                    )
                    if (idx < group.proxies.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 46.dp, end = 16.dp),
                            thickness = 0.5.dp,
                            color = palette.divider,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Exact replica of iOS ClashProxyMemberListRow (ClashProxiesSystemList.swift:775-1208):
 * - 18dp leading checkmark gutter
 * - Standard (2-line: 15sp title + 11.5sp protocol/sub-group route) or Compact (1-line)
 * - Trailing 36dp+ latency button: untested=bolt, testing=15dp arc, measured=ms (green/yellow/orange), failed=8dp red dot
 */
@Composable
private fun ProxyMemberRow(
    proxy: Proxy,
    subGroupRoute: String?,
    isSelected: Boolean,
    isRunning: Boolean,
    isNonTestable: Boolean,
    isTesting: Boolean,
    effectiveDelay: Int?,
    density: ProxyRowDensity,
    onSelect: () -> Unit,
    onTest: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val displayTitle = remember(proxy) { localizeProxyDisplayName(proxy) }
    val subtitle = remember(proxy, subGroupRoute) {
        when {
            proxy.isGroup && !subGroupRoute.isNullOrBlank() -> "${localizeGroupKind(proxy.type)} · $subGroupRoute"
            proxy.isGroup -> localizeGroupKind(proxy.type)
            else -> proxy.type.uppercase()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onSelect,
            )
            .padding(
                start = 16.dp,
                end = 12.dp,
                top = if (density == ProxyRowDensity.Compact) 11.dp else 10.dp,
                bottom = if (density == ProxyRowDensity.Compact) 11.dp else 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 18dp leading checkmark gutter (ClashProxiesSystemList.swift:790-798)
        Box(
            modifier = Modifier.width(18.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "已选中",
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(ClashMetrics.SpacingRow))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayTitle,
                color = if (isSelected) palette.accent else palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (density == ProxyRowDensity.Standard && subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.width(ClashMetrics.SpacingCompact))

        // Independent single-node latency test slot (minWidth 48dp; built-in exits like DIRECT display "—" and skip test)
        if (isNonTestable) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(34.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = "—",
                    color = palette.textTertiary,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .iosPressScaleClickable(
                        enabled = isRunning && !isTesting,
                        pressedScale = 0.90f,
                        onClick = onTest,
                    ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                when {
                    isTesting -> {
                        LatencySpinningArc(
                            size = 15.dp,
                            strokeWidth = 1.8.dp,
                            color = palette.textSecondary,
                        )
                    }
                    effectiveDelay != null && effectiveDelay > 0 -> {
                        Text(
                            text = "${effectiveDelay}ms",
                            color = latencyColor(effectiveDelay, palette.latencyYellow),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                        )
                    }
                    effectiveDelay == -1 -> {
                        // Exact iOS failed/timed-out indicator: 8pt solid red circle (ClashProxiesSystemList.swift:1150-1207)
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ClashColors.StatusRed),
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "测试延迟",
                            tint = if (isRunning) palette.accent else palette.textTertiary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProxyEmptyStateBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
) {
    val palette = LocalClashPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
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
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = message,
                color = palette.textSecondary,
                fontSize = 13.5.sp,
            )
        }
    }
}

/**
 * Resolves displayed latency:
 * - > 0: valid ms
 * - -1: explicitly failed / timed out (renders 8dp solid red dot)
 * - null: untested (renders bolt icon)
 */
private fun resolveDisplayDelay(
    proxy: Proxy,
    singleNodeDelays: Map<String, Int>,
    allGroups: Map<String, ProxyGroup> = emptyMap(),
): Int? {
    if (ClashViewModel.isNonTestableBuiltinProxy(proxy)) return null
    singleNodeDelays[proxy.name]?.let { override ->
        return if (override > 0) override else -1
    }
    if (proxy.isGroup) {
        var current = allGroups[proxy.name]
        var depth = 0
        while (current != null && depth < 5) {
            depth++
            val targetName = current.now
            if (targetName.isBlank()) break
            if (ClashViewModel.isNonTestableBuiltinName(targetName)) return null
            singleNodeDelays[targetName]?.let { override ->
                return if (override > 0) override else -1
            }
            val next = allGroups[targetName]
            if (next != null) {
                current = next
            } else {
                break
            }
        }
    }
    return when {
        proxy.delay in 1..65534 -> proxy.delay
        proxy.delay >= 65535 -> -1
        else -> null
    }
}

private fun localizeProxyNameLabel(name: String): String = when (name.trim().uppercase()) {
    "DIRECT" -> "直连"
    "REJECT" -> "拒绝"
    "REJECT-DROP" -> "静默拒绝"
    "COMPATIBLE" -> "兼容"
    "PASS", "PASS-RULE" -> "跳过"
    else -> name
}

private fun localizeProxyDisplayName(proxy: Proxy): String {
    val raw = proxy.title.ifBlank { proxy.name }
    return localizeProxyNameLabel(raw)
}

/**
 * Exact iOS latency thresholds (ClashProxiesSnapshot.swift:165-171):
 * - 1 ..< 800 ms   -> Green
 * - 800 ..< 1600 ms -> Yellow
 * - >= 1600 ms     -> Orange
 */
private fun latencyColor(delayMs: Int, yellowColor: Color): Color = when {
    delayMs < 800 -> ClashColors.StatusGreen
    delayMs < 1600 -> yellowColor
    else -> ClashColors.StatusOrange
}

/**
 * Matches iOS Delay sort order (ClashProxiesSnapshot.swift:1252-1281):
 * measured ascending < testing < untested < failed/timeout.
 */
private fun sortGroupMembers(
    proxies: List<Proxy>,
    sort: ProxySort,
    singleNodeDelays: Map<String, Int>,
    testingNodes: Set<String>,
): List<Proxy> = when (sort) {
    ProxySort.Default -> proxies
    ProxySort.Title -> proxies.sortedBy { it.title.ifBlank { it.name }.lowercase() }
    ProxySort.Delay -> proxies.withIndex().sortedWith(
        compareBy<IndexedValue<Proxy>>(
            { indexed ->
                val p = indexed.value
                val d = resolveDisplayDelay(p, singleNodeDelays)
                when {
                    d != null && d > 0 -> 0
                    p.name in testingNodes -> 1
                    d == null -> 2
                    else -> 3
                }
            },
            { indexed ->
                val d = resolveDisplayDelay(indexed.value, singleNodeDelays)
                if (d != null && d > 0) d else Int.MAX_VALUE
            },
            { it.index },
        )
    ).map { it.value }
}

private fun localizeGroupKind(type: String): String = when (type.lowercase()) {
    "selector", "select" -> "手动选择"
    "urltest", "url-test" -> "自动测速"
    "fallback" -> "故障转移"
    "loadbalance", "load-balance" -> "负载均衡"
    "relay" -> "链式代理"
    "direct" -> "直连"
    "reject", "rejectdrop" -> "拒绝"
    else -> type
}
