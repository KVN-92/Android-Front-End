package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

/**
 * Controller-operable single-screen cross-library search overlay inside ConsoleModalFrame.
 */
@Composable
fun SearchOverlayDialog(
    query: String,
    results: List<SearchResultItem>,
    onQueryChange: (String) -> Unit,
    onSelectResult: (SearchResultItem) -> Unit,
    onDismiss: () -> Unit,
    focusedResultIndex: Int = 0,
    openKeyboardPulse: Long = 0L
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    if (focusedResultIndex >= 0) {
        KeepListItemVisible(state = listState, focusedIndex = focusedResultIndex)
    }

    ConsoleModalFrame(
        title = "Search Library & Apps",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 560.dp,
        maxHeight = 430.dp,
        headerTrailing = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ConsoleModalActionButton(
                    glyphButton = "B",
                    label = "Close",
                    accentColor = LauncherColors.TextSecondary,
                    focused = false,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                ConsoleModalActionButton(
                    glyphButton = "A",
                    label = "Open Result",
                    accentColor = accent,
                    focused = focusedResultIndex >= 0 && results.isNotEmpty(),
                    onClick = {
                        results.getOrNull(focusedResultIndex)?.let(onSelectResult)
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    ) {
        val isTouchOnlyMode = LocalIsTouchOnlyMode.current
        ConsoleDarkTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = "Type a game, console, or app name...",
            keyboardTitle = "Search Library & Apps",
            accentColor = accent,
            singleLine = true,
            clearable = true,
            leading = if (isTouchOnlyMode) null else {
                { ControllerGlyph(button = "Y", tint = accent, scale = 0.80f) }
            },
            controllerFocused = focusedResultIndex == -1,
            autoOpenOnMount = true,
            openKeyboardPulse = openKeyboardPulse,
            modifier = Modifier.fillMaxWidth()
        )

        if (results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isBlank()) {
                        "Start typing to search across your entire launcher."
                    } else {
                        "No matches for '$query'."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp, end = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(results, key = { _, item -> item.id }) { index, item ->
                        SearchResultRow(
                            item = item,
                            focused = index == focusedResultIndex,
                            onClick = { onSelectResult(item) }
                        )
                    }
                }
                ConsoleLazyColumnScrollbar(
                    state = listState,
                    accentColor = accent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
fun SearchResultRow(
    item: SearchResultItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focused: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val tint = if (item.consoleId != null) {
        ConsolePlatformPalette.forConsoleId(item.consoleId).primaryAccent
    } else {
        LauncherColors.FocusCyan
    }
    if (focused) {
        FocusFrame(
            focused = true,
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            cornerRadius = 10.dp,
            accentColor = tint,
            surfaceColor = theme.glassSurface,
            focusedScale = 1.012f
        ) {
            SearchResultContent(item = item, tint = tint)
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(theme.glassSurface)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                .consoleClickable(onClick = onClick)
        ) {
            SearchResultContent(item = item, tint = tint)
        }
    }
}

@Composable
private fun SearchResultContent(
    item: SearchResultItem,
    tint: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = LauncherColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(tint.copy(alpha = 0.16f))
                .border(0.8.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(item.badgeText, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
