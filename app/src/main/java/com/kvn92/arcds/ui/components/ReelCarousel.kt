package com.kvn92.arcds.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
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
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.arcds.data.model.BoxCaseMaterial
import com.kvn92.arcds.data.model.ConsoleHardwareSilhouette
import com.kvn92.arcds.data.model.ConsolePhysicalCatalog
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.PhysicalBoxSpec
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LocalBatterySaver
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.core.input.TriggerZoomVector
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin edge-to-edge 3D Cover Flow geometry:
 * - **Console Carousel (`isConsoleDeck = true`):** 11 visible cards (**5 cards per side** `-5..+5`,
 *   plus 2 off-screen buffer cards per side `±6..±7`), zoomed-out framing (`50%` horizontal height),
 *   smoother `~1.45×` focus-to-flank scale contrast, and 5-wing zero-grey distance falloff.
 * - **Games Carousel (`isConsoleDeck = false`):** 9 visible cards (**4 cards per side** `-4..+4`,
 *   plus 2 off-screen buffer cards per side `±5..±6`), bold `~1.92×` scale contrast, slightly lifted
 *   stage, and dropped unified top Clear Logo.
 * Free of Android/Compose imports for JVM unit testing.
 */
object ReelCarouselMath {
    const val FLANKS_PER_SIDE = 4
    const val MAX_RENDER_OFFSET = 6
    const val VISIBLE_CUTOFF = 6.45f

    const val CONSOLE_FLANKS_PER_SIDE = 5
    const val CONSOLE_MAX_RENDER_OFFSET = 7
    const val CONSOLE_VISIBLE_CUTOFF = 7.45f

    const val CONSOLE_CARD_ASPECT = 0.90f
    const val GAME_CARD_ASPECT = 4f / 5f
    const val CARD_CORNER_RADIUS_DP = 18f
    const val CONSOLE_SLAB_DEPTH_RATIO = 0.25f

    const val CONSOLE_POPOUT_WIDTH_FACTOR_HORIZONTAL = 1.44f
    const val CONSOLE_POPOUT_HEIGHT_FACTOR_HORIZONTAL = 0.94f
    const val CONSOLE_POPOUT_WIDTH_FACTOR_VERTICAL = 1.24f
    const val CONSOLE_POPOUT_HEIGHT_FACTOR_VERTICAL = 0.90f
    const val FOLDER_POPOUT_WIDTH_FACTOR = 1.06f
    const val FOLDER_POPOUT_HEIGHT_FACTOR = 0.80f
    const val CONSOLE_BLEED_MARGIN_RATIO = 0.08f

    const val CONSOLE_HERO_HEIGHT_FRAC_HORIZONTAL = 0.50f
    const val CONSOLE_HERO_MAX_WIDTH_FRAC_HORIZONTAL = 0.34f
    const val CONSOLE_HERO_MAX_WIDTH_FRAC_VERTICAL = 0.62f
    const val CONSOLE_HERO_HEIGHT_FRAC_VERTICAL = 0.38f

    const val GAMES_HORIZONTAL_TRACK_SHIFT_FRAC = 0.055f
    const val CONSOLE_HORIZONTAL_TRACK_SHIFT_FRAC = 0.06f
    const val GAMES_TOP_LOGO_PADDING_HORIZONTAL_DP = 24f
    const val GAMES_TOP_LOGO_PADDING_VERTICAL_DP = 16f

    fun flanksPerSide(isConsoleDeck: Boolean = false): Int =
        if (isConsoleDeck) CONSOLE_FLANKS_PER_SIDE else FLANKS_PER_SIDE

    fun maxRenderOffset(isConsoleDeck: Boolean = false): Int =
        if (isConsoleDeck) CONSOLE_MAX_RENDER_OFFSET else MAX_RENDER_OFFSET

    fun visibleCutoff(isConsoleDeck: Boolean = false): Float =
        if (isConsoleDeck) CONSOLE_VISIBLE_CUTOFF else VISIBLE_CUTOFF

    fun verticalTrackShiftFraction(isHorizontal: Boolean, showTopGameLogo: Boolean): Float =
        if (!isHorizontal) 0f else if (showTopGameLogo) GAMES_HORIZONTAL_TRACK_SHIFT_FRAC else CONSOLE_HORIZONTAL_TRACK_SHIFT_FRAC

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

    const val MAX_TILT_DEG = 32f
    const val COVER_FLOW_SPRING_DAMPING = 0.62f
    const val COVER_FLOW_SPRING_STIFFNESS = 195f
    const val SPOTLIGHT_FADE_OUT_MS = 135
    const val SPOTLIGHT_FADE_IN_MS = 850

    const val PERSPECTIVE_MULTIPLIER = 2.0f
    const val Z_STEP_FIRST_RATIO = 1.85f
    const val Z_STEP_TAIL_RATIO = 0.48f
    const val CONSOLE_Z_STEP_FIRST_RATIO = 0.90f
    const val CONSOLE_Z_STEP_TAIL_RATIO = 0.36f

    const val DESATURATION_MAX = 0.0f
    const val SHADE_AT_ONE = 0.30f
    const val SHADE_AT_TWO = 0.58f
    const val CONSOLE_SHADE_AT_ONE = 0.26f
    const val CONSOLE_SHADE_AT_TWO = 0.48f
    const val SHADE_MAX = 0.88f
    const val SCROLL_STAGE_DIM_CENTER = 0.52f
    const val SCROLL_STAGE_DIM_WING_BOOST = 0.16f
    const val REFLECTION_HEIGHT_FRACTION = 0.24f
    const val REFLECTION_GAP_DP = 2f
    const val REFLECTION_TOP_ALPHA = 0.42f

    const val COMPOSE_CAMERA_DISTANCE_FACTOR = 16f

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
     * - Games (`isConsoleDeck = false`): `~1.92×` contrast (`1.0` -> `~0.52` at wing 1 -> `~0.38` at wing 4).
     * - Consoles (`isConsoleDeck = true`): smoother `~1.45×` contrast (`1.0` -> `~0.69` at wing 1 -> `~0.46` at wing 5).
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
     * Inward amphitheater wing tilt reaching `±32°` at `|offset| >= 1`, angled toward the center card:
     * - Horizontal (`rotationY`): left cards (`offset < 0`) tilt `+`, right cards (`offset > 0`) tilt `-`.
     * - Vertical (`rotationX`): top cards (`offset < 0`) tilt `-`, bottom cards (`offset > 0`) tilt `+`.
     */
    fun tiltAngleDegrees(
        offset: Float,
        isHorizontal: Boolean,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion) return 0f
        val clamped = offset.coerceIn(-1f, 1f)
        if (abs(clamped) < 0.0001f) return 0f
        return if (isHorizontal) {
            -clamped * MAX_TILT_DEG
        } else {
            clamped * MAX_TILT_DEG
        }
    }

    /**
     * Real-life distance spotlight falloff (zero grey wash, `0.00` in Light mode):
     * - Games: `0.00` -> `0.30` (1) -> `0.58` (2) -> `0.88` (4).
     * - Consoles: `0.00` -> `0.26` (1) -> `0.48` (2) -> `0.88` (5).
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
        val tailSpan = if (isConsoleDeck) 3f else 2f
        return when {
            ad <= 1f -> lerpSmooth(0f, atOne, ad)
            ad <= 2f -> atOne + (atTwo - atOne) * (ad - 1f)
            else -> (atTwo + ((SHADE_MAX - atTwo) / tailSpan) * (ad - 2f)).coerceAtMost(SHADE_MAX)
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
     * Zero desaturation across all wings so shadowed cards keep rich true colors instead of muddy grey.
     */
    fun desaturationFor(offset: Float, isLightTheme: Boolean = false): Float = 0f

    /**
     * Solid opaque cards across all visible and bezel-bleeding slots, feathering to `0f`
     * strictly off-screen before [visibleCutoff].
     */
    fun alphaFor(offset: Float, isConsoleDeck: Boolean = false): Float {
        val ad = abs(offset)
        val solidEnd = if (isConsoleDeck) 6.2f else 5.2f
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
     * - Consoles (`isConsoleDeck = true`): zoomed-out `50%` height horizontal / `62%` width vertical
     *   so overflowing hardware + controller artwork and 5 flanks per side breathe cleanly.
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
            val hFrac = if (reserveTopLogo) 0.58f else 0.63f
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
     * Computes signed center translation along the active carousel axis:
     * - Consoles (`isConsoleDeck = true`): packs Wings 1..4 inside `< 0.50 * viewport`, lands
     *   Wing 5 cleanly at `0.505 * viewport` across the bezel, keeping buffers `6..7` off-screen.
     * - Games (`isConsoleDeck = false`): packs Wings 1..3 inside `< 0.50 * viewport`, lands
     *   Wing 4 at `0.51 * viewport`, keeping buffers `5..6` off-screen.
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
        val cosTilt = cos(MAX_TILT_DEG * (PI.toFloat() / 180f))
        val wing1Half = if (reduceMotion) {
            heroPrimarySpanPx * 0.42f
        } else {
            heroPrimarySpanPx * scaleFor(1f, isConsoleDeck = isConsoleDeck) * cosTilt * 0.5f
        }
        val gap = (heroPrimarySpanPx * 0.08f).coerceIn(10f, 26f)
        val firstOffsetCap = if (isConsoleDeck) 0.25f else 0.33f
        val firstOffset = (heroPrimarySpanPx * 0.5f + wing1Half + gap)
            .coerceAtMost(safeViewport * firstOffsetCap)
        val edgeTarget = safeViewport * (if (isConsoleDeck) 0.505f else 0.51f)
        val wingDivisor = if (isConsoleDeck) 4f else 3f
        val minStepRatio = if (isConsoleDeck) 0.08f else 0.10f
        val maxStepRatio = if (isConsoleDeck) 0.85f else 0.95f
        val wingStep = ((edgeTarget - firstOffset) / wingDivisor)
            .coerceIn(heroPrimarySpanPx * minStepRatio, heroPrimarySpanPx * maxStepRatio)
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
 * Console Menu wrapper for the 11-card zoomed-out 3D Cover Flow Carousel (5 sculpted hardware
 * slabs per side):
 * - Single-Screen mode: exact 50/50 split with Vertical Cover Flow on the LEFT and [ConsoleDetailsCard] on the RIGHT.
 * - Dual-Screen mode: 100% full primary screen Horizontal Cover Flow with stage spotlight & polished floor reflection.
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Reel3DCarouselStage(
    items: List<ReelCardItem>,
    focusedIndex: Int,
    cardAspect: Float,
    isHorizontal: Boolean,
    reduceMotion: Boolean,
    showTopGameLogo: Boolean = false,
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

    val positionAnim = remember { Animatable(safeFocused.toFloat()) }
    val scope = rememberCoroutineScope()
    val currentCount by rememberUpdatedState(count)
    val currentOnFocus by rememberUpdatedState(onItemFocus)
    val currentOnClick by rememberUpdatedState(onItemClick)
    val currentOnLongPress by rememberUpdatedState(onItemLongPress)
    val currentOnVisualCenter by rememberUpdatedState(onVisualCenterIndexChange)
    val density = LocalDensity.current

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
    val saturationSteps = 1
    val saturationFilters = remember { arrayOf<ColorFilter?>(null) }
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
    val stickVector = if (box3dInspection != null && isPhysicalGameDeck) {
        box3dInspection.rightStickVectorFlow.collectAsState().value
    } else {
        com.kvn92.arcds.core.input.RightStickVector()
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
    var inspectYawDeg by remember { mutableFloatStateOf(0f) }
    var inspectPitchDeg by remember { mutableFloatStateOf(0f) }
    var inspectZoom by remember { mutableFloatStateOf(PhysicalBox3DMath.MIN_ZOOM) }
    val latestStick by rememberUpdatedState(stickVector)
    val latestTrigger by rememberUpdatedState(triggerZoom)
    val latestInspection by rememberUpdatedState(box3dInspection)

    LaunchedEffect(safeFocused, resetPulse) {
        inspectYawDeg = 0f
        inspectPitchDeg = 0f
        inspectZoom = PhysicalBox3DMath.MIN_ZOOM
        latestInspection?.onRotatedStateChanged(false)
    }

    val isInspectingNow = isPhysicalGameDeck &&
        (stickVector.isActive ||
            triggerZoom.isActive ||
            abs(inspectYawDeg) > 0.25f ||
            abs(inspectPitchDeg) > 0.25f ||
            inspectZoom > 1.01f)
    val isInspectionInputActive = isPhysicalGameDeck && (stickVector.isActive || triggerZoom.isActive)
    val shouldRunInspectionClock = isPhysicalGameDeck && PhysicalBox3DMath.shouldContinueInspectionLoop(
        yawDeg = inspectYawDeg,
        pitchDeg = inspectPitchDeg,
        zoom = inspectZoom,
        stickActive = stickVector.isActive,
        triggerActive = triggerZoom.isActive
    )
    val zoomProgress = ((inspectZoom - PhysicalBox3DMath.MIN_ZOOM) /
        (PhysicalBox3DMath.MAX_ZOOM - PhysicalBox3DMath.MIN_ZOOM)).coerceIn(0f, 1f)

    val hintAlphaAnim = remember { Animatable(0f) }
    LaunchedEffect(isInspectingNow, safeFocused, reduceMotion) {
        if (!isInspectingNow) {
            hintAlphaAnim.snapTo(0f)
            return@LaunchedEffect
        }
        if (reduceMotion) {
            hintAlphaAnim.snapTo(1f)
            delay(2500L)
            hintAlphaAnim.snapTo(0f)
        } else {
            hintAlphaAnim.animateTo(1f, animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))
            delay(2500L)
            hintAlphaAnim.animateTo(0f, animationSpec = tween(durationMillis = 400, easing = LinearOutSlowInEasing))
        }
    }

    LaunchedEffect(isInspectionInputActive, shouldRunInspectionClock, isPhysicalGameDeck, safeFocused, reduceMotion) {
        if (!isPhysicalGameDeck || !shouldRunInspectionClock) {
            latestInspection?.onRotatedStateChanged(
                PhysicalBox3DMath.isInspecting(inspectYawDeg, inspectPitchDeg, inspectZoom)
            )
            return@LaunchedEffect
        }
        var lastNs = 0L
        var lastReportedInspecting = PhysicalBox3DMath.isInspecting(inspectYawDeg, inspectPitchDeg, inspectZoom)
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
                    yawDeg = PhysicalBox3DMath.nearestCardinalYawDeg(inspectYawDeg),
                    pitchDeg = 0f,
                    snappedDetentDeg = null
                )
            } else {
                PhysicalBox3DMath.stepInspectionAngles(
                    yawDeg = inspectYawDeg,
                    pitchDeg = inspectPitchDeg,
                    stickX = stick.x,
                    stickY = stick.y,
                    dtSec = dtSec
                )
            }
            val nextZoom = PhysicalBox3DMath.stepInspectionZoom(
                currentZoom = inspectZoom,
                netTriggerInput = trigger.netZoomInput,
                dtSec = dtSec
            )
            inspectYawDeg = step.yawDeg
            inspectPitchDeg = step.pitchDeg
            inspectZoom = nextZoom
            if (step.snappedDetentDeg != null) {
                latestInspection?.onDetentHaptic()
            }
            val inspecting = PhysicalBox3DMath.isInspecting(step.yawDeg, step.pitchDeg, nextZoom)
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
                if (abs(step.yawDeg) < 0.05f) inspectYawDeg = 0f
                if (abs(step.pitchDeg) < 0.05f) inspectPitchDeg = 0f
                latestInspection?.onRotatedStateChanged(
                    PhysicalBox3DMath.isInspecting(inspectYawDeg, inspectPitchDeg, inspectZoom)
                )
                break
            }
        }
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
                reserveTopLogo = showTopGameLogo,
                isConsoleDeck = isConsoleDeck
            )
            val heroPrimaryPx = if (isHorizontal) heroWidthPx else heroHeightPx
            val viewportPrimaryPx = if (isHorizontal) widthPx else heightPx
            val verticalTrackShiftPx = heightPx * ReelCarouselMath.verticalTrackShiftFraction(
                isHorizontal = isHorizontal,
                showTopGameLogo = showTopGameLogo
            )
            val stageSpotlightAccent = items.getOrNull(visualCenterIndex)?.accent ?: Color(0xFF38BDF8)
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

            // Soft feathered theater stage beam & elliptical floor pool strictly behind cards (disabled in Light mode)
            if (!theme.isLight) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            stageSpotlightRenderer.drawStageBeamAndPool(
                                scope = this,
                                heroCenterX = widthPx * 0.5f,
                                heroTopY = (heightPx - heroHeightPx) * 0.5f + verticalTrackShiftPx,
                                heroBottomY = (heightPx + heroHeightPx) * 0.5f + verticalTrackShiftPx,
                                heroWidth = heroWidthPx,
                                intensity = spotlightIntensityProvider(),
                                isHorizontal = isHorizontal
                            )
                        }
                )
            }

            visibleIndices.forEach { slotIndex ->
                val item = items.getOrNull(slotIndex) ?: return@forEach
                val isInspectSlot = slotIndex == safeFocused &&
                    item.isPhysicalGameBox &&
                    item.boxSpec != null &&
                    isInspectingNow
                key(item.id) {
                    ReelCarouselCardSlot(
                        slotIndex = slotIndex,
                        item = item,
                        geometry = geometry,
                        defaultCornerShape = cornerShape,
                        saturationFilters = saturationFilters,
                        saturationSteps = saturationSteps,
                        isLightTheme = theme.isLight,
                        batterySaver = batterySaver,
                        positionProvider = positionProvider,
                        spotlightIntensityProvider = spotlightIntensityProvider,
                        inspectYawDeg = if (isInspectSlot) inspectYawDeg else 0f,
                        inspectPitchDeg = if (isInspectSlot) inspectPitchDeg else 0f,
                        inspectZoom = if (isInspectSlot) inspectZoom else 1f,
                        zoomProgress = if (isInspectSlot) zoomProgress else 0f,
                        hintAlpha = if (isInspectSlot) hintAlphaAnim.value else 0f,
                        isInspecting3d = isInspectSlot,
                        onFocus = { currentOnFocus(slotIndex) },
                        onClick = { currentOnClick(slotIndex) },
                        onLongClick = { currentOnLongPress(slotIndex) }
                    )
                }
            }

            // Gently dim surrounding carousel cards while zooming in on the focused 3D box.
            if (zoomProgress > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1025f)
                        .graphicsLayer { alpha = zoomProgress * 0.58f }
                        .background(Color.Black)
                )
            }

            // Centered unified equal-area scraped game Clear Logo dropped slightly closer above focused box
            if (showTopGameLogo) {
                val focusedItem = items.getOrNull(visualCenterIndex)
                val topLogoPadDp = if (isHorizontal) {
                    ReelCarouselMath.GAMES_TOP_LOGO_PADDING_HORIZONTAL_DP.dp
                } else {
                    ReelCarouselMath.GAMES_TOP_LOGO_PADDING_VERTICAL_DP.dp
                }
                val logoPreset = if (isHorizontal) {
                    GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL
                } else {
                    GameClearLogoPreset.CAROUSEL_TOP_VERTICAL
                }
                val maxLogoWidthCap = if (isHorizontal) {
                    viewportWidthDp.value * 0.66f
                } else {
                    viewportWidthDp.value * 0.84f
                }
                val maxLogoHeightCap = if (isHorizontal) {
                    viewportHeightDp.value * 0.17f
                } else {
                    viewportHeightDp.value * 0.14f
                }
                AnimatedContent(
                    targetState = focusedItem,
                    contentKey = { it?.id },
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        }
                    },
                    label = "game_carousel_top_logo_transition",
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(1010f)
                        .padding(top = topLogoPadDp, start = 20.dp, end = 20.dp)
                        .graphicsLayer { alpha = (1f - zoomProgress * 0.92f).coerceIn(0f, 1f) }
                ) { item ->
                    if (item != null) {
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
                                    fontSize = if (isHorizontal) 26.sp else 19.sp,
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
                                        .widthIn(max = if (isHorizontal) 380.dp else 260.dp)
                                        .testTag("game_carousel_top_title_fallback")
                                )
                            }
                        )
                    }
                }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReelCarouselCardSlot(
    slotIndex: Int,
    item: ReelCardItem,
    geometry: ReelStageGeometry,
    defaultCornerShape: RoundedCornerShape,
    saturationFilters: Array<ColorFilter?>,
    saturationSteps: Int,
    isLightTheme: Boolean,
    batterySaver: Boolean,
    positionProvider: () -> Float,
    spotlightIntensityProvider: () -> Float,
    inspectYawDeg: Float = 0f,
    inspectPitchDeg: Float = 0f,
    inspectZoom: Float = 1f,
    zoomProgress: Float = 0f,
    hintAlpha: Float = 0f,
    isInspecting3d: Boolean = false,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val density = LocalDensity.current
    val densityVal = density.density
    val currentPosition by rememberUpdatedState(positionProvider)
    val currentSpotlightIntensity by rememberUpdatedState(spotlightIntensityProvider)
    val spec = if (item.isPhysicalGameBox) item.boxSpec else null

    val (cardWidthPx, cardHeightPx) = remember(spec, geometry) {
        if (spec != null) {
            val scaleH = ConsolePhysicalCatalog.relativeBoxScaleFactor(spec)
            var hPx = (geometry.heroHeightPx * scaleH).coerceIn(geometry.heroHeightPx * 0.65f, geometry.heightPx * 0.65f)
            val maxWPx = if (geometry.isHorizontal) geometry.widthPx * 0.44f else geometry.widthPx * 0.82f
            val rawWPx = hPx * spec.aspectRatio
            val wPx = rawWPx.coerceIn(geometry.heroWidthPx * 0.58f, maxWPx)
            if (rawWPx > maxWPx) {
                hPx = (wPx / spec.aspectRatio).coerceAtLeast(geometry.heroHeightPx * 0.48f)
            }
            wPx to hPx
        } else {
            geometry.heroWidthPx to geometry.heroHeightPx
        }
    }
    val cardWidthDp = remember(cardWidthPx, densityVal) { with(density) { cardWidthPx.toDp() } }
    val cardHeightDp = remember(cardHeightPx, densityVal) { with(density) { cardHeightPx.toDp() } }
    val cornerRadiusDp = spec?.cornerRadiusDp ?: ReelCarouselMath.CARD_CORNER_RADIUS_DP
    val cardCornerRadiusPx = remember(cornerRadiusDp, densityVal) { cornerRadiusDp * densityVal }
    val cardCornerShape = remember(spec, defaultCornerShape) {
        if (spec != null) RoundedCornerShape(spec.cornerRadiusDp.dp) else defaultCornerShape
    }
    val bottomAlignOffsetPx = remember(geometry.isHorizontal, spec, geometry.heroHeightPx, cardHeightPx) {
        if (geometry.isHorizontal && spec != null) (geometry.heroHeightPx - cardHeightPx) * 0.5f else 0f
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
    val mountSpineOverlay = geometry.isHorizontal && spec != null &&
        (!item.spineArtUrl.isNullOrBlank() || maxProjectedDepthDp >= 7.dp)

    // Zero desaturation across all wings so shadowed cards preserve rich colors without muddy grey.
    val artColorFilter: ColorFilter? = null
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

    val lightingRenderer = rememberCardSurfaceLightingRenderer(
        accent = item.accent,
        isLightTheme = isLightTheme
    )
    val frontFaceLayer = if (geometry.isHorizontal) rememberGraphicsLayer() else null

    val targetDecodeSize = remember(item.isConsole, cardWidthPx, cardHeightPx) {
        if (item.isConsole) {
            760 to 560
        } else {
            val maxEdge = 512f
            val aspect = (cardWidthPx / cardHeightPx.coerceAtLeast(1f)).coerceIn(0.4f, 2.5f)
            if (aspect >= 1f) {
                maxEdge.roundToInt() to (maxEdge / aspect).roundToInt().coerceAtLeast(128)
            } else {
                (maxEdge * aspect).roundToInt().coerceAtLeast(128) to maxEdge.roundToInt()
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val offset = CardSurfaceLightingMath.offsetForIndex(
                        index = slotIndex,
                        visualPosition = currentPosition(),
                        count = geometry.count,
                        infiniteLoop = geometry.infiniteLoop
                    )
                    placeable.place(0, 0, zIndex = ReelCarouselMath.zIndexFor(offset) + if (isInspecting3d) 50f else 0f)
                }
            }
            .requiredSize(width = cardWidthDp, height = cardHeightDp)
            .graphicsLayer {
                val offset = CardSurfaceLightingMath.offsetForIndex(
                    index = slotIndex,
                    visualPosition = currentPosition(),
                    count = geometry.count,
                    infiniteLoop = geometry.infiniteLoop
                )
                val scale = if (isInspecting3d) 1f else ReelCarouselMath.scaleFor(offset, isConsoleDeck = geometry.isConsoleDeck)
                val alpha = ReelCarouselMath.alphaFor(offset, isConsoleDeck = geometry.isConsoleDeck)
                val angleDeg = ReelCarouselMath.tiltAngleDegrees(
                    offset = offset,
                    isHorizontal = geometry.isHorizontal,
                    reduceMotion = geometry.reduceMotion
                )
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
                val ty = if (isInspecting3d) {
                    baseTy * (1f - zoomProgress.coerceIn(0f, 1f))
                } else {
                    baseTy
                }

                clip = false
                translationX = tx
                translationY = ty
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
                cameraDistance = ReelCarouselMath.COMPOSE_CAMERA_DISTANCE_FACTOR * densityVal
                transformOrigin = TransformOrigin.Center
                this.alpha = alpha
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
                val shadowSample = computeCardShadow(
                    offset = offset,
                    angleDeg = angleDeg,
                    geometry = geometry,
                    bottomAlignOffsetPx = bottomAlignOffsetPx,
                    spotIntensity = spotIntensity,
                    batterySaver = batterySaver,
                    isLightTheme = isLightTheme
                )
                // Layer 1: corner-matched directional floor/drop cast shadow behind every card.
                if (!isInspecting3d) {
                    lightingRenderer.drawDirectionalCastShadow(
                        scope = this,
                        shadow = shadowSample,
                        isHorizontal = geometry.isHorizontal,
                        cornerRadiusPx = cardCornerRadiusPx
                    )
                }
                if (isInspecting3d) return@drawBehind

                val desaturation = ReelCarouselMath.desaturationFor(offset, isLightTheme = isLightTheme)
                val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(
                    offset = offset,
                    spotlightIntensity = spotIntensity,
                    isLightTheme = isLightTheme,
                    isConsoleDeck = geometry.isConsoleDeck
                )

                // Sculpted thick rounded 3D console / folder slabs (borderless — zero outlines)
                if (item.isConsole && spec == null) {
                    val extrudeDx = if (geometry.isHorizontal) {
                        -sin(Math.toRadians(angleDeg.toDouble())).toFloat() *
                            (cardHeightPx * ReelCarouselMath.CONSOLE_SLAB_DEPTH_RATIO)
                    } else {
                        0f
                    }
                    val extrudeDy = if (geometry.isHorizontal) {
                        3.2f * densityVal
                    } else {
                        sin(Math.toRadians(angleDeg.toDouble())).toFloat() *
                            (cardWidthPx * ReelCarouselMath.CONSOLE_SLAB_DEPTH_RATIO * 0.85f)
                    }
                    val wallBg = desaturateCardColor(lerp(baseBg, Color.Black, 0.42f), desaturation)
                    val outerWallBg = desaturateCardColor(lerp(baseBg, Color.Black, 0.62f), desaturation)
                    val metallicMid = desaturateCardColor(lerp(wallBg, item.accent, 0.24f), desaturation)
                    val wallShadowAlpha = (shadeAlpha * 0.82f + shadowSample.spineShadowBoost * 0.85f).coerceIn(0f, 0.94f)
                    val slabCorner = CornerRadius(cardCornerRadiusPx, cardCornerRadiusPx)
                    val sliceCount = 5
                    for (slice in sliceCount downTo 1) {
                        val t = slice.toFloat() / sliceCount.toFloat()
                        val ox = extrudeDx * t
                        val oy = extrudeDy * t
                        val sliceColor = when (slice) {
                            sliceCount -> outerWallBg
                            3 -> metallicMid
                            else -> lerp(wallBg, outerWallBg, (t - 0.2f).coerceIn(0f, 1f) * 0.65f)
                        }
                        drawRoundRect(
                            color = sliceColor,
                            topLeft = Offset(ox, oy),
                            size = Size(size.width, size.height),
                            cornerRadius = slabCorner
                        )
                    }
                    if (wallShadowAlpha > 0.005f) {
                        drawRoundRect(
                            color = Color.Black.copy(alpha = wallShadowAlpha),
                            topLeft = Offset(extrudeDx, extrudeDy),
                            size = Size(size.width, size.height),
                            cornerRadius = slabCorner
                        )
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
                        val edgeBg = desaturateCardColor(edgeBaseColor, desaturation)
                        val leftX = size.width
                        drawRect(
                            color = edgeBg,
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
                        val spineBg = desaturateCardColor(spineBaseColor, desaturation)
                        val leftX = -projectedDepthPx
                        drawRect(
                            color = spineBg,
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
                    val edgeBg = desaturateCardColor(edgeBaseColor, desaturation)
                    val topY = if (offset < -0.05f) -projectedDepthPx else size.height
                    drawRect(
                        color = edgeBg,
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
        if (isInspecting3d && spec != null) {
            val zoomedW = cardWidthPx * inspectZoom
            val zoomedH = cardHeightPx * inspectZoom
            val boxStageDp = with(density) { maxOf(geometry.widthPx, geometry.heightPx).toDp() }
            val pinholeCameraDistPx = maxOf(zoomedW, zoomedH) * 3.2f
            PhysicalBox3DCanvas(
                item = item,
                spec = spec,
                boxWidthPx = zoomedW,
                boxHeightPx = zoomedH,
                yawDeg = inspectYawDeg,
                pitchDeg = inspectPitchDeg,
                cameraDistPx = pinholeCameraDistPx,
                hintAlpha = hintAlpha,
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
                        val shadowSample = computeCardShadow(
                            offset = offset,
                            angleDeg = angleDeg,
                            geometry = geometry,
                            bottomAlignOffsetPx = bottomAlignOffsetPx,
                            spotIntensity = spotIntensity,
                            batterySaver = batterySaver,
                            isLightTheme = isLightTheme
                        )
                        val desat = ReelCarouselMath.desaturationFor(offset, isLightTheme = isLightTheme)
                        val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(offset, spotIntensity, isLightTheme = isLightTheme)
                        drawRect(color = desaturateCardColor(spineBaseColor, desat))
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
                        // Subtle dark hinge crease next to front cover (no outer white rim outline)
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
                val spineRequest = remember(item.spineArtUrl, context) {
                    item.spineArtUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(128, 512)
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
                        colorFilter = artColorFilter,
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

        val isPopoutConsoleCard = item.isConsole && spec == null
        val popoutMetrics = remember(isPopoutConsoleCard, cardWidthPx, cardHeightPx, geometry.isHorizontal, item.isFolder) {
            if (isPopoutConsoleCard) {
                ReelCarouselMath.solveConsolePopoutMetrics(
                    cardWidthPx = cardWidthPx,
                    cardHeightPx = cardHeightPx,
                    isHorizontal = geometry.isHorizontal,
                    isFolder = item.isFolder
                )
            } else {
                null
            }
        }
        val compositeWidthDp = remember(popoutMetrics, cardWidthDp, densityVal) {
            if (popoutMetrics != null) with(density) { popoutMetrics.compositeWidthPx.toDp() } else cardWidthDp
        }

        if (isPopoutConsoleCard && popoutMetrics != null) {
            val popoutWidthDp = remember(popoutMetrics, densityVal) {
                with(density) { popoutMetrics.popoutWidthPx.toDp() }
            }
            val popoutHeightDp = remember(popoutMetrics, densityVal) {
                with(density) { popoutMetrics.popoutHeightPx.toDp() }
            }
            val recordMod = if (frontFaceLayer != null) {
                Modifier.drawWithContent {
                    val layerSize = IntSize(
                        width = size.width.roundToInt().coerceAtLeast(1),
                        height = size.height.roundToInt().coerceAtLeast(1)
                    )
                    frontFaceLayer.record(layerSize) {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(frontFaceLayer)
                }
            } else {
                Modifier
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .requiredSize(width = compositeWidthDp, height = cardHeightDp)
                    .then(recordMod)
            ) {
                // Child 1: Solid dark-tinted 3D card slab (borderless, soft contact shadow ellipse)
                Box(
                    modifier = Modifier
                        .requiredSize(width = cardWidthDp, height = cardHeightDp)
                        .graphicsLayer {
                            shape = cardCornerShape
                            clip = true
                        }
                        .drawWithCache {
                            val shadowCx = size.width * 0.5f
                            val shadowCy = size.height * 0.72f
                            val shadowR = size.width * 0.52f
                            val groundBrush = Brush.radialGradient(
                                0f to Color.Black.copy(alpha = if (isLightTheme) 0.14f else 0.34f),
                                0.58f to Color.Black.copy(alpha = if (isLightTheme) 0.06f else 0.15f),
                                1f to Color.Transparent,
                                center = Offset(shadowCx, shadowCy),
                                radius = shadowR
                            )
                            onDrawBehind {
                                val offset = CardSurfaceLightingMath.offsetForIndex(
                                    index = slotIndex,
                                    visualPosition = currentPosition(),
                                    count = geometry.count,
                                    infiniteLoop = geometry.infiniteLoop
                                )
                                drawRect(
                                    color = desaturateCardColor(
                                        baseBg,
                                        ReelCarouselMath.desaturationFor(offset, isLightTheme = isLightTheme)
                                    )
                                )
                                withTransform({
                                    scale(
                                        scaleX = 1f,
                                        scaleY = 0.36f,
                                        pivot = Offset(shadowCx, shadowCy)
                                    )
                                }) {
                                    drawCircle(
                                        brush = groundBrush,
                                        radius = shadowR,
                                        center = Offset(shadowCx, shadowCy)
                                    )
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
                            val shadowSample = computeCardShadow(
                                offset = offset,
                                angleDeg = angleDeg,
                                geometry = geometry,
                                bottomAlignOffsetPx = bottomAlignOffsetPx,
                                spotIntensity = spotIntensity,
                                batterySaver = batterySaver,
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
                            drawContent()
                            lightingRenderer.drawSurfaceLighting(
                                scope = this,
                                sample = lightSample,
                                shadeAlpha = shadeAlpha,
                                isHorizontal = geometry.isHorizontal,
                                shadow = shadowSample
                            )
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
                )

                // Child 2: Unclipped pop-out hardware + controller artwork breaking past card edges
                ReelConsolePopoutArtwork(
                    item = item,
                    targetDecodeWidthPx = targetDecodeSize.first,
                    targetDecodeHeightPx = targetDecodeSize.second,
                    isLightTheme = isLightTheme,
                    isHorizontal = geometry.isHorizontal,
                    reduceMotion = geometry.reduceMotion,
                    isConsoleDeck = geometry.isConsoleDeck,
                    offsetProvider = {
                        CardSurfaceLightingMath.offsetForIndex(
                            index = slotIndex,
                            visualPosition = currentPosition(),
                            count = geometry.count,
                            infiniteLoop = geometry.infiniteLoop
                        )
                    },
                    spotlightIntensityProvider = currentSpotlightIntensity,
                    modifier = Modifier.requiredSize(width = popoutWidthDp, height = popoutHeightDp)
                )
            }
        } else {
        // Front face with deferred lighting (borderless — zero accent cursor or bevel outlines)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    shape = cardCornerShape
                    clip = true
                }
                .drawBehind {
                    val offset = CardSurfaceLightingMath.offsetForIndex(
                        index = slotIndex,
                        visualPosition = currentPosition(),
                        count = geometry.count,
                        infiniteLoop = geometry.infiniteLoop
                    )
                    drawRect(color = desaturateCardColor(baseBg, ReelCarouselMath.desaturationFor(offset, isLightTheme = isLightTheme)))
                }
                .drawWithContent {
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
                    val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(
                        offset = offset,
                        spotlightIntensity = spotIntensity,
                        isLightTheme = isLightTheme,
                        isConsoleDeck = geometry.isConsoleDeck
                    )
                    val shadowSample = computeCardShadow(
                        offset = offset,
                        angleDeg = angleDeg,
                        geometry = geometry,
                        bottomAlignOffsetPx = bottomAlignOffsetPx,
                        spotIntensity = spotIntensity,
                        batterySaver = batterySaver,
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
                    if (frontFaceLayer != null) {
                        val layerSize = IntSize(
                            width = size.width.roundToInt().coerceAtLeast(1),
                            height = size.height.roundToInt().coerceAtLeast(1)
                        )
                        frontFaceLayer.record(layerSize) {
                            this@drawWithContent.drawContent()
                            lightingRenderer.drawSurfaceLighting(
                                scope = this,
                                sample = lightSample,
                                shadeAlpha = shadeAlpha,
                                isHorizontal = true,
                                shadow = shadowSample
                            )
                        }
                        drawLayer(frontFaceLayer)
                    } else {
                        drawContent()
                        lightingRenderer.drawSurfaceLighting(
                            scope = this,
                            sample = lightSample,
                            shadeAlpha = shadeAlpha,
                            isHorizontal = false,
                            shadow = shadowSample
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
                colorFilter = artColorFilter,
                isLightTheme = isLightTheme,
                isHorizontal = geometry.isHorizontal,
                reduceMotion = geometry.reduceMotion,
                offsetProvider = {
                    CardSurfaceLightingMath.offsetForIndex(
                        index = slotIndex,
                        visualPosition = currentPosition(),
                        count = geometry.count,
                        infiniteLoop = geometry.infiniteLoop
                    )
                }
            )
        }
        }

        // Single-render glossy mirrored floor reflection reusing frontFaceLayer (no duplicate AsyncImage)
        if (frontFaceLayer != null) {
            val cardReflHeightDp = remember(cardHeightPx, densityVal) {
                with(density) { (cardHeightPx * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION).toDp() }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = cardHeightDp + ReelCarouselMath.REFLECTION_GAP_DP.dp)
                    .requiredSize(width = compositeWidthDp, height = cardReflHeightDp)
                    .graphicsLayer {
                        clip = true
                        compositingStrategy = CompositingStrategy.Offscreen
                        val off = CardSurfaceLightingMath.offsetForIndex(
                            index = slotIndex,
                            visualPosition = currentPosition(),
                            count = geometry.count,
                            infiniteLoop = geometry.infiniteLoop
                        )
                        val cw = (1f - abs(off)).coerceIn(0f, 1f)
                        val spot = currentSpotlightIntensity()
                        alpha = if (isLightTheme) {
                            (cw * 0.88f + (1f - cw) * 0.26f).coerceIn(0.18f, 1f)
                        } else {
                            (
                                cw * (0.18f + 0.82f * spot) +
                                    (1f - cw) * (0.12f - abs(off) * 0.025f).coerceAtLeast(0.04f)
                                ).coerceIn(0.04f, 1f)
                        }
                    }
                    .drawWithCache {
                        val reflectionMask = Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = ReelCarouselMath.REFLECTION_TOP_ALPHA),
                            0.14f to Color.Black.copy(alpha = 0.26f),
                            0.34f to Color.Black.copy(alpha = 0.12f),
                            0.60f to Color.Black.copy(alpha = 0.035f),
                            0.86f to Color.Black.copy(alpha = 0.005f),
                            1.00f to Color.Transparent
                        )
                        onDrawBehind {
                            withTransform({
                                translate(top = cardHeightPx)
                                scale(scaleX = 1f, scaleY = -1f, pivot = Offset.Zero)
                            }) {
                                drawLayer(frontFaceLayer)
                            }
                            drawRect(brush = reflectionMask, blendMode = BlendMode.DstIn)
                        }
                    }
            )
        }
        }
    }
}

private fun computeCardShadow(
    offset: Float,
    angleDeg: Float,
    geometry: ReelStageGeometry,
    bottomAlignOffsetPx: Float,
    spotIntensity: Float,
    batterySaver: Boolean,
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
    val phase = if (geometry.reduceMotion || batterySaver) {
        DualSpotlightTrajectory.STATIC_PHASE
    } else {
        DualSpotlightTrajectory.phaseForUptimeMs(android.os.SystemClock.uptimeMillis())
    }
    val dualSpots = DualSpotlightTrajectory.sample(phase)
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

private fun desaturateCardColor(color: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    if (t <= 0.001f) return color
    val luma = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    return lerp(color, Color(luma, luma, luma, color.alpha), t)
}

@Composable
private fun ReelCardArtwork(
    item: ReelCardItem,
    targetDecodeWidthPx: Int,
    targetDecodeHeightPx: Int,
    colorFilter: ColorFilter? = null,
    isLightTheme: Boolean = false,
    isHorizontal: Boolean = true,
    reduceMotion: Boolean = false,
    offsetProvider: () -> Float = { 0f }
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val currentOffset by rememberUpdatedState(offsetProvider)
    var loadedAspect by remember(item.imageUrl) { mutableStateOf<Float?>(null) }
    val artScale = when {
        item.isConsole || item.fitArtwork -> ContentScale.Fit
        item.isPhysicalGameBox && item.boxSpec != null -> {
            if (ConsolePhysicalCatalog.shouldUseCropSmartFit(loadedAspect, item.boxSpec.aspectRatio, tolerance = 0.15f)) {
                ContentScale.Crop
            } else {
                ContentScale.Fit
            }
        }
        else -> ContentScale.Crop
    }
    val artPadding = if (item.isConsole) Modifier.padding(12.dp) else Modifier
    val urlRequest = remember(item.imageUrl, context, targetDecodeWidthPx, targetDecodeHeightPx) {
        item.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(targetDecodeWidthPx, targetDecodeHeightPx)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
    }
    val resRequest = remember(item.bundledArtRes, context, targetDecodeWidthPx, targetDecodeHeightPx) {
        item.bundledArtRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(targetDecodeWidthPx, targetDecodeHeightPx)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
    }

    val shadowTint = remember(isLightTheme) {
        ColorFilter.tint(Color.Black.copy(alpha = if (isLightTheme) 0.22f else 0.48f), BlendMode.SrcIn)
    }
    val bevelTint = remember(isLightTheme, item.accent) {
        ColorFilter.tint(
            lerp(Color.White, item.accent, 0.25f).copy(alpha = if (isLightTheme) 0.42f else 0.34f),
            BlendMode.SrcIn
        )
    }

    @Composable
    fun PopoutConsoleLayers(
        drawLayerContent: @Composable (layerModifier: Modifier, tintOverride: ColorFilter?) -> Unit
    ) {
        if (!item.isConsole) {
            drawLayerContent(Modifier.fillMaxSize().then(artPadding), colorFilter)
            return
        }
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Cast silhouette shadow beneath raised icon
            drawLayerContent(
                Modifier
                    .fillMaxSize()
                    .then(artPadding)
                    .graphicsLayer {
                        val off = currentOffset()
                        val tilt = ReelCarouselMath.tiltAngleDegrees(off, isHorizontal, reduceMotion)
                        val px = if (reduceMotion) 0f else sin(Math.toRadians(tilt.toDouble())).toFloat() * 5f * density
                        translationX = 3.5f * density - px * 0.5f
                        translationY = 5.5f * density
                        scaleX = 1.02f
                        scaleY = 1.02f
                    },
                shadowTint
            )
            // 2. Subtle top-left raised specular bevel edge
            drawLayerContent(
                Modifier
                    .fillMaxSize()
                    .then(artPadding)
                    .graphicsLayer {
                        val off = currentOffset()
                        val tilt = ReelCarouselMath.tiltAngleDegrees(off, isHorizontal, reduceMotion)
                        val px = if (reduceMotion) 0f else sin(Math.toRadians(tilt.toDouble())).toFloat() * 5f * density
                        translationX = -1.3f * density + px * 0.45f
                        translationY = -1.5f * density
                    },
                bevelTint
            )
            // 3. Elevated foreground icon with tilt-reactive parallax
            drawLayerContent(
                Modifier
                    .fillMaxSize()
                    .then(artPadding)
                    .graphicsLayer {
                        val off = currentOffset()
                        val focusWeight = (1f - abs(off)).coerceIn(0f, 1f)
                        val tilt = ReelCarouselMath.tiltAngleDegrees(off, isHorizontal, reduceMotion)
                        translationX = if (reduceMotion) 0f else sin(Math.toRadians(tilt.toDouble())).toFloat() * 5f * density
                        translationY = if (reduceMotion) 0f else -2f * density * focusWeight
                        val s = 1f + 0.045f * focusWeight
                        scaleX = s
                        scaleY = s
                    },
                colorFilter
            )
        }
    }

    when {
        urlRequest != null -> {
            PopoutConsoleLayers { layerMod, filter ->
                AsyncImage(
                    model = urlRequest,
                    contentDescription = if (filter === shadowTint || filter === bevelTint) null else item.title,
                    contentScale = artScale,
                    onSuccess = if (filter === shadowTint || filter === bevelTint) {
                        null
                    } else {
                        { state ->
                            val sz = state.painter.intrinsicSize
                            if (sz.width > 0f && sz.height > 0f) {
                                loadedAspect = sz.width / sz.height
                            }
                        }
                    },
                    colorFilter = filter,
                    modifier = layerMod
                )
            }
        }
        resRequest != null -> {
            PopoutConsoleLayers { layerMod, filter ->
                AsyncImage(
                    model = resRequest,
                    contentDescription = if (filter === shadowTint || filter === bevelTint) null else item.title,
                    contentScale = artScale,
                    colorFilter = filter,
                    modifier = layerMod
                )
            }
        }
        item.isConsole && item.consoleId != null -> {
            PopoutConsoleLayers { layerMod, filter ->
                val isShadow = filter === shadowTint
                val isBevel = filter === bevelTint
                Box(modifier = layerMod, contentAlignment = Alignment.Center) {
                    ConsoleHardwareEmblem(
                        consoleId = item.consoleId,
                        primaryAccent = when {
                            isShadow -> Color.Black.copy(alpha = if (isLightTheme) 0.22f else 0.48f)
                            isBevel -> lerp(Color.White, item.accent, 0.25f).copy(alpha = if (isLightTheme) 0.42f else 0.34f)
                            else -> Color.White.copy(alpha = 0.92f)
                        },
                        secondaryAccent = when {
                            isShadow -> Color.Black.copy(alpha = if (isLightTheme) 0.16f else 0.36f)
                            isBevel -> lerp(Color.White, item.accent, 0.25f).copy(alpha = 0.28f)
                            else -> item.accent
                        },
                        strokeAlpha = if (isShadow) 0.55f else if (isBevel) 0.45f else 0.9f,
                        modifier = Modifier.fillMaxSize(0.58f)
                    )
                }
            }
        }
        item.silhouette != null -> {
            PopoutConsoleLayers { layerMod, filter ->
                val isShadow = filter === shadowTint
                val isBevel = filter === bevelTint
                Box(modifier = layerMod, contentAlignment = Alignment.Center) {
                    ConsoleSilhouetteEmblem(
                        silhouette = item.silhouette,
                        primaryAccent = when {
                            isShadow -> Color.Black.copy(alpha = if (isLightTheme) 0.22f else 0.48f)
                            isBevel -> lerp(Color.White, item.accent, 0.25f).copy(alpha = if (isLightTheme) 0.42f else 0.34f)
                            else -> Color.White.copy(alpha = 0.92f)
                        },
                        secondaryAccent = when {
                            isShadow -> Color.Black.copy(alpha = if (isLightTheme) 0.16f else 0.36f)
                            isBevel -> lerp(Color.White, item.accent, 0.25f).copy(alpha = 0.28f)
                            else -> item.accent
                        },
                        strokeAlpha = if (isShadow) 0.55f else if (isBevel) 0.45f else 0.9f,
                        modifier = Modifier.fillMaxSize(0.52f)
                    )
                }
            }
        }
        else -> {
            Box(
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
}

/**
 * Unclipped pop-out hardware + controller renderer layered over solid 3D console/folder slabs.
 * Omits any white sticker bevel layer so real studio photography stays natural and grounded,
 * using offscreen `BlendMode.SrcAtop` so stage dimming and spotlight wash affect only opaque
 * hardware pixels with zero rectangular halo outside the card slab.
 */
@Composable
private fun ReelConsolePopoutArtwork(
    item: ReelCardItem,
    targetDecodeWidthPx: Int,
    targetDecodeHeightPx: Int,
    isLightTheme: Boolean,
    isHorizontal: Boolean,
    reduceMotion: Boolean,
    isConsoleDeck: Boolean = true,
    offsetProvider: () -> Float,
    spotlightIntensityProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val currentOffset by rememberUpdatedState(offsetProvider)
    val currentSpotlight by rememberUpdatedState(spotlightIntensityProvider)

    val urlRequest = remember(item.imageUrl, context, targetDecodeWidthPx, targetDecodeHeightPx) {
        item.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(targetDecodeWidthPx, targetDecodeHeightPx)
                .precision(Precision.INEXACT)
                .allowRgb565(false)
                .crossfade(false)
                .build()
        }
    }
    val resRequest = remember(item.bundledArtRes, context, targetDecodeWidthPx, targetDecodeHeightPx) {
        item.bundledArtRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(targetDecodeWidthPx, targetDecodeHeightPx)
                .precision(Precision.INEXACT)
                .allowRgb565(false)
                .crossfade(false)
                .build()
        }
    }
    val shadowTint = remember(isLightTheme) {
        ColorFilter.tint(Color.Black.copy(alpha = if (isLightTheme) 0.22f else 0.56f), BlendMode.SrcIn)
    }
    val spotTintBase = remember(item.accent) { lerp(Color.White, item.accent, 0.22f) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val drawLayers: @Composable (layerMod: Modifier, filter: ColorFilter?) -> Unit = { layerMod, filter ->
            when {
                urlRequest != null -> AsyncImage(
                    model = urlRequest,
                    contentDescription = if (filter === shadowTint) null else item.title,
                    contentScale = ContentScale.Fit,
                    colorFilter = filter,
                    modifier = layerMod
                )
                resRequest != null -> AsyncImage(
                    model = resRequest,
                    contentDescription = if (filter === shadowTint) null else item.title,
                    contentScale = ContentScale.Fit,
                    colorFilter = filter,
                    modifier = layerMod
                )
                item.consoleId != null -> {
                    val isShadow = filter === shadowTint
                    Box(modifier = layerMod, contentAlignment = Alignment.Center) {
                        ConsoleHardwareEmblem(
                            consoleId = item.consoleId,
                            primaryAccent = if (isShadow) Color.Black.copy(alpha = if (isLightTheme) 0.22f else 0.52f) else Color.White.copy(alpha = 0.94f),
                            secondaryAccent = if (isShadow) Color.Black.copy(alpha = if (isLightTheme) 0.16f else 0.40f) else item.accent,
                            strokeAlpha = if (isShadow) 0.55f else 0.92f,
                            modifier = Modifier.fillMaxSize(0.58f)
                        )
                    }
                }
                item.silhouette != null -> {
                    val isShadow = filter === shadowTint
                    Box(modifier = layerMod, contentAlignment = Alignment.Center) {
                        ConsoleSilhouetteEmblem(
                            silhouette = item.silhouette,
                            primaryAccent = if (isShadow) Color.Black.copy(alpha = if (isLightTheme) 0.22f else 0.52f) else Color.White.copy(alpha = 0.94f),
                            secondaryAccent = if (isShadow) Color.Black.copy(alpha = if (isLightTheme) 0.16f else 0.40f) else item.accent,
                            strokeAlpha = if (isShadow) 0.55f else 0.92f,
                            modifier = Modifier.fillMaxSize(0.52f)
                        )
                    }
                }
                filter === shadowTint -> Unit
                else -> {
                    Box(modifier = layerMod.padding(12.dp), contentAlignment = Alignment.Center) {
                        if (item.fallbackLabel.isNotBlank()) {
                            Text(
                                text = item.fallbackLabel,
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                letterSpacing = 0.8.sp,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Gamepad,
                                contentDescription = item.title,
                                tint = Color.White.copy(alpha = 0.80f),
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }
        }

        // Layer 1: Grounded cast drop shadow (no white sticker bevel behind hardware photos)
        drawLayers(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val off = currentOffset()
                    val spot = currentSpotlight()
                    val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(
                        offset = off,
                        spotlightIntensity = spot,
                        isLightTheme = isLightTheme,
                        isConsoleDeck = isConsoleDeck
                    )
                    val tilt = ReelCarouselMath.tiltAngleDegrees(off, isHorizontal, reduceMotion)
                    val parallaxPx = if (reduceMotion) 0f else sin(Math.toRadians(tilt.toDouble())).toFloat() * 5.5f * density
                    translationX = 2.5f * density - parallaxPx * 0.55f
                    translationY = 7.5f * density
                    scaleX = 1.02f
                    scaleY = 0.95f
                    alpha = (1f - shadeAlpha * 0.65f).coerceIn(0.12f, 1f)
                },
            shadowTint
        )

        // Layer 2: Foreground hardware + controller with pixel-exact SrcAtop dimming & spotlight
        drawLayers(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    val off = currentOffset()
                    val focusWeight = (1f - abs(off)).coerceIn(0f, 1f)
                    val tilt = ReelCarouselMath.tiltAngleDegrees(off, isHorizontal, reduceMotion)
                    translationX = if (reduceMotion) 0f else sin(Math.toRadians(tilt.toDouble())).toFloat() * 5.5f * density
                    translationY = if (reduceMotion) 0f else -3f * density * focusWeight
                    val s = 1f + 0.055f * focusWeight
                    scaleX = s
                    scaleY = s
                }
                .drawWithCache {
                    val spotCenter = Offset(size.width * 0.5f, size.height * 0.14f)
                    val spotRadius = maxOf(size.width, size.height) * 0.78f
                    val overheadSpotBrush = Brush.radialGradient(
                        0f to spotTintBase,
                        0.6f to spotTintBase.copy(alpha = 0.35f),
                        1f to Color.Transparent,
                        center = spotCenter,
                        radius = spotRadius.coerceAtLeast(1f)
                    )
                    onDrawWithContent {
                        drawContent()
                        if (!isLightTheme) {
                            val off = currentOffset()
                            val spot = currentSpotlight()
                            val shadeAlpha = ReelCarouselMath.stageShadeAlphaFor(
                                offset = off,
                                spotlightIntensity = spot,
                                isLightTheme = false,
                                isConsoleDeck = isConsoleDeck
                            )
                            if (shadeAlpha > 0.005f) {
                                drawRect(
                                    color = Color.Black.copy(alpha = (shadeAlpha * 0.92f).coerceIn(0f, 0.90f)),
                                    blendMode = BlendMode.SrcAtop
                                )
                            }
                            if (spot > 0.01f && abs(off) < 1.35f) {
                                val raw = (1f - abs(off) / 1.35f).coerceIn(0f, 1f)
                                val centerFocus = raw * raw * (3f - 2f * raw)
                                val spotAlpha = (0.11f * centerFocus * spot).coerceIn(0f, 0.11f)
                                if (spotAlpha > 0.003f) {
                                    drawRect(
                                        brush = overheadSpotBrush,
                                        alpha = spotAlpha,
                                        blendMode = BlendMode.SrcAtop
                                    )
                                }
                            }
                        }
                    }
                },
            null
        )
    }
}

