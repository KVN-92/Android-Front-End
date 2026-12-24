package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Multi-disc selector dialog shown when launching a grouped multi-disc ROM set.
 */
@Composable
fun DiscPickerDialog(
    game: GameItem,
    discs: List<DiscEntry>,
    onSelectDisc: (DiscEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(LauncherColors.GlassSurfaceStrong)
                .border(1.5.dp, style.primaryAccent.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                .clickable(onClick = {})
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Select Disc", style = MaterialTheme.typography.titleMedium, color = style.primaryAccent)
                    Text(game.displayTitle, style = MaterialTheme.typography.bodySmall, color = LauncherColors.TextSecondary)
                }
                ControllerGlyph(button = "B", actionLabel = "Cancel", tint = style.primaryAccent)
            }

            discs.forEach { disc ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LauncherColors.GlassSurface)
                        .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectDisc(disc) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = style.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = disc.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = LauncherColors.TextPrimary
                    )
                }
            }
        }
    }
}
