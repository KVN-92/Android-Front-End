package com.kvn92.androidfrontend.data.model

/**
 * User-selectable display mode preference persisted in DataStore.
 */
enum class ScreenModePreference(val label: String, val subtitle: String) {
    AUTO(
        label = "Auto Detect",
        subtitle = "Real dual on 2+ displays, simulated dual in portrait, single in landscape"
    ),
    REAL_DUAL_DISPLAY(
        label = "Real Dual Display",
        subtitle = "Force Companion screen onto the secondary display (e.g., AYN Thor)"
    ),
    SINGLE_LANDSCAPE(
        label = "Single Landscape",
        subtitle = "Standard single-screen landscape dashboard (e.g., phone landscape)"
    ),
    SIMULATED_DUAL_PORTRAIT(
        label = "Simulated Dual (Portrait)",
        subtitle = "Stack Primary, Companion, and Virtual Controller for phone testing"
    )
}

/**
 * Resolved runtime rendering mode computed by ScreenModeResolver.
 */
enum class ActiveScreenMode(val friendlyLabel: String) {
    SINGLE_LANDSCAPE("Single Screen"),
    REAL_DUAL_DISPLAY("Dual Screen"),
    SIMULATED_DUAL_PORTRAIT("Dual-Screen Simulator")
}

/**
 * Default display target for launching Android apps on dual-screen hardware.
 */
enum class AppLaunchScreen(val label: String, val subtitle: String) {
    TOP_PRIMARY(
        label = "Top / Primary",
        subtitle = "Open Android apps on the main gameplay display by default"
    ),
    BOTTOM_SECONDARY(
        label = "Bottom / Companion",
        subtitle = "Open Android apps on the secondary Companion display when connected"
    )
}

/**
 * Per-app launch screen preference stored on AppShortcut / Room.
 */
enum class PreferredAppScreen(val label: String, val shortBadge: String?) {
    DEFAULT("Default", null),
    TOP_PRIMARY("Top Screen", "TOP"),
    BOTTOM_SECONDARY("Bottom Screen", "BTM");

    fun resolveEffective(globalDefault: AppLaunchScreen): AppLaunchScreen = when (this) {
        DEFAULT -> globalDefault
        TOP_PRIMARY -> AppLaunchScreen.TOP_PRIMARY
        BOTTOM_SECONDARY -> AppLaunchScreen.BOTTOM_SECONDARY
    }

    fun next(): PreferredAppScreen {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromStored(raw: String?): PreferredAppScreen =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

/**
 * Bottom / Companion screen behavior while playing a single-screen game.
 */
enum class CompanionGameDimMode(val label: String, val subtitle: String) {
    BLACKOUT(
        label = "Blackout (OLED Off)",
        subtitle = "Pitch-black bottom screen during single-screen games; touch screen to wake"
    ),
    DIM(
        label = "Dim (Low Glow)",
        subtitle = "Darken bottom screen during single-screen games; touch screen to wake"
    ),
    RA_TRACKER(
        label = "RA Hunter Tracker",
        subtitle = "Keep bottom screen awake as a live RetroAchievements Next-to-Hunt tracker during single-screen games"
    ),
    OFF(
        label = "Always On",
        subtitle = "Keep the Companion screen lit during all games"
    )
}

/**
 * Pure-Kotlin policy determining when the Companion screen should auto-dim, black out,
 * or switch into the live RetroAchievements Hunter Tracker for single-screen games.
 */
object CompanionDimPolicy {
    val DUAL_SCREEN_CONSOLE_IDS: Set<String> = setOf("nds", "dsi", "3ds", "wiiu")

    private val DUAL_SCREEN_EMULATOR_PREFIXES: List<String> = listOf(
        "dev.igawa6.edenduo",
        "me.magnum.melondualds",
        "io.github.rfandango.azahar"
    )

    fun isDualScreenConsole(consoleId: String?): Boolean =
        consoleId?.trim()?.lowercase()?.removePrefix("romm_") in DUAL_SCREEN_CONSOLE_IDS

    fun isDualScreenEmulatorPackage(packageName: String?): Boolean {
        val pkg = packageName?.trim()?.lowercase().orEmpty()
        if (pkg.isEmpty()) return false
        return DUAL_SCREEN_EMULATOR_PREFIXES.any { pkg.startsWith(it) }
    }

    fun isEligibleSingleScreenGameSession(
        hasActiveSession: Boolean,
        isAndroidAppSession: Boolean,
        consoleId: String?,
        hasExternalAppOnCompanion: Boolean = false,
        emulatorPackageName: String? = null
    ): Boolean {
        if (!hasActiveSession || isAndroidAppSession) return false
        if (hasExternalAppOnCompanion) return false
        if (isDualScreenConsole(consoleId)) return false
        if (isDualScreenEmulatorPackage(emulatorPackageName)) return false
        return true
    }

    fun shouldShowCompanionRaTracker(
        hasActiveSession: Boolean,
        isAndroidAppSession: Boolean,
        consoleId: String?,
        dimMode: CompanionGameDimMode,
        hasExternalAppOnCompanion: Boolean = false,
        emulatorPackageName: String? = null
    ): Boolean {
        if (dimMode != CompanionGameDimMode.RA_TRACKER) return false
        return isEligibleSingleScreenGameSession(
            hasActiveSession = hasActiveSession,
            isAndroidAppSession = isAndroidAppSession,
            consoleId = consoleId,
            hasExternalAppOnCompanion = hasExternalAppOnCompanion,
            emulatorPackageName = emulatorPackageName
        )
    }

    fun shouldSleepCompanion(
        hasActiveSession: Boolean,
        isAndroidAppSession: Boolean,
        consoleId: String?,
        dimMode: CompanionGameDimMode,
        awakeOverrideForSession: Boolean,
        hasExternalAppOnCompanion: Boolean = false,
        emulatorPackageName: String? = null
    ): Boolean {
        if (dimMode == CompanionGameDimMode.OFF || dimMode == CompanionGameDimMode.RA_TRACKER) {
            return false
        }
        if (!isEligibleSingleScreenGameSession(
                hasActiveSession = hasActiveSession,
                isAndroidAppSession = isAndroidAppSession,
                consoleId = consoleId,
                hasExternalAppOnCompanion = hasExternalAppOnCompanion,
                emulatorPackageName = emulatorPackageName
            )
        ) {
            return false
        }
        return !awakeOverrideForSession
    }
}

