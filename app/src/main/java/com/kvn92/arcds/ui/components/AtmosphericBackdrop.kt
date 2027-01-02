package com.kvn92.arcds.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import androidx.compose.runtime.collectAsState
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.BackgroundMotionMode
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.theme.LocalBatterySaver
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPerformanceConfig
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

val LocalBackdropIdleAtRest = compositionLocalOf { false }
val LocalBackdropForcePaused = compositionLocalOf { false }

/**
 * Process-wide scroll-pause coordinator so active Carousel, Grid, List, or Bookshelf scrolling
 * temporarily pauses animated backdrop ticks on BOTH displays, dedicating 100% of GPU bandwidth
 * to locked 60 FPS motion and resuming seamlessly once scrolling settles.
 */
object BackdropMotionCoordinator {
    private val activeScrollCount = AtomicInteger(0)
    private val _isScrollPaused = MutableStateFlow(false)
    val isScrollPaused: StateFlow<Boolean> = _isScrollPaused.asStateFlow()

    fun acquireScrollPause() {
        if (activeScrollCount.incrementAndGet() == 1) {
            _isScrollPaused.value = true
            PinpointTelemetry.recordBackdropScrollPause()
        }
    }

    fun releaseScrollPause() {
        val next = activeScrollCount.updateAndGet { (it - 1).coerceAtLeast(0) }
        if (next == 0 && _isScrollPaused.value) {
            _isScrollPaused.value = false
        }
    }

    fun resetForTests() {
        activeScrollCount.set(0)
        _isScrollPaused.value = false
    }
}

/**
 * Pure policy helpers governing backdrop style resolution and game-art priority.
 */
object BackdropLayerPolicy {
    fun resolveStyle(
        style: AnimatedBackgroundStyle
    ): AnimatedBackgroundStyle? = if (style == AnimatedBackgroundStyle.OFF) null else style

    /**
     * Balanced composed keyframe phase (0..1) rendered at 0 FPS whenever Static mode,
     * Reduce Motion, Battery Saver, or idle rest pauses animation.
     */
    fun staticKeyframePhaseFor(style: AnimatedBackgroundStyle): Float = when (style) {
        AnimatedBackgroundStyle.DUAL_SPOTLIGHTS -> DualSpotlightTrajectory.STATIC_PHASE
        AnimatedBackgroundStyle.OBSIDIAN_MIST -> 0.22f
        AnimatedBackgroundStyle.OFF -> 0f
        AnimatedBackgroundStyle.SILK_WAVES -> 0.36f
        AnimatedBackgroundStyle.AMBIENT_ORBS -> 0.42f
        AnimatedBackgroundStyle.STARFIELD_BOKEH -> 0.31f
        AnimatedBackgroundStyle.AURORA_CURTAINS -> 0.28f
        AnimatedBackgroundStyle.HORIZON_GRID -> 0.35f
        AnimatedBackgroundStyle.FLOATING_GEOMETRY -> 0.24f
        AnimatedBackgroundStyle.FLOATING_CONTROLLERS -> 0.0f
        AnimatedBackgroundStyle.CIRCUIT_PULSE -> 0.38f
        AnimatedBackgroundStyle.GENTLE_EMBERS -> 0.44f
        AnimatedBackgroundStyle.MONOLITH_TOWERS -> 0.30f
        AnimatedBackgroundStyle.LIQUID_MESH -> 0.27f
        AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS -> 0.33f
        AnimatedBackgroundStyle.PRISM_CUBES -> 0.19f
        AnimatedBackgroundStyle.RETRO_PIXEL_CASCADE -> 0.41f
        AnimatedBackgroundStyle.TOPOGRAPHIC_CONTOURS -> 0.26f
    }

    /**
     * Animated/procedural backgrounds must NEVER render over background game artwork.
     */
    fun shouldShowAnimatedBackground(resolvedArtUrl: String?): Boolean =
        resolvedArtUrl.isNullOrBlank()
}

/**
 * Full-bleed living console backdrop combining:
 * - Independent selectable procedural animated background layer (drawn strictly beneath game art
 *   and automatically suppressed/paused whenever background game artwork is active)
 * - Crossfaded key art of the focused game (with optional custom fallback wallpaper)
 * - Subtle theme-aware blooms / CRT phosphor scanlines and cinema vignette scrim
 *
 * Respects in-app Reduce Motion and system animator scale (`LocalReduceMotion`).
 */
@Composable
fun AtmosphericBackdrop(
    artUrl: String?,
    platformStyle: PlatformVisualStyle,
    modifier: Modifier = Modifier,
    wallpaperUrl: String? = null,
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
    backgroundMotion: BackgroundMotionMode = BackgroundMotionMode.ANIMATED,
    debounceMs: Long = 120L,
    lowResHint: Boolean = false,
    pauseAnimation: Boolean = false,
    backdropBrightnessPercent: Int = CarouselCustomizationConfig.DEFAULT_BACKDROP_BRIGHTNESS_PERCENT,
    artAlphaOverride: Float? = null,
    addReadabilityVignette: Boolean = false,
    maxFpsOverride: Int? = null
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val batterySaver = LocalBatterySaver.current
    val perfConfig = LocalPerformanceConfig.current
    val isBackdropIdleAtRest = LocalBackdropIdleAtRest.current
    val effectivePause = pauseAnimation || LocalBackdropForcePaused.current
    val staticBackdrop = backgroundMotion == BackgroundMotionMode.STATIC || reduceMotion || batterySaver || isBackdropIdleAtRest || perfConfig.targetBackdropFps <= 0
    val effectiveLowRes = lowResHint || perfConfig.backdropLowResDecode
    val resolvedArt = artUrl?.takeIf { it.isNotBlank() } ?: wallpaperUrl?.takeIf { it.isNotBlank() }

    // Slight debounce keeps rapid D-pad / stick holding smooth without decoding every skipped console photo.
    var debouncedArt by remember { mutableStateOf(resolvedArt) }
    LaunchedEffect(resolvedArt, staticBackdrop, debounceMs) {
        if (resolvedArt == debouncedArt) return@LaunchedEffect
        if (staticBackdrop) {
            debouncedArt = resolvedArt
        } else {
            delay(debounceMs)
            debouncedArt = resolvedArt
        }
    }

    val primaryColor = if (staticBackdrop || effectivePause) {
        platformStyle.primaryAccent
    } else {
        animateColorAsState(
            targetValue = platformStyle.primaryAccent,
            animationSpec = tween(durationMillis = 360),
            label = "backdropPrimary"
        ).value
    }
    val secondaryColor = if (staticBackdrop || effectivePause) {
        platformStyle.secondaryAccent
    } else {
        animateColorAsState(
            targetValue = platformStyle.secondaryAccent,
            animationSpec = tween(durationMillis = 360),
            label = "backdropSecondary"
        ).value
    }

    val isOled = theme.isOled
    val isLight = theme.isLight
    val backdropPalette = remember(theme.pack, primaryColor, secondaryColor) {
        BackdropThemePalette.resolve(theme.pack, primaryColor, secondaryColor)
    }
    val showAnimatedBg = BackdropLayerPolicy.shouldShowAnimatedBackground(debouncedArt)
    val isCleanDualSpotlights = animatedBackground == AnimatedBackgroundStyle.DUAL_SPOTLIGHTS && showAnimatedBg
    val animatedBgAlpha by animateFloatAsState(
        targetValue = if (showAnimatedBg) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "animatedBackdropYieldAlpha"
    )

    val brightnessScale = (backdropBrightnessPercent.coerceIn(
        CarouselCustomizationConfig.MIN_BACKDROP_BRIGHTNESS,
        CarouselCustomizationConfig.MAX_BACKDROP_BRIGHTNESS
    ) / CarouselCustomizationConfig.DEFAULT_BACKDROP_BRIGHTNESS_PERCENT.toFloat())

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // Layer 0 (Dark & Light themes): Tunable console color wash (suppressed for OLED and clean Dual Spotlights)
        if (!isCleanDualSpotlights && backdropPalette.washMultiplier > 0f && brightnessScale > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val washScale = theme.bloomAlphaMultiplier.coerceIn(0.45f, 1.25f) * backdropPalette.washMultiplier * brightnessScale
                        val baseWash = Brush.linearGradient(
                            colors = listOf(
                                backdropPalette.primaryDrawColor.copy(alpha = (0.28f * washScale).coerceAtMost(0.62f)),
                                backdropPalette.primaryDrawColor.copy(alpha = (0.18f * washScale).coerceAtMost(0.46f)),
                                backdropPalette.secondaryDrawColor.copy(alpha = (0.24f * washScale).coerceAtMost(0.56f))
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        )
                        val stageGlow = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = (0.22f * washScale).coerceAtMost(0.50f)),
                                secondaryColor.copy(alpha = (0.10f * washScale).coerceAtMost(0.32f)),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.50f, h * 0.46f),
                            radius = maxOf(w, h) * 0.72f
                        )
                        onDrawBehind {
                            drawRect(brush = baseWash)
                            drawRect(brush = stageGlow)
                        }
                    }
            )
        }

        // Layer 1 (strictly underneath game art): procedural animated background.
        // Automatically fades out and pauses whenever background game artwork is active
        // so animated backgrounds never render over background game art.
        if (animatedBgAlpha > 0.01f) {
            AnimatedBackgroundLayer(
                style = animatedBackground,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = animatedBgAlpha },
                backgroundMotion = backgroundMotion,
                intensityScale = backdropPalette.elementIntensity,
                pauseAnimation = effectivePause || !showAnimatedBg,
                maxFpsOverride = maxFpsOverride
            )
        }

        // Layer 2 (strictly above animated background): full-bleed focused game artwork
        Crossfade(
            targetState = debouncedArt,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240),
            label = "backdropArtCrossfade"
        ) { currentArt ->
            if (!currentArt.isNullOrBlank()) {
                val request = remember(currentArt, context, effectiveLowRes) {
                    ImageRequest.Builder(context)
                        .data(currentArt)
                        .size(
                            if (effectiveLowRes) 480 else 960,
                            if (effectiveLowRes) 270 else 540
                        )
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = artAlphaOverride?.let { raw ->
                        (if (isLight) raw * 0.84f else raw).coerceIn(0f, 1f)
                    } ?: when {
                        isOled -> 0.22f
                        isLight -> 0.30f
                        else -> 0.46f
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Layer 3: Theme-aware blooms (non-OLED, non-Dual-Spotlights) and CRT scanlines cached across draws
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val bloomScale = theme.bloomAlphaMultiplier * (0.40f + 0.60f * brightnessScale)
                    val drawBlooms = !isCleanDualSpotlights && w > 0f && h > 0f && bloomScale > 0.01f && !isOled && perfConfig.backdropBloomsEnabled
                    val drawOledCenterGlow = !isCleanDualSpotlights && w > 0f && h > 0f && isOled && debouncedArt.isNullOrBlank() && perfConfig.backdropBloomsEnabled
                    val centerBloom = when {
                        drawBlooms -> Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = (0.19f * bloomScale).coerceAtMost(0.44f)), Color.Transparent),
                            center = Offset(w * 0.50f, h * 0.44f),
                            radius = w * 0.62f
                        )
                        drawOledCenterGlow -> Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = (0.14f * brightnessScale.coerceAtLeast(0.4f)).coerceAtMost(0.26f)), Color.Transparent),
                            center = Offset(w * 0.50f, h * 0.48f),
                            radius = minOf(w, h) * 0.62f
                        )
                        else -> null
                    }
                    val topRightBloom = if (drawBlooms) {
                        Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = (0.22f * bloomScale).coerceAtMost(0.48f)), Color.Transparent),
                            center = Offset(w * 0.84f, h * 0.16f),
                            radius = w * 0.66f
                        )
                    } else null
                    val bottomLeftBloom = if (drawBlooms) {
                        Brush.radialGradient(
                            colors = listOf(secondaryColor.copy(alpha = (0.18f * bloomScale).coerceAtMost(0.42f)), Color.Transparent),
                            center = Offset(w * 0.14f, h * 0.88f),
                            radius = w * 0.62f
                        )
                    } else null
                    val spacing = 4.dp.toPx()
                    val strokeWidth = 1.dp.toPx()
                    val lineColor = Color.Black.copy(alpha = 0.16f)
                    val drawScanlines = w > 0f && h > 0f && theme.showScanlines

                    onDrawBehind {
                        if (centerBloom != null) drawRect(brush = centerBloom)
                        if (topRightBloom != null) drawRect(brush = topRightBloom)
                        if (bottomLeftBloom != null) drawRect(brush = bottomLeftBloom)
                        if (drawScanlines) {
                            var y = 0f
                            while (y < h) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = strokeWidth
                                )
                                y += spacing
                            }
                        }
                    }
                }
        )

        // Layer 4: Balanced contrast frame vignette + optional Single-Screen readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val scrimBase = if (addReadabilityVignette && !debouncedArt.isNullOrBlank()) {
                        if (isLight) Color(0xFFF2F5F9) else Color(0xFF070A12)
                    } else {
                        theme.background
                    }
                    val vignette = if (addReadabilityVignette && !debouncedArt.isNullOrBlank()) {
                        if (isLight) {
                            Brush.verticalGradient(
                                0.0f to scrimBase.copy(alpha = 0.86f),
                                0.28f to scrimBase.copy(alpha = 0.58f),
                                0.72f to scrimBase.copy(alpha = 0.60f),
                                1.0f to scrimBase.copy(alpha = 0.88f)
                            )
                        } else {
                            Brush.verticalGradient(
                                0.0f to scrimBase.copy(alpha = 0.72f),
                                0.25f to scrimBase.copy(alpha = 0.45f),
                                0.72f to scrimBase.copy(alpha = 0.48f),
                                1.0f to scrimBase.copy(alpha = 0.72f)
                            )
                        }
                    } else {
                        Brush.verticalGradient(
                            0.0f to theme.background.copy(alpha = when { isOled -> 0.52f; isLight -> 0.10f; else -> 0.36f }),
                            0.20f to theme.background.copy(alpha = if (isLight) 0.03f else 0.12f),
                            0.65f to theme.background.copy(alpha = if (isLight) 0.04f else 0.18f),
                            1.0f to theme.background.copy(alpha = when { isOled -> 0.68f; isLight -> 0.14f; else -> 0.48f })
                        )
                    }
                    val radialScrim = if (addReadabilityVignette && !debouncedArt.isNullOrBlank() && w > 0f && h > 0f) {
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                scrimBase.copy(alpha = if (isLight) 0.46f else 0.36f),
                                scrimBase.copy(alpha = if (isLight) 0.76f else 0.64f)
                            ),
                            center = Offset(w * 0.52f, h * 0.48f),
                            radius = maxOf(w, h) * 0.75f
                        )
                    } else null
                    onDrawBehind {
                        drawRect(brush = vignette)
                        if (radialScrim != null) drawRect(brush = radialScrim)
                    }
                }
        )
    }
}

/**
 * Reusable procedural animated background canvas shared by Primary and Companion screens.
 * Draws over pure `#000000` in OLED Pitch Black and freezes cleanly when Reduce Motion is active.
 */
@Composable
fun AnimatedBackgroundLayer(
    style: AnimatedBackgroundStyle,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    backgroundMotion: BackgroundMotionMode = BackgroundMotionMode.ANIMATED,
    intensityScale: Float = 1.0f,
    pauseAnimation: Boolean = false,
    maxFpsOverride: Int? = null
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val batterySaver = LocalBatterySaver.current
    val perfConfig = LocalPerformanceConfig.current
    val isBackdropIdleAtRest = LocalBackdropIdleAtRest.current
    val isLight = theme.isLight
    val palette = remember(theme.pack, primaryColor, secondaryColor) {
        BackdropThemePalette.resolve(theme.pack, primaryColor, secondaryColor)
    }
    val drawPrimary = palette.primaryDrawColor
    val drawSecondary = palette.secondaryDrawColor
    val highlightColor = palette.highlightColor

    val selectivelyScaledStyle = perfConfig.resolveEffectiveAnimatedBackground(style, backgroundMotion)
    val resolvedStyle = BackdropLayerPolicy.resolveStyle(selectivelyScaledStyle) ?: return

    val safeScale = intensityScale.coerceIn(0.15f, 1.4f)
    val particleScale = perfConfig.particleDensityScale.coerceIn(0.25f, 1.0f)
    val rawEffectiveFps = BackgroundFramePacing.smartTargetFps(
        style = resolvedStyle,
        configuredFps = perfConfig.targetBackdropFps,
        isIdleAtRest = isBackdropIdleAtRest,
        motionMode = backgroundMotion
    )
    val effectiveTargetFps = if (maxFpsOverride != null && rawEffectiveFps > 0) {
        minOf(rawEffectiveFps, maxFpsOverride.coerceAtLeast(1))
    } else {
        rawEffectiveFps
    }
    val targetFrameIntervalNs = BackgroundFramePacing.frameIntervalNsForFps(effectiveTargetFps)
    val ignoreIdleRest = resolvedStyle == AnimatedBackgroundStyle.DUAL_SPOTLIGHTS
    PinpointTelemetry.recordRecomposition("AtmosphericBackdrop")
    val isScrollPaused by BackdropMotionCoordinator.isScrollPaused.collectAsState()
    val forcePaused = LocalBackdropForcePaused.current
    val staticFrozen = backgroundMotion != BackgroundMotionMode.ANIMATED ||
        reduceMotion || batterySaver || pauseAnimation || forcePaused ||
        (isBackdropIdleAtRest && !ignoreIdleRest) || effectiveTargetFps <= 0
    val shouldAnimate = !staticFrozen && !isScrollPaused
    val isPhysicsControllers = resolvedStyle == AnimatedBackgroundStyle.FLOATING_CONTROLLERS
    val density = LocalDensity.current.density

    val staticPhase = BackdropLayerPolicy.staticKeyframePhaseFor(resolvedStyle)
    val phaseState = remember(resolvedStyle) { mutableFloatStateOf(staticPhase) }
    LaunchedEffect(staticFrozen, resolvedStyle, staticPhase) {
        if (staticFrozen) phaseState.floatValue = staticPhase
    }
    LaunchedEffect(shouldAnimate, isPhysicsControllers, resolvedStyle, effectiveTargetFps, targetFrameIntervalNs) {
        if (!shouldAnimate || isPhysicsControllers) return@LaunchedEffect
        val isDualSpotlights = resolvedStyle == AnimatedBackgroundStyle.DUAL_SPOTLIGHTS
        if (effectiveTargetFps <= 30) {
            val baseSleepMs = BackgroundFramePacing.delayMsForFps(effectiveTargetFps)
            val sleepMs = if (isDualSpotlights) maxOf(baseSleepMs, 66L) else baseSleepMs
            var lastTickNs = System.nanoTime()
            while (isActive) {
                delay(sleepMs)
                if (isDualSpotlights) {
                    phaseState.floatValue = DualSpotlightTrajectory.phaseForUptimeMs(
                        android.os.SystemClock.uptimeMillis()
                    )
                } else {
                    val nowNs = System.nanoTime()
                    val dtMs = ((nowNs - lastTickNs) / 1_000_000f).coerceIn(0f, 180f)
                    lastTickNs = nowNs
                    phaseState.floatValue = (phaseState.floatValue + dtMs / 22_000f) % 1f
                }
            }
        } else {
            var lastRenderedNanos = 0L
            while (isActive) {
                withFrameNanos { frameNanos ->
                    if (BackgroundFramePacing.shouldRenderFrame(frameNanos, lastRenderedNanos, targetFrameIntervalNs)) {
                        if (isDualSpotlights) {
                            phaseState.floatValue = DualSpotlightTrajectory.phaseForUptimeMs(
                                android.os.SystemClock.uptimeMillis()
                            )
                        } else if (lastRenderedNanos != 0L) {
                            val dtMs = ((frameNanos - lastRenderedNanos) / 1_000_000f).coerceIn(0f, 140f)
                            phaseState.floatValue = (phaseState.floatValue + dtMs / 22_000f) % 1f
                        }
                        lastRenderedNanos = frameNanos
                    }
                }
            }
        }
    }

    val controllerSim = remember { FloatingControllerSimulation(count = FloatingControllerVectors.COUNT) }
    var simFrameNanos by remember { mutableLongStateOf(0L) }
    var controllerSpritesVersion by remember { mutableIntStateOf(0) }
    val simBounds = remember { FloatArray(2) }
    LaunchedEffect(isPhysicsControllers, density) {
        if (!isPhysicsControllers) return@LaunchedEffect
        val maxDesiredWidthPx = 48f * density
        withContext(Dispatchers.Default) {
            FloatingControllerVectors.ensureSpritesPrepared(maxDesiredWidthPx)
        }
        controllerSpritesVersion++
    }
    LaunchedEffect(shouldAnimate, isPhysicsControllers, density, effectiveTargetFps, targetFrameIntervalNs) {
        if (!shouldAnimate || !isPhysicsControllers) return@LaunchedEffect
        if (effectiveTargetFps <= 30) {
            val sleepMs = BackgroundFramePacing.delayMsForFps(effectiveTargetFps)
            var lastTickNs = System.nanoTime()
            while (isActive) {
                delay(sleepMs)
                val nowNs = System.nanoTime()
                val w = simBounds[0]
                val h = simBounds[1]
                if (w > 1f && h > 1f) {
                    controllerSim.ensureInitialized(w, h, density)
                    val dtSec = (nowNs - lastTickNs) / 1_000_000_000f
                    controllerSim.step(dtSec, w, h, density)
                    simFrameNanos = nowNs
                }
                lastTickNs = nowNs
            }
        } else {
            var lastRenderedNanos = 0L
            while (isActive) {
                withFrameNanos { frameNanos ->
                    if (!BackgroundFramePacing.shouldRenderFrame(frameNanos, lastRenderedNanos, targetFrameIntervalNs)) {
                        return@withFrameNanos
                    }
                    val w = simBounds[0]
                    val h = simBounds[1]
                    if (w > 1f && h > 1f) {
                        controllerSim.ensureInitialized(w, h, density)
                        if (lastRenderedNanos != 0L) {
                            val dtSec = (frameNanos - lastRenderedNanos) / 1_000_000_000f
                            controllerSim.step(dtSec, w, h, density)
                        }
                        simFrameNanos = frameNanos
                    }
                    lastRenderedNanos = frameNanos
                }
            }
        }
    }

    val reusablePath = remember { Path() }
    val cubeScratch = remember { PrismCubeScratch() }
    val primaryTintFilter = remember(drawPrimary) {
        ColorFilter.tint(drawPrimary.copy(alpha = 1f), BlendMode.Modulate)
    }
    val secondaryTintFilter = remember(drawSecondary) {
        ColorFilter.tint(drawSecondary.copy(alpha = 1f), BlendMode.Modulate)
    }
    val highlightTintFilter = remember(highlightColor) {
        ColorFilter.tint(highlightColor.copy(alpha = 1f), BlendMode.Modulate)
    }
    // Cached normalized unit radial brushes positioned/scaled with canvas transforms so
    // slow backdrops perform zero per-frame Brush or color-stop array allocations.
    val dualSpot1UnitBrush = remember(drawPrimary) {
        Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to drawPrimary.copy(alpha = 1f),
                0.32f to drawPrimary.copy(alpha = 0.56f),
                0.66f to drawPrimary.copy(alpha = 0.17f),
                1.00f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val dualSpot2UnitBrush = remember(drawPrimary, drawSecondary) {
        val companion = androidx.compose.ui.graphics.lerp(drawPrimary, drawSecondary, 0.38f)
        Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to companion.copy(alpha = 1f),
                0.32f to companion.copy(alpha = 0.56f),
                0.66f to companion.copy(alpha = 0.17f),
                1.00f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val obsidianCoreBrush = remember(safeScale) {
        Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF0C1018).copy(alpha = (0.34f * safeScale).coerceAtMost(0.42f)),
                0.55f to Color(0xFF06080D).copy(alpha = (0.16f * safeScale).coerceAtMost(0.24f)),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val primaryMistUnitBrush = remember(drawPrimary) {
        Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to drawPrimary.copy(alpha = 1f),
                0.45f to drawPrimary.copy(alpha = 0.42f),
                0.80f to drawPrimary.copy(alpha = 0.08f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val primaryVeilUnitBrush = remember(drawPrimary) {
        Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to drawPrimary.copy(alpha = 1f),
                0.55f to drawPrimary.copy(alpha = 0.28f),
                1.0f to Color.Transparent
            ),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val orbPrimaryUnitBrush = remember(drawPrimary) {
        Brush.radialGradient(
            colors = listOf(drawPrimary.copy(alpha = 1f), Color.Transparent),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val orbSecondaryUnitBrush = remember(drawSecondary) {
        Brush.radialGradient(
            colors = listOf(drawSecondary.copy(alpha = 1f), Color.Transparent),
            center = Offset.Zero,
            radius = 1f
        )
    }
    val auroraPrimaryUnitBrush = remember(drawPrimary) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.45f to drawPrimary.copy(alpha = 1f),
            1.0f to Color.Transparent,
            startY = 0f,
            endY = 1f
        )
    }
    val auroraSecondaryUnitBrush = remember(drawSecondary) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.45f to drawSecondary.copy(alpha = 1f),
            1.0f to Color.Transparent,
            startY = 0f,
            endY = 1f
        )
    }
    val horizonGlowUnitBrush = remember(drawPrimary) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.5f to drawPrimary.copy(alpha = 1f),
            1.0f to Color.Transparent,
            startY = 0f,
            endY = 1f
        )
    }
    val gpuBackend = remember(resolvedStyle) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            BackdropGpuOffloadRegistry.supportsAgslGpuShader(resolvedStyle)
        ) {
            runCatching { AgslBackdropShaderBackend(resolvedStyle) }.getOrNull()
        } else {
            null
        }
    }
    val twoPi = (2.0 * PI).toFloat()

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val phase = phaseState.floatValue

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            gpuBackend != null &&
            drawContext.canvas.nativeCanvas.isHardwareAccelerated
        ) {
            gpuBackend.draw(
                scope = this,
                phase = phase,
                primaryColor = drawPrimary,
                secondaryColor = drawSecondary,
                highlightColor = highlightColor,
                isOled = theme.isOled,
                isLight = isLight,
                safeScale = safeScale,
                density = density
            )
            return@Canvas
        }

        when (resolvedStyle) {
            AnimatedBackgroundStyle.DUAL_SPOTLIGHTS -> {
                drawDualSpotlights(
                    phase = phase,
                    spot1UnitBrush = dualSpot1UnitBrush,
                    spot2UnitBrush = dualSpot2UnitBrush,
                    isOled = theme.isOled,
                    isLight = isLight,
                    safeScale = safeScale
                )
            }
            AnimatedBackgroundStyle.OBSIDIAN_MIST -> {
                // Serene OLED-native soft obsidian radial mist with slow ambient breathe.
                // Uses ONLY the focused console's single primary hue (no competing violet wash).
                val breath = 0.5f + 0.5f * sin(phase * twoPi)
                val driftX = cos(phase * twoPi) * 0.045f
                val driftY = sin(phase * twoPi * 0.75f) * 0.032f
                val maxDim = maxOf(w, h)

                val isOledMist = theme.isOled
                if (isOledMist) {
                    val coreRadius = maxDim * 0.78f
                    withTransform({
                        translate(left = w * (0.50f + driftX * 0.4f), top = h * (0.48f + driftY * 0.4f))
                        scale(scaleX = coreRadius, scaleY = coreRadius, pivot = Offset.Zero)
                    }) {
                        drawCircle(
                            brush = obsidianCoreBrush,
                            radius = 1f,
                            center = Offset.Zero
                        )
                    }
                }

                // Luminous console mist bloom in standard themes; rich ink wash in Light; whisper-quiet in OLED
                val primaryMistAlpha = when {
                    isOledMist -> ((0.088f + 0.030f * breath) * safeScale).coerceIn(0.03f, 0.14f)
                    isLight -> ((0.28f + 0.08f * breath) * safeScale).coerceIn(0.18f, 0.42f)
                    else -> ((0.22f + 0.07f * breath) * safeScale).coerceIn(0.14f, 0.36f)
                }
                val mistRadius = maxDim * (0.68f + 0.05f * breath)
                withTransform({
                    translate(left = w * (0.46f + driftX), top = h * (0.44f + driftY))
                    scale(scaleX = mistRadius, scaleY = mistRadius, pivot = Offset.Zero)
                }) {
                    drawCircle(
                        brush = primaryMistUnitBrush,
                        radius = 1f,
                        center = Offset.Zero,
                        alpha = primaryMistAlpha
                    )
                }

                val veilAlpha = when {
                    isOledMist -> ((0.042f + 0.016f * (1f - breath)) * safeScale).coerceIn(0.015f, 0.075f)
                    isLight -> ((0.24f + 0.07f * (1f - breath)) * safeScale).coerceIn(0.14f, 0.38f)
                    else -> ((0.15f + 0.05f * (1f - breath)) * safeScale).coerceIn(0.08f, 0.26f)
                }
                val veilRadius = maxDim * (0.58f + 0.04f * (1f - breath))
                withTransform({
                    translate(left = w * (0.62f - driftX * 0.85f), top = h * (0.64f - driftY * 0.85f))
                    scale(scaleX = veilRadius, scaleY = veilRadius, pivot = Offset.Zero)
                }) {
                    drawCircle(
                        brush = if (isOledMist) primaryVeilUnitBrush else orbSecondaryUnitBrush,
                        radius = 1f,
                        center = Offset.Zero,
                        alpha = veilAlpha
                    )
                }
            }

            AnimatedBackgroundStyle.SILK_WAVES -> {
                val waveCount = 4
                val waveStrength = 1.15f * safeScale
                val startY = if (waveCount >= 5) 0.22f else 0.30f
                val stepY = if (waveCount >= 5) 0.12f else 0.15f
                for (wave in 0 until waveCount) {
                    val baseY = h * (startY + wave * stepY)
                    val amp = h * (0.045f + wave * 0.011f)
                    val shift = phase * twoPi * (1f + wave * 0.16f) + wave * 1.4f
                    reusablePath.reset()
                    val steps = 20
                    for (step in 0..steps) {
                        val xFrac = step.toFloat() / steps
                        val x = xFrac * w
                        val y = baseY +
                            sin(xFrac * twoPi * 1.25f + shift) * amp +
                            cos(xFrac * twoPi * 0.65f - shift * 0.7f) * (amp * 0.45f)
                        if (step == 0) reusablePath.moveTo(x, y) else reusablePath.lineTo(x, y)
                    }
                    val waveColor = if (wave % 2 == 0) drawPrimary else drawSecondary
                    val alpha = ((0.12f - wave * 0.012f) * waveStrength).coerceIn(0.02f, 0.28f)
                    drawPath(
                        path = reusablePath,
                        color = waveColor.copy(alpha = alpha),
                        style = Stroke(width = (3.6f - wave * 0.35f).coerceAtLeast(1.3f).dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                if (true) {
                    for (i in 0 until 8) {
                        val seed = (i + 1) * 0.173f
                        val x = ((seed * 3.7f + phase * (0.14f + (i % 3) * 0.05f)) % 1f) * w
                        val yBase = (seed * 5.3f) % 1f
                        val y = ((yBase + sin(phase * twoPi + i) * 0.03f + 1f) % 1f) * h
                        val radius = (1.6f + (i % 3) * 1.1f).dp.toPx()
                        val moteTint = if (i % 2 == 0) drawPrimary else highlightColor
                        drawCircle(
                            color = moteTint.copy(alpha = ((0.09f + (i % 3) * 0.025f) * safeScale).coerceAtMost(0.24f)),
                            radius = radius,
                            center = Offset(x, y)
                        )
                    }
                }
            }

            AnimatedBackgroundStyle.AMBIENT_ORBS -> {
                val orbs = 4
                val orbAlpha = ((if (isLight) 0.34f else 0.22f) * safeScale).coerceAtMost(if (isLight) 0.46f else 0.32f)
                for (i in 0 until orbs) {
                    val speed = 1f + (i % 2) * 0.4f
                    val angle = phase * twoPi * speed + i * 1.57f
                    val cx = w * (0.28f + 0.44f * ((i % 2).toFloat()) + cos(angle) * 0.16f)
                    val cy = h * (0.26f + 0.42f * ((i / 2).toFloat()) + sin(angle * 0.85f) * 0.14f)
                    val radius = (minOf(w, h) * (0.42f + (i % 3) * 0.09f))
                    val orbBrush = if (i % 2 == 0) orbPrimaryUnitBrush else orbSecondaryUnitBrush
                    withTransform({
                        translate(left = cx, top = cy)
                        scale(scaleX = radius, scaleY = radius, pivot = Offset.Zero)
                    }) {
                        drawCircle(
                            brush = orbBrush,
                            radius = 1f,
                            center = Offset.Zero,
                            alpha = orbAlpha
                        )
                    }
                }
            }

            AnimatedBackgroundStyle.STARFIELD_BOKEH -> {
                val stars = (36 * particleScale).toInt().coerceAtLeast(12)
                for (i in 0 until stars) {
                    val seed = (i + 1) * 0.317f
                    val layer = i % 3
                    val speed = 0.08f + layer * 0.09f
                    val x = ((seed * 7.3f + phase * speed) % 1f) * w
                    val y = (((seed * 4.1f) + sin(phase * twoPi + i * 0.4f) * 0.008f + 1f) % 1f) * h
                    val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(phase * twoPi * (2f + layer) + i * 1.7f))
                    val radius = (1.1f + layer * 0.85f).dp.toPx()
                    val color = when {
                        i % 5 == 0 -> drawPrimary
                        i % 7 == 0 -> drawSecondary
                        else -> highlightColor
                    }
                    drawCircle(
                        color = color.copy(alpha = ((if (isLight) 0.30f else 0.24f) * twinkle * safeScale).coerceAtMost(if (isLight) 0.46f else 0.34f)),
                        radius = radius,
                        center = Offset(x, y)
                    )
                }
                for (b in 0 until 6) {
                    val seed = (b + 1) * 0.419f
                    val x = ((seed * 2.9f - phase * 0.05f + 1f) % 1f) * w
                    val y = ((seed * 3.8f + sin(phase * twoPi + b) * 0.04f + 1f) % 1f) * h
                    val r = (28f + (b % 3) * 16f).dp.toPx()
                    val tint = if (b % 2 == 0) drawPrimary else drawSecondary
                    drawCircle(
                        color = tint.copy(alpha = ((if (isLight) 0.11f else 0.055f) * safeScale).coerceAtMost(if (isLight) 0.20f else 0.11f)),
                        radius = r,
                        center = Offset(x, y)
                    )
                }
            }

            AnimatedBackgroundStyle.AURORA_CURTAINS -> {
                val bands = 4
                val bandAlpha = ((if (isLight) 0.24f else 0.14f) * safeScale).coerceAtMost(if (isLight) 0.36f else 0.24f)
                for (i in 0 until bands) {
                    val baseY = h * (0.14f + i * 0.16f)
                    val curtainH = h * 0.24f
                    val gradStart = baseY - h * 0.06f
                    val gradSpan = (curtainH + h * 0.06f).coerceAtLeast(1f)
                    val unitBrush = if (i % 2 == 0) auroraPrimaryUnitBrush else auroraSecondaryUnitBrush
                    reusablePath.reset()
                    val steps = 18
                    val shift = phase * twoPi * (1f + i * 0.15f) + i * 1.2f
                    reusablePath.moveTo(0f, 1f)
                    for (s in 0..steps) {
                        val xf = s.toFloat() / steps
                        val wave = sin(xf * twoPi * 1.4f + shift) * h * 0.055f +
                            cos(xf * twoPi * 0.7f - shift * 0.6f) * h * 0.03f
                        val yNorm = ((baseY + wave) - gradStart) / gradSpan
                        reusablePath.lineTo(xf, yNorm)
                    }
                    reusablePath.lineTo(1f, 1f)
                    reusablePath.close()
                    withTransform({
                        translate(left = 0f, top = gradStart)
                        scale(scaleX = w, scaleY = gradSpan, pivot = Offset.Zero)
                    }) {
                        drawPath(
                            path = reusablePath,
                            brush = unitBrush,
                            alpha = bandAlpha
                        )
                    }
                }
            }

            AnimatedBackgroundStyle.HORIZON_GRID -> {
                val horizonY = h * 0.56f
                val glowStart = horizonY - h * 0.14f
                val glowSpan = (h * 0.32f).coerceAtLeast(1f)
                val glowAlpha = ((if (isLight) 0.24f else 0.16f) * safeScale).coerceAtMost(if (isLight) 0.34f else 0.24f)
                // Soft horizon glow using hoisted unit brush
                withTransform({
                    translate(left = 0f, top = glowStart)
                    scale(scaleX = w, scaleY = glowSpan, pivot = Offset.Zero)
                }) {
                    drawRect(
                        brush = horizonGlowUnitBrush,
                        topLeft = Offset.Zero,
                        size = Size(1f, 1f),
                        alpha = glowAlpha
                    )
                }
                val gridAlpha = ((if (isLight) 0.30f else 0.24f) * safeScale).coerceAtMost(if (isLight) 0.42f else 0.32f)
                val stroke = 1.1.dp.toPx()
                // Horizontal receding lines
                val rows = 10
                val scroll = (phase * 4f) % 1f
                for (r in 0 until rows) {
                    val t = ((r + scroll) / rows).pow(1.9f)
                    val y = horizonY + t * (h - horizonY)
                    drawLine(
                        color = drawPrimary.copy(alpha = gridAlpha * (0.25f + t * 0.75f)),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = stroke
                    )
                }
                // Perspective vertical rays
                val cols = 12
                val vanish = Offset(w * 0.5f, horizonY - h * 0.04f)
                for (c in 0..cols) {
                    val frac = c.toFloat() / cols
                    val bottomX = w * (-0.35f + frac * 1.7f)
                    drawLine(
                        color = drawSecondary.copy(alpha = gridAlpha * 0.72f),
                        start = vanish,
                        end = Offset(bottomX, h),
                        strokeWidth = stroke
                    )
                }
            }

            AnimatedBackgroundStyle.FLOATING_GEOMETRY -> {
                val count = (11 * particleScale).toInt().coerceAtLeast(5)
                for (i in 0 until count) {
                    val seed = (i + 1) * 0.271f
                    val cx = ((seed * 3.1f + sin(phase * twoPi + i) * 0.06f + 1f) % 1f) * w
                    val cy = ((seed * 4.7f - phase * (0.08f + (i % 3) * 0.03f) + 2f) % 1f) * h
                    val r = (18f + (i % 4) * 14f).dp.toPx()
                    val angleDeg = (phase * 360f * (if (i % 2 == 0) 1f else -1f) + i * 33f) % 360f
                    val color = when {
                        isLight && i % 3 == 0 -> highlightColor
                        i % 2 == 0 -> drawPrimary
                        else -> drawSecondary
                    }
                    val alpha = ((if (isLight) 0.22f else 0.16f) * safeScale).coerceAtMost(if (isLight) 0.34f else 0.26f)
                    rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
                        when (i % 3) {
                            0 -> drawCircle(
                                color = color.copy(alpha = alpha),
                                radius = r * 0.75f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            1 -> drawRect(
                                color = color.copy(alpha = alpha),
                                topLeft = Offset(cx - r * 0.55f, cy - r * 0.55f),
                                size = Size(r * 1.1f, r * 1.1f),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            else -> {
                                reusablePath.reset()
                                reusablePath.moveTo(cx, cy - r * 0.75f)
                                reusablePath.lineTo(cx + r * 0.75f, cy)
                                reusablePath.lineTo(cx, cy + r * 0.75f)
                                reusablePath.lineTo(cx - r * 0.75f, cy)
                                reusablePath.close()
                                drawPath(
                                    path = reusablePath,
                                    color = color.copy(alpha = alpha),
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }

            AnimatedBackgroundStyle.FLOATING_CONTROLLERS -> {
                // Reading simFrameNanos & controllerSpritesVersion invalidates only the draw phase at 30 FPS.
                @Suppress("UNUSED_EXPRESSION")
                simFrameNanos
                @Suppress("UNUSED_EXPRESSION")
                controllerSpritesVersion
                simBounds[0] = w
                simBounds[1] = h
                controllerSim.ensureInitialized(w, h, density)
                val bodies = controllerSim.bodies
                val maxDesiredWidthPx = 48f * density
                for (i in bodies.indices) {
                    val body = bodies[i]
                    val sprite = FloatingControllerVectors.cachedSpriteForKind(body.kind, maxDesiredWidthPx)
                        ?: continue
                    val strokeAlpha = if (isLight) {
                        ((0.26f + 0.16f * body.depth) * safeScale).coerceIn(0.22f, 0.52f)
                    } else {
                        ((0.22f + 0.18f * body.depth) * safeScale).coerceIn(0.16f, 0.46f)
                    }
                    val safeWidth = body.widthPx.coerceAtLeast(1f)
                    val tintFilter = when {
                        isLight && i % 3 == 0 -> highlightTintFilter
                        body.isPrimaryColor -> primaryTintFilter
                        else -> secondaryTintFilter
                    }
                    val drawScale = safeWidth / sprite.baseWidthPx
                    val halfBmpW = sprite.bitmap.width * 0.5f
                    val halfBmpH = sprite.bitmap.height * 0.5f
                    withTransform({
                        translate(left = body.x, top = body.y)
                        rotate(degrees = body.angleDeg, pivot = Offset.Zero)
                        scale(scaleX = drawScale, scaleY = drawScale, pivot = Offset.Zero)
                    }) {
                        drawImage(
                            image = sprite.bitmap,
                            topLeft = Offset(-halfBmpW, -halfBmpH),
                            alpha = strokeAlpha,
                            colorFilter = tintFilter
                        )
                    }
                }
            }

            AnimatedBackgroundStyle.CIRCUIT_PULSE -> {
                val traceCount = 7
                val baseAlpha = (0.10f * safeScale).coerceAtMost(0.18f)
                val pulseAlpha = (0.34f * safeScale).coerceAtMost(0.45f)
                val stroke = 1.3.dp.toPx()
                for (i in 0 until traceCount) {
                    val y0 = h * (0.12f + i * 0.13f)
                    val xBreak1 = w * (0.24f + (i % 3) * 0.14f)
                    val xBreak2 = xBreak1 + w * 0.12f
                    val y1 = y0 + (if (i % 2 == 0) 1f else -1f) * h * 0.055f
                    reusablePath.reset()
                    reusablePath.moveTo(0f, y0)
                    reusablePath.lineTo(xBreak1, y0)
                    reusablePath.lineTo(xBreak2, y1)
                    reusablePath.lineTo(w, y1)
                    val color = if (i % 2 == 0) drawPrimary else drawSecondary
                    drawPath(path = reusablePath, color = color.copy(alpha = baseAlpha), style = Stroke(width = stroke))
                    // Moving pulse dot along the horizontal segment
                    val pFrac = (phase * (1.4f + (i % 3) * 0.45f) + i * 0.21f) % 1f
                    val px = pFrac * w
                    val py = when {
                        px < xBreak1 -> y0
                        px > xBreak2 -> y1
                        else -> y0 + ((px - xBreak1) / (xBreak2 - xBreak1).coerceAtLeast(1f)) * (y1 - y0)
                    }
                    drawCircle(
                        color = color.copy(alpha = pulseAlpha),
                        radius = 3.2.dp.toPx(),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = color.copy(alpha = pulseAlpha * 0.35f),
                        radius = 10.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            AnimatedBackgroundStyle.GENTLE_EMBERS -> {
                // Soft rising glowing embers scaled by active performance budget
                val emberCount = (20 * particleScale).toInt().coerceAtLeast(8)
                for (i in 0 until emberCount) {
                    val seed = (i + 1) * 0.223f
                    val drift = (phase * (0.35f + (i % 4) * 0.12f) + seed * 3f) % 1f
                    val y = (1f - drift) * h
                    val x = ((seed * 5.7f + sin(phase * twoPi * 1.5f + i) * 0.025f + 1f) % 1f) * w
                    val fade = sin(drift * PI.toFloat()).coerceIn(0f, 1f)
                    val radius = (1.5f + (i % 3) * 1.2f).dp.toPx()
                    val color = if (i % 2 == 0) drawSecondary else drawPrimary
                    drawCircle(
                        color = color.copy(alpha = (0.30f * fade * safeScale).coerceAtMost(0.42f)),
                        radius = radius,
                        center = Offset(x, y)
                    )
                }
                // Faint slow-falling light streaks
                for (s in 0 until 6) {
                    val seed = (s + 1) * 0.389f
                    val x = ((seed * 4.3f) % 1f) * w
                    val yHead = ((phase * 0.55f + seed * 2.1f) % 1.2f) * h - h * 0.1f
                    val len = h * 0.14f
                    drawLine(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            1.0f to drawPrimary.copy(alpha = (0.14f * safeScale).coerceAtMost(0.24f)),
                            startY = yHead - len,
                            endY = yHead
                        ),
                        start = Offset(x, yHead - len),
                        end = Offset(x, yHead),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            AnimatedBackgroundStyle.MONOLITH_TOWERS -> drawMonolithTowers(
                phase = phase,
                primaryColor = drawPrimary,
                secondaryColor = drawSecondary,
                highlightColor = highlightColor,
                isLight = isLight,
                safeScale = safeScale,
                reusablePath = reusablePath
            )

            AnimatedBackgroundStyle.LIQUID_MESH -> drawLiquidMesh(
                phase = phase,
                primaryColor = drawPrimary,
                secondaryColor = drawSecondary,
                orbPrimaryUnitBrush = orbPrimaryUnitBrush,
                orbSecondaryUnitBrush = orbSecondaryUnitBrush,
                isLight = isLight,
                safeScale = safeScale,
                reusablePath = reusablePath
            )

            AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS -> drawSonicRippleRings(
                phase = phase,
                primaryColor = drawPrimary,
                secondaryColor = drawSecondary,
                highlightColor = highlightColor,
                safeScale = safeScale
            )

            AnimatedBackgroundStyle.PRISM_CUBES -> drawPrismCubes(
                phase = phase,
                primaryColor = drawPrimary,
                secondaryColor = drawSecondary,
                highlightColor = highlightColor,
                particleScale = particleScale,
                safeScale = safeScale,
                reusablePath = reusablePath,
                scratch = cubeScratch
            )

            AnimatedBackgroundStyle.RETRO_PIXEL_CASCADE -> drawRetroPixelCascade(
                phase = phase,
                primaryColor = drawPrimary,
                secondaryColor = drawSecondary,
                highlightColor = highlightColor,
                particleScale = particleScale,
                safeScale = safeScale
            )

            AnimatedBackgroundStyle.TOPOGRAPHIC_CONTOURS -> drawTopographicContours(
                phase = phase,
                primaryColor = drawPrimary,
                secondaryColor = drawSecondary,
                safeScale = safeScale,
                reusablePath = reusablePath
            )

            AnimatedBackgroundStyle.OFF -> Unit
        }
    }
}

internal data class FloatingControllerBody(
    val kind: Int,
    val depth: Float,
    val isPrimaryColor: Boolean,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var widthPx: Float,
    var angleDeg: Float,
    var angularVelDeg: Float
)

/**
 * Pure-Kotlin 2D elastic collision simulation spreading controllers across the entire viewport
 * and bouncing them cleanly off walls and one another without overlap.
 */
internal class FloatingControllerSimulation(
    val count: Int = FloatingControllerVectors.COUNT
) {
    val bodies: MutableList<FloatingControllerBody> = ArrayList(count)
    private var lastWidth: Float = 0f
    private var lastHeight: Float = 0f
    private var lastDensity: Float = 0f

    fun ensureInitialized(width: Float, height: Float, density: Float) {
        if (width <= 1f || height <= 1f || density <= 0f) return
        if (bodies.isEmpty()) {
            spawnBodies(width, height, density)
            lastWidth = width
            lastHeight = height
            lastDensity = density
            return
        }
        if (width != lastWidth || height != lastHeight || density != lastDensity) {
            val scaleX = if (lastWidth > 1f) width / lastWidth else 1f
            val scaleY = if (lastHeight > 1f) height / lastHeight else 1f
            val maxRadius = computeMaxRadiusForViewport(width, height)
            for (i in bodies.indices) {
                val b = bodies[i]
                val desiredWidth = (30f + b.depth * 18f) * density
                val desiredRadius = desiredWidth * 0.44f + 4f * density
                val effectiveRadius = desiredRadius.coerceAtMost(maxRadius)
                b.radius = effectiveRadius
                b.widthPx = ((effectiveRadius - 4f * density).coerceAtLeast(8f) / 0.44f).coerceAtMost(desiredWidth)
                b.x = (b.x * scaleX).coerceIn(b.radius, (width - b.radius).coerceAtLeast(b.radius))
                b.y = (b.y * scaleY).coerceIn(b.radius, (height - b.radius).coerceAtLeast(b.radius))
            }
            resolveOverlaps(width, height, iterations = 3)
            lastWidth = width
            lastHeight = height
            lastDensity = density
        }
    }

    private fun computeMaxRadiusForViewport(width: Float, height: Float): Float {
        // Reserve generous free OLED space so controllers drift cleanly without wedging.
        val areaRadius = sqrt((width * height * 0.24f) / (count * PI.toFloat()))
        val dimRadius = minOf(width, height) * 0.13f
        return minOf(areaRadius, dimRadius).coerceAtLeast(10f)
    }

    private fun spawnBodies(width: Float, height: Float, density: Float) {
        bodies.clear()
        val cols = if (count <= 10) 5 else 4
        val rows = ((count + cols - 1) / cols).coerceAtLeast(2)
        val maxRadius = computeMaxRadiusForViewport(width, height)
        val cellW = width / cols.toFloat()
        val cellH = height / rows.toFloat()

        val directions = floatArrayOf(
            0.38f, 1.18f, 2.02f, 2.74f, 3.55f,
            4.28f, 5.10f, 5.82f, 0.92f, 2.45f, 4.92f
        )

        for (i in 0 until count) {
            val col = i % cols
            val row = i / cols
            val depth = when (i % 3) {
                0 -> 1.00f
                1 -> 0.80f
                else -> 0.62f
            }
            val desiredWidth = (30f + depth * 18f) * density
            val radius = (desiredWidth * 0.44f + 4f * density).coerceAtMost(maxRadius)
            val widthPx = ((radius - 4f * density).coerceAtLeast(8f) / 0.44f).coerceAtMost(desiredWidth)

            val jitterX = (((i * 37) % 11) - 5) * 0.028f
            val jitterY = (((i * 53) % 11) - 5) * 0.042f
            val rawX = (col + 0.5f) * cellW + jitterX * width
            val rawY = (row + 0.5f) * cellH + jitterY * height
            val x = rawX.coerceIn(radius, (width - radius).coerceAtLeast(radius))
            val y = rawY.coerceIn(radius, (height - radius).coerceAtLeast(radius))

            val dirAngle = directions[i % directions.size]
            val speed = (24f + (i % 4) * 6f) * density
            val vx = cos(dirAngle) * speed
            val vy = sin(dirAngle) * speed
            val spinSign = if (i % 2 == 0) 1f else -1f
            val angularVelDeg = (8f + (i % 4) * 2.5f) * spinSign

            bodies.add(
                FloatingControllerBody(
                    kind = i % FloatingControllerVectors.COUNT,
                    depth = depth,
                    isPrimaryColor = i % 2 == 0,
                    x = x,
                    y = y,
                    vx = vx,
                    vy = vy,
                    radius = radius,
                    widthPx = widthPx,
                    angleDeg = (i * 33f) % 360f,
                    angularVelDeg = angularVelDeg
                )
            )
        }
        resolveOverlaps(width, height, iterations = 4)
    }

    fun step(dtSec: Float, width: Float, height: Float, density: Float) {
        if (width <= 1f || height <= 1f || density <= 0f) return
        ensureInitialized(width, height, density)
        val dt = dtSec.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        val minSpeed = 22f * density
        val maxSpeed = 68f * density
        val maxSpin = 38f

        // 1. Integrate position/angle and bounce cleanly off viewport walls.
        for (i in bodies.indices) {
            val b = bodies[i]
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.angleDeg = (b.angleDeg + b.angularVelDeg * dt) % 360f

            val minX = b.radius
            val maxX = (width - b.radius).coerceAtLeast(minX)
            val minY = b.radius
            val maxY = (height - b.radius).coerceAtLeast(minY)

            if (b.x < minX) {
                b.x = minX
                if (b.vx < 0f) {
                    b.vx = -b.vx
                    b.angularVelDeg = (b.angularVelDeg + (if (b.vy >= 0f) 7f else -7f)).coerceIn(-maxSpin, maxSpin)
                }
            } else if (b.x > maxX) {
                b.x = maxX
                if (b.vx > 0f) {
                    b.vx = -b.vx
                    b.angularVelDeg = (b.angularVelDeg + (if (b.vy >= 0f) -7f else 7f)).coerceIn(-maxSpin, maxSpin)
                }
            }

            if (b.y < minY) {
                b.y = minY
                if (b.vy < 0f) {
                    b.vy = -b.vy
                    b.angularVelDeg = (b.angularVelDeg + (if (b.vx >= 0f) -7f else 7f)).coerceIn(-maxSpin, maxSpin)
                }
            } else if (b.y > maxY) {
                b.y = maxY
                if (b.vy > 0f) {
                    b.vy = -b.vy
                    b.angularVelDeg = (b.angularVelDeg + (if (b.vx >= 0f) 7f else -7f)).coerceIn(-maxSpin, maxSpin)
                }
            }
        }

        // 2. Pairwise elastic collisions with mass-weighted separation and mild spin kick.
        for (i in 0 until bodies.size) {
            val a = bodies[i]
            val invMa = 1f / (a.radius * a.radius).coerceAtLeast(1f)
            for (j in i + 1 until bodies.size) {
                val b = bodies[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val minDist = a.radius + b.radius
                val distSq = dx * dx + dy * dy
                if (distSq < minDist * minDist) {
                    val dist = sqrt(distSq)
                    val nx = if (dist > 0.001f) dx / dist else 1f
                    val ny = if (dist > 0.001f) dy / dist else 0f
                    val invMb = 1f / (b.radius * b.radius).coerceAtLeast(1f)
                    val invMassSum = invMa + invMb

                    val overlap = minDist - dist
                    if (overlap > 0f) {
                        val corr = overlap / invMassSum
                        a.x -= nx * corr * invMa
                        a.y -= ny * corr * invMa
                        b.x += nx * corr * invMb
                        b.y += ny * corr * invMb
                    }

                    val rvx = b.vx - a.vx
                    val rvy = b.vy - a.vy
                    val rvn = rvx * nx + rvy * ny
                    if (rvn < 0f) {
                        val restitution = 1.0f
                        val impulse = -(1f + restitution) * rvn / invMassSum
                        a.vx -= nx * impulse * invMa
                        a.vy -= ny * impulse * invMa
                        b.vx += nx * impulse * invMb
                        b.vy += ny * impulse * invMb

                        val rvt = rvx * (-ny) + rvy * nx
                        val spinKick = (rvt / density * 0.16f).coerceIn(-12f, 12f)
                        a.angularVelDeg = (a.angularVelDeg + spinKick).coerceIn(-maxSpin, maxSpin)
                        b.angularVelDeg = (b.angularVelDeg - spinKick).coerceIn(-maxSpin, maxSpin)
                    }
                }
            }
        }

        // 3. Re-clamp bounds after positional separation and keep gentle ambient speeds.
        for (i in bodies.indices) {
            val b = bodies[i]
            b.x = b.x.coerceIn(b.radius, (width - b.radius).coerceAtLeast(b.radius))
            b.y = b.y.coerceIn(b.radius, (height - b.radius).coerceAtLeast(b.radius))
            val speed = hypot(b.vx, b.vy)
            if (speed < 0.001f) {
                b.vx = minSpeed
                b.vy = 0f
            } else if (speed < minSpeed) {
                val scale = minSpeed / speed
                b.vx *= scale
                b.vy *= scale
            } else if (speed > maxSpeed) {
                val scale = maxSpeed / speed
                b.vx *= scale
                b.vy *= scale
            }
        }
    }

    private fun resolveOverlaps(width: Float, height: Float, iterations: Int) {
        repeat(iterations) {
            for (i in 0 until bodies.size) {
                val a = bodies[i]
                for (j in i + 1 until bodies.size) {
                    val b = bodies[j]
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val minDist = a.radius + b.radius
                    val distSq = dx * dx + dy * dy
                    if (distSq < minDist * minDist) {
                        val dist = sqrt(distSq)
                        val nx = if (dist > 0.001f) dx / dist else 1f
                        val ny = if (dist > 0.001f) dy / dist else 0f
                        val halfOverlap = (minDist - dist) * 0.5f
                        a.x = (a.x - nx * halfOverlap).coerceIn(a.radius, (width - a.radius).coerceAtLeast(a.radius))
                        a.y = (a.y - ny * halfOverlap).coerceIn(a.radius, (height - a.radius).coerceAtLeast(a.radius))
                        b.x = (b.x + nx * halfOverlap).coerceIn(b.radius, (width - b.radius).coerceAtLeast(b.radius))
                        b.y = (b.y + ny * halfOverlap).coerceIn(b.radius, (height - b.radius).coerceAtLeast(b.radius))
                    }
                }
            }
        }
    }
}

