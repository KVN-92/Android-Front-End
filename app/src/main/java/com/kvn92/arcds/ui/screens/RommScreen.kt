package com.kvn92.arcds.ui.screens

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.Disposable
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.GamesGridLayoutMath
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibrarySortOption
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.data.model.QuickFolderViewPreset
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.ui.components.AlphabetFastScrollBar
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ConsolePulsingLoader
import com.kvn92.arcds.ui.components.ConsoleSegmentedBar
import com.kvn92.arcds.ui.components.GAME_LOW_RES_HEIGHT
import com.kvn92.arcds.ui.components.GAME_LOW_RES_WIDTH
import com.kvn92.arcds.ui.components.GAME_THUMB_TARGET_HEIGHT
import com.kvn92.arcds.ui.components.GAME_THUMB_TARGET_WIDTH
import com.kvn92.arcds.ui.components.GameBoxArtCard
import com.kvn92.arcds.ui.components.InterchangeableConsoleStage
import com.kvn92.arcds.ui.components.InterchangeableGamesStage
import com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.VerticalConsoleCarousel
import com.kvn92.arcds.ui.components.consoleClickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.kvn92.arcds.ui.components.SingleScreenListLogic
import com.kvn92.arcds.ui.components.SingleScreenSplitGameList
import com.kvn92.arcds.ui.components.SplitLeftPaneMode
import com.kvn92.arcds.ui.components.TouchOnlyDetailTopBarOverlay
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.components.QuickSortFilterDialog
import com.kvn92.arcds.ui.components.RommGameActionDrawer
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.RommInstallFilter
import com.kvn92.arcds.viewmodel.RommLoginSlot
import com.kvn92.arcds.viewmodel.RommUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale

@Composable
fun RommScreen(
    uiState: RommUiState,
    onSyncClick: () -> Unit,
    onGameClick: (Int) -> Unit,
    onDeckItemFocus: (Int) -> Unit = {},
    onDeckItemClick: (Int) -> Unit = {},
    onVisualDeckIndexChange: (Int?) -> Unit = {},
    onBackToConsoles: () -> Unit = {},
    onCycleSort: () -> Unit = {},
    onCycleFilter: () -> Unit = {},
    onSelectSystemFilter: (String?) -> Unit = {},
    onToggleBatchMode: () -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onDownloadSelectedBatch: () -> Unit = {},
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSearch: () -> Unit = {},
    onConnectRomm: (String, String, String, String, RommAuthMode) -> Unit = { _, _, _, _, _ -> },
    onLoginFocusSlotChange: (RommLoginSlot) -> Unit = {},
    onAuthModeChange: (RommAuthMode) -> Unit = {},
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    onCheckHighResCached: (String?) -> Boolean = { false },
    isSingleScreenMode: Boolean = false,
    isTouchOnlyMode: Boolean = false,
    onSelectDetailIndex: (Int) -> Unit = {},
    onActivateDetailIndex: (Int) -> Unit = {},
    onDetailItemLongPress: (Int) -> Unit = {},
    onTouchScrollVisibleIndexChanged: (Int) -> Unit = {},
    onOpenQuickSortFilter: () -> Unit = {},
    onSelectSortOption: (LibrarySortOption) -> Unit = {},
    onSelectInstallFilter: (RommInstallFilter) -> Unit = {},
    onResetSortFilter: () -> Unit = {},
    onDismissQuickSortFilter: () -> Unit = {},
    onActivateActionMenuRow: (Int) -> Unit = {},
    onDismissActionMenu: () -> Unit = {},
    descriptionScrollEvents: SharedFlow<Int>? = null,
    carouselConfig: CarouselCustomizationConfig = CarouselCustomizationConfig.Default,
    consoleScreenConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.defaultFor(
        LibraryScreenScope.CONSOLE_SCREEN,
        isSingleScreenMode
    ).copy(carouselConfig = carouselConfig),
    gamesScreenConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.defaultFor(
        LibraryScreenScope.GAMES_SCREEN,
        isSingleScreenMode
    ),
    onSelectQuickViewPreset: ((QuickFolderViewPreset) -> Unit)? = null,
    onCustomizeThisScreen: ((String?) -> Unit)? = null,
    modifier: Modifier = Modifier,
    showFloatingPrompts: Boolean = true
) {
    if (!uiState.isConfigured) {
        RommAuthSplitPage(
            initialUrl = uiState.serverUrl,
            initialUsername = uiState.username,
            initialPassword = uiState.password,
            initialToken = uiState.apiToken,
            initialAuthMode = uiState.rommLoginAuthMode,
            testTagPrefix = "romm",
            formTitle = "Connect to RomM Server",
            saveButtonLabel = "Connect Server",
            isBusy = uiState.isSyncing,
            statusError = uiState.statusMessage.takeIf { it.isNotBlank() && !uiState.isSyncing },
            externalFocusedSlot = uiState.rommLoginSlot,
            externalAuthMode = uiState.rommLoginAuthMode,
            externalActivationPulse = uiState.rommLoginActivationPulse,
            externalActivatedSlot = uiState.rommLoginActivatedSlot,
            onFocusSlotChanged = onLoginFocusSlotChange,
            onAuthModeChanged = onAuthModeChange,
            onSave = onConnectRomm,
            modifier = modifier
        )
        return
    }

    var visualDeckIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(uiState.deckFocusedIndex, uiState.isInDetailView, uiState.deckItems.size) {
        visualDeckIndex = null
        onVisualDeckIndexChange(null)
    }

    val selectedConsole = uiState.selectedConsole
    val landingActiveIndex = visualDeckIndex ?: uiState.deckFocusedIndex
    val activeStyle = ConsolePlatformPalette.forHub(LauncherHub.ROMM)
    val reduceMotion = LocalReduceMotion.current

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        Box(modifier = modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = uiState.isInDetailView,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else if (!initialState && targetState) {
                        (fadeIn(tween(200)) +
                            scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.94f) +
                            slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { if (isSingleScreenMode) it / 14 else 0 })
                            .togetherWith(
                                fadeOut(tween(135)) +
                                    scaleOut(tween(170), targetScale = 1.05f) +
                                    slideOutHorizontally(tween(170)) { if (isSingleScreenMode) -it / 18 else 0 }
                            )
                    } else {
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (uiState.isInDetailView) 10.dp else 0.dp,
                        end = if (uiState.isInDetailView) 10.dp else 0.dp,
                        top = if (uiState.isInDetailView) 6.dp else 0.dp,
                        bottom = if (uiState.isInDetailView) 4.dp else 0.dp
                    ),
                label = "rommFolderDepthZoom"
            ) { inDetail ->
                if (!inDetail) {
                    RommLandingContent(
                        uiState = uiState,
                        activeAccent = activeStyle.primaryAccent,
                        reduceMotion = reduceMotion,
                        isSingleScreenMode = isSingleScreenMode,
                        showFloatingPrompts = isSingleScreenMode && !isTouchOnlyMode && showFloatingPrompts,
                        consoleScreenConfig = consoleScreenConfig,
                        visualDeckIndex = visualDeckIndex,
                        onVisualDeckIndexChange = { idx ->
                            visualDeckIndex = idx
                            onVisualDeckIndexChange(idx)
                        },
                        onDeckItemFocus = onDeckItemFocus,
                        onDeckItemClick = onDeckItemClick,
                        onSyncClick = onSyncClick
                    )
                } else {
                    RommDetailContent(
                        uiState = uiState,
                        activeAccent = activeStyle.primaryAccent,
                        activeSecondaryAccent = activeStyle.secondaryAccent,
                        reduceMotion = reduceMotion,
                        isSingleScreenMode = isSingleScreenMode,
                        isTouchOnlyMode = isTouchOnlyMode,
                        showFloatingPrompts = showFloatingPrompts,
                        gamesScreenConfig = gamesScreenConfig,
                        onBackToConsoles = onBackToConsoles,
                        onCycleSort = onCycleSort,
                        onCycleFilter = onCycleFilter,
                        onOpenQuickSortFilter = onOpenQuickSortFilter,
                        onToggleBatchMode = onToggleBatchMode,
                        onToggleSelectAll = onToggleSelectAll,
                        onDownloadSelectedBatch = onDownloadSelectedBatch,
                        onSyncClick = onSyncClick,
                        onOpenDownloads = onOpenDownloads,
                        onGameClick = onGameClick,
                        onSelectDetailIndex = onSelectDetailIndex,
                        onActivateDetailIndex = onActivateDetailIndex,
                        onDetailItemLongPress = onDetailItemLongPress,
                        onTouchScrollVisibleIndexChanged = onTouchScrollVisibleIndexChanged,
                        onSelectAlphabetBucket = onSelectAlphabetBucket,
                        onPrioritizeVisibleCovers = onPrioritizeVisibleCovers,
                        onCheckHighResCached = onCheckHighResCached,
                        descriptionScrollEvents = descriptionScrollEvents
                    )
                }
            }

            if (uiState.showQuickSortFilterDialog) {
                val activePreset = QuickFolderViewPreset.entries.firstOrNull {
                    it.viewEngine == gamesScreenConfig.viewEngine &&
                        it.metadataPlacement == gamesScreenConfig.metadataPlacement
                }
                QuickSortFilterDialog(
                    title = "Sort & Filter RomM",
                    sortLabels = LibrarySortOption.entries.map { it.label },
                    selectedSortIndex = LibrarySortOption.entries.indexOf(uiState.sortOption).coerceAtLeast(0),
                    filterLabels = RommInstallFilter.entries.map { it.label },
                    selectedFilterIndex = RommInstallFilter.entries.indexOf(uiState.installFilter).coerceAtLeast(0),
                    focusedRowIndex = uiState.quickSortFilterFocusIndex,
                    onSelectSortIndex = { idx ->
                        LibrarySortOption.entries.getOrNull(idx)?.let(onSelectSortOption)
                    },
                    onSelectFilterIndex = { idx ->
                        RommInstallFilter.entries.getOrNull(idx)?.let(onSelectInstallFilter)
                    },
                    onOpenSearch = {
                        onDismissQuickSortFilter()
                        onOpenSearch()
                    },
                    onResetDefault = onResetSortFilter,
                    onDismiss = onDismissQuickSortFilter,
                    viewModePresets = if (onSelectQuickViewPreset != null) QuickFolderViewPreset.entries else emptyList(),
                    activeViewModePreset = activePreset,
                    onSelectViewModePreset = onSelectQuickViewPreset,
                    onCustomizeThisScreen = onCustomizeThisScreen?.let { cb ->
                        {
                            onDismissQuickSortFilter()
                            cb(selectedConsole?.id)
                        }
                    }
                )
            }

            val menuGame = uiState.actionMenuGame
            if (menuGame != null) {
                RommGameActionDrawer(
                    game = menuGame,
                    queueItem = uiState.queueStatusesByGameId[menuGame.id],
                    isInstalledLocally = menuGame.id in uiState.locallyInstalledGameIds,
                    isBatchMode = uiState.isBatchMode,
                    selectedBatchCount = uiState.selectedGameIds.size,
                    focusedIndex = uiState.actionMenuFocusedIndex,
                    onActivateRow = onActivateActionMenuRow,
                    onDismiss = onDismissActionMenu
                )
            }
        }
    }
}

@Composable
private fun RommLandingContent(
    uiState: RommUiState,
    activeAccent: Color,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    showFloatingPrompts: Boolean,
    consoleScreenConfig: LibraryScreenCustomizationConfig,
    visualDeckIndex: Int?,
    onVisualDeckIndexChange: (Int?) -> Unit,
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onSyncClick: () -> Unit
) {
    val context = LocalContext.current
    val orderedDeck = remember(uiState.deckItems, consoleScreenConfig.consoleSortOrder, consoleScreenConfig.smartFoldersPlacement) {
        InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(uiState.deckItems, consoleScreenConfig)
    }
    val focusedDeckId = uiState.deckItems.getOrNull(uiState.deckFocusedIndex)?.id
    val mappedFocusedIndex = remember(orderedDeck, focusedDeckId, uiState.deckFocusedIndex) {
        val idx = focusedDeckId?.let { id -> orderedDeck.indexOfFirst { it.id == id } } ?: -1
        if (idx >= 0) idx else uiState.deckFocusedIndex.coerceIn(0, (orderedDeck.size - 1).coerceAtLeast(0))
    }
    val mapToOriginalIndex: (Int) -> Int = { orderedIdx ->
        val itemId = orderedDeck.getOrNull(orderedIdx)?.id
        val orig = itemId?.let { id -> uiState.deckItems.indexOfFirst { it.id == id } } ?: -1
        if (orig >= 0) orig else orderedIdx.coerceIn(0, (uiState.deckItems.size - 1).coerceAtLeast(0))
    }

    val totalDecks = uiState.deckItems.size
    val displayIndex = (visualDeckIndex ?: uiState.deckFocusedIndex)
        .coerceIn(0, (totalDecks - 1).coerceAtLeast(0))
    val activeDeckId = uiState.deckItems.getOrNull(displayIndex)?.id

    // Pre-warm Page 1's 20 ultra-lightweight low-res covers after hovering 120ms on a console folder.
    LaunchedEffect(activeDeckId, uiState.previewCoverUrlsByDeckId) {
        val urls = activeDeckId?.let { uiState.previewCoverUrlsByDeckId[it] }.orEmpty()
        if (urls.isEmpty()) return@LaunchedEffect
        delay(120L)
        val loader = context.imageLoader
        val disposables = mutableListOf<Disposable>()
        try {
            urls.forEach { url ->
                disposables += loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(GAME_LOW_RES_WIDTH, GAME_LOW_RES_HEIGHT)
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
        if (orderedDeck.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    if (uiState.isSyncing) {
                        ConsolePulsingLoader(accentColor = activeAccent, compact = false)
                    }
                    Text(
                        text = when {
                            uiState.isSyncing -> uiState.statusMessage.ifBlank { "Syncing your RomM server..." }
                            uiState.statusMessage.isNotBlank() -> uiState.statusMessage
                            else -> "No cloud ROMs synced yet. Press Sync (or L3) to pull your RomM server."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LauncherColors.TextMuted
                    )
                    if (!uiState.isSyncing) {
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Control)
                                .background(activeAccent.copy(alpha = 0.22f))
                                .border(1.dp, activeAccent.copy(alpha = 0.80f), ConsolePlateShapes.Control)
                                .consoleClickable(onClick = onSyncClick)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CloudSync, null, tint = activeAccent, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Sync Server",
                                style = MaterialTheme.typography.labelMedium,
                                color = LauncherColors.TextPrimary
                            )
                        }
                    }
                }
            }
        } else {
            InterchangeableConsoleStage(
                items = orderedDeck,
                focusedIndex = mappedFocusedIndex,
                config = consoleScreenConfig,
                isSingleScreenMode = isSingleScreenMode,
                reduceMotion = reduceMotion,
                isCloudRomm = true,
                showFloatingPrompts = showFloatingPrompts,
                onDeckItemFocus = { onDeckItemFocus(mapToOriginalIndex(it)) },
                onDeckItemClick = { onDeckItemClick(mapToOriginalIndex(it)) },
                onVisualCenterIndexChange = { idx ->
                    onVisualDeckIndexChange(idx?.let(mapToOriginalIndex))
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun RommDetailContent(
    uiState: RommUiState,
    activeAccent: Color,
    activeSecondaryAccent: Color,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    isTouchOnlyMode: Boolean,
    showFloatingPrompts: Boolean,
    gamesScreenConfig: LibraryScreenCustomizationConfig,
    onBackToConsoles: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onOpenQuickSortFilter: () -> Unit,
    onToggleBatchMode: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onDownloadSelectedBatch: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenDownloads: () -> Unit,
    onGameClick: (Int) -> Unit,
    onSelectDetailIndex: (Int) -> Unit,
    onActivateDetailIndex: (Int) -> Unit,
    onDetailItemLongPress: (Int) -> Unit,
    onTouchScrollVisibleIndexChanged: (Int) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit,
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    onCheckHighResCached: (String?) -> Boolean = { false },
    descriptionScrollEvents: SharedFlow<Int>? = null
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val selectedConsole = uiState.selectedConsole
    val totalGames = uiState.cloudGames.size
    val columns = GamesGridLayoutMath.COLUMNS
    val rows = GamesGridLayoutMath.VISIBLE_ROWS
    val totalPages = GamesGridLayoutMath.pageCount(totalGames)
    val focusedPage = GamesGridLayoutMath.pageForIndex(uiState.focusedIndex).coerceIn(0, totalPages - 1)

    val detailKey = selectedConsole?.id ?: "romm_all"
    var displayPage by remember(detailKey, uiState.installFilter, uiState.sortOption, totalPages) {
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
                val game = uiState.cloudGames[i]
                game.boxArtUrl?.takeIf { it.isNotBlank() }?.let(::add)
                game.heroArtUrl?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        onPrioritizeVisibleCovers(visibleUrls)
    }

    // Quietly prefetch next page's 20 ultra-low-res thumbnails when idle.
    LaunchedEffect(displayPage, detailKey, totalGames) {
        val nextPageStart = GamesGridLayoutMath.pageStartIndex(displayPage + 1)
        if (nextPageStart >= totalGames) return@LaunchedEffect
        delay(300L)
        val loader = context.imageLoader
        val end = (nextPageStart + GamesGridLayoutMath.ITEMS_PER_PAGE).coerceAtMost(totalGames)
        val disposables = mutableListOf<Disposable>()
        try {
            for (i in nextPageStart until end) {
                val url = uiState.cloudGames[i].boxArtUrl?.takeIf { it.isNotBlank() } ?: continue
                disposables += loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(GAME_LOW_RES_WIDTH, GAME_LOW_RES_HEIGHT)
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

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (uiState.isBatchMode) {
            val allVisibleSelected = uiState.cloudGames.isNotEmpty() &&
                uiState.cloudGames.all { it.id in uiState.selectedGameIds }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(activeAccent.copy(alpha = 0.14f))
                    .border(1.dp, activeAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.selectedGameIds.size} selected",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (allVisibleSelected) "Clear Visible" else "Select All",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeAccent,
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .consoleClickable(onClick = onToggleSelectAll)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .background(
                                if (uiState.selectedGameIds.isNotEmpty()) activeAccent.copy(alpha = 0.28f)
                                else theme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (uiState.selectedGameIds.isNotEmpty()) activeAccent else theme.glassBorder,
                                ConsolePlateShapes.Chip
                            )
                            .consoleClickable(
                                enabled = uiState.selectedGameIds.isNotEmpty(),
                                onClick = onDownloadSelectedBatch
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudDownload, null, tint = LauncherColors.TextPrimary, modifier = Modifier.size(13.dp))
                        Text(
                            text = "Download (${uiState.selectedGameIds.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextPrimary
                        )
                    }
                }
            }
        }

        if (totalGames == 0) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (uiState.isLoadingConsole || uiState.isSyncing) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ConsolePulsingLoader(accentColor = activeAccent, compact = false)
                            Text(
                                text = "Loading ${selectedConsole?.name ?: "RomM games"}...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LauncherColors.TextSecondary
                            )
                        }
                    } else {
                        Text(
                            text = when (uiState.installFilter) {
                                RommInstallFilter.ON_DEVICE -> "No cloud ROMs from this view are downloaded yet."
                                RommInstallFilter.NOT_DOWNLOADED -> "Every ROM in this view is already on your device!"
                                RommInstallFilter.ALL -> "No matching cloud ROMs in this view."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted
                        )
                    }
                }
                if (isSingleScreenMode && isTouchOnlyMode) {
                    TouchOnlyDetailTopBarOverlay(
                        visible = true,
                        title = selectedConsole?.name ?: "All RomM Games",
                        subtitleBadge = "${uiState.sortOption.label} • ${uiState.installFilter.label}",
                        accentColor = activeAccent,
                        isBatchMode = uiState.isBatchMode,
                        showSearchButton = false,
                        showSyncButton = true,
                        onBack = onBackToConsoles,
                        onCycleSort = onCycleSort,
                        onCycleFilter = onCycleFilter,
                        onToggleSelect = onToggleBatchMode,
                        onSearchOrSync = onSyncClick,
                        onTopEdgeTap = {},
                        onInteraction = {},
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        } else {
            val leftPaneMode = if (isSingleScreenMode) {
                SplitLeftPaneMode.SINGLE_SCREEN_5050
            } else {
                SplitLeftPaneMode.DUAL_SCREEN_FULL_BOX_ART
            }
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
            val headerTitle = selectedConsole?.name ?: "All RomM Games"
            val headerSub = "$totalGames ${if (totalGames == 1) "ROM" else "ROMs"} • ${uiState.sortOption.label} • ${uiState.installFilter.label}"

            val isDefaultSort = uiState.sortOption == LibrarySortOption.TITLE_ASC
            val isDefaultFilter = uiState.installFilter == RommInstallFilter.ALL
            val sortFilterChipLabel = remember(uiState.sortOption, uiState.installFilter) {
                if (SingleScreenListLogic.shouldShowSortFilterChip(isDefaultSort, isDefaultFilter)) {
                    when {
                        !isDefaultSort && !isDefaultFilter -> "${uiState.sortOption.label} • ${uiState.installFilter.label}"
                        !isDefaultSort -> "Sort: ${uiState.sortOption.label}"
                        else -> "Filter: ${uiState.installFilter.label}"
                    }
                } else {
                    null
                }
            }

            val defaultGamesConfig = remember(isSingleScreenMode) {
                LibraryScreenCustomizationConfig.defaultFor(LibraryScreenScope.GAMES_SCREEN, isSingleScreenMode)
            }
            val useInterchangeableGamesStage = !uiState.isBatchMode &&
                uiState.cloudGames.isNotEmpty() &&
                (gamesScreenConfig.viewEngine != LibraryViewEngine.LIST ||
                    gamesScreenConfig.metadataPlacement != MetadataPlacement.SIDE_SPLIT ||
                    gamesScreenConfig.metadataPaneSide != MetadataPaneSide.LEFT ||
                    gamesScreenConfig.sanitized() != defaultGamesConfig.sanitized())

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            ) {
                if (useInterchangeableGamesStage) {
                    InterchangeableGamesStage(
                        games = uiState.cloudGames,
                        focusedIndex = uiState.focusedIndex,
                        folderTitle = headerTitle,
                        config = gamesScreenConfig,
                        isSingleScreenMode = isSingleScreenMode,
                        reduceMotion = reduceMotion,
                        sortLabel = uiState.sortOption.label,
                        filterLabel = uiState.installFilter.label,
                        isCloudRomm = true,
                        onGameFocus = onSelectDetailIndex,
                        onGameClick = onActivateDetailIndex,
                        onGameLongPress = onDetailItemLongPress,
                        onBackClick = onBackToConsoles,
                        onOpenSortFilter = onOpenQuickSortFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    SingleScreenSplitGameList(
                        games = uiState.cloudGames,
                        focusedIndex = uiState.focusedIndex,
                        accentColor = activeAccent,
                        isTouchOnlyMode = isTouchOnlyMode,
                        isRommMode = true,
                        isMultiConsoleFolder = selectedConsole == null,
                        sortFilterChipLabel = sortFilterChipLabel,
                        onSortFilterChipClick = onOpenQuickSortFilter,
                        isBatchMode = uiState.isBatchMode,
                        selectedBatchGameIds = uiState.selectedGameIds,
                        rommInstalledIds = uiState.locallyInstalledGameIds,
                        rommQueueByGameId = uiState.queueStatusesByGameId,
                        alphabetBar = uiState.alphabetBar,
                        onSelectIndex = onSelectDetailIndex,
                        onActivateIndex = onActivateDetailIndex,
                        onLongPressIndex = onDetailItemLongPress,
                        onSelectAlphabetBucket = onSelectAlphabetBucket,
                        onTouchScrollVisibleIndexChanged = onTouchScrollVisibleIndexChanged,
                        onListScrollActivity = wakeTopBar,
                        onLeftPaneTap = wakeTopBar,
                        onPrioritizeVisibleCovers = onPrioritizeVisibleCovers,
                        leftPaneMode = leftPaneMode,
                        topContentPaddingDp = if (isTouchOnlyMode && topBarVisible) 58 else 10,
                        bottomContentPaddingDp = if (!isTouchOnlyMode && showFloatingPrompts) 52 else 12,
                        descriptionScrollEvents = descriptionScrollEvents,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (isTouchOnlyMode) {
                    TouchOnlyDetailTopBarOverlay(
                        visible = topBarVisible,
                        title = headerTitle,
                        subtitleBadge = headerSub,
                        accentColor = activeAccent,
                        isBatchMode = uiState.isBatchMode,
                        showSearchButton = false,
                        showSyncButton = true,
                        onBack = onBackToConsoles,
                        onCycleSort = onCycleSort,
                        onCycleFilter = onCycleFilter,
                        onToggleSelect = onToggleBatchMode,
                        onSearchOrSync = onSyncClick,
                        onTopEdgeTap = wakeTopBar,
                        onInteraction = wakeTopBar,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }
    }
}
