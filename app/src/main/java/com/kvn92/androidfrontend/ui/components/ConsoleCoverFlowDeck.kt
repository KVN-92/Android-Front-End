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
 * Pure-Kotlin geometry and scrim curves for the 3D fanned Cover-Flow console deck.
 * Zero Android/Compose dependencies so math curves can be unit-tested directly.
 */
object CoverFlowDeckMath {
    const val VISIBLE_HALF_WINDOW = 6
    const val CARD_ASPECT_RATIO = 2f / 3f
    const val HERO_SCALE = 1.22f
    const val NEIGHBOR_SCALE = 0.76f
    const val MIN_WING_SCALE = 0.60f

    fun visibleIndexRange(centerIndex: Int, itemCount: Int): IntRange {
        if (itemCount <= 0) return IntRange.EMPTY
        val safeCenter = centerIndex.coerceIn(0, itemCount - 1)
        val start = (safeCenter - VISIBLE_HALF_WINDOW).coerceAtLeast(0)
        val end = (safeCenter + VISIBLE_HALF_WINDOW).coerceAtMost(itemCount - 1)
        return start..end
    }

    /**
     * Compose/Android `RenderNode.rotationY` angles:
     * - Left wing (`delta < 0`): positive degrees (`+56°..+65°`), facing inward right.
     * - Center (`delta == 0`): `0°`, facing straight forward.
     * - Right wing (`delta > 0`): negative degrees (`-56°..-65°`), facing inward left.
     */
    fun rotationYDegrees(delta: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.0001f) return 0f
        val a = abs(delta)
        val sign = if (delta < 0f) -1f else 1f
        val firstStep = a.coerceAtMost(1f)
        val extra = (a - 1f).coerceAtLeast(0f).coerceAtMost(4f)
        val magnitude = ((firstStep * 56f) + (extra * 2.25f)).coerceAtMost(65f)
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
        val firstSlot = maxOf(cardWidthPx * 0.86f, halfWidth * 0.28f)
            .coerceAtMost(halfWidth * 0.38f)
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
     * Dramatic hero contrast: center `1.22f`, immediate neighbors `0.76f`,
     * stepping smoothly down to `0.60f` along the centered horizontal midline.
     */
    fun scale(delta: Float): Float {
        val a = abs(delta)
        return if (a <= 1f) {
            val eased = (1f - cos(a * PI.toFloat())) * 0.5f
            HERO_SCALE - (HERO_SCALE - NEIGHBOR_SCALE) * eased
        } else {
            val extra = (a - 1f).coerceAtMost(4f)
            (NEIGHBOR_SCALE - extra * 0.04f).coerceAtLeast(MIN_WING_SCALE)
        }
    }

    /**
     * Every card stays 100% solid opaque so artwork never bleeds through to cards behind.
     */
    fun layerAlpha(delta: Float): Float = 1f

    /**
     * Progressive black overlay scrim dimming cards further from center:
     * `0 -> 0f`, `±1 -> 0.18f`, `±2 -> 0.36f`, `±3 -> 0.50f`, ramping smoothly up to `0.64f`.
     */
    fun dimScrimAlpha(delta: Float): Float {
        val a = abs(delta)
        return when {
            a <= 2f -> a * 0.18f
            a <= 3f -> 0.36f + (a - 2f) * 0.14f
            else -> (0.50f + (a - 3f) * 0.07f).coerceAtMost(0.64f)
        }
    }

    fun zIndexFor(index: Int, windowCenterIndex: Int): Float =
        -abs(index - windowCenterIndex).toFloat()
}

private data class CoverFlowCardContent(
    val title: String,
    val secondaryLine: String,
    val countLine: String,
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
        val secondary = listOfNotNull(
            console.manufacturer.takeIf { it.isNotBlank() },
            console.releaseYear.takeIf { it > 0 }?.toString()
        ).joinToString("  •  ")
        CoverFlowCardContent(
            title = console.name,
            secondaryLine = secondary,
            countLine = gameCountLabel(console.gameCount),
            shortLabel = console.shortName.ifBlank { console.name },
            logoUrl = console.logoUrl,
            photoUrl = console.photoUrl,
            consoleId = console.id,
            silhouette = null,
            style = ConsolePlatformPalette.forConsoleId(console.id)
        )
    }
    is LibraryDeckItem.BuiltInFolder -> {
        CoverFlowCardContent(
            title = item.kind.title,
            secondaryLine = item.kind.subtitle,
            countLine = gameCountLabel(item.gameCount),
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
            secondaryLine = "Custom Collection",
            countLine = gameCountLabel(item.gameCount),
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
 * 60fps edge-to-edge 3D fanned Cover-Flow console folder carousel.
 * All per-frame transforms (`translationX`, `scale`, `rotationY`, hero glow,
 * black dimming scrim, and bevel/spine highlights) are evaluated strictly in the
 * draw/GPU phase (`graphicsLayer`, `drawBehind`, `drawWithContent`) from a single
 * continuous float index with zero relayout or recomposition while scrolling.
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
            val cardHeight = ((maxHeight - 28.dp) / CoverFlowDeckMath.HERO_SCALE)
                .coerceIn(112.dp, 260.dp)
            val cardWidth = (cardHeight * CoverFlowDeckMath.CARD_ASPECT_RATIO)
                .coerceAtMost((maxWidth * 0.34f) / CoverFlowDeckMath.HERO_SCALE)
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

        // Focused Center Console Metadata (3 clean lines, debounced with slow graceful fade)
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
                .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 30.dp),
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
                contentKey = { Triple(it?.title, it?.secondaryLine, it?.countLine) },
                label = "coverFlowFocusedMetadata"
            ) { meta ->
                if (meta != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = meta.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 23.sp,
                                lineHeight = 27.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = LauncherColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (meta.secondaryLine.isNotBlank()) {
                            Text(
                                text = meta.secondaryLine,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = LauncherColors.TextSecondary.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = meta.countLine,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = LauncherColors.TextMuted.copy(alpha = 0.92f),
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
                .size(360, 540)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val logoRequest = remember(content.logoUrl, context) {
        content.logoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(320, 140)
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
                .size(480, 480)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val bundledLogoRes = remember(content.consoleId) {
        ConsoleBundledArtwork.logoRes(content.consoleId)
    }
    val bundledLogoRequest = remember(bundledLogoRes, context) {
        bundledLogoRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(360, 160)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val cardBrush = remember(style, theme.surfaceVariant, theme.backgroundElevated) {
        Brush.verticalGradient(
            0.0f to style.primaryAccent.copy(alpha = 0.28f),
            0.48f to theme.surfaceVariant.copy(alpha = 0.96f),
            1.0f to theme.backgroundElevated
        )
    }
    val photoScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.20f),
            0.52f to Color.Black.copy(alpha = 0.14f),
            0.78f to Color.Black.copy(alpha = 0.60f),
            1.0f to Color.Black.copy(alpha = 0.88f)
        )
    }
    val leadingSpineBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.18f to Color.White.copy(alpha = 0.65f),
            0.68f to Color.White.copy(alpha = 0.35f),
            1.0f to Color.Transparent
        )
    }
    val innerBevelBrush = remember(style.primaryAccent) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.22f to Color.White.copy(alpha = 0.45f),
            0.66f to style.primaryAccent.copy(alpha = 0.30f),
            1.0f to Color.Transparent
        )
    }
    val cardDescription = remember(content.title, content.secondaryLine, content.countLine) {
        listOf(content.title, content.secondaryLine, content.countLine)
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
                val centerProximity = (1f - absDelta / 0.35f).coerceIn(0f, 1f)

                translationX = CoverFlowDeckMath.translationXPx(delta, containerWidthPx, cardWidthPx)
                translationY = 0f
                scaleX = s
                scaleY = s
                rotationY = CoverFlowDeckMath.rotationYDegrees(delta, reduceMotion)
                cameraDistance = 9f * density
                alpha = CoverFlowDeckMath.layerAlpha(delta)

                // Subtle drop shadow strictly on the flat center hero card — zero cost on tilted wings.
                shadowElevation = if (centerProximity > 0f) 16.dp.toPx() * centerProximity else 0f
                shape = cardShape
                clip = false
                spotShadowColor = Color.Black.copy(alpha = 0.72f)
                ambientShadowColor = Color.Black.copy(alpha = 0.50f)
            }
            .drawBehind {
                val absDelta = abs(index - deckPositionProvider())
                val centerFactor = (1f - absDelta).coerceIn(0f, 1f)
                if (centerFactor > 0.02f) {
                    val cr = cornerRadiusDp.toPx()
                    val haloOutset = 4.5.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f * centerFactor),
                        topLeft = Offset(-haloOutset, -haloOutset),
                        size = Size(size.width + haloOutset * 2f, size.height + haloOutset * 2f),
                        cornerRadius = CornerRadius(cr + haloOutset),
                        style = Stroke(width = 7.dp.toPx())
                    )
                    val rimOutset = 1.5.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.72f * centerFactor),
                        topLeft = Offset(-rimOutset, -rimOutset),
                        size = Size(size.width + rimOutset * 2f, size.height + rimOutset * 2f),
                        cornerRadius = CornerRadius(cr + rimOutset),
                        style = Stroke(width = 2.25.dp.toPx())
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

                // Progressive black overlay scrim dimming cards further from center (NOT card alpha)
                val dim = CoverFlowDeckMath.dimScrimAlpha(delta)
                if (dim > 0.005f) {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = dim),
                        cornerRadius = CornerRadius(cr)
                    )
                }

                // Thin perimeter bevel hairline separating stacked cards
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    cornerRadius = CornerRadius(cr),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Crisp bright bevel/spine highlights along angled card edges so 3D silhouettes pop
                if (absDelta > 0.08f) {
                    val spineWidth = 2.25.dp.toPx()
                    val innerWidth = 1.5.dp.toPx()
                    val outerX = if (delta < 0f) spineWidth * 0.5f else size.width - spineWidth * 0.5f
                    val innerX = if (delta < 0f) size.width - innerWidth * 0.5f else innerWidth * 0.5f
                    drawLine(
                        brush = leadingSpineBrush,
                        start = Offset(outerX, cr * 0.5f),
                        end = Offset(outerX, size.height - cr * 0.5f),
                        strokeWidth = spineWidth
                    )
                    drawLine(
                        brush = innerBevelBrush,
                        start = Offset(innerX, cr * 0.6f),
                        end = Offset(innerX, size.height - cr * 0.6f),
                        strokeWidth = innerWidth
                    )
                }

                // Crisp bright white hero focus border when centered
                if (centerFactor > 0.02f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.96f * centerFactor),
                        cornerRadius = CornerRadius(cr),
                        style = Stroke(width = 2.25.dp.toPx())
                    )
                }
            }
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
            // Subtle platform spotlight behind hardware illustration or emblem
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            style.primaryAccent.copy(alpha = 0.24f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.37f),
                        radius = size.width * 0.72f
                    )
                )
            }
            if (bundledArtRequest != null) {
                AsyncImage(
                    model = bundledArtRequest,
                    contentDescription = content.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = cardHeight * 0.10f,
                            start = cardWidth * 0.08f,
                            end = cardWidth * 0.08f
                        )
                        .fillMaxWidth()
                        .height(cardHeight * 0.54f)
                )
            } else {
                val emblemModifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = cardHeight * 0.18f)
                    .size(width = cardWidth * 0.78f, height = cardHeight * 0.38f)
                if (content.consoleId != null) {
                    ConsoleHardwareEmblem(
                        consoleId = content.consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.92f,
                        modifier = emblemModifier
                    )
                } else if (content.silhouette != null) {
                    ConsoleSilhouetteEmblem(
                        silhouette = content.silhouette,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.92f,
                        modifier = emblemModifier
                    )
                }
            }
        }

        // Uniform centered logo band inside every portrait card frame
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(cardHeight * 0.30f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            val activeLogoRequest = logoRequest ?: bundledLogoRequest
            if (activeLogoRequest != null) {
                AsyncImage(
                    model = activeLogoRequest,
                    contentDescription = content.shortLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .widthIn(max = cardWidth * 0.80f)
                        .height((cardHeight * 0.16f).coerceIn(24.dp, 46.dp))
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = content.shortLabel.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = when {
                                content.shortLabel.length >= 7 -> 13.sp
                                content.shortLabel.length >= 5 -> 16.sp
                                else -> 19.sp
                            },
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        ),
                        color = Color.White.copy(alpha = 0.96f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(style.primaryAccent.copy(alpha = 0.94f))
                    )
                }
            }
        }
    }
}
