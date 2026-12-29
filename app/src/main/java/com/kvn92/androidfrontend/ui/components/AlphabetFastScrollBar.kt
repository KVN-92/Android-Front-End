package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/**
 * Far-right vertical `# / A–Z` quick-jump rail paired with a slim transparent scrollbar
 * positioned immediately to its right. Always readable at rest, and magnifies the active
 * letter plus its neighbors in a subtle tactile fish-eye wave when focused or touch-scrubbed.
 */
@Composable
fun AlphabetFastScrollBar(
    state: AlphabetBarState,
    accentColor: Color,
    onSelectBucket: (Char) -> Unit,
    onTouchScrubbingChange: (Boolean) -> Unit = {},
    showSideBubble: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!state.visible) return
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current

    var isTouchScrubbing by remember { mutableStateOf(false) }
    var isRecentlyMoving by remember { mutableStateOf(false) }
    var isJumpPulseActive by remember { mutableStateOf(false) }
    var hasRendered by remember { mutableStateOf(false) }
    var lastPulseToken by remember { mutableStateOf(state.jumpPulseToken) }

    val currentBucketMap by rememberUpdatedState(state.firstIndexByBucket)
    val currentOnSelect by rememberUpdatedState(onSelectBucket)
    val currentOnTouchScrubbingChange by rememberUpdatedState(onTouchScrubbingChange)

    LaunchedEffect(state.scrollProgress, state.activeBucket, state.jumpPulseToken) {
        if (!hasRendered) {
            hasRendered = true
            return@LaunchedEffect
        }
        isRecentlyMoving = true
        delay(550L)
        isRecentlyMoving = false
    }

    LaunchedEffect(state.jumpPulseToken) {
        if (state.jumpPulseToken != lastPulseToken) {
            lastPulseToken = state.jumpPulseToken
            if (state.jumpPulseToken > 0) {
                isJumpPulseActive = true
                delay(650L)
                isJumpPulseActive = false
            }
        }
    }

    val isHighlightedFocus = state.isFocused || isTouchScrubbing
    val showBubble = showSideBubble &&
        state.showLetters &&
        (state.isFocused || isTouchScrubbing || isJumpPulseActive)
    val brightTrack = isRecentlyMoving || isHighlightedFocus

    // Two lightweight shared floats drive the smooth 27-slot fish-eye wave in draw phase.
    val targetSlot = AlphabetIndex.bucketIndex(state.activeBucket).toFloat()
    val animatedActiveSlot = if (reduceMotion) {
        targetSlot
    } else {
        animateFloatAsState(
            targetValue = targetSlot,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "alphabetFishEyeSlot"
        ).value
    }
    val animatedWaveStrength = if (reduceMotion) {
        if (isHighlightedFocus) 1f else 0f
    } else {
        animateFloatAsState(
            targetValue = if (isHighlightedFocus) 1f else 0f,
            animationSpec = tween(durationMillis = 150),
            label = "alphabetFishEyeStrength"
        ).value
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .testTag("alphabet_fast_scroll_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (state.showLetters) {
                val railBackgroundBrush = remember(isHighlightedFocus, accentColor, theme.glassSurface, theme.glassSurfaceStrong) {
                    if (isHighlightedFocus) {
                        Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.24f),
                                theme.glassSurfaceStrong.copy(alpha = 0.95f),
                                accentColor.copy(alpha = 0.20f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                theme.glassSurfaceStrong.copy(alpha = 0.82f),
                                theme.glassSurface.copy(alpha = 0.78f),
                                theme.glassSurfaceStrong.copy(alpha = 0.82f)
                            )
                        )
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(if (isHighlightedFocus) 26.dp else 21.dp)
                        .graphicsLayer { clip = false }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                isTouchScrubbing = true
                                currentOnTouchScrubbingChange(true)
                                var lastBucket: Char? = null

                                fun dispatchAt(y: Float) {
                                    val height = size.height.coerceAtLeast(1).toFloat()
                                    val frac = (y / height).coerceIn(0f, 1f)
                                    val resolved = AlphabetIndex.resolveTouchBucket(frac, currentBucketMap) ?: return
                                    if (resolved.first != lastBucket) {
                                        lastBucket = resolved.first
                                        currentOnSelect(resolved.first)
                                    }
                                }

                                try {
                                    dispatchAt(down.position.y)
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        dispatchAt(change.position.y)
                                        change.consume()
                                    }
                                } finally {
                                    isTouchScrubbing = false
                                    currentOnTouchScrubbingChange(false)
                                }
                            }
                        }
                ) {
                    // Clipped rail background/border pill sits behind unclipped fish-eye letters.
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .then(
                                if (isHighlightedFocus) {
                                    Modifier.shadow(
                                        elevation = 10.dp,
                                        shape = ConsolePlateShapes.Chip,
                                        ambientColor = accentColor.copy(alpha = 0.65f),
                                        spotColor = accentColor.copy(alpha = 0.80f),
                                        clip = false
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clip(ConsolePlateShapes.Chip)
                            .background(railBackgroundBrush)
                            .border(
                                width = if (isHighlightedFocus) 1.5.dp else 1.dp,
                                color = if (isHighlightedFocus) {
                                    accentColor
                                } else {
                                    Color.White.copy(alpha = 0.24f)
                                },
                                shape = ConsolePlateShapes.Chip
                            )
                    )

                    val letterSizeSp = (maxHeight.value / 29.5f).coerceIn(7f, 10.8f).sp
                    val dpPx = density.density
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 3.dp)
                            .graphicsLayer { clip = false },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AlphabetIndex.ALL_BUCKETS.forEachIndexed { slotIdx, bucket ->
                            val isActive = bucket == state.activeBucket
                            val isAvailable = bucket in state.availableBuckets
                            val textColor = when {
                                isActive -> LauncherColors.TextPrimary
                                isAvailable && isHighlightedFocus -> LauncherColors.TextPrimary.copy(alpha = 0.96f)
                                isAvailable -> LauncherColors.TextPrimary.copy(alpha = 0.90f)
                                isHighlightedFocus -> LauncherColors.TextSecondary.copy(alpha = 0.44f)
                                else -> LauncherColors.TextSecondary.copy(alpha = 0.36f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 1.5.dp)
                                    .zIndex(if (isActive) 2f else 1f)
                                    .graphicsLayer {
                                        if (animatedWaveStrength > 0.005f) {
                                            val dist = slotIdx.toFloat() - animatedActiveSlot
                                            val targetScale = AlphabetIndex.fishEyeScale(dist, isHighlighted = true)
                                            val scale = 1f + (targetScale - 1f) * animatedWaveStrength
                                            val shiftPx = AlphabetIndex.fishEyeShiftDp(dist, isHighlighted = true) *
                                                animatedWaveStrength * dpPx
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = shiftPx
                                        }
                                    }
                                    .then(
                                        if (isActive) {
                                            Modifier
                                                .clip(ConsolePlateShapes.Badge)
                                                .background(
                                                    accentColor.copy(alpha = if (isHighlightedFocus) 0.62f else 0.34f)
                                                )
                                                .border(
                                                    width = if (isHighlightedFocus) 1.dp else 0.75.dp,
                                                    color = accentColor.copy(alpha = if (isHighlightedFocus) 0.98f else 0.74f),
                                                    shape = ConsolePlateShapes.Badge
                                                )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = bucket.toString(),
                                    color = textColor,
                                    fontSize = letterSizeSp,
                                    lineHeight = letterSizeSp,
                                    fontWeight = when {
                                        isActive -> FontWeight.ExtraBold
                                        isAvailable -> FontWeight.SemiBold
                                        else -> FontWeight.Medium
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Transparent scrollbar immediately to the right of the alphabet rail
            val animatedProgress = if (reduceMotion) {
                state.scrollProgress.coerceIn(0f, 1f)
            } else {
                animateFloatAsState(
                    targetValue = state.scrollProgress.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 90),
                    label = "transparentScrollbarProgress"
                ).value
            }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(5.dp)
                    .padding(vertical = 2.dp)
            ) {
                val trackHeight = maxHeight
                val thumbHeight = (trackHeight * state.viewportFraction.coerceIn(0.06f, 1f))
                    .coerceIn(18.dp, trackHeight.coerceAtLeast(18.dp))
                val maxTravel = (trackHeight - thumbHeight).coerceAtLeast(0.dp)
                val thumbOffset = maxTravel * animatedProgress

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = if (brightTrack) 0.22f else 0.14f))
                        .border(
                            width = 0.5.dp,
                            color = Color.White.copy(alpha = if (brightTrack) 0.30f else 0.18f),
                            shape = RoundedCornerShape(999.dp)
                        )
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = thumbOffset)
                        .fillMaxWidth()
                        .height(thumbHeight)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor.copy(alpha = if (brightTrack) 0.95f else 0.68f))
                )
            }
        }

        if (state.showLetters && showSideBubble) {
            BoxWithConstraints(
                modifier = Modifier
                    .matchParentSize()
                    .zIndex(2f)
            ) {
                val bubbleSize = 36.dp
                val slotFraction = AlphabetIndex.bucketIndex(state.activeBucket).toFloat() /
                    (AlphabetIndex.ALL_BUCKETS.size - 1).coerceAtLeast(1).toFloat()
                val travel = (maxHeight - bubbleSize).coerceAtLeast(0.dp)
                val bubbleY = travel * slotFraction

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-44).dp, y = bubbleY)
                        .requiredSize(bubbleSize)
                ) {
                    AnimatedVisibility(
                        visible = showBubble,
                        enter = fadeIn(tween(if (reduceMotion) 0 else 110)),
                        exit = fadeOut(tween(if (reduceMotion) 0 else 140))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(ConsolePlateShapes.Control)
                                .background(theme.glassSurfaceStrong.copy(alpha = 0.96f))
                                .border(1.5.dp, accentColor, ConsolePlateShapes.Control),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = state.activeBucket.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = accentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
