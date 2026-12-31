package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.ui.theme.LocalConsoleLogoVariant
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.ScreenStudioRow
import com.kvn92.arcds.viewmodel.StudioTab
import com.kvn92.arcds.viewmodel.UnifiedScreenStudioReducer
import com.kvn92.arcds.viewmodel.UnifiedScreenStudioUiState

/**
 * Full-screen, edge-to-edge, 7-tab **Screen Studio** powering BOTH:
 * - **Customize Console Screen** (`LibraryScreenScope.CONSOLE_SCREEN`)
 * - **Customize Games Screen** (`LibraryScreenScope.GAMES_SCREEN`)
 *
 * - Single-Screen landscape: full-bleed live preview left | hairline divider | full-height Studio right.
 * - Dual-Screen: full-screen edge-to-edge Studio on Screen 1 | full-bleed live preview on Screen 2.
 */
@Composable
fun UnifiedScreenStudioWindow(
    studioState: UnifiedScreenStudioUiState,
    isDualScreenActive: Boolean,
    reduceMotion: Boolean,
    realConsoleDeck: List<LibraryDeckItem>,
    realGames: List<GameItem>,
    onSelectTab: (StudioTab) -> Unit,
    onFocusRow: (Int) -> Unit,
    onAdjustRow: (ScreenStudioRow, Int) -> Unit,
    onResetRow: (ScreenStudioRow) -> Unit,
    onResetDefaults: () -> Unit,
    onLoadSlot: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onClearSlot: (Int) -> Unit,
    onCopyToOtherProfile: () -> Unit,
    onCopyFromOtherScreen: () -> Unit,
    onClearConsoleOverride: () -> Unit,
    onOpenShareCode: () -> Unit,
    onDismissShareCode: () -> Unit,
    onImportShareCode: (String) -> Boolean,
    onExportLayoutLog: () -> Unit = {},
    onToggleDemoDeck: () -> Unit,
    onToggleModifiedOnly: () -> Unit,
    onToggleCompareSaved: () -> Unit,
    onToggleAutoSpin: (Int) -> Unit,
    onSetPreviewIndex: (Int) -> Unit,
    onSave: (Boolean) -> Unit,
    onRequestClose: () -> Unit,
    onDismissDiscardConfirm: () -> Unit,
    onDiscardAndClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        when {
            studioState.showShareCodeDialog -> onDismissShareCode()
            studioState.showDiscardConfirm -> onDismissDiscardConfirm()
            else -> onRequestClose()
        }
    }

    val previewCount = remember(studioState.scope, studioState.useDemoDeck, realConsoleDeck.size, realGames.size) {
        if (studioState.scope == LibraryScreenScope.CONSOLE_SCREEN) {
            (if (studioState.useDemoDeck || realConsoleDeck.isEmpty()) LibraryStudioDemoData.demoConsoles.size else realConsoleDeck.size)
                .coerceAtLeast(1)
        } else {
            (if (studioState.useDemoDeck || realGames.isEmpty()) LibraryStudioDemoData.demoGames.size else realGames.size)
                .coerceAtLeast(1)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090E18))
            .testTag("unified_screen_studio_${studioState.scope.name.lowercase()}")
    ) {
        val isWideSingleScreen = !isDualScreenActive && maxWidth >= 680.dp

        if (isDualScreenActive) {
            // Dual-Screen: full-screen edge-to-edge Studio on Screen 1
            StudioSingleColumnEditor(
                studioState = studioState,
                previewCount = previewCount,
                applyTopStatusBarPadding = true,
                onSelectTab = onSelectTab,
                onFocusRow = onFocusRow,
                onAdjustRow = onAdjustRow,
                onResetRow = onResetRow,
                onResetDefaults = onResetDefaults,
                onLoadSlot = onLoadSlot,
                onSaveSlot = onSaveSlot,
                onClearSlot = onClearSlot,
                onCopyToOtherProfile = onCopyToOtherProfile,
                onCopyFromOtherScreen = onCopyFromOtherScreen,
                onClearConsoleOverride = onClearConsoleOverride,
                onOpenShareCode = onOpenShareCode,
                onExportLayoutLog = onExportLayoutLog,
                onToggleDemoDeck = onToggleDemoDeck,
                onToggleModifiedOnly = onToggleModifiedOnly,
                onToggleCompareSaved = onToggleCompareSaved,
                onToggleAutoSpin = onToggleAutoSpin,
                onSave = onSave,
                onRequestClose = onRequestClose,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isWideSingleScreen) {
            val previewLogoVariant = if (studioState.scope == LibraryScreenScope.CONSOLE_SCREEN) {
                studioState.displayedConsoleLogoVariant
            } else {
                LocalConsoleLogoVariant.current
            }
            Row(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalConsoleLogoVariant provides previewLogoVariant) {
                    LibraryCustomizationLivePreviewStage(
                        scope = studioState.scope,
                        config = studioState.displayedPreviewConfig,
                        isSingleScreenProfile = studioState.activeProfileSingleScreen,
                        focusedIndex = studioState.previewIndex,
                        realConsoleDeck = realConsoleDeck,
                        realGames = realGames,
                        useDemoDeck = studioState.useDemoDeck,
                        reduceMotion = reduceMotion,
                        compareSavedBadge = studioState.isComparingSaved,
                        onFocusedIndexChange = onSetPreviewIndex,
                        modifier = Modifier
                            .weight(0.50f)
                            .fillMaxHeight()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )
                StudioSingleColumnEditor(
                    studioState = studioState,
                    previewCount = previewCount,
                    applyTopStatusBarPadding = true,
                    onSelectTab = onSelectTab,
                    onFocusRow = onFocusRow,
                    onAdjustRow = onAdjustRow,
                    onResetRow = onResetRow,
                    onResetDefaults = onResetDefaults,
                    onLoadSlot = onLoadSlot,
                    onSaveSlot = onSaveSlot,
                    onClearSlot = onClearSlot,
                    onCopyToOtherProfile = onCopyToOtherProfile,
                    onCopyFromOtherScreen = onCopyFromOtherScreen,
                    onClearConsoleOverride = onClearConsoleOverride,
                    onOpenShareCode = onOpenShareCode,
                    onExportLayoutLog = onExportLayoutLog,
                    onToggleDemoDeck = onToggleDemoDeck,
                    onToggleModifiedOnly = onToggleModifiedOnly,
                    onToggleCompareSaved = onToggleCompareSaved,
                    onToggleAutoSpin = onToggleAutoSpin,
                    onSave = onSave,
                    onRequestClose = onRequestClose,
                    modifier = Modifier
                        .weight(0.50f)
                        .fillMaxHeight()
                )
            }
        } else {
            val previewLogoVariant = if (studioState.scope == LibraryScreenScope.CONSOLE_SCREEN) {
                studioState.displayedConsoleLogoVariant
            } else {
                LocalConsoleLogoVariant.current
            }
            Column(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalConsoleLogoVariant provides previewLogoVariant) {
                    LibraryCustomizationLivePreviewStage(
                        scope = studioState.scope,
                        config = studioState.displayedPreviewConfig,
                        isSingleScreenProfile = studioState.activeProfileSingleScreen,
                        focusedIndex = studioState.previewIndex,
                        realConsoleDeck = realConsoleDeck,
                        realGames = realGames,
                        useDemoDeck = studioState.useDemoDeck,
                        reduceMotion = reduceMotion,
                        compareSavedBadge = studioState.isComparingSaved,
                        onFocusedIndexChange = onSetPreviewIndex,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.38f)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )
                StudioSingleColumnEditor(
                    studioState = studioState,
                    previewCount = previewCount,
                    applyTopStatusBarPadding = false,
                    onSelectTab = onSelectTab,
                    onFocusRow = onFocusRow,
                    onAdjustRow = onAdjustRow,
                    onResetRow = onResetRow,
                    onResetDefaults = onResetDefaults,
                    onLoadSlot = onLoadSlot,
                    onSaveSlot = onSaveSlot,
                    onClearSlot = onClearSlot,
                    onCopyToOtherProfile = onCopyToOtherProfile,
                    onCopyFromOtherScreen = onCopyFromOtherScreen,
                    onClearConsoleOverride = onClearConsoleOverride,
                    onOpenShareCode = onOpenShareCode,
                    onExportLayoutLog = onExportLayoutLog,
                    onToggleDemoDeck = onToggleDemoDeck,
                    onToggleModifiedOnly = onToggleModifiedOnly,
                    onToggleCompareSaved = onToggleCompareSaved,
                    onToggleAutoSpin = onToggleAutoSpin,
                    onSave = onSave,
                    onRequestClose = onRequestClose,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.62f)
                )
            }
        }

        if (studioState.showDiscardConfirm) {
            StudioConfirmDialog(
                title = "Unsaved Changes",
                message = "Save your ${studioState.scope.label} customization before returning to Settings?",
                confirmLabel = "Save & Exit",
                secondaryLabel = "Discard",
                cancelLabel = "Keep Editing",
                onConfirm = { onSave(true) },
                onSecondary = onDiscardAndClose,
                onDismiss = onDismissDiscardConfirm
            )
        }

        if (studioState.showShareCodeDialog) {
            StudioShareCodeDialog(
                currentCode = studioState.activeDraftConfig.toShareCode(),
                onImportCode = onImportShareCode,
                onDismiss = onDismissShareCode
            )
        }
    }
}

@Composable
private fun StudioSingleColumnEditor(
    studioState: UnifiedScreenStudioUiState,
    previewCount: Int,
    applyTopStatusBarPadding: Boolean,
    onSelectTab: (StudioTab) -> Unit,
    onFocusRow: (Int) -> Unit,
    onAdjustRow: (ScreenStudioRow, Int) -> Unit,
    onResetRow: (ScreenStudioRow) -> Unit,
    onResetDefaults: () -> Unit,
    onLoadSlot: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onClearSlot: (Int) -> Unit,
    onCopyToOtherProfile: () -> Unit,
    onCopyFromOtherScreen: () -> Unit,
    onClearConsoleOverride: () -> Unit,
    onOpenShareCode: () -> Unit,
    onExportLayoutLog: () -> Unit,
    onToggleDemoDeck: () -> Unit,
    onToggleModifiedOnly: () -> Unit,
    onToggleCompareSaved: () -> Unit,
    onToggleAutoSpin: (Int) -> Unit,
    onSave: (Boolean) -> Unit,
    onRequestClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val visibleRows = studioState.visibleRows
    val listState = rememberLazyListState()

    LaunchedEffect(studioState.activeTab, studioState.focusedRowIndex, visibleRows.size) {
        if (visibleRows.isNotEmpty()) {
            listState.animateScrollToItem(studioState.focusedRowIndex.coerceIn(0, visibleRows.lastIndex))
        }
    }

    val scopeBadge = buildString {
        append(if (studioState.activeProfileSingleScreen) "Single-Screen" else "Dual-Screen")
        if (studioState.scope == LibraryScreenScope.GAMES_SCREEN && !studioState.overrideConsoleId.isNullOrBlank()) {
            val label = studioState.availableOverrideConsoles
                .firstOrNull { it.first == studioState.overrideConsoleId }?.second
                ?: studioState.overrideConsoleId.uppercase()
            append(" • $label")
        }
        append(" • ${studioState.activeDraftConfig.shortSummary()}")
    }

    Column(
        modifier = modifier.background(Color(0xFF0B111E))
    ) {
        // Edge-to-edge Top Header Row (Back, Title + Scope badge, Save button)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (applyTopStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onRequestClose,
                modifier = Modifier.testTag("studio_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = Color.White
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Customize ${studioState.scope.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = scopeBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.primaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = { onSave(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (studioState.hasUnsavedChanges) theme.primaryAccent else Color.White.copy(alpha = 0.14f),
                    contentColor = if (studioState.hasUnsavedChanges) Color.Black else Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("studio_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = "Save",
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (studioState.hasUnsavedChanges) " Save*" else " Save",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Edge-to-edge utility action strip (Demo, Modified, Auto-Spin, Compare)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            item(key = "demo") {
                StudioUtilityChip(
                    label = "Demo Deck",
                    active = studioState.useDemoDeck,
                    icon = Icons.Rounded.AutoAwesome,
                    testTagName = "studio_chip_demo",
                    onClick = onToggleDemoDeck
                )
            }
            item(key = "modified") {
                StudioUtilityChip(
                    label = "Modified",
                    active = studioState.showModifiedOnly,
                    icon = Icons.Rounded.FilterList,
                    testTagName = "studio_chip_modified",
                    onClick = onToggleModifiedOnly
                )
            }
            item(key = "spin") {
                StudioUtilityChip(
                    label = if (studioState.isAutoSpinEnabled) "Stop Spin" else "Auto-Spin",
                    active = studioState.isAutoSpinEnabled,
                    icon = if (studioState.isAutoSpinEnabled) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    testTagName = "studio_chip_spin",
                    onClick = { onToggleAutoSpin(previewCount) }
                )
            }
            item(key = "compare") {
                StudioUtilityChip(
                    label = "Compare",
                    active = studioState.isComparingSaved,
                    icon = Icons.Rounded.Compare,
                    accentColor = Color(0xFFFFC857),
                    testTagName = "studio_chip_compare",
                    onClick = onToggleCompareSaved
                )
            }
            item(key = "save_log") {
                StudioUtilityChip(
                    label = "Save Log",
                    active = false,
                    icon = Icons.Rounded.Description,
                    accentColor = Color(0xFF4ADE80),
                    testTagName = "studio_chip_save_log",
                    onClick = onExportLayoutLog
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.08f))
        )

        // Edge-to-edge 7-Tab Underline Bar
        StudioTabBar(
            activeTab = studioState.activeTab,
            onSelectTab = onSelectTab
        )

        if (!studioState.statusBanner.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.primaryAccent.copy(alpha = 0.18f))
                    .padding(horizontal = 18.dp, vertical = 7.dp)
            ) {
                Text(
                    text = studioState.statusBanner,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Flush, unboxed full-width scrollable list of rows
        if (visibleRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No modified settings in ${studioState.activeTab.shortLabel}. Tap Modified to show all.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.70f),
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("studio_single_column_list"),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                itemsIndexed(visibleRows, key = { _, row -> row.name }) { idx, row ->
                    val isFocused = idx == studioState.focusedRowIndex
                    when (row) {
                        ScreenStudioRow.CUSTOM_SLOT_1,
                        ScreenStudioRow.CUSTOM_SLOT_2,
                        ScreenStudioRow.CUSTOM_SLOT_3 -> {
                            val slotIdx = when (row) {
                                ScreenStudioRow.CUSTOM_SLOT_1 -> 0
                                ScreenStudioRow.CUSTOM_SLOT_2 -> 1
                                else -> 2
                            }
                            StudioCustomSlotRow(
                                slotNumber = slotIdx + 1,
                                savedConfig = studioState.customSlots.getOrNull(slotIdx),
                                isFocused = isFocused,
                                testTagName = "studio_row_${row.name.lowercase()}",
                                onFocus = { onFocusRow(idx) },
                                onLoad = { onLoadSlot(slotIdx) },
                                onSave = { onSaveSlot(slotIdx) },
                                onClear = { onClearSlot(slotIdx) }
                            )
                        }

                        ScreenStudioRow.CLEAR_CONSOLE_OVERRIDE -> StudioActionRow(
                            title = row.label,
                            subtitle = "Revert this console back to the global Games Screen style",
                            icon = Icons.Rounded.DeleteSweep,
                            isFocused = isFocused,
                            destructive = true,
                            testTagName = "studio_row_${row.name.lowercase()}",
                            onClick = {
                                onFocusRow(idx)
                                onClearConsoleOverride()
                            }
                        )

                        ScreenStudioRow.COPY_TO_OTHER_PROFILE -> StudioActionRow(
                            title = if (studioState.activeProfileSingleScreen) {
                                "Copy to Dual-Screen Profile"
                            } else {
                                "Copy to Single-Screen Profile"
                            },
                            subtitle = "Clone current layout into the other display profile",
                            icon = Icons.Rounded.ContentCopy,
                            isFocused = isFocused,
                            testTagName = "studio_row_${row.name.lowercase()}",
                            onClick = {
                                onFocusRow(idx)
                                onCopyToOtherProfile()
                            }
                        )

                        ScreenStudioRow.COPY_FROM_OTHER_SCREEN -> StudioActionRow(
                            title = if (studioState.scope == LibraryScreenScope.CONSOLE_SCREEN) {
                                "Copy Style from Games Screen"
                            } else {
                                "Copy Style from Console Screen"
                            },
                            subtitle = "Pull the active look from the other screen",
                            icon = Icons.Rounded.SwapHoriz,
                            isFocused = isFocused,
                            testTagName = "studio_row_${row.name.lowercase()}",
                            onClick = {
                                onFocusRow(idx)
                                onCopyFromOtherScreen()
                            }
                        )

                        ScreenStudioRow.SHARE_CODE_TOOL -> StudioActionRow(
                            title = row.label,
                            subtitle = "Copy or paste a compact ARCDS1: layout code",
                            icon = Icons.Rounded.QrCode2,
                            isFocused = isFocused,
                            testTagName = "studio_row_${row.name.lowercase()}",
                            onClick = {
                                onFocusRow(idx)
                                onOpenShareCode()
                            }
                        )

                        ScreenStudioRow.EXPORT_LAYOUT_LOG -> StudioActionRow(
                            title = row.label,
                            subtitle = "Save Console & Games layout log (including draft) to /ArcDS/logs/ + clipboard",
                            icon = Icons.Rounded.Description,
                            isFocused = isFocused,
                            testTagName = "studio_row_${row.name.lowercase()}",
                            onClick = {
                                onFocusRow(idx)
                                onExportLayoutLog()
                            }
                        )

                        ScreenStudioRow.RESET_SCREEN_DEFAULTS -> StudioActionRow(
                            title = row.label,
                            subtitle = "Restore ${studioState.scope.label} defaults for this profile",
                            icon = Icons.Rounded.RestartAlt,
                            isFocused = isFocused,
                            destructive = true,
                            testTagName = "studio_row_${row.name.lowercase()}",
                            onClick = {
                                onFocusRow(idx)
                                onResetDefaults()
                            }
                        )

                        else -> {
                            val isModified = UnifiedScreenStudioReducer.isRowModified(
                                row = row,
                                config = studioState.activeDraftConfig,
                                defaultConfig = studioState.defaultConfigForActiveProfile,
                                consoleLogoVariant = studioState.draftConsoleLogoVariant
                            )
                            val valueText = UnifiedScreenStudioReducer.valueLabel(studioState, row)
                            StudioOneLineRow(
                                label = row.label,
                                valueLabel = valueText,
                                isFocused = isFocused,
                                isModified = isModified,
                                testTagName = "studio_row_${row.name.lowercase()}",
                                onFocus = { onFocusRow(idx) },
                                onDecrement = { onAdjustRow(row, -1) },
                                onIncrement = { onAdjustRow(row, +1) },
                                onResetRow = if (isModified) ({ onResetRow(row) }) else null
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.10f))
        )

        // Bottom controller hint bar
        Text(
            text = "L1/R1 Tabs • ◀/▶ Tune • Y Reset Row • X Compare • L2 Modified • R2 Quick Save • B Back",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.54f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

/**
 * Live interactive preview stage shared by [UnifiedScreenStudioWindow] (Single-Screen split)
 * and [com.kvn92.arcds.ui.screens.CompanionBrowsingSurface] (Dual-Screen Screen 2 live stage).
 */
@Composable
fun LibraryCustomizationLivePreviewStage(
    scope: LibraryScreenScope,
    config: LibraryScreenCustomizationConfig,
    isSingleScreenProfile: Boolean,
    focusedIndex: Int,
    realConsoleDeck: List<LibraryDeckItem>,
    realGames: List<GameItem>,
    useDemoDeck: Boolean,
    reduceMotion: Boolean,
    compareSavedBadge: Boolean = false,
    onFocusedIndexChange: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val consoleTheme = LocalConsoleTheme.current
    val effectiveConsoles = remember(realConsoleDeck, useDemoDeck) {
        if (useDemoDeck || realConsoleDeck.isEmpty()) LibraryStudioDemoData.demoConsoles else realConsoleDeck
    }
    val orderedConsoles = remember(effectiveConsoles, config.smartFoldersPlacement, config.consoleSortOrder) {
        InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(effectiveConsoles, config)
    }
    val effectiveGames = remember(realGames, useDemoDeck) {
        if (useDemoDeck || realGames.isEmpty()) LibraryStudioDemoData.demoGames else realGames
    }

    Box(
        modifier = modifier
            .background(consoleTheme.pageBackground)
            .testTag("studio_live_preview_stage_${scope.name.lowercase()}")
    ) {
        if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
            val safeIdx = focusedIndex.coerceIn(0, (orderedConsoles.size - 1).coerceAtLeast(0))
            InterchangeableConsoleStage(
                items = orderedConsoles,
                focusedIndex = safeIdx,
                config = config,
                isSingleScreenMode = isSingleScreenProfile,
                reduceMotion = reduceMotion,
                onDeckItemFocus = onFocusedIndexChange,
                onDeckItemClick = onFocusedIndexChange,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val safeIdx = focusedIndex.coerceIn(0, (effectiveGames.size - 1).coerceAtLeast(0))
            InterchangeableGamesStage(
                games = effectiveGames,
                focusedIndex = safeIdx,
                folderTitle = if (useDemoDeck || realGames.isEmpty()) "Demo Library" else "Game Library",
                config = config,
                isSingleScreenMode = isSingleScreenProfile,
                reduceMotion = reduceMotion,
                onGameFocus = onFocusedIndexChange,
                onGameClick = onFocusedIndexChange,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (compareSavedBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(consoleTheme.cardSurfaceStrong)
                    .border(1.dp, consoleTheme.primaryAccent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "COMPARING SAVED",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = consoleTheme.primaryAccent
                )
            }
        }
    }
}

