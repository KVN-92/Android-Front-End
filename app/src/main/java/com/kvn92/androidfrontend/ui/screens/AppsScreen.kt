package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.ui.components.AppActionMenuDialog
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.KeepGridItemVisible
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.AppsUiState

@Composable
fun AppsScreen(
    uiState: AppsUiState,
    onAppClick: (Int) -> Unit,
    onAppLaunchFromMenu: (InstalledAppInfo) -> Unit = {},
    onTogglePinToHome: (InstalledAppInfo) -> Unit = {},
    onToggleAppInCollection: (collectionId: String, packageName: String) -> Unit = { _, _ -> },
    onDismissAppMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val gridState = rememberLazyGridState()
    val columns = AppsGridLayoutMath.COLUMNS

    KeepGridItemVisible(
        state = gridState,
        focusedIndex = uiState.focusedIndex,
        columns = columns,
        snapFullRowsVisible = AppsGridLayoutMath.VISIBLE_ROWS
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            }
            uiState.filteredApps.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (uiState.activeFilter == AppsFilter.GAMES) {
                            "No installed apps are marked as games by Android."
                        } else {
                            "No launchable installed apps were found."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LauncherColors.TextMuted
                    )
                }
            }
            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val spacingDp = 8f
                    val innerPaddingDp = 4f
                    val metrics = AppsGridLayoutMath.computeMetrics(
                        viewportHeightDp = maxHeight.value,
                        spacingDp = spacingDp,
                        innerPaddingDp = innerPaddingDp
                    )

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        horizontalArrangement = Arrangement.spacedBy(spacingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(spacingDp.dp),
                        contentPadding = PaddingValues(innerPaddingDp.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(uiState.filteredApps) { index, app ->
                            AppShortcutCard(
                                appInfo = app,
                                focused = index == uiState.focusedIndex,
                                onClick = { onAppClick(index) },
                                tileHeight = metrics.tileHeightDp.dp,
                                cleanConsoleTile = true
                            )
                        }
                    }
                }
            }
        }

        uiState.actionMenuApp?.let { app ->
            AppActionMenuDialog(
                app = app,
                collections = uiState.collections,
                onLaunch = { onAppLaunchFromMenu(app) },
                onTogglePinToHome = { onTogglePinToHome(app) },
                onToggleInCollection = { colId -> onToggleAppInCollection(colId, app.shortcut.packageName) },
                onDismiss = onDismissAppMenu
            )
        }
    }
}
