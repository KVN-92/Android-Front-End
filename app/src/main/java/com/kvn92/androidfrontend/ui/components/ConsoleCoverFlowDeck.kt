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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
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
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

private const val SATURATION_STEPS = 32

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
    const val VISIBLE_HALF_WINDOW = 5
    const val CARD_ASPECT_RATIO = 1f
    const val HERO_SCALE = 1.24f
    const val NEIGHBOR_SCALE = 0.63f
    const val WING_2_SCALE = 0.50f
    const val WING_3_SCALE = 0.39f
    const val WING_4_SCALE = 0.30f
    const val MIN_WING_SCALE = 0.22f
    const val HERO_MAX_WIDTH_FRACTION = 0.27f
    const val SIDE_ARTWORK_ZOOM = 1.55f

    fun visibleIndexRange(centerIndex: Int, itemCount: Int): IntRange {
        if (itemCount <= 0) return IntRange.EMPTY
        val safeCenter = centerIndex.coerceIn(0, itemCount - 1)
        val start = (safeCenter - VISIBLE_HALF_WINDOW).coerceAtLeast(0)
        val end = (safeCenter + VISIBLE_HALF_WINDOW).coerceAtMost(itemCount - 1)
        return start..end
    }

    /**
     * Smooth monochrome-to-color bloom curve:
     * `0.0` for all unfocused cards (`|delta| >= 1`), `0.5` at `±0.5`, `1.0` dead-center.
     */
    fun colorSaturation(delta: Float): Float {
        val t = abs(delta).coerceIn(0f, 1f)
        return ((1f + cos(t * PI.toFloat())) * 0.5f).coerceIn(0f, 1f)
    }

    /**
     * Concave curved 3D tilt:
     * - Left wing (`delta < 0`): positive `rotationY` (`+28° -> +34°`), outer-left edge closer.
     * - Center (`delta == 0`): `0°`, facing straight forward.
     * - Right wing (`delta > 0`): negative `rotationY` (`-28° -> -34°`), outer-right edge closer.
     */
    fun rotationYDegrees(delta: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.0001f) return 0f
        val a = abs(delta)
        val sign = if (delta < 0f) -1f else 1f
        val firstStep = a.coerceAtMost(1f)
        val extra = (a - 1f).coerceAtLeast(0f).coerceAtMost(3f)
        val magnitude = ((firstStep * 28f) + (extra * 2f)).coerceAtMost(34f)
        return -sign * magnitude
    }

    /**
     * Edge-to-edge overlapped horizontal spacing so 4 smaller wing boxes sit cleanly inside
     * each half of the viewport (`9` total visible boxes) while slot `±5` waits just off-screen.
     */
    fun translationXPx(delta: Float, containerWidthPx: Float, cardWidthPx: Float): Float {
        val a = abs(delta)
        if (a < 0.0001f) return 0f
        val sign = if (delta < 0f) -1f else 1f
        val halfWidth = (containerWidthPx * 0.5f).coerceAtLeast(cardWidthPx * 1.6f)
        val s1 = minOf(halfWidth * 0.345f, cardWidthPx * 0.80f)
        val s2 = minOf(halfWidth * 0.535f, s1 + cardWidthPx * 0.43f)
        val s3 = minOf(halfWidth * 0.700f, s2 + cardWidthPx * 0.35f)
        val s4 = minOf(halfWidth * 0.845f, s3 + cardWidthPx * 0.29f)
        val s5 = maxOf(halfWidth * 1.10f, s4 + cardWidthPx * 0.50f)
        val magnitude = when {
            a <= 1f -> a * s1
            a <= 2f -> s1 + (a - 1f) * (s2 - s1)
            a <= 3f -> s2 + (a - 2f) * (s3 - s2)
            a <= 4f -> s3 + (a - 3f) * (s4 - s3)
            a <= 5f -> s4 + (a - 4f) * (s5 - s4)
            else -> s5 + (a - 5f) * (s5 - s4)
        }
        return sign * magnitude
    }

    /**
     * Pixels per single index step for true 1:1 finger-speed touch dragging.
     */
    fun dragPixelsPerCard(containerWidthPx: Float, cardWidthPx: Float): Float =
        translationXPx(1f, containerWidthPx, cardWidthPx).coerceAtLeast(1f)

    /**
     * Strong hero contrast keeping center at `1.24` while tapering smaller wing cards:
     * `0 -> 1.24`, `±1 -> 0.63`, `±2 -> 0.50`, `±3 -> 0.39`, `±4 -> 0.30`, `±5+ -> 0.22`.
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
            else -> WING_4_SCALE - (WING_4_SCALE - MIN_WING_SCALE) * (a - 4f).coerceIn(0f, 1f)
        }
    }

    /**
     * Every card stays 100% solid opaque so artwork never bleeds through to cards behind.
     */
    fun layerAlpha(delta: Float): Float = 1f

    /**
     * Progressive black overlay scrim dimming receding 3D wing boxes:
     * `0 -> 0f`, `±1 -> 0.22f`, `±2 -> 0.42f`, `±3 -> 0.60f`, `±4 -> 0.76f`, ramping up to `0.86f`.
     */
    fun dimScrimAlpha(delta: Float): Float {
        val a = abs(delta)
        return when {
            a <= 1f -> a * 0.22f
            a <= 2f -> 0.22f + (a - 1f) * 0.20f
            a <= 3f -> 0.42f + (a - 2f) * 0.18f
            a <= 4f -> 0.60f + (a - 3f) * 0.16f
            else -> (0.76f + (a - 4f) * 0.10f).coerceAtMost(0.86f)
        }
    }

    /**
     * Side boxes show bold macro zoomed-in artwork (`1.55x`), smoothly zooming out
     * to reveal the full picture (`1.0x`) as the box arrives in the center hero slot.
     */
    fun artworkZoomScale(delta: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion) return 1f
        val t = abs(delta).coerceIn(0f, 1f)
        val eased = (1f - cos(t * PI.toFloat())) * 0.5f
        return 1f + (SIDE_ARTWORK_ZOOM - 1f) * eased
    }

    /**
     * Subtle inner shadow-box parallax shifting hardware art relative to its backing square.
     */
    fun artworkParallaxPx(delta: Float, cardWidthPx: Float, reduceMotion: Boolean = false): Float =
        if (reduceMotion) 0f else delta.coerceIn(-2f, 2f) * cardWidthPx * 0.085f

    /**
     * Thick 3D extruded side-wall width widening quickly as boxes rotate off center:
     * `0` at center, `78%` of max thickness at `±1`, `100%` by `±2`.
     */
    fun slabEdgeThicknessPx(delta: Float, maxThicknessPx: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.02f) return 0f
        val a = abs(delta)
        val t = if (a <= 1f) a * 0.78f else (0.78f + ((a - 1f).coerceAtMost(1f) * 0.22f))
        return (t * maxThicknessPx).coerceIn(0f, maxThicknessPx)
    }

    fun zIndexFor(index: Int, windowCenterIndex: Int): Float =
        -abs(index - windowCenterIndex).toFloat()
}

private data class CoverFlowCardContent(
    val title: String,
    val compactMetaLine: String,
    val shortLabel: String,
    val logoUrl: String?,
    val photoUrl: String?,
    val consoleId: String?,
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
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val latestOnVisualCenterChange by rememberUpdatedState(onVisualCenterIndexChange)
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
            durationMillis = 380,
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
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Full-width edge-to-edge 3D square carousel stage
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val cardSide = ((maxHeight - 12.dp) / CoverFlowDeckMath.HERO_SCALE)
                .coerceIn(72.dp, 240.dp)
                .coerceAtMost((maxWidth * CoverFlowDeckMath.HERO_MAX_WIDTH_FRACTION) / CoverFlowDeckMath.HERO_SCALE)
            val cardWidth = cardSide
            val cardHeight = cardSide
            val cardWidthPx = with(density) { cardWidth.toPx() }.coerceAtLeast(1f)
            val heroPx = cardWidthPx * CoverFlowDeckMath.HERO_SCALE
            val pixelsPerCard = CoverFlowDeckMath.dragPixelsPerCard(containerWidthPx, cardWidthPx)
            val visibleRange = CoverFlowDeckMath.visibleIndexRange(windowCenterIndex, items.size)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(items.size, pixelsPerCard, reduceMotion) {
                        val velocityTracker = VelocityTracker()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var initialOverSlop = 0f
                            val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                change.consume()
                                initialOverSlop = over
                            } ?: return@awaitEachGesture

                            var finishedDrag = false
                            var dragPos = deckPosition.value
                            try {
                                isTouchDragging = true
                                coroutineScope.launch { deckPosition.stop() }
                                velocityTracker.resetTracking()
                                velocityTracker.addPosition(dragStart.uptimeMillis, dragStart.position)
                                if (initialOverSlop != 0f) {
                                    dragPos = (dragPos - initialOverSlop / pixelsPerCard)
                                        .coerceIn(0f, items.lastIndex.toFloat())
                                    val snapPos = dragPos
                                    coroutineScope.launch { deckPosition.snapTo(snapPos) }
                                }
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == dragStart.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        finishedDrag = true
                                        break
                                    }
                                    val dx = change.positionChange().x
                                    if (dx != 0f) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos = (dragPos - dx / pixelsPerCard)
                                            .coerceIn(0f, items.lastIndex.toFloat())
                                        val snapPos = dragPos
                                        coroutineScope.launch { deckPosition.snapTo(snapPos) }
                                    }
                                }
                                if (finishedDrag) {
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
                                if (!finishedDrag) {
                                    pendingFlingVelocity = 0f
                                    localTouchIndex = latestLocalTouchIndex ?: latestSafeFocused
                                    flingToken += 1L
                                }
                                isTouchDragging = false
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // Overhead stage spotlight beam + illuminated floor pool strictly behind the cards
                val beamPath = remember { Path() }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(-10f)
                ) {
                    if (size.width <= 1f || size.height <= 1f) return@Canvas
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val floorY = (h * 0.5f + heroPx * 0.5f + 10.dp.toPx()).coerceAtMost(h)
                    val topHalfW = heroPx * 0.30f
                    val botHalfW = heroPx * 0.88f

                    // Outer soft conical stage beam
                    beamPath.reset()
                    beamPath.moveTo(cx - topHalfW * 1.15f, 0f)
                    beamPath.lineTo(cx + topHalfW * 1.15f, 0f)
                    beamPath.lineTo(cx + botHalfW * 1.10f, floorY + 12.dp.toPx())
                    beamPath.lineTo(cx - botHalfW * 1.10f, floorY + 12.dp.toPx())
                    beamPath.close()
                    drawPath(
                        path = beamPath,
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.14f),
                            0.35f to pageAccent.copy(alpha = 0.08f),
                            0.78f to Color.White.copy(alpha = 0.06f),
                            1.0f to Color.Transparent
                        )
                    )

                    // Inner crisp spotlight core
                    beamPath.reset()
                    beamPath.moveTo(cx - topHalfW * 0.62f, 0f)
                    beamPath.lineTo(cx + topHalfW * 0.62f, 0f)
                    beamPath.lineTo(cx + botHalfW * 0.64f, floorY)
                    beamPath.lineTo(cx - botHalfW * 0.64f, floorY)
                    beamPath.close()
                    drawPath(
                        path = beamPath,
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.13f),
                            0.42f to Color.White.copy(alpha = 0.07f),
                            1.0f to Color.Transparent
                        )
                    )

                    // Illuminated radial halo directly behind the center hero card
                    val haloRadius = (heroPx * 0.92f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.11f),
                                pageAccent.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(cx, h * 0.5f),
                            radius = haloRadius
                        ),
                        center = Offset(cx, h * 0.5f),
                        radius = haloRadius
                    )

                    // Bright elliptical floor spotlight pool beneath the center hero card
                    val poolW = (heroPx * 1.32f).coerceAtLeast(2f)
                    val poolH = 30.dp.toPx()
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f),
                                pageAccent.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(cx, floorY),
                            radius = (poolW * 0.5f).coerceAtLeast(1f)
                        ),
                        topLeft = Offset(cx - poolW * 0.5f, floorY - poolH * 0.5f),
                        size = Size(poolW, poolH)
                    )
                }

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
                            cardShape = cardShape,
                            cornerRadiusDp = cornerRadiusDp,
                            zIndexValue = CoverFlowDeckMath.zIndexFor(index, windowCenterIndex),
                            onClick = {
                                if (index == targetIndex) {
                                    onDeckItemClick(index)
                                } else {
                                    localTouchIndex = index
                                }
                            }
                        )
                    }
                }
            }
        }

        // Focused Center Console Official Logo (~1.7x larger) + Single Compact Metadata Line (debounced slow fade)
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
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 10.dp),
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
                    val bundledLogoRes = remember(meta.consoleId) {
                        ConsoleBundledArtwork.logoRes(meta.consoleId)
                    }
                    val customLogoUrl = meta.logoUrl?.takeIf { url ->
                        url.isNotBlank() && (
                            bundledLogoRes == null ||
                                (!url.startsWith("http://", ignoreCase = true) &&
                                    !url.startsWith("https://", ignoreCase = true))
                            )
                    }
                    val customLogoReq = remember(customLogoUrl, context) {
                        customLogoUrl?.let { url ->
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(820, 260)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                    }
                    val bundledLogoReq = remember(bundledLogoRes, context) {
                        bundledLogoRes?.let { resId ->
                            ImageRequest.Builder(context)
                                .data(resId)
                                .size(820, 260)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                    }
                    val activeLogoReq = customLogoReq ?: bundledLogoReq

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (activeLogoReq != null) {
                                AsyncImage(
                                    model = activeLogoReq,
                                    contentDescription = meta.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .widthIn(max = 340.dp)
                                        .height(50.dp)
                                )
                            } else {
                                Text(
                                    text = meta.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = 30.sp,
                                        lineHeight = 34.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.2).sp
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
    cardShape: RoundedCornerShape,
    cornerRadiusDp: Dp,
    zIndexValue: Float,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val style = content.style
    val opaqueBaseColor = if (theme.pack == ConsoleThemePack.OLED_PITCH_BLACK) {
        Color(0xFF0A0D14)
    } else {
        Color(0xFF111622)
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
                .size(560, 560)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val bundledArtRes = remember(content.consoleId) {
        ConsoleBundledArtwork.hardwareArtRes(content.consoleId)
    }
    val bundledArtRequest = remember(bundledArtRes, context) {
        bundledArtRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(560, 560)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val cardBrush = remember(displayPrimaryAccent, opaqueBaseColor) {
        Brush.verticalGradient(
            0.0f to displayPrimaryAccent.copy(alpha = 0.22f),
            0.46f to opaqueBaseColor,
            1.0f to opaqueBaseColor
        )
    }
    val photoScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.14f),
            0.60f to Color.Black.copy(alpha = 0.08f),
            1.0f to Color.Black.copy(alpha = 0.42f)
        )
    }
    val sideWallBrush = remember {
        Brush.verticalGradient(
            0.0f to Color(0xFF141923),
            0.48f to Color(0xFF19202D),
            0.54f to Color(0xFF232B3A),
            1.0f to Color(0xFF0A0E16)
        )
    }
    val sideWallFillBase = remember { Color(0xFF121721) }
    val sideWallPath = remember { Path() }
    val sideWallStrokePath = remember { Path() }
    val centerHairlineBrush = remember(pageAccent) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.82f),
            0.50f to pageAccent.copy(alpha = 0.68f),
            1.0f to Color.White.copy(alpha = 0.38f)
        )
    }
    val bottomEdgeSealBrush = remember(opaqueBaseColor) {
        Brush.verticalGradient(
            0.84f to Color.Transparent,
            1.0f to opaqueBaseColor.copy(alpha = 0.88f)
        )
    }
    val cardDescription = remember(content.title, content.compactMetaLine) {
        listOf(content.title, content.compactMetaLine)
            .filter { it.isNotBlank() }
            .joinToString(", ")
    }

    // Outer layer keeps horizontal position, scale, and neutral black elliptical contact shadow beneath every box.
    Box(
        modifier = Modifier
            .zIndex(zIndexValue)
            .size(width = cardWidth, height = cardHeight)
            .graphicsLayer {
                val delta = index - currentDeckPosition()
                val s = CoverFlowDeckMath.scale(delta)

                translationX = CoverFlowDeckMath.translationXPx(delta, containerWidthPx, cardWidthPx)
                translationY = 0f
                scaleX = s
                scaleY = s
                alpha = CoverFlowDeckMath.layerAlpha(delta)
                clip = false
            }
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val delta = index - currentDeckPosition()
                val absDelta = abs(delta)
                val centerProximity = (1f - absDelta / 0.55f).coerceIn(0f, 1f)
                val shadowAlpha = (0.24f + 0.26f * centerProximity).coerceIn(0.24f, 0.50f)
                val floorCenter = Offset(size.width * 0.5f, size.height + 12.dp.toPx())
                val shadowW = size.width * (0.86f + 0.10f * centerProximity)
                val shadowH = (12.dp + 5.dp * centerProximity).toPx()

                // Soft neutral black contact shadow hovering underneath every visible 3D box (zero color bleed)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = shadowAlpha),
                            Color.Transparent
                        ),
                        center = floorCenter,
                        radius = (shadowW * 0.5f).coerceAtLeast(1f)
                    ),
                    topLeft = Offset(floorCenter.x - shadowW * 0.5f, floorCenter.y - shadowH * 0.5f),
                    size = Size(shadowW, shadowH)
                )
            }
    ) {
        // Unclipped 3D-rotated wrapper so the extruded side wall renders cleanly outside the front face.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val delta = index - currentDeckPosition()
                    val absDelta = abs(delta)
                    val centerProximity = (1f - absDelta / 0.38f).coerceIn(0f, 1f)

                    rotationY = CoverFlowDeckMath.rotationYDegrees(delta, reduceMotion)
                    cameraDistance = 9f * density
                    shadowElevation = if (centerProximity > 0f) 16.dp.toPx() * centerProximity else 0f
                    shape = cardShape
                    clip = false
                    spotShadowColor = Color.Black.copy(alpha = 0.72f)
                    ambientShadowColor = Color.Black.copy(alpha = 0.48f)
                }
                .drawBehind {
                    if (size.width <= 1f || size.height <= 1f) return@drawBehind
                    val delta = index - currentDeckPosition()
                    val absDelta = abs(delta)
                    val edgeThickness = CoverFlowDeckMath.slabEdgeThicknessPx(
                        delta = delta,
                        maxThicknessPx = 16.dp.toPx(),
                        reduceMotion = reduceMotion
                    )
                    if (edgeThickness > 0.4f) {
                        val taperY = (edgeThickness / size.width.coerceAtLeast(1f)) * size.height * 0.34f
                        val isLeftWing = delta < 0f
                        val frontX = if (isLeftWing) 0f else size.width
                        val backX = if (isLeftWing) -edgeThickness else size.width + edgeThickness

                        sideWallPath.reset()
                        sideWallPath.moveTo(frontX, 0f)
                        sideWallPath.lineTo(backX, taperY)
                        sideWallPath.lineTo(backX, size.height - taperY)
                        sideWallPath.lineTo(frontX, size.height)
                        sideWallPath.close()

                        // Solid opaque neutral graphite 3D side wall dimmed cohesively with the card face
                        drawPath(path = sideWallPath, color = sideWallFillBase)
                        drawPath(path = sideWallPath, brush = sideWallBrush)
                        val dim = CoverFlowDeckMath.dimScrimAlpha(delta)
                        if (dim > 0.005f) {
                            drawPath(path = sideWallPath, color = Color.Black.copy(alpha = dim))
                        }

                        // Crisp 1dp mitered outer box outline (top bevel, vertical back spine, bottom bevel)
                        sideWallStrokePath.reset()
                        sideWallStrokePath.moveTo(frontX, 0f)
                        sideWallStrokePath.lineTo(backX, taperY)
                        sideWallStrokePath.lineTo(backX, size.height - taperY)
                        sideWallStrokePath.lineTo(frontX, size.height)
                        val wallOutlineAlpha = (0.56f - absDelta * 0.095f).coerceIn(0.14f, 0.56f)
                        drawPath(
                            path = sideWallStrokePath,
                            color = Color.White.copy(alpha = wallOutlineAlpha),
                            style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Miter)
                        )
                    }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = cardDescription
                }
                .consoleClickable(onClick = onClick)
        ) {
            // Hardware-clipped inner face isolating art, bottom seal, dimming scrim, and outlines.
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

                        // Overhead spotlight kiss on the hero center card
                        if (centerFactor > 0.02f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = 0.09f * centerFactor),
                                    0.36f to Color.Transparent
                                )
                            )
                        }

                        // Oversized unrounded dimming scrim inside hardware-clipped face (zero bottom 1px fringe)
                        val dim = CoverFlowDeckMath.dimScrimAlpha(delta)
                        if (dim > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(alpha = dim),
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        // Crisp 1dp square perimeter box outline on every box
                        val outlineAlpha = (0.46f - absDelta * 0.08f).coerceIn(0.12f, 0.46f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = outlineAlpha),
                            cornerRadius = CornerRadius(cr),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Crisp 1.15dp bright translucent white-to-page-accent hairline on the focused center square
                        if (centerFactor > 0.02f) {
                            drawRoundRect(
                                brush = centerHairlineBrush,
                                alpha = centerFactor,
                                cornerRadius = CornerRadius(cr),
                                style = Stroke(width = 1.15.dp.toPx())
                            )
                        }
                    }
            ) {
                // Inner parallax + macro zoom-in (wings: 1.55x) -> zoom-out (center: 1.0x) artwork layer
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val delta = index - currentDeckPosition()
                            val zoom = CoverFlowDeckMath.artworkZoomScale(delta, reduceMotion)
                            scaleX = zoom
                            scaleY = zoom
                            translationX = CoverFlowDeckMath.artworkParallaxPx(delta, cardWidthPx, reduceMotion)
                        },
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
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (size.width <= 1f || size.height <= 1f) return@Canvas
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        displayPrimaryAccent.copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.48f),
                                    radius = (size.width * 0.50f).coerceAtLeast(1f)
                                )
                            )
                        }
                        if (bundledArtRequest != null) {
                            AsyncImage(
                                model = bundledArtRequest,
                                contentDescription = content.title,
                                contentScale = ContentScale.Fit,
                                colorFilter = activeColorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = cardWidth * 0.08f, vertical = cardHeight * 0.08f)
                            )
                        } else {
                            val emblemModifier = Modifier
                                .size(width = cardWidth * 0.72f, height = cardHeight * 0.52f)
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
