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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed living console backdrop combining:
 * - Crossfaded key art of the focused game/console (with optional custom fallback wallpaper)
 * - Dual radial platform-accent blooms
 * - Theme-aware silk wave ribbons, CRT phosphor scanlines, or true OLED pitch black
 * - Cinema vignette scrim for effortless headline and HUD readability
 *
 * Respects in-app Reduce Motion and system animator scale (`LocalReduceMotion`).
 */
@Composable
fun AtmosphericBackdrop(
    artUrl: String?,
    platformStyle: PlatformVisualStyle,
    modifier: Modifier = Modifier,
    wallpaperUrl: String? = null
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val resolvedArt = artUrl?.takeIf { it.isNotBlank() } ?: wallpaperUrl?.takeIf { it.isNotBlank() }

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

    val phase = if (!reduceMotion && (theme.showSilkWaves || theme.showBokehMotes)) {
        val transition = rememberInfiniteTransition(label = "silkWaveTransition")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "silkWavePhase"
        )
        animated
    } else {
        0.35f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.background)
    ) {
        // Crossfading full-bleed focused key artwork or fallback wallpaper
        Crossfade(
            targetState = resolvedArt,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240),
            label = "backdropArtCrossfade"
        ) { currentArt ->
            if (!currentArt.isNullOrBlank()) {
                AsyncImage(
                    model = currentArt,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = if (theme.pack == com.kvn92.androidfrontend.data.model.ConsoleThemePack.OLED_PITCH_BLACK) 0.16f else 0.30f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Theme-aware blooms, silk waves, scanlines, and bokeh motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val bloomScale = theme.bloomAlphaMultiplier
            if (bloomScale > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = (0.24f * bloomScale).coerceAtMost(0.45f)), Color.Transparent),
                        center = Offset(w * 0.84f, h * 0.16f),
                        radius = w * 0.62f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = (0.18f * bloomScale).coerceAtMost(0.36f)), Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.88f),
                        radius = w * 0.58f
                    )
                )
            }

            val twoPi = (2.0 * PI).toFloat()
            if (theme.showSilkWaves && theme.waveCount > 0) {
                val waveCount = theme.waveCount
                val startY = if (waveCount >= 5) 0.22f else 0.34f
                val stepY = if (waveCount >= 5) 0.12f else 0.16f
                for (wave in 0 until waveCount) {
                    val baseY = h * (startY + wave * stepY)
                    val amp = h * (0.045f + wave * 0.011f)
                    val shift = phase * twoPi * (1f + wave * 0.16f) + wave * 1.4f
                    val path = Path()
                    val steps = 28
                    for (step in 0..steps) {
                        val xFrac = step.toFloat() / steps
                        val x = xFrac * w
                        val y = baseY +
                            sin(xFrac * twoPi * 1.25f + shift) * amp +
                            cos(xFrac * twoPi * 0.65f - shift * 0.7f) * (amp * 0.45f)
                        if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    val waveColor = if (wave % 2 == 0) primaryColor else secondaryColor
                    val alpha = ((0.10f - wave * 0.012f) * theme.waveIntensity).coerceIn(0.02f, 0.24f)
                    drawPath(
                        path = path,
                        color = waveColor.copy(alpha = alpha),
                        style = Stroke(width = (3.5f - wave * 0.4f).coerceAtLeast(1.2f).dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            if (theme.showBokehMotes) {
                val moteCount = 8
                for (i in 0 until moteCount) {
                    val seed = (i + 1) * 0.173f
                    val x = ((seed * 3.7f + phase * (0.14f + (i % 3) * 0.05f)) % 1f) * w
                    val yBase = (seed * 5.3f) % 1f
                    val y = ((yBase + sin(phase * twoPi + i) * 0.03f + 1f) % 1f) * h
                    val radius = (1.6f + (i % 3) * 1.1f).dp.toPx()
                    val moteTint = if (i % 2 == 0) primaryColor else Color.White
                    drawCircle(
                        color = moteTint.copy(alpha = 0.09f + (i % 3) * 0.025f),
                        radius = radius,
                        center = Offset(x, y)
                    )
                }
            }

            if (theme.showScanlines) {
                val spacing = 4.dp.toPx()
                var y = 0f
                val lineColor = Color.Black.copy(alpha = 0.18f)
                while (y < h) {
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    y += spacing
                }
            }
        }

        // Cinema vignette scrim protecting crossbar and shelf readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to theme.background.copy(alpha = 0.80f),
                        0.18f to theme.background.copy(alpha = 0.28f),
                        0.55f to theme.background.copy(alpha = 0.42f),
                        1.0f to theme.background.copy(alpha = 0.92f)
                    )
                )
        )
    }
}
