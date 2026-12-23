package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Reusable vertical box-art card slot rendering cached/scraped artwork via Coil
 * with a clean placeholder fallback when artwork is unavailable.
 */
@Composable
fun GameBoxArtCard(
    game: GameItem,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 12.dp,
        surfaceColor = LauncherColors.Surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Cover Art Slot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                LauncherColors.SurfaceVariant,
                                LauncherColors.BackgroundElevated
                            )
                        )
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesomeMosaic,
                    contentDescription = null,
                    tint = if (focused) LauncherColors.FocusCyan.copy(alpha = 0.65f)
                    else LauncherColors.TextMuted.copy(alpha = 0.4f),
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center)
                )

                if (!game.boxArtUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = game.boxArtUrl,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (game.isPreviewPlaceholder) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(LauncherColors.AccentAmberSoft)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ART SLOT",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.AccentAmber
                        )
                    }
                } else if (game.romUri?.startsWith("romm://") == true) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(LauncherColors.FocusCyanSoft)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "CLOUD",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.FocusCyan
                        )
                    }
                }

                if (game.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(16.dp)
                    )
                }

                if (game.playTimeMinutes > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(LauncherColors.Background.copy(alpha = 0.85f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        val hours = game.playTimeMinutes / 60
                        val mins = game.playTimeMinutes % 60
                        val text = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextPrimary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = game.releaseYear?.toString() ?: "—",
                        style = MaterialTheme.typography.labelSmall
                    )
                    if (game.isFavorite) {
                        Text(
                            text = "FAV",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.AccentAmber
                        )
                    }
                }
            }
        }
    }
}
