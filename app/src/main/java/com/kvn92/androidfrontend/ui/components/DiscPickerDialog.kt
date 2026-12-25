package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import java.util.Locale

/**
 * Controller-operable multi-disc selector dialog shown when launching a grouped multi-disc ROM set.
 */
@Composable
fun DiscPickerDialog(
    game: GameItem,
    discs: List<DiscEntry>,
    onSelectDisc: (DiscEntry) -> Unit,
    onDismiss: () -> Unit,
    focusedIndex: Int = 0
) {
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
    val listState = rememberLazyListState()
    KeepListItemVisible(state = listState, focusedIndex = focusedIndex)

    ConsoleModalFrame(
        title = "Select Disc",
        subtitle = game.displayTitle,
        accentColor = style.primaryAccent,
        onDismiss = onDismiss,
        maxWidth = 420.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Cancel", tint = style.primaryAccent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                ControllerGlyph(button = "A", actionLabel = "Launch", tint = style.primaryAccent)
                ControllerGlyph(button = "B", actionLabel = "Cancel", tint = style.primaryAccent)
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 20.dp, end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(discs) { index, disc ->
                    val focused = index == focusedIndex
                    FocusFrame(
                        focused = focused,
                        onClick = { onSelectDisc(disc) },
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 10.dp,
                        accentColor = style.primaryAccent,
                        surfaceColor = theme.glassSurface,
                        focusedScale = 1.015f,
                        unfocusedAlpha = 0.92f
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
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
                                text = String.format(Locale.US, "DISC %02d", index + 1),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = style.primaryAccent,
                                maxLines = 1
                            )
                            Text(
                                text = disc.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            ConsoleLazyColumnScrollbar(
                state = listState,
                accentColor = style.primaryAccent,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}
