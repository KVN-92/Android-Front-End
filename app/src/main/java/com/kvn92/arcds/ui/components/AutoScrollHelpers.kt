package com.kvn92.arcds.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/**
 * Keeps the controller-focused or A–Z quick-jumped item visible inside a [LazyGridState]
 * without ever fighting or snapping back while the user is scrolling via touch.
 */
@Composable
fun KeepGridItemVisible(
    state: LazyGridState,
    focusedIndex: Int,
    jumpPulseToken: Int = 0,
    isTouchOnlyMode: Boolean = false
) {
    var lastHandledJumpToken by remember { mutableIntStateOf(jumpPulseToken) }

    LaunchedEffect(focusedIndex, jumpPulseToken) {
        val isExplicitAlphabetJump = jumpPulseToken != lastHandledJumpToken
        lastHandledJumpToken = jumpPulseToken

        // In touch-only mode (e.g. Screen 2 App Drawer), only auto-scroll when the user taps an A–Z bucket.
        if (isTouchOnlyMode && !isExplicitAlphabetJump) return@LaunchedEffect
        if (focusedIndex < 0) return@LaunchedEffect
        // Never fight an active user touch drag/fling unless an explicit A–Z jump was triggered.
        if (state.isScrollInProgress && !isExplicitAlphabetJump) return@LaunchedEffect

        val layoutInfo = state.layoutInfo
        if (layoutInfo.totalItemsCount == 0) return@LaunchedEffect
        val clampedIndex = focusedIndex.coerceIn(0, layoutInfo.totalItemsCount - 1)

        if (isExplicitAlphabetJump) {
            state.animateScrollToItem(clampedIndex)
            return@LaunchedEffect
        }

        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == clampedIndex }
        if (visibleItem == null) {
            state.animateScrollToItem(clampedIndex)
            return@LaunchedEffect
        }

        val itemTop = visibleItem.offset.y
        val itemBottom = visibleItem.offset.y + visibleItem.size.height
        val viewportTop = layoutInfo.viewportStartOffset
        val usableBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
        if (itemTop < viewportTop) {
            state.animateScrollBy((itemTop - viewportTop).toFloat())
        } else if (itemBottom > usableBottom) {
            state.animateScrollBy((itemBottom - usableBottom).toFloat())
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

/**
 * Anchor-aware auto-scroll helper for Interchangeable Grid views.
 * - In `EDGE_PINNED` mode, only scrolls when the focused tile is clipped or off-screen so stepping
 *   Left/Right across a visible row never jerks the row to the top edge.
 * - In `ALWAYS_CENTERED` mode, gently centers the focused row vertically inside the viewport.
 */
@Composable
fun KeepStageGridItemVisible(
    state: LazyGridState,
    focusedIndex: Int,
    centerFocused: Boolean
) {
    LaunchedEffect(focusedIndex, centerFocused) {
        if (focusedIndex < 0) return@LaunchedEffect
        val layoutInfo = state.layoutInfo
        if (layoutInfo.totalItemsCount == 0) return@LaunchedEffect
        val clamped = focusedIndex.coerceIn(0, layoutInfo.totalItemsCount - 1)

        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == clamped }
        if (visibleItem == null) {
            state.animateScrollToItem(clamped)
            if (centerFocused) {
                val postInfo = state.layoutInfo
                val postItem = postInfo.visibleItemsInfo.firstOrNull { it.index == clamped } ?: return@LaunchedEffect
                val viewportCenter = (postInfo.viewportStartOffset + postInfo.viewportEndOffset) / 2f
                val itemCenter = postItem.offset.y + postItem.size.height / 2f
                val delta = itemCenter - viewportCenter
                if (kotlin.math.abs(delta) > 4f) state.animateScrollBy(delta)
            }
            return@LaunchedEffect
        }

        if (centerFocused) {
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
            val itemCenter = visibleItem.offset.y + visibleItem.size.height / 2f
            val delta = itemCenter - viewportCenter
            if (kotlin.math.abs(delta) > 4f) state.animateScrollBy(delta)
        } else {
            val itemTop = visibleItem.offset.y
            val itemBottom = visibleItem.offset.y + visibleItem.size.height
            val viewportTop = layoutInfo.viewportStartOffset
            val usableBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
            if (itemTop < viewportTop) {
                state.animateScrollBy((itemTop - viewportTop).toFloat())
            } else if (itemBottom > usableBottom) {
                state.animateScrollBy((itemBottom - usableBottom).toFloat())
            }
        }
    }
}

/**
 * Anchor-aware auto-scroll helper for Interchangeable List and Cover Strip views.
 * Prevents unnecessary snapping when the focused item is already cleanly visible in the viewport.
 */
@Composable
fun KeepStageListItemVisible(
    state: LazyListState,
    focusedIndex: Int,
    centerFocused: Boolean
) {
    LaunchedEffect(focusedIndex, centerFocused) {
        if (focusedIndex < 0) return@LaunchedEffect
        val layoutInfo = state.layoutInfo
        if (layoutInfo.totalItemsCount == 0) return@LaunchedEffect
        val clamped = focusedIndex.coerceIn(0, layoutInfo.totalItemsCount - 1)

        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == clamped }
        if (visibleItem == null) {
            state.animateScrollToItem(clamped)
            if (centerFocused) {
                val postInfo = state.layoutInfo
                val postItem = postInfo.visibleItemsInfo.firstOrNull { it.index == clamped } ?: return@LaunchedEffect
                val viewportCenter = (postInfo.viewportStartOffset + postInfo.viewportEndOffset) / 2f
                val itemCenter = postItem.offset + postItem.size / 2f
                val delta = itemCenter - viewportCenter
                if (kotlin.math.abs(delta) > 4f) state.animateScrollBy(delta)
            }
            return@LaunchedEffect
        }

        if (centerFocused) {
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
            val itemCenter = visibleItem.offset + visibleItem.size / 2f
            val delta = itemCenter - viewportCenter
            if (kotlin.math.abs(delta) > 4f) state.animateScrollBy(delta)
        } else {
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
    }
}
