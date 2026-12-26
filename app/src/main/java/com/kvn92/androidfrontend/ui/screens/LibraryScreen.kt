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
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ContinuePlayingCard
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.LibrarySpotlightHeader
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
    onDeckItemClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedConsole = uiState.selectedConsole
    val activeStyle = when {
        selectedConsole != null -> ConsolePlatformPalette.forConsoleId(selectedConsole.id)
        uiState.isInDetailView -> {
            val game = uiState.gamesInConsole.getOrNull(uiState.focusedIndex)
            ConsolePlatformPalette.forConsoleId(game?.consoleId)
        }
        else -> when (val focusedItem = uiState.deckItems.getOrNull(uiState.focusedIndex)) {
            is com.kvn92.androidfrontend.data.model.LibraryDeckItem.BuiltInFolder ->
                ConsolePlatformPalette.forConsoleId(focusedItem.kind.paletteKey)
            is com.kvn92.androidfrontend.data.model.LibraryDeckItem.CustomCollectionFolder ->
                ConsolePlatformPalette.forConsoleId("folder_collection")
            is com.kvn92.androidfrontend.data.model.LibraryDeckItem.ConsoleDeck ->
                ConsolePlatformPalette.forConsoleId(focusedItem.console.id)
            null -> ConsolePlatformPalette.forHub(com.kvn92.androidfrontend.data.model.LauncherHub.LIBRARY)
        }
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
                    onDeckItemClick = onDeckItemClick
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
    onDeckItemClick: (Int) -> Unit
) {
    val consoleColumns = ConsoleDecksLayoutMath.COLUMNS
    val consoleRows = ConsoleDecksLayoutMath.VISIBLE_ROWS
    val totalDeckPages = ConsoleDecksLayoutMath.pageCount(uiState.deckItems.size)
    val focusedDeckPage = ConsoleDecksLayoutMath.pageForIndex(uiState.focusedIndex)
        .coerceIn(0, (totalDeckPages - 1).coerceAtLeast(0))

    var displayDeckPage by remember(totalDeckPages) { mutableIntStateOf(focusedDeckPage) }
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

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Unified top-left page title matching SettingsScreen, with page dots/counter on the right
        Box(modifier = Modifier.padding(horizontal = 4.dp)) {
            com.kvn92.androidfrontend.ui.components.StylizedPageTitle(
                title = "Library",
                accentColor = activeAccent,
                trailing = {
                    if (totalDeckPages > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val maxDots = 7
                            val dotRange = if (totalDeckPages <= maxDots) {
                                0 until totalDeckPages
                            } else {
                                val half = maxDots / 2
                                val start = (displayDeckPage - half).coerceIn(0, totalDeckPages - maxDots)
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
                                text = String.format(Locale.US, "%02d / %02d", displayDeckPage + 1, totalDeckPages),
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextSecondary,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }
            )
        }

        // Paged 4x2 Unified Folders Grid (All -> Recent -> Favourites -> Custom Collections -> Consoles)
        if (uiState.deckItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No library folders yet. Drop ROMs into /ConsoleFrontEnd/ROMs, pick a custom folder, or enable folders in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(totalDeckPages, displayDeckPage) {
                        var dragAccum = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                            onDragEnd = {
                                if (dragAccum < -42f && displayDeckPage < totalDeckPages - 1) {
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
                                    val deckItem = uiState.deckItems.getOrNull(globalIndex)
                                    if (deckItem != null) {
                                        com.kvn92.androidfrontend.ui.components.LibraryDeckFolderCard(
                                            item = deckItem,
                                            focused = globalIndex == uiState.focusedIndex,
                                            onClick = { onDeckItemClick(globalIndex) },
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
                                                    consoleBadgeText = if (selectedConsole == null) {
                                                        ConsolePlatformPalette.forConsoleId(game.consoleId).monogram
                                                    } else {
                                                        null
                                                    },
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
            .clip(ConsolePlateShapes.Chip)
            .background(if (highlighted) tint.copy(alpha = 0.22f) else theme.surfaceVariant.copy(alpha = 0.85f))
            .border(1.dp, if (highlighted) tint else theme.glassBorder, ConsolePlateShapes.Chip)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.invoke()
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}
