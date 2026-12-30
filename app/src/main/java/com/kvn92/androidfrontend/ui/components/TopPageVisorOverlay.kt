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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
private val ArcDsUpdateEmerald = Color(0xFF22C55E)

private const val MEDALLION_HOVER_SPIN_DEG_PER_SEC = 76f
private const val MEDALLION_CONFIRM_FAST_SPIN_DEG = 720f
private const val MEDALLION_BEVEL_SLICES = 8
private const val MEDALLION_MAX_SMILE_DIP_DP = 7.5f
private const val MEDALLION_STAGGER_STEP_MS = 22L

// Four symmetrical 64-degree broken-arc halo segments centered at 12, 3, 6, and 9 o'clock,
// leaving clean 26-degree magnetic air breaks at the four diagonals (-45°, +45°, +135°, +225°).
private val BROKEN_HALO_SEGMENT_CENTERS_DEG = floatArrayOf(-90f, 0f, 90f, 180f)
private const val BROKEN_HALO_SEGMENT_SWEEP_DEG = 64f

/**
 * Normalizes any continuous spin angle into `[-180f, 180f]` so an un-hovered medallion smoothly
 * settles back to `0f` (flat and facing straight forward) along the shortest angular arc.
 */
internal fun normalizeSignedAngleDeg(angleDeg: Float): Float {
    var rem = angleDeg % 360f
    if (rem > 180f) rem -= 360f
    if (rem < -180f) rem += 360f
    return rem
}

/**
 * Computes the subtle downward smile-arc vertical offset (in `dp`) for a medallion at [slotIndex]
 * across [slotCount] slots (`0dp` at outer edges, dipping smoothly to [maxDipDp] at the center),
 * echoing ArcDS's signature curved category blades.
 */
internal fun computeSmileArcOffsetDp(
    slotIndex: Int,
    slotCount: Int = 5,
    maxDipDp: Float = MEDALLION_MAX_SMILE_DIP_DP
): Float {
    if (slotCount <= 2 || maxDipDp <= 0f) return 0f
    val halfSpan = (slotCount - 1) * 0.5f
    val normalized = ((slotIndex - halfSpan) / halfSpan).coerceIn(-1f, 1f)
    return ((1f - normalized * normalized) * maxDipDp).coerceAtLeast(0f)
}

/**
 * Boxless **ArcDS Jewel-Glass Halo Top Page Medallions** (`START` or top-edge swipe down)
 * for the 5 core hubs (**Library**, **RomM**, **Achievements**, **Downloads**, **Settings**).
 *
 * Visual & Interaction Design (100% unified with ArcDS):
 * - **Pure Black Top-Down Gradient**: Floats cleanly over a multi-stop pure black vignette fade
 *   with zero enclosing visor box and zero controller button-hint clutter.
 * - **Curved Smile-Arc Row (`~64dp` Balanced Footprint)**: Five fixed-pitch slots follow a subtle
 *   downward smile arc echoing ArcDS's curved blades, gliding down smoothly with a quick
 *   micro-staggered medallion pop on open.
 * - **Floating Broken-Arc Magnetic Halo**: Four precision rounded-cap glass/neon arc segments
 *   orbit each circular medallion across a clean levitating air gap with zero mechanical pins.
 * - **3D Jewel-Glass Inner Slab**: Shares the exact diagonal jewel-tone gradient, `1dp` optical
 *   glass rim, diagonal glass sheen, and smooth jewel-tinted 3D bevel side wall of the 3D console
 *   cards, colored by each hub's signature jewel palette.
 * - **Selective 3D Motion & Specular Flash Confirm**: Only the hovered inner jewel disc spins
 *   continuously on its 3D Y-axis (scaling up prominently while unfocused neighbors stay flat,
 *   still, and compact at `0°`); pressing `A` (or tapping) fires a fast `720°` spin burst with a
 *   bright diagonal specular flash before closing.
 * - **Pill-Free Space Grotesk Title & Glowing Dots**: Shows clean floating Space Grotesk ExtraBold
 *   text under the hovered medallion only, a glowing `#38BDF8` cyan anchor dot under the currently
 *   active page, and crisp glowing corner status dots for active downloads/scraping or updates.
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

    // Subtle auto-hiding top-edge grabber hairline when hidden.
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
        // Pure black top-down gradient fade (tap outside or swipe up cancels cleanly; no visor box).
        AnimatedVisibility(
            visible = state.isVisible,
            enter = fadeIn(tween(durationMillis = if (reduceMotion) 60 else 210, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = if (reduceMotion) 60 else 250, easing = FastOutSlowInEasing))
        ) {
            var backdropSwipeUpAccum by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.94f),
                            0.36f to Color.Black.copy(alpha = 0.78f),
                            0.68f to Color.Black.copy(alpha = 0.40f),
                            0.88f to Color.Black.copy(alpha = 0.12f),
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

        // Floating 5-Medallion Smile-Arc Row (top-down glide + quick per-slot staggered pop).
        AnimatedVisibility(
            visible = state.isVisible,
            enter = if (reduceMotion) {
                fadeIn(tween(80))
            } else {
                slideInVertically(
                    animationSpec = tween(durationMillis = 235, easing = FastOutSlowInEasing),
                    initialOffsetY = { -(it * 0.85f).toInt() }
                ) + fadeIn(tween(durationMillis = 175, easing = FastOutSlowInEasing))
            },
            exit = if (reduceMotion) {
                fadeOut(tween(80))
            } else {
                slideOutVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    targetOffsetY = { -(it * 1.05f).toInt() }
                ) + fadeOut(tween(durationMillis = 210, easing = FastOutSlowInEasing))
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
                    .padding(top = 10.dp, bottom = 10.dp, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                // Balanced ~64dp outer halo footprint on handheld landscape, scaling gracefully on
                // narrower screens while always preserving >= 52dp (>= 48dp M3) touch targets.
                val availableRowWidth = (maxWidth - 8.dp).coerceAtLeast(296.dp)
                val slotSpacing = if (availableRowWidth >= 480.dp) 12.dp else 5.dp
                val slotWidth = ((availableRowWidth - slotSpacing * 4) / 5f).coerceIn(54.dp, 82.dp)
                val touchTargetSize = (slotWidth - 6.dp).coerceIn(52.dp, 72.dp)
                val outerHaloSize = (touchTargetSize - 8.dp).coerceIn(48.dp, 64.dp)

                val hubs = LauncherHub.entries
                Row(
                    horizontalArrangement = Arrangement.spacedBy(slotSpacing),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .wrapContentWidth()
                        .testTag("top_page_visor_bar")
                ) {
                    hubs.forEachIndexed { index, hub ->
                        val isHovered = hub == state.hoveredHub
                        val isCurrent = hub == activeHub
                        val isConfirming = isHovered && state.phase == TopPageVisorPhase.CONFIRMING
                        val showDot = when (hub) {
                            LauncherHub.DOWNLOADS -> hasActiveDownloadsOrScrape
                            LauncherHub.SETTINGS -> hasAppUpdateReady
                            else -> false
                        }
                        val smileDipDp = computeSmileArcOffsetDp(
                            slotIndex = index,
                            slotCount = hubs.size
                        ).dp

                        JewelGlassHaloMedallionSlot(
                            slotIndex = index,
                            hub = hub,
                            isVisorOpen = state.isVisible,
                            isHovered = isHovered,
                            isCurrentActive = isCurrent,
                            isConfirming = isConfirming,
                            confirmSpinToken = state.confirmSpinToken,
                            showStatusDot = showDot,
                            smileOffsetY = smileDipDp,
                            slotWidth = slotWidth,
                            touchTargetSize = touchTargetSize,
                            outerHaloSize = outerHaloSize,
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
private fun JewelGlassHaloMedallionSlot(
    slotIndex: Int,
    hub: LauncherHub,
    isVisorOpen: Boolean,
    isHovered: Boolean,
    isCurrentActive: Boolean,
    isConfirming: Boolean,
    confirmSpinToken: Long,
    showStatusDot: Boolean,
    smileOffsetY: Dp,
    slotWidth: Dp,
    touchTargetSize: Dp,
    outerHaloSize: Dp,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    // Each hub uses its signature jewel palette from ConsolePlatformPalette.
    val hubStyle = remember(hub) { ConsolePlatformPalette.forHub(hub) }
    val primaryAccent = hubStyle.primaryAccent
    val secondaryAccent = hubStyle.secondaryAccent

    // Quick micro-staggered pop when the bar opens.
    val entrancePop = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(isVisorOpen, reduceMotion) {
        if (!isVisorOpen) {
            entrancePop.snapTo(if (reduceMotion) 1f else 0f)
        } else if (reduceMotion) {
            entrancePop.snapTo(1f)
        } else {
            entrancePop.snapTo(0f)
            delay(slotIndex * MEDALLION_STAGGER_STEP_MS)
            entrancePop.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing)
            )
        }
    }

    // Per-medallion 3D Y-axis rotation controller:
    // - Hovered: smooth continuous 3D Y-axis spin inside stationary broken-arc halo.
    // - Confirming: fast 720-degree spin burst + diagonal specular flash sweep.
    // - Unfocused: smoothly settles along shortest arc to 0° (flat & completely still).
    var spinAngleDeg by remember { mutableFloatStateOf(0f) }
    var confirmProgress by remember { mutableFloatStateOf(0f) }
    val spinAnimator = remember { Animatable(0f) }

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
                spinAnimator.snapTo(0f)
                spinAnimator.animateTo(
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
                    spinAnimator.snapTo(signedRestOffset)
                    spinAnimator.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                    ) {
                        spinAngleDeg = value
                    }
                }
                spinAngleDeg = 0f
            }
        }
    }

    val confirmPulse = sin(confirmProgress * PI).toFloat().coerceIn(0f, 1f)

    // Noticeable hovered scale-up while unfocused neighbors stay compact inside fixed-pitch slots.
    val focusScale by animateFloatAsState(
        targetValue = when {
            isConfirming -> 1.16f
            isHovered -> 1.13f
            else -> 0.88f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 190, easing = FastOutSlowInEasing),
        label = "jewelMedallionScale_${hub.name}"
    )
    val haloIntensity by animateFloatAsState(
        targetValue = when {
            isConfirming -> 1.0f
            isHovered -> 0.92f
            isCurrentActive -> 0.48f
            else -> 0.28f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180, easing = LinearEasing),
        label = "jewelHaloIntensity_${hub.name}"
    )

    // Jewel-slab color tokens shared directly with the 3D console cards.
    val jewelSaturation = if (isHovered || isConfirming) 1.0f else 0.76f
    val (jewelTopLeft, jewelCenterCore, jewelBottomRight) = remember(primaryAccent, secondaryAccent, jewelSaturation) {
        VerticalCarouselMath.computeJewelCardGradientColors(
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent,
            saturation = jewelSaturation
        )
    }
    val bevelBaseColor = remember(primaryAccent, secondaryAccent) {
        VerticalCarouselMath.computeJewelBevelBaseColor(primaryAccent, secondaryAccent)
    }

    val popFactor = entrancePop.value
    val entranceScale = 0.82f + 0.18f * popFactor
    val effectiveScale = (focusScale + 0.05f * confirmPulse) * entranceScale

    val normAngleRad = Math.toRadians((spinAngleDeg % 360f).toDouble())
    val sinA = sin(normAngleRad).toFloat()
    val cosA = cos(normAngleRad).toFloat()
    val edgeVisibility = abs(sinA)
    val iconUnmirrorSign = if (cosA < 0f) -1f else 1f

    // Clean levitating magnetic air gap (~4.5dp) between the 64dp outer broken-arc halo and ~48.5dp inner jewel slab.
    val innerJewelSize = outerHaloSize * 0.76f
    val iconSize = (innerJewelSize * 0.47f).coerceIn(20.dp, 24.dp)
    val density = LocalDensity.current
    val frontFaceOffsetPx = with(density) { 2.4.dp.toPx() } * sinA
    val circleClipPath = remember { Path() }

    Column(
        modifier = Modifier
            .width(slotWidth)
            .offset(y = smileOffsetY)
            .graphicsLayer {
                alpha = popFactor.coerceIn(0f, 1f)
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(touchTargetSize)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag("top_page_visor_hub_${hub.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            // Soft hub-jewel ambient bloom behind hovered / confirming medallion
            if (isHovered || isConfirming) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to primaryAccent.copy(alpha = if (isConfirming) 0.48f else 0.30f),
                            0.62f to secondaryAccent.copy(alpha = if (isConfirming) 0.22f else 0.11f),
                            1.0f to Color.Transparent
                        ),
                        radius = size.minDimension * 0.5f
                    )
                }
            }

            // Medallion Assembly (stationary broken-arc halo + clean air gap + spinning 3D jewel slab)
            Box(
                modifier = Modifier
                    .size(outerHaloSize)
                    .graphicsLayer {
                        scaleX = effectiveScale
                        scaleY = effectiveScale
                    },
                contentAlignment = Alignment.Center
            ) {
                // LAYER 1: Stationary Floating Broken-Arc Magnetic Halo (zero mechanical pins)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = (if (isHovered || isConfirming) 2.2.dp else 1.5.dp).toPx()
                    val glowStrokePx = 5.0.dp.toPx()
                    val arcInset = strokePx * 0.5f + 1.2.dp.toPx()
                    val arcTopLeft = Offset(arcInset, arcInset)
                    val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)

                    val arcBrush = Brush.sweepGradient(
                        colors = if (isHovered || isConfirming) {
                            listOf(
                                primaryAccent,
                                Color.White.copy(alpha = 0.92f),
                                secondaryAccent,
                                primaryAccent.copy(alpha = 0.88f),
                                primaryAccent
                            )
                        } else {
                            listOf(
                                primaryAccent.copy(alpha = 0.26f + 0.34f * haloIntensity),
                                LauncherColors.GlassRimLight.copy(alpha = 0.24f + 0.20f * haloIntensity),
                                secondaryAccent.copy(alpha = 0.22f + 0.30f * haloIntensity),
                                primaryAccent.copy(alpha = 0.26f + 0.34f * haloIntensity)
                            )
                        }
                    )

                    for (centerDeg in BROKEN_HALO_SEGMENT_CENTERS_DEG) {
                        val startDeg = centerDeg - BROKEN_HALO_SEGMENT_SWEEP_DEG * 0.5f
                        if (isHovered || isConfirming) {
                            drawArc(
                                color = primaryAccent.copy(alpha = 0.22f + 0.24f * confirmPulse),
                                startAngle = startDeg,
                                sweepAngle = BROKEN_HALO_SEGMENT_SWEEP_DEG,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = glowStrokePx, cap = StrokeCap.Round)
                            )
                        }
                        drawArc(
                            brush = arcBrush,
                            startAngle = startDeg,
                            sweepAngle = BROKEN_HALO_SEGMENT_SWEEP_DEG,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }

                    // Crisp glowing corner status dot nestled cleanly in the top-right (-45°) halo air break
                    if (showStatusDot) {
                        val dotAngleRad = Math.toRadians(-45.0)
                        val orbitRadius = arcSize.minDimension * 0.5f
                        val dotCenter = Offset(
                            x = size.width * 0.5f + cos(dotAngleRad).toFloat() * orbitRadius,
                            y = size.height * 0.5f + sin(dotAngleRad).toFloat() * orbitRadius
                        )
                        val badgeColor = if (hub == LauncherHub.SETTINGS) ArcDsUpdateEmerald else ArcDsVisorCyan
                        drawCircle(
                            color = badgeColor.copy(alpha = 0.38f),
                            radius = 5.6.dp.toPx(),
                            center = dotCenter
                        )
                        drawCircle(
                            color = Color(0xFF04070D),
                            radius = 4.1.dp.toPx(),
                            center = dotCenter
                        )
                        drawCircle(
                            color = badgeColor,
                            radius = 3.0.dp.toPx(),
                            center = dotCenter
                        )
                    }
                }

                // Semantic testTag anchor for active corner status badge (Downloads / Settings update)
                if (showStatusDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 4.dp, end = 4.dp)
                            .size(7.dp)
                            .testTag("top_page_visor_dot_${hub.name.lowercase()}")
                    )
                }

                // LAYER 2: Smooth Jewel-Tinted 3D Bevel Side Wall (matching 3D console slabs; zero coin teeth)
                if (edgeVisibility > 0.015f) {
                    Canvas(modifier = Modifier.size(innerJewelSize)) {
                        val radius = size.minDimension * 0.5f
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val halfThicknessPx = 2.6.dp.toPx()
                        val faceWidthScale = abs(cosA).coerceAtLeast(0.055f)
                        val ellipseWidth = (radius * 2f * faceWidthScale).coerceAtLeast(2.0.dp.toPx())
                        val ellipseHeight = radius * 2f

                        val bevelSheenBrush = Brush.verticalGradient(
                            0.00f to bevelBaseColor,
                            0.18f to primaryAccent.copy(alpha = 0.56f + 0.24f * confirmPulse),
                            0.50f to Color.White.copy(alpha = 0.32f + 0.30f * confirmPulse),
                            0.82f to secondaryAccent.copy(alpha = 0.44f),
                            1.00f to bevelBaseColor
                        )
                        val seamHighlightBrush = Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.22f to Color.White.copy(alpha = 0.36f * edgeVisibility),
                            0.50f to Color.White.copy(alpha = (0.86f * edgeVisibility + 0.14f * confirmPulse).coerceAtMost(1f)),
                            0.78f to primaryAccent.copy(alpha = 0.52f * edgeVisibility),
                            1.00f to Color.Transparent
                        )

                        for (slice in 0..MEDALLION_BEVEL_SLICES) {
                            val frac = (slice.toFloat() / MEDALLION_BEVEL_SLICES.toFloat()) * 2f - 1f
                            val sliceCenterX = center.x - (frac * halfThicknessPx * sinA)
                            val topLeft = Offset(sliceCenterX - ellipseWidth * 0.5f, center.y - radius)
                            val ovalSize = Size(ellipseWidth, ellipseHeight)
                            drawOval(
                                color = bevelBaseColor,
                                topLeft = topLeft,
                                size = ovalSize
                            )
                            drawOval(
                                brush = bevelSheenBrush,
                                topLeft = topLeft,
                                size = ovalSize
                            )
                        }

                        // Smooth optical glass rear-bevel seam catchlight
                        val backCenterX = center.x - halfThicknessPx * sinA
                        drawOval(
                            brush = seamHighlightBrush,
                            topLeft = Offset(backCenterX - ellipseWidth * 0.5f, center.y - radius),
                            size = Size(ellipseWidth, ellipseHeight),
                            style = Stroke(width = 1.0.dp.toPx())
                        )
                    }
                }

                // LAYER 3: 3D Spinning Circular Jewel-Glass Slab + Specular Sheen + Upright Glowing Icon
                Box(
                    modifier = Modifier
                        .size(innerJewelSize)
                        .graphicsLayer {
                            translationX = frontFaceOffsetPx
                            rotationY = spinAngleDeg
                            cameraDistance = 12.5f * this.density
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val radius = size.minDimension * 0.5f
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)

                        // Full-bleed 3-stop diagonal jewel-tone slab gradient matching 3D console cards
                        drawCircle(
                            brush = Brush.linearGradient(
                                0.00f to jewelTopLeft,
                                0.52f to jewelCenterCore,
                                1.00f to jewelBottomRight,
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height)
                            ),
                            radius = radius,
                            center = center
                        )

                        // Clipped diagonal optical glass catchlight + confirm specular flash sweep
                        circleClipPath.reset()
                        circleClipPath.addOval(Rect(0f, 0f, size.width, size.height))
                        clipPath(circleClipPath) {
                            // Top-left studio glass sheen shifting gently with 3D spin angle
                            val sheenShift = size.width * 0.16f * sinA
                            drawCircle(
                                brush = Brush.linearGradient(
                                    0.00f to Color.White.copy(alpha = if (isHovered || isConfirming) 0.30f else 0.16f),
                                    0.36f to Color.White.copy(alpha = if (isHovered || isConfirming) 0.10f else 0.05f),
                                    0.62f to Color.Transparent,
                                    1.00f to Color.Black.copy(alpha = 0.22f),
                                    start = Offset(sheenShift, 0f),
                                    end = Offset(size.width + sheenShift, size.height)
                                ),
                                radius = radius,
                                center = center
                            )

                            // Soft center contrast vignette + hub-jewel glow behind white vector icon
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.00f to Color.Black.copy(alpha = 0.24f),
                                    0.58f to primaryAccent.copy(alpha = if (isHovered || isConfirming) 0.22f else 0.08f),
                                    1.00f to Color.Transparent,
                                    center = center,
                                    radius = radius * 0.72f
                                ),
                                radius = radius * 0.72f,
                                center = center
                            )

                            // Fast diagonal specular flash band sweeping across the glass face on A / Tap confirm
                            if (confirmProgress > 0.01f && confirmProgress < 0.99f) {
                                val sweepSpan = size.width * 2.2f
                                val flashOffset = -size.width * 0.6f + sweepSpan * confirmProgress
                                drawLine(
                                    brush = Brush.linearGradient(
                                        0.0f to Color.Transparent,
                                        0.5f to Color.White.copy(alpha = (0.82f * confirmPulse).coerceIn(0f, 0.9f)),
                                        1.0f to Color.Transparent,
                                        start = Offset(flashOffset - size.width * 0.28f, flashOffset - size.height * 0.28f),
                                        end = Offset(flashOffset + size.width * 0.28f, flashOffset + size.height * 0.28f)
                                    ),
                                    start = Offset(flashOffset - size.width * 0.5f, size.height + 8.dp.toPx()),
                                    end = Offset(flashOffset + size.width * 0.5f, -8.dp.toPx()),
                                    strokeWidth = size.width * 0.42f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // Crisp 1dp ArcDS optical glass rim (white catchlight -> hub primary -> hub secondary)
                        val rimWidthPx = (if (isConfirming) 1.7.dp else if (isHovered) 1.35.dp else 1.0.dp).toPx()
                        drawCircle(
                            brush = Brush.linearGradient(
                                0.00f to Color.White.copy(alpha = if (isHovered || isConfirming) 0.94f else 0.52f),
                                0.46f to primaryAccent.copy(alpha = if (isHovered || isConfirming) 0.95f else 0.60f),
                                1.00f to secondaryAccent.copy(alpha = if (isHovered || isConfirming) 0.86f else 0.46f),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height)
                            ),
                            radius = radius - rimWidthPx * 0.5f,
                            center = center,
                            style = Stroke(width = rimWidthPx)
                        )
                    }

                    // Soft dark optical drop-glow shadow behind glyph so white icons stay razor-sharp
                    // on bright jewel palettes (such as Trophy Gold and Sky-Cyan).
                    Icon(
                        imageVector = visorHubIcon(hub),
                        contentDescription = null,
                        tint = Color.Black.copy(alpha = 0.44f),
                        modifier = Modifier
                            .size(iconSize)
                            .offset(y = 1.dp)
                            .graphicsLayer {
                                scaleX = iconUnmirrorSign * 1.06f
                                scaleY = 1.06f
                            }
                    )

                    // Crisp filled vector glyph kept upright and un-mirrored on both 3D faces
                    Icon(
                        imageVector = visorHubIcon(hub),
                        contentDescription = visorShortLabel(hub),
                        tint = if (isHovered || isConfirming) {
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.92f)
                        },
                        modifier = Modifier
                            .size(iconSize)
                            .graphicsLayer {
                                scaleX = iconUnmirrorSign
                            }
                    )
                }
            }
        }

        // Glowing electric-cyan (#38BDF8) anchor dot tucked beneath the currently active page
        Box(
            modifier = Modifier.height(9.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isCurrentActive) {
                Canvas(
                    modifier = Modifier
                        .size(10.dp)
                        .testTag("top_page_visor_active_dot_${hub.name.lowercase()}")
                ) {
                    val dotCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                    drawCircle(
                        color = ArcDsVisorCyan.copy(alpha = 0.42f),
                        radius = 4.8.dp.toPx(),
                        center = dotCenter
                    )
                    drawCircle(
                        color = if (isConfirming) Color.White else ArcDsVisorCyan,
                        radius = 2.6.dp.toPx(),
                        center = dotCenter
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(1.dp))
            }
        }

        // Clean pill-free floating Space Grotesk ExtraBold title beneath the hovered medallion ONLY
        Box(
            modifier = Modifier
                .height(22.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isHovered,
                enter = if (reduceMotion) {
                    fadeIn(tween(60))
                } else {
                    fadeIn(tween(135, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.90f, animationSpec = tween(145, easing = FastOutSlowInEasing))
                },
                exit = if (reduceMotion) {
                    fadeOut(tween(40))
                } else {
                    fadeOut(tween(85)) + scaleOut(targetScale = 0.92f, animationSpec = tween(85))
                }
            ) {
                val labelColor by animateColorAsState(
                    targetValue = if (isConfirming) Color.White else LauncherColors.TextPrimary,
                    animationSpec = tween(if (reduceMotion) 0 else 140),
                    label = "medallionFloatingTitleColor_${hub.name}"
                )
                Box(
                    modifier = Modifier
                        .wrapContentWidth(unbounded = true)
                        .padding(horizontal = 4.dp)
                        .testTag("top_page_visor_label_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = visorShortLabel(hub),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp,
                            letterSpacing = 0.5.sp,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.92f),
                                offset = Offset(0f, 2f),
                                blurRadius = 8f
                            )
                        ),
                        color = labelColor,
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
