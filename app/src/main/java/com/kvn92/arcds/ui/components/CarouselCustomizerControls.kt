package com.kvn92.arcds.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.CarouselDiscardChoice

@Composable
internal fun StudioSectionHeader(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = accent.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun StudioRowContainer(
    focused: Boolean,
    accent: Color,
    testTag: String,
    onFocus: () -> Unit,
    onDoubleTapReset: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val bg = if (focused) accent.copy(alpha = 0.14f) else theme.glassSurface.copy(alpha = 0.72f)
    val border = if (focused) {
        BorderStroke(1.5.dp, accent.copy(alpha = 0.92f))
    } else {
        BorderStroke(1.dp, theme.glassBorder.copy(alpha = 0.55f))
    }

    val gestureMod = if (onDoubleTapReset != null) {
        Modifier.pointerInput(onDoubleTapReset) {
            detectTapGestures(
                onTap = { onFocus() },
                onDoubleTap = {
                    onFocus()
                    onDoubleTapReset()
                }
            )
        }
    } else {
        Modifier.clickable { onFocus() }
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .then(gestureMod)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    focused: Boolean,
    isModifiedFromDefault: Boolean,
    accent: Color,
    testTag: String,
    onFocus: () -> Unit,
    onValueChange: (Float) -> Unit,
    onResetSingle: () -> Unit,
    subtitle: String? = null
) {
    StudioRowContainer(
        focused = focused,
        accent = accent,
        testTag = testTag,
        onFocus = onFocus,
        onDoubleTapReset = onResetSingle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = if (isModifiedFromDefault) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isModifiedFromDefault) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.pointerInput(onResetSingle) {
                        detectTapGestures(
                            onTap = { onFocus() },
                            onDoubleTap = {
                                onFocus()
                                onResetSingle()
                            }
                        )
                    }
                ) {
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isModifiedFromDefault) Color.White else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (isModifiedFromDefault) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onFocus()
                                onResetSingle()
                            }
                            .testTag("${testTag}_reset"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset $label",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = {
                onFocus()
                onValueChange(it)
            },
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        )
    }
}

@Composable
internal fun StudioToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    focused: Boolean,
    isModifiedFromDefault: Boolean,
    accent: Color,
    testTag: String,
    onFocus: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    onResetSingle: () -> Unit
) {
    StudioRowContainer(
        focused = focused,
        accent = accent,
        testTag = testTag,
        onFocus = onFocus,
        onDoubleTapReset = onResetSingle
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isModifiedFromDefault) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(accent)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.66f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = {
                    onFocus()
                    onCheckedChange(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent,
                    uncheckedThumbColor = Color.White.copy(alpha = 0.78f),
                    uncheckedTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> StudioChipGroupRow(
    label: String,
    subtitle: String?,
    options: List<T>,
    selectedOption: T?,
    optionLabel: (T) -> String,
    focused: Boolean,
    accent: Color,
    testTag: String,
    onFocus: () -> Unit,
    onSelect: (T) -> Unit,
    onResetSingle: (() -> Unit)? = null
) {
    StudioRowContainer(
        focused = focused,
        accent = accent,
        testTag = testTag,
        onFocus = onFocus,
        onDoubleTapReset = onResetSingle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { opt ->
                val isSelected = opt == selectedOption
                Surface(
                    color = if (isSelected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 1.dp,
                        color = if (isSelected) accent else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable {
                            onFocus()
                            onSelect(opt)
                        }
                        .testTag("${testTag}_${optionLabel(opt).lowercase().replace(' ', '_')}")
                ) {
                    Text(
                        text = optionLabel(opt),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CarouselUnsavedChangesDialog(
    selectedChoice: CarouselDiscardChoice,
    accent: Color,
    onSaveAndExit: () -> Unit,
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xB804060C))
            .clickable(enabled = true, onClick = onKeepEditing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF5111723),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.72f)),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clickable(enabled = true, onClick = {})
                .testTag("carousel_unsaved_changes_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFFFB74D),
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Save Carousel Changes?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Text(
                    text = "You have unsaved 3D Carousel tuning edits. Save them to apply across Library and RomM, or discard to revert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val saveFocused = selectedChoice == CarouselDiscardChoice.SAVE_AND_EXIT
                    val discardFocused = selectedChoice == CarouselDiscardChoice.DISCARD
                    val keepFocused = selectedChoice == CarouselDiscardChoice.KEEP_EDITING

                    Button(
                        onClick = onSaveAndExit,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (saveFocused) accent else accent.copy(alpha = 0.72f),
                            contentColor = Color(0xFF060910)
                        ),
                        border = if (saveFocused) BorderStroke(1.6.dp, Color.White) else null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("carousel_dialog_save_exit")
                    ) {
                        Text("Save & Exit", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDiscard,
                        border = BorderStroke(
                            if (discardFocused) 1.6.dp else 1.dp,
                            if (discardFocused) Color(0xFFFF6B6B) else Color(0xFFFF6B6B).copy(alpha = 0.55f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (discardFocused) Color(0x33FF5252) else Color.Transparent,
                            contentColor = Color(0xFFFF8A80)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("carousel_dialog_discard")
                    ) {
                        Text("Discard", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onKeepEditing,
                        border = BorderStroke(
                            if (keepFocused) 1.6.dp else 1.dp,
                            if (keepFocused) Color.White else Color.White.copy(alpha = 0.28f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (keepFocused) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("carousel_dialog_keep_editing")
                    ) {
                        Text("Keep Editing", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}
