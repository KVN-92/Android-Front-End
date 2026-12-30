package com.kvn92.arcds.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.arcds.core.debug.DebugDisplayProfile
import com.kvn92.arcds.core.debug.DebugInspectorTab
import com.kvn92.arcds.core.debug.DebugInspectorUiState
import com.kvn92.arcds.core.debug.DebugStyleInspectorController
import com.kvn92.arcds.core.debug.DebugStylePageId
import com.kvn92.arcds.core.debug.DebugTargetScreen
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import kotlin.math.roundToInt

/**
 * Top drop-down transparent Debug Style Inspector & Voice Journal drawer.
 * Touch controls the drawer while gamepad input stays live on the target screen.
 * In Peek mode (and outside the drawer bounds), touches pass straight through to the app.
 */
@Composable
fun DebugStyleInspectorDrawerOverlay(
    hostScreen: DebugTargetScreen,
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    isConsoleKeyboardOpen: Boolean,
    onHoldTalkStart: (isAppend: Boolean) -> Unit,
    onHoldTalkEnd: () -> Unit,
    onOpenConsoleKeyboardForInlineEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = state.shouldRenderDrawerOn(hostScreen)
    if (!visible) return

    val accentColor = LocalConsoleTheme.current.primaryAccent
    val isDualMode = state.runtimeContext.displayProfile == DebugDisplayProfile.DUAL_SCREEN
    val isOnSecondary = hostScreen == DebugTargetScreen.SECONDARY

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(120f)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter
    ) {
        if (state.isPeekHidden) {
            // Thin top-center Peek pill — zero scrim, full outside touch pass-through!
            Row(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE0090E18))
                    .border(1.2.dp, accentColor.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("debug_peek_pill"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .consoleClickable { controller.togglePeekHidden() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("debug_peek_expand_button"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "Expand Debug Drawer",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${state.targetScreen.shortLabel}: ${state.activePageId.displayName}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 180.dp)
                    )
                }

                DebugHoldToCompareButton(
                    isComparing = state.isComparingOriginal,
                    accentColor = accentColor,
                    onComparingChanged = { controller.setComparingOriginal(it) }
                )

                DebugHoldToTalkButton(
                    label = "Talk",
                    isRecording = state.voiceState.isRecording,
                    rmsLevel = state.voiceState.rmsLevel,
                    accentColor = accentColor,
                    onHoldStart = { onHoldTalkStart(false) },
                    onHoldEnd = onHoldTalkEnd,
                    testTag = "debug_peek_hold_talk"
                )

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .consoleClickable { controller.close() }
                        .testTag("debug_peek_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Debug Drawer",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else {
            val heightFraction = when {
                isDualMode && !state.isCompactHeight -> 0.98f
                isDualMode -> 0.90f
                state.isCompactHeight -> 0.50f
                else -> 0.86f
            }
            val bgAlpha = state.drawerOpacity.coerceIn(0.15f, 0.96f)
            val drawerShape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)

            AnimatedVisibility(
                visible = true,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .fillMaxHeight(heightFraction)
                        .padding(horizontal = 6.dp)
                        .clip(drawerShape)
                        .background(Color(0xFF070B14).copy(alpha = bgAlpha))
                        .border(1.2.dp, accentColor.copy(alpha = 0.65f), drawerShape)
                        .consoleClickable(onClick = {}) // swallow taps inside drawer bounds only
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("debug_inspector_drawer_surface"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Header bar: Target Screen + Page Picker + Quick Action Buttons
                    DrawerHeaderBar(
                        state = state,
                        controller = controller,
                        accentColor = accentColor,
                        isDualMode = isDualMode,
                        onHoldTalkStart = { onHoldTalkStart(false) },
                        onHoldTalkEnd = onHoldTalkEnd
                    )

                    // Opacity slider strip + live resolution & diff telemetry
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BG ${(bgAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LauncherColors.TextSecondary
                        )
                        ConsoleMechanicalSlider(
                            value = ((bgAlpha - 0.15f) / (0.96f - 0.15f)).coerceIn(0f, 1f),
                            onValueChange = { f ->
                                controller.setDrawerOpacity(0.15f + f * (0.96f - 0.15f))
                            },
                            accentColor = accentColor,
                            segments = 12,
                            barHeight = 6.dp,
                            touchHeight = 22.dp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${state.activePageOverride.changeCount()} edits • ${state.runtimeContext.displayProfile.label}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = accentColor,
                            maxLines = 1
                        )
                    }

                    // Version rollover prompt banner (after a new build is installed)
                    val rolloverMsg = state.versionRolloverPrompt
                    if (rolloverMsg != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LauncherColors.AccentAmber.copy(alpha = 0.16f))
                                .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = rolloverMsg,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = LauncherColors.TextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DebugChipButton(
                                    label = "Archive & Start Fresh",
                                    selected = true,
                                    accentColor = LauncherColors.StatusGreen,
                                    onClick = { controller.archiveAndStartNewSession() },
                                    testTag = "debug_rollover_archive_clear"
                                )
                                DebugChipButton(
                                    label = "Keep Old Session",
                                    selected = false,
                                    accentColor = LauncherColors.AccentAmber,
                                    onClick = { controller.keepExistingSessionOnNewBuild() },
                                    testTag = "debug_rollover_keep"
                                )
                            }
                        }
                    }

                    // Screen 2 Mic permission banner when prompt appears on Screen 1
                    if (state.voiceState.needsMicPermissionBannerOnSecondary && isOnSecondary) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LauncherColors.FocusCyan.copy(alpha = 0.16f))
                                .border(1.dp, LauncherColors.FocusCyan, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Microphone prompt on Screen 1",
                                tint = LauncherColors.FocusCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Microphone permission dialog opened on Screen 1 — tap Allow there, then hold Talk again.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = LauncherColors.TextPrimary
                            )
                        }
                    }

                    // Compact inline editor inside drawer when Console Keyboard isn't open
                    if (state.inlineEditor.isOpen && !isConsoleKeyboardOpen) {
                        DebugInlineEditBar(
                            editor = state.inlineEditor,
                            accentColor = accentColor,
                            onTextChange = { controller.updateInlineEditorText(it) },
                            onSave = { controller.commitInlineEditor() },
                            onCancel = { controller.dismissInlineEditor() },
                            onOpenConsoleKeyboard = onOpenConsoleKeyboardForInlineEditor
                        )
                    }

                    // 6 Category Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DebugInspectorTab.entries.forEach { tab ->
                            val badge = when (tab) {
                                DebugInspectorTab.JOURNAL ->
                                    if (state.journalEntries.isNotEmpty()) " (${state.journalEntries.size})" else ""
                                DebugInspectorTab.LOG_DIFF ->
                                    if (state.totalStyleChangesCount > 0) " (${state.totalStyleChangesCount})" else ""
                                else -> ""
                            }
                            DebugChipButton(
                                label = "${tab.label}$badge",
                                selected = state.activeTab == tab,
                                accentColor = accentColor,
                                onClick = { controller.setTab(tab) },
                                testTag = "debug_tab_${tab.name.lowercase()}"
                            )
                        }
                    }

                    // Scrollable tab content body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 6.dp)
                    ) {
                        when (state.activeTab) {
                            DebugInspectorTab.LAYOUT -> DebugLayoutTab(state, controller, accentColor)
                            DebugInspectorTab.TYPOGRAPHY -> DebugTypographyTab(state, controller, accentColor)
                            DebugInspectorTab.COLORS_GLASS -> DebugColorsGlassTab(state, controller, accentColor)
                            DebugInspectorTab.ATMOSPHERE -> DebugFxGuidesTab(state, controller, accentColor)
                            DebugInspectorTab.JOURNAL -> DebugVoiceJournalTab(
                                state = state,
                                controller = controller,
                                accentColor = accentColor,
                                isOnSecondaryScreen = isOnSecondary,
                                onHoldTalkStart = onHoldTalkStart,
                                onHoldTalkEnd = onHoldTalkEnd
                            )
                            DebugInspectorTab.LOG_DIFF -> DebugLogExportTab(state, controller, accentColor)
                        }
                    }

                    // Subtle status bar footer
                    val footerMsg = state.voiceState.statusMessage ?: state.statusBanner
                    if (!footerMsg.isNullOrBlank()) {
                        Text(
                            text = footerMsg,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerHeaderBar(
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    accentColor: Color,
    isDualMode: Boolean,
    onHoldTalkStart: () -> Unit,
    onHoldTalkEnd: () -> Unit
) {
    var pageMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Auto/Manual Page Picker Dropdown
        Box {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.22f))
                    .border(1.dp, accentColor, RoundedCornerShape(8.dp))
                    .consoleClickable { pageMenuExpanded = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("debug_page_picker_button"),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${if (state.autoDetectPage) "AUTO" else "LOCK"} • ${state.targetScreen.shortLabel}: ${state.activePageId.displayName}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 200.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Select Page Scope",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = pageMenuExpanded,
                onDismissRequest = { pageMenuExpanded = false },
                modifier = Modifier
                    .background(Color(0xFF0C1220))
                    .heightIn(max = 320.dp)
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Auto-Detect Current Page (${state.runtimeContext.detectedPageFor(state.targetScreen).displayName})",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    },
                    onClick = {
                        controller.selectManualPage(null)
                        pageMenuExpanded = false
                    }
                )
                DebugStylePageId.entries.forEach { page ->
                    val key = com.kvn92.arcds.core.debug.DebugPageProfileKey(page, state.runtimeContext.displayProfile).storageKey
                    val edits = state.profiles[key]?.changeCount() ?: 0
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (edits > 0) "${page.displayName} ($edits edits)" else page.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (page == state.activePageId) accentColor else LauncherColors.TextPrimary
                            )
                        },
                        onClick = {
                            controller.selectManualPage(page)
                            pageMenuExpanded = false
                        }
                    )
                }
            }
        }

        // Dual-Screen Swap Button (Primary <-> 2nd Screen on the fly)
        if (isDualMode) {
            DebugChipButton(
                label = "Swap Screen",
                selected = true,
                accentColor = LauncherColors.AccentAmber,
                icon = Icons.Rounded.SwapHoriz,
                onClick = { controller.swapTargetScreen() },
                testTag = "debug_swap_screen_button"
            )
        }

        // Hold-to-Compare Before/After
        DebugHoldToCompareButton(
            isComparing = state.isComparingOriginal,
            accentColor = accentColor,
            onComparingChanged = { controller.setComparingOriginal(it) }
        )

        // Persistent Hold-to-Talk mic pill in header
        DebugHoldToTalkButton(
            label = "Hold Talk",
            isRecording = state.voiceState.isRecording,
            rmsLevel = state.voiceState.rmsLevel,
            accentColor = accentColor,
            onHoldStart = onHoldTalkStart,
            onHoldEnd = onHoldTalkEnd,
            testTag = "debug_header_hold_talk"
        )

        // Snap PNG Screenshot
        DebugChipButton(
            label = "Snap",
            selected = false,
            accentColor = LauncherColors.StatusGreen,
            icon = Icons.Rounded.CameraAlt,
            onClick = { controller.snapTargetScreenshot() },
            testTag = "debug_header_snap_screenshot"
        )

        // Undo
        if (state.canUndo) {
            DebugChipButton(
                label = "Undo",
                selected = false,
                accentColor = accentColor,
                icon = Icons.Rounded.Undo,
                onClick = { controller.undoLastChange() },
                testTag = "debug_header_undo"
            )
        }

        // Compact / Full height toggle
        DebugChipButton(
            label = if (state.isCompactHeight) "Full" else "Half",
            selected = false,
            accentColor = accentColor,
            icon = Icons.Rounded.Height,
            onClick = { controller.toggleCompactHeight() },
            testTag = "debug_header_height_toggle"
        )

        // Peek hide toggle
        DebugChipButton(
            label = "Peek",
            selected = false,
            accentColor = accentColor,
            icon = Icons.Rounded.Visibility,
            onClick = { controller.togglePeekHidden() },
            testTag = "debug_header_peek_toggle"
        )

        // Close
        DebugChipButton(
            label = "Close",
            selected = false,
            accentColor = LauncherColors.StatusRed,
            icon = Icons.Rounded.Close,
            onClick = { controller.close() },
            testTag = "debug_header_close"
        )
    }
}
