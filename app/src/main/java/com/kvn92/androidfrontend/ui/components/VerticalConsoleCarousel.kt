package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Orientation of the unified axis-symmetric 7-card curved 3D drum console carousel:
 * - [VERTICAL]: Single Screen Mode (full-height 55% left vertical 16:10 7-card 3D drum + 45% right details).
 * - [HORIZONTAL]: Dual Screen Mode Top Screen (full-bleed horizontal 4:3 7-card 3D drum).
 */
enum class ConsoleCarouselOrientation {
    VERTICAL,
    HORIZONTAL
}

/**
 * Visible item entry emitted by [VerticalCarouselMath.visibleSlots].
 */
data class VerticalCarouselSlot(
    val index: Int,
    val offset: Float
)

data class CarouselKinematicsState(
    val position: Float,
    val velocity: Float
)

/**
 * Pure-Kotlin axis-unified 7-card (3 per side) curved 3D drum geometry shared identically by
 * Single-Screen Vertical (`rotationX`, Y translation) and Dual-Screen Horizontal (`rotationY`, X translation):
 * - Subtle, natural `3.80x` camera perspective eliminating wide-angle corner distortion
 * - Oversized 3D frustum bleed padding (`frustumBleedPadPx`) around every card's `RenderNode` so
 *   perspective-expanded inner corners and extruded beveled walls never touch a layer buffer boundary
 * - Curved 3D drum tilt progression (`0°` hero -> `±38°` 1st -> `±50°` 2nd -> `±60°` 3rd -> `±65°` outer)
 * - Sleek medium 3D beveled side wall (`8.5.dp` on `±1`) that tapers cleanly outward (`6.0.dp` on `±2`, `4.0.dp` on `±3`)
 * - Phase-exact zero-overlap clear air gap (`14.dp`) between center (`0`) and 1st neighbor (`±1`) across all scroll phases
 * - Generous half-card tucked peeks (`58%` on `±2`, `55%` on `±3`) solved so `±1` and `±2` sit cleanly inside the
 *   screen while the 3rd outer card (`±3`) bleeds softly across the true physical bezel (`4.5%` edge feather)
 * - 100% solid opaque resting cards (`-3..+3`, `alpha = 1.0f`) with progressive dark surface shading (`0% -> 50%`).
 * Zero Android/Compose dependencies for direct JVM testing.
 */
object VerticalCarouselMath {
    const val CARD_ASPECT_RATIO = 16f / 10f
    const val HORIZONTAL_CARD_ASPECT_RATIO = 4f / 3f

    // Half-window of 4 slots with 3.88f cutoff renders exact 7 cards (-3..+3) at rest
    // and smoothly glides incoming/outgoing 4th transition cards in/out from behind ±3.
    const val MAX_VISIBLE_OFFSET = 4
    const val VISIBLE_SLOT_CUTOFF = 3.88f

    // Calibrated natural 3.80x perspective (~8-12% inner-edge flare, zero fisheye distortion)
    const val CAMERA_DISTANCE_CARD_HEIGHT_FACTOR = 3.80f
    const val SKIA_CAMERA_UNIT_PX = 72f

    // Curved 3D cylindrical drum tilt progression (tilting steeper further out)
    const val DRUM_ROTATION_1_DEGREES = 38f
    const val DRUM_ROTATION_2_DEGREES = 50f
    const val DRUM_ROTATION_3_DEGREES = 60f
    const val DRUM_ROTATION_OUTER_DEGREES = 65f
    const val MAX_ROTATION_X_DEGREES = 72f

    // 7-card scale hierarchy: commanding large center hero (1.28x) while unfocused cards keep their exact size
    const val HERO_SCALE = 1.28f
    const val NEIGHBOR_SCALE = 0.74f
    const val OUTER_2_SCALE = 0.60f
    const val OUTER_3_SCALE = 0.48f
    const val OUTER_4_SCALE = 0.40f
    const val MIN_OUTER_SCALE = 0.36f

    // Sleek medium 3D bevel wall peaking on ±1 (8.5.dp) and tapering on steeper outer cards
    const val MAX_SLAB_THICKNESS_DP = 8.5f
    const val OUTER_2_SLAB_THICKNESS_DP = 6.0f
    const val OUTER_3_SLAB_THICKNESS_DP = 4.0f
    const val OUTER_4_SLAB_THICKNESS_DP = 2.5f
    const val RESTING_HERO_SLAB_DP = 3.0f

    // Guaranteed clear gap around center hero + generous half-card tucked peeks on ±2 and ±3
    const val Z_SAFETY_MARGIN_DP = 6f
    const val CENTER_NEIGHBOR_GAP_DP = 14f
    const val OUTER_QUEUE_GAP_DP = 18f
    const val OUTER_2_PEEK_FRACTION = 0.58f
    const val OUTER_3_PEEK_FRACTION = 0.55f
    const val OUTER_4_PEEK_FRACTION = 0.36f

    // Framing solver targets calibrated for HERO_SCALE = 1.28f so unfocused cards stay the exact same size
    // while ±1 and ±2 stay cleanly inside (<= 92% span) and ±3 bleeds softly across the bezel (<= 112% span)
    const val TARGET_SEVEN_CARD_BLEED_SPAN_FRACTION = 1.12f
    const val MAX_FIVE_CARD_INNER_SPAN_FRACTION = 0.92f
    const val SAFE_CROSS_AXIS_SPAN_FRACTION = 0.92f

    // Per-side 3D frustum bleed margin ratio around each card's RenderNode so near corners NEVER clip
    const val FRUSTUM_BLEED_CARD_FACTOR = 0.32f
    const val FRUSTUM_BLEED_EXTRA_DP = 14f

    // Shadowbox inner hardware parallax & neighbor desaturation bloom
    const val MAX_INNER_PARALLAX_DP = 6.5f
    const val NEIGHBOR_1_SATURATION = 0.72f
    const val NEIGHBOR_2_SATURATION = 0.56f
    const val NEIGHBOR_3_SATURATION = 0.42f
    const val NEIGHBOR_SATURATION = NEIGHBOR_3_SATURATION
    const val SATURATION_QUANTIZATION_STEPS = 12

    // Silky critically-damped glide (zeta = 1.0, zero overshoot bounce, zero stop stutter)
    const val CRITICALLY_DAMPED_OMEGA = 12.0f
    const val SETTLE_VELOCITY_EPSILON = 0.002f
    const val SETTLE_LERP_FACTOR = 0.115f
    const val SETTLE_SNAP_EPSILON = 0.0004f
    private const val NANOS_PER_60HZ_FRAME = 16_666_667f

    // Solid opaque resting cards (-3..+3) with progressive dark shading + behind-3rd-card dissolve
    const val SOLID_OPAQUE_MAX_OFFSET = 3.08f
    const val OUTER_DISSOLVE_OFFSET = 3.82f
    const val MAX_SHADE_SCRIM_ALPHA = 0.56f
    const val EDGE_FADE_START_STOP = 0.045f
    const val EDGE_FADE_END_STOP = 0.955f
    const val VERTICAL_FADE_TOP_STOP = EDGE_FADE_START_STOP
    const val VERTICAL_FADE_BOTTOM_STOP = EDGE_FADE_END_STOP

    fun wrapIndex(index: Int, count: Int): Int {
        if (count <= 0) return 0
        val mod = index % count
        return if (mod < 0) mod + count else mod
    }

    fun stepIndex(currentIndex: Int, delta: Int, count: Int): Int {
        if (count <= 1) return 0
        return wrapIndex(wrapIndex(currentIndex, count) + delta, count)
    }

    fun landingStepDelta(
        command: com.kvn92.androidfrontend.core.input.ControllerCommand,
        isSingleScreenMode: Boolean
    ): Int? = if (isSingleScreenMode) {
        when (command) {
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_UP,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_UP -> -1
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_DOWN,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_DOWN -> +1
            else -> null
        }
    } else {
        when (command) {
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_LEFT,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_LEFT -> -1
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_RIGHT,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_RIGHT -> +1
            else -> null
        }
    }

    fun shortestCircularOffset(itemIndex: Int, visualPosition: Float, count: Int): Float {
        if (count <= 1) return 0f
        val safeItem = wrapIndex(itemIndex, count).toFloat()
        val rawMod = visualPosition % count.toFloat()
        val wrappedPos = if (rawMod < 0f) rawMod + count.toFloat() else rawMod
        var offset = safeItem - wrappedPos
        val half = count * 0.5f
        if (offset > half) offset -= count.toFloat()
        if (offset < -half) offset += count.toFloat()
        return offset
    }

    /**
     * Returns unique visible item slots around [visualPosition]:
     * - For catalogs `>= 7`, emits **7 resting cards** (`-3, -2, -1, 0, +1, +2, +3`) at integer rest positions,
     *   plus the incoming/outgoing transition card (`|offset| <= 3.88f`) during fractional scrolling.
     * - For smaller catalogs (`< 7`), emits each unique item once without duplication.
     */
    fun visibleSlots(
        visualPosition: Float,
        count: Int,
        maxHalfWindow: Int = MAX_VISIBLE_OFFSET
    ): List<VerticalCarouselSlot> {
        if (count <= 0) return emptyList()
        val window = maxHalfWindow.coerceIn(1, 5)
        val cutoff = minOf(VISIBLE_SLOT_CUTOFF, window.toFloat() + 0.65f)
        if (count <= window * 2 + 1) {
            val result = ArrayList<VerticalCarouselSlot>(count)
            for (i in 0 until count) {
                val offset = shortestCircularOffset(i, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    result += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return result
        }
        val center = wrapIndex(visualPosition.roundToInt(), count)
        val seen = HashSet<Int>(window * 2 + 1)
        val result = ArrayList<VerticalCarouselSlot>(window * 2 + 1)
        for (delta in -window..window) {
            val idx = wrapIndex(center + delta, count)
            if (seen.add(idx)) {
                val offset = shortestCircularOffset(idx, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    result += VerticalCarouselSlot(index = idx, offset = offset)
                }
            }
        }
        return result
    }

    fun cameraDistancePx(primaryCardSpanPx: Float): Float =
        (CAMERA_DISTANCE_CARD_HEIGHT_FACTOR * primaryCardSpanPx).coerceAtLeast(220f)

    fun composeCameraDistance(primaryCardSpanPx: Float): Float =
        (cameraDistancePx(primaryCardSpanPx) / SKIA_CAMERA_UNIT_PX).coerceAtLeast(5f)

    /**
     * Per-side transparent 3D frustum bleed padding around a card's `RenderNode` so perspective-magnified
     * near corners, extruded beveled walls, and drop shadows sit strictly inside positive `(0..paddedSize)` bounds.
     */
    fun frustumBleedPadPx(
        cardAxisSpanPx: Float,
        maxThicknessPx: Float,
        extraMarginPx: Float
    ): Float = (cardAxisSpanPx * FRUSTUM_BLEED_CARD_FACTOR + maxThicknessPx + extraMarginPx).coerceAtLeast(24f)

    /**
     * Maximum cross-axis half-overhang (beyond flat `0.5 * secondarySpan`) produced by 3D perspective flare
     * at [offset], used to verify frustum bleed containment in unit tests.
     */
    fun crossAxisPerspectiveOverhangPx(
        offset: Float,
        primaryCardSpanPx: Float,
        secondaryCardSpanPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion) return 0f
        val safePrimary = primaryCardSpanPx.coerceAtLeast(1f)
        val camDist = cameraDistancePx(safePrimary)
        val thetaRad = foldAngleMagnitudeDegrees(abs(offset)) * (PI.toFloat() / 180f)
        val localHalfZ = 0.5f * safePrimary * sin(thetaRad)
        val mag = camDist / (camDist - localHalfZ).coerceAtLeast(camDist * 0.45f)
        return ((mag - 1f).coerceAtLeast(0f)) * 0.5f * secondaryCardSpanPx
    }

    /**
     * Exact analytical critically-damped harmonic settle (`zeta = 1.0`, zero overshoot) shared
     * identically by Horizontal and Vertical 3D console carousels. Preserves incoming touch-fling
     * and continuous held-scroll velocity cleanly down to exact integer rest.
     */
    fun stepCriticallyDampedSettle(
        currentPos: Float,
        currentVelocity: Float,
        targetPos: Float,
        dtSec: Float,
        omega: Float = CRITICALLY_DAMPED_OMEGA
    ): CarouselKinematicsState {
        val safeDt = dtSec.coerceIn(0.001f, 0.05f)
        val x0 = currentPos - targetPos
        if (abs(x0) <= SETTLE_SNAP_EPSILON && abs(currentVelocity) <= SETTLE_VELOCITY_EPSILON) {
            return CarouselKinematicsState(position = targetPos, velocity = 0f)
        }
        // Zero-overshoot velocity envelope for critically damped oscillator:
        // keep velocity directed toward target within [0, omega * |x0|].
        val clampedV0 = when {
            x0 > 0f -> currentVelocity.coerceIn(-omega * x0, 0f)
            x0 < 0f -> currentVelocity.coerceIn(0f, -omega * x0)
            else -> 0f
        }
        val decay = exp(-omega * safeDt)
        val c2 = clampedV0 + omega * x0
        val nextPos = targetPos + (x0 + c2 * safeDt) * decay
        val nextVel = (clampedV0 - c2 * omega * safeDt) * decay
        return if (abs(nextPos - targetPos) <= SETTLE_SNAP_EPSILON && abs(nextVel) <= SETTLE_VELOCITY_EPSILON) {
            CarouselKinematicsState(position = targetPos, velocity = 0f)
        } else {
            CarouselKinematicsState(position = nextPos, velocity = nextVel)
        }
    }

    fun stepExponentialSettle(
        currentPos: Float,
        targetPos: Float,
        dtFrames: Float = 1f
    ): Float {
        val diff = targetPos - currentPos
        if (abs(diff) <= SETTLE_SNAP_EPSILON) return targetPos
        val clampedFrames = dtFrames.coerceIn(0.2f, 3f)
        val factor = if (abs(clampedFrames - 1f) < 0.001f) {
            SETTLE_LERP_FACTOR
        } else {
            1f - (1f - SETTLE_LERP_FACTOR).pow(clampedFrames)
        }
        val next = currentPos + diff * factor
        return if (abs(targetPos - next) <= SETTLE_SNAP_EPSILON) targetPos else next
    }

    fun dtNanosToFrames(dtNanos: Long): Float {
        if (dtNanos <= 0L) return 1f
        return (dtNanos.toFloat() / NANOS_PER_60HZ_FRAME).coerceIn(0.2f, 3f)
    }

    fun dtNanosToSeconds(dtNanos: Long): Float {
        if (dtNanos <= 0L) return 1f / 60f
        return (dtNanos.toFloat() / 1_000_000_000f).coerceIn(0.001f, 0.05f)
    }

    internal fun smoothStep01(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    /**
     * Monotonic curved 3D drum angle progression:
     * `0°` (center) -> `38°` (±1) -> `50°` (±2) -> `60°` (±3) -> `65°` (±4).
     */
    private fun foldAngleMagnitudeDegrees(absOffset: Float): Float {
        if (absOffset < 0.0001f) return 0f
        val magnitude = when {
            absOffset <= 1f -> DRUM_ROTATION_1_DEGREES * sin(absOffset * (PI.toFloat() * 0.5f))
            absOffset <= 2f -> DRUM_ROTATION_1_DEGREES +
                (DRUM_ROTATION_2_DEGREES - DRUM_ROTATION_1_DEGREES) * smoothStep01(absOffset - 1f)
            absOffset <= 3f -> DRUM_ROTATION_2_DEGREES +
                (DRUM_ROTATION_3_DEGREES - DRUM_ROTATION_2_DEGREES) * smoothStep01(absOffset - 2f)
            else -> DRUM_ROTATION_3_DEGREES +
                (DRUM_ROTATION_OUTER_DEGREES - DRUM_ROTATION_3_DEGREES) * smoothStep01(absOffset - 3f)
        }
        return magnitude.coerceIn(0f, MAX_ROTATION_X_DEGREES)
    }

    fun rotationXDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        val a = abs(offset)
        if (reduceMotion || a < 0.0001f) return 0f
        val sign = if (offset > 0f) -1f else 1f
        return sign * foldAngleMagnitudeDegrees(a)
    }

    fun rotationYDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        val a = abs(offset)
        if (reduceMotion || a < 0.0001f) return 0f
        val sign = if (offset > 0f) 1f else -1f
        return sign * foldAngleMagnitudeDegrees(a)
    }

    /**
     * 7-card scale profile: `1.28f` (0) -> `0.74f` (±1) -> `0.60f` (±2) -> `0.48f` (±3) -> `0.40f` (±4).
     */
    fun scale(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> {
                val eased = (1f - cos(a * PI.toFloat())) * 0.5f
                HERO_SCALE + (NEIGHBOR_SCALE - HERO_SCALE) * eased
            }
            a <= 2f -> NEIGHBOR_SCALE + (OUTER_2_SCALE - NEIGHBOR_SCALE) * smoothStep01(a - 1f)
            a <= 3f -> OUTER_2_SCALE + (OUTER_3_SCALE - OUTER_2_SCALE) * smoothStep01(a - 2f)
            a <= 4f -> OUTER_3_SCALE + (OUTER_4_SCALE - OUTER_3_SCALE) * smoothStep01(a - 3f)
            else -> (OUTER_4_SCALE - (a - 4f) * 0.04f).coerceAtLeast(MIN_OUTER_SCALE)
        }
    }

    /**
     * Sleek medium 3D beveled side wall peaking at [maxThicknessPx] (`8.5.dp`) on `±1` and
     * tapering cleanly down to `6.0.dp` on `±2`, `4.0.dp` on `±3`, and `2.5.dp` on `±4`.
     */
    fun slabThicknessPx(
        offset: Float,
        maxThicknessPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val a = abs(offset)
        if (reduceMotion || a <= 0f || maxThicknessPx <= 0f) return 0f
        val r2 = OUTER_2_SLAB_THICKNESS_DP / MAX_SLAB_THICKNESS_DP
        val r3 = OUTER_3_SLAB_THICKNESS_DP / MAX_SLAB_THICKNESS_DP
        val r4 = OUTER_4_SLAB_THICKNESS_DP / MAX_SLAB_THICKNESS_DP
        val fraction = when {
            a <= 1f -> (1f - cos(a * PI.toFloat())) * 0.5f
            a <= 2f -> 1f + (r2 - 1f) * smoothStep01(a - 1f)
            a <= 3f -> r2 + (r3 - r2) * smoothStep01(a - 2f)
            else -> r3 + (r4 - r3) * smoothStep01(a - 3f)
        }
        return (fraction * maxThicknessPx).coerceIn(0f, maxThicknessPx)
    }

    private fun unscaledEffectiveThicknessPx(
        offset: Float,
        maxThicknessPx: Float,
        reduceMotion: Boolean
    ): Float {
        if (reduceMotion || maxThicknessPx <= 0f) return 0f
        val a = abs(offset)
        val restingRatio = RESTING_HERO_SLAB_DP / MAX_SLAB_THICKNESS_DP
        val restingPx = maxThicknessPx * restingRatio * (1f - a.coerceIn(0f, 1f))
        val dynamicPx = slabThicknessPx(offset, maxThicknessPx, reduceMotion = false)
        return maxOf(restingPx, dynamicPx)
    }

    /**
     * Exact local-camera + outer-scale projected primary-axis reaches `(towardCenterPx, awayFromCenterPx)`
     * including extruded beveled wall, drop-shadow margin, and [zSafetyMarginPx].
     * Notice at `offset == 0`, `theta == 0`, so `towardCenter` and `awayFromCenter` meet continuously
     * without averaging away the near-edge overhang at small offsets (`±0.15..±0.35`).
     */
    fun projectedVerticalReachesPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        reduceMotion: Boolean = false
    ): Pair<Float, Float> {
        val safeSpan = cardHeightPx.coerceAtLeast(1f)
        val s = scale(offset)
        val flatHalf = 0.5f * safeSpan * s
        if (reduceMotion) return flatHalf to flatHalf

        val camDistLocal = cameraDistancePx(safeSpan)
        val a = abs(offset)
        val thetaRad = foldAngleMagnitudeDegrees(a) * (PI.toFloat() / 180f)
        val tLocal = unscaledEffectiveThicknessPx(offset, maxThicknessPx, reduceMotion = false)
        val shadowPadLocal = maxThicknessPx * 0.25f * (a / 0.25f).coerceIn(0f, 1f)
        val safeZ = zSafetyMarginPx.coerceAtLeast(0f)

        // At offset = 0, resting base lip extends +Y in Vertical / +Y in Horizontal (not along -X/+X),
        // while dynamic side-wall bevel ramps smoothly with sin(theta).
        val bevelWeight = (a / 0.18f).coerceIn(0f, 1f)
        val localNearPrimary = (0.5f * safeSpan + (tLocal + shadowPadLocal) * bevelWeight) * cos(thetaRad)
        val localFarPrimary = (0.5f * safeSpan + shadowPadLocal * 0.4f * bevelWeight) * cos(thetaRad)
        val localHalfZ = 0.5f * safeSpan * sin(thetaRad)

        val nearProjectedLocal = localNearPrimary *
            (camDistLocal / (camDistLocal - localHalfZ).coerceAtLeast(camDistLocal * 0.42f))
        val farProjectedLocal = localFarPrimary *
            (camDistLocal / (camDistLocal + localHalfZ + safeZ))

        val zClearance = safeZ * sin(thetaRad) * 0.45f
        val towardCenter = s * nearProjectedLocal + zClearance
        val awayFromCenter = s * farProjectedLocal + zClearance * 0.35f
        return towardCenter to awayFromCenter
    }

    /**
     * Positive-direction (`+Y` or `+X`) projected screen reach from card center at [offset].
     * Never averages `towardCenter` with `awayFromCenter` on `offset < 0`, preserving full near-edge
     * projection across all sub-phases of `0 <-> ±1`.
     */
    fun projectedReachDownPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val (towardCenter, awayFromCenter) = projectedVerticalReachesPx(
            offset = offset,
            cardHeightPx = cardHeightPx,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            reduceMotion = reduceMotion
        )
        return if (offset < 0f) towardCenter else awayFromCenter
    }

    /**
     * Negative-direction (`-Y` or `-X`) projected screen reach from card center at [offset].
     */
    fun projectedReachUpPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        reduceMotion: Boolean = false
    ): Float = projectedReachDownPx(
        offset = -offset,
        cardHeightPx = cardHeightPx,
        maxThicknessPx = maxThicknessPx,
        zSafetyMarginPx = zSafetyMarginPx,
        reduceMotion = reduceMotion
    )

    /**
     * Full collision-free step required between `[offset]` and `[offset + 1]` to maintain [centerGapPx].
     */
    private fun clearCenterPairStepPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        reduceMotion: Boolean
    ): Float {
        val forwardCurrent = projectedReachDownPx(offset, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val backwardNext = projectedReachUpPx(offset + 1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        return forwardCurrent + backwardNext + centerGapPx
    }

    /**
     * Tucked outer cascade step (`offset >= 1f`) placing card `offset + 1` behind card `offset` so
     * `peekFraction` of card `offset + 1`'s total projected span extends beyond card `offset`'s outer edge.
     */
    private fun tuckedOuterPairStepPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        reduceMotion: Boolean
    ): Float {
        val safeU = offset.coerceAtLeast(1f)
        val peekFraction = when {
            safeU <= 1f -> OUTER_2_PEEK_FRACTION
            safeU <= 2f -> OUTER_2_PEEK_FRACTION +
                (OUTER_3_PEEK_FRACTION - OUTER_2_PEEK_FRACTION) * smoothStep01(safeU - 1f)
            else -> OUTER_3_PEEK_FRACTION +
                (OUTER_4_PEEK_FRACTION - OUTER_3_PEEK_FRACTION) * smoothStep01(safeU - 2f)
        }
        val outerReachCurrent = projectedReachDownPx(safeU, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val innerReachNext = projectedReachUpPx(safeU + 1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val outerReachNext = projectedReachDownPx(safeU + 1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val fullSpanNext = innerReachNext + outerReachNext
        return (outerReachCurrent + peekFraction * fullSpanNext - outerReachNext).coerceAtLeast(16f)
    }

    /**
     * Peak collision-free center step across `u in [-0.5, 0]`, anchored identically at `u = 0-`
     * and `u = 0+` so crossing `|offset| = 1.0, 2.0, 3.0` is strictly C1-continuous with zero snap.
     */
    private fun safeCenterEnvelopeStepPx(
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        reduceMotion: Boolean
    ): Float {
        val stepMid = clearCenterPairStepPx(-0.5f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, centerGapPx, reduceMotion)
        val stepQuarter = clearCenterPairStepPx(-0.25f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, centerGapPx, reduceMotion)
        val stepZero = clearCenterPairStepPx(0f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, centerGapPx, reduceMotion)
        return maxOf(stepMid, stepQuarter, stepZero)
    }

    /**
     * Hybrid center-gap + outer-tuck step between adjacent slots `[offset]` and `[offset + 1]`:
     * - For `offset in [-0.5f, 0f]`: returns the exact C1-continuous collision-free envelope
     *   guaranteeing `>= centerGapPx` (`14.dp`) at every scroll sub-phase with zero step jump.
     * - For `offset >= 1f` (`[1, 2]`, `[2, 3]`, `[3, 4]`): returns the generous half-card tucked cascade step.
     * - For `offset in (0f, 1f)`: smoothly blends from the exact `safeEnvelopeStep` at `0` into `tuckedAt1` at `1`.
     */
    fun pairStepYPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float {
        // Symmetry: pairStep(-1 - u) == pairStep(u)
        if (offset < -0.5f) {
            return pairStepYPx(
                offset = -1f - offset,
                cardHeightPx = cardHeightPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
        }
        val safeEnvelopeStep = safeCenterEnvelopeStepPx(
            cardHeightPx = cardHeightPx,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            centerGapPx = centerGapPx,
            reduceMotion = reduceMotion
        )
        if (offset <= 0f) {
            return safeEnvelopeStep
        }
        if (offset >= 1f) {
            return tuckedOuterPairStepPx(
                offset = offset,
                cardHeightPx = cardHeightPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                reduceMotion = reduceMotion
            )
        }
        // C1-smooth transition u in (0, 1): starts identically at safeEnvelopeStep (zero discontinuity at u = 0)
        // and eases into tuckedAt1 at u = 1 with zero slope at both endpoints.
        val tuckedAt1 = tuckedOuterPairStepPx(1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val s = smoothStep01(offset)
        return safeEnvelopeStep + (tuckedAt1 - safeEnvelopeStep) * s
    }

    /**
     * C1-continuous, odd-symmetric hybrid drum position (`pos(-u) == -pos(u)`) satisfying:
     * 1. Exact phase-matched non-overlap across the entire center crossing (`pos(1 - p) - pos(-p) >= clearStep(-p)`
     *    for all `p in [0, 1]`, eliminating mid-scroll card overlap).
     * 2. Exact recurrence `pos(u + 1) - pos(u) == pairStepYPx(u)` for all `u >= -0.5f`, with zero step
     *    discontinuity at `offset = 0, ±0.5, ±1.0, ±1.5, ±2.0, ±3.0`.
     */
    fun cumulativeTranslationYPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float {
        val a = abs(offset)
        if (a < 0.00001f) return 0f
        if (offset < 0f) {
            return -cumulativeTranslationYPx(
                offset = -offset,
                cardHeightPx = cardHeightPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
        }
        val safeEnvelopeStep = safeCenterEnvelopeStepPx(
            cardHeightPx = cardHeightPx,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            centerGapPx = centerGapPx,
            reduceMotion = reduceMotion
        )

        if (offset <= 0.5f) {
            return safeEnvelopeStep * offset
        }
        val steps = ceil((offset - 0.5f).toDouble()).toInt().coerceAtLeast(1)
        val base = offset - steps.toFloat() // base in (-0.5, 0.5]
        var acc = safeEnvelopeStep * base
        for (k in 0 until steps) {
            val u = base + k.toFloat()
            acc += pairStepYPx(
                offset = u,
                cardHeightPx = cardHeightPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
        }
        return acc
    }

    fun cumulativeTranslationXPx(
        offset: Float,
        cardWidthPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float = cumulativeTranslationYPx(
        offset = offset,
        cardHeightPx = cardWidthPx,
        maxThicknessPx = maxThicknessPx,
        zSafetyMarginPx = zSafetyMarginPx,
        centerGapPx = centerGapPx,
        outerGapPx = outerGapPx,
        reduceMotion = reduceMotion
    )

    fun dragStepPx(
        primaryCardSpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float = cumulativeTranslationYPx(
        offset = 1f,
        cardHeightPx = primaryCardSpanPx,
        maxThicknessPx = maxThicknessPx,
        zSafetyMarginPx = zSafetyMarginPx,
        centerGapPx = centerGapPx,
        outerGapPx = outerGapPx,
        reduceMotion = reduceMotion
    ).coerceAtLeast(24f)

    fun dragStepYPx(
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float = dragStepPx(
        primaryCardSpanPx = cardHeightPx,
        maxThicknessPx = maxThicknessPx,
        zSafetyMarginPx = zSafetyMarginPx,
        centerGapPx = centerGapPx,
        outerGapPx = outerGapPx,
        reduceMotion = reduceMotion
    )

    /**
     * 100% solid opaque (`1.0f`) across all 7 resting cards (`-3..+3`, `|offset| <= 3.08f`) so tucked outer
     * cards never bleed through translucently or trigger unpadded offscreen clips, dissolving smoothly to
     * `0.0f` by `|offset| = 3.82f` as the 4th transition card glides behind the 3rd card.
     */
    fun layerAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= SOLID_OPAQUE_MAX_OFFSET -> 1.0f
            a < OUTER_DISSOLVE_OFFSET -> {
                val t = ((a - SOLID_OPAQUE_MAX_OFFSET) /
                    (OUTER_DISSOLVE_OFFSET - SOLID_OPAQUE_MAX_OFFSET)).coerceIn(0f, 1f)
                1f - smoothStep01(t)
            }
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    /**
     * Progressive dark surface shading over solid opaque slabs (`0.00` hero -> `0.16` ±1 -> `0.34` ±2 -> `0.50` ±3).
     */
    fun shadeScrimAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> a * 0.16f
            a <= 2f -> 0.16f + (a - 1f) * 0.18f
            a <= 3f -> 0.34f + (a - 2f) * 0.16f
            else -> (0.50f + (a - 3f) * 0.08f).coerceAtMost(MAX_SHADE_SCRIM_ALPHA)
        }.coerceIn(0f, MAX_SHADE_SCRIM_ALPHA)
    }

    fun specularSweepFraction(offset: Float): Float {
        val clamped = offset.coerceIn(-3.5f, 3.5f)
        return (0.5f + 0.36f * sin(clamped * (PI.toFloat() * 0.38f))).coerceIn(0.14f, 0.86f)
    }

    fun specularEdgeAlpha(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion) return 0f
        val a = abs(offset)
        if (a < 0.03f) return 0f
        val rise = (a / 0.55f).coerceIn(0f, 1f)
        val fall = (1f - ((a - 1.0f).coerceAtLeast(0f) / 3.2f)).coerceIn(0.22f, 1f)
        return (0.82f * rise * fall).coerceIn(0f, 0.82f)
    }

    /**
     * Outer-to-outer pixel span occupied by the inner 5 cards (`-2, -1, 0, +1, +2`).
     */
    fun fiveCardInnerSpanPx(
        primaryCardSpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float {
        val safePrimary = primaryCardSpanPx.coerceAtLeast(1f)
        val pos2 = cumulativeTranslationYPx(2f, safePrimary, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
        val reach2 = projectedReachDownPx(2f, safePrimary, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        return 2f * (pos2 + reach2)
    }

    /**
     * Outer-to-outer pixel span occupied by all 7 visible cards (`-3, -2, -1, 0, +1, +2, +3`).
     */
    fun sevenCardTotalSpanPx(
        primaryCardSpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float {
        val safePrimary = primaryCardSpanPx.coerceAtLeast(1f)
        val pos3 = cumulativeTranslationYPx(3f, safePrimary, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
        val reach3 = projectedReachDownPx(3f, safePrimary, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        return 2f * (pos3 + reach3)
    }

    /**
     * Solves base primary card span (`cardHeightPx` in Vertical mode, `cardWidthPx` in Horizontal mode)
     * so the inner 5 cards (`-2..+2`) sit 100% inside the screen (`<= 86%` span) while the 3rd outer cards
     * (`-3` and `+3`) peek out clearly and bleed softly into the true physical screen edges (`<= 105%` span),
     * keeping the focused center hero card large and prominent.
     */
    fun solvePrimaryCardSpanPx(
        viewportPrimarySpanPx: Float,
        viewportSecondarySpanPx: Float,
        secondaryPerPrimaryRatio: Float,
        maxPrimaryCapPx: Float,
        minPrimaryFloorPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float {
        val maxSevenBleedBudget = (viewportPrimarySpanPx * TARGET_SEVEN_CARD_BLEED_SPAN_FRACTION).coerceAtLeast(120f)
        val maxFiveInnerBudget = (viewportPrimarySpanPx * MAX_FIVE_CARD_INNER_SPAN_FRACTION).coerceAtLeast(100f)
        val crossPerspectiveFactor = if (reduceMotion) 1.0f else 1.10f
        val maxPrimaryFromCrossAxis = (viewportSecondarySpanPx * SAFE_CROSS_AXIS_SPAN_FRACTION) /
            (secondaryPerPrimaryRatio.coerceAtLeast(0.2f) * HERO_SCALE * crossPerspectiveFactor)

        val upperCap = minOf(maxPrimaryCapPx, maxPrimaryFromCrossAxis).coerceAtLeast(minPrimaryFloorPx)
        var lo = minPrimaryFloorPx.coerceAtMost(upperCap)
        var hi = upperCap

        fun fitsBudgets(candidate: Float): Boolean {
            val fiveSpan = fiveCardInnerSpanPx(candidate, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
            val sevenSpan = sevenCardTotalSpanPx(candidate, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
            return fiveSpan <= maxFiveInnerBudget && sevenSpan <= maxSevenBleedBudget
        }

        if (!fitsBudgets(lo)) {
            val fiveRatio = maxFiveInnerBudget /
                fiveCardInnerSpanPx(lo, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion).coerceAtLeast(1f)
            val sevenRatio = maxSevenBleedBudget /
                sevenCardTotalSpanPx(lo, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion).coerceAtLeast(1f)
            return (lo * minOf(fiveRatio, sevenRatio)).coerceAtLeast(48f)
        }

        repeat(16) {
            val mid = (lo + hi) * 0.5f
            if (fitsBudgets(mid)) {
                lo = mid
            } else {
                hi = mid
            }
        }
        return lo.coerceIn(48f, upperCap)
    }

    fun innerParallaxOffsetPx(
        offset: Float,
        maxParallaxPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion || maxParallaxPx <= 0f) return 0f
        val clamped = offset.coerceIn(-2.5f, 2.5f)
        return -sin(clamped * (PI.toFloat() * 0.35f)) * maxParallaxPx
    }

    /**
     * Progressive color saturation bloom (`1.00f` center -> `0.72f` ±1 -> `0.56f` ±2 -> `0.42f` ±3).
     */
    fun cardSaturation(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion) return 1f
        val a = abs(offset)
        return when {
            a <= 1f -> 1f + (NEIGHBOR_1_SATURATION - 1f) * ((1f - cos(a * PI.toFloat())) * 0.5f)
            a <= 2f -> NEIGHBOR_1_SATURATION + (NEIGHBOR_2_SATURATION - NEIGHBOR_1_SATURATION) * smoothStep01(a - 1f)
            else -> NEIGHBOR_2_SATURATION + (NEIGHBOR_3_SATURATION - NEIGHBOR_2_SATURATION) * smoothStep01(a - 2f)
        }.coerceIn(NEIGHBOR_3_SATURATION, 1f)
    }

    fun zIndexFor(offset: Float): Float = -abs(offset)

    private fun mixColor(a: Color, b: Color, t: Float): Color {
        val f = t.coerceIn(0f, 1f)
        return Color(
            red = (a.red + (b.red - a.red) * f).coerceIn(0f, 1f),
            green = (a.green + (b.green - a.green) * f).coerceIn(0f, 1f),
            blue = (a.blue + (b.blue - a.blue) * f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    private fun adjustSaturation(color: Color, saturation: Float): Color {
        val s = saturation.coerceIn(0f, 1.25f)
        val lum = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
        return Color(
            red = (lum + (color.red - lum) * s).coerceIn(0f, 1f),
            green = (lum + (color.green - lum) * s).coerceIn(0f, 1f),
            blue = (lum + (color.blue - lum) * s).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    private fun relativeLuminance(color: Color): Float =
        0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

    /**
     * Computes a 3-stop opaque rich jewel-tone diagonal gradient `(topLeft, centerCore, bottomRight)`
     * matching a console's or folder's signature colors at quantized [saturation].
     * - Softly luminance-caps bright accents (e.g. Game Boy, Arcade, Neo Geo, Wii) so light & dark
     *   hardware icons pop cleanly without harsh neon glare.
     * - Enhances cool metallic-slate platforms (e.g. NDS, PS3, NGP) with extra secondary sapphire/cyan
     *   chroma so they render as rich steel-sapphire jewel glass rather than dull grey.
     * - Guaranteed 100% opaque (`alpha == 1f`) to preserve zero offscreen corner-clipping bounds.
     */
    fun computeJewelCardGradientColors(
        primaryAccent: Color,
        secondaryAccent: Color,
        saturation: Float = 1f
    ): Triple<Color, Color, Color> {
        val obsidian = Color(0xFF0A0D16)
        val pSat = adjustSaturation(primaryAccent, saturation)
        val sSat = adjustSaturation(secondaryAccent, saturation)

        val pChroma = maxOf(pSat.red, pSat.green, pSat.blue) - minOf(pSat.red, pSat.green, pSat.blue)
        val pJewel = if (pChroma < 0.22f) mixColor(pSat, sSat, 0.36f) else pSat

        val lum = relativeLuminance(pJewel)
        val lumScale = if (lum > 0.62f) {
            0.52f + 0.48f * (0.62f / lum)
        } else {
            1.0f
        }

        val topBase = mixColor(obsidian, pJewel, (0.76f * lumScale).coerceIn(0.45f, 0.80f))
        val topLeft = mixColor(topBase, Color.White, 0.06f * lumScale)

        val midHue = mixColor(pJewel, sSat, 0.28f)
        val centerCore = mixColor(obsidian, midHue, (0.56f * lumScale).coerceIn(0.32f, 0.62f))

        val deepHue = mixColor(pJewel, sSat, 0.52f)
        val bottomRight = mixColor(obsidian, deepHue, (0.33f * lumScale).coerceIn(0.20f, 0.40f))

        return Triple(topLeft, centerCore, bottomRight)
    }

    /**
     * Deep anodized jewel base color for the extruded 3D beveled side wall matching each card's signature gradient.
     */
    fun computeJewelBevelBaseColor(
        primaryAccent: Color,
        secondaryAccent: Color
    ): Color {
        val obsidian = Color(0xFF070910)
        val blended = mixColor(primaryAccent, secondaryAccent, 0.34f)
        return mixColor(obsidian, blended, 0.28f)
    }
}

private data class VerticalCardContent(
    val id: String,
    val title: String,
    val shortName: String,
    val photoUrl: String?,
    val consoleId: String?,
    val folderArtKey: String?,
    val silhouette: ConsoleHardwareSilhouette?,
    val style: PlatformVisualStyle
)

private fun resolveVerticalCardContent(item: LibraryDeckItem): VerticalCardContent = when (item) {
    is LibraryDeckItem.ConsoleDeck -> {
        val c = item.console
        VerticalCardContent(
            id = item.id,
            title = c.name,
            shortName = c.shortName.ifBlank { c.id.uppercase() },
            photoUrl = c.photoUrl,
            consoleId = c.id,
            folderArtKey = null,
            silhouette = null,
            style = ConsolePlatformPalette.forConsoleId(c.id)
        )
    }
    is LibraryDeckItem.BuiltInFolder -> {
        VerticalCardContent(
            id = item.id,
            title = item.kind.title,
            shortName = item.kind.badgeText,
            photoUrl = null,
            consoleId = null,
            folderArtKey = item.kind.paletteKey,
            silhouette = item.kind.silhouette,
            style = ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
        )
    }
    is LibraryDeckItem.CustomCollectionFolder -> {
        VerticalCardContent(
            id = item.id,
            title = item.collection.name,
            shortName = "LIST",
            photoUrl = null,
            consoleId = null,
            folderArtKey = "folder_collection",
            silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
            style = ConsolePlatformPalette.forConsoleId("folder_collection")
        )
    }
}

/**
 * Tactile 60fps Dual-Orientation 7-Card Curved 3D Drum Console Carousel (Library & RomM Server):
 * - **Single Screen Mode:** Full 100% top-to-bottom height Left **55%** vertical 7-card 3D drum
 *   (3 above, focused center hero with `14.dp` clear gap, 3 below with soft true-edge bleed on the 3rd card,
 *   inset clear of bottom-left `[L3] Search`) + Right **45%** [ConsoleDetailsCard] with steady bottom prompt clearance.
 * - **Dual Screen Mode (Top Screen):** Full-bleed Horizontal `4:3` 7-card 3D drum (3 left, focused center hero, 3 right).
 */
@Composable
fun VerticalConsoleCarousel(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    isCloudRomm: Boolean = false,
    showFloatingPrompts: Boolean = false,
    recentGamesByConsoleId: Map<String, List<GameItem>> = emptyMap(),
    continuePlayingGames: List<GameItem> = emptyList(),
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit = {},
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    onRecentGameClick: ((GameItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val safeFocused = VerticalCarouselMath.wrapIndex(focusedIndex, items.size)
    val latestOnVisualCenterChange by rememberUpdatedState(onVisualCenterIndexChange)
    val latestOnDeckItemFocus by rememberUpdatedState(onDeckItemFocus)
    val orientation = if (isSingleScreenMode) {
        ConsoleCarouselOrientation.VERTICAL
    } else {
        ConsoleCarouselOrientation.HORIZONTAL
    }

    var visualPos by remember { mutableFloatStateOf(safeFocused.toFloat()) }
    var visualVelocity by remember { mutableFloatStateOf(0f) }
    var targetPos by remember { mutableFloatStateOf(safeFocused.toFloat()) }
    var lastItemCount by remember { mutableIntStateOf(items.size) }
    var isTouchDragging by remember { mutableStateOf(false) }
    var explicitFlingTarget by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(items.size) {
        if (lastItemCount != items.size) {
            lastItemCount = items.size
            explicitFlingTarget = null
            isTouchDragging = false
            val resetPos = safeFocused.toFloat()
            targetPos = resetPos
            visualPos = resetPos
            visualVelocity = 0f
        }
    }

    LaunchedEffect(safeFocused, items.size) {
        if (isTouchDragging) return@LaunchedEffect
        val flingSlot = explicitFlingTarget
        if (flingSlot != null) {
            explicitFlingTarget = null
            targetPos = flingSlot
        } else {
            val deltaFromTarget = VerticalCarouselMath.shortestCircularOffset(
                itemIndex = safeFocused,
                visualPosition = targetPos,
                count = items.size
            )
            if (abs(deltaFromTarget) > 0.0001f) {
                targetPos += deltaFromTarget
            }
        }
        if (reduceMotion) {
            visualPos = targetPos
            visualVelocity = 0f
        }
    }

    // Single uninterrupted critically-damped settle loop shared identically by Horizontal and
    // Vertical carousels: never restarts on held D-pad ticks, preserves touch-fling velocity,
    // and suspends with zero idle CPU usage once settled onto exact integer rest.
    LaunchedEffect(isTouchDragging, reduceMotion) {
        if (isTouchDragging) return@LaunchedEffect
        if (reduceMotion) {
            visualPos = targetPos
            visualVelocity = 0f
            return@LaunchedEffect
        }
        while (!isTouchDragging) {
            if (abs(targetPos - visualPos) <= VerticalCarouselMath.SETTLE_SNAP_EPSILON &&
                abs(visualVelocity) <= VerticalCarouselMath.SETTLE_VELOCITY_EPSILON
            ) {
                visualPos = targetPos
                visualVelocity = 0f
                snapshotFlow { targetPos }.first { nextTarget ->
                    abs(nextTarget - visualPos) > VerticalCarouselMath.SETTLE_SNAP_EPSILON
                }
            }
            var lastFrameNanos = 0L
            while (!isTouchDragging &&
                (abs(targetPos - visualPos) > VerticalCarouselMath.SETTLE_SNAP_EPSILON ||
                    abs(visualVelocity) > VerticalCarouselMath.SETTLE_VELOCITY_EPSILON)
            ) {
                withFrameNanos { frameNanos ->
                    val dtSec = if (lastFrameNanos == 0L) {
                        1f / 60f
                    } else {
                        VerticalCarouselMath.dtNanosToSeconds(frameNanos - lastFrameNanos)
                    }
                    lastFrameNanos = frameNanos
                    val next = VerticalCarouselMath.stepCriticallyDampedSettle(
                        currentPos = visualPos,
                        currentVelocity = visualVelocity,
                        targetPos = targetPos,
                        dtSec = dtSec
                    )
                    visualPos = next.position
                    visualVelocity = next.velocity
                }
            }
            if (!isTouchDragging) {
                visualPos = targetPos
                visualVelocity = 0f
            }
        }
    }

    val activeVisualIndex by remember(items.size) {
        derivedStateOf {
            VerticalCarouselMath.wrapIndex(visualPos.roundToInt(), items.size)
        }
    }

    LaunchedEffect(activeVisualIndex, isTouchDragging) {
        latestOnVisualCenterChange(if (isTouchDragging) activeVisualIndex else null)
    }

    var lastDetailsIndex by remember(items.size) { mutableIntStateOf(activeVisualIndex) }
    var detailsDirection by remember { mutableIntStateOf(1) }
    if (activeVisualIndex != lastDetailsIndex) {
        val dir = ConsoleDetailsTransitionLogic.shortestArcDirection(
            previousIndex = lastDetailsIndex,
            currentIndex = activeVisualIndex,
            totalCount = items.size
        )
        if (dir != 0) detailsDirection = dir
        lastDetailsIndex = activeVisualIndex
    }

    if (isSingleScreenMode) {
        PrewarmConsoleDetailsLogos(
            deckItems = items,
            centerIndex = activeVisualIndex,
            isCloudCollection = isCloudRomm
        )
    }

    val activeItem = items.getOrNull(activeVisualIndex) ?: items[safeFocused]
    val activeDetails = remember(activeItem, isCloudRomm) {
        ConsoleDetailsCardData.fromDeckItem(activeItem, isCloudCollection = isCloudRomm)
    }

    val rightDetailsBottomPadding = if (showFloatingPrompts) 54.dp else 22.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(
                if (orientation == ConsoleCarouselOrientation.HORIZONTAL) {
                    "horizontal_console_carousel"
                } else {
                    "vertical_console_carousel"
                }
            )
    ) {
        val isNarrowPortrait = maxWidth < 520.dp && maxHeight > maxWidth

        val stageContent: @Composable (Modifier) -> Unit = { stageModifier ->
            Console3DCarouselStage(
                items = items,
                wheelPositionProvider = { visualPos },
                reduceMotion = reduceMotion,
                orientation = orientation,
                onDragStart = {
                    isTouchDragging = true
                    explicitFlingTarget = null
                    visualVelocity = 0f
                    targetPos = visualPos
                },
                onDragDeltaPos = { newPos ->
                    visualPos = newPos
                    targetPos = newPos
                },
                onDragEnd = { targetSlot, releaseVelocity ->
                    val wrapped = VerticalCarouselMath.wrapIndex(targetSlot, items.size)
                    val targetFloat = targetSlot.toFloat()
                    explicitFlingTarget = targetFloat
                    visualVelocity = releaseVelocity
                    targetPos = targetFloat
                    isTouchDragging = false
                    latestOnDeckItemFocus(wrapped)
                },
                onDragCancel = {
                    val snappedSlot = visualPos.roundToInt()
                    val wrapped = VerticalCarouselMath.wrapIndex(snappedSlot, items.size)
                    visualVelocity = 0f
                    targetPos = snappedSlot.toFloat()
                    isTouchDragging = false
                    latestOnDeckItemFocus(wrapped)
                },
                onCardClick = { idx ->
                    val offset = VerticalCarouselMath.shortestCircularOffset(idx, visualPos, items.size)
                    if (abs(offset) < 0.25f) {
                        onDeckItemClick(idx)
                    } else {
                        val delta = VerticalCarouselMath.shortestCircularOffset(idx, targetPos, items.size)
                        targetPos += delta
                        latestOnDeckItemFocus(idx)
                    }
                },
                onCardLongClick = onDeckItemLongPress,
                modifier = stageModifier
            )
        }

        if (!isSingleScreenMode) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                stageContent(Modifier.fillMaxSize())
            }
        } else if (isNarrowPortrait) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                stageContent(
                    Modifier
                        .fillMaxWidth()
                        .weight(DetailsLogoSizing.PORTRAIT_CAROUSEL_WEIGHT)
                )
                ConsoleDetailsCard(
                    data = activeDetails,
                    reduceMotion = reduceMotion,
                    isFullScreenShowcase = false,
                    transitionAxis = ConsoleDetailsTransitionAxis.VERTICAL,
                    transitionDirection = detailsDirection,
                    debounceRapidChanges = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(DetailsLogoSizing.PORTRAIT_DETAILS_WEIGHT)
                        .padding(start = 16.dp, end = 16.dp, bottom = rightDetailsBottomPadding)
                )
            }
        } else {
            // Single Screen Landscape:
            // - Left 59% spans 100% FULL top-to-bottom screen height (no 46dp early bottom cutoff wall!),
            //   with subtle start = 18.dp inset so even the lowest 3rd card stays well to the right of [L3] Search.
            // - Right 41% isolates steady bottom prompt clearance for the sleeker details column.
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stageContent(
                    Modifier
                        .weight(DetailsLogoSizing.SINGLE_SCREEN_CAROUSEL_WEIGHT)
                        .fillMaxHeight()
                        .padding(start = 18.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(DetailsLogoSizing.SINGLE_SCREEN_DETAILS_WEIGHT)
                        .fillMaxHeight()
                        .padding(
                            start = 4.dp,
                            end = 22.dp,
                            top = 20.dp,
                            bottom = rightDetailsBottomPadding
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ConsoleDetailsCard(
                        data = activeDetails,
                        reduceMotion = reduceMotion,
                        isFullScreenShowcase = false,
                        transitionAxis = ConsoleDetailsTransitionAxis.VERTICAL,
                        transitionDirection = detailsDirection,
                        debounceRapidChanges = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun Console3DCarouselStage(
    items: List<LibraryDeckItem>,
    wheelPositionProvider: () -> Float,
    reduceMotion: Boolean,
    orientation: ConsoleCarouselOrientation,
    onDragStart: () -> Unit,
    onDragDeltaPos: (Float) -> Unit,
    onDragEnd: (targetSlot: Int, releaseVelocity: Float) -> Unit,
    onDragCancel: () -> Unit,
    onCardClick: (Int) -> Unit,
    onCardLongClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val decaySpec = remember { exponentialDecay<Float>(frictionMultiplier = 2.5f) }
    val currentWheelPos by rememberUpdatedState(wheelPositionProvider)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDeltaPos by rememberUpdatedState(onDragDeltaPos)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val isHorizontal = orientation == ConsoleCarouselOrientation.HORIZONTAL

    // Subtle 4.5% true-bezel edge feather ONLY along the primary scroll axis so the 3rd outer card
    // bleeds softly into the physical top/bottom or left/right screen edge without touching inner cards.
    val verticalEdgeFadeBrush = remember {
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            VerticalCarouselMath.EDGE_FADE_START_STOP to Color.Black,
            VerticalCarouselMath.EDGE_FADE_END_STOP to Color.Black,
            1.00f to Color.Transparent
        )
    }
    val horizontalEdgeFadeBrush = remember {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            VerticalCarouselMath.EDGE_FADE_START_STOP to Color.Black,
            VerticalCarouselMath.EDGE_FADE_END_STOP to Color.Black,
            1.00f to Color.Transparent
        )
    }

    BoxWithConstraints(
        modifier = modifier.testTag(
            if (isHorizontal) "horizontal_carousel_stage" else "vertical_carousel_stage"
        ),
        contentAlignment = Alignment.Center
    ) {
        val maxThicknessPx = with(density) { VerticalCarouselMath.MAX_SLAB_THICKNESS_DP.dp.toPx() }
        val zSafetyMarginPx = with(density) { VerticalCarouselMath.Z_SAFETY_MARGIN_DP.dp.toPx() }
        val centerGapPx = with(density) { VerticalCarouselMath.CENTER_NEIGHBOR_GAP_DP.dp.toPx() }
        val outerGapPx = with(density) { VerticalCarouselMath.OUTER_QUEUE_GAP_DP.dp.toPx() }
        val extraBleedPx = with(density) { VerticalCarouselMath.FRUSTUM_BLEED_EXTRA_DP.dp.toPx() }

        val cardWidth: Dp
        val cardHeight: Dp
        val cardWidthPx: Float
        val cardHeightPx: Float
        val dragStepPx: Float

        val viewportWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val viewportHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val maxParallaxPx = with(density) { VerticalCarouselMath.MAX_INNER_PARALLAX_DP.dp.toPx() }

        if (isHorizontal) {
            val maxCardWidthCapPx = with(density) { 296.dp.toPx() }
            val minCardWidthFloorPx = with(density) { 104.dp.toPx() }
            cardWidthPx = VerticalCarouselMath.solvePrimaryCardSpanPx(
                viewportPrimarySpanPx = viewportWidthPx,
                viewportSecondarySpanPx = viewportHeightPx,
                secondaryPerPrimaryRatio = 1f / VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO,
                maxPrimaryCapPx = maxCardWidthCapPx,
                minPrimaryFloorPx = minCardWidthFloorPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
            cardHeightPx = (cardWidthPx / VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO).coerceAtLeast(1f)
            cardWidth = with(density) { cardWidthPx.toDp() }
            cardHeight = with(density) { cardHeightPx.toDp() }
            dragStepPx = VerticalCarouselMath.dragStepPx(
                primaryCardSpanPx = cardWidthPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
        } else {
            val maxCardHeightCapPx = with(density) { 188.dp.toPx() }
            val minCardHeightFloorPx = with(density) { 78.dp.toPx() }
            cardHeightPx = VerticalCarouselMath.solvePrimaryCardSpanPx(
                viewportPrimarySpanPx = viewportHeightPx,
                viewportSecondarySpanPx = viewportWidthPx,
                secondaryPerPrimaryRatio = VerticalCarouselMath.CARD_ASPECT_RATIO,
                maxPrimaryCapPx = maxCardHeightCapPx,
                minPrimaryFloorPx = minCardHeightFloorPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
            cardWidthPx = (cardHeightPx * VerticalCarouselMath.CARD_ASPECT_RATIO).coerceAtLeast(1f)
            cardWidth = with(density) { cardWidthPx.toDp() }
            cardHeight = with(density) { cardHeightPx.toDp() }
            dragStepPx = VerticalCarouselMath.dragStepYPx(
                cardHeightPx = cardHeightPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
        }

        // Oversized per-side 3D frustum bleed margins around every card's RenderNode
        val bleedXPx = VerticalCarouselMath.frustumBleedPadPx(cardWidthPx, maxThicknessPx, extraBleedPx)
        val bleedYPx = VerticalCarouselMath.frustumBleedPadPx(cardHeightPx, maxThicknessPx, extraBleedPx)
        val paddedCardWidth = with(density) { (cardWidthPx + 2f * bleedXPx).toDp() }
        val paddedCardHeight = with(density) { (cardHeightPx + 2f * bleedYPx).toDp() }

        val saturationFilters = remember {
            val steps = VerticalCarouselMath.SATURATION_QUANTIZATION_STEPS
            Array<ColorFilter?>(steps + 1) { step ->
                if (step >= steps) {
                    null
                } else {
                    val sat = VerticalCarouselMath.NEIGHBOR_SATURATION +
                        (1f - VerticalCarouselMath.NEIGHBOR_SATURATION) * (step.toFloat() / steps.toFloat())
                    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(sat) })
                }
            }
        }

        // Track live fractional wheelPos so the incoming 4th transition slot enters smoothly mid-scroll
        // while resting positions emit the exact 7-card (-3..+3) drum window.
        val visibleSlots by remember(items.size) {
            derivedStateOf {
                VerticalCarouselMath.visibleSlots(
                    visualPosition = currentWheelPos(),
                    count = items.size,
                    maxHalfWindow = VerticalCarouselMath.MAX_VISIBLE_OFFSET
                )
            }
        }

        val activeEdgeFadeBrush = if (isHorizontal) horizontalEdgeFadeBrush else verticalEdgeFadeBrush

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    clip = false
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = activeEdgeFadeBrush,
                        blendMode = BlendMode.DstIn
                    )
                }
                .pointerInput(items.size, dragStepPx, reduceMotion, isHorizontal) {
                    if (items.size <= 1) return@pointerInput
                    val velocityTracker = VelocityTracker()
                    val touchSlopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDx = 0f
                        var totalDy = 0f
                        var draggingPrimaryAxis = false
                        var dragPos = currentWheelPos()
                        var finished = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (draggingPrimaryAxis) {
                                        change.consume()
                                        finished = true
                                    }
                                    break
                                }
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                val primaryTotal = if (isHorizontal) totalDx else totalDy
                                val secondaryTotal = if (isHorizontal) totalDy else totalDx
                                val primaryDelta = if (isHorizontal) delta.x else delta.y

                                if (!draggingPrimaryAxis) {
                                    val absPrimary = abs(primaryTotal)
                                    val absSecondary = abs(secondaryTotal)
                                    if (absPrimary > touchSlopPx && absPrimary >= absSecondary * 0.85f) {
                                        draggingPrimaryAxis = true
                                        dragPos = currentWheelPos()
                                        latestOnDragStart()
                                        velocityTracker.resetTracking()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos -= primaryTotal / dragStepPx
                                        latestOnDragDeltaPos(dragPos)
                                        change.consume()
                                    } else if (absSecondary > touchSlopPx * 1.4f && absSecondary > absPrimary * 1.3f) {
                                        break
                                    }
                                } else {
                                    if (primaryDelta != 0f) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos -= primaryDelta / dragStepPx
                                        latestOnDragDeltaPos(dragPos)
                                    }
                                }
                            }
                            if (draggingPrimaryAxis && finished) {
                                val velocity = velocityTracker.calculateVelocity()
                                val primaryVelocity = if (isHorizontal) velocity.x else velocity.y
                                val indexVelocity = (-primaryVelocity / dragStepPx).coerceIn(-16f, 16f)
                                val targetSlot = decaySpec
                                    .calculateTargetValue(dragPos, indexVelocity)
                                    .roundToInt()
                                latestOnDragEnd(targetSlot, indexVelocity)
                            }
                        } finally {
                            if (draggingPrimaryAxis && !finished) {
                                latestOnDragCancel()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            for (slot in visibleSlots) {
                val item = items[slot.index]
                key(item.id) {
                    val content = remember(item) { resolveVerticalCardContent(item) }
                    Console3DSlabCard(
                        index = slot.index,
                        itemCount = items.size,
                        wheelPositionProvider = wheelPositionProvider,
                        cardWidthPx = cardWidthPx,
                        cardHeightPx = cardHeightPx,
                        bleedXPx = bleedXPx,
                        bleedYPx = bleedYPx,
                        maxThicknessPx = maxThicknessPx,
                        maxParallaxPx = maxParallaxPx,
                        zSafetyMarginPx = zSafetyMarginPx,
                        centerGapPx = centerGapPx,
                        outerGapPx = outerGapPx,
                        saturationFilters = saturationFilters,
                        orientation = orientation,
                        reduceMotion = reduceMotion,
                        content = content,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        paddedCardWidth = paddedCardWidth,
                        paddedCardHeight = paddedCardHeight,
                        onClick = { onCardClick(slot.index) },
                        onLongClick = { onCardLongClick(slot.index) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Console3DSlabCard(
    index: Int,
    itemCount: Int,
    wheelPositionProvider: () -> Float,
    cardWidthPx: Float,
    cardHeightPx: Float,
    bleedXPx: Float,
    bleedYPx: Float,
    maxThicknessPx: Float,
    maxParallaxPx: Float,
    zSafetyMarginPx: Float,
    centerGapPx: Float,
    outerGapPx: Float,
    saturationFilters: Array<ColorFilter?>,
    orientation: ConsoleCarouselOrientation,
    reduceMotion: Boolean,
    content: VerticalCardContent,
    cardWidth: Dp,
    cardHeight: Dp,
    paddedCardWidth: Dp,
    paddedCardHeight: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val currentWheelPos by rememberUpdatedState(wheelPositionProvider)
    val accent = content.style.primaryAccent
    val secondaryAccent = content.style.secondaryAccent
    val isHorizontal = orientation == ConsoleCarouselOrientation.HORIZONTAL

    val satStep by remember(index, itemCount, reduceMotion) {
        derivedStateOf {
            val steps = VerticalCarouselMath.SATURATION_QUANTIZATION_STEPS
            if (reduceMotion) {
                steps
            } else {
                val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                val sat = VerticalCarouselMath.cardSaturation(offset, reduceMotion = false)
                val normalized = ((sat - VerticalCarouselMath.NEIGHBOR_SATURATION) /
                    (1f - VerticalCarouselMath.NEIGHBOR_SATURATION)).coerceIn(0f, 1f)
                (normalized * steps.toFloat()).roundToInt().coerceIn(0, steps)
            }
        }
    }
    val activeSaturationFilter = saturationFilters[satStep]
    val quantizedSat = VerticalCarouselMath.NEIGHBOR_SATURATION +
        (1f - VerticalCarouselMath.NEIGHBOR_SATURATION) *
        (satStep.toFloat() / VerticalCarouselMath.SATURATION_QUANTIZATION_STEPS.toFloat())
    val displayAccent = remember(accent, satStep) { desaturateColor(accent, quantizedSat) }
    val displaySecondaryAccent = remember(secondaryAccent, satStep) { desaturateColor(secondaryAccent, quantizedSat) }

    val outerCornerDp = 22.dp
    val outerShape = remember { RoundedCornerShape(outerCornerDp) }
    val innerShape = remember { RoundedCornerShape(14.dp) }
    val pillShape = remember { RoundedCornerShape(999.dp) }

    val photoRequest = remember(content.photoUrl, context) {
        content.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(640, 420)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
    }
    val bundledArtRes = remember(content.consoleId, content.folderArtKey) {
        ConsoleBundledArtwork.hardwareArtRes(content.consoleId)
            ?: ConsoleBundledArtwork.folderArtRes(content.folderArtKey)
    }
    val bundledArtRequest = remember(bundledArtRes, context) {
        bundledArtRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(640, 420)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val (jewelTopLeft, jewelCenterCore, jewelBottomRight) = remember(accent, secondaryAccent, satStep) {
        VerticalCarouselMath.computeJewelCardGradientColors(
            primaryAccent = accent,
            secondaryAccent = secondaryAccent,
            saturation = quantizedSat
        )
    }
    val slabBaseColor = remember(accent, secondaryAccent) {
        VerticalCarouselMath.computeJewelBevelBaseColor(accent, secondaryAccent)
    }
    val slabClipPath = remember { Path() }
    val slabBevelSheenBrush = remember(accent, secondaryAccent, slabBaseColor, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.0f to slabBaseColor,
                0.18f to accent.copy(alpha = 0.44f),
                0.50f to Color.White.copy(alpha = 0.22f),
                0.82f to secondaryAccent.copy(alpha = 0.34f),
                1.0f to slabBaseColor
            )
        } else {
            Brush.horizontalGradient(
                0.0f to slabBaseColor,
                0.18f to accent.copy(alpha = 0.44f),
                0.50f to Color.White.copy(alpha = 0.22f),
                0.82f to secondaryAccent.copy(alpha = 0.34f),
                1.0f to slabBaseColor
            )
        }
    }
    val specularBandBrush = remember(accent, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.30f to accent.copy(alpha = 0.28f),
                0.50f to Color.White.copy(alpha = 0.72f),
                0.70f to accent.copy(alpha = 0.28f),
                1.00f to Color.Transparent
            )
        } else {
            Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.30f to accent.copy(alpha = 0.28f),
                0.50f to Color.White.copy(alpha = 0.72f),
                0.70f to accent.copy(alpha = 0.28f),
                1.00f to Color.Transparent
            )
        }
    }
    val seamHighlightBrush = remember(accent, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.22f to Color.White.copy(alpha = 0.34f),
                0.50f to Color.White.copy(alpha = 0.90f),
                0.78f to accent.copy(alpha = 0.48f),
                1.0f to Color.Transparent
            )
        } else {
            Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.22f to Color.White.copy(alpha = 0.34f),
                0.50f to Color.White.copy(alpha = 0.90f),
                0.78f to accent.copy(alpha = 0.48f),
                1.0f to Color.Transparent
            )
        }
    }
    val activeBorderBrush = remember(accent, secondaryAccent) {
        Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.88f),
            0.35f to accent.copy(alpha = 0.94f),
            1.0f to secondaryAccent.copy(alpha = 0.72f)
        )
    }

    // UNCLIPPED 3D FRUSTUM-PADDED CONTAINER:
    // Both this outer positioned Box AND the inner 3D-rotated Box are sized (paddedCardWidth x paddedCardHeight),
    // enclosing the centered (cardWidth x cardHeight) slab with generous bleed margins on all 4 sides.
    // Even if an offscreen buffer is allocated during outer-edge fade, 100% of the perspective-expanded
    // near corners, extruded beveled side walls, and drop shadows lie strictly inside positive buffer bounds!
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    val z = VerticalCarouselMath.zIndexFor(offset) - (if (offset > 0f) 1e-5f else 0f)
                    placeable.place(0, 0, zIndex = z)
                }
            }
            .size(width = paddedCardWidth, height = paddedCardHeight)
            .graphicsLayer {
                val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                val s = VerticalCarouselMath.scale(offset)
                if (isHorizontal) {
                    translationX = VerticalCarouselMath.cumulativeTranslationXPx(
                        offset = offset,
                        cardWidthPx = cardWidthPx,
                        maxThicknessPx = maxThicknessPx,
                        zSafetyMarginPx = zSafetyMarginPx,
                        centerGapPx = centerGapPx,
                        outerGapPx = outerGapPx,
                        reduceMotion = reduceMotion
                    )
                    translationY = 0f
                } else {
                    translationX = 0f
                    translationY = VerticalCarouselMath.cumulativeTranslationYPx(
                        offset = offset,
                        cardHeightPx = cardHeightPx,
                        maxThicknessPx = maxThicknessPx,
                        zSafetyMarginPx = zSafetyMarginPx,
                        centerGapPx = centerGapPx,
                        outerGapPx = outerGapPx,
                        reduceMotion = reduceMotion
                    )
                }
                scaleX = s
                scaleY = s
                alpha = VerticalCarouselMath.layerAlpha(offset)
                compositingStrategy = CompositingStrategy.Auto
                clip = false
            }
            .drawWithCache {
                val haloCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                val haloRadius = (maxOf(cardWidthPx, cardHeightPx) * 0.62f).coerceAtLeast(1f)
                val glowBrush = Brush.radialGradient(
                    0.0f to accent.copy(alpha = 0.30f),
                    0.56f to accent.copy(alpha = 0.09f),
                    1.0f to Color.Transparent,
                    center = haloCenter,
                    radius = haloRadius
                )
                onDrawBehind {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    val centerFactor = (1f - abs(offset) / 0.55f).coerceIn(0f, 1f)
                    if (centerFactor > 0.02f) {
                        drawCircle(
                            brush = glowBrush,
                            alpha = centerFactor * 0.85f,
                            radius = haloRadius,
                            center = haloCenter
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 3D-Rotated Padded Frustum Layer (shares exact center pivot with the centered card face!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    if (isHorizontal) {
                        rotationX = 0f
                        rotationY = VerticalCarouselMath.rotationYDegrees(offset, reduceMotion)
                        cameraDistance = VerticalCarouselMath.composeCameraDistance(cardWidthPx)
                    } else {
                        rotationX = VerticalCarouselMath.rotationXDegrees(offset, reduceMotion)
                        rotationY = 0f
                        cameraDistance = VerticalCarouselMath.composeCameraDistance(cardHeightPx)
                    }
                    clip = false
                }
                .drawBehind {
                    if (cardWidthPx <= 1f || cardHeightPx <= 1f) return@drawBehind
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    val cr = outerCornerDp.toPx()
                    val dynamicThickness = VerticalCarouselMath.slabThicknessPx(
                        offset = offset,
                        maxThicknessPx = maxThicknessPx,
                        reduceMotion = reduceMotion
                    )
                    // Smoothly ramp the subtle grounded resting bottom lip as the card approaches center (offset = 0)
                    // so neither horizontal nor vertical slabs ever flip walls or jump shadows at stop.
                    val centerBlend = VerticalCarouselMath.smoothStep01(1f - (abs(offset) / 0.55f).coerceIn(0f, 1f))
                    val restingBottomLipPx = if (reduceMotion) {
                        0f
                    } else {
                        VerticalCarouselMath.RESTING_HERO_SLAB_DP.dp.toPx() * centerBlend
                    }
                    val hasVisibleSlab = dynamicThickness > 0.25f || restingBottomLipPx > 0.25f

                    if (hasVisibleSlab) {
                        // Centered card origin inside the padded frustum canvas (strictly positive coordinates!)
                        val faceLeft = (size.width - cardWidthPx) * 0.5f
                        val faceTop = (size.height - cardHeightPx) * 0.5f
                        val cornerRad = CornerRadius(cr, cr)
                        val directionalBias = -sin((offset.coerceIn(-1f, 1f) * (PI / 2f)).toFloat())
                        val slabTopLeft: Offset
                        val slabSize: Size
                        val shadowTopLeft: Offset

                        if (isHorizontal) {
                            val rightWallPx = if (offset < 0f) dynamicThickness else 0f
                            val leftWallPx = if (offset > 0f) dynamicThickness else 0f
                            val slabLeft = faceLeft - leftWallPx
                            slabTopLeft = Offset(slabLeft, faceTop)
                            slabSize = Size(
                                width = cardWidthPx + leftWallPx + rightWallPx,
                                height = cardHeightPx + restingBottomLipPx
                            )
                            shadowTopLeft = Offset(
                                x = slabLeft + directionalBias * 2.5.dp.toPx(),
                                y = faceTop + 2.dp.toPx() + 1.dp.toPx() * centerBlend
                            )
                        } else {
                            val bottomDynamicPx = if (offset < 0f) dynamicThickness else 0f
                            val topDynamicPx = if (offset > 0f) dynamicThickness else 0f
                            val bottomExtPx = maxOf(bottomDynamicPx, restingBottomLipPx)
                            val slabTop = faceTop - topDynamicPx
                            slabTopLeft = Offset(faceLeft, slabTop)
                            slabSize = Size(
                                width = cardWidthPx,
                                height = cardHeightPx + topDynamicPx + bottomExtPx
                            )
                            shadowTopLeft = Offset(
                                x = faceLeft,
                                y = slabTop + (2.2.dp.toPx() * centerBlend) + (directionalBias * 2.5.dp.toPx())
                            )
                        }

                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.48f),
                            topLeft = shadowTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad
                        )
                        drawRoundRect(
                            color = slabBaseColor,
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad
                        )
                        drawRoundRect(
                            brush = slabBevelSheenBrush,
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad
                        )

                        val specAlpha = VerticalCarouselMath.specularEdgeAlpha(offset, reduceMotion)
                        if (specAlpha > 0.02f) {
                            val sweepCenter = VerticalCarouselMath.specularSweepFraction(offset)
                            slabClipPath.reset()
                            slabClipPath.addRoundRect(
                                RoundRect(
                                    rect = Rect(offset = slabTopLeft, size = slabSize),
                                    cornerRadius = cornerRad
                                )
                            )
                            clipPath(slabClipPath) {
                                if (isHorizontal) {
                                    val shiftY = (sweepCenter - 0.5f) * slabSize.height * 0.90f
                                    withTransform({ translate(left = 0f, top = shiftY) }) {
                                        drawRect(
                                            brush = specularBandBrush,
                                            topLeft = slabTopLeft,
                                            size = slabSize,
                                            alpha = specAlpha * 0.55f
                                        )
                                    }
                                } else {
                                    val shiftX = (sweepCenter - 0.5f) * slabSize.width * 0.90f
                                    withTransform({ translate(left = shiftX, top = 0f) }) {
                                        drawRect(
                                            brush = specularBandBrush,
                                            topLeft = slabTopLeft,
                                            size = slabSize,
                                            alpha = specAlpha * 0.55f
                                        )
                                    }
                                }
                            }
                        }

                        val dim = VerticalCarouselMath.shadeScrimAlpha(offset)
                        if (dim > 0.005f) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = (dim * 0.94f).coerceAtMost(0.56f)),
                                topLeft = slabTopLeft,
                                size = slabSize,
                                cornerRadius = cornerRad
                            )
                        }

                        val rimAlpha = (0.34f - abs(offset) * 0.045f + specAlpha * 0.16f).coerceIn(0.10f, 0.48f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = rimAlpha),
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Exact (cardWidth x cardHeight) full-bleed jewel-tone diagonal gradient card & touch hit-target
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(width = cardWidth, height = cardHeight)
                    .semantics {
                        role = Role.Button
                        contentDescription = "${content.title}, ${content.shortName}"
                    }
                    .clip(outerShape)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                    .testTag("vertical_carousel_card_${content.id}")
                    .drawWithCache {
                        val diagonalJewel = Brush.linearGradient(
                            0.0f to jewelTopLeft,
                            0.52f to jewelCenterCore,
                            1.0f to jewelBottomRight,
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                        val glassCatchlight = Brush.radialGradient(
                            0.0f to Color.White.copy(alpha = 0.16f),
                            0.48f to Color.White.copy(alpha = 0.04f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width * 0.18f, size.height * 0.14f),
                            radius = (maxOf(size.width, size.height) * 0.72f).coerceAtLeast(1f)
                        )
                        val iconGroundingShadow = Brush.radialGradient(
                            0.0f to Color.Black.copy(alpha = 0.28f),
                            0.56f to Color.Black.copy(alpha = 0.10f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 0.52f),
                            radius = (minOf(size.width, size.height) * 0.56f).coerceAtLeast(1f)
                        )
                        onDrawBehind {
                            drawRect(brush = diagonalJewel)
                            drawRect(brush = glassCatchlight)
                            drawRect(brush = iconGroundingShadow)
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                        val absOffset = abs(offset)
                        val centerFactor = (1f - absOffset).coerceIn(0f, 1f)
                        val cr = outerCornerDp.toPx()

                        // Solid progressive dark depth shade scrim across the 3 side cards
                        val shadeAlpha = VerticalCarouselMath.shadeScrimAlpha(offset)
                        if (shadeAlpha > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(alpha = shadeAlpha),
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        val specAlpha = VerticalCarouselMath.specularEdgeAlpha(offset, reduceMotion)
                        val seamFade = VerticalCarouselMath.smoothStep01(((absOffset - 0.02f) / 0.18f).coerceIn(0f, 1f))
                        val seamAlpha = (specAlpha * seamFade).coerceIn(0f, 0.86f)
                        if (!reduceMotion && seamAlpha > 0.01f) {
                            val sweepCenter = VerticalCarouselMath.specularSweepFraction(offset)
                            if (isHorizontal) {
                                val seamX = if (offset < 0f) size.width - 1.dp.toPx() else 1.dp.toPx()
                                val shiftY = (sweepCenter - 0.5f) * size.height * 0.55f
                                withTransform({ translate(left = 0f, top = shiftY) }) {
                                    drawLine(
                                        brush = seamHighlightBrush,
                                        start = Offset(seamX, cr * 0.6f),
                                        end = Offset(seamX, size.height - cr * 0.6f),
                                        strokeWidth = 1.5.dp.toPx(),
                                        alpha = seamAlpha
                                    )
                                }
                            } else {
                                val seamY = if (offset < 0f) size.height - 1.dp.toPx() else 1.dp.toPx()
                                val shiftX = (sweepCenter - 0.5f) * size.width * 0.55f
                                withTransform({ translate(left = shiftX, top = 0f) }) {
                                    drawLine(
                                        brush = seamHighlightBrush,
                                        start = Offset(cr * 0.6f, seamY),
                                        end = Offset(size.width - cr * 0.6f, seamY),
                                        strokeWidth = 1.5.dp.toPx(),
                                        alpha = seamAlpha
                                    )
                                }
                            }
                        }

                        // Crisp luminous inner glass rim on every jewel card
                        drawRoundRect(
                            color = Color.White.copy(alpha = (0.28f - absOffset * 0.035f).coerceIn(0.12f, 0.28f)),
                            cornerRadius = CornerRadius(cr),
                            style = Stroke(width = 1.2.dp.toPx())
                        )

                        if (centerFactor > 0.02f) {
                            drawRoundRect(
                                brush = activeBorderBrush,
                                alpha = centerFactor * 0.96f,
                                cornerRadius = CornerRadius(cr),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                            val shift = VerticalCarouselMath.innerParallaxOffsetPx(offset, maxParallaxPx, reduceMotion)
                            if (isHorizontal) {
                                translationX = shift
                                translationY = 0f
                            } else {
                                translationX = 0f
                                translationY = shift
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        photoRequest != null -> {
                            AsyncImage(
                                model = photoRequest,
                                contentDescription = content.title,
                                contentScale = ContentScale.Crop,
                                colorFilter = activeSaturationFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        bundledArtRequest != null -> {
                            AsyncImage(
                                model = bundledArtRequest,
                                contentDescription = content.title,
                                contentScale = ContentScale.Fit,
                                colorFilter = activeSaturationFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 16.dp)
                            )
                        }
                        content.consoleId != null -> {
                            ConsoleHardwareEmblem(
                                consoleId = content.consoleId,
                                primaryAccent = Color.White.copy(alpha = 0.94f),
                                secondaryAccent = displayAccent,
                                strokeAlpha = 0.94f,
                                modifier = Modifier.size(width = cardWidth * 0.56f, height = cardHeight * 0.54f)
                            )
                        }
                        content.silhouette != null -> {
                            ConsoleSilhouetteEmblem(
                                silhouette = content.silhouette,
                                primaryAccent = Color.White.copy(alpha = 0.94f),
                                secondaryAccent = displayAccent,
                                strokeAlpha = 0.94f,
                                modifier = Modifier.size(width = cardWidth * 0.52f, height = cardHeight * 0.52f)
                            )
                        }
                    }
                }

                if (content.shortName.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(11.dp)
                            .clip(pillShape)
                            .background(Color(0xFF0A0A0D).copy(alpha = 0.78f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), pillShape)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = content.shortName.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = LauncherColors.TextPrimary.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
