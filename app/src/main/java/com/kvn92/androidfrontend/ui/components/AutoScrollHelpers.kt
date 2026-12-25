package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/**
 * Keeps the controller-focused item visible inside a [LazyGridState], ensuring
 * bottom `contentPadding` remains visible when focused on the final row.
 * When [snapFullRowsVisible] is specified (e.g., 3 on the Apps 5x3 grid), scrolling snaps
 * to whole-row boundaries so visible rows never appear clipped mid-tile.
 */
@Composable
fun KeepGridItemVisible(
    state: LazyGridState,
    focusedIndex: Int,
    columns: Int,
    snapFullRowsVisible: Int? = null
) {
    LaunchedEffect(focusedIndex, columns, snapFullRowsVisible) {
        if (focusedIndex < 0) return@LaunchedEffect
        val safeCols = columns.coerceAtLeast(1)
        val layoutInfo = state.layoutInfo
        if (layoutInfo.totalItemsCount == 0) return@LaunchedEffect
        val targetIndex = focusedIndex.coerceIn(0, layoutInfo.totalItemsCount - 1)

        if (snapFullRowsVisible != null && snapFullRowsVisible > 0) {
            val targetRow = targetIndex / safeCols
            val firstVisibleRow = state.firstVisibleItemIndex / safeCols
            when {
                targetRow < firstVisibleRow -> {
                    state.animateScrollToItem(targetRow * safeCols)
                }
                targetRow >= firstVisibleRow + snapFullRowsVisible -> {
                    val nextFirstRow = (targetRow - snapFullRowsVisible + 1).coerceAtLeast(0)
                    state.animateScrollToItem(nextFirstRow * safeCols)
                }
                state.firstVisibleItemIndex % safeCols != 0 || state.firstVisibleItemScrollOffset != 0 -> {
                    val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                    val usableBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
                    val clipped = visibleItem == null ||
                        visibleItem.offset.y < layoutInfo.viewportStartOffset ||
                        visibleItem.offset.y + visibleItem.size.height > usableBottom
                    if (clipped) {
                        val alignedFirstRow = (targetRow - snapFullRowsVisible + 1)
                            .coerceIn(0, targetRow)
                        state.animateScrollToItem(alignedFirstRow * safeCols)
                    }
                }
            }
            return@LaunchedEffect
        }

        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
        if (visibleItem == null) {
            state.animateScrollToItem(targetIndex)
            val refreshed = state.layoutInfo
            val nowVisible = refreshed.visibleItemsInfo.firstOrNull { it.index == targetIndex }
            if (nowVisible != null) {
                val usableBottom = refreshed.viewportEndOffset - refreshed.afterContentPadding
                val itemBottom = nowVisible.offset.y + nowVisible.size.height
                if (itemBottom > usableBottom) {
                    state.animateScrollBy((itemBottom - usableBottom).toFloat())
                }
            }
        } else {
            val itemTop = visibleItem.offset.y
            val itemBottom = visibleItem.offset.y + visibleItem.size.height
            val viewportStart = layoutInfo.viewportStartOffset
            val usableBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
            if (itemTop < viewportStart) {
                state.animateScrollBy((itemTop - viewportStart).toFloat())
            } else if (itemBottom > usableBottom) {
                state.animateScrollBy((itemBottom - usableBottom).toFloat())
            }
        }
    }
}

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
