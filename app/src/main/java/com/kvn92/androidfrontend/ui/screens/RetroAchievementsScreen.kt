package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.RetroAchievementsUiState

@Composable
fun RetroAchievementsScreen(
    uiState: RetroAchievementsUiState,
    onRefreshClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    val feed = uiState.profileFeed
    KeepListItemVisible(state = listState, focusedIndex = uiState.focusedIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StylizedPageTitle(
            title = "RetroAchievements",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.isConfigured) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent.copy(alpha = 0.20f))
                                .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                .clickable(onClick = onRefreshClick)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isRefreshing) {
                                CircularProgressIndicator(
                                    color = accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, null, tint = accent, modifier = Modifier.size(14.dp))
                            }
                            Text(
                                text = if (uiState.isRefreshing) "Refreshing..." else "Refresh",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextPrimary
                            )
                        }
                        ControllerGlyph(button = "Y", actionLabel = "Refresh", tint = accent)
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent, RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Settings, null, tint = accent, modifier = Modifier.size(14.dp))
                            Text("Sign In", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                        }
                    }
                }
            }
        )

        if (!uiState.isConfigured) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Connect your RetroAchievements username and Web API key in Settings to track points, rank, and trophies.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else if (feed == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.errorMessage ?: "Press Refresh (or Y) to load your RetroAchievements profile.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (uiState.errorMessage != null) LauncherColors.AccentAmber else LauncherColors.TextMuted
                )
            }
        } else {
            // Profile Summary Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LauncherColors.GlassSurfaceStrong)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(feed.username, style = MaterialTheme.typography.titleMedium)
                            if (feed.isFromCache) {
                                Text(
                                    text = "Offline cache",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.AccentAmber
                                )
                            }
                        }
                        if (feed.motto.isNotBlank()) {
                            Text(
                                text = feed.motto,
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${feed.totalPoints}", style = MaterialTheme.typography.titleMedium, color = accent)
                        Text("POINTS", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextMuted)
                    }
                    feed.rank?.let { rank ->
                        Column(horizontalAlignment = Alignment.End) {
                            Text("#$rank", style = MaterialTheme.typography.titleMedium, color = LauncherColors.TextPrimary)
                            Text("RANK", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextMuted)
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (feed.recentGames.isNotEmpty()) {
                    item(key = "ra_recent_games_hdr") {
                        Text(
                            text = "RECENTLY PLAYED",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                        )
                    }
                    itemsIndexed(feed.recentGames) { index, game ->
                        val frac = if (game.totalCount > 0) {
                            (game.unlockedCount.toFloat() / game.totalCount.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        FocusFrame(
                            focused = index == uiState.focusedIndex,
                            onClick = { },
                            cornerRadius = 11.dp,
                            accentColor = accent,
                            surfaceColor = LauncherColors.GlassSurface,
                            focusedScale = 1.012f
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = game.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = game.consoleName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LauncherColors.TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "${game.unlockedCount} / ${game.totalCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { frac },
                                    color = accent,
                                    trackColor = LauncherColors.SurfaceHighlight,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (feed.recentAchievements.isNotEmpty()) {
                    item(key = "ra_recent_ach_hdr") {
                        Text(
                            text = "RECENT ACHIEVEMENTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                        )
                    }
                    itemsIndexed(feed.recentAchievements) { _, ach ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(LauncherColors.GlassSurface)
                                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = ach.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ach.gameTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "+${ach.points} pts",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ach.isHardcore) LauncherColors.AccentAmber else accent
                            )
                        }
                    }
                }
            }
        }
    }
}
