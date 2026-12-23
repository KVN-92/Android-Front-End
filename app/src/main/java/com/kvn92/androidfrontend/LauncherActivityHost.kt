package com.kvn92.androidfrontend

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kvn92.androidfrontend.core.di.AppContainer
import com.kvn92.androidfrontend.ui.screens.CompanionScreen
import com.kvn92.androidfrontend.ui.screens.PrimaryLauncherSurface

/**
 * Shared state-binding helpers used by MainActivity, CompanionActivity, and
 * CompanionPresentation fallback so Screen 1 and Screen 2 remain strictly identical.
 */
@Composable
fun BoundPrimarySurface(
    container: AppContainer,
    compact: Boolean,
    statusBanner: String?,
    modifier: Modifier = Modifier
) {
    val activeHub by container.sessionCoordinator.activeHub.collectAsStateWithLifecycle()
    val isQuickPanelOpen by container.sessionCoordinator.isQuickPanelOpen.collectAsStateWithLifecycle()
    val quickPanelFocus by container.sessionCoordinator.quickPanelFocusedIndex.collectAsStateWithLifecycle()
    val whatsNewSection by container.sessionCoordinator.whatsNewSection.collectAsStateWithLifecycle()
    val systemStatus by container.systemBridge.systemStatus.collectAsStateWithLifecycle()

    val homeState by container.homeViewModel.uiState.collectAsStateWithLifecycle()
    val libraryState by container.libraryViewModel.uiState.collectAsStateWithLifecycle()
    val appsState by container.appsViewModel.uiState.collectAsStateWithLifecycle()
    val streamingState by container.streamingViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()

    PrimaryLauncherSurface(
        activeHub = activeHub,
        systemStatus = systemStatus,
        isQuickPanelOpen = isQuickPanelOpen,
        quickPanelFocusedIndex = quickPanelFocus,
        whatsNewSection = whatsNewSection,
        statusBanner = statusBanner,
        compact = compact,
        homeUiState = homeState,
        libraryUiState = libraryState,
        appsUiState = appsState,
        streamingUiState = streamingState,
        settingsUiState = settingsState,
        onSelectHub = container.sessionCoordinator::selectHub,
        onOpenQuickPanel = container.sessionCoordinator::toggleQuickPanel,
        onDismissQuickPanel = { container.sessionCoordinator.setQuickPanelOpen(false) },
        onDismissWhatsNew = container::dismissWhatsNew,
        onOpenWifi = { container.systemBridge.openWifiPanel() },
        onOpenBluetooth = { container.systemBridge.openBluetoothSettings() },
        onBrightnessChange = container.systemBridge::setBrightnessFraction,
        onRequestBrightnessPermission = { container.systemBridge.openWriteSettingsPermission() },
        onVolumeChange = container.systemBridge::setMediaVolumeFraction,
        onOpenSystemSettings = { container.systemBridge.openSystemSettings() },
        onRecentAppClick = container.homeViewModel::focusAndActivateRecentApp,
        onRecentGameClick = container.homeViewModel::focusAndActivateGame,
        onHomeConsoleClick = container.homeViewModel::focusAndActivateConsole,
        onLibraryConsoleClick = container.libraryViewModel::onConsoleTapped,
        onLibraryGameClick = container.libraryViewModel::onGameTapped,
        onLibraryBack = container.libraryViewModel::closeSelectedConsole,
        onAppsFilterClick = container.appsViewModel::selectFilter,
        onAppsItemClick = container.appsViewModel::onAppTapped,
        onAppsRefresh = container.appsViewModel::refreshInstalledApps,
        onStreamingItemClick = container.streamingViewModel::onShortcutTapped,
        onSettingsRowClick = container.settingsViewModel::activateRow,
        onCycleEmulator = { consoleId -> container.settingsViewModel.cycleEmulatorForConsole(consoleId) },
        onDismissEmulatorDialog = container.settingsViewModel::dismissEmulatorDialog,
        onSaveSteamGridKey = container.settingsViewModel::saveSteamGridDbApiKey,
        onDismissSteamGridKeyDialog = container.settingsViewModel::dismissSteamGridKeyDialog,
        onSaveRommConfig = container.settingsViewModel::saveRommConfig,
        onDismissRommDialog = container.settingsViewModel::dismissRommDialog,
        onSaveRaConfig = container.settingsViewModel::saveRetroAchievementsConfig,
        onDismissRaDialog = container.settingsViewModel::dismissRaDialog,
        modifier = modifier
    )
}

@Composable
fun BoundCompanionSurface(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val companionState by container.companionViewModel.uiState.collectAsStateWithLifecycle()

    CompanionScreen(
        uiState = companionState,
        onSelectHub = container.companionViewModel::selectHub,
        onToggleQuickPanel = container.companionViewModel::toggleQuickPanel,
        onLaunchFocused = container.companionViewModel::launchFocused,
        onOpenWifi = container.companionViewModel::openWifiPanel,
        onOpenBluetooth = container.companionViewModel::openBluetoothSettings,
        onOpenSystemSettings = container.companionViewModel::openSystemSettings,
        modifier = modifier
    )
}
