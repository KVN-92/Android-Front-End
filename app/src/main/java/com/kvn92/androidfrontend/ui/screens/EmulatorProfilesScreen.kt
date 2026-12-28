package com.kvn92.androidfrontend.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.system.DetectedRetroArchBuild
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsoleDarkTextField
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.EmulatorOptionUi
import com.kvn92.androidfrontend.viewmodel.EmulatorProfilesPaneFocus
import kotlinx.coroutines.flow.SharedFlow

/**
 * Simplified two-pane Emulator Profiles screen:
 * - Header: Optimize for RA | Optimize for Perf toggle pills, Refresh Obtainium Pack, Back.
 * - Left 36%: All consoles with hardware emblem, readiness dot, and currently active emulator.
 * - Right 64%: Two clean sections — EMULATORS (installed first) and RETROARCH CORES
 *   (deduplicated cores auto-bound to installed RetroArch) — plus bottom
 *   "Choose Another App on Device…" row for one-tap alternative assignment.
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
    onCycleEmulatorScreen: (profileId: String) -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val consoleListState = rememberLazyListState()
    val detailListState = rememberLazyListState()

    val safeConsoleIdx = focusedConsoleIndex.coerceIn(0, (rows.size - 1).coerceAtLeast(0))
    val selectedAssignment = rows.getOrNull(safeConsoleIdx)

    KeepListItemVisible(
        state = consoleListState,
        focusedIndex = safeConsoleIdx
    )

    // Compute the LazyColumn item index corresponding to focusedCoreIndex (accounting for section headers).
    if (paneFocus == EmulatorProfilesPaneFocus.CORES && selectedAssignment != null) {
        val standaloneCount = selectedAssignment.standaloneOptions.size
        val raCount = selectedAssignment.retroArchCoreOptions.size
        val lazyIdx = computeDetailLazyIndex(
            focusedCoreIndex = focusedCoreIndex,
            standaloneCount = standaloneCount,
            retroArchCount = raCount
        )
        KeepListItemVisible(
            state = detailListState,
            focusedIndex = lazyIdx
        )
    }

    val pageBackground = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val darkBoxFill = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.80f)
    val dividerColor = if (isOled) {
        LauncherColors.TextPrimary.copy(alpha = 0.48f)
    } else {
        LauncherColors.TextPrimary.copy(alpha = 0.36f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("emulator_profiles_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Unified Page Title + Dual Optimize Mode Toggle + Refresh Pack + Back
        StylizedPageTitle(
            title = "Emulator Profiles",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OptimizePresetTogglePill(
                        label = "Optimize: RA",
                        icon = Icons.Rounded.EmojiEvents,
                        active = optimizationMode == EmulatorOptimizationMode.RETRO_ACHIEVEMENTS,
                        activeColor = LauncherColors.AccentAmber,
                        darkBoxFill = darkBoxFill,
                        onClick = { onOptimizeMode(EmulatorOptimizationMode.RETRO_ACHIEVEMENTS) },
                        modifier = Modifier.testTag("emulator_optimize_ra_button")
                    )
                    OptimizePresetTogglePill(
                        label = "Optimize: Perf",
                        icon = Icons.Rounded.Bolt,
                        active = optimizationMode == EmulatorOptimizationMode.PERFORMANCE,
                        activeColor = LauncherColors.FocusCyan,
                        darkBoxFill = darkBoxFill,
                        onClick = { onOptimizeMode(EmulatorOptimizationMode.PERFORMANCE) },
                        modifier = Modifier.testTag("emulator_optimize_perf_button")
                    )
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(darkBoxFill)
                            .border(
                                width = 1.dp,
                                color = accent.copy(alpha = if (isRefreshingPack) 0.85f else 0.42f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .consoleClickable(enabled = !isRefreshingPack, onClick = onRefreshPack)
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("emulator_refresh_pack_button"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRefreshingPack) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = accent,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Obtainium Emulation Pack",
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = if (isRefreshingPack) "Refreshing…" else "Refresh Pack",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                    ConsoleActionPillButton(
                        label = "Back",
                        accentColor = accent,
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("emulator_profiles_back_button")
                    )
                }
            }
        )

        // Subtle Pack Metadata + Controller Hint Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildString {
                    append(packStatusLabel)
                    if (isObtainiumInstalled) append("  •  Obtainium Ready")
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (paneFocus == EmulatorProfilesPaneFocus.CONSOLES) {
                    "► / A Pick Emulator  •  Y Refresh Pack"
                } else {
                    "A Set Default  •  X Screen  •  Y Get / Refresh  •  ◄ / B Consoles"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextMuted,
                maxLines = 1
            )
        }

        // Accent hairline divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.55f),
                            LauncherColors.TextPrimary.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )

        if (rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No console profiles found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextSecondary
                )
            }
        } else {
            // Master-Detail Split: Console List Left (36%) + Emulators & RetroArch Cores Right (64%)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                // LEFT PANE: Consoles Rail
                Box(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            alpha = if (paneFocus == EmulatorProfilesPaneFocus.CONSOLES) 1f else 0.78f
                        }
                        .padding(end = 6.dp)
                        .testTag("emulator_consoles_pane")
                ) {
                    LazyColumn(
                        state = consoleListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(rows, key = { _, assignment -> assignment.consoleId }) { idx, assignment ->
                            val isSelectedConsole = idx == safeConsoleIdx
                            val isConsoleFocused = isSelectedConsole && paneFocus == EmulatorProfilesPaneFocus.CONSOLES
                            val statusTint = if (assignment.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                            val consoleAccent = ConsolePlatformPalette.forConsoleId(assignment.consoleId).primaryAccent
                            val rowShape = RoundedCornerShape(10.dp)

                            val bgBrush = when {
                                isConsoleFocused -> Brush.horizontalGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.28f),
                                        accent.copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                )
                                isSelectedConsole -> Brush.horizontalGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                )
                                else -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clip(rowShape)
                                    .background(bgBrush)
                                    .border(
                                        width = if (isConsoleFocused) 1.5.dp else if (isSelectedConsole) 1.dp else 0.dp,
                                        color = when {
                                            isConsoleFocused -> accent
                                            isSelectedConsole -> accent.copy(alpha = 0.42f)
                                            else -> Color.Transparent
                                        },
                                        shape = rowShape
                                    )
                                    .consoleClickable { onFocusConsole(idx, true) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("emulator_profile_row_${assignment.consoleId}"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ConsoleHardwareEmblem(
                                    consoleId = assignment.consoleId,
                                    primaryAccent = consoleAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = assignment.consoleName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = CollectorDisplayFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isSelectedConsole) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (isSelectedConsole) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.86f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = statusTint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    ConsoleLazyColumnScrollbar(
                        state = consoleListState,
                        accentColor = accent,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }

                // Crisp 2dp Solid Dividing Edge matching Settings
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(dividerColor)
                )

                // RIGHT PANE: Two Clear Sections (EMULATORS + RETROARCH CORES) + Choose Another App
                Column(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight()
                        .padding(start = 14.dp)
                        .testTag("emulator_cores_pane"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedAssignment != null) {
                        val selectedConsoleAccent = ConsolePlatformPalette.forConsoleId(selectedAssignment.consoleId).primaryAccent
                        val standalone = selectedAssignment.standaloneOptions
                        val retroArchCores = selectedAssignment.retroArchCoreOptions
                        val pickAppFlatIndex = selectedAssignment.availableOptions.size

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
                                contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                // Section 1: EMULATORS (Standalone + Picked Device Apps)
                                if (standalone.isNotEmpty()) {
                                    item(key = "section_emulators") {
                                        EmulatorSectionHeader(
                                            title = "EMULATORS",
                                            subtitle = "${standalone.count { it.isInstalled }} installed  •  ${standalone.size} supported",
                                            accent = accent
                                        )
                                    }
                                    itemsIndexed(
                                        standalone,
                                        key = { _, opt -> opt.profileId }
                                    ) { localIdx, option ->
                                        val isDefault = option.profileId == selectedAssignment.selectedProfileId
                                        val isFocused = paneFocus == EmulatorProfilesPaneFocus.CORES && localIdx == focusedCoreIndex
                                        EmulatorOptionCard(
                                            option = option,
                                            isDefault = isDefault,
                                            focused = isFocused,
                                            accent = accent,
                                            isOled = isOled,
                                            isObtainiumInstalled = isObtainiumInstalled,
                                            onSelect = {
                                                onSelectEmulatorProfile(selectedAssignment.consoleId, option.profileId)
                                            },
                                            onGet = { onGetEmulator(option) },
                                            onRemove = {
                                                onRemoveCustomEmulator(selectedAssignment.consoleId, option.profileId)
                                            },
                                            onCycleScreen = { onCycleEmulatorScreen(option.profileId) }
                                        )
                                    }
                                }

                                // Section 2: RETROARCH CORES (Deduplicated single-entry cores)
                                if (retroArchCores.isNotEmpty()) {
                                    item(key = "section_retroarch") {
                                        RetroArchSectionHeader(
                                            detectedBuild = detectedRetroArchBuild,
                                            coreCount = retroArchCores.size,
                                            isObtainiumInstalled = isObtainiumInstalled,
                                            accent = accent,
                                            onGetRetroArch = onGetRetroArch
                                        )
                                    }
                                    itemsIndexed(
                                        retroArchCores,
                                        key = { _, opt -> opt.profileId }
                                    ) { localIdx, option ->
                                        val flatIdx = standalone.size + localIdx
                                        val isDefault = option.profileId == selectedAssignment.selectedProfileId
                                        val isFocused = paneFocus == EmulatorProfilesPaneFocus.CORES && flatIdx == focusedCoreIndex
                                        EmulatorOptionCard(
                                            option = option,
                                            isDefault = isDefault,
                                            focused = isFocused,
                                            accent = accent,
                                            isOled = isOled,
                                            isObtainiumInstalled = isObtainiumInstalled,
                                            onSelect = {
                                                onSelectEmulatorProfile(selectedAssignment.consoleId, option.profileId)
                                            },
                                            onGet = onGetRetroArch,
                                            onRemove = {},
                                            onCycleScreen = { onCycleEmulatorScreen(option.profileId) }
                                        )
                                    }
                                }

                                // Bottom Alternative Row: Choose Another App on Device…
                                item(key = "section_choose_other_app") {
                                    val isFocused = paneFocus == EmulatorProfilesPaneFocus.CORES &&
                                        focusedCoreIndex == pickAppFlatIndex
                                    ChooseOtherAppRow(
                                        focused = isFocused,
                                        accent = accent,
                                        isOled = isOled,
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    activeColor: Color,
    darkBoxFill: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = ConsolePlateShapes.Control
    val activeTextColor = if (activeColor.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(if (active) activeColor else darkBoxFill)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) activeColor else LauncherColors.TextPrimary.copy(alpha = 0.22f),
                shape = shape
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) activeTextColor else activeColor,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorDisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
            ),
            color = if (active) activeTextColor else LauncherColors.TextPrimary,
            maxLines = 1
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
    isOled: Boolean,
    isObtainiumInstalled: Boolean,
    onSelect: () -> Unit,
    onGet: () -> Unit,
    onRemove: () -> Unit,
    onCycleScreen: () -> Unit = {}
) {
    val theme = LocalConsoleTheme.current
    val cardShape = RoundedCornerShape(11.dp)
    val statusColor = if (option.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val screenColor = when (option.preferredScreen) {
        PreferredAppScreen.DEFAULT -> LauncherColors.TextMuted
        PreferredAppScreen.TOP_PRIMARY -> accent
        PreferredAppScreen.BOTTOM_SECONDARY -> LauncherColors.FocusCyan
    }
    val screenLabel = when (option.preferredScreen) {
        PreferredAppScreen.DEFAULT -> "AUTO"
        PreferredAppScreen.TOP_PRIMARY -> "TOP"
        PreferredAppScreen.BOTTOM_SECONDARY -> "BOTTOM"
    }
    val cardBg = when {
        focused -> accent.copy(alpha = if (isOled) 0.18f else 0.15f)
        isDefault -> if (isOled) Color(0xFF0A0E16) else theme.backgroundElevated.copy(alpha = 0.92f)
        else -> if (isOled) Color(0xFF06080C) else theme.backgroundElevated.copy(alpha = 0.68f)
    }
    val borderColor = when {
        focused -> accent
        isDefault -> LauncherColors.AccentAmber.copy(alpha = 0.65f)
        else -> LauncherColors.TextPrimary.copy(alpha = 0.14f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(cardShape)
            .background(cardBg)
            .border(
                width = if (focused) 2.dp else if (isDefault) 1.25.dp else 1.dp,
                color = borderColor,
                shape = cardShape
            )
            .consoleClickable(onClick = onSelect)
            .padding(horizontal = 13.dp, vertical = 9.dp)
            .testTag("emulator_core_option_${option.profileId}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDefault) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Default emulator",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = option.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (focused || isDefault) FontWeight.ExtraBold else FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary,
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

            // Subtitle: core filename (for RA cores) or package ID, plus RA note if present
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
                color = if (focused) LauncherColors.TextPrimary.copy(alpha = 0.85f) else LauncherColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!option.raNote.isNullOrBlank()) {
                Text(
                    text = option.raNote,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    ),
                    color = if (option.supportsRetroAchievements) {
                        LauncherColors.TextSecondary
                    } else {
                        LauncherColors.AccentAmber.copy(alpha = 0.90f)
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right-side status & contextual action (Screen cycle, Remove on custom, Get on missing standalone)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(screenColor.copy(alpha = 0.14f))
                    .border(1.dp, screenColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .consoleClickable(onClick = onCycleScreen)
                    .padding(horizontal = 7.dp, vertical = 4.dp)
                    .testTag("emulator_screen_badge_${option.profileId}")
            ) {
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

            if (option.isCustom) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LauncherColors.StatusRed.copy(alpha = 0.14f))
                        .border(
                            width = 1.dp,
                            color = LauncherColors.StatusRed.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .consoleClickable(onClick = onRemove)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("emulator_remove_custom_${option.profileId}"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LauncherColors.FocusCyan.copy(alpha = 0.16f))
                        .border(
                            width = 1.dp,
                            color = LauncherColors.FocusCyan.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .consoleClickable(onClick = onGet)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("emulator_get_${option.profileId}"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(statusColor.copy(alpha = 0.16f))
                    .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (option.isInstalled) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(11.dp)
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

@Composable
private fun SmallTagBadge(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.58f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 1.5.dp)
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
    isOled: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val shape = RoundedCornerShape(11.dp)
    val bg = when {
        focused -> accent.copy(alpha = if (isOled) 0.22f else 0.18f)
        else -> if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.72f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(bg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) accent else accent.copy(alpha = 0.45f),
                shape = shape
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("emulator_choose_other_app_row"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp)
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
                color = LauncherColors.TextPrimary
            )
            Text(
                text = "Not listed above? Pick any installed Android app in one tap.",
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val pageBackground = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardFill = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.78f)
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
                        val shape = RoundedCornerShape(10.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(shape)
                                .background(if (isFocused) accent.copy(alpha = 0.16f) else cardFill)
                                .border(
                                    width = if (isFocused) 2.dp else 1.dp,
                                    color = if (isFocused) accent else LauncherColors.TextPrimary.copy(alpha = 0.14f),
                                    shape = shape
                                )
                                .consoleClickable {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onPickApp(app)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("choose_emulator_app_item_${app.shortcut.packageName}"),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(LauncherColors.TextPrimary.copy(alpha = 0.08f)),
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
                                        tint = LauncherColors.TextSecondary,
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
                                        fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold
                                    ),
                                    color = LauncherColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.shortcut.packageName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 10.5.sp
                                    ),
                                    color = LauncherColors.TextMuted,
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
                                color = if (isFocused) accent else LauncherColors.TextSecondary
                            )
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
