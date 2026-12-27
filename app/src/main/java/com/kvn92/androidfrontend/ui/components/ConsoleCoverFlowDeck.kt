package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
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
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Pure-Kotlin geometry, parallax, zoom, slab thickness, and scrim curves for the
 * 3D physical Cover-Flow console deck. Zero Android/Compose dependencies for direct JVM testing.
 */
object CoverFlowDeckMath {
    const val VISIBLE_HALF_WINDOW = 6
    const val CARD_ASPECT_RATIO = 2f / 3f
    const val HERO_SCALE = 1.28f
    const val NEIGHBOR_SCALE = 0.72f
    const val MIN_WING_SCALE = 0.54f
    const val SIDE_ARTWORK_ZOOM = 1.55f

    fun visibleIndexRange(centerIndex: Int, itemCount: Int): IntRange {
        if (itemCount <= 0) return IntRange.EMPTY
        val safeCenter = centerIndex.coerceIn(0, itemCount - 1)
        val start = (safeCenter - VISIBLE_HALF_WINDOW).coerceAtLeast(0)
        val end = (safeCenter + VISIBLE_HALF_WINDOW).coerceAtMost(itemCount - 1)
        return start..end
    }

    /**
     * Medium-sleek 3D tilt:
     * - Left wing (`delta < 0`): positive `rotationY` (`+28° -> +40°`), facing inward right.
     * - Center (`delta == 0`): `0°`, facing straight forward.
     * - Right wing (`delta > 0`): negative `rotationY` (`-28° -> -40°`), facing inward left.
     */
    fun rotationYDegrees(delta: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.0001f) return 0f
        val a = abs(delta)
        val sign = if (delta < 0f) -1f else 1f
        val firstStep = a.coerceAtMost(1f)
        val extra = (a - 1f).coerceAtLeast(0f).coerceAtMost(4f)
        val magnitude = ((firstStep * 28f) + (extra * 3f)).coerceAtMost(40f)
        return -sign * magnitude
    }

    /**
     * Edge-to-edge progressive horizontal spacing calculated from the full container width
     * so 5–6 fanned cards cleanly fill both left and right wings out to the screen edges.
     */
    fun translationXPx(delta: Float, containerWidthPx: Float, cardWidthPx: Float): Float {
        val a = abs(delta)
        if (a < 0.0001f) return 0f
        val sign = if (delta < 0f) -1f else 1f
        val halfWidth = (containerWidthPx * 0.5f).coerceAtLeast(cardWidthPx * 1.5f)
        val firstSlot = maxOf(cardWidthPx * 0.90f, halfWidth * 0.29f)
            .coerceAtMost(halfWidth * 0.39f)
        if (a <= 1f) {
            return sign * (a * firstSlot)
        }
        val wingTargetAt6 = maxOf(halfWidth * 1.02f, firstSlot + cardWidthPx * 2.2f)
        val wingSpan = (wingTargetAt6 - firstSlot).coerceAtLeast(cardWidthPx)
        val extra = a - 1f
        val t = (extra / 5f).coerceAtMost(1f)
        val curved = t * (1.14f - 0.14f * t)
        val overflow = (extra - 5f).coerceAtLeast(0f) * (wingSpan * 0.14f)
        return sign * (firstSlot + wingSpan * curved + overflow)
    }

    /**
     * Pixels per single index step for true 1:1 finger-speed touch dragging.
     */
    fun dragPixelsPerCard(containerWidthPx: Float, cardWidthPx: Float): Float =
        translationXPx(1f, containerWidthPx, cardWidthPx).coerceAtLeast(1f)

    /**
     * Strong hero contrast: center `1.28f`, immediate neighbors `0.72f`,
     * stepping smoothly down to `0.54f` along the centered horizontal midline.
     */
    fun scale(delta: Float): Float {
        val a = abs(delta)
        return if (a <= 1f) {
            val eased = (1f - cos(a * PI.toFloat())) * 0.5f
            HERO_SCALE - (HERO_SCALE - NEIGHBOR_SCALE) * eased
        } else {
            val extra = (a - 1f).coerceAtMost(4f)
            (NEIGHBOR_SCALE - extra * 0.045f).coerceAtLeast(MIN_WING_SCALE)
        }
    }

    /**
     * Every card stays 100% solid opaque so artwork never bleeds through to cards behind.
     */
    fun layerAlpha(delta: Float): Float = 1f

    /**
     * Dramatic progressive black overlay scrim dimming receding wing cards:
     * `0 -> 0f`, `±1 -> 0.32f`, `±2 -> 0.56f`, `±3 -> 0.73f`, ramping smoothly up to `0.85f`.
     */
    fun dimScrimAlpha(delta: Float): Float {
        val a = abs(delta)
        return when {
            a <= 1f -> a * 0.32f
            a <= 2f -> 0.32f + (a - 1f) * 0.24f
            a <= 3f -> 0.56f + (a - 2f) * 0.17f
            else -> (0.73f + (a - 3f) * 0.06f).coerceAtMost(0.85f)
        }
    }

    /**
     * Side cards show bold macro zoomed-in artwork (`1.55x`), smoothly zooming out
     * to reveal the full picture (`1.0x`) as the card arrives in the center hero slot.
     */
    fun artworkZoomScale(delta: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion) return 1f
        val t = abs(delta).coerceIn(0f, 1f)
        val eased = (1f - cos(t * PI.toFloat())) * 0.5f
        return 1f + (SIDE_ARTWORK_ZOOM - 1f) * eased
    }

    /**
     * Subtle inner shadow-box parallax shifting hardware art relative to its backing card.
     */
    fun artworkParallaxPx(delta: Float, cardWidthPx: Float, reduceMotion: Boolean = false): Float =
        if (reduceMotion) 0f else delta.coerceIn(-2f, 2f) * cardWidthPx * 0.085f

    /**
     * Physical 3D extruded side-edge/spine thickness widening smoothly as cards tilt.
     */
    fun slabEdgeThicknessPx(delta: Float, maxThicknessPx: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.04f) return 0f
        val t = abs(delta).coerceIn(0f, 1.5f) / 1.5f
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
 * 60fps edge-to-edge 3D physical Cover-Flow console carousel:
 * - Solid 3D slab thickness edges, inner artwork parallax, dynamic diagonal glass sheen,
 *   and grounded center floor shadow/reflection — all in GPU draw phase.
 * - Side cards zoom into hardware artwork (`1.55x`) and smoothly zoom out to full picture (`1.0x`)
 *   in the larger center hero slot with a razor-thin `1dp` translucent gradient hairline.
 * - Official crisp white vector console logo replaces the text title below the card alongside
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
    val deckSpring = remember {
        spring<Float>(
            dampingRatio = 0.85f,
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
        } else {
            deckPosition.animateTo(
                targetValue = targetIndex.toFloat(),
                animationSpec = deckSpring,
                initialVelocity = initialVelocity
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

    val cardShape = remember { RoundedCornerShape(16.dp) }
    val cornerRadiusDp = 16.dp

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Full-width edge-to-edge 3D Cover-Flow Stage
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val cardHeight = ((maxHeight - 14.dp) / CoverFlowDeckMath.HERO_SCALE)
                .coerceIn(124.dp, 310.dp)
            val cardWidth = (cardHeight * CoverFlowDeckMath.CARD_ASPECT_RATIO)
                .coerceAtMost((maxWidth * 0.36f) / CoverFlowDeckMath.HERO_SCALE)
            val cardWidthPx = with(density) { cardWidth.toPx() }.coerceAtLeast(1f)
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
                for (index in visibleRange) {
                    val item = items[index]
                    key(item.id) {
                        val content = remember(item) { resolveCardContent(item) }
                        CoverFlowDeckCard(
                            index = index,
                            deckPositionProvider = { deckPosition.value },
                            reduceMotion = reduceMotion,
                            content = content,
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

        // Focused Center Console Official Logo + Single Compact Metadata Line (debounced slow fade)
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
                .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 14.dp),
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
                    val customLogoReq = remember(meta.logoUrl, context) {
                        meta.logoUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(480, 140)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                    }
                    val bundledLogoRes = remember(meta.consoleId) {
                        ConsoleBundledArtwork.logoRes(meta.consoleId)
                    }
                    val bundledLogoReq = remember(bundledLogoRes, context) {
                        bundledLogoRes?.let { resId ->
                            ImageRequest.Builder(context)
                                .data(resId)
                                .size(512, 160)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                    }
                    val activeLogoReq = customLogoReq ?: bundledLogoReq

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (activeLogoReq != null) {
                            AsyncImage(
                                model = activeLogoReq,
                                contentDescription = meta.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .height(30.dp)
                            )
                        } else {
                            Text(
                                text = meta.title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 22.sp,
                                    lineHeight = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = LauncherColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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

    val photoRequest = remember(content.photoUrl, context) {
        content.photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(440, 660)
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

    val cardBrush = remember(style, theme.surfaceVariant, theme.backgroundElevated) {
        Brush.verticalGradient(
            0.0f to style.primaryAccent.copy(alpha = 0.28f),
            0.52f to theme.surfaceVariant.copy(alpha = 0.96f),
            1.0f to theme.backgroundElevated
        )
    }
    val photoScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.14f),
            0.60f to Color.Black.copy(alpha = 0.08f),
            1.0f to Color.Black.copy(alpha = 0.42f)
        )
    }
    val slabEdgeBrush = remember(style.primaryAccent) {
        Brush.verticalGradient(
            0.0f to Color(0xFF0B0E14),
            0.22f to Color(0xFF2B3242),
            0.50f to style.primaryAccent.copy(alpha = 0.36f),
            0.80f to Color(0xFF1C222E),
            1.0f to Color(0xFF06080D)
        )
    }
    val centerHairlineBrush = remember(style.primaryAccent) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.62f),
            0.50f to style.primaryAccent.copy(alpha = 0.48f),
            1.0f to Color.White.copy(alpha = 0.24f)
        )
    }
    val cardDescription = remember(content.title, content.compactMetaLine) {
        listOf(content.title, content.compactMetaLine)
            .filter { it.isNotBlank() }
            .joinToString(", ")
    }

    Box(
        modifier = Modifier
            .zIndex(zIndexValue)
            .size(width = cardWidth, height = cardHeight)
            .graphicsLayer {
                val delta = index - deckPositionProvider()
                val absDelta = abs(delta)
                val s = CoverFlowDeckMath.scale(delta)
                val centerProximity = (1f - absDelta / 0.38f).coerceIn(0f, 1f)

                translationX = CoverFlowDeckMath.translationXPx(delta, containerWidthPx, cardWidthPx)
                translationY = 0f
                scaleX = s
                scaleY = s
                rotationY = CoverFlowDeckMath.rotationYDegrees(delta, reduceMotion)
                cameraDistance = 12.5f * density
                alpha = CoverFlowDeckMath.layerAlpha(delta)

                shadowElevation = if (centerProximity > 0f) 20.dp.toPx() * centerProximity else 0f
                shape = cardShape
                clip = false
                spotShadowColor = Color.Black.copy(alpha = 0.78f)
                ambientShadowColor = Color.Black.copy(alpha = 0.56f)
            }
            .drawBehind {
                val delta = index - deckPositionProvider()
                val absDelta = abs(delta)
                val centerProximity = (1f - absDelta / 0.45f).coerceIn(0f, 1f)
                val cr = cornerRadiusDp.toPx()

                // Grounded 3D floor shadow & subtle platform reflection beneath floating center hero card
                if (centerProximity > 0.02f) {
                    val floorCenter = Offset(size.width * 0.5f, size.height + 10.dp.toPx())
                    val shadowW = size.width * 0.92f
                    val shadowH = 18.dp.toPx()
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.52f * centerProximity),
                                Color.Transparent
                            ),
                            center = floorCenter,
                            radius = shadowW * 0.5f
                        ),
                        topLeft = Offset(floorCenter.x - shadowW * 0.5f, floorCenter.y - shadowH * 0.5f),
                        size = Size(shadowW, shadowH)
                    )
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                style.primaryAccent.copy(alpha = 0.20f * centerProximity),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height + 4.dp.toPx()),
                            radius = size.width * 0.46f
                        ),
                        topLeft = Offset(size.width * 0.08f, size.height - 2.dp.toPx()),
                        size = Size(size.width * 0.84f, 14.dp.toPx())
                    )
                }

                // Physical 3D extruded slab thickness edge/spine widening as the card tilts
                val edgeThickness = CoverFlowDeckMath.slabEdgeThicknessPx(
                    delta = delta,
                    maxThicknessPx = 8.5.dp.toPx(),
                    reduceMotion = reduceMotion
                )
                if (edgeThickness > 0.4f) {
                    val insetOverlap = 3.dp.toPx()
                    val edgeX = if (delta < 0f) -edgeThickness + insetOverlap else size.width - insetOverlap
                    drawRoundRect(
                        brush = slabEdgeBrush,
                        topLeft = Offset(edgeX, 2.dp.toPx()),
                        size = Size(edgeThickness + insetOverlap, size.height - 4.dp.toPx()),
                        cornerRadius = CornerRadius(cr * 0.55f)
                    )
                    val rimX = if (delta < 0f) edgeX + 1.dp.toPx() else edgeX + edgeThickness + insetOverlap - 1.dp.toPx()
                    drawLine(
                        color = Color.White.copy(alpha = 0.24f),
                        start = Offset(rimX, cr * 0.5f),
                        end = Offset(rimX, size.height - cr * 0.5f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = cardDescription
            }
            .consoleClickable(onClick = onClick)
            .clip(cardShape)
            // Solid 100% opaque base surface guarantees zero bleed-through from cards stacked behind.
            .background(opaqueBaseColor)
            .background(cardBrush)
            .drawWithContent {
                drawContent()

                val delta = index - deckPositionProvider()
                val absDelta = abs(delta)
                val centerFactor = (1f - absDelta).coerceIn(0f, 1f)
                val cr = cornerRadiusDp.toPx()

                // Dynamic 3D diagonal glass sheen sweeping smoothly across the card face on rotation
                if (!reduceMotion) {
                    val sheenCenterX = size.width * (0.5f - delta * 0.38f)
                    val sheenBand = size.width * 0.52f
                    val sheenStrength = (0.16f - absDelta * 0.025f).coerceIn(0.04f, 0.16f)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = sheenStrength),
                                Color.Transparent
                            ),
                            start = Offset(sheenCenterX - sheenBand, 0f),
                            end = Offset(sheenCenterX + sheenBand, size.height)
                        ),
                        cornerRadius = CornerRadius(cr)
                    )
                }

                // Dramatic progressive black overlay scrim dimming receding wing cards (NOT card alpha)
                val dim = CoverFlowDeckMath.dimScrimAlpha(delta)
                if (dim > 0.005f) {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = dim),
                        cornerRadius = CornerRadius(cr)
                    )
                }

                // Subtle perimeter bevel separating stacked cards
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f),
                    cornerRadius = CornerRadius(cr),
                    style = Stroke(width = 0.75.dp.toPx())
                )

                // Crisp bright catchlight on the angled outer edge
                if (absDelta > 0.08f) {
                    val edgeX = if (delta < 0f) 1.dp.toPx() else size.width - 1.dp.toPx()
                    drawLine(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.22f to Color.White.copy(alpha = 0.38f),
                            0.72f to style.primaryAccent.copy(alpha = 0.24f),
                            1.0f to Color.Transparent
                        ),
                        start = Offset(edgeX, cr * 0.5f),
                        end = Offset(edgeX, size.height - cr * 0.5f),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Razor-thin 1dp translucent white-to-platform-accent gradient hairline on focused hero card
                if (centerFactor > 0.02f) {
                    drawRoundRect(
                        brush = centerHairlineBrush,
                        alpha = centerFactor,
                        cornerRadius = CornerRadius(cr),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
    ) {
        // Inner parallax + macro zoom-in (wings: 1.55x) -> zoom-out (center: 1.0x) artwork layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val delta = index - deckPositionProvider()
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
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(photoScrim)
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                style.primaryAccent.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.48f),
                            radius = size.width * 0.78f
                        )
                    )
                }
                if (bundledArtRequest != null) {
                    AsyncImage(
                        model = bundledArtRequest,
                        contentDescription = content.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = cardWidth * 0.08f, vertical = cardHeight * 0.10f)
                    )
                } else {
                    val emblemModifier = Modifier
                        .size(width = cardWidth * 0.74f, height = cardHeight * 0.44f)
                    if (content.consoleId != null) {
                        ConsoleHardwareEmblem(
                            consoleId = content.consoleId,
                            primaryAccent = style.primaryAccent,
                            secondaryAccent = style.secondaryAccent,
                            strokeAlpha = 0.94f,
                            modifier = emblemModifier
                        )
                    } else if (content.silhouette != null) {
                        ConsoleSilhouetteEmblem(
                            silhouette = content.silhouette,
                            primaryAccent = style.primaryAccent,
                            secondaryAccent = style.secondaryAccent,
                            strokeAlpha = 0.94f,
                            modifier = emblemModifier
                        )
                    }
                }
            }
        }
    }
}
