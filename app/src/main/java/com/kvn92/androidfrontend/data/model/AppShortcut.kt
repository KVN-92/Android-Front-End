package com.kvn92.androidfrontend.data.model

/**
 * Launchable Android app or native game shortcut.
 */
data class AppShortcut(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isGame: Boolean,
    val isPinnedToHome: Boolean = false,
    val lastLaunchedEpochMs: Long? = null,
    val playTimeMinutes: Int = 0,
    val preferredLaunchScreen: String? = null
) {
    val preferredScreen: PreferredAppScreen
        get() = PreferredAppScreen.fromStored(preferredLaunchScreen)
}
