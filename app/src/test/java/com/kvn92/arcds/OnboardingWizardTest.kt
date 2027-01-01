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

        // Step 0: 6 presets + Continue
        assertEquals(ControllerLayoutPreset.entries.size, ConsoleOnboardingNavigator.continueIndex(OnboardingStep.WELCOME_CONTROLS, singleCtx))
        assertEquals(7, ConsoleOnboardingNavigator.rowCount(OnboardingStep.WELCOME_CONTROLS, singleCtx))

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
}
