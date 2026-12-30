package com.kvn92.arcds.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.StudioTab

/**
 * Scrollable single-line pill bar for the 7 Studio categories (`Presets`, `Layout`,
 * `Engine`, `Card`, `Backdrop`, `Motion`, `HUD`).
 */
@Composable
fun StudioTabBar(
    activeTab: StudioTab,
    onSelectTab: (StudioTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val listState = rememberLazyListState()
    LaunchedEffect(activeTab) {
        listState.animateScrollToItem(activeTab.ordinal)
    }

    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_tab_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        itemsIndexed(StudioTab.entries, key = { _, t -> t.name }) { _, tab ->
            val selected = tab == activeTab
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) theme.primaryAccent.copy(alpha = 0.24f) else theme.glassSurface.copy(alpha = 0.72f),
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) theme.primaryAccent else theme.glassBorder
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("studio_tab_${tab.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = tab.shortLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Compact `48.dp` minimum touch-target toggle/action pill for Studio top utility strips.
 */
@Composable
fun StudioUtilityChip(
    label: String,
    active: Boolean,
    icon: ImageVector? = null,
    accentColor: Color? = null,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val accent = accentColor ?: theme.primaryAccent
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent.copy(alpha = 0.26f) else theme.glassSurface.copy(alpha = 0.74f),
        border = BorderStroke(
            width = if (active) 1.3.dp else 1.dp,
            color = if (active) accent else theme.glassBorder
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTagName)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color.White else Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) Color.White else Color.White.copy(alpha = 0.84f),
                maxLines = 1
            )
        }
    }
}

/**
 * Strictly single-column, clean 1-line Studio setting row with inline `◀ Value ▶` stepper,
 * modified indicator dot, and double-tap/reset button for instant single-control reset.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StudioOneLineRow(
    label: String,
    valueLabel: String,
    isFocused: Boolean,
    isModified: Boolean,
    testTagName: String,
    onFocus: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onResetRow: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val bgColor = if (isFocused) {
        theme.primaryAccent.copy(alpha = 0.20f)
    } else {
        theme.glassSurface.copy(alpha = 0.68f)
    }
    val borderColor = if (isFocused) theme.primaryAccent else theme.glassBorder.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .combinedClickable(
                onClick = {
                    onFocus()
                    onIncrement()
                },
                onDoubleClick = {
                    onFocus()
                    onResetRow?.invoke()
                }
            )
            .padding(start = 14.dp, end = 6.dp, top = 3.dp, bottom = 3.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left: label + subtle modified dot
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (isModified) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(theme.primaryAccent)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Optional single-row reset icon when modified
            if (isModified && onResetRow != null) {
                IconButton(
                    onClick = {
                        onFocus()
                        onResetRow()
                    },
                    modifier = Modifier.testTag("${testTagName}_reset")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset $label",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Right: inline ◀ Value ▶ stepper with full 48.dp touch targets
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = {
                        onFocus()
                        onDecrement()
                    },
                    modifier = Modifier.testTag("${testTagName}_dec")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Decrease $label",
                        tint = if (isFocused) theme.primaryAccent else Color.White.copy(alpha = 0.76f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .widthIn(min = 84.dp, max = 148.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isFocused) Color.Black.copy(alpha = 0.36f)
                            else Color.Black.copy(alpha = 0.22f)
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFocused) Color.White else Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        onFocus()
                        onIncrement()
                    },
                    modifier = Modifier.testTag("${testTagName}_inc")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Increase $label",
                        tint = if (isFocused) theme.primaryAccent else Color.White.copy(alpha = 0.76f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Compact 1-line Custom Preset Slot row (`Load`, `Save`, `Clear`).
 */
@Composable
fun StudioCustomSlotRow(
    slotNumber: Int,
    savedConfig: LibraryScreenCustomizationConfig?,
    isFocused: Boolean,
    testTagName: String,
    onFocus: () -> Unit,
    onLoad: () -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val bgColor = if (isFocused) {
        theme.primaryAccent.copy(alpha = 0.20f)
    } else {
        theme.glassSurface.copy(alpha = 0.68f)
    }
    val borderColor = if (isFocused) theme.primaryAccent else theme.glassBorder.copy(alpha = 0.72f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (isFocused) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable {
                onFocus()
                if (savedConfig != null) onLoad() else onSave()
            }
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Custom Slot $slotNumber",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = savedConfig?.shortSummary() ?: "Empty slot",
                style = MaterialTheme.typography.labelSmall,
                color = if (savedConfig != null) theme.primaryAccent else Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (savedConfig != null) {
            Surface(
                onClick = {
                    onFocus()
                    onLoad()
                },
                shape = RoundedCornerShape(10.dp),
                color = theme.primaryAccent.copy(alpha = 0.26f),
                border = BorderStroke(1.dp, theme.primaryAccent),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagName}_load")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Load",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        Surface(
            onClick = {
                onFocus()
                onSave()
            },
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, theme.glassBorder),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("${testTagName}_save")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = "Save Slot $slotNumber",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }

        if (savedConfig != null) {
            IconButton(
                onClick = {
                    onFocus()
                    onClear()
                },
                modifier = Modifier.testTag("${testTagName}_clear")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Clear Slot $slotNumber",
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Single-column action row for Hub entries and Studio utility actions (`Copy`, `Share Code`, `Reset`).
 */
@Composable
fun StudioActionRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    isFocused: Boolean,
    destructive: Boolean = false,
    trailingBadge: String? = null,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val accent = if (destructive) Color(0xFFFF6B6B) else theme.primaryAccent
    val bgColor = if (isFocused) {
        accent.copy(alpha = 0.22f)
    } else {
        theme.glassSurface.copy(alpha = 0.68f)
    }
    val borderColor = if (isFocused) accent else theme.glassBorder.copy(alpha = 0.72f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (isFocused) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.20f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (destructive) accent else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                color = if (destructive) Color(0xFFFFB4B4) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!trailingBadge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Reusable Glass confirmation modal for `Save / Discard` or `Reset All Customizations`.
 */
@Composable
fun StudioConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = false,
    secondaryLabel: String? = null,
    cancelLabel: String = "Cancel",
    onConfirm: () -> Unit,
    onSecondary: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val accent = if (destructive) Color(0xFFFF6B6B) else theme.primaryAccent
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xF0101622),
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 460.dp)
                .testTag("studio_confirm_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.80f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_confirm_cancel")
                    ) {
                        Text(cancelLabel, color = Color.White.copy(alpha = 0.78f))
                    }
                    if (secondaryLabel != null && onSecondary != null) {
                        OutlinedButton(
                            onClick = onSecondary,
                            border = BorderStroke(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.65f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("studio_confirm_secondary")
                        ) {
                            Text(secondaryLabel, color = Color(0xFFFFB4B4))
                        }
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_confirm_primary")
                    ) {
                        Text(confirmLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Compact Share / Import Code dialog (`ARCDS1:...`) allowing users to copy their live
 * layout style or paste a friend's layout Share Code.
 */
@Composable
fun StudioShareCodeDialog(
    currentCode: String,
    onImportCode: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val clipboard = LocalClipboardManager.current
    var pastedCode by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xF2101622),
            border = BorderStroke(1.2.dp, theme.primaryAccent.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 520.dp)
                .testTag("studio_share_code_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Share / Import Style Code",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("studio_share_code_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Share Code Dialog",
                            tint = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                Text(
                    text = "Current Style Code",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.36f),
                    border = BorderStroke(1.dp, theme.glassBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = currentCode,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            ),
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(currentCode))
                                feedback = "Copied Share Code to clipboard"
                                feedbackIsError = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = theme.primaryAccent,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("studio_share_code_copy")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy code",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text(
                    text = "Paste an ARCDS1: Share Code to import",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )

                OutlinedTextField(
                    value = pastedCode,
                    onValueChange = {
                        pastedCode = it
                        feedback = null
                    },
                    placeholder = {
                        Text("ARCDS1:...", color = Color.White.copy(alpha = 0.42f))
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = theme.primaryAccent,
                        unfocusedBorderColor = theme.glassBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_share_code_input")
                )

                if (!feedback.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (feedbackIsError) Icons.Rounded.Close else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (feedbackIsError) Color(0xFFFF7A7A) else Color(0xFF6EF5A8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = feedback.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (feedbackIsError) Color(0xFFFF9B9B) else Color(0xFF8CFFB8)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close", color = Color.White.copy(alpha = 0.78f))
                    }
                    Button(
                        onClick = {
                            val ok = onImportCode(pastedCode.trim())
                            if (!ok) {
                                feedback = "Invalid ARCDS1 Share Code"
                                feedbackIsError = true
                            }
                        },
                        enabled = pastedCode.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.primaryAccent,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_share_code_import")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
