package com.kvn92.androidfrontend

import android.content.ContextWrapper
import com.kvn92.androidfrontend.data.model.CompanionSurfaceMode
import com.kvn92.androidfrontend.data.model.CompanionSurfaceModeResolver
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.data.model.ArcDsBrand
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.GameQuickDrawerRow
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.ShortcutSlotAction
import com.kvn92.androidfrontend.data.model.TopPageVisorLogic
import com.kvn92.androidfrontend.data.model.TopPageVisorPhase
import com.kvn92.androidfrontend.data.model.TopPageVisorState
import com.kvn92.androidfrontend.data.model.TriggerPulseSide
import com.kvn92.androidfrontend.data.model.buildGameQuickDrawerRows
import com.kvn92.androidfrontend.viewmodel.HubInputHandler
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import com.kvn92.androidfrontend.viewmodel.QuickSettingControl
import com.kvn92.androidfrontend.viewmodel.QuickSettingsGridModel
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TopPageVisorAppDrawerAndArcDsTest {

    @Test
    fun arcDsBrand_constantsAndFilenamesAreConsistent() {
        assertEquals("ArcDS", ArcDsBrand.APP_NAME)
        assertEquals("Handheld OS", ArcDsBrand.TAGLINE)
        assertEquals("arcds", ArcDsBrand.FILE_PREFIX)
        assertTrue(ArcDsBrand.backupFileName("20260101").startsWith("arcds_backup_"))
        assertTrue(ArcDsBrand.diagnosticReportFileName("20260101").startsWith("arcds_diagnostics_"))
    }

    @Test
    fun launcherHub_containsFivePagesWithSeamlessWrapAndLegacyAppsMigration() {
        assertEquals(5, LauncherHub.entries.size)
        assertEquals(LauncherHub.SETTINGS, LauncherHub.LIBRARY.previous())
        assertEquals(LauncherHub.LIBRARY, LauncherHub.SETTINGS.next())
        assertEquals(LauncherHub.LIBRARY, LauncherHub.fromStored("APPS"))
        assertEquals(LauncherHub.ROMM, LauncherHub.fromStored("ROMM"))
        assertEquals(LauncherHub.LIBRARY, LauncherHub.fromStored("UNKNOWN"))
    }

    @Test
    fun topPageVisorLogic_opensAtActiveHubStepsWithWrapAndTriggersConfirmSpin() {
        val opened = TopPageVisorLogic.openAtActiveHub(LauncherHub.LIBRARY)
        assertEquals(TopPageVisorPhase.BROWSING, opened.phase)
        assertEquals(LauncherHub.LIBRARY, opened.hoveredHub)
        assertEquals(0L, opened.dwellDurationMs)
        assertTrue(opened.isSameAsActiveHub)

        // Left / LT from Library wraps seamlessly to Settings
        val wrappedLeft = TopPageVisorLogic.computeSteppedState(
            currentState = opened,
            activeHub = LauncherHub.LIBRARY,
            delta = -1
        )
        assertEquals(TopPageVisorPhase.BROWSING, wrappedLeft.phase)
        assertEquals(LauncherHub.SETTINGS, wrappedLeft.hoveredHub)
        assertEquals(TriggerPulseSide.LEFT, wrappedLeft.triggerPulseSide)
        assertEquals(0L, wrappedLeft.dwellDurationMs)
        assertFalse(wrappedLeft.isSameAsActiveHub)

        // Right / RT back to Library stays open (no auto-dwell timeout)
        val backOnActive = TopPageVisorLogic.computeSteppedState(
            currentState = wrappedLeft,
            activeHub = LauncherHub.LIBRARY,
            delta = 1
        )
        assertEquals(LauncherHub.LIBRARY, backOnActive.hoveredHub)
        assertEquals(TriggerPulseSide.RIGHT, backOnActive.triggerPulseSide)
        assertTrue(backOnActive.isSameAsActiveHub)
        assertEquals(0L, backOnActive.dwellDurationMs)

        // Confirm triggers the 380ms quick-spin burst
        val confirming = TopPageVisorLogic.computeConfirmingState(wrappedLeft, LauncherHub.SETTINGS)
        assertEquals(TopPageVisorPhase.CONFIRMING, confirming.phase)
        assertEquals(LauncherHub.SETTINGS, confirming.hoveredHub)
        assertEquals(wrappedLeft.confirmSpinToken + 1, confirming.confirmSpinToken)
        assertEquals(380L, TopPageVisorLogic.CONFIRM_SPIN_MS)
    }

    @Test
    fun sessionCoordinator_startBarStepsWithDpadOrTriggersCommitsAfterQuickSpinAndCancelsOnB() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = scope
            )

            // LT/RT are inactive when the Top Medallion Bar is closed
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            runCurrent()
            assertEquals(TopPageVisorPhase.HIDDEN, coordinator.topPageVisorState.value.phase)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            // START opens the 5-medallion bar centered on current hub (Library)
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertEquals(TopPageVisorPhase.BROWSING, coordinator.topPageVisorState.value.phase)
            assertEquals(LauncherHub.LIBRARY, coordinator.topPageVisorState.value.hoveredHub)

            // D-pad Right steps to RomM; RT also steps while open to Achievements; Left steps back to RomM
            inputRouter.emitVirtual(ControllerCommand.MOVE_RIGHT)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.topPageVisorState.value.hoveredHub)
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            runCurrent()
            assertEquals(LauncherHub.RETRO_ACHIEVEMENTS, coordinator.topPageVisorState.value.hoveredHub)
            inputRouter.emitVirtual(ControllerCommand.MOVE_LEFT)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.topPageVisorState.value.hoveredHub)

            // Never auto-commits on a dwell timer
            advanceTimeBy(4_000L)
            runCurrent()
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals(TopPageVisorPhase.BROWSING, coordinator.topPageVisorState.value.phase)

            // Pressing A commits RomM, plays the 380ms quick-spin, and closes ONLY after the spin finishes
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            assertEquals(TopPageVisorPhase.CONFIRMING, coordinator.topPageVisorState.value.phase)

            advanceTimeBy(TopPageVisorLogic.CONFIRM_SPIN_MS - 40L)
            runCurrent()
            assertEquals(TopPageVisorPhase.CONFIRMING, coordinator.topPageVisorState.value.phase)

            advanceTimeBy(60L)
            runCurrent()
            assertEquals(TopPageVisorPhase.HIDDEN, coordinator.topPageVisorState.value.phase)

            // START open + B cancels immediately without changing active hub
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            inputRouter.emitVirtual(ControllerCommand.MOVE_RIGHT)
            runCurrent()
            inputRouter.emitVirtual(ControllerCommand.BACK)
            runCurrent()
            assertEquals(TopPageVisorPhase.HIDDEN, coordinator.topPageVisorState.value.phase)
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun sessionCoordinator_dualScreenAppDrawerKeepsScreen1GamepadAndBlocksDuringActiveGame() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = scope
            )
            coordinator.setHasDualScreen(true)
            var allowCompanionDrawer = true
            coordinator.setCanOpenCompanionAppDrawer { allowCompanionDrawer }

            val libCommands = mutableListOf<ControllerCommand>()
            val drawerCommands = mutableListOf<ControllerCommand>()
            coordinator.registerHandler(
                LauncherHub.LIBRARY,
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) {
                        libCommands += command
                    }
                    override fun onSecondaryAction(command: ControllerCommand) {
                        libCommands += command
                    }
                    override fun onHubActivated() = Unit
                }
            )
            coordinator.registerAppDrawerHandler(
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) {
                        drawerCommands += command
                    }
                    override fun onSecondaryAction(command: ControllerCommand) {
                        drawerCommands += command
                    }
                    override fun onHubActivated() = Unit
                }
            )

            // Open App Drawer via X tap in Dual-Screen browsing mode
            inputRouter.emitVirtual(ControllerCommand.ACTION_X)
            runCurrent()
            assertTrue(coordinator.appDrawerState.value.isOpen)

            // Screen 2 is touch-only: D-pad & A continue driving Screen 1 Library hub!
            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertEquals(listOf(ControllerCommand.MOVE_DOWN, ControllerCommand.CONFIRM), libCommands)
            assertTrue(drawerCommands.isEmpty())

            // Pressing X tap again closes the App Drawer
            inputRouter.emitVirtual(ControllerCommand.ACTION_X)
            runCurrent()
            assertFalse(coordinator.appDrawerState.value.isOpen)

            // If Screen 2 is busy (active game / sleep), X tap refuses to open App Drawer
            allowCompanionDrawer = false
            inputRouter.emitVirtual(ControllerCommand.ACTION_X)
            runCurrent()
            assertFalse(coordinator.appDrawerState.value.isOpen)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun sessionCoordinator_universalYSearchAndRightStickDescriptionScrollWorkAsExpected() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = scope
            )
            var searchRequested = 0
            val searchJob = launch(UnconfinedTestDispatcher(testScheduler)) {
                coordinator.openSearchRequests.collect { searchRequested++ }
            }
            val scrollSteps = mutableListOf<Int>()
            val scrollJob = launch(UnconfinedTestDispatcher(testScheduler)) {
                coordinator.descriptionScrollEvents.collect { scrollSteps += it }
            }

            coordinator.registerHandler(
                LauncherHub.LIBRARY,
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) = Unit
                    override fun onSecondaryAction(command: ControllerCommand) = Unit
                    override fun onHubActivated() = Unit
                    override fun canScrollDescription(): Boolean = true
                }
            )

            // Y on hub requests Unified Global Search
            inputRouter.emitVirtual(ControllerCommand.ACTION_Y)
            runCurrent()
            assertEquals(1, searchRequested)

            // Right Stick Up/Down emits description scroll events when hub supports description scrolling
            inputRouter.emitVirtual(ControllerCommand.RIGHT_STICK_DOWN)
            inputRouter.emitVirtual(ControllerCommand.RIGHT_STICK_UP)
            runCurrent()
            assertEquals(listOf(1, -1), scrollSteps)

            // Inside Single-Screen App Drawer (opened via X tap), Y toggles inline filter instead of global search
            coordinator.setHasDualScreen(false)
            inputRouter.emitVirtual(ControllerCommand.ACTION_X)
            runCurrent()
            assertTrue(coordinator.appDrawerState.value.isOpen)
            inputRouter.emitVirtual(ControllerCommand.ACTION_Y)
            runCurrent()
            assertTrue(coordinator.appDrawerState.value.isInlineSearchActive)
            assertEquals(1, searchRequested)

            searchJob.cancel()
            scrollJob.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun companionSurfaceModeResolver_gatesAppDrawerToBrowsingHubsOnly() {
        // Active game in background must NOT allow App Drawer on Screen 2
        assertEquals(
            CompanionSurfaceMode.ACTIVE_GAME_COMPANION,
            CompanionSurfaceModeResolver.resolveMode(
                isLauncherInForeground = false,
                isQuickPanelOpen = false,
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "snes",
                emulatorPackageName = "com.retroarch.aarch64",
                hasExternalAppOnCompanion = false,
                dimMode = CompanionGameDimMode.COMPANION_VIEW,
                isManuallySleeping = false,
                awakeOverrideForSession = false,
                autoSleepTimedOut = false,
                isAppDrawerOpen = true
            )
        )
        // Launcher foreground -> APP_DRAWER
        assertEquals(
            CompanionSurfaceMode.APP_DRAWER,
            CompanionSurfaceModeResolver.resolveMode(
                isLauncherInForeground = true,
                isQuickPanelOpen = false,
                hasActiveSession = false,
                isAndroidAppSession = false,
                consoleId = null,
                emulatorPackageName = null,
                hasExternalAppOnCompanion = false,
                dimMode = CompanionGameDimMode.COMPANION_VIEW,
                isManuallySleeping = false,
                awakeOverrideForSession = false,
                autoSleepTimedOut = false,
                isAppDrawerOpen = true
            )
        )
    }

    @Test
    fun controlsSettingsAndFavoriteFirstDrawerAreCorrectlyWired() {
        val controlsRows = SettingsCategory.AUDIO_CONTROLS.rows
        assertTrue(SettingsRow.SHORTCUT_L3 in controlsRows)
        assertTrue(SettingsRow.SHORTCUT_R3 in controlsRows)
        assertTrue(SettingsRow.CONTROLLER_SHORTCUTS_GUIDE in controlsRows)

        val quickDrawer = buildGameQuickDrawerRows(discCount = 1, hasRetroArchCores = false, collectionIds = emptyList())
        assertEquals(GameQuickDrawerRow.Favorite, quickDrawer.first())

        assertEquals(8, QuickSettingsGridModel.flattened(LauncherHub.LIBRARY, hasDualScreen = false).size)
        assertTrue(QuickSettingControl.AUTO_BRIGHTNESS in QuickSettingsGridModel.flattened(LauncherHub.LIBRARY, false))
    }

    @Test
    fun gimbalMedallion_normalizeSignedAngleComputesShortestArcToForwardZero() {
        assertEquals(
            0f,
            com.kvn92.androidfrontend.ui.components.normalizeSignedAngleDeg(0f),
            0.001f
        )
        assertEquals(
            -10f,
            com.kvn92.androidfrontend.ui.components.normalizeSignedAngleDeg(350f),
            0.001f
        )
        assertEquals(
            10f,
            com.kvn92.androidfrontend.ui.components.normalizeSignedAngleDeg(370f),
            0.001f
        )
        assertEquals(
            0f,
            com.kvn92.androidfrontend.ui.components.normalizeSignedAngleDeg(720f),
            0.001f
        )
        assertEquals(
            165f,
            com.kvn92.androidfrontend.ui.components.normalizeSignedAngleDeg(-195f),
            0.001f
        )
    }

    @Test
    fun jewelHaloMedallions_smileArcIsSymmetricAndEachHubHasDistinctOpaqueJewelGradient() {
        val leftOuter = com.kvn92.androidfrontend.ui.components.computeSmileArcOffsetDp(0, 5, 7.5f)
        val leftInner = com.kvn92.androidfrontend.ui.components.computeSmileArcOffsetDp(1, 5, 7.5f)
        val center = com.kvn92.androidfrontend.ui.components.computeSmileArcOffsetDp(2, 5, 7.5f)
        val rightInner = com.kvn92.androidfrontend.ui.components.computeSmileArcOffsetDp(3, 5, 7.5f)
        val rightOuter = com.kvn92.androidfrontend.ui.components.computeSmileArcOffsetDp(4, 5, 7.5f)

        assertEquals(0f, leftOuter, 0.001f)
        assertEquals(0f, rightOuter, 0.001f)
        assertEquals(leftInner, rightInner, 0.001f)
        assertTrue(leftInner > leftOuter && center > leftInner)
        assertEquals(7.5f, center, 0.001f)

        val jewelCores = LauncherHub.entries.map { hub ->
            val style = com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette.forHub(hub)
            val (topLeft, core, bottomRight) =
                com.kvn92.androidfrontend.ui.components.VerticalCarouselMath.computeJewelCardGradientColors(
                    primaryAccent = style.primaryAccent,
                    secondaryAccent = style.secondaryAccent,
                    saturation = 1f
                )
            assertEquals(1f, topLeft.alpha, 0.001f)
            assertEquals(1f, core.alpha, 0.001f)
            assertEquals(1f, bottomRight.alpha, 0.001f)
            core
        }
        assertEquals(5, jewelCores.toSet().size)
    }
}
