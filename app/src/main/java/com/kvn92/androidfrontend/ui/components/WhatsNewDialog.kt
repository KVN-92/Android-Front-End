package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.system.ChangelogCategory
import com.kvn92.androidfrontend.core.system.ChangelogEntry
import com.kvn92.androidfrontend.core.system.ChangelogParser
import com.kvn92.androidfrontend.core.system.ChangelogScreenshot
import com.kvn92.androidfrontend.core.system.ReleaseSummaryDigest
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.WhatsNewTab
import kotlinx.coroutines.flow.SharedFlow

private const val GITHUB_RAW_BASE_URL = "https://raw.githubusercontent.com/KVN-92/Android-Front-End/main/"

private data class VersionChip(
    val label: String,
    val index: Int
)

private sealed interface WhatsNewListItem {
    val stableKey: String

    data class SectionHeader(
        val category: ChangelogCategory,
        val label: String,
        val count: Int,
        override val stableKey: String
    ) : WhatsNewListItem

    data class EntryRow(
        val focusIndex: Int,
        val entry: ChangelogEntry,
        val isFullMode: Boolean,
        override val stableKey: String
    ) : WhatsNewListItem

    data class ExpandFullRow(
        val focusIndex: Int,
        val remainingCount: Int,
        override val stableKey: String = "whats_new_expand_full_footer"
    ) : WhatsNewListItem
}

private val CHANGELOG_GROUP_ORDER = listOf(
    ChangelogCategory.ADDED,
    ChangelogCategory.IMPROVED,
    ChangelogCategory.FIXED,
    ChangelogCategory.REMOVED,
    ChangelogCategory.OTHER
)

private fun categoryGroupLabel(category: ChangelogCategory): String = when (category) {
    ChangelogCategory.ADDED -> "New"
    ChangelogCategory.IMPROVED -> "Improved"
    ChangelogCategory.FIXED -> "Fixed"
    ChangelogCategory.REMOVED -> "Cleaned Up"
    ChangelogCategory.OTHER -> "Highlights"
}

private fun resolveChangelogScreenshotModel(
    path: String,
    bundledFiles: Set<String>
): String {
    if (path.startsWith("http://", ignoreCase = true) ||
        path.startsWith("https://", ignoreCase = true) ||
        path.startsWith("file://", ignoreCase = true)
    ) {
        return path
    }
    val clean = path.trimStart('/')
    val fileName = clean.substringAfterLast('/')
    return if (clean.startsWith("docs/changelog/") && fileName in bundledFiles) {
        "file:///android_asset/$clean"
    } else {
        "$GITHUB_RAW_BASE_URL$clean"
    }
}

/**
 * Full-screen console release notes & post-update overview.
 * Organizes updates into a tight, dead-space-free category-grouped list (New, Improved,
 * Fixed, Cleaned Up) with compact inline `16:9` thumbnails when present, `LT`/`RT`
 * version browsing, `LB`/`RB` Summary vs Full Notes switching, and `A`/`X` lightbox zoom.
 */
@Composable
fun WhatsNewDialog(
    digest: ReleaseSummaryDigest,
    activeTab: WhatsNewTab,
    selectedHistoryIndex: Int,
    onSelectTab: (WhatsNewTab) -> Unit,
    onSelectHistoryIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    lightboxIndex: Int? = null,
    onOpenLightbox: (Int) -> Unit = {},
    onCloseLightbox: () -> Unit = {},
    onStepLightbox: (Int) -> Unit = {},
    scrollEvents: SharedFlow<Int>? = null,
    commandEvents: SharedFlow<ControllerCommand>? = null
) {
    BackHandler(enabled = lightboxIndex != null, onBack = onCloseLightbox)
    BackHandler(enabled = lightboxIndex == null, onBack = onDismiss)

    val context = LocalContext.current
    val bundledFiles = remember(context) {
        runCatching { context.assets.list("docs/changelog")?.toSet().orEmpty() }
            .getOrDefault(emptySet())
    }

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardBg = if (isOled) Color(0xFF080B10) else theme.backgroundElevated.copy(alpha = 0.92f)
    val listState = rememberLazyListState()
    var focusedIndex by remember { mutableIntStateOf(0) }

    val hasAllNewRollupChip = digest.isPostUpdate && digest.includedVersionCount > 1
    val versionChips = remember(digest, hasAllNewRollupChip) {
        buildList {
            if (hasAllNewRollupChip) {
                add(VersionChip(label = "All New (${digest.includedVersionCount})", index = 0))
            }
            val offset = if (hasAllNewRollupChip) 1 else 0
            digest.historySections.forEachIndexed { idx, section ->
                add(VersionChip(label = section.versionTag, index = idx + offset))
            }
        }
    }
    val safeChipIndex = selectedHistoryIndex.coerceIn(0, (versionChips.size - 1).coerceAtLeast(0))

    val viewScreenshots = remember(digest, activeTab, safeChipIndex) {
        ChangelogParser.screenshotsForView(
            digest = digest,
            isFullTab = activeTab == WhatsNewTab.FULL,
            historyChipIndex = safeChipIndex
        )
    }

    val displayedEntries = remember(digest, safeChipIndex, hasAllNewRollupChip) {
        if (safeChipIndex == 0 && hasAllNewRollupChip) {
            digest.allEntries
        } else {
            val sectionIdx = (if (hasAllNewRollupChip) safeChipIndex - 1 else safeChipIndex)
                .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
            digest.historySections.getOrNull(sectionIdx)?.let { ChangelogParser.parseEntries(it) }
                ?: digest.allEntries
        }
    }

    val displayedHighlights = remember(digest, displayedEntries, safeChipIndex, hasAllNewRollupChip) {
        if (safeChipIndex == 0 && (hasAllNewRollupChip || activeTab == WhatsNewTab.SUMMARY)) {
            digest.highlights
        } else {
            ChangelogParser.pickBalancedHighlights(displayedEntries, 6)
        }
    }

    val displayedVersionTag = remember(digest, safeChipIndex, hasAllNewRollupChip) {
        if (safeChipIndex == 0 && hasAllNewRollupChip) {
            digest.currentVersionTag
        } else {
            val sectionIdx = (if (hasAllNewRollupChip) safeChipIndex - 1 else safeChipIndex)
                .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
            digest.historySections.getOrNull(sectionIdx)?.versionTag ?: digest.currentVersionTag
        }
    }

    val addedCount = remember(displayedEntries) { displayedEntries.count { it.category == ChangelogCategory.ADDED } }
    val improvedCount = remember(displayedEntries) { displayedEntries.count { it.category == ChangelogCategory.IMPROVED } }
    val fixedCount = remember(displayedEntries) { displayedEntries.count { it.category == ChangelogCategory.FIXED } }
    val removedCount = remember(displayedEntries) { displayedEntries.count { it.category == ChangelogCategory.REMOVED } }
    val remainingHiddenCount = (displayedEntries.size - displayedHighlights.size).coerceAtLeast(0)

    // Group visible entries cleanly by category (New -> Improved -> Fixed -> Cleaned Up -> Highlights)
    val groupedListItems = remember(activeTab, displayedVersionTag, displayedHighlights, displayedEntries, remainingHiddenCount) {
        val source = if (activeTab == WhatsNewTab.SUMMARY) displayedHighlights else displayedEntries
        val isFullMode = activeTab == WhatsNewTab.FULL
        val byCategory = source.groupBy { it.category }
        val result = mutableListOf<WhatsNewListItem>()
        var nextFocusIdx = 0
        for (category in CHANGELOG_GROUP_ORDER) {
            val groupEntries = byCategory[category].orEmpty()
            if (groupEntries.isEmpty()) continue
            result += WhatsNewListItem.SectionHeader(
                category = category,
                label = categoryGroupLabel(category),
                count = groupEntries.size,
                stableKey = "hdr_${activeTab.name}_${displayedVersionTag}_${category.name}"
            )
            groupEntries.forEachIndexed { localIdx, entry ->
                val fIdx = nextFocusIdx++
                result += WhatsNewListItem.EntryRow(
                    focusIndex = fIdx,
                    entry = entry,
                    isFullMode = isFullMode,
                    stableKey = "row_${activeTab.name}_${displayedVersionTag}_${category.name}_${localIdx}_${entry.headline}"
                )
            }
        }
        if (activeTab == WhatsNewTab.SUMMARY && remainingHiddenCount > 0) {
            result += WhatsNewListItem.ExpandFullRow(
                focusIndex = nextFocusIdx,
                remainingCount = remainingHiddenCount
            )
        }
        result
    }

    val focusableRows = remember(groupedListItems) {
        groupedListItems.filter { it is WhatsNewListItem.EntryRow || it is WhatsNewListItem.ExpandFullRow }
    }
    val totalItems = focusableRows.size

    LaunchedEffect(activeTab, safeChipIndex) {
        focusedIndex = 0
        listState.scrollToItem(0)
    }

    LaunchedEffect(totalItems) {
        val maxIdx = (totalItems - 1).coerceAtLeast(0)
        if (focusedIndex > maxIdx) focusedIndex = maxIdx
    }

    LaunchedEffect(focusedIndex, groupedListItems) {
        if (totalItems > 0) {
            val clamped = focusedIndex.coerceIn(0, totalItems - 1)
            val lazyIdx = groupedListItems.indexOfFirst { item ->
                (item as? WhatsNewListItem.EntryRow)?.focusIndex == clamped ||
                    (item as? WhatsNewListItem.ExpandFullRow)?.focusIndex == clamped
            }
            if (lazyIdx >= 0) {
                // If focused on the first item right below a section header, keep its header in view too
                val scrollTarget = if (lazyIdx > 0 && groupedListItems[lazyIdx - 1] is WhatsNewListItem.SectionHeader && clamped == 0) {
                    0
                } else {
                    lazyIdx
                }
                listState.animateScrollToItem(scrollTarget)
            }
        }
    }

    LaunchedEffect(scrollEvents, totalItems) {
        scrollEvents?.collect { delta ->
            val maxIdx = (totalItems - 1).coerceAtLeast(0)
            focusedIndex = (focusedIndex + delta).coerceIn(0, maxIdx)
        }
    }

    val eyebrowPrefix = if (digest.isPostUpdate && safeChipIndex == 0) "UPDATED" else "CHANGELOG"

    val currentTotal by rememberUpdatedState(totalItems)
    val currentFocusableRows by rememberUpdatedState(focusableRows)
    val currentShots by rememberUpdatedState(viewScreenshots)
    val currentOpenLightbox by rememberUpdatedState(onOpenLightbox)
    val currentSelectTab by rememberUpdatedState(onSelectTab)

    LaunchedEffect(commandEvents) {
        commandEvents?.collect { cmd ->
            val maxIdx = (currentTotal - 1).coerceAtLeast(0)
            when (cmd) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.MOVE_LEFT -> if (currentTotal > 0) {
                    focusedIndex = (focusedIndex - 1).coerceAtLeast(0)
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.MOVE_RIGHT -> if (currentTotal > 0) {
                    focusedIndex = (focusedIndex + 1).coerceAtMost(maxIdx)
                }
                ControllerCommand.CONFIRM,
                ControllerCommand.ACTION_X -> {
                    when (val focusedRow = currentFocusableRows.getOrNull(focusedIndex)) {
                        is WhatsNewListItem.ExpandFullRow -> currentSelectTab(WhatsNewTab.FULL)
                        is WhatsNewListItem.EntryRow -> {
                            val shotPath = focusedRow.entry.screenshot?.path
                            val shotIdx = shotPath?.let { path ->
                                currentShots.indexOfFirst { it.path == path }
                            }?.takeIf { it >= 0 }
                            when {
                                shotIdx != null -> currentOpenLightbox(shotIdx)
                                cmd == ControllerCommand.ACTION_X && currentShots.isNotEmpty() -> currentOpenLightbox(0)
                            }
                        }
                        else -> if (cmd == ControllerCommand.ACTION_X && currentShots.isNotEmpty()) {
                            currentOpenLightbox(0)
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .testTag("whats_new_fullscreen_page")
    ) {
        if (!isOled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.13f), Color.Transparent),
                            center = Offset(140f, 50f),
                            radius = 780f
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tight 1-row top header bar without awkward dead space
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardBg)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                    .height(IntrinsicSize.Min)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(accent)
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArcDsBrandMark(size = 24.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (digest.isPostUpdate && safeChipIndex == 0) {
                                    Icons.Rounded.AutoAwesome
                                } else {
                                    Icons.Rounded.NewReleases
                                },
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = eyebrowPrefix,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = accent,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = if (safeChipIndex == 0 && hasAllNewRollupChip) {
                                "${digest.currentVersionTag} Rollup"
                            } else {
                                displayedVersionTag
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 13.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1
                        )
                    }

                    if (versionChips.size > 1) {
                        CompactVersionStepper(
                            label = versionChips[safeChipIndex].label,
                            currentIndex = safeChipIndex,
                            totalCount = versionChips.size,
                            accent = accent,
                            borderColor = theme.glassBorder,
                            onPrev = { onSelectHistoryIndex((safeChipIndex - 1).coerceAtLeast(0)) },
                            onNext = { onSelectHistoryIndex((safeChipIndex + 1).coerceAtMost(versionChips.lastIndex)) }
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (addedCount > 0) {
                            CompactStatBadge(
                                category = ChangelogCategory.ADDED,
                                text = "+$addedCount",
                                color = categoryAccentColor(ChangelogCategory.ADDED, accent)
                            )
                        }
                        if (improvedCount > 0) {
                            CompactStatBadge(
                                category = ChangelogCategory.IMPROVED,
                                text = "$improvedCount",
                                color = categoryAccentColor(ChangelogCategory.IMPROVED, accent)
                            )
                        }
                        if (fixedCount > 0) {
                            CompactStatBadge(
                                category = ChangelogCategory.FIXED,
                                text = "$fixedCount",
                                color = categoryAccentColor(ChangelogCategory.FIXED, accent)
                            )
                        }
                        if (removedCount > 0) {
                            CompactStatBadge(
                                category = ChangelogCategory.REMOVED,
                                text = "$removedCount",
                                color = categoryAccentColor(ChangelogCategory.REMOVED, accent)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControllerGlyph(button = "LB", tint = accent, scale = 0.8f)
                        WhatsNewTabButton(
                            label = "Summary",
                            selected = activeTab == WhatsNewTab.SUMMARY,
                            accent = accent,
                            glassBorder = theme.glassBorder,
                            onClick = { onSelectTab(WhatsNewTab.SUMMARY) },
                            modifier = Modifier.testTag("whats_new_tab_summary")
                        )
                        WhatsNewTabButton(
                            label = "Full Notes",
                            selected = activeTab == WhatsNewTab.FULL,
                            accent = accent,
                            glassBorder = theme.glassBorder,
                            onClick = { onSelectTab(WhatsNewTab.FULL) },
                            modifier = Modifier.testTag("whats_new_tab_full")
                        )
                        ControllerGlyph(button = "RB", tint = accent, scale = 0.8f)
                    }

                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Control)
                            .background(Color(0xFF0A0F18))
                            .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
                            .consoleClickable(onClick = onDismiss)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("whats_new_got_it_button"),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControllerGlyph(button = "B", scale = 0.78f)
                        Text(
                            text = "Close",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            // Dead-space-free Category-Grouped Vertical List
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 12.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = groupedListItems,
                        key = { it.stableKey }
                    ) { item ->
                        when (item) {
                            is WhatsNewListItem.SectionHeader -> {
                                CategorySectionHeader(
                                    category = item.category,
                                    label = item.label,
                                    count = item.count,
                                    color = categoryAccentColor(item.category, accent)
                                )
                            }
                            is WhatsNewListItem.EntryRow -> {
                                val shotIdx = item.entry.screenshot?.let { shot ->
                                    viewScreenshots.indexOfFirst { it.path == shot.path }
                                }?.takeIf { it >= 0 }
                                ChangelogEntryListCard(
                                    entry = item.entry,
                                    categoryColor = categoryAccentColor(item.entry.category, accent),
                                    accent = accent,
                                    cardBg = cardBg,
                                    borderColor = theme.glassBorder,
                                    focused = item.focusIndex == focusedIndex,
                                    isFullMode = item.isFullMode,
                                    showVersionTag = hasAllNewRollupChip && safeChipIndex == 0,
                                    bundledFiles = bundledFiles,
                                    onClick = {
                                        focusedIndex = item.focusIndex
                                        if (shotIdx != null) onOpenLightbox(shotIdx)
                                    }
                                )
                            }
                            is WhatsNewListItem.ExpandFullRow -> {
                                val isFocused = focusedIndex == item.focusIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (isFocused) accent.copy(alpha = 0.22f) else accent.copy(alpha = 0.09f)
                                        )
                                        .border(
                                            width = if (isFocused) 1.75.dp else 1.dp,
                                            color = if (isFocused) accent else accent.copy(alpha = 0.42f),
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                        .consoleClickable {
                                            focusedIndex = item.focusIndex
                                            onSelectTab(WhatsNewTab.FULL)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("whats_new_expand_full_card"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "+${item.remainingCount} more ${if (item.remainingCount == 1) "detail" else "details"} in Full Notes",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.5.sp
                                        ),
                                        color = Color.White
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isFocused) {
                                            ControllerGlyph(button = "A", scale = 0.78f)
                                            Text(
                                                text = "Full Notes",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = CollectorHudMonoFontFamily,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = accent
                                            )
                                        } else {
                                            ControllerGlyph(button = "RB", tint = accent, scale = 0.76f)
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "Open Full Notes",
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ConsoleLazyColumnScrollbar(
                    state = listState,
                    accentColor = accent,
                    bottomPadding = 4.dp,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            // Ultra-slim legend bar
            val legendItems = buildList {
                add("D-PAD" to "Move")
                add("LB/RB" to "Tab")
                if (versionChips.size > 1) {
                    add("LT/RT" to "Version")
                }
                if (viewScreenshots.isNotEmpty()) {
                    add("A/X" to "Zoom")
                }
                add("B/START" to "Close")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerLegendBar(items = legendItems)
                Text(
                    text = "${if (totalItems == 0) 0 else focusedIndex + 1} / $totalItems",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextSecondary
                )
            }
        }

        // Full-Screen Feature Screenshot Lightbox Overlay
        if (lightboxIndex != null && viewScreenshots.isNotEmpty()) {
            val safeShotIdx = lightboxIndex.coerceIn(0, viewScreenshots.lastIndex)
            val activeShot = viewScreenshots[safeShotIdx]
            ScreenshotLightboxOverlay(
                screenshot = activeShot,
                currentIndex = safeShotIdx,
                totalCount = viewScreenshots.size,
                accent = accent,
                borderColor = theme.glassBorder,
                bundledFiles = bundledFiles,
                onPrev = { onStepLightbox(-1) },
                onNext = { onStepLightbox(1) },
                onClose = onCloseLightbox
            )
        }
    }
}

@Composable
private fun CategorySectionHeader(
    category: ChangelogCategory,
    label: String,
    count: Int,
    color: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 1.dp, start = 2.dp, end = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.85.sp
            ),
            color = color
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(color.copy(alpha = 0.16f))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = color
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(color.copy(alpha = 0.24f))
        )
    }
}

@Composable
private fun ChangelogEntryListCard(
    entry: ChangelogEntry,
    categoryColor: Color,
    accent: Color,
    cardBg: Color,
    borderColor: Color,
    focused: Boolean,
    isFullMode: Boolean,
    showVersionTag: Boolean,
    bundledFiles: Set<String>,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val shot = entry.screenshot
    val formattedDetail = remember(entry.detail, accent) {
        formatChangelogInlineMarkdown(entry.detail, accent)
    }
    val shape = RoundedCornerShape(9.dp)
    val bgBrush = if (focused) {
        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.16f), cardBg))
    } else {
        Brush.horizontalGradient(listOf(cardBg, cardBg))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = if (focused) 1.75.dp else 1.dp,
                color = if (focused) accent else borderColor,
                shape = shape
            )
            .consoleClickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight()
                .background(if (focused) accent else categoryColor.copy(alpha = 0.85f))
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.headline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 12.2.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showVersionTag && !entry.versionTag.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(categoryColor.copy(alpha = 0.14f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = entry.versionTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = LauncherColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                    if (focused && shot != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ControllerGlyph(button = "A", scale = 0.68f)
                            Text(
                                text = "Zoom",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent
                            )
                        }
                    }
                }

                if (isFullMode) {
                    if (formattedDetail.text.isNotBlank() && formattedDetail.text != entry.headline) {
                        Text(
                            text = formattedDetail,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.8.sp,
                                lineHeight = 14.5.sp
                            ),
                            color = LauncherColors.TextSecondary
                        )
                    }
                } else if (entry.summary.isNotBlank() && entry.summary != entry.headline) {
                    Text(
                        text = entry.summary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 10.8.sp,
                            lineHeight = 14.5.sp
                        ),
                        color = LauncherColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (shot != null) {
                val model = remember(shot.path, bundledFiles) {
                    resolveChangelogScreenshotModel(shot.path, bundledFiles)
                }
                val req = remember(model, context) {
                    ImageRequest.Builder(context)
                        .data(model)
                        .size(480, 270)
                        .precision(Precision.INEXACT)
                        .crossfade(true)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .width(114.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF04060A))
                        .border(1.dp, if (focused) accent.copy(alpha = 0.72f) else borderColor, RoundedCornerShape(6.dp))
                        .testTag(if (isFullMode) "whats_new_full_screenshot" else "whats_new_summary_screenshot")
                ) {
                    AsyncImage(
                        model = req,
                        contentDescription = shot.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(16.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xD2070A10))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(3.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Zoom screenshot",
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactVersionStepper(
    label: String,
    currentIndex: Int,
    totalCount: Int,
    accent: Color,
    borderColor: Color,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ControllerGlyph(button = "LT", tint = accent, scale = 0.78f)
        Row(
            modifier = Modifier
                .clip(ConsolePlateShapes.Chip)
                .background(Color(0xFF0A0F18))
                .border(1.dp, borderColor, ConsolePlateShapes.Chip)
                .padding(horizontal = 3.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .consoleClickable(enabled = currentIndex > 0, onClick = onPrev)
                    .padding(1.dp)
                    .testTag("whats_new_version_prev")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Newer version",
                    tint = if (currentIndex > 0) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = "$label (${currentIndex + 1}/$totalCount)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .testTag("whats_new_version_chip_$currentIndex")
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .consoleClickable(enabled = currentIndex < totalCount - 1, onClick = onNext)
                    .padding(1.dp)
                    .testTag("whats_new_version_next")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Older version",
                    tint = if (currentIndex < totalCount - 1) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        ControllerGlyph(button = "RT", tint = accent, scale = 0.78f)
    }
}

@Composable
private fun CompactStatBadge(
    category: ChangelogCategory,
    text: String,
    color: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category.label,
            tint = color,
            modifier = Modifier.size(10.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun WhatsNewTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    glassBorder: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(ConsolePlateShapes.Control)
            .background(if (selected) accent.copy(alpha = 0.24f) else Color(0xFF0A0F18))
            .border(
                width = if (selected) 1.4.dp else 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.90f) else glassBorder,
                shape = ConsolePlateShapes.Control
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = if (selected) Color.White else LauncherColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ScreenshotLightboxOverlay(
    screenshot: ChangelogScreenshot,
    currentIndex: Int,
    totalCount: Int,
    accent: Color,
    borderColor: Color,
    bundledFiles: Set<String>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val model = remember(screenshot.path, bundledFiles) {
        resolveChangelogScreenshotModel(screenshot.path, bundledFiles)
    }
    val req = remember(model, context) {
        ImageRequest.Builder(context)
            .data(model)
            .precision(Precision.INEXACT)
            .crossfade(true)
            .build()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .consoleClickable { /* trap backdrop taps */ }
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("whats_new_lightbox_overlay"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = screenshot.headline ?: screenshot.caption,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!screenshot.headline.isNullOrBlank() && screenshot.caption != screenshot.headline) {
                    Text(
                        text = screenshot.caption,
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
                Box(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Chip)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.55f), ConsolePlateShapes.Chip)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${currentIndex + 1} / $totalCount",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                }
                ConsoleActionPillButton(
                    label = "Close",
                    accentColor = accent,
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("whats_new_lightbox_close_button")
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = req,
                contentDescription = screenshot.caption,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF06090E))
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val legend = buildList {
                if (totalCount > 1) {
                    add("LB/RB" to "Prev / Next")
                }
                add("B" to "Close Preview")
            }
            ControllerLegendBar(items = legend)
            if (totalCount > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Control)
                            .background(Color(0xFF0A0F18))
                            .border(1.dp, borderColor, ConsolePlateShapes.Control)
                            .consoleClickable(onClick = onPrev)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Prev", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Control)
                            .background(Color(0xFF0A0F18))
                            .border(1.dp, borderColor, ConsolePlateShapes.Control)
                            .consoleClickable(onClick = onNext)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Next", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

private fun categoryAccentColor(category: ChangelogCategory, accent: Color): Color = when (category) {
    ChangelogCategory.ADDED -> LauncherColors.StatusGreen
    ChangelogCategory.IMPROVED -> accent
    ChangelogCategory.FIXED -> LauncherColors.AccentAmber
    ChangelogCategory.REMOVED -> LauncherColors.StatusRed
    ChangelogCategory.OTHER -> accent
}

private fun categoryIcon(category: ChangelogCategory): ImageVector = when (category) {
    ChangelogCategory.ADDED -> Icons.Rounded.Add
    ChangelogCategory.IMPROVED -> Icons.Rounded.Tune
    ChangelogCategory.FIXED -> Icons.Rounded.Build
    ChangelogCategory.REMOVED -> Icons.Rounded.DeleteSweep
    ChangelogCategory.OTHER -> Icons.Rounded.Star
}

private val INLINE_MARKDOWN_REGEX = Regex("""\*\*([^*]+)\*\*|`([^`]+)`|\*([^*]+)\*""")

private fun formatChangelogInlineMarkdown(text: String, accentColor: Color): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_MARKDOWN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val boldText = match.groups[1]?.value
        val codeText = match.groups[2]?.value
        val italicText = match.groups[3]?.value
        when {
            boldText != null -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White))
                append(boldText)
                pop()
            }
            codeText != null -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                )
                append(codeText)
                pop()
            }
            italicText != null -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = LauncherColors.TextSecondary))
                append(italicText)
                pop()
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}
