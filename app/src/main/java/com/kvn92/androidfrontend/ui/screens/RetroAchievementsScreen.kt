package com.kvn92.androidfrontend.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.R
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.RaAchievementItem
import com.kvn92.androidfrontend.data.model.RaAchievementType
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.TrophyRoomTab
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.androidfrontend.ui.components.ConsolePulsingLoader
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.ServiceSplitLoginPage
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.androidfrontend.viewmodel.RetroAchievementsUiState
import com.kvn92.androidfrontend.viewmodel.ServiceLoginFocusSlot

@Composable
fun RetroAchievementsScreen(
    uiState: RetroAchievementsUiState,
    onRefreshClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onConnectRa: (String, String) -> Unit = { _, _ -> },
    onLoginFocusSlotChange: (ServiceLoginFocusSlot) -> Unit = {},
    onSelectTab: (TrophyRoomTab) -> Unit = {},
    onOpenGameChecklist: (Int) -> Unit = {},
    onOpenRecentUnlock: (Int) -> Unit = {},
    onCloseGameChecklist: () -> Unit = {},
    onSelectChecklistFilter: (CompanionTrophyFilter) -> Unit = {},
    onTogglePinAchievement: (raGameId: String, achievementId: String) -> Unit = { _, _ -> },
    onPlayLocalGame: (raGameId: String) -> Unit = {},
    onOpenGuideForGame: (raGameId: String) -> Unit = {},
    onRefreshChecklist: () -> Unit = {},
    isTouchOnlyMode: Boolean = false,
    hasDualScreen: Boolean = false,
    showFloatingPrompts: Boolean = true
) {
    val reduceMotion = LocalReduceMotion.current

    if (!uiState.isConfigured) {
        val accent = LocalPlatformStyle.current.primaryAccent
        ServiceSplitLoginPage(
            illustrationResId = R.drawable.img_ra_login_art_1798170912804,
            illustrationContentDescription = "RetroAchievements dark neon trophy hall illustration",
            serviceBadge = "RetroAchievements",
            artHeadline = "Trophy Hall & Mastery",
            artTagline = "Track Hardcore points, global rank, Closest to Mastery targets, and live per-game achievement checklists.",
            formTitle = "Sign In to RetroAchievements",
            formSubtitle = "Connect your account to sync achievements across your library.",
            primaryFieldLabel = "Username",
            primaryFieldPlaceholder = "Your RetroAchievements username",
            primaryFieldIcon = Icons.Rounded.Person,
            initialPrimaryValue = uiState.username,
            primaryKeyboardMode = ConsoleKeyboardInputMode.USERNAME,
            secretFieldLabel = "Web API Key",
            secretFieldPlaceholder = "Paste your RetroAchievements Web API key",
            secretFieldIcon = Icons.Rounded.Key,
            secretKeyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN,
            setupHint = "Tip: Copy your Web API Key from RetroAchievements.org → Settings → Keys.",
            connectButtonLabel = "Connect Account",
            accentColor = accent,
            isBusy = uiState.isRefreshing,
            statusError = uiState.errorMessage,
            testTagPrefix = "ra",
            onConnect = onConnectRa,
            focusedSlot = uiState.loginFocusSlot,
            activationPulse = uiState.loginActivationPulse,
            activatedSlot = uiState.loginActivatedSlot,
            onFocusSlotChanged = onLoginFocusSlotChange,
            modifier = modifier
        )
        return
    }

    val showChecklistOnTop = !hasDualScreen && uiState.selectedGame != null

    AnimatedContent(
        targetState = if (showChecklistOnTop) uiState.selectedGame else null,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(0)).togetherWith(fadeOut(tween(0)))
            } else {
                val enteringChecklist = targetState != null
                (fadeIn(tween(150)) + slideInHorizontally(tween(170)) { w ->
                    if (enteringChecklist) w / 10 else -w / 10
                }).togetherWith(
                    fadeOut(tween(110)) + slideOutHorizontally(tween(130)) { w ->
                        if (enteringChecklist) -w / 12 else w / 12
                    }
                )
            }
        },
        modifier = modifier.fillMaxSize(),
        label = "raTrophyChecklistTransition"
    ) { selectedGame ->
        if (selectedGame != null) {
            RetroAchievementsChecklistPage(
                game = selectedGame,
                uiState = uiState,
                isTouchOnlyMode = isTouchOnlyMode,
                showFloatingPrompts = showFloatingPrompts,
                onBack = onCloseGameChecklist,
                onSelectFilter = onSelectChecklistFilter,
                onTogglePin = { achId -> onTogglePinAchievement(selectedGame.gameId, achId) },
                onPlay = { onPlayLocalGame(selectedGame.gameId) },
                onOpenGuide = { onOpenGuideForGame(selectedGame.gameId) },
                onRefresh = onRefreshChecklist
            )
        } else {
            RetroAchievementsTrophyRoomPage(
                uiState = uiState,
                isTouchOnlyMode = isTouchOnlyMode,
                hasDualScreen = hasDualScreen,
                isBottomChecklistFocused = hasDualScreen && uiState.selectedGame != null,
                showFloatingPrompts = showFloatingPrompts,
                onRefreshClick = onRefreshClick,
                onOpenSettings = onOpenSettings,
                onSelectTab = onSelectTab,
                onOpenGameChecklist = onOpenGameChecklist,
                onOpenRecentUnlock = onOpenRecentUnlock,
                onCloseBottomChecklist = onCloseGameChecklist,
                onPlayLocalGame = onPlayLocalGame
            )
        }
    }
}

@Composable
private fun RetroAchievementsTrophyRoomPage(
    uiState: RetroAchievementsUiState,
    isTouchOnlyMode: Boolean,
    hasDualScreen: Boolean,
    isBottomChecklistFocused: Boolean,
    showFloatingPrompts: Boolean,
    onRefreshClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (TrophyRoomTab) -> Unit,
    onOpenGameChecklist: (Int) -> Unit,
    onOpenRecentUnlock: (Int) -> Unit,
    onCloseBottomChecklist: () -> Unit,
    onPlayLocalGame: (String) -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val listState = rememberLazyListState()
    val feed = uiState.profileFeed
    val isRecentUnlocksTab = uiState.selectedTab == TrophyRoomTab.RECENT_UNLOCKS
    val focusedRowIndex = if (isRecentUnlocksTab) uiState.focusedIndex else (uiState.focusedIndex / 2)
    KeepListItemVisible(state = listState, focusedIndex = focusedRowIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact single-row Trophy Room header combining title, username, key stats & refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            LauncherColors.AccentAmber.copy(alpha = 0.14f),
                            theme.glassSurfaceStrong
                        )
                    )
                )
                .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(LauncherColors.AccentAmber.copy(alpha = 0.20f))
                    .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.50f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = LauncherColors.AccentAmber,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feed?.username?.takeIf { it.isNotBlank() } ?: "Trophy Room",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (feed != null) {
                        RaSmallPill(text = "HC", color = LauncherColors.AccentAmber)
                        if (feed.isFromCache) {
                            RaSmallPill(text = "CACHED", color = LauncherColors.FocusCyan)
                        }
                    }
                }
                val subtitle = feed?.motto?.takeIf { it.isNotBlank() } ?: "RetroAchievements Trophy Room"
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (feed != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactStatPill(
                        value = "${feed.totalPoints}",
                        label = "HC PTS",
                        color = LauncherColors.AccentAmber
                    )
                    feed.rank?.let { rank ->
                        CompactStatPill(
                            value = "#$rank",
                            label = "RANK",
                            color = LauncherColors.TextPrimary
                        )
                    }
                    CompactStatPill(
                        value = "${feed.masteredGameCount}",
                        label = "MASTERED",
                        color = if (feed.masteredGameCount > 0) LauncherColors.AccentAmber else LauncherColors.TextSecondary
                    )
                }
            }

            if (isBottomChecklistFocused) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ConsolePlateShapes.Control)
                        .background(LauncherColors.FocusCyan.copy(alpha = 0.22f))
                        .border(1.dp, LauncherColors.FocusCyan.copy(alpha = 0.80f), ConsolePlateShapes.Control)
                        .consoleClickable(onClick = onCloseBottomChecklist)
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("ra_dual_bottom_focus_badge"),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isTouchOnlyMode) {
                        ControllerGlyph(button = "B", tint = LauncherColors.FocusCyan, scale = 0.82f)
                    }
                    Text(
                        text = "Bottom Checklist Active",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = LauncherColors.FocusCyan,
                        maxLines = 1
                    )
                }
            } else if (uiState.isConfigured && isTouchOnlyMode) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ConsolePlateShapes.Control)
                        .background(accent.copy(alpha = 0.20f))
                        .border(1.dp, accent.copy(alpha = 0.70f), ConsolePlateShapes.Control)
                        .consoleClickable(onClick = onRefreshClick)
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("ra_refresh_profile_button"),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.isRefreshing) {
                        ConsolePulsingLoader(accentColor = accent, compact = true)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh profile",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (uiState.isRefreshing) "Syncing" else "Refresh",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextPrimary
                    )
                }
            } else if (!uiState.isConfigured) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(ConsolePlateShapes.Control)
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent, ConsolePlateShapes.Control)
                        .consoleClickable(onClick = onOpenSettings)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Sign In", tint = accent, modifier = Modifier.size(14.dp))
                    Text("Sign In", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                }
            }
        }

        if (feed == null) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.errorMessage ?: "Press Refresh (or Y) to load your RetroAchievements profile.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (uiState.errorMessage != null) LauncherColors.AccentAmber else LauncherColors.TextMuted
                )
            }
        } else {
            // Trophy Room Tabs: Recent | In Progress | Closest to Mastery | Mastered | Recent Unlocks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isTouchOnlyMode) {
                    ControllerGlyph(button = "LB", tint = accent)
                }
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(TrophyRoomTab.entries, key = { it.name }) { tab ->
                        val active = tab == uiState.selectedTab
                        val count = uiState.tabCounts[tab] ?: 0
                        val tabColor = when (tab) {
                            TrophyRoomTab.MASTERED,
                            TrophyRoomTab.CLOSEST_TO_MASTERY -> LauncherColors.AccentAmber
                            else -> accent
                        }
                        val activeText = if (tabColor.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) tabColor else theme.glassSurface)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) tabColor else theme.glassBorder,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .consoleClickable { onSelectTab(tab) }
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                                .testTag("ra_tab_${tab.name.lowercase()}"),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                color = if (active) activeText else LauncherColors.TextSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (active) activeText.copy(alpha = 0.85f) else LauncherColors.TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (!isTouchOnlyMode) {
                    ControllerGlyph(button = "RB", tint = accent)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 2.dp,
                        bottom = if (showFloatingPrompts) 52.dp else 28.dp,
                        end = 14.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isRecentUnlocksTab) {
                        if (feed.recentAchievements.isEmpty()) {
                            item(key = "ra_empty_recent_unlocks") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No recent achievement unlocks yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LauncherColors.TextMuted
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = feed.recentAchievements,
                                key = { idx, ach -> "ra_unlock_${idx}_${ach.title}_${ach.gameTitle}" }
                            ) { idx, ach ->
                                val unlockAccent = if (ach.isHardcore) LauncherColors.AccentAmber else accent
                                FocusFrame(
                                    focused = idx == uiState.focusedIndex,
                                    onClick = { onOpenRecentUnlock(idx) },
                                    cornerRadius = 11.dp,
                                    accentColor = unlockAccent,
                                    surfaceColor = theme.glassSurface,
                                    focusedScale = 1.01f,
                                    modifier = Modifier.testTag("ra_recent_unlock_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(unlockAccent.copy(alpha = 0.16f))
                                                .border(1.dp, unlockAccent.copy(alpha = 0.42f), RoundedCornerShape(8.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.EmojiEvents,
                                                contentDescription = null,
                                                tint = unlockAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = ach.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = LauncherColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(ach.gameTitle)
                                                    if (ach.dateAwarded.isNotBlank()) {
                                                        append(" • ")
                                                        append(ach.dateAwarded.take(10))
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LauncherColors.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(ConsolePlateShapes.Chip)
                                                .background(unlockAccent.copy(alpha = 0.16f))
                                                .border(1.dp, unlockAccent.copy(alpha = 0.50f), ConsolePlateShapes.Chip)
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "+${ach.points} pts" + if (ach.isHardcore) " HC" else "",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = CollectorHudMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = unlockAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (uiState.displayedGames.isEmpty()) {
                        item(key = "ra_empty_tab") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (uiState.selectedTab) {
                                        TrophyRoomTab.CLOSEST_TO_MASTERY -> "No unmastered games with unlocks yet — start hunting!"
                                        TrophyRoomTab.MASTERED -> "No Hardcore Mastered games yet — you've got this!"
                                        TrophyRoomTab.IN_PROGRESS -> "No games currently in progress."
                                        TrophyRoomTab.RECENT -> "No recently played RetroAchievements games found."
                                        TrophyRoomTab.RECENT_UNLOCKS -> "No recent achievement unlocks yet."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LauncherColors.TextMuted
                                )
                            }
                        }
                    } else {
                        val gameRows = uiState.displayedGames.chunked(2)
                        itemsIndexed(gameRows, key = { rIdx, _ -> "ra_row_${uiState.selectedTab.name}_$rIdx" }) { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                pair.forEachIndexed { colIdx, game ->
                                    val absoluteIdx = rowIdx * 2 + colIdx
                                    val isPlayable = game.gameId in uiState.localPlayableRaGameIds
                                    TrophyGameCard(
                                        game = game,
                                        artUrl = uiState.gameArtByRaId[game.gameId],
                                        consoleId = uiState.gameConsoleIdByRaId[game.gameId],
                                        focused = absoluteIdx == uiState.focusedIndex,
                                        isPlayableLocally = isPlayable,
                                        onClick = { onOpenGameChecklist(absoluteIdx) },
                                        onPlayClick = { onPlayLocalGame(game.gameId) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Box(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                ConsoleLazyColumnScrollbar(
                    state = listState,
                    accentColor = accent,
                    bottomPadding = if (showFloatingPrompts) 42.dp else 8.dp,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun CompactStatPill(
    value: String,
    label: String,
    color: Color
) {
    val theme = LocalConsoleTheme.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.backgroundElevated.copy(alpha = 0.72f))
            .border(1.dp, theme.glassBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.ExtraBold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 8.5.sp
            ),
            color = LauncherColors.TextMuted
        )
    }
}

@Composable
private fun TrophyGameCard(
    game: RecentRaGame,
    artUrl: String?,
    consoleId: String?,
    focused: Boolean,
    isPlayableLocally: Boolean,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(consoleId)
    val accent = LocalPlatformStyle.current.primaryAccent
    val mastered = game.isHardcoreMastered
    val cardAccent = if (mastered) LauncherColors.AccentAmber else accent
    val frac = game.hardcoreProgressFraction

    FocusFrame(
        focused = focused,
        onClick = onClick,
        cornerRadius = 11.dp,
        accentColor = cardAccent,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.015f,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(58.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, cardAccent.copy(alpha = 0.35f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = game.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(2.dp)
                    )
                } else {
                    ConsoleHardwareEmblem(
                        consoleId = consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.72f,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isPlayableLocally) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .background(LauncherColors.StatusGreen.copy(alpha = 0.18f))
                                .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.65f), RoundedCornerShape(7.dp))
                                .consoleClickable(onClick = onPlayClick)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("ra_card_play_${game.gameId}"),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play ${game.title}",
                                tint = LauncherColors.StatusGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Play",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.StatusGreen
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = game.consoleName,
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = when {
                            mastered -> "MASTERED"
                            game.totalCount > 0 -> "${(game.hardcorePercent * 100f).toInt()}% HC • ${game.remainingForMastery} left"
                            else -> "${game.hardcoreUnlockedCount}/${game.totalCount}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        ),
                        color = cardAccent
                    )
                }
                ConsoleSegmentedBar(
                    progress = frac,
                    accentColor = cardAccent,
                    segments = 14,
                    height = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun RetroAchievementsChecklistPage(
    game: RecentRaGame,
    uiState: RetroAchievementsUiState,
    isTouchOnlyMode: Boolean,
    showFloatingPrompts: Boolean,
    onBack: () -> Unit,
    onSelectFilter: (CompanionTrophyFilter) -> Unit,
    onTogglePin: (String) -> Unit,
    onPlay: () -> Unit,
    onOpenGuide: () -> Unit,
    onRefresh: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val checklist = uiState.activeChecklist
    val pinnedIds = uiState.pinnedIdsForSelectedGame
    val filteredItems = checklist?.let {
        CompanionDeskResolver.filterAchievements(
            items = it.achievements,
            filter = uiState.checklistFilter,
            pinnedIds = pinnedIds
        )
    }.orEmpty()
    val isPlayable = game.gameId in uiState.localPlayableRaGameIds
    val hasGuide = game.gameId in uiState.guideAvailableRaGameIds
    val listState = rememberLazyListState()
    KeepListItemVisible(state = listState, focusedIndex = uiState.checklistFocusedIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(9.dp))
                    .background(theme.surfaceVariant)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                    .consoleClickable(onClick = onBack)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text("Back", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(game.consoleName)
                        if (checklist != null) {
                            append(" • ${checklist.hardcoreUnlockedCount}/${checklist.totalCount} HC")
                            append(" • ${checklist.hardcoreEarnedPoints}/${checklist.totalPoints} HC pts")
                            if (checklist.missableRemainingCount > 0) {
                                append(" • ${checklist.missableRemainingCount} missable")
                            }
                        } else {
                            append(" • ${game.hardcoreUnlockedCount}/${game.totalCount} HC")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isPlayable) {
                ConsoleActionPillButton(
                    label = "Play",
                    accentColor = LauncherColors.StatusGreen,
                    primary = true,
                    onClick = onPlay,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ra_checklist_play_button")
                )
            }
            if (hasGuide) {
                ConsoleActionPillButton(
                    label = "Guide",
                    accentColor = LauncherColors.FocusCyan,
                    onClick = onOpenGuide,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ra_checklist_open_guide_button")
                )
            }
            if (isTouchOnlyMode) {
                ConsoleActionPillButton(
                    label = if (uiState.isChecklistLoading) "Loading..." else "Refresh",
                    accentColor = accent,
                    onClick = onRefresh,
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        // Hardcore Progress bar
        val progress = when {
            checklist != null && checklist.totalCount > 0 ->
                (checklist.hardcoreUnlockedCount.toFloat() / checklist.totalCount.toFloat()).coerceIn(0f, 1f)
            else -> game.hardcoreProgressFraction
        }
        ConsoleSegmentedBar(
            progress = progress,
            accentColor = if (progress >= 1f) LauncherColors.AccentAmber else accent,
            segments = 24,
            height = 7.dp,
            modifier = Modifier.fillMaxWidth()
        )

        // Trimmed Hunter Filter Chips (Next Up, Pinned, Missable, Unlocked, All) with counts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isTouchOnlyMode) {
                ControllerGlyph(button = "LB", tint = accent)
            }
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(CompanionTrophyFilter.TROPHY_ROOM_FILTERS, key = { it.name }) { filter ->
                    val selected = filter == uiState.checklistFilter
                    val pillAccent = when (filter) {
                        CompanionTrophyFilter.MISSABLE -> LauncherColors.StatusRed
                        CompanionTrophyFilter.PINNED -> LauncherColors.AccentAmber
                        else -> accent
                    }
                    val filterCount = checklist?.let {
                        CompanionDeskResolver.filterAchievements(
                            items = it.achievements,
                            filter = filter,
                            pinnedIds = pinnedIds
                        ).size
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 36.dp)
                            .clip(ConsolePlateShapes.Chip)
                            .background(if (selected) pillAccent.copy(alpha = 0.24f) else theme.backgroundElevated)
                            .border(
                                if (selected) 1.25.dp else 1.dp,
                                if (selected) pillAccent.copy(alpha = 0.85f) else theme.glassBorder,
                                ConsolePlateShapes.Chip
                            )
                            .consoleClickable { onSelectFilter(filter) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("ra_filter_${filter.name.lowercase()}"),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                        if (filterCount != null) {
                            Text(
                                text = "$filterCount",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (selected) pillAccent else LauncherColors.TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            if (!isTouchOnlyMode) {
                ControllerGlyph(button = "RB", tint = accent)
            }
        }

        when {
            uiState.isChecklistLoading && checklist == null -> {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    ConsolePulsingLoader(accentColor = accent)
                }
            }
            uiState.checklistError != null && checklist == null -> {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = uiState.checklistError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LauncherColors.AccentAmber
                    )
                }
            }
            filteredItems.isEmpty() -> {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = when (uiState.checklistFilter) {
                            CompanionTrophyFilter.NEXT_UP -> "All Hardcore achievements unlocked — Mastered!"
                            CompanionTrophyFilter.PINNED -> "No pinned targets yet. Press A or tap the star on any achievement to pin it."
                            else -> "No achievements match this filter."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LauncherColors.TextMuted
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 2.dp,
                            bottom = if (showFloatingPrompts) 52.dp else 28.dp,
                            end = 14.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(filteredItems, key = { _, ach -> ach.id }) { idx, ach ->
                            ChecklistAchievementRow(
                                ach = ach,
                                focused = idx == uiState.checklistFocusedIndex,
                                isPinned = ach.id in pinnedIds,
                                hasGuide = hasGuide,
                                accent = accent,
                                onTogglePin = { onTogglePin(ach.id) },
                                onOpenGuide = onOpenGuide
                            )
                        }
                    }
                    ConsoleLazyColumnScrollbar(
                        state = listState,
                        accentColor = accent,
                        bottomPadding = if (showFloatingPrompts) 42.dp else 8.dp,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistAchievementRow(
    ach: RaAchievementItem,
    focused: Boolean,
    isPinned: Boolean,
    hasGuide: Boolean,
    accent: Color,
    onTogglePin: () -> Unit,
    onOpenGuide: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val badgeAccent = when {
        ach.isHardcore -> LauncherColors.AccentAmber
        ach.isSoftcoreOnly -> LauncherColors.FocusCyan
        ach.type == RaAchievementType.MISSABLE -> LauncherColors.StatusRed
        else -> LauncherColors.TextMuted
    }
    val badgeUrl = CompanionDeskResolver.buildRaBadgeUrl(ach.badgeName, ach.isUnlocked)
    val showGuideShortcut = hasGuide && focused && (!ach.isHardcore || ach.type == RaAchievementType.MISSABLE)
    val primaryTag: Pair<String, Color>? = when {
        ach.type == RaAchievementType.MISSABLE -> "MISSABLE" to LauncherColors.StatusRed
        isPinned -> "PINNED" to LauncherColors.AccentAmber
        ach.isSoftcoreOnly -> "SOFTCORE" to LauncherColors.FocusCyan
        else -> null
    }

    FocusFrame(
        focused = focused,
        onClick = onTogglePin,
        cornerRadius = 11.dp,
        accentColor = if (isPinned) LauncherColors.AccentAmber else badgeAccent,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.01f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, badgeAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (badgeUrl != null) {
                    AsyncImage(
                        model = badgeUrl,
                        contentDescription = ach.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (ach.isUnlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = badgeAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ach.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (ach.isHardcore) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (primaryTag != null) {
                        RaSmallPill(text = primaryTag.first, color = primaryTag.second)
                    }
                }
                Text(
                    text = ach.description.ifBlank { "No description available." },
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showGuideShortcut) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LauncherColors.FocusCyan.copy(alpha = 0.14f))
                        .border(1.dp, LauncherColors.FocusCyan.copy(alpha = 0.60f), RoundedCornerShape(8.dp))
                        .consoleClickable(onClick = onOpenGuide)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("ra_open_guide_${ach.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = "Open Guide",
                        tint = LauncherColors.FocusCyan,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Pin / Unpin target button (48dp touch target)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (isPinned) LauncherColors.AccentAmber.copy(alpha = 0.18f) else theme.surfaceVariant.copy(alpha = 0.55f)
                    )
                    .border(
                        1.dp,
                        if (isPinned) LauncherColors.AccentAmber.copy(alpha = 0.75f) else theme.glassBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .consoleClickable(onClick = onTogglePin)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("ra_pin_${ach.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPinned) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = if (isPinned) "Unpin achievement" else "Pin achievement",
                    tint = if (isPinned) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "${ach.points} pts",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = badgeAccent
                )
                Text(
                    text = when {
                        ach.isHardcore -> "HC"
                        ach.isSoftcoreOnly -> "RE-EARN"
                        else -> "LOCKED"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 8.5.sp
                    ),
                    color = badgeAccent.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun RaSmallPill(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(ConsolePlateShapes.Badge)
            .background(color.copy(alpha = 0.16f))
            .border(0.8.dp, color.copy(alpha = 0.62f), ConsolePlateShapes.Badge)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = color,
            maxLines = 1
        )
    }
}
