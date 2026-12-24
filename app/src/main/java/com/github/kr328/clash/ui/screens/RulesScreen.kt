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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashUiState
import com.github.kr328.clash.ui.theme.LocalClashPalette

@Composable
fun RulesScreen(
    state: ClashUiState,
    listState: LazyListState = rememberLazyListState(),
    onBack: (() -> Unit)?,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val summary = state.rulesSummary
    var query by rememberSaveable { mutableStateOf("") }
    var selectedTarget by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredRules = remember(summary.rules, query, selectedTarget) {
        summary.rules.filter { rule ->
            val matchesTarget = selectedTarget == null || rule.target == selectedTarget
            val matchesQuery = query.isBlank() ||
                rule.raw.contains(query, ignoreCase = true) ||
                rule.type.contains(query, ignoreCase = true) ||
                rule.payload.contains(query, ignoreCase = true) ||
                rule.target.contains(query, ignoreCase = true)
            matchesTarget && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(title = "规则", onBack = onBack)

        ClashAdaptiveContainer(
            maxWidth = layout.listMaxWidth,
            modifier = Modifier.weight(1f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = palette.accent.copy(alpha = 0.1f),
                ) {
                    Text(
                        text = "阶段 1 展示当前激活配置解析的静态规则（共 ${summary.rules.size} 条，规则集 ${summary.ruleProviderCount} 组）；阶段 2 将通过薄桥接接入内核实时规则与命中计数。",
                        color = palette.textPrimary,
                        fontSize = layout.sp(13f),
                        lineHeight = layout.sp(18f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜索域名、规则类型或目标策略…", fontSize = layout.sp(14f), color = palette.textSecondary) },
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
                        .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
                )

                if (summary.topTargets.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = layout.horizontalPadding, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipPill(
                            label = "全部 (${summary.rules.size})",
                            selected = selectedTarget == null,
                            onClick = { selectedTarget = null },
                        )
                        summary.topTargets.forEach { (target, count) ->
                            FilterChipPill(
                                label = "$target ($count)",
                                selected = selectedTarget == target,
                                onClick = { selectedTarget = if (selectedTarget == target) null else target },
                            )
                        }
                    }
                }

                if (filteredRules.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (summary.rules.isEmpty()) "当前配置未解析到静态规则列表" else "无匹配规则",
                            color = palette.textSecondary,
                            fontSize = layout.sp(15f),
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = layout.horizontalPadding,
                            end = layout.horizontalPadding,
                            top = 8.dp,
                            bottom = 28.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (layout.isTabletLandscape) 10.dp else 8.dp),
                    ) {
                        itemsIndexed(filteredRules, key = { idx, r -> "$idx:${r.raw}" }) { _, rule ->
                            ClashCard(cornerRadius = 18.dp) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = palette.accent.copy(alpha = 0.12f),
                                        ) {
                                            Text(
                                                text = rule.type,
                                                color = palette.accent,
                                                fontSize = layout.sp(11f),
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = rule.target,
                                            color = palette.textSecondary,
                                            fontSize = layout.sp(13f),
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (rule.payload.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = rule.payload,
                                            color = palette.textPrimary,
                                            fontSize = layout.sp(15f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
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

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalClashPalette.current
    Surface(
        shape = CircleShape,
        color = if (selected) palette.accent else palette.card,
        border = if (selected) null else BorderStroke(0.5.dp, palette.cardBorder),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
