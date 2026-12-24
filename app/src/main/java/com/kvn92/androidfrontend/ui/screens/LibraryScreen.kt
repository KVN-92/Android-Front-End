package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.components.ConsoleFolderCard
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.ControllerLegendBar
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.LibraryUiState

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onConsoleClick: (Int) -> Unit,
    onGameClick: (Int) -> Unit,
    onBackToConsoles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedConsole = uiState.selectedConsole
    val activeStyle = if (selectedConsole != null) {
        ConsolePlatformPalette.forConsoleId(selectedConsole.id)
    } else {
        val focusedConsole = uiState.consoles.getOrNull(uiState.focusedIndex)
        ConsolePlatformPalette.forConsoleId(focusedConsole?.id)
    }

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedConsole == null) {
                val focusedConsole = uiState.consoles.getOrNull(uiState.focusedIndex)
                val statusLabel = when {
                    uiState.hasScannedLibrary -> "${uiState.consoles.size} SYSTEMS"
                    uiState.romRootFolderUri != null -> "SAF READY"
                    else -> "PREVIEW SLOTS"
                }

                // Compact spotlight strip for focused console deck
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    LauncherColors.GlassSurfaceStrong,
                                    activeStyle.primaryAccent.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Console Library", style = MaterialTheme.typography.titleLarge)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(activeStyle.primaryAccent.copy(alpha = 0.18f))
                                    .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = activeStyle.primaryAccent
                                )
                            }
                        }
                        if (focusedConsole != null) {
                            Text(
                                text = "${focusedConsole.name} • ${focusedConsole.manufacturer} • ${activeStyle.eraLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.consoles.isNotEmpty()) {
                            Text(
                                text = "${uiState.focusedIndex + 1} / ${uiState.consoles.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = activeStyle.primaryAccent
                            )
                        }
                        ControllerGlyph(button = "A", actionLabel = "Open Deck", tint = activeStyle.primaryAccent)
                    }
                }

                if (uiState.consoles.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No console folders yet. Select a ROM folder or sync RomM in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(uiState.columns.coerceAtLeast(1)),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(uiState.consoles) { index, console ->
                            ConsoleFolderCard(
                                console = console,
                                focused = index == uiState.focusedIndex,
                                onClick = { onConsoleClick(index) }
                            )
                        }
                    }
                }
            } else {
                // Sculpted platform header bar inside selected console
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    activeStyle.primaryAccent.copy(alpha = 0.22f),
                                    LauncherColors.GlassSurfaceStrong
                                )
                            )
                        )
                        .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(LauncherColors.SurfaceVariant.copy(alpha = 0.85f))
                                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                                .clickable(onClick = onBackToConsoles)
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = activeStyle.primaryAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            ControllerGlyph(button = "B", actionLabel = "Decks", tint = activeStyle.primaryAccent)
                        }

                        Column {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedConsole.shortName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = activeStyle.primaryAccent
                                )
                                Text(
                                    text = selectedConsole.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${selectedConsole.manufacturer} • ${activeStyle.eraLabel} • ${uiState.gamesInConsole.size} games",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextSecondary
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.gamesInConsole.isNotEmpty()) {
                            Text(
                                text = "${uiState.focusedIndex + 1} / ${uiState.gamesInConsole.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = activeStyle.primaryAccent
                            )
                        }
                        ControllerLegendBar(
                            items = listOf(
                                "A" to "Launch",
                                "Y" to "Fav",
                                "X" to "Art"
                            )
                        )
                    }
                }

                if (uiState.gamesInConsole.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No games found in this console folder yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(uiState.columns.coerceAtLeast(1)),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(uiState.gamesInConsole) { index, game ->
                            GameBoxArtCard(
                                game = game,
                                focused = index == uiState.focusedIndex,
                                onClick = { onGameClick(index) }
                            )
                        }
                    }
                }
            }
        }
    }
}
