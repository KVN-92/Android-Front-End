package com.kvn92.arcds.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint as AndroidPaint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import coil.size.Size
import coil.transform.Transformation
import com.kvn92.arcds.data.model.BuiltInLibraryFolderKind
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleLogoVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Curated iconic game showcase entry displayed below a real console's bio,
 * automatically enriched with scraped box art and quick-launch link when owned.
 */
@Immutable
data class ConsoleBestGameShowcase(
    val title: String,
    val releaseYear: Int,
    val genre: String,
    val boxArtUrl: String? = null,
    val ownedGame: GameItem? = null
)

/**
 * Pure-Kotlin resolver matching curated iconic games for a real console against owned library ROMs.
 */
object ConsoleBestGamesResolver {
    private val PAREN_BRACKET_REGEX = Regex("\\s*[(\\[][^)\\]]*[)\\]]")
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val STOP_WORDS = setOf("the", "of", "and", "in", "to", "a", "an", "for", "on")

    fun normalizeTitle(raw: String): String = raw
        .lowercase()
        .replace(PAREN_BRACKET_REGEX, " ")
        .replace(NON_ALNUM_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
        .removePrefix("the ")
        .trim()

    fun resolveForConsole(
        consoleId: String?,
        ownedGamesInConsole: List<GameItem> = emptyList(),
        prefer3dBoxArt: Boolean = true
    ): List<ConsoleBestGameShowcase> = resolveCandidatePoolForConsole(
        consoleId = consoleId,
        ownedGamesInConsole = ownedGamesInConsole,
        prefer3dBoxArt = prefer3dBoxArt
    )

    fun resolveCandidatePoolForConsole(
        consoleId: String?,
        ownedGamesInConsole: List<GameItem> = emptyList(),
        prefer3dBoxArt: Boolean = true
    ): List<ConsoleBestGameShowcase> {
        if (consoleId.isNullOrBlank()) return emptyList()
        val curated = BuiltInConsoleCatalog.bestGamesFor(consoleId)
        val normalizedOwned = if (ownedGamesInConsole.isEmpty()) {
            emptyList()
        } else {
            ownedGamesInConsole.map { game ->
                val norm = normalizeTitle(game.displayTitle)
                Triple(game, norm, significantTokens(norm))
            }
        }
        val matchedOwnedIds = HashSet<String>()
        val catalogEntries = curated.map { entry ->
            val targetNorm = normalizeTitle(entry.title)
            val targetTokens = significantTokens(targetNorm)
            val match = normalizedOwned.firstOrNull { (_, ownedNorm, ownedTokens) ->
                when {
                    ownedNorm.isEmpty() || targetNorm.isEmpty() -> false
                    ownedNorm == targetNorm -> true
                    ownedNorm.contains(targetNorm) || (targetNorm.length >= 6 && targetNorm.contains(ownedNorm)) -> true
                    targetTokens.size >= 2 && ownedTokens.containsAll(targetTokens) -> true
                    else -> false
                }
            }?.first
            if (match != null) matchedOwnedIds.add(match.id)
            ConsoleBestGameShowcase(
                title = entry.title,
                releaseYear = entry.releaseYear,
                genre = entry.genre,
                boxArtUrl = match?.preferredBoxArt(prefer3dBoxArt)?.takeIf { it.isNotBlank() },
                ownedGame = match
            )
        }
        val extraOwnedTopRated = ownedGamesInConsole
            .asSequence()
            .filter { game ->
                !game.isHidden &&
                    game.id !in matchedOwnedIds &&
                    ((game.metacriticScore ?: 0) >= 82 || (game.rating ?: 0f) >= 4.0f)
            }
            .sortedWith(
                compareByDescending<GameItem> { it.metacriticScore ?: ((it.rating ?: 0f) * 20f).toInt() }
                    .thenByDescending { it.rating ?: 0f }
                    .thenBy { it.displayTitle.lowercase() }
            )
            .take(4)
            .map { game ->
                ConsoleBestGameShowcase(
                    title = game.displayTitle,
                    releaseYear = game.releaseYear ?: 0,
                    genre = game.genre?.takeIf { it.isNotBlank() } ?: "Library Pick",
                    boxArtUrl = game.preferredBoxArt(prefer3dBoxArt)?.takeIf { it.isNotBlank() },
                    ownedGame = game
                )
            }
            .toList()

        val seenNorms = HashSet<String>()
        return (extraOwnedTopRated + catalogEntries).filter { entry ->
            val key = normalizeTitle(entry.title).ifEmpty { entry.title.lowercase() }
            seenNorms.add(key)
        }
    }

    fun selectRotatingFour(
        pool: List<ConsoleBestGameShowcase>,
        previousTitles: Set<String> = emptySet(),
        seed: Int = 0
    ): List<ConsoleBestGameShowcase> {
        if (pool.isEmpty()) return emptyList()
        val seen = HashSet<String>()
        val deduped = pool.filter { entry ->
            val key = normalizeTitle(entry.title).ifEmpty { entry.title.lowercase() }
            seen.add(key)
        }
        if (deduped.size <= 4) return deduped
        val prevNorm = previousTitles.map { normalizeTitle(it).ifEmpty { it.lowercase() } }.toSet()
        val fresh = deduped.filter {
            val key = normalizeTitle(it.title).ifEmpty { it.title.lowercase() }
            key !in prevNorm
        }
        val reused = deduped.filter {
            val key = normalizeTitle(it.title).ifEmpty { it.title.lowercase() }
            key in prevNorm
        }
        val rng = kotlin.random.Random(seed)
        val shuffledFresh = fresh.shuffled(rng)
        if (shuffledFresh.size >= 4) {
            return shuffledFresh.take(4)
        }
        return (shuffledFresh + reused.shuffled(rng)).take(4)
    }

    private fun significantTokens(normalized: String): Set<String> =
        normalized.split(' ')
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toSet()
}

/**
 * Tracks the last 4 Essential Games shown for each console so revisiting a console
 * rotates in 4 fresh acclaimed picks without repeating the previous set back-to-back.
 */
object ConsoleEssentialRotationTracker {
    private val lastShownByConsoleId = ConcurrentHashMap<String, Set<String>>()
    private val visitCounterByConsoleId = ConcurrentHashMap<String, Int>()
    private val lastSelectedEntriesByVisit = ConcurrentHashMap<String, Pair<Int, List<ConsoleBestGameShowcase>>>()

    fun nextFourForConsole(
        consoleId: String?,
        pool: List<ConsoleBestGameShowcase>
    ): List<ConsoleBestGameShowcase> {
        if (pool.isEmpty()) return emptyList()
        val key = consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()
        if (key.isEmpty()) return pool.take(4)
        val prevTitles = lastShownByConsoleId[key].orEmpty()
        val visit = (visitCounterByConsoleId[key] ?: 0) + 1
        visitCounterByConsoleId[key] = visit
        val seed = key.hashCode() * 31 + visit * 997
        val picked = ConsoleBestGamesResolver.selectRotatingFour(
            pool = pool,
            previousTitles = prevTitles,
            seed = seed
        )
        lastShownByConsoleId[key] = picked.map { it.title }.toSet()
        lastSelectedEntriesByVisit[key] = visit to picked
        return picked
    }

    fun resetForTest() {
        lastShownByConsoleId.clear()
        visitCounterByConsoleId.clear()
        lastSelectedEntriesByVisit.clear()
    }
}

/**
 * Immutable showcase model shared between Single Screen Mode (Right 50% Vertically Centered Pane)
 * and Dual Screen Mode (Screen 2 Full-Screen Console Showcase) for both Library and RomM decks.
 */
data class ConsoleDetailsCardData(
    val id: String,
    val title: String,
    val manufacturer: String?,
    val releaseYear: Int?,
    val gameCount: Int,
    val isCloudCollection: Boolean,
    val synopsis: String,
    val consoleId: String?,
    val folderArtKey: String?,
    val logoUrl: String?,
    val accent: Color,
    val defaultEmulatorLabel: String? = null,
    val totalPlayTimeMinutes: Int = 0,
    val serverHostLabel: String? = null,
    val installedCount: Int? = null,
    val bestGames: List<ConsoleBestGameShowcase> = emptyList()
) {
    val gameCountLabel: String
        get() = when {
            isCloudCollection && gameCount == 1 -> "1 Cloud ROM"
            isCloudCollection -> "$gameCount Cloud ROMs"
            gameCount == 1 -> "1 Game"
            else -> "$gameCount Games"
        }

    /**
     * Clean dot-separated metadata text line displayed centered underneath the console logo.
     */
    val metadataLineText: String
        get() = listOfNotNull(
            manufacturer?.takeIf { it.isNotBlank() },
            releaseYear?.takeIf { it > 0 }?.toString(),
            gameCountLabel
        ).joinToString(DetailsLogoSizing.METADATA_SEPARATOR)

    /**
     * Secondary contextual console stats line displayed on Screen 2's full-screen showcase
     * (Library: total playtime; RomM Server: host + on-device count). Emulator name removed.
     */
    val statsLineText: String?
        get() {
            val parts = buildList {
                if (isCloudCollection) {
                    serverHostLabel?.takeIf { it.isNotBlank() }?.let(::add)
                    installedCount?.takeIf { it > 0 }?.let { count ->
                        add(if (count == 1) "1 On Device" else "$count On Device")
                    }
                } else {
                    if (totalPlayTimeMinutes > 0) {
                        val h = totalPlayTimeMinutes / 60
                        val m = totalPlayTimeMinutes % 60
                        val formatted = when {
                            h > 0 && m > 0 -> "${h}h ${m}m Played"
                            h > 0 -> "${h}h Played"
                            else -> "${m}m Played"
                        }
                        add(formatted)
                    }
                }
            }
            return parts.joinToString("  •  ").takeIf { it.isNotBlank() }
        }

    companion object {
        fun fromDeckItem(
            item: LibraryDeckItem,
            isCloudCollection: Boolean = false
        ): ConsoleDetailsCardData = when (item) {
            is LibraryDeckItem.ConsoleDeck -> {
                val console = item.console
                val style = ConsolePlatformPalette.forConsoleId(console.id)
                val resolvedBio = BuiltInConsoleCatalog.resolveRichSynopsis(console.id, console.bio)
                ConsoleDetailsCardData(
                    id = item.id,
                    title = console.name,
                    manufacturer = console.manufacturer.takeIf { it.isNotBlank() },
                    releaseYear = console.releaseYear.takeIf { it > 0 },
                    gameCount = console.gameCount.coerceAtLeast(0),
                    isCloudCollection = isCloudCollection,
                    synopsis = resolvedBio ?: if (isCloudCollection) {
                        "Cloud ROM shelf synced from your self-hosted RomM server. Download games directly to local storage with per-platform artwork and metadata. Launch installed favorites immediately through your preferred emulators."
                    } else {
                        "Dedicated gaming shelf ready to browse and launch from your local library. Pair scraped box art, clear logos, and release metadata with tailored emulator profiles. Jump straight into any classic with responsive controller navigation."
                    },
                    consoleId = console.id,
                    folderArtKey = null,
                    logoUrl = console.logoUrl,
                    accent = style.primaryAccent,
                    bestGames = ConsoleBestGamesResolver.resolveForConsole(console.id)
                )
            }
            is LibraryDeckItem.BuiltInFolder -> {
                val style = ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
                val synopsis = when (item.kind) {
                    BuiltInLibraryFolderKind.ALL -> if (isCloudCollection) {
                        "Every cloud ROM synced from your RomM server gathered onto one unified shelf. Filter, search, or scrub alphabetically across your entire multi-platform archive. Queue local downloads or launch installed titles in a single press."
                    } else {
                        "Every visible ROM across your entire collection gathered onto one unified shelf. Scrub alphabetically, filter by genre or play status, and preview uncropped box art at a glance. Built for effortless discovery across decades of gaming hardware."
                    }
                    BuiltInLibraryFolderKind.RECENT ->
                        "Your latest gaming sessions across every console, ordered automatically from newest to oldest. Jump straight back into an ongoing RPG, arcade run, or handheld campaign where you left off. Tracks total playtime and recent launch activity automatically."
                    BuiltInLibraryFolderKind.FAVOURITES ->
                        "A hand-picked showcase of every game you have starred across all consoles. Keep all-time classics, daily arcade staples, and comfort replays within instant reach. Curated by you for zero-friction launch sessions."
                }
                ConsoleDetailsCardData(
                    id = item.id,
                    title = if (isCloudCollection && item.kind == BuiltInLibraryFolderKind.ALL) {
                        "All Server Games"
                    } else {
                        item.kind.title
                    },
                    manufacturer = if (isCloudCollection) "RomM Server" else item.kind.subtitle.ifBlank { "Library Folder" },
                    releaseYear = null,
                    gameCount = item.gameCount.coerceAtLeast(0),
                    isCloudCollection = isCloudCollection,
                    synopsis = synopsis,
                    consoleId = null,
                    folderArtKey = item.kind.paletteKey,
                    logoUrl = null,
                    accent = style.primaryAccent
                )
            }
            is LibraryDeckItem.CustomCollectionFolder -> {
                val style = ConsolePlatformPalette.forConsoleId("folder_collection")
                ConsoleDetailsCardData(
                    id = item.id,
                    title = item.collection.name,
                    manufacturer = "Custom Collection",
                    releaseYear = null,
                    gameCount = item.gameCount.coerceAtLeast(0),
                    isCloudCollection = false,
                    synopsis = "Custom curated folder grouping your chosen ROMs and Android games onto one dedicated shelf. Mix classics across eras, genres, or franchises however you like. Ready to browse and launch in a single press.",
                    consoleId = null,
                    folderArtKey = "folder_collection",
                    logoUrl = null,
                    accent = style.primaryAccent
                )
            }
        }

        fun fromFocusedPreview(
            preview: FocusedItemPreview?,
            fallbackTitle: String,
            fallbackAccent: Color,
            isCloudCollection: Boolean = false
        ): ConsoleDetailsCardData {
            val consoleId = preview?.consoleId
            val accent = if (!consoleId.isNullOrBlank()) {
                ConsolePlatformPalette.forConsoleId(consoleId).primaryAccent
            } else {
                fallbackAccent
            }
            return ConsoleDetailsCardData(
                id = preview?.launchTargetId ?: consoleId ?: fallbackTitle,
                title = preview?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                manufacturer = preview?.manufacturer?.takeIf { it.isNotBlank() }
                    ?: if (isCloudCollection) "RomM Server" else null,
                releaseYear = preview?.releaseYear?.takeIf { it > 0 },
                gameCount = (preview?.gameCount ?: 0).coerceAtLeast(0),
                isCloudCollection = preview?.isCloudCollection ?: isCloudCollection,
                synopsis = BuiltInConsoleCatalog.resolveRichSynopsis(consoleId, preview?.description)
                    ?: if (isCloudCollection) {
                        "Browse server platforms and queue cloud ROMs directly to device storage."
                    } else {
                        "Select a console to browse box art, metadata, and launch games."
                    },
                consoleId = consoleId,
                folderArtKey = null,
                logoUrl = preview?.clearLogoUrl,
                accent = accent
            )
        }
    }
}

/**
 * Pure-Kotlin unified optical sizing & layout constants for the Console Details Pane
 * (Single-Screen right 41% showcase and Dual-Screen Screen 2 showcase).
 * Ensures all 55 console logos (after [AlphaTrimTransformation] removes inconsistent PNG canvas
 * padding), built-in folders (All Games / Favourites / Recent), and custom Collections share
 * one slightly larger, optically unified visual band with zero stretching, while keeping
 * `Manufacturer • Release Year • Games` strictly on one line.
 */
object DetailsLogoSizing {
    const val SINGLE_SCREEN_CAROUSEL_WEIGHT: Float = 0.50f
    const val SINGLE_SCREEN_DETAILS_WEIGHT: Float = 0.50f
    const val PORTRAIT_CAROUSEL_WEIGHT: Float = 0.60f
    const val PORTRAIT_DETAILS_WEIGHT: Float = 0.40f

    const val FULL_SCREEN_WIDTH_FRACTION: Float = 0.94f
    const val FULL_SCREEN_TOP_ANCHOR_PADDING_DP: Float = 10f

    const val METADATA_SEPARATOR: String = " • "
    const val MIN_SINGLE_LINE_META_FONT_SP: Float = 11.5f

    const val SINGLE_SCREEN_SLOT_HEIGHT_DP: Float = 62f
    const val SINGLE_SCREEN_COMPACT_SLOT_HEIGHT_DP: Float = 52f
    const val FULL_SCREEN_SLOT_HEIGHT_DP: Float = 102f
    const val FULL_SCREEN_COMPACT_SLOT_HEIGHT_DP: Float = 78f

    const val SINGLE_SCREEN_DETAILS_MAX_WIDTH_DP: Float = 420f
    const val FULL_SCREEN_DETAILS_MAX_WIDTH_DP: Float = 1180f

    const val SINGLE_SCREEN_META_FONT_SP: Float = 16f
    const val SINGLE_SCREEN_COMPACT_META_FONT_SP: Float = 14.5f
    const val FULL_SCREEN_META_FONT_SP: Float = 20.5f
    const val FULL_SCREEN_COMPACT_META_FONT_SP: Float = 18f

    const val SINGLE_SCREEN_SYNOPSIS_FONT_SP: Float = 12.5f
    const val SINGLE_SCREEN_COMPACT_SYNOPSIS_FONT_SP: Float = 11.5f
    const val FULL_SCREEN_SYNOPSIS_FONT_SP: Float = 15.5f
    const val FULL_SCREEN_COMPACT_SYNOPSIS_FONT_SP: Float = 14f

    const val SINGLE_SCREEN_COLLECTION_ICON_DP: Float = 30f
    const val SINGLE_SCREEN_COMPACT_COLLECTION_ICON_DP: Float = 25f
    const val FULL_SCREEN_COLLECTION_ICON_DP: Float = 46f
    const val FULL_SCREEN_COMPACT_COLLECTION_ICON_DP: Float = 36f

    const val SINGLE_SCREEN_COLLECTION_FONT_SP: Float = 26f
    const val SINGLE_SCREEN_COMPACT_COLLECTION_FONT_SP: Float = 21f
    const val FULL_SCREEN_COLLECTION_FONT_SP: Float = 38f
    const val FULL_SCREEN_COMPACT_COLLECTION_FONT_SP: Float = 30f

    /**
     * Computes a unified `(widthDp, heightDp)` optical logo box shared identically by
     * trimmed console brand wordmarks AND built-in folder wordmarks (`ALL GAMES`, `FAVOURITES`, `RECENT`).
     * Always preserves the source aspect ratio via `ContentScale.Fit` (zero stretching).
     */
    fun computeBoxDp(
        aspectRatio: Float,
        isFullScreenShowcase: Boolean,
        isCompactHeight: Boolean
    ): Pair<Float, Float> {
        val safeAr = aspectRatio.coerceIn(0.8f, 12f)
        val targetArea: Float
        val minH: Float
        val maxH: Float
        val maxW: Float
        when {
            isFullScreenShowcase && isCompactHeight -> {
                targetArea = 14400f
                minH = 48f
                maxH = 70f
                maxW = 386f
            }
            isFullScreenShowcase -> {
                targetArea = 21200f
                minH = 58f
                maxH = 90f
                maxW = 468f
            }
            isCompactHeight -> {
                targetArea = 5600f
                minH = 32f
                maxH = 46f
                maxW = 236f
            }
            else -> {
                targetArea = 7800f
                minH = 38f
                maxH = 54f
                maxW = 278f
            }
        }
        var h = sqrt(targetArea / safeAr).coerceIn(minH, maxH)
        var w = h * safeAr
        if (w > maxW) {
            w = maxW
            h = (w / safeAr).coerceAtLeast(minH * 0.72f)
        }
        return w to h
    }

    fun slotHeightDp(isFullScreenShowcase: Boolean, isCompactHeight: Boolean): Float = when {
        isFullScreenShowcase && isCompactHeight -> FULL_SCREEN_COMPACT_SLOT_HEIGHT_DP
        isFullScreenShowcase -> FULL_SCREEN_SLOT_HEIGHT_DP
        isCompactHeight -> SINGLE_SCREEN_COMPACT_SLOT_HEIGHT_DP
        else -> SINGLE_SCREEN_SLOT_HEIGHT_DP
    }
}

/**
 * Cached Coil [Transformation] that strips excess transparent outer margins from decoded console
 * and folder logo bitmaps before `ContentScale.Fit` sizing. Guarantees all 55 console logos have
 * uniform optical weight (no tiny over-padded logos or oversized tight-cropped logos) with zero
 * aspect-ratio distortion.
 */
object AlphaTrimTransformation : Transformation {
    private const val ALPHA_THRESHOLD = 10
    private const val SAFETY_MARGIN_PX = 1

    override val cacheKey: String = "console_logo_alpha_trim_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w <= 4 || h <= 4) return input

        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            input.config == Bitmap.Config.HARDWARE
        val needsSoftwareCopy = isHardware || input.config != Bitmap.Config.ARGB_8888
        val src = if (needsSoftwareCopy) {
            input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
        } else {
            input
        }

        return try {
            val rowBuf = IntArray(w)

            var minY = -1
            var minX = w
            var maxX = -1
            for (y in 0 until h) {
                src.getPixels(rowBuf, 0, w, 0, y, w, 1)
                var rowFirst = -1
                var rowLast = -1
                for (x in 0 until w) {
                    if ((rowBuf[x] ushr 24) > ALPHA_THRESHOLD) {
                        if (rowFirst < 0) rowFirst = x
                        rowLast = x
                    }
                }
                if (rowFirst >= 0) {
                    minY = y
                    minX = rowFirst
                    maxX = rowLast
                    break
                }
            }
            if (minY < 0) {
                return input
            }

            var maxY = minY
            for (y in (h - 1) downTo (minY + 1)) {
                src.getPixels(rowBuf, 0, w, 0, y, w, 1)
                var rowFirst = -1
                var rowLast = -1
                for (x in 0 until w) {
                    if ((rowBuf[x] ushr 24) > ALPHA_THRESHOLD) {
                        if (rowFirst < 0) rowFirst = x
                        rowLast = x
                    }
                }
                if (rowFirst >= 0) {
                    maxY = y
                    if (rowFirst < minX) minX = rowFirst
                    if (rowLast > maxX) maxX = rowLast
                    break
                }
            }

            for (y in (minY + 1) until maxY) {
                if (minX == 0 && maxX == w - 1) break
                src.getPixels(rowBuf, 0, w, 0, y, w, 1)
                for (x in 0 until minX) {
                    if ((rowBuf[x] ushr 24) > ALPHA_THRESHOLD) {
                        minX = x
                        break
                    }
                }
                for (x in (w - 1) downTo (maxX + 1)) {
                    if ((rowBuf[x] ushr 24) > ALPHA_THRESHOLD) {
                        maxX = x
                        break
                    }
                }
            }

            if (maxX < minX || maxY < minY) {
                return input
            }

            val left = (minX - SAFETY_MARGIN_PX).coerceAtLeast(0)
            val top = (minY - SAFETY_MARGIN_PX).coerceAtLeast(0)
            val right = (maxX + SAFETY_MARGIN_PX).coerceAtMost(w - 1)
            val bottom = (maxY + SAFETY_MARGIN_PX).coerceAtMost(h - 1)

            val cropW = right - left + 1
            val cropH = bottom - top + 1

            // Skip cropping if the logo already fills its canvas cleanly (<= 2px outer trim).
            if (cropW <= 2 || cropH <= 2 || (cropW >= w - 2 && cropH >= h - 2)) {
                return input
            }

            Bitmap.createBitmap(src, left, top, cropW, cropH)
        } finally {
            if (needsSoftwareCopy && src !== input) {
                src.recycle()
            }
        }
    }
}

/**
 * Shared sub-pixel micro-hairline logo contrast outline math and renderer used by both
 * Console/Folder logos ([AlphaTrimAndOutlineTransformation]) and Game Clear Logos
 * ([GameLogoSmartTrimAndOutlineTransformation]).
 *
 * Uses a strictly `< 1.0px` dilation radius with an 8-tap mask stamped once and tinted in a
 * single `SRC_IN` pass so multi-tap `SRC_OVER` never compounds opacity into a sticker border
 * and pixels `>= 2px` outside any opaque glyph edge always remain strictly transparent (`0`).
 */
internal object LogoMicroOutlineMath {
    const val HEIGHT_FRACTION: Float = 0.0042f
    const val MIN_RADIUS_PX: Float = 0.48f
    const val MAX_RADIUS_PX: Float = 0.82f
    const val PAD_PX: Int = 2
    const val SAMPLE_COUNT: Int = 8
    const val DARK_SURFACE_WHITE_OUTLINE_ARGB: Int = 0x96FFFFFF.toInt()
    const val LIGHT_SURFACE_BLACK_OUTLINE_ARGB: Int = 0xA40B0F19.toInt()

    fun computeRadiusPx(bitmapHeightPx: Int): Float =
        (bitmapHeightPx.coerceAtLeast(1) * HEIGHT_FRACTION).coerceIn(MIN_RADIUS_PX, MAX_RADIUS_PX)

    fun renderMicroOutlinedBitmap(
        src: Bitmap,
        outlineColorArgb: Int,
        foregroundPaint: AndroidPaint
    ): Bitmap {
        val w = src.width
        val h = src.height
        val radiusPx = computeRadiusPx(h)
        val pad = PAD_PX
        val outW = w + pad * 2
        val outH = h + pad * 2
        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(output)

        // Stamp full-alpha dilated silhouette mask first, then tint once via SRC_IN
        // so overlapping taps never compound alpha above the outline color's alpha cap.
        val maskPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
        val stepRad = (2.0 * PI) / SAMPLE_COUNT
        for (i in 0 until SAMPLE_COUNT) {
            val angle = i * stepRad
            val dx = (cos(angle) * radiusPx).toFloat()
            val dy = (sin(angle) * radiusPx).toFloat()
            canvas.drawBitmap(src, pad + dx, pad + dy, maskPaint)
        }
        canvas.drawColor(outlineColorArgb, PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), foregroundPaint)
        return output
    }
}

/**
 * Cached Coil [Transformation] that alpha-trims console/folder logos and renders a super-thin,
 * anti-aliased sub-pixel micro-hairline contour ([outlineColorArgb]) around the artwork.
 * Composes any foreground tint ([foregroundTintArgb]) or dark-ink lift AFTER the outline so white
 * logos on Light keep a pure white fill with a hairline black edge, and black logos on OLED/Dark
 * keep a true matte-black fill with a hairline white edge.
 */
internal class AlphaTrimAndOutlineTransformation(
    private val outlineColorArgb: Int = LogoMicroOutlineMath.LIGHT_SURFACE_BLACK_OUTLINE_ARGB,
    private val foregroundTintArgb: Int? = null,
    private val applyDarkInkLift: Boolean = false
) : Transformation {
    override val cacheKey: String =
        "console_logo_alpha_trim_outline_v4_out=${Integer.toHexString(outlineColorArgb)}_tint=${foregroundTintArgb ?: "none"}_lift=$applyDarkInkLift"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val trimmed = AlphaTrimTransformation.transform(input, size)
        val w = trimmed.width
        val h = trimmed.height
        if (w <= 4 || h <= 4) return trimmed

        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            trimmed.config == Bitmap.Config.HARDWARE
        val needsSoftwareCopy = isHardware || trimmed.config != Bitmap.Config.ARGB_8888
        val src = if (needsSoftwareCopy) {
            trimmed.copy(Bitmap.Config.ARGB_8888, false) ?: return trimmed
        } else {
            trimmed
        }

        return try {
            val fgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG).apply {
                when {
                    foregroundTintArgb != null -> {
                        colorFilter = PorterDuffColorFilter(foregroundTintArgb, PorterDuff.Mode.SRC_IN)
                    }
                    applyDarkInkLift -> {
                        colorFilter = ColorMatrixColorFilter(ConsoleBundledArtwork.DARK_INK_PIXEL_LIFT_MATRIX.values)
                    }
                }
            }
            LogoMicroOutlineMath.renderMicroOutlinedBitmap(src, outlineColorArgb, fgPaint)
        } finally {
            if (needsSoftwareCopy && src !== trimmed) {
                src.recycle()
            }
            if (trimmed !== input) {
                trimmed.recycle()
            }
        }
    }
}

/**
 * Pure-Kotlin policy keeping ultra-thin logo contrast outlines baked once on Coil worker threads
 * (`AlphaTrimAndOutlineTransformation`) so zero per-frame GPU `RenderEffect` FBOs are allocated and
 * hardware/software captures stay 100% pixel-identical.
 */
object ConsoleLogoGpuOffloadPolicy {
    fun shouldUseGpuOutline(sdkInt: Int): Boolean = false
}

@Immutable
internal data class LogoGpuEffectSpec(
    val outlineColorArgb: Int,
    val foregroundTintArgb: Int? = null,
    val applyDarkInkLift: Boolean = false
)

private const val LOGO_OUTLINE_AGSL = """
    uniform shader uContent;
    uniform float uRadiusPx;
    uniform float4 uOutlineColor;
    uniform float uUseTint;
    uniform float3 uTintColor;
    uniform float uApplyLift;

    half4 main(float2 fragCoord) {
        half4 fg = uContent.eval(fragCoord);

        // 8-tap radial alpha dilation for thin anti-aliased contrast edge
        float r = max(uRadiusPx, 0.50);
        float d = r * 0.70710678;
        float outlineA = 0.0;
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(r, 0.0)).a));
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(-r, 0.0)).a));
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(0.0, r)).a));
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(0.0, -r)).a));
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(d, d)).a));
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(-d, d)).a));
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(d, -d)).a));
        outlineA = max(outlineA, float(uContent.eval(fragCoord + float2(-d, -d)).a));
        float ea = clamp(outlineA * uOutlineColor.a, 0.0, 1.0);

        float fa = float(fg.a);
        float3 fgRgb = float3(fg.rgb);
        if (fa > 0.004) {
            if (uUseTint > 0.5) {
                fgRgb = uTintColor * fa;
            } else if (uApplyLift > 0.5) {
                float3 unprem = fgRgb / fa;
                float luma = dot(unprem, float3(0.213, 0.715, 0.072));
                float3 sat = mix(float3(luma), unprem, 1.22);
                float3 lifted = clamp(sat * 1.14 + float3(46.0 / 255.0), 0.0, 1.0);
                fgRgb = lifted * fa;
            }
        }

        float3 outRgb = fgRgb + (uOutlineColor.rgb * ea) * (1.0 - fa);
        float outA = fa + ea * (1.0 - fa);
        return half4(half3(clamp(outRgb, 0.0, 1.0)), half(clamp(outA, 0.0, 1.0)));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class LogoOutlineGpuEffectCache {
    private val shader = runCatching { RuntimeShader(LOGO_OUTLINE_AGSL) }.getOrNull()
    private var lastSpec: LogoGpuEffectSpec? = null
    private var lastRadiusQ: Int = -1
    private var cachedEffect: RenderEffect? = null

    fun resolve(spec: LogoGpuEffectSpec?, radiusPx: Float): RenderEffect? {
        if (spec == null) return null
        val activeShader = shader ?: return null
        val radiusQ = (radiusPx.coerceIn(0.48f, 2f) * 2f).roundToInt()
        val existing = cachedEffect
        if (existing != null && spec == lastSpec && radiusQ == lastRadiusQ) {
            return existing
        }
        val oa = ((spec.outlineColorArgb ushr 24) and 0xFF).coerceIn(96, 255) / 255f
        val or = ((spec.outlineColorArgb ushr 16) and 0xFF) / 255f
        val og = ((spec.outlineColorArgb ushr 8) and 0xFF) / 255f
        val ob = (spec.outlineColorArgb and 0xFF) / 255f
        val useTint = spec.foregroundTintArgb != null
        val tintArgb = spec.foregroundTintArgb ?: 0
        val tr = ((tintArgb ushr 16) and 0xFF) / 255f
        val tg = ((tintArgb ushr 8) and 0xFF) / 255f
        val tb = (tintArgb and 0xFF) / 255f
        val built = runCatching {
            activeShader.setFloatUniform("uRadiusPx", radiusQ / 2f)
            activeShader.setFloatUniform("uOutlineColor", or, og, ob, oa)
            activeShader.setFloatUniform("uUseTint", if (useTint) 1f else 0f)
            activeShader.setFloatUniform("uTintColor", tr, tg, tb)
            activeShader.setFloatUniform("uApplyLift", if (spec.applyDarkInkLift) 1f else 0f)
            AndroidRenderEffect.createRuntimeShaderEffect(activeShader, "uContent").asComposeRenderEffect()
        }.getOrNull() ?: return null
        lastSpec = spec
        lastRadiusQ = radiusQ
        cachedEffect = built
        return built
    }
}

internal fun resolveConsoleLogoGpuEffectSpec(
    variant: ConsoleLogoVariant,
    isFolderWordmark: Boolean,
    hasCustomLogo: Boolean,
    accent: Color,
    consoleId: String?,
    onLightSurface: Boolean = false,
    themePack: com.kvn92.arcds.data.model.ConsoleThemePack =
        if (onLightSurface) com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT
        else com.kvn92.arcds.data.model.ConsoleThemePack.DARK
): LogoGpuEffectSpec? {
    if (!ConsoleLogoGpuOffloadPolicy.shouldUseGpuOutline(Build.VERSION.SDK_INT)) return null
    val spec = ConsoleBundledArtwork.resolveLogoRenderSpec(
        variant = variant,
        themePack = themePack,
        consoleId = consoleId,
        isFolderWordmark = isFolderWordmark,
        hasCustomLogo = hasCustomLogo,
        accent = accent,
        onLightSurface = onLightSurface
    )
    return when (spec.outline) {
        ConsoleBundledArtwork.LogoContrastOutline.NONE -> null
        ConsoleBundledArtwork.LogoContrastOutline.THIN_BLACK -> LogoGpuEffectSpec(
            outlineColorArgb = LogoMicroOutlineMath.LIGHT_SURFACE_BLACK_OUTLINE_ARGB,
            foregroundTintArgb = spec.foregroundTintArgb,
            applyDarkInkLift = spec.applyDarkInkLift
        )
        ConsoleBundledArtwork.LogoContrastOutline.THIN_WHITE -> LogoGpuEffectSpec(
            outlineColorArgb = LogoMicroOutlineMath.DARK_SURFACE_WHITE_OUTLINE_ARGB,
            foregroundTintArgb = spec.foregroundTintArgb,
            applyDarkInkLift = spec.applyDarkInkLift
        )
    }
}

internal fun resolveConsoleLogoTransformation(
    variant: ConsoleLogoVariant,
    isFolderWordmark: Boolean,
    hasCustomLogo: Boolean,
    accent: Color,
    consoleId: String?,
    onLightSurface: Boolean = false,
    themePack: com.kvn92.arcds.data.model.ConsoleThemePack =
        if (onLightSurface) com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT
        else com.kvn92.arcds.data.model.ConsoleThemePack.DARK
): Pair<Transformation, ColorFilter?> {
    val spec = ConsoleBundledArtwork.resolveLogoRenderSpec(
        variant = variant,
        themePack = themePack,
        consoleId = consoleId,
        isFolderWordmark = isFolderWordmark,
        hasCustomLogo = hasCustomLogo,
        accent = accent,
        onLightSurface = onLightSurface
    )
    if (ConsoleLogoGpuOffloadPolicy.shouldUseGpuOutline(Build.VERSION.SDK_INT) &&
        spec.outline != ConsoleBundledArtwork.LogoContrastOutline.NONE
    ) {
        return AlphaTrimTransformation to spec.colorFilter
    }
    return when (spec.outline) {
        ConsoleBundledArtwork.LogoContrastOutline.NONE -> AlphaTrimTransformation to spec.colorFilter
        ConsoleBundledArtwork.LogoContrastOutline.THIN_BLACK -> AlphaTrimAndOutlineTransformation(
            outlineColorArgb = LogoMicroOutlineMath.LIGHT_SURFACE_BLACK_OUTLINE_ARGB,
            foregroundTintArgb = spec.foregroundTintArgb,
            applyDarkInkLift = spec.applyDarkInkLift
        ) to null
        ConsoleBundledArtwork.LogoContrastOutline.THIN_WHITE -> AlphaTrimAndOutlineTransformation(
            outlineColorArgb = LogoMicroOutlineMath.DARK_SURFACE_WHITE_OUTLINE_ARGB,
            foregroundTintArgb = spec.foregroundTintArgb,
            applyDarkInkLift = spec.applyDarkInkLift
        ) to null
    }
}

/**
 * Axis along which [ConsoleDetailsCard] glides when switching consoles so Screen 2 mirrors
 * Screen 1's Left/Right horizontal carousel and Single Screen mirrors its Up/Down vertical carousel.
 */
enum class ConsoleDetailsTransitionAxis {
    HORIZONTAL,
    VERTICAL
}

/**
 * Pure-Kotlin transition cadence, circular direction, and neighbor pre-warm helpers for
 * [ConsoleDetailsCard]. Kept free of Android/Compose imports for fast JVM unit tests.
 */
object ConsoleDetailsTransitionLogic {
    const val RAPID_STEP_THRESHOLD_MS: Long = 135L
    const val SETTLE_DEBOUNCE_MS: Long = 105L
    const val ENTER_DURATION_MS: Int = 220
    const val EXIT_DURATION_MS: Int = 120
    const val GLIDE_TRAVEL_FRACTION: Float = 0.055f
    const val EXIT_TRAVEL_FRACTION: Float = 0.042f

    /**
     * Computes wrap-aware circular travel direction between [previousIndex] and [currentIndex]:
     * - `+1` when stepping forward (right on horizontal carousel / down on vertical carousel)
     * - `-1` when stepping backward (left on horizontal carousel / up on vertical carousel)
     * - `0` when unchanged or invalid
     */
    fun shortestArcDirection(previousIndex: Int, currentIndex: Int, totalCount: Int): Int {
        if (totalCount <= 1 || previousIndex < 0 || currentIndex < 0) return 0
        val prev = ((previousIndex % totalCount) + totalCount) % totalCount
        val curr = ((currentIndex % totalCount) + totalCount) % totalCount
        if (prev == curr) return 0
        val raw = curr - prev
        val half = totalCount / 2f
        val shortest = when {
            raw > half -> raw - totalCount
            raw < -half -> raw + totalCount
            else -> raw
        }
        return if (shortest >= 0) 1 else -1
    }

    /**
     * Returns `true` when steps arrive rapidly (held D-pad / fast flick), activating a short
     * settle debounce so skipped consoles never pile up overlapping transitions. Isolated single
     * taps (`elapsedSinceLastChangeMs >= RAPID_STEP_THRESHOLD_MS`) respond immediately.
     */
    fun shouldDebounceTransition(elapsedSinceLastChangeMs: Long): Boolean =
        elapsedSinceLastChangeMs in 0L until RAPID_STEP_THRESHOLD_MS

    /**
     * Returns wrapped neighbor indices within `[-radius..+radius]` (excluding [centerIndex])
     * for background Coil logo pre-warming.
     */
    fun neighborIndices(centerIndex: Int, totalCount: Int, radius: Int = 2): List<Int> {
        if (totalCount <= 1 || radius <= 0) return emptyList()
        val center = ((centerIndex % totalCount) + totalCount) % totalCount
        val seen = LinkedHashSet<Int>(radius * 2)
        for (dist in 1..radius) {
            val next = (center + dist) % totalCount
            if (next != center) seen.add(next)
            val prev = ((center - dist) % totalCount + totalCount) % totalCount
            if (prev != center) seen.add(prev)
        }
        return seen.toList()
    }
}

/**
 * Lightweight in-memory aspect-ratio cache for console & folder wordmark logos so revisiting
 * (or pre-warming) a console sizes its logo accurately on frame 0 with zero mid-glide resize pop.
 */
object ConsoleLogoAspectCache {
    private const val MAX_ENTRIES = 160
    private val cache = ConcurrentHashMap<String, Float>()

    fun keyFor(customLogoUrl: String?, bundledLogoRes: Int?): String? = when {
        !customLogoUrl.isNullOrBlank() -> "url:$customLogoUrl"
        bundledLogoRes != null -> "res:$bundledLogoRes"
        else -> null
    }

    fun get(key: String?): Float? = key?.let { cache[it] }

    fun put(key: String?, aspectRatio: Float) {
        if (key.isNullOrBlank() || !aspectRatio.isFinite() || aspectRatio <= 0.1f || aspectRatio >= 20f) return
        if (cache.size >= MAX_ENTRIES && !cache.containsKey(key)) {
            cache.clear()
        }
        cache[key] = aspectRatio
    }

    fun clear() {
        cache.clear()
    }
}

/**
 * Silently pre-warms Coil's memory cache and [ConsoleLogoAspectCache] for the `±2` neighboring
 * deck items around [centerIndex] so the next console glides in at exact size with zero decode hitch.
 */
@Composable
fun PrewarmConsoleDetailsLogos(
    deckItems: List<LibraryDeckItem>,
    centerIndex: Int,
    isCloudCollection: Boolean
) {
    val context = LocalContext.current
    val logoVariant = LocalConsoleLogoVariant.current
    val themePack = com.kvn92.arcds.ui.theme.LocalConsoleTheme.current.themePack
    LaunchedEffect(deckItems, centerIndex, logoVariant, themePack, isCloudCollection) {
        com.kvn92.arcds.core.artwork.ArtworkPrefetchCoordinator.prewarmConsoleLogos(
            context = context,
            deckItems = deckItems,
            centerIndex = centerIndex,
            logoVariant = logoVariant,
            isCloudCollection = isCloudCollection,
            themePack = themePack
        )
    }
}

enum class ConsoleBestGamesLayoutMode {
    FOUR_ACROSS,
    GRID_2X2,
    STACKED
}

/**
 * Pure-Kotlin vertical layout budget solver ensuring [ConsoleDetailsCard] always fits cleanly
 * on a single screen (both Dual-Screen Screen 2 and Single-Screen 50/50 split) with zero scrolling
 * and zero bottom cutoff across heights `320dp..720dp`.
 */
@Immutable
data class ConsoleDetailsLayoutBudget(
    val topPaddingDp: Float,
    val bottomPaddingDp: Float,
    val itemSpacingDp: Float,
    val logoSlotHeightDp: Float,
    val logoScaleFactor: Float,
    val metaFontSp: Float,
    val statsFontSp: Float,
    val synopsisFontSp: Float,
    val synopsisLineHeightSp: Float,
    val synopsisMaxLines: Int,
    val bestGamesHeaderHeightDp: Float,
    val bestGameCardHeightDp: Float,
    val bestGamesUseSingleRow: Boolean,
    val bestGamesGapDp: Float,
    val totalUsedHeightDp: Float,
    val bestGamesLayoutMode: ConsoleBestGamesLayoutMode = ConsoleBestGamesLayoutMode.FOUR_ACROSS,
    val hideLogoHeader: Boolean = false
)

object ConsoleDetailsViewportBudget {
    fun solve(
        availWidthDp: Float,
        availHeightDp: Float,
        isFullScreenShowcase: Boolean,
        hasStatsLine: Boolean,
        bestGamesCount: Int,
        hideLogoHeader: Boolean = false
    ): ConsoleDetailsLayoutBudget {
        val safeW = availWidthDp.coerceAtLeast(180f)
        val safeH = availHeightDp.coerceAtLeast(180f)
        val isCompactHeight = safeH < 340f
        val clampedBestCount = bestGamesCount.coerceIn(0, 4)
        val bestGamesLayoutMode = when {
            safeW >= 560f -> ConsoleBestGamesLayoutMode.FOUR_ACROSS
            safeW >= 340f -> ConsoleBestGamesLayoutMode.GRID_2X2
            else -> ConsoleBestGamesLayoutMode.STACKED
        }
        val bestGamesUseSingleRow = bestGamesLayoutMode == ConsoleBestGamesLayoutMode.FOUR_ACROSS

        val topPad = if (isFullScreenShowcase) {
            (safeH * 0.022f).coerceIn(6f, 12f)
        } else {
            (safeH * 0.025f).coerceIn(5f, 12f)
        }
        val bottomPad = if (isFullScreenShowcase) {
            (safeH * 0.020f).coerceIn(6f, 12f)
        } else {
            (safeH * 0.022f).coerceIn(5f, 12f)
        }
        val usableH = (safeH - topPad - bottomPad).coerceAtLeast(120f)
        var itemSpacing = when {
            safeH < 340f -> 4f
            safeH < 420f -> 6f
            isFullScreenShowcase -> if (hideLogoHeader) 10f else 9f
            else -> 6f
        }
        val showStats = isFullScreenShowcase && hasStatsLine
        val numItems = (if (hideLogoHeader) 3 else 4) + (if (showStats) 1 else 0) + (if (clampedBestCount > 0) 1 else 0)

        val metaFontSp = when {
            isFullScreenShowcase && safeH >= 420f -> 19.5f
            isFullScreenShowcase -> 16.5f
            safeH < 360f -> 13f
            else -> 15f
        }
        val metaLabelSp = if (isFullScreenShowcase) 10.5f else 9.5f
        val metaH = metaLabelSp + metaFontSp + (if (isFullScreenShowcase) 16f else 13f)
        val statsFontSp = if (showStats) (if (safeH >= 420f) 14f else 12.5f) else 0f
        val statsH = if (showStats) statsFontSp + 6f else 0f
        val dividerH = 1f

        val bestGamesHeaderH = if (clampedBestCount > 0) (if (safeH < 360f) 14f else 16f) else 0f
        val bestGamesGap = if (clampedBestCount > 0) (if (safeH < 360f) 6f else 10f) else 0f
        val rowsCount = when {
            clampedBestCount == 0 -> 0
            bestGamesLayoutMode == ConsoleBestGamesLayoutMode.FOUR_ACROSS -> 1
            bestGamesLayoutMode == ConsoleBestGamesLayoutMode.GRID_2X2 -> (clampedBestCount + 1) / 2
            else -> clampedBestCount
        }
        var bestGameCardH = when {
            clampedBestCount == 0 -> 0f
            bestGamesLayoutMode == ConsoleBestGamesLayoutMode.FOUR_ACROSS ->
                if (hideLogoHeader) (safeH * 0.39f).coerceIn(104f, 192f) else (safeH * 0.27f).coerceIn(76f, 132f)
            bestGamesLayoutMode == ConsoleBestGamesLayoutMode.GRID_2X2 ->
                if (hideLogoHeader) (safeH * 0.205f).coerceIn(64f, 104f) else (safeH * 0.135f).coerceIn(44f, 68f)
            else -> (safeH * 0.082f).coerceIn(30f, 42f)
        }

        fun bestBlockHeight(cardH: Float): Float =
            if (clampedBestCount == 0) 0f
            else bestGamesHeaderH + bestGamesGap + rowsCount * cardH + (rowsCount - 1) * bestGamesGap

        val synopsisFontSp = when {
            isFullScreenShowcase && hideLogoHeader && safeH >= 440f -> 16f
            isFullScreenShowcase && safeH >= 440f -> 15f
            isFullScreenShowcase && safeH >= 360f -> 13.8f
            safeH < 360f -> 10.5f
            else -> 11.5f
        }
        val synopsisLineH = synopsisFontSp * 1.32f
        val minSynH = synopsisLineH * 2f

        val baseLogoSlotH = when {
            hideLogoHeader -> 0f
            isFullScreenShowcase -> (safeH * 0.20f).coerceIn(50f, 102f)
            else -> (safeH * 0.16f).coerceIn(40f, 74f)
        }
        val minHeaderH = if (hideLogoHeader) 0f else baseLogoSlotH.coerceAtMost(32f)
        val targetHeaderH = if (hideLogoHeader) 0f else baseLogoSlotH.coerceAtMost(34f)

        var gapsH = (numItems - 1) * itemSpacing
        var bestBlockH = bestBlockHeight(bestGameCardH)
        var remainForHeaderAndSyn = usableH - gapsH - metaH - statsH - dividerH - bestBlockH
        if (remainForHeaderAndSyn < minHeaderH + minSynH) {
            itemSpacing = itemSpacing.coerceAtMost(3f)
            gapsH = (numItems - 1) * itemSpacing
            if (clampedBestCount > 0 && rowsCount > 0) {
                val minCardH = when (bestGamesLayoutMode) {
                    ConsoleBestGamesLayoutMode.FOUR_ACROSS -> 58f
                    ConsoleBestGamesLayoutMode.GRID_2X2 -> 32f
                    ConsoleBestGamesLayoutMode.STACKED -> 24f
                }
                val deficit = (targetHeaderH + minSynH) -
                    (usableH - gapsH - metaH - statsH - dividerH - bestBlockH)
                if (deficit > 0f) {
                    bestGameCardH = (bestGameCardH - deficit / rowsCount).coerceAtLeast(minCardH)
                    bestBlockH = bestBlockHeight(bestGameCardH)
                }
            }
            remainForHeaderAndSyn = usableH - gapsH - metaH - statsH - dividerH - bestBlockH
        }

        val logoSlotH = if (hideLogoHeader) {
            0f
        } else {
            baseLogoSlotH
                .coerceAtMost((remainForHeaderAndSyn - minSynH).coerceAtLeast(24f))
                .coerceAtMost((usableH - gapsH - metaH - statsH - dividerH - bestBlockH).coerceAtLeast(22f))
        }
        val synAvailH = (usableH - gapsH - metaH - statsH - dividerH - bestBlockH - logoSlotH).coerceAtLeast(0f)
        val maxLinesCap = if (hideLogoHeader && isFullScreenShowcase) 8 else 6
        val synMaxLines = (synAvailH / synopsisLineH).toInt()
            .coerceIn(if (synAvailH >= synopsisLineH) 1 else 0, maxLinesCap)
        val actualSynH = synMaxLines * synopsisLineH
        val totalUsed = topPad + bottomPad + gapsH + logoSlotH + metaH + statsH + dividerH + actualSynH + bestBlockH
        val defaultSlotH = DetailsLogoSizing.slotHeightDp(isFullScreenShowcase, isCompactHeight).coerceAtLeast(1f)
        val logoScale = if (hideLogoHeader) 1f else (logoSlotH / defaultSlotH).coerceIn(0.48f, 1.05f)

        return ConsoleDetailsLayoutBudget(
            topPaddingDp = topPad,
            bottomPaddingDp = bottomPad,
            itemSpacingDp = itemSpacing,
            logoSlotHeightDp = logoSlotH,
            logoScaleFactor = logoScale,
            metaFontSp = metaFontSp,
            statsFontSp = statsFontSp,
            synopsisFontSp = synopsisFontSp,
            synopsisLineHeightSp = synopsisLineH,
            synopsisMaxLines = synMaxLines,
            bestGamesHeaderHeightDp = bestGamesHeaderH,
            bestGameCardHeightDp = bestGameCardH,
            bestGamesUseSingleRow = bestGamesUseSingleRow,
            bestGamesGapDp = bestGamesGap,
            totalUsedHeightDp = totalUsed,
            bestGamesLayoutMode = bestGamesLayoutMode,
            hideLogoHeader = hideLogoHeader
        )
    }
}

private data class SettledConsoleDetailsFrame(
    val data: ConsoleDetailsCardData,
    val direction: Int
)

/**
 * Frameless OLED Console Details showcase (zero outer box or border):
 * - Unified compact optical logo scale across all 55 consoles (or bold title when [hideLogoHeader]
 *   is true on Dual-Screen Screen 2 because Screen 1 already crowns the carousel with the console logo).
 * - Rotates 4 fresh acclaimed Essential Games on every console visit.
 */
@Composable
fun ConsoleDetailsCard(
    data: ConsoleDetailsCardData,
    reduceMotion: Boolean,
    isFullScreenShowcase: Boolean = false,
    hideLogoHeader: Boolean = false,
    transitionAxis: ConsoleDetailsTransitionAxis = ConsoleDetailsTransitionAxis.VERTICAL,
    transitionDirection: Int = 1,
    debounceRapidChanges: Boolean = true,
    onSettledDataChange: ((ConsoleDetailsCardData) -> Unit)? = null,
    onBestGameClick: ((GameItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val logoVariant = LocalConsoleLogoVariant.current

    // Smart adaptive debounce: single deliberate taps glide immediately; rapid flicks / held D-pad
    // settle briefly (~105ms) and execute one crisp directional glide into the final console.
    var settledFrame by remember {
        mutableStateOf(
            SettledConsoleDetailsFrame(
                data = data,
                direction = if (transitionDirection < 0) -1 else 1
            )
        )
    }
    var lastRequestedId by remember { mutableStateOf(data.id) }
    var lastChangeUptimeMs by remember { mutableLongStateOf(0L) }
    var pendingDebounce by remember { mutableStateOf(false) }

    LaunchedEffect(data, transitionDirection, reduceMotion, debounceRapidChanges) {
        if (data.id == settledFrame.data.id) {
            settledFrame = settledFrame.copy(data = data)
            lastRequestedId = data.id
            pendingDebounce = false
            onSettledDataChange?.invoke(data)
            return@LaunchedEffect
        }

        val now = SystemClock.uptimeMillis()
        if (data.id != lastRequestedId) {
            val elapsed = if (lastChangeUptimeMs > 0L) now - lastChangeUptimeMs else Long.MAX_VALUE
            pendingDebounce = !reduceMotion &&
                debounceRapidChanges &&
                ConsoleDetailsTransitionLogic.shouldDebounceTransition(elapsed)
            lastRequestedId = data.id
            lastChangeUptimeMs = now
        }

        val dir = if (transitionDirection < 0) -1 else 1
        if (pendingDebounce && !reduceMotion && debounceRapidChanges) {
            delay(ConsoleDetailsTransitionLogic.SETTLE_DEBOUNCE_MS)
        }
        pendingDebounce = false
        settledFrame = SettledConsoleDetailsFrame(data = data, direction = dir)
        onSettledDataChange?.invoke(data)
    }

    BoxWithConstraints(
        modifier = modifier.testTag("console_details_card")
    ) {
        val isCompactHeight = maxHeight < 340.dp
        val horizontalPadding = when {
            isFullScreenShowcase && isCompactHeight -> 16.dp
            isFullScreenShowcase -> 24.dp
            isCompactHeight -> 8.dp
            else -> 12.dp
        }
        val glideEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

        AnimatedContent(
            targetState = settledFrame,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (targetState.direction < 0) -1 else 1
                    val enterSpec = tween<Float>(
                        durationMillis = ConsoleDetailsTransitionLogic.ENTER_DURATION_MS,
                        easing = glideEasing
                    )
                    val enterSlideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                        durationMillis = ConsoleDetailsTransitionLogic.ENTER_DURATION_MS,
                        easing = glideEasing
                    )
                    val exitSpec = tween<Float>(
                        durationMillis = ConsoleDetailsTransitionLogic.EXIT_DURATION_MS,
                        easing = glideEasing
                    )
                    val exitSlideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                        durationMillis = ConsoleDetailsTransitionLogic.EXIT_DURATION_MS,
                        easing = glideEasing
                    )
                    val enter = if (transitionAxis == ConsoleDetailsTransitionAxis.HORIZONTAL) {
                        fadeIn(enterSpec) + slideInHorizontally(enterSlideSpec) { fullWidth ->
                            (dir * fullWidth * ConsoleDetailsTransitionLogic.GLIDE_TRAVEL_FRACTION).toInt()
                        }
                    } else {
                        fadeIn(enterSpec) + slideInVertically(enterSlideSpec) { fullHeight ->
                            (dir * fullHeight * ConsoleDetailsTransitionLogic.GLIDE_TRAVEL_FRACTION).toInt()
                        }
                    }
                    val exit = if (transitionAxis == ConsoleDetailsTransitionAxis.HORIZONTAL) {
                        fadeOut(exitSpec) + slideOutHorizontally(exitSlideSpec) { fullWidth ->
                            (-dir * fullWidth * ConsoleDetailsTransitionLogic.EXIT_TRAVEL_FRACTION).toInt()
                        }
                    } else {
                        fadeOut(exitSpec) + slideOutVertically(exitSlideSpec) { fullHeight ->
                            (-dir * fullHeight * ConsoleDetailsTransitionLogic.EXIT_TRAVEL_FRACTION).toInt()
                        }
                    }
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                }
            },
            contentKey = { it.data.id },
            label = "consoleDetailsFramelessTransition",
            modifier = Modifier.fillMaxSize()
        ) { frame ->
            val active = frame.data
            // Rotate 4 fresh acclaimed classics on each distinct console visit.
            val rotatingFourBestGames = remember(active.id, active.bestGames) {
                if (active.consoleId != null && active.bestGames.isNotEmpty()) {
                    ConsoleEssentialRotationTracker.nextFourForConsole(active.consoleId, active.bestGames)
                } else {
                    emptyList()
                }
            }
            val effectiveBestCount = if (active.consoleId != null) rotatingFourBestGames.size.coerceAtMost(4) else 0
            val budget = remember(
                maxWidth,
                maxHeight,
                isFullScreenShowcase,
                hideLogoHeader,
                active.statsLineText,
                effectiveBestCount,
                active.consoleId
            ) {
                ConsoleDetailsViewportBudget.solve(
                    availWidthDp = maxWidth.value,
                    availHeightDp = maxHeight.value,
                    isFullScreenShowcase = isFullScreenShowcase,
                    hasStatsLine = !active.statsLineText.isNullOrBlank(),
                    bestGamesCount = effectiveBestCount,
                    hideLogoHeader = hideLogoHeader
                )
            }
            val theme = com.kvn92.arcds.ui.theme.LocalConsoleTheme.current
            val bundledConsoleLogoRes = if (hideLogoHeader) null else remember(active.consoleId, logoVariant, theme.themePack) {
                ConsoleBundledArtwork.logoRes(active.consoleId, logoVariant, theme.themePack)
            }
            val bundledFolderLogoRes = if (hideLogoHeader) null else remember(active.folderArtKey) {
                ConsoleBundledArtwork.folderLogoRes(active.folderArtKey)
            }
            val bundledLogoRes = bundledConsoleLogoRes ?: bundledFolderLogoRes
            val isFolderWordmark = bundledConsoleLogoRes == null && bundledFolderLogoRes != null
            val isCustomCollectionFolder = active.folderArtKey == "folder_collection" && bundledLogoRes == null
            val customLogoUrl = if (hideLogoHeader) null else active.logoUrl?.takeIf { url ->
                url.isNotBlank() && (
                    bundledLogoRes == null ||
                        (!url.startsWith("http://", ignoreCase = true) &&
                            !url.startsWith("https://", ignoreCase = true))
                    )
            }
            val aspectCacheKey = remember(customLogoUrl, bundledLogoRes) {
                ConsoleLogoAspectCache.keyFor(customLogoUrl, bundledLogoRes)
            }
            var loadedAspectRatio by remember(aspectCacheKey) {
                mutableStateOf(ConsoleLogoAspectCache.get(aspectCacheKey))
            }
            val readableAccent = theme.readableAccent(active.accent)
            val (logoTransformation, logoColorFilter) = remember(
                logoVariant,
                theme.themePack,
                isFolderWordmark,
                customLogoUrl,
                readableAccent,
                active.consoleId,
                theme.isLight
            ) {
                resolveConsoleLogoTransformation(
                    variant = logoVariant,
                    isFolderWordmark = isFolderWordmark,
                    hasCustomLogo = customLogoUrl != null,
                    accent = readableAccent,
                    consoleId = active.consoleId,
                    onLightSurface = theme.isLight,
                    themePack = theme.themePack
                )
            }
            val logoGpuEffectSpec = remember(
                logoVariant,
                theme.themePack,
                isFolderWordmark,
                customLogoUrl,
                readableAccent,
                active.consoleId,
                theme.isLight
            ) {
                resolveConsoleLogoGpuEffectSpec(
                    variant = logoVariant,
                    isFolderWordmark = isFolderWordmark,
                    hasCustomLogo = customLogoUrl != null,
                    accent = readableAccent,
                    consoleId = active.consoleId,
                    onLightSurface = theme.isLight,
                    themePack = theme.themePack
                )
            }
            val activeLogoReq = remember(customLogoUrl, bundledLogoRes, logoTransformation, context, hideLogoHeader) {
                if (hideLogoHeader) return@remember null
                val target: Any? = customLogoUrl ?: bundledLogoRes
                target?.let {
                    ImageRequest.Builder(context)
                        .data(it)
                        .size(
                            com.kvn92.arcds.core.artwork.ArtworkPrefetchCoordinator.LOGO_PREWARM_WIDTH_PX,
                            com.kvn92.arcds.core.artwork.ArtworkPrefetchCoordinator.LOGO_PREWARM_HEIGHT_PX
                        )
                        .scale(Scale.FIT)
                        .precision(Precision.INEXACT)
                        .allowHardware(false)
                        .transformations(logoTransformation)
                        .crossfade(false)
                        .build()
                }
            }

            val defaultAr = if (isFolderWordmark) 7.0f else 3.8f
            val (boxW, boxH) = DetailsLogoSizing.computeBoxDp(
                aspectRatio = loadedAspectRatio ?: defaultAr,
                isFullScreenShowcase = isFullScreenShowcase,
                isCompactHeight = isCompactHeight
            )
            val logoWidth: Dp = (boxW * budget.logoScaleFactor).dp
            val logoHeight: Dp = (boxH * budget.logoScaleFactor).dp

            val metaTextColor = theme.textPrimary.copy(alpha = 0.96f)
            val dividerEdgeColor = theme.hairlineBorder
            val verticalAccentHairline = remember(readableAccent) {
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        readableAccent.copy(alpha = 0.42f),
                        Color.Transparent
                    )
                )
            }
            val telemetryColumns = remember(active.manufacturer, active.releaseYear, active.gameCountLabel, readableAccent, metaTextColor) {
                val mfg = active.manufacturer?.takeIf { it.isNotBlank() }
                val year = active.releaseYear?.takeIf { it > 0 }?.toString()
                val hasMfgOrYear = mfg != null || year != null
                buildList {
                    if (mfg != null) {
                        add(Triple("MANUFACTURER", mfg, metaTextColor))
                    }
                    if (year != null) {
                        add(Triple("RELEASED", year, metaTextColor))
                    }
                    add(Triple(if (hasMfgOrYear) "GAMES" else "LIBRARY", active.gameCountLabel, readableAccent))
                }
            }

            val accentDividerBrush = remember(readableAccent, dividerEdgeColor) {
                Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.22f to dividerEdgeColor,
                    0.50f to readableAccent.copy(alpha = 0.52f),
                    0.78f to dividerEdgeColor,
                    1.0f to Color.Transparent
                )
            }

            val maxColumnWidthDp = if (isFullScreenShowcase) {
                DetailsLogoSizing.FULL_SCREEN_DETAILS_MAX_WIDTH_DP.dp
            } else {
                DetailsLogoSizing.SINGLE_SCREEN_DETAILS_MAX_WIDTH_DP.dp
            }

            val columnWidthModifier = if (isFullScreenShowcase) {
                Modifier
                    .fillMaxWidth(DetailsLogoSizing.FULL_SCREEN_WIDTH_FRACTION)
                    .widthIn(max = maxColumnWidthDp)
            } else {
                Modifier
                    .widthIn(max = maxColumnWidthDp)
                    .fillMaxWidth()
            }

            // Always fits cleanly on a single screen with zero vertical scroll & zero cutoff
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = budget.topPaddingDp.dp,
                        bottom = budget.bottomPaddingDp.dp,
                        start = if (isFullScreenShowcase) 0.dp else horizontalPadding,
                        end = if (isFullScreenShowcase) 0.dp else horizontalPadding
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = columnWidthModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(budget.itemSpacingDp.dp)
                ) {
                    if (!hideLogoHeader) {
                        ConsoleLogoOrTitleHeader(
                            active = active,
                            activeLogoReq = activeLogoReq,
                            logoWidth = logoWidth,
                            logoHeight = logoHeight,
                            slotHeightDp = budget.logoSlotHeightDp.dp,
                            logoColorFilter = logoColorFilter,
                            logoGpuEffectSpec = logoGpuEffectSpec,
                            logoVariant = logoVariant,
                            isCustomCollectionFolder = isCustomCollectionFolder,
                            isCompactHeight = isCompactHeight,
                            isFullScreenShowcase = isFullScreenShowcase,
                            onAspectRatioLoaded = { ratio ->
                                ConsoleLogoAspectCache.put(aspectCacheKey, ratio)
                                loadedAspectRatio = ratio
                            }
                        )
                    }

                    // Frameless 3-column stylized telemetry (no cards, boxes, pills, or backgrounds)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("console_details_meta_line"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        telemetryColumns.forEachIndexed { idx, (label, value, valueColor) ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(if (isFullScreenShowcase) 28.dp else 22.dp)
                                        .background(verticalAccentHairline)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = if (isFullScreenShowcase) 8.dp else 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (isFullScreenShowcase) 3.dp else 2.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = (if (isFullScreenShowcase) 10.5f else 9.5f).sp,
                                        lineHeight = (if (isFullScreenShowcase) 12.5f else 11.5f).sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.4.sp
                                    ),
                                    color = readableAccent.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                SingleLineAutoFitMetadataText(
                                    text = AnnotatedString(value),
                                    baseStyle = (if (isFullScreenShowcase) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium).copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.35.sp,
                                        fontFeatureSettings = "tnum",
                                        color = valueColor
                                    ),
                                    baseFontSizeSp = budget.metaFontSp,
                                    minFontSizeSp = if (isFullScreenShowcase) 11.5f else 10f,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (isFullScreenShowcase) {
                        val statsLine = active.statsLineText
                        if (!statsLine.isNullOrBlank()) {
                            Text(
                                text = statsLine,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = budget.statsFontSp.sp,
                                    lineHeight = (budget.statsFontSp + 4f).sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.40.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = LauncherColors.TextMuted.copy(alpha = 0.94f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("console_details_stats_line")
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (isFullScreenShowcase) 0.88f else 0.68f)
                            .height(1.dp)
                            .background(accentDividerBrush)
                    )

                    if (budget.synopsisMaxLines > 0) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = active.synopsis,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = budget.synopsisFontSp.sp,
                                    lineHeight = budget.synopsisLineHeightSp.sp,
                                    lineBreak = LineBreak.Paragraph
                                ),
                                color = LauncherColors.TextSecondary.copy(alpha = if (isFullScreenShowcase) 0.95f else 0.90f),
                                textAlign = TextAlign.Justify,
                                maxLines = budget.synopsisMaxLines,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("console_details_synopsis")
                            )
                        }
                    }

                    if (active.consoleId != null && rotatingFourBestGames.isNotEmpty()) {
                        ConsoleBestGamesRow(
                            bestGames = rotatingFourBestGames,
                            accent = readableAccent,
                            budget = budget,
                            isFullScreenShowcase = isFullScreenShowcase,
                            onBestGameClick = onBestGameClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleBestGamesRow(
    bestGames: List<ConsoleBestGameShowcase>,
    accent: Color,
    budget: ConsoleDetailsLayoutBudget,
    isFullScreenShowcase: Boolean,
    onBestGameClick: ((GameItem) -> Unit)?
) {
    val theme = com.kvn92.arcds.ui.theme.LocalConsoleTheme.current
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(if (isFullScreenShowcase) 11.dp else 8.dp)

    @Composable
    fun PosterCard(idx: Int, entry: ConsoleBestGameShowcase, modifier: Modifier) {
        val owned = entry.ownedGame
        val clickableMod = if (owned != null && onBestGameClick != null) {
            Modifier.clickable { onBestGameClick(owned) }
        } else {
            Modifier
        }
        val hasBoxArt = !entry.boxArtUrl.isNullOrBlank()
        Column(
            modifier = modifier
                .height(budget.bestGameCardHeightDp.dp)
                .clip(cardShape)
                .background(
                    if (theme.isLight) Color(0xFFE7EDF5).copy(alpha = 0.78f)
                    else Color(0xFF0E131D).copy(alpha = 0.82f)
                )
                .border(
                    width = 1.dp,
                    color = if (owned != null) accent.copy(alpha = 0.62f) else theme.hairlineBorder,
                    shape = cardShape
                )
                .then(clickableMod)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        if (hasBoxArt) Color.Black.copy(alpha = 0.24f)
                        else accent.copy(alpha = if (theme.isLight) 0.14f else 0.18f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (hasBoxArt) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(entry.boxArtUrl)
                            .size(220, 260)
                            .crossfade(true)
                            .build(),
                        contentDescription = entry.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(2.dp)
                    )
                } else {
                    Text(
                        text = "#${idx + 1}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accent
                    )
                }
                if (owned != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = theme.textStrong,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (entry.releaseYear > 0) "${entry.releaseYear} • ${entry.genre}" else entry.genre,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 9.5.sp
                ),
                color = theme.textMuted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    @Composable
    fun MiniCard(idx: Int, entry: ConsoleBestGameShowcase, modifier: Modifier) {
        val owned = entry.ownedGame
        val clickableMod = if (owned != null && onBestGameClick != null) {
            Modifier.clickable { onBestGameClick(owned) }
        } else {
            Modifier
        }
        val hasBoxArt = !entry.boxArtUrl.isNullOrBlank()
        val cardPad = if (budget.bestGameCardHeightDp >= 48f) 6.dp else 4.dp
        Row(
            modifier = modifier
                .height(budget.bestGameCardHeightDp.dp)
                .clip(cardShape)
                .background(
                    if (theme.isLight) Color(0xFFE7EDF5).copy(alpha = 0.72f)
                    else Color(0xFF0E131D).copy(alpha = 0.78f)
                )
                .border(
                    width = 1.dp,
                    color = if (owned != null) accent.copy(alpha = 0.56f) else theme.hairlineBorder,
                    shape = cardShape
                )
                .then(clickableMod)
                .padding(cardPad),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(0.85f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (hasBoxArt) Color.Black.copy(alpha = 0.25f) else accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (hasBoxArt) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(entry.boxArtUrl)
                            .size(160, 180)
                            .crossfade(true)
                            .build(),
                        contentDescription = entry.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(1.dp)
                    )
                } else {
                    Text(
                        text = "#${idx + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = if (budget.bestGameCardHeightDp >= 44f) 11.sp else 9.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accent
                    )
                }
                if (owned != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = when {
                            budget.bestGameCardHeightDp >= 50f -> 11.sp
                            budget.bestGameCardHeightDp >= 40f -> 10.sp
                            else -> 9.2.sp
                        },
                        lineHeight = when {
                            budget.bestGameCardHeightDp >= 50f -> 13.sp
                            budget.bestGameCardHeightDp >= 40f -> 11.5.sp
                            else -> 10.8.sp
                        },
                        fontWeight = FontWeight.Bold
                    ),
                    color = theme.textStrong,
                    maxLines = if (budget.bestGameCardHeightDp >= 44f) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (entry.releaseYear > 0) "${entry.releaseYear} • ${entry.genre}" else entry.genre,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = if (budget.bestGameCardHeightDp >= 46f) 8.8.sp else 8.sp
                    ),
                    color = theme.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("console_details_best_games"),
        verticalArrangement = Arrangement.spacedBy(budget.bestGamesGapDp.dp)
    ) {
        Text(
            text = "ESSENTIAL GAMES",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = if (isFullScreenShowcase) 11.sp else 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            ),
            color = accent.copy(alpha = 0.92f),
            maxLines = 1
        )
        when (budget.bestGamesLayoutMode) {
            ConsoleBestGamesLayoutMode.FOUR_ACROSS -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(budget.bestGamesGapDp.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bestGames.forEachIndexed { idx, entry ->
                        PosterCard(idx = idx, entry = entry, modifier = Modifier.weight(1f))
                    }
                }
            }
            ConsoleBestGamesLayoutMode.GRID_2X2 -> {
                val rows = bestGames.chunked(2)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(budget.bestGamesGapDp.dp)
                ) {
                    rows.forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(budget.bestGamesGapDp.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowItems.forEachIndexed { colIdx, entry ->
                                MiniCard(
                                    idx = rowIdx * 2 + colIdx,
                                    entry = entry,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            ConsoleBestGamesLayoutMode.STACKED -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(budget.bestGamesGapDp.dp)
                ) {
                    bestGames.forEachIndexed { idx, entry ->
                        MiniCard(idx = idx, entry = entry, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/**
 * Wraps a trimmed console logo in a `4.dp` transparent margin and applies the API 33+ GPU
 * AGSL 8-tap contrast outline + tint/lift `RenderEffect` without clipping edges.
 */
@Composable
internal fun GpuOutlinedLogoWrapper(
    spec: LogoGpuEffectSpec?,
    logoHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (spec == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            content()
        }
        return
    }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val outlineCache = remember { LogoOutlineGpuEffectCache() }
    val radiusPx = remember(logoHeight, density) {
        (logoHeight.value * 0.024f * density).coerceIn(1.5f, 3.2f)
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                renderEffect = outlineCache.resolve(spec = spec, radiusPx = radiusPx)
            }
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun ConsoleLogoOrTitleHeader(
    active: ConsoleDetailsCardData,
    activeLogoReq: ImageRequest?,
    logoWidth: Dp,
    logoHeight: Dp,
    slotHeightDp: Dp,
    logoColorFilter: ColorFilter?,
    logoGpuEffectSpec: LogoGpuEffectSpec?,
    logoVariant: ConsoleLogoVariant,
    isCustomCollectionFolder: Boolean,
    isCompactHeight: Boolean,
    isFullScreenShowcase: Boolean,
    onAspectRatioLoaded: (Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(slotHeightDp),
        contentAlignment = Alignment.Center
    ) {
        when {
            activeLogoReq != null -> {
                GpuOutlinedLogoWrapper(
                    spec = logoGpuEffectSpec,
                    logoHeight = logoHeight,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    AsyncImage(
                        model = activeLogoReq,
                        contentDescription = active.title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                        colorFilter = logoColorFilter,
                        onSuccess = { state ->
                            val s = state.painter.intrinsicSize
                            if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                                onAspectRatioLoaded(s.width / s.height)
                            }
                        },
                        modifier = Modifier
                            .size(width = logoWidth, height = logoHeight)
                            .testTag("console_details_logo")
                    )
                }
            }
            isCustomCollectionFolder -> {
                val activeThemePack = LocalConsoleTheme.current.pack
                val lockupTint = when (logoVariant.resolveForTheme(activeThemePack)) {
                    ConsoleLogoVariant.BLACK -> ConsoleBundledArtwork.STEALTH_GRAPHITE_LOGO_TINT
                    ConsoleLogoVariant.WHITE -> Color.White
                    ConsoleLogoVariant.COLORED,
                    ConsoleLogoVariant.AUTO -> active.accent
                }
                val iconSize = when {
                    isFullScreenShowcase && isCompactHeight -> DetailsLogoSizing.FULL_SCREEN_COMPACT_COLLECTION_ICON_DP.dp
                    isFullScreenShowcase -> DetailsLogoSizing.FULL_SCREEN_COLLECTION_ICON_DP.dp
                    isCompactHeight -> DetailsLogoSizing.SINGLE_SCREEN_COMPACT_COLLECTION_ICON_DP.dp
                    else -> DetailsLogoSizing.SINGLE_SCREEN_COLLECTION_ICON_DP.dp
                }
                val titleFontSize = when {
                    isFullScreenShowcase && isCompactHeight -> DetailsLogoSizing.FULL_SCREEN_COMPACT_COLLECTION_FONT_SP.sp
                    isFullScreenShowcase -> DetailsLogoSizing.FULL_SCREEN_COLLECTION_FONT_SP.sp
                    isCompactHeight -> DetailsLogoSizing.SINGLE_SCREEN_COMPACT_COLLECTION_FONT_SP.sp
                    else -> DetailsLogoSizing.SINGLE_SCREEN_COLLECTION_FONT_SP.sp
                }
                Row(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .testTag("console_details_collection_logo"),
                    horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CollectionsBookmark,
                        contentDescription = null,
                        tint = lockupTint,
                        modifier = Modifier.size(iconSize)
                    )
                    Text(
                        text = active.title.uppercase(),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = titleFontSize,
                            lineHeight = (titleFontSize.value + 4f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp
                        ),
                        color = lockupTint,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            else -> {
                val fallbackSize = when {
                    isFullScreenShowcase && isCompactHeight -> 23.sp
                    isFullScreenShowcase -> 28.sp
                    isCompactHeight -> 20.sp
                    else -> 24.sp
                }
                Text(
                    text = active.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = fallbackSize,
                        lineHeight = (fallbackSize.value + 4f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = LauncherColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("console_details_title")
                )
            }
        }
    }
}

/**
 * Guarantees `Manufacturer • Release Year • Games` stays strictly on a single horizontal line across
 * all 55 consoles and folders by shrinking the font size smoothly in `0.5.sp` steps down to
 * [minFontSizeSp] whenever the line would otherwise overflow horizontally.
 */
@Composable
private fun SingleLineAutoFitMetadataText(
    text: AnnotatedString,
    baseStyle: TextStyle,
    baseFontSizeSp: Float,
    minFontSizeSp: Float,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        var fontSizeSp by remember(text.text, baseFontSizeSp, maxWidth) {
            mutableFloatStateOf(baseFontSizeSp)
        }
        Text(
            text = text,
            style = baseStyle.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 4.5f).sp
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layoutResult ->
                if (layoutResult.hasVisualOverflow && fontSizeSp > minFontSizeSp) {
                    fontSizeSp = (fontSizeSp - 0.5f).coerceAtLeast(minFontSizeSp)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
