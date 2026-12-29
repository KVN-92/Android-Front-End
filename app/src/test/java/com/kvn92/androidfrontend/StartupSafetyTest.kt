package com.kvn92.androidfrontend

import android.content.ContextWrapper
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.TopPageVisorPhase
import com.kvn92.androidfrontend.viewmodel.HubInputHandler
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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

            // START opens Floating Right Quick Settings
            inputRouter.emitVirtual(ControllerCommand.TOGGLE_QUICK_PANEL)
            runCurrent()
            assertTrue(coordinator.isQuickPanelOpen.value)
            assertEquals(0, coordinator.quickPanelFocusedIndex.value)

            // RT opens Top Page Visor and steps to RomM while closing Quick Settings
            inputRouter.emitVirtual(ControllerCommand.TRIGGER_R2)
            runCurrent()
            assertFalse(coordinator.isQuickPanelOpen.value)
            assertEquals(TopPageVisorPhase.BROWSING, coordinator.topPageVisorState.value.phase)
            assertEquals(LauncherHub.ROMM, coordinator.topPageVisorState.value.hoveredHub)

            // D-pad is ignored while Top Page Visor is open; A commits RomM immediately
            inputRouter.emitVirtual(ControllerCommand.MOVE_DOWN)
            inputRouter.emitVirtual(ControllerCommand.CONFIRM)
            runCurrent()
            assertEquals(LauncherHub.ROMM, coordinator.activeHub.value)
            assertEquals(TopPageVisorPhase.CONFIRMING, coordinator.topPageVisorState.value.phase)
        } finally {
            coordinatorScope.cancel()
        }
    }
}
