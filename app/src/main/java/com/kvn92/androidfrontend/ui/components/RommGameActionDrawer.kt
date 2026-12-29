package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

/**
 * Right-side Options Drawer for RomM cloud games (opened via X).
 * Rows match RommViewModel.activateActionMenuRow (0..3) deterministically.
 */
@Composable
fun RommGameActionDrawer(
    game: GameItem,
    queueItem: DownloadQueueItem?,
    isInstalledLocally: Boolean,
    isBatchMode: Boolean,
    selectedBatchCount: Int,
    focusedIndex: Int,
    onActivateRow: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val shape = RoundedCornerShape(22.dp)

    val primaryMeta: Triple<ImageVector, String, String> = when {
        queueItem != null && (queueItem.status == DownloadQueueStatus.DOWNLOADING || queueItem.status == DownloadQueueStatus.QUEUED) ->
            Triple(Icons.Rounded.Pause, "Pause Download", "Pause active RomM transfer in queue")
        queueItem != null && queueItem.status == DownloadQueueStatus.PAUSED ->
            Triple(Icons.Rounded.PlayArrow, "Resume Download", "Continue queued ROM transfer")
        isInstalledLocally || queueItem?.status == DownloadQueueStatus.COMPLETED ->
            Triple(Icons.Rounded.PlayArrow, "Play Installed ROM", "Launch directly from your local Library")
        else ->
            Triple(Icons.Rounded.CloudDownload, "Download ROM", "Queue this title from your RomM server")
    }

    val batchMeta: Triple<ImageVector, String, String> = if (isBatchMode && selectedBatchCount > 0) {
        Triple(Icons.Rounded.Download, "Download $selectedBatchCount Selected", "Queue all selected RomM games")
    } else {
        Triple(
            Icons.Rounded.Checklist,
            if (isBatchMode) "Exit Batch Multi-Select" else "Batch Multi-Select",
            if (isBatchMode) "Return to single-game browsing" else "Select multiple ROMs to download together"
        )
    }

    val rows = listOf(
        primaryMeta,
        batchMeta,
        Triple(Icons.Rounded.CloudSync, "Sync RomM Catalog", "Refresh platforms, metadata, and availability"),
        Triple(Icons.Rounded.Download, "Open Downloads Queue", "Jump to active downloads and transfers")
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(14.dp)
            .testTag("romm_game_action_drawer_scrim"),
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.42f)
                .widthIn(min = 280.dp, max = 380.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (isOled) {
                            listOf(Color(0xFF060A12), Color(0xFF0B1220))
                        } else {
                            listOf(
                                theme.glassSurfaceStrong.copy(alpha = 0.97f),
                                theme.glassSurface.copy(alpha = 0.94f)
                            )
                        }
                    )
                )
                .border(1.2.dp, accent.copy(alpha = 0.45f), shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(16.dp)
                .testTag("romm_game_action_drawer"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ROMM OPTIONS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        ),
                        color = accent
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("romm_action_drawer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close RomM options",
                        tint = LauncherColors.TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            rows.forEachIndexed { index, (icon, label, subtitle) ->
                val isFocused = index == focusedIndex
                val rowShape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(rowShape)
                        .background(
                            if (isFocused) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = if (isFocused) 1.5.dp else 1.dp,
                            color = if (isFocused) accent else Color.White.copy(alpha = 0.09f),
                            shape = rowShape
                        )
                        .clickable { onActivateRow(index) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("romm_action_row_$index"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (isFocused) Color.White else accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "A", actionLabel = "Select", tint = accent, scale = 0.84f)
                ControllerGlyph(button = "B", actionLabel = "Close", tint = accent, scale = 0.84f)
            }
        }
    }
}
