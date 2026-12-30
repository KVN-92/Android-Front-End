package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.CarouselAnimationStyle
import com.kvn92.arcds.data.model.CarouselCardAspect
import com.kvn92.arcds.data.model.CarouselControlId
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselIdleEffect
import com.kvn92.arcds.data.model.CarouselProfileTarget
import com.kvn92.arcds.data.model.CarouselStarterPreset
import com.kvn92.arcds.data.model.CarouselTiltDirection
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.CarouselCustomizerUiState
import com.kvn92.arcds.viewmodel.CarouselStudioRow
import com.kvn92.arcds.viewmodel.CarouselStudioSection
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-screen dedicated 3D Carousel Customizer Studio window opened from Settings -> Appearance:
 * - **Single-Screen Mode**: 52% live left 3D carousel preview + 48% right obsidian-glass studio controls.
 * - **Dual-Screen Mode**: Full-width studio controls on Screen 1 while Screen 2 renders the dedicated
 *   live 3D preview synchronized to the active profile orientation.
 */
@Composable
fun CarouselCustomizerWindow(
    state: CarouselCustomizerUiState,
    isSingleScreenMode: Boolean,
    libraryDeckItems: List<LibraryDeckItem>,
    animatedBackground: AnimatedBackgroundStyle,
    onSelectProfile: (CarouselProfileTarget) -> Unit,
    onCopyToOtherProfile: () -> Unit,
    onApplyPreset: (CarouselStarterPreset) -> Unit,
    onUpdateConfig: (transform: (CarouselCustomizationConfig) -> CarouselCustomizationConfig, triggerDemoSpin: Boolean) -> Unit,
    onFocusRow: (CarouselStudioRow) -> Unit,
    onResetSingleControl: (CarouselControlId) -> Unit,
    onResetActiveProfile: () -> Unit,
    onToggleCompareSaved: () -> Unit,
    onPreviewFocusChanged: (index: Int, itemCount: Int) -> Unit,
    onSpinFeedback: () -> Unit,
    onSave: () -> Unit,
    onRequestClose: () -> Unit,
    onDismissDiscardDialog: () -> Unit,
    onDiscardAndClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val accent = theme.primaryAccent

    BackHandler(enabled = state.isOpen) {
        if (state.showDiscardDialog) {
            onDismissDiscardDialog()
        } else {
            onRequestClose()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xF7070A12))
            .statusBarsPadding()
            .testTag("carousel_customizer_window")
    ) {
        if (isSingleScreenMode) {
            Row(modifier = Modifier.fillMaxSize()) {
                CarouselCustomizerPreviewStage(
                    state = state,
                    libraryDeckItems = libraryDeckItems,
                    animatedBackground = animatedBackground,
                    onPreviewFocusChanged = onPreviewFocusChanged,
                    onSpinFeedback = onSpinFeedback,
                    isDedicatedSecondScreen = false,
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                )
                VerticalDivider(
                    thickness = 1.dp,
                    color = accent.copy(alpha = 0.28f)
                )
                StudioControlDeck(
                    state = state,
                    isDualScreenHost = false,
                    accent = accent,
                    onSelectProfile = onSelectProfile,
                    onCopyToOtherProfile = onCopyToOtherProfile,
                    onApplyPreset = onApplyPreset,
                    onUpdateConfig = onUpdateConfig,
                    onFocusRow = onFocusRow,
                    onResetSingleControl = onResetSingleControl,
                    onResetActiveProfile = onResetActiveProfile,
                    onToggleCompareSaved = onToggleCompareSaved,
                    onSave = onSave,
                    onRequestClose = onRequestClose,
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                )
            }
        } else {
            StudioControlDeck(
                state = state,
                isDualScreenHost = true,
                accent = accent,
                onSelectProfile = onSelectProfile,
                onCopyToOtherProfile = onCopyToOtherProfile,
                onApplyPreset = onApplyPreset,
                onUpdateConfig = onUpdateConfig,
                onFocusRow = onFocusRow,
                onResetSingleControl = onResetSingleControl,
                onResetActiveProfile = onResetActiveProfile,
                onToggleCompareSaved = onToggleCompareSaved,
                onSave = onSave,
                onRequestClose = onRequestClose,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (state.showDiscardDialog) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CarouselUnsavedChangesDialog(
                    selectedChoice = state.activeDiscardChoice,
                    accent = accent,
                    onSaveAndExit = onSave,
                    onDiscard = onDiscardAndClose,
                    onKeepEditing = onDismissDiscardDialog
                )
            }
        }
    }
}

@Composable
private fun StudioControlDeck(
    state: CarouselCustomizerUiState,
    isDualScreenHost: Boolean,
    accent: Color,
    onSelectProfile: (CarouselProfileTarget) -> Unit,
    onCopyToOtherProfile: () -> Unit,
    onApplyPreset: (CarouselStarterPreset) -> Unit,
    onUpdateConfig: (transform: (CarouselCustomizationConfig) -> CarouselCustomizationConfig, triggerDemoSpin: Boolean) -> Unit,
    onFocusRow: (CarouselStudioRow) -> Unit,
    onResetSingleControl: (CarouselControlId) -> Unit,
    onResetActiveProfile: () -> Unit,
    onToggleCompareSaved: () -> Unit,
    onSave: () -> Unit,
    onRequestClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val visibleRows = state.visibleRows

    LaunchedEffect(state.focusedRow, state.editingProfile) {
        val idx = visibleRows.indexOf(state.focusedRow)
        if (idx >= 0) {
            listState.animateScrollToItem(index = idx.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)))
        }
    }

    Column(
        modifier = modifier
            .background(Color(0xEB0B101B))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Top Header: Title, Screen 2 indicator (when dual screen), Compare & Copy buttons
        StudioHeaderBar(
            state = state,
            isDualScreenHost = isDualScreenHost,
            accent = accent,
            onCopyToOtherProfile = onCopyToOtherProfile,
            onToggleCompareSaved = onToggleCompareSaved
        )

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val useWideTwoColumn = isDualScreenHost && maxWidth >= 680.dp
            if (useWideTwoColumn) {
                val leftSections = setOf(
                    CarouselStudioSection.PROFILE_AND_PRESETS,
                    CarouselStudioSection.SCALE_AND_SHAPE,
                    CarouselStudioSection.GEOMETRY_AND_SPACING
                )
                val rightSections = setOf(
                    CarouselStudioSection.MOTION_AND_FEEL,
                    CarouselStudioSection.LIGHTING_AND_BACKDROP
                )
                val leftRows = visibleRows.filter { it.section in leftSections }
                val rightRows = visibleRows.filter { it.section in rightSections }
                val leftListState = rememberLazyListState()
                val rightListState = rememberLazyListState()

                LaunchedEffect(state.focusedRow, state.editingProfile) {
                    val lIdx = leftRows.indexOf(state.focusedRow)
                    if (lIdx >= 0) leftListState.animateScrollToItem(lIdx)
                    val rIdx = rightRows.indexOf(state.focusedRow)
                    if (rIdx >= 0) rightListState.animateScrollToItem(rIdx)
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LazyColumn(
                        state = leftListState,
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        items(leftRows.size, key = { leftRows[it].name }) { idx ->
                            val row = leftRows[idx]
                            val showHeader = idx == 0 || leftRows[idx - 1].section != row.section
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (showHeader) StudioSectionHeader(row.section.title, accent)
                                RenderStudioRow(
                                    row = row,
                                    state = state,
                                    accent = accent,
                                    onSelectProfile = onSelectProfile,
                                    onApplyPreset = onApplyPreset,
                                    onUpdateConfig = onUpdateConfig,
                                    onFocusRow = onFocusRow,
                                    onResetSingleControl = onResetSingleControl
                                )
                            }
                        }
                    }
                    LazyColumn(
                        state = rightListState,
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        items(rightRows.size, key = { rightRows[it].name }) { idx ->
                            val row = rightRows[idx]
                            val showHeader = idx == 0 || rightRows[idx - 1].section != row.section
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (showHeader) StudioSectionHeader(row.section.title, accent)
                                RenderStudioRow(
                                    row = row,
                                    state = state,
                                    accent = accent,
                                    onSelectProfile = onSelectProfile,
                                    onApplyPreset = onApplyPreset,
                                    onUpdateConfig = onUpdateConfig,
                                    onFocusRow = onFocusRow,
                                    onResetSingleControl = onResetSingleControl
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visibleRows.size, key = { visibleRows[it].name }) { idx ->
                        val row = visibleRows[idx]
                        val showHeader = idx == 0 || visibleRows[idx - 1].section != row.section
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (showHeader) StudioSectionHeader(row.section.title, accent)
                            RenderStudioRow(
                                row = row,
                                state = state,
                                accent = accent,
                                onSelectProfile = onSelectProfile,
                                onApplyPreset = onApplyPreset,
                                onUpdateConfig = onUpdateConfig,
                                onFocusRow = onFocusRow,
                                onResetSingleControl = onResetSingleControl
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
        Spacer(modifier = Modifier.height(8.dp))

        // Sticky Footer Bar: Reset | Cancel | Save + Compact Shortcut Hints
        StudioFooterBar(
            state = state,
            accent = accent,
            onResetActiveProfile = onResetActiveProfile,
            onCancel = onRequestClose,
            onSave = onSave
        )
    }
}

@Composable
private fun StudioHeaderBar(
    state: CarouselCustomizerUiState,
    isDualScreenHost: Boolean,
    accent: Color,
    onCopyToOtherProfile: () -> Unit,
    onToggleCompareSaved: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "3D Carousel Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.isDirty) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }
                Text(
                    text = state.statusNote.ifBlank {
                        if (isDualScreenHost) {
                            "Live preview on Screen 2 (${state.editingProfile.orientationLabel}) • Double-tap slider or press Y to reset"
                        } else {
                            "Double-tap any slider or press Y to reset single control"
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.statusNote.isNotBlank()) accent else Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val otherLabel = if (state.editingProfile == CarouselProfileTarget.SINGLE_SCREEN) "Dual" else "Single"
            Surface(
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCopyToOtherProfile)
                    .testTag("carousel_copy_to_other_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy to $otherLabel profile",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Copy → $otherLabel",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            Surface(
                color = if (state.isComparingSaved) Color(0xD93D2800) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = if (state.isComparingSaved) 1.4.dp else 1.dp,
                    color = if (state.isComparingSaved) Color(0xFFFFB74D) else Color.White.copy(alpha = 0.18f)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleCompareSaved)
                    .testTag("carousel_compare_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Compare,
                        contentDescription = "Compare with saved carousel",
                        tint = if (state.isComparingSaved) Color(0xFFFFCC80) else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (state.isComparingSaved) "Saved" else "Compare",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isComparingSaved) Color(0xFFFFE0B2) else Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioFooterBar(
    state: CarouselCustomizerUiState,
    accent: Color,
    onResetActiveProfile: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onResetActiveProfile,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.88f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("carousel_reset_defaults_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Reset", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.weight(1f))

            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("carousel_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Cancel", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF060910)
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("carousel_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (state.isDirty) "Save Changes" else "Save",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Text(
            text = "L1/R1 or Right Stick: Spin Preview  •  X: Compare  •  Y: Reset Row  •  L2: Reset Profile  •  R2: Copy Profile",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.54f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RenderStudioRow(
    row: CarouselStudioRow,
    state: CarouselCustomizerUiState,
    accent: Color,
    onSelectProfile: (CarouselProfileTarget) -> Unit,
    onApplyPreset: (CarouselStarterPreset) -> Unit,
    onUpdateConfig: (transform: (CarouselCustomizationConfig) -> CarouselCustomizationConfig, triggerDemoSpin: Boolean) -> Unit,
    onFocusRow: (CarouselStudioRow) -> Unit,
    onResetSingleControl: (CarouselControlId) -> Unit
) {
    val cfg = state.activeDraftConfig
    val def = CarouselCustomizationConfig.Default
    val isFocused = state.focusedRow == row

    when (row) {
        CarouselStudioRow.PROFILE_TARGET -> StudioChipGroupRow(
            label = "Screen Profile",
            subtitle = "Tune Single-Screen (Vertical) and Dual-Screen (Horizontal) independently",
            options = CarouselProfileTarget.entries,
            selectedOption = state.editingProfile,
            optionLabel = { "${it.shortLabel} (${it.orientationLabel})" },
            focused = isFocused,
            accent = accent,
            testTag = "carousel_row_profile",
            onFocus = { onFocusRow(row) },
            onSelect = onSelectProfile
        )

        CarouselStudioRow.STARTER_PRESET -> StudioChipGroupRow(
            label = "Starter Presets",
            subtitle = state.matchingPreset?.description ?: "Custom tuned layout",
            options = CarouselStarterPreset.entries,
            selectedOption = state.matchingPreset,
            optionLabel = { it.displayName },
            focused = isFocused,
            accent = accent,
            testTag = "carousel_row_presets",
            onFocus = { onFocusRow(row) },
            onSelect = onApplyPreset
        )

        CarouselStudioRow.SCROLL_ANIMATION -> StudioChipGroupRow(
            label = "Scroll Animation",
            subtitle = cfg.animationStyle.description,
            options = CarouselAnimationStyle.entries,
            selectedOption = cfg.animationStyle,
            optionLabel = { it.shortLabel },
            focused = isFocused,
            accent = accent,
            testTag = "carousel_row_scroll_animation",
            onFocus = { onFocusRow(row) },
            onSelect = { style -> onUpdateConfig({ it.copy(animationStyle = style) }, true) },
            onResetSingle = { onResetSingleControl(CarouselControlId.ANIMATION_STYLE) }
        )

        CarouselStudioRow.IDLE_EFFECT -> StudioChipGroupRow(
            label = "Hero Idle Effect (Combinable)",
            subtitle = cfg.idleEffect.description,
            options = CarouselIdleEffect.entries,
            selectedOption = cfg.idleEffect,
            optionLabel = { it.displayName },
            focused = isFocused,
            accent = accent,
            testTag = "carousel_row_idle_effect",
            onFocus = { onFocusRow(row) },
            onSelect = { idle -> onUpdateConfig({ it.copy(idleEffect = idle) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.IDLE_EFFECT) }
        )

        CarouselStudioRow.ANIMATION_SPEED -> StudioSliderRow(
            label = row.label,
            valueText = String.format(Locale.US, "%.1fx", cfg.animationSpeed),
            value = cfg.animationSpeed,
            valueRange = CarouselCustomizationConfig.MIN_ANIMATION_SPEED..CarouselCustomizationConfig.MAX_ANIMATION_SPEED,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.animationSpeed - def.animationSpeed) > 0.01f,
            accent = accent,
            testTag = "carousel_row_animation_speed",
            onFocus = { onFocusRow(row) },
            onValueChange = { v ->
                val snapped = ((v * 10f).roundToInt() / 10f)
                onUpdateConfig({ it.copy(animationSpeed = snapped) }, false)
            },
            onResetSingle = { onResetSingleControl(CarouselControlId.ANIMATION_SPEED) }
        )

        CarouselStudioRow.HERO_SCALE -> StudioSliderRow(
            label = row.label,
            valueText = String.format(Locale.US, "%.2fx", cfg.heroScale),
            value = cfg.heroScale,
            valueRange = CarouselCustomizationConfig.MIN_HERO_SCALE..CarouselCustomizationConfig.MAX_HERO_SCALE,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.heroScale - def.heroScale) > 0.01f,
            accent = accent,
            testTag = "carousel_row_hero_scale",
            onFocus = { onFocusRow(row) },
            onValueChange = { v ->
                val snapped = ((v * 20f).roundToInt() / 20f)
                onUpdateConfig({ it.copy(heroScale = snapped) }, false)
            },
            onResetSingle = { onResetSingleControl(CarouselControlId.HERO_SCALE) }
        )

        CarouselStudioRow.UNFOCUSED_SCALE -> StudioSliderRow(
            label = row.label,
            valueText = String.format(Locale.US, "%.2fx", cfg.unfocusedScale),
            value = cfg.unfocusedScale,
            valueRange = CarouselCustomizationConfig.MIN_UNFOCUSED_SCALE..CarouselCustomizationConfig.MAX_UNFOCUSED_SCALE,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.unfocusedScale - def.unfocusedScale) > 0.01f,
            accent = accent,
            testTag = "carousel_row_unfocused_scale",
            onFocus = { onFocusRow(row) },
            onValueChange = { v ->
                val snapped = ((v * 50f).roundToInt() / 50f)
                onUpdateConfig({ it.copy(unfocusedScale = snapped) }, false)
            },
            onResetSingle = { onResetSingleControl(CarouselControlId.UNFOCUSED_SCALE) }
        )

        CarouselStudioRow.CARD_ASPECT -> StudioChipGroupRow(
            label = row.label,
            subtitle = "Choose the hardware silhouette frame ratio for console cards",
            options = CarouselCardAspect.entries,
            selectedOption = cfg.cardAspect,
            optionLabel = { it.displayName },
            focused = isFocused,
            accent = accent,
            testTag = "carousel_row_card_aspect",
            onFocus = { onFocusRow(row) },
            onSelect = { aspect -> onUpdateConfig({ it.copy(cardAspect = aspect) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.CARD_ASPECT) }
        )

        CarouselStudioRow.SPLIT_BALANCE -> StudioSliderRow(
            label = row.label,
            subtitle = "Carousel width vs. Console Details panel on Single-Screen landscape",
            valueText = "${(cfg.singleScreenCarouselWeight * 100f).roundToInt()}% / ${100 - (cfg.singleScreenCarouselWeight * 100f).roundToInt()}%",
            value = cfg.singleScreenCarouselWeight,
            valueRange = CarouselCustomizationConfig.MIN_SPLIT_WEIGHT..CarouselCustomizationConfig.MAX_SPLIT_WEIGHT,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.singleScreenCarouselWeight - def.singleScreenCarouselWeight) > 0.005f,
            accent = accent,
            testTag = "carousel_row_split_balance",
            onFocus = { onFocusRow(row) },
            onValueChange = { v ->
                val snapped = ((v * 100f).roundToInt() / 100f)
                onUpdateConfig({ it.copy(singleScreenCarouselWeight = snapped) }, false)
            },
            onResetSingle = { onResetSingleControl(CarouselControlId.SINGLE_SCREEN_SPLIT) }
        )

        CarouselStudioRow.TILT_DIRECTION -> StudioChipGroupRow(
            label = row.label,
            subtitle = "Inward faces center • Outward fans away • Flat disables perspective fold",
            options = CarouselTiltDirection.entries,
            selectedOption = cfg.tiltDirection,
            optionLabel = { it.displayName },
            focused = isFocused,
            accent = accent,
            testTag = "carousel_row_tilt_direction",
            onFocus = { onFocusRow(row) },
            onSelect = { dir -> onUpdateConfig({ it.copy(tiltDirection = dir) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.TILT_DIRECTION) }
        )

        CarouselStudioRow.TILT_ANGLE -> StudioSliderRow(
            label = row.label,
            valueText = "${cfg.tiltAngleDegrees.roundToInt()}°",
            value = cfg.tiltAngleDegrees,
            valueRange = CarouselCustomizationConfig.MIN_TILT_ANGLE..CarouselCustomizationConfig.MAX_TILT_ANGLE,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.tiltAngleDegrees - def.tiltAngleDegrees) > 0.5f,
            accent = accent,
            testTag = "carousel_row_tilt_angle",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(tiltAngleDegrees = v.roundToInt().toFloat()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.TILT_ANGLE) }
        )

        CarouselStudioRow.OVERLAP_GAP -> StudioSliderRow(
            label = row.label,
            valueText = when {
                cfg.overlapPercent > 0.5f -> "+${cfg.overlapPercent.roundToInt()}% Tuck"
                cfg.overlapPercent < -0.5f -> "${abs(cfg.overlapPercent).roundToInt()}% Gap"
                else -> "Edge-to-Edge"
            },
            value = cfg.overlapPercent,
            valueRange = CarouselCustomizationConfig.MIN_OVERLAP_PERCENT..CarouselCustomizationConfig.MAX_OVERLAP_PERCENT,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.overlapPercent - def.overlapPercent) > 0.5f,
            accent = accent,
            testTag = "carousel_row_overlap_gap",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(overlapPercent = v.roundToInt().toFloat()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.OVERLAP_SPACING) }
        )

        CarouselStudioRow.SLAB_THICKNESS -> StudioSliderRow(
            label = row.label,
            valueText = "${cfg.slabThicknessDp.roundToInt()} dp",
            value = cfg.slabThicknessDp,
            valueRange = CarouselCustomizationConfig.MIN_SLAB_THICKNESS_DP..CarouselCustomizationConfig.MAX_SLAB_THICKNESS_DP,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.slabThicknessDp - def.slabThicknessDp) > 0.5f,
            accent = accent,
            testTag = "carousel_row_slab_thickness",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(slabThicknessDp = v.roundToInt().toFloat()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.SLAB_THICKNESS) }
        )

        CarouselStudioRow.VISIBLE_CARDS -> StudioChipGroupRow(
            label = row.label,
            subtitle = "How many cards appear simultaneously across the carousel stage",
            options = CarouselCustomizationConfig.VALID_VISIBLE_COUNTS,
            selectedOption = cfg.visibleCardCount,
            optionLabel = { "$it Cards" },
            focused = isFocused,
            accent = accent,
            testTag = "carousel_row_visible_cards",
            onFocus = { onFocusRow(row) },
            onSelect = { count -> onUpdateConfig({ it.copy(visibleCardCount = count) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.VISIBLE_CARDS) }
        )

        CarouselStudioRow.INFINITE_LOOP -> StudioToggleRow(
            label = row.label,
            subtitle = if (cfg.infiniteLoop) "Infinite Loop — wraps continuously past the ends" else "Hard End-Stops — stops cleanly at the first & last console",
            checked = cfg.infiniteLoop,
            focused = isFocused,
            isModifiedFromDefault = cfg.infiniteLoop != def.infiniteLoop,
            accent = accent,
            testTag = "carousel_row_infinite_loop",
            onFocus = { onFocusRow(row) },
            onCheckedChange = { loop -> onUpdateConfig({ it.copy(infiniteLoop = loop) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.INFINITE_LOOP) }
        )

        CarouselStudioRow.CORNER_RADIUS -> StudioSliderRow(
            label = row.label,
            valueText = "${cfg.cornerRadiusDp.roundToInt()} dp",
            value = cfg.cornerRadiusDp,
            valueRange = CarouselCustomizationConfig.MIN_CORNER_RADIUS_DP..CarouselCustomizationConfig.MAX_CORNER_RADIUS_DP,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.cornerRadiusDp - def.cornerRadiusDp) > 0.5f,
            accent = accent,
            testTag = "carousel_row_corner_radius",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(cornerRadiusDp = v.roundToInt().toFloat()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.CORNER_RADIUS) }
        )

        CarouselStudioRow.MONOCHROME_FADE -> StudioToggleRow(
            label = row.label,
            subtitle = if (cfg.monochromeFadeOuter) "Outer cards fade smoothly to monochrome grayscale" else "All flanking cards keep full jewel-tone color",
            checked = cfg.monochromeFadeOuter,
            focused = isFocused,
            isModifiedFromDefault = cfg.monochromeFadeOuter != def.monochromeFadeOuter,
            accent = accent,
            testTag = "carousel_row_monochrome_fade",
            onFocus = { onFocusRow(row) },
            onCheckedChange = { enabled -> onUpdateConfig({ it.copy(monochromeFadeOuter = enabled) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.MONOCHROME_FADE) }
        )

        CarouselStudioRow.PARALLAX_DEPTH -> StudioSliderRow(
            label = row.label,
            valueText = "${cfg.parallaxDepthDp.roundToInt()} dp",
            value = cfg.parallaxDepthDp,
            valueRange = CarouselCustomizationConfig.MIN_PARALLAX_DEPTH_DP..CarouselCustomizationConfig.MAX_PARALLAX_DEPTH_DP,
            focused = isFocused,
            isModifiedFromDefault = abs(cfg.parallaxDepthDp - def.parallaxDepthDp) > 0.5f,
            accent = accent,
            testTag = "carousel_row_parallax_depth",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(parallaxDepthDp = v.roundToInt().toFloat()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.PARALLAX_DEPTH) }
        )

        CarouselStudioRow.HERO_RIM_GLOW -> StudioSliderRow(
            label = row.label,
            valueText = "${cfg.heroRimGlowPercent}%",
            value = cfg.heroRimGlowPercent.toFloat(),
            valueRange = CarouselCustomizationConfig.MIN_RIM_GLOW_PERCENT.toFloat()..CarouselCustomizationConfig.MAX_RIM_GLOW_PERCENT.toFloat(),
            focused = isFocused,
            isModifiedFromDefault = cfg.heroRimGlowPercent != def.heroRimGlowPercent,
            accent = accent,
            testTag = "carousel_row_hero_rim_glow",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(heroRimGlowPercent = v.roundToInt()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.HERO_RIM_GLOW) }
        )

        CarouselStudioRow.REFLECTION_SHADOW -> StudioSliderRow(
            label = row.label,
            valueText = "${cfg.reflectionShadowPercent}%",
            value = cfg.reflectionShadowPercent.toFloat(),
            valueRange = CarouselCustomizationConfig.MIN_REFLECTION_SHADOW_PERCENT.toFloat()..CarouselCustomizationConfig.MAX_REFLECTION_SHADOW_PERCENT.toFloat(),
            focused = isFocused,
            isModifiedFromDefault = cfg.reflectionShadowPercent != def.reflectionShadowPercent,
            accent = accent,
            testTag = "carousel_row_reflection_shadow",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(reflectionShadowPercent = v.roundToInt()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.REFLECTION_SHADOW) }
        )

        CarouselStudioRow.SPECULAR_SHEEN -> StudioToggleRow(
            label = row.label,
            subtitle = if (cfg.activeSpecularSheen) "Glossy top-edge glass sheen & specular bevel highlight" else "Clean matte hardware finish without specular glare",
            checked = cfg.activeSpecularSheen,
            focused = isFocused,
            isModifiedFromDefault = cfg.activeSpecularSheen != def.activeSpecularSheen,
            accent = accent,
            testTag = "carousel_row_specular_sheen",
            onFocus = { onFocusRow(row) },
            onCheckedChange = { enabled -> onUpdateConfig({ it.copy(activeSpecularSheen = enabled) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.SPECULAR_SHEEN) }
        )

        CarouselStudioRow.BACKDROP_BRIGHTNESS -> StudioSliderRow(
            label = row.label,
            valueText = "${cfg.backdropBrightnessPercent}%",
            value = cfg.backdropBrightnessPercent.toFloat(),
            valueRange = CarouselCustomizationConfig.MIN_BACKDROP_BRIGHTNESS_PERCENT.toFloat()..CarouselCustomizationConfig.MAX_BACKDROP_BRIGHTNESS_PERCENT.toFloat(),
            focused = isFocused,
            isModifiedFromDefault = cfg.backdropBrightnessPercent != def.backdropBrightnessPercent,
            accent = accent,
            testTag = "carousel_row_backdrop_brightness",
            onFocus = { onFocusRow(row) },
            onValueChange = { v -> onUpdateConfig({ it.copy(backdropBrightnessPercent = v.roundToInt()) }, false) },
            onResetSingle = { onResetSingleControl(CarouselControlId.BACKDROP_BRIGHTNESS) }
        )
    }
}
