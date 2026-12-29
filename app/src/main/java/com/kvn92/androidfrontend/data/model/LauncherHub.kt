package com.kvn92.androidfrontend.data.model

/**
 * Top-level ArcDS launcher navigation pages shown in the 5-page Top Page Visor (LT / RT).
 * Order: Library, RomM, RetroAchievements, Downloads, Settings.
 * (Android Apps live in the dedicated SELECT App Drawer.)
 */
enum class LauncherHub(val label: String) {
    LIBRARY("Library"),
    ROMM("RomM"),
    RETRO_ACHIEVEMENTS("RetroAchievements"),
    DOWNLOADS("Downloads"),
    SETTINGS("Settings");

    fun previous(): LauncherHub {
        val values = entries
        return values[(ordinal - 1 + values.size) % values.size]
    }

    fun next(): LauncherHub {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    companion object {
        fun fromStored(raw: String?): LauncherHub =
            entries.firstOrNull { it.name == raw } ?: LIBRARY
    }
}
