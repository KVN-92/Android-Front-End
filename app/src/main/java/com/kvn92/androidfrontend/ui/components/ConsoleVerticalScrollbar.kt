package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Translucent, touch-draggable vertical scrollbar for any [LazyListState].
 * Auto-hides when all content fits in the viewport. At rest it renders as a thin
 * translucent 4dp pill; on touch drag it widens to 8dp and glows in [accentColor]
 * while scrubbing the list 1:1.
 */
@Composable
fun ConsoleLazyColumnScrollbar(
    state: LazyListState,
    accentColor: Color,
    modifier: Modifier = Modifier,
    topPadding: Dp = 6.dp,
    bottomPadding: Dp = 6.dp
) {
    val metrics by remember(state) {
        derivedStateOf {
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val visibleItems = layoutInfo.visibleItemsInfo
            val canScroll = state.canScrollForward || state.canScrollBackward
            if (totalItems == 0 || visibleItems.isEmpty() || !canScroll) {
                ScrollbarMetrics(visible = false, thumbFraction = 1f, progress = 0f)
            } else {
                val avgItemSize = visibleItems
                    .map { it.size }
                    .average()
                    .toFloat()
                    .coerceAtLeast(1f)
                val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                    .toFloat()
                    .coerceAtLeast(1f)
                val totalContentPx = (totalItems * avgItemSize +
                    layoutInfo.beforeContentPadding +
                    layoutInfo.afterContentPadding).coerceAtLeast(viewportHeight + 1f)
                val maxScrollPx = (totalContentPx - viewportHeight).coerceAtLeast(1f)
                val currentScrollPx = (state.firstVisibleItemIndex * avgItemSize +
                    state.firstVisibleItemScrollOffset).coerceIn(0f, maxScrollPx)
                val thumbFraction = (viewportHeight / totalContentPx).coerceIn(0.10f, 0.88f)
                val progress = when {
                    !state.canScrollBackward -> 0f
                    !state.canScrollForward -> 1f
                    else -> (currentScrollPx / maxScrollPx).coerceIn(0f, 1f)
                }
                ScrollbarMetrics(
                    visible = true,
                    thumbFraction = thumbFraction,
                    progress = progress
                )
            }
        }
    }

    if (!metrics.visible) return

    val scope = rememberCoroutineScope()
    ConsoleScrollbarTrack(
        thumbFraction = metrics.thumbFraction,
        progress = metrics.progress,
        accentColor = accentColor,
        onScrubToFraction = { fraction ->
            val clamped = fraction.coerceIn(0f, 1f)
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems <= 0) return@ConsoleScrollbarTrack
            val visibleItems = layoutInfo.visibleItemsInfo
            val avgItemSize = visibleItems.map { it.size }.average().toFloat().coerceAtLeast(1f)
            val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset)
                .toFloat()
                .coerceAtLeast(1f)
            val totalContentPx = (totalItems * avgItemSize +
                layoutInfo.beforeContentPadding +
                layoutInfo.afterContentPadding).coerceAtLeast(viewportHeight)
            val maxScrollPx = (totalContentPx - viewportHeight).coerceAtLeast(0f)
            val targetPx = clamped * maxScrollPx
            val targetIndex = (targetPx / avgItemSize).toInt().coerceIn(0, totalItems - 1)
            val targetOffset = (targetPx - targetIndex * avgItemSize).roundToInt().coerceAtLeast(0)
            scope.launch {
                if (clamped >= 0.995f) {
                    state.scrollToItem(totalItems - 1, Int.MAX_VALUE / 4)
                } else if (clamped <= 0.005f) {
                    state.scrollToItem(0, 0)
                } else {
                    state.scrollToItem(targetIndex, targetOffset)
                }
            }
        },
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        modifier = modifier
    )
}

/**
 * Translucent, touch-draggable vertical scrollbar for any [ScrollState] (`verticalScroll`).
 */
@Composable
fun ConsoleScrollStateScrollbar(
    state: ScrollState,
    accentColor: Color,
    modifier: Modifier = Modifier,
    topPadding: Dp = 6.dp,
    bottomPadding: Dp = 6.dp
) {
    val metrics by remember(state) {
        derivedStateOf {
            val maxVal = state.maxValue
            if (maxVal <= 0) {
                ScrollbarMetrics(visible = false, thumbFraction = 1f, progress = 0f)
            } else {
                val viewport = state.viewportSize.coerceAtLeast(1).toFloat()
                val total = viewport + maxVal.toFloat()
                val thumbFraction = (viewport / total).coerceIn(0.10f, 0.88f)
                val progress = (state.value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                ScrollbarMetrics(
                    visible = true,
                    thumbFraction = thumbFraction,
                    progress = progress
                )
            }
        }
    }

    if (!metrics.visible) return

    val scope = rememberCoroutineScope()
    ConsoleScrollbarTrack(
        thumbFraction = metrics.thumbFraction,
        progress = metrics.progress,
        accentColor = accentColor,
        onScrubToFraction = { fraction ->
            val maxVal = state.maxValue
            if (maxVal > 0) {
                val target = (fraction.coerceIn(0f, 1f) * maxVal).roundToInt()
                scope.launch { state.scrollTo(target) }
            }
        },
        topPadding = topPadding,
        bottomPadding = bottomPadding,
        modifier = modifier
    )
}

private data class ScrollbarMetrics(
    val visible: Boolean,
    val thumbFraction: Float,
    val progress: Float
)

@Composable
private fun ConsoleScrollbarTrack(
    thumbFraction: Float,
    progress: Float,
    accentColor: Color,
    onScrubToFraction: (Float) -> Unit,
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val animMs = if (reduceMotion) 0 else 150
    var isDragging by remember { mutableStateOf(false) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 4.dp,
        animationSpec = tween(durationMillis = animMs, easing = FastOutSlowInEasing),
        label = "scrollbarThumbWidth"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDragging) accentColor.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.28f),
        animationSpec = tween(durationMillis = animMs, easing = FastOutSlowInEasing),
        label = "scrollbarThumbColor"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.32f else 0f,
        animationSpec = tween(durationMillis = animMs, easing = FastOutSlowInEasing),
        label = "scrollbarGlowAlpha"
    )
    val trackAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.16f else 0.06f,
        animationSpec = tween(durationMillis = animMs, easing = FastOutSlowInEasing),
        label = "scrollbarTrackAlpha"
    )

    fun mapYToFraction(yPx: Float): Float {
        if (trackHeightPx <= 1f) return 0f
        val thumbHeightPx = (trackHeightPx * thumbFraction).coerceAtLeast(24f)
        val travelPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        return ((yPx - thumbHeightPx * 0.5f) / travelPx).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .width(28.dp)
            .fillMaxHeight()
            .padding(top = topPadding, bottom = bottomPadding)
            .onSizeChanged { trackHeightPx = it.height.toFloat() }
            .pointerInput(thumbFraction, trackHeightPx) {
                detectTapGestures(
                    onPress = { offset ->
                        isDragging = true
                        onScrubToFraction(mapYToFraction(offset.y))
                        try {
                            awaitRelease()
                        } finally {
                            isDragging = false
                        }
                    }
                )
            }
            .pointerInput(thumbFraction, trackHeightPx) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onScrubToFraction(mapYToFraction(offset.y))
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        onScrubToFraction(mapYToFraction(change.position.y))
                    }
                )
            }
            .testTag("console_vertical_scrollbar")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rightInsetPx = 4.dp.toPx()
            val widthPx = thumbWidth.toPx()
            val trackWidthPx = 2.dp.toPx()
            val centerX = size.width - rightInsetPx - widthPx * 0.5f

            // Subtle translucent background track rail
            drawRoundRect(
                color = if (isDragging) accentColor.copy(alpha = trackAlpha) else Color.White.copy(alpha = trackAlpha),
                topLeft = Offset(centerX - trackWidthPx * 0.5f, 0f),
                size = Size(trackWidthPx, size.height),
                cornerRadius = CornerRadius(trackWidthPx * 0.5f, trackWidthPx * 0.5f)
            )

            val minThumbHeightPx = 28.dp.toPx()
            val thumbHeightPx = (size.height * thumbFraction)
                .coerceIn(minThumbHeightPx.coerceAtMost(size.height), size.height)
            val travelPx = (size.height - thumbHeightPx).coerceAtLeast(0f)
            val thumbTop = travelPx * progress.coerceIn(0f, 1f)

            // Soft outer glow halo while dragging
            if (glowAlpha > 0.01f) {
                val glowPad = 3.5.dp.toPx()
                val glowW = widthPx + glowPad * 2f
                drawRoundRect(
                    color = accentColor.copy(alpha = glowAlpha),
                    topLeft = Offset(centerX - glowW * 0.5f, (thumbTop - glowPad).coerceAtLeast(0f)),
                    size = Size(glowW, (thumbHeightPx + glowPad * 2f).coerceAtMost(size.height)),
                    cornerRadius = CornerRadius(glowW * 0.5f, glowW * 0.5f)
                )
            }

            // Pill thumb
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(centerX - widthPx * 0.5f, thumbTop),
                size = Size(widthPx, thumbHeightPx),
                cornerRadius = CornerRadius(widthPx * 0.5f, widthPx * 0.5f)
            )
        }
    }
}
