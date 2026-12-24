package com.github.kr328.clash.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashIconBadge
import com.github.kr328.clash.ui.components.TrafficSparkline
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.TrafficFormat
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: ClashUiState,
    listState: LazyListState = rememberLazyListState(),
    onToggleClash: () -> Unit,
    onSelectMode: (TunnelState.Mode) -> Unit,
    onSelectProfile: (Profile) -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenProxies: () -> Unit,
    onOpenRules: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val haptic = LocalHapticFeedback.current
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }

    ClashAdaptiveContainer(
        maxWidth = layout.gridMaxWidth,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = layout.horizontalPadding,
                end = layout.horizontalPadding,
                top = if (layout.isTabletLandscape) 20.dp else 14.dp,
                bottom = layout.bottomBarClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(layout.cardSpacing),
        ) {
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showProfileSheet = true }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClashIconBadge(
                                icon = Icons.Rounded.FolderSpecial,
                                backgroundColor = palette.accent,
                                size = if (layout.isTabletLandscape) 36.dp else 32.dp,
                                iconSize = if (layout.isTabletLandscape) 21.dp else 19.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = state.activeProfile?.name ?: "未选择配置",
                                color = palette.textPrimary,
                                fontSize = layout.sp(22f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "切换配置",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        PrimaryToggleButton(
                            isRunning = state.isRunning,
                            isTransitioning = state.isTransitioning,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleClash()
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val statusLine = buildStatusLine(state)
                    Text(
                        text = statusLine,
                        color = palette.textSecondary,
                        fontSize = layout.sp(14f),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }

            if (layout.isTabletLandscape) {
                item(key = "tablet_row_primary") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(layout.cardSpacing),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutboundModeCard(
                                currentMode = state.outboundMode,
                                onSelectMode = { mode ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectMode(mode)
                                },
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            TrafficCard(state = state)
                        }
                    }
                }

                item(key = "tablet_row_secondary") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(layout.cardSpacing),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            ProxiesSummaryCard(
                                totalProxies = state.totalUniqueProxies,
                                groupNames = state.proxyGroupNames,
                                isRunning = state.isRunning,
                                onClick = onOpenProxies,
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            RulesSummaryCard(
                                state = state,
                                onClick = onOpenRules,
                            )
                        }
                    }
                }
            } else {
                item(key = "outbound_mode") {
                    OutboundModeCard(
                        currentMode = state.outboundMode,
                        onSelectMode = { mode ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMode(mode)
                        },
                    )
                }

                item(key = "proxies_card") {
                    ProxiesSummaryCard(
                        totalProxies = state.totalUniqueProxies,
                        groupNames = state.proxyGroupNames,
                        isRunning = state.isRunning,
                        onClick = onOpenProxies,
                    )
                }

                item(key = "rules_card") {
                    RulesSummaryCard(
                        state = state,
                        onClick = onOpenRules,
                    )
                }

                item(key = "traffic_card") {
                    TrafficCard(state = state)
                }
            }
        }
    }

    if (showProfileSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = palette.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "切换配置",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                    )
                    TextButton(
                        onClick = {
                            showProfileSheet = false
                            onOpenProfiles()
                        },
                    ) {
                        Text("管理全部配置", color = palette.accent, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (state.profiles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "还没有任何订阅配置",
                                color = palette.textSecondary,
                                fontSize = 15.sp,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = CircleShape,
                                color = palette.accent,
                                modifier = Modifier.clickable {
                                    showProfileSheet = false
                                    onOpenProfiles()
                                },
                            ) {
                                Text(
                                    text = "去导入订阅",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(state.profiles, key = { it.uuid }) { profile ->
                            val isSelected = profile.uuid == state.activeProfile?.uuid
                            val isSwitching = profile.uuid == state.switchingProfileId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) palette.canvas else Color.Transparent)
                                    .clickable {
                                        onSelectProfile(profile)
                                        showProfileSheet = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        color = if (isSelected) palette.accent else palette.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = when {
                                            !profile.imported -> "未提交"
                                            profile.type == Profile.Type.Url -> "订阅链接"
                                            profile.type == Profile.Type.File -> "本地文件"
                                            else -> "外部配置"
                                        },
                                        color = palette.textSecondary,
                                        fontSize = 12.sp,
                                    )
                                }
                                if (isSwitching) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accent,
                                    )
                                } else if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "已选中",
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp),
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

private fun buildStatusLine(state: ClashUiState): String {
    if (!state.isRunning) {
        val profileName = state.activeProfile?.name
        return if (profileName != null) {
            "$profileName · 未运行 · 点击启动或下拉磁贴开启"
        } else {
            "未运行 · 请先点击上方导入配置"
        }
    }
    val parts = mutableListOf<String>()
    state.activeProfile?.name?.let { parts.add(it) }
    state.primaryNodeName?.let { parts.add(it) }
    state.primaryNodeDelay?.let { parts.add("$it ms") }
    parts.add(state.elapsedText)
    return parts.joinToString(" · ")
}

@Composable
private fun PrimaryToggleButton(
    isRunning: Boolean,
    isTransitioning: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "toggleScale",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isTransitioning -> Color(0xFFD1D1D6)
            isRunning -> ClashColors.StatusGreen
            else -> palette.accent
        },
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 350f),
        label = "toggleColor",
    )

    Surface(
        modifier = Modifier
            .widthIn(min = 104.dp)
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                enabled = !isTransitioning,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = CircleShape,
        color = bgColor,
        shadowElevation = 2.dp,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            AnimatedContent(
                targetState = Triple(isRunning, isTransitioning, if (isRunning) "停止" else "启动"),
                transitionSpec = {
                    (fadeIn(tween(160)) + scaleIn(initialScale = 0.92f, animationSpec = tween(160))) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.92f, animationSpec = tween(120)))
                },
                label = "toggleContent",
            ) { (_, transitioning, label) ->
                if (transitioning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.2.dp,
                        color = Color.White,
                    )
                } else {
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OutboundModeCard(
    currentMode: TunnelState.Mode,
    onSelectMode: (TunnelState.Mode) -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val modes = listOf(
        Triple(TunnelState.Mode.Global, "全局", "所有流量均经由代理转发"),
        Triple(TunnelState.Mode.Rule, "规则", "按配置的规则转发流量"),
        Triple(TunnelState.Mode.Direct, "直连", "所有流量直接连接目标地址"),
    )
    val selectedIndex = modes.indexOfFirst { it.first == currentMode }.let { if (it < 0) 1 else it }

    ClashCard(cornerRadius = layout.cardCornerRadius) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.AltRoute,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "出站模式",
                color = palette.accent,
                fontSize = layout.sp(16f),
                fontWeight = FontWeight.SemiBold,
            )
        }

        modes.forEachIndexed { idx, (mode, title, subtitle) ->
            val isSelected = idx == selectedIndex
            val rowBg by animateColorAsState(
                targetValue = if (isSelected) palette.selectedHighlight else Color.Transparent,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f),
                label = "modeRowBg",
            )
            val titleColor by animateColorAsState(
                targetValue = if (isSelected) palette.accent else palette.textPrimary,
                animationSpec = tween(160),
                label = "modeTitleColor",
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(rowBg)
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.width(30.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isSelected,
                            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.7f, animationSpec = spring(0.82f, 320f)),
                            exit = fadeOut(tween(100)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "当前选中",
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = titleColor,
                            fontSize = 20.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        )
                        AnimatedVisibility(
                            visible = isSelected,
                            enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = 0.82f, stiffness = 300f)),
                            exit = fadeOut(tween(120)) + shrinkVertically(spring(dampingRatio = 0.82f, stiffness = 300f)),
                        ) {
                            Text(
                                text = subtitle,
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
            }

            if (idx < modes.lastIndex && !isSelected && idx + 1 != selectedIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp, end = 18.dp),
                    thickness = 0.5.dp,
                    color = palette.divider,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun ProxiesSummaryCard(
    totalProxies: Int,
    groupNames: List<String>,
    isRunning: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    ClashCard(cornerRadius = layout.cardCornerRadius, onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = if (layout.isTabletLandscape) 18.dp else 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "代理",
                    color = palette.textPrimary,
                    fontSize = layout.sp(17f),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$totalProxies",
                    color = palette.textPrimary,
                    fontSize = layout.sp(24f),
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "个代理",
                    color = palette.textSecondary,
                    fontSize = layout.sp(14f),
                    modifier = Modifier.padding(bottom = 2.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${groupNames.size} 分组",
                    color = palette.textSecondary,
                    fontSize = layout.sp(14f),
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val groupLine = when {
                groupNames.isNotEmpty() -> groupNames.take(5).joinToString(" · ")
                isRunning -> "正在加载策略组…"
                else -> "启动后可选择节点与测速"
            }
            Text(
                text = groupLine,
                color = palette.textSecondary,
                fontSize = layout.sp(13f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RulesSummaryCard(
    state: ClashUiState,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val summary = state.rulesSummary
    val ruleCount = summary.rules.size
    val providerCount = summary.ruleProviderCount

    ClashCard(cornerRadius = layout.cardCornerRadius, onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = if (layout.isTabletLandscape) 18.dp else 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Rule,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "规则",
                    color = palette.textPrimary,
                    fontSize = layout.sp(17f),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = summary.schemeName,
                color = palette.textPrimary,
                fontSize = layout.sp(22f),
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(6.dp))

            val subtitle = if (ruleCount > 0 || providerCount > 0) {
                "规则方案 $ruleCount 条 · 规则集 $providerCount 组 · 共 $ruleCount 条规则"
            } else if (state.activeProfile == null) {
                "导入配置后自动解析规则条数"
            } else {
                "规则方案 0 条 · 点进查看说明"
            }
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = layout.sp(13f),
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TrafficCard(state: ClashUiState) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val upSpeed = TrafficFormat.formatSpeed(state.uploadSpeedBytes, state.speedUnit)
    val downSpeed = TrafficFormat.formatSpeed(state.downloadSpeedBytes, state.speedUnit)
    val upTotal = TrafficFormat.formatBytes(state.uploadTotalBytes)
    val downTotal = TrafficFormat.formatBytes(state.downloadTotalBytes)

    ClashCard(cornerRadius = layout.cardCornerRadius) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = if (layout.isTabletLandscape) 18.dp else 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.MonitorHeart,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "流量",
                    color = palette.textPrimary,
                    fontSize = layout.sp(17f),
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "上传",
                            tint = ClashColors.StatusGreen,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "上传",
                            color = palette.textSecondary,
                            fontSize = layout.sp(14f),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = upSpeed,
                        color = palette.textPrimary,
                        fontSize = layout.sp(22f),
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$upTotal 累计",
                        color = palette.textSecondary,
                        fontSize = layout.sp(13f),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "下载",
                            tint = ClashColors.StatusBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "下载",
                            color = palette.textSecondary,
                            fontSize = layout.sp(14f),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = downSpeed,
                        color = palette.textPrimary,
                        fontSize = layout.sp(22f),
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$downTotal 累计",
                        color = palette.textSecondary,
                        fontSize = layout.sp(13f),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            TrafficSparkline(
                uploadSamples = state.uploadHistory,
                downloadSamples = state.downloadHistory,
            )
        }
    }
}
