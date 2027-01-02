package com.kvn92.arcds.viewmodel

import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.core.system.ChangelogParser
import com.kvn92.arcds.core.system.ReleaseSummaryDigest
import com.kvn92.arcds.data.model.AppDrawerPresentationState
import com.kvn92.arcds.data.model.CompanionTab
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.LaunchIgnitionState
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LauncherPermissionId
import com.kvn92.arcds.data.model.ConsoleOnboardingNavigator
import com.kvn92.arcds.data.model.LeftPagesMenuLogic
import com.kvn92.arcds.data.model.LeftPagesMenuPhase
import com.kvn92.arcds.data.model.LeftPagesMenuState
import com.kvn92.arcds.data.model.OnboardingAction
import com.kvn92.arcds.data.model.OnboardingContext
import com.kvn92.arcds.data.model.OnboardingFinishedEvent
import com.kvn92.arcds.data.model.OnboardingStep
import com.kvn92.arcds.data.model.OnboardingUiState
import com.kvn92.arcds.data.model.SearchResultItem
import com.kvn92.arcds.data.model.ShortcutSlotAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

enum class LeftPagesMenuSoundEvent {
    STEP,
    COMMIT,
    CANCEL
}

interface HubInputHandler {
    fun onDirectionOrConfirm(command: ControllerCommand)
    fun onDirectionOrConfirm(command: ControllerCommand, isRepeat: Boolean) = onDirectionOrConfirm(command)
    fun onSecondaryAction(command: ControllerCommand) {}
    fun onSecondaryAction(command: ControllerCommand, isRepeat: Boolean) = onSecondaryAction(command)
    fun onShortcutSlotAction(action: ShortcutSlotAction): Boolean = false
    fun hasActiveLocalModal(): Boolean = false
    fun canScrollDescription(): Boolean = false
    fun onBack(): Boolean = false
    fun onHubActivated() {}
}

/**
 * Context describing whether Library/RomM view, density, and sort controls appear
 * in the flush Right Quick Settings Drawer.
 */
data class QuickPanelLibraryContext(
    val isAvailable: Boolean = false,
    val isInDetailView: Boolean = false,
    val showDensityRow: Boolean = false,
    val showDevAllConsolesToggle: Boolean = false
)

/**
 * Focusable controls inside the Floating Curved Right Quick Settings Blade (START).
 * Single-column vertical list: Brightness & Volume sliders, context-aware View / Density / Sort
 * steppers (when on Library or RomM), and compact system toggle rows.
 */
enum class QuickSettingControl {
    BRIGHTNESS_SLIDER,
    VOLUME_SLIDER,
    VIEW_MODE,
    VIEW_DENSITY,
    SORT_BY,
    THEME_MODE,
    WIFI,
    BLUETOOTH,
    MUTE_AUDIO,
    AUTO_BRIGHTNESS,
    HAPTICS,
    DEV_SHOW_ALL_CONSOLES,
    ANDROID_SETTINGS
}

/**
 * Pure-Kotlin layout and D-pad navigation rules shared between Right Quick Settings UI and coordinator.
 */
object QuickSettingsGridModel {
    fun buildRows(
        activeHub: LauncherHub = LauncherHub.LIBRARY,
        hasDualScreen: Boolean = false,
        libraryContext: QuickPanelLibraryContext = QuickPanelLibraryContext()
    ): List<List<QuickSettingControl>> = buildList {
        add(listOf(QuickSettingControl.BRIGHTNESS_SLIDER))
        add(listOf(QuickSettingControl.VOLUME_SLIDER))
        if (libraryContext.isAvailable && (activeHub == LauncherHub.LIBRARY || activeHub == LauncherHub.ROMM)) {
            add(listOf(QuickSettingControl.VIEW_MODE))
            if (libraryContext.showDensityRow) {
                add(listOf(QuickSettingControl.VIEW_DENSITY))
            }
            add(listOf(QuickSettingControl.SORT_BY))
        }
        add(listOf(QuickSettingControl.THEME_MODE))
        add(listOf(QuickSettingControl.WIFI))
        add(listOf(QuickSettingControl.BLUETOOTH))
        add(listOf(QuickSettingControl.MUTE_AUDIO))
        add(listOf(QuickSettingControl.AUTO_BRIGHTNESS))
        add(listOf(QuickSettingControl.HAPTICS))
        if (libraryContext.showDevAllConsolesToggle) {
            add(listOf(QuickSettingControl.DEV_SHOW_ALL_CONSOLES))
        }
        add(listOf(QuickSettingControl.ANDROID_SETTINGS))
    }

    fun flattened(
        activeHub: LauncherHub = LauncherHub.LIBRARY,
        hasDualScreen: Boolean = false,
        libraryContext: QuickPanelLibraryContext = QuickPanelLibraryContext()
    ): List<QuickSettingControl> = buildRows(activeHub, hasDualScreen, libraryContext).flatten()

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
 * Central ArcDS session coordinator owning:
 * - 5-page Top Drop-Down Page Visor (LT / RT with dwell ring, A instant commit, B cancel, D-pad lockout)
 * - Dedicated App Drawer (SELECT: bottom-up full screen on Single Screen; touch-only Screen 2 in Dual Screen)
 * - Floating Right-Side Quick Settings Drawer (START: Screen 1 only, Right Stick Brightness/Volume)
 * - Universal Y Search (Unified Global Search on hubs; inline live filter bar in App Drawer)
 * - Customizable L3 / R3 shortcut slots + Right Stick description scrolling
 * - Coordinated Dual-Screen Cold-Boot Reveal, Launch Ignition, WhatsNew, and Permissions Checklist
 */
class LauncherSessionCoordinator(
    private val inputRouter: ControllerInputRouter,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    private val scope: CoroutineScope,
    val keyboardController: ConsoleKeyboardController? = null
) {
    private val handlers = mutableMapOf<LauncherHub, HubInputHandler>()
    private var appDrawerHandler: HubInputHandler? = null
    private var canOpenCompanionAppDrawer: () -> Boolean = { true }
    private var permissionsVisibleIds: List<LauncherPermissionId> = emptyList()
    private var visibleSearchResults: List<SearchResultItem> = emptyList()
    private var menuConfirmJob: Job? = null
    private var backdropIdleJob: Job? = null
    @Volatile
    private var isBackdropStressHeld: Boolean = false
    @Volatile
    private var backdropActivityGeneration: Long = 0L

    @Volatile
    private var shortcutL3Action: ShortcutSlotAction = ShortcutSlotAction.SMART_CONTEXT

    @Volatile
    private var shortcutR3Action: ShortcutSlotAction = ShortcutSlotAction.BATCH_MULTI_SELECT

    @Volatile
    private var reduceMotionEnabled: Boolean = false

    private val _activeHub = MutableStateFlow(LauncherHub.LIBRARY)
    val activeHub: StateFlow<LauncherHub> = _activeHub.asStateFlow()

    private val _leftPagesMenuState = MutableStateFlow(LeftPagesMenuState())
    val leftPagesMenuState: StateFlow<LeftPagesMenuState> = _leftPagesMenuState.asStateFlow()

    private val _pagesMenuSoundEvents = MutableSharedFlow<LeftPagesMenuSoundEvent>(extraBufferCapacity = 8)
    val pagesMenuSoundEvents: SharedFlow<LeftPagesMenuSoundEvent> = _pagesMenuSoundEvents.asSharedFlow()

    private val _appDrawerState = MutableStateFlow(AppDrawerPresentationState())
    val appDrawerState: StateFlow<AppDrawerPresentationState> = _appDrawerState.asStateFlow()

    private val _isQuickPanelOpen = MutableStateFlow(false)
    val isQuickPanelOpen: StateFlow<Boolean> = _isQuickPanelOpen.asStateFlow()

    private val _quickPanelFocusedIndex = MutableStateFlow(0)
    val quickPanelFocusedIndex: StateFlow<Int> = _quickPanelFocusedIndex.asStateFlow()

    private val _isBootRevealVisible = MutableStateFlow(true)
    val isBootRevealVisible: StateFlow<Boolean> = _isBootRevealVisible.asStateFlow()

    private val _descriptionScrollEvents = MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val descriptionScrollEvents: SharedFlow<Int> = _descriptionScrollEvents.asSharedFlow()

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

    @Volatile
    private var deferredWhatsNewRequest: Pair<ReleaseSummaryDigest, WhatsNewTab>? = null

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

    private var permissionsShizukuAutoGrantAvailable: Boolean = false
    private val _permissionActionRequests = MutableSharedFlow<LauncherPermissionId>(extraBufferCapacity = 8)
    val permissionActionRequests: SharedFlow<LauncherPermissionId> = _permissionActionRequests.asSharedFlow()
    private val _shizukuAutoGrantRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val shizukuAutoGrantRequests: SharedFlow<Unit> = _shizukuAutoGrantRequests.asSharedFlow()

    private val _permissionsChecklistDismissedEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val permissionsChecklistDismissedEvents: SharedFlow<Boolean> = _permissionsChecklistDismissedEvents.asSharedFlow()

    private val _onboardingState = MutableStateFlow(OnboardingUiState())
    val onboardingState: StateFlow<OnboardingUiState> = _onboardingState.asStateFlow()

    private var onboardingContext: OnboardingContext = OnboardingContext()
    private var onboardingVisiblePermissionIds: List<LauncherPermissionId> = emptyList()
    private var onboardingInitialDisplayChoice: Int = ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX

    private val _onboardingActionRequests = MutableSharedFlow<OnboardingAction>(extraBufferCapacity = 8)
    val onboardingActionRequests: SharedFlow<OnboardingAction> = _onboardingActionRequests.asSharedFlow()

    private val _onboardingStepDeltaRequests = MutableSharedFlow<Pair<OnboardingStep, Pair<Int, Boolean>>>(extraBufferCapacity = 8)
    val onboardingStepDeltaRequests: SharedFlow<Pair<OnboardingStep, Pair<Int, Boolean>>> = _onboardingStepDeltaRequests.asSharedFlow()

    private val _onboardingRowConfirmRequests = MutableSharedFlow<Pair<OnboardingStep, Int>>(extraBufferCapacity = 8)
    val onboardingRowConfirmRequests: SharedFlow<Pair<OnboardingStep, Int>> = _onboardingRowConfirmRequests.asSharedFlow()

    private val _onboardingFinishedEvents = MutableSharedFlow<OnboardingFinishedEvent>(extraBufferCapacity = 4)
    val onboardingFinishedEvents: SharedFlow<OnboardingFinishedEvent> = _onboardingFinishedEvents.asSharedFlow()

    @Volatile
    var isOnboardingAuthModalOpenProvider: () -> Boolean = { false }

    @Volatile
    var onboardingAuthModalCommandHandler: ((ControllerCommand) -> Boolean)? = null

    @Volatile
    var onboardingAuthModalBackHandler: (() -> Boolean)? = null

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

    private val _quickPanelLibraryContext = MutableStateFlow(QuickPanelLibraryContext())
    val quickPanelLibraryContext: StateFlow<QuickPanelLibraryContext> = _quickPanelLibraryContext.asStateFlow()

    private val _toggleHapticsRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val toggleHapticsRequests: SharedFlow<Unit> = _toggleHapticsRequests.asSharedFlow()

    private val _toggleDevShowAllConsolesRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val toggleDevShowAllConsolesRequests: SharedFlow<Unit> = _toggleDevShowAllConsolesRequests.asSharedFlow()

    private val _cycleQuickViewRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val cycleQuickViewRequests: SharedFlow<Boolean> = _cycleQuickViewRequests.asSharedFlow()

    private val _cycleQuickDensityRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val cycleQuickDensityRequests: SharedFlow<Boolean> = _cycleQuickDensityRequests.asSharedFlow()

    private val _cycleQuickSortRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val cycleQuickSortRequests: SharedFlow<Boolean> = _cycleQuickSortRequests.asSharedFlow()

    private val _cycleQuickThemeRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val cycleQuickThemeRequests: SharedFlow<Boolean> = _cycleQuickThemeRequests.asSharedFlow()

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

    private val _isBackdropIdleAtRest = MutableStateFlow(false)
    val isBackdropIdleAtRest: StateFlow<Boolean> = _isBackdropIdleAtRest.asStateFlow()

    @Volatile
    var is3dBoxCarouselActiveProvider: () -> Boolean = { false }

    @Volatile
    private var is3dBoxRotatedFromFront: Boolean = false

    private val _box3dResetPulse = MutableStateFlow(0L)
    val box3dResetPulse: StateFlow<Long> = _box3dResetPulse.asStateFlow()

    fun set3dBoxRotatedFromFront(rotated: Boolean) {
        is3dBoxRotatedFromFront = rotated
    }

    fun shouldCaptureRightStickFor3dBox(): Boolean =
        shouldDisambiguateFaceHold() && is3dBoxCarouselActiveProvider()

    init {
        inputRouter.shouldDisambiguateFaceHold = ::shouldDisambiguateFaceHold
        inputRouter.captureRightStickFor3dBox = ::shouldCaptureRightStickFor3dBox
        scope.launch {
            inputRouter.events.collect { routed ->
                handleCommand(routed.command, routed.isRepeat)
            }
        }
    }

    fun shouldDisambiguateFaceHold(): Boolean {
        if (_launchIgnition.value != null) return false
        if (keyboardController?.state?.value?.isOpen == true) return false
        if (_whatsNewDigest.value != null) return false
        if (_onboardingState.value.isOpen) return false
        if (_isPermissionsChecklistOpen.value) return false
        if (_isSearchOverlayOpen.value) return false
        if (_leftPagesMenuState.value.isPresenting) return false
        if (_isQuickPanelOpen.value) return false
        if (!hasDualScreen && _appDrawerState.value.isOpen) {
            return appDrawerHandler?.hasActiveLocalModal() != true
        }
        return handlers[_activeHub.value]?.hasActiveLocalModal() != true
    }

    fun registerHandler(hub: LauncherHub, handler: HubInputHandler) {
        handlers[hub] = handler
        if (_activeHub.value == hub) {
            handler.onHubActivated()
        }
    }

    fun registerAppDrawerHandler(handler: HubInputHandler) {
        appDrawerHandler = handler
    }

    fun setCanOpenCompanionAppDrawer(predicate: () -> Boolean) {
        canOpenCompanionAppDrawer = predicate
    }

    fun updateNavigationPreferences(
        l3Action: ShortcutSlotAction,
        r3Action: ShortcutSlotAction,
        reduceMotion: Boolean = reduceMotionEnabled
    ) {
        shortcutL3Action = l3Action
        shortcutR3Action = r3Action
        reduceMotionEnabled = reduceMotion
    }

    fun finishBootReveal() {
        _isBootRevealVisible.value = false
    }

    fun recordUserActivity() {
        val gen = ++backdropActivityGeneration
        if (_isBackdropIdleAtRest.value) {
            _isBackdropIdleAtRest.value = false
        }
        backdropIdleJob?.cancel()
        if (isBackdropStressHeld) {
            backdropIdleJob = null
            return
        }
        backdropIdleJob = scope.launch {
            delay(IDLE_BACKDROP_TIMEOUT_MS)
            if (!isBackdropStressHeld && backdropActivityGeneration == gen) {
                _isBackdropIdleAtRest.value = true
            }
        }
    }

    fun setBackdropStressHold(active: Boolean) {
        isBackdropStressHeld = active
        if (active) {
            backdropActivityGeneration++
            backdropIdleJob?.cancel()
            backdropIdleJob = null
            _isBackdropIdleAtRest.value = false
        } else {
            recordUserActivity()
        }
    }

    fun selectHub(hub: LauncherHub) {
        recordUserActivity()
        cancelLeftPagesMenu(silent = true)
        if (_activeHub.value == hub) {
            if (_isQuickPanelOpen.value) {
                setQuickPanelOpen(false)
            }
            return
        }
        keyboardController?.closeKeepingText()
        _isQuickPanelOpen.value = false
        if (!hasDualScreen && _appDrawerState.value.isOpen) {
            closeAppDrawer(silent = true)
        }
        _activeHub.value = hub
        haptics.tick()
        handlers[hub]?.onHubActivated()
    }

    // -------------------------------------------------------------------------
    // Left-Side 5-Page Cyber-Chamfered Menu (START or Left-Edge Swipe)
    // -------------------------------------------------------------------------

    fun openLeftPagesMenu() {
        recordUserActivity()
        menuConfirmJob?.cancel()
        menuConfirmJob = null
        if (_isQuickPanelOpen.value) {
            _isQuickPanelOpen.value = false
        }
        if (!hasDualScreen && _appDrawerState.value.isOpen) {
            closeAppDrawer(silent = true)
        }
        _leftPagesMenuState.value = LeftPagesMenuLogic.openAtActiveHub(
            activeHub = _activeHub.value,
            previous = _leftPagesMenuState.value
        )
        haptics.panelSlide(opening = true)
        _pagesMenuSoundEvents.tryEmit(LeftPagesMenuSoundEvent.STEP)
    }

    fun toggleLeftPagesMenu() {
        recordUserActivity()
        if (_leftPagesMenuState.value.isPresenting) {
            cancelLeftPagesMenu(silent = false)
        } else {
            openLeftPagesMenu()
        }
    }

    fun stepLeftPagesMenu(delta: Int) {
        val current = _leftPagesMenuState.value
        if (current.phase != LeftPagesMenuPhase.BROWSING) return
        val next = LeftPagesMenuLogic.computeSteppedState(
            currentState = current,
            activeHub = _activeHub.value,
            delta = delta
        )
        _leftPagesMenuState.value = next
        haptics.tick()
        _pagesMenuSoundEvents.tryEmit(LeftPagesMenuSoundEvent.STEP)
    }

    fun focusLeftPagesMenuHub(hub: LauncherHub) {
        val current = _leftPagesMenuState.value
        if (current.phase != LeftPagesMenuPhase.BROWSING || current.hoveredHub == hub) return
        _leftPagesMenuState.value = LeftPagesMenuLogic.computeFocusedState(current, hub)
        haptics.tick()
        _pagesMenuSoundEvents.tryEmit(LeftPagesMenuSoundEvent.STEP)
    }

    fun openLeftPagesMenuFromTouch() {
        openLeftPagesMenu()
    }

    fun selectHubFromLeftPagesMenuTouch(hub: LauncherHub) {
        val phase = _leftPagesMenuState.value.phase
        if (phase == LeftPagesMenuPhase.CONFIRMING || phase == LeftPagesMenuPhase.EXITING) return
        commitLeftPagesMenuHub(hub)
    }

    fun commitLeftPagesMenuImmediate() {
        val current = _leftPagesMenuState.value
        if (current.phase != LeftPagesMenuPhase.BROWSING) return
        commitLeftPagesMenuHub(current.hoveredHub)
    }

    fun cancelLeftPagesMenu(silent: Boolean = false) {
        val current = _leftPagesMenuState.value
        if (silent || reduceMotionEnabled) {
            menuConfirmJob?.cancel()
            menuConfirmJob = null
            val wasPresenting = current.isPresenting
            _leftPagesMenuState.value = LeftPagesMenuState(
                phase = LeftPagesMenuPhase.HIDDEN,
                hoveredHub = _activeHub.value,
                activeHubAtOpen = _activeHub.value,
                confirmGlowToken = current.confirmGlowToken,
                openGeneration = current.openGeneration,
                exitGeneration = current.exitGeneration
            )
            if (wasPresenting && !silent) {
                haptics.back()
                _pagesMenuSoundEvents.tryEmit(LeftPagesMenuSoundEvent.CANCEL)
            }
            return
        }

        if (current.phase == LeftPagesMenuPhase.HIDDEN || current.phase == LeftPagesMenuPhase.EXITING) {
            return
        }
        menuConfirmJob?.cancel()
        val exiting = LeftPagesMenuLogic.computeExitingState(
            currentState = current,
            restingHub = _activeHub.value
        )
        _leftPagesMenuState.value = exiting
        haptics.back()
        _pagesMenuSoundEvents.tryEmit(LeftPagesMenuSoundEvent.CANCEL)
        menuConfirmJob = scope.launch {
            delay(LeftPagesMenuLogic.EXIT_TOTAL_MS)
            val latest = _leftPagesMenuState.value
            if (latest.phase == LeftPagesMenuPhase.EXITING &&
                latest.exitGeneration == exiting.exitGeneration
            ) {
                _leftPagesMenuState.value = latest.copy(
                    phase = LeftPagesMenuPhase.HIDDEN,
                    hoveredHub = _activeHub.value,
                    activeHubAtOpen = _activeHub.value
                )
            }
        }
    }

    private fun commitLeftPagesMenuHub(target: LauncherHub) {
        menuConfirmJob?.cancel()
        menuConfirmJob = null
        keyboardController?.closeKeepingText()
        _isQuickPanelOpen.value = false
        if (!hasDualScreen && _appDrawerState.value.isOpen) {
            closeAppDrawer(silent = true)
        }

        val isChangingHub = _activeHub.value != target
        haptics.confirm()
        _pagesMenuSoundEvents.tryEmit(LeftPagesMenuSoundEvent.COMMIT)

        if (reduceMotionEnabled) {
            if (isChangingHub) {
                _activeHub.value = target
                handlers[target]?.onHubActivated()
            }
            val current = _leftPagesMenuState.value
            _leftPagesMenuState.value = LeftPagesMenuState(
                phase = LeftPagesMenuPhase.HIDDEN,
                hoveredHub = target,
                activeHubAtOpen = target,
                confirmGlowToken = current.confirmGlowToken + 1L,
                openGeneration = current.openGeneration,
                exitGeneration = current.exitGeneration
            )
            return
        }

        if (!isChangingHub) {
            val exiting = LeftPagesMenuLogic.computeExitingState(
                currentState = _leftPagesMenuState.value,
                restingHub = target
            )
            _leftPagesMenuState.value = exiting
            haptics.panelSlide(opening = false)
            menuConfirmJob = scope.launch {
                delay(LeftPagesMenuLogic.EXIT_TOTAL_MS)
                val afterExit = _leftPagesMenuState.value
                if (afterExit.phase == LeftPagesMenuPhase.EXITING &&
                    afterExit.exitGeneration == exiting.exitGeneration
                ) {
                    _leftPagesMenuState.value = afterExit.copy(
                        phase = LeftPagesMenuPhase.HIDDEN,
                        hoveredHub = _activeHub.value,
                        activeHubAtOpen = _activeHub.value
                    )
                }
            }
            return
        }

        val confirming = LeftPagesMenuLogic.computeConfirmingState(
            currentState = _leftPagesMenuState.value,
            targetHub = target
        )
        _leftPagesMenuState.value = confirming
        menuConfirmJob = scope.launch {
            // 1. Two distinct 220ms neon glow pulses (440ms total)
            delay(LeftPagesMenuLogic.CONFIRM_GLOW_MS)
            val afterPulse = _leftPagesMenuState.value
            if (afterPulse.phase != LeftPagesMenuPhase.CONFIRMING ||
                afterPulse.confirmGlowToken != confirming.confirmGlowToken
            ) {
                return@launch
            }

            // 2. Switch underlying hub right as the double-pulse completes and bars begin exiting left
            if (_activeHub.value != target) {
                _activeHub.value = target
                handlers[target]?.onHubActivated()
            }
            val exiting = LeftPagesMenuLogic.computeExitingState(
                currentState = afterPulse,
                restingHub = target
            )
            _leftPagesMenuState.value = exiting
            haptics.panelSlide(opening = false)

            // 3. Top-to-bottom 1-by-1 left exit cascade (620ms total)
            delay(LeftPagesMenuLogic.EXIT_TOTAL_MS)
            val afterExit = _leftPagesMenuState.value
            if (afterExit.phase == LeftPagesMenuPhase.EXITING &&
                afterExit.exitGeneration == exiting.exitGeneration
            ) {
                _leftPagesMenuState.value = afterExit.copy(
                    phase = LeftPagesMenuPhase.HIDDEN,
                    hoveredHub = _activeHub.value,
                    activeHubAtOpen = _activeHub.value
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Dedicated App Drawer
    // -------------------------------------------------------------------------

    fun openAppDrawer(): Boolean {
        recordUserActivity()
        if (_appDrawerState.value.isOpen) return true
        // In Dual Screen mode, Screen 2 App Drawer is strictly gated to launcher browsing mode.
        if (hasDualScreen && (!_isLauncherInForeground.value || !canOpenCompanionAppDrawer())) {
            haptics.boundaryThud()
            return false
        }
        cancelLeftPagesMenu(silent = true)
        if (!hasDualScreen) {
            _isQuickPanelOpen.value = false
            _isSearchOverlayOpen.value = false
        }
        keyboardController?.closeKeepingText()
        val nextGen = _appDrawerState.value.openGeneration + 1L
        _appDrawerState.value = AppDrawerPresentationState(
            isOpen = true,
            isInlineSearchActive = false,
            inlineSearchQuery = "",
            openGeneration = nextGen
        )
        appDrawerHandler?.onHubActivated()
        haptics.panelSlide(opening = true)
        return true
    }

    fun closeAppDrawer(silent: Boolean = false) {
        if (!_appDrawerState.value.isOpen) return
        keyboardController?.closeKeepingText()
        _appDrawerState.value = _appDrawerState.value.copy(
            isOpen = false,
            isInlineSearchActive = false,
            inlineSearchQuery = ""
        )
        if (!silent) {
            haptics.panelSlide(opening = false)
        }
    }

    fun toggleAppDrawer() {
        if (_appDrawerState.value.isOpen) {
            closeAppDrawer()
        } else {
            openAppDrawer()
        }
    }

    fun setAppDrawerInlineSearchActive(active: Boolean) {
        if (!_appDrawerState.value.isOpen) return
        if (!active) {
            keyboardController?.closeKeepingText()
        }
        _appDrawerState.value = _appDrawerState.value.copy(
            isInlineSearchActive = active,
            inlineSearchQuery = if (active) _appDrawerState.value.inlineSearchQuery else ""
        )
        haptics.tick()
    }

    fun updateAppDrawerInlineSearchQuery(query: String) {
        _appDrawerState.value = _appDrawerState.value.copy(
            isInlineSearchActive = true,
            inlineSearchQuery = query
        )
    }

    // -------------------------------------------------------------------------
    // Floating Right-Side Quick Settings Drawer (START)
    // -------------------------------------------------------------------------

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
        if (!inForeground && _appDrawerState.value.isOpen) {
            closeAppDrawer(silent = true)
        }
    }

    fun setQuickPanelOpen(open: Boolean) {
        recordUserActivity()
        if (_isQuickPanelOpen.value == open) return
        if (open) {
            cancelLeftPagesMenu(silent = true)
            if (!hasDualScreen && _appDrawerState.value.isOpen) {
                closeAppDrawer(silent = true)
            }
            _quickPanelFocusedIndex.value = 0
            quickPanelPreferredColumn = 0
            systemBridge.refreshStatus()
        }
        _isQuickPanelOpen.value = open
        haptics.panelSlide(opening = open)
    }

    fun toggleQuickPanel() = setQuickPanelOpen(!_isQuickPanelOpen.value)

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

    fun updateQuickPanelLibraryContext(context: QuickPanelLibraryContext) {
        if (_quickPanelLibraryContext.value == context) return
        _quickPanelLibraryContext.value = context
        val maxIdx = quickPanelMaxIndex()
        if (_quickPanelFocusedIndex.value > maxIdx) {
            _quickPanelFocusedIndex.value = maxIdx
        }
    }

    private fun quickPanelMaxIndex(): Int =
        QuickSettingsGridModel.flattened(
            activeHub = _activeHub.value,
            hasDualScreen = hasDualScreen,
            libraryContext = _quickPanelLibraryContext.value
        ).lastIndex.coerceAtLeast(0)

    fun openSearchOverlay() {
        recordUserActivity()
        cancelLeftPagesMenu(silent = true)
        _isQuickPanelOpen.value = false
        if (!hasDualScreen && _appDrawerState.value.isOpen) {
            closeAppDrawer(silent = true)
        }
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
        if (com.kvn92.arcds.data.model.StressTestSafetyGuard.shouldBlock("launch_ignition:${state.title}")) {
            return
        }
        keyboardController?.closeKeepingText()
        cancelLeftPagesMenu(silent = true)
        _isQuickPanelOpen.value = false
        _isSearchOverlayOpen.value = false
        closeAppDrawer(silent = true)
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
        cancelLeftPagesMenu(silent = true)
        _isQuickPanelOpen.value = false
        _isSearchOverlayOpen.value = false
        closeAppDrawer(silent = true)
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
        if (_onboardingState.value.isOpen) {
            deferredWhatsNewRequest = digest to initialTab
            return
        }
        cancelLeftPagesMenu(silent = true)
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

    fun updateVisiblePermissions(
        ids: List<LauncherPermissionId>,
        shizukuAutoGrantAvailable: Boolean = false
    ) {
        permissionsVisibleIds = ids
        permissionsShizukuAutoGrantAvailable = shizukuAutoGrantAvailable
        val minIdx = if (shizukuAutoGrantAvailable) -1 else 0
        val maxIdx = ids.size
        if (_permissionsChecklistFocusedIndex.value > maxIdx) {
            _permissionsChecklistFocusedIndex.value = maxIdx
        } else if (_permissionsChecklistFocusedIndex.value < minIdx) {
            _permissionsChecklistFocusedIndex.value = minIdx
        }
    }

    fun openPermissionsChecklist(firstRun: Boolean) {
        cancelLeftPagesMenu(silent = true)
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

    fun updateOnboardingContext(
        hasSecondaryDisplayHardware: Boolean,
        permissionIds: List<LauncherPermissionId>,
        shizukuAutoGrantAvailable: Boolean,
        hasRemovableSdCard: Boolean
    ) {
        onboardingVisiblePermissionIds = permissionIds
        onboardingContext = OnboardingContext(
            hasSecondaryDisplayHardware = hasSecondaryDisplayHardware,
            permissionsCount = permissionIds.size,
            shizukuAutoGrantAvailable = shizukuAutoGrantAvailable,
            hasRemovableSdCard = hasRemovableSdCard
        )
        val current = _onboardingState.value
        if (current.isOpen) {
            _onboardingState.value = ConsoleOnboardingNavigator.clampState(current, onboardingContext)
        }
    }

    fun openOnboardingWizard(
        firstRun: Boolean,
        initialFocusedDisplayChoice: Int = if (onboardingContext.hasSecondaryDisplayHardware) {
            ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX
        } else {
            ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX
        }
    ) {
        cancelLeftPagesMenu(silent = true)
        _isQuickPanelOpen.value = false
        _isSearchOverlayOpen.value = false
        _isPermissionsChecklistOpen.value = false
        _whatsNewDigest.value?.let { activeDigest ->
            deferredWhatsNewRequest = activeDigest to _whatsNewTab.value
            _whatsNewDigest.value = null
            _whatsNewLightboxIndex.value = null
        }
        onboardingInitialDisplayChoice = initialFocusedDisplayChoice
        _onboardingState.value = OnboardingUiState(
            isOpen = true,
            isFirstRun = firstRun,
            stepIndex = 0,
            focusedRowIndex = 0,
            autoScrapeOnFinish = true
        )
        systemBridge.refreshStatus()
        if (!firstRun) {
            haptics.panelSlide(opening = true)
        }
    }

    fun setOnboardingFocusedRow(index: Int) {
        val current = _onboardingState.value
        if (!current.isOpen) return
        val clamped = ConsoleOnboardingNavigator.clampFocus(current.currentStep, index, onboardingContext)
        if (clamped != current.focusedRowIndex) {
            _onboardingState.value = current.copy(focusedRowIndex = clamped)
        }
    }

    fun setOnboardingAutoScrapeOnFinish(enabled: Boolean) {
        val current = _onboardingState.value
        if (!current.isOpen) return
        _onboardingState.value = current.copy(autoScrapeOnFinish = enabled)
        haptics.tick()
    }

    fun toggleOnboardingAutoScrapeOnFinish() {
        val current = _onboardingState.value
        if (!current.isOpen) return
        _onboardingState.value = current.copy(autoScrapeOnFinish = !current.autoScrapeOnFinish)
        haptics.tick()
    }

    fun jumpToOnboardingStep(stepIndex: Int) {
        val current = _onboardingState.value
        if (!current.isOpen) return
        val next = ConsoleOnboardingNavigator.jumpToStep(
            state = current,
            targetStepIndex = stepIndex,
            context = onboardingContext,
            initialDisplayChoice = onboardingInitialDisplayChoice
        )
        if (next.stepIndex != current.stepIndex) {
            haptics.tick()
        }
        _onboardingState.value = next
    }

    fun advanceOnboardingStep() {
        val current = _onboardingState.value
        if (!current.isOpen) return
        if (current.isLastStep) {
            completeOnboardingWizard(skipped = false)
            return
        }
        val (next, moved) = ConsoleOnboardingNavigator.stepForward(
            state = current,
            context = onboardingContext,
            initialDisplayChoice = onboardingInitialDisplayChoice
        )
        if (moved) {
            haptics.confirm()
            _onboardingState.value = next
        }
    }

    fun retreatOnboardingStep() {
        val current = _onboardingState.value
        if (!current.isOpen) return
        val (next, moved) = ConsoleOnboardingNavigator.stepBackward(
            state = current,
            context = onboardingContext,
            initialDisplayChoice = onboardingInitialDisplayChoice
        )
        if (moved) {
            haptics.back()
            _onboardingState.value = next
        } else if (!current.isFirstRun) {
            haptics.back()
            completeOnboardingWizard(skipped = true)
        } else {
            val continueIdx = ConsoleOnboardingNavigator.continueIndex(current.currentStep, onboardingContext)
            _onboardingState.value = current.copy(focusedRowIndex = continueIdx)
            haptics.tick()
        }
    }

    fun completeOnboardingWizard(skipped: Boolean) {
        val current = _onboardingState.value
        if (!current.isOpen) return
        _onboardingState.value = current.copy(isOpen = false)
        if (skipped) {
            haptics.back()
        } else {
            haptics.confirm()
        }
        _onboardingFinishedEvents.tryEmit(
            OnboardingFinishedEvent(
                isFirstRun = current.isFirstRun,
                skipped = skipped,
                autoScrapeOnFinish = current.autoScrapeOnFinish
            )
        )
        val pendingWhatsNew = deferredWhatsNewRequest
        deferredWhatsNewRequest = null
        if (pendingWhatsNew != null) {
            showWhatsNew(pendingWhatsNew.first, pendingWhatsNew.second)
        }
    }

    fun requestOnboardingAction(action: OnboardingAction) {
        haptics.confirm()
        _onboardingActionRequests.tryEmit(action)
    }

    fun confirmOnboardingRow(step: OnboardingStep, rowIndex: Int) {
        val current = _onboardingState.value
        if (!current.isOpen) return
        if (rowIndex == ConsoleOnboardingNavigator.continueIndex(step, onboardingContext)) {
            advanceOnboardingStep()
            return
        }
        when (step) {
            OnboardingStep.PERMISSIONS_READINESS -> {
                if (rowIndex == ConsoleOnboardingNavigator.SHIZUKU_AUTO_GRANT_INDEX && onboardingContext.shizukuAutoGrantAvailable) {
                    requestOnboardingAction(OnboardingAction.RequestShizukuAutoGrant)
                } else if (rowIndex in onboardingVisiblePermissionIds.indices) {
                    requestOnboardingAction(OnboardingAction.RequestPermission(onboardingVisiblePermissionIds[rowIndex]))
                }
            }
            OnboardingStep.LIBRARY_STORAGE -> {
                when (rowIndex) {
                    ConsoleOnboardingNavigator.LIBRARY_PRIMARY_FOLDER_INDEX ->
                        requestOnboardingAction(OnboardingAction.PickPrimaryRomFolder)
                    ConsoleOnboardingNavigator.secondaryRomFolderRowIndex(onboardingContext) ->
                        requestOnboardingAction(OnboardingAction.PickSecondaryRomFolder)
                    ConsoleOnboardingNavigator.scanRomsRowIndex(onboardingContext) ->
                        requestOnboardingAction(OnboardingAction.ScanRomFolder)
                }
            }
            OnboardingStep.ARTWORK_MEDIA_SCRAPER -> {
                if (rowIndex == ConsoleOnboardingNavigator.MEDIA_AUTO_SCRAPE_INDEX) {
                    toggleOnboardingAutoScrapeOnFinish()
                } else {
                    haptics.confirm()
                    _onboardingRowConfirmRequests.tryEmit(step to rowIndex)
                }
            }
            OnboardingStep.SERVICES_IGNITION -> {
                when (rowIndex) {
                    ConsoleOnboardingNavigator.SERVICES_ROMM_INDEX ->
                        requestOnboardingAction(OnboardingAction.OpenRommLogin)
                    ConsoleOnboardingNavigator.SERVICES_RA_INDEX ->
                        requestOnboardingAction(OnboardingAction.OpenRaLogin)
                }
            }
            else -> {
                haptics.confirm()
                _onboardingRowConfirmRequests.tryEmit(step to rowIndex)
            }
        }
    }

    fun dispatchCommand(command: ControllerCommand, isRepeat: Boolean = false) {
        handleCommand(command, isRepeat = isRepeat)
    }

    private fun handleCommand(command: ControllerCommand, isRepeat: Boolean = false) {
        recordUserActivity()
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

        // 1. Full-screen system modals in visual z-order (Onboarding Wizard z=35f above What's New, Permissions, Search)
        if (_onboardingState.value.isOpen) {
            handleOnboardingCommand(command)
            return
        }

        val activeDigest = _whatsNewDigest.value
        if (activeDigest != null) {
            handleWhatsNewCommand(activeDigest, command)
            return
        }

        if (_isPermissionsChecklistOpen.value) {
            handlePermissionsChecklistCommand(command)
            return
        }

        if (_isSearchOverlayOpen.value) {
            handleSearchOverlayCommand(command)
            return
        }

        if (command == ControllerCommand.HOME) {
            haptics.confirm()
            requestHomeRestore("Virtual/Hardware Home")
            return
        }

        // 2. Single-Screen Bottom-Up App Drawer (owns full gamepad focus when open on Single Screen)
        if (!hasDualScreen && _appDrawerState.value.isOpen) {
            handleSingleScreenAppDrawerCommand(command, isRepeat)
            return
        }

        // 3. START Left-Side 5-Page Menu (Up/Down steps, A confirms, B/START cancels; blocks all other shortcuts while presenting)
        if (_leftPagesMenuState.value.isPresenting) {
            handleLeftPagesMenuCommand(command, isRepeat)
            return
        }

        // 4. Floating Right-Side Quick Settings Drawer (SELECT)
        if (_isQuickPanelOpen.value) {
            handleQuickPanelCommand(command, isRepeat)
            return
        }

        // 5. Active Hub Local Sub-Modals (Developer Diagnostics, Emulator Profiles, Action Drawers, Sort Picker, Guide)
        val activeHandler = handlers[_activeHub.value]
        if (activeHandler?.hasActiveLocalModal() == true) {
            when (command) {
                ControllerCommand.BACK -> {
                    if (activeHandler.onBack()) {
                        haptics.back()
                    }
                }
                ControllerCommand.TOGGLE_QUICK_PANEL -> {
                    if (!isRepeat) {
                        activeHandler.onBack()
                        openLeftPagesMenu()
                    }
                }
                ControllerCommand.SELECT -> {
                    if (!isRepeat) {
                        activeHandler.onBack()
                        toggleQuickPanel()
                    }
                }
                ControllerCommand.MOVE_UP,
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.CONFIRM -> {
                    activeHandler.onDirectionOrConfirm(command, isRepeat)
                }
                else -> {
                    activeHandler.onSecondaryAction(command, isRepeat)
                }
            }
            return
        }

        // 6. Normal Hub Browsing (and Dual-Screen mode where Screen 2 App Drawer is touch-only)
        when (command) {
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                if (!isRepeat) toggleLeftPagesMenu()
            }
            ControllerCommand.SELECT -> {
                if (!isRepeat) toggleQuickPanel()
            }
            ControllerCommand.TRIGGER_L2,
            ControllerCommand.TRIGGER_R2 -> {
                Unit
            }
            ControllerCommand.ACTION_X -> {
                if (!isRepeat) toggleAppDrawer()
            }
            ControllerCommand.HOLD_ACTION_X -> {
                if (!isRepeat) {
                    activeHandler?.onSecondaryAction(ControllerCommand.HOLD_ACTION_X, false)
                }
            }
            ControllerCommand.ACTION_Y -> {
                if (!isRepeat) {
                    if (_activeHub.value == LauncherHub.SETTINGS) {
                        activeHandler?.onSecondaryAction(ControllerCommand.ACTION_Y, false)
                    } else {
                        requestOpenSearch()
                    }
                }
            }
            ControllerCommand.HOLD_ACTION_Y -> {
                if (!isRepeat) {
                    activeHandler?.onSecondaryAction(ControllerCommand.HOLD_ACTION_Y, false)
                }
            }
            ControllerCommand.LEFT_STICK_CLICK -> {
                if (!isRepeat) {
                    dispatchShortcutSlot(shortcutL3Action, activeHandler)
                }
            }
            ControllerCommand.RIGHT_STICK_CLICK -> {
                if (!isRepeat) {
                    if (shouldCaptureRightStickFor3dBox() && is3dBoxRotatedFromFront) {
                        _box3dResetPulse.value = _box3dResetPulse.value + 1L
                        haptics.tick()
                    } else {
                        dispatchShortcutSlot(shortcutR3Action, activeHandler)
                    }
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> {
                if (activeHandler?.canScrollDescription() == true) {
                    _descriptionScrollEvents.tryEmit(-1)
                } else {
                    activeHandler?.onSecondaryAction(command, isRepeat)
                }
            }
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (activeHandler?.canScrollDescription() == true) {
                    _descriptionScrollEvents.tryEmit(1)
                } else {
                    activeHandler?.onSecondaryAction(command, isRepeat)
                }
            }
            ControllerCommand.PREV_HUB,
            ControllerCommand.NEXT_HUB -> {
                activeHandler?.onSecondaryAction(command, isRepeat)
            }
            ControllerCommand.BACK -> {
                if (!isRepeat && shouldCaptureRightStickFor3dBox() && is3dBoxRotatedFromFront) {
                    _box3dResetPulse.value = _box3dResetPulse.value + 1L
                    haptics.back()
                    return
                }
                val handledByHub = activeHandler?.onBack() == true
                if (handledByHub) {
                    haptics.back()
                } else if (!isRepeat) {
                    // Gentle boundary thud on every root page without leaving
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.CONFIRM -> {
                activeHandler?.onDirectionOrConfirm(command, isRepeat)
            }
            ControllerCommand.RIGHT_STICK_LEFT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                activeHandler?.onSecondaryAction(command, isRepeat)
            }
            ControllerCommand.HOME -> Unit
        }
    }

    private fun dispatchShortcutSlot(action: ShortcutSlotAction, handler: HubInputHandler?) {
        when (action) {
            ShortcutSlotAction.DISABLED -> Unit
            ShortcutSlotAction.GLOBAL_SEARCH -> requestOpenSearch()
            ShortcutSlotAction.SURPRISE_ME -> requestSurpriseMe()
            else -> {
                val handled = handler?.onShortcutSlotAction(action) == true
                if (!handled && action == ShortcutSlotAction.SMART_CONTEXT) {
                    requestSurpriseMe()
                } else if (!handled) {
                    haptics.boundaryThud()
                }
            }
        }
    }

    private fun handleLeftPagesMenuCommand(command: ControllerCommand, isRepeat: Boolean) {
        val currentPhase = _leftPagesMenuState.value.phase
        if (currentPhase == LeftPagesMenuPhase.CONFIRMING) {
            if (!isRepeat && (command == ControllerCommand.BACK || command == ControllerCommand.TOGGLE_QUICK_PANEL)) {
                cancelLeftPagesMenu(silent = false)
            }
            return
        }
        when (command) {
            ControllerCommand.MOVE_UP -> stepLeftPagesMenu(delta = -1)
            ControllerCommand.MOVE_DOWN -> stepLeftPagesMenu(delta = 1)
            ControllerCommand.CONFIRM -> {
                if (!isRepeat) commitLeftPagesMenuImmediate()
            }
            ControllerCommand.BACK,
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                if (!isRepeat) cancelLeftPagesMenu(silent = false)
            }
            // Strictly block L2/R2, Left/Right, SELECT, X, Y, L3, R3 until Left Pages Menu closes
            else -> Unit
        }
    }

    private fun handleSingleScreenAppDrawerCommand(command: ControllerCommand, isRepeat: Boolean) {
        val drawer = appDrawerHandler
        if (drawer?.hasActiveLocalModal() == true) {
            when (command) {
                ControllerCommand.BACK -> {
                    if (drawer.onBack()) haptics.back()
                }
                ControllerCommand.MOVE_UP,
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.CONFIRM -> drawer.onDirectionOrConfirm(command, isRepeat)
                else -> drawer.onSecondaryAction(command, isRepeat)
            }
            return
        }

        when (command) {
            ControllerCommand.ACTION_X -> {
                if (!isRepeat) closeAppDrawer()
            }
            ControllerCommand.HOLD_ACTION_X -> {
                if (!isRepeat) {
                    drawer?.onSecondaryAction(ControllerCommand.HOLD_ACTION_X, false)
                }
            }
            ControllerCommand.BACK -> {
                if (!isRepeat) {
                    if (_appDrawerState.value.isInlineSearchActive) {
                        setAppDrawerInlineSearchActive(false)
                    } else if (drawer?.onBack() == true) {
                        haptics.back()
                    } else {
                        closeAppDrawer()
                    }
                }
            }
            ControllerCommand.ACTION_Y -> {
                if (!isRepeat) {
                    setAppDrawerInlineSearchActive(!_appDrawerState.value.isInlineSearchActive)
                }
            }
            ControllerCommand.HOLD_ACTION_Y -> {
                if (!isRepeat) {
                    drawer?.onSecondaryAction(ControllerCommand.HOLD_ACTION_Y, false)
                }
            }
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                if (!isRepeat) {
                    closeAppDrawer(silent = true)
                    openLeftPagesMenu()
                }
            }
            ControllerCommand.SELECT -> {
                if (!isRepeat) {
                    closeAppDrawer(silent = true)
                    setQuickPanelOpen(true)
                }
            }
            ControllerCommand.TRIGGER_L2,
            ControllerCommand.TRIGGER_R2 -> Unit
            ControllerCommand.LEFT_STICK_CLICK -> {
                if (!isRepeat) {
                    val handled = drawer?.onShortcutSlotAction(shortcutL3Action) == true
                    if (!handled) haptics.boundaryThud()
                }
            }
            ControllerCommand.RIGHT_STICK_CLICK -> {
                if (!isRepeat) {
                    val handled = drawer?.onShortcutSlotAction(shortcutR3Action) == true
                    if (!handled) haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.CONFIRM -> {
                drawer?.onDirectionOrConfirm(command, isRepeat)
            }
            ControllerCommand.PREV_HUB,
            ControllerCommand.NEXT_HUB,
            ControllerCommand.RIGHT_STICK_UP,
            ControllerCommand.RIGHT_STICK_DOWN,
            ControllerCommand.RIGHT_STICK_LEFT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                drawer?.onSecondaryAction(command, isRepeat)
            }
            ControllerCommand.HOME -> Unit
        }
    }

    private fun handleWhatsNewCommand(activeDigest: ReleaseSummaryDigest, command: ControllerCommand) {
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
            ControllerCommand.RIGHT_STICK_UP -> _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_UP)
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_DOWN)
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_LEFT)
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> _whatsNewCommandEvents.tryEmit(ControllerCommand.MOVE_RIGHT)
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
            ControllerCommand.ACTION_X -> _whatsNewCommandEvents.tryEmit(ControllerCommand.ACTION_X)
            ControllerCommand.CONFIRM -> _whatsNewCommandEvents.tryEmit(ControllerCommand.CONFIRM)
            ControllerCommand.BACK,
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                haptics.back()
                dismissWhatsNew()
            }
            else -> Unit
        }
    }

    private fun handleSearchOverlayCommand(command: ControllerCommand) {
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
    }

    private fun handleQuickPanelCommand(command: ControllerCommand, isRepeat: Boolean = false) {
        when (command) {
            ControllerCommand.SELECT,
            ControllerCommand.BACK -> {
                if (!isRepeat) setQuickPanelOpen(false)
                return
            }
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                if (!isRepeat) {
                    setQuickPanelOpen(false)
                    openLeftPagesMenu()
                }
                return
            }
            ControllerCommand.ACTION_X -> {
                if (!isRepeat) {
                    setQuickPanelOpen(false)
                    toggleAppDrawer()
                }
                return
            }
            ControllerCommand.TRIGGER_L2,
            ControllerCommand.TRIGGER_R2 -> return
            else -> Unit
        }

        val rows = QuickSettingsGridModel.buildRows(
            activeHub = _activeHub.value,
            hasDualScreen = hasDualScreen,
            libraryContext = _quickPanelLibraryContext.value
        )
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
                    QuickSettingControl.VIEW_MODE -> {
                        _cycleQuickViewRequests.tryEmit(false)
                        haptics.tick()
                    }
                    QuickSettingControl.VIEW_DENSITY -> {
                        _cycleQuickDensityRequests.tryEmit(false)
                        haptics.tick()
                    }
                    QuickSettingControl.SORT_BY -> {
                        _cycleQuickSortRequests.tryEmit(false)
                        haptics.tick()
                    }
                    QuickSettingControl.THEME_MODE -> {
                        _cycleQuickThemeRequests.tryEmit(false)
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
                    QuickSettingControl.VIEW_MODE -> {
                        _cycleQuickViewRequests.tryEmit(true)
                        haptics.tick()
                    }
                    QuickSettingControl.VIEW_DENSITY -> {
                        _cycleQuickDensityRequests.tryEmit(true)
                        haptics.tick()
                    }
                    QuickSettingControl.SORT_BY -> {
                        _cycleQuickSortRequests.tryEmit(true)
                        haptics.tick()
                    }
                    QuickSettingControl.THEME_MODE -> {
                        _cycleQuickThemeRequests.tryEmit(true)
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
                    QuickSettingControl.VIEW_MODE -> _cycleQuickViewRequests.tryEmit(true)
                    QuickSettingControl.VIEW_DENSITY -> _cycleQuickDensityRequests.tryEmit(true)
                    QuickSettingControl.SORT_BY -> _cycleQuickSortRequests.tryEmit(true)
                    QuickSettingControl.THEME_MODE -> _cycleQuickThemeRequests.tryEmit(true)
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
                    QuickSettingControl.DEV_SHOW_ALL_CONSOLES -> _toggleDevShowAllConsolesRequests.tryEmit(Unit)
                    QuickSettingControl.ANDROID_SETTINGS -> {
                        setQuickPanelOpen(false)
                        systemBridge.openSystemSettings()
                    }
                }
            }
            else -> Unit
        }
    }

    private fun handleOnboardingCommand(command: ControllerCommand) {
        if (isOnboardingAuthModalOpenProvider()) {
            if (command == ControllerCommand.BACK) {
                onboardingAuthModalBackHandler?.invoke()
            } else {
                onboardingAuthModalCommandHandler?.invoke(command)
            }
            return
        }
        val state = _onboardingState.value
        val step = state.currentStep
        val minIdx = ConsoleOnboardingNavigator.minFocusIndex(step, onboardingContext)
        val maxIdx = ConsoleOnboardingNavigator.continueIndex(step, onboardingContext)
        val index = state.focusedRowIndex.coerceIn(minIdx, maxIdx)
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val (next, moved) = ConsoleOnboardingNavigator.moveFocusVertical(state, -1, onboardingContext)
                if (moved) {
                    haptics.tick()
                    _onboardingState.value = next
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                val (next, moved) = ConsoleOnboardingNavigator.moveFocusVertical(state, +1, onboardingContext)
                if (moved) {
                    haptics.tick()
                    _onboardingState.value = next
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.PREV_HUB -> {
                val (next, moved) = ConsoleOnboardingNavigator.stepBackward(
                    state = state,
                    context = onboardingContext,
                    initialDisplayChoice = onboardingInitialDisplayChoice
                )
                if (moved) {
                    haptics.back()
                    _onboardingState.value = next
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.NEXT_HUB -> {
                val (next, moved) = ConsoleOnboardingNavigator.stepForward(
                    state = state,
                    context = onboardingContext,
                    initialDisplayChoice = onboardingInitialDisplayChoice
                )
                if (moved) {
                    haptics.confirm()
                    _onboardingState.value = next
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> {
                if (step == OnboardingStep.ARTWORK_MEDIA_SCRAPER && index == ConsoleOnboardingNavigator.MEDIA_AUTO_SCRAPE_INDEX) {
                    toggleOnboardingAutoScrapeOnFinish()
                } else {
                    _onboardingStepDeltaRequests.tryEmit(step to (index to false))
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                if (step == OnboardingStep.ARTWORK_MEDIA_SCRAPER && index == ConsoleOnboardingNavigator.MEDIA_AUTO_SCRAPE_INDEX) {
                    toggleOnboardingAutoScrapeOnFinish()
                } else {
                    _onboardingStepDeltaRequests.tryEmit(step to (index to true))
                }
            }
            ControllerCommand.ACTION_Y -> {
                when (step) {
                    OnboardingStep.PERMISSIONS_READINESS -> {
                        if (onboardingContext.shizukuAutoGrantAvailable) {
                            requestOnboardingAction(OnboardingAction.RequestShizukuAutoGrant)
                        }
                    }
                    OnboardingStep.LIBRARY_STORAGE -> {
                        requestOnboardingAction(OnboardingAction.ScanRomFolder)
                    }
                    else -> Unit
                }
            }
            ControllerCommand.CONFIRM -> confirmOnboardingRow(step, index)
            ControllerCommand.BACK -> retreatOnboardingStep()
            ControllerCommand.SELECT -> completeOnboardingWizard(skipped = true)
            ControllerCommand.HOME -> {
                if (!state.isFirstRun) {
                    completeOnboardingWizard(skipped = true)
                    requestHomeRestore("Home from Onboarding")
                } else {
                    _onboardingState.value = state.copy(focusedRowIndex = maxIdx)
                    haptics.tick()
                }
            }
            else -> Unit
        }
    }

    private fun handlePermissionsChecklistCommand(command: ControllerCommand) {
        val minIdx = if (permissionsShizukuAutoGrantAvailable) -1 else 0
        val lastIdx = permissionsVisibleIds.size // last slot = Continue / Done button
        val index = _permissionsChecklistFocusedIndex.value.coerceIn(minIdx, lastIdx)
        val isFirstRun = _permissionsChecklistIsFirstRun.value
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val next = (index - 1).coerceAtLeast(minIdx)
                if (next == index) haptics.boundaryThud() else haptics.tick()
                _permissionsChecklistFocusedIndex.value = next
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                val next = (index + 1).coerceAtMost(lastIdx)
                if (next == index) haptics.boundaryThud() else haptics.tick()
                _permissionsChecklistFocusedIndex.value = next
            }
            ControllerCommand.ACTION_Y -> {
                if (permissionsShizukuAutoGrantAvailable) {
                    haptics.confirm()
                    _shizukuAutoGrantRequests.tryEmit(Unit)
                }
            }
            ControllerCommand.CONFIRM -> {
                if (index == -1 && permissionsShizukuAutoGrantAvailable) {
                    haptics.confirm()
                    _shizukuAutoGrantRequests.tryEmit(Unit)
                } else if (index in permissionsVisibleIds.indices) {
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

    companion object {
        const val IDLE_BACKDROP_TIMEOUT_MS: Long = 15_000L
    }
}
