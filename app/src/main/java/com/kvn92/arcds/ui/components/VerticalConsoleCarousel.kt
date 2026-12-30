package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.blur
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.arcds.data.model.CarouselBorderStyle
import com.kvn92.arcds.data.model.CarouselCardFinish
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselIdleEffect
import com.kvn92.arcds.data.model.CarouselPositionIndicator
import com.kvn92.arcds.data.model.CarouselTiltDirection
import com.kvn92.arcds.data.model.ConsoleHardwareSilhouette
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Orientation of the Adaptive 3D Convex Center-Folding Console Carousel:
 * - [VERTICAL]: Single Screen Mode (full-height left vertical `4:3` 9-card convex carousel + right details panel).
 * - [HORIZONTAL]: Dual Screen Mode Top Screen (full-bleed horizontal `4:3` 9-card convex carousel).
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
 * Pure-Kotlin axis-unified 9-card (`4` flanking cards per side, `-4..+4`) Overlapping 3D Box-Slab
 * Carousel geometry shared identically by Single-Screen Vertical (`rotationX`, Y translation) and
 * Dual-Screen Horizontal (`rotationY`, X translation):
 * - Classic `4:3` aspect ratio across both orientations (`CARD_ASPECT_RATIO == HORIZONTAL_CARD_ASPECT_RATIO == 4:3`)
 * - Tighter `10.dp` hardware-slab rounded corner profile (`CARD_CORNER_RADIUS_DP = 10f`)
 * - Locked front-on `18f * density` camera perspective (zero global scene tilt)
 * - Dramatic `1.32x` popped-out center hero vs `0.68x` 1st neighbors (`0.68 -> 0.58 -> 0.49 -> 0.42`)
 * - Moderate `28°` to `48°` 3D inner-edge tilt (`0°` hero -> `±28°` 1st -> `±36°` 2nd -> `±43°` 3rd -> `±48°` 4th)
 * - 18%–20% overlapping card tuck behind every inner neighbor (`zIndex = -abs(offset)`), including `±1` tucked
 *   18% behind the popped-out `1.32x` center hero across both Horizontal and Vertical orientations
 * - `16.dp` multi-plane extruded 3D box slab with lit bevel edges matching each console accent and desaturating
 *   smoothly with `focusFactor` (`1.0 -> 0.0` pure monochrome grayscale at `|offset| >= 2`)
 * - 100% solid opaque resting slabs (`-4..+4`, `alpha = 1.0f`) with progressive dark surface shading
 *   and soft short bezel fade at physical viewport edges.
 * Zero Android/Compose runtime dependencies for direct JVM testing.
 */
object VerticalCarouselMath {
    const val CARD_ASPECT_RATIO = 4f / 3f
    const val HORIZONTAL_CARD_ASPECT_RATIO = 4f / 3f
    const val CARD_CORNER_RADIUS_DP = 10f

    // Half-window of 5 slots with 4.88f cutoff renders exact 9 cards (-4..+4) at integer rest
    // and smoothly glides the incoming/outgoing 5th transition card behind ±4 during fractional scroll.
    const val MAX_VISIBLE_OFFSET = 5
    const val VISIBLE_SLOT_CUTOFF = 4.88f

    // Locked front-on camera (`18f * density` on Compose graphicsLayer)
    const val COMPOSE_CAMERA_DISTANCE_FACTOR = 18f
    const val CAMERA_DISTANCE_CARD_SPAN_FACTOR = 5.20f
    const val SKIA_CAMERA_UNIT_PX = 72f

    // Crisp 32° to 48° inward CoverFlow-style 3D tilt progression across both Horizontal & Vertical carousels
    const val CONVEX_ROTATION_1_DEGREES = 32f
    const val CONVEX_ROTATION_2_DEGREES = 38f
    const val CONVEX_ROTATION_3_DEGREES = 44f
    const val CONVEX_ROTATION_4_DEGREES = 48f
    const val CONVEX_ROTATION_OUTER_DEGREES = 52f
    const val MAX_ROTATION_DEGREES = 56f

    // Massive popped-out center hero (1.72x) dominating unchanged compact overlapping neighbors (0.68x -> 0.42x)
    const val HERO_SCALE = 1.72f
    const val NEIGHBOR_SCALE = 0.68f
    const val OUTER_2_SCALE = 0.58f
    const val OUTER_3_SCALE = 0.49f
    const val OUTER_4_SCALE = 0.42f
    const val MIN_OUTER_SCALE = 0.36f

    // Thick 16.dp 3D box slab extrusion with secondary orthogonal depth wall & grounded hero bevel lip
    const val MAX_SLAB_THICKNESS_DP = 16.0f
    const val OUTER_2_SLAB_THICKNESS_DP = 13.5f
    const val OUTER_3_SLAB_THICKNESS_DP = 11.0f
    const val OUTER_4_SLAB_THICKNESS_DP = 8.5f
    const val RESTING_HERO_SLAB_DP = 5.5f
    const val SECONDARY_BOX_DEPTH_DP = 5.0f

    // 18%..20% overlapping tuck behind every inner neighbor (peekFraction = 1 - overlapFraction)
    const val Z_SAFETY_MARGIN_DP = 4f
    const val CENTER_NEIGHBOR_GAP_DP = 5f
    const val OUTER_QUEUE_GAP_DP = 6f
    const val NEIGHBOR_1_PEEK_FRACTION = 0.80f
    const val OUTER_2_PEEK_FRACTION = 0.80f
    const val OUTER_3_PEEK_FRACTION = 0.80f
    const val OUTER_4_PEEK_FRACTION = 0.78f
    const val OUTER_5_PEEK_FRACTION = 0.60f

    // 9-card framing solver targets tuned so raising HERO_SCALE to 1.72x keeps unfocused cards at the
    // exact same visual footprint while letting the center hero dominate the stage cleanly.
    const val TARGET_NINE_CARD_BLEED_SPAN_FRACTION = 1.14f
    const val MAX_SEVEN_CARD_INNER_SPAN_FRACTION = 0.98f
    const val SAFE_CROSS_AXIS_SPAN_FRACTION = 0.94f

    // Per-side 3D frustum bleed margin around each card's RenderNode so 3D box bevels & shadows never clip
    const val FRUSTUM_BLEED_CARD_FACTOR = 0.30f
    const val FRUSTUM_BLEED_EXTRA_DP = 22f

    // Strong floating hardware parallax & smooth slot-2 pure monochrome fade (1.0 -> 0.5 -> 0.0 at |offset| >= 2)
    const val MAX_INNER_PARALLAX_DP = 16.0f
    const val MONOCHROME_FULL_DESATURATION_SLOT = 2.0f
    const val NEIGHBOR_1_SATURATION = 0.50f
    const val NEIGHBOR_2_SATURATION = 0.00f
    const val MIN_OUTER_SATURATION = 0.00f
    const val SATURATION_QUANTIZATION_STEPS = 20

    // Spring physics parameters (`spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)`)
    const val CAROUSEL_SPRING_DAMPING_RATIO = 0.82f
    const val CRITICALLY_DAMPED_OMEGA = 12.0f
    const val SETTLE_VELOCITY_EPSILON = 0.002f
    const val SETTLE_LERP_FACTOR = 0.115f
    const val SETTLE_SNAP_EPSILON = 0.0004f
    private const val NANOS_PER_60HZ_FRAME = 16_666_667f

    // Solid opaque resting cards (-4..+4) with progressive dark surface shading + soft short bezel fade
    const val SOLID_OPAQUE_MAX_OFFSET = 4.08f
    const val OUTER_DISSOLVE_OFFSET = 4.85f
    const val MAX_SHADE_SCRIM_ALPHA = 0.58f
    const val EDGE_FADE_START_STOP = 0.042f
    const val EDGE_FADE_END_STOP = 0.958f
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
        command: com.kvn92.arcds.core.input.ControllerCommand,
        isSingleScreenMode: Boolean
    ): Int? = if (isSingleScreenMode) {
        when (command) {
            com.kvn92.arcds.core.input.ControllerCommand.MOVE_UP,
            com.kvn92.arcds.core.input.ControllerCommand.RIGHT_STICK_UP -> -1
            com.kvn92.arcds.core.input.ControllerCommand.MOVE_DOWN,
            com.kvn92.arcds.core.input.ControllerCommand.RIGHT_STICK_DOWN -> +1
            else -> null
        }
    } else {
        when (command) {
            com.kvn92.arcds.core.input.ControllerCommand.MOVE_LEFT,
            com.kvn92.arcds.core.input.ControllerCommand.RIGHT_STICK_LEFT -> -1
            com.kvn92.arcds.core.input.ControllerCommand.MOVE_RIGHT,
            com.kvn92.arcds.core.input.ControllerCommand.RIGHT_STICK_RIGHT -> +1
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
     * - For catalogs `>= 9`, emits **9 resting cards** (`-4, -3, -2, -1, 0, +1, +2, +3, +4`) at integer rest,
     *   plus the incoming/outgoing 5th transition card (`|offset| <= 4.88f`) during fractional scrolling.
     * - For smaller catalogs (`1..8`), emits each unique item once with open space (never duplicates consoles).
     */
    fun visibleSlots(
        visualPosition: Float,
        count: Int,
        maxHalfWindow: Int = MAX_VISIBLE_OFFSET
    ): List<VerticalCarouselSlot> {
        if (count <= 0) return emptyList()
        val window = maxHalfWindow.coerceIn(1, 6)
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
        (CAMERA_DISTANCE_CARD_SPAN_FACTOR * primaryCardSpanPx).coerceAtLeast(360f)

    fun composeCameraDistance(density: Float): Float =
        (COMPOSE_CAMERA_DISTANCE_FACTOR * density).coerceAtLeast(8f)

    /**
     * Inner-edge hinge fraction inside the frustum-padded `(cardSpanPx + 2 * bleedPx)` container:
     * - `offset < 0`: pivots on the card's positive/inner edge (`(bleedPx + cardSpanPx) / paddedSpanPx`)
     * - `offset > 0`: pivots on the card's negative/inner edge (`bleedPx / paddedSpanPx`)
     * - `offset == 0`: `0.5f` (where rotation is `0°` with zero derivative, preserving C1 smoothness).
     */
    fun innerEdgePivotFraction(
        offset: Float,
        cardSpanPx: Float,
        bleedPx: Float
    ): Float {
        val paddedSpan = (cardSpanPx + 2f * bleedPx).coerceAtLeast(1f)
        return when {
            offset < -0.0001f -> ((bleedPx + cardSpanPx) / paddedSpan).coerceIn(0f, 1f)
            offset > 0.0001f -> (bleedPx / paddedSpan).coerceIn(0f, 1f)
            else -> 0.5f
        }
    }

    /**
     * Per-side transparent 3D frustum bleed padding around a card's `RenderNode` so `14.dp` extruded
     * acrylic walls, center glow halos, and shadows sit strictly inside positive `(0..paddedSize)` bounds.
     */
    fun frustumBleedPadPx(
        cardAxisSpanPx: Float,
        maxThicknessPx: Float,
        extraMarginPx: Float
    ): Float = (cardAxisSpanPx * FRUSTUM_BLEED_CARD_FACTOR + maxThicknessPx + extraMarginPx).coerceAtLeast(28f)

    /**
     * Cross-axis overhang check: with convex inner-edge folding, the hinge stays at `Z = 0` (`mag = 1.0`)
     * and outer flanks recede into `+Z` (`mag <= 1.0`), so perspective never balloons beyond flat bounds.
     */
    fun crossAxisPerspectiveOverhangPx(
        offset: Float,
        primaryCardSpanPx: Float,
        secondaryCardSpanPx: Float,
        reduceMotion: Boolean = false
    ): Float = 0f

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
     * C1-smooth convex fold angle progression (`theta(0) = 0`, `theta'(0) = 0` so inner-hinge transition
     * across center is velocity-continuous):
     * `0°` (0) -> `45°` (±1) -> `55°` (±2) -> `62°` (±3) -> `68°` (±4).
     */
    fun foldAngleMagnitudeDegrees(absOffset: Float): Float {
        if (absOffset < 0.0001f) return 0f
        val magnitude = when {
            absOffset <= 1f -> CONVEX_ROTATION_1_DEGREES * ((1f - cos(absOffset * PI.toFloat())) * 0.5f)
            absOffset <= 2f -> CONVEX_ROTATION_1_DEGREES +
                (CONVEX_ROTATION_2_DEGREES - CONVEX_ROTATION_1_DEGREES) * smoothStep01(absOffset - 1f)
            absOffset <= 3f -> CONVEX_ROTATION_2_DEGREES +
                (CONVEX_ROTATION_3_DEGREES - CONVEX_ROTATION_2_DEGREES) * smoothStep01(absOffset - 2f)
            absOffset <= 4f -> CONVEX_ROTATION_3_DEGREES +
                (CONVEX_ROTATION_4_DEGREES - CONVEX_ROTATION_3_DEGREES) * smoothStep01(absOffset - 3f)
            else -> CONVEX_ROTATION_4_DEGREES +
                (CONVEX_ROTATION_OUTER_DEGREES - CONVEX_ROTATION_4_DEGREES) * smoothStep01(absOffset - 4f)
        }
        return magnitude.coerceIn(0f, MAX_ROTATION_DEGREES)
    }

    /**
     * Vertical inward concave fold (`rotationX`) facing toward the center hero:
     * - Top cards (`offset < 0`): `-angle` tilts bottom inner edge back and top outer edge forward, facing down toward center.
     * - Bottom cards (`offset > 0`): `+angle` tilts top inner edge back and bottom outer edge forward, facing up toward center.
     */
    fun rotationXDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        val a = abs(offset)
        if (reduceMotion || a < 0.0001f) return 0f
        val sign = if (offset > 0f) 1f else -1f
        return sign * foldAngleMagnitudeDegrees(a)
    }

    /**
     * Horizontal inward concave CoverFlow tilt (`rotationY`) facing toward the center hero:
     * - Left cards (`offset < 0`): `+angle` tilts right inner edge back and left outer edge forward, facing right toward center.
     * - Right cards (`offset > 0`): `-angle` tilts left inner edge back and right outer edge forward, facing left toward center.
     */
    fun rotationYDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        val a = abs(offset)
        if (reduceMotion || a < 0.0001f) return 0f
        val sign = if (offset > 0f) -1f else 1f
        return sign * foldAngleMagnitudeDegrees(a)
    }

    /**
     * 9-card convex scale profile:
     * `1.15f` (0) -> `0.82f` (±1) -> `0.72f` (±2) -> `0.62f` (±3) -> `0.54f` (±4).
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
     * `14.dp` tinted acrylic extruded outer 3D card thickness peaking on `±1` (`14.0.dp`) and
     * tapering smoothly across outer slots (`12.0.dp` on `±2`, `9.5.dp` on `±3`, `7.5.dp` on `±4`).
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

    /**
     * Exact center-pivoted inward concave screen reaches `(towardCenterPx, awayFromCenterPx)` relative
     * to the card's translated center `T(offset)`:
     * - Inner half recedes smoothly into `+Z` behind the popped-out center hero (`cam / (cam + innerZ)`).
     * - Outer half (plus extruded `16.dp` outer acrylic wall) angles slightly forward toward `-Z`,
     *   presenting the sculpted 3D box slab bevel cleanly toward the viewer.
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

        val a = abs(offset)
        if (a < 0.0001f) return flatHalf to flatHalf

        val camDistLocal = cameraDistancePx(safeSpan)
        val thetaRad = foldAngleMagnitudeDegrees(a) * (PI.toFloat() / 180f)
        val outerWallLocal = slabThicknessPx(offset, maxThicknessPx, reduceMotion = false)
        val safeZ = zSafetyMarginPx.coerceAtLeast(0f)

        val innerHalfLocal = 0.5f * safeSpan
        val innerZ = (innerHalfLocal + safeZ * 0.5f) * sin(thetaRad)
        val towardCenter = s * innerHalfLocal * cos(thetaRad) *
            (camDistLocal / (camDistLocal + innerZ))

        val outerHalfLocal = 0.5f * safeSpan + outerWallLocal
        val outerZ = (outerHalfLocal * sin(thetaRad)).coerceAtMost(camDistLocal * 0.45f)
        val awayFromCenter = s * outerHalfLocal * cos(thetaRad) *
            (camDistLocal / (camDistLocal - outerZ).coerceAtLeast(camDistLocal * 0.55f))

        return towardCenter to awayFromCenter
    }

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
     * Symmetric center-to-neighbor tucked step (`offset in [-0.5f, 0f]`) exposing [NEIGHBOR_1_PEEK_FRACTION]
     * (`82%`) of the 1st neighbor (`0.68x`) beyond the `1.32x` center hero's outer edge — i.e., tucking
     * `18%` of `±1` cleanly underneath the popped-out center hero with zero step jump at `-0.5f` or `0f`.
     */
    private fun centerTuckedPairStepPx(
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        reduceMotion: Boolean
    ): Float {
        val outerReachHero = projectedReachDownPx(0f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val innerReachFirst = projectedReachUpPx(1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val outerReachFirst = projectedReachDownPx(1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val fullSpanFirst = (innerReachFirst + outerReachFirst).coerceAtLeast(8f)
        return (outerReachHero + NEIGHBOR_1_PEEK_FRACTION * fullSpanFirst - outerReachFirst).coerceAtLeast(12f)
    }

    /**
     * Overlapping outer fan step (`offset >= 1f`) exposing `peekFraction` (`80%..82%`) of each
     * flanking card beyond the previous card's outer edge so every card tucks `18%..20%` behind
     * its inner neighbor while keeping all 4 flanks per side clearly legible.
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
            safeU <= 3f -> OUTER_3_PEEK_FRACTION +
                (OUTER_4_PEEK_FRACTION - OUTER_3_PEEK_FRACTION) * smoothStep01(safeU - 2f)
            else -> OUTER_4_PEEK_FRACTION +
                (OUTER_5_PEEK_FRACTION - OUTER_4_PEEK_FRACTION) * smoothStep01(safeU - 3f)
        }
        val outerReachCurrent = projectedReachDownPx(safeU, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val innerReachNext = projectedReachUpPx(safeU + 1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val outerReachNext = projectedReachDownPx(safeU + 1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val fullSpanNext = (innerReachNext + outerReachNext).coerceAtLeast(8f)
        return (outerReachCurrent + peekFraction * fullSpanNext - outerReachNext).coerceAtLeast(10f)
    }

    fun pairStepYPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float {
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
        val centerTuckedStep = centerTuckedPairStepPx(
            cardHeightPx = cardHeightPx,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            reduceMotion = reduceMotion
        )
        if (offset <= 0f) {
            return centerTuckedStep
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
        val tuckedAt1 = tuckedOuterPairStepPx(1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val s = smoothStep01(offset)
        return centerTuckedStep + (tuckedAt1 - centerTuckedStep) * s
    }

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
        val centerTuckedStep = centerTuckedPairStepPx(
            cardHeightPx = cardHeightPx,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            reduceMotion = reduceMotion
        )
        if (offset <= 0.5f) {
            return centerTuckedStep * offset
        }
        val steps = ceil((offset - 0.5f).toDouble()).toInt().coerceAtLeast(1)
        val base = offset - steps.toFloat()
        var acc = centerTuckedStep * base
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
     * 100% solid opaque (`1.0f`) across all 9 resting cards (`-4..+4`, `|offset| <= 4.08f`),
     * dissolving smoothly to `0.0f` by `|offset| = 4.85f` behind the 4th card.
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
     * Progressive dark surface shading over solid opaque slabs (`0.00` hero -> `0.15` ±1 -> `0.30` ±2 -> `0.44` ±3 -> `0.54` ±4).
     */
    fun shadeScrimAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> a * 0.15f
            a <= 2f -> 0.15f + (a - 1f) * 0.15f
            a <= 3f -> 0.30f + (a - 2f) * 0.14f
            a <= 4f -> 0.44f + (a - 3f) * 0.10f
            else -> (0.54f + (a - 4f) * 0.04f).coerceAtMost(MAX_SHADE_SCRIM_ALPHA)
        }.coerceIn(0f, MAX_SHADE_SCRIM_ALPHA)
    }

    fun specularSweepFraction(offset: Float): Float {
        val clamped = offset.coerceIn(-4.5f, 4.5f)
        return (0.5f + 0.36f * sin(clamped * (PI.toFloat() * 0.32f))).coerceIn(0.14f, 0.86f)
    }

    fun specularEdgeAlpha(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion) return 0f
        val a = abs(offset)
        if (a < 0.03f) return 0f
        val rise = (a / 0.55f).coerceIn(0f, 1f)
        val fall = (1f - ((a - 1.0f).coerceAtLeast(0f) / 4.2f)).coerceIn(0.20f, 1f)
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
     * Outer-to-outer pixel span occupied by the inner 7 cards (`-3, -2, -1, 0, +1, +2, +3`).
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
     * Outer-to-outer pixel span occupied by all 9 resting cards (`-4, -3, -2, -1, 0, +1, +2, +3, +4`).
     */
    fun nineCardTotalSpanPx(
        primaryCardSpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float = centerGapPx,
        reduceMotion: Boolean = false
    ): Float {
        val safePrimary = primaryCardSpanPx.coerceAtLeast(1f)
        val pos4 = cumulativeTranslationYPx(4f, safePrimary, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
        val reach4 = projectedReachDownPx(4f, safePrimary, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        return 2f * (pos4 + reach4)
    }

    /**
     * Solves base primary `4:3` card span (`cardHeightPx` in Vertical mode, `cardWidthPx` in Horizontal mode)
     * so the inner 7 cards (`-3..+3`) sit cleanly inside `<= 90%` of the viewport while the 4th outer cards
     * (`-4` and `+4`) peek out with soft outer-edge bleed (`<= 106%` of the viewport).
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
        val maxNineBleedBudget = (viewportPrimarySpanPx * TARGET_NINE_CARD_BLEED_SPAN_FRACTION).coerceAtLeast(140f)
        val maxSevenInnerBudget = (viewportPrimarySpanPx * MAX_SEVEN_CARD_INNER_SPAN_FRACTION).coerceAtLeast(110f)
        val maxPrimaryFromCrossAxis = (viewportSecondarySpanPx * SAFE_CROSS_AXIS_SPAN_FRACTION) /
            (secondaryPerPrimaryRatio.coerceAtLeast(0.2f) * HERO_SCALE)

        val upperCap = minOf(maxPrimaryCapPx, maxPrimaryFromCrossAxis).coerceAtLeast(minPrimaryFloorPx)
        var lo = minPrimaryFloorPx.coerceAtMost(upperCap)
        var hi = upperCap

        fun fitsBudgets(candidate: Float): Boolean {
            val sevenSpan = sevenCardTotalSpanPx(candidate, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
            val nineSpan = nineCardTotalSpanPx(candidate, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
            return sevenSpan <= maxSevenInnerBudget && nineSpan <= maxNineBleedBudget
        }

        if (!fitsBudgets(lo)) {
            val sevenRatio = maxSevenInnerBudget /
                sevenCardTotalSpanPx(lo, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion).coerceAtLeast(1f)
            val nineRatio = maxNineBleedBudget /
                nineCardTotalSpanPx(lo, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion).coerceAtLeast(1f)
            return (lo * minOf(sevenRatio, nineRatio)).coerceAtLeast(48f)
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

    /**
     * Strong floating parallax offset linked directly to the 3D convex fold angle.
     */
    fun innerParallaxOffsetPx(
        offset: Float,
        maxParallaxPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion || maxParallaxPx <= 0f) return 0f
        val clamped = offset.coerceIn(-3.0f, 3.0f)
        val foldRatio = foldAngleMagnitudeDegrees(abs(clamped)) / CONVEX_ROTATION_4_DEGREES
        val sign = when {
            clamped > 0f -> -1f
            clamped < 0f -> 1f
            else -> 0f
        }
        return sign * foldRatio * maxParallaxPx
    }

    /**
     * Smooth `focusFactor` (`1.00f` center -> `0.50f` at `±1` -> `0.00f` pure monochrome grayscale at `|offset| >= 2.0f`).
     */
    fun cardSaturation(offset: Float, reduceMotion: Boolean = false): Float {
        val normalized = (abs(offset) / MONOCHROME_FULL_DESATURATION_SLOT).coerceIn(0f, 1f)
        return (1f - smoothStep01(normalized)).coerceIn(MIN_OUTER_SATURATION, 1f)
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
     * at [saturation] (`1.0f` jewel tone -> `0.0f` pure neutral monochrome grayscale with zero color tint).
     */
    fun computeJewelCardGradientColors(
        primaryAccent: Color,
        secondaryAccent: Color,
        saturation: Float = 1f
    ): Triple<Color, Color, Color> {
        val clampedSat = saturation.coerceIn(0f, 1f)
        val obsidian = mixColor(Color(0xFF0D0D0D), Color(0xFF0A0D16), clampedSat)
        val pSat = adjustSaturation(primaryAccent, clampedSat)
        val sSat = adjustSaturation(secondaryAccent, clampedSat)

        val pChroma = maxOf(pSat.red, pSat.green, pSat.blue) - minOf(pSat.red, pSat.green, pSat.blue)
        val pJewel = if (clampedSat > 0.01f && pChroma < 0.22f * clampedSat) {
            mixColor(pSat, sSat, 0.36f)
        } else {
            pSat
        }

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
     * Tinted acrylic base color for the `14.dp` extruded outer 3D card thickness matching each console's
     * accent and desaturating to pure smoked monochrome acrylic at [saturation] = `0f`.
     */
    fun computeJewelBevelBaseColor(
        primaryAccent: Color,
        secondaryAccent: Color,
        saturation: Float = 1f
    ): Color {
        val clampedSat = saturation.coerceIn(0f, 1f)
        val acrylicDark = mixColor(Color(0xFF121212), Color(0xFF0A0E18), clampedSat)
        val pSat = adjustSaturation(primaryAccent, clampedSat)
        val sSat = adjustSaturation(secondaryAccent, clampedSat)
        val blended = mixColor(pSat, sSat, 0.32f)
        return mixColor(acrylicDark, blended, 0.42f)
    }
}

internal data class VerticalCardContent(
    val id: String,
    val title: String,
    val shortName: String,
    val gameCount: Int,
    val photoUrl: String?,
    val consoleId: String?,
    val folderArtKey: String?,
    val silhouette: ConsoleHardwareSilhouette?,
    val style: PlatformVisualStyle,
    val customBadgeText: String? = null,
    val clearLogoUrl: String? = null,
    val fitCoverToFrame: Boolean = true
)

private fun resolveVerticalCardContent(item: LibraryDeckItem): VerticalCardContent = when (item) {
    is LibraryDeckItem.ConsoleDeck -> {
        val c = item.console
        VerticalCardContent(
            id = item.id,
            title = c.name,
            shortName = c.shortName.ifBlank { c.id.uppercase() },
            gameCount = item.gameCount,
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
            gameCount = item.gameCount,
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
            gameCount = item.gameCount,
            photoUrl = null,
            consoleId = null,
            folderArtKey = "folder_collection",
            silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
            style = ConsolePlatformPalette.forConsoleId("folder_collection")
        )
    }
}

/**
 * Adaptive 3D Convex Center-Folding Console Carousel shared across Library & RomM hubs:
 * - **Dual-Screen Mode (Horizontal):** Full-width `4:3` 9-card convex stage (`-4..+4`, `rotationY` on inner-edge hinges).
 * - **Single-Screen Mode (Vertical):** Full-height left `4:3` 9-card convex stage (`-4..+4`, `rotationX` on inner-edge hinges)
 *   paired beside the right-hand [ConsoleDetailsCard] (or bottom details panel in narrow portrait).
 */
@Composable
fun VerticalConsoleCarousel(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    isCloudRomm: Boolean = false,
    showFloatingPrompts: Boolean = false,
    carouselConfig: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    showDetailsInSingleScreen: Boolean = true,
    metadataPlacement: MetadataPlacement? = null,
    metadataPaneSide: MetadataPaneSide = MetadataPaneSide.RIGHT,
    recentGamesByConsoleId: Map<String, List<GameItem>> = emptyMap(),
    continuePlayingGames: List<GameItem> = emptyList(),
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit = {},
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    onSpinFeedback: (() -> Unit)? = null,
    onRecentGameClick: ((GameItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val sanitizedConfig = remember(carouselConfig) { carouselConfig.sanitized() }
    val safeFocused = if (sanitizedConfig.infiniteLoop) {
        VerticalCarouselMath.wrapIndex(focusedIndex, items.size)
    } else {
        focusedIndex.coerceIn(0, items.lastIndex)
    }
    val latestOnVisualCenterChange by rememberUpdatedState(onVisualCenterIndexChange)
    val latestOnDeckItemFocus by rememberUpdatedState(onDeckItemFocus)
    val latestOnSpinFeedback by rememberUpdatedState(onSpinFeedback)
    val scope = rememberCoroutineScope()
    val resolvedHorizontal = sanitizedConfig.orientationMode.resolveIsHorizontal(isSingleScreenMode)
    val orientation = if (resolvedHorizontal) {
        ConsoleCarouselOrientation.HORIZONTAL
    } else {
        ConsoleCarouselOrientation.VERTICAL
    }
    val effectiveMetadataPlacement = metadataPlacement ?: if (isSingleScreenMode && showDetailsInSingleScreen) {
        MetadataPlacement.SIDE_SPLIT
    } else {
        MetadataPlacement.OFF
    }

    val wheelAnim = remember { Animatable(safeFocused.toFloat()) }
    var targetPos by remember { mutableFloatStateOf(safeFocused.toFloat()) }
    var pendingReleaseVelocity by remember { mutableFloatStateOf(0f) }
    var liveDragVelocity by remember { mutableFloatStateOf(0f) }
    var lastItemCount by remember { mutableIntStateOf(items.size) }
    var lastDragNotifiedIdx by remember { mutableIntStateOf(safeFocused) }
    var isTouchDragging by remember { mutableStateOf(false) }
    var explicitFlingTarget by remember { mutableStateOf<Float?>(null) }

    fun normalizeIndex(raw: Int): Int = if (sanitizedConfig.infiniteLoop) {
        VerticalCarouselMath.wrapIndex(raw, items.size)
    } else {
        raw.coerceIn(0, items.lastIndex)
    }

    LaunchedEffect(items.size) {
        if (lastItemCount != items.size) {
            lastItemCount = items.size
            explicitFlingTarget = null
            isTouchDragging = false
            pendingReleaseVelocity = 0f
            liveDragVelocity = 0f
            val resetPos = safeFocused.toFloat()
            targetPos = resetPos
            lastDragNotifiedIdx = safeFocused
            wheelAnim.snapTo(resetPos)
        }
    }

    // When switching from Infinite Loop -> Hard End-Stops, normalize any multi-lap wheel position cleanly into 0..lastIndex
    LaunchedEffect(sanitizedConfig.infiniteLoop) {
        if (!sanitizedConfig.infiniteLoop) {
            val wrapped = VerticalCarouselMath.wrapIndex(targetPos.roundToInt(), items.size).coerceIn(0, items.lastIndex)
            targetPos = wrapped.toFloat()
            wheelAnim.snapTo(wrapped.toFloat())
        }
    }

    LaunchedEffect(safeFocused, items.size, sanitizedConfig.infiniteLoop) {
        if (isTouchDragging) return@LaunchedEffect
        val flingSlot = explicitFlingTarget
        if (flingSlot != null) {
            explicitFlingTarget = null
            targetPos = if (sanitizedConfig.infiniteLoop) {
                flingSlot
            } else {
                flingSlot.coerceIn(0f, items.lastIndex.toFloat())
            }
        } else if (sanitizedConfig.infiniteLoop) {
            val deltaFromTarget = VerticalCarouselMath.shortestCircularOffset(
                itemIndex = safeFocused,
                visualPosition = targetPos,
                count = items.size
            )
            if (abs(deltaFromTarget) > 0.0001f) {
                targetPos += deltaFromTarget
            }
        } else {
            targetPos = safeFocused.toFloat()
        }
        val springParams = CarouselDynamicMath.springParamsFor(
            style = sanitizedConfig.animationStyle,
            animationSpeed = sanitizedConfig.animationSpeed
        )
        if (reduceMotion || springParams.isInstantSnap) {
            pendingReleaseVelocity = 0f
            wheelAnim.snapTo(targetPos)
        }
    }

    // Continuous Animatable<Float> spring driver parameterized by animationStyle & animationSpeed
    LaunchedEffect(
        targetPos,
        isTouchDragging,
        reduceMotion,
        sanitizedConfig.animationStyle,
        sanitizedConfig.animationSpeed
    ) {
        if (isTouchDragging) return@LaunchedEffect
        val springParams = CarouselDynamicMath.springParamsFor(
            style = sanitizedConfig.animationStyle,
            animationSpeed = sanitizedConfig.animationSpeed
        )
        if (reduceMotion || springParams.isInstantSnap) {
            pendingReleaseVelocity = 0f
            wheelAnim.snapTo(targetPos)
            return@LaunchedEffect
        }
        if (abs(wheelAnim.value - targetPos) <= VerticalCarouselMath.SETTLE_SNAP_EPSILON &&
            abs(pendingReleaseVelocity) <= VerticalCarouselMath.SETTLE_VELOCITY_EPSILON &&
            abs(wheelAnim.velocity) <= VerticalCarouselMath.SETTLE_VELOCITY_EPSILON
        ) {
            wheelAnim.snapTo(targetPos)
            return@LaunchedEffect
        }
        val seedVelocity = if (abs(pendingReleaseVelocity) > 0.001f) {
            pendingReleaseVelocity.also { pendingReleaseVelocity = 0f }
        } else {
            wheelAnim.velocity
        }
        wheelAnim.animateTo(
            targetValue = targetPos,
            animationSpec = spring(
                dampingRatio = springParams.dampingRatio,
                stiffness = springParams.stiffness
            ),
            initialVelocity = seedVelocity
        )
    }

    val activeVisualIndex by remember(items.size, sanitizedConfig.infiniteLoop) {
        derivedStateOf {
            normalizeIndex(wheelAnim.value.roundToInt())
        }
    }

    val isWheelInMotion by remember {
        derivedStateOf {
            isTouchDragging || abs(wheelAnim.value - targetPos) > 0.01f
        }
    }

    // Stream live center index continuously during touch drags, inertial flings, and multi-slot glides
    // so Top Stage and Companion ambient glows morph smoothly in real time.
    LaunchedEffect(activeVisualIndex, isWheelInMotion, safeFocused) {
        latestOnVisualCenterChange(
            if (isWheelInMotion || activeVisualIndex != safeFocused) activeVisualIndex else null
        )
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

    if (isSingleScreenMode && showDetailsInSingleScreen) {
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
                wheelPositionProvider = { wheelAnim.value },
                wheelVelocityProvider = { if (isTouchDragging) liveDragVelocity else wheelAnim.velocity },
                carouselConfig = sanitizedConfig,
                reduceMotion = reduceMotion,
                orientation = orientation,
                onDragStart = {
                    isTouchDragging = true
                    explicitFlingTarget = null
                    pendingReleaseVelocity = 0f
                    liveDragVelocity = 0f
                    targetPos = wheelAnim.value
                    lastDragNotifiedIdx = normalizeIndex(wheelAnim.value.roundToInt())
                    scope.launch { wheelAnim.stop() }
                },
                onDragDeltaPos = { rawPos, velocitySlotsPerSec ->
                    val effectivePos = if (sanitizedConfig.infiniteLoop) {
                        rawPos
                    } else {
                        val maxIdx = items.lastIndex.toFloat()
                        when {
                            rawPos < 0f -> rawPos * 0.28f
                            rawPos > maxIdx -> maxIdx + (rawPos - maxIdx) * 0.28f
                            else -> rawPos
                        }
                    }
                    liveDragVelocity = velocitySlotsPerSec
                    targetPos = effectivePos
                    val dragIdx = normalizeIndex(effectivePos.roundToInt())
                    if (dragIdx != lastDragNotifiedIdx) {
                        lastDragNotifiedIdx = dragIdx
                        latestOnSpinFeedback?.invoke()
                    }
                    latestOnDeckItemFocus(dragIdx)
                    scope.launch { wheelAnim.snapTo(effectivePos) }
                },
                onDragEnd = { targetSlot, releaseVelocity ->
                    val boundedSlot = if (sanitizedConfig.infiniteLoop) {
                        targetSlot
                    } else {
                        targetSlot.coerceIn(0, items.lastIndex)
                    }
                    val wrapped = normalizeIndex(boundedSlot)
                    val targetFloat = boundedSlot.toFloat()
                    explicitFlingTarget = targetFloat
                    pendingReleaseVelocity = releaseVelocity
                    liveDragVelocity = 0f
                    targetPos = targetFloat
                    isTouchDragging = false
                    latestOnDeckItemFocus(wrapped)
                },
                onDragCancel = {
                    val snappedSlot = if (sanitizedConfig.infiniteLoop) {
                        wheelAnim.value.roundToInt()
                    } else {
                        wheelAnim.value.roundToInt().coerceIn(0, items.lastIndex)
                    }
                    val wrapped = normalizeIndex(snappedSlot)
                    pendingReleaseVelocity = 0f
                    liveDragVelocity = 0f
                    targetPos = snappedSlot.toFloat()
                    isTouchDragging = false
                    latestOnDeckItemFocus(wrapped)
                },
                onCardClick = { idx ->
                    val offset = CarouselDynamicMath.itemOffset(
                        itemIndex = idx,
                        visualPosition = wheelAnim.value,
                        count = items.size,
                        infiniteLoop = sanitizedConfig.infiniteLoop
                    )
                    if (abs(offset) < 0.25f) {
                        onDeckItemClick(idx)
                    } else {
                        val delta = CarouselDynamicMath.itemOffset(
                            itemIndex = idx,
                            visualPosition = targetPos,
                            count = items.size,
                            infiniteLoop = sanitizedConfig.infiniteLoop
                        )
                        targetPos += delta
                        latestOnSpinFeedback?.invoke()
                        latestOnDeckItemFocus(idx)
                    }
                },
                onCardLongClick = onDeckItemLongPress,
                modifier = stageModifier
            )
        }

        when (effectiveMetadataPlacement) {
            MetadataPlacement.OFF -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    stageContent(Modifier.fillMaxSize())
                }
            }
            MetadataPlacement.BOTTOM_COMPACT, MetadataPlacement.BOTTOM_DETAILED -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stageContent(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    ConsoleBottomSummaryBar(
                        data = activeDetails,
                        detailed = effectiveMetadataPlacement == MetadataPlacement.BOTTOM_DETAILED,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = rightDetailsBottomPadding.coerceAtMost(24.dp))
                    )
                }
            }
            MetadataPlacement.SIDE_SPLIT -> {
                if (isNarrowPortrait) {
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
                    val carouselWeight = sanitizedConfig.singleScreenCarouselWeight.coerceIn(
                        CarouselCustomizationConfig.MIN_SPLIT_WEIGHT,
                        CarouselCustomizationConfig.MAX_SPLIT_WEIGHT
                    )
                    val detailsWeight = (1f - carouselWeight).coerceAtLeast(0.32f)
                    val detailsPane: @Composable (Modifier) -> Unit = { paneMod ->
                        Box(
                            modifier = paneMod
                                .fillMaxHeight()
                                .padding(horizontal = 24.dp, vertical = 20.dp),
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
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (metadataPaneSide == MetadataPaneSide.LEFT) {
                            detailsPane(Modifier.weight(detailsWeight))
                            stageContent(
                                Modifier
                                    .weight(carouselWeight)
                                    .fillMaxHeight()
                                    .padding(horizontal = 8.dp)
                            )
                        } else {
                            stageContent(
                                Modifier
                                    .weight(carouselWeight)
                                    .fillMaxHeight()
                                    .padding(horizontal = 8.dp)
                            )
                            detailsPane(Modifier.weight(detailsWeight))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ConsoleBottomSummaryBar(
    data: ConsoleDetailsCardData,
    detailed: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC0D121D),
        modifier = modifier
            .border(
                width = 1.dp,
                color = data.accent.copy(alpha = 0.42f),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("console_bottom_info_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (detailed) 12.dp else 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = data.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detailed) {
                    Text(
                        text = listOfNotNull(
                            data.manufacturer?.takeIf { it.isNotBlank() },
                            data.releaseYear?.toString(),
                            data.synopsis.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = data.accent.copy(alpha = 0.20f),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = data.accent.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(999.dp)
                )
            ) {
                Text(
                    text = data.gameCountLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * Reusable 3D CoverFlow Carousel wheel that renders ANY list of [VerticalCardContent]
 * (used by the interchangeable Games Screen 3D Carousel engine).
 */
@Composable
internal fun Generic3DCarouselWheel(
    contents: List<VerticalCardContent>,
    focusedIndex: Int,
    carouselConfig: CarouselCustomizationConfig,
    isSingleScreenMode: Boolean,
    reduceMotion: Boolean,
    onItemFocus: (Int) -> Unit,
    onItemClick: (Int) -> Unit,
    onItemLongPress: (Int) -> Unit = {},
    onSpinFeedback: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (contents.isEmpty()) return
    val sanitizedConfig = remember(carouselConfig) { carouselConfig.sanitized() }
    val safeFocused = if (sanitizedConfig.infiniteLoop) {
        VerticalCarouselMath.wrapIndex(focusedIndex, contents.size)
    } else {
        focusedIndex.coerceIn(0, contents.lastIndex)
    }
    val orientation = if (sanitizedConfig.orientationMode.resolveIsHorizontal(isSingleScreenMode)) {
        ConsoleCarouselOrientation.HORIZONTAL
    } else {
        ConsoleCarouselOrientation.VERTICAL
    }
    val scope = rememberCoroutineScope()
    val latestOnFocus by rememberUpdatedState(onItemFocus)
    val latestOnSpin by rememberUpdatedState(onSpinFeedback)

    val wheelAnim = remember { Animatable(safeFocused.toFloat()) }
    var targetPos by remember { mutableFloatStateOf(safeFocused.toFloat()) }
    var pendingReleaseVelocity by remember { mutableFloatStateOf(0f) }
    var liveDragVelocity by remember { mutableFloatStateOf(0f) }
    var lastItemCount by remember { mutableIntStateOf(contents.size) }
    var lastDragNotifiedIdx by remember { mutableIntStateOf(safeFocused) }
    var isTouchDragging by remember { mutableStateOf(false) }
    var explicitFlingTarget by remember { mutableStateOf<Float?>(null) }

    fun normalizeIndex(raw: Int): Int = if (sanitizedConfig.infiniteLoop) {
        VerticalCarouselMath.wrapIndex(raw, contents.size)
    } else {
        raw.coerceIn(0, contents.lastIndex)
    }

    LaunchedEffect(contents.size) {
        if (lastItemCount != contents.size) {
            lastItemCount = contents.size
            explicitFlingTarget = null
            isTouchDragging = false
            pendingReleaseVelocity = 0f
            liveDragVelocity = 0f
            val resetPos = safeFocused.toFloat()
            targetPos = resetPos
            lastDragNotifiedIdx = safeFocused
            wheelAnim.snapTo(resetPos)
        }
    }

    LaunchedEffect(safeFocused, contents.size, sanitizedConfig.infiniteLoop) {
        if (isTouchDragging) return@LaunchedEffect
        val flingSlot = explicitFlingTarget
        if (flingSlot != null) {
            explicitFlingTarget = null
            targetPos = if (sanitizedConfig.infiniteLoop) flingSlot else flingSlot.coerceIn(0f, contents.lastIndex.toFloat())
        } else if (sanitizedConfig.infiniteLoop) {
            val delta = VerticalCarouselMath.shortestCircularOffset(safeFocused, targetPos, contents.size)
            if (abs(delta) > 0.0001f) targetPos += delta
        } else {
            targetPos = safeFocused.toFloat()
        }
        val springParams = CarouselDynamicMath.springParamsFor(sanitizedConfig.animationStyle, sanitizedConfig.animationSpeed)
        if (reduceMotion || springParams.isInstantSnap) {
            pendingReleaseVelocity = 0f
            wheelAnim.snapTo(targetPos)
        }
    }

    LaunchedEffect(targetPos, isTouchDragging, reduceMotion, sanitizedConfig.animationStyle, sanitizedConfig.animationSpeed) {
        if (isTouchDragging) return@LaunchedEffect
        val springParams = CarouselDynamicMath.springParamsFor(sanitizedConfig.animationStyle, sanitizedConfig.animationSpeed)
        if (reduceMotion || springParams.isInstantSnap) {
            pendingReleaseVelocity = 0f
            wheelAnim.snapTo(targetPos)
            return@LaunchedEffect
        }
        if (abs(wheelAnim.value - targetPos) <= VerticalCarouselMath.SETTLE_SNAP_EPSILON &&
            abs(pendingReleaseVelocity) <= VerticalCarouselMath.SETTLE_VELOCITY_EPSILON &&
            abs(wheelAnim.velocity) <= VerticalCarouselMath.SETTLE_VELOCITY_EPSILON
        ) {
            wheelAnim.snapTo(targetPos)
            return@LaunchedEffect
        }
        val seedVel = if (abs(pendingReleaseVelocity) > 0.001f) {
            pendingReleaseVelocity.also { pendingReleaseVelocity = 0f }
        } else {
            wheelAnim.velocity
        }
        wheelAnim.animateTo(
            targetValue = targetPos,
            animationSpec = spring(
                dampingRatio = springParams.dampingRatio,
                stiffness = springParams.stiffness
            ),
            initialVelocity = seedVel
        )
    }

    Generic3DCarouselStage(
        contents = contents,
        wheelPositionProvider = { wheelAnim.value },
        wheelVelocityProvider = { if (isTouchDragging) liveDragVelocity else wheelAnim.velocity },
        carouselConfig = sanitizedConfig,
        reduceMotion = reduceMotion,
        orientation = orientation,
        onDragStart = {
            isTouchDragging = true
            explicitFlingTarget = null
            pendingReleaseVelocity = 0f
            liveDragVelocity = 0f
            targetPos = wheelAnim.value
            lastDragNotifiedIdx = normalizeIndex(wheelAnim.value.roundToInt())
            scope.launch { wheelAnim.stop() }
        },
        onDragDeltaPos = { rawPos, velocitySlotsPerSec ->
            val effectivePos = if (sanitizedConfig.infiniteLoop) {
                rawPos
            } else {
                val maxIdx = contents.lastIndex.toFloat()
                when {
                    rawPos < 0f -> rawPos * 0.28f
                    rawPos > maxIdx -> maxIdx + (rawPos - maxIdx) * 0.28f
                    else -> rawPos
                }
            }
            liveDragVelocity = velocitySlotsPerSec
            targetPos = effectivePos
            val dragIdx = normalizeIndex(effectivePos.roundToInt())
            if (dragIdx != lastDragNotifiedIdx) {
                lastDragNotifiedIdx = dragIdx
                latestOnSpin?.invoke()
            }
            latestOnFocus(dragIdx)
            scope.launch { wheelAnim.snapTo(effectivePos) }
        },
        onDragEnd = { targetSlot, releaseVelocity ->
            val bounded = if (sanitizedConfig.infiniteLoop) targetSlot else targetSlot.coerceIn(0, contents.lastIndex)
            val wrapped = normalizeIndex(bounded)
            explicitFlingTarget = bounded.toFloat()
            pendingReleaseVelocity = releaseVelocity
            liveDragVelocity = 0f
            targetPos = bounded.toFloat()
            isTouchDragging = false
            latestOnFocus(wrapped)
        },
        onDragCancel = {
            val snapped = if (sanitizedConfig.infiniteLoop) wheelAnim.value.roundToInt() else wheelAnim.value.roundToInt().coerceIn(0, contents.lastIndex)
            val wrapped = normalizeIndex(snapped)
            pendingReleaseVelocity = 0f
            liveDragVelocity = 0f
            targetPos = snapped.toFloat()
            isTouchDragging = false
            latestOnFocus(wrapped)
        },
        onCardClick = { idx ->
            val offset = CarouselDynamicMath.itemOffset(idx, wheelAnim.value, contents.size, sanitizedConfig.infiniteLoop)
            if (abs(offset) < 0.25f) {
                onItemClick(idx)
            } else {
                val delta = CarouselDynamicMath.itemOffset(idx, targetPos, contents.size, sanitizedConfig.infiniteLoop)
                targetPos += delta
                latestOnSpin?.invoke()
                latestOnFocus(idx)
            }
        },
        onCardLongClick = onItemLongPress,
        modifier = modifier
    )
}

@Composable
private fun Console3DCarouselStage(
    items: List<LibraryDeckItem>,
    wheelPositionProvider: () -> Float,
    wheelVelocityProvider: () -> Float,
    carouselConfig: CarouselCustomizationConfig,
    reduceMotion: Boolean,
    orientation: ConsoleCarouselOrientation,
    onDragStart: () -> Unit,
    onDragDeltaPos: (pos: Float, velocitySlotsPerSec: Float) -> Unit,
    onDragEnd: (targetSlot: Int, releaseVelocity: Float) -> Unit,
    onDragCancel: () -> Unit,
    onCardClick: (Int) -> Unit,
    onCardLongClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val contents = remember(items) { items.map { resolveVerticalCardContent(it) } }
    Generic3DCarouselStage(
        contents = contents,
        wheelPositionProvider = wheelPositionProvider,
        wheelVelocityProvider = wheelVelocityProvider,
        carouselConfig = carouselConfig,
        reduceMotion = reduceMotion,
        orientation = orientation,
        onDragStart = onDragStart,
        onDragDeltaPos = onDragDeltaPos,
        onDragEnd = onDragEnd,
        onDragCancel = onDragCancel,
        onCardClick = onCardClick,
        onCardLongClick = onCardLongClick,
        modifier = modifier
    )
}

@Composable
private fun Generic3DCarouselStage(
    contents: List<VerticalCardContent>,
    wheelPositionProvider: () -> Float,
    wheelVelocityProvider: () -> Float,
    carouselConfig: CarouselCustomizationConfig,
    reduceMotion: Boolean,
    orientation: ConsoleCarouselOrientation,
    onDragStart: () -> Unit,
    onDragDeltaPos: (pos: Float, velocitySlotsPerSec: Float) -> Unit,
    onDragEnd: (targetSlot: Int, releaseVelocity: Float) -> Unit,
    onDragCancel: () -> Unit,
    onCardClick: (Int) -> Unit,
    onCardLongClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val decaySpec = remember(carouselConfig.momentumFriction) {
        exponentialDecay<Float>(
            frictionMultiplier = CarouselDynamicMath.flingDecayFrictionMultiplier(carouselConfig.momentumFriction)
        )
    }
    val currentWheelPos by rememberUpdatedState(wheelPositionProvider)
    val currentWheelVel by rememberUpdatedState(wheelVelocityProvider)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDeltaPos by rememberUpdatedState(onDragDeltaPos)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val isHorizontal = orientation == ConsoleCarouselOrientation.HORIZONTAL

    // Mount the resting hero idle oscillator ONLY when an idle effect is active and motion isn't reduced.
    val idlePhaseProvider: () -> Float = if (!reduceMotion && carouselConfig.idleEffect != CarouselIdleEffect.NONE) {
        val periodMs = (3400f / carouselConfig.animationSpeed.coerceIn(0.5f, 2.0f))
            .roundToInt()
            .coerceIn(1400, 7200)
        val infiniteTransition = rememberInfiniteTransition(label = "carousel_hero_idle")
        val phaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = periodMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "carousel_hero_idle_phase"
        )
        val provider: () -> Float = { phaseState.value }
        provider
    } else {
        remember { { 0f } }
    }

    // Mount the animated hero border light sweep ONLY when enabled and motion isn't reduced.
    val borderSweepPhaseProvider: () -> Float = if (!reduceMotion && carouselConfig.heroBorderLightSweep) {
        val periodMs = (2400f / carouselConfig.animationSpeed.coerceIn(0.5f, 2.0f))
            .roundToInt()
            .coerceIn(900, 5200)
        val sweepTransition = rememberInfiniteTransition(label = "carousel_border_sweep")
        val sweepState = sweepTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = periodMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "carousel_border_sweep_rad"
        )
        val provider: () -> Float = { sweepState.value }
        provider
    } else {
        remember { { 0f } }
    }

    // Configurable edge fade mask along the primary scroll axis (0% = crisp unclipped edge, 100% = full dissolve).
    val edgeFadeFraction = (carouselConfig.edgeFadePercent / 100f).coerceIn(0f, 1f)
    val activeEdgeFadeBrush = remember(isHorizontal, edgeFadeFraction) {
        if (edgeFadeFraction <= 0.01f) {
            null
        } else {
            val edgeAlpha = (1f - edgeFadeFraction).coerceIn(0f, 1f)
            val stopSpan = (VerticalCarouselMath.EDGE_FADE_START_STOP * (0.45f + 0.55f * edgeFadeFraction))
                .coerceIn(0.02f, 0.24f)
            val edgeColor = Color.Black.copy(alpha = edgeAlpha)
            if (isHorizontal) {
                Brush.horizontalGradient(
                    0.00f to edgeColor,
                    stopSpan to Color.Black,
                    (1f - stopSpan) to Color.Black,
                    1.00f to edgeColor
                )
            } else {
                Brush.verticalGradient(
                    0.00f to edgeColor,
                    stopSpan to Color.Black,
                    (1f - stopSpan) to Color.Black,
                    1.00f to edgeColor
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.testTag(
            if (isHorizontal) "horizontal_carousel_stage" else "vertical_carousel_stage"
        ),
        contentAlignment = Alignment.Center
    ) {
        val effectiveSlabDp = if (carouselConfig.tiltDirection == CarouselTiltDirection.FLAT) {
            0f
        } else {
            carouselConfig.slabThicknessDp
        }
        val maxThicknessPx = with(density) { effectiveSlabDp.dp.toPx() }
        val zSafetyMarginPx = with(density) { VerticalCarouselMath.Z_SAFETY_MARGIN_DP.dp.toPx() }
        val extraBleedPx = with(density) { VerticalCarouselMath.FRUSTUM_BLEED_EXTRA_DP.dp.toPx() }
        val aspectRatio = carouselConfig.cardAspect.ratio

        val cardWidth: Dp
        val cardHeight: Dp
        val cardWidthPx: Float
        val cardHeightPx: Float
        val dragStepPx: Float

        val viewportWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val viewportHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val maxParallaxPx = with(density) { carouselConfig.parallaxDepthDp.dp.toPx() }

        if (isHorizontal) {
            val maxCardWidthCapPx = with(density) { 340.dp.toPx() }
            val minCardWidthFloorPx = with(density) { 104.dp.toPx() }
            cardWidthPx = CarouselDynamicMath.solvePrimaryCardSpanPx(
                viewportPrimarySpanPx = viewportWidthPx,
                viewportSecondarySpanPx = viewportHeightPx,
                secondaryPerPrimaryRatio = 1f / aspectRatio,
                maxPrimaryCapPx = maxCardWidthCapPx,
                minPrimaryFloorPx = minCardWidthFloorPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                config = carouselConfig,
                reduceMotion = reduceMotion
            )
            cardHeightPx = (cardWidthPx / aspectRatio).coerceAtLeast(1f)
            cardWidth = with(density) { cardWidthPx.toDp() }
            cardHeight = with(density) { cardHeightPx.toDp() }
            dragStepPx = CarouselDynamicMath.dragStepPx(
                cardPrimarySpanPx = cardWidthPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                config = carouselConfig,
                reduceMotion = reduceMotion
            )
        } else {
            val maxCardHeightCapPx = with(density) { 228.dp.toPx() }
            val minCardHeightFloorPx = with(density) { 74.dp.toPx() }
            cardHeightPx = CarouselDynamicMath.solvePrimaryCardSpanPx(
                viewportPrimarySpanPx = viewportHeightPx,
                viewportSecondarySpanPx = viewportWidthPx,
                secondaryPerPrimaryRatio = aspectRatio,
                maxPrimaryCapPx = maxCardHeightCapPx,
                minPrimaryFloorPx = minCardHeightFloorPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                config = carouselConfig,
                reduceMotion = reduceMotion
            )
            cardWidthPx = (cardHeightPx * aspectRatio).coerceAtLeast(1f)
            cardWidth = with(density) { cardWidthPx.toDp() }
            cardHeight = with(density) { cardHeightPx.toDp() }
            dragStepPx = CarouselDynamicMath.dragStepPx(
                cardPrimarySpanPx = cardHeightPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                config = carouselConfig,
                reduceMotion = reduceMotion
            )
        }

        val bleedXPx = VerticalCarouselMath.frustumBleedPadPx(cardWidthPx, maxThicknessPx, extraBleedPx)
        val bleedYPx = VerticalCarouselMath.frustumBleedPadPx(cardHeightPx, maxThicknessPx, extraBleedPx)
        val paddedCardWidth = with(density) { (cardWidthPx + 2f * bleedXPx).toDp() }
        val paddedCardHeight = with(density) { (cardHeightPx + 2f * bleedYPx).toDp() }

        // Pre-allocated ColorMatrix saturation table spanning [0.0f (pure grayscale) .. 1.0f (full jewel color)]
        val saturationFilters = remember {
            val steps = VerticalCarouselMath.SATURATION_QUANTIZATION_STEPS
            Array<ColorFilter?>(steps + 1) { step ->
                if (step >= steps) {
                    null
                } else {
                    val sat = (step.toFloat() / steps.toFloat()).coerceIn(0f, 1f)
                    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(sat) })
                }
            }
        }

        val visibleSlots by remember(contents.size, carouselConfig.visibleCardCount, carouselConfig.infiniteLoop) {
            derivedStateOf {
                CarouselDynamicMath.visibleSlots(
                    visualPosition = currentWheelPos(),
                    count = contents.size,
                    config = carouselConfig
                )
            }
        }

        val stageOffsetPx = with(density) { carouselConfig.stageOffsetDp.dp.toPx() }
        val activeCenterIdx by remember(contents.size, carouselConfig.infiniteLoop) {
            derivedStateOf {
                if (contents.isEmpty()) {
                    0
                } else if (carouselConfig.infiniteLoop) {
                    VerticalCarouselMath.wrapIndex(currentWheelPos().roundToInt(), contents.size)
                } else {
                    currentWheelPos().roundToInt().coerceIn(0, contents.lastIndex)
                }
            }
        }
        val activeCenterContent = remember(contents, activeCenterIdx) {
            contents.getOrNull(activeCenterIdx)
        }

        val edgeFadeModifier = if (activeEdgeFadeBrush != null) {
            Modifier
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
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(edgeFadeModifier)
                .pointerInput(
                    contents.size,
                    dragStepPx,
                    reduceMotion,
                    isHorizontal,
                    carouselConfig.infiniteLoop,
                    carouselConfig.reverseScroll,
                    carouselConfig.momentumFriction
                ) {
                    if (contents.size <= 1) return@pointerInput
                    val velocityTracker = VelocityTracker()
                    val touchSlopPx = viewConfiguration.touchSlop
                    val dragDirSign = if (carouselConfig.reverseScroll) -1f else 1f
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
                                        dragPos -= (primaryTotal * dragDirSign) / dragStepPx
                                        latestOnDragDeltaPos(dragPos, 0f)
                                        change.consume()
                                    } else if (absSecondary > touchSlopPx * 1.4f && absSecondary > absPrimary * 1.3f) {
                                        break
                                    }
                                } else {
                                    if (primaryDelta != 0f) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        val liveVel = velocityTracker.calculateVelocity()
                                        val livePrimaryVel = (if (isHorizontal) liveVel.x else liveVel.y) * dragDirSign
                                        val slotsPerSec = (-livePrimaryVel / dragStepPx).coerceIn(-12f, 12f)
                                        dragPos -= (primaryDelta * dragDirSign) / dragStepPx
                                        latestOnDragDeltaPos(dragPos, slotsPerSec)
                                    }
                                }
                            }
                            if (draggingPrimaryAxis && finished) {
                                val velocity = velocityTracker.calculateVelocity()
                                val primaryVelocity = (if (isHorizontal) velocity.x else velocity.y) * dragDirSign
                                val indexVelocity = (-primaryVelocity / dragStepPx).coerceIn(-22f, 22f)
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isHorizontal) {
                            translationY = stageOffsetPx
                        } else {
                            translationX = stageOffsetPx
                        }
                        clip = false
                    },
                contentAlignment = Alignment.Center
            ) {
                for (slot in visibleSlots) {
                    val content = contents[slot.index]
                    key(content.id) {
                        Console3DSlabCard(
                            index = slot.index,
                            itemCount = contents.size,
                            wheelPositionProvider = wheelPositionProvider,
                            wheelVelocityProvider = currentWheelVel,
                            idlePhaseProvider = idlePhaseProvider,
                            borderSweepPhaseProvider = borderSweepPhaseProvider,
                            carouselConfig = carouselConfig,
                            cardWidthPx = cardWidthPx,
                            cardHeightPx = cardHeightPx,
                            maxThicknessPx = maxThicknessPx,
                            maxParallaxPx = maxParallaxPx,
                            zSafetyMarginPx = zSafetyMarginPx,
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

        // Optional atmospheric Stage Vignette darkening around the outer perimeter
        if (carouselConfig.stageVignettePercent > 0) {
            val vignetteAlpha = (carouselConfig.stageVignettePercent / 100f * 0.86f).coerceIn(0f, 0.88f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val radius = (maxOf(size.width, size.height) * 0.72f).coerceAtLeast(1f)
                        val vignetteBrush = Brush.radialGradient(
                            0.00f to Color.Transparent,
                            0.46f to Color.Transparent,
                            0.78f to Color.Black.copy(alpha = vignetteAlpha * 0.55f),
                            1.00f to Color.Black.copy(alpha = vignetteAlpha),
                            center = center,
                            radius = radius
                        )
                        onDrawBehind {
                            drawRect(brush = vignetteBrush)
                        }
                    }
            )
        }

        // Optional Stage HUD overlays: Hero Console Title & Carousel Position Indicator (Dots / Counter)
        if ((carouselConfig.showHeroConsoleTitle || carouselConfig.positionIndicator != CarouselPositionIndicator.OFF) &&
            activeCenterContent != null
        ) {
            CarouselStageHudOverlay(
                title = activeCenterContent.title,
                accent = activeCenterContent.style.primaryAccent,
                activeIndex = activeCenterIdx,
                totalCount = contents.size,
                showTitle = carouselConfig.showHeroConsoleTitle,
                indicatorMode = carouselConfig.positionIndicator,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun CarouselStageHudOverlay(
    title: String,
    accent: Color,
    activeIndex: Int,
    totalCount: Int,
    showTitle: Boolean,
    indicatorMode: CarouselPositionIndicator,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showTitle) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xCC0A0E18),
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = accent.copy(alpha = 0.52f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .testTag("carousel_hero_title_pill")
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }
        when (indicatorMode) {
            CarouselPositionIndicator.OFF -> Unit
            CarouselPositionIndicator.DOTS -> {
                if (totalCount > 1) {
                    val maxDots = 11
                    val windowStart = if (totalCount <= maxDots) {
                        0
                    } else {
                        (activeIndex - maxDots / 2).coerceIn(0, totalCount - maxDots)
                    }
                    val windowEnd = (windowStart + maxDots).coerceAtMost(totalCount)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xAA080C14),
                        modifier = Modifier.testTag("carousel_position_dots")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in windowStart until windowEnd) {
                                val isActive = i == activeIndex
                                Box(
                                    modifier = Modifier
                                        .size(
                                            width = if (isActive) 16.dp else 6.dp,
                                            height = 6.dp
                                        )
                                        .clip(CircleShape)
                                        .background(
                                            if (isActive) accent else Color.White.copy(alpha = 0.34f)
                                        )
                                )
                            }
                        }
                    }
                }
            }
            CarouselPositionIndicator.COUNTER -> {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xC2090D16),
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .testTag("carousel_position_counter")
                ) {
                    Text(
                        text = "${activeIndex + 1} / $totalCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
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
    wheelVelocityProvider: () -> Float,
    idlePhaseProvider: () -> Float,
    borderSweepPhaseProvider: () -> Float,
    carouselConfig: CarouselCustomizationConfig,
    cardWidthPx: Float,
    cardHeightPx: Float,
    maxThicknessPx: Float,
    maxParallaxPx: Float,
    zSafetyMarginPx: Float,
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
    val density = LocalDensity.current.density
    val currentWheelPos by rememberUpdatedState(wheelPositionProvider)
    val currentWheelVel by rememberUpdatedState(wheelVelocityProvider)
    val currentIdlePhase by rememberUpdatedState(idlePhaseProvider)
    val currentBorderSweepPhase by rememberUpdatedState(borderSweepPhaseProvider)
    val accent = content.style.primaryAccent
    val secondaryAccent = content.style.secondaryAccent
    val isHorizontal = orientation == ConsoleCarouselOrientation.HORIZONTAL
    val cardPrimarySpanPx = if (isHorizontal) cardWidthPx else cardHeightPx
    val cardSecondarySpanPx = if (isHorizontal) cardHeightPx else cardWidthPx

    fun currentOffset(): Float = CarouselDynamicMath.itemOffset(
        itemIndex = index,
        visualPosition = currentWheelPos(),
        count = itemCount,
        infiniteLoop = carouselConfig.infiniteLoop
    )

    fun currentFrame(offset: Float): CarouselCardVisualFrame = CarouselDynamicMath.computeCardFrame(
        offset = offset,
        velocity = currentWheelVel(),
        idlePhaseRad = currentIdlePhase(),
        config = carouselConfig,
        isHorizontal = isHorizontal,
        cardSecondarySpanPx = cardSecondarySpanPx,
        density = density,
        reduceMotion = reduceMotion
    )

    // Quantized outer Depth-of-Field blur radius (0.5dp increments) so RenderNodes don't thrash every frame.
    val quantizedBlurDp by remember(
        index,
        itemCount,
        carouselConfig.outerDepthBlur,
        carouselConfig.infiniteLoop,
        reduceMotion
    ) {
        derivedStateOf {
            if (!carouselConfig.outerDepthBlur || reduceMotion) {
                0f
            } else {
                val raw = CarouselDynamicMath.outerDepthBlurDpFor(currentOffset(), carouselConfig, reduceMotion)
                ((raw * 2f).roundToInt() / 2f).coerceIn(0f, 4.5f)
            }
        }
    }

    // Smooth focusFactor quantized to 20 pre-cached steps (1.0f at center -> 0.0f pure grayscale by slot 2 when enabled)
    val satStep by remember(index, itemCount, carouselConfig.monochromeFadeOuter, carouselConfig.infiniteLoop) {
        derivedStateOf {
            val steps = VerticalCarouselMath.SATURATION_QUANTIZATION_STEPS
            if (!carouselConfig.monochromeFadeOuter) {
                steps
            } else {
                val offset = currentOffset()
                val sat = VerticalCarouselMath.cardSaturation(offset)
                (sat * steps.toFloat()).roundToInt().coerceIn(0, steps)
            }
        }
    }
    val activeSaturationFilter = saturationFilters[satStep]
    val quantizedSat = (satStep.toFloat() / VerticalCarouselMath.SATURATION_QUANTIZATION_STEPS.toFloat())
        .coerceIn(0f, 1f)
    val displayAccent = remember(accent, satStep) { desaturateColor(accent, quantizedSat) }
    val displaySecondaryAccent = remember(secondaryAccent, satStep) { desaturateColor(secondaryAccent, quantizedSat) }

    val outerCornerDp = carouselConfig.cornerRadiusDp.dp
    val outerShape = remember(outerCornerDp) { RoundedCornerShape(outerCornerDp) }
    val slabScaleRatio = (carouselConfig.slabThicknessDp / VerticalCarouselMath.MAX_SLAB_THICKNESS_DP)
        .coerceIn(0f, 1.5f)
    val isOutwardTilt = carouselConfig.tiltDirection == CarouselTiltDirection.OUTWARD
    val isFlatTilt = carouselConfig.tiltDirection == CarouselTiltDirection.FLAT

    val photoRequest = remember(content.photoUrl, context) {
        content.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(640, 480)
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
                .size(640, 480)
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
    val slabBaseColor = remember(accent, secondaryAccent, satStep) {
        VerticalCarouselMath.computeJewelBevelBaseColor(
            primaryAccent = accent,
            secondaryAccent = secondaryAccent,
            saturation = quantizedSat
        )
    }
    val slabLitSideColor = remember(slabBaseColor) {
        Color(
            red = (slabBaseColor.red + (1f - slabBaseColor.red) * 0.24f).coerceIn(0f, 1f),
            green = (slabBaseColor.green + (1f - slabBaseColor.green) * 0.24f).coerceIn(0f, 1f),
            blue = (slabBaseColor.blue + (1f - slabBaseColor.blue) * 0.24f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
    val slabUndersideColor = remember(slabBaseColor) {
        Color(
            red = (slabBaseColor.red * 0.56f).coerceIn(0f, 1f),
            green = (slabBaseColor.green * 0.56f).coerceIn(0f, 1f),
            blue = (slabBaseColor.blue * 0.56f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
    val slabClipPath = remember { Path() }
    val slabBevelSheenBrush = remember(displayAccent, displaySecondaryAccent, slabLitSideColor, slabBaseColor, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.0f to slabLitSideColor,
                0.16f to displayAccent.copy(alpha = 0.64f),
                0.46f to Color.White.copy(alpha = 0.34f),
                0.80f to displaySecondaryAccent.copy(alpha = 0.48f),
                1.0f to slabBaseColor
            )
        } else {
            Brush.horizontalGradient(
                0.0f to slabLitSideColor,
                0.16f to displayAccent.copy(alpha = 0.64f),
                0.46f to Color.White.copy(alpha = 0.34f),
                0.80f to displaySecondaryAccent.copy(alpha = 0.48f),
                1.0f to slabBaseColor
            )
        }
    }
    val specularBandBrush = remember(displayAccent, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.28f to displayAccent.copy(alpha = 0.36f),
                0.50f to Color.White.copy(alpha = 0.80f),
                0.72f to displayAccent.copy(alpha = 0.36f),
                1.00f to Color.Transparent
            )
        } else {
            Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.28f to displayAccent.copy(alpha = 0.36f),
                0.50f to Color.White.copy(alpha = 0.80f),
                0.72f to displayAccent.copy(alpha = 0.36f),
                1.00f to Color.Transparent
            )
        }
    }
    val seamHighlightBrush = remember(displayAccent, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.22f to Color.White.copy(alpha = 0.42f),
                0.50f to Color.White.copy(alpha = 0.96f),
                0.78f to displayAccent.copy(alpha = 0.56f),
                1.0f to Color.Transparent
            )
        } else {
            Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.22f to Color.White.copy(alpha = 0.42f),
                0.50f to Color.White.copy(alpha = 0.96f),
                0.78f to displayAccent.copy(alpha = 0.56f),
                1.0f to Color.Transparent
            )
        }
    }
    val faceMachinedBevelBrush = remember(displayAccent, carouselConfig.cardBorderStyle) {
        when (carouselConfig.cardBorderStyle) {
            CarouselBorderStyle.NEON -> Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.56f),
                0.28f to displayAccent.copy(alpha = 0.48f),
                0.62f to Color.White.copy(alpha = 0.14f),
                1.00f to Color.Black.copy(alpha = 0.48f)
            )
            CarouselBorderStyle.GLASS -> Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.72f),
                0.35f to Color(0xFFCAE6FF).copy(alpha = 0.36f),
                0.70f to Color.White.copy(alpha = 0.18f),
                1.00f to Color.White.copy(alpha = 0.44f)
            )
            CarouselBorderStyle.CHROME -> Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.95f),
                0.25f to Color(0xFF9EA8BA).copy(alpha = 0.85f),
                0.52f to Color.White.copy(alpha = 0.98f),
                0.78f to Color(0xFF5D6778).copy(alpha = 0.88f),
                1.00f to Color(0xFFE6ECF7).copy(alpha = 0.92f)
            )
            CarouselBorderStyle.NONE -> Brush.linearGradient(
                0.0f to Color.Transparent,
                1.0f to Color.Transparent
            )
        }
    }
    val activeBorderBrush = remember(accent, secondaryAccent, carouselConfig.cardBorderStyle) {
        when (carouselConfig.cardBorderStyle) {
            CarouselBorderStyle.NEON -> Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.96f),
                0.35f to accent.copy(alpha = 1.0f),
                1.0f to secondaryAccent.copy(alpha = 0.86f)
            )
            CarouselBorderStyle.GLASS -> Brush.linearGradient(
                0.0f to Color.White.copy(alpha = 0.94f),
                0.5f to Color(0xFFD6EEFF).copy(alpha = 0.68f),
                1.0f to Color.White.copy(alpha = 0.86f)
            )
            CarouselBorderStyle.CHROME -> Brush.linearGradient(
                0.0f to Color.White,
                0.28f to Color(0xFFB5C0D4),
                0.55f to Color.White,
                0.82f to Color(0xFF7B879B),
                1.0f to Color.White
            )
            CarouselBorderStyle.NONE -> Brush.linearGradient(
                0.0f to Color.Transparent,
                1.0f to Color.Transparent
            )
        }
    }

    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val offset = currentOffset()
                    val z = VerticalCarouselMath.zIndexFor(offset) - (if (offset > 0f) 1e-5f else 0f)
                    placeable.place(0, 0, zIndex = z)
                }
            }
            .size(width = paddedCardWidth, height = paddedCardHeight)
            .graphicsLayer {
                val offset = currentOffset()
                val frame = currentFrame(offset)
                val primaryTrans = CarouselDynamicMath.cumulativeTranslationPx(
                    offset = offset,
                    cardPrimarySpanPx = cardPrimarySpanPx,
                    maxThicknessPx = maxThicknessPx,
                    zSafetyMarginPx = zSafetyMarginPx,
                    config = carouselConfig,
                    reduceMotion = reduceMotion
                ) * frame.primaryStretchFactor
                if (isHorizontal) {
                    translationX = primaryTrans
                    translationY = frame.crossAxisOffsetPx
                } else {
                    translationX = frame.crossAxisOffsetPx
                    translationY = primaryTrans
                }
                scaleX = frame.scale
                scaleY = frame.scale
                alpha = frame.alpha
                compositingStrategy = CompositingStrategy.Auto
                clip = false
            }
            .drawWithCache {
                val haloCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                val haloRadius = (maxOf(cardWidthPx, cardHeightPx) * 0.84f).coerceAtLeast(1f)
                val glowBrush = Brush.radialGradient(
                    0.0f to accent.copy(alpha = 0.56f),
                    0.46f to accent.copy(alpha = 0.24f),
                    1.0f to Color.Transparent,
                    center = haloCenter,
                    radius = haloRadius
                )
                onDrawBehind {
                    val offset = currentOffset()
                    val centerFactor = (1f - abs(offset) / 0.72f).coerceIn(0f, 1f)
                    if (centerFactor > 0.02f) {
                        val frame = currentFrame(offset)
                        val haloMult = frame.haloBloomMultiplier
                        val effectiveAlpha = (centerFactor * 0.94f * haloMult).coerceIn(0f, 1f)
                        if (effectiveAlpha > 0.01f) {
                            drawCircle(
                                brush = glowBrush,
                                alpha = effectiveAlpha,
                                radius = haloRadius * (0.86f + 0.22f * haloMult.coerceAtMost(1.5f)),
                                center = haloCenter
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 3D Center-Pivoted CoverFlow Box-Slab Layer with tunable perspective camera lens
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val offset = currentOffset()
                    val frame = currentFrame(offset)
                    cameraDistance = CarouselDynamicMath.composeCameraDistance(
                        density = density,
                        cameraPerspectivePercent = carouselConfig.cameraPerspectivePercent
                    )
                    transformOrigin = TransformOrigin.Center
                    rotationX = frame.rotationXDegrees
                    rotationY = frame.rotationYDegrees
                    rotationZ = frame.rotationZDegrees
                    clip = false
                }
                .drawBehind {
                    if (cardWidthPx <= 1f || cardHeightPx <= 1f) return@drawBehind
                    val offset = currentOffset()
                    val absOffset = abs(offset)
                    val frame = currentFrame(offset)
                    val cr = outerCornerDp.toPx()
                    val cornerRad = CornerRadius(cr, cr)
                    val faceLeft = (size.width - cardWidthPx) * 0.5f
                    val faceTop = (size.height - cardHeightPx) * 0.5f
                    val shadowMult = frame.shadowMultiplier

                    val dynamicThickness = if (isFlatTilt || maxThicknessPx <= 0.1f) {
                        0f
                    } else {
                        VerticalCarouselMath.slabThicknessPx(
                            offset = offset,
                            maxThicknessPx = maxThicknessPx,
                            reduceMotion = reduceMotion
                        )
                    }
                    val centerBlend = VerticalCarouselMath.smoothStep01(1f - (absOffset / 0.60f).coerceIn(0f, 1f))
                    val flankBlend = VerticalCarouselMath.smoothStep01((absOffset / 0.55f).coerceIn(0f, 1f))
                    val restingBottomLipPx = if (reduceMotion || isFlatTilt || slabScaleRatio <= 0.02f) {
                        0f
                    } else {
                        VerticalCarouselMath.RESTING_HERO_SLAB_DP.dp.toPx() * slabScaleRatio.coerceAtMost(1.25f) * centerBlend
                    }
                    val secondaryBoxDepthPx = if (reduceMotion || isFlatTilt || slabScaleRatio <= 0.02f) {
                        0f
                    } else {
                        VerticalCarouselMath.SECONDARY_BOX_DEPTH_DP.dp.toPx() * slabScaleRatio.coerceAtMost(1.25f) * flankBlend
                    }

                    // 1. Multi-layer 3D overlap & elevation cast shadow + floor reflection sheen
                    if (shadowMult > 0.02f) {
                        val outwardSign = when {
                            offset > 0.02f -> 1f
                            offset < -0.02f -> -1f
                            else -> 0f
                        }
                        val shadowSpreadPx = ((6.5.dp.toPx() * centerBlend) + (3.5.dp.toPx() * flankBlend)) *
                            (0.65f + 0.35f * shadowMult)
                        val shadowShiftPrimaryPx = outwardSign * 6.5.dp.toPx() * flankBlend
                        val shadowShiftDownPx = (6.dp.toPx() * centerBlend + 4.dp.toPx() * flankBlend) *
                            (0.70f + 0.30f * shadowMult)
                        val outerShadowTopLeft = if (isHorizontal) {
                            Offset(
                                x = faceLeft - shadowSpreadPx + shadowShiftPrimaryPx,
                                y = faceTop - shadowSpreadPx * 0.35f + shadowShiftDownPx
                            )
                        } else {
                            Offset(
                                x = faceLeft - shadowSpreadPx * 0.55f + 3.dp.toPx() * flankBlend,
                                y = faceTop - shadowSpreadPx + shadowShiftPrimaryPx + (4.dp.toPx() * centerBlend)
                            )
                        }
                        val outerShadowSize = Size(
                            width = cardWidthPx + shadowSpreadPx * 2f,
                            height = cardHeightPx + shadowSpreadPx * 1.65f
                        )
                        drawRoundRect(
                            color = Color.Black.copy(alpha = ((0.34f + 0.18f * centerBlend) * shadowMult).coerceIn(0f, 0.72f)),
                            topLeft = outerShadowTopLeft,
                            size = outerShadowSize,
                            cornerRadius = CornerRadius(cr + 4.dp.toPx(), cr + 4.dp.toPx())
                        )

                        // CoverFlow glossy mirror floor reflection band beneath the card (scales cleanly with reflectionShadowPercent)
                        if (centerBlend > 0.04f || (isHorizontal && absOffset < 2.2f)) {
                            val reflVisibility = if (isHorizontal) {
                                (1f - absOffset / 2.2f).coerceIn(0f, 1f)
                            } else {
                                centerBlend
                            }
                            val reflHeight = (cardHeightPx * (if (isHorizontal) 0.34f else 0.16f) * shadowMult.coerceAtMost(1.5f))
                                .coerceAtLeast(3f)
                            val reflTop = faceTop + cardHeightPx + restingBottomLipPx + 2.5.dp.toPx()
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    0.0f to displayAccent.copy(alpha = (0.32f * reflVisibility * shadowMult).coerceIn(0f, 0.52f)),
                                    0.45f to displaySecondaryAccent.copy(alpha = (0.14f * reflVisibility * shadowMult).coerceIn(0f, 0.26f)),
                                    1.0f to Color.Transparent,
                                    startY = reflTop,
                                    endY = reflTop + reflHeight
                                ),
                                topLeft = Offset(faceLeft + 3.dp.toPx(), reflTop),
                                size = Size((cardWidthPx - 6.dp.toPx()).coerceAtLeast(2f), reflHeight),
                                cornerRadius = CornerRadius(cr * 0.8f, cr * 0.8f)
                            )
                        }
                    }

                    val hasVisibleSlab = dynamicThickness > 0.25f || restingBottomLipPx > 0.25f || secondaryBoxDepthPx > 0.25f
                    if (hasVisibleSlab) {
                        val effectiveOffsetSign = if (isOutwardTilt) -offset else offset
                        val outwardBias = sin((effectiveOffsetSign.coerceIn(-1f, 1f) * (PI / 2f)).toFloat())
                        val slabTopLeft: Offset
                        val slabSize: Size
                        val undersideTopLeft: Offset
                        val undersideSize: Size
                        val coreShadowTopLeft: Offset

                        if (isHorizontal) {
                            val leftOuterWallPx = if (effectiveOffsetSign < 0f) dynamicThickness else 0f
                            val rightOuterWallPx = if (effectiveOffsetSign > 0f) dynamicThickness else 0f
                            val bottomDepthPx = maxOf(restingBottomLipPx, secondaryBoxDepthPx)
                            val slabLeft = faceLeft - leftOuterWallPx

                            undersideTopLeft = Offset(slabLeft, faceTop)
                            undersideSize = Size(
                                width = cardWidthPx + leftOuterWallPx + rightOuterWallPx,
                                height = cardHeightPx + bottomDepthPx
                            )
                            slabTopLeft = Offset(slabLeft, faceTop)
                            slabSize = Size(
                                width = cardWidthPx + leftOuterWallPx + rightOuterWallPx,
                                height = cardHeightPx + restingBottomLipPx * 0.45f
                            )
                            coreShadowTopLeft = Offset(
                                x = slabLeft + outwardBias * 4.5.dp.toPx(),
                                y = faceTop + bottomDepthPx + 2.5.dp.toPx()
                            )
                        } else {
                            val topOuterWallPx = if (effectiveOffsetSign < 0f) dynamicThickness else 0f
                            val bottomOuterWallPx = if (effectiveOffsetSign > 0f) dynamicThickness else 0f
                            val bottomExtPx = maxOf(bottomOuterWallPx, restingBottomLipPx)
                            val rightDepthPx = secondaryBoxDepthPx * 0.85f
                            val slabTop = faceTop - topOuterWallPx

                            undersideTopLeft = Offset(faceLeft, slabTop)
                            undersideSize = Size(
                                width = cardWidthPx + rightDepthPx,
                                height = cardHeightPx + topOuterWallPx + bottomExtPx
                            )
                            slabTopLeft = Offset(faceLeft, slabTop)
                            slabSize = Size(
                                width = cardWidthPx,
                                height = cardHeightPx + topOuterWallPx + bottomExtPx
                            )
                            coreShadowTopLeft = Offset(
                                x = faceLeft + rightDepthPx + 1.5.dp.toPx(),
                                y = slabTop + (3.5.dp.toPx() * centerBlend) + (outwardBias * 4.5.dp.toPx())
                            )
                        }

                        if (shadowMult > 0.02f) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = (0.56f * shadowMult).coerceIn(0f, 0.78f)),
                                topLeft = coreShadowTopLeft,
                                size = undersideSize,
                                cornerRadius = cornerRad
                            )
                        }

                        drawRoundRect(
                            color = slabUndersideColor,
                            topLeft = undersideTopLeft,
                            size = undersideSize,
                            cornerRadius = cornerRad
                        )
                        drawRoundRect(
                            color = displaySecondaryAccent.copy(alpha = 0.28f),
                            topLeft = undersideTopLeft,
                            size = undersideSize,
                            cornerRadius = cornerRad,
                            style = Stroke(width = 1.0.dp.toPx())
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

                        if (dynamicThickness > 2f) {
                            val ridgeInset = cr * 0.52f
                            val ridgeColor = Color.White.copy(alpha = (0.48f - absOffset * 0.06f).coerceIn(0.18f, 0.48f))
                            val ridgeStroke = 1.25.dp.toPx()
                            if (isHorizontal) {
                                if (effectiveOffsetSign < 0f) {
                                    drawLine(
                                        color = ridgeColor,
                                        start = Offset(faceLeft + ridgeInset * 0.3f, faceTop + ridgeInset),
                                        end = Offset(slabTopLeft.x + ridgeInset * 0.2f, slabTopLeft.y + ridgeInset),
                                        strokeWidth = ridgeStroke
                                    )
                                    drawLine(
                                        color = slabUndersideColor.copy(alpha = 0.9f),
                                        start = Offset(faceLeft + ridgeInset * 0.3f, faceTop + cardHeightPx - ridgeInset),
                                        end = Offset(slabTopLeft.x + ridgeInset * 0.2f, slabTopLeft.y + cardHeightPx - ridgeInset),
                                        strokeWidth = ridgeStroke
                                    )
                                } else if (effectiveOffsetSign > 0f) {
                                    val faceRight = faceLeft + cardWidthPx
                                    val slabRight = slabTopLeft.x + slabSize.width
                                    drawLine(
                                        color = ridgeColor,
                                        start = Offset(faceRight - ridgeInset * 0.3f, faceTop + ridgeInset),
                                        end = Offset(slabRight - ridgeInset * 0.2f, slabTopLeft.y + ridgeInset),
                                        strokeWidth = ridgeStroke
                                    )
                                    drawLine(
                                        color = slabUndersideColor.copy(alpha = 0.9f),
                                        start = Offset(faceRight - ridgeInset * 0.3f, faceTop + cardHeightPx - ridgeInset),
                                        end = Offset(slabRight - ridgeInset * 0.2f, slabTopLeft.y + cardHeightPx - ridgeInset),
                                        strokeWidth = ridgeStroke
                                    )
                                }
                            } else {
                                if (effectiveOffsetSign < 0f) {
                                    drawLine(
                                        color = ridgeColor,
                                        start = Offset(faceLeft + ridgeInset, faceTop + ridgeInset * 0.3f),
                                        end = Offset(slabTopLeft.x + ridgeInset, slabTopLeft.y + ridgeInset * 0.2f),
                                        strokeWidth = ridgeStroke
                                    )
                                } else if (effectiveOffsetSign > 0f) {
                                    val faceBottom = faceTop + cardHeightPx
                                    val slabBottom = slabTopLeft.y + slabSize.height
                                    drawLine(
                                        color = ridgeColor,
                                        start = Offset(faceLeft + ridgeInset, faceBottom - ridgeInset * 0.3f),
                                        end = Offset(slabTopLeft.x + ridgeInset, slabBottom - ridgeInset * 0.2f),
                                        strokeWidth = ridgeStroke
                                    )
                                }
                            }
                        }

                        val specAlpha = if (carouselConfig.activeSpecularSheen) {
                            VerticalCarouselMath.specularEdgeAlpha(offset, reduceMotion)
                        } else {
                            0f
                        }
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
                                            alpha = specAlpha * 0.68f
                                        )
                                    }
                                } else {
                                    val shiftX = (sweepCenter - 0.5f) * slabSize.width * 0.90f
                                    withTransform({ translate(left = shiftX, top = 0f) }) {
                                        drawRect(
                                            brush = specularBandBrush,
                                            topLeft = slabTopLeft,
                                            size = slabSize,
                                            alpha = specAlpha * 0.68f
                                        )
                                    }
                                }
                            }
                        }

                        val dim = frame.unfocusedDimAlpha
                        if (dim > 0.005f) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = (dim * 0.88f).coerceAtMost(0.75f)),
                                topLeft = slabTopLeft,
                                size = slabSize,
                                cornerRadius = cornerRad
                            )
                        }

                        val rimAlpha = (0.48f - absOffset * 0.045f + specAlpha * 0.18f).coerceIn(0.18f, 0.64f)
                        drawRoundRect(
                            color = displayAccent.copy(alpha = rimAlpha * 0.70f),
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = rimAlpha * 0.88f),
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad,
                            style = Stroke(width = 1.0.dp.toPx())
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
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
                        val cardFinishBrush = when (carouselConfig.cardFinish) {
                            CarouselCardFinish.JEWEL -> Brush.linearGradient(
                                0.0f to jewelTopLeft,
                                0.52f to jewelCenterCore,
                                1.0f to jewelBottomRight,
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                            CarouselCardFinish.OBSIDIAN_DARK -> Brush.linearGradient(
                                0.0f to Color(
                                    red = (0.10f + displayAccent.red * 0.08f).coerceIn(0f, 1f),
                                    green = (0.12f + displayAccent.green * 0.08f).coerceIn(0f, 1f),
                                    blue = (0.16f + displayAccent.blue * 0.09f).coerceIn(0f, 1f),
                                    alpha = 1f
                                ),
                                0.48f to Color(0xFF0E1119),
                                1.0f to Color(0xFF06080D),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                            CarouselCardFinish.FROSTED_GLASS -> Brush.linearGradient(
                                0.0f to Color(
                                    red = (0.20f + displayAccent.red * 0.24f).coerceIn(0f, 1f),
                                    green = (0.24f + displayAccent.green * 0.24f).coerceIn(0f, 1f),
                                    blue = (0.32f + displayAccent.blue * 0.24f).coerceIn(0f, 1f),
                                    alpha = 0.76f
                                ),
                                0.50f to Color(0xAA161E2C),
                                1.0f to Color(0xC00B101A),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                        }
                        val glassCatchlight = Brush.radialGradient(
                            0.0f to Color.White.copy(
                                alpha = if (carouselConfig.cardFinish == CarouselCardFinish.FROSTED_GLASS) 0.32f else 0.21f
                            ),
                            0.46f to Color.White.copy(alpha = 0.06f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width * 0.18f, size.height * 0.14f),
                            radius = (maxOf(size.width, size.height) * 0.74f).coerceAtLeast(1f)
                        )
                        val iconGroundingShadow = Brush.radialGradient(
                            0.0f to Color.Black.copy(alpha = 0.34f),
                            0.56f to Color.Black.copy(alpha = 0.13f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 0.55f),
                            radius = (minOf(size.width, size.height) * 0.58f).coerceAtLeast(1f)
                        )
                        onDrawBehind {
                            drawRect(brush = cardFinishBrush)
                            if (carouselConfig.activeSpecularSheen || carouselConfig.cardFinish == CarouselCardFinish.FROSTED_GLASS) {
                                drawRect(brush = glassCatchlight)
                            }
                            drawRect(brush = iconGroundingShadow)
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        val offset = currentOffset()
                        val absOffset = abs(offset)
                        val centerFactor = (1f - absOffset).coerceIn(0f, 1f)
                        val frame = currentFrame(offset)
                        val cr = outerCornerDp.toPx()

                        // Directional receding-edge 3D lighting gradient (darkens the angled-away side for crisp CoverFlow depth)
                        if (frame.recedingShadeAlpha > 0.01f) {
                            val shadeColor = Color.Black.copy(alpha = frame.recedingShadeAlpha)
                            val highlightColor = Color.White.copy(alpha = frame.recedingShadeAlpha * 0.22f)
                            val depthBrush = if (isHorizontal) {
                                if (frame.rotationYDegrees > 0f) {
                                    Brush.horizontalGradient(
                                        0.0f to highlightColor,
                                        0.42f to Color.Transparent,
                                        1.0f to shadeColor
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        0.0f to shadeColor,
                                        0.58f to Color.Transparent,
                                        1.0f to highlightColor
                                    )
                                }
                            } else {
                                if (frame.rotationXDegrees > 0f) {
                                    Brush.verticalGradient(
                                        0.0f to shadeColor,
                                        0.58f to Color.Transparent,
                                        1.0f to highlightColor
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        0.0f to highlightColor,
                                        0.42f to Color.Transparent,
                                        1.0f to shadeColor
                                    )
                                }
                            }
                            drawRect(
                                brush = depthBrush,
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        // Tunable unfocused card dimming scrim
                        val shadeAlpha = frame.unfocusedDimAlpha
                        if (shadeAlpha > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(alpha = shadeAlpha),
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        // Configurable Card Frame Border (Neon / Glass / Chrome / None) & Thickness
                        val borderThickDp = carouselConfig.cardBorderThicknessDp
                        if (carouselConfig.cardBorderStyle != CarouselBorderStyle.NONE) {
                            val bevelInset = (borderThickDp * 0.8f).dp.toPx()
                            val innerCr = (cr - bevelInset).coerceAtLeast(0f)
                            drawRoundRect(
                                brush = faceMachinedBevelBrush,
                                cornerRadius = CornerRadius(cr),
                                style = Stroke(width = borderThickDp.dp.toPx())
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = (0.24f - absOffset * 0.025f).coerceIn(0.08f, 0.24f)),
                                topLeft = Offset(bevelInset, bevelInset),
                                size = Size(
                                    width = (size.width - bevelInset * 2f).coerceAtLeast(1f),
                                    height = (size.height - bevelInset * 2f).coerceAtLeast(1f)
                                ),
                                cornerRadius = CornerRadius(innerCr),
                                style = Stroke(width = 0.85.dp.toPx())
                            )
                        }

                        // Inner-hinge specular crease highlight along the leading 3D edge
                        val specAlpha = if (carouselConfig.activeSpecularSheen) {
                            VerticalCarouselMath.specularEdgeAlpha(offset, reduceMotion)
                        } else {
                            0f
                        }
                        val seamFade = VerticalCarouselMath.smoothStep01(((absOffset - 0.02f) / 0.18f).coerceIn(0f, 1f))
                        val seamAlpha = (specAlpha * seamFade).coerceIn(0f, 0.92f)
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
                                        strokeWidth = 1.7.dp.toPx(),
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
                                        strokeWidth = 1.7.dp.toPx(),
                                        alpha = seamAlpha
                                    )
                                }
                            }
                        }

                        // Crisp lit neon / glass / chrome hero rim + optional animated twin comet border light sweep
                        if (centerFactor > 0.02f) {
                            val rimMult = frame.rimGlowMultiplier
                            if (rimMult > 0.02f && carouselConfig.cardBorderStyle != CarouselBorderStyle.NONE) {
                                drawRoundRect(
                                    color = accent.copy(alpha = (centerFactor * 0.34f * rimMult).coerceIn(0f, 0.85f)),
                                    cornerRadius = CornerRadius(cr),
                                    style = Stroke(width = (borderThickDp * 2.15f * (0.75f + 0.25f * rimMult)).dp.toPx())
                                )
                                drawRoundRect(
                                    brush = activeBorderBrush,
                                    alpha = (centerFactor * 0.96f * rimMult.coerceAtMost(1.25f)).coerceIn(0f, 1f),
                                    cornerRadius = CornerRadius(cr),
                                    style = Stroke(width = borderThickDp.dp.toPx())
                                )
                            }
                            if (!reduceMotion && carouselConfig.heroBorderLightSweep && centerFactor > 0.20f) {
                                val phaseRad = currentBorderSweepPhase()
                                val halfW = size.width * 0.5f
                                val halfH = size.height * 0.5f
                                val cometRadius = (maxOf(size.width, size.height) * 0.56f).coerceAtLeast(1f)
                                val sweepStrokePx = (borderThickDp + 1.5f).coerceIn(2.0f, 5.5f).dp.toPx()
                                val c1 = Offset(
                                    x = halfW + cos(phaseRad) * halfW,
                                    y = halfH + sin(phaseRad) * halfH
                                )
                                val c2 = Offset(
                                    x = halfW - cos(phaseRad) * halfW,
                                    y = halfH - sin(phaseRad) * halfH
                                )
                                drawRoundRect(
                                    brush = Brush.radialGradient(
                                        0.0f to Color.White.copy(alpha = 0.98f * centerFactor),
                                        0.38f to accent.copy(alpha = 0.85f * centerFactor),
                                        1.0f to Color.Transparent,
                                        center = c1,
                                        radius = cometRadius
                                    ),
                                    cornerRadius = CornerRadius(cr),
                                    style = Stroke(width = sweepStrokePx)
                                )
                                drawRoundRect(
                                    brush = Brush.radialGradient(
                                        0.0f to Color.White.copy(alpha = 0.82f * centerFactor),
                                        0.38f to secondaryAccent.copy(alpha = 0.72f * centerFactor),
                                        1.0f to Color.Transparent,
                                        center = c2,
                                        radius = cometRadius * 0.85f
                                    ),
                                    cornerRadius = CornerRadius(cr),
                                    style = Stroke(width = sweepStrokePx * 0.85f)
                                )
                            }
                            if (frame.magneticFlashAlpha > 0.04f) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = (frame.magneticFlashAlpha * 0.24f).coerceIn(0f, 0.32f)),
                                    cornerRadius = CornerRadius(cr)
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val artScale = (carouselConfig.artworkScalePercent / 100f).coerceIn(0.65f, 1.30f)
                val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && quantizedBlurDp > 0.25f) {
                    Modifier.blur(quantizedBlurDp.dp)
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurModifier)
                        .graphicsLayer {
                            val offset = currentOffset()
                            val frame = currentFrame(offset)
                            val shift = VerticalCarouselMath.innerParallaxOffsetPx(
                                offset = offset,
                                maxParallaxPx = maxParallaxPx * frame.parallaxBoost,
                                reduceMotion = reduceMotion
                            )
                            if (isHorizontal) {
                                translationX = shift
                                translationY = 0f
                            } else {
                                translationX = 0f
                                translationY = shift
                            }
                            scaleX = artScale
                            scaleY = artScale
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && quantizedBlurDp > 0.25f) {
                                alpha = (1f - quantizedBlurDp * 0.07f).coerceIn(0.68f, 1f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        photoRequest != null -> {
                            AsyncImage(
                                model = photoRequest,
                                contentDescription = content.title,
                                contentScale = if (content.fitCoverToFrame) ContentScale.Crop else ContentScale.Fit,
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
                                    .padding(horizontal = 18.dp, vertical = 15.dp)
                            )
                        }
                        content.consoleId != null -> {
                            ConsoleHardwareEmblem(
                                consoleId = content.consoleId,
                                primaryAccent = Color.White.copy(alpha = 0.94f),
                                secondaryAccent = displayAccent,
                                strokeAlpha = 0.94f,
                                modifier = Modifier.size(width = cardWidth * 0.58f, height = cardHeight * 0.56f)
                            )
                        }
                        content.silhouette != null -> {
                            ConsoleSilhouetteEmblem(
                                silhouette = content.silhouette,
                                primaryAccent = Color.White.copy(alpha = 0.94f),
                                secondaryAccent = displayAccent,
                                strokeAlpha = 0.94f,
                                modifier = Modifier.size(width = cardWidth * 0.54f, height = cardHeight * 0.54f)
                            )
                        }
                    }
                }

                // Optional focused Hero Game Count / Custom Badge overlay
                val badgeLabel = content.customBadgeText ?: if (content.gameCount >= 0) {
                    if (content.gameCount == 1) "1 Game" else "${content.gameCount} Games"
                } else null
                if (carouselConfig.showHeroGameCount && !badgeLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xCC090E18),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .graphicsLayer {
                                alpha = (1f - abs(currentOffset()) / 0.48f).coerceIn(0f, 1f)
                            }
                            .border(
                                width = 1.dp,
                                color = accent.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(999.dp)
                            )
                            .testTag("carousel_card_game_count_${content.id}")
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}
