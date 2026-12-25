package com.kvn92.androidfrontend.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.focus.FocusRequester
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
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
import com.kvn92.androidfrontend.ui.components.ConsoleDarkTextField
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.androidfrontend.ui.components.ConsoleMechanicalSwitch
import com.kvn92.androidfrontend.ui.components.ConsoleScrollStateScrollbar
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.ConsoleValueStepper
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
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorBuilderPane
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorFormField
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorFormNavigator
import com.kvn92.androidfrontend.viewmodel.CustomEmulatorNavState
import com.kvn92.androidfrontend.viewmodel.EmulatorFilterTab
import com.kvn92.androidfrontend.viewmodel.EmulatorOptionUi
import com.kvn92.androidfrontend.viewmodel.EmulatorProfilesPaneFocus
import kotlinx.coroutines.flow.SharedFlow

/**
 * Revamped full-screen Master-Detail Emulator Profiles page:
 * - Left 36%: scrollable console list with hardware emblem & readiness dot.
 * - Right 64%: full-width selectable cards for every compatible emulator & RetroArch core
 *   showing untruncated display name, Installed/Missing badge, core filename / package ID, and Default star.
 */
@Composable
fun EmulatorProfilesFullScreenPage(
    allRows: List<ConsoleEmulatorAssignment>,
    filteredRows: List<ConsoleEmulatorAssignment>,
    customEmulators: List<EmulatorProfile>,
    selectedTab: EmulatorFilterTab,
    focusedConsoleIndex: Int,
    paneFocus: EmulatorProfilesPaneFocus,
    focusedCoreIndex: Int,
    onSelectTab: (EmulatorFilterTab) -> Unit,
    onFocusConsole: (Int, Boolean) -> Unit,
    onSelectEmulatorProfile: (consoleId: String, profileId: String) -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onDeleteCustomEmulator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val consoleListState = rememberLazyListState()
    val coreListState = rememberLazyListState()
    val customListState = rememberLazyListState()

    val installedCount = remember(allRows) { allRows.count { it.isInstalled } }
    val missingCount = (allRows.size - installedCount).coerceAtLeast(0)
    val readinessProgress = if (allRows.isNotEmpty()) installedCount.toFloat() / allRows.size.toFloat() else 0f
    val statusColor = if (installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val safeConsoleIdx = focusedConsoleIndex.coerceIn(0, (filteredRows.size - 1).coerceAtLeast(0))
    val selectedAssignment = filteredRows.getOrNull(safeConsoleIdx)

    if (selectedTab == EmulatorFilterTab.CUSTOM) {
        KeepListItemVisible(
            state = customListState,
            focusedIndex = focusedConsoleIndex.coerceIn(0, (customEmulators.size - 1).coerceAtLeast(0))
        )
    } else {
        KeepListItemVisible(
            state = consoleListState,
            focusedIndex = safeConsoleIdx
        )
        if (paneFocus == EmulatorProfilesPaneFocus.CORES && selectedAssignment != null) {
            KeepListItemVisible(
                state = coreListState,
                focusedIndex = focusedCoreIndex.coerceIn(
                    0,
                    (selectedAssignment.availableOptions.size - 1).coerceAtLeast(0)
                )
            )
        }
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
        // Unified 26sp Borderless Page Title + Top-Right Actions
        StylizedPageTitle(
            title = "Emulator Profiles",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConsoleActionPillButton(
                        label = "+ Custom Core",
                        accentColor = accent,
                        primary = true,
                        onClick = onOpenCustomBuilder,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("emulator_add_custom_header_button")
                    )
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

        // Filter Tabs Row (All / Installed / Missing / Custom) + LB/RB Hint
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmulatorFilterTab.entries.forEach { tab ->
                    val count = when (tab) {
                        EmulatorFilterTab.ALL -> allRows.size
                        EmulatorFilterTab.INSTALLED -> installedCount
                        EmulatorFilterTab.MISSING -> missingCount
                        EmulatorFilterTab.CUSTOM -> customEmulators.size
                    }
                    val active = tab == selectedTab
                    val pillShape = RoundedCornerShape(8.dp)
                    val activeTextColor = if (accent.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(pillShape)
                            .background(if (active) accent else darkBoxFill)
                            .border(
                                width = 1.dp,
                                color = if (active) accent else LauncherColors.TextPrimary.copy(alpha = 0.18f),
                                shape = pillShape
                            )
                            .consoleClickable { onSelectTab(tab) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("emulator_filter_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${tab.label} ($count)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (active) activeTextColor else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = if (selectedTab == EmulatorFilterTab.CUSTOM) {
                    "LB / RB Tabs  •  A Remove"
                } else if (paneFocus == EmulatorProfilesPaneFocus.CONSOLES) {
                    "LB / RB Tabs  •  ► / A Inspect Cores"
                } else {
                    "A Set Default  •  ◄ / B Consoles"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextMuted
            )
        }

        // Compact Readiness Bar
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EMULATOR READINESS • $installedCount / ${allRows.size} SYSTEMS READY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = LauncherColors.TextSecondary
                )
                Text(
                    text = "${(readinessProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = statusColor
                )
            }
            ConsoleSegmentedBar(
                progress = readinessProgress,
                accentColor = statusColor,
                segments = 28,
                height = 5.dp,
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp)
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
        }

        // Main Body: Custom Tab OR Master-Detail Split
        if (selectedTab == EmulatorFilterTab.CUSTOM) {
            if (customEmulators.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = accent.copy(alpha = 0.85f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No Custom Emulators Yet",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LauncherColors.TextPrimary
                        )
                        Text(
                            text = "Link any standalone Android emulator or fork to launch ROMs for your systems.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LauncherColors.TextSecondary
                        )
                        ConsoleActionPillButton(
                            label = "+ Add Custom Emulator",
                            accentColor = accent,
                            primary = true,
                            onClick = onOpenCustomBuilder,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("emulator_empty_custom_cta")
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    LazyColumn(
                        state = customListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                    itemsIndexed(customEmulators, key = { _, item -> item.id }) { idx, custom ->
                        val focused = idx == focusedConsoleIndex
                        val cardShape = RoundedCornerShape(10.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(if (focused) accent.copy(alpha = 0.14f) else darkBoxFill)
                                .border(
                                    width = if (focused) 2.dp else 1.dp,
                                    color = if (focused) accent else LauncherColors.TextPrimary.copy(alpha = 0.16f),
                                    shape = cardShape
                                )
                                .consoleClickable { onDeleteCustomEmulator(custom.id) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("custom_emulator_row_${custom.id}"),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val consoleAccent = ConsolePlatformPalette.forConsoleId(custom.consoleId).primaryAccent
                            ConsoleHardwareEmblem(
                                consoleId = custom.consoleId,
                                primaryAccent = consoleAccent,
                                modifier = Modifier.size(30.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = custom.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = LauncherColors.TextPrimary,
                                    maxLines = 2
                                )
                                Text(
                                    text = "${custom.consoleId.uppercase()}  •  ${custom.packageName}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 11.sp
                                    ),
                                    color = LauncherColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
                                    .consoleClickable { onDeleteCustomEmulator(custom.id) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove custom emulator",
                                    tint = LauncherColors.StatusRed,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = LauncherColors.StatusRed
                                )
                            }
                        }
                    }
                    }
                    ConsoleLazyColumnScrollbar(
                        state = customListState,
                        accentColor = accent,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        } else if (filteredRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (selectedTab) {
                        EmulatorFilterTab.INSTALLED -> "No installed Android emulators detected yet."
                        EmulatorFilterTab.MISSING -> "Every console system has an installed emulator ready!"
                        else -> "No console profiles found."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextSecondary
                )
            }
        } else {
            // Master-Detail Split: Console List Left (36%) + Compatible Emulator/Core Cards Right (64%)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                // LEFT PANE: Consoles List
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
                    itemsIndexed(filteredRows, key = { _, assignment -> assignment.consoleId }) { idx, assignment ->
                        val isSelectedConsole = idx == safeConsoleIdx
                        val isConsoleFocused = isSelectedConsole && paneFocus == EmulatorProfilesPaneFocus.CONSOLES
                        val statusTint = if (assignment.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                        val consoleAccent = ConsolePlatformPalette.forConsoleId(assignment.consoleId).primaryAccent
                        val rowShape = RoundedCornerShape(10.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(rowShape)
                                .background(
                                    when {
                                        isConsoleFocused -> accent.copy(alpha = 0.18f)
                                        isSelectedConsole -> accent.copy(alpha = 0.10f)
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    width = if (isConsoleFocused) 2.dp else if (isSelectedConsole) 1.dp else 0.dp,
                                    color = when {
                                        isConsoleFocused -> accent
                                        isSelectedConsole -> accent.copy(alpha = 0.45f)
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
                                        text = if (assignment.isInstalled) "Installed" else "Missing",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = statusTint,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "• ${assignment.availableOptions.size} ${if (assignment.availableOptions.size == 1) "core" else "cores"}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 10.sp
                                        ),
                                        color = LauncherColors.TextMuted,
                                        maxLines = 1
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

                // RIGHT PANE: Full-Width Compatible Emulators & RetroArch Cores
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
                                    text = "${selectedAssignment.availableOptions.size} compatible emulators & cores  •  Select any row to set as default",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextSecondary,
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
                                state = coreListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                            itemsIndexed(
                                selectedAssignment.availableOptions,
                                key = { _, opt -> opt.profileId }
                            ) { coreIdx, option ->
                                val isDefault = option.profileId == selectedAssignment.selectedProfileId
                                val isFocused = paneFocus == EmulatorProfilesPaneFocus.CORES && coreIdx == focusedCoreIndex
                                EmulatorCoreOptionCard(
                                    option = option,
                                    isDefault = isDefault,
                                    focused = isFocused,
                                    accent = accent,
                                    isOled = isOled,
                                    onClick = {
                                        onSelectEmulatorProfile(selectedAssignment.consoleId, option.profileId)
                                    }
                                )
                            }
                            }
                            ConsoleLazyColumnScrollbar(
                                state = coreListState,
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

@Composable
private fun EmulatorCoreOptionCard(
    option: EmulatorOptionUi,
    isDefault: Boolean,
    focused: Boolean,
    accent: Color,
    isOled: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val cardShape = RoundedCornerShape(11.dp)
    val statusColor = if (option.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val cardBg = when {
        focused -> accent.copy(alpha = if (isOled) 0.18f else 0.15f)
        isDefault -> (if (isOled) Color(0xFF0A0E16) else theme.backgroundElevated.copy(alpha = 0.92f))
        else -> (if (isOled) Color(0xFF06080C) else theme.backgroundElevated.copy(alpha = 0.68f))
    }
    val borderColor = when {
        focused -> accent
        isDefault -> LauncherColors.AccentAmber.copy(alpha = 0.65f)
        else -> LauncherColors.TextPrimary.copy(alpha = 0.14f)
    }

    Column(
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
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("emulator_core_option_${option.profileId}"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isDefault) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Default emulator",
                    tint = LauncherColors.AccentAmber,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = option.displayName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = if (focused || isDefault) FontWeight.ExtraBold else FontWeight.Bold
                ),
                color = LauncherColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (option.isCustom) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "CUSTOM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accent
                    )
                }
            }
            if (isDefault) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(LauncherColors.AccentAmber.copy(alpha = 0.18f))
                        .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "DEFAULT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = LauncherColors.AccentAmber
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(statusColor.copy(alpha = 0.16f))
                    .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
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

        // Full untruncated core filename & Android package ID metadata line
        val metadataLine = buildString {
            if (!option.coreName.isNullOrBlank()) {
                append("Core: ")
                append(option.coreName)
                append("   •   ")
            }
            append(option.packageName)
        }
        Text(
            text = metadataLine,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 15.sp
            ),
            color = if (focused) LauncherColors.TextPrimary.copy(alpha = 0.88f) else LauncherColors.TextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Full-screen two-column Add Custom Emulator builder:
 * - Left 56%: Platform stepper + text inputs + Set Default switch + Save CTA.
 * - Right 44%: Scrollable installed Android apps picker for one-tap / one-button auto-fill.
 * Fully navigable with D-pad, right stick, A, and B via [CustomEmulatorFormNavigator].
 */
@Composable
fun AddCustomEmulatorFullScreenPage(
    availableConsoles: List<ConsoleEmulatorAssignment>,
    installedApps: List<InstalledAppInfo>,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSave: (
        consoleId: String,
        displayName: String,
        packageName: String,
        activityName: String,
        launchAction: String,
        uriExtraKey: String,
        setAsDefault: Boolean
    ) -> Unit,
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
    val darkBoxFill = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.84f)
    val dividerColor = if (isOled) {
        LauncherColors.TextPrimary.copy(alpha = 0.48f)
    } else {
        LauncherColors.TextPrimary.copy(alpha = 0.36f)
    }
    val buttonTextColor = if (accent.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val displayNameReq = remember { FocusRequester() }
    val packageNameReq = remember { FocusRequester() }
    val activityNameReq = remember { FocusRequester() }
    val launchActionReq = remember { FocusRequester() }
    val uriExtraKeyReq = remember { FocusRequester() }

    var consoleIndex by remember { mutableIntStateOf(0) }
    var displayName by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var activityName by remember { mutableStateOf("") }
    var launchAction by remember { mutableStateOf("android.intent.action.VIEW") }
    var uriExtraKey by remember { mutableStateOf("") }
    var setAsDefault by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var navState by remember { mutableStateOf(CustomEmulatorNavState()) }

    val appsListState = rememberLazyListState()
    val selectedConsole = availableConsoles.getOrNull(consoleIndex)
    val canSave = displayName.isNotBlank() && packageName.isNotBlank()

    if (navState.pane == CustomEmulatorBuilderPane.INSTALLED_APPS && installedApps.isNotEmpty()) {
        KeepListItemVisible(
            state = appsListState,
            focusedIndex = navState.appIndex.coerceIn(0, installedApps.lastIndex)
        )
    }

    fun applyInstalledApp(app: InstalledAppInfo) {
        if (displayName.isBlank()) displayName = app.shortcut.label
        packageName = app.shortcut.packageName
        activityName = app.shortcut.activityName
        validationError = null
    }

    fun submitSave() {
        if (!canSave) {
            validationError = "Enter both a Display Name and Package Name (or pick an installed app on the right)."
            onHapticBoundary()
            return
        }
        validationError = null
        focusManager.clearFocus()
        keyboardController?.hide()
        val cid = selectedConsole?.consoleId ?: "snes"
        onHapticConfirm()
        onSave(cid, displayName, packageName, activityName, launchAction, uriExtraKey, setAsDefault)
    }

    LaunchedEffect(subPageCommands, availableConsoles.size, installedApps.size) {
        subPageCommands.collect { command ->
            val step = CustomEmulatorFormNavigator.step(
                current = navState,
                command = command,
                installedAppCount = installedApps.size
            )
            if (step.stepPlatformDelta != 0 && availableConsoles.isNotEmpty()) {
                consoleIndex = (consoleIndex + step.stepPlatformDelta + availableConsoles.size) % availableConsoles.size
                onHapticTick()
            } else if (step.activated) {
                when (navState.pane) {
                    CustomEmulatorBuilderPane.INSTALLED_APPS -> {
                        val app = installedApps.getOrNull(navState.appIndex)
                        if (app != null) {
                            applyInstalledApp(app)
                            onHapticConfirm()
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.SAVE_BUTTON
                            )
                        }
                    }
                    CustomEmulatorBuilderPane.FORM -> when (navState.formField) {
                        CustomEmulatorFormField.PLATFORM_STEPPER -> {
                            if (availableConsoles.isNotEmpty()) {
                                consoleIndex = (consoleIndex + 1) % availableConsoles.size
                                onHapticTick()
                            }
                        }
                        CustomEmulatorFormField.DISPLAY_NAME -> {
                            onHapticConfirm()
                            runCatching { displayNameReq.requestFocus() }
                            keyboardController?.show()
                        }
                        CustomEmulatorFormField.PACKAGE_NAME -> {
                            onHapticConfirm()
                            runCatching { packageNameReq.requestFocus() }
                            keyboardController?.show()
                        }
                        CustomEmulatorFormField.ACTIVITY_NAME -> {
                            onHapticConfirm()
                            runCatching { activityNameReq.requestFocus() }
                            keyboardController?.show()
                        }
                        CustomEmulatorFormField.INTENT_ACTION -> {
                            onHapticConfirm()
                            runCatching { launchActionReq.requestFocus() }
                            keyboardController?.show()
                        }
                        CustomEmulatorFormField.ROM_EXTRA_KEY -> {
                            onHapticConfirm()
                            runCatching { uriExtraKeyReq.requestFocus() }
                            keyboardController?.show()
                        }
                        CustomEmulatorFormField.SET_DEFAULT_SWITCH -> {
                            setAsDefault = !setAsDefault
                            onHapticConfirm()
                        }
                        CustomEmulatorFormField.SAVE_BUTTON -> submitSave()
                    }
                }
            } else if (step.nextState != navState) {
                focusManager.clearFocus()
                keyboardController?.hide()
                navState = step.nextState
                onHapticTick()
            } else if (step.hitBoundary) {
                onHapticBoundary()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("add_custom_emulator_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StylizedPageTitle(
            title = "Add Custom Emulator",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Back",
                    accentColor = accent,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("custom_emulator_back_button")
                )
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // LEFT COLUMN (56%): Custom Emulator Form Fields
            val formScrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
                    .padding(end = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(formScrollState)
                        .padding(end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                val formActive = navState.pane == CustomEmulatorBuilderPane.FORM

                if (availableConsoles.isNotEmpty()) {
                    val stepperFocused = formActive && navState.formField == CustomEmulatorFormField.PLATFORM_STEPPER
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (stepperFocused) accent.copy(alpha = 0.14f) else darkBoxFill)
                            .border(
                                width = if (stepperFocused) 2.dp else 1.dp,
                                color = if (stepperFocused) accent else theme.glassBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .consoleClickable {
                                navState = navState.copy(
                                    pane = CustomEmulatorBuilderPane.FORM,
                                    formField = CustomEmulatorFormField.PLATFORM_STEPPER
                                )
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("custom_emulator_platform_stepper"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Platform",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (stepperFocused) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                        )
                        ConsoleValueStepper(
                            valueText = selectedConsole?.consoleName ?: "SNES",
                            focused = stepperFocused,
                            accentColor = accent,
                            onStepPrev = {
                                consoleIndex = (consoleIndex - 1 + availableConsoles.size) % availableConsoles.size
                            },
                            onStepNext = {
                                consoleIndex = (consoleIndex + 1) % availableConsoles.size
                            }
                        )
                    }
                }

                ConsoleDarkTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        validationError = null
                    },
                    placeholder = "Display Name (e.g., My Retro Emulator)",
                    accentColor = accent,
                    controllerFocused = formActive && navState.formField == CustomEmulatorFormField.DISPLAY_NAME,
                    focusRequester = displayNameReq,
                    onInputFocusChanged = { hasFocus ->
                        if (hasFocus) {
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.DISPLAY_NAME
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        navState = navState.copy(formField = CustomEmulatorFormField.PACKAGE_NAME)
                        runCatching { packageNameReq.requestFocus() }
                    }),
                    clearable = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_emulator_display_name_input")
                )

                ConsoleDarkTextField(
                    value = packageName,
                    onValueChange = {
                        packageName = it
                        validationError = null
                    },
                    placeholder = "Package Name (e.g., org.example.emu)",
                    accentColor = accent,
                    controllerFocused = formActive && navState.formField == CustomEmulatorFormField.PACKAGE_NAME,
                    focusRequester = packageNameReq,
                    onInputFocusChanged = { hasFocus ->
                        if (hasFocus) {
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.PACKAGE_NAME
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        navState = navState.copy(formField = CustomEmulatorFormField.ACTIVITY_NAME)
                        runCatching { activityNameReq.requestFocus() }
                    }),
                    clearable = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_emulator_package_input")
                )

                ConsoleDarkTextField(
                    value = activityName,
                    onValueChange = { activityName = it },
                    placeholder = "Activity Name (optional)",
                    accentColor = accent,
                    controllerFocused = formActive && navState.formField == CustomEmulatorFormField.ACTIVITY_NAME,
                    focusRequester = activityNameReq,
                    onInputFocusChanged = { hasFocus ->
                        if (hasFocus) {
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.ACTIVITY_NAME
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        navState = navState.copy(formField = CustomEmulatorFormField.INTENT_ACTION)
                        runCatching { launchActionReq.requestFocus() }
                    }),
                    clearable = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_emulator_activity_input")
                )

                ConsoleDarkTextField(
                    value = launchAction,
                    onValueChange = { launchAction = it },
                    placeholder = "Intent Action (android.intent.action.VIEW)",
                    accentColor = accent,
                    controllerFocused = formActive && navState.formField == CustomEmulatorFormField.INTENT_ACTION,
                    focusRequester = launchActionReq,
                    onInputFocusChanged = { hasFocus ->
                        if (hasFocus) {
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.INTENT_ACTION
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        navState = navState.copy(formField = CustomEmulatorFormField.ROM_EXTRA_KEY)
                        runCatching { uriExtraKeyReq.requestFocus() }
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_emulator_intent_action_input")
                )

                ConsoleDarkTextField(
                    value = uriExtraKey,
                    onValueChange = { uriExtraKey = it },
                    placeholder = "ROM Extra Key (optional, e.g. ROM)",
                    accentColor = accent,
                    controllerFocused = formActive && navState.formField == CustomEmulatorFormField.ROM_EXTRA_KEY,
                    focusRequester = uriExtraKeyReq,
                    onInputFocusChanged = { hasFocus ->
                        if (hasFocus) {
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.ROM_EXTRA_KEY
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        navState = navState.copy(formField = CustomEmulatorFormField.SAVE_BUTTON)
                    }),
                    clearable = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_emulator_uri_extra_input")
                )

                val switchFocused = formActive && navState.formField == CustomEmulatorFormField.SET_DEFAULT_SWITCH
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (switchFocused) accent.copy(alpha = 0.14f) else darkBoxFill)
                        .border(
                            width = if (switchFocused) 2.dp else 1.dp,
                            color = if (switchFocused) accent else theme.glassBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .consoleClickable {
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.SET_DEFAULT_SWITCH
                            )
                            setAsDefault = !setAsDefault
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("custom_emulator_default_switch"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Set as Console Default",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LauncherColors.TextPrimary
                    )
                    ConsoleMechanicalSwitch(
                        checked = setAsDefault,
                        accentColor = accent
                    )
                }

                validationError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LauncherColors.AccentAmber
                    )
                }

                val saveFocused = formActive && navState.formField == CustomEmulatorFormField.SAVE_BUTTON
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (canSave) accent else accent.copy(alpha = 0.35f))
                        .border(
                            width = if (saveFocused) 2.5.dp else 0.dp,
                            color = if (saveFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(11.dp)
                        )
                        .consoleClickable {
                            navState = navState.copy(
                                pane = CustomEmulatorBuilderPane.FORM,
                                formField = CustomEmulatorFormField.SAVE_BUTTON
                            )
                            submitSave()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("custom_emulator_save_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save Custom Emulator",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = if (canSave) buttonTextColor else LauncherColors.TextMuted
                    )
                }
                }
                ConsoleScrollStateScrollbar(
                    state = formScrollState,
                    accentColor = accent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            // Crisp 2dp Solid Dividing Edge
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(dividerColor)
            )

            // RIGHT COLUMN (44%): Scrollable Installed Android Apps Picker
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
                    .padding(start = 14.dp)
                    .testTag("custom_emulator_apps_picker_pane"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "INSTALLED APPS QUICK-FILL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        ),
                        color = accent
                    )
                }
                Text(
                    text = "Press ► to browse installed Android apps, then A or tap to populate Package & Activity.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextSecondary
                )

                if (installedApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No launchable apps found on device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LauncherColors.TextMuted
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LazyColumn(
                            state = appsListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                        itemsIndexed(installedApps, key = { _, app -> app.shortcut.packageName }) { idx, app ->
                            val isSelected = packageName == app.shortcut.packageName
                            val isFocused = navState.pane == CustomEmulatorBuilderPane.INSTALLED_APPS && navState.appIndex == idx
                            val cardShape = RoundedCornerShape(10.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(cardShape)
                                    .background(
                                        when {
                                            isFocused -> accent.copy(alpha = 0.20f)
                                            isSelected -> LauncherColors.StatusGreen.copy(alpha = 0.14f)
                                            else -> darkBoxFill
                                        }
                                    )
                                    .border(
                                        width = if (isFocused) 2.dp else 1.dp,
                                        color = when {
                                            isFocused -> accent
                                            isSelected -> LauncherColors.StatusGreen.copy(alpha = 0.7f)
                                            else -> theme.glassBorder
                                        },
                                        shape = cardShape
                                    )
                                    .consoleClickable {
                                        navState = navState.copy(
                                            pane = CustomEmulatorBuilderPane.INSTALLED_APPS,
                                            appIndex = idx
                                        )
                                        applyInstalledApp(app)
                                        onHapticConfirm()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("custom_emulator_app_pick_${app.shortcut.packageName}"),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = app.shortcut.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.Bold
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
                        }
                        }
                        ConsoleLazyColumnScrollbar(
                            state = appsListState,
                            accentColor = accent,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }
}
