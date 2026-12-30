package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.LibraryCustomizationHubRow
import com.kvn92.arcds.viewmodel.LibraryCustomizationHubUiState

/**
 * Shared live interactive preview stage rendered in:
 * - Single-Screen Hub & Studio (left 52% pane)
 * - Dual-Screen Screen 2 (`CompanionBrowsingSurface`) full-bleed stage
 *
 * Automatically swaps between [InterchangeableConsoleStage] and [InterchangeableGamesStage],
 * falling back to [LibraryStudioDemoData] whenever `useDemoDeck` is enabled or the user's
 * real library is currently empty.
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
    val theme = LocalConsoleTheme.current
    val effectiveDeck = remember(realConsoleDeck, useDemoDeck, config.consoleSortOrder, config.smartFoldersPlacement) {
        val raw = if (useDemoDeck || realConsoleDeck.isEmpty()) LibraryStudioDemoData.demoConsoles else realConsoleDeck
        InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(raw, config)
    }
    val effectiveGames = remember(realGames, useDemoDeck) {
        if (useDemoDeck || realGames.isEmpty()) LibraryStudioDemoData.demoGames else realGames
    }
    val isShowingDemo = useDemoDeck ||
        (scope == LibraryScreenScope.CONSOLE_SCREEN && realConsoleDeck.isEmpty()) ||
        (scope == LibraryScreenScope.GAMES_SCREEN && realGames.isEmpty())

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A101B), Color(0xFF05080F))
                )
            )
            .border(1.dp, theme.glassBorder.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
            .testTag("library_customization_live_preview")
    ) {
        if (scope == LibraryScreenScope.CONSOLE_SCREEN) {
            val safeIdx = focusedIndex.coerceIn(0, (effectiveDeck.size - 1).coerceAtLeast(0))
            InterchangeableConsoleStage(
                items = effectiveDeck,
                focusedIndex = safeIdx,
                config = config,
                isSingleScreenMode = isSingleScreenProfile,
                reduceMotion = reduceMotion,
                showFloatingPrompts = false,
                onDeckItemFocus = onFocusedIndexChange,
                onDeckItemClick = onFocusedIndexChange,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val safeIdx = focusedIndex.coerceIn(0, (effectiveGames.size - 1).coerceAtLeast(0))
            InterchangeableGamesStage(
                games = effectiveGames,
                focusedIndex = safeIdx,
                folderTitle = if (isShowingDemo) "Sample Console" else "Game Library",
                config = config,
                isSingleScreenMode = isSingleScreenProfile,
                reduceMotion = reduceMotion,
                sortLabel = "A–Z",
                filterLabel = "All",
                activeEmulatorLabel = "RetroArch",
                onGameFocus = onFocusedIndexChange,
                onGameClick = onFocusedIndexChange,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle floating live preview status chip in top-left corner
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewPill(
                text = "${scope.label} • ${if (isSingleScreenProfile) "Single" else "Dual"}",
                accent = theme.primaryAccent
            )
            if (compareSavedBadge) {
                PreviewPill(text = "SAVED", accent = Color(0xFFFFC857))
            }
            if (isShowingDemo) {
                PreviewPill(text = "DEMO", accent = Color(0xFF7BE3FF))
            }
        }
    }
}

@Composable
private fun PreviewPill(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xC80A101A))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Full-screen **Library Customization Hub** window launched from
 * **Settings → Appearance → Library Customization**.
 *
 * - Strictly single-column menu on BOTH Single-Screen and Dual-Screen.
 * - Single-Screen: 52% live context-aware preview on Left | 48% single-column Hub on Right.
 * - Dual-Screen: centered single-column Hub menu on Screen 1 while Screen 2 renders full-bleed live preview.
 */
@Composable
fun LibraryCustomizationHubWindow(
    hubState: LibraryCustomizationHubUiState,
    preferences: LauncherPreferences,
    isDualScreenActive: Boolean,
    reduceMotion: Boolean,
    realConsoleDeck: List<LibraryDeckItem>,
    realGames: List<GameItem>,
    onClose: () -> Unit,
    onFocusRow: (Int) -> Unit,
    onToggleProfile: (Boolean) -> Unit,
    onOpenConsoleStudio: () -> Unit,
    onOpenGamesStudio: () -> Unit,
    onCycleBundle: (Int) -> Unit,
    onApplyBundle: () -> Unit,
    onToggleDemoDeck: () -> Unit,
    onStepPreview: (Int) -> Unit,
    onRequestResetAll: () -> Unit,
    onConfirmResetAll: () -> Unit,
    onDismissResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        if (hubState.showResetAllConfirm) onDismissResetAll() else onClose()
    }

    val theme = LocalConsoleTheme.current
    val previewScope = hubState.previewScope
    val previewConfig = remember(preferences, previewScope, hubState.activeProfileSingleScreen) {
        if (previewScope == LibraryScreenScope.CONSOLE_SCREEN) {
            preferences.resolveConsoleScreenConfig(hubState.activeProfileSingleScreen)
        } else {
            preferences.resolveGamesScreenConfig(hubState.activeProfileSingleScreen)
        }
    }
    val previewIndex = if (previewScope == LibraryScreenScope.GAMES_SCREEN) {
        hubState.previewGameIndex
    } else {
        hubState.previewConsoleIndex
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xF6090E18))
            .padding(14.dp)
            .testTag("library_customization_hub_window")
    ) {
        val isWideSingleScreen = !isDualScreenActive && maxWidth >= 680.dp

        if (isDualScreenActive) {
            // Dual-Screen: centered strictly single-column Hub on Screen 1 (Screen 2 hosts live preview)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                HubSingleColumnMenu(
                    hubState = hubState,
                    preferences = preferences,
                    showDualScreenPreviewHint = true,
                    onClose = onClose,
                    onFocusRow = onFocusRow,
                    onToggleProfile = onToggleProfile,
                    onOpenConsoleStudio = onOpenConsoleStudio,
                    onOpenGamesStudio = onOpenGamesStudio,
                    onCycleBundle = onCycleBundle,
                    onApplyBundle = onApplyBundle,
                    onToggleDemoDeck = onToggleDemoDeck,
                    onStepPreview = onStepPreview,
                    onRequestResetAll = onRequestResetAll,
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                )
            }
        } else if (isWideSingleScreen) {
            // Landscape Single-Screen: 52% live preview left | 48% strictly single-column Hub right
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LibraryCustomizationLivePreviewStage(
                    scope = previewScope,
                    config = previewConfig,
                    isSingleScreenProfile = hubState.activeProfileSingleScreen,
                    focusedIndex = previewIndex,
                    realConsoleDeck = realConsoleDeck,
                    realGames = realGames,
                    useDemoDeck = hubState.useDemoDeck,
                    reduceMotion = reduceMotion,
                    onFocusedIndexChange = { idx ->
                        val delta = idx - previewIndex
                        if (delta != 0) onStepPreview(delta)
                    },
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                )
                HubSingleColumnMenu(
                    hubState = hubState,
                    preferences = preferences,
                    showDualScreenPreviewHint = false,
                    onClose = onClose,
                    onFocusRow = onFocusRow,
                    onToggleProfile = onToggleProfile,
                    onOpenConsoleStudio = onOpenConsoleStudio,
                    onOpenGamesStudio = onOpenGamesStudio,
                    onCycleBundle = onCycleBundle,
                    onApplyBundle = onApplyBundle,
                    onToggleDemoDeck = onToggleDemoDeck,
                    onStepPreview = onStepPreview,
                    onRequestResetAll = onRequestResetAll,
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                )
            }
        } else {
            // Portrait / narrow Single-Screen: compact live preview top | single-column Hub below
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LibraryCustomizationLivePreviewStage(
                    scope = previewScope,
                    config = previewConfig,
                    isSingleScreenProfile = hubState.activeProfileSingleScreen,
                    focusedIndex = previewIndex,
                    realConsoleDeck = realConsoleDeck,
                    realGames = realGames,
                    useDemoDeck = hubState.useDemoDeck,
                    reduceMotion = reduceMotion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.40f)
                )
                HubSingleColumnMenu(
                    hubState = hubState,
                    preferences = preferences,
                    showDualScreenPreviewHint = false,
                    onClose = onClose,
                    onFocusRow = onFocusRow,
                    onToggleProfile = onToggleProfile,
                    onOpenConsoleStudio = onOpenConsoleStudio,
                    onOpenGamesStudio = onOpenGamesStudio,
                    onCycleBundle = onCycleBundle,
                    onApplyBundle = onApplyBundle,
                    onToggleDemoDeck = onToggleDemoDeck,
                    onStepPreview = onStepPreview,
                    onRequestResetAll = onRequestResetAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.60f)
                )
            }
        }

        if (hubState.showResetAllConfirm) {
            StudioConfirmDialog(
                title = "Reset All Library Customizations?",
                message = "This restores Console Screen and Games Screen layouts (Single-Screen, Dual-Screen, and per-console overrides) back to ArcDS defaults.",
                confirmLabel = "Reset All",
                destructive = true,
                onConfirm = onConfirmResetAll,
                onDismiss = onDismissResetAll
            )
        }
    }
}

@Composable
private fun HubSingleColumnMenu(
    hubState: LibraryCustomizationHubUiState,
    preferences: LauncherPreferences,
    showDualScreenPreviewHint: Boolean,
    onClose: () -> Unit,
    onFocusRow: (Int) -> Unit,
    onToggleProfile: (Boolean) -> Unit,
    onOpenConsoleStudio: () -> Unit,
    onOpenGamesStudio: () -> Unit,
    onCycleBundle: (Int) -> Unit,
    onApplyBundle: () -> Unit,
    onToggleDemoDeck: () -> Unit,
    onStepPreview: (Int) -> Unit,
    onRequestResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val listState = rememberLazyListState()
    LaunchedEffect(hubState.focusedRowIndex) {
        listState.animateScrollToItem(hubState.focusedRowIndex.coerceIn(0, LibraryCustomizationHubRow.entries.lastIndex))
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xD80D1422))
            .border(1.dp, theme.glassBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("hub_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Library Customization",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = if (showDualScreenPreviewHint) {
                        "Live preview on Screen 2 • Applies to Library & RomM"
                    } else {
                        "Interchangeable layouts • Applies to Library & RomM"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.66f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StudioUtilityChip(
                label = if (hubState.useDemoDeck) "Demo On" else "Demo",
                active = hubState.useDemoDeck,
                icon = Icons.Rounded.AutoAwesome,
                testTagName = "hub_demo_toggle",
                onClick = onToggleDemoDeck
            )
            IconButton(
                onClick = { onStepPreview(-1) },
                modifier = Modifier.testTag("hub_preview_prev")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous preview item",
                    tint = Color.White.copy(alpha = 0.80f)
                )
            }
            IconButton(
                onClick = { onStepPreview(+1) },
                modifier = Modifier.testTag("hub_preview_next")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next preview item",
                    tint = Color.White.copy(alpha = 0.80f)
                )
            }
        }

        if (!hubState.statusBanner.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.primaryAccent.copy(alpha = 0.18f))
                    .border(1.dp, theme.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = hubState.statusBanner,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Strictly single-column Hub rows
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("hub_single_column_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            // 1. Quick Profile Switcher
            item(key = LibraryCustomizationHubRow.PROFILE_SWITCHER.name) {
                val isFocused = hubState.focusedRow == LibraryCustomizationHubRow.PROFILE_SWITCHER
                StudioOneLineRow(
                    label = "Active Profile",
                    valueLabel = if (hubState.activeProfileSingleScreen) "Single-Screen" else "Dual-Screen",
                    isFocused = isFocused,
                    isModified = false,
                    testTagName = "hub_profile_switcher",
                    onFocus = { onFocusRow(LibraryCustomizationHubRow.PROFILE_SWITCHER.ordinal) },
                    onDecrement = { onToggleProfile(!hubState.activeProfileSingleScreen) },
                    onIncrement = { onToggleProfile(!hubState.activeProfileSingleScreen) }
                )
            }

            // 2. Customize Console Screen (shows BOTH Single-Screen & Dual-Screen status badges)
            item(key = LibraryCustomizationHubRow.CUSTOMIZE_CONSOLE_SCREEN.name) {
                HubScreenEntryCard(
                    title = "Customize Console Screen",
                    subtitle = "3D Carousel, Grid, List, Cover Strip & Details",
                    icon = Icons.Rounded.ViewCarousel,
                    singleSummary = preferences.singleScreenConsoleConfig.shortSummary(),
                    dualSummary = preferences.dualScreenConsoleConfig.shortSummary(),
                    activeProfileSingleScreen = hubState.activeProfileSingleScreen,
                    isFocused = hubState.focusedRow == LibraryCustomizationHubRow.CUSTOMIZE_CONSOLE_SCREEN,
                    testTagName = "hub_customize_console_screen",
                    onClick = {
                        onFocusRow(LibraryCustomizationHubRow.CUSTOMIZE_CONSOLE_SCREEN.ordinal)
                        onOpenConsoleStudio()
                    }
                )
            }

            // 3. Customize Games Screen (shows BOTH Single-Screen & Dual-Screen status badges)
            item(key = LibraryCustomizationHubRow.CUSTOMIZE_GAMES_SCREEN.name) {
                val overrideCount = preferences.gamesPerConsoleOverrides.size
                val sub = if (overrideCount > 0) {
                    "List, Grid, 3D Carousel, Strip • $overrideCount console override${if (overrideCount == 1) "" else "s"}"
                } else {
                    "List, Grid, 3D Carousel, Strip & Per-Console Overrides"
                }
                HubScreenEntryCard(
                    title = "Customize Games Screen",
                    subtitle = sub,
                    icon = Icons.Rounded.SportsEsports,
                    singleSummary = preferences.singleScreenGamesConfig.shortSummary(),
                    dualSummary = preferences.dualScreenGamesConfig.shortSummary(),
                    activeProfileSingleScreen = hubState.activeProfileSingleScreen,
                    isFocused = hubState.focusedRow == LibraryCustomizationHubRow.CUSTOMIZE_GAMES_SCREEN,
                    testTagName = "hub_customize_games_screen",
                    onClick = {
                        onFocusRow(LibraryCustomizationHubRow.CUSTOMIZE_GAMES_SCREEN.ordinal)
                        onOpenGamesStudio()
                    }
                )
            }

            // 4. Unified Look Bundle (styles BOTH Console & Games Screens together)
            item(key = LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE.name) {
                val isFocused = hubState.focusedRow == LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE
                val bundle = hubState.selectedBundle
                val bgColor = if (isFocused) theme.primaryAccent.copy(alpha = 0.20f) else theme.glassSurface.copy(alpha = 0.68f)
                val borderColor = if (isFocused) theme.primaryAccent else theme.glassBorder.copy(alpha = 0.72f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .border(if (isFocused) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
                        .clickable { onFocusRow(LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE.ordinal) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("hub_unified_look_bundle"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Unified Look Bundle",
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Unified Look Bundle",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = bundle.summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                onFocusRow(LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE.ordinal)
                                onCycleBundle(-1)
                            },
                            modifier = Modifier.testTag("hub_bundle_prev")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous Look Bundle",
                                tint = Color.White
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.30f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = bundle.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                onFocusRow(LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE.ordinal)
                                onCycleBundle(+1)
                            },
                            modifier = Modifier.testTag("hub_bundle_next")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next Look Bundle",
                                tint = Color.White
                            )
                        }
                        Button(
                            onClick = {
                                onFocusRow(LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE.ordinal)
                                onApplyBundle()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hub_bundle_apply")
                        ) {
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 5. Reset All Customizations
            item(key = LibraryCustomizationHubRow.RESET_ALL.name) {
                StudioActionRow(
                    title = "Reset All Customizations",
                    subtitle = "Restore Console & Games screens for both profiles",
                    icon = Icons.Rounded.RestartAlt,
                    isFocused = hubState.focusedRow == LibraryCustomizationHubRow.RESET_ALL,
                    destructive = true,
                    testTagName = "hub_reset_all",
                    onClick = {
                        onFocusRow(LibraryCustomizationHubRow.RESET_ALL.ordinal)
                        onRequestResetAll()
                    }
                )
            }
        }

        // Bottom controller hint bar
        Text(
            text = "D-Pad Navigate • A Open / Apply • L1/R1 Preview • Y Demo Deck • B Back",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.56f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HubScreenEntryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    singleSummary: String,
    dualSummary: String,
    activeProfileSingleScreen: Boolean,
    isFocused: Boolean,
    testTagName: String,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val bgColor = if (isFocused) theme.primaryAccent.copy(alpha = 0.22f) else theme.glassSurface.copy(alpha = 0.70f)
    val borderColor = if (isFocused) theme.primaryAccent else theme.glassBorder.copy(alpha = 0.72f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(bgColor)
            .border(if (isFocused) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTagName),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(theme.primaryAccent.copy(alpha = 0.22f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.70f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isFocused) theme.primaryAccent else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp)
            )
        }

        // Dual status badges at a glance (Single-Screen + Dual-Screen)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProfileStatusBadge(
                prefix = "Single",
                summary = singleSummary,
                isActiveProfile = activeProfileSingleScreen,
                modifier = Modifier.weight(1f)
            )
            ProfileStatusBadge(
                prefix = "Dual",
                summary = dualSummary,
                isActiveProfile = !activeProfileSingleScreen,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProfileStatusBadge(
    prefix: String,
    summary: String,
    isActiveProfile: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (isActiveProfile) theme.primaryAccent.copy(alpha = 0.20f)
                else Color.Black.copy(alpha = 0.28f)
            )
            .border(
                width = 1.dp,
                color = if (isActiveProfile) theme.primaryAccent.copy(alpha = 0.78f) else theme.glassBorder.copy(alpha = 0.55f),
                shape = RoundedCornerShape(9.dp)
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "$prefix:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isActiveProfile) theme.primaryAccent else Color.White.copy(alpha = 0.64f),
            maxLines = 1
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = if (isActiveProfile) 0.96f else 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
