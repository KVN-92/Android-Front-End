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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.ui.components.AppActionMenuDialog
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.AppsUiState

@Composable
fun AppsScreen(
    uiState: AppsUiState,
    onSelectFilter: (AppsFilter) -> Unit,
    onAppClick: (Int) -> Unit,
    onRefresh: () -> Unit,
    onAppLaunchFromMenu: (InstalledAppInfo) -> Unit = {},
    onTogglePinToHome: (InstalledAppInfo) -> Unit = {},
    onToggleAppInCollection: (collectionId: String, packageName: String) -> Unit = { _, _ -> },
    onDismissAppMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LauncherColors.GlassSurfaceStrong)
                    .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Apps", style = MaterialTheme.typography.titleLarge)
                    ControllerGlyph(button = "L2", tint = accent)
                    AppsFilter.entries.forEach { filter ->
                        val selected = filter == uiState.activeFilter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) accent.copy(alpha = 0.22f) else LauncherColors.Surface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accent.copy(alpha = 0.85f) else LauncherColors.GlassBorder,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { onSelectFilter(filter) }
                                .padding(horizontal = 11.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                            )
                        }
                    }
                    ControllerGlyph(button = "R2", tint = accent)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!uiState.isLoading) {
                        Text(
                            text = "${uiState.filteredApps.size} installed",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    ControllerGlyph(button = "X", actionLabel = "Options", tint = accent)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(LauncherColors.SurfaceVariant)
                            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                            .clickable(onClick = onRefresh)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControllerGlyph(button = "Y", actionLabel = "Refresh", tint = accent)
                    }
                }
            }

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
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(uiState.columns.coerceAtLeast(1)),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(uiState.filteredApps) { index, app ->
                            AppShortcutCard(
                                appInfo = app,
                                focused = index == uiState.focusedIndex,
                                onClick = { onAppClick(index) }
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
