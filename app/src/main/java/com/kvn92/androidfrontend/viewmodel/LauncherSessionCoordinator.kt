package com.kvn92.androidfrontend.viewmodel

import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.ChangelogParser
import com.kvn92.androidfrontend.core.system.ReleaseSummaryDigest
import com.kvn92.androidfrontend.data.model.CompanionTab
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LaunchIgnitionState
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LauncherPermissionId
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.data.model.SearchResultItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class WhatsNewTab {
    SUMMARY,
    FULL
}

interface HubInputHandler {
    fun onDirectionOrConfirm(command: ControllerCommand)
    fun onDirectionOrConfirm(command: ControllerCommand, isRepeat: Boolean) = onDirectionOrConfirm(command)
    fun onSecondaryAction(command: ControllerCommand) {}
    fun onSecondaryAction(command: ControllerCommand, isRepeat: Boolean) = onSecondaryAction(command)
    fun onBack(): Boolean = false
    fun onHubActivated() {}
}

/**
 * Focusable controls inside the Quick Settings blade (sliders on top, 2-column illuminated tiles below).
 */
enum class QuickSettingControl {
    BRIGHTNESS_SLIDER,
    VOLUME_SLIDER,
    WIFI,
    BLUETOOTH,
    MUTE_AUDIO,
    AUTO_BRIGHTNESS,
    HAPTICS,
    MENU_SOUNDS,
    SWAP_SCREENS,
    SEARCH_GAMES,
    APPS_FILTER,
    ANDROID_SETTINGS
}

/**
 * Pure-Kotlin layout and D-pad grid navigation rules shared between Quick Settings UI and coordinator.
 */
object QuickSettingsGridModel {
    fun buildRows(
        activeHub: LauncherHub,
        hasDualScreen: Boolean
    ): List<List<QuickSettingControl>> {
        val rows = mutableListOf<List<QuickSettingControl>>(
            listOf(QuickSettingControl.BRIGHTNESS_SLIDER),
            listOf(QuickSettingControl.VOLUME_SLIDER)
        )
        val tiles = mutableListOf(
            QuickSettingControl.WIFI,
            QuickSettingControl.BLUETOOTH,
            QuickSettingControl.MUTE_AUDIO,
            QuickSettingControl.HAPTICS,
            QuickSettingControl.MENU_SOUNDS
        )
        if (activeHub == LauncherHub.APPS) {
            tiles.add(QuickSettingControl.APPS_FILTER)
        }
        tiles.add(QuickSettingControl.ANDROID_SETTINGS)

        var idx = 0
        while (idx < tiles.size) {
            val remaining = tiles.size - idx
            if (remaining >= 2) {
                rows.add(listOf(tiles[idx], tiles[idx + 1]))
                idx += 2
            } else {
                rows.add(listOf(tiles[idx]))
                idx += 1
            }
        }
        return rows
    }

    fun flattened(
        activeHub: LauncherHub,
        hasDualScreen: Boolean
    ): List<QuickSettingControl> = buildRows(activeHub, hasDualScreen).flatten()

    fun moveFocus(
        rows: List<List<QuickSettingControl>>,
        currentIndex: Int,
        direction: ControllerCommand,
        preferredColumn: Int
    ): Pair<Int, Int> {
        if (rows.isEmpty()) return 0 to 0
        val total = rows.sumOf { it.size }.coerceAtLeast(1)
        val safeIdx = currentIndex.coerceIn(0, total - 1)
        var cursor = 0
        var rowIdx = 0
        var colIdx = 0
        for ((r, row) in rows.withIndex()) {
            if (safeIdx < cursor + row.size) {
                rowIdx = r
                colIdx = safeIdx - cursor
                break
            }
            cursor += row.size
        }

        fun indexOf(targetRow: Int, targetCol: Int): Int {
            var offset = 0
            for (r in 0 until targetRow) offset += rows[r].size
            return offset + targetCol.coerceIn(0, rows[targetRow].lastIndex)
        }

        return when (direction) {
            ControllerCommand.MOVE_UP -> {
                if (rowIdx <= 0) {
                    safeIdx to preferredColumn
                } else {
                    val targetRow = rowIdx - 1
                    val targetCol = preferredColumn.coerceIn(0, rows[targetRow].lastIndex)
                    indexOf(targetRow, targetCol) to preferredColumn
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (rowIdx >= rows.lastIndex) {
                    safeIdx to preferredColumn
                } else {
                    val targetRow = rowIdx + 1
                    val targetCol = preferredColumn.coerceIn(0, rows[targetRow].lastIndex)
                    indexOf(targetRow, targetCol) to preferredColumn
                }
            }
            ControllerCommand.MOVE_LEFT -> {
                if (rows[rowIdx].size <= 1 || colIdx <= 0) {
                    safeIdx to colIdx
                } else {
                    val nextCol = colIdx - 1
                    indexOf(rowIdx, nextCol) to nextCol
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                if (rows[rowIdx].size <= 1 || colIdx >= rows[rowIdx].lastIndex) {
                    safeIdx to colIdx
                } else {
                    val nextCol = colIdx + 1
                    indexOf(rowIdx, nextCol) to nextCol
                }
            }
            else -> safeIdx to preferredColumn
        }
    }
}

/**
 * Coordinates top-level hub navigation, Left Blade focus trapping, focused item
 * mirroring to Screen 2 (Companion), cross-library search, game action menu routing,
 * guided permissions checklist, launch ignition, and Home-restore lifecycle events.
 */
class LauncherSessionCoordinator(
    private val inputRouter: ControllerInputRouter,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    scope: CoroutineScope,
    val keyboardController: ConsoleKeyboardController? = null
) {
    private val handlers = mutableMapOf<LauncherHub, HubInputHandler>()
    private var permissionsVisibleIds: List<LauncherPermissionId> = emptyList()
    private var visibleSearchResults: List<SearchResultItem> = emptyList()

    private val _activeHub = MutableStateFlow(LauncherHub.LIBRARY)
    val activeHub: StateFlow<LauncherHub> = _activeHub.asStateFlow()

    private val _isQuickPanelOpen = MutableStateFlow(false)
    val isQuickPanelOpen: StateFlow<Boolean> = _isQuickPanelOpen.asStateFlow()

    private val _leftBladeTab = MutableStateFlow(LeftBladeTab.PAGES)
    val leftBladeTab: StateFlow<LeftBladeTab> = _leftBladeTab.asStateFlow()

    private val _leftBladePageFocusedIndex = MutableStateFlow(0)
    val leftBladePageFocusedIndex: StateFlow<Int> = _leftBladePageFocusedIndex.asStateFlow()

    private val _quickPanelFocusedIndex = MutableStateFlow(0)
    val quickPanelFocusedIndex: StateFlow<Int> = _quickPanelFocusedIndex.asStateFlow()

    private val _isSearchOverlayOpen = MutableStateFlow(false)
    val isSearchOverlayOpen: StateFlow<Boolean> = _isSearchOverlayOpen.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchOverlayFocusedIndex = MutableStateFlow(0)
    val searchOverlayFocusedIndex: StateFlow<Int> = _searchOverlayFocusedIndex.asStateFlow()

    private val _searchKeyboardPulse = MutableStateFlow(0L)
    val searchKeyboardPulse: StateFlow<Long> = _searchKeyboardPulse.asStateFlow()

    private val _launchIgnition = MutableStateFlow<LaunchIgnitionState?>(null)
    val launchIgnition: StateFlow<LaunchIgnitionState?> = _launchIgnition.asStateFlow()

    private val _companionTab = MutableStateFlow(CompanionTab.INSPECTOR)
    val companionTab: StateFlow<CompanionTab> = _companionTab.asStateFlow()

    private val _focusedPreview = MutableStateFlow<FocusedItemPreview?>(null)
    val focusedPreview: StateFlow<FocusedItemPreview?> = _focusedPreview.asStateFlow()

    private val _whatsNewDigest = MutableStateFlow<ReleaseSummaryDigest?>(null)
    val whatsNewDigest: StateFlow<ReleaseSummaryDigest?> = _whatsNewDigest.asStateFlow()

    private val _whatsNewTab = MutableStateFlow(WhatsNewTab.SUMMARY)
    val whatsNewTab: StateFlow<WhatsNewTab> = _whatsNewTab.asStateFlow()

    private val _whatsNewHistoryIndex = MutableStateFlow(0)
    val whatsNewHistoryIndex: StateFlow<Int> = _whatsNewHistoryIndex.asStateFlow()

    private val _whatsNewLightboxIndex = MutableStateFlow<Int?>(null)
    val whatsNewLightboxIndex: StateFlow<Int?> = _whatsNewLightboxIndex.asStateFlow()

    private val _whatsNewDismissedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val whatsNewDismissedEvents: SharedFlow<Unit> = _whatsNewDismissedEvents.asSharedFlow()

    private val _whatsNewScrollEvents = MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val whatsNewScrollEvents: SharedFlow<Int> = _whatsNewScrollEvents.asSharedFlow()

    private val _whatsNewCommandEvents = MutableSharedFlow<ControllerCommand>(extraBufferCapacity = 16)
    val whatsNewCommandEvents: SharedFlow<ControllerCommand> = _whatsNewCommandEvents.asSharedFlow()

    private val _isPermissionsChecklistOpen = MutableStateFlow(false)
    val isPermissionsChecklistOpen: StateFlow<Boolean> = _isPermissionsChecklistOpen.asStateFlow()

    private val _permissionsChecklistIsFirstRun = MutableStateFlow(false)
    val permissionsChecklistIsFirstRun: StateFlow<Boolean> = _permissionsChecklistIsFirstRun.asStateFlow()

    private val _permissionsChecklistFocusedIndex = MutableStateFlow(0)
    val permissionsChecklistFocusedIndex: StateFlow<Int> = _permissionsChecklistFocusedIndex.asStateFlow()

    private val _permissionActionRequests = MutableSharedFlow<LauncherPermissionId>(extraBufferCapacity = 8)
    val permissionActionRequests: SharedFlow<LauncherPermissionId> = _permissionActionRequests.asSharedFlow()

    private val _permissionsChecklistDismissedEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val permissionsChecklistDismissedEvents: SharedFlow<Boolean> = _permissionsChecklistDismissedEvents.asSharedFlow()

    private val _statusMessage = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val statusMessage: SharedFlow<String> = _statusMessage.asSharedFlow()

    private val _homeRestoreEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val homeRestoreEvents: SharedFlow<String> = _homeRestoreEvents.asSharedFlow()

    private val _launchFocusedEvents = MutableSharedFlow<FocusedItemPreview>(extraBufferCapacity = 8)
    val launchFocusedEvents: SharedFlow<FocusedItemPreview> = _launchFocusedEvents.asSharedFlow()

    private val _activateSearchResultEvents = MutableSharedFlow<SearchResultItem>(extraBufferCapacity = 8)
    val activateSearchResultEvents: SharedFlow<SearchResultItem> = _activateSearchResultEvents.asSharedFlow()

    private val _openGameMenuEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val openGameMenuEvents: SharedFlow<String> = _openGameMenuEvents.asSharedFlow()

    private val _openSearchRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val openSearchRequests: SharedFlow<Unit> = _openSearchRequests.asSharedFlow()

    private val _toggleAppsFilterRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val toggleAppsFilterRequests: SharedFlow<Unit> = _toggleAppsFilterRequests.asSharedFlow()

    private val _toggleHapticsRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val toggleHapticsRequests: SharedFlow<Unit> = _toggleHapticsRequests.asSharedFlow()

    private val _toggleMenuSoundsRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val toggleMenuSoundsRequests: SharedFlow<Unit> = _toggleMenuSoundsRequests.asSharedFlow()

    private val _isLauncherInForeground = MutableStateFlow(true)
    val isLauncherInForeground: StateFlow<Boolean> = _isLauncherInForeground.asStateFlow()

    @Volatile
    private var hasDualScreen: Boolean = false
    private var quickPanelPreferredColumn: Int = 0

    private val _surpriseMeRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val surpriseMeRequests: SharedFlow<Unit> = _surpriseMeRequests.asSharedFlow()

    private val _stepFocusedSettingEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 8)
    val stepFocusedSettingEvents: SharedFlow<Boolean> = _stepFocusedSettingEvents.asSharedFlow()

    private val _createCollectionRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val createCollectionRequests: SharedFlow<Unit> = _createCollectionRequests.asSharedFlow()

    init {
        scope.launch {
            inputRouter.events.collect { routed ->
                handleCommand(routed.command, routed.isRepeat)
            }
        }
    }

    fun registerHandler(hub: LauncherHub, handler: HubInputHandler) {
        handlers[hub] = handler
        if (_activeHub.value == hub) {
            handler.onHubActivated()
        }
    }

    fun selectHub(hub: LauncherHub) {
        if (_activeHub.value == hub) {
            if (_isQuickPanelOpen.value) {
                setQuickPanelOpen(false)
            }
            return
        }
        keyboardController?.closeKeepingText()
        _isQuickPanelOpen.value = false
        _activeHub.value = hub
        haptics.tick()
        handlers[hub]?.onHubActivated()
    }

    fun requestOpenCreateCollection() {
        selectHub(LauncherHub.LIBRARY)
        _createCollectionRequests.tryEmit(Unit)
    }

    fun setHasDualScreen(enabled: Boolean) {
        hasDualScreen = enabled
        val maxIdx = quickPanelMaxIndex()
        if (_quickPanelFocusedIndex.value > maxIdx) {
            _quickPanelFocusedIndex.value = maxIdx
        }
    }

    fun isDualScreenActive(): Boolean = hasDualScreen

    fun setLauncherInForeground(inForeground: Boolean) {
        _isLauncherInForeground.value = inForeground
    }

    fun setQuickPanelOpen(open: Boolean) {
        if (_isQuickPanelOpen.value == open) return
        _isQuickPanelOpen.value = open
        if (open) {
            _leftBladeTab.value = LeftBladeTab.PAGES
            _leftBladePageFocusedIndex.value = _activeHub.value.ordinal
            _quickPanelFocusedIndex.value = 0
            quickPanelPreferredColumn = 0
            systemBridge.refreshStatus()
        }
        haptics.panelSlide(opening = open)
    }

    fun toggleQuickPanel() = setQuickPanelOpen(!_isQuickPanelOpen.value)

    fun setLeftBladeTab(tab: LeftBladeTab) {
        if (_leftBladeTab.value == tab) return
        _leftBladeTab.value = tab
        if (tab == LeftBladeTab.PAGES) {
            _leftBladePageFocusedIndex.value = _activeHub.value.ordinal
        } else {
            _quickPanelFocusedIndex.value = _quickPanelFocusedIndex.value.coerceIn(0, quickPanelMaxIndex())
        }
        haptics.panelSlide(opening = tab == LeftBladeTab.QUICK_SETTINGS)
    }

    fun swapLeftBladeTab() {
        val next = if (_leftBladeTab.value == LeftBladeTab.PAGES) {
            LeftBladeTab.QUICK_SETTINGS
        } else {
            LeftBladeTab.PAGES
        }
        setLeftBladeTab(next)
    }

    fun requestToggleAppsFilter() {
        haptics.tick()
        _toggleAppsFilterRequests.tryEmit(Unit)
    }

    fun requestSurpriseMe() {
        selectHub(LauncherHub.LIBRARY)
        _surpriseMeRequests.tryEmit(Unit)
    }

    fun setQuickPanelFocus(index: Int) {
        _quickPanelFocusedIndex.value = index.coerceIn(0, quickPanelMaxIndex())
    }

    private fun quickPanelMaxIndex(): Int =
        QuickSettingsGridModel.flattened(_activeHub.value, hasDualScreen).lastIndex.coerceAtLeast(0)

    fun openSearchOverlay() {
        _isQuickPanelOpen.value = false
        _searchOverlayFocusedIndex.value = 0
        _isSearchOverlayOpen.value = true
        haptics.tick()
    }

    fun closeSearchOverlay() {
        if (!_isSearchOverlayOpen.value) return
        keyboardController?.closeKeepingText()
        _isSearchOverlayOpen.value = false
        _searchOverlayFocusedIndex.value = 0
        haptics.back()
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        _searchOverlayFocusedIndex.value = if (visibleSearchResults.isNotEmpty()) 0 else -1
    }

    fun updateVisibleSearchResults(results: List<SearchResultItem>) {
        visibleSearchResults = results
        val maxIdx = (results.size - 1).coerceAtLeast(-1)
        if (_searchOverlayFocusedIndex.value > maxIdx) {
            _searchOverlayFocusedIndex.value = maxIdx
        }
    }

    fun beginLaunchIgnition(state: LaunchIgnitionState) {
        keyboardController?.closeKeepingText()
        _isQuickPanelOpen.value = false
        _isSearchOverlayOpen.value = false
        _launchIgnition.value = state
    }

    fun clearLaunchIgnition() {
        _launchIgnition.value = null
    }

    fun selectCompanionTab(tab: CompanionTab) {
        _companionTab.value = tab
    }

    fun requestOpenSearch() {
        haptics.tick()
        _openSearchRequests.tryEmit(Unit)
    }

    fun activateSearchResult(item: SearchResultItem) {
        keyboardController?.closeKeepingText()
        _isSearchOverlayOpen.value = false
        haptics.confirm()
        _activateSearchResultEvents.tryEmit(item)
    }

    fun requestOpenGameMenu(gameId: String) {
        haptics.confirm()
        _openGameMenuEvents.tryEmit(gameId)
    }

    fun publishFocusedPreview(preview: FocusedItemPreview) {
        if (_activeHub.value == preview.hub || _focusedPreview.value == null) {
            _focusedPreview.value = preview
        }
    }

    fun postMessage(message: String) {
        _statusMessage.tryEmit(message)
    }

    fun requestHomeRestore(reason: String) {
        keyboardController?.closeKeepingText()
        _isQuickPanelOpen.value = false
        _isSearchOverlayOpen.value = false
        _launchIgnition.value = null
        _activeHub.value = LauncherHub.LIBRARY
        handlers[LauncherHub.LIBRARY]?.onHubActivated()
        _homeRestoreEvents.tryEmit(reason)
    }

    fun requestLaunchFocused() {
        val current = _focusedPreview.value ?: return
        if (current.canLaunch) {
            haptics.confirm()
            _launchFocusedEvents.tryEmit(current)
        }
    }

    fun requestStepFocusedSetting(forward: Boolean) {
        _stepFocusedSettingEvents.tryEmit(forward)
    }

    fun showWhatsNew(
        digest: ReleaseSummaryDigest,
        initialTab: WhatsNewTab = WhatsNewTab.SUMMARY
    ) {
        _isQuickPanelOpen.value = false
        _isSearchOverlayOpen.value = false
        _whatsNewTab.value = initialTab
        _whatsNewHistoryIndex.value = 0
        _whatsNewLightboxIndex.value = null
        _whatsNewDigest.value = digest
    }

    fun selectWhatsNewTab(tab: WhatsNewTab) {
        if (_whatsNewTab.value != tab) {
            _whatsNewTab.value = tab
            _whatsNewLightboxIndex.value = null
            haptics.tick()
        }
    }

    fun selectWhatsNewHistoryIndex(index: Int) {
        val digest = _whatsNewDigest.value ?: return
        val maxIdx = maxHistoryChipIndex(digest)
        val clamped = index.coerceIn(0, maxIdx)
        if (_whatsNewHistoryIndex.value != clamped) {
            _whatsNewHistoryIndex.value = clamped
            _whatsNewLightboxIndex.value = null
            haptics.tick()
        }
    }

    fun openWhatsNewLightbox(index: Int = 0) {
        val digest = _whatsNewDigest.value ?: return
        val shots = ChangelogParser.screenshotsForView(
            digest = digest,
            isFullTab = _whatsNewTab.value == WhatsNewTab.FULL,
            historyChipIndex = _whatsNewHistoryIndex.value
        )
        if (shots.isEmpty()) return
        _whatsNewLightboxIndex.value = index.coerceIn(0, shots.lastIndex)
        haptics.confirm()
    }

    fun closeWhatsNewLightbox() {
        if (_whatsNewLightboxIndex.value == null) return
        _whatsNewLightboxIndex.value = null
        haptics.back()
    }

    fun stepWhatsNewLightbox(delta: Int) {
        val digest = _whatsNewDigest.value ?: return
        val current = _whatsNewLightboxIndex.value ?: return
        val shots = ChangelogParser.screenshotsForView(
            digest = digest,
            isFullTab = _whatsNewTab.value == WhatsNewTab.FULL,
            historyChipIndex = _whatsNewHistoryIndex.value
        )
        if (shots.isEmpty()) {
            _whatsNewLightboxIndex.value = null
            return
        }
        val next = (current + delta).coerceIn(0, shots.lastIndex)
        if (next != current) {
            _whatsNewLightboxIndex.value = next
            haptics.tick()
        } else {
            haptics.boundaryThud()
        }
    }

    fun dismissWhatsNew() {
        if (_whatsNewDigest.value == null) return
        _whatsNewDigest.value = null
        _whatsNewTab.value = WhatsNewTab.SUMMARY
        _whatsNewHistoryIndex.value = 0
        _whatsNewLightboxIndex.value = null
        _whatsNewDismissedEvents.tryEmit(Unit)
    }

    private fun maxHistoryChipIndex(digest: ReleaseSummaryDigest): Int {
        val extraAllNewChip = if (digest.isPostUpdate && digest.includedVersionCount > 1) 1 else 0
        val totalChips = extraAllNewChip + digest.historySections.size
        return (totalChips - 1).coerceAtLeast(0)
    }

    fun updateVisiblePermissions(ids: List<LauncherPermissionId>) {
        permissionsVisibleIds = ids
        val maxIdx = ids.size
        if (_permissionsChecklistFocusedIndex.value > maxIdx) {
            _permissionsChecklistFocusedIndex.value = maxIdx
        }
    }

    fun openPermissionsChecklist(firstRun: Boolean) {
        _isQuickPanelOpen.value = false
        _isSearchOverlayOpen.value = false
        _permissionsChecklistIsFirstRun.value = firstRun
        _permissionsChecklistFocusedIndex.value = 0
        _isPermissionsChecklistOpen.value = true
        systemBridge.refreshStatus()
        if (!firstRun) {
            haptics.panelSlide(opening = true)
        }
    }

    fun dismissPermissionsChecklist() {
        if (!_isPermissionsChecklistOpen.value) return
        val wasFirstRun = _permissionsChecklistIsFirstRun.value
        _isPermissionsChecklistOpen.value = false
        _permissionsChecklistIsFirstRun.value = false
        _permissionsChecklistDismissedEvents.tryEmit(wasFirstRun)
    }

    fun requestPermissionAction(id: LauncherPermissionId) {
        haptics.confirm()
        _permissionActionRequests.tryEmit(id)
    }

    fun dispatchCommand(command: ControllerCommand) {
        handleCommand(command, isRepeat = false)
    }

    private fun handleCommand(command: ControllerCommand, isRepeat: Boolean = false) {
        if (_launchIgnition.value != null) {
            if (command == ControllerCommand.HOME) {
                clearLaunchIgnition()
                requestHomeRestore("Home during Launch Ignition")
            }
            return
        }

        if (keyboardController?.handleCommand(command) == true) {
            return
        }

        val activeDigest = _whatsNewDigest.value
        if (activeDigest != null) {
            if (_whatsNewLightboxIndex.value != null) {
                when (command) {
                    ControllerCommand.PREV_HUB,
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.RIGHT_STICK_LEFT -> stepWhatsNewLightbox(-1)
                    ControllerCommand.NEXT_HUB,
                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.RIGHT_STICK_RIGHT -> stepWhatsNewLightbox(1)
                    ControllerCommand.BACK,
                    ControllerCommand.CONFIRM,
                    ControllerCommand.ACTION_X -> closeWhatsNewLightbox()
                    else -> Unit
                }
                return
            }
            when (command) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_UP)
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_DOWN)
                }
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.RIGHT_STICK_LEFT -> {
                    _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_LEFT)
                }
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.RIGHT_STICK_RIGHT -> {
                    _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_RIGHT)
                }
                ControllerCommand.PREV_HUB -> {
                    if (_whatsNewTab.value != WhatsNewTab.SUMMARY) {
                        _whatsNewTab.value = WhatsNewTab.SUMMARY
                        _whatsNewLightboxIndex.value = null
                        haptics.tick()
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.NEXT_HUB -> {
                    if (_whatsNewTab.value != WhatsNewTab.FULL) {
                        _whatsNewTab.value = WhatsNewTab.FULL
                        _whatsNewLightboxIndex.value = null
                        haptics.tick()
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.TRIGGER_L2 -> {
                    val maxIdx = maxHistoryChipIndex(activeDigest)
                    if (maxIdx > 0) {
                        val next = _whatsNewHistoryIndex.value - 1
                        if (next >= 0) {
                            _whatsNewHistoryIndex.value = next
                            _whatsNewLightboxIndex.value = null
                            haptics.tick()
                        } else {
                            haptics.boundaryThud()
                        }
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.TRIGGER_R2 -> {
                    val maxIdx = maxHistoryChipIndex(activeDigest)
                    if (maxIdx > 0) {
                        val next = _whatsNewHistoryIndex.value + 1
                        if (next <= maxIdx) {
                            _whatsNewHistoryIndex.value = next
                            _whatsNewLightboxIndex.value = null
                            haptics.tick()
                        } else {
                            haptics.boundaryThud()
                        }
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.ACTION_X -> {
                    _whatsNewCommandEvents.tryEmit(ControllerCommand.ACTION_X)
                }
                ControllerCommand.CONFIRM -> {
                    _whatsNewCommandEvents.tryEmit(ControllerCommand.CONFIRM)
                }
                ControllerCommand.BACK,
                ControllerCommand.TOGGLE_QUICK_PANEL -> {
                    haptics.back()
                    dismissWhatsNew()
                }
                else -> Unit
            }
            return
        }

        if (_isPermissionsChecklistOpen.value) {
            handlePermissionsChecklistCommand(command)
            return
        }

        if (_isSearchOverlayOpen.value) {
            when (command) {
                ControllerCommand.BACK -> closeSearchOverlay()
                ControllerCommand.HOME -> {
                    haptics.confirm()
                    requestHomeRestore("Home from Search")
                }
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    val cur = _searchOverlayFocusedIndex.value
                    val next = (cur - 1).coerceAtLeast(-1)
                    if (next == cur) haptics.boundaryThud() else haptics.tick()
                    _searchOverlayFocusedIndex.value = next
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    val maxIdx = (visibleSearchResults.size - 1).coerceAtLeast(-1)
                    val cur = _searchOverlayFocusedIndex.value.coerceIn(-1, maxIdx)
                    val next = (cur + 1).coerceAtMost(maxIdx)
                    if (next == cur) haptics.boundaryThud() else haptics.tick()
                    _searchOverlayFocusedIndex.value = next
                }
                ControllerCommand.ACTION_Y -> {
                    haptics.confirm()
                    _searchKeyboardPulse.value += 1L
                }
                ControllerCommand.CONFIRM -> {
                    val idx = _searchOverlayFocusedIndex.value
                    if (idx == -1) {
                        _searchKeyboardPulse.value += 1L
                    } else {
                        val item = visibleSearchResults.getOrNull(idx)
                        if (item != null) {
                            activateSearchResult(item)
                        } else {
                            haptics.boundaryThud()
                        }
                    }
                }
                else -> Unit
            }
            return
        }

        if (command == ControllerCommand.HOME) {
            haptics.confirm()
            requestHomeRestore("Virtual/Hardware Home")
            return
        }

        if (command == ControllerCommand.TOGGLE_QUICK_PANEL) {
            toggleQuickPanel()
            return
        }

        if (command == ControllerCommand.SELECT) {
            if (_isQuickPanelOpen.value) {
                setQuickPanelOpen(false)
            }
            return
        }

        // Trap background navigation while the slide-out Quick Android Panel is open.
        if (_isQuickPanelOpen.value) {
            handleQuickPanelCommand(command, isRepeat)
            return
        }

        when (command) {
            ControllerCommand.PREV_HUB,
            ControllerCommand.NEXT_HUB -> {
                handlers[_activeHub.value]?.onSecondaryAction(command, isRepeat)
            }
            ControllerCommand.BACK -> {
                val handledByHub = handlers[_activeHub.value]?.onBack() == true
                if (handledByHub) {
                    haptics.back()
                } else if (!isRepeat) {
                    setQuickPanelOpen(true)
                }
            }
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.CONFIRM -> {
                handlers[_activeHub.value]?.onDirectionOrConfirm(command, isRepeat)
            }
            ControllerCommand.ACTION_X,
            ControllerCommand.ACTION_Y,
            ControllerCommand.TRIGGER_L2,
            ControllerCommand.TRIGGER_R2,
            ControllerCommand.LEFT_STICK_CLICK,
            ControllerCommand.RIGHT_STICK_CLICK,
            ControllerCommand.RIGHT_STICK_UP,
            ControllerCommand.RIGHT_STICK_DOWN,
            ControllerCommand.RIGHT_STICK_LEFT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                handlers[_activeHub.value]?.onSecondaryAction(command, isRepeat)
            }
            ControllerCommand.SELECT,
            ControllerCommand.TOGGLE_QUICK_PANEL,
            ControllerCommand.HOME -> Unit
        }
    }

    private fun handleQuickPanelCommand(command: ControllerCommand, isRepeat: Boolean = false) {
        if (command == ControllerCommand.BACK) {
            if (hasDualScreen && _leftBladeTab.value == LeftBladeTab.QUICK_SETTINGS) {
                setLeftBladeTab(LeftBladeTab.PAGES)
            } else {
                setQuickPanelOpen(false)
            }
            return
        }
        if (command == ControllerCommand.TRIGGER_R2 || command == ControllerCommand.NEXT_HUB) {
            if (!isRepeat) {
                if (_leftBladeTab.value == LeftBladeTab.PAGES) {
                    setLeftBladeTab(LeftBladeTab.QUICK_SETTINGS)
                } else {
                    haptics.boundaryThud()
                }
            }
            return
        }
        if (command == ControllerCommand.TRIGGER_L2 || command == ControllerCommand.PREV_HUB) {
            if (!isRepeat) {
                if (_leftBladeTab.value == LeftBladeTab.QUICK_SETTINGS) {
                    setLeftBladeTab(LeftBladeTab.PAGES)
                } else {
                    haptics.boundaryThud()
                }
            }
            return
        }

        if (_leftBladeTab.value == LeftBladeTab.PAGES) {
            handlePagesBladeCommand(command)
            return
        }

        val rows = QuickSettingsGridModel.buildRows(_activeHub.value, hasDualScreen)
        val flat = rows.flatten()
        val maxIdx = flat.lastIndex.coerceAtLeast(0)
        val index = _quickPanelFocusedIndex.value.coerceIn(0, maxIdx)
        val focusedControl = flat.getOrElse(index) { QuickSettingControl.BRIGHTNESS_SLIDER }
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_DOWN -> {
                val (next, nextCol) = QuickSettingsGridModel.moveFocus(
                    rows = rows,
                    currentIndex = index,
                    direction = command,
                    preferredColumn = quickPanelPreferredColumn
                )
                quickPanelPreferredColumn = nextCol
                if (next == index) haptics.boundaryThud() else haptics.tick()
                _quickPanelFocusedIndex.value = next
            }
            ControllerCommand.MOVE_LEFT -> {
                when (focusedControl) {
                    QuickSettingControl.BRIGHTNESS_SLIDER -> {
                        systemBridge.adjustBrightnessStep(-0.08f)
                        haptics.tick()
                    }
                    QuickSettingControl.VOLUME_SLIDER -> {
                        systemBridge.adjustMediaVolumeStep(-1)
                        haptics.tick()
                    }
                    else -> {
                        val (next, nextCol) = QuickSettingsGridModel.moveFocus(
                            rows = rows,
                            currentIndex = index,
                            direction = command,
                            preferredColumn = quickPanelPreferredColumn
                        )
                        if (next == index && hasDualScreen) {
                            setLeftBladeTab(LeftBladeTab.PAGES)
                        } else {
                            quickPanelPreferredColumn = nextCol
                            if (next == index) haptics.boundaryThud() else haptics.tick()
                            _quickPanelFocusedIndex.value = next
                        }
                    }
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                when (focusedControl) {
                    QuickSettingControl.BRIGHTNESS_SLIDER -> {
                        systemBridge.adjustBrightnessStep(0.08f)
                        haptics.tick()
                    }
                    QuickSettingControl.VOLUME_SLIDER -> {
                        systemBridge.adjustMediaVolumeStep(1)
                        haptics.tick()
                    }
                    else -> {
                        val (next, nextCol) = QuickSettingsGridModel.moveFocus(
                            rows = rows,
                            currentIndex = index,
                            direction = command,
                            preferredColumn = quickPanelPreferredColumn
                        )
                        quickPanelPreferredColumn = nextCol
                        if (next == index) haptics.boundaryThud() else haptics.tick()
                        _quickPanelFocusedIndex.value = next
                    }
                }
            }
            ControllerCommand.LEFT_STICK_CLICK -> {
                when (focusedControl) {
                    QuickSettingControl.BRIGHTNESS_SLIDER -> {
                        systemBridge.setBrightnessFraction(0.25f)
                        haptics.tick()
                    }
                    QuickSettingControl.VOLUME_SLIDER -> {
                        systemBridge.setMediaVolumeFraction(0.25f)
                        haptics.tick()
                    }
                    else -> haptics.boundaryThud()
                }
            }
            ControllerCommand.RIGHT_STICK_CLICK -> {
                when (focusedControl) {
                    QuickSettingControl.BRIGHTNESS_SLIDER -> {
                        systemBridge.setBrightnessFraction(0.75f)
                        haptics.tick()
                    }
                    QuickSettingControl.VOLUME_SLIDER -> {
                        systemBridge.setMediaVolumeFraction(0.75f)
                        haptics.tick()
                    }
                    else -> haptics.boundaryThud()
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> {
                systemBridge.adjustBrightnessStep(0.06f)
                haptics.tick()
            }
            ControllerCommand.RIGHT_STICK_DOWN -> {
                systemBridge.adjustBrightnessStep(-0.06f)
                haptics.tick()
            }
            ControllerCommand.RIGHT_STICK_LEFT -> {
                systemBridge.adjustMediaVolumeStep(-1)
                haptics.tick()
            }
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                systemBridge.adjustMediaVolumeStep(1)
                haptics.tick()
            }
            ControllerCommand.CONFIRM -> {
                haptics.confirm()
                when (focusedControl) {
                    QuickSettingControl.BRIGHTNESS_SLIDER -> systemBridge.openWriteSettingsPermission()
                    QuickSettingControl.VOLUME_SLIDER -> systemBridge.toggleMediaMute()
                    QuickSettingControl.WIFI -> systemBridge.openWifiPanel()
                    QuickSettingControl.BLUETOOTH -> {
                        if (!systemBridge.systemStatus.value.hasBluetoothPermission) {
                            _permissionActionRequests.tryEmit(LauncherPermissionId.BLUETOOTH_CONNECT)
                        } else {
                            systemBridge.openBluetoothSettings()
                        }
                    }
                    QuickSettingControl.MUTE_AUDIO -> systemBridge.toggleMediaMute()
                    QuickSettingControl.AUTO_BRIGHTNESS -> systemBridge.toggleAutoBrightness()
                    QuickSettingControl.HAPTICS -> _toggleHapticsRequests.tryEmit(Unit)
                    QuickSettingControl.MENU_SOUNDS -> _toggleMenuSoundsRequests.tryEmit(Unit)
                    QuickSettingControl.SWAP_SCREENS -> Unit
                    QuickSettingControl.SEARCH_GAMES -> {
                        setQuickPanelOpen(false)
                        requestOpenSearch()
                    }
                    QuickSettingControl.APPS_FILTER -> requestToggleAppsFilter()
                    QuickSettingControl.ANDROID_SETTINGS -> {
                        setQuickPanelOpen(false)
                        systemBridge.openSystemSettings()
                    }
                }
            }
            else -> Unit
        }
    }

    private fun handlePermissionsChecklistCommand(command: ControllerCommand) {
        val lastIdx = permissionsVisibleIds.size // last slot = Continue / Done button
        val index = _permissionsChecklistFocusedIndex.value.coerceIn(0, lastIdx)
        val isFirstRun = _permissionsChecklistIsFirstRun.value
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val next = (index - 1).coerceAtLeast(0)
                if (next == index) haptics.boundaryThud() else haptics.tick()
                _permissionsChecklistFocusedIndex.value = next
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                val next = (index + 1).coerceAtMost(lastIdx)
                if (next == index) haptics.boundaryThud() else haptics.tick()
                _permissionsChecklistFocusedIndex.value = next
            }
            ControllerCommand.CONFIRM -> {
                if (index < permissionsVisibleIds.size) {
                    haptics.confirm()
                    _permissionActionRequests.tryEmit(permissionsVisibleIds[index])
                } else {
                    haptics.confirm()
                    dismissPermissionsChecklist()
                }
            }
            ControllerCommand.BACK -> {
                if (!isFirstRun || index == lastIdx) {
                    haptics.back()
                    dismissPermissionsChecklist()
                } else {
                    haptics.tick()
                    _permissionsChecklistFocusedIndex.value = lastIdx
                }
            }
            ControllerCommand.HOME -> {
                if (!isFirstRun) {
                    haptics.confirm()
                    dismissPermissionsChecklist()
                    requestHomeRestore("Home from Permissions")
                } else {
                    haptics.tick()
                    _permissionsChecklistFocusedIndex.value = lastIdx
                }
            }
            else -> Unit
        }
    }

    private fun handlePagesBladeCommand(command: ControllerCommand) {
        val lastIdx = LauncherHub.entries.lastIndex
        val index = _leftBladePageFocusedIndex.value.coerceIn(0, lastIdx)
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val next = (index - 1).coerceAtLeast(0)
                if (next == index) haptics.boundaryThud() else haptics.tick()
                _leftBladePageFocusedIndex.value = next
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                val next = (index + 1).coerceAtMost(lastIdx)
                if (next == index) haptics.boundaryThud() else haptics.tick()
                _leftBladePageFocusedIndex.value = next
            }
            ControllerCommand.CONFIRM -> {
                val hub = LauncherHub.entries.getOrNull(index) ?: return
                haptics.confirm()
                selectHub(hub)
            }
            ControllerCommand.MOVE_RIGHT -> {
                if (hasDualScreen) {
                    setLeftBladeTab(LeftBladeTab.QUICK_SETTINGS)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_LEFT -> haptics.boundaryThud()
            else -> Unit
        }
    }
}
