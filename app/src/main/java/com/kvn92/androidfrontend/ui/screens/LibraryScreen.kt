package com.kvn92.androidfrontend.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.ui.components.AlphabetFastScrollBar
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ConsoleFolderCard
import com.kvn92.androidfrontend.ui.components.GameBoxArtCard
import com.kvn92.androidfrontend.ui.components.KeepGridItemVisible
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.LibraryUiState

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onConsoleClick: (Int) -> Unit,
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
    modifier: Modifier = Modifier
) {
    val selectedConsole = uiState.selectedConsole
    val activeStyle = when {
        selectedConsole != null -> ConsolePlatformPalette.forConsoleId(selectedConsole.id)
        uiState.isInDetailView -> ConsolePlatformPalette.defaultStyle
        uiState.topSectionRow == 1 -> {
            val focusedConsole = uiState.consoles.getOrNull(uiState.focusedIndex)
            ConsolePlatformPalette.forConsoleId(focusedConsole?.id)
        }
        else -> ConsolePlatformPalette.defaultStyle
    }
    val consoleColumns = uiState.columns.coerceAtLeast(1)
    val collectionsRowState = rememberLazyListState()
    val consolesGridState = rememberLazyGridState()

    val showRightBar = uiState.isInDetailView && uiState.alphabetBar.visible
    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = if (showRightBar) 6.dp else 14.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!uiState.isInDetailView) {
                KeepListItemVisible(
                    state = collectionsRowState,
                    focusedIndex = if (uiState.topSectionRow == 0) uiState.focusedCollectionIndex else -1
                )
                KeepGridItemVisible(
                    state = consolesGridState,
                    focusedIndex = if (uiState.topSectionRow == 1) uiState.focusedIndex else -1,
                    columns = consoleColumns
                )

                // Dedicated Collections Strip (Surprise Me + Smart + Custom) — no page header
                Text(
                    text = "COLLECTIONS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.topSectionRow == 0) activeStyle.primaryAccent else LauncherColors.TextMuted,
                    modifier = Modifier.padding(start = 6.dp)
                )
                LazyRow(
                    state = collectionsRowState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    item(key = "surprise_me_pill") {
                        CollectionStripCard(
                            label = "Surprise Me",
                            countLabel = "Random",
                            accent = LauncherColors.AccentAmber,
                            pinned = false,
                            focused = uiState.topSectionRow == 0 && uiState.focusedCollectionIndex == 0,
                            isSurprise = true,
                            onClick = onSurpriseMeClick
                        )
                    }
                    val smartEntries = SmartCollectionType.entries
                    itemsIndexed(smartEntries) { idx, smart ->
                        val focused = uiState.topSectionRow == 0 && uiState.focusedCollectionIndex == (1 + idx)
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
                        val focused = uiState.topSectionRow == 0 && uiState.focusedCollectionIndex == stripIdx
                        CollectionStripCard(
                            label = col.name,
                            countLabel = "${col.itemKeys.size}",
                            accent = activeStyle.primaryAccent,
                            pinned = col.isPinnedToHome,
                            focused = focused,
                            onClick = { onCustomCollectionClick(idx) }
                        )
                    }
                }

                // Consoles Grid
                Text(
                    text = "CONSOLE DECKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.topSectionRow == 1) activeStyle.primaryAccent else LauncherColors.TextMuted,
                    modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                )
                if (uiState.consoles.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No console folders yet. Drop ROMs into /ConsoleFrontEnd/ROMs, pick a custom folder, or sync RomM in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        state = consolesGridState,
                        columns = GridCells.Fixed(consoleColumns),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(uiState.consoles) { index, console ->
                            ConsoleFolderCard(
                                console = console,
                                focused = uiState.topSectionRow == 1 && index == uiState.focusedIndex,
                                onClick = { onConsoleClick(index) }
                            )
                        }
                    }
                }
            } else {
                // Headerless 4x3 paged Games / Collection detail grid (mirrors AppsScreen paging)
                val totalGames = uiState.gamesInConsole.size
                val totalItems = totalGames + uiState.collectionApps.size
                val columns = GamesGridLayoutMath.COLUMNS
                val rows = GamesGridLayoutMath.VISIBLE_ROWS
                val itemsPerPage = GamesGridLayoutMath.ITEMS_PER_PAGE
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
                        skipPageAnimation = uiState.alphabetBar.isFocused || (lastPageChangeMs > 0L && now - lastPageChangeMs < 220L)
                        lastPageChangeMs = now
                        displayPage = focusedPage
                    }
                }

                if (uiState.isBatchMode && uiState.selectedBatchGameIds.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LauncherColors.StatusGreen.copy(alpha = 0.12f))
                            .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                    tint = activeStyle.primaryAccent,
                                    onClick = { onBatchAddToCollection(firstCol.id) }
                                )
                            }
                        }
                    }
                }

                when {
                    totalItems == 0 -> {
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
                    }
                    else -> {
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
                                                    skipPageAnimation = false
                                                    lastPageChangeMs = SystemClock.uptimeMillis()
                                                    displayPage += 1
                                                } else if (dragAccum > 42f && displayPage > 0) {
                                                    skipPageAnimation = false
                                                    lastPageChangeMs = SystemClock.uptimeMillis()
                                                    displayPage -= 1
                                                }
                                            }
                                        )
                                    }
                            ) {
                                val spacingDp = 8f
                                val innerPaddingDp = 6f
                                val metrics = GamesGridLayoutMath.computeMetrics(
                                    viewportHeightDp = maxHeight.value,
                                    spacingDp = spacingDp,
                                    innerPaddingDp = innerPaddingDp
                                )

                                AnimatedContent(
                                    targetState = displayPage,
                                    transitionSpec = {
                                        if (skipPageAnimation || uiState.alphabetBar.isFocused) {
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
                                                    val localIndex = row * columns + col
                                                    val globalIndex = startIndex + localIndex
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
                                    accentColor = activeStyle.primaryAccent,
                                    onSelectBucket = onSelectAlphabetBucket,
                                    modifier = Modifier.fillMaxHeight()
                                )
                            }
                        }

                        if (totalPages > 1) {
                            val maxDots = 9
                            val dotRange = if (totalPages <= maxDots) {
                                0 until totalPages
                            } else {
                                val half = maxDots / 2
                                val start = (displayPage - half).coerceIn(0, totalPages - maxDots)
                                start until (start + maxDots)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (p in dotRange) {
                                    val selected = p == displayPage
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 7.dp else 5.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) activeStyle.primaryAccent else LauncherColors.TextMuted.copy(alpha = 0.45f))
                                            .clickable {
                                                skipPageAnimation = false
                                                lastPageChangeMs = SystemClock.uptimeMillis()
                                                displayPage = p
                                            }
                                    )
                                }
                                Text(
                                    text = "${displayPage + 1} / $totalPages",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextSecondary,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }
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
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) accent.copy(alpha = 0.24f) else LauncherColors.GlassSurface)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accent else LauncherColors.GlassBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when {
                isSurprise -> Icons.Rounded.AutoAwesome
                pinned -> Icons.Rounded.PushPin
                else -> Icons.Rounded.CollectionsBookmark
            },
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (focused) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
            maxLines = 1
        )
        Text(
            text = countLabel,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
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
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (highlighted) tint.copy(alpha = 0.22f) else LauncherColors.SurfaceVariant.copy(alpha = 0.85f))
            .border(1.dp, if (highlighted) tint else LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.invoke()
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}
