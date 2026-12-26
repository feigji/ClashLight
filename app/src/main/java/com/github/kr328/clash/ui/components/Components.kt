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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.service.R as ServiceR
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette

enum class MainTab(val title: String, val icon: ImageVector) {
    Home("首页", Icons.Rounded.Home),
    Tools("工具", Icons.Rounded.Work),
    More("更多", Icons.Rounded.MoreHoriz),
}

/**
 * ProjectClash cat-in-circle brand glyph used in Home tab & iPad sidebar (clash.cat.circle.fill).
 */
@Composable
fun ClashCatCircleIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 23.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = ServiceR.drawable.ic_status_cat),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.68f),
        )
    }
}

/**
 * iOS-aligned primary & grouped card surface:
 * - Corner radius: 24dp (Home / Liquid Glass) or 26dp (grouped sections, ClashTheme.Radius.card)
 * - Soft diffused ambient shadow + ultra-subtle 0.5dp hairline (ClashCardSurface.swift:102)
 *   replacing harsh dark borders for an airy, non-plastic Apple aesthetic.
 */
@Composable
fun ClashCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalClashAdaptiveLayout.current.cardCornerRadius,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalClashPalette.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val borderStroke = remember(palette.cardBorder) { BorderStroke(0.5.dp, palette.cardBorder) }

    // Lightweight 1.5dp shadow avoids heavy 6dp full-width RenderNode blur redraws during scroll
    val shadowModifier = if (!palette.isDark) {
        Modifier.shadow(
            elevation = 1.5.dp,
            shape = shape,
            clip = false,
            ambientColor = Color(0x0E000000),
            spotColor = Color(0x0A000000),
        )
    } else {
        Modifier
    }

    val cardModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scaleState = animateFloatAsState(
            targetValue = if (pressed) 0.985f else 1f,
            animationSpec = IosMotion.compactControlSpring(),
            label = "cardScale",
        )
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .then(shadowModifier)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
    } else {
        modifier
            .fillMaxWidth()
            .then(shadowModifier)
    }

    Surface(
        modifier = cardModifier,
        shape = shape,
        color = palette.card,
        shadowElevation = 0.dp,
        border = borderStroke,
    ) {
        Column(content = content)
    }
}

@Composable
fun ClashGroupedSection(
    title: String? = null,
    trailingHeader: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank() || !trailingHeader.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 0.dp)
                    .padding(bottom = ClashMetrics.SpacingCompact),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title.orEmpty(),
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (!trailingHeader.isNullOrBlank()) {
                    Text(
                        text = trailingHeader,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
        ClashCard(cornerRadius = layout.groupedCardCornerRadius, content = content)
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                color = palette.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Matches iOS ClashIconWell (ClashIconWell.swift:7-36): 29pt size, 9pt continuous corner radius.
 */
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
            .clip(RoundedCornerShape(ClashMetrics.RadiusIcon))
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
    trailingColor: Color? = null,
    showChevron: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bgColor by animateColorAsState(
        targetValue = if (pressed && onClick != null) palette.selectedHighlight else Color.Transparent,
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
                vertical = if (layout.isTabletLandscape) 13.dp else 11.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            ClashIconBadge(icon = icon, backgroundColor = iconColor)
            Spacer(modifier = Modifier.width(ClashMetrics.SpacingRow))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 17.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingText,
                color = trailingColor ?: palette.textSecondary,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
                modifier = Modifier.size(19.dp),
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
        layout.rowHorizontalPadding + layout.iconBadgeSize + ClashMetrics.SpacingRow
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = resolvedStart, end = layout.rowHorizontalPadding),
        thickness = 0.5.dp,
        color = palette.divider,
    )
}

/**
 * iOS segmented control pill (ClashFullWidthSegmentedPicker / ProxyShareView).
 */
@Composable
fun ClashSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(CircleShape)
            .background(palette.raisedFill)
            .padding(3.dp),
    ) {
        val count = options.size.coerceAtLeast(1)
        val segWidth = maxWidth / count
        val indicatorOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex.coerceIn(0, count - 1),
            animationSpec = IosMotion.compactControlSpring(),
            label = "segmentedOffset",
        )
        Surface(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segWidth)
                .fillMaxHeight(),
            shape = CircleShape,
            color = palette.card,
            shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        ) {}
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelect(idx) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (selected) palette.textPrimary else palette.textSecondary,
                        fontSize = 13.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Floating iOS 26 Liquid Glass capsule bottom bar matching 1000005941_0_rrd5.png:
 * - Cat circle icon on Home tab, briefcase-in-circle on Tools, ellipsis-in-circle on More
 * - Smooth spring-animated capsule indicator
 */
@Composable
fun FloatingCapsuleTabBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val tabs = MainTab.entries
    val capsuleWidth = if (layout.isTabletPortrait) 308.dp else 276.dp
    val capsuleHeight = if (layout.isTabletPortrait) 64.dp else 62.dp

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
                .height(capsuleHeight)
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color(0x22000000),
                    spotColor = Color(0x1E000000),
                ),
            shape = CircleShape,
            color = palette.card.copy(alpha = if (palette.isDark) 0.94f else 0.94f),
            shadowElevation = 0.dp,
            border = BorderStroke(
                0.75.dp,
                if (palette.isDark) Color(0x26FFFFFF) else Color(0xB8FFFFFF),
            ),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
            ) {
                val tabWidth = maxWidth / tabs.size
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedTab.ordinal,
                    animationSpec = IosMotion.outboundBandSpring(),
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
                            animationSpec = tween(160),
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
                            when (tab) {
                                MainTab.Home -> ClashCatCircleIcon(
                                    tint = contentColor,
                                    size = 24.dp,
                                )
                                MainTab.Tools -> Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(contentColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.title,
                                        tint = if (palette.isDark && !isSelected) Color.Black else Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                MainTab.More -> Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(contentColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.title,
                                        tint = if (palette.isDark && !isSelected) Color.Black else Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.title,
                                color = contentColor,
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS circular floating top-bar icon button (matches iOS 26 circular back / close buttons).
 */
@Composable
fun IosCircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalClashPalette.current
    Surface(
        modifier = modifier
            .size(38.dp)
            .shadow(
                elevation = if (palette.isDark) 0.dp else 4.dp,
                shape = CircleShape,
                ambientColor = Color(0x14000000),
                spotColor = Color(0x10000000),
            )
            .clip(CircleShape)
            .iosPressScaleClickable(pressedScale = 0.90f, onClick = onClick),
        shape = CircleShape,
        color = palette.card,
        border = BorderStroke(0.5.dp, palette.cardBorder),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
fun ClashTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    centeredTitle: Boolean = onBack != null,
    maxContentWidth: Dp = LocalClashAdaptiveLayout.current.detailMaxWidth,
    isSheetClose: Boolean = false,
    showSheetGrabber: Boolean = false,
    headerDragModifier: Modifier = Modifier,
    titleTrailing: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val useCenteredOverlay = centeredTitle && titleTrailing == null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.canvas)
            .then(if (showSheetGrabber) Modifier else Modifier.statusBarsPadding())
            .then(headerDragModifier),
    ) {
        if (showSheetGrabber) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(palette.textTertiary.copy(alpha = 0.42f)),
                )
            }
        }
        ClashAdaptiveContainer(maxWidth = maxContentWidth) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (layout.isTabletLandscape) 60.dp else 54.dp)
                    .padding(horizontal = layout.horizontalPadding),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        IosCircleIconButton(onClick = onBack) {
                            if (isSheetClose) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "关闭",
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                                    contentDescription = "返回",
                                    tint = palette.textPrimary,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .offset(x = 2.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    if (!useCenteredOverlay) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = title,
                                color = palette.textPrimary,
                                fontSize = if (onBack == null) 22.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (titleTrailing != null) {
                                titleTrailing()
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = actions,
                    )
                }
                if (useCenteredOverlay) {
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 56.dp),
                    )
                }
            }
        }
    }
}

/**
 * Matches iOS ClashLatencySpinner (ClashLatencySlot.swift:83-117):
 * 60fps smooth 360deg rotation with 0.9s period, arc trim 0.12..0.84 (260deg).
 */
@Composable
fun LatencySpinningArc(
    color: Color = LocalClashPalette.current.textSecondary,
    size: Dp = 15.dp,
    strokeWidth: Dp = 1.8.dp,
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

/**
 * Matches iOS ClashRateSparkline (ClashHomeView.swift:1614, ClashRateSparkline.swift:9-60):
 * height = 34dp, strokeWidth = 1.5dp, area gradient 0.24 -> 0.02, blue download + green upload.
 *
 * Uses `drawWithCache` so Path / Brush / Stroke instances are cached across scroll frames and
 * rebuilt only when traffic samples or canvas size change.
 */
@Composable
fun TrafficSparkline(
    uploadSamples: List<Long>,
    downloadSamples: List<Long>,
    modifier: Modifier = Modifier,
) {
    val dividerColor = LocalClashPalette.current.divider
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .drawWithCache {
                val count = maxOf(uploadSamples.size, downloadSamples.size, 2)
                val maxVal = maxOf(
                    uploadSamples.maxOrNull() ?: 0L,
                    downloadSamples.maxOrNull() ?: 0L,
                    1024L,
                ).toFloat()

                val bottomPad = 2.dp.toPx()
                val verticalSpan = (size.height - 6.dp.toPx()).coerceAtLeast(1f)
                val baselineStroke = 0.75.dp.toPx()
                val lineStroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                val stepX = size.width / (count - 1).coerceAtLeast(1)

                fun buildSeriesPaths(samples: List<Long>): Pair<Path, Path>? {
                    if (samples.size < 2) return null
                    val offsetX = (count - samples.size) * stepX
                    val linePath = Path()
                    val fillPath = Path()
                    for (idx in samples.indices) {
                        val x = offsetX + idx * stepX
                        val ratio = (samples[idx].toFloat() / maxVal).coerceIn(0f, 1f)
                        val y = size.height - bottomPad - ratio * verticalSpan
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
                    return linePath to fillPath
                }

                val downloadPaths = buildSeriesPaths(downloadSamples)
                val uploadPaths = buildSeriesPaths(uploadSamples)
                val downloadFillBrush = Brush.verticalGradient(
                    colors = listOf(
                        ClashColors.StatusBlue.copy(alpha = 0.24f),
                        ClashColors.StatusBlue.copy(alpha = 0.02f),
                    ),
                )
                val uploadFillBrush = Brush.verticalGradient(
                    colors = listOf(
                        ClashColors.StatusGreen.copy(alpha = 0.24f),
                        ClashColors.StatusGreen.copy(alpha = 0.02f),
                    ),
                )
                val downloadStrokeColor = ClashColors.StatusBlue.copy(alpha = 0.9f)
                val uploadStrokeColor = ClashColors.StatusGreen.copy(alpha = 0.9f)

                onDrawBehind {
                    drawLine(
                        color = dividerColor,
                        start = Offset(0f, size.height - 1f),
                        end = Offset(size.width, size.height - 1f),
                        strokeWidth = baselineStroke,
                    )
                    if (downloadPaths != null) {
                        drawPath(path = downloadPaths.second, brush = downloadFillBrush)
                        drawPath(path = downloadPaths.first, color = downloadStrokeColor, style = lineStroke)
                    }
                    if (uploadPaths != null) {
                        drawPath(path = uploadPaths.second, brush = uploadFillBrush)
                        drawPath(path = uploadPaths.first, color = uploadStrokeColor, style = lineStroke)
                    }
                }
            },
    )
}

/**
 * Matches iOS ClashFeedbackCapsule (ClashFeedbackSceneHost.swift:617-635):
 * RoundedRectangle(18), spring(response=0.35, damping=0.85), shadow radius 12 y 4.
 */
@Composable
fun ClashFeedbackBanner(
    message: String?,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = IosMotion.TopSheetSlideSpring,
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
            modifier = Modifier.shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = Color(0x1F000000),
                spotColor = Color(0x1F000000),
            ),
            shape = RoundedCornerShape(18.dp),
            color = if (isError) ClashColors.StatusRed else if (palette.isDark) Color(0xFF2C2C2E) else Color(0xFF1C1C1E),
            border = BorderStroke(0.5.dp, Color(0x28FFFFFF)),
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

/**
 * iOS-style inset-grouped inline warning card used for IPv6 misconfiguration warnings and
 * corrupted override file notices.
 */
@Composable
fun ClashWarningBannerCard(
    title: String,
    message: String,
    accentColor: Color = ClashColors.StatusOrange,
    modifier: Modifier = Modifier,
) {
    val palette = LocalClashPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ClashMetrics.RadiusGroupedCard),
        color = accentColor.copy(alpha = if (palette.isDark) 0.16f else 0.11f),
        border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = message,
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.5.sp,
                )
            }
        }
    }
}
