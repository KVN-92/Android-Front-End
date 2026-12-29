package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.TopPageVisorPhase
import com.kvn92.androidfrontend.data.model.TopPageVisorState
import com.kvn92.androidfrontend.data.model.TriggerPulseSide
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

private val ArcDsVisorCyan = Color(0xFF38BDF8)

/**
 * Flush top-edge curved-wing OLED visor silhouette matching ArcDS's curved blade family.
 * Flush along the top screen edge, sweeping inward along twin curved wings into a gently
 * convex sculpted lower chin that cradles the fixed-width hub label pill.
 */
internal class TopCurvedVisorShape(
    private val wingInsetDp: Dp = 28.dp,
    private val bottomBowDp: Dp = 7.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val wing = with(density) { wingInsetDp.toPx() }.coerceAtMost(size.width * 0.16f)
        val bow = with(density) { bottomBowDp.toPx() }.coerceAtMost(size.height * 0.22f)
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            cubicTo(
                size.width - wing * 0.14f, size.height * 0.56f,
                size.width - wing * 0.48f, size.height - bow,
                size.width - wing, size.height - bow
            )
            // Quadratic control point at y = size.height + bow places exact apex at y = size.height
            quadraticTo(
                size.width * 0.5f, size.height + bow,
                wing, size.height - bow
            )
            cubicTo(
                wing * 0.48f, size.height - bow,
                wing * 0.14f, size.height * 0.56f,
                0f, 0f
            )
            close()
        }
        return Outline.Generic(path)
    }
}

private fun buildTopVisorOuterRimPath(
    size: Size,
    wingInsetPx: Float,
    bottomBowPx: Float,
    insetPx: Float
): Path {
    val wing = wingInsetPx.coerceAtMost(size.width * 0.16f)
    val bow = bottomBowPx.coerceAtMost(size.height * 0.22f)
    val leftX = insetPx
    val rightX = size.width - insetPx
    val bottomY = size.height - insetPx
    return Path().apply {
        moveTo(leftX, insetPx)
        cubicTo(
            leftX + wing * 0.14f, size.height * 0.56f,
            leftX + wing * 0.48f, bottomY - bow,
            leftX + wing, bottomY - bow
        )
        quadraticTo(
            size.width * 0.5f, bottomY + bow,
            rightX - wing, bottomY - bow
        )
        cubicTo(
            rightX - wing * 0.48f, bottomY - bow,
            rightX - wing * 0.14f, size.height * 0.56f,
            rightX, insetPx
        )
    }
}

/**
 * Flush top-edge curved-wing OLED visor for LT / RT page switching across the 5 ArcDS hubs:
 * Library, RomM, RetroAchievements, Downloads, and Settings.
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
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val hoveredHubStyle = remember(state.hoveredHub) {
        ConsolePlatformPalette.forHub(state.hoveredHub)
    }
    val activeHubStyle = remember(activeHub) {
        ConsolePlatformPalette.forHub(activeHub)
    }
    // Deep obsidian glass shell tinted by the active console accent (falling back to active hub accent).
    val targetShellAccent = activeConsoleAccent ?: activeHubStyle.primaryAccent
    val targetShellSecondary = activeConsoleSecondaryAccent ?: activeHubStyle.secondaryAccent

    val visorAccent by animateColorAsState(
        targetValue = targetShellAccent,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240, easing = FastOutSlowInEasing),
        label = "topVisorShellAccent"
    )
    val visorSecondary by animateColorAsState(
        targetValue = targetShellSecondary,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240, easing = FastOutSlowInEasing),
        label = "topVisorShellSecondary"
    )

    // Focused hub accent for the dwell ring, radial sweep, and lower label pill.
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
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 200, easing = FastOutSlowInEasing),
        label = "topVisorFocusAccent"
    )
    val focusSecondary by animateColorAsState(
        targetValue = targetFocusSecondary,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 200, easing = FastOutSlowInEasing),
        label = "topVisorFocusSecondary"
    )

    // Smooth trigger glow pulses on LT / RT pull
    val leftPulseAnim = remember { Animatable(0f) }
    val rightPulseAnim = remember { Animatable(0f) }
    LaunchedEffect(state.triggerPulseToken, state.triggerPulseSide) {
        when (state.triggerPulseSide) {
            TriggerPulseSide.LEFT -> {
                leftPulseAnim.snapTo(1f)
                leftPulseAnim.animateTo(0f, tween(if (reduceMotion) 0 else 320, easing = FastOutSlowInEasing))
            }
            TriggerPulseSide.RIGHT -> {
                rightPulseAnim.snapTo(1f)
                rightPulseAnim.animateTo(0f, tween(if (reduceMotion) 0 else 320, easing = FastOutSlowInEasing))
            }
            TriggerPulseSide.NONE -> Unit
        }
    }

    // Glowing dwell progress ring + radial fill sweep around the focused icon
    val dwellProgress = remember { Animatable(0f) }
    LaunchedEffect(state.phase, state.countdownToken, state.dwellDurationMs, state.isSameAsActiveHub) {
        when (state.phase) {
            TopPageVisorPhase.HIDDEN -> dwellProgress.snapTo(0f)
            TopPageVisorPhase.CONFIRMING -> dwellProgress.snapTo(1f)
            TopPageVisorPhase.BROWSING -> {
                dwellProgress.snapTo(0f)
                if (!state.isSameAsActiveHub && state.dwellDurationMs > 0L) {
                    dwellProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = state.dwellDurationMs.toInt().coerceAtLeast(100),
                            easing = LinearEasing
                        )
                    )
                }
            }
        }
    }

    val confirmGlowAlpha by animateFloatAsState(
        targetValue = if (state.phase == TopPageVisorPhase.CONFIRMING) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 160),
        label = "topVisorConfirmGlow"
    )

    // Subtle auto-hiding top-edge grabber pill (appears briefly on hub change, fades to minimal whisper)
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
    val wingInsetDp = 28.dp
    val bottomBowDp = 7.dp
    val visorShape = remember { TopCurvedVisorShape(wingInsetDp = wingInsetDp, bottomBowDp = bottomBowDp) }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Soft top-edge backdrop vignette scrim fading behind the open visor (tap outside cancels cleanly)
        AnimatedVisibility(
            visible = state.isVisible,
            enter = fadeIn(tween(durationMillis = if (reduceMotion) 60 else 240, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = if (reduceMotion) 60 else 340, easing = FastOutSlowInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.72f),
                            0.48f to Color.Black.copy(alpha = 0.36f),
                            1.00f to Color.Transparent
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCancelTouch
                    )
                    .testTag("top_page_visor_backdrop_scrim")
            )
        }

        // Invisible top-edge swipe-down & tap trigger strip when visor is hidden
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

        // Silky springless gliding Curved-Wing Top Page Visor
        AnimatedVisibility(
            visible = state.isVisible,
            enter = if (reduceMotion) {
                fadeIn(tween(80))
            } else {
                slideInVertically(
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                    initialOffsetY = { -it }
                ) + fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing))
            },
            exit = if (reduceMotion) {
                fadeOut(tween(80))
            } else {
                slideOutVertically(
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                    targetOffsetY = { -(it * 1.12f).toInt() }
                ) + fadeOut(tween(durationMillis = 320, easing = FastOutSlowInEasing))
            }
        ) {
            val obsidianBaseBrush = Brush.verticalGradient(
                colors = if (isOled) {
                    listOf(
                        Color(0xFF03060C).copy(alpha = 0.97f),
                        Color(0xFF08101C).copy(alpha = 0.95f),
                        Color(0xFF0A1424).copy(alpha = 0.93f)
                    )
                } else {
                    listOf(
                        theme.glassSurfaceStrong.copy(alpha = 0.96f),
                        theme.glassSurface.copy(alpha = 0.93f)
                    )
                }
            )
            val consoleTintOverlayBrush = Brush.horizontalGradient(
                0.00f to visorAccent.copy(alpha = 0.04f),
                0.28f to visorAccent.copy(alpha = 0.14f),
                0.50f to visorSecondary.copy(alpha = 0.18f),
                0.72f to visorAccent.copy(alpha = 0.14f),
                1.00f to visorAccent.copy(alpha = 0.04f)
            )
            val arcDsCrownHairlineBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.20f to ArcDsVisorCyan.copy(alpha = 0.34f),
                0.50f to ArcDsVisorCyan.copy(alpha = 0.85f),
                0.80f to ArcDsVisorCyan.copy(alpha = 0.34f),
                1.00f to Color.Transparent
            )
            val curvedRimBrush = Brush.horizontalGradient(
                0.00f to visorAccent.copy(alpha = 0.22f + 0.32f * confirmGlowAlpha),
                0.25f to visorAccent.copy(alpha = 0.56f + 0.34f * confirmGlowAlpha),
                0.50f to focusAccent.copy(alpha = 0.82f + 0.18f * confirmGlowAlpha),
                0.75f to visorAccent.copy(alpha = 0.56f + 0.34f * confirmGlowAlpha),
                1.00f to visorAccent.copy(alpha = 0.22f + 0.32f * confirmGlowAlpha)
            )

            val wingInsetPx = with(density) { wingInsetDp.toPx() }
            val bottomBowPx = with(density) { bottomBowDp.toPx() }
            val rimStrokePx = with(density) { (if (confirmGlowAlpha > 0.2f) 1.6.dp else 1.15.dp).toPx() }

            var closeDragAccum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .windowInsetsPadding(topSafeInsets)
                    .wrapContentWidth()
                    .shadow(
                        elevation = 20.dp,
                        shape = visorShape,
                        ambientColor = visorAccent.copy(alpha = 0.44f),
                        spotColor = visorAccent.copy(alpha = 0.56f)
                    )
                    .clip(visorShape)
                    .background(obsidianBaseBrush)
                    .background(consoleTintOverlayBrush)
                    .drawWithContent {
                        drawContent()
                        // Subtle ArcDS electric-cyan crown hairline across top crest
                        drawLine(
                            brush = arcDsCrownHairlineBrush,
                            start = Offset(size.width * 0.10f, 1.dp.toPx()),
                            end = Offset(size.width * 0.90f, 1.dp.toPx()),
                            strokeWidth = 1.25.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        // Sculpted curved wing + chin neon rim matching ArcDS curved rails
                        val rimPath = buildTopVisorOuterRimPath(
                            size = size,
                            wingInsetPx = wingInsetPx,
                            bottomBowPx = bottomBowPx,
                            insetPx = rimStrokePx * 0.55f
                        )
                        drawPath(
                            path = rimPath,
                            brush = curvedRimBrush,
                            style = Stroke(
                                width = rimStrokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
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
                    .padding(start = 24.dp, end = 24.dp, top = 5.dp, bottom = 10.dp)
                    .testTag("top_page_visor_bar")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Row 1: Compact LT cap tucked beside 5 fixed-position circular hub icons + compact RT cap
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VisorTriggerCapButton(
                            token = "LT",
                            pulse = leftPulseAnim.value,
                            accent = visorAccent,
                            onClick = { onTriggerTouchStep(-1) },
                            testTag = "top_page_visor_lt_button"
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LauncherHub.entries.forEach { hub ->
                                val isHovered = hub == state.hoveredHub
                                val isCurrent = hub == activeHub
                                val showDot = when (hub) {
                                    LauncherHub.DOWNLOADS -> hasActiveDownloadsOrScrape
                                    LauncherHub.SETTINGS -> hasAppUpdateReady
                                    else -> false
                                }
                                VisorHubIconItem(
                                    hub = hub,
                                    isFocused = isHovered,
                                    isCurrentActive = isCurrent,
                                    isConfirming = isHovered && state.phase == TopPageVisorPhase.CONFIRMING,
                                    isSameHubPause = isHovered && state.isSameAsActiveHub,
                                    dwellProgress = if (isHovered) dwellProgress.value else 0f,
                                    showStatusDot = showDot,
                                    accent = if (isHovered) focusAccent else visorAccent,
                                    secondaryAccent = if (isHovered) focusSecondary else visorSecondary,
                                    reduceMotion = reduceMotion,
                                    onClick = { onSelectHubTouch(hub) }
                                )
                            }
                        }

                        VisorTriggerCapButton(
                            token = "RT",
                            pulse = rightPulseAnim.value,
                            accent = visorAccent,
                            onClick = { onTriggerTouchStep(1) },
                            testTag = "top_page_visor_rt_button"
                        )
                    }

                    // Row 2: Fixed-width frosted glass label pill in the sculpted chin (zero text clipping, zero icon wobble)
                    VisorCenterLabelPill(
                        hoveredHub = state.hoveredHub,
                        isConfirming = state.phase == TopPageVisorPhase.CONFIRMING,
                        accent = focusAccent,
                        reduceMotion = reduceMotion
                    )
                }
            }
        }
    }
}

@Composable
private fun VisorCenterLabelPill(
    hoveredHub: LauncherHub,
    isConfirming: Boolean,
    accent: Color,
    reduceMotion: Boolean
) {
    val pillBg by animateColorAsState(
        targetValue = if (isConfirming) {
            accent.copy(alpha = 0.28f)
        } else {
            Color(0xFF060B15).copy(alpha = 0.80f)
        },
        animationSpec = tween(if (reduceMotion) 0 else 160),
        label = "visorLabelPillBg"
    )
    val pillBorder by animateColorAsState(
        targetValue = if (isConfirming) {
            Color.White.copy(alpha = 0.65f)
        } else {
            accent.copy(alpha = 0.44f)
        },
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "visorLabelPillBorder"
    )

    Box(
        modifier = Modifier
            .width(164.dp)
            .height(24.dp)
            .clip(CircleShape)
            .background(pillBg)
            .border(width = 1.dp, color = pillBorder, shape = CircleShape)
            .padding(horizontal = 12.dp)
            .testTag("top_page_visor_label_pill"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = hoveredHub,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    fadeIn(tween(140, easing = FastOutSlowInEasing))
                        .togetherWith(fadeOut(tween(95)))
                }
            },
            label = "visorHubLabelCrossfade"
        ) { targetHub ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.5.dp)
                        .clip(CircleShape)
                        .background(if (isConfirming) Color.White else ArcDsVisorCyan)
                )
                Text(
                    text = visorShortLabel(targetHub),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        letterSpacing = 0.55.sp
                    ),
                    color = if (isConfirming) Color.White else LauncherColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun VisorTriggerCapButton(
    token: String,
    pulse: Float,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val scale = 1f + 0.11f * pulse
    val capShape = RoundedCornerShape(10.dp)
    // Full 48dp accessible touch target wrapping a sleek compact visual cap tucked beside the 5 icons.
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 28.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(capShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = 0.14f + 0.28f * pulse),
                            Color(0xFF070D19).copy(alpha = 0.82f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = accent.copy(alpha = 0.28f + 0.60f * pulse),
                    shape = capShape
                ),
            contentAlignment = Alignment.Center
        ) {
            ControllerGlyph(
                button = token,
                tint = if (pulse > 0.35f) Color.White else accent,
                scale = 0.82f
            )
        }
    }
}

@Composable
private fun VisorHubIconItem(
    hub: LauncherHub,
    isFocused: Boolean,
    isCurrentActive: Boolean,
    isConfirming: Boolean,
    isSameHubPause: Boolean,
    dwellProgress: Float,
    showStatusDot: Boolean,
    accent: Color,
    secondaryAccent: Color,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val hubStyle = remember(hub) { ConsolePlatformPalette.forHub(hub) }
    val itemAccent = if (isFocused) accent else hubStyle.primaryAccent
    val iconScale by animateFloatAsState(
        targetValue = when {
            isConfirming -> 1.15f
            isFocused -> 1.07f
            else -> 0.94f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 170, easing = FastOutSlowInEasing),
        label = "visorIconScale_${hub.name}"
    )

    val pillBgColor by animateColorAsState(
        targetValue = when {
            isConfirming -> itemAccent.copy(alpha = 0.30f)
            isFocused -> itemAccent.copy(alpha = 0.16f)
            isCurrentActive -> Color.White.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        animationSpec = tween(if (reduceMotion) 0 else 170),
        label = "visorPillBg_${hub.name}"
    )

    // Fixed 48x48 touch target so icons NEVER shift horizontally when stepping across hubs!
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("top_page_visor_hub_${hub.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        // Frosted circular glass pill + glowing dwell ring + subtle radial fill sweep
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(pillBgColor),
            contentAlignment = Alignment.Center
        ) {
            if (isFocused) {
                Canvas(modifier = Modifier.size(40.dp)) {
                    val strokePx = 2.4.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val sweep = if (isSameHubPause) 360f else (dwellProgress.coerceIn(0f, 1f) * 360f)

                    // Subtle translucent radial fill sweep progressing around the center
                    if (sweep > 0.5f) {
                        val fillAlpha = if (isConfirming) 0.28f else if (isSameHubPause) 0.10f else 0.18f
                        drawArc(
                            color = itemAccent.copy(alpha = fillAlpha),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = Offset(inset + strokePx * 0.5f, inset + strokePx * 0.5f),
                            size = Size(arcSize.width - strokePx, arcSize.height - strokePx)
                        )
                    }

                    // Soft circular track
                    drawArc(
                        color = itemAccent.copy(alpha = if (isSameHubPause) 0.42f else 0.22f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Glowing neon dwell ring perimeter
                    if (sweep > 0.5f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(itemAccent, secondaryAccent, Color.White, itemAccent)
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = if (isConfirming) strokePx * 1.35f else strokePx,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                }
            }

            Icon(
                imageVector = visorHubIcon(hub),
                contentDescription = visorShortLabel(hub),
                tint = when {
                    isConfirming -> Color.White
                    isFocused -> Color.White
                    isCurrentActive -> itemAccent
                    else -> LauncherColors.TextSecondary
                },
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )

            // Subtle ArcDS cyan / accent active hub indicator dot anchored beneath the current page icon
            if (isCurrentActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.dp)
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(if (isFocused) ArcDsVisorCyan else itemAccent.copy(alpha = 0.90f))
                )
            }

            // Notification dot strictly on Downloads (active queue/scrape) & Settings (app update ready)
            if (showStatusDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (hub == LauncherHub.SETTINGS) Color(0xFF34D399) else ArcDsVisorCyan
                        )
                        .border(1.dp, Color(0xFF04070D), CircleShape)
                        .testTag("top_page_visor_dot_${hub.name.lowercase()}")
                )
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
