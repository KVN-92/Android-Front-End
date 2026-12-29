package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle
import com.kvn92.androidfrontend.data.model.CompanionSurfaceMode
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.components.AtmosphericBackdrop
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.QuickSettingsBladeContent
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.CompanionUiState

data class CompanionQuickSettingsState(
    val leftBladeTab: LeftBladeTab = LeftBladeTab.PAGES,
    val quickFocusedIndex: Int = 0,
    val appsFilter: AppsFilter = AppsFilter.ALL,
    val hapticsEnabled: Boolean = true,
    val menuSoundsEnabled: Boolean = true
)

data class CompanionQuickSettingsActions(
    val onFocusPagesOnTop: () -> Unit = {},
    val onOpenWifi: () -> Unit = {},
    val onOpenBluetooth: () -> Unit = {},
    val onToggleMute: () -> Unit = {},
    val onToggleAutoBrightness: () -> Unit = {},
    val onToggleHaptics: () -> Unit = {},
    val onToggleMenuSounds: () -> Unit = {},
    val onOpenSearch: () -> Unit = {},
    val onBrightnessChange: (Float) -> Unit = {},
    val onRequestBrightnessPermission: () -> Unit = {},
    val onVolumeChange: (Float) -> Unit = {},
    val onOpenSystemSettings: () -> Unit = {},
    val onToggleAppsFilter: () -> Unit = {}
)

/**
 * Screen 2 (Bottom / Companion display) root orchestrator:
 * - Matching hub color theme with blank top-left and quiet top-right vitals (Wi-Fi, BT, Battery, Clock).
 * - STEP_ASIDE: steps aside cleanly for dual-screen emulators (DS/3DS/Wii U) or Screen 2 Android apps.
 * - SLEEP_CURTAIN: pure black OLED curtain (tap anywhere to wake; gentle glow pulse on Countdown 00:00).
 * - ACTIVE_GAME_COMPANION: switchable Achievements, Clock & Timer (Stopwatch + 15/30/60m Countdown + Shizuku close), and Sleep.
 * - QUICK_SETTINGS_SPLIT: full-width expanded Quick Settings when Left Blade is open on Top.
 * - BROWSING_HUB: locked two-screen hub expansions sliding in lockstep with Top Screen.
 */
@Composable
fun CompanionScreen(
    uiState: CompanionUiState,
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.OFF,
    browsingContext: CompanionBrowsingContext = CompanionBrowsingContext(),
    browsingActions: CompanionBrowsingActions = CompanionBrowsingActions(),
    activeGameActions: CompanionActiveGameActions = CompanionActiveGameActions(),
    quickSettingsState: CompanionQuickSettingsState = CompanionQuickSettingsState(),
    quickSettingsActions: CompanionQuickSettingsActions = CompanionQuickSettingsActions(),
    onWakeCompanion: () -> Unit = {},
    onSleepCompanion: () -> Unit = {},
    onCloseRunningEmulator: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val status = uiState.systemStatus
    val focusedConsoleId = when (uiState.activeHub) {
        LauncherHub.LIBRARY -> {
            val lib = browsingContext.libraryState
            if (lib.isInDetailView) {
                lib.selectedConsole?.id
                    ?: lib.gamesInConsole.getOrNull(lib.focusedIndex)?.consoleId
            } else {
                (lib.deckItems.getOrNull(lib.focusedIndex) as? LibraryDeckItem.ConsoleDeck)?.console?.id
            }
        }
        LauncherHub.ROMM -> {
            val romm = browsingContext.rommState
            if (romm.isInDetailView) {
                romm.selectedConsole?.id
                    ?: romm.cloudGames.getOrNull(romm.focusedIndex)?.consoleId
            } else {
                (romm.deckItems.getOrNull(romm.deckFocusedIndex) as? LibraryDeckItem.ConsoleDeck)?.console?.id
            }
        }
        else -> null
    }
    val platformStyle = focusedConsoleId?.let(ConsolePlatformPalette::forConsoleId)
        ?: ConsolePlatformPalette.forHub(uiState.activeHub)
    val accent = platformStyle.primaryAccent

    // When Screen 2 is presenting a game detail preview with background art, pass that art
    // to AtmosphericBackdrop so the animated background automatically yields beneath it.
    val companionGameArtUrl = when {
        uiState.surfaceMode != CompanionSurfaceMode.BROWSING_HUB -> null
        uiState.activeHub == LauncherHub.LIBRARY && browsingContext.libraryState.isInDetailView -> {
            val g = browsingContext.libraryState.gamesInConsole.getOrNull(browsingContext.libraryState.focusedIndex)
            g?.heroArtUrl?.takeIf { it.isNotBlank() } ?: g?.boxArtUrl?.takeIf { it.isNotBlank() }
        }
        uiState.activeHub == LauncherHub.ROMM && browsingContext.rommState.isInDetailView -> {
            val g = browsingContext.rommState.cloudGames.getOrNull(browsingContext.rommState.focusedIndex)
            g?.heroArtUrl?.takeIf { it.isNotBlank() } ?: g?.boxArtUrl?.takeIf { it.isNotBlank() }
        }
        else -> null
    }

    when (uiState.surfaceMode) {
        CompanionSurfaceMode.STEP_ASIDE -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("companion_step_aside_canvas")
            )
            return
        }
        CompanionSurfaceMode.SLEEP_CURTAIN -> {
            CompanionSleepCurtain(
                alarmPulseActive = uiState.countdownAlarmPulseActive,
                onWake = onWakeCompanion,
                modifier = modifier
            )
            return
        }
        else -> Unit
    }

    val batteryColor = when {
        status.isCharging -> LauncherColors.StatusGreen
        status.batteryPercent <= 15 -> LauncherColors.StatusRed
        status.batteryPercent <= 30 -> LauncherColors.AccentAmber
        else -> LauncherColors.TextPrimary.copy(alpha = 0.85f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("companion_root_canvas")
    ) {
        // Mirror the calm single-hue Soft Obsidian Mist (or user-chosen backdrop) smoothly onto Screen 2,
        // automatically yielding beneath background game art whenever a game preview is active.
        AtmosphericBackdrop(
            artUrl = companionGameArtUrl,
            platformStyle = platformStyle,
            wallpaperUrl = null,
            animatedBackground = animatedBackground,
            pauseAnimation = uiState.reduceMotion || uiState.surfaceMode == CompanionSurfaceMode.QUICK_SETTINGS_SPLIT,
            modifier = Modifier.fillMaxSize()
        )

        when (uiState.surfaceMode) {
            CompanionSurfaceMode.ACTIVE_GAME_COMPANION -> {
                CompanionActiveGameSurface(
                    uiState = uiState,
                    accent = accent,
                    actions = activeGameActions.copy(
                        onCloseRunningEmulator = onCloseRunningEmulator,
                        onSleepCompanion = onSleepCompanion
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            }
            CompanionSurfaceMode.QUICK_SETTINGS_SPLIT -> {
                CompanionQuickSettingsSplitPane(
                    uiState = uiState,
                    quickState = quickSettingsState,
                    actions = quickSettingsActions,
                    modifier = Modifier.fillMaxSize()
                )
            }
            CompanionSurfaceMode.BROWSING_HUB,
            CompanionSurfaceMode.SLEEP_CURTAIN,
            CompanionSurfaceMode.STEP_ASIDE -> {
                CompanionBrowsingSurface(
                    activeHub = uiState.activeHub,
                    context = browsingContext.copy(
                        recentGamesByConsoleId = uiState.recentGamesByConsoleId,
                        focusedPreview = uiState.focusedPreview
                    ),
                    actions = browsingActions,
                    reduceMotion = uiState.reduceMotion,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Quiet top-right vitals bar (top-left intentionally kept blank so theme communicates locked pages)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("companion_minimal_vitals_bar"),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = "Wi-Fi",
                    tint = if (status.isWifiConnected) accent else LauncherColors.TextMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(15.dp)
                )
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (status.isBluetoothEnabled) LauncherColors.FocusCyan else LauncherColors.TextMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(15.dp)
                    )
                    if (status.isBluetoothEnabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(LauncherColors.StatusGreen)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (status.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery",
                        tint = batteryColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${status.batteryPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = batteryColor,
                        maxLines = 1
                    )
                }
                Text(
                    text = status.clockText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CompanionQuickSettingsSplitPane(
    uiState: CompanionUiState,
    quickState: CompanionQuickSettingsState,
    actions: CompanionQuickSettingsActions,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val isFocusedHere = quickState.leftBladeTab == LeftBladeTab.QUICK_SETTINGS
    val borderColor = if (isFocusedHere) LauncherColors.FocusCyan else theme.glassBorder

    Column(
        modifier = modifier
            .padding(start = 18.dp, end = 18.dp, top = 38.dp, bottom = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(theme.glassSurfaceStrong.copy(alpha = 0.84f))
            .border(width = if (isFocusedHere) 1.6.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("companion_quick_settings_split_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QUICK SETTINGS",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                ),
                color = if (isFocusedHere) LauncherColors.FocusCyan else LauncherColors.TextPrimary
            )
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(ConsolePlateShapes.Chip)
                    .background(
                        if (isFocusedHere) LauncherColors.FocusCyan.copy(alpha = 0.20f)
                        else theme.glassSurface
                    )
                    .border(
                        1.dp,
                        if (isFocusedHere) LauncherColors.FocusCyan.copy(alpha = 0.75f) else theme.glassBorder,
                        ConsolePlateShapes.Chip
                    )
                    .consoleClickable(onClick = actions.onFocusPagesOnTop)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("companion_quick_return_top_button"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = if (isFocusedHere) "LT" else "RT", tint = LauncherColors.FocusCyan, scale = 0.82f)
                Text(
                    text = if (isFocusedHere) "Back to Pages on Top" else "Press RT to Control Here",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isFocusedHere) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                    maxLines = 1
                )
            }
        }

        QuickSettingsBladeContent(
            activeHub = uiState.activeHub,
            appsFilter = quickState.appsFilter,
            systemStatus = uiState.systemStatus,
            focusedIndex = if (isFocusedHere) quickState.quickFocusedIndex else -1,
            hapticsEnabled = quickState.hapticsEnabled,
            menuSoundsEnabled = quickState.menuSoundsEnabled,
            swapDisplays = false,
            hasDualScreen = true,
            onOpenWifi = actions.onOpenWifi,
            onOpenBluetooth = actions.onOpenBluetooth,
            onToggleMute = actions.onToggleMute,
            onToggleAutoBrightness = actions.onToggleAutoBrightness,
            onToggleHaptics = actions.onToggleHaptics,
            onToggleMenuSounds = actions.onToggleMenuSounds,
            onToggleSwapScreens = {},
            onOpenSearch = actions.onOpenSearch,
            onBrightnessChange = actions.onBrightnessChange,
            onRequestBrightnessPermission = actions.onRequestBrightnessPermission,
            onVolumeChange = actions.onVolumeChange,
            onOpenSystemSettings = actions.onOpenSystemSettings,
            onToggleAppsFilter = actions.onToggleAppsFilter,
            modifier = Modifier.weight(1f)
        )
    }
}
