package com.kvn92.androidfrontend.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Reusable Console folder card with explicit slots for:
 * 1) Hardware photo backdrop
 * 2) Console logo / wordmark badge
 * 3) Metadata preview (manufacturer, release year, game count)
 */
@Composable
fun ConsoleFolderCard(
    console: ConsoleInfo,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 14.dp,
        surfaceColor = LauncherColors.Surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Hardware Photo Slot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                LauncherColors.SurfaceHighlight,
                                LauncherColors.BackgroundElevated
                            )
                        )
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideogameAsset,
                    contentDescription = null,
                    tint = if (focused) LauncherColors.FocusCyan.copy(alpha = 0.7f)
                    else LauncherColors.TextMuted.copy(alpha = 0.45f),
                    modifier = Modifier.align(Alignment.Center)
                )

                if (!console.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = console.photoUrl,
                        contentDescription = console.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.35f),
                                        Color.Black.copy(alpha = 0.1f)
                                    )
                                )
                            )
                    )
                }

                // Console Logo Slot (top-left)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(LauncherColors.Background.copy(alpha = 0.85f))
                        .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = console.shortName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (focused) LauncherColors.FocusCyan else LauncherColors.TextPrimary
                    )
                }

                // Preview badge when showing layout slots
                if (console.isPreviewPlaceholder) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(LauncherColors.AccentAmberSoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "SLOT",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.AccentAmber
                        )
                    }
                }
            }

            // Metadata Preview Slot
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = console.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${console.releaseYear} • ${console.manufacturer}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${console.gameCount} ROMs",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.FocusCyan
                    )
                }
            }
        }
    }
}
