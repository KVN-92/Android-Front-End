package com.kvn92.androidfrontend.data.model

/**
 * Switchable tabs inside the Active-Game Companion View on Screen 2 while playing a single-screen game.
 */
enum class CompanionGameTab(val label: String) {
    ACHIEVEMENTS("Achievements"),
    CLOCK_TIMER("Clock & Timer"),
    SLEEP("Sleep")
}

/**
 * High-level display mode of Screen 2 (Bottom / Companion display).
 */
enum class CompanionSurfaceMode {
    /** Locked to Screen 1's active launcher page (Library, RomM, RA, Downloads, Settings). */
    BROWSING_HUB,
    /** Dedicated touch-only App Drawer presented on Screen 2 while browsing hubs on Screen 1. */
    APP_DRAWER,
    /** Single-screen game is actively running on Top and launcher is in the background. */
    ACTIVE_GAME_COMPANION,
    /** Pure-black OLED sleep curtain during active single-screen gameplay (tap anywhere to wake). */
    SLEEP_CURTAIN,
    /** Dual-screen console (DS/3DS/Wii U) or Android app owns Screen 2; launcher steps aside. */
    STEP_ASIDE
}

/**
 * Pure-Kotlin state resolver governing how Screen 2 switches between locked launcher pages,
 * Dual-Screen touch App Drawer, Active-Game Companion View, OLED Sleep, and Dual-Screen Step-Aside.
 */
object CompanionSurfaceModeResolver {

    fun resolveDefaultGameTab(hasRaGameId: Boolean): CompanionGameTab =
        if (hasRaGameId) CompanionGameTab.ACHIEVEMENTS else CompanionGameTab.CLOCK_TIMER

    fun resolveMode(
        isLauncherInForeground: Boolean,
        isQuickPanelOpen: Boolean = false,
        hasActiveSession: Boolean,
        isAndroidAppSession: Boolean,
        consoleId: String?,
        emulatorPackageName: String?,
        hasExternalAppOnCompanion: Boolean,
        dimMode: CompanionGameDimMode,
        isManuallySleeping: Boolean,
        awakeOverrideForSession: Boolean,
        autoSleepTimedOut: Boolean,
        isAppDrawerOpen: Boolean = false
    ): CompanionSurfaceMode {
        // External app launched on Screen 2 or dual-screen emulator/system always steps aside.
        if (hasExternalAppOnCompanion) {
            return CompanionSurfaceMode.STEP_ASIDE
        }
        val isDualScreenGame = hasActiveSession &&
            !isAndroidAppSession &&
            (CompanionDimPolicy.isDualScreenConsole(consoleId) ||
                CompanionDimPolicy.isDualScreenEmulatorPackage(emulatorPackageName))
        if (isDualScreenGame && !isLauncherInForeground) {
            return CompanionSurfaceMode.STEP_ASIDE
        }

        // In foreground launcher browsing:
        // - Top Page Visor and Right-Side Quick Settings live exclusively on Screen 1 (Screen 2 stays clear).
        // - SELECT opens the touch-only App Drawer on Screen 2 while browsing hubs.
        if (isLauncherInForeground) {
            return if (isAppDrawerOpen) {
                CompanionSurfaceMode.APP_DRAWER
            } else {
                CompanionSurfaceMode.BROWSING_HUB
            }
        }

        // Launcher is in the background with an eligible single-screen game running on Top.
        val eligibleSingleScreen = CompanionDimPolicy.isEligibleSingleScreenGameSession(
            hasActiveSession = hasActiveSession,
            isAndroidAppSession = isAndroidAppSession,
            consoleId = consoleId,
            hasExternalAppOnCompanion = false,
            emulatorPackageName = emulatorPackageName
        )
        if (!eligibleSingleScreen) {
            return CompanionSurfaceMode.BROWSING_HUB
        }

        val policySleep = CompanionDimPolicy.shouldSleepCompanion(
            hasActiveSession = true,
            isAndroidAppSession = false,
            consoleId = consoleId,
            dimMode = dimMode,
            awakeOverrideForSession = awakeOverrideForSession,
            hasExternalAppOnCompanion = false,
            emulatorPackageName = emulatorPackageName,
            autoSleepTimedOut = autoSleepTimedOut
        )
        return if (isManuallySleeping || policySleep) {
            CompanionSurfaceMode.SLEEP_CURTAIN
        } else {
            CompanionSurfaceMode.ACTIVE_GAME_COMPANION
        }
    }
}

/**
 * Snapshot of the live Session Stopwatch & Countdown Timer state.
 */
data class CompanionTimerSnapshot(
    val stopwatchElapsedMs: Long = 0L,
    val stopwatchRunning: Boolean = false,
    val stopwatchManuallyPaused: Boolean = false,
    val stopwatchPausedForHome: Boolean = false,
    val countdownTotalMs: Long = 0L,
    val countdownRemainingMs: Long = 0L,
    val countdownRunning: Boolean = false,
    val countdownPresetMinutes: Int? = null,
    val countdownAlarmPulseActive: Boolean = false
) {
    val hasActiveCountdown: Boolean
        get() = countdownTotalMs > 0L && (countdownRemainingMs > 0L || countdownAlarmPulseActive)

    val needsTicker: Boolean
        get() = stopwatchRunning || countdownRunning || countdownAlarmPulseActive
}

/**
 * Pure-Kotlin timer engine with injectable monotonic clock:
 * - Session Stopwatch pauses automatically when the user presses Home (launcher foreground)
 *   and resumes smoothly when returning to the game.
 * - Countdown Timer (15m / 30m / 60m presets) counts down continuously across Home checks
 *   until reaching 00:00, then triggers a gentle wake pulse.
 */
class CompanionTimerEngine(
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private var activeSessionKey: Long? = null
    private var stopwatchAccumulatedMs: Long = 0L
    private var stopwatchStartedAtMs: Long? = null
    private var stopwatchManuallyPaused: Boolean = false
    private var launcherInForeground: Boolean = true

    private var countdownTotalMs: Long = 0L
    private var countdownRemainingAccumMs: Long = 0L
    private var countdownEndEpochMs: Long? = null
    private var countdownPresetMinutes: Int? = null
    private var alarmPulseUntilMs: Long = 0L

    fun onSessionChanged(sessionStartEpochMs: Long?) {
        if (sessionStartEpochMs == activeSessionKey) return
        val now = clockMs()
        activeSessionKey = sessionStartEpochMs
        stopwatchAccumulatedMs = 0L
        stopwatchManuallyPaused = false
        stopwatchStartedAtMs = if (sessionStartEpochMs != null && !launcherInForeground) now else null
    }

    fun onLauncherForegroundChanged(inForeground: Boolean) {
        if (launcherInForeground == inForeground) return
        val now = clockMs()
        launcherInForeground = inForeground
        if (inForeground) {
            // Freeze stopwatch while user checks Downloads/Settings on Home; countdown keeps running!
            stopwatchStartedAtMs?.let { started ->
                stopwatchAccumulatedMs += (now - started).coerceAtLeast(0L)
                stopwatchStartedAtMs = null
            }
        } else {
            // Returning to game: resume stopwatch automatically unless user manually paused it.
            if (activeSessionKey != null && !stopwatchManuallyPaused && stopwatchStartedAtMs == null) {
                stopwatchStartedAtMs = now
            }
        }
    }

    fun toggleStopwatchPause() {
        val now = clockMs()
        if (stopwatchManuallyPaused) {
            stopwatchManuallyPaused = false
            if (activeSessionKey != null && !launcherInForeground) {
                stopwatchStartedAtMs = now
            }
        } else {
            stopwatchStartedAtMs?.let { started ->
                stopwatchAccumulatedMs += (now - started).coerceAtLeast(0L)
                stopwatchStartedAtMs = null
            }
            stopwatchManuallyPaused = true
        }
    }

    fun resetStopwatch() {
        val now = clockMs()
        stopwatchAccumulatedMs = 0L
        stopwatchStartedAtMs = if (activeSessionKey != null && !launcherInForeground && !stopwatchManuallyPaused) {
            now
        } else {
            null
        }
    }

    fun startCountdownPreset(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, 240)
        val totalMs = safeMinutes * 60_000L
        val now = clockMs()
        countdownPresetMinutes = safeMinutes
        countdownTotalMs = totalMs
        countdownRemainingAccumMs = totalMs
        countdownEndEpochMs = now + totalMs
        alarmPulseUntilMs = 0L
    }

    fun toggleCountdownPause() {
        val now = clockMs()
        val endMs = countdownEndEpochMs
        if (endMs != null) {
            countdownRemainingAccumMs = (endMs - now).coerceAtLeast(0L)
            countdownEndEpochMs = null
        } else if (countdownRemainingAccumMs > 0L) {
            countdownEndEpochMs = now + countdownRemainingAccumMs
            alarmPulseUntilMs = 0L
        }
    }

    fun resetCountdown() {
        countdownTotalMs = 0L
        countdownRemainingAccumMs = 0L
        countdownEndEpochMs = null
        countdownPresetMinutes = null
        alarmPulseUntilMs = 0L
    }

    fun dismissCountdownAlarm() {
        alarmPulseUntilMs = 0L
        if (countdownEndEpochMs == null && countdownRemainingAccumMs == 0L) {
            countdownTotalMs = 0L
            countdownPresetMinutes = null
        }
    }

    /**
     * Evaluates current timer snapshot and returns true via [onAlarmTriggered] on the exact tick
     * the countdown transitions to zero.
     */
    fun snapshot(onAlarmTriggered: () -> Unit = {}): CompanionTimerSnapshot {
        val now = clockMs()
        val liveStopwatchMs = stopwatchAccumulatedMs + (stopwatchStartedAtMs?.let { (now - it).coerceAtLeast(0L) } ?: 0L)

        var remainingMs = countdownRemainingAccumMs
        var isCountdownRunning = false
        val endMs = countdownEndEpochMs
        if (endMs != null) {
            val left = (endMs - now).coerceAtLeast(0L)
            if (left == 0L) {
                countdownRemainingAccumMs = 0L
                countdownEndEpochMs = null
                alarmPulseUntilMs = now + ALARM_PULSE_DURATION_MS
                remainingMs = 0L
                isCountdownRunning = false
                onAlarmTriggered()
            } else {
                remainingMs = left
                isCountdownRunning = true
            }
        }

        val pulseActive = alarmPulseUntilMs > now
        if (!pulseActive && alarmPulseUntilMs != 0L) {
            alarmPulseUntilMs = 0L
        }

        return CompanionTimerSnapshot(
            stopwatchElapsedMs = liveStopwatchMs,
            stopwatchRunning = stopwatchStartedAtMs != null,
            stopwatchManuallyPaused = stopwatchManuallyPaused,
            stopwatchPausedForHome = activeSessionKey != null && launcherInForeground && !stopwatchManuallyPaused,
            countdownTotalMs = countdownTotalMs,
            countdownRemainingMs = remainingMs,
            countdownRunning = isCountdownRunning,
            countdownPresetMinutes = countdownPresetMinutes,
            countdownAlarmPulseActive = pulseActive
        )
    }

    companion object {
        const val ALARM_PULSE_DURATION_MS: Long = 10_000L
        val QUICK_PRESET_MINUTES: List<Int> = listOf(15, 30, 60)

        fun formatDurationHms(ms: Long): String {
            val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%02d:%02d".format(minutes, seconds)
            }
        }
    }
}

/**
 * Pure-Kotlin 5-second cooldown guard for manual RetroAchievements checklist refreshes.
 */
object RaRefreshCooldownPolicy {
    const val COOLDOWN_MS: Long = 5_000L

    fun remainingCooldownSeconds(lastRefreshEpochMs: Long, nowEpochMs: Long): Int {
        if (lastRefreshEpochMs <= 0L) return 0
        val elapsed = (nowEpochMs - lastRefreshEpochMs).coerceAtLeast(0L)
        if (elapsed >= COOLDOWN_MS) return 0
        return (((COOLDOWN_MS - elapsed) + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun canRefresh(lastRefreshEpochMs: Long, nowEpochMs: Long): Boolean =
        remainingCooldownSeconds(lastRefreshEpochMs, nowEpochMs) == 0
}

/**
 * Pure-Kotlin 2-tap confirm guard for destructive Downloads Cancel touches on Screen 2.
 */
data class DownloadsCancelGuardState(
    val armedGameId: String? = null,
    val armedAtEpochMs: Long = 0L
) {
    fun isArmedFor(gameId: String, nowEpochMs: Long): Boolean =
        armedGameId == gameId && (nowEpochMs - armedAtEpochMs) in 0L until CONFIRM_WINDOW_MS

    fun remainingSecondsFor(gameId: String, nowEpochMs: Long): Int {
        if (!isArmedFor(gameId, nowEpochMs)) return 0
        val left = (CONFIRM_WINDOW_MS - (nowEpochMs - armedAtEpochMs)).coerceAtLeast(0L)
        return ((left + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun onCancelTapped(gameId: String, nowEpochMs: Long): Pair<DownloadsCancelGuardState, Boolean> {
        return if (isArmedFor(gameId, nowEpochMs)) {
            DownloadsCancelGuardState() to true
        } else {
            DownloadsCancelGuardState(armedGameId = gameId, armedAtEpochMs = nowEpochMs) to false
        }
    }

    companion object {
        const val CONFIRM_WINDOW_MS: Long = 4_000L
    }
}
