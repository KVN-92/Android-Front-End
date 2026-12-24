package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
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
    val isLoading: Boolean = true,
    val collections: List<GameCollection> = emptyList(),
    val actionMenuApp: InstalledAppInfo? = null
)

class AppsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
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
                        columns = AppsGridLayoutMath.COLUMNS
                    )
                }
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
                    systemBridge.launchApp(pkg)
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

            val apps = systemBridge.loadInstalledApps(
                recentLaunchMap = recentMap,
                pinnedPackages = pinned,
                playTimeMap = playTimeMap
            )
            _uiState.update { current ->
                val filtered = applyFilter(apps, current.activeFilter)
                val updatedMenuApp = current.actionMenuApp?.let { m ->
                    apps.firstOrNull { it.shortcut.packageName == m.shortcut.packageName }
                }
                current.copy(
                    allApps = apps,
                    filteredApps = filtered,
                    focusedIndex = if (filtered.isNotEmpty()) current.focusedIndex.coerceIn(0, filtered.size - 1) else 0,
                    isLoading = false,
                    actionMenuApp = updatedMenuApp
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
                focusedIndex = 0
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun openAppActionMenu(app: InstalledAppInfo) {
        _uiState.update { it.copy(actionMenuApp = app) }
        haptics.confirm()
    }

    fun dismissAppActionMenu() {
        _uiState.update { it.copy(actionMenuApp = null) }
    }

    fun togglePinnedToHome(app: InstalledAppInfo) {
        val nextPinned = !app.shortcut.isPinnedToHome
        viewModelScope.launch {
            shortcutDao.upsertAppShortcut(app.shortcut.copy(isPinnedToHome = nextPinned).toEntity())
            shortcutDao.setPinnedToHome(app.shortcut.packageName, nextPinned)
            refreshInstalledApps()
            coordinator.postMessage(
                if (nextPinned) "Pinned ${app.shortcut.label} to Home." else "Unpinned ${app.shortcut.label} from Home."
            )
        }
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

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onBack(): Boolean {
        if (_uiState.value.actionMenuApp != null) {
            dismissAppActionMenu()
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        if (state.actionMenuApp != null) return
        val count = state.filteredApps.size
        if (count == 0) {
            if (command != ControllerCommand.CONFIRM) haptics.boundaryThud()
            return
        }

        val cols = state.columns.coerceAtLeast(1)
        val idx = state.focusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT -> moveTo(idx - 1, count)
            ControllerCommand.MOVE_RIGHT -> moveTo(idx + 1, count)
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

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (state.actionMenuApp != null) return
        val count = state.filteredApps.size
        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.PREV_HUB,
            ControllerCommand.TRIGGER_L2 -> selectFilter(AppsFilter.ALL)
            ControllerCommand.NEXT_HUB,
            ControllerCommand.TRIGGER_R2 -> selectFilter(AppsFilter.GAMES)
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
        _uiState.update { it.copy(focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
    }

    fun onAppTapped(index: Int) {
        val app = _uiState.value.filteredApps.getOrNull(index) ?: return
        _uiState.update { it.copy(focusedIndex = index) }
        publishCurrentFocus()
        haptics.confirm()
        launchApp(app)
    }

    fun launchFromMenu(app: InstalledAppInfo) {
        dismissAppActionMenu()
        launchApp(app)
    }

    private fun launchApp(app: InstalledAppInfo) {
        val ok = systemBridge.launchApp(app.shortcut.packageName, app.shortcut.activityName)
        if (ok) {
            viewModelScope.launch {
                shortcutDao.upsertAppShortcut(
                    app.shortcut.copy(lastLaunchedEpochMs = System.currentTimeMillis()).toEntity()
                )
                playSessionTracker.onAppLaunched(app.shortcut.packageName, app.shortcut.label)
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
        _uiState.update { it.copy(focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun applyFilter(apps: List<InstalledAppInfo>, filter: AppsFilter): List<InstalledAppInfo> =
        when (filter) {
            AppsFilter.ALL -> apps
            AppsFilter.GAMES -> apps.filter { it.shortcut.isGame }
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
                    description = app.shortcut.packageName,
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
}
