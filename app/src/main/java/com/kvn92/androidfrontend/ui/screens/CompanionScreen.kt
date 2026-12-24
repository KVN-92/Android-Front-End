package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.CompanionTab
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.ui.components.SearchResultRow
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.viewmodel.CompanionUiState
import kotlinx.coroutines.delay

/**
 * Shared Personal Tactile Desk rendered 1:1 on BOTH:
 * 1) Real secondary display (AYN Thor via CompanionActivity / CompanionPresentation)
 * 2) Middle 3.92" 31:27 pane of portrait-mode dual-screen phone simulator
 *
 * Pass 4A upgrades Screen 2 into a live In-Game Companion with 6 touch-friendly tabs:
 * Desk, Trophies (RA checklist), Guide (PDF/TXT/MD), Search, Notes, and Quick Controls.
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
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val hubStyle = ConsolePlatformPalette.forHub(uiState.activeHub)
    val accent by animateColorAsState(
        targetValue = hubStyle.primaryAccent,
        animationSpec = tween(260),
        label = "companionAccent"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) 0.06f else 0.14f),
                        theme.backgroundElevated,
                        theme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Live In-Game Banner when a game or app is running on Screen 1
            uiState.activeSession?.let { session ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LauncherColors.StatusGreen.copy(alpha = 0.12f))
                        .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(LauncherColors.StatusGreen)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.gameTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${session.emulatorLabel ?: "Active"} • ${uiState.activeSessionElapsedLabel.ifBlank { "00:00" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.StatusGreen
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.canManualSleepCompanion) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LauncherColors.GlassSurfaceStrong)
                                    .border(1.dp, LauncherColors.TextSecondary.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                    .clickable(onClick = onSleepCompanion)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Bedtime, "Sleep screen", tint = LauncherColors.TextSecondary, modifier = Modifier.size(12.dp))
                                Text(
                                    text = if (uiState.companionDimMode == CompanionGameDimMode.BLACKOUT) "Blackout" else "Dim",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextSecondary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(LauncherColors.GlassSurfaceStrong)
                                .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                .clickable(onClick = onReturnHome)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Home, "Return Home", tint = LauncherColors.StatusGreen, modifier = Modifier.size(13.dp))
                            Text("Home", style = MaterialTheme.typography.labelSmall, color = LauncherColors.StatusGreen)
                        }
                    }
                }
            }

            // Main Tab Body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (uiState.activeTab) {
                    CompanionTab.INSPECTOR -> InspectorTabBody(
                        uiState = uiState,
                        accent = accent,
                        secondaryAccent = hubStyle.secondaryAccent,
                        monogram = hubStyle.monogram,
                        onLaunchFocused = onLaunchFocused,
                        onOpenOptions = onOpenFocusedGameMenu,
                        onSurpriseMe = onSurpriseMe
                    )
                    CompanionTab.TROPHIES -> TrophiesTabBody(
                        uiState = uiState,
                        accent = accent,
                        onRefresh = onRefreshChecklist
                    )
                    CompanionTab.GUIDES -> GuidesTabBody(
                        uiState = uiState,
                        accent = accent,
                        onReload = onReloadGuide,
                        onPrevPage = onPrevGuidePage,
                        onNextPage = onNextGuidePage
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
                        onOpenSystemSettings = onOpenSystemSettings,
                        onVolumeChange = onVolumeChange,
                        onBrightnessChange = onBrightnessChange
                    )
                }
            }

            // Compact Bottom Mode Switcher Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompanionTab.entries.forEach { tab ->
                    val selected = tab == uiState.activeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else LauncherColors.GlassSurface)
                            .border(
                                width = 1.dp,
                                color = if (selected) accent else LauncherColors.GlassBorder,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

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
                    .background(
                        if (isBlackout) Color.Black else Color.Black.copy(alpha = 0.86f)
                    )
                    .clickable(onClick = onWakeCompanion),
                contentAlignment = Alignment.Center
            ) {
                val hintAlpha = if (isBlackout && !showBlackoutHint) 0f else 1f
                Text(
                    text = if (isBlackout) {
                        "Bottom screen blackout • Tap anywhere to wake"
                    } else {
                        "${uiState.activeSession?.gameTitle ?: "In Game"} • Tap anywhere to wake Companion"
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspectorTabBody(
    uiState: CompanionUiState,
    accent: Color,
    secondaryAccent: Color,
    monogram: String,
    onLaunchFocused: () -> Unit,
    onOpenOptions: () -> Unit,
    onSurpriseMe: () -> Unit
) {
    val preview = uiState.focusedPreview
    var showSnap by remember(preview?.gameId, preview?.screenshotUrl) { mutableStateOf(false) }
    val displayArtUrl = if (showSnap && !preview?.screenshotUrl.isNullOrBlank()) {
        preview?.screenshotUrl
    } else {
        preview?.artUrl
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(LauncherColors.GlassSurface)
                .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(66.dp)
                            .height(86.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), LauncherColors.SurfaceVariant))
                            )
                            .border(1.dp, LauncherColors.GlassRimLight, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!displayArtUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = displayArtUrl,
                                contentDescription = preview?.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (preview?.badgeText ?: monogram).take(4),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                color = accent.copy(alpha = 0.85f)
                            )
                        }
                    }

                    if (!preview?.screenshotUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(LauncherColors.SurfaceVariant)
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .clickable { showSnap = !showSnap }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (showSnap) "Snap" else "Cover",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (!preview?.clearLogoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = preview?.clearLogoUrl,
                                    contentDescription = preview?.title,
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .height(28.dp)
                                        .fillMaxWidth(0.85f)
                                )
                            } else {
                                Text(preview?.title ?: "Ready", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(LauncherColors.SurfaceVariant)
                                    .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(badge, style = MaterialTheme.typography.labelSmall, color = LauncherColors.AccentAmber)
                            }
                        }
                    }

                    Text(
                        text = preview?.description ?: "Screen 2 acts as your personal control desk while physical gamepad focus glides across Screen 1.",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                        preview?.rating?.takeIf { it > 0f }?.let { rating ->
                            DeskChip(
                                text = "★ ${String.format(java.util.Locale.US, "%.1f", rating)}",
                                tint = LauncherColors.AccentAmber
                            )
                        }
                        preview?.genre?.takeIf { it.isNotBlank() }?.let { genre ->
                            DeskChip(text = genre, tint = accent)
                        }
                        (preview?.developer?.takeIf { it.isNotBlank() }
                            ?: preview?.publisher?.takeIf { it.isNotBlank() })?.let { studio ->
                            DeskChip(text = studio, tint = LauncherColors.TextSecondary)
                        }
                        preview?.players?.takeIf { it.isNotBlank() }?.let { players ->
                            val label = if (players.all(Char::isDigit)) "${players}P" else players
                            DeskChip(text = label, tint = LauncherColors.TextSecondary)
                        }
                        preview?.emulatorLabel?.let { DeskChip(text = it, tint = accent) }
                        preview?.achievementLabel?.let { DeskChip(text = it, tint = LauncherColors.AccentAmber) }
                        val mins = preview?.playTimeMinutes ?: 0
                        if (mins > 0) {
                            val h = mins / 60
                            val m = mins % 60
                            DeskChip(text = if (h > 0) "${h}h ${m}m" else "${m}m", tint = LauncherColors.TextPrimary)
                        }
                    }
                }
            }

            // RetroAchievements Profile Ticker
            uiState.raProfileFeed?.let { ra ->
                val rankPart = ra.rank?.let { " • #$it" }.orEmpty()
                val latestAch = ra.recentAchievements.firstOrNull()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(LauncherColors.BackgroundElevated.copy(alpha = 0.85f))
                        .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.EmojiEvents, null, tint = LauncherColors.AccentAmber, modifier = Modifier.size(14.dp))
                        Text("${ra.username} • ${ra.totalPoints} pts$rankPart", style = MaterialTheme.typography.labelSmall, color = LauncherColors.AccentAmber)
                    }
                    Text(
                        text = latestAch?.let { "${it.title} (${it.points}p)" } ?: ra.motto.ifBlank { "Synced" },
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            if (preview?.canLaunch == true) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.horizontalGradient(listOf(accent, secondaryAccent)))
                            .clickable(onClick = onLaunchFocused)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (preview.isCloudOnlyRom) Icons.Rounded.CloudDownload else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = LauncherColors.Background,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = if (preview.isCloudOnlyRom) " Download & Play" else " Open / Launch",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = LauncherColors.Background
                        )
                    }
                    if (!preview.gameId.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(LauncherColors.SurfaceVariant)
                                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenOptions)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Options", style = MaterialTheme.typography.labelMedium, color = accent)
                        }
                    }
                    if (preview.hub == LauncherHub.LIBRARY) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(LauncherColors.SurfaceVariant)
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onSurpriseMe)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Random", style = MaterialTheme.typography.labelMedium, color = accent)
                        }
                    }
                }
            } else if (preview?.hub == LauncherHub.LIBRARY) {
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LauncherColors.SurfaceVariant)
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onSurpriseMe)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Surprise Me", style = MaterialTheme.typography.labelMedium, color = accent)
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
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(LauncherColors.GlassSurface)
            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.activeChecklist?.gameTitle ?: "Achievement Checklist",
                    style = MaterialTheme.typography.titleSmall,
                    color = LauncherColors.AccentAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                uiState.activeChecklist?.let { cl ->
                    val suffix = buildString {
                        if (cl.matchSource.isNotBlank()) append(" • ${cl.matchSource}")
                        if (cl.isFromCache) append(" • Offline cache")
                    }
                    Text(
                        text = "${cl.unlockedCount}/${cl.totalCount} unlocked • ${cl.earnedPoints}/${cl.totalPoints} pts$suffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onRefresh)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = accent, modifier = Modifier.size(13.dp))
                Text("Refresh", style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }

        when {
            uiState.isChecklistLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LauncherColors.AccentAmber, modifier = Modifier.size(28.dp))
            }
            !uiState.checklistError.isNullOrBlank() -> Text(
                text = uiState.checklistError,
                style = MaterialTheme.typography.bodySmall,
                color = LauncherColors.TextMuted
            )
            uiState.activeChecklist == null -> Text(
                text = "Tap Refresh to match the current game with RetroAchievements and load its trophy checklist.",
                style = MaterialTheme.typography.bodySmall,
                color = LauncherColors.TextMuted
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(uiState.activeChecklist.achievements, key = { it.id }) { ach ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (ach.isUnlocked) LauncherColors.AccentAmber.copy(alpha = 0.12f)
                                else LauncherColors.BackgroundElevated.copy(alpha = 0.72f)
                            )
                            .border(
                                1.dp,
                                if (ach.isUnlocked) LauncherColors.AccentAmber.copy(alpha = 0.5f) else LauncherColors.GlassBorder,
                                RoundedCornerShape(9.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (ach.isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (ach.isUnlocked) LauncherColors.AccentAmber else LauncherColors.TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ach.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ach.isUnlocked) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (ach.description.isNotBlank()) {
                                Text(
                                    text = ach.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = if (ach.isHardcore) "${ach.points}p★" else "${ach.points}p",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ach.isUnlocked) LauncherColors.AccentAmber else LauncherColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidesTabBody(
    uiState: CompanionUiState,
    accent: Color,
    onReload: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(LauncherColors.GlassSurface)
            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = uiState.guideSource?.displayName ?: "Manual & Guide",
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onReload) { Text("Reload", style = MaterialTheme.typography.labelSmall) }
        }

        when {
            uiState.isGuideLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp))
            }
            uiState.guidePdfPage != null -> {
                val page = uiState.guidePdfPage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                ) {
                    Image(
                        bitmap = page.bitmap,
                        contentDescription = "Manual page ${page.pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onPrevPage, enabled = page.pageIndex > 0) { Text("Prev") }
                    Text("Page ${page.pageIndex + 1} / ${page.pageCount}", style = MaterialTheme.typography.labelSmall, color = accent)
                    TextButton(onClick = onNextPage, enabled = page.pageIndex < page.pageCount - 1) { Text("Next") }
                }
            }
            !uiState.guideTextContent.isNullOrBlank() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(4.dp)
                ) {
                    Text(
                        text = uiState.guideTextContent,
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextPrimary
                    )
                }
            }
            else -> Text(
                text = uiState.guideError ?: "No offline guide loaded.",
                style = MaterialTheme.typography.bodySmall,
                color = LauncherColors.TextMuted
            )
        }
    }
}

@Composable
private fun SearchTabBody(
    uiState: CompanionUiState,
    accent: Color,
    onQueryChange: (String) -> Unit,
    onSelectResult: (SearchResultItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(LauncherColors.GlassSurface)
            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onQueryChange,
            placeholder = { Text("Search games, consoles, apps...", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (uiState.searchResults.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No matching items.", style = MaterialTheme.typography.bodySmall, color = LauncherColors.TextMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(uiState.searchResults, key = { it.id }) { item ->
                    SearchResultRow(item = item, onClick = { onSelectResult(item) })
                }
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
    var draft by remember(uiState.notesTargetGameId, uiState.currentGameNotes) {
        mutableStateOf(uiState.currentGameNotes)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(LauncherColors.GlassSurface)
            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = uiState.activeSession?.gameTitle ?: uiState.focusedPreview?.title ?: "Game Scratchpad",
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { onSaveNotes(draft) },
                enabled = uiState.notesTargetGameId != null
            ) {
                Text("Save")
            }
        }
        if (uiState.notesTargetGameId == null) {
            Text(
                text = "Focus or launch a library game to keep passwords, map clues, or reminders saved here.",
                style = MaterialTheme.typography.bodySmall,
                color = LauncherColors.TextMuted
            )
        } else {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Write passwords, clues, or reminders...") },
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
    onOpenSystemSettings: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LauncherColors.GlassSurface)
                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("BRIGHTNESS • ${(uiState.systemStatus.brightnessFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = accent)
            Slider(
                value = uiState.systemStatus.brightnessFraction,
                onValueChange = onBrightnessChange,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )
            Text("MEDIA VOLUME • ${(uiState.systemStatus.mediaVolumeFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = accent)
            Slider(
                value = uiState.systemStatus.mediaVolumeFraction,
                onValueChange = onVolumeChange,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LauncherHub.entries.forEach { hub ->
                val selected = hub == uiState.activeHub
                val thisAccent = ConsolePlatformPalette.forHub(hub).primaryAccent
                val shortLabel = when (hub) {
                    LauncherHub.LIBRARY -> "Lib"
                    LauncherHub.APPS -> "Apps"
                    LauncherHub.ROMM -> "RomM"
                    LauncherHub.RETRO_ACHIEVEMENTS -> "RA"
                    LauncherHub.DOWNLOADS -> "DL"
                    LauncherHub.SETTINGS -> "Set"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) thisAccent.copy(alpha = 0.22f) else LauncherColors.GlassSurface)
                        .border(1.dp, if (selected) thisAccent else LauncherColors.GlassBorder, RoundedCornerShape(9.dp))
                        .clickable { onSelectHub(hub) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            DeskActionPill(Icons.Rounded.Wifi, "Wi-Fi", uiState.systemStatus.isWifiConnected, accent, onOpenWifi, Modifier.weight(1f))
            DeskActionPill(Icons.Rounded.Bluetooth, "BT", uiState.systemStatus.isBluetoothEnabled, accent, onOpenBluetooth, Modifier.weight(1f))
            DeskActionPill(Icons.Rounded.Tune, if (uiState.isQuickPanelOpen) "Close" else "Menu", uiState.isQuickPanelOpen, accent, onToggleQuickPanel, Modifier.weight(1f))
            DeskActionPill(Icons.Rounded.Settings, "Sys", false, accent, onOpenSystemSettings, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DeskChip(text: String, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(0.8.dp, tint.copy(alpha = 0.42f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) accentColor.copy(alpha = 0.20f) else LauncherColors.GlassSurface)
            .border(1.dp, if (active) accentColor else LauncherColors.GlassBorder, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(LauncherColors.StatusGreen)
            )
        }
        Icon(icon, contentDescription = label, tint = if (active) accentColor else LauncherColors.TextSecondary, modifier = Modifier.size(14.dp))
        Text(" $label", style = MaterialTheme.typography.labelSmall, color = if (active) LauncherColors.TextPrimary else LauncherColors.TextSecondary, maxLines = 1)
    }
}
