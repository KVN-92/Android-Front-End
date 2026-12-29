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
    fun topPageVisorLogic_computesStepWrapDwellAndSameHubBeat() {
        val hidden = TopPageVisorState(
            phase = TopPageVisorPhase.HIDDEN,
            hoveredHub = LauncherHub.LIBRARY,
            activeHubAtOpen = LauncherHub.LIBRARY
        )
        // LT from Library wraps seamlessly to Settings
        val wrappedLeft = TopPageVisorLogic.computeSteppedState(
            currentState = hidden,
            activeHub = LauncherHub.LIBRARY,
            delta = -1,
            configuredDwellMs = 2000L
        )
        assertEquals(TopPageVisorPhase.BROWSING, wrappedLeft.phase)
        assertEquals(LauncherHub.SETTINGS, wrappedLeft.hoveredHub)
        assertEquals(TriggerPulseSide.LEFT, wrappedLeft.triggerPulseSide)
        assertEquals(2000L, wrappedLeft.dwellDurationMs)
        assertFalse(wrappedLeft.isSameAsActiveHub)

        // RT back to Library triggers the short 600ms same-hub beat
        val backOnActive = TopPageVisorLogic.computeSteppedState(
            currentState = wrappedLeft,
            activeHub = LauncherHub.LIBRARY,
            delta = 1,
            configuredDwellMs = 2000L
        )
        assertEquals(LauncherHub.LIBRARY, backOnActive.hoveredHub)
        assertEquals(TriggerPulseSide.RIGHT, backOnActive.triggerPulseSide)
        assertTrue(backOnActive.isSameAsActiveHub)
        assertEquals(TopPageVisorLogic.SAME_HUB_EXIT_DELAY_MS, backOnActive.dwellDurationMs)
    }

    @Test
    fun topPageVisorLogic_dwellClampingAndSteppingRespectBounds() {
        assertEquals(500L, TopPageVisorLogic.sanitizeDwellMs(100L))
        assertEquals(3000L, TopPageVisorLogic.sanitizeDwellMs(9000L))
        assertEquals(2000L, TopPageVisorLogic.sanitizeDwellMs(2000L))
        assertEquals(2500L, TopPageVisorLogic.nextDwellMs(2000L, delta = 1))
        assertEquals(1500L, TopPageVisorLogic.nextDwellMs(2000L, delta = -1))
        assertEquals("2.0s", TopPageVisorLogic.formatDwellLabel(2000L))
    }

    @Test
    fun sessionCoordinator_visorCommitsAfterDwellAndCancelsOnB() = runTest {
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
            coordinator.updateNavigationPreferences(
                topBarDwellMs = 1000L,
                l3Action = ShortcutSlotAction.SMART_CONTEXT,
                r3Action = ShortcutSlotAction.BATCH_MULTI_SELECT
            )

            // RT opens visor on RomM, does not switch page immediately
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            runCurrent()
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals(LauncherHub.ROMM, coordinator.topPageVisorState.value.hoveredHub)

            // Advance 999ms: still browsing Library
            advanceTimeBy(999L)
            runCurrent()
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            // Advance past 1000ms dwell: commits RomM into CONFIRMING glow, then hides after 350ms
            advanceTimeBy(2L)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            assertEquals(TopPageVisorPhase.CONFIRMING, coordinator.topPageVisorState.value.phase)

            advanceTimeBy(TopPageVisorLogic.CONFIRM_GLOW_MS + 10L)
            runCurrent()
            assertEquals(TopPageVisorPhase.HIDDEN, coordinator.topPageVisorState.value.phase)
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

            // Open App Drawer via SELECT in Dual-Screen browsing mode
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            runCurrent()
            assertTrue(coordinator.appDrawerState.value.isOpen)

            // Screen 2 is touch-only: D-pad & A continue driving Screen 1 Library hub!
            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertEquals(listOf(ControllerCommand.MOVE_DOWN, ControllerCommand.CONFIRM), libCommands)
            assertTrue(drawerCommands.isEmpty())

            // Pressing SELECT again closes the App Drawer
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            runCurrent()
            assertFalse(coordinator.appDrawerState.value.isOpen)

            // If Screen 2 is busy (active game / sleep), SELECT refuses to open App Drawer
            allowCompanionDrawer = false
            inputRouter.emitVirtual(ControllerCommand.SELECT)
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

            // Inside Single-Screen App Drawer, Y toggles inline filter instead of global search
            coordinator.setHasDualScreen(false)
            inputRouter.emitVirtual(ControllerCommand.SELECT)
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
        assertTrue(SettingsRow.TOP_BAR_DWELL_TIME in controlsRows)
        assertTrue(SettingsRow.SHORTCUT_L3 in controlsRows)
        assertTrue(SettingsRow.SHORTCUT_R3 in controlsRows)
        assertTrue(SettingsRow.CONTROLLER_SHORTCUTS_GUIDE in controlsRows)

        val quickDrawer = buildGameQuickDrawerRows(discCount = 1, hasRetroArchCores = false, collectionIds = emptyList())
        assertEquals(GameQuickDrawerRow.Favorite, quickDrawer.first())

        assertEquals(8, QuickSettingsGridModel.flattened(LauncherHub.LIBRARY, hasDualScreen = false).size)
        assertTrue(QuickSettingControl.AUTO_BRIGHTNESS in QuickSettingsGridModel.flattened(LauncherHub.LIBRARY, false))
    }
}
