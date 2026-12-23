package com.kvn92.androidfrontend.core.system

import androidx.compose.ui.graphics.ImageBitmap
import com.kvn92.androidfrontend.data.model.AppShortcut

/**
 * Wraps plain AppShortcut metadata with an safely decoded optional ImageBitmap icon.
 */
data class InstalledAppInfo(
    val shortcut: AppShortcut,
    val icon: ImageBitmap? = null
)
