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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Orientation of the unified axis-symmetric thick-slab 3D fold console carousel:
 * - [VERTICAL]: Single Screen Mode (full-height 55% left vertical 16:10 3D fold carousel + 45% right centered metadata).
 * - [HORIZONTAL]: Dual Screen Mode Top Screen (full-bleed horizontal 4:3 90°-rotated twin 3D fold carousel).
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

/**
 * Pure-Kotlin axis-unified 3D fold geometry shared identically by Single-Screen Vertical (`rotationX`, Y translation)
 * and Dual-Screen Horizontal (`rotationY`, X translation):
 * - Circular wrap-around & tight `2.08x` primary-dimension perspective
 * - `±68° -> ±49°` inward/outward 3D fold angles along the active scroll axis
 * - Large focused hero (`1.12x`) shrinking sharply out of focus (`0.68x` at `±1`, `0.52x` at `±2`) so
 *   1 complete upcoming console card on each side sits cleanly inside the full-bleed viewport without cut-off
 * - Collision-free cumulative 3D slab bounding-box spacing (`halfExtent(θ)` & `halfZ(θ)` + perspective
 *   compensation + `10.dp` Z-safety margin + progressive gap)
 * - Heavy bounce-free exponential ease-out settle (`0.115f` per 60Hz frame, `0.0004f` snap)
 * - Continuous float `zIndex = -abs(offset)` and soft `6% / 94%` screen-edge fade stops.
 * Zero Android/Compose dependencies for direct JVM testing.
 */
object VerticalCarouselMath {
    const val CARD_ASPECT_RATIO = 16f / 10f
    const val HORIZONTAL_CARD_ASPECT_RATIO = 4f / 3f
    const val MAX_VISIBLE_OFFSET = 2

    // Calibrated 3D perspective matching ~2.40f * primaryCardSpan (1 Skia/Compose camera unit = 72 px)
    const val CAMERA_DISTANCE_CARD_HEIGHT_FACTOR = 2.40f
    const val SKIA_CAMERA_UNIT_PX = 72f

    // Crisp 55° 3D inward/outward fold on ±1 neighbors easing gently to 44° while dissolving
    const val PEAK_NEIGHBOR_ROTATION_X_DEGREES = 55f
    const val OUTER_FAN_ROTATION_X_DEGREES = 44f
    const val MAX_ROTATION_X_DEGREES = 76f

    // Slightly compact hero + shrunk ±1 neighbors so all 3 fit 100% unclipped inside 88% viewport span
    const val HERO_SCALE = 1.06f
    const val NEIGHBOR_SCALE = 0.64f
    const val OUTER_2_SCALE = 0.48f
    const val OUTER_3_SCALE = 0.40f
    const val MIN_OUTER_SCALE = 0.36f
    const val MAX_SLAB_THICKNESS_DP = 13f
    const val RESTING_HERO_SLAB_DP = 4.5f

    // Generous 18.dp clear gap between hero & tilted neighbor lips + 88% 3-card safe viewport fit
    const val Z_SAFETY_MARGIN_DP = 10f
    const val CENTER_NEIGHBOR_GAP_DP = 18f
    const val OUTER_QUEUE_GAP_DP = 26f
    const val SAFE_VIEWPORT_SPAN_FRACTION = 0.88f
    const val SAFE_CROSS_AXIS_SPAN_FRACTION = 0.86f

    // Shadowbox inner hardware parallax & neighbor desaturation bloom
    const val MAX_INNER_PARALLAX_DP = 7f
    const val NEIGHBOR_SATURATION = 0.50f
    const val SATURATION_QUANTIZATION_STEPS = 12

    // Heavy exponential ease-out settle feel (zero overshoot bounce)
    const val SETTLE_LERP_FACTOR = 0.115f
    const val SETTLE_SNAP_EPSILON = 0.0004f
    private const val NANOS_PER_60HZ_FRAME = 16_666_667f

    // Zero-slice outer dissolve (0% opacity by |offset| = 1.55, well before touching screen edges)
    const val MAX_SHADE_SCRIM_ALPHA = 0.36f
    const val NEIGHBOR_LAYER_ALPHA = 0.88f
    const val OUTER_DISSOLVE_OFFSET = 1.55f
    const val EDGE_FADE_START_STOP = 0.015f
    const val EDGE_FADE_END_STOP = 0.985f
    const val VERTICAL_FADE_TOP_STOP = EDGE_FADE_START_STOP
    const val VERTICAL_FADE_BOTTOM_STOP = EDGE_FADE_END_STOP

    fun wrapIndex(index: Int, count: Int): Int {
        if (count <= 0) return 0
        val mod = index % count
        return if (mod < 0) mod + count else mod
    }

    /**
     * Infinite wrap-around step for D-Pad navigation and shoulder quick-jumps.
     */
    fun stepIndex(currentIndex: Int, delta: Int, count: Int): Int {
        if (count <= 1) return 0
        return wrapIndex(wrapIndex(currentIndex, count) + delta, count)
    }

    /**
     * Mode-aware D-Pad / stick step delta for the console landing carousel across Library & RomM:
     * - Single Screen Mode (`isSingleScreenMode = true`, vertical carousel): Up = `-1`, Down = `+1`.
     * - Dual Screen Mode (`isSingleScreenMode = false`, horizontal carousel): Left = `-1`, Right = `+1`.
     */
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

    /**
     * Signed shortest circular offset from [visualPosition] to [itemIndex] in `[-count/2, +count/2]`.
     * Negative values sit above/left of center; positive values sit below/right of center.
     */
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
     * Returns unique visible item slots within ±[maxHalfWindow] around [visualPosition],
     * preventing duplicate cards when [count] <= 2 * maxHalfWindow + 1.
     */
    fun visibleSlots(
        visualPosition: Float,
        count: Int,
        maxHalfWindow: Int = MAX_VISIBLE_OFFSET
    ): List<VerticalCarouselSlot> {
        if (count <= 0) return emptyList()
        val window = maxHalfWindow.coerceIn(1, 4)
        val cutoff = window.toFloat() + 0.65f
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

    /**
     * Camera distance in pixels (`~2.08f * primaryCardSpanPx`) for 3D foreshortening & projection math.
     */
    fun cameraDistancePx(primaryCardSpanPx: Float): Float =
        (CAMERA_DISTANCE_CARD_HEIGHT_FACTOR * primaryCardSpanPx).coerceAtLeast(180f)

    /**
     * Density-scaled Compose `GraphicsLayerScope.cameraDistance` matching `2.08f * primaryCardSpanPx`
     * without clipping near tilted corners (`1.0f` Compose camera unit = `72f` physical pixels).
     */
    fun composeCameraDistance(primaryCardSpanPx: Float): Float =
        (cameraDistancePx(primaryCardSpanPx) / SKIA_CAMERA_UNIT_PX).coerceAtLeast(4f)

    /**
     * Exponential ease-out settle step: `pos += (target - pos) * 0.115f` per 60Hz frame until
     * within `0.0004f`, with zero overshoot bounce and smooth frame-time scaling on 90/120Hz displays.
     */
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

    private fun foldAngleMagnitudeDegrees(absOffset: Float): Float {
        if (absOffset < 0.0001f) return 0f
        val magnitude = if (absOffset <= 1f) {
            PEAK_NEIGHBOR_ROTATION_X_DEGREES * sin(absOffset * (PI.toFloat() * 0.5f))
        } else {
            val t = ((absOffset - 1f) / 2f).coerceIn(0f, 1f)
            val eased = 1f - (1f - t) * (1f - t)
            PEAK_NEIGHBOR_ROTATION_X_DEGREES +
                (OUTER_FAN_ROTATION_X_DEGREES - PEAK_NEIGHBOR_ROTATION_X_DEGREES) * eased
        }
        return magnitude.coerceIn(0f, MAX_ROTATION_X_DEGREES)
    }

    /**
     * Vertical 3D inward/outward fold angle along X-axis clamped to ±82° (`0°` when [reduceMotion]):
     * - Above center (`offset < 0`): `+68°` at `-1` (top outer edge folds away `+Z`, bottom inner edge faces camera).
     * - Below center (`offset > 0`): `-68°` at `+1` (bottom outer edge folds away `+Z`, top inner edge faces camera).
     * - Outer `±2`/`±3` cards ease back toward `±49°`.
     */
    fun rotationXDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        val a = abs(offset)
        if (reduceMotion || a < 0.0001f) return 0f
        val sign = if (offset > 0f) -1f else 1f
        return sign * foldAngleMagnitudeDegrees(a)
    }

    /**
     * Horizontal 3D inward/outward fold angle along Y-axis for Dual-Screen Mode (`0°` when [reduceMotion]):
     * Exact 90°-rotated twin of [rotationXDegrees]:
     * - Left of center (`offset < 0`): `-68°` at `-1` (left outer edge folds away `+Z`, right inner wall faces center).
     * - Right of center (`offset > 0`): `+68°` at `+1` (right outer edge folds away `+Z`, left inner wall faces center).
     * - Outer `±2`/`±3` cards ease back toward `±49°`.
     */
    fun rotationYDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        val a = abs(offset)
        if (reduceMotion || a < 0.0001f) return 0f
        val sign = if (offset > 0f) 1f else -1f
        return sign * foldAngleMagnitudeDegrees(a)
    }

    /**
     * Large focused hero pop (`1.12f`) shrinking decisively to `0.68f` on immediate `±1` neighbors
     * and `0.52f` at `±2` so 1 upcoming card on each side fits completely on screen without cut-off.
     */
    fun scale(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> {
                val eased = (1f - cos(a * PI.toFloat())) * 0.5f
                HERO_SCALE + (NEIGHBOR_SCALE - HERO_SCALE) * eased
            }
            a <= 2f -> NEIGHBOR_SCALE + (OUTER_2_SCALE - NEIGHBOR_SCALE) * (a - 1f)
            a <= 3f -> OUTER_2_SCALE + (OUTER_3_SCALE - OUTER_2_SCALE) * (a - 2f)
            else -> (OUTER_3_SCALE - (a - 3f) * 0.06f).coerceAtLeast(MIN_OUTER_SCALE)
        }
    }

    /**
     * Smooth 3D extruded slab thickness in pixels widening organically as cards tilt away from
     * center (`0` dynamic extrusion at center, `76%` at ±1, `92%` at ±2, `100%` by ±3; `0` when [reduceMotion]).
     */
    fun slabThicknessPx(
        offset: Float,
        maxThicknessPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion || abs(offset) < 0.01f || maxThicknessPx <= 0f) return 0f
        val a = abs(offset)
        val fraction = when {
            a <= 1f -> {
                val eased = (1f - cos(a * PI.toFloat())) * 0.5f
                eased * 0.76f
            }
            a <= 2f -> 0.76f + (a - 1f) * 0.16f
            else -> (0.92f + ((a - 2f).coerceIn(0f, 1f)) * 0.08f).coerceAtMost(1f)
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
     * Unprojected 3D primary-axis half-extent `halfExtent(θ)` of a tilted thick slab at [offset].
     */
    fun slabHalfYPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val safeSpan = cardHeightPx.coerceAtLeast(1f)
        val s = scale(offset)
        val tLocal = unscaledEffectiveThicknessPx(offset, maxThicknessPx, reduceMotion)
        val thetaRad = foldAngleMagnitudeDegrees(if (reduceMotion) 0f else abs(offset)) * (PI.toFloat() / 180f)
        return s * ((0.5f * safeSpan + tLocal) * cos(thetaRad) + 0.5f * tLocal * sin(thetaRad))
    }

    /**
     * Unprojected local 3D Z half-extent `halfZ_local(θ)` of the unscaled inner rotated layer at [offset].
     */
    fun slabHalfZPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val safeSpan = cardHeightPx.coerceAtLeast(1f)
        val tLocal = unscaledEffectiveThicknessPx(offset, maxThicknessPx, reduceMotion)
        val thetaRad = foldAngleMagnitudeDegrees(if (reduceMotion) 0f else abs(offset)) * (PI.toFloat() / 180f)
        return 0.5f * safeSpan * sin(thetaRad) + 0.5f * tLocal * cos(thetaRad)
    }

    /**
     * Exact local-camera + outer-scale projected primary-axis reaches `(towardCenterPx, awayFromCenterPx)`
     * including the extruded beveled slab wall, drop-shadow margin, and [zSafetyMarginPx] so tilted edges
     * never touch or overlap the focused hero slab at rest or mid-fold (`±0.5`).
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

        // Inner layer rotates unscaled safeSpan against local cameraDistance = 2.40f * safeSpan,
        // THEN outer layer scales projected coordinates by s.
        val camDistLocal = cameraDistancePx(safeSpan)
        val a = abs(offset)
        val thetaRad = foldAngleMagnitudeDegrees(a) * (PI.toFloat() / 180f)
        val tLocal = unscaledEffectiveThicknessPx(offset, maxThicknessPx, reduceMotion = false)
        val shadowPadLocal = maxThicknessPx * 0.24f
        val safeZ = zSafetyMarginPx.coerceAtLeast(0f)

        val localNearPrimary = (0.5f * safeSpan + tLocal + shadowPadLocal) * cos(thetaRad)
        val localFarPrimary = (0.5f * safeSpan + shadowPadLocal * 0.5f) * cos(thetaRad)
        val localHalfZ = 0.5f * safeSpan * sin(thetaRad)

        val nearProjectedLocal = localNearPrimary *
            (camDistLocal / (camDistLocal - localHalfZ).coerceAtLeast(camDistLocal * 0.38f))
        val farProjectedLocal = localFarPrimary *
            (camDistLocal / (camDistLocal + localHalfZ + safeZ))

        val nearReach = s * nearProjectedLocal
        val farReach = s * farProjectedLocal

        val w = (a / 0.30f).coerceIn(0f, 1f)
        val smoothW = w * w * (3f - 2f * w)
        val zClearance = safeZ * sin(thetaRad) * 0.45f

        val towardCenter = flatHalf * (1f - smoothW) + nearReach * smoothW + zClearance
        val awayFromCenter = flatHalf * (1f - smoothW) + farReach * smoothW + zClearance * 0.5f
        return towardCenter to awayFromCenter
    }

    /**
     * Positive-direction (`+Y` or `+X`) projected screen reach from card center at [offset].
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
        return when {
            offset >= 0.35f -> awayFromCenter
            offset <= -0.35f -> towardCenter
            else -> {
                val t = ((offset + 0.35f) / 0.70f).coerceIn(0f, 1f)
                val s = t * t * (3f - 2f * t)
                towardCenter * (1f - s) + awayFromCenter * s
            }
        }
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
     * Progressive inter-slab clear gap ramping smoothly from [centerGapPx] (`~8.dp` between `0` and `±1`)
     * up to [outerGapPx] (`~24.dp` for outer slots).
     */
    fun progressiveGapPx(
        midAbsOffset: Float,
        centerGapPx: Float,
        outerGapPx: Float
    ): Float {
        val t = ((midAbsOffset - 0.5f) / 2.0f).coerceIn(0f, 1f)
        val smooth = t * t * (3f - 2f * t)
        return centerGapPx + (outerGapPx - centerGapPx) * smooth
    }

    /**
     * Required collision-free center-to-center distance between adjacent slots at [offset] and `offset + 1`.
     */
    fun pairStepYPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val forwardCurrent = projectedReachDownPx(offset, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val backwardNext = projectedReachUpPx(offset + 1f, cardHeightPx, maxThicknessPx, zSafetyMarginPx, reduceMotion)
        val clearGap = progressiveGapPx(abs(offset + 0.5f), centerGapPx, outerGapPx)
        return forwardCurrent + backwardNext + clearGap
    }

    /**
     * Continuous, odd-symmetric cumulative bounding-box translation (`pos(u + 1) - pos(u) == pairStepYPx(u)`
     * for all real `u`) guaranteeing zero slab collision at rest, dragging, and mid-fold (`±0.5`) along
     * either Y (Vertical mode, passing `cardHeightPx`) or X (Horizontal mode, passing `cardWidthPx`).
     */
    fun cumulativeTranslationYPx(
        offset: Float,
        cardHeightPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val a = abs(offset)
        if (a < 0.0001f) return 0f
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
        val midCenterStep = pairStepYPx(
            offset = -0.5f,
            cardHeightPx = cardHeightPx,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            centerGapPx = centerGapPx,
            outerGapPx = outerGapPx,
            reduceMotion = reduceMotion
        )
        if (offset <= 0.5f) {
            return midCenterStep * offset
        }
        val steps = ceil((offset - 0.5f).toDouble()).toInt().coerceAtLeast(1)
        val base = offset - steps.toFloat()
        var acc = midCenterStep * base
        for (k in 0 until steps) {
            acc += pairStepYPx(
                offset = base + k.toFloat(),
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

    /**
     * Horizontal 90°-rotated twin of [cumulativeTranslationYPx] for Dual-Screen Top Screen,
     * computing collision-free cumulative X translation from [cardWidthPx].
     */
    fun cumulativeTranslationXPx(
        offset: Float,
        cardWidthPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float,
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

    /**
     * 1-slot drag pitch matching the center-to-neighbor cumulative step along the active axis.
     */
    fun dragStepPx(
        primaryCardSpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float,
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
        outerGapPx: Float,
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
     * Crisp opacity for the focused hero (`1.0f`) and `±1` upcoming cards (`0.88f`), dissolving smoothly
     * to `0.0f` by `|offset| = 1.95f` so only 1 upcoming card per side is visible at rest and outer cards
     * glide in/out during transitions without ever getting cut in half by viewport edges.
     */
    fun layerAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> 1.00f - a * (1.00f - NEIGHBOR_LAYER_ALPHA)
            a < OUTER_DISSOLVE_OFFSET -> {
                val t = ((a - 1f) / (OUTER_DISSOLVE_OFFSET - 1f)).coerceIn(0f, 1f)
                val eased = t * t * (3f - 2f * t)
                NEIGHBOR_LAYER_ALPHA * (1f - eased)
            }
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    /**
     * Lightened progressive dark scrim capped at `0.38f` so `±1` upcoming cards stay bright and legible.
     */
    fun shadeScrimAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> a * 0.16f
            a <= 2f -> 0.16f + (a - 1f) * 0.14f
            else -> MAX_SHADE_SCRIM_ALPHA
        }.coerceIn(0f, MAX_SHADE_SCRIM_ALPHA)
    }

    /**
     * Dynamic normalized sweep center (`[0.14, 0.86]`) for the specular glint travelling across
     * the thick 3D rounded slab edges as cards swing into and out of center.
     */
    fun specularSweepFraction(offset: Float): Float {
        val clamped = offset.coerceIn(-2.5f, 2.5f)
        return (0.5f + 0.36f * sin(clamped * (PI.toFloat() * 0.5f))).coerceIn(0.14f, 0.86f)
    }

    /**
     * Specular highlight alpha along the swinging 3D rounded slab edge, peaking mid-fold (`|offset| ~ 0.6..1.1`).
     */
    fun specularEdgeAlpha(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion) return 0f
        val a = abs(offset)
        if (a < 0.03f) return 0f
        val rise = (a / 0.55f).coerceIn(0f, 1f)
        val fall = (1f - ((a - 0.85f).coerceAtLeast(0f) / 2.6f)).coerceIn(0.24f, 1f)
        return (0.82f * rise * fall).coerceIn(0f, 0.82f)
    }

    /**
     * Total outer-to-outer pixel span occupied by the 3 visible cards (`-1`, `0`, `+1`) at rest.
     */
    fun threeCardTotalSpanPx(
        primaryCardSpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        centerGapPx: Float,
        outerGapPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val safePrimary = primaryCardSpanPx.coerceAtLeast(1f)
        val neighborCenter = cumulativeTranslationYPx(
            offset = 1f,
            cardHeightPx = safePrimary,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            centerGapPx = centerGapPx,
            outerGapPx = outerGapPx,
            reduceMotion = reduceMotion
        )
        val neighborOuterReach = projectedReachDownPx(
            offset = 1f,
            cardHeightPx = safePrimary,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            reduceMotion = reduceMotion
        )
        return 2f * (neighborCenter + neighborOuterReach)
    }

    /**
     * Solves the exact maximum base primary card span (`cardHeightPx` in Vertical mode, `cardWidthPx`
     * in Horizontal mode) so all 3 visible cards (`-1`, `0`, `+1`) fit 100% unclipped inside `88%` of
     * [viewportPrimarySpanPx] AND cross-axis perspective foreshortening fits comfortably inside
     * [viewportSecondarySpanPx].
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
        outerGapPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val targetPrimaryBudget = (viewportPrimarySpanPx * SAFE_VIEWPORT_SPAN_FRACTION).coerceAtLeast(80f)
        // Cross-axis perspective safety factor (~1.12x) ensures near tilted corners never clip sideways/vertically.
        val crossPerspectiveFactor = if (reduceMotion) 1.0f else 1.12f
        val maxPrimaryFromCrossAxis = (viewportSecondarySpanPx * SAFE_CROSS_AXIS_SPAN_FRACTION) /
            (secondaryPerPrimaryRatio.coerceAtLeast(0.2f) * HERO_SCALE * crossPerspectiveFactor)

        val upperCap = minOf(maxPrimaryCapPx, maxPrimaryFromCrossAxis).coerceAtLeast(minPrimaryFloorPx)
        var lo = minPrimaryFloorPx.coerceAtMost(upperCap)
        var hi = upperCap
        if (threeCardTotalSpanPx(lo, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion) >= targetPrimaryBudget) {
            // Ultra-compact viewport fallback: scale linearly below floor so 3 cards still never clip.
            val atLo = threeCardTotalSpanPx(lo, maxThicknessPx, zSafetyMarginPx, centerGapPx, outerGapPx, reduceMotion)
                .coerceAtLeast(1f)
            return (lo * (targetPrimaryBudget / atLo)).coerceAtLeast(48f)
        }
        repeat(16) {
            val mid = (lo + hi) * 0.5f
            val span = threeCardTotalSpanPx(
                primaryCardSpanPx = mid,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                centerGapPx = centerGapPx,
                outerGapPx = outerGapPx,
                reduceMotion = reduceMotion
            )
            if (span <= targetPrimaryBudget) {
                lo = mid
            } else {
                hi = mid
            }
        }
        return lo.coerceIn(48f, upperCap)
    }

    /**
     * Subtle inverse shadowbox parallax shift inside each recessed card frame (`±7.dp` max) as slabs fold.
     */
    fun innerParallaxOffsetPx(
        offset: Float,
        maxParallaxPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion || maxParallaxPx <= 0f) return 0f
        val clamped = offset.coerceIn(-1.5f, 1.5f)
        return -sin(clamped * (PI.toFloat() * 0.5f)) * maxParallaxPx
    }

    /**
     * Smooth neighbor-to-hero color saturation bloom (`1.0f` vibrant color at center, `0.50f` on `±1` neighbors).
     */
    fun cardSaturation(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion) return 1f
        val a = abs(offset).coerceIn(0f, 1f)
        val eased = (1f - cos(a * PI.toFloat())) * 0.5f
        return (1f - eased * (1f - NEIGHBOR_SATURATION)).coerceIn(NEIGHBOR_SATURATION, 1f)
    }

    /**
     * Continuous float `zIndex = -abs(offset)` so center (`0.0`) always stacks highest and adjacent
     * cards smoothly cross over without integer rounding jumps.
     */
    fun zIndexFor(offset: Float): Float = -abs(offset)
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
 * Tactile 60fps Dual-Orientation 3D Fold Console Carousel (shared identically by Library & RomM Server):
 * - **Single Screen Mode:** Full-height, unclipped Left **55%** 3D vertical fold carousel (`16:10`
 *   soft-cornered thick 3D slabs, `2.08x` tight perspective, `±68° -> ±49°` fold angles, `1.12x` large
 *   focused hero shrinking to `0.68x` on 1-above / 1-below neighbors, collision-free cumulative 3D slab
 *   spacing, continuous float `zIndex = -abs(offset)`, `0.115f` exponential settle, and `6% / 94%`
 *   screen-edge fade) + Right **45%** centered [ConsoleDetailsCard].
 * - **Dual Screen Mode (Screen 1 / Top Screen):** Full-bleed **Horizontal** `4:3` 90°-rotated twin of
 *   the exact same 3D fold carousel (`rotationY`, `2.08x * cardWidth` perspective, `1.12x -> 0.68x`
 *   1-left / 1-right neighbor framing, collision-free cumulative X spacing, and `6% / 94%` left/right fade).
 */
@Composable
fun VerticalConsoleCarousel(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    isCloudRomm: Boolean = false,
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

    // Separate unwrapped continuous visualPos and targetPos so rapid D-pad presses stack cleanly
    // along the shortest circular arc with zero wraparound jumps and zero overshoot bounce.
    var visualPos by remember { mutableFloatStateOf(safeFocused.toFloat()) }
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
        }
    }

    // Advance targetPos relative to current targetPos so rapid D-pad presses stack cleanly.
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
        }
    }

    // Heavy exponential ease-out settle loop: pos += (target - pos) * 0.115f per 60Hz frame
    // until within 0.0004f, stopping completely once settled for zero idle CPU drain.
    LaunchedEffect(targetPos, isTouchDragging, reduceMotion) {
        if (isTouchDragging) return@LaunchedEffect
        if (reduceMotion) {
            visualPos = targetPos
            return@LaunchedEffect
        }
        if (abs(targetPos - visualPos) <= VerticalCarouselMath.SETTLE_SNAP_EPSILON) {
            visualPos = targetPos
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        while (abs(targetPos - visualPos) > VerticalCarouselMath.SETTLE_SNAP_EPSILON && !isTouchDragging) {
            withFrameNanos { frameNanos ->
                val dtFrames = if (lastFrameNanos == 0L) {
                    1f
                } else {
                    VerticalCarouselMath.dtNanosToFrames(frameNanos - lastFrameNanos)
                }
                lastFrameNanos = frameNanos
                visualPos = VerticalCarouselMath.stepExponentialSettle(
                    currentPos = visualPos,
                    targetPos = targetPos,
                    dtFrames = dtFrames
                )
            }
        }
        if (!isTouchDragging) {
            visualPos = targetPos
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

    val activeItem = items.getOrNull(activeVisualIndex) ?: items[safeFocused]
    val activeDetails = remember(activeItem, isCloudRomm) {
        ConsoleDetailsCardData.fromDeckItem(activeItem, isCloudCollection = isCloudRomm)
    }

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
                activeVisualIndex = activeVisualIndex,
                reduceMotion = reduceMotion,
                orientation = orientation,
                onDragStart = {
                    isTouchDragging = true
                    explicitFlingTarget = null
                    targetPos = visualPos
                },
                onDragDeltaPos = { newPos ->
                    visualPos = newPos
                    targetPos = newPos
                },
                onDragEnd = { targetSlot ->
                    val wrapped = VerticalCarouselMath.wrapIndex(targetSlot, items.size)
                    val targetFloat = targetSlot.toFloat()
                    explicitFlingTarget = targetFloat
                    targetPos = targetFloat
                    isTouchDragging = false
                    latestOnDeckItemFocus(wrapped)
                },
                onDragCancel = {
                    val snappedSlot = visualPos.roundToInt()
                    val wrapped = VerticalCarouselMath.wrapIndex(snappedSlot, items.size)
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
            // Dual Screen Mode (Top Screen): Full-bleed Horizontal 3D Fold Carousel (zero outer padding clip).
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                stageContent(Modifier.fillMaxSize())
            }
        } else if (isNarrowPortrait) {
            // Narrow portrait fallback: Full-width vertical 3D fold stage top (55%), centered details below (45%).
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                stageContent(
                    Modifier
                        .fillMaxWidth()
                        .weight(0.55f)
                )
                ConsoleDetailsCard(
                    data = activeDetails,
                    reduceMotion = reduceMotion,
                    showRecentPlays = false,
                    isFullScreenShowcase = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.45f)
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                )
            }
        } else {
            // Single Screen Mode (Landscape): Full-height unclipped 55% Left 3D Fold Stage + 45% Right Centered Details.
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stageContent(
                    Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .padding(start = 6.dp, end = 24.dp, top = 28.dp, bottom = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ConsoleDetailsCard(
                        data = activeDetails,
                        reduceMotion = reduceMotion,
                        showRecentPlays = false,
                        isFullScreenShowcase = false,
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
    activeVisualIndex: Int,
    reduceMotion: Boolean,
    orientation: ConsoleCarouselOrientation,
    onDragStart: () -> Unit,
    onDragDeltaPos: (Float) -> Unit,
    onDragEnd: (targetSlot: Int) -> Unit,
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

    // Soft 6% / 94% fade mask along the active scroll axis right at the true viewport edges.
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

        val cardWidth: Dp
        val cardHeight: Dp
        val cardWidthPx: Float
        val cardHeightPx: Float
        val dragStepPx: Float

        val viewportWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val viewportHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val maxParallaxPx = with(density) { VerticalCarouselMath.MAX_INNER_PARALLAX_DP.dp.toPx() }

        if (isHorizontal) {
            // Dual-Screen Top Display: Solve exact 4:3 card width so all 3 cards (-1, 0, +1) fit 100%
            // unclipped inside 88% of viewport width with zero top/bottom perspective corner clipping.
            val maxCardWidthCapPx = with(density) { 296.dp.toPx() }
            val minCardWidthFloorPx = with(density) { 112.dp.toPx() }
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
            // Single-Screen Vertical Stage: Solve exact 16:10 card height so all 3 cards (-1, 0, +1) fit
            // 100% unclipped inside 88% of viewport height with generous side margin and 18.dp clear gaps.
            val maxCardHeightCapPx = with(density) { 196.dp.toPx() }
            val minCardHeightFloorPx = with(density) { 84.dp.toPx() }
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

        val visibleSlots = remember(activeVisualIndex, items.size) {
            VerticalCarouselMath.visibleSlots(
                visualPosition = activeVisualIndex.toFloat(),
                count = items.size,
                maxHalfWindow = VerticalCarouselMath.MAX_VISIBLE_OFFSET
            )
        }

        val activeEdgeFadeBrush = if (isHorizontal) horizontalEdgeFadeBrush else verticalEdgeFadeBrush

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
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
                                latestOnDragEnd(targetSlot)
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

    val shellBrush = remember {
        Brush.verticalGradient(
            0.0f to Color(0xFF171820),
            0.52f to Color(0xFF0B0C10),
            1.0f to Color(0xFF07080B)
        )
    }
    val slabBaseColor = remember { Color(0xFF090B11) }
    val slabClipPath = remember { Path() }
    val slabBevelSheenBrush = remember(accent, secondaryAccent, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.0f to Color(0xFF121520),
                0.18f to accent.copy(alpha = 0.30f),
                0.50f to Color(0xFF23283A),
                0.82f to secondaryAccent.copy(alpha = 0.24f),
                1.0f to Color(0xFF0E111A)
            )
        } else {
            Brush.horizontalGradient(
                0.0f to Color(0xFF121520),
                0.18f to accent.copy(alpha = 0.30f),
                0.50f to Color(0xFF23283A),
                0.82f to secondaryAccent.copy(alpha = 0.24f),
                1.0f to Color(0xFF0E111A)
            )
        }
    }
    // Pre-cached zero-allocation specular glint brush translated across the rounded 3D slab edge as it swings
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

    // Zero per-frame recomposition:
    // - Continuous float zIndex = -abs(offset) evaluated every frame in Layout placement.
    // - Axis-unified cumulative collision-free translation, 1.12 -> 0.68 scale shrink, and clean outer dissolve in graphicsLayer.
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
            .minimumInteractiveComponentSize()
            .size(width = cardWidth, height = cardHeight)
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
                // Contained halo radius so the radial falloff reaches Transparent strictly inside the stage bounds.
                val haloRadius = (maxOf(size.width, size.height) * 0.58f).coerceAtLeast(1f)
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
            }
    ) {
        // Unclipped 3D-tilted thick beveled slab wrapper with tight 2.08x primary-span perspective
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    if (isHorizontal) {
                        rotationX = 0f
                        rotationY = VerticalCarouselMath.rotationYDegrees(offset, reduceMotion)
                        cameraDistance = VerticalCarouselMath.composeCameraDistance(size.width)
                    } else {
                        rotationX = VerticalCarouselMath.rotationXDegrees(offset, reduceMotion)
                        rotationY = 0f
                        cameraDistance = VerticalCarouselMath.composeCameraDistance(size.height)
                    }
                    clip = false
                }
                .drawBehind {
                    if (size.width <= 1f || size.height <= 1f) return@drawBehind
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    val cr = outerCornerDp.toPx()
                    val dynamicThickness = VerticalCarouselMath.slabThicknessPx(
                        offset = offset,
                        maxThicknessPx = maxThicknessPx,
                        reduceMotion = reduceMotion
                    )
                    val restingBaseThickness = if (reduceMotion) {
                        0f
                    } else {
                        VerticalCarouselMath.RESTING_HERO_SLAB_DP.dp.toPx() * (1f - abs(offset).coerceIn(0f, 1f))
                    }
                    val effectiveThickness = maxOf(dynamicThickness, restingBaseThickness)

                    if (effectiveThickness > 0.4f) {
                        val cornerRad = CornerRadius(cr, cr)
                        val slabTopLeft: Offset
                        val slabSize: Size
                        val shadowTopLeft: Offset

                        if (isHorizontal) {
                            if (abs(offset) < 0.06f) {
                                slabTopLeft = Offset(0f, 0f)
                                slabSize = Size(size.width, size.height + effectiveThickness)
                                shadowTopLeft = Offset(0f, 3.dp.toPx())
                            } else {
                                // Cards left of center (offset < 0, -rotationY) expose their inner right beveled wall;
                                // cards right of center (offset > 0, +rotationY) expose their inner left beveled wall.
                                val exposeRightWall = offset <= 0f
                                val slabLeft = if (exposeRightWall) 0f else -effectiveThickness
                                slabTopLeft = Offset(slabLeft, 0f)
                                slabSize = Size(size.width + effectiveThickness, size.height)
                                shadowTopLeft = Offset(
                                    slabLeft + (if (exposeRightWall) 3.dp.toPx() else -3.dp.toPx()),
                                    2.5.dp.toPx()
                                )
                            }
                        } else {
                            // Cards above center (offset < 0, +rotationX) expose their bottom beveled lip;
                            // cards below center (offset > 0, -rotationX) expose their top beveled lip.
                            val exposeBottomLip = offset <= 0f
                            val slabTop = if (exposeBottomLip) 0f else -effectiveThickness
                            slabTopLeft = Offset(0f, slabTop)
                            slabSize = Size(size.width, size.height + effectiveThickness)
                            shadowTopLeft = Offset(
                                0f,
                                slabTop + (if (exposeBottomLip) 3.dp.toPx() else -2.dp.toPx())
                            )
                        }

                        // Soft drop shadow beneath the thick 3D slab edge
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.46f),
                            topLeft = shadowTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad
                        )

                        // Solid dark obsidian slab body + beveled metallic accent sheen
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

                        // Dynamic specular highlight sweeping across the thick 3D rounded slab edge in both orientations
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

                        // Lightened depth dim on the slab wall (matching 0.38f scrim cap)
                        val dim = VerticalCarouselMath.shadeScrimAlpha(offset)
                        if (dim > 0.005f) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = (dim * 0.92f).coerceAtMost(0.40f)),
                                topLeft = slabTopLeft,
                                size = slabSize,
                                cornerRadius = cornerRad
                            )
                        }

                        // Crisp beveled outer rim stroke wrapping the thick rounded slab edge
                        val rimAlpha = (0.34f - abs(offset) * 0.045f + specAlpha * 0.16f).coerceIn(0.10f, 0.48f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = rimAlpha),
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = "${content.title}, ${content.shortName}"
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .testTag("vertical_carousel_card_${content.id}")
        ) {
            // Rounded front face of the thick 3D slab
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(outerShape)
                    .background(shellBrush)
                    .drawWithContent {
                        drawContent()
                        val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                        val absOffset = abs(offset)
                        val centerFactor = (1f - absOffset).coerceIn(0f, 1f)
                        val cr = outerCornerDp.toPx()

                        // Lightened progressive depth shade scrim capped at 0.38f so neighbors stay readable
                        val shadeAlpha = VerticalCarouselMath.shadeScrimAlpha(offset)
                        if (shadeAlpha > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(alpha = shadeAlpha),
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        // Dynamic specular ridge highlight sweeping along the exposed 3D bevel seam
                        val specAlpha = VerticalCarouselMath.specularEdgeAlpha(offset, reduceMotion)
                        if (!reduceMotion && absOffset > 0.06f) {
                            val sweepCenter = VerticalCarouselMath.specularSweepFraction(offset)
                            if (isHorizontal) {
                                val seamX = if (offset < 0f) size.width - 1.dp.toPx() else 1.dp.toPx()
                                val shiftY = (sweepCenter - 0.5f) * size.height * 0.55f
                                withTransform({ translate(left = 0f, top = shiftY) }) {
                                    drawLine(
                                        brush = seamHighlightBrush,
                                        start = Offset(seamX, cr * 0.6f),
                                        end = Offset(seamX, size.height - cr * 0.6f),
                                        strokeWidth = 1.6.dp.toPx(),
                                        alpha = specAlpha.coerceIn(0.18f, 0.86f)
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
                                        strokeWidth = 1.6.dp.toPx(),
                                        alpha = specAlpha.coerceIn(0.18f, 0.86f)
                                    )
                                }
                            }
                        }

                        // Crisp hairline glass border on all cards
                        drawRoundRect(
                            color = Color.White.copy(alpha = (0.20f - absOffset * 0.025f).coerceIn(0.08f, 0.20f)),
                            cornerRadius = CornerRadius(cr),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Glowing accent border ring exclusively on active centered hero card
                        if (centerFactor > 0.02f) {
                            drawRoundRect(
                                brush = activeBorderBrush,
                                alpha = centerFactor * 0.94f,
                                cornerRadius = CornerRadius(cr),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                    .padding(9.dp)
            ) {
                // Recessed #050507 hardware art frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(innerShape)
                        .background(Color(0xFF050507))
                        .border(1.dp, Color.White.copy(alpha = 0.06f), innerShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val wash = Brush.radialGradient(
                                    0.0f to displayAccent.copy(alpha = 0.22f),
                                    0.62f to displaySecondaryAccent.copy(alpha = 0.08f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                    radius = (maxOf(size.width, size.height) * 0.62f).coerceAtLeast(1f)
                                )
                                onDrawBehind {
                                    drawRect(brush = wash)
                                }
                            }
                    )

                    // Hardware art wrapper with subtle ±7.dp shadowbox parallax & 50%->100% color bloom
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
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                            content.consoleId != null -> {
                                ConsoleHardwareEmblem(
                                    consoleId = content.consoleId,
                                    primaryAccent = displayAccent,
                                    secondaryAccent = displaySecondaryAccent,
                                    strokeAlpha = 0.94f,
                                    modifier = Modifier.size(width = cardWidth * 0.56f, height = cardHeight * 0.54f)
                                )
                            }
                            content.silhouette != null -> {
                                ConsoleSilhouetteEmblem(
                                    silhouette = content.silhouette,
                                    primaryAccent = displayAccent,
                                    secondaryAccent = displaySecondaryAccent,
                                    strokeAlpha = 0.94f,
                                    modifier = Modifier.size(width = cardWidth * 0.52f, height = cardHeight * 0.52f)
                                )
                            }
                        }
                    }

                    // Bottom-right frosted shortName badge
                    if (content.shortName.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(pillShape)
                                .background(Color(0xFF0A0A0D).copy(alpha = 0.84f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), pillShape)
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
                                color = LauncherColors.TextPrimary.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
