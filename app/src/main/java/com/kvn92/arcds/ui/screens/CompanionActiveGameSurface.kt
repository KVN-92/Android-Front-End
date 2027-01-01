package com.kvn92.arcds.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.shizuku.TrackedEmulatorSession
import com.kvn92.arcds.data.model.CompanionDeskResolver
import com.kvn92.arcds.data.model.CompanionGameTab
import com.kvn92.arcds.data.model.CompanionTimerEngine
import com.kvn92.arcds.data.model.CompanionTrophyFilter
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ConsolePulsingLoader
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.CompanionUiState
import kotlinx.coroutines.delay

/**
 * Actions for the Active-Game Companion View on Screen 2 during single-screen gameplay.
 */
data class CompanionActiveGameActions(
    val onSelectTab: (CompanionGameTab) -> Unit = {},
    val onSelectRaFilter: (CompanionTrophyFilter) -> Unit = {},
    val onTogglePinRaAchievement: (String) -> Unit = {},
    val onRefreshRaChecklist: () -> Unit = {},
    val onToggleStopwatchPause: () -> Unit = {},
    val onResetStopwatch: () -> Unit = {},
    val onStartCountdownPreset: (Int) -> Unit = {},
    val onToggleCountdownPause: () -> Unit = {},
    val onResetCountdown: () -> Unit = {},
    val onDismissCountdownAlarm: () -> Unit = {},
    val onCloseRunningEmulator: () -> Unit = {},
    val onSleepCompanion: () -> Unit = {}
)

/**
 * Active-Game Companion View rendered on Screen 2 while playing a single-screen game on Top:
 * - Achievements tab: full-height scrollable checklist, filter chips, Offline pill, 5s refresh cooldown,
 *   tap to Pin (no Shizuku bar here so RA gets maximum vertical space).
 * - Clock & Timer tab: low-glare OLED clock, live Session Stopwatch, 15/30/60m Countdown Timer,
 *   and optional Shizuku 2-tap Close Emulator strip placed ONLY in this tab.
 * - Sleep tab: 1-tap pure black OLED curtain.
 */
@Composable
fun CompanionActiveGameSurface(
    uiState: CompanionUiState,
    accent: Color,
    actions: CompanionActiveGameActions,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 36.dp, bottom = 12.dp)
            .testTag("companion_active_game_surface"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Unboxed Underline Tabs with 48.dp touch targets
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompanionGameTab.entries.forEach { tab ->
                    val selected = tab == uiState.activeGameTab && tab != CompanionGameTab.SLEEP
                    val icon = when (tab) {
                        CompanionGameTab.ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
                        CompanionGameTab.CLOCK_TIMER -> Icons.Rounded.Schedule
                        CompanionGameTab.SLEEP -> Icons.Rounded.Bedtime
                    }
                    val tabAccent = when (tab) {
                        CompanionGameTab.ACHIEVEMENTS -> LauncherColors.AccentAmber
                        CompanionGameTab.CLOCK_TIMER -> accent
                        CompanionGameTab.SLEEP -> theme.textSecondary
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .consoleClickable { actions.onSelectTab(tab) }
                            .padding(top = 6.dp)
                            .testTag("companion_game_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = if (selected) tabAccent else theme.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (selected) theme.textStrong else theme.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(if (selected) 2.5.dp else 0.dp)
                                .background(if (selected) tabAccent else Color.Transparent)
                        )
                    }
                }
            }
            com.kvn92.arcds.ui.components.ConsoleHairlineDivider()
        }

        if (uiState.countdownAlarmPulseActive) {
            CompanionCountdownAlarmBanner(
                onDismiss = actions.onDismissCountdownAlarm
            )
        }

        when (uiState.activeGameTab) {
            CompanionGameTab.ACHIEVEMENTS -> ActiveGameAchievementsTab(
                uiState = uiState,
                accent = accent,
                onSelectFilter = actions.onSelectRaFilter,
                onTogglePin = actions.onTogglePinRaAchievement,
                onRefresh = actions.onRefreshRaChecklist,
                modifier = Modifier.weight(1f)
            )
            CompanionGameTab.CLOCK_TIMER,
            CompanionGameTab.SLEEP -> ActiveGameClockAndTimerTab(
                uiState = uiState,
                accent = accent,
                actions = actions,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ActiveGameAchievementsTab(
    uiState: CompanionUiState,
    accent: Color,
    onSelectFilter: (CompanionTrophyFilter) -> Unit,
    onTogglePin: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val checklist = uiState.activeGameRaChecklist
    val filters = remember {
        listOf(
            CompanionTrophyFilter.ALL,
            CompanionTrophyFilter.LOCKED,
            CompanionTrophyFilter.UNLOCKED,
            CompanionTrophyFilter.PINNED
        )
    }
    val filteredItems = remember(checklist, uiState.activeGameRaFilter, uiState.activeGameRaPinnedIds) {
        checklist?.let {
            CompanionDeskResolver.filterAchievements(
                items = it.achievements,
                filter = uiState.activeGameRaFilter,
                pinnedIds = uiState.activeGameRaPinnedIds
            )
        }.orEmpty()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("companion_game_achievements_tab"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(filters, key = { it.name }) { filter ->
                        val selected = filter == uiState.activeGameRaFilter
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .consoleClickable { onSelectFilter(filter) }
                                .padding(top = 4.dp)
                                .testTag("companion_active_ra_filter_${filter.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (selected) theme.textStrong else theme.textMuted,
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 26.dp else 0.dp)
                                    .height(2.5.dp)
                                    .background(if (selected) LauncherColors.AccentAmber else Color.Transparent)
                            )
                        }
                    }
                }

                if (uiState.activeGameRaOffline) {
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .background(LauncherColors.AccentAmber.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("companion_active_ra_offline_pill"),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Offline cached achievements",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Offline",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = LauncherColors.AccentAmber
                        )
                    }
                }

                val cooldown = uiState.activeGameRaRefreshCooldownSec
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ConsolePlateShapes.Chip)
                        .background(if (cooldown > 0) Color.Transparent else accent.copy(alpha = 0.14f))
                        .consoleClickable { if (cooldown == 0) onRefresh() }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("companion_active_ra_refresh_button"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh achievements",
                        tint = if (cooldown > 0) theme.textMuted else accent,
                        modifier = Modifier.size(16.dp)
                    )
                    if (cooldown > 0) {
                        Text(
                            text = "${cooldown}s",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = theme.textMuted
                        )
                    }
                }
            }
            com.kvn92.arcds.ui.components.ConsoleHairlineDivider()
        }

        if (uiState.activeGameRaLoading && checklist == null) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                ConsolePulsingLoader(accentColor = LauncherColors.AccentAmber)
            }
        } else if (filteredItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = if (checklist == null) {
                        "No RetroAchievements checklist linked for ${uiState.activeGameTitle ?: "this game"}."
                    } else {
                        "No achievements in this filter."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(bottom = 6.dp)
            ) {
                items(filteredItems, key = { it.id }) { ach ->
                    val isPinned = ach.id in uiState.activeGameRaPinnedIds
                    val tint = when {
                        ach.isHardcore -> LauncherColors.AccentAmber
                        ach.isSoftcoreOnly -> LauncherColors.FocusCyan
                        else -> theme.textMuted
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("companion_active_ach_${ach.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .then(
                                    if (isPinned) {
                                        Modifier.background(
                                            Brush.horizontalGradient(
                                                0.0f to LauncherColors.FocusCyan.copy(alpha = if (theme.isLight) 0.10f else 0.14f),
                                                0.75f to Color.Transparent
                                            )
                                        )
                                    } else Modifier
                                )
                                .consoleClickable { onTogglePin(ach.id) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Rounded.EmojiEvents,
                                contentDescription = if (isPinned) "Pinned achievement" else "Achievement",
                                tint = if (isPinned) LauncherColors.FocusCyan else tint,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ach.title,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = theme.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Clip
                                )
                                if (ach.description.isNotBlank()) {
                                    Text(
                                        text = ach.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = theme.textSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }
                            Text(
                                text = "${ach.points}p",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = tint
                            )
                        }
                        com.kvn92.arcds.ui.components.ConsoleHairlineDivider(insetStart = 38.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveGameClockAndTimerTab(
    uiState: CompanionUiState,
    accent: Color,
    actions: CompanionActiveGameActions,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val timer = uiState.timerSnapshot

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("companion_game_clock_timer_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Low-glare Clock + Active Game Header (adapts cleanly to Light/Dark/OLED)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (theme.isLight) theme.cardSurfaceStrong else Color.Black.copy(alpha = 0.65f))
                .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.activeGameTitle ?: "Playing Game",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                uiState.activeGameEmulatorLabel?.takeIf { it.isNotBlank() }?.let { emu ->
                    Text(
                        text = emu,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = LauncherColors.TextMuted,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = uiState.systemStatus.clockText,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextPrimary.copy(alpha = 0.90f)
            )
        }

        // Session Stopwatch + Countdown Timer side by side
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live Session Stopwatch
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.glassSurfaceStrong.copy(alpha = 0.72f))
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "SESSION STOPWATCH",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        letterSpacing = 0.8.sp
                    ),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = CompanionTimerEngine.formatDurationHms(timer.stopwatchElapsedMs),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (timer.stopwatchRunning) accent else LauncherColors.TextSecondary,
                    modifier = Modifier.testTag("companion_stopwatch_display")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimerControlButton(
                        icon = if (timer.stopwatchRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        label = if (timer.stopwatchRunning) "Pause" else "Resume",
                        tint = accent,
                        onClick = actions.onToggleStopwatchPause,
                        testTag = "companion_stopwatch_toggle",
                        modifier = Modifier.weight(1f)
                    )
                    TimerControlButton(
                        icon = Icons.Rounded.Replay,
                        label = "Reset",
                        tint = LauncherColors.TextSecondary,
                        onClick = actions.onResetStopwatch,
                        testTag = "companion_stopwatch_reset"
                    )
                }
            }

            // Quick Countdown Timer (15m / 30m / 60m)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.glassSurfaceStrong.copy(alpha = 0.72f))
                    .border(
                        1.dp,
                        if (timer.hasActiveCountdown) LauncherColors.AccentAmber.copy(alpha = 0.55f) else theme.glassBorder,
                        RoundedCornerShape(14.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "COUNTDOWN TIMER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        letterSpacing = 0.8.sp
                    ),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = if (timer.hasActiveCountdown) {
                        CompanionTimerEngine.formatDurationHms(timer.countdownRemainingMs)
                    } else {
                        "00:00"
                    },
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (timer.countdownRunning) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                    modifier = Modifier.testTag("companion_countdown_display")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompanionTimerEngine.QUICK_PRESET_MINUTES.forEach { mins ->
                        val activePreset = timer.countdownPresetMinutes == mins && timer.hasActiveCountdown
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(ConsolePlateShapes.Chip)
                                .background(
                                    if (activePreset) LauncherColors.AccentAmber.copy(alpha = 0.26f)
                                    else theme.glassSurface
                                )
                                .border(
                                    1.dp,
                                    if (activePreset) LauncherColors.AccentAmber else theme.glassBorder,
                                    ConsolePlateShapes.Chip
                                )
                                .consoleClickable { actions.onStartCountdownPreset(mins) }
                                .padding(vertical = 8.dp)
                                .testTag("companion_countdown_preset_${mins}m"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${mins}m",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (activePreset) LauncherColors.AccentAmber else LauncherColors.TextPrimary
                            )
                        }
                    }
                    if (timer.hasActiveCountdown) {
                        TimerControlButton(
                            icon = Icons.Rounded.Replay,
                            label = null,
                            tint = LauncherColors.TextSecondary,
                            onClick = actions.onResetCountdown,
                            testTag = "companion_countdown_reset"
                        )
                    }
                }
            }
        }

        // Shizuku 2-tap Close Emulator strip lives ONLY here inside Clock & Timer tab
        val runningSession = uiState.activeRunningEmulator
        if (uiState.canManualCloseEmulator && runningSession != null) {
            ActiveGameShizukuCloseStrip(
                session = runningSession,
                accent = accent,
                onConfirmClose = actions.onCloseRunningEmulator
            )
        }
    }
}

@Composable
private fun TimerControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(ConsolePlateShapes.Chip)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.55f), ConsolePlateShapes.Chip)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = label ?: "Timer action", tint = tint, modifier = Modifier.size(16.dp))
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = LauncherColors.TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActiveGameShizukuCloseStrip(
    session: TrackedEmulatorSession,
    accent: Color,
    onConfirmClose: () -> Unit
) {
    var armedClose by remember(session.packageName, session.launchedAtMs) { mutableStateOf(false) }
    var armedSecondsLeft by remember(session.packageName, session.launchedAtMs) { mutableIntStateOf(0) }

    LaunchedEffect(armedClose) {
        if (!armedClose) return@LaunchedEffect
        for (sec in 4 downTo 1) {
            armedSecondsLeft = sec
            delay(1_000L)
        }
        armedClose = false
        armedSecondsLeft = 0
    }

    val closeTint = if (armedClose) LauncherColors.StatusRed else LauncherColors.AccentAmber
    val closeBg = if (armedClose) LauncherColors.StatusRed.copy(alpha = 0.24f) else LauncherColors.Surface.copy(alpha = 0.90f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(LauncherColors.BackgroundElevated.copy(alpha = 0.92f))
            .border(1.dp, accent.copy(alpha = 0.42f), ConsolePlateShapes.Banner)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("companion_live_emulator_strip"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(LauncherColors.StatusGreen)
        )
        Text(
            text = "${session.displayName} • LIVE",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = LauncherColors.StatusGreen,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(ConsolePlateShapes.Chip)
                .background(closeBg)
                .border(1.2.dp, closeTint.copy(alpha = 0.85f), ConsolePlateShapes.Chip)
                .consoleClickable {
                    if (armedClose) {
                        armedClose = false
                        onConfirmClose()
                    } else {
                        armedClose = true
                    }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("companion_close_emulator_button"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = "Close Emulator",
                tint = closeTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (armedClose) "Tap Again (${armedSecondsLeft}s)" else "Close Emulator",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = closeTint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompanionCountdownAlarmBanner(
    onDismiss: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "countdownAlarmPulse")
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "countdownAlarmAlpha"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(LauncherColors.AccentAmber.copy(alpha = 0.22f * glowAlpha))
            .border(1.5.dp, LauncherColors.AccentAmber.copy(alpha = glowAlpha), RoundedCornerShape(12.dp))
            .consoleClickable(onClick = onDismiss)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("companion_countdown_alarm_banner"),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Alarm,
            contentDescription = "Timer finished",
            tint = LauncherColors.AccentAmber,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = "Countdown Complete • Tap to Dismiss",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = LauncherColors.TextPrimary
        )
    }
}

/**
 * Pure-black OLED sleep curtain during active single-screen gameplay.
 * Briefly shows a gentle breathing glow card if a Countdown Timer completes while sleeping.
 */
@Composable
fun CompanionSleepCurtain(
    alarmPulseActive: Boolean,
    onWake: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .consoleClickable(onClick = onWake)
            .testTag("companion_sleep_curtain"),
        contentAlignment = Alignment.Center
    ) {
        if (alarmPulseActive) {
            val infinite = rememberInfiniteTransition(label = "sleepCountdownPulse")
            val pulseAlpha by infinite.animateFloat(
                initialValue = 0.28f,
                targetValue = 0.82f,
                animationSpec = infiniteRepeatable(tween(1_000), RepeatMode.Reverse),
                label = "sleepPulseAlpha"
            )
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.radialGradient(
                            listOf(
                                LauncherColors.AccentAmber.copy(alpha = 0.22f * pulseAlpha),
                                Color.Black
                            )
                        )
                    )
                    .border(1.5.dp, LauncherColors.AccentAmber.copy(alpha = pulseAlpha), RoundedCornerShape(18.dp))
                    .padding(horizontal = 28.dp, vertical = 20.dp)
                    .testTag("companion_sleep_alarm_pulse"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = "Countdown timer complete",
                    tint = LauncherColors.AccentAmber.copy(alpha = pulseAlpha),
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "Timer Complete",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary.copy(alpha = 0.90f)
                )
                Text(
                    text = "Tap anywhere to wake Companion",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
            }
        }
    }
}
