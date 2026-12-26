package com.kvn92.androidfrontend

import android.content.ContextWrapper
import android.content.Intent
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta
import com.kvn92.androidfrontend.core.system.EmulatorSessionSwitchPolicy
import com.kvn92.androidfrontend.data.model.GameQuickDrawerRow
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.SuspendedGameSession
import com.kvn92.androidfrontend.data.model.buildGameQuickDrawerRows
import com.kvn92.androidfrontend.viewmodel.HubInputHandler
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EmulatorSuspendAndSwitchTest {

    private val suspendedSnesGame = SuspendedGameSession(
        gameId = "snes_smw",
        gameTitle = "Super Mario World",
        consoleId = "snes",
        romUri = "file:///roms/snes/smw.sfc",
        emulatorPackageName = "com.retroarch.aarch64",
        emulatorLabel = "RetroArch (bsnes)",
        retroArchCore = "bsnes",
        suspendedAtEpochMs = 1_000L,
        sessionElapsedMs = 65_000L
    )

    @Test
    fun sameGameSameCoreResumesWithoutClearTopOrClearTask() {
        val shouldResume = EmulatorSessionSwitchPolicy.shouldResumeSuspendedSession(
            suspended = suspendedSnesGame,
            gameId = "snes_smw",
            targetRomUri = "file:///roms/snes/smw.sfc",
            targetPackageName = "com.retroarch.aarch64",
            targetRetroArchCore = "bsnes"
        )
        assertTrue(shouldResume)

        val flags = EmulatorSessionSwitchPolicy.computeResumeIntentFlags()
        assertTrue((flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((flags and Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0)
        assertTrue((flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertFalse((flags and Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)
        assertFalse((flags and Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0)
    }

    @Test
    fun differentSnesGameOnWarmRetroArchClosesProcessAndOmitsClearTask() {
        val shouldResume = EmulatorSessionSwitchPolicy.shouldResumeSuspendedSession(
            suspended = suspendedSnesGame,
            gameId = "snes_ct",
            targetRomUri = "file:///roms/snes/ct.sfc",
            targetPackageName = "com.retroarch.aarch64",
            targetRetroArchCore = "bsnes"
        )
        assertFalse(shouldResume)

        val toClose = EmulatorSessionSwitchPolicy.packagesToCloseBeforeFreshLaunch(
            trackedOpenPackages = setOf("com.retroarch.aarch64", "com.kvn92.androidfrontend"),
            targetPackageName = "com.retroarch.aarch64",
            ownPackageName = "com.kvn92.androidfrontend"
        )
        assertEquals(setOf("com.retroarch.aarch64"), toClose)

        val flags = EmulatorSessionSwitchPolicy.computeFreshLaunchIntentFlags(
            strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH,
            hadPreviousOpenSessionForTarget = true
        )
        assertTrue((flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((flags and Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)
        assertFalse((flags and Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0)

        assertTrue(
            EmulatorSessionSwitchPolicy.shouldFollowThroughWarmRetroArchExit(
                strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH,
                isResume = false,
                pauseCountBefore = 3,
                pauseCountAfter = 3,
                isHostStillInForeground = true
            )
        )
        assertFalse(
            EmulatorSessionSwitchPolicy.shouldFollowThroughWarmRetroArchExit(
                strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH,
                isResume = false,
                pauseCountBefore = 3,
                pauseCountAfter = 4,
                isHostStillInForeground = true
            )
        )
    }

    @Test
    fun crossEmulatorSwitchClosesBothPreviousAndTargetPackagesAndSetsClearTaskForStandalone() {
        val toClose = EmulatorSessionSwitchPolicy.packagesToCloseBeforeFreshLaunch(
            trackedOpenPackages = setOf("com.retroarch.aarch64"),
            targetPackageName = "org.dolphinemu.dolphinemu",
            ownPackageName = "com.kvn92.androidfrontend"
        )
        assertEquals(setOf("com.retroarch.aarch64", "org.dolphinemu.dolphinemu"), toClose)

        val warmStandaloneFlags = EmulatorSessionSwitchPolicy.computeFreshLaunchIntentFlags(
            strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN,
            hadPreviousOpenSessionForTarget = true
        )
        assertTrue((warmStandaloneFlags and Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0)
        assertTrue((warmStandaloneFlags and Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)
        assertTrue((warmStandaloneFlags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test
    fun secondHomePressRespectsDebounceWindow() {
        assertFalse(
            EmulatorSessionSwitchPolicy.canResumeOnSecondHomePress(
                suspended = suspendedSnesGame,
                nowEpochMs = 1_399L,
                minDebounceMs = 400L
            )
        )
        assertTrue(
            EmulatorSessionSwitchPolicy.canResumeOnSecondHomePress(
                suspended = suspendedSnesGame,
                nowEpochMs = 1_400L,
                minDebounceMs = 400L
            )
        )
        assertFalse(
            EmulatorSessionSwitchPolicy.canResumeOnSecondHomePress(
                suspended = null,
                nowEpochMs = 5_000L,
                minDebounceMs = 400L
            )
        )
    }

    @Test
    fun drawerRowsPlaceCloseRunningGameFirstOnlyWhenSuspended() {
        val normalRows = buildGameQuickDrawerRows(
            discCount = 1,
            hasRetroArchCores = false,
            collectionIds = emptyList(),
            isSuspended = false
        )
        assertEquals(GameQuickDrawerRow.Play, normalRows.first())
        assertFalse(normalRows.contains(GameQuickDrawerRow.CloseRunningGame))

        val suspendedRows = buildGameQuickDrawerRows(
            discCount = 2,
            hasRetroArchCores = true,
            collectionIds = listOf("favs"),
            isSuspended = true
        )
        assertEquals(GameQuickDrawerRow.CloseRunningGame, suspendedRows.first())
        assertEquals(GameQuickDrawerRow.Play, suspendedRows[1])
    }

    @Test
    fun homeButtonFromOtherHubOrOverlayReturnsHomeFirstThenResumesAtCleanLibraryRoot() = runTest {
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
            var returnToHomeCount = 0
            var rootHomePressedCount = 0
            coordinator.registerHandler(
                LauncherHub.LIBRARY,
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) = Unit
                    override fun onReturnFromExternalAppToHome() {
                        returnToHomeCount++
                    }
                    override fun onHomePressedAtRootHub(): Boolean {
                        rootHomePressedCount++
                        return true
                    }
                }
            )

            // From SETTINGS hub -> returns to LIBRARY root without invoking second-Home resume
            coordinator.selectHub(LauncherHub.SETTINGS)
            coordinator.handleHomeButtonPress(wasAlreadyInLauncherForeground = true, reason = "Test")
            assertEquals(LauncherHub.LIBRARY, coordinator.activeHub.value)
            assertEquals(1, returnToHomeCount)
            assertEquals(0, rootHomePressedCount)

            // From Search overlay on LIBRARY -> dismisses overlay & returns to root without resuming
            coordinator.openSearchOverlay()
            assertTrue(coordinator.isSearchOverlayOpen.value)
            coordinator.handleHomeButtonPress(wasAlreadyInLauncherForeground = true, reason = "Test")
            assertFalse(coordinator.isSearchOverlayOpen.value)
            assertEquals(2, returnToHomeCount)
            assertEquals(0, rootHomePressedCount)

            // From clean LIBRARY root -> triggers onHomePressedAtRootHub to resume suspended game
            coordinator.handleHomeButtonPress(wasAlreadyInLauncherForeground = true, reason = "Test")
            assertEquals(2, returnToHomeCount)
            assertEquals(1, rootHomePressedCount)
        } finally {
            coordinatorScope.cancel()
        }
    }
}
