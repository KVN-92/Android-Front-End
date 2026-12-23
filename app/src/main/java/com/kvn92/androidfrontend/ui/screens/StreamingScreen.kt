package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.components.StreamShortcutCard
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.StreamingUiState

@Composable
fun StreamingScreen(
    uiState: StreamingUiState,
    onShortcutClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Streaming", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "Installed remote play apps launch directly. Uninstalled slots stay ready for Pass 2 host profiles.",
            style = MaterialTheme.typography.bodyMedium,
            color = LauncherColors.TextSecondary
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(uiState.columns.coerceAtLeast(1)),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(uiState.shortcuts) { index, shortcut ->
                StreamShortcutCard(
                    shortcut = shortcut,
                    focused = index == uiState.focusedIndex,
                    onClick = { onShortcutClick(index) }
                )
            }
        }
    }
}
