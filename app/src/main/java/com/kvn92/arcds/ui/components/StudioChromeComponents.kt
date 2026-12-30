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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Brush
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
 * Full-width edge-to-edge underline tab bar for the 7 Studio categories (`Presets`, `Layout`,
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

    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_tab_bar"),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            itemsIndexed(StudioTab.entries, key = { _, t -> t.name }) { _, tab ->
                val selected = tab == activeTab
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onSelectTab(tab) }
                        .background(
                            if (selected) theme.primaryAccent.copy(alpha = 0.14f) else Color.Transparent
                        )
                        .testTag("studio_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.shortLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .background(theme.primaryAccent)
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.10f))
        )
    }
}

/**
 * Unboxed flat `48.dp` minimum touch-target toggle/action button for Studio top utility strips.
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
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(if (active) accent.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) accent else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
                maxLines = 1
            )
        }
        if (active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(accent)
            )
        }
    }
}

/**
 * Full-width edge-to-edge unboxed 1-line Studio setting row with left focus bar,
 * inline `◀ Value ▶` stepper, modified indicator dot, and single-control reset action.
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
    val focusBrush = remember(theme.primaryAccent) {
        Brush.horizontalGradient(
            listOf(
                theme.primaryAccent.copy(alpha = 0.24f),
                theme.primaryAccent.copy(alpha = 0.09f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = 56.dp)
            .then(
                if (isFocused) Modifier.background(focusBrush) else Modifier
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
            .testTag(testTagName)
    ) {
        if (isFocused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(3.dp)
                    .background(theme.primaryAccent)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left: label + subtle modified dot
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    color = if (isFocused) Color.White else Color.White.copy(alpha = 0.90f),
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
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Right: clean unboxed ◀ Value ▶ stepper with full 48.dp touch targets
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
                        tint = if (isFocused) theme.primaryAccent else Color.White.copy(alpha = 0.70f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .widthIn(min = 84.dp, max = 164.dp)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isFocused) theme.primaryAccent else Color.White.copy(alpha = 0.88f),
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
                        tint = if (isFocused) theme.primaryAccent else Color.White.copy(alpha = 0.70f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.08f))
        )
    }
}

/**
 * Full-width edge-to-edge unboxed Custom Preset Slot row (`Load`, `Save`, `Clear`).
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
    val focusBrush = remember(theme.primaryAccent) {
        Brush.horizontalGradient(
            listOf(
                theme.primaryAccent.copy(alpha = 0.24f),
                theme.primaryAccent.copy(alpha = 0.09f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = 58.dp)
            .then(if (isFocused) Modifier.background(focusBrush) else Modifier)
            .clickable {
                onFocus()
                if (savedConfig != null) onLoad() else onSave()
            }
            .testTag(testTagName)
    ) {
        if (isFocused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(3.dp)
                    .background(theme.primaryAccent)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Custom Slot $slotNumber",
                    style = MaterialTheme.typography.bodyLarge,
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
                TextButton(
                    onClick = {
                        onFocus()
                        onLoad()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagName}_load")
                ) {
                    Text(
                        text = "Load",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = theme.primaryAccent
                    )
                }
            }

            TextButton(
                onClick = {
                    onFocus()
                    onSave()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagName}_save")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = "Save Slot $slotNumber",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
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

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.08f))
        )
    }
}

/**
 * Full-width edge-to-edge unboxed action row for Hub entries and Studio utility actions
 * (`Copy`, `Share Code`, `Reset`).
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
    val focusBrush = remember(accent) {
        Brush.horizontalGradient(
            listOf(
                accent.copy(alpha = 0.24f),
                accent.copy(alpha = 0.09f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .heightIn(min = 58.dp)
            .then(if (isFocused) Modifier.background(focusBrush) else Modifier)
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        if (isFocused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(3.dp)
                    .background(accent)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (destructive || isFocused) accent else Color.White.copy(alpha = 0.80f),
                modifier = Modifier.size(22.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (destructive) Color(0xFFFFB4B4) else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.64f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!trailingBadge.isNullOrBlank()) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isFocused) accent else Color.White.copy(alpha = 0.56f),
                modifier = Modifier.size(20.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.08f))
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
