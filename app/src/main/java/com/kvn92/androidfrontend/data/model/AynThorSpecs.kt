package com.kvn92.androidfrontend.data.model

import kotlin.math.sqrt

/**
 * Computed dp dimensions for SIMULATED_DUAL_PORTRAIT so both screens preserve
 * the AYN Thor's exact 16:9 / 31:27 aspect ratios and 0.5653 physical width ratio.
 */
data class PortraitSimulatorDimensions(
    val topWidthDp: Float,
    val topHeightDp: Float,
    val bottomWidthDp: Float,
    val bottomHeightDp: Float,
    val controllerHeightDp: Float
)

/**
 * Exact verified AYN Thor hardware panel dimensions, aspect ratios, and logical dp targets.
 *
 * - Top panel:    6.0" diagonal, 1920x1080 (16:9), ~5.2295" x 2.9416" (367 PPI, 853.33x480dp @ 2.25x)
 * - Bottom panel: 3.92" diagonal, 1240x1080 (31:27), ~2.9560" x 2.5746" (419 PPI, 472.38x411.43dp @ 2.625x)
 * - Physical width ratio (bottom / top): 2.9560 / 5.2295 = 0.565258
 */
object AynThorSpecs {
    const val TOP_SCREEN_WIDTH_PX = 1920
    const val TOP_SCREEN_HEIGHT_PX = 1080
    const val TOP_ASPECT_RATIO = 16f / 9f

    const val BOTTOM_SCREEN_WIDTH_PX = 1240
    const val BOTTOM_SCREEN_HEIGHT_PX = 1080
    const val BOTTOM_ASPECT_RATIO = 31f / 27f

    const val TOP_DIAGONAL_INCHES = 6.0f
    const val BOTTOM_DIAGONAL_INCHES = 3.92f

    val TOP_PHYSICAL_WIDTH_INCHES: Float =
        (TOP_DIAGONAL_INCHES * 16.0 / sqrt(16.0 * 16.0 + 9.0 * 9.0)).toFloat()
    val BOTTOM_PHYSICAL_WIDTH_INCHES: Float =
        (BOTTOM_DIAGONAL_INCHES * 31.0 / sqrt(31.0 * 31.0 + 27.0 * 27.0)).toFloat()
    val BOTTOM_TO_TOP_PHYSICAL_WIDTH_RATIO: Float =
        BOTTOM_PHYSICAL_WIDTH_INCHES / TOP_PHYSICAL_WIDTH_INCHES

    const val TOP_LOGICAL_WIDTH_DP = 1920f / 2.25f       // 853.3333dp
    const val BOTTOM_LOGICAL_WIDTH_DP = 1240f / 2.625f   // 472.3810dp

    const val MIN_CONTROLLER_DECK_HEIGHT_DP = 232f
    const val SCREEN_GAP_AND_BEZEL_DP = 14f

    fun solvePortraitSimulatorLayout(
        availableWidthDp: Float,
        availableHeightDp: Float
    ): PortraitSimulatorDimensions {
        val safeWidth = availableWidthDp.coerceAtLeast(120f)
        val safeHeight = availableHeightDp.coerceAtLeast(360f)

        val unscaledTopWidth = safeWidth
        val unscaledTopHeight = unscaledTopWidth / TOP_ASPECT_RATIO
        val unscaledBottomWidth = unscaledTopWidth * BOTTOM_TO_TOP_PHYSICAL_WIDTH_RATIO
        val unscaledBottomHeight = unscaledBottomWidth / BOTTOM_ASPECT_RATIO

        val maxScreensBudget =
            (safeHeight - MIN_CONTROLLER_DECK_HEIGHT_DP - SCREEN_GAP_AND_BEZEL_DP).coerceAtLeast(160f)
        val combinedUnscaledHeight = unscaledTopHeight + unscaledBottomHeight
        val scale = if (combinedUnscaledHeight > maxScreensBudget) {
            (maxScreensBudget / combinedUnscaledHeight).coerceIn(0.35f, 1f)
        } else {
            1f
        }

        val topWidth = unscaledTopWidth * scale
        val topHeight = unscaledTopHeight * scale
        val bottomWidth = unscaledBottomWidth * scale
        val bottomHeight = unscaledBottomHeight * scale
        val controllerHeight =
            (safeHeight - topHeight - bottomHeight - SCREEN_GAP_AND_BEZEL_DP).coerceAtLeast(160f)

        return PortraitSimulatorDimensions(
            topWidthDp = topWidth,
            topHeightDp = topHeight,
            bottomWidthDp = bottomWidth,
            bottomHeightDp = bottomHeight,
            controllerHeightDp = controllerHeight
        )
    }
}
