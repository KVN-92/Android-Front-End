package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
 * positioned immediately to its right. Dumb Compose component receiving immutable state.
 */
@Composable
fun AlphabetFastScrollBar(
    state: AlphabetBarState,
    accentColor: Color,
    onSelectBucket: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.visible) return
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current

    var isTouchScrubbing by remember { mutableStateOf(false) }
    var isRecentlyMoving by remember { mutableStateOf(false) }
    var isJumpPulseActive by remember { mutableStateOf(false) }
    var hasRendered by remember { mutableStateOf(false) }
    var lastPulseToken by remember { mutableStateOf(state.jumpPulseToken) }

    val currentBucketMap by rememberUpdatedState(state.firstIndexByBucket)
    val currentOnSelect by rememberUpdatedState(onSelectBucket)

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

    val showBubble = state.showLetters && (state.isFocused || isTouchScrubbing || isJumpPulseActive)
    val brightTrack = isRecentlyMoving || state.isFocused || isTouchScrubbing

    Box(
        modifier = modifier.fillMaxHeight()
    ) {
        Row(
            modifier = Modifier.fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (state.showLetters) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(if (state.isFocused) 23.dp else 20.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(theme.glassSurface.copy(alpha = if (state.isFocused) 0.90f else 0.52f))
                        .border(
                            width = if (state.isFocused) 1.5.dp else 1.dp,
                            color = if (state.isFocused) accentColor else theme.glassBorder.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                isTouchScrubbing = true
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
                                isTouchScrubbing = false
                            }
                        }
                ) {
                    val letterSizeSp = (maxHeight.value / 30f).coerceIn(6.5f, 10.5f).sp
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        for (bucket in AlphabetIndex.ALL_BUCKETS) {
                            val isActive = bucket == state.activeBucket
                            val isAvailable = bucket in state.availableBuckets
                            val textColor = when {
                                isActive && state.isFocused -> LauncherColors.TextPrimary
                                isActive -> accentColor
                                isAvailable -> LauncherColors.TextSecondary.copy(alpha = 0.86f)
                                else -> LauncherColors.TextMuted.copy(alpha = 0.26f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 1.dp)
                                    .then(
                                        if (isActive) {
                                            Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    accentColor.copy(alpha = if (state.isFocused) 0.42f else 0.24f)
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
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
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
                        .background(Color.White.copy(alpha = if (brightTrack) 0.18f else 0.09f))
                        .border(
                            width = 0.5.dp,
                            color = Color.White.copy(alpha = if (brightTrack) 0.24f else 0.14f),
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
                        .background(accentColor.copy(alpha = if (brightTrack) 0.90f else 0.48f))
                )
            }
        }

        if (state.showLetters) {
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.glassSurfaceStrong.copy(alpha = 0.96f))
                                .border(1.5.dp, accentColor, RoundedCornerShape(12.dp)),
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
