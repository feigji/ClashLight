package com.github.kr328.clash.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.LocalClashPalette

enum class MainTab(val title: String, val icon: ImageVector) {
    Home("首页", Icons.Rounded.Home),
    Tools("工具", Icons.Rounded.Work),
    More("更多", Icons.Rounded.MoreHoriz),
}

@Composable
fun ClashCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalClashAdaptiveLayout.current.cardCornerRadius,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalClashPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "cardScale",
    )

    val cardModifier = modifier
        .fillMaxWidth()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }

    Surface(
        modifier = if (onClick != null) {
            cardModifier
                .clip(RoundedCornerShape(cornerRadius))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
        } else {
            cardModifier
        },
        shape = RoundedCornerShape(cornerRadius),
        color = palette.card,
        shadowElevation = 1.dp,
        border = BorderStroke(0.5.dp, palette.cardBorder),
    ) {
        Column(content = content)
    }
}

@Composable
fun ClashGroupedSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                color = palette.textSecondary,
                fontSize = layout.sp(13f),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = layout.rowHorizontalPadding, bottom = 8.dp),
            )
        }
        ClashCard(cornerRadius = layout.cardCornerRadius, content = content)
    }
}

@Composable
fun ClashIconBadge(
    icon: ImageVector,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = LocalClashAdaptiveLayout.current.iconBadgeSize,
    iconSize: Dp = LocalClashAdaptiveLayout.current.iconBadgeGlyphSize,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(9.dp))
            .background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun ClashGroupedRow(
    icon: ImageVector? = null,
    iconColor: Color = ClashColors.BadgeBlue,
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    showChevron: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bgColor by animateColorAsState(
        targetValue = if (pressed && onClick != null) Color(0x0A000000) else Color.Transparent,
        animationSpec = tween(100),
        label = "rowPressBg",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .defaultMinSize(minHeight = layout.rowMinHeight)
            .padding(
                horizontal = layout.rowHorizontalPadding,
                vertical = if (layout.isTabletLandscape) 14.dp else 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            ClashIconBadge(icon = icon, backgroundColor = iconColor)
            Spacer(modifier = Modifier.width(if (layout.isTabletLandscape) 14.dp else 12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = layout.sp(17f),
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = layout.sp(13f),
                    lineHeight = layout.sp(17.5f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingText,
                color = palette.textSecondary,
                fontSize = layout.sp(15f),
                maxLines = 1,
            )
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
        if (showChevron && onClick != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun ClashRowDivider(startIndent: Dp = Dp.Unspecified) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val resolvedStart = if (startIndent != Dp.Unspecified) {
        startIndent
    } else {
        layout.rowHorizontalPadding + layout.iconBadgeSize + (if (layout.isTabletLandscape) 14.dp else 12.dp)
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = resolvedStart, end = layout.rowHorizontalPadding),
        thickness = 0.5.dp,
        color = palette.divider,
    )
}

@Composable
fun FloatingCapsuleTabBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val tabs = MainTab.entries
    val capsuleWidth = if (layout.isTabletPortrait) 316.dp else 284.dp
    val capsuleHeight = if (layout.isTabletPortrait) 68.dp else 64.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = if (layout.isTabletPortrait) 16.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(capsuleWidth)
                .height(capsuleHeight),
            shape = CircleShape,
            color = palette.card.copy(alpha = 0.96f),
            shadowElevation = 10.dp,
            border = BorderStroke(0.5.dp, Color(0x18000000)),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
            ) {
                val tabWidth = maxWidth / tabs.size
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedTab.ordinal,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                    label = "tabIndicatorOffset",
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(palette.capsuleSelected),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    tabs.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) palette.accent else palette.textPrimary,
                            animationSpec = tween(180),
                            label = "tabContentColor",
                        )
                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelectTab(tab) },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = contentColor,
                                modifier = Modifier.size(23.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.title,
                                color = contentColor,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClashTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    maxContentWidth: Dp = LocalClashAdaptiveLayout.current.listMaxWidth,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.canvas)
            .statusBarsPadding(),
    ) {
        ClashAdaptiveContainer(maxWidth = maxContentWidth) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (layout.isTabletLandscape) 60.dp else 52.dp)
                    .padding(
                        start = if (onBack != null) (layout.horizontalPadding - 8.dp).coerceAtLeast(8.dp)
                        else layout.horizontalPadding,
                        end = (layout.horizontalPadding - 8.dp).coerceAtLeast(8.dp),
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                            contentDescription = "返回",
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = if (layout.isTabletLandscape && onBack == null) {
                        layout.sp(22f)
                    } else {
                        layout.sp(18f)
                    },
                    fontWeight = if (layout.isTabletLandscape && onBack == null) {
                        FontWeight.Bold
                    } else {
                        FontWeight.SemiBold
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

@Composable
fun LatencySpinningArc(
    color: Color = LocalClashPalette.current.accent,
    size: Dp = 18.dp,
    strokeWidth: Dp = 2.dp,
) {
    val transition = rememberInfiniteTransition(label = "latencySpin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
        ),
        label = "latencyAngle",
    )
    Canvas(modifier = Modifier.size(size)) {
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 260f,
            useCenter = false,
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun TrafficSparkline(
    uploadSamples: List<Long>,
    downloadSamples: List<Long>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        val count = maxOf(uploadSamples.size, downloadSamples.size, 2)
        val maxVal = maxOf(
            uploadSamples.maxOrNull() ?: 0L,
            downloadSamples.maxOrNull() ?: 0L,
            1024L,
        ).toFloat()

        // Subtle baseline
        drawLine(
            color = Color(0x18000000),
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 1f,
        )

        fun drawSeries(samples: List<Long>, strokeColor: Color) {
            if (samples.size < 2) return
            val stepX = size.width / (count - 1).coerceAtLeast(1)
            val offsetX = (count - samples.size) * stepX
            val linePath = Path()
            val fillPath = Path()

            samples.forEachIndexed { idx, value ->
                val x = offsetX + idx * stepX
                val ratio = (value.toFloat() / maxVal).coerceIn(0f, 1f)
                val y = size.height - 4.dp.toPx() - ratio * (size.height - 10.dp.toPx())
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == samples.lastIndex) {
                    fillPath.lineTo(x, size.height)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        strokeColor.copy(alpha = 0.22f),
                        strokeColor.copy(alpha = 0.02f),
                    ),
                ),
            )
            drawPath(
                path = linePath,
                color = strokeColor,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        drawSeries(downloadSamples, ClashColors.StatusBlue)
        drawSeries(uploadSamples, ClashColors.StatusGreen)
    }
}

@Composable
fun ClashFeedbackBanner(
    message: String?,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f),
        ) + fadeIn(tween(180)),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(160),
        ) + fadeOut(tween(160)),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 8.dp, start = 20.dp, end = 20.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = if (isError) ClashColors.StatusRed else Color(0xFF1C1C1E),
            shadowElevation = 6.dp,
        ) {
            Text(
                text = message.orEmpty(),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}
