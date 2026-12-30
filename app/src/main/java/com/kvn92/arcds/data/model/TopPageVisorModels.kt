package com.kvn92.arcds.data.model

import kotlin.math.PI
import kotlin.math.sin

/**
 * Lifecycle phase of the START / left-swipe Left-Side 5-Page Menu.
 */
enum class LeftPagesMenuPhase {
    HIDDEN,
    BROWSING,
    CONFIRMING,
    EXITING
}

/**
 * Immutable UI snapshot driving the Left-Side 5-Page Squared 3D Menu.
 */
data class LeftPagesMenuState(
    val phase: LeftPagesMenuPhase = LeftPagesMenuPhase.HIDDEN,
    val hoveredHub: LauncherHub = LauncherHub.LIBRARY,
    val activeHubAtOpen: LauncherHub = LauncherHub.LIBRARY,
    val confirmGlowToken: Long = 0L,
    val openGeneration: Long = 0L,
    val exitGeneration: Long = 0L
) {
    /** True whenever the menu overlay should remain mounted (including 1-by-1 left exit). */
    val isVisible: Boolean
        get() = phase != LeftPagesMenuPhase.HIDDEN

    /** True while the menu is actively open or running confirmation chase/flash (drives blur & HUD visibility). */
    val isPresenting: Boolean
        get() = phase == LeftPagesMenuPhase.BROWSING || phase == LeftPagesMenuPhase.CONFIRMING

    val isSameAsActiveHub: Boolean
        get() = hoveredHub == activeHubAtOpen
}

/**
 * Pure-Kotlin state math, timing constants, and Neon Cyber accent palette for the Left-Side 5-Page Menu.
 */
object LeftPagesMenuLogic {
    const val ITEM_STAGGER_MS: Long = 100L
    const val ITEM_SLIDE_MS: Long = 220L
    const val INTRO_TOTAL_MS: Long = 620L
    const val EXIT_TOTAL_MS: Long = 620L

    /** Fast 260ms neon comet perimeter lap around the selected page bar. */
    const val CONFIRM_BORDER_CHASE_MS: Long = 260L
    /** Crisp 120ms bright end flash after the border light completes its lap. */
    const val CONFIRM_END_FLASH_MS: Long = 120L
    /** Total confirmation choreography duration before the 1-by-1 left exit cascade starts. */
    const val CONFIRM_GLOW_MS: Long = CONFIRM_BORDER_CHASE_MS + CONFIRM_END_FLASH_MS

    /** Normalized split point (`~0.6842f`) where the 260ms border chase hands off to the 120ms end flash. */
    val CONFIRM_CHASE_SPLIT: Float = CONFIRM_BORDER_CHASE_MS.toFloat() / CONFIRM_GLOW_MS.toFloat()

    val ORDERED_HUBS: List<LauncherHub> = listOf(
        LauncherHub.LIBRARY,
        LauncherHub.ROMM,
        LauncherHub.RETRO_ACHIEVEMENTS,
        LauncherHub.DOWNLOADS,
        LauncherHub.SETTINGS
    )

    /**
     * Maps normalized confirmation progress `0f..1f` across [CONFIRM_GLOW_MS] (`380ms`) into
     * `0f..1f` perimeter lap progress during the first `260ms`, clamping at `1f` during the end flash.
     */
    fun borderChaseProgress(progress: Float): Float {
        val clamped = progress.coerceIn(0f, 1f)
        return (clamped / CONFIRM_CHASE_SPLIT).coerceIn(0f, 1f)
    }

    /**
     * Maps normalized confirmation progress `0f..1f` across [CONFIRM_GLOW_MS] (`380ms`) into
     * `0f` during the `260ms` border light chase, followed by a crisp `0 -> 1 -> 0` bright end flash
     * across the final `120ms`.
     */
    fun endFlashIntensity(progress: Float): Float {
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= CONFIRM_CHASE_SPLIT) return 0f
        val flashFraction = ((clamped - CONFIRM_CHASE_SPLIT) / (1f - CONFIRM_CHASE_SPLIT)).coerceIn(0f, 1f)
        return sin(flashFraction * PI.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Per-item top-to-bottom stagger delay (`0ms, 100ms, 200ms, 300ms, 400ms`) for both intro and outro.
     */
    fun staggerDelayMsForIndex(index: Int): Long =
        index.coerceIn(0, ORDERED_HUBS.lastIndex) * ITEM_STAGGER_MS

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
        confirmGlowToken = previous.confirmGlowToken,
        openGeneration = previous.openGeneration + 1L,
        exitGeneration = previous.exitGeneration
    )

    fun computeSteppedState(
        currentState: LeftPagesMenuState,
        activeHub: LauncherHub,
        delta: Int
    ): LeftPagesMenuState {
        val safeDelta = if (delta >= 0) 1 else -1
        val baseHub = if (currentState.phase == LeftPagesMenuPhase.HIDDEN ||
            currentState.phase == LeftPagesMenuPhase.EXITING
        ) {
            activeHub
        } else {
            currentState.hoveredHub
        }
        val anchorHub = if (currentState.phase == LeftPagesMenuPhase.HIDDEN ||
            currentState.phase == LeftPagesMenuPhase.EXITING
        ) {
            activeHub
        } else {
            currentState.activeHubAtOpen
        }
        val nextHub = stepHub(baseHub, safeDelta)
        return LeftPagesMenuState(
            phase = LeftPagesMenuPhase.BROWSING,
            hoveredHub = nextHub,
            activeHubAtOpen = anchorHub,
            confirmGlowToken = currentState.confirmGlowToken,
            openGeneration = currentState.openGeneration.coerceAtLeast(1L),
            exitGeneration = currentState.exitGeneration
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
        confirmGlowToken = currentState.confirmGlowToken + 1L
    )

    fun computeExitingState(
        currentState: LeftPagesMenuState,
        restingHub: LauncherHub = currentState.hoveredHub
    ): LeftPagesMenuState = currentState.copy(
        phase = LeftPagesMenuPhase.EXITING,
        hoveredHub = restingHub,
        activeHubAtOpen = restingHub,
        exitGeneration = currentState.exitGeneration + 1L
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
