package com.kvn92.androidfrontend.data.model

import java.text.Normalizer
import kotlin.math.abs

/**
 * Immutable state driving the far-right vertical `# / A–Z` jump bar and
 * companion transparent scrollbar on multi-page lists.
 */
data class AlphabetBarState(
    val visible: Boolean = false,
    val showLetters: Boolean = false,
    val isFocused: Boolean = false,
    val activeBucket: Char = 'A',
    val availableBuckets: Set<Char> = emptySet(),
    val firstIndexByBucket: Map<Char, Int> = emptyMap(),
    val countByBucket: Map<Char, Int> = emptyMap(),
    val scrollProgress: Float = 0f,
    val viewportFraction: Float = 1f,
    val jumpPulseToken: Int = 0
)

/**
 * Pure-Kotlin alphabet bucketing, fish-eye wave magnification, and sorting helpers
 * (zero Android imports). Ignores leading "The " (case-insensitive) when sorting
 * and bucketing, grouping non-alphabetic titles under `#`.
 */
object AlphabetIndex {
    val ALL_BUCKETS: List<Char> = listOf('#') + ('A'..'Z').toList()

    fun bucketIndex(bucket: Char): Int =
        ALL_BUCKETS.indexOf(bucket).let { if (it >= 0) it else 0 }

    fun stripLeadingThe(rawTitle: String): String {
        val trimmed = rawTitle.trim()
        if (trimmed.length > 4 && trimmed.regionMatches(0, "the ", 0, 4, ignoreCase = true)) {
            val rest = trimmed.substring(4).trimStart()
            if (rest.isNotEmpty()) return rest
        }
        return trimmed
    }

    fun sortTitleKey(rawTitle: String): String = stripLeadingThe(rawTitle).lowercase()

    fun bucketForTitle(rawTitle: String): Char {
        val candidate = stripLeadingThe(rawTitle)
        if (candidate.isEmpty()) return '#'
        val normalized = Normalizer.normalize(candidate, Normalizer.Form.NFD)
        val firstChar = normalized.firstOrNull {
            !it.isWhitespace() && Character.getType(it) != Character.NON_SPACING_MARK.toInt()
        } ?: return '#'
        return if (firstChar in 'a'..'z' || firstChar in 'A'..'Z') {
            firstChar.uppercaseChar()
        } else {
            '#'
        }
    }

    /**
     * Continuous fish-eye magnification scale for a rail letter at [bucketDistance]
     * slots from the active letter while the alphabet rail is focused or touch-scrubbed.
     */
    fun fishEyeScale(bucketDistance: Float, isHighlighted: Boolean): Float {
        if (!isHighlighted) return 1.0f
        val d = abs(bucketDistance)
        return when {
            d >= 2.6f -> 1.0f
            d <= 1.0f -> 1.36f - 0.18f * d
            d <= 2.0f -> 1.18f - 0.12f * (d - 1.0f)
            else -> 1.06f - 0.06f * ((d - 2.0f) / 0.6f)
        }
    }

    fun fishEyeScale(bucketDistance: Int, isHighlighted: Boolean): Float =
        fishEyeScale(bucketDistance.toFloat(), isHighlighted)

    /**
     * Leftward proud shift (negative dp) creating a tactile wave bump toward the list
     * around the active letter while the alphabet rail is focused or touch-scrubbed.
     */
    fun fishEyeShiftDp(bucketDistance: Float, isHighlighted: Boolean): Float {
        if (!isHighlighted) return 0f
        val d = abs(bucketDistance)
        return when {
            d >= 2.5f -> 0f
            d <= 1.0f -> -3.5f + 1.7f * d
            d <= 2.0f -> -1.8f + 1.2f * (d - 1.0f)
            else -> -0.6f + 0.6f * ((d - 2.0f) / 0.5f)
        }
    }

    fun fishEyeShiftDp(bucketDistance: Int, isHighlighted: Boolean): Float =
        fishEyeShiftDp(bucketDistance.toFloat(), isHighlighted)

    fun buildState(
        titles: List<String>,
        focusedIndex: Int,
        itemsPerPage: Int,
        isAlphabeticalSort: Boolean,
        isBarFocused: Boolean,
        jumpPulseToken: Int = 0
    ): AlphabetBarState {
        if (itemsPerPage <= 0 || titles.size <= itemsPerPage) {
            return AlphabetBarState(visible = false)
        }

        val firstIndexByBucket = LinkedHashMap<Char, Int>()
        val countByBucket = LinkedHashMap<Char, Int>()
        if (isAlphabeticalSort) {
            for (i in titles.indices) {
                val bucket = bucketForTitle(titles[i])
                firstIndexByBucket.putIfAbsent(bucket, i)
                countByBucket[bucket] = (countByBucket[bucket] ?: 0) + 1
            }
        }

        val safeFocus = focusedIndex.coerceIn(0, titles.lastIndex)
        val activeBucket = if (isAlphabeticalSort) {
            bucketForTitle(titles[safeFocus])
        } else {
            '#'
        }
        val scrollProgress = if (titles.size <= 1) {
            0f
        } else {
            (safeFocus.toFloat() / titles.lastIndex.toFloat()).coerceIn(0f, 1f)
        }
        val viewportFraction = (itemsPerPage.toFloat() / titles.size.toFloat()).coerceIn(0.06f, 1f)

        return AlphabetBarState(
            visible = true,
            showLetters = isAlphabeticalSort,
            isFocused = isBarFocused && isAlphabeticalSort,
            activeBucket = activeBucket,
            availableBuckets = firstIndexByBucket.keys,
            firstIndexByBucket = firstIndexByBucket,
            countByBucket = countByBucket,
            scrollProgress = scrollProgress,
            viewportFraction = viewportFraction,
            jumpPulseToken = jumpPulseToken
        )
    }

    /**
     * Updates active bucket, scroll progress, and focus state in O(1) without rescanning titles.
     */
    fun withUpdatedFocus(
        current: AlphabetBarState,
        focusedTitle: String?,
        focusedIndex: Int,
        totalCount: Int,
        isBarFocused: Boolean = current.isFocused,
        jumpPulseToken: Int = current.jumpPulseToken
    ): AlphabetBarState {
        if (!current.visible || totalCount <= 0) {
            return current.copy(isFocused = false, jumpPulseToken = jumpPulseToken)
        }
        val safeFocus = focusedIndex.coerceIn(0, totalCount - 1)
        val activeBucket = if (current.showLetters && focusedTitle != null) {
            bucketForTitle(focusedTitle)
        } else {
            current.activeBucket
        }
        val scrollProgress = if (totalCount <= 1) {
            0f
        } else {
            (safeFocus.toFloat() / (totalCount - 1).toFloat()).coerceIn(0f, 1f)
        }
        return current.copy(
            isFocused = isBarFocused && current.showLetters,
            activeBucket = activeBucket,
            scrollProgress = scrollProgress,
            jumpPulseToken = jumpPulseToken
        )
    }

    fun nextAvailableBucketIndex(
        firstIndexByBucket: Map<Char, Int>,
        currentBucket: Char,
        forward: Boolean
    ): Pair<Char, Int>? {
        val available = ALL_BUCKETS.filter { it in firstIndexByBucket }
        if (available.isEmpty()) return null

        val currentPos = ALL_BUCKETS.indexOf(currentBucket)
        val targetBucket = if (forward) {
            available.firstOrNull { ALL_BUCKETS.indexOf(it) > currentPos }
        } else {
            available.lastOrNull { ALL_BUCKETS.indexOf(it) < currentPos }
        } ?: return null

        return targetBucket to firstIndexByBucket.getValue(targetBucket)
    }

    fun resolveTouchBucket(
        fractionY: Float,
        firstIndexByBucket: Map<Char, Int>
    ): Pair<Char, Int>? {
        if (firstIndexByBucket.isEmpty()) return null
        val slotIndex = (fractionY.coerceIn(0f, 1f) * ALL_BUCKETS.size)
            .toInt()
            .coerceIn(0, ALL_BUCKETS.lastIndex)
        val nearest = firstIndexByBucket.keys.minByOrNull { abs(ALL_BUCKETS.indexOf(it) - slotIndex) }
            ?: return null
        return nearest to firstIndexByBucket.getValue(nearest)
    }
}
