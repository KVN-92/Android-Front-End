package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle

/**
 * Clean seamless dark card shared by console platforms and library folders:
 * single vertical-tinted frame with smooth rounded corners, centered silhouette or photo,
 * bare short-name/logo top-left, bare count top-right, and title + metadata bottom-left.
 */
@Composable
fun ConsoleFolderCard(
    console: ConsoleInfo,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileHeight: Dp = 138.dp,
    stageHeight: Dp = 96.dp,
    footerHeight: Dp = 42.dp
) {
    val style = ConsolePlatformPalette.forConsoleId(console.id)
    val subtitle = if (console.releaseYear > 0) {
        "${console.manufacturer} • ${console.releaseYear}"
    } else {
        console.manufacturer
    }
    SeamlessDeckCard(
        title = console.name,
        subtitle = subtitle,
        shortLabel = console.shortName,
        logoUrl = console.logoUrl,
        photoUrl = console.photoUrl,
        count = console.gameCount,
        consoleId = console.id,
        silhouette = null,
        style = style,
        focused = focused,
        onClick = onClick,
        tileHeight = tileHeight,
        modifier = modifier
    )
}

/**
 * Unified folder card for the Library landing grid: uses the same clean seamless dark
 * template for `All`, `Recent`, `Favourites`, Custom Collections, and Consoles.
 */
@Composable
fun LibraryDeckFolderCard(
    item: LibraryDeckItem,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileHeight: Dp = 138.dp,
    stageHeight: Dp = 96.dp,
    footerHeight: Dp = 42.dp
) {
    when (item) {
        is LibraryDeckItem.ConsoleDeck -> {
            ConsoleFolderCard(
                console = item.console,
                focused = focused,
                onClick = onClick,
                modifier = modifier,
                tileHeight = tileHeight,
                stageHeight = stageHeight,
                footerHeight = footerHeight
            )
        }
        is LibraryDeckItem.BuiltInFolder -> {
            val style = ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
            SeamlessDeckCard(
                title = item.kind.title,
                subtitle = item.kind.subtitle,
                shortLabel = item.kind.badgeText,
                logoUrl = null,
                photoUrl = null,
                count = item.gameCount,
                consoleId = null,
                silhouette = item.kind.silhouette,
                style = style,
                focused = focused,
                onClick = onClick,
                tileHeight = tileHeight,
                modifier = modifier
            )
        }
        is LibraryDeckItem.CustomCollectionFolder -> {
            val style = ConsolePlatformPalette.forConsoleId("folder_collection")
            SeamlessDeckCard(
                title = item.collection.name,
                subtitle = "Custom Collection",
                shortLabel = "LIST",
                logoUrl = null,
                photoUrl = null,
                count = item.gameCount,
                consoleId = null,
                silhouette = ConsoleHardwareSilhouette.COLLECTION_BINDER,
                style = style,
                focused = focused,
                onClick = onClick,
                tileHeight = tileHeight,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun SeamlessDeckCard(
    title: String,
    subtitle: String,
    shortLabel: String,
    logoUrl: String?,
    photoUrl: String?,
    count: Int,
    consoleId: String?,
    silhouette: ConsoleHardwareSilhouette?,
    style: PlatformVisualStyle,
    focused: Boolean,
    onClick: () -> Unit,
    tileHeight: Dp,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current

    CompositionLocalProvider(LocalPlatformStyle provides style) {
        FocusFrame(
            focused = focused,
            onClick = onClick,
            modifier = modifier,
            cornerRadius = 14.dp,
            accentColor = style.primaryAccent,
            surfaceColor = theme.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(tileHeight)
                    .background(
                        Brush.verticalGradient(
                            0.0f to style.primaryAccent.copy(alpha = if (focused) 0.24f else 0.14f),
                            0.55f to theme.surfaceVariant.copy(alpha = 0.88f),
                            1.0f to theme.backgroundElevated.copy(alpha = 0.96f)
                        )
                    )
            ) {
                if (!photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.35f),
                                    0.45f to Color.Black.copy(alpha = 0.18f),
                                    1.0f to Color.Black.copy(alpha = 0.82f)
                                )
                            )
                    )
                } else {
                    val bundledArtRes = ConsoleBundledArtwork.hardwareArtRes(consoleId)
                    if (bundledArtRes != null) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = bundledArtRes),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(bottom = 18.dp, start = 14.dp, end = 14.dp)
                                .size(width = 110.dp, height = (tileHeight * 0.52f).coerceIn(48.dp, 82.dp))
                        )
                    } else {
                        val emblemModifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 18.dp)
                            .size(width = 86.dp, height = (tileHeight * 0.44f).coerceIn(42.dp, 68.dp))
                        if (consoleId != null) {
                            ConsoleHardwareEmblem(
                                consoleId = consoleId,
                                primaryAccent = style.primaryAccent,
                                secondaryAccent = style.secondaryAccent,
                                strokeAlpha = if (focused) 0.96f else 0.72f,
                                modifier = emblemModifier
                            )
                        } else if (silhouette != null) {
                            ConsoleSilhouetteEmblem(
                                silhouette = silhouette,
                                primaryAccent = style.primaryAccent,
                                secondaryAccent = style.secondaryAccent,
                                strokeAlpha = if (focused) 0.96f else 0.72f,
                                modifier = emblemModifier
                            )
                        }
                    }
                }

                // Top-left bare short-name or logo (no pill/box)
                val bundledLogoRes = ConsoleBundledArtwork.logoRes(consoleId)
                if (!logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = logoUrl,
                        contentDescription = shortLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 10.dp)
                            .height(14.dp)
                            .widthIn(max = 52.dp)
                    )
                } else if (bundledLogoRes != null) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = bundledLogoRes),
                        contentDescription = shortLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 10.dp)
                            .height(14.dp)
                            .widthIn(max = 60.dp)
                    )
                } else {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = style.primaryAccent.copy(alpha = if (focused) 1f else 0.86f),
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 10.dp)
                    )
                }

                // Top-right bare count (no pill/box)
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextPrimary.copy(alpha = if (focused) 0.96f else 0.74f),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 12.dp, top = 10.dp)
                )

                // Bottom-left Title + concise metadata
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp
                        ),
                        color = LauncherColors.TextSecondary.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
