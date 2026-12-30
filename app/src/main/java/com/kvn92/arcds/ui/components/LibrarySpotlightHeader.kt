package com.kvn92.arcds.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import coil.compose.AsyncImage
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.LibraryFilterOption
import com.kvn92.arcds.data.model.LibrarySortOption
import com.kvn92.arcds.data.model.RaHashVerificationStatus
import com.kvn92.arcds.data.model.RomRaVerificationResult
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import java.util.Locale

/**
 * Compact collector spotlight banner above the 4x3 detail grid showing the active deck emblem,
 * focused game's Clear Logo / title, aligned metadata line, Sort/Filter controls, and page count.
 * Reserves top-right space so it never collides with WhisperSystemVitals.
 */
@Composable
fun LibrarySpotlightHeader(
    deckShortLabel: String,
    consoleIdForEmblem: String?,
    accentColor: Color,
    secondaryAccent: Color,
    focusedGame: GameItem?,
    focusedAppTitle: String?,
    focusedDiscCount: Int,
    sortOption: LibrarySortOption,
    filterOption: LibraryFilterOption,
    displayPage: Int,
    totalPages: Int,
    onBack: () -> Unit,
    onCycleSort: () -> Unit,
    onCycleFilter: () -> Unit,
    focusedGameVerification: RomRaVerificationResult? = null,
    onOpenSupportedFiles: (String) -> Unit = {},
    statusTextOverride: String? = null,
    trailingControls: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val debugStyle = LocalPageDebugStyle.current
    val headerShape = RoundedCornerShape((debugStyle.cornerRadiusDp ?: 12f).coerceIn(0f, 36f).dp)
    val headerBorderDp = (debugStyle.borderWidthDp ?: 1f).coerceIn(0f, 5f).dp
    val spacingMul = (debugStyle.spacingScale ?: 1f).coerceIn(0.6f, 1.8f)
    val topBarMinHeight = debugStyle.topBarHeightDp?.coerceIn(32f, 120f)?.dp
    val spotlightTitle = focusedGame?.displayTitle ?: focusedAppTitle ?: deckShortLabel
    val metadataLine = focusedGame?.let { buildSpotlightMetaLine(it, focusedDiscCount, statusTextOverride) }
        ?: if (focusedAppTitle != null) "Android Shortcut" else "Empty View"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (topBarMinHeight != null) Modifier.heightIn(min = topBarMinHeight) else Modifier)
            .clip(headerShape)
            .background(theme.glassSurface.copy(alpha = 0.86f))
            .border(headerBorderDp, accentColor.copy(alpha = 0.34f), headerShape)
            .padding(horizontal = (10f * spacingMul).dp, vertical = (6f * spacingMul).dp),
        horizontalArrangement = Arrangement.spacedBy((10f * spacingMul).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Clickable Deck Emblem Plate (acts as Back button on touch)
        Row(
            modifier = Modifier
                .clip(ConsolePlateShapes.Control)
                .background(Color.Black.copy(alpha = 0.48f))
                .border(1.dp, accentColor.copy(alpha = 0.56f), ConsolePlateShapes.Control)
                .consoleClickable(onClick = onBack)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (consoleIdForEmblem != null) {
                ConsoleHardwareEmblem(
                    consoleId = consoleIdForEmblem,
                    primaryAccent = accentColor,
                    secondaryAccent = secondaryAccent,
                    strokeAlpha = 0.90f,
                    modifier = Modifier.size(width = 24.dp, height = 18.dp)
                )
            }
            Text(
                text = deckShortLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                maxLines = 1
            )
        }

        // Focused Clear Logo / Title + Collector HUD metadata line
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            if (!focusedGame?.clearLogoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = focusedGame?.clearLogoUrl,
                    contentDescription = spotlightTitle,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .height(24.dp)
                        .widthIn(max = 175.dp)
                )
            } else {
                Text(
                    text = spotlightTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = metadataLine,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Compact Verification + Sort / Filter / Page counter controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (trailingControls != null) {
                trailingControls()
            } else {
                if (focusedGame != null && focusedGameVerification != null) {
                    when (focusedGameVerification.status) {
                        RaHashVerificationStatus.VERIFIED -> {
                            Row(
                                modifier = Modifier
                                    .clip(ConsolePlateShapes.Chip)
                                    .background(LauncherColors.StatusGreen.copy(alpha = 0.18f))
                                    .border(0.9.dp, LauncherColors.StatusGreen.copy(alpha = 0.72f), ConsolePlateShapes.Chip)
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "RA Verified",
                                    tint = LauncherColors.StatusGreen,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "RA Verified",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = LauncherColors.StatusGreen,
                                    maxLines = 1
                                )
                            }
                        }
                        RaHashVerificationStatus.MISMATCH -> {
                            val url = focusedGameVerification.supportedFilesUrl
                            Row(
                                modifier = Modifier
                                    .clip(ConsolePlateShapes.Chip)
                                    .background(LauncherColors.AccentAmber.copy(alpha = 0.18f))
                                    .border(0.9.dp, LauncherColors.AccentAmber.copy(alpha = 0.75f), ConsolePlateShapes.Chip)
                                    .then(
                                        if (!url.isNullOrBlank()) {
                                            Modifier.consoleClickable { onOpenSupportedFiles(url) }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Hash Mismatch",
                                    tint = LauncherColors.AccentAmber,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = if (!url.isNullOrBlank()) "Hash Mismatch • Files" else "Hash Mismatch",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = LauncherColors.AccentAmber,
                                    maxLines = 1
                                )
                                if (!url.isNullOrBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = "Supported Game Files",
                                        tint = LauncherColors.AccentAmber,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                        RaHashVerificationStatus.SET_MATCHED_BY_TITLE -> {
                            SpotlightControlChip(
                                text = "RA Set",
                                tint = LauncherColors.AccentAmber,
                                onClick = {}
                            )
                        }
                        else -> Unit
                    }
                }
                SpotlightControlChip(
                    text = sortOption.label,
                    tint = accentColor,
                    onClick = onCycleSort
                )
                SpotlightControlChip(
                    text = filterOption.label,
                    tint = if (filterOption == LibraryFilterOption.ALL) LauncherColors.TextSecondary else LauncherColors.AccentAmber,
                    onClick = onCycleFilter
                )
            }
            if (totalPages > 1) {
                Text(
                    text = String.format(Locale.US, "%02d / %02d", displayPage + 1, totalPages),
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextPrimary.copy(alpha = 0.85f),
                    maxLines = 1,
                    modifier = Modifier.padding(start = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun SpotlightControlChip(
    text: String,
    tint: Color,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    Box(
        modifier = Modifier
            .clip(ConsolePlateShapes.Chip)
            .background(theme.surfaceVariant.copy(alpha = 0.88f))
            .border(0.8.dp, tint.copy(alpha = 0.50f), ConsolePlateShapes.Chip)
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = tint,
            maxLines = 1
        )
    }
}

private fun buildSpotlightMetaLine(
    game: GameItem,
    discCount: Int,
    statusTextOverride: String? = null
): String = buildList {
    game.releaseYear?.takeIf { it > 0 }?.let { add(it.toString()) }
    game.developer?.takeIf { it.isNotBlank() }?.let { add(it) }
        ?: game.publisher?.takeIf { it.isNotBlank() }?.let { add(it) }
    game.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
    if (game.playTimeMinutes > 0) {
        val h = game.playTimeMinutes / 60
        val m = game.playTimeMinutes % 60
        add(if (h > 0) "${h}h ${m}m" else "${m}m")
    }
    game.rating?.takeIf { it > 0f }?.let { add(String.format(Locale.US, "★ %.1f", it)) }
    if (game.playStatusEnum != GamePlayStatus.NONE) {
        add(game.playStatusEnum.label)
    }
    if (discCount >= 2) {
        add("$discCount Discs")
    }
    if (!statusTextOverride.isNullOrBlank()) {
        add(statusTextOverride)
    } else if (game.isStorageOffline) {
        add("SD Offline")
    } else if (game.romUri?.startsWith("romm://") == true) {
        add("Cloud")
    }
}.joinToString(" • ").ifBlank { statusTextOverride ?: "Ready to Play" }
