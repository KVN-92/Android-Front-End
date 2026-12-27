package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.remember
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

private sealed interface FullNotesRow {
    data class CategoryHeader(
        val category: ChangelogCategory,
        val count: Int,
        val color: Color
    ) : FullNotesRow

    data class DetailCard(
        val entry: ChangelogEntry,
        val color: Color
    ) : FullNotesRow
}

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
 * Full-screen console-native release notes & post-update executive summary page.
 * Defaults to the concise [WhatsNewTab.SUMMARY] card grid with inline `16:9` feature
 * screenshots, switches cleanly via `LB`/`RB` (or tap) to [WhatsNewTab.FULL] with recent
 * version browsing via `LT`/`RT`, and opens a full-screen screenshot lightbox on `X` or tap.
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
    scrollEvents: SharedFlow<Int>? = null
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
    val cardBg = if (isOled) Color(0xFF090C12) else theme.backgroundElevated.copy(alpha = 0.90f)
    val listState = rememberLazyListState()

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

    val displayedFullEntries = remember(digest, safeChipIndex, hasAllNewRollupChip) {
        if (hasAllNewRollupChip && safeChipIndex == 0) {
            digest.allEntries
        } else {
            val sectionIdx = (if (hasAllNewRollupChip) safeChipIndex - 1 else safeChipIndex)
                .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
            digest.historySections.getOrNull(sectionIdx)?.let { ChangelogParser.parseEntries(it) }
                ?: digest.allEntries
        }
    }

    val displayedVersionTag = remember(digest, activeTab, safeChipIndex, hasAllNewRollupChip) {
        if (activeTab == WhatsNewTab.SUMMARY || (hasAllNewRollupChip && safeChipIndex == 0)) {
            digest.currentVersionTag
        } else {
            val sectionIdx = (if (hasAllNewRollupChip) safeChipIndex - 1 else safeChipIndex)
                .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
            digest.historySections.getOrNull(sectionIdx)?.versionTag ?: digest.currentVersionTag
        }
    }

    val displayedDateText = remember(digest, activeTab, safeChipIndex, hasAllNewRollupChip) {
        if (activeTab == WhatsNewTab.SUMMARY || (hasAllNewRollupChip && safeChipIndex == 0)) {
            digest.dateText
        } else {
            val sectionIdx = (if (hasAllNewRollupChip) safeChipIndex - 1 else safeChipIndex)
                .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
            digest.historySections.getOrNull(sectionIdx)?.dateText
        }
    }

    val fullRows = remember(displayedFullEntries, accent) {
        val categoryOrder = listOf(
            ChangelogCategory.ADDED,
            ChangelogCategory.IMPROVED,
            ChangelogCategory.FIXED,
            ChangelogCategory.REMOVED,
            ChangelogCategory.OTHER
        )
        buildList {
            categoryOrder.forEach { cat ->
                val catEntries = displayedFullEntries.filter { it.category == cat }
                if (catEntries.isNotEmpty()) {
                    val color = categoryAccentColor(cat, accent)
                    add(FullNotesRow.CategoryHeader(cat, catEntries.size, color))
                    catEntries.forEach { entry ->
                        add(FullNotesRow.DetailCard(entry, color))
                    }
                }
            }
        }
    }

    val remainingHiddenCount = (digest.allEntries.size - digest.highlights.size).coerceAtLeast(0)

    LaunchedEffect(activeTab, safeChipIndex) {
        listState.scrollToItem(0)
    }

    val totalScrollItems = when (activeTab) {
        WhatsNewTab.SUMMARY -> digest.highlights.size + if (remainingHiddenCount > 0) 1 else 0
        WhatsNewTab.FULL -> fullRows.size
    }
    LaunchedEffect(scrollEvents, totalScrollItems) {
        scrollEvents?.collect { delta ->
            val maxIdx = (totalScrollItems - 1).coerceAtLeast(0)
            val target = (listState.firstVisibleItemIndex + delta).coerceIn(0, maxIdx)
            listState.animateScrollToItem(target)
        }
    }

    val eyebrowText = remember(digest, displayedVersionTag, displayedDateText, activeTab) {
        when {
            digest.isPostUpdate && !digest.previousVersionTag.isNullOrBlank() && activeTab == WhatsNewTab.SUMMARY ->
                "UPDATE COMPLETE  •  ${digest.previousVersionTag} → ${digest.currentVersionTag}"
            digest.isPostUpdate && activeTab == WhatsNewTab.SUMMARY ->
                "UPDATE COMPLETE  •  ${digest.currentVersionTag}"
            !displayedDateText.isNullOrBlank() ->
                "RELEASE NOTES  •  $displayedVersionTag  •  $displayedDateText"
            else ->
                "RELEASE NOTES  •  $displayedVersionTag"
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
                            colors = listOf(
                                accent.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(140f, 60f),
                            radius = 780f
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Hero Update Banner Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardBg)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
            ) {
                if (!isOled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(accent.copy(alpha = 0.13f), Color.Transparent)
                                )
                            )
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (digest.isPostUpdate) {
                                        Icons.Rounded.AutoAwesome
                                    } else {
                                        Icons.Rounded.NewReleases
                                    },
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = eyebrowText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.9.sp
                                    ),
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (digest.isPostUpdate && activeTab == WhatsNewTab.SUMMARY) {
                                        "Updated to ${digest.currentVersionTag}"
                                    } else {
                                        "What's New in $displayedVersionTag"
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = 16.5.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = LauncherColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    if (digest.addedCount > 0) {
                                        CategoryStatChip(
                                            category = ChangelogCategory.ADDED,
                                            label = "+${digest.addedCount} New",
                                            color = categoryAccentColor(ChangelogCategory.ADDED, accent)
                                        )
                                    }
                                    if (digest.improvedCount > 0) {
                                        CategoryStatChip(
                                            category = ChangelogCategory.IMPROVED,
                                            label = "${digest.improvedCount} Improved",
                                            color = categoryAccentColor(ChangelogCategory.IMPROVED, accent)
                                        )
                                    }
                                    if (digest.fixedCount > 0) {
                                        CategoryStatChip(
                                            category = ChangelogCategory.FIXED,
                                            label = "${digest.fixedCount} Fixed",
                                            color = categoryAccentColor(ChangelogCategory.FIXED, accent)
                                        )
                                    }
                                    if (digest.removedCount > 0) {
                                        CategoryStatChip(
                                            category = ChangelogCategory.REMOVED,
                                            label = "${digest.removedCount} Cleaned Up",
                                            color = categoryAccentColor(ChangelogCategory.REMOVED, accent)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = digest.overviewLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.5.sp
                                ),
                                color = LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Squared LB/RB View Switcher
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ControllerGlyph(button = "LB", tint = accent)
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
                            ControllerGlyph(button = "RB", tint = accent)
                        }
                    }
                }
            }

            // Version history selector strip (Full Notes tab with multiple releases)
            if (activeTab == WhatsNewTab.FULL && versionChips.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControllerGlyph(button = "LT", tint = accent)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        versionChips.forEach { chip ->
                            val selected = chip.index == safeChipIndex
                            Box(
                                modifier = Modifier
                                    .clip(ConsolePlateShapes.Chip)
                                    .background(if (selected) accent.copy(alpha = 0.22f) else cardBg)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) accent.copy(alpha = 0.85f) else theme.glassBorder,
                                        shape = ConsolePlateShapes.Chip
                                    )
                                    .consoleClickable { onSelectHistoryIndex(chip.index) }
                                    .padding(horizontal = 9.dp, vertical = 3.5.dp)
                                    .testTag("whats_new_version_chip_${chip.index}")
                            ) {
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    ),
                                    color = if (selected) Color.White else LauncherColors.TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    ControllerGlyph(button = "RT", tint = accent)
                }
            }

            // Scrollable Content Area
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                val useTwoColumns = maxWidth >= 560.dp
                val useSideThumbnail = maxWidth >= 460.dp

                when (activeTab) {
                    WhatsNewTab.SUMMARY -> {
                        val rows = remember(digest.highlights, useTwoColumns) {
                            if (useTwoColumns) digest.highlights.chunked(2) else digest.highlights.map { listOf(it) }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 940.dp),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp, end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(rows) { _, pair ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    pair.forEach { entry ->
                                        val shotIdx = entry.screenshot?.let { shot ->
                                            viewScreenshots.indexOfFirst { it.path == shot.path }
                                        }?.takeIf { it >= 0 }
                                        HighlightSummaryCard(
                                            entry = entry,
                                            color = categoryAccentColor(entry.category, accent),
                                            cardBg = cardBg,
                                            borderColor = theme.glassBorder,
                                            bundledFiles = bundledFiles,
                                            onScreenshotClick = shotIdx?.let { idx -> { onOpenLightbox(idx) } },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }
                                    if (useTwoColumns && pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            if (remainingHiddenCount > 0) {
                                item(key = "whats_new_expand_full_footer") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accent.copy(alpha = 0.11f))
                                            .border(
                                                width = 1.dp,
                                                color = accent.copy(alpha = 0.42f),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .consoleClickable { onSelectTab(WhatsNewTab.FULL) }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                            .testTag("whats_new_expand_full_card"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "+$remainingHiddenCount more ${if (remainingHiddenCount == 1) "detail" else "details"} in Full Notes  •  Press RB or tap to expand",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.5.sp
                                            ),
                                            color = Color.White
                                        )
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
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 900.dp),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp, end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            itemsIndexed(fullRows) { idx, item ->
                                when (item) {
                                    is FullNotesRow.CategoryHeader -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    top = if (idx == 0) 2.dp else 7.dp,
                                                    bottom = 1.dp
                                                ),
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = categoryIcon(item.category),
                                                contentDescription = null,
                                                tint = item.color,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = item.category.label.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = CollectorHudMonoFontFamily,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 1.0.sp
                                                ),
                                                color = item.color
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(ConsolePlateShapes.Badge)
                                                    .background(item.color.copy(alpha = 0.16f))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = "${item.count}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = CollectorHudMonoFontFamily,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = item.color
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(1.dp)
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            colors = listOf(
                                                                item.color.copy(alpha = 0.55f),
                                                                Color.Transparent
                                                            )
                                                        )
                                                    )
                                            )
                                        }
                                    }

                                    is FullNotesRow.DetailCard -> {
                                        val shotIdx = item.entry.screenshot?.let { shot ->
                                            viewScreenshots.indexOfFirst { it.path == shot.path }
                                        }?.takeIf { it >= 0 }
                                        FullNoteDetailCard(
                                            entry = item.entry,
                                            categoryColor = item.color,
                                            accent = accent,
                                            cardBg = cardBg,
                                            borderColor = theme.glassBorder,
                                            showVersionTag = hasAllNewRollupChip && safeChipIndex == 0,
                                            useSideThumbnail = useSideThumbnail,
                                            bundledFiles = bundledFiles,
                                            onScreenshotClick = shotIdx?.let { shotPos -> { onOpenLightbox(shotPos) } }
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
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            // Clean Footer Bar
            val legendItems = buildList {
                add("▲▼" to "Scroll")
                add("LB/RB" to "Summary / Full")
                if (activeTab == WhatsNewTab.FULL && versionChips.size > 1) {
                    add("LT/RT" to "Version")
                }
                if (viewScreenshots.isNotEmpty()) {
                    add("X" to "Screenshots")
                }
                add("A" to if (digest.isPostUpdate) "Continue" else "Done")
                add("B" to "Close")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerLegendBar(items = legendItems)
                ConsoleActionPillButton(
                    label = if (digest.isPostUpdate) "Continue" else "Close",
                    accentColor = accent,
                    primary = true,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("whats_new_got_it_button")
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
private fun CategoryStatChip(
    category: ChangelogCategory,
    label: String,
    color: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.5.sp,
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
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.90f) else glassBorder,
                shape = ConsolePlateShapes.Control
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = if (selected) Color.White else LauncherColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun HighlightSummaryCard(
    entry: ChangelogEntry,
    color: Color,
    cardBg: Color,
    borderColor: Color,
    bundledFiles: Set<String>,
    onScreenshotClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shot = entry.screenshot
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(color)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.5.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = categoryIcon(entry.category),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = entry.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.85.sp
                        ),
                        color = color,
                        maxLines = 1
                    )
                }
                Text(
                    text = entry.headline,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 16.5.sp,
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
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp
                        ),
                        color = LauncherColors.TextSecondary,
                        maxLines = 3,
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
                        .width(122.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF06090E))
                        .border(1.dp, borderColor, RoundedCornerShape(5.dp))
                        .then(
                            if (onScreenshotClick != null) {
                                Modifier.consoleClickable(onClick = onScreenshotClick)
                            } else {
                                Modifier
                            }
                        )
                        .testTag("whats_new_summary_screenshot")
                ) {
                    AsyncImage(
                        model = req,
                        contentDescription = shot.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xD2070A10))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Zoom screenshot",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullNoteDetailCard(
    entry: ChangelogEntry,
    categoryColor: Color,
    accent: Color,
    cardBg: Color,
    borderColor: Color,
    showVersionTag: Boolean,
    useSideThumbnail: Boolean,
    bundledFiles: Set<String>,
    onScreenshotClick: (() -> Unit)?
) {
    val context = LocalContext.current
    val formattedBody = remember(entry.detail, accent) {
        formatChangelogInlineMarkdown(entry.detail, accent)
    }
    val shot = entry.screenshot
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .fillMaxHeight()
                .background(categoryColor.copy(alpha = 0.85f))
        )
        if (shot != null && useSideThumbnail) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.headline,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        if (showVersionTag && !entry.versionTag.isNullOrBlank()) {
                            Text(
                                text = entry.versionTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = categoryColor
                            )
                        }
                    }
                    if (formattedBody.text.isNotBlank() && formattedBody.text != entry.headline) {
                        Text(
                            text = formattedBody,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            ),
                            color = LauncherColors.TextSecondary
                        )
                    }
                }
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
                        .width(144.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF06090E))
                        .border(1.dp, borderColor, RoundedCornerShape(5.dp))
                        .then(
                            if (onScreenshotClick != null) {
                                Modifier.consoleClickable(onClick = onScreenshotClick)
                            } else {
                                Modifier
                            }
                        )
                        .testTag("whats_new_full_screenshot")
                ) {
                    AsyncImage(
                        model = req,
                        contentDescription = shot.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xD2070A10))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Zoom screenshot",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "Zoom",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.headline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    if (showVersionTag && !entry.versionTag.isNullOrBlank()) {
                        Text(
                            text = entry.versionTag,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = categoryColor
                        )
                    }
                }
                if (formattedBody.text.isNotBlank() && formattedBody.text != entry.headline) {
                    Text(
                        text = formattedBody,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        ),
                        color = LauncherColors.TextSecondary
                    )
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
                            .padding(top = 3.dp)
                            .width(168.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF06090E))
                            .border(1.dp, borderColor, RoundedCornerShape(5.dp))
                            .then(
                                if (onScreenshotClick != null) {
                                    Modifier.consoleClickable(onClick = onScreenshotClick)
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("whats_new_full_screenshot")
                    ) {
                        AsyncImage(
                            model = req,
                            contentDescription = shot.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xD2070A10))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = "Zoom screenshot",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Zoom",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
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
