package com.github.kr328.clash.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosBounceLazyColumn
import com.github.kr328.clash.ui.components.IosCircleIconButton
import com.github.kr328.clash.ui.components.IosMotion
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.components.iosPressScaleClickable
import com.github.kr328.clash.ui.components.iosRowClickable
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.state.ParsedRule
import com.github.kr328.clash.ui.state.RuleParser
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.delay

/**
 * Exact iOS Rules page replica (1000005949_5_6nu1.png & ClashRulesSystemList.swift):
 * - Zero dev/stage banners
 * - Title: 「配置名」的规则
 * - Rule Scheme row (规则方案 -> 原始配置)
 * - Grouped-by-target card (规则 (N)): target name + count + chevron, plus 其余所有流量 (MATCH) row with target pill
 * - Tapping any target pushes Target Bucket Detail page (jump to Proxies + up to 200 rules with live hit counts)
 * - 规则集 section with real rule providers
 * - Floating bottom search bar (搜索规则) with 250ms debounce
 */
@Composable
fun RulesScreen(
    state: ClashUiState,
    onBack: (() -> Unit)?,
    onRefreshRules: () -> Unit,
    onOpenProxies: (targetGroup: String?) -> Unit,
    onUpdateProvider: (Provider) -> Unit,
    onRulesScreenVisibleChanged: (Boolean) -> Unit = {},
    isSheetClose: Boolean = false,
    showSheetGrabber: Boolean = false,
    headerDragModifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    var selectedBucket by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onRulesScreenVisibleChanged(true)
        onDispose {
            onRulesScreenVisibleChanged(false)
        }
    }

    // 250ms search debounce matching ClashRulesView.swift:366-371
    LaunchedEffect(searchQuery) {
        delay(250)
        debouncedQuery = searchQuery.trim()
    }

    val summary = state.rulesSummary
    val ruleProviders = remember(state.providers) {
        state.providers.filter { it.type == Provider.Type.Rule }
    }

    // Intercept system back / edge-swipe to return from bucket detail to rules overview first
    BackHandler(enabled = selectedBucket != null) {
        selectedBucket = null
    }

    // Unified iOS NavigationStack push/pop transition matching NavHost (350ms, CubicBezier(0.32,0.72,0,1), parallax -1/4, dim 0.85)
    AnimatedContent(
        targetState = selectedBucket,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
        transitionSpec = {
            if (targetState != null) {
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
        label = "rulesBucketDetailTransition",
    ) { activeBucket ->
        if (activeBucket != null) {
            val target = activeBucket
            val bucketRules = remember(summary.rules, target) {
                summary.rules.filter { !it.isMatchFallback && it.target == target }
            }
            val canJumpToProxy = target in state.proxyGroupNames

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.canvas),
            ) {
                ClashTopBar(
                    title = target,
                    onBack = { selectedBucket = null },
                    centeredTitle = true,
                    maxContentWidth = layout.detailMaxWidth,
                    isSheetClose = false,
                    showSheetGrabber = showSheetGrabber,
                    headerDragModifier = headerDragModifier,
                )

                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                IosBounceLazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        top = 12.dp,
                        bottom = if (showSheetGrabber) 32.dp + navBarBottom else layout.bottomBarClearance + navBarBottom,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (canJumpToProxy) {
                        item(key = "jump_proxy") {
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                    ClashCard(
                                        cornerRadius = ClashMetrics.RadiusGroupedCard,
                                        onClick = { onOpenProxies(target) },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Dns,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(24.dp),
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "在代理中打开「$target」",
                                                    color = palette.textPrimary,
                                                    fontSize = 15.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    text = "这些规则会将匹配流量转发到该分组。",
                                                    color = palette.textSecondary,
                                                    fontSize = 12.5.sp,
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = palette.textTertiary,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "bucket_header") {
                        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                            Text(
                                text = "${bucketRules.size} 条规则" +
                                    if (bucketRules.size > 200) "（显示前 200 条）" else "",
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = layout.horizontalPadding + 16.dp),
                            )
                        }
                    }

                    val capped = bucketRules.take(200)
                    item(key = "bucket_card") {
                        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                            Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                                    capped.forEachIndexed { idx, rule ->
                                        RuleDetailRow(rule = rule)
                                        if (idx < capped.lastIndex) {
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
        } else {
            // Main Rules Overview Page (1000005949_5_6nu1.png)
            val pageTitle = state.activeProfile?.name?.let { "「$it」的规则" } ?: "规则"
            val searchResults = remember(summary.rules, debouncedQuery) {
                if (debouncedQuery.isEmpty()) emptyList()
                else summary.rules.filter { r ->
                    r.payload.contains(debouncedQuery, ignoreCase = true) ||
                        r.type.contains(debouncedQuery, ignoreCase = true) ||
                        r.target.contains(debouncedQuery, ignoreCase = true)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.canvas)
                    .imePadding(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    ClashTopBar(
                        title = pageTitle,
                        onBack = onBack,
                        centeredTitle = onBack != null,
                        maxContentWidth = layout.detailMaxWidth,
                        isSheetClose = isSheetClose,
                        showSheetGrabber = showSheetGrabber,
                        headerDragModifier = headerDragModifier,
                        actions = {
                            IosCircleIconButton(onClick = onRefreshRules) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新规则",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                    )

                    if (debouncedQuery.isNotEmpty()) {
                        // Live Search Results (ClashRulesSystemList.swift:109-145: cap 50 rows)
                        val navBarBottom = WindowInsets.navigationBars
                            .exclude(WindowInsets.ime)
                            .asPaddingValues()
                            .calculateBottomPadding()
                        IosBounceLazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp + navBarBottom),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item(key = "search_header") {
                                ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                    Text(
                                        text = "共 ${searchResults.size} 条匹配",
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = layout.horizontalPadding + 16.dp),
                                    )
                                }
                            }

                            if (searchResults.isEmpty()) {
                                item(key = "search_empty") {
                                    ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 48.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "未找到与「$debouncedQuery」匹配的规则",
                                                color = palette.textSecondary,
                                                fontSize = 14.sp,
                                            )
                                        }
                                    }
                                }
                            } else {
                                val shown = searchResults.take(50)
                                item(key = "search_card") {
                                    ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                        Box(modifier = Modifier.padding(horizontal = layout.horizontalPadding)) {
                                            ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                                                shown.forEachIndexed { idx, rule ->
                                                    RuleDetailRow(rule = rule)
                                                    if (idx < shown.lastIndex) {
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
                                if (searchResults.size > 50) {
                                    item(key = "search_more") {
                                        ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                            Text(
                                                text = "还有 ${searchResults.size - 50} 条匹配结果，请输入更精确关键词",
                                                color = palette.textSecondary,
                                                fontSize = 12.5.sp,
                                                modifier = Modifier.padding(horizontal = layout.horizontalPadding + 16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Default iOS Grouped Rules Overview (1000005949_5_6nu1.png)
                        IosBounceColumn(modifier = Modifier.weight(1f)) {
                            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = layout.horizontalPadding, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                                ) {
                                    // Section 1: 规则方案 -> 原始配置
                                    ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 15.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "规则方案",
                                                color = palette.textPrimary,
                                                fontSize = 16.5.sp,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = summary.schemeName,
                                                color = palette.textSecondary,
                                                fontSize = 15.5.sp,
                                            )
                                        }
                                    }

                                    // Section 2: 规则 (N) grouped by target + 其余所有流量
                                    if (summary.rules.isEmpty() && summary.totalRuleCount > 0) {
                                        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 32.dp, horizontal = 20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                LatencySpinningArc(size = 20.dp, color = palette.accent)
                                                Text(
                                                    text = "正在加载 ${summary.totalRuleCount} 条规则…",
                                                    color = palette.textSecondary,
                                                    fontSize = 13.5.sp,
                                                )
                                            }
                                        }
                                    } else if (summary.rules.isEmpty()) {
                                        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 36.dp, horizontal = 20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Rule,
                                                    contentDescription = null,
                                                    tint = palette.textTertiary,
                                                    modifier = Modifier.size(36.dp),
                                                )
                                                Text(
                                                    text = "暂无规则",
                                                    color = palette.textPrimary,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    text = "当前配置未声明路由规则或规则集。",
                                                    color = palette.textSecondary,
                                                    fontSize = 13.sp,
                                                )
                                            }
                                        }
                                    } else {
                                        val footerText = if (summary.isLiveFromCore) {
                                            "按目标分组。这是内核正在生效的实时规则，点按分组可查看明细与命中计数。"
                                        } else {
                                            "按目标分组。启动连接后将自动同步内核实时规则与命中计数。"
                                        }

                                        ClashGroupedSection(
                                            title = "规则 (${summary.rules.size})",
                                            footer = footerText,
                                        ) {
                                            summary.targetBuckets.forEachIndexed { idx, (targetName, count) ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .iosRowClickable { selectedBucket = targetName }
                                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = targetName,
                                                        color = palette.textPrimary,
                                                        fontSize = 16.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = count.toString(),
                                                        color = palette.textSecondary,
                                                        fontSize = 15.5.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                        contentDescription = null,
                                                        tint = palette.textTertiary,
                                                        modifier = Modifier.size(19.dp),
                                                    )
                                                }
                                                val hasMoreAfter = idx < summary.targetBuckets.lastIndex || summary.fallbackRule != null
                                                if (hasMoreAfter) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(horizontal = 16.dp),
                                                        thickness = 0.5.dp,
                                                        color = palette.divider,
                                                    )
                                                }
                                            }

                                            // Fallback / MATCH row ("其余所有流量", matching 1000005949_5_6nu1.png)
                                            summary.fallbackRule?.let { fallback ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    ) {
                                                        Text(
                                                            text = "其余所有流量",
                                                            color = palette.textPrimary,
                                                            fontSize = 15.5.sp,
                                                        )
                                                        Text(
                                                            text = if (fallback.hitCount > 0L) {
                                                                "以上都未命中的流量 · 命中 ${fallback.hitCount} 次"
                                                            } else {
                                                                "以上都未命中的流量。"
                                                            },
                                                            color = palette.textSecondary,
                                                            fontSize = 12.sp,
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    RuleTargetPill(target = fallback.target)
                                                }
                                            }
                                        }
                                    }

                                    // Section 3: 规则集 (matching bottom of 1000005949_5_6nu1.png)
                                    if (ruleProviders.isNotEmpty() || summary.ruleProviderCount > 0) {
                                        val count = maxOf(ruleProviders.size, summary.ruleProviderCount)
                                        ClashGroupedSection(title = "规则集 ($count)") {
                                            if (ruleProviders.isEmpty()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "配置声明的规则集",
                                                        color = palette.textPrimary,
                                                        fontSize = 16.sp,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Text(
                                                        text = "$count 组",
                                                        color = palette.textSecondary,
                                                        fontSize = 15.sp,
                                                    )
                                                }
                                            } else {
                                                ruleProviders.forEachIndexed { idx, provider ->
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
                                                            Text(
                                                                text = provider.vehicleType.name,
                                                                color = palette.textSecondary,
                                                                fontSize = 12.sp,
                                                            )
                                                        }
                                                        if (updating) {
                                                            LatencySpinningArc(size = 16.dp, color = palette.accent)
                                                        } else {
                                                            IosCircleIconButton(onClick = { onUpdateProvider(provider) }) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Refresh,
                                                                    contentDescription = "更新规则集",
                                                                    tint = palette.accent,
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (idx < ruleProviders.lastIndex) {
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

                                    Spacer(
                                        modifier = Modifier
                                            .windowInsetsPadding(
                                                WindowInsets.navigationBars
                                                    .exclude(WindowInsets.ime)
                                                    .only(WindowInsetsSides.Bottom),
                                            )
                                            .height(104.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Bottom Search Bar ("搜索规则", matching 1000005949_5_6nu1.png)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars
                                .exclude(WindowInsets.ime)
                                .only(WindowInsetsSides.Bottom),
                        )
                        .padding(horizontal = layout.horizontalPadding, vertical = 14.dp),
                ) {
                    ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .shadow(
                                    elevation = if (palette.isDark) 0.dp else 12.dp,
                                    shape = CircleShape,
                                    ambientColor = Color(0x1C000000),
                                    spotColor = Color(0x18000000),
                                ),
                            shape = CircleShape,
                            color = palette.card.copy(alpha = 0.96f),
                            border = BorderStroke(0.5.dp, palette.cardBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "搜索规则",
                                            color = palette.textSecondary,
                                            fontSize = 16.sp,
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = palette.textPrimary,
                                            fontSize = 16.sp,
                                        ),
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleDetailRow(rule: ParsedRule) {
    val palette = LocalClashPalette.current
    val typeLine = buildList {
        add(RuleParser.localizeRuleType(rule.type))
        if (rule.size > 0) add("${rule.size} 条目")
        if (rule.hitCount > 0L) add("命中 ${rule.hitCount} 次")
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = rule.payload.ifBlank { RuleParser.localizeRuleType(rule.type) },
                color = palette.textPrimary,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = typeLine,
                color = palette.textSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        RuleTargetPill(target = rule.target)
    }
}

/** Matches iOS ClashRuleListRow trailing target pill (ClashRulesSystemList.swift:308-353). */
@Composable
private fun RuleTargetPill(target: String) {
    val palette = LocalClashPalette.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(palette.raisedFill)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = target.ifBlank { "—" },
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
