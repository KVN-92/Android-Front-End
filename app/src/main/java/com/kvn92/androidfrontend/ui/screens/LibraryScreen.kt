package com.kvn92.androidfrontend.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.data.model.ConsoleDecksLayoutMath
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibraryLandingSection
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.ui.components.AlphabetFastScrollBar
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ConsoleFolderCard
import com.kvn92.androidfrontend.ui.components.ContinuePlayingCard
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.LibrarySpotlightHeader
import com.kvn92.androidfrontend.ui.components.SuspendedGameBannerCard
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.LibraryUiState
import java.util.Locale

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onConsoleClick: (Int) -> Unit,
    onContinueGameClick: (Int) -> Unit = {},
    onResumeSuspendedClick: () -> Unit = {},
    onCloseSuspendedClick: () -> Unit = {},
    onSurpriseMeClick: () -> Unit = {},
    onSmartCollectionClick: (SmartCollectionType) -> Unit,
    onCustomCollectionClick: (Int) -> Unit,
    onCreateCollectionClick: () -> Unit,
    onToggleCollectionPin: (String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onGameClick: (Int) -> Unit,
    onCollectionAppClick: (Int) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onBackToConsoles: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onToggleBatchMode: () -> Unit,
    onBatchHide: (Boolean) -> Unit,
    onBatchSetPlayStatus: (GamePlayStatus) -> Unit = {},
    onBatchScrapeArt: () -> Unit,
    onBatchAddToCollection: (String) -> Unit,
    onOpenSupportedFiles: (String) -> Unit = {},
    showFloatingPrompts: Boolean = true,
    modifier: Modifier = Modifier
) {
    val selectedConsole = uiState.selectedConsole
    val activeStyle = when {
        selectedConsole != null -> ConsolePlatformPalette.forConsoleId(selectedConsole.id)
        uiState.isInDetailView -> {
            val game = uiState.gamesInConsole.getOrNull(uiState.focusedIndex)
            ConsolePlatformPalette.forConsoleId(game?.consoleId)
        }
        uiState.landingSection == LibraryLandingSection.SUSPENDED_GAME -> {
            ConsolePlatformPalette.forConsoleId(uiState.suspendedSession?.consoleId)
        }
        uiState.landingSection == LibraryLandingSection.CONTINUE_PLAYING -> {
            val game = uiState.continuePlayingGames.getOrNull(uiState.focusedContinueIndex)
            ConsolePlatformPalette.forConsoleId(game?.consoleId)
        }
        uiState.landingSection == LibraryLandingSection.CONSOLE_DECKS -> {
            val focusedConsole = uiState.consoles.getOrNull(uiState.focusedIndex)
            ConsolePlatformPalette.forConsoleId(focusedConsole?.id)
        }
        else -> ConsolePlatformPalette.defaultStyle
    }
    val reduceMotion = LocalReduceMotion.current
    val showRightBar = uiState.isInDetailView && uiState.alphabetBar.visible
    val bottomPadding = 8.dp

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        AnimatedContent(
            targetState = uiState.isInDetailView,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (!initialState && targetState) {
                    // Folder Depth Zoom IN (stepping forward into a Console Deck / Collection)
                    (fadeIn(tween(190)) + scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 0.94f))
                        .togetherWith(fadeOut(tween(130)) + scaleOut(tween(160), targetScale = 1.05f))
                } else {
                    // Folder Depth Zoom OUT (stepping back out to the shelf)
                    (fadeIn(tween(170)) + scaleIn(tween(180, easing = FastOutSlowInEasing), initialScale = 1.05f))
                        .togetherWith(fadeOut(tween(120)) + scaleOut(tween(150), targetScale = 0.94f))
                }
            },
            modifier = modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = if (showRightBar) 6.dp else 14.dp, top = 8.dp, bottom = bottomPadding),
            label = "libraryFolderDepthZoom"
        ) { inDetail ->
            if (!inDetail) {
                LibraryLandingContent(
                    uiState = uiState,
                    activeAccent = activeStyle.primaryAccent,
                    reduceMotion = reduceMotion,
                    onContinueGameClick = onContinueGameClick,
                    onResumeSuspendedClick = onResumeSuspendedClick,
                    onCloseSuspendedClick = onCloseSuspendedClick,
                    onSurpriseMeClick = onSurpriseMeClick,
                    onSmartCollectionClick = onSmartCollectionClick,
                    onCustomCollectionClick = onCustomCollectionClick,
                    onCreateCollectionClick = onCreateCollectionClick,
                    onConsoleClick = onConsoleClick
                )
            } else {
                LibraryDetailContent(
                    uiState = uiState,
                    activeAccent = activeStyle.primaryAccent,
                    activeSecondaryAccent = activeStyle.secondaryAccent,
                    reduceMotion = reduceMotion,
                    onBackToConsoles = onBackToConsoles,
                    onCycleSort = onCycleSort,
                    onCycleFilter = onCycleFilter,
                    onGameClick = onGameClick,
                    onCollectionAppClick = onCollectionAppClick,
                    onSelectAlphabetBucket = onSelectAlphabetBucket,
                    onBatchSetPlayStatus = onBatchSetPlayStatus,
                    onBatchScrapeArt = onBatchScrapeArt,
                    onBatchHide = onBatchHide,
                    onBatchAddToCollection = onBatchAddToCollection,
                    onOpenSupportedFiles = onOpenSupportedFiles
                )
            }
        }
    }
}

@Composable
private fun LibraryLandingContent(
    uiState: LibraryUiState,
    activeAccent: Color,
    reduceMotion: Boolean,
    onContinueGameClick: (Int) -> Unit,
    onResumeSuspendedClick: () -> Unit,
    onCloseSuspendedClick: () -> Unit,
    onSurpriseMeClick: () -> Unit,
    onSmartCollectionClick: (SmartCollectionType) -> Unit,
    onCustomCollectionClick: (Int) -> Unit,
    onCreateCollectionClick: () -> Unit,
    onConsoleClick: (Int) -> Unit
) {
    val collectionsRowState = rememberLazyListState()
    val suspended = uiState.suspendedSession
    val hasContinue = uiState.continuePlayingGames.isNotEmpty()
    val smartEntries = SmartCollectionType.entries

    val consoleColumns = ConsoleDecksLayoutMath.COLUMNS
    val consoleRows = ConsoleDecksLayoutMath.VISIBLE_ROWS
    val totalConsolePages = ConsoleDecksLayoutMath.pageCount(uiState.consoles.size)
    val focusedDeckPage = ConsoleDecksLayoutMath.pageForIndex(
        if (uiState.landingSection == LibraryLandingSection.CONSOLE_DECKS) uiState.focusedIndex else uiState.savedConsoleDeckIndex
    ).coerceIn(0, totalConsolePages - 1)

    var displayDeckPage by remember(totalConsolePages) { mutableIntStateOf(focusedDeckPage) }
    var lastDeckPageMs by remember { mutableLongStateOf(0L) }
    var skipDeckSlide by remember { mutableStateOf(false) }

    LaunchedEffect(focusedDeckPage) {
        if (focusedDeckPage != displayDeckPage) {
            val now = SystemClock.uptimeMillis()
            skipDeckSlide = reduceMotion || (lastDeckPageMs > 0L && now - lastDeckPageMs < 220L)
            lastDeckPageMs = now
            displayDeckPage = focusedDeckPage
        }
    }

    KeepListItemVisible(
        state = collectionsRowState,
        focusedIndex = if (uiState.landingSection == LibraryLandingSection.COLLECTIONS) uiState.focusedCollectionIndex else -1
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. Suspended Game + Continue Playing Row (strict 72.dp height preserved)
        if (suspended != null || hasContinue) {
            val headerLabel = when {
                suspended != null && hasContinue -> "SUSPENDED  •  CONTINUE PLAYING"
                suspended != null -> "SUSPENDED GAME"
                else -> "CONTINUE PLAYING"
            }
            val headerHighlighted = uiState.landingSection == LibraryLandingSection.SUSPENDED_GAME ||
                uiState.landingSection == LibraryLandingSection.CONTINUE_PLAYING
            Text(
                text = headerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (headerHighlighted) {
                    if (uiState.landingSection == LibraryLandingSection.SUSPENDED_GAME) LauncherColors.StatusGreen else activeAccent
                } else {
                    LauncherColors.TextMuted
                },
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (suspended != null) {
                    SuspendedGameBannerCard(
                        suspended = suspended,
                        focused = uiState.landingSection == LibraryLandingSection.SUSPENDED_GAME,
                        onResumeClick = onResumeSuspendedClick,
                        onCloseClick = onCloseSuspendedClick,
                        height = 72.dp,
                        modifier = Modifier.weight(if (hasContinue) 1.45f else 1f)
                    )
                    if (hasContinue) {
                        for (slot in 0 until 3) {
                            val game = uiState.continuePlayingGames.getOrNull(slot)
                            if (game != null) {
                                ContinuePlayingCard(
                                    game = game,
                                    focused = uiState.landingSection == LibraryLandingSection.CONTINUE_PLAYING && uiState.focusedContinueIndex == slot,
                                    onClick = { onContinueGameClick(slot) },
                                    height = 72.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    for (slot in 0 until 4) {
                        val game = uiState.continuePlayingGames.getOrNull(slot)
                        if (game != null) {
                            ContinuePlayingCard(
                                game = game,
                                focused = uiState.landingSection == LibraryLandingSection.CONTINUE_PLAYING && uiState.focusedContinueIndex == slot,
                                onClick = { onContinueGameClick(slot) },
                                height = 72.dp,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. Collections Strip (Surprise Me + Smart + Custom + New Collection)
        Text(
            text = "COLLECTIONS",
            style = MaterialTheme.typography.labelSmall,
            color = if (uiState.landingSection == LibraryLandingSection.COLLECTIONS) activeAccent else LauncherColors.TextMuted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        LazyRow(
            state = collectionsRowState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            item(key = "surprise_me_pill") {
                CollectionStripCard(
                    label = "Surprise Me",
                    countLabel = "RNG",
                    accent = LauncherColors.AccentAmber,
                    pinned = false,
                    focused = uiState.landingSection == LibraryLandingSection.COLLECTIONS && uiState.focusedCollectionIndex == 0,
                    isSurprise = true,
                    onClick = onSurpriseMeClick
                )
            }
            itemsIndexed(smartEntries) { idx, smart ->
                val focused = uiState.landingSection == LibraryLandingSection.COLLECTIONS && uiState.focusedCollectionIndex == (1 + idx)
                val count = uiState.smartCollectionCounts[smart] ?: 0
                val smartAccent = when (smart) {
                    SmartCollectionType.ALL_FAVORITES,
                    SmartCollectionType.BEATEN -> LauncherColors.AccentAmber
                    SmartCollectionType.PLAYING -> LauncherColors.StatusGreen
                    else -> LauncherColors.FocusCyan
                }
                CollectionStripCard(
                    label = smart.label,
                    countLabel = "$count",
                    accent = smartAccent,
                    pinned = false,
                    focused = focused,
                    onClick = { onSmartCollectionClick(smart) }
                )
            }
            itemsIndexed(uiState.collections) { idx, col ->
                val stripIdx = 1 + smartEntries.size + idx
                val focused = uiState.landingSection == LibraryLandingSection.COLLECTIONS && uiState.focusedCollectionIndex == stripIdx
                CollectionStripCard(
                    label = col.name,
                    countLabel = "${col.itemKeys.size}",
                    accent = activeAccent,
                    pinned = col.isPinnedToHome,
                    focused = focused,
                    onClick = { onCustomCollectionClick(idx) }
                )
            }
            item(key = "create_collection_pill") {
                val stripIdx = 1 + smartEntries.size + uiState.collections.size
                val focused = uiState.landingSection == LibraryLandingSection.COLLECTIONS && uiState.focusedCollectionIndex == stripIdx
                CollectionStripCard(
                    label = "New",
                    countLabel = "+",
                    accent = activeAccent,
                    pinned = false,
                    focused = focused,
                    isAddButton = true,
                    onClick = onCreateCollectionClick
                )
            }
        }

        // 3. Paged 4x2 Console Decks Header + Page Dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CONSOLE DECKS",
                style = MaterialTheme.typography.labelSmall,
                color = if (uiState.landingSection == LibraryLandingSection.CONSOLE_DECKS) activeAccent else LauncherColors.TextMuted
            )
            if (totalConsolePages > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val maxDots = 7
                    val dotRange = if (totalConsolePages <= maxDots) {
                        0 until totalConsolePages
                    } else {
                        val half = maxDots / 2
                        val start = (displayDeckPage - half).coerceIn(0, totalConsolePages - maxDots)
                        start until (start + maxDots)
                    }
                    for (p in dotRange) {
                        val selected = p == displayDeckPage
                        Box(
                            modifier = Modifier
                                .size(if (selected) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (selected) activeAccent else LauncherColors.TextMuted.copy(alpha = 0.45f))
                                .consoleClickable {
                                    skipDeckSlide = reduceMotion
                                    lastDeckPageMs = SystemClock.uptimeMillis()
                                    displayDeckPage = p
                                }
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%02d / %02d", displayDeckPage + 1, totalConsolePages),
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextSecondary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        // Paged 4x2 Console Decks Grid (zero cut-off rows)
        if (uiState.consoles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No console folders yet. Drop ROMs into /ConsoleFrontEnd/ROMs, pick a custom folder, or sync RomM in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(totalConsolePages, displayDeckPage) {
                        var dragAccum = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                            onDragEnd = {
                                if (dragAccum < -42f && displayDeckPage < totalConsolePages - 1) {
                                    skipDeckSlide = reduceMotion
                                    lastDeckPageMs = SystemClock.uptimeMillis()
                                    displayDeckPage += 1
                                } else if (dragAccum > 42f && displayDeckPage > 0) {
                                    skipDeckSlide = reduceMotion
                                    lastDeckPageMs = SystemClock.uptimeMillis()
                                    displayDeckPage -= 1
                                }
                            }
                        )
                    }
            ) {
                val spacingDp = 8f
                val innerPaddingDp = 4f
                val metrics = ConsoleDecksLayoutMath.computeMetrics(
                    viewportHeightDp = maxHeight.value,
                    spacingDp = spacingDp,
                    innerPaddingDp = innerPaddingDp
                )

                AnimatedContent(
                    targetState = displayDeckPage,
                    transitionSpec = {
                        if (reduceMotion || skipDeckSlide) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val movingDown = targetState > initialState
                            (fadeIn(tween(150)) + slideInVertically(tween(180)) { h ->
                                if (movingDown) h / 5 else -h / 5
                            }).togetherWith(
                                fadeOut(tween(110)) + slideOutVertically(tween(140)) { h ->
                                    if (movingDown) -h / 6 else h / 6
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "consoleDecksPagedTransition"
                ) { page ->
                    val startIndex = ConsoleDecksLayoutMath.pageStartIndex(page)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = innerPaddingDp.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(spacingDp.dp)
                    ) {
                        for (row in 0 until consoleRows) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(metrics.tileHeightDp.dp),
                                horizontalArrangement = Arrangement.spacedBy(spacingDp.dp)
                            ) {
                                for (col in 0 until consoleColumns) {
                                    val globalIndex = startIndex + row * consoleColumns + col
                                    val console = uiState.consoles.getOrNull(globalIndex)
                                    if (console != null) {
                                        ConsoleFolderCard(
                                            console = console,
                                            focused = uiState.landingSection == LibraryLandingSection.CONSOLE_DECKS && globalIndex == uiState.focusedIndex,
                                            onClick = { onConsoleClick(globalIndex) },
                                            tileHeight = metrics.tileHeightDp.dp,
                                            stageHeight = metrics.stageHeightDp.dp,
                                            footerHeight = metrics.footerHeightDp.dp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryDetailContent(
    uiState: LibraryUiState,
    activeAccent: Color,
    activeSecondaryAccent: Color,
    reduceMotion: Boolean,
    onBackToConsoles: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onGameClick: (Int) -> Unit,
    onCollectionAppClick: (Int) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit,
    onBatchSetPlayStatus: (GamePlayStatus) -> Unit,
    onBatchScrapeArt: () -> Unit,
    onBatchHide: (Boolean) -> Unit,
    onBatchAddToCollection: (String) -> Unit,
    onOpenSupportedFiles: (String) -> Unit = {}
) {
    val selectedConsole = uiState.selectedConsole
    val totalGames = uiState.gamesInConsole.size
    val totalItems = totalGames + uiState.collectionApps.size
    val columns = GamesGridLayoutMath.COLUMNS
    val rows = GamesGridLayoutMath.VISIBLE_ROWS
    val totalPages = GamesGridLayoutMath.pageCount(totalItems)
    val focusedPage = GamesGridLayoutMath.pageForIndex(uiState.focusedIndex).coerceIn(0, totalPages - 1)

    val detailKey = selectedConsole?.id
        ?: uiState.selectedSmartCollection?.id
        ?: uiState.selectedCustomCollection?.id
        ?: "detail"
    var displayPage by remember(detailKey, uiState.filterOption, uiState.sortOption, totalPages) {
        mutableIntStateOf(focusedPage)
    }
    var lastPageChangeMs by remember { mutableLongStateOf(0L) }
    var skipPageAnimation by remember { mutableStateOf(false) }

    LaunchedEffect(focusedPage) {
        if (focusedPage != displayPage) {
            val now = SystemClock.uptimeMillis()
            skipPageAnimation = reduceMotion || uiState.alphabetBar.isFocused || (lastPageChangeMs > 0L && now - lastPageChangeMs < 220L)
            lastPageChangeMs = now
            displayPage = focusedPage
        }
    }

    val focusedGame = uiState.gamesInConsole.getOrNull(uiState.focusedIndex)
    val focusedApp = if (focusedGame == null) {
        uiState.collectionApps.getOrNull(uiState.focusedIndex - totalGames)
    } else {
        null
    }
    val focusedDiscCount = focusedGame?.let { MultiDiscGrouper.decodeDiscs(it.discUrisJson).size.coerceAtLeast(1) } ?: 1
    val deckShortLabel = selectedConsole?.shortName
        ?: uiState.selectedSmartCollection?.label?.uppercase()
        ?: uiState.selectedCustomCollection?.name?.uppercase()
        ?: "LIBRARY"

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Top Spotlight Header
        LibrarySpotlightHeader(
            deckShortLabel = deckShortLabel,
            consoleIdForEmblem = selectedConsole?.id ?: focusedGame?.consoleId,
            accentColor = activeAccent,
            secondaryAccent = activeSecondaryAccent,
            focusedGame = focusedGame,
            focusedAppTitle = focusedApp?.shortcut?.label,
            focusedDiscCount = focusedDiscCount,
            sortOption = uiState.sortOption,
            filterOption = uiState.filterOption,
            displayPage = displayPage,
            totalPages = totalPages,
            onBack = onBackToConsoles,
            onCycleSort = onCycleSort,
            onCycleFilter = onCycleFilter,
            focusedGameVerification = focusedGame?.let { uiState.raVerificationByGameId[it.id] },
            onOpenSupportedFiles = onOpenSupportedFiles
        )

        if (uiState.isBatchMode && uiState.selectedBatchGameIds.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(LauncherColors.StatusGreen.copy(alpha = 0.12f))
                    .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "batch_count") {
                    Text(
                        text = "${uiState.selectedBatchGameIds.size} selected:",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.StatusGreen
                    )
                }
                item(key = "batch_playing") {
                    ActionChipButton(label = "Playing", tint = LauncherColors.StatusGreen, onClick = { onBatchSetPlayStatus(GamePlayStatus.PLAYING) })
                }
                item(key = "batch_backlog") {
                    ActionChipButton(label = "Backlog", tint = LauncherColors.FocusCyan, onClick = { onBatchSetPlayStatus(GamePlayStatus.BACKLOG) })
                }
                item(key = "batch_beaten") {
                    ActionChipButton(label = "Beaten", tint = LauncherColors.AccentAmber, onClick = { onBatchSetPlayStatus(GamePlayStatus.BEATEN) })
                }
                item(key = "batch_scrape") {
                    ActionChipButton(label = "Scrape Art", tint = LauncherColors.FocusCyan, onClick = onBatchScrapeArt)
                }
                item(key = "batch_hide") {
                    ActionChipButton(
                        label = if (uiState.filterOption == LibraryFilterOption.HIDDEN) "Unhide" else "Hide",
                        tint = LauncherColors.AccentAmber,
                        onClick = { onBatchHide(uiState.filterOption != LibraryFilterOption.HIDDEN) }
                    )
                }
                uiState.collections.firstOrNull()?.let { firstCol ->
                    item(key = "batch_col") {
                        ActionChipButton(
                            label = "+ ${firstCol.name}",
                            tint = activeAccent,
                            onClick = { onBatchAddToCollection(firstCol.id) }
                        )
                    }
                }
            }
        }

        if (totalItems == 0) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (uiState.filterOption == LibraryFilterOption.HIDDEN) {
                        "No hidden games."
                    } else {
                        "No matching games in this view."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(totalPages, displayPage) {
                            var dragAccum = 0f
                            detectVerticalDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                                onDragEnd = {
                                    if (dragAccum < -42f && displayPage < totalPages - 1) {
                                        skipPageAnimation = reduceMotion
                                        lastPageChangeMs = SystemClock.uptimeMillis()
                                        displayPage += 1
                                    } else if (dragAccum > 42f && displayPage > 0) {
                                        skipPageAnimation = reduceMotion
                                        lastPageChangeMs = SystemClock.uptimeMillis()
                                        displayPage -= 1
                                    }
                                }
                            )
                        }
                ) {
                    val spacingDp = 8f
                    val innerPaddingDp = 5f
                    val metrics = GamesGridLayoutMath.computeMetrics(
                        viewportHeightDp = maxHeight.value,
                        spacingDp = spacingDp,
                        innerPaddingDp = innerPaddingDp
                    )

                    AnimatedContent(
                        targetState = displayPage,
                        transitionSpec = {
                            if (reduceMotion || skipPageAnimation || uiState.alphabetBar.isFocused) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                val movingDown = targetState > initialState
                                (fadeIn(tween(150)) + slideInVertically(tween(180)) { h ->
                                    if (movingDown) h / 5 else -h / 5
                                }).togetherWith(
                                    fadeOut(tween(110)) + slideOutVertically(tween(140)) { h ->
                                        if (movingDown) -h / 6 else h / 6
                                    }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "gamesPagedGridTransition"
                    ) { page ->
                        val startIndex = GamesGridLayoutMath.pageStartIndex(page)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = innerPaddingDp.dp, horizontal = 3.dp),
                            verticalArrangement = Arrangement.spacedBy(spacingDp.dp)
                        ) {
                            for (row in 0 until rows) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(metrics.tileHeightDp.dp),
                                    horizontalArrangement = Arrangement.spacedBy(spacingDp.dp)
                                ) {
                                    for (col in 0 until columns) {
                                        val globalIndex = startIndex + row * columns + col
                                        when {
                                            globalIndex < totalGames -> {
                                                val game = uiState.gamesInConsole[globalIndex]
                                                val discCount = MultiDiscGrouper.decodeDiscs(game.discUrisJson).size.coerceAtLeast(1)
                                                GameBoxArtCard(
                                                    game = game,
                                                    focused = !uiState.alphabetBar.isFocused && globalIndex == uiState.focusedIndex,
                                                    onClick = { onGameClick(globalIndex) },
                                                    discCount = discCount,
                                                    isBatchSelected = game.id in uiState.selectedBatchGameIds,
                                                    showBatchCheckbox = uiState.isBatchMode,
                                                    artHeight = metrics.artHeightDp.dp,
                                                    footerHeight = metrics.footerHeightDp.dp,
                                                    tileHeight = metrics.tileHeightDp.dp,
                                                    hasRetroAchievements = game.id in uiState.raTrackedGameIds,
                                                    raVerificationStatus = uiState.raVerificationByGameId[game.id]?.status,
                                                    isPaused = uiState.suspendedSession?.gameId == game.id,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            globalIndex < totalItems -> {
                                                val appIndex = globalIndex - totalGames
                                                val app = uiState.collectionApps[appIndex]
                                                AppShortcutCard(
                                                    appInfo = app,
                                                    focused = !uiState.alphabetBar.isFocused && globalIndex == uiState.focusedIndex,
                                                    onClick = { onCollectionAppClick(appIndex) },
                                                    tileHeight = metrics.tileHeightDp.dp,
                                                    cleanConsoleTile = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            else -> Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.alphabetBar.visible) {
                    AlphabetFastScrollBar(
                        state = uiState.alphabetBar,
                        accentColor = activeAccent,
                        onSelectBucket = onSelectAlphabetBucket,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionStripCard(
    label: String,
    countLabel: String,
    accent: Color,
    pinned: Boolean,
    focused: Boolean,
    isSurprise: Boolean = false,
    isAddButton: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) accent.copy(alpha = 0.24f) else theme.glassSurface)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accent else theme.glassBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when {
                isAddButton -> Icons.Rounded.Add
                isSurprise -> Icons.Rounded.AutoAwesome
                pinned -> Icons.Rounded.PushPin
                else -> Icons.Rounded.CollectionsBookmark
            },
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (focused) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
            maxLines = 1
        )
        if (!isAddButton) {
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun ActionChipButton(
    label: String,
    tint: Color,
    highlighted: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (highlighted) tint.copy(alpha = 0.22f) else theme.surfaceVariant.copy(alpha = 0.85f))
            .border(1.dp, if (highlighted) tint else theme.glassBorder, RoundedCornerShape(999.dp))
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.invoke()
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}
