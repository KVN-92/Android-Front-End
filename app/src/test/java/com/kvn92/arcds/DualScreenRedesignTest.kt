package com.kvn92.arcds

import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.CompanionGameTab
import com.kvn92.arcds.data.model.CompanionSurfaceMode
import com.kvn92.arcds.data.model.CompanionSurfaceModeResolver
import com.kvn92.arcds.data.model.CompanionTimerEngine
import com.kvn92.arcds.data.model.DownloadsCancelGuardState
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.RaRefreshCooldownPolicy
import com.kvn92.arcds.viewmodel.QuickSettingControl
import com.kvn92.arcds.viewmodel.QuickSettingsGridModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DualScreenRedesignTest {

    @Test
    fun screenSwapRemoved_topAndBottomRemainLockedWhilePreservingPerAppRouting() {
        // Even if legacy swapDisplays=true is passed, TOP always targets primary and BOTTOM targets secondary
        assertEquals(
            0,
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.TOP_PRIMARY,
                activeMode = ActiveScreenMode.REAL_DUAL_DISPLAY,
                primaryDisplayId = 0,
                secondaryDisplayId = 3,
                swapDisplays = true
            )
        )
        assertEquals(
            3,
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.BOTTOM_SECONDARY,
                activeMode = ActiveScreenMode.REAL_DUAL_DISPLAY,
                primaryDisplayId = 0,
                secondaryDisplayId = 3,
                swapDisplays = true
            )
        )

        // Flush single-column QuickSettingsGridModel has 8 base rows (+ View/Density/Sort on Library/RomM)
        for (hub in LauncherHub.entries) {
            assertEquals(8, QuickSettingsGridModel.buildRows(hub, false).flatten().size)
            assertEquals(8, QuickSettingsGridModel.buildRows(hub, true).flatten().size)
        }
        assertEquals(
            11,
            QuickSettingsGridModel.buildRows(
                activeHub = LauncherHub.LIBRARY,
                hasDualScreen = true,
                libraryContext = com.kvn92.arcds.viewmodel.QuickPanelLibraryContext(
                    isAvailable = true,
                    isInDetailView = true,
                    showDensityRow = true
                )
            ).size
        )
    }

    @Test
    fun companionGameDimMode_migratesLegacyValuesSafely() {
        assertEquals(CompanionGameDimMode.COMPANION_VIEW, CompanionGameDimMode.fromStored("COMPANION_VIEW"))
        assertEquals(CompanionGameDimMode.COMPANION_VIEW, CompanionGameDimMode.fromStored("RA_TRACKER"))
        assertEquals(CompanionGameDimMode.COMPANION_VIEW, CompanionGameDimMode.fromStored("OFF"))
        assertEquals(CompanionGameDimMode.AUTO_SLEEP_30S, CompanionGameDimMode.fromStored("AUTO_SLEEP_30S"))
        assertEquals(CompanionGameDimMode.AUTO_SLEEP_30S, CompanionGameDimMode.fromStored("DIM"))
        assertEquals(CompanionGameDimMode.BLACKOUT, CompanionGameDimMode.fromStored("BLACKOUT"))
        assertEquals(CompanionGameDimMode.COMPANION_VIEW, CompanionGameDimMode.fromStored(null))
        assertEquals(CompanionGameDimMode.COMPANION_VIEW, CompanionGameDimMode.fromStored("UNKNOWN"))
    }

    @Test
    fun surfaceModeResolver_handlesBrowsingQuickSplitHomeRelockActiveGameSleepAndStepAside() {
        // 1. Launcher foreground -> BROWSING_HUB (Quick Settings floats on Screen 1; Screen 2 stays BROWSING_HUB)
        assertEquals(
            CompanionSurfaceMode.BROWSING_HUB,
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
                autoSleepTimedOut = false
            )
        )
        assertEquals(
            CompanionSurfaceMode.BROWSING_HUB,
            CompanionSurfaceModeResolver.resolveMode(
                isLauncherInForeground = true,
                isQuickPanelOpen = true,
                hasActiveSession = false,
                isAndroidAppSession = false,
                consoleId = null,
                emulatorPackageName = null,
                hasExternalAppOnCompanion = false,
                dimMode = CompanionGameDimMode.COMPANION_VIEW,
                isManuallySleeping = false,
                awakeOverrideForSession = false,
                autoSleepTimedOut = false
            )
        )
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

        // 2. Active single-screen game running in background -> ACTIVE_GAME_COMPANION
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
                autoSleepTimedOut = false
            )
        )

        // 3. Pressing Home while single-screen game stays alive -> re-locks back to BROWSING_HUB
        assertEquals(
            CompanionSurfaceMode.BROWSING_HUB,
            CompanionSurfaceModeResolver.resolveMode(
                isLauncherInForeground = true,
                isQuickPanelOpen = false,
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "snes",
                emulatorPackageName = "com.retroarch.aarch64",
                hasExternalAppOnCompanion = false,
                dimMode = CompanionGameDimMode.BLACKOUT,
                isManuallySleeping = true,
                awakeOverrideForSession = false,
                autoSleepTimedOut = true
            )
        )

        // 4. Auto-Sleep 30s timeout -> SLEEP_CURTAIN; manual wake -> ACTIVE_GAME_COMPANION
        assertEquals(
            CompanionSurfaceMode.SLEEP_CURTAIN,
            CompanionSurfaceModeResolver.resolveMode(
                isLauncherInForeground = false,
                isQuickPanelOpen = false,
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "gba",
                emulatorPackageName = "com.retroarch.aarch64",
                hasExternalAppOnCompanion = false,
                dimMode = CompanionGameDimMode.AUTO_SLEEP_30S,
                isManuallySleeping = false,
                awakeOverrideForSession = false,
                autoSleepTimedOut = true
            )
        )

        // 5. Dual-screen console (3DS) or Screen 2 app -> STEP_ASIDE
        assertEquals(
            CompanionSurfaceMode.STEP_ASIDE,
            CompanionSurfaceModeResolver.resolveMode(
                isLauncherInForeground = false,
                isQuickPanelOpen = false,
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "3ds",
                emulatorPackageName = "io.github.rfandango.azahar",
                hasExternalAppOnCompanion = false,
                dimMode = CompanionGameDimMode.COMPANION_VIEW,
                isManuallySleeping = false,
                awakeOverrideForSession = false,
                autoSleepTimedOut = false
            )
        )
        assertEquals(
            CompanionSurfaceMode.STEP_ASIDE,
            CompanionSurfaceModeResolver.resolveMode(
                isLauncherInForeground = true,
                isQuickPanelOpen = false,
                hasActiveSession = false,
                isAndroidAppSession = false,
                consoleId = null,
                emulatorPackageName = null,
                hasExternalAppOnCompanion = true,
                dimMode = CompanionGameDimMode.COMPANION_VIEW,
                isManuallySleeping = false,
                awakeOverrideForSession = false,
                autoSleepTimedOut = false
            )
        )

        // 6. Smart default tab: Achievements if RA-tracked, else Clock & Timer
        assertEquals(CompanionGameTab.ACHIEVEMENTS, CompanionSurfaceModeResolver.resolveDefaultGameTab(true))
        assertEquals(CompanionGameTab.CLOCK_TIMER, CompanionSurfaceModeResolver.resolveDefaultGameTab(false))
    }

    @Test
    fun timerEngine_pausesStopwatchOnHomeWhileCountdownRunsContinuouslyAndPulsesAtZero() {
        var now = 10_000L
        val engine = CompanionTimerEngine(clockMs = { now })

        // Launch game & background launcher
        engine.onLauncherForegroundChanged(false)
        engine.onSessionChanged(10_000L)
        engine.startCountdownPreset(15) // 15m = 900_000ms

        // Play for 20s
        now += 20_000L
        var snap = engine.snapshot()
        assertEquals(20_000L, snap.stopwatchElapsedMs)
        assertTrue(snap.stopwatchRunning)
        assertEquals(880_000L, snap.countdownRemainingMs)
        assertTrue(snap.countdownRunning)

        // Press Home for 120s -> Stopwatch pauses at 20s, Countdown keeps counting down!
        engine.onLauncherForegroundChanged(true)
        now += 120_000L
        snap = engine.snapshot()
        assertEquals(20_000L, snap.stopwatchElapsedMs)
        assertFalse(snap.stopwatchRunning)
        assertTrue(snap.stopwatchPausedForHome)
        assertEquals(760_000L, snap.countdownRemainingMs)
        assertTrue(snap.countdownRunning)

        // Return to game for 10s -> Stopwatch resumes to 30s
        engine.onLauncherForegroundChanged(false)
        now += 10_000L
        snap = engine.snapshot()
        assertEquals(30_000L, snap.stopwatchElapsedMs)
        assertTrue(snap.stopwatchRunning)
        assertEquals(750_000L, snap.countdownRemainingMs)

        // Advance past countdown completion -> alarm triggers once & wake pulse activates
        var alarmCount = 0
        now += 750_000L
        snap = engine.snapshot { alarmCount++ }
        assertEquals(1, alarmCount)
        assertEquals(0L, snap.countdownRemainingMs)
        assertFalse(snap.countdownRunning)
        assertTrue(snap.countdownAlarmPulseActive)

        // Dismiss clears pulse
        engine.dismissCountdownAlarm()
        assertFalse(engine.snapshot().countdownAlarmPulseActive)
    }

    @Test
    fun raCooldownAndDownloadsCancelGuard_enforceExactWindows() {
        // 5-second RA manual refresh cooldown
        assertTrue(RaRefreshCooldownPolicy.canRefresh(lastRefreshEpochMs = 0L, nowEpochMs = 1_000L))
        assertEquals(5, RaRefreshCooldownPolicy.remainingCooldownSeconds(lastRefreshEpochMs = 10_000L, nowEpochMs = 10_000L))
        assertEquals(2, RaRefreshCooldownPolicy.remainingCooldownSeconds(lastRefreshEpochMs = 10_000L, nowEpochMs = 13_100L))
        assertTrue(RaRefreshCooldownPolicy.canRefresh(lastRefreshEpochMs = 10_000L, nowEpochMs = 15_000L))

        // 2-tap Downloads Cancel guard (4s window)
        var guard = DownloadsCancelGuardState()
        val (armed, firstConfirmed) = guard.onCancelTapped("game_1", nowEpochMs = 1_000L)
        assertFalse(firstConfirmed)
        assertTrue(armed.isArmedFor("game_1", nowEpochMs = 2_000L))
        assertFalse(armed.isArmedFor("game_2", nowEpochMs = 2_000L))
        assertFalse(armed.isArmedFor("game_1", nowEpochMs = 5_100L)) // expired after 4s

        val (cleared, secondConfirmed) = armed.onCancelTapped("game_1", nowEpochMs = 3_000L)
        assertTrue(secondConfirmed)
        assertFalse(cleared.isArmedFor("game_1", nowEpochMs = 3_000L))
    }
}
