package com.kvn92.arcds.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.arcds.core.system.MultiDiscGrouper
import com.kvn92.arcds.data.model.AccentColorSource
import com.kvn92.arcds.data.model.AlphabetBarState
import com.kvn92.arcds.data.model.BackdropMotionMode
import com.kvn92.arcds.data.model.BadgeCornerPlacement
import com.kvn92.arcds.data.model.BadgeVisibilityMode
import com.kvn92.arcds.data.model.BoxArtFitMode
import com.kvn92.arcds.data.model.CarouselCardFinish
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.FocusBorderStyle
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryFocusAnimation
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.ListRowStyle
import com.kvn92.arcds.data.model.LongTitleMode
import com.kvn92.arcds.data.model.MetadataHeaderStyle
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.data.model.MissingArtFallbackStyle
import com.kvn92.arcds.data.model.ScrollAnchorMode
import com.kvn92.arcds.data.model.TileArtSource
import com.kvn92.arcds.data.model.TileTapBehavior
import com.kvn92.arcds.data.model.TitleDisplayMode
import com.kvn92.arcds.ui.theme.ConsoleThemeTokens
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// INTERCHANGEABLE CONSOLE SCREEN STAGE
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Fully interchangeable Console Screen stage supporting:
 * - **3D Carousel** (Auto / Vertical / Horizontal)
 * - **Grid** (2–8 columns, portrait auto-halving)
 * - **List** (Glass Pills / Minimal Clean / Art Banners / Striped)
 * - **Horizontal Cover Strip**
 * Each layout pairs freely with **Side Split (Left / Right)**, **Bottom Compact**,
 * **Bottom Detailed**, or **Off (Hidden)** metadata/details!
 */
@Composable
fun InterchangeableConsoleStage(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    config: LibraryScreenCustomizationConfig,
    isSingleScreenMode: Boolean,
    reduceMotion: Boolean,
    isCloudRomm: Boolean = false,
    showFloatingPrompts: Boolean = false,
    recentGamesByConsoleId: Map<String, List<GameItem>> = emptyMap(),
    continuePlayingGames: List<GameItem> = emptyList(),
    bestGamesByConsoleId: Map<String, List<ConsoleBestGameShowcase>> = emptyMap(),
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit = {},
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    onSpinFeedback: (() -> Unit)? = null,
    onRecentGameClick: ((GameItem) -> Unit)? = null,
    onEffectiveGridColumnsChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val cleanConfig = remember(config) { config.sanitized() }
    val safeIndex = focusedIndex.coerceIn(0, items.lastIndex)
    val activeItem = items[safeIndex]
    val activeDetails = remember(activeItem, isCloudRomm, bestGamesByConsoleId) {
        val base = ConsoleDetailsCardData.fromDeckItem(activeItem, isCloudCollection = isCloudRomm)
        val matchedBest = base.consoleId?.let { cid ->
            bestGamesByConsoleId[cid] ?: bestGamesByConsoleId[cid.removePrefix("romm_")]
        }.orEmpty()
        base.copy(bestGames = matchedBest)
    }
    val consoleTheme = LocalConsoleTheme.current
    val resolvedAccent = resolveStageAccent(
        source = cleanConfig.accentColorSource,
        platformAccent = activeDetails.accent,
        themeAccent = consoleTheme.primaryAccent
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("interchangeable_console_stage_${cleanConfig.viewEngine.name.lowercase()}")
    ) {
        val isPortrait = maxHeight > maxWidth && maxWidth < 560.dp

        if (cleanConfig.viewEngine == LibraryViewEngine.CAROUSEL_3D) {
            ReelConsoleCarousel(
                items = items,
                focusedIndex = safeIndex,
                isSingleScreenMode = isSingleScreenMode,
                reduceMotion = reduceMotion,
                isCloudRomm = isCloudRomm,
                bestGamesByConsoleId = bestGamesByConsoleId,
                onBestGameClick = onRecentGameClick,
                onDeckItemFocus = onDeckItemFocus,
                onDeckItemClick = onDeckItemClick,
                onDeckItemLongPress = onDeckItemLongPress,
                onVisualCenterIndexChange = onVisualCenterIndexChange,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val outerPad = if (cleanConfig.viewEngine == LibraryViewEngine.GRID || cleanConfig.metadataPlacement == MetadataPlacement.OFF) 4.dp else 8.dp
            val sweepPhase = rememberFocusSweepPhase(
                enabled = !reduceMotion && cleanConfig.animatedBorderLightSweep && cleanConfig.viewEngine == LibraryViewEngine.COVER_STRIP,
                speed = 1.0f
            )

            val browserContent: @Composable (Modifier) -> Unit = { browserMod ->
                Column(
                    modifier = browserMod,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (cleanConfig.showFolderHeaderBar) {
                        ConsoleStageHeaderBar(
                            title = if (isCloudRomm) "RomM Cloud Consoles" else "Consoles",
                            countLabel = if (cleanConfig.showGameCountBadges) "${items.size} Systems" else null,
                            positionLabel = if (cleanConfig.showPositionCounter) "${safeIndex + 1} / ${items.size}" else null,
                            accent = resolvedAccent
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (cleanConfig.viewEngine) {
                            LibraryViewEngine.GRID -> {
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val density = LocalDensity.current
                                    val metrics = remember(maxWidth.value, maxHeight.value, cleanConfig.gridDensity, isSingleScreenMode) {
                                        InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                                            viewportWidthDp = maxWidth.value,
                                            viewportHeightDp = maxHeight.value,
                                            density = cleanConfig.gridDensity,
                                            isSingleScreen = isSingleScreenMode,
                                            outerPaddingDp = 0f,
                                            isGames = false
                                        )
                                    }
                                    LaunchedEffect(metrics.columns) {
                                        onEffectiveGridColumnsChange(metrics.columns)
                                    }
                                    val gridState = rememberLazyGridState()
                                    val gridSpotlightIntensity = rememberGridStageSpotlightIntensity(
                                        focusedIndex = safeIndex,
                                        isScrolling = gridState.isScrollInProgress,
                                        reduceMotion = reduceMotion
                                    )
                                    var topRow by remember(metrics.columns, metrics.visibleRows) { mutableIntStateOf(0) }
                                    var programmaticScrolling by remember { mutableStateOf(false) }
                                    var userTouchScrolled by remember { mutableStateOf(false) }
                                    LaunchedEffect(gridState.isScrollInProgress) {
                                        if (gridState.isScrollInProgress && !programmaticScrolling) {
                                            userTouchScrolled = true
                                        }
                                    }
                                    LaunchedEffect(safeIndex, metrics.columns, metrics.visibleRows, items.size, reduceMotion) {
                                        if (userTouchScrolled) {
                                            val rowStridePx = with(density) { (metrics.tileHeightDp + metrics.verticalSpacingDp).dp.toPx() }
                                            topRow = InterchangeableLibraryLayoutMath.resolveVisibleTopRowAfterTouchScroll(
                                                firstVisibleIndex = gridState.firstVisibleItemIndex,
                                                firstVisibleItemScrollOffsetPx = gridState.firstVisibleItemScrollOffset,
                                                rowStridePx = rowStridePx,
                                                columns = metrics.columns,
                                                totalCount = items.size,
                                                visibleRows = metrics.visibleRows
                                            )
                                            userTouchScrolled = false
                                        }
                                        val nextTopRow = InterchangeableLibraryLayoutMath.resolveWindowTopRow(
                                            focusedIndex = safeIndex,
                                            currentTopRow = topRow,
                                            columns = metrics.columns,
                                            visibleRows = metrics.visibleRows,
                                            totalCount = items.size
                                        )
                                        val targetIndex = (nextTopRow * metrics.columns).coerceIn(0, (items.size - 1).coerceAtLeast(0))
                                        if (nextTopRow != topRow ||
                                            gridState.firstVisibleItemIndex != targetIndex ||
                                            gridState.firstVisibleItemScrollOffset != 0
                                        ) {
                                            topRow = nextTopRow
                                            programmaticScrolling = true
                                            try {
                                                if (reduceMotion) {
                                                    gridState.scrollToItem(targetIndex, 0)
                                                } else {
                                                    gridState.animateScrollToItem(targetIndex, 0)
                                                }
                                            } finally {
                                                programmaticScrolling = false
                                            }
                                        }
                                    }
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(metrics.columns),
                                        state = gridState,
                                        contentPadding = PaddingValues(metrics.popPaddingDp.dp),
                                        horizontalArrangement = Arrangement.spacedBy(metrics.spacingDp.dp),
                                        verticalArrangement = Arrangement.spacedBy(metrics.verticalSpacingDp.dp),
                                        modifier = Modifier
                                            .size(width = metrics.lockedWidthDp.dp, height = metrics.lockedHeightDp.dp)
                                            .clipToBounds()
                                            .testTag("console_grid_view")
                                    ) {
                                        itemsIndexed(items, key = { _, it -> it.id }) { idx, deckItem ->
                                            ConsoleTileCard(
                                                item = deckItem,
                                                isFocused = idx == safeIndex,
                                                config = cleanConfig,
                                                accentOverride = resolvedAccent,
                                                sweepPhaseProvider = sweepPhase,
                                                reduceMotion = reduceMotion,
                                                isCloudRomm = isCloudRomm,
                                                exactMetrics = metrics,
                                                gridSpotlightIntensity = gridSpotlightIntensity,
                                                onClick = {
                                                    if (idx == safeIndex || cleanConfig.tileTapBehavior == TileTapBehavior.INSTANT_LAUNCH) {
                                                        onDeckItemFocus(idx)
                                                        onDeckItemClick(idx)
                                                    } else {
                                                        onDeckItemFocus(idx)
                                                    }
                                                },
                                                onLongClick = { onDeckItemLongPress(idx) }
                                            )
                                        }
                                    }
                                }
                            }

                            LibraryViewEngine.LIST -> {
                                if (cleanConfig.listDisplayDensity == LibraryDisplayDensity.CYLINDER) {
                                    CylinderConsoleStageList(
                                        items = items,
                                        focusedIndex = safeIndex,
                                        isCompactSplit = isSingleScreenMode,
                                        reduceMotion = reduceMotion,
                                        onDeckItemFocus = onDeckItemFocus,
                                        onDeckItemClick = onDeckItemClick,
                                        onDeckItemLongPress = onDeckItemLongPress,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    BoxWithConstraints(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val density = LocalDensity.current
                                        val metrics = remember(maxHeight.value, cleanConfig.listDisplayDensity) {
                                            InterchangeableLibraryLayoutMath.computeExactListMetrics(
                                                viewportHeightDp = maxHeight.value,
                                                density = cleanConfig.listDisplayDensity
                                            )
                                        }
                                        val listState = rememberLazyListState()
                                        var topRow by remember(metrics.visibleRows) { mutableIntStateOf(0) }
                                        var programmaticScrolling by remember { mutableStateOf(false) }
                                        var userTouchScrolled by remember { mutableStateOf(false) }
                                        LaunchedEffect(listState.isScrollInProgress) {
                                            if (listState.isScrollInProgress && !programmaticScrolling) {
                                                userTouchScrolled = true
                                            }
                                        }
                                        LaunchedEffect(safeIndex, metrics.visibleRows, items.size, reduceMotion) {
                                            if (userTouchScrolled) {
                                                val rowStridePx = with(density) { (metrics.rowHeightDp + metrics.spacingDp).dp.toPx() }
                                                topRow = InterchangeableLibraryLayoutMath.resolveVisibleTopRowAfterTouchScroll(
                                                    firstVisibleIndex = listState.firstVisibleItemIndex,
                                                    firstVisibleItemScrollOffsetPx = listState.firstVisibleItemScrollOffset,
                                                    rowStridePx = rowStridePx,
                                                    columns = 1,
                                                    totalCount = items.size,
                                                    visibleRows = metrics.visibleRows
                                                )
                                                userTouchScrolled = false
                                            }
                                            val nextTopRow = InterchangeableLibraryLayoutMath.resolveWindowTopRow(
                                                focusedIndex = safeIndex,
                                                currentTopRow = topRow,
                                                columns = 1,
                                                visibleRows = metrics.visibleRows,
                                                totalCount = items.size
                                            )
                                            if (nextTopRow != topRow ||
                                                listState.firstVisibleItemIndex != nextTopRow ||
                                                listState.firstVisibleItemScrollOffset != 0
                                            ) {
                                                topRow = nextTopRow
                                                programmaticScrolling = true
                                                try {
                                                    if (reduceMotion) {
                                                        listState.scrollToItem(nextTopRow, 0)
                                                    } else {
                                                        listState.animateScrollToItem(nextTopRow, 0)
                                                    }
                                                } finally {
                                                    programmaticScrolling = false
                                                }
                                            }
                                        }
                                        LazyColumn(
                                            state = listState,
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                            verticalArrangement = Arrangement.spacedBy(metrics.spacingDp.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(metrics.lockedHeightDp.dp)
                                                .clipToBounds()
                                                .testTag("console_list_view")
                                        ) {
                                            itemsIndexed(items, key = { _, it -> it.id }) { idx, deckItem ->
                                                ConsoleListRowItem(
                                                    item = deckItem,
                                                    index = idx,
                                                    isFocused = idx == safeIndex,
                                                    config = cleanConfig,
                                                    accentOverride = resolvedAccent,
                                                    sweepPhaseProvider = sweepPhase,
                                                    reduceMotion = reduceMotion,
                                                    exactMetrics = metrics,
                                                    onClick = {
                                                        if (idx == safeIndex || cleanConfig.tileTapBehavior == TileTapBehavior.INSTANT_LAUNCH) {
                                                            onDeckItemFocus(idx)
                                                            onDeckItemClick(idx)
                                                        } else {
                                                            onDeckItemFocus(idx)
                                                        }
                                                    },
                                                    onLongClick = { onDeckItemLongPress(idx) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryViewEngine.COVER_STRIP -> {
                                val stripState = rememberLazyListState()
                                KeepStageListItemVisible(
                                    state = stripState,
                                    focusedIndex = safeIndex,
                                    centerFocused = cleanConfig.scrollAnchorMode == ScrollAnchorMode.ALWAYS_CENTERED
                                )
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    LazyRow(
                                        state = stripState,
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(cleanConfig.tileSpacingDp.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().testTag("console_cover_strip_view")
                                    ) {
                                        itemsIndexed(items, key = { _, it -> it.id }) { idx, deckItem ->
                                            val tileWidth = (180f * (cleanConfig.cardScalePercent / 100f)).dp.coerceIn(130.dp, 260.dp)
                                            ConsoleTileCard(
                                                item = deckItem,
                                                isFocused = idx == safeIndex,
                                                config = cleanConfig,
                                                accentOverride = resolvedAccent,
                                                sweepPhaseProvider = sweepPhase,
                                                reduceMotion = reduceMotion,
                                                isCloudRomm = isCloudRomm,
                                                onClick = {
                                                    if (idx == safeIndex || cleanConfig.tileTapBehavior == TileTapBehavior.INSTANT_LAUNCH) {
                                                        onDeckItemFocus(idx)
                                                        onDeckItemClick(idx)
                                                    } else {
                                                        onDeckItemFocus(idx)
                                                    }
                                                },
                                                onLongClick = { onDeckItemLongPress(idx) },
                                                modifier = Modifier.width(tileWidth)
                                            )
                                        }
                                    }
                                }
                            }

                            LibraryViewEngine.CAROUSEL_3D,
                            LibraryViewEngine.BOOKSHELF -> Unit
                        }
                    }

                    // Optional Recently Played / Continue Playing mini shelf on Console Screen
                    if (cleanConfig.showRecentlyPlayedShelf && continuePlayingGames.isNotEmpty()) {
                        RecentlyPlayedMiniShelf(
                            games = continuePlayingGames.take(6),
                            accent = resolvedAccent,
                            onGameClick = { g -> onRecentGameClick?.invoke(g) }
                        )
                    }
                }
            }

            // Apply chosen Metadata Placement (Side Split Left/Right, Bottom Compact, Bottom Detailed, or Off)
            when (cleanConfig.metadataPlacement) {
                MetadataPlacement.OFF -> {
                    browserContent(
                        Modifier
                            .fillMaxSize()
                            .padding(outerPad)
                    )
                }

                MetadataPlacement.BOTTOM_COMPACT, MetadataPlacement.BOTTOM_DETAILED -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(outerPad),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        browserContent(Modifier.fillMaxWidth().weight(1f))
                        ConsoleBottomSummaryBar(
                            data = activeDetails,
                            detailed = cleanConfig.metadataPlacement == MetadataPlacement.BOTTOM_DETAILED,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                MetadataPlacement.SIDE_SPLIT -> {
                    if (isPortrait) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(outerPad),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ConsoleDetailsCard(
                                data = activeDetails,
                                reduceMotion = reduceMotion,
                                isFullScreenShowcase = false,
                                transitionAxis = ConsoleDetailsTransitionAxis.VERTICAL,
                                transitionDirection = 1,
                                debounceRapidChanges = true,
                                onBestGameClick = onRecentGameClick,
                                modifier = Modifier.fillMaxWidth().weight(0.38f)
                            )
                            browserContent(Modifier.fillMaxWidth().weight(0.62f))
                        }
                    } else {
                        val paneWeight = cleanConfig.splitLeftPaneWeight.coerceIn(0.30f, 0.65f)
                        val browserWeight = (1f - paneWeight).coerceAtLeast(0.35f)
                        val detailsPane: @Composable (Modifier) -> Unit = { paneMod ->
                            ConsoleDetailsCard(
                                data = activeDetails,
                                reduceMotion = reduceMotion,
                                isFullScreenShowcase = false,
                                transitionAxis = ConsoleDetailsTransitionAxis.VERTICAL,
                                transitionDirection = 1,
                                debounceRapidChanges = true,
                                onBestGameClick = onRecentGameClick,
                                modifier = paneMod.fillMaxHeight()
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxSize().padding(outerPad),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (cleanConfig.metadataPaneSide == MetadataPaneSide.LEFT) {
                                detailsPane(Modifier.weight(paneWeight))
                                browserContent(Modifier.weight(browserWeight).fillMaxHeight())
                            } else {
                                browserContent(Modifier.weight(browserWeight).fillMaxHeight())
                                detailsPane(Modifier.weight(paneWeight))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// INTERCHANGEABLE GAMES SCREEN STAGE
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class GamesStageContext(
    val isBatchMode: Boolean = false,
    val selectedBatchGameIds: Set<String> = emptySet(),
    val runningGameIds: Set<String> = emptySet(),
    val raTrackedGameIds: Set<String> = emptySet(),
    val rommInstalledIds: Set<String> = emptySet(),
    val rommQueueByGameId: Map<String, DownloadQueueItem> = emptyMap(),
    val alphabetBar: AlphabetBarState = AlphabetBarState(),
    val onSelectAlphabetBucket: (Char) -> Unit = {},
    val descriptionScrollEvents: SharedFlow<Int>? = null,
    val singleConsoleId: String? = null,
    val prefer3dBoxArt: Boolean = true,
    val pulledOutGameId: String? = null,
    val onReturnPulledOutToShelf: () -> Unit = {}
)

/**
 * Fully interchangeable Games Screen stage supporting:
 * - **Grid** (2–8 columns, portrait auto-halving, Auto/Portrait/Square/Wide box art)
 * - **List** (4 row styles: Glass Pills, Minimal Clean, Art Banners, Striped + optional thumbnails)
 * - **Horizontal Cover Strip** (sleek poster row)
 * - **3D Carousel** (full CoverFlow 3D wheel with game box art & Auto/Vertical/Horizontal orientation!)
 * Every engine pairs freely with **Side Split (Left / Right)**, **Bottom Compact**,
 * **Bottom Detailed**, or **Off (Hidden)** metadata!
 */
@Composable
fun InterchangeableGamesStage(
    games: List<GameItem>,
    focusedIndex: Int,
    folderTitle: String,
    config: LibraryScreenCustomizationConfig,
    isSingleScreenMode: Boolean,
    reduceMotion: Boolean,
    sortLabel: String = "A–Z",
    filterLabel: String = "All",
    activeEmulatorLabel: String? = null,
    raProgressByGameId: Map<String, String> = emptyMap(),
    isCloudRomm: Boolean = false,
    onGameFocus: (Int) -> Unit,
    onGameClick: (Int) -> Unit,
    onGameLongPress: (Int) -> Unit = {},
    onBackClick: (() -> Unit)? = null,
    onOpenSortFilter: (() -> Unit)? = null,
    onEffectiveGridColumnsChange: (Int) -> Unit = {},
    stageContext: GamesStageContext = GamesStageContext(),
    modifier: Modifier = Modifier
) {
    if (games.isEmpty()) return
    val cleanConfig = remember(config) { config.sanitized() }
    val safeIndex = focusedIndex.coerceIn(0, games.lastIndex)
    val focusedGame = games[safeIndex]
    val platformStyle = remember(focusedGame.consoleId) {
        ConsolePlatformPalette.forConsoleId(focusedGame.consoleId)
    }
    val consoleTheme = LocalConsoleTheme.current
    val resolvedAccent = resolveStageAccent(
        source = cleanConfig.accentColorSource,
        platformAccent = platformStyle.primaryAccent,
        themeAccent = consoleTheme.primaryAccent
    )
    val alphabetMap = remember(games) { InterchangeableLibraryLayoutMath.buildAlphabetIndexMap(games) }
    val sweepPhase = rememberFocusSweepPhase(
        enabled = !reduceMotion && cleanConfig.animatedBorderLightSweep && cleanConfig.viewEngine == LibraryViewEngine.COVER_STRIP,
        speed = 1.0f
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("interchangeable_games_stage_${cleanConfig.viewEngine.name.lowercase()}")
    ) {
        val isPortrait = maxHeight > maxWidth && maxWidth < 560.dp
        val outerPad = if (cleanConfig.viewEngine == LibraryViewEngine.GRID || cleanConfig.metadataPlacement == MetadataPlacement.OFF) 4.dp else 8.dp
        val isEdgeToEdgeCarousel = cleanConfig.viewEngine == LibraryViewEngine.CAROUSEL_3D && !cleanConfig.showFolderHeaderBar

        val browserStage: @Composable (Modifier) -> Unit = { stageMod ->
            Column(
                modifier = stageMod,
                verticalArrangement = Arrangement.spacedBy(if (isEdgeToEdgeCarousel) 0.dp else 8.dp)
            ) {
                if (cleanConfig.showFolderHeaderBar) {
                    GameFolderHeaderBar(
                        title = folderTitle,
                        gameCount = games.size,
                        showCount = cleanConfig.showGameCountBadges,
                        positionLabel = if (cleanConfig.showPositionCounter) "${safeIndex + 1} / ${games.size}" else null,
                        sortFilterChip = if (cleanConfig.showSortFilterChip) "$sortLabel • $filterLabel" else null,
                        accent = resolvedAccent,
                        onBackClick = onBackClick,
                        onSortFilterClick = onOpenSortFilter
                    )
                }

                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isEdgeToEdgeCarousel) 0.dp else 6.dp)
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (cleanConfig.viewEngine) {
                            LibraryViewEngine.CAROUSEL_3D -> {
                                ReelGamesCarousel(
                                    games = games,
                                    focusedIndex = safeIndex,
                                    isHorizontal = !isSingleScreenMode,
                                    reduceMotion = reduceMotion,
                                    isCloudRomm = isCloudRomm,
                                    onGameFocus = onGameFocus,
                                    onGameClick = onGameClick,
                                    onGameLongPress = onGameLongPress,
                                    modifier = Modifier.fillMaxSize().testTag("games_3d_carousel_view")
                                )
                            }

                            LibraryViewEngine.GRID -> {
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val density = LocalDensity.current
                                    val gridBoxAspect = remember(stageContext.singleConsoleId) {
                                        stageContext.singleConsoleId?.let {
                                            com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor(it).aspectRatio
                                        } ?: 0.80f
                                    }
                                    val metrics = remember(maxWidth.value, maxHeight.value, cleanConfig.gridDensity, isSingleScreenMode, gridBoxAspect) {
                                        InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                                            viewportWidthDp = maxWidth.value,
                                            viewportHeightDp = maxHeight.value,
                                            density = cleanConfig.gridDensity,
                                            isSingleScreen = isSingleScreenMode,
                                            outerPaddingDp = 0f,
                                            isGames = true,
                                            boxAspectOverride = gridBoxAspect
                                        )
                                    }
                                    LaunchedEffect(metrics.columns) {
                                        onEffectiveGridColumnsChange(metrics.columns)
                                    }
                                    val gridState = rememberLazyGridState()
                                    val gridSpotlightIntensity = rememberGridStageSpotlightIntensity(
                                        focusedIndex = safeIndex,
                                        isScrolling = gridState.isScrollInProgress,
                                        reduceMotion = reduceMotion
                                    )
                                    var topRow by remember(metrics.columns, metrics.visibleRows) { mutableIntStateOf(0) }
                                    var programmaticScrolling by remember { mutableStateOf(false) }
                                    var userTouchScrolled by remember { mutableStateOf(false) }
                                    LaunchedEffect(gridState.isScrollInProgress) {
                                        if (gridState.isScrollInProgress && !programmaticScrolling) {
                                            userTouchScrolled = true
                                        }
                                    }
                                    LaunchedEffect(safeIndex, metrics.columns, metrics.visibleRows, games.size, reduceMotion) {
                                        if (userTouchScrolled) {
                                            val rowStridePx = with(density) { (metrics.tileHeightDp + metrics.verticalSpacingDp).dp.toPx() }
                                            topRow = InterchangeableLibraryLayoutMath.resolveVisibleTopRowAfterTouchScroll(
                                                firstVisibleIndex = gridState.firstVisibleItemIndex,
                                                firstVisibleItemScrollOffsetPx = gridState.firstVisibleItemScrollOffset,
                                                rowStridePx = rowStridePx,
                                                columns = metrics.columns,
                                                totalCount = games.size,
                                                visibleRows = metrics.visibleRows
                                            )
                                            userTouchScrolled = false
                                        }
                                        val nextTopRow = InterchangeableLibraryLayoutMath.resolveWindowTopRow(
                                            focusedIndex = safeIndex,
                                            currentTopRow = topRow,
                                            columns = metrics.columns,
                                            visibleRows = metrics.visibleRows,
                                            totalCount = games.size
                                        )
                                        val targetIndex = (nextTopRow * metrics.columns).coerceIn(0, (games.size - 1).coerceAtLeast(0))
                                        if (nextTopRow != topRow ||
                                            gridState.firstVisibleItemIndex != targetIndex ||
                                            gridState.firstVisibleItemScrollOffset != 0
                                        ) {
                                            topRow = nextTopRow
                                            programmaticScrolling = true
                                            try {
                                                if (reduceMotion) {
                                                    gridState.scrollToItem(targetIndex, 0)
                                                } else {
                                                    gridState.animateScrollToItem(targetIndex, 0)
                                                }
                                            } finally {
                                                programmaticScrolling = false
                                            }
                                        }
                                    }
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(metrics.columns),
                                        state = gridState,
                                        contentPadding = PaddingValues(metrics.popPaddingDp.dp),
                                        horizontalArrangement = Arrangement.spacedBy(metrics.spacingDp.dp),
                                        verticalArrangement = Arrangement.spacedBy(metrics.verticalSpacingDp.dp),
                                        modifier = Modifier
                                            .size(width = metrics.lockedWidthDp.dp, height = metrics.lockedHeightDp.dp)
                                            .clipToBounds()
                                            .testTag("games_grid_view")
                                    ) {
                                        itemsIndexed(games, key = { _, g -> g.id }) { idx, game ->
                                            GameCoverTileCard(
                                                game = game,
                                                isFocused = idx == safeIndex,
                                                config = cleanConfig,
                                                accentOverride = resolvedAccent,
                                                raProgressLabel = raProgressByGameId[game.id],
                                                isCloudRomm = isCloudRomm,
                                                sweepPhaseProvider = sweepPhase,
                                                reduceMotion = reduceMotion,
                                                exactMetrics = metrics,
                                                gridSpotlightIntensity = gridSpotlightIntensity,
                                                stageContext = stageContext,
                                                onClick = {
                                                    if (idx == safeIndex || cleanConfig.tileTapBehavior == TileTapBehavior.INSTANT_LAUNCH) {
                                                        onGameFocus(idx)
                                                        onGameClick(idx)
                                                    } else {
                                                        onGameFocus(idx)
                                                    }
                                                },
                                                onLongClick = { onGameLongPress(idx) }
                                            )
                                        }
                                    }
                                }
                            }

                            LibraryViewEngine.LIST -> {
                                if (cleanConfig.listDisplayDensity == LibraryDisplayDensity.CYLINDER) {
                                    CylinderGamesStageList(
                                        games = games,
                                        focusedIndex = safeIndex,
                                        isCompactSplit = isSingleScreenMode,
                                        reduceMotion = reduceMotion,
                                        onGameFocus = onGameFocus,
                                        onGameClick = onGameClick,
                                        onGameLongPress = onGameLongPress,
                                        prefer3dBoxArt = stageContext.prefer3dBoxArt,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    BoxWithConstraints(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val density = LocalDensity.current
                                        val metrics = remember(maxHeight.value, cleanConfig.listDisplayDensity) {
                                            InterchangeableLibraryLayoutMath.computeExactListMetrics(
                                                viewportHeightDp = maxHeight.value,
                                                density = cleanConfig.listDisplayDensity
                                            )
                                        }
                                        val listState = rememberLazyListState()
                                        var topRow by remember(metrics.visibleRows) { mutableIntStateOf(0) }
                                        var programmaticScrolling by remember { mutableStateOf(false) }
                                        var userTouchScrolled by remember { mutableStateOf(false) }
                                        LaunchedEffect(listState.isScrollInProgress) {
                                            if (listState.isScrollInProgress && !programmaticScrolling) {
                                                userTouchScrolled = true
                                            }
                                        }
                                        LaunchedEffect(safeIndex, metrics.visibleRows, games.size, reduceMotion) {
                                            if (userTouchScrolled) {
                                                val rowStridePx = with(density) { (metrics.rowHeightDp + metrics.spacingDp).dp.toPx() }
                                                topRow = InterchangeableLibraryLayoutMath.resolveVisibleTopRowAfterTouchScroll(
                                                    firstVisibleIndex = listState.firstVisibleItemIndex,
                                                    firstVisibleItemScrollOffsetPx = listState.firstVisibleItemScrollOffset,
                                                    rowStridePx = rowStridePx,
                                                    columns = 1,
                                                    totalCount = games.size,
                                                    visibleRows = metrics.visibleRows
                                                )
                                                userTouchScrolled = false
                                            }
                                            val nextTopRow = InterchangeableLibraryLayoutMath.resolveWindowTopRow(
                                                focusedIndex = safeIndex,
                                                currentTopRow = topRow,
                                                columns = 1,
                                                visibleRows = metrics.visibleRows,
                                                totalCount = games.size
                                            )
                                            if (nextTopRow != topRow ||
                                                listState.firstVisibleItemIndex != nextTopRow ||
                                                listState.firstVisibleItemScrollOffset != 0
                                            ) {
                                                topRow = nextTopRow
                                                programmaticScrolling = true
                                                try {
                                                    if (reduceMotion) {
                                                        listState.scrollToItem(nextTopRow, 0)
                                                    } else {
                                                        listState.animateScrollToItem(nextTopRow, 0)
                                                    }
                                                } finally {
                                                    programmaticScrolling = false
                                                }
                                            }
                                        }
                                        LazyColumn(
                                            state = listState,
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                            verticalArrangement = Arrangement.spacedBy(metrics.spacingDp.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(metrics.lockedHeightDp.dp)
                                                .clipToBounds()
                                                .testTag("games_list_view")
                                        ) {
                                            itemsIndexed(games, key = { _, g -> g.id }) { idx, game ->
                                                GameListRowItem(
                                                    game = game,
                                                    index = idx,
                                                    isFocused = idx == safeIndex,
                                                    config = cleanConfig,
                                                    accentOverride = resolvedAccent,
                                                    raProgressLabel = raProgressByGameId[game.id],
                                                    activeEmulatorLabel = if (idx == safeIndex) activeEmulatorLabel else null,
                                                    isCloudRomm = isCloudRomm,
                                                    sweepPhaseProvider = sweepPhase,
                                                    reduceMotion = reduceMotion,
                                                    exactMetrics = metrics,
                                                    stageContext = stageContext,
                                                    onClick = {
                                                        if (idx == safeIndex || cleanConfig.tileTapBehavior == TileTapBehavior.INSTANT_LAUNCH) {
                                                            onGameFocus(idx)
                                                            onGameClick(idx)
                                                        } else {
                                                            onGameFocus(idx)
                                                        }
                                                    },
                                                    onLongClick = { onGameLongPress(idx) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryViewEngine.COVER_STRIP -> {
                                val stripState = rememberLazyListState()
                                KeepStageListItemVisible(
                                    state = stripState,
                                    focusedIndex = safeIndex,
                                    centerFocused = cleanConfig.scrollAnchorMode == ScrollAnchorMode.ALWAYS_CENTERED
                                )
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    LazyRow(
                                        state = stripState,
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(cleanConfig.tileSpacingDp.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().testTag("games_cover_strip_view")
                                    ) {
                                        itemsIndexed(games, key = { _, g -> g.id }) { idx, game ->
                                            val tileW = (176f * (cleanConfig.cardScalePercent / 100f)).dp.coerceIn(124.dp, 256.dp)
                                            GameCoverTileCard(
                                                game = game,
                                                isFocused = idx == safeIndex,
                                                config = cleanConfig,
                                                accentOverride = resolvedAccent,
                                                raProgressLabel = raProgressByGameId[game.id],
                                                isCloudRomm = isCloudRomm,
                                                sweepPhaseProvider = sweepPhase,
                                                reduceMotion = reduceMotion,
                                                onClick = {
                                                    if (idx == safeIndex || cleanConfig.tileTapBehavior == TileTapBehavior.INSTANT_LAUNCH) {
                                                        onGameFocus(idx)
                                                        onGameClick(idx)
                                                    } else {
                                                        onGameFocus(idx)
                                                    }
                                                },
                                                onLongClick = { onGameLongPress(idx) },
                                                modifier = Modifier.width(tileW)
                                            )
                                        }
                                    }
                                }
                            }

                            LibraryViewEngine.BOOKSHELF -> {
                                BookshelfGameLibrary(
                                    games = games,
                                    focusedIndex = safeIndex,
                                    pulledOutGameId = stageContext.pulledOutGameId,
                                    bookshelfDensity = cleanConfig.bookshelfDensity,
                                    isSingleScreenMode = isSingleScreenMode,
                                    reduceMotion = reduceMotion,
                                    isCloudRomm = isCloudRomm,
                                    onGameFocus = onGameFocus,
                                    onGameClick = onGameClick,
                                    onGameLongPress = onGameLongPress,
                                    onReturnToShelf = stageContext.onReturnPulledOutToShelf,
                                    modifier = Modifier.fillMaxSize().testTag("games_bookshelf_view")
                                )
                            }
                        }
                    }

                    // A–Z fast-scroll rail for List and Grid views
                    if (stageContext.alphabetBar.visible &&
                        (cleanConfig.viewEngine == LibraryViewEngine.LIST || cleanConfig.viewEngine == LibraryViewEngine.GRID)
                    ) {
                        AlphabetFastScrollBar(
                            state = stageContext.alphabetBar,
                            accentColor = resolvedAccent,
                            onSelectBucket = stageContext.onSelectAlphabetBucket
                        )
                    } else if (!stageContext.alphabetBar.visible &&
                        cleanConfig.showAlphabetRail &&
                        alphabetMap.size > 1 &&
                        cleanConfig.viewEngine != LibraryViewEngine.CAROUSEL_3D &&
                        cleanConfig.viewEngine != LibraryViewEngine.COVER_STRIP &&
                        cleanConfig.viewEngine != LibraryViewEngine.BOOKSHELF
                    ) {
                        AlphabetQuickJumpRail(
                            buckets = alphabetMap,
                            activeLetter = focusedGame.displayTitle.trim().firstOrNull()?.uppercaseChar()
                                ?.takeIf { it in 'A'..'Z' } ?: '#',
                            accent = resolvedAccent,
                            onJumpToIndex = onGameFocus
                        )
                    }
                }
            }
        }

        // Compose with independent Metadata Placement (Side Split Left/Right, Bottom Compact/Detailed, or Off)
        when (cleanConfig.metadataPlacement) {
            MetadataPlacement.OFF -> {
                browserStage(if (isEdgeToEdgeCarousel) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(outerPad))
            }

            MetadataPlacement.BOTTOM_COMPACT, MetadataPlacement.BOTTOM_DETAILED -> {
                Column(
                    modifier = if (isEdgeToEdgeCarousel) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(outerPad),
                    verticalArrangement = Arrangement.spacedBy(if (isEdgeToEdgeCarousel) 0.dp else 8.dp)
                ) {
                    browserStage(Modifier.fillMaxWidth().weight(1f))
                    GameBottomInfoBar(
                        game = focusedGame,
                        accent = resolvedAccent,
                        detailed = cleanConfig.metadataPlacement == MetadataPlacement.BOTTOM_DETAILED,
                        emulatorLabel = if (cleanConfig.showEmulatorPill) activeEmulatorLabel else null,
                        raProgressLabel = if (cleanConfig.showRaProgressBadge) raProgressByGameId[focusedGame.id] else null,
                        modifier = if (isEdgeToEdgeCarousel) Modifier.fillMaxWidth().padding(outerPad) else Modifier.fillMaxWidth()
                    )
                }
            }

            MetadataPlacement.SIDE_SPLIT -> {
                if (isPortrait) {
                    Column(
                        modifier = if (isEdgeToEdgeCarousel) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(outerPad),
                        verticalArrangement = Arrangement.spacedBy(if (isEdgeToEdgeCarousel) 0.dp else 10.dp)
                    ) {
                        GameMetadataPane(
                            game = focusedGame,
                            config = cleanConfig,
                            accent = resolvedAccent,
                            emulatorLabel = activeEmulatorLabel,
                            raProgressLabel = raProgressByGameId[focusedGame.id],
                            reduceMotion = reduceMotion,
                            descriptionScrollEvents = stageContext.descriptionScrollEvents,
                            prefer3dBoxArt = stageContext.prefer3dBoxArt,
                            modifier = (if (isEdgeToEdgeCarousel) Modifier.fillMaxWidth().weight(0.38f).padding(outerPad) else Modifier.fillMaxWidth().weight(0.38f))
                        )
                        browserStage(Modifier.fillMaxWidth().weight(0.62f))
                    }
                } else {
                    val paneWeight = cleanConfig.splitLeftPaneWeight.coerceIn(0.30f, 0.65f)
                    val browserWeight = (1f - paneWeight).coerceAtLeast(0.35f)
                    val metaPane: @Composable (Modifier) -> Unit = { paneMod ->
                        GameMetadataPane(
                            game = focusedGame,
                            config = cleanConfig,
                            accent = resolvedAccent,
                            emulatorLabel = activeEmulatorLabel,
                            raProgressLabel = raProgressByGameId[focusedGame.id],
                            reduceMotion = reduceMotion,
                            descriptionScrollEvents = stageContext.descriptionScrollEvents,
                            prefer3dBoxArt = stageContext.prefer3dBoxArt,
                            modifier = (if (isEdgeToEdgeCarousel) paneMod.fillMaxHeight().padding(outerPad) else paneMod.fillMaxHeight())
                        )
                    }
                    Row(
                        modifier = if (isEdgeToEdgeCarousel) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(outerPad),
                        horizontalArrangement = Arrangement.spacedBy(if (isEdgeToEdgeCarousel) 0.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (cleanConfig.metadataPaneSide == MetadataPaneSide.LEFT) {
                            metaPane(Modifier.weight(paneWeight))
                            browserStage(Modifier.weight(browserWeight).fillMaxHeight())
                        } else {
                            browserStage(Modifier.weight(browserWeight).fillMaxHeight())
                            metaPane(Modifier.weight(paneWeight))
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SHARED VISUAL BUILDING BLOCKS (BACKDROP, CARDS, LIST ROWS, METADATA PANE, BARS)
// ─────────────────────────────────────────────────────────────────────────────

private fun resolveStageAccent(
    source: AccentColorSource,
    platformAccent: Color,
    themeAccent: Color
): Color = when (source) {
    AccentColorSource.PLATFORM_AUTO -> platformAccent
    AccentColorSource.GLOBAL_THEME -> themeAccent
    AccentColorSource.MONOCHROME_WHITE -> Color(0xFFE6ECF7)
}

private fun resolveGameTileArtUrl(
    game: GameItem,
    source: TileArtSource,
    prefer3dBoxArt: Boolean = true
): String? = when (source) {
    TileArtSource.PRIMARY_ART -> game.preferredBoxArt(prefer3dBoxArt) ?: game.heroArtUrl ?: game.screenshotUrl
    TileArtSource.SECONDARY_ART -> game.screenshotUrl ?: game.heroArtUrl ?: game.preferredBoxArt(prefer3dBoxArt)
    TileArtSource.HERO_BANNER -> game.heroArtUrl ?: game.screenshotUrl ?: game.preferredBoxArt(prefer3dBoxArt)
}

private val GameListThumbShape6 = RoundedCornerShape(6.dp)

@Composable
private fun rememberFocusSweepPhase(enabled: Boolean, speed: Float): () -> Float {
    if (!enabled) return remember { { 0f } }
    val periodMs = (2400f / speed.coerceIn(0.5f, 2f)).toInt().coerceIn(900, 4800)
    val transition = rememberInfiniteTransition(label = "focus_border_sweep")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "focus_border_sweep_rad"
    )
    return remember(phaseState) { { phaseState.value } }
}

@Composable
private fun ConsoleStageHeaderBar(
    title: String,
    countLabel: String?,
    positionLabel: String?,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!countLabel.isNullOrBlank()) {
                Surface(
                    shape = ConsolePlateShapes.Badge,
                    color = accent.copy(alpha = 0.18f),
                    modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), ConsolePlateShapes.Badge)
                ) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }
        if (!positionLabel.isNullOrBlank()) {
            Text(
                text = positionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun GameFolderHeaderBar(
    title: String,
    gameCount: Int,
    showCount: Boolean,
    positionLabel: String?,
    sortFilterChip: String?,
    accent: Color,
    onBackClick: (() -> Unit)?,
    onSortFilterClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBackClick != null) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("folder_header_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to consoles",
                        tint = Color.White
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showCount) {
                Surface(
                    shape = ConsolePlateShapes.Badge,
                    color = accent.copy(alpha = 0.18f),
                    modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), ConsolePlateShapes.Badge)
                ) {
                    Text(
                        text = if (gameCount == 1) "1 Game" else "$gameCount Games",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!positionLabel.isNullOrBlank()) {
                Text(
                    text = positionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
            if (!sortFilterChip.isNullOrBlank()) {
                Surface(
                    shape = ConsolePlateShapes.Badge,
                    color = LocalConsoleTheme.current.cardSurfaceStrong,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, Color.White.copy(alpha = 0.22f), ConsolePlateShapes.Badge)
                        .clip(ConsolePlateShapes.Badge)
                        .clickable(enabled = onSortFilterClick != null) { onSortFilterClick?.invoke() }
                        .testTag("folder_header_sort_filter_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort and filter",
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = sortFilterChip,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberGridStageSpotlightIntensity(
    focusedIndex: Int,
    isScrolling: Boolean,
    reduceMotion: Boolean
): Float {
    val spotlightAnim = remember { Animatable(1f) }
    var lastFocusedIndex by remember { mutableIntStateOf(focusedIndex) }
    LaunchedEffect(focusedIndex, isScrolling, reduceMotion) {
        val moved = focusedIndex != lastFocusedIndex
        lastFocusedIndex = focusedIndex
        if (reduceMotion) {
            spotlightAnim.snapTo(if (isScrolling) 0f else 1f)
            return@LaunchedEffect
        }
        if (moved || isScrolling) {
            spotlightAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 90, easing = LinearOutSlowInEasing)
            )
            if (isScrolling) return@LaunchedEffect
            delay(120L)
            spotlightAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = ReelCarouselMath.SPOTLIGHT_FADE_IN_MS, easing = FastOutSlowInEasing)
            )
        } else if (spotlightAnim.value < 0.999f) {
            delay(120L)
            spotlightAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = ReelCarouselMath.SPOTLIGHT_FADE_IN_MS, easing = FastOutSlowInEasing)
            )
        }
    }
    return spotlightAnim.value
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConsoleTileCard(
    item: LibraryDeckItem,
    isFocused: Boolean,
    config: LibraryScreenCustomizationConfig,
    accentOverride: Color,
    sweepPhaseProvider: () -> Float,
    reduceMotion: Boolean,
    isCloudRomm: Boolean,
    exactMetrics: InterchangeableLibraryLayoutMath.ExactGridMetrics? = null,
    gridSpotlightIntensity: Float = 1f,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = remember(item) {
        when (item) {
            is LibraryDeckItem.ConsoleDeck -> ConsolePlatformPalette.forConsoleId(item.console.id)
            is LibraryDeckItem.BuiltInFolder -> ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
            is LibraryDeckItem.CustomCollectionFolder -> ConsolePlatformPalette.forConsoleId("folder_collection")
        }
    }
    val tileAccent = if (config.accentColorSource == AccentColorSource.PLATFORM_AUTO) style.primaryAccent else accentOverride
    val solidConsoleBg = remember(style) { ConsolePlatformPalette.solidCardColorFor(style) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPopped = isFocused || isHovered
    val theme = LocalConsoleTheme.current
    val density = LocalDensity.current
    val animSpec = remember(config.focusAnimation) { focusSpringFor(config.focusAnimation) }
    val popScale by animateFloatAsState(
        targetValue = if (isPopped && !reduceMotion) (exactMetrics?.focusPopScale ?: config.focusZoomScale) else 1f,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 460f),
        label = "console_tile_pop_scale"
    )
    val focusProgress by animateFloatAsState(
        targetValue = if (isPopped) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(140, easing = FastOutSlowInEasing),
        label = "console_tile_focus_progress"
    )
    val effectiveSpot = (focusProgress * gridSpotlightIntensity.coerceIn(0f, 1f)).coerceIn(0f, 1f)
    val tiltDeg by animateFloatAsState(
        targetValue = if (exactMetrics == null && isPopped && config.subtle3DTiltOnFocus && !reduceMotion) 6f else 0f,
        animationSpec = animSpec,
        label = "console_tile_tilt"
    )
    val cornerDp = if (exactMetrics != null) 8f else config.cornerRadiusDp
    val cornerPx = with(density) { cornerDp.dp.toPx() }
    val shape = RoundedCornerShape(cornerDp.dp)
    val lightingRenderer = rememberCardSurfaceLightingRenderer(
        accent = tileAccent,
        isLightTheme = theme.isLight
    )
    val gridReflectionLayer = if (exactMetrics != null && focusProgress > 0.02f) rememberGraphicsLayer() else null
    val shadowBaseDp = (config.cardDropShadowPercent / 100f * 14f).coerceIn(0f, 22f)
    val unfocusedFilter = remember(config.unfocusedMonochromeFade, isFocused) {
        if (config.unfocusedMonochromeFade && !isFocused) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.12f) })
        } else null
    }
    val aspect = when (config.boxArtAspect) {
        com.kvn92.arcds.data.model.BoxArtAspectMode.AUTO -> 4f / 3f
        else -> config.boxArtAspect.fixedRatio ?: (4f / 3f)
    }
    val bundledArtRes = remember(item) {
        when (item) {
            is LibraryDeckItem.ConsoleDeck -> ConsoleBundledArtwork.hardwareArtRes(item.console.id)
            is LibraryDeckItem.BuiltInFolder -> ConsoleBundledArtwork.folderArtRes(item.kind.paletteKey)
            is LibraryDeckItem.CustomCollectionFolder -> ConsoleBundledArtwork.folderArtRes("folder_collection")
        }
    }
    val exactTitleSp = when (config.gridDensity) {
        LibraryDisplayDensity.LARGE -> 11f
        LibraryDisplayDensity.MEDIUM -> 10f
        LibraryDisplayDensity.SMALL -> 9.5f
        LibraryDisplayDensity.CYLINDER -> 10f
    }

    val colModifier = if (exactMetrics != null) {
        modifier
            .fillMaxWidth()
            .height(exactMetrics.tileHeightDp.dp)
            .zIndex(if (isPopped) 10f else 0f)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
                translationY = if (isPopped && !reduceMotion) -2.dp.toPx() * focusProgress else 0f
                transformOrigin = TransformOrigin.Center
            }
            .hoverable(interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("console_tile_${item.id}")
    } else {
        modifier
            .zIndex(if (isPopped) 10f else 0f)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
                rotationY = tiltDeg
                cameraDistance = 14f * this.density
            }
            .hoverable(interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("console_tile_${item.id}")
    }

    Column(
        modifier = colModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (exactMetrics != null) Arrangement.Top else Arrangement.spacedBy(5.dp)
    ) {
    val artBoxModifier = if (exactMetrics != null) {
            val slabLipPx = with(density) {
                (if (isPopped) ConsoleHardware3DReliefMath.GRID_FOCUSED_3D_LIP_DP else ConsoleHardware3DReliefMath.GRID_UNFOCUSED_3D_LIP_DP).dp.toPx()
            }
            val slabLipColor = remember(solidConsoleBg, theme.isLight) {
                lerp(solidConsoleBg, Color.Black, if (theme.isLight) 0.24f else 0.48f)
            }
            Modifier
                .fillMaxWidth()
                .height(exactMetrics.artHeightDp.dp)
                .drawBehind {
                    lightingRenderer.drawGridStageHaloAndShadow(
                        scope = this,
                        focusProgress = effectiveSpot,
                        restBoost = gridSpotlightIntensity,
                        cornerRadiusPx = cornerPx,
                        isFrameless3dBox = false
                    )
                    // Subtle seamless 3D slab bottom lip anchoring each console card in Grid view
                    drawRoundRect(
                        color = slabLipColor,
                        topLeft = Offset(0f, slabLipPx),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                }
                .clip(shape)
                .drawWithContent {
                    if (gridReflectionLayer != null) {
                        val layerSize = IntSize(
                            width = size.width.roundToInt().coerceAtLeast(1),
                            height = size.height.roundToInt().coerceAtLeast(1)
                        )
                        gridReflectionLayer.record(layerSize) {
                            this@drawWithContent.drawContent()
                            lightingRenderer.drawGridCardFaceSheenAndRim(
                                scope = this,
                                focusProgress = effectiveSpot,
                                restBoost = gridSpotlightIntensity,
                                cornerRadiusPx = cornerPx
                            )
                        }
                        drawLayer(gridReflectionLayer)
                    } else {
                        drawContent()
                    }
                }
                .drawWithCache {
                    val tintBrush = ConsoleSimpleCardFinish.buildTintBrush(
                        baseColor = solidConsoleBg,
                        width = size.width,
                        height = size.height,
                        isLightTheme = theme.isLight
                    )
                    onDrawBehind {
                        drawRect(brush = tintBrush)
                        ConsoleSimpleCardFinish.drawGrainOverlay(this)
                    }
                }
                .then(
                    if (isPopped) {
                        Modifier.border(
                            2.dp,
                            lerp(theme.hairlineBorder, tileAccent, 0.35f + 0.65f * gridSpotlightIntensity),
                            shape
                        )
                    } else {
                        Modifier.border(1.dp, theme.hairlineBorder, shape)
                    }
                )
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .then(
                    if (isPopped && config.showAmbientTileGlow) {
                        Modifier.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to tileAccent.copy(alpha = 0.45f),
                                    1f to Color.Transparent
                                ),
                                radius = maxOf(size.width, size.height) * 0.78f
                            )
                        }
                    } else Modifier
                )
                .shadow(
                    elevation = if (isPopped) shadowBaseDp.dp else (shadowBaseDp * 0.35f).dp,
                    shape = shape,
                    ambientColor = tileAccent.copy(alpha = 0.35f),
                    spotColor = tileAccent.copy(alpha = 0.55f)
                )
                .clip(shape)
                .drawWithCache {
                    val tintBrush = ConsoleSimpleCardFinish.buildTintBrush(
                        baseColor = solidConsoleBg,
                        width = size.width,
                        height = size.height,
                        isLightTheme = theme.isLight
                    )
                    onDrawBehind {
                        drawRect(brush = tintBrush)
                        ConsoleSimpleCardFinish.drawGrainOverlay(this)
                    }
                }
                .focusBorderOverlay(
                    isFocused = isPopped,
                    borderStyle = config.focusBorderStyle,
                    thicknessDp = config.borderThicknessDp,
                    cornerRadiusDp = cornerDp,
                    accent = tileAccent,
                    secondaryAccent = style.secondaryAccent,
                    lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
                    sweepPhaseProvider = sweepPhaseProvider
                )
        }

        Box(
            modifier = artBoxModifier,
            contentAlignment = Alignment.Center
        ) {
            val photoUrl = (item as? LibraryDeckItem.ConsoleDeck)?.console?.photoUrl
            val consoleId = (item as? LibraryDeckItem.ConsoleDeck)?.console?.id
            val silhouette = (item as? LibraryDeckItem.BuiltInFolder)?.kind?.silhouette
            val context = LocalContext.current
            val innerDensity = density.density
            val reliefSample = ConsoleHardware3DReliefMath.sampleForGrid(
                focusProgress = focusProgress,
                spotlightIntensity = gridSpotlightIntensity,
                isLightTheme = theme.isLight,
                reduceMotion = reduceMotion
            )
            val useGpuRelief = ConsoleHardware3DReliefMath.shouldUseGpuHardwareRelief(Build.VERSION.SDK_INT)
            val hardwareDepthColor = remember(solidConsoleBg, theme.isLight) {
                lerp(solidConsoleBg, Color.Black, if (theme.isLight) 0.32f else 0.58f)
            }
            val hardwareSpecColor = remember(tileAccent) {
                CardSurfaceLightingMath.computeStageLightTint(
                    tileAccent,
                    CardSurfaceLightingMath.STAGE_ACCENT_MIX_SHEEN
                )
            }
            val hardwareShadowTint = remember(theme.isLight) {
                ColorFilter.tint(Color.Black, BlendMode.SrcIn)
            }
            val hardwareDepthTint = remember(hardwareDepthColor) {
                ColorFilter.tint(hardwareDepthColor, BlendMode.SrcIn)
            }
            val hardwareSpecTint = remember(hardwareSpecColor) {
                ColorFilter.tint(hardwareSpecColor, BlendMode.SrcIn)
            }
            val gpuReliefCache = remember(useGpuRelief) {
                if (useGpuRelief && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    HardwareReliefGpuEffectCache()
                } else {
                    null
                }
            }

            @Composable
            fun GridHardwareReliefLayers(
                model: ImageRequest,
                scale: ContentScale,
                artPad: androidx.compose.ui.unit.Dp
            ) {
                if (useGpuRelief && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && gpuReliefCache != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                renderEffect = gpuReliefCache.resolve(
                                    sample = reliefSample,
                                    depthTint = hardwareDepthColor,
                                    specTint = hardwareSpecColor,
                                    density = innerDensity
                                )
                            }
                    ) {
                        AsyncImage(
                            model = model,
                            contentDescription = item.title,
                            contentScale = scale,
                            colorFilter = unfocusedFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(artPad)
                                .graphicsLayer {
                                    translationY = reliefSample.parallaxYDp * innerDensity
                                    scaleX = reliefSample.foregroundScale
                                    scaleY = reliefSample.foregroundScale
                                }
                        )
                    }
                    return
                }
                val painter = rememberAsyncImagePainter(
                    model = model,
                    contentScale = scale
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(artPad)
                        .then(if (scale == ContentScale.Crop) Modifier.clipToBounds() else Modifier)
                        .semantics { contentDescription = item.title }
                        .drawBehind {
                            if (painter.state !is AsyncImagePainter.State.Success) return@drawBehind
                            val srcSize = painter.intrinsicSize
                            if (!srcSize.isSpecified || srcSize.width <= 0f || srcSize.height <= 0f) return@drawBehind
                            val sf = scale.computeScaleFactor(srcSize, size)
                            val drawW = srcSize.width * sf.scaleX
                            val drawH = srcSize.height * sf.scaleY
                            val drawSize = Size(drawW, drawH)
                            val left = (size.width - drawW) * 0.5f
                            val top = (size.height - drawH) * 0.5f
                            val pivot = Offset(size.width * 0.5f, size.height * 0.5f)

                            fun drawPass(
                                txDp: Float,
                                tyDp: Float,
                                sx: Float,
                                sy: Float,
                                passAlpha: Float,
                                filter: ColorFilter?
                            ) {
                                if (passAlpha <= 0.004f) return
                                withTransform({
                                    translate(left = txDp * innerDensity, top = tyDp * innerDensity)
                                    scale(scaleX = sx, scaleY = sy, pivot = pivot)
                                    translate(left = left, top = top)
                                }) {
                                    with(painter) {
                                        draw(size = drawSize, alpha = passAlpha, colorFilter = filter)
                                    }
                                }
                            }

                            drawPass(
                                reliefSample.shadowOffsetXDp,
                                reliefSample.shadowOffsetYDp,
                                reliefSample.foregroundScale * 1.015f,
                                reliefSample.foregroundScale * 0.965f,
                                reliefSample.shadowAlpha,
                                hardwareShadowTint
                            )
                            drawPass(
                                reliefSample.depthRimOffsetXDp,
                                reliefSample.depthRimOffsetYDp,
                                reliefSample.foregroundScale,
                                reliefSample.foregroundScale,
                                reliefSample.depthRimAlpha,
                                hardwareDepthTint
                            )
                            if (reliefSample.specularRimAlpha > 0.01f) {
                                drawPass(
                                    reliefSample.specularRimOffsetXDp,
                                    reliefSample.specularRimOffsetYDp,
                                    reliefSample.foregroundScale,
                                    reliefSample.foregroundScale,
                                    reliefSample.specularRimAlpha,
                                    hardwareSpecTint
                                )
                            }
                            drawPass(
                                0f,
                                reliefSample.parallaxYDp,
                                reliefSample.foregroundScale,
                                reliefSample.foregroundScale,
                                1f,
                                unfocusedFilter
                            )
                        }
                )
            }

            when {
                !photoUrl.isNullOrBlank() -> {
                    val photoRequest = remember(photoUrl, context, useGpuRelief) {
                        ImageRequest.Builder(context)
                            .data(photoUrl)
                            .size(448, 384)
                            .precision(Precision.INEXACT)
                            .allowRgb565(false)
                            .allowHardware(useGpuRelief)
                            .apply {
                                if (!useGpuRelief) {
                                    transformations(ConsoleHardware3DReliefTransformation)
                                }
                            }
                            .crossfade(false)
                            .build()
                    }
                    val artScale = if (config.boxArtFitMode == BoxArtFitMode.FILL_CROP) ContentScale.Crop else ContentScale.Fit
                    val artPad = if (config.boxArtFitMode == BoxArtFitMode.FIT_WHOLE) 10.dp else 0.dp
                    GridHardwareReliefLayers(model = photoRequest, scale = artScale, artPad = artPad)
                }
                bundledArtRes != null -> {
                    val resRequest = remember(bundledArtRes, context, useGpuRelief) {
                        ImageRequest.Builder(context)
                            .data(bundledArtRes)
                            .size(448, 384)
                            .precision(Precision.INEXACT)
                            .allowRgb565(false)
                            .allowHardware(useGpuRelief)
                            .apply {
                                if (!useGpuRelief) {
                                    transformations(ConsoleHardware3DReliefTransformation)
                                }
                            }
                            .crossfade(false)
                            .build()
                    }
                    GridHardwareReliefLayers(model = resRequest, scale = ContentScale.Fit, artPad = 10.dp)
                }
                consoleId != null -> {
                    ConsoleHardwareEmblem(
                        consoleId = consoleId,
                        primaryAccent = Color.White.copy(alpha = 0.94f),
                        secondaryAccent = tileAccent,
                        strokeAlpha = 0.92f,
                        modifier = Modifier.fillMaxSize(0.62f)
                    )
                }
                silhouette != null -> {
                    ConsoleSilhouetteEmblem(
                        silhouette = silhouette,
                        primaryAccent = Color.White.copy(alpha = 0.94f),
                        secondaryAccent = tileAccent,
                        strokeAlpha = 0.92f,
                        modifier = Modifier.fillMaxSize(0.56f)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.Gamepad,
                        contentDescription = item.title,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            // Deep theater unfocused & moving dimming scrim (lifts to 0% when spotlight blooms on stop)
            val unfocusedBaseDim = if (exactMetrics != null) {
                maxOf(if (theme.isLight) 0.34f else 0.78f, (config.unfocusedDimPercent / 100f * 0.88f).coerceIn(0f, 0.88f))
            } else {
                (config.unfocusedDimPercent / 100f * 0.78f).coerceIn(0f, 0.78f)
            }
            val movingFocusDim = if (exactMetrics != null) {
                if (theme.isLight) 0.28f else 0.55f
            } else {
                0f
            }
            val dimAlpha = if (theme.isLight) 0f else (
                (1f - focusProgress) * unfocusedBaseDim +
                    focusProgress * (1f - gridSpotlightIntensity.coerceIn(0f, 1f)) * movingFocusDim
                ).coerceIn(0f, 0.85f)
            if (dimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }

            // Game count badge
            if (config.showGameCountBadges &&
                (exactMetrics == null || exactMetrics.tileWidthDp >= 78f) &&
                shouldShowBadge(config.badgeVisibilityMode, isFocused)
            ) {
                Surface(
                    shape = ConsolePlateShapes.Badge,
                    color = LocalConsoleTheme.current.cardSurfaceStrong,
                    modifier = Modifier
                        .align(cornerAlignment(config.badgeCornerPlacement))
                        .padding(if (exactMetrics != null) 4.dp else 6.dp)
                        .border(1.dp, tileAccent.copy(alpha = 0.55f), ConsolePlateShapes.Badge)
                ) {
                    Text(
                        text = if (isCloudRomm && exactMetrics == null) "${item.gameCount} Cloud" else "${item.gameCount}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (exactMetrics != null) 9.sp else 11.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(
                            horizontal = if (exactMetrics != null) 5.dp else 7.dp,
                            vertical = if (exactMetrics != null) 1.dp else 2.dp
                        )
                    )
                }
            }

            // Overlay title if configured (legacy non-exact tiles)
            if (exactMetrics == null && config.titleDisplayMode == TitleDisplayMode.OVERLAY_GRADIENT) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to Color(0xE6060910)
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    StyledTileTitle(
                        text = item.title,
                        isFocused = isFocused,
                        config = config,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }

        if (exactMetrics != null) {
            val artHeightPx = with(density) { exactMetrics.artHeightDp.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .padding(top = 2.dp)
            ) {
                if (gridReflectionLayer != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                clip = true
                                compositingStrategy = CompositingStrategy.Offscreen
                                alpha = if (theme.isLight) {
                                    (focusProgress * 0.88f).coerceIn(0f, 1f)
                                } else {
                                    (effectiveSpot * 0.95f).coerceIn(0f, 1f)
                                }
                            }
                            .drawWithCache {
                                val mask = Brush.verticalGradient(
                                    0.00f to Color.Black.copy(alpha = 0.34f),
                                    0.35f to Color.Black.copy(alpha = 0.12f),
                                    0.72f to Color.Black.copy(alpha = 0.02f),
                                    1.00f to Color.Transparent
                                )
                                onDrawBehind {
                                    withTransform({
                                        translate(top = artHeightPx)
                                        scale(scaleX = 1f, scaleY = -1f, pivot = Offset.Zero)
                                    }) {
                                        drawLayer(gridReflectionLayer)
                                    }
                                    drawRect(brush = mask, blendMode = BlendMode.DstIn)
                                }
                            }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(exactMetrics.titleAreaHeightDp.dp)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.title,
                    fontSize = exactTitleSp.sp,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    color = if (isFocused) theme.textStrong else theme.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val showBelowTitle = config.titleDisplayMode == TitleDisplayMode.BELOW_TILE ||
                (config.titleDisplayMode == TitleDisplayMode.FOCUSED_ONLY && isFocused)
            if (showBelowTitle) {
                StyledTileTitle(
                    text = item.title,
                    isFocused = isFocused,
                    config = config,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConsoleListRowItem(
    item: LibraryDeckItem,
    index: Int,
    isFocused: Boolean,
    config: LibraryScreenCustomizationConfig,
    accentOverride: Color,
    sweepPhaseProvider: () -> Float,
    reduceMotion: Boolean,
    exactMetrics: InterchangeableLibraryLayoutMath.ExactListMetrics? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val style = remember(item) {
        when (item) {
            is LibraryDeckItem.ConsoleDeck -> ConsolePlatformPalette.forConsoleId(item.console.id)
            is LibraryDeckItem.BuiltInFolder -> ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
            is LibraryDeckItem.CustomCollectionFolder -> ConsolePlatformPalette.forConsoleId("folder_collection")
        }
    }
    val rowAccent = if (config.accentColorSource == AccentColorSource.PLATFORM_AUTO) style.primaryAccent else accentOverride
    val rowHeight = (exactMetrics?.rowHeightDp ?: config.listRowDensity.rowHeightDp).dp
    val clampedRadius = if (exactMetrics != null) 8f else config.cornerRadiusDp.coerceAtMost(20f)
    val shape = RoundedCornerShape(clampedRadius.dp)
    val theme = LocalConsoleTheme.current
    val bgColor = if (exactMetrics != null) {
        if (isFocused) rowAccent.copy(alpha = 0.22f) else theme.glassSurface.copy(alpha = 0.44f)
    } else {
        when (config.listRowStyle) {
            ListRowStyle.GLASS_PILLS -> if (isFocused) rowAccent.copy(alpha = 0.24f) else theme.glassSurface.copy(alpha = 0.56f)
            ListRowStyle.MINIMAL_CLEAN -> if (isFocused) rowAccent.copy(alpha = 0.16f) else Color.Transparent
            ListRowStyle.ART_BANNERS -> if (isFocused) rowAccent.copy(alpha = 0.30f) else theme.cardSurface
            ListRowStyle.STRIPED -> if (isFocused) rowAccent.copy(alpha = 0.26f) else if (index % 2 == 0) theme.surface.copy(alpha = 0.42f) else theme.backgroundElevated.copy(alpha = 0.24f)
        }
    }
    val bundledArtRes = remember(item) {
        when (item) {
            is LibraryDeckItem.ConsoleDeck -> ConsoleBundledArtwork.hardwareArtRes(item.console.id)
            is LibraryDeckItem.BuiltInFolder -> ConsoleBundledArtwork.folderArtRes(item.kind.paletteKey)
            is LibraryDeckItem.CustomCollectionFolder -> ConsoleBundledArtwork.folderArtRes("folder_collection")
        }
    }
    val photoUrl = (item as? LibraryDeckItem.ConsoleDeck)?.console?.photoUrl
    val consoleId = (item as? LibraryDeckItem.ConsoleDeck)?.console?.id
    val silhouette = (item as? LibraryDeckItem.BuiltInFolder)?.kind?.silhouette

    val rowBorderMod = if (exactMetrics != null) {
        Modifier.border(
            width = if (isFocused) 1.5.dp else 1.dp,
            color = if (isFocused) rowAccent else theme.hairlineBorder,
            shape = shape
        )
    } else {
        Modifier.focusBorderOverlay(
            isFocused = isFocused,
            borderStyle = config.focusBorderStyle,
            thicknessDp = config.borderThicknessDp,
            cornerRadiusDp = clampedRadius,
            accent = rowAccent,
            secondaryAccent = style.secondaryAccent,
            lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
            sweepPhaseProvider = sweepPhaseProvider
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clip(shape)
            .background(bgColor)
            .then(rowBorderMod)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = if (exactMetrics != null && exactMetrics.rowHeightDp < 36f) 8.dp else 12.dp)
            .testTag("console_list_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (exactMetrics != null && exactMetrics.rowHeightDp < 36f) 8.dp else 12.dp)
    ) {
        if (config.showListThumbnails) {
            val thumbSize = (exactMetrics?.thumbSizeDp ?: (config.listRowDensity.rowHeightDp - 14f)).dp
            val thumbWidth = (thumbSize.value * 1.32f).dp
            val solidConsoleBg = remember(style) { ConsolePlatformPalette.solidCardColorFor(style) }
            val context = LocalContext.current
            Box(
                modifier = Modifier
                    .size(width = thumbWidth, height = thumbSize)
                    .clip(RoundedCornerShape(6.dp))
                    .background(solidConsoleBg),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !photoUrl.isNullOrBlank() -> {
                        val photoReq = remember(photoUrl, context) {
                            ImageRequest.Builder(context)
                                .data(photoUrl)
                                .allowRgb565(false)
                                .crossfade(true)
                                .build()
                        }
                        AsyncImage(
                            model = photoReq,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    }
                    bundledArtRes != null -> {
                        val resReq = remember(bundledArtRes, context) {
                            ImageRequest.Builder(context)
                                .data(bundledArtRes)
                                .allowRgb565(false)
                                .crossfade(true)
                                .build()
                        }
                        AsyncImage(
                            model = resReq,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    }
                    consoleId != null -> {
                        ConsoleHardwareEmblem(
                            consoleId = consoleId,
                            primaryAccent = Color.White,
                            secondaryAccent = rowAccent,
                            strokeAlpha = 0.9f,
                            modifier = Modifier.fillMaxSize(0.75f)
                        )
                    }
                    silhouette != null -> {
                        ConsoleSilhouetteEmblem(
                            silhouette = silhouette,
                            primaryAccent = Color.White,
                            secondaryAccent = rowAccent,
                            strokeAlpha = 0.9f,
                            modifier = Modifier.fillMaxSize(0.68f)
                        )
                    }
                    else -> {
                        Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = rowAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            if (exactMetrics != null) {
                Text(
                    text = item.title,
                    fontSize = exactMetrics.titleFontSp.sp,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    color = if (isFocused) LocalConsoleTheme.current.textStrong else LocalConsoleTheme.current.textPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                StyledTileTitle(
                    text = item.title,
                    isFocused = isFocused,
                    config = config,
                    textAlign = TextAlign.Start
                )
            }
            val console = (item as? LibraryDeckItem.ConsoleDeck)?.console
            val showSub = if (exactMetrics != null) {
                exactMetrics.showMetaSubline && console != null
            } else {
                config.showConsoleSpecsAndYear && console != null
            }
            if (showSub && console != null) {
                Text(
                    text = "${console.manufacturer} • ${console.releaseYear}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = (exactMetrics?.metaFontSp ?: 10.5f).sp
                    ),
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (config.showGameCountBadges) {
            val compactCount = exactMetrics != null && exactMetrics.rowHeightDp < 36f
            Surface(
                shape = ConsolePlateShapes.Badge,
                color = if (isFocused) rowAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f)
            ) {
                Text(
                    text = when {
                        compactCount -> "${item.gameCount}"
                        item.gameCount == 1 -> "1 Game"
                        else -> "${item.gameCount} Games"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compactCount) 9.sp else 10.5.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(
                        horizontal = if (compactCount) 6.dp else 9.dp,
                        vertical = if (compactCount) 1.dp else 3.dp
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameCoverTileCard(
    game: GameItem,
    isFocused: Boolean,
    config: LibraryScreenCustomizationConfig,
    accentOverride: Color,
    raProgressLabel: String?,
    isCloudRomm: Boolean,
    sweepPhaseProvider: () -> Float,
    reduceMotion: Boolean,
    exactMetrics: InterchangeableLibraryLayoutMath.ExactGridMetrics? = null,
    gridSpotlightIntensity: Float = 1f,
    stageContext: GamesStageContext = GamesStageContext(),
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = remember(game.consoleId) { ConsolePlatformPalette.forConsoleId(game.consoleId) }
    val tileAccent = if (config.accentColorSource == AccentColorSource.PLATFORM_AUTO) style.primaryAccent else accentOverride
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPopped = isFocused || isHovered
    val tileTheme = LocalConsoleTheme.current
    val density = LocalDensity.current
    val animSpec = remember(config.focusAnimation) { focusSpringFor(config.focusAnimation) }
    val popScale by animateFloatAsState(
        targetValue = if (isPopped && !reduceMotion) (exactMetrics?.focusPopScale ?: config.focusZoomScale) else 1f,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 460f),
        label = "game_tile_pop_scale"
    )
    val focusProgress by animateFloatAsState(
        targetValue = if (isPopped) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(140, easing = FastOutSlowInEasing),
        label = "game_tile_focus_progress"
    )
    val effectiveSpot = (focusProgress * gridSpotlightIntensity.coerceIn(0f, 1f)).coerceIn(0f, 1f)
    val tiltDeg by animateFloatAsState(
        targetValue = if (exactMetrics == null && isPopped && config.subtle3DTiltOnFocus && !reduceMotion) 6f else 0f,
        animationSpec = animSpec,
        label = "game_tile_tilt"
    )
    val aspect = remember(config.boxArtAspect, game.consoleId) {
        InterchangeableLibraryLayoutMath.resolveBoxArtAspectRatio(config.boxArtAspect, game.consoleId)
    }
    val boxSpec = remember(game.consoleId) { com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor(game.consoleId) }
    val isFrameless3dBox = stageContext.prefer3dBoxArt &&
        !game.box3dArtUrl.isNullOrBlank() &&
        config.tileArtSource == TileArtSource.PRIMARY_ART
    val artUrl = remember(game, config.tileArtSource, stageContext.prefer3dBoxArt) {
        if (isFrameless3dBox) game.box3dArtUrl else resolveGameTileArtUrl(game, config.tileArtSource, stageContext.prefer3dBoxArt)
    }
    var loadedImageAspect by remember(artUrl) {
        mutableStateOf(com.kvn92.arcds.data.model.GameCoverAspectCache.get(artUrl))
    }
    val cornerDp = if (exactMetrics != null) boxSpec.cornerRadiusDp else config.cornerRadiusDp
    val cornerPx = with(density) { cornerDp.dp.toPx() }
    val shape = RoundedCornerShape(cornerDp.dp)
    val lightingRenderer = rememberCardSurfaceLightingRenderer(
        accent = tileAccent,
        isLightTheme = tileTheme.isLight
    )
    val gridReflectionLayer = if (exactMetrics != null && focusProgress > 0.02f) rememberGraphicsLayer() else null
    val shadowBaseDp = (config.cardDropShadowPercent / 100f * 14f).coerceIn(0f, 22f)
    val unfocusedBaseDim = if (exactMetrics != null) {
        maxOf(if (tileTheme.isLight) 0.34f else 0.78f, (config.unfocusedDimPercent / 100f * 0.88f).coerceIn(0f, 0.88f))
    } else {
        (config.unfocusedDimPercent / 100f * 0.78f).coerceIn(0f, 0.78f)
    }
    val movingFocusDim = if (exactMetrics != null) {
        if (tileTheme.isLight) 0.28f else 0.55f
    } else {
        0f
    }
    val dimAlpha = if (tileTheme.isLight) 0f else (
        (1f - focusProgress) * unfocusedBaseDim +
            focusProgress * (1f - gridSpotlightIntensity.coerceIn(0f, 1f)) * movingFocusDim
        ).coerceIn(0f, 0.85f)
    val dimBucket = (dimAlpha * 16f).roundToInt().coerceIn(0, 16)
    val unfocusedFilter = remember(config.unfocusedMonochromeFade, isFocused, isFrameless3dBox, exactMetrics != null, dimBucket) {
        val quantDim = dimBucket / 16f
        when {
            isFrameless3dBox && exactMetrics != null && quantDim > 0.01f -> {
                val sat = if (config.unfocusedMonochromeFade && !isFocused) 0.12f else 1f
                val bright = (1f - quantDim * 0.88f).coerceIn(0.22f, 1f)
                ColorFilter.colorMatrix(
                    ColorMatrix().apply {
                        setToSaturation(sat)
                        for (i in 0 until 15) {
                            values[i] *= bright
                        }
                    }
                )
            }
            config.unfocusedMonochromeFade && !isFocused -> {
                ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.12f) })
            }
            else -> null
        }
    }
    val discCount = remember(game.discUrisJson) { MultiDiscGrouper.decodeDiscs(game.discUrisJson).size }
    val isBatchSelected = stageContext.isBatchMode && game.id in stageContext.selectedBatchGameIds
    val isRunning = game.id in stageContext.runningGameIds
    val isRaTracked = game.id in stageContext.raTrackedGameIds || !game.raGameIdOverride.isNullOrBlank()
    val isInstalled = isCloudRomm && game.id in stageContext.rommInstalledIds
    val queueStatus = stageContext.rommQueueByGameId[game.id]?.status
    val exactTitleSp = when (config.gridDensity) {
        LibraryDisplayDensity.LARGE -> 11f
        LibraryDisplayDensity.MEDIUM -> 10f
        LibraryDisplayDensity.SMALL -> 9.5f
        LibraryDisplayDensity.CYLINDER -> 10f
    }

    val colModifier = if (exactMetrics != null) {
        modifier
            .fillMaxWidth()
            .height(exactMetrics.tileHeightDp.dp)
            .zIndex(if (isPopped) 10f else 0f)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
                translationY = if (isPopped && !reduceMotion) -2.dp.toPx() * focusProgress else 0f
                transformOrigin = TransformOrigin.Center
            }
            .hoverable(interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("game_tile_${game.id}")
    } else {
        modifier
            .zIndex(if (isPopped) 10f else 0f)
            .graphicsLayer {
                scaleX = popScale
                scaleY = popScale
                rotationY = tiltDeg
                cameraDistance = 14f * this.density
            }
            .hoverable(interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("game_tile_${game.id}")
    }

    Column(
        modifier = colModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (exactMetrics != null) Arrangement.Top else Arrangement.spacedBy(5.dp)
    ) {
        val artBoxModifier = if (isFrameless3dBox) {
            Modifier
                .fillMaxWidth()
                .then(if (exactMetrics != null) Modifier.height(exactMetrics.artHeightDp.dp) else Modifier.aspectRatio(aspect))
                .drawBehind {
                    if (exactMetrics != null) {
                        lightingRenderer.drawGridStageHaloAndShadow(
                            scope = this,
                            focusProgress = effectiveSpot,
                            restBoost = gridSpotlightIntensity,
                            cornerRadiusPx = cornerPx,
                            isFrameless3dBox = true
                        )
                    } else {
                        if (isPopped) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to tileAccent.copy(alpha = 0.44f),
                                    1f to Color.Transparent
                                ),
                                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.58f),
                                radius = maxOf(size.width, size.height) * 0.72f
                            )
                        }
                        val shadowW = size.width * 0.76f
                        val shadowH = (size.height * 0.12f).coerceAtLeast(8f)
                        val shadowLeft = (size.width - shadowW) * 0.5f
                        val shadowTop = size.height - shadowH * 0.85f
                        drawOval(
                            brush = Brush.radialGradient(
                                0f to Color.Black.copy(alpha = if (tileTheme.isLight) (if (isPopped) 0.30f else 0.20f) else (if (isPopped) 0.58f else 0.44f)),
                                0.72f to Color.Black.copy(alpha = if (tileTheme.isLight) 0.08f else 0.18f),
                                1f to Color.Transparent,
                                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, shadowTop + shadowH * 0.5f),
                                radius = shadowW * 0.55f
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(shadowLeft, shadowTop),
                            size = androidx.compose.ui.geometry.Size(shadowW, shadowH)
                        )
                    }
                }
                .drawWithContent {
                    if (gridReflectionLayer != null) {
                        val layerSize = IntSize(
                            width = size.width.roundToInt().coerceAtLeast(1),
                            height = size.height.roundToInt().coerceAtLeast(1)
                        )
                        gridReflectionLayer.record(layerSize) {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(gridReflectionLayer)
                    } else {
                        drawContent()
                    }
                }
        } else if (exactMetrics != null) {
            val borderColor = when {
                isPopped -> lerp(tileTheme.hairlineBorder, tileAccent, 0.35f + 0.65f * gridSpotlightIntensity)
                isBatchSelected -> LauncherColors.StatusGreen
                else -> tileTheme.hairlineBorder
            }
            val morphedCoverAr = remember(boxSpec, loadedImageAspect) {
                com.kvn92.arcds.data.model.ConsolePhysicalCatalog.resolveMorphedBoxAspect(boxSpec, loadedImageAspect)
            }
            val wrappedWidthDp = remember(exactMetrics.artHeightDp, exactMetrics.tileWidthDp, morphedCoverAr) {
                (exactMetrics.artHeightDp * morphedCoverAr)
                    .coerceIn(exactMetrics.tileWidthDp * 0.45f, exactMetrics.tileWidthDp)
            }
            val wrappedHeightDp = remember(exactMetrics.artHeightDp, wrappedWidthDp, morphedCoverAr) {
                val maxH = exactMetrics.artHeightDp
                val naturalH = wrappedWidthDp / morphedCoverAr.coerceAtLeast(0.35f)
                naturalH.coerceIn(maxH * 0.48f, maxH)
            }
            Modifier
                .width(wrappedWidthDp.dp)
                .height(wrappedHeightDp.dp)
                .drawBehind {
                    lightingRenderer.drawGridStageHaloAndShadow(
                        scope = this,
                        focusProgress = effectiveSpot,
                        restBoost = gridSpotlightIntensity,
                        cornerRadiusPx = cornerPx,
                        isFrameless3dBox = false
                    )
                }
                .clip(shape)
                .drawWithContent {
                    if (gridReflectionLayer != null) {
                        val layerSize = IntSize(
                            width = size.width.roundToInt().coerceAtLeast(1),
                            height = size.height.roundToInt().coerceAtLeast(1)
                        )
                        gridReflectionLayer.record(layerSize) {
                            this@drawWithContent.drawContent()
                            lightingRenderer.drawGridCardFaceSheenAndRim(
                                scope = this,
                                focusProgress = effectiveSpot,
                                restBoost = gridSpotlightIntensity,
                                cornerRadiusPx = cornerPx
                            )
                        }
                        drawLayer(gridReflectionLayer)
                    } else {
                        drawContent()
                    }
                }
                .background(tileFinishBrush(config.cardFinish, tileAccent, style.secondaryAccent, tileTheme))
                .then(if (isPopped) Modifier.background(tileAccent.copy(alpha = 0.06f * gridSpotlightIntensity)) else Modifier)
                .border(if (isPopped || isBatchSelected) 2.dp else 1.dp, borderColor, shape)
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .then(
                    if (isPopped && config.showAmbientTileGlow) {
                        Modifier.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to tileAccent.copy(alpha = 0.48f),
                                    1f to Color.Transparent
                                ),
                                radius = maxOf(size.width, size.height) * 0.80f
                            )
                        }
                    } else Modifier
                )
                .shadow(
                    elevation = if (isPopped) shadowBaseDp.dp else (shadowBaseDp * 0.3f).dp,
                    shape = shape,
                    ambientColor = tileAccent.copy(alpha = 0.32f),
                    spotColor = tileAccent.copy(alpha = 0.56f)
                )
                .clip(shape)
                .background(tileFinishBrush(config.cardFinish, tileAccent, style.secondaryAccent, tileTheme))
                .focusBorderOverlay(
                    isFocused = isPopped,
                    borderStyle = config.focusBorderStyle,
                    thicknessDp = config.borderThicknessDp,
                    cornerRadiusDp = cornerDp,
                    accent = tileAccent,
                    secondaryAccent = style.secondaryAccent,
                    lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
                    sweepPhaseProvider = sweepPhaseProvider
                )
        }

        val resolvedScale = when {
            isFrameless3dBox -> ContentScale.Fit
            exactMetrics != null -> ContentScale.Fit
            config.boxArtFitMode == BoxArtFitMode.FILL_CROP -> ContentScale.Crop
            else -> ContentScale.Fit
        }

        // Keep exact grid row height aligned while centering tightly-wrapped cover boxes inside the cell
        Box(
            modifier = if (exactMetrics != null && !isFrameless3dBox) {
                Modifier.fillMaxWidth().height(exactMetrics.artHeightDp.dp)
            } else {
                Modifier.fillMaxWidth()
            },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = artBoxModifier,
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(artUrl).crossfade(true).build(),
                        contentDescription = game.displayTitle,
                        contentScale = resolvedScale,
                        onSuccess = { state ->
                            val sz = state.painter.intrinsicSize
                            if (sz.width > 0f && sz.height > 0f) {
                                val ar = sz.width / sz.height
                                loadedImageAspect = ar
                                com.kvn92.arcds.data.model.GameCoverAspectCache.put(artUrl, ar)
                            }
                        },
                        colorFilter = unfocusedFilter,
                        modifier = if (isFrameless3dBox) Modifier.fillMaxSize().padding(bottom = 4.dp) else Modifier.fillMaxSize()
                    )
                } else {
                MissingArtPlaceholder(
                    game = game,
                    accent = tileAccent,
                    fallbackStyle = config.missingArtFallback
                )
            }

            // Optional Clear Logo overlay on non-exact tiles
            if (exactMetrics == null && config.showClearLogoOverlayOnTiles && !game.clearLogoUrl.isNullOrBlank()) {
                NormalizedGameClearLogo(
                    logoUrl = game.clearLogoUrl,
                    contentDescription = null,
                    preset = GameClearLogoPreset.TILE_OVERLAY,
                    reserveSlotHeight = false,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                )
            }

            // Unfocused dimming scrim on framed cards only (frameless 3D PNGs dim via RGB ColorMatrix)
            if (!isFrameless3dBox && dimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }

            // Batch mode corner selector
            if (stageContext.isBatchMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(ConsolePlateShapes.Badge)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(2.dp)
                ) {
                    Icon(
                        imageVector = if (isBatchSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isBatchSelected) "Selected" else "Not selected",
                        tint = if (isBatchSelected) LauncherColors.StatusGreen else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Status / Rating / RA / Multi-Disc / Cloud Badges
            val showBadges = shouldShowBadge(config.badgeVisibilityMode, isFocused) &&
                (exactMetrics == null || exactMetrics.tileWidthDp >= 74f)
            if (showBadges) {
                Row(
                    modifier = Modifier
                        .align(cornerAlignment(config.badgeCornerPlacement))
                        .padding(if (exactMetrics != null) 4.dp else 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (isRunning) {
                        MiniBadgePill(text = "LIVE", accent = LauncherColors.StatusGreen)
                    }
                    if (config.showStatusBadges && game.isFavorite) {
                        MiniBadgePill(text = "★", accent = Color(0xFFFFC107))
                    }
                    if (queueStatus == DownloadQueueStatus.DOWNLOADING || queueStatus == DownloadQueueStatus.QUEUED) {
                        MiniBadgePill(text = "DL", accent = Color(0xFF38BDF8))
                    } else if (isInstalled) {
                        MiniBadgePill(text = "LOCAL", accent = LauncherColors.StatusGreen)
                    } else if (config.showStatusBadges && isCloudRomm && exactMetrics == null) {
                        MiniBadgePill(text = "CLOUD", accent = Color(0xFF38BDF8))
                    }
                    if (config.showRaProgressBadge && !raProgressLabel.isNullOrBlank()) {
                        MiniBadgePill(text = raProgressLabel, accent = Color(0xFFF59E0B))
                    } else if (config.showRaProgressBadge && isRaTracked && (exactMetrics == null || exactMetrics.tileWidthDp >= 100f)) {
                        MiniBadgePill(text = "RA", accent = Color(0xFFF59E0B))
                    }
                    if (exactMetrics == null) {
                        if (config.showRatingYearPill && game.rating != null) {
                            MiniBadgePill(text = "%.1f".format(game.rating), accent = tileAccent)
                        } else if (config.showRatingYearPill && game.releaseYear != null) {
                            MiniBadgePill(text = game.releaseYear.toString(), accent = tileAccent)
                        }
                        if (config.showMultiDiscBadge && discCount > 1) {
                            MiniBadgePill(text = "${discCount}D", accent = Color(0xFFA78BFA))
                        }
                    }
                }
            }

            if (exactMetrics == null && config.titleDisplayMode == TitleDisplayMode.OVERLAY_GRADIENT) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color(0xEB060910)))
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                ) {
                    StyledTileTitle(text = game.displayTitle, isFocused = isFocused, config = config, textAlign = TextAlign.Start)
                }
            }
        }
        }

        if (exactMetrics != null) {
            val artHeightPx = with(density) { exactMetrics.artHeightDp.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .padding(top = 2.dp)
            ) {
                if (gridReflectionLayer != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                clip = true
                                compositingStrategy = CompositingStrategy.Offscreen
                                alpha = if (tileTheme.isLight) {
                                    (focusProgress * 0.88f).coerceIn(0f, 1f)
                                } else {
                                    (effectiveSpot * 0.95f).coerceIn(0f, 1f)
                                }
                            }
                            .drawWithCache {
                                val mask = Brush.verticalGradient(
                                    0.00f to Color.Black.copy(alpha = 0.34f),
                                    0.35f to Color.Black.copy(alpha = 0.12f),
                                    0.72f to Color.Black.copy(alpha = 0.02f),
                                    1.00f to Color.Transparent
                                )
                                onDrawBehind {
                                    withTransform({
                                        translate(top = artHeightPx)
                                        scale(scaleX = 1f, scaleY = -1f, pivot = Offset.Zero)
                                    }) {
                                        drawLayer(gridReflectionLayer)
                                    }
                                    drawRect(brush = mask, blendMode = BlendMode.DstIn)
                                }
                            }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(exactMetrics.titleAreaHeightDp.dp)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = game.displayTitle,
                    fontSize = exactTitleSp.sp,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    color = if (isFocused) tileTheme.textStrong else tileTheme.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val showBelow = config.titleDisplayMode == TitleDisplayMode.BELOW_TILE ||
                (config.titleDisplayMode == TitleDisplayMode.FOCUSED_ONLY && isFocused)
            if (showBelow) {
                StyledTileTitle(
                    text = game.displayTitle,
                    isFocused = isFocused,
                    config = config,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameListRowItem(
    game: GameItem,
    index: Int,
    isFocused: Boolean,
    config: LibraryScreenCustomizationConfig,
    accentOverride: Color,
    raProgressLabel: String?,
    activeEmulatorLabel: String?,
    isCloudRomm: Boolean,
    sweepPhaseProvider: () -> Float,
    reduceMotion: Boolean,
    exactMetrics: InterchangeableLibraryLayoutMath.ExactListMetrics? = null,
    stageContext: GamesStageContext = GamesStageContext(),
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val style = remember(game.consoleId) { ConsolePlatformPalette.forConsoleId(game.consoleId) }
    val rowAccent = if (config.accentColorSource == AccentColorSource.PLATFORM_AUTO) style.primaryAccent else accentOverride
    val rowHeight = (exactMetrics?.rowHeightDp ?: config.listRowDensity.rowHeightDp).dp
    val clampedRadius = if (exactMetrics != null) 8f else config.cornerRadiusDp.coerceAtMost(20f)
    val shape = RoundedCornerShape(clampedRadius.dp)
    val is3dThumb = stageContext.prefer3dBoxArt && !game.box3dArtUrl.isNullOrBlank() && config.tileArtSource == TileArtSource.PRIMARY_ART
    val artUrl = remember(game, config.tileArtSource, stageContext.prefer3dBoxArt) {
        resolveGameTileArtUrl(game, config.tileArtSource, stageContext.prefer3dBoxArt)
    }
    val discCount = remember(game.discUrisJson) { MultiDiscGrouper.decodeDiscs(game.discUrisJson).size }
    val isBatchSelected = stageContext.isBatchMode && game.id in stageContext.selectedBatchGameIds
    val isRunning = game.id in stageContext.runningGameIds
    val isRaTracked = game.id in stageContext.raTrackedGameIds || !game.raGameIdOverride.isNullOrBlank()
    val isInstalled = isCloudRomm && game.id in stageContext.rommInstalledIds
    val queueStatus = stageContext.rommQueueByGameId[game.id]?.status

    val theme = LocalConsoleTheme.current
    val bgColor = if (exactMetrics != null) {
        if (isFocused) rowAccent.copy(alpha = 0.22f) else theme.glassSurface.copy(alpha = 0.44f)
    } else {
        when (config.listRowStyle) {
            ListRowStyle.GLASS_PILLS -> if (isFocused) rowAccent.copy(alpha = 0.24f) else theme.glassSurface.copy(alpha = 0.56f)
            ListRowStyle.MINIMAL_CLEAN -> if (isFocused) rowAccent.copy(alpha = 0.16f) else Color.Transparent
            ListRowStyle.ART_BANNERS -> if (isFocused) rowAccent.copy(alpha = 0.28f) else theme.cardSurface
            ListRowStyle.STRIPED -> if (isFocused) rowAccent.copy(alpha = 0.26f) else if (index % 2 == 0) theme.surface.copy(alpha = 0.42f) else theme.backgroundElevated.copy(alpha = 0.24f)
        }
    }

    val rowBorderMod = if (exactMetrics != null) {
        Modifier.border(
            width = if (isFocused || isBatchSelected) 1.5.dp else 1.dp,
            color = when {
                isFocused -> rowAccent
                isBatchSelected -> LauncherColors.StatusGreen
                else -> theme.hairlineBorder
            },
            shape = shape
        )
    } else {
        Modifier.focusBorderOverlay(
            isFocused = isFocused,
            borderStyle = config.focusBorderStyle,
            thicknessDp = config.borderThicknessDp,
            cornerRadiusDp = clampedRadius,
            accent = rowAccent,
            secondaryAccent = style.secondaryAccent,
            lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
            sweepPhaseProvider = sweepPhaseProvider
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clip(shape)
            .background(bgColor)
            .then(rowBorderMod)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("game_list_row_${game.id}")
    ) {
        val context = LocalContext.current
        // Optional subtle background banner art when ListRowStyle == ART_BANNERS
        if (exactMetrics == null && config.listRowStyle == ListRowStyle.ART_BANNERS && !artUrl.isNullOrBlank()) {
            val bannerReq = remember(artUrl, context) {
                ImageRequest.Builder(context)
                    .data(artUrl)
                    .size(480, 128)
                    .precision(Precision.INEXACT)
                    .allowRgb565(true)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = bannerReq,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (isFocused) 0.34f else 0.16f }
            )
        }

        val compactRow = exactMetrics != null && exactMetrics.rowHeightDp < 36f
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = if (compactRow) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactRow) 7.dp else 10.dp)
        ) {
            if (stageContext.isBatchMode) {
                Icon(
                    imageVector = if (isBatchSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = if (isBatchSelected) "Selected" else "Not selected",
                    tint = if (isBatchSelected) LauncherColors.StatusGreen else theme.textSecondary,
                    modifier = Modifier.size(if (compactRow) 15.dp else 18.dp)
                )
            }

            if (config.showListThumbnails) {
                val thumbH = (exactMetrics?.thumbSizeDp ?: (config.listRowDensity.rowHeightDp - 14f)).dp
                val thumbW = (thumbH.value * 0.78f).dp
                Box(
                    modifier = Modifier
                        .size(width = thumbW, height = thumbH)
                        .then(
                            if (is3dThumb) Modifier
                            else Modifier.clip(GameListThumbShape6).background(rowAccent.copy(alpha = 0.18f))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!artUrl.isNullOrBlank()) {
                        val thumbReq = remember(artUrl, context, is3dThumb) {
                            ImageRequest.Builder(context)
                                .data(artUrl)
                                .size(160, 200)
                                .precision(Precision.INEXACT)
                                .allowRgb565(!is3dThumb)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = thumbReq,
                            contentDescription = null,
                            contentScale = if (is3dThumb) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Gamepad,
                            contentDescription = null,
                            tint = rowAccent,
                            modifier = Modifier.size(if (compactRow) 13.dp else 18.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                if (exactMetrics != null) {
                    Text(
                        text = game.displayTitle,
                        fontSize = exactMetrics.titleFontSp.sp,
                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                        color = if (isFocused) theme.textStrong else theme.textPrimary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    StyledTileTitle(
                        text = game.displayTitle,
                        isFocused = isFocused,
                        config = config,
                        textAlign = TextAlign.Start
                    )
                }
                val showMeta = exactMetrics?.showMetaSubline ?: true
                if (showMeta) {
                    val metaBits = buildList {
                        if (config.showRatingYearPill && game.releaseYear != null) add(game.releaseYear.toString())
                        game.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (config.showPlaytimeAndRaStats && game.playTimeMinutes > 0) add(formatPlayTimeShort(game.playTimeMinutes))
                    }
                    if (metaBits.isNotEmpty()) {
                        Text(
                            text = metaBits.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = (exactMetrics?.metaFontSp ?: 10.5f).sp
                            ),
                            color = theme.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(if (compactRow) 3.dp else 5.dp), verticalAlignment = Alignment.CenterVertically) {
                val iconSize = if (compactRow) 13.dp else 16.dp
                if (isRunning) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Running", tint = LauncherColors.StatusGreen, modifier = Modifier.size(iconSize))
                }
                if (config.showEmulatorPill && !activeEmulatorLabel.isNullOrBlank() && !compactRow) {
                    MiniBadgePill(text = activeEmulatorLabel, accent = rowAccent)
                }
                if (config.showMultiDiscBadge && discCount > 1 && !compactRow) {
                    MiniBadgePill(text = "${discCount}D", accent = Color(0xFFA78BFA))
                }
                if (config.showRaProgressBadge && !raProgressLabel.isNullOrBlank() && !compactRow) {
                    MiniBadgePill(text = raProgressLabel, accent = Color(0xFFF59E0B))
                } else if (isRaTracked) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = "RetroAchievements", tint = Color(0xFFF59E0B), modifier = Modifier.size(iconSize))
                }
                if (queueStatus == DownloadQueueStatus.DOWNLOADING || queueStatus == DownloadQueueStatus.QUEUED) {
                    Icon(Icons.Rounded.Downloading, contentDescription = "Downloading", tint = Color(0xFF38BDF8), modifier = Modifier.size(iconSize))
                } else if (isInstalled) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = "Installed", tint = LauncherColors.StatusGreen, modifier = Modifier.size(iconSize))
                } else if (config.showStatusBadges && isCloudRomm) {
                    Icon(Icons.Rounded.CloudQueue, contentDescription = "Cloud ROM", tint = Color(0xFF38BDF8), modifier = Modifier.size(iconSize))
                }
                if (config.showStatusBadges && game.playStatusEnum != GamePlayStatus.NONE && !compactRow) {
                    MiniBadgePill(text = game.playStatusEnum.badgeText.orEmpty(), accent = rowAccent)
                }
                if (config.showStatusBadges && game.isFavorite) {
                    Icon(Icons.Rounded.Favorite, contentDescription = "Favorite", tint = Color(0xFFFF6B8B), modifier = Modifier.size(iconSize))
                }
            }
        }
    }
}

@Composable
private fun GameMetadataPane(
    game: GameItem,
    config: LibraryScreenCustomizationConfig,
    accent: Color,
    emulatorLabel: String?,
    raProgressLabel: String?,
    reduceMotion: Boolean,
    descriptionScrollEvents: SharedFlow<Int>? = null,
    prefer3dBoxArt: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Optional idle art cycling between Box Art -> Screenshot -> Hero Art
    var showSecondaryShot by remember(game.id) { mutableStateOf(false) }
    LaunchedEffect(game.id, config.idleScreenshotCycle, reduceMotion) {
        showSecondaryShot = false
        if (!reduceMotion && config.idleScreenshotCycle && !game.screenshotUrl.isNullOrBlank() && !game.preferredBoxArt(prefer3dBoxArt).isNullOrBlank()) {
            while (true) {
                delay(5000L)
                showSecondaryShot = !showSecondaryShot
            }
        }
    }

    val synopsisScrollState = rememberScrollState()
    LaunchedEffect(game.id) {
        synopsisScrollState.scrollTo(0)
    }
    LaunchedEffect(game.id, descriptionScrollEvents) {
        descriptionScrollEvents?.collect { delta ->
            val target = (synopsisScrollState.value + delta * 72).coerceIn(0, synopsisScrollState.maxValue)
            synopsisScrollState.animateScrollTo(target)
        }
    }

    val displayedArtUrl = if (showSecondaryShot && !game.screenshotUrl.isNullOrBlank()) {
        game.screenshotUrl
    } else {
        game.preferredBoxArt(prefer3dBoxArt) ?: game.screenshotUrl ?: game.heroArtUrl
    }
    val artRatio = config.artMetadataHeightSplit.coerceIn(0.35f, 0.70f)
    val infoRatio = (1f - artRatio).coerceAtLeast(0.30f)
    val shape = RoundedCornerShape(18.dp)

    val theme = LocalConsoleTheme.current
    Surface(
        shape = shape,
        color = theme.cardSurface,
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.34f), shape)
            .testTag("game_metadata_pane")
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Artwork Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(artRatio)
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.background.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                if (!displayedArtUrl.isNullOrBlank()) {
                    val metaContext = LocalContext.current
                    AnimatedContent(
                        targetState = displayedArtUrl,
                        transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
                        label = "meta_art_swap",
                        modifier = Modifier.fillMaxSize()
                    ) { url ->
                        val metaArtReq = remember(url, metaContext) {
                            ImageRequest.Builder(metaContext)
                                .data(url)
                                .size(640, 640)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = metaArtReq,
                            contentDescription = game.displayTitle,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                } else {
                    MissingArtPlaceholder(game = game, accent = accent, fallbackStyle = config.missingArtFallback)
                }
                val resolvedVideoUri = game.videoUriOverride?.takeIf { it.isNotBlank() }
                    ?: game.videoPreviewUrl?.takeIf { it.isNotBlank() }
                if (!resolvedVideoUri.isNullOrBlank()) {
                    IdleGameVideoPreviewLayer(
                        gameKey = game.id,
                        title = game.displayTitle,
                        videoUri = resolvedVideoUri,
                        accent = accent,
                        disableAutoPlay = reduceMotion || com.kvn92.arcds.ui.theme.LocalBatterySaver.current,
                        fallbackTargetName = if (!game.screenshotUrl.isNullOrBlank()) "SCREENSHOT" else "BOX_ART",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Bottom Metadata Column
            Column(
                modifier = Modifier.fillMaxWidth().weight(infoRatio),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (config.metadataHeaderStyle == MetadataHeaderStyle.CLEAR_LOGO) {
                    NormalizedGameClearLogo(
                        logoUrl = game.clearLogoUrl,
                        contentDescription = game.displayTitle,
                        preset = GameClearLogoPreset.SPLIT_PANE_HEADER,
                        alignment = Alignment.CenterStart,
                        fillSlotWidth = true,
                        fallback = {
                            Text(
                                text = game.displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = theme.textStrong,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                } else {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = theme.textStrong,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Chips: Year, Rating, Playtime, RA, Emulator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    game.releaseYear?.let { MiniBadgePill(text = it.toString(), accent = accent) }
                    game.rating?.let { MiniBadgePill(text = "★ ${"%.1f".format(it)}", accent = Color(0xFFFFC107)) }
                    if (config.showPlaytimeAndRaStats && game.playTimeMinutes > 0) {
                        MiniBadgePill(text = formatPlayTimeShort(game.playTimeMinutes), accent = Color(0xFF38BDF8))
                    }
                    if (config.showPlaytimeAndRaStats && !raProgressLabel.isNullOrBlank()) {
                        MiniBadgePill(text = raProgressLabel, accent = Color(0xFFF59E0B))
                    }
                    if (config.showEmulatorPill && !emulatorLabel.isNullOrBlank()) {
                        MiniBadgePill(text = emulatorLabel, accent = Color(0xFFA78BFA))
                    }
                }

                if (config.showSynopsisInPane && game.description.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(synopsisScrollState)
                    ) {
                        Text(
                            text = game.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameBottomInfoBar(
    game: GameItem,
    accent: Color,
    detailed: Boolean,
    emulatorLabel: String?,
    raProgressLabel: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LocalConsoleTheme.current.cardSurfaceStrong,
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .testTag("game_bottom_info_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = if (detailed) 11.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = LocalConsoleTheme.current.textStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detailed) {
                    val subtitle = listOfNotNull(
                        game.developer?.takeIf { it.isNotBlank() },
                        game.releaseYear?.toString(),
                        game.genre?.takeIf { it.isNotBlank() },
                        game.description.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalConsoleTheme.current.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (game.rating != null) MiniBadgePill(text = "★ ${"%.1f".format(game.rating)}", accent = Color(0xFFFFC107))
                if (!raProgressLabel.isNullOrBlank()) MiniBadgePill(text = raProgressLabel, accent = Color(0xFFF59E0B))
                if (!emulatorLabel.isNullOrBlank()) MiniBadgePill(text = emulatorLabel, accent = accent)
            }
        }
    }
}

@Composable
private fun RecentlyPlayedMiniShelf(
    games: List<GameItem>,
    accent: Color,
    onGameClick: (GameItem) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LocalConsoleTheme.current.cardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LocalConsoleTheme.current.hairlineBorder, RoundedCornerShape(14.dp))
            .testTag("recently_played_mini_shelf")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(
                text = "Continue",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = LocalConsoleTheme.current.textStrong
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(games, key = { _, g -> g.id }) { _, game ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onGameClick(game) }
                    ) {
                        Text(
                            text = game.displayTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlphabetQuickJumpRail(
    buckets: Map<Char, Int>,
    activeLetter: Char,
    accent: Color,
    onJumpToIndex: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LocalConsoleTheme.current.cardSurface,
        modifier = Modifier
            .fillMaxHeight()
            .width(28.dp)
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .testTag("alphabet_quick_jump_rail")
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            for ((letter, index) in buckets) {
                val active = letter == activeLetter
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) accent else Color.Transparent)
                        .clickable { onJumpToIndex(index) }
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = letter.toString(),
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (active) Color.Black else Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MissingArtPlaceholder(
    game: GameItem,
    accent: Color,
    fallbackStyle: MissingArtFallbackStyle
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    0f to accent.copy(alpha = 0.34f),
                    1f to LocalConsoleTheme.current.backgroundElevated
                )
            )
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        when (fallbackStyle) {
            MissingArtFallbackStyle.JEWEL_PLATE, MissingArtFallbackStyle.RETRO_CARTRIDGE -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ConsoleHardwareEmblem(
                        consoleId = game.consoleId,
                        primaryAccent = Color.White.copy(alpha = 0.9f),
                        secondaryAccent = accent,
                        strokeAlpha = 0.9f,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            MissingArtFallbackStyle.MINIMAL_TEXT -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = game.consoleId.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            MissingArtFallbackStyle.SOLID_GLASS -> {
                Text(
                    text = game.displayTitle.take(2).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StyledTileTitle(
    text: String,
    isFocused: Boolean,
    config: LibraryScreenCustomizationConfig,
    textAlign: TextAlign
) {
    val fontSize = (13f * (config.titleFontScalePercent / 100f)).sp
    val maxLines = when (config.longTitleMode) {
        LongTitleMode.TWO_LINE_WRAP -> 2
        LongTitleMode.MARQUEE, LongTitleMode.SINGLE_LINE -> 1
    }
    val marqueeMod = if (config.longTitleMode == LongTitleMode.MARQUEE && isFocused) {
        Modifier.basicMarquee()
    } else {
        Modifier
    }
    Text(
        text = text,
        fontSize = fontSize,
        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
        color = if (isFocused) Color.White else Color.White.copy(alpha = 0.84f),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = marqueeMod
    )
}

@Composable
private fun MiniBadgePill(
    text: String,
    accent: Color
) {
    if (text.isBlank()) return
    Surface(
        shape = ConsolePlateShapes.Badge,
        color = LocalConsoleTheme.current.cardSurfaceStrong,
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.65f), ConsolePlateShapes.Badge)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun tileFinishBrush(
    finish: CarouselCardFinish,
    accent: Color,
    secondaryAccent: Color,
    theme: ConsoleThemeTokens
): Brush = when (finish) {
    CarouselCardFinish.JEWEL -> Brush.linearGradient(
        0f to accent.copy(alpha = 0.50f),
        0.55f to theme.surface,
        1f to secondaryAccent.copy(alpha = 0.42f)
    )
    CarouselCardFinish.FROSTED_GLASS -> Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.16f),
        0.5f to accent.copy(alpha = 0.18f),
        1f to theme.glassSurface
    )
    CarouselCardFinish.OBSIDIAN_DARK -> Brush.linearGradient(
        0f to theme.surfaceVariant,
        1f to theme.backgroundElevated
    )
}

private fun Modifier.focusBorderOverlay(
    isFocused: Boolean,
    borderStyle: FocusBorderStyle,
    thicknessDp: Float,
    cornerRadiusDp: Float,
    accent: Color,
    secondaryAccent: Color,
    lightSweepEnabled: Boolean,
    sweepPhaseProvider: () -> Float
): Modifier = drawWithContent {
    drawContent()
    if (!isFocused || borderStyle == FocusBorderStyle.NONE) return@drawWithContent
    val strokePx = thicknessDp.coerceIn(0.5f, 6f).dp.toPx()
    val cr = cornerRadiusDp.dp.toPx()

    when (borderStyle) {
        FocusBorderStyle.NEON -> {
            drawRoundRect(
                brush = Brush.linearGradient(0f to Color.White, 0.45f to accent, 1f to secondaryAccent),
                cornerRadius = CornerRadius(cr),
                style = Stroke(width = strokePx)
            )
        }
        FocusBorderStyle.GLASS -> {
            drawRoundRect(
                brush = Brush.linearGradient(0f to Color.White.copy(alpha = 0.92f), 1f to Color(0xFFCAE6FF).copy(alpha = 0.72f)),
                cornerRadius = CornerRadius(cr),
                style = Stroke(width = strokePx)
            )
        }
        FocusBorderStyle.CHROME -> {
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to Color.White,
                    0.35f to Color(0xFF94A3B8),
                    0.65f to Color.White,
                    1f to Color(0xFF64748B)
                ),
                cornerRadius = CornerRadius(cr),
                style = Stroke(width = strokePx)
            )
        }
        FocusBorderStyle.CORNER_BRACKETS -> {
            val len = minOf(size.width, size.height) * 0.24f
            val inset = strokePx * 0.5f
            val c = accent
            // Top-Left
            drawLine(c, Offset(inset, inset), Offset(inset + len, inset), strokePx)
            drawLine(c, Offset(inset, inset), Offset(inset, inset + len), strokePx)
            // Top-Right
            drawLine(c, Offset(size.width - inset, inset), Offset(size.width - inset - len, inset), strokePx)
            drawLine(c, Offset(size.width - inset, inset), Offset(size.width - inset, inset + len), strokePx)
            // Bottom-Left
            drawLine(c, Offset(inset, size.height - inset), Offset(inset + len, size.height - inset), strokePx)
            drawLine(c, Offset(inset, size.height - inset), Offset(inset, size.height - inset - len), strokePx)
            // Bottom-Right
            drawLine(c, Offset(size.width - inset, size.height - inset), Offset(size.width - inset - len, size.height - inset), strokePx)
            drawLine(c, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - len), strokePx)
        }
        FocusBorderStyle.NONE -> Unit
    }

    if (lightSweepEnabled) {
        val phase = sweepPhaseProvider()
        val halfW = size.width * 0.5f
        val halfH = size.height * 0.5f
        val cometRadius = maxOf(size.width, size.height) * 0.52f
        val c1 = Offset(halfW + cos(phase) * halfW, halfH + sin(phase) * halfH)
        drawRoundRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.96f),
                0.4f to accent.copy(alpha = 0.80f),
                1f to Color.Transparent,
                center = c1,
                radius = cometRadius
            ),
            cornerRadius = CornerRadius(cr),
            style = Stroke(width = strokePx + 1.5.dp.toPx())
        )
    }
}

private fun focusSpringFor(animation: LibraryFocusAnimation) = when (animation) {
    LibraryFocusAnimation.SMOOTH_GLIDE -> spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
    LibraryFocusAnimation.ARCADE_POP -> spring<Float>(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium)
    LibraryFocusAnimation.SNAPPY_DETENT -> spring<Float>(dampingRatio = 0.95f, stiffness = Spring.StiffnessHigh)
    LibraryFocusAnimation.TILT_SHIFT_3D -> spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    LibraryFocusAnimation.CASCADE_REVEAL -> spring<Float>(dampingRatio = 0.76f, stiffness = Spring.StiffnessLow)
}

private fun shouldShowBadge(mode: BadgeVisibilityMode, isFocused: Boolean): Boolean = when (mode) {
    BadgeVisibilityMode.ALL_TILES -> true
    BadgeVisibilityMode.FOCUSED_ONLY -> isFocused
}

private fun cornerAlignment(placement: BadgeCornerPlacement): Alignment = when (placement) {
    BadgeCornerPlacement.TOP_RIGHT -> Alignment.TopEnd
    BadgeCornerPlacement.BOTTOM_RIGHT -> Alignment.BottomEnd
    BadgeCornerPlacement.BOTTOM_BAR -> Alignment.BottomCenter
}

private fun formatPlayTimeShort(minutes: Int): String = when {
    minutes < 60 -> "${minutes}m"
    else -> "${minutes / 60}h ${minutes % 60}m"
}
