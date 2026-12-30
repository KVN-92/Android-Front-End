package com.kvn92.arcds.data.model

/**
 * Lifecycle phase of the START / left-swipe Left-Side 5-Page Menu.
 */
enum class LeftPagesMenuPhase {
    HIDDEN,
    BROWSING,
    CONFIRMING
}

/**
 * Immutable UI snapshot driving the Left-Side 5-Page Cyber-Chamfered Menu.
 */
data class LeftPagesMenuState(
    val phase: LeftPagesMenuPhase = LeftPagesMenuPhase.HIDDEN,
    val hoveredHub: LauncherHub = LauncherHub.LIBRARY,
    val activeHubAtOpen: LauncherHub = LauncherHub.LIBRARY,
    val confirmGlowToken: Long = 0L
) {
    val isVisible: Boolean
        get() = phase != LeftPagesMenuPhase.HIDDEN

    val isSameAsActiveHub: Boolean
        get() = hoveredHub == activeHubAtOpen
}

/**
 * Pure-Kotlin state math and Neon Cyber accent palette for the Left-Side 5-Page Menu.
 */
object LeftPagesMenuLogic {
    const val CONFIRM_GLOW_MS: Long = 220L

    val ORDERED_HUBS: List<LauncherHub> = listOf(
        LauncherHub.LIBRARY,
        LauncherHub.ROMM,
        LauncherHub.RETRO_ACHIEVEMENTS,
        LauncherHub.DOWNLOADS,
        LauncherHub.SETTINGS
    )

    fun neonAccentArgb(hub: LauncherHub): Long = when (hub) {
        LauncherHub.LIBRARY -> 0xFF00E5FFL
        LauncherHub.ROMM -> 0xFFFF2A85L
        LauncherHub.RETRO_ACHIEVEMENTS -> 0xFFFFB300L
        LauncherHub.DOWNLOADS -> 0xFF00E676L
        LauncherHub.SETTINGS -> 0xFF9D4EDDL
    }

    fun neonSecondaryAccentArgb(hub: LauncherHub): Long = when (hub) {
        LauncherHub.LIBRARY -> 0xFF38F2FFL
        LauncherHub.ROMM -> 0xFFFF6CA8L
        LauncherHub.RETRO_ACHIEVEMENTS -> 0xFFFFCE4DL
        LauncherHub.DOWNLOADS -> 0xFF5AF2A3L
        LauncherHub.SETTINGS -> 0xFFC084FCL
    }

    fun stepHub(current: LauncherHub, delta: Int): LauncherHub {
        val hubs = ORDERED_HUBS
        val size = hubs.size
        val currentIdx = hubs.indexOf(current).coerceAtLeast(0)
        val nextIndex = ((currentIdx + delta) % size + size) % size
        return hubs[nextIndex]
    }

    fun openAtActiveHub(
        activeHub: LauncherHub,
        previous: LeftPagesMenuState = LeftPagesMenuState()
    ): LeftPagesMenuState = LeftPagesMenuState(
        phase = LeftPagesMenuPhase.BROWSING,
        hoveredHub = activeHub,
        activeHubAtOpen = activeHub,
        confirmGlowToken = previous.confirmGlowToken
    )

    fun computeSteppedState(
        currentState: LeftPagesMenuState,
        activeHub: LauncherHub,
        delta: Int
    ): LeftPagesMenuState {
        val safeDelta = if (delta >= 0) 1 else -1
        val baseHub = if (currentState.phase == LeftPagesMenuPhase.HIDDEN) {
            activeHub
        } else {
            currentState.hoveredHub
        }
        val anchorHub = if (currentState.phase == LeftPagesMenuPhase.HIDDEN) {
            activeHub
        } else {
            currentState.activeHubAtOpen
        }
        val nextHub = stepHub(baseHub, safeDelta)
        return LeftPagesMenuState(
            phase = LeftPagesMenuPhase.BROWSING,
            hoveredHub = nextHub,
            activeHubAtOpen = anchorHub,
            confirmGlowToken = currentState.confirmGlowToken
        )
    }

    fun computeFocusedState(
        currentState: LeftPagesMenuState,
        targetHub: LauncherHub
    ): LeftPagesMenuState {
        if (currentState.phase != LeftPagesMenuPhase.BROWSING || currentState.hoveredHub == targetHub) {
            return currentState
        }
        return currentState.copy(hoveredHub = targetHub)
    }

    fun computeConfirmingState(
        currentState: LeftPagesMenuState,
        targetHub: LauncherHub
    ): LeftPagesMenuState = currentState.copy(
        phase = LeftPagesMenuPhase.CONFIRMING,
        hoveredHub = targetHub,
        activeHubAtOpen = targetHub,
        confirmGlowToken = currentState.confirmGlowToken + 1L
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
 * Presentation state of the dedicated App Drawer.
 * Opens bottom-up full screen on Single Screen, or touch-only on Screen 2 in Dual Screen mode.
 */
data class AppDrawerPresentationState(
    val isOpen: Boolean = false,
    val isInlineSearchActive: Boolean = false,
    val inlineSearchQuery: String = "",
    val openGeneration: Long = 0L
)
