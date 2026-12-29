package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.kvn92.androidfrontend.data.model.TopPageVisorLogic
import com.kvn92.androidfrontend.data.model.TopPageVisorPhase
import com.kvn92.androidfrontend.data.model.TopPageVisorState
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val ArcDsVisorCyan = Color(0xFF38BDF8)
private const val MEDALLION_IDLE_SPIN_DEG_PER_SEC = 55f
private const val MEDALLION_PHASE_STAGGER_DEG = 28f
private const val MEDALLION_CONFIRM_SPIN_DEG = 360f

/**
 * Flush top-edge curved-wing OLED visor silhouette matching ArcDS's curved blade family.
 * Flush along the top screen edge, sweeping inward along twin curved wings into a gently
 * convex sculpted lower chin.
 */
internal class TopCurvedVisorShape(
    private val wingInsetDp: Dp = 32.dp,
    private val bottomBowDp: Dp = 8.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val wing = with(density) { wingInsetDp.toPx() }.coerceAtMost(size.width * 0.15f)
        val bow = with(density) { bottomBowDp.toPx() }.coerceAtMost(size.height * 0.20f)
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            cubicTo(
                size.width - wing * 0.14f, size.height * 0.56f,
                size.width - wing * 0.48f, size.height - bow,
                size.width - wing, size.height - bow
            )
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
    val wing = wingInsetPx.coerceAtMost(size.width * 0.15f)
    val bow = bottomBowPx.coerceAtMost(size.height * 0.20f)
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
 * Flush top-edge curved-wing OLED visor displaying 5 sculpted obsidian-metal spinning page
 * medallions (Library, RomM, Achievements, Downloads, Settings) brought down by START.
 *
 * - All 5 medallions slowly spin in place around their Y-axis with metallic rim glint.
 * - Hovering a medallion elevates it and reveals its centered page title directly underneath.
 * - Pressing A (or tapping a medallion) triggers a quick full 360-degree spin around before
 *   closing the bar into the selected page.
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

    // Shared continuous slow Y-axis spin clock for all 5 medallions while visor is open.
    var sharedIdleSpinDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.isVisible, reduceMotion) {
        if (!state.isVisible || reduceMotion) {
            sharedIdleSpinDeg = 0f
            return@LaunchedEffect
        }
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val nowNanos = withFrameNanos { it }
            val dtSec = ((nowNanos - lastFrameNanos).coerceIn(0L, 64_000_000L)) / 1_000_000_000f
            lastFrameNanos = nowNanos
            sharedIdleSpinDeg = (sharedIdleSpinDeg + MEDALLION_IDLE_SPIN_DEG_PER_SEC * dtSec) % 360f
        }
    }

    // Fast 360-degree confirm burst on the selected medallion when user presses A or taps it.
    val confirmSpinBoost = remember { Animatable(0f) }
    LaunchedEffect(state.phase, state.confirmSpinToken) {
        if (state.phase == TopPageVisorPhase.CONFIRMING) {
            confirmSpinBoost.snapTo(0f)
            if (!reduceMotion) {
                confirmSpinBoost.animateTo(
                    targetValue = MEDALLION_CONFIRM_SPIN_DEG,
                    animationSpec = tween(
                        durationMillis = (TopPageVisorLogic.CONFIRM_SPIN_MS - 20L).toInt().coerceAtLeast(220),
                        easing = FastOutSlowInEasing
                    )
                )
            }
        } else {
            confirmSpinBoost.snapTo(0f)
        }
    }

    val confirmGlowAlpha by animateFloatAsState(
        targetValue = if (state.phase == TopPageVisorPhase.CONFIRMING) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 150),
        label = "topVisorConfirmGlow"
    )

    // Subtle auto-hiding top-edge grabber pill (appears briefly on hub change, fades to minimal whisper).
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
    val wingInsetDp = 32.dp
    val bottomBowDp = 8.dp
    val visorShape = remember { TopCurvedVisorShape(wingInsetDp = wingInsetDp, bottomBowDp = bottomBowDp) }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Soft top-edge backdrop vignette scrim fading behind the open visor (tap outside cancels cleanly).
        AnimatedVisibility(
            visible = state.isVisible,
            enter = fadeIn(tween(durationMillis = if (reduceMotion) 60 else 220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = if (reduceMotion) 60 else 300, easing = FastOutSlowInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp)
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.78f),
                            0.52f to Color.Black.copy(alpha = 0.40f),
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

        // Invisible top-edge swipe-down & tap trigger strip when visor is hidden.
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

        // Sculpted Curved-Wing Obsidian Visor cradling the 5 Spinning Page Medallions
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
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                    targetOffsetY = { -(it * 1.12f).toInt() }
                ) + fadeOut(tween(durationMillis = 260, easing = FastOutSlowInEasing))
            }
        ) {
            val obsidianBaseBrush = Brush.verticalGradient(
                colors = if (isOled) {
                    listOf(
                        Color(0xFF04070E).copy(alpha = 0.98f),
                        Color(0xFF09111E).copy(alpha = 0.96f),
                        Color(0xFF0C1628).copy(alpha = 0.94f)
                    )
                } else {
                    listOf(
                        theme.glassSurfaceStrong.copy(alpha = 0.97f),
                        theme.glassSurface.copy(alpha = 0.94f)
                    )
                }
            )
            val consoleTintOverlayBrush = Brush.horizontalGradient(
                0.00f to visorAccent.copy(alpha = 0.05f),
                0.28f to visorAccent.copy(alpha = 0.14f),
                0.50f to visorSecondary.copy(alpha = 0.18f),
                0.72f to visorAccent.copy(alpha = 0.14f),
                1.00f to visorAccent.copy(alpha = 0.05f)
            )
            val arcDsCrownHairlineBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.18f to ArcDsVisorCyan.copy(alpha = 0.36f),
                0.50f to ArcDsVisorCyan.copy(alpha = 0.88f),
                0.82f to ArcDsVisorCyan.copy(alpha = 0.36f),
                1.00f to Color.Transparent
            )
            val curvedRimBrush = Brush.horizontalGradient(
                0.00f to visorAccent.copy(alpha = 0.24f + 0.34f * confirmGlowAlpha),
                0.25f to visorAccent.copy(alpha = 0.58f + 0.34f * confirmGlowAlpha),
                0.50f to focusAccent.copy(alpha = 0.85f + 0.15f * confirmGlowAlpha),
                0.75f to visorAccent.copy(alpha = 0.58f + 0.34f * confirmGlowAlpha),
                1.00f to visorAccent.copy(alpha = 0.24f + 0.34f * confirmGlowAlpha)
            )

            val wingInsetPx = with(density) { wingInsetDp.toPx() }
            val bottomBowPx = with(density) { bottomBowDp.toPx() }
            val rimStrokePx = with(density) { (if (confirmGlowAlpha > 0.2f) 1.7.dp else 1.2.dp).toPx() }

            var closeDragAccum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .windowInsetsPadding(topSafeInsets)
                    .wrapContentWidth()
                    .shadow(
                        elevation = 22.dp,
                        shape = visorShape,
                        ambientColor = visorAccent.copy(alpha = 0.46f),
                        spotColor = visorAccent.copy(alpha = 0.58f)
                    )
                    .clip(visorShape)
                    .background(obsidianBaseBrush)
                    .background(consoleTintOverlayBrush)
                    .drawWithContent {
                        drawContent()
                        drawLine(
                            brush = arcDsCrownHairlineBrush,
                            start = Offset(size.width * 0.10f, 1.dp.toPx()),
                            end = Offset(size.width * 0.90f, 1.dp.toPx()),
                            strokeWidth = 1.25.dp.toPx(),
                            cap = StrokeCap.Round
                        )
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
                    .padding(start = 34.dp, end = 34.dp, top = 8.dp, bottom = 11.dp)
                    .testTag("top_page_visor_bar")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Row 1: 5 sculpted spinning obsidian-metal medallions with centered title directly under hovered medallion
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        LauncherHub.entries.forEachIndexed { index, hub ->
                            val isHovered = hub == state.hoveredHub
                            val isCurrent = hub == activeHub
                            val isConfirming = isHovered && state.phase == TopPageVisorPhase.CONFIRMING
                            val showDot = when (hub) {
                                LauncherHub.DOWNLOADS -> hasActiveDownloadsOrScrape
                                LauncherHub.SETTINGS -> hasAppUpdateReady
                                else -> false
                            }
                            val idleAngle = if (reduceMotion) {
                                0f
                            } else {
                                (sharedIdleSpinDeg + index * MEDALLION_PHASE_STAGGER_DEG) % 360f
                            }
                            val totalAngle = idleAngle + if (isConfirming) confirmSpinBoost.value else 0f

                            SpinningPageMedallionSlot(
                                hub = hub,
                                isHovered = isHovered,
                                isCurrentActive = isCurrent,
                                isConfirming = isConfirming,
                                spinAngleDeg = totalAngle,
                                confirmProgress = if (isConfirming) {
                                    (confirmSpinBoost.value / MEDALLION_CONFIRM_SPIN_DEG).coerceIn(0f, 1f)
                                } else {
                                    0f
                                },
                                showStatusDot = showDot,
                                accent = if (isHovered) focusAccent else visorAccent,
                                secondaryAccent = if (isHovered) focusSecondary else visorSecondary,
                                reduceMotion = reduceMotion,
                                onClick = { onSelectHubTouch(hub) }
                            )
                        }
                    }

                    // Row 2: Crisp micro-prompt chin (◀ ▶ / LT RT Move • A Select • B Back)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .testTag("top_page_visor_hint_row")
                    ) {
                        VisorMicroHint(token = "◀ ▶", label = "Move", accent = visorAccent)
                        VisorMicroHint(token = "A", label = "Select", accent = focusAccent)
                        VisorMicroHint(token = "B", label = "Back", accent = LauncherColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpinningPageMedallionSlot(
    hub: LauncherHub,
    isHovered: Boolean,
    isCurrentActive: Boolean,
    isConfirming: Boolean,
    spinAngleDeg: Float,
    confirmProgress: Float,
    showStatusDot: Boolean,
    accent: Color,
    secondaryAccent: Color,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val hubStyle = remember(hub) { ConsolePlatformPalette.forHub(hub) }
    val rimAccent = if (isHovered) accent else hubStyle.primaryAccent
    val rimSecondary = if (isHovered) secondaryAccent else hubStyle.secondaryAccent

    // Confirm peak pulse scales medallion smoothly up to 1.24x mid-spin then settles cleanly.
    val confirmPulse = sin(confirmProgress * Math.PI).toFloat().coerceIn(0f, 1f)
    val baseScale by animateFloatAsState(
        targetValue = when {
            isConfirming -> 1.18f
            isHovered -> 1.15f
            else -> 0.93f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "medallionScale_${hub.name}"
    )
    val effectiveScale = baseScale + (0.08f * confirmPulse)

    val normAngleRad = Math.toRadians((spinAngleDeg % 360f).toDouble())
    val cosA = cos(normAngleRad).toFloat()
    val edgeGlint = abs(sin(normAngleRad)).toFloat()
    val iconUnmirrorSign = if (cosA < 0f) -1f else 1f

    // Fixed-width column slot so neighboring medallions NEVER shift when hover title appears.
    Column(
        modifier = Modifier.width(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 56x56 touch target (>= 48dp accessible minimum) centering the sculpted 48dp obsidian-metal medallion
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag("top_page_visor_hub_${hub.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            // Soft outer console-tinted aura behind hovered / confirming medallion
            if (isHovered || isConfirming) {
                Canvas(modifier = Modifier.size(56.dp)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to rimAccent.copy(alpha = if (isConfirming) 0.48f else 0.30f),
                            0.62f to rimAccent.copy(alpha = if (isConfirming) 0.20f else 0.10f),
                            1.0f to Color.Transparent
                        ),
                        radius = size.minDimension * 0.5f
                    )
                }
            }

            // 3D Y-axis spinning sculpted obsidian-metal medallion disc
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .graphicsLayer {
                        scaleX = effectiveScale
                        scaleY = effectiveScale
                        rotationY = spinAngleDeg
                        cameraDistance = 14f * density
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension * 0.5f
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)

                    // Sculpted obsidian-metal body with dynamic metallic sheen during spin
                    val topSpecAlpha = (0.14f + 0.28f * edgeGlint + 0.24f * confirmPulse).coerceIn(0f, 0.72f)
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF1F2A3C),
                                Color(0xFF121926),
                                Color(0xFF070B12)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        ),
                        radius = radius,
                        center = center
                    )

                    // Moving brushed-metal specular glint sweep across coin face as it rotates
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color.White.copy(alpha = topSpecAlpha),
                            0.55f to rimAccent.copy(alpha = if (isHovered) 0.18f else 0.07f),
                            1.0f to Color.Transparent,
                            center = Offset(
                                x = size.width * (0.32f + 0.36f * sin(normAngleRad).toFloat()),
                                y = size.height * 0.24f
                            ),
                            radius = radius * 1.05f
                        ),
                        radius = radius - 1.dp.toPx(),
                        center = center
                    )

                    // Inner engraved metallic groove ring
                    val innerInset = 4.5.dp.toPx()
                    drawCircle(
                        color = if (isHovered || isConfirming) {
                            rimAccent.copy(alpha = 0.42f + 0.35f * confirmPulse)
                        } else {
                            Color.White.copy(alpha = 0.14f)
                        },
                        radius = radius - innerInset,
                        center = center,
                        style = Stroke(width = 0.9.dp.toPx())
                    )

                    // Glowing console-tinted outer metallic bezel rim
                    val rimWidth = (if (isConfirming) 2.6.dp else if (isHovered) 2.2.dp else 1.35.dp).toPx()
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = if (isHovered || isConfirming) {
                                listOf(
                                    rimAccent,
                                    Color.White.copy(alpha = 0.88f),
                                    rimSecondary,
                                    rimAccent.copy(alpha = 0.72f),
                                    rimAccent
                                )
                            } else {
                                listOf(
                                    Color(0xFF5A6B84).copy(alpha = 0.60f),
                                    rimAccent.copy(alpha = 0.42f + 0.25f * edgeGlint),
                                    Color(0xFF2B3648).copy(alpha = 0.65f),
                                    Color(0xFF5A6B84).copy(alpha = 0.60f)
                                )
                            }
                        ),
                        radius = radius - rimWidth * 0.5f,
                        center = center,
                        style = Stroke(width = rimWidth)
                    )
                }

                // Page icon centered inside medallion (stays visually upright on both faces of spin)
                Icon(
                    imageVector = visorHubIcon(hub),
                    contentDescription = visorShortLabel(hub),
                    tint = when {
                        isConfirming -> Color.White
                        isHovered -> Color.White
                        isCurrentActive -> rimAccent
                        else -> LauncherColors.TextSecondary.copy(alpha = 0.92f)
                    },
                    modifier = Modifier
                        .size(21.dp)
                        .graphicsLayer {
                            scaleX = iconUnmirrorSign
                        }
                )
            }

            // Active hub glowing ArcDS cyan anchor dot beneath the medallion rim
            if (isCurrentActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isHovered) Color.White else ArcDsVisorCyan)
                        .border(0.75.dp, Color(0xFF04070D), CircleShape)
                        .testTag("top_page_visor_active_dot_${hub.name.lowercase()}")
                )
            }

            // Notification dot on Downloads (active queue/scrape) & Settings (app update ready)
            if (showStatusDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(7.5.dp)
                        .clip(CircleShape)
                        .background(
                            if (hub == LauncherHub.SETTINGS) Color(0xFF34D399) else ArcDsVisorCyan
                        )
                        .border(1.dp, Color(0xFF04070D), CircleShape)
                        .testTag("top_page_visor_dot_${hub.name.lowercase()}")
                )
            }
        }

        // Centered hovered page title directly underneath THIS medallion (unbounded so longer titles never clip or shift icons)
        Box(
            modifier = Modifier
                .height(22.dp)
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
                        rimAccent.copy(alpha = 0.34f)
                    } else {
                        Color(0xFF060C18).copy(alpha = 0.88f)
                    },
                    animationSpec = tween(if (reduceMotion) 0 else 150),
                    label = "medallionLabelBg_${hub.name}"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isConfirming) {
                        Color.White.copy(alpha = 0.78f)
                    } else {
                        rimAccent.copy(alpha = 0.56f)
                    },
                    animationSpec = tween(if (reduceMotion) 0 else 150),
                    label = "medallionLabelBorder_${hub.name}"
                )
                Box(
                    modifier = Modifier
                        .wrapContentWidth(unbounded = true)
                        .height(21.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(width = 1.dp, color = pillBorder, shape = CircleShape)
                        .padding(horizontal = 10.dp)
                        .testTag("top_page_visor_label_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = visorShortLabel(hub),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.45.sp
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

@Composable
private fun VisorMicroHint(
    token: String,
    label: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ControllerGlyph(
            button = token,
            tint = accent,
            scale = 0.68f
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp
            ),
            color = LauncherColors.TextSecondary.copy(alpha = 0.86f),
            maxLines = 1,
            softWrap = false
        )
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
