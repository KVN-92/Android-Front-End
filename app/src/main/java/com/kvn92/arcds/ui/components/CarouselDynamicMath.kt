package com.kvn92.arcds.ui.components

import com.kvn92.arcds.data.model.CarouselAnimationStyle
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselIdleEffect
import com.kvn92.arcds.data.model.CarouselTiltDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Resolved Compose spring / settle parameters for a [CarouselAnimationStyle] at a given speed multiplier.
 */
data class CarouselSpringParams(
    val dampingRatio: Float,
    val stiffness: Float,
    val isInstantSnap: Boolean = false
)

/**
 * Per-card real-time visual transform evaluated from [CarouselCustomizationConfig], wheel offset,
 * instantaneous scroll velocity, and resting hero idle phase.
 */
data class CarouselCardVisualFrame(
    val scale: Float,
    val rotationXDegrees: Float,
    val rotationYDegrees: Float,
    val rotationZDegrees: Float,
    val crossAxisOffsetPx: Float,
    val primaryStretchFactor: Float,
    val alpha: Float,
    val saturation: Float,
    val rimGlowMultiplier: Float,
    val shadowMultiplier: Float,
    val parallaxBoost: Float,
    val magneticFlashAlpha: Float
)

/**
 * Pure-Kotlin parameterized 3D geometry, spacing, wrapping, and 11-mode animation + 4-mode idle engine
 * shared identically by Library, RomM, and the live 3D Carousel Customizer Studio preview.
 *
 * When invoked with [CarouselCustomizationConfig.Default], every formula matches [VerticalCarouselMath]
 * defaults identically.
 */
object CarouselDynamicMath {

    fun springParamsFor(
        style: CarouselAnimationStyle,
        animationSpeed: Float
    ): CarouselSpringParams {
        val speed = animationSpeed.coerceIn(
            CarouselCustomizationConfig.MIN_ANIMATION_SPEED,
            CarouselCustomizationConfig.MAX_ANIMATION_SPEED
        )
        val speedSq = speed * speed
        return when (style) {
            CarouselAnimationStyle.SMOOTH_GLIDE -> CarouselSpringParams(
                dampingRatio = 0.96f,
                stiffness = 260f * speedSq
            )
            CarouselAnimationStyle.ARCADE_SPRING -> CarouselSpringParams(
                dampingRatio = 0.50f,
                stiffness = 340f * speedSq
            )
            CarouselAnimationStyle.SNAPPY_DETENT -> CarouselSpringParams(
                dampingRatio = 0.92f,
                stiffness = 780f * speedSq
            )
            CarouselAnimationStyle.KINETIC_SWING -> CarouselSpringParams(
                dampingRatio = 0.84f,
                stiffness = 280f * speedSq
            )
            CarouselAnimationStyle.INSTANT_SNAP -> CarouselSpringParams(
                dampingRatio = 1.0f,
                stiffness = 10_000f,
                isInstantSnap = true
            )
            CarouselAnimationStyle.CARD_FLIP_3D -> CarouselSpringParams(
                dampingRatio = 0.80f,
                stiffness = 300f * speedSq
            )
            CarouselAnimationStyle.FERRIS_ARC -> CarouselSpringParams(
                dampingRatio = 0.86f,
                stiffness = 250f * speedSq
            )
            CarouselAnimationStyle.DOMINO_WAVE -> CarouselSpringParams(
                dampingRatio = 0.78f,
                stiffness = 310f * speedSq
            )
            CarouselAnimationStyle.MAGNETIC_POP -> CarouselSpringParams(
                dampingRatio = 0.70f,
                stiffness = 380f * speedSq
            )
            CarouselAnimationStyle.PARALLAX_ROLL -> CarouselSpringParams(
                dampingRatio = 0.82f,
                stiffness = 270f * speedSq
            )
            CarouselAnimationStyle.RUBBER_BAND -> CarouselSpringParams(
                dampingRatio = 0.56f,
                stiffness = 265f * speedSq
            )
        }
    }

    fun stepIndex(
        currentIndex: Int,
        delta: Int,
        count: Int,
        infiniteLoop: Boolean
    ): Int {
        if (count <= 1) return 0
        return if (infiniteLoop) {
            VerticalCarouselMath.stepIndex(currentIndex, delta, count)
        } else {
            (currentIndex.coerceIn(0, count - 1) + delta).coerceIn(0, count - 1)
        }
    }

    fun itemOffset(
        itemIndex: Int,
        visualPosition: Float,
        count: Int,
        infiniteLoop: Boolean
    ): Float {
        if (count <= 1) return 0f
        return if (infiniteLoop) {
            VerticalCarouselMath.shortestCircularOffset(itemIndex, visualPosition, count)
        } else {
            itemIndex.coerceIn(0, count - 1).toFloat() - visualPosition
        }
    }

    fun maxHalfFlankCount(visibleCardCount: Int): Int = when {
        visibleCardCount <= 5 -> 2
        visibleCardCount <= 7 -> 3
        else -> 4
    }

    fun visibleSlots(
        visualPosition: Float,
        count: Int,
        config: CarouselCustomizationConfig
    ): List<VerticalCarouselSlot> {
        if (count <= 0) return emptyList()
        val halfFlanks = maxHalfFlankCount(config.visibleCardCount)
        val maxWindow = halfFlanks + 1
        val cutoff = halfFlanks.toFloat() + 0.88f

        if (!config.infiniteLoop) {
            val center = visualPosition.roundToInt().coerceIn(0, count - 1)
            val start = (center - maxWindow).coerceAtLeast(0)
            val end = (center + maxWindow).coerceAtMost(count - 1)
            val result = ArrayList<VerticalCarouselSlot>(end - start + 1)
            for (i in start..end) {
                val offset = i.toFloat() - visualPosition
                if (abs(offset) <= cutoff) {
                    result += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return result
        }

        if (count <= maxWindow * 2 + 1) {
            val result = ArrayList<VerticalCarouselSlot>(count)
            for (i in 0 until count) {
                val offset = VerticalCarouselMath.shortestCircularOffset(i, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    result += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return result
        }

        val center = VerticalCarouselMath.wrapIndex(visualPosition.roundToInt(), count)
        val seen = HashSet<Int>(maxWindow * 2 + 1)
        val result = ArrayList<VerticalCarouselSlot>(maxWindow * 2 + 1)
        for (delta in -maxWindow..maxWindow) {
            val idx = VerticalCarouselMath.wrapIndex(center + delta, count)
            if (seen.add(idx)) {
                val offset = VerticalCarouselMath.shortestCircularOffset(idx, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    result += VerticalCarouselSlot(index = idx, offset = offset)
                }
            }
        }
        return result
    }

    fun scaleFor(offset: Float, config: CarouselCustomizationConfig): Float {
        val hero = config.heroScale.coerceIn(
            CarouselCustomizationConfig.MIN_HERO_SCALE,
            CarouselCustomizationConfig.MAX_HERO_SCALE
        )
        val n1 = config.unfocusedScale.coerceIn(
            CarouselCustomizationConfig.MIN_UNFOCUSED_SCALE,
            CarouselCustomizationConfig.MAX_UNFOCUSED_SCALE
        )
        val n2 = (n1 * (VerticalCarouselMath.OUTER_2_SCALE / VerticalCarouselMath.NEIGHBOR_SCALE)).coerceAtLeast(0.32f)
        val n3 = (n1 * (VerticalCarouselMath.OUTER_3_SCALE / VerticalCarouselMath.NEIGHBOR_SCALE)).coerceAtLeast(0.28f)
        val n4 = (n1 * (VerticalCarouselMath.OUTER_4_SCALE / VerticalCarouselMath.NEIGHBOR_SCALE)).coerceAtLeast(0.24f)

        val a = abs(offset)
        return when {
            a <= 1f -> {
                val eased = (1f - cos(a * PI.toFloat())) * 0.5f
                hero + (n1 - hero) * eased
            }
            a <= 2f -> n1 + (n2 - n1) * VerticalCarouselMath.smoothStep01(a - 1f)
            a <= 3f -> n2 + (n3 - n2) * VerticalCarouselMath.smoothStep01(a - 2f)
            a <= 4f -> n3 + (n4 - n3) * VerticalCarouselMath.smoothStep01(a - 3f)
            else -> (n4 - (a - 4f) * 0.04f).coerceAtLeast(0.20f)
        }
    }

    fun foldAngleMagnitudeDegrees(
        absOffset: Float,
        config: CarouselCustomizationConfig
    ): Float {
        if (absOffset < 0.0001f || config.tiltDirection == CarouselTiltDirection.FLAT || config.tiltAngleDegrees <= 0.1f) {
            return 0f
        }
        val baseMag = VerticalCarouselMath.foldAngleMagnitudeDegrees(absOffset)
        val ratio = (config.tiltAngleDegrees / VerticalCarouselMath.CONVEX_ROTATION_4_DEGREES).coerceIn(0f, 1.35f)
        return (baseMag * ratio).coerceIn(0f, 62f)
    }

    fun layerAlphaFor(offset: Float, config: CarouselCustomizationConfig): Float {
        val halfFlanks = maxHalfFlankCount(config.visibleCardCount)
        val solidMax = halfFlanks.toFloat() + 0.08f
        val dissolveEnd = halfFlanks.toFloat() + 0.85f
        val a = abs(offset)
        return when {
            a <= solidMax -> 1.0f
            a < dissolveEnd -> {
                val t = ((a - solidMax) / (dissolveEnd - solidMax)).coerceIn(0f, 1f)
                1f - VerticalCarouselMath.smoothStep01(t)
            }
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    fun projectedReachesPx(
        offset: Float,
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean = false
    ): Pair<Float, Float> {
        val safeSpan = cardPrimarySpanPx.coerceAtLeast(1f)
        val s = scaleFor(offset, config)
        val flatHalf = 0.5f * safeSpan * s
        if (reduceMotion) return flatHalf to flatHalf

        val a = abs(offset)
        val angleDeg = foldAngleMagnitudeDegrees(a, config)
        if (a < 0.0001f || angleDeg < 0.05f) return flatHalf to flatHalf

        val camDistLocal = VerticalCarouselMath.cameraDistancePx(safeSpan)
        val thetaRad = angleDeg * (PI.toFloat() / 180f)
        val outerWallLocal = VerticalCarouselMath.slabThicknessPx(offset, maxThicknessPx, reduceMotion = false)
        val safeZ = zSafetyMarginPx.coerceAtLeast(0f)

        val innerHalfLocal = 0.5f * safeSpan
        val outerHalfLocal = 0.5f * safeSpan + outerWallLocal

        return if (config.tiltDirection == CarouselTiltDirection.OUTWARD) {
            val innerZ = (innerHalfLocal * sin(thetaRad)).coerceAtMost(camDistLocal * 0.42f)
            val towardCenter = s * innerHalfLocal * cos(thetaRad) *
                (camDistLocal / (camDistLocal - innerZ).coerceAtLeast(camDistLocal * 0.58f))
            val outerZ = (outerHalfLocal + safeZ * 0.5f) * sin(thetaRad)
            val awayFromCenter = s * outerHalfLocal * cos(thetaRad) *
                (camDistLocal / (camDistLocal + outerZ))
            towardCenter to awayFromCenter
        } else {
            val innerZ = (innerHalfLocal + safeZ * 0.5f) * sin(thetaRad)
            val towardCenter = s * innerHalfLocal * cos(thetaRad) *
                (camDistLocal / (camDistLocal + innerZ))
            val outerZ = (outerHalfLocal * sin(thetaRad)).coerceAtMost(camDistLocal * 0.45f)
            val awayFromCenter = s * outerHalfLocal * cos(thetaRad) *
                (camDistLocal / (camDistLocal - outerZ).coerceAtLeast(camDistLocal * 0.55f))
            towardCenter to awayFromCenter
        }
    }

    private fun reachDownPx(
        offset: Float,
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean
    ): Float {
        val (toward, away) = projectedReachesPx(
            offset = offset,
            cardPrimarySpanPx = cardPrimarySpanPx,
            maxThicknessPx = maxThicknessPx,
            zSafetyMarginPx = zSafetyMarginPx,
            config = config,
            reduceMotion = reduceMotion
        )
        return if (offset < 0f) toward else away
    }

    private fun reachUpPx(
        offset: Float,
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean
    ): Float = reachDownPx(-offset, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)

    private fun peekFractionForConfig(config: CarouselCustomizationConfig, slotIndex: Float): Float {
        // overlapPercent = +20f -> 0.80f peek (20% tucked); overlapPercent = -10f -> 1.10f peek (10% open gap)
        val basePeek = (1f - config.overlapPercent / 100f).coerceIn(0.68f, 1.15f)
        return when {
            slotIndex <= 2f -> basePeek
            slotIndex <= 3f -> (basePeek - 0.02f * VerticalCarouselMath.smoothStep01(slotIndex - 2f)).coerceIn(0.66f, 1.15f)
            else -> (basePeek - 0.02f - 0.16f * VerticalCarouselMath.smoothStep01(slotIndex - 3f)).coerceIn(0.55f, 1.15f)
        }
    }

    private fun centerStepPx(
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean
    ): Float {
        val outerHero = reachDownPx(0f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        val innerFirst = reachUpPx(1f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        val outerFirst = reachDownPx(1f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        val fullFirst = (innerFirst + outerFirst).coerceAtLeast(8f)
        val peek = peekFractionForConfig(config, 1f)
        return (outerHero + peek * fullFirst - outerFirst).coerceAtLeast(12f)
    }

    private fun outerPairStepPx(
        offset: Float,
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean
    ): Float {
        val safeU = offset.coerceAtLeast(1f)
        val peek = peekFractionForConfig(config, safeU)
        val outerCurrent = reachDownPx(safeU, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        val innerNext = reachUpPx(safeU + 1f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        val outerNext = reachDownPx(safeU + 1f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        val fullNext = (innerNext + outerNext).coerceAtLeast(8f)
        return (outerCurrent + peek * fullNext - outerNext).coerceAtLeast(10f)
    }

    private fun pairStepPx(
        offset: Float,
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean
    ): Float {
        if (offset < -0.5f) {
            return pairStepPx(-1f - offset, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        }
        val center = centerStepPx(cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        if (offset <= 0f) return center
        if (offset >= 1f) {
            return outerPairStepPx(offset, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        }
        val outer1 = outerPairStepPx(1f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        return center + (outer1 - center) * VerticalCarouselMath.smoothStep01(offset)
    }

    fun cumulativeTranslationPx(
        offset: Float,
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean = false
    ): Float {
        val a = abs(offset)
        if (a < 0.00001f) return 0f
        if (offset < 0f) {
            return -cumulativeTranslationPx(
                offset = -offset,
                cardPrimarySpanPx = cardPrimarySpanPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                config = config,
                reduceMotion = reduceMotion
            )
        }
        val center = centerStepPx(cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        if (offset <= 0.5f) return center * offset
        val steps = ceil((offset - 0.5f).toDouble()).toInt().coerceAtLeast(1)
        val base = offset - steps.toFloat()
        var acc = center * base
        for (k in 0 until steps) {
            acc += pairStepPx(
                offset = base + k.toFloat(),
                cardPrimarySpanPx = cardPrimarySpanPx,
                maxThicknessPx = maxThicknessPx,
                zSafetyMarginPx = zSafetyMarginPx,
                config = config,
                reduceMotion = reduceMotion
            )
        }
        return acc
    }

    fun dragStepPx(
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean = false
    ): Float = cumulativeTranslationPx(
        offset = 1f,
        cardPrimarySpanPx = cardPrimarySpanPx,
        maxThicknessPx = maxThicknessPx,
        zSafetyMarginPx = zSafetyMarginPx,
        config = config,
        reduceMotion = reduceMotion
    ).coerceAtLeast(24f)

    fun totalSpanPxForFlanks(
        flanksPerSide: Int,
        cardPrimarySpanPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean = false
    ): Float {
        val f = flanksPerSide.coerceIn(1, 4).toFloat()
        val pos = cumulativeTranslationPx(f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        val reach = reachDownPx(f, cardPrimarySpanPx, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
        return 2f * (pos + reach)
    }

    fun solvePrimaryCardSpanPx(
        viewportPrimarySpanPx: Float,
        viewportSecondarySpanPx: Float,
        secondaryPerPrimaryRatio: Float,
        maxPrimaryCapPx: Float,
        minPrimaryFloorPx: Float,
        maxThicknessPx: Float,
        zSafetyMarginPx: Float,
        config: CarouselCustomizationConfig,
        reduceMotion: Boolean = false
    ): Float {
        val outerFlanks = maxHalfFlankCount(config.visibleCardCount)
        val innerFlanks = (outerFlanks - 1).coerceAtLeast(1)
        val maxOuterBleedBudget = (viewportPrimarySpanPx * VerticalCarouselMath.TARGET_NINE_CARD_BLEED_SPAN_FRACTION).coerceAtLeast(140f)
        val maxInnerBudget = (viewportPrimarySpanPx * VerticalCarouselMath.MAX_SEVEN_CARD_INNER_SPAN_FRACTION).coerceAtLeast(110f)
        val maxPrimaryFromCrossAxis = (viewportSecondarySpanPx * VerticalCarouselMath.SAFE_CROSS_AXIS_SPAN_FRACTION) /
            (secondaryPerPrimaryRatio.coerceAtLeast(0.2f) * config.heroScale.coerceAtLeast(1.0f))

        val upperCap = minOf(maxPrimaryCapPx, maxPrimaryFromCrossAxis).coerceAtLeast(minPrimaryFloorPx)
        var lo = minPrimaryFloorPx.coerceAtMost(upperCap)
        var hi = upperCap

        fun fitsBudgets(candidate: Float): Boolean {
            val innerSpan = totalSpanPxForFlanks(innerFlanks, candidate, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
            val outerSpan = totalSpanPxForFlanks(outerFlanks, candidate, maxThicknessPx, zSafetyMarginPx, config, reduceMotion)
            return innerSpan <= maxInnerBudget && outerSpan <= maxOuterBleedBudget
        }

        if (!fitsBudgets(lo)) {
            val innerRatio = maxInnerBudget /
                totalSpanPxForFlanks(innerFlanks, lo, maxThicknessPx, zSafetyMarginPx, config, reduceMotion).coerceAtLeast(1f)
            val outerRatio = maxOuterBleedBudget /
                totalSpanPxForFlanks(outerFlanks, lo, maxThicknessPx, zSafetyMarginPx, config, reduceMotion).coerceAtLeast(1f)
            return (lo * minOf(innerRatio, outerRatio)).coerceAtLeast(44f)
        }

        repeat(16) {
            val mid = (lo + hi) * 0.5f
            if (fitsBudgets(mid)) lo = mid else hi = mid
        }
        return lo.coerceIn(44f, upperCap)
    }

    /**
     * Evaluates complete per-card visual transforms combining base geometry, the active [CarouselAnimationStyle],
     * and the independent combinable [CarouselIdleEffect].
     */
    fun computeCardFrame(
        offset: Float,
        velocity: Float,
        idlePhaseRad: Float,
        config: CarouselCustomizationConfig,
        isHorizontal: Boolean,
        cardSecondarySpanPx: Float,
        density: Float,
        reduceMotion: Boolean
    ): CarouselCardVisualFrame {
        val absOffset = abs(offset)
        val clampedVel = velocity.coerceIn(-10f, 10f)
        val absVel = abs(clampedVel)
        val centerFactor = (1f - absOffset).coerceIn(0f, 1f)

        var scale = scaleFor(offset, config)
        val baseAngle = if (reduceMotion) 0f else foldAngleMagnitudeDegrees(absOffset, config)
        val dirMultiplier = when (config.tiltDirection) {
            CarouselTiltDirection.INWARD -> 1f
            CarouselTiltDirection.OUTWARD -> -1f
            CarouselTiltDirection.FLAT -> 0f
        }
        val baseRotSign = if (isHorizontal) {
            (if (offset > 0f) -1f else 1f) * dirMultiplier
        } else {
            (if (offset > 0f) 1f else -1f) * dirMultiplier
        }
        var primaryTiltDeg = if (absOffset < 0.0001f) 0f else baseRotSign * baseAngle
        var secondaryTiltDeg = 0f
        var rotZDeg = 0f
        var crossAxisOffsetPx = 0f
        var primaryStretch = 1f
        var parallaxBoost = 1f
        var magneticFlash = 0f

        if (!reduceMotion) {
            when (config.animationStyle) {
                CarouselAnimationStyle.KINETIC_SWING -> {
                    val sway = (clampedVel * 3.8f).coerceIn(-22f, 22f)
                    primaryTiltDeg += sway * (0.45f + 0.55f * (1f - (absOffset / 4f).coerceIn(0f, 1f)))
                }
                CarouselAnimationStyle.CARD_FLIP_3D -> {
                    // Crisp 3D spin-in twist peaking as a card enters/exits center lock, settling flat at 0
                    val transit = sin((absOffset.coerceIn(0f, 1f) * PI).toFloat())
                    val spinSign = if (offset >= 0f) -1f else 1f
                    primaryTiltDeg += spinSign * transit * 36f
                    scale += transit * 0.08f
                }
                CarouselAnimationStyle.FERRIS_ARC -> {
                    val norm = (absOffset / 3.8f).coerceIn(0f, 1f)
                    val bow = 1f - cos(norm * (PI.toFloat() * 0.5f))
                    crossAxisOffsetPx += bow * cardSecondarySpanPx * 0.34f
                    rotZDeg += (if (isHorizontal) offset else -offset).coerceIn(-3.5f, 3.5f) * 3.4f
                }
                CarouselAnimationStyle.DOMINO_WAVE -> {
                    val motionEnergy = (absVel / 5.5f).coerceIn(0f, 1f)
                    val ripple = sin((absOffset * 1.45f - clampedVel * 0.24f) * PI.toFloat())
                    primaryTiltDeg += ripple * motionEnergy * 18f
                    crossAxisOffsetPx += ripple * motionEnergy * 9f * density
                }
                CarouselAnimationStyle.MAGNETIC_POP -> {
                    // Punchy forward surge & bright rim flash as the focused card snaps into center
                    val lockEnergy = (1f - (absOffset / 0.45f).coerceIn(0f, 1f))
                    val kineticArrival = (absVel / 6f).coerceIn(0f, 1f)
                    val popBoost = lockEnergy * (0.06f + 0.10f * kineticArrival)
                    scale += popBoost
                    magneticFlash = (lockEnergy * (0.28f + 0.72f * kineticArrival)).coerceIn(0f, 1f)
                }
                CarouselAnimationStyle.PARALLAX_ROLL -> {
                    rotZDeg += (clampedVel * 2.0f).coerceIn(-13f, 13f) * (1f - (absOffset * 0.10f).coerceIn(0f, 0.5f))
                    parallaxBoost = 1.65f
                }
                CarouselAnimationStyle.RUBBER_BAND -> {
                    primaryStretch = 1f + (absVel.coerceAtMost(8f) * 0.036f)
                    scale *= (1f - (absVel.coerceAtMost(8f) * 0.008f))
                }
                else -> Unit
            }

            // Combinable resting Hero Idle Effect (independent from scroll physics)
            when (config.idleEffect) {
                CarouselIdleEffect.NONE -> Unit
                CarouselIdleEffect.FLOATING_BREATHE -> {
                    if (centerFactor > 0.02f) {
                        val liftPx = sin(idlePhaseRad) * 5.2f * density * centerFactor
                        crossAxisOffsetPx += liftPx
                        scale += sin(idlePhaseRad) * 0.018f * centerFactor
                    }
                }
                CarouselIdleEffect.NEON_PULSE -> Unit // Handled cleanly via rimGlowMultiplier below
                CarouselIdleEffect.GENTLE_3D_HOVER -> {
                    if (centerFactor > 0.02f) {
                        primaryTiltDeg += sin(idlePhaseRad) * 5.0f * centerFactor
                        secondaryTiltDeg += cos(idlePhaseRad * 0.75f) * 3.4f * centerFactor
                    }
                }
            }
        }

        val baseRimMult = (config.heroRimGlowPercent / 100f).coerceIn(0f, 1.5f)
        val idlePulseMult = if (!reduceMotion && config.idleEffect == CarouselIdleEffect.NEON_PULSE && centerFactor > 0.02f) {
            0.70f + 0.65f * ((sin(idlePhaseRad) + 1f) * 0.5f)
        } else {
            1f
        }
        val rimGlowMult = (baseRimMult * idlePulseMult + magneticFlash * 0.55f).coerceIn(0f, 2.0f)
        val shadowMult = (config.reflectionShadowPercent / 100f).coerceIn(0f, 1.5f)

        val sat = if (config.monochromeFadeOuter) {
            VerticalCarouselMath.cardSaturation(offset, reduceMotion)
        } else {
            1.0f
        }

        return CarouselCardVisualFrame(
            scale = scale.coerceAtLeast(0.18f),
            rotationXDegrees = if (isHorizontal) secondaryTiltDeg else primaryTiltDeg,
            rotationYDegrees = if (isHorizontal) primaryTiltDeg else secondaryTiltDeg,
            rotationZDegrees = rotZDeg,
            crossAxisOffsetPx = crossAxisOffsetPx,
            primaryStretchFactor = primaryStretch,
            alpha = layerAlphaFor(offset, config),
            saturation = sat,
            rimGlowMultiplier = rimGlowMult,
            shadowMultiplier = shadowMult,
            parallaxBoost = parallaxBoost,
            magneticFlashAlpha = magneticFlash
        )
    }
}
