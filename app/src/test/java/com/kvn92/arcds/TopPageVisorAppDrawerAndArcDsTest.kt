package com.kvn92.arcds

import android.content.ContextWrapper
import com.kvn92.arcds.data.model.CompanionSurfaceMode
import com.kvn92.arcds.data.model.CompanionSurfaceModeResolver
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.data.model.ArcDsBrand
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.GameQuickDrawerRow
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LeftPagesMenuLogic
import com.kvn92.arcds.data.model.LeftPagesMenuPhase
import com.kvn92.arcds.data.model.ShortcutSlotAction
import com.kvn92.arcds.data.model.buildGameQuickDrawerRows
import com.kvn92.arcds.viewmodel.HubInputHandler
import com.kvn92.arcds.viewmodel.LauncherSessionCoordinator
import com.kvn92.arcds.viewmodel.QuickSettingControl
import com.kvn92.arcds.viewmodel.QuickSettingsGridModel
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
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
    fun leftPagesMenuLogic_opensAtActiveHubStepsVerticallyWithWrapAndTriggersConfirmGlow() {
        assertEquals(
            listOf(
                LauncherHub.LIBRARY,
                LauncherHub.ROMM,
                LauncherHub.RETRO_ACHIEVEMENTS,
                LauncherHub.DOWNLOADS,
                LauncherHub.SETTINGS
            ),
            LeftPagesMenuLogic.ORDERED_HUBS
        )

        val opened = LeftPagesMenuLogic.openAtActiveHub(LauncherHub.LIBRARY)
        assertEquals(LeftPagesMenuPhase.BROWSING, opened.phase)
        assertEquals(LauncherHub.LIBRARY, opened.hoveredHub)
        assertTrue(opened.isSameAsActiveHub)

        // D-Pad Up from Library wraps seamlessly to Settings
        val wrappedUp = LeftPagesMenuLogic.computeSteppedState(
            currentState = opened,
            activeHub = LauncherHub.LIBRARY,
            delta = -1
        )
        assertEquals(LeftPagesMenuPhase.BROWSING, wrappedUp.phase)
        assertEquals(LauncherHub.SETTINGS, wrappedUp.hoveredHub)
        assertFalse(wrappedUp.isSameAsActiveHub)

        // D-Pad Down back to Library stays open
        val backOnActive = LeftPagesMenuLogic.computeSteppedState(
            currentState = wrappedUp,
            activeHub = LauncherHub.LIBRARY,
            delta = 1
        )
        assertEquals(LauncherHub.LIBRARY, backOnActive.hoveredHub)
        assertTrue(backOnActive.isSameAsActiveHub)

        // Confirm on a new hub triggers the 60ms border light chase + 50ms end flash (110ms) before 220ms curved blade exit
        val confirming = LeftPagesMenuLogic.computeConfirmingState(wrappedUp, LauncherHub.SETTINGS)
        assertEquals(LeftPagesMenuPhase.CONFIRMING, confirming.phase)
        assertEquals(LauncherHub.SETTINGS, confirming.hoveredHub)
        assertEquals(wrappedUp.confirmGlowToken + 1L, confirming.confirmGlowToken)
        assertEquals(60L, LeftPagesMenuLogic.CONFIRM_BORDER_CHASE_MS)
        assertEquals(50L, LeftPagesMenuLogic.CONFIRM_END_FLASH_MS)
        assertEquals(110L, LeftPagesMenuLogic.CONFIRM_GLOW_MS)
        assertEquals(0L, LeftPagesMenuLogic.ITEM_STAGGER_MS)
        assertEquals(220L, LeftPagesMenuLogic.INTRO_TOTAL_MS)
        assertEquals(220L, LeftPagesMenuLogic.EXIT_TOTAL_MS)

        // Border light chase spans 0..260ms (0 -> 1) and hands off seamlessly into the 120ms bright end flash
        val split = LeftPagesMenuLogic.CONFIRM_CHASE_SPLIT
        assertEquals(0f, LeftPagesMenuLogic.borderChaseProgress(0f), 0.001f)
        assertEquals(0.5f, LeftPagesMenuLogic.borderChaseProgress(split * 0.5f), 0.001f)
        assertEquals(1f, LeftPagesMenuLogic.borderChaseProgress(split), 0.001f)
        assertEquals(1f, LeftPagesMenuLogic.borderChaseProgress(1f), 0.001f)

        assertEquals(0f, LeftPagesMenuLogic.endFlashIntensity(0f), 0.001f)
        assertEquals(0f, LeftPagesMenuLogic.endFlashIntensity(split), 0.001f)
        val flashMidpoint = split + (1f - split) * 0.5f
        assertEquals(1f, LeftPagesMenuLogic.endFlashIntensity(flashMidpoint), 0.001f)
        assertEquals(0f, LeftPagesMenuLogic.endFlashIntensity(1f), 0.001f)

        val exiting = LeftPagesMenuLogic.computeExitingState(confirming, restingHub = LauncherHub.SETTINGS)
        assertEquals(LeftPagesMenuPhase.EXITING, exiting.phase)
        assertTrue(exiting.isVisible)
        assertFalse(exiting.isPresenting)
        assertEquals(confirming.exitGeneration + 1L, exiting.exitGeneration)
    }

    @Test
    fun sessionCoordinator_leftPagesMenuStepsImmediatelyPulsesTwiceSwitchesHubAndExitsOneByOne() = runTest {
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

            // LT/RT are inactive when the Left Pages Menu is closed
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.HIDDEN, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            // START opens the Left Pages Menu focused on current hub (Library) and responds immediately during intro
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.BROWSING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.LIBRARY, coordinator.leftPagesMenuState.value.hoveredHub)

            // D-Pad Down steps immediately to RomM without waiting for 620ms intro; triggers/shortcuts stay blocked
            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.leftPagesMenuState.value.hoveredHub)

            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_L2)
            inputRouter.emitVirtual(ControllerCommand.MOVE_RIGHT)
            inputRouter.emitVirtual(ControllerCommand.MOVE_LEFT)
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            inputRouter.emitVirtual(ControllerCommand.ACTION_X)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.leftPagesMenuState.value.hoveredHub)
            assertFalse(coordinator.isQuickPanelOpen.value)
            assertFalse(coordinator.appDrawerState.value.isOpen)

            // Never auto-commits on a dwell timer
            advanceTimeBy(4_000L)
            runCurrent()
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals(LeftPagesMenuPhase.BROWSING, coordinator.leftPagesMenuState.value.phase)

            // Pressing A on a new page pulses 2 times (440ms) BEFORE switching activeHub, then exits 1-by-1 (620ms)
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.CONFIRMING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            advanceTimeBy(LeftPagesMenuLogic.CONFIRM_GLOW_MS - 40L)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.CONFIRMING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            // After 440ms double-pulse finishes, underlying hub switches to ROMM as bars exit left 1-by-1
            advanceTimeBy(60L)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            assertEquals(LeftPagesMenuPhase.EXITING, coordinator.leftPagesMenuState.value.phase)

            advanceTimeBy(LeftPagesMenuLogic.EXIT_TOTAL_MS)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.HIDDEN, coordinator.leftPagesMenuState.value.phase)

            // Confirming the already-active page (RomM) exits smoothly 1-by-1 to the left without reloading hub
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.BROWSING, coordinator.leftPagesMenuState.value.phase)
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.EXITING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            advanceTimeBy(LeftPagesMenuLogic.EXIT_TOTAL_MS)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.HIDDEN, coordinator.leftPagesMenuState.value.phase)

            // START open + Up + B also exits 1-by-1 to the left without changing active hub
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            inputRouter.emitVirtual(ControllerCommand.MOVE_UP)
            runCurrent()
            assertEquals(LauncherHub.LIBRARY, coordinator.leftPagesMenuState.value.hoveredHub)
            inputRouter.emitVirtual(ControllerCommand.BACK)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.EXITING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            advanceTimeBy(LeftPagesMenuLogic.EXIT_TOTAL_MS)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.HIDDEN, coordinator.leftPagesMenuState.value.phase)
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
        val controlsRows = SettingsCategory.CONTROLS.rows
        assertTrue(SettingsRow.SHORTCUT_L3 in controlsRows)
        assertTrue(SettingsRow.SHORTCUT_R3 in controlsRows)
        assertTrue(SettingsRow.CONTROLLER_SHORTCUTS_GUIDE in controlsRows)

        val quickDrawer = buildGameQuickDrawerRows(discCount = 1, hasRetroArchCores = false, collectionIds = emptyList())
        assertEquals(GameQuickDrawerRow.Favorite, quickDrawer.first())

        assertEquals(9, QuickSettingsGridModel.flattened(LauncherHub.LIBRARY, hasDualScreen = false).size)
        val withLibContext = QuickSettingsGridModel.flattened(
            activeHub = LauncherHub.LIBRARY,
            hasDualScreen = false,
            libraryContext = com.kvn92.arcds.viewmodel.QuickPanelLibraryContext(
                isAvailable = true,
                isInDetailView = true,
                showDensityRow = true
            )
        )
        assertEquals(12, withLibContext.size)
        assertTrue(QuickSettingControl.VIEW_MODE in withLibContext)
        assertTrue(QuickSettingControl.SORT_BY in withLibContext)
        assertTrue(QuickSettingControl.AUTO_BRIGHTNESS in QuickSettingsGridModel.flattened(LauncherHub.LIBRARY, false))
    }

    @Test
    fun leftPagesNeonPalette_hasFiveDistinctCyberAccentsAndCarouselDesaturatesToPureMonochrome() {
        val neonColors = LauncherHub.entries.map { LeftPagesMenuLogic.neonAccentArgb(it) }
        assertEquals(5, neonColors.toSet().size)
        assertEquals(0xFF00E5FFL, LeftPagesMenuLogic.neonAccentArgb(LauncherHub.LIBRARY))
        assertEquals(0xFFFF2A85L, LeftPagesMenuLogic.neonAccentArgb(LauncherHub.ROMM))
        assertEquals(0xFFFFB300L, LeftPagesMenuLogic.neonAccentArgb(LauncherHub.RETRO_ACHIEVEMENTS))
        assertEquals(0xFF00E676L, LeftPagesMenuLogic.neonAccentArgb(LauncherHub.DOWNLOADS))
        assertEquals(0xFF9D4EDDL, LeftPagesMenuLogic.neonAccentArgb(LauncherHub.SETTINGS))

        val jewelCores = LauncherHub.entries.map { hub ->
            val style = com.kvn92.arcds.ui.theme.ConsolePlatformPalette.forHub(hub)
            val (topLeft, core, bottomRight) =
                com.kvn92.arcds.ui.components.VerticalCarouselMath.computeJewelCardGradientColors(
                    primaryAccent = style.primaryAccent,
                    secondaryAccent = style.secondaryAccent,
                    saturation = 1f
                )
            assertEquals(1f, topLeft.alpha, 0.001f)
            assertEquals(1f, core.alpha, 0.001f)
            assertEquals(1f, bottomRight.alpha, 0.001f)

            val (monoTop, monoCore, monoBottom) =
                com.kvn92.arcds.ui.components.VerticalCarouselMath.computeJewelCardGradientColors(
                    primaryAccent = style.primaryAccent,
                    secondaryAccent = style.secondaryAccent,
                    saturation = 0f
                )
            assertEquals(monoTop.red, monoTop.green, 0.0005f)
            assertEquals(monoTop.green, monoTop.blue, 0.0005f)
            assertEquals(monoCore.red, monoCore.green, 0.0005f)
            assertEquals(monoCore.green, monoCore.blue, 0.0005f)
            assertEquals(monoBottom.red, monoBottom.green, 0.0005f)
            assertEquals(monoBottom.green, monoBottom.blue, 0.0005f)
            core
        }
        assertEquals(5, jewelCores.toSet().size)
    }
}
