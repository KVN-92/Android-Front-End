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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.kvn92.androidfrontend.data.model.SuspendedGameSession
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme

/**
 * Suspended active game card sharing the 72.dp top row on Library landing.
 * Shows artwork, elapsed session time, live paused indicator, and interactive A Resume / X Close pills.
 */
@Composable
fun SuspendedGameBannerCard(
    suspended: SuspendedGameSession,
    focused: Boolean,
    onResumeClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp
) {
    val style = ConsolePlatformPalette.forConsoleId(suspended.consoleId)
    val theme = LocalConsoleTheme.current
    val elapsedLabel = formatSessionDurationCompact(suspended.sessionElapsedMs)

    FocusFrame(
        focused = focused,
        onClick = onResumeClick,
        modifier = modifier,
        cornerRadius = 12.dp,
        accentColor = LauncherColors.StatusGreen,
        surfaceColor = theme.glassSurface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            LauncherColors.StatusGreen.copy(alpha = 0.24f),
                            theme.surfaceVariant,
                            style.primaryAccent.copy(alpha = 0.22f)
                        )
                    )
                )
        ) {
            if (!suspended.artUrl.isNullOrBlank()) {
                AsyncImage(
                    model = suspended.artUrl,
                    contentDescription = suspended.gameTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.92f }
                )
            } else {
                ConsoleHardwareEmblem(
                    consoleId = suspended.consoleId,
                    primaryAccent = style.primaryAccent,
                    secondaryAccent = style.secondaryAccent,
                    strokeAlpha = if (focused) 0.58f else 0.36f,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .size(width = 72.dp, height = 48.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.86f),
                                Color.Black.copy(alpha = 0.62f),
                                Color.Black.copy(alpha = 0.42f)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.62f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.68f))
                                .border(0.8.dp, style.primaryAccent.copy(alpha = 0.62f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = style.monogram,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                color = style.primaryAccent,
                                maxLines = 1
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(0.8.dp, LauncherColors.StatusGreen.copy(alpha = 0.75f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(LauncherColors.StatusGreen)
                            )
                            Text(
                                text = "SUSPENDED",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                color = LauncherColors.StatusGreen,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = elapsedLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                    ) {
                        if (!suspended.clearLogoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = suspended.clearLogoUrl,
                                contentDescription = suspended.gameTitle,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .height(24.dp)
                                    .widthIn(max = 136.dp)
                            )
                        } else {
                            Text(
                                text = suspended.gameTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.68f))
                                .border(0.8.dp, LauncherColors.StatusGreen.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                .consoleClickable(onClick = onResumeClick)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            ControllerGlyph(
                                button = "A",
                                actionLabel = "Resume",
                                tint = LauncherColors.StatusGreen
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.68f))
                                .border(0.8.dp, Color(0xFFFB7185).copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                .consoleClickable(onClick = onCloseClick)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            ControllerGlyph(
                                button = "X",
                                actionLabel = "Close",
                                tint = Color(0xFFFB7185)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Landscape quick-resume card rendered in the 4-slot Continue Playing row on Library landing.
 */
@Composable
fun ContinuePlayingCard(
    game: GameItem,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 74.dp
) {
    val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
    val theme = LocalConsoleTheme.current
    val artModel = game.heroArtUrl ?: game.screenshotUrl ?: game.boxArtUrl
    val playTimeText = formatPlayTimeCompact(game.playTimeMinutes)

    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 12.dp,
        accentColor = style.primaryAccent,
        surfaceColor = theme.glassSurface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            style.primaryAccent.copy(alpha = 0.28f),
                            theme.surfaceVariant,
                            style.secondaryAccent.copy(alpha = 0.20f)
                        )
                    )
                )
        ) {
            if (!artModel.isNullOrBlank()) {
                AsyncImage(
                    model = artModel,
                    contentDescription = game.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (game.isStorageOffline) 0.45f else 0.96f }
                )
            } else {
                ConsoleHardwareEmblem(
                    consoleId = game.consoleId,
                    primaryAccent = style.primaryAccent,
                    secondaryAccent = style.secondaryAccent,
                    strokeAlpha = if (focused) 0.55f else 0.34f,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(width = 64.dp, height = 46.dp)
                )
            }

            // Directional dark scrim keeping left/bottom title & logo crisp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.80f),
                                Color.Black.copy(alpha = 0.48f),
                                Color.Black.copy(alpha = 0.24f)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.58f)
                            )
                        )
                    )
            )

            // Top-right favorite star or offline storage pip
            if (game.isStorageOffline || game.isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(0.8.dp, LauncherColors.AccentAmber.copy(alpha = 0.72f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (game.isStorageOffline) Icons.Rounded.Storage else Icons.Rounded.Star,
                        contentDescription = if (game.isStorageOffline) "SD Offline" else "Favorite",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.66f))
                            .border(0.8.dp, style.primaryAccent.copy(alpha = 0.62f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = style.monogram,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                            color = style.primaryAccent,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = playTimeText ?: "RESUME",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }

                if (!game.clearLogoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = game.clearLogoUrl,
                        contentDescription = game.displayTitle,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .height(24.dp)
                            .widthIn(max = 136.dp)
                    )
                } else {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatPlayTimeCompact(minutes: Int): String? {
    if (minutes <= 0) return null
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

private fun formatSessionDurationCompact(elapsedMs: Long): String {
    val totalSeconds = (elapsedMs / 1_000L).coerceAtLeast(0L)
    val totalMinutes = totalSeconds / 60L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        totalMinutes > 0L -> "${totalMinutes}m"
        else -> "${seconds}s"
    }
}
