package com.kvn92.androidfrontend.data.model

/**
 * Emulator launch profile mapped to a console platform (executed in Pass 2).
 */
data class EmulatorProfile(
    val id: String,
    val consoleId: String,
    val displayName: String,
    val packageName: String,
    val activityName: String? = null,
    val launchAction: String = "android.intent.action.VIEW",
    val extraArgsJson: String = "{}",
    val isDefault: Boolean = false,
    val isCustom: Boolean = false,
    val preferredScreen: PreferredAppScreen = PreferredAppScreen.DEFAULT
)
