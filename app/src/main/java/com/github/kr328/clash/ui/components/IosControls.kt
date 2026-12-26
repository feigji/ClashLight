package com.github.kr328.clash.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.launch
import java.util.UUID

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
 * Shared iOS grouped toggle row (title, optional subtitle, trailing IosSwitch).
 */
@Composable
fun IosToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalClashPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosRowClickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.textPrimary, fontSize = 16.5.sp)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, color = palette.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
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
 * Content-pane-scoped sheet host controller.
 * Keeps all bottom sheets inside the main content pane (never overlapping tablet landscape sidebar)
 * and guarantees reliable WindowInsets (status bar, gesture navigation bar, IME) without Android Dialog windows.
 */
internal class IosSheetEntry(
    val id: String,
    initialRender: @Composable () -> Unit,
) {
    var render by mutableStateOf(initialRender)
}

@Stable
class IosSheetOverlayController {
    internal val entries = mutableStateListOf<IosSheetEntry>()

    internal fun upsert(id: String, render: @Composable () -> Unit) {
        val existing = entries.firstOrNull { it.id == id }
        if (existing != null) {
            existing.render = render
        } else {
            entries.add(IosSheetEntry(id, render))
        }
    }

    internal fun remove(id: String) {
        entries.removeAll { it.id == id }
    }

    internal fun hasOtherSheets(id: String): Boolean = entries.any { it.id != id }

    internal fun isTopSheet(id: String): Boolean = entries.lastOrNull()?.id == id
}

val LocalIosSheetController = compositionLocalOf<IosSheetOverlayController?> { null }

/**
 * Animated dismiss trigger provided to content rendered inside [IosModalSheet].
 * Invoking it plays the 360ms [IosMotion.ProfileCenterDismissTween] exit animation,
 * then runs `onDismiss`, and finally invokes the optional `afterDismiss` callback.
 * Repeated calls while dismissing are ignored.
 */
val LocalIosSheetDismiss = compositionLocalOf<(((() -> Unit)?) -> Unit)?> { null }

/**
 * Renders all registered full-width Apple bottom sheets strictly within the main content area.
 */
@Composable
fun IosSheetOverlayHost(
    controller: IosSheetOverlayController,
    modifier: Modifier = Modifier,
) {
    if (controller.entries.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        controller.entries.forEach { entry ->
            key(entry.id) {
                entry.render()
            }
        }
    }
}

/**
 * Unified Apple-style full-width bottom sheet matching Configuration Center:
 * - Full width of the content pane (never covers tablet landscape sidebar)
 * - Same spring curve (ProfileCenterSheetSpring) & smooth dismiss curve (ProfileCenterDismissTween)
 * - Synced draw-phase scrim, rounded top corners (28dp), grabber handle, interactive drag-to-dismiss
 * - Reliable status-bar max ceiling, IME padding, gesture navigation bar padding, and scrollable body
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
    val controller = LocalIosSheetController.current
    val sheetId = remember { UUID.randomUUID().toString() }

    val latestTitle by rememberUpdatedState(title)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestCancelText by rememberUpdatedState(cancelText)
    val latestConfirmText by rememberUpdatedState(confirmText)
    val latestConfirmEnabled by rememberUpdatedState(confirmEnabled)
    val latestOnConfirm by rememberUpdatedState(onConfirm)
    val latestContent by rememberUpdatedState(content)

    val renderSheet: @Composable () -> Unit = remember {
        {
            IosSheetSurfaceContent(
                sheetId = sheetId,
                controller = controller,
                title = latestTitle,
                cancelText = latestCancelText,
                confirmText = latestConfirmText,
                confirmEnabled = latestConfirmEnabled,
                onDismiss = { latestOnDismiss() },
                onConfirm = latestOnConfirm,
                content = latestContent,
            )
        }
    }

    if (controller != null) {
        DisposableEffect(controller, sheetId) {
            controller.upsert(sheetId, renderSheet)
            onDispose { controller.remove(sheetId) }
        }
    } else {
        renderSheet()
    }
}

@Composable
private fun IosSheetSurfaceContent(
    sheetId: String,
    controller: IosSheetOverlayController?,
    title: String,
    cancelText: String,
    confirmText: String?,
    confirmEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalClashPalette.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val revealProgress = remember { Animatable(0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 420.dp.toPx() }) }
    var isDismissing by remember { mutableStateOf(false) }

    val minDismissDragPx = with(density) { 110.dp.toPx() }
    val flingDismissVelocityPx = with(density) { 900.dp.toPx() }
    val maxUpwardOverdragPx = with(density) { 20.dp.toPx() }

    val imeInsets = WindowInsets.ime
    val isImeVisible by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    val latestIsImeVisible by rememberUpdatedState(isImeVisible)

    val hideKeyboard: () -> Unit = remember(focusManager, keyboardController) {
        {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    // Hide keyboard on dispose only when no other sheet remains in the stack
    // so closing an upper stacked sheet never clears focus on the sheet underneath.
    DisposableEffect(controller, sheetId) {
        onDispose {
            val shouldHide = controller == null || !controller.hasOtherSheets(sheetId)
            if (shouldHide) {
                hideKeyboard()
            }
        }
    }

    LaunchedEffect(Unit) {
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = IosMotion.ProfileCenterSheetSpring,
        )
    }

    val latestOnDismiss by rememberUpdatedState(onDismiss)

    val requestDismiss: ((() -> Unit)?) -> Unit = remember(controller, sheetId) {
        { afterDismiss ->
            if (!isDismissing) {
                isDismissing = true
                if (controller == null || !controller.hasOtherSheets(sheetId) || latestIsImeVisible) {
                    hideKeyboard()
                }
                scope.launch {
                    revealProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = IosMotion.ProfileCenterDismissTween(),
                    )
                    latestOnDismiss()
                    afterDismiss?.invoke()
                }
            }
        }
    }

    // Keep consuming back during the 360ms dismiss animation: requestDismiss
    // is already guarded by isDismissing, and disabling here would let the
    // back press fall through and close the sheet/page underneath.
    BackHandler(enabled = true) {
        requestDismiss(null)
    }

    val dragState = rememberDraggableState { delta ->
        if (isDismissing) return@rememberDraggableState
        scope.launch {
            val current = dragOffsetPx.value
            val next = if (current + delta >= 0f) {
                current + delta
            } else {
                (current + delta * 0.18f).coerceAtLeast(-maxUpwardOverdragPx)
            }
            dragOffsetPx.snapTo(next)
        }
    }

    val headerDragModifier = Modifier.draggable(
        state = dragState,
        orientation = Orientation.Vertical,
        onDragStopped = { velocity ->
            if (isDismissing) return@draggable
            val threshold = minOf(sheetHeightPx * 0.24f, minDismissDragPx)
            if (dragOffsetPx.value > threshold || velocity > flingDismissVelocityPx) {
                isDismissing = true
                if (controller == null || !controller.hasOtherSheets(sheetId) || latestIsImeVisible) {
                    hideKeyboard()
                }
                scope.launch {
                    dragOffsetPx.animateTo(
                        targetValue = sheetHeightPx,
                        initialVelocity = velocity.coerceAtLeast(0f),
                        animationSpec = IosMotion.ProfileCenterDismissTween(),
                    )
                    latestOnDismiss()
                }
            } else {
                scope.launch {
                    dragOffsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = IosMotion.ProfileCenterSheetSpring,
                    )
                }
            }
        },
    )

    val safeAreaInsets = WindowInsets.navigationBars
        .union(WindowInsets.mandatorySystemGestures)
        .union(WindowInsets.displayCutout)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val dragFraction = (dragOffsetPx.value / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val alpha = (0.42f * revealProgress.value * (1f - dragFraction)).coerceIn(0f, 0.42f)
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (latestIsImeVisible) {
                        hideKeyboard()
                    } else {
                        requestDismiss(null)
                    }
                },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 24.dp)
                .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height.toFloat() }
                .graphicsLayer {
                    val baseSlide = (1f - revealProgress.value) * sheetHeightPx
                    translationY = (baseSlide + dragOffsetPx.value).coerceAtLeast(-maxUpwardOverdragPx)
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
                    .windowInsetsPadding(
                        safeAreaInsets
                            .only(WindowInsetsSides.Horizontal)
                            .union(
                                safeAreaInsets
                                    .exclude(WindowInsets.ime)
                                    .only(WindowInsetsSides.Bottom),
                            ),
                    ),
            ) {
                // Draggable grabber + Apple sheet navigation header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(headerDragModifier),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 5.dp)
                                .clip(CircleShape)
                                .background(palette.textTertiary.copy(alpha = 0.45f)),
                        )
                    }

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
                                .iosPressScaleClickable(pressedScale = 0.92f) { requestDismiss(null) }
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
                                        enabled = confirmEnabled && !isDismissing,
                                        pressedScale = 0.92f,
                                        onClick = onConfirm,
                                    )
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = palette.divider)

                CompositionLocalProvider(
                    LocalIosSheetDismiss provides requestDismiss,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                        content = content,
                    )
                }
            }
        }
    }
}

data class IosOptionItem(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Unified full-width Apple-style picker / option sheet.
 */
@Composable
fun IosOptionSheet(
    title: String,
    items: List<IosOptionItem>,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    cancelText: String = "取消",
) {
    val palette = LocalClashPalette.current
    IosModalSheet(
        title = title,
        cancelText = cancelText,
        onDismiss = onDismiss,
    ) {
        val dismissSheet = LocalIosSheetDismiss.current
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
            items.forEachIndexed { idx, item ->
                val tint = when {
                    item.destructive -> ClashColors.StatusRed
                    item.selected -> palette.accent
                    else -> palette.textPrimary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .iosRowClickable {
                            if (dismissSheet != null) {
                                dismissSheet { item.onClick() }
                            } else {
                                onDismiss()
                                item.onClick()
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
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
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.subtitle,
                                color = palette.textSecondary,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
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

/**
 * Unified full-width Apple-style confirmation sheet (replaces centered dialogs so every modal uses
 * the same bottom-up sheet language across the entire app).
 */
@Composable
fun IosConfirmSheet(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String = "取消",
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalClashPalette.current
    IosModalSheet(
        title = title,
        cancelText = cancelText,
        onDismiss = onDismiss,
    ) {
        val dismissSheet = LocalIosSheetDismiss.current
        ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
            Text(
                text = message,
                color = palette.textSecondary,
                fontSize = 14.5.sp,
                lineHeight = 20.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
        IosPrimaryButton(
            text = confirmText,
            containerColor = if (isDestructive) ClashColors.StatusRed else palette.accent,
            onClick = {
                if (dismissSheet != null) {
                    dismissSheet { onConfirm() }
                } else {
                    onDismiss()
                    onConfirm()
                }
            },
        )
    }
}
