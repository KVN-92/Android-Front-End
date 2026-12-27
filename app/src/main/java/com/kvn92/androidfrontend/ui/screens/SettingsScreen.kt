package com.kvn92.androidfrontend.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.DeveloperLogEntry
import com.kvn92.androidfrontend.data.model.DeveloperLogSeverity
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.PerformanceHealthStatus
import com.kvn92.androidfrontend.data.model.RomDownloadTarget
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.model.SettingsPaneFocus
import com.kvn92.androidfrontend.data.model.UiSoundPack
import com.kvn92.androidfrontend.data.remote.impl.ScreenScraperJsonParser
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsoleDarkTextField
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.androidfrontend.ui.components.ConsoleMechanicalSwitch
import com.kvn92.androidfrontend.ui.components.ConsoleModalFrame
import com.kvn92.androidfrontend.ui.components.ConsoleScrollStateScrollbar
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.ConsoleValueStepper
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.ControllerLegendBar
import com.kvn92.androidfrontend.ui.components.ArtworkCreditsDialog
import com.kvn92.androidfrontend.ui.components.CustomWallpaperModal
import com.kvn92.androidfrontend.ui.components.DeveloperLogsDialog
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.SaveFoldersModal
import com.kvn92.androidfrontend.ui.components.ScraperQueueModal
import com.kvn92.androidfrontend.ui.components.SlidingCenterRailRowLayout
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.XboxCurvedBladeShape
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.components.drawRightCurvedHighlight
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.EmulatorFilterTab
import com.kvn92.androidfrontend.viewmodel.EmulatorOptionUi
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsSubSection
import com.kvn92.androidfrontend.viewmodel.SettingsSubSectionId
import com.kvn92.androidfrontend.viewmodel.SettingsUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

private val SETTINGS_CONTROL_BOX_WIDTH = 152.dp

private sealed interface SettingsPaneItem {
    val key: String

    data class SectionHeader(
        val section: SettingsSubSection,
        val isFirst: Boolean
    ) : SettingsPaneItem {
        override val key: String = "header_${section.id.name}"
    }

    data class OptionRow(
        val row: SettingsRow
    ) : SettingsPaneItem {
        override val key: String = "row_${row.name}"
    }
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onActivateRow: (SettingsRow) -> Unit,
    onResetCustomFolder: (SettingsRow) -> Unit = {},
    onConfirmFolderReset: () -> Unit = {},
    onDismissFolderReset: () -> Unit = {},
    onCycleEmulator: (String) -> Unit,
    onDismissEmulatorDialog: () -> Unit,
    onOpenCustomEmulatorDialog: () -> Unit = {},
    onDismissCustomEmulatorDialog: () -> Unit = {},
    onSaveCustomEmulator: (
        consoleId: String,
        displayName: String,
        packageName: String,
        activityName: String,
        launchAction: String,
        uriExtraKey: String,
        setAsDefault: Boolean
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteCustomEmulator: (String) -> Unit = {},
    onSaveScreenScraperConfig: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onDismissScreenScraperDialog: () -> Unit = {},
    onSaveSteamGridKey: (String) -> Unit,
    onDismissSteamGridKeyDialog: () -> Unit,
    onSaveRommConfig: (String, String, String, String, com.kvn92.androidfrontend.data.model.RommAuthMode) -> Unit,
    onDismissRommDialog: () -> Unit,
    onSaveRaConfig: (String, String) -> Unit,
    onDismissRaDialog: () -> Unit,
    onStartScrapeQueue: (ScrapeQueueMode) -> Unit = {},
    onCancelScrapeQueue: () -> Unit = {},
    onDismissScrapeQueueModal: () -> Unit = {},
    onAddSaveFolder: () -> Unit = {},
    onRemoveSaveFolder: (String) -> Unit = {},
    onToggleBundleSavesWithBackup: () -> Unit = {},
    onExportSaveSnapshot: () -> Unit = {},
    onRestoreSaveSnapshot: () -> Unit = {},
    onDismissSaveFoldersModal: () -> Unit = {},
    onPickCustomWallpaper: () -> Unit = {},
    onClearCustomWallpaper: () -> Unit = {},
    onDismissWallpaperModal: () -> Unit = {},
    onDismissCreditsModal: () -> Unit = {},
    onCopyDeveloperLogEntry: (DeveloperLogEntry) -> Unit = {},
    onCopyAllDeveloperLogs: () -> Unit = {},
    onCopyPerformanceReport: () -> Unit = {},
    onExportDeveloperLogs: () -> Unit = {},
    onClearDeveloperLogs: () -> Unit = {},
    onDismissDeveloperLogsModal: () -> Unit = {},
    modifier: Modifier = Modifier,
    onSelectCategory: (SettingsCategory, Boolean) -> Unit = { _, _ -> },
    onStepRow: (SettingsRow, Boolean) -> Unit = { _, _ -> },
    onSelectEmulatorFilterTab: (EmulatorFilterTab) -> Unit = {},
    onCycleEmulatorDirection: (String, Boolean) -> Unit = { consoleId, _ -> onCycleEmulator(consoleId) },
    onFocusEmulatorConsole: (Int, Boolean) -> Unit = { _, _ -> },
    onSelectEmulatorProfile: (String, String) -> Unit = { _, _ -> },
    onOptimizeEmulatorMode: (EmulatorOptimizationMode) -> Unit = {},
    onRefreshObtainiumPack: () -> Unit = {},
    onGetEmulatorOption: (EmulatorOptionUi) -> Unit = {},
    onGetRetroArch: () -> Unit = {},
    onRemoveCustomEmulator: (consoleId: String, profileId: String) -> Unit = { _, _ -> },
    onOpenAppPickerForConsole: (String) -> Unit = {},
    onDismissAppPicker: () -> Unit = {},
    onAssignInstalledAppAsEmulator: (consoleId: String, app: InstalledAppInfo) -> Unit = { _, _ -> },
    subPageCommands: SharedFlow<ControllerCommand> = remember { MutableSharedFlow() },
    onSubPageHapticTick: () -> Unit = {},
    onSubPageHapticConfirm: () -> Unit = {},
    onSubPageHapticBoundary: () -> Unit = {},
    showFloatingPrompts: Boolean = true
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val isRailExpanded = uiState.paneFocus == SettingsPaneFocus.RAIL
    val hasRemovableSdCard = uiState.storageState.hasRemovableSdCard
    val paneItems = remember(uiState.selectedCategory, hasRemovableSdCard) {
        val visibleSections = uiState.selectedCategory.visibleSections(hasRemovableSdCard)
        val showHeaders = visibleSections.size > 1
        buildList {
            visibleSections.forEachIndexed { sectionIndex, section ->
                if (showHeaders) {
                    add(SettingsPaneItem.SectionHeader(section = section, isFirst = sectionIndex == 0))
                }
                section.rows.forEach { row ->
                    add(SettingsPaneItem.OptionRow(row = row))
                }
            }
        }
    }
    val focusedItemIdx = paneItems.indexOfFirst { item ->
        item is SettingsPaneItem.OptionRow && item.row == uiState.focusedRow
    }.coerceAtLeast(0)
    val hasSectionHeader = paneItems.firstOrNull() is SettingsPaneItem.SectionHeader
    val scrollTargetIdx = if (hasSectionHeader && focusedItemIdx == 1) 0 else focusedItemIdx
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
    val animDurationMs = if (reduceMotion) 0 else 200

    val expandedContentAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRailExpandedAlpha"
    )
    val rightPaneAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 0.52f else 1f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRightPaneAlpha"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StylizedPageTitle(
                    title = "Settings",
                    accentColor = accent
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

            // Borderless Two-Pane Console System Menu (flush left & extending to bottom screen edge)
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
                    label = "settingsRailWidth"
                )
                val railCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = 14.dp) }
                val railEdgeFocus by animateFloatAsState(
                    targetValue = if (isRailExpanded) 1f else 0f,
                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                    label = "settingsRailEdgeFocus"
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

                val railScrollState = rememberScrollState()
                val railItemBounds = remember { mutableStateMapOf<SettingsCategory, Pair<Float, Float>>() }
                var railViewportHeightPx by remember { mutableIntStateOf(0) }
                LaunchedEffect(uiState.selectedCategory, isRailExpanded, railViewportHeightPx) {
                    val bounds = railItemBounds[uiState.selectedCategory] ?: return@LaunchedEffect
                    if (railViewportHeightPx <= 0 || railScrollState.maxValue <= 0) return@LaunchedEffect
                    val target = ((bounds.first + bounds.second) * 0.5f - railViewportHeightPx * 0.5f)
                        .toInt()
                        .coerceIn(0, railScrollState.maxValue)
                    if (reduceMotion) {
                        railScrollState.scrollTo(target)
                    } else {
                        railScrollState.animateScrollTo(target)
                    }
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Categories Rail: blade-style slight curved border, vertically centered when all 10 fit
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
                            .onGloballyPositioned { railViewportHeightPx = it.size.height }
                            .testTag("settings_rail_divider")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(railScrollState)
                                .padding(
                                    top = 4.dp,
                                    bottom = if (showFloatingPrompts) 36.dp else 12.dp
                                )
                                .testTag("settings_category_rail"),
                            verticalArrangement = Arrangement.spacedBy(
                                space = 2.dp,
                                alignment = Alignment.CenterVertically
                            )
                        ) {
                            SettingsCategory.entries.forEach { category ->
                                val interactionSource = remember { MutableInteractionSource() }
                                val isHovered by interactionSource.collectIsHoveredAsState()
                                val selected = category == uiState.selectedCategory
                                val highlighted = selected || isHovered
                                val statusChip: Pair<String, Color>? = when (category) {
                                    SettingsCategory.EMULATORS -> "$installedEmulatorsCount/$totalEmulatorsCount" to
                                        if (installedEmulatorsCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                                    SettingsCategory.SYSTEM_UPDATES -> when {
                                        uiState.hasAppUpdateAvailable -> "UPD" to LauncherColors.StatusGreen
                                        !uiState.permissionsReadiness.allEssentialGranted && missingPermsCount > 0 ->
                                            "${missingPermsCount}!" to LauncherColors.AccentAmber
                                        else -> null
                                    }
                                    SettingsCategory.DEVELOPER -> {
                                        val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
                                        val highPerf = uiState.performanceSnapshot.latest?.health == PerformanceHealthStatus.HIGH
                                        when {
                                            crashCount > 0 -> "${crashCount}!" to LauncherColors.StatusRed
                                            highPerf -> "HI" to LauncherColors.StatusRed
                                            uiState.developerLogs.isNotEmpty() -> "${uiState.developerLogs.size}" to LauncherColors.AccentAmber
                                            else -> null
                                        }
                                    }
                                    else -> null
                                }
                                val showConnectedDot = category == SettingsCategory.ONLINE_SERVICES && hasOnlineServiceConnected

                                val popAnimMs = if (reduceMotion) 0 else 200
                                val expandedPopProgress by animateFloatAsState(
                                    targetValue = if ((selected || isHovered) && isRailExpanded) 1f else 0f,
                                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryPop_${category.name}"
                                )
                                val highlightAlpha by animateFloatAsState(
                                    targetValue = when {
                                        (selected && isRailExpanded) || isHovered -> 1f
                                        selected -> 0.72f
                                        else -> 0f
                                    },
                                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryHighlight_${category.name}"
                                )
                                val targetIconSize = when {
                                    isRailExpanded -> (16f + 3.5f * expandedPopProgress).dp
                                    highlighted -> 24.dp
                                    else -> 20.dp
                                }
                                val iconSize by animateDpAsState(
                                    targetValue = targetIconSize,
                                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryIconSize_${category.name}"
                                )
                                val labelFontSize = (12.5f + 2f * expandedPopProgress).sp

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 34.dp)
                                        .onGloballyPositioned { coords ->
                                            val top = coords.positionInParent().y
                                            railItemBounds[category] = top to (top + coords.size.height)
                                        }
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
                                        .consoleClickable(
                                            onClick = {
                                                // In 30% expanded mode: tap selects & enters (or opens Emulators directly).
                                                // In 10% collapsed mode: tap selects & expands menu back to 30%.
                                                onSelectCategory(category, isRailExpanded)
                                            }
                                        )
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
                                                .padding(start = 14.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
                                            trailingGap = 6.dp,
                                            mainContent = {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = settingsCategoryIcon(category),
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
                                                if (statusChip != null) {
                                                    Text(
                                                        text = statusChip.first,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = CollectorHudMonoFontFamily,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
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
                                                .padding(end = 5.dp, top = 4.dp, bottom = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = settingsCategoryIcon(category),
                                                contentDescription = category.label,
                                                tint = if (highlighted) accent else LauncherColors.TextSecondary.copy(alpha = 0.56f),
                                                modifier = Modifier.size(iconSize)
                                            )
                                            if (category == SettingsCategory.SYSTEM_UPDATES && uiState.hasAppUpdateAvailable) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusGreen)
                                                )
                                            } else if (category == SettingsCategory.ONLINE_SERVICES && hasOnlineServiceConnected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusGreen)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isRailExpanded) {
                            ConsoleScrollStateScrollbar(
                                state = railScrollState,
                                accentColor = accent,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 14.dp)
                            )
                        }
                    }

                    // Right Content Pane (sits cleanly beside the curved rail border, slim expandable rows + 152dp aligned control boxes)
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
                                top = 2.dp,
                                bottom = if (showFloatingPrompts) 52.dp else 28.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            items(paneItems, key = { it.key }) { item ->
                                when (item) {
                                    is SettingsPaneItem.SectionHeader -> {
                                        SettingsSubCategoryHeader(
                                            section = item.section,
                                            isFirst = item.isFirst,
                                            accent = accent
                                        )
                                    }
                                    is SettingsPaneItem.OptionRow -> {
                                        val isRowFocused = uiState.paneFocus == SettingsPaneFocus.CONTENT &&
                                            uiState.focusedRow == item.row
                                        SettingsOptionRow(
                                            row = item.row,
                                            uiState = uiState,
                                            focused = isRowFocused,
                                            accent = accent,
                                            onActivate = { onActivateRow(item.row) },
                                            onStep = { forward -> onStepRow(item.row, forward) },
                                            onResetCustomFolder = { onResetCustomFolder(item.row) }
                                        )
                                    }
                                }
                            }
                            if (uiState.selectedCategory == SettingsCategory.EMULATORS) {
                                item(key = "emulators_live_summary_card") {
                                    EmulatorsCategorySummaryCard(
                                        installedCount = installedEmulatorsCount,
                                        totalCount = totalEmulatorsCount,
                                        retroArchLabel = uiState.detectedRetroArchBuild?.label,
                                        accent = accent,
                                        onOpenManager = { onActivateRow(SettingsRow.EMULATOR_PROFILES) }
                                    )
                                }
                            }
                        }

                        ConsoleLazyColumnScrollbar(
                            state = contentListState,
                            accentColor = accent,
                            bottomPadding = if (showFloatingPrompts) 44.dp else 12.dp,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }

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
                onOptimizeMode = onOptimizeEmulatorMode,
                onRefreshPack = onRefreshObtainiumPack,
                onFocusConsole = onFocusEmulatorConsole,
                onSelectEmulatorProfile = onSelectEmulatorProfile,
                onGetEmulator = onGetEmulatorOption,
                onGetRetroArch = onGetRetroArch,
                onRemoveCustomEmulator = onRemoveCustomEmulator,
                onOpenChooseOtherApp = onOpenAppPickerForConsole,
                onDismiss = onDismissEmulatorDialog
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
                onPickApp = { app -> onAssignInstalledAppAsEmulator(activeCid, app) },
                onDismiss = onDismissAppPicker,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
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
                onSave = onSaveSteamGridKey,
                onDismiss = onDismissSteamGridKeyDialog,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showRommDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            RommConfigFullScreenPage(
                initialUrl = uiState.preferences.rommBaseUrl,
                initialUsername = uiState.preferences.rommUsername,
                initialPassword = uiState.preferences.rommPassword,
                initialToken = uiState.preferences.rommApiToken,
                initialAuthMode = uiState.preferences.rommAuthMode,
                subPageCommands = subPageCommands,
                onSave = onSaveRommConfig,
                onDismiss = onDismissRommDialog,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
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
                onSave = onSaveRaConfig,
                onDismiss = onDismissRaDialog,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showScreenScraperDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ScreenScraperFullScreenPage(
                initialUsername = uiState.preferences.screenScraperUsername,
                initialPassword = uiState.preferences.screenScraperPassword,
                initialDevId = uiState.preferences.screenScraperDevId,
                initialDevPassword = uiState.preferences.screenScraperDevPassword,
                subPageCommands = subPageCommands,
                onSave = onSaveScreenScraperConfig,
                onDismiss = onDismissScreenScraperDialog,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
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
                onStartQueue = onStartScrapeQueue,
                onCancelQueue = onCancelScrapeQueue,
                onDismiss = onDismissScrapeQueueModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showSaveFoldersModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            SaveFoldersModal(
                folders = uiState.saveFolders,
                bundleWithBackup = uiState.preferences.bundleSavesWithBackup,
                statusText = uiState.saveSnapshotStatus,
                onAddFolder = onAddSaveFolder,
                onRemoveFolder = onRemoveSaveFolder,
                onToggleBundleBackup = onToggleBundleSavesWithBackup,
                onExportSnapshot = onExportSaveSnapshot,
                onRestoreSnapshot = onRestoreSaveSnapshot,
                onDismiss = onDismissSaveFoldersModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showWallpaperModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            CustomWallpaperModal(
                currentWallpaperUri = uiState.preferences.customWallpaperUri,
                onPickImage = onPickCustomWallpaper,
                onClearWallpaper = onClearCustomWallpaper,
                onDismiss = onDismissWallpaperModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showCreditsModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ArtworkCreditsDialog(
                onDismiss = onDismissCreditsModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm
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
                onCopyEntry = onCopyDeveloperLogEntry,
                onCopyAll = onCopyAllDeveloperLogs,
                onCopyPerformanceReport = onCopyPerformanceReport,
                onExportLogs = onExportDeveloperLogs,
                onClearLogs = onClearDeveloperLogs,
                onDismiss = onDismissDeveloperLogsModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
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
                    onConfirm = onConfirmFolderReset,
                    onDismiss = onDismissFolderReset
                )
            }
        }
    }
}

@Composable
private fun ConfirmFolderResetDialog(
    row: SettingsRow,
    uiState: SettingsUiState,
    focusedIndex: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val accent = LauncherColors.AccentAmber
    val safeFocus = focusedIndex.coerceIn(0, 1)

    val (title, body, confirmLabel) = when (row) {
        SettingsRow.ROM_FOLDER -> Triple(
            "Reset ROM Folder?",
            "Stop using the custom ROM folder and return to ${uiState.storageState.defaultRomsDisplayPath}. Your game files will not be deleted.",
            "Reset"
        )
        SettingsRow.SECONDARY_ROM_FOLDER -> Triple(
            "Disconnect SD Card Folder?",
            "Remove the linked SD card or extra ROM folder and re-scan your library. Play time, favorites, and notes are kept, and files will not be deleted.",
            "Disconnect"
        )
        SettingsRow.ARTWORK_FOLDER -> Triple(
            "Reset Game Art Folder?",
            "Stop using the custom artwork folder and return to ${uiState.storageState.defaultGameArtDisplayPath}. Existing images will not be deleted.",
            "Reset"
        )
        SettingsRow.AMBIENT_BGM_FOLDER -> Triple(
            "Reset Music Folder?",
            "Stop using the custom music folder and return to ${uiState.storageState.defaultMusicDisplayPath}. Your audio files will not be deleted.",
            "Reset"
        )
        else -> Triple(
            "Reset Folder Override?",
            "Return this folder setting to its default location. Your files will not be deleted.",
            "Reset"
        )
    }

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .consoleClickable(onClick = onDismiss)
            .testTag("settings_confirm_folder_reset_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 500.dp)
                .fillMaxWidth(0.74f)
                .clip(RoundedCornerShape(18.dp))
                .background(theme.glassSurfaceStrong)
                .border(1.5.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
                .consoleClickable { /* consume click inside card */ }
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = LauncherColors.TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FocusFrame(
                    focused = safeFocus == 0,
                    onClick = onDismiss,
                    cornerRadius = 10.dp,
                    accentColor = LauncherColors.FocusCyan,
                    surfaceColor = if (safeFocus == 0) {
                        LauncherColors.FocusCyan.copy(alpha = 0.16f)
                    } else {
                        theme.surface.copy(alpha = 0.85f)
                    },
                    focusedScale = 1.02f,
                    unfocusedAlpha = 0.92f,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("settings_confirm_folder_reset_cancel"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = LauncherColors.TextPrimary
                        )
                    }
                }
                FocusFrame(
                    focused = safeFocus == 1,
                    onClick = onConfirm,
                    cornerRadius = 10.dp,
                    accentColor = accent,
                    surfaceColor = if (safeFocus == 1) {
                        accent.copy(alpha = 0.22f)
                    } else {
                        theme.surface.copy(alpha = 0.85f)
                    },
                    focusedScale = 1.02f,
                    unfocusedAlpha = 0.92f,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("settings_confirm_folder_reset_confirm"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = confirmLabel,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (safeFocus == 1) LauncherColors.TextPrimary else accent
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                ControllerLegendBar(
                    items = listOf(
                        "A" to "Select",
                        "B" to "Cancel"
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingsSubCategoryHeader(
    section: SettingsSubSection,
    isFirst: Boolean,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirst) 6.dp else 18.dp, bottom = 4.dp)
            .testTag("settings_subsection_${section.id.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 20.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = settingsSubSectionIcon(section.id),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = section.title.uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 1.2.sp
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Stronger 2dp gradient underline flush against the 2dp rail divider on the left
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to accent.copy(alpha = 0.95f),
                            0.46f to accent.copy(alpha = 0.42f),
                            0.84f to LauncherColors.TextPrimary.copy(alpha = 0.14f),
                            1.0f to Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun SettingsOptionRow(
    row: SettingsRow,
    uiState: SettingsUiState,
    focused: Boolean,
    accent: Color,
    onActivate: () -> Unit,
    onStep: (Boolean) -> Unit,
    onResetCustomFolder: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val animDurationMs = if (reduceMotion) 0 else 160

    val focusProgress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRowFocusProgress_${row.name}"
    )

    val hasCustomOverride = when (row) {
        SettingsRow.ROM_FOLDER -> !uiState.preferences.romRootFolderUri.isNullOrBlank()
        SettingsRow.SECONDARY_ROM_FOLDER -> !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
        SettingsRow.ARTWORK_FOLDER -> !uiState.preferences.artworkFolderUri.isNullOrBlank()
        SettingsRow.AMBIENT_BGM_FOLDER -> !uiState.preferences.ambientBgmFolderUri.isNullOrBlank()
        else -> false
    }

    val (valueText, detailText, okTint) = describeSettingsRow(row, uiState)
    val valueTint = if (okTint) LauncherColors.TextPrimary else LauncherColors.AccentAmber

    val switchChecked: Boolean? = when (row) {
        SettingsRow.IMMERSIVE_MODE -> uiState.preferences.immersiveModeEnabled
        SettingsRow.REDUCE_MOTION -> uiState.preferences.reduceMotion
        SettingsRow.AMBIENT_BGM -> uiState.preferences.ambientBgmEnabled
        SettingsRow.SHOW_LIBRARY_ALL_FOLDER -> uiState.preferences.showLibraryAllFolder
        SettingsRow.SHOW_LIBRARY_RECENT_FOLDER -> uiState.preferences.showLibraryRecentFolder
        SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER -> uiState.preferences.showLibraryFavouritesFolder
        else -> null
    }

    val isStepperRow = when (row) {
        SettingsRow.SCREEN_MODE,
        SettingsRow.APP_LAUNCH_SCREEN,
        SettingsRow.COMPANION_GAME_DIM,
        SettingsRow.BUTTON_GLYPH_STYLE,
        SettingsRow.SWAP_FACE_BUTTONS,
        SettingsRow.HAPTICS_INTENSITY,
        SettingsRow.THEME_PACK,
        SettingsRow.ANIMATED_BACKGROUND,
        SettingsRow.FLOATING_PROMPTS,
        SettingsRow.UI_SOUND_PACK,
        SettingsRow.UI_SFX_VOLUME,
        SettingsRow.AMBIENT_BGM_VOLUME -> true
        SettingsRow.ROM_DOWNLOAD_TARGET -> !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
        else -> false
    }

    val inlineProgress: Float? = when (row) {
        SettingsRow.UI_SFX_VOLUME -> uiState.preferences.uiSfxVolume.coerceIn(0f, 1f)
        SettingsRow.AMBIENT_BGM_VOLUME -> uiState.preferences.ambientBgmVolume.coerceIn(0f, 1f)
        SettingsRow.HAPTICS_INTENSITY -> if (uiState.preferences.hapticsEnabled) {
            uiState.preferences.hapticsIntensity.coerceIn(0f, 1f)
        } else {
            0f
        }
        else -> null
    }

    val useMonoValue = row in setOf(
        SettingsRow.EMULATOR_PROFILES,
        SettingsRow.CLEAR_ARTWORK_CACHE,
        SettingsRow.SAVE_FOLDERS,
        SettingsRow.PERMISSIONS_CHECKLIST,
        SettingsRow.CHECK_UPDATES
    )

    val rowBgAlpha = (if (isOled) 0.11f else 0.08f) * focusProgress
    val boxShape = ConsolePlateShapes.Control
    val darkBoxFill = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.78f)
    val boxBorderColor = if (focused) accent else LauncherColors.TextPrimary.copy(alpha = 0.22f)
    val boxBorderWidth = if (focused) 1.5.dp else 1.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .background(if (rowBgAlpha > 0.002f) accent.copy(alpha = rowBgAlpha) else Color.Transparent)
            .consoleClickable(onClick = onActivate)
            .padding(
                start = 18.dp,
                end = 20.dp,
                top = if (focused) 7.dp else 5.dp,
                bottom = if (focused) 7.dp else 5.dp
            )
            .testTag("settings_row_${row.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (reduceMotion) Modifier
                        else Modifier.animateContentSize(animationSpec = tween(150, easing = FastOutSlowInEasing))
                    ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = if (focused) 14.5.sp else 13.5.sp,
                        fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (focused) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = if (focused) 12.sp else 11.5.sp,
                        lineHeight = if (focused) 16.sp else 14.5.sp
                    ),
                    color = if (focused) {
                        LauncherColors.TextSecondary.copy(alpha = 0.96f)
                    } else {
                        LauncherColors.TextSecondary.copy(alpha = 0.72f)
                    },
                    maxLines = if (focused) 3 else 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (inlineProgress != null) {
                    ConsoleSegmentedBar(
                        progress = inlineProgress,
                        accentColor = if (focused) accent else accent.copy(alpha = 0.65f),
                        segments = 16,
                        height = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.70f)
                            .padding(top = 2.dp)
                    )
                }
            }

            if (hasCustomOverride) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .consoleClickable(onClick = onResetCustomFolder)
                        .testTag("settings_reset_custom_folder_${row.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(ConsolePlateShapes.Control)
                            .background(LauncherColors.AccentAmber.copy(alpha = 0.12f))
                            .border(
                                width = 1.dp,
                                color = LauncherColors.AccentAmber.copy(alpha = 0.55f),
                                shape = ConsolePlateShapes.Control
                            )
                            .padding(horizontal = 10.dp),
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

            // Uniform 152dp right-aligned bordered control boxes
            when {
                switchChecked != null -> {
                    val onTextColor = if (accent.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White
                    val fillColor = if (switchChecked) accent else darkBoxFill
                    val strokeColor = when {
                        focused && switchChecked -> Color.White.copy(alpha = 0.88f)
                        focused -> accent
                        switchChecked -> accent
                        else -> LauncherColors.TextPrimary.copy(alpha = 0.22f)
                    }
                    Box(
                        modifier = Modifier
                            .width(SETTINGS_CONTROL_BOX_WIDTH)
                            .height(30.dp)
                            .clip(boxShape)
                            .background(fillColor)
                            .border(boxBorderWidth, strokeColor, boxShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (switchChecked) "ON" else "OFF",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.9.sp
                            ),
                            color = if (switchChecked) onTextColor else LauncherColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
                isStepperRow -> {
                    val arrowColor = if (focused) accent else LauncherColors.TextMuted.copy(alpha = 0.65f)
                    Row(
                        modifier = Modifier
                            .width(SETTINGS_CONTROL_BOX_WIDTH)
                            .height(30.dp)
                            .clip(boxShape)
                            .background(darkBoxFill)
                            .border(boxBorderWidth, boxBorderColor, boxShape),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(28.dp)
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
                            text = valueText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (focused) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(28.dp)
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
                else -> {
                    Box(
                        modifier = Modifier
                            .width(SETTINGS_CONTROL_BOX_WIDTH)
                            .height(30.dp)
                            .clip(boxShape)
                            .background(darkBoxFill)
                            .border(
                                width = boxBorderWidth,
                                color = boxBorderColor,
                                shape = boxShape
                            )
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = if (useMonoValue) CollectorHudMonoFontFamily else CollectorDisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (focused) valueTint else valueTint.copy(alpha = 0.86f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmulatorsCategorySummaryCard(
    installedCount: Int,
    totalCount: Int,
    retroArchLabel: String?,
    accent: Color,
    onOpenManager: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val missingCount = (totalCount - installedCount).coerceAtLeast(0)
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val cardBg = if (isOled) Color(0xFF07090F) else theme.backgroundElevated.copy(alpha = 0.72f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .clip(ConsolePlateShapes.Control)
            .background(cardBg)
            .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
            .consoleClickable(onClick = onOpenManager)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_emulators_summary_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Installed Emulators",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = "$installedCount Ready",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Missing Platforms",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = "$missingCount Unassigned",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (missingCount == 0) LauncherColors.StatusGreen else LauncherColors.TextPrimary
                )
            }
        }
        if (!retroArchLabel.isNullOrBlank()) {
            Text(
                text = "Detected RetroArch: $retroArchLabel",
                style = MaterialTheme.typography.bodySmall,
                color = accent
            )
        }
        Text(
            text = "Press A or ► to manage emulators and RetroArch cores across all 52 consoles.",
            style = MaterialTheme.typography.bodySmall,
            color = LauncherColors.TextSecondary
        )
    }
}

private fun describeSettingsRow(row: SettingsRow, uiState: SettingsUiState): Triple<String, String, Boolean> = when (row) {
    SettingsRow.SCREEN_MODE -> Triple(
        uiState.preferences.screenModePreference.label,
        "Choose between Single-Screen, automatic Dual-Screen, or Portrait Dual-Screen simulator. Active mode: ${uiState.displayState.activeMode.friendlyLabel} (${uiState.displayState.displayCount} display${if (uiState.displayState.displayCount == 1) "" else "s"} detected).",
        true
    )
    SettingsRow.IMMERSIVE_MODE -> Triple(
        if (uiState.preferences.immersiveModeEnabled) "On" else "Off",
        "Hides Android status and navigation bars edge-to-edge for a true console look (swipe any screen edge to peek system bars).",
        uiState.preferences.immersiveModeEnabled
    )
    SettingsRow.APP_LAUNCH_SCREEN -> Triple(
        uiState.preferences.defaultAppLaunchScreen.label,
        "Controls whether installed Android apps launched from the Apps drawer open on your top Primary display or bottom Companion screen.",
        true
    )
    SettingsRow.COMPANION_GAME_DIM -> Triple(
        uiState.preferences.companionGameDimMode.label,
        uiState.preferences.companionGameDimMode.subtitle,
        uiState.preferences.companionGameDimMode != CompanionGameDimMode.OFF
    )
    SettingsRow.ROM_FOLDER -> Triple(
        when {
            !uiState.preferences.romRootFolderUri.isNullOrBlank() -> "Custom"
            uiState.storageState.hasAllFilesAccess -> "Default"
            else -> "Choose"
        },
        when {
            !uiState.preferences.romRootFolderUri.isNullOrBlank() ->
                "Scanning custom ROM root ${StorageUriUtils.shortTreeLabel(uiState.preferences.romRootFolderUri)}. Select to change or press X to reset to default."
            uiState.storageState.hasAllFilesAccess ->
                "Using default ${uiState.storageState.defaultRomsDisplayPath} with per-console subfolders. Select to point to any custom storage folder."
            else ->
                "Choose the folder containing your per-console ROM subfolders, or grant All Files Access inside Permissions & Readiness."
        },
        !uiState.preferences.romRootFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
    )
    SettingsRow.SECONDARY_ROM_FOLDER -> Triple(
        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) "Connected" else "Optional",
        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) {
            "Merging extra ROMs from ${StorageUriUtils.shortTreeLabel(uiState.preferences.secondaryRomFolderUri)} with Internal storage. Press X to disconnect."
        } else {
            "Link a microSD card or external ROM directory alongside Internal storage. Internal wins duplicates and unplugging preserves favorites and play time."
        },
        !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
    )
    SettingsRow.ROM_DOWNLOAD_TARGET -> Triple(
        if (uiState.preferences.romDownloadTarget == RomDownloadTarget.SECONDARY_SD &&
            !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
        ) {
            "SD Card"
        } else {
            "Internal"
        },
        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) {
            "Selects whether new RomM cloud downloads save to Internal storage or your linked SD Card folder (${uiState.preferences.romDownloadTarget.label} active)."
        } else {
            "New RomM downloads currently save to Internal (/ConsoleFrontEnd/ROMs). Connect an SD Card folder above to choose between storage locations."
        },
        true
    )
    SettingsRow.SCAN_ROMS -> Triple(
        if (uiState.isScanningRoms) "Scanning" else "Scan Now",
        uiState.romScanSummary.ifBlank {
            "Walks your active ROM folders to discover new games, detect console platforms, and match local ES-DE artwork automatically."
        },
        (!uiState.preferences.romRootFolderUri.isNullOrBlank() ||
            !uiState.preferences.secondaryRomFolderUri.isNullOrBlank() ||
            uiState.storageState.hasAllFilesAccess) && !uiState.isScanningRoms
    )
    SettingsRow.ARTWORK_FOLDER -> Triple(
        when {
            !uiState.preferences.artworkFolderUri.isNullOrBlank() -> "Custom"
            uiState.storageState.hasAllFilesAccess -> "Default"
            else -> "App Cache"
        },
        when {
            !uiState.preferences.artworkFolderUri.isNullOrBlank() ->
                "Loading box art, heroes, logos, and snaps from custom folder ${StorageUriUtils.shortTreeLabel(uiState.preferences.artworkFolderUri)}."
            uiState.storageState.hasAllFilesAccess ->
                "Using ES-DE compatible ${uiState.storageState.defaultGameArtDisplayPath} with .nomedia enabled so game artwork stays hidden from your Gallery."
            else ->
                "Saves scraped covers in app-private cache until All Files Access is granted or a custom ES-DE artwork directory is selected."
        },
        !uiState.preferences.artworkFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
    )
    SettingsRow.EMULATOR_PROFILES -> {
        val installedCount = uiState.consoleEmulatorRows.count { it.isInstalled }
        Triple(
            "$installedCount/${uiState.consoleEmulatorRows.size} Ready",
            "Opens the full-screen Emulator Profiles workspace to inspect detected Android emulators, switch system defaults, and add custom cores.",
            installedCount > 0
        )
    }
    SettingsRow.ROMM_SERVER -> Triple(
        if (uiState.preferences.rommBaseUrl.isNotBlank()) "Configured" else "Configure",
        uiState.preferences.rommBaseUrl.ifBlank {
            "Enter your RomM IP (e.g. 192.168.1.50:8080) or URL and sign in."
        },
        uiState.preferences.rommBaseUrl.isNotBlank()
    )
    SettingsRow.RETRO_ACHIEVEMENTS -> Triple(
        if (uiState.preferences.raUsername.isNotBlank() && uiState.preferences.raApiKey.isNotBlank()) {
            "Signed In"
        } else {
            "Connect"
        },
        uiState.raStatus.ifBlank {
            "Links your RetroAchievements account via username and Web API key to track hardcore points, mastery badges, and per-game trophy checklists."
        },
        uiState.preferences.raUsername.isNotBlank()
    )
    SettingsRow.SCRAPE_ARTWORK -> Triple(
        if (uiState.isScrapingArtwork) uiState.artworkStatus else "Open Queue",
        uiState.artworkStatus.ifBlank {
            "Opens the cancellable bulk artwork queue to download missing box art, hero banners, clear logos, screenshots, and game descriptions."
        },
        !uiState.isScrapingArtwork
    )
    SettingsRow.SCREENSCRAPER_ACCOUNT -> {
        val configured = ScreenScraperJsonParser.isConfigured(
            username = uiState.preferences.screenScraperUsername,
            password = uiState.preferences.screenScraperPassword,
            devId = uiState.preferences.screenScraperDevId,
            devPassword = uiState.preferences.screenScraperDevPassword
        )
        val usernamePart = uiState.preferences.screenScraperUsername
            .takeIf { it.isNotBlank() }
            ?.let { " as $it" }
            .orEmpty()
        Triple(
            if (configured) "Connected" else "Sign In",
            if (configured) {
                "Signed in$usernamePart. Uses MD5 ROM hashes to scrape accurate synopses, ratings, publisher details, box art, and fanart."
            } else {
                "Connect a free ScreenScraper account to enable MD5-accurate retro metadata, descriptions, ratings, clear logos, and high-res box art."
            },
            configured
        )
    }
    SettingsRow.STEAMGRIDDB_KEY -> Triple(
        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) "Connected" else "Add Key",
        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) {
            "API key configured. Automatically fetches widescreen hero banners, custom grids, and crisp clear logos for your games."
        } else {
            "Add your personal SteamGridDB API key to pull high-resolution widescreen hero banners, grid posters, and transparent clear logos."
        },
        uiState.preferences.steamGridDbApiKey.isNotBlank()
    )
    SettingsRow.CLEAR_ARTWORK_CACHE -> Triple(
        uiState.artworkCacheLabel,
        "Deletes cached remote artwork thumbnails to free storage space while leaving your ROMs, video snaps, manuals, and custom art untouched.",
        false
    )
    SettingsRow.BACKUP_EXPORT -> Triple(
        "Export JSON",
        uiState.backupStatus.ifBlank {
            if (uiState.storageState.hasAllFilesAccess) {
                "Saves launcher settings, themes, collections, custom emulators, favorites, and play time directly to ${uiState.storageState.defaultBackupsDisplayPath} (secrets excluded)."
            } else {
                "Exports your settings, themes, collections, custom emulators, favorites, notes, and play time as a portable JSON file (API keys excluded)."
            }
        },
        true
    )
    SettingsRow.BACKUP_RESTORE -> Triple(
        "Restore JSON",
        "Imports a previously exported v1 or v2 JSON backup to restore your library preferences and favorites without overwriting saved API keys.",
        true
    )
    SettingsRow.SAVE_FOLDERS -> Triple(
        "${uiState.saveFolders.size} Saved",
        "Choose which emulator save directories on your device are bundled together whenever you export a ZIP save snapshot.",
        uiState.saveFolders.isNotEmpty()
    )
    SettingsRow.SAVE_SNAPSHOT_EXPORT -> Triple(
        "Export ZIP",
        uiState.saveSnapshotStatus.ifBlank {
            if (uiState.storageState.hasAllFilesAccess) {
                "Compresses all registered emulator save folders into a timestamped ZIP archive inside ${uiState.storageState.defaultBackupsDisplayPath}."
            } else {
                "Compresses all registered emulator save folders (and optional launcher JSON config) into a timestamped ZIP archive for safekeeping."
            }
        },
        uiState.saveFolders.isNotEmpty() || uiState.preferences.bundleSavesWithBackup
    )
    SettingsRow.SAVE_SNAPSHOT_RESTORE -> Triple(
        "Restore ZIP",
        "Safely extracts emulator save files from a snapshot ZIP archive back into your registered save directories with path-traversal protection.",
        true
    )
    SettingsRow.THEME_PACK -> Triple(
        uiState.preferences.themePack.displayName,
        "${uiState.preferences.themePack.tagline}. Changes surface glass tint, obsidian depth, OLED contrast, and ambient styling across every hub.",
        true
    )
    SettingsRow.ANIMATED_BACKGROUND -> Triple(
        uiState.preferences.animatedBackground.displayName,
        "${uiState.preferences.animatedBackground.description}. Syncs smoothly to the focused console color on both screens and pauses under Reduce Motion.",
        uiState.preferences.animatedBackground != com.kvn92.androidfrontend.data.model.AnimatedBackgroundStyle.OFF
    )
    SettingsRow.REDUCE_MOTION -> Triple(
        if (uiState.preferences.reduceMotion) "On" else "Off",
        "Replaces sliding transitions, pop-out springs, and animated pulses with crisp instant snaps for faster, calmer navigation.",
        uiState.preferences.reduceMotion
    )
    SettingsRow.FLOATING_PROMPTS -> Triple(
        uiState.preferences.floatingPromptMode.label,
        "Sets how long to wait while idle before the borderless bottom controller glyphs fade in (0.5s, 0.8s, 1s, Always On, or Off).",
        uiState.preferences.floatingPromptMode.enabled
    )
    SettingsRow.CUSTOM_WALLPAPER -> Triple(
        if (uiState.preferences.customWallpaperUri != null) "Active" else "Theme",
        "Pick any local photo or artwork to display as the ambient backdrop whenever the focused game or page has no hero banner.",
        uiState.preferences.customWallpaperUri != null
    )
    SettingsRow.UI_SOUND_PACK -> Triple(
        uiState.preferences.uiSoundPack.displayName,
        "${uiState.preferences.uiSoundPack.description}. Plays synthesized console clicks, ticks, and confirm chimes as you navigate.",
        uiState.preferences.uiSoundPack != UiSoundPack.MUTED
    )
    SettingsRow.UI_SFX_VOLUME -> Triple(
        "${(uiState.preferences.uiSfxVolume * 100).toInt()}%",
        "Adjusts the independent volume level for controller ticks, confirms, and navigation sound effects without changing Android media volume.",
        uiState.preferences.uiSfxVolume > 0.01f
    )
    SettingsRow.AMBIENT_BGM -> Triple(
        if (uiState.preferences.ambientBgmEnabled) "On" else "Off",
        "Plays calm background menu music while browsing your collection and automatically pauses whenever you launch a game or leave the app.",
        uiState.preferences.ambientBgmEnabled
    )
    SettingsRow.AMBIENT_BGM_VOLUME -> Triple(
        "${(uiState.preferences.ambientBgmVolume * 100).toInt()}%",
        "Sets the independent volume for ambient menu music relative to your UI clicks and system media playback.",
        uiState.preferences.ambientBgmEnabled && uiState.preferences.ambientBgmVolume > 0.01f
    )
    SettingsRow.AMBIENT_BGM_FOLDER -> Triple(
        when {
            !uiState.preferences.ambientBgmFolderUri.isNullOrBlank() -> "Custom"
            uiState.storageState.hasAllFilesAccess -> "Default"
            else -> "Synth Pad"
        },
        when {
            !uiState.preferences.ambientBgmFolderUri.isNullOrBlank() ->
                "Shuffling custom music tracks from ${StorageUriUtils.shortTreeLabel(uiState.preferences.ambientBgmFolderUri)}."
            uiState.storageState.hasAllFilesAccess ->
                "Automatically plays audio files dropped into ${uiState.storageState.defaultMusicDisplayPath}, or falls back to the built-in synth pad."
            else ->
                "Pick a folder containing MP3, OGG, WAV, M4A, FLAC, or AAC tracks, or leave unset to use the seamless built-in synth pad loop."
        },
        !uiState.preferences.ambientBgmFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
    )
    SettingsRow.PERMISSIONS_CHECKLIST -> Triple(
        "${uiState.permissionsReadiness.grantedCount}/${uiState.permissionsReadiness.totalCount} Ready",
        if (uiState.permissionsReadiness.allGranted) {
            "All recommended Android permissions are granted so storage, dual-screen overlays, brightness, and Home integration work smoothly."
        } else {
            "Opens the guided checklist for all 8 permissions: storage access, Default Home role, overlays, brightness, notifications, and battery."
        },
        uiState.permissionsReadiness.allEssentialGranted
    )
    SettingsRow.CHECK_UPDATES -> describeUpdateRow(uiState.updateState, uiState.versionName, uiState.versionCode)
    SettingsRow.WHATS_NEW -> Triple(
        "Changelog",
        "Opens the bundled offline release notes for v${uiState.versionName} detailing recent improvements, new features, and bug fixes.",
        true
    )
    SettingsRow.ARTWORK_CREDITS -> Triple(
        "View Credits",
        "Credits the open-source artists and projects behind the console hardware artwork, vector logos, and monochrome badges.",
        true
    )
    SettingsRow.BUTTON_GLYPH_STYLE -> Triple(
        uiState.preferences.buttonGlyphStyle.displayName,
        "${uiState.preferences.buttonGlyphStyle.tagline}. Updates button legends across every screen and keyboard footer.",
        true
    )
    SettingsRow.SWAP_FACE_BUTTONS -> Triple(
        if (uiState.preferences.swapFaceButtons) "Xbox (B/A)" else "AYN (A/B)",
        "Swaps A/B (Confirm/Back) and X/Y actions across physical gamepads, the portrait test deck, and on-screen controller glyphs.",
        uiState.preferences.swapFaceButtons
    )
    SettingsRow.HAPTICS_INTENSITY -> {
        val pct = (uiState.preferences.hapticsIntensity * 100).toInt()
        val label = when {
            pct <= 0 -> "Off"
            !uiState.preferences.hapticsEnabled -> "Muted ($pct%)"
            else -> "$pct%"
        }
        Triple(
            label,
            "Adjusts vibration strength for navigation, button presses, and keyboard (0% turns haptics off; Quick Settings can mute/restore). Fires a test tap as you step it.",
            uiState.preferences.hapticsEnabled && pct > 0
        )
    }
    SettingsRow.SHOW_LIBRARY_ALL_FOLDER -> Triple(
        if (uiState.preferences.showLibraryAllFolder) "On" else "Off",
        "Shows the unified 'All' folder at the front of the Library grid so every game across all consoles can be browsed in one place.",
        uiState.preferences.showLibraryAllFolder
    )
    SettingsRow.SHOW_LIBRARY_RECENT_FOLDER -> Triple(
        if (uiState.preferences.showLibraryRecentFolder) "On" else "Off",
        "Shows the 'Recent' folder in the Library grid containing your last 15 played games sorted by most recent launch.",
        uiState.preferences.showLibraryRecentFolder
    )
    SettingsRow.SHOW_LIBRARY_FAVOURITES_FOLDER -> Triple(
        if (uiState.preferences.showLibraryFavouritesFolder) "On" else "Off",
        "Shows the 'Favourites' folder in the Library grid containing every game you have starred across all consoles.",
        uiState.preferences.showLibraryFavouritesFolder
    )
    SettingsRow.DEVELOPER_VIEW_LOGS -> {
        val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
        val perf = uiState.performanceSnapshot.latest
        val valueLabel = when {
            crashCount > 0 -> "$crashCount Crash${if (crashCount == 1) "" else "es"}"
            uiState.developerLogs.isNotEmpty() -> "${uiState.developerLogs.size} Issues"
            perf != null -> perf.health.label
            else -> "Open"
        }
        val perfSummary = perf?.let {
            " • RAM ${it.totalPssMb.toInt()} MB, CPU ${it.cpuCoreUsagePercent.toInt()}%, Jank ${it.jankPercent.toInt()}%"
        }.orEmpty()
        Triple(
            valueLabel,
            "Inspect recorded app crashes, caught errors, warnings, and live RAM/CPU/GPU telemetry stored in ${uiState.developerLogFolderDisplay}$perfSummary.",
            crashCount == 0 && perf?.health != PerformanceHealthStatus.HIGH
        )
    }
    SettingsRow.DEVELOPER_COPY_PERFORMANCE -> {
        val perf = uiState.performanceSnapshot.latest
        val label = perf?.let { "${it.totalPssMb.toInt()} MB / ${it.jankPercent.toInt()}% jank" } ?: "Copy"
        Triple(
            label,
            "Copies a formatted Markdown performance snapshot (RAM/PSS, Java/Native heap, GPU memory, CPU %, frame times, and alerts) ready to paste.",
            perf?.health != PerformanceHealthStatus.HIGH
        )
    }
    SettingsRow.DEVELOPER_COPY_LATEST -> Triple(
        if (uiState.developerLogs.isNotEmpty()) "Copy Issue" else "Empty",
        uiState.developerLogs.firstOrNull()?.let {
            "Copies latest [${it.severity.label}] from ${it.source}: ${it.summary}"
        } ?: "No crashes or errors captured yet. Press A on any future issue to copy it immediately.",
        uiState.developerLogs.isNotEmpty()
    )
    SettingsRow.DEVELOPER_EXPORT_LOGS -> Triple(
        "Save Logs",
        uiState.developerLogStatus.ifBlank {
            "Writes console_frontend_issues.log and performance_metrics.log directly to ${uiState.developerLogFolderDisplay}."
        },
        true
    )
    SettingsRow.DEVELOPER_CLEAR_LOGS -> Triple(
        "Clear All",
        "Removes all recorded crash/error logs and resets session performance peaks and rolling telemetry history.",
        true
    )
}

private fun settingsCategoryIcon(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.APPEARANCE -> Icons.Rounded.Palette
    SettingsCategory.AUDIO -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsCategory.DISPLAY -> Icons.Rounded.DisplaySettings
    SettingsCategory.CONTROLS -> Icons.Rounded.SportsEsports
    SettingsCategory.LIBRARY -> Icons.Rounded.FolderSpecial
    SettingsCategory.ARTWORK_SCRAPING -> Icons.Rounded.PhotoLibrary
    SettingsCategory.EMULATORS -> Icons.Rounded.Memory
    SettingsCategory.ONLINE_SERVICES -> Icons.Rounded.CloudSync
    SettingsCategory.BACKUPS_SAVES -> Icons.Rounded.Backup
    SettingsCategory.SYSTEM_UPDATES -> Icons.Rounded.SystemUpdate
    SettingsCategory.DEVELOPER -> Icons.Rounded.BugReport
}

private fun settingsSubSectionIcon(sectionId: SettingsSubSectionId): ImageVector = when (sectionId) {
    SettingsSubSectionId.APPEARANCE -> Icons.Rounded.Palette
    SettingsSubSectionId.AUDIO -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsSubSectionId.DISPLAY -> Icons.Rounded.DisplaySettings
    SettingsSubSectionId.CONTROLS -> Icons.Rounded.SportsEsports
    SettingsSubSectionId.LIBRARY_FOLDERS -> Icons.Rounded.FolderOpen
    SettingsSubSectionId.ROM_FOLDERS_SCANNING -> Icons.Rounded.FolderSpecial
    SettingsSubSectionId.ARTWORK_SCRAPING -> Icons.Rounded.PhotoLibrary
    SettingsSubSectionId.EMULATORS -> Icons.Rounded.Memory
    SettingsSubSectionId.ONLINE_SERVICES -> Icons.Rounded.CloudSync
    SettingsSubSectionId.LAUNCHER_CONFIG -> Icons.Rounded.Backup
    SettingsSubSectionId.SAVE_SNAPSHOTS -> Icons.Rounded.Save
    SettingsSubSectionId.SYSTEM_UPDATES -> Icons.Rounded.SystemUpdate
    SettingsSubSectionId.DEVELOPER -> Icons.Rounded.BugReport
}

private fun describeUpdateRow(
    state: UpdateFlowState,
    versionName: String,
    versionCode: Int
): Triple<String, String, Boolean> = when (state) {
    UpdateFlowState.Idle -> Triple(
        "v$versionName",
        "Installed v$versionName (build $versionCode). Automatically checks GitHub pre-releases daily — select to check now.",
        true
    )
    UpdateFlowState.Checking -> Triple(
        "Checking...",
        "Installed v$versionName. Contacting GitHub Releases for the latest signed pre-release build...",
        true
    )
    is UpdateFlowState.UpToDate -> Triple(
        "v$versionName • OK",
        "You are running the latest release (v${state.checkedVersionName}, build $versionCode).",
        true
    )
    is UpdateFlowState.UpdateAvailable -> Triple(
        "Get v${state.info.versionName}",
        "Update ready: v${state.info.versionName} (currently v$versionName). Select to download and verify.",
        false
    )
    is UpdateFlowState.Downloading -> {
        val pct = (state.progressFraction * 100f).toInt()
        Triple("$pct%", "Downloading v${state.versionName} directly from GitHub Releases...", true)
    }
    is UpdateFlowState.Verifying -> Triple("Verifying", "Checking SHA-256 signature integrity for v${state.versionName}...", true)
    is UpdateFlowState.NeedsInstallPermission -> Triple(
        "Grant Install",
        "Enable 'Install unknown apps' for Console Front-End to complete updating to v${state.versionName}.",
        false
    )
    is UpdateFlowState.ReadyToInstall -> Triple(
        "Install Now",
        "Verified APK for v${state.versionName} is ready. Select to launch the Android installer.",
        true
    )
    is UpdateFlowState.Error -> Triple("Retry", "${state.message} (Installed: v$versionName)", false)
}



