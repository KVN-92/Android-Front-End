package com.kvn92.arcds.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.GameStorageSource
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.remote.impl.UpdateFlowState
import com.kvn92.arcds.ui.components.ConsoleHairlineDivider
import com.kvn92.arcds.ui.components.ConsoleHardwareEmblem
import com.kvn92.arcds.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.arcds.ui.components.ConsoleSegmentedBar
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.KeepListItemVisible
import com.kvn92.arcds.ui.components.SlidingCenterRailRowLayout
import com.kvn92.arcds.ui.components.XboxCurvedBladeShape
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.components.drawRightCurvedHighlight
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LauncherMenuTypography
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.DownloadsBulkAction
import com.kvn92.arcds.viewmodel.DownloadsCategory
import com.kvn92.arcds.viewmodel.DownloadsPaneFocus
import com.kvn92.arcds.viewmodel.DownloadsUiState

@Composable
fun DownloadsScreen(
    uiState: DownloadsUiState,
    onSelectCategory: (DownloadsCategory, Boolean) -> Unit = { _, _ -> },
    onToggleItem: (String) -> Unit = {},
    onCancelItem: (String) -> Unit = {},
    onPauseAll: () -> Unit = {},
    onResumeAll: () -> Unit = {},
    onClearFinished: () -> Unit = {},
    onOpenRomm: () -> Unit,
    onTriggerAppUpdate: () -> Unit,
    onOpenWhatsNew: () -> Unit = {},
    onStartArtworkScrape: (ScrapeQueueMode) -> Unit = {},
    onCancelArtworkQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showFloatingPrompts: Boolean = true
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isRailExpanded = uiState.paneFocus == DownloadsPaneFocus.RAIL
    val animDurationMs = theme.railDurationMs(reduceMotion)

    val expandedContentAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "downloadsRailExpandedAlpha"
    )
    val rightPaneAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) theme.inactivePaneAlpha else 1f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "downloadsRightPaneAlpha"
    )

    val hasUpdateReady = uiState.updateState is UpdateFlowState.UpdateAvailable ||
        uiState.updateState is UpdateFlowState.ReadyToInstall
    val isArtworkRunning = uiState.artworkQueueState.isRunning

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        val expandedRailWidth = maxWidth * 0.28f
        val collapsedRailWidth = maxOf(maxWidth * 0.088f, 52.dp)
        val railWidth by animateDpAsState(
            targetValue = if (isRailExpanded) expandedRailWidth else collapsedRailWidth,
            animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
            label = "downloadsRailWidth"
        )
        val railCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = 14.dp) }
        val railEdgeFocus by animateFloatAsState(
            targetValue = if (isRailExpanded) 1f else 0f,
            animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
            label = "downloadsRailEdgeFocus"
        )
        val railSurfaceBrush = remember(theme) { theme.railSurfaceBrush() }

        Row(modifier = Modifier.fillMaxSize()) {
            // Full-height top-to-bottom 14dp curved left rail matching SettingsScreen
            Box(
                modifier = Modifier
                    .width(railWidth)
                    .fillMaxHeight()
                    .clip(railCurveShape)
                    .background(railSurfaceBrush)
                    .drawWithContent {
                        drawContent()
                        drawRightCurvedHighlight(
                            curveDepthPx = 14.dp.toPx(),
                            color = accent.copy(alpha = 0.42f + 0.46f * railEdgeFocus),
                            strokeWidthPx = (1.1.dp + 0.75.dp * railEdgeFocus).toPx()
                        )
                    }
                    .testTag("downloads_rail_divider")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = 12.dp,
                            bottom = if (showFloatingPrompts) 36.dp else 12.dp
                        )
                        .testTag("downloads_category_rail")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 16.dp, bottom = 8.dp),
                        contentAlignment = if (isRailExpanded) Alignment.CenterStart else Alignment.Center
                    ) {
                        if (expandedContentAlpha > 0.08f) {
                            Text(
                                text = "DOWNLOADS",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp
                                ),
                                color = theme.textStrong,
                                maxLines = 1,
                                modifier = Modifier.graphicsLayer { alpha = expandedContentAlpha }
                            )
                        } else {
                            Text(
                                text = "D",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = accent
                            )
                        }
                    }
                    ConsoleHairlineDivider(insetStart = 10.dp, insetEnd = 16.dp)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(
                            space = 4.dp,
                            alignment = Alignment.CenterVertically
                        )
                    ) {
                        DownloadsCategory.entries.forEach { category ->
                            val interactionSource = remember { MutableInteractionSource() }
                            val isHovered by interactionSource.collectIsHoveredAsState()
                            val selected = category == uiState.selectedCategory
                            val highlighted = selected || isHovered
                            val popAnimMs = theme.railDurationMs(reduceMotion)
                            val expandedPopProgress by animateFloatAsState(
                                targetValue = if ((selected || isHovered) && isRailExpanded) 1f else 0f,
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "downloadsCategoryPop_${category.name}"
                            )
                            val highlightAlpha by animateFloatAsState(
                                targetValue = when {
                                    (selected && isRailExpanded) || isHovered -> 1f
                                    selected -> 0.72f
                                    else -> 0f
                                },
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "downloadsCategoryHighlight_${category.name}"
                            )
                            val iconSize by animateDpAsState(
                                targetValue = when {
                                    isRailExpanded -> LauncherMenuTypography.iconSizeDp(expandedPopProgress).dp
                                    highlighted -> 24.dp
                                    else -> 20.dp
                                },
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "downloadsCategoryIconSize_${category.name}"
                            )

                            val statusBadge: Pair<String, Color>? = when (category) {
                                DownloadsCategory.QUEUE -> when {
                                    uiState.activeCount > 0 -> "${uiState.activeCount}" to LauncherColors.FocusCyan
                                    uiState.queueItems.isNotEmpty() -> "${uiState.queueItems.size}" to LauncherColors.TextMuted
                                    else -> null
                                }
                                DownloadsCategory.UPDATES -> when {
                                    hasUpdateReady -> "UPD" to LauncherColors.StatusGreen
                                    uiState.updateState is UpdateFlowState.Downloading ->
                                        "${((uiState.updateState.progressFraction) * 100).toInt()}%" to LauncherColors.FocusCyan
                                    else -> null
                                }
                                DownloadsCategory.ARTWORK -> if (isArtworkRunning) {
                                    "${uiState.artworkQueueState.completed}/${uiState.artworkQueueState.total}" to LauncherColors.AccentAmber
                                } else {
                                    null
                                }
                            }
                            val dotColor: Color? = when (category) {
                                DownloadsCategory.QUEUE -> if (uiState.activeCount > 0) LauncherColors.FocusCyan else null
                                DownloadsCategory.UPDATES -> if (hasUpdateReady) LauncherColors.StatusGreen else null
                                DownloadsCategory.ARTWORK -> if (isArtworkRunning) LauncherColors.AccentAmber else null
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(
                                        if (highlightAlpha > 0.01f) {
                                            Brush.horizontalGradient(
                                                colorStops = arrayOf(
                                                    0.0f to accent.copy(alpha = 0.30f * highlightAlpha),
                                                    0.55f to accent.copy(alpha = 0.10f * highlightAlpha),
                                                    1.0f to Color.Transparent
                                                )
                                            )
                                        } else {
                                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                        }
                                    )
                                    .hoverable(interactionSource)
                                    .consoleClickable { onSelectCategory(category, true) }
                                    .testTag("downloads_category_${category.name.lowercase()}"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (highlightAlpha > 0.02f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(3.dp)
                                            .height(22.dp)
                                            .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                            .background(accent.copy(alpha = 0.95f * highlightAlpha))
                                    )
                                }

                                if (expandedContentAlpha > 0.02f) {
                                    SlidingCenterRailRowLayout(
                                        centerProgress = expandedPopProgress,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer { alpha = expandedContentAlpha }
                                            .padding(start = 14.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
                                        trailingGap = 6.dp,
                                        mainContent = {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = downloadsCategoryIcon(category),
                                                    contentDescription = category.label,
                                                    tint = if (highlighted) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary.copy(alpha = 0.68f),
                                                    modifier = Modifier.size(iconSize)
                                                )
                                                Text(
                                                    text = category.label,
                                                    style = LauncherMenuTypography.labelStyle(focusProgress = expandedPopProgress, highlighted = highlighted),
                                                    color = if (highlighted) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary.copy(alpha = 0.70f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                        },
                                        trailingContent = {
                                            if (statusBadge != null) {
                                                Text(
                                                    text = statusBadge.first,
                                                    style = LauncherMenuTypography.badgeStyle,
                                                    color = statusBadge.second,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    )
                                }

                                val collapsedIconAlpha = 1f - expandedContentAlpha
                                if (collapsedIconAlpha > 0.02f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer { alpha = collapsedIconAlpha }
                                            .padding(end = 5.dp, top = 4.dp, bottom = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = downloadsCategoryIcon(category),
                                            contentDescription = category.label,
                                            tint = if (highlighted) accent else LauncherColors.TextSecondary.copy(alpha = 0.56f),
                                            modifier = Modifier.size(iconSize)
                                        )
                                        if (dotColor != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(end = 10.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Right Content Pane: Borderless Settings-style flush rows
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = rightPaneAlpha }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.selectedCategory.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = theme.textStrong
                        )
                        val activeSummary = if (uiState.activeCount > 0) {
                            "${uiState.activeCount} active • ${uiState.localGamesCount} local"
                        } else {
                            "${uiState.localGamesCount} local"
                        }
                        Text(
                            text = activeSummary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = LauncherColors.TextSecondary
                        )
                    }
                    ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (uiState.selectedCategory) {
                            DownloadsCategory.QUEUE -> DownloadsQueuePane(
                                uiState = uiState,
                                isFocusedPane = !isRailExpanded,
                                accent = accent,
                                showFloatingPrompts = showFloatingPrompts,
                                onToggleItem = onToggleItem,
                                onCancelItem = onCancelItem,
                                onPauseAll = onPauseAll,
                                onResumeAll = onResumeAll,
                                onClearFinished = onClearFinished,
                                onOpenRomm = onOpenRomm
                            )
                            DownloadsCategory.UPDATES -> DownloadsUpdatesPane(
                                uiState = uiState,
                                isFocusedPane = !isRailExpanded,
                                accent = accent,
                                showFloatingPrompts = showFloatingPrompts,
                                onTriggerAppUpdate = onTriggerAppUpdate,
                                onOpenWhatsNew = onOpenWhatsNew
                            )
                            DownloadsCategory.ARTWORK -> DownloadsArtworkPane(
                                uiState = uiState,
                                isFocusedPane = !isRailExpanded,
                                accent = accent,
                                showFloatingPrompts = showFloatingPrompts,
                                onStartArtworkScrape = onStartArtworkScrape,
                                onCancelArtworkQueue = onCancelArtworkQueue,
                                onOpenSettings = onOpenSettings
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadsQueuePane(
    uiState: DownloadsUiState,
    isFocusedPane: Boolean,
    accent: Color,
    showFloatingPrompts: Boolean,
    onToggleItem: (String) -> Unit,
    onCancelItem: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onClearFinished: () -> Unit,
    onOpenRomm: () -> Unit
) {
    val listState = rememberLazyListState()
    KeepListItemVisible(state = listState, focusedIndex = uiState.focusedIndex)
    val bulkActions = uiState.availableBulkActions
    val bulkFocusedAction = if (isFocusedPane && uiState.isBulkToolbarFocused && bulkActions.isNotEmpty()) {
        bulkActions[uiState.bulkActionIndex.coerceIn(0, bulkActions.lastIndex)]
    } else null

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.queueItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.activeCount} active${if (uiState.pausedCount > 0) " • ${uiState.pausedCount} paused" else ""}${if (uiState.completedCount > 0) " • ${uiState.completedCount} done" else ""}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accent
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bulkActions.isNotEmpty()) {
                        ControllerGlyph(button = "Y", tint = accent, scale = 0.62f)
                    }
                    if (uiState.activeCount > 0) {
                        BorderlessInlineAction(
                            icon = Icons.Rounded.Pause,
                            label = "Pause All",
                            tint = LauncherColors.AccentAmber,
                            focused = bulkFocusedAction == DownloadsBulkAction.PAUSE_ALL,
                            onClick = onPauseAll
                        )
                    }
                    if (uiState.pausedCount > 0) {
                        BorderlessInlineAction(
                            icon = Icons.Rounded.PlayArrow,
                            label = "Resume All",
                            tint = accent,
                            focused = bulkFocusedAction == DownloadsBulkAction.RESUME_ALL,
                            onClick = onResumeAll
                        )
                    }
                    if (uiState.completedCount > 0) {
                        BorderlessInlineAction(
                            icon = Icons.Rounded.DeleteSweep,
                            label = "Clear Done",
                            tint = LauncherColors.TextSecondary,
                            focused = bulkFocusedAction == DownloadsBulkAction.CLEAR_DONE,
                            onClick = onClearFinished
                        )
                    }
                }
            }
            ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)
        }

        if (uiState.queueItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 12.dp, bottom = if (showFloatingPrompts) 52.dp else 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 20.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Queue is Empty",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary
                    )
                    Text(
                        text = "No cloud ROM downloads are queued right now. Open RomM to pick titles to download.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextSecondary
                    )
                }
                FlushActionRow(
                    icon = Icons.Rounded.CloudDownload,
                    title = "Browse RomM Server",
                    detail = "Browse platforms, filter titles, and queue downloads.",
                    valueLabel = "Open",
                    focused = isFocusedPane && !uiState.isBulkToolbarFocused && uiState.focusedIndex == 0,
                    accent = LauncherColors.FocusCyan,
                    onClick = onOpenRomm
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    contentPadding = PaddingValues(
                        top = 2.dp,
                        bottom = if (showFloatingPrompts) 52.dp else 28.dp
                    )
                ) {
                    itemsIndexed(uiState.queueItems, key = { _, item -> "q_${item.id}" }) { index, item ->
                        val focused = isFocusedPane && !uiState.isBulkToolbarFocused && uiState.focusedIndex == index
                        if (index == 0 && item.status == DownloadQueueStatus.DOWNLOADING) {
                            FlushActiveTransferRow(
                                item = item,
                                artUrl = uiState.gameArtByGameId[item.gameId],
                                focused = focused,
                                onToggle = { onToggleItem(item.id) },
                                onCancel = { onCancelItem(item.id) }
                            )
                        } else {
                            FlushQueueItemRow(
                                item = item,
                                artUrl = uiState.gameArtByGameId[item.gameId],
                                focused = focused,
                                onToggle = { onToggleItem(item.id) },
                                onCancel = { onCancelItem(item.id) }
                            )
                        }
                        ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)
                    }
                }
                ConsoleLazyColumnScrollbar(
                    state = listState,
                    accentColor = accent,
                    bottomPadding = if (showFloatingPrompts) 44.dp else 12.dp,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun DownloadsUpdatesPane(
    uiState: DownloadsUiState,
    isFocusedPane: Boolean,
    accent: Color,
    showFloatingPrompts: Boolean,
    onTriggerAppUpdate: () -> Unit,
    onOpenWhatsNew: () -> Unit
) {
    val upd = uiState.updateState
    val (statusTitle, statusDetail, progress, statusTint) = when (upd) {
        UpdateFlowState.Idle -> Quad(
            "Current Version: v${uiState.currentVersionName.ifBlank { "—" }}",
            "Check GitHub Releases for a newer signed APK build.",
            null,
            LauncherColors.TextSecondary
        )
        UpdateFlowState.Checking -> Quad(
            "Checking for Updates...",
            "Contacting GitHub Releases...",
            null,
            LauncherColors.FocusCyan
        )
        is UpdateFlowState.UpToDate -> Quad(
            "Up to Date (v${upd.checkedVersionName})",
            "You are running the latest signed pre-release.",
            null,
            LauncherColors.StatusGreen
        )
        is UpdateFlowState.UpdateAvailable -> Quad(
            "Update Ready: v${upd.info.versionName}",
            "Signed APK available — select below to download.",
            null,
            LauncherColors.StatusGreen
        )
        is UpdateFlowState.Downloading -> Quad(
            "Downloading v${upd.versionName}",
            "${(upd.progressFraction * 100).toInt()}% complete",
            upd.progressFraction.coerceIn(0f, 1f),
            LauncherColors.FocusCyan
        )
        is UpdateFlowState.Verifying -> Quad(
            "Verifying v${upd.versionName}",
            "Checking SHA-256 signature before installing...",
            null,
            LauncherColors.FocusCyan
        )
        is UpdateFlowState.NeedsInstallPermission -> Quad(
            "Permission Needed",
            "Allow 'Install unknown apps' to finish installing v${upd.versionName}.",
            null,
            LauncherColors.AccentAmber
        )
        is UpdateFlowState.ReadyToInstall -> Quad(
            "Verified: v${upd.versionName}",
            "Ready to install over your existing build without losing data.",
            1f,
            LauncherColors.StatusGreen
        )
        is UpdateFlowState.Error -> Quad(
            "Update Check Failed",
            upd.message,
            null,
            LauncherColors.AccentAmber
        )
    }

    val actionLabel = when (upd) {
        is UpdateFlowState.UpdateAvailable -> "Download"
        is UpdateFlowState.ReadyToInstall -> "Install"
        is UpdateFlowState.NeedsInstallPermission -> "Grant"
        is UpdateFlowState.Downloading,
        is UpdateFlowState.Verifying,
        UpdateFlowState.Checking -> "Working"
        is UpdateFlowState.Error -> "Retry"
        else -> "Check"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = if (showFloatingPrompts) 52.dp else 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = statusTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (statusTint == LauncherColors.TextSecondary) LauncherColors.TextPrimary else statusTint
            )
            Text(
                text = statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = LauncherColors.TextSecondary
            )
            if (progress != null) {
                ConsoleSegmentedBar(
                    progress = progress,
                    accentColor = statusTint,
                    segments = 20,
                    height = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                )
            }
        }
        ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)

        FlushActionRow(
            icon = Icons.Rounded.SystemUpdate,
            title = when (upd) {
                is UpdateFlowState.ReadyToInstall -> "Install Verified Update"
                is UpdateFlowState.UpdateAvailable -> "Download v${upd.info.versionName}"
                else -> "Check for Updates"
            },
            detail = "Downloads and verifies signed builds from GitHub Releases.",
            valueLabel = actionLabel,
            focused = isFocusedPane && uiState.focusedIndex == 0,
            accent = if (statusTint == LauncherColors.StatusGreen) LauncherColors.StatusGreen else accent,
            onClick = onTriggerAppUpdate
        )
        ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)
        FlushActionRow(
            icon = Icons.Rounded.NewReleases,
            title = "What's New & Changelog",
            detail = "Browse release highlights and feature screenshots.",
            valueLabel = "Open",
            focused = isFocusedPane && uiState.focusedIndex == 1,
            accent = accent,
            onClick = onOpenWhatsNew
        )
    }
}

@Composable
private fun DownloadsArtworkPane(
    uiState: DownloadsUiState,
    isFocusedPane: Boolean,
    accent: Color,
    showFloatingPrompts: Boolean,
    onStartArtworkScrape: (ScrapeQueueMode) -> Unit,
    onCancelArtworkQueue: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val q = uiState.artworkQueueState
    val statusTint = if (q.isRunning) LauncherColors.AccentAmber else accent

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = if (showFloatingPrompts) 52.dp else 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = if (q.isRunning) {
                    "Scraping Artwork (${q.completed} / ${q.total})"
                } else {
                    "Offline Artwork Library"
                },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (q.isRunning) LauncherColors.AccentAmber else LauncherColors.TextPrimary
            )
            Text(
                text = if (q.isRunning) {
                    "Fetching ${q.currentTitle.ifBlank { "media" }}..."
                } else {
                    q.statusMessage.ifBlank { "Scrape box art, banners, logos, and screenshots for your local games." }
                },
                style = MaterialTheme.typography.bodySmall,
                color = LauncherColors.TextSecondary
            )
            if (q.isRunning) {
                ConsoleSegmentedBar(
                    progress = q.progressFraction.coerceIn(0f, 1f),
                    accentColor = LauncherColors.AccentAmber,
                    segments = 20,
                    height = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                )
            }
        }
        ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)

        if (q.isRunning) {
            FlushActionRow(
                icon = Icons.Rounded.Close,
                title = "Cancel Artwork Scrape",
                detail = "Stop after the current artwork download finishes.",
                valueLabel = "Stop",
                focused = isFocusedPane && uiState.focusedIndex == 0,
                accent = LauncherColors.AccentAmber,
                onClick = onCancelArtworkQueue
            )
        } else {
            FlushActionRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Scrape Missing Artwork",
                detail = "Only fetch covers & logos for local games without art.",
                valueLabel = "Start",
                focused = isFocusedPane && uiState.focusedIndex == 0,
                accent = statusTint,
                onClick = { onStartArtworkScrape(ScrapeQueueMode.MISSING_ONLY) }
            )
            ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)
            FlushActionRow(
                icon = Icons.Rounded.Refresh,
                title = "Refresh All Artwork",
                detail = "Re-scrape artwork for your entire local Library.",
                valueLabel = "Run",
                focused = isFocusedPane && uiState.focusedIndex == 1,
                accent = LauncherColors.AccentAmber,
                onClick = { onStartArtworkScrape(ScrapeQueueMode.REFRESH_ALL) }
            )
            ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 20.dp)
            FlushActionRow(
                icon = Icons.Rounded.Settings,
                title = "Artwork & Scraping Settings",
                detail = "Configure SteamGridDB, Libretro Thumbnails, and custom media folders.",
                valueLabel = "Open",
                focused = isFocusedPane && uiState.focusedIndex == 2,
                accent = LauncherColors.TextSecondary,
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun FlushActiveTransferRow(
    item: DownloadQueueItem,
    artUrl: String?,
    focused: Boolean,
    onToggle: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(item.consoleId)
    val pageAccent = LocalPlatformStyle.current.primaryAccent
    val accent = pageAccent
    val destLabel = if (item.storageSource == GameStorageSource.SECONDARY) "SD Card" else "Internal"
    val pct = (item.progressFraction * 100).toInt().coerceIn(0, 100)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = if (focused) 0.16f else 0.08f),
                        Color.Transparent
                    )
                )
            )
            .consoleClickable(onClick = onToggle)
    ) {
        if (focused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(accent)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.backgroundElevated),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    val req = remember(artUrl, context) {
                        ImageRequest.Builder(context)
                            .data(artUrl)
                            .size(160, 210)
                            .precision(Precision.INEXACT)
                            .allowRgb565(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(2.dp)
                    )
                } else {
                    ConsoleHardwareEmblem(
                        consoleId = item.consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.78f,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = theme.textStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                        Text(
                            text = "ACTIVE  •  ${style.monogram}  •  $destLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = accent,
                            maxLines = 1
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Pause",
                            tint = accent,
                            modifier = Modifier
                                .size(20.dp)
                                .consoleClickable(onClick = onToggle)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            tint = LauncherColors.TextSecondary,
                            modifier = Modifier
                                .size(19.dp)
                                .consoleClickable(onClick = onCancel)
                        )
                    }
                }
                ConsoleSegmentedBar(
                    progress = item.progressFraction.coerceIn(0f, 1f),
                    accentColor = accent,
                    segments = 20,
                    height = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.progressDetailLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun FlushQueueItemRow(
    item: DownloadQueueItem,
    artUrl: String?,
    focused: Boolean,
    onToggle: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(item.consoleId)
    val pageAccent = LocalPlatformStyle.current.primaryAccent
    val accent = when (item.status) {
        DownloadQueueStatus.DOWNLOADING -> pageAccent
        DownloadQueueStatus.COMPLETED -> LauncherColors.StatusGreen
        DownloadQueueStatus.PAUSED,
        DownloadQueueStatus.FAILED -> LauncherColors.AccentAmber
        else -> pageAccent
    }
    val destLabel = if (item.storageSource == GameStorageSource.SECONDARY) "SD Card" else "Internal"
    val showProgress = item.status == DownloadQueueStatus.DOWNLOADING ||
        item.status == DownloadQueueStatus.PAUSED ||
        item.status == DownloadQueueStatus.COMPLETED

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (focused) accent.copy(alpha = 0.09f) else Color.Transparent)
            .consoleClickable(onClick = onToggle)
    ) {
        if (focused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(accent)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(theme.backgroundElevated),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    val req = remember(artUrl, context) {
                        ImageRequest.Builder(context)
                            .data(artUrl)
                            .size(160, 210)
                            .precision(Precision.INEXACT)
                            .allowRgb565(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(1.5.dp)
                    )
                } else {
                    ConsoleHardwareEmblem(
                        consoleId = item.consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.68f,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = if (focused) 14.sp else 13.5.sp,
                                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (focused) LocalConsoleTheme.current.textStrong else LauncherColors.TextPrimary.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.errorMessage?.takeIf { it.isNotBlank() }
                                ?: "${style.monogram} • $destLabel • ${item.progressDetailLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = if (item.status == DownloadQueueStatus.FAILED) LauncherColors.AccentAmber else LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.status != DownloadQueueStatus.COMPLETED) {
                            val actionIcon = when {
                                item.status.canPause -> Icons.Rounded.Pause
                                item.status.canRetry -> Icons.Rounded.Refresh
                                else -> Icons.Rounded.PlayArrow
                            }
                            Icon(
                                imageVector = actionIcon,
                                contentDescription = item.status.label,
                                tint = accent,
                                modifier = Modifier
                                    .size(19.dp)
                                    .consoleClickable(onClick = onToggle)
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Saved",
                                    tint = LauncherColors.StatusGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Saved",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = LauncherColors.StatusGreen
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            tint = LauncherColors.TextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .consoleClickable(onClick = onCancel)
                        )
                    }
                }
                if (showProgress) {
                    ConsoleSegmentedBar(
                        progress = item.progressFraction.coerceIn(0f, 1f),
                        accentColor = accent,
                        segments = 16,
                        height = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun FlushActionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    valueLabel: String,
    focused: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .background(if (focused) accent.copy(alpha = 0.09f) else Color.Transparent)
            .consoleClickable(onClick = onClick)
    ) {
        if (focused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(accent)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) accent else LauncherColors.TextSecondary,
                modifier = Modifier.size(19.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = if (focused) 14.5.sp else 13.5.sp,
                        fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (focused) LocalConsoleTheme.current.textStrong else LauncherColors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = LauncherColors.TextSecondary.copy(alpha = if (focused) 0.96f else 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (focused) accent else LauncherColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BorderlessInlineAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    focused: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) tint.copy(alpha = if (theme.isLight) 0.14f else 0.18f) else Color.Transparent)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (focused) theme.textStrong else tint,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .width(if (focused) 34.dp else 0.dp)
                .height(2.dp)
                .background(if (focused) tint else Color.Transparent)
        )
    }
}

private fun downloadsCategoryIcon(category: DownloadsCategory): ImageVector = when (category) {
    DownloadsCategory.QUEUE -> Icons.Rounded.CloudDownload
    DownloadsCategory.UPDATES -> Icons.Rounded.SystemUpdate
    DownloadsCategory.ARTWORK -> Icons.Rounded.Collections
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
