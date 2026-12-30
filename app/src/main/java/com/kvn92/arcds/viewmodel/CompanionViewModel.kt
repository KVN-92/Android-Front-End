package com.kvn92.arcds.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.arcds.core.display.DisplayEnvironmentState
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.shizuku.ShizukuClosePolicy
import com.kvn92.arcds.core.shizuku.ShizukuController
import com.kvn92.arcds.core.shizuku.ShizukuStatusSnapshot
import com.kvn92.arcds.core.shizuku.TrackedEmulatorSession
import com.kvn92.arcds.core.system.ActivePlaySession
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.LibraryQueryEngine
import com.kvn92.arcds.core.system.PlaySessionTracker
import com.kvn92.arcds.core.system.SystemStatusSnapshot
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.dao.ConsoleDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.ShortcutDao
import com.kvn92.arcds.data.local.entity.toModel
import com.kvn92.arcds.data.model.CompanionDimPolicy
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.CompanionGameTab
import com.kvn92.arcds.data.model.CompanionSurfaceMode
import com.kvn92.arcds.data.model.CompanionSurfaceModeResolver
import com.kvn92.arcds.data.model.CompanionTimerEngine
import com.kvn92.arcds.data.model.CompanionTimerSnapshot
import com.kvn92.arcds.data.model.CompanionTrophyFilter
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.RaGameChecklist
import com.kvn92.arcds.data.model.RaRefreshCooldownPolicy
import com.kvn92.arcds.data.model.SearchResultItem
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.data.remote.impl.HttpRetroAchievementsClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CompanionUiState(
    val activeHub: LauncherHub = LauncherHub.LIBRARY,
    val syncedConsoleId: String? = null,
    val focusedPreview: FocusedItemPreview? = null,
    val surfaceMode: CompanionSurfaceMode = CompanionSurfaceMode.BROWSING_HUB,
    val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
    val displayState: DisplayEnvironmentState = DisplayEnvironmentState(),
    val searchQuery: String = "",
    val searchResults: List<SearchResultItem> = emptyList(),
    val isSearchOverlayOpen: Boolean = false,
    val companionDimMode: CompanionGameDimMode = CompanionGameDimMode.COMPANION_VIEW,
    val isCompanionSleeping: Boolean = false,
    val shouldBeNonFocusableForGameplay: Boolean = false,
    val countdownAlarmPulseActive: Boolean = false,
    val reduceMotion: Boolean = false,
    val activeRunningEmulator: TrackedEmulatorSession? = null,
    val canManualCloseEmulator: Boolean = false,
    // Active-game Companion View state
    val activeGameTab: CompanionGameTab = CompanionGameTab.CLOCK_TIMER,
    val activeGameTitle: String? = null,
    val activeGameConsoleId: String? = null,
    val activeGameEmulatorLabel: String? = null,
    val activeGameArtUrl: String? = null,
    val activeGameRaGameId: String? = null,
    val activeGameRaChecklist: RaGameChecklist? = null,
    val activeGameRaFilter: CompanionTrophyFilter = CompanionTrophyFilter.ALL,
    val activeGameRaPinnedIds: Set<String> = emptySet(),
    val activeGameRaLoading: Boolean = false,
    val activeGameRaOffline: Boolean = false,
    val activeGameRaRefreshCooldownSec: Int = 0,
    val timerSnapshot: CompanionTimerSnapshot = CompanionTimerSnapshot(),
    // Browsing helper: recent played games grouped by consoleId for CoverFlow shelf
    val recentGamesByConsoleId: Map<String, List<GameItem>> = emptyMap()
)

/**
 * State holder for Screen 2 (Bottom / Companion display):
 * - Locked two-screen hub expansions (Library, RomM, RetroAchievements, Downloads, Settings, Apps).
 * - Quick Settings Split when Left Blade opens on Top.
 * - Active-Game Companion View (Achievements checklist, Session Stopwatch, 15/30/60m Countdown Timer,
 *   1-tap OLED Sleep, Shizuku 2-tap Close Emulator inside Clock & Timer tab).
 * - Cross-Library Search indexing.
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
    private val shizukuController: ShizukuController? = null,
    private val retroAchievementsClient: HttpRetroAchievementsClient? = null,
    private val haptics: HapticFeedbackController? = null
) : ViewModel() {

    private val catalogConsolesById: Map<String, ConsoleInfo> =
        consoleCatalog.allSpecs().associate { it.info.id to it.info }

    private val timerEngine = CompanionTimerEngine()
    private var tickerJob: Job? = null
    private var activeRaFetchJob: Job? = null
    private var lastObservedSessionStartMs: Long? = null

    private val _companionDimMode = MutableStateFlow(CompanionGameDimMode.COMPANION_VIEW)
    private val _reduceMotion = MutableStateFlow(false)
    private val _awakeOverrideSessionStartMs = MutableStateFlow<Long?>(null)
    private val _manualSleepSessionStartMs = MutableStateFlow<Long?>(null)
    private val _autoSleepTimedOut = MutableStateFlow(false)
    private val _lastInteractionEpochMs = MutableStateFlow(System.currentTimeMillis())
    private val _searchResults = MutableStateFlow<List<SearchResultItem>>(emptyList())
    private val _latestPrefs = MutableStateFlow(LauncherPreferences())
    private val _recentGamesByConsole = MutableStateFlow<Map<String, List<GameItem>>>(emptyMap())

    private val _activeGameTab = MutableStateFlow(CompanionGameTab.CLOCK_TIMER)
    private val _timerSnapshot = MutableStateFlow(CompanionTimerSnapshot())
    private val _activeGameRaState = MutableStateFlow(ActiveGameRaSlice())

    private val coreFlow = combine(
        coordinator.activeHub,
        coordinator.focusedPreview,
        systemBridge.systemStatus,
        dualScreenEngine.state,
        playSessionTracker.activeSession
    ) { hub, preview, status, display, session ->
        CoreSlice(hub, preview, status, display, session)
    }

    private val foregroundFlow = combine(
        coordinator.isLauncherInForeground,
        coordinator.isQuickPanelOpen,
        coordinator.appDrawerState
    ) { inForeground, quickOpen, drawerState ->
        Triple(inForeground, quickOpen, drawerState.isOpen)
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
        _manualSleepSessionStartMs,
        _autoSleepTimedOut
    ) { dimMode, reduceMotion, awakeOverride, manualSleep, autoSleepTimedOut ->
        SleepSlice(dimMode, reduceMotion, awakeOverride, manualSleep, autoSleepTimedOut)
    }

    private val shizukuFlow = combine(
        shizukuController?.status ?: flowOf(ShizukuStatusSnapshot()),
        shizukuController?.trackedEmulator ?: flowOf(null),
        _latestPrefs
    ) { status, tracked, prefs ->
        val showClose = ShizukuClosePolicy.shouldShowManualCloseInUi(status, prefs, tracked)
        Triple(tracked, showClose, prefs.pinnedAchievementsByGame())
    }

    private val companionInteractiveFlow = combine(
        _activeGameTab,
        _timerSnapshot,
        _activeGameRaState,
        _recentGamesByConsole,
        foregroundFlow
    ) { tab, timer, raSlice, recentByConsole, fgTriple ->
        InteractiveSlice(
            tab = tab,
            timer = timer,
            ra = raSlice,
            recentByConsole = recentByConsole,
            isLauncherInForeground = fgTriple.first,
            isQuickPanelOpen = fgTriple.second,
            isAppDrawerOpen = fgTriple.third
        )
    }

    val uiState: StateFlow<CompanionUiState> = combine(
        coreFlow,
        searchFlow,
        sleepFlow,
        shizukuFlow,
        companionInteractiveFlow
    ) { core, search, sleep, shizukuTriple, interactive ->
        val session = core.session
        val hasExternalAppOnCompanion = core.display.externalAppOnSecondaryPackage != null ||
            session?.launchedOnBottomScreen == true
        val awakeOverride = session != null && sleep.awakeOverrideSessionStartMs == session.startedAtEpochMs
        val manualSleep = session != null && sleep.manualSleepSessionStartMs == session.startedAtEpochMs

        val surfaceMode = CompanionSurfaceModeResolver.resolveMode(
            isLauncherInForeground = interactive.isLauncherInForeground,
            isQuickPanelOpen = interactive.isQuickPanelOpen,
            hasActiveSession = session != null,
            isAndroidAppSession = session?.appPackageName != null,
            consoleId = session?.consoleId,
            emulatorPackageName = session?.emulatorPackageName,
            hasExternalAppOnCompanion = hasExternalAppOnCompanion,
            dimMode = sleep.dimMode,
            isManuallySleeping = manualSleep,
            awakeOverrideForSession = awakeOverride,
            autoSleepTimedOut = sleep.autoSleepTimedOut,
            isAppDrawerOpen = interactive.isAppDrawerOpen
        )

        val resolvedRaGameId = interactive.ra.resolvedRaGameId ?: session?.raGameId
        val pinnedIds = resolvedRaGameId?.let { shizukuTriple.third[it] }.orEmpty()
        val isSleeping = surfaceMode == CompanionSurfaceMode.SLEEP_CURTAIN
        val nonFocusable = surfaceMode == CompanionSurfaceMode.ACTIVE_GAME_COMPANION ||
            surfaceMode == CompanionSurfaceMode.SLEEP_CURTAIN

        CompanionUiState(
            activeHub = core.hub,
            syncedConsoleId = core.preview?.consoleId,
            focusedPreview = core.preview,
            surfaceMode = surfaceMode,
            systemStatus = core.status,
            displayState = core.display,
            searchQuery = search.query,
            searchResults = search.results,
            isSearchOverlayOpen = search.isOpen,
            companionDimMode = sleep.dimMode,
            isCompanionSleeping = isSleeping,
            shouldBeNonFocusableForGameplay = nonFocusable,
            countdownAlarmPulseActive = interactive.timer.countdownAlarmPulseActive,
            reduceMotion = sleep.reduceMotion,
            activeRunningEmulator = shizukuTriple.first,
            canManualCloseEmulator = shizukuTriple.second,
            activeGameTab = interactive.tab,
            activeGameTitle = session?.gameTitle,
            activeGameConsoleId = session?.consoleId,
            activeGameEmulatorLabel = session?.emulatorLabel,
            activeGameArtUrl = session?.artUrl,
            activeGameRaGameId = resolvedRaGameId,
            activeGameRaChecklist = interactive.ra.checklist,
            activeGameRaFilter = interactive.ra.filter,
            activeGameRaPinnedIds = pinnedIds,
            activeGameRaLoading = interactive.ra.isLoading,
            activeGameRaOffline = interactive.ra.isOffline,
            activeGameRaRefreshCooldownSec = interactive.ra.cooldownSeconds,
            timerSnapshot = interactive.timer,
            recentGamesByConsoleId = interactive.recentByConsole
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CompanionUiState()
    )

    init {
        viewModelScope.launch {
            preferencesDataSource.preferencesFlow.collect { prefs ->
                _latestPrefs.value = prefs
                _companionDimMode.value = prefs.companionGameDimMode
                _reduceMotion.value = prefs.reduceMotion
                ensureTickerIfNeeded()
            }
        }
        observeLazySearchResults()
        observeRecentGamesByConsole()
        observePlaySessionAndForeground()
        viewModelScope.launch {
            coordinator.openSearchRequests.collect {
                coordinator.openSearchOverlay()
            }
        }
    }

    private fun observeRecentGamesByConsole() {
        viewModelScope.launch {
            gameDao.observeLocalOnly()
                .flowOn(Dispatchers.IO)
                .collect { entities ->
                    val grouped = entities.asSequence()
                        .map { it.toModel() }
                        .filter {
                            !it.isHidden &&
                                !it.isStorageOffline &&
                                (it.lastPlayedEpochMs != null || it.playTimeMinutes > 0) &&
                                LibraryQueryEngine.isLocalGame(it)
                        }
                        .sortedByDescending { it.lastPlayedEpochMs ?: 0L }
                        .groupBy { it.consoleId }
                        .mapValues { (_, list) -> list.take(6) }
                    _recentGamesByConsole.value = grouped
                }
        }
    }

    private fun observePlaySessionAndForeground() {
        viewModelScope.launch {
            coordinator.isLauncherInForeground.collect { inForeground ->
                timerEngine.onLauncherForegroundChanged(inForeground)
                _timerSnapshot.value = timerEngine.snapshot()
                if (!inForeground) {
                    _lastInteractionEpochMs.value = System.currentTimeMillis()
                    _autoSleepTimedOut.value = false
                }
                ensureTickerIfNeeded()
            }
        }

        viewModelScope.launch {
            playSessionTracker.activeSession.collect { session ->
                val startMs = session?.startedAtEpochMs
                if (startMs != lastObservedSessionStartMs) {
                    lastObservedSessionStartMs = startMs
                    timerEngine.onSessionChanged(startMs)
                    _timerSnapshot.value = timerEngine.snapshot()
                    _autoSleepTimedOut.value = false
                    _lastInteractionEpochMs.value = System.currentTimeMillis()
                    _manualSleepSessionStartMs.value = null
                    _awakeOverrideSessionStartMs.value = null
                    if (session != null && session.appPackageName == null) {
                        val matchedRaId = resolveRaGameIdForSession(session)
                        val isRaConfigured = _latestPrefs.value.raUsername.isNotBlank() &&
                            _latestPrefs.value.raApiKey.isNotBlank()
                        val defaultTab = CompanionSurfaceModeResolver.resolveDefaultGameTab(
                            hasRaGameId = isRaConfigured && !matchedRaId.isNullOrBlank()
                        )
                        _activeGameTab.value = defaultTab
                        _activeGameRaState.value = ActiveGameRaSlice(
                            resolvedRaGameId = matchedRaId,
                            filter = CompanionTrophyFilter.ALL
                        )
                        if (isRaConfigured && !matchedRaId.isNullOrBlank()) {
                            loadActiveGameChecklist(session, matchedRaId, forceNetwork = false)
                        }
                    } else {
                        activeRaFetchJob?.cancel()
                        _activeGameRaState.value = ActiveGameRaSlice()
                    }
                    ensureTickerIfNeeded()
                }
            }
        }
    }

    private fun resolveRaGameIdForSession(session: ActivePlaySession): String? {
        session.raGameId?.takeIf { it.isNotBlank() }?.let { return it }
        val feed = retroAchievementsClient?.profileFeed?.value ?: return null
        val normTitle = session.gameTitle.trim().lowercase()
        return feed.allTrackedGames.firstOrNull { ra ->
            ra.title.trim().lowercase() == normTitle
        }?.gameId
    }

    private fun loadActiveGameChecklist(
        session: ActivePlaySession,
        raGameId: String?,
        forceNetwork: Boolean
    ) {
        val client = retroAchievementsClient ?: return
        activeRaFetchJob?.cancel()
        val cachedMatches = client.activeChecklist.value?.takeIf {
            !raGameId.isNullOrBlank() && it.gameId == raGameId
        }
        _activeGameRaState.update {
            it.copy(
                resolvedRaGameId = raGameId ?: it.resolvedRaGameId,
                checklist = cachedMatches ?: it.checklist,
                isLoading = cachedMatches == null || forceNetwork,
                isOffline = false
            )
        }
        activeRaFetchJob = viewModelScope.launch {
            client.fetchChecklistForGame(
                consoleId = session.consoleId.orEmpty(),
                gameTitle = session.gameTitle,
                raGameIdOverride = raGameId
            ).onSuccess { checklist ->
                _activeGameRaState.update {
                    it.copy(
                        resolvedRaGameId = checklist.gameId.ifBlank { it.resolvedRaGameId },
                        checklist = checklist,
                        isLoading = false,
                        isOffline = checklist.isFromCache
                    )
                }
            }.onFailure {
                _activeGameRaState.update { current ->
                    current.copy(
                        isLoading = false,
                        isOffline = true
                    )
                }
            }
        }
    }

    private fun ensureTickerIfNeeded() {
        val snapshot = timerEngine.snapshot()
        val hasSession = playSessionTracker.activeSession.value != null
        val inGame = hasSession && !coordinator.isLauncherInForeground.value
        val needsAutoSleepWatch = inGame &&
            _companionDimMode.value == CompanionGameDimMode.AUTO_SLEEP_30S &&
            !_autoSleepTimedOut.value
        val needsCooldownTick = _activeGameRaState.value.cooldownSeconds > 0
        if (!snapshot.needsTicker && !needsAutoSleepWatch && !needsCooldownTick) {
            return
        }
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val now = System.currentTimeMillis()
                var alarmFired = false
                val nextSnap = timerEngine.snapshot { alarmFired = true }
                _timerSnapshot.value = nextSnap

                if (alarmFired) {
                    haptics?.confirm()
                }

                // Update RA 5s refresh cooldown countdown if active
                val raState = _activeGameRaState.value
                if (raState.lastRefreshEpochMs > 0L) {
                    val left = RaRefreshCooldownPolicy.remainingCooldownSeconds(raState.lastRefreshEpochMs, now)
                    if (left != raState.cooldownSeconds) {
                        _activeGameRaState.update { it.copy(cooldownSeconds = left) }
                    }
                }

                // Evaluate 30s auto-sleep timeout when playing a single-screen game
                val activeSession = playSessionTracker.activeSession.value
                val playingInBg = activeSession != null && !coordinator.isLauncherInForeground.value
                if (playingInBg &&
                    _companionDimMode.value == CompanionGameDimMode.AUTO_SLEEP_30S &&
                    !_autoSleepTimedOut.value &&
                    (now - _lastInteractionEpochMs.value) >= CompanionDimPolicy.AUTO_SLEEP_IDLE_MS
                ) {
                    _autoSleepTimedOut.value = true
                }

                val stillNeedsCooldown = _activeGameRaState.value.cooldownSeconds > 0
                val stillNeedsAutoSleep = playingInBg &&
                    _companionDimMode.value == CompanionGameDimMode.AUTO_SLEEP_30S &&
                    !_autoSleepTimedOut.value
                if (!nextSnap.needsTicker && !stillNeedsCooldown && !stillNeedsAutoSleep) {
                    break
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private fun observeLazySearchResults() {
        viewModelScope.launch {
            coordinator.isSearchOverlayOpen
                .flatMapLatest { isOpen ->
                    if (!isOpen) {
                        flowOf(emptyList())
                    } else {
                        val preparedIndexFlow = combine(
                            consoleDao.observeAll(),
                            gameDao.observeLocalOnly(),
                            gameDao.observeCloudForRomm(),
                            shortcutDao.observeAppShortcuts()
                        ) { consoleRows, localRows, cloudRows, shortcutRows ->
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
                            LibraryQueryEngine.prepareSearchIndex(
                                consoles = localConsoles,
                                games = allGames,
                                apps = apps
                            )
                        }.flowOn(Dispatchers.Default)

                        val debouncedQuery = coordinator.searchQuery.debounce { query ->
                            if (query.isBlank()) 0L else 60L
                        }

                        combine(debouncedQuery, preparedIndexFlow) { query, index ->
                            LibraryQueryEngine.searchPrepared(
                                index = index,
                                query = query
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

    fun recordCompanionInteraction() {
        _lastInteractionEpochMs.value = System.currentTimeMillis()
        if (_autoSleepTimedOut.value) {
            _autoSleepTimedOut.value = false
        }
        ensureTickerIfNeeded()
    }

    fun selectActiveGameTab(tab: CompanionGameTab) {
        recordCompanionInteraction()
        if (tab == CompanionGameTab.SLEEP) {
            sleepCompanionScreen()
            return
        }
        _activeGameTab.value = tab
        if (tab == CompanionGameTab.ACHIEVEMENTS) {
            val session = playSessionTracker.activeSession.value
            val raState = _activeGameRaState.value
            if (session != null && raState.checklist == null && !raState.isLoading) {
                loadActiveGameChecklist(session, raState.resolvedRaGameId, forceNetwork = false)
            }
        }
    }

    fun setActiveGameRaFilter(filter: CompanionTrophyFilter) {
        recordCompanionInteraction()
        _activeGameRaState.update { it.copy(filter = filter) }
    }

    fun togglePinActiveGameAchievement(achievementId: String) {
        recordCompanionInteraction()
        val raGameId = _activeGameRaState.value.resolvedRaGameId
            ?: _activeGameRaState.value.checklist?.gameId
            ?: playSessionTracker.activeSession.value?.raGameId
            ?: return
        haptics?.confirm()
        viewModelScope.launch {
            preferencesDataSource.togglePinnedRaAchievement(raGameId, achievementId)
        }
    }

    fun refreshActiveGameChecklist() {
        recordCompanionInteraction()
        val session = playSessionTracker.activeSession.value ?: return
        val now = System.currentTimeMillis()
        val raState = _activeGameRaState.value
        if (raState.isLoading) return
        val remaining = RaRefreshCooldownPolicy.remainingCooldownSeconds(raState.lastRefreshEpochMs, now)
        if (remaining > 0) return
        _activeGameRaState.update {
            it.copy(
                lastRefreshEpochMs = now,
                cooldownSeconds = (RaRefreshCooldownPolicy.COOLDOWN_MS / 1000L).toInt()
            )
        }
        haptics?.tick()
        loadActiveGameChecklist(session, raState.resolvedRaGameId, forceNetwork = true)
        ensureTickerIfNeeded()
    }

    fun toggleStopwatchPause() {
        recordCompanionInteraction()
        timerEngine.toggleStopwatchPause()
        _timerSnapshot.value = timerEngine.snapshot()
        ensureTickerIfNeeded()
    }

    fun resetStopwatch() {
        recordCompanionInteraction()
        timerEngine.resetStopwatch()
        _timerSnapshot.value = timerEngine.snapshot()
        ensureTickerIfNeeded()
    }

    fun startCountdownPreset(minutes: Int) {
        recordCompanionInteraction()
        haptics?.tick()
        timerEngine.startCountdownPreset(minutes)
        _timerSnapshot.value = timerEngine.snapshot()
        ensureTickerIfNeeded()
    }

    fun toggleCountdownPause() {
        recordCompanionInteraction()
        timerEngine.toggleCountdownPause()
        _timerSnapshot.value = timerEngine.snapshot()
        ensureTickerIfNeeded()
    }

    fun resetCountdown() {
        recordCompanionInteraction()
        timerEngine.resetCountdown()
        _timerSnapshot.value = timerEngine.snapshot()
        ensureTickerIfNeeded()
    }

    fun dismissCountdownAlarm() {
        recordCompanionInteraction()
        timerEngine.dismissCountdownAlarm()
        _timerSnapshot.value = timerEngine.snapshot()
    }

    fun wakeCompanionScreen() {
        recordCompanionInteraction()
        timerEngine.dismissCountdownAlarm()
        _timerSnapshot.value = timerEngine.snapshot()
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
        coordinator.postMessage("Offline guide reader is coming in a future update.")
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
        val manualSleepSessionStartMs: Long?,
        val autoSleepTimedOut: Boolean
    )

    private data class ActiveGameRaSlice(
        val resolvedRaGameId: String? = null,
        val checklist: RaGameChecklist? = null,
        val filter: CompanionTrophyFilter = CompanionTrophyFilter.ALL,
        val isLoading: Boolean = false,
        val isOffline: Boolean = false,
        val lastRefreshEpochMs: Long = 0L,
        val cooldownSeconds: Int = 0
    )

    private data class InteractiveSlice(
        val tab: CompanionGameTab,
        val timer: CompanionTimerSnapshot,
        val ra: ActiveGameRaSlice,
        val recentByConsole: Map<String, List<GameItem>>,
        val isLauncherInForeground: Boolean,
        val isQuickPanelOpen: Boolean,
        val isAppDrawerOpen: Boolean
    )
}
