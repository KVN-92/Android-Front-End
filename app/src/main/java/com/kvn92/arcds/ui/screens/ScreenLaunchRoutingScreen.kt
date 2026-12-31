package com.kvn92.arcds.ui.screens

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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.EmulatorProfile
import com.kvn92.arcds.data.model.PreferredAppScreen
import com.kvn92.arcds.ui.components.ConsoleActionPillButton
import com.kvn92.arcds.ui.components.ConsoleDarkTextField
import com.kvn92.arcds.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.KeepListItemVisible
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.viewmodel.ConsoleEmulatorAssignment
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

internal enum class ScreenRoutingTab(val label: String) {
    APPS("Android Apps"),
    EMULATORS("Emulators & Cores")
}

internal enum class ScreenRoutingFilter(val label: String) {
    ALL("All"),
    INSTALLED("Installed"),
    TOP("Top Screen"),
    BOTTOM("Bottom Screen")
}

internal data class RoutingEmulatorEntry(
    val profileId: String,
    val consoleId: String,
    val consoleShortName: String,
    val displayName: String,
    val packageName: String,
    val isInstalled: Boolean,
    val isDefault: Boolean,
    val preferredScreen: PreferredAppScreen
)

internal object ScreenRoutingListEngine {
    fun buildEmulatorEntries(
        emulatorProfiles: List<EmulatorProfile>,
        consoleRows: List<ConsoleEmulatorAssignment>
    ): List<RoutingEmulatorEntry> {
        val consoleById = consoleRows.associateBy { it.consoleId.lowercase() }
        val optionMap = consoleById.values
            .flatMap { row -> row.availableOptions.map { (row.consoleId.lowercase() to it.profileId) to it } }
            .toMap()
        return emulatorProfiles.map { profile ->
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

    fun filterApps(
        installedApps: List<InstalledAppInfo>,
        filter: ScreenRoutingFilter,
        query: String,
        defaultAppLaunchScreen: AppLaunchScreen
    ): List<InstalledAppInfo> {
        val trimmed = query.trim()
        return installedApps.filter { app ->
            val effective = app.shortcut.preferredScreen.resolveEffective(defaultAppLaunchScreen)
            val matchesFilter = when (filter) {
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

    fun filterEmulators(
        emulatorEntries: List<RoutingEmulatorEntry>,
        filter: ScreenRoutingFilter,
        query: String,
        defaultEmulatorLaunchScreen: AppLaunchScreen
    ): List<RoutingEmulatorEntry> {
        val trimmed = query.trim()
        return emulatorEntries.filter { entry ->
            val effective = entry.preferredScreen.resolveEffective(defaultEmulatorLaunchScreen)
            val matchesFilter = when (filter) {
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

    fun cycleFilter(current: ScreenRoutingFilter, delta: Int): ScreenRoutingFilter {
        val filters = ScreenRoutingFilter.entries
        val idx = filters.indexOf(current).coerceAtLeast(0)
        return filters[(idx + delta + filters.size) % filters.size]
    }
}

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
    val pageBackground = theme.pageBackground
    val cardFill = theme.cardSurface
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var activeTab by remember { mutableStateOf(ScreenRoutingTab.APPS) }
    var activeFilter by remember { mutableStateOf(ScreenRoutingFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var searchKeyboardPulse by remember { mutableLongStateOf(0L) }
    val listState = rememberLazyListState()

    val emulatorEntries = remember(emulatorProfiles, consoleRows) {
        ScreenRoutingListEngine.buildEmulatorEntries(emulatorProfiles, consoleRows)
    }

    val filteredApps = remember(installedApps, activeFilter, query, defaultAppLaunchScreen) {
        ScreenRoutingListEngine.filterApps(installedApps, activeFilter, query, defaultAppLaunchScreen)
    }

    val filteredEmulators = remember(emulatorEntries, activeFilter, query, defaultEmulatorLaunchScreen) {
        ScreenRoutingListEngine.filterEmulators(emulatorEntries, activeFilter, query, defaultEmulatorLaunchScreen)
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
                    activeFilter = ScreenRoutingListEngine.cycleFilter(activeFilter, -1)
                    focusedIndex = 0
                    onHapticTick()
                }
                ControllerCommand.TRIGGER_R2 -> {
                    activeFilter = ScreenRoutingListEngine.cycleFilter(activeFilter, 1)
                    focusedIndex = 0
                    onHapticTick()
                }
                ControllerCommand.LEFT_STICK_CLICK -> {
                    val next = if (defaultAppLaunchScreen == AppLaunchScreen.TOP_PRIMARY) {
                        AppLaunchScreen.BOTTOM_SECONDARY
                    } else {
                        AppLaunchScreen.TOP_PRIMARY
                    }
                    onHapticConfirm()
                    actions.onSetDefaultAppScreen(next)
                }
                ControllerCommand.RIGHT_STICK_CLICK -> {
                    val next = if (defaultEmulatorLaunchScreen == AppLaunchScreen.TOP_PRIMARY) {
                        AppLaunchScreen.BOTTOM_SECONDARY
                    } else {
                        AppLaunchScreen.TOP_PRIMARY
                    }
                    onHapticConfirm()
                    actions.onSetDefaultEmulatorScreen(next)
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

        // Side-by-side Global Default Screen Cards (folded in from top-level Display settings)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlobalDefaultScreenCard(
                label = "DEFAULT ANDROID APP SCREEN",
                glyphHint = "L3",
                icon = Icons.Rounded.Apps,
                activeScreen = defaultAppLaunchScreen,
                accent = accent,
                cardFill = cardFill,
                isHighlighted = activeTab == ScreenRoutingTab.APPS,
                onToggle = {
                    val next = if (defaultAppLaunchScreen == AppLaunchScreen.TOP_PRIMARY) {
                        AppLaunchScreen.BOTTOM_SECONDARY
                    } else {
                        AppLaunchScreen.TOP_PRIMARY
                    }
                    onHapticConfirm()
                    actions.onSetDefaultAppScreen(next)
                },
                testTag = "screen_routing_default_app_toggle",
                modifier = Modifier.weight(1f)
            )
            GlobalDefaultScreenCard(
                label = "DEFAULT GAME / EMULATOR SCREEN",
                glyphHint = "R3",
                icon = Icons.Rounded.SportsEsports,
                activeScreen = defaultEmulatorLaunchScreen,
                accent = accent,
                cardFill = cardFill,
                isHighlighted = activeTab == ScreenRoutingTab.EMULATORS,
                onToggle = {
                    val next = if (defaultEmulatorLaunchScreen == AppLaunchScreen.TOP_PRIMARY) {
                        AppLaunchScreen.BOTTOM_SECONDARY
                    } else {
                        AppLaunchScreen.TOP_PRIMARY
                    }
                    onHapticConfirm()
                    actions.onSetDefaultEmulatorScreen(next)
                },
                testTag = "screen_routing_default_emulator_toggle",
                modifier = Modifier.weight(1f)
            )
        }

        // Tabs + Filter Chips + Search Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .clip(shape)
                            .background(if (selected) accent.copy(alpha = 0.22f) else cardFill)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else theme.glassBorder,
                                shape = shape
                            )
                            .consoleClickable {
                                activeTab = tab
                                focusedIndex = 0
                                onHapticTick()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("screen_routing_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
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
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .clip(shape)
                            .background(if (selected) accent.copy(alpha = 0.18f) else cardFill)
                            .border(
                                width = 1.dp,
                                color = if (selected) accent else theme.glassBorder,
                                shape = shape
                            )
                            .consoleClickable {
                                activeFilter = filter
                                focusedIndex = 0
                                onHapticTick()
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("screen_routing_filter_${filter.name.lowercase()}"),
                        contentAlignment = Alignment.Center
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

            Spacer(modifier = Modifier.width(4.dp))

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

@Composable
private fun screenRoutingBadgeColor(
    preferred: PreferredAppScreen,
    accent: Color
): Color = when (preferred) {
    PreferredAppScreen.DEFAULT -> LauncherColors.TextSecondary
    PreferredAppScreen.TOP_PRIMARY -> accent
    PreferredAppScreen.BOTTOM_SECONDARY -> LauncherColors.FocusCyan
}

@Composable
private fun GlobalDefaultScreenCard(
    label: String,
    glyphHint: String,
    icon: ImageVector,
    activeScreen: AppLaunchScreen,
    accent: Color,
    cardFill: Color,
    isHighlighted: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val shape = RoundedCornerShape(10.dp)
    val badgeColor = if (activeScreen == AppLaunchScreen.BOTTOM_SECONDARY) {
        LauncherColors.FocusCyan
    } else {
        accent
    }
    val screenLabel = if (activeScreen == AppLaunchScreen.BOTTOM_SECONDARY) {
        "Bottom Screen"
    } else {
        "Top Screen"
    }

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(if (isHighlighted) accent.copy(alpha = 0.14f) else cardFill)
            .border(
                width = if (isHighlighted) 1.5.dp else 1.dp,
                color = if (isHighlighted) accent.copy(alpha = 0.72f) else theme.glassBorder,
                shape = shape
            )
            .consoleClickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                ),
                color = LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = screenLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = badgeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                ControllerGlyph(
                    button = glyphHint,
                    tint = LauncherColors.TextSecondary,
                    scale = 0.72f
                )
            }
        }
    }
}

