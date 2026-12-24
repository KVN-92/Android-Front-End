package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.ui.components.AlphabetFastScrollBar
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.RommUiState

@Composable
fun RommScreen(
    uiState: RommUiState,
    onSyncClick: () -> Unit,
    onGameClick: (Int) -> Unit,
    onSelectSystemFilter: (String?) -> Unit = {},
    onToggleBatchMode: () -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onDownloadSelectedBatch: () -> Unit = {},
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    KeepListItemVisible(state = listState, focusedIndex = uiState.focusedIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = if (uiState.alphabetBar.visible) 6.dp else 16.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StylizedPageTitle(
            title = "RomM",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.cloudGames.isNotEmpty() || uiState.isBatchMode) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (uiState.isBatchMode) accent.copy(alpha = 0.24f)
                                    else LauncherColors.SurfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (uiState.isBatchMode) accent else LauncherColors.GlassBorder,
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable(onClick = onToggleBatchMode)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Checklist,
                                null,
                                tint = if (uiState.isBatchMode) accent else LauncherColors.TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (uiState.isBatchMode) "Done" else "Select",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.isBatchMode) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                            )
                        }
                    }
                    if (uiState.isConfigured) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent.copy(alpha = 0.20f))
                                .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                .clickable(onClick = onSyncClick)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    color = accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else {
                                Icon(Icons.Rounded.CloudSync, null, tint = accent, modifier = Modifier.size(14.dp))
                            }
                            Text(
                                text = if (uiState.isSyncing) "Syncing..." else "Sync",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextPrimary
                            )
                        }
                        ControllerGlyph(button = "Y", actionLabel = "Sync", tint = accent)
                    }
                    val dlLabel = if (uiState.activeQueueCount > 0) {
                        "Downloads (${uiState.activeQueueCount})"
                    } else {
                        "Downloads"
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan.copy(alpha = 0.18f)
                                else LauncherColors.SurfaceVariant
                            )
                            .border(
                                1.dp,
                                if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan.copy(alpha = 0.65f)
                                else LauncherColors.GlassBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable(onClick = onOpenDownloads)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            null,
                            tint = if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            dlLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.activeQueueCount > 0) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                        )
                    }
                }
            }
        )

        // Live download banner from persisted queue manager
        val activeItem = uiState.activeDownloadItem
        if (activeItem != null) {
            val waitingCount = (uiState.activeQueueCount - 1).coerceAtLeast(0)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenDownloads)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = buildString {
                            append("Downloading ${activeItem.title}")
                            if (waitingCount > 0) append(" (+$waitingCount queued)")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(activeItem.progressFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                LinearProgressIndicator(
                    progress = { activeItem.progressFraction.coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = LauncherColors.SurfaceHighlight,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Server Summary Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LauncherColors.GlassSurface)
                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (uiState.isConfigured) uiState.serverUrl else "Server not configured",
                    style = MaterialTheme.typography.titleSmall,
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = uiState.statusMessage.ifBlank {
                        if (uiState.isConfigured) {
                            "${uiState.platformCount} systems • ${uiState.totalCloudCount} cloud ROMs • ${uiState.localGamesCount} local"
                        } else {
                            "Connect your self-hosted RomM URL and read-only Client API Token in Settings."
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!uiState.isConfigured) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent, RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Settings, null, tint = accent, modifier = Modifier.size(14.dp))
                    Text("Configure", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                }
            }
        }

        // System Filter Chips (LB / RB to cycle)
        if (uiState.systemFilters.size >= 2) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(uiState.systemFilters, key = { it.consoleId ?: "__all__" }) { opt ->
                    val selected = opt.consoleId == uiState.selectedConsoleId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) accent.copy(alpha = 0.24f) else LauncherColors.GlassSurface)
                            .border(
                                1.dp,
                                if (selected) accent else LauncherColors.GlassBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { onSelectSystemFilter(opt.consoleId) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${opt.label} (${opt.count})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Compact Batch Download Bar
        if (uiState.isBatchMode) {
            val allVisibleSelected = uiState.cloudGames.isNotEmpty() &&
                uiState.cloudGames.all { it.id in uiState.selectedGameIds }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.selectedGameIds.size} selected",
                    style = MaterialTheme.typography.labelMedium,
                    color = LauncherColors.TextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (allVisibleSelected) "Clear Visible" else "Select All",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onToggleSelectAll)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (uiState.selectedGameIds.isNotEmpty()) accent.copy(alpha = 0.28f)
                                else LauncherColors.SurfaceVariant
                            )
                            .border(
                                1.dp,
                                if (uiState.selectedGameIds.isNotEmpty()) accent else LauncherColors.GlassBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable(enabled = uiState.selectedGameIds.isNotEmpty(), onClick = onDownloadSelectedBatch)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudDownload, null, tint = LauncherColors.TextPrimary, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Download (${uiState.selectedGameIds.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextPrimary
                        )
                    }
                }
            }
        }

        if (uiState.cloudGames.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        uiState.totalCloudCount > 0 -> "No cloud ROMs match this system filter."
                        uiState.isConfigured -> "No cloud ROMs synced yet. Press Sync (or Y) to pull your RomM library."
                        else -> "Set up RomM in Settings to browse and download your cloud ROMs here."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(uiState.cloudGames) { index, game ->
                        val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
                        val isSelected = game.id in uiState.selectedGameIds
                        val queueItem = uiState.queueStatusesByGameId[game.id]
                        FocusFrame(
                            focused = index == uiState.focusedIndex,
                            onClick = { onGameClick(index) },
                            cornerRadius = 11.dp,
                            accentColor = if (isSelected) LauncherColors.StatusGreen else style.primaryAccent,
                            surfaceColor = LauncherColors.GlassSurface,
                            focusedScale = 1.012f
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = game.displayTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(style.monogram, game.releaseYear?.toString(), "CLOUD").joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = style.primaryAccent
                                    )
                                }
                                if (uiState.isBatchMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = if (isSelected) LauncherColors.StatusGreen else LauncherColors.TextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    val (statusLabel, statusTint) = when (queueItem?.status) {
                                        DownloadQueueStatus.DOWNLOADING ->
                                            "${(queueItem.progressFraction * 100).toInt()}%" to accent
                                        DownloadQueueStatus.QUEUED -> "Queued" to LauncherColors.TextSecondary
                                        DownloadQueueStatus.PAUSED -> "Paused" to LauncherColors.AccentAmber
                                        DownloadQueueStatus.FAILED -> "Retry" to LauncherColors.AccentAmber
                                        DownloadQueueStatus.COMPLETED -> "Saved" to LauncherColors.StatusGreen
                                        else -> "Download" to LauncherColors.FocusCyan
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.CloudDownload, null, tint = statusTint, modifier = Modifier.size(16.dp))
                                        Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusTint)
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.alphabetBar.visible) {
                    AlphabetFastScrollBar(
                        state = uiState.alphabetBar,
                        accentColor = accent,
                        onSelectBucket = onSelectAlphabetBucket,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }
        }
    }
}
