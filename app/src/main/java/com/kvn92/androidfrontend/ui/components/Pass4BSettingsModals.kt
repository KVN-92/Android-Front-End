package com.kvn92.androidfrontend.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
import com.kvn92.androidfrontend.data.model.SaveFolderEntry
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

@Composable
fun ScraperQueueModal(
    queueState: BulkScrapeQueueState,
    cacheLabel: String,
    onStartQueue: (ScrapeQueueMode) -> Unit,
    onCancelQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    ConsoleModalFrame(
        title = "Artwork Scrape Queue",
        subtitle = "Downloads box art, hero banners, snaps, and clear logos. Custom picked art is never overwritten.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConsoleActionPillButton(
                    label = "Close",
                    accentColor = accent,
                    onClick = onDismiss
                )
                if (queueState.isRunning) {
                    ConsoleActionPillButton(
                        label = "Cancel Queue",
                        accentColor = accent,
                        danger = true,
                        onClick = onCancelQueue
                    )
                } else {
                    ConsoleActionPillButton(
                        label = "Refresh All",
                        accentColor = accent,
                        onClick = { onStartQueue(ScrapeQueueMode.REFRESH_ALL) }
                    )
                    ConsoleActionPillButton(
                        label = "Missing Only",
                        accentColor = accent,
                        primary = true,
                        onClick = { onStartQueue(ScrapeQueueMode.MISSING_ONLY) }
                    )
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(theme.backgroundElevated)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Offline Art Cache",
                    style = MaterialTheme.typography.labelMedium,
                    color = LauncherColors.TextSecondary
                )
                Text(
                    text = cacheLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = CollectorHudMonoFontFamily
                    ),
                    color = accent
                )
            }
        }
        if (queueState.isRunning || queueState.total > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ConsoleSegmentedBar(
                    progress = queueState.progressFraction,
                    accentColor = accent,
                    segments = 18,
                    height = 9.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = queueState.statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextPrimary
                )
                if (!queueState.isRunning && queueState.total > 0) {
                    Text(
                        text = "Updated ${queueState.updated} • Custom kept ${queueState.skippedCustom} • Failed ${queueState.failed}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily
                        ),
                        color = LauncherColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun SaveFoldersModal(
    folders: List<SaveFolderEntry>,
    bundleWithBackup: Boolean,
    statusText: String,
    onAddFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onToggleBundleBackup: () -> Unit,
    onExportSnapshot: () -> Unit,
    onRestoreSnapshot: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    ConsoleModalFrame(
        title = "Emulator Save Folders",
        subtitle = "Register save directories (RetroArch/saves, DuckStation memcards) for timestamped ZIP snapshots.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 520.dp,
        maxHeight = 430.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConsoleActionPillButton(
                        label = "Export ZIP",
                        accentColor = accent,
                        onClick = onExportSnapshot
                    )
                    ConsoleActionPillButton(
                        label = "Restore ZIP",
                        accentColor = accent,
                        onClick = onRestoreSnapshot
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConsoleActionPillButton(
                        label = "Close",
                        accentColor = accent,
                        onClick = onDismiss
                    )
                    ConsoleActionPillButton(
                        label = "+ Add Folder",
                        accentColor = accent,
                        primary = true,
                        onClick = onAddFolder
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (statusText.isNotBlank()) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            if (folders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.surfaceVariant)
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "No save folders registered yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextMuted
                    )
                }
            } else {
                folders.forEach { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(theme.backgroundElevated)
                            .border(1.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = StorageUriUtils.friendlyFolderName(folder.treeUri),
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ConsoleActionPillButton(
                            label = "Remove",
                            accentColor = accent,
                            danger = true,
                            onClick = { onRemoveFolder(folder.id) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                    .consoleClickable(onClick = onToggleBundleBackup)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Include launcher backup JSON inside ZIP",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                ConsoleMechanicalSwitch(
                    checked = bundleWithBackup,
                    accentColor = accent
                )
            }
        }
    }
}

@Composable
fun CustomWallpaperModal(
    currentWallpaperUri: String?,
    onPickImage: () -> Unit,
    onClearWallpaper: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    ConsoleModalFrame(
        title = "Custom Fallback Wallpaper",
        subtitle = "Shown softly behind Library whenever a focused item has no hero artwork of its own.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!currentWallpaperUri.isNullOrBlank()) {
                    ConsoleActionPillButton(
                        label = "Clear",
                        accentColor = accent,
                        danger = true,
                        onClick = onClearWallpaper
                    )
                }
                ConsoleActionPillButton(
                    label = "Close",
                    accentColor = accent,
                    onClick = onDismiss
                )
                ConsoleActionPillButton(
                    label = "Pick Image",
                    accentColor = accent,
                    primary = true,
                    onClick = onPickImage
                )
            }
        }
    ) {
        if (!currentWallpaperUri.isNullOrBlank()) {
            AsyncImage(
                model = currentWallpaperUri,
                contentDescription = "Fallback wallpaper preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Using active console theme canvas.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
            }
        }
    }
}
