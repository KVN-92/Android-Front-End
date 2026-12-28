package com.kvn92.androidfrontend.ui.components

import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

/**
 * Outcome of tapping a row in the Single Screen 42/58 split game list.
 */
enum class SplitRowTapOutcome {
    PREVIEW,
    ACTIVATE,
    TOGGLE_BATCH
}

/**
 * Pure-Kotlin navigation, tap, and progress rules for Single Screen 1-column game lists.
 * Kept free of Android/Compose imports for fast JVM unit tests.
 */
object SingleScreenListLogic {
    const val PAGE_JUMP_COUNT: Int = 8
    const val PREVIEW_DEBOUNCE_MS: Long = 120L

    fun stepSingleColumnFocus(
        currentIndex: Int,
        totalCount: Int,
        delta: Int
    ): Int {
        if (totalCount <= 0) return 0
        val clampedCurrent = currentIndex.coerceIn(0, totalCount - 1)
        return (clampedCurrent + delta).coerceIn(0, totalCount - 1)
    }

    fun resolveTouchRowTap(
        selectedIndex: Int,
        tappedIndex: Int,
        isBatchMode: Boolean
    ): SplitRowTapOutcome = when {
        isBatchMode -> SplitRowTapOutcome.TOGGLE_BATCH
        tappedIndex == selectedIndex -> SplitRowTapOutcome.ACTIVATE
        else -> SplitRowTapOutcome.PREVIEW
    }

    fun resolveFirstVisibleHandoffIndex(
        firstVisibleIndex: Int?,
        currentFocusedIndex: Int,
        totalCount: Int
    ): Int {
        if (totalCount <= 0) return 0
        val candidate = firstVisibleIndex ?: currentFocusedIndex
        return candidate.coerceIn(0, totalCount - 1)
    }

    /**
     * Returns an active inline progress bar fraction (0f..1f) for RomM rows that are
     * actively downloading, queued, or paused, or null when no inline progress sweep applies.
     */
    fun computeRommRowProgress(queueItem: DownloadQueueItem?): Float? {
        if (queueItem == null) return null
        return when (queueItem.status) {
            DownloadQueueStatus.DOWNLOADING,
            DownloadQueueStatus.PAUSED -> queueItem.progressFraction.coerceIn(0.03f, 1f)
            DownloadQueueStatus.QUEUED -> 0.04f
            DownloadQueueStatus.COMPLETED,
            DownloadQueueStatus.FAILED,
            DownloadQueueStatus.CANCELLED -> null
        }
    }

    fun formatPlaytimeOrNull(playTimeMinutes: Int): String? {
        if (playTimeMinutes <= 0) return null
        val hours = playTimeMinutes / 60
        val mins = playTimeMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun sanitizeSynopsis(description: String): String? {
        val trimmed = description.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("Hosted on RomM", ignoreCase = true)) return null
        return trimmed
    }

    fun formatRowSubtitle(year: Int?, genre: String?): String? {
        val parts = buildList {
            if (year != null && year > 0) add(year.toString())
            genre?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }

    fun formatRating(rating: Float?): String? {
        val r = rating ?: return null
        if (r <= 0f) return null
        // Ratings may arrive on a 0..100 or 0..10 scale; normalize to a clean 0..10 display.
        val scaled = if (r > 10f) r / 10f else r
        return String.format(Locale.US, "★ %.1f", scaled.coerceIn(0f, 10f))
    }
}

sealed interface SplitListEntry {
    val stableKey: String
    val displayTitle: String

    data class GameEntry(
        val game: GameItem,
        val gameIndex: Int
    ) : SplitListEntry {
        override val stableKey: String = "game:${game.id}"
        override val displayTitle: String = game.displayTitle
    }

    data class AppEntry(
        val app: InstalledAppInfo,
        val appIndex: Int
    ) : SplitListEntry {
        override val stableKey: String = "app:${app.shortcut.packageName}"
        override val displayTitle: String = app.shortcut.label
    }
}

/**
 * Single Screen 42% Box Art & Metadata Left Preview + 58% Smooth Continuous Right List.
 * Shared across Library console folders, Smart/Custom Collections (including mixed Android apps),
 * and RomM server folders in both Touch-Only and Controller/Touch Hybrid modes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SingleScreenSplitGameList(
    games: List<GameItem>,
    collectionApps: List<InstalledAppInfo> = emptyList(),
    focusedIndex: Int,
    accentColor: Color,
    isTouchOnlyMode: Boolean,
    isRommMode: Boolean = false,
    isBatchMode: Boolean = false,
    selectedBatchGameIds: Set<String> = emptySet(),
    runningGameIds: Set<String> = emptySet(),
    raTrackedGameIds: Set<String> = emptySet(),
    rommInstalledIds: Set<String> = emptySet(),
    rommQueueByGameId: Map<String, DownloadQueueItem> = emptyMap(),
    alphabetBar: AlphabetBarState = AlphabetBarState(),
    onSelectIndex: (Int) -> Unit,
    onActivateIndex: (Int) -> Unit,
    onLongPressIndex: (Int) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onTouchScrollVisibleIndexChanged: (Int) -> Unit = {},
    onListScrollActivity: () -> Unit = {},
    onLeftPaneTap: () -> Unit = {},
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    topContentPaddingDp: Int = 6,
    bottomContentPaddingDp: Int = 20,
    modifier: Modifier = Modifier
) {
    val entries = remember(games, collectionApps) {
        buildList(games.size + collectionApps.size) {
            games.forEachIndexed { idx, g -> add(SplitListEntry.GameEntry(g, idx)) }
            collectionApps.forEachIndexed { idx, a -> add(SplitListEntry.AppEntry(a, idx)) }
        }
    }
    if (entries.isEmpty()) return

    val clampedFocusedIndex = focusedIndex.coerceIn(0, entries.lastIndex)
    val selectedEntry = entries[clampedFocusedIndex]

    // Fast 120ms debounced preview update so rapid scrolling or D-pad flicking stays smooth.
    val reduceMotion = LocalReduceMotion.current
    var debouncedPreviewEntry by remember { mutableStateOf(selectedEntry) }
    LaunchedEffect(selectedEntry.stableKey, selectedEntry) {
        if (debouncedPreviewEntry.stableKey == selectedEntry.stableKey) {
            debouncedPreviewEntry = selectedEntry
        } else {
            if (!reduceMotion) {
                delay(SingleScreenListLogic.PREVIEW_DEBOUNCE_MS)
            }
            debouncedPreviewEntry = selectedEntry
        }
    }

    val listState = rememberLazyListState()
    var isUserDraggingList by remember { mutableStateOf(false) }
    var lastProgrammaticIndex by remember { mutableIntStateOf(-1) }

    // Detect real touch drags on the list (distinct from programmatic D-pad scrolls).
    LaunchedEffect(listState.interactionSource) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDraggingList = true
                    onListScrollActivity()
                }
                is DragInteraction.Stop,
                is DragInteraction.Cancel -> {
                    isUserDraggingList = false
                }
            }
        }
    }

    // Track first visible row during touch scroll for Hybrid D-pad handoff & cover prioritization.
    LaunchedEffect(listState, entries) {
        snapshotFlow {
            val info = listState.layoutInfo
            val firstIdx = info.visibleItemsInfo.firstOrNull()?.index ?: listState.firstVisibleItemIndex
            val lastIdx = info.visibleItemsInfo.lastOrNull()?.index ?: firstIdx
            Triple(firstIdx, lastIdx, listState.isScrollInProgress)
        }
            .distinctUntilChanged()
            .collect { (firstIdx, lastIdx, scrolling) ->
                if (scrolling && isUserDraggingList) {
                    onListScrollActivity()
                    onTouchScrollVisibleIndexChanged(firstIdx.coerceIn(0, entries.lastIndex))
                }
                if (entries.isNotEmpty()) {
                    val safeFirst = firstIdx.coerceIn(0, entries.lastIndex)
                    val safeLast = (lastIdx + 4).coerceAtMost(entries.lastIndex)
                    val urls = buildList {
                        for (i in safeFirst..safeLast) {
                            val e = entries[i] as? SplitListEntry.GameEntry ?: continue
                            e.game.boxArtUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                            e.game.clearLogoUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                    if (urls.isNotEmpty()) {
                        onPrioritizeVisibleCovers(urls)
                    }
                }
            }
    }

    // Smoothly keep the focused row visible when focus moves via D-pad or A-Z jump (never fight finger drag).
    LaunchedEffect(clampedFocusedIndex, entries.size) {
        if (isUserDraggingList) return@LaunchedEffect
        val visible = listState.layoutInfo.visibleItemsInfo
        val itemInfo = visible.firstOrNull { it.index == clampedFocusedIndex }
        val viewportStart = listState.layoutInfo.viewportStartOffset
        val viewportEnd = listState.layoutInfo.viewportEndOffset
        val marginPx = 40
        val alreadyComfortablyVisible = itemInfo != null &&
            itemInfo.offset >= viewportStart + marginPx &&
            (itemInfo.offset + itemInfo.size) <= viewportEnd - marginPx
        if (!alreadyComfortablyVisible) {
            val jumpDistance = if (lastProgrammaticIndex >= 0) {
                kotlin.math.abs(clampedFocusedIndex - lastProgrammaticIndex)
            } else {
                Int.MAX_VALUE
            }
            val targetOffset = ((viewportEnd - viewportStart) / 3).coerceAtLeast(0)
            if (reduceMotion || jumpDistance > 14 || lastProgrammaticIndex < 0) {
                listState.scrollToItem(clampedFocusedIndex, -targetOffset.coerceAtMost(120))
            } else {
                listState.animateScrollToItem(clampedFocusedIndex, -targetOffset.coerceAtMost(120))
            }
        }
        lastProgrammaticIndex = clampedFocusedIndex
    }

    // Auto-hiding A-Z rail visibility: wakes on LT/RT, bar focus, or touching/dragging the right edge.
    var railTouchActive by remember { mutableStateOf(false) }
    var railRecentlyWoken by remember { mutableStateOf(false) }
    LaunchedEffect(alphabetBar.isFocused, alphabetBar.jumpPulseToken, railTouchActive) {
        if (alphabetBar.isFocused || railTouchActive || alphabetBar.jumpPulseToken > 0) {
            railRecentlyWoken = true
            if (!alphabetBar.isFocused && !railTouchActive) {
                delay(1800L)
                railRecentlyWoken = false
            }
        } else {
            delay(1400L)
            railRecentlyWoken = false
        }
    }
    val railAlpha by animateFloatAsState(
        targetValue = when {
            alphabetBar.isFocused || railTouchActive || railRecentlyWoken -> 1f
            else -> 0.24f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 180),
        label = "splitListAlphabetRailAlpha"
    )

    Row(
        modifier = modifier
            .fillMaxSize()
            .testTag("single_screen_split_game_list"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // LEFT 42% PANE: Pure display-only borderless box art & metadata floating over backdrop.
        Box(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onLeftPaneTap() })
                }
                .padding(
                    start = 10.dp,
                    end = 4.dp,
                    top = topContentPaddingDp.dp,
                    bottom = bottomContentPaddingDp.dp
                )
                .testTag("split_left_preview_pane")
        ) {
            AnimatedContent(
                targetState = debouncedPreviewEntry,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                    }
                },
                contentKey = { it.stableKey },
                modifier = Modifier.fillMaxSize(),
                label = "splitLeftPreviewCrossfade"
            ) { entry ->
                when (entry) {
                    is SplitListEntry.GameEntry -> {
                        GameLeftPreviewPane(
                            game = entry.game,
                            accentColor = accentColor,
                            isRaTracked = entry.game.id in raTrackedGameIds
                        )
                    }
                    is SplitListEntry.AppEntry -> {
                        AppLeftPreviewPane(
                            app = entry.app,
                            accentColor = accentColor
                        )
                    }
                }
            }
        }

        // RIGHT 58% PANE: Smooth continuous vertical list + auto-hiding scrubbable A-Z rail.
        Box(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
                .testTag("split_right_list_pane")
        ) {
            val endRailPadding = if (alphabetBar.visible) 30.dp else 6.dp
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = topContentPaddingDp.dp,
                    bottom = bottomContentPaddingDp.dp + 12.dp,
                    start = 2.dp,
                    end = endRailPadding
                ),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("split_game_lazy_column")
            ) {
                itemsIndexed(
                    items = entries,
                    key = { _, item -> item.stableKey }
                ) { index, entry ->
                    val isSelected = index == clampedFocusedIndex
                    when (entry) {
                        is SplitListEntry.GameEntry -> {
                            val game = entry.game
                            val isRunning = !isRommMode && game.id in runningGameIds
                            val isBatchSelected = game.id in selectedBatchGameIds
                            val queueItem = if (isRommMode) rommQueueByGameId[game.id] else null
                            val isDownloaded = isRommMode && (
                                game.id in rommInstalledIds ||
                                    queueItem?.status == DownloadQueueStatus.COMPLETED
                                )
                            SplitGameListRow(
                                title = game.displayTitle,
                                subtitle = SingleScreenListLogic.formatRowSubtitle(game.releaseYear, game.genre),
                                isSelected = isSelected,
                                isTouchOnlyMode = isTouchOnlyMode,
                                accentColor = accentColor,
                                isBatchMode = isBatchMode,
                                isBatchChecked = isBatchSelected,
                                isRunning = isRunning,
                                isFavorite = !isRommMode && game.isFavorite,
                                isRommMode = isRommMode,
                                isRommDownloaded = isDownloaded,
                                rommQueueItem = queueItem,
                                onClick = {
                                    when (
                                        SingleScreenListLogic.resolveTouchRowTap(
                                            selectedIndex = clampedFocusedIndex,
                                            tappedIndex = index,
                                            isBatchMode = isBatchMode
                                        )
                                    ) {
                                        SplitRowTapOutcome.TOGGLE_BATCH,
                                        SplitRowTapOutcome.ACTIVATE -> onActivateIndex(index)
                                        SplitRowTapOutcome.PREVIEW -> onSelectIndex(index)
                                    }
                                },
                                onLongClick = { onLongPressIndex(index) },
                                modifier = Modifier.testTag("split_list_row_$index")
                            )
                        }
                        is SplitListEntry.AppEntry -> {
                            val app = entry.app
                            SplitGameListRow(
                                title = app.shortcut.label,
                                subtitle = resolveAndroidAppCategoryLabel(app.androidCategory),
                                isSelected = isSelected,
                                isTouchOnlyMode = isTouchOnlyMode,
                                accentColor = accentColor,
                                isBatchMode = false,
                                isBatchChecked = false,
                                isRunning = false,
                                isFavorite = app.shortcut.isPinnedToHome,
                                isRommMode = false,
                                isRommDownloaded = false,
                                rommQueueItem = null,
                                onClick = {
                                    when (
                                        SingleScreenListLogic.resolveTouchRowTap(
                                            selectedIndex = clampedFocusedIndex,
                                            tappedIndex = index,
                                            isBatchMode = false
                                        )
                                    ) {
                                        SplitRowTapOutcome.ACTIVATE -> onActivateIndex(index)
                                        else -> onSelectIndex(index)
                                    }
                                },
                                onLongClick = { onLongPressIndex(index) },
                                modifier = Modifier.testTag("split_list_row_$index")
                            )
                        }
                    }
                }
            }

            // Auto-hiding scrubbable A-Z fast scroll bar along the right edge
            if (alphabetBar.visible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(
                            top = topContentPaddingDp.dp,
                            bottom = bottomContentPaddingDp.dp,
                            end = 2.dp
                        )
                        .alpha(railAlpha)
                ) {
                    AlphabetFastScrollBar(
                        state = alphabetBar,
                        accentColor = accentColor,
                        onSelectBucket = { bucket ->
                            railTouchActive = true
                            onSelectAlphabetBucket(bucket)
                            railTouchActive = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GameLeftPreviewPane(
    game: GameItem,
    accentColor: Color,
    isRaTracked: Boolean
) {
    val context = LocalContext.current
    val discCount = remember(game.discUrisJson) {
        MultiDiscGrouper.decodeDiscs(game.discUrisJson).size
    }
    val playtimeLabel = remember(game.playTimeMinutes) {
        SingleScreenListLogic.formatPlaytimeOrNull(game.playTimeMinutes)
    }
    val ratingLabel = remember(game.rating) {
        SingleScreenListLogic.formatRating(game.rating)
    }
    val synopsis = remember(game.description) {
        SingleScreenListLogic.sanitizeSynopsis(game.description)
    }
    val studio = remember(game.developer, game.publisher) {
        game.developer?.trim()?.takeIf { it.isNotBlank() }
            ?: game.publisher?.trim()?.takeIf { it.isNotBlank() }
    }
    val metaLine = remember(game.releaseYear, studio, game.genre, ratingLabel, playtimeLabel) {
        buildList {
            game.releaseYear?.takeIf { it > 0 }?.let { add(it.toString()) }
            studio?.let { add(it) }
            game.genre?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
            ratingLabel?.let { add(it) }
            playtimeLabel?.let { add(it) }
        }.joinToString(" • ")
    }

    var boxArtFailed by remember(game.boxArtUrl) { mutableStateOf(false) }
    var clearLogoFailed by remember(game.clearLogoUrl) { mutableStateOf(false) }
    val hasBoxArt = !game.boxArtUrl.isNullOrBlank() && !boxArtFailed
    val hasClearLogo = !game.clearLogoUrl.isNullOrBlank() && !clearLogoFailed

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Shadowed natural-aspect box art floats cleanly and expands when synopsis/playtime are absent.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (hasBoxArt) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(game.boxArtUrl)
                        .crossfade(false)
                        .build(),
                    contentDescription = game.displayTitle,
                    contentScale = ContentScale.Fit,
                    onError = { boxArtFailed = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(10.dp),
                            ambientColor = Color.Black.copy(alpha = 0.72f),
                            spotColor = Color.Black.copy(alpha = 0.80f),
                            clip = false
                        )
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                // Styled console emblem art card with title cleanly centered for unscraped ROMs.
                UnscrapedConsoleArtCard(
                    consoleId = game.consoleId,
                    title = game.displayTitle,
                    accentColor = accentColor,
                    modifier = Modifier
                        .fillMaxHeight(0.88f)
                        .aspectRatio(0.75f, matchHeightConstraintsFirst = true)
                        .widthIn(max = 220.dp)
                )
            }
        }

        // Clear Logo or bold display title beneath the box art
        if (hasClearLogo) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(game.clearLogoUrl)
                    .crossfade(false)
                    .build(),
                contentDescription = game.displayTitle,
                contentScale = ContentScale.Fit,
                onError = { clearLogoFailed = true },
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .heightIn(min = 24.dp, max = 46.dp)
            )
        } else {
            Text(
                text = game.displayTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.2.sp
                ),
                color = LauncherColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Year • Studio • Genre • ★ Rating • Playtime (hidden when 0m)
        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 0.2.sp
                ),
                color = LauncherColors.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Multi-disc indicator & RetroAchievements badge cleanly in the left metadata pane
        if (discCount > 1 || isRaTracked) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (discCount > 1) {
                    MetadataPillBadge(
                        icon = Icons.Rounded.DiscFull,
                        text = "$discCount Discs",
                        tint = accentColor
                    )
                }
                if (isRaTracked) {
                    MetadataPillBadge(
                        icon = Icons.Rounded.EmojiEvents,
                        text = "RA",
                        tint = Color(0xFFFFC857)
                    )
                }
            }
        }

        // Short synopsis (omitted when blank so box art claims the vertical space)
        if (synopsis != null) {
            Text(
                text = synopsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 15.5.sp
                ),
                color = LauncherColors.TextMuted,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun UnscrapedConsoleArtCard(
    consoleId: String,
    title: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Box(
        modifier = modifier
            .shadow(14.dp, RoundedCornerShape(12.dp), clip = false)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        theme.glassSurfaceStrong.copy(alpha = 0.92f),
                        Color(0xFF0A0D14)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = 0.36f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ConsoleHardwareEmblem(
                consoleId = consoleId,
                primaryAccent = accentColor,
                strokeAlpha = 0.88f,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppLeftPreviewPane(
    app: InstalledAppInfo,
    accentColor: Color
) {
    val category = remember(app.androidCategory) {
        resolveAndroidAppCategoryLabel(app.androidCategory)
    }
    val playtimeLabel = remember(app.shortcut.playTimeMinutes) {
        SingleScreenListLogic.formatPlaytimeOrNull(app.shortcut.playTimeMinutes)
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .shadow(14.dp, RoundedCornerShape(24.dp), clip = false)
                .clip(RoundedCornerShape(24.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.shortcut.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = app.shortcut.label,
                    tint = accentColor,
                    modifier = Modifier.size(54.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = app.shortcut.label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold
            ),
            color = LauncherColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        val subLine = listOfNotNull(category, playtimeLabel).joinToString(" • ")
        Text(
            text = subLine,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 11.sp
            ),
            color = LauncherColors.TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetadataPillBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SplitGameListRow(
    title: String,
    subtitle: String?,
    isSelected: Boolean,
    isTouchOnlyMode: Boolean,
    accentColor: Color,
    isBatchMode: Boolean,
    isBatchChecked: Boolean,
    isRunning: Boolean,
    isFavorite: Boolean,
    isRommMode: Boolean,
    isRommDownloaded: Boolean,
    rommQueueItem: DownloadQueueItem?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val rowShape = RoundedCornerShape(10.dp)

    val rowProgress = remember(rommQueueItem) {
        if (isRommMode) SingleScreenListLogic.computeRommRowProgress(rommQueueItem) else null
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rowProgress ?: 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "rommRowProgressSweep"
    )

    // Soft highlight in Touch-Only Mode; crisp console accent focus border in Hybrid Mode.
    val rowBgColor = when {
        isSelected && !isTouchOnlyMode -> accentColor.copy(alpha = 0.22f)
        isSelected -> accentColor.copy(alpha = 0.16f)
        isBatchChecked -> accentColor.copy(alpha = 0.12f)
        else -> theme.glassSurface.copy(alpha = 0.34f)
    }
    val rowBorderColor = when {
        isSelected && !isTouchOnlyMode -> accentColor.copy(alpha = 0.92f)
        isSelected -> accentColor.copy(alpha = 0.42f)
        isBatchChecked -> accentColor.copy(alpha = 0.36f)
        else -> Color.White.copy(alpha = 0.06f)
    }
    val rowBorderWidth = if (isSelected && !isTouchOnlyMode) 1.5.dp else 1.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(rowShape)
            .background(rowBgColor)
            .border(rowBorderWidth, rowBorderColor, rowShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // Soft translucent accent progress sweep behind the row text for active RomM downloads
        if (rowProgress != null) {
            val isPaused = rommQueueItem?.status == DownloadQueueStatus.PAUSED
            val sweepColor = if (isPaused) {
                Color(0xFFFFB74D).copy(alpha = 0.24f)
            } else {
                accentColor.copy(alpha = 0.30f)
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    sweepColor.copy(alpha = sweepColor.alpha * 0.72f),
                                    sweepColor
                                )
                            )
                        )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isBatchMode) {
                Icon(
                    imageVector = if (isBatchChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = if (isBatchChecked) "Selected" else "Not selected",
                    tint = if (isBatchChecked) accentColor else LauncherColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp
                    ),
                    color = if (isSelected) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp
                        ),
                        color = if (isSelected) LauncherColors.TextSecondary else LauncherColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right-side status indicators
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isRunning) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF22C55E).copy(alpha = 0.22f))
                            .border(1.dp, Color(0xFF4ADE80).copy(alpha = 0.72f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "RUNNING",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color(0xFF4ADE80),
                            maxLines = 1
                        )
                    }
                }

                if (isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = Color(0xFFFFC857),
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (isRommMode) {
                    when (rommQueueItem?.status) {
                        DownloadQueueStatus.DOWNLOADING -> {
                            val pct = (rommQueueItem.progressFraction * 100f).toInt().coerceIn(0, 100)
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = accentColor,
                                maxLines = 1
                            )
                        }
                        DownloadQueueStatus.PAUSED -> {
                            val pct = (rommQueueItem.progressFraction * 100f).toInt().coerceIn(0, 100)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PauseCircle,
                                    contentDescription = "Download paused",
                                    tint = Color(0xFFFFB74D),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFFFFB74D),
                                    maxLines = 1
                                )
                            }
                        }
                        DownloadQueueStatus.QUEUED -> {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Queued for download",
                                tint = accentColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        else -> {
                            if (isRommDownloaded) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Downloaded on device",
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(17.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = "Available on RomM server",
                                    tint = LauncherColors.TextMuted.copy(alpha = 0.72f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveAndroidAppCategoryLabel(category: Int): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "Android App"
    return when (category) {
        ApplicationInfo.CATEGORY_GAME -> "Android Game"
        ApplicationInfo.CATEGORY_AUDIO -> "Audio App"
        ApplicationInfo.CATEGORY_VIDEO -> "Video App"
        ApplicationInfo.CATEGORY_IMAGE -> "Photo & Image"
        ApplicationInfo.CATEGORY_SOCIAL -> "Social"
        ApplicationInfo.CATEGORY_NEWS -> "News"
        ApplicationInfo.CATEGORY_MAPS -> "Maps & Navigation"
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
        else -> "Android App"
    }
}

/**
 * Compact auto-hiding detail top bar shown ONLY in Single Screen Touch-Only Mode
 * (completely hidden when a physical controller is connected in Hybrid Mode).
 * Auto-hides after 3.5s idle; revealed by list scroll, top-edge tap, or left-pane tap.
 */
@Composable
fun TouchOnlyDetailTopBarOverlay(
    visible: Boolean,
    title: String,
    subtitleBadge: String?,
    accentColor: Color,
    isBatchMode: Boolean,
    showSearchButton: Boolean,
    showSyncButton: Boolean,
    onBack: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onToggleSelect: () -> Unit,
    onSearchOrSync: () -> Unit,
    onTopEdgeTap: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current

    Box(modifier = modifier.fillMaxWidth()) {
        // Subtle 28.dp top-edge hit strip so users can always tap the top edge to wake the hidden bar.
        if (!visible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onTopEdgeTap() })
                    }
                    .testTag("touch_detail_top_edge_wake")
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(220)) + slideOutVertically(tween(200)) { -it / 2 },
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.glassSurfaceStrong.copy(alpha = 0.90f))
                    .border(1.dp, accentColor.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("touch_only_detail_top_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        onInteraction()
                        onBack()
                    },
                    modifier = Modifier.testTag("touch_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to consoles",
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitleBadge.isNullOrBlank()) {
                        Text(
                            text = subtitleBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onCycleSort()
                    },
                    modifier = Modifier.testTag("touch_detail_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Cycle sort order",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onCycleFilter()
                    },
                    modifier = Modifier.testTag("touch_detail_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = "Cycle filter",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onToggleSelect()
                    },
                    modifier = Modifier.testTag("touch_detail_select_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = if (isBatchMode) "Exit batch select" else "Batch select",
                        tint = if (isBatchMode) accentColor else LauncherColors.TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                if (showSearchButton || showSyncButton) {
                    IconButton(
                        onClick = {
                            onInteraction()
                            onSearchOrSync()
                        },
                        modifier = Modifier.testTag(if (showSearchButton) "touch_detail_search_button" else "touch_detail_sync_button")
                    ) {
                        Icon(
                            imageVector = if (showSearchButton) Icons.Rounded.Search else Icons.Rounded.CloudSync,
                            contentDescription = if (showSearchButton) "Search library" else "Sync RomM server",
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}

