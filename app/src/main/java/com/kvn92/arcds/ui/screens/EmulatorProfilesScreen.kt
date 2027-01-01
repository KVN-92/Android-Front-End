package com.kvn92.arcds.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.DetectedRetroArchBuild
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.PreferredAppScreen
import com.kvn92.arcds.ui.components.ConsoleActionPillButton
import com.kvn92.arcds.ui.components.ConsoleDarkTextField
import com.kvn92.arcds.ui.components.ConsoleHairlineDivider
import com.kvn92.arcds.ui.components.ConsoleHardwareEmblem
import com.kvn92.arcds.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.KeepListItemVisible
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.XboxCurvedBladeShape
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.components.drawRightCurvedHighlight
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.arcds.viewmodel.EmulatorBrandGroup
import com.kvn92.arcds.viewmodel.EmulatorCardSubAction
import com.kvn92.arcds.viewmodel.EmulatorOptionUi
import com.kvn92.arcds.viewmodel.EmulatorProfilesPaneFocus
import com.kvn92.arcds.viewmodel.EmulatorRailEntry
import com.kvn92.arcds.viewmodel.buildEmulatorRailEntries
import com.kvn92.arcds.viewmodel.resolveEmulatorCardSubActions
import kotlinx.coroutines.flow.SharedFlow

/**
 * Touch + system-back callbacks for the brand-accordion Emulator Profiles page, grouped into a
 * single holder so [SettingsScreen] stays well under the JVM parameter-slot limit.
 */
@Immutable
data class EmulatorProfilesActions(
    val onToggleBrand: (EmulatorBrandGroup) -> Unit = {},
    val onExpandRail: () -> Unit = {},
    val onActivateHeaderItem: (Int) -> Unit = {},
    val onNavigateBack: (() -> Unit)? = null
)

/**
 * Settings-style Emulator Profiles workspace:
 * - Left: full-height 14dp curved blade rail with `"PROFILES"` header and 9 brand folders (single accordion).
 * - Right: unboxed preset header (`[LB] Optimize: RA`, `[RB] Optimize: Perf`, `[RT] Refresh Pack`, `[B] Back`)
 *   plus open hairline-divided EMULATORS + RETROARCH CORES rows with wrapping names and inline glyphs.
 */
@Composable
fun EmulatorProfilesFullScreenPage(
    rows: List<ConsoleEmulatorAssignment>,
    focusedConsoleIndex: Int,
    paneFocus: EmulatorProfilesPaneFocus,
    focusedCoreIndex: Int,
    optimizationMode: EmulatorOptimizationMode,
    detectedRetroArchBuild: DetectedRetroArchBuild?,
    isObtainiumInstalled: Boolean,
    isRefreshingPack: Boolean,
    packStatusLabel: String,
    onOptimizeMode: (EmulatorOptimizationMode) -> Unit,
    onRefreshPack: () -> Unit,
    onFocusConsole: (Int, Boolean) -> Unit,
    onSelectEmulatorProfile: (consoleId: String, profileId: String) -> Unit,
    onGetEmulator: (EmulatorOptionUi) -> Unit,
    onGetRetroArch: () -> Unit,
    onRemoveCustomEmulator: (consoleId: String, profileId: String) -> Unit,
    onOpenChooseOtherApp: (consoleId: String) -> Unit,
    onDismiss: () -> Unit,
    onCycleEmulatorScreen: (profileId: String) -> Unit = {},
    expandedBrand: EmulatorBrandGroup? = null,
    railFocusedIndex: Int = 0,
    cardSubActionIndex: Int = 0,
    headerFocusedIndex: Int = 0,
    headerReturnPane: EmulatorProfilesPaneFocus = EmulatorProfilesPaneFocus.CONSOLES,
    hasDualScreen: Boolean = true,
    actions: EmulatorProfilesActions = EmulatorProfilesActions()
) {
    BackHandler { (actions.onNavigateBack ?: onDismiss)() }

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val railListState = rememberLazyListState()
    val detailListState = rememberLazyListState()

    val safeConsoleIdx = focusedConsoleIndex.coerceIn(0, (rows.size - 1).coerceAtLeast(0))
    val selectedAssignment = rows.getOrNull(safeConsoleIdx)
    val railEntries = remember(rows, expandedBrand) { buildEmulatorRailEntries(rows, expandedBrand) }
    val safeRailIdx = railFocusedIndex.coerceIn(0, (railEntries.size - 1).coerceAtLeast(0))
    val coresActive = paneFocus == EmulatorProfilesPaneFocus.CORES ||
        (paneFocus == EmulatorProfilesPaneFocus.HEADER && headerReturnPane == EmulatorProfilesPaneFocus.CORES)
    val headerFocused = paneFocus == EmulatorProfilesPaneFocus.HEADER
    val retroArchInstalled = detectedRetroArchBuild != null

    KeepListItemVisible(state = railListState, focusedIndex = safeRailIdx)

    if (paneFocus == EmulatorProfilesPaneFocus.CORES && selectedAssignment != null) {
        val lazyIdx = computeDetailLazyIndex(
            focusedCoreIndex = focusedCoreIndex,
            standaloneCount = selectedAssignment.standaloneOptions.size,
            retroArchCount = selectedAssignment.retroArchCoreOptions.size
        )
        KeepListItemVisible(state = detailListState, focusedIndex = lazyIdx)
    }

    val pageBackground = theme.pageBackground

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .testTag("emulator_profiles_fullscreen_page")
    ) {
        val expandedRailWidth = maxWidth * 0.30f
        val condensedRailWidth = maxOf(maxWidth * 0.088f, 54.dp)
        val animDurationMs = theme.railDurationMs(reduceMotion)
        val railWidth by animateDpAsState(
            targetValue = if (coresActive) condensedRailWidth else expandedRailWidth,
            animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
            label = "emulatorRailWidth"
        )
        val expandedContentAlpha by animateFloatAsState(
            targetValue = if (coresActive) 0f else 1f,
            animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
            label = "emulatorRailHeaderAlpha"
        )
        val railEdgeFocus by animateFloatAsState(
            targetValue = if (coresActive) 0f else 1f,
            animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
            label = "emulatorRailEdgeFocus"
        )
        val rightPaneAlpha by animateFloatAsState(
            targetValue = if (coresActive) 1f else theme.inactivePaneAlpha,
            animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
            label = "emulatorRightPaneAlpha"
        )
        val railCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = 14.dp) }
        val railSurfaceBrush = remember(theme) { theme.railSurfaceBrush() }

        Row(modifier = Modifier.fillMaxSize()) {
            // LEFT: full-height 14dp curved blade brand rail with integrated title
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
                    .testTag("emulator_consoles_pane")
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(top = 12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 16.dp, bottom = 8.dp),
                        contentAlignment = if (!coresActive) Alignment.CenterStart else Alignment.Center
                    ) {
                        if (expandedContentAlpha > 0.08f) {
                            Text(
                                text = "PROFILES",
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
                                text = "P",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = accent
                            )
                        }
                    }
                    ConsoleHairlineDivider(insetStart = 10.dp, insetEnd = 16.dp)

                    if (rows.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "None",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.textMuted
                            )
                        }
                    } else {
                        LazyColumn(
                            state = railListState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 48.dp, end = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            itemsIndexed(
                                railEntries,
                                key = { _, entry ->
                                    when (entry) {
                                        is EmulatorRailEntry.BrandHeader -> "brand_${entry.brand.name}"
                                        is EmulatorRailEntry.ConsoleItem -> "console_${entry.assignment.consoleId}"
                                    }
                                }
                            ) { idx, entry ->
                                val focused = idx == safeRailIdx && paneFocus == EmulatorProfilesPaneFocus.CONSOLES
                                when (entry) {
                                    is EmulatorRailEntry.BrandHeader -> EmulatorBrandRailRow(
                                        entry = entry,
                                        focused = focused,
                                        condensed = coresActive,
                                        containsSelection = selectedAssignment != null &&
                                            EmulatorBrandGroup.forConsole(selectedAssignment.consoleId, selectedAssignment.manufacturer) == entry.brand,
                                        accent = accent,
                                        onClick = {
                                            if (coresActive) actions.onExpandRail() else actions.onToggleBrand(entry.brand)
                                        }
                                    )
                                    is EmulatorRailEntry.ConsoleItem -> EmulatorConsoleRailRow(
                                        entry = entry,
                                        focused = focused,
                                        selected = entry.flatConsoleIndex == safeConsoleIdx,
                                        condensed = coresActive,
                                        accent = accent,
                                        onClick = {
                                            if (coresActive && entry.flatConsoleIndex == safeConsoleIdx) {
                                                actions.onExpandRail()
                                            } else {
                                                onFocusConsole(entry.flatConsoleIndex, true)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT: unboxed preset header + open hairline-divided emulator & RetroArch core rows
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = rightPaneAlpha }
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                    .testTag("emulator_cores_pane"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OptimizePresetTogglePill(
                        label = "Optimize: RA",
                        glyph = "LB",
                        icon = Icons.Rounded.EmojiEvents,
                        active = optimizationMode == EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
                        focused = headerFocused && headerFocusedIndex == 0,
                        activeColor = LauncherColors.AccentAmber,
                        darkBoxFill = Color.Transparent,
                        onClick = { onOptimizeMode(EmulatorOptimizationMode.RETRO_ACHIEVEMENTS) },
                        modifier = Modifier.testTag("emulator_optimize_ra_button")
                    )
                    OptimizePresetTogglePill(
                        label = "Optimize: Perf",
                        glyph = "RB",
                        icon = Icons.Rounded.Bolt,
                        active = optimizationMode == EmulatorOptimizationMode.PERFORMANCE,
                        focused = headerFocused && headerFocusedIndex == 1,
                        activeColor = LauncherColors.FocusCyan,
                        darkBoxFill = Color.Transparent,
                        onClick = { onOptimizeMode(EmulatorOptimizationMode.PERFORMANCE) },
                        modifier = Modifier.testTag("emulator_optimize_perf_button")
                    )
                    SpacerWeight()
                    EmulatorHeaderActionButton(
                        label = if (isRefreshingPack) "Refreshing…" else "Refresh Pack",
                        glyph = "RT",
                        focused = headerFocused && headerFocusedIndex == 2,
                        accent = accent,
                        darkBoxFill = Color.Transparent,
                        enabled = !isRefreshingPack,
                        leading = {
                            if (isRefreshingPack) {
                                CircularProgressIndicator(strokeWidth = 2.dp, color = accent, modifier = Modifier.size(14.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh Obtainium Emulation Pack",
                                    tint = accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        },
                        onClick = onRefreshPack,
                        modifier = Modifier.testTag("emulator_refresh_pack_button")
                    )
                    EmulatorHeaderActionButton(
                        label = "Back",
                        glyph = "B",
                        focused = headerFocused && headerFocusedIndex == 3,
                        accent = accent,
                        darkBoxFill = Color.Transparent,
                        onClick = onDismiss,
                        modifier = Modifier.testTag("emulator_profiles_back_button")
                    )
                }
                Text(
                    text = buildString {
                        append(packStatusLabel)
                        if (isObtainiumInstalled) append("  •  Obtainium Ready")
                        append("  •  ${rows.count { it.isInstalled }}/${rows.size} consoles ready")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = theme.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
                ConsoleHairlineDivider()

                if (rows.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No console profiles found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.textSecondary
                        )
                    }
                } else if (selectedAssignment != null) {
                    val selectedConsoleAccent = ConsolePlatformPalette.forConsoleId(selectedAssignment.consoleId).primaryAccent
                    val standalone = selectedAssignment.standaloneOptions
                    val retroArchCores = selectedAssignment.retroArchCoreOptions
                    val pickAppFlatIndex = selectedAssignment.availableOptions.size
                    val focusedOption = selectedAssignment.availableOptions.getOrNull(focusedCoreIndex)
                    val focusedSubActions = resolveEmulatorCardSubActions(
                        option = focusedOption,
                        isRetroArchInstalled = retroArchInstalled,
                        hasDualScreen = hasDualScreen
                    )
                    val focusedSubAction = focusedSubActions[cardSubActionIndex.coerceIn(0, focusedSubActions.lastIndex)]
                    val coresFocused = paneFocus == EmulatorProfilesPaneFocus.CORES

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConsoleHardwareEmblem(
                            consoleId = selectedAssignment.consoleId,
                            primaryAccent = selectedConsoleAccent,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = selectedAssignment.consoleName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Default: ${selectedAssignment.selectedEmulatorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedAssignment.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LazyColumn(
                            state = detailListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 48.dp, end = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (standalone.isNotEmpty()) {
                                item(key = "section_emulators") {
                                    EmulatorSectionHeader(
                                        title = "EMULATORS",
                                        subtitle = "${standalone.count { it.isInstalled }} installed  •  ${standalone.size} supported",
                                        accent = accent
                                    )
                                }
                                itemsIndexed(standalone, key = { _, opt -> opt.profileId }) { localIdx, option ->
                                    val isFocused = coresFocused && localIdx == focusedCoreIndex
                                    EmulatorOptionCard(
                                        option = option,
                                        isDefault = option.profileId == selectedAssignment.selectedProfileId,
                                        focused = isFocused,
                                        focusedSubAction = if (isFocused) focusedSubAction else null,
                                        retroArchInstalled = retroArchInstalled,
                                        accent = accent,
                                        isObtainiumInstalled = isObtainiumInstalled,
                                        onSelect = { onSelectEmulatorProfile(selectedAssignment.consoleId, option.profileId) },
                                        onGet = { onGetEmulator(option) },
                                        onRemove = { onRemoveCustomEmulator(selectedAssignment.consoleId, option.profileId) },
                                        onCycleScreen = { onCycleEmulatorScreen(option.profileId) },
                                        hasDualScreen = hasDualScreen
                                    )
                                }
                            }

                            if (retroArchCores.isNotEmpty()) {
                                item(key = "section_retroarch") {
                                    RetroArchSectionHeader(
                                        detectedBuild = detectedRetroArchBuild,
                                        coreCount = retroArchCores.size,
                                        isObtainiumInstalled = isObtainiumInstalled,
                                        accent = accent,
                                        showGlyph = coresFocused && focusedOption?.isRetroArchCore == true,
                                        onGetRetroArch = onGetRetroArch
                                    )
                                }
                                itemsIndexed(retroArchCores, key = { _, opt -> opt.profileId }) { localIdx, option ->
                                    val flatIdx = standalone.size + localIdx
                                    val isFocused = coresFocused && flatIdx == focusedCoreIndex
                                    EmulatorOptionCard(
                                        option = option,
                                        isDefault = option.profileId == selectedAssignment.selectedProfileId,
                                        focused = isFocused,
                                        focusedSubAction = if (isFocused) focusedSubAction else null,
                                        retroArchInstalled = retroArchInstalled,
                                        accent = accent,
                                        isObtainiumInstalled = isObtainiumInstalled,
                                        onSelect = { onSelectEmulatorProfile(selectedAssignment.consoleId, option.profileId) },
                                        onGet = onGetRetroArch,
                                        onRemove = {},
                                        onCycleScreen = { onCycleEmulatorScreen(option.profileId) },
                                        hasDualScreen = hasDualScreen
                                    )
                                }
                            }

                            item(key = "section_choose_other_app") {
                                ChooseOtherAppRow(
                                    focused = coresFocused && focusedCoreIndex == pickAppFlatIndex,
                                    accent = accent,
                                    onClick = { onOpenChooseOtherApp(selectedAssignment.consoleId) }
                                )
                            }
                        }
                        ConsoleLazyColumnScrollbar(
                            state = detailListState,
                            accentColor = accent,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }
}

private fun emulatorRailFocusBrush(highlightAlpha: Float, accent: Color): Brush =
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

@Composable
private fun EmulatorBrandRailRow(
    entry: EmulatorRailEntry.BrandHeader,
    focused: Boolean,
    condensed: Boolean,
    containsSelection: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val highlightAlpha by animateFloatAsState(
        targetValue = when {
            focused -> 1f
            condensed && containsSelection -> 0.72f
            entry.isExpanded -> 0.38f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "emulatorBrandHighlight_${entry.brand.name}"
    )
    val statusColor = if (entry.installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val brandAccent = ConsolePlatformPalette.forConsoleId(entry.representativeConsoleId).primaryAccent
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .background(emulatorRailFocusBrush(highlightAlpha, accent))
            .consoleClickable(onClick = onClick)
            .testTag("emulator_brand_${entry.brand.name.lowercase()}"),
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
        if (condensed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = entry.brand.shortCode,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = if (containsSelection) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (entry.isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                    contentDescription = if (entry.isExpanded) "Collapse ${entry.brand.label}" else "Expand ${entry.brand.label}",
                    tint = if (focused) LocalConsoleTheme.current.textStrong else LauncherColors.TextSecondary.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp)
                )
                ConsoleHardwareEmblem(
                    consoleId = entry.representativeConsoleId,
                    primaryAccent = brandAccent,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = entry.brand.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = if (focused) 15.sp else 14.sp,
                        fontWeight = if (focused || entry.isExpanded) FontWeight.ExtraBold else FontWeight.SemiBold
                    ),
                    color = if (focused || entry.isExpanded) LocalConsoleTheme.current.textStrong else LauncherColors.TextPrimary.copy(alpha = 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (focused) {
                    ControllerGlyph(button = "A", scale = 0.5f)
                }
                SmallTagBadge(text = "${entry.installedCount}/${entry.consoleCount}", color = statusColor)
            }
        }
    }
}

@Composable
private fun EmulatorConsoleRailRow(
    entry: EmulatorRailEntry.ConsoleItem,
    focused: Boolean,
    selected: Boolean,
    condensed: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val assignment = entry.assignment
    val highlightAlpha by animateFloatAsState(
        targetValue = when {
            focused -> 1f
            selected && condensed -> 0.9f
            selected -> 0.42f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "emulatorConsoleHighlight_${assignment.consoleId}"
    )
    val statusTint = if (assignment.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val consoleAccent = ConsolePlatformPalette.forConsoleId(assignment.consoleId).primaryAccent
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (condensed) 40.dp else 46.dp)
            .background(emulatorRailFocusBrush(highlightAlpha, accent))
            .consoleClickable(onClick = onClick)
            .testTag("emulator_profile_row_${assignment.consoleId}"),
        contentAlignment = Alignment.CenterStart
    ) {
        if (highlightAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(accent.copy(alpha = 0.95f * highlightAlpha))
            )
        }
        if (condensed) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ConsoleHardwareEmblem(
                    consoleId = assignment.consoleId,
                    primaryAccent = consoleAccent,
                    modifier = Modifier
                        .size(if (selected) 28.dp else 22.dp)
                        .graphicsLayer { alpha = if (selected) 1f else 0.55f }
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConsoleHardwareEmblem(
                    consoleId = assignment.consoleId,
                    primaryAccent = consoleAccent,
                    modifier = Modifier.size(24.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = assignment.consoleName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = if (focused || selected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (focused || selected) LocalConsoleTheme.current.textStrong else LauncherColors.TextPrimary.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusTint)
                        )
                        Text(
                            text = assignment.selectedEmulatorName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = statusTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (focused) {
                    ControllerGlyph(button = "A", scale = 0.5f)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SpacerWeight() {
    androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
}

@Composable
private fun EmulatorHeaderActionButton(
    label: String,
    glyph: String,
    focused: Boolean,
    accent: Color,
    darkBoxFill: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null
) {
    val theme = LocalConsoleTheme.current
    val shape = ConsolePlateShapes.Control
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(if (focused) accent.copy(alpha = if (theme.isLight) 0.14f else 0.20f) else darkBoxFill)
            .consoleClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ControllerGlyph(button = glyph, scale = 0.52f)
        leading?.invoke()
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorDisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.Bold
            ),
            color = if (focused) theme.textStrong else LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}

private fun computeDetailLazyIndex(
    focusedCoreIndex: Int,
    standaloneCount: Int,
    retroArchCount: Int
): Int {
    val totalOptions = standaloneCount + retroArchCount
    val clamped = focusedCoreIndex.coerceIn(0, totalOptions)
    return when {
        clamped < standaloneCount -> 1 + clamped // after EMULATORS header
        clamped < totalOptions -> {
            val beforeRa = if (standaloneCount > 0) 1 + standaloneCount else 0
            beforeRa + 1 + (clamped - standaloneCount) // after RETROARCH CORES header
        }
        else -> {
            val beforeRa = if (standaloneCount > 0) 1 + standaloneCount else 0
            val raBlock = if (retroArchCount > 0) 1 + retroArchCount else 0
            beforeRa + raBlock // bottom Choose Another App row
        }
    }
}

@Composable
private fun OptimizePresetTogglePill(
    label: String,
    glyph: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    focused: Boolean,
    activeColor: Color,
    darkBoxFill: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val shape = ConsolePlateShapes.Control
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(if (focused) activeColor.copy(alpha = if (theme.isLight) 0.14f else 0.18f) else darkBoxFill)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerGlyph(button = glyph, scale = 0.52f)
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active || focused) activeColor else theme.textSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 12.sp,
                    fontWeight = if (active || focused) FontWeight.ExtraBold else FontWeight.Medium
                ),
                color = if (active || focused) theme.textStrong else theme.textSecondary,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .width(if (active) 48.dp else 0.dp)
                .height(2.5.dp)
                .background(if (active) activeColor else Color.Transparent)
        )
    }
}

@Composable
private fun EmulatorSectionHeader(
    title: String,
    subtitle: String,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.1.sp
            ),
            color = accent
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp
            ),
            color = LauncherColors.TextMuted
        )
    }
}

@Composable
private fun RetroArchSectionHeader(
    detectedBuild: DetectedRetroArchBuild?,
    coreCount: Int,
    isObtainiumInstalled: Boolean,
    accent: Color,
    showGlyph: Boolean = false,
    onGetRetroArch: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = "RETROARCH CORES ($coreCount)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = accent
            )
            Text(
                text = if (detectedBuild != null) {
                    "Auto-using ${detectedBuild.label}"
                } else {
                    "RetroArch not installed on this device"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = if (detectedBuild != null) LauncherColors.StatusGreen else LauncherColors.AccentAmber
            )
        }
        if (detectedBuild == null) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LauncherColors.AccentAmber.copy(alpha = 0.16f))
                    .border(
                        width = 1.dp,
                        color = LauncherColors.AccentAmber.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .consoleClickable(onClick = onGetRetroArch)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("emulator_get_retroarch_button"),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showGlyph) ControllerGlyph(button = "Y", scale = 0.48f)
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = "Get RetroArch",
                    tint = LauncherColors.AccentAmber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isObtainiumInstalled) "Get in Obtainium" else "Get RetroArch",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.AccentAmber
                )
            }
        }
    }
}

@Composable
private fun EmulatorOptionCard(
    option: EmulatorOptionUi,
    isDefault: Boolean,
    focused: Boolean,
    accent: Color,
    isObtainiumInstalled: Boolean,
    onSelect: () -> Unit,
    onGet: () -> Unit,
    onRemove: () -> Unit,
    onCycleScreen: () -> Unit = {},
    focusedSubAction: EmulatorCardSubAction? = null,
    retroArchInstalled: Boolean = true,
    hasDualScreen: Boolean = true
) {
    val mainFocused = focused && (focusedSubAction == null || focusedSubAction == EmulatorCardSubAction.MAIN)
    fun ringWidth(action: EmulatorCardSubAction) = if (focused && focusedSubAction == action) 2.dp else 1.dp
    val theme = LocalConsoleTheme.current
    val washAlpha = if (focused) (if (theme.isLight) 0.11f else 0.17f) else if (isDefault) (if (theme.isLight) 0.05f else 0.06f) else 0f
    val statusColor = if (option.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val screenColor = when (option.preferredScreen) {
        PreferredAppScreen.DEFAULT -> theme.textMuted
        PreferredAppScreen.TOP_PRIMARY -> accent
        PreferredAppScreen.BOTTOM_SECONDARY -> LauncherColors.FocusCyan
    }
    val screenLabel = when (option.preferredScreen) {
        PreferredAppScreen.DEFAULT -> "AUTO"
        PreferredAppScreen.TOP_PRIMARY -> "TOP"
        PreferredAppScreen.BOTTOM_SECONDARY -> "BOTTOM"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emulator_core_option_${option.profileId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .then(
                    if (washAlpha > 0f) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                0.0f to (if (focused) accent else LauncherColors.AccentAmber).copy(alpha = washAlpha),
                                0.80f to (if (focused) accent else LauncherColors.AccentAmber).copy(alpha = washAlpha * 0.25f),
                                1.0f to Color.Transparent
                            )
                        )
                    } else {
                        Modifier
                    }
                )
                .consoleClickable(onClick = onSelect),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(if (focused) 38.dp else if (isDefault) 26.dp else 0.dp)
                    .background(
                        when {
                            mainFocused -> accent
                            focused -> accent.copy(alpha = 0.65f)
                            isDefault -> LauncherColors.AccentAmber.copy(alpha = 0.72f)
                            else -> Color.Transparent
                        }
                    )
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (mainFocused) {
                            ControllerGlyph(button = "A", scale = 0.5f)
                        }
                        if (isDefault) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Default emulator",
                                tint = LauncherColors.AccentAmber,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = option.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 14.sp,
                                fontWeight = if (focused || isDefault) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (focused) theme.textStrong else theme.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    // Inline status/tag strip placed cleanly below title so core names never truncate
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val techLine = if (option.isRetroArchCore && !option.coreName.isNullOrBlank()) {
                            option.coreName
                        } else {
                            option.packageName
                        }
                        Text(
                            text = techLine,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.5.sp
                            ),
                            color = if (focused) theme.textPrimary.copy(alpha = 0.85f) else theme.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (option.supportsRetroAchievements) {
                            SmallTagBadge(
                                text = if (option.isRaBestForConsole) "RA ★" else "RA",
                                color = LauncherColors.AccentAmber
                            )
                        }
                        if (option.isCustom) {
                            SmallTagBadge(text = "CUSTOM", color = accent)
                        }
                        if (option.isFromObtainiumRefresh) {
                            SmallTagBadge(text = "PACK", color = LauncherColors.FocusCyan)
                        }
                        if (isDefault) {
                            SmallTagBadge(text = "DEFAULT", color = LauncherColors.AccentAmber)
                        }
                    }

                    if (!option.raNote.isNullOrBlank()) {
                        Text(
                            text = option.raNote,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            ),
                            color = if (option.supportsRetroAchievements) {
                                theme.textSecondary
                            } else {
                                LauncherColors.AccentAmber.copy(alpha = 0.90f)
                            },
                            maxLines = 3,
                            overflow = TextOverflow.Clip
                        )
                    }
                }

                // Right-side status & contextual unboxed sub-actions (Screen cycle, Remove, Get)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasDualScreen) {
                        val scrActive = focused && focusedSubAction == EmulatorCardSubAction.SCREEN
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(screenColor.copy(alpha = if (scrActive) 0.24f else 0.10f))
                                .border(
                                    if (scrActive) 1.5.dp else 0.dp,
                                    if (scrActive) theme.textStrong else Color.Transparent,
                                    RoundedCornerShape(6.dp)
                                )
                                .consoleClickable(onClick = onCycleScreen)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("emulator_screen_badge_${option.profileId}")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (focused) ControllerGlyph(button = "X", scale = 0.46f)
                                Text(
                                    text = "SCR: $screenLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = screenColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (option.isCustom) {
                        val remActive = focused && focusedSubAction == EmulatorCardSubAction.REMOVE
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .background(LauncherColors.StatusRed.copy(alpha = if (remActive) 0.24f else 0.10f))
                                .border(
                                    width = if (remActive) 1.5.dp else 0.dp,
                                    color = if (remActive) theme.textStrong else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .consoleClickable(onClick = onRemove)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("emulator_remove_custom_${option.profileId}"),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (focused) ControllerGlyph(button = "LT", scale = 0.46f)
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove ${option.displayName}",
                                tint = LauncherColors.StatusRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Remove",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.StatusRed
                            )
                        }
                    } else if (!option.isInstalled && !option.isRetroArchCore && !option.downloadUrl.isNullOrBlank()) {
                        val getActive = focused && focusedSubAction == EmulatorCardSubAction.GET
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .background(LauncherColors.FocusCyan.copy(alpha = if (getActive) 0.24f else 0.10f))
                                .border(
                                    width = if (getActive) 1.5.dp else 0.dp,
                                    color = if (getActive) theme.textStrong else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .consoleClickable(onClick = onGet)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("emulator_get_${option.profileId}"),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (focused) ControllerGlyph(button = "Y", scale = 0.46f)
                            Icon(
                                imageVector = if (isObtainiumInstalled) Icons.Rounded.CloudDownload else Icons.Rounded.OpenInNew,
                                contentDescription = "Get ${option.displayName}",
                                tint = LauncherColors.FocusCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Get",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = LauncherColors.FocusCyan
                            )
                        }
                    } else if (!option.isInstalled && option.isRetroArchCore && !retroArchInstalled) {
                        val raFocused = focused && focusedSubAction == EmulatorCardSubAction.GET_RETROARCH
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .background(LauncherColors.AccentAmber.copy(alpha = if (raFocused) 0.24f else 0.10f))
                                .border(
                                    width = if (raFocused) 1.5.dp else 0.dp,
                                    color = if (raFocused) theme.textStrong else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .consoleClickable(onClick = onGet)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("emulator_get_retroarch_${option.profileId}"),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (focused) ControllerGlyph(button = "Y", scale = 0.46f)
                            Text(
                                text = "Get RetroArch",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = LauncherColors.AccentAmber
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (option.isInstalled) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(12.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                        }
                        Text(
                            text = if (option.isInstalled) "INSTALLED" else "MISSING",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = statusColor
                        )
                    }
                }
            }
        }
        ConsoleHairlineDivider(insetStart = 15.dp)
    }
}

@Composable
private fun SmallTagBadge(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = color
        )
    }
}

@Composable
private fun ChooseOtherAppRow(
    focused: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val washAlpha = if (focused) (if (theme.isLight) 0.11f else 0.17f) else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("emulator_choose_other_app_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .then(
                    if (washAlpha > 0f) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                0.0f to accent.copy(alpha = washAlpha),
                                0.80f to accent.copy(alpha = washAlpha * 0.25f),
                                1.0f to Color.Transparent
                            )
                        )
                    } else {
                        Modifier
                    }
                )
                .consoleClickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(if (focused) 34.dp else 0.dp)
                    .background(if (focused) accent else Color.Transparent)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Choose Another App on Device…",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (focused) theme.textStrong else theme.textPrimary
                    )
                    Text(
                        text = "Not listed above? Pick any installed Android app in one tap.",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (focused) ControllerGlyph(button = "A", scale = 0.5f)
                    Text(
                        text = "Browse",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accent
                    )
                }
            }
        }
        ConsoleHairlineDivider(insetStart = 47.dp)
    }
}

/**
 * Clean, zero-config full-screen installed app picker.
 * Shows real Android app icons, instant search, and one-tap assignment.
 */
@Composable
fun ChooseEmulatorAppFullScreenPage(
    consoleName: String,
    installedApps: List<InstalledAppInfo>,
    subPageCommands: SharedFlow<ControllerCommand>,
    onPickApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val pageBackground = theme.pageBackground
    val cardFill = theme.cardSurface
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var query by remember { mutableStateOf("") }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var searchKeyboardPulse by remember { mutableStateOf(0L) }
    val listState = rememberLazyListState()

    val filteredApps = remember(installedApps, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            installedApps
        } else {
            installedApps.filter { app ->
                app.shortcut.label.contains(trimmed, ignoreCase = true) ||
                    app.shortcut.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(filteredApps.size) {
        if (filteredApps.isEmpty()) {
            focusedIndex = -1
        } else if (focusedIndex >= filteredApps.size) {
            focusedIndex = (filteredApps.size - 1).coerceAtLeast(0)
        }
    }

    if (filteredApps.isNotEmpty() && focusedIndex >= 0) {
        KeepListItemVisible(
            state = listState,
            focusedIndex = focusedIndex.coerceIn(0, filteredApps.lastIndex)
        )
    }

    LaunchedEffect(subPageCommands, filteredApps) {
        subPageCommands.collect { command ->
            when (command) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    val next = (focusedIndex - 1).coerceAtLeast(-1)
                    if (next != focusedIndex) {
                        focusedIndex = next
                        onHapticTick()
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    if (filteredApps.isNotEmpty()) {
                        val next = (focusedIndex + 1).coerceAtMost(filteredApps.lastIndex)
                        if (next != focusedIndex) {
                            focusedIndex = next
                            onHapticTick()
                        } else {
                            onHapticBoundary()
                        }
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.CONFIRM -> {
                    if (focusedIndex == -1) {
                        onHapticConfirm()
                        searchKeyboardPulse += 1L
                    } else {
                        val chosen = filteredApps.getOrNull(focusedIndex)
                        if (chosen != null) {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onHapticConfirm()
                            onPickApp(chosen)
                        } else {
                            onHapticBoundary()
                        }
                    }
                }
                ControllerCommand.BACK -> onDismiss()
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("choose_emulator_app_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StylizedPageTitle(
            title = "Choose App for $consoleName",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Back",
                    accentColor = accent,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("choose_emulator_app_back_button")
                )
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            ConsoleDarkTextField(
                value = query,
                onValueChange = {
                    query = it
                    focusedIndex = 0
                },
                placeholder = "Search installed apps…",
                keyboardTitle = "Search Installed Apps",
                accentColor = accent,
                singleLine = true,
                clearable = true,
                controllerFocused = focusedIndex == -1,
                openKeyboardPulse = searchKeyboardPulse,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    if (filteredApps.isNotEmpty()) focusedIndex = 0
                }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("choose_emulator_app_search_input")
            )
            Text(
                text = "${filteredApps.size} apps",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextMuted
            )
        }

        if (filteredApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (installedApps.isEmpty()) {
                        "Loading installed apps…"
                    } else {
                        "No installed apps match \"$query\"."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextSecondary
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        filteredApps,
                        key = { _, app -> "${app.shortcut.packageName}/${app.shortcut.activityName}" }
                    ) { idx, app ->
                        val isFocused = idx == focusedIndex
                        val washAlpha = if (isFocused) (if (theme.isLight) 0.11f else 0.17f) else 0f
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("choose_emulator_app_item_${app.shortcut.packageName}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .then(
                                        if (washAlpha > 0f) {
                                            Modifier.background(
                                                Brush.horizontalGradient(
                                                    0.0f to accent.copy(alpha = washAlpha),
                                                    0.80f to accent.copy(alpha = washAlpha * 0.25f),
                                                    1.0f to Color.Transparent
                                                )
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .consoleClickable {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        onPickApp(app)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(if (isFocused) 34.dp else 0.dp)
                                        .background(if (isFocused) accent else Color.Transparent)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(7.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (app.icon != null) {
                                            Image(
                                                bitmap = app.icon,
                                                contentDescription = app.shortcut.label,
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Apps,
                                                contentDescription = null,
                                                tint = theme.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = app.shortcut.label,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = CollectorDisplayFontFamily,
                                                fontSize = 14.sp,
                                                fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.SemiBold
                                            ),
                                            color = if (isFocused) theme.textStrong else theme.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Clip
                                        )
                                        Text(
                                            text = app.shortcut.packageName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontSize = 10.5.sp
                                            ),
                                            color = theme.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Assign",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = CollectorDisplayFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isFocused) accent else theme.textSecondary
                                    )
                                }
                            }
                            ConsoleHairlineDivider(insetStart = 61.dp)
                        }
                    }
                }
                ConsoleLazyColumnScrollbar(
                    state = listState,
                    accentColor = accent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}
