package com.kvn92.androidfrontend.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import kotlin.math.roundToInt

/**
 * Orientation of the unified thick-slab 3D console carousel:
 * - [VERTICAL]: Single Screen Mode (55% left vertical 16:10 wheel + 45% right vertically centered metadata).
 * - [HORIZONTAL]: Dual Screen Mode Top Screen (full-width horizontal 4:3 concave wraparound 3D arc).
 */
enum class ConsoleCarouselOrientation {
    VERTICAL,
    HORIZONTAL
}

/**
 * Visible item entry emitted by [VerticalCarouselMath.visibleSlots].
 */
data class VerticalCarouselSlot(
    val index: Int,
    val offset: Float
)

/**
 * Pure-Kotlin geometry, circular wrap-around, oversized hero scale (1.18x), wider spread,
 * progressive grayscale saturation, deeper dim scrim, thick 3D slab extrusion, and both vertical
 * (`rotationX`) & horizontal concave wraparound (`rotationY`) math (±4 cards = 9 visible cards).
 * Zero Android/Compose dependencies for direct JVM unit testing.
 */
object VerticalCarouselMath {
    const val CARD_ASPECT_RATIO = 16f / 10f
    const val HORIZONTAL_CARD_ASPECT_RATIO = 4f / 3f
    const val MAX_VISIBLE_OFFSET = 4
    const val MAX_ROTATION_X_DEGREES = 36f
    const val ROTATION_X_PER_OFFSET = 20f
    const val MAX_ROTATION_Y_DEGREES = 36f
    const val ROTATION_Y_PER_OFFSET = 21f
    const val MAX_SLAB_THICKNESS_DP = 14f

    fun wrapIndex(index: Int, count: Int): Int {
        if (count <= 0) return 0
        val mod = index % count
        return if (mod < 0) mod + count else mod
    }

    /**
     * Infinite wrap-around step for D-Pad navigation and shoulder quick-jumps.
     */
    fun stepIndex(currentIndex: Int, delta: Int, count: Int): Int {
        if (count <= 1) return 0
        return wrapIndex(wrapIndex(currentIndex, count) + delta, count)
    }

    /**
     * Mode-aware D-Pad / stick step delta for the console landing carousel across Library & RomM:
     * - Single Screen Mode (`isSingleScreenMode = true`, vertical carousel): Up = `-1`, Down = `+1`.
     * - Dual Screen Mode (`isSingleScreenMode = false`, horizontal carousel): Left = `-1`, Right = `+1`.
     */
    fun landingStepDelta(
        command: com.kvn92.androidfrontend.core.input.ControllerCommand,
        isSingleScreenMode: Boolean
    ): Int? = if (isSingleScreenMode) {
        when (command) {
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_UP,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_UP -> -1
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_DOWN,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_DOWN -> +1
            else -> null
        }
    } else {
        when (command) {
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_LEFT,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_LEFT -> -1
            com.kvn92.androidfrontend.core.input.ControllerCommand.MOVE_RIGHT,
            com.kvn92.androidfrontend.core.input.ControllerCommand.RIGHT_STICK_RIGHT -> +1
            else -> null
        }
    }

    /**
     * Signed shortest circular offset from [visualPosition] to [itemIndex] in `[-count/2, +count/2]`.
     * Negative values sit above/left of center; positive values sit below/right of center.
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
     * Wider vertical 1-step spacing for Single Screen Mode so ±1..±3 breathe cleanly around the
     * oversized 1.18x hero card while ±4 softly bleeds off top/bottom edges.
     */
    fun stepYPx(stageHeightPx: Float, cardHeightPx: Float): Float {
        val safeStage = stageHeightPx.coerceAtLeast(1f)
        val safeCard = cardHeightPx.coerceAtLeast(1f)
        val byStage = safeStage * 0.215f
        return byStage.coerceIn(safeCard * 0.56f, safeCard * 0.80f)
    }

    /**
     * Wider vertical spread curve (`|0| -> 0.00`, `|1| -> 1.00`, `|2| -> 1.88`, `|3| -> 2.66`,
     * `|4| -> 3.36` in `stepYPx` units) letting ±4 softly bleed past top/bottom screen edges.
     */
    fun translationYPx(offset: Float, stepYPx: Float): Float {
        val a = abs(offset)
        if (a < 0.0001f) return 0f
        val sign = if (offset < 0f) -1f else 1f
        val units = when {
            a <= 1f -> a * 1.00f
            a <= 2f -> 1.00f + (a - 1f) * 0.88f
            a <= 3f -> 1.88f + (a - 2f) * 0.78f
            a <= 4f -> 2.66f + (a - 3f) * 0.70f
            else -> 3.36f + (a - 4f) * 0.58f
        }
        return sign * units * stepYPx
    }

    /**
     * Wider horizontal 1-step spacing for Dual Screen Top Screen so 4:3 neighbors peek wide
     * around the oversized 1.18x hero card while ±4 softly bleeds past left/right screen edges.
     */
    fun stepXPx(stageWidthPx: Float, cardWidthPx: Float): Float {
        val safeStage = stageWidthPx.coerceAtLeast(1f)
        val safeCard = cardWidthPx.coerceAtLeast(1f)
        val byStage = safeStage * 0.235f
        return byStage.coerceIn(safeCard * 0.62f, safeCard * 0.88f)
    }

    /**
     * Wider horizontal spread curve (`|0| -> 0.00`, `|1| -> 1.00`, `|2| -> 1.86`, `|3| -> 2.60`,
     * `|4| -> 3.24` in `stepXPx` units) letting ±4 softly bleed past left/right screen edges.
     */
    fun translationXPx(offset: Float, stepXPx: Float): Float {
        val a = abs(offset)
        if (a < 0.0001f) return 0f
        val sign = if (offset < 0f) -1f else 1f
        val units = when {
            a <= 1f -> a * 1.00f
            a <= 2f -> 1.00f + (a - 1f) * 0.86f
            a <= 3f -> 1.86f + (a - 2f) * 0.74f
            a <= 4f -> 2.60f + (a - 3f) * 0.64f
            else -> 3.24f + (a - 4f) * 0.54f
        }
        return sign * units * stepXPx
    }

    /**
     * Vertical 3D drum tilt along X-axis clamped to ±36° (`0°` when [reduceMotion] is true).
     */
    fun rotationXDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(offset) < 0.0001f) return 0f
        return (-offset * ROTATION_X_PER_OFFSET).coerceIn(-MAX_ROTATION_X_DEGREES, MAX_ROTATION_X_DEGREES)
    }

    /**
     * Horizontal concave wraparound arc tilt along Y-axis clamped to ±36° (`0°` when [reduceMotion]).
     * Left cards (`offset < 0`) get positive `rotationY` (outer-left edge angles gently toward the
     * viewer, inner-right edge recesses); right cards (`offset > 0`) mirror symmetrically with
     * negative `rotationY` so cards curve around the player in a concave theater arc.
     */
    fun rotationYDegrees(offset: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(offset) < 0.0001f) return 0f
        return (-offset * ROTATION_Y_PER_OFFSET).coerceIn(-MAX_ROTATION_Y_DEGREES, MAX_ROTATION_Y_DEGREES)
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
     * Dramatic oversized hero scale curve across ±4 slots:
     * `0 -> 1.18`, `±1 -> 0.84`, `±2 -> 0.72`, `±3 -> 0.62`, `±4 -> 0.54`.
     */
    fun scale(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> 1.18f - a * 0.34f
            a <= 2f -> 0.84f - (a - 1f) * 0.12f
            a <= 3f -> 0.72f - (a - 2f) * 0.10f
            a <= 4f -> 0.62f - (a - 3f) * 0.08f
            else -> (0.54f - (a - 4f) * 0.06f).coerceAtLeast(0.46f)
        }
    }

    /**
     * Progressive color desaturation curve across ±4 slots:
     * `0 -> 1.00` (vibrant color hero), `±1 -> 0.42`, `±2 -> 0.14`, `±3 -> 0.00` (full grayscale), `±4 -> 0.00`.
     */
    fun saturation(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> 1.00f - a * 0.58f
            a <= 2f -> 0.42f - (a - 1f) * 0.28f
            a <= 3f -> 0.14f - (a - 2f) * 0.14f
            else -> 0.00f
        }.coerceIn(0f, 1f)
    }

    /**
     * Solid-slab opacity across ±4 slots so receding cards feel deep and crisp without ghosting:
     * `0 -> 1.00`, `±1 -> 0.96`, `±2 -> 0.88`, `±3 -> 0.78`, `±4 -> 0.66`.
     */
    fun layerAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> 1.00f - a * 0.04f
            a <= 2f -> 0.96f - (a - 1f) * 0.08f
            a <= 3f -> 0.88f - (a - 2f) * 0.10f
            a <= 4f -> 0.78f - (a - 3f) * 0.12f
            else -> (0.66f - (a - 4f) * 0.18f).coerceIn(0f, 1f)
        }
    }

    /**
     * Deeper progressive dimming scrim across ±4 slots:
     * `0 -> 0.00`, `±1 -> 0.28`, `±2 -> 0.46`, `±3 -> 0.60`, `±4 -> 0.72`.
     */
    fun shadeScrimAlpha(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> a * 0.28f
            a <= 2f -> 0.28f + (a - 1f) * 0.18f
            a <= 3f -> 0.46f + (a - 2f) * 0.14f
            a <= 4f -> 0.60f + (a - 3f) * 0.12f
            else -> 0.72f
        }.coerceIn(0f, 0.72f)
    }

    fun zIndexFor(offset: Float): Float = 100f - abs(offset) * 10f
}

/**
 * Pre-allocated quantized saturation ColorFilter table (21 steps from 0.00 grayscale to 1.00 vivid)
 * for zero-allocation 60fps progressive grayscale blooming during carousel scroll & fling.
 */
private object QuantizedSaturationFilters {
    private const val STEPS = 20
    private val filters: Array<ColorFilter?> = Array(STEPS + 1) { step ->
        if (step >= STEPS) {
            null
        } else {
            val matrix = ColorMatrix().apply { setToSaturation(step.toFloat() / STEPS.toFloat()) }
            ColorFilter.colorMatrix(matrix)
        }
    }

    fun forSaturation(saturation: Float): ColorFilter? {
        val idx = (saturation.coerceIn(0f, 1f) * STEPS).roundToInt().coerceIn(0, STEPS)
        return filters[idx]
    }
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
 * Tactile 60fps Dual-Orientation 3D Console Carousel (shared identically by Library & RomM Server):
 * - **Single Screen Mode:** Left **55%** oversized **Vertical** `16:10` thick beveled 3D rounded
 *   slab wheel (`1.18x` full-color hero, ±4 progressively grayscale/dim cards bleeding top/bottom)
 *   + Right **45%** vertically centered frameless [ConsoleDetailsCard] (+25% bigger 3-variant logo,
 *   centered metadata line, left-aligned synopsis, Recent Plays hidden for pure balance).
 * - **Dual Screen Mode (Screen 1 / Top Screen):** Full-width **Horizontal** `4:3` concave
 *   wraparound 3D thick-slab arc using the exact same hero scale, progressive grayscale, deeper
 *   dimming, and ±4 edge bleed; Screen 2 renders the full-screen metadata, stats & Recent Plays.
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
    val orientation = if (isSingleScreenMode) {
        ConsoleCarouselOrientation.VERTICAL
    } else {
        ConsoleCarouselOrientation.HORIZONTAL
    }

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

    // No extra competing violet wash here — the global Soft Obsidian Mist shines cleanly behind the carousel.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(
                if (orientation == ConsoleCarouselOrientation.HORIZONTAL) {
                    "horizontal_console_carousel"
                } else {
                    "vertical_console_carousel"
                }
            )
    ) {
        val isNarrowPortrait = maxWidth < 520.dp && maxHeight > maxWidth

        val stageContent: @Composable (Modifier) -> Unit = { stageModifier ->
            Console3DCarouselStage(
                items = items,
                wheelPosition = wheelPosition,
                activeVisualIndex = activeVisualIndex,
                reduceMotion = reduceMotion,
                orientation = orientation,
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
            // Dual Screen Mode (Top Screen): Full-bleed Horizontal 4:3 concave 3D thick-slab arc.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 34.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                stageContent(Modifier.fillMaxSize())
            }
        } else if (isNarrowPortrait) {
            // Narrow portrait fallback: Big vertical 3D carousel top (55%), vertically centered details below (45%).
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp, top = 42.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                stageContent(
                    Modifier
                        .fillMaxWidth()
                        .weight(0.55f)
                )
                ConsoleDetailsCard(
                    data = activeDetails,
                    reduceMotion = reduceMotion,
                    showRecentPlays = false,
                    isFullScreenShowcase = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.45f)
                )
            }
        } else {
            // Single Screen Mode (Landscape): 55% Left Vertical 3D Carousel, 45% Right Vertically Centered Metadata.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 24.dp, top = 32.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stageContent(
                    Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    ConsoleDetailsCard(
                        data = activeDetails,
                        reduceMotion = reduceMotion,
                        showRecentPlays = false,
                        isFullScreenShowcase = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun Console3DCarouselStage(
    items: List<LibraryDeckItem>,
    wheelPosition: Animatable<Float, *>,
    activeVisualIndex: Int,
    reduceMotion: Boolean,
    orientation: ConsoleCarouselOrientation,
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
    val isHorizontal = orientation == ConsoleCarouselOrientation.HORIZONTAL

    BoxWithConstraints(
        modifier = modifier.testTag(
            if (isHorizontal) "horizontal_carousel_stage" else "vertical_carousel_stage"
        ),
        contentAlignment = Alignment.Center
    ) {
        val stageWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val stageHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val cardWidth: Dp
        val cardHeight: Dp
        val stepPx: Float

        if (isHorizontal) {
            // Dual Screen Horizontal Mode: slightly taller 4:3 thick rounded slab for wider neighbor peeks.
            val maxHeightCap = minOf(maxHeight * 0.66f, 276.dp)
            val maxWidthCap = minOf(maxWidth * 0.40f, 368.dp)
            val widthFromHeight = maxHeightCap * VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO
            cardWidth = minOf(maxWidthCap, widthFromHeight).coerceIn(156.dp, 368.dp)
            cardHeight = cardWidth / VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO
            val cardWidthPx = with(density) { cardWidth.toPx() }.coerceAtLeast(1f)
            stepPx = VerticalCarouselMath.stepXPx(stageWidthPx, cardWidthPx)
        } else {
            // Single Screen Vertical Mode (55% stage): much bigger cards with oversized 1.18x hero.
            val maxCardWidthByStage = minOf(maxWidth * 0.78f, 386.dp)
            val maxCardWidthByHeight = (maxHeight * 0.40f) * VerticalCarouselMath.CARD_ASPECT_RATIO
            cardWidth = minOf(maxCardWidthByStage, maxCardWidthByHeight).coerceIn(164.dp, 386.dp)
            cardHeight = cardWidth / VerticalCarouselMath.CARD_ASPECT_RATIO
            val cardHeightPx = with(density) { cardHeight.toPx() }.coerceAtLeast(1f)
            stepPx = VerticalCarouselMath.stepYPx(stageHeightPx, cardHeightPx)
        }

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
                .pointerInput(items.size, stepPx, reduceMotion, isHorizontal) {
                    if (items.size <= 1) return@pointerInput
                    val velocityTracker = VelocityTracker()
                    val touchSlopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDx = 0f
                        var totalDy = 0f
                        var draggingPrimaryAxis = false
                        var dragPos = wheelPosition.value
                        var finished = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (draggingPrimaryAxis) {
                                        change.consume()
                                        finished = true
                                    }
                                    break
                                }
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                val primaryTotal = if (isHorizontal) totalDx else totalDy
                                val secondaryTotal = if (isHorizontal) totalDy else totalDx
                                val primaryDelta = if (isHorizontal) delta.x else delta.y

                                if (!draggingPrimaryAxis) {
                                    val absPrimary = abs(primaryTotal)
                                    val absSecondary = abs(secondaryTotal)
                                    if (absPrimary > touchSlopPx && absPrimary >= absSecondary * 0.85f) {
                                        draggingPrimaryAxis = true
                                        latestOnDragStart()
                                        velocityTracker.resetTracking()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos -= primaryTotal / stepPx
                                        latestOnDragDeltaPos(dragPos)
                                        change.consume()
                                    } else if (absSecondary > touchSlopPx * 1.4f && absSecondary > absPrimary * 1.3f) {
                                        break
                                    }
                                } else {
                                    if (primaryDelta != 0f) {
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        dragPos -= primaryDelta / stepPx
                                        latestOnDragDeltaPos(dragPos)
                                    }
                                }
                            }
                            if (draggingPrimaryAxis && finished) {
                                val velocity = velocityTracker.calculateVelocity()
                                val primaryVelocity = if (isHorizontal) velocity.x else velocity.y
                                val indexVelocity = (-primaryVelocity / stepPx).coerceIn(-18f, 18f)
                                val targetSlot = decaySpec
                                    .calculateTargetValue(dragPos, indexVelocity)
                                    .roundToInt()
                                latestOnDragEnd(targetSlot, indexVelocity)
                            }
                        } finally {
                            if (draggingPrimaryAxis && !finished) {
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
                    Console3DSlabCard(
                        index = slot.index,
                        itemCount = items.size,
                        wheelPositionProvider = { wheelPosition.value },
                        stepPx = stepPx,
                        orientation = orientation,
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
private fun Console3DSlabCard(
    index: Int,
    itemCount: Int,
    wheelPositionProvider: () -> Float,
    stepPx: Float,
    orientation: ConsoleCarouselOrientation,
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
    val isHorizontal = orientation == ConsoleCarouselOrientation.HORIZONTAL

    val outerCornerDp = 22.dp
    val outerShape = remember { RoundedCornerShape(outerCornerDp) }
    val innerShape = remember { RoundedCornerShape(14.dp) }
    val pillShape = remember { RoundedCornerShape(999.dp) }

    // Quantized live saturation state so unfocused cards progressively lose color into grayscale
    // with zero per-frame ColorMatrix allocations.
    val quantizedSatStep by remember(index, itemCount) {
        derivedStateOf {
            val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
            (VerticalCarouselMath.saturation(offset) * 20f).roundToInt().coerceIn(0, 20)
        }
    }
    val saturationFraction = quantizedSatStep / 20f
    val artColorFilter = QuantizedSaturationFilters.forSaturation(saturationFraction)

    // Blend card accents smoothly toward cool slate monochrome as cards lose color away from center
    val neutralSlate = remember { Color(0xFF4B5160) }
    val desaturatedAccent = remember(accent, quantizedSatStep) {
        lerp(neutralSlate, accent, saturationFraction)
    }
    val desaturatedSecondary = remember(secondaryAccent, quantizedSatStep) {
        lerp(Color(0xFF2E3340), secondaryAccent, saturationFraction)
    }

    val photoRequest = remember(content.photoUrl, context) {
        content.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(640, 420)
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
                .size(640, 420)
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
    val slabBevelSheenBrush = remember(desaturatedAccent, desaturatedSecondary, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.0f to Color(0xFF121520),
                0.18f to desaturatedAccent.copy(alpha = 0.30f),
                0.50f to Color(0xFF23283A),
                0.82f to desaturatedSecondary.copy(alpha = 0.24f),
                1.0f to Color(0xFF0E111A)
            )
        } else {
            Brush.horizontalGradient(
                0.0f to Color(0xFF121520),
                0.18f to desaturatedAccent.copy(alpha = 0.30f),
                0.50f to Color(0xFF23283A),
                0.82f to desaturatedSecondary.copy(alpha = 0.24f),
                1.0f to Color(0xFF0E111A)
            )
        }
    }
    val seamHighlightBrush = remember(desaturatedAccent, isHorizontal) {
        if (isHorizontal) {
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.18f to Color.White.copy(alpha = 0.26f),
                0.50f to desaturatedAccent.copy(alpha = 0.56f),
                0.82f to Color.White.copy(alpha = 0.26f),
                1.0f to Color.Transparent
            )
        } else {
            Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.18f to Color.White.copy(alpha = 0.26f),
                0.50f to desaturatedAccent.copy(alpha = 0.56f),
                0.82f to Color.White.copy(alpha = 0.26f),
                1.0f to Color.Transparent
            )
        }
    }
    val activeBorderBrush = remember(accent, secondaryAccent) {
        Brush.linearGradient(
            0.0f to Color.White.copy(alpha = 0.88f),
            0.35f to accent.copy(alpha = 0.94f),
            1.0f to secondaryAccent.copy(alpha = 0.72f)
        )
    }

    // Outer 3D positioning, oversized 1.18x hero scale, opacity, and subtle single-hue hero halo
    Box(
        modifier = Modifier
            .zIndex(zIndexValue)
            .minimumInteractiveComponentSize()
            .size(width = cardWidth, height = cardHeight)
            .graphicsLayer {
                val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                val s = VerticalCarouselMath.scale(offset)
                if (isHorizontal) {
                    translationX = VerticalCarouselMath.translationXPx(offset, stepPx)
                    translationY = 0f
                } else {
                    translationX = 0f
                    translationY = VerticalCarouselMath.translationYPx(offset, stepPx)
                }
                scaleX = s
                scaleY = s
                alpha = VerticalCarouselMath.layerAlpha(offset)
                compositingStrategy = CompositingStrategy.Auto
                clip = false
            }
            .drawWithCache {
                val haloCenter = Offset(size.width * 0.5f, size.height * 0.5f)
                val haloRadius = (maxOf(size.width, size.height) * 0.72f).coerceAtLeast(1f)
                val glowBrush = Brush.radialGradient(
                    0.0f to accent.copy(alpha = 0.34f),
                    0.56f to accent.copy(alpha = 0.11f),
                    1.0f to Color.Transparent,
                    center = haloCenter,
                    radius = haloRadius
                )
                onDrawBehind {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    val centerFactor = (1f - abs(offset) / 0.55f).coerceIn(0f, 1f)
                    if (centerFactor > 0.02f) {
                        drawCircle(
                            brush = glowBrush,
                            alpha = centerFactor * 0.85f,
                            radius = haloRadius,
                            center = haloCenter
                        )
                    }
                }
            }
    ) {
        // Unclipped 3D-tilted thick beveled slab wrapper: draws rounded extruded 3D wall behind face
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val offset = VerticalCarouselMath.shortestCircularOffset(index, currentWheelPos(), itemCount)
                    if (isHorizontal) {
                        rotationX = 0f
                        rotationY = VerticalCarouselMath.rotationYDegrees(offset, reduceMotion)
                    } else {
                        rotationX = VerticalCarouselMath.rotationXDegrees(offset, reduceMotion)
                        rotationY = 0f
                    }
                    cameraDistance = 12f * density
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
                    // Subtle resting chassis base thickness on the active center hero card
                    val restingBaseThickness = if (reduceMotion) 0f else 4.5.dp.toPx() * (1f - abs(offset).coerceIn(0f, 1f))
                    val effectiveThickness = maxOf(dynamicThickness, restingBaseThickness)

                    if (effectiveThickness > 0.4f) {
                        val cornerRad = CornerRadius(cr, cr)
                        val slabTopLeft: Offset
                        val slabSize: Size
                        val shadowTopLeft: Offset

                        if (isHorizontal) {
                            // Concave wraparound arc:
                            // - Left cards (offset < 0) expose their thick right beveled side wall.
                            // - Right cards (offset > 0) expose their thick left beveled side wall.
                            // - Center hero card shows a subtle resting bottom chassis lip.
                            if (abs(offset) < 0.08f) {
                                slabTopLeft = Offset(0f, 0f)
                                slabSize = Size(size.width, size.height + effectiveThickness)
                                shadowTopLeft = Offset(0f, 3.dp.toPx())
                            } else {
                                val exposeRightWall = offset < 0f
                                val slabLeft = if (exposeRightWall) 0f else -effectiveThickness
                                slabTopLeft = Offset(slabLeft, 0f)
                                slabSize = Size(size.width + effectiveThickness, size.height)
                                shadowTopLeft = Offset(
                                    slabLeft + (if (exposeRightWall) 3.dp.toPx() else -3.dp.toPx()),
                                    2.5.dp.toPx()
                                )
                            }
                        } else {
                            // Vertical wheel:
                            // - Cards above center (offset < 0) expose their thick bottom beveled lip.
                            // - Cards below center (offset > 0) expose their thick top beveled lip.
                            val exposeBottomLip = offset <= 0f
                            val slabTop = if (exposeBottomLip) 0f else -effectiveThickness
                            slabTopLeft = Offset(0f, slabTop)
                            slabSize = Size(size.width, size.height + effectiveThickness)
                            shadowTopLeft = Offset(
                                0f,
                                slabTop + (if (exposeBottomLip) 3.dp.toPx() else -2.dp.toPx())
                            )
                        }

                        // Soft drop shadow beneath the thick 3D slab edge
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.50f),
                            topLeft = shadowTopLeft,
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
                                color = Color.Black.copy(alpha = (dim * 0.90f).coerceAtMost(0.76f)),
                                topLeft = slabTopLeft,
                                size = slabSize,
                                cornerRadius = cornerRad
                            )
                        }

                        // Crisp beveled outer rim stroke wrapping the thick rounded slab edge
                        val rimAlpha = (0.32f - abs(offset) * 0.055f).coerceIn(0.08f, 0.32f)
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

                        // Deeper progressive depth shade scrim on receding cards (0.00 -> 0.72)
                        val shadeAlpha = VerticalCarouselMath.shadeScrimAlpha(offset)
                        if (shadeAlpha > 0.005f) {
                            drawRect(
                                color = Color.Black.copy(alpha = shadeAlpha),
                                topLeft = Offset(-2f, -2f),
                                size = Size(size.width + 4f, size.height + 4f)
                            )
                        }

                        // Subtle specular ridge highlight along the exposed 3D bevel seam
                        if (!reduceMotion && absOffset > 0.12f) {
                            val seamAlpha = (1f - shadeAlpha * 0.85f).coerceIn(0.16f, 0.84f)
                            if (isHorizontal) {
                                val seamX = if (offset < 0f) size.width - 1.dp.toPx() else 1.dp.toPx()
                                drawLine(
                                    brush = seamHighlightBrush,
                                    start = Offset(seamX, cr),
                                    end = Offset(seamX, size.height - cr),
                                    strokeWidth = 1.4.dp.toPx(),
                                    alpha = seamAlpha
                                )
                            } else {
                                val seamY = if (offset < 0f) size.height - 1.dp.toPx() else 1.dp.toPx()
                                drawLine(
                                    brush = seamHighlightBrush,
                                    start = Offset(cr, seamY),
                                    end = Offset(size.width - cr, seamY),
                                    strokeWidth = 1.4.dp.toPx(),
                                    alpha = seamAlpha
                                )
                            }
                        }

                        // Crisp hairline glass border on all cards
                        drawRoundRect(
                            color = Color.White.copy(alpha = (0.18f - absOffset * 0.03f).coerceIn(0.05f, 0.18f)),
                            cornerRadius = CornerRadius(cr),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Glowing accent border ring exclusively on active centered hero card
                        if (centerFactor > 0.02f) {
                            drawRoundRect(
                                brush = activeBorderBrush,
                                alpha = centerFactor * 0.94f,
                                cornerRadius = CornerRadius(cr),
                                style = Stroke(width = 2.dp.toPx())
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
                    // Inner single-hue card wash that fades smoothly to neutral as unfocused cards lose color
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val washAlpha = 0.24f * (0.28f + 0.72f * saturationFraction)
                                val wash = Brush.radialGradient(
                                    0.0f to desaturatedAccent.copy(alpha = washAlpha),
                                    0.62f to desaturatedSecondary.copy(alpha = washAlpha * 0.35f),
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
                                colorFilter = artColorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        bundledArtRequest != null -> {
                            AsyncImage(
                                model = bundledArtRequest,
                                contentDescription = content.title,
                                contentScale = ContentScale.Fit,
                                colorFilter = artColorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                        content.consoleId != null -> {
                            ConsoleHardwareEmblem(
                                consoleId = content.consoleId,
                                primaryAccent = desaturatedAccent,
                                secondaryAccent = desaturatedSecondary,
                                strokeAlpha = 0.94f,
                                modifier = Modifier.size(width = cardWidth * 0.56f, height = cardHeight * 0.54f)
                            )
                        }
                        content.silhouette != null -> {
                            ConsoleSilhouetteEmblem(
                                silhouette = content.silhouette,
                                primaryAccent = desaturatedAccent,
                                secondaryAccent = desaturatedSecondary,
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
