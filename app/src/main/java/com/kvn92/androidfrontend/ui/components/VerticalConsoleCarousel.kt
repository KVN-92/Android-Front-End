package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Visible item entry emitted by [VerticalCarouselMath.visibleSlots].
 */
data class VerticalCarouselSlot(
    val index: Int,
    val offset: Float
)

/**
 * Pure-Kotlin geometry, circular wrap-around, thick 3D slab extrusion, X-axis tilt, scale,
 * opacity, and shade scrim math for the Vertical 3D Console Carousel (±4 cards = 9 visible cards).
 * Zero Android/Compose dependencies for direct JVM unit testing.
 */
object VerticalCarouselMath {
    const val CARD_ASPECT_RATIO = 16f / 10f
    const val MAX_VISIBLE_OFFSET = 4
    const val MAX_ROTATION_X_DEGREES = 38f
    const val ROTATION_X_PER_OFFSET = 22f
    const val MAX_SLAB_THICKNESS_DP = 13f

    fun wrapIndex(index: Int, count: Int): Int {
        if (count <= 0) return 0
        val mod = index % count
        return if (mod < 0) mod + count else mod
    }

    /**
     * Infinite wrap-around step for D-Pad Up/Down and shoulder quick-jumps.
     */
    fun stepIndex(currentIndex: Int, delta: Int, count: Int): Int {
        if (count <= 1) return 0
        return wrapIndex(wrapIndex(currentIndex, count) + delta, count)
    }

    /**
     * Signed shortest circular offset from [visualPosition] to [itemIndex] in `[-count/2, +count/2]`.
     * Negative values sit above center; positive values sit below center.
     */
    fun shortestCircularOffset(itemIndex: Int, visualPosition: Float, count: Int): Float {
        if (count <= 1) return 0f
        val safeItem = wrapIndex(itemIndex, count).toFloat()
        val rawMod = visualPosition % count.toFloat()
        val wrappedPos = if (rawMod < 0f) rawMod + count.toFloat() else rawMod
        var offset = safeItem - wrappedPos
        val half = count * 0.5f
        if (offset > half) offset -= count.toFloat()
        if (offset < -half) offset += count.toFloat()
        return offset
    }

    /**
     * Returns unique visible item slots within ±[maxHalfWindow] (default ±4 = 9 cards) around
     * [visualPosition], preventing duplicate cards when [count] <= 2 * maxHalfWindow + 1.
     */
    fun visibleSlots(
        visualPosition: Float,
        count: Int,
        maxHalfWindow: Int = MAX_VISIBLE_OFFSET
    ): List<VerticalCarouselSlot> {
        if (count <= 0) return emptyList()
        val window = maxHalfWindow.coerceIn(1, MAX_VISIBLE_OFFSET)
        val cutoff = window.toFloat() + 0.65f
        if (count <= window * 2 + 1) {
            val result = ArrayList<VerticalCarouselSlot>(count)
            for (i in 0 until count) {
                val offset = shortestCircularOffset(i, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    result += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return result
        }
        val center = wrapIndex(visualPosition.roundToInt(), count)
        val seen = HashSet<Int>(window * 2 + 1)
        val result = ArrayList<VerticalCarouselSlot>(window * 2 + 1)
        for (delta in -window..window) {
            val idx = wrapIndex(center + delta, count)
            if (seen.add(idx)) {
                val offset = shortestCircularOffset(idx, visualPosition, count)
                if (abs(offset) <= cutoff) {
                    result += VerticalCarouselSlot(index = idx, offset = offset)
                }
            }
        }
        return result
    }

    /**
     * Base 1-step vertical distance in pixels, tuned so all 4 upper and 4 lower cards remain
     * visibly stacked within compact handheld stages as well as roomy tablet screens.
     */
    fun stepYPx(stageHeightPx: Float, cardHeightPx: Float): Float {
        val safeStage = stageHeightPx.coerceAtLeast(1f)
        val safeCard = cardHeightPx.coerceAtLeast(1f)
        val byStage = safeStage * 0.165f
        return byStage.coerceIn(safeCard * 0.36f, safeCard * 0.54f)
    }

    /**
     * Progressive vertical tuck curve so outer cards (±3, ±4) compress gracefully like physical
     * stacked slabs rather than getting clipped off the top/bottom of compact handheld screens:
     * `|0| -> 0.00`, `|1| -> 1.00`, `|2| -> 1.72`, `|3| -> 2.28`, `|4| -> 2.70` (in `stepYPx` units).
     */
    fun translationYPx(offset: Float, stepYPx: Float): Float {
        val a = abs(offset)
        if (a < 0.0001f) return 0f
        val sign = if (offset < 0f) -1f else 1f
        val units = when {
            a <= 1f -> a * 1.00f
            a <= 2f -> 1.00f + (a - 1f) * 0.72f
            a <= 3f -> 1.72f + (a - 2f) * 0.56f
            a <= 4f -> 2.28f + (a - 3f) * 0.42f
            else -> 2.70f + (a - 4f) * 0.34f
        }
        return sign * units * stepYPx
    }

    /**
     * 3D drum tilt along X-axis clamped to ±38° (`0°` when [reduceMotion] is true).
     * Positive Compose rotationX tilts the top edge back (upper cards), negative tilts the bottom
     * edge back (lower cards), matching a curved vertical 3D coverflow wheel.
     */
    fun rotationXDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(offset) < 0.0001f) return 0f
        return (-offset * ROTATION_X_PER_OFFSET).coerceIn(-MAX_ROTATION_X_DEGREES, MAX_ROTATION_X_DEGREES)
    }

    /**
     * Smooth 3D extruded slab thickness in pixels widening organically as cards tilt away from
     * center (`0` at center, `76%` at ±1, `92%` at ±2, `100%` by ±3..±4; `0` when [reduceMotion]).
     */
    fun slabThicknessPx(
        offset: Float,
        maxThicknessPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion || abs(offset) < 0.01f || maxThicknessPx <= 0f) return 0f
        val a = abs(offset)
        val fraction = when {
            a <= 1f -> {
                val eased = (1f - cos(a * PI.toFloat())) * 0.5f
                eased * 0.76f
            }
            a <= 2f -> 0.76f + (a - 1f) * 0.16f
            else -> (0.92f + ((a - 2f).coerceIn(0f, 1f)) * 0.08f).coerceAtMost(1f)
        }
        return (fraction * maxThicknessPx).coerceIn(0f, maxThicknessPx)
    }

    /**
     * Smooth depth scale taper across ±4 slots:
     * `0 -> 1.00`, `±1 -> 0.89`, `±2 -> 0.79`, `±3 -> 0.70`, `±4 -> 0.62`.
     */
    fun scale(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> 1.00f - a * 0.11f
            a <= 2f -> 0.89f - (a - 1f) * 0.10f
            a <= 3f -> 0.79f - (a - 2f) * 0.09f
            a <= 4f -> 0.70f - (a - 3f) * 0.08f
            else -> (0.62f - (a - 4f) * 0.06f).coerceAtLeast(0.54f)
        }
    }

    /**
     * Solid-slab opacity across ±4 slots so thick rounded 3D cards stay crisp without ghosting:
     * `0 -> 1.00`, `±1 -> 0.96`, `±2 -> 0.90`, `±3 -> 0.82`, `±4 -> 0.72`.
     */
    fun layerAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> 1.00f - a * 0.04f
            a <= 2f -> 0.96f - (a - 1f) * 0.06f
            a <= 3f -> 0.90f - (a - 2f) * 0.08f
            a <= 4f -> 0.82f - (a - 3f) * 0.10f
            else -> (0.72f - (a - 4f) * 0.18f).coerceIn(0f, 1f)
        }
    }

    /**
     * Progressive dark depth scrim across ±4 slots:
     * `0 -> 0.00`, `±1 -> 0.18`, `±2 -> 0.34`, `±3 -> 0.46`, `±4 -> 0.56`.
     */
    fun shadeScrimAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> a * 0.18f
            a <= 2f -> 0.18f + (a - 1f) * 0.16f
            a <= 3f -> 0.34f + (a - 2f) * 0.12f
            a <= 4f -> 0.46f + (a - 3f) * 0.10f
            else -> 0.56f
        }.coerceIn(0f, 0.56f)
    }

    fun zIndexFor(offset: Float): Float = 100f - abs(offset) * 10f
}

private data class VerticalCardContent(
    val id: String,
    val title: String,
    val shortName: String,
    val photoUrl: String?,
    val consoleId: String?,
    val folderArtKey: String?,
    val silhouette: ConsoleHardwareSilhouette?,
    val style: PlatformVisualStyle
)

private fun resolveVerticalCardContent(item: LibraryDeckItem): VerticalCardContent = when (item) {
    is LibraryDeckItem.ConsoleDeck -> {
        val c = item.console
        VerticalCardContent(
            id = item.id,
            title = c.name,
            shortName = c.shortName.ifBlank { c.id.uppercase() },
            photoUrl = c.photoUrl,
            consoleId = c.id,
            folderArtKey = null,
            silhouette = null,
            style = ConsolePlatformPalette.forConsoleId(c.id)
        )
    }
    is LibraryDeckItem.BuiltInFolder -> {
        VerticalCardContent(
            id = item.id,
            title = item.kind.title,
            shortName = item.kind.badgeText,
            photoUrl = null,
            consoleId = null,
            folderArtKey = item.kind.paletteKey,
            silhouette = item.kind.silhouette,
            style = ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
        )
    }
    is LibraryDeckItem.CustomCollectionFolder -> {
        VerticalCardContent(
            id = item.id,
            title = item.collection.name,
            shortName = "LIST",
            photoUrl = null,
            consoleId = null,
            folderArtKey = "folder_collection",
            silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
            style = ConsolePlatformPalette.forConsoleId("folder_collection")
        )
    }
}

/**
 * Tactile 60fps Vertical 3D Console Carousel with thick beveled 3D rounded slabs (4 above + center
 * + 4 below):
 * - **Single Screen Mode:** Left (~44%) pure vertical 3D carousel stage + Right (~56%) frameless
 *   [ConsoleDetailsCard] displaying centered logo, centered dot-separated metadata line, and
 *   left-aligned synopsis.
 * - **Dual Screen Mode (Screen 1 / Top Screen):** Centered full-stage vertical 3D carousel;
 *   Screen 2 renders the matching frameless [ConsoleDetailsCard] live in lockstep.
 */
@Composable
fun VerticalConsoleCarousel(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    reduceMotion: Boolean,
    isSingleScreenMode: Boolean,
    isCloudRomm: Boolean = false,
    recentGamesByConsoleId: Map<String, List<GameItem>> = emptyMap(),
    continuePlayingGames: List<GameItem> = emptyList(),
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit = {},
    onVisualCenterIndexChange: (Int?) -> Unit = {},
    onRecentGameClick: ((GameItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val coroutineScope = rememberCoroutineScope()
    val safeFocused = VerticalCarouselMath.wrapIndex(focusedIndex, items.size)
    val latestOnVisualCenterChange by rememberUpdatedState(onVisualCenterIndexChange)
    val latestOnDeckItemFocus by rememberUpdatedState(onDeckItemFocus)

    // Unwrapped continuous wheel position so infinite wrap-around animates along the shortest arc.
    val wheelPosition = remember { Animatable(safeFocused.toFloat()) }
    var lastItemCount by remember { mutableIntStateOf(items.size) }
    var isTouchDragging by remember { mutableStateOf(false) }
    var pendingFlingVelocity by remember { mutableFloatStateOf(0f) }
    var flingTargetSlot by remember { mutableStateOf<Float?>(null) }
    var flingToken by remember { mutableLongStateOf(0L) }

    val wheelEaseOut = remember {
        tween<Float>(
            durationMillis = 320,
            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        )
    }
    val settleSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    LaunchedEffect(items.size) {
        if (lastItemCount != items.size) {
            lastItemCount = items.size
            flingTargetSlot = null
            pendingFlingVelocity = 0f
            isTouchDragging = false
            wheelPosition.snapTo(safeFocused.toFloat())
        }
    }

    LaunchedEffect(safeFocused, flingToken, isTouchDragging, reduceMotion, items.size) {
        if (isTouchDragging) return@LaunchedEffect
        val explicitSlot = flingTargetSlot
        val initialVelocity = pendingFlingVelocity
        flingTargetSlot = null
        pendingFlingVelocity = 0f

        val targetPos = explicitSlot ?: run {
            val delta = VerticalCarouselMath.shortestCircularOffset(
                itemIndex = safeFocused,
                visualPosition = wheelPosition.value,
                count = items.size
            )
            wheelPosition.value + delta
        }

        if (reduceMotion) {
            wheelPosition.snapTo(targetPos)
        } else if (abs(initialVelocity) > 0.1f) {
            wheelPosition.animateTo(
                targetValue = targetPos,
                animationSpec = settleSpring,
                initialVelocity = initialVelocity
            )
        } else {
            wheelPosition.animateTo(
                targetValue = targetPos,
                animationSpec = wheelEaseOut
            )
        }
    }

    val activeVisualIndex by remember(items.size) {
        derivedStateOf {
            VerticalCarouselMath.wrapIndex(wheelPosition.value.roundToInt(), items.size)
        }
    }

    LaunchedEffect(activeVisualIndex, isTouchDragging) {
        latestOnVisualCenterChange(if (isTouchDragging) activeVisualIndex else null)
    }

    val activeItem = items.getOrNull(activeVisualIndex) ?: items[safeFocused]
    val activeDetails = remember(activeItem, isCloudRomm) {
        ConsoleDetailsCardData.fromDeckItem(activeItem, isCloudCollection = isCloudRomm)
    }
    val activeAccent by animateColorAsState(
        targetValue = activeDetails.accent,
        animationSpec = if (reduceMotion) tween(0) else tween(360),
        label = "verticalCarouselAccent"
    )
    val violetGlow = remember { Color(0xFFA855F7) }

    val activeRecentGames = remember(activeItem, recentGamesByConsoleId, continuePlayingGames) {
        when (activeItem) {
            is LibraryDeckItem.ConsoleDeck -> recentGamesByConsoleId[activeItem.console.id].orEmpty()
            else -> continuePlayingGames.take(6)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val primaryCenter = if (isSingleScreenMode) {
                    Offset(size.width * 0.24f, size.height * 0.50f)
                } else {
                    Offset(size.width * 0.50f, size.height * 0.50f)
                }
                val primaryRadius = maxOf(size.width * 0.52f, size.height * 0.62f)
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to activeAccent.copy(alpha = 0.16f),
                        0.68f to Color.Transparent,
                        center = primaryCenter,
                        radius = primaryRadius
                    )
                )
                val secondaryCenter = if (isSingleScreenMode) {
                    Offset(size.width * 0.78f, size.height * 0.45f)
                } else {
                    Offset(size.width * 0.76f, size.height * 0.36f)
                }
                val secondaryRadius = maxOf(size.width * 0.40f, size.height * 0.48f)
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to violetGlow.copy(alpha = 0.10f),
                        0.70f to Color.Transparent,
                        center = secondaryCenter,
                        radius = secondaryRadius
                    )
                )
            }
            .testTag("vertical_console_carousel")
    ) {
        val isNarrowPortrait = maxWidth < 520.dp && maxHeight > maxWidth

        val stageContent: @Composable (Modifier) -> Unit = { stageModifier ->
            VerticalCarouselStage(
                items = items,
                wheelPosition = wheelPosition,
                activeVisualIndex = activeVisualIndex,
                reduceMotion = reduceMotion,
                isCenteredDualScreenStage = !isSingleScreenMode,
                onDragStart = {
                    isTouchDragging = true
                    coroutineScope.launch { wheelPosition.stop() }
                },
                onDragDeltaPos = { newPos ->
                    coroutineScope.launch { wheelPosition.snapTo(newPos) }
                },
                onDragEnd = { targetSlot, indexVelocity ->
                    val wrapped = VerticalCarouselMath.wrapIndex(targetSlot, items.size)
                    pendingFlingVelocity = indexVelocity
                    flingTargetSlot = targetSlot.toFloat()
                    isTouchDragging = false
                    flingToken += 1L
                    latestOnDeckItemFocus(wrapped)
                },
                onDragCancel = {
                    isTouchDragging = false
                    flingToken += 1L
                },
                onCardClick = { idx ->
                    val offset = VerticalCarouselMath.shortestCircularOffset(idx, wheelPosition.value, items.size)
                    if (abs(offset) < 0.25f) {
                        onDeckItemClick(idx)
                    } else {
                        latestOnDeckItemFocus(idx)
                    }
                },
                onCardLongClick = onDeckItemLongPress,
                modifier = stageModifier
            )
        }

        if (!isSingleScreenMode) {
            // Dual Screen Mode (Top Screen): Centered 9-card thick 3D rounded carousel.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 40.dp, bottom = 14.dp, start = 24.dp, end = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                stageContent(
                    Modifier
                        .fillMaxHeight()
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                )
            }
        } else if (isNarrowPortrait) {
            // Narrow portrait fallback: Carousel top, Frameless Console Details below.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp, top = 46.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                stageContent(
                    Modifier
                        .fillMaxWidth()
                        .weight(0.54f)
                )
                ConsoleDetailsCard(
                    data = activeDetails,
                    reduceMotion = reduceMotion,
                    recentGames = activeRecentGames,
                    onLaunchRecentGame = onRecentGameClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.46f)
                )
            }
        } else {
            // Single Screen Mode (Landscape): Thick 3D Carousel on LEFT, Frameless Console Data on RIGHT.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 28.dp, top = 46.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stageContent(
                    Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    ConsoleDetailsCard(
                        data = activeDetails,
                        reduceMotion = reduceMotion,
                        recentGames = activeRecentGames,
                        onLaunchRecentGame = onRecentGameClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalCarouselStage(
    items: List<LibraryDeckItem>,
    wheelPosition: Animatable<Float, *>,
    activeVisualIndex: Int,
    reduceMotion: Boolean,
    isCenteredDualScreenStage: Boolean,
    onDragStart: () -> Unit,
    onDragDeltaPos: (Float) -> Unit,
    onDragEnd: (targetSlot: Int, indexVelocity: Float) -> Unit,
    onDragCancel: () -> Unit,
    onCardClick: (Int) -> Unit,
    onCardLongClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val decaySpec = remember { exponentialDecay<Float>(frictionMultiplier = 2.4f) }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDeltaPos by rememberUpdatedState(onDragDeltaPos)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    BoxWithConstraints(
        modifier = modifier.testTag("vertical_carousel_stage"),
        contentAlignment = Alignment.Center
    ) {
        val stageHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Sized so the centered hero card feels substantial while all 4 above & 4 below remain visible.
        val maxCardWidthByStage = if (isCenteredDualScreenStage) {
            minOf(maxWidth * 0.74f, 360.dp)
        } else {
            minOf(maxWidth * 0.88f, 340.dp)
        }
        val maxCardWidthByHeight = (maxHeight * 0.37f) * VerticalCarouselMath.CARD_ASPECT_RATIO
        val cardWidth = minOf(maxCardWidthByStage, maxCardWidthByHeight).coerceIn(150.dp, 360.dp)
        val cardHeight = cardWidth / VerticalCarouselMath.CARD_ASPECT_RATIO
        val cardHeightPx = with(density) { cardHeight.toPx() }.coerceAtLeast(1f)
        val stepYPx = VerticalCarouselMath.stepYPx(stageHeightPx, cardHeightPx)

        val visibleSlots = remember(activeVisualIndex, items.size) {
            VerticalCarouselMath.visibleSlots(
                visualPosition = activeVisualIndex.toFloat(),
                count = items.size,
                maxHalfWindow = VerticalCarouselMath.MAX_VISIBLE_OFFSET
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(items.size, stepYPx, reduceMotion) {
                    if (items.size <= 1) return@pointerInput
                    val velocityTracker = VelocityTracker()
                    val touchSlopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDx = 0f
                        var totalDy = 0f
                        var draggingVertical = false
                        var dragPos = wheelPosition.value
                        var finished = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (draggingVertical) {
                                        change.consume()
                                        finished = true
                                    }
                                    break
                                }
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!draggingVertical) {
                                    val absX = abs(totalDx)
                                    val absY = abs(totalDy)
                                    if (absY > touchSlopPx && absY >= absX * 0.85f) {
                                        draggingVertical = true
                                        latestOnDragStart()
                                        velocityTracker.resetTracking()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos -= totalDy / stepYPx
                                        latestOnDragDeltaPos(dragPos)
                                        change.consume()
                                    } else if (absX > touchSlopPx * 1.4f && absX > absY * 1.3f) {
                                        break
                                    }
                                } else {
                                    if (delta.y != 0f) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos -= delta.y / stepYPx
                                        latestOnDragDeltaPos(dragPos)
                                    }
                                }
                            }
                            if (draggingVertical && finished) {
                                val vy = velocityTracker.calculateVelocity().y
                                val indexVelocity = (-vy / stepYPx).coerceIn(-18f, 18f)
                                val targetSlot = decaySpec
                                    .calculateTargetValue(dragPos, indexVelocity)
                                    .roundToInt()
                                latestOnDragEnd(targetSlot, indexVelocity)
                            }
                        } finally {
                            if (draggingVertical && !finished) {
                                latestOnDragCancel()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            for (slot in visibleSlots) {
                val item = items[slot.index]
                key(item.id) {
                    val content = remember(item) { resolveVerticalCardContent(item) }
                    VerticalConsoleCard(
                        index = slot.index,
                        itemCount = items.size,
                        wheelPositionProvider = { wheelPosition.value },
                        stepYPx = stepYPx,
                        reduceMotion = reduceMotion,
                        content = content,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        zIndexValue = VerticalCarouselMath.zIndexFor(slot.offset),
                        onClick = { onCardClick(slot.index) },
                        onLongClick = { onCardLongClick(slot.index) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerticalConsoleCard(
    index: Int,
    itemCount: Int,
    wheelPositionProvider: () -> Float,
    stepYPx: Float,
    reduceMotion: Boolean,
    content: VerticalCardContent,
    cardWidth: Dp,
    cardHeight: Dp,
    zIndexValue: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val currentWheelPos by rememberUpdatedState(wheelPositionProvider)
    val accent = content.style.primaryAccent
    val secondaryAccent = content.style.secondaryAccent

    val outerCornerDp = 22.dp
    val outerShape = remember { RoundedCornerShape(outerCornerDp) }
    val innerShape = remember { RoundedCornerShape(14.dp) }
    val pillShape = remember { RoundedCornerShape(999.dp) }

    val photoRequest = remember(content.photoUrl, context) {
        content.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(560, 350)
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
                .size(560, 350)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val shellBrush = remember {
        Brush.verticalGradient(
            0.0f to Color(0xFF171820),
            0.52f to Color(0xFF0B0C10),
            1.0f to Color(0xFF07080B)
        )
    }
    val slabBaseColor = remember { Color(0xFF090B11) }
    val slabBevelSheenBrush = remember(accent, secondaryAccent) {
        Brush.horizontalGradient(
            0.0f to Color(0xFF121520),
            0.18f to accent.copy(alpha = 0.34f),
            0.50f to Color(0xFF23283A),
            0.82f to secondaryAccent.copy(alpha = 0.28f),
            1.0f to Color(0xFF0E111A)
        )
    }
    val seamHighlightBrush = remember(accent) {
        Brush.horizontalGradient(
            0.0f to Color.Transparent,
            0.18f to Color.White.copy(alpha = 0.30f),
            0.50f to accent.copy(alpha = 0.62f),
            0.82f to Color.White.copy(alpha = 0.30f),
            1.0f to Color.Transparent
        )
    }
    val activeBorderBrush = remember(accent, secondaryAccent) {
        Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.88f),
            0.35f to accent.copy(alpha = 0.94f),
            1.0f to secondaryAccent.copy(alpha = 0.74f)
        )
    }

    // Outer 3D positioning, scale, opacity, and ambient hero halo layer
    Box(
        modifier = Modifier
            .zIndex(zIndexValue)
            .minimumInteractiveComponentSize()
            .size(width = cardWidth, height = cardHeight)
            .graphicsLayer {
                val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                val s = VerticalCarouselMath.scale(offset)
                translationY = VerticalCarouselMath.translationYPx(offset, stepYPx)
                scaleX = s
                scaleY = s
                alpha = VerticalCarouselMath.layerAlpha(offset)
                compositingStrategy = CompositingStrategy.Auto
                clip = false
            }
            .drawWithCache {
                val haloCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                val haloRadius = (maxOf(size.width, size.height) * 0.76f).coerceAtLeast(1f)
                val glowBrush = Brush.radialGradient(
                    0.0f to accent.copy(alpha = 0.44f),
                    0.56f to secondaryAccent.copy(alpha = 0.16f),
                    1.0f to Color.Transparent,
                    center = haloCenter,
                    radius = haloRadius
                )
                onDrawBehind {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    val centerFactor = (1f - abs(offset) / 0.65f).coerceIn(0f, 1f)
                    if (centerFactor > 0.02f) {
                        drawCircle(
                            brush = glowBrush,
                            alpha = centerFactor * 0.9f,
                            radius = haloRadius,
                            center = haloCenter
                        )
                    }
                }
            }
    ) {
        // Unclipped 3D-tilted thick beveled slab wrapper: draws rounded extruded 3D thickness edge behind face
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    rotationX = VerticalCarouselMath.rotationXDegrees(offset, reduceMotion)
                    cameraDistance = 11f * density
                    clip = false
                }
                .drawBehind {
                    if (size.width <= 1f || size.height <= 1f) return@drawBehind
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    val cr = outerCornerDp.toPx()
                    val maxThicknessPx = VerticalCarouselMath.MAX_SLAB_THICKNESS_DP.dp.toPx()
                    val dynamicThickness = VerticalCarouselMath.slabThicknessPx(
                        offset = offset,
                        maxThicknessPx = maxThicknessPx,
                        reduceMotion = reduceMotion
                    )
                    // Subtle resting chassis base thickness on the active center card so every card feels thick
                    val restingBaseThickness = if (reduceMotion) 0f else 4.5.dp.toPx() * (1f - abs(offset).coerceIn(0f, 1f))
                    val effectiveThickness = maxOf(dynamicThickness, restingBaseThickness)

                    if (effectiveThickness > 0.4f) {
                        // Cards above center (offset < 0) expose their thick bottom beveled lip;
                        // cards below center (offset > 0) expose their thick top beveled lip.
                        val exposeBottomLip = offset <= 0f
                        val slabTop = if (exposeBottomLip) 0f else -effectiveThickness
                        val slabHeight = size.height + effectiveThickness
                        val slabSize = Size(size.width, slabHeight)
                        val slabTopLeft = Offset(0f, slabTop)
                        val cornerRad = CornerRadius(cr, cr)

                        // Soft drop shadow beneath the thick 3D slab edge
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.46f),
                            topLeft = Offset(0f, slabTop + (if (exposeBottomLip) 3.dp.toPx() else -2.dp.toPx())),
                            size = slabSize,
                            cornerRadius = cornerRad
                        )

                        // Solid dark obsidian slab body + beveled metallic accent sheen
                        drawRoundRect(
                            color = slabBaseColor,
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad
                        )
                        drawRoundRect(
                            brush = slabBevelSheenBrush,
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad
                        )

                        // Progressive depth dim on the slab wall so it recedes cohesively with the face
                        val dim = VerticalCarouselMath.shadeScrimAlpha(offset)
                        if (dim > 0.005f) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = dim * 0.85f),
                                topLeft = slabTopLeft,
                                size = slabSize,
                                cornerRadius = cornerRad
                            )
                        }

                        // Crisp beveled outer rim stroke wrapping the thick rounded slab edge
                        val rimAlpha = (0.34f - abs(offset) * 0.05f).coerceIn(0.10f, 0.34f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = rimAlpha),
                            topLeft = slabTopLeft,
                            size = slabSize,
                            cornerRadius = cornerRad,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = "${content.title}, ${content.shortName}"
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .testTag("vertical_carousel_card_${content.id}")
        ) {
            // Rounded front face of the thick 3D slab
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(outerShape)
                    .background(shellBrush)
                    .drawWithContent {
                        drawContent()
                        val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                        val absOffset = abs(offset)
                        val centerFactor = (1f - absOffset).coerceIn(0f, 1f)
                        val cr = outerCornerDp.toPx()

                        // Progressive depth shade scrim on receding cards
                        val shadeAlpha = VerticalCarouselMath.shadeScrimAlpha(offset)
                        if (shadeAlpha > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(alpha = shadeAlpha),
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        // Subtle specular ridge highlight along the exposed bevel seam
                        if (!reduceMotion && absOffset > 0.12f) {
                            val seamY = if (offset < 0f) size.height - 1.dp.toPx() else 1.dp.toPx()
                            val seamAlpha = (1f - shadeAlpha * 0.8f).coerceIn(0.22f, 0.88f)
                            drawLine(
                                brush = seamHighlightBrush,
                                start = Offset(cr, seamY),
                                end = Offset(size.width - cr, seamY),
                                strokeWidth = 1.4.dp.toPx(),
                                alpha = seamAlpha
                            )
                        }

                        // Crisp hairline glass border on all cards
                        drawRoundRect(
                            color = Color.White.copy(alpha = (0.18f - absOffset * 0.025f).coerceIn(0.07f, 0.18f)),
                            cornerRadius = CornerRadius(cr),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Glowing accent border ring on active centered card
                        if (centerFactor > 0.02f) {
                            drawRoundRect(
                                brush = activeBorderBrush,
                                alpha = centerFactor * 0.94f,
                                cornerRadius = CornerRadius(cr),
                                style = Stroke(width = 1.9.dp.toPx())
                            )
                        }
                    }
                    .padding(9.dp)
            ) {
                // Recessed #050507 hardware art frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(innerShape)
                        .background(Color(0xFF050507))
                        .border(1.dp, Color.White.copy(alpha = 0.06f), innerShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val wash = Brush.radialGradient(
                                    0.0f to accent.copy(alpha = 0.24f),
                                    0.58f to secondaryAccent.copy(alpha = 0.09f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                    radius = (maxOf(size.width, size.height) * 0.62f).coerceAtLeast(1f)
                                )
                                onDrawBehind {
                                    drawRect(brush = wash)
                                }
                            }
                    )

                    when {
                        photoRequest != null -> {
                            AsyncImage(
                                model = photoRequest,
                                contentDescription = content.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        bundledArtRequest != null -> {
                            AsyncImage(
                                model = bundledArtRequest,
                                contentDescription = content.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        content.consoleId != null -> {
                            ConsoleHardwareEmblem(
                                consoleId = content.consoleId,
                                primaryAccent = accent,
                                secondaryAccent = secondaryAccent,
                                strokeAlpha = 0.94f,
                                modifier = Modifier.size(width = cardWidth * 0.56f, height = cardHeight * 0.54f)
                            )
                        }
                        content.silhouette != null -> {
                            ConsoleSilhouetteEmblem(
                                silhouette = content.silhouette,
                                primaryAccent = accent,
                                secondaryAccent = secondaryAccent,
                                strokeAlpha = 0.94f,
                                modifier = Modifier.size(width = cardWidth * 0.52f, height = cardHeight * 0.52f)
                            )
                        }
                    }

                    // Bottom-right frosted shortName badge
                    if (content.shortName.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(pillShape)
                                .background(Color(0xFF0A0A0D).copy(alpha = 0.84f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), pillShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = content.shortName.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = LauncherColors.TextPrimary.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
