package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.ChangelogSection
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.ui.components.QuickAndroidPanelOverlay
import com.kvn92.androidfrontend.ui.components.TopHubBar
import com.kvn92.androidfrontend.ui.components.WhatsNewDialog
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.AppsUiState
import com.kvn92.androidfrontend.viewmodel.HomeUiState
import com.kvn92.androidfrontend.viewmodel.LibraryUiState
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsUiState
import com.kvn92.androidfrontend.viewmodel.StreamingUiState

@Composable
fun PrimaryLauncherSurface(
    activeHub: LauncherHub,
    systemStatus: SystemStatusSnapshot,
    isQuickPanelOpen: Boolean,
    quickPanelFocusedIndex: Int,
    whatsNewSection: ChangelogSection?,
    statusBanner: String?,
    compact: Boolean,
    homeUiState: HomeUiState,
    libraryUiState: LibraryUiState,
    appsUiState: AppsUiState,
    streamingUiState: StreamingUiState,
    settingsUiState: SettingsUiState,
    onSelectHub: (LauncherHub) -> Unit,
    onOpenQuickPanel: () -> Unit,
    onDismissQuickPanel: () -> Unit,
    onDismissWhatsNew: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRecentAppClick: (Int) -> Unit,
    onRecentGameClick: (Int) -> Unit,
    onHomeConsoleClick: (Int) -> Unit,
    onLibraryConsoleClick: (Int) -> Unit,
    onLibraryGameClick: (Int) -> Unit,
    onLibraryBack: () -> Unit,
    onAppsFilterClick: (AppsFilter) -> Unit,
    onAppsItemClick: (Int) -> Unit,
    onAppsRefresh: () -> Unit,
    onStreamingItemClick: (Int) -> Unit,
    onSettingsRowClick: (SettingsRow) -> Unit,
    onCycleEmulator: (String) -> Unit,
    onDismissEmulatorDialog: () -> Unit,
    onSaveSteamGridKey: (String) -> Unit,
    onDismissSteamGridKeyDialog: () -> Unit,
    onSaveRommConfig: (String, String) -> Unit,
    onDismissRommDialog: () -> Unit,
    onSaveRaConfig: (String, String) -> Unit,
    onDismissRaDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherColors.Background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopHubBar(
                activeHub = activeHub,
                systemStatus = systemStatus,
                compact = compact,
                onSelectHub = onSelectHub,
                onOpenQuickPanel = onOpenQuickPanel
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (activeHub) {
                    LauncherHub.HOME -> HomeScreen(
                        uiState = homeUiState,
                        onRecentAppClick = onRecentAppClick,
                        onRecentGameClick = onRecentGameClick,
                        onConsoleClick = onHomeConsoleClick
                    )
                    LauncherHub.LIBRARY -> LibraryScreen(
                        uiState = libraryUiState,
                        onConsoleClick = onLibraryConsoleClick,
                        onGameClick = onLibraryGameClick,
                        onBackToConsoles = onLibraryBack
                    )
                    LauncherHub.APPS -> AppsScreen(
                        uiState = appsUiState,
                        onSelectFilter = onAppsFilterClick,
                        onAppClick = onAppsItemClick,
                        onRefresh = onAppsRefresh
                    )
                    LauncherHub.STREAMING -> StreamingScreen(
                        uiState = streamingUiState,
                        onShortcutClick = onStreamingItemClick
                    )
                    LauncherHub.SETTINGS -> SettingsScreen(
                        uiState = settingsUiState,
                        onActivateRow = onSettingsRowClick,
                        onCycleEmulator = onCycleEmulator,
                        onDismissEmulatorDialog = onDismissEmulatorDialog,
                        onSaveSteamGridKey = onSaveSteamGridKey,
                        onDismissSteamGridKeyDialog = onDismissSteamGridKeyDialog,
                        onSaveRommConfig = onSaveRommConfig,
                        onDismissRommDialog = onDismissRommDialog,
                        onSaveRaConfig = onSaveRaConfig,
                        onDismissRaDialog = onDismissRaDialog
                    )
                }

                if (!statusBanner.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(LauncherColors.SurfaceHighlight)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = statusBanner,
                            style = MaterialTheme.typography.labelMedium,
                            color = LauncherColors.AccentAmber
                        )
                    }
                }
            }
        }

        if (isQuickPanelOpen) {
            QuickAndroidPanelOverlay(
                systemStatus = systemStatus,
                focusedIndex = quickPanelFocusedIndex,
                onDismiss = onDismissQuickPanel,
                onOpenWifi = onOpenWifi,
                onOpenBluetooth = onOpenBluetooth,
                onBrightnessChange = onBrightnessChange,
                onRequestBrightnessPermission = onRequestBrightnessPermission,
                onVolumeChange = onVolumeChange,
                onOpenSystemSettings = onOpenSystemSettings
            )
        }

        if (whatsNewSection != null) {
            WhatsNewDialog(
                section = whatsNewSection,
                onDismiss = onDismissWhatsNew
            )
        }
    }
}
