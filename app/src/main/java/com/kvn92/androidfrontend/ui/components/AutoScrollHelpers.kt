package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * Keeps the controller-focused item visible inside a [LazyGridState].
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
                    val clipped = visibleItem == null ||
                        visibleItem.offset.y < layoutInfo.viewportStartOffset ||
                        visibleItem.offset.y + visibleItem.size.height > layoutInfo.viewportEndOffset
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
        } else {
            val itemTop = visibleItem.offset.y
            val itemBottom = visibleItem.offset.y + visibleItem.size.height
            val viewportStart = layoutInfo.viewportStartOffset
            val viewportEnd = layoutInfo.viewportEndOffset
            if (itemTop < viewportStart) {
                state.animateScrollBy((itemTop - viewportStart).toFloat())
            } else if (itemBottom > viewportEnd) {
                state.animateScrollBy((itemBottom - viewportEnd).toFloat())
            }
        }
    }
}

/**
 * Keeps the controller-focused item visible inside a vertical or horizontal [LazyListState].
 */
@Composable
fun KeepListItemVisible(
    state: LazyListState,
    focusedIndex: Int
) {
    LaunchedEffect(focusedIndex) {
        if (focusedIndex < 0) return@LaunchedEffect
        val layoutInfo = state.layoutInfo
        if (layoutInfo.totalItemsCount == 0) return@LaunchedEffect
        val targetIndex = focusedIndex.coerceIn(0, layoutInfo.totalItemsCount - 1)
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
        if (visibleItem == null) {
            state.animateScrollToItem(targetIndex)
        } else {
            val itemStart = visibleItem.offset
            val itemEnd = visibleItem.offset + visibleItem.size
            val viewportStart = layoutInfo.viewportStartOffset
            val viewportEnd = layoutInfo.viewportEndOffset
            if (itemStart < viewportStart) {
                state.animateScrollBy((itemStart - viewportStart).toFloat())
            } else if (itemEnd > viewportEnd) {
                state.animateScrollBy((itemEnd - viewportEnd).toFloat())
            }
        }
    }
}
