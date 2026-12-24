package com.github.kr328.clash.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.LatencySpinningArc
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette

@Composable
fun ProxiesScreen(
    state: ClashUiState,
    listState: LazyListState = rememberLazyListState(),
    onBack: (() -> Unit)?,
    onSelectProxy: (group: String, proxy: String) -> Unit,
    onTestGroup: (group: String) -> Unit,
    onSetSort: (ProxySort) -> Unit,
    onSetColumns: (Int) -> Unit,
    onSetExcludeNotSelectable: (Boolean) -> Unit,
    onRefresh: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val haptic = LocalHapticFeedback.current
    var selectedGroup by rememberSaveable { mutableStateOf(state.proxyGroupNames.firstOrNull().orEmpty()) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var tabletColumns by rememberSaveable { mutableIntStateOf(2) }
    var showMenu by remember { mutableStateOf(false) }

    // Tablet landscape defaults to 2 columns (matches iOS ClashProxyBrowsing.columnCount & addendum 2);
    // Compact (phone & tablet portrait) respects user preference (1 or 2).
    val effectiveColumns = if (layout.isTabletLandscape) {
        tabletColumns.coerceIn(2, 3)
    } else {
        state.proxyColumns.coerceIn(1, 2)
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    LaunchedEffect(state.proxyGroupNames) {
        if (selectedGroup.isBlank() || selectedGroup !in state.proxyGroupNames) {
            selectedGroup = state.proxyGroupNames.firstOrNull().orEmpty()
        }
    }

    val currentGroup = state.proxyGroups[selectedGroup]
    val isTesting = selectedGroup in state.testingGroups
    val filteredProxies = remember(currentGroup, searchQuery) {
        val list = currentGroup?.proxies.orEmpty()
        if (searchQuery.isBlank()) list
        else list.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.type.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "代理",
            onBack = onBack,
            maxContentWidth = layout.gridMaxWidth,
            actions = {
                if (selectedGroup.isNotBlank()) {
                    IconButton(
                        onClick = { onTestGroup(selectedGroup) },
                        enabled = !isTesting,
                    ) {
                        if (isTesting) {
                            LatencySpinningArc(color = palette.accent, size = 20.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = "测速",
                                tint = palette.accent,
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "排序与视图",
                            tint = palette.textPrimary,
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("默认排序${if (state.proxySort == ProxySort.Default) " ✓" else ""}") },
                            onClick = {
                                showMenu = false
                                onSetSort(ProxySort.Default)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("按名称排序${if (state.proxySort == ProxySort.Title) " ✓" else ""}") },
                            onClick = {
                                showMenu = false
                                onSetSort(ProxySort.Title)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("按延迟排序${if (state.proxySort == ProxySort.Delay) " ✓" else ""}") },
                            onClick = {
                                showMenu = false
                                onSetSort(ProxySort.Delay)
                            },
                        )
                        if (layout.isTabletLandscape) {
                            DropdownMenuItem(
                                text = { Text(if (effectiveColumns == 2) "切换为三列视图" else "切换为双列视图") },
                                onClick = {
                                    showMenu = false
                                    tabletColumns = if (effectiveColumns == 2) 3 else 2
                                },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(if (state.proxyColumns == 2) "切换为单列视图" else "切换为双列视图") },
                                onClick = {
                                    showMenu = false
                                    onSetColumns(if (state.proxyColumns == 2) 1 else 2)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (state.proxyExcludeNotSelectable) "显示不可选策略组" else "隐藏不可选策略组"
                                )
                            },
                            onClick = {
                                showMenu = false
                                onSetExcludeNotSelectable(!state.proxyExcludeNotSelectable)
                            },
                        )
                    }
                }
            },
        )

        if (state.proxyGroupNames.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (state.isRunning) "当前配置暂无可用策略组" else "服务未启动",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (state.isRunning) "请检查配置文件中的 proxy-groups" else "请返回首页启动连接后再选择节点与测速",
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                    )
                }
            }
            return
        }

        ClashAdaptiveContainer(
            maxWidth = layout.gridMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Group selector pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = layout.horizontalPadding, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.proxyGroupNames.forEach { groupName ->
                        val isSelected = groupName == selectedGroup
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) palette.accent else palette.card,
                            border = if (isSelected) null else BorderStroke(0.5.dp, palette.cardBorder),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedGroup = groupName },
                        ) {
                            Text(
                                text = groupName,
                                color = if (isSelected) Color.White else palette.textPrimary,
                                fontSize = layout.sp(14f),
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                // Search box
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜索节点或类型…", fontSize = layout.sp(14f), color = palette.textSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.card,
                        unfocusedContainerColor = palette.card,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.cardBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 4.dp),
                )

                // Group header summary
                if (currentGroup != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = layout.horizontalPadding + 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${currentGroup.type} · 当前：${currentGroup.now.ifBlank { "未选" }}",
                            color = palette.textSecondary,
                            fontSize = layout.sp(13f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${filteredProxies.size} 个节点",
                            color = palette.textSecondary,
                            fontSize = layout.sp(13f),
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }

                val selectable = currentGroup?.type == "Selector"
                val rows = remember(filteredProxies, effectiveColumns) {
                    filteredProxies.chunked(effectiveColumns)
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = layout.horizontalPadding,
                        end = layout.horizontalPadding,
                        top = 4.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (layout.isTabletLandscape) 12.dp else 10.dp),
                ) {
                    items(rows, key = { row -> row.joinToString("|") { it.name } }) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (layout.isTabletLandscape) 12.dp else 10.dp),
                        ) {
                            rowItems.forEach { proxy ->
                                val isSelected = proxy.name == currentGroup?.now
                                ProxyNodeCard(
                                    proxy = proxy,
                                    isSelected = isSelected,
                                    isTesting = isTesting,
                                    selectable = selectable,
                                    onClick = {
                                        if (selectable) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectProxy(selectedGroup, proxy.name)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat((effectiveColumns - rowItems.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProxyNodeCard(
    proxy: Proxy,
    isSelected: Boolean,
    isTesting: Boolean,
    selectable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val delayText = when {
        proxy.delay in 1..65534 -> "${proxy.delay} ms"
        proxy.delay >= 65535 -> "超时"
        else -> ""
    }
    val delayColor = when {
        proxy.delay in 1..199 -> ClashColors.StatusGreen
        proxy.delay in 200..499 -> ClashColors.StatusOrange
        proxy.delay >= 500 -> ClashColors.StatusRed
        else -> palette.textSecondary
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = selectable, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) palette.accent.copy(alpha = 0.12f) else palette.card,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.5.dp,
            color = if (isSelected) palette.accent else palette.cardBorder,
        ),
        shadowElevation = if (isSelected) 0.dp else 0.5.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (layout.isTabletLandscape) 16.dp else 14.dp,
                    vertical = if (layout.isTabletLandscape) 14.dp else 12.dp,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = proxy.title.ifBlank { proxy.name },
                    color = if (isSelected) palette.accent else palette.textPrimary,
                    fontSize = layout.sp(15f),
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "已选",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = proxy.subtitle.ifBlank { proxy.type },
                    color = palette.textSecondary,
                    fontSize = layout.sp(12f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (isTesting) {
                    LatencySpinningArc(color = palette.accent, size = 14.dp, strokeWidth = 1.8.dp)
                } else if (delayText.isNotEmpty()) {
                    Text(
                        text = delayText,
                        color = delayColor,
                        fontSize = layout.sp(12f),
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}
