package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/**
 * Keeps the controller-focused item visible inside a vertical or horizontal [LazyListState],
 * always respecting `afterContentPadding` so the final item reveals its full bottom padding
 * without ever clipping—even when a focused row expands dynamically via `animateContentSize`.
 */
@Composable
fun KeepListItemVisible(
    state: LazyListState,
    focusedIndex: Int
) {
    LaunchedEffect(focusedIndex) {
        if (focusedIndex < 0) return@LaunchedEffect
        val initialInfo = state.layoutInfo
        if (initialInfo.totalItemsCount == 0) return@LaunchedEffect
        val targetIndex = focusedIndex.coerceIn(0, initialInfo.totalItemsCount - 1)

        ensureListItemRevealedWithPadding(state, targetIndex, allowJump = true)

        // Second settle pass for rows that expand smoothly when focused (e.g. Settings rows).
        delay(180L)
        if (!state.isScrollInProgress) {
            ensureListItemRevealedWithPadding(state, targetIndex, allowJump = false)
        }
    }
}

private suspend fun ensureListItemRevealedWithPadding(
    state: LazyListState,
    targetIndex: Int,
    allowJump: Boolean
) {
    val layoutInfo = state.layoutInfo
    if (layoutInfo.totalItemsCount == 0) return
    val clampedIndex = targetIndex.coerceIn(0, layoutInfo.totalItemsCount - 1)
    val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == clampedIndex }

    if (visibleItem == null) {
        if (!allowJump) return
        state.animateScrollToItem(clampedIndex)
        val postInfo = state.layoutInfo
        val postItem = postInfo.visibleItemsInfo.firstOrNull { it.index == clampedIndex } ?: return
        val usableEnd = postInfo.viewportEndOffset - postInfo.afterContentPadding
        val itemEnd = postItem.offset + postItem.size
        if (itemEnd > usableEnd) {
            state.animateScrollBy((itemEnd - usableEnd).toFloat())
        }
        return
    }

    val itemStart = visibleItem.offset
    val itemEnd = visibleItem.offset + visibleItem.size
    val viewportStart = layoutInfo.viewportStartOffset
    val usableEnd = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    if (itemStart < viewportStart) {
        state.animateScrollBy((itemStart - viewportStart).toFloat())
    } else if (itemEnd > usableEnd) {
        state.animateScrollBy((itemEnd - usableEnd).toFloat())
    }
}
