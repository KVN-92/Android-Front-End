package com.kvn92.androidfrontend.data.model

enum class AppCategoryOverride(val label: String) {
    AUTO("Auto"),
    GAMES("Games"),
    EMULATORS("Emulators"),
    STREAMING("Streaming"),
    MEDIA("Media"),
    UTILITIES("Utilities"),
    SOCIAL("Social");

    companion object {
        fun fromStored(raw: String?): AppCategoryOverride =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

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
    val preferredLaunchScreen: String? = null,
    val customCategory: String? = null
) {
    val preferredScreen: PreferredAppScreen
        get() = PreferredAppScreen.fromStored(preferredLaunchScreen)

    val categoryOverride: AppCategoryOverride
        get() = AppCategoryOverride.fromStored(customCategory)
}
