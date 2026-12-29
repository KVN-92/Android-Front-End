package com.kvn92.androidfrontend.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.ui.components.AlphabetFastScrollBar
import com.kvn92.androidfrontend.ui.components.AppShortcutCard
import com.kvn92.androidfrontend.ui.components.ConsolePulsingLoader
import com.kvn92.androidfrontend.ui.components.SlidingCenterRailRowLayout
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.XboxCurvedBladeShape
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.components.drawRightCurvedHighlight
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.AppsPaneFocus
import com.kvn92.androidfrontend.viewmodel.AppsUiState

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
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val isRailExpanded = uiState.paneFocus == AppsPaneFocus.RAIL
    val animDurationMs = if (reduceMotion) 0 else 200

    val expandedContentAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "appsRailExpandedAlpha"
    )
    val rightPaneAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 0.52f else 1f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "appsRightPaneAlpha"
    )

    val columns = AppsGridLayoutMath.COLUMNS
    val rows = AppsGridLayoutMath.VISIBLE_ROWS
    val itemsPerPage = AppsGridLayoutMath.ITEMS_PER_PAGE
    val totalPages = AppsGridLayoutMath.pageCount(uiState.filteredApps.size)
    val focusedPage = AppsGridLayoutMath.pageForIndex(uiState.focusedIndex).coerceIn(0, totalPages - 1)

    var displayPage by remember(uiState.activeFilter, totalPages) {
        mutableIntStateOf(focusedPage)
    }
    var lastPageChangeMs by remember { mutableLongStateOf(0L) }
    var skipPageAnimation by remember { mutableStateOf(false) }

    LaunchedEffect(focusedPage) {
        if (focusedPage != displayPage) {
            val now = SystemClock.uptimeMillis()
            skipPageAnimation = reduceMotion || uiState.alphabetBar.isFocused || (lastPageChangeMs > 0L && now - lastPageChangeMs < 220L)
            lastPageChangeMs = now
            displayPage = focusedPage
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
        ) {
            StylizedPageTitle(
                title = "Apps",
                accentColor = accent,
                trailing = if (!uiState.isLoading) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val count = uiState.filteredApps.size
                            Text(
                                text = "${uiState.activeFilter.label} • $count",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = LauncherColors.TextSecondary,
                                modifier = Modifier.padding(end = 4.dp)
                            )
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
                } else {
                    null
                }
            )

            if (uiState.isInlineSearchActive || uiState.inlineSearchQuery.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = uiState.inlineSearchQuery,
                    onValueChange = onInlineSearchQueryChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Filter apps by name or package...",
                            color = LauncherColors.TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search apps",
                            tint = accent
                        )
                    },
                    trailingIcon = {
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
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = accent.copy(alpha = 0.42f),
                        focusedTextColor = LauncherColors.TextPrimary,
                        unfocusedTextColor = LauncherColors.TextPrimary,
                        focusedContainerColor = Color.White.copy(alpha = 0.06f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                        cursorColor = accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_drawer_inline_search_input")
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val expandedRailWidth = maxWidth * 0.30f
            val collapsedRailWidth = maxOf(maxWidth * 0.10f, 48.dp)
            val railWidth by animateDpAsState(
                targetValue = if (isRailExpanded) expandedRailWidth else collapsedRailWidth,
                animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                label = "appsRailWidth"
            )
            val railCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = 14.dp) }
            val railEdgeFocus by animateFloatAsState(
                targetValue = if (isRailExpanded) 1f else 0f,
                animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                label = "appsRailEdgeFocus"
            )
            val railSurfaceBrush = remember(theme.glassSurfaceStrong, isOled) {
                if (isOled) {
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF000000).copy(alpha = 0.72f),
                            Color(0xFF06090F).copy(alpha = 0.56f)
                        )
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            theme.glassSurfaceStrong.copy(alpha = 0.62f),
                            theme.glassSurfaceStrong.copy(alpha = 0.34f)
                        )
                    )
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                // Curved Left Blade Category Rail matching SettingsScreen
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
                        .testTag("apps_rail_divider")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = 4.dp,
                                bottom = if (showFloatingPrompts) 36.dp else 12.dp
                            )
                            .testTag("apps_category_rail"),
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
                            val popAnimMs = if (reduceMotion) 0 else 200
                            val expandedPopProgress by animateFloatAsState(
                                targetValue = if ((selected || isHovered) && isRailExpanded) 1f else 0f,
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "appsCategoryPop_${category.name}"
                            )
                            val highlightAlpha by animateFloatAsState(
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
                                    .heightIn(min = 38.dp)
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
                                    .testTag("apps_category_${category.name.lowercase()}"),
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
                                                    imageVector = appsCategoryIcon(category),
                                                    contentDescription = category.label,
                                                    tint = if (highlighted) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.68f),
                                                    modifier = Modifier.size(iconSize)
                                                )
                                                Text(
                                                    text = category.label,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = CollectorDisplayFontFamily,
                                                        fontSize = labelFontSize,
                                                        fontWeight = if (highlighted) FontWeight.ExtraBold else FontWeight.Medium
                                                    ),
                                                    color = if (highlighted) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.70f),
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
                                            .fillMaxWidth()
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

                // Right Content Pane: Crisp 5x4 Apps Grid (no page dots or page numbers)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = rightPaneAlpha }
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
                                        AppsFilter.PINNED -> "No pinned apps yet. Press X on any app to pin it here."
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
                                        .pointerInput(totalPages, displayPage) {
                                            var dragAccum = 0f
                                            detectVerticalDragGestures(
                                                onDragStart = { dragAccum = 0f },
                                                onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                                                onDragEnd = {
                                                    if (dragAccum < -42f && displayPage < totalPages - 1) {
                                                        skipPageAnimation = reduceMotion
                                                        lastPageChangeMs = SystemClock.uptimeMillis()
                                                        displayPage += 1
                                                    } else if (dragAccum > 42f && displayPage > 0) {
                                                        skipPageAnimation = reduceMotion
                                                        lastPageChangeMs = SystemClock.uptimeMillis()
                                                        displayPage -= 1
                                                    }
                                                }
                                            )
                                        }
                                ) {
                                    val spacingDp = 6f
                                    val innerPaddingDp = 4f
                                    val metrics = AppsGridLayoutMath.computeMetrics(
                                        viewportHeightDp = maxHeight.value,
                                        spacingDp = spacingDp,
                                        innerPaddingDp = innerPaddingDp
                                    )

                                    AnimatedContent(
                                        targetState = displayPage,
                                        transitionSpec = {
                                            if (reduceMotion || skipPageAnimation || uiState.alphabetBar.isFocused) {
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
                                        label = "appsPagedGridTransition"
                                    ) { page ->
                                        val startIndex = AppsGridLayoutMath.pageStartIndex(page)
                                        val pageApps = uiState.filteredApps.drop(startIndex).take(itemsPerPage)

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
                                                        val app = pageApps.getOrNull(localIndex)
                                                        if (app != null) {
                                                            val globalIndex = startIndex + localIndex
                                                            AppShortcutCard(
                                                                appInfo = app,
                                                                focused = !isRailExpanded &&
                                                                    !uiState.alphabetBar.isFocused &&
                                                                    globalIndex == uiState.focusedIndex,
                                                                onClick = { onAppClick(globalIndex) },
                                                                onLongClick = { onAppLongPress(globalIndex) },
                                                                tileHeight = metrics.tileHeightDp.dp,
                                                                cleanConsoleTile = true,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        } else {
                                                            Spacer(modifier = Modifier.weight(1f))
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
