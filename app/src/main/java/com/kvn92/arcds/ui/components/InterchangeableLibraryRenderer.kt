package com.kvn92.arcds.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CloudQueue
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvn92.arcds.core.system.MultiDiscGrouper
import com.kvn92.arcds.data.model.AccentColorSource
import com.kvn92.arcds.data.model.BackdropMotionMode
import com.kvn92.arcds.data.model.BadgeCornerPlacement
import com.kvn92.arcds.data.model.BadgeVisibilityMode
import com.kvn92.arcds.data.model.BoxArtFitMode
import com.kvn92.arcds.data.model.CarouselCardFinish
import com.kvn92.arcds.data.model.FocusBorderStyle
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.LibraryDeckItem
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
import kotlin.math.PI
import kotlin.math.cos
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
    val activeDetails = remember(activeItem, isCloudRomm) {
        ConsoleDetailsCardData.fromDeckItem(activeItem, isCloudCollection = isCloudRomm)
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

        // Optional Dynamic Color-Wash Backdrop for non-carousel layouts (Carousel stage has its own backdrop)
        if (cleanConfig.viewEngine != LibraryViewEngine.CAROUSEL_3D && cleanConfig.showDynamicBackdrop) {
            DynamicStageBackdrop(
                artUrl = (activeItem as? LibraryDeckItem.ConsoleDeck)?.console?.photoUrl,
                accent = resolvedAccent,
                config = cleanConfig,
                reduceMotion = reduceMotion,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (cleanConfig.viewEngine == LibraryViewEngine.CAROUSEL_3D) {
            val effectiveCarouselPlacement = if (isSingleScreenMode) {
                cleanConfig.metadataPlacement
            } else {
                // On Dual-Screen, allow user to explicitly enable Bottom/Side details on Screen 1 if chosen,
                // while default Dual-Screen Console config ships with MetadataPlacement.OFF.
                cleanConfig.metadataPlacement
            }
            VerticalConsoleCarousel(
                items = items,
                focusedIndex = safeIndex,
                reduceMotion = reduceMotion,
                isSingleScreenMode = isSingleScreenMode,
                isCloudRomm = isCloudRomm,
                showFloatingPrompts = showFloatingPrompts && cleanConfig.showControllerHints,
                carouselConfig = cleanConfig.carouselConfig,
                showDetailsInSingleScreen = effectiveCarouselPlacement != MetadataPlacement.OFF,
                metadataPlacement = effectiveCarouselPlacement,
                metadataPaneSide = cleanConfig.metadataPaneSide,
                recentGamesByConsoleId = recentGamesByConsoleId,
                continuePlayingGames = continuePlayingGames,
                onDeckItemFocus = onDeckItemFocus,
                onDeckItemClick = onDeckItemClick,
                onDeckItemLongPress = onDeckItemLongPress,
                onVisualCenterIndexChange = onVisualCenterIndexChange,
                onSpinFeedback = onSpinFeedback,
                onRecentGameClick = onRecentGameClick,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val outerPad = cleanConfig.outerMarginDp.dp
            val effectiveCols = InterchangeableLibraryLayoutMath.effectiveGridColumns(cleanConfig, isPortrait)
            LaunchedEffect(effectiveCols, cleanConfig.viewEngine) {
                if (cleanConfig.viewEngine == LibraryViewEngine.GRID) {
                    onEffectiveGridColumnsChange(effectiveCols)
                }
            }
            val sweepPhase = rememberFocusSweepPhase(
                enabled = !reduceMotion && cleanConfig.animatedBorderLightSweep,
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
                                val gridState = rememberLazyGridState()
                                KeepStageGridItemVisible(
                                    state = gridState,
                                    focusedIndex = safeIndex,
                                    centerFocused = cleanConfig.scrollAnchorMode == ScrollAnchorMode.ALWAYS_CENTERED
                                )
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(effectiveCols),
                                    state = gridState,
                                    contentPadding = PaddingValues(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(cleanConfig.tileSpacingDp.dp),
                                    verticalArrangement = Arrangement.spacedBy(cleanConfig.tileSpacingDp.dp),
                                    modifier = Modifier.fillMaxSize().testTag("console_grid_view")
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

                            LibraryViewEngine.LIST -> {
                                val listState = rememberLazyListState()
                                KeepStageListItemVisible(
                                    state = listState,
                                    focusedIndex = safeIndex,
                                    centerFocused = cleanConfig.scrollAnchorMode == ScrollAnchorMode.ALWAYS_CENTERED
                                )
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy((cleanConfig.tileSpacingDp * 0.55f).dp.coerceAtLeast(4.dp)),
                                    modifier = Modifier.fillMaxSize().testTag("console_list_view")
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

                            LibraryViewEngine.CAROUSEL_3D -> Unit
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
                                modifier = paneMod.fillMaxHeight()
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxSize().padding(outerPad),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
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
        enabled = !reduceMotion && cleanConfig.animatedBorderLightSweep,
        speed = 1.0f
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("interchangeable_games_stage_${cleanConfig.viewEngine.name.lowercase()}")
    ) {
        val isPortrait = maxHeight > maxWidth && maxWidth < 560.dp
        val outerPad = cleanConfig.outerMarginDp.dp
        val effectiveCols = InterchangeableLibraryLayoutMath.effectiveGridColumns(cleanConfig, isPortrait)
        LaunchedEffect(effectiveCols, cleanConfig.viewEngine) {
            if (cleanConfig.viewEngine == LibraryViewEngine.GRID) {
                onEffectiveGridColumnsChange(effectiveCols)
            }
        }

        // Dynamic focused-game art backdrop
        if (cleanConfig.showDynamicBackdrop) {
            DynamicStageBackdrop(
                artUrl = focusedGame.heroArtUrl ?: focusedGame.screenshotUrl ?: focusedGame.boxArtUrl,
                accent = resolvedAccent,
                config = cleanConfig,
                reduceMotion = reduceMotion,
                modifier = Modifier.fillMaxSize()
            )
        }

        val browserStage: @Composable (Modifier) -> Unit = { stageMod ->
            Column(
                modifier = stageMod,
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (cleanConfig.viewEngine) {
                            LibraryViewEngine.CAROUSEL_3D -> {
                                val cardContents = remember(games, cleanConfig.tileArtSource, cleanConfig.boxArtFitMode) {
                                    games.map { game ->
                                        val artUrl = resolveGameTileArtUrl(game, cleanConfig.tileArtSource)
                                        val pStyle = ConsolePlatformPalette.forConsoleId(game.consoleId)
                                        val badgeText = when {
                                            cleanConfig.showRatingYearPill && game.rating != null ->
                                                "★ ${"%.1f".format(game.rating)}"
                                            cleanConfig.showRatingYearPill && game.releaseYear != null ->
                                                game.releaseYear.toString()
                                            else -> null
                                        }
                                        VerticalCardContent(
                                            id = game.id,
                                            title = game.displayTitle,
                                            shortName = game.consoleId.uppercase(),
                                            gameCount = -1,
                                            photoUrl = artUrl,
                                            consoleId = game.consoleId,
                                            folderArtKey = null,
                                            silhouette = null,
                                            style = pStyle,
                                            customBadgeText = badgeText,
                                            clearLogoUrl = game.clearLogoUrl,
                                            fitCoverToFrame = cleanConfig.boxArtFitMode == BoxArtFitMode.FILL_CROP
                                        )
                                    }
                                }
                                Generic3DCarouselWheel(
                                    contents = cardContents,
                                    focusedIndex = safeIndex,
                                    carouselConfig = cleanConfig.carouselConfig,
                                    isSingleScreenMode = isSingleScreenMode,
                                    reduceMotion = reduceMotion,
                                    onItemFocus = onGameFocus,
                                    onItemClick = onGameClick,
                                    onItemLongPress = onGameLongPress,
                                    modifier = Modifier.fillMaxSize().testTag("games_3d_carousel_view")
                                )
                            }

                            LibraryViewEngine.GRID -> {
                                val gridState = rememberLazyGridState()
                                KeepStageGridItemVisible(
                                    state = gridState,
                                    focusedIndex = safeIndex,
                                    centerFocused = cleanConfig.scrollAnchorMode == ScrollAnchorMode.ALWAYS_CENTERED
                                )
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(effectiveCols),
                                    state = gridState,
                                    contentPadding = PaddingValues(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(cleanConfig.tileSpacingDp.dp),
                                    verticalArrangement = Arrangement.spacedBy(cleanConfig.tileSpacingDp.dp),
                                    modifier = Modifier.fillMaxSize().testTag("games_grid_view")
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

                            LibraryViewEngine.LIST -> {
                                val listState = rememberLazyListState()
                                KeepStageListItemVisible(
                                    state = listState,
                                    focusedIndex = safeIndex,
                                    centerFocused = cleanConfig.scrollAnchorMode == ScrollAnchorMode.ALWAYS_CENTERED
                                )
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy((cleanConfig.tileSpacingDp * 0.55f).dp.coerceAtLeast(4.dp)),
                                    modifier = Modifier.fillMaxSize().testTag("games_list_view")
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
                        }
                    }

                    // Optional A-Z Alphabet Quick-Jump Rail
                    if (cleanConfig.showAlphabetRail && alphabetMap.size > 1 && cleanConfig.viewEngine != LibraryViewEngine.COVER_STRIP) {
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
                browserStage(Modifier.fillMaxSize().padding(outerPad))
            }

            MetadataPlacement.BOTTOM_COMPACT, MetadataPlacement.BOTTOM_DETAILED -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(outerPad),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    browserStage(Modifier.fillMaxWidth().weight(1f))
                    GameBottomInfoBar(
                        game = focusedGame,
                        accent = resolvedAccent,
                        detailed = cleanConfig.metadataPlacement == MetadataPlacement.BOTTOM_DETAILED,
                        emulatorLabel = if (cleanConfig.showEmulatorPill) activeEmulatorLabel else null,
                        raProgressLabel = if (cleanConfig.showRaProgressBadge) raProgressByGameId[focusedGame.id] else null,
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
                        GameMetadataPane(
                            game = focusedGame,
                            config = cleanConfig,
                            accent = resolvedAccent,
                            emulatorLabel = activeEmulatorLabel,
                            raProgressLabel = raProgressByGameId[focusedGame.id],
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxWidth().weight(0.38f)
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
                            modifier = paneMod.fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxSize().padding(outerPad),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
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

private fun resolveGameTileArtUrl(game: GameItem, source: TileArtSource): String? = when (source) {
    TileArtSource.PRIMARY_ART -> game.boxArtUrl ?: game.heroArtUrl ?: game.screenshotUrl
    TileArtSource.SECONDARY_ART -> game.screenshotUrl ?: game.heroArtUrl ?: game.boxArtUrl
    TileArtSource.HERO_BANNER -> game.heroArtUrl ?: game.screenshotUrl ?: game.boxArtUrl
}

@Composable
private fun rememberFocusSweepPhase(enabled: Boolean, speed: Float): () -> Float {
    if (!enabled) return remember { { 0f } }
    val periodMs = (2400f / speed.coerceIn(0.5f, 2f)).toInt().coerceIn(900, 4800)
    val transition = rememberInfiniteTransition(label = "focus_border_sweep")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "focus_border_sweep_rad"
    )
    return { phase }
}

@Composable
private fun DynamicStageBackdrop(
    artUrl: String?,
    accent: Color,
    config: LibraryScreenCustomizationConfig,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val kenBurnsScale = if (!reduceMotion && config.backdropMotionMode == BackdropMotionMode.KEN_BURNS) {
        val t = rememberInfiniteTransition(label = "backdrop_ken_burns")
        t.animateFloat(
            initialValue = 1.02f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ken_burns_scale"
        ).value
    } else {
        1.04f
    }

    val dimAlpha = (config.backdropDimPercent / 100f).coerceIn(0f, 0.94f)
    val blurDp = config.backdropBlurDp.coerceIn(0f, 24f)

    Box(modifier = modifier.clip(RoundedCornerShape(0.dp))) {
        if (!artUrl.isNullOrBlank()) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0f) {
                Modifier.blur(blurDp.dp)
            } else {
                Modifier
            }
            AnimatedContent(
                targetState = artUrl,
                transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(340)) },
                label = "backdrop_art_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { url ->
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(url)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurMod)
                        .graphicsLayer {
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                        }
                )
            }
        }

        // Platform Color-Wash + Dimming scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to accent.copy(alpha = 0.24f),
                        0.65f to Color(0xFF070B12).copy(alpha = (dimAlpha * 0.85f).coerceIn(0.18f, 0.92f)),
                        1.0f to Color(0xFF05080F).copy(alpha = dimAlpha.coerceIn(0.25f, 0.96f))
                    )
                )
        )
    }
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
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.18f),
                    modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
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
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.18f),
                    modifier = Modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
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
                    shape = RoundedCornerShape(999.dp),
                    color = LocalConsoleTheme.current.cardSurfaceStrong,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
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
    val animSpec = remember(config.focusAnimation) { focusSpringFor(config.focusAnimation) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && !reduceMotion) config.focusZoomScale else 1f,
        animationSpec = animSpec,
        label = "console_tile_scale"
    )
    val tiltDeg by animateFloatAsState(
        targetValue = if (isFocused && config.subtle3DTiltOnFocus && !reduceMotion) 6f else 0f,
        animationSpec = animSpec,
        label = "console_tile_tilt"
    )
    val cornerDp = config.cornerRadiusDp.dp
    val shape = RoundedCornerShape(cornerDp)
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

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationY = tiltDeg
                cameraDistance = 14f * density
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("console_tile_${item.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .then(
                    if (isFocused && config.showAmbientTileGlow) {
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
                    elevation = if (isFocused) shadowBaseDp.dp else (shadowBaseDp * 0.35f).dp,
                    shape = shape,
                    ambientColor = tileAccent.copy(alpha = 0.35f),
                    spotColor = tileAccent.copy(alpha = 0.55f)
                )
                .clip(shape)
                .background(tileFinishBrush(config.cardFinish, tileAccent, style.secondaryAccent, LocalConsoleTheme.current))
                .focusBorderOverlay(
                    isFocused = isFocused,
                    borderStyle = config.focusBorderStyle,
                    thicknessDp = config.borderThicknessDp,
                    cornerRadiusDp = config.cornerRadiusDp,
                    accent = tileAccent,
                    secondaryAccent = style.secondaryAccent,
                    lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
                    sweepPhaseProvider = sweepPhaseProvider
                ),
            contentAlignment = Alignment.Center
        ) {
            val photoUrl = (item as? LibraryDeckItem.ConsoleDeck)?.console?.photoUrl
            val consoleId = (item as? LibraryDeckItem.ConsoleDeck)?.console?.id
            val silhouette = (item as? LibraryDeckItem.BuiltInFolder)?.kind?.silhouette

            when {
                !photoUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(photoUrl).crossfade(true).build(),
                        contentDescription = item.title,
                        contentScale = if (config.boxArtFitMode == BoxArtFitMode.FILL_CROP) ContentScale.Crop else ContentScale.Fit,
                        colorFilter = unfocusedFilter,
                        modifier = Modifier.fillMaxSize().padding(if (config.boxArtFitMode == BoxArtFitMode.FIT_WHOLE) 8.dp else 0.dp)
                    )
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

            // Unfocused dimming scrim
            if (!isFocused && config.unfocusedDimPercent > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (config.unfocusedDimPercent / 100f * 0.72f).coerceIn(0f, 0.72f)))
                )
            }

            // Game count badge
            if (config.showGameCountBadges && shouldShowBadge(config.badgeVisibilityMode, isFocused)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = LocalConsoleTheme.current.cardSurfaceStrong,
                    modifier = Modifier
                        .align(cornerAlignment(config.badgeCornerPlacement))
                        .padding(6.dp)
                        .border(1.dp, tileAccent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                ) {
                    Text(
                        text = if (isCloudRomm) "${item.gameCount} Cloud" else "${item.gameCount}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            // Overlay title if configured
            if (config.titleDisplayMode == TitleDisplayMode.OVERLAY_GRADIENT) {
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
    val rowHeight = config.listRowDensity.rowHeightDp.dp
    val clampedRadius = config.cornerRadiusDp.coerceAtMost(20f)
    val shape = RoundedCornerShape(clampedRadius.dp)
    val theme = LocalConsoleTheme.current
    val bgColor = when (config.listRowStyle) {
        ListRowStyle.GLASS_PILLS -> if (isFocused) rowAccent.copy(alpha = 0.24f) else theme.glassSurface.copy(alpha = 0.56f)
        ListRowStyle.MINIMAL_CLEAN -> if (isFocused) rowAccent.copy(alpha = 0.16f) else Color.Transparent
        ListRowStyle.ART_BANNERS -> if (isFocused) rowAccent.copy(alpha = 0.30f) else theme.cardSurface
        ListRowStyle.STRIPED -> if (isFocused) rowAccent.copy(alpha = 0.26f) else if (index % 2 == 0) theme.surface.copy(alpha = 0.42f) else theme.backgroundElevated.copy(alpha = 0.24f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clip(shape)
            .background(bgColor)
            .focusBorderOverlay(
                isFocused = isFocused,
                borderStyle = config.focusBorderStyle,
                thicknessDp = config.borderThicknessDp,
                cornerRadiusDp = clampedRadius,
                accent = rowAccent,
                secondaryAccent = style.secondaryAccent,
                lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
                sweepPhaseProvider = sweepPhaseProvider
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp)
            .testTag("console_list_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (config.showListThumbnails) {
            Box(
                modifier = Modifier
                    .size(rowHeight - 14.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(rowAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                val consoleId = (item as? LibraryDeckItem.ConsoleDeck)?.console?.id
                if (consoleId != null) {
                    ConsoleHardwareEmblem(
                        consoleId = consoleId,
                        primaryAccent = Color.White,
                        secondaryAccent = rowAccent,
                        strokeAlpha = 0.9f,
                        modifier = Modifier.fillMaxSize(0.75f)
                    )
                } else {
                    Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = rowAccent, modifier = Modifier.size(22.dp))
                }
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            StyledTileTitle(
                text = item.title,
                isFocused = isFocused,
                config = config,
                textAlign = TextAlign.Start
            )
            val console = (item as? LibraryDeckItem.ConsoleDeck)?.console
            if (config.showConsoleSpecsAndYear && console != null) {
                Text(
                    text = "${console.manufacturer} • ${console.releaseYear}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (config.showGameCountBadges) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isFocused) rowAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f)
            ) {
                Text(
                    text = if (item.gameCount == 1) "1 Game" else "${item.gameCount} Games",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = remember(game.consoleId) { ConsolePlatformPalette.forConsoleId(game.consoleId) }
    val tileAccent = if (config.accentColorSource == AccentColorSource.PLATFORM_AUTO) style.primaryAccent else accentOverride
    val animSpec = remember(config.focusAnimation) { focusSpringFor(config.focusAnimation) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && !reduceMotion) config.focusZoomScale else 1f,
        animationSpec = animSpec,
        label = "game_tile_scale"
    )
    val tiltDeg by animateFloatAsState(
        targetValue = if (isFocused && config.subtle3DTiltOnFocus && !reduceMotion) 6f else 0f,
        animationSpec = animSpec,
        label = "game_tile_tilt"
    )
    val aspect = remember(config.boxArtAspect, game.consoleId) {
        InterchangeableLibraryLayoutMath.resolveBoxArtAspectRatio(config.boxArtAspect, game.consoleId)
    }
    val artUrl = remember(game, config.tileArtSource) { resolveGameTileArtUrl(game, config.tileArtSource) }
    val shape = RoundedCornerShape(config.cornerRadiusDp.dp)
    val shadowBaseDp = (config.cardDropShadowPercent / 100f * 14f).coerceIn(0f, 22f)
    val unfocusedFilter = remember(config.unfocusedMonochromeFade, isFocused) {
        if (config.unfocusedMonochromeFade && !isFocused) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.12f) })
        } else null
    }
    val discCount = remember(game.discUrisJson) { MultiDiscGrouper.decodeDiscs(game.discUrisJson).size }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationY = tiltDeg
                cameraDistance = 14f * density
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("game_tile_${game.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .then(
                    if (isFocused && config.showAmbientTileGlow) {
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
                    elevation = if (isFocused) shadowBaseDp.dp else (shadowBaseDp * 0.3f).dp,
                    shape = shape,
                    ambientColor = tileAccent.copy(alpha = 0.32f),
                    spotColor = tileAccent.copy(alpha = 0.56f)
                )
                .clip(shape)
                .background(tileFinishBrush(config.cardFinish, tileAccent, style.secondaryAccent, LocalConsoleTheme.current))
                .focusBorderOverlay(
                    isFocused = isFocused,
                    borderStyle = config.focusBorderStyle,
                    thicknessDp = config.borderThicknessDp,
                    cornerRadiusDp = config.cornerRadiusDp,
                    accent = tileAccent,
                    secondaryAccent = style.secondaryAccent,
                    lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
                    sweepPhaseProvider = sweepPhaseProvider
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!artUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(artUrl).crossfade(true).build(),
                    contentDescription = game.displayTitle,
                    contentScale = if (config.boxArtFitMode == BoxArtFitMode.FILL_CROP) ContentScale.Crop else ContentScale.Fit,
                    colorFilter = unfocusedFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                MissingArtPlaceholder(
                    game = game,
                    accent = tileAccent,
                    fallbackStyle = config.missingArtFallback
                )
            }

            // Optional Clear Logo overlay on tile
            if (config.showClearLogoOverlayOnTiles && !game.clearLogoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(game.clearLogoUrl).crossfade(true).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.84f)
                        .height(34.dp)
                        .padding(bottom = 6.dp)
                )
            }

            // Unfocused dimming scrim
            if (!isFocused && config.unfocusedDimPercent > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (config.unfocusedDimPercent / 100f * 0.72f).coerceIn(0f, 0.72f)))
                )
            }

            // Status / Rating / RA / Multi-Disc Badges
            if (shouldShowBadge(config.badgeVisibilityMode, isFocused)) {
                Row(
                    modifier = Modifier
                        .align(cornerAlignment(config.badgeCornerPlacement))
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (config.showStatusBadges && game.isFavorite) {
                        MiniBadgePill(text = "★", accent = Color(0xFFFFC107))
                    }
                    if (config.showStatusBadges && isCloudRomm) {
                        MiniBadgePill(text = "CLOUD", accent = Color(0xFF38BDF8))
                    }
                    if (config.showRatingYearPill && game.rating != null) {
                        MiniBadgePill(text = "%.1f".format(game.rating), accent = tileAccent)
                    } else if (config.showRatingYearPill && game.releaseYear != null) {
                        MiniBadgePill(text = game.releaseYear.toString(), accent = tileAccent)
                    }
                    if (config.showMultiDiscBadge && discCount > 1) {
                        MiniBadgePill(text = "${discCount}D", accent = Color(0xFFA78BFA))
                    }
                    if (config.showRaProgressBadge && !raProgressLabel.isNullOrBlank()) {
                        MiniBadgePill(text = raProgressLabel, accent = Color(0xFFF59E0B))
                    }
                }
            }

            if (config.titleDisplayMode == TitleDisplayMode.OVERLAY_GRADIENT) {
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
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val style = remember(game.consoleId) { ConsolePlatformPalette.forConsoleId(game.consoleId) }
    val rowAccent = if (config.accentColorSource == AccentColorSource.PLATFORM_AUTO) style.primaryAccent else accentOverride
    val rowHeight = config.listRowDensity.rowHeightDp.dp
    val clampedRadius = config.cornerRadiusDp.coerceAtMost(20f)
    val shape = RoundedCornerShape(clampedRadius.dp)
    val artUrl = remember(game, config.tileArtSource) { resolveGameTileArtUrl(game, config.tileArtSource) }
    val discCount = remember(game.discUrisJson) { MultiDiscGrouper.decodeDiscs(game.discUrisJson).size }

    val theme = LocalConsoleTheme.current
    val bgColor = when (config.listRowStyle) {
        ListRowStyle.GLASS_PILLS -> if (isFocused) rowAccent.copy(alpha = 0.24f) else theme.glassSurface.copy(alpha = 0.56f)
        ListRowStyle.MINIMAL_CLEAN -> if (isFocused) rowAccent.copy(alpha = 0.16f) else Color.Transparent
        ListRowStyle.ART_BANNERS -> if (isFocused) rowAccent.copy(alpha = 0.28f) else theme.cardSurface
        ListRowStyle.STRIPED -> if (isFocused) rowAccent.copy(alpha = 0.26f) else if (index % 2 == 0) theme.surface.copy(alpha = 0.42f) else theme.backgroundElevated.copy(alpha = 0.24f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clip(shape)
            .background(bgColor)
            .focusBorderOverlay(
                isFocused = isFocused,
                borderStyle = config.focusBorderStyle,
                thicknessDp = config.borderThicknessDp,
                cornerRadiusDp = clampedRadius,
                accent = rowAccent,
                secondaryAccent = style.secondaryAccent,
                lightSweepEnabled = !reduceMotion && config.animatedBorderLightSweep,
                sweepPhaseProvider = sweepPhaseProvider
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("game_list_row_${game.id}")
    ) {
        // Optional subtle background banner art when ListRowStyle == ART_BANNERS
        if (config.listRowStyle == ListRowStyle.ART_BANNERS && !artUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(artUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (isFocused) 0.34f else 0.16f }
            )
        }

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (config.showListThumbnails) {
                Box(
                    modifier = Modifier
                        .size(width = (rowHeight - 14.dp) * 0.85f, height = rowHeight - 14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(rowAccent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!artUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(artUrl).crossfade(true).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = rowAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                StyledTileTitle(
                    text = game.displayTitle,
                    isFocused = isFocused,
                    config = config,
                    textAlign = TextAlign.Start
                )
                val metaBits = buildList {
                    if (config.showRatingYearPill && game.releaseYear != null) add(game.releaseYear.toString())
                    game.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
                    if (config.showPlaytimeAndRaStats && game.playTimeMinutes > 0) add(formatPlayTimeShort(game.playTimeMinutes))
                }
                if (metaBits.isNotEmpty()) {
                    Text(
                        text = metaBits.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (config.showEmulatorPill && !activeEmulatorLabel.isNullOrBlank()) {
                    MiniBadgePill(text = activeEmulatorLabel, accent = rowAccent)
                }
                if (config.showMultiDiscBadge && discCount > 1) {
                    MiniBadgePill(text = "${discCount} Discs", accent = Color(0xFFA78BFA))
                }
                if (config.showRaProgressBadge && !raProgressLabel.isNullOrBlank()) {
                    MiniBadgePill(text = raProgressLabel, accent = Color(0xFFF59E0B))
                }
                if (config.showStatusBadges && game.playStatusEnum != GamePlayStatus.NONE) {
                    MiniBadgePill(text = game.playStatusEnum.badgeText.orEmpty(), accent = rowAccent)
                }
                if (config.showStatusBadges && isCloudRomm) {
                    Icon(Icons.Rounded.CloudQueue, contentDescription = "Cloud ROM", tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                }
                if (config.showStatusBadges && game.isFavorite) {
                    Icon(Icons.Rounded.Favorite, contentDescription = "Favorite", tint = Color(0xFFFF6B8B), modifier = Modifier.size(16.dp))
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
    modifier: Modifier = Modifier
) {
    // Optional idle art cycling between Box Art -> Screenshot -> Hero Art
    var showSecondaryShot by remember(game.id) { mutableStateOf(false) }
    LaunchedEffect(game.id, config.idleScreenshotCycle, reduceMotion) {
        showSecondaryShot = false
        if (!reduceMotion && config.idleScreenshotCycle && !game.screenshotUrl.isNullOrBlank() && !game.boxArtUrl.isNullOrBlank()) {
            while (true) {
                delay(5000L)
                showSecondaryShot = !showSecondaryShot
            }
        }
    }

    val displayedArtUrl = if (showSecondaryShot && !game.screenshotUrl.isNullOrBlank()) {
        game.screenshotUrl
    } else {
        game.boxArtUrl ?: game.screenshotUrl ?: game.heroArtUrl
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
                    AnimatedContent(
                        targetState = displayedArtUrl,
                        transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
                        label = "meta_art_swap",
                        modifier = Modifier.fillMaxSize()
                    ) { url ->
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
                            contentDescription = game.displayTitle,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                } else {
                    MissingArtPlaceholder(game = game, accent = accent, fallbackStyle = config.missingArtFallback)
                }
            }

            // Bottom Metadata Column
            Column(
                modifier = Modifier.fillMaxWidth().weight(infoRatio),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (config.metadataHeaderStyle == MetadataHeaderStyle.CLEAR_LOGO && !game.clearLogoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(game.clearLogoUrl).crossfade(true).build(),
                        contentDescription = game.displayTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    )
                } else {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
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
                    Text(
                        text = game.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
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
                    color = Color.White,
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
                            color = Color.White.copy(alpha = 0.70f),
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
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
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
                color = Color.White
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
        shape = RoundedCornerShape(999.dp),
        color = LocalConsoleTheme.current.cardSurfaceStrong,
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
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
