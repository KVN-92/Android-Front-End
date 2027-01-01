package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle

/**
 * Compact OLED glass Quick Sort & Filter picker opened via L3 inside Library & RomM game lists.
 * Rows match the ViewModel's deterministic 4-row controller navigation:
 * 0 = Sort, 1 = Filter, 2 = Unified Search (Y), 3 = Reset to Default.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickSortFilterDialog(
    title: String,
    sortLabels: List<String>,
    selectedSortIndex: Int,
    filterLabels: List<String>,
    selectedFilterIndex: Int,
    focusedRowIndex: Int,
    onSelectSortIndex: (Int) -> Unit,
    onSelectFilterIndex: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent

    ConsoleModalFrame(
        title = "Sort & Filter",
        subtitle = title,
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 520.dp,
        maxHeight = 460.dp,
        modifier = modifier.testTag("quick_sort_filter_dialog_scrim"),
        headerTrailing = {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("quick_sort_filter_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close sort and filter",
                    tint = theme.textSecondary
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "A", actionLabel = "Cycle / Select", tint = accent, scale = 0.82f)
                ControllerGlyph(button = "B", actionLabel = "Done", tint = accent, scale = 0.82f)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_sort_filter_dialog_card"),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Row 0: Sort options
            SortFilterPillGroup(
                icon = Icons.Rounded.SwapVert,
                label = "Sort Order",
                options = sortLabels,
                selectedIndex = selectedSortIndex,
                focused = focusedRowIndex == 0,
                accent = accent,
                onSelect = onSelectSortIndex,
                tagPrefix = "quick_sort_option"
            )
            ConsoleHairlineDivider()

            // Row 1: Filter options
            SortFilterPillGroup(
                icon = Icons.Rounded.FilterList,
                label = "Filter",
                options = filterLabels,
                selectedIndex = selectedFilterIndex,
                focused = focusedRowIndex == 1,
                accent = accent,
                onSelect = onSelectFilterIndex,
                tagPrefix = "quick_filter_option"
            )
            ConsoleHairlineDivider()

            // Row 2: Quick Jump to Unified Search
            QuickSortActionRow(
                icon = Icons.Rounded.Search,
                title = "Search Games & Catalog",
                trailingGlyph = "Y",
                focused = focusedRowIndex == 2,
                accent = accent,
                onClick = onOpenSearch,
                testTag = "quick_sort_search_button"
            )
            ConsoleHairlineDivider()

            // Row 3: Reset to Default
            QuickSortActionRow(
                icon = Icons.Rounded.RestartAlt,
                title = "Reset to Default (A–Z • All)",
                trailingGlyph = null,
                focused = focusedRowIndex == 3,
                accent = accent,
                onClick = onResetDefault,
                testTag = "quick_sort_reset_button"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortFilterPillGroup(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    options: List<String>,
    selectedIndex: Int,
    focused: Boolean,
    accent: Color,
    onSelect: (Int) -> Unit,
    tagPrefix: String
) {
    val theme = LocalConsoleTheme.current
    val washAlpha = if (focused) (if (theme.isLight) 0.10f else 0.15f) else 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (washAlpha > 0f) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            0.0f to accent.copy(alpha = washAlpha),
                            0.85f to accent.copy(alpha = washAlpha * 0.2f),
                            1.0f to Color.Transparent
                        )
                    )
                } else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = if (focused) 56.dp else 0.dp)
                .background(if (focused) accent else Color.Transparent)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (focused) theme.textStrong else accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (focused) theme.textStrong else theme.textPrimary
                )
                if (focused) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "◄ ► Step",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                options.forEachIndexed { idx, optLabel ->
                    val isSelected = idx == selectedIndex
                    Column(
                        modifier = Modifier
                            .clickable { onSelect(idx) }
                            .padding(vertical = 4.dp)
                            .testTag("${tagPrefix}_$idx"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = optLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (isSelected) theme.textStrong else theme.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .size(width = if (isSelected) 24.dp else 0.dp, height = 2.dp)
                                .background(if (isSelected) accent else Color.Transparent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSortActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    trailingGlyph: String?,
    focused: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    ConsoleOpenOptionRow(
        title = title,
        icon = icon,
        accentColor = accent,
        isFocused = focused,
        showDivider = false,
        onClick = onClick,
        trailing = if (trailingGlyph != null) {
            { ControllerGlyph(button = trailingGlyph, tint = accent, scale = 0.84f) }
        } else null,
        modifier = Modifier.testTag(testTag)
    )
}
