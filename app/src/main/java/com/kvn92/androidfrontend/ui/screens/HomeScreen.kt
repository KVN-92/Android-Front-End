package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ConsoleFolderCard
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.HomeUiState

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRecentAppClick: (Int) -> Unit,
    onRecentGameClick: (Int) -> Unit,
    onConsoleClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Continue Playing",
                style = MaterialTheme.typography.titleLarge
            )

            if (uiState.recentApps.isEmpty() && uiState.recentGames.isEmpty()) {
                Text(
                    text = "Launch any app from the Apps hub to pin it here, or enable Pass 1 preview cards in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 12.dp)
                ) {
                    itemsIndexed(uiState.recentApps) { index, app ->
                        AppShortcutCard(
                            appInfo = app,
                            focused = uiState.focusedRow == 0 && uiState.focusedCol == index,
                            onClick = { onRecentAppClick(index) },
                            modifier = Modifier.width(126.dp)
                        )
                    }
                    itemsIndexed(uiState.recentGames) { index, game ->
                        val colIndex = uiState.recentApps.size + index
                        GameBoxArtCard(
                            game = game,
                            focused = uiState.focusedRow == 0 && uiState.focusedCol == colIndex,
                            onClick = { onRecentGameClick(index) },
                            modifier = Modifier.width(138.dp)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Console Highlights",
                style = MaterialTheme.typography.titleLarge
            )

            if (uiState.highlightedConsoles.isEmpty()) {
                Text(
                    text = "Console folders appear here once connected in Pass 2 or when preview cards are turned on.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 12.dp)
                ) {
                    itemsIndexed(uiState.highlightedConsoles) { index, console ->
                        ConsoleFolderCard(
                            console = console,
                            focused = uiState.focusedRow == 1 && uiState.focusedCol == index,
                            onClick = { onConsoleClick(index) },
                            modifier = Modifier.width(220.dp)
                        )
                    }
                }
            }
        }
    }
}
