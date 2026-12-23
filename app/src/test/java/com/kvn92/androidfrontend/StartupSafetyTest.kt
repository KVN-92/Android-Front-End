package com.kvn92.androidfrontend

import android.content.ContextWrapper
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.viewmodel.HubInputHandler
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun sessionCoordinator_registersHandlerAndPublishesInitialFocus() = runTest {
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

            var activated = false
            coordinator.registerHandler(
                LauncherHub.HOME,
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) = Unit
                    override fun onHubActivated() {
                        activated = true
                        coordinator.publishFocusedPreview(
                            FocusedItemPreview(
                                hub = LauncherHub.HOME,
                                title = "Home Ready",
                                subtitle = "Startup Test",
                                description = "Verified startup initialization order."
                            )
                        )
                    }
                }
            )

            inputRouter.emitVirtual(ControllerCommand.NEXT_HUB)
            runCurrent()

            assertEquals(true, activated)
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals("Home Ready", coordinator.focusedPreview.value?.title)
        } finally {
            coordinatorScope.cancel()
        }
    }
}
