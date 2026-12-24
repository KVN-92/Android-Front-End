package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.display.DisplayEnvironmentState
import com.kvn92.androidfrontend.core.display.DualScreenEngine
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
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.CompanionTab
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.RaGameChecklist
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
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
    val notesTargetGameId: String? = null,
    val currentGameNotes: String = "",
    val searchQuery: String = "",
    val searchResults: List<SearchResultItem> = emptyList(),
    val isSearchOverlayOpen: Boolean = false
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
    private val shortcutDao: ShortcutDao
) : ViewModel() {

    private val _sessionElapsedLabel = MutableStateFlow("")
    private val _guideSource = MutableStateFlow<GuideSource?>(null)
    private val _guideTextContent = MutableStateFlow<String?>(null)
    private val _guidePdfPage = MutableStateFlow<RenderedPdfPage?>(null)
    private val _isGuideLoading = MutableStateFlow(false)
    private val _guideError = MutableStateFlow<String?>(null)
    private val _notesTargetGameId = MutableStateFlow<String?>(null)
    private val _currentGameNotes = MutableStateFlow("")

    private var cachedConsoles: List<ConsoleInfo> = emptyList()
    private var cachedGames: List<GameItem> = emptyList()
    private var cachedApps: List<InstalledAppInfo> = emptyList()
    private val _searchResults = MutableStateFlow<List<SearchResultItem>>(emptyList())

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

    val uiState: StateFlow<CompanionUiState> = combine(
        coreState,
        sessionAndTabsState,
        raState,
        guideState,
        combine(_notesTargetGameId, _currentGameNotes, _searchResults) { id, notes, results -> Triple(id, notes, results) }
    ) { core, tabs, ra, guide, notesAndSearch ->
        CompanionUiState(
            activeHub = core.hub,
            activeTab = tabs.tab,
            focusedPreview = core.preview,
            systemStatus = core.system,
            displayState = core.display,
            isQuickPanelOpen = core.quickPanelOpen,
            raProfileFeed = ra.feed,
            activeSession = tabs.session,
            activeSessionElapsedLabel = tabs.elapsed,
            activeChecklist = ra.checklist,
            isChecklistLoading = ra.loading,
            checklistError = ra.error,
            guideSource = guide.source,
            guideTextContent = guide.text,
            guidePdfPage = guide.pdf,
            isGuideLoading = guide.loading,
            guideError = guide.error,
            notesTargetGameId = notesAndSearch.first,
            currentGameNotes = notesAndSearch.second,
            searchQuery = tabs.query,
            searchResults = notesAndSearch.third,
            isSearchOverlayOpen = tabs.overlayOpen
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CompanionUiState()
    )

    init {
        viewModelScope.launch {
            consoleDao.observeAll().collect { list ->
                cachedConsoles = list.map { it.toModel() }
                recomputeSearch(coordinator.searchQuery.value)
            }
        }
        viewModelScope.launch {
            gameDao.observeAll().collect { list ->
                cachedGames = list.map { it.toModel() }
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
                    playTimeMap = shortcuts.associate { it.packageName to it.playTimeMinutes }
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
            }.collect {
                syncNotesForCurrentTarget()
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

    fun selectHub(hub: LauncherHub) = coordinator.selectHub(hub)
    fun toggleQuickPanel() = coordinator.toggleQuickPanel()
    fun launchFocused() = coordinator.requestLaunchFocused()
    fun returnLauncherHome() {
        systemBridge.bringLauncherHome()
    }
    fun openFocusedGameMenu() {
        val gameId = resolveTargetGameId() ?: return
        coordinator.requestOpenGameMenu(gameId)
    }

    fun selectTab(tab: CompanionTab) {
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
                raGameIdOverride = target.raGameIdOverride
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
        _searchResults.value = LibraryQueryEngine.searchAll(
            query = query,
            consoles = cachedConsoles,
            games = cachedGames,
            apps = cachedApps
        )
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
                guideUriOverride = dbGame?.guideUriOverride ?: session.guideUri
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
            guideUriOverride = dbGame?.guideUriOverride ?: preview.guideUri
        )
    }

    private data class TargetGameMeta(
        val gameId: String,
        val consoleId: String,
        val title: String,
        val raGameIdOverride: String?,
        val guideUriOverride: String?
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
}
