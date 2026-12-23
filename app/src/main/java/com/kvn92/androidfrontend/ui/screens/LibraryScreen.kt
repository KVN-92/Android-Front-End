package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.components.ConsoleFolderCard
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.LibraryUiState

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onConsoleClick: (Int) -> Unit,
    onGameClick: (Int) -> Unit,
    onBackToConsoles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val selectedConsole = uiState.selectedConsole
        if (selectedConsole == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Console Library", style = MaterialTheme.typography.titleLarge)
                val statusLabel = when {
                    uiState.hasScannedLibrary -> "${uiState.consoles.size} Systems"
                    uiState.romRootFolderUri != null -> "SAF Folder Ready"
                    else -> "Preview Slots"
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.hasScannedLibrary || uiState.romRootFolderUri != null) {
                        LauncherColors.StatusGreen
                    } else {
                        LauncherColors.AccentAmber
                    }
                )
            }

            if (uiState.consoles.isEmpty()) {
                Text(
                    text = "No console folders yet. Select a ROM folder in Settings and tap Scan ROMs, or turn on Preview Placeholders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(uiState.columns.coerceAtLeast(1)),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(LauncherColors.SurfaceVariant)
                            .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(8.dp))
                            .clickable(onClick = onBackToConsoles)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = LauncherColors.FocusCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Consoles [B]", style = MaterialTheme.typography.labelMedium, color = LauncherColors.TextPrimary)
                    }

                    Column {
                        Text(selectedConsole.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${selectedConsole.manufacturer} • ${selectedConsole.releaseYear}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Text(
                    text = "[A] Launch • [Y] Fav • [X] Art",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(uiState.columns.coerceAtLeast(1)),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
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
