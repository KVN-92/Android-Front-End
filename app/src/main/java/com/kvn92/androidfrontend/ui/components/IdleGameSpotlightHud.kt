package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import java.util.Locale

/**
 * Pure Kotlin formatter for the borderless idle top game HUD metadata line.
 */
object IdleGameHudFormatter {
    fun buildMetadataLine(game: GameItem): String = buildList {
        game.releaseYear?.takeIf { it > 0 }?.let { add(it.toString()) }
        val studio = game.developer?.takeIf { it.isNotBlank() }
            ?: game.publisher?.takeIf { it.isNotBlank() }
        if (studio != null) add(studio)
        game.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
        game.rating?.takeIf { it > 0f }?.let {
            add(String.format(Locale.US, "★ %.1f", it))
        }
    }.joinToString("  •  ")
}

/**
 * Borderless centered 2-line floating HUD fading down from the top edge of the 5x4 game grid
 * when the user is idle. Shows the game's Clear Logo (or bold shadowed title) plus
 * `Release Year • Studio • Genre • ★ Rating` over a tight, content-hugging 2D feathered black
 * gradient anchored flush to the top bezel.
 */
@Composable
fun IdleGameSpotlightHud(
    title: String,
    clearLogoUrl: String?,
    metadataLine: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .widthIn(max = 564.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val featherX = 24.dp.toPx().coerceAtMost(w * 0.35f)
                val sideStop = if (w > 1f) (featherX / w).coerceIn(0.04f, 0.35f) else 0.15f
                val verticalMask = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.86f),
                    0.58f to Color.Black.copy(alpha = 0.72f),
                    1.0f to Color.Transparent
                )
                val horizontalMask = Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    sideStop to Color.Black,
                    (1f - sideStop) to Color.Black,
                    1.0f to Color.Transparent
                )
                onDrawBehind {
                    if (w <= 1f || h <= 1f) return@onDrawBehind
                    drawRect(brush = verticalMask)
                    drawRect(brush = horizontalMask, blendMode = BlendMode.DstIn)
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(start = 26.dp, end = 26.dp, top = 8.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (!clearLogoUrl.isNullOrBlank()) {
                val request = remember(clearLogoUrl, context) {
                    ImageRequest.Builder(context)
                        .data(clearLogoUrl)
                        .size(640, 160)
                        .precision(Precision.INEXACT)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.Center,
                    modifier = Modifier
                        .height(38.dp)
                        .widthIn(max = 320.dp)
                )
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.90f),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f
                        )
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            if (metadataLine.isNotBlank()) {
                Text(
                    text = metadataLine,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Medium,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.90f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f
                        )
                    ),
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
