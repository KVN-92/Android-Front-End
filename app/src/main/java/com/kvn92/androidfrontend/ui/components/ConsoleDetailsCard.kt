package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.BuiltInLibraryFolderKind
import com.kvn92.androidfrontend.data.model.ConsoleLogoVariant
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleLogoVariant
import kotlin.math.sqrt

/**
 * Immutable showcase model shared between Single Screen Mode (Right 45% Vertically Centered Pane)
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
    val installedCount: Int? = null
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
        ).joinToString("  •  ")

    /**
     * Secondary contextual console stats line displayed on Screen 2's full-screen showcase
     * (Library: default emulator + total playtime; RomM Server: host + on-device count + emulator).
     */
    val statsLineText: String?
        get() {
            val parts = buildList {
                if (isCloudCollection) {
                    serverHostLabel?.takeIf { it.isNotBlank() }?.let(::add)
                    installedCount?.takeIf { it > 0 }?.let { count ->
                        add(if (count == 1) "1 On Device" else "$count On Device")
                    }
                    defaultEmulatorLabel?.takeIf { it.isNotBlank() }?.let { add("Emulator: $it") }
                } else {
                    defaultEmulatorLabel?.takeIf { it.isNotBlank() }?.let { add("Emulator: $it") }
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
                    accent = style.primaryAccent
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
 * Ensures all 55 console logos, built-in folders (All Games / Favourites / Recent), and
 * custom Collections share one cohesive, slightly smaller visual band while promoting
 * Manufacturer • Release Year • Game Totals for instant legibility.
 */
object DetailsLogoSizing {
    const val SINGLE_SCREEN_CAROUSEL_WEIGHT: Float = 0.59f
    const val SINGLE_SCREEN_DETAILS_WEIGHT: Float = 0.41f
    const val PORTRAIT_CAROUSEL_WEIGHT: Float = 0.60f
    const val PORTRAIT_DETAILS_WEIGHT: Float = 0.40f

    const val SINGLE_SCREEN_SLOT_HEIGHT_DP: Float = 50f
    const val SINGLE_SCREEN_COMPACT_SLOT_HEIGHT_DP: Float = 42f
    const val FULL_SCREEN_SLOT_HEIGHT_DP: Float = 60f
    const val FULL_SCREEN_COMPACT_SLOT_HEIGHT_DP: Float = 48f

    const val SINGLE_SCREEN_DETAILS_MAX_WIDTH_DP: Float = 360f
    const val FULL_SCREEN_DETAILS_MAX_WIDTH_DP: Float = 440f

    const val SINGLE_SCREEN_META_FONT_SP: Float = 16f
    const val SINGLE_SCREEN_COMPACT_META_FONT_SP: Float = 14.5f
    const val FULL_SCREEN_META_FONT_SP: Float = 17.5f
    const val FULL_SCREEN_COMPACT_META_FONT_SP: Float = 15.5f

    const val SINGLE_SCREEN_SYNOPSIS_FONT_SP: Float = 12.5f
    const val SINGLE_SCREEN_COMPACT_SYNOPSIS_FONT_SP: Float = 11.5f
    const val FULL_SCREEN_SYNOPSIS_FONT_SP: Float = 13f
    const val FULL_SCREEN_COMPACT_SYNOPSIS_FONT_SP: Float = 12f

    const val SINGLE_SCREEN_COLLECTION_ICON_DP: Float = 25f
    const val SINGLE_SCREEN_COMPACT_COLLECTION_ICON_DP: Float = 21f
    const val FULL_SCREEN_COLLECTION_ICON_DP: Float = 30f
    const val FULL_SCREEN_COMPACT_COLLECTION_ICON_DP: Float = 25f

    const val SINGLE_SCREEN_COLLECTION_FONT_SP: Float = 22f
    const val SINGLE_SCREEN_COMPACT_COLLECTION_FONT_SP: Float = 18f
    const val FULL_SCREEN_COLLECTION_FONT_SP: Float = 27f
    const val FULL_SCREEN_COMPACT_COLLECTION_FONT_SP: Float = 22f

    /**
     * Computes a unified `(widthDp, heightDp)` optical logo box shared identically by
     * console brand wordmarks AND built-in folder wordmarks (`ALL GAMES`, `FAVOURITES`, `RECENT`).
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
                targetArea = 5600f
                minH = 30f
                maxH = 42f
                maxW = 236f
            }
            isFullScreenShowcase -> {
                targetArea = 8200f
                minH = 36f
                maxH = 52f
                maxW = 280f
            }
            isCompactHeight -> {
                targetArea = 4000f
                minH = 26f
                maxH = 36f
                maxW = 194f
            }
            else -> {
                targetArea = 5600f
                minH = 30f
                maxH = 44f
                maxW = 228f
            }
        }
        var h = sqrt(targetArea / safeAr).coerceIn(minH, maxH)
        var w = h * safeAr
        if (w > maxW) {
            w = maxW
            h = (w / safeAr).coerceAtLeast(minH * 0.82f)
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
 * Frameless OLED Console Details showcase (zero outer box or border):
 * - Unified compact optical logo scale across all 55 consoles, built-in folders (All Games /
 *   Favourites / Recent), and custom Collections (matching icon + uppercase name lockup).
 * - Larger, scannable `Manufacturer • Release Year • Game Totals` metadata line (`16sp / 17.5sp`).
 * - Sleeker overall details column (`360.dp` Single Screen / `440.dp` Screen 2) keeping the
 *   7-card jewel-tone console carousel front and center.
 */
@Composable
fun ConsoleDetailsCard(
    data: ConsoleDetailsCardData,
    reduceMotion: Boolean,
    recentGames: List<GameItem> = emptyList(),
    onLaunchRecentGame: ((GameItem) -> Unit)? = null,
    showRecentPlays: Boolean = true,
    isFullScreenShowcase: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val logoVariant = LocalConsoleLogoVariant.current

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
        val verticalPadding = when {
            isFullScreenShowcase && isCompactHeight -> 8.dp
            isFullScreenShowcase -> 14.dp
            isCompactHeight -> 6.dp
            else -> 12.dp
        }
        val showRecentShelf = showRecentPlays &&
            recentGames.isNotEmpty() &&
            onLaunchRecentGame != null &&
            maxHeight >= 270.dp

        AnimatedContent(
            targetState = data,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                    (fadeIn(tween(250, easing = easing)) + slideInVertically(tween(250, easing = easing)) { it / 16 })
                        .togetherWith(fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 20 })
                }
            },
            contentKey = { Triple(it.id, it.gameCount, it.statsLineText) },
            label = "consoleDetailsFramelessTransition",
            modifier = Modifier.fillMaxSize()
        ) { active ->
            val bundledConsoleLogoRes = remember(active.consoleId, logoVariant) {
                ConsoleBundledArtwork.logoRes(active.consoleId, logoVariant)
            }
            val bundledFolderLogoRes = remember(active.folderArtKey) {
                ConsoleBundledArtwork.folderLogoRes(active.folderArtKey)
            }
            val bundledLogoRes = bundledConsoleLogoRes ?: bundledFolderLogoRes
            val isFolderWordmark = bundledConsoleLogoRes == null && bundledFolderLogoRes != null
            val isCustomCollectionFolder = active.folderArtKey == "folder_collection" && bundledLogoRes == null
            val customLogoUrl = active.logoUrl?.takeIf { url ->
                url.isNotBlank() && (
                    bundledLogoRes == null ||
                        (!url.startsWith("http://", ignoreCase = true) &&
                            !url.startsWith("https://", ignoreCase = true))
                    )
            }
            var loadedAspectRatio by remember(customLogoUrl, bundledLogoRes) {
                mutableStateOf<Float?>(null)
            }
            val activeLogoReq = remember(customLogoUrl, bundledLogoRes, context) {
                val target: Any? = customLogoUrl ?: bundledLogoRes
                target?.let {
                    ImageRequest.Builder(context)
                        .data(it)
                        .size(720, 260)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
            }

            // Unified slightly smaller optical logo box shared identically by consoles and folders
            val defaultAr = if (isFolderWordmark) 7.0f else 3.8f
            val (boxW, boxH) = DetailsLogoSizing.computeBoxDp(
                aspectRatio = loadedAspectRatio ?: defaultAr,
                isFullScreenShowcase = isFullScreenShowcase,
                isCompactHeight = isCompactHeight
            )
            val logoWidth: Dp = boxW.dp
            val logoHeight: Dp = boxH.dp

            val logoColorFilter: ColorFilter? = remember(
                logoVariant,
                isFolderWordmark,
                customLogoUrl,
                active.accent,
                active.consoleId
            ) {
                ConsoleBundledArtwork.resolveLogoColorFilter(
                    variant = logoVariant,
                    isFolderWordmark = isFolderWordmark,
                    hasCustomLogo = customLogoUrl != null,
                    accent = active.accent,
                    consoleId = active.consoleId
                )
            }

            val metadataAnnotated = remember(active.manufacturer, active.releaseYear, active.gameCountLabel, active.accent) {
                val leadingParts = listOfNotNull(
                    active.manufacturer?.takeIf { it.isNotBlank() },
                    active.releaseYear?.takeIf { it > 0 }?.toString()
                )
                buildAnnotatedString {
                    leadingParts.forEachIndexed { idx, part ->
                        if (idx > 0) {
                            withStyle(SpanStyle(color = LauncherColors.TextMuted.copy(alpha = 0.78f))) {
                                append("  •  ")
                            }
                        }
                        withStyle(
                            SpanStyle(
                                color = LauncherColors.TextPrimary.copy(alpha = 0.94f),
                                fontWeight = FontWeight.SemiBold
                            )
                        ) {
                            append(part)
                        }
                    }
                    if (leadingParts.isNotEmpty()) {
                        withStyle(SpanStyle(color = LauncherColors.TextMuted.copy(alpha = 0.78f))) {
                            append("  •  ")
                        }
                    }
                    withStyle(
                        SpanStyle(
                            color = active.accent,
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append(active.gameCountLabel)
                    }
                }
            }

            val accentDividerBrush = remember(active.accent) {
                Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.22f to Color.White.copy(alpha = 0.14f),
                    0.50f to active.accent.copy(alpha = 0.50f),
                    0.78f to Color.White.copy(alpha = 0.14f),
                    1.0f to Color.Transparent
                )
            }

            if (!isFullScreenShowcase) {
                // Single Screen Mode: Sleeker centered metadata block in the right 41% pane
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = DetailsLogoSizing.SINGLE_SCREEN_DETAILS_MAX_WIDTH_DP.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp)
                    ) {
                        ConsoleLogoOrTitleHeader(
                            active = active,
                            activeLogoReq = activeLogoReq,
                            logoWidth = logoWidth,
                            logoHeight = logoHeight,
                            logoColorFilter = logoColorFilter,
                            logoVariant = logoVariant,
                            isCustomCollectionFolder = isCustomCollectionFolder,
                            isCompactHeight = isCompactHeight,
                            isFullScreenShowcase = false,
                            onAspectRatioLoaded = { loadedAspectRatio = it }
                        )

                        Text(
                            text = metadataAnnotated,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = if (isCompactHeight) {
                                    DetailsLogoSizing.SINGLE_SCREEN_COMPACT_META_FONT_SP.sp
                                } else {
                                    DetailsLogoSizing.SINGLE_SCREEN_META_FONT_SP.sp
                                },
                                lineHeight = if (isCompactHeight) 20.sp else 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.35.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("console_details_meta_line")
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(1.dp)
                                .background(accentDividerBrush)
                        )

                        Box(
                            modifier = Modifier
                                .widthIn(max = DetailsLogoSizing.SINGLE_SCREEN_DETAILS_MAX_WIDTH_DP.dp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = active.synopsis,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (isCompactHeight) {
                                        DetailsLogoSizing.SINGLE_SCREEN_COMPACT_SYNOPSIS_FONT_SP.sp
                                    } else {
                                        DetailsLogoSizing.SINGLE_SCREEN_SYNOPSIS_FONT_SP.sp
                                    },
                                    lineHeight = if (isCompactHeight) 16.5.sp else 18.sp
                                ),
                                color = LauncherColors.TextSecondary.copy(alpha = 0.90f),
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("console_details_synopsis")
                            )
                        }
                    }
                }
            } else {
                // Dual Screen Screen 2: Compact centered console showcase with larger stats & recent plays
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 7.dp else 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = DetailsLogoSizing.FULL_SCREEN_DETAILS_MAX_WIDTH_DP.dp)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp)
                        ) {
                            ConsoleLogoOrTitleHeader(
                                active = active,
                                activeLogoReq = activeLogoReq,
                                logoWidth = logoWidth,
                                logoHeight = logoHeight,
                                logoColorFilter = logoColorFilter,
                                logoVariant = logoVariant,
                                isCustomCollectionFolder = isCustomCollectionFolder,
                                isCompactHeight = isCompactHeight,
                                isFullScreenShowcase = true,
                                onAspectRatioLoaded = { loadedAspectRatio = it }
                            )

                            Text(
                                text = metadataAnnotated,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = if (isCompactHeight) {
                                        DetailsLogoSizing.FULL_SCREEN_COMPACT_META_FONT_SP.sp
                                    } else {
                                        DetailsLogoSizing.FULL_SCREEN_META_FONT_SP.sp
                                    },
                                    lineHeight = if (isCompactHeight) 21.sp else 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("console_details_meta_line")
                            )

                            val statsLine = active.statsLineText
                            if (!statsLine.isNullOrBlank()) {
                                Text(
                                    text = statsLine,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = if (isCompactHeight) 11.5.sp else 13.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.35.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = LauncherColors.TextMuted.copy(alpha = 0.92f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("console_details_stats_line")
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.64f)
                                    .height(1.dp)
                                    .background(accentDividerBrush)
                            )

                            Box(
                                modifier = Modifier
                                    .widthIn(max = DetailsLogoSizing.FULL_SCREEN_DETAILS_MAX_WIDTH_DP.dp)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = active.synopsis,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = if (isCompactHeight) {
                                            DetailsLogoSizing.FULL_SCREEN_COMPACT_SYNOPSIS_FONT_SP.sp
                                        } else {
                                            DetailsLogoSizing.FULL_SCREEN_SYNOPSIS_FONT_SP.sp
                                        },
                                        lineHeight = if (isCompactHeight) 17.5.sp else 19.sp
                                    ),
                                    color = LauncherColors.TextSecondary.copy(alpha = 0.92f),
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("console_details_synopsis")
                                )
                            }
                        }
                    }

                    if (showRecentShelf) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                        ) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = Color.White.copy(alpha = 0.08f)
                            )
                            Text(
                                text = "RECENT PLAYS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp
                                ),
                                color = LauncherColors.TextMuted
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("console_details_recent_shelf")
                            ) {
                                items(recentGames.take(6), key = { it.id }) { game ->
                                    RecentPlayMiniChip(
                                        game = game,
                                        accent = active.accent,
                                        onClick = { onLaunchRecentGame?.invoke(game) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleLogoOrTitleHeader(
    active: ConsoleDetailsCardData,
    activeLogoReq: ImageRequest?,
    logoWidth: Dp,
    logoHeight: Dp,
    logoColorFilter: ColorFilter?,
    logoVariant: ConsoleLogoVariant,
    isCustomCollectionFolder: Boolean,
    isCompactHeight: Boolean,
    isFullScreenShowcase: Boolean,
    onAspectRatioLoaded: (Float) -> Unit
) {
    val slotHeight = DetailsLogoSizing.slotHeightDp(isFullScreenShowcase, isCompactHeight).dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(slotHeight),
        contentAlignment = Alignment.Center
    ) {
        when {
            activeLogoReq != null -> {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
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
                val lockupTint = when (logoVariant) {
                    ConsoleLogoVariant.BLACK -> ConsoleBundledArtwork.STEALTH_GRAPHITE_LOGO_TINT
                    ConsoleLogoVariant.WHITE -> Color.White
                    ConsoleLogoVariant.COLORED -> active.accent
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

@Composable
private fun RecentPlayMiniChip(
    game: GameItem,
    accent: Color,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(12.dp) }
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(154.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
            .consoleClickable(onClick = onClick)
            .padding(6.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("console_recent_play_${game.id}"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(42.dp)
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF050507)),
            contentAlignment = Alignment.Center
        ) {
            val art = game.boxArtUrl ?: game.heroArtUrl
            if (!art.isNullOrBlank()) {
                AsyncImage(
                    model = art,
                    contentDescription = game.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = game.displayTitle.take(2).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = game.displayTitle,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (game.playTimeMinutes > 0) {
                val h = game.playTimeMinutes / 60
                val m = game.playTimeMinutes % 60
                val label = if (h > 0) "${h}h ${m}m" else "${m}m"
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}
