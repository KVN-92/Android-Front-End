package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.components.ArcDsBootRevealOverlay
import com.kvn92.androidfrontend.ui.components.AtmosphericBackdrop
import com.kvn92.androidfrontend.ui.components.CompanionAppDrawerSurface
import com.kvn92.androidfrontend.ui.components.ConsoleDetailsTransitionLogic
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.CompanionUiState
import kotlinx.coroutines.delay

/**
 * Touch-only actions for the Screen 2 Dedicated App Drawer (SELECT in Dual Screen mode).
 * Screen 2 remains strictly touch-only while Screen 1 retains full gamepad focus.
 */
data class CompanionAppDrawerActions(
    val onDismiss: () -> Unit = {},
    val onToggleInlineSearch: () -> Unit = {},
    val onInlineSearchQueryChange: (String) -> Unit = {},
    val onAppClick: (Int) -> Unit = {},
    val onAppLongPress: (Int) -> Unit = {},
    val onSelectCategory: (AppsFilter, Boolean) -> Unit = { _, _ -> },
    val onSelectAlphabetBucket: (Char) -> Unit = {},
    val onRefreshClick: () -> Unit = {}
)

/**
 * Screen 2 (Bottom / Companion display) root orchestrator:
 * - Matching hub color theme with blank top-left and quiet top-right vitals (Wi-Fi, BT, Battery, Clock).
 * - STEP_ASIDE: steps aside cleanly for dual-screen emulators (DS/3DS/Wii U) or Screen 2 Android apps.
 * - SLEEP_CURTAIN: pure black OLED curtain (tap anywhere to wake; gentle glow pulse on Countdown 00:00).
 * - ACTIVE_GAME_COMPANION: switchable Achievements, Clock & Timer (Stopwatch + 15/30/60m Countdown + Shizuku close), and Sleep.
 * - APP_DRAWER: dedicated touch-only App Drawer triggered via SELECT while browsing hubs.
 * - BROWSING_HUB: locked two-screen hub expansions sliding in lockstep with Top Screen.
 */
@Composable
fun CompanionScreen(
    uiState: CompanionUiState,
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.OFF,
    browsingContext: CompanionBrowsingContext = CompanionBrowsingContext(),
    browsingActions: CompanionBrowsingActions = CompanionBrowsingActions(),
    activeGameActions: CompanionActiveGameActions = CompanionActiveGameActions(),
    appDrawerActions: CompanionAppDrawerActions = CompanionAppDrawerActions(),
    isBootRevealVisible: Boolean = false,
    onBootRevealFinished: () -> Unit = {},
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
    val isBrowsingConsoleDeck = uiState.surfaceMode == CompanionSurfaceMode.BROWSING_HUB && (
        (uiState.activeHub == LauncherHub.LIBRARY && !browsingContext.libraryState.isInDetailView) ||
            (uiState.activeHub == LauncherHub.ROMM && !browsingContext.rommState.isInDetailView)
        )
    // Sync backdrop console accent with the same adaptive settle cadence used by ConsoleDetailsCard
    // so rapid console scrolling never thrashes Screen 2's ambient mist colors.
    var settledConsoleId by remember { mutableStateOf(focusedConsoleId) }
    var lastConsoleChangeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(focusedConsoleId, isBrowsingConsoleDeck, uiState.reduceMotion) {
        if (focusedConsoleId == settledConsoleId) return@LaunchedEffect
        val now = SystemClock.uptimeMillis()
        val elapsed = if (lastConsoleChangeMs > 0L) now - lastConsoleChangeMs else Long.MAX_VALUE
        lastConsoleChangeMs = now
        if (isBrowsingConsoleDeck &&
            !uiState.reduceMotion &&
            ConsoleDetailsTransitionLogic.shouldDebounceTransition(elapsed)
        ) {
            delay(ConsoleDetailsTransitionLogic.SETTLE_DEBOUNCE_MS)
        }
        settledConsoleId = focusedConsoleId
    }
    val platformStyle = settledConsoleId?.let(ConsolePlatformPalette::forConsoleId)
        ?: ConsolePlatformPalette.forHub(uiState.activeHub)
    val accent = platformStyle.primaryAccent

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
        AtmosphericBackdrop(
            artUrl = companionGameArtUrl,
            platformStyle = platformStyle,
            wallpaperUrl = null,
            animatedBackground = animatedBackground,
            pauseAnimation = uiState.reduceMotion || uiState.surfaceMode == CompanionSurfaceMode.APP_DRAWER,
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
            CompanionSurfaceMode.APP_DRAWER -> {
                CompanionAppDrawerSurface(
                    uiState = browsingContext.appsState,
                    onDismiss = appDrawerActions.onDismiss,
                    onToggleInlineSearch = appDrawerActions.onToggleInlineSearch,
                    onInlineSearchQueryChange = appDrawerActions.onInlineSearchQueryChange,
                    onAppClick = appDrawerActions.onAppClick,
                    onAppLongPress = appDrawerActions.onAppLongPress,
                    onSelectCategory = appDrawerActions.onSelectCategory,
                    onSelectAlphabetBucket = appDrawerActions.onSelectAlphabetBucket,
                    onRefreshClick = appDrawerActions.onRefreshClick,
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

        // Quiet top-right vitals bar (hidden while App Drawer uses its own header controls)
        if (uiState.surfaceMode != CompanionSurfaceMode.APP_DRAWER) {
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

        // Coordinated Dual-Screen ArcDS cold-boot reveal (lower pane on Screen 2)
        if (isBootRevealVisible) {
            ArcDsBootRevealOverlay(
                isPrimaryDisplay = false,
                isDualScreenActive = true,
                versionLabel = com.kvn92.androidfrontend.BuildConfig.VERSION_NAME,
                reduceMotion = browsingContext.settingsState.preferences.reduceMotion,
                onFinished = onBootRevealFinished
            )
        }
    }
}
