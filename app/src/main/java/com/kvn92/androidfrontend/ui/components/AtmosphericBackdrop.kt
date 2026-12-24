package com.kvn92.androidfrontend.ui.components

import android.animation.ValueAnimator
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
import androidx.compose.runtime.remember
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
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed living console backdrop combining:
 * - Crossfaded key art of the focused game/console (PS5-inspired atmosphere)
 * - Dual radial platform-accent blooms
 * - Subtle flowing XMB-style silk wave ribbons and warm bokeh motes
 * - Cinema vignette scrim for effortless headline and HUD readability
 *
 * Respects system animator scale (`!animationsEnabled` freezes motion at a serene frame).
 */
@Composable
fun AtmosphericBackdrop(
    artUrl: String?,
    platformStyle: PlatformVisualStyle,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = remember {
        runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }

    val primaryColor by animateColorAsState(
        targetValue = platformStyle.primaryAccent,
        animationSpec = tween(durationMillis = 360),
        label = "backdropPrimary"
    )
    val secondaryColor by animateColorAsState(
        targetValue = platformStyle.secondaryAccent,
        animationSpec = tween(durationMillis = 360),
        label = "backdropSecondary"
    )

    val phase = if (animationsEnabled) {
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
            .background(LauncherColors.Background)
    ) {
        // Crossfading full-bleed focused key artwork
        Crossfade(
            targetState = artUrl,
            animationSpec = tween(durationMillis = 240),
            label = "backdropArtCrossfade"
        ) { currentArt ->
            if (!currentArt.isNullOrBlank()) {
                AsyncImage(
                    model = currentArt,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.30f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Dual radial platform blooms + flowing silk waves + warm bokeh motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(w * 0.84f, h * 0.16f),
                    radius = w * 0.62f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryColor.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.88f),
                    radius = w * 0.58f
                )
            )

            // Flowing XMB-inspired translucent silk ribbons
            val twoPi = (2.0 * PI).toFloat()
            val waveCount = 3
            for (wave in 0 until waveCount) {
                val baseY = h * (0.34f + wave * 0.16f)
                val amp = h * (0.045f + wave * 0.012f)
                val shift = phase * twoPi * (1f + wave * 0.18f) + wave * 1.4f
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
                drawPath(
                    path = path,
                    color = waveColor.copy(alpha = 0.10f - wave * 0.018f),
                    style = Stroke(width = (3.5f - wave * 0.6f).dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Drifting soft ambient bokeh dust motes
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

        // Cinema vignette scrim protecting crossbar and shelf readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to LauncherColors.Background.copy(alpha = 0.80f),
                        0.18f to LauncherColors.Background.copy(alpha = 0.28f),
                        0.55f to LauncherColors.Background.copy(alpha = 0.42f),
                        1.0f to LauncherColors.Background.copy(alpha = 0.92f)
                    )
                )
        )
    }
}
