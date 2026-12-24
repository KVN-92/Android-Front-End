package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.LaunchIgnitionState
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch

/**
 * Ceremonial ~350ms Launch Ignition zoom & Clear Logo surge shown right before emulator handoff.
 * Honors LocalReduceMotion with a static crisp presentation when enabled.
 */
@Composable
fun LaunchIgnitionOverlay(
    state: LaunchIgnitionState,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val style = ConsolePlatformPalette.forConsoleId(state.consoleId)

    val scrimAlpha = remember(state.startedAtMs) { Animatable(if (reduceMotion) 0.90f else 0.15f) }
    val artScale = remember(state.startedAtMs) { Animatable(if (reduceMotion) 1.0f else 0.90f) }
    val logoScale = remember(state.startedAtMs) { Animatable(if (reduceMotion) 1.0f else 0.94f) }

    LaunchedEffect(state.startedAtMs, reduceMotion) {
        if (!reduceMotion) {
            launch { scrimAlpha.animateTo(0.90f, tween(220, easing = FastOutSlowInEasing)) }
            launch { artScale.animateTo(1.07f, tween(320, easing = FastOutSlowInEasing)) }
            launch { logoScale.animateTo(1.04f, tween(320, easing = FastOutSlowInEasing)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        style.primaryAccent.copy(alpha = scrimAlpha.value * 0.34f),
                        theme.background.copy(alpha = scrimAlpha.value),
                        Color.Black.copy(alpha = scrimAlpha.value)
                    )
                )
            )
            .consoleClickable(onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = artScale.value
                        scaleY = artScale.value
                    }
                    .size(width = 168.dp, height = 216.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceVariant)
                    .border(2.dp, style.primaryAccent, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!state.artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.artUrl,
                        contentDescription = state.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                    )
                } else {
                    ConsoleHardwareEmblem(
                        consoleId = state.consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.92f,
                        modifier = Modifier.size(width = 96.dp, height = 68.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                }
            ) {
                if (!state.clearLogoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.clearLogoUrl,
                        contentDescription = state.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(44.dp)
                            .widthIn(max = 320.dp)
                    )
                } else {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = LauncherColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "STARTING • ${state.subtitle.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = style.primaryAccent,
                    maxLines = 1
                )
            }
        }
    }
}
