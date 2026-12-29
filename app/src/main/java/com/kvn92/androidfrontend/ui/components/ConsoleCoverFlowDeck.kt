package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import androidx.compose.ui.graphics.drawscope.scale
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette
import com.kvn92.androidfrontend.data.model.ConsoleLogoVariant
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalBatterySaver
import com.kvn92.androidfrontend.ui.theme.LocalConsoleLogoVariant
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val SATURATION_STEPS = 8

internal fun desaturateColor(color: Color, saturation: Float): Color {
    val s = saturation.coerceIn(0f, 1f)
    if (s >= 0.999f) return color
    val lum = (0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue).coerceIn(0f, 1f)
    return Color(
        red = (lum + (color.red - lum) * s).coerceIn(0f, 1f),
        green = (lum + (color.green - lum) * s).coerceIn(0f, 1f),
        blue = (lum + (color.blue - lum) * s).coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

/**
 * Pure-Kotlin geometry, parallax, zoom, 3D side-wall thickness, saturation, and scrim curves for the
 * neat 3D square console carousel. Zero Android/Compose dependencies for direct JVM testing.
 */
object CoverFlowDeckMath {
    const val VISIBLE_HALF_WINDOW = 7
    const val CARD_ASPECT_RATIO = 1f
    const val HERO_SCALE = 1.30f
    const val NEIGHBOR_SCALE = 0.68f
    const val WING_2_SCALE = 0.56f
    const val WING_3_SCALE = 0.46f
    const val WING_4_SCALE = 0.38f
    const val WING_5_SCALE = 0.31f
    const val WING_6_SCALE = 0.25f
    const val MIN_WING_SCALE = 0.20f
    const val HERO_MAX_WIDTH_FRACTION = 0.31f
    const val SIDE_ARTWORK_ZOOM = 1.0f

    fun visibleIndexRange(centerIndex: Int, itemCount: Int): IntRange {
        if (itemCount <= 0) return IntRange.EMPTY
        val safeCenter = centerIndex.coerceIn(0, itemCount - 1)
        val start = (safeCenter - VISIBLE_HALF_WINDOW).coerceAtLeast(0)
        val end = (safeCenter + VISIBLE_HALF_WINDOW).coerceAtMost(itemCount - 1)
        return start..end
    }

    /**
     * Clamped rendering window limiting live composed 3D slabs to cards that materially appear
     * on screen (e.g. ±4 in normal mode, ±3 in Battery Saver) while preserving [visibleIndexRange].
     */
    fun renderIndexRange(
        centerIndex: Int,
        itemCount: Int,
        maxHalfWindow: Int = 4
    ): IntRange {
        if (itemCount <= 0) return IntRange.EMPTY
        val safeCenter = centerIndex.coerceIn(0, itemCount - 1)
        val halfWindow = maxHalfWindow.coerceIn(1, VISIBLE_HALF_WINDOW)
        val start = (safeCenter - halfWindow).coerceAtLeast(0)
        val end = (safeCenter + halfWindow).coerceAtMost(itemCount - 1)
        return start..end
    }

    const val WING_COLOR_SATURATION = 0.58f

    /**
     * Soft-color wing to full-color center bloom curve:
     * Keeps neighboring side wings at soft color (`0.58`) instead of grayscale while
     * blooming smoothly to full `1.0` vibrancy dead-center.
     */
    fun colorSaturation(delta: Float): Float {
        val t = abs(delta).coerceIn(0f, 1f)
        val centerWeight = ((1f + cos(t * PI.toFloat())) * 0.5f).coerceIn(0f, 1f)
        return (WING_COLOR_SATURATION + (1f - WING_COLOR_SATURATION) * centerWeight).coerceIn(0f, 1f)
    }

    /**
     * Concave curved 3D tilt:
     * - Left wing (`delta < 0`): positive `rotationY` (`+30° -> +36°`), inner edge tucked back toward center.
     * - Center (`delta == 0`): `0°`, facing straight forward.
     * - Right wing (`delta > 0`): negative `rotationY` (`-30° -> -36°`), inner edge tucked back toward center.
     */
    fun rotationYDegrees(delta: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.0001f) return 0f
        val a = abs(delta)
        val sign = if (delta < 0f) -1f else 1f
        val magnitude = if (a <= 1f) {
            val eased = (1f - cos(a * PI.toFloat())) * 0.5f
            30f * eased
        } else {
            val tail = ((a - 1f) / 3f).coerceIn(0f, 1f)
            val easedTail = 1f - (1f - tail) * (1f - tail)
            30f + 6f * easedTail
        }
        return -sign * magnitude
    }

    /**
     * Edge-to-edge overlapped horizontal spacing showing 6 wing cards per side:
     * Adjacent cards (`±1`) tuck ~15–20% cleanly behind the center hero card, `±1..±5` sit inside
     * the viewport while `±6` gently bleeds off the outer edges and `±7` waits off-screen.
     */
    fun translationXPx(delta: Float, containerWidthPx: Float, cardWidthPx: Float): Float {
        val a = abs(delta)
        if (a < 0.0001f) return 0f
        val sign = if (delta < 0f) -1f else 1f
        val halfWidth = (containerWidthPx * 0.5f).coerceAtLeast(cardWidthPx * 1.8f)
        val s1 = minOf(halfWidth * 0.395f, cardWidthPx * 0.84f)
        val s2 = minOf(halfWidth * 0.555f, s1 + cardWidthPx * 0.39f)
        val s3 = minOf(halfWidth * 0.700f, s2 + cardWidthPx * 0.34f)
        val s4 = minOf(halfWidth * 0.825f, s3 + cardWidthPx * 0.30f)
        val s5 = minOf(halfWidth * 0.935f, s4 + cardWidthPx * 0.26f)
        val s6 = maxOf(halfWidth * 1.02f, s5 + cardWidthPx * 0.23f)
        val s7 = maxOf(halfWidth * 1.18f, s6 + cardWidthPx * 0.34f)
        val magnitude = when {
            a <= 1f -> a * s1
            a <= 2f -> s1 + (a - 1f) * (s2 - s1)
            a <= 3f -> s2 + (a - 2f) * (s3 - s2)
            a <= 4f -> s3 + (a - 3f) * (s4 - s3)
            a <= 5f -> s4 + (a - 4f) * (s5 - s4)
            a <= 6f -> s5 + (a - 5f) * (s6 - s5)
            a <= 7f -> s6 + (a - 6f) * (s7 - s6)
            else -> s7 + (a - 7f) * (s7 - s6)
        }
        return sign * magnitude
    }

    /**
     * Pixels per single index step for true 1:1 finger-speed touch dragging.
     */
    fun dragPixelsPerCard(containerWidthPx: Float, cardWidthPx: Float): Float =
        translationXPx(1f, containerWidthPx, cardWidthPx).coerceAtLeast(1f)

    /**
     * Strong hero contrast keeping center at `1.30` while tapering 6 wing cards per side:
     * `0 -> 1.30`, `±1 -> 0.68`, `±2 -> 0.56`, `±3 -> 0.46`, `±4 -> 0.38`, `±5 -> 0.31`,
     * `±6 -> 0.25`, `±7+ -> 0.20`.
     */
    fun scale(delta: Float): Float {
        val a = abs(delta)
        return when {
            a <= 1f -> {
                val eased = (1f - cos(a * PI.toFloat())) * 0.5f
                HERO_SCALE - (HERO_SCALE - NEIGHBOR_SCALE) * eased
            }
            a <= 2f -> NEIGHBOR_SCALE - (NEIGHBOR_SCALE - WING_2_SCALE) * (a - 1f)
            a <= 3f -> WING_2_SCALE - (WING_2_SCALE - WING_3_SCALE) * (a - 2f)
            a <= 4f -> WING_3_SCALE - (WING_3_SCALE - WING_4_SCALE) * (a - 3f)
            a <= 5f -> WING_4_SCALE - (WING_4_SCALE - WING_5_SCALE) * (a - 4f)
            a <= 6f -> WING_5_SCALE - (WING_5_SCALE - WING_6_SCALE) * (a - 5f)
            else -> WING_6_SCALE - (WING_6_SCALE - MIN_WING_SCALE) * (a - 6f).coerceIn(0f, 1f)
        }
    }

    /**
     * Every card remains 100% solid opaque (`alpha = 1f`) so overlapping 3D slabs never bleed
     * through one another; depth attenuation is handled strictly by [dimScrimAlpha].
     */
    fun layerAlpha(delta: Float): Float = 1f

    /**
     * Lighter progressive dimming scrim so side wing cards stay colorful and legible
     * while receding cleanly behind the bright centered hero card:
     * `0 -> 0f`, `±1 -> 0.12f`, `±2 -> 0.22f`, `±3 -> 0.32f`, `±4 -> 0.40f`, `±5 -> 0.46f`,
     * `±6+ -> 0.52f`.
     */
    fun dimScrimAlpha(delta: Float): Float {
        val a = abs(delta)
        return when {
            a <= 1f -> a * 0.12f
            a <= 2f -> 0.12f + (a - 1f) * 0.10f
            a <= 3f -> 0.22f + (a - 2f) * 0.10f
            a <= 4f -> 0.32f + (a - 3f) * 0.08f
            a <= 5f -> 0.40f + (a - 4f) * 0.06f
            else -> (0.46f + (a - 5f) * 0.06f).coerceAtMost(0.52f)
        }
    }

    /**
     * Icons stay locked flat at 1.0x scale on their card plane so they angle 1:1 with the card.
     */
    fun artworkZoomScale(delta: Float, reduceMotion: Boolean = false): Float = 1f

    /**
     * Zero parallax drift so every console/folder icon tilts strictly in plane with its card.
     */
    fun artworkParallaxPx(delta: Float, cardWidthPx: Float, reduceMotion: Boolean = false): Float = 0f

    /**
     * Smooth 3D extruded side-wall thickness widening cleanly from `0` at center to `maxThicknessPx`
     * outward (`78%` at `±1`, `100%` by `±3`) in lockstep with card tilt.
     */
    fun slabEdgeThicknessPx(delta: Float, maxThicknessPx: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.01f) return 0f
        val a = abs(delta)
        val t = if (a <= 1f) {
            val eased = (1f - cos(a * PI.toFloat())) * 0.5f
            eased * 0.78f
        } else {
            val tail = ((a - 1f) / 2f).coerceIn(0f, 1f)
            0.78f + 0.22f * (1f - (1f - tail) * (1f - tail))
        }
        return (t * maxThicknessPx).coerceIn(0f, maxThicknessPx)
    }

    fun zIndexFor(delta: Float): Float = -abs(delta)

    fun zIndexFor(index: Int, windowCenterIndex: Int): Float =
        -abs(index - windowCenterIndex).toFloat()
}

/**
 * Pure-Kotlin optical logo normalizer keeping all 55 console logos, custom/RomM logos, and
 * folder wordmarks visually balanced in size inside a fixed-height carousel slot.
 */
object CoverFlowLogoSizing {
    const val SLOT_HEIGHT_DP = 56f
    const val TARGET_CONSOLE_AREA_DP2 = 6600f
    const val CONSOLE_MIN_HEIGHT_DP = 26f
    const val CONSOLE_MAX_HEIGHT_DP = 54f
    const val CONSOLE_MAX_WIDTH_DP = 232f
    const val FOLDER_WORDMARK_HEIGHT_DP = 27f
    const val FOLDER_MAX_WIDTH_DP = 240f

    fun computeBoxDp(aspectRatio: Float, isFolderWordmark: Boolean): Pair<Float, Float> {
        val safeAr = aspectRatio.coerceIn(0.6f, 14f)
        if (isFolderWordmark) {
            val w = (FOLDER_WORDMARK_HEIGHT_DP * safeAr)
            return if (w > FOLDER_MAX_WIDTH_DP) {
                FOLDER_MAX_WIDTH_DP to (FOLDER_MAX_WIDTH_DP / safeAr).coerceAtLeast(18f)
            } else {
                w to FOLDER_WORDMARK_HEIGHT_DP
            }
        }
        var h = sqrt(TARGET_CONSOLE_AREA_DP2 / safeAr).coerceIn(CONSOLE_MIN_HEIGHT_DP, CONSOLE_MAX_HEIGHT_DP)
        var w = h * safeAr
        if (w > CONSOLE_MAX_WIDTH_DP) {
            w = CONSOLE_MAX_WIDTH_DP
            h = (w / safeAr).coerceAtLeast(22f)
        }
        return w to h
    }
}

/**
 * Pure-Kotlin angle-locked vertical pull-down detector for CoverFlow Search.
 * Prevents accidental Search triggers while swiping horizontally across consoles.
 */
object CoverFlowPullSearchMath {
    const val MIN_VERTICAL_RATIO: Float = 1.8f
    const val DEFAULT_THRESHOLD_PX: Float = 110f

    fun isVerticalPullAngle(totalDragX: Float, totalDragY: Float): Boolean {
        if (totalDragY <= 12f) return false
        return totalDragY > abs(totalDragX) * MIN_VERTICAL_RATIO
    }

    fun pullProgress(
        totalDragX: Float,
        totalDragY: Float,
        thresholdPx: Float = DEFAULT_THRESHOLD_PX
    ): Float {
        if (!isVerticalPullAngle(totalDragX, totalDragY)) return 0f
        return (totalDragY / thresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1.25f)
    }

    fun shouldTriggerPullSearch(
        totalDragX: Float,
        totalDragY: Float,
        thresholdPx: Float = DEFAULT_THRESHOLD_PX
    ): Boolean = isVerticalPullAngle(totalDragX, totalDragY) && totalDragY >= thresholdPx
}

private data class CoverFlowCardContent(
    val title: String,
    val compactMetaLine: String,
    val shortLabel: String,
    val logoUrl: String?,
    val photoUrl: String?,
    val consoleId: String?,
    val folderArtKey: String?,
    val silhouette: ConsoleHardwareSilhouette?,
    val style: PlatformVisualStyle
)

private fun gameCountLabel(count: Int): String = if (count == 1) "1 Game" else "$count Games"

private fun resolveCardContent(item: LibraryDeckItem): CoverFlowCardContent = when (item) {
    is LibraryDeckItem.ConsoleDeck -> {
        val console = item.console
        val metaParts = listOfNotNull(
            console.manufacturer.takeIf { it.isNotBlank() },
            console.releaseYear.takeIf { it > 0 }?.toString(),
            gameCountLabel(console.gameCount)
        )
        CoverFlowCardContent(
            title = console.name,
            compactMetaLine = metaParts.joinToString("  •  "),
            shortLabel = console.shortName.ifBlank { console.name },
            logoUrl = console.logoUrl,
            photoUrl = console.photoUrl,
            consoleId = console.id,
            folderArtKey = null,
            silhouette = null,
            style = ConsolePlatformPalette.forConsoleId(console.id)
        )
    }
    is LibraryDeckItem.BuiltInFolder -> {
        val metaParts = listOfNotNull(
            item.kind.subtitle.takeIf { it.isNotBlank() },
            gameCountLabel(item.gameCount)
        )
        CoverFlowCardContent(
            title = item.kind.title,
            compactMetaLine = metaParts.joinToString("  •  "),
            shortLabel = item.kind.badgeText,
            logoUrl = null,
            photoUrl = null,
            consoleId = null,
            folderArtKey = item.kind.paletteKey,
            silhouette = item.kind.silhouette,
            style = ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
        )
    }
    is LibraryDeckItem.CustomCollectionFolder -> {
        CoverFlowCardContent(
            title = item.collection.name,
            compactMetaLine = listOf("Custom Collection", gameCountLabel(item.gameCount)).joinToString("  •  "),
            shortLabel = "LIST",
            logoUrl = null,
            photoUrl = null,
            consoleId = null,
            folderArtKey = "folder_collection",
            silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
            style = ConsolePlatformPalette.forConsoleId("folder_collection")
        )
    }
}

/**
 * 60fps edge-to-edge neat 3D square console carousel:
 * - Solid 100% opaque 3D square boxes with thick perspective-tapered side walls, crisp 1dp
 *   outlines, soft contact shadows under every box, and zero glass sheen.
 * - Smooth ease-out glide with zero bounce on D-pad steps, plus 1:1 finger-speed touch dragging.
 * - Side boxes zoom into hardware artwork (`1.55x`) and smoothly zoom out to full picture (`1.0x`)
 *   in the larger center hero slot.
 * - Official crisp white vector console logo replaces the text title below the box alongside
 *   one compact dot-separated metadata line.
 */
@Composable
fun ConsoleCoverFlowDeck(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    reduceMotion: Boolean,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit = {},
    onPullDownSearch: (() -> Unit)? = null,
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val latestOnVisualCenterChange by rememberUpdatedState(onVisualCenterIndexChange)
    val latestOnPullDownSearch by rememberUpdatedState(onPullDownSearch)
    var pullSearchProgress by remember { mutableFloatStateOf(0f) }
    val safeFocused = focusedIndex.coerceIn(0, items.lastIndex)
    var localTouchIndex by remember { mutableStateOf<Int?>(null) }
    var isTouchDragging by remember { mutableStateOf(false) }
    var pendingFlingVelocity by remember { mutableFloatStateOf(0f) }
    var flingToken by remember { mutableLongStateOf(0L) }
    val latestSafeFocused by rememberUpdatedState(safeFocused)
    val latestLocalTouchIndex by rememberUpdatedState(localTouchIndex)
    val deckPosition = remember { Animatable(safeFocused.toFloat()) }

    // Any D-pad / analog stick update from ViewModel immediately restores controller authority.
    LaunchedEffect(safeFocused, items.size) {
        localTouchIndex = null
        pendingFlingVelocity = 0f
        isTouchDragging = false
        latestOnVisualCenterChange(null)
    }

    val targetIndex = (localTouchIndex ?: safeFocused).coerceIn(0, items.lastIndex)
    val deckEaseOut = remember {
        tween<Float>(
            durationMillis = 360,
            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        )
    }
    val touchSettleSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val decaySpec = remember { exponentialDecay<Float>(frictionMultiplier = 2.6f) }

    LaunchedEffect(targetIndex, flingToken, isTouchDragging, reduceMotion) {
        if (isTouchDragging) return@LaunchedEffect
        val initialVelocity = pendingFlingVelocity
        pendingFlingVelocity = 0f
        if (reduceMotion) {
            deckPosition.snapTo(targetIndex.toFloat())
        } else if (abs(initialVelocity) > 0.1f) {
            deckPosition.animateTo(
                targetValue = targetIndex.toFloat(),
                animationSpec = touchSettleSpring,
                initialVelocity = initialVelocity
            )
        } else {
            deckPosition.animateTo(
                targetValue = targetIndex.toFloat(),
                animationSpec = deckEaseOut
            )
        }
    }

    // Recomputes ONLY when crossing a .5 midpoint — zero per-frame recomposition.
    val windowCenterIndex by remember(items.size) {
        derivedStateOf {
            deckPosition.value.roundToInt().coerceIn(0, items.lastIndex)
        }
    }

    LaunchedEffect(windowCenterIndex, localTouchIndex) {
        latestOnVisualCenterChange(if (localTouchIndex != null) windowCenterIndex else null)
    }

    val cardShape = remember { RoundedCornerShape(3.dp) }
    val cornerRadiusDp = 3.dp

    val pageAccent = LocalPlatformStyle.current.primaryAccent
    val saturationFilters = remember {
        Array<ColorFilter?>(SATURATION_STEPS + 1) { idx ->
            if (idx >= SATURATION_STEPS) {
                null
            } else {
                ColorFilter.colorMatrix(
                    ColorMatrix().apply { setToSaturation(idx.toFloat() / SATURATION_STEPS.toFloat()) }
                )
            }
        }
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val totalWidth = maxWidth
        val totalHeight = maxHeight
        val containerWidthPx = with(density) { totalWidth.toPx() }.coerceAtLeast(1f)
        // Larger hero (~22% bigger, ~280dp on AYN Thor 853x480) sitting slightly above screen center
        val maxHeroByHeight = totalHeight * 0.62f
        val maxHeroByWidth = totalWidth * CoverFlowDeckMath.HERO_MAX_WIDTH_FRACTION
        val heroSide = minOf(maxHeroByHeight, maxHeroByWidth).coerceIn(96.dp, 290.dp)
        val cardSide = heroSide / CoverFlowDeckMath.HERO_SCALE
        val cardWidth = cardSide
        val cardHeight = cardSide
        val cardWidthPx = with(density) { cardWidth.toPx() }.coerceAtLeast(1f)
        val pixelsPerCard = CoverFlowDeckMath.dragPixelsPerCard(containerWidthPx, cardWidthPx)
        val batterySaver = LocalBatterySaver.current
        val visibleRange = CoverFlowDeckMath.renderIndexRange(
            centerIndex = windowCenterIndex,
            itemCount = items.size,
            maxHalfWindow = if (batterySaver) 3 else 4
        )

        // Hero sits slightly above vertical center so the bottom zone comfortably balances logo + metadata
        val stageCenterY = (totalHeight * 0.43f).coerceAtLeast(heroSide * 0.5f + 8.dp)
        val stageCenterYPx = with(density) { stageCenterY.toPx() }
        val totalHeightPx = with(density) { totalHeight.toPx() }
        val heroBottomY = stageCenterY + heroSide * 0.5f
        val metaMidY = (heroBottomY + totalHeight) * 0.5f
        val metaMidYPx = with(density) { metaMidY.toPx() }

        val pullThresholdPx = with(density) { 68.dp.toPx() }
        // Full-bleed edge-to-edge 3D square carousel stage
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(items.size, pixelsPerCard, reduceMotion, pullThresholdPx) {
                    val velocityTracker = VelocityTracker()
                    val touchSlopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDx = 0f
                        var totalDy = 0f
                        var mode = 0 // 0 = undecided, 1 = horizontal CoverFlow, 2 = vertical pull-down search
                        var dragPos = deckPosition.value
                        var finishedHorizontal = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (mode == 1) {
                                        change.consume()
                                        finishedHorizontal = true
                                    } else if (mode == 2) {
                                        change.consume()
                                        if (CoverFlowPullSearchMath.shouldTriggerPullSearch(totalDx, totalDy, pullThresholdPx)) {
                                            latestOnPullDownSearch?.invoke()
                                        }
                                    }
                                    break
                                }
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                if (mode == 0) {
                                    val absX = abs(totalDx)
                                    val absY = abs(totalDy)
                                    if (absX > touchSlopPx && absX >= absY * 0.9f) {
                                        mode = 1
                                        isTouchDragging = true
                                        coroutineScope.launch { deckPosition.stop() }
                                        velocityTracker.resetTracking()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos = (dragPos - totalDx / pixelsPerCard)
                                            .coerceIn(0f, items.lastIndex.toFloat())
                                        val snapPos = dragPos
                                        coroutineScope.launch { deckPosition.snapTo(snapPos) }
                                        change.consume()
                                    } else if (
                                        latestOnPullDownSearch != null &&
                                        totalDy > touchSlopPx * 1.4f &&
                                        CoverFlowPullSearchMath.isVerticalPullAngle(totalDx, totalDy)
                                    ) {
                                        mode = 2
                                        pullSearchProgress = CoverFlowPullSearchMath.pullProgress(totalDx, totalDy, pullThresholdPx)
                                        change.consume()
                                    }
                                } else if (mode == 1) {
                                    if (delta.x != 0f) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos = (dragPos - delta.x / pixelsPerCard)
                                            .coerceIn(0f, items.lastIndex.toFloat())
                                        val snapPos = dragPos
                                        coroutineScope.launch { deckPosition.snapTo(snapPos) }
                                    }
                                } else if (mode == 2) {
                                    change.consume()
                                    pullSearchProgress = CoverFlowPullSearchMath.pullProgress(totalDx, totalDy, pullThresholdPx)
                                }
                            }
                            if (mode == 1 && finishedHorizontal) {
                                val vx = velocityTracker.calculateVelocity().x
                                val indexVelocity = (-vx / pixelsPerCard).coerceIn(-22f, 22f)
                                val landingIdx = decaySpec
                                    .calculateTargetValue(dragPos, indexVelocity)
                                    .roundToInt()
                                    .coerceIn(0, items.lastIndex)
                                pendingFlingVelocity = indexVelocity
                                localTouchIndex = landingIdx
                                flingToken += 1L
                            }
                        } finally {
                            if (mode == 1 && !finishedHorizontal) {
                                pendingFlingVelocity = 0f
                                localTouchIndex = latestLocalTouchIndex ?: latestSafeFocused
                                flingToken += 1L
                            }
                            isTouchDragging = false
                            pullSearchProgress = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            for (index in visibleRange) {
                val item = items[index]
                key(item.id) {
                    val content = remember(item) { resolveCardContent(item) }
                    CoverFlowDeckCard(
                        index = index,
                        deckPositionProvider = { deckPosition.value },
                        reduceMotion = reduceMotion,
                        content = content,
                        pageAccent = pageAccent,
                        saturationFilters = saturationFilters,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        containerWidthPx = containerWidthPx,
                        cardWidthPx = cardWidthPx,
                        verticalOffsetPx = stageCenterYPx - (totalHeightPx * 0.5f),
                        cardShape = cardShape,
                        cornerRadiusDp = cornerRadiusDp,
                        zIndexValue = CoverFlowDeckMath.zIndexFor(index, windowCenterIndex),
                        onClick = {
                            if (index == targetIndex) {
                                onDeckItemClick(index)
                            } else {
                                localTouchIndex = index
                            }
                        },
                        onLongClick = { onDeckItemLongPress(index) }
                    )
                }
            }

            // Subtle angle-locked pull-down Search hint pill before release
            if (pullSearchProgress > 0.12f) {
                val ready = pullSearchProgress >= 1f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = (14.dp + (pullSearchProgress.coerceIn(0f, 1.2f) * 18f).dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (ready) pageAccent.copy(alpha = 0.28f)
                            else Color.Black.copy(alpha = 0.72f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (ready) pageAccent else Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (ready) pageAccent else LauncherColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (ready) "Release to Search" else "Pull down to Search",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (ready) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                    )
                }
            }
        }

        // Focused Center Console Official Logo / Folder Wordmark (optically normalized) + Metadata
        // Centered vertically at the exact midpoint between hero bottom edge and bottom screen edge.
        val activeItem = items.getOrNull(windowCenterIndex) ?: items.getOrNull(targetIndex)
        var displayedMetaItem by remember { mutableStateOf(activeItem) }
        LaunchedEffect(activeItem?.id, reduceMotion, items.size) {
            if (activeItem?.id == displayedMetaItem?.id && activeItem?.gameCount == displayedMetaItem?.gameCount) {
                displayedMetaItem = activeItem
                return@LaunchedEffect
            }
            if (reduceMotion) {
                displayedMetaItem = activeItem
            } else {
                delay(95L)
                displayedMetaItem = activeItem
            }
        }
        val activeMeta = remember(displayedMetaItem) { displayedMetaItem?.let { resolveCardContent(it) } }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = metaMidYPx - (totalHeightPx * 0.5f)
                }
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = activeMeta,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(450)) togetherWith fadeOut(tween(350))
                    }
                },
                contentKey = { Triple(it?.title, it?.consoleId, it?.compactMetaLine) },
                label = "coverFlowFocusedMetadata"
            ) { meta ->
                if (meta != null) {
                    val logoVariant = LocalConsoleLogoVariant.current
                    val bundledConsoleLogoRes = remember(meta.consoleId, logoVariant) {
                        ConsoleBundledArtwork.logoRes(meta.consoleId, logoVariant)
                    }
                    val bundledFolderLogoRes = remember(meta.folderArtKey) {
                        ConsoleBundledArtwork.folderLogoRes(meta.folderArtKey)
                    }
                    val bundledLogoRes = bundledConsoleLogoRes ?: bundledFolderLogoRes
                    val isFolderWordmark = bundledConsoleLogoRes == null && bundledFolderLogoRes != null
                    val customLogoUrl = meta.logoUrl?.takeIf { url ->
                        url.isNotBlank() && (
                            bundledLogoRes == null ||
                                (!url.startsWith("http://", ignoreCase = true) &&
                                    !url.startsWith("https://", ignoreCase = true))
                            )
                    }
                    var loadedAspectRatio by remember(customLogoUrl, bundledLogoRes) {
                        mutableStateOf<Float?>(null)
                    }
                    val customLogoReq = remember(customLogoUrl, context) {
                        customLogoUrl?.let { url ->
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(640, 200)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                    }
                    val bundledLogoReq = remember(bundledLogoRes, context) {
                        bundledLogoRes?.let { resId ->
                            ImageRequest.Builder(context)
                                .data(resId)
                                .size(640, 200)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                    }
                    val activeLogoReq = customLogoReq ?: bundledLogoReq
                    val defaultAr = if (isFolderWordmark) 7.5f else 4.2f
                    val (normWidthDp, normHeightDp) = CoverFlowLogoSizing.computeBoxDp(
                        aspectRatio = loadedAspectRatio ?: defaultAr,
                        isFolderWordmark = isFolderWordmark
                    )
                    val logoColorFilter = remember(
                        logoVariant,
                        isFolderWordmark,
                        customLogoUrl,
                        meta.style.primaryAccent
                    ) {
                        ConsoleBundledArtwork.resolveLogoColorFilter(
                            variant = logoVariant,
                            isFolderWordmark = isFolderWordmark,
                            hasCustomLogo = customLogoUrl != null,
                            accent = meta.style.primaryAccent
                        )
                    }
                    val showDarkInkHalo = remember(meta.consoleId, logoVariant, isFolderWordmark, customLogoUrl) {
                        customLogoUrl == null && (
                            logoVariant == ConsoleLogoVariant.BLACK ||
                                (!isFolderWordmark && ConsoleBundledArtwork.needsDarkInkContrastHalo(meta.consoleId, logoVariant))
                            )
                    }
                    val isFullBlackVariant = customLogoUrl == null && logoVariant == ConsoleLogoVariant.BLACK

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(CoverFlowLogoSizing.SLOT_HEIGHT_DP.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (activeLogoReq != null) {
                                Box(
                                    modifier = if (showDarkInkHalo) {
                                        Modifier.drawBehind {
                                            if (size.width > 1f && size.height > 1f) {
                                                val stretchX = (size.width / size.height).coerceIn(1f, 5.5f)
                                                val baseRadius = size.height * 0.72f
                                                val coreWhiteAlpha = if (isFullBlackVariant) 0.44f else 0.24f
                                                val midWhiteAlpha = if (isFullBlackVariant) 0.22f else 0.11f
                                                val accentAlpha = if (isFullBlackVariant) 0.18f else 0.10f
                                                scale(scaleX = stretchX, scaleY = 1f, pivot = center) {
                                                    drawCircle(
                                                        brush = Brush.radialGradient(
                                                            0.00f to Color.White.copy(alpha = coreWhiteAlpha),
                                                            0.45f to Color.White.copy(alpha = midWhiteAlpha),
                                                            0.76f to meta.style.primaryAccent.copy(alpha = accentAlpha),
                                                            1.00f to Color.Transparent,
                                                            center = Offset(center.x, center.y),
                                                            radius = baseRadius
                                                        ),
                                                        radius = baseRadius,
                                                        center = center
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Modifier
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = activeLogoReq,
                                        contentDescription = meta.title,
                                        contentScale = ContentScale.Fit,
                                        colorFilter = logoColorFilter,
                                        onSuccess = { state ->
                                            val s = state.painter.intrinsicSize
                                            if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                                                loadedAspectRatio = s.width / s.height
                                            }
                                        },
                                        modifier = Modifier.size(width = normWidthDp.dp, height = normHeightDp.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = meta.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = 27.sp,
                                        lineHeight = 29.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = LauncherColors.TextPrimary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = meta.compactMetaLine,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = LauncherColors.TextSecondary.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverFlowDeckCard(
    index: Int,
    deckPositionProvider: () -> Float,
    reduceMotion: Boolean,
    content: CoverFlowCardContent,
    pageAccent: Color,
    saturationFilters: Array<ColorFilter?>,
    cardWidth: Dp,
    cardHeight: Dp,
    containerWidthPx: Float,
    cardWidthPx: Float,
    verticalOffsetPx: Float = 0f,
    cardShape: RoundedCornerShape,
    cornerRadiusDp: Dp,
    zIndexValue: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val style = content.style
    val opaqueBaseColor = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) {
        Color(0xFF0E131F)
    } else {
        Color(0xFF161E30)
    }

    val currentDeckPosition by rememberUpdatedState(deckPositionProvider)
    val satBucket by remember(index) {
        derivedStateOf {
            (CoverFlowDeckMath.colorSaturation(index - currentDeckPosition()) * SATURATION_STEPS.toFloat())
                .roundToInt()
                .coerceIn(0, SATURATION_STEPS)
        }
    }
    val quantizedSat = satBucket.toFloat() / SATURATION_STEPS.toFloat()
    val activeColorFilter = saturationFilters[satBucket]
    val displayPrimaryAccent = remember(style.primaryAccent, quantizedSat) {
        desaturateColor(style.primaryAccent, quantizedSat)
    }
    val displaySecondaryAccent = remember(style.secondaryAccent, quantizedSat) {
        desaturateColor(style.secondaryAccent, quantizedSat)
    }

    val photoRequest = remember(content.photoUrl, context) {
        content.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(420, 420)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
    }
    val bundledArtRes = remember(content.consoleId, content.folderArtKey) {
        ConsoleBundledArtwork.hardwareArtRes(content.consoleId)
            ?: ConsoleBundledArtwork.folderArtRes(content.folderArtKey)
    }
    val bundledArtRequest = remember(bundledArtRes, context) {
        bundledArtRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(420, 420)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val cardBrush = remember(displayPrimaryAccent, displaySecondaryAccent, opaqueBaseColor) {
        Brush.linearGradient(
            0.0f to displayPrimaryAccent.copy(alpha = 0.54f),
            0.52f to displaySecondaryAccent.copy(alpha = 0.30f),
            1.0f to opaqueBaseColor.copy(alpha = 0.92f)
        )
    }
    val photoScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.08f),
            0.60f to Color.Black.copy(alpha = 0.04f),
            1.0f to Color.Black.copy(alpha = 0.34f)
        )
    }
    val sideWallBrush = remember(displayPrimaryAccent) {
        Brush.verticalGradient(
            0.0f to displayPrimaryAccent.copy(alpha = 0.30f),
            0.48f to Color(0xFF1A2233),
            1.0f to Color(0xFF0A0E18)
        )
    }
    val sideWallFillBase = remember { Color(0xFF0E1422) }
    val seamBevelBrush = remember(displayPrimaryAccent) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.16f),
            0.16f to displayPrimaryAccent.copy(alpha = 0.72f),
            0.50f to Color.White.copy(alpha = 0.44f),
            0.86f to displayPrimaryAccent.copy(alpha = 0.32f),
            1.0f to Color.White.copy(alpha = 0.08f)
        )
    }
    val sideWallPath = remember { Path() }
    val sideWallStrokePath = remember { Path() }
    val centerHairlineBrush = remember(displayPrimaryAccent, displaySecondaryAccent) {
        Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.94f),
            0.45f to displayPrimaryAccent.copy(alpha = 0.95f),
            1.0f to displaySecondaryAccent.copy(alpha = 0.82f)
        )
    }
    val bottomEdgeSealBrush = remember(opaqueBaseColor) {
        Brush.verticalGradient(
            0.86f to Color.Transparent,
            1.0f to opaqueBaseColor.copy(alpha = 0.65f)
        )
    }
    val cardDescription = remember(content.title, content.compactMetaLine) {
        listOf(content.title, content.compactMetaLine)
            .filter { it.isNotBlank() }
            .joinToString(", ")
    }

    // Outer layer keeps continuous float zIndex = -abs(delta), horizontal position, scale, and contact shadow.
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val delta = index - currentDeckPosition()
                    val z = CoverFlowDeckMath.zIndexFor(delta) - (if (delta > 0f) 1e-5f else 0f)
                    placeable.place(0, 0, zIndex = z)
                }
            }
            .size(width = cardWidth, height = cardHeight)
            .graphicsLayer {
                val delta = index - currentDeckPosition()
                val s = CoverFlowDeckMath.scale(delta)

                translationX = CoverFlowDeckMath.translationXPx(delta, containerWidthPx, cardWidthPx)
                translationY = verticalOffsetPx
                scaleX = s
                scaleY = s
                alpha = 1f
                compositingStrategy = CompositingStrategy.Auto
                clip = false
            }
            .drawWithCache {
                val floorCenter = Offset(size.width * 0.5f, size.height + 12.dp.toPx())
                val baseRadius = (size.width * 0.48f).coerceAtLeast(1f)
                val contactShadowBrush = Brush.radialGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    center = floorCenter,
                    radius = baseRadius
                )
                val haloCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                val haloRadius = (size.width * 0.86f).coerceAtLeast(1f)
                val heroOuterHaloBrush = Brush.radialGradient(
                    0.0f to displayPrimaryAccent.copy(alpha = 0.55f),
                    0.52f to displaySecondaryAccent.copy(alpha = 0.22f),
                    1.0f to Color.Transparent,
                    center = haloCenter,
                    radius = haloRadius
                )
                onDrawBehind {
                    if (size.width <= 1f || size.height <= 1f) return@onDrawBehind
                    val delta = index - currentDeckPosition()
                    val absDelta = abs(delta)
                    val centerProximity = (1f - absDelta / 0.65f).coerceIn(0f, 1f)

                    // Bright console-colored ambient glow behind the centered hero card
                    if (centerProximity > 0.02f) {
                        drawCircle(
                            brush = heroOuterHaloBrush,
                            alpha = centerProximity * 0.85f,
                            radius = haloRadius,
                            center = haloCenter
                        )
                    }

                    val shadowAlpha = (0.24f + 0.26f * centerProximity).coerceIn(0.24f, 0.50f)
                    val shadowW = size.width * (0.86f + 0.10f * centerProximity)
                    val shadowH = (12.dp + 5.dp * centerProximity).toPx()

                    // Soft neutral black contact shadow hovering underneath every visible 3D box (zero per-frame Brush allocation)
                    drawOval(
                        brush = contactShadowBrush,
                        alpha = shadowAlpha,
                        topLeft = Offset(floorCenter.x - shadowW * 0.5f, floorCenter.y - shadowH * 0.5f),
                        size = Size(shadowW, shadowH)
                    )
                }
            }
    ) {
        // Unclipped 3D-rotated wrapper so the extruded side wall renders cleanly outside the front face.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val delta = index - currentDeckPosition()

                    rotationY = CoverFlowDeckMath.rotationYDegrees(delta, reduceMotion)
                    cameraDistance = 9f * density
                    shadowElevation = 0f
                    shape = cardShape
                    clip = false
                }
                .drawBehind {
                    if (size.width <= 1f || size.height <= 1f) return@drawBehind
                    val delta = index - currentDeckPosition()
                    val absDelta = abs(delta)
                    val edgeThickness = CoverFlowDeckMath.slabEdgeThicknessPx(
                        delta = delta,
                        maxThicknessPx = 11.dp.toPx(),
                        reduceMotion = reduceMotion
                    )
                    if (edgeThickness > 0.35f) {
                        val taperY = (edgeThickness / size.width.coerceAtLeast(1f)) * size.height * 0.32f
                        val isLeftWing = delta < 0f
                        val frontX = if (isLeftWing) 0f else size.width
                        val backX = if (isLeftWing) -edgeThickness else size.width + edgeThickness

                        sideWallPath.reset()
                        sideWallPath.moveTo(frontX, 0f)
                        sideWallPath.lineTo(backX, taperY)
                        sideWallPath.lineTo(backX, size.height - taperY)
                        sideWallPath.lineTo(frontX, size.height)
                        sideWallPath.close()

                        // Solid opaque darker 3D side wall dimmed cohesively with the card face
                        drawPath(path = sideWallPath, color = sideWallFillBase)
                        drawPath(path = sideWallPath, brush = sideWallBrush)
                        val dim = CoverFlowDeckMath.dimScrimAlpha(delta)
                        if (dim > 0.005f) {
                            drawPath(path = sideWallPath, color = Color.Black.copy(alpha = dim))
                        }

                        // Subtle muted outer box contour (top bevel, vertical back spine, bottom bevel)
                        sideWallStrokePath.reset()
                        sideWallStrokePath.moveTo(frontX, 0f)
                        sideWallStrokePath.lineTo(backX, taperY)
                        sideWallStrokePath.lineTo(backX, size.height - taperY)
                        sideWallStrokePath.lineTo(frontX, size.height)
                        val wallOutlineAlpha = (0.34f - absDelta * 0.05f).coerceIn(0.05f, 0.34f)
                        drawPath(
                            path = sideWallStrokePath,
                            color = Color.White.copy(alpha = wallOutlineAlpha),
                            style = Stroke(width = 0.9.dp.toPx(), join = StrokeJoin.Miter)
                        )
                    }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = cardDescription
                }
                .combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            // Hardware-clipped inner face isolating art, bottom seal, dimming scrim, seam bevel, and outlines.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        shape = cardShape
                        clip = true
                    }
                    .background(opaqueBaseColor)
                    .background(cardBrush)
                    .drawWithContent {
                        if (size.width <= 1f || size.height <= 1f) {
                            drawContent()
                            return@drawWithContent
                        }
                        val delta = index - currentDeckPosition()
                        val absDelta = abs(delta)
                        val centerFactor = (1f - absDelta).coerceIn(0f, 1f)
                        val cr = cornerRadiusDp.toPx()

                        drawContent()

                        // Subtle bottom-edge seal eliminating stray glow bleed under 3D rotation
                        drawRect(brush = bottomEdgeSealBrush)

                        // Oversized unrounded dimming scrim inside hardware-clipped face (zero bottom 1px fringe)
                        val dim = CoverFlowDeckMath.dimScrimAlpha(delta)
                        if (dim > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(alpha = dim),
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        // Crisp subtle highlight bevel along the outer corner seam where face meets side wall
                        val edgeThickness = CoverFlowDeckMath.slabEdgeThicknessPx(
                            delta = delta,
                            maxThicknessPx = 11.dp.toPx(),
                            reduceMotion = reduceMotion
                        )
                        if (edgeThickness > 0.35f) {
                            val bevelStrength = (edgeThickness / 8.5.dp.toPx()).coerceIn(0f, 1f) *
                                (1f - dim * 0.72f).coerceIn(0.14f, 1f)
                            val seamX = if (delta < 0f) 0.65.dp.toPx() else size.width - 0.65.dp.toPx()
                            drawLine(
                                brush = seamBevelBrush,
                                start = Offset(seamX, cr),
                                end = Offset(seamX, size.height - cr),
                                strokeWidth = 1.3.dp.toPx(),
                                alpha = bevelStrength
                            )
                        }

                        // Crisp 1dp square perimeter box outline with subtle console-color warmth
                        val outlineAlpha = (0.50f - absDelta * 0.055f).coerceIn(0.14f, 0.50f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = outlineAlpha),
                            cornerRadius = CornerRadius(cr),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Luminous 1.75dp bright console-accent hairline on the focused center square
                        if (centerFactor > 0.02f) {
                            drawRoundRect(
                                brush = centerHairlineBrush,
                                alpha = centerFactor,
                                cornerRadius = CornerRadius(cr),
                                style = Stroke(width = 1.75.dp.toPx())
                            )
                        }
                    }
            ) {
                // Icons sit locked flat on their card plane so they angle 1:1 with the 3D card.
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoRequest != null) {
                        AsyncImage(
                            model = photoRequest,
                            contentDescription = content.title,
                            contentScale = ContentScale.Crop,
                            colorFilter = activeColorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(photoScrim)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithCache {
                                    val accentGlow = Brush.radialGradient(
                                        0.0f to displayPrimaryAccent.copy(alpha = 0.54f),
                                        0.55f to displaySecondaryAccent.copy(alpha = 0.24f),
                                        1.0f to Color.Transparent,
                                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                                        radius = (size.width * 0.68f).coerceAtLeast(1f)
                                    )
                                    onDrawBehind {
                                        if (size.width > 1f && size.height > 1f) {
                                            drawRect(brush = accentGlow)
                                        }
                                    }
                                }
                        )
                        if (bundledArtRequest != null) {
                            AsyncImage(
                                model = bundledArtRequest,
                                contentDescription = content.title,
                                contentScale = ContentScale.Fit,
                                colorFilter = activeColorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = cardWidth * 0.15f, vertical = cardHeight * 0.15f)
                            )
                        } else {
                            val emblemModifier = Modifier
                                .size(width = cardWidth * 0.64f, height = cardHeight * 0.46f)
                            if (content.consoleId != null) {
                                ConsoleHardwareEmblem(
                                    consoleId = content.consoleId,
                                    primaryAccent = displayPrimaryAccent,
                                    secondaryAccent = displaySecondaryAccent,
                                    strokeAlpha = 0.94f,
                                    modifier = emblemModifier
                                )
                            } else if (content.silhouette != null) {
                                ConsoleSilhouetteEmblem(
                                    silhouette = content.silhouette,
                                    primaryAccent = displayPrimaryAccent,
                                    secondaryAccent = displaySecondaryAccent,
                                    strokeAlpha = 0.94f,
                                    modifier = emblemModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
