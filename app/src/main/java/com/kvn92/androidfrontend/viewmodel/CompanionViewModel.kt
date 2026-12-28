package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.display.DisplayEnvironmentState
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.shizuku.ShizukuClosePolicy
import com.kvn92.androidfrontend.core.shizuku.ShizukuController
import com.kvn92.androidfrontend.core.shizuku.ShizukuStatusSnapshot
import com.kvn92.androidfrontend.core.shizuku.TrackedEmulatorSession
import com.kvn92.androidfrontend.core.system.ActivePlaySession
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.CompanionDimPolicy
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CompanionUiState(
    val activeHub: LauncherHub = LauncherHub.LIBRARY,
    val syncedConsoleId: String? = null,
    val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
    val displayState: DisplayEnvironmentState = DisplayEnvironmentState(),
    val searchQuery: String = "",
    val searchResults: List<SearchResultItem> = emptyList(),
    val isSearchOverlayOpen: Boolean = false,
    val companionDimMode: CompanionGameDimMode = CompanionGameDimMode.BLACKOUT,
    val isCompanionSleeping: Boolean = false,
    val reduceMotion: Boolean = false,
    val activeRunningEmulator: TrackedEmulatorSession? = null,
    val canManualCloseEmulator: Boolean = false
)

/**
 * Lean state holder for the secondary display while the Companion UI is blanked pending revamp.
 * Preserves Cross-Library Search indexing, Bottom Screen During Games dim/sleep policy,
 * optional Shizuku live emulator stop strip (only when Shizuku is active),
 * and tap-to-wake (including when the Screen 2 controller keyboard opens).
 * Room database columns for guides, notes, and video snaps remain untouched for future use.
 */
class CompanionViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    private val playSessionTracker: PlaySessionTracker,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val shortcutDao: ShortcutDao,
    private val consoleCatalog: BuiltInConsoleCatalog = BuiltInConsoleCatalog(),
    private val shizukuController: ShizukuController? = null
) : ViewModel() {

    private val catalogConsolesById: Map<String, ConsoleInfo> =
        consoleCatalog.allSpecs().associate { it.info.id to it.info }

    private val _companionDimMode = MutableStateFlow(CompanionGameDimMode.BLACKOUT)
    private val _reduceMotion = MutableStateFlow(false)
    private val _awakeOverrideSessionStartMs = MutableStateFlow<Long?>(null)
    private val _manualSleepSessionStartMs = MutableStateFlow<Long?>(null)
    private val _searchResults = MutableStateFlow<List<SearchResultItem>>(emptyList())
    private val _latestPrefs = MutableStateFlow(com.kvn92.androidfrontend.data.local.LauncherPreferences())

    private val coreFlow = combine(
        coordinator.activeHub,
        coordinator.focusedPreview,
        systemBridge.systemStatus,
        dualScreenEngine.state,
        playSessionTracker.activeSession
    ) { hub, preview, status, display, session ->
        CoreSlice(hub, preview, status, display, session)
    }

    private val searchFlow = combine(
        coordinator.searchQuery,
        coordinator.isSearchOverlayOpen,
        _searchResults
    ) { query, open, results ->
        SearchSlice(query, open, results)
    }

    private val sleepFlow = combine(
        _companionDimMode,
        _reduceMotion,
        _awakeOverrideSessionStartMs,
        _manualSleepSessionStartMs
    ) { dimMode, reduceMotion, awakeOverride, manualSleep ->
        SleepSlice(dimMode, reduceMotion, awakeOverride, manualSleep)
    }

    private val shizukuFlow = combine(
        shizukuController?.status ?: flowOf(ShizukuStatusSnapshot()),
        shizukuController?.trackedEmulator ?: flowOf(null),
        _latestPrefs
    ) { status, tracked, prefs ->
        val showClose = ShizukuClosePolicy.shouldShowManualCloseInUi(status, prefs, tracked)
        tracked to showClose
    }

    val uiState: StateFlow<CompanionUiState> = combine(
        coreFlow,
        searchFlow,
        sleepFlow,
        shizukuFlow
    ) { core, search, sleep, shizukuPair ->
        val session = core.session
        val hasExternalAppOnCompanion = core.display.externalAppOnSecondaryPackage != null ||
            session?.launchedOnBottomScreen == true
        val awakeOverride = session != null && sleep.awakeOverrideSessionStartMs == session.startedAtEpochMs
        val manualSleep = session != null && sleep.manualSleepSessionStartMs == session.startedAtEpochMs
        val policySleep = CompanionDimPolicy.shouldSleepCompanion(
            hasActiveSession = session != null,
            isAndroidAppSession = session?.appPackageName != null,
            consoleId = session?.consoleId,
            dimMode = sleep.dimMode,
            awakeOverrideForSession = awakeOverride,
            hasExternalAppOnCompanion = hasExternalAppOnCompanion,
            emulatorPackageName = session?.emulatorPackageName
        )
        CompanionUiState(
            activeHub = core.hub,
            syncedConsoleId = core.preview?.consoleId,
            systemStatus = core.status,
            displayState = core.display,
            searchQuery = search.query,
            searchResults = search.results,
            isSearchOverlayOpen = search.isOpen,
            companionDimMode = sleep.dimMode,
            isCompanionSleeping = policySleep || manualSleep,
            reduceMotion = sleep.reduceMotion,
            activeRunningEmulator = shizukuPair.first,
            canManualCloseEmulator = shizukuPair.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CompanionUiState()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeLazySearchResults() {
        viewModelScope.launch {
            coordinator.isSearchOverlayOpen
                .flatMapLatest { isOpen ->
                    if (!isOpen) {
                        flowOf(emptyList())
                    } else {
                        combine(
                            coordinator.searchQuery,
                            consoleDao.observeAll(),
                            gameDao.observeLocalOnly(),
                            gameDao.observeCloudForRomm(),
                            shortcutDao.observeAppShortcuts()
                        ) { query, consoleRows, localRows, cloudRows, shortcutRows ->
                            val consoles = consoleRows.map { it.toModel() }
                            val localGames = localRows.map { it.toModel() }
                            val cloudGames = cloudRows.map { it.toModel() }
                            val allGames = localGames + cloudGames
                            val apps = shortcutRows.map { shortcut ->
                                InstalledAppInfo(
                                    shortcut = shortcut.toModel(),
                                    icon = null,
                                    banner = null
                                )
                            }
                            val (localConsoles, _) = LibraryQueryEngine.filterLocalLibrary(
                                consoles = consoles,
                                games = allGames,
                                catalogConsolesById = catalogConsolesById
                            )
                            LibraryQueryEngine.searchAll(
                                query = query,
                                consoles = localConsoles,
                                games = allGames,
                                apps = apps
                            )
                        }.flowOn(Dispatchers.Default)
                    }
                }
                .collect { results ->
                    _searchResults.value = results
                    if (coordinator.isSearchOverlayOpen.value) {
                        coordinator.updateVisibleSearchResults(results)
                    }
                }
        }
    }

    init {
        viewModelScope.launch {
            preferencesDataSource.preferencesFlow.collect { prefs ->
                _latestPrefs.value = prefs
                _companionDimMode.value = prefs.companionGameDimMode
                _reduceMotion.value = prefs.reduceMotion
            }
        }
        observeLazySearchResults()
        viewModelScope.launch {
            coordinator.openSearchRequests.collect {
                coordinator.openSearchOverlay()
            }
        }
    }

    fun wakeCompanionScreen() {
        _manualSleepSessionStartMs.value = null
        _awakeOverrideSessionStartMs.value = playSessionTracker.activeSession.value?.startedAtEpochMs
        viewModelScope.launch {
            shizukuController?.refreshTrackedEmulatorAliveState()
        }
    }

    fun sleepCompanionScreen() {
        val startMs = playSessionTracker.activeSession.value?.startedAtEpochMs
        _awakeOverrideSessionStartMs.value = null
        if (startMs != null) {
            _manualSleepSessionStartMs.value = startMs
        }
    }

    fun closeRunningEmulatorViaShizuku() {
        val shizuku = shizukuController ?: return
        viewModelScope.launch {
            val stopped = shizuku.manualCloseTrackedEmulator()
            if (stopped) {
                playSessionTracker.finishActiveSessionIfAny()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        coordinator.updateSearchQuery(query)
    }

    fun closeSearchOverlay() = coordinator.closeSearchOverlay()

    fun activateSearchResult(item: SearchResultItem) {
        coordinator.activateSearchResult(item)
    }

    fun openGuideForGameId(gameId: String) {
        coordinator.postMessage("Offline guide reader will return in the Companion revamp.")
    }

    private data class CoreSlice(
        val hub: LauncherHub,
        val preview: FocusedItemPreview?,
        val status: SystemStatusSnapshot,
        val display: DisplayEnvironmentState,
        val session: ActivePlaySession?
    )

    private data class SearchSlice(
        val query: String,
        val isOpen: Boolean,
        val results: List<SearchResultItem>
    )

    private data class SleepSlice(
        val dimMode: CompanionGameDimMode,
        val reduceMotion: Boolean,
        val awakeOverrideSessionStartMs: Long?,
        val manualSleepSessionStartMs: Long?
    )
}
