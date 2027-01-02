package com.kvn92.arcds.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.kvn92.arcds.core.artwork.ArtworkPrefetchCoordinator
import com.kvn92.arcds.core.input.RightStickVector
import com.kvn92.arcds.core.input.TriggerZoomVector
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.data.model.BoxCaseMaterial
import com.kvn92.arcds.data.model.ConsoleHardwareSilhouette
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsolePhysicalCatalog
import com.kvn92.arcds.data.model.GameCoverAspectCache
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.PhysicalBoxSpec
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LocalBatterySaver
import com.kvn92.arcds.ui.theme.LocalConsoleLogoVariant
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin unified edge-to-edge 3D Cover Flow geometry:
 * - Both Console & Games carousels share the 9-card amphitheater (**4 cards per side** `-4..+4`,
 *   plus 2 off-screen buffer cards per side `±5..±6`, cutoff `6.45f`), `40°` inward tilt,
 *   strong center pop (`Z_STEP_FIRST_RATIO = 2.15f`), and zero-grey distance falloff.
 * - Console cards use padded `4:3` rounded slabs with a clean thin (`<= 5.2dp`) solid edge rim.
 * Free of Android/Compose imports for JVM unit testing.
 */
object ReelCarouselMath {
    const val FLANKS_PER_SIDE = 4
    const val MAX_RENDER_OFFSET = 6
    const val VISIBLE_CUTOFF = 6.45f

    const val CONSOLE_FLANKS_PER_SIDE = 4
    const val CONSOLE_MAX_RENDER_OFFSET = 6
    const val CONSOLE_VISIBLE_CUTOFF = 6.45f

    const val CONSOLE_CARD_ASPECT = 4f / 3f
    const val GAME_CARD_ASPECT = 4f / 5f
    const val CARD_CORNER_RADIUS_DP = 18f
    const val CONSOLE_SLAB_DEPTH_RATIO = 0.25f
    const val MAX_CONSOLE_EDGE_DP = 5.2f

    const val CONSOLE_POPOUT_WIDTH_FACTOR_HORIZONTAL = 1.44f
    const val CONSOLE_POPOUT_HEIGHT_FACTOR_HORIZONTAL = 0.94f
    const val CONSOLE_POPOUT_WIDTH_FACTOR_VERTICAL = 1.24f
    const val CONSOLE_POPOUT_HEIGHT_FACTOR_VERTICAL = 0.90f
    const val FOLDER_POPOUT_WIDTH_FACTOR = 1.06f
    const val FOLDER_POPOUT_HEIGHT_FACTOR = 0.80f
    const val CONSOLE_BLEED_MARGIN_RATIO = 0.08f

    const val CONSOLE_HERO_HEIGHT_FRAC_HORIZONTAL = 0.50f
    const val CONSOLE_HERO_MAX_WIDTH_FRAC_HORIZONTAL = 0.38f
    const val CONSOLE_HERO_MAX_WIDTH_FRAC_VERTICAL = 0.72f
    const val CONSOLE_HERO_HEIGHT_FRAC_VERTICAL = 0.40f

    const val GAMES_HORIZONTAL_TRACK_SHIFT_FRAC = 0.085f
    const val CONSOLE_HORIZONTAL_TRACK_SHIFT_FRAC = 0.085f
    const val GAMES_TOP_LOGO_PADDING_HORIZONTAL_DP = 16f
    const val GAMES_TOP_LOGO_PADDING_VERTICAL_DP = 12f

    fun flanksPerSide(isConsoleDeck: Boolean = false): Int =
        if (isConsoleDeck) CONSOLE_FLANKS_PER_SIDE else FLANKS_PER_SIDE

    fun maxRenderOffset(isConsoleDeck: Boolean = false): Int =
        if (isConsoleDeck) CONSOLE_MAX_RENDER_OFFSET else MAX_RENDER_OFFSET

    fun visibleCutoff(isConsoleDeck: Boolean = false): Float =
        if (isConsoleDeck) CONSOLE_VISIBLE_CUTOFF else VISIBLE_CUTOFF

    fun verticalTrackShiftFraction(isHorizontal: Boolean, showTopGameLogo: Boolean): Float =
        if (!isHorizontal) 0f else if (showTopGameLogo) GAMES_HORIZONTAL_TRACK_SHIFT_FRAC else CONSOLE_HORIZONTAL_TRACK_SHIFT_FRAC

    /**
     * Computes a crisp thin solid edge rim thickness (in px) projected behind an exposed
     * tilted card edge, capped at [maxEdgeDp] (`5.2dp`) so cards never show a thick double box.
     */
    fun solveThinCardEdgePx(
        tiltDeg: Float,
        density: Float,
        maxEdgeDp: Float = MAX_CONSOLE_EDGE_DP
    ): Float {
        val absTilt = abs(tiltDeg).coerceIn(0f, 90f)
        if (absTilt < 1.5f || density <= 0f || maxEdgeDp <= 0f) return 0f
        val sinT = sin(absTilt * (PI.toFloat() / 180f))
        return (maxEdgeDp * sinT * density).coerceIn(0f, maxEdgeDp * density)
    }

    /**
     * Exact rendered physical box size and bottom-alignment shift shared by both
     * `ReelCarouselCardSlot` and `CarouselTopLogoOverlay` so horizontal boxes (SNES, N64, GBA,
     * Virtual Boy, Lynx, etc.) automatically lower the top logo to dead-center vertically above
     * the box's true top edge.
     */
    data class PhysicalCardLayoutPx(
        val widthPx: Float,
        val heightPx: Float,
        val bottomAlignOffsetPx: Float
    )

    fun solvePhysicalCardSizeAndBottomAlignPx(
        spec: PhysicalBoxSpec?,
        heroWidthPx: Float,
        heroHeightPx: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        isHorizontal: Boolean,
        coverAspectOverride: Float? = null
    ): PhysicalCardLayoutPx {
        if (spec == null) {
            return PhysicalCardLayoutPx(
                widthPx = heroWidthPx,
                heightPx = heroHeightPx,
                bottomAlignOffsetPx = 0f
            )
        }
        val effectiveAspect = ConsolePhysicalCatalog.resolveMorphedBoxAspect(spec, coverAspectOverride)
        val scaleH = ConsolePhysicalCatalog.relativeBoxScaleFactor(spec)
        var hPx = (heroHeightPx * scaleH).coerceIn(heroHeightPx * 0.65f, viewportHeightPx * 0.65f)
        val maxWPx = if (isHorizontal) viewportWidthPx * 0.44f else viewportWidthPx * 0.82f
        val rawWPx = hPx * effectiveAspect
        val wPx = rawWPx.coerceIn(heroWidthPx * 0.58f, maxWPx)
        if (rawWPx > maxWPx) {
            hPx = (wPx / effectiveAspect).coerceAtLeast(heroHeightPx * 0.48f)
        }
        val bottomAlignPx = if (isHorizontal) (heroHeightPx - hPx) * 0.5f else 0f
        return PhysicalCardLayoutPx(
            widthPx = wPx,
            heightPx = hPx,
            bottomAlignOffsetPx = bottomAlignPx
        )
    }

    /**
     * Returns the vertical height (in dp) from the top edge of the carousel viewport down to the
     * actual top edge of the focused card (including [bottomAlignOffsetDp] when a horizontal box
     * rests lower on the floor line) so the top logo sits dead-centered vertically in that band.
     */
    fun solveTopLogoBandHeightDp(
        viewportHeightDp: Float,
        heroHeightDp: Float,
        verticalTrackShiftDp: Float,
        bottomAlignOffsetDp: Float = 0f
    ): Float = ((viewportHeightDp - heroHeightDp) * 0.5f + verticalTrackShiftDp + bottomAlignOffsetDp)
        .coerceAtLeast(28f)

    /**
     * Places the top carousel logo vertically dead-centered between the top of the screen and the
     * top edge of the focused card while guaranteeing zero overlap across compact viewports.
     */
    fun solveTopLogoPlacementDp(
        viewportHeightDp: Float,
        heroHeightDp: Float,
        verticalTrackShiftDp: Float,
        isHorizontal: Boolean,
        logoSlotHeightDp: Float,
        preferredTopPadDp: Float = -1f,
        minTopPadDp: Float = if (isHorizontal) 8f else 6f,
        minClearanceDp: Float = if (isHorizontal) 8f else 6f,
        bottomAlignOffsetDp: Float = 0f
    ): Float {
        val cardTopDp = solveTopLogoBandHeightDp(
            viewportHeightDp = viewportHeightDp,
            heroHeightDp = heroHeightDp,
            verticalTrackShiftDp = verticalTrackShiftDp,
            bottomAlignOffsetDp = bottomAlignOffsetDp
        )
        val centeredTopDp = if (preferredTopPadDp >= 0f) {
            preferredTopPadDp
        } else {
            (cardTopDp - logoSlotHeightDp) * 0.5f
        }
        val maxAllowedTopDp = (cardTopDp - logoSlotHeightDp - minClearanceDp)
            .coerceAtLeast(minTopPadDp)
        return centeredTopDp.coerceIn(minTopPadDp, maxAllowedTopDp)
    }

    const val UNIFIED_COVER_DECODE_MAX_PX = 512
    const val UNIFIED_SPINE_DECODE_MAX_PX = 384
    const val FAST_SCROLL_SECONDARY_SETTLE_MS = 120L

    /**
     * Quantizes Coil decode dimensions to 64px buckets so carousel slots and ±6 prewarm
     * requests share exact RAM cache keys even across minor viewport layout differences.
     */
    fun quantizeDecodeSize(px: Float): Int =
        ((px / 64f).roundToInt() * 64).coerceIn(128, 1024)

    fun solveTargetDecodeSizePx(
        cardWidthPx: Float,
        cardHeightPx: Float,
        isConsole: Boolean
    ): Pair<Int, Int> {
        return if (isConsole) {
            val w = quantizeDecodeSize(cardWidthPx.coerceIn(384f, 576f))
            val h = quantizeDecodeSize(cardHeightPx.coerceIn(288f, 448f))
            w to h
        } else {
            // Unified 512x512 Scale.FIT bucket shared by Carousel, Prewarm, Bookshelf & Screen 2
            // so the same game cover is never decoded twice at conflicting dimensions.
            UNIFIED_COVER_DECODE_MAX_PX to UNIFIED_COVER_DECODE_MAX_PX
        }
    }

    data class ConsolePopoutMetrics(
        val popoutWidthPx: Float,
        val popoutHeightPx: Float,
        val compositeWidthPx: Float,
        val horizontalOverflowPerSidePx: Float
    )

    fun solveConsolePopoutMetrics(
        cardWidthPx: Float,
        cardHeightPx: Float,
        isHorizontal: Boolean,
        isFolder: Boolean
    ): ConsolePopoutMetrics {
        val wFactor = when {
            isFolder -> FOLDER_POPOUT_WIDTH_FACTOR
            isHorizontal -> CONSOLE_POPOUT_WIDTH_FACTOR_HORIZONTAL
            else -> CONSOLE_POPOUT_WIDTH_FACTOR_VERTICAL
        }
        val hFactor = when {
            isFolder -> FOLDER_POPOUT_HEIGHT_FACTOR
            isHorizontal -> CONSOLE_POPOUT_HEIGHT_FACTOR_HORIZONTAL
            else -> CONSOLE_POPOUT_HEIGHT_FACTOR_VERTICAL
        }
        val popoutWidthPx = cardWidthPx * wFactor
        val popoutHeightPx = cardHeightPx * hFactor
        val bleedPerSidePx = (cardWidthPx * ((wFactor - 1f) * 0.5f + CONSOLE_BLEED_MARGIN_RATIO))
            .coerceAtLeast(cardWidthPx * 0.10f)
        val compositeWidthPx = cardWidthPx + bleedPerSidePx * 2f
        return ConsolePopoutMetrics(
            popoutWidthPx = popoutWidthPx,
            popoutHeightPx = popoutHeightPx,
            compositeWidthPx = compositeWidthPx,
            horizontalOverflowPerSidePx = bleedPerSidePx
        )
    }

    const val MAX_TILT_DEG = 68f
    const val TILT_AT_ONE_DEG = 38f
    const val TILT_AT_TWO_DEG = 50f
    const val TILT_AT_THREE_DEG = 60f
    const val TILT_AT_FOUR_DEG = 68f
    const val COVER_FLOW_SPRING_DAMPING = 0.62f
    const val COVER_FLOW_SPRING_STIFFNESS = 195f
    const val SPOTLIGHT_FADE_OUT_MS = 135
    const val SPOTLIGHT_FADE_IN_MS = 850

    const val PERSPECTIVE_MULTIPLIER = 2.0f
    const val Z_STEP_FIRST_RATIO = 2.15f
    const val Z_STEP_TAIL_RATIO = 0.48f
    const val CONSOLE_Z_STEP_FIRST_RATIO = 2.15f
    const val CONSOLE_Z_STEP_TAIL_RATIO = 0.48f

    const val DESATURATION_MAX = 0.0f
    const val SHADE_AT_ONE = 0.58f
    const val SHADE_AT_TWO = 0.78f
    const val SHADE_AT_THREE = 0.87f
    const val CONSOLE_SHADE_AT_ONE = 0.58f
    const val CONSOLE_SHADE_AT_TWO = 0.78f
    const val SHADE_MAX = 0.93f
    const val SCROLL_STAGE_DIM_CENTER = 0.52f
    const val SCROLL_STAGE_DIM_WING_BOOST = 0.16f
    const val REFLECTION_HEIGHT_FRACTION = 0.30f
    const val REFLECTION_GAP_DP = 1.5f
    const val REFLECTION_TOP_ALPHA = 0.70f
    const val REFLECTION_LIGHT_TOP_ALPHA = 0.45f
    const val REFLECTION_SCROLL_FLOOR = 0.55f
    const val REFLECTION_MAX_OFFSET = 2.5f

    const val COMPOSE_CAMERA_DISTANCE_FACTOR = 36f

    /**
     * Scales Compose camera distance with card dimensions so steep 50°-68° wing tilts never swing
     * past Skia's eye plane (`w <= 0`) at low densities (e.g. mdpi 1.0x) or large screens.
     */
    fun solveCameraDistance(cardWidthPx: Float, cardHeightPx: Float, density: Float): Float =
        maxOf(COMPOSE_CAMERA_DISTANCE_FACTOR * density, maxOf(cardWidthPx, cardHeightPx) * 0.11f)

    fun visibleSlots(
        visualPosition: Float,
        count: Int,
        infiniteLoop: Boolean = true,
        isConsoleDeck: Boolean = false
    ): List<VerticalCarouselSlot> {
        if (count <= 0) return emptyList()
        val maxOffset = maxRenderOffset(isConsoleDeck)
        val cutoff = visibleCutoff(isConsoleDeck)
        if (!infiniteLoop) {
            val center = visualPosition.roundToInt().coerceIn(0, count - 1)
            val start = (center - maxOffset).coerceAtLeast(0)
            val end = (center + maxOffset).coerceAtMost(count - 1)
            val out = ArrayList<VerticalCarouselSlot>(end - start + 1)
            for (i in start..end) {
                val offset = i.toFloat() - visualPosition
                if (abs(offset) <= cutoff) {
                    out += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return out
        }

        if (count <= maxOffset * 2 + 1) {
            val out = ArrayList<VerticalCarouselSlot>(count)
            for (i in 0 until count) {
                val offset = VerticalCarouselMath.shortestCircularOffset(i, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    out += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return out
        }

        val center = VerticalCarouselMath.wrapIndex(visualPosition.roundToInt(), count)
        val seen = HashSet<Int>(maxOffset * 2 + 1)
        val out = ArrayList<VerticalCarouselSlot>(maxOffset * 2 + 1)
        for (delta in -maxOffset..maxOffset) {
            val idx = VerticalCarouselMath.wrapIndex(center + delta, count)
            if (seen.add(idx)) {
                val offset = VerticalCarouselMath.shortestCircularOffset(idx, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    out += VerticalCarouselSlot(index = idx, offset = offset)
                }
            }
        }
        return out
    }

    /**
     * Exact pinhole-camera perspective foreshortening replicating `perspective(P) translateZ(-z)`.
     * Unified across Console and Games decks so the focused card stands out boldly (`>2.0×` vs wing 1).
     */
    fun scaleFor(offset: Float, isConsoleDeck: Boolean = false): Float {
        val ad = abs(offset)
        val firstStep = if (isConsoleDeck) CONSOLE_Z_STEP_FIRST_RATIO else Z_STEP_FIRST_RATIO
        val tailStep = if (isConsoleDeck) CONSOLE_Z_STEP_TAIL_RATIO else Z_STEP_TAIL_RATIO
        val zDepth = if (ad <= 1f) {
            ad * firstStep
        } else {
            firstStep + (ad - 1f) * tailStep
        }
        return (PERSPECTIVE_MULTIPLIER / (PERSPECTIVE_MULTIPLIER + zDepth)).coerceIn(0.32f, 1f)
    }

    /**
     * Progressive inward amphitheater wing tilt so cards angle steadily further inward toward
     * the center card the further out they sit (`0° -> 38° -> 50° -> 60° -> 68°`):
     * - Horizontal (`rotationY`): left cards (`offset < 0`) tilt `+`, right cards (`offset > 0`) tilt `-`.
     * - Vertical (`rotationX`): top cards (`offset < 0`) tilt `-`, bottom cards (`offset > 0`) tilt `+`.
     */
    fun tiltAngleDegrees(
        offset: Float,
        isHorizontal: Boolean,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion) return 0f
        val ad = abs(offset)
        if (ad < 0.0001f) return 0f
        val mag = when {
            ad <= 1f -> lerpSmooth(0f, TILT_AT_ONE_DEG, ad)
            ad <= 2f -> lerpSmooth(TILT_AT_ONE_DEG, TILT_AT_TWO_DEG, ad - 1f)
            ad <= 3f -> lerpSmooth(TILT_AT_TWO_DEG, TILT_AT_THREE_DEG, ad - 2f)
            ad <= 4f -> lerpSmooth(TILT_AT_THREE_DEG, TILT_AT_FOUR_DEG, ad - 3f)
            else -> TILT_AT_FOUR_DEG
        }
        val sign = if (offset < 0f) -1f else 1f
        return if (isHorizontal) {
            -sign * mag
        } else {
            sign * mag
        }
    }

    /**
     * Realistic theater distance spotlight falloff (zero grey wash, `0.00` in Light mode):
     * `0.00` -> `0.58` (1) -> `0.78` (2) -> `0.87` (3) -> `0.93` (4+).
     */
    fun shadeAlphaFor(
        offset: Float,
        isLightTheme: Boolean = false,
        isConsoleDeck: Boolean = false
    ): Float {
        if (isLightTheme) return 0f
        val ad = abs(offset)
        val atOne = if (isConsoleDeck) CONSOLE_SHADE_AT_ONE else SHADE_AT_ONE
        val atTwo = if (isConsoleDeck) CONSOLE_SHADE_AT_TWO else SHADE_AT_TWO
        return when {
            ad <= 1f -> lerpSmooth(0f, atOne, ad)
            ad <= 2f -> atOne + (atTwo - atOne) * (ad - 1f)
            ad <= 3f -> atTwo + (SHADE_AT_THREE - atTwo) * (ad - 2f)
            else -> (SHADE_AT_THREE + (SHADE_MAX - SHADE_AT_THREE) * (ad - 3f)).coerceAtMost(SHADE_MAX)
        }
    }

    /**
     * Theater stage dimming combining realistic distance falloff with pure-black scroll-state dimming:
     * while spinning (`spotlightIntensity == 0f`), passing center dims `52%` and outer wings deepen;
     * when stopped (`spotlightIntensity == 1f`), center lifts to `0%` dim with smooth spill to flanks.
     * Light mode disables all unselected and scroll-state darkening (`0f`).
     */
    fun stageShadeAlphaFor(
        offset: Float,
        spotlightIntensity: Float,
        isLightTheme: Boolean = false,
        isConsoleDeck: Boolean = false
    ): Float {
        if (isLightTheme) return 0f
        val base = shadeAlphaFor(offset, isLightTheme = false, isConsoleDeck = isConsoleDeck)
        val spot = spotlightIntensity.coerceIn(0f, 1f)
        val centerWeight = (1f - abs(offset) / 1.1f).coerceIn(0f, 1f)
        val scrollDim = (1f - spot) * (
            SCROLL_STAGE_DIM_CENTER * centerWeight +
                SCROLL_STAGE_DIM_WING_BOOST * (1f - centerWeight)
            )
        return (base + scrollDim).coerceIn(0f, 0.94f)
    }

    /**
     * Smooth wing distance falloff for mirrored floor reflections strictly on the center ±2 cards:
     * `0 -> 1.00`, `1 -> 0.55`, `2 -> 0.24`, `>= 2.5 -> 0.00` (eliminating offscreen FBOs on outer wings).
     */
    fun reflectionDistanceWeight(offset: Float): Float {
        val ad = abs(offset)
        return when {
            ad <= 1f -> lerpSmooth(1.00f, 0.55f, ad)
            ad <= 2f -> lerpSmooth(0.55f, 0.24f, ad - 1f)
            ad < REFLECTION_MAX_OFFSET -> lerpSmooth(0.24f, 0.00f, (ad - 2f) / (REFLECTION_MAX_OFFSET - 2f))
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    /**
     * Effective reflection alpha multiplier factoring in wing distance, scroll state
     * (`55%` floor while scrolling, blooming to `100%` when stopped), and Light theme (`0.45 / 0.70`).
     */
    fun reflectionIntensityFor(
        offset: Float,
        spotlightIntensity: Float,
        isLightTheme: Boolean = false
    ): Float {
        val distWeight = reflectionDistanceWeight(offset)
        if (distWeight <= 0.001f) return 0f
        return if (isLightTheme) {
            (distWeight * (REFLECTION_LIGHT_TOP_ALPHA / REFLECTION_TOP_ALPHA)).coerceIn(0f, 1f)
        } else {
            val motionMult = REFLECTION_SCROLL_FLOOR +
                (1f - REFLECTION_SCROLL_FLOOR) * spotlightIntensity.coerceIn(0f, 1f)
            (distWeight * motionMult).coerceIn(0f, 1f)
        }
    }

    /**
     * Zero desaturation across all wings so shadowed cards keep rich true colors instead of muddy grey.
     */
    fun desaturationFor(offset: Float, isLightTheme: Boolean = false): Float = 0f

    /**
     * Solid opaque cards across all visible and bezel-bleeding slots, feathering to `0f`
     * strictly off-screen before [visibleCutoff].
     */
    fun alphaFor(offset: Float, isConsoleDeck: Boolean = false): Float {
        val ad = abs(offset)
        val solidEnd = 5.2f
        val cutoff = visibleCutoff(isConsoleDeck)
        return when {
            ad <= solidEnd -> 1f
            ad < cutoff -> lerpSmooth(1f, 0f, (ad - solidEnd) / (cutoff - solidEnd))
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    fun zIndexFor(offset: Float): Float = 1000f - abs(offset) * 10f

    /**
     * Solves `(heroWidthPx, heroHeightPx)`:
     * - Consoles (`isConsoleDeck = true`): padded `4:3` cards leaving room for top logo and floor reflection.
     * - Games (`isConsoleDeck = false`): bold center hero leaving room for top logo and floor reflection.
     */
    fun solveHeroCardSizePx(
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        cardAspect: Float,
        isHorizontal: Boolean,
        reserveTopLogo: Boolean = false,
        isConsoleDeck: Boolean = false
    ): Pair<Float, Float> {
        val safeW = viewportWidthPx.coerceAtLeast(120f)
        val safeH = viewportHeightPx.coerceAtLeast(120f)
        val aspect = cardAspect.coerceIn(0.45f, 2.2f)
        return if (isConsoleDeck) {
            if (isHorizontal) {
                val heroH = minOf(
                    safeH * CONSOLE_HERO_HEIGHT_FRAC_HORIZONTAL,
                    (safeW * CONSOLE_HERO_MAX_WIDTH_FRAC_HORIZONTAL) / aspect
                ).coerceAtLeast(72f)
                val heroW = (heroH * aspect).coerceAtLeast(72f)
                heroW to heroH
            } else {
                val heroW = minOf(
                    safeW * CONSOLE_HERO_MAX_WIDTH_FRAC_VERTICAL,
                    (safeH * CONSOLE_HERO_HEIGHT_FRAC_VERTICAL) * aspect
                ).coerceAtLeast(72f)
                val heroH = (heroW / aspect).coerceAtLeast(72f)
                heroW to heroH
            }
        } else if (isHorizontal) {
            val hFrac = if (reserveTopLogo) 0.56f else 0.63f
            val heroH = minOf(safeH * hFrac, (safeW * 0.44f) / aspect).coerceAtLeast(72f)
            val heroW = (heroH * aspect).coerceAtLeast(72f)
            heroW to heroH
        } else {
            val heroW = minOf(safeW * 0.78f, (safeH * 0.50f) * aspect).coerceAtLeast(72f)
            val heroH = (heroW / aspect).coerceAtLeast(72f)
            heroW to heroH
        }
    }

    /**
     * Computes signed center translation along the active carousel axis, packing Wings 1..3
     * inside `< 0.50 * viewport` and landing Wing 4 at `0.51 * viewport` while keeping
     * buffers `5..6` off-screen.
     */
    fun translationPxFor(
        offset: Float,
        heroPrimarySpanPx: Float,
        viewportPrimarySpanPx: Float,
        reduceMotion: Boolean = false,
        isConsoleDeck: Boolean = false
    ): Float {
        val ad = abs(offset)
        if (ad < 0.0001f) return 0f
        val safeViewport = viewportPrimarySpanPx.coerceAtLeast(heroPrimarySpanPx + 32f)
        val cosTilt = cos(TILT_AT_ONE_DEG * (PI.toFloat() / 180f))
        val wing1Half = if (reduceMotion) {
            heroPrimarySpanPx * 0.42f
        } else {
            heroPrimarySpanPx * scaleFor(1f, isConsoleDeck = isConsoleDeck) * cosTilt * 0.5f
        }
        val gap = (heroPrimarySpanPx * 0.08f).coerceIn(10f, 26f)
        val firstOffset = (heroPrimarySpanPx * 0.5f + wing1Half + gap)
            .coerceAtMost(safeViewport * 0.33f)
        val edgeTarget = safeViewport * 0.51f
        val wingStep = ((edgeTarget - firstOffset) / 3f)
            .coerceIn(heroPrimarySpanPx * 0.10f, heroPrimarySpanPx * 0.95f)
        val raw = if (ad <= 1f) {
            ad * firstOffset
        } else {
            firstOffset + (ad - 1f) * wingStep
        }
        return if (offset < 0f) -raw else raw
    }

    private fun lerpSmooth(a: Float, b: Float, t: Float): Float {
        val s = VerticalCarouselMath.smoothStep01(t.coerceIn(0f, 1f))
        return a + (b - a) * s
    }
}

@Immutable
data class ReelCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val imageUrl: String?,
    val bundledArtRes: Int?,
    val consoleId: String?,
    val silhouette: ConsoleHardwareSilhouette?,
    val fitArtwork: Boolean,
    val fallbackLabel: String,
    val isConsole: Boolean = false,
    val isFolder: Boolean = false,
    val folderArtKey: String? = null,
    val logoUrl: String? = null,
    val solidBackgroundColor: Color? = null,
    val boxSpec: PhysicalBoxSpec? = null,
    val spineArtUrl: String? = null,
    val clearLogoUrl: String? = null,
    val isPhysicalGameBox: Boolean = false,
    val backArtUrl: String? = null,
    val screenshotUrl: String? = null,
    val description: String = "",
    val developer: String? = null,
    val publisher: String? = null,
    val releaseYear: Int? = null,
    val players: String? = null
)

private fun LibraryDeckItem.toReelCardItem(isCloudRomm: Boolean): ReelCardItem = when (this) {
    is LibraryDeckItem.ConsoleDeck -> {
        val c = console
        val style = ConsolePlatformPalette.forConsoleId(c.id)
        val countLabel = if (isCloudRomm) {
            if (gameCount == 1) "1 CLOUD ROM" else "$gameCount CLOUD ROMS"
        } else {
            if (gameCount == 1) "1 GAME" else "$gameCount GAMES"
        }
        val mfg = c.manufacturer.takeIf { it.isNotBlank() }?.uppercase()
        ReelCardItem(
            id = id,
            title = c.name,
            subtitle = if (mfg != null) "$mfg · $countLabel" else countLabel,
            accent = style.primaryAccent,
            imageUrl = c.photoUrl?.takeIf { it.isNotBlank() },
            bundledArtRes = ConsoleBundledArtwork.hardwareArtRes(c.id),
            consoleId = c.id,
            silhouette = null,
            fitArtwork = true,
            fallbackLabel = c.shortName.ifBlank { c.id.uppercase() },
            isConsole = true,
            isFolder = false,
            logoUrl = c.logoUrl?.takeIf { it.isNotBlank() },
            solidBackgroundColor = ConsolePlatformPalette.solidCardColorFor(style)
        )
    }
    is LibraryDeckItem.BuiltInFolder -> {
        val style = ConsolePlatformPalette.forConsoleId(kind.paletteKey)
        val countLabel = if (isCloudRomm) {
            if (gameCount == 1) "1 CLOUD ROM" else "$gameCount CLOUD ROMS"
        } else {
            if (gameCount == 1) "1 GAME" else "$gameCount GAMES"
        }
        ReelCardItem(
            id = id,
            title = kind.title,
            subtitle = countLabel,
            accent = style.primaryAccent,
            imageUrl = null,
            bundledArtRes = ConsoleBundledArtwork.folderArtRes(kind.paletteKey),
            consoleId = null,
            silhouette = kind.silhouette,
            fitArtwork = true,
            fallbackLabel = kind.badgeText,
            isConsole = true,
            isFolder = true,
            folderArtKey = kind.paletteKey,
            solidBackgroundColor = ConsolePlatformPalette.solidCardColorFor(style)
        )
    }
    is LibraryDeckItem.CustomCollectionFolder -> {
        val style = ConsolePlatformPalette.forConsoleId("folder_collection")
        val countLabel = if (isCloudRomm) {
            if (gameCount == 1) "1 CLOUD ROM" else "$gameCount CLOUD ROMS"
        } else {
            if (gameCount == 1) "1 GAME" else "$gameCount GAMES"
        }
        ReelCardItem(
            id = id,
            title = collection.name,
            subtitle = "COLLECTION · $countLabel",
            accent = style.primaryAccent,
            imageUrl = null,
            bundledArtRes = ConsoleBundledArtwork.folderArtRes("folder_collection"),
            consoleId = null,
            silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
            fitArtwork = true,
            fallbackLabel = "LIST",
            isConsole = true,
            isFolder = true,
            folderArtKey = "folder_collection",
            solidBackgroundColor = ConsolePlatformPalette.solidCardColorFor(style)
        )
    }
}

private fun GameItem.toReelCardItem(isCloudRomm: Boolean): ReelCardItem {
    val style = ConsolePlatformPalette.forConsoleId(consoleId)
    val spec = ConsolePhysicalCatalog.boxSpecFor(consoleId)
    val subParts = buildList {
        releaseYear?.let { add(it.toString()) }
        genre?.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
        if (isEmpty()) add(consoleId.uppercase())
        if (isCloudRomm) add("CLOUD")
    }
    return ReelCardItem(
        id = id,
        title = displayTitle,
        subtitle = subParts.take(2).joinToString(" · "),
        accent = style.primaryAccent,
        // Always wrap flat 2D box art on the live 3D Carousel front face (zero double-3D).
        imageUrl = boxArtUrl?.takeIf { it.isNotBlank() }
            ?: box3dArtUrl?.takeIf { it.isNotBlank() }
            ?: heroArtUrl?.takeIf { it.isNotBlank() }
            ?: screenshotUrl?.takeIf { it.isNotBlank() },
        bundledArtRes = null,
        consoleId = consoleId,
        silhouette = null,
        fitArtwork = false,
        fallbackLabel = style.monogram.ifBlank { consoleId.uppercase() },
        isConsole = false,
        solidBackgroundColor = Color(spec.spineBackgroundArgb),
        boxSpec = spec,
        spineArtUrl = spineArtUrl?.takeIf { it.isNotBlank() },
        clearLogoUrl = clearLogoUrl?.takeIf { it.isNotBlank() },
        isPhysicalGameBox = true,
        backArtUrl = boxBackArtUrl?.takeIf { it.isNotBlank() },
        screenshotUrl = screenshotUrl?.takeIf { it.isNotBlank() },
        description = description,
        developer = developer?.takeIf { it.isNotBlank() },
        publisher = publisher?.takeIf { it.isNotBlank() },
        releaseYear = releaseYear,
        players = players?.takeIf { it.isNotBlank() }
    )
}

/**
 * Console Menu wrapper for the unified 9-card 3D Cover Flow Carousel (`4:3` padded hardware
 * slabs, 4 flanks per side):
 * - Single-Screen mode: exact 50/50 split with Vertical Cover Flow on the LEFT and [ConsoleDetailsCard] on the RIGHT.
 * - Dual-Screen mode: 100% full primary screen Horizontal Cover Flow with top Console Logo, stage spotlight & floor reflection.
 */
@Composable
fun ReelConsoleCarousel(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    isSingleScreenMode: Boolean,
    reduceMotion: Boolean,
    isCloudRomm: Boolean = false,
    bestGamesByConsoleId: Map<String, List<ConsoleBestGameShowcase>> = emptyMap(),
    onBestGameClick: ((GameItem) -> Unit)? = null,
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit = {},
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val safeIndex = focusedIndex.coerceIn(0, items.lastIndex)
    val cardItems = remember(items, isCloudRomm) {
        items.map { it.toReelCardItem(isCloudRomm = isCloudRomm) }
    }
    var lastDeckIndex by remember(items.size) { mutableIntStateOf(safeIndex) }
    var travelDirection by remember { mutableIntStateOf(1) }
    if (safeIndex != lastDeckIndex) {
        val dir = ConsoleDetailsTransitionLogic.shortestArcDirection(
            previousIndex = lastDeckIndex,
            currentIndex = safeIndex,
            totalCount = items.size
        )
        if (dir != 0) travelDirection = dir
        lastDeckIndex = safeIndex
    }

    if (isSingleScreenMode) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .testTag("reel_console_single_screen_split"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Reel3DCarouselStage(
                items = cardItems,
                focusedIndex = safeIndex,
                cardAspect = ReelCarouselMath.CONSOLE_CARD_ASPECT,
                isHorizontal = false,
                reduceMotion = reduceMotion,
                showTopGameLogo = false,
                showTopConsoleLogo = false,
                isConsoleDeck = true,
                onItemFocus = onDeckItemFocus,
                onItemClick = onDeckItemClick,
                onItemLongPress = onDeckItemLongPress,
                onVisualCenterIndexChange = onVisualCenterIndexChange,
                modifier = Modifier
                    .weight(0.50f)
                    .fillMaxHeight()
                    .testTag("console_reel_carousel_vertical")
            )
            val detailsData = remember(items[safeIndex], isCloudRomm, bestGamesByConsoleId) {
                val base = ConsoleDetailsCardData.fromDeckItem(items[safeIndex], isCloudCollection = isCloudRomm)
                val matchedBest = base.consoleId?.let { cid ->
                    bestGamesByConsoleId[cid] ?: bestGamesByConsoleId[cid.removePrefix("romm_")]
                }
                if (matchedBest != null) base.copy(bestGames = matchedBest) else base
            }
            ConsoleDetailsCard(
                data = detailsData,
                reduceMotion = reduceMotion,
                isFullScreenShowcase = false,
                transitionAxis = ConsoleDetailsTransitionAxis.VERTICAL,
                transitionDirection = travelDirection,
                debounceRapidChanges = true,
                onBestGameClick = onBestGameClick,
                modifier = Modifier
                    .weight(0.50f)
                    .fillMaxHeight()
                    .padding(end = 14.dp, top = 12.dp, bottom = 12.dp)
            )
        }
    } else {
        Reel3DCarouselStage(
            items = cardItems,
            focusedIndex = safeIndex,
            cardAspect = ReelCarouselMath.CONSOLE_CARD_ASPECT,
            isHorizontal = true,
            reduceMotion = reduceMotion,
            showTopGameLogo = false,
            showTopConsoleLogo = true,
            isConsoleDeck = true,
            onItemFocus = onDeckItemFocus,
            onItemClick = onDeckItemClick,
            onItemLongPress = onDeckItemLongPress,
            onVisualCenterIndexChange = onVisualCenterIndexChange,
            modifier = modifier
                .fillMaxSize()
                .testTag("console_reel_carousel_horizontal")
        )
    }
}

/**
 * Games Library wrapper for the 9-card 3D Cover Flow Carousel (`4:5` portrait box-art cards)
 * with a unified equal-area scraped Clear Logo pinned cleanly above the focused box.
 */
@Composable
fun ReelGamesCarousel(
    games: List<GameItem>,
    focusedIndex: Int,
    isHorizontal: Boolean,
    reduceMotion: Boolean,
    isCloudRomm: Boolean = false,
    onGameFocus: (Int) -> Unit,
    onGameClick: (Int) -> Unit,
    onGameLongPress: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (games.isEmpty()) return
    val safeIndex = focusedIndex.coerceIn(0, games.lastIndex)
    val cardItems = remember(games, isCloudRomm) {
        games.map { it.toReelCardItem(isCloudRomm = isCloudRomm) }
    }
    Reel3DCarouselStage(
        items = cardItems,
        focusedIndex = safeIndex,
        cardAspect = ReelCarouselMath.GAME_CARD_ASPECT,
        isHorizontal = isHorizontal,
        reduceMotion = reduceMotion,
        showTopGameLogo = true,
        isConsoleDeck = false,
        onItemFocus = onGameFocus,
        onItemClick = onGameClick,
        onItemLongPress = onGameLongPress,
        modifier = modifier.testTag(
            if (isHorizontal) "games_reel_carousel_horizontal" else "games_reel_carousel_vertical"
        )
    )
}

@Stable
private class StageSpotlightClockCache {
    private var lastSampleMs: Long = Long.MIN_VALUE
    private var lastPositions: DualSpotlightPositions =
        DualSpotlightTrajectory.sample(DualSpotlightTrajectory.STATIC_PHASE)

    fun current(reduceMotion: Boolean, batterySaver: Boolean): DualSpotlightPositions {
        if (reduceMotion || batterySaver) {
            return DualSpotlightTrajectory.sample(DualSpotlightTrajectory.STATIC_PHASE)
        }
        val nowMs = android.os.SystemClock.uptimeMillis()
        if (lastSampleMs == Long.MIN_VALUE || nowMs - lastSampleMs >= 16L) {
            lastSampleMs = nowMs
            lastPositions = DualSpotlightTrajectory.sample(DualSpotlightTrajectory.phaseForUptimeMs(nowMs))
        }
        return lastPositions
    }
}

@Stable
private class Box3DInspectionHolder {
    var yawDeg by mutableFloatStateOf(0f)
    var pitchDeg by mutableFloatStateOf(0f)
    var zoom by mutableFloatStateOf(PhysicalBox3DMath.MIN_ZOOM)
    var zoomProgress by mutableFloatStateOf(0f)
    var hintAlpha by mutableFloatStateOf(0f)
    var isInspecting by mutableStateOf(false)
}

@Composable
private fun Box3DInspectionDriver(
    box3dInspection: Box3DInspectionState?,
    isPhysicalGameDeck: Boolean,
    safeFocused: Int,
    reduceMotion: Boolean,
    holder: Box3DInspectionHolder
) {
    val stickVector = if (box3dInspection != null && isPhysicalGameDeck) {
        box3dInspection.rightStickVectorFlow.collectAsState().value
    } else {
        RightStickVector()
    }
    val triggerZoom = if (box3dInspection != null && isPhysicalGameDeck) {
        box3dInspection.triggerZoomVectorFlow.collectAsState().value
    } else {
        TriggerZoomVector()
    }
    val resetPulse = if (box3dInspection != null && isPhysicalGameDeck) {
        box3dInspection.resetPulseFlow.collectAsState().value
    } else {
        0L
    }
    val latestStick by rememberUpdatedState(stickVector)
    val latestTrigger by rememberUpdatedState(triggerZoom)
    val latestInspection by rememberUpdatedState(box3dInspection)

    LaunchedEffect(safeFocused, resetPulse) {
        holder.yawDeg = 0f
        holder.pitchDeg = 0f
        holder.zoom = PhysicalBox3DMath.MIN_ZOOM
        holder.zoomProgress = 0f
        holder.isInspecting = false
        holder.hintAlpha = 0f
        latestInspection?.onRotatedStateChanged(false)
    }

    val isInspectingNow = isPhysicalGameDeck &&
        (stickVector.isActive ||
            triggerZoom.isActive ||
            abs(holder.yawDeg) > 0.25f ||
            abs(holder.pitchDeg) > 0.25f ||
            holder.zoom > 1.01f)
    val isInspectionInputActive = isPhysicalGameDeck && (stickVector.isActive || triggerZoom.isActive)
    val shouldRunInspectionClock = isPhysicalGameDeck && PhysicalBox3DMath.shouldContinueInspectionLoop(
        yawDeg = holder.yawDeg,
        pitchDeg = holder.pitchDeg,
        zoom = holder.zoom,
        stickActive = stickVector.isActive,
        triggerActive = triggerZoom.isActive
    )

    val hintAlphaAnim = remember { Animatable(0f) }
    LaunchedEffect(isInspectingNow, safeFocused, reduceMotion) {
        if (!isInspectingNow) {
            hintAlphaAnim.snapTo(0f)
            holder.hintAlpha = 0f
            return@LaunchedEffect
        }
        if (reduceMotion) {
            holder.hintAlpha = 1f
            delay(2500L)
            holder.hintAlpha = 0f
        } else {
            hintAlphaAnim.animateTo(1f, animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)) {
                holder.hintAlpha = value
            }
            delay(2500L)
            hintAlphaAnim.animateTo(0f, animationSpec = tween(durationMillis = 400, easing = LinearOutSlowInEasing)) {
                holder.hintAlpha = value
            }
        }
    }

    LaunchedEffect(isInspectionInputActive, shouldRunInspectionClock, isPhysicalGameDeck, safeFocused, reduceMotion) {
        if (!isPhysicalGameDeck || !shouldRunInspectionClock) {
            val active = isPhysicalGameDeck &&
                PhysicalBox3DMath.isInspecting(holder.yawDeg, holder.pitchDeg, holder.zoom)
            holder.isInspecting = active || abs(holder.yawDeg) > 0.35f || abs(holder.pitchDeg) > 0.35f || holder.zoom > 1.005f
            latestInspection?.onRotatedStateChanged(active)
            return@LaunchedEffect
        }
        var lastNs = 0L
        var lastReportedInspecting = PhysicalBox3DMath.isInspecting(holder.yawDeg, holder.pitchDeg, holder.zoom)
        while (true) {
            val frameNs = withFrameNanos { it }
            if (lastNs == 0L) {
                lastNs = frameNs
                continue
            }
            val dtSec = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNs = frameNs
            val stick = latestStick
            val trigger = latestTrigger
            val step = if (reduceMotion && !stick.isActive) {
                PhysicalBox3DMath.InspectionAngleStep(
                    yawDeg = PhysicalBox3DMath.nearestCardinalYawDeg(holder.yawDeg),
                    pitchDeg = 0f,
                    snappedDetentDeg = null
                )
            } else {
                PhysicalBox3DMath.stepInspectionAngles(
                    yawDeg = holder.yawDeg,
                    pitchDeg = holder.pitchDeg,
                    stickX = stick.x,
                    stickY = stick.y,
                    dtSec = dtSec
                )
            }
            val nextZoom = PhysicalBox3DMath.stepInspectionZoom(
                currentZoom = holder.zoom,
                netTriggerInput = trigger.netZoomInput,
                dtSec = dtSec
            )
            holder.yawDeg = step.yawDeg
            holder.pitchDeg = step.pitchDeg
            holder.zoom = nextZoom
            holder.zoomProgress = ((nextZoom - PhysicalBox3DMath.MIN_ZOOM) /
                (PhysicalBox3DMath.MAX_ZOOM - PhysicalBox3DMath.MIN_ZOOM)).coerceIn(0f, 1f)
            if (step.snappedDetentDeg != null) {
                latestInspection?.onDetentHaptic()
            }
            val inspecting = PhysicalBox3DMath.isInspecting(step.yawDeg, step.pitchDeg, nextZoom)
            holder.isInspecting = inspecting || abs(step.yawDeg) > 0.35f || abs(step.pitchDeg) > 0.35f || nextZoom > 1.005f
            if (inspecting != lastReportedInspecting) {
                lastReportedInspecting = inspecting
                latestInspection?.onRotatedStateChanged(inspecting)
            }
            if (!PhysicalBox3DMath.shouldContinueInspectionLoop(
                    yawDeg = step.yawDeg,
                    pitchDeg = step.pitchDeg,
                    zoom = nextZoom,
                    stickActive = stick.isActive,
                    triggerActive = trigger.isActive
                )
            ) {
                if (abs(step.yawDeg) < 0.05f) holder.yawDeg = 0f
                if (abs(step.pitchDeg) < 0.05f) holder.pitchDeg = 0f
                val stillInspecting = PhysicalBox3DMath.isInspecting(holder.yawDeg, holder.pitchDeg, holder.zoom)
                holder.isInspecting = stillInspecting
                latestInspection?.onRotatedStateChanged(stillInspecting)
                break
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Reel3DCarouselStage(
    items: List<ReelCardItem>,
    focusedIndex: Int,
    cardAspect: Float,
    isHorizontal: Boolean,
    reduceMotion: Boolean,
    showTopGameLogo: Boolean = false,
    showTopConsoleLogo: Boolean = false,
    isConsoleDeck: Boolean = false,
    onItemFocus: (Int) -> Unit,
    onItemClick: (Int) -> Unit,
    onItemLongPress: (Int) -> Unit = {},
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val count = items.size
    val safeFocused = focusedIndex.coerceIn(0, count - 1)
    val infiniteLoop = count > 2
    val showTopLogo = showTopGameLogo || showTopConsoleLogo

    val positionAnim = remember { Animatable(safeFocused.toFloat()) }
    val scope = rememberCoroutineScope()
    val currentCount by rememberUpdatedState(count)
    val currentOnFocus by rememberUpdatedState(onItemFocus)
    val currentOnClick by rememberUpdatedState(onItemClick)
    val currentOnLongPress by rememberUpdatedState(onItemLongPress)
    val currentOnVisualCenter by rememberUpdatedState(onVisualCenterIndexChange)
    val density = LocalDensity.current
    val context = LocalContext.current

    // Underdamped bounce spring for tactile overshoot when switching Cover Flow cards.
    LaunchedEffect(safeFocused, count, reduceMotion) {
        val target = if (infiniteLoop) {
            positionAnim.value + VerticalCarouselMath.shortestCircularOffset(
                itemIndex = safeFocused,
                visualPosition = positionAnim.value,
                count = count
            )
        } else {
            safeFocused.toFloat()
        }
        if (reduceMotion) {
            positionAnim.snapTo(target)
        } else if (abs(target - positionAnim.value) > 0.001f) {
            positionAnim.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = ReelCarouselMath.COVER_FLOW_SPRING_DAMPING,
                    stiffness = ReelCarouselMath.COVER_FLOW_SPRING_STIFFNESS
                )
            )
        }
    }

    val visualCenterIndex by remember(count) {
        derivedStateOf {
            if (count <= 0) 0 else VerticalCarouselMath.wrapIndex(positionAnim.value.roundToInt(), count)
        }
    }
    LaunchedEffect(visualCenterIndex, count) {
        currentOnVisualCenter(visualCenterIndex)
    }

    val theme = LocalConsoleTheme.current
    val visibleIndices by remember(count, infiniteLoop, isConsoleDeck) {
        derivedStateOf {
            CardSurfaceLightingMath.visibleWindowIndices(
                centerIndex = visualCenterIndex,
                count = count,
                halfWindow = ReelCarouselMath.maxRenderOffset(isConsoleDeck),
                infiniteLoop = infiniteLoop
            )
        }
    }
    val cornerShape = remember { RoundedCornerShape(ReelCarouselMath.CARD_CORNER_RADIUS_DP.dp) }
    val positionProvider = remember(positionAnim) { { positionAnim.value } }
    var isTouchDragging by remember { mutableStateOf(false) }
    val isSettledAtFocus by remember(safeFocused, count, infiniteLoop) {
        derivedStateOf {
            val dist = abs(
                CardSurfaceLightingMath.offsetForIndex(
                    index = safeFocused,
                    visualPosition = positionAnim.value,
                    count = count,
                    infiniteLoop = infiniteLoop
                )
            )
            !isTouchDragging && dist < 0.025f && abs(positionAnim.velocity) < 0.25f
        }
    }
    PinpointTelemetry.recordRecomposition("ReelCarouselStage")
    val isActivelyScrolling by remember(safeFocused, count, infiniteLoop) {
        derivedStateOf {
            val dist = abs(
                CardSurfaceLightingMath.offsetForIndex(
                    index = safeFocused,
                    visualPosition = positionAnim.value,
                    count = count,
                    infiniteLoop = infiniteLoop
                )
            )
            isTouchDragging || abs(positionAnim.velocity) > 0.35f || dist >= 0.04f
        }
    }
    var secondaryArtSettled by remember { mutableStateOf(true) }
    LaunchedEffect(isActivelyScrolling) {
        if (isActivelyScrolling) {
            secondaryArtSettled = false
            PinpointTelemetry.recordFastScrollDeferredDecode()
        } else {
            delay(ReelCarouselMath.FAST_SCROLL_SECONDARY_SETTLE_MS)
            secondaryArtSettled = true
        }
    }
    DisposableEffect(isActivelyScrolling) {
        if (isActivelyScrolling) {
            BackdropMotionCoordinator.acquireScrollPause()
            onDispose { BackdropMotionCoordinator.releaseScrollPause() }
        } else {
            onDispose { }
        }
    }

    val spotlightAnim = remember { Animatable(1f) }
    LaunchedEffect(isSettledAtFocus, reduceMotion) {
        if (reduceMotion) {
            spotlightAnim.snapTo(if (isSettledAtFocus) 1f else 0f)
        } else if (!isSettledAtFocus) {
            spotlightAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = ReelCarouselMath.SPOTLIGHT_FADE_OUT_MS,
                    easing = LinearOutSlowInEasing
                )
            )
        } else {
            spotlightAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ReelCarouselMath.SPOTLIGHT_FADE_IN_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }
    val spotlightIntensityProvider = remember(spotlightAnim) { { spotlightAnim.value } }
    val batterySaver = LocalBatterySaver.current
    val box3dInspection = LocalBox3DInspectionState.current
    val isPhysicalGameDeck = remember(items) { items.any { it.isPhysicalGameBox } }
    val inspectionHolder = remember { Box3DInspectionHolder() }
    val stageSpotlightClock = remember { StageSpotlightClockCache() }
    val prewarmUrls = remember(items) {
        items.map { it.imageUrl?.takeIf { u -> u.isNotBlank() } ?: it.bundledArtRes }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isHorizontal, count, infiniteLoop, reduceMotion) {
                val decay = exponentialDecay<Float>(frictionMultiplier = 1.9f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    val stepPx = (if (isHorizontal) size.width * 0.22f else size.height * 0.18f).coerceAtLeast(64f)
                    var dragged = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                break
                            }
                            val delta = change.positionChange()
                            val axisDelta = if (isHorizontal) delta.x else delta.y
                            if (abs(axisDelta) > 0.5f) {
                                if (!dragged) {
                                    dragged = true
                                    isTouchDragging = true
                                }
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val nextPos = positionAnim.value - (axisDelta / stepPx)
                                val clamped = if (infiniteLoop) nextPos else nextPos.coerceIn(0f, (currentCount - 1).toFloat())
                                scope.launch { positionAnim.snapTo(clamped) }
                            }
                        }
                    } finally {
                        if (dragged) {
                            isTouchDragging = false
                        }
                    }
                    if (dragged && currentCount > 1) {
                        val vel = velocityTracker.calculateVelocity()
                        val axisVel = (if (isHorizontal) vel.x else vel.y) / stepPx
                        val projected = decay.calculateTargetValue(positionAnim.value, -axisVel)
                        val snappedRaw = projected.roundToInt()
                        val targetFloat = if (infiniteLoop) {
                            snappedRaw.toFloat()
                        } else {
                            snappedRaw.coerceIn(0, currentCount - 1).toFloat()
                        }
                        val targetIdx = VerticalCarouselMath.wrapIndex(snappedRaw, currentCount)
                        currentOnFocus(targetIdx)
                        scope.launch {
                            if (reduceMotion) {
                                positionAnim.snapTo(targetFloat)
                            } else {
                                positionAnim.animateTo(
                                    targetValue = targetFloat,
                                    animationSpec = spring(
                                        dampingRatio = ReelCarouselMath.COVER_FLOW_SPRING_DAMPING,
                                        stiffness = ReelCarouselMath.COVER_FLOW_SPRING_STIFFNESS
                                    )
                                )
                            }
                        }
                    }
                }
            }
    ) {
        if (isPhysicalGameDeck && box3dInspection != null) {
            Box3DInspectionDriver(
                box3dInspection = box3dInspection,
                isPhysicalGameDeck = true,
                safeFocused = safeFocused,
                reduceMotion = reduceMotion,
                holder = inspectionHolder
            )
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val viewportWidthDp = maxWidth
            val viewportHeightDp = maxHeight
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val (heroWidthPx, heroHeightPx) = ReelCarouselMath.solveHeroCardSizePx(
                viewportWidthPx = widthPx,
                viewportHeightPx = heightPx,
                cardAspect = cardAspect,
                isHorizontal = isHorizontal,
                reserveTopLogo = showTopLogo,
                isConsoleDeck = isConsoleDeck
            )
            val heroPrimaryPx = if (isHorizontal) heroWidthPx else heroHeightPx
            val viewportPrimaryPx = if (isHorizontal) widthPx else heightPx
            val verticalTrackShiftPx = heightPx * ReelCarouselMath.verticalTrackShiftFraction(
                isHorizontal = isHorizontal,
                showTopGameLogo = showTopLogo
            )
            val (prewarmW, prewarmH) = remember(heroWidthPx, heroHeightPx, isConsoleDeck) {
                ReelCarouselMath.solveTargetDecodeSizePx(
                    cardWidthPx = heroWidthPx,
                    cardHeightPx = heroHeightPx,
                    isConsole = isConsoleDeck
                )
            }
            val useGpuRelief = ConsoleHardware3DReliefMath.shouldUseGpuHardwareRelief(Build.VERSION.SDK_INT)
            LaunchedEffect(prewarmUrls, visualCenterIndex, prewarmW, prewarmH, isConsoleDeck, useGpuRelief, context) {
                ArtworkPrefetchCoordinator.prewarmCarouselWindow(
                    context = context,
                    urls = prewarmUrls,
                    centerIndex = visualCenterIndex,
                    widthPx = prewarmW,
                    heightPx = prewarmH,
                    radius = 6,
                    allowRgb565 = !isConsoleDeck,
                    transformations = if (isConsoleDeck && !useGpuRelief) listOf(ConsoleHardware3DReliefTransformation) else emptyList(),
                    settleDelayMs = 240L,
                    skipInnerRadius = 4
                )
            }

            val focusedItem = items.getOrNull(visualCenterIndex)
            val focusedCoverAspect = remember(focusedItem?.imageUrl) {
                GameCoverAspectCache.get(focusedItem?.imageUrl)
            }
            val focusedBoxLayout = remember(
                focusedItem?.boxSpec,
                focusedItem?.isPhysicalGameBox,
                focusedCoverAspect,
                heroWidthPx,
                heroHeightPx,
                widthPx,
                heightPx,
                isHorizontal
            ) {
                ReelCarouselMath.solvePhysicalCardSizeAndBottomAlignPx(
                    spec = if (focusedItem?.isPhysicalGameBox == true) focusedItem.boxSpec else null,
                    heroWidthPx = heroWidthPx,
                    heroHeightPx = heroHeightPx,
                    viewportWidthPx = widthPx,
                    viewportHeightPx = heightPx,
                    isHorizontal = isHorizontal,
                    coverAspectOverride = focusedCoverAspect
                )
            }
            val stageSpotlightAccent = focusedItem?.accent ?: Color(0xFF38BDF8)
            val stageSpotlightRenderer = rememberStageSpotlightRenderer(
                accent = stageSpotlightAccent,
                isLightTheme = theme.isLight
            )
            val geometry = remember(
                widthPx,
                heightPx,
                heroWidthPx,
                heroHeightPx,
                heroPrimaryPx,
                viewportPrimaryPx,
                verticalTrackShiftPx,
                isHorizontal,
                count,
                infiniteLoop,
                reduceMotion,
                isConsoleDeck
            ) {
                ReelStageGeometry(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    heroWidthPx = heroWidthPx,
                    heroHeightPx = heroHeightPx,
                    heroPrimaryPx = heroPrimaryPx,
                    viewportPrimaryPx = viewportPrimaryPx,
                    verticalTrackShiftPx = verticalTrackShiftPx,
                    isHorizontal = isHorizontal,
                    count = count,
                    infiniteLoop = infiniteLoop,
                    reduceMotion = reduceMotion,
                    isConsoleDeck = isConsoleDeck
                )
            }

            // Tight, crisp-edged theater stage beam & floor pool strictly hugging the focused card (~1.05x)
            if (!theme.isLight) {
                val spotTopY = (heightPx - focusedBoxLayout.heightPx) * 0.5f +
                    verticalTrackShiftPx + focusedBoxLayout.bottomAlignOffsetPx
                val spotBottomY = spotTopY + focusedBoxLayout.heightPx
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            stageSpotlightRenderer.drawStageBeamAndPool(
                                scope = this,
                                heroCenterX = widthPx * 0.5f,
                                heroTopY = spotTopY,
                                heroBottomY = spotBottomY,
                                heroWidth = focusedBoxLayout.widthPx,
                                intensity = spotlightIntensityProvider(),
                                isHorizontal = isHorizontal
                            )
                        }
                )
            }

            visibleIndices.forEach { slotIndex ->
                val item = items.getOrNull(slotIndex) ?: return@forEach
                val isFocusedPhysicalSlot = slotIndex == safeFocused &&
                    item.isPhysicalGameBox &&
                    item.boxSpec != null
                key(item.id) {
                    ReelCarouselCardSlot(
                        slotIndex = slotIndex,
                        visualCenterIndex = visualCenterIndex,
                        item = item,
                        geometry = geometry,
                        defaultCornerShape = cornerShape,
                        isLightTheme = theme.isLight,
                        batterySaver = batterySaver,
                        isFastScrolling = isActivelyScrolling,
                        secondaryArtSettled = secondaryArtSettled,
                        positionProvider = positionProvider,
                        spotlightIntensityProvider = spotlightIntensityProvider,
                        spotlightClock = stageSpotlightClock,
                        inspectionHolder = if (isFocusedPhysicalSlot) inspectionHolder else null,
                        onFocus = { currentOnFocus(slotIndex) },
                        onClick = { currentOnClick(slotIndex) },
                        onLongClick = { currentOnLongPress(slotIndex) }
                    )
                }
            }

            // Gently dim surrounding carousel cards while zooming in on the focused 3D box (draw-phase only).
            if (isPhysicalGameDeck) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1025f)
                        .graphicsLayer { alpha = inspectionHolder.zoomProgress * 0.58f }
                        .background(Color.Black)
                )
            }

            // Isolated top logo overlay dynamically centered vertically above the focused card's actual top edge
            if (showTopLogo) {
                val focusedCardHeightDp = with(density) { focusedBoxLayout.heightPx.toDp().value }
                val focusedBottomAlignDp = with(density) { focusedBoxLayout.bottomAlignOffsetPx.toDp().value }
                val verticalTrackShiftDp = with(density) { verticalTrackShiftPx.toDp().value }
                CarouselTopLogoOverlay(
                    focusedItem = focusedItem,
                    isHorizontal = isHorizontal,
                    isConsoleLogo = showTopConsoleLogo,
                    viewportWidthDp = viewportWidthDp.value,
                    viewportHeightDp = viewportHeightDp.value,
                    heroHeightDp = focusedCardHeightDp,
                    verticalTrackShiftDp = verticalTrackShiftDp,
                    bottomAlignOffsetDp = focusedBottomAlignDp,
                    reduceMotion = reduceMotion,
                    zoomProgressProvider = { inspectionHolder.zoomProgress },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(1010f)
                )
            }
        }
    }
}

@Composable
private fun CarouselTopLogoOverlay(
    focusedItem: ReelCardItem?,
    isHorizontal: Boolean,
    isConsoleLogo: Boolean,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    heroHeightDp: Float,
    verticalTrackShiftDp: Float,
    bottomAlignOffsetDp: Float = 0f,
    reduceMotion: Boolean,
    zoomProgressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val logoVariant = LocalConsoleLogoVariant.current
    val context = LocalContext.current

    val logoPreset = if (isHorizontal) {
        GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL
    } else {
        GameClearLogoPreset.CAROUSEL_TOP_VERTICAL
    }
    val maxLogoWidthCap = if (isHorizontal) {
        viewportWidthDp * 0.68f
    } else {
        viewportWidthDp * 0.84f
    }
    val targetTopBandHeightDp = ReelCarouselMath.solveTopLogoBandHeightDp(
        viewportHeightDp = viewportHeightDp,
        heroHeightDp = heroHeightDp,
        verticalTrackShiftDp = verticalTrackShiftDp,
        bottomAlignOffsetDp = bottomAlignOffsetDp
    )
    val topBandHeightDp by animateFloatAsState(
        targetValue = targetTopBandHeightDp,
        animationSpec = if (reduceMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
        label = "carouselTopLogoBandHeight"
    )
    val bandClearance = if (isHorizontal) 16f else 12f
    val maxLogoHeightCap = minOf(
        if (isHorizontal) viewportHeightDp * 0.18f else viewportHeightDp * 0.15f,
        (topBandHeightDp - bandClearance).coerceAtLeast(20f)
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(topBandHeightDp.dp)
            .padding(horizontal = 20.dp)
            .graphicsLayer { alpha = (1f - zoomProgressProvider() * 0.92f).coerceIn(0f, 1f) }
    ) {
        if (focusedItem == null) return@Box
        SmoothLogoCrossfadeTransition(
            targetKey = focusedItem.id,
            targetState = focusedItem,
            reduceMotion = reduceMotion,
            contentAlignment = Alignment.Center
        ) { item ->
            if (isConsoleLogo && item.isConsole) {
                val bundledConsoleRes = remember(item.consoleId, logoVariant, theme.themePack) {
                    ConsoleBundledArtwork.logoRes(item.consoleId, logoVariant, theme.themePack)
                }
                val bundledFolderRes = remember(item.folderArtKey) {
                    ConsoleBundledArtwork.folderLogoRes(item.folderArtKey)
                }
                val bundledLogoRes = bundledConsoleRes ?: bundledFolderRes
                val isFolderWordmark = bundledConsoleRes == null && bundledFolderRes != null
                val isCustomCollectionFolder = item.folderArtKey == "folder_collection" && bundledLogoRes == null
                val customLogoUrl = item.logoUrl?.takeIf { url ->
                    url.isNotBlank() && (
                        bundledLogoRes == null ||
                            (!url.startsWith("http://", ignoreCase = true) &&
                                !url.startsWith("https://", ignoreCase = true))
                        )
                }
                val aspectCacheKey = remember(customLogoUrl, bundledLogoRes) {
                    ConsoleLogoAspectCache.keyFor(customLogoUrl, bundledLogoRes)
                }
                var loadedAspect by remember(aspectCacheKey) {
                    mutableStateOf(ConsoleLogoAspectCache.get(aspectCacheKey))
                }
                val readableAccent = theme.readableAccent(item.accent)
                val (logoTransformation, logoColorFilter) = remember(
                    logoVariant,
                    theme.themePack,
                    isFolderWordmark,
                    customLogoUrl,
                    readableAccent,
                    item.consoleId,
                    theme.isLight
                ) {
                    resolveConsoleLogoTransformation(
                        variant = logoVariant,
                        isFolderWordmark = isFolderWordmark,
                        hasCustomLogo = customLogoUrl != null,
                        accent = readableAccent,
                        consoleId = item.consoleId,
                        onLightSurface = theme.isLight,
                        themePack = theme.themePack
                    )
                }
                val logoGpuEffectSpec = remember(
                    logoVariant,
                    theme.themePack,
                    isFolderWordmark,
                    customLogoUrl,
                    readableAccent,
                    item.consoleId,
                    theme.isLight
                ) {
                    resolveConsoleLogoGpuEffectSpec(
                        variant = logoVariant,
                        isFolderWordmark = isFolderWordmark,
                        hasCustomLogo = customLogoUrl != null,
                        accent = readableAccent,
                        consoleId = item.consoleId,
                        onLightSurface = theme.isLight,
                        themePack = theme.themePack
                    )
                }
                val logoReq = remember(customLogoUrl, bundledLogoRes, logoTransformation, context) {
                    val target: Any? = customLogoUrl ?: bundledLogoRes
                    target?.let {
                        ImageRequest.Builder(context)
                            .data(it)
                            .size(
                                ArtworkPrefetchCoordinator.LOGO_PREWARM_WIDTH_PX,
                                ArtworkPrefetchCoordinator.LOGO_PREWARM_HEIGHT_PX
                            )
                            .scale(Scale.FIT)
                            .precision(Precision.INEXACT)
                            .allowHardware(false)
                            .transformations(logoTransformation)
                            .crossfade(false)
                            .build()
                    }
                }
                val defaultAr = if (isFolderWordmark) 7.0f else 3.8f
                val (logoW, logoH) = GameClearLogoSizing.computeBoxDp(
                    aspectRatio = loadedAspect ?: defaultAr,
                    preset = logoPreset,
                    maxWidthOverrideDp = maxLogoWidthCap,
                    maxHeightOverrideDp = maxLogoHeightCap
                )
                when {
                    logoReq != null -> {
                        GpuOutlinedLogoWrapper(
                            spec = logoGpuEffectSpec,
                            logoHeight = logoH.dp
                        ) {
                            AsyncImage(
                                model = logoReq,
                                contentDescription = item.title,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.Center,
                                colorFilter = logoColorFilter,
                                onSuccess = { state ->
                                    val sz = state.painter.intrinsicSize
                                    if (sz.width.isFinite() && sz.height.isFinite() && sz.width > 1f && sz.height > 1f) {
                                        val ar = sz.width / sz.height
                                        ConsoleLogoAspectCache.put(aspectCacheKey, ar)
                                        loadedAspect = ar
                                    }
                                },
                                modifier = Modifier
                                    .size(width = logoW.dp, height = logoH.dp)
                                    .testTag("console_carousel_top_logo")
                            )
                        }
                    }
                    isCustomCollectionFolder -> {
                        val lockupTint = when (logoVariant.resolveForTheme(theme.pack)) {
                            ConsoleLogoVariant.BLACK -> ConsoleBundledArtwork.STEALTH_GRAPHITE_LOGO_TINT
                            ConsoleLogoVariant.WHITE -> Color.White
                            ConsoleLogoVariant.COLORED,
                            ConsoleLogoVariant.AUTO -> item.accent
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("console_carousel_top_title_fallback")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CollectionsBookmark,
                                contentDescription = null,
                                tint = lockupTint,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = item.title.uppercase(),
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 26.sp,
                                letterSpacing = 1.6.sp,
                                color = lockupTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = item.title,
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (isHorizontal) 28.sp else 20.sp,
                            letterSpacing = (-0.2).sp,
                            color = theme.textStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = if (theme.isLight) 0.14f else 0.72f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 10f
                                )
                            ),
                            modifier = Modifier
                                .widthIn(max = if (isHorizontal) 420.dp else 276.dp)
                                .testTag("console_carousel_top_title_fallback")
                        )
                    }
                }
            } else {
                NormalizedGameClearLogo(
                    logoUrl = item.clearLogoUrl,
                    contentDescription = item.title,
                    preset = logoPreset,
                    alignment = Alignment.Center,
                    reserveSlotHeight = false,
                    maxWidthCapDp = maxLogoWidthCap,
                    maxHeightCapDp = maxLogoHeightCap,
                    imageTestTag = "game_carousel_top_logo",
                    fallback = {
                        Text(
                            text = item.title,
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (isHorizontal) 28.sp else 20.sp,
                            letterSpacing = (-0.3).sp,
                            color = theme.textStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            style = androidx.compose.ui.text.TextStyle(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = if (theme.isLight) 0.14f else 0.72f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 10f
                                )
                            ),
                            modifier = Modifier
                                .widthIn(max = if (isHorizontal) 420.dp else 276.dp)
                                .testTag("game_carousel_top_title_fallback")
                        )
                    }
                )
            }
        }
    }
}

@Immutable
private data class ReelStageGeometry(
    val widthPx: Float,
    val heightPx: Float,
    val heroWidthPx: Float,
    val heroHeightPx: Float,
    val heroPrimaryPx: Float,
    val viewportPrimaryPx: Float,
    val verticalTrackShiftPx: Float,
    val isHorizontal: Boolean,
    val count: Int,
    val infiniteLoop: Boolean,
    val reduceMotion: Boolean,
    val isConsoleDeck: Boolean = false
)

private class SlotFrameSampleCache {
    var lastOffsetBits: Int = 0
    var lastSpotBits: Int = 0
    var lastDualSpots: DualSpotlightPositions? = null
    var lastShadow: CardShadowSample? = null

    fun resolve(
        offset: Float,
        angleDeg: Float,
        geometry: ReelStageGeometry,
        bottomAlignOffsetPx: Float,
        spotIntensity: Float,
        dualSpots: DualSpotlightPositions,
        isLightTheme: Boolean
    ): CardShadowSample {
        val offBits = offset.toRawBits()
        val spBits = spotIntensity.toRawBits()
        val cached = lastShadow
        if (cached != null &&
            offBits == lastOffsetBits &&
            spBits == lastSpotBits &&
            dualSpots === lastDualSpots
        ) {
            return cached
        }
        val computed = computeCardShadow(
            offset = offset,
            angleDeg = angleDeg,
            geometry = geometry,
            bottomAlignOffsetPx = bottomAlignOffsetPx,
            spotIntensity = spotIntensity,
            dualSpots = dualSpots,
            isLightTheme = isLightTheme
        )
        lastOffsetBits = offBits
        lastSpotBits = spBits
        lastDualSpots = dualSpots
        lastShadow = computed
        return computed
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReelCarouselCardSlot(
    slotIndex: Int,
    visualCenterIndex: Int,
    item: ReelCardItem,
    geometry: ReelStageGeometry,
    defaultCornerShape: RoundedCornerShape,
    isLightTheme: Boolean,
    batterySaver: Boolean,
    isFastScrolling: Boolean,
    secondaryArtSettled: Boolean,
    positionProvider: () -> Float,
    spotlightIntensityProvider: () -> Float,
    spotlightClock: StageSpotlightClockCache,
    inspectionHolder: Box3DInspectionHolder?,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    PinpointTelemetry.recordRecomposition("ReelCarouselCardSlot")
    val density = LocalDensity.current
    val densityVal = density.density
    val currentPosition by rememberUpdatedState(positionProvider)
    val currentSpotlightIntensity by rememberUpdatedState(spotlightIntensityProvider)
    val spec = if (item.isPhysicalGameBox) item.boxSpec else null
    val isInspecting3d = inspectionHolder != null && spec != null && inspectionHolder.isInspecting
    var liveCoverAspect by remember(item.imageUrl) {
        mutableStateOf(GameCoverAspectCache.get(item.imageUrl))
    }

    val cardLayout = remember(spec, liveCoverAspect, geometry) {
        ReelCarouselMath.solvePhysicalCardSizeAndBottomAlignPx(
            spec = spec,
            heroWidthPx = geometry.heroWidthPx,
            heroHeightPx = geometry.heroHeightPx,
            viewportWidthPx = geometry.widthPx,
            viewportHeightPx = geometry.heightPx,
            isHorizontal = geometry.isHorizontal,
            coverAspectOverride = liveCoverAspect
        )
    }
    val cardWidthPx = cardLayout.widthPx
    val cardHeightPx = cardLayout.heightPx
    val bottomAlignOffsetPx = cardLayout.bottomAlignOffsetPx
    val cardWidthDp = remember(cardWidthPx, densityVal) { with(density) { cardWidthPx.toDp() } }
    val cardHeightDp = remember(cardHeightPx, densityVal) { with(density) { cardHeightPx.toDp() } }
    val cornerRadiusDp = spec?.cornerRadiusDp ?: ReelCarouselMath.CARD_CORNER_RADIUS_DP
    val cardCornerRadiusPx = remember(cornerRadiusDp, densityVal) { cornerRadiusDp * densityVal }
    val cardCornerShape = remember(spec, defaultCornerShape) {
        if (spec != null) RoundedCornerShape(spec.cornerRadiusDp.dp) else defaultCornerShape
    }
    val sinMaxTilt = remember { sin(Math.toRadians(ReelCarouselMath.MAX_TILT_DEG.toDouble())).toFloat() }
    val maxProjectedDepthPx = remember(spec, cardHeightPx, densityVal) {
        if (spec != null) {
            (cardHeightPx * spec.depthToHeightRatio * sinMaxTilt)
                .coerceIn(2.5f * densityVal, 28f * densityVal)
        } else {
            0f
        }
    }
    val maxProjectedDepthDp = remember(maxProjectedDepthPx, densityVal) {
        with(density) { maxProjectedDepthPx.toDp() }
    }
    val staticDist = remember(slotIndex, visualCenterIndex, geometry.count, geometry.infiniteLoop) {
        abs(
            CardSurfaceLightingMath.offsetForIndex(
                index = slotIndex,
                visualPosition = visualCenterIndex.toFloat(),
                count = geometry.count,
                infiniteLoop = geometry.infiniteLoop
            )
        )
    }
    val mountSpineOverlay = geometry.isHorizontal && spec != null &&
        (!item.spineArtUrl.isNullOrBlank() || maxProjectedDepthDp >= 7.dp)

    val baseBg = item.solidBackgroundColor ?: Color(0xFF0D1017)
    val edgeBaseColor = remember(spec) { spec?.let { Color(it.edgePlasticArgb) } ?: Color(0xFF141820) }
    val spineBaseColor = remember(spec) { spec?.let { Color(it.spineBackgroundArgb) } ?: Color(0xFF1F242D) }
    val spineAccentColor = remember(spec) { spec?.let { Color(it.spineAccentArgb) } ?: item.accent }
    val spineTextColor = remember(spec) { spec?.let { Color(it.spineTextArgb) } ?: Color.White }
    val spineGradientBrush = remember(spec) {
        Brush.horizontalGradient(
            0f to Color.White.copy(alpha = 0.16f),
            0.35f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.25f)
        )
    }
    val consoleSideWallBaseColor = remember(baseBg, isLightTheme) {
        lerp(baseBg, Color.Black, if (isLightTheme) 0.24f else 0.44f)
    }
    val consoleSideWallBrush = remember(consoleSideWallBaseColor, item.accent, geometry.isHorizontal, isLightTheme) {
        val highlight = lerp(consoleSideWallBaseColor, lerp(Color.White, item.accent, 0.35f), if (isLightTheme) 0.22f else 0.30f)
        val deep = lerp(consoleSideWallBaseColor, Color.Black, if (isLightTheme) 0.18f else 0.34f)
        val stops = arrayOf(
            0.00f to deep,
            0.22f to highlight,
            0.52f to consoleSideWallBaseColor,
            0.84f to deep,
            1.00f to lerp(deep, Color.Black, 0.20f)
        )
        if (geometry.isHorizontal) {
            Brush.verticalGradient(colorStops = stops)
        } else {
            Brush.horizontalGradient(colorStops = stops)
        }
    }
    val consoleFrontBevelStroke = remember(densityVal) {
        Stroke(width = (1.2f * densityVal).coerceAtLeast(1f))
    }
    val consoleFrontBevelColor = remember(item.accent, isLightTheme) {
        CardSurfaceLightingMath.computeStageLightTint(
            item.accent,
            CardSurfaceLightingMath.STAGE_ACCENT_MIX_SHEEN
        ).copy(alpha = if (isLightTheme) 0.30f else 0.52f)
    }

    val lightingRenderer = rememberCardSurfaceLightingRenderer(
        accent = item.accent,
        isLightTheme = isLightTheme
    )
    var artLoadedVersion by remember(item.id, item.imageUrl, item.bundledArtRes) { mutableIntStateOf(0) }
    // Allocate offscreen reflection FBOs strictly for the center ±2 cards (cuts FBO VRAM by >55%).
    val withinReflectionZone = geometry.isHorizontal && staticDist <= 2.25f
    val frontFaceLayer = if (withinReflectionZone) rememberGraphicsLayer() else null
    val reflectionFaceLayer = if (withinReflectionZone) rememberGraphicsLayer() else null
    val reflectionCacheState = remember {
        object {
            var key: String = ""
            var widthPx: Int = 0
            var heightPx: Int = 0
            var version: Int = -1
        }
    }
    val reflectionMaskBrush = remember {
        Brush.verticalGradient(
            0.00f to Color.Black.copy(alpha = ReelCarouselMath.REFLECTION_TOP_ALPHA),
            0.18f to Color.Black.copy(alpha = 0.52f),
            0.42f to Color.Black.copy(alpha = 0.28f),
            0.68f to Color.Black.copy(alpha = 0.10f),
            0.90f to Color.Black.copy(alpha = 0.015f),
            1.00f to Color.Transparent
        )
    }
    val slotShadowCache = remember { SlotFrameSampleCache() }

    val targetDecodeSize = remember(item.isConsole, geometry.heroWidthPx, geometry.heroHeightPx) {
        ReelCarouselMath.solveTargetDecodeSizePx(
            cardWidthPx = geometry.heroWidthPx,
            cardHeightPx = geometry.heroHeightPx,
            isConsole = item.isConsole
        )
    }

    // Integer visualCenterIndex-keyed zIndex avoids per-frame Compose layout passes while scrolling.
    val slotZIndex = remember(staticDist, isInspecting3d) {
        ReelCarouselMath.zIndexFor(staticDist) + if (isInspecting3d) 50f else 0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .zIndex(slotZIndex)
            .requiredSize(width = cardWidthDp, height = cardHeightDp)
            .graphicsLayer {
                // Separate translation/alpha from 3D rotation so software Canvas (GraphicsLayerOwnerLayer)
                // never multiplies translationX by cos(rotationY) and folds outer wings behind wing ±1.
                val offset = CardSurfaceLightingMath.offsetForIndex(
                    index = slotIndex,
                    visualPosition = currentPosition(),
                    count = geometry.count,
                    infiniteLoop = geometry.infiniteLoop
                )
                val alpha = ReelCarouselMath.alphaFor(offset, isConsoleDeck = geometry.isConsoleDeck)
                val tx = if (isInspecting3d) {
                    0f
                } else if (geometry.isHorizontal) {
                    ReelCarouselMath.translationPxFor(
                        offset,
                        geometry.heroPrimaryPx,
                        geometry.viewportPrimaryPx,
                        geometry.reduceMotion,
                        isConsoleDeck = geometry.isConsoleDeck
                    )
                } else {
                    0f
                }
                val baseTy = if (!geometry.isHorizontal) {
                    ReelCarouselMath.translationPxFor(
                        offset,
                        geometry.heroPrimaryPx,
                        geometry.viewportPrimaryPx,
                        geometry.reduceMotion,
                        isConsoleDeck = geometry.isConsoleDeck
                    )
                } else {
                    geometry.verticalTrackShiftPx + bottomAlignOffsetPx
                }
                val zoomProg = inspectionHolder?.zoomProgress ?: 0f
                val ty = if (isInspecting3d) {
                    baseTy * (1f - zoomProg.coerceIn(0f, 1f))
                } else {
                    baseTy
                }
                clip = false
                translationX = tx
                translationY = ty
                this.alpha = alpha
            }
            .graphicsLayer {
                val offset = CardSurfaceLightingMath.offsetForIndex(
                    index = slotIndex,
                    visualPosition = currentPosition(),
                    count = geometry.count,
                    infiniteLoop = geometry.infiniteLoop
                )
                val scale = if (isInspecting3d) 1f else ReelCarouselMath.scaleFor(offset, isConsoleDeck = geometry.isConsoleDeck)
                val angleDeg = ReelCarouselMath.tiltAngleDegrees(
                    offset = offset,
                    isHorizontal = geometry.isHorizontal,
                    reduceMotion = geometry.reduceMotion
                )
                clip = false
                scaleX = scale
                scaleY = scale
                if (isInspecting3d) {
                    rotationX = 0f
                    rotationY = 0f
                } else if (geometry.isHorizontal) {
                    rotationY = angleDeg
                    rotationX = 0f
                } else {
                    rotationX = angleDeg
                    rotationY = 0f
                }
                cameraDistance = ReelCarouselMath.solveCameraDistance(cardWidthPx, cardHeightPx, densityVal)
                transformOrigin = TransformOrigin.Center
            }
            .drawBehind {
                val offset = CardSurfaceLightingMath.offsetForIndex(
                    index = slotIndex,
                    visualPosition = currentPosition(),
                    count = geometry.count,
                    infiniteLoop = geometry.infiniteLoop
                )
                val angleDeg = ReelCarouselMath.tiltAngleDegrees(
                    offset = offset,
                    isHorizontal = geometry.isHorizontal,
                    reduceMotion = geometry.reduceMotion
                )
                val spotIntensity = currentSpotlightIntensity()
                val dualSpots = spotlightClock.current(geometry.reduceMotion, batterySaver)
                val shadowSample = slotShadowCache.resolve(
                    offset = offset,
                    angleDeg = angleDeg,
                    geometry = geometry,
                    bottomAlignOffsetPx = bottomAlignOffsetPx,
                    spotIntensity = spotIntensity,
                    dualSpots = dualSpots,
                    isLightTheme = isLightTheme
                )
                // Layer 1: corner-matched directional floor/drop cast shadow (stays alive & softens smoothly during 3D tilt/zoom).
                val inspectFade = if (isInspecting3d) {
                    val rotFrac = maxOf(
                        abs(PhysicalBox3DMath.wrap180(inspectionHolder.yawDeg)) / 60f,
                        abs(inspectionHolder.pitchDeg) / 40f,
                        inspectionHolder.zoomProgress
                    ).coerceIn(0f, 1f)
                    1f - rotFrac * 0.45f
                } else {
                    1f
                }
                lightingRenderer.drawDirectionalCastShadow(
                    scope = this,
                    shadow = if (inspectFade < 0.99f) {
                        shadowSample.copy(
                            contactShadowAlpha = shadowSample.contactShadowAlpha * inspectFade,
                            castPenumbraAlpha = shadowSample.castPenumbraAlpha * inspectFade
                        )
                    } else {
                        shadowSample
                    },
                    isHorizontal = geometry.isHorizontal,
                    cornerRadiusPx = cardCornerRadiusPx
                )
                if (isInspecting3d) return@drawBehind

                val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(
                    offset = offset,
                    spotlightIntensity = spotIntensity,
                    isLightTheme = isLightTheme,
                    isConsoleDeck = geometry.isConsoleDeck
                )

                // True seamless tangent-bridged ~14dp 3D extruded rounded block for Console / Folder cards (zero double box)
                if (item.isConsole && spec == null) {
                    val extrudePx = ConsoleHardware3DReliefMath.solveLocalPlaneExtrusionPx(angleDeg, densityVal)
                    if (extrudePx > 0.5f) {
                        val sinSign = if (angleDeg >= 0f) 1f else -1f
                        val localDx = if (geometry.isHorizontal) -sinSign * extrudePx else 0f
                        val localDy = if (geometry.isHorizontal) 0f else sinSign * extrudePx
                        val hullLeft = minOf(0f, localDx)
                        val hullTop = minOf(0f, localDy)
                        val hullWidth = size.width + abs(localDx)
                        val hullHeight = size.height + abs(localDy)
                        val hullCorner = CornerRadius(cardCornerRadiusPx, cardCornerRadiusPx)
                        drawRoundRect(
                            brush = consoleSideWallBrush,
                            topLeft = Offset(hullLeft, hullTop),
                            size = Size(hullWidth, hullHeight),
                            cornerRadius = hullCorner
                        )
                        val wallShadowAlpha = (shadeAlpha * 0.84f + shadowSample.spineShadowBoost * 0.80f)
                            .coerceIn(0f, 0.95f)
                        if (wallShadowAlpha > 0.005f) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = wallShadowAlpha),
                                topLeft = Offset(hullLeft, hullTop),
                                size = Size(hullWidth, hullHeight),
                                cornerRadius = hullCorner
                            )
                        }
                    }
                    return@drawBehind
                }

                if (spec == null || maxProjectedDepthPx <= 0.5f * densityVal) return@drawBehind
                val absAngle = abs(angleDeg)
                if (absAngle <= 2f) return@drawBehind
                val sinA = sin(Math.toRadians(absAngle.toDouble())).toFloat()
                val projectedDepthPx = (cardHeightPx * spec.depthToHeightRatio * sinA)
                    .coerceIn(2.5f * densityVal, 28f * densityVal)
                if (projectedDepthPx <= 0.5f * densityVal) return@drawBehind

                if (geometry.isHorizontal) {
                    if (offset > 0.05f) {
                        val leftX = size.width
                        drawRect(
                            color = edgeBaseColor,
                            topLeft = Offset(leftX, 0f),
                            size = Size(projectedDepthPx, size.height)
                        )
                        when (spec.material) {
                            BoxCaseMaterial.JEWEL_CASE,
                            BoxCaseMaterial.UMD_CASE -> {
                                val ribCount = (projectedDepthPx / 3f).toInt().coerceIn(2, 6)
                                val ribStep = projectedDepthPx / (ribCount + 1)
                                for (i in 1..ribCount) {
                                    val x = leftX + i * ribStep
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.24f),
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height),
                                        strokeWidth = 1f
                                    )
                                }
                            }
                            BoxCaseMaterial.CARDBOARD,
                            BoxCaseMaterial.LONGBOX_CARDBOARD -> {
                                drawLine(
                                    color = Color.Black.copy(alpha = 0.36f),
                                    start = Offset(leftX + projectedDepthPx * 0.55f, 0f),
                                    end = Offset(leftX + projectedDepthPx * 0.55f, size.height),
                                    strokeWidth = 1f
                                )
                                drawLine(
                                    color = Color.White.copy(alpha = 0.12f),
                                    start = Offset(leftX + projectedDepthPx * 0.62f, 0f),
                                    end = Offset(leftX + projectedDepthPx * 0.62f, size.height),
                                    strokeWidth = 1f
                                )
                            }
                            else -> {
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.42f),
                                    topLeft = Offset(leftX + projectedDepthPx * 0.44f, 0f),
                                    size = Size((projectedDepthPx * 0.14f).coerceAtLeast(1.5f), size.height)
                                )
                                if (projectedDepthPx >= 5f * densityVal) {
                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        topLeft = Offset(leftX + projectedDepthPx * 0.24f, size.height * 0.42f),
                                        size = Size(projectedDepthPx * 0.52f, size.height * 0.16f)
                                    )
                                }
                            }
                        }
                        if (shadeAlpha > 0.005f || shadowSample.spineShadowBoost > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(
                                    alpha = (shadeAlpha * 0.88f + shadowSample.spineShadowBoost).coerceIn(0f, 0.96f)
                                ),
                                topLeft = Offset(leftX, 0f),
                                size = Size(projectedDepthPx, size.height)
                            )
                        }
                    } else if (offset < -0.05f && !mountSpineOverlay) {
                        val leftX = -projectedDepthPx
                        drawRect(
                            color = spineBaseColor,
                            topLeft = Offset(leftX, 0f),
                            size = Size(projectedDepthPx, size.height)
                        )
                        drawRect(
                            color = Color.Black.copy(alpha = 0.45f),
                            topLeft = Offset(-1.5f * densityVal, 0f),
                            size = Size(1.5f * densityVal, size.height)
                        )
                        if (shadeAlpha > 0.005f || shadowSample.spineShadowBoost > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(
                                    alpha = (shadeAlpha * 0.90f + shadowSample.spineShadowBoost).coerceIn(0f, 0.96f)
                                ),
                                topLeft = Offset(leftX, 0f),
                                size = Size(projectedDepthPx, size.height)
                            )
                        }
                    }
                } else if (abs(offset) > 0.05f) {
                    val topY = if (offset < -0.05f) -projectedDepthPx else size.height
                    drawRect(
                        color = edgeBaseColor,
                        topLeft = Offset(0f, topY),
                        size = Size(size.width, projectedDepthPx)
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.18f),
                        start = Offset(0f, topY + projectedDepthPx * 0.35f),
                        end = Offset(size.width, topY + projectedDepthPx * 0.35f),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = Color.Black.copy(alpha = 0.40f),
                        start = Offset(0f, topY + projectedDepthPx * 0.65f),
                        end = Offset(size.width, topY + projectedDepthPx * 0.65f),
                        strokeWidth = 1f
                    )
                    if (shadeAlpha > 0.005f || shadowSample.spineShadowBoost > 0.005f) {
                        drawRect(
                            color = Color.Black.copy(
                                alpha = (shadeAlpha * 0.88f + shadowSample.spineShadowBoost).coerceIn(0f, 0.96f)
                            ),
                            topLeft = Offset(0f, topY),
                            size = Size(size.width, projectedDepthPx)
                        )
                    }
                }
            }
            .testTag("reel_card_${item.id}")
    ) {
        if (isInspecting3d) {
            val zoomedW = cardWidthPx * inspectionHolder.zoom
            val zoomedH = cardHeightPx * inspectionHolder.zoom
            val boxStageDp = with(density) { maxOf(geometry.widthPx, geometry.heightPx).toDp() }
            val pinholeCameraDistPx = maxOf(zoomedW, zoomedH) * 3.2f
            PhysicalBox3DCanvas(
                item = item,
                spec = spec,
                boxWidthPx = zoomedW,
                boxHeightPx = zoomedH,
                yawDeg = inspectionHolder.yawDeg,
                pitchDeg = inspectionHolder.pitchDeg,
                cameraDistPx = pinholeCameraDistPx,
                hintAlpha = inspectionHolder.hintAlpha,
                modifier = Modifier
                    .align(Alignment.Center)
                    .requiredSize(boxStageDp)
            )
        } else {
            // Fixed-size hinged spine wall for physical retail boxes on the horizontal left wing.
            if (mountSpineOverlay) {
                val spineCorner = remember(spec) {
                    RoundedCornerShape(topStart = spec.cornerRadiusDp.dp, bottomStart = spec.cornerRadiusDp.dp)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = -maxProjectedDepthDp)
                        .requiredSize(width = maxProjectedDepthDp, height = cardHeightDp)
                        .graphicsLayer {
                            val offset = CardSurfaceLightingMath.offsetForIndex(
                                index = slotIndex,
                                visualPosition = currentPosition(),
                                count = geometry.count,
                                infiniteLoop = geometry.infiniteLoop
                            )
                            val absAngle = abs(ReelCarouselMath.tiltAngleDegrees(offset, true, geometry.reduceMotion))
                            val projectedPx = if (absAngle > 2f) {
                                (cardHeightPx * spec.depthToHeightRatio * sin(Math.toRadians(absAngle.toDouble())).toFloat())
                                    .coerceIn(2.5f * densityVal, 28f * densityVal)
                            } else {
                                0f
                            }
                            if (offset < -0.05f && projectedPx > 0.5f * densityVal) {
                                alpha = 1f
                                scaleX = (projectedPx / maxProjectedDepthPx).coerceIn(0.01f, 1f)
                                transformOrigin = TransformOrigin(1f, 0.5f)
                            } else {
                                alpha = 0f
                            }
                        }
                        .clip(spineCorner)
                        .drawWithContent {
                            val offset = CardSurfaceLightingMath.offsetForIndex(
                                index = slotIndex,
                                visualPosition = currentPosition(),
                                count = geometry.count,
                                infiniteLoop = geometry.infiniteLoop
                            )
                            val angleDeg = ReelCarouselMath.tiltAngleDegrees(offset, true, geometry.reduceMotion)
                            val spotIntensity = currentSpotlightIntensity()
                            val dualSpots = spotlightClock.current(geometry.reduceMotion, batterySaver)
                            val shadowSample = slotShadowCache.resolve(
                                offset = offset,
                                angleDeg = angleDeg,
                                geometry = geometry,
                                bottomAlignOffsetPx = bottomAlignOffsetPx,
                                spotIntensity = spotIntensity,
                                dualSpots = dualSpots,
                                isLightTheme = isLightTheme
                            )
                            val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(offset, spotIntensity, isLightTheme = isLightTheme)
                            drawRect(color = spineBaseColor)
                            when (spec.material) {
                                BoxCaseMaterial.JEWEL_CASE -> {
                                    val lines = 5
                                    val step = size.height / (lines + 1)
                                    for (i in 1..lines) {
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.14f),
                                            start = Offset(0f, i * step),
                                            end = Offset(size.width, i * step),
                                            strokeWidth = 1f
                                        )
                                    }
                                }
                                BoxCaseMaterial.CARDBOARD,
                                BoxCaseMaterial.LONGBOX_CARDBOARD -> {
                                    drawRect(color = Color.Black.copy(alpha = 0.18f), size = Size(1.5f, size.height))
                                }
                                else -> {
                                    drawRect(brush = spineGradientBrush)
                                }
                            }
                            drawContent()
                            drawRect(
                                color = Color.Black.copy(alpha = 0.45f),
                                topLeft = Offset(size.width - 1.5f * densityVal, 0f),
                                size = Size(1.5f * densityVal, size.height)
                            )
                            if (shadeAlpha > 0.005f || shadowSample.spineShadowBoost > 0.005f) {
                                drawRect(
                                    color = Color.Black.copy(
                                        alpha = (shadeAlpha * 0.90f + shadowSample.spineShadowBoost).coerceIn(0f, 0.96f)
                                    )
                                )
                            }
                        }
                ) {
                    val context = LocalContext.current
                    // Defer side spine decodes ~120ms during rapid scrolling and enforce Scale.FIT
                    // so narrow spines never inflate to 128x2111 or 2769x512 bitmaps.
                    val allowSpineDecode = secondaryArtSettled || staticDist <= 1.0f
                    val spineRequest = remember(item.spineArtUrl, context, allowSpineDecode) {
                        if (!allowSpineDecode) return@remember null
                        item.spineArtUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(
                                    ReelCarouselMath.UNIFIED_SPINE_DECODE_MAX_PX,
                                    ReelCarouselMath.UNIFIED_SPINE_DECODE_MAX_PX
                                )
                                .scale(Scale.FIT)
                                .precision(Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(false)
                                .build()
                        }
                    }
                    if (spineRequest != null) {
                        AsyncImage(
                            model = spineRequest,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (maxProjectedDepthDp >= 7.dp) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 4.dp)
                                .size(width = (maxProjectedDepthDp - 2.dp).coerceAtLeast(4.dp), height = 10.dp)
                                .background(spineAccentColor.copy(alpha = 0.85f), RoundedCornerShape(1.5.dp))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxHeight(0.76f)
                                .graphicsLayer { rotationZ = -90f },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.title,
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (maxProjectedDepthDp >= 12.dp) 8.sp else 6.sp,
                                color = spineTextColor.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Unified clipped front face for both padded 4:3 console cards and physical game boxes
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        shape = cardCornerShape
                        clip = true
                    }
                    .drawWithCache {
                        val consoleTintBrush = if (item.isConsole) {
                            ConsoleSimpleCardFinish.buildTintBrush(
                                baseColor = baseBg,
                                width = size.width,
                                height = size.height,
                                isLightTheme = isLightTheme
                            )
                        } else null
                        val shadowCx = size.width * 0.50f
                        val shadowCy = size.height * 0.76f
                        val shadowR = size.width * 0.44f
                        val groundBrush = if (item.isConsole) {
                            Brush.radialGradient(
                                0f to Color.Black.copy(alpha = if (isLightTheme) 0.14f else 0.34f),
                                0.60f to Color.Black.copy(alpha = if (isLightTheme) 0.05f else 0.14f),
                                1f to Color.Transparent,
                                center = Offset(shadowCx, shadowCy),
                                radius = shadowR.coerceAtLeast(1f)
                            )
                        } else null
                        onDrawBehind {
                            if (consoleTintBrush != null) {
                                drawRect(brush = consoleTintBrush)
                                ConsoleSimpleCardFinish.drawGrainOverlay(this)
                            } else {
                                drawRect(color = baseBg)
                            }
                            if (groundBrush != null) {
                                withTransform({
                                    scale(scaleX = 1f, scaleY = 0.34f, pivot = Offset(shadowCx, shadowCy))
                                }) {
                                    drawCircle(
                                        brush = groundBrush,
                                        radius = shadowR,
                                        center = Offset(shadowCx, shadowCy)
                                    )
                                }
                            }
                        }
                    }
                    .drawWithContent {
                        val offset = CardSurfaceLightingMath.offsetForIndex(
                            index = slotIndex,
                            visualPosition = currentPosition(),
                            count = geometry.count,
                            infiniteLoop = geometry.infiniteLoop
                        )
                        val alphaVal = ReelCarouselMath.alphaFor(offset, isConsoleDeck = geometry.isConsoleDeck)
                        val angleDeg = ReelCarouselMath.tiltAngleDegrees(
                            offset = offset,
                            isHorizontal = geometry.isHorizontal,
                            reduceMotion = geometry.reduceMotion
                        )
                        val spotIntensity = currentSpotlightIntensity()
                        val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(
                            offset = offset,
                            spotlightIntensity = spotIntensity,
                            isLightTheme = isLightTheme,
                            isConsoleDeck = geometry.isConsoleDeck
                        )
                        val dualSpots = spotlightClock.current(geometry.reduceMotion, batterySaver)
                        val shadowSample = slotShadowCache.resolve(
                            offset = offset,
                            angleDeg = angleDeg,
                            geometry = geometry,
                            bottomAlignOffsetPx = bottomAlignOffsetPx,
                            spotIntensity = spotIntensity,
                            dualSpots = dualSpots,
                            isLightTheme = isLightTheme
                        )
                        val lightSample = CardSurfaceLightingMath.sampleFor(
                            offset = offset,
                            tiltAngleDeg = angleDeg,
                            isHorizontal = geometry.isHorizontal,
                            isLightTheme = isLightTheme,
                            reduceMotion = geometry.reduceMotion,
                            focusSpotlightIntensity = spotIntensity,
                            lightLeanX = shadowSample.shadowDirX,
                            lightLeanY = shadowSample.shadowDirY
                        )
                        val bevelAlpha = if (item.isConsole) {
                            (lightSample.rimEdgeAlpha * (1f - shadeAlpha * 0.90f)).coerceIn(0f, 0.50f)
                        } else {
                            0f
                        }
                        if (!isFastScrolling && frontFaceLayer != null && reflectionFaceLayer != null &&
                            abs(offset) < ReelCarouselMath.REFLECTION_MAX_OFFSET && alphaVal >= 0.05f
                        ) {
                            val layerSize = IntSize(
                                width = size.width.roundToInt().coerceAtLeast(1),
                                height = size.height.roundToInt().coerceAtLeast(1)
                            )
                            val cacheKey = "${item.id}|${item.imageUrl.orEmpty()}|${item.bundledArtRes ?: 0}|$isLightTheme"
                            val isDirty = reflectionCacheState.key != cacheKey ||
                                reflectionCacheState.widthPx != layerSize.width ||
                                reflectionCacheState.heightPx != layerSize.height ||
                                reflectionCacheState.version != artLoadedVersion
                            if (isDirty) {
                                frontFaceLayer.record(layerSize) {
                                    this@drawWithContent.drawContent()
                                }
                                val reflSize = IntSize(
                                    width = layerSize.width,
                                    height = (layerSize.height * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION)
                                        .roundToInt()
                                        .coerceAtLeast(1)
                                )
                                reflectionFaceLayer.compositingStrategy =
                                    androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                                reflectionFaceLayer.record(reflSize) {
                                    withTransform({
                                        translate(top = cardHeightPx)
                                        scale(scaleX = 1f, scaleY = -1f, pivot = Offset.Zero)
                                    }) {
                                        drawLayer(frontFaceLayer)
                                    }
                                    drawRect(brush = reflectionMaskBrush, blendMode = BlendMode.DstIn)
                                }
                                reflectionCacheState.key = cacheKey
                                reflectionCacheState.widthPx = layerSize.width
                                reflectionCacheState.heightPx = layerSize.height
                                reflectionCacheState.version = artLoadedVersion
                            }
                        }
                        drawContent()
                        lightingRenderer.drawSurfaceLighting(
                            scope = this,
                            sample = lightSample,
                            shadeAlpha = shadeAlpha,
                            isHorizontal = geometry.isHorizontal,
                            shadow = shadowSample
                        )
                        if (bevelAlpha > 0.01f) {
                            drawRoundRect(
                                color = consoleFrontBevelColor,
                                alpha = bevelAlpha,
                                cornerRadius = CornerRadius(cardCornerRadiusPx, cardCornerRadiusPx),
                                style = consoleFrontBevelStroke
                            )
                        }
                    }
                    .combinedClickable(
                        onClick = {
                            val offset = CardSurfaceLightingMath.offsetForIndex(
                                index = slotIndex,
                                visualPosition = currentPosition(),
                                count = geometry.count,
                                infiniteLoop = geometry.infiniteLoop
                            )
                            if (abs(offset) < 0.35f) {
                                onClick()
                            } else {
                                onFocus()
                            }
                        },
                        onLongClick = onLongClick
                    )
                    .semantics {
                        contentDescription = item.title
                        role = Role.Button
                    }
            ) {
                ReelCardArtwork(
                    item = item,
                    targetDecodeWidthPx = targetDecodeSize.first,
                    targetDecodeHeightPx = targetDecodeSize.second,
                    isHorizontal = geometry.isHorizontal,
                    isLightTheme = isLightTheme,
                    reduceMotion = geometry.reduceMotion,
                    offsetProvider = {
                        CardSurfaceLightingMath.offsetForIndex(
                            index = slotIndex,
                            visualPosition = currentPosition(),
                            count = geometry.count,
                            infiniteLoop = geometry.infiniteLoop
                        )
                    },
                    spotlightIntensityProvider = { currentSpotlightIntensity() },
                    onPrimaryArtLoaded = { artLoadedVersion++ },
                    onCoverAspectResolved = { ar ->
                        if (liveCoverAspect == null || abs((liveCoverAspect ?: 0f) - ar) > 0.02f) {
                            liveCoverAspect = ar
                        }
                    }
                )
            }
        }

        // Single GPU blit of the pre-masked mirrored studio reflection (stays alive & fades smoothly during 3D tilt/zoom)
        if (reflectionFaceLayer != null) {
            val cardReflHeightDp = remember(cardHeightPx, densityVal) {
                with(density) { (cardHeightPx * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION).toDp() }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = cardHeightDp + ReelCarouselMath.REFLECTION_GAP_DP.dp)
                    .requiredSize(width = cardWidthDp, height = cardReflHeightDp)
                    .graphicsLayer {
                        clip = true
                        compositingStrategy = CompositingStrategy.Auto
                        val off = CardSurfaceLightingMath.offsetForIndex(
                            index = slotIndex,
                            visualPosition = currentPosition(),
                            count = geometry.count,
                            infiniteLoop = geometry.infiniteLoop
                        )
                        val alphaVal = ReelCarouselMath.alphaFor(off, isConsoleDeck = geometry.isConsoleDeck)
                        if (abs(off) >= ReelCarouselMath.REFLECTION_MAX_OFFSET ||
                            alphaVal < 0.05f ||
                            reflectionCacheState.key.isEmpty()
                        ) {
                            alpha = 0f
                            return@graphicsLayer
                        }
                        val inspectFade = if (isInspecting3d) {
                            val rotFrac = maxOf(
                                abs(PhysicalBox3DMath.wrap180(inspectionHolder.yawDeg)) / 50f,
                                abs(inspectionHolder.pitchDeg) / 35f,
                                inspectionHolder.zoomProgress
                            ).coerceIn(0f, 1f)
                            1f - rotFrac
                        } else {
                            1f
                        }
                        alpha = ReelCarouselMath.reflectionIntensityFor(
                            offset = off,
                            spotlightIntensity = currentSpotlightIntensity(),
                            isLightTheme = isLightTheme
                        ) * inspectFade
                    }
                    .drawBehind {
                        val off = CardSurfaceLightingMath.offsetForIndex(
                            index = slotIndex,
                            visualPosition = currentPosition(),
                            count = geometry.count,
                            infiniteLoop = geometry.infiniteLoop
                        )
                        if (abs(off) >= ReelCarouselMath.REFLECTION_MAX_OFFSET ||
                            reflectionCacheState.version < 0 ||
                            reflectionCacheState.key.isEmpty() ||
                            ReelCarouselMath.alphaFor(off, isConsoleDeck = geometry.isConsoleDeck) < 0.05f
                        ) {
                            return@drawBehind
                        }
                        if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                            drawLayer(reflectionFaceLayer)
                        } else {
                            val reflColor = item.solidBackgroundColor ?: item.accent
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    0.00f to reflColor.copy(alpha = 0.68f),
                                    0.55f to reflColor.copy(alpha = 0.24f),
                                    1.00f to Color.Transparent
                                ),
                                cornerRadius = CornerRadius(cardCornerRadiusPx, cardCornerRadiusPx)
                            )
                        }
                    }
            )
        }
    }
}

private fun computeCardShadow(
    offset: Float,
    angleDeg: Float,
    geometry: ReelStageGeometry,
    bottomAlignOffsetPx: Float,
    spotIntensity: Float,
    dualSpots: DualSpotlightPositions,
    isLightTheme: Boolean
): CardShadowSample {
    val tx = if (geometry.isHorizontal) {
        ReelCarouselMath.translationPxFor(
            offset,
            geometry.heroPrimaryPx,
            geometry.viewportPrimaryPx,
            geometry.reduceMotion,
            isConsoleDeck = geometry.isConsoleDeck
        )
    } else {
        0f
    }
    val ty = if (!geometry.isHorizontal) {
        ReelCarouselMath.translationPxFor(
            offset,
            geometry.heroPrimaryPx,
            geometry.viewportPrimaryPx,
            geometry.reduceMotion,
            isConsoleDeck = geometry.isConsoleDeck
        )
    } else {
        geometry.verticalTrackShiftPx + bottomAlignOffsetPx
    }
    val cardNormX = (0.5f + tx / geometry.widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val cardNormY = (0.5f + ty / geometry.heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    return CardSurfaceLightingMath.computeShadowSample(
        offset = offset,
        tiltAngleDeg = angleDeg,
        isHorizontal = geometry.isHorizontal,
        focusSpotlightIntensity = spotIntensity,
        cardNormX = cardNormX,
        cardNormY = cardNormY,
        dualSpotlights = dualSpots,
        isLightTheme = isLightTheme
    )
}

@Composable
private fun ReelCardArtwork(
    item: ReelCardItem,
    targetDecodeWidthPx: Int,
    targetDecodeHeightPx: Int,
    isHorizontal: Boolean = true,
    isLightTheme: Boolean = false,
    reduceMotion: Boolean = false,
    offsetProvider: () -> Float = { 0f },
    spotlightIntensityProvider: () -> Float = { 1f },
    onPrimaryArtLoaded: () -> Unit = {},
    onCoverAspectResolved: (Float) -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val currentOffset by rememberUpdatedState(offsetProvider)
    val currentSpotlight by rememberUpdatedState(spotlightIntensityProvider)
    val currentOnPrimaryArtLoaded by rememberUpdatedState(onPrimaryArtLoaded)
    val currentOnCoverAspectResolved by rememberUpdatedState(onCoverAspectResolved)
    var loadedAspect by remember(item.imageUrl) { mutableStateOf(GameCoverAspectCache.get(item.imageUrl)) }
    val artScale = when {
        item.isConsole || item.fitArtwork -> ContentScale.Fit
        item.isPhysicalGameBox && item.boxSpec != null -> ContentScale.Fit
        else -> ContentScale.Crop
    }
    val hasPlasticLip = item.isPhysicalGameBox && item.boxSpec != null &&
        ConsolePhysicalCatalog.hasOuterPlasticCaseLip(item.boxSpec.material)
    val plasticShellColor = remember(item.consoleId, item.boxSpec) {
        item.boxSpec?.let { Color(ConsolePhysicalCatalog.authenticCasePlasticArgb(item.consoleId ?: it.consoleId, it.material)) }
            ?: Color(0xFF1A1E28)
    }
    val baseArtModifier = when {
        item.isConsole -> Modifier
            .fillMaxWidth(0.84f)
            .fillMaxHeight(0.80f)
        hasPlasticLip -> Modifier
            .fillMaxSize()
            .background(plasticShellColor)
            .padding(start = 0.dp, end = 2.6.dp, top = 2.6.dp, bottom = 2.6.dp)
        else -> Modifier.fillMaxSize()
    }
    val useGpuRelief = ConsoleHardware3DReliefMath.shouldUseGpuHardwareRelief(Build.VERSION.SDK_INT)
    val urlRequest = remember(item.imageUrl, context, targetDecodeWidthPx, targetDecodeHeightPx, item.isConsole, useGpuRelief) {
        item.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(targetDecodeWidthPx, targetDecodeHeightPx)
                .scale(Scale.FIT)
                .precision(Precision.INEXACT)
                .allowRgb565(!item.isConsole)
                .allowHardware(!item.isConsole || useGpuRelief)
                .apply {
                    if (item.isConsole && !useGpuRelief) {
                        transformations(ConsoleHardware3DReliefTransformation)
                    }
                }
                .crossfade(false)
                .build()
        }
    }
    val resRequest = remember(item.bundledArtRes, context, targetDecodeWidthPx, targetDecodeHeightPx, item.isConsole, useGpuRelief) {
        item.bundledArtRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(targetDecodeWidthPx, targetDecodeHeightPx)
                .scale(Scale.FIT)
                .precision(Precision.INEXACT)
                .allowRgb565(!item.isConsole)
                .allowHardware(!item.isConsole || useGpuRelief)
                .apply {
                    if (item.isConsole && !useGpuRelief) {
                        transformations(ConsoleHardware3DReliefTransformation)
                    }
                }
                .crossfade(false)
                .build()
        }
    }

    val depthRimBaseColor = remember(item.solidBackgroundColor, isLightTheme) {
        val base = item.solidBackgroundColor ?: Color(0xFF0D1017)
        lerp(base, Color.Black, if (isLightTheme) 0.30f else 0.56f)
    }
    val shadowTint = remember { ColorFilter.tint(Color.Black, BlendMode.SrcIn) }
    val depthRimTint = remember(depthRimBaseColor) {
        ColorFilter.tint(depthRimBaseColor, BlendMode.SrcIn)
    }
    val specularRimColor = remember(item.accent) {
        CardSurfaceLightingMath.computeStageLightTint(
            item.accent,
            CardSurfaceLightingMath.STAGE_ACCENT_MIX_SHEEN
        )
    }
    val specularRimTint = remember(specularRimColor) {
        ColorFilter.tint(specularRimColor, BlendMode.SrcIn)
    }
    val gpuReliefCache = remember(useGpuRelief) {
        if (useGpuRelief && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            HardwareReliefGpuEffectCache()
        } else {
            null
        }
    }

    fun reliefSample(): HardwareReliefSample {
        val off = currentOffset()
        val tilt = ReelCarouselMath.tiltAngleDegrees(off, isHorizontal, reduceMotion)
        return ConsoleHardware3DReliefMath.sampleForCarousel(
            offset = off,
            tiltDeg = tilt,
            spotlightIntensity = currentSpotlight(),
            isHorizontal = isHorizontal,
            isLightTheme = isLightTheme,
            reduceMotion = reduceMotion
        )
    }

    @Composable
    fun ConsoleReliefLayers(
        drawLayerContent: @Composable (layerModifier: Modifier, tintOverride: ColorFilter?, isPrimary: Boolean) -> Unit
    ) {
        if (!item.isConsole) {
            drawLayerContent(baseArtModifier, null, true)
            return
        }
        if (useGpuRelief && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && gpuReliefCache != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        renderEffect = gpuReliefCache.resolve(
                            sample = reliefSample(),
                            depthTint = depthRimBaseColor,
                            specTint = specularRimColor,
                            density = density
                        )
                    }
            ) {
                drawLayerContent(
                    baseArtModifier.graphicsLayer {
                        val s = reliefSample()
                        translationX = s.parallaxXDp * density
                        translationY = s.parallaxYDp * density
                        scaleX = s.foregroundScale
                        scaleY = s.foregroundScale
                    },
                    null,
                    true
                )
            }
            return
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Light-steered grounded drop shadow
            drawLayerContent(
                baseArtModifier.graphicsLayer {
                    val s = reliefSample()
                    alpha = s.shadowAlpha
                    translationX = s.shadowOffsetXDp * density
                    translationY = s.shadowOffsetYDp * density
                    scaleX = s.foregroundScale * 1.02f
                    scaleY = s.foregroundScale * 0.96f
                },
                shadowTint,
                false
            )
            // 2. 3D underside depth occlusion rim
            drawLayerContent(
                baseArtModifier.graphicsLayer {
                    val s = reliefSample()
                    alpha = s.depthRimAlpha
                    translationX = s.depthRimOffsetXDp * density
                    translationY = s.depthRimOffsetYDp * density
                    scaleX = s.foregroundScale
                    scaleY = s.foregroundScale
                },
                depthRimTint,
                false
            )
            // 3. Spotlight-reactive top/inner specular catchlight rim (0f on shadowed outer wings)
            drawLayerContent(
                baseArtModifier.graphicsLayer {
                    val s = reliefSample()
                    alpha = s.specularRimAlpha
                    translationX = s.specularRimOffsetXDp * density
                    translationY = s.specularRimOffsetYDp * density
                    scaleX = s.foregroundScale
                    scaleY = s.foregroundScale
                },
                specularRimTint,
                false
            )
            // 4. Foreground 3D-textured hardware with live tilt parallax & focus lift
            drawLayerContent(
                baseArtModifier.graphicsLayer {
                    val s = reliefSample()
                    translationX = s.parallaxXDp * density
                    translationY = s.parallaxYDp * density
                    scaleX = s.foregroundScale
                    scaleY = s.foregroundScale
                },
                null,
                true
            )
        }
    }

    when {
        urlRequest != null && item.isConsole && !useGpuRelief -> ConsoleReliefPainterBox(
            request = urlRequest,
            contentDescription = item.title,
            contentScale = artScale,
            shadowTint = shadowTint,
            depthRimTint = depthRimTint,
            specularRimTint = specularRimTint,
            density = density,
            reliefSample = ::reliefSample,
            modifier = baseArtModifier,
            onSuccessAspect = { loadedAspect = it },
            onPrimaryArtLoaded = currentOnPrimaryArtLoaded
        )
        urlRequest != null -> ConsoleReliefLayers { layerMod, filter, isPrimary ->
            AsyncImage(
                model = urlRequest,
                contentDescription = if (isPrimary) item.title else null,
                contentScale = artScale,
                colorFilter = filter,
                onSuccess = if (isPrimary) {
                    { state ->
                        val sz = state.painter.intrinsicSize
                        if (sz.width > 0f && sz.height > 0f) {
                            val ar = sz.width / sz.height
                            loadedAspect = ar
                            if (!item.isConsole) {
                                GameCoverAspectCache.put(item.imageUrl, ar)
                                currentOnCoverAspectResolved(ar)
                            }
                        }
                        currentOnPrimaryArtLoaded()
                    }
                } else {
                    null
                },
                modifier = layerMod
            )
        }
        resRequest != null && item.isConsole && !useGpuRelief -> ConsoleReliefPainterBox(
            request = resRequest,
            contentDescription = item.title,
            contentScale = artScale,
            shadowTint = shadowTint,
            depthRimTint = depthRimTint,
            specularRimTint = specularRimTint,
            density = density,
            reliefSample = ::reliefSample,
            modifier = baseArtModifier,
            onPrimaryArtLoaded = currentOnPrimaryArtLoaded
        )
        resRequest != null -> ConsoleReliefLayers { layerMod, filter, isPrimary ->
            AsyncImage(
                model = resRequest,
                contentDescription = if (isPrimary) item.title else null,
                contentScale = artScale,
                colorFilter = filter,
                onSuccess = if (isPrimary) {
                    { currentOnPrimaryArtLoaded() }
                } else {
                    null
                },
                modifier = layerMod
            )
        }
        item.isConsole && item.consoleId != null -> ConsoleReliefLayers { layerMod, filter, _ ->
            val isShadow = filter === shadowTint
            val isDepth = filter === depthRimTint
            val isSpec = filter === specularRimTint
            Box(
                modifier = layerMod,
                contentAlignment = Alignment.Center
            ) {
                ConsoleHardwareEmblem(
                    consoleId = item.consoleId,
                    primaryAccent = when {
                        isShadow -> Color.Black
                        isDepth -> lerp(item.solidBackgroundColor ?: Color(0xFF0D1017), Color.Black, 0.56f)
                        isSpec -> lerp(Color.White, item.accent, 0.25f)
                        else -> Color.White.copy(alpha = 0.92f)
                    },
                    secondaryAccent = when {
                        isShadow -> Color.Black
                        isDepth -> lerp(item.solidBackgroundColor ?: Color(0xFF0D1017), Color.Black, 0.45f)
                        isSpec -> lerp(Color.White, item.accent, 0.25f)
                        else -> item.accent
                    },
                    strokeAlpha = when {
                        isShadow -> 0.55f
                        isDepth -> 0.50f
                        isSpec -> 0.45f
                        else -> 0.90f
                    },
                    modifier = Modifier.fillMaxSize(0.72f)
                )
            }
        }
        item.silhouette != null -> ConsoleReliefLayers { layerMod, filter, _ ->
            val isShadow = filter === shadowTint
            val isDepth = filter === depthRimTint
            val isSpec = filter === specularRimTint
            Box(
                modifier = layerMod,
                contentAlignment = Alignment.Center
            ) {
                ConsoleSilhouetteEmblem(
                    silhouette = item.silhouette,
                    primaryAccent = when {
                        isShadow -> Color.Black
                        isDepth -> lerp(item.solidBackgroundColor ?: Color(0xFF0D1017), Color.Black, 0.56f)
                        isSpec -> lerp(Color.White, item.accent, 0.25f)
                        else -> Color.White.copy(alpha = 0.92f)
                    },
                    secondaryAccent = when {
                        isShadow -> Color.Black
                        isDepth -> lerp(item.solidBackgroundColor ?: Color(0xFF0D1017), Color.Black, 0.45f)
                        isSpec -> lerp(Color.White, item.accent, 0.25f)
                        else -> item.accent
                    },
                    strokeAlpha = when {
                        isShadow -> 0.55f
                        isDepth -> 0.50f
                        isSpec -> 0.45f
                        else -> 0.90f
                    },
                    modifier = Modifier.fillMaxSize(0.68f)
                )
            }
        }
        else -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (item.fallbackLabel.isNotBlank()) {
                Text(
                    text = item.fallbackLabel,
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Gamepad,
                    contentDescription = item.title,
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

@Composable
private fun ConsoleReliefPainterBox(
    request: ImageRequest,
    contentDescription: String,
    contentScale: ContentScale,
    shadowTint: ColorFilter,
    depthRimTint: ColorFilter,
    specularRimTint: ColorFilter,
    density: Float,
    reliefSample: () -> HardwareReliefSample,
    modifier: Modifier = Modifier,
    onSuccessAspect: ((Float) -> Unit)? = null,
    onPrimaryArtLoaded: (() -> Unit)? = null
) {
    val painter = rememberAsyncImagePainter(
        model = request,
        contentScale = contentScale,
        onSuccess = { state ->
            val sz = state.painter.intrinsicSize
            if (onSuccessAspect != null && sz.isSpecified && sz.width > 0f && sz.height > 0f) {
                onSuccessAspect(sz.width / sz.height)
            }
            onPrimaryArtLoaded?.invoke()
        }
    )
    Box(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .drawBehind {
                if (painter.state !is AsyncImagePainter.State.Success) return@drawBehind
                val srcSize = painter.intrinsicSize
                if (!srcSize.isSpecified || srcSize.width <= 0f || srcSize.height <= 0f) return@drawBehind
                val sf = contentScale.computeScaleFactor(srcSize, size)
                val drawW = srcSize.width * sf.scaleX
                val drawH = srcSize.height * sf.scaleY
                val drawSize = Size(drawW, drawH)
                val left = (size.width - drawW) * 0.5f
                val top = (size.height - drawH) * 0.5f
                val pivot = Offset(size.width * 0.5f, size.height * 0.5f)
                val s = reliefSample()

                fun drawPass(
                    txDp: Float,
                    tyDp: Float,
                    sx: Float,
                    sy: Float,
                    passAlpha: Float,
                    filter: ColorFilter?
                ) {
                    if (passAlpha <= 0.004f) return
                    withTransform({
                        translate(left = txDp * density, top = tyDp * density)
                        scale(scaleX = sx, scaleY = sy, pivot = pivot)
                        translate(left = left, top = top)
                    }) {
                        with(painter) {
                            draw(size = drawSize, alpha = passAlpha, colorFilter = filter)
                        }
                    }
                }

                // 1. Light-steered grounded drop shadow
                drawPass(
                    s.shadowOffsetXDp,
                    s.shadowOffsetYDp,
                    s.foregroundScale * 1.02f,
                    s.foregroundScale * 0.96f,
                    s.shadowAlpha,
                    shadowTint
                )
                // 2. 3D underside depth occlusion rim
                drawPass(
                    s.depthRimOffsetXDp,
                    s.depthRimOffsetYDp,
                    s.foregroundScale,
                    s.foregroundScale,
                    s.depthRimAlpha,
                    depthRimTint
                )
                // 3. Spotlight-reactive top/inner specular catchlight rim
                if (s.specularRimAlpha > 0.01f) {
                    drawPass(
                        s.specularRimOffsetXDp,
                        s.specularRimOffsetYDp,
                        s.foregroundScale,
                        s.foregroundScale,
                        s.specularRimAlpha,
                        specularRimTint
                    )
                }
                // 4. Foreground 3D-textured hardware with live tilt parallax & focus lift
                drawPass(
                    s.parallaxXDp,
                    s.parallaxYDp,
                    s.foregroundScale,
                    s.foregroundScale,
                    1f,
                    null
                )
            }
    )
}


