package com.kvn92.arcds.data.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Selects which display-mode carousel profile is being edited or previewed.
 */
enum class CarouselProfileTarget(
    val label: String,
    val shortLabel: String,
    val isVertical: Boolean
) {
    SINGLE_SCREEN("Single-Screen", "Single", true),
    DUAL_SCREEN("Dual-Screen", "Dual", false);

    val orientationLabel: String
        get() = if (isVertical) "Vertical" else "Horizontal"
}

/**
 * Selectable aspect ratio shape for 3D console cards.
 */
enum class CarouselCardAspect(
    val label: String,
    val ratio: Float
) {
    CLASSIC_4_3("4:3 Classic", 4f / 3f),
    SQUARE_1_1("1:1 Square", 1f),
    WIDE_16_9("16:9 Wide", 16f / 9f),
    TALL_3_4("3:4 Tall", 3f / 4f);

    val displayName: String get() = label

    companion object {
        fun fromStored(raw: String?): CarouselCardAspect =
            entries.firstOrNull { it.name == raw } ?: CLASSIC_4_3
    }
}

/**
 * Direction of 3D perspective rotation on unfocused cards.
 */
enum class CarouselTiltDirection(val label: String) {
    INWARD("Inward"),
    OUTWARD("Outward"),
    FLAT("Flat");

    val displayName: String get() = label

    companion object {
        fun fromStored(raw: String?): CarouselTiltDirection =
            entries.firstOrNull { it.name == raw } ?: INWARD
    }
}

/**
 * Eleven selectable scroll physics & choreography presets for the 3D console carousel.
 */
enum class CarouselAnimationStyle(
    val label: String,
    val summary: String
) {
    SMOOTH_GLIDE("Smooth Glide", "Critically damped, zero overshoot"),
    ARCADE_SPRING("Arcade Spring", "Lively elastic bounce on settle"),
    SNAPPY_DETENT("Snappy Detent", "Fast mechanical click-stop"),
    KINETIC_SWING("Kinetic Swing", "Dynamic tilt sway while scrolling"),
    INSTANT_SNAP("Instant Snap", "Zero-lag crisp stepping"),
    CARD_FLIP_3D("3D Card Flip", "Crisp spin-in twist when locking center"),
    FERRIS_ARC("Curved Ferris Arc", "Cards glide along a subtle curve"),
    DOMINO_WAVE("Domino Wave", "Staggered tilt ripple across neighbors"),
    MAGNETIC_POP("Magnetic Pop-Up", "Punchy forward zoom with glow flash"),
    PARALLAX_ROLL("Parallax Roll", "Momentum banking roll during sweeps"),
    RUBBER_BAND("Rubber Band", "Stretchy launch with cushioned snap-back");

    val shortLabel: String get() = label
    val description: String get() = summary

    companion object {
        fun fromStored(raw: String?): CarouselAnimationStyle =
            entries.firstOrNull { it.name == raw } ?: SMOOTH_GLIDE
    }
}

/**
 * Four independent resting hero animations combinable with any scroll physics preset.
 */
enum class CarouselIdleEffect(
    val label: String,
    val summary: String
) {
    NONE("None", "Still resting hero card"),
    FLOATING_BREATHE("Floating Breathe", "Gentle vertical levitation"),
    NEON_PULSE("Neon Pulse", "Soft rhythmic rim-glow breathing"),
    GENTLE_3D_HOVER("3D Hover Tilt", "Slow subtle micro-tilt shimmer");

    val displayName: String get() = label
    val description: String get() = summary

    companion object {
        fun fromStored(raw: String?): CarouselIdleEffect =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

/**
 * Built-in one-tap starter presets for the 3D Carousel Customizer Studio.
 */
enum class CarouselStarterPreset(
    val label: String,
    val summary: String
) {
    ARCDS_DEFAULT("ArcDS Default", "1.72x hero, inward 3D slabs, smooth glide"),
    CLASSIC_COVERFLOW("Classic CoverFlow", "Steep inward fan, tight tuck, kinetic swing"),
    COMPACT_DECK("Compact Deck", "7 cards, gentle tilt, snappy mechanical stop"),
    FLAT_WALL("Flat Wall", "5 flat cards, open spacing, zero 3D slab"),
    ARCADE_POP("Arcade Pop", "1.85x hero, outward fan, bouncy spring + breathe");

    val displayName: String get() = label
    val description: String get() = summary
    val config: CarouselCustomizationConfig
        get() = CarouselCustomizationConfig.forPreset(this)
}

/**
 * Identifies every individual tunable parameter in the 3D Carousel Customizer for
 * gamepad focus navigation and single-control quick reset (Y button / double-tap).
 */
enum class CarouselControlId(val label: String) {
    HERO_SCALE("Hero Card Size"),
    UNFOCUSED_SCALE("Unfocused Card Size"),
    CARD_ASPECT("Card Shape"),
    SINGLE_SCREEN_SPLIT("Single-Screen Split"),
    TILT_DIRECTION("3D Tilt Direction"),
    TILT_ANGLE("3D Tilt Angle"),
    OVERLAP_SPACING("Card Overlap / Gap"),
    SLAB_THICKNESS("3D Box Slab Depth"),
    VISIBLE_CARDS("Visible Cards"),
    INFINITE_LOOP("Carousel Wrapping"),
    CORNER_RADIUS("Corner Roundness"),
    MONOCHROME_FADE("Outer Monochrome Fade"),
    PARALLAX_DEPTH("Card Parallax Depth"),
    HERO_RIM_GLOW("Hero Neon Rim Glow"),
    REFLECTION_SHADOW("Reflection & Shadow"),
    SPECULAR_SHEEN("Active Specular Sheen"),
    BACKDROP_BRIGHTNESS("Background Brightness"),
    ANIMATION_STYLE("Scroll Animation"),
    IDLE_EFFECT("Hero Idle Effect"),
    ANIMATION_SPEED("Animation Speed")
}

/**
 * Complete per-display-mode visual, geometric, lighting, and motion configuration
 * for the 3D console carousel (Library & RomM) and live customizer studio.
 *
 * Default values match ArcDS's tuned baseline geometry 1:1.
 */
data class CarouselCustomizationConfig(
    val heroScale: Float = DEFAULT_HERO_SCALE,
    val unfocusedScale: Float = DEFAULT_UNFOCUSED_SCALE,
    val cardAspect: CarouselCardAspect = CarouselCardAspect.CLASSIC_4_3,
    val singleScreenCarouselWeight: Float = DEFAULT_SINGLE_SCREEN_WEIGHT,
    val tiltDirection: CarouselTiltDirection = CarouselTiltDirection.INWARD,
    val tiltAngleDegrees: Float = DEFAULT_TILT_ANGLE_DEGREES,
    val overlapPercent: Float = DEFAULT_OVERLAP_PERCENT,
    val slabThicknessDp: Float = DEFAULT_SLAB_THICKNESS_DP,
    val visibleCardCount: Int = DEFAULT_VISIBLE_CARDS,
    val infiniteLoop: Boolean = true,
    val cornerRadiusDp: Float = DEFAULT_CORNER_RADIUS_DP,
    val monochromeFadeOuter: Boolean = true,
    val parallaxDepthDp: Float = DEFAULT_PARALLAX_DEPTH_DP,
    val heroRimGlowPercent: Int = DEFAULT_HERO_RIM_GLOW_PERCENT,
    val reflectionShadowPercent: Int = DEFAULT_REFLECTION_SHADOW_PERCENT,
    val activeSpecularSheen: Boolean = true,
    val backdropBrightnessPercent: Int = DEFAULT_BACKDROP_BRIGHTNESS_PERCENT,
    val animationStyle: CarouselAnimationStyle = CarouselAnimationStyle.SMOOTH_GLIDE,
    val idleEffect: CarouselIdleEffect = CarouselIdleEffect.NONE,
    val animationSpeed: Float = DEFAULT_ANIMATION_SPEED
) {
    /**
     * Clamps every numeric parameter to safe visual bounds so corrupted or extreme values
     * can never break carousel projection or framing.
     */
    fun sanitized(): CarouselCustomizationConfig {
        val safeVisible = when {
            visibleCardCount <= 5 -> 5
            visibleCardCount <= 7 -> 7
            else -> 9
        }
        return copy(
            heroScale = round2(heroScale.coerceIn(MIN_HERO_SCALE, MAX_HERO_SCALE)),
            unfocusedScale = round2(unfocusedScale.coerceIn(MIN_UNFOCUSED_SCALE, MAX_UNFOCUSED_SCALE)),
            singleScreenCarouselWeight = round2(
                singleScreenCarouselWeight.coerceIn(MIN_SINGLE_SCREEN_WEIGHT, MAX_SINGLE_SCREEN_WEIGHT)
            ),
            tiltAngleDegrees = tiltAngleDegrees.coerceIn(MIN_TILT_ANGLE, MAX_TILT_ANGLE).roundToInt().toFloat(),
            overlapPercent = overlapPercent.coerceIn(MIN_OVERLAP_PERCENT, MAX_OVERLAP_PERCENT).roundToInt().toFloat(),
            slabThicknessDp = slabThicknessDp.coerceIn(MIN_SLAB_THICKNESS_DP, MAX_SLAB_THICKNESS_DP).roundToInt().toFloat(),
            visibleCardCount = safeVisible,
            cornerRadiusDp = cornerRadiusDp.coerceIn(MIN_CORNER_RADIUS_DP, MAX_CORNER_RADIUS_DP).roundToInt().toFloat(),
            parallaxDepthDp = parallaxDepthDp.coerceIn(MIN_PARALLAX_DEPTH_DP, MAX_PARALLAX_DEPTH_DP).roundToInt().toFloat(),
            heroRimGlowPercent = heroRimGlowPercent.coerceIn(MIN_LIGHTING_PERCENT, MAX_LIGHTING_PERCENT),
            reflectionShadowPercent = reflectionShadowPercent.coerceIn(MIN_LIGHTING_PERCENT, MAX_LIGHTING_PERCENT),
            backdropBrightnessPercent = backdropBrightnessPercent.coerceIn(MIN_BACKDROP_BRIGHTNESS, MAX_BACKDROP_BRIGHTNESS),
            animationSpeed = round2(animationSpeed.coerceIn(MIN_ANIMATION_SPEED, MAX_ANIMATION_SPEED))
        )
    }

    /**
     * Resets only the specified single control back to ArcDS's default value.
     */
    fun resetControl(controlId: CarouselControlId): CarouselCustomizationConfig = when (controlId) {
        CarouselControlId.HERO_SCALE -> copy(heroScale = DEFAULT_HERO_SCALE)
        CarouselControlId.UNFOCUSED_SCALE -> copy(unfocusedScale = DEFAULT_UNFOCUSED_SCALE)
        CarouselControlId.CARD_ASPECT -> copy(cardAspect = CarouselCardAspect.CLASSIC_4_3)
        CarouselControlId.SINGLE_SCREEN_SPLIT -> copy(singleScreenCarouselWeight = DEFAULT_SINGLE_SCREEN_WEIGHT)
        CarouselControlId.TILT_DIRECTION -> copy(tiltDirection = CarouselTiltDirection.INWARD)
        CarouselControlId.TILT_ANGLE -> copy(tiltAngleDegrees = DEFAULT_TILT_ANGLE_DEGREES)
        CarouselControlId.OVERLAP_SPACING -> copy(overlapPercent = DEFAULT_OVERLAP_PERCENT)
        CarouselControlId.SLAB_THICKNESS -> copy(slabThicknessDp = DEFAULT_SLAB_THICKNESS_DP)
        CarouselControlId.VISIBLE_CARDS -> copy(visibleCardCount = DEFAULT_VISIBLE_CARDS)
        CarouselControlId.INFINITE_LOOP -> copy(infiniteLoop = true)
        CarouselControlId.CORNER_RADIUS -> copy(cornerRadiusDp = DEFAULT_CORNER_RADIUS_DP)
        CarouselControlId.MONOCHROME_FADE -> copy(monochromeFadeOuter = true)
        CarouselControlId.PARALLAX_DEPTH -> copy(parallaxDepthDp = DEFAULT_PARALLAX_DEPTH_DP)
        CarouselControlId.HERO_RIM_GLOW -> copy(heroRimGlowPercent = DEFAULT_HERO_RIM_GLOW_PERCENT)
        CarouselControlId.REFLECTION_SHADOW -> copy(reflectionShadowPercent = DEFAULT_REFLECTION_SHADOW_PERCENT)
        CarouselControlId.SPECULAR_SHEEN -> copy(activeSpecularSheen = true)
        CarouselControlId.BACKDROP_BRIGHTNESS -> copy(backdropBrightnessPercent = DEFAULT_BACKDROP_BRIGHTNESS_PERCENT)
        CarouselControlId.ANIMATION_STYLE -> copy(animationStyle = CarouselAnimationStyle.SMOOTH_GLIDE)
        CarouselControlId.IDLE_EFFECT -> copy(idleEffect = CarouselIdleEffect.NONE)
        CarouselControlId.ANIMATION_SPEED -> copy(animationSpeed = DEFAULT_ANIMATION_SPEED)
    }

    /**
     * Returns the matching starter preset if this config matches it within numeric tolerance.
     */
    fun matchingPreset(): CarouselStarterPreset? =
        CarouselStarterPreset.entries.firstOrNull { preset ->
            this.visuallyEquals(forPreset(preset))
        }

    fun visuallyEquals(other: CarouselCustomizationConfig): Boolean {
        val a = sanitized()
        val b = other.sanitized()
        return abs(a.heroScale - b.heroScale) < 0.005f &&
            abs(a.unfocusedScale - b.unfocusedScale) < 0.005f &&
            a.cardAspect == b.cardAspect &&
            abs(a.singleScreenCarouselWeight - b.singleScreenCarouselWeight) < 0.005f &&
            a.tiltDirection == b.tiltDirection &&
            abs(a.tiltAngleDegrees - b.tiltAngleDegrees) < 0.5f &&
            abs(a.overlapPercent - b.overlapPercent) < 0.5f &&
            abs(a.slabThicknessDp - b.slabThicknessDp) < 0.5f &&
            a.visibleCardCount == b.visibleCardCount &&
            a.infiniteLoop == b.infiniteLoop &&
            abs(a.cornerRadiusDp - b.cornerRadiusDp) < 0.5f &&
            a.monochromeFadeOuter == b.monochromeFadeOuter &&
            abs(a.parallaxDepthDp - b.parallaxDepthDp) < 0.5f &&
            a.heroRimGlowPercent == b.heroRimGlowPercent &&
            a.reflectionShadowPercent == b.reflectionShadowPercent &&
            a.activeSpecularSheen == b.activeSpecularSheen &&
            a.backdropBrightnessPercent == b.backdropBrightnessPercent &&
            a.animationStyle == b.animationStyle &&
            a.idleEffect == b.idleEffect &&
            abs(a.animationSpeed - b.animationSpeed) < 0.005f
    }

    fun summaryLabel(): String {
        val prefix = matchingPreset()?.label ?: "Custom"
        return "$prefix • ${animationStyle.label}"
    }

    /**
     * Compact, zero-dependency JSON representation safe for DataStore and Backup exports.
     */
    fun toJson(): String {
        val c = sanitized()
        return buildString {
            append('{')
            append("\"heroScale\":"); append(c.heroScale); append(',')
            append("\"unfocusedScale\":"); append(c.unfocusedScale); append(',')
            append("\"cardAspect\":\""); append(c.cardAspect.name); append("\",")
            append("\"singleScreenCarouselWeight\":"); append(c.singleScreenCarouselWeight); append(',')
            append("\"tiltDirection\":\""); append(c.tiltDirection.name); append("\",")
            append("\"tiltAngleDegrees\":"); append(c.tiltAngleDegrees); append(',')
            append("\"overlapPercent\":"); append(c.overlapPercent); append(',')
            append("\"slabThicknessDp\":"); append(c.slabThicknessDp); append(',')
            append("\"visibleCardCount\":"); append(c.visibleCardCount); append(',')
            append("\"infiniteLoop\":"); append(c.infiniteLoop); append(',')
            append("\"cornerRadiusDp\":"); append(c.cornerRadiusDp); append(',')
            append("\"monochromeFadeOuter\":"); append(c.monochromeFadeOuter); append(',')
            append("\"parallaxDepthDp\":"); append(c.parallaxDepthDp); append(',')
            append("\"heroRimGlowPercent\":"); append(c.heroRimGlowPercent); append(',')
            append("\"reflectionShadowPercent\":"); append(c.reflectionShadowPercent); append(',')
            append("\"activeSpecularSheen\":"); append(c.activeSpecularSheen); append(',')
            append("\"backdropBrightnessPercent\":"); append(c.backdropBrightnessPercent); append(',')
            append("\"animationStyle\":\""); append(c.animationStyle.name); append("\",")
            append("\"idleEffect\":\""); append(c.idleEffect.name); append("\",")
            append("\"animationSpeed\":"); append(c.animationSpeed)
            append('}')
        }
    }

    companion object {
        const val MIN_HERO_SCALE = 1.15f
        const val MAX_HERO_SCALE = 2.00f
        const val DEFAULT_HERO_SCALE = 1.72f

        const val MIN_UNFOCUSED_SCALE = 0.48f
        const val MAX_UNFOCUSED_SCALE = 0.85f
        const val DEFAULT_UNFOCUSED_SCALE = 0.68f

        const val MIN_SINGLE_SCREEN_WEIGHT = 0.45f
        const val MAX_SINGLE_SCREEN_WEIGHT = 0.65f
        const val MIN_SPLIT_WEIGHT = MIN_SINGLE_SCREEN_WEIGHT
        const val MAX_SPLIT_WEIGHT = MAX_SINGLE_SCREEN_WEIGHT
        const val DEFAULT_SINGLE_SCREEN_WEIGHT = 0.50f

        const val MIN_TILT_ANGLE = 0f
        const val MAX_TILT_ANGLE = 55f
        const val DEFAULT_TILT_ANGLE_DEGREES = 48f

        const val MIN_OVERLAP_PERCENT = -15f
        const val MAX_OVERLAP_PERCENT = 32f
        const val DEFAULT_OVERLAP_PERCENT = 20f

        const val MIN_SLAB_THICKNESS_DP = 0f
        const val MAX_SLAB_THICKNESS_DP = 24f
        const val DEFAULT_SLAB_THICKNESS_DP = 16f

        const val DEFAULT_VISIBLE_CARDS = 9
        val VISIBLE_CARD_OPTIONS: List<Int> = listOf(5, 7, 9)
        val VALID_VISIBLE_COUNTS: List<Int> = VISIBLE_CARD_OPTIONS

        const val MIN_CORNER_RADIUS_DP = 0f
        const val MAX_CORNER_RADIUS_DP = 24f
        const val DEFAULT_CORNER_RADIUS_DP = 10f

        const val MIN_PARALLAX_DEPTH_DP = 0f
        const val MAX_PARALLAX_DEPTH_DP = 28f
        const val DEFAULT_PARALLAX_DEPTH_DP = 16f

        const val MIN_LIGHTING_PERCENT = 0
        const val MAX_LIGHTING_PERCENT = 150
        const val MIN_RIM_GLOW_PERCENT = MIN_LIGHTING_PERCENT
        const val MAX_RIM_GLOW_PERCENT = MAX_LIGHTING_PERCENT
        const val MIN_REFLECTION_SHADOW_PERCENT = MIN_LIGHTING_PERCENT
        const val MAX_REFLECTION_SHADOW_PERCENT = MAX_LIGHTING_PERCENT
        const val DEFAULT_HERO_RIM_GLOW_PERCENT = 100
        const val DEFAULT_REFLECTION_SHADOW_PERCENT = 100

        const val MIN_BACKDROP_BRIGHTNESS = 0
        const val MAX_BACKDROP_BRIGHTNESS = 60
        const val MIN_BACKDROP_BRIGHTNESS_PERCENT = MIN_BACKDROP_BRIGHTNESS
        const val MAX_BACKDROP_BRIGHTNESS_PERCENT = MAX_BACKDROP_BRIGHTNESS
        const val DEFAULT_BACKDROP_BRIGHTNESS_PERCENT = 30

        const val MIN_ANIMATION_SPEED = 0.50f
        const val MAX_ANIMATION_SPEED = 2.00f
        const val DEFAULT_ANIMATION_SPEED = 1.00f

        val Default: CarouselCustomizationConfig = CarouselCustomizationConfig()

        fun forPreset(preset: CarouselStarterPreset): CarouselCustomizationConfig = when (preset) {
            CarouselStarterPreset.ARCDS_DEFAULT -> Default
            CarouselStarterPreset.CLASSIC_COVERFLOW -> CarouselCustomizationConfig(
                heroScale = 1.42f,
                unfocusedScale = 0.72f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.50f,
                tiltDirection = CarouselTiltDirection.INWARD,
                tiltAngleDegrees = 52f,
                overlapPercent = 26f,
                slabThicknessDp = 12f,
                visibleCardCount = 9,
                infiniteLoop = true,
                cornerRadiusDp = 8f,
                monochromeFadeOuter = true,
                parallaxDepthDp = 14f,
                heroRimGlowPercent = 90,
                reflectionShadowPercent = 125,
                activeSpecularSheen = true,
                backdropBrightnessPercent = 28,
                animationStyle = CarouselAnimationStyle.KINETIC_SWING,
                idleEffect = CarouselIdleEffect.NONE,
                animationSpeed = 1.05f
            )
            CarouselStarterPreset.COMPACT_DECK -> CarouselCustomizationConfig(
                heroScale = 1.30f,
                unfocusedScale = 0.76f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.48f,
                tiltDirection = CarouselTiltDirection.INWARD,
                tiltAngleDegrees = 22f,
                overlapPercent = 10f,
                slabThicknessDp = 10f,
                visibleCardCount = 7,
                infiniteLoop = true,
                cornerRadiusDp = 14f,
                monochromeFadeOuter = false,
                parallaxDepthDp = 10f,
                heroRimGlowPercent = 85,
                reflectionShadowPercent = 80,
                activeSpecularSheen = true,
                backdropBrightnessPercent = 32,
                animationStyle = CarouselAnimationStyle.SNAPPY_DETENT,
                idleEffect = CarouselIdleEffect.NONE,
                animationSpeed = 1.25f
            )
            CarouselStarterPreset.FLAT_WALL -> CarouselCustomizationConfig(
                heroScale = 1.26f,
                unfocusedScale = 0.80f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.50f,
                tiltDirection = CarouselTiltDirection.FLAT,
                tiltAngleDegrees = 0f,
                overlapPercent = -8f,
                slabThicknessDp = 0f,
                visibleCardCount = 5,
                infiniteLoop = true,
                cornerRadiusDp = 16f,
                monochromeFadeOuter = false,
                parallaxDepthDp = 6f,
                heroRimGlowPercent = 110,
                reflectionShadowPercent = 70,
                activeSpecularSheen = false,
                backdropBrightnessPercent = 34,
                animationStyle = CarouselAnimationStyle.SMOOTH_GLIDE,
                idleEffect = CarouselIdleEffect.NEON_PULSE,
                animationSpeed = 1.00f
            )
            CarouselStarterPreset.ARCADE_POP -> CarouselCustomizationConfig(
                heroScale = 1.85f,
                unfocusedScale = 0.62f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.54f,
                tiltDirection = CarouselTiltDirection.OUTWARD,
                tiltAngleDegrees = 36f,
                overlapPercent = 18f,
                slabThicknessDp = 20f,
                visibleCardCount = 9,
                infiniteLoop = true,
                cornerRadiusDp = 12f,
                monochromeFadeOuter = true,
                parallaxDepthDp = 22f,
                heroRimGlowPercent = 135,
                reflectionShadowPercent = 120,
                activeSpecularSheen = true,
                backdropBrightnessPercent = 36,
                animationStyle = CarouselAnimationStyle.ARCADE_SPRING,
                idleEffect = CarouselIdleEffect.FLOATING_BREATHE,
                animationSpeed = 1.00f
            )
        }

        private val FIELD_REGEX = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(\"([^\"]*)\"|true|false|-?[0-9]+(?:\\.[0-9]+)?)")

        fun fromJson(raw: String?): CarouselCustomizationConfig {
            if (raw.isNullOrBlank()) return Default
            val values = HashMap<String, String>(24)
            FIELD_REGEX.findAll(raw).forEach { match ->
                val key = match.groupValues[1]
                val strGroup = match.groupValues[3]
                val rawToken = match.groupValues[2]
                values[key] = if (rawToken.startsWith("\"")) strGroup else rawToken
            }
            if (values.isEmpty()) return Default
            return CarouselCustomizationConfig(
                heroScale = values["heroScale"]?.toFloatOrNull() ?: DEFAULT_HERO_SCALE,
                unfocusedScale = values["unfocusedScale"]?.toFloatOrNull() ?: DEFAULT_UNFOCUSED_SCALE,
                cardAspect = CarouselCardAspect.fromStored(values["cardAspect"]),
                singleScreenCarouselWeight = values["singleScreenCarouselWeight"]?.toFloatOrNull()
                    ?: DEFAULT_SINGLE_SCREEN_WEIGHT,
                tiltDirection = CarouselTiltDirection.fromStored(values["tiltDirection"]),
                tiltAngleDegrees = values["tiltAngleDegrees"]?.toFloatOrNull() ?: DEFAULT_TILT_ANGLE_DEGREES,
                overlapPercent = values["overlapPercent"]?.toFloatOrNull() ?: DEFAULT_OVERLAP_PERCENT,
                slabThicknessDp = values["slabThicknessDp"]?.toFloatOrNull() ?: DEFAULT_SLAB_THICKNESS_DP,
                visibleCardCount = values["visibleCardCount"]?.toIntOrNull() ?: DEFAULT_VISIBLE_CARDS,
                infiniteLoop = values["infiniteLoop"]?.toBooleanStrictOrNull() ?: true,
                cornerRadiusDp = values["cornerRadiusDp"]?.toFloatOrNull() ?: DEFAULT_CORNER_RADIUS_DP,
                monochromeFadeOuter = values["monochromeFadeOuter"]?.toBooleanStrictOrNull() ?: true,
                parallaxDepthDp = values["parallaxDepthDp"]?.toFloatOrNull() ?: DEFAULT_PARALLAX_DEPTH_DP,
                heroRimGlowPercent = values["heroRimGlowPercent"]?.toIntOrNull() ?: DEFAULT_HERO_RIM_GLOW_PERCENT,
                reflectionShadowPercent = values["reflectionShadowPercent"]?.toIntOrNull()
                    ?: DEFAULT_REFLECTION_SHADOW_PERCENT,
                activeSpecularSheen = values["activeSpecularSheen"]?.toBooleanStrictOrNull() ?: true,
                backdropBrightnessPercent = values["backdropBrightnessPercent"]?.toIntOrNull()
                    ?: DEFAULT_BACKDROP_BRIGHTNESS_PERCENT,
                animationStyle = CarouselAnimationStyle.fromStored(values["animationStyle"]),
                idleEffect = CarouselIdleEffect.fromStored(values["idleEffect"]),
                animationSpeed = values["animationSpeed"]?.toFloatOrNull() ?: DEFAULT_ANIMATION_SPEED
            ).sanitized()
        }

        private fun round2(value: Float): Float = (value * 100f).roundToInt() / 100f
    }
}
