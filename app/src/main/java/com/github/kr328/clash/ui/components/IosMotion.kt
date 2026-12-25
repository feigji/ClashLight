package com.github.kr328.clash.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Exact iOS Clash-Client spring & timing constants converted from SwiftUI:
 * stiffness = (2 * PI / response)^2, dampingRatio = dampingFraction.
 */
object IosMotion {
    /** ClashHomeView.swift:2314 — .spring(response: 0.36, dampingFraction: 0.82) */
    fun <T> outboundBandSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 304.6f,
    )

    /** ClashHomeOutboundModePicker.swift:221 — .spring(response: 0.30, dampingFraction: 0.86) */
    fun <T> compactControlSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.86f,
        stiffness = 438.6f,
    )

    /** ClashFeedbackSceneHost.swift:380 — .spring(response: 0.35, dampingFraction: 0.85) */
    fun <T> sheetSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 322.3f,
    )

    /** iOS UIScrollView overscroll bounce-back spring (response ≈ 0.38s, damping = 0.86). */
    val OverscrollReboundSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 273.4f,
    )

    /** ClashProxiesView.swift:2823 — .easeInOut(duration: 0.20) */
    fun <T> groupFoldTween(): TweenSpec<T> = tween(
        durationMillis = 200,
        easing = FastOutSlowInEasing,
    )

    /** ClashHomeView.swift:1334 — .easeInOut(duration: 0.13) */
    fun <T> symbolCrossfadeTween(): TweenSpec<T> = tween(
        durationMillis = 130,
        easing = FastOutSlowInEasing,
    )

    /** Top-down banner slide spring (ClashFeedbackBanner, IntOffset, response ≈ 0.35s, damping = 0.86). */
    val TopSheetSlideSpring: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.86f,
        stiffness = 322.3f,
    )

    /**
     * Bottom-up page-sheet reveal & rebound spring for Configuration Center
     * (aligns with iOS UISheetPresentationController .page sheet: response ≈ 0.48s, dampingFraction = 0.88).
     * stiffness = (2 * PI / 0.48)^2 ≈ 171.3f.
     */
    val ProfileCenterSheetSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 171.3f,
    )

    /** Smooth deceleration tween when dismissing Configuration Center sheet downward (360ms iOS curve). */
    fun ProfileCenterDismissTween(): TweenSpec<Float> = tween(
        durationMillis = 360,
        easing = NavigationEasing,
    )

    /** iOS UINavigationController / SwiftUI NavigationStack push-pop deceleration curve (0.35s, zero overshoot). */
    val NavigationEasing: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    const val NavigationDurationMs: Int = 350
    const val NavigationParallaxDimAlpha: Float = 0.85f
    const val TabCrossfadeDurationMs: Int = 120
    const val TopLevelCrossfadeDurationMs: Int = 150

    /** Unified iOS NavigationStack push/pop curve (350ms, CubicBezier(0.32, 0.72, 0, 1)). */
    fun <T> navigationPushTween(): TweenSpec<T> = tween(
        durationMillis = NavigationDurationMs,
        easing = NavigationEasing,
    )

    /** Subtle fast crossfade for top-level tab switching (iOS TabView switches nearly instantaneously). */
    fun <T> tabCrossfadeTween(): TweenSpec<T> = tween(
        durationMillis = TabCrossfadeDurationMs,
        easing = FastOutSlowInEasing,
    )

    /** Crisp short crossfade for top-level sidebar destination switching (no horizontal push/parallax). */
    fun <T> topLevelCrossfadeTween(): TweenSpec<T> = tween(
        durationMillis = TopLevelCrossfadeDurationMs,
        easing = FastOutSlowInEasing,
    )
}

/**
 * Apple UIScrollView rubber-band resistance curve:
 * d(x) = (1 - 1 / (x * 0.55 / dim + 1)) * dim
 */
private fun iosRubberBand(rawOffset: Float, dimension: Float): Float {
    if (rawOffset == 0f || dimension <= 0f) return 0f
    val c = 0.55f
    val absX = abs(rawOffset)
    val result = (1f - 1f / ((absX * c / dimension) + 1f)) * dimension
    return result * sign(rawOffset)
}

private class OverscrollStateHolder {
    /** Read ONLY inside graphicsLayer (draw/layer phase) — never triggers recomposition or relayout. */
    val rawOverscroll = mutableFloatStateOf(0f)

    /** Plain non-snapshot field so onSizeChanged never triggers recomposition. */
    var viewportHeight: Float = 1600f

    var reboundJob: Job? = null
}

/**
 * Custom iOS-style vertical overscroll bounce (rubber-band pull at top & bottom bounds +
 * velocity-aware edge impact + spring rebound).
 *
 * Performance-critical design:
 * - Zero coroutine launches during active touch drag (synchronous float update)
 * - Displacement is read strictly inside `graphicsLayer` (GPU layer translation only, 0 recompositions)
 */
@Composable
fun Modifier.iosOverscrollBounce(
    maxVisualBouncePx: Float = 420f,
): Modifier {
    val scope = rememberCoroutineScope()
    val holder = remember { OverscrollStateHolder() }

    val connection = remember(holder, maxVisualBouncePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val current = holder.rawOverscroll.floatValue
                if (current == 0f) return Offset.Zero
                val deltaY = available.y
                if ((current > 0f && deltaY < 0f) || (current < 0f && deltaY > 0f)) {
                    holder.reboundJob?.cancel()
                    holder.reboundJob = null
                    val next = if (current > 0f) {
                        (current + deltaY).coerceAtLeast(0f)
                    } else {
                        (current + deltaY).coerceAtMost(0f)
                    }
                    holder.rawOverscroll.floatValue = next
                    return Offset(0f, next - current)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val remainingY = available.y
                if (abs(remainingY) < 0.1f) return Offset.Zero
                holder.reboundJob?.cancel()
                holder.reboundJob = null
                val limit = maxVisualBouncePx * 3f
                holder.rawOverscroll.floatValue = (holder.rawOverscroll.floatValue + remainingY).coerceIn(-limit, limit)
                return Offset(0f, remainingY)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val start = holder.rawOverscroll.floatValue
                if (abs(start) > 0.5f) {
                    holder.reboundJob?.cancel()
                    holder.reboundJob = scope.launch {
                        animate(
                            initialValue = start,
                            targetValue = 0f,
                            initialVelocity = available.y * 0.25f,
                            animationSpec = IosMotion.OverscrollReboundSpring,
                        ) { value, _ ->
                            holder.rawOverscroll.floatValue = value
                        }
                        holder.rawOverscroll.floatValue = 0f
                    }
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val residualY = available.y
                val start = holder.rawOverscroll.floatValue
                if (abs(start) > 0.5f) {
                    holder.reboundJob?.cancel()
                    holder.reboundJob = scope.launch {
                        animate(
                            initialValue = start,
                            targetValue = 0f,
                            animationSpec = IosMotion.OverscrollReboundSpring,
                        ) { value, _ ->
                            holder.rawOverscroll.floatValue = value
                        }
                        holder.rawOverscroll.floatValue = 0f
                    }
                } else if (abs(residualY) > 350f) {
                    val impulse = (residualY * 0.055f).coerceIn(-160f, 160f)
                    holder.reboundJob?.cancel()
                    holder.reboundJob = scope.launch {
                        animate(
                            initialValue = 0f,
                            targetValue = impulse,
                            animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing),
                        ) { value, _ ->
                            holder.rawOverscroll.floatValue = value
                        }
                        animate(
                            initialValue = holder.rawOverscroll.floatValue,
                            targetValue = 0f,
                            animationSpec = IosMotion.OverscrollReboundSpring,
                        ) { value, _ ->
                            holder.rawOverscroll.floatValue = value
                        }
                        holder.rawOverscroll.floatValue = 0f
                    }
                }
                return available
            }
        }
    }

    return this
        .onSizeChanged { if (it.height > 0) holder.viewportHeight = it.height.toFloat() }
        .nestedScroll(connection)
        .graphicsLayer {
            val raw = holder.rawOverscroll.floatValue
            translationY = if (raw == 0f) {
                0f
            } else {
                iosRubberBand(raw, holder.viewportHeight * 0.72f)
                    .coerceIn(-maxVisualBouncePx, maxVisualBouncePx)
            }
        }
}

/**
 * Scrollable Column with Android stretch-overscroll replaced by iOS rubber-band bounce.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IosBounceColumn(
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .iosOverscrollBounce(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                verticalArrangement = verticalArrangement,
                horizontalAlignment = horizontalAlignment,
                content = content,
            )
        }
    }
}

/**
 * LazyColumn with Android stretch-overscroll replaced by iOS rubber-band bounce.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IosBounceLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    content: LazyListScope.() -> Unit,
) {
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .iosOverscrollBounce(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = state,
                contentPadding = contentPadding,
                verticalArrangement = verticalArrangement,
                horizontalAlignment = horizontalAlignment,
                flingBehavior = flingBehavior,
                content = content,
            )
        }
    }
}
