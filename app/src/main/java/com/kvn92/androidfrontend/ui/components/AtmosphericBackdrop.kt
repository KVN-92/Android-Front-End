package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Full-bleed living console backdrop combining:
 * - Crossfaded key art of the focused game/console (with optional custom fallback wallpaper)
 * - Dual radial platform-accent blooms
 * - Independent selectable procedural animated background layer (10 options)
 * - Optional CRT phosphor scanlines and cinema vignette scrim
 *
 * Respects in-app Reduce Motion and system animator scale (`LocalReduceMotion`).
 */
@Composable
fun AtmosphericBackdrop(
    artUrl: String?,
    platformStyle: PlatformVisualStyle,
    modifier: Modifier = Modifier,
    wallpaperUrl: String? = null,
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.THEME_DEFAULT,
    debounceMs: Long = 120L,
    lowResHint: Boolean = false,
    pauseAnimation: Boolean = false
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val resolvedArt = artUrl?.takeIf { it.isNotBlank() } ?: wallpaperUrl?.takeIf { it.isNotBlank() }

    // Slight debounce keeps rapid D-pad / stick holding smooth without decoding every skipped console photo.
    var debouncedArt by remember { mutableStateOf(resolvedArt) }
    LaunchedEffect(resolvedArt, reduceMotion, debounceMs) {
        if (resolvedArt == debouncedArt) return@LaunchedEffect
        if (reduceMotion) {
            debouncedArt = resolvedArt
        } else {
            delay(debounceMs)
            debouncedArt = resolvedArt
        }
    }

    val primaryColor = if (reduceMotion) {
        platformStyle.primaryAccent
    } else {
        animateColorAsState(
            targetValue = platformStyle.primaryAccent,
            animationSpec = tween(durationMillis = 360),
            label = "backdropPrimary"
        ).value
    }
    val secondaryColor = if (reduceMotion) {
        platformStyle.secondaryAccent
    } else {
        animateColorAsState(
            targetValue = platformStyle.secondaryAccent,
            animationSpec = tween(durationMillis = 360),
            label = "backdropSecondary"
        ).value
    }

    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // Crossfading full-bleed focused key artwork or fallback wallpaper (downsampled for 60fps scrolling)
        Crossfade(
            targetState = debouncedArt,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240),
            label = "backdropArtCrossfade"
        ) { currentArt ->
            if (!currentArt.isNullOrBlank()) {
                val request = remember(currentArt, context, lowResHint) {
                    ImageRequest.Builder(context)
                        .data(currentArt)
                        .size(
                            if (lowResHint) 480 else 960,
                            if (lowResHint) 270 else 540
                        )
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = if (isOled) 0.16f else 0.30f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Theme-aware blooms and CRT scanlines cached across draws
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val bloomScale = theme.bloomAlphaMultiplier
                    val drawBlooms = w > 0f && h > 0f && bloomScale > 0f && !isOled
                    val centerBloom = if (drawBlooms) {
                        Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = (0.20f * bloomScale).coerceAtMost(0.34f)), Color.Transparent),
                            center = Offset(w * 0.50f, h * 0.42f),
                            radius = w * 0.54f
                        )
                    } else null
                    val topRightBloom = if (drawBlooms) {
                        Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = (0.24f * bloomScale).coerceAtMost(0.45f)), Color.Transparent),
                            center = Offset(w * 0.84f, h * 0.16f),
                            radius = w * 0.62f
                        )
                    } else null
                    val bottomLeftBloom = if (drawBlooms) {
                        Brush.radialGradient(
                            colors = listOf(secondaryColor.copy(alpha = (0.18f * bloomScale).coerceAtMost(0.36f)), Color.Transparent),
                            center = Offset(w * 0.14f, h * 0.88f),
                            radius = w * 0.58f
                        )
                    } else null
                    val spacing = 4.dp.toPx()
                    val strokeWidth = 1.dp.toPx()
                    val lineColor = Color.Black.copy(alpha = 0.18f)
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

        AnimatedBackgroundLayer(
            style = animatedBackground,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            modifier = Modifier.fillMaxSize(),
            intensityScale = 1.0f,
            pauseAnimation = pauseAnimation
        )

        // Cinema vignette scrim protecting crossbar and shelf readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to theme.background.copy(alpha = if (isOled) 0.56f else 0.80f),
                        0.18f to theme.background.copy(alpha = if (isOled) 0.16f else 0.28f),
                        0.55f to theme.background.copy(alpha = if (isOled) 0.22f else 0.42f),
                        1.0f to theme.background.copy(alpha = if (isOled) 0.72f else 0.92f)
                    )
                )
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
    intensityScale: Float = 1.0f,
    pauseAnimation: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current

    val resolvedStyle = when (style) {
        AnimatedBackgroundStyle.OFF -> return
        AnimatedBackgroundStyle.THEME_DEFAULT -> when {
            theme.pack == ConsoleThemePack.OLED_PITCH_BLACK -> AnimatedBackgroundStyle.FLOATING_CONTROLLERS
            theme.showSilkWaves || theme.showBokehMotes -> AnimatedBackgroundStyle.SILK_WAVES
            else -> return
        }
        else -> style
    }

    val safeScale = intensityScale.coerceIn(0.15f, 1.4f)
    val shouldAnimate = !reduceMotion && !pauseAnimation
    val phaseState: State<Float> = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "animatedBg_${resolvedStyle.name}")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "animatedBgPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.35f) }
    }

    val reusablePath = remember { Path() }
    val twoPi = (2.0 * PI).toFloat()
    val useThemeWaveIntensity = style == AnimatedBackgroundStyle.THEME_DEFAULT

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val phase = phaseState.value

        when (resolvedStyle) {
            AnimatedBackgroundStyle.SILK_WAVES -> {
                val waveCount = if (useThemeWaveIntensity) theme.waveCount.coerceAtLeast(2) else 4
                val waveStrength = (if (useThemeWaveIntensity) theme.waveIntensity else 1.15f) * safeScale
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
                    val waveColor = if (wave % 2 == 0) primaryColor else secondaryColor
                    val alpha = ((0.12f - wave * 0.012f) * waveStrength).coerceIn(0.02f, 0.28f)
                    drawPath(
                        path = reusablePath,
                        color = waveColor.copy(alpha = alpha),
                        style = Stroke(width = (3.6f - wave * 0.35f).coerceAtLeast(1.3f).dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                if (!useThemeWaveIntensity || theme.showBokehMotes) {
                    for (i in 0 until 8) {
                        val seed = (i + 1) * 0.173f
                        val x = ((seed * 3.7f + phase * (0.14f + (i % 3) * 0.05f)) % 1f) * w
                        val yBase = (seed * 5.3f) % 1f
                        val y = ((yBase + sin(phase * twoPi + i) * 0.03f + 1f) % 1f) * h
                        val radius = (1.6f + (i % 3) * 1.1f).dp.toPx()
                        val moteTint = if (i % 2 == 0) primaryColor else Color.White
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
                for (i in 0 until orbs) {
                    val speed = 1f + (i % 2) * 0.4f
                    val angle = phase * twoPi * speed + i * 1.57f
                    val cx = w * (0.28f + 0.44f * ((i % 2).toFloat()) + cos(angle) * 0.16f)
                    val cy = h * (0.26f + 0.42f * ((i / 2).toFloat()) + sin(angle * 0.85f) * 0.14f)
                    val radius = (minOf(w, h) * (0.42f + (i % 3) * 0.09f))
                    val color = if (i % 2 == 0) primaryColor else secondaryColor
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = (0.22f * safeScale).coerceAtMost(0.32f)), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = radius
                        )
                    )
                }
            }

            AnimatedBackgroundStyle.STARFIELD_BOKEH -> {
                val stars = 36
                for (i in 0 until stars) {
                    val seed = (i + 1) * 0.317f
                    val layer = i % 3
                    val speed = 0.08f + layer * 0.09f
                    val x = ((seed * 7.3f + phase * speed) % 1f) * w
                    val y = (((seed * 4.1f) + sin(phase * twoPi + i * 0.4f) * 0.008f + 1f) % 1f) * h
                    val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(phase * twoPi * (2f + layer) + i * 1.7f))
                    val radius = (1.1f + layer * 0.85f).dp.toPx()
                    val color = when {
                        i % 5 == 0 -> primaryColor
                        i % 7 == 0 -> secondaryColor
                        else -> Color.White
                    }
                    drawCircle(
                        color = color.copy(alpha = (0.24f * twinkle * safeScale).coerceAtMost(0.34f)),
                        radius = radius,
                        center = Offset(x, y)
                    )
                }
                for (b in 0 until 6) {
                    val seed = (b + 1) * 0.419f
                    val x = ((seed * 2.9f - phase * 0.05f + 1f) % 1f) * w
                    val y = ((seed * 3.8f + sin(phase * twoPi + b) * 0.04f + 1f) % 1f) * h
                    val r = (28f + (b % 3) * 16f).dp.toPx()
                    val tint = if (b % 2 == 0) primaryColor else secondaryColor
                    drawCircle(
                        color = tint.copy(alpha = (0.055f * safeScale).coerceAtMost(0.11f)),
                        radius = r,
                        center = Offset(x, y)
                    )
                }
            }

            AnimatedBackgroundStyle.AURORA_CURTAINS -> {
                val bands = 4
                for (i in 0 until bands) {
                    val baseY = h * (0.14f + i * 0.16f)
                    val curtainH = h * 0.24f
                    reusablePath.reset()
                    val steps = 18
                    val shift = phase * twoPi * (1f + i * 0.15f) + i * 1.2f
                    reusablePath.moveTo(0f, baseY + curtainH)
                    for (s in 0..steps) {
                        val xf = s.toFloat() / steps
                        val x = xf * w
                        val wave = sin(xf * twoPi * 1.4f + shift) * h * 0.055f +
                            cos(xf * twoPi * 0.7f - shift * 0.6f) * h * 0.03f
                        reusablePath.lineTo(x, baseY + wave)
                    }
                    reusablePath.lineTo(w, baseY + curtainH)
                    reusablePath.close()
                    val c = if (i % 2 == 0) primaryColor else secondaryColor
                    drawPath(
                        path = reusablePath,
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to c.copy(alpha = (0.14f * safeScale).coerceAtMost(0.24f)),
                            1.0f to Color.Transparent,
                            startY = baseY - h * 0.06f,
                            endY = baseY + curtainH
                        )
                    )
                }
            }

            AnimatedBackgroundStyle.HORIZON_GRID -> {
                val horizonY = h * 0.56f
                // Soft horizon glow
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.5f to primaryColor.copy(alpha = (0.16f * safeScale).coerceAtMost(0.24f)),
                        1.0f to Color.Transparent,
                        startY = horizonY - h * 0.14f,
                        endY = horizonY + h * 0.18f
                    )
                )
                val gridAlpha = (0.24f * safeScale).coerceAtMost(0.32f)
                val stroke = 1.1.dp.toPx()
                // Horizontal receding lines
                val rows = 10
                val scroll = (phase * 4f) % 1f
                for (r in 0 until rows) {
                    val t = ((r + scroll) / rows).pow(1.9f)
                    val y = horizonY + t * (h - horizonY)
                    drawLine(
                        color = primaryColor.copy(alpha = gridAlpha * (0.25f + t * 0.75f)),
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
                        color = secondaryColor.copy(alpha = gridAlpha * 0.72f),
                        start = vanish,
                        end = Offset(bottomX, h),
                        strokeWidth = stroke
                    )
                }
            }

            AnimatedBackgroundStyle.FLOATING_GEOMETRY -> {
                val count = 11
                for (i in 0 until count) {
                    val seed = (i + 1) * 0.271f
                    val cx = ((seed * 3.1f + sin(phase * twoPi + i) * 0.06f + 1f) % 1f) * w
                    val cy = ((seed * 4.7f - phase * (0.08f + (i % 3) * 0.03f) + 2f) % 1f) * h
                    val r = (18f + (i % 4) * 14f).dp.toPx()
                    val angleDeg = (phase * 360f * (if (i % 2 == 0) 1f else -1f) + i * 33f) % 360f
                    val color = if (i % 2 == 0) primaryColor else secondaryColor
                    val alpha = (0.14f * safeScale).coerceAtMost(0.22f)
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
                // 12 controllers across near & far depth layers cycling cleanly through all 8 iconic silhouettes.
                val count = 12
                for (i in 0 until count) {
                    val seed = (i + 1) * 0.293f
                    val depth = when (i % 3) {
                        0 -> 1.00f // near
                        1 -> 0.78f // mid
                        else -> 0.58f // far
                    }
                    val cx = ((seed * 3.37f + sin(phase * twoPi + i * 1.1f) * 0.055f + 1.5f) % 1f) * w
                    val driftSpeed = 0.075f + (i % 3) * 0.025f
                    val cy = ((seed * 4.91f - phase * driftSpeed + 2.5f) % 1f) * h
                    val widthPx = (48f + depth * 38f).dp.toPx()
                    val spinDir = if (i % 2 == 0) 1f else -1f
                    val spinCycles = if (i % 3 == 0) 1f else 0.5f
                    val angleDeg = (phase * 360f * spinCycles * spinDir + i * 41f) % 360f
                    val color = if (i % 2 == 0) primaryColor else secondaryColor
                    // ~2.2x stronger contrast than Floating Geometry so silhouettes pop cleanly on OLED black.
                    val strokeAlpha = ((0.20f + 0.16f * depth) * safeScale).coerceIn(0.14f, 0.42f)
                    val fillAlpha = ((0.045f + 0.045f * depth) * safeScale).coerceIn(0.02f, 0.12f)
                    val strokeWidthPx = (1.15f + 0.55f * depth).dp.toPx()
                    rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
                        drawFloatingController(
                            kind = i % 8,
                            cx = cx,
                            cy = cy,
                            width = widthPx,
                            strokeColor = color.copy(alpha = strokeAlpha),
                            fillColor = color.copy(alpha = fillAlpha),
                            detailColor = color.copy(alpha = (strokeAlpha * 0.78f).coerceIn(0.10f, 0.36f)),
                            strokeWidth = strokeWidthPx,
                            path = reusablePath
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
                    val color = if (i % 2 == 0) primaryColor else secondaryColor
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
                // Soft rising glowing embers
                for (i in 0 until 20) {
                    val seed = (i + 1) * 0.223f
                    val drift = (phase * (0.35f + (i % 4) * 0.12f) + seed * 3f) % 1f
                    val y = (1f - drift) * h
                    val x = ((seed * 5.7f + sin(phase * twoPi * 1.5f + i) * 0.025f + 1f) % 1f) * w
                    val fade = sin(drift * PI.toFloat()).coerceIn(0f, 1f)
                    val radius = (1.5f + (i % 3) * 1.2f).dp.toPx()
                    val color = if (i % 2 == 0) secondaryColor else primaryColor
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
                            1.0f to primaryColor.copy(alpha = (0.14f * safeScale).coerceAtMost(0.24f)),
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

            AnimatedBackgroundStyle.THEME_DEFAULT, AnimatedBackgroundStyle.OFF -> Unit
        }
    }
}

/**
 * Draws one of 8 iconic retro & modern controllers in crisp vector line-art with a whisper-soft
 * fill tint, reusing a caller-owned [Path] for zero per-frame allocations at 60fps.
 *
 * 0: PlayStation DualShock
 * 1: PlayStation DualSense
 * 2: Xbox Series
 * 3: Original Xbox Duke
 * 4: Nintendo SNES
 * 5: Nintendo N64 (3-prong trident)
 * 6: Sega Genesis 6-button
 * 7: Sega Dreamcast
 */
private fun DrawScope.drawFloatingController(
    kind: Int,
    cx: Float,
    cy: Float,
    width: Float,
    strokeColor: Color,
    fillColor: Color,
    detailColor: Color,
    strokeWidth: Float,
    path: Path
) {
    val hw = width * 0.5f
    val hh = width * 0.30f
    val bodyStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val detailStroke = Stroke(width = strokeWidth * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun drawDPad(dx: Float, dy: Float, arm: Float) {
        val bar = arm * 0.38f
        drawLine(detailColor, Offset(dx - arm, dy), Offset(dx + arm, dy), strokeWidth = bar, cap = StrokeCap.Butt)
        drawLine(detailColor, Offset(dx, dy - arm), Offset(dx, dy + arm), strokeWidth = bar, cap = StrokeCap.Butt)
    }

    fun drawStick(sx: Float, sy: Float, r: Float) {
        drawCircle(detailColor, radius = r, center = Offset(sx, sy), style = detailStroke)
        drawCircle(detailColor.copy(alpha = detailColor.alpha * 0.55f), radius = r * 0.48f, center = Offset(sx, sy))
    }

    fun drawDiamondButtons(bx: Float, by: Float, spread: Float, btnR: Float) {
        drawCircle(detailColor, btnR, Offset(bx, by - spread), style = detailStroke)
        drawCircle(detailColor, btnR, Offset(bx + spread, by), style = detailStroke)
        drawCircle(detailColor, btnR, Offset(bx, by + spread), style = detailStroke)
        drawCircle(detailColor, btnR, Offset(bx - spread, by), style = detailStroke)
    }

    fun drawPathBody() {
        drawPath(path = path, color = fillColor)
        drawPath(path = path, color = strokeColor, style = bodyStroke)
    }

    path.reset()
    when (kind) {
        0 -> { // PlayStation DualShock
            path.moveTo(cx - hw * 0.62f, cy - hh * 0.68f)
            path.lineTo(cx + hw * 0.62f, cy - hh * 0.68f)
            path.cubicTo(cx + hw * 0.96f, cy - hh * 0.62f, cx + hw * 1.06f, cy + hh * 0.25f, cx + hw * 0.92f, cy + hh * 0.92f)
            path.cubicTo(cx + hw * 0.80f, cy + hh * 1.18f, cx + hw * 0.56f, cy + hh * 1.02f, cx + hw * 0.42f, cy + hh * 0.52f)
            path.lineTo(cx - hw * 0.42f, cy + hh * 0.52f)
            path.cubicTo(cx - hw * 0.56f, cy + hh * 1.02f, cx - hw * 0.80f, cy + hh * 1.18f, cx - hw * 0.92f, cy + hh * 0.92f)
            path.cubicTo(cx - hw * 1.06f, cy + hh * 0.25f, cx - hw * 0.96f, cy - hh * 0.62f, cx - hw * 0.62f, cy - hh * 0.68f)
            path.close()
            drawPathBody()
            drawDPad(cx - hw * 0.56f, cy - hh * 0.14f, width * 0.085f)
            drawDiamondButtons(cx + hw * 0.56f, cy - hh * 0.14f, width * 0.075f, width * 0.028f)
            drawStick(cx - hw * 0.25f, cy + hh * 0.30f, width * 0.068f)
            drawStick(cx + hw * 0.25f, cy + hh * 0.30f, width * 0.068f)
            drawRect(detailColor, Offset(cx - width * 0.07f, cy - hh * 0.12f), Size(width * 0.045f, width * 0.018f), style = detailStroke)
            drawRect(detailColor, Offset(cx + width * 0.025f, cy - hh * 0.12f), Size(width * 0.045f, width * 0.018f), style = detailStroke)
        }
        1 -> { // PlayStation DualSense
            path.moveTo(cx - hw * 0.55f, cy - hh * 0.72f)
            path.lineTo(cx + hw * 0.55f, cy - hh * 0.72f)
            path.cubicTo(cx + hw * 0.92f, cy - hh * 0.68f, cx + hw * 1.08f, cy + hh * 0.32f, cx + hw * 0.88f, cy + hh * 1.02f)
            path.cubicTo(cx + hw * 0.76f, cy + hh * 1.24f, cx + hw * 0.52f, cy + hh * 0.96f, cx + hw * 0.44f, cy + hh * 0.46f)
            path.cubicTo(cx + hw * 0.28f, cy + hh * 0.30f, cx - hw * 0.28f, cy + hh * 0.30f, cx - hw * 0.44f, cy + hh * 0.46f)
            path.cubicTo(cx - hw * 0.52f, cy + hh * 0.96f, cx - hw * 0.76f, cy + hh * 1.24f, cx - hw * 0.88f, cy + hh * 1.02f)
            path.cubicTo(cx - hw * 1.08f, cy + hh * 0.32f, cx - hw * 0.92f, cy - hh * 0.68f, cx - hw * 0.55f, cy - hh * 0.72f)
            path.close()
            drawPathBody()
            // Sculpted touchpad trapezoid
            drawRoundRect(
                color = detailColor,
                topLeft = Offset(cx - hw * 0.30f, cy - hh * 0.64f),
                size = Size(hw * 0.60f, hh * 0.54f),
                cornerRadius = CornerRadius(width * 0.03f),
                style = detailStroke
            )
            drawDPad(cx - hw * 0.58f, cy - hh * 0.14f, width * 0.075f)
            drawDiamondButtons(cx + hw * 0.58f, cy - hh * 0.14f, width * 0.072f, width * 0.026f)
            drawStick(cx - hw * 0.24f, cy + hh * 0.26f, width * 0.068f)
            drawStick(cx + hw * 0.24f, cy + hh * 0.26f, width * 0.068f)
        }
        2 -> { // Xbox Series
            path.moveTo(cx - hw * 0.42f, cy - hh * 0.74f)
            path.cubicTo(cx - hw * 0.18f, cy - hh * 0.84f, cx + hw * 0.18f, cy - hh * 0.84f, cx + hw * 0.42f, cy - hh * 0.74f)
            path.cubicTo(cx + hw * 0.88f, cy - hh * 0.66f, cx + hw * 1.06f, cy + hh * 0.22f, cx + hw * 0.90f, cy + hh * 0.98f)
            path.cubicTo(cx + hw * 0.78f, cy + hh * 1.20f, cx + hw * 0.52f, cy + hh * 0.96f, cx + hw * 0.42f, cy + hh * 0.58f)
            path.cubicTo(cx + hw * 0.20f, cy + hh * 0.42f, cx - hw * 0.20f, cy + hh * 0.42f, cx - hw * 0.42f, cy + hh * 0.58f)
            path.cubicTo(cx - hw * 0.52f, cy + hh * 0.96f, cx - hw * 0.78f, cy + hh * 1.20f, cx - hw * 0.90f, cy + hh * 0.98f)
            path.cubicTo(cx - hw * 1.06f, cy + hh * 0.22f, cx - hw * 0.88f, cy - hh * 0.66f, cx - hw * 0.42f, cy - hh * 0.74f)
            path.close()
            drawPathBody()
            // Glowing Xbox guide emblem
            drawCircle(detailColor, width * 0.052f, Offset(cx, cy - hh * 0.44f), style = detailStroke)
            // Asymmetric sticks & D-pad
            drawStick(cx - hw * 0.50f, cy - hh * 0.16f, width * 0.072f)
            drawDPad(cx - hw * 0.26f, cy + hh * 0.26f, width * 0.068f)
            drawStick(cx + hw * 0.26f, cy + hh * 0.24f, width * 0.072f)
            drawDiamondButtons(cx + hw * 0.54f, cy - hh * 0.18f, width * 0.072f, width * 0.026f)
        }
        3 -> { // Original Xbox Duke
            path.moveTo(cx - hw * 0.46f, cy - hh * 0.88f)
            path.cubicTo(cx - hw * 0.16f, cy - hh * 1.00f, cx + hw * 0.16f, cy - hh * 1.00f, cx + hw * 0.46f, cy - hh * 0.88f)
            path.cubicTo(cx + hw * 0.98f, cy - hh * 0.76f, cx + hw * 1.12f, cy + hh * 0.22f, cx + hw * 0.92f, cy + hh * 0.96f)
            path.cubicTo(cx + hw * 0.76f, cy + hh * 1.24f, cx + hw * 0.46f, cy + hh * 0.98f, cx + hw * 0.34f, cy + hh * 0.64f)
            path.cubicTo(cx + hw * 0.12f, cy + hh * 0.74f, cx - hw * 0.12f, cy + hh * 0.74f, cx - hw * 0.34f, cy + hh * 0.64f)
            path.cubicTo(cx - hw * 0.46f, cy + hh * 0.98f, cx - hw * 0.76f, cy + hh * 1.24f, cx - hw * 0.92f, cy + hh * 0.96f)
            path.cubicTo(cx - hw * 1.12f, cy + hh * 0.22f, cx - hw * 0.98f, cy - hh * 0.76f, cx - hw * 0.46f, cy - hh * 0.88f)
            path.close()
            drawPathBody()
            // Iconic oversized center Xbox jewel
            drawOval(detailColor, Offset(cx - width * 0.088f, cy - hh * 0.56f), Size(width * 0.176f, hh * 0.72f), style = detailStroke)
            drawStick(cx - hw * 0.54f, cy - hh * 0.18f, width * 0.070f)
            drawDPad(cx - hw * 0.30f, cy + hh * 0.34f, width * 0.068f)
            drawStick(cx + hw * 0.30f, cy + hh * 0.32f, width * 0.070f)
            drawDiamondButtons(cx + hw * 0.56f, cy - hh * 0.16f, width * 0.072f, width * 0.025f)
        }
        4 -> { // Nintendo SNES dogbone
            val pillR = hh * 0.72f
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(cx - hw * 0.96f, cy - hh * 0.66f),
                size = Size(hw * 1.92f, hh * 1.32f),
                cornerRadius = CornerRadius(pillR, pillR)
            )
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(cx - hw * 0.96f, cy - hh * 0.66f),
                size = Size(hw * 1.92f, hh * 1.32f),
                cornerRadius = CornerRadius(pillR, pillR),
                style = bodyStroke
            )
            drawDPad(cx - hw * 0.54f, cy, width * 0.095f)
            drawCircle(detailColor, width * 0.145f, Offset(cx + hw * 0.54f, cy), style = detailStroke)
            drawDiamondButtons(cx + hw * 0.54f, cy, width * 0.078f, width * 0.029f)
            // Angled Select / Start pills
            rotate(-24f, pivot = Offset(cx - width * 0.065f, cy + hh * 0.06f)) {
                drawLine(detailColor, Offset(cx - width * 0.105f, cy + hh * 0.06f), Offset(cx - width * 0.025f, cy + hh * 0.06f), strokeWidth * 1.15f, StrokeCap.Round)
            }
            rotate(-24f, pivot = Offset(cx + width * 0.055f, cy + hh * 0.06f)) {
                drawLine(detailColor, Offset(cx + width * 0.015f, cy + hh * 0.06f), Offset(cx + width * 0.095f, cy + hh * 0.06f), strokeWidth * 1.15f, StrokeCap.Round)
            }
        }
        5 -> { // Nintendo N64 3-prong trident
            path.moveTo(cx - hw * 0.60f, cy - hh * 0.80f)
            path.lineTo(cx + hw * 0.60f, cy - hh * 0.80f)
            path.cubicTo(cx + hw * 0.96f, cy - hh * 0.70f, cx + hw * 1.06f, cy + hh * 0.34f, cx + hw * 0.82f, cy + hh * 1.06f)
            path.cubicTo(cx + hw * 0.66f, cy + hh * 1.24f, cx + hw * 0.44f, cy + hh * 0.78f, cx + hw * 0.34f, cy + hh * 0.24f)
            path.lineTo(cx + hw * 0.18f, cy + hh * 0.24f)
            path.lineTo(cx + hw * 0.13f, cy + hh * 1.14f)
            path.cubicTo(cx + hw * 0.10f, cy + hh * 1.36f, cx - hw * 0.10f, cy + hh * 1.36f, cx - hw * 0.13f, cy + hh * 1.14f)
            path.lineTo(cx - hw * 0.18f, cy + hh * 0.24f)
            path.lineTo(cx - hw * 0.34f, cy + hh * 0.24f)
            path.cubicTo(cx - hw * 0.44f, cy + hh * 0.78f, cx - hw * 0.66f, cy + hh * 1.24f, cx - hw * 0.82f, cy + hh * 1.06f)
            path.cubicTo(cx - hw * 1.06f, cy + hh * 0.34f, cx - hw * 0.96f, cy - hh * 0.70f, cx - hw * 0.60f, cy - hh * 0.80f)
            path.close()
            drawPathBody()
            drawDPad(cx - hw * 0.56f, cy - hh * 0.18f, width * 0.082f)
            drawStick(cx, cy + hh * 0.14f, width * 0.070f)
            drawCircle(detailColor, width * 0.036f, Offset(cx, cy - hh * 0.36f), style = detailStroke) // Start
            // C-button cluster + A/B
            drawDiamondButtons(cx + hw * 0.60f, cy - hh * 0.30f, width * 0.056f, width * 0.020f)
            drawCircle(detailColor, width * 0.034f, Offset(cx + hw * 0.44f, cy + hh * 0.12f), style = detailStroke)
            drawCircle(detailColor, width * 0.034f, Offset(cx + hw * 0.56f, cy - hh * 0.02f), style = detailStroke)
        }
        6 -> { // Sega Genesis 6-button
            path.moveTo(cx - hw * 0.54f, cy - hh * 0.72f)
            path.cubicTo(cx - hw * 0.18f, cy - hh * 0.88f, cx + hw * 0.18f, cy - hh * 0.88f, cx + hw * 0.54f, cy - hh * 0.72f)
            path.cubicTo(cx + hw * 0.98f, cy - hh * 0.56f, cx + hw * 1.08f, cy + hh * 0.36f, cx + hw * 0.84f, cy + hh * 0.96f)
            path.cubicTo(cx + hw * 0.66f, cy + hh * 1.18f, cx + hw * 0.40f, cy + hh * 0.86f, cx + hw * 0.28f, cy + hh * 0.54f)
            path.cubicTo(cx + hw * 0.10f, cy + hh * 0.40f, cx - hw * 0.10f, cy + hh * 0.40f, cx - hw * 0.28f, cy + hh * 0.54f)
            path.cubicTo(cx - hw * 0.40f, cy + hh * 0.86f, cx - hw * 0.66f, cy + hh * 1.18f, cx - hw * 0.84f, cy + hh * 0.96f)
            path.cubicTo(cx - hw * 1.08f, cy + hh * 0.36f, cx - hw * 0.98f, cy - hh * 0.56f, cx - hw * 0.54f, cy - hh * 0.72f)
            path.close()
            drawPathBody()
            drawCircle(detailColor, width * 0.115f, Offset(cx - hw * 0.52f, cy - hh * 0.04f), style = detailStroke)
            drawDPad(cx - hw * 0.52f, cy - hh * 0.04f, width * 0.075f)
            // Start pill
            drawLine(detailColor, Offset(cx - width * 0.04f, cy - hh * 0.14f), Offset(cx + width * 0.04f, cy - hh * 0.14f), strokeWidth * 1.3f, StrokeCap.Round)
            // Signature 2x3 Genesis 6-button arc
            val btnR = width * 0.025f
            for (c in 0..2) {
                val bx = cx + hw * (0.34f + c * 0.16f)
                val arcOff = if (c == 1) -hh * 0.10f else 0f
                drawCircle(detailColor, btnR * 0.82f, Offset(bx, cy - hh * 0.22f + arcOff), style = detailStroke)
                drawCircle(detailColor, btnR, Offset(bx, cy + hh * 0.16f + arcOff), style = detailStroke)
            }
        }
        else -> { // Sega Dreamcast
            path.moveTo(cx - hw * 0.64f, cy - hh * 0.88f)
            path.cubicTo(cx - hw * 0.22f, cy - hh * 1.02f, cx + hw * 0.22f, cy - hh * 1.02f, cx + hw * 0.64f, cy - hh * 0.88f)
            path.cubicTo(cx + hw * 0.98f, cy - hh * 0.68f, cx + hw * 1.02f, cy + hh * 0.34f, cx + hw * 0.84f, cy + hh * 1.00f)
            path.cubicTo(cx + hw * 0.72f, cy + hh * 1.18f, cx + hw * 0.50f, cy + hh * 0.96f, cx + hw * 0.42f, cy + hh * 0.66f)
            path.cubicTo(cx + hw * 0.18f, cy + hh * 0.46f, cx - hw * 0.18f, cy + hh * 0.46f, cx - hw * 0.42f, cy + hh * 0.66f)
            path.cubicTo(cx - hw * 0.50f, cy + hh * 0.96f, cx - hw * 0.72f, cy + hh * 1.18f, cx - hw * 0.84f, cy + hh * 1.00f)
            path.cubicTo(cx - hw * 1.02f, cy + hh * 0.34f, cx - hw * 0.98f, cy - hh * 0.68f, cx - hw * 0.64f, cy - hh * 0.88f)
            path.close()
            drawPathBody()
            // Iconic center VMU window
            drawRoundRect(
                color = detailColor,
                topLeft = Offset(cx - hw * 0.24f, cy - hh * 0.72f),
                size = Size(hw * 0.48f, hh * 0.62f),
                cornerRadius = CornerRadius(width * 0.025f),
                style = detailStroke
            )
            drawStick(cx - hw * 0.52f, cy - hh * 0.24f, width * 0.072f)
            drawDPad(cx - hw * 0.36f, cy + hh * 0.28f, width * 0.068f)
            drawDiamondButtons(cx + hw * 0.54f, cy - hh * 0.14f, width * 0.072f, width * 0.028f)
            // Downward triangle Start button
            val triY = cy + hh * 0.20f
            drawLine(detailColor, Offset(cx - width * 0.045f, triY - width * 0.022f), Offset(cx + width * 0.045f, triY - width * 0.022f), strokeWidth * 0.9f, StrokeCap.Round)
            drawLine(detailColor, Offset(cx - width * 0.045f, triY - width * 0.022f), Offset(cx, triY + width * 0.045f), strokeWidth * 0.9f, StrokeCap.Round)
            drawLine(detailColor, Offset(cx + width * 0.045f, triY - width * 0.022f), Offset(cx, triY + width * 0.045f), strokeWidth * 0.9f, StrokeCap.Round)
        }
    }
}
