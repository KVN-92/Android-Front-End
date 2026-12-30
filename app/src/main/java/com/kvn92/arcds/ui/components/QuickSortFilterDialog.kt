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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewModule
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
import com.kvn92.arcds.data.model.QuickFolderViewPreset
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
    viewModePresets: List<QuickFolderViewPreset> = emptyList(),
    activeViewModePreset: QuickFolderViewPreset? = null,
    onSelectViewModePreset: ((QuickFolderViewPreset) -> Unit)? = null,
    onCustomizeThisScreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(20.dp)
            .testTag("quick_sort_filter_dialog_scrim"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (isOled) {
                            listOf(Color(0xFF060A12), Color(0xFF0C1322))
                        } else {
                            listOf(
                                theme.glassSurfaceStrong.copy(alpha = 0.97f),
                                theme.glassSurface.copy(alpha = 0.95f)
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
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .testTag("quick_sort_filter_dialog_card"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        ),
                        color = accent
                    )
                    Text(
                        text = "Sort & Filter",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("quick_sort_filter_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sort and filter",
                        tint = LauncherColors.TextSecondary
                    )
                }
            }

            // Row 0: Sort pills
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

            // Row 1: Filter pills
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

            // Optional Quick View Mode switcher (Split List / Split Grid / Full Grid / Full List / Cover Strip / 3D Carousel)
            if (viewModePresets.isNotEmpty() && onSelectViewModePreset != null) {
                SortFilterPillGroup(
                    icon = Icons.Rounded.ViewModule,
                    label = "View Mode",
                    options = viewModePresets.map { it.label },
                    selectedIndex = activeViewModePreset?.let { viewModePresets.indexOf(it) } ?: -1,
                    focused = false,
                    accent = accent,
                    onSelect = { idx ->
                        viewModePresets.getOrNull(idx)?.let(onSelectViewModePreset)
                    },
                    tagPrefix = "quick_view_mode_option"
                )
            }

            // Optional direct shortcut to the Games Screen Studio
            if (onCustomizeThisScreen != null) {
                QuickSortActionRow(
                    icon = Icons.Rounded.Tune,
                    title = "Customize This Screen",
                    trailingGlyph = null,
                    focused = false,
                    accent = accent,
                    onClick = onCustomizeThisScreen,
                    testTag = "quick_sort_customize_button"
                )
            }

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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "A", actionLabel = "Cycle / Select", tint = accent, scale = 0.82f)
                ControllerGlyph(button = "B", actionLabel = "Done", tint = accent, scale = 0.82f)
            }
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
    val containerShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(if (focused) accent.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accent else Color.White.copy(alpha = 0.09f),
                shape = containerShape
            )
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
                tint = if (focused) Color.White else accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = LauncherColors.TextPrimary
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEachIndexed { idx, optLabel ->
                val isSelected = idx == selectedIndex
                val pillShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(pillShape)
                        .background(
                            if (isSelected) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f)
                        )
                        .border(
                            width = if (isSelected) 1.2.dp else 0.8.dp,
                            color = if (isSelected) accent else Color.White.copy(alpha = 0.12f),
                            shape = pillShape
                        )
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("${tagPrefix}_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = optLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) Color.White else LauncherColors.TextSecondary
                    )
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
    val rowShape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(rowShape)
            .background(if (focused) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accent else Color.White.copy(alpha = 0.08f),
                shape = rowShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (focused) Color.White else accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = LauncherColors.TextPrimary
            )
        }
        if (trailingGlyph != null) {
            ControllerGlyph(button = trailingGlyph, tint = accent, scale = 0.84f)
        }
    }
}
