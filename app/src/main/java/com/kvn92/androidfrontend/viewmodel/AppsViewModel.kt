package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.CollectionDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.CollectionItemEntity
import com.kvn92.androidfrontend.data.local.entity.toEntity
import com.kvn92.androidfrontend.data.model.APP_DETAILS_DRAWER_ROW_COUNT
import com.kvn92.androidfrontend.data.model.ActionDrawerTab
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.AppQuickDrawerRow
import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.buildAppQuickDrawerRows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppsFilter(val label: String) {
    ALL("All Apps"),
    GAMES("Games Only")
}

data class AppsUiState(
    val allApps: List<InstalledAppInfo> = emptyList(),
    val filteredApps: List<InstalledAppInfo> = emptyList(),
    val activeFilter: AppsFilter = AppsFilter.ALL,
    val focusedIndex: Int = 0,
    val columns: Int = AppsGridLayoutMath.COLUMNS,
    val layoutDensity: LayoutDensityPreset = LayoutDensityPreset.BALANCED,
    val defaultAppLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY,
    val hasSecondaryDisplay: Boolean = false,
    val isLoading: Boolean = true,
    val collections: List<GameCollection> = emptyList(),
    val actionMenuApp: InstalledAppInfo? = null,
    val actionDrawerTab: ActionDrawerTab = ActionDrawerTab.QUICK,
    val actionMenuFocusedIndex: Int = 0,
    val alphabetBar: AlphabetBarState = AlphabetBarState()
)

class AppsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    private val shortcutDao: ShortcutDao,
    private val collectionDao: CollectionDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val playSessionTracker: PlaySessionTracker
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(AppsUiState())
    val uiState: StateFlow<AppsUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.APPS, this)
        refreshInstalledApps()

        viewModelScope.launch {
            preferencesDataSource.preferencesFlow.collect { prefs ->
                _uiState.update {
                    it.copy(
                        layoutDensity = prefs.layoutDensity,
                        defaultAppLaunchScreen = prefs.defaultAppLaunchScreen,
                        columns = AppsGridLayoutMath.COLUMNS
                    )
                }
            }
        }

        viewModelScope.launch {
            dualScreenEngine.state.collect { display ->
                _uiState.update { it.copy(hasSecondaryDisplay = display.hasSecondaryDisplay) }
            }
        }

        viewModelScope.launch {
            coordinator.toggleAppsFilterRequests.collect {
                val next = if (_uiState.value.activeFilter == AppsFilter.ALL) {
                    AppsFilter.GAMES
                } else {
                    AppsFilter.ALL
                }
                selectFilter(next)
                coordinator.postMessage("Filter: ${next.label}")
            }
        }

        viewModelScope.launch {
            combine(
                collectionDao.observeCollections(),
                collectionDao.observeAllItems()
            ) { cols, items ->
                val grouped = items.groupBy { it.collectionId }
                cols.map { c ->
                    GameCollection(
                        id = c.id,
                        name = c.name,
                        isPinnedToHome = c.isPinnedToHome,
                        createdAtEpochMs = c.createdAtEpochMs,
                        itemKeys = grouped[c.id].orEmpty().map { it.itemKey }
                    )
                }
            }.collect { collections ->
                _uiState.update { it.copy(collections = collections) }
            }
        }

        viewModelScope.launch {
            coordinator.launchFocusedEvents.collect { preview ->
                if (preview.hub != LauncherHub.APPS) return@collect
                val target = preview.launchTargetId ?: return@collect
                if (target.startsWith("app:")) {
                    val pkg = target.removePrefix("app:")
                    val app = _uiState.value.allApps.firstOrNull { it.shortcut.packageName == pkg }
                    if (app != null) launchApp(app)
                }
            }
        }

        viewModelScope.launch {
            coordinator.activateSearchResultEvents.collect { item ->
                if (!item.targetKey.startsWith("app:")) return@collect
                val pkg = item.targetKey.removePrefix("app:")
                val app = _uiState.value.allApps.firstOrNull { it.shortcut.packageName == pkg }
                if (app != null) {
                    launchApp(app)
                } else {
                    val defaultScreen = _uiState.value.defaultAppLaunchScreen
                    val targetDisplayId = dualScreenEngine.resolveAppLaunchDisplayId(defaultScreen)
                    val ok = systemBridge.launchApp(pkg, targetDisplayId = targetDisplayId)
                    if (ok && targetDisplayId != null && targetDisplayId == dualScreenEngine.state.value.secondaryDisplayId) {
                        dualScreenEngine.markExternalAppOnSecondaryDisplay(pkg)
                    }
                }
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val existingShortcuts = shortcutDao.observeAppShortcuts().first()
            val recentMap = existingShortcuts
                .filter { it.lastLaunchedEpochMs != null }
                .associate { it.packageName to (it.lastLaunchedEpochMs ?: 0L) }
            val pinned = existingShortcuts
                .filter { it.isPinnedToHome }
                .map { it.packageName }
                .toSet()
            val playTimeMap = existingShortcuts.associate { it.packageName to it.playTimeMinutes }
            val preferredScreenMap = existingShortcuts.associate { it.packageName to it.preferredLaunchScreen }

            val apps = systemBridge.loadInstalledApps(
                recentLaunchMap = recentMap,
                pinnedPackages = pinned,
                playTimeMap = playTimeMap,
                preferredScreenMap = preferredScreenMap
            )
            _uiState.update { current ->
                val filtered = applyFilter(apps, current.activeFilter)
                val safeIndex = if (filtered.isNotEmpty()) current.focusedIndex.coerceIn(0, filtered.size - 1) else 0
                val updatedMenuApp = current.actionMenuApp?.let { m ->
                    apps.firstOrNull { it.shortcut.packageName == m.shortcut.packageName }
                }
                current.copy(
                    allApps = apps,
                    filteredApps = filtered,
                    focusedIndex = safeIndex,
                    isLoading = false,
                    actionMenuApp = updatedMenuApp,
                    alphabetBar = buildAlphabetBar(
                        apps = filtered,
                        focusedIndex = safeIndex,
                        isBarFocused = current.alphabetBar.isFocused && updatedMenuApp == null,
                        pulseToken = current.alphabetBar.jumpPulseToken
                    )
                )
            }
            if (coordinator.activeHub.value == LauncherHub.APPS) {
                publishCurrentFocus()
            }
        }
    }

    fun selectFilter(filter: AppsFilter) {
        _uiState.update { current ->
            val filtered = applyFilter(current.allApps, filter)
            current.copy(
                activeFilter = filter,
                filteredApps = filtered,
                focusedIndex = 0,
                alphabetBar = buildAlphabetBar(
                    apps = filtered,
                    focusedIndex = 0,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun openAppActionMenu(app: InstalledAppInfo) {
        _uiState.update {
            it.copy(
                actionMenuApp = app,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionMenuFocusedIndex = 0,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.panelSlide(opening = true)
    }

    fun dismissAppActionMenu() {
        _uiState.update {
            it.copy(
                actionMenuApp = null,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionMenuFocusedIndex = 0
            )
        }
        haptics.panelSlide(opening = false)
    }

    fun selectAppDrawerTab(tab: ActionDrawerTab) {
        if (_uiState.value.actionDrawerTab == tab) return
        _uiState.update { it.copy(actionDrawerTab = tab, actionMenuFocusedIndex = 0) }
        haptics.tick()
    }

    fun refreshFromMenu() {
        haptics.confirm()
        refreshInstalledApps()
        coordinator.postMessage("Refreshed installed apps.")
    }

    fun togglePinnedToHome(app: InstalledAppInfo) {
        val nextPinned = !app.shortcut.isPinnedToHome
        viewModelScope.launch {
            shortcutDao.upsertAppShortcut(app.shortcut.copy(isPinnedToHome = nextPinned).toEntity())
            shortcutDao.setPinnedToHome(app.shortcut.packageName, nextPinned)
            refreshInstalledApps()
            coordinator.postMessage(
                if (nextPinned) "Pinned ${app.shortcut.label}." else "Unpinned ${app.shortcut.label}."
            )
        }
    }

    fun setAppPreferredScreen(app: InstalledAppInfo, preferred: PreferredAppScreen) {
        val storedValue = if (preferred == PreferredAppScreen.DEFAULT) null else preferred.name
        viewModelScope.launch {
            shortcutDao.upsertAppShortcut(
                app.shortcut.copy(preferredLaunchScreen = storedValue).toEntity()
            )
            shortcutDao.setPreferredLaunchScreen(app.shortcut.packageName, storedValue)
            refreshInstalledApps()
            val label = when (preferred) {
                PreferredAppScreen.DEFAULT -> "Default (${_uiState.value.defaultAppLaunchScreen.label})"
                PreferredAppScreen.TOP_PRIMARY -> "Top Screen"
                PreferredAppScreen.BOTTOM_SECONDARY -> "Bottom Screen"
            }
            coordinator.postMessage("${app.shortcut.label}: always open on $label.")
        }
    }

    fun cycleAppPreferredScreen(app: InstalledAppInfo, forward: Boolean = true) {
        val entries = PreferredAppScreen.entries
        val cur = entries.indexOf(app.shortcut.preferredScreen).coerceAtLeast(0)
        val next = entries[(cur + if (forward) 1 else -1 + entries.size) % entries.size]
        setAppPreferredScreen(app, next)
    }

    fun toggleAppInCollection(collectionId: String, packageName: String) {
        val col = _uiState.value.collections.firstOrNull { it.id == collectionId } ?: return
        val key = "app:$packageName"
        viewModelScope.launch {
            if (key in col.itemKeys) {
                collectionDao.deleteItem(collectionId, key)
            } else {
                collectionDao.upsertItem(CollectionItemEntity(collectionId, key, System.currentTimeMillis()))
            }
        }
    }

    fun selectAlphabetBucket(bucket: Char) {
        val state = _uiState.value
        val target = state.alphabetBar.firstIndexByBucket[bucket] ?: return
        val nextPulse = state.alphabetBar.jumpPulseToken + 1
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = buildAlphabetBar(
                    apps = current.filteredApps,
                    focusedIndex = target,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = nextPulse
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (state.actionMenuApp != null) {
            dismissAppActionMenu()
            return true
        }
        if (state.alphabetBar.isFocused) {
            setAlphabetBarFocused(false)
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val menuApp = state.actionMenuApp
        if (menuApp != null) {
            handleActionMenuCommand(command, state, menuApp)
            return
        }
        val count = state.filteredApps.size
        if (count == 0) {
            if (command != ControllerCommand.CONFIRM) haptics.boundaryThud()
            return
        }

        if (state.alphabetBar.isFocused) {
            when (command) {
                ControllerCommand.MOVE_UP -> stepAlphabetLetter(forward = false, pulseBubble = false)
                ControllerCommand.MOVE_DOWN -> stepAlphabetLetter(forward = true, pulseBubble = false)
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.CONFIRM -> {
                    setAlphabetBarFocused(false)
                    haptics.tick()
                }
                ControllerCommand.MOVE_RIGHT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val cols = state.columns.coerceAtLeast(1)
        val idx = state.focusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT -> moveTo(idx - 1, count)
            ControllerCommand.MOVE_RIGHT -> {
                val inRightmostSlot = (idx % cols == cols - 1) || (idx == count - 1)
                if (inRightmostSlot && state.alphabetBar.showLetters) {
                    setAlphabetBarFocused(true)
                    haptics.tick()
                } else {
                    moveTo(idx + 1, count)
                }
            }
            ControllerCommand.MOVE_UP -> moveTo(idx - cols, count)
            ControllerCommand.MOVE_DOWN -> moveTo(idx + cols, count)
            ControllerCommand.CONFIRM -> {
                val app = state.filteredApps.getOrNull(idx) ?: return
                haptics.confirm()
                launchApp(app)
            }
            else -> Unit
        }
    }

    private fun handleActionMenuCommand(
        command: ControllerCommand,
        state: AppsUiState,
        app: InstalledAppInfo
    ) {
        val currentIndex = state.actionMenuFocusedIndex
        if (state.actionDrawerTab == ActionDrawerTab.QUICK) {
            val rows = buildAppQuickDrawerRows(state.collections.map { it.id })
            val maxIdx = (rows.size - 1).coerceAtLeast(0)
            val safeIdx = currentIndex.coerceIn(0, maxIdx)
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    val next = (safeIdx - 1).coerceAtLeast(0)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (safeIdx + 1).coerceAtMost(maxIdx)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.MOVE_LEFT -> {
                    if (rows.getOrNull(safeIdx) == AppQuickDrawerRow.AlwaysOpenOn) {
                        haptics.tick()
                        cycleAppPreferredScreen(app, forward = false)
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.MOVE_RIGHT -> {
                    if (rows.getOrNull(safeIdx) == AppQuickDrawerRow.AlwaysOpenOn) {
                        haptics.tick()
                        cycleAppPreferredScreen(app, forward = true)
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.CONFIRM -> {
                    when (val row = rows.getOrNull(safeIdx)) {
                        AppQuickDrawerRow.LaunchTop -> {
                            haptics.confirm()
                            launchFromMenuOnScreen(app, AppLaunchScreen.TOP_PRIMARY)
                        }
                        AppQuickDrawerRow.LaunchBottom -> {
                            haptics.confirm()
                            launchFromMenuOnScreen(app, AppLaunchScreen.BOTTOM_SECONDARY)
                        }
                        AppQuickDrawerRow.AlwaysOpenOn -> {
                            haptics.tick()
                            cycleAppPreferredScreen(app, forward = true)
                        }
                        AppQuickDrawerRow.PinApp -> {
                            haptics.confirm()
                            togglePinnedToHome(app)
                        }
                        is AppQuickDrawerRow.Collection -> {
                            haptics.confirm()
                            toggleAppInCollection(row.collectionId, app.shortcut.packageName)
                        }
                        null -> Unit
                    }
                }
                else -> Unit
            }
        } else {
            val maxIdx = APP_DETAILS_DRAWER_ROW_COUNT - 1
            val safeIdx = currentIndex.coerceIn(0, maxIdx)
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    val next = (safeIdx - 1).coerceAtLeast(0)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (safeIdx + 1).coerceAtMost(maxIdx)
                    if (next == safeIdx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = next) }
                }
                ControllerCommand.CONFIRM -> {
                    when (safeIdx) {
                        0 -> {
                            haptics.confirm()
                            setAppPreferredScreen(app, PreferredAppScreen.DEFAULT)
                        }
                        1 -> refreshFromMenu()
                    }
                }
                else -> Unit
            }
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (state.actionMenuApp != null) {
            when (command) {
                ControllerCommand.PREV_HUB -> selectAppDrawerTab(ActionDrawerTab.QUICK)
                ControllerCommand.NEXT_HUB -> selectAppDrawerTab(ActionDrawerTab.DETAILS)
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        val count = state.filteredApps.size
        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.PREV_HUB -> selectFilter(AppsFilter.ALL)
            ControllerCommand.NEXT_HUB -> selectFilter(AppsFilter.GAMES)
            ControllerCommand.TRIGGER_L2 -> {
                if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = false, pulseBubble = true)
                } else if (count > 0) {
                    jumpTo(0, count)
                }
            }
            ControllerCommand.TRIGGER_R2 -> {
                if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = true, pulseBubble = true)
                } else if (count > 0) {
                    jumpTo(count - 1, count)
                }
            }
            ControllerCommand.LEFT_STICK_CLICK -> coordinator.requestOpenSearch()
            ControllerCommand.RIGHT_STICK_CLICK -> jumpTo((count - 1).coerceAtLeast(0), count)
            ControllerCommand.ACTION_X -> {
                val app = state.filteredApps.getOrNull(state.focusedIndex) ?: return
                openAppActionMenu(app)
            }
            ControllerCommand.ACTION_Y -> {
                haptics.confirm()
                refreshInstalledApps()
                coordinator.postMessage("Refreshed installed apps.")
            }
            else -> Unit
        }
    }

    private fun jumpTo(target: Int, count: Int) {
        if (count == 0 || target == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = buildAlphabetBar(
                    apps = current.filteredApps,
                    focusedIndex = target,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun onAppTapped(index: Int) {
        val app = _uiState.value.filteredApps.getOrNull(index) ?: return
        _uiState.update { current ->
            current.copy(
                focusedIndex = index,
                alphabetBar = buildAlphabetBar(
                    apps = current.filteredApps,
                    focusedIndex = index,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        publishCurrentFocus()
        haptics.confirm()
        launchApp(app)
    }

    fun launchFromMenu(app: InstalledAppInfo) {
        dismissAppActionMenu()
        launchApp(app)
    }

    fun launchFromMenuOnScreen(app: InstalledAppInfo, screen: AppLaunchScreen) {
        dismissAppActionMenu()
        launchApp(app, explicitScreen = screen)
    }

    private fun launchApp(app: InstalledAppInfo, explicitScreen: AppLaunchScreen? = null) {
        val effectiveScreen = explicitScreen ?: app.shortcut.preferredScreen.resolveEffective(
            _uiState.value.defaultAppLaunchScreen
        )
        val targetDisplayId = dualScreenEngine.resolveAppLaunchDisplayId(effectiveScreen)
        val ok = systemBridge.launchApp(
            packageName = app.shortcut.packageName,
            activityName = app.shortcut.activityName,
            targetDisplayId = targetDisplayId
        )
        if (ok) {
            val launchedOnSecondary = targetDisplayId != null &&
                targetDisplayId == dualScreenEngine.state.value.secondaryDisplayId
            if (launchedOnSecondary) {
                dualScreenEngine.markExternalAppOnSecondaryDisplay(app.shortcut.packageName)
            }
            if (explicitScreen != null && dualScreenEngine.state.value.hasSecondaryDisplay) {
                val where = if (effectiveScreen == AppLaunchScreen.BOTTOM_SECONDARY) "bottom screen" else "top screen"
                coordinator.postMessage("Opening ${app.shortcut.label} on $where.")
            }
            viewModelScope.launch {
                shortcutDao.upsertAppShortcut(
                    app.shortcut.copy(lastLaunchedEpochMs = System.currentTimeMillis()).toEntity()
                )
                playSessionTracker.onAppLaunched(
                    packageName = app.shortcut.packageName,
                    label = app.shortcut.label,
                    launchedOnBottomScreen = effectiveScreen == AppLaunchScreen.BOTTOM_SECONDARY
                )
            }
        } else {
            coordinator.postMessage("Could not launch ${app.shortcut.label}.")
        }
    }

    private fun moveTo(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = buildAlphabetBar(
                    apps = current.filteredApps,
                    focusedIndex = target,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun setAlphabetBarFocused(focused: Boolean) {
        _uiState.update { current ->
            current.copy(
                alphabetBar = current.alphabetBar.copy(isFocused = focused && current.alphabetBar.showLetters)
            )
        }
    }

    private fun stepAlphabetLetter(forward: Boolean, pulseBubble: Boolean) {
        val state = _uiState.value
        val next = AlphabetIndex.nextAvailableBucketIndex(
            firstIndexByBucket = state.alphabetBar.firstIndexByBucket,
            currentBucket = state.alphabetBar.activeBucket,
            forward = forward
        )
        if (next == null) {
            haptics.boundaryThud()
            return
        }
        val nextPulse = if (pulseBubble) state.alphabetBar.jumpPulseToken + 1 else state.alphabetBar.jumpPulseToken
        _uiState.update { current ->
            current.copy(
                focusedIndex = next.second,
                alphabetBar = buildAlphabetBar(
                    apps = current.filteredApps,
                    focusedIndex = next.second,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = nextPulse
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun buildAlphabetBar(
        apps: List<InstalledAppInfo>,
        focusedIndex: Int,
        isBarFocused: Boolean,
        pulseToken: Int
    ): AlphabetBarState = AlphabetIndex.buildState(
        titles = apps.map { it.shortcut.label },
        focusedIndex = focusedIndex,
        itemsPerPage = AppsGridLayoutMath.ITEMS_PER_PAGE,
        isAlphabeticalSort = true,
        isBarFocused = isBarFocused,
        jumpPulseToken = pulseToken
    )

    private fun applyFilter(apps: List<InstalledAppInfo>, filter: AppsFilter): List<InstalledAppInfo> {
        val filtered = when (filter) {
            AppsFilter.ALL -> apps
            AppsFilter.GAMES -> apps.filter { it.shortcut.isGame }
        }
        return filtered.sortedWith(
            compareBy<InstalledAppInfo> { AlphabetIndex.sortTitleKey(it.shortcut.label) }
                .thenBy { it.shortcut.label.lowercase() }
        )
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val app = state.filteredApps.getOrNull(state.focusedIndex)
        coordinator.publishFocusedPreview(
            if (app != null) {
                FocusedItemPreview(
                    hub = LauncherHub.APPS,
                    title = app.shortcut.label,
                    subtitle = if (app.shortcut.isPinnedToHome) "Pinned Android ${if (app.shortcut.isGame) "Game" else "App"}" else if (app.shortcut.isGame) "Installed Android Game" else "Installed Android App",
                    description = "Launches directly from Console Front-End on your preferred display.",
                    badgeText = if (app.shortcut.isPinnedToHome) "PIN" else if (app.shortcut.isGame) "GAME" else "APP",
                    playTimeMinutes = app.shortcut.playTimeMinutes,
                    canLaunch = true,
                    launchTargetId = "app:${app.shortcut.packageName}",
                    appPackageName = app.shortcut.packageName
                )
            } else {
                FocusedItemPreview(
                    hub = LauncherHub.APPS,
                    title = "Apps",
                    subtitle = if (state.activeFilter == AppsFilter.GAMES) "No games flagged" else "No launchable apps",
                    description = "Installed Android apps appear here and launch directly from the launcher.",
                    badgeText = "APPS"
                )
            }
        )
    }

    companion object {
        const val ACTION_MENU_LAUNCH_TOP = 0
        const val ACTION_MENU_LAUNCH_BOTTOM = 1
        const val ACTION_MENU_CYCLE_PREFERRED = 2
        const val ACTION_MENU_TOGGLE_PIN = 3
        const val ACTION_MENU_LAST_INDEX = 3
    }
}
