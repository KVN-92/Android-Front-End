package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.CompanionDeskResolver
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.RaGameChecklist
import com.kvn92.androidfrontend.data.model.RecentRaGame
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
import com.kvn92.androidfrontend.data.model.TrophyRoomMatcher
import com.kvn92.androidfrontend.data.model.TrophyRoomTab
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.kvn92.androidfrontend.data.model.RaRefreshCooldownPolicy

data class RetroAchievementsUiState(
    val isConfigured: Boolean = false,
    val username: String = "",
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val profileFeed: RetroAchievementsProfileFeed? = null,
    val selectedTab: TrophyRoomTab = TrophyRoomTab.RECENT,
    val displayedGames: List<RecentRaGame> = emptyList(),
    val tabCounts: Map<TrophyRoomTab, Int> = emptyMap(),
    val focusedIndex: Int = 0,
    val selectedGame: RecentRaGame? = null,
    val activeChecklist: RaGameChecklist? = null,
    val isChecklistLoading: Boolean = false,
    val checklistError: String? = null,
    val checklistFilter: CompanionTrophyFilter = CompanionTrophyFilter.NEXT_UP,
    val checklistFocusedIndex: Int = 0,
    val previewChecklistGame: RecentRaGame? = null,
    val previewChecklist: RaGameChecklist? = null,
    val isPreviewChecklistLoading: Boolean = false,
    val pinnedIdsByGame: Map<String, Set<String>> = emptyMap(),
    val localPlayableRaGameIds: Set<String> = emptySet(),
    val guideAvailableRaGameIds: Set<String> = emptySet(),
    val gameArtByRaId: Map<String, String> = emptyMap(),
    val gameConsoleIdByRaId: Map<String, String> = emptyMap(),
    val loginFocusSlot: ServiceLoginFocusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD,
    val loginActivationPulse: Long = 0L,
    val loginActivatedSlot: ServiceLoginFocusSlot? = null
) {
    val pinnedIdsForSelectedGame: Set<String>
        get() = selectedGame?.let { pinnedIdsByGame[it.gameId] }.orEmpty()

    val effectiveDualScreenGame: RecentRaGame?
        get() = selectedGame ?: previewChecklistGame

    val effectiveDualScreenChecklist: RaGameChecklist?
        get() = if (selectedGame != null) activeChecklist else previewChecklist
}

class RetroAchievementsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val retroAchievementsClient: HttpRetroAchievementsClient,
    private val gameDao: GameDao? = null,
    private val onLaunchLocalGame: ((String) -> Unit)? = null,
    private val onOpenGuideForGame: ((String) -> Unit)? = null
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(RetroAchievementsUiState())
    val uiState: StateFlow<RetroAchievementsUiState> = _uiState.asStateFlow()

    private var matchedLocalGamesByRaId: Map<String, GameItem> = emptyMap()
    private var dualPreviewLoadJob: Job? = null
    private var lastChecklistRefreshMs: Long = 0L

    init {
        coordinator.registerHandler(LauncherHub.RETRO_ACHIEVEMENTS, this)

        val localGamesFlow = gameDao?.observeLocalOnly() ?: flowOf(emptyList())

        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                retroAchievementsClient.profileFeed,
                localGamesFlow
            ) { prefs, feed, gameEntities ->
                Triple(
                    prefs,
                    feed,
                    gameEntities.map { it.toModel() }.filter {
                        !it.isHidden && com.kvn92.androidfrontend.core.system.LibraryQueryEngine.isLocalGame(it)
                    }
                )
            }
                .flowOn(Dispatchers.Default)
                .collect { (prefs, feed, localGames) ->
                val configured = prefs.raUsername.isNotBlank() && prefs.raApiKey.isNotBlank()
                val allTracked = feed?.allTrackedGames.orEmpty()
                val matched = TrophyRoomMatcher.matchLocalGames(allTracked, localGames)
                matchedLocalGamesByRaId = matched

                val artMap = LinkedHashMap<String, String>()
                val consoleMap = LinkedHashMap<String, String>()
                val playableIds = LinkedHashSet<String>()
                val guideIds = LinkedHashSet<String>()

                for (raGame in allTracked) {
                    val local = matched[raGame.gameId]
                    val artUrl = local?.boxArtUrl?.takeIf { it.isNotBlank() }
                        ?: local?.heroArtUrl?.takeIf { it.isNotBlank() }
                    if (artUrl != null) {
                        artMap[raGame.gameId] = artUrl
                    }
                    val resolvedConsole = local?.consoleId?.takeIf { it.isNotBlank() }
                        ?: TrophyRoomMatcher.resolveConsoleIdForRaName(raGame.consoleName)
                    if (resolvedConsole != null) {
                        consoleMap[raGame.gameId] = resolvedConsole
                    }
                    if (local != null && !local.isStorageOffline && !local.romUri.isNullOrBlank()) {
                        playableIds.add(raGame.gameId)
                    }
                    if (local != null && !local.guideUriOverride.isNullOrBlank()) {
                        guideIds.add(raGame.gameId)
                    }
                }

                val pinnedMap = prefs.pinnedAchievementsByGame()
                val counts = TrophyRoomTab.entries.associateWith { tab ->
                    if (tab == TrophyRoomTab.RECENT_UNLOCKS) {
                        feed?.recentAchievements?.size ?: 0
                    } else {
                        CompanionDeskResolver.filterTrophyRoomGames(feed, tab).size
                    }
                }

                _uiState.update { current ->
                    val displayed = CompanionDeskResolver.filterTrophyRoomGames(feed, current.selectedTab)
                    val activeSize = if (current.selectedTab == TrophyRoomTab.RECENT_UNLOCKS) {
                        feed?.recentAchievements?.size ?: 0
                    } else {
                        displayed.size
                    }
                    val maxIdx = (activeSize - 1).coerceAtLeast(0)
                    current.copy(
                        isConfigured = configured,
                        username = prefs.raUsername,
                        profileFeed = feed,
                        displayedGames = displayed,
                        tabCounts = counts,
                        focusedIndex = current.focusedIndex.coerceIn(0, maxIdx),
                        pinnedIdsByGame = pinnedMap,
                        localPlayableRaGameIds = playableIds,
                        guideAvailableRaGameIds = guideIds,
                        gameArtByRaId = artMap,
                        gameConsoleIdByRaId = consoleMap
                    )
                }
                if (coordinator.activeHub.value == LauncherHub.RETRO_ACHIEVEMENTS) {
                    publishCurrentFocus()
                }
            }
        }

        viewModelScope.launch {
            combine(
                retroAchievementsClient.activeChecklist,
                retroAchievementsClient.isChecklistLoading,
                retroAchievementsClient.checklistError
            ) { checklist, loading, error ->
                Triple(checklist, loading, error)
            }.collect { (checklist, loading, error) ->
                _uiState.update { current ->
                    if (current.selectedGame == null) {
                        current
                    } else {
                        val relevantChecklist = checklist?.takeIf {
                            it.gameId == current.selectedGame.gameId
                        }
                        val pinnedIds = current.pinnedIdsByGame[current.selectedGame.gameId].orEmpty()
                        val filteredSize = relevantChecklist?.let {
                            CompanionDeskResolver.filterAchievements(
                                items = it.achievements,
                                filter = current.checklistFilter,
                                pinnedIds = pinnedIds
                            ).size
                        } ?: 0
                        current.copy(
                            activeChecklist = relevantChecklist ?: current.activeChecklist,
                            isChecklistLoading = loading,
                            checklistError = error,
                            checklistFocusedIndex = if (filteredSize > 0) {
                                current.checklistFocusedIndex.coerceIn(0, filteredSize - 1)
                            } else {
                                0
                            }
                        )
                    }
                }
                if (coordinator.activeHub.value == LauncherHub.RETRO_ACHIEVEMENTS) {
                    publishCurrentFocus()
                }
            }
        }
    }

    override fun onHubActivated() {
        val state = _uiState.value
        if (state.isConfigured && state.profileFeed == null && !state.isRefreshing) {
            refreshProfile()
        }
        publishCurrentFocus()
    }

    override fun onBack(): Boolean {
        if (_uiState.value.selectedGame != null) {
            closeGameChecklist()
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        if (!state.isConfigured) {
            val step = ServiceLoginNavigator.step(state.loginFocusSlot, command)
            when {
                step.activatedSlot != null -> {
                    haptics.confirm()
                    _uiState.update {
                        it.copy(
                            loginFocusSlot = step.nextSlot,
                            loginActivatedSlot = step.activatedSlot,
                            loginActivationPulse = it.loginActivationPulse + 1L
                        )
                    }
                }
                step.hitBoundary -> haptics.boundaryThud()
                step.nextSlot != state.loginFocusSlot -> {
                    haptics.tick()
                    _uiState.update { it.copy(loginFocusSlot = step.nextSlot) }
                }
            }
            return
        }
        if (state.selectedGame != null) {
            handleChecklistCommand(command, state)
            return
        }

        if (state.selectedTab == TrophyRoomTab.RECENT_UNLOCKS) {
            val unlocks = state.profileFeed?.recentAchievements.orEmpty()
            val idx = state.focusedIndex
            when (command) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    if (unlocks.isEmpty() || idx <= 0) haptics.boundaryThud() else moveTrophyFocus(idx - 1)
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    if (unlocks.isEmpty() || idx >= unlocks.lastIndex) haptics.boundaryThud() else moveTrophyFocus(idx + 1)
                }
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.RIGHT_STICK_LEFT,
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.RIGHT_STICK_RIGHT -> haptics.boundaryThud()
                ControllerCommand.CONFIRM -> openRecentUnlockAt(idx)
                else -> Unit
            }
            return
        }

        val count = state.displayedGames.size
        val idx = state.focusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> {
                if (count == 0 || idx <= 0) {
                    haptics.boundaryThud()
                } else {
                    moveTrophyFocus(idx - 1)
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                if (count == 0 || idx >= count - 1) {
                    haptics.boundaryThud()
                } else {
                    moveTrophyFocus(idx + 1)
                }
            }
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val target = idx - TROPHY_COLUMNS
                if (count == 0 || target < 0) {
                    haptics.boundaryThud()
                } else {
                    moveTrophyFocus(target)
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (count == 0) {
                    haptics.boundaryThud()
                } else {
                    val target = idx + TROPHY_COLUMNS
                    if (target < count) {
                        moveTrophyFocus(target)
                    } else if (idx < count - 1 && (idx / TROPHY_COLUMNS) < ((count - 1) / TROPHY_COLUMNS)) {
                        moveTrophyFocus(count - 1)
                    } else {
                        haptics.boundaryThud()
                    }
                }
            }
            ControllerCommand.CONFIRM -> {
                val selected = state.displayedGames.getOrNull(idx)
                when {
                    selected != null -> openGameChecklist(selected)
                    state.isConfigured -> refreshProfile()
                    else -> openSettings()
                }
            }
            else -> Unit
        }
    }

    private fun handleChecklistCommand(command: ControllerCommand, state: RetroAchievementsUiState) {
        val items = filteredChecklistItems(state)
        val idx = state.checklistFocusedIndex
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (items.isEmpty() || idx <= 0) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(checklistFocusedIndex = idx - 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (items.isEmpty() || idx >= items.lastIndex) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(checklistFocusedIndex = idx + 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> cycleChecklistFilter(forward = false)
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> cycleChecklistFilter(forward = true)
            ControllerCommand.CONFIRM -> {
                val selectedGame = state.selectedGame
                val ach = items.getOrNull(idx)
                if (selectedGame != null && ach != null) {
                    togglePinAchievement(selectedGame.gameId, ach.id)
                } else {
                    refreshActiveChecklist()
                }
            }
            else -> Unit
        }
    }

    override fun onShortcutSlotAction(action: com.kvn92.androidfrontend.data.model.ShortcutSlotAction): Boolean {
        if (action != com.kvn92.androidfrontend.data.model.ShortcutSlotAction.SMART_CONTEXT) {
            return false
        }
        val state = _uiState.value
        if (!state.isConfigured) return false
        if (state.selectedGame != null) {
            refreshActiveChecklist()
        } else {
            refreshProfile()
        }
        return true
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (!state.isConfigured) {
            when (command) {
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }
        if (state.selectedGame != null) {
            when (command) {
                ControllerCommand.PREV_HUB -> cycleChecklistFilter(forward = false)
                ControllerCommand.NEXT_HUB -> cycleChecklistFilter(forward = true)
                ControllerCommand.ACTION_X,
                ControllerCommand.HOLD_ACTION_X -> launchMatchedLocalGame(state.selectedGame.gameId)
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                else -> Unit
            }
            return
        }

        when (command) {
            ControllerCommand.PREV_HUB -> cycleTab(forward = false)
            ControllerCommand.NEXT_HUB -> cycleTab(forward = true)
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> {
                val game = state.displayedGames.getOrNull(state.focusedIndex)
                if (game != null) launchMatchedLocalGame(game.gameId) else haptics.boundaryThud()
            }
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            else -> Unit
        }
    }

    private fun moveTrophyFocus(target: Int) {
        _uiState.update { it.copy(focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
    }

    fun selectTab(tab: TrophyRoomTab) {
        if (_uiState.value.selectedTab == tab) return
        haptics.tick()
        _uiState.update { current ->
            val displayed = CompanionDeskResolver.filterTrophyRoomGames(current.profileFeed, tab)
            current.copy(
                selectedTab = tab,
                displayedGames = displayed,
                focusedIndex = 0
            )
        }
        publishCurrentFocus()
    }

    private fun cycleTab(forward: Boolean) {
        val tabs = TrophyRoomTab.entries
        val idx = tabs.indexOf(_uiState.value.selectedTab).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % tabs.size else (idx - 1 + tabs.size) % tabs.size
        selectTab(tabs[next])
    }

    fun openGameChecklistAt(index: Int) {
        val game = _uiState.value.displayedGames.getOrNull(index) ?: return
        _uiState.update { it.copy(focusedIndex = index) }
        openGameChecklist(game)
    }

    fun openRecentUnlockAt(index: Int) {
        val state = _uiState.value
        val feed = state.profileFeed ?: return
        val unlock = feed.recentAchievements.getOrNull(index) ?: return
        _uiState.update { it.copy(focusedIndex = index) }
        val matchedGame = feed.allTrackedGames.firstOrNull {
            it.title.equals(unlock.gameTitle, ignoreCase = true)
        }
        if (matchedGame != null) {
            openGameChecklist(matchedGame)
        } else {
            haptics.tick()
            publishCurrentFocus()
        }
    }

    fun openGameChecklist(game: RecentRaGame) {
        haptics.confirm()
        val existingMatches = _uiState.value.previewChecklist
            ?.takeIf { it.gameId == game.gameId }
            ?: retroAchievementsClient.activeChecklist.value
                ?.takeIf { it.gameId == game.gameId }
        _uiState.update {
            it.copy(
                selectedGame = game,
                activeChecklist = existingMatches,
                isChecklistLoading = existingMatches == null,
                checklistError = null,
                checklistFilter = CompanionTrophyFilter.NEXT_UP,
                checklistFocusedIndex = 0
            )
        }
        publishCurrentFocus()
        if (existingMatches == null) {
            loadChecklistFor(game)
        }
    }

    fun closeGameChecklist() {
        haptics.back()
        _uiState.update { current ->
            current.copy(
                selectedGame = null,
                activeChecklist = null,
                previewChecklistGame = current.selectedGame ?: current.previewChecklistGame,
                previewChecklist = current.activeChecklist ?: current.previewChecklist,
                isChecklistLoading = false,
                checklistError = null,
                checklistFilter = CompanionTrophyFilter.NEXT_UP,
                checklistFocusedIndex = 0
            )
        }
        publishCurrentFocus()
    }

    fun setChecklistFilter(filter: CompanionTrophyFilter) {
        val state = _uiState.value
        if (state.checklistFilter == filter) return
        haptics.tick()
        _uiState.update {
            it.copy(
                checklistFilter = filter,
                checklistFocusedIndex = 0
            )
        }
        publishCurrentFocus()
    }

    private fun cycleChecklistFilter(forward: Boolean) {
        val filters = CompanionTrophyFilter.TROPHY_ROOM_FILTERS
        val idx = filters.indexOf(_uiState.value.checklistFilter).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % filters.size else (idx - 1 + filters.size) % filters.size
        setChecklistFilter(filters[next])
    }

    fun togglePinAchievement(raGameId: String, achievementId: String) {
        haptics.confirm()
        viewModelScope.launch {
            val isNowPinned = preferencesDataSource.togglePinnedRaAchievement(raGameId, achievementId)
            coordinator.postMessage(
                if (isNowPinned) "Pinned achievement target." else "Unpinned achievement."
            )
        }
    }

    fun launchMatchedLocalGame(raGameId: String) {
        val local = matchedLocalGamesByRaId[raGameId]
        if (local == null || local.isStorageOffline || local.romUri.isNullOrBlank()) {
            haptics.boundaryThud()
            coordinator.postMessage("No matching local ROM found in your Library for this game.")
            return
        }
        haptics.confirm()
        onLaunchLocalGame?.invoke(local.id)
    }

    fun openGuideForRaGame(raGameId: String) {
        val local = matchedLocalGamesByRaId[raGameId]
        if (local == null || local.guideUriOverride.isNullOrBlank()) {
            haptics.boundaryThud()
            coordinator.postMessage("Attach an offline guide in Game Options to open it here.")
            return
        }
        haptics.confirm()
        onOpenGuideForGame?.invoke(local.id)
        val suffix = if (coordinator.isDualScreenActive()) " on Companion screen" else ""
        coordinator.postMessage("Opened offline guide for ${local.displayTitle}$suffix.")
    }

    fun refreshActiveChecklist() {
        val state = _uiState.value
        val game = state.selectedGame ?: state.previewChecklistGame ?: return
        if (state.isChecklistLoading || state.isPreviewChecklistLoading) return
        val now = System.currentTimeMillis()
        val cooldownSec = RaRefreshCooldownPolicy.remainingCooldownSeconds(lastChecklistRefreshMs, now)
        if (cooldownSec > 0) {
            coordinator.postMessage("Please wait ${cooldownSec}s before refreshing achievements.")
            return
        }
        lastChecklistRefreshMs = now
        haptics.confirm()
        if (state.selectedGame != null) {
            loadChecklistFor(game)
        } else {
            preloadChecklistForDualScreen(game, immediate = true)
        }
    }

    private fun preloadChecklistForDualScreen(game: RecentRaGame, immediate: Boolean = false) {
        if (!coordinator.isDualScreenActive() || !_uiState.value.isConfigured) return
        val existing = _uiState.value.previewChecklist?.takeIf { it.gameId == game.gameId }
            ?: retroAchievementsClient.activeChecklist.value?.takeIf { it.gameId == game.gameId }
        if (existing != null && !immediate) {
            _uiState.update {
                it.copy(
                    previewChecklistGame = game,
                    previewChecklist = existing,
                    isPreviewChecklistLoading = false
                )
            }
            return
        }
        dualPreviewLoadJob?.cancel()
        _uiState.update {
            it.copy(
                previewChecklistGame = game,
                previewChecklist = existing,
                isPreviewChecklistLoading = existing == null
            )
        }
        dualPreviewLoadJob = viewModelScope.launch {
            if (!immediate) {
                delay(220L)
            }
            val matched = matchedLocalGamesByRaId[game.gameId]
            val resolvedConsoleId = matched?.consoleId
                ?: TrophyRoomMatcher.resolveConsoleIdForRaName(game.consoleName)
                ?: ""
            retroAchievementsClient.fetchChecklistForGame(
                consoleId = resolvedConsoleId,
                gameTitle = game.title,
                raGameIdOverride = game.gameId
            ).onSuccess { checklist ->
                _uiState.update { current ->
                    if (current.previewChecklistGame?.gameId != game.gameId) current
                    else current.copy(
                        previewChecklist = checklist,
                        isPreviewChecklistLoading = false
                    )
                }
            }.onFailure {
                _uiState.update { current ->
                    if (current.previewChecklistGame?.gameId != game.gameId) current
                    else current.copy(isPreviewChecklistLoading = false)
                }
            }
        }
    }

    private fun loadChecklistFor(game: RecentRaGame) {
        val matched = matchedLocalGamesByRaId[game.gameId]
        val resolvedConsoleId = matched?.consoleId
            ?: TrophyRoomMatcher.resolveConsoleIdForRaName(game.consoleName)
            ?: ""
        _uiState.update { it.copy(isChecklistLoading = true, checklistError = null) }
        viewModelScope.launch {
            retroAchievementsClient.fetchChecklistForGame(
                consoleId = resolvedConsoleId,
                gameTitle = game.title,
                raGameIdOverride = game.gameId
            ).onSuccess { checklist ->
                _uiState.update { current ->
                    if (current.selectedGame?.gameId != game.gameId) {
                        current
                    } else {
                        current.copy(
                            activeChecklist = checklist,
                            isChecklistLoading = false,
                            checklistError = null
                        )
                    }
                }
                publishCurrentFocus()
            }.onFailure { err ->
                _uiState.update { current ->
                    if (current.selectedGame?.gameId != game.gameId) {
                        current
                    } else {
                        current.copy(
                            isChecklistLoading = false,
                            checklistError = err.message ?: "Could not load achievement checklist."
                        )
                    }
                }
            }
        }
    }

    fun refreshProfile() {
        val state = _uiState.value
        if (state.isRefreshing) return
        if (!state.isConfigured) {
            coordinator.postMessage("Connect your RetroAchievements account in Settings first.")
            openSettings()
            return
        }
        _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
        viewModelScope.launch {
            retroAchievementsClient.fetchUserSummary()
                .onSuccess {
                    _uiState.update { it.copy(isRefreshing = false, errorMessage = null) }
                    coordinator.postMessage("Refreshed RetroAchievements profile.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not load RetroAchievements profile."
                    _uiState.update { it.copy(isRefreshing = false, errorMessage = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun openSettings() {
        coordinator.selectHub(LauncherHub.SETTINGS)
    }

    fun setLoginFocusSlot(slot: ServiceLoginFocusSlot) {
        if (_uiState.value.loginFocusSlot != slot) {
            _uiState.update { it.copy(loginFocusSlot = slot) }
        }
    }

    private fun filteredChecklistItems(state: RetroAchievementsUiState) =
        state.activeChecklist?.let {
            CompanionDeskResolver.filterAchievements(
                items = it.achievements,
                filter = state.checklistFilter,
                pinnedIds = state.pinnedIdsForSelectedGame
            )
        }.orEmpty()

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val selectedGame = state.selectedGame
        if (selectedGame != null) {
            val filtered = filteredChecklistItems(state)
            val ach = filtered.getOrNull(state.checklistFocusedIndex)
            val artUrl = state.gameArtByRaId[selectedGame.gameId]
            val consoleId = state.gameConsoleIdByRaId[selectedGame.gameId]
            val matchedLocal = matchedLocalGamesByRaId[selectedGame.gameId]
            coordinator.publishFocusedPreview(
                if (ach != null) {
                    val statusTag = when {
                        ach.isHardcore -> "HARDCORE"
                        ach.isSoftcoreOnly -> "SOFTCORE"
                        else -> "LOCKED"
                    }
                    FocusedItemPreview(
                        hub = LauncherHub.RETRO_ACHIEVEMENTS,
                        title = ach.title,
                        subtitle = "${selectedGame.title} • ${ach.points} pts • $statusTag",
                        description = ach.description.ifBlank { "No achievement description provided." },
                        badgeText = ach.type.shortBadge ?: statusTag,
                        artUrl = artUrl,
                        gameId = matchedLocal?.id,
                        consoleId = consoleId,
                        raGameId = selectedGame.gameId,
                        guideUri = matchedLocal?.guideUriOverride,
                        hasGuide = !matchedLocal?.guideUriOverride.isNullOrBlank()
                    )
                } else {
                    FocusedItemPreview(
                        hub = LauncherHub.RETRO_ACHIEVEMENTS,
                        title = selectedGame.title,
                        subtitle = "${selectedGame.consoleName} • ${selectedGame.hardcoreUnlockedCount}/${selectedGame.totalCount} HC",
                        description = state.checklistError ?: "Press A to pin target • X to Play • B to return.",
                        badgeText = if (selectedGame.isHardcoreMastered) "MASTERED" else "NEXT UP",
                        artUrl = artUrl,
                        gameId = matchedLocal?.id,
                        consoleId = consoleId,
                        raGameId = selectedGame.gameId,
                        guideUri = matchedLocal?.guideUriOverride,
                        hasGuide = !matchedLocal?.guideUriOverride.isNullOrBlank()
                    )
                }
            )
            return
        }

        val feed = state.profileFeed
        if (state.selectedTab == TrophyRoomTab.RECENT_UNLOCKS) {
            val focusedUnlock = feed?.recentAchievements?.getOrNull(state.focusedIndex)
            if (focusedUnlock != null) {
                val matched = feed.allTrackedGames.firstOrNull {
                    it.title.equals(focusedUnlock.gameTitle, ignoreCase = true)
                }
                val local = matched?.let { matchedLocalGamesByRaId[it.gameId] }
                coordinator.publishFocusedPreview(
                    FocusedItemPreview(
                        hub = LauncherHub.RETRO_ACHIEVEMENTS,
                        title = focusedUnlock.title,
                        subtitle = "${focusedUnlock.gameTitle} • +${focusedUnlock.points} pts" +
                            if (focusedUnlock.isHardcore) " HC" else "",
                        description = if (matched != null) {
                            "Earned ${focusedUnlock.dateAwarded.ifBlank { "recently" }} • Press A to open game checklist."
                        } else {
                            "Earned ${focusedUnlock.dateAwarded.ifBlank { "recently" }}."
                        },
                        badgeText = if (focusedUnlock.isHardcore) "HARDCORE" else "UNLOCKED",
                        artUrl = matched?.let { state.gameArtByRaId[it.gameId] },
                        gameId = local?.id,
                        consoleId = matched?.let { state.gameConsoleIdByRaId[it.gameId] },
                        raGameId = matched?.gameId,
                        guideUri = local?.guideUriOverride,
                        hasGuide = !local?.guideUriOverride.isNullOrBlank()
                    )
                )
                return
            }
        }
        val focusedGame = state.displayedGames.getOrNull(state.focusedIndex)
        if (focusedGame != null && coordinator.isDualScreenActive() && state.selectedGame == null) {
            preloadChecklistForDualScreen(focusedGame)
        }
        coordinator.publishFocusedPreview(
            when {
                focusedGame != null -> {
                    val local = matchedLocalGamesByRaId[focusedGame.gameId]
                    val hcPct = (focusedGame.hardcorePercent * 100f).toInt()
                    FocusedItemPreview(
                        hub = LauncherHub.RETRO_ACHIEVEMENTS,
                        title = focusedGame.title,
                        subtitle = "${focusedGame.consoleName} • ${focusedGame.hardcoreUnlockedCount}/${focusedGame.totalCount} HC ($hcPct%)",
                        description = if (focusedGame.isHardcoreMastered) {
                            "Hardcore Mastered! Press A for checklist."
                        } else {
                            "${focusedGame.remainingForMastery} left for Mastery • A Checklist • X Play"
                        },
                        badgeText = if (focusedGame.isHardcoreMastered) "MASTERED" else "$hcPct% HC",
                        artUrl = state.gameArtByRaId[focusedGame.gameId],
                        gameId = local?.id,
                        consoleId = state.gameConsoleIdByRaId[focusedGame.gameId],
                        raGameId = focusedGame.gameId,
                        guideUri = local?.guideUriOverride,
                        hasGuide = !local?.guideUriOverride.isNullOrBlank()
                    )
                }
                feed != null -> FocusedItemPreview(
                    hub = LauncherHub.RETRO_ACHIEVEMENTS,
                    title = feed.username,
                    subtitle = "${feed.totalPoints} HC pts" + (feed.rank?.let { " • Rank #$it" } ?: ""),
                    description = feed.motto.ifBlank { "Press Y to refresh your RetroAchievements feed." },
                    badgeText = "RA"
                )
                else -> FocusedItemPreview(
                    hub = LauncherHub.RETRO_ACHIEVEMENTS,
                    title = "RetroAchievements",
                    subtitle = if (state.isConfigured) "Ready to sync" else "Not connected",
                    description = "Sign in via Settings to view Hardcore points, rank, and mastery targets.",
                    badgeText = "RA"
                )
            }
        )
    }

    companion object {
        const val TROPHY_COLUMNS = 2
    }
}
