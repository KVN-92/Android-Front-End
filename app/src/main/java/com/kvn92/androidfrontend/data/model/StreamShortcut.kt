package com.kvn92.androidfrontend.data.model

/**
 * Remote game streaming client entry (auto-detected installed app or placeholder slot).
 */
data class StreamShortcut(
    val id: String,
    val label: String,
    val providerName: String,
    val packageName: String? = null,
    val hostHint: String = "",
    val isInstalled: Boolean = false,
    val isPlaceholder: Boolean = false
)
