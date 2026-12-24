package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.ChangelogSection
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.ui.audio.ConsoleUiSoundPlayer
import com.kvn92.androidfrontend.ui.components.AtmosphericBackdrop
import com.kvn92.androidfrontend.ui.components.QuickAndroidPanelOverlay
import com.kvn92.androidfrontend.ui.components.TopHubBar
import com.kvn92.androidfrontend.ui.components.WhatsNewDialog
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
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
    val (activeArtUrl, activeStyle) = resolveActiveAtmosphere(
        activeHub = activeHub,
        homeUiState = homeUiState,
        libraryUiState = libraryUiState,
        streamingUiState = streamingUiState
    )

    // Pass 3 procedural tactile UI audio player (auto-muted when device media volume is 0).
    val soundPlayer = remember { ConsoleUiSoundPlayer() }
    soundPlayer.enabled = systemStatus.mediaVolumeStep > 0
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    var previousHubOrdinal by remember { mutableIntStateOf(activeHub.ordinal) }
    var previousQuickPanelOpen by remember { mutableStateOf(isQuickPanelOpen) }
    var previousWhatsNewOpen by remember { mutableStateOf(whatsNewSection != null) }
    var previousLibraryConsoleId by remember { mutableStateOf(libraryUiState.selectedConsole?.id) }

    val focusKey = when {
        isQuickPanelOpen -> "qp:$quickPanelFocusedIndex"
        activeHub == LauncherHub.HOME -> "home:${homeUiState.focusedRow}:${homeUiState.focusedCol}"
        activeHub == LauncherHub.LIBRARY -> "lib:${libraryUiState.selectedConsole?.id}:${libraryUiState.focusedIndex}"
        activeHub == LauncherHub.APPS -> "apps:${appsUiState.activeFilter}:${appsUiState.focusedIndex}"
        activeHub == LauncherHub.STREAMING -> "str:${streamingUiState.focusedIndex}"
        activeHub == LauncherHub.SETTINGS -> "set:${settingsUiState.focusedIndex}:${settingsUiState.emulatorDialogFocusedIndex}"
        else -> ""
    }
    var previousFocusKey by remember { mutableStateOf(focusKey) }

    LaunchedEffect(activeHub) {
        if (activeHub.ordinal != previousHubOrdinal) {
            soundPlayer.playSwoosh(rising = activeHub.ordinal > previousHubOrdinal)
            previousHubOrdinal = activeHub.ordinal
        }
    }
    LaunchedEffect(isQuickPanelOpen) {
        if (isQuickPanelOpen != previousQuickPanelOpen) {
            soundPlayer.playSwoosh(rising = isQuickPanelOpen)
            previousQuickPanelOpen = isQuickPanelOpen
        }
    }
    LaunchedEffect(whatsNewSection != null) {
        val open = whatsNewSection != null
        if (open != previousWhatsNewOpen) {
            if (open) soundPlayer.playConfirm() else soundPlayer.playBack()
            previousWhatsNewOpen = open
        }
    }
    LaunchedEffect(libraryUiState.selectedConsole?.id) {
        val currentId = libraryUiState.selectedConsole?.id
        if (currentId != previousLibraryConsoleId) {
            if (currentId != null) soundPlayer.playConfirm() else soundPlayer.playBack()
            previousLibraryConsoleId = currentId
        }
    }
    LaunchedEffect(focusKey) {
        if (focusKey != previousFocusKey) {
            val sameSurface = focusKey.substringBefore(':') == previousFocusKey.substringBefore(':')
            if (sameSurface) {
                soundPlayer.playTick()
            }
            previousFocusKey = focusKey
        }
    }

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        Box(modifier = modifier.fillMaxSize()) {
            AtmosphericBackdrop(
                artUrl = activeArtUrl,
                platformStyle = activeStyle
            )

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
                    AnimatedContent(
                        targetState = activeHub,
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val slideOffset = { fullWidth: Int ->
                                if (forward) fullWidth / 12 else -fullWidth / 12
                            }
                            (fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(170, easing = FastOutSlowInEasing), slideOffset))
                                .togetherWith(
                                    fadeOut(tween(120)) +
                                        slideOutHorizontally(tween(120)) { fullWidth ->
                                            if (forward) -fullWidth / 16 else fullWidth / 16
                                        }
                                )
                        },
                        label = "hubBladeTransition"
                    ) { hub ->
                        when (hub) {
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
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !statusBanner.isNullOrBlank(),
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(LauncherColors.GlassSurfaceStrong)
                                .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = statusBanner.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = LauncherColors.TextPrimary
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isQuickPanelOpen,
                enter = fadeIn(tween(160)) + slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 2 },
                exit = fadeOut(tween(140)) + slideOutHorizontally(tween(160)) { it / 2 }
            ) {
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

            AnimatedVisibility(
                visible = whatsNewSection != null,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(140))
            ) {
                whatsNewSection?.let { section ->
                    WhatsNewDialog(
                        section = section,
                        onDismiss = onDismissWhatsNew
                    )
                }
            }
        }
    }
}

private fun resolveActiveAtmosphere(
    activeHub: LauncherHub,
    homeUiState: HomeUiState,
    libraryUiState: LibraryUiState,
    streamingUiState: StreamingUiState
): Pair<String?, PlatformVisualStyle> = when (activeHub) {
    LauncherHub.HOME -> {
        if (homeUiState.focusedRow == 0) {
            val appsSize = homeUiState.recentApps.size
            if (homeUiState.focusedCol < appsSize) {
                null to ConsolePlatformPalette.forHub(LauncherHub.APPS)
            } else {
                val game = homeUiState.recentGames.getOrNull(homeUiState.focusedCol - appsSize)
                (game?.heroArtUrl ?: game?.boxArtUrl) to ConsolePlatformPalette.forConsoleId(game?.consoleId)
            }
        } else {
            val console = homeUiState.highlightedConsoles.getOrNull(homeUiState.focusedCol)
            (console?.photoUrl ?: console?.logoUrl) to ConsolePlatformPalette.forConsoleId(console?.id)
        }
    }
    LauncherHub.LIBRARY -> {
        val selected = libraryUiState.selectedConsole
        if (selected != null) {
            val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
            val art = game?.heroArtUrl ?: game?.boxArtUrl ?: selected.photoUrl
            art to ConsolePlatformPalette.forConsoleId(selected.id)
        } else {
            val console = libraryUiState.consoles.getOrNull(libraryUiState.focusedIndex)
            (console?.photoUrl ?: console?.logoUrl) to ConsolePlatformPalette.forConsoleId(console?.id)
        }
    }
    LauncherHub.APPS -> null to ConsolePlatformPalette.forHub(LauncherHub.APPS)
    LauncherHub.STREAMING -> {
        val shortcut = streamingUiState.shortcuts.getOrNull(streamingUiState.focusedIndex)
        val style = if (shortcut != null) {
            ConsolePlatformPalette.forStreamProvider(shortcut.id)
        } else {
            ConsolePlatformPalette.forHub(LauncherHub.STREAMING)
        }
        null to style
    }
    LauncherHub.SETTINGS -> null to ConsolePlatformPalette.forHub(LauncherHub.SETTINGS)
}
