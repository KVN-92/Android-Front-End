package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.arcds.data.model.ConsoleHardwareSilhouette
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.ConsoleThemeTokens
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin transform math for the straight-on invisible horizontal cylinder list (`CylinderGameList`).
 * Free of Android/Compose imports so JVM unit tests can assert pitch, Z pop-out, culling, and dimming.
 */
object CylinderListMath {
    const val ANGULAR_STEP_DEG = 13.5f
    const val DEFAULT_RADIUS_DP = 320f
    const val CULL_ANGLE_DEG = 82f

    const val CENTER_SCALE = 1.34f
    const val CENTER_POP_Z_DP = 56f

    const val SPRING_DAMPING_RATIO = 0.64f
    const val SPRING_STIFFNESS = 460f

    const val ROW_HEIGHT_DP = 74f
    const val ROW_CORNER_RADIUS_DP = 14f
    const val ROW_WIDTH_FRACTION = 0.68f
    const val COMPACT_SPLIT_ROW_WIDTH_FRACTION = 0.72f

    const val THUMB_WIDTH_DP = 44f
    const val CONSOLE_THUMB_WIDTH_DP = 74f
    const val THUMB_HEIGHT_DP = 56f
    const val THUMB_CORNER_RADIUS_DP = 8f

    const val COMPOSE_CAMERA_DISTANCE_FACTOR = 16f

    data class CylinderRowTransform(
        val index: Int,
        val angleDeg: Float,
        val rotationXDeg: Float,
        val rotationYDeg: Float,
        val rotationZDeg: Float,
        val translationYPx: Float,
        val translationZPx: Float,
        val scale: Float,
        val alpha: Float,
        val dimOverlayAlpha: Float,
        val focusWeight: Float,
        val shadowElevationDp: Float,
        val zIndex: Float
    )

    fun visibleIndices(visualPosition: Float, count: Int): List<Int> {
        if (count <= 0) return emptyList()
        val out = ArrayList<Int>(minOf(count, 16))
        for (i in 0 until count) {
            val angleDeg = (i.toFloat() - visualPosition) * ANGULAR_STEP_DEG
            if (abs(angleDeg) <= CULL_ANGLE_DEG) {
                out += i
            }
        }
        return out
    }

    /**
     * Computes the straight-on horizontal cylinder transform for row [index] relative to [visualPosition].
     * Returns `null` once `|angle| > 82°` so off-drum rows are cleanly culled.
     *
     * Because Compose's `GraphicsLayerScope` has no perspective-projecting `translationZ` property,
     * positive `translationZ` pop-out is accurately mapped into pinhole perspective scale (`P / (P - z)`)
     * paired with elevated `shadowElevation`, `zIndex`, and gentle vertical parting of adjacent `±1` rows.
     */
    fun computeRowTransform(
        index: Int,
        visualPosition: Float,
        radiusPx: Float,
        centerPopZPx: Float,
        reduceMotion: Boolean = false,
        spotlightIntensity: Float = 1f,
        isLightTheme: Boolean = false
    ): CylinderRowTransform? {
        val delta = index.toFloat() - visualPosition
        val angleDeg = delta * ANGULAR_STEP_DEG
        if (abs(angleDeg) > CULL_ANGLE_DEG) return null

        val angleRad = angleDeg * (PI.toFloat() / 180f)
        val rotationXDeg = if (reduceMotion) 0f else -angleDeg
        val partingSign = when {
            delta > 0.001f -> 1f
            delta < -0.001f -> -1f
            else -> 0f
        }
        val neighborProximity = kotlin.math.exp(-((abs(delta) - 1f) * (abs(delta) - 1f)) * 1.4f) *
            (abs(delta) / 0.65f).coerceIn(0f, 1f)
        val partingPx = partingSign * (radiusPx * 0.055f) * neighborProximity
        val translationYPx = radiusPx * sin(angleRad) + partingPx

        val focusWeight = (1f - abs(delta)).coerceIn(0f, 1f)
        val smoothFocus = focusWeight * focusWeight * (3f - 2f * focusWeight)

        val surfaceZ = radiusPx * (cos(angleRad) - 1f)
        val translationZPx = surfaceZ + centerPopZPx * smoothFocus

        val perspP = (radiusPx * 2.8f).coerceAtLeast(centerPopZPx * 4f + 1f)
        val perspFactor = if (reduceMotion) {
            1f
        } else {
            (perspP / (perspP - translationZPx)).coerceIn(0.84f, 1.06f)
        }
        val distScale = 0.74f + 0.26f * cos(angleRad).coerceAtLeast(0f)
        val baseScale = distScale * (1f + (CENTER_SCALE - 1f) * smoothFocus)
        val finalScale = baseScale * perspFactor

        val normalizedAngle = (abs(angleDeg) / CULL_ANGLE_DEG).coerceIn(0f, 1f)
        val spot = spotlightIntensity.coerceIn(0f, 1f)
        val baseUnfocusedDim = (1f - smoothFocus) * (0.48f + 0.42f * normalizedAngle)
        val scrollDim = (1f - spot) * (0.48f * smoothFocus + 0.14f * (1f - smoothFocus))
        val dimOverlayAlpha = if (isLightTheme) 0f else (baseUnfocusedDim + scrollDim).coerceIn(0f, 0.92f)
        val alpha = if (isLightTheme) {
            (1f - normalizedAngle * 0.42f).coerceIn(0.45f, 1f)
        } else {
            (1f - normalizedAngle * 0.64f).coerceIn(0.18f, 1f)
        }
        val shadowElevationDp = 4f + 28f * smoothFocus
        val zIndex = 1000f - abs(delta) * 10f + smoothFocus * 50f

        return CylinderRowTransform(
            index = index,
            angleDeg = angleDeg,
            rotationXDeg = rotationXDeg,
            rotationYDeg = 0f,
            rotationZDeg = 0f,
            translationYPx = translationYPx,
            translationZPx = translationZPx,
            scale = finalScale,
            alpha = alpha,
            dimOverlayAlpha = dimOverlayAlpha,
            focusWeight = smoothFocus,
            shadowElevationDp = shadowElevationDp,
            zIndex = zIndex
        )
    }
}

@Immutable
data class CylinderListItem(
    val id: String,
    val title: String,
    val accentColor: Color,
    val boxArtUrl: String? = null,
    val bundledArtRes: Int? = null,
    val solidThumbBg: Color? = null,
    val consoleId: String? = null,
    val silhouette: ConsoleHardwareSilhouette? = null,
    val monogram: String = "",
    val fitThumbArt: Boolean = false,
    val isWideHardwareThumb: Boolean = false
)

/**
 * Sample dataset of 12 retro & modern console games with distinct accent colors so [CylinderGameList]
 * renders immediately in standalone previews.
 */
val sampleCylinderGames: List<CylinderListItem> = listOf(
    CylinderListItem(id = "chrono_trigger", title = "Chrono Trigger", accentColor = Color(0xFF8B7AE6), consoleId = "snes", monogram = "SNES"),
    CylinderListItem(id = "mario_64", title = "Super Mario 64", accentColor = Color(0xFF34D399), consoleId = "n64", monogram = "N64"),
    CylinderListItem(id = "wind_waker", title = "The Wind Waker", accentColor = Color(0xFF7C6CE6), consoleId = "gc", monogram = "GC"),
    CylinderListItem(id = "sotn", title = "Castlevania: Symphony of the Night", accentColor = Color(0xFF60A5FA), consoleId = "psx", monogram = "PS1"),
    CylinderListItem(id = "mgs3", title = "Metal Gear Solid 3", accentColor = Color(0xFF3B82F6), consoleId = "ps2", monogram = "PS2"),
    CylinderListItem(id = "metroid_fusion", title = "Metroid Fusion", accentColor = Color(0xFF6366F1), consoleId = "gba", monogram = "GBA"),
    CylinderListItem(id = "hollow_knight", title = "Hollow Knight", accentColor = Color(0xFFFF4D5A), consoleId = "switch", monogram = "NSW"),
    CylinderListItem(id = "jet_set_radio", title = "Jet Set Radio", accentColor = Color(0xFFFB923C), consoleId = "dreamcast", monogram = "DC"),
    CylinderListItem(id = "sonic_2", title = "Sonic the Hedgehog 2", accentColor = Color(0xFF2563EB), consoleId = "genesis", monogram = "MD"),
    CylinderListItem(id = "heartgold", title = "Pokémon HeartGold", accentColor = Color(0xFF94A3B8), consoleId = "nds", monogram = "NDS"),
    CylinderListItem(id = "albw", title = "A Link Between Worlds", accentColor = Color(0xFFEC4899), consoleId = "3ds", monogram = "3DS"),
    CylinderListItem(id = "halo_ce", title = "Halo: Combat Evolved", accentColor = Color(0xFF22C55E), consoleId = "xbox", monogram = "XBOX")
)

private fun GameItem.toCylinderListItem(prefer3dBoxArt: Boolean = true): CylinderListItem {
    val style = ConsolePlatformPalette.forConsoleId(consoleId)
    return CylinderListItem(
        id = id,
        title = displayTitle,
        accentColor = style.primaryAccent,
        boxArtUrl = preferredBoxArt(prefer3dBoxArt)?.takeIf { it.isNotBlank() }
            ?: heroArtUrl?.takeIf { it.isNotBlank() }
            ?: screenshotUrl?.takeIf { it.isNotBlank() },
        bundledArtRes = null,
        solidThumbBg = Color(0xFF101520),
        consoleId = consoleId,
        monogram = style.monogram,
        fitThumbArt = prefer3dBoxArt && !box3dArtUrl.isNullOrBlank()
    )
}

private fun LibraryDeckItem.toCylinderListItem(): CylinderListItem = when (this) {
    is LibraryDeckItem.ConsoleDeck -> {
        val style = ConsolePlatformPalette.forConsoleId(console.id)
        CylinderListItem(
            id = id,
            title = console.name,
            accentColor = style.primaryAccent,
            boxArtUrl = console.photoUrl?.takeIf { it.isNotBlank() },
            bundledArtRes = ConsoleBundledArtwork.hardwareArtRes(console.id),
            solidThumbBg = ConsolePlatformPalette.solidCardColorFor(style),
            consoleId = console.id,
            monogram = style.monogram,
            fitThumbArt = true,
            isWideHardwareThumb = true
        )
    }
    is LibraryDeckItem.BuiltInFolder -> {
        val style = ConsolePlatformPalette.forConsoleId(kind.paletteKey)
        CylinderListItem(
            id = id,
            title = kind.title,
            accentColor = style.primaryAccent,
            bundledArtRes = ConsoleBundledArtwork.folderArtRes(kind.paletteKey),
            solidThumbBg = ConsolePlatformPalette.solidCardColorFor(style),
            silhouette = kind.silhouette,
            monogram = kind.badgeText,
            fitThumbArt = true,
            isWideHardwareThumb = true
        )
    }
    is LibraryDeckItem.CustomCollectionFolder -> {
        val style = ConsolePlatformPalette.forConsoleId("folder_collection")
        CylinderListItem(
            id = id,
            title = collection.name,
            accentColor = style.primaryAccent,
            bundledArtRes = ConsoleBundledArtwork.folderArtRes("folder_collection"),
            solidThumbBg = ConsolePlatformPalette.solidCardColorFor(style),
            silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
            monogram = "LIST",
            fitThumbArt = true,
            isWideHardwareThumb = true
        )
    }
}

/**
 * Convenience wrapper mapping ArcDS [GameItem] lists into [CylinderGameList] with internal key
 * handling disabled (so `MainActivity`'s global controller dispatcher doesn't double-step).
 */
@Composable
fun CylinderGamesStageList(
    games: List<GameItem>,
    focusedIndex: Int,
    isCompactSplit: Boolean,
    reduceMotion: Boolean,
    onGameFocus: (Int) -> Unit,
    onGameClick: (Int) -> Unit,
    onGameLongPress: (Int) -> Unit = {},
    prefer3dBoxArt: Boolean = true,
    modifier: Modifier = Modifier
) {
    val cylinderItems = remember(games, prefer3dBoxArt) {
        games.map { it.toCylinderListItem(prefer3dBoxArt = prefer3dBoxArt) }
    }
    CylinderGameList(
        items = cylinderItems,
        focusedIndex = focusedIndex,
        isCompactSplit = isCompactSplit,
        reduceMotion = reduceMotion,
        enableInternalKeyHandling = false,
        onFocusChange = onGameFocus,
        onLaunchItem = onGameClick,
        onLongPressItem = onGameLongPress,
        modifier = modifier.testTag("games_cylinder_list_view")
    )
}

/**
 * Convenience wrapper mapping ArcDS [LibraryDeckItem] consoles/folders into [CylinderGameList]
 * with solid dark-tinted console card thumbnails and global controller routing preserved.
 */
@Composable
fun CylinderConsoleStageList(
    items: List<LibraryDeckItem>,
    focusedIndex: Int,
    isCompactSplit: Boolean,
    reduceMotion: Boolean,
    onDeckItemFocus: (Int) -> Unit,
    onDeckItemClick: (Int) -> Unit,
    onDeckItemLongPress: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cylinderItems = remember(items) { items.map { it.toCylinderListItem() } }
    CylinderGameList(
        items = cylinderItems,
        focusedIndex = focusedIndex,
        isCompactSplit = isCompactSplit,
        reduceMotion = reduceMotion,
        enableInternalKeyHandling = false,
        onFocusChange = onDeckItemFocus,
        onLaunchItem = onDeckItemClick,
        onLongPressItem = onDeckItemLongPress,
        modifier = modifier.testTag("console_cylinder_list_view")
    )
}

/**
 * Standalone, controller-friendly straight-on 3D invisible horizontal cylinder list.
 * Pitch rotates around `rotationX` only (`rotationY = 0f`, `rotationZ = 0f`), packing rows tightly
 * (`13.5°` step, `320.dp` radius, culled past `82°`) with an underdamped spring-bounce scroll curve
 * (`dampingRatio = 0.64f`, `stiffness = 460f`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CylinderGameList(
    items: List<CylinderListItem> = sampleCylinderGames,
    focusedIndex: Int = 0,
    isCompactSplit: Boolean = false,
    reduceMotion: Boolean = false,
    enableInternalKeyHandling: Boolean = true,
    onFocusChange: (Int) -> Unit = {},
    onLaunchItem: (Int) -> Unit = {},
    onLongPressItem: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val count = items.size
    val safeFocused = focusedIndex.coerceIn(0, count - 1)
    val positionAnim = remember { Animatable(safeFocused.toFloat()) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }

    val currentFocused by rememberUpdatedState(safeFocused)
    val currentCount by rememberUpdatedState(count)
    val currentOnFocus by rememberUpdatedState(onFocusChange)
    val currentOnLaunch by rememberUpdatedState(onLaunchItem)
    val currentOnLongPress by rememberUpdatedState(onLongPressItem)

    // Spring-bounce rotation & center pop-out animation on focus changes.
    LaunchedEffect(safeFocused, count, reduceMotion) {
        val target = safeFocused.toFloat()
        if (reduceMotion) {
            positionAnim.snapTo(target)
        } else if (abs(target - positionAnim.value) > 0.001f) {
            positionAnim.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = CylinderListMath.SPRING_DAMPING_RATIO,
                    stiffness = CylinderListMath.SPRING_STIFFNESS
                )
            )
        }
    }

    LaunchedEffect(enableInternalKeyHandling) {
        if (enableInternalKeyHandling) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val visualCenterIndex by remember(count) {
        derivedStateOf { positionAnim.value.roundToInt().coerceIn(0, count - 1) }
    }
    var isTouchDragging by remember { mutableStateOf(false) }
    val isSettledAtFocus by remember(safeFocused, count) {
        derivedStateOf {
            !isTouchDragging &&
                abs(safeFocused.toFloat() - positionAnim.value) < 0.04f &&
                abs(positionAnim.velocity) < 0.35f
        }
    }
    val spotlightAnim = remember { Animatable(1f) }
    LaunchedEffect(isSettledAtFocus, reduceMotion) {
        if (reduceMotion) {
            spotlightAnim.snapTo(if (isSettledAtFocus) 1f else 0f)
        } else if (!isSettledAtFocus) {
            spotlightAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 80, easing = LinearOutSlowInEasing)
            )
        } else {
            spotlightAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
    }
    val visibleIndices by remember(count) {
        derivedStateOf {
            CardSurfaceLightingMath.visibleWindowIndices(
                centerIndex = visualCenterIndex,
                count = count,
                halfWindow = 6,
                infiniteLoop = false
            )
        }
    }

    val cylTheme = LocalConsoleTheme.current
    val stageAccent = items.getOrNull(visualCenterIndex)?.accentColor ?: Color(0xFF38BDF8)
    val stageSpotlightRenderer = rememberStageSpotlightRenderer(
        accent = stageAccent,
        isLightTheme = cylTheme.isLight
    )
    val rowShape = remember { RoundedCornerShape(CylinderListMath.ROW_CORNER_RADIUS_DP.dp) }
    val thumbShape = remember { RoundedCornerShape(CylinderListMath.THUMB_CORNER_RADIUS_DP.dp) }
    val rowBgBrush = remember(cylTheme.pack) {
        Brush.verticalGradient(
            when {
                cylTheme.isOled -> listOf(Color(0xF0090D14), Color(0xF504060A))
                cylTheme.isLight -> listOf(Color(0xFAFFFFFF), Color(0xF2E9EFF7))
                else -> listOf(Color(0xEC1A2232), Color(0xF20B0F17))
            }
        )
    }
    val widthFraction = if (isCompactSplit) {
        CylinderListMath.COMPACT_SPLIT_ROW_WIDTH_FRACTION
    } else {
        CylinderListMath.ROW_WIDTH_FRACTION
    }

    val keyModifier = if (enableInternalKeyHandling) {
        Modifier
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.DirectionUp -> {
                        val next = (currentFocused - 1).coerceAtLeast(0)
                        if (next != currentFocused) {
                            currentOnFocus(next)
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        val next = (currentFocused + 1).coerceAtMost(currentCount - 1)
                        if (next != currentFocused) {
                            currentOnFocus(next)
                        }
                        true
                    }
                    Key.ButtonA, Key.DirectionCenter, Key.Enter -> {
                        currentOnLaunch(currentFocused)
                        true
                    }
                    else -> false
                }
            }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(keyModifier)
            .pointerInput(count, reduceMotion) {
                val radiusPx = with(density) { CylinderListMath.DEFAULT_RADIUS_DP.dp.toPx() }
                val stepPx = (radiusPx * sin(CylinderListMath.ANGULAR_STEP_DEG * (PI.toFloat() / 180f)))
                    .coerceAtLeast(48f)
                detectVerticalDragGestures(
                    onDragStart = { isTouchDragging = true },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val next = (positionAnim.value - dragAmount / stepPx)
                            .coerceIn(0f, (currentCount - 1).toFloat())
                        scope.launch { positionAnim.snapTo(next) }
                    },
                    onDragEnd = {
                        isTouchDragging = false
                        val snapped = positionAnim.value.roundToInt().coerceIn(0, currentCount - 1)
                        currentOnFocus(snapped)
                        scope.launch {
                            if (reduceMotion) {
                                positionAnim.snapTo(snapped.toFloat())
                            } else {
                                positionAnim.animateTo(
                                    targetValue = snapped.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = CylinderListMath.SPRING_DAMPING_RATIO,
                                        stiffness = CylinderListMath.SPRING_STIFFNESS
                                    )
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        isTouchDragging = false
                        val snapped = positionAnim.value.roundToInt().coerceIn(0, currentCount - 1)
                        currentOnFocus(snapped)
                        scope.launch {
                            if (reduceMotion) {
                                positionAnim.snapTo(snapped.toFloat())
                            } else {
                                positionAnim.animateTo(
                                    targetValue = snapped.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = CylinderListMath.SPRING_DAMPING_RATIO,
                                        stiffness = CylinderListMath.SPRING_STIFFNESS
                                    )
                                )
                            }
                        }
                    }
                )
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val edgeFade = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.08f to Color.Black,
                    0.92f to Color.Black,
                    1.00f to Color.Transparent
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(brush = edgeFade, blendMode = BlendMode.DstIn)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val radiusPx = with(density) { CylinderListMath.DEFAULT_RADIUS_DP.dp.toPx() }
        val centerPopZPx = with(density) { CylinderListMath.CENTER_POP_Z_DP.dp.toPx() }
        val rowCornerRadiusPx = with(density) { CylinderListMath.ROW_CORNER_RADIUS_DP.dp.toPx() }
        val thumbCornerRadiusPx = with(density) { CylinderListMath.THUMB_CORNER_RADIUS_DP.dp.toPx() }
        val rowWidthDp = (maxWidth * widthFraction).coerceAtLeast(180.dp)
        val rowWidthPx = with(density) { rowWidthDp.toPx() }
        val rowHeightPx = with(density) { CylinderListMath.ROW_HEIGHT_DP.dp.toPx() }
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val positionProvider = remember(positionAnim) { { positionAnim.value } }
        val spotlightProvider = remember(spotlightAnim) { { spotlightAnim.value } }

        // Soft feathered theater stage spotlight strictly behind the centered hero row when settled (disabled in Light mode)
        if (!cylTheme.isLight) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val heroH = rowHeightPx * CylinderListMath.CENTER_SCALE
                        stageSpotlightRenderer.drawStageBeamAndPool(
                            scope = this,
                            heroCenterX = widthPx * 0.5f,
                            heroTopY = (heightPx - heroH) * 0.5f,
                            heroBottomY = (heightPx + heroH) * 0.5f,
                            heroWidth = rowWidthPx,
                            intensity = spotlightProvider(),
                            isHorizontal = false
                        )
                    }
            )
        }

        visibleIndices.forEach { idx ->
            val item = items.getOrNull(idx) ?: return@forEach
            key(item.id) {
                CylinderRowSlot(
                    idx = idx,
                    item = item,
                    isFocusedRow = idx == visualCenterIndex,
                    positionProvider = positionProvider,
                    spotlightProvider = spotlightProvider,
                    radiusPx = radiusPx,
                    centerPopZPx = centerPopZPx,
                    rowWidthDp = rowWidthDp,
                    rowCornerRadiusPx = rowCornerRadiusPx,
                    thumbCornerRadiusPx = thumbCornerRadiusPx,
                    rowShape = rowShape,
                    thumbShape = thumbShape,
                    rowBgBrush = rowBgBrush,
                    cylTheme = cylTheme,
                    reduceMotion = reduceMotion,
                    onClick = {
                        val isCentered = abs(idx.toFloat() - positionAnim.value) < 0.35f
                        if (isCentered) {
                            currentOnLaunch(idx)
                        } else {
                            currentOnFocus(idx)
                        }
                    },
                    onLongClick = { currentOnLongPress(idx) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CylinderRowSlot(
    idx: Int,
    item: CylinderListItem,
    isFocusedRow: Boolean,
    positionProvider: () -> Float,
    spotlightProvider: () -> Float,
    radiusPx: Float,
    centerPopZPx: Float,
    rowWidthDp: Dp,
    rowCornerRadiusPx: Float,
    thumbCornerRadiusPx: Float,
    rowShape: RoundedCornerShape,
    thumbShape: RoundedCornerShape,
    rowBgBrush: Brush,
    cylTheme: ConsoleThemeTokens,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val density = LocalDensity.current.density
    val currentPosition by rememberUpdatedState(positionProvider)
    val currentSpotlight by rememberUpdatedState(spotlightProvider)
    val focusedAccent = remember(cylTheme.pack, item.accentColor) {
        cylTheme.readableAccent(item.accentColor)
    }
    val lightingRenderer = rememberCardSurfaceLightingRenderer(
        accent = focusedAccent,
        isLightTheme = cylTheme.isLight
    )
    val dimBaseColor = if (cylTheme.isLight) Color(0xFFDCE3EE) else Color.Black
    val dimFactor = if (cylTheme.isLight) 0.68f else 1f
    val thumbBg = remember(cylTheme.pack, item.consoleId, item.silhouette, item.bundledArtRes, item.solidThumbBg, item.accentColor) {
        if (cylTheme.isLight && item.consoleId != null && item.silhouette == null && item.bundledArtRes == null) {
            Color(0xFFE2E8F0)
        } else {
            item.solidThumbBg ?: item.accentColor.copy(alpha = 0.22f)
        }
    }
    val thumbBorderStroke = remember(density) {
        androidx.compose.ui.graphics.drawscope.Stroke(width = 1f * density)
    }

    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val t = CylinderListMath.computeRowTransform(
                        index = idx,
                        visualPosition = currentPosition(),
                        radiusPx = radiusPx,
                        centerPopZPx = centerPopZPx,
                        reduceMotion = reduceMotion,
                        spotlightIntensity = currentSpotlight(),
                        isLightTheme = cylTheme.isLight
                    )
                    placeable.place(0, 0, zIndex = t?.zIndex ?: -1000f)
                }
            }
            .width(rowWidthDp)
            .height(CylinderListMath.ROW_HEIGHT_DP.dp)
            .graphicsLayer {
                val t = CylinderListMath.computeRowTransform(
                    index = idx,
                    visualPosition = currentPosition(),
                    radiusPx = radiusPx,
                    centerPopZPx = centerPopZPx,
                    reduceMotion = reduceMotion,
                    spotlightIntensity = currentSpotlight(),
                    isLightTheme = cylTheme.isLight
                )
                if (t == null) {
                    alpha = 0f
                } else {
                    translationY = t.translationYPx
                    scaleX = t.scale
                    scaleY = t.scale
                    rotationX = t.rotationXDeg
                    rotationY = 0f
                    rotationZ = 0f
                    cameraDistance = CylinderListMath.COMPOSE_CAMERA_DISTANCE_FACTOR * density
                    transformOrigin = TransformOrigin.Center
                    alpha = t.alpha
                }
            }
            .drawBehind {
                val pos = currentPosition()
                val spot = currentSpotlight()
                val t = CylinderListMath.computeRowTransform(
                    index = idx,
                    visualPosition = pos,
                    radiusPx = radiusPx,
                    centerPopZPx = centerPopZPx,
                    reduceMotion = reduceMotion,
                    spotlightIntensity = spot,
                    isLightTheme = cylTheme.isLight
                ) ?: return@drawBehind
                if (t.focusWeight > 0.08f) {
                    val shadowSample = CardSurfaceLightingMath.computeShadowSample(
                        offset = idx.toFloat() - pos,
                        tiltAngleDeg = t.rotationXDeg,
                        isHorizontal = false,
                        focusSpotlightIntensity = spot * t.focusWeight,
                        isLightTheme = cylTheme.isLight
                    )
                    lightingRenderer.drawDirectionalCastShadow(
                        scope = this,
                        shadow = shadowSample,
                        isHorizontal = false
                    )
                }
            }
            .clip(rowShape)
            .drawWithContent {
                val pos = currentPosition()
                val spot = currentSpotlight()
                val t = CylinderListMath.computeRowTransform(
                    index = idx,
                    visualPosition = pos,
                    radiusPx = radiusPx,
                    centerPopZPx = centerPopZPx,
                    reduceMotion = reduceMotion,
                    spotlightIntensity = spot,
                    isLightTheme = cylTheme.isLight
                ) ?: return@drawWithContent
                val focusWeight = t.focusWeight
                drawRect(brush = rowBgBrush)
                if (focusWeight > 0.05f) {
                    drawRect(color = item.accentColor.copy(alpha = 0.14f * focusWeight * (0.4f + 0.6f * spot)))
                }
                drawContent()

                val lightSample = CardSurfaceLightingMath.sampleFor(
                    offset = idx.toFloat() - pos,
                    tiltAngleDeg = t.rotationXDeg,
                    isHorizontal = false,
                    isLightTheme = cylTheme.isLight,
                    reduceMotion = reduceMotion,
                    focusSpotlightIntensity = spot
                )
                val dimAlpha = (t.dimOverlayAlpha * dimFactor).coerceIn(0f, 0.92f)
                lightingRenderer.drawSurfaceLighting(
                    scope = this,
                    sample = lightSample,
                    shadeAlpha = dimAlpha,
                    isHorizontal = false,
                    dimColor = dimBaseColor
                )

                val borderColor = if (focusWeight > 0.08f) {
                    lerp(cylTheme.hairlineBorder, focusedAccent, focusWeight * (0.45f + 0.55f * spot))
                } else {
                    cylTheme.hairlineBorder
                }
                val borderWidthPx = (1f + 1.5f * focusWeight) * density
                lightingRenderer.drawAnimatedBorderAndBevel(
                    scope = this,
                    sample = lightSample,
                    cornerRadiusPx = rowCornerRadiusPx,
                    borderColor = borderColor,
                    borderWidthPx = borderWidthPx
                )
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                contentDescription = item.title
                role = Role.Button
            }
            .testTag("cylinder_row_${item.id}")
    ) {
        val thumbWidthDp = if (item.isWideHardwareThumb) {
            CylinderListMath.CONSOLE_THUMB_WIDTH_DP.dp
        } else {
            CylinderListMath.THUMB_WIDTH_DP.dp
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left rectangular box art / wide hardware thumbnail
            Box(
                modifier = Modifier
                    .size(
                        width = thumbWidthDp,
                        height = CylinderListMath.THUMB_HEIGHT_DP.dp
                    )
                    .clip(thumbShape)
                    .background(thumbBg)
                    .drawWithContent {
                        drawContent()
                        val t = CylinderListMath.computeRowTransform(
                            index = idx,
                            visualPosition = currentPosition(),
                            radiusPx = radiusPx,
                            centerPopZPx = centerPopZPx,
                            reduceMotion = reduceMotion
                        )
                        val fw = t?.focusWeight ?: 0f
                        val col = if (fw > 0.25f) {
                            focusedAccent.copy(alpha = 0.65f)
                        } else {
                            cylTheme.hairlineBorder
                        }
                        val sw = thumbBorderStroke.width
                        val inset = sw * 0.5f
                        drawRoundRect(
                            color = col,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(thumbCornerRadiusPx, thumbCornerRadiusPx),
                            style = thumbBorderStroke
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                CylinderRowThumbnail(item = item)
            }

            // Optically dead-centered title across full card width (fixed fontSize avoids per-frame re-layout)
            Text(
                text = item.title,
                fontFamily = CollectorDisplayFontFamily,
                fontSize = 19.sp,
                fontWeight = if (isFocusedRow) FontWeight.Bold else FontWeight.Medium,
                color = if (isFocusedRow) cylTheme.textStrong else cylTheme.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            )

            // Trailing spacer matching left thumbnail width for optical centering
            Spacer(modifier = Modifier.width(thumbWidthDp))
        }
    }
}

@Composable
private fun CylinderRowThumbnail(item: CylinderListItem) {
    val context = LocalContext.current
    val artScale = if (item.fitThumbArt) ContentScale.Fit else ContentScale.Crop
    val artPad = if (item.fitThumbArt) Modifier.padding(3.dp) else Modifier
    val decodeW = if (item.isWideHardwareThumb) 220 else 160
    val decodeH = if (item.isWideHardwareThumb) 160 else 200
    val useRgb565 = !item.isWideHardwareThumb
    val urlRequest = remember(item.boxArtUrl, context, decodeW, decodeH, useRgb565) {
        item.boxArtUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(decodeW, decodeH)
                .precision(Precision.INEXACT)
                .allowRgb565(useRgb565)
                .crossfade(false)
                .build()
        }
    }
    val resRequest = remember(item.bundledArtRes, context, decodeW, decodeH, useRgb565) {
        item.bundledArtRes?.let { resId ->
            ImageRequest.Builder(context)
                .data(resId)
                .size(decodeW, decodeH)
                .precision(Precision.INEXACT)
                .allowRgb565(useRgb565)
                .crossfade(false)
                .build()
        }
    }
    when {
        urlRequest != null -> {
            AsyncImage(
                model = urlRequest,
                contentDescription = null,
                contentScale = artScale,
                modifier = Modifier
                    .fillMaxSize()
                    .then(artPad)
            )
        }
        resRequest != null -> {
            AsyncImage(
                model = resRequest,
                contentDescription = null,
                contentScale = artScale,
                modifier = Modifier
                    .fillMaxSize()
                    .then(artPad)
            )
        }
        item.silhouette != null -> {
            ConsoleSilhouetteEmblem(
                silhouette = item.silhouette,
                primaryAccent = Color.White.copy(alpha = 0.92f),
                secondaryAccent = item.accentColor,
                strokeAlpha = 0.9f,
                modifier = Modifier.fillMaxSize(0.72f)
            )
        }
        item.monogram.isNotBlank() -> {
            Text(
                text = item.monogram.take(4),
                fontFamily = CollectorDisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1
            )
        }
        else -> {
            Icon(
                imageVector = Icons.Rounded.Gamepad,
                contentDescription = null,
                tint = item.accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Preview(
    name = "CylinderGameList (16:9 Landscape)",
    widthDp = 854,
    heightDp = 480,
    showBackground = true,
    backgroundColor = 0xFF000000
)
@Composable
fun CylinderGameListPreview() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        CylinderGameList(
            items = sampleCylinderGames,
            focusedIndex = 3,
            enableInternalKeyHandling = false
        )
    }
}
