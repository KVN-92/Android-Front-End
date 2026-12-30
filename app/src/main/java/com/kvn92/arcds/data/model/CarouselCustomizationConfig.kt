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
 * Selectable axis orientation for the 3D CoverFlow carousel (on either Console Screen or Games Screen).
 */
enum class CarouselOrientationMode(
    val label: String,
    val summary: String
) {
    AUTO("Auto", "Vertical on Single-Screen, Horizontal on Dual-Screen"),
    VERTICAL("Vertical", "Always stack cards vertically"),
    HORIZONTAL("Horizontal", "Always fan cards horizontally");

    fun resolveIsHorizontal(isSingleScreenMode: Boolean): Boolean = when (this) {
        AUTO -> !isSingleScreenMode
        VERTICAL -> false
        HORIZONTAL -> true
    }

    companion object {
        fun fromStored(raw: String?): CarouselOrientationMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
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
 * Card frame border aesthetic around console cards.
 */
enum class CarouselBorderStyle(
    val label: String,
    val summary: String
) {
    NEON("Neon Glow", "Vibrant platform-accent neon frame"),
    GLASS("Glass Bevel", "Translucent frosted crystal edge"),
    CHROME("Chrome Rim", "Bright brushed metallic silver rim"),
    NONE("Borderless", "Clean frameless hardware plate");

    val displayName: String get() = label

    companion object {
        fun fromStored(raw: String?): CarouselBorderStyle =
            entries.firstOrNull { it.name == raw } ?: NEON
    }
}

/**
 * Background material finish inside console cards.
 */
enum class CarouselCardFinish(
    val label: String,
    val summary: String
) {
    JEWEL("Jewel Gradient", "Rich platform-colored jewel sheen"),
    OBSIDIAN_DARK("Obsidian Dark", "Deep stealth charcoal hardware plate"),
    FROSTED_GLASS("Frosted Glass", "Translucent smoked glass card body");

    val displayName: String get() = label

    companion object {
        fun fromStored(raw: String?): CarouselCardFinish =
            entries.firstOrNull { it.name == raw } ?: JEWEL
    }
}

/**
 * Optional carousel position indicator drawn along the bottom/edge of the stage.
 */
enum class CarouselPositionIndicator(
    val label: String,
    val summary: String
) {
    OFF("Off", "Pure uncluttered carousel stage"),
    DOTS("Dots", "Sleek compact page dots"),
    COUNTER("Counter", "Numeric position pill (e.g. 3 / 12)");

    val displayName: String get() = label

    companion object {
        fun fromStored(raw: String?): CarouselPositionIndicator =
            entries.firstOrNull { it.name == raw } ?: OFF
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
    CLASSIC_COVERFLOW("Classic CoverFlow", "Steep inward fan, tight tuck, mirror reflection"),
    COMPACT_DECK("Compact Deck", "7 cards, gentle tilt, snappy mechanical stop"),
    FLAT_WALL("Flat Wall", "5 flat cards, open spacing, zero 3D slab"),
    ARCADE_POP("Arcade Pop", "1.85x hero, outward fan, neon sweep + spring");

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
    ORIENTATION_MODE("Carousel Axis"),
    HERO_SCALE("Hero Card Size"),
    UNFOCUSED_SCALE("Unfocused Card Size"),
    CARD_ASPECT("Card Shape"),
    ARTWORK_SCALE("Artwork Scale"),
    STAGE_OFFSET("Stage Position Offset"),
    SINGLE_SCREEN_SPLIT("Single-Screen Split"),
    TILT_DIRECTION("3D Tilt Direction"),
    TILT_ANGLE("3D Tilt Angle"),
    CAMERA_PERSPECTIVE("3D Camera Perspective"),
    CURVE_ARCH("Wheel Arch Curve"),
    OVERLAP_SPACING("Card Overlap / Gap"),
    SLAB_THICKNESS("3D Box Slab Depth"),
    VISIBLE_CARDS("Visible Cards"),
    INFINITE_LOOP("Carousel Wrapping"),
    CARD_FINISH("Card Finish"),
    BORDER_STYLE("Border Style"),
    BORDER_THICKNESS("Border Thickness"),
    CORNER_RADIUS("Corner Roundness"),
    MONOCHROME_FADE("Outer Monochrome Fade"),
    UNFOCUSED_DIM("Unfocused Card Dimming"),
    OUTER_DEPTH_BLUR("Outer Depth-of-Field Blur"),
    PARALLAX_DEPTH("Card Parallax Depth"),
    HERO_BORDER_SWEEP("Hero Border Light Sweep"),
    HERO_RIM_GLOW("Hero Neon Rim Glow"),
    HERO_BACKLIGHT_HALO("Hero Backlight Halo"),
    REFLECTION_SHADOW("Mirror Floor Reflection"),
    SPECULAR_SHEEN("Active Specular Sheen"),
    STAGE_VIGNETTE("Stage Vignette"),
    EDGE_FADE("Outer Edge Fade"),
    BACKDROP_BRIGHTNESS("Background Brightness"),
    ANIMATION_STYLE("Scroll Animation"),
    IDLE_EFFECT("Hero Idle Effect"),
    ANIMATION_SPEED("Animation Speed"),
    MOMENTUM_FRICTION("Momentum & Friction"),
    ARRIVAL_POP_SCALE("Arrival Pop-Scale"),
    REVERSE_SCROLL("Reverse Scroll Direction"),
    SHOW_HERO_GAME_COUNT("Hero Game Count Badge"),
    SHOW_HERO_CONSOLE_TITLE("Hero Console Title"),
    POSITION_INDICATOR("Position Indicator")
}

/**
 * Complete per-display-mode visual, geometric, lighting, motion, and HUD configuration
 * for the 3D console carousel (Library & RomM) and live customizer studio.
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
    val animationSpeed: Float = DEFAULT_ANIMATION_SPEED,
    // --- Pro 3D Camera, Framing, Card Style, Lighting, Motion & HUD Controls ---
    val cameraPerspectivePercent: Int = DEFAULT_CAMERA_PERSPECTIVE_PERCENT,
    val curveArchDp: Float = DEFAULT_CURVE_ARCH_DP,
    val unfocusedDimPercent: Int = DEFAULT_UNFOCUSED_DIM_PERCENT,
    val edgeFadePercent: Int = DEFAULT_EDGE_FADE_PERCENT,
    val stageOffsetDp: Float = DEFAULT_STAGE_OFFSET_DP,
    val cardBorderStyle: CarouselBorderStyle = CarouselBorderStyle.NEON,
    val cardBorderThicknessDp: Float = DEFAULT_BORDER_THICKNESS_DP,
    val cardFinish: CarouselCardFinish = CarouselCardFinish.JEWEL,
    val outerDepthBlur: Boolean = false,
    val artworkScalePercent: Int = DEFAULT_ARTWORK_SCALE_PERCENT,
    val heroBorderLightSweep: Boolean = false,
    val heroBacklightHaloPercent: Int = DEFAULT_HERO_BACKLIGHT_HALO_PERCENT,
    val stageVignettePercent: Int = DEFAULT_STAGE_VIGNETTE_PERCENT,
    val momentumFriction: Float = DEFAULT_MOMENTUM_FRICTION,
    val reverseScroll: Boolean = false,
    val arrivalPopPercent: Int = DEFAULT_ARRIVAL_POP_PERCENT,
    val showHeroGameCount: Boolean = false,
    val showHeroConsoleTitle: Boolean = false,
    val positionIndicator: CarouselPositionIndicator = CarouselPositionIndicator.OFF,
    val orientationMode: CarouselOrientationMode = CarouselOrientationMode.AUTO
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
            animationSpeed = round2(animationSpeed.coerceIn(MIN_ANIMATION_SPEED, MAX_ANIMATION_SPEED)),
            cameraPerspectivePercent = cameraPerspectivePercent.coerceIn(MIN_CAMERA_PERSPECTIVE, MAX_CAMERA_PERSPECTIVE),
            curveArchDp = curveArchDp.coerceIn(MIN_CURVE_ARCH_DP, MAX_CURVE_ARCH_DP).roundToInt().toFloat(),
            unfocusedDimPercent = unfocusedDimPercent.coerceIn(MIN_UNFOCUSED_DIM_PERCENT, MAX_UNFOCUSED_DIM_PERCENT),
            edgeFadePercent = edgeFadePercent.coerceIn(MIN_EDGE_FADE_PERCENT, MAX_EDGE_FADE_PERCENT),
            stageOffsetDp = stageOffsetDp.coerceIn(MIN_STAGE_OFFSET_DP, MAX_STAGE_OFFSET_DP).roundToInt().toFloat(),
            cardBorderThicknessDp = round1(
                cardBorderThicknessDp.coerceIn(MIN_BORDER_THICKNESS_DP, MAX_BORDER_THICKNESS_DP)
            ),
            artworkScalePercent = artworkScalePercent.coerceIn(MIN_ARTWORK_SCALE_PERCENT, MAX_ARTWORK_SCALE_PERCENT),
            heroBacklightHaloPercent = heroBacklightHaloPercent.coerceIn(MIN_LIGHTING_PERCENT, MAX_LIGHTING_PERCENT),
            stageVignettePercent = stageVignettePercent.coerceIn(MIN_STAGE_VIGNETTE_PERCENT, MAX_STAGE_VIGNETTE_PERCENT),
            momentumFriction = round2(momentumFriction.coerceIn(MIN_MOMENTUM_FRICTION, MAX_MOMENTUM_FRICTION)),
            arrivalPopPercent = arrivalPopPercent.coerceIn(MIN_ARRIVAL_POP_PERCENT, MAX_ARRIVAL_POP_PERCENT)
        )
    }

    /**
     * Resets only the specified single control back to ArcDS's default value.
     */
    fun resetControl(controlId: CarouselControlId): CarouselCustomizationConfig = when (controlId) {
        CarouselControlId.ORIENTATION_MODE -> copy(orientationMode = CarouselOrientationMode.AUTO)
        CarouselControlId.HERO_SCALE -> copy(heroScale = DEFAULT_HERO_SCALE)
        CarouselControlId.UNFOCUSED_SCALE -> copy(unfocusedScale = DEFAULT_UNFOCUSED_SCALE)
        CarouselControlId.CARD_ASPECT -> copy(cardAspect = CarouselCardAspect.CLASSIC_4_3)
        CarouselControlId.ARTWORK_SCALE -> copy(artworkScalePercent = DEFAULT_ARTWORK_SCALE_PERCENT)
        CarouselControlId.STAGE_OFFSET -> copy(stageOffsetDp = DEFAULT_STAGE_OFFSET_DP)
        CarouselControlId.SINGLE_SCREEN_SPLIT -> copy(singleScreenCarouselWeight = DEFAULT_SINGLE_SCREEN_WEIGHT)
        CarouselControlId.TILT_DIRECTION -> copy(tiltDirection = CarouselTiltDirection.INWARD)
        CarouselControlId.TILT_ANGLE -> copy(tiltAngleDegrees = DEFAULT_TILT_ANGLE_DEGREES)
        CarouselControlId.CAMERA_PERSPECTIVE -> copy(cameraPerspectivePercent = DEFAULT_CAMERA_PERSPECTIVE_PERCENT)
        CarouselControlId.CURVE_ARCH -> copy(curveArchDp = DEFAULT_CURVE_ARCH_DP)
        CarouselControlId.OVERLAP_SPACING -> copy(overlapPercent = DEFAULT_OVERLAP_PERCENT)
        CarouselControlId.SLAB_THICKNESS -> copy(slabThicknessDp = DEFAULT_SLAB_THICKNESS_DP)
        CarouselControlId.VISIBLE_CARDS -> copy(visibleCardCount = DEFAULT_VISIBLE_CARDS)
        CarouselControlId.INFINITE_LOOP -> copy(infiniteLoop = true)
        CarouselControlId.CARD_FINISH -> copy(cardFinish = CarouselCardFinish.JEWEL)
        CarouselControlId.BORDER_STYLE -> copy(cardBorderStyle = CarouselBorderStyle.NEON)
        CarouselControlId.BORDER_THICKNESS -> copy(cardBorderThicknessDp = DEFAULT_BORDER_THICKNESS_DP)
        CarouselControlId.CORNER_RADIUS -> copy(cornerRadiusDp = DEFAULT_CORNER_RADIUS_DP)
        CarouselControlId.MONOCHROME_FADE -> copy(monochromeFadeOuter = true)
        CarouselControlId.UNFOCUSED_DIM -> copy(unfocusedDimPercent = DEFAULT_UNFOCUSED_DIM_PERCENT)
        CarouselControlId.OUTER_DEPTH_BLUR -> copy(outerDepthBlur = false)
        CarouselControlId.PARALLAX_DEPTH -> copy(parallaxDepthDp = DEFAULT_PARALLAX_DEPTH_DP)
        CarouselControlId.HERO_BORDER_SWEEP -> copy(heroBorderLightSweep = false)
        CarouselControlId.HERO_RIM_GLOW -> copy(heroRimGlowPercent = DEFAULT_HERO_RIM_GLOW_PERCENT)
        CarouselControlId.HERO_BACKLIGHT_HALO -> copy(heroBacklightHaloPercent = DEFAULT_HERO_BACKLIGHT_HALO_PERCENT)
        CarouselControlId.REFLECTION_SHADOW -> copy(reflectionShadowPercent = DEFAULT_REFLECTION_SHADOW_PERCENT)
        CarouselControlId.SPECULAR_SHEEN -> copy(activeSpecularSheen = true)
        CarouselControlId.STAGE_VIGNETTE -> copy(stageVignettePercent = DEFAULT_STAGE_VIGNETTE_PERCENT)
        CarouselControlId.EDGE_FADE -> copy(edgeFadePercent = DEFAULT_EDGE_FADE_PERCENT)
        CarouselControlId.BACKDROP_BRIGHTNESS -> copy(backdropBrightnessPercent = DEFAULT_BACKDROP_BRIGHTNESS_PERCENT)
        CarouselControlId.ANIMATION_STYLE -> copy(animationStyle = CarouselAnimationStyle.SMOOTH_GLIDE)
        CarouselControlId.IDLE_EFFECT -> copy(idleEffect = CarouselIdleEffect.NONE)
        CarouselControlId.ANIMATION_SPEED -> copy(animationSpeed = DEFAULT_ANIMATION_SPEED)
        CarouselControlId.MOMENTUM_FRICTION -> copy(momentumFriction = DEFAULT_MOMENTUM_FRICTION)
        CarouselControlId.ARRIVAL_POP_SCALE -> copy(arrivalPopPercent = DEFAULT_ARRIVAL_POP_PERCENT)
        CarouselControlId.REVERSE_SCROLL -> copy(reverseScroll = false)
        CarouselControlId.SHOW_HERO_GAME_COUNT -> copy(showHeroGameCount = false)
        CarouselControlId.SHOW_HERO_CONSOLE_TITLE -> copy(showHeroConsoleTitle = false)
        CarouselControlId.POSITION_INDICATOR -> copy(positionIndicator = CarouselPositionIndicator.OFF)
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
            abs(a.animationSpeed - b.animationSpeed) < 0.005f &&
            a.cameraPerspectivePercent == b.cameraPerspectivePercent &&
            abs(a.curveArchDp - b.curveArchDp) < 0.5f &&
            a.unfocusedDimPercent == b.unfocusedDimPercent &&
            a.edgeFadePercent == b.edgeFadePercent &&
            abs(a.stageOffsetDp - b.stageOffsetDp) < 0.5f &&
            a.cardBorderStyle == b.cardBorderStyle &&
            abs(a.cardBorderThicknessDp - b.cardBorderThicknessDp) < 0.05f &&
            a.cardFinish == b.cardFinish &&
            a.outerDepthBlur == b.outerDepthBlur &&
            a.artworkScalePercent == b.artworkScalePercent &&
            a.heroBorderLightSweep == b.heroBorderLightSweep &&
            a.heroBacklightHaloPercent == b.heroBacklightHaloPercent &&
            a.stageVignettePercent == b.stageVignettePercent &&
            abs(a.momentumFriction - b.momentumFriction) < 0.005f &&
            a.reverseScroll == b.reverseScroll &&
            a.arrivalPopPercent == b.arrivalPopPercent &&
            a.showHeroGameCount == b.showHeroGameCount &&
            a.showHeroConsoleTitle == b.showHeroConsoleTitle &&
            a.positionIndicator == b.positionIndicator &&
            a.orientationMode == b.orientationMode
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
            append("\"animationSpeed\":"); append(c.animationSpeed); append(',')
            append("\"cameraPerspectivePercent\":"); append(c.cameraPerspectivePercent); append(',')
            append("\"curveArchDp\":"); append(c.curveArchDp); append(',')
            append("\"unfocusedDimPercent\":"); append(c.unfocusedDimPercent); append(',')
            append("\"edgeFadePercent\":"); append(c.edgeFadePercent); append(',')
            append("\"stageOffsetDp\":"); append(c.stageOffsetDp); append(',')
            append("\"cardBorderStyle\":\""); append(c.cardBorderStyle.name); append("\",")
            append("\"cardBorderThicknessDp\":"); append(c.cardBorderThicknessDp); append(',')
            append("\"cardFinish\":\""); append(c.cardFinish.name); append("\",")
            append("\"outerDepthBlur\":"); append(c.outerDepthBlur); append(',')
            append("\"artworkScalePercent\":"); append(c.artworkScalePercent); append(',')
            append("\"heroBorderLightSweep\":"); append(c.heroBorderLightSweep); append(',')
            append("\"heroBacklightHaloPercent\":"); append(c.heroBacklightHaloPercent); append(',')
            append("\"stageVignettePercent\":"); append(c.stageVignettePercent); append(',')
            append("\"momentumFriction\":"); append(c.momentumFriction); append(',')
            append("\"reverseScroll\":"); append(c.reverseScroll); append(',')
            append("\"arrivalPopPercent\":"); append(c.arrivalPopPercent); append(',')
            append("\"showHeroGameCount\":"); append(c.showHeroGameCount); append(',')
            append("\"showHeroConsoleTitle\":"); append(c.showHeroConsoleTitle); append(',')
            append("\"positionIndicator\":\""); append(c.positionIndicator.name); append("\",")
            append("\"orientationMode\":\""); append(c.orientationMode.name); append('"')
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
        const val DEFAULT_HERO_BACKLIGHT_HALO_PERCENT = 100

        const val MIN_BACKDROP_BRIGHTNESS = 0
        const val MAX_BACKDROP_BRIGHTNESS = 60
        const val MIN_BACKDROP_BRIGHTNESS_PERCENT = MIN_BACKDROP_BRIGHTNESS
        const val MAX_BACKDROP_BRIGHTNESS_PERCENT = MAX_BACKDROP_BRIGHTNESS
        const val DEFAULT_BACKDROP_BRIGHTNESS_PERCENT = 30

        const val MIN_ANIMATION_SPEED = 0.50f
        const val MAX_ANIMATION_SPEED = 2.00f
        const val DEFAULT_ANIMATION_SPEED = 1.00f

        const val MIN_CAMERA_PERSPECTIVE = 0
        const val MAX_CAMERA_PERSPECTIVE = 100
        const val DEFAULT_CAMERA_PERSPECTIVE_PERCENT = 75

        const val MIN_CURVE_ARCH_DP = -40f
        const val MAX_CURVE_ARCH_DP = 40f
        const val DEFAULT_CURVE_ARCH_DP = 0f

        const val MIN_UNFOCUSED_DIM_PERCENT = 0
        const val MAX_UNFOCUSED_DIM_PERCENT = 85
        const val DEFAULT_UNFOCUSED_DIM_PERCENT = 58

        const val MIN_EDGE_FADE_PERCENT = 0
        const val MAX_EDGE_FADE_PERCENT = 100
        const val DEFAULT_EDGE_FADE_PERCENT = 100

        const val MIN_STAGE_OFFSET_DP = -80f
        const val MAX_STAGE_OFFSET_DP = 80f
        const val DEFAULT_STAGE_OFFSET_DP = 0f

        const val MIN_BORDER_THICKNESS_DP = 0.5f
        const val MAX_BORDER_THICKNESS_DP = 4.0f
        const val DEFAULT_BORDER_THICKNESS_DP = 2.0f

        const val MIN_ARTWORK_SCALE_PERCENT = 65
        const val MAX_ARTWORK_SCALE_PERCENT = 130
        const val DEFAULT_ARTWORK_SCALE_PERCENT = 100

        const val MIN_STAGE_VIGNETTE_PERCENT = 0
        const val MAX_STAGE_VIGNETTE_PERCENT = 80
        const val DEFAULT_STAGE_VIGNETTE_PERCENT = 0

        const val MIN_MOMENTUM_FRICTION = 0.50f
        const val MAX_MOMENTUM_FRICTION = 2.00f
        const val DEFAULT_MOMENTUM_FRICTION = 1.00f

        const val MIN_ARRIVAL_POP_PERCENT = 0
        const val MAX_ARRIVAL_POP_PERCENT = 25
        const val DEFAULT_ARRIVAL_POP_PERCENT = 0

        const val CUSTOM_PRESET_SLOT_COUNT = 3

        val Default: CarouselCustomizationConfig = CarouselCustomizationConfig()

        fun forPreset(preset: CarouselStarterPreset): CarouselCustomizationConfig = when (preset) {
            CarouselStarterPreset.ARCDS_DEFAULT -> Default
            CarouselStarterPreset.CLASSIC_COVERFLOW -> CarouselCustomizationConfig(
                heroScale = 1.48f,
                unfocusedScale = 0.72f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.50f,
                tiltDirection = CarouselTiltDirection.INWARD,
                tiltAngleDegrees = 52f,
                cameraPerspectivePercent = 88,
                overlapPercent = 26f,
                slabThicknessDp = 12f,
                visibleCardCount = 9,
                infiniteLoop = true,
                cornerRadiusDp = 8f,
                monochromeFadeOuter = true,
                parallaxDepthDp = 14f,
                heroRimGlowPercent = 90,
                reflectionShadowPercent = 135,
                activeSpecularSheen = true,
                backdropBrightnessPercent = 28,
                animationStyle = CarouselAnimationStyle.KINETIC_SWING,
                idleEffect = CarouselIdleEffect.NONE,
                animationSpeed = 1.05f,
                cardBorderStyle = CarouselBorderStyle.GLASS,
                stageVignettePercent = 28
            )
            CarouselStarterPreset.COMPACT_DECK -> CarouselCustomizationConfig(
                heroScale = 1.30f,
                unfocusedScale = 0.76f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.48f,
                tiltDirection = CarouselTiltDirection.INWARD,
                tiltAngleDegrees = 24f,
                cameraPerspectivePercent = 55,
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
                animationSpeed = 1.25f,
                unfocusedDimPercent = 38
            )
            CarouselStarterPreset.FLAT_WALL -> CarouselCustomizationConfig(
                heroScale = 1.26f,
                unfocusedScale = 0.80f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.50f,
                tiltDirection = CarouselTiltDirection.FLAT,
                tiltAngleDegrees = 0f,
                cameraPerspectivePercent = 0,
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
                animationSpeed = 1.00f,
                unfocusedDimPercent = 32
            )
            CarouselStarterPreset.ARCADE_POP -> CarouselCustomizationConfig(
                heroScale = 1.85f,
                unfocusedScale = 0.62f,
                cardAspect = CarouselCardAspect.CLASSIC_4_3,
                singleScreenCarouselWeight = 0.54f,
                tiltDirection = CarouselTiltDirection.OUTWARD,
                tiltAngleDegrees = 38f,
                cameraPerspectivePercent = 82,
                overlapPercent = 18f,
                slabThicknessDp = 20f,
                visibleCardCount = 9,
                infiniteLoop = true,
                cornerRadiusDp = 12f,
                monochromeFadeOuter = true,
                parallaxDepthDp = 22f,
                heroRimGlowPercent = 135,
                heroBacklightHaloPercent = 130,
                heroBorderLightSweep = true,
                reflectionShadowPercent = 120,
                activeSpecularSheen = true,
                backdropBrightnessPercent = 36,
                animationStyle = CarouselAnimationStyle.ARCADE_SPRING,
                idleEffect = CarouselIdleEffect.FLOATING_BREATHE,
                animationSpeed = 1.00f,
                arrivalPopPercent = 12
            )
        }

        private val FIELD_REGEX = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(\"([^\"]*)\"|true|false|-?[0-9]+(?:\\.[0-9]+)?)")

        fun fromJson(raw: String?): CarouselCustomizationConfig {
            if (raw.isNullOrBlank()) return Default
            val values = HashMap<String, String>(44)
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
                animationSpeed = values["animationSpeed"]?.toFloatOrNull() ?: DEFAULT_ANIMATION_SPEED,
                cameraPerspectivePercent = values["cameraPerspectivePercent"]?.toIntOrNull()
                    ?: DEFAULT_CAMERA_PERSPECTIVE_PERCENT,
                curveArchDp = values["curveArchDp"]?.toFloatOrNull() ?: DEFAULT_CURVE_ARCH_DP,
                unfocusedDimPercent = values["unfocusedDimPercent"]?.toIntOrNull() ?: DEFAULT_UNFOCUSED_DIM_PERCENT,
                edgeFadePercent = values["edgeFadePercent"]?.toIntOrNull() ?: DEFAULT_EDGE_FADE_PERCENT,
                stageOffsetDp = values["stageOffsetDp"]?.toFloatOrNull() ?: DEFAULT_STAGE_OFFSET_DP,
                cardBorderStyle = CarouselBorderStyle.fromStored(values["cardBorderStyle"]),
                cardBorderThicknessDp = values["cardBorderThicknessDp"]?.toFloatOrNull()
                    ?: DEFAULT_BORDER_THICKNESS_DP,
                cardFinish = CarouselCardFinish.fromStored(values["cardFinish"]),
                outerDepthBlur = values["outerDepthBlur"]?.toBooleanStrictOrNull() ?: false,
                artworkScalePercent = values["artworkScalePercent"]?.toIntOrNull() ?: DEFAULT_ARTWORK_SCALE_PERCENT,
                heroBorderLightSweep = values["heroBorderLightSweep"]?.toBooleanStrictOrNull() ?: false,
                heroBacklightHaloPercent = values["heroBacklightHaloPercent"]?.toIntOrNull()
                    ?: DEFAULT_HERO_BACKLIGHT_HALO_PERCENT,
                stageVignettePercent = values["stageVignettePercent"]?.toIntOrNull()
                    ?: DEFAULT_STAGE_VIGNETTE_PERCENT,
                momentumFriction = values["momentumFriction"]?.toFloatOrNull() ?: DEFAULT_MOMENTUM_FRICTION,
                reverseScroll = values["reverseScroll"]?.toBooleanStrictOrNull() ?: false,
                arrivalPopPercent = values["arrivalPopPercent"]?.toIntOrNull() ?: DEFAULT_ARRIVAL_POP_PERCENT,
                showHeroGameCount = values["showHeroGameCount"]?.toBooleanStrictOrNull() ?: false,
                showHeroConsoleTitle = values["showHeroConsoleTitle"]?.toBooleanStrictOrNull() ?: false,
                positionIndicator = CarouselPositionIndicator.fromStored(values["positionIndicator"]),
                orientationMode = CarouselOrientationMode.fromStored(values["orientationMode"])
            ).sanitized()
        }

        private fun round1(value: Float): Float = (value * 10f).roundToInt() / 10f
        private fun round2(value: Float): Float = (value * 100f).roundToInt() / 100f
    }
}
