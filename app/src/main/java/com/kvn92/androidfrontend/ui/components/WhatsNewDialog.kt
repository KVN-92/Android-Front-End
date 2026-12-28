package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.roundToInt

private const val GITHUB_RAW_BASE_URL = "https://raw.githubusercontent.com/KVN-92/Android-Front-End/main/"

private data class VersionChip(
    val label: String,
    val index: Int
)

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
 * Full-screen zoomed-out console release notes & post-update overview.
 * Uses a slim 1-row header with `LT`/`RT` version browsing on both tabs, a 3-column
 * [WhatsNewTab.SUMMARY] card grid, a 2-column [WhatsNewTab.FULL] card grid, 2D D-pad
 * focus navigation, inline `16:9` feature illustrations, and `A`/`X` lightbox zoom.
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
    val gridState = rememberLazyGridState()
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

    val summaryItemCount = displayedHighlights.size + if (remainingHiddenCount > 0) 1 else 0
    val totalItems = when (activeTab) {
        WhatsNewTab.SUMMARY -> summaryItemCount
        WhatsNewTab.FULL -> displayedEntries.size
    }

    LaunchedEffect(activeTab, safeChipIndex) {
        focusedIndex = 0
        gridState.scrollToItem(0)
    }

    LaunchedEffect(totalItems) {
        val maxIdx = (totalItems - 1).coerceAtLeast(0)
        if (focusedIndex > maxIdx) focusedIndex = maxIdx
    }

    LaunchedEffect(focusedIndex, totalItems) {
        if (totalItems > 0) {
            gridState.animateScrollToItem(focusedIndex.coerceIn(0, totalItems - 1))
        }
    }

    LaunchedEffect(scrollEvents, totalItems) {
        scrollEvents?.collect { delta ->
            val maxIdx = (totalItems - 1).coerceAtLeast(0)
            val target = (focusedIndex + delta).coerceIn(0, maxIdx)
            focusedIndex = target
        }
    }

    val eyebrowPrefix = if (digest.isPostUpdate && safeChipIndex == 0) "UPDATED" else "CHANGELOG"

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .testTag("whats_new_fullscreen_page")
    ) {
        val summaryCols = when {
            maxWidth >= 600.dp -> 3
            maxWidth >= 420.dp -> 2
            else -> 1
        }
        val fullCols = if (maxWidth >= 560.dp) 2 else 1
        val activeCols = if (activeTab == WhatsNewTab.SUMMARY) summaryCols else fullCols

        val currentCols by rememberUpdatedState(activeCols)
        val currentTotal by rememberUpdatedState(totalItems)
        val currentTab by rememberUpdatedState(activeTab)
        val currentHighlights by rememberUpdatedState(displayedHighlights)
        val currentEntries by rememberUpdatedState(displayedEntries)
        val currentShots by rememberUpdatedState(viewScreenshots)
        val currentHiddenCount by rememberUpdatedState(remainingHiddenCount)
        val currentOpenLightbox by rememberUpdatedState(onOpenLightbox)
        val currentSelectTab by rememberUpdatedState(onSelectTab)

        LaunchedEffect(commandEvents) {
            commandEvents?.collect { cmd ->
                val maxIdx = (currentTotal - 1).coerceAtLeast(0)
                when (cmd) {
                    ControllerCommand.MOVE_LEFT -> if (currentTotal > 0) {
                        focusedIndex = (focusedIndex - 1).coerceAtLeast(0)
                    }
                    ControllerCommand.MOVE_RIGHT -> if (currentTotal > 0) {
                        focusedIndex = (focusedIndex + 1).coerceAtMost(maxIdx)
                    }
                    ControllerCommand.MOVE_UP -> if (currentTotal > 0) {
                        focusedIndex = (focusedIndex - currentCols).coerceAtLeast(0)
                    }
                    ControllerCommand.MOVE_DOWN -> if (currentTotal > 0) {
                        focusedIndex = (focusedIndex + currentCols).coerceAtMost(maxIdx)
                    }
                    ControllerCommand.CONFIRM,
                    ControllerCommand.ACTION_X -> {
                        if (currentTab == WhatsNewTab.SUMMARY &&
                            currentHiddenCount > 0 &&
                            focusedIndex == currentHighlights.size
                        ) {
                            currentSelectTab(WhatsNewTab.FULL)
                        } else {
                            val focusedEntry = when (currentTab) {
                                WhatsNewTab.SUMMARY -> currentHighlights.getOrNull(focusedIndex)
                                WhatsNewTab.FULL -> currentEntries.getOrNull(focusedIndex)
                            }
                            val shotPath = focusedEntry?.screenshot?.path
                            val shotIdx = shotPath?.let { path ->
                                currentShots.indexOfFirst { it.path == path }
                            }?.takeIf { it >= 0 }
                            when {
                                shotIdx != null -> currentOpenLightbox(shotIdx)
                                cmd == ControllerCommand.ACTION_X && currentShots.isNotEmpty() -> currentOpenLightbox(0)
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }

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
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Slim 1-row top header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(cardBg)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(8.dp))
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
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Compact title & eyebrow
                    Column(
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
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

                    // Version stepper on BOTH tabs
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

                    // Compact stat badges
                    Row(
                        modifier = Modifier.weight(1f),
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

                    // LB/RB tab switcher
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

                    // Compact [B] Close trigger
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

            // Zoomed-out Multi-Column Grid Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(activeCols),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 9.dp),
                    contentPadding = PaddingValues(top = 1.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    when (activeTab) {
                        WhatsNewTab.SUMMARY -> {
                            itemsIndexed(
                                items = displayedHighlights,
                                key = { idx, entry -> "sum_${displayedVersionTag}_${idx}_${entry.headline}" }
                            ) { idx, entry ->
                                val shotIdx = entry.screenshot?.let { shot ->
                                    viewScreenshots.indexOfFirst { it.path == shot.path }
                                }?.takeIf { it >= 0 }
                                SummaryGridCard(
                                    entry = entry,
                                    color = categoryAccentColor(entry.category, accent),
                                    accent = accent,
                                    cardBg = cardBg,
                                    borderColor = theme.glassBorder,
                                    focused = idx == focusedIndex,
                                    bundledFiles = bundledFiles,
                                    onClick = {
                                        focusedIndex = idx
                                        if (shotIdx != null) onOpenLightbox(shotIdx)
                                    }
                                )
                            }
                            if (remainingHiddenCount > 0) {
                                item(
                                    key = "whats_new_expand_full_footer",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    val expandIdx = displayedHighlights.size
                                    val isFocused = focusedIndex == expandIdx
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isFocused) accent.copy(alpha = 0.22f) else accent.copy(alpha = 0.09f)
                                            )
                                            .border(
                                                width = if (isFocused) 1.75.dp else 1.dp,
                                                color = if (isFocused) accent else accent.copy(alpha = 0.42f),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .consoleClickable {
                                                focusedIndex = expandIdx
                                                onSelectTab(WhatsNewTab.FULL)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                            .testTag("whats_new_expand_full_card"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "+$remainingHiddenCount more ${if (remainingHiddenCount == 1) "detail" else "details"} in Full Notes",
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

                        WhatsNewTab.FULL -> {
                            itemsIndexed(
                                items = displayedEntries,
                                key = { idx, entry -> "full_${displayedVersionTag}_${idx}_${entry.headline}" }
                            ) { idx, entry ->
                                val shotIdx = entry.screenshot?.let { shot ->
                                    viewScreenshots.indexOfFirst { it.path == shot.path }
                                }?.takeIf { it >= 0 }
                                FullNotesGridCard(
                                    entry = entry,
                                    categoryColor = categoryAccentColor(entry.category, accent),
                                    accent = accent,
                                    cardBg = cardBg,
                                    borderColor = theme.glassBorder,
                                    focused = idx == focusedIndex,
                                    showVersionTag = hasAllNewRollupChip && safeChipIndex == 0,
                                    bundledFiles = bundledFiles,
                                    onClick = {
                                        focusedIndex = idx
                                        if (shotIdx != null) onOpenLightbox(shotIdx)
                                    }
                                )
                            }
                        }
                    }
                }

                ConsoleGridScrollbar(
                    state = gridState,
                    accentColor = accent,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp)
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
private fun SummaryGridCard(
    entry: ChangelogEntry,
    color: Color,
    accent: Color,
    cardBg: Color,
    borderColor: Color,
    focused: Boolean,
    bundledFiles: Set<String>,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val shot = entry.screenshot
    val shape = RoundedCornerShape(8.dp)
    val bgColor = if (focused) {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), cardBg))
    } else {
        Brush.verticalGradient(listOf(cardBg, cardBg))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(bgColor)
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
                .background(if (focused) accent else color)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = categoryIcon(entry.category),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = entry.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.75.sp
                        ),
                        color = color,
                        maxLines = 1
                    )
                }
                if (focused && shot != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControllerGlyph(button = "A", scale = 0.7f)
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
                        .fillMaxWidth()
                        .height(94.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF04060A))
                        .border(1.dp, if (focused) accent.copy(alpha = 0.7f) else borderColor, RoundedCornerShape(5.dp))
                        .testTag("whats_new_summary_screenshot")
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

            Text(
                text = entry.headline,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (entry.summary.isNotBlank()) {
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp
                    ),
                    color = LauncherColors.TextSecondary,
                    maxLines = if (shot != null) 2 else 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FullNotesGridCard(
    entry: ChangelogEntry,
    categoryColor: Color,
    accent: Color,
    cardBg: Color,
    borderColor: Color,
    focused: Boolean,
    showVersionTag: Boolean,
    bundledFiles: Set<String>,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val formattedBody = remember(entry.detail, accent) {
        formatChangelogInlineMarkdown(entry.detail, accent)
    }
    val shot = entry.screenshot
    val shape = RoundedCornerShape(8.dp)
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
                .padding(horizontal = 9.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(categoryColor.copy(alpha = 0.16f))
                            .border(1.dp, categoryColor.copy(alpha = 0.42f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (entry.category == ChangelogCategory.IMPROVED) {
                                "CHANGED"
                            } else {
                                entry.category.label.uppercase()
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            ),
                            color = categoryColor,
                            maxLines = 1
                        )
                    }
                    if (showVersionTag && !entry.versionTag.isNullOrBlank()) {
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
                    if (focused && shot != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ControllerGlyph(button = "A", scale = 0.68f)
                            Text(
                                text = "Zoom",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent
                            )
                        }
                    }
                }
                Text(
                    text = entry.headline,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 11.8.sp,
                        lineHeight = 14.8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (formattedBody.text.isNotBlank() && formattedBody.text != entry.headline) {
                    Text(
                        text = formattedBody,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 10.6.sp,
                            lineHeight = 14.2.sp
                        ),
                        color = LauncherColors.TextSecondary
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
                        .width(128.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF04060A))
                        .border(1.dp, if (focused) accent.copy(alpha = 0.7f) else borderColor, RoundedCornerShape(5.dp))
                        .testTag("whats_new_full_screenshot")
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
private fun ConsoleGridScrollbar(
    state: LazyGridState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val metrics by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo.size
            if (total <= 0 || visible <= 0 || visible >= total) {
                null
            } else {
                val first = state.firstVisibleItemIndex.toFloat()
                val thumbFraction = (visible.toFloat() / total.toFloat()).coerceIn(0.14f, 1f)
                val scrollFraction = (first / (total - visible).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                thumbFraction to scrollFraction
            }
        }
    }
    val active = metrics ?: return
    BoxWithConstraints(
        modifier = modifier
            .width(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        val totalPx = constraints.maxHeight.toFloat()
        val thumbPx = (totalPx * active.first).coerceAtLeast(24f)
        val offsetPx = (totalPx - thumbPx) * active.second
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((thumbPx / (LocalContext.current.resources.displayMetrics.density.coerceAtLeast(1f))).dp)
                .offset { IntOffset(0, offsetPx.roundToInt()) }
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor.copy(alpha = 0.78f))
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
