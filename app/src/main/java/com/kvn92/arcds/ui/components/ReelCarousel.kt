package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvn92.arcds.data.model.ConsoleHardwareSilhouette
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin 11-card 3D Reel Carousel geometry faithful to `reelcarousell.framer.website`,
 * adapted to display **5 smaller receding cards on each side** of a **large center focused card**
 * (`-5..+5`, circular wrapping, color-preserving opacity fade, thin border, zero thick 3D slab).
 * Free of Android/Compose imports for JVM unit testing.
 */
object ReelCarouselMath {
    const val FLANKS_PER_SIDE = 5
    const val MAX_RENDER_OFFSET = 6
    const val VISIBLE_CUTOFF = 5.88f

    const val CONSOLE_CARD_ASPECT = 4f / 3f
    const val GAME_CARD_ASPECT = 3f / 4f
    const val CARD_CORNER_RADIUS_DP = 10f

    const val COMPOSE_CAMERA_DISTANCE_FACTOR = 14f

    // Cumulative perspective-weighted step factors from slot 0..5.
    // Slot 1 stands clearly clear of the hero; outer slots tighten smoothly toward the edge.
    private val CUMULATIVE_FLANK_FRACTIONS = floatArrayOf(
        0.00f,
        0.34f,
        0.58f,
        0.76f,
        0.90f,
        1.00f,
        1.08f
    )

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
     * Large center focused card (`1.00`) dropping sharply to smaller receding flanking cards:
     * `0 -> 1.00`, `1 -> 0.66`, `2 -> 0.56`, `3 -> 0.48`, `4 -> 0.41`, `5 -> 0.35`, `6 -> 0.30`.
     */
    fun scaleFor(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> {
                val eased = (1f - cos(a * PI.toFloat())) * 0.5f
                1.00f + (0.66f - 1.00f) * eased
            }
            a <= 2f -> lerpSmooth(0.66f, 0.56f, a - 1f)
            a <= 3f -> lerpSmooth(0.56f, 0.48f, a - 2f)
            a <= 4f -> lerpSmooth(0.48f, 0.41f, a - 3f)
            a <= 5f -> lerpSmooth(0.41f, 0.35f, a - 4f)
            a <= 6f -> lerpSmooth(0.35f, 0.30f, a - 5f)
            else -> 0.30f
        }
    }

    /**
     * Progressive inward CoverFlow tilt angle (signed):
     * - Magnitude: `0° -> 32° -> 44° -> 52° -> 58° -> 63° -> 66°` (capped at `66°` so no card flips edge-on).
     * - Horizontal (`rotationY`): left cards (`offset < 0`) tilt `+`, right cards (`offset > 0`) tilt `-`.
     * - Vertical (`rotationX`): top cards (`offset < 0`) tilt `-`, bottom cards (`offset > 0`) tilt `+`.
     */
    fun tiltAngleDegrees(
        offset: Float,
        isHorizontal: Boolean,
        reduceMotion: Boolean = false
    ): Float {
        if (reduceMotion) return 0f
        val a = abs(offset)
        if (a < 0.0001f) return 0f
        val mag = when {
            a <= 1f -> lerpSmooth(0f, 32f, a)
            a <= 2f -> lerpSmooth(32f, 44f, a - 1f)
            a <= 3f -> lerpSmooth(44f, 52f, a - 2f)
            a <= 4f -> lerpSmooth(52f, 58f, a - 3f)
            a <= 5f -> lerpSmooth(58f, 63f, a - 4f)
            else -> lerpSmooth(63f, 66f, (a - 5f).coerceIn(0f, 1f))
        }.coerceIn(0f, 66f)
        return if (isHorizontal) {
            if (offset > 0f) -mag else mag
        } else {
            if (offset > 0f) mag else -mag
        }
    }

    /**
     * Color-preserving opacity fade matching Reel Carousel over a dark OLED canvas:
     * `0 -> 1.00`, `1 -> 0.78`, `2 -> 0.58`, `3 -> 0.42`, `4 -> 0.28`, `5 -> 0.18`, fading out by `5.88`.
     */
    fun alphaFor(offset: Float): Float {
        val a = abs(offset)
        return when {
            a <= 1f -> lerpSmooth(1.00f, 0.78f, a)
            a <= 2f -> lerpSmooth(0.78f, 0.58f, a - 1f)
            a <= 3f -> lerpSmooth(0.58f, 0.42f, a - 2f)
            a <= 4f -> lerpSmooth(0.42f, 0.28f, a - 3f)
            a <= 5f -> lerpSmooth(0.28f, 0.18f, a - 4f)
            a < VISIBLE_CUTOFF -> lerpSmooth(0.18f, 0f, (a - 5f) / (VISIBLE_CUTOFF - 5f))
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    fun zIndexFor(offset: Float): Float = 100f - abs(offset) * 10f

    /**
     * Solves `(heroWidthPx, heroHeightPx)` so the centered hero card feels bold and dominant
     * while reserving enough primary-axis room for all 5 receding cards on each side without clipping.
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
            val heroHFromHeight = safeH * 0.68f
            val maxHeroWFromWidth = safeW * 0.42f
            val heroH = minOf(heroHFromHeight, maxHeroWFromWidth / aspect).coerceAtLeast(72f)
            val heroW = heroH * aspect
            heroW to heroH
        } else {
            val heroWFromWidth = safeW * 0.80f
            val maxHeroHFromHeight = safeH * 0.34f
            val heroW = minOf(heroWFromWidth, maxHeroHFromHeight * aspect).coerceAtLeast(72f)
            val heroH = heroW / aspect
            heroW to heroH
        }
    }

    /**
     * Computes signed center translation along the carousel axis for fractional slot [offset],
     * placing all 5 flanking cards clearly between the hero edge and the safe viewport margin.
     */
    fun translationPxFor(
        offset: Float,
        heroPrimarySpanPx: Float,
        viewportPrimarySpanPx: Float,
        reduceMotion: Boolean = false
    ): Float {
        val a = abs(offset)
        if (a < 0.0001f) return 0f
        val safeViewport = viewportPrimarySpanPx.coerceAtLeast(heroPrimarySpanPx + 32f)
        val outerAngleRad = (if (reduceMotion) 0f else 63f) * (PI.toFloat() / 180f)
        val outerProjectedHalf = 0.5f * heroPrimarySpanPx * scaleFor(5f) * cos(outerAngleRad).coerceAtLeast(0.42f)
        val maxFlankReach = (safeViewport * 0.47f - outerProjectedHalf).coerceAtLeast(heroPrimarySpanPx * 0.60f)

        val frac = interpolateFlankFraction(a)
        val raw = maxFlankReach * frac
        return if (offset < 0f) -raw else raw
    }

    private fun interpolateFlankFraction(absOffset: Float): Float {
        val clamped = absOffset.coerceIn(0f, 6f)
        val lo = clamped.toInt().coerceIn(0, 5)
        val hi = (lo + 1).coerceIn(1, 6)
        val t = clamped - lo.toFloat()
        return CUMULATIVE_FLANK_FRACTIONS[lo] +
            (CUMULATIVE_FLANK_FRACTIONS[hi] - CUMULATIVE_FLANK_FRACTIONS[lo]) * t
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
    val fallbackLabel: String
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
            fallbackLabel = c.shortName.ifBlank { c.id.uppercase() }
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
            fallbackLabel = kind.badgeText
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
            fallbackLabel = "LIST"
        )
    }
}

private fun GameItem.toReelCardItem(isCloudRomm: Boolean): ReelCardItem {
    val style = ConsolePlatformPalette.forConsoleId(consoleId)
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
        imageUrl = boxArtUrl?.takeIf { it.isNotBlank() }
            ?: heroArtUrl?.takeIf { it.isNotBlank() }
            ?: screenshotUrl?.takeIf { it.isNotBlank() },
        bundledArtRes = null,
        consoleId = consoleId,
        silhouette = null,
        fitArtwork = false,
        fallbackLabel = consoleId.uppercase()
    )
}

/**
 * Console Menu wrapper for the 11-card 3D Reel Carousel:
 * - Single-Screen mode: exact 50/50 split with Vertical Reel on the LEFT and [ConsoleDetailsCard] on the RIGHT.
 * - Dual-Screen mode: 100% full primary screen Horizontal Reel (metadata lives on Screen 2).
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
 * Games Library wrapper for the 11-card 3D Reel Carousel (`3:4` portrait box-art cards).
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

    // Sync smooth spring whenever controller/external focusedIndex changes.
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
                    dampingRatio = 0.88f,
                    stiffness = 280f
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

    BoxWithConstraints(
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
                                        dampingRatio = 0.88f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    }
                }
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
        val heroPrimaryPx = if (isHorizontal) heroWidthPx else heroHeightPx
        val viewportPrimaryPx = if (isHorizontal) widthPx else heightPx
        val cornerShape = RoundedCornerShape(ReelCarouselMath.CARD_CORNER_RADIUS_DP.dp)

        visibleSlots.forEach { slot ->
            val item = items.getOrNull(slot.index) ?: return@forEach
            key(item.id) {
                val offset = slot.offset
                val scale = ReelCarouselMath.scaleFor(offset)
                val alpha = ReelCarouselMath.alphaFor(offset)
                val angleDeg = ReelCarouselMath.tiltAngleDegrees(
                    offset = offset,
                    isHorizontal = isHorizontal,
                    reduceMotion = reduceMotion
                )
                val tx = if (isHorizontal) {
                    ReelCarouselMath.translationPxFor(offset, heroPrimaryPx, viewportPrimaryPx, reduceMotion)
                } else {
                    0f
                }
                val ty = if (!isHorizontal) {
                    ReelCarouselMath.translationPxFor(offset, heroPrimaryPx, viewportPrimaryPx, reduceMotion)
                } else {
                    0f
                }
                val focusWeight = (1f - abs(offset)).coerceIn(0f, 1f)
                val isCentered = abs(offset) < 0.35f
                val borderColor = Color(0xFFF7F5F1).copy(alpha = 0.14f + 0.10f * focusWeight)
                val effectiveBorderColor = if (focusWeight > 0.05f) {
                    androidx.compose.ui.graphics.lerp(borderColor, item.accent.copy(alpha = 0.85f), focusWeight)
                } else {
                    borderColor
                }
                val borderWidth = (1f + 0.6f * focusWeight).dp

                Box(
                    modifier = Modifier
                        .zIndex(ReelCarouselMath.zIndexFor(offset))
                        .requiredSize(width = heroWidthDp, height = heroHeightDp)
                        .graphicsLayer {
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
                        .then(
                            if (focusWeight > 0.12f) {
                                Modifier.drawBehind {
                                    drawRoundRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                item.accent.copy(alpha = 0.30f * focusWeight),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                                            radius = maxOf(size.width, size.height) * 0.82f
                                        ),
                                        topLeft = Offset(-size.width * 0.12f, -size.height * 0.12f),
                                        size = androidx.compose.ui.geometry.Size(size.width * 1.24f, size.height * 1.24f),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(28f, 28f)
                                    )
                                }
                            } else {
                                Modifier
                            }
                        )
                        .shadow(
                            elevation = (10f + 22f * focusWeight).dp,
                            shape = cornerShape,
                            ambientColor = Color.Black.copy(alpha = 0.72f),
                            spotColor = Color.Black.copy(alpha = 0.78f),
                            clip = false
                        )
                        .clip(cornerShape)
                        .background(
                            Brush.linearGradient(
                                colorStops = arrayOf(
                                    0.00f to item.accent.copy(alpha = 0.78f),
                                    0.22f to item.accent.copy(alpha = 0.28f),
                                    0.78f to Color(0xFF0B0B0B)
                                ),
                                start = Offset.Zero,
                                end = Offset(heroWidthPx * 0.85f, heroHeightPx)
                            )
                        )
                        .border(borderWidth, effectiveBorderColor, cornerShape)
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
                        .testTag("reel_card_${item.id}")
                ) {
                    ReelCardArtwork(item = item)

                    // Bottom readability scrim (matching Reel Carousel)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.42f to Color.Transparent,
                                        0.94f to Color(0xEB080808)
                                    )
                                )
                            )
                    )

                    // Minimalist bottom-left accent dot + bold title + uppercase mono subtitle
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(item.accent)
                            )
                            Text(
                                text = item.title,
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isHorizontal) 15.sp else 14.sp,
                                lineHeight = 18.sp,
                                letterSpacing = (-0.2).sp,
                                color = Color(0xFFF7F5F1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.subtitle.isNotBlank()) {
                            Text(
                                text = item.subtitle,
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.9.sp,
                                color = Color(0xFFA8A39A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelCardArtwork(item: ReelCardItem) {
    val context = LocalContext.current
    val artScale = if (item.fitArtwork) ContentScale.Fit else ContentScale.Crop
    val artPadding = if (item.fitArtwork) Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 42.dp) else Modifier
    when {
        item.imageUrl != null -> {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = artScale,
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
                modifier = Modifier
                    .fillMaxSize()
                    .then(artPadding)
            )
        }
        item.consoleId != null -> {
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
                    .then(artPadding),
                contentAlignment = Alignment.Center
            ) {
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
