package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.TopPageVisorLogic
import com.kvn92.androidfrontend.data.model.TopPageVisorPhase
import com.kvn92.androidfrontend.data.model.TopPageVisorState
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val ArcDsVisorCyan = Color(0xFF38BDF8)
private const val MEDALLION_HOVER_SPIN_DEG_PER_SEC = 76f
private const val MEDALLION_CONFIRM_FAST_SPIN_DEG = 720f
private const val MEDALLION_BEAD_COUNT = 36
private const val MEDALLION_SUNBURST_RAYS = 24
private const val MEDALLION_EDGE_SLICES = 6

/**
 * Normalizes any continuous spin angle into `[-180f, 180f]` so an un-hovered medallion can
 * smoothly settle back to `0f` (facing straight forward) along the shortest angular arc.
 */
internal fun normalizeSignedAngleDeg(angleDeg: Float): Float {
    var rem = angleDeg % 360f
    if (rem > 180f) rem -= 360f
    if (rem < -180f) rem += 360f
    return rem
}

/**
 * Floating boxless 3D Gimbal Pendant Top Page Bar (Library, RomM, Achievements, Downloads, Settings)
 * summoned by START or top-edge swipe.
 *
 * - Boxless presentation: floats cleanly over a pure black top-down vignette gradient with zero
 *   enclosing visor card, rim border, or controller button hint clutter.
 * - Gimbal pendant construction: each medallion features a larger stationary outer obsidian-metal
 *   ring with 12 & 6 o'clock vertical axle pivot pins suspending a thick 3D inner coin (grooved 3D
 *   side wall, 36-bead perimeter border, radial sunburst relief, and upright embossed page icon).
 * - Selective 3D motion: only the hovered medallion's inner 3D coin spins continuously in place,
 *   unfocused medallions rest facing straight forward (`0°`), and selecting a page triggers a fast
 *   `720°` dual-revolution spin burst before closing into the chosen hub.
 */
@Composable
fun TopPageVisorOverlay(
    state: TopPageVisorState,
    activeHub: LauncherHub,
    hasActiveDownloadsOrScrape: Boolean,
    hasAppUpdateReady: Boolean,
    onSelectHubTouch: (LauncherHub) -> Unit,
    onTriggerTouchStep: (Int) -> Unit,
    onOpenFromTouch: () -> Unit,
    onCancelTouch: () -> Unit,
    modifier: Modifier = Modifier,
    showAutoHideGrabber: Boolean = true,
    activeConsoleAccent: Color? = null,
    activeConsoleSecondaryAccent: Color? = null
) {
    val reduceMotion = LocalReduceMotion.current

    val hoveredHubStyle = remember(state.hoveredHub) {
        ConsolePlatformPalette.forHub(state.hoveredHub)
    }
    val activeHubStyle = remember(activeHub) {
        ConsolePlatformPalette.forHub(activeHub)
    }
    val targetShellAccent = activeConsoleAccent ?: activeHubStyle.primaryAccent
    val targetShellSecondary = activeConsoleSecondaryAccent ?: activeHubStyle.secondaryAccent

    val visorAccent by animateColorAsState(
        targetValue = targetShellAccent,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220, easing = FastOutSlowInEasing),
        label = "topVisorShellAccent"
    )
    val visorSecondary by animateColorAsState(
        targetValue = targetShellSecondary,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220, easing = FastOutSlowInEasing),
        label = "topVisorShellSecondary"
    )

    val targetFocusAccent = if (state.hoveredHub == activeHub && activeConsoleAccent != null) {
        activeConsoleAccent
    } else {
        hoveredHubStyle.primaryAccent
    }
    val targetFocusSecondary = if (state.hoveredHub == activeHub && activeConsoleSecondaryAccent != null) {
        activeConsoleSecondaryAccent
    } else {
        hoveredHubStyle.secondaryAccent
    }
    val focusAccent by animateColorAsState(
        targetValue = targetFocusAccent,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "topVisorFocusAccent"
    )
    val focusSecondary by animateColorAsState(
        targetValue = targetFocusSecondary,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "topVisorFocusSecondary"
    )

    // Subtle auto-hiding top-edge grabber pill when hidden.
    val grabberAlpha = remember { Animatable(0.42f) }
    LaunchedEffect(activeHub, state.isVisible) {
        if (state.isVisible) {
            grabberAlpha.snapTo(0f)
        } else if (showAutoHideGrabber) {
            grabberAlpha.animateTo(0.42f, tween(220))
            delay(2_800L)
            grabberAlpha.animateTo(0.14f, tween(700))
        }
    }

    val topSafeInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Pure black top-down vignette gradient (tap outside or swipe up cancels cleanly; no visor box).
        AnimatedVisibility(
            visible = state.isVisible,
            enter = fadeIn(tween(durationMillis = if (reduceMotion) 60 else 220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = if (reduceMotion) 60 else 280, easing = FastOutSlowInEasing))
        ) {
            var backdropSwipeUpAccum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp)
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.94f),
                            0.36f to Color.Black.copy(alpha = 0.80f),
                            0.66f to Color.Black.copy(alpha = 0.44f),
                            0.86f to Color.Black.copy(alpha = 0.14f),
                            1.00f to Color.Transparent
                        )
                    )
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { backdropSwipeUpAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                backdropSwipeUpAccum += dragAmount
                                if (backdropSwipeUpAccum < -34f) {
                                    backdropSwipeUpAccum = 9999f
                                    onCancelTouch()
                                }
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCancelTouch
                    )
                    .testTag("top_page_visor_backdrop_scrim")
            )
        }

        // Invisible top-edge swipe-down & tap trigger strip when bar is hidden.
        if (!state.isVisible) {
            var swipeAccum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(topSafeInsets)
                    .height(26.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { swipeAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                swipeAccum += dragAmount
                                if (swipeAccum > 30f) {
                                    swipeAccum = -9999f
                                    onOpenFromTouch()
                                }
                            }
                        )
                    }
                    .testTag("top_page_visor_touch_trigger"),
                contentAlignment = Alignment.TopCenter
            ) {
                if (showAutoHideGrabber) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(44.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(ArcDsVisorCyan.copy(alpha = grabberAlpha.value * 0.85f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenFromTouch
                            )
                            .testTag("top_page_visor_grabber")
                    )
                }
            }
        }

        // Floating 5-Medallion 3D Gimbal Row (no enclosing visor box, no hint clutter).
        AnimatedVisibility(
            visible = state.isVisible,
            enter = if (reduceMotion) {
                fadeIn(tween(80))
            } else {
                slideInVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    initialOffsetY = { -it }
                ) + fadeIn(tween(durationMillis = 190, easing = FastOutSlowInEasing))
            },
            exit = if (reduceMotion) {
                fadeOut(tween(80))
            } else {
                slideOutVertically(
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    targetOffsetY = { -(it * 1.10f).toInt() }
                ) + fadeOut(tween(durationMillis = 240, easing = FastOutSlowInEasing))
            }
        ) {
            var closeDragAccum by remember { mutableFloatStateOf(0f) }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(topSafeInsets)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { closeDragAccum = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                closeDragAccum += dragAmount
                                if (closeDragAccum < -34f) {
                                    closeDragAccum = 9999f
                                    onCancelTouch()
                                }
                            }
                        )
                    }
                    .padding(top = 12.dp, bottom = 8.dp, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                // Responsive sizing: bold 72dp outer gimbal medallions on handheld landscape,
                // scaling cleanly on narrow portrait screens while keeping >= 56dp touch targets.
                val availableRowWidth = (maxWidth - 8.dp).coerceAtLeast(300.dp)
                val slotSpacing = if (availableRowWidth >= 500.dp) 14.dp else 6.dp
                val slotWidth = ((availableRowWidth - slotSpacing * 4) / 5f).coerceIn(58.dp, 90.dp)
                val touchTargetSize = (slotWidth - 6.dp).coerceIn(54.dp, 82.dp)
                val outerRingSize = (touchTargetSize - 6.dp).coerceIn(50.dp, 74.dp)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(slotSpacing),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .wrapContentWidth()
                        .testTag("top_page_visor_bar")
                ) {
                    LauncherHub.entries.forEach { hub ->
                        val isHovered = hub == state.hoveredHub
                        val isCurrent = hub == activeHub
                        val isConfirming = isHovered && state.phase == TopPageVisorPhase.CONFIRMING
                        val showDot = when (hub) {
                            LauncherHub.DOWNLOADS -> hasActiveDownloadsOrScrape
                            LauncherHub.SETTINGS -> hasAppUpdateReady
                            else -> false
                        }

                        GimbalPendantMedallionSlot(
                            hub = hub,
                            isVisorOpen = state.isVisible,
                            isHovered = isHovered,
                            isCurrentActive = isCurrent,
                            isConfirming = isConfirming,
                            confirmSpinToken = state.confirmSpinToken,
                            showStatusDot = showDot,
                            slotWidth = slotWidth,
                            touchTargetSize = touchTargetSize,
                            outerRingSize = outerRingSize,
                            accent = if (isHovered) focusAccent else visorAccent,
                            secondaryAccent = if (isHovered) focusSecondary else visorSecondary,
                            reduceMotion = reduceMotion,
                            onClick = { onSelectHubTouch(hub) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GimbalPendantMedallionSlot(
    hub: LauncherHub,
    isVisorOpen: Boolean,
    isHovered: Boolean,
    isCurrentActive: Boolean,
    isConfirming: Boolean,
    confirmSpinToken: Long,
    showStatusDot: Boolean,
    slotWidth: Dp,
    touchTargetSize: Dp,
    outerRingSize: Dp,
    accent: Color,
    secondaryAccent: Color,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val hubStyle = remember(hub) { ConsolePlatformPalette.forHub(hub) }
    val rimAccent = if (isHovered) accent else hubStyle.primaryAccent
    val rimSecondary = if (isHovered) secondaryAccent else hubStyle.secondaryAccent

    // Independent per-medallion 3D inner-coin spin controller:
    // - Hovered (BROWSING): continuous smooth 3D Y-axis rotation inside stationary outer ring.
    // - Confirming (A / Tap): fast 720-degree dual-revolution spin burst.
    // - Unfocused: smoothly settles along shortest arc to 0° (still & facing straight forward).
    var spinAngleDeg by remember { mutableFloatStateOf(0f) }
    var confirmProgress by remember { mutableFloatStateOf(0f) }
    val settleAnim = remember { Animatable(0f) }

    LaunchedEffect(isVisorOpen, isHovered, isConfirming, confirmSpinToken, reduceMotion) {
        if (!isVisorOpen) {
            spinAngleDeg = 0f
            confirmProgress = 0f
            return@LaunchedEffect
        }
        if (reduceMotion) {
            spinAngleDeg = 0f
            confirmProgress = if (isConfirming) 1f else 0f
            return@LaunchedEffect
        }

        when {
            isConfirming -> {
                val startAngle = normalizeSignedAngleDeg(spinAngleDeg)
                val targetAngle = startAngle + MEDALLION_CONFIRM_FAST_SPIN_DEG
                val durationMs = (TopPageVisorLogic.CONFIRM_SPIN_MS - 16L).toInt().coerceAtLeast(240)
                settleAnim.snapTo(0f)
                settleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
                ) {
                    confirmProgress = value
                    spinAngleDeg = startAngle + (targetAngle - startAngle) * value
                }
            }
            isHovered -> {
                confirmProgress = 0f
                var lastFrameNanos = withFrameNanos { it }
                while (true) {
                    val nowNanos = withFrameNanos { it }
                    val dtSec = ((nowNanos - lastFrameNanos).coerceIn(0L, 64_000_000L)) / 1_000_000_000f
                    lastFrameNanos = nowNanos
                    spinAngleDeg = (spinAngleDeg + MEDALLION_HOVER_SPIN_DEG_PER_SEC * dtSec) % 360f
                }
            }
            else -> {
                confirmProgress = 0f
                val signedRestOffset = normalizeSignedAngleDeg(spinAngleDeg)
                if (abs(signedRestOffset) > 0.35f) {
                    settleAnim.snapTo(signedRestOffset)
                    settleAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                    ) {
                        spinAngleDeg = value
                    }
                }
                spinAngleDeg = 0f
            }
        }
    }

    val confirmPulse = sin(confirmProgress * PI).toFloat().coerceIn(0f, 1f)
    val slotScale by animateFloatAsState(
        targetValue = when {
            isConfirming -> 1.10f
            isHovered -> 1.08f
            else -> 0.96f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "gimbalMedallionScale_${hub.name}"
    )
    val hoverGlowAlpha by animateFloatAsState(
        targetValue = when {
            isConfirming -> 1f
            isHovered -> 0.85f
            isCurrentActive -> 0.40f
            else -> 0.16f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180, easing = LinearEasing),
        label = "gimbalGlowAlpha_${hub.name}"
    )
    val effectiveScale = slotScale + (0.05f * confirmPulse)

    val normAngleRad = Math.toRadians((spinAngleDeg % 360f).toDouble())
    val sinA = sin(normAngleRad).toFloat()
    val cosA = cos(normAngleRad).toFloat()
    val edgeGlint = abs(sinA)
    val iconUnmirrorSign = if (cosA < 0f) -1f else 1f

    // Inner 3D coin sits inside the stationary outer ring with a crisp pendant air gap.
    val innerCoinSize = outerRingSize * 0.75f
    val iconSize = (innerCoinSize * 0.47f).coerceIn(20.dp, 28.dp)

    // Fixed-width column slot so neighboring medallions NEVER shift when hover title appears.
    Column(
        modifier = Modifier.width(slotWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(touchTargetSize)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag("top_page_visor_hub_${hub.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            // Soft console-tinted ambient halo behind hovered / confirming gimbal medallion
            if (isHovered || isConfirming) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to rimAccent.copy(alpha = if (isConfirming) 0.46f else 0.28f),
                            0.65f to rimAccent.copy(alpha = if (isConfirming) 0.20f else 0.10f),
                            1.0f to Color.Transparent
                        ),
                        radius = size.minDimension * 0.5f
                    )
                }
            }

            // Gimbal Assembly Container (scales gently on focus; outer ring stays completely stationary!)
            Box(
                modifier = Modifier
                    .size(outerRingSize)
                    .graphicsLayer {
                        scaleX = effectiveScale
                        scaleY = effectiveScale
                    },
                contentAlignment = Alignment.Center
            ) {
                // LAYER 1: Stationary Outer Gimbal Ring + 12 & 6 o'clock Vertical Axle Pivot Pins
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val outerRadius = size.minDimension * 0.5f
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val ringThickness = (size.minDimension * 0.064f).coerceAtLeast(3.2.dp.toPx())
                    val ringMidRadius = outerRadius - ringThickness * 0.5f
                    val ringInnerWallRadius = outerRadius - ringThickness
                    val coinRadiusPx = (innerCoinSize.toPx()) * 0.5f

                    // Vertical pivot pins bridging the air gap at 12 o'clock & 6 o'clock
                    val pinWidth = (ringThickness * 0.92f).coerceAtLeast(3.dp.toPx())
                    val pinOverlap = 1.6.dp.toPx()
                    val topPinTop = center.y - ringInnerWallRadius - pinOverlap
                    val topPinHeight = (ringInnerWallRadius - coinRadiusPx) + pinOverlap * 2f
                    val bottomPinTop = center.y + coinRadiusPx - pinOverlap
                    val pinBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF0A0F18),
                            if (isHovered || isConfirming) rimAccent.copy(alpha = 0.85f) else Color(0xFF5D708B),
                            Color.White.copy(alpha = if (isHovered || isConfirming) 0.75f else 0.30f),
                            Color(0xFF0A0F18)
                        ),
                        startX = center.x - pinWidth * 0.6f,
                        endX = center.x + pinWidth * 0.6f
                    )
                    if (topPinHeight > 0f) {
                        drawRoundRect(
                            brush = pinBrush,
                            topLeft = Offset(center.x - pinWidth * 0.5f, topPinTop),
                            size = Size(pinWidth, topPinHeight),
                            cornerRadius = CornerRadius(pinWidth * 0.35f, pinWidth * 0.35f)
                        )
                        drawRoundRect(
                            brush = pinBrush,
                            topLeft = Offset(center.x - pinWidth * 0.5f, bottomPinTop),
                            size = Size(pinWidth, topPinHeight),
                            cornerRadius = CornerRadius(pinWidth * 0.35f, pinWidth * 0.35f)
                        )
                    }

                    // Stationary dark obsidian-metal outer gimbal ring base band
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF2A384E),
                                Color(0xFF121A28),
                                Color(0xFF070B12),
                                Color(0xFF1E2B3E)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        ),
                        radius = ringMidRadius,
                        center = center,
                        style = Stroke(width = ringThickness)
                    )

                    // Console-accented outer bevel glow on stationary gimbal ring
                    val outerHighlightWidth = (if (isConfirming) 1.8.dp else if (isHovered) 1.45.dp else 1.0.dp).toPx()
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = if (isHovered || isConfirming) {
                                listOf(
                                    rimAccent,
                                    Color.White.copy(alpha = 0.88f),
                                    rimSecondary,
                                    rimAccent.copy(alpha = 0.78f),
                                    rimAccent
                                )
                            } else {
                                listOf(
                                    Color(0xFF53647D).copy(alpha = 0.62f),
                                    rimAccent.copy(alpha = 0.25f + 0.30f * hoverGlowAlpha),
                                    Color(0xFF253042).copy(alpha = 0.70f),
                                    Color(0xFF53647D).copy(alpha = 0.62f)
                                )
                            }
                        ),
                        radius = outerRadius - outerHighlightWidth * 0.5f,
                        center = center,
                        style = Stroke(width = outerHighlightWidth)
                    )

                    // Crisp inner chamfer rim of stationary outer gimbal ring
                    drawCircle(
                        color = if (isHovered || isConfirming) {
                            rimAccent.copy(alpha = 0.48f + 0.32f * confirmPulse)
                        } else {
                            Color.White.copy(alpha = 0.16f)
                        },
                        radius = ringInnerWallRadius + 0.45.dp.toPx(),
                        center = center,
                        style = Stroke(width = 0.85.dp.toPx())
                    )
                }

                // LAYER 2: Extruded 3D Metallic Coin Side-Edge Thickness + Coin Reeding Ridges
                // Visible as the inner coin rotates around its vertical Y-axis (`sin(angle) != 0`),
                // giving genuine physical cast-metal depth instead of a paper-thin 2D plane.
                if (edgeGlint > 0.02f) {
                    Canvas(modifier = Modifier.size(innerCoinSize)) {
                        val coinRadius = size.minDimension * 0.5f
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val halfThicknessPx = 2.9.dp.toPx()
                        val faceWidthScale = abs(cosA).coerceAtLeast(0.06f)
                        val ellipseWidth = (coinRadius * 2f * faceWidthScale).coerceAtLeast(2.2.dp.toPx())
                        val ellipseHeight = coinRadius * 2f

                        // Multi-slice extruded cylinder body spanning back face (-T*sinA) to front face (+T*sinA)
                        for (slice in 0..MEDALLION_EDGE_SLICES) {
                            val frac = (slice.toFloat() / MEDALLION_EDGE_SLICES.toFloat()) * 2f - 1f
                            val sliceCenterX = center.x - (frac * halfThicknessPx * sinA)
                            val shade = 0.45f + 0.55f * ((slice.toFloat() / MEDALLION_EDGE_SLICES.toFloat()))
                            drawOval(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF33455E).copy(alpha = 0.96f),
                                        rimAccent.copy(alpha = (0.30f + 0.35f * confirmPulse) * shade),
                                        Color(0xFF0A101A).copy(alpha = 0.98f),
                                        rimSecondary.copy(alpha = 0.26f * shade),
                                        Color(0xFF28374D).copy(alpha = 0.96f)
                                    )
                                ),
                                topLeft = Offset(sliceCenterX - ellipseWidth * 0.5f, center.y - coinRadius),
                                size = Size(ellipseWidth, ellipseHeight)
                            )
                        }

                        // Horizontal coin-edge reeding ticks across the exposed metallic cylinder side wall
                        val frontCenterX = center.x + halfThicknessPx * sinA
                        val backCenterX = center.x - halfThicknessPx * sinA
                        val reedCount = 13
                        val sideSign = if (sinA >= 0f) -1f else 1f
                        for (i in -reedCount / 2..reedCount / 2) {
                            val normY = (i.toFloat() / (reedCount * 0.55f)).coerceIn(-0.92f, 0.92f)
                            val y = center.y + normY * coinRadius
                            val horizHalfSpan = (ellipseWidth * 0.5f) * kotlin.math.sqrt((1f - normY * normY).coerceAtLeast(0f))
                            val xStart = backCenterX + sideSign * horizHalfSpan
                            val xEnd = frontCenterX + sideSign * horizHalfSpan
                            drawLine(
                                color = if (i % 2 == 0) {
                                    Color.White.copy(alpha = 0.28f * edgeGlint + 0.22f * confirmPulse)
                                } else {
                                    Color(0xFF05080E).copy(alpha = 0.72f * edgeGlint)
                                },
                                start = Offset(xStart, y),
                                end = Offset(xEnd, y),
                                strokeWidth = 1.05.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // LAYER 3: 3D Spinning Inner Medallion Coin Face (Beaded Rim + Sunburst Relief + Embossed Icon)
                val frontOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) { 2.6.dp.toPx() } * sinA
                Box(
                    modifier = Modifier
                        .size(innerCoinSize)
                        .graphicsLayer {
                            translationX = frontOffsetPx
                            rotationY = spinAngleDeg
                            cameraDistance = 12.5f * density
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val radius = size.minDimension * 0.5f
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)

                        // Deep sculpted dark-obsidian metallic coin base
                        drawCircle(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF243247),
                                    Color(0xFF121A28),
                                    Color(0xFF060A11),
                                    Color(0xFF182334)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height)
                            ),
                            radius = radius,
                            center = center
                        )

                        // Angle-driven metallic specular glint sweeping across the coin face during spin
                        val specAlpha = (0.16f + 0.30f * edgeGlint + 0.26f * confirmPulse).coerceIn(0f, 0.78f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to Color.White.copy(alpha = specAlpha),
                                0.52f to rimAccent.copy(alpha = if (isHovered || isConfirming) 0.24f else 0.09f),
                                1.0f to Color.Transparent,
                                center = Offset(
                                    x = size.width * (0.34f + 0.34f * sinA),
                                    y = size.height * 0.25f
                                ),
                                radius = radius * 1.08f
                            ),
                            radius = radius - 1.dp.toPx(),
                            center = center
                        )

                        // Radial sunburst engraved relief rays emanating from the center boss
                        val rayInnerR = radius * 0.36f
                        val rayOuterR = radius * 0.77f
                        val rayColor = if (isHovered || isConfirming) {
                            rimAccent.copy(alpha = 0.28f + 0.22f * confirmPulse)
                        } else {
                            Color.White.copy(alpha = 0.10f)
                        }
                        val rayStroke = 0.85.dp.toPx()
                        for (r in 0 until MEDALLION_SUNBURST_RAYS) {
                            val theta = (r.toDouble() / MEDALLION_SUNBURST_RAYS.toDouble()) * 2.0 * PI
                            val c = cos(theta).toFloat()
                            val s = sin(theta).toFloat()
                            drawLine(
                                color = rayColor,
                                start = Offset(center.x + c * rayInnerR, center.y + s * rayInnerR),
                                end = Offset(center.x + c * rayOuterR, center.y + s * rayOuterR),
                                strokeWidth = rayStroke,
                                cap = StrokeCap.Round
                            )
                        }

                        // Concentric 36-bead sculpted metallic dot border around the coin perimeter
                        val beadRingRadius = radius * 0.84f
                        val beadRadius = (radius * 0.036f).coerceAtLeast(0.95.dp.toPx())
                        val beadColor = if (isHovered || isConfirming) {
                            Color.White.copy(alpha = 0.72f + 0.22f * confirmPulse)
                        } else {
                            rimAccent.copy(alpha = 0.42f)
                        }
                        for (b in 0 until MEDALLION_BEAD_COUNT) {
                            val theta = (b.toDouble() / MEDALLION_BEAD_COUNT.toDouble()) * 2.0 * PI
                            val bx = center.x + cos(theta).toFloat() * beadRingRadius
                            val by = center.y + sin(theta).toFloat() * beadRingRadius
                            drawCircle(
                                color = if (b % 2 == 0) beadColor else beadColor.copy(alpha = beadColor.alpha * 0.68f),
                                radius = beadRadius,
                                center = Offset(bx, by)
                            )
                        }

                        // Raised central obsidian boss framing the embossed page icon
                        val bossRadius = radius * 0.44f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF1A2536),
                                    Color(0xFF0A101B)
                                ),
                                center = center,
                                radius = bossRadius
                            ),
                            radius = bossRadius,
                            center = center
                        )
                        drawCircle(
                            color = if (isHovered || isConfirming) {
                                rimAccent.copy(alpha = 0.62f + 0.28f * confirmPulse)
                            } else {
                                Color.White.copy(alpha = 0.18f)
                            },
                            radius = bossRadius,
                            center = center,
                            style = Stroke(width = 1.0.dp.toPx())
                        )

                        // Glowing console-tinted outer coin rim bevel
                        val coinRimWidth = (if (isConfirming) 2.4.dp else if (isHovered) 2.0.dp else 1.3.dp).toPx()
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = if (isHovered || isConfirming) {
                                    listOf(
                                        rimAccent,
                                        Color.White.copy(alpha = 0.90f),
                                        rimSecondary,
                                        rimAccent.copy(alpha = 0.76f),
                                        rimAccent
                                    )
                                } else {
                                    listOf(
                                        Color(0xFF5A6B84).copy(alpha = 0.62f),
                                        rimAccent.copy(alpha = 0.38f),
                                        Color(0xFF2B3648).copy(alpha = 0.68f),
                                        Color(0xFF5A6B84).copy(alpha = 0.62f)
                                    )
                                }
                            ),
                            radius = radius - coinRimWidth * 0.5f,
                            center = center,
                            style = Stroke(width = coinRimWidth)
                        )
                    }

                    // Embossed page icon centered inside inner 3D medallion (un-mirrors on back half-turn)
                    Icon(
                        imageVector = visorHubIcon(hub),
                        contentDescription = visorShortLabel(hub),
                        tint = when {
                            isConfirming -> Color.White
                            isHovered -> Color.White
                            isCurrentActive -> rimAccent
                            else -> LauncherColors.TextPrimary.copy(alpha = 0.88f)
                        },
                        modifier = Modifier
                            .size(iconSize)
                            .graphicsLayer {
                                scaleX = iconUnmirrorSign
                            }
                    )
                }
            }

            // Active hub glowing cyan anchor pip mounted on the bottom stationary gimbal bezel
            if (isCurrentActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isHovered) Color.White else ArcDsVisorCyan)
                        .border(0.85.dp, Color(0xFF04070D), CircleShape)
                        .testTag("top_page_visor_active_dot_${hub.name.lowercase()}")
                )
            }

            // Notification dot on stationary upper-right gimbal ring (Downloads / Settings update)
            if (showStatusDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 5.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (hub == LauncherHub.SETTINGS) Color(0xFF34D399) else ArcDsVisorCyan
                        )
                        .border(1.dp, Color(0xFF04070D), CircleShape)
                        .testTag("top_page_visor_dot_${hub.name.lowercase()}")
                )
            }
        }

        // Centered hovered page title directly underneath THIS medallion (unbounded so neighbors never shift)
        Box(
            modifier = Modifier
                .height(24.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isHovered,
                enter = if (reduceMotion) {
                    fadeIn(tween(60))
                } else {
                    fadeIn(tween(140, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.90f, animationSpec = tween(150, easing = FastOutSlowInEasing))
                },
                exit = if (reduceMotion) {
                    fadeOut(tween(40))
                } else {
                    fadeOut(tween(90)) + scaleOut(targetScale = 0.92f, animationSpec = tween(90))
                }
            ) {
                val pillBg by animateColorAsState(
                    targetValue = if (isConfirming) {
                        rimAccent.copy(alpha = 0.36f)
                    } else {
                        Color.Black.copy(alpha = 0.78f)
                    },
                    animationSpec = tween(if (reduceMotion) 0 else 150),
                    label = "medallionLabelBg_${hub.name}"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isConfirming) {
                        Color.White.copy(alpha = 0.82f)
                    } else {
                        rimAccent.copy(alpha = 0.62f)
                    },
                    animationSpec = tween(if (reduceMotion) 0 else 150),
                    label = "medallionLabelBorder_${hub.name}"
                )
                Box(
                    modifier = Modifier
                        .wrapContentWidth(unbounded = true)
                        .height(23.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(width = 1.dp, color = pillBorder, shape = CircleShape)
                        .padding(horizontal = 12.dp)
                        .testTag("top_page_visor_label_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = visorShortLabel(hub),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = if (isConfirming) Color.White else LauncherColors.TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible
                    )
                }
            }
        }
    }
}

private fun visorHubIcon(hub: LauncherHub): ImageVector = when (hub) {
    LauncherHub.LIBRARY -> Icons.Rounded.SportsEsports
    LauncherHub.ROMM -> Icons.Rounded.CloudSync
    LauncherHub.RETRO_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
    LauncherHub.DOWNLOADS -> Icons.Rounded.Download
    LauncherHub.SETTINGS -> Icons.Rounded.Settings
}

internal fun visorShortLabel(hub: LauncherHub): String = when (hub) {
    LauncherHub.RETRO_ACHIEVEMENTS -> "Achievements"
    else -> hub.label
}
