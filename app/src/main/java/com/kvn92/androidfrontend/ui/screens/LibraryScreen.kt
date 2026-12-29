package com.kvn92.androidfrontend.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.Disposable
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.data.model.ConsoleDecksLayoutMath
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibraryLandingSection
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.ui.components.AlphabetFastScrollBar
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.GAME_THUMB_TARGET_HEIGHT
import com.kvn92.androidfrontend.ui.components.GAME_THUMB_TARGET_WIDTH
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.VerticalConsoleCarousel
import com.kvn92.androidfrontend.ui.components.consoleClickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.kvn92.androidfrontend.ui.components.SingleScreenListLogic
import com.kvn92.androidfrontend.ui.components.SingleScreenSplitGameList
import com.kvn92.androidfrontend.ui.components.TouchOnlyDetailTopBarOverlay
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalBatterySaver
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.LibraryUiState
import kotlinx.coroutines.delay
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
    isSingleScreenMode: Boolean = false,
    isTouchOnlyMode: Boolean = false,
    onDeckItemFocus: (Int) -> Unit = {},
    onDeckItemClick: (Int) -> Unit = {},
    onDeckItemLongPress: (Int) -> Unit = {},
    onRecentGameClick: (GameItem) -> Unit = {},
    onVisualDeckIndexChange: (Int?) -> Unit = {},
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    onSelectDetailIndex: (Int) -> Unit = {},
    onActivateDetailIndex: (Int) -> Unit = {},
    onDetailItemLongPress: (Int) -> Unit = {},
    onTouchScrollVisibleIndexChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var visualDeckIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(uiState.focusedIndex, uiState.isInDetailView, uiState.deckItems.size) {
        visualDeckIndex = null
        onVisualDeckIndexChange(null)
    }

    val selectedConsole = uiState.selectedConsole
    val landingActiveIndex = visualDeckIndex ?: uiState.focusedIndex
    val activeStyle = ConsolePlatformPalette.forHub(com.kvn92.androidfrontend.data.model.LauncherHub.LIBRARY)
    val reduceMotion = LocalReduceMotion.current

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        AnimatedContent(
            targetState = uiState.isInDetailView,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (!initialState && targetState) {
                    // Choreographed Folder Depth Zoom + Right Wheel Fan IN
                    (fadeIn(tween(200)) +
                        scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.94f) +
                        slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { if (isSingleScreenMode) it / 14 else 0 })
                        .togetherWith(
                            fadeOut(tween(135)) +
                                scaleOut(tween(170), targetScale = 1.05f) +
                                slideOutHorizontally(tween(170)) { if (isSingleScreenMode) -it / 18 else 0 }
                        )
                } else {
                    // Choreographed Folder Depth Zoom OUT back to Console Shelf
                    (fadeIn(tween(180)) +
                        scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 1.05f) +
                        slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { if (isSingleScreenMode) -it / 18 else 0 })
                        .togetherWith(
                            fadeOut(tween(130)) +
                                scaleOut(tween(160), targetScale = 0.94f) +
                                slideOutHorizontally(tween(160)) { if (isSingleScreenMode) it / 14 else 0 }
                        )
                }
            },
            modifier = modifier
                .fillMaxSize()
                .padding(
                    start = if (uiState.isInDetailView) 10.dp else 0.dp,
                    end = if (uiState.isInDetailView) 10.dp else 0.dp,
                    top = if (uiState.isInDetailView) 6.dp else 0.dp,
                    bottom = when {
                        uiState.isInDetailView -> 4.dp
                        isSingleScreenMode && !isTouchOnlyMode && showFloatingPrompts -> 46.dp
                        else -> 0.dp
                    }
                ),
            label = "libraryFolderDepthZoom"
        ) { inDetail ->
            if (!inDetail) {
                LibraryLandingContent(
                    uiState = uiState,
                    reduceMotion = reduceMotion,
                    isSingleScreenMode = isSingleScreenMode,
                    visualDeckIndex = visualDeckIndex,
                    onVisualDeckIndexChange = { idx ->
                        visualDeckIndex = idx
                        onVisualDeckIndexChange(idx)
                    },
                    onDeckItemFocus = onDeckItemFocus,
                    onDeckItemClick = onDeckItemClick,
                    onDeckItemLongPress = onDeckItemLongPress,
                    onRecentGameClick = onRecentGameClick
                )
            } else {
                LibraryDetailContent(
                    uiState = uiState,
                    activeAccent = activeStyle.primaryAccent,
                    activeSecondaryAccent = activeStyle.secondaryAccent,
                    reduceMotion = reduceMotion,
                    isSingleScreenMode = isSingleScreenMode,
                    isTouchOnlyMode = isTouchOnlyMode,
                    showFloatingPrompts = showFloatingPrompts,
                    onBackToConsoles = onBackToConsoles,
                    onCycleSort = onCycleSort,
                    onCycleFilter = onCycleFilter,
                    onToggleBatchMode = onToggleBatchMode,
                    onOpenSearch = onOpenSearch,
                    onGameClick = onGameClick,
                    onCollectionAppClick = onCollectionAppClick,
                    onSelectDetailIndex = onSelectDetailIndex,
                    onActivateDetailIndex = onActivateDetailIndex,
                    onDetailItemLongPress = onDetailItemLongPress,
                    onTouchScrollVisibleIndexChanged = onTouchScrollVisibleIndexChanged,
                    onSelectAlphabetBucket = onSelectAlphabetBucket,
                    onBatchSetPlayStatus = onBatchSetPlayStatus,
                    onBatchScrapeArt = onBatchScrapeArt,
                    onBatchHide = onBatchHide,
                    onBatchAddToCollection = onBatchAddToCollection,
                    onOpenSupportedFiles = onOpenSupportedFiles,
                    onPrioritizeVisibleCovers = onPrioritizeVisibleCovers
                )
            }
        }
    }
}

@Composable
private fun LibraryLandingContent(
    uiState: LibraryUiState,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    visualDeckIndex: Int?,
    onVisualDeckIndexChange: (Int?) -> Unit,
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit,
    onRecentGameClick: (GameItem) -> Unit
) {
    val context = LocalContext.current
    val totalDecks = uiState.deckItems.size
    val displayIndex = (visualDeckIndex ?: uiState.focusedIndex)
        .coerceIn(0, (totalDecks - 1).coerceAtLeast(0))
    val activeDeckId = uiState.deckItems.getOrNull(displayIndex)?.id
    val recentGamesByConsoleId = remember(uiState.continuePlayingGames) {
        uiState.continuePlayingGames.groupBy { it.consoleId }
    }

    val batterySaver = LocalBatterySaver.current
    // Pre-warm Page 1's lightweight grid thumbnails after resting 450ms on a console folder (paused in Battery Saver).
    LaunchedEffect(activeDeckId, uiState.previewCoverUrlsByDeckId, batterySaver) {
        if (batterySaver) return@LaunchedEffect
        val urls = activeDeckId?.let { uiState.previewCoverUrlsByDeckId[it] }.orEmpty().take(12)
        if (urls.isEmpty()) return@LaunchedEffect
        delay(450L)
        val loader = context.imageLoader
        val disposables = mutableListOf<Disposable>()
        try {
            urls.forEach { url ->
                disposables += loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(GAME_THUMB_TARGET_WIDTH, GAME_THUMB_TARGET_HEIGHT)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .crossfade(false)
                        .build()
                )
            }
            kotlinx.coroutines.awaitCancellation()
        } finally {
            disposables.forEach { it.dispose() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.deckItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No library folders yet. Drop ROMs into /ConsoleFrontEnd/ROMs or pick a custom folder in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            VerticalConsoleCarousel(
                items = uiState.deckItems,
                focusedIndex = uiState.focusedIndex,
                reduceMotion = reduceMotion,
                isSingleScreenMode = isSingleScreenMode,
                isCloudRomm = false,
                recentGamesByConsoleId = recentGamesByConsoleId,
                continuePlayingGames = uiState.continuePlayingGames,
                onDeckItemFocus = onDeckItemFocus,
                onDeckItemClick = onDeckItemClick,
                onDeckItemLongPress = onDeckItemLongPress,
                onVisualCenterIndexChange = onVisualDeckIndexChange,
                onRecentGameClick = onRecentGameClick,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun LibraryDetailContent(
    uiState: LibraryUiState,
    activeAccent: Color,
    activeSecondaryAccent: Color,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    isTouchOnlyMode: Boolean,
    showFloatingPrompts: Boolean,
    onBackToConsoles: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onToggleBatchMode: () -> Unit,
    onOpenSearch: () -> Unit,
    onGameClick: (Int) -> Unit,
    onCollectionAppClick: (Int) -> Unit,
    onSelectDetailIndex: (Int) -> Unit,
    onActivateDetailIndex: (Int) -> Unit,
    onDetailItemLongPress: (Int) -> Unit,
    onTouchScrollVisibleIndexChanged: (Int) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit,
    onBatchSetPlayStatus: (GamePlayStatus) -> Unit,
    onBatchScrapeArt: () -> Unit,
    onBatchHide: (Boolean) -> Unit,
    onBatchAddToCollection: (String) -> Unit,
    onOpenSupportedFiles: (String) -> Unit = {},
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {}
) {
    val context = LocalContext.current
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
    var isFastScrollActive by remember(detailKey) { mutableStateOf(false) }
    var fastScrollPulse by remember(detailKey) { mutableIntStateOf(0) }
    var pageInitialized by remember(detailKey) { mutableStateOf(false) }

    LaunchedEffect(focusedPage) {
        if (focusedPage != displayPage) {
            val now = SystemClock.uptimeMillis()
            skipPageAnimation = reduceMotion || uiState.alphabetBar.isFocused || (lastPageChangeMs > 0L && now - lastPageChangeMs < 220L)
            lastPageChangeMs = now
            displayPage = focusedPage
        }
    }

    LaunchedEffect(displayPage, detailKey) {
        if (pageInitialized) {
            isFastScrollActive = true
            fastScrollPulse += 1
        } else {
            pageInitialized = true
        }
    }

    LaunchedEffect(fastScrollPulse, isFastScrollActive, uiState.alphabetBar.isFocused) {
        if (isFastScrollActive && !uiState.alphabetBar.isFocused) {
            delay(1800L)
            isFastScrollActive = false
        }
    }

    LaunchedEffect(detailKey, displayPage, totalGames) {
        val start = GamesGridLayoutMath.pageStartIndex(displayPage)
        val end = (start + GamesGridLayoutMath.ITEMS_PER_PAGE).coerceAtMost(totalGames)
        val visibleUrls = buildList {
            for (i in start until end) {
                uiState.gamesInConsole[i].boxArtUrl?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        onPrioritizeVisibleCovers(visibleUrls)
    }

    val batterySaver = LocalBatterySaver.current
    // Quietly prefetch next page's thumbnails when idle (skipped in Battery Saver).
    LaunchedEffect(displayPage, detailKey, totalGames, batterySaver) {
        if (batterySaver) return@LaunchedEffect
        val nextPageStart = GamesGridLayoutMath.pageStartIndex(displayPage + 1)
        if (nextPageStart >= totalGames) return@LaunchedEffect
        delay(500L)
        val loader = context.imageLoader
        val end = (nextPageStart + GamesGridLayoutMath.ITEMS_PER_PAGE).coerceAtMost(totalGames)
        val disposables = mutableListOf<Disposable>()
        try {
            for (i in nextPageStart until end) {
                val url = uiState.gamesInConsole[i].boxArtUrl?.takeIf { it.isNotBlank() } ?: continue
                disposables += loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(GAME_THUMB_TARGET_WIDTH, GAME_THUMB_TARGET_HEIGHT)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .build()
                )
            }
            kotlinx.coroutines.awaitCancellation()
        } finally {
            disposables.forEach { it.dispose() }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (uiState.isBatchMode && uiState.selectedBatchGameIds.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LauncherColors.StatusGreen.copy(alpha = 0.12f))
                    .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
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
            Box(modifier = Modifier.fillMaxSize()) {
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
                if (isSingleScreenMode && isTouchOnlyMode) {
                    val headerTitle = selectedConsole?.name
                        ?: uiState.selectedSmartCollection?.label
                        ?: uiState.selectedCustomCollection?.name
                        ?: "Library"
                    TouchOnlyDetailTopBarOverlay(
                        visible = true,
                        title = headerTitle,
                        subtitleBadge = "${uiState.sortOption.label} • ${uiState.filterOption.label}",
                        accentColor = activeAccent,
                        isBatchMode = uiState.isBatchMode,
                        showSearchButton = true,
                        showSyncButton = false,
                        onBack = onBackToConsoles,
                        onCycleSort = onCycleSort,
                        onCycleFilter = onCycleFilter,
                        onToggleSelect = onToggleBatchMode,
                        onSearchOrSync = onOpenSearch,
                        onTopEdgeTap = {},
                        onInteraction = {},
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        } else if (isSingleScreenMode) {
            var topBarVisible by remember(detailKey, isTouchOnlyMode) { mutableStateOf(isTouchOnlyMode) }
            var topBarWakePulse by remember(detailKey) { mutableIntStateOf(0) }
            LaunchedEffect(isTouchOnlyMode, topBarWakePulse, uiState.isBatchMode) {
                if (!isTouchOnlyMode) {
                    topBarVisible = false
                    return@LaunchedEffect
                }
                topBarVisible = true
                if (!uiState.isBatchMode) {
                    delay(3500L)
                    topBarVisible = false
                }
            }
            val wakeTopBar: () -> Unit = {
                if (isTouchOnlyMode) {
                    topBarVisible = true
                    topBarWakePulse += 1
                }
            }
            val headerTitle = selectedConsole?.name
                ?: uiState.selectedSmartCollection?.label
                ?: uiState.selectedCustomCollection?.name
                ?: "Library"
            val headerSub = "$totalItems ${if (totalItems == 1) "item" else "items"} • ${uiState.sortOption.label} • ${uiState.filterOption.label}"

            val isDefaultSort = uiState.sortOption == LibrarySortOption.TITLE_ASC
            val isDefaultFilter = uiState.filterOption == LibraryFilterOption.ALL
            val sortFilterChipLabel = remember(uiState.sortOption, uiState.filterOption) {
                if (SingleScreenListLogic.shouldShowSortFilterChip(isDefaultSort, isDefaultFilter)) {
                    when {
                        !isDefaultSort && !isDefaultFilter -> "${uiState.sortOption.label} • ${uiState.filterOption.label}"
                        !isDefaultSort -> "Sort: ${uiState.sortOption.label}"
                        else -> "Filter: ${uiState.filterOption.label}"
                    }
                } else {
                    null
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            ) {
                SingleScreenSplitGameList(
                    games = uiState.gamesInConsole,
                    collectionApps = uiState.collectionApps,
                    focusedIndex = uiState.focusedIndex,
                    accentColor = activeAccent,
                    isTouchOnlyMode = isTouchOnlyMode,
                    isRommMode = false,
                    isMultiConsoleFolder = selectedConsole == null,
                    sortFilterChipLabel = sortFilterChipLabel,
                    onSortFilterChipClick = {
                        if (!isDefaultFilter) onCycleFilter() else onCycleSort()
                    },
                    isBatchMode = uiState.isBatchMode,
                    selectedBatchGameIds = uiState.selectedBatchGameIds,
                    runningGameIds = uiState.runningGameIds,
                    raTrackedGameIds = uiState.raTrackedGameIds,
                    alphabetBar = uiState.alphabetBar,
                    onSelectIndex = onSelectDetailIndex,
                    onActivateIndex = onActivateDetailIndex,
                    onLongPressIndex = onDetailItemLongPress,
                    onSelectAlphabetBucket = onSelectAlphabetBucket,
                    onTouchScrollVisibleIndexChanged = onTouchScrollVisibleIndexChanged,
                    onListScrollActivity = wakeTopBar,
                    onLeftPaneTap = wakeTopBar,
                    onPrioritizeVisibleCovers = onPrioritizeVisibleCovers,
                    topContentPaddingDp = if (isTouchOnlyMode && topBarVisible) 58 else 8,
                    bottomContentPaddingDp = if (!isTouchOnlyMode && showFloatingPrompts) 52 else 10,
                    modifier = Modifier.fillMaxSize()
                )

                if (isTouchOnlyMode) {
                    TouchOnlyDetailTopBarOverlay(
                        visible = topBarVisible,
                        title = headerTitle,
                        subtitleBadge = headerSub,
                        accentColor = activeAccent,
                        isBatchMode = uiState.isBatchMode,
                        showSearchButton = true,
                        showSyncButton = false,
                        onBack = onBackToConsoles,
                        onCycleSort = onCycleSort,
                        onCycleFilter = onCycleFilter,
                        onToggleSelect = onToggleBatchMode,
                        onSearchOrSync = onOpenSearch,
                        onTopEdgeTap = wakeTopBar,
                        onInteraction = wakeTopBar,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        } else {
            val showFastScrollOverlay = uiState.alphabetBar.visible &&
                (uiState.alphabetBar.isFocused || isFastScrollActive)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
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
                    val innerPaddingDp = 4f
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
                                .padding(vertical = innerPaddingDp.dp, horizontal = 2.dp),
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
                                                    isRunning = game.id in uiState.runningGameIds,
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

                // Subtle right-edge touch trigger reveals the auto-hidden A-Z fast scroll bar on touch devices
                if (uiState.alphabetBar.visible && !showFastScrollOverlay) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(22.dp)
                            .pointerInput(detailKey) {
                                detectTapGestures(
                                    onTap = {
                                        isFastScrollActive = true
                                        fastScrollPulse += 1
                                    }
                                )
                            }
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showFastScrollOverlay,
                    enter = fadeIn(tween(140)) + slideInHorizontally(tween(160)) { it / 2 },
                    exit = fadeOut(tween(220)) + slideOutHorizontally(tween(200)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LauncherColors.Surface.copy(alpha = 0.88f))
                            .border(1.dp, activeAccent.copy(alpha = 0.34f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        AlphabetFastScrollBar(
                            state = uiState.alphabetBar,
                            accentColor = activeAccent,
                            onSelectBucket = { bucket ->
                                isFastScrollActive = true
                                fastScrollPulse += 1
                                onSelectAlphabetBucket(bucket)
                            },
                            modifier = Modifier.fillMaxHeight()
                        )
                    }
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
