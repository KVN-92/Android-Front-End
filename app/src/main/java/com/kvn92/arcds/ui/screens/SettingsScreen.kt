package com.kvn92.arcds.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.data.model.DeveloperLogSeverity
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.PerformanceHealthStatus
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.SettingsPaneFocus
import com.kvn92.arcds.ui.components.ArcDsWordmark
import com.kvn92.arcds.ui.components.ArtworkCreditsDialog
import com.kvn92.arcds.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ConsoleSegmentedBar
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.ControllerShortcutsGuideDialog
import com.kvn92.arcds.ui.components.DeveloperLogsDialog
import com.kvn92.arcds.ui.components.KeepListItemVisible
import com.kvn92.arcds.ui.components.ScraperQueueModal
import com.kvn92.arcds.ui.components.SlidingCenterRailRowLayout
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.UnifiedScreenStudioWindow
import com.kvn92.arcds.ui.components.XboxCurvedBladeShape
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.components.drawRightCurvedHighlight
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LauncherMenuTypography
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsControlKind
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsRowPresentation
import com.kvn92.arcds.viewmodel.SettingsSubSection
import com.kvn92.arcds.viewmodel.SettingsUiEvent
import com.kvn92.arcds.viewmodel.SettingsUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

private val SETTINGS_CONTROL_CAPSULE_WIDTH = 160.dp

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    subPageCommands: SharedFlow<ControllerCommand> = remember { MutableSharedFlow() },
    showFloatingPrompts: Boolean = true,
    previewLibraryDeckItems: List<LibraryDeckItem> = emptyList(),
    previewLibraryGames: List<GameItem> = emptyList(),
    isSingleScreenMode: Boolean = !uiState.hasDualScreen
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isRailExpanded = uiState.paneFocus == SettingsPaneFocus.RAIL
    val hasDualScreen = uiState.hasDualScreen

    val visibleCategories = uiState.visibleCategories
    val visibleSections = uiState.visibleSections
    val rowPresentations = uiState.rowPresentations
    val focusedPresentation = uiState.focusedRowPresentation

    val hasTopSummaryBanner = uiState.selectedCategory == SettingsCategory.EMULATORS
    val focusedSectionIndex = visibleSections.indexOfFirst { uiState.focusedRow in it.rows }.coerceAtLeast(0)
    val scrollTargetIdx = if (hasTopSummaryBanner) focusedSectionIndex + 1 else focusedSectionIndex
    val contentListState = rememberLazyListState()
    KeepListItemVisible(
        state = contentListState,
        focusedIndex = scrollTargetIdx
    )

    val missingPermsCount = (uiState.permissionsReadiness.totalCount - uiState.permissionsReadiness.grantedCount)
        .coerceAtLeast(0)
    val installedEmulatorsCount = uiState.consoleEmulatorRows.count { it.isInstalled }
    val totalEmulatorsCount = uiState.consoleEmulatorRows.size
    val hasOnlineServiceConnected = uiState.preferences.rommBaseUrl.isNotBlank() ||
        uiState.preferences.raUsername.isNotBlank()
    val animDurationMs = theme.railDurationMs(reduceMotion)

    val expandedContentAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRailExpandedAlpha"
    )
    val rightPaneAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) theme.inactivePaneAlpha else 1f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRightPaneAlpha"
    )

    val screenRoutingActions = remember(onEvent) {
        ScreenRoutingActions(
            onOpen = { onEvent(SettingsUiEvent.OpenScreenRouting) },
            onDismiss = { onEvent(SettingsUiEvent.DismissScreenRouting) },
            onSetDefaultAppScreen = { onEvent(SettingsUiEvent.SetDefaultAppScreen(it)) },
            onSetDefaultEmulatorScreen = { onEvent(SettingsUiEvent.SetDefaultEmulatorScreen(it)) },
            onCycleAppPreferredScreen = { onEvent(SettingsUiEvent.CycleAppPreferredScreen(it)) },
            onResetAppPreferredScreen = { onEvent(SettingsUiEvent.ResetAppPreferredScreen(it)) },
            onCycleEmulatorPreferredScreen = { onEvent(SettingsUiEvent.CycleEmulatorPreferredScreen(it)) },
            onResetEmulatorPreferredScreen = { onEvent(SettingsUiEvent.ResetEmulatorPreferredScreen(it)) }
        )
    }

    val emulatorProfilesActions = remember(onEvent) {
        EmulatorProfilesActions(
            onToggleBrand = { onEvent(SettingsUiEvent.ToggleEmulatorBrand(it)) },
            onExpandRail = { onEvent(SettingsUiEvent.ExpandEmulatorRail) },
            onActivateHeaderItem = { onEvent(SettingsUiEvent.ActivateEmulatorHeaderItem(it)) },
            onNavigateBack = { onEvent(SettingsUiEvent.NavigateBackInEmulatorProfiles) }
        )
    }

    val shizukuGuideActions = remember(onEvent) {
        ShizukuGuideActions(
            onDismiss = { onEvent(SettingsUiEvent.DismissShizukuGuide) },
            onSelectChapter = { onEvent(SettingsUiEvent.SelectShizukuChapter(it)) },
            onToggleMasterEnabled = { onEvent(SettingsUiEvent.ToggleShizukuMasterEnabled) },
            onToggleFeature = { onEvent(SettingsUiEvent.ToggleShizukuFeature(it)) },
            onToggleExcludedPackage = { onEvent(SettingsUiEvent.ToggleShizukuExcludedPackage(it)) },
            onGetShizuku = { onEvent(SettingsUiEvent.GetShizuku) },
            onOpenShizukuApp = { onEvent(SettingsUiEvent.OpenShizukuApp) },
            onOpenDeveloperOptions = { onEvent(SettingsUiEvent.OpenDeveloperOptionsForShizuku) },
            onOpenAboutPhone = { onEvent(SettingsUiEvent.OpenAboutPhoneForShizuku) },
            onRequestPermission = { onEvent(SettingsUiEvent.RequestShizukuPermission) },
            onRefreshStatus = { onEvent(SettingsUiEvent.RefreshShizukuStatus) },
            onTestConnection = { onEvent(SettingsUiEvent.TestShizukuConnection) },
            onAutoGrantPermissions = { onEvent(SettingsUiEvent.AutoGrantPermissionsViaShizuku) },
            onCopyAdbCommand = { onEvent(SettingsUiEvent.CopyShizukuAdbCommand) }
        )
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        ) {
            // Header with Category Breadcrumb + Quick Settings Search (`Y`) Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StylizedPageTitle(
                    title = "Settings",
                    accentColor = accent,
                    trailing = {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(theme.cardSurface)
                                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                                .consoleClickable { onEvent(SettingsUiEvent.OpenSearch) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("settings_search_button"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search Settings",
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Search",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.TextPrimary
                            )
                            ControllerGlyph(
                                button = "Y",
                                tint = accent,
                                scale = 0.76f
                            )
                        }
                    }
                )

                uiState.displayState.readinessMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.AccentAmber,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }

            // Two-Pane Console System Menu: 8 (+1 Developer) Curved Left Rail + Grouped Jewel-Glass Right Cards
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val expandedRailWidth = maxWidth * 0.29f
                val collapsedRailWidth = maxOf(maxWidth * 0.095f, 52.dp)
                val railWidth by animateDpAsState(
                    targetValue = if (isRailExpanded) expandedRailWidth else collapsedRailWidth,
                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                    label = "settingsRailWidth"
                )
                val railCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = 14.dp) }
                val railEdgeFocus by animateFloatAsState(
                    targetValue = if (isRailExpanded) 1f else 0f,
                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                    label = "settingsRailEdgeFocus"
                )
                val railSurfaceBrush = remember(theme.cardSurfaceStrong, theme.isOled) {
                    if (theme.isOled) {
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF000000).copy(alpha = 0.80f),
                                Color(0xFF06090F).copy(alpha = 0.62f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                theme.glassSurfaceStrong.copy(alpha = 0.66f),
                                theme.glassSurfaceStrong.copy(alpha = 0.36f)
                            )
                        )
                    }
                }

                val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
                val highPerfAlert = uiState.performanceSnapshot.latest?.health == PerformanceHealthStatus.HIGH

                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Categories Rail (8 focused tabs, +9 Developer when unlocked)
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
                            .testTag("settings_rail_divider")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 4.dp, bottom = 6.dp)
                                .testTag("settings_category_rail"),
                            verticalArrangement = Arrangement.spacedBy(
                                space = 2.dp,
                                alignment = Alignment.CenterVertically
                            )
                        ) {
                            visibleCategories.forEach { category ->
                                val interactionSource = remember { MutableInteractionSource() }
                                val isHovered by interactionSource.collectIsHoveredAsState()
                                val selected = category == uiState.selectedCategory
                                val highlighted = selected || isHovered
                                val statusChip: Pair<String, Color>? = when (category) {
                                    SettingsCategory.EMULATORS -> if (totalEmulatorsCount > 0) {
                                        "$installedEmulatorsCount/$totalEmulatorsCount" to
                                            if (installedEmulatorsCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                                    } else null
                                    SettingsCategory.SYSTEM -> when {
                                        uiState.hasAppUpdateAvailable -> "UPD" to LauncherColors.StatusGreen
                                        !uiState.permissionsReadiness.allEssentialGranted && missingPermsCount > 0 ->
                                            "${missingPermsCount}!" to LauncherColors.AccentAmber
                                        else -> null
                                    }
                                    SettingsCategory.DEVELOPER -> when {
                                        crashCount > 0 -> "${crashCount}!" to LauncherColors.StatusRed
                                        highPerfAlert -> "HI" to LauncherColors.StatusRed
                                        uiState.developerLogs.isNotEmpty() -> "${uiState.developerLogs.size}" to LauncherColors.AccentAmber
                                        else -> null
                                    }
                                    else -> null
                                }
                                val showConnectedDot = category == SettingsCategory.SERVICES && hasOnlineServiceConnected

                                val expandedPopProgress by animateFloatAsState(
                                    targetValue = if ((selected || isHovered) && isRailExpanded) 1f else 0f,
                                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryPop_${category.name}"
                                )
                                val highlightAlpha by animateFloatAsState(
                                    targetValue = when {
                                        (selected && isRailExpanded) || isHovered -> 1f
                                        selected -> 0.72f
                                        else -> 0f
                                    },
                                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryHighlight_${category.name}"
                                )
                                val targetIconSize = when {
                                    isRailExpanded -> LauncherMenuTypography.iconSizeDp(expandedPopProgress).dp
                                    highlighted -> 23.dp
                                    else -> 19.dp
                                }
                                val iconSize by animateDpAsState(
                                    targetValue = targetIconSize,
                                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryIconSize_${category.name}"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 32.dp, max = 42.dp)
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
                                        .consoleClickable {
                                            onEvent(SettingsUiEvent.SelectCategory(category, focusContent = true))
                                        }
                                        .testTag("settings_category_${category.name.lowercase()}"),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (highlightAlpha > 0.02f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .width(3.dp)
                                                .height(20.dp)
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
                                                .padding(start = 14.dp, end = 18.dp, top = 3.dp, bottom = 3.dp),
                                            trailingGap = 6.dp,
                                            mainContent = {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = resolveSettingsCategoryIcon(category),
                                                        contentDescription = category.label,
                                                        tint = if (highlighted) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.70f),
                                                        modifier = Modifier.size(iconSize)
                                                    )
                                                    Text(
                                                        text = category.label,
                                                        style = LauncherMenuTypography.labelStyle(
                                                            focusProgress = expandedPopProgress,
                                                            highlighted = highlighted
                                                        ),
                                                        color = if (highlighted) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.72f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                }
                                            },
                                            trailingContent = {
                                                if (statusChip != null) {
                                                    Text(
                                                        text = statusChip.first,
                                                        style = LauncherMenuTypography.badgeStyle,
                                                        color = statusChip.second,
                                                        maxLines = 1
                                                    )
                                                } else if (showConnectedDot) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(LauncherColors.StatusGreen)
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
                                                .padding(end = 5.dp, top = 3.dp, bottom = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = resolveSettingsCategoryIcon(category),
                                                contentDescription = category.label,
                                                tint = if (highlighted) accent else LauncherColors.TextSecondary.copy(alpha = 0.56f),
                                                modifier = Modifier.size(iconSize)
                                            )
                                            if (category == SettingsCategory.SYSTEM && uiState.hasAppUpdateAvailable) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusGreen)
                                                )
                                            } else if (category == SettingsCategory.SERVICES && hasOnlineServiceConnected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusGreen)
                                                )
                                            } else if (category == SettingsCategory.DEVELOPER && (crashCount > 0 || highPerfAlert)) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusRed)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right Content Pane: Grouped Jewel-Glass Cards
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer { alpha = rightPaneAlpha }
                    ) {
                        LazyColumn(
                            state = contentListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("settings_content_pane"),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 14.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (uiState.selectedCategory == SettingsCategory.EMULATORS) {
                                item(key = "emulators_readiness_banner") {
                                    EmulatorsReadinessBannerCard(
                                        installedCount = installedEmulatorsCount,
                                        totalCount = totalEmulatorsCount,
                                        retroArchLabel = uiState.detectedRetroArchBuild?.label,
                                        optimizationMode = uiState.preferences.emulatorOptimizationMode,
                                        accent = accent,
                                        onOpenManager = { onEvent(SettingsUiEvent.ActivateRow(SettingsRow.EMULATOR_PROFILES)) },
                                        onOptimizeMode = { mode -> onEvent(SettingsUiEvent.OptimizeEmulatorMode(mode)) }
                                    )
                                }
                            }

                            itemsIndexed(
                                items = visibleSections,
                                key = { _, section -> "section_card_${section.id.name}" }
                            ) { _, section ->
                                SettingsGroupedSectionCard(
                                    section = section,
                                    rowPresentations = rowPresentations,
                                    focusedRow = if (uiState.paneFocus == SettingsPaneFocus.CONTENT) uiState.focusedRow else null,
                                    accent = accent,
                                    onEvent = onEvent
                                )
                            }

                            if (uiState.selectedCategory == SettingsCategory.SYSTEM) {
                                item(key = "arcds_interactive_version_card") {
                                    SettingsInteractiveVersionCard(
                                        uiState = uiState,
                                        accent = accent,
                                        onTap = { onEvent(SettingsUiEvent.TapVersionCard) }
                                    )
                                }
                            }

                            if (uiState.selectedCategory == SettingsCategory.DEVELOPER) {
                                item(key = "developer_live_summary_card") {
                                    DeveloperCategorySummaryCard(
                                        uiState = uiState,
                                        accent = accent,
                                        onOpenDiagnostics = { onEvent(SettingsUiEvent.ActivateRow(SettingsRow.DEVELOPER_VIEW_LOGS)) }
                                    )
                                }
                            }
                        }

                        ConsoleLazyColumnScrollbar(
                            state = contentListState,
                            accentColor = accent,
                            bottomPadding = 10.dp,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }

            // Pinned Bottom Description Dock (navigationBarsPadding-safe, zero vertical jump)
            SettingsBottomDescriptionDock(
                presentation = focusedPresentation,
                isContentFocused = uiState.paneFocus == SettingsPaneFocus.CONTENT,
                selectedCategory = uiState.selectedCategory,
                accent = accent,
                reserveFloatingPromptsSpace = showFloatingPrompts
            )
        }

        // ─────────────────────────────────────────────────────────────────────
        // FULL-SCREEN SUB-PAGES & MODAL OVERLAYS
        // ─────────────────────────────────────────────────────────────────────

        AnimatedVisibility(
            visible = uiState.showEmulatorDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            EmulatorProfilesFullScreenPage(
                rows = uiState.consoleEmulatorRows,
                focusedConsoleIndex = uiState.emulatorDialogFocusedIndex,
                paneFocus = uiState.emulatorPaneFocus,
                focusedCoreIndex = uiState.emulatorCoreFocusedIndex,
                optimizationMode = uiState.preferences.emulatorOptimizationMode,
                detectedRetroArchBuild = uiState.detectedRetroArchBuild,
                isObtainiumInstalled = uiState.isObtainiumInstalled,
                isRefreshingPack = uiState.isRefreshingObtainiumPack,
                packStatusLabel = uiState.obtainiumPackStatusLabel,
                onOptimizeMode = { onEvent(SettingsUiEvent.OptimizeEmulatorMode(it)) },
                onRefreshPack = { onEvent(SettingsUiEvent.RefreshObtainiumPack) },
                onFocusConsole = { idx, enterCores -> onEvent(SettingsUiEvent.FocusEmulatorConsole(idx, enterCores)) },
                onSelectEmulatorProfile = { cId, pId -> onEvent(SettingsUiEvent.SelectEmulatorProfile(cId, pId)) },
                onGetEmulator = { onEvent(SettingsUiEvent.GetEmulatorOption(it)) },
                onGetRetroArch = { onEvent(SettingsUiEvent.GetRetroArch) },
                onRemoveCustomEmulator = { cId, pId -> onEvent(SettingsUiEvent.RemoveCustomEmulator(cId, pId)) },
                onOpenChooseOtherApp = { onEvent(SettingsUiEvent.OpenAppPickerForConsole(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissEmulatorDialog) },
                onCycleEmulatorScreen = { onEvent(SettingsUiEvent.CycleEmulatorPreferredScreen(it)) },
                expandedBrand = uiState.emulatorExpandedBrand,
                railFocusedIndex = uiState.emulatorRailFocusedIndex,
                cardSubActionIndex = uiState.emulatorCardSubActionIndex,
                headerFocusedIndex = uiState.emulatorHeaderFocusedIndex,
                headerReturnPane = uiState.emulatorHeaderReturnPane,
                hasDualScreen = hasDualScreen,
                actions = emulatorProfilesActions
            )
        }

        val pickerConsoleId = uiState.appPickerConsoleId
        AnimatedVisibility(
            visible = pickerConsoleId != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            val activeCid = pickerConsoleId ?: uiState.consoleEmulatorRows
                .getOrNull(uiState.emulatorDialogFocusedIndex)?.consoleId
                ?: "snes"
            val consoleTitle = uiState.consoleEmulatorRows
                .firstOrNull { it.consoleId == activeCid }?.consoleName ?: activeCid.uppercase()
            ChooseEmulatorAppFullScreenPage(
                consoleName = consoleTitle,
                installedApps = uiState.installedAppsForPicker,
                subPageCommands = subPageCommands,
                onPickApp = { app -> onEvent(SettingsUiEvent.AssignInstalledAppAsEmulator(activeCid, app)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissAppPicker) },
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showSteamGridKeyDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            SteamGridDbFullScreenPage(
                initialKey = uiState.preferences.steamGridDbApiKey,
                subPageCommands = subPageCommands,
                onSave = { onEvent(SettingsUiEvent.SaveSteamGridKey(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissSteamGridKeyDialog) },
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showRommDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            val hasSecondaryRomFolder = !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
            val downloadTargetLabel = if (uiState.preferences.romDownloadTarget == RomDownloadTarget.SECONDARY_SD &&
                hasSecondaryRomFolder
            ) {
                "SD Card"
            } else {
                "Internal Storage"
            }
            RommConfigFullScreenPage(
                initialUrl = uiState.preferences.rommBaseUrl,
                initialUsername = uiState.preferences.rommUsername,
                initialPassword = uiState.preferences.rommPassword,
                initialToken = uiState.preferences.rommApiToken,
                initialAuthMode = uiState.preferences.rommAuthMode,
                subPageCommands = subPageCommands,
                onSave = { url, user, pass, token, mode ->
                    onEvent(SettingsUiEvent.SaveRommConfig(url, user, pass, token, mode))
                },
                onDismiss = { onEvent(SettingsUiEvent.DismissRommDialog) },
                showDownloadTargetRow = uiState.storageState.hasRemovableSdCard,
                downloadTargetLabel = downloadTargetLabel,
                hasSecondaryRomFolder = hasSecondaryRomFolder,
                onToggleDownloadTarget = { onEvent(SettingsUiEvent.ToggleRomDownloadTarget) },
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showRaDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            RetroAchievementsConfigFullScreenPage(
                initialUsername = uiState.preferences.raUsername,
                initialApiKey = uiState.preferences.raApiKey,
                subPageCommands = subPageCommands,
                onSave = { user, key -> onEvent(SettingsUiEvent.SaveRaConfig(user, key)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissRaDialog) },
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showScraperQueueModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ScraperQueueModal(
                queueState = uiState.scrapeQueueState,
                cacheLabel = uiState.artworkCacheLabel,
                onStartQueue = { onEvent(SettingsUiEvent.StartScrapeQueue(it)) },
                onCancelQueue = { onEvent(SettingsUiEvent.CancelScrapeQueue) },
                onDismiss = { onEvent(SettingsUiEvent.DismissScrapeQueueModal) },
                subPageCommands = subPageCommands,
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showCreditsModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ArtworkCreditsDialog(
                onDismiss = { onEvent(SettingsUiEvent.DismissAboutModal) },
                subPageCommands = subPageCommands,
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showAboutArcDsModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            AboutArcDsFullScreenModal(
                versionName = uiState.versionName,
                versionCode = uiState.versionCode,
                hardwareLabel = uiState.deviceCapabilities.displayLabel,
                activeSection = uiState.aboutArcDsSection,
                changelogDigest = uiState.aboutChangelogDigest,
                subPageCommands = subPageCommands,
                onSelectSection = { onEvent(SettingsUiEvent.SelectAboutSection(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissAboutModal) },
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showControllerShortcutsGuide,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ControllerShortcutsGuideDialog(
                shortcutL3 = uiState.preferences.shortcutL3Action,
                shortcutR3 = uiState.preferences.shortcutR3Action,
                subPageCommands = subPageCommands,
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onDismiss = { onEvent(SettingsUiEvent.DismissControllerShortcutsGuide) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showDeveloperLogsModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            DeveloperLogsDialog(
                entries = uiState.developerLogs,
                performanceSnapshot = uiState.performanceSnapshot,
                logFolderDisplay = uiState.developerLogFolderDisplay,
                statusMessage = uiState.developerLogStatus,
                onCopyEntry = { onEvent(SettingsUiEvent.CopyDeveloperLogEntry(it)) },
                onCopyAll = { onEvent(SettingsUiEvent.CopyAllDeveloperLogs) },
                onCopyPerformanceReport = { onEvent(SettingsUiEvent.CopyPerformanceReport) },
                onExportLogs = { onEvent(SettingsUiEvent.ExportDeveloperLogs) },
                onExportFullDiagnosticBundle = { onEvent(SettingsUiEvent.ExportFullDiagnosticBundle) },
                onForceGcAndLeakCheck = { onEvent(SettingsUiEvent.ForceGcAndLeakCheck) },
                onClearLogs = { onEvent(SettingsUiEvent.ClearDeveloperLogs) },
                onDismiss = { onEvent(SettingsUiEvent.DismissDeveloperLogsModal) },
                subPageCommands = subPageCommands,
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showScreenRoutingModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ScreenLaunchRoutingFullScreenPage(
                installedApps = uiState.installedAppsForPicker,
                emulatorProfiles = uiState.allEmulatorProfilesForRouting,
                consoleRows = uiState.consoleEmulatorRows,
                defaultAppLaunchScreen = uiState.preferences.defaultAppLaunchScreen,
                defaultEmulatorLaunchScreen = uiState.preferences.defaultEmulatorLaunchScreen,
                buttonGlyphStyle = uiState.preferences.buttonGlyphStyle,
                swapFaceButtons = uiState.preferences.swapFaceButtons,
                subPageCommands = subPageCommands,
                actions = screenRoutingActions,
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showShizukuGuide,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ShizukuGuideFullScreenPage(
                status = uiState.shizukuStatus,
                preferences = uiState.preferences,
                activeChapter = uiState.shizukuGuideChapter,
                excludedEmulators = uiState.shizukuExcludedEmulators,
                testResultMessage = uiState.shizukuTestResultMessage,
                isTestingConnection = uiState.isTestingShizuku,
                buttonGlyphStyle = uiState.preferences.buttonGlyphStyle,
                swapFaceButtons = uiState.preferences.swapFaceButtons,
                hasDualScreen = hasDualScreen,
                subPageCommands = subPageCommands,
                actions = shizukuGuideActions,
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.unifiedScreenStudio.isOpen,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(170)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(140))
        ) {
            UnifiedScreenStudioWindow(
                studioState = uiState.unifiedScreenStudio,
                isDualScreenActive = !isSingleScreenMode,
                reduceMotion = reduceMotion,
                realConsoleDeck = previewLibraryDeckItems,
                realGames = previewLibraryGames,
                onSelectTab = { onEvent(SettingsUiEvent.SelectStudioTab(it)) },
                onFocusRow = { onEvent(SettingsUiEvent.FocusStudioRow(it)) },
                onAdjustRow = { row, delta -> onEvent(SettingsUiEvent.AdjustStudioRow(row, delta)) },
                onResetRow = { onEvent(SettingsUiEvent.ResetStudioRow(it)) },
                onResetDefaults = { onEvent(SettingsUiEvent.ResetStudioDefaults) },
                onLoadSlot = { onEvent(SettingsUiEvent.LoadStudioSlot(it)) },
                onSaveSlot = { onEvent(SettingsUiEvent.SaveStudioSlot(it)) },
                onClearSlot = { onEvent(SettingsUiEvent.ClearStudioSlot(it)) },
                onCopyToOtherProfile = { onEvent(SettingsUiEvent.CopyStudioToOtherProfile) },
                onCopyFromOtherScreen = { onEvent(SettingsUiEvent.CopyStudioFromOtherScreen) },
                onClearConsoleOverride = { onEvent(SettingsUiEvent.ClearStudioConsoleOverride) },
                onOpenShareCode = { onEvent(SettingsUiEvent.OpenStudioShareCode) },
                onDismissShareCode = { onEvent(SettingsUiEvent.DismissStudioShareCode) },
                onImportShareCode = { code ->
                    onEvent(SettingsUiEvent.ImportStudioShareCode(code))
                    true
                },
                onExportLayoutLog = { onEvent(SettingsUiEvent.ExportLayoutLog) },
                onToggleDemoDeck = { onEvent(SettingsUiEvent.ToggleStudioDemoDeck) },
                onToggleModifiedOnly = { onEvent(SettingsUiEvent.ToggleStudioModifiedOnly) },
                onToggleCompareSaved = { onEvent(SettingsUiEvent.ToggleStudioCompareSaved) },
                onToggleAutoSpin = { onEvent(SettingsUiEvent.ToggleStudioAutoSpin(it)) },
                onSetPreviewIndex = { onEvent(SettingsUiEvent.SetStudioPreviewIndex(it)) },
                onSave = { onEvent(SettingsUiEvent.SaveStudio(it)) },
                onRequestClose = { onEvent(SettingsUiEvent.RequestCloseStudio) },
                onDismissDiscardConfirm = { onEvent(SettingsUiEvent.DismissStudioDiscardConfirm) },
                onDiscardAndClose = { onEvent(SettingsUiEvent.DiscardAndCloseStudio) }
            )
        }

        AnimatedVisibility(
            visible = uiState.isSettingsSearchOpen,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(140)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(110))
        ) {
            SettingsQuickSearchModal(
                query = uiState.settingsSearchQuery,
                results = uiState.settingsSearchResults,
                focusedIndex = uiState.settingsSearchFocusedIndex,
                keyboardPulse = uiState.settingsSearchKeyboardPulse,
                accent = accent,
                onQueryChange = { onEvent(SettingsUiEvent.UpdateSearchQuery(it)) },
                onFocusResult = { onEvent(SettingsUiEvent.FocusSearchResult(it)) },
                onSelectResult = { onEvent(SettingsUiEvent.SelectSearchResult(it)) },
                onDismiss = { onEvent(SettingsUiEvent.DismissSearch) }
            )
        }

        val activeDevSheet = uiState.activeDeveloperSheet
        AnimatedVisibility(
            visible = activeDevSheet != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(140)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(110))
        ) {
            if (activeDevSheet != null) {
                DeveloperCondensedGroupSheet(
                    sheet = activeDevSheet,
                    items = uiState.developerSheetItems,
                    focusedIndex = uiState.developerSheetFocusedIndex,
                    accent = accent,
                    onFocusItem = { onEvent(SettingsUiEvent.FocusDeveloperSheetItem(it)) },
                    onActivateItem = { onEvent(SettingsUiEvent.ActivateDeveloperSheetItem(it)) },
                    onDismiss = { onEvent(SettingsUiEvent.DismissDeveloperSheet) }
                )
            }
        }

        val pendingBackup = uiState.pendingBackupRestore
        AnimatedVisibility(
            visible = pendingBackup != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(140)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(110))
        ) {
            if (pendingBackup != null) {
                ConfirmBackupRestoreDialog(
                    preview = pendingBackup,
                    focusedIndex = uiState.pendingBackupRestoreFocusedIndex,
                    accent = accent,
                    onConfirm = { onEvent(SettingsUiEvent.ConfirmBackupRestore) },
                    onDismiss = { onEvent(SettingsUiEvent.DismissBackupRestore) }
                )
            }
        }

        val pendingResetRow = uiState.pendingFolderResetRow
        AnimatedVisibility(
            visible = pendingResetRow != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            if (pendingResetRow != null) {
                ConfirmFolderResetDialog(
                    row = pendingResetRow,
                    uiState = uiState,
                    focusedIndex = uiState.pendingFolderResetFocusedIndex,
                    onConfirm = { onEvent(SettingsUiEvent.ConfirmFolderReset) },
                    onDismiss = { onEvent(SettingsUiEvent.DismissFolderReset) }
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupedSectionCard(
    section: SettingsSubSection,
    rowPresentations: Map<SettingsRow, SettingsRowPresentation>,
    focusedRow: SettingsRow?,
    accent: Color,
    onEvent: (SettingsUiEvent) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val cardShape = RoundedCornerShape(14.dp)
    val containsFocus = focusedRow != null && focusedRow in section.rows

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_subsection_${section.id.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Section Eyebrow Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = resolveSettingsSubSectionIcon(section.id),
                contentDescription = null,
                tint = if (containsFocus) accent else accent.copy(alpha = 0.78f),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = section.title.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    letterSpacing = 1.15.sp
                ),
                color = if (containsFocus) accent else LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Jewel-Glass Section Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(theme.cardSurface)
                .border(
                    width = 1.dp,
                    color = if (containsFocus) accent.copy(alpha = 0.36f) else theme.glassBorder,
                    shape = cardShape
                )
        ) {
            section.rows.forEachIndexed { idx, row ->
                val presentation = rowPresentations[row]
                if (presentation != null) {
                    SettingsGlassOptionRow(
                        presentation = presentation,
                        focused = focusedRow == row,
                        accent = accent,
                        onActivate = { onEvent(SettingsUiEvent.ActivateRow(row)) },
                        onStep = { forward -> onEvent(SettingsUiEvent.StepRow(row, forward)) },
                        onResetCustomFolder = { onEvent(SettingsUiEvent.RequestResetCustomFolder(row)) }
                    )
                    if (idx < section.rows.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 56.dp, end = 14.dp)
                                .height(1.dp)
                                .background(theme.glassBorder.copy(alpha = 0.45f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGlassOptionRow(
    presentation: SettingsRowPresentation,
    focused: Boolean,
    accent: Color,
    onActivate: () -> Unit,
    onStep: (Boolean) -> Unit,
    onResetCustomFolder: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val animDurationMs = if (reduceMotion) 0 else 150
    val focusProgress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsGlassRowFocus_${presentation.row.name}"
    )

    val rowBgAlpha = (if (theme.isOled) 0.16f else 0.12f) * focusProgress
    val capsuleShape = ConsolePlateShapes.Control
    val capsuleFill = theme.cardSurfaceStrong
    val capsuleBorderColor = if (focused) accent else LauncherColors.TextPrimary.copy(alpha = 0.20f)
    val capsuleBorderWidth = if (focused) 1.5.dp else 1.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (rowBgAlpha > 0.004f) accent.copy(alpha = rowBgAlpha) else Color.Transparent)
            .consoleClickable(onClick = onActivate)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("settings_row_${presentation.row.name.lowercase()}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Leading 32dp Semantic Icon Plate
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    if (focused) accent.copy(alpha = 0.24f) else accent.copy(alpha = 0.11f)
                )
                .border(
                    width = 1.dp,
                    color = if (focused) accent.copy(alpha = 0.72f) else accent.copy(alpha = 0.24f),
                    shape = RoundedCornerShape(9.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = resolveSettingsRowIcon(presentation.iconKey),
                contentDescription = null,
                tint = if (focused) Color.White else accent,
                modifier = Modifier.size(17.dp)
            )
        }

        // Fixed Single-Line Title + Optional Muted Subtitle / Inline Progress
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = presentation.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 13.8.sp,
                    fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.SemiBold
                ),
                color = if (focused) Color.White else LauncherColors.TextPrimary.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val inlineProgress = (presentation.control as? SettingsControlKind.Stepper)?.inlineProgress
            if (inlineProgress != null) {
                ConsoleSegmentedBar(
                    progress = inlineProgress,
                    accentColor = if (focused) accent else accent.copy(alpha = 0.65f),
                    segments = 14,
                    height = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .padding(top = 2.dp)
                )
            } else if (!presentation.subtitle.isNullOrBlank()) {
                Text(
                    text = presentation.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.2.sp,
                        lineHeight = 14.sp
                    ),
                    color = if (focused) {
                        LauncherColors.TextSecondary.copy(alpha = 0.94f)
                    } else {
                        LauncherColors.TextMuted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (presentation.hasCustomFolderOverride) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .consoleClickable(onClick = onResetCustomFolder)
                    .testTag("settings_reset_custom_folder_${presentation.row.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(capsuleShape)
                        .background(LauncherColors.AccentAmber.copy(alpha = 0.14f))
                        .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.58f), capsuleShape)
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ControllerGlyph(
                        button = "X",
                        actionLabel = "Reset",
                        tint = LauncherColors.AccentAmber
                    )
                }
            }
        }

        // Right-Aligned Uniform Control Capsule
        when (val control = presentation.control) {
            is SettingsControlKind.Toggle -> {
                val onTextColor = theme.onAccentColor(accent)
                val fillColor = if (control.checked) accent else capsuleFill
                val strokeColor = when {
                    focused && control.checked -> Color.White.copy(alpha = 0.90f)
                    focused -> accent
                    control.checked -> accent
                    else -> LauncherColors.TextPrimary.copy(alpha = 0.20f)
                }
                Box(
                    modifier = Modifier
                        .width(SETTINGS_CONTROL_CAPSULE_WIDTH)
                        .height(32.dp)
                        .clip(capsuleShape)
                        .background(fillColor)
                        .border(capsuleBorderWidth, strokeColor, capsuleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (control.checked) "ON" else "OFF",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        ),
                        color = if (control.checked) onTextColor else LauncherColors.TextMuted,
                        maxLines = 1
                    )
                }
            }

            is SettingsControlKind.Stepper -> {
                val arrowColor = if (focused) accent else LauncherColors.TextMuted.copy(alpha = 0.72f)
                Row(
                    modifier = Modifier
                        .width(SETTINGS_CONTROL_CAPSULE_WIDTH)
                        .heightIn(min = 32.dp)
                        .clip(capsuleShape)
                        .background(capsuleFill)
                        .border(capsuleBorderWidth, capsuleBorderColor, capsuleShape),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(30.dp)
                            .height(32.dp)
                            .consoleClickable { onStep(false) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "◄",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = arrowColor
                        )
                    }
                    Text(
                        text = control.valueLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 11.2.sp,
                            fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.SemiBold
                        ),
                        color = if (focused) Color.White else LauncherColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(30.dp)
                            .height(32.dp)
                            .consoleClickable { onStep(true) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "►",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = arrowColor
                        )
                    }
                }
            }

            is SettingsControlKind.ModalOrAction -> {
                val badgeTint = when {
                    control.isHighlighted -> accent
                    else -> LauncherColors.TextPrimary
                }
                Row(
                    modifier = Modifier
                        .width(SETTINGS_CONTROL_CAPSULE_WIDTH)
                        .height(32.dp)
                        .clip(capsuleShape)
                        .background(
                            if (control.isHighlighted) accent.copy(alpha = 0.14f) else capsuleFill
                        )
                        .border(
                            width = capsuleBorderWidth,
                            color = if (control.isHighlighted && !focused) accent.copy(alpha = 0.45f) else capsuleBorderColor,
                            shape = capsuleShape
                        )
                        .padding(start = 10.dp, end = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = control.badgeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = if (control.useMonoFont) CollectorHudMonoFontFamily else CollectorDisplayFontFamily,
                            fontSize = 11.2.sp,
                            fontWeight = if (focused || control.isHighlighted) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (focused) Color.White else badgeTint.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = if (focused) accent else LauncherColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsBottomDescriptionDock(
    presentation: SettingsRowPresentation,
    isContentFocused: Boolean,
    selectedCategory: SettingsCategory,
    accent: Color,
    reserveFloatingPromptsSpace: Boolean
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.cardSurfaceStrong)
            .navigationBarsPadding()
            .testTag("settings_bottom_description_dock")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accent.copy(alpha = 0.55f),
                            theme.glassBorder,
                            accent.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 7.dp,
                    bottom = if (reserveFloatingPromptsSpace) 34.dp else 9.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isContentFocused) {
                        resolveSettingsRowIcon(presentation.iconKey)
                    } else {
                        resolveSettingsCategoryIcon(selectedCategory)
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }

            Crossfade(
                targetState = if (isContentFocused) {
                    presentation.title to presentation.bottomDescription
                } else {
                    selectedCategory.label to "Press ► or A to customize ${selectedCategory.label.lowercase()} options, LB/RB to switch categories, or Y to search all settings."
                },
                animationSpec = tween(if (reduceMotion) 0 else 120),
                modifier = Modifier.weight(1f),
                label = "settingsBottomDescriptionCrossfade"
            ) { (title, desc) ->
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title.uppercase(),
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
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp
                        ),
                        color = LauncherColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmulatorsReadinessBannerCard(
    installedCount: Int,
    totalCount: Int,
    retroArchLabel: String?,
    optimizationMode: EmulatorOptimizationMode,
    accent: Color,
    onOpenManager: () -> Unit,
    onOptimizeMode: (EmulatorOptimizationMode) -> Unit
) {
    val theme = LocalConsoleTheme.current
    val missingCount = (totalCount - installedCount).coerceAtLeast(0)
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(theme.cardSurface)
            .border(1.dp, accent.copy(alpha = 0.32f), shape)
            .consoleClickable(onClick = onOpenManager)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("settings_emulators_summary_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "SYSTEM READINESS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 9.5.sp
                        ),
                        color = LauncherColors.TextMuted
                    )
                    Text(
                        text = "$installedCount Ready • $missingCount Missing",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = if (installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                    )
                }
                if (!retroArchLabel.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "RETROARCH",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = LauncherColors.TextMuted
                        )
                        Text(
                            text = retroArchLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmulatorOptimizationMode.entries.forEach { mode ->
                    val selected = optimizationMode == mode
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) accent.copy(alpha = 0.22f) else theme.cardSurfaceStrong)
                            .border(
                                width = 1.dp,
                                color = if (selected) accent else theme.glassBorder,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .consoleClickable { onOptimizeMode(mode) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("settings_emulators_preset_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (selected) Color.White else LauncherColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsInteractiveVersionCard(
    uiState: SettingsUiState,
    accent: Color,
    onTap: () -> Unit
) {
    val dragShape = RoundedCornerShape(14.dp)
    val devUnlocked = uiState.preferences.isDeveloperTabVisible
    val tapCount = uiState.developerUnlockTapCount
    val remaining = (5 - tapCount).coerceAtLeast(0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(dragShape)
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.30f), dragShape)
            .consoleClickable(onClick = onTap)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("settings_system_arcds_brand_card"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArcDsWordmark(
            showTagline = true,
            emblemSize = 32.dp,
            titleSize = 19.sp
        )

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "v${uiState.versionName} (${uiState.versionCode})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = when {
                    devUnlocked -> "Developer Tab Active"
                    tapCount in 1..4 -> "$remaining tap${if (remaining == 1) "" else "s"} to unlock Developer"
                    else -> uiState.deviceCapabilities.displayLabel
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = when {
                    devUnlocked -> LauncherColors.StatusGreen
                    tapCount in 1..4 -> LauncherColors.AccentAmber
                    else -> LauncherColors.TextMuted
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeveloperCategorySummaryCard(
    uiState: SettingsUiState,
    accent: Color,
    onOpenDiagnostics: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
    val issueCount = uiState.developerLogs.size
    val perf = uiState.performanceSnapshot.latest
    val health = perf?.health ?: PerformanceHealthStatus.OPTIMAL
    val healthColor = when {
        crashCount > 0 || health == PerformanceHealthStatus.HIGH -> LauncherColors.StatusRed
        health == PerformanceHealthStatus.ELEVATED || issueCount > 0 -> LauncherColors.AccentAmber
        else -> LauncherColors.StatusGreen
    }
    val statusHeadline = when {
        crashCount > 0 -> "$crashCount Crash${if (crashCount == 1) "" else "es"}"
        issueCount > 0 -> "$issueCount Issue${if (issueCount == 1) "" else "s"}"
        else -> health.label
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(theme.cardSurface)
            .border(1.dp, theme.glassBorder, RoundedCornerShape(14.dp))
            .consoleClickable(onClick = onOpenDiagnostics)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("settings_developer_summary_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "HEALTH & LOGS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = "$statusHeadline • $issueCount Logged",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = healthColor
                )
            }
            Text(
                text = uiState.developerLogFolderDisplay,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                color = LauncherColors.TextMuted
            )
        }
        Text(
            text = if (perf != null) {
                "RAM ${perf.totalPssMb.toInt()} MB • CPU ${perf.cpuCoreUsagePercent.toInt()}% • Jank ${perf.jankPercent.toInt()}% • ${perf.estimatedFps.toInt()} FPS"
            } else {
                "Collecting live telemetry sample…"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = CollectorHudMonoFontFamily),
            color = accent
        )
    }
}
