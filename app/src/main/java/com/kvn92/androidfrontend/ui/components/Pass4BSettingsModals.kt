package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
import com.kvn92.androidfrontend.data.model.SaveFolderEntry
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.ui.theme.LauncherColors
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Artwork Scrape Queue") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Downloads box art, hero banners, screenshots, and clear logos (SteamGridDB key optional). User-picked custom art is never overwritten.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextSecondary
                )
                Text(
                    text = "Cache: $cacheLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                if (queueState.isRunning || queueState.total > 0) {
                    LinearProgressIndicator(
                        progress = { queueState.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = accent,
                        trackColor = LauncherColors.SurfaceVariant
                    )
                    Text(
                        text = queueState.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextPrimary
                    )
                    if (!queueState.isRunning && queueState.total > 0) {
                        Text(
                            text = "Updated ${queueState.updated} • Custom kept ${queueState.skippedCustom} • Failed ${queueState.failed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextMuted
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (queueState.isRunning) {
                TextButton(onClick = onCancelQueue) {
                    Text("Cancel Queue", color = LauncherColors.StatusRed)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onStartQueue(ScrapeQueueMode.REFRESH_ALL) }) {
                        Text("Refresh All")
                    }
                    TextButton(onClick = { onStartQueue(ScrapeQueueMode.MISSING_ONLY) }) {
                        Text("Missing Only")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Emulator Save Folders") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Register SAF save folders (e.g., RetroArch/saves, DuckStation memcards) to pack into timestamped ZIP snapshots.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextSecondary
                )
                if (statusText.isNotBlank()) {
                    Text(statusText, style = MaterialTheme.typography.labelSmall, color = accent)
                }
                if (folders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LauncherColors.SurfaceVariant)
                            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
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
                                .background(LauncherColors.BackgroundElevated)
                                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(9.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(folder.treeUri, style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { onRemoveFolder(folder.id) }) {
                                Text("Remove", style = MaterialTheme.typography.labelSmall, color = LauncherColors.StatusRed)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleBundleBackup)
                ) {
                    Checkbox(checked = bundleWithBackup, onCheckedChange = { onToggleBundleBackup() })
                    Text("Include launcher_backup.json inside ZIP", style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = onExportSnapshot) { Text("Export ZIP") }
                    TextButton(onClick = onRestoreSnapshot) { Text("Restore ZIP") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAddFolder) { Text("+ Add Folder") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun CustomWallpaperModal(
    currentWallpaperUri: String?,
    onPickImage: () -> Unit,
    onClearWallpaper: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Fallback Wallpaper") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Displayed softly behind Home and Library whenever a focused item has no hero artwork of its own.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextSecondary
                )
                if (!currentWallpaperUri.isNullOrBlank()) {
                    AsyncImage(
                        model = currentWallpaperUri,
                        contentDescription = "Fallback wallpaper preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
                    )
                } else {
                    Text(
                        text = "No custom wallpaper selected (using active theme canvas).",
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextMuted
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onPickImage) { Text("Pick Image") }
        },
        dismissButton = {
            Row {
                if (!currentWallpaperUri.isNullOrBlank()) {
                    TextButton(onClick = onClearWallpaper) {
                        Text("Clear", color = LauncherColors.StatusRed)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
