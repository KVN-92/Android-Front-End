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
enum class ActiveScreenMode {
    SINGLE_LANDSCAPE,
    REAL_DUAL_DISPLAY,
    SIMULATED_DUAL_PORTRAIT
}
