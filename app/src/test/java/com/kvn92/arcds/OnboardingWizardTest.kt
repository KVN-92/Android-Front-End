package com.kvn92.arcds

import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.ConsoleOnboardingNavigator
import com.kvn92.arcds.data.model.ControllerLayoutPreset
import com.kvn92.arcds.data.model.OnboardingContext
import com.kvn92.arcds.data.model.OnboardingStep
import com.kvn92.arcds.data.model.OnboardingUiState
import com.kvn92.arcds.viewmodel.SettingsControlKind
import com.kvn92.arcds.viewmodel.SettingsPresentationBuilder
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingWizardTest {

    @Test
    fun sevenStepsAreOrderedAndPopulated() {
        assertEquals(
            listOf(
                OnboardingStep.WELCOME_CONTROLS,
                OnboardingStep.DISPLAY_TOPOLOGY,
                OnboardingStep.PERMISSIONS_READINESS,
                OnboardingStep.APPEARANCE_AMBIENCE,
                OnboardingStep.LIBRARY_STORAGE,
                OnboardingStep.ARTWORK_MEDIA_SCRAPER,
                OnboardingStep.SERVICES_IGNITION
            ),
            OnboardingStep.entries
        )
        assertTrue(OnboardingStep.entries.all { it.tabLabel.isNotBlank() && it.headline.isNotBlank() && it.subtitle.isNotBlank() })
    }

    @Test
    fun navigatorComputesDynamicRowCountsAndDefaultDisplayChoice() {
        val singleCtx = OnboardingContext(
            hasSecondaryDisplayHardware = false,
            permissionsCount = 6,
            shizukuAutoGrantAvailable = false,
            hasRemovableSdCard = false
        )
        val dualCtx = OnboardingContext(
            hasSecondaryDisplayHardware = true,
            permissionsCount = 8,
            shizukuAutoGrantAvailable = true,
            hasRemovableSdCard = true
        )

        // Step 0: 5 presets (AYN, Nintendo, Xbox, PlayStation, Xbox Icons A-Right) + Continue
        assertEquals(5, ControllerLayoutPreset.entries.size)
        assertEquals(ControllerLayoutPreset.entries.size, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.WELCOME_CONTROLS, singleCtx))
        assertEquals(6, ConsoleOnboardingNavigator.rowCount(OnboardingStep.WELCOME_CONTROLS, singleCtx))

        // Step 1: Display topology adapts Swap row & initial focus
        assertEquals(3, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.DISPLAY_TOPOLOGY, singleCtx))
        assertEquals(4, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.DISPLAY_TOPOLOGY, dualCtx))
        assertEquals(-1, ConsoleOnboardingNavigator.swapDisplaysRowIndex(singleCtx))
        assertEquals(3, ConsoleOnboardingNavigator.swapDisplaysRowIndex(dualCtx))
        assertEquals(
            ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX,
            ConsoleOnboardingNavigator.initialFocusForStep(OnboardingStep.DISPLAY_TOPOLOGY, singleCtx)
        )
        assertEquals(
            ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX,
            ConsoleOnboardingNavigator.initialFocusForStep(OnboardingStep.DISPLAY_TOPOLOGY, dualCtx)
        )

        // Step 2: Permissions min index & Shizuku auto-grant slot
        assertEquals(0, ConsoleOnboardingNavigator.minFocusIndex(OnboardingStep.PERMISSIONS_READINESS, singleCtx))
        assertEquals(-1, ConsoleOnboardingNavigator.minFocusIndex(OnboardingStep.PERMISSIONS_READINESS, dualCtx))
        assertEquals(6, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.PERMISSIONS_READINESS, singleCtx))
        assertEquals(8, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.PERMISSIONS_READINESS, dualCtx))

        // Step 4: Library storage adapts SD card row
        assertEquals(2, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.LIBRARY_STORAGE, singleCtx))
        assertEquals(-1, ConsoleOnboardingNavigator.secondaryRomFolderRowIndex(singleCtx))
        assertEquals(1, ConsoleOnboardingNavigator.scanRomsRowIndex(singleCtx))
        assertEquals(3, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.LIBRARY_STORAGE, dualCtx))
        assertEquals(1, ConsoleOnboardingNavigator.secondaryRomFolderRowIndex(dualCtx))
        assertEquals(2, ConsoleOnboardingNavigator.scanRomsRowIndex(dualCtx))

        // Step 5 & Step 6 fixed counts
        assertEquals(5, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.ARTWORK_MEDIA_SCRAPER, dualCtx))
        assertEquals(2, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.SERVICES_IGNITION, dualCtx))
    }

    @Test
    fun steppingVerticalAndBetweenStepsClampsCleanly() {
        val ctx = OnboardingContext(
            hasSecondaryDisplayHardware = true,
            permissionsCount = 4,
            shizukuAutoGrantAvailable = true,
            hasRemovableSdCard = false
        )
        var state = OnboardingUiState(isOpen = true, isFirstRun = true, stepIndex = 0, focusedRowIndex = 0)

        // Cannot step backward from step 0
        val (sameBack, movedBack) = ConsoleOnboardingNavigator.stepBackward(state, ctx)
        assertFalse(movedBack)
        assertEquals(0, sameBack.stepIndex)

        // Boundary thud moving up from 0 on step 0
        val (sameUp, movedUp) = ConsoleOnboardingNavigator.moveFocusVertical(state, -1, ctx)
        assertFalse(movedUp)
        assertEquals(0, sameUp.focusedRowIndex)

        // Step forward to DISPLAY_TOPOLOGY -> focuses Dual-Screen (0)
        val (step1, movedFwd) = ConsoleOnboardingNavigator.stepForward(state, ctx)
        assertTrue(movedFwd)
        assertEquals(1, step1.stepIndex)
        assertEquals(ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX, step1.focusedRowIndex)

        // Jump to PERMISSIONS_READINESS and verify -1 Shizuku slot is reachable
        state = ConsoleOnboardingNavigator.jumpToStep(step1, OnboardingStep.PERMISSIONS_READINESS.ordinal, ctx)
        assertEquals(0, state.focusedRowIndex)
        val (atShizuku, movedToShizuku) = ConsoleOnboardingNavigator.moveFocusVertical(state, -1, ctx)
        assertTrue(movedToShizuku)
        assertEquals(-1, atShizuku.focusedRowIndex)

        // Clamp when Shizuku disappears
        val clamped = ConsoleOnboardingNavigator.clampState(
            atShizuku,
            ctx.copy(shizukuAutoGrantAvailable = false, permissionsCount = 2)
        )
        assertEquals(0, clamped.focusedRowIndex)

        // Walk to final step and verify cannot step past last step
        val last = ConsoleOnboardingNavigator.jumpToStep(clamped, 99, ctx)
        assertEquals(OnboardingStep.SERVICES_IGNITION.ordinal, last.stepIndex)
        assertTrue(last.isLastStep)
        val (_, movedPastEnd) = ConsoleOnboardingNavigator.stepForward(last, ctx)
        assertFalse(movedPastEnd)
    }

    @Test
    fun settingsPresentationBuildsOnboardingWizardRowBadgeAndHighlight() {
        val fresh = SettingsPresentationBuilder.buildRow(
            SettingsRow.ONBOARDING_WIZARD,
            SettingsUiState(preferences = LauncherPreferences(onboardingCompleted = false))
        )
        val freshControl = fresh.control as SettingsControlKind.ModalOrAction
        assertEquals("7 Steps", freshControl.badgeLabel)
        assertTrue(freshControl.isHighlighted)

        val done = SettingsPresentationBuilder.buildRow(
            SettingsRow.ONBOARDING_WIZARD,
            SettingsUiState(preferences = LauncherPreferences(onboardingCompleted = true))
        )
        val doneControl = done.control as SettingsControlKind.ModalOrAction
        assertEquals("7 Steps", doneControl.badgeLabel)
        assertFalse(doneControl.isHighlighted)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun onboardingDefersWhatsNewAndReceivesAllControllerCommands() = kotlinx.coroutines.test.runTest {
        val context = android.content.ContextWrapper(null)
        val inputRouter = com.kvn92.arcds.core.input.ControllerInputRouter(clockMs = { 100L })
        val haptics = com.kvn92.arcds.core.input.HapticFeedbackController(context)
        val bridge = com.kvn92.arcds.core.system.AndroidSystemBridge(context)
        val scope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)
        )
        try {
            val coordinator = com.kvn92.arcds.viewmodel.LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = scope
            )
            // Simulate post-update cold launch: Onboarding opens, then What's New fires right after
            coordinator.openOnboardingWizard(firstRun = true)
            val digest = com.kvn92.arcds.core.system.ReleaseSummaryDigest(
                currentVersionTag = "v0.1.0-alpha.85",
                previousVersionTag = "v0.1.0-alpha.84",
                dateText = "2027-01-01",
                includedVersionCount = 1,
                isPostUpdate = true,
                overviewLine = "Bookshelf, Pinpoint Stress Test & Onboarding fixes",
                addedCount = 3,
                improvedCount = 2,
                fixedCount = 2,
                removedCount = 1,
                highlights = emptyList(),
                allEntries = emptyList(),
                historySections = emptyList()
            )
            coordinator.showWhatsNew(digest)

            // What's New MUST be deferred while Onboarding is open (never hidden underneath stealing input!)
            assertTrue(coordinator.onboardingState.value.isOpen)
            assertEquals(null, coordinator.whatsNewDigest.value)

            // Controller D-Pad Down moves focus inside Onboarding Step 1
            coordinator.dispatchCommand(com.kvn92.arcds.core.input.ControllerCommand.MOVE_DOWN)
            assertEquals(1, coordinator.onboardingState.value.focusedRowIndex)
            coordinator.dispatchCommand(com.kvn92.arcds.core.input.ControllerCommand.MOVE_DOWN)
            assertEquals(2, coordinator.onboardingState.value.focusedRowIndex)

            // RB advances to Step 2 (Display), LB returns to Step 1 (Controls)
            coordinator.dispatchCommand(com.kvn92.arcds.core.input.ControllerCommand.NEXT_HUB)
            assertEquals(1, coordinator.onboardingState.value.stepIndex)
            coordinator.dispatchCommand(com.kvn92.arcds.core.input.ControllerCommand.PREV_HUB)
            assertEquals(0, coordinator.onboardingState.value.stepIndex)

            // SELECT skips/closes Onboarding and automatically surfaces the deferred What's New digest
            coordinator.dispatchCommand(com.kvn92.arcds.core.input.ControllerCommand.SELECT)
            assertFalse(coordinator.onboardingState.value.isOpen)
            assertEquals(digest, coordinator.whatsNewDigest.value)
        } finally {
            scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        }
    }
}
