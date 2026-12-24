package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Art-first vertical game box-art card.
 * Renders full-bleed cached/scraped cover artwork via Coil, or a procedural
 * console-branded physical cartridge/disc label when artwork is not yet cached.
 */
@Composable
fun GameBoxArtCard(
    game: GameItem,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    discCount: Int = 1,
    isBatchSelected: Boolean = false,
    showBatchCheckbox: Boolean = false,
    artHeight: Dp = 118.dp,
    footerHeight: Dp = 44.dp
) {
    val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
    val labelTitle = game.displayTitle
    val initials = labelTitle
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() && it.first().isLetterOrDigit() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { style.monogram.take(2) }

    FocusFrame(
        focused = focused || isBatchSelected,
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 13.dp,
        accentColor = if (isBatchSelected) LauncherColors.StatusGreen else style.primaryAccent,
        surfaceColor = LauncherColors.GlassSurface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Full-bleed Cover Art Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(artHeight)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                style.primaryAccent.copy(alpha = 0.28f),
                                LauncherColors.SurfaceVariant,
                                style.secondaryAccent.copy(alpha = 0.22f)
                            )
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (game.isStorageOffline) 0.45f else 1f }
                ) {
                    // Procedural physical media cartridge/disc backing when no cover art is cached
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.06f),
                            start = Offset(0f, size.height * 0.72f),
                            end = Offset(size.width * 0.85f, 0f),
                            strokeWidth = 24.dp.toPx()
                        )
                        drawCircle(
                            color = style.primaryAccent.copy(alpha = 0.14f),
                            radius = size.minDimension * 0.44f,
                            center = Offset(size.width * 0.78f, size.height * 0.24f)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = style.monogram,
                            style = MaterialTheme.typography.labelSmall,
                            color = style.primaryAccent.copy(alpha = 0.9f)
                        )
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            ),
                            color = LauncherColors.TextPrimary.copy(alpha = 0.35f)
                        )
                    }

                    if (!game.boxArtUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = game.boxArtUrl,
                            contentDescription = labelTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Bottom readability vignette over cover art
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                )

                // Top-left status badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when {
                        game.isStorageOffline -> GlassMicroPill(text = "SD OFFLINE", tint = LauncherColors.AccentAmber)
                        game.isHidden -> GlassMicroPill(text = "HIDDEN", tint = LauncherColors.TextMuted)
                        game.romUri?.startsWith("romm://") == true -> GlassMicroPill(text = "CLOUD", tint = LauncherColors.FocusCyan)
                    }
                    val status = game.playStatusEnum
                    val statusBadge = status.badgeText
                    if (statusBadge != null && !game.isStorageOffline) {
                        val statusTint = when (status) {
                            GamePlayStatus.PLAYING -> LauncherColors.StatusGreen
                            GamePlayStatus.BACKLOG -> LauncherColors.FocusCyan
                            GamePlayStatus.BEATEN -> LauncherColors.AccentAmber
                            GamePlayStatus.NONE -> LauncherColors.TextMuted
                        }
                        GlassMicroPill(text = statusBadge, tint = statusTint)
                    }
                    if (discCount >= 2) {
                        GlassMicroPill(text = "${discCount}D", tint = style.primaryAccent)
                    }
                }

                // Top-right favorite star or batch checkbox
                if (showBatchCheckbox) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isBatchSelected) LauncherColors.StatusGreen else Color.Black.copy(alpha = 0.72f))
                            .border(1.dp, if (isBatchSelected) LauncherColors.StatusGreen else LauncherColors.GlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBatchSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = LauncherColors.Background,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                } else if (game.isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorite",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                // Bottom-left tabular play-time chip
                if (game.playTimeMinutes > 0) {
                    val hours = game.playTimeMinutes / 60
                    val mins = game.playTimeMinutes % 60
                    val text = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
                    GlassMicroPill(
                        text = text,
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    )
                }
            }

            // Frosted Metadata Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(footerHeight)
                    .background(LauncherColors.BackgroundElevated.copy(alpha = 0.90f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = labelTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (focused) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val ratingText = game.rating?.takeIf { it > 0f }?.let { "★%.1f".format(it) }
                val metaRight = when {
                    game.releaseYear != null && ratingText != null -> "${game.releaseYear} • $ratingText"
                    game.releaseYear != null -> game.releaseYear.toString()
                    ratingText != null -> ratingText
                    game.isFavorite -> "FAV"
                    else -> "—"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = style.monogram,
                        style = MaterialTheme.typography.labelSmall,
                        color = style.primaryAccent
                    )
                    Text(
                        text = metaRight,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            ratingText != null -> LauncherColors.AccentAmber
                            game.isFavorite && game.releaseYear == null -> LauncherColors.AccentAmber
                            else -> LauncherColors.TextMuted
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassMicroPill(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color.Black.copy(alpha = 0.68f))
            .border(0.8.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = tint,
            maxLines = 1
        )
    }
}
