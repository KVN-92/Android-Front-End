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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.R
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.RaAchievementItem
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.TrophyRoomMatcher
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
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
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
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
    onOpenGameChecklist: (Int) -> Unit = {},
    onCloseGameChecklist: () -> Unit = {},
    onSelectChecklistFilter: (CompanionTrophyFilter) -> Unit = {},
    onRefreshChecklist: () -> Unit = {},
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
            artTagline = "Track hardcore points, global rank, mastered classics, and live per-game achievement checklists.",
            formTitle = "Sign In to RetroAchievements",
            formSubtitle = "Connect your account to sync achievements across your library.",
            primaryFieldLabel = "Username",
            primaryFieldPlaceholder = "Your RetroAchievements username",
            primaryFieldIcon = Icons.Rounded.Person,
            initialPrimaryValue = uiState.username,
            secretFieldLabel = "Web API Key",
            secretFieldPlaceholder = "Paste your RetroAchievements Web API key",
            secretFieldIcon = Icons.Rounded.Key,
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

    AnimatedContent(
        targetState = uiState.selectedGame,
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
                showFloatingPrompts = showFloatingPrompts,
                onBack = onCloseGameChecklist,
                onSelectFilter = onSelectChecklistFilter,
                onRefresh = onRefreshChecklist
            )
        } else {
            RetroAchievementsTrophyRoomPage(
                uiState = uiState,
                showFloatingPrompts = showFloatingPrompts,
                onRefreshClick = onRefreshClick,
                onOpenSettings = onOpenSettings,
                onOpenGameChecklist = onOpenGameChecklist
            )
        }
    }
}

@Composable
private fun RetroAchievementsTrophyRoomPage(
    uiState: RetroAchievementsUiState,
    showFloatingPrompts: Boolean,
    onRefreshClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGameChecklist: (Int) -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val listState = rememberLazyListState()
    val feed = uiState.profileFeed
    val focusedRowIndex = (uiState.focusedIndex / 2) + 1
    KeepListItemVisible(state = listState, focusedIndex = focusedRowIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StylizedPageTitle(
            title = "RetroAchievements",
            accentColor = accent,
            trailing = {
                if (uiState.isConfigured) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = 0.20f))
                            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                            .consoleClickable(onClick = onRefreshClick)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.isRefreshing) {
                            ConsolePulsingLoader(accentColor = accent, compact = true)
                        } else {
                            Icon(Icons.Rounded.Refresh, null, tint = accent, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = if (uiState.isRefreshing) "Refreshing..." else "Refresh",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextPrimary
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent, RoundedCornerShape(999.dp))
                            .consoleClickable(onClick = onOpenSettings)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Settings, null, tint = accent, modifier = Modifier.size(14.dp))
                        Text("Sign In", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                    }
                }
            }
        )

        if (!uiState.isConfigured) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Connect your RetroAchievements username and Web API key in Settings to track points, rank, and trophies.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else if (feed == null) {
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
            val masteredCount = TrophyRoomMatcher.countMasteredGames(feed.recentGames)

            // Player Mastery Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.16f),
                                theme.glassSurfaceStrong
                            )
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, null, tint = accent, modifier = Modifier.size(21.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(feed.username, style = MaterialTheme.typography.titleMedium)
                            if (feed.isFromCache) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(LauncherColors.AccentAmber.copy(alpha = 0.18f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "CACHED",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 8.5.sp
                                        ),
                                        color = LauncherColors.AccentAmber
                                    )
                                }
                            }
                        }
                        if (feed.motto.isNotBlank()) {
                            Text(
                                text = feed.motto,
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrophyBannerStat(value = "${feed.totalPoints}", label = "POINTS", color = accent)
                    feed.rank?.let { rank ->
                        TrophyBannerStat(value = "#$rank", label = "RANK", color = LauncherColors.TextPrimary)
                    }
                    TrophyBannerStat(
                        value = "$masteredCount",
                        label = "MASTERED",
                        color = if (masteredCount > 0) LauncherColors.AccentAmber else LauncherColors.TextSecondary
                    )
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
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                if (feed.recentGames.isNotEmpty()) {
                    item(key = "ra_recent_games_hdr") {
                        Text(
                            text = "TROPHY SHELF — SELECT A GAME FOR FULL CHECKLIST",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = accent,
                            modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                        )
                    }
                    val gameRows = feed.recentGames.chunked(2)
                    itemsIndexed(gameRows, key = { rIdx, _ -> "ra_row_$rIdx" }) { rowIdx, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEachIndexed { colIdx, game ->
                                val absoluteIdx = rowIdx * 2 + colIdx
                                TrophyGameCard(
                                    game = game,
                                    artUrl = uiState.gameArtByRaId[game.gameId],
                                    consoleId = uiState.gameConsoleIdByRaId[game.gameId],
                                    focused = absoluteIdx == uiState.focusedIndex,
                                    onClick = { onOpenGameChecklist(absoluteIdx) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (feed.recentAchievements.isNotEmpty()) {
                    item(key = "ra_recent_ach_hdr") {
                        Text(
                            text = "RECENT UNLOCKS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = accent,
                            modifier = Modifier.padding(start = 2.dp, top = 6.dp)
                        )
                    }
                    itemsIndexed(feed.recentAchievements) { _, ach ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.glassSurface)
                                .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        (if (ach.isHardcore) LauncherColors.AccentAmber else accent).copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = if (ach.isHardcore) LauncherColors.AccentAmber else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = ach.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ach.gameTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "+${ach.points} pts",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (ach.isHardcore) LauncherColors.AccentAmber else accent
                            )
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
private fun TrophyBannerStat(
    value: String,
    label: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(consoleId)
    val accent = LocalPlatformStyle.current.primaryAccent
    val mastered = game.totalCount > 0 && game.unlockedCount >= game.totalCount
    val cardAccent = if (mastered) LauncherColors.AccentAmber else accent
    val frac = if (game.totalCount > 0) {
        (game.unlockedCount.toFloat() / game.totalCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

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
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                        text = if (mastered) "MASTERED" else "${game.unlockedCount}/${game.totalCount}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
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
    showFloatingPrompts: Boolean,
    onBack: () -> Unit,
    onSelectFilter: (CompanionTrophyFilter) -> Unit,
    onRefresh: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val checklist = uiState.activeChecklist
    val filteredItems = checklist?.let {
        CompanionDeskResolver.filterAchievements(it.achievements, uiState.checklistFilter)
    }.orEmpty()
    val listState = rememberLazyListState()
    KeepListItemVisible(state = listState, focusedIndex = uiState.checklistFocusedIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(theme.surfaceVariant)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                    .consoleClickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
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
                            append(" • ${checklist.unlockedCount}/${checklist.totalCount} unlocked • ${checklist.earnedPoints}/${checklist.totalPoints} pts")
                        } else {
                            append(" • ${game.unlockedCount}/${game.totalCount} unlocked")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ConsoleActionPillButton(
                label = if (uiState.isChecklistLoading) "Loading..." else "Refresh",
                accentColor = accent,
                onClick = onRefresh
            )
        }

        // Progress bar + LB [All | Locked | Unlocked] RB filter bar
        val progress = when {
            checklist != null && checklist.totalCount > 0 ->
                (checklist.unlockedCount.toFloat() / checklist.totalCount.toFloat()).coerceIn(0f, 1f)
            game.totalCount > 0 ->
                (game.unlockedCount.toFloat() / game.totalCount.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
        ConsoleSegmentedBar(
            progress = progress,
            accentColor = if (progress >= 1f) LauncherColors.AccentAmber else accent,
            segments = 24,
            height = 7.dp,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerGlyph(button = "LB", tint = accent)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                CompanionTrophyFilter.entries.forEach { filter ->
                    val selected = filter == uiState.checklistFilter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else Color.Transparent)
                            .border(
                                if (selected) 1.dp else 0.dp,
                                if (selected) accent.copy(alpha = 0.8f) else Color.Transparent,
                                RoundedCornerShape(7.dp)
                            )
                            .consoleClickable { onSelectFilter(filter) }
                            .padding(horizontal = 11.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                        )
                    }
                }
            }
            ControllerGlyph(button = "RB", tint = accent)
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
                        text = "No achievements match this filter.",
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
                                accent = accent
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
    accent: Color
) {
    val theme = LocalConsoleTheme.current
    val badgeAccent = when {
        ach.isUnlocked && ach.isHardcore -> LauncherColors.AccentAmber
        ach.isUnlocked -> accent
        else -> LauncherColors.TextMuted
    }
    val badgeUrl = CompanionDeskResolver.buildRaBadgeUrl(ach.badgeName, ach.isUnlocked)

    FocusFrame(
        focused = focused,
        onClick = {},
        cornerRadius = 11.dp,
        accentColor = badgeAccent,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.01f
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
                    .size(44.dp)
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
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = ach.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (ach.isUnlocked) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ach.description.ifBlank { "No description available." },
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        ach.isUnlocked && ach.isHardcore -> "HARDCORE"
                        ach.isUnlocked -> "UNLOCKED"
                        else -> "LOCKED"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 8.5.sp
                    ),
                    color = badgeAccent.copy(alpha = 0.9f)
                )
            }
        }
    }
}
