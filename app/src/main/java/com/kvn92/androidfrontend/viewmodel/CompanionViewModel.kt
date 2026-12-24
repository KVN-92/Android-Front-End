package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.display.DisplayEnvironmentState
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.ActivePlaySession
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.core.system.GuideDocumentLoader
import com.kvn92.androidfrontend.core.system.GuideSource
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.core.system.RenderedPdfPage
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.core.system.VideoSnapResolver
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionDimPolicy
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.CompanionTab
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.RaGameChecklist
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CompanionUiState(
    val activeHub: LauncherHub = LauncherHub.LIBRARY,
    val activeTab: CompanionTab = CompanionTab.INSPECTOR,
    val focusedPreview: FocusedItemPreview? = null,
    val syncedConsoleId: String? = null,
    val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
    val displayState: DisplayEnvironmentState = DisplayEnvironmentState(),
    val isQuickPanelOpen: Boolean = false,
    val raProfileFeed: RetroAchievementsProfileFeed? = null,
    val activeSession: ActivePlaySession? = null,
    val activeSessionElapsedLabel: String = "",
    val activeChecklist: RaGameChecklist? = null,
    val isChecklistLoading: Boolean = false,
    val checklistError: String? = null,
    val guideSource: GuideSource? = null,
    val guideTextContent: String? = null,
    val guidePdfPage: RenderedPdfPage? = null,
    val isGuideLoading: Boolean = false,
    val guideError: String? = null,
    val hasTargetGuideAvailable: Boolean = false,
    val resolvedVideoSnapUri: String? = null,
    val targetGameIsFavorite: Boolean = false,
    val targetGameHasNotes: Boolean = false,
    val notesTargetGameId: String? = null,
    val currentGameNotes: String = "",
    val searchQuery: String = "",
    val searchResults: List<SearchResultItem> = emptyList(),
    val isSearchOverlayOpen: Boolean = false,
    val companionDimMode: CompanionGameDimMode = CompanionGameDimMode.BLACKOUT,
    val isCompanionSleeping: Boolean = false,
    val canManualSleepCompanion: Boolean = false,
    val reduceMotion: Boolean = false
)

/**
 * Shared reactive state holder for Screen 2 (real secondary display & portrait sim).
 * Powers live In-Game Companion mode, RA Trophy Checklist, Offline Guides & Manuals,
 * Cross-Library Touch Search, Per-Game Notes, and Quick Controls.
 */
class CompanionViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    private val retroAchievementsClient: HttpRetroAchievementsClient,
    private val playSessionTracker: PlaySessionTracker,
    private val guideDocumentLoader: GuideDocumentLoader,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val shortcutDao: ShortcutDao,
    private val videoSnapResolver: VideoSnapResolver? = null,
    private val haptics: HapticFeedbackController? = null
) : ViewModel() {

    private val _sessionElapsedLabel = MutableStateFlow("")
    private val _guideSource = MutableStateFlow<GuideSource?>(null)
    private val _guideTextContent = MutableStateFlow<String?>(null)
    private val _guidePdfPage = MutableStateFlow<RenderedPdfPage?>(null)
    private val _isGuideLoading = MutableStateFlow(false)
    private val _guideError = MutableStateFlow<String?>(null)
    private val _notesTargetGameId = MutableStateFlow<String?>(null)
    private val _currentGameNotes = MutableStateFlow("")
    private val _companionDimMode = MutableStateFlow(CompanionGameDimMode.BLACKOUT)
    private val _reduceMotion = MutableStateFlow(false)
    private val _awakeOverrideSessionStartMs = MutableStateFlow<Long?>(null)
    private val _resolvedVideoSnapUri = MutableStateFlow<String?>(null)
    private val _hasTargetGuideAvailable = MutableStateFlow(false)

    private var cachedConsoles: List<ConsoleInfo> = emptyList()
    private var cachedGames: List<GameItem> = emptyList()
    private var cachedApps: List<InstalledAppInfo> = emptyList()
    private val _searchResults = MutableStateFlow<List<SearchResultItem>>(emptyList())
    private val _mediaStateVersion = MutableStateFlow(0)
    private var mediaDiscoveryJob: Job? = null
    private var lastMediaTargetGameId: String? = null

    private val coreState = combine(
        coordinator.activeHub,
        coordinator.focusedPreview,
        systemBridge.systemStatus,
        dualScreenEngine.state,
        coordinator.isQuickPanelOpen
    ) { hub, preview, system, display, quickPanelOpen ->
        CoreSnapshot(hub, preview, system, display, quickPanelOpen)
    }

    private val sessionAndTabsState = combine(
        coordinator.companionTab,
        playSessionTracker.activeSession,
        _sessionElapsedLabel,
        coordinator.searchQuery,
        coordinator.isSearchOverlayOpen
    ) { tab, session, elapsed, query, overlayOpen ->
        TabSnapshot(tab, session, elapsed, query, overlayOpen)
    }

    private val raState = combine(
        retroAchievementsClient.profileFeed,
        retroAchievementsClient.activeChecklist,
        retroAchievementsClient.isChecklistLoading,
        retroAchievementsClient.checklistError
    ) { feed, checklist, loading, error ->
        RaSnapshot(feed, checklist, loading, error)
    }

    private val guideState = combine(
        _guideSource,
        _guideTextContent,
        _guidePdfPage,
        _isGuideLoading,
        _guideError
    ) { source, text, pdf, loading, error ->
        GuideSnapshot(source, text, pdf, loading, error)
    }

    private val notesSearchAndDimState = combine(
        _notesTargetGameId,
        _currentGameNotes,
        _searchResults,
        _companionDimMode,
        _awakeOverrideSessionStartMs
    ) { id, notes, results, dimMode, awakeStartMs ->
        NotesSearchAndDimSnapshot(id, notes, results, dimMode, awakeStartMs)
    }

    private val mediaAndMotionState = combine(
        _resolvedVideoSnapUri,
        _hasTargetGuideAvailable,
        _reduceMotion,
        _mediaStateVersion
    ) { videoUri, hasGuide, reduceMotion, _ ->
        MediaSnapshot(videoUri, hasGuide, reduceMotion)
    }

    private val baseState = combine(
        coreState,
        sessionAndTabsState,
        raState,
        guideState,
        notesSearchAndDimState
    ) { core, tabs, ra, guide, extra ->
        BaseSnapshot(core, tabs, ra, guide, extra)
    }

    val uiState: StateFlow<CompanionUiState> = combine(
        baseState,
        mediaAndMotionState
    ) { base, media ->
        val core = base.core
        val tabs = base.tabs
        val ra = base.ra
        val guide = base.guide
        val extra = base.extra
        val session = tabs.session
        val hasExternalAppOnCompanion = core.display.externalAppOnSecondaryPackage != null ||
            session?.launchedOnBottomScreen == true
        val awakeOverride = session != null && extra.awakeOverrideSessionStartMs == session.startedAtEpochMs
        val isSleeping = CompanionDimPolicy.shouldSleepCompanion(
            hasActiveSession = session != null,
            isAndroidAppSession = session?.appPackageName != null,
            consoleId = session?.consoleId,
            dimMode = extra.dimMode,
            awakeOverrideForSession = awakeOverride,
            hasExternalAppOnCompanion = hasExternalAppOnCompanion
        )
        val canManualSleep = extra.dimMode != CompanionGameDimMode.OFF &&
            !isSleeping &&
            CompanionDimPolicy.isEligibleSingleScreenGameSession(
                hasActiveSession = session != null,
                isAndroidAppSession = session?.appPackageName != null,
                consoleId = session?.consoleId,
                hasExternalAppOnCompanion = hasExternalAppOnCompanion
            )

        val syncedConsoleId = CompanionDeskResolver.resolveSyncedConsoleId(
            activeSessionConsoleId = session?.consoleId,
            activeSessionIsAndroidApp = session?.appPackageName != null,
            focusedPreview = core.preview
        )
        val targetGameId = extra.notesTargetGameId ?: core.preview?.gameId
        val targetGame = targetGameId?.let { id -> cachedGames.firstOrNull { it.id == id } }
        val isFavorite = targetGame?.isFavorite ?: (core.preview?.isFavorite == true)
        val hasNotes = extra.currentGameNotes.isNotBlank() || !core.preview?.notes.isNullOrBlank()
        val hasGuide = media.hasGuide ||
            core.preview?.hasGuide == true ||
            !targetGame?.guideUriOverride.isNullOrBlank()

        CompanionUiState(
            activeHub = core.hub,
            activeTab = tabs.tab,
            focusedPreview = core.preview,
            syncedConsoleId = syncedConsoleId,
            systemStatus = core.system,
            displayState = core.display,
            isQuickPanelOpen = core.quickPanelOpen,
            raProfileFeed = ra.feed,
            activeSession = session,
            activeSessionElapsedLabel = tabs.elapsed,
            activeChecklist = ra.checklist,
            isChecklistLoading = ra.loading,
            checklistError = ra.error,
            guideSource = guide.source,
            guideTextContent = guide.text,
            guidePdfPage = guide.pdf,
            isGuideLoading = guide.loading,
            guideError = guide.error,
            hasTargetGuideAvailable = hasGuide,
            resolvedVideoSnapUri = media.videoUri,
            targetGameIsFavorite = isFavorite,
            targetGameHasNotes = hasNotes,
            notesTargetGameId = extra.notesTargetGameId,
            currentGameNotes = extra.currentGameNotes,
            searchQuery = tabs.query,
            searchResults = extra.searchResults,
            isSearchOverlayOpen = tabs.overlayOpen,
            companionDimMode = extra.dimMode,
            isCompanionSleeping = isSleeping,
            canManualSleepCompanion = canManualSleep,
            reduceMotion = media.reduceMotion
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CompanionUiState()
    )

    init {
        viewModelScope.launch {
            preferencesDataSource.preferencesFlow.collect { prefs ->
                _companionDimMode.value = prefs.companionGameDimMode
                _reduceMotion.value = prefs.reduceMotion
            }
        }
        viewModelScope.launch {
            consoleDao.observeAll().collect { list ->
                cachedConsoles = list.map { it.toModel() }
                recomputeSearch(coordinator.searchQuery.value)
            }
        }
        viewModelScope.launch {
            gameDao.observeAll().collect { list ->
                cachedGames = list.map { it.toModel() }
                _mediaStateVersion.update { it + 1 }
                syncNotesForCurrentTarget()
                recomputeSearch(coordinator.searchQuery.value)
            }
        }
        viewModelScope.launch {
            shortcutDao.observeAppShortcuts().collect { shortcuts ->
                cachedApps = systemBridge.loadInstalledApps(
                    recentLaunchMap = shortcuts.filter { it.lastLaunchedEpochMs != null }
                        .associate { it.packageName to (it.lastLaunchedEpochMs ?: 0L) },
                    pinnedPackages = shortcuts.filter { it.isPinnedToHome }.map { it.packageName }.toSet(),
                    playTimeMap = shortcuts.associate { it.packageName to it.playTimeMinutes },
                    preferredScreenMap = shortcuts.associate { it.packageName to it.preferredLaunchScreen }
                )
                recomputeSearch(coordinator.searchQuery.value)
            }
        }
        viewModelScope.launch {
            coordinator.searchQuery.collect { query ->
                recomputeSearch(query)
            }
        }
        viewModelScope.launch {
            coordinator.openSearchRequests.collect {
                val isDual = dualScreenEngine.state.value.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE
                if (isDual) {
                    coordinator.selectCompanionTab(CompanionTab.SEARCH)
                } else {
                    coordinator.openSearchOverlay()
                }
            }
        }
        viewModelScope.launch {
            combine(playSessionTracker.activeSession, coordinator.focusedPreview) { session, preview ->
                session to preview
            }.collect { (session, _) ->
                if (session == null || (_awakeOverrideSessionStartMs.value != null &&
                        _awakeOverrideSessionStartMs.value != session.startedAtEpochMs)
                ) {
                    _awakeOverrideSessionStartMs.value = null
                }
                syncNotesForCurrentTarget()
            }
        }
        viewModelScope.launch {
            combine(
                playSessionTracker.activeSession,
                coordinator.focusedPreview,
                coordinator.companionTab,
                _reduceMotion,
                combine(_companionDimMode, _awakeOverrideSessionStartMs) { dim, awake -> dim to awake }
            ) { session, preview, tab, reduceMotion, dimPair ->
                val isSleeping = CompanionDimPolicy.shouldSleepCompanion(
                    hasActiveSession = session != null,
                    isAndroidAppSession = session?.appPackageName != null,
                    consoleId = session?.consoleId,
                    dimMode = dimPair.first,
                    awakeOverrideForSession = session != null && dimPair.second == session.startedAtEpochMs,
                    hasExternalAppOnCompanion = dualScreenEngine.state.value.externalAppOnSecondaryPackage != null ||
                        session?.launchedOnBottomScreen == true
                )
                MediaDiscoveryKey(
                    targetGameId = resolveTargetGameId(),
                    targetConsoleId = resolveTargetGameMeta()?.consoleId,
                    targetTitle = resolveTargetGameMeta()?.title,
                    videoOverrideUri = cachedGames.firstOrNull { it.id == resolveTargetGameId() }?.videoUriOverride
                        ?: preview?.videoUri,
                    guideOverrideUri = cachedGames.firstOrNull { it.id == resolveTargetGameId() }?.guideUriOverride
                        ?: preview?.guideUri,
                    activeTab = tab,
                    isSleeping = isSleeping,
                    reduceMotion = reduceMotion
                )
            }.collect { key ->
                scheduleMediaDiscovery(key)
            }
        }
        viewModelScope.launch {
            while (true) {
                val session = playSessionTracker.activeSession.value
                if (session != null) {
                    val elapsedSec = ((System.currentTimeMillis() - session.startedAtEpochMs) / 1000L).coerceAtLeast(0L)
                    val hrs = elapsedSec / 3600L
                    val mins = (elapsedSec % 3600L) / 60L
                    val secs = elapsedSec % 60L
                    _sessionElapsedLabel.value = if (hrs > 0L) {
                        "%d:%02d:%02d".format(hrs, mins, secs)
                    } else {
                        "%02d:%02d".format(mins, secs)
                    }
                } else {
                    _sessionElapsedLabel.value = ""
                }
                delay(1000L)
            }
        }
    }

    private fun scheduleMediaDiscovery(key: MediaDiscoveryKey) {
        mediaDiscoveryJob?.cancel()
        if (key.targetGameId != lastMediaTargetGameId) {
            lastMediaTargetGameId = key.targetGameId
            _resolvedVideoSnapUri.value = null
            _hasTargetGuideAvailable.value = !key.guideOverrideUri.isNullOrBlank()
        }
        if (key.targetGameId == null || key.targetConsoleId.isNullOrBlank() || key.targetTitle.isNullOrBlank()) {
            _resolvedVideoSnapUri.value = null
            _hasTargetGuideAvailable.value = false
            return
        }
        if (key.isSleeping || key.reduceMotion || key.activeTab != CompanionTab.INSPECTOR) {
            _resolvedVideoSnapUri.value = null
        }

        mediaDiscoveryJob = viewModelScope.launch {
            delay(CompanionDeskResolver.VIDEO_SNAP_DWELL_MS)
            val romRoot = appStorageManager.resolveEffectiveRomFolderUri(
                preferencesDataSource.preferencesFlow.first().romRootFolderUri
            )
            val hasGuide = !key.guideOverrideUri.isNullOrBlank() ||
                guideDocumentLoader.discoverGuide(
                    romRootUri = romRoot,
                    consoleId = key.targetConsoleId,
                    gameTitle = key.targetTitle,
                    overrideUri = key.guideOverrideUri
                ) != null
            _hasTargetGuideAvailable.value = hasGuide

            if (!key.reduceMotion && !key.isSleeping && key.activeTab == CompanionTab.INSPECTOR) {
                val clip = videoSnapResolver?.resolveVideoUri(
                    romRootUri = romRoot,
                    consoleId = key.targetConsoleId,
                    gameTitle = key.targetTitle,
                    overrideUri = key.videoOverrideUri
                )
                _resolvedVideoSnapUri.value = clip
            }
        }
    }

    fun selectHub(hub: LauncherHub) = coordinator.selectHub(hub)
    fun toggleQuickPanel() = coordinator.toggleQuickPanel()
    fun launchFocused() = coordinator.requestLaunchFocused()
    fun wakeCompanionScreen() {
        _awakeOverrideSessionStartMs.value = playSessionTracker.activeSession.value?.startedAtEpochMs
    }
    fun sleepCompanionScreen() {
        _awakeOverrideSessionStartMs.value = null
    }
    fun returnLauncherHome() {
        systemBridge.bringLauncherHome()
    }
    fun openFocusedGameMenu() {
        val gameId = resolveTargetGameId() ?: return
        coordinator.requestOpenGameMenu(gameId)
    }
    fun requestSurpriseMe() = coordinator.requestSurpriseMe()

    fun toggleFocusedFavorite() {
        val gameId = resolveTargetGameId() ?: return
        val game = cachedGames.firstOrNull { it.id == gameId } ?: return
        val nextFav = !game.isFavorite
        haptics?.confirm()
        viewModelScope.launch {
            gameDao.setFavorite(game.id, nextFav)
            coordinator.postMessage(
                if (nextFav) "Added ${game.displayTitle} to favorites."
                else "Removed ${game.displayTitle} from favorites."
            )
        }
    }

    fun stepFocusedSetting(forward: Boolean) {
        haptics?.tick()
        coordinator.requestStepFocusedSetting(forward)
    }

    fun selectTab(tab: CompanionTab) {
        if (tab != coordinator.companionTab.value) {
            haptics?.tick()
        }
        coordinator.selectCompanionTab(tab)
        when (tab) {
            CompanionTab.TROPHIES -> {
                if (retroAchievementsClient.activeChecklist.value == null &&
                    !retroAchievementsClient.isChecklistLoading.value
                ) {
                    refreshChecklist()
                }
            }
            CompanionTab.GUIDES -> loadGuideForCurrentTarget()
            CompanionTab.NOTES -> syncNotesForCurrentTarget()
            else -> Unit
        }
    }

    fun refreshChecklist() {
        val target = resolveTargetGameMeta() ?: return
        viewModelScope.launch {
            retroAchievementsClient.fetchChecklistForGame(
                consoleId = target.consoleId,
                gameTitle = target.title,
                raGameIdOverride = target.raGameIdOverride,
                romUri = target.romUri,
                cachedRomMd5Hash = target.romMd5Hash,
                onRomHashComputed = { hash -> gameDao.setRomMd5Hash(target.gameId, hash) }
            )
        }
    }

    fun loadGuideForCurrentTarget() {
        val target = resolveTargetGameMeta()
        if (target == null) {
            _guideSource.value = null
            _guideTextContent.value = null
            _guidePdfPage.value = null
            _guideError.value = "Focus or launch a game to view its manual or walkthrough."
            return
        }
        viewModelScope.launch {
            _isGuideLoading.value = true
            _guideError.value = null
            val romRoot = appStorageManager.resolveEffectiveRomFolderUri(
                preferencesDataSource.preferencesFlow.first().romRootFolderUri
            )
            val source = guideDocumentLoader.discoverGuide(
                romRootUri = romRoot,
                consoleId = target.consoleId,
                gameTitle = target.title,
                overrideUri = target.guideUriOverride
            )
            _guideSource.value = source
            _hasTargetGuideAvailable.value = source != null
            if (source == null) {
                _guideTextContent.value = null
                _guidePdfPage.value = null
                _guideError.value = "No manual found yet. Drop a PDF/TXT/MD in downloaded_media/<system>/manuals/, or attach one from the game's X menu."
                _isGuideLoading.value = false
                return@launch
            }
            if (source.isPdf) {
                _guideTextContent.value = null
                val startPage = gameDao.getById(target.gameId)?.guideBookmarkPage ?: 0
                guideDocumentLoader.renderPdfPage(source.uri, startPage)
                    .onSuccess { _guidePdfPage.value = it }
                    .onFailure { _guideError.value = it.message ?: "Failed to render PDF." }
            } else {
                _guidePdfPage.value = null
                guideDocumentLoader.loadTextContent(source.uri)
                    .onSuccess { _guideTextContent.value = it }
                    .onFailure { _guideError.value = it.message ?: "Failed to read guide." }
            }
            _isGuideLoading.value = false
        }
    }

    fun nextGuidePage() = turnPdfPage(delta = 1)
    fun prevGuidePage() = turnPdfPage(delta = -1)
    fun jumpGuidePages(delta: Int) = turnPdfPage(delta = delta)

    private fun turnPdfPage(delta: Int) {
        val source = _guideSource.value ?: return
        if (!source.isPdf) return
        val current = _guidePdfPage.value ?: return
        val nextPage = (current.pageIndex + delta).coerceIn(0, (current.pageCount - 1).coerceAtLeast(0))
        if (nextPage == current.pageIndex) return
        val gameId = resolveTargetGameId()
        viewModelScope.launch {
            _isGuideLoading.value = true
            guideDocumentLoader.renderPdfPage(source.uri, nextPage)
                .onSuccess {
                    _guidePdfPage.value = it
                    if (gameId != null) gameDao.setGuideBookmark(gameId, it.pageIndex)
                }
                .onFailure { _guideError.value = it.message ?: "Could not load page." }
            _isGuideLoading.value = false
        }
    }

    fun saveNotes(notes: String) {
        val gameId = _notesTargetGameId.value ?: return
        _currentGameNotes.value = notes
        viewModelScope.launch {
            gameDao.setNotes(gameId, notes)
            coordinator.postMessage("Notes saved.")
        }
    }

    fun updateSearchQuery(query: String) {
        coordinator.updateSearchQuery(query)
    }

    fun closeSearchOverlay() = coordinator.closeSearchOverlay()

    fun activateSearchResult(item: SearchResultItem) {
        coordinator.activateSearchResult(item)
    }

    fun openWifiPanel() {
        systemBridge.openWifiPanel()
    }
    fun openBluetoothSettings() {
        systemBridge.openBluetoothSettings()
    }
    fun openSystemSettings() {
        systemBridge.openSystemSettings()
    }
    fun setVolume(fraction: Float) = systemBridge.setMediaVolumeFraction(fraction)
    fun setBrightness(fraction: Float) = systemBridge.setBrightnessFraction(fraction)

    private fun recomputeSearch(query: String) {
        val results = LibraryQueryEngine.searchAll(
            query = query,
            consoles = cachedConsoles,
            games = cachedGames,
            apps = cachedApps
        )
        _searchResults.value = results
        coordinator.updateVisibleSearchResults(results)
    }

    private fun syncNotesForCurrentTarget() {
        val gameId = resolveTargetGameId()
        _notesTargetGameId.value = gameId
        val game = gameId?.let { id -> cachedGames.firstOrNull { it.id == id } }
        _currentGameNotes.value = game?.notes.orEmpty()
    }

    private fun resolveTargetGameId(): String? {
        val session = playSessionTracker.activeSession.value
        if (session != null && session.appPackageName == null) return session.gameId
        return coordinator.focusedPreview.value?.gameId
    }

    private fun resolveTargetGameMeta(): TargetGameMeta? {
        val session = playSessionTracker.activeSession.value
        if (session != null && session.appPackageName == null && !session.consoleId.isNullOrBlank()) {
            val dbGame = cachedGames.firstOrNull { it.id == session.gameId }
            return TargetGameMeta(
                gameId = session.gameId,
                consoleId = session.consoleId,
                title = session.gameTitle,
                raGameIdOverride = dbGame?.raGameIdOverride ?: session.raGameId,
                guideUriOverride = dbGame?.guideUriOverride ?: session.guideUri,
                romUri = dbGame?.romUri,
                romMd5Hash = dbGame?.romMd5Hash
            )
        }
        val preview = coordinator.focusedPreview.value ?: return null
        val gameId = preview.gameId ?: return null
        val consoleId = preview.consoleId ?: return null
        val dbGame = cachedGames.firstOrNull { it.id == gameId }
        return TargetGameMeta(
            gameId = gameId,
            consoleId = consoleId,
            title = dbGame?.displayTitle ?: preview.title,
            raGameIdOverride = dbGame?.raGameIdOverride ?: preview.raGameId,
            guideUriOverride = dbGame?.guideUriOverride ?: preview.guideUri,
            romUri = dbGame?.romUri,
            romMd5Hash = dbGame?.romMd5Hash
        )
    }

    private data class TargetGameMeta(
        val gameId: String,
        val consoleId: String,
        val title: String,
        val raGameIdOverride: String?,
        val guideUriOverride: String?,
        val romUri: String?,
        val romMd5Hash: String?
    )

    private data class MediaDiscoveryKey(
        val targetGameId: String?,
        val targetConsoleId: String?,
        val targetTitle: String?,
        val videoOverrideUri: String?,
        val guideOverrideUri: String?,
        val activeTab: CompanionTab,
        val isSleeping: Boolean,
        val reduceMotion: Boolean
    )

    private data class CoreSnapshot(
        val hub: LauncherHub,
        val preview: FocusedItemPreview?,
        val system: SystemStatusSnapshot,
        val display: DisplayEnvironmentState,
        val quickPanelOpen: Boolean
    )

    private data class TabSnapshot(
        val tab: CompanionTab,
        val session: ActivePlaySession?,
        val elapsed: String,
        val query: String,
        val overlayOpen: Boolean
    )

    private data class RaSnapshot(
        val feed: RetroAchievementsProfileFeed?,
        val checklist: RaGameChecklist?,
        val loading: Boolean,
        val error: String?
    )

    private data class GuideSnapshot(
        val source: GuideSource?,
        val text: String?,
        val pdf: RenderedPdfPage?,
        val loading: Boolean,
        val error: String?
    )

    private data class NotesSearchAndDimSnapshot(
        val notesTargetGameId: String?,
        val currentGameNotes: String,
        val searchResults: List<SearchResultItem>,
        val dimMode: CompanionGameDimMode,
        val awakeOverrideSessionStartMs: Long?
    )

    private data class MediaSnapshot(
        val videoUri: String?,
        val hasGuide: Boolean,
        val reduceMotion: Boolean
    )

    private data class BaseSnapshot(
        val core: CoreSnapshot,
        val tabs: TabSnapshot,
        val ra: RaSnapshot,
        val guide: GuideSnapshot,
        val extra: NotesSearchAndDimSnapshot
    )
}
