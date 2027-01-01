package com.kvn92.arcds.ui.components

import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.MultiDiscGrouper
import com.kvn92.arcds.data.model.AlphabetBarState
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale
import kotlin.math.abs

/**
 * Outcome of tapping a row in the Single Screen 45/55 split game list.
 */
enum class SplitRowTapOutcome {
    PREVIEW,
    ACTIVATE,
    TOGGLE_BATCH
}

/**
 * Left 45% pane presentation mode for [SingleScreenSplitGameList]:
 * - [SINGLE_SCREEN_5050]: Top 50% box art + bottom 50% metadata & synopsis.
 * - [DUAL_SCREEN_FULL_BOX_ART]: Whole uncropped box art filling the left pane with
 *   the game's clear logo or title cleanly anchored underneath (metadata moves to Screen 2).
 */
enum class SplitLeftPaneMode {
    SINGLE_SCREEN_5050,
    DUAL_SCREEN_FULL_BOX_ART
}

/**
 * Exact aspect-preserving fitted dimensions (in dp or px) for a game box cover inside its art stage.
 */
data class FittedBoxArtBounds(
    val width: Float,
    val height: Float
)

/**
 * Pure-Kotlin multi-aspect box-art fitter shared by both Single-Screen and Dual-Screen game lists.
 * Guarantees every cover shape (tall portrait DVD, square CD/GB, wide horizontal SNES/N64, or ultrawide)
 * fits strictly inside `(availableWidth x availableHeight)` with zero bleed across the right gutter.
 */
object BoxArtFitMath {
    const val MIN_ASPECT_RATIO: Float = 0.45f
    const val MAX_ASPECT_RATIO: Float = 2.35f
    const val DEFAULT_FALLBACK_RATIO: Float = 0.75f
    const val SPLIT_PANE_GUTTER_DP: Int = 12

    fun computeFittedBounds(
        availableWidth: Float,
        availableHeight: Float,
        aspectRatio: Float
    ): FittedBoxArtBounds {
        val safeW = availableWidth.coerceAtLeast(1f)
        val safeH = availableHeight.coerceAtLeast(1f)
        val ratio = if (aspectRatio.isFinite() && aspectRatio > 0f) {
            aspectRatio.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
        } else {
            DEFAULT_FALLBACK_RATIO
        }
        val widthLimitedHeight = safeW / ratio
        return if (widthLimitedHeight <= safeH) {
            FittedBoxArtBounds(width = safeW, height = widthLimitedHeight)
        } else {
            FittedBoxArtBounds(width = safeH * ratio, height = safeH)
        }
    }
}

/**
 * Pure-Kotlin navigation, C-curve arcade wheel geometry, tap, layout ratio, and progress rules
 * for Single Screen 1-column game lists. Kept free of Android/Compose imports for fast JVM unit tests.
 */
object SingleScreenListLogic {
    const val PAGE_JUMP_COUNT: Int = 8
    const val PREVIEW_DEBOUNCE_MS: Long = 95L
    const val SINGLE_STEP_INSTANT_THRESHOLD_MS: Long = 110L
    const val CENTER_LETTER_HOLD_MS: Long = 1200L
    const val CENTER_LETTER_FADE_IN_MS: Int = 140
    const val CENTER_LETTER_FADE_OUT_MS: Int = 850
    const val CENTER_LETTER_MORPH_MS: Int = 110
    const val LEFT_PANE_WEIGHT: Float = 0.45f
    const val RIGHT_PANE_WEIGHT: Float = 0.55f
    const val TOP_ART_WEIGHT: Float = 0.50f
    const val BOTTOM_METADATA_WEIGHT: Float = 0.50f
    const val UNIFORM_ROW_HEIGHT_DP: Int = 64
    const val ROW_SPACING_DP: Int = 6
    const val ACTIVE_ROW_POP_SCALE: Float = 1.028f
    const val RESTING_ALPHABET_RAIL_ALPHA: Float = 0.90f

    private val CONSOLE_SHORT_PILLS: Map<String, String> = mapOf(
        "nes" to "NES",
        "snes" to "SNES",
        "n64" to "N64",
        "gc" to "GC",
        "gamecube" to "GC",
        "wii" to "WII",
        "wiiu" to "WIIU",
        "switch" to "NSW",
        "switch2" to "NSW2",
        "gb" to "GB",
        "gbc" to "GBC",
        "gba" to "GBA",
        "nds" to "NDS",
        "3ds" to "3DS",
        "psx" to "PS1",
        "ps1" to "PS1",
        "ps2" to "PS2",
        "ps3" to "PS3",
        "psp" to "PSP",
        "psvita" to "VITA",
        "sms" to "SMS",
        "genesis" to "MD",
        "megadrive" to "MD",
        "saturn" to "SAT",
        "dreamcast" to "DC",
        "arcade" to "ARC",
        "fds" to "FDS",
        "virtualboy" to "VB",
        "pokemini" to "PKMN",
        "gamegear" to "GG",
        "segacd" to "SCD",
        "sega32x" to "32X",
        "sg1000" to "SG1K",
        "pcengine" to "PCE",
        "pcenginecd" to "PCCD",
        "neogeo" to "NG",
        "neogeocd" to "NGCD",
        "ngp" to "NGP",
        "ngpc" to "NGPC",
        "wonderswan" to "WS",
        "wonderswancolor" to "WSC",
        "atari2600" to "2600",
        "atari5200" to "5200",
        "atari7800" to "7800",
        "atarilynx" to "LYNX",
        "atarijaguar" to "JAG",
        "colecovision" to "CV",
        "intellivision" to "INTV",
        "3do" to "3DO",
        "msx" to "MSX",
        "c64" to "C64",
        "amiga" to "AMI",
        "pico8" to "P8",
        "dos" to "DOS",
        "scummvm" to "SCUMM",
        "windows" to "PC",
        "xbox" to "XBOX",
        "xbox360" to "X360"
    )

    /**
     * Steps single-column list focus by [delta].
     * Single taps (`allowWrap = true`, `|delta| == 1`) wrap cleanly between index `0` and `totalCount - 1`,
     * whereas held fast-scroll repeats (`allowWrap = false`) clamp firmly at boundaries.
     */
    fun stepSingleColumnFocus(
        currentIndex: Int,
        totalCount: Int,
        delta: Int,
        allowWrap: Boolean = false
    ): Int {
        if (totalCount <= 0) return 0
        val clampedCurrent = currentIndex.coerceIn(0, totalCount - 1)
        if (allowWrap && totalCount > 1 && abs(delta) == 1) {
            val raw = clampedCurrent + delta
            return when {
                raw < 0 -> totalCount - 1
                raw >= totalCount -> 0
                else -> raw
            }
        }
        return (clampedCurrent + delta).coerceIn(0, totalCount - 1)
    }

    fun isBoundaryWrapStep(previousIndex: Int, currentIndex: Int, totalCount: Int): Boolean =
        totalCount > 2 && (
            (previousIndex == 0 && currentIndex == totalCount - 1) ||
                (previousIndex == totalCount - 1 && currentIndex == 0)
            )

    /**
     * Attenuates arcade-wheel curvature on short 2–5 game folders so vertically centered
     * short lists feel balanced rather than overly bowed.
     */
    fun wheelCurveStrength(totalCount: Int): Float = when {
        totalCount <= 1 -> 0f
        totalCount == 2 -> 0.30f
        totalCount == 3 -> 0.46f
        totalCount == 4 -> 0.62f
        totalCount == 5 -> 0.78f
        totalCount == 6 -> 0.90f
        else -> 1.0f
    }

    /**
     * Horizontal `(` C-curve offset in dp for a row at [normalizedY] (`-1f` top .. `0f` center .. `+1f` bottom).
     * The active center row juts left (`-6.dp`) toward the box art while upper and lower rows bow rightward.
     */
    fun wheelArcOffsetDp(
        normalizedY: Float,
        isSelected: Boolean,
        isRailFocused: Boolean,
        curveStrength: Float = 1f
    ): Float {
        val ny = normalizedY.coerceIn(-1.25f, 1.25f)
        val strength = curveStrength.coerceIn(0f, 1f)
        val bowRightDp = 22f * strength * (ny * ny)
        val activeLeftJutDp = when {
            isSelected && !isRailFocused -> -6.0f
            isSelected && isRailFocused -> -2.5f
            else -> 0f
        }
        return bowRightDp + activeLeftJutDp
    }

    /**
     * Progressive scale taper from center (`1.00f`, or `1.028f` pop when focused) toward top/bottom (`~0.91f`).
     */
    fun wheelRowScale(
        normalizedY: Float,
        isSelected: Boolean,
        isRailFocused: Boolean,
        curveStrength: Float = 1f
    ): Float {
        val ny = abs(normalizedY).coerceIn(0f, 1.25f)
        val strength = curveStrength.coerceIn(0f, 1f)
        val taper = 1f - 0.085f * strength * (ny * ny).coerceAtMost(1.20f)
        return when {
            isSelected && !isRailFocused -> taper.coerceAtLeast(0.985f) * ACTIVE_ROW_POP_SCALE
            isSelected && isRailFocused -> taper.coerceAtLeast(0.985f) * 1.008f
            else -> taper.coerceIn(0.89f, 1f)
        }
    }

    /**
     * Progressive depth dimming from `1.0f` at vertical center to `~0.48f` near top/bottom edges.
     */
    fun wheelRowAlpha(
        normalizedY: Float,
        isSelected: Boolean,
        curveStrength: Float = 1f
    ): Float {
        if (isSelected) return 1f
        val ny = abs(normalizedY).coerceIn(0f, 1.25f)
        val strength = curveStrength.coerceIn(0f, 1f)
        return (1f - 0.48f * strength * (ny * ny).coerceAtMost(1.15f)).coerceIn(0.46f, 1f)
    }

    /**
     * Kinetic 3D X-tilt angle (in degrees) driven by rapid held fast-scroll velocity.
     */
    fun wheelVelocityTiltDegrees(rowsPerSecond: Float): Float =
        (rowsPerSecond / 22f).coerceIn(-1f, 1f) * 6.5f

    /**
     * Center letter + count overlay appears strictly when navigating the right Alphabet Rail
     * (via D-pad focus/stepping or touch rail scrubbing), never during normal game list scrolling.
     */
    fun shouldTriggerCenterLetterBadge(
        isRailFocused: Boolean,
        isRailTouchScrub: Boolean
    ): Boolean = isRailFocused || isRailTouchScrub

    fun formatCenterBadgeCount(count: Int): String =
        if (count == 1) "1 Game" else "$count Games"

    fun shouldShowSortFilterChip(
        isDefaultSort: Boolean,
        isDefaultFilter: Boolean
    ): Boolean = !isDefaultSort || !isDefaultFilter

    fun resolveConsoleShortPill(consoleId: String): String {
        val clean = consoleId.trim().lowercase().removePrefix("romm_")
        if (clean.isEmpty()) return ""
        return CONSOLE_SHORT_PILLS[clean] ?: clean.uppercase().take(5)
    }

    fun resolveTouchRowTap(
        selectedIndex: Int,
        tappedIndex: Int,
        isBatchMode: Boolean
    ): SplitRowTapOutcome = when {
        isBatchMode -> SplitRowTapOutcome.TOGGLE_BATCH
        tappedIndex == selectedIndex -> SplitRowTapOutcome.ACTIVATE
        else -> SplitRowTapOutcome.PREVIEW
    }

    fun resolveFirstVisibleHandoffIndex(
        firstVisibleIndex: Int?,
        currentFocusedIndex: Int,
        totalCount: Int
    ): Int {
        if (totalCount <= 0) return 0
        val candidate = firstVisibleIndex ?: currentFocusedIndex
        return candidate.coerceIn(0, totalCount - 1)
    }

    /**
     * Returns an active inline progress bar fraction (0f..1f) for RomM rows that are
     * actively downloading, queued, or paused, or null when no inline progress sweep applies.
     */
    fun computeRommRowProgress(queueItem: DownloadQueueItem?): Float? {
        if (queueItem == null) return null
        return when (queueItem.status) {
            DownloadQueueStatus.DOWNLOADING,
            DownloadQueueStatus.PAUSED -> queueItem.progressFraction.coerceIn(0.03f, 1f)
            DownloadQueueStatus.QUEUED -> 0.04f
            DownloadQueueStatus.COMPLETED,
            DownloadQueueStatus.FAILED,
            DownloadQueueStatus.CANCELLED -> null
        }
    }

    fun formatPlaytimeOrNull(playTimeMinutes: Int): String? {
        if (playTimeMinutes <= 0) return null
        val hours = playTimeMinutes / 60
        val mins = playTimeMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    fun sanitizeSynopsis(description: String): String? {
        val trimmed = description.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("Hosted on RomM", ignoreCase = true)) return null
        return trimmed
    }

    fun formatRowSubtitle(year: Int?, genre: String?): String? {
        val parts = buildList {
            if (year != null && year > 0) add(year.toString())
            genre?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }

    fun formatRating(rating: Float?): String? {
        val r = rating ?: return null
        if (r <= 0f) return null
        val scaled = if (r > 10f) r / 10f else r
        return String.format(Locale.US, "★ %.1f", scaled.coerceIn(0f, 10f))
    }
}

sealed interface SplitListEntry {
    val stableKey: String
    val displayTitle: String

    data class GameEntry(
        val game: GameItem,
        val gameIndex: Int
    ) : SplitListEntry {
        override val stableKey: String = "game:${game.id}"
        override val displayTitle: String = game.displayTitle
    }

    data class AppEntry(
        val app: InstalledAppInfo,
        val appIndex: Int
    ) : SplitListEntry {
        override val stableKey: String = "app:${app.shortcut.packageName}"
        override val displayTitle: String = app.shortcut.label
    }
}

/**
 * Single Screen 45% Left 50/50 Box Art & Metadata Stage + 55% `(` C-Curved 3D Arcade Wheel.
 * Shared across Local Library console folders, Smart/Custom Collections, and RomM Server folders.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SingleScreenSplitGameList(
    games: List<GameItem>,
    collectionApps: List<InstalledAppInfo> = emptyList(),
    focusedIndex: Int,
    accentColor: Color,
    isTouchOnlyMode: Boolean,
    isRommMode: Boolean = false,
    isMultiConsoleFolder: Boolean = false,
    sortFilterChipLabel: String? = null,
    onSortFilterChipClick: () -> Unit = {},
    isBatchMode: Boolean = false,
    selectedBatchGameIds: Set<String> = emptySet(),
    runningGameIds: Set<String> = emptySet(),
    raTrackedGameIds: Set<String> = emptySet(),
    rommInstalledIds: Set<String> = emptySet(),
    rommQueueByGameId: Map<String, DownloadQueueItem> = emptyMap(),
    alphabetBar: AlphabetBarState = AlphabetBarState(),
    onSelectIndex: (Int) -> Unit,
    onActivateIndex: (Int) -> Unit,
    onLongPressIndex: (Int) -> Unit,
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onTouchScrollVisibleIndexChanged: (Int) -> Unit = {},
    onListScrollActivity: () -> Unit = {},
    onLeftPaneTap: () -> Unit = {},
    onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    leftPaneMode: SplitLeftPaneMode = SplitLeftPaneMode.SINGLE_SCREEN_5050,
    topContentPaddingDp: Int = 8,
    bottomContentPaddingDp: Int = 14,
    descriptionScrollEvents: SharedFlow<Int>? = null,
    modifier: Modifier = Modifier
) {
    val entries = remember(games, collectionApps) {
        buildList(games.size + collectionApps.size) {
            games.forEachIndexed { idx, g -> add(SplitListEntry.GameEntry(g, idx)) }
            collectionApps.forEachIndexed { idx, a -> add(SplitListEntry.AppEntry(a, idx)) }
        }
    }
    if (entries.isEmpty()) return

    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val theme = LocalConsoleTheme.current

    val clampedFocusedIndex = focusedIndex.coerceIn(0, entries.lastIndex)
    val selectedEntry = entries[clampedFocusedIndex]

    // Track scroll direction, step cadence, fast-hold velocity, and gliding pill delta.
    var previousFocusedIndex by remember(entries.size) { mutableIntStateOf(clampedFocusedIndex) }
    var lastStepUptimeMs by remember { mutableLongStateOf(0L) }
    var scrollDirection by remember { mutableIntStateOf(1) }
    var isFastHoldStepping by remember { mutableStateOf(false) }
    var measuredRowsPerSecond by remember { mutableFloatStateOf(0f) }
    var lastStepGlideDelta by remember { mutableIntStateOf(0) }

    val previewTiltAnim = remember { Animatable(0f) }
    val wrapPulseOffsetAnim = remember { Animatable(0f) }

    // Instant preview swap on single D-pad steps; 95ms smart debounce when holding fast-scroll.
    var debouncedPreviewEntry by remember { mutableStateOf(selectedEntry) }

    LaunchedEffect(clampedFocusedIndex, selectedEntry.stableKey, entries.size) {
        val now = SystemClock.uptimeMillis()
        val rawDelta = clampedFocusedIndex - previousFocusedIndex
        val wrapped = SingleScreenListLogic.isBoundaryWrapStep(
            previousIndex = previousFocusedIndex,
            currentIndex = clampedFocusedIndex,
            totalCount = entries.size
        )
        if (rawDelta != 0) {
            val dir = when {
                wrapped && clampedFocusedIndex == 0 -> 1
                wrapped && clampedFocusedIndex == entries.lastIndex -> -1
                rawDelta > 0 -> 1
                else -> -1
            }
            scrollDirection = dir
            lastStepGlideDelta = if (wrapped) 0 else (previousFocusedIndex - clampedFocusedIndex).coerceIn(-3, 3)
            val dtMs = if (lastStepUptimeMs > 0L) (now - lastStepUptimeMs).coerceAtLeast(16L) else 250L
            lastStepUptimeMs = now
            val fastHold = !wrapped && abs(rawDelta) == 1 && dtMs < SingleScreenListLogic.SINGLE_STEP_INSTANT_THRESHOLD_MS
            isFastHoldStepping = fastHold
            if (fastHold) {
                val instantRps = (rawDelta.toFloat() * 1000f / dtMs.toFloat()).coerceIn(-32f, 32f)
                measuredRowsPerSecond = measuredRowsPerSecond * 0.45f + instantRps * 0.55f
            } else {
                measuredRowsPerSecond = 0f
            }
            previousFocusedIndex = clampedFocusedIndex

            if (wrapped && !reduceMotion) {
                val pulsePx = with(density) { (dir * -12).dp.toPx() }
                wrapPulseOffsetAnim.snapTo(pulsePx)
                wrapPulseOffsetAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }

        if (debouncedPreviewEntry.stableKey == selectedEntry.stableKey) {
            debouncedPreviewEntry = selectedEntry
        } else if (reduceMotion || !isFastHoldStepping) {
            debouncedPreviewEntry = selectedEntry
            if (!reduceMotion && rawDelta != 0) {
                previewTiltAnim.snapTo(scrollDirection * -3.6f)
                previewTiltAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        } else {
            delay(SingleScreenListLogic.PREVIEW_DEBOUNCE_MS)
            debouncedPreviewEntry = selectedEntry
            if (!reduceMotion) {
                previewTiltAnim.snapTo(scrollDirection * -4.2f)
                previewTiltAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
    }

    // Decay velocity tilt back to 0° smoothly once held scrolling pauses.
    LaunchedEffect(lastStepUptimeMs) {
        if (lastStepUptimeMs <= 0L) return@LaunchedEffect
        delay(130L)
        measuredRowsPerSecond = 0f
        isFastHoldStepping = false
    }

    val targetVelocityTiltDeg = if (reduceMotion) {
        0f
    } else {
        SingleScreenListLogic.wheelVelocityTiltDegrees(measuredRowsPerSecond)
    }
    val animatedVelocityTiltDeg by animateFloatAsState(
        targetValue = targetVelocityTiltDeg,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "wheelVelocityTiltDeg"
    )

    val listState = rememberLazyListState()
    var isUserDraggingList by remember { mutableStateOf(false) }
    var hasPendingTouchSettle by remember { mutableStateOf(false) }
    var lastProgrammaticIndex by remember(entries.size) { mutableIntStateOf(-1) }

    // Detect real touch drags on the wheel (distinct from programmatic D-pad scrolls).
    LaunchedEffect(listState.interactionSource) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDraggingList = true
                    hasPendingTouchSettle = true
                    onListScrollActivity()
                }
                is DragInteraction.Stop,
                is DragInteraction.Cancel -> {
                    isUserDraggingList = false
                }
            }
        }
    }

    // Track center-nearest visible row during touch scroll, prioritize covers, and magnetically settle on stop.
    LaunchedEffect(listState, entries) {
        snapshotFlow {
            val info = listState.layoutInfo
            val firstIdx = info.visibleItemsInfo.firstOrNull()?.index ?: listState.firstVisibleItemIndex
            val lastIdx = info.visibleItemsInfo.lastOrNull()?.index ?: firstIdx
            Triple(firstIdx, lastIdx, listState.isScrollInProgress)
        }
            .distinctUntilChanged()
            .collect { (firstIdx, lastIdx, scrolling) ->
                val clampedFirst = firstIdx.coerceIn(0, entries.lastIndex)
                val info = listState.layoutInfo
                val usableCenterY = ((info.viewportEndOffset - info.afterContentPadding) / 2).coerceAtLeast(1)
                val centerNearest = info.visibleItemsInfo.minByOrNull {
                    abs((it.offset + it.size / 2) - usableCenterY)
                }

                if (scrolling && (isUserDraggingList || hasPendingTouchSettle)) {
                    onListScrollActivity()
                    val handoffIdx = (centerNearest?.index ?: clampedFirst).coerceIn(0, entries.lastIndex)
                    onTouchScrollVisibleIndexChanged(handoffIdx)
                } else if (!scrolling && !isUserDraggingList && hasPendingTouchSettle) {
                    hasPendingTouchSettle = false
                    val settleTarget = when {
                        !listState.canScrollBackward -> 0
                        !listState.canScrollForward -> entries.lastIndex
                        else -> (centerNearest?.index ?: clampedFirst).coerceIn(0, entries.lastIndex)
                    }
                    lastProgrammaticIndex = settleTarget
                    if (settleTarget != clampedFocusedIndex) {
                        onSelectIndex(settleTarget)
                    }
                    if (!reduceMotion && listState.canScrollBackward && listState.canScrollForward && centerNearest != null) {
                        val deltaPx = (centerNearest.offset + centerNearest.size / 2) - usableCenterY
                        if (abs(deltaPx) > 3) {
                            listState.animateScrollBy(
                                value = deltaPx.toFloat(),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }
                }

                if (entries.isNotEmpty()) {
                    val safeLast = (lastIdx + 4).coerceAtMost(entries.lastIndex)
                    val urls = buildList {
                        for (i in clampedFirst..safeLast) {
                            val e = entries[i] as? SplitListEntry.GameEntry ?: continue
                            e.game.boxArtUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                            e.game.clearLogoUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                    if (urls.isNotEmpty()) {
                        onPrioritizeVisibleCovers(urls)
                    }
                }
            }
    }

    val rowHeightPx = with(density) { SingleScreenListLogic.UNIFORM_ROW_HEIGHT_DP.dp.roundToPx() }

    // Smoothly anchor active row near vertical center of the curved arcade wheel.
    LaunchedEffect(clampedFocusedIndex, entries.size) {
        if (isUserDraggingList || hasPendingTouchSettle) return@LaunchedEffect
        val layout = listState.layoutInfo
        val usableHeight = (layout.viewportEndOffset - layout.afterContentPadding).coerceAtLeast(rowHeightPx)
        val desiredOffset = ((usableHeight - rowHeightPx) / 2).coerceAtLeast(0)
        val wrapped = SingleScreenListLogic.isBoundaryWrapStep(
            previousIndex = lastProgrammaticIndex,
            currentIndex = clampedFocusedIndex,
            totalCount = entries.size
        )
        val jumpDistance = if (lastProgrammaticIndex >= 0) {
            abs(clampedFocusedIndex - lastProgrammaticIndex)
        } else {
            Int.MAX_VALUE
        }
        lastProgrammaticIndex = clampedFocusedIndex

        if (reduceMotion || wrapped || jumpDistance > 16) {
            listState.scrollToItem(clampedFocusedIndex, -desiredOffset)
            return@LaunchedEffect
        }

        val visibleItem = layout.visibleItemsInfo.firstOrNull { it.index == clampedFocusedIndex }
        if (visibleItem != null) {
            val deltaPx = visibleItem.offset - desiredOffset
            if (abs(deltaPx) > 2) {
                if (isFastHoldStepping) {
                    listState.animateScrollBy(
                        value = deltaPx.toFloat(),
                        animationSpec = tween(durationMillis = 62, easing = LinearOutSlowInEasing)
                    )
                } else {
                    listState.animateScrollBy(
                        value = deltaPx.toFloat(),
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }
        } else {
            if (isFastHoldStepping) {
                listState.scrollToItem(clampedFocusedIndex, -desiredOffset)
            } else {
                listState.animateScrollToItem(clampedFocusedIndex, -desiredOffset)
            }
        }
    }

    // Always-readable A-Z rail: bright at rest (0.90) and full 1.0 glow when focused or touch-scrubbed.
    var railTouchActive by remember { mutableStateOf(false) }
    val railAlpha by animateFloatAsState(
        targetValue = if (alphabetBar.isFocused || railTouchActive) {
            1f
        } else {
            SingleScreenListLogic.RESTING_ALPHABET_RAIL_ALPHA
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 160),
        label = "splitListAlphabetRailAlpha"
    )

    // Dead-center screen letter + game-count badge:
    // - Pinned continuously at 100% brightness while D-pad focus or finger stays on the Alphabet Rail.
    // - Sits at full brightness for 1.2s (1200ms) once leaving/releasing the rail, then dissolves slowly in place over 850ms.
    var centerBadgeLetter by remember { mutableStateOf(alphabetBar.activeBucket) }
    var centerBadgePulseSeq by remember { mutableIntStateOf(0) }
    var hasActiveCenterBadgeSession by remember { mutableStateOf(false) }
    val centerBadgeAlpha = remember { Animatable(0f) }

    val isRailInteractionActive = alphabetBar.showLetters &&
        SingleScreenListLogic.shouldTriggerCenterLetterBadge(
            isRailFocused = alphabetBar.isFocused,
            isRailTouchScrub = railTouchActive
        )

    LaunchedEffect(isRailInteractionActive, alphabetBar.activeBucket) {
        if (isRailInteractionActive) {
            centerBadgeLetter = alphabetBar.activeBucket
        }
    }

    LaunchedEffect(isRailInteractionActive, centerBadgePulseSeq, reduceMotion) {
        if (isRailInteractionActive) {
            hasActiveCenterBadgeSession = true
            if (reduceMotion) {
                centerBadgeAlpha.snapTo(1f)
            } else {
                centerBadgeAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = SingleScreenListLogic.CENTER_LETTER_FADE_IN_MS,
                        easing = LinearOutSlowInEasing
                    )
                )
            }
            return@LaunchedEffect
        }

        if (!hasActiveCenterBadgeSession && centerBadgePulseSeq <= 0) {
            return@LaunchedEffect
        }

        // Ensure micro-taps reach full 100% brightness before starting the 1.2s hold
        if (centerBadgeAlpha.value < 0.99f) {
            if (reduceMotion) {
                centerBadgeAlpha.snapTo(1f)
            } else {
                centerBadgeAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 90, easing = LinearOutSlowInEasing)
                )
            }
        }

        delay(SingleScreenListLogic.CENTER_LETTER_HOLD_MS)

        if (reduceMotion) {
            centerBadgeAlpha.snapTo(0f)
        } else {
            centerBadgeAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = SingleScreenListLogic.CENTER_LETTER_FADE_OUT_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }
        hasActiveCenterBadgeSession = false
    }

    val centerBadgeCount = alphabetBar.countByBucket[centerBadgeLetter]
        ?: entries.count {
            com.kvn92.arcds.data.model.AlphabetIndex.bucketForTitle(it.displayTitle) == centerBadgeLetter
        }

    val listVerticalEdgeFadeBrush = remember {
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.055f to Color.Black,
            0.945f to Color.Black,
            1.00f to Color.Transparent
        )
    }

    val curveStrength = remember(entries.size) {
        SingleScreenListLogic.wheelCurveStrength(entries.size)
    }
    val rowStridePx = with(density) {
        (SingleScreenListLogic.UNIFORM_ROW_HEIGHT_DP + SingleScreenListLogic.ROW_SPACING_DP).dp.toPx()
    }

    // Steady top & bottom safe margins prevent any overlap with floating prompts and avoid bounce on idle fade.
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("single_screen_split_game_list")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = topContentPaddingDp.dp,
                    bottom = bottomContentPaddingDp.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(BoxArtFitMath.SPLIT_PANE_GUTTER_DP.dp)
        ) {
            // LEFT 45% PANE: Strictly contained multi-aspect box art (+ metadata in Single Screen / fixed title in Dual Screen).
            Box(
                modifier = Modifier
                    .weight(SingleScreenListLogic.LEFT_PANE_WEIGHT)
                    .fillMaxHeight()
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onLeftPaneTap() })
                    }
                    .padding(start = 10.dp, end = 0.dp)
                    .graphicsLayer {
                        if (!reduceMotion && (isFastHoldStepping || isUserDraggingList)) {
                            rotationX = previewTiltAnim.value
                            cameraDistance = 15f * density.density
                        }
                    }
                    .testTag("split_left_preview_pane")
            ) {
                val isActivelyScrolling = isFastHoldStepping || isUserDraggingList
                AnimatedContent(
                    targetState = debouncedPreviewEntry,
                    transitionSpec = {
                        if (reduceMotion || !isActivelyScrolling) {
                            // Instant crisp swap on single D-pad taps or direct row clicks
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            // Smooth clean crossfade when continuously scrolling through mixed tall/wide covers
                            fadeIn(tween(150, easing = FastOutSlowInEasing))
                                .togetherWith(fadeOut(tween(110)))
                        }
                    },
                    contentKey = { it.stableKey },
                    modifier = Modifier.fillMaxSize(),
                    label = "splitLeftPreviewSwapOrCrossfade"
                ) { entry ->
                    when (entry) {
                        is SplitListEntry.GameEntry -> {
                            val game = entry.game
                            if (leftPaneMode == SplitLeftPaneMode.DUAL_SCREEN_FULL_BOX_ART) {
                                DualScreenFullBoxArtLeftPane(
                                    game = game,
                                    accentColor = accentColor,
                                    onCoverClick = {
                                        onLeftPaneTap()
                                        onActivateIndex(clampedFocusedIndex)
                                    },
                                    onCoverLongClick = {
                                        onLeftPaneTap()
                                        onLongPressIndex(clampedFocusedIndex)
                                    }
                                )
                            } else {
                                val queueItem = if (isRommMode) rommQueueByGameId[game.id] else null
                                val isDownloaded = isRommMode && (
                                    game.id in rommInstalledIds ||
                                        queueItem?.status == DownloadQueueStatus.COMPLETED
                                    )
                                GameLeftPreviewPane(
                                    game = game,
                                    accentColor = accentColor,
                                    isRaTracked = game.id in raTrackedGameIds,
                                    isRommMode = isRommMode,
                                    isRommDownloaded = isDownloaded,
                                    rommQueueItem = queueItem,
                                    descriptionScrollEvents = descriptionScrollEvents,
                                    onCoverClick = {
                                        onLeftPaneTap()
                                        onActivateIndex(clampedFocusedIndex)
                                    },
                                    onCoverLongClick = {
                                        onLeftPaneTap()
                                        onLongPressIndex(clampedFocusedIndex)
                                    }
                                )
                            }
                        }
                        is SplitListEntry.AppEntry -> {
                            if (leftPaneMode == SplitLeftPaneMode.DUAL_SCREEN_FULL_BOX_ART) {
                                DualScreenAppIconLeftPane(
                                    app = entry.app,
                                    accentColor = accentColor,
                                    onIconClick = {
                                        onLeftPaneTap()
                                        onActivateIndex(clampedFocusedIndex)
                                    },
                                    onIconLongClick = {
                                        onLeftPaneTap()
                                        onLongPressIndex(clampedFocusedIndex)
                                    }
                                )
                            } else {
                                AppLeftPreviewPane(
                                    app = entry.app,
                                    accentColor = accentColor,
                                    onIconClick = {
                                        onLeftPaneTap()
                                        onActivateIndex(clampedFocusedIndex)
                                    },
                                    onIconLongClick = {
                                        onLeftPaneTap()
                                        onLongPressIndex(clampedFocusedIndex)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // RIGHT 55% PANE: `(` C-Curved 3D Arcade Wheel + Fish-Eye Alphabet Rail.
            Column(
                modifier = Modifier
                    .weight(SingleScreenListLogic.RIGHT_PANE_WEIGHT)
                    .fillMaxHeight()
                    .testTag("split_right_list_pane"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!sortFilterChipLabel.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = if (alphabetBar.visible) 36.dp else 8.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .background(accentColor.copy(alpha = 0.16f))
                                .border(1.dp, accentColor.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
                                .consoleClickable(onClick = onSortFilterChipClick)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("split_active_sort_filter_chip")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Active sort or filter",
                                tint = accentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = sortFilterChipLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val paneHeightDp = maxHeight
                    val endRailPadding = if (alphabetBar.visible) 36.dp else 8.dp
                    val shortListExtraVerticalPad = remember(entries.size, paneHeightDp) {
                        if (entries.size <= 5) {
                            val totalRowsDp = (entries.size * SingleScreenListLogic.UNIFORM_ROW_HEIGHT_DP +
                                (entries.size - 1).coerceAtLeast(0) * SingleScreenListLogic.ROW_SPACING_DP).dp
                            ((paneHeightDp - totalRowsDp - 12.dp) / 2f).coerceAtLeast(4.dp)
                        } else {
                            6.dp
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            top = shortListExtraVerticalPad,
                            bottom = shortListExtraVerticalPad.coerceAtLeast(10.dp),
                            start = 10.dp,
                            end = endRailPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(SingleScreenListLogic.ROW_SPACING_DP.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                translationY = wrapPulseOffsetAnim.value
                            }
                            .drawWithContent {
                                drawContent()
                                if (entries.size > 5) {
                                    drawRect(
                                        brush = listVerticalEdgeFadeBrush,
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                            }
                            .testTag("split_game_lazy_column")
                    ) {
                        itemsIndexed(
                            items = entries,
                            key = { _, item -> item.stableKey }
                        ) { index, entry ->
                            val isSelected = index == clampedFocusedIndex
                            val pillGlideRows = if (isSelected) lastStepGlideDelta else 0
                            val rowModifier = Modifier.testTag("split_list_row_$index")
                            when (entry) {
                                is SplitListEntry.GameEntry -> {
                                    val game = entry.game
                                    val isRunning = !isRommMode && game.id in runningGameIds
                                    val isBatchSelected = game.id in selectedBatchGameIds
                                    val queueItem = if (isRommMode) rommQueueByGameId[game.id] else null
                                    val isDownloaded = isRommMode && (
                                        game.id in rommInstalledIds ||
                                            queueItem?.status == DownloadQueueStatus.COMPLETED
                                        )
                                    val consolePill = if (isMultiConsoleFolder) {
                                        SingleScreenListLogic.resolveConsoleShortPill(game.consoleId)
                                            .takeIf { it.isNotBlank() }
                                    } else {
                                        null
                                    }
                                    CurvedArcadeWheelRow(
                                        rowIndex = index,
                                        listState = listState,
                                        title = game.displayTitle,
                                        subtitle = SingleScreenListLogic.formatRowSubtitle(game.releaseYear, game.genre),
                                        consoleShortPill = consolePill,
                                        isSelected = isSelected,
                                        isRailFocused = alphabetBar.isFocused,
                                        isTouchOnlyMode = isTouchOnlyMode,
                                        accentColor = accentColor,
                                        curveStrength = curveStrength,
                                        velocityTiltDeg = animatedVelocityTiltDeg,
                                        pillGlideStartOffsetPx = pillGlideRows * rowStridePx,
                                        isBatchMode = isBatchMode,
                                        isBatchChecked = isBatchSelected,
                                        isRunning = isRunning,
                                        isFavorite = !isRommMode && game.isFavorite,
                                        isRommMode = isRommMode,
                                        isRommDownloaded = isDownloaded,
                                        rommQueueItem = queueItem,
                                        onClick = {
                                            when (
                                                SingleScreenListLogic.resolveTouchRowTap(
                                                    selectedIndex = clampedFocusedIndex,
                                                    tappedIndex = index,
                                                    isBatchMode = isBatchMode
                                                )
                                            ) {
                                                SplitRowTapOutcome.TOGGLE_BATCH,
                                                SplitRowTapOutcome.ACTIVATE -> onActivateIndex(index)
                                                SplitRowTapOutcome.PREVIEW -> onSelectIndex(index)
                                            }
                                        },
                                        onLongClick = { onLongPressIndex(index) },
                                        modifier = rowModifier
                                    )
                                }
                                is SplitListEntry.AppEntry -> {
                                    val app = entry.app
                                    CurvedArcadeWheelRow(
                                        rowIndex = index,
                                        listState = listState,
                                        title = app.shortcut.label,
                                        subtitle = resolveAndroidAppCategoryLabel(app.androidCategory),
                                        consoleShortPill = if (isMultiConsoleFolder) "APP" else null,
                                        isSelected = isSelected,
                                        isRailFocused = alphabetBar.isFocused,
                                        isTouchOnlyMode = isTouchOnlyMode,
                                        accentColor = accentColor,
                                        curveStrength = curveStrength,
                                        velocityTiltDeg = animatedVelocityTiltDeg,
                                        pillGlideStartOffsetPx = pillGlideRows * rowStridePx,
                                        isBatchMode = false,
                                        isBatchChecked = false,
                                        isRunning = false,
                                        isFavorite = app.shortcut.isPinnedToHome,
                                        isRommMode = false,
                                        isRommDownloaded = false,
                                        rommQueueItem = null,
                                        onClick = {
                                            when (
                                                SingleScreenListLogic.resolveTouchRowTap(
                                                    selectedIndex = clampedFocusedIndex,
                                                    tappedIndex = index,
                                                    isBatchMode = false
                                                )
                                            ) {
                                                SplitRowTapOutcome.ACTIVATE -> onActivateIndex(index)
                                                else -> onSelectIndex(index)
                                            }
                                        },
                                        onLongClick = { onLongPressIndex(index) },
                                        modifier = rowModifier
                                    )
                                }
                            }
                        }
                    }

                    // Always-readable scrubbable A-Z fish-eye fast scroll bar along the right edge
                    if (alphabetBar.visible) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(top = 2.dp, bottom = 2.dp, end = 2.dp)
                                .alpha(railAlpha)
                        ) {
                            AlphabetFastScrollBar(
                                state = alphabetBar,
                                accentColor = accentColor,
                                showSideBubble = false,
                                onTouchScrubbingChange = { active ->
                                    railTouchActive = active
                                    if (active) {
                                        hasActiveCenterBadgeSession = true
                                    }
                                },
                                onSelectBucket = { bucket ->
                                    centerBadgeLetter = bucket
                                    hasActiveCenterBadgeSession = true
                                    centerBadgePulseSeq += 1
                                    onSelectAlphabetBucket(bucket)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Steady dead-center glass letter + game count HUD (pinned on rail, 1.2s hold, 850ms slow dissolve in place)
        if (centerBadgeAlpha.value > 0.005f) {
            val badgeShape = RoundedCornerShape(22.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        alpha = centerBadgeAlpha.value
                    }
                    .widthIn(min = 104.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = badgeShape,
                        ambientColor = Color.Black.copy(alpha = 0.84f),
                        spotColor = accentColor.copy(alpha = 0.58f),
                        clip = false
                    )
                    .clip(badgeShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.28f),
                                theme.glassSurfaceStrong.copy(alpha = 0.96f)
                            )
                        )
                    )
                    .border(1.5.dp, accentColor.copy(alpha = 0.92f), badgeShape)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("split_center_letter_badge")
            ) {
                AnimatedContent(
                    targetState = centerBadgeLetter to centerBadgeCount,
                    transitionSpec = {
                        if (reduceMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(SingleScreenListLogic.CENTER_LETTER_MORPH_MS))
                                .togetherWith(fadeOut(tween(90)))
                        }
                    },
                    label = "centerLetterBadgeMorph"
                ) { (displayLetter, displayCount) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = displayLetter.toString(),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 38.sp,
                                lineHeight = 42.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = LauncherColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = SingleScreenListLogic.formatCenterBadgeCount(displayCount),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = accentColor.copy(alpha = 0.94f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameLeftPreviewPane(
    game: GameItem,
    accentColor: Color,
    isRaTracked: Boolean,
    isRommMode: Boolean,
    isRommDownloaded: Boolean,
    rommQueueItem: DownloadQueueItem?,
    descriptionScrollEvents: SharedFlow<Int>? = null,
    onCoverClick: () -> Unit,
    onCoverLongClick: () -> Unit
) {
    val discCount = remember(game.discUrisJson) {
        MultiDiscGrouper.decodeDiscs(game.discUrisJson).size
    }
    val playtimeLabel = remember(game.playTimeMinutes) {
        SingleScreenListLogic.formatPlaytimeOrNull(game.playTimeMinutes)
    }
    val ratingLabel = remember(game.rating) {
        SingleScreenListLogic.formatRating(game.rating)
    }
    val synopsis = remember(game.description) {
        SingleScreenListLogic.sanitizeSynopsis(game.description)
    }
    val studio = remember(game.developer, game.publisher) {
        game.developer?.trim()?.takeIf { it.isNotBlank() }
            ?: game.publisher?.trim()?.takeIf { it.isNotBlank() }
    }
    val metaLine = remember(game.releaseYear, studio, game.genre, ratingLabel, playtimeLabel) {
        buildList {
            game.releaseYear?.takeIf { it > 0 }?.let { add(it.toString()) }
            studio?.let { add(it) }
            game.genre?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
            ratingLabel?.let { add(it) }
            playtimeLabel?.let { add(it) }
        }.joinToString(" • ")
    }
    val dividerBrush = remember(accentColor) {
        Brush.horizontalGradient(
            0.0f to Color.Transparent,
            0.25f to Color.White.copy(alpha = 0.12f),
            0.50f to accentColor.copy(alpha = 0.44f),
            0.75f to Color.White.copy(alpha = 0.12f),
            1.0f to Color.Transparent
        )
    }
    val glassRimBrush = remember(accentColor) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.36f),
                Color.White.copy(alpha = 0.14f),
                accentColor.copy(alpha = 0.44f)
            )
        )
    }

    val coverShape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // TOP 50%: Strictly contained multi-aspect box art vertically centered with a tight 1dp glass rim & shadow.
        // Crossfades into a muted looping video preview after 2s idle when a video snap exists.
        val resolvedVideoUri = game.videoUriOverride?.takeIf { it.isNotBlank() }
            ?: game.videoPreviewUrl?.takeIf { it.isNotBlank() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(SingleScreenListLogic.TOP_ART_WEIGHT)
                .padding(top = 2.dp, bottom = 6.dp)
                .testTag("split_left_top_art_half")
        ) {
            FittedGlassBoxArtStage(
                game = game,
                accentColor = accentColor,
                glassRimBrush = glassRimBrush,
                coverShape = coverShape,
                shadowElevationDp = 16,
                onCoverClick = onCoverClick,
                onCoverLongClick = onCoverLongClick,
                modifier = Modifier.fillMaxSize()
            )
            if (!resolvedVideoUri.isNullOrBlank()) {
                IdleGameVideoPreviewLayer(
                    gameKey = game.id,
                    title = game.displayTitle,
                    videoUri = resolvedVideoUri,
                    accent = accentColor,
                    disableAutoPlay = LocalReduceMotion.current || com.kvn92.arcds.ui.theme.LocalBatterySaver.current,
                    fallbackTargetName = "BOX_ART",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(coverShape)
                )
            }
        }

        // BOTTOM 50%: Centered ClearLogo/title, mono metadata, status pills, and left-aligned synopsis column.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(SingleScreenListLogic.BOTTOM_METADATA_WEIGHT)
                .padding(top = 4.dp, bottom = 2.dp, start = 6.dp, end = 6.dp)
                .testTag("split_left_bottom_metadata_half"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.Top)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.66f)
                    .height(1.dp)
                    .background(dividerBrush)
            )

            NormalizedGameClearLogo(
                logoUrl = game.clearLogoUrl,
                contentDescription = game.displayTitle,
                preset = GameClearLogoPreset.SPLIT_PANE_HEADER,
                alignment = Alignment.Center,
                fillSlotWidth = true,
                reserveSlotHeight = false,
                fallback = {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.2.sp
                        ),
                        color = LauncherColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )

            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 11.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = LauncherColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (discCount > 1 || isRaTracked || isRommMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (discCount > 1) {
                        MetadataPillBadge(
                            icon = Icons.Rounded.DiscFull,
                            text = "$discCount Discs",
                            tint = accentColor
                        )
                    }
                    if (isRaTracked) {
                        MetadataPillBadge(
                            icon = Icons.Rounded.EmojiEvents,
                            text = "RA",
                            tint = Color(0xFFFFC857)
                        )
                    }
                    if (isRommMode) {
                        RommPreviewStatusPill(
                            isDownloaded = isRommDownloaded,
                            queueItem = rommQueueItem,
                            accentColor = accentColor
                        )
                    }
                }
            }

            // Left-aligned synopsis framed inside a scrollable column centered beneath the header.
            // Supports both touch scrolling and Right Stick Up/Down scrolling via descriptionScrollEvents.
            if (synopsis != null) {
                val synopsisScroll = rememberScrollState()
                val reduceMotionLocal = LocalReduceMotion.current
                LaunchedEffect(descriptionScrollEvents, game.id) {
                    val events = descriptionScrollEvents ?: return@LaunchedEffect
                    events.collect { direction ->
                        val max = synopsisScroll.maxValue
                        if (max <= 0) return@collect
                        val target = (synopsisScroll.value + direction * 72).coerceIn(0, max)
                        if (reduceMotionLocal) {
                            synopsisScroll.scrollTo(target)
                        } else {
                            synopsisScroll.animateScrollTo(target, tween(durationMillis = 150))
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 4.dp)
                        .verticalScroll(synopsisScroll),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = synopsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.5.sp
                        ),
                        color = LauncherColors.TextSecondary.copy(alpha = 0.88f),
                        textAlign = TextAlign.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("split_left_game_synopsis")
                    )
                }
            }
        }
    }
}

@Composable
private fun RommPreviewStatusPill(
    isDownloaded: Boolean,
    queueItem: DownloadQueueItem?,
    accentColor: Color
) {
    val pillShape = RoundedCornerShape(999.dp)
    when (queueItem?.status) {
        DownloadQueueStatus.DOWNLOADING -> {
            val frac = queueItem.progressFraction.coerceIn(0f, 1f)
            val pct = (frac * 100f).toInt().coerceIn(0, 100)
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), pillShape)
                    .testTag("split_left_romm_status_pill")
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(frac.coerceAtLeast(0.06f))
                            .background(accentColor.copy(alpha = 0.26f))
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Downloading,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Downloading $pct%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
        DownloadQueueStatus.PAUSED -> {
            val pct = (queueItem.progressFraction * 100f).toInt().coerceIn(0, 100)
            MetadataPillBadge(
                icon = Icons.Rounded.PauseCircle,
                text = "Paused $pct%",
                tint = Color(0xFFFFB74D)
            )
        }
        DownloadQueueStatus.QUEUED -> {
            MetadataPillBadge(
                icon = Icons.Rounded.Schedule,
                text = "Queued",
                tint = accentColor
            )
        }
        else -> {
            if (isDownloaded) {
                MetadataPillBadge(
                    icon = Icons.Rounded.CheckCircle,
                    text = "On Device",
                    tint = Color(0xFF4ADE80)
                )
            } else {
                MetadataPillBadge(
                    icon = Icons.Rounded.CloudQueue,
                    text = "Cloud ROM",
                    tint = LauncherColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun UnscrapedConsoleArtCard(
    consoleId: String,
    title: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    Box(
        modifier = modifier
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(12.dp),
                ambientColor = accentColor.copy(alpha = 0.36f),
                spotColor = accentColor.copy(alpha = 0.52f),
                clip = false
            )
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        theme.glassSurfaceStrong.copy(alpha = 0.92f),
                        Color(0xFF0A0D14)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.32f), accentColor.copy(alpha = 0.42f))
                ),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ConsoleHardwareEmblem(
                consoleId = consoleId,
                primaryAccent = accentColor,
                strokeAlpha = 0.88f,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppLeftPreviewPane(
    app: InstalledAppInfo,
    accentColor: Color,
    onIconClick: () -> Unit,
    onIconLongClick: () -> Unit
) {
    val category = remember(app.androidCategory) {
        resolveAndroidAppCategoryLabel(app.androidCategory)
    }
    val playtimeLabel = remember(app.shortcut.playTimeMinutes) {
        SingleScreenListLogic.formatPlaytimeOrNull(app.shortcut.playTimeMinutes)
    }
    val dividerBrush = remember(accentColor) {
        Brush.horizontalGradient(
            0.0f to Color.Transparent,
            0.25f to Color.White.copy(alpha = 0.12f),
            0.50f to accentColor.copy(alpha = 0.44f),
            0.75f to Color.White.copy(alpha = 0.12f),
            1.0f to Color.Transparent
        )
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(SingleScreenListLogic.TOP_ART_WEIGHT)
                .padding(top = 2.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(118.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = accentColor.copy(alpha = 0.36f),
                        spotColor = accentColor.copy(alpha = 0.54f),
                        clip = false
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(24.dp))
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onIconClick,
                        onLongClick = onIconLongClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = app.shortcut.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = app.shortcut.label,
                        tint = accentColor,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(SingleScreenListLogic.BOTTOM_METADATA_WEIGHT)
                .padding(top = 4.dp, bottom = 2.dp, start = 6.dp, end = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.66f)
                    .height(1.dp)
                    .background(dividerBrush)
            )
            Text(
                text = app.shortcut.label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = LauncherColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val subLine = listOfNotNull(category, playtimeLabel).joinToString(" • ")
            Text(
                text = subLine,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 11.sp
                ),
                color = LauncherColors.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dual-Screen Top Screen Left 45% Pane:
 * Displays the whole uncropped box art at natural aspect ratio with the game's clear logo
 * or crisp 2-line title anchored underneath, while rich video & metadata live on Screen 2.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DualScreenFullBoxArtLeftPane(
    game: GameItem,
    accentColor: Color,
    onCoverClick: () -> Unit,
    onCoverLongClick: () -> Unit
) {
    val dividerBrush = remember(accentColor) {
        Brush.horizontalGradient(
            0.0f to Color.Transparent,
            0.22f to Color.White.copy(alpha = 0.14f),
            0.50f to accentColor.copy(alpha = 0.48f),
            0.78f to Color.White.copy(alpha = 0.14f),
            1.0f to Color.Transparent
        )
    }
    val glassRimBrush = remember(accentColor) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.38f),
                Color.White.copy(alpha = 0.14f),
                accentColor.copy(alpha = 0.46f)
            )
        )
    }

    val coverShape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("dual_screen_full_box_art_pane"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Strictly contained multi-aspect box art vertically centered inside the left pane above the fixed title slot.
        FittedGlassBoxArtStage(
            game = game,
            accentColor = accentColor,
            glassRimBrush = glassRimBrush,
            coverShape = coverShape,
            shadowElevationDp = 18,
            onCoverClick = onCoverClick,
            onCoverLongClick = onCoverLongClick,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("dual_screen_whole_box_art")
        )

        // Fixed-height Clear Logo or title anchor pinned cleanly at the bottom slot regardless of cover aspect ratio.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 6.dp)
                .testTag("dual_screen_box_art_title_anchor"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(1.dp)
                    .background(dividerBrush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                NormalizedGameClearLogo(
                    logoUrl = game.clearLogoUrl,
                    contentDescription = game.displayTitle,
                    preset = GameClearLogoPreset.SPLIT_PANE_HEADER,
                    alignment = Alignment.Center,
                    fillSlotWidth = true,
                    reserveSlotHeight = false,
                    fallback = {
                        Text(
                            text = game.displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.2.sp
                            ),
                            color = LauncherColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                )
            }
        }
    }
}

/**
 * Shared multi-aspect box-art stage used identically by both Single-Screen and Dual-Screen game lists.
 * Computes exact aspect-preserving bounds via [BoxArtFitMath.computeFittedBounds] inside [BoxWithConstraints]
 * so tall portrait covers, square CD cases, and wide horizontal SNES/N64 boxes all stay strictly inside
 * the left pane, vertically centered, hugged by a crisp 1dp glass rim and console-tinted drop shadow.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FittedGlassBoxArtStage(
    game: GameItem,
    accentColor: Color,
    glassRimBrush: Brush,
    coverShape: RoundedCornerShape,
    shadowElevationDp: Int,
    onCoverClick: () -> Unit,
    onCoverLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var boxArtFailed by remember(game.boxArtUrl) { mutableStateOf(false) }
    var boxArtAspectRatio by remember(game.boxArtUrl) { mutableStateOf<Float?>(null) }
    val hasBoxArt = !game.boxArtUrl.isNullOrBlank() && !boxArtFailed

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        // Reserve a slim 6dp perimeter inside the stage so the console-tinted shadow breathes cleanly without clipping
        // and never encroaches on the 12dp split gutter.
        val shadowPad = 6.dp
        val availWidthDp = (maxWidth - shadowPad * 2).coerceAtLeast(32.dp)
        val availHeightDp = (maxHeight - shadowPad * 2).coerceAtLeast(32.dp)

        if (hasBoxArt) {
            val ratio = boxArtAspectRatio
            if (ratio != null) {
                val fitted = BoxArtFitMath.computeFittedBounds(
                    availableWidth = availWidthDp.value,
                    availableHeight = availHeightDp.value,
                    aspectRatio = ratio
                )
                Box(
                    modifier = Modifier
                        .size(width = fitted.width.dp, height = fitted.height.dp)
                        .shadow(
                            elevation = shadowElevationDp.dp,
                            shape = coverShape,
                            ambientColor = accentColor.copy(alpha = 0.44f),
                            spotColor = accentColor.copy(alpha = 0.64f),
                            clip = false
                        )
                        .clip(coverShape)
                        .border(1.dp, glassRimBrush, coverShape)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCoverClick,
                            onLongClick = onCoverLongClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(game.boxArtUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = game.displayTitle,
                        contentScale = ContentScale.Fit,
                        onSuccess = { state ->
                            val s = state.painter.intrinsicSize
                            if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                                boxArtAspectRatio = s.width / s.height
                            }
                        },
                        onError = { boxArtFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                    ArtworkDebugTagOverlay(
                        imageKey = game.boxArtUrl,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                }
            } else {
                // First decode frame before intrinsic aspect ratio is known: stay strictly inside availWidth x availHeight.
                Box(
                    modifier = Modifier
                        .sizeIn(maxWidth = availWidthDp, maxHeight = availHeightDp)
                        .clip(coverShape)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCoverClick,
                            onLongClick = onCoverLongClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(game.boxArtUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = game.displayTitle,
                        contentScale = ContentScale.Fit,
                        onSuccess = { state ->
                            val s = state.painter.intrinsicSize
                            if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                                boxArtAspectRatio = s.width / s.height
                            }
                        },
                        onError = { boxArtFailed = true },
                        modifier = Modifier.sizeIn(maxWidth = availWidthDp, maxHeight = availHeightDp)
                    )
                }
            }
        } else {
            val fallbackFitted = BoxArtFitMath.computeFittedBounds(
                availableWidth = availWidthDp.value.coerceAtMost(240f),
                availableHeight = availHeightDp.value * 0.92f,
                aspectRatio = BoxArtFitMath.DEFAULT_FALLBACK_RATIO
            )
            UnscrapedConsoleArtCard(
                consoleId = game.consoleId,
                title = game.displayTitle,
                accentColor = accentColor,
                modifier = Modifier
                    .size(width = fallbackFitted.width.dp, height = fallbackFitted.height.dp)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCoverClick,
                        onLongClick = onCoverLongClick
                    )
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DualScreenAppIconLeftPane(
    app: InstalledAppInfo,
    accentColor: Color,
    onIconClick: () -> Unit,
    onIconLongClick: () -> Unit
) {
    val dividerBrush = remember(accentColor) {
        Brush.horizontalGradient(
            0.0f to Color.Transparent,
            0.22f to Color.White.copy(alpha = 0.14f),
            0.50f to accentColor.copy(alpha = 0.48f),
            0.78f to Color.White.copy(alpha = 0.14f),
            1.0f to Color.Transparent
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = accentColor.copy(alpha = 0.36f),
                        spotColor = accentColor.copy(alpha = 0.56f),
                        clip = false
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onIconClick,
                        onLongClick = onIconLongClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = app.shortcut.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = app.shortcut.label,
                        tint = accentColor,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(1.dp)
                    .background(dividerBrush)
            )
            Text(
                text = app.shortcut.label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = LauncherColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetadataPillBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.44f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            color = tint,
            maxLines = 1
        )
    }
}

/**
 * Uniform `64.dp` two-line-ready C-curved arcade wheel row with draw-phase 3D arc & depth taper,
 * spring-gliding neon highlight pill, diagonal specular sheen sweep, and dimmed rail-anchor state.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CurvedArcadeWheelRow(
    rowIndex: Int,
    listState: LazyListState,
    title: String,
    subtitle: String?,
    consoleShortPill: String?,
    isSelected: Boolean,
    isRailFocused: Boolean,
    isTouchOnlyMode: Boolean,
    accentColor: Color,
    curveStrength: Float,
    velocityTiltDeg: Float,
    pillGlideStartOffsetPx: Float,
    isBatchMode: Boolean,
    isBatchChecked: Boolean,
    isRunning: Boolean,
    isFavorite: Boolean,
    isRommMode: Boolean,
    isRommDownloaded: Boolean,
    rommQueueItem: DownloadQueueItem?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val rowShape = RoundedCornerShape(12.dp)

    val rowProgress = remember(rommQueueItem) {
        if (isRommMode) SingleScreenListLogic.computeRommRowProgress(rommQueueItem) else null
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rowProgress ?: 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "rommRowProgressSweep"
    )

    // Spring-gliding highlight pill offset & diagonal specular sheen when entering selection.
    val pillGlideY = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(1.4f) }

    LaunchedEffect(isSelected) {
        if (isSelected && !reduceMotion) {
            if (abs(pillGlideStartOffsetPx) > 1f) {
                pillGlideY.snapTo(pillGlideStartOffsetPx)
                pillGlideY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 780f
                    )
                )
            } else {
                pillGlideY.snapTo(0f)
            }
        } else {
            pillGlideY.snapTo(0f)
        }
    }

    LaunchedEffect(isSelected, isRailFocused) {
        if (isSelected && !isRailFocused && !isTouchOnlyMode && !reduceMotion) {
            sheenProgress.snapTo(-0.35f)
            sheenProgress.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(durationMillis = 290, easing = FastOutSlowInEasing)
            )
        } else {
            sheenProgress.snapTo(1.4f)
        }
    }

    val baseBgColor = when {
        isBatchChecked && !isSelected -> accentColor.copy(alpha = 0.12f)
        else -> theme.glassSurface.copy(alpha = 0.34f)
    }
    val baseBorderColor = when {
        isBatchChecked && !isSelected -> accentColor.copy(alpha = 0.36f)
        else -> Color.White.copy(alpha = 0.07f)
    }

    val activePillBgTarget = when {
        isSelected && !isTouchOnlyMode && !isRailFocused -> accentColor.copy(alpha = 0.25f)
        isSelected && isRailFocused -> accentColor.copy(alpha = 0.13f)
        isSelected -> accentColor.copy(alpha = 0.17f)
        else -> Color.Transparent
    }
    val activePillBorderTarget = when {
        isSelected && !isTouchOnlyMode && !isRailFocused -> accentColor.copy(alpha = 0.96f)
        isSelected && isRailFocused -> accentColor.copy(alpha = 0.45f)
        isSelected -> accentColor.copy(alpha = 0.46f)
        else -> Color.Transparent
    }
    val activePillBg by animateColorAsState(
        targetValue = activePillBgTarget,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 130),
        label = "wheelActivePillBg"
    )
    val activePillBorder by animateColorAsState(
        targetValue = activePillBorderTarget,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 130),
        label = "wheelActivePillBorder"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SingleScreenListLogic.UNIFORM_ROW_HEIGHT_DP.dp)
            .padding(end = 4.dp)
            .graphicsLayer {
                if (reduceMotion) {
                    clip = false
                    return@graphicsLayer
                }
                val layout = listState.layoutInfo
                val usableEnd = (layout.viewportEndOffset - layout.afterContentPadding).coerceAtLeast(1)
                val halfSpan = (usableEnd / 2f).coerceAtLeast(1f)
                val itemInfo = layout.visibleItemsInfo.firstOrNull { it.index == rowIndex }
                val normalizedY = if (itemInfo != null) {
                    val itemCenter = itemInfo.offset + itemInfo.size / 2f
                    ((itemCenter - halfSpan) / halfSpan).coerceIn(-1.25f, 1.25f)
                } else {
                    0f
                }

                val arcOffsetPx = SingleScreenListLogic.wheelArcOffsetDp(
                    normalizedY = normalizedY,
                    isSelected = isSelected && !isTouchOnlyMode,
                    isRailFocused = isRailFocused,
                    curveStrength = curveStrength
                ) * density
                val rowScale = SingleScreenListLogic.wheelRowScale(
                    normalizedY = normalizedY,
                    isSelected = isSelected && !isTouchOnlyMode,
                    isRailFocused = isRailFocused,
                    curveStrength = curveStrength
                )
                val rowAlpha = SingleScreenListLogic.wheelRowAlpha(
                    normalizedY = normalizedY,
                    isSelected = isSelected,
                    curveStrength = curveStrength
                )

                translationX = arcOffsetPx
                scaleX = rowScale
                scaleY = rowScale
                alpha = rowAlpha
                rotationX = velocityTiltDeg - (normalizedY * 4.5f * curveStrength)
                cameraDistance = 16f * density
                clip = false
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // Resting frosted base card
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(rowShape)
                .background(baseBgColor)
                .border(1.dp, baseBorderColor, rowShape)
        )

        // Spring-gliding focus highlight pill + diagonal specular sheen sweep (dimmed anchor when rail is focused)
        if (isSelected) {
            val pillBorderWidth = if (!isTouchOnlyMode && !isRailFocused) 1.5.dp else 1.dp
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        translationY = pillGlideY.value
                        clip = false
                    }
                    .then(
                        if (!isTouchOnlyMode && !isRailFocused) {
                            Modifier.shadow(
                                elevation = 10.dp,
                                shape = rowShape,
                                ambientColor = accentColor.copy(alpha = 0.36f),
                                spotColor = accentColor.copy(alpha = 0.55f),
                                clip = false
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(rowShape)
                    .background(activePillBg)
                    .border(pillBorderWidth, activePillBorder, rowShape)
                    .drawWithContent {
                        drawContent()
                        val p = sheenProgress.value
                        if (p in -0.35f..1.30f) {
                            val bandCenter = size.width * p
                            val halfBand = size.width * 0.24f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.16f),
                                        accentColor.copy(alpha = 0.20f),
                                        Color.Transparent
                                    ),
                                    start = Offset(bandCenter - halfBand, 0f),
                                    end = Offset(bandCenter + halfBand, size.height)
                                )
                            )
                        }
                    }
            )
        }

        // Soft translucent accent progress sweep behind row text for active RomM downloads
        if (rowProgress != null) {
            val isPaused = rommQueueItem?.status == DownloadQueueStatus.PAUSED
            val sweepColor = if (isPaused) {
                Color(0xFFFFB74D).copy(alpha = 0.24f)
            } else {
                accentColor.copy(alpha = 0.30f)
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(rowShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    sweepColor.copy(alpha = sweepColor.alpha * 0.72f),
                                    sweepColor
                                )
                            )
                        )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isSelected && !isTouchOnlyMode) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            accentColor.copy(alpha = if (isRailFocused) 0.48f else 1f)
                        )
                )
            }

            if (isBatchMode) {
                Icon(
                    imageVector = if (isBatchChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = if (isBatchChecked) "Selected" else "Not selected",
                    tint = if (isBatchChecked) accentColor else LauncherColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.5.sp,
                        lineHeight = 16.5.sp
                    ),
                    color = if (isSelected) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.90f),
                    maxLines = if (isSelected) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.8.sp,
                            lineHeight = 13.sp
                        ),
                        color = if (isSelected) LauncherColors.TextSecondary else LauncherColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right-side console tag + status indicators
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!consoleShortPill.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isSelected) accentColor.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                width = 0.75.dp,
                                color = if (isSelected) accentColor.copy(alpha = 0.58f)
                                else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = consoleShortPill,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp
                            ),
                            color = if (isSelected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }

                if (isRunning) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF22C55E).copy(alpha = 0.22f))
                            .border(1.dp, Color(0xFF4ADE80).copy(alpha = 0.72f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "RUNNING",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color(0xFF4ADE80),
                            maxLines = 1
                        )
                    }
                }

                if (isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = Color(0xFFFFC857),
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (isRommMode) {
                    when (rommQueueItem?.status) {
                        DownloadQueueStatus.DOWNLOADING -> {
                            val pct = (rommQueueItem.progressFraction * 100f).toInt().coerceIn(0, 100)
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = accentColor,
                                maxLines = 1
                            )
                        }
                        DownloadQueueStatus.PAUSED -> {
                            val pct = (rommQueueItem.progressFraction * 100f).toInt().coerceIn(0, 100)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PauseCircle,
                                    contentDescription = "Download paused",
                                    tint = Color(0xFFFFB74D),
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFFFFB74D),
                                    maxLines = 1
                                )
                            }
                        }
                        DownloadQueueStatus.QUEUED -> {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Queued for download",
                                tint = accentColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        else -> {
                            if (isRommDownloaded) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Downloaded on device",
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(17.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = "Available on RomM server",
                                    tint = LauncherColors.TextMuted.copy(alpha = 0.72f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveAndroidAppCategoryLabel(category: Int): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "Android App"
    return when (category) {
        ApplicationInfo.CATEGORY_GAME -> "Android Game"
        ApplicationInfo.CATEGORY_AUDIO -> "Audio App"
        ApplicationInfo.CATEGORY_VIDEO -> "Video App"
        ApplicationInfo.CATEGORY_IMAGE -> "Photo & Image"
        ApplicationInfo.CATEGORY_SOCIAL -> "Social"
        ApplicationInfo.CATEGORY_NEWS -> "News"
        ApplicationInfo.CATEGORY_MAPS -> "Maps & Navigation"
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
        else -> "Android App"
    }
}

/**
 * Compact auto-hiding detail top bar shown ONLY in Single Screen Touch-Only Mode
 * (completely hidden when a physical controller is connected in Hybrid Mode).
 */
@Composable
fun TouchOnlyDetailTopBarOverlay(
    visible: Boolean,
    title: String,
    subtitleBadge: String?,
    accentColor: Color,
    isBatchMode: Boolean,
    showSearchButton: Boolean,
    showSyncButton: Boolean,
    onBack: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    onToggleSelect: () -> Unit,
    onSearchOrSync: () -> Unit,
    onTopEdgeTap: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current

    Box(modifier = modifier.fillMaxWidth()) {
        if (!visible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onTopEdgeTap() })
                    }
                    .testTag("touch_detail_top_edge_wake")
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(220)) + slideOutVertically(tween(200)) { -it / 2 },
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.glassSurfaceStrong.copy(alpha = 0.90f))
                    .border(1.dp, accentColor.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("touch_only_detail_top_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        onInteraction()
                        onBack()
                    },
                    modifier = Modifier.testTag("touch_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to consoles",
                        tint = LauncherColors.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitleBadge.isNullOrBlank()) {
                        Text(
                            text = subtitleBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp
                            ),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onCycleSort()
                    },
                    modifier = Modifier.testTag("touch_detail_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Cycle sort order",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onCycleFilter()
                    },
                    modifier = Modifier.testTag("touch_detail_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = "Cycle filter",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onToggleSelect()
                    },
                    modifier = Modifier.testTag("touch_detail_select_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = if (isBatchMode) "Exit batch select" else "Batch select",
                        tint = if (isBatchMode) accentColor else LauncherColors.TextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                if (showSearchButton || showSyncButton) {
                    IconButton(
                        onClick = {
                            onInteraction()
                            onSearchOrSync()
                        },
                        modifier = Modifier.testTag(if (showSearchButton) "touch_detail_search_button" else "touch_detail_sync_button")
                    ) {
                        Icon(
                            imageVector = if (showSearchButton) Icons.Rounded.Search else Icons.Rounded.CloudSync,
                            contentDescription = if (showSearchButton) "Search library" else "Sync RomM server",
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}
