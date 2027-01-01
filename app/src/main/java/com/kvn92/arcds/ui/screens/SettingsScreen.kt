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

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    subPageCommands: SharedFlow<ControllerCommand> = remember { MutableSharedFlow() },
    showFloatingPrompts: Boolean = true
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isRailExpanded = uiState.paneFocus == SettingsPaneFocus.RAIL
    val hasDualScreen = uiState.hasDualScreen

    val visibleCategories = uiState.visibleCategories
    val visibleSections = uiState.visibleSections
    val rowPresentations = uiState.rowPresentations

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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        ) {
            val expandedRailWidth = maxWidth * 0.27f
            val collapsedRailWidth = maxOf(maxWidth * 0.088f, 52.dp)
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
            val railSurfaceBrush = remember(theme.cardSurfaceStrong, theme.isOled, theme.isLight) {
                when {
                    theme.isOled -> Brush.horizontalGradient(
                        listOf(Color(0xFF000000).copy(alpha = 0.86f), Color(0xFF06090F).copy(alpha = 0.72f))
                    )
                    theme.isLight -> Brush.horizontalGradient(
                        listOf(Color(0xF5F8FAFC), Color(0xEEF1F5F9))
                    )
                    else -> Brush.horizontalGradient(
                        listOf(theme.glassSurfaceStrong.copy(alpha = 0.74f), theme.glassSurfaceStrong.copy(alpha = 0.44f))
                    )
                }
            }

            val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
            val highPerfAlert = uiState.performanceSnapshot.latest?.health == PerformanceHealthStatus.HIGH

            Row(modifier = Modifier.fillMaxSize()) {
                // Full-height top-to-bottom 14dp curved left rail with title integrated inside top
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
                            .padding(top = 12.dp, bottom = 10.dp)
                            .testTag("settings_category_rail")
                    ) {
                        // Title docked cleanly inside top of curved rail
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 16.dp, bottom = 8.dp),
                            contentAlignment = if (isRailExpanded) Alignment.CenterStart else Alignment.Center
                        ) {
                            if (expandedContentAlpha > 0.08f) {
                                Text(
                                    text = "SETTINGS",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.6.sp
                                    ),
                                    color = theme.textStrong,
                                    maxLines = 1,
                                    modifier = Modifier.graphicsLayer { alpha = expandedContentAlpha }
                                )
                            } else {
                                Text(
                                    text = "S",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = accent
                                )
                            }
                        }
                        com.kvn92.arcds.ui.components.ConsoleHairlineDivider(insetStart = 10.dp, insetEnd = 16.dp)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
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
                                                        0.0f to accent.copy(alpha = (if (theme.isLight) 0.18f else 0.30f) * highlightAlpha),
                                                        0.55f to accent.copy(alpha = 0.08f * highlightAlpha),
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
                                                .height(22.dp)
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
                                                        tint = if (highlighted) theme.textStrong else theme.textSecondary.copy(alpha = 0.72f),
                                                        modifier = Modifier.size(iconSize)
                                                    )
                                                    Text(
                                                        text = category.label,
                                                        style = LauncherMenuTypography.labelStyle(
                                                            focusProgress = expandedPopProgress,
                                                            highlighted = highlighted
                                                        ),
                                                        color = if (highlighted) theme.textStrong else theme.textSecondary.copy(alpha = 0.76f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Clip,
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
                                                tint = if (highlighted) accent else theme.textSecondary.copy(alpha = 0.56f),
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
                }

                // Right Content Pane: Box-Free, Zero-Cutoff Hairline-Divided Open List
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = rightPaneAlpha }
                ) {
                    // Unboxed compact header row: active category title + readiness alert + [Y] Search
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.selectedCategory.label,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = theme.textStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                            uiState.displayState.readinessMessage?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LauncherColors.AccentAmber,
                                    maxLines = 2
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .consoleClickable { onEvent(SettingsUiEvent.OpenSearch) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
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
                                color = theme.textPrimary
                            )
                            ControllerGlyph(button = "Y", tint = accent, scale = 0.76f)
                        }
                    }
                    com.kvn92.arcds.ui.components.ConsoleHairlineDivider(insetStart = 18.dp, insetEnd = 18.dp)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LazyColumn(
                            state = contentListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("settings_content_pane"),
                            contentPadding = PaddingValues(
                                start = 10.dp,
                                end = 18.dp,
                                top = 4.dp,
                                bottom = if (showFloatingPrompts) 42.dp else 18.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            bottomPadding = if (showFloatingPrompts) 36.dp else 10.dp,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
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
                isBusy = uiState.rommLoginBusy,
                statusError = uiState.rommLoginError,
                failedSlots = uiState.rommLoginFailedSlots,
                errorFocusSlot = uiState.rommLoginFocusSlot,
                errorPulse = uiState.rommLoginErrorPulse,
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
                isBusy = uiState.raLoginBusy,
                statusError = uiState.raLoginError,
                failedSlots = uiState.raLoginFailedSlots,
                errorFocusSlot = uiState.raLoginFocusSlot,
                errorPulse = uiState.raLoginErrorPulse,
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
                scrapeVideoPreviews = uiState.preferences.launchBoxScraperConfig.videoPreview,
                onToggleVideoPreviews = {
                    val cfg = uiState.preferences.launchBoxScraperConfig
                    onEvent(SettingsUiEvent.UpdateLaunchBoxConfig(cfg.copy(videoPreview = !cfg.videoPreview)))
                },
                onStartQueue = { onEvent(SettingsUiEvent.StartScrapeQueue(it)) },
                onCancelQueue = { onEvent(SettingsUiEvent.CancelScrapeQueue) },
                onDismiss = { onEvent(SettingsUiEvent.DismissScrapeQueueModal) },
                onOpenLaunchBoxOptions = { onEvent(SettingsUiEvent.OpenLaunchBoxOptionsModal) },
                subPageCommands = subPageCommands,
                onHapticTick = { onEvent(SettingsUiEvent.SubPageHapticTick) },
                onHapticConfirm = { onEvent(SettingsUiEvent.SubPageHapticConfirm) },
                onHapticBoundary = { onEvent(SettingsUiEvent.SubPageHapticBoundary) }
            )
        }

        AnimatedVisibility(
            visible = uiState.showLaunchBoxOptionsModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            com.kvn92.arcds.ui.components.LaunchBoxScraperOptionsModal(
                config = uiState.preferences.launchBoxScraperConfig,
                lastSyncEpochMs = uiState.preferences.launchBoxLastSyncEpochMs,
                indexedGamesCount = uiState.preferences.launchBoxIndexedGamesCount,
                queueState = uiState.scrapeQueueState,
                onUpdateConfig = { onEvent(SettingsUiEvent.UpdateLaunchBoxConfig(it)) },
                onSyncCatalogNow = { onEvent(SettingsUiEvent.SyncLaunchBoxCatalogNow) },
                onDismiss = { onEvent(SettingsUiEvent.DismissLaunchBoxOptionsModal) },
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
    val containsFocus = focusedRow != null && focusedRow in section.rows

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("settings_subsection_${section.id.name.lowercase()}")
    ) {
        // Light uppercase section eyebrow header (zero card container!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = section.title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    letterSpacing = 1.2.sp
                ),
                color = if (containsFocus) accent else accent.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }

        section.rows.forEach { row ->
            val presentation = rowPresentations[row]
            if (presentation != null) {
                SettingsOpenOptionRow(
                    presentation = presentation,
                    focused = focusedRow == row,
                    accent = accent,
                    onActivate = { onEvent(SettingsUiEvent.ActivateRow(row)) },
                    onStep = { forward -> onEvent(SettingsUiEvent.StepRow(row, forward)) },
                    onResetCustomFolder = { onEvent(SettingsUiEvent.RequestResetCustomFolder(row)) }
                )
            }
        }
    }
}

@Composable
private fun SettingsOpenOptionRow(
    presentation: SettingsRowPresentation,
    focused: Boolean,
    accent: Color,
    onActivate: () -> Unit,
    onStep: (Boolean) -> Unit,
    onResetCustomFolder: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val inlineProgress = (presentation.control as? SettingsControlKind.Stepper)?.inlineProgress
    val isPathRow = presentation.row == SettingsRow.ROM_FOLDER ||
        presentation.row == SettingsRow.SECONDARY_ROM_FOLDER ||
        presentation.row == SettingsRow.ARTWORK_FOLDER
    val secondaryText = when {
        focused -> presentation.bottomDescription
        isPathRow -> presentation.subtitle
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_row_${presentation.row.name.lowercase()}")
    ) {
        com.kvn92.arcds.ui.components.ConsoleOpenOptionRow(
            title = presentation.title,
            description = secondaryText,
            alwaysShowSecondary = isPathRow && !presentation.subtitle.isNullOrBlank(),
            icon = resolveSettingsRowIcon(presentation.iconKey),
            accentColor = accent,
            isFocused = focused,
            onClick = onActivate,
            showDivider = inlineProgress == null,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (presentation.hasCustomFolderOverride) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .consoleClickable(onClick = onResetCustomFolder)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("settings_reset_custom_folder_${presentation.row.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            ControllerGlyph(
                                button = "X",
                                actionLabel = "Reset",
                                tint = LauncherColors.AccentAmber,
                                scale = 0.78f
                            )
                        }
                    }

                    when (val control = presentation.control) {
                        is SettingsControlKind.Toggle -> {
                            com.kvn92.arcds.ui.components.ConsoleMechanicalSwitch(
                                checked = control.checked,
                                accentColor = accent,
                                compact = false
                            )
                        }

                        is SettingsControlKind.Stepper -> {
                            com.kvn92.arcds.ui.components.ConsoleValueStepper(
                                valueText = control.valueLabel,
                                focused = focused,
                                accentColor = accent,
                                onStepPrev = { onStep(false) },
                                onStepNext = { onStep(true) }
                            )
                        }

                        is SettingsControlKind.ModalOrAction -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = control.badgeLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = if (control.useMonoFont) CollectorHudMonoFontFamily else CollectorDisplayFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (focused || control.isHighlighted) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = when {
                                        focused -> theme.textStrong
                                        control.isHighlighted -> accent
                                        else -> theme.textSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = if (focused) accent else theme.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        )
        if (inlineProgress != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 47.dp, end = 16.dp, bottom = 8.dp)
            ) {
                ConsoleSegmentedBar(
                    progress = inlineProgress,
                    accentColor = if (focused) accent else accent.copy(alpha = 0.65f),
                    segments = 14,
                    height = 5.dp,
                    modifier = Modifier.fillMaxWidth(0.55f)
                )
            }
            com.kvn92.arcds.ui.components.ConsoleHairlineDivider(insetStart = 47.dp)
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .consoleClickable(onClick = onOpenManager)
            .padding(horizontal = 12.dp, vertical = 10.dp)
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
                        color = theme.textMuted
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
                            color = theme.textMuted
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmulatorOptimizationMode.entries.forEach { mode ->
                    val selected = optimizationMode == mode
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .consoleClickable { onOptimizeMode(mode) }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("settings_emulators_preset_${mode.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (selected) theme.textStrong else theme.textMuted
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .width(if (selected) 28.dp else 0.dp)
                                .height(2.dp)
                                .background(if (selected) accent else Color.Transparent)
                        )
                    }
                }
            }
        }
        com.kvn92.arcds.ui.components.ConsoleHairlineDivider()
    }
}

@Composable
private fun SettingsInteractiveVersionCard(
    uiState: SettingsUiState,
    accent: Color,
    onTap: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val devUnlocked = uiState.preferences.isDeveloperTabVisible
    val tapCount = uiState.developerUnlockTapCount
    val remaining = (5 - tapCount).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        com.kvn92.arcds.ui.components.ConsoleHairlineDivider(insetStart = 12.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .consoleClickable(onClick = onTap)
                .padding(horizontal = 12.dp, vertical = 12.dp)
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
                        else -> theme.textMuted
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
            }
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
            .consoleClickable(onClick = onOpenDiagnostics)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("settings_developer_summary_card"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        com.kvn92.arcds.ui.components.ConsoleHairlineDivider()
        Spacer(modifier = Modifier.height(4.dp))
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
                    color = theme.textMuted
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
                color = theme.textMuted,
                maxLines = 2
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

