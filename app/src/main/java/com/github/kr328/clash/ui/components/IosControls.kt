package com.github.kr328.clash.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.launch

/**
 * Ripple-free iOS row press highlight (subtle quaternary overlay on touch, zero Material ripple).
 */
@Composable
fun Modifier.iosRowClickable(
    enabled: Boolean = true,
    highlightColor: Color = LocalClashPalette.current.selectedHighlight,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bgColor by animateColorAsState(
        targetValue = if (pressed && enabled) highlightColor else Color.Transparent,
        animationSpec = tween(90),
        label = "iosRowPressBg",
    )
    return this
        .background(bgColor)
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
}

/**
 * Ripple-free iOS spring press-scale interaction for buttons, pills, and compact controls.
 */
@Composable
fun Modifier.iosPressScaleClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.93f,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = IosMotion.compactControlSpring(),
        label = "iosPressScale",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
}

/**
 * Authentic iOS UISwitch (51x31pt capsule track, 27pt circular white thumb, spring travel).
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalClashPalette.current
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> ClashColors.StatusGreen
            palette.isDark -> Color(0xFF39393D)
            else -> Color(0xFFE5E5EA)
        },
        animationSpec = tween(180),
        label = "iosSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = IosMotion.compactControlSpring(),
        label = "iosSwitchThumb",
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.45f))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .shadow(
                    elevation = 2.5.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x33000000),
                    spotColor = Color(0x28000000),
                )
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * Borderless iOS press-scale icon tap target (replaces Material IconButton ripple).
 */
@Composable
fun IosIconTapButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 36.dp,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.88f else 1f,
        animationSpec = IosMotion.compactControlSpring(),
        label = "iosIconBtnScale",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * iOS primary filled button (14dp rounded / capsule, spring press scale, zero Material ripple).
 */
@Composable
fun IosPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    containerColor: Color = LocalClashPalette.current.accent,
    contentColor: Color = Color.White,
    cornerRadius: Dp = 14.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !isLoading) 0.975f else 1f,
        animationSpec = IosMotion.compactControlSpring(),
        label = "iosPrimaryBtnScale",
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(containerColor)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            LatencySpinningArc(size = 17.dp, color = contentColor)
        } else {
            Text(
                text = text,
                color = contentColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/**
 * iOS borderless text input row inside a grouped ClashCard (zero Material outline/floating box).
 */
@Composable
fun IosBorderlessTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    monospace: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    showClearButton: Boolean = singleLine,
) {
    val palette = LocalClashPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = palette.textSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = if (singleLine) 24.dp else (minLines * 20).dp),
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = palette.textTertiary,
                        fontSize = if (monospace) 14.sp else 16.sp,
                        fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                        maxLines = maxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    maxLines = maxLines,
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = if (monospace) 14.sp else 16.sp,
                        fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                        lineHeight = 21.sp,
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (showClearButton && value.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(palette.textTertiary.copy(alpha = 0.35f))
                        .iosPressScaleClickable(pressedScale = 0.85f) { onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除",
                        tint = palette.card,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

/**
 * iOS inline key-value borderless input row (label left, right-aligned borderless text input).
 */
@Composable
fun IosInlineFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    monospace: Boolean = false,
) {
    val palette = LocalClashPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 16.sp,
            maxLines = 1,
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = palette.textTertiary,
                    fontSize = 15.5.sp,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 15.5.sp,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                    textAlign = TextAlign.End,
                ),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * iOS-style Modal Sheet with bottom spring slide-in, real interactive drag-to-dismiss grabber & header,
 * grouped canvas, and top Cancel / Title / Done bar.
 */
@Composable
fun IosModalSheet(
    title: String,
    onDismiss: () -> Unit,
    cancelText: String = "取消",
    confirmText: String? = null,
    confirmEnabled: Boolean = true,
    onConfirm: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalClashPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val revealProgress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 420.dp.toPx() }) }
    var isDismissing by remember { mutableStateOf(false) }

    val minDismissDragPx = with(density) { 110.dp.toPx() }
    val flingDismissVelocityPx = with(density) { 900.dp.toPx() }
    val maxUpwardOverdragPx = with(density) { 26.dp.toPx() }

    LaunchedEffect(Unit) {
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = IosMotion.sheetSpring(),
        )
    }

    fun requestDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            )
            onDismiss()
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (isDismissing) return@rememberDraggableState
        scope.launch {
            val current = dragOffsetPx.value
            val next = if (current + delta >= 0f) {
                current + delta
            } else {
                (current + delta * 0.22f).coerceAtLeast(-maxUpwardOverdragPx)
            }
            dragOffsetPx.snapTo(next)
        }
    }

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dragFraction = (dragOffsetPx.value / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 0.85f)
        val scrimAlpha = (0.42f * revealProgress.value * (1f - dragFraction)).coerceIn(0f, 0.42f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::requestDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .imePadding()
                    .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height.toFloat() }
                    .graphicsLayer {
                        val baseSlide = (1f - revealProgress.value) * sheetHeightPx
                        translationY = baseSlide + dragOffsetPx.value
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = palette.canvas,
                border = BorderStroke(0.5.dp, palette.cardBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    // Draggable iOS grabber + navigation bar handle region
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggable(
                                state = dragState,
                                orientation = Orientation.Vertical,
                                onDragStopped = { velocity ->
                                    if (isDismissing) return@draggable
                                    val threshold = minOf(sheetHeightPx * 0.28f, minDismissDragPx)
                                    if (dragOffsetPx.value > threshold || velocity > flingDismissVelocityPx) {
                                        isDismissing = true
                                        scope.launch {
                                            dragOffsetPx.animateTo(
                                                targetValue = sheetHeightPx,
                                                initialVelocity = velocity.coerceAtLeast(0f),
                                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                                            )
                                            onDismiss()
                                        }
                                    } else {
                                        scope.launch {
                                            dragOffsetPx.animateTo(
                                                targetValue = 0f,
                                                animationSpec = IosMotion.sheetSpring(),
                                            )
                                        }
                                    }
                                },
                            ),
                    ) {
                        // iOS grabber handle
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 38.dp, height = 5.dp)
                                    .clip(CircleShape)
                                    .background(palette.textTertiary.copy(alpha = 0.5f)),
                            )
                        }

                        // iOS sheet navigation bar: Cancel | Title | Done
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = cancelText,
                                color = palette.accent,
                                fontSize = 16.5.sp,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .clip(RoundedCornerShape(8.dp))
                                    .iosPressScaleClickable(pressedScale = 0.92f, onClick = ::requestDismiss)
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                            )

                            Text(
                                text = title,
                                color = palette.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 72.dp),
                            )

                            if (!confirmText.isNullOrBlank() && onConfirm != null) {
                                Text(
                                    text = confirmText,
                                    color = if (confirmEnabled) palette.accent else palette.textTertiary,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .clip(RoundedCornerShape(8.dp))
                                        .iosPressScaleClickable(
                                            enabled = confirmEnabled,
                                            pressedScale = 0.92f,
                                            onClick = onConfirm,
                                        )
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                        content = content,
                    )
                }
            }
        }
    }
}

/**
 * Authentic iOS UIAlertController (.alert):
 * - 282dp rounded-14dp card with 0.5dp hairlines
 * - Spring pop-in scale (1.08 -> 1.0) & fade
 * - Tapping the backdrop scrim DOES NOT dismiss (standard iOS alert behavior)
 */
@Composable
fun IosAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String = "取消",
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val scope = rememberCoroutineScope()
    val revealProgress = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = IosMotion.compactControlSpring(),
        )
    }

    fun requestDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
            )
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true,
        ),
    ) {
        val progress = revealProgress.value.coerceIn(0f, 1.2f)
        val alertScale = 1.08f - 0.08f * progress
        val contentAlpha = progress.coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f * contentAlpha)),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .width(282.dp)
                    .graphicsLayer {
                        scaleX = alertScale
                        scaleY = alertScale
                        alpha = contentAlpha
                    },
                shape = RoundedCornerShape(14.dp),
                color = palette.card,
                border = BorderStroke(0.5.dp, palette.cardBorder),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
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
                            lineHeight = 18.5.sp,
                            textAlign = TextAlign.Center,
                        )
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .iosRowClickable(onClick = ::requestDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cancelText,
                                color = palette.accent,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Normal,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .fillMaxHeight()
                                .background(palette.divider),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .iosRowClickable(onClick = onConfirm),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = confirmText,
                                color = if (isDestructive) ClashColors.StatusRed else palette.accent,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

data class IosActionItem(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Authentic iOS Action / Picker Sheet with bottom spring slide-in and vertical drag-to-dismiss.
 * Replaces Material DropdownMenu.
 */
@Composable
fun IosActionSheet(
    title: String? = null,
    items: List<IosActionItem>,
    onDismiss: () -> Unit,
    cancelText: String = "取消",
) {
    val palette = LocalClashPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val revealProgress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 280.dp.toPx() }) }
    var isDismissing by remember { mutableStateOf(false) }

    val minDismissDragPx = with(density) { 90.dp.toPx() }
    val flingDismissVelocityPx = with(density) { 850.dp.toPx() }
    val maxUpwardOverdragPx = with(density) { 20.dp.toPx() }

    LaunchedEffect(Unit) {
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = IosMotion.sheetSpring(),
        )
    }

    fun requestDismiss(afterDismiss: (() -> Unit)? = null) {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing),
            )
            onDismiss()
            afterDismiss?.invoke()
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (isDismissing) return@rememberDraggableState
        scope.launch {
            val current = dragOffsetPx.value
            val next = if (current + delta >= 0f) {
                current + delta
            } else {
                (current + delta * 0.22f).coerceAtLeast(-maxUpwardOverdragPx)
            }
            dragOffsetPx.snapTo(next)
        }
    }

    Dialog(
        onDismissRequest = { requestDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dragFraction = (dragOffsetPx.value / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 0.85f)
        val scrimAlpha = (0.42f * revealProgress.value * (1f - dragFraction)).coerceIn(0f, 0.42f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { requestDismiss() },
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height.toFloat() }
                    .graphicsLayer {
                        val baseSlide = (1f - revealProgress.value) * (sheetHeightPx + 40f)
                        translationY = baseSlide + dragOffsetPx.value
                    }
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            if (isDismissing) return@draggable
                            val threshold = minOf(sheetHeightPx * 0.28f, minDismissDragPx)
                            if (dragOffsetPx.value > threshold || velocity > flingDismissVelocityPx) {
                                isDismissing = true
                                scope.launch {
                                    dragOffsetPx.animateTo(
                                        targetValue = sheetHeightPx + 40f,
                                        initialVelocity = velocity.coerceAtLeast(0f),
                                        animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing),
                                    )
                                    onDismiss()
                                }
                            } else {
                                scope.launch {
                                    dragOffsetPx.animateTo(
                                        targetValue = 0f,
                                        animationSpec = IosMotion.sheetSpring(),
                                    )
                                }
                            }
                        },
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.card,
                    border = BorderStroke(0.5.dp, palette.cardBorder),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Subtle grabber pill indicating drag-to-dismiss
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = if (title.isNullOrBlank()) 4.dp else 0.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 34.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(palette.textTertiary.copy(alpha = 0.42f)),
                            )
                        }
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                        }
                        items.forEachIndexed { idx, item ->
                            val tint = when {
                                item.destructive -> ClashColors.StatusRed
                                item.selected -> palette.accent
                                else -> palette.textPrimary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .iosRowClickable {
                                        onDismiss()
                                        item.onClick()
                                    }
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (item.icon != null) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = if (item.destructive) ClashColors.StatusRed else palette.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = tint,
                                        fontSize = 16.5.sp,
                                        fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    if (!item.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            color = palette.textSecondary,
                                            fontSize = 12.5.sp,
                                        )
                                    }
                                }
                                if (item.selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            if (idx < items.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .iosRowClickable(onClick = { requestDismiss() }),
                    shape = RoundedCornerShape(16.dp),
                    color = palette.card,
                    border = BorderStroke(0.5.dp, palette.cardBorder),
                ) {
                    Text(
                        text = cancelText,
                        color = palette.accent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 15.dp),
                    )
                }
            }
        }
    }
}
