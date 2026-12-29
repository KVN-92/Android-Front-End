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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.BlendMode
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
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleLogoVariant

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
                ConsoleDetailsCardData(
                    id = item.id,
                    title = console.name,
                    manufacturer = console.manufacturer.takeIf { it.isNotBlank() },
                    releaseYear = console.releaseYear.takeIf { it > 0 },
                    gameCount = console.gameCount.coerceAtLeast(0),
                    isCloudCollection = isCloudCollection,
                    synopsis = console.bio.ifBlank {
                        if (isCloudCollection) {
                            "Browse cloud ROMs synced from your RomM server and queue downloads straight to device storage."
                        } else {
                            "Classic gaming platform ready to browse and launch from your local library."
                        }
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
                        "Browse every ROM synced from your self-hosted RomM server across every platform in one unified shelf."
                    } else {
                        "Browse every visible game across all consoles and platforms in one unified shelf."
                    }
                    BuiltInLibraryFolderKind.RECENT ->
                        "Your most recently played games across every console, sorted newest first so you can jump straight back in."
                    BuiltInLibraryFolderKind.FAVOURITES ->
                        "Every game you have starred across all consoles, collected into one curated shelf."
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
                    synopsis = "Curated custom folder grouping your chosen ROMs and Android games in one dedicated shelf.",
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
                synopsis = preview?.description?.takeIf { it.isNotBlank() }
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

private val MatteBlackLogoTint = Color(0xFF0A0D12)

/**
 * Frameless OLED Console Details showcase (zero outer box or border):
 * - +25% larger Console Logo supporting Colored / White / Black variants with an automatic radial
 *   OLED contrast halo behind dark-ink Colored or matte-Black wordmarks.
 * - Single Screen Mode (`isFullScreenShowcase = false`, `showRecentPlays = false`): vertically
 *   centered right-pane stack aligned eye-to-eye with the oversized 1.18x hero slab.
 * - Dual Screen Screen 2 (`isFullScreenShowcase = true`): full-screen centered console showcase
 *   with contextual stats line, centered `max 560.dp` readable synopsis column, and compact
 *   tappable Recent Plays shelf below when available.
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
            isFullScreenShowcase && isCompactHeight -> 18.dp
            isFullScreenShowcase -> 28.dp
            isCompactHeight -> 10.dp
            else -> 18.dp
        }
        val verticalPadding = when {
            isFullScreenShowcase && isCompactHeight -> 10.dp
            isFullScreenShowcase -> 18.dp
            isCompactHeight -> 8.dp
            else -> 16.dp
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
                        .size(900, 320)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
            }

            // +25% generous boost over previous sizing on both Single Screen and Screen 2
            val defaultAr = if (isFolderWordmark) 7.5f else 4.0f
            val (rawW, rawH) = CoverFlowLogoSizing.computeBoxDp(
                aspectRatio = loadedAspectRatio ?: defaultAr,
                isFolderWordmark = isFolderWordmark
            )
            val logoScale = when {
                isFullScreenShowcase && isCompactHeight -> 1.36f
                isFullScreenShowcase -> 1.72f
                isCompactHeight -> 1.20f
                else -> 1.53f
            }
            val maxLogoWidthF = when {
                isFullScreenShowcase && isCompactHeight -> 340f
                isFullScreenShowcase -> 420f
                isCompactHeight -> 310f
                else -> 380f
            }
            val maxLogoHeightF = when {
                isFullScreenShowcase && isCompactHeight -> 78f
                isFullScreenShowcase -> 98f
                isCompactHeight -> 70f
                else -> 90f
            }
            val logoWidth: Dp = (rawW * logoScale).coerceAtMost(maxLogoWidthF).dp
            val logoHeight: Dp = (rawH * logoScale).coerceIn(34f, maxLogoHeightF).dp

            val logoColorFilter: ColorFilter? = remember(
                logoVariant,
                isFolderWordmark,
                customLogoUrl,
                active.accent
            ) {
                if (customLogoUrl != null) {
                    null
                } else {
                    when (logoVariant) {
                        ConsoleLogoVariant.BLACK -> ColorFilter.tint(MatteBlackLogoTint, BlendMode.SrcIn)
                        ConsoleLogoVariant.COLORED -> if (isFolderWordmark) {
                            ColorFilter.tint(active.accent, BlendMode.SrcIn)
                        } else {
                            null
                        }
                        ConsoleLogoVariant.WHITE -> null
                    }
                }
            }

            val showDarkInkHalo = remember(active.consoleId, logoVariant, isFolderWordmark, customLogoUrl) {
                customLogoUrl == null && (
                    logoVariant == ConsoleLogoVariant.BLACK ||
                        (!isFolderWordmark && ConsoleBundledArtwork.needsDarkInkContrastHalo(active.consoleId, logoVariant))
                    )
            }
            val isFullBlackVariant = customLogoUrl == null && logoVariant == ConsoleLogoVariant.BLACK

            val metadataAnnotated = remember(active.manufacturer, active.releaseYear, active.gameCountLabel, active.accent) {
                val leadingParts = listOfNotNull(
                    active.manufacturer?.takeIf { it.isNotBlank() },
                    active.releaseYear?.takeIf { it > 0 }?.toString()
                )
                buildAnnotatedString {
                    leadingParts.forEachIndexed { idx, part ->
                        if (idx > 0) {
                            withStyle(SpanStyle(color = LauncherColors.TextMuted.copy(alpha = 0.72f))) {
                                append("  •  ")
                            }
                        }
                        withStyle(SpanStyle(color = LauncherColors.TextSecondary.copy(alpha = 0.94f))) {
                            append(part)
                        }
                    }
                    if (leadingParts.isNotEmpty()) {
                        withStyle(SpanStyle(color = LauncherColors.TextMuted.copy(alpha = 0.72f))) {
                            append("  •  ")
                        }
                    }
                    withStyle(
                        SpanStyle(
                            color = active.accent,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append(active.gameCountLabel)
                    }
                }
            }

            val accentDividerBrush = remember(active.accent) {
                Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.25f to Color.White.copy(alpha = 0.14f),
                    0.50f to active.accent.copy(alpha = 0.46f),
                    0.75f to Color.White.copy(alpha = 0.14f),
                    1.0f to Color.Transparent
                )
            }

            if (!isFullScreenShowcase) {
                // Single Screen Mode: Pure vertically centered metadata block in the right 45% pane
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 15.dp)
                    ) {
                        ConsoleLogoOrTitleHeader(
                            active = active,
                            activeLogoReq = activeLogoReq,
                            logoWidth = logoWidth,
                            logoHeight = logoHeight,
                            logoColorFilter = logoColorFilter,
                            showDarkInkHalo = showDarkInkHalo,
                            isFullBlackVariant = isFullBlackVariant,
                            isCompactHeight = isCompactHeight,
                            isFullScreenShowcase = false,
                            onAspectRatioLoaded = { loadedAspectRatio = it }
                        )

                        Text(
                            text = metadataAnnotated,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = if (isCompactHeight) 12.sp else 13.5.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium,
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

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(1.dp)
                                .background(accentDividerBrush)
                        )

                        Text(
                            text = active.synopsis,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = if (isCompactHeight) 14.sp else 15.5.sp,
                                lineHeight = if (isCompactHeight) 21.sp else 25.sp
                            ),
                            color = LauncherColors.TextSecondary.copy(alpha = 0.92f),
                            textAlign = TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("console_details_synopsis")
                        )
                    }
                }
            } else {
                // Dual Screen Screen 2: Full-screen centered console showcase with stats & recent plays
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 13.dp)
                        ) {
                            ConsoleLogoOrTitleHeader(
                                active = active,
                                activeLogoReq = activeLogoReq,
                                logoWidth = logoWidth,
                                logoHeight = logoHeight,
                                logoColorFilter = logoColorFilter,
                                showDarkInkHalo = showDarkInkHalo,
                                isFullBlackVariant = isFullBlackVariant,
                                isCompactHeight = isCompactHeight,
                                isFullScreenShowcase = true,
                                onAspectRatioLoaded = { loadedAspectRatio = it }
                            )

                            Text(
                                text = metadataAnnotated,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = if (isCompactHeight) 12.5.sp else 14.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.45.sp,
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
                                        fontSize = if (isCompactHeight) 11.sp else 12.sp,
                                        lineHeight = 16.sp,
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
                                    .fillMaxWidth(0.68f)
                                    .height(1.dp)
                                    .background(accentDividerBrush)
                            )

                            Text(
                                text = active.synopsis,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = if (isCompactHeight) 14.sp else 15.5.sp,
                                    lineHeight = if (isCompactHeight) 21.sp else 25.sp
                                ),
                                color = LauncherColors.TextSecondary.copy(alpha = 0.93f),
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("console_details_synopsis")
                            )
                        }
                    }

                    if (showRecentShelf) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .widthIn(max = 680.dp)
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
    showDarkInkHalo: Boolean,
    isFullBlackVariant: Boolean,
    isCompactHeight: Boolean,
    isFullScreenShowcase: Boolean,
    onAspectRatioLoaded: (Float) -> Unit
) {
    val minBoxHeight = when {
        isFullScreenShowcase && isCompactHeight -> 64.dp
        isFullScreenShowcase -> 84.dp
        isCompactHeight -> 54.dp
        else -> 74.dp
    }
    val maxBoxHeight = when {
        isFullScreenShowcase && isCompactHeight -> 84.dp
        isFullScreenShowcase -> 106.dp
        isCompactHeight -> 76.dp
        else -> 98.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minBoxHeight, max = maxBoxHeight),
        contentAlignment = Alignment.Center
    ) {
        if (activeLogoReq != null) {
            Box(
                modifier = Modifier
                    .then(
                        if (showDarkInkHalo) {
                            Modifier.drawBehind {
                                if (size.width > 1f && size.height > 1f) {
                                    val stretchX = (size.width / size.height).coerceIn(1f, 5.5f)
                                    val baseRadius = size.height * 0.72f
                                    val coreWhiteAlpha = if (isFullBlackVariant) 0.44f else 0.24f
                                    val midWhiteAlpha = if (isFullBlackVariant) 0.22f else 0.11f
                                    val accentAlpha = if (isFullBlackVariant) 0.18f else 0.10f
                                    scale(scaleX = stretchX, scaleY = 1f, pivot = center) {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                0.00f to Color.White.copy(alpha = coreWhiteAlpha),
                                                0.45f to Color.White.copy(alpha = midWhiteAlpha),
                                                0.76f to active.accent.copy(alpha = accentAlpha),
                                                1.00f to Color.Transparent,
                                                center = Offset(center.x, center.y),
                                                radius = baseRadius
                                            ),
                                            radius = baseRadius,
                                            center = center
                                        )
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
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
        } else {
            Text(
                text = active.title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontSize = when {
                        isFullScreenShowcase && !isCompactHeight -> 40.sp
                        isCompactHeight -> 28.sp
                        else -> 36.sp
                    },
                    lineHeight = when {
                        isFullScreenShowcase && !isCompactHeight -> 44.sp
                        isCompactHeight -> 32.sp
                        else -> 40.sp
                    },
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                ),
                color = LauncherColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("console_details_title")
            )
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
