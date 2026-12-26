package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure-Kotlin geometry and opacity curves for the 3D fanned cover-flow console deck.
 * Zero Android/Compose dependencies so math curves can be unit-tested directly.
 */
object CoverFlowDeckMath {
    const val VISIBLE_HALF_WINDOW = 5
    const val CARD_ASPECT_RATIO = 2f / 3f

    fun visibleIndexRange(centerIndex: Int, itemCount: Int): IntRange {
        if (itemCount <= 0) return IntRange.EMPTY
        val safeCenter = centerIndex.coerceIn(0, itemCount - 1)
        val start = (safeCenter - VISIBLE_HALF_WINDOW).coerceAtLeast(0)
        val end = (safeCenter + VISIBLE_HALF_WINDOW).coerceAtMost(itemCount - 1)
        return start..end
    }

    /**
     * Compose/Android `RenderNode.rotationY` angles:
     * - Left wing (`delta < 0`): positive degrees, rotating inward toward the right.
     * - Center (`delta == 0`): 0°, facing straight forward.
     * - Right wing (`delta > 0`): negative degrees, rotating inward toward the left.
     */
    fun rotationYDegrees(delta: Float, reduceMotion: Boolean = false): Float {
        if (reduceMotion || abs(delta) < 0.0001f) return 0f
        val a = abs(delta)
        val sign = if (delta < 0f) -1f else 1f
        val magnitude = (a.coerceAtMost(1f) * 28f) + ((a - 1f).coerceAtLeast(0f).coerceAtMost(4f) * 4f)
        return -sign * magnitude
    }

    /**
     * Tightly overlapping fanned horizontal spacing measured in card widths.
     * Strictly monotonic with 0f at center so cards tuck cleanly behind one another.
     */
    fun translationXPx(delta: Float, cardWidthPx: Float): Float {
        val a = abs(delta)
        val sign = if (delta < 0f) -1f else 1f
        val unit = if (a <= 1f) {
            a * 0.62f
        } else {
            val extra = a - 1f
            val capped = extra.coerceAtMost(4f)
            val overflow = (extra - 4f).coerceAtLeast(0f)
            0.62f + capped * 0.40f - (capped * capped) * 0.022f + overflow * 0.22f
        }
        return sign * unit * cardWidthPx
    }

    fun scale(delta: Float): Float =
        (1f - abs(delta).coerceAtMost(1f) * 0.14f - (abs(delta) - 1f).coerceAtLeast(0f) * 0.068f)
            .coerceIn(0.55f, 1f)

    /**
     * Keep inner wings nearly opaque so overlapping cases don't ghost through each other,
     * fading outer wings gently into the dark edges.
     */
    fun layerAlpha(delta: Float): Float {
        val a = abs(delta)
        return when {
            a <= 2.2f -> 1f - a * 0.03f
            a <= 5.3f -> ((1f - (a - 2.2f) / 3.1f) * 0.934f).coerceIn(0f, 1f)
            else -> 0f
        }
    }

    fun dimScrimAlpha(delta: Float): Float =
        (abs(delta) * 0.135f).coerceIn(0f, 0.56f)

    fun zIndexFor(index: Int, windowCenterIndex: Int): Float =
        100f - abs(index - windowCenterIndex).toFloat()
}

private data class CoverFlowCardContent(
    val title: String,
    val shortLabel: String,
    val logoUrl: String?,
    val photoUrl: String?,
    val consoleId: String?,
    val silhouette: ConsoleHardwareSilhouette?,
    val style: PlatformVisualStyle,
    val metadataLine: String
)

private fun gameCountLabel(count: Int): String = if (count == 1) "1 Game" else "$count Games"

private fun resolveCardContent(item: LibraryDeckItem): CoverFlowCardContent = when (item) {
    is LibraryDeckItem.ConsoleDeck -> {
        val console = item.console
        val meta = listOfNotNull(
            console.releaseYear.takeIf { it > 0 }?.toString(),
            console.manufacturer.takeIf { it.isNotBlank() },
            gameCountLabel(console.gameCount)
        ).joinToString("  •  ")
        CoverFlowCardContent(
            title = console.name,
            shortLabel = console.shortName.ifBlank { console.name },
            logoUrl = console.logoUrl,
            photoUrl = console.photoUrl,
            consoleId = console.id,
            silhouette = null,
            style = ConsolePlatformPalette.forConsoleId(console.id),
            metadataLine = meta
        )
    }
    is LibraryDeckItem.BuiltInFolder -> {
        CoverFlowCardContent(
            title = item.kind.title,
            shortLabel = item.kind.badgeText,
            logoUrl = null,
            photoUrl = null,
            consoleId = null,
            silhouette = item.kind.silhouette,
            style = ConsolePlatformPalette.forConsoleId(item.kind.paletteKey),
            metadataLine = "${item.kind.subtitle}  •  ${gameCountLabel(item.gameCount)}"
        )
    }
    is LibraryDeckItem.CustomCollectionFolder -> {
        CoverFlowCardContent(
            title = item.collection.name,
            shortLabel = "LIST",
            logoUrl = null,
            photoUrl = null,
            consoleId = null,
            silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
            style = ConsolePlatformPalette.forConsoleId("folder_collection"),
            metadataLine = "Custom Collection  •  ${gameCountLabel(item.gameCount)}"
        )
    }
}

/**
 * 60fps 3D fanned cover-flow console folder carousel.
 * All per-frame transforms (`translationX`, `translationY`, `scale`, `rotationY`, `alpha`,
 * focus glow, dimming veil, and spine edge highlights) are evaluated strictly in the
 * draw/GPU phase (`graphicsLayer`, `drawBehind`, `drawWithContent`) with zero relayout
 * or recomposition while scrolling.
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
    val latestSafeFocused by rememberUpdatedState(safeFocused)
    val latestLocalTouchIndex by rememberUpdatedState(localTouchIndex)
    val deckPosition = remember { Animatable(safeFocused.toFloat()) }

    // Any D-pad / analog stick update from ViewModel immediately restores controller authority.
    LaunchedEffect(safeFocused, items.size) {
        localTouchIndex = null
        latestOnVisualCenterChange(null)
    }

    val targetIndex = (localTouchIndex ?: safeFocused).coerceIn(0, items.lastIndex)
    val deckSpring = remember {
        spring<Float>(
            dampingRatio = 0.82f,
            stiffness = 460f
        )
    }

    LaunchedEffect(targetIndex, reduceMotion) {
        if (reduceMotion) {
            deckPosition.snapTo(targetIndex.toFloat())
        } else {
            deckPosition.animateTo(targetIndex.toFloat(), deckSpring)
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
        // Top 3D Cover-Flow Stage
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val cardHeight = (maxHeight - 26.dp).coerceIn(136.dp, 330.dp)
            val cardWidth = (cardHeight * CoverFlowDeckMath.CARD_ASPECT_RATIO)
                .coerceAtMost(maxWidth * 0.42f)
            val cardWidthPx = with(density) { cardWidth.toPx() }.coerceAtLeast(1f)
            val visibleRange = CoverFlowDeckMath.visibleIndexRange(windowCenterIndex, items.size)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(items.size, cardWidthPx, reduceMotion) {
                        val velocityTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                velocityTracker.resetTracking()
                            },
                            onDragEnd = {
                                val vx = velocityTracker.calculateVelocity().x
                                val flickSteps = (-vx / (cardWidthPx * 4.5f)).coerceIn(-3f, 3f)
                                val nextIdx = (deckPosition.value + flickSteps)
                                    .roundToInt()
                                    .coerceIn(0, items.lastIndex)
                                val prevTarget = (latestLocalTouchIndex ?: latestSafeFocused).coerceIn(0, items.lastIndex)
                                localTouchIndex = nextIdx
                                if (nextIdx == prevTarget) {
                                    coroutineScope.launch {
                                        if (reduceMotion) {
                                            deckPosition.snapTo(nextIdx.toFloat())
                                        } else {
                                            deckPosition.animateTo(nextIdx.toFloat(), deckSpring)
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                val prevTarget = (latestLocalTouchIndex ?: latestSafeFocused).coerceIn(0, items.lastIndex)
                                coroutineScope.launch {
                                    if (reduceMotion) {
                                        deckPosition.snapTo(prevTarget.toFloat())
                                    } else {
                                        deckPosition.animateTo(prevTarget.toFloat(), deckSpring)
                                    }
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val dragStep = dragAmount / (cardWidthPx * 0.72f)
                                val nextPos = (deckPosition.value - dragStep).coerceIn(0f, items.lastIndex.toFloat())
                                coroutineScope.launch {
                                    deckPosition.snapTo(nextPos)
                                }
                            }
                        )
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

        // Focused Center Console Metadata directly beneath the center card
        val activeItem = items.getOrNull(windowCenterIndex) ?: items.getOrNull(targetIndex)
        val activeMeta = remember(activeItem) { activeItem?.let { resolveCardContent(it) } }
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
                        fadeIn(tween(130)) togetherWith fadeOut(tween(100))
                    }
                },
                contentKey = { it?.title to it?.metadataLine },
                label = "coverFlowFocusedMetadata"
            ) { meta ->
                if (meta != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = meta.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 22.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = LauncherColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = meta.metadataLine,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = LauncherColors.TextSecondary.copy(alpha = 0.90f),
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
    cardWidthPx: Float,
    cardShape: RoundedCornerShape,
    cornerRadiusDp: Dp,
    zIndexValue: Float,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val style = content.style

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

    val cardBrush = remember(style, theme.surfaceVariant, theme.backgroundElevated) {
        Brush.verticalGradient(
            0.0f to style.primaryAccent.copy(alpha = 0.24f),
            0.48f to theme.surfaceVariant.copy(alpha = 0.92f),
            1.0f to theme.backgroundElevated.copy(alpha = 0.98f)
        )
    }
    val photoScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.24f),
            0.52f to Color.Black.copy(alpha = 0.16f),
            0.78f to Color.Black.copy(alpha = 0.62f),
            1.0f to Color.Black.copy(alpha = 0.88f)
        )
    }
    val spineBrush = remember(style.primaryAccent) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.22f to Color.White.copy(alpha = 0.44f),
            0.65f to style.primaryAccent.copy(alpha = 0.30f),
            1.0f to Color.Transparent
        )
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

                translationX = CoverFlowDeckMath.translationXPx(delta, cardWidthPx)
                translationY = (absDelta.coerceAtMost(5f) * 2.5f) * density
                scaleX = s
                scaleY = s
                rotationY = CoverFlowDeckMath.rotationYDegrees(delta, reduceMotion)
                cameraDistance = 12f * density
                alpha = CoverFlowDeckMath.layerAlpha(delta)

                // Light drop shadow strictly on the flat center card — zero cost on tilted wings.
                shadowElevation = if (centerProximity > 0f) 14.dp.toPx() * centerProximity else 0f
                shape = cardShape
                clip = false
                spotShadowColor = Color.Black.copy(alpha = 0.65f)
                ambientShadowColor = Color.Black.copy(alpha = 0.45f)
            }
            .drawBehind {
                val absDelta = abs(index - deckPositionProvider())
                val centerFactor = (1f - absDelta).coerceIn(0f, 1f)
                if (centerFactor > 0.02f) {
                    val cr = cornerRadiusDp.toPx()
                    val haloOutset = 4.5.dp.toPx()
                    drawRoundRect(
                        color = style.primaryAccent.copy(alpha = 0.24f * centerFactor),
                        topLeft = Offset(-haloOutset, -haloOutset),
                        size = Size(size.width + haloOutset * 2f, size.height + haloOutset * 2f),
                        cornerRadius = CornerRadius(cr + haloOutset),
                        style = Stroke(width = 6.dp.toPx())
                    )
                    val rimOutset = 1.5.dp.toPx()
                    drawRoundRect(
                        color = style.primaryAccent.copy(alpha = 0.62f * centerFactor),
                        topLeft = Offset(-rimOutset, -rimOutset),
                        size = Size(size.width + rimOutset * 2f, size.height + rimOutset * 2f),
                        cornerRadius = CornerRadius(cr + rimOutset),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = "${content.title}, ${content.metadataLine}"
            }
            .consoleClickable(onClick = onClick)
            .clip(cardShape)
            .background(cardBrush)
            .drawWithContent {
                drawContent()

                val delta = index - deckPositionProvider()
                val absDelta = abs(delta)
                val centerFactor = (1f - absDelta).coerceIn(0f, 1f)
                val cr = cornerRadiusDp.toPx()

                // Progressive dimming on tilted side cards so center always pops
                val dim = CoverFlowDeckMath.dimScrimAlpha(delta)
                if (dim > 0.005f) {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = dim),
                        cornerRadius = CornerRadius(cr)
                    )
                }

                // Subtle perimeter hairline separating stacked cards
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    cornerRadius = CornerRadius(cr),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Thin vertical light edge / spine highlight along inner overlapping border
                if (absDelta > 0.08f) {
                    val edgeWidth = 1.75.dp.toPx()
                    val edgeX = if (delta < 0f) size.width - edgeWidth * 0.5f else edgeWidth * 0.5f
                    drawLine(
                        brush = spineBrush,
                        start = Offset(edgeX, cr * 0.65f),
                        end = Offset(edgeX, size.height - cr * 0.65f),
                        strokeWidth = edgeWidth
                    )
                }

                // Crisp bright focus border + subtle top specular rim when centered
                if (centerFactor > 0.02f) {
                    drawRoundRect(
                        color = style.primaryAccent.copy(alpha = centerFactor),
                        cornerRadius = CornerRadius(cr),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.28f * centerFactor),
                        start = Offset(cr, 1.5.dp.toPx()),
                        end = Offset(size.width - cr, 1.5.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx()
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
            // Subtle platform spotlight behind etched hardware silhouette
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            style.primaryAccent.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.39f),
                        radius = size.width * 0.72f
                    )
                )
            }
            val emblemModifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = cardHeight * 0.20f)
                .size(width = cardWidth * 0.74f, height = cardHeight * 0.34f)
            if (content.consoleId != null) {
                ConsoleHardwareEmblem(
                    consoleId = content.consoleId,
                    primaryAccent = style.primaryAccent,
                    secondaryAccent = style.secondaryAccent,
                    strokeAlpha = 0.90f,
                    modifier = emblemModifier
                )
            } else if (content.silhouette != null) {
                ConsoleSilhouetteEmblem(
                    silhouette = content.silhouette,
                    primaryAccent = style.primaryAccent,
                    secondaryAccent = style.secondaryAccent,
                    strokeAlpha = 0.90f,
                    modifier = emblemModifier
                )
            }
        }

        // Uniform centered logo band inside every portrait card frame
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(cardHeight * 0.32f)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (logoRequest != null) {
                AsyncImage(
                    model = logoRequest,
                    contentDescription = content.shortLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .widthIn(max = cardWidth * 0.78f)
                        .height((cardHeight * 0.16f).coerceIn(28.dp, 52.dp))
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
                                content.shortLabel.length >= 7 -> 14.sp
                                content.shortLabel.length >= 5 -> 17.sp
                                else -> 20.sp
                            },
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        ),
                        color = Color.White.copy(alpha = 0.95f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(style.primaryAccent.copy(alpha = 0.92f))
                    )
                }
            }
        }
    }
}
