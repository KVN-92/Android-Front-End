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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.Color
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
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.ButtonGlyphStyle
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
import com.kvn92.androidfrontend.ui.components.ConsoleDarkTextField
import com.kvn92.androidfrontend.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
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
import kotlinx.coroutines.flow.SharedFlow

@Immutable
data class ScreenRoutingActions(
    val onOpen: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onSetDefaultAppScreen: (AppLaunchScreen) -> Unit = {},
    val onSetDefaultEmulatorScreen: (AppLaunchScreen) -> Unit = {},
    val onCycleAppPreferredScreen: (InstalledAppInfo) -> Unit = {},
    val onResetAppPreferredScreen: (InstalledAppInfo) -> Unit = {},
    val onCycleEmulatorPreferredScreen: (String) -> Unit = {},
    val onResetEmulatorPreferredScreen: (String) -> Unit = {}
)

private enum class ScreenRoutingTab(val label: String) {
    APPS("Android Apps"),
    EMULATORS("Emulators & Cores")
}

private enum class ScreenRoutingFilter(val label: String) {
    ALL("All"),
    INSTALLED("Installed"),
    TOP("Top Screen"),
    BOTTOM("Bottom Screen")
}

private data class RoutingEmulatorEntry(
    val profileId: String,
    val consoleId: String,
    val consoleShortName: String,
    val displayName: String,
    val packageName: String,
    val isInstalled: Boolean,
    val isDefault: Boolean,
    val preferredScreen: PreferredAppScreen
)

@Composable
fun ScreenLaunchRoutingFullScreenPage(
    installedApps: List<InstalledAppInfo>,
    emulatorProfiles: List<EmulatorProfile>,
    consoleRows: List<ConsoleEmulatorAssignment>,
    defaultAppLaunchScreen: AppLaunchScreen,
    defaultEmulatorLaunchScreen: AppLaunchScreen,
    buttonGlyphStyle: ButtonGlyphStyle,
    swapFaceButtons: Boolean,
    subPageCommands: SharedFlow<ControllerCommand>,
    actions: ScreenRoutingActions,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = actions.onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val pageBackground = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardFill = if (isOled) Color(0xFF05070C) else theme.backgroundElevated.copy(alpha = 0.85f)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var activeTab by remember { mutableStateOf(ScreenRoutingTab.APPS) }
    var activeFilter by remember { mutableStateOf(ScreenRoutingFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var searchKeyboardPulse by remember { mutableLongStateOf(0L) }
    val listState = rememberLazyListState()

    val consoleById = remember(consoleRows) { consoleRows.associateBy { it.consoleId.lowercase() } }
    val emulatorEntries = remember(emulatorProfiles, consoleById) {
        val optionMap = consoleById.values
            .flatMap { row -> row.availableOptions.map { (row.consoleId.lowercase() to it.profileId) to it } }
            .toMap()
        emulatorProfiles.map { profile ->
            val consoleRow = consoleById[profile.consoleId.lowercase()]
            val opt = optionMap[profile.consoleId.lowercase() to profile.id]
            RoutingEmulatorEntry(
                profileId = profile.id,
                consoleId = profile.consoleId,
                consoleShortName = consoleRow?.shortName ?: profile.consoleId.uppercase(),
                displayName = profile.displayName,
                packageName = profile.packageName,
                isInstalled = opt?.isInstalled ?: false,
                isDefault = profile.isDefault,
                preferredScreen = profile.preferredScreen
            )
        }.sortedWith(
            compareByDescending<RoutingEmulatorEntry> { it.isInstalled }
                .thenByDescending { it.isDefault }
                .thenBy { it.consoleShortName.lowercase() }
                .thenBy { it.displayName.lowercase() }
        )
    }

    val filteredApps = remember(installedApps, activeFilter, query, defaultAppLaunchScreen) {
        val trimmed = query.trim()
        installedApps.filter { app ->
            val effective = app.shortcut.preferredScreen.resolveEffective(defaultAppLaunchScreen)
            val matchesFilter = when (activeFilter) {
                ScreenRoutingFilter.ALL, ScreenRoutingFilter.INSTALLED -> true
                ScreenRoutingFilter.TOP -> effective == AppLaunchScreen.TOP_PRIMARY
                ScreenRoutingFilter.BOTTOM -> effective == AppLaunchScreen.BOTTOM_SECONDARY
            }
            val matchesQuery = trimmed.isEmpty() ||
                app.shortcut.label.contains(trimmed, ignoreCase = true) ||
                app.shortcut.packageName.contains(trimmed, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val filteredEmulators = remember(emulatorEntries, activeFilter, query, defaultEmulatorLaunchScreen) {
        val trimmed = query.trim()
        emulatorEntries.filter { entry ->
            val effective = entry.preferredScreen.resolveEffective(defaultEmulatorLaunchScreen)
            val matchesFilter = when (activeFilter) {
                ScreenRoutingFilter.ALL -> true
                ScreenRoutingFilter.INSTALLED -> entry.isInstalled
                ScreenRoutingFilter.TOP -> effective == AppLaunchScreen.TOP_PRIMARY
                ScreenRoutingFilter.BOTTOM -> effective == AppLaunchScreen.BOTTOM_SECONDARY
            }
            val matchesQuery = trimmed.isEmpty() ||
                entry.displayName.contains(trimmed, ignoreCase = true) ||
                entry.consoleShortName.contains(trimmed, ignoreCase = true) ||
                entry.packageName.contains(trimmed, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val itemCount = if (activeTab == ScreenRoutingTab.APPS) filteredApps.size else filteredEmulators.size

    LaunchedEffect(activeTab, activeFilter, query, itemCount) {
        focusedIndex = if (itemCount == 0) 0 else focusedIndex.coerceIn(0, itemCount - 1)
    }

    if (itemCount > 0) {
        KeepListItemVisible(
            state = listState,
            focusedIndex = focusedIndex.coerceIn(0, itemCount - 1)
        )
    }

    LaunchedEffect(
        subPageCommands,
        activeTab,
        activeFilter,
        filteredApps,
        filteredEmulators,
        focusedIndex,
        defaultAppLaunchScreen,
        defaultEmulatorLaunchScreen
    ) {
        subPageCommands.collect { command ->
            when (command) {
                ControllerCommand.PREV_HUB,
                ControllerCommand.NEXT_HUB -> {
                    activeTab = if (activeTab == ScreenRoutingTab.APPS) {
                        ScreenRoutingTab.EMULATORS
                    } else {
                        ScreenRoutingTab.APPS
                    }
                    focusedIndex = 0
                    onHapticTick()
                }
                ControllerCommand.TRIGGER_L2 -> {
                    val filters = ScreenRoutingFilter.entries
                    val idx = filters.indexOf(activeFilter).coerceAtLeast(0)
                    activeFilter = filters[(idx - 1 + filters.size) % filters.size]
                    focusedIndex = 0
                    onHapticTick()
                }
                ControllerCommand.TRIGGER_R2 -> {
                    val filters = ScreenRoutingFilter.entries
                    val idx = filters.indexOf(activeFilter).coerceAtLeast(0)
                    activeFilter = filters[(idx + 1) % filters.size]
                    focusedIndex = 0
                    onHapticTick()
                }
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    if (focusedIndex > 0) {
                        focusedIndex -= 1
                        onHapticTick()
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    if (itemCount > 0 && focusedIndex < itemCount - 1) {
                        focusedIndex += 1
                        onHapticTick()
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.CONFIRM -> {
                    if (activeTab == ScreenRoutingTab.APPS) {
                        val target = filteredApps.getOrNull(focusedIndex)
                        if (target != null) {
                            onHapticConfirm()
                            actions.onCycleAppPreferredScreen(target)
                        } else {
                            onHapticBoundary()
                        }
                    } else {
                        val target = filteredEmulators.getOrNull(focusedIndex)
                        if (target != null) {
                            onHapticConfirm()
                            actions.onCycleEmulatorPreferredScreen(target.profileId)
                        } else {
                            onHapticBoundary()
                        }
                    }
                }
                ControllerCommand.ACTION_X -> {
                    if (activeTab == ScreenRoutingTab.APPS) {
                        val target = filteredApps.getOrNull(focusedIndex)
                        if (target != null) {
                            onHapticConfirm()
                            actions.onResetAppPreferredScreen(target)
                        } else {
                            onHapticBoundary()
                        }
                    } else {
                        val target = filteredEmulators.getOrNull(focusedIndex)
                        if (target != null) {
                            onHapticConfirm()
                            actions.onResetEmulatorPreferredScreen(target.profileId)
                        } else {
                            onHapticBoundary()
                        }
                    }
                }
                ControllerCommand.ACTION_Y -> {
                    onHapticConfirm()
                    searchKeyboardPulse += 1L
                }
                ControllerCommand.BACK -> actions.onDismiss()
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("screen_launch_routing_page"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StylizedPageTitle(
            title = "Screen Launch Routing",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConsoleActionPillButton(
                        label = "Back",
                        accentColor = accent,
                        onClick = actions.onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("screen_routing_back_button")
                    )
                }
            }
        )

        // Tabs + Global Default Stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(
                    button = "LB",
                    tint = accent,
                    scale = 0.78f
                )
                ScreenRoutingTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(if (selected) accent.copy(alpha = 0.22f) else cardFill)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else LauncherColors.TextPrimary.copy(alpha = 0.16f),
                                shape = shape
                            )
                            .consoleClickable {
                                activeTab = tab
                                focusedIndex = 0
                                onHapticTick()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("screen_routing_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
                ControllerGlyph(
                    button = "RB",
                    tint = accent,
                    scale = 0.78f
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            val isApps = activeTab == ScreenRoutingTab.APPS
            val activeDefault = if (isApps) defaultAppLaunchScreen else defaultEmulatorLaunchScreen
            val defaultLabel = if (isApps) "Default App:" else "Default Game:"
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(cardFill)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .consoleClickable {
                        val next = if (activeDefault == AppLaunchScreen.TOP_PRIMARY) {
                            AppLaunchScreen.BOTTOM_SECONDARY
                        } else {
                            AppLaunchScreen.TOP_PRIMARY
                        }
                        onHapticConfirm()
                        if (isApps) {
                            actions.onSetDefaultAppScreen(next)
                        } else {
                            actions.onSetDefaultEmulatorScreen(next)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("screen_routing_global_default_toggle"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = defaultLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.5.sp
                    ),
                    color = LauncherColors.TextSecondary
                )
                Text(
                    text = activeDefault.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    ),
                    color = if (activeDefault == AppLaunchScreen.BOTTOM_SECONDARY) {
                        LauncherColors.FocusCyan
                    } else {
                        accent
                    }
                )
            }
        }

        // Filter Chips + Search Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(
                    button = "LT",
                    tint = LauncherColors.TextSecondary,
                    scale = 0.72f
                )
                ScreenRoutingFilter.entries.forEach { filter ->
                    val selected = activeFilter == filter
                    val shape = RoundedCornerShape(7.dp)
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(if (selected) accent.copy(alpha = 0.18f) else cardFill)
                            .border(
                                width = 1.dp,
                                color = if (selected) accent else LauncherColors.TextPrimary.copy(alpha = 0.14f),
                                shape = shape
                            )
                            .consoleClickable {
                                activeFilter = filter
                                focusedIndex = 0
                                onHapticTick()
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("screen_routing_filter_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 10.5.sp
                            ),
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
                ControllerGlyph(
                    button = "RT",
                    tint = LauncherColors.TextSecondary,
                    scale = 0.72f
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            ConsoleDarkTextField(
                value = query,
                onValueChange = {
                    query = it
                    focusedIndex = 0
                },
                placeholder = if (activeTab == ScreenRoutingTab.APPS) "Search apps…" else "Search emulators or cores…",
                keyboardTitle = "Search Screen Routing",
                accentColor = accent,
                singleLine = true,
                clearable = true,
                controllerFocused = false,
                openKeyboardPulse = searchKeyboardPulse,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("screen_routing_search_input")
            )
        }

        // Scrollable Routing List
        if (itemCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isNotBlank()) {
                        "No entries match \"$query\"."
                    } else if (activeTab == ScreenRoutingTab.APPS) {
                        "No installed apps found for this filter."
                    } else {
                        "No emulators or cores found for this filter."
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
                    contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp, end = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (activeTab == ScreenRoutingTab.APPS) {
                        itemsIndexed(
                            filteredApps,
                            key = { _, app -> "app_${app.shortcut.packageName}" }
                        ) { idx, app ->
                            val isFocused = idx == focusedIndex
                            ScreenRoutingRowCard(
                                title = app.shortcut.label,
                                subtitle = app.shortcut.packageName,
                                badgeLabel = screenRoutingBadgeLabel(app.shortcut.preferredScreen, defaultAppLaunchScreen),
                                badgeColor = screenRoutingBadgeColor(app.shortcut.preferredScreen, accent),
                                isFocused = isFocused,
                                accent = accent,
                                cardFill = cardFill,
                                leading = {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(LauncherColors.TextPrimary.copy(alpha = 0.08f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (app.icon != null) {
                                            Image(
                                                bitmap = app.icon,
                                                contentDescription = app.shortcut.label,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Apps,
                                                contentDescription = null,
                                                tint = LauncherColors.TextSecondary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    focusedIndex = idx
                                    onHapticConfirm()
                                    actions.onCycleAppPreferredScreen(app)
                                },
                                testTag = "screen_routing_app_${app.shortcut.packageName}"
                            )
                        }
                    } else {
                        itemsIndexed(
                            filteredEmulators,
                            key = { _, entry -> "emu_${entry.profileId}" }
                        ) { idx, entry ->
                            val isFocused = idx == focusedIndex
                            val platformColor = ConsolePlatformPalette.forConsoleId(entry.consoleId).primaryAccent
                            ScreenRoutingRowCard(
                                title = "${entry.consoleShortName} · ${entry.displayName}",
                                subtitle = buildString {
                                    append(entry.packageName)
                                    if (entry.isDefault) append(" • DEFAULT")
                                    append(if (entry.isInstalled) " • INSTALLED" else " • MISSING")
                                },
                                badgeLabel = screenRoutingBadgeLabel(entry.preferredScreen, defaultEmulatorLaunchScreen),
                                badgeColor = screenRoutingBadgeColor(entry.preferredScreen, accent),
                                isFocused = isFocused,
                                accent = accent,
                                cardFill = cardFill,
                                leading = {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(platformColor.copy(alpha = 0.16f))
                                            .border(1.dp, platformColor.copy(alpha = 0.45f), RoundedCornerShape(7.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SportsEsports,
                                            contentDescription = null,
                                            tint = platformColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    focusedIndex = idx
                                    onHapticConfirm()
                                    actions.onCycleEmulatorPreferredScreen(entry.profileId)
                                },
                                testTag = "screen_routing_emu_${entry.profileId}"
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

        // Compact Footer Glyph Hints
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoutingGlyphHint("A", "Cycle Screen", accent)
            RoutingGlyphHint("X", "Reset Default", LauncherColors.AccentAmber)
            RoutingGlyphHint("Y", "Search", LauncherColors.FocusCyan)
            RoutingGlyphHint("B", "Back", LauncherColors.TextSecondary)
        }
    }
}

@Composable
private fun ScreenRoutingRowCard(
    title: String,
    subtitle: String,
    badgeLabel: String,
    badgeColor: Color,
    isFocused: Boolean,
    accent: Color,
    cardFill: Color,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(if (isFocused) accent.copy(alpha = 0.16f) else cardFill)
            .border(
                width = if (isFocused) 1.75.dp else 1.dp,
                color = if (isFocused) accent else LauncherColors.TextPrimary.copy(alpha = 0.13f),
                shape = shape
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold
                ),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = LauncherColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(badgeColor.copy(alpha = 0.18f))
                .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(7.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = badgeColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RoutingGlyphHint(
    action: String,
    label: String,
    color: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ControllerGlyph(
            button = action,
            tint = color,
            scale = 0.78f
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorDisplayFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = LauncherColors.TextSecondary
        )
    }
}

fun screenRoutingBadgeLabel(
    preferred: PreferredAppScreen,
    globalDefault: AppLaunchScreen
): String = when (preferred) {
    PreferredAppScreen.DEFAULT -> "Default (${if (globalDefault == AppLaunchScreen.BOTTOM_SECONDARY) "Bottom" else "Top"})"
    PreferredAppScreen.TOP_PRIMARY -> "Top Screen"
    PreferredAppScreen.BOTTOM_SECONDARY -> "Bottom Screen"
}

private fun screenRoutingBadgeColor(
    preferred: PreferredAppScreen,
    accent: Color
): Color = when (preferred) {
    PreferredAppScreen.DEFAULT -> LauncherColors.TextSecondary
    PreferredAppScreen.TOP_PRIMARY -> accent
    PreferredAppScreen.BOTTOM_SECONDARY -> LauncherColors.FocusCyan
}
