package com.kvn92.androidfrontend.data.model

/**
 * Top-level launcher navigation hubs cycled with LB/RB or touch tabs.
 */
enum class LauncherHub(val label: String) {
    HOME("Home"),
    LIBRARY("Library"),
    APPS("Apps"),
    STREAMING("Streaming"),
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
