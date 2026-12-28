package com.kvn92.androidfrontend.data.model

/**
 * Top-level launcher navigation hubs shown in the Left Blade menu.
 * Order: Library, RomM, RetroAchievements, Apps, Downloads, Settings.
 */
enum class LauncherHub(val label: String) {
    LIBRARY("Library"),
    ROMM("RomM"),
    RETRO_ACHIEVEMENTS("RetroAchievements"),
    APPS("Apps"),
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
}
