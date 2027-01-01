package com.kvn92.arcds.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvn92.arcds.data.model.DiscEntry
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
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
    val safeFocus = focusedIndex.coerceIn(0, (discs.size - 1).coerceAtLeast(0))
    val artUrl = game.boxArtUrl ?: game.heroArtUrl
    KeepListItemVisible(state = listState, focusedIndex = safeFocus)

    ConsoleModalFrame(
        title = "Select Disc",
        subtitle = game.displayTitle,
        accentColor = style.primaryAccent,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(style.primaryAccent.copy(alpha = 0.14f))
                    .border(1.dp, style.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = game.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = style.primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ConsoleModalActionButton(
                    glyphButton = "B",
                    label = "Cancel",
                    accentColor = LauncherColors.TextSecondary,
                    focused = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                ConsoleModalActionButton(
                    glyphButton = "A",
                    label = "Launch Disc",
                    accentColor = style.primaryAccent,
                    focused = true,
                    onClick = { discs.getOrNull(safeFocus)?.let(onSelectDisc) },
                    modifier = Modifier.weight(1.25f)
                )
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
                contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp, end = 14.dp)
            ) {
                itemsIndexed(discs) { index, disc ->
                    val focused = index == safeFocus
                    androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (focused) {
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(
                                                style.primaryAccent.copy(alpha = 0.22f),
                                                style.primaryAccent.copy(alpha = 0.04f)
                                            )
                                        )
                                    } else {
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(
                                                androidx.compose.ui.graphics.Color.Transparent,
                                                androidx.compose.ui.graphics.Color.Transparent
                                            )
                                        )
                                    }
                                )
                                .consoleClickable { onSelectDisc(disc) }
                                .padding(end = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(42.dp)
                                    .background(if (focused) style.primaryAccent else androidx.compose.ui.graphics.Color.Transparent)
                            )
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
                                color = theme.textStrong,
                                maxLines = 2,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 10.dp)
                            )
                            if (focused) {
                                ControllerGlyph(button = "A", tint = style.primaryAccent, scale = 0.80f)
                            }
                        }
                        if (index < discs.lastIndex) {
                            ConsoleHairlineDivider()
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
