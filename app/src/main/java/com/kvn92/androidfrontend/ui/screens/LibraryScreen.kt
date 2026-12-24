package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ConsoleFolderCard
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.ControllerLegendBar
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
    onSmartCollectionClick: (SmartCollectionType) -> Unit,
    onCustomCollectionClick: (Int) -> Unit,
    onCreateCollectionClick: () -> Unit,
    onToggleCollectionPin: (String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onGameClick: (Int) -> Unit,
    onCollectionAppClick: (Int) -> Unit,
    onBackToConsoles: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onToggleBatchMode: () -> Unit,
    onBatchHide: (Boolean) -> Unit,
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
    val columns = uiState.columns.coerceAtLeast(1)
    val collectionsRowState = rememberLazyListState()
    val consolesGridState = rememberLazyGridState()
    val detailGridState = rememberLazyGridState()

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                    columns = columns
                )

                val focusedConsole = uiState.consoles.getOrNull(uiState.focusedIndex)
                val statusLabel = when {
                    uiState.hasScannedLibrary -> "${uiState.consoles.size} SYSTEMS"
                    uiState.romRootFolderUri != null -> "SAF READY"
                    else -> "PREVIEW SLOTS"
                }

                // Spotlight header with Search & New Collection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    LauncherColors.GlassSurfaceStrong,
                                    activeStyle.primaryAccent.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Console Library", style = MaterialTheme.typography.titleLarge)
                            HeaderPill(text = statusLabel, tint = activeStyle.primaryAccent)
                        }
                        if (uiState.topSectionRow == 1 && focusedConsole != null) {
                            Text(
                                text = "${focusedConsole.name} • ${focusedConsole.manufacturer} • ${activeStyle.eraLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Smart & custom playlists across ROMs and Android games",
                                style = MaterialTheme.typography.bodySmall,
                                color = LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ActionChipButton(
                            icon = { Icon(Icons.Rounded.Search, null, tint = activeStyle.primaryAccent, modifier = Modifier.size(14.dp)) },
                            label = "L3 Search",
                            tint = activeStyle.primaryAccent,
                            onClick = onOpenSearch
                        )
                        ActionChipButton(
                            icon = { Icon(Icons.Rounded.Add, null, tint = LauncherColors.FocusCyan, modifier = Modifier.size(14.dp)) },
                            label = "Collection",
                            tint = LauncherColors.FocusCyan,
                            onClick = onCreateCollectionClick
                        )
                    }
                }

                // Dedicated Collections Strip (Smart + Custom)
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
                    val smartEntries = SmartCollectionType.entries
                    itemsIndexed(smartEntries) { idx, smart ->
                        val focused = uiState.topSectionRow == 0 && uiState.focusedCollectionIndex == idx
                        val count = uiState.smartCollectionCounts[smart] ?: 0
                        CollectionStripCard(
                            label = smart.label,
                            countLabel = "$count",
                            accent = if (smart == SmartCollectionType.ALL_FAVORITES) LauncherColors.AccentAmber else LauncherColors.FocusCyan,
                            pinned = false,
                            focused = focused,
                            onClick = { onSmartCollectionClick(smart) }
                        )
                    }
                    itemsIndexed(uiState.collections) { idx, col ->
                        val stripIdx = smartEntries.size + idx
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
                            text = "No console folders yet. Select a ROM folder or sync RomM in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LauncherColors.TextMuted
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        state = consolesGridState,
                        columns = GridCells.Fixed(columns),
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
                // Detail View Header (Console / Smart Collection / Custom Collection)
                val headerTitle = selectedConsole?.name
                    ?: uiState.selectedSmartCollection?.label
                    ?: uiState.selectedCustomCollection?.name
                    ?: "Collection"
                val headerTag = selectedConsole?.shortName
                    ?: if (uiState.selectedSmartCollection != null) "SMART" else "LIST"
                val totalItems = uiState.gamesInConsole.size + uiState.collectionApps.size

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    activeStyle.primaryAccent.copy(alpha = 0.22f),
                                    LauncherColors.GlassSurfaceStrong
                                )
                            )
                        )
                        .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(LauncherColors.SurfaceVariant.copy(alpha = 0.85f))
                                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                                .clickable(onClick = onBackToConsoles)
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = activeStyle.primaryAccent, modifier = Modifier.size(14.dp))
                            ControllerGlyph(button = "B", actionLabel = "Back", tint = activeStyle.primaryAccent)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(headerTag, style = MaterialTheme.typography.labelLarge, color = activeStyle.primaryAccent)
                                Text(headerTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = "$totalItems items${if (uiState.filterOption != LibraryFilterOption.ALL) " • ${uiState.filterOption.label}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextSecondary
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        uiState.selectedCustomCollection?.let { col ->
                            ActionChipButton(
                                label = if (col.isPinnedToHome) "Pinned" else "Pin Home",
                                tint = if (col.isPinnedToHome) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                                onClick = { onToggleCollectionPin(col.id) }
                            )
                            ActionChipButton(
                                label = "Delete",
                                tint = LauncherColors.StatusRed,
                                onClick = { onDeleteCollection(col.id) }
                            )
                        }
                        ControllerLegendBar(
                            items = listOf(
                                "A" to if (uiState.isBatchMode) "Select" else "Play",
                                "Y" to "Fav",
                                "X" to "Options"
                            )
                        )
                    }
                }

                // Sort / Filter / Batch Controls Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ActionChipButton(
                            label = "LB / L2 Sort: ${uiState.sortOption.label}",
                            tint = activeStyle.primaryAccent,
                            onClick = onCycleSort
                        )
                        if (uiState.selectedSmartCollection == null) {
                            ActionChipButton(
                                label = "RB / R2 Filter: ${uiState.filterOption.label}",
                                tint = if (uiState.filterOption == LibraryFilterOption.HIDDEN) LauncherColors.AccentAmber else LauncherColors.FocusCyan,
                                onClick = onCycleFilter
                            )
                        }
                        ActionChipButton(
                            label = "L3 Search",
                            tint = LauncherColors.TextSecondary,
                            onClick = onOpenSearch
                        )
                    }
                    ActionChipButton(
                        label = if (uiState.isBatchMode) "R3 Done (${uiState.selectedBatchGameIds.size})" else "R3 Batch",
                        tint = if (uiState.isBatchMode) LauncherColors.StatusGreen else LauncherColors.TextSecondary,
                        highlighted = uiState.isBatchMode,
                        onClick = onToggleBatchMode
                    )
                }

                if (uiState.isBatchMode && uiState.selectedBatchGameIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LauncherColors.StatusGreen.copy(alpha = 0.12f))
                            .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.selectedBatchGameIds.size} selected:",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.StatusGreen
                        )
                        ActionChipButton(label = "Scrape Art", tint = LauncherColors.FocusCyan, onClick = onBatchScrapeArt)
                        ActionChipButton(
                            label = if (uiState.filterOption == LibraryFilterOption.HIDDEN) "Unhide" else "Hide",
                            tint = LauncherColors.AccentAmber,
                            onClick = { onBatchHide(uiState.filterOption != LibraryFilterOption.HIDDEN) }
                        )
                        uiState.collections.firstOrNull()?.let { firstCol ->
                            ActionChipButton(
                                label = "+ ${firstCol.name}",
                                tint = activeStyle.primaryAccent,
                                onClick = { onBatchAddToCollection(firstCol.id) }
                            )
                        }
                    }
                }

                KeepGridItemVisible(
                    state = detailGridState,
                    focusedIndex = uiState.focusedIndex,
                    columns = columns
                )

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
                    LazyVerticalGrid(
                        state = detailGridState,
                        columns = GridCells.Fixed(columns),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(uiState.gamesInConsole) { index, game ->
                            val discCount = MultiDiscGrouper.decodeDiscs(game.discUrisJson).size.coerceAtLeast(1)
                            GameBoxArtCard(
                                game = game,
                                focused = index == uiState.focusedIndex,
                                onClick = { onGameClick(index) },
                                discCount = discCount,
                                isBatchSelected = game.id in uiState.selectedBatchGameIds,
                                showBatchCheckbox = uiState.isBatchMode,
                                artHeight = uiState.layoutDensity.cardArtHeightDp.dp
                            )
                        }
                        itemsIndexed(uiState.collectionApps) { appIndex, app ->
                            val gridIdx = uiState.gamesInConsole.size + appIndex
                            AppShortcutCard(
                                appInfo = app,
                                focused = gridIdx == uiState.focusedIndex,
                                onClick = { onCollectionAppClick(appIndex) }
                            )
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
            imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Rounded.CollectionsBookmark,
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
private fun HeaderPill(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.18f))
            .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = tint)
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
