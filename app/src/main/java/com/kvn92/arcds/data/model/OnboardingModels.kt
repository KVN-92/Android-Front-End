package com.kvn92.arcds.data.model

/**
 * Steps of the 7-step Console-OS first-run and replayable onboarding wizard.
 */
enum class OnboardingStep(
    val tabLabel: String,
    val headline: String,
    val subtitle: String
) {
    WELCOME_CONTROLS(
        tabLabel = "Controls",
        headline = "Welcome to ArcDS",
        subtitle = "Pick your button glyph style and face-button mapping. Feel live haptics and audio as you step."
    ),
    DISPLAY_TOPOLOGY(
        tabLabel = "Display",
        headline = "Choose Your Screen Mode",
        subtitle = "Run ArcDS across dual displays with a dedicated Screen 2 companion, or in streamlined single-screen landscape."
    ),
    PERMISSIONS_READINESS(
        tabLabel = "Access",
        headline = "Console Access & Readiness",
        subtitle = "Turn on storage, Home role, overlays, and battery access so folders, downloads, and dual-screen routing work smoothly."
    ),
    APPEARANCE_AMBIENCE(
        tabLabel = "Theme",
        headline = "Theme, Backdrop & Audio",
        subtitle = "Choose OLED, Dark, or Light polarity, live animated backdrops, motion preference, and tactile UI sound packs."
    ),
    LIBRARY_STORAGE(
        tabLabel = "Library",
        headline = "ROM Folders & Library Scan",
        subtitle = "Point ArcDS to your game folders and scan your collection to populate consoles right away."
    ),
    ARTWORK_MEDIA_SCRAPER(
        tabLabel = "Media",
        headline = "3D Boxes & Video Previews",
        subtitle = "Set default console and game views, prefer 3D box art, and enable LaunchBox video preview scraping."
    ),
    SERVICES_IGNITION(
        tabLabel = "Launch",
        headline = "Cloud, Trophies & Ignition",
        subtitle = "Optionally link RomM cloud sync and RetroAchievements, then enter your ArcDS library."
    )
}

/**
 * Hardware and runtime availability flags driving dynamic onboarding row indices.
 */
data class OnboardingContext(
    val hasSecondaryDisplayHardware: Boolean = false,
    val permissionsCount: Int = 0,
    val shizukuAutoGrantAvailable: Boolean = false,
    val hasRemovableSdCard: Boolean = false
)

/**
 * Observable UI state for the 7-step Console-OS Onboarding Wizard.
 */
data class OnboardingUiState(
    val isOpen: Boolean = false,
    val isFirstRun: Boolean = false,
    val stepIndex: Int = 0,
    val focusedRowIndex: Int = 0,
    val autoScrapeOnFinish: Boolean = true
) {
    val currentStep: OnboardingStep
        get() = OnboardingStep.entries[stepIndex.coerceIn(0, OnboardingStep.entries.lastIndex)]

    val isLastStep: Boolean
        get() = stepIndex >= OnboardingStep.entries.lastIndex
}

/**
 * One-shot action emitted by onboarding coordinator commands to be executed by Activity / SettingsViewModel.
 */
sealed interface OnboardingAction {
    data class RequestPermission(val id: LauncherPermissionId) : OnboardingAction
    data object RequestShizukuAutoGrant : OnboardingAction
    data object PickPrimaryRomFolder : OnboardingAction
    data object PickSecondaryRomFolder : OnboardingAction
    data object ScanRomFolder : OnboardingAction
    data object OpenRommLogin : OnboardingAction
    data object OpenRaLogin : OnboardingAction
}

/**
 * Completion event emitted when the user finishes or skips onboarding.
 */
data class OnboardingFinishedEvent(
    val isFirstRun: Boolean,
    val skipped: Boolean,
    val autoScrapeOnFinish: Boolean
)

/**
 * Pure-Kotlin navigation & focus slot resolver for the 7-step onboarding wizard.
 */
object ConsoleOnboardingNavigator {

    const val DISPLAY_DUAL_INDEX = 0
    const val DISPLAY_SINGLE_INDEX = 1
    const val DISPLAY_AUTO_INDEX = 2
    const val DISPLAY_SWAP_INDEX = 3

    const val APPEARANCE_THEME_INDEX = 0
    const val APPEARANCE_BACKGROUND_INDEX = 1
    const val APPEARANCE_MOTION_INDEX = 2
    const val APPEARANCE_SOUND_PACK_INDEX = 3

    const val LIBRARY_PRIMARY_FOLDER_INDEX = 0
    const val LIBRARY_SECONDARY_FOLDER_INDEX = 1

    const val MEDIA_CONSOLE_VIEW_INDEX = 0
    const val MEDIA_GAME_VIEW_INDEX = 1
    const val MEDIA_BOX_ART_INDEX = 2
    const val MEDIA_VIDEO_PREVIEW_INDEX = 3
    const val MEDIA_AUTO_SCRAPE_INDEX = 4

    const val SERVICES_ROMM_INDEX = 0
    const val SERVICES_RA_INDEX = 1

    const val SHIZUKU_AUTO_GRANT_INDEX = -1

    fun swapDisplaysRowIndex(context: OnboardingContext): Int =
        if (context.hasSecondaryDisplayHardware) DISPLAY_SWAP_INDEX else -1

    fun secondaryRomFolderRowIndex(context: OnboardingContext): Int =
        if (context.hasRemovableSdCard) LIBRARY_SECONDARY_FOLDER_INDEX else -1

    fun scanRomsRowIndex(context: OnboardingContext): Int =
        if (context.hasRemovableSdCard) 2 else 1

    fun minFocusIndex(step: OnboardingStep, context: OnboardingContext): Int = when (step) {
        OnboardingStep.PERMISSIONS_READINESS -> if (context.shizukuAutoGrantAvailable) SHIZUKU_AUTO_GRANT_INDEX else 0
        else -> 0
    }

    fun continueIndex(step: OnboardingStep, context: OnboardingContext): Int = when (step) {
        OnboardingStep.WELCOME_CONTROLS -> ControllerLayoutPreset.entries.size
        OnboardingStep.DISPLAY_TOPOLOGY -> if (context.hasSecondaryDisplayHardware) 4 else 3
        OnboardingStep.PERMISSIONS_READINESS -> context.permissionsCount.coerceAtLeast(0)
        OnboardingStep.APPEARANCE_AMBIENCE -> 4
        OnboardingStep.LIBRARY_STORAGE -> if (context.hasRemovableSdCard) 3 else 2
        OnboardingStep.ARTWORK_MEDIA_SCRAPER -> 5
        OnboardingStep.SERVICES_IGNITION -> 2
    }

    fun rowCount(step: OnboardingStep, context: OnboardingContext): Int =
        continueIndex(step, context) + 1

    fun clampFocus(step: OnboardingStep, index: Int, context: OnboardingContext): Int =
        index.coerceIn(minFocusIndex(step, context), continueIndex(step, context))

    fun initialFocusForStep(
        step: OnboardingStep,
        context: OnboardingContext,
        initialDisplayChoice: Int = if (context.hasSecondaryDisplayHardware) DISPLAY_DUAL_INDEX else DISPLAY_SINGLE_INDEX
    ): Int = when (step) {
        OnboardingStep.DISPLAY_TOPOLOGY -> clampFocus(step, initialDisplayChoice, context)
        OnboardingStep.PERMISSIONS_READINESS -> 0.coerceAtMost(continueIndex(step, context))
        else -> 0
    }

    fun moveFocusVertical(
        state: OnboardingUiState,
        delta: Int,
        context: OnboardingContext
    ): Pair<OnboardingUiState, Boolean> {
        val step = state.currentStep
        val minIdx = minFocusIndex(step, context)
        val maxIdx = continueIndex(step, context)
        val current = state.focusedRowIndex.coerceIn(minIdx, maxIdx)
        val target = (current + delta).coerceIn(minIdx, maxIdx)
        val moved = target != current
        return state.copy(focusedRowIndex = target) to moved
    }

    fun stepForward(
        state: OnboardingUiState,
        context: OnboardingContext,
        initialDisplayChoice: Int = if (context.hasSecondaryDisplayHardware) DISPLAY_DUAL_INDEX else DISPLAY_SINGLE_INDEX
    ): Pair<OnboardingUiState, Boolean> {
        val last = OnboardingStep.entries.lastIndex
        val currentStepIdx = state.stepIndex.coerceIn(0, last)
        if (currentStepIdx >= last) return state to false
        val nextStepIdx = currentStepIdx + 1
        val nextStep = OnboardingStep.entries[nextStepIdx]
        return state.copy(
            stepIndex = nextStepIdx,
            focusedRowIndex = initialFocusForStep(nextStep, context, initialDisplayChoice)
        ) to true
    }

    fun stepBackward(
        state: OnboardingUiState,
        context: OnboardingContext,
        initialDisplayChoice: Int = if (context.hasSecondaryDisplayHardware) DISPLAY_DUAL_INDEX else DISPLAY_SINGLE_INDEX
    ): Pair<OnboardingUiState, Boolean> {
        val currentStepIdx = state.stepIndex.coerceIn(0, OnboardingStep.entries.lastIndex)
        if (currentStepIdx <= 0) return state to false
        val prevStepIdx = currentStepIdx - 1
        val prevStep = OnboardingStep.entries[prevStepIdx]
        return state.copy(
            stepIndex = prevStepIdx,
            focusedRowIndex = initialFocusForStep(prevStep, context, initialDisplayChoice)
        ) to true
    }

    fun jumpToStep(
        state: OnboardingUiState,
        targetStepIndex: Int,
        context: OnboardingContext,
        initialDisplayChoice: Int = if (context.hasSecondaryDisplayHardware) DISPLAY_DUAL_INDEX else DISPLAY_SINGLE_INDEX
    ): OnboardingUiState {
        val clampedStepIdx = targetStepIndex.coerceIn(0, OnboardingStep.entries.lastIndex)
        val targetStep = OnboardingStep.entries[clampedStepIdx]
        return state.copy(
            stepIndex = clampedStepIdx,
            focusedRowIndex = initialFocusForStep(targetStep, context, initialDisplayChoice)
        )
    }

    fun clampState(state: OnboardingUiState, context: OnboardingContext): OnboardingUiState {
        val clampedStepIdx = state.stepIndex.coerceIn(0, OnboardingStep.entries.lastIndex)
        val step = OnboardingStep.entries[clampedStepIdx]
        return state.copy(
            stepIndex = clampedStepIdx,
            focusedRowIndex = clampFocus(step, state.focusedRowIndex, context)
        )
    }
}
