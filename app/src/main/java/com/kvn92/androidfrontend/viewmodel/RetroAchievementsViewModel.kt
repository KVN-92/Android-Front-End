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
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RetroAchievementsUiState(
    val isConfigured: Boolean = false,
    val username: String = "",
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val profileFeed: RetroAchievementsProfileFeed? = null,
    val focusedIndex: Int = 0,
    val selectedGame: RecentRaGame? = null,
    val activeChecklist: RaGameChecklist? = null,
    val isChecklistLoading: Boolean = false,
    val checklistError: String? = null,
    val checklistFilter: CompanionTrophyFilter = CompanionTrophyFilter.ALL,
    val checklistFocusedIndex: Int = 0,
    val gameArtByRaId: Map<String, String> = emptyMap(),
    val gameConsoleIdByRaId: Map<String, String> = emptyMap(),
    val loginFocusSlot: ServiceLoginFocusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD,
    val loginActivationPulse: Long = 0L,
    val loginActivatedSlot: ServiceLoginFocusSlot? = null
)

class RetroAchievementsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val retroAchievementsClient: HttpRetroAchievementsClient,
    private val gameDao: GameDao? = null
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(RetroAchievementsUiState())
    val uiState: StateFlow<RetroAchievementsUiState> = _uiState.asStateFlow()

    private var matchedLocalGamesByRaId: Map<String, GameItem> = emptyMap()

    init {
        coordinator.registerHandler(LauncherHub.RETRO_ACHIEVEMENTS, this)

        val localGamesFlow = gameDao?.observeAll() ?: flowOf(emptyList())

        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                retroAchievementsClient.profileFeed,
                localGamesFlow
            ) { prefs, feed, gameEntities ->
                Triple(prefs, feed, gameEntities.map { it.toModel() }.filter { !it.isHidden })
            }.collect { (prefs, feed, localGames) ->
                val configured = prefs.raUsername.isNotBlank() && prefs.raApiKey.isNotBlank()
                val recentGames = feed?.recentGames.orEmpty()
                val matched = TrophyRoomMatcher.matchLocalGames(recentGames, localGames)
                matchedLocalGamesByRaId = matched

                val artMap = LinkedHashMap<String, String>()
                val consoleMap = LinkedHashMap<String, String>()
                for (recent in recentGames) {
                    val local = matched[recent.gameId]
                    val artUrl = local?.boxArtUrl?.takeIf { it.isNotBlank() }
                        ?: local?.heroArtUrl?.takeIf { it.isNotBlank() }
                    if (artUrl != null) {
                        artMap[recent.gameId] = artUrl
                    }
                    val resolvedConsole = local?.consoleId?.takeIf { it.isNotBlank() }
                        ?: TrophyRoomMatcher.resolveConsoleIdForRaName(recent.consoleName)
                    if (resolvedConsole != null) {
                        consoleMap[recent.gameId] = resolvedConsole
                    }
                }

                _uiState.update { current ->
                    val maxIdx = (recentGames.size - 1).coerceAtLeast(0)
                    current.copy(
                        isConfigured = configured,
                        username = prefs.raUsername,
                        profileFeed = feed,
                        focusedIndex = current.focusedIndex.coerceIn(0, maxIdx),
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
                        val filteredSize = relevantChecklist?.let {
                            CompanionDeskResolver.filterAchievements(it.achievements, current.checklistFilter).size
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

        val count = state.profileFeed?.recentGames?.size ?: 0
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
                val recent = state.profileFeed?.recentGames?.getOrNull(idx)
                when {
                    recent != null -> openGameChecklist(recent)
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
            ControllerCommand.CONFIRM -> refreshActiveChecklist()
            else -> Unit
        }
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
                ControllerCommand.ACTION_Y -> refreshActiveChecklist()
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                else -> Unit
            }
            return
        }

        when (command) {
            ControllerCommand.ACTION_Y -> refreshProfile()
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

    fun openGameChecklistAt(index: Int) {
        val recent = _uiState.value.profileFeed?.recentGames?.getOrNull(index) ?: return
        _uiState.update { it.copy(focusedIndex = index) }
        openGameChecklist(recent)
    }

    fun openGameChecklist(game: RecentRaGame) {
        haptics.confirm()
        val existingMatches = retroAchievementsClient.activeChecklist.value
            ?.takeIf { it.gameId == game.gameId }
        _uiState.update {
            it.copy(
                selectedGame = game,
                activeChecklist = existingMatches,
                isChecklistLoading = existingMatches == null,
                checklistError = null,
                checklistFilter = CompanionTrophyFilter.ALL,
                checklistFocusedIndex = 0
            )
        }
        publishCurrentFocus()
        loadChecklistFor(game)
    }

    fun closeGameChecklist() {
        haptics.back()
        _uiState.update {
            it.copy(
                selectedGame = null,
                activeChecklist = null,
                isChecklistLoading = false,
                checklistError = null,
                checklistFilter = CompanionTrophyFilter.ALL,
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
        val filters = CompanionTrophyFilter.entries
        val idx = filters.indexOf(_uiState.value.checklistFilter).coerceAtLeast(0)
        val next = if (forward) (idx + 1) % filters.size else (idx - 1 + filters.size) % filters.size
        setChecklistFilter(filters[next])
    }

    fun refreshActiveChecklist() {
        val game = _uiState.value.selectedGame ?: return
        if (_uiState.value.isChecklistLoading) return
        haptics.confirm()
        loadChecklistFor(game)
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
            CompanionDeskResolver.filterAchievements(it.achievements, state.checklistFilter)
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
                    FocusedItemPreview(
                        hub = LauncherHub.RETRO_ACHIEVEMENTS,
                        title = ach.title,
                        subtitle = "${selectedGame.title} • ${ach.points} pts" +
                            if (ach.isUnlocked) (if (ach.isHardcore) " • HARDCORE" else " • UNLOCKED") else " • LOCKED",
                        description = ach.description.ifBlank { "No achievement description provided." },
                        badgeText = if (ach.isUnlocked) "UNLOCKED" else "LOCKED",
                        artUrl = artUrl,
                        gameId = matchedLocal?.id,
                        consoleId = consoleId
                    )
                } else {
                    FocusedItemPreview(
                        hub = LauncherHub.RETRO_ACHIEVEMENTS,
                        title = selectedGame.title,
                        subtitle = "${selectedGame.consoleName} • ${selectedGame.unlockedCount}/${selectedGame.totalCount} unlocked",
                        description = state.checklistError ?: "Press B to return to Trophy Room • Y to refresh checklist.",
                        badgeText = "CHECKLIST",
                        artUrl = artUrl,
                        gameId = matchedLocal?.id,
                        consoleId = consoleId
                    )
                }
            )
            return
        }

        val feed = state.profileFeed
        val recentGame = feed?.recentGames?.getOrNull(state.focusedIndex)
        coordinator.publishFocusedPreview(
            when {
                recentGame != null -> {
                    val local = matchedLocalGamesByRaId[recentGame.gameId]
                    FocusedItemPreview(
                        hub = LauncherHub.RETRO_ACHIEVEMENTS,
                        title = recentGame.title,
                        subtitle = "${recentGame.consoleName} • ${recentGame.unlockedCount}/${recentGame.totalCount} unlocked",
                        description = "Press A to open full achievement checklist • Y to refresh profile.",
                        badgeText = if (recentGame.totalCount > 0 && recentGame.unlockedCount >= recentGame.totalCount) {
                            "MASTERED"
                        } else {
                            "TROPHY"
                        },
                        artUrl = state.gameArtByRaId[recentGame.gameId],
                        gameId = local?.id,
                        consoleId = state.gameConsoleIdByRaId[recentGame.gameId]
                    )
                }
                feed != null -> FocusedItemPreview(
                    hub = LauncherHub.RETRO_ACHIEVEMENTS,
                    title = feed.username,
                    subtitle = "${feed.totalPoints} pts" + (feed.rank?.let { " • Rank #$it" } ?: ""),
                    description = feed.motto.ifBlank { "Press Y to refresh your RetroAchievements feed." },
                    badgeText = "RA"
                )
                else -> FocusedItemPreview(
                    hub = LauncherHub.RETRO_ACHIEVEMENTS,
                    title = "RetroAchievements",
                    subtitle = if (state.isConfigured) "Ready to sync" else "Not connected",
                    description = "Sign in via Settings to view points, rank, and recently played trophies.",
                    badgeText = "RA"
                )
            }
        )
    }

    companion object {
        const val TROPHY_COLUMNS = 2
    }
}
