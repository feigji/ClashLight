package com.github.kr328.clash.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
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

    /** Top-down sheet slide spring for Configuration Center (IntOffset). */
    val TopSheetSlideSpring: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.86f,
        stiffness = 322.3f,
    )

    /** Navigation push/pop slide spring aligned with iOS UINavigationController (≈0.35s). */
    val NavigationPushSpring: SpringSpec<IntOffset> = spring(
        dampingRatio = 0.92f,
        stiffness = 360f,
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

/**
 * Custom iOS-style vertical overscroll bounce (rubber-band pull at top & bottom bounds +
 * velocity-aware edge impact + spring rebound). Applied across all primary lists & screens.
 */
fun Modifier.iosOverscrollBounce(
    maxVisualBouncePx: Float = 420f,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val rawOverscroll = remember { Animatable(0f) }
    var viewportHeight by remember { mutableFloatStateOf(1600f) }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val current = rawOverscroll.value
                if (current == 0f) return Offset.Zero
                // If user reverses drag direction while overscrolled, pull back toward 0 first
                val deltaY = available.y
                if ((current > 0f && deltaY < 0f) || (current < 0f && deltaY > 0f)) {
                    val next = if (current > 0f) {
                        (current + deltaY).coerceAtLeast(0f)
                    } else {
                        (current + deltaY).coerceAtMost(0f)
                    }
                    val consumedY = next - current
                    scope.launch { rawOverscroll.snapTo(next) }
                    return Offset(0f, consumedY)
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
                val next = (rawOverscroll.value + remainingY).coerceIn(-maxVisualBouncePx * 3f, maxVisualBouncePx * 3f)
                scope.launch { rawOverscroll.snapTo(next) }
                return Offset(0f, remainingY)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (abs(rawOverscroll.value) > 0.5f) {
                    scope.launch {
                        rawOverscroll.animateTo(
                            targetValue = 0f,
                            initialVelocity = available.y * 0.25f,
                            animationSpec = IosMotion.OverscrollReboundSpring,
                        )
                    }
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val residualY = available.y
                if (abs(rawOverscroll.value) > 0.5f) {
                    scope.launch {
                        rawOverscroll.animateTo(
                            targetValue = 0f,
                            animationSpec = IosMotion.OverscrollReboundSpring,
                        )
                    }
                } else if (abs(residualY) > 350f) {
                    // Subtle iOS edge-hit bounce when flinging smoothly into the top or bottom limit
                    val impulse = (residualY * 0.055f).coerceIn(-160f, 160f)
                    scope.launch {
                        rawOverscroll.animateTo(
                            targetValue = impulse,
                            animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing),
                        )
                        rawOverscroll.animateTo(
                            targetValue = 0f,
                            animationSpec = IosMotion.OverscrollReboundSpring,
                        )
                    }
                }
                return available
            }
        }
    }

    this
        .onSizeChanged { if (it.height > 0) viewportHeight = it.height.toFloat() }
        .nestedScroll(connection)
        .graphicsLayer {
            val visual = iosRubberBand(rawOverscroll.value, viewportHeight * 0.72f)
                .coerceIn(-maxVisualBouncePx, maxVisualBouncePx)
            translationY = visual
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
