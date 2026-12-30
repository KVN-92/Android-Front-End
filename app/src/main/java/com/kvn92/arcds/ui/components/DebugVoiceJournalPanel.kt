package com.kvn92.arcds.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.debug.DebugInlineEditorState
import com.kvn92.arcds.core.debug.DebugInspectorUiState
import com.kvn92.arcds.core.debug.DebugStyleInspectorController
import com.kvn92.arcds.core.debug.DebugVoiceJournalEntry
import com.kvn92.arcds.core.debug.DebugVoiceTag
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors

@Composable
fun DebugVoiceJournalTab(
    state: DebugInspectorUiState,
    controller: DebugStyleInspectorController,
    accentColor: Color,
    isOnSecondaryScreen: Boolean,
    onHoldTalkStart: (isAppend: Boolean) -> Unit,
    onHoldTalkEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val voice = state.voiceState

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Live recording & transcript preview card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (voice.isRecording) LauncherColors.StatusRed.copy(alpha = 0.14f)
                    else Color.White.copy(alpha = 0.04f)
                )
                .border(
                    width = if (voice.isRecording) 1.2.dp else 0.8.dp,
                    color = if (voice.isRecording) LauncherColors.StatusRed.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (voice.isRecording) {
                        if (voice.isAppendMode) "RECORDING • APPENDING TO LAST NOTE" else "RECORDING • LIVE TRANSCRIPTION"
                    } else {
                        "VOICE JOURNAL • HOLD TALK OR L3"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (voice.isRecording) LauncherColors.StatusRed else accentColor
                )
                Text(
                    text = "${state.journalEntries.size} notes",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily, fontSize = 10.sp),
                    color = LauncherColors.TextSecondary
                )
            }

            if (voice.isRecording) {
                ConsoleSegmentedBar(
                    progress = voice.rmsLevel.coerceIn(0.08f, 1f),
                    accentColor = LauncherColors.StatusRed,
                    segments = 18,
                    height = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val previewText = voice.combinedLivePreview.ifBlank {
                voice.statusMessage
                    ?: "Tip: Start speaking with \"Bug...\", \"Fix...\", \"Feature...\", or \"UI...\" to auto-tag. Pauses auto-stitch while held."
            }
            Text(
                text = previewText,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = if (voice.combinedLivePreview.isNotBlank()) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            // Offline speech pack hint + instant Type Note fallback
            if (voice.showOfflineHint) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LauncherColors.AccentAmber.copy(alpha = 0.14f))
                        .border(0.8.dp, LauncherColors.AccentAmber.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Offline speech hint",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Offline speech not ready: install Google Offline Speech pack in Android Settings, or tap Type Note.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = LauncherColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Category tags row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DebugVoiceTag.entries.forEach { tag ->
                DebugChipButton(
                    label = tag.badgeText,
                    selected = state.activeVoiceTag == tag,
                    accentColor = voiceTagColor(tag),
                    onClick = { controller.setActiveVoiceTag(tag) },
                    testTag = "debug_voice_tag_${tag.name.lowercase()}"
                )
            }
        }

        // Hold-to-Talk + Append + Type Note + Screenshot + Share row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DebugHoldToTalkButton(
                label = "Hold to Talk",
                isRecording = voice.isRecording && !voice.isAppendMode,
                rmsLevel = voice.rmsLevel,
                accentColor = accentColor,
                onHoldStart = { onHoldTalkStart(false) },
                onHoldEnd = onHoldTalkEnd,
                testTag = "debug_journal_hold_new"
            )
            if (state.journalEntries.isNotEmpty()) {
                DebugHoldToTalkButton(
                    label = "Hold Append",
                    isRecording = voice.isRecording && voice.isAppendMode,
                    rmsLevel = voice.rmsLevel,
                    accentColor = LauncherColors.AccentAmber,
                    onHoldStart = { onHoldTalkStart(true) },
                    onHoldEnd = onHoldTalkEnd,
                    testTag = "debug_journal_hold_append"
                )
            }
            DebugChipButton(
                label = "Type Note",
                selected = false,
                accentColor = accentColor,
                icon = Icons.Rounded.Keyboard,
                onClick = { controller.openInlineEditorForNewNote() },
                testTag = "debug_journal_type_note"
            )
            DebugChipButton(
                label = "Snap PNG",
                selected = false,
                accentColor = LauncherColors.StatusGreen,
                icon = Icons.Rounded.CameraAlt,
                onClick = { controller.snapTargetScreenshot() },
                testTag = "debug_journal_snap_png"
            )
            DebugChipButton(
                label = "Share Journal",
                selected = false,
                accentColor = accentColor,
                icon = Icons.Rounded.Share,
                onClick = { controller.shareLatestLog(journalOnly = true) },
                testTag = "debug_journal_share"
            )
        }

        // Recorded entries timeline
        if (state.journalEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.03f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No voice or typed notes yet. Hold Talk (or L3) to capture live observations stamped with screen, console, item, and resolution.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.journalEntries.forEach { entry ->
                    DebugJournalEntryCard(
                        entry = entry,
                        onCycleTag = {
                            val tags = DebugVoiceTag.entries
                            val next = tags[(tags.indexOf(entry.category) + 1) % tags.size]
                            controller.updateJournalEntryTag(entry.id, next)
                        },
                        onEdit = { controller.openInlineEditorForEntry(entry) },
                        onDelete = { controller.deleteJournalEntry(entry.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DebugJournalEntryCard(
    entry: DebugVoiceJournalEntry,
    onCycleTag: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tagColor = voiceTagColor(entry.category)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.8.dp, tagColor.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(5.dp))
                        .background(tagColor.copy(alpha = 0.22f))
                        .border(0.8.dp, tagColor, RoundedCornerShape(5.dp))
                        .consoleClickable(onClick = onCycleTag)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = entry.category.badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = tagColor
                    )
                }
                Text(
                    text = "${entry.targetScreen.shortLabel} • ${entry.pageLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .consoleClickable(onClick = onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit journal note",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .consoleClickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete journal note",
                        tint = LauncherColors.StatusRed.copy(alpha = 0.85f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Text(
            text = entry.transcriptText,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = LauncherColors.TextPrimary
        )

        val metaParts = buildList {
            add(entry.formattedTimestamp.substringAfter(' '))
            if (entry.activeConsoleName.isNotBlank()) add(entry.activeConsoleName)
            if (entry.focusedItemLabel.isNotBlank()) add(entry.focusedItemLabel.take(28))
            if (entry.activeViewEngine.isNotBlank()) add(entry.activeViewEngine)
            if (!entry.screenshotFileName.isNullOrBlank()) add("PNG:${entry.screenshotFileName}")
        }
        Text(
            text = metaParts.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp
            ),
            color = LauncherColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact inline editor bar placed cleanly at the top of the drawer or above the Console Keyboard
 * so typing/editing notes or hex colors never collides with Screen 2's full-screen keyboard.
 */
@Composable
fun DebugInlineEditBar(
    editor: DebugInlineEditorState,
    accentColor: Color,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onOpenConsoleKeyboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (!editor.isOpen) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xF50A0F1A))
            .border(1.2.dp, accentColor.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = editor.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onOpenConsoleKeyboard != null) {
                DebugChipButton(
                    label = "Pad Keys",
                    selected = false,
                    accentColor = accentColor,
                    icon = Icons.Rounded.Keyboard,
                    onClick = onOpenConsoleKeyboard,
                    testTag = "debug_inline_editor_pad_keys"
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF101827))
                    .border(1.dp, accentColor.copy(alpha = 0.50f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = editor.text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = LauncherColors.TextPrimary,
                        fontSize = 13.sp
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debug_inline_editor_input")
                )
            }
            DebugChipButton(
                label = "Save",
                selected = true,
                accentColor = LauncherColors.StatusGreen,
                icon = Icons.Rounded.Check,
                onClick = onSave,
                testTag = "debug_inline_editor_save"
            )
            DebugChipButton(
                label = "Cancel",
                selected = false,
                accentColor = LauncherColors.StatusRed,
                icon = Icons.Rounded.Close,
                onClick = onCancel,
                testTag = "debug_inline_editor_cancel"
            )
        }
    }
}

fun voiceTagColor(tag: DebugVoiceTag): Color = when (tag) {
    DebugVoiceTag.BUG -> LauncherColors.StatusRed
    DebugVoiceTag.FIX -> LauncherColors.AccentAmber
    DebugVoiceTag.FEATURE -> LauncherColors.StatusGreen
    DebugVoiceTag.UI -> LauncherColors.FocusCyan
}
