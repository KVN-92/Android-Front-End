package com.kvn92.arcds.ui.screens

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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.BackgroundMotionMode
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.theme.ConsoleThemeCatalog
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.data.model.CompanionSurfaceMode
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LeftPagesMenuState
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.ui.components.ArcDsBootRevealOverlay
import com.kvn92.arcds.ui.components.AtmosphericBackdrop
import com.kvn92.arcds.ui.components.CompanionAppDrawerSurface
import com.kvn92.arcds.ui.components.LeftPagesNeonPalette
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.viewmodel.AppsFilter
import com.kvn92.arcds.viewmodel.CompanionUiState
import kotlinx.coroutines.delay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.zIndex
import com.kvn92.arcds.ui.components.AppDrawerBottomSwipeTrigger

/**
 * Touch-only actions for the Screen 2 Dedicated App Drawer (X button or bottom swipe-up in Dual Screen mode).
 * Screen 2 remains strictly touch-only while Screen 1 retains full gamepad focus.
 */
data class CompanionAppDrawerActions(
    val onOpen: () -> Unit = {},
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
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
    backgroundMotion: BackgroundMotionMode = BackgroundMotionMode.ANIMATED,
    leftPagesMenuState: LeftPagesMenuState = LeftPagesMenuState(),
    browsingContext: CompanionBrowsingContext = CompanionBrowsingContext(),
    browsingActions: CompanionBrowsingActions = CompanionBrowsingActions(),
    activeGameActions: CompanionActiveGameActions = CompanionActiveGameActions(),
    appDrawerActions: CompanionAppDrawerActions = CompanionAppDrawerActions(),
    isBootRevealVisible: Boolean = false,
    onBootRevealFinished: () -> Unit = {},
    onWakeCompanion: () -> Unit = {},
    onSleepCompanion: () -> Unit = {},
    onCloseRunningEmulator: () -> Unit = {},
    onboardingState: com.kvn92.arcds.data.model.OnboardingUiState = com.kvn92.arcds.data.model.OnboardingUiState(),
    modifier: Modifier = Modifier
) {
    val status = uiState.systemStatus
    if (onboardingState.isOpen && uiState.surfaceMode != CompanionSurfaceMode.STEP_ASIDE) {
        com.kvn92.arcds.ui.components.CompanionOnboardingShowcase(
            onboardingState = onboardingState,
            settingsUiState = browsingContext.settingsState,
            systemStatus = status,
            modifier = modifier
        )
        return
    }
    val isAppDrawerOpen = uiState.surfaceMode == CompanionSurfaceMode.APP_DRAWER
    val showActiveGameBase = uiState.surfaceMode == CompanionSurfaceMode.ACTIVE_GAME_COMPANION ||
        (isAppDrawerOpen && uiState.activeGameTitle != null)
    val activeTheme = LocalConsoleTheme.current

    val focusedConsoleId = if (showActiveGameBase && !uiState.activeGameConsoleId.isNullOrBlank()) {
        uiState.activeGameConsoleId
    } else {
        when (uiState.activeHub) {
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
    }
    // Live ambient color morph: when Left Pages Menu is open on Screen 1, morph Screen 2 live to hovered hub's
    // neon cyber accent; during console carousel scrolling, morph smoothly live without debounce lag.
    val platformStyle = if (leftPagesMenuState.isPresenting) {
        LeftPagesNeonPalette.platformStyleForHub(leftPagesMenuState.hoveredHub)
    } else {
        focusedConsoleId?.let(ConsolePlatformPalette::forConsoleId)
            ?: ConsolePlatformPalette.forHub(uiState.activeHub)
    }
    val rawBackdropPlatformStyle = when {
        leftPagesMenuState.isPresenting -> LeftPagesNeonPalette.platformStyleForHub(leftPagesMenuState.hoveredHub)
        animatedBackground == AnimatedBackgroundStyle.DUAL_SPOTLIGHTS ->
            ConsolePlatformPalette.spotlightStyleForConsoleOrSignature(focusedConsoleId)
        else -> platformStyle
    }
    val focusedGameBoxArtUrl = when {
        leftPagesMenuState.isPresenting -> null
        showActiveGameBase -> uiState.activeGameArtUrl?.takeIf { it.isNotBlank() }
        uiState.surfaceMode == CompanionSurfaceMode.BROWSING_HUB &&
            uiState.activeHub == LauncherHub.LIBRARY &&
            browsingContext.libraryState.isInDetailView -> {
            val g = browsingContext.libraryState.gamesInConsole.getOrNull(browsingContext.libraryState.focusedIndex)
            g?.boxArtUrl?.takeIf { it.isNotBlank() } ?: g?.heroArtUrl?.takeIf { it.isNotBlank() }
        }
        uiState.surfaceMode == CompanionSurfaceMode.BROWSING_HUB &&
            uiState.activeHub == LauncherHub.ROMM &&
            browsingContext.rommState.isInDetailView -> {
            val g = browsingContext.rommState.cloudGames.getOrNull(browsingContext.rommState.focusedIndex)
            g?.boxArtUrl?.takeIf { it.isNotBlank() } ?: g?.heroArtUrl?.takeIf { it.isNotBlank() }
        }
        else -> null
    }
    val backdropPlatformStyle = com.kvn92.arcds.ui.theme.rememberConsoleAndGameBackdropStyle(
        baseStyle = rawBackdropPlatformStyle,
        gameArtUrl = focusedGameBoxArtUrl,
        reduceMotion = uiState.reduceMotion
    )
    val accent = platformStyle.primaryAccent

    val companionGameArtUrl = when {
        uiState.surfaceMode != CompanionSurfaceMode.BROWSING_HUB -> null
        animatedBackground != AnimatedBackgroundStyle.OFF -> null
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

    val useDarkVitals = showActiveGameBase && activeTheme.isLight
    val vitalsTextColor = if (useDarkVitals) Color(0xFFF8FAFC) else LauncherColors.TextPrimary
    val batteryColor = when {
        status.isCharging -> LauncherColors.StatusGreen
        status.batteryPercent <= 15 -> LauncherColors.StatusRed
        status.batteryPercent <= 30 -> LauncherColors.AccentAmber
        else -> vitalsTextColor.copy(alpha = 0.85f)
    }

    val canLiveBlurCompanion = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
        !uiState.reduceMotion &&
        !browsingContext.settingsState.preferences.batterySaverMode
    val companionMenuBlurDp = if (canLiveBlurCompanion && leftPagesMenuState.isPresenting) 8.dp else 0.dp
    val companionMenuTintProgress by animateFloatAsState(
        targetValue = if (leftPagesMenuState.isPresenting) 1f else 0f,
        animationSpec = if (uiState.reduceMotion) {
            snap()
        } else {
            tween(
                durationMillis = if (leftPagesMenuState.isPresenting) 260 else 480,
                easing = FastOutSlowInEasing
            )
        },
        label = "companionMenuTintProgress"
    )
    val hoveredMenuNeon by animateColorAsState(
        targetValue = LeftPagesNeonPalette.accentForHub(leftPagesMenuState.hoveredHub),
        animationSpec = if (uiState.reduceMotion) snap() else spring(stiffness = Spring.StiffnessLow),
        label = "companionHoveredMenuNeon"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("companion_root_canvas")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (companionMenuBlurDp > 0.dp) {
                        Modifier.blur(companionMenuBlurDp)
                    } else {
                        Modifier
                    }
                )
        ) {
            val companionBackdropBrightness =
                LibraryScreenCustomizationConfig.DefaultConsoleDualScreen.carouselConfig.backdropBrightnessPercent
            if (showActiveGameBase) {
                // Keep Screen 2 low-glare dark during active emulator gameplay even when Light theme is selected.
                val gameScreenTheme = if (activeTheme.isLight) {
                    ConsoleThemeCatalog.forPack(ConsoleThemePack.OLED)
                } else {
                    activeTheme
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalConsoleTheme provides gameScreenTheme) {
                    AtmosphericBackdrop(
                        artUrl = companionGameArtUrl,
                        platformStyle = backdropPlatformStyle,
                        wallpaperUrl = null,
                        animatedBackground = animatedBackground,
                        backgroundMotion = backgroundMotion,
                        pauseAnimation = uiState.reduceMotion || uiState.surfaceMode == CompanionSurfaceMode.APP_DRAWER || leftPagesMenuState.isPresenting,
                        backdropBrightnessPercent = companionBackdropBrightness,
                        maxFpsOverride = 10,
                        modifier = Modifier.fillMaxSize()
                    )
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
            } else {
                AtmosphericBackdrop(
                    artUrl = companionGameArtUrl,
                    platformStyle = backdropPlatformStyle,
                    wallpaperUrl = null,
                    animatedBackground = animatedBackground,
                    backgroundMotion = backgroundMotion,
                    pauseAnimation = uiState.reduceMotion || uiState.surfaceMode == CompanionSurfaceMode.APP_DRAWER || leftPagesMenuState.isPresenting,
                    backdropBrightnessPercent = companionBackdropBrightness,
                    maxFpsOverride = 10,
                    modifier = Modifier.fillMaxSize()
                )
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

        // Synchronized soft hovered-neon glass frost when Pages Menu is open on Screen 1
        if (companionMenuTintProgress > 0.005f) {
            val baseFrostAlpha = (if (canLiveBlurCompanion) 0.12f else 0.32f) * companionMenuTintProgress
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background((if (activeTheme.isLight) Color(0xFFE8EEF6) else Color(0xFF060A12)).copy(alpha = baseFrostAlpha))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                hoveredMenuNeon.copy(alpha = 0.18f * companionMenuTintProgress),
                                Color.Transparent
                            ),
                            center = Offset(480f, 360f),
                            radius = 960f
                        )
                    )
                    .testTag("companion_pages_menu_frost")
            )
        }

        if (!isAppDrawerOpen && !leftPagesMenuState.isPresenting && uiState.surfaceMode == CompanionSurfaceMode.BROWSING_HUB) {
            AppDrawerBottomSwipeTrigger(
                onOpenAppDrawer = appDrawerActions.onOpen,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(14f)
            )
        }

        // Active-Gameplay-Only compact top-right clock & battery (completely hidden during launcher browsing)
        if (showActiveGameBase && !isAppDrawerOpen) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("companion_active_game_vitals_bar"),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (status.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                            contentDescription = "Battery",
                            tint = batteryColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${status.batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 12.sp,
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
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = vitalsTextColor.copy(alpha = 0.90f),
                        maxLines = 1
                    )
                }
            }
        }

        // Screen 2 Dedicated App Drawer: slides smoothly from bottom up on open, and top to bottom on close
        val drawerEnterMs = if (uiState.reduceMotion) 0 else 300
        val drawerExitMs = if (uiState.reduceMotion) 0 else 260
        AnimatedVisibility(
            visible = isAppDrawerOpen,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = drawerEnterMs, easing = FastOutSlowInEasing),
                initialOffsetY = { fullHeight -> fullHeight }
            ),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = drawerExitMs, easing = FastOutSlowInEasing),
                targetOffsetY = { fullHeight -> fullHeight }
            ),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(18f)
        ) {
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

        // Coordinated Dual-Screen ArcDS cold-boot reveal (lower pane on Screen 2)
        if (isBootRevealVisible) {
            ArcDsBootRevealOverlay(
                isPrimaryDisplay = false,
                isDualScreenActive = true,
                versionLabel = com.kvn92.arcds.BuildConfig.VERSION_NAME,
                reduceMotion = browsingContext.settingsState.preferences.reduceMotion,
                onFinished = onBootRevealFinished
            )
        }
    }
}
