package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.CompanionMediaMode
import com.kvn92.androidfrontend.data.model.CompanionSearchFilter
import com.kvn92.androidfrontend.data.model.CompanionTab
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GuideFontScale
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.RaAchievementItem
import com.kvn92.androidfrontend.data.model.RaAchievementType
import com.kvn92.androidfrontend.data.model.RaHashVerificationStatus
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.ui.components.AnimatedBackgroundLayer
import com.kvn92.androidfrontend.ui.components.CompanionVideoPreviewPlayer
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsoleDarkTextField
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.androidfrontend.ui.components.ConsoleMechanicalSlider
import com.kvn92.androidfrontend.ui.components.ConsolePulsingLoader
import com.kvn92.androidfrontend.ui.components.ConsoleScrollStateScrollbar
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.SearchResultRow
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.CompanionUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Shared 3.92" Personal Touch Desk rendered 1:1 on BOTH:
 * 1) Real secondary display (AYN Thor via CompanionActivity / CompanionPresentation)
 * 2) Middle 3.92" 31:27 pane of portrait-mode dual-screen phone simulator
 *
 * UI Pass 3: synced console lighting, sculpted 6-tab bottom dock, Collector Card with
 * dwell-delayed muted video clips, live Settings Help panel, low-glare dark Guide reader,
 * and upgraded Trophies, Search, Notes, and Quick tabs (zero stock Android inputs/buttons).
 */
@Composable
fun CompanionScreen(
    uiState: CompanionUiState,
    onSelectHub: (LauncherHub) -> Unit,
    onToggleQuickPanel: () -> Unit,
    onLaunchFocused: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onSelectTab: (CompanionTab) -> Unit = {},
    onRefreshChecklist: () -> Unit = {},
    onReloadGuide: () -> Unit = {},
    onPrevGuidePage: () -> Unit = {},
    onNextGuidePage: () -> Unit = {},
    onSaveNotes: (String) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSelectSearchResult: (SearchResultItem) -> Unit = {},
    onVolumeChange: (Float) -> Unit = {},
    onBrightnessChange: (Float) -> Unit = {},
    onReturnHome: () -> Unit = {},
    onOpenFocusedGameMenu: () -> Unit = {},
    onSurpriseMe: () -> Unit = {},
    onWakeCompanion: () -> Unit = {},
    onSleepCompanion: () -> Unit = {},
    onJumpGuidePages: (Int) -> Unit = {},
    onToggleFocusedFavorite: () -> Unit = {},
    onStepFocusedSetting: (Boolean) -> Unit = {},
    onTogglePinAchievement: (String, String) -> Unit = { _, _ -> },
    onToggleSpoilerGuard: () -> Unit = {},
    onToggleSingleScreenRaTracker: () -> Unit = {},
    onReturnToLiveRaTracker: () -> Unit = {},
    onOpenSupportedGameFiles: (String) -> Unit = {},
    animatedBackground: AnimatedBackgroundStyle = AnimatedBackgroundStyle.THEME_DEFAULT,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current || uiState.reduceMotion
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val platformStyle = remember(uiState.syncedConsoleId, uiState.activeHub) {
        uiState.syncedConsoleId?.let { ConsolePlatformPalette.forConsoleId(it) }
            ?: ConsolePlatformPalette.forHub(uiState.activeHub)
    }
    val accent by animateColorAsState(
        targetValue = platformStyle.primaryAccent,
        animationSpec = tween(if (reduceMotion) 0 else 240, easing = FastOutSlowInEasing),
        label = "companionAccent"
    )
    val secondaryAccent by animateColorAsState(
        targetValue = platformStyle.secondaryAccent,
        animationSpec = tween(if (reduceMotion) 0 else 240, easing = FastOutSlowInEasing),
        label = "companionSecondaryAccent"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (isOled) {
                    Brush.verticalGradient(listOf(Color.Black, Color.Black))
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.16f),
                            theme.backgroundElevated,
                            theme.background
                        )
                    )
                }
            )
    ) {
        // Subtle 60Hz ambient artwork wash (zero live blur cost, suppressed in OLED Pitch Black).
        val washArtUrl = uiState.focusedPreview?.artUrl
        if (!isOled && !washArtUrl.isNullOrBlank()) {
            AsyncImage(
                model = washArtUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.08f }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                theme.background.copy(alpha = 0.42f),
                                theme.background.copy(alpha = 0.72f),
                                theme.background.copy(alpha = 0.90f)
                            )
                        )
                    )
            )
        }

        if (!uiState.isCompanionSleeping) {
            AnimatedBackgroundLayer(
                style = animatedBackground,
                primaryColor = accent,
                secondaryColor = secondaryAccent,
                modifier = Modifier.fillMaxSize(),
                intensityScale = 0.52f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Dual-Screen Clock & Battery Vitals Strip
            CompanionVitalsStrip(
                hubLabel = uiState.activeHub.label,
                clockText = uiState.systemStatus.clockText,
                batteryPercent = uiState.systemStatus.batteryPercent,
                isCharging = uiState.systemStatus.isCharging,
                accent = accent
            )

            // Live In-Game Strip
            uiState.activeSession?.let { session ->
                LiveInGameStrip(
                    title = session.gameTitle,
                    emulatorLabel = session.emulatorLabel ?: "Active",
                    elapsedLabel = uiState.activeSessionElapsedLabel.ifBlank { "00:00" },
                    canSleep = uiState.canManualSleepCompanion,
                    isBlackoutMode = uiState.companionDimMode == CompanionGameDimMode.BLACKOUT,
                    canToggleRaTracker = uiState.canToggleSingleScreenRaTracker,
                    isRaTrackerMode = uiState.companionDimMode == CompanionGameDimMode.RA_TRACKER,
                    reduceMotion = reduceMotion,
                    onToggleRaTracker = onToggleSingleScreenRaTracker,
                    onSleep = onSleepCompanion,
                    onReturnHome = onReturnHome
                )
            }

            // Main Active Tab Workspace (automatically prioritizes Live RA Hunter Tracker during single-screen games)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (uiState.isRaTrackerModeActive && uiState.trackerOverrideTab == null) {
                    LiveRaHunterTrackerBody(
                        uiState = uiState,
                        accent = accent,
                        reduceMotion = reduceMotion,
                        onRefresh = onRefreshChecklist,
                        onTogglePin = onTogglePinAchievement,
                        onToggleSpoilerGuard = onToggleSpoilerGuard,
                        onOpenGuide = { onSelectTab(CompanionTab.GUIDES) },
                        onOpenNotes = { onSelectTab(CompanionTab.NOTES) },
                        onOpenSupportedFiles = onOpenSupportedGameFiles
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (uiState.isRaTrackerModeActive && uiState.trackerOverrideTab != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(LauncherColors.AccentAmber.copy(alpha = 0.16f))
                                    .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                                    .consoleClickable(onClick = onReturnToLiveRaTracker)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("companion_return_to_ra_tracker"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = "Back to Live RA Tracker",
                                        tint = LauncherColors.AccentAmber,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Return to Live RA Hunter Tracker",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = LauncherColors.AccentAmber
                                    )
                                }
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = LauncherColors.AccentAmber
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when (uiState.activeTab) {
                                CompanionTab.INSPECTOR -> InspectorTabBody(
                                    uiState = uiState,
                                    accent = accent,
                                    secondaryAccent = secondaryAccent,
                                    monogram = platformStyle.monogram,
                                    reduceMotion = reduceMotion,
                                    onLaunchFocused = onLaunchFocused,
                                    onToggleFavorite = onToggleFocusedFavorite,
                                    onOpenOptions = onOpenFocusedGameMenu,
                                    onSurpriseMe = onSurpriseMe,
                                    onStepSetting = onStepFocusedSetting,
                                    onOpenSupportedFiles = onOpenSupportedGameFiles
                                )
                                CompanionTab.TROPHIES -> TrophiesTabBody(
                                    uiState = uiState,
                                    accent = accent,
                                    onRefresh = onRefreshChecklist,
                                    onTogglePin = onTogglePinAchievement,
                                    onOpenGuide = { onSelectTab(CompanionTab.GUIDES) }
                                )
                                CompanionTab.GUIDES -> GuidesTabBody(
                                    uiState = uiState,
                                    accent = accent,
                                    reduceMotion = reduceMotion,
                                    onReload = onReloadGuide,
                                    onPrevPage = onPrevGuidePage,
                                    onNextPage = onNextGuidePage,
                                    onJumpPages = onJumpGuidePages
                                )
                                CompanionTab.SEARCH -> SearchTabBody(
                                    uiState = uiState,
                                    accent = accent,
                                    onQueryChange = onSearchQueryChange,
                                    onSelectResult = onSelectSearchResult
                                )
                                CompanionTab.NOTES -> NotesTabBody(
                                    uiState = uiState,
                                    accent = accent,
                                    onSaveNotes = onSaveNotes
                                )
                                CompanionTab.CONTROLS -> QuickControlsTabBody(
                                    uiState = uiState,
                                    accent = accent,
                                    onSelectHub = onSelectHub,
                                    onOpenWifi = onOpenWifi,
                                    onOpenBluetooth = onOpenBluetooth,
                                    onToggleQuickPanel = onToggleQuickPanel,
                                    onSleepCompanion = onSleepCompanion,
                                    onSurpriseMe = onSurpriseMe,
                                    onOpenSystemSettings = onOpenSystemSettings,
                                    onVolumeChange = onVolumeChange,
                                    onBrightnessChange = onBrightnessChange
                                )
                            }
                        }
                    }
                }
            }

            // Sculpted Bottom 6-Tab Dock with top accent indicator bars & availability pips
            CompanionBottomDock(
                activeTab = uiState.activeTab,
                accent = accent,
                hasUnlockedTrophies = (uiState.activeChecklist?.unlockedCount ?: 0) > 0,
                hasGuide = uiState.hasTargetGuideAvailable || uiState.guideSource != null,
                hasNotes = uiState.targetGameHasNotes,
                onSelectTab = onSelectTab
            )
        }

        // Auto-Dim / Blackout OLED Rest Layer during single-screen gameplay
        if (uiState.isCompanionSleeping) {
            val isBlackout = uiState.companionDimMode == CompanionGameDimMode.BLACKOUT
            var showBlackoutHint by remember(uiState.activeSession?.startedAtEpochMs, isBlackout) {
                mutableStateOf(true)
            }
            LaunchedEffect(uiState.activeSession?.startedAtEpochMs, isBlackout) {
                if (isBlackout) {
                    showBlackoutHint = true
                    delay(1800L)
                    showBlackoutHint = false
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isBlackout) Color.Black else Color.Black.copy(alpha = 0.88f))
                    .consoleClickable(onClick = onWakeCompanion),
                contentAlignment = Alignment.Center
            ) {
                val hintAlpha = if (isBlackout && !showBlackoutHint) 0f else 1f
                Text(
                    text = if (isBlackout) {
                        "Bottom screen resting • Touch anywhere to wake"
                    } else {
                        "${uiState.activeSession?.gameTitle ?: "In Game"} • Touch anywhere to wake Companion"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted.copy(alpha = if (isBlackout) 0.55f else 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .alpha(hintAlpha)
                        .padding(horizontal = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveInGameStrip(
    title: String,
    emulatorLabel: String,
    elapsedLabel: String,
    canSleep: Boolean,
    isBlackoutMode: Boolean,
    canToggleRaTracker: Boolean,
    isRaTrackerMode: Boolean,
    reduceMotion: Boolean,
    onToggleRaTracker: () -> Unit,
    onSleep: () -> Unit,
    onReturnHome: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val pulseAlpha = if (reduceMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "liveSessionPulse")
        val anim by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "ledAlpha"
        )
        anim
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LauncherColors.StatusGreen.copy(alpha = 0.11f))
            .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.50f), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(CircleShape)
                    .background(LauncherColors.StatusGreen)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$emulatorLabel • $elapsedLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.StatusGreen,
                    maxLines = 1
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canToggleRaTracker) {
                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Chip)
                        .background(
                            if (isRaTrackerMode) LauncherColors.AccentAmber.copy(alpha = 0.22f)
                            else theme.glassSurfaceStrong
                        )
                        .border(
                            1.dp,
                            if (isRaTrackerMode) LauncherColors.AccentAmber else LauncherColors.AccentAmber.copy(alpha = 0.45f),
                            ConsolePlateShapes.Chip
                        )
                        .consoleClickable(onClick = onToggleRaTracker)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("companion_toggle_ra_tracker"),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Toggle Live RA Tracker",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isRaTrackerMode) "RA On" else "RA",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = LauncherColors.AccentAmber
                    )
                }
            }
            if (canSleep) {
                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Chip)
                        .background(theme.glassSurfaceStrong)
                        .border(1.dp, LauncherColors.TextSecondary.copy(alpha = 0.42f), ConsolePlateShapes.Chip)
                        .consoleClickable(onClick = onSleep)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Bedtime, "Sleep screen", tint = LauncherColors.TextSecondary, modifier = Modifier.size(12.dp))
                    Text(
                        text = if (isBlackoutMode || isRaTrackerMode) "Sleep" else "Dim",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextSecondary
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(ConsolePlateShapes.Chip)
                    .background(theme.glassSurfaceStrong)
                    .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.52f), ConsolePlateShapes.Chip)
                    .consoleClickable(onClick = onReturnHome)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Home, "Return Home", tint = LauncherColors.StatusGreen, modifier = Modifier.size(12.dp))
                Text("Home", style = MaterialTheme.typography.labelSmall, color = LauncherColors.StatusGreen)
            }
        }
    }
}

@Composable
private fun CompanionBottomDock(
    activeTab: CompanionTab,
    accent: Color,
    hasUnlockedTrophies: Boolean,
    hasGuide: Boolean,
    hasNotes: Boolean,
    onSelectTab: (CompanionTab) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val dockBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) {
        Color(0xFF05070A)
    } else {
        theme.glassSurfaceStrong
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Control)
            .background(dockBg)
            .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        CompanionTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val icon = when (tab) {
                CompanionTab.INSPECTOR -> Icons.AutoMirrored.Rounded.ViewQuilt
                CompanionTab.TROPHIES -> Icons.Rounded.EmojiEvents
                CompanionTab.GUIDES -> Icons.AutoMirrored.Rounded.MenuBook
                CompanionTab.SEARCH -> Icons.Rounded.Search
                CompanionTab.NOTES -> Icons.Rounded.EditNote
                CompanionTab.CONTROLS -> Icons.Rounded.Tune
            }
            val pipColor = when (tab) {
                CompanionTab.TROPHIES -> if (hasUnlockedTrophies) LauncherColors.AccentAmber else null
                CompanionTab.GUIDES -> if (hasGuide) accent else null
                CompanionTab.NOTES -> if (hasNotes) accent else null
                else -> null
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(ConsolePlateShapes.Chip)
                    .background(if (selected) accent.copy(alpha = 0.20f) else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) accent.copy(alpha = 0.72f) else Color.Transparent,
                        shape = ConsolePlateShapes.Chip
                    )
                    .consoleClickable { onSelectTab(tab) }
                    .padding(top = 4.dp, bottom = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Glowing console-accent top indicator bar on active dock tab
                    Box(
                        modifier = Modifier
                            .width(if (selected) 18.dp else 0.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) accent else Color.Transparent)
                    )
                    Box {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (selected) accent else LauncherColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        if (pipColor != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(5.5.dp)
                                    .clip(CircleShape)
                                    .background(pipColor)
                                    .border(0.6.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
                            )
                        }
                    }
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 9.5.sp
                        ),
                        color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun InspectorTabBody(
    uiState: CompanionUiState,
    accent: Color,
    secondaryAccent: Color,
    monogram: String,
    reduceMotion: Boolean,
    onLaunchFocused: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenOptions: () -> Unit,
    onSurpriseMe: () -> Unit,
    onStepSetting: (Boolean) -> Unit,
    onOpenSupportedFiles: (String) -> Unit
) {
    val isSettingsMode = CompanionDeskResolver.isLiveSettingsInspectorActive(
        activeHub = uiState.activeHub,
        hasActiveGameSession = uiState.activeSession != null && uiState.activeSession.appPackageName == null,
        focusedPreview = uiState.focusedPreview
    )

    if (isSettingsMode) {
        LiveSettingsInspectorBody(
            uiState = uiState,
            accent = accent,
            secondaryAccent = secondaryAccent,
            onActivate = onLaunchFocused,
            onStep = onStepSetting
        )
    } else {
        CollectorDeskBody(
            uiState = uiState,
            accent = accent,
            secondaryAccent = secondaryAccent,
            monogram = monogram,
            reduceMotion = reduceMotion,
            onLaunchFocused = onLaunchFocused,
            onToggleFavorite = onToggleFavorite,
            onOpenOptions = onOpenOptions,
            onSurpriseMe = onSurpriseMe,
            onOpenSupportedFiles = onOpenSupportedFiles
        )
    }
}

@Composable
private fun LiveSettingsInspectorBody(
    uiState: CompanionUiState,
    accent: Color,
    secondaryAccent: Color,
    onActivate: () -> Unit,
    onStep: (Boolean) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val preview = uiState.focusedPreview
    val cardBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color(0xFF06080C) else theme.glassSurface

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Category & Version Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(0.8.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = preview?.settingsCategory ?: "SYSTEM SETTINGS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1
                    )
                }
                preview?.badgeText?.let { ver ->
                    Text(
                        text = ver,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = LauncherColors.TextMuted
                    )
                }
            }

            // Setting Title
            Text(
                text = preview?.title ?: "System Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = LauncherColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Live Current Value Readout
            if (!preview?.settingsValue.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.36f))
                        .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CURRENT VALUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextMuted
                    )
                    Text(
                        text = preview?.settingsValue.orEmpty(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Generous Plain-English Explanation
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = preview?.description ?: "Use the D-pad on the top screen to browse system options.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    ),
                    color = LauncherColors.TextSecondary
                )
            }

            // Controller Hint Bar
            if (!preview?.settingsControlHint.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.surfaceVariant.copy(alpha = 0.6f))
                        .border(0.8.dp, theme.glassBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = preview?.settingsControlHint.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Pinned Touch Step / Activate Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (preview?.settingsCanStep == true) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.52f), RoundedCornerShape(10.dp))
                        .consoleClickable { onStep(false) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("◄ Prev", style = MaterialTheme.typography.labelMedium, color = accent)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(accent, secondaryAccent)))
                        .consoleClickable(onClick = onActivate)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Change / Cycle",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.Black
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.52f), RoundedCornerShape(10.dp))
                        .consoleClickable { onStep(true) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Next ►", style = MaterialTheme.typography.labelMedium, color = accent)
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(accent, secondaryAccent)))
                        .consoleClickable(onClick = onActivate)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Open / Toggle",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.Black
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectorDeskBody(
    uiState: CompanionUiState,
    accent: Color,
    secondaryAccent: Color,
    monogram: String,
    reduceMotion: Boolean,
    onLaunchFocused: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenOptions: () -> Unit,
    onSurpriseMe: () -> Unit,
    onOpenSupportedFiles: (String) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val preview = uiState.focusedPreview
    val cardBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color(0xFF06080C) else theme.glassSurface

    val activeVideoUri = uiState.resolvedVideoSnapUri?.takeIf { it.isNotBlank() }
        ?: preview?.videoUri?.takeIf { it.isNotBlank() }
    val hasCover = !preview?.artUrl.isNullOrBlank()
    val hasSnap = !preview?.screenshotUrl.isNullOrBlank()
    val hasVideo = !activeVideoUri.isNullOrBlank()

    var videoReady by remember(activeVideoUri) { mutableStateOf(false) }
    var videoFailed by remember(activeVideoUri) { mutableStateOf(false) }
    val canPlayVideo = hasVideo && !videoFailed && !reduceMotion && !uiState.isCompanionSleeping

    val availableModes = remember(hasCover, hasSnap, canPlayVideo, reduceMotion) {
        CompanionDeskResolver.availableMediaModes(
            hasCover = hasCover,
            hasSnap = hasSnap,
            hasVideo = canPlayVideo,
            reduceMotion = reduceMotion
        )
    }
    var manualMediaOverride by remember(preview?.gameId, preview?.title) {
        mutableStateOf<CompanionMediaMode?>(null)
    }
    val activeMode = manualMediaOverride?.takeIf { it in availableModes }
        ?: CompanionDeskResolver.selectDefaultMediaMode(
            hasCover = hasCover,
            hasSnap = hasSnap,
            hasVideo = canPlayVideo,
            reduceMotion = reduceMotion
        )
    val videoAlpha by animateFloatAsState(
        targetValue = if (activeMode == CompanionMediaMode.VIDEO && videoReady) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 220),
        label = "companionVideoFade"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Upper Collector Workspace (scrollable synopsis inside, action bar stays pinned below)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Left Collector Media Showcase
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.width(if (activeMode == CompanionMediaMode.COVER) 118.dp else 144.dp)
                ) {
                    val showcaseHeight = if (activeMode == CompanionMediaMode.COVER) 136.dp else 112.dp
                    val stillArtUrl = when (activeMode) {
                        CompanionMediaMode.SNAP -> preview?.screenshotUrl ?: preview?.artUrl
                        else -> preview?.artUrl ?: preview?.screenshotUrl
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(showcaseHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        accent.copy(alpha = 0.22f),
                                        if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color.Black else theme.surfaceVariant,
                                        secondaryAccent.copy(alpha = 0.16f)
                                    )
                                )
                            )
                            .border(1.dp, theme.glassRimLight, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!stillArtUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = stillArtUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = 0.20f }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.34f))
                            )
                            AsyncImage(
                                model = stillArtUrl,
                                contentDescription = preview?.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(8.dp)
                            ) {
                                ConsoleHardwareEmblem(
                                    consoleId = uiState.syncedConsoleId,
                                    primaryAccent = accent,
                                    secondaryAccent = secondaryAccent,
                                    modifier = Modifier.size(64.dp, 46.dp)
                                )
                                Text(
                                    text = (preview?.badgeText ?: monogram).take(6),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = accent
                                )
                            }
                        }

                        if (activeMode == CompanionMediaMode.VIDEO && canPlayVideo) {
                            activeVideoUri?.let { uri ->
                                CompanionVideoPreviewPlayer(
                                    videoUri = uri,
                                    onReady = { videoReady = true },
                                    onError = { videoFailed = true },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = videoAlpha }
                                )
                            }
                            if (videoReady) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .border(0.6.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "CLIP",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        color = accent
                                    )
                                }
                            }
                        }

                        if (preview?.isStorageOffline == true) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(LauncherColors.AccentAmber.copy(alpha = 0.88f))
                                    .padding(vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "SD OFFLINE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.Black
                                )
                            }
                        }
                    }

                    // Compact Cover | Snap | Clip Mode Strip
                    if (availableModes.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color.Black.copy(alpha = 0.36f))
                                .border(0.8.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            availableModes.forEach { mode ->
                                val selected = mode == activeMode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
                                        .consoleClickable { manualMediaOverride = mode }
                                        .padding(vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) accent else LauncherColors.TextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Right Metadata, Clear Logo & Scrollable Synopsis
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (!preview?.clearLogoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = preview?.clearLogoUrl,
                                    contentDescription = preview?.title,
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .height(30.dp)
                                        .fillMaxWidth(0.92f)
                                )
                            } else {
                                Text(
                                    text = preview?.title ?: "Ready",
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp, lineHeight = 19.sp),
                                    color = LauncherColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = preview?.subtitle ?: "Navigate on Screen 1 to inspect details here",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        preview?.badgeText?.let { badge ->
                            Box(
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(theme.surfaceVariant)
                                    .border(0.8.dp, theme.glassBorder, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 9.sp
                                    ),
                                    color = if (preview.isCloudOnlyRom) LauncherColors.FocusCyan else LauncherColors.AccentAmber,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Aligned Tabular Vitals Strip
                    val vitals = buildList {
                        preview?.releaseYear?.let { add(it.toString()) }
                        val mins = preview?.playTimeMinutes ?: 0
                        if (mins > 0) {
                            val h = mins / 60
                            val m = mins % 60
                            add(if (h > 0) "${h}h ${m}m" else "${m}m")
                        }
                        preview?.rating?.takeIf { it > 0f }?.let {
                            add("★${String.format(Locale.US, "%.1f", it)}")
                        }
                        preview?.players?.takeIf { it.isNotBlank() }?.let { players ->
                            add(if (players.all(Char::isDigit)) "${players}P" else players)
                        }
                        val discs = preview?.discCount ?: 1
                        if (discs > 1) add("${discs}D")
                        preview?.achievementLabel?.let { add(it) }
                    }
                    if (vitals.isNotEmpty()) {
                        Text(
                            text = vitals.joinToString("  •  "),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = LauncherColors.TextPrimary.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Compact Collector Metadata Chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        preview?.playStatus?.takeIf { it != GamePlayStatus.NONE }?.let { status ->
                            val statusTint = when (status) {
                                GamePlayStatus.PLAYING -> LauncherColors.FocusCyan
                                GamePlayStatus.BACKLOG -> LauncherColors.AccentAmber
                                GamePlayStatus.BEATEN -> LauncherColors.StatusGreen
                                GamePlayStatus.NONE -> accent
                            }
                            DeskChip(text = status.label, tint = statusTint)
                        }
                        preview?.genre?.takeIf { it.isNotBlank() }?.let { DeskChip(text = it, tint = accent) }
                        (preview?.developer?.takeIf { it.isNotBlank() }
                            ?: preview?.publisher?.takeIf { it.isNotBlank() })?.let {
                            DeskChip(text = it, tint = LauncherColors.TextSecondary)
                        }
                        preview?.emulatorLabel?.let { DeskChip(text = it, tint = secondaryAccent) }
                        uiState.activeGameVerification?.let { verification ->
                            when (verification.status) {
                                RaHashVerificationStatus.VERIFIED -> DeskChip(
                                    text = "RA Verified",
                                    tint = LauncherColors.StatusGreen
                                )
                                RaHashVerificationStatus.MISMATCH -> {
                                    val url = verification.supportedFilesUrl
                                    DeskChip(
                                        text = if (!url.isNullOrBlank()) "Hash Mismatch • Files ↗" else "Hash Mismatch",
                                        tint = LauncherColors.AccentAmber,
                                        modifier = if (!url.isNullOrBlank()) {
                                            Modifier.consoleClickable { onOpenSupportedFiles(url) }
                                        } else Modifier
                                    )
                                }
                                RaHashVerificationStatus.SET_MATCHED_BY_TITLE -> DeskChip(
                                    text = "RA Set Found",
                                    tint = LauncherColors.FocusCyan
                                )
                                else -> Unit
                            }
                        }
                    }

                    // Scrollable Dark Synopsis Well
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) 0.5f else 0.28f))
                            .border(0.7.dp, theme.glassBorder.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = preview?.description?.takeIf { it.isNotBlank() }
                                ?: "Browse on Screen 1 to preview artwork, emulator setup, trophies, and notes on your desk.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            ),
                            color = LauncherColors.TextSecondary,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }
            }

            // Compact 1-Line RetroAchievements Mastery Strip
            val checklist = uiState.activeChecklist?.takeIf { cl ->
                preview?.gameId != null && (
                    preview.raGameId == cl.gameId ||
                        cl.gameTitle.equals(preview.title, ignoreCase = true)
                    )
            }
            val profileFeed = uiState.raProfileFeed
            if (checklist != null) {
                val ratio = if (checklist.totalCount > 0) {
                    checklist.unlockedCount.toFloat() / checklist.totalCount.toFloat()
                } else 0f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.34f))
                        .border(0.8.dp, LauncherColors.AccentAmber.copy(alpha = 0.40f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = LauncherColors.AccentAmber, modifier = Modifier.size(13.dp))
                    Text(
                        text = "${checklist.unlockedCount}/${checklist.totalCount}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.AccentAmber
                    )
                    ConsoleSegmentedBar(
                        progress = ratio,
                        accentColor = LauncherColors.AccentAmber,
                        segments = 12,
                        height = 5.dp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${checklist.earnedPoints}/${checklist.totalPoints}p",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = LauncherColors.TextSecondary
                    )
                }
            } else if (profileFeed != null) {
                val rankPart = profileFeed.rank?.let { " • #$it" }.orEmpty()
                val latestAch = profileFeed.recentAchievements.firstOrNull()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.34f))
                        .border(0.8.dp, LauncherColors.AccentAmber.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, null, tint = LauncherColors.AccentAmber, modifier = Modifier.size(13.dp))
                        Text(
                            text = "${profileFeed.username} • ${profileFeed.totalPoints} pts$rankPart",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = LauncherColors.AccentAmber
                        )
                    }
                    Text(
                        text = latestAch?.let { "${it.title} (${it.points}p)" } ?: profileFeed.motto.ifBlank { "Synced" },
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }

        // Pinned Bottom Play / Download + Favorite + Options + Random Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (preview?.canLaunch == true) {
                val (ctaIcon, ctaLabel) = when {
                    preview.isCloudOnlyRom -> Icons.Rounded.CloudDownload to "Download ROM"
                    preview.launchTargetId == "surprise:library" -> Icons.Rounded.Shuffle to "Roll Random Game"
                    preview.launchTargetId?.startsWith("console:") == true -> Icons.Rounded.PlayArrow to "Open Deck"
                    preview.launchTargetId?.startsWith("app:") == true -> Icons.Rounded.PlayArrow to "Launch App"
                    else -> Icons.Rounded.PlayArrow to "Play"
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(accent, secondaryAccent)))
                        .consoleClickable(onClick = onLaunchFocused)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = ctaIcon,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.Black,
                        maxLines = 1
                    )
                }
            } else if (preview?.hub == LauncherHub.LIBRARY) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(10.dp))
                        .consoleClickable(onClick = onSurpriseMe)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shuffle, null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Surprise Me", style = MaterialTheme.typography.titleSmall, color = accent)
                }
            }

            if (!preview?.gameId.isNullOrBlank()) {
                val favActive = uiState.targetGameIsFavorite
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (favActive) LauncherColors.AccentAmber.copy(alpha = 0.20f) else cardBg)
                        .border(
                            1.dp,
                            if (favActive) LauncherColors.AccentAmber else theme.glassBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .consoleClickable(onClick = onToggleFavorite)
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (favActive) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (favActive) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Fav",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (favActive) LauncherColors.AccentAmber else LauncherColors.TextSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                        .consoleClickable(onClick = onOpenOptions)
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Options", style = MaterialTheme.typography.labelMedium, color = accent)
                }
            }

            if (preview?.canLaunch == true && preview.hub == LauncherHub.LIBRARY && preview.launchTargetId != "surprise:library") {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .consoleClickable(onClick = onSurpriseMe)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shuffle, "Random game", tint = accent, modifier = Modifier.size(15.dp))
                    Text("Rng", style = MaterialTheme.typography.labelMedium, color = accent)
                }
            }
        }
    }
}

@Composable
private fun LiveRaHunterTrackerBody(
    uiState: CompanionUiState,
    accent: Color,
    reduceMotion: Boolean,
    onRefresh: () -> Unit,
    onTogglePin: (String, String) -> Unit,
    onToggleSpoilerGuard: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenSupportedFiles: (String) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val cardBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color(0xFF06080C) else theme.glassSurface
    val checklist = uiState.activeChecklist
    val raGameId = checklist?.gameId.orEmpty()
    val pinnedIds = remember(uiState.pinnedIdsByGame, raGameId) {
        uiState.pinnedIdsByGame[raGameId].orEmpty()
    }
    var selectedFilter by remember(raGameId) { mutableStateOf(CompanionTrophyFilter.NEXT_UP) }
    var revealedSpoilerIds by remember(raGameId, uiState.spoilerGuardEnabled) {
        mutableStateOf<Set<String>>(emptySet())
    }

    val pulseGlowAlpha = if (reduceMotion || uiState.recentUnlockPulseBanner == null) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "raUnlockPulse")
        val anim by transition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "goldPulse"
        )
        anim
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(9.dp)
            .testTag("companion_live_ra_tracker"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Brief gold trophy highlight pulse banner when a live refresh detects new unlocks
        AnimatedVisibility(
            visible = !uiState.recentUnlockPulseBanner.isNullOrBlank(),
            enter = fadeIn(tween(if (reduceMotion) 0 else 180)),
            exit = fadeOut(tween(if (reduceMotion) 0 else 240))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = pulseGlowAlpha }
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                LauncherColors.AccentAmber.copy(alpha = 0.34f),
                                LauncherColors.AccentAmber.copy(alpha = 0.16f)
                            )
                        )
                    )
                    .border(1.2.dp, LauncherColors.AccentAmber, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("companion_ra_unlock_pulse"),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = "New achievement unlocked",
                    tint = LauncherColors.AccentAmber,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = uiState.recentUnlockPulseBanner.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = LauncherColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Hardcore Hunter Session Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.36f))
                .border(0.9.dp, LauncherColors.AccentAmber.copy(alpha = 0.46f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Live RA Hunter Tracker",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = checklist?.gameTitle ?: uiState.activeSession?.gameTitle ?: "RA Hunter Tracker",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = LauncherColors.AccentAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (checklist != null) {
                        val hcPct = (checklist.hardcoreProgressFraction * 100f).toInt()
                        Text(
                            text = "${checklist.hardcoreUnlockedCount}/${checklist.totalCount} HC ($hcPct%) • ${checklist.hardcoreEarnedPoints}/${checklist.totalPoints} pts • Auto 60s",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                uiState.activeGameVerification?.let { ver ->
                    when (ver.status) {
                        RaHashVerificationStatus.VERIFIED -> DeskChip("RA Verified", LauncherColors.StatusGreen)
                        RaHashVerificationStatus.MISMATCH -> DeskChip(
                            text = "Mismatch ↗",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier.consoleClickable {
                                ver.supportedFilesUrl?.let(onOpenSupportedFiles)
                            }
                        )
                        else -> Unit
                    }
                }
            }

            if (checklist != null) {
                ConsoleSegmentedBar(
                    progress = checklist.hardcoreProgressFraction,
                    accentColor = LauncherColors.AccentAmber,
                    segments = 16,
                    height = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Quick Hunter Action Bar: Spoiler Guard, Refresh, Guide, Notes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (uiState.spoilerGuardEnabled) LauncherColors.FocusCyan.copy(alpha = 0.20f)
                            else theme.surfaceVariant.copy(alpha = 0.85f)
                        )
                        .border(
                            0.9.dp,
                            if (uiState.spoilerGuardEnabled) LauncherColors.FocusCyan else theme.glassBorder,
                            RoundedCornerShape(7.dp)
                        )
                        .consoleClickable(onClick = onToggleSpoilerGuard)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                        .testTag("companion_ra_spoiler_guard"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (uiState.spoilerGuardEnabled) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "Spoiler Guard",
                        tint = if (uiState.spoilerGuardEnabled) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (uiState.spoilerGuardEnabled) "Spoilers Off" else "Spoiler Guard",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = if (uiState.spoilerGuardEnabled) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(0.9.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                        .consoleClickable(onClick = onRefresh)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                        .testTag("companion_ra_refresh"),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Refresh, "Refresh RA unlocks", tint = accent, modifier = Modifier.size(12.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = accent)
                }

                if (uiState.hasTargetGuideAvailable) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(theme.surfaceVariant.copy(alpha = 0.85f))
                            .border(0.9.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                            .consoleClickable(onClick = onOpenGuide)
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                            .testTag("companion_ra_open_guide"),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.MenuBook, "Open Guide", tint = LauncherColors.TextPrimary, modifier = Modifier.size(12.dp))
                        Text("Guide", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = LauncherColors.TextPrimary)
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(theme.surfaceVariant.copy(alpha = 0.85f))
                        .border(0.9.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                        .consoleClickable(onClick = onOpenNotes)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.EditNote, "Open Notes", tint = LauncherColors.TextSecondary, modifier = Modifier.size(12.dp))
                    Text("Notes", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = LauncherColors.TextSecondary)
                }
            }
        }

        when {
            uiState.isChecklistLoading && checklist == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ConsolePulsingLoader(accentColor = LauncherColors.AccentAmber, label = "Syncing RA targets...")
            }
            !uiState.checklistError.isNullOrBlank() && checklist == null -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.checklistError,
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
            checklist == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Tap Refresh to match this ROM with RetroAchievements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
            else -> {
                val filtered = remember(checklist.achievements, selectedFilter, pinnedIds) {
                    CompanionDeskResolver.filterAchievements(
                        items = checklist.achievements,
                        filter = selectedFilter,
                        pinnedIds = pinnedIds
                    )
                }
                CompanionTrophyFilterBar(
                    achievements = checklist.achievements,
                    pinnedIds = pinnedIds,
                    selectedFilter = selectedFilter,
                    onSelectFilter = { selectedFilter = it }
                )

                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (selectedFilter == CompanionTrophyFilter.NEXT_UP) {
                                "All achievements mastered in Hardcore!"
                            } else {
                                "No achievements in ${selectedFilter.label}."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = LauncherColors.TextMuted
                        )
                    }
                } else {
                    val trackerListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = trackerListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(filtered, key = { it.id }) { ach ->
                                val isPinned = ach.id in pinnedIds
                                val isSpoilerHidden = uiState.spoilerGuardEnabled &&
                                    !ach.isUnlocked &&
                                    ach.id !in revealedSpoilerIds
                                CompanionAchievementRow(
                                    ach = ach,
                                    isPinned = isPinned,
                                    isSpoilerHidden = isSpoilerHidden,
                                    hasGuide = uiState.hasTargetGuideAvailable,
                                    onRevealSpoiler = { revealedSpoilerIds = revealedSpoilerIds + ach.id },
                                    onTogglePin = { onTogglePin(checklist.gameId, ach.id) },
                                    onOpenGuide = onOpenGuide
                                )
                            }
                        }
                        ConsoleLazyColumnScrollbar(
                            state = trackerListState,
                            accentColor = LauncherColors.AccentAmber,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrophiesTabBody(
    uiState: CompanionUiState,
    accent: Color,
    onRefresh: () -> Unit,
    onTogglePin: (String, String) -> Unit,
    onOpenGuide: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val cardBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color(0xFF06080C) else theme.glassSurface
    val checklist = uiState.activeChecklist
    val raGameId = checklist?.gameId.orEmpty()
    val pinnedIds = remember(uiState.pinnedIdsByGame, raGameId) {
        uiState.pinnedIdsByGame[raGameId].orEmpty()
    }
    var selectedFilter by remember(raGameId) { mutableStateOf(CompanionTrophyFilter.NEXT_UP) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Hardcore-First Mastery Header Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.34f))
                .border(0.8.dp, LauncherColors.AccentAmber.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = checklist?.gameTitle ?: "RetroAchievements Checklist",
                        style = MaterialTheme.typography.titleSmall,
                        color = LauncherColors.AccentAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (checklist != null) {
                        val suffix = buildString {
                            if (checklist.matchSource.isNotBlank()) append(" • ${checklist.matchSource}")
                            if (checklist.isFromCache) append(" • Offline")
                        }
                        Text(
                            text = "${checklist.hardcoreUnlockedCount}/${checklist.totalCount} HC • ${checklist.hardcoreEarnedPoints}/${checklist.totalPoints} pts$suffix",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Chip)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.55f), ConsolePlateShapes.Chip)
                        .consoleClickable(onClick = onRefresh)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Refresh, "Refresh", tint = accent, modifier = Modifier.size(13.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }

            if (checklist != null) {
                ConsoleSegmentedBar(
                    progress = checklist.hardcoreProgressFraction,
                    accentColor = LauncherColors.AccentAmber,
                    segments = 16,
                    height = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        when {
            uiState.isChecklistLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ConsolePulsingLoader(accentColor = LauncherColors.AccentAmber, label = "Loading trophies...")
            }
            !uiState.checklistError.isNullOrBlank() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.checklistError,
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
            checklist == null -> {
                val feed = uiState.raProfileFeed
                if (feed != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(theme.backgroundElevated.copy(alpha = 0.72f))
                                .border(0.8.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(feed.username, style = MaterialTheme.typography.titleSmall, color = LauncherColors.TextPrimary)
                                Text(
                                    text = feed.motto.ifBlank { "Hardcore Mastery Hunter" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${feed.totalPoints} HC pts",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = CollectorHudMonoFontFamily),
                                    color = LauncherColors.AccentAmber
                                )
                                feed.rank?.let {
                                    Text(
                                        text = "Rank #$it • ${feed.masteredCount} Mastered",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                        }

                        if (feed.recentGames.isNotEmpty()) {
                            Text(
                                text = "RECENTLY TRACKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextMuted,
                                modifier = Modifier.padding(top = 2.dp, start = 2.dp)
                            )
                            feed.recentGames.take(4).forEach { game ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.backgroundElevated.copy(alpha = 0.65f))
                                        .border(0.8.dp, theme.glassBorder, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = game.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = LauncherColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${game.hardcoreUnlockedCount}/${game.totalCount} HC",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                                            color = LauncherColors.AccentAmber
                                        )
                                    }
                                    ConsoleSegmentedBar(
                                        progress = game.hardcorePercent,
                                        accentColor = LauncherColors.AccentAmber,
                                        segments = 12,
                                        height = 4.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(LauncherColors.AccentAmber.copy(alpha = 0.16f))
                                .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                                .consoleClickable(onClick = onRefresh)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Match Current Game",
                                style = MaterialTheme.typography.labelMedium,
                                color = LauncherColors.AccentAmber
                            )
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Press Refresh to match the current game with RetroAchievements and load its trophy checklist.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LauncherColors.TextMuted,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
            else -> {
                val filtered = remember(checklist.achievements, selectedFilter, pinnedIds) {
                    CompanionDeskResolver.filterAchievements(
                        items = checklist.achievements,
                        filter = selectedFilter,
                        pinnedIds = pinnedIds
                    )
                }
                CompanionTrophyFilterBar(
                    achievements = checklist.achievements,
                    pinnedIds = pinnedIds,
                    selectedFilter = selectedFilter,
                    onSelectFilter = { selectedFilter = it }
                )

                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No achievements in ${selectedFilter.label}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LauncherColors.TextMuted
                        )
                    }
                } else {
                    val trophyListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = trophyListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(filtered, key = { it.id }) { ach ->
                                CompanionAchievementRow(
                                    ach = ach,
                                    isPinned = ach.id in pinnedIds,
                                    isSpoilerHidden = false,
                                    hasGuide = uiState.hasTargetGuideAvailable,
                                    onRevealSpoiler = {},
                                    onTogglePin = { onTogglePin(checklist.gameId, ach.id) },
                                    onOpenGuide = onOpenGuide
                                )
                            }
                        }
                        ConsoleLazyColumnScrollbar(
                            state = trophyListState,
                            accentColor = LauncherColors.AccentAmber,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompanionTrophyFilterBar(
    achievements: List<RaAchievementItem>,
    pinnedIds: Set<String>,
    selectedFilter: CompanionTrophyFilter,
    onSelectFilter: (CompanionTrophyFilter) -> Unit
) {
    val theme = LocalConsoleTheme.current
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        items(CompanionTrophyFilter.entries, key = { it.name }) { filter ->
            val count = when (filter) {
                CompanionTrophyFilter.NEXT_UP -> achievements.count { !it.isHardcore }
                CompanionTrophyFilter.PINNED -> achievements.count { it.id in pinnedIds }
                CompanionTrophyFilter.MISSABLE -> achievements.count { it.type == RaAchievementType.MISSABLE }
                CompanionTrophyFilter.PROGRESSION -> achievements.count { it.type == RaAchievementType.PROGRESSION }
                CompanionTrophyFilter.WIN_CONDITION -> achievements.count { it.type == RaAchievementType.WIN_CONDITION }
                CompanionTrophyFilter.LOCKED -> achievements.count { !it.isUnlocked }
                CompanionTrophyFilter.HARDCORE -> achievements.count { it.isHardcore }
                CompanionTrophyFilter.UNLOCKED -> achievements.count { it.isUnlocked }
                CompanionTrophyFilter.ALL -> achievements.size
            }
            val active = filter == selectedFilter
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) LauncherColors.AccentAmber.copy(alpha = 0.20f) else theme.backgroundElevated.copy(alpha = 0.65f))
                    .border(
                        1.dp,
                        if (active) LauncherColors.AccentAmber else theme.glassBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .consoleClickable { onSelectFilter(filter) }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${filter.label} ($count)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 9.5.sp
                    ),
                    color = if (active) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompanionAchievementRow(
    ach: RaAchievementItem,
    isPinned: Boolean,
    isSpoilerHidden: Boolean,
    hasGuide: Boolean,
    onRevealSpoiler: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenGuide: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val badgeUrl = remember(ach.badgeName, ach.isUnlocked) {
        CompanionDeskResolver.buildRaBadgeUrl(ach.badgeName, ach.isUnlocked)
    }
    val rowBorder = when {
        isPinned -> LauncherColors.FocusCyan.copy(alpha = 0.72f)
        ach.isHardcore -> LauncherColors.AccentAmber.copy(alpha = 0.55f)
        ach.type == RaAchievementType.MISSABLE -> LauncherColors.StatusRed.copy(alpha = 0.50f)
        else -> theme.glassBorder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    ach.isHardcore -> LauncherColors.AccentAmber.copy(alpha = 0.12f)
                    isPinned -> LauncherColors.FocusCyan.copy(alpha = 0.08f)
                    else -> theme.backgroundElevated.copy(alpha = 0.72f)
                }
            )
            .border(1.dp, rowBorder, RoundedCornerShape(9.dp))
            .then(
                if (isSpoilerHidden) Modifier.consoleClickable(onClick = onRevealSpoiler)
                else Modifier
            )
            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 36dp RetroAchievements badge medallion
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (ach.isUnlocked) LauncherColors.AccentAmber.copy(alpha = 0.18f)
                    else Color.Black.copy(alpha = 0.42f)
                )
                .border(
                    1.dp,
                    if (ach.isHardcore) LauncherColors.AccentAmber else theme.glassBorder,
                    RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (ach.isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                contentDescription = null,
                tint = if (ach.isUnlocked) LauncherColors.AccentAmber.copy(alpha = 0.65f) else LauncherColors.TextMuted.copy(alpha = 0.55f),
                modifier = Modifier.size(16.dp)
            )
            if (!badgeUrl.isNullOrBlank()) {
                AsyncImage(
                    model = badgeUrl,
                    contentDescription = ach.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = ach.title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 11.5.sp),
                color = if (ach.isUnlocked) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Type / Status Tags
            val hasTags = isPinned || ach.type != RaAchievementType.STANDARD || ach.isSoftcoreOnly ||
                (hasGuide && !ach.isHardcore && (ach.type == RaAchievementType.MISSABLE || !ach.isUnlocked))
            if (hasTags) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isPinned) DeskChip("PINNED", LauncherColors.FocusCyan)
                    when (ach.type) {
                        RaAchievementType.MISSABLE -> DeskChip("MISSABLE", LauncherColors.StatusRed)
                        RaAchievementType.PROGRESSION -> DeskChip("PROGRESSION", LauncherColors.StatusGreen)
                        RaAchievementType.WIN_CONDITION -> DeskChip("WIN", LauncherColors.AccentAmber)
                        RaAchievementType.STANDARD -> Unit
                    }
                    if (ach.isSoftcoreOnly) DeskChip("SOFTCORE", LauncherColors.AccentAmber)
                    if (hasGuide && !ach.isHardcore && (ach.type == RaAchievementType.MISSABLE || !ach.isUnlocked)) {
                        DeskChip(
                            text = "Guide",
                            tint = LauncherColors.FocusCyan,
                            modifier = Modifier.consoleClickable(onClick = onOpenGuide)
                        )
                    }
                }
            }

            if (isSpoilerHidden) {
                Text(
                    text = "Hidden (Spoiler Guard) — tap to reveal",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = LauncherColors.FocusCyan.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (ach.description.isNotBlank()) {
                Text(
                    text = ach.description,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = LauncherColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (ach.isHardcore) "${ach.points}p★" else "${ach.points}p",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                ),
                color = if (ach.isHardcore) LauncherColors.AccentAmber else LauncherColors.TextMuted
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isPinned) LauncherColors.FocusCyan.copy(alpha = 0.18f) else Color.Transparent)
                    .consoleClickable(onClick = onTogglePin),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = if (isPinned) "Unpin achievement" else "Pin achievement",
                    tint = if (isPinned) LauncherColors.FocusCyan else LauncherColors.TextMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun GuidesTabBody(
    uiState: CompanionUiState,
    accent: Color,
    reduceMotion: Boolean,
    onReload: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onJumpPages: (Int) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val cardBg = if (isOled) Color(0xFF06080C) else theme.glassSurface
    val readerWellBg = if (isOled) Color.Black else Color(0xFF090C11)

    var nightInk by remember(uiState.guideSource?.uri, isOled) { mutableStateOf(isOled) }
    val nightInkFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.88f, 0f, 0f, 0f, 232f,
                    0f, -0.88f, 0f, 0f, 235f,
                    0f, 0f, -0.88f, 0f, 240f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    val textContent = uiState.guideTextContent
    val textLines = remember(textContent) { textContent?.lines().orEmpty() }
    var useMono by remember(uiState.guideSource?.uri, textContent) {
        mutableStateOf(
            CompanionDeskResolver.looksLikeAsciiWalkthrough(
                fileName = uiState.guideSource?.displayName,
                sampleText = textContent.orEmpty()
            )
        )
    }
    var fontScale by remember { mutableStateOf(GuideFontScale.NORMAL) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember(uiState.guideSource?.uri) { mutableStateOf("") }
    val matchingIndices = remember(textLines, findQuery) {
        CompanionDeskResolver.findMatchingGuideLineIndices(textLines, findQuery)
    }
    var matchCursor by remember(findQuery, textLines) { mutableIntStateOf(0) }
    val textListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val formatLabel = when {
        uiState.guideSource?.isPdf == true -> "PDF"
        uiState.guideSource?.displayName?.endsWith(".md", ignoreCase = true) == true -> "MD"
        uiState.guideSource != null -> "TXT"
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Dark Reader Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = uiState.guideSource?.displayName ?: "Manual & Guide",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            formatLabel?.let { fmt ->
                DeskChip(text = fmt, tint = accent)
            }
            if (uiState.guidePdfPage != null) {
                ReaderToolbarPill(
                    label = if (nightInk) "Night Ink" else "Original",
                    active = nightInk,
                    accent = accent,
                    onClick = { nightInk = !nightInk }
                )
            } else if (!textContent.isNullOrBlank()) {
                ReaderToolbarPill(
                    label = if (useMono) "Mono" else "Prose",
                    active = useMono,
                    accent = accent,
                    onClick = { useMono = !useMono }
                )
                ReaderToolbarPill(
                    label = "A-",
                    active = false,
                    accent = accent,
                    onClick = { fontScale = fontScale.smaller() }
                )
                ReaderToolbarPill(
                    label = "A+",
                    active = false,
                    accent = accent,
                    onClick = { fontScale = fontScale.larger() }
                )
                ReaderToolbarPill(
                    label = "Find",
                    active = showFindBar,
                    accent = accent,
                    onClick = { showFindBar = !showFindBar }
                )
            }
            ReaderToolbarPill(
                label = "Reload",
                active = false,
                accent = accent,
                onClick = onReload
            )
        }

        when {
            uiState.isGuideLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ConsolePulsingLoader(accentColor = accent, label = "Loading guide...")
            }
            uiState.guidePdfPage != null -> {
                val page = uiState.guidePdfPage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(readerWellBg)
                        .border(0.8.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = page.bitmap,
                        contentDescription = "Manual page ${page.pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        colorFilter = if (nightInk) nightInkFilter else null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                val pageRatio = if (page.pageCount > 0) (page.pageIndex + 1).toFloat() / page.pageCount.toFloat() else 0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReaderToolbarPill("-5", false, accent, enabled = page.pageIndex > 0) { onJumpPages(-5) }
                    ReaderToolbarPill("◄ Prev", false, accent, enabled = page.pageIndex > 0, onClick = onPrevPage)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "PAGE %02d / %02d", page.pageIndex + 1, page.pageCount),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            ),
                            color = accent,
                            maxLines = 1
                        )
                        ConsoleSegmentedBar(
                            progress = pageRatio,
                            accentColor = accent,
                            segments = 12,
                            height = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ReaderToolbarPill("Next ►", false, accent, enabled = page.pageIndex < page.pageCount - 1, onClick = onNextPage)
                    ReaderToolbarPill("+5", false, accent, enabled = page.pageIndex < page.pageCount - 1) { onJumpPages(5) }
                }
            }
            !textContent.isNullOrBlank() -> {
                if (showFindBar) {
                    val safeMatchIdx = if (matchingIndices.isNotEmpty()) {
                        matchCursor.coerceIn(0, matchingIndices.lastIndex)
                    } else 0
                    fun jumpToMatch(index: Int) {
                        if (matchingIndices.isEmpty()) return
                        val wrapped = (index % matchingIndices.size + matchingIndices.size) % matchingIndices.size
                        matchCursor = wrapped
                        val lineIdx = matchingIndices[wrapped]
                        scope.launch {
                            if (reduceMotion) textListState.scrollToItem(lineIdx)
                            else textListState.animateScrollToItem(lineIdx)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConsoleDarkTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it },
                            placeholder = "Find in guide...",
                            keyboardTitle = "Find in Guide",
                            accentColor = accent,
                            clearable = true,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (matchingIndices.isEmpty()) "0" else "${safeMatchIdx + 1}/${matchingIndices.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = if (matchingIndices.isEmpty()) LauncherColors.TextMuted else accent
                        )
                        ReaderIconPill(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            description = "Previous match",
                            accent = accent,
                            enabled = matchingIndices.isNotEmpty()
                        ) { jumpToMatch(safeMatchIdx - 1) }
                        ReaderIconPill(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            description = "Next match",
                            accent = accent,
                            enabled = matchingIndices.isNotEmpty()
                        ) { jumpToMatch(safeMatchIdx + 1) }
                    }
                }

                val matchLineSet = remember(matchingIndices) { matchingIndices.toSet() }
                val activeMatchLine = matchingIndices.getOrNull(
                    matchCursor.coerceIn(0, (matchingIndices.size - 1).coerceAtLeast(0))
                )
                val scrollProgress by remember(textLines.size) {
                    derivedStateOf {
                        val total = textLines.size
                        if (total <= 1) 1f else {
                            val lastVisible = textListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            ((lastVisible + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(readerWellBg)
                        .border(0.8.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                        .padding(start = 9.dp, top = 7.dp, bottom = 7.dp, end = 4.dp)
                ) {
                    LazyColumn(
                        state = textListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp, end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(textLines) { lineIndex, line ->
                            val isActiveHit = findQuery.isNotBlank() && activeMatchLine == lineIndex
                            val isHit = findQuery.isNotBlank() && lineIndex in matchLineSet
                            val rowMod = if (isActiveHit || isHit) {
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent.copy(alpha = if (isActiveHit) 0.24f else 0.11f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            } else {
                                Modifier.fillMaxWidth()
                            }
                            Text(
                                text = line.ifEmpty { " " },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = if (useMono) CollectorHudMonoFontFamily else CollectorDisplayFontFamily,
                                    fontSize = fontScale.fontSizeSp.sp,
                                    lineHeight = fontScale.lineHeightSp.sp
                                ),
                                color = if (isActiveHit) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.88f),
                                modifier = rowMod
                            )
                        }
                    }
                    ConsoleLazyColumnScrollbar(
                        state = textListState,
                        accentColor = accent,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConsoleSegmentedBar(
                        progress = scrollProgress,
                        accentColor = accent,
                        segments = 18,
                        height = 4.dp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(scrollProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 9.5.sp
                        ),
                        color = LauncherColors.TextSecondary
                    )
                }
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = uiState.guideError ?: "No offline guide loaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun ReaderToolbarPill(
    label: String,
    active: Boolean,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    Box(
        modifier = Modifier
            .clip(ConsolePlateShapes.Chip)
            .background(if (active && enabled) accent.copy(alpha = 0.22f) else theme.surfaceVariant.copy(alpha = if (enabled) 0.9f else 0.4f))
            .border(
                0.8.dp,
                if (active && enabled) accent else theme.glassBorder,
                ConsolePlateShapes.Chip
            )
            .consoleClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = when {
                !enabled -> LauncherColors.TextMuted.copy(alpha = 0.45f)
                active -> accent
                else -> LauncherColors.TextSecondary
            },
            maxLines = 1
        )
    }
}

@Composable
private fun ReaderIconPill(
    icon: ImageVector,
    description: String,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(ConsolePlateShapes.Chip)
            .background(theme.surfaceVariant.copy(alpha = if (enabled) 0.9f else 0.4f))
            .border(0.8.dp, theme.glassBorder, ConsolePlateShapes.Chip)
            .consoleClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) accent else LauncherColors.TextMuted.copy(alpha = 0.45f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SearchTabBody(
    uiState: CompanionUiState,
    accent: Color,
    onQueryChange: (String) -> Unit,
    onSelectResult: (SearchResultItem) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val cardBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color(0xFF06080C) else theme.glassSurface
    var activeFilter by remember { mutableStateOf(CompanionSearchFilter.ALL) }
    val filteredResults = remember(uiState.searchResults, activeFilter) {
        CompanionDeskResolver.filterSearchResults(uiState.searchResults, activeFilter)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        ConsoleDarkTextField(
            value = uiState.searchQuery,
            onValueChange = onQueryChange,
            placeholder = "Search games, systems, apps...",
            keyboardTitle = "Search Library & Apps",
            accentColor = accent,
            clearable = true,
            leading = {
                Icon(Icons.Rounded.Search, null, tint = accent, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompanionSearchFilter.entries.forEach { filter ->
                val selected = filter == activeFilter
                Box(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Chip)
                        .background(if (selected) accent.copy(alpha = 0.20f) else theme.backgroundElevated.copy(alpha = 0.7f))
                        .border(1.dp, if (selected) accent else theme.glassBorder, ConsolePlateShapes.Chip)
                        .consoleClickable { activeFilter = filter }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) accent else LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = String.format(Locale.US, "%02d", filteredResults.size),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                color = LauncherColors.TextMuted
            )
        }

        if (filteredResults.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No matching items.", style = MaterialTheme.typography.bodySmall, color = LauncherColors.TextMuted)
            }
        } else {
            val searchListState = rememberLazyListState()
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = searchListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 20.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(filteredResults, key = { it.id }) { item ->
                        SearchResultRow(item = item, onClick = { onSelectResult(item) })
                    }
                }
                ConsoleLazyColumnScrollbar(
                    state = searchListState,
                    accentColor = accent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun NotesTabBody(
    uiState: CompanionUiState,
    accent: Color,
    onSaveNotes: (String) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val cardBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color(0xFF06080C) else theme.glassSurface
    var draft by remember(uiState.notesTargetGameId, uiState.currentGameNotes) {
        mutableStateOf(uiState.currentGameNotes)
    }
    val isDirty = uiState.notesTargetGameId != null && draft != uiState.currentGameNotes

    val latestDraft by rememberUpdatedState(draft)
    val latestSaved by rememberUpdatedState(uiState.currentGameNotes)
    val latestTargetId by rememberUpdatedState(uiState.notesTargetGameId)
    val latestOnSave by rememberUpdatedState(onSaveNotes)

    DisposableEffect(uiState.notesTargetGameId) {
        onDispose {
            if (latestTargetId != null && latestDraft != latestSaved) {
                latestOnSave(latestDraft)
            }
        }
    }

    val quickTags = remember {
        listOf("Password: ", "Objective: ", "Coords: ", "[ ] ")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.activeSession?.gameTitle ?: uiState.focusedPreview?.title ?: "Game Scratchpad",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (uiState.notesTargetGameId != null) {
                val statusColor = if (isDirty) LauncherColors.AccentAmber else LauncherColors.StatusGreen
                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Badge)
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(0.8.dp, statusColor.copy(alpha = 0.50f), ConsolePlateShapes.Badge)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(statusColor))
                    Text(
                        text = if (isDirty) "UNSAVED" else "SAVED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = statusColor
                    )
                }
                if (isDirty) {
                    ReaderToolbarPill("Revert", false, LauncherColors.TextSecondary) {
                        draft = uiState.currentGameNotes
                    }
                }
                ReaderToolbarPill(
                    label = "Save",
                    active = isDirty,
                    accent = accent,
                    enabled = true
                ) { onSaveNotes(draft) }
            }
        }

        if (uiState.notesTargetGameId == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Focus or launch a library game to keep passwords, map clues, or checklists saved here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        } else {
            // 1-touch quick-insert field notebook tags
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                quickTags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(theme.surfaceVariant)
                            .border(0.8.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                            .consoleClickable {
                                draft = when {
                                    draft.isEmpty() || draft.endsWith("\n") -> draft + tag
                                    else -> "$draft\n$tag"
                                }
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = tag.trim(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
            }

            ConsoleDarkTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = "Write passwords, clues, or reminders...",
                keyboardTitle = "Game Notes",
                keyboardMode = com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardInputMode.NOTES,
                accentColor = accent,
                singleLine = false,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = LauncherColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun QuickControlsTabBody(
    uiState: CompanionUiState,
    accent: Color,
    onSelectHub: (LauncherHub) -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onToggleQuickPanel: () -> Unit,
    onSleepCompanion: () -> Unit,
    onSurpriseMe: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val cardBg = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) Color(0xFF06080C) else theme.glassSurface
    val quickScrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(quickScrollState)
                .padding(end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        // Brightness & Media Volume Machined Sliders
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cardBg)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("BRIGHTNESS", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextSecondary)
                Text(
                    text = "${(uiState.systemStatus.brightnessFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }
            ConsoleMechanicalSlider(
                value = uiState.systemStatus.brightnessFraction,
                onValueChange = onBrightnessChange,
                accentColor = accent
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MEDIA VOLUME", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextSecondary)
                Text(
                    text = "${(uiState.systemStatus.mediaVolumeFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }
            ConsoleMechanicalSlider(
                value = uiState.systemStatus.mediaVolumeFraction,
                onValueChange = onVolumeChange,
                accentColor = accent
            )
        }

        // 2×3 Hub Matrix with per-hub accent LEDs and icons
        val hubs = LauncherHub.entries
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            hubs.chunked(3).forEach { rowHubs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowHubs.forEach { hub ->
                        val selected = hub == uiState.activeHub
                        val thisAccent = ConsolePlatformPalette.forHub(hub).primaryAccent
                        val (icon, label) = when (hub) {
                            LauncherHub.LIBRARY -> Icons.Rounded.SportsEsports to "Library"
                            LauncherHub.APPS -> Icons.Rounded.Apps to "Apps"
                            LauncherHub.ROMM -> Icons.Rounded.Cloud to "RomM"
                            LauncherHub.RETRO_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents to "Trophies"
                            LauncherHub.DOWNLOADS -> Icons.Rounded.Download to "Downloads"
                            LauncherHub.SETTINGS -> Icons.Rounded.Settings to "Settings"
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) thisAccent.copy(alpha = 0.22f) else cardBg)
                                .border(
                                    1.dp,
                                    if (selected) thisAccent else theme.glassBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .consoleClickable { onSelectHub(hub) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) thisAccent else thisAccent.copy(alpha = 0.35f))
                            )
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (selected) thisAccent else LauncherColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Hardware Utility Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            DeskActionPill(Icons.Rounded.Wifi, "Wi-Fi", uiState.systemStatus.isWifiConnected, accent, onOpenWifi, Modifier.weight(1f))
            DeskActionPill(Icons.Rounded.Bluetooth, "BT", uiState.systemStatus.isBluetoothEnabled, accent, onOpenBluetooth, Modifier.weight(1f))
            DeskActionPill(Icons.Rounded.Tune, if (uiState.isQuickPanelOpen) "Close" else "Blade", uiState.isQuickPanelOpen, accent, onToggleQuickPanel, Modifier.weight(1f))
            if (uiState.canManualSleepCompanion) {
                DeskActionPill(Icons.Rounded.Bedtime, "Sleep", false, accent, onSleepCompanion, Modifier.weight(1f))
            } else {
                DeskActionPill(Icons.Rounded.Shuffle, "Random", false, accent, onSurpriseMe, Modifier.weight(1f))
            }
            DeskActionPill(Icons.Rounded.Settings, "Sys", false, accent, onOpenSystemSettings, Modifier.weight(1f))
        }
        }
        ConsoleScrollStateScrollbar(
            state = quickScrollState,
            accentColor = accent,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun DeskChip(text: String, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(ConsolePlateShapes.Badge)
            .background(tint.copy(alpha = 0.14f))
            .border(0.8.dp, tint.copy(alpha = 0.42f), ConsolePlateShapes.Badge)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DeskActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Row(
        modifier = modifier
            .clip(ConsolePlateShapes.Control)
            .background(if (active) accentColor.copy(alpha = 0.20f) else theme.glassSurface)
            .border(1.dp, if (active) accentColor else theme.glassBorder, ConsolePlateShapes.Control)
            .consoleClickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .padding(end = 3.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(LauncherColors.StatusGreen)
            )
        }
        Icon(icon, contentDescription = label, tint = if (active) accentColor else LauncherColors.TextSecondary, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = if (active) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CompanionVitalsStrip(
    hubLabel: String,
    clockText: String,
    batteryPercent: Int,
    isCharging: Boolean,
    accent: Color
) {
    val batteryColor = when {
        isCharging -> LauncherColors.StatusGreen
        batteryPercent <= 15 -> LauncherColors.StatusRed
        batteryPercent <= 25 -> LauncherColors.AccentAmber
        else -> LauncherColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = hubLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                ),
                color = LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = clockText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = LauncherColors.TextPrimary.copy(alpha = 0.85f),
                maxLines = 1
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = "Battery",
                    tint = batteryColor,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (batteryPercent > 0) "$batteryPercent%" else "--%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp
                    ),
                    color = batteryColor,
                    maxLines = 1
                )
            }
        }
    }
}

