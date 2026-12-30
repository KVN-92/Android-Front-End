package com.kvn92.arcds

import android.content.ContextWrapper
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LeftPagesMenuPhase
import com.kvn92.arcds.viewmodel.HubInputHandler
import com.kvn92.arcds.viewmodel.LauncherSessionCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartupSafetyTest {

    @Test
    fun androidSystemBridge_initializesWithoutNpeEvenWithDefaultAndroidStubs() {
        val bridge = AndroidSystemBridge(ContextWrapper(null))
        assertNull(bridge.windowBrightnessOverride.value)
        assertNotNull(bridge.systemStatus.value)
        bridge.refreshStatus()
        bridge.startMonitoring()
        bridge.stopMonitoring()
    }

    @Test
    fun dualScreenEngine_initializesSafelyWithDefaultAndroidStubs() {
        val engine = DualScreenEngine(ContextWrapper(null))
        engine.startListening()
        engine.refreshDisplayState()
        assertNotNull(engine.state.value)
        engine.stopListening()
    }

    @Test
    fun sessionCoordinator_startsOnLibraryAndSwitchesPagesInExactOrderViaTopVisor() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val coordinatorScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = coordinatorScope
            )

            assertEquals(
                listOf(
                    LauncherHub.LIBRARY,
                    LauncherHub.ROMM,
                    LauncherHub.RETRO_ACHIEVEMENTS,
                    LauncherHub.DOWNLOADS,
                    LauncherHub.SETTINGS
                ),
                LauncherHub.entries
            )
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            var libraryActivated = false
            var secondaryReceived: ControllerCommand? = null
            coordinator.registerHandler(
                LauncherHub.LIBRARY,
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) = Unit
                    override fun onSecondaryAction(command: ControllerCommand) {
                        secondaryReceived = command
                    }
                    override fun onHubActivated() {
                        libraryActivated = true
                        coordinator.publishFocusedPreview(
                            FocusedItemPreview(
                                hub = LauncherHub.LIBRARY,
                                title = "Library Ready",
                                subtitle = "Startup Test",
                                description = "Verified startup initialization order."
                            )
                        )
                    }
                }
            )

            // LB/RB (NEXT_HUB/PREV_HUB) forwarded to active hub
            inputRouter.emitVirtual(ControllerCommand.NEXT_HUB)
            runCurrent()
            assertTrue(libraryActivated)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals(ControllerCommand.NEXT_HUB, secondaryReceived)
            assertEquals("Library Ready", coordinator.focusedPreview.value?.title)

            // SELECT opens Floating Right Quick Settings
            inputRouter.emitVirtual(ControllerCommand.SELECT)
            runCurrent()
            assertTrue(coordinator.isQuickPanelOpen.value)
            assertEquals(0, coordinator.quickPanelFocusedIndex.value)

            // START opens Left Pages Menu while closing Quick Settings
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertFalse(coordinator.isQuickPanelOpen.value)
            assertEquals(LeftPagesMenuPhase.BROWSING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.LIBRARY, coordinator.leftPagesMenuState.value.hoveredHub)

            // D-Pad Down steps to RomM; D-Pad Right is ignored while open; A pulses 2x then switches to RomM & exits 1-by-1
            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            inputRouter.emitVirtual(ControllerCommand.MOVE_RIGHT)
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.CONFIRMING, coordinator.leftPagesMenuState.value.phase)
            assertEquals(LauncherHub.ROMM, coordinator.leftPagesMenuState.value.hoveredHub)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)

            advanceTimeBy(com.kvn92.arcds.data.model.LeftPagesMenuLogic.CONFIRM_GLOW_MS)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            assertEquals(LeftPagesMenuPhase.EXITING, coordinator.leftPagesMenuState.value.phase)

            advanceTimeBy(com.kvn92.arcds.data.model.LeftPagesMenuLogic.EXIT_TOTAL_MS)
            runCurrent()
            assertEquals(LeftPagesMenuPhase.HIDDEN, coordinator.leftPagesMenuState.value.phase)
        } finally {
            coordinatorScope.cancel()
        }
    }

    @Test
    fun sessionCoordinator_restsBackdropAfter15sIdleWakesOnActivityAndHonorsStressHold() = runTest {
        val context = ContextWrapper(null)
        val inputRouter = ControllerInputRouter(clockMs = { 100L })
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val coordinatorScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = inputRouter,
                haptics = haptics,
                systemBridge = bridge,
                scope = coordinatorScope
            )

            assertFalse(coordinator.isBackdropIdleAtRest.value)
            coordinator.recordUserActivity()
            advanceTimeBy(14_999L)
            runCurrent()
            assertFalse(coordinator.isBackdropIdleAtRest.value)

            advanceTimeBy(1L)
            runCurrent()
            assertTrue(coordinator.isBackdropIdleAtRest.value)

            // Any user activity wakes backdrops immediately
            coordinator.recordUserActivity()
            assertFalse(coordinator.isBackdropIdleAtRest.value)

            // Stress hold keeps backdrops awake indefinitely, then resumes 15s countdown on release
            coordinator.setBackdropStressHold(true)
            advanceTimeBy(60_000L)
            runCurrent()
            assertFalse(coordinator.isBackdropIdleAtRest.value)

            coordinator.setBackdropStressHold(false)
            advanceTimeBy(15_000L)
            runCurrent()
            assertTrue(coordinator.isBackdropIdleAtRest.value)
        } finally {
            coordinatorScope.cancel()
        }
    }
}
