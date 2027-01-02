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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.AppsGridLayoutMath
import com.kvn92.arcds.data.model.PreferredAppScreen
import com.kvn92.arcds.ui.components.AlphabetFastScrollBar
import com.kvn92.arcds.ui.components.AppShortcutCard
import com.kvn92.arcds.ui.components.BackdropMotionCoordinator
import com.kvn92.arcds.ui.components.ConsoleDarkTextField
import com.kvn92.arcds.ui.components.ConsoleHairlineDivider
import com.kvn92.arcds.ui.components.ConsolePulsingLoader
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.KeepGridItemVisible
import com.kvn92.arcds.ui.components.SlidingCenterRailRowLayout
import com.kvn92.arcds.ui.components.XboxCurvedBladeShape
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.components.drawRightCurvedHighlight
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.AppsFilter
import com.kvn92.arcds.viewmodel.AppsPaneFocus
import com.kvn92.arcds.viewmodel.AppsUiState

private val AppsCategoryIndicatorShape = RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp)

@Composable
fun AppsScreen(
    uiState: AppsUiState,
    onAppClick: (Int) -> Unit,
    onAppLongPress: (Int) -> Unit = {},
    onSelectCategory: (AppsFilter, Boolean) -> Unit = { _, _ -> },
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onAppLaunchFromMenu: (InstalledAppInfo) -> Unit = {},
    onAppLaunchOnScreen: (InstalledAppInfo, AppLaunchScreen) -> Unit = { app, _ -> onAppLaunchFromMenu(app) },
    onSetAppPreferredScreen: (InstalledAppInfo, PreferredAppScreen) -> Unit = { _, _ -> },
    onTogglePinToHome: (InstalledAppInfo) -> Unit = {},
    onToggleAppInCollection: (collectionId: String, packageName: String) -> Unit = { _, _ -> },
    onDismissAppMenu: () -> Unit = {},
    onRefreshClick: () -> Unit = {},
    isTouchOnlyMode: Boolean = false,
    showFloatingPrompts: Boolean = true,
    showDrawerControls: Boolean = false,
    onToggleInlineSearch: () -> Unit = {},
    onInlineSearchQueryChange: (String) -> Unit = {},
    onCloseDrawer: () -> Unit = {},
    gridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier
) {
    PinpointTelemetry.recordRecomposition("AppsScreen")
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isRailExpanded = uiState.paneFocus == AppsPaneFocus.RAIL
    val animDurationMs = theme.railDurationMs(reduceMotion)

    // Single GPU-driven rail progress [0f collapsed -> 1f expanded] so the 5-column app grid
    // keeps constant layout width and NEVER triggers per-frame LazyVerticalGrid re-measurement.
    val railProgressState = animateFloatAsState(
        targetValue = if (isRailExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "appsRailExpandProgress"
    )
    val rightPaneAlphaState = animateFloatAsState(
        targetValue = if (isRailExpanded) theme.inactivePaneAlpha else 1f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "appsRightPaneAlpha"
    )

    // Pause animated backdrops on both displays while the Apps grid is actively scrolling.
    val isGridScrolling = gridState.isScrollInProgress
    DisposableEffect(isGridScrolling) {
        if (isGridScrolling) {
            BackdropMotionCoordinator.acquireScrollPause()
            onDispose { BackdropMotionCoordinator.releaseScrollPause() }
        } else {
            onDispose { }
        }
    }

    // Reset grid scroll position cleanly to the top whenever the category filter changes.
    LaunchedEffect(uiState.activeFilter) {
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            gridState.scrollToItem(0)
        }
    }

    // Keep controller-focused or A–Z jumped tile visible without ever fighting active touch scroll.
    KeepGridItemVisible(
        state = gridState,
        focusedIndex = uiState.focusedIndex,
        jumpPulseToken = uiState.alphabetBar.jumpPulseToken,
        isTouchOnlyMode = isTouchOnlyMode
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        val density = LocalDensity.current
        val expandedRailWidth = maxWidth * 0.28f
        val collapsedRailWidth = maxOf(maxWidth * 0.088f, 52.dp)
        val railTravelPx = remember(expandedRailWidth, collapsedRailWidth, density) {
            with(density) { (expandedRailWidth - collapsedRailWidth).toPx().coerceAtLeast(0f) }
        }
        val railCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = 14.dp) }
        val railSurfaceBrush = remember(theme) { theme.railSurfaceBrush() }
        val categoryHighlightBrush = remember(accent) {
            Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to accent.copy(alpha = 0.30f),
                    0.55f to accent.copy(alpha = 0.10f),
                    1.0f to Color.Transparent
                )
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            // Right Content Pane: Fixed start padding = collapsedRailWidth (ZERO per-frame relayout!)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = collapsedRailWidth)
                    .graphicsLayer { alpha = rightPaneAlphaState.value }
            ) {
                if (!uiState.isLoading || showDrawerControls || isTouchOnlyMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.activeFilter.label} • ${uiState.filteredApps.size}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = theme.textStrong,
                            maxLines = 1
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showDrawerControls) {
                                IconButton(
                                    onClick = onToggleInlineSearch,
                                    modifier = Modifier.testTag("app_drawer_search_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Filter apps",
                                        tint = if (uiState.isInlineSearchActive || uiState.inlineSearchQuery.isNotBlank()) accent else LauncherColors.TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (isTouchOnlyMode) {
                                IconButton(
                                    onClick = onRefreshClick,
                                    modifier = Modifier.testTag("apps_touch_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh apps",
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (showDrawerControls) {
                                IconButton(
                                    onClick = onCloseDrawer,
                                    modifier = Modifier.testTag("app_drawer_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Close app drawer",
                                        tint = LauncherColors.TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                    ConsoleHairlineDivider(insetStart = 14.dp, insetEnd = 14.dp)
                }

                if (uiState.isInlineSearchActive || uiState.inlineSearchQuery.isNotBlank()) {
                    ConsoleDarkTextField(
                        value = uiState.inlineSearchQuery,
                        onValueChange = onInlineSearchQueryChange,
                        placeholder = "Filter apps by name or package...",
                        keyboardTitle = "Filter Apps",
                        accentColor = accent,
                        singleLine = true,
                        leading = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isTouchOnlyMode) {
                                    ControllerGlyph(button = "Y", tint = accent, scale = 0.62f)
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search apps",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        trailing = {
                            if (uiState.inlineSearchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { onInlineSearchQueryChange("") },
                                    modifier = Modifier.testTag("app_drawer_clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear app search",
                                        tint = LauncherColors.TextSecondary
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp)
                            .testTag("app_drawer_inline_search_input")
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(
                            start = 8.dp,
                            end = if (uiState.alphabetBar.visible) 4.dp else 12.dp,
                            top = 2.dp,
                            bottom = if (showFloatingPrompts) 34.dp else 8.dp
                        )
                ) {
                    when {
                        uiState.isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ConsolePulsingLoader(accentColor = accent, label = "Loading apps...")
                            }
                        }
                        uiState.filteredApps.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = when (uiState.activeFilter) {
                                        AppsFilter.ALL -> "No launchable installed apps were found."
                                        AppsFilter.GAMES -> "No installed apps are marked as games."
                                        AppsFilter.EMULATORS -> "No known emulator apps are installed yet."
                                        AppsFilter.STREAMING -> "No streaming apps were detected."
                                        AppsFilter.MEDIA -> "No media apps were detected."
                                        AppsFilter.UTILITIES -> "No utility apps were detected."
                                        AppsFilter.SOCIAL -> "No social apps were detected."
                                        AppsFilter.PINNED -> "No pinned apps yet. Hold Y on any app to pin it here."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LauncherColors.TextMuted
                                )
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    val spacingDp = 6f
                                    val innerPaddingDp = 4f
                                    val metrics = AppsGridLayoutMath.computeMetrics(
                                        viewportHeightDp = maxHeight.value,
                                        spacingDp = spacingDp,
                                        innerPaddingDp = innerPaddingDp
                                    )

                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(AppsGridLayoutMath.COLUMNS),
                                        state = gridState,
                                        contentPadding = PaddingValues(
                                            horizontal = 2.dp,
                                            vertical = innerPaddingDp.dp
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(spacingDp.dp),
                                        verticalArrangement = Arrangement.spacedBy(spacingDp.dp),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("apps_scrollable_grid")
                                    ) {
                                        itemsIndexed(
                                            items = uiState.filteredApps,
                                            key = { _, app -> app.shortcut.packageName },
                                            contentType = { _, _ -> "app_shortcut_tile" }
                                        ) { globalIndex, app ->
                                            AppShortcutCard(
                                                appInfo = app,
                                                focused = !isTouchOnlyMode &&
                                                    !isRailExpanded &&
                                                    !uiState.alphabetBar.isFocused &&
                                                    globalIndex == uiState.focusedIndex,
                                                onClick = { onAppClick(globalIndex) },
                                                onLongClick = { onAppLongPress(globalIndex) },
                                                tileHeight = metrics.tileHeightDp.dp,
                                                cleanConsoleTile = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }

                                if (uiState.alphabetBar.visible) {
                                    AlphabetFastScrollBar(
                                        state = uiState.alphabetBar,
                                        accentColor = accent,
                                        onSelectBucket = onSelectAlphabetBucket,
                                        modifier = Modifier.fillMaxHeight()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full-height top-to-bottom 14dp curved left rail rendered as a GPU-only overlay
            // translating on X so the 5-column App Grid underneath keeps constant width (0 relayout).
            val expandedContentAlpha = railProgressState.value
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .zIndex(2f)
                    .width(expandedRailWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = -railTravelPx * (1f - railProgressState.value)
                    }
                    .clip(railCurveShape)
                    .background(railSurfaceBrush)
                    .drawWithContent {
                        drawContent()
                        val edgeFocus = railProgressState.value
                        drawRightCurvedHighlight(
                            curveDepthPx = 14.dp.toPx(),
                            color = accent.copy(alpha = 0.42f + 0.46f * edgeFocus),
                            strokeWidthPx = (1.1.dp + 0.75.dp * edgeFocus).toPx()
                        )
                    }
                    .testTag("apps_rail_divider")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = 12.dp,
                            bottom = if (showFloatingPrompts) 36.dp else 12.dp
                        )
                        .testTag("apps_category_rail")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        if (expandedContentAlpha > 0.08f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 16.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "APPS",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.6.sp
                                    ),
                                    color = theme.textStrong,
                                    maxLines = 1,
                                    modifier = Modifier.graphicsLayer { alpha = expandedContentAlpha }
                                )
                            }
                        }
                        val collapsedHeaderAlpha = 1f - expandedContentAlpha
                        if (collapsedHeaderAlpha > 0.08f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(collapsedRailWidth)
                                    .padding(end = 6.dp)
                                    .graphicsLayer { alpha = collapsedHeaderAlpha },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "A",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = accent
                                )
                            }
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
                        uiState.visibleCategories.forEach { category ->
                            val interactionSource = remember { MutableInteractionSource() }
                            val isHovered by interactionSource.collectIsHoveredAsState()
                            val selected = category == uiState.activeFilter
                            val highlighted = selected || isHovered
                            val count = uiState.categoryCounts[category] ?: 0
                            val popAnimMs = theme.railDurationMs(reduceMotion)
                            val expandedPopProgress by animateFloatAsState(
                                targetValue = if ((selected || isHovered) && isRailExpanded) 1f else 0f,
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "appsCategoryPop_${category.name}"
                            )
                            val highlightAlphaState = animateFloatAsState(
                                targetValue = when {
                                    (selected && isRailExpanded) || isHovered -> 1f
                                    selected -> 0.72f
                                    else -> 0f
                                },
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "appsCategoryHighlight_${category.name}"
                            )
                            val iconSize by animateDpAsState(
                                targetValue = when {
                                    isRailExpanded -> (16f + 3.5f * expandedPopProgress).dp
                                    highlighted -> 24.dp
                                    else -> 20.dp
                                },
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "appsCategoryIconSize_${category.name}"
                            )
                            val labelFontSize = (12.5f + 2f * expandedPopProgress).sp

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .drawBehind {
                                        val hAlpha = highlightAlphaState.value
                                        if (hAlpha > 0.01f) {
                                            drawRect(
                                                brush = categoryHighlightBrush,
                                                alpha = hAlpha
                                            )
                                        }
                                    }
                                    .hoverable(interactionSource)
                                    .consoleClickable { onSelectCategory(category, true) }
                                    .testTag("apps_category_${category.name.lowercase()}"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (highlightAlphaState.value > 0.02f) {
                                    Box(
                                        modifier = Modifier
                                            .align(if (isRailExpanded) Alignment.CenterStart else Alignment.CenterEnd)
                                            .graphicsLayer {
                                                alpha = 0.95f * highlightAlphaState.value
                                                if (!isRailExpanded) {
                                                    translationX = -(collapsedRailWidth.toPx() - 3.dp.toPx())
                                                }
                                            }
                                            .width(3.dp)
                                            .height(22.dp)
                                            .clip(AppsCategoryIndicatorShape)
                                            .background(accent)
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
                                                    imageVector = appsCategoryIcon(category),
                                                    contentDescription = category.label,
                                                    tint = if (highlighted) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary.copy(alpha = 0.68f),
                                                    modifier = Modifier.size(iconSize)
                                                )
                                                Text(
                                                    text = category.label,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = CollectorDisplayFontFamily,
                                                        fontSize = labelFontSize,
                                                        fontWeight = if (highlighted) FontWeight.ExtraBold else FontWeight.Medium
                                                    ),
                                                    color = if (highlighted) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary.copy(alpha = 0.70f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                        },
                                        trailingContent = {
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = CollectorHudMonoFontFamily,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = if (highlighted) accent else LauncherColors.TextMuted,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }

                                val collapsedIconAlpha = 1f - expandedContentAlpha
                                if (collapsedIconAlpha > 0.02f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(collapsedRailWidth)
                                            .graphicsLayer { alpha = collapsedIconAlpha }
                                            .padding(end = 5.dp, top = 4.dp, bottom = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = appsCategoryIcon(category),
                                            contentDescription = category.label,
                                            tint = if (highlighted) accent else LauncherColors.TextSecondary.copy(alpha = 0.56f),
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun appsCategoryIcon(category: AppsFilter): ImageVector = when (category) {
    AppsFilter.ALL -> Icons.Rounded.Apps
    AppsFilter.GAMES -> Icons.Rounded.SportsEsports
    AppsFilter.EMULATORS -> Icons.Rounded.Gamepad
    AppsFilter.STREAMING -> Icons.Rounded.LiveTv
    AppsFilter.MEDIA -> Icons.Rounded.PlayCircle
    AppsFilter.UTILITIES -> Icons.Rounded.Build
    AppsFilter.SOCIAL -> Icons.Rounded.Forum
    AppsFilter.PINNED -> Icons.Rounded.PushPin
}
