package com.kvn92.androidfrontend.data.model

/**
 * Lifecycle phase of the START-triggered 5-Medallion Top Page Bar.
 */
enum class TopPageVisorPhase {
    HIDDEN,
    BROWSING,
    CONFIRMING
}

/**
 * Which step direction just pulsed in the Top Medallion Page Bar (Left/LT or Right/RT).
 */
enum class TriggerPulseSide {
    NONE,
    LEFT,
    RIGHT
}

/**
 * Immutable UI snapshot driving the 5-Medallion Spinning Top Page Bar.
 */
data class TopPageVisorState(
    val phase: TopPageVisorPhase = TopPageVisorPhase.HIDDEN,
    val hoveredHub: LauncherHub = LauncherHub.LIBRARY,
    val activeHubAtOpen: LauncherHub = LauncherHub.LIBRARY,
    val dwellDurationMs: Long = TopPageVisorLogic.DEFAULT_DWELL_MS,
    val countdownToken: Long = 0L,
    val triggerPulseSide: TriggerPulseSide = TriggerPulseSide.NONE,
    val triggerPulseToken: Long = 0L,
    val confirmSpinToken: Long = 0L,
    val isSameAsActiveHub: Boolean = false
) {
    val isVisible: Boolean
        get() = phase != TopPageVisorPhase.HIDDEN
}

/**
 * Pure-Kotlin state math for the START-triggered 5-Medallion Top Page Bar.
 */
object TopPageVisorLogic {
    const val DEFAULT_DWELL_MS: Long = 2_000L
    const val MIN_DWELL_MS: Long = 500L
    const val MAX_DWELL_MS: Long = 3_000L
    const val SAME_HUB_EXIT_DELAY_MS: Long = 600L
    const val CONFIRM_SPIN_MS: Long = 380L
    const val CONFIRM_GLOW_MS: Long = CONFIRM_SPIN_MS

    val DWELL_OPTIONS_MS: List<Long> = listOf(500L, 1_000L, 1_500L, 2_000L, 2_500L, 3_000L)

    fun sanitizeDwellMs(rawMs: Long): Long =
        rawMs.coerceIn(MIN_DWELL_MS, MAX_DWELL_MS)

    fun nextDwellMs(currentMs: Long, delta: Int): Long {
        val currentIdx = DWELL_OPTIONS_MS.indexOfFirst { it == currentMs }
            .takeIf { it >= 0 }
            ?: DWELL_OPTIONS_MS.indexOf(DEFAULT_DWELL_MS)
        val nextIdx = (currentIdx + delta).coerceIn(0, DWELL_OPTIONS_MS.lastIndex)
        return DWELL_OPTIONS_MS[nextIdx]
    }

    fun formatDwellLabel(ms: Long): String {
        val tenths = (sanitizeDwellMs(ms) + 50L) / 100L
        return "${tenths / 10}.${tenths % 10}s"
    }

    fun stepHub(current: LauncherHub, delta: Int): LauncherHub {
        val hubs = LauncherHub.entries
        val size = hubs.size
        val nextIndex = ((current.ordinal + delta) % size + size) % size
        return hubs[nextIndex]
    }

    fun openAtActiveHub(
        activeHub: LauncherHub,
        previous: TopPageVisorState = TopPageVisorState()
    ): TopPageVisorState = TopPageVisorState(
        phase = TopPageVisorPhase.BROWSING,
        hoveredHub = activeHub,
        activeHubAtOpen = activeHub,
        dwellDurationMs = 0L,
        countdownToken = previous.countdownToken + 1L,
        triggerPulseSide = TriggerPulseSide.NONE,
        triggerPulseToken = previous.triggerPulseToken,
        confirmSpinToken = previous.confirmSpinToken,
        isSameAsActiveHub = true
    )

    fun computeSteppedState(
        currentState: TopPageVisorState,
        activeHub: LauncherHub,
        delta: Int,
        configuredDwellMs: Long = 0L
    ): TopPageVisorState {
        val safeDelta = if (delta >= 0) 1 else -1
        val baseHub = if (currentState.phase == TopPageVisorPhase.HIDDEN) {
            activeHub
        } else {
            currentState.hoveredHub
        }
        val anchorHub = if (currentState.phase == TopPageVisorPhase.HIDDEN) {
            activeHub
        } else {
            currentState.activeHubAtOpen
        }
        val nextHub = stepHub(baseHub, safeDelta)
        val sameAsActive = nextHub == anchorHub
        return TopPageVisorState(
            phase = TopPageVisorPhase.BROWSING,
            hoveredHub = nextHub,
            activeHubAtOpen = anchorHub,
            dwellDurationMs = configuredDwellMs.coerceAtLeast(0L),
            countdownToken = currentState.countdownToken + 1L,
            triggerPulseSide = if (safeDelta < 0) TriggerPulseSide.LEFT else TriggerPulseSide.RIGHT,
            triggerPulseToken = currentState.triggerPulseToken + 1L,
            confirmSpinToken = currentState.confirmSpinToken,
            isSameAsActiveHub = sameAsActive
        )
    }

    fun computeConfirmingState(
        currentState: TopPageVisorState,
        targetHub: LauncherHub
    ): TopPageVisorState = currentState.copy(
        phase = TopPageVisorPhase.CONFIRMING,
        hoveredHub = targetHub,
        activeHubAtOpen = targetHub,
        confirmSpinToken = currentState.confirmSpinToken + 1L,
        isSameAsActiveHub = false
    )
}

/**
 * Customizable actions assignable to the L3 and R3 stick-click utility slots under Settings -> Controls.
 */
enum class ShortcutSlotAction(
    val label: String,
    val summary: String
) {
    SMART_CONTEXT(
        label = "Smart Context",
        summary = "Sort & Filter in game lists, Surprise Me on Library, Sync on RomM, Refresh on RA, Tab Action on Downloads, Quick Pin in App Drawer."
    ),
    BATCH_MULTI_SELECT(
        label = "Batch Multi-Select",
        summary = "Toggle multi-select batch mode in Library and RomM game lists (jumps to end on carousels)."
    ),
    SURPRISE_ME(
        label = "Surprise Me",
        summary = "Pick a random playable game from your local library."
    ),
    SORT_AND_FILTER(
        label = "Sort & Filter",
        summary = "Open the Quick Sort & Filter picker inside Library and RomM game lists."
    ),
    TOGGLE_FAVORITES_FILTER(
        label = "Toggle Favorites",
        summary = "Filter the active game list to favorites or open Favorites in Library."
    ),
    GLOBAL_SEARCH(
        label = "Unified Search",
        summary = "Open Unified Search across local games, RomM, and Android apps."
    ),
    JUMP_TOP_OR_BOTTOM(
        label = "Jump Start / End",
        summary = "Jump instantly between the first and last item in a list or carousel."
    ),
    DISABLED(
        label = "Disabled",
        summary = "Do nothing when this stick button is clicked."
    );

    fun cycle(delta: Int): ShortcutSlotAction {
        val values = entries
        val idx = ((ordinal + delta) % values.size + values.size) % values.size
        return values[idx]
    }

    companion object {
        fun fromStored(raw: String?, default: ShortcutSlotAction): ShortcutSlotAction =
            entries.firstOrNull { it.name == raw } ?: default
    }
}

/**
 * Presentation state of the dedicated App Drawer (SELECT).
 * Opens bottom-up full screen on Single Screen, or touch-only on Screen 2 in Dual Screen mode.
 */
data class AppDrawerPresentationState(
    val isOpen: Boolean = false,
    val isInlineSearchActive: Boolean = false,
    val inlineSearchQuery: String = "",
    val openGeneration: Long = 0L
)
