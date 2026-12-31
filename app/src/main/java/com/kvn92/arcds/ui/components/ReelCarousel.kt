package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvn92.arcds.data.model.BoxCaseMaterial
import com.kvn92.arcds.data.model.ConsolePhysicalCatalog
import com.kvn92.arcds.data.model.PhysicalBoxSpec
import com.kvn92.arcds.data.model.ConsoleHardwareSilhouette
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Pure-Kotlin 11-card 3D Cover Flow geometry modeled after `warm-radish-595504.framer.app`,
 * displaying **5 cards per side** of a vivid center focused hero (`-5..+5`, circular wrap,
 * steeper `±65°` uniform wing tilt, pinhole perspective foreshortening, gentle side desaturation,
 * dark depth shade, horizontal glossy floor reflection, and tactile bounce spring).
 * Free of Android/Compose imports for JVM unit testing.
 */
object ReelCarouselMath {
    const val FLANKS_PER_SIDE = 5
    const val MAX_RENDER_OFFSET = 6
    const val VISIBLE_CUTOFF = 5.88f

    const val CONSOLE_CARD_ASPECT = 4f / 3f
    const val GAME_CARD_ASPECT = 4f / 5f
    const val CARD_CORNER_RADIUS_DP = 14f

    const val MAX_TILT_DEG = 65f
    const val COVER_FLOW_SPRING_DAMPING = 0.68f
    const val COVER_FLOW_SPRING_STIFFNESS = 380f

    const val PERSPECTIVE_MULTIPLIER = 3.2f
    const val Z_STEP_FIRST_RATIO = 0.68f
    const val Z_STEP_TAIL_RATIO = 0.11f

    const val DESATURATION_MAX = 0.35f
    const val SHADE_AT_ONE = 0.55f
    const val SHADE_MAX = 0.88f
    const val REFLECTION_HEIGHT_FRACTION = 0.42f
    const val REFLECTION_GAP_DP = 8f
    const val REFLECTION_TOP_ALPHA = 0.32f

    const val COMPOSE_CAMERA_DISTANCE_FACTOR = 16f

    fun visibleSlots(
        visualPosition: Float,
        count: Int,
        infiniteLoop: Boolean = true
    ): List<VerticalCarouselSlot> {
        if (count <= 0) return emptyList()
        if (!infiniteLoop) {
            val center = visualPosition.roundToInt().coerceIn(0, count - 1)
            val start = (center - MAX_RENDER_OFFSET).coerceAtLeast(0)
            val end = (center + MAX_RENDER_OFFSET).coerceAtMost(count - 1)
            val out = ArrayList<VerticalCarouselSlot>(end - start + 1)
            for (i in start..end) {
                val offset = i.toFloat() - visualPosition
                if (abs(offset) <= VISIBLE_CUTOFF) {
                    out += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return out
        }

        if (count <= MAX_RENDER_OFFSET * 2 + 1) {
            val out = ArrayList<VerticalCarouselSlot>(count)
            for (i in 0 until count) {
                val offset = VerticalCarouselMath.shortestCircularOffset(i, visualPosition, count)
                if (abs(offset) <= VISIBLE_CUTOFF) {
                    out += VerticalCarouselSlot(index = i, offset = offset)
                }
            }
            return out
        }

        val center = VerticalCarouselMath.wrapIndex(visualPosition.roundToInt(), count)
        val seen = HashSet<Int>(MAX_RENDER_OFFSET * 2 + 1)
        val out = ArrayList<VerticalCarouselSlot>(MAX_RENDER_OFFSET * 2 + 1)
        for (delta in -MAX_RENDER_OFFSET..MAX_RENDER_OFFSET) {
            val idx = VerticalCarouselMath.wrapIndex(center + delta, count)
            if (seen.add(idx)) {
                val offset = VerticalCarouselMath.shortestCircularOffset(idx, visualPosition, count)
                if (abs(offset) <= VISIBLE_CUTOFF) {
                    out += VerticalCarouselSlot(index = idx, offset = offset)
                }
            }
        }
        return out
    }

    /**
     * Exact pinhole-camera perspective foreshortening replicating `perspective(P) translateZ(-z)`.
     * Strictly monotonically decreasing from `1.0` at center through wing 5 and beyond.
     */
    fun scaleFor(offset: Float): Float {
        val ad = abs(offset)
        val zDepth = if (ad <= 1f) {
            ad * Z_STEP_FIRST_RATIO
        } else {
            Z_STEP_FIRST_RATIO + (ad - 1f) * Z_STEP_TAIL_RATIO
        }
        return (PERSPECTIVE_MULTIPLIER / (PERSPECTIVE_MULTIPLIER + zDepth)).coerceIn(0.60f, 1f)
    }

    /**
     * Cover Flow uniform wing tilt reaching `±65°` at `|offset| >= 1`.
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
     * Progressive black shading overlay matching the Cover Flow depth falloff:
     * `0.00` at focus -> `0.55` at wing 1 -> up to `0.88` at wing 5.
     */
    fun shadeAlphaFor(offset: Float): Float {
        val ad = abs(offset)
        return if (ad <= 1f) {
            SHADE_AT_ONE * ad
        } else {
            (SHADE_AT_ONE + 0.0825f * (ad - 1f)).coerceAtMost(SHADE_MAX)
        }
    }

    /**
     * Gentle grayscale desaturation on unfocused cards (`0.00` -> `0.35`) so signature brand hues
     * stay recognizable while the center card pops in full vivid color.
     */
    fun desaturationFor(offset: Float): Float =
        DESATURATION_MAX * abs(offset).coerceIn(0f, 1f)

    /**
     * Full opacity across active slots `-5..+5` (outer 10% stage fade handles smooth edge feathering),
     * tapering to `0f` cleanly between `5.0` and `VISIBLE_CUTOFF`.
     */
    fun alphaFor(offset: Float): Float {
        val ad = abs(offset)
        return when {
            ad <= 5f -> 1f
            ad < VISIBLE_CUTOFF -> lerpSmooth(1f, 0f, (ad - 5f) / (VISIBLE_CUTOFF - 5f))
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    fun zIndexFor(offset: Float): Float = 1000f - abs(offset) * 10f

    /**
     * Solves `(heroWidthPx, heroHeightPx)` keeping the center card bold while leaving room for
     * horizontal floor reflections + caption or vertical 50/50 split flanking cards.
     */
    fun solveHeroCardSizePx(
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        cardAspect: Float,
        isHorizontal: Boolean
    ): Pair<Float, Float> {
        val safeW = viewportWidthPx.coerceAtLeast(120f)
        val safeH = viewportHeightPx.coerceAtLeast(120f)
        val aspect = cardAspect.coerceIn(0.45f, 2.2f)
        return if (isHorizontal) {
            val heroH = minOf(safeH * 0.54f, (safeW * 0.34f) / aspect).coerceAtLeast(72f)
            val heroW = (heroH * aspect).coerceAtLeast(72f)
            heroW to heroH
        } else {
            val heroW = minOf(safeW * 0.68f, (safeH * 0.42f) * aspect).coerceAtLeast(72f)
            val heroH = (heroW / aspect).coerceAtLeast(72f)
            heroW to heroH
        }
    }

    /**
     * Computes signed center translation along the active carousel axis with a clear breathing gap
     * between hero and wing 1 and guaranteed containment strictly inside `±0.5 * viewport`.
     */
    fun translationPxFor(
        offset: Float,
        heroPrimarySpanPx: Float,
        viewportPrimarySpanPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val ad = abs(offset)
        if (ad < 0.0001f) return 0f
        val safeViewport = viewportPrimarySpanPx.coerceAtLeast(heroPrimarySpanPx + 32f)
        val cosTilt = cos(MAX_TILT_DEG * (PI.toFloat() / 180f))
        val wing1Half = if (reduceMotion) {
            heroPrimarySpanPx * 0.42f
        } else {
            heroPrimarySpanPx * scaleFor(1f) * cosTilt * 0.5f
        }
        val gap = (heroPrimarySpanPx * 0.08f).coerceIn(10f, 26f)
        val firstOffset = (heroPrimarySpanPx * 0.5f + wing1Half + gap)
            .coerceAtMost(safeViewport * 0.30f)
        val maxOuter = safeViewport * 0.455f
        val wingStep = ((maxOuter - firstOffset) / 4f)
            .coerceIn(heroPrimarySpanPx * 0.07f, heroPrimarySpanPx * 0.28f)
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
    val solidBackgroundColor: Color? = null,
    val boxSpec: PhysicalBoxSpec? = null,
    val spineArtUrl: String? = null,
    val isPhysicalGameBox: Boolean = false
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
            solidBackgroundColor = ConsolePlatformPalette.solidCardColorFor(style)
        )
    }
    is LibraryDeckItem.CustomCollectionFolder -> {
        val style = ConsolePlatformPalette.forConsoleId("folder_collection")
        val countLabel = if (gameCount == 1) "1 GAME" else "$gameCount GAMES"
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
        isPhysicalGameBox = true
    )
}

/**
 * Console Menu wrapper for the 11-card 3D Cover Flow Carousel:
 * - Single-Screen mode: exact 50/50 split with Vertical Cover Flow on the LEFT and [ConsoleDetailsCard] on the RIGHT.
 * - Dual-Screen mode: 100% full primary screen Horizontal Cover Flow with glossy floor reflection & title caption.
 */
@Composable
fun ReelConsoleCarousel(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    isSingleScreenMode: Boolean,
    reduceMotion: Boolean,
    isCloudRomm: Boolean = false,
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
                onItemFocus = onDeckItemFocus,
                onItemClick = onDeckItemClick,
                onItemLongPress = onDeckItemLongPress,
                onVisualCenterIndexChange = onVisualCenterIndexChange,
                modifier = Modifier
                    .weight(0.50f)
                    .fillMaxHeight()
                    .testTag("console_reel_carousel_vertical")
            )
            val detailsData = remember(items[safeIndex], isCloudRomm) {
                ConsoleDetailsCardData.fromDeckItem(items[safeIndex], isCloudCollection = isCloudRomm)
            }
            ConsoleDetailsCard(
                data = detailsData,
                reduceMotion = reduceMotion,
                isFullScreenShowcase = false,
                transitionAxis = ConsoleDetailsTransitionAxis.VERTICAL,
                transitionDirection = travelDirection,
                debounceRapidChanges = true,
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
 * Games Library wrapper for the 11-card 3D Cover Flow Carousel (`4:5` portrait box-art cards).
 * Parent layout handles the 50/50 left metadata split in Single-Screen mode and 100% width in Dual-Screen mode.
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

    val visibleSlots by remember(count, infiniteLoop) {
        derivedStateOf {
            ReelCarouselMath.visibleSlots(
                visualPosition = positionAnim.value,
                count = count,
                infiniteLoop = infiniteLoop
            )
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
                            dragged = true
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val nextPos = positionAnim.value - (axisDelta / stepPx)
                            val clamped = if (infiniteLoop) nextPos else nextPos.coerceIn(0f, (currentCount - 1).toFloat())
                            scope.launch { positionAnim.snapTo(clamped) }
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
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val edgeMask = if (isHorizontal) {
                        Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.10f to Color.Black,
                            0.90f to Color.Black,
                            1.00f to Color.Transparent
                        )
                    } else {
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.10f to Color.Black,
                            0.90f to Color.Black,
                            1.00f to Color.Transparent
                        )
                    }
                    drawRect(brush = edgeMask, blendMode = BlendMode.DstIn)
                },
            contentAlignment = Alignment.Center
        ) {
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val (heroWidthPx, heroHeightPx) = ReelCarouselMath.solveHeroCardSizePx(
                viewportWidthPx = widthPx,
                viewportHeightPx = heightPx,
                cardAspect = cardAspect,
                isHorizontal = isHorizontal
            )
            val heroWidthDp = with(density) { heroWidthPx.toDp() }
            val heroHeightDp = with(density) { heroHeightPx.toDp() }
            val reflectionHeightDp = with(density) { (heroHeightPx * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION).toDp() }
            val heroPrimaryPx = if (isHorizontal) heroWidthPx else heroHeightPx
            val viewportPrimaryPx = if (isHorizontal) widthPx else heightPx
            val cornerShape = RoundedCornerShape(ReelCarouselMath.CARD_CORNER_RADIUS_DP.dp)
            val verticalTrackShiftPx = if (isHorizontal) -heightPx * 0.07f else 0f

            visibleSlots.forEach { slot ->
                val item = items.getOrNull(slot.index) ?: return@forEach
                key(item.id) {
                    val offset = slot.offset
                    val scale = ReelCarouselMath.scaleFor(offset)
                    val alpha = ReelCarouselMath.alphaFor(offset)
                    val shadeAlpha = ReelCarouselMath.shadeAlphaFor(offset)
                    val desaturation = ReelCarouselMath.desaturationFor(offset)
                    val angleDeg = ReelCarouselMath.tiltAngleDegrees(
                        offset = offset,
                        isHorizontal = isHorizontal,
                        reduceMotion = reduceMotion
                    )
                    val spec = if (item.isPhysicalGameBox) item.boxSpec else null
                    val (cardWidthPx, cardHeightPx) = if (spec != null) {
                        val scaleH = ConsolePhysicalCatalog.relativeBoxScaleFactor(spec)
                        var hPx = (heroHeightPx * scaleH).coerceIn(heroHeightPx * 0.65f, heightPx * 0.78f)
                        val maxWPx = if (isHorizontal) widthPx * 0.44f else widthPx * 0.82f
                        val rawWPx = hPx * spec.aspectRatio
                        val wPx = rawWPx.coerceIn(heroWidthPx * 0.58f, maxWPx)
                        if (rawWPx > maxWPx) {
                            hPx = (wPx / spec.aspectRatio).coerceAtLeast(heroHeightPx * 0.48f)
                        }
                        wPx to hPx
                    } else {
                        heroWidthPx to heroHeightPx
                    }
                    val cardWidthDp = with(density) { cardWidthPx.toDp() }
                    val cardHeightDp = with(density) { cardHeightPx.toDp() }
                    val cardCornerShape = if (spec != null) {
                        RoundedCornerShape(spec.cornerRadiusDp.dp)
                    } else {
                        cornerShape
                    }
                    val bottomAlignOffsetPx = if (isHorizontal && spec != null) {
                        (heroHeightPx - cardHeightPx) * 0.5f
                    } else {
                        0f
                    }
                    val tx = if (isHorizontal) {
                        ReelCarouselMath.translationPxFor(offset, heroPrimaryPx, viewportPrimaryPx, reduceMotion)
                    } else {
                        0f
                    }
                    val ty = if (!isHorizontal) {
                        ReelCarouselMath.translationPxFor(offset, heroPrimaryPx, viewportPrimaryPx, reduceMotion)
                    } else {
                        verticalTrackShiftPx + bottomAlignOffsetPx
                    }
                    val absAngle = abs(angleDeg)
                    val projectedDepthDp = if (spec != null && absAngle > 2f) {
                        val sinA = kotlin.math.sin(Math.toRadians(absAngle.toDouble())).toFloat()
                        val depthPx = (cardHeightPx * spec.depthToHeightRatio * sinA)
                            .coerceIn(2.5f * density.density, 28f * density.density)
                        with(density) { depthPx.toDp() }
                    } else {
                        0.dp
                    }
                    val focusWeight = (1f - abs(offset)).coerceIn(0f, 1f)
                    val isCentered = abs(offset) < 0.35f
                    val baseBg = item.solidBackgroundColor ?: Color(0xFF0D1017)
                    val cardBg = remember(baseBg, desaturation) { desaturateCardColor(baseBg, desaturation) }
                    val artColorFilter = remember(desaturation) {
                        if (desaturation > 0.01f) {
                            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1f - desaturation) })
                        } else {
                            null
                        }
                    }

                    Box(
                        modifier = Modifier
                            .zIndex(ReelCarouselMath.zIndexFor(offset))
                            .requiredSize(width = cardWidthDp, height = cardHeightDp)
                            .graphicsLayer {
                                clip = false
                                translationX = tx
                                translationY = ty
                                scaleX = scale
                                scaleY = scale
                                if (isHorizontal) {
                                    rotationY = angleDeg
                                    rotationX = 0f
                                } else {
                                    rotationX = angleDeg
                                    rotationY = 0f
                                }
                                cameraDistance = ReelCarouselMath.COMPOSE_CAMERA_DISTANCE_FACTOR * density.density
                                transformOrigin = TransformOrigin.Center
                                this.alpha = alpha
                            }
                            .testTag("reel_card_${item.id}")
                    ) {
                        // Extruded 3D side walls for physical retail game boxes
                        if (spec != null && projectedDepthDp > 0.5.dp) {
                            if (isHorizontal) {
                                if (offset < -0.05f) {
                                    PhysicalBoxSpineWall(
                                        item = item,
                                        spec = spec,
                                        depthDp = projectedDepthDp,
                                        desaturation = desaturation,
                                        shadeAlpha = shadeAlpha,
                                        colorFilter = artColorFilter,
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .offset(x = -projectedDepthDp)
                                            .requiredSize(width = projectedDepthDp, height = cardHeightDp)
                                    )
                                } else if (offset > 0.05f) {
                                    PhysicalBoxOpeningEdgeWall(
                                        spec = spec,
                                        depthDp = projectedDepthDp,
                                        desaturation = desaturation,
                                        shadeAlpha = shadeAlpha,
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .offset(x = projectedDepthDp)
                                            .requiredSize(width = projectedDepthDp, height = cardHeightDp)
                                    )
                                }
                            } else {
                                if (offset < -0.05f) {
                                    PhysicalBoxHorizontalEdgeWall(
                                        spec = spec,
                                        desaturation = desaturation,
                                        shadeAlpha = shadeAlpha,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset(y = -projectedDepthDp)
                                            .requiredSize(width = cardWidthDp, height = projectedDepthDp)
                                    )
                                } else if (offset > 0.05f) {
                                    PhysicalBoxHorizontalEdgeWall(
                                        spec = spec,
                                        desaturation = desaturation,
                                        shadeAlpha = shadeAlpha,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .offset(y = projectedDepthDp)
                                            .requiredSize(width = cardWidthDp, height = projectedDepthDp)
                                    )
                                }
                            }
                        }

                        // Clean art-only front face with platform accent rim ONLY on focused hero
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(cardCornerShape)
                                .background(cardBg)
                                .then(
                                    if (focusWeight > 0.05f) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = item.accent.copy(alpha = 0.92f * focusWeight),
                                            shape = cardCornerShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (isCentered) {
                                            currentOnClick(slot.index)
                                        } else {
                                            currentOnFocus(slot.index)
                                        }
                                    },
                                    onLongClick = { currentOnLongPress(slot.index) }
                                )
                                .semantics {
                                    contentDescription = item.title
                                    role = Role.Button
                                }
                        ) {
                            ReelCardArtwork(
                                item = item,
                                colorFilter = artColorFilter
                            )
                            if (shadeAlpha > 0.005f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = shadeAlpha))
                                )
                            }
                        }

                        // Horizontal (Dual-Screen 100%) glossy mirrored floor reflection flush beneath box bottom
                        if (isHorizontal) {
                            val cardReflHeightDp = with(density) {
                                (cardHeightPx * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION).toDp()
                            }
                            val reflShiftPx = (cardHeightPx - cardHeightPx * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION) * 0.5f
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = cardHeightDp + ReelCarouselMath.REFLECTION_GAP_DP.dp)
                                    .requiredSize(width = cardWidthDp, height = cardReflHeightDp)
                                    .graphicsLayer {
                                        clip = true
                                        compositingStrategy = CompositingStrategy.Offscreen
                                    }
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.00f to Color.Black.copy(alpha = ReelCarouselMath.REFLECTION_TOP_ALPHA),
                                                0.88f to Color.Transparent,
                                                1.00f to Color.Transparent
                                            ),
                                            blendMode = BlendMode.DstIn
                                        )
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .requiredSize(width = cardWidthDp, height = cardHeightDp)
                                        .graphicsLayer {
                                            scaleY = -1f
                                            translationY = reflShiftPx
                                            transformOrigin = TransformOrigin.Center
                                        }
                                        .clip(cardCornerShape)
                                        .background(cardBg)
                                ) {
                                    ReelCardArtwork(
                                        item = item,
                                        colorFilter = artColorFilter
                                    )
                                    if (shadeAlpha > 0.005f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = shadeAlpha))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clean centered title caption in Horizontal Dual-Screen mode (no arrows/dots)
        if (isHorizontal) {
            val focusedTitle = items.getOrNull(visualCenterIndex)?.title.orEmpty()
            Text(
                text = focusedTitle,
                fontFamily = CollectorDisplayFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                letterSpacing = (-0.15).sp,
                color = com.kvn92.arcds.ui.theme.LocalConsoleTheme.current.textStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 32.dp, vertical = 12.dp)
                    .fillMaxWidth()
            )
        }
    }
}

private fun desaturateCardColor(color: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    if (t <= 0.001f) return color
    val luma = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    return lerp(color, Color(luma, luma, luma, color.alpha), t)
}

@Composable
private fun PhysicalBoxSpineWall(
    item: ReelCardItem,
    spec: PhysicalBoxSpec,
    depthDp: androidx.compose.ui.unit.Dp,
    desaturation: Float,
    shadeAlpha: Float,
    colorFilter: ColorFilter?,
    modifier: Modifier = Modifier
) {
    val spineBg = remember(spec.spineBackgroundArgb, desaturation) {
        desaturateCardColor(Color(spec.spineBackgroundArgb), desaturation)
    }
    val spineText = remember(spec.spineTextArgb, desaturation) {
        desaturateCardColor(Color(spec.spineTextArgb), desaturation)
    }
    val spineAccent = remember(spec.spineAccentArgb, desaturation) {
        desaturateCardColor(Color(spec.spineAccentArgb), desaturation)
    }
    val corner = RoundedCornerShape(topStart = spec.cornerRadiusDp.dp, bottomStart = spec.cornerRadiusDp.dp)

    Box(
        modifier = modifier
            .clip(corner)
            .background(spineBg)
            .drawBehind {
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
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.White.copy(alpha = 0.16f),
                                0.35f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.25f)
                            )
                        )
                    }
                }
            }
    ) {
        if (!item.spineArtUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(item.spineArtUrl)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        } else if (depthDp >= 7.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .size(width = (depthDp - 2.dp).coerceAtLeast(4.dp), height = 10.dp)
                    .background(spineAccent.copy(alpha = 0.85f), RoundedCornerShape(1.5.dp))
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
                    fontSize = if (depthDp >= 12.dp) 8.sp else 6.sp,
                    color = spineText.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // Dark crease next to the front cover hinge
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(1.5.dp)
                .background(Color.Black.copy(alpha = 0.45f))
        )
        if (shadeAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (shadeAlpha * 0.92f).coerceIn(0f, 0.94f)))
            )
        }
    }
}

@Composable
private fun PhysicalBoxOpeningEdgeWall(
    spec: PhysicalBoxSpec,
    depthDp: androidx.compose.ui.unit.Dp,
    desaturation: Float,
    shadeAlpha: Float,
    modifier: Modifier = Modifier
) {
    val edgeBg = remember(spec.edgePlasticArgb, desaturation) {
        desaturateCardColor(Color(spec.edgePlasticArgb), desaturation)
    }
    val corner = RoundedCornerShape(topEnd = spec.cornerRadiusDp.dp, bottomEnd = spec.cornerRadiusDp.dp)

    Box(
        modifier = modifier
            .clip(corner)
            .background(edgeBg)
            .drawBehind {
                when (spec.material) {
                    BoxCaseMaterial.JEWEL_CASE,
                    BoxCaseMaterial.UMD_CASE -> {
                        val ribCount = (size.width / 3f).toInt().coerceIn(2, 6)
                        val ribStep = size.width / (ribCount + 1)
                        for (i in 1..ribCount) {
                            val x = i * ribStep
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
                        // Subtle cardboard tuck flap seam
                        drawLine(
                            color = Color.Black.copy(alpha = 0.36f),
                            start = Offset(size.width * 0.55f, 0f),
                            end = Offset(size.width * 0.55f, size.height),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.12f),
                            start = Offset(size.width * 0.62f, 0f),
                            end = Offset(size.width * 0.62f, size.height),
                            strokeWidth = 1f
                        )
                    }
                    else -> {
                        // DVD / Switch / DS / Blu-ray clasp seam & thumb notch groove
                        drawRect(
                            color = Color.Black.copy(alpha = 0.42f),
                            topLeft = Offset(size.width * 0.44f, 0f),
                            size = Size((size.width * 0.14f).coerceAtLeast(1.5f), size.height)
                        )
                        if (depthDp >= 5.dp) {
                            drawRect(
                                color = Color.Black.copy(alpha = 0.55f),
                                topLeft = Offset(size.width * 0.24f, size.height * 0.42f),
                                size = Size(size.width * 0.52f, size.height * 0.16f)
                            )
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(1.dp)
                .background(Color.White.copy(alpha = 0.22f))
        )
        if (shadeAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (shadeAlpha * 0.90f).coerceIn(0f, 0.94f)))
            )
        }
    }
}

@Composable
private fun PhysicalBoxHorizontalEdgeWall(
    spec: PhysicalBoxSpec,
    desaturation: Float,
    shadeAlpha: Float,
    modifier: Modifier = Modifier
) {
    val edgeBg = remember(spec.edgePlasticArgb, desaturation) {
        desaturateCardColor(Color(spec.edgePlasticArgb), desaturation)
    }
    Box(
        modifier = modifier
            .background(edgeBg)
            .drawBehind {
                drawLine(
                    color = Color.White.copy(alpha = 0.16f),
                    start = Offset(0f, size.height * 0.35f),
                    end = Offset(size.width, size.height * 0.35f),
                    strokeWidth = 1f
                )
                drawLine(
                    color = Color.Black.copy(alpha = 0.40f),
                    start = Offset(0f, size.height * 0.65f),
                    end = Offset(size.width, size.height * 0.65f),
                    strokeWidth = 1f
                )
            }
    ) {
        if (shadeAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (shadeAlpha * 0.90f).coerceIn(0f, 0.94f)))
            )
        }
    }
}

@Composable
private fun ReelCardArtwork(
    item: ReelCardItem,
    colorFilter: ColorFilter? = null
) {
    val context = LocalContext.current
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
    when {
        item.imageUrl != null -> {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = artScale,
                onSuccess = { state ->
                    val sz = state.painter.intrinsicSize
                    if (sz.width > 0f && sz.height > 0f) {
                        loadedAspect = sz.width / sz.height
                    }
                },
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .then(artPadding)
            )
        }
        item.bundledArtRes != null -> {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.bundledArtRes)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = artScale,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .then(artPadding)
            )
        }
        item.isConsole && item.consoleId != null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(artPadding),
                contentAlignment = Alignment.Center
            ) {
                ConsoleHardwareEmblem(
                    consoleId = item.consoleId,
                    primaryAccent = Color.White.copy(alpha = 0.92f),
                    secondaryAccent = item.accent,
                    strokeAlpha = 0.9f,
                    modifier = Modifier.fillMaxSize(0.58f)
                )
            }
        }
        item.silhouette != null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(artPadding),
                contentAlignment = Alignment.Center
            ) {
                ConsoleSilhouetteEmblem(
                    silhouette = item.silhouette,
                    primaryAccent = Color.White.copy(alpha = 0.92f),
                    secondaryAccent = item.accent,
                    strokeAlpha = 0.9f,
                    modifier = Modifier.fillMaxSize(0.52f)
                )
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
