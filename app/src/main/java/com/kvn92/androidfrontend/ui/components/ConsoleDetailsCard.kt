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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.BuiltInLibraryFolderKind
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Immutable showcase model shared between Single Screen Mode (Right Details Panel) and
 * Dual Screen Mode (Screen 2 Companion Showcase) for both Library and RomM landing decks.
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
    val accent: Color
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

/**
 * Frameless OLED Console Details showcase (zero outer box or border):
 * - Centered Console Logo (or bold centered display title fallback).
 * - Centered dot-separated metadata text line (`Manufacturer • Release Year • Game Total`, no pills).
 * - Left-aligned Console Synopsis underneath for effortless paragraph reading.
 * - Optional compact Recent Plays shelf tucked below when recent games exist.
 */
@Composable
fun ConsoleDetailsCard(
    data: ConsoleDetailsCardData,
    reduceMotion: Boolean,
    recentGames: List<GameItem> = emptyList(),
    onLaunchRecentGame: ((GameItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    BoxWithConstraints(
        modifier = modifier.testTag("console_details_card")
    ) {
        val isCompactHeight = maxHeight < 340.dp
        val horizontalPadding = if (isCompactHeight) 10.dp else 20.dp
        val verticalPadding = if (isCompactHeight) 8.dp else 16.dp
        val showRecentShelf = recentGames.isNotEmpty() && onLaunchRecentGame != null && maxHeight >= 290.dp

        AnimatedContent(
            targetState = data,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                    (fadeIn(tween(260, easing = easing)) + slideInVertically(tween(260, easing = easing)) { it / 16 })
                        .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 20 })
                }
            },
            contentKey = { Triple(it.id, it.gameCount, it.title) },
            label = "consoleDetailsFramelessTransition",
            modifier = Modifier.fillMaxSize()
        ) { active ->
            val bundledConsoleLogoRes = remember(active.consoleId) {
                ConsoleBundledArtwork.logoRes(active.consoleId)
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
                        .size(640, 220)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
            }
            val defaultAr = if (isFolderWordmark) 7.5f else 4.0f
            val (rawW, rawH) = CoverFlowLogoSizing.computeBoxDp(
                aspectRatio = loadedAspectRatio ?: defaultAr,
                isFolderWordmark = isFolderWordmark
            )
            val logoScale = if (isCompactHeight) 0.96f else 1.22f
            val logoWidth = (rawW * logoScale).coerceAtMost(320f).dp
            val logoHeight = (rawH * logoScale).coerceIn(28f, if (isCompactHeight) 56f else 72.dp.value).dp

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
                    0.50f to active.accent.copy(alpha = 0.48f),
                    0.75f to Color.White.copy(alpha = 0.14f),
                    1.0f to Color.Transparent
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 16.dp)
            ) {
                // Centered Console Header: Logo (or centered display title) + centered dot-separated metadata line
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(
                                min = if (isCompactHeight) 44.dp else 60.dp,
                                max = if (isCompactHeight) 62.dp else 80.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (activeLogoReq != null) {
                            AsyncImage(
                                model = activeLogoReq,
                                contentDescription = active.title,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.Center,
                                onSuccess = { state ->
                                    val s = state.painter.intrinsicSize
                                    if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                                        loadedAspectRatio = s.width / s.height
                                    }
                                },
                                modifier = Modifier
                                    .size(width = logoWidth, height = logoHeight)
                                    .testTag("console_details_logo")
                            )
                        } else {
                            Text(
                                text = active.title,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = if (isCompactHeight) 25.sp else 34.sp,
                                    lineHeight = if (isCompactHeight) 29.sp else 38.sp,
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

                    // Clean centered dot-separated metadata text line (Manufacturer • Release Year • Game Total)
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

                    // Subtle editorial fade hairline separating centered header from left-aligned synopsis
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(1.dp)
                            .background(accentDividerBrush)
                    )
                }

                // Left-Aligned Full Console Synopsis (scrolls gracefully only on tiny viewports)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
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

                // Optional Compact Recent Plays Shelf (tucked neatly below synopsis when available)
                if (showRecentShelf) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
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
