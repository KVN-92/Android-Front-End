package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.shizuku.EmulatorSwitchDecision
import com.kvn92.androidfrontend.core.shizuku.PendingAutoCloseCountdown
import com.kvn92.androidfrontend.core.shizuku.ShizukuClosePolicy
import com.kvn92.androidfrontend.core.shizuku.ShizukuEmulatorControlService
import com.kvn92.androidfrontend.core.shizuku.ShizukuInstallState
import com.kvn92.androidfrontend.core.shizuku.ShizukuStatusSnapshot
import com.kvn92.androidfrontend.core.shizuku.TrackedEmulatorSession
import com.kvn92.androidfrontend.data.local.LauncherPreferences
import com.kvn92.androidfrontend.data.model.GameQuickDrawerRow
import com.kvn92.androidfrontend.data.model.buildGameQuickDrawerRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuIntegrationTest {

    private val readyStatus = ShizukuStatusSnapshot(
        installState = ShizukuInstallState.READY,
        shizukuVersion = 13,
        privilegeUid = 2000
    )

    private val notInstalledStatus = ShizukuStatusSnapshot(
        installState = ShizukuInstallState.NOT_INSTALLED
    )

    private val sampleSession = TrackedEmulatorSession(
        packageName = "com.retroarch.aarch64",
        displayName = "RetroArch (64-bit)",
        gameTitle = "Super Metroid",
        consoleId = "snes",
        romKey = "/roms/snes/SuperMetroid.sfc",
        launchedDisplayId = 0,
        launchedOnBottomScreen = false,
        launchedAtMs = 1_000L,
        verifiedAlive = true
    )

    @Test
    fun safeTargetPackageBlocksSelfShizukuSystemAndMalformedStrings() {
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage("com.kvn92.androidfrontend"))
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage("moe.shizuku.privileged.api"))
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage("android"))
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage("com.android.systemui"))
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage("com.android.settings"))
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage("com.retroarch; rm -rf /"))
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage(""))
        assertFalse(ShizukuEmulatorControlService.isSafeTargetPackage("singleword"))

        assertTrue(ShizukuEmulatorControlService.isSafeTargetPackage("com.retroarch.aarch64"))
        assertTrue(ShizukuEmulatorControlService.isSafeTargetPackage("org.dolphinemu.dolphinemu"))
        assertTrue(ShizukuEmulatorControlService.isSafeTargetPackage("xyz.aethersx2.android"))
    }

    @Test
    fun zeroNagSettingsSummaryPillsAreCalmWhenUnconfigured() {
        assertEquals("Optional", notInstalledStatus.settingsSummaryPill(masterEnabled = true))
        assertEquals(
            "Service Off",
            ShizukuStatusSnapshot(installState = ShizukuInstallState.INSTALLED_STOPPED)
                .settingsSummaryPill(masterEnabled = true)
        )
        assertEquals(
            "Needs Access",
            ShizukuStatusSnapshot(installState = ShizukuInstallState.RUNNING_NO_PERMISSION)
                .settingsSummaryPill(masterEnabled = true)
        )
        assertEquals("Paused", readyStatus.settingsSummaryPill(masterEnabled = false))
        assertEquals("Active • ADB", readyStatus.settingsSummaryPill(masterEnabled = true))
        assertEquals(
            "Active • Root",
            readyStatus.copy(privilegeUid = 0).settingsSummaryPill(masterEnabled = true)
        )
    }

    @Test
    fun autoCloseOnGameSwitchRespectsMasterSwitchToggleExclusionsAndOppositeDisplay() {
        val enabledPrefs = LauncherPreferences(
            shizukuEnabled = true,
            shizukuCloseOnGameSwitch = true
        )

        // Switching to a different ROM on same display -> allowed
        assertTrue(
            ShizukuClosePolicy.shouldAutoCloseOnGameSwitch(
                previousSession = sampleSession,
                nextPackageName = "com.retroarch.aarch64",
                nextRomKey = "/roms/snes/ChronoTrigger.sfc",
                targetOnBottomScreen = false,
                status = readyStatus,
                prefs = enabledPrefs
            )
        )

        // Launching same ROM in same emulator -> skip unnecessary recycle
        assertFalse(
            ShizukuClosePolicy.shouldAutoCloseOnGameSwitch(
                previousSession = sampleSession,
                nextPackageName = "com.retroarch.aarch64",
                nextRomKey = "/roms/snes/SuperMetroid.sfc",
                targetOnBottomScreen = false,
                status = readyStatus,
                prefs = enabledPrefs
            )
        )

        // Dual-screen isolation: previous on top, next on bottom -> NEVER auto-close
        assertFalse(
            ShizukuClosePolicy.shouldAutoCloseOnGameSwitch(
                previousSession = sampleSession,
                nextPackageName = "org.dolphinemu.dolphinemu",
                nextRomKey = "/roms/gc/WindWaker.rvz",
                targetOnBottomScreen = true,
                status = readyStatus,
                prefs = enabledPrefs
            )
        )

        // Excluded emulator -> NEVER auto-close
        val excludedPrefs = enabledPrefs.copy(shizukuExcludedPackagesJson = """["com.retroarch.aarch64"]""")
        assertFalse(
            ShizukuClosePolicy.shouldAutoCloseOnGameSwitch(
                previousSession = sampleSession,
                nextPackageName = "org.dolphinemu.dolphinemu",
                nextRomKey = "/roms/gc/WindWaker.rvz",
                targetOnBottomScreen = false,
                status = readyStatus,
                prefs = excludedPrefs
            )
        )

        // Shizuku not installed -> silent no-op
        assertFalse(
            ShizukuClosePolicy.shouldAutoCloseOnGameSwitch(
                previousSession = sampleSession,
                nextPackageName = "org.dolphinemu.dolphinemu",
                nextRomKey = "/roms/gc/WindWaker.rvz",
                targetOnBottomScreen = false,
                status = notInstalledStatus,
                prefs = enabledPrefs
            )
        )
    }

    @Test
    fun returnAutoCloseIsAlwaysDisabledSoBackgroundEmulatorsStayAlive() {
        val prefs = LauncherPreferences(
            shizukuEnabled = true,
            shizukuCloseOnLauncherReturn = true
        )

        // Backing out to the launcher never auto-closes emulators anymore
        assertFalse(
            ShizukuClosePolicy.shouldScheduleReturnAutoClose(
                activeSession = sampleSession,
                externalAppOnSecondaryPackage = null,
                status = readyStatus,
                prefs = prefs
            )
        )
        assertFalse(
            ShizukuClosePolicy.shouldScheduleReturnAutoClose(
                activeSession = sampleSession.copy(launchedOnBottomScreen = true),
                externalAppOnSecondaryPackage = null,
                status = readyStatus,
                prefs = prefs
            )
        )
        assertFalse(
            ShizukuClosePolicy.shouldScheduleReturnAutoClose(
                activeSession = sampleSession,
                externalAppOnSecondaryPackage = "com.retroarch.aarch64",
                status = readyStatus,
                prefs = prefs
            )
        )
        assertFalse(
            ShizukuClosePolicy.shouldScheduleReturnAutoClose(
                activeSession = sampleSession.copy(verifiedAlive = false),
                externalAppOnSecondaryPackage = null,
                status = readyStatus,
                prefs = prefs
            )
        )
    }

    @Test
    fun evaluateGameSwitchResumesSameGamePromptsOnSwitchAndProtectsScreen2() {
        val prefs = LauncherPreferences(
            shizukuEnabled = true,
            shizukuCloseOnGameSwitch = true
        )
        val runningSnes = sampleSession.copy(gameId = "game_super_metroid")

        // 1. Clicking the exact same running game resumes immediately without prompting
        val sameGameDecision = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(runningSnes),
            nextGameId = "game_super_metroid",
            nextPackageName = runningSnes.packageName,
            nextRomKey = runningSnes.romKey,
            externalAppOnSecondaryPackage = null,
            status = readyStatus,
            prefs = prefs
        )
        assertTrue(sameGameDecision is EmulatorSwitchDecision.ResumeSameGame)

        // 2. Switching to a different game on a different emulator prompts to close other emulators
        val diffEmulatorDecision = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(runningSnes),
            nextGameId = "game_wind_waker",
            nextPackageName = "org.dolphinemu.dolphinemu",
            nextRomKey = "/roms/gc/WindWaker.rvz",
            externalAppOnSecondaryPackage = null,
            status = readyStatus,
            prefs = prefs
        )
        assertTrue(diffEmulatorDecision is EmulatorSwitchDecision.PromptUser)
        val diffPrompt = diffEmulatorDecision as EmulatorSwitchDecision.PromptUser
        assertFalse(diffPrompt.isSameEmulatorDifferentGame)
        assertEquals(listOf(runningSnes), diffPrompt.sessionsToClose)

        // 3. Switching to a different game on the SAME emulator prompts to restart emulator or continue anyway
        val sameEmulatorDiffGame = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(runningSnes),
            nextGameId = "game_chrono_trigger",
            nextPackageName = runningSnes.packageName,
            nextRomKey = "/roms/snes/ChronoTrigger.sfc",
            externalAppOnSecondaryPackage = null,
            status = readyStatus,
            prefs = prefs
        )
        assertTrue(sameEmulatorDiffGame is EmulatorSwitchDecision.PromptUser)
        val restartPrompt = sameEmulatorDiffGame as EmulatorSwitchDecision.PromptUser
        assertTrue(restartPrompt.isSameEmulatorDifferentGame)
        assertEquals(listOf(runningSnes), restartPrompt.sessionsToClose)

        // 4. Emulators running on Screen 2 are NEVER included as closable targets
        val screen2Session = runningSnes.copy(launchedOnBottomScreen = true)
        val screen2Decision = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(screen2Session),
            nextGameId = "game_wind_waker",
            nextPackageName = "org.dolphinemu.dolphinemu",
            nextRomKey = "/roms/gc/WindWaker.rvz",
            externalAppOnSecondaryPackage = null,
            status = readyStatus,
            prefs = prefs
        )
        assertEquals(EmulatorSwitchDecision.LaunchDirectly, screen2Decision)

        // 5. Without Shizuku active, different games launch directly with zero nagging
        val noShizukuDecision = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(runningSnes),
            nextGameId = "game_wind_waker",
            nextPackageName = "org.dolphinemu.dolphinemu",
            nextRomKey = "/roms/gc/WindWaker.rvz",
            externalAppOnSecondaryPackage = null,
            status = notInstalledStatus,
            prefs = prefs
        )
        assertEquals(EmulatorSwitchDecision.LaunchDirectly, noShizukuDecision)
    }

    @Test
    fun heavy3dRamCleanerOnlyTargetsHeavySystemsAndSkipsNextOppositeAndExcludedEmulators() {
        val prefs = LauncherPreferences(
            shizukuEnabled = true,
            shizukuHeavy3dRamClear = true,
            shizukuExcludedPackagesJson = """["org.ppsspp.ppsspp"]"""
        )
        val installedEmulators = listOf(
            "com.retroarch.aarch64",
            "org.dolphinemu.dolphinemu",
            "org.ppsspp.ppsspp",
            "xyz.aethersx2.android",
            "com.kvn92.androidfrontend" // safety test: launcher itself must never be included
        )

        // Lightweight 2D system (SNES) -> never triggers Heavy 3D cleaner
        assertTrue(
            ShizukuClosePolicy.heavy3dCandidatesToClear(
                nextConsoleId = "snes",
                nextPackageName = "com.retroarch.aarch64",
                installedEmulatorPackages = installedEmulators,
                externalAppOnSecondaryPackage = null,
                status = readyStatus,
                prefs = prefs
            ).isEmpty()
        )

        // Heavy 3D system (PS2 via AetherSX2) while Dolphin is active on opposite display
        val candidates = ShizukuClosePolicy.heavy3dCandidatesToClear(
            nextConsoleId = "ps2",
            nextPackageName = "xyz.aethersx2.android",
            installedEmulatorPackages = installedEmulators,
            externalAppOnSecondaryPackage = "org.dolphinemu.dolphinemu",
            status = readyStatus,
            prefs = prefs
        )
        assertEquals(listOf("com.retroarch.aarch64"), candidates)
    }

    @Test
    fun postRebootReminderOnlyFiresOnceForPreviouslyAuthorizedUsers() {
        val stoppedStatus = ShizukuStatusSnapshot(installState = ShizukuInstallState.INSTALLED_STOPPED)

        // Brand-new user who never authorized Shizuku -> NEVER nag
        assertFalse(
            ShizukuClosePolicy.shouldShowPostRebootReminder(
                status = stoppedStatus,
                prefs = LauncherPreferences(shizukuWasEverAuthorized = false),
                alreadyShownThisBoot = false
            )
        )

        // Previously authorized user after reboot -> show once
        assertTrue(
            ShizukuClosePolicy.shouldShowPostRebootReminder(
                status = stoppedStatus,
                prefs = LauncherPreferences(shizukuWasEverAuthorized = true, shizukuEnabled = true),
                alreadyShownThisBoot = false
            )
        )

        // Already shown this boot -> do not repeat
        assertFalse(
            ShizukuClosePolicy.shouldShowPostRebootReminder(
                status = stoppedStatus,
                prefs = LauncherPreferences(shizukuWasEverAuthorized = true, shizukuEnabled = true),
                alreadyShownThisBoot = true
            )
        )

        // User paused master switch -> respect silence
        assertFalse(
            ShizukuClosePolicy.shouldShowPostRebootReminder(
                status = stoppedStatus,
                prefs = LauncherPreferences(shizukuWasEverAuthorized = true, shizukuEnabled = false),
                alreadyShownThisBoot = false
            )
        )
    }

    @Test
    fun gameQuickDrawerOnlyShowsCloseEmulatorRowWhenShizukuAndLiveSessionActive() {
        val defaultRows = buildGameQuickDrawerRows(
            discCount = 1,
            hasRetroArchCores = false,
            collectionIds = emptyList()
        )
        assertFalse(defaultRows.contains(GameQuickDrawerRow.CloseRunningEmulator))

        val activeRows = buildGameQuickDrawerRows(
            discCount = 1,
            hasRetroArchCores = false,
            collectionIds = emptyList(),
            canCloseRunningEmulator = true
        )
        assertTrue(activeRows.contains(GameQuickDrawerRow.CloseRunningEmulator))
        assertEquals(GameQuickDrawerRow.Favorite, activeRows[0])
        assertEquals(GameQuickDrawerRow.Play, activeRows[1])
        assertEquals(GameQuickDrawerRow.CloseRunningEmulator, activeRows[2])
    }

    @Test
    fun manualCloseUiVisibilityAndGraceCountdownProgressBehaveCorrectly() {
        val enabledPrefs = LauncherPreferences(shizukuEnabled = true)
        assertFalse(ShizukuClosePolicy.shouldShowManualCloseInUi(notInstalledStatus, enabledPrefs, sampleSession))
        assertFalse(ShizukuClosePolicy.shouldShowManualCloseInUi(readyStatus, enabledPrefs, null))
        assertFalse(
            ShizukuClosePolicy.shouldShowManualCloseInUi(
                readyStatus,
                enabledPrefs,
                sampleSession.copy(verifiedAlive = false)
            )
        )
        assertTrue(ShizukuClosePolicy.shouldShowManualCloseInUi(readyStatus, enabledPrefs, sampleSession))

        val countdown = PendingAutoCloseCountdown(session = sampleSession, secondsRemaining = 3, totalSeconds = 5)
        assertEquals(0.6f, countdown.progressFraction, 0.001f)
    }
}
