package com.kvn92.androidfrontend.core.system

import androidx.compose.ui.graphics.ImageBitmap
import com.kvn92.androidfrontend.data.model.AppShortcut

/**
 * Wraps plain AppShortcut metadata with safely decoded optional icon and TV banner bitmaps.
 */
data class InstalledAppInfo(
    val shortcut: AppShortcut,
    val icon: ImageBitmap? = null,
    val banner: ImageBitmap? = null,
    val androidCategory: Int = -1
)
