package com.github.kr328.clash.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosIconTapButton
import com.github.kr328.clash.ui.components.IosMotion
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.TrafficSparkline
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.EgressIpState
import com.github.kr328.clash.ui.state.LiveTrafficState
import com.github.kr328.clash.ui.state.SpeedUnit
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Exact replica of iOS ClashHomeView (ClashClientUI/Features/Home/ClashHomeView.swift):
 * - Pinned header with profile selector + 104x44pt capsule START/STOP button
 * - Generous top breathing room (24pt phone / 40pt tablet landscape) & 24pt card spacing
 * - Single-column full-width cards on BOTH phone portrait and tablet landscape (matching iPad screenshot)
 * - iOS rubber-band overscroll bounce
 * - Outbound Mode, Proxies, Rules, Traffic, External IP, LAN IP cards
 */
@Composable
fun HomeScreen(
    state: ClashUiState,
    trafficState: StateFlow<LiveTrafficState>,
    lanRefreshing: StateFlow<Boolean>,
    onToggleClash: () -> Unit,
    onSelectMode: (TunnelState.Mode) -> Unit,
    onOpenProfileCenter: () -> Unit,
    onOpenProxies: () -> Unit,
    onOpenRules: () -> Unit,
    onCheckEgressIp: () -> Unit,
    onRefreshLanIp: (withFeedback: Boolean) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val scrollState = rememberScrollState()
    val isScrolling: () -> Boolean = remember(scrollState) { { scrollState.isScrollInProgress } }

    LaunchedEffect(Unit) {
        if (state.lanIp == null) {
            onRefreshLanIp(false)
        }
    }

    val proxyPreviewNames = remember(state.proxyGroupNames, state.proxyGroups) {
        state.proxyGroupNames.take(3).map { name ->
            val now = state.proxyGroups[name]?.now?.takeIf { it.isNotBlank() }
            if (now != null && name != now) "$name · $now" else name
        }.joinToString(" · ")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        // Pinned Top Bar (ClashHomeView.swift:309-330)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.canvas)
                .statusBarsPadding(),
        ) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = layout.horizontalPadding,
                            end = layout.horizontalPadding,
                            top = ClashMetrics.SpacingSection,
                            bottom = if (layout.isTabletLandscape) ClashMetrics.SpacingCompact else ClashMetrics.SpacingTight,
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileHeaderButton(
                            profileName = state.activeProfile?.name ?: "选择配置",
                            onClick = onOpenProfileCenter,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(ClashMetrics.SpacingCompact))
                        PrimaryToggleButton(
                            isRunning = state.isRunning,
                            isTransitioning = state.isTransitioning,
                            onClick = onToggleClash,
                        )
                    }

                    // On iPad/Regular, connection status stays pinned in header (ClashHomeView.swift:312-322)
                    if (layout.isTabletLandscape) {
                        Spacer(modifier = Modifier.height(ClashMetrics.SpacingRow))
                        ConnectionStatusLine(
                            isRunning = state.isRunning,
                            activeProfileName = state.activeProfile?.name,
                            primaryNodeName = state.primaryNodeName,
                            primaryNodeDelay = state.primaryNodeDelay,
                            trafficState = trafficState,
                            isScrolling = isScrolling,
                        )
                    }
                }
            }
        }

        // Scrollable single-column card stack with iOS rubber-band bounce
        IosBounceColumn(
            modifier = Modifier.weight(1f),
            scrollState = scrollState,
        ) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding),
                ) {
                    if (!layout.isTabletLandscape) {
                        // Phone compact: generous breathing space then scrolling status line (1000005941_0_rrd5.png)
                        Spacer(modifier = Modifier.height(14.dp))
                        ConnectionStatusLine(
                            isRunning = state.isRunning,
                            activeProfileName = state.activeProfile?.name,
                            primaryNodeName = state.primaryNodeName,
                            primaryNodeDelay = state.primaryNodeDelay,
                            trafficState = trafficState,
                            isScrolling = isScrolling,
                        )
                        Spacer(modifier = Modifier.height(ClashMetrics.SpacingStandard))
                    } else {
                        Spacer(modifier = Modifier.height(layout.homeContentTopInset))
                    }

                    // Single-column full-width card stack (spacing = 24pt, ClashHomeView.swift:250)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                    ) {
                        OutboundModeCard(
                            currentMode = state.outboundMode,
                            onSelectMode = onSelectMode,
                        )

                        // ClashHomeCatalog.swift:83-89: Direct mode hides Proxies & Rules; Global hides Rules
                        if (state.outboundMode != TunnelState.Mode.Direct) {
                            ProxiesSummaryCard(
                                totalUniqueProxies = state.totalUniqueProxies,
                                groupCount = state.proxyGroupNames.size,
                                previewNames = proxyPreviewNames,
                                onClick = onOpenProxies,
                            )
                        }

                        if (state.outboundMode == TunnelState.Mode.Rule) {
                            RulesSummaryCard(
                                schemeName = state.rulesSummary.schemeName,
                                ruleCount = state.rulesSummary.totalRuleCount,
                                ruleProviderCount = state.rulesSummary.ruleProviderCount,
                                onClick = onOpenRules,
                            )
                        }

                        TrafficCard(
                            trafficState = trafficState,
                            speedUnit = state.speedUnit,
                            isScrolling = isScrolling,
                        )

                        ExternalIpCard(
                            isRunning = state.isRunning,
                            egress = state.egressIp,
                            onRefresh = onCheckEgressIp,
                        )

                        LanIpCard(
                            lanIp = state.lanIp,
                            interfaceLabel = state.lanInterfaceLabel,
                            lanRefreshing = lanRefreshing,
                            onRefresh = { onRefreshLanIp(true) },
                        )
                    }

                    Spacer(modifier = Modifier.height(layout.bottomBarClearance))
                }
            }
        }
    }
}

/**
 * Collects [LiveTrafficState] while pausing UI emissions during active scroll/fling so scrolling
 * incurs zero recompositions; flushes the latest sample immediately once scroll settles.
 */
@Composable
private fun rememberScrollThrottledTraffic(
    trafficState: StateFlow<LiveTrafficState>,
    isScrolling: () -> Boolean,
): State<LiveTrafficState> {
    val uiState = remember(trafficState) { mutableStateOf(trafficState.value) }
    LaunchedEffect(trafficState, isScrolling) {
        var latest = trafficState.value
        var pending = false

        launch {
            trafficState.collect { value ->
                latest = value
                if (isScrolling()) {
                    pending = true
                } else {
                    pending = false
                    uiState.value = value
                }
            }
        }

        launch {
            snapshotFlow { isScrolling() }
                .distinctUntilChanged()
                .collect { scrolling ->
                    if (!scrolling && pending) {
                        pending = false
                        uiState.value = latest
                    }
                }
        }
    }
    return uiState
}

/**
 * Matches iOS profileButton (ClashHomeView.swift:353-405):
 * Sparkles/stack icon (tint) + title2 bold (22sp) + chevronDown (secondary).
 */
@Composable
private fun ProfileHeaderButton(
    profileName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(palette.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(ClashMetrics.SpacingCompact))
        Text(
            text = profileName,
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "打开配置中心",
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Matches iOS primaryAction (ClashHomeView.swift:657-722, 1022-1091):
 * Fixed 104x44pt capsule, .green when running ("停止"), app accent when stopped ("启动").
 */
@Composable
private fun PrimaryToggleButton(
    isRunning: Boolean,
    isTransitioning: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val containerColor by animateColorAsState(
        targetValue = when {
            isTransitioning -> palette.raisedFill
            isRunning -> ClashColors.StatusGreen
            else -> palette.accent
        },
        animationSpec = tween(220),
        label = "primaryBtnBg",
    )

    Surface(
        modifier = Modifier
            .width(104.dp)
            .height(ClashMetrics.MinimumHitTarget)
            .clip(CircleShape)
            .iosPressScaleClickable(enabled = !isTransitioning, pressedScale = 0.95f, onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isTransitioning) {
                LatencySpinningArc(
                    size = 18.dp,
                    color = palette.textSecondary,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = if (isRunning) "停止" else "启动",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Matches iOS ClashHomeConnectionStatus (ClashHomeView.swift:447-482, 1203-1244):
 * .subheadline (15sp), .secondary, monospaced digits, " · " separator.
 * Isolated from parent HomeScreen so 1s elapsed ticks only recompose this single Text.
 */
@Composable
private fun ConnectionStatusLine(
    isRunning: Boolean,
    activeProfileName: String?,
    primaryNodeName: String?,
    primaryNodeDelay: Int?,
    trafficState: StateFlow<LiveTrafficState>,
    isScrolling: () -> Boolean,
) {
    val palette = LocalClashPalette.current
    val traffic by rememberScrollThrottledTraffic(trafficState, isScrolling)
    val statusText = remember(
        isRunning,
        activeProfileName,
        primaryNodeName,
        primaryNodeDelay,
        traffic.elapsedText,
    ) {
        if (!isRunning) {
            if (activeProfileName == null) "未选择配置" else "未连接"
        } else {
            buildList {
                activeProfileName?.takeIf { it.isNotBlank() }?.let { add(it) }
                primaryNodeName?.takeIf { it.isNotBlank() }?.let { add(it) }
                primaryNodeDelay?.let { add("$it ms") }
                add(traffic.elapsedText)
            }.joinToString(" · ")
        }
    }

    Text(
        text = statusText,
        color = palette.textSecondary,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun HomeCardHeader(
    icon: ImageVector,
    title: String,
    tint: Color = LocalClashPalette.current.textPrimary,
    animateIcon: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ClashGlyphSlot minWidth = 26pt (ClashHomeView.swift:1348-1355)
        Box(
            modifier = Modifier.width(26.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (animateIcon) {
                AnimatedContent(
                    targetState = icon,
                    transitionSpec = {
                        fadeIn(IosMotion.symbolCrossfadeTween()) togetherWith
                            fadeOut(IosMotion.symbolCrossfadeTween())
                    },
                    label = "cardHeaderIcon",
                ) { currentIcon ->
                    Icon(
                        imageVector = currentIcon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(ClashMetrics.SpacingCompact))
        Text(
            text = title,
            color = tint,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

private data class ModeOption(
    val mode: TunnelState.Mode,
    val title: String,
    val subtitle: String,
)

private val OutboundModeOptions = listOf(
    ModeOption(TunnelState.Mode.Global, "全局", "全部流量走所选代理"),
    ModeOption(TunnelState.Mode.Rule, "规则", "按配置的规则转发流量"),
    ModeOption(TunnelState.Mode.Direct, "直连", "所有流量直接连接目标"),
)

/**
 * Matches iOS ClashHomeRoutingCard spacious style (ClashHomeView.swift:2225-2418):
 * - Top padding 16pt, header padded horizontal 16pt, accent tint, dynamic mode icon
 * - 3 full-bleed rows with smooth spring-sliding selection band (response=0.36, damping=0.82)
 * - Title: 20sp Bold (selected, accent) / SemiBold (unselected, primary)
 * - Subtitle: 13sp secondary, shown only on selected row
 */
@Composable
private fun OutboundModeCard(
    currentMode: TunnelState.Mode,
    onSelectMode: (TunnelState.Mode) -> Unit,
) {
    val palette = LocalClashPalette.current
    val density = LocalDensity.current
    val modeIcon = when (currentMode) {
        TunnelState.Mode.Global -> Icons.Rounded.CallMerge
        TunnelState.Mode.Direct -> Icons.AutoMirrored.Rounded.CompareArrows
        else -> Icons.AutoMirrored.Rounded.AltRoute
    }
    val selectedIndex = OutboundModeOptions.indexOfFirst { it.mode == currentMode }.coerceAtLeast(0)

    var rowHeights by remember { mutableIntStateOf(0) }
    val measuredRowHeights = remember { IntArray(OutboundModeOptions.size) }
    var layoutTick by remember { mutableIntStateOf(0) }

    val targetOffsetPx = remember(selectedIndex, layoutTick) {
        var acc = 0
        for (i in 0 until selectedIndex) {
            acc += measuredRowHeights[i]
        }
        acc
    }
    val targetHeightPx = remember(selectedIndex, layoutTick) {
        measuredRowHeights[selectedIndex].takeIf { it > 0 } ?: rowHeights
    }
    val bandOffsetPx = animateFloatAsState(
        targetValue = targetOffsetPx.toFloat(),
        animationSpec = IosMotion.outboundBandSpring(),
        label = "modeBandOffset",
    )
    val bandHeight by animateDpAsState(
        targetValue = with(density) { targetHeightPx.toDp() },
        animationSpec = IosMotion.outboundBandSpring(),
        label = "modeBandHeight",
    )

    ClashCard(cornerRadius = ClashMetrics.RadiusHomeCard) {
        Column(modifier = Modifier.padding(top = ClashMetrics.SpacingStandard, bottom = 6.dp)) {
            Box(modifier = Modifier.padding(horizontal = ClashMetrics.SpacingStandard)) {
                HomeCardHeader(
                    icon = modeIcon,
                    title = "出站模式",
                    tint = palette.accent,
                    animateIcon = true,
                )
            }
            Spacer(modifier = Modifier.height(ClashMetrics.SpacingStandard))

            Box(modifier = Modifier.fillMaxWidth()) {
                // Full-bleed sliding selection band via GPU translationY (zero relayout)
                if (targetHeightPx > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationY = bandOffsetPx.value }
                            .height(bandHeight)
                            .background(palette.modeBand),
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    OutboundModeOptions.forEachIndexed { idx, option ->
                        val isSelected = option.mode == currentMode
                        val titleColor by animateColorAsState(
                            targetValue = if (isSelected) palette.accent else palette.textPrimary,
                            animationSpec = tween(180),
                            label = "modeTitleColor",
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { size ->
                                    if (measuredRowHeights[idx] != size.height) {
                                        measuredRowHeights[idx] = size.height
                                        rowHeights = size.height
                                        layoutTick++
                                    }
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelectMode(option.mode) },
                                )
                                .padding(
                                    horizontal = ClashMetrics.SpacingStandard,
                                    vertical = ClashMetrics.SpacingRow,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.width(24.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选中",
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(ClashMetrics.SpacingCompact))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    color = titleColor,
                                    fontSize = 20.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                )
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(tween(180)) + expandVertically(IosMotion.outboundBandSpring()),
                                    exit = fadeOut(tween(120)) + shrinkVertically(IosMotion.outboundBandSpring()),
                                ) {
                                    Text(
                                        text = option.subtitle,
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(top = 3.dp),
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

/**
 * Matches iOS ClashHomeDomainCountCard for Proxies (ClashHomeView.swift:2443-2603).
 */
@Composable
private fun ProxiesSummaryCard(
    totalUniqueProxies: Int,
    groupCount: Int,
    previewNames: String,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current

    ClashCard(
        cornerRadius = ClashMetrics.RadiusHomeCard,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(ClashMetrics.SpacingStandard),
            verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCompact),
        ) {
            HomeCardHeader(
                icon = Icons.Rounded.Dns,
                title = "代理",
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCompact),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = totalUniqueProxies.toString(),
                        color = palette.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "个代理",
                        color = palette.textSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                Text(
                    text = "$groupCount 分组",
                    color = palette.textSecondary,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            if (previewNames.isNotBlank()) {
                Text(
                    text = previewNames,
                    color = palette.textSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Matches iOS ClashHomeDomainCountCard for Rules (ClashHomeView.swift:2545-2563).
 */
@Composable
private fun RulesSummaryCard(
    schemeName: String,
    ruleCount: Int,
    ruleProviderCount: Int,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val subtitle = "规则方案 $ruleCount 条 · 规则集 $ruleProviderCount 组 · $ruleCount 条规则"

    ClashCard(
        cornerRadius = ClashMetrics.RadiusHomeCard,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(ClashMetrics.SpacingStandard),
            verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCompact),
        ) {
            HomeCardHeader(
                icon = Icons.Rounded.Rule,
                title = "规则",
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
            Text(
                text = schemeName,
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Matches iOS ClashHomeTrafficCard (ClashHomeView.swift:1395-1677):
 * Padding 16pt, spacing 16pt, Upload (.green) / Download (.blue), 34pt sparkline.
 * Isolated collector: 1s traffic ticks recompose ONLY this card, and pause during active scroll.
 */
@Composable
private fun TrafficCard(
    trafficState: StateFlow<LiveTrafficState>,
    speedUnit: SpeedUnit,
    isScrolling: () -> Boolean,
) {
    val traffic by rememberScrollThrottledTraffic(trafficState, isScrolling)

    ClashCard(cornerRadius = ClashMetrics.RadiusHomeCard) {
        Column(
            modifier = Modifier.padding(ClashMetrics.SpacingStandard),
            verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingStandard),
        ) {
            HomeCardHeader(
                icon = Icons.Rounded.MonitorHeart,
                title = "流量",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingRow),
            ) {
                TrafficMetricColumn(
                    icon = Icons.Rounded.ArrowUpward,
                    iconTint = ClashColors.StatusGreen,
                    label = "上传",
                    speed = TrafficFormat.formatSpeed(traffic.uploadSpeedBytes, speedUnit),
                    total = "${TrafficFormat.formatBytes(traffic.uploadTotalBytes)} 累计",
                    modifier = Modifier.weight(1f),
                )
                TrafficMetricColumn(
                    icon = Icons.Rounded.ArrowDownward,
                    iconTint = ClashColors.StatusBlue,
                    label = "下载",
                    speed = TrafficFormat.formatSpeed(traffic.downloadSpeedBytes, speedUnit),
                    total = "${TrafficFormat.formatBytes(traffic.downloadTotalBytes)} 累计",
                    modifier = Modifier.weight(1f),
                )
            }
            TrafficSparkline(
                uploadSamples = traffic.uploadHistory,
                downloadSamples = traffic.downloadHistory,
            )
        }
    }
}

@Composable
private fun TrafficMetricColumn(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    speed: String,
    total: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingTight),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            text = speed,
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = total,
            color = palette.textTertiary,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

/**
 * Matches iOS ClashHomeExternalIPCard (ClashHomeView.swift:1695-1858):
 * Shows public exit IP queried over active tunnel, or "—" when disconnected / unavailable.
 */
@Composable
private fun ExternalIpCard(
    isRunning: Boolean,
    egress: EgressIpState,
    onRefresh: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val detailText = when {
        !isRunning -> "启动连接后查看出口 IP"
        egress.isChecking -> "正在查询…"
        !egress.error.isNullOrBlank() -> egress.error
        else -> listOfNotNull(egress.country, egress.isp).joinToString(" · ")
            .ifBlank { if (egress.address != null) "当前代理出口" else "点击右上角刷新查询" }
    }

    ClashCard(cornerRadius = ClashMetrics.RadiusHomeCard) {
        Column(
            modifier = Modifier.padding(ClashMetrics.SpacingStandard),
            verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCompact),
        ) {
            HomeCardHeader(
                icon = Icons.Rounded.Public,
                title = "出口 IP",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isRunning) {
                            Text(
                                text = "未连接",
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                        if (egress.isChecking) {
                            Box(
                                modifier = Modifier.size(ClashMetrics.MinimumHitTarget),
                                contentAlignment = Alignment.Center,
                            ) {
                                LatencySpinningArc(size = 16.dp, color = palette.accent)
                            }
                        } else {
                            IosIconTapButton(
                                onClick = onRefresh,
                                enabled = isRunning,
                                size = ClashMetrics.MinimumHitTarget,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新出口 IP",
                                    tint = if (isRunning) palette.accent else palette.textTertiary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                },
            )
            Text(
                text = if (isRunning) (egress.address ?: "—") else "—",
                color = if (isRunning && egress.address != null) palette.textPrimary else palette.textSecondary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detailText,
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Matches iOS ClashHomeLANIPCard (ClashHomeView.swift:1969-2055):
 * Reads device's active local network interface IPv4 address.
 */
@Composable
private fun LanIpCard(
    lanIp: String?,
    interfaceLabel: String?,
    lanRefreshing: StateFlow<Boolean>,
    onRefresh: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val isRefreshing by lanRefreshing.collectAsState()

    ClashCard(cornerRadius = ClashMetrics.RadiusHomeCard) {
        Column(
            modifier = Modifier.padding(ClashMetrics.SpacingStandard),
            verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingCompact),
        ) {
            HomeCardHeader(
                icon = Icons.Rounded.Lan,
                title = "局域网 IP",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (lanIp == null && !isRefreshing) {
                            Text(
                                text = "未接入局域网",
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                        if (isRefreshing) {
                            Box(
                                modifier = Modifier.size(ClashMetrics.MinimumHitTarget),
                                contentAlignment = Alignment.Center,
                            ) {
                                LatencySpinningArc(size = 16.dp, color = palette.accent)
                            }
                        } else {
                            IosIconTapButton(
                                onClick = onRefresh,
                                size = ClashMetrics.MinimumHitTarget,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新局域网 IP",
                                    tint = palette.accent,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                },
            )
            Text(
                text = lanIp ?: "—",
                color = if (lanIp != null) palette.textPrimary else palette.textSecondary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when {
                    isRefreshing -> "正在刷新局域网地址…"
                    lanIp != null -> interfaceLabel?.let { "本设备 · $it" } ?: "本设备"
                    else -> "请连接 Wi-Fi 或开启个人热点"
                },
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
            )
        }
    }
}
