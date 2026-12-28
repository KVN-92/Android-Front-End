package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.core.shizuku.PendingAutoCloseCountdown
import com.kvn92.androidfrontend.core.shizuku.ShizukuRebootReminder
import com.kvn92.androidfrontend.core.shizuku.TrackedEmulatorSession
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors

enum class RunningEmulatorSwitchAction {
    CLOSE_AND_PLAY,
    CONTINUE_KEEP_RUNNING,
    CANCEL
}

data class RunningEmulatorSwitchPromptState(
    val game: GameItem,
    val overrideRomUri: String? = null,
    val sessionsToClose: List<TrackedEmulatorSession>,
    val isSameEmulatorDifferentGame: Boolean,
    val sameEmulatorName: String? = null,
    val focusedActionIndex: Int = 0
) {
    val availableActions: List<RunningEmulatorSwitchAction> = listOf(
        RunningEmulatorSwitchAction.CLOSE_AND_PLAY,
        RunningEmulatorSwitchAction.CONTINUE_KEEP_RUNNING,
        RunningEmulatorSwitchAction.CANCEL
    )
}

/**
 * Controller-first prompt shown when launching a different game while one or more emulators
 * are still running in the background (with Shizuku active).
 * Lets the player either close/restart background emulators for more RAM & GPU resources,
 * or continue playing while keeping background emulators running.
 */
@Composable
fun RunningEmulatorSwitchDialog(
    state: RunningEmulatorSwitchPromptState,
    onCloseAndPlay: () -> Unit,
    onContinueKeepRunning: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = state.availableActions
    val safeFocus = state.focusedActionIndex.coerceIn(0, actions.lastIndex)
    val artUrl = state.game.boxArtUrl ?: state.game.heroArtUrl
    val runningNames = state.sessionsToClose
        .map { "${it.displayName} (${it.gameTitle})" }
        .distinct()
        .joinToString(", ")

    val title = if (state.isSameEmulatorDifferentGame) {
        "${state.sameEmulatorName ?: "Emulator"} Is Already Running"
    } else if (state.sessionsToClose.size == 1) {
        "Background Emulator Running"
    } else {
        "${state.sessionsToClose.size} Emulators Running"
    }

    val bodyText = if (state.isSameEmulatorDifferentGame) {
        val emu = state.sameEmulatorName ?: "This emulator"
        "$emu is currently running another game in the background. Restart it so ${state.game.displayTitle} boots cleanly with full resources, or continue anyway."
    } else {
        "Close background emulators to free RAM and GPU resources for ${state.game.displayTitle}, or keep them running while you play. Screen 2 emulators are never closed."
    }

    BackHandler(enabled = true) { onCancel() }

    ConsoleModalFrame(
        title = title,
        subtitle = "Next: ${state.game.displayTitle}",
        accentColor = LauncherColors.FocusCyan,
        onDismiss = onCancel,
        maxWidth = 540.dp,
        maxHeight = 450.dp,
        modifier = modifier.testTag("running_emulator_switch_dialog"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(LauncherColors.FocusCyan.copy(alpha = 0.14f))
                    .border(1.dp, LauncherColors.FocusCyan.copy(alpha = 0.55f), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = state.game.displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = "Running emulator",
                        tint = LauncherColors.FocusCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    ) {
        Text(
            text = bodyText,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = LauncherColors.TextPrimary
        )

        if (runningNames.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LauncherColors.StatusGreen.copy(alpha = 0.10f))
                    .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.40f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RUNNING",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.5.sp
                    ),
                    color = LauncherColors.StatusGreen
                )
                Text(
                    text = runningNames,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = LauncherColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            actions.forEachIndexed { idx, action ->
                val focused = idx == safeFocus
                when (action) {
                    RunningEmulatorSwitchAction.CLOSE_AND_PLAY -> {
                        val label = if (state.isSameEmulatorDifferentGame) {
                            "Restart ${state.sameEmulatorName ?: "Emulator"} & Play"
                        } else if (state.sessionsToClose.size == 1) {
                            "Close ${state.sessionsToClose.first().displayName} & Play"
                        } else {
                            "Close Other Emulators & Play"
                        }
                        ConsoleModalActionButton(
                            glyphButton = "A",
                            label = label,
                            icon = if (state.isSameEmulatorDifferentGame) Icons.Rounded.RestartAlt else Icons.Rounded.PowerSettingsNew,
                            accentColor = LauncherColors.StatusGreen,
                            focused = focused,
                            onClick = onCloseAndPlay,
                            modifier = Modifier.testTag("switch_prompt_close_and_play")
                        )
                    }
                    RunningEmulatorSwitchAction.CONTINUE_KEEP_RUNNING -> {
                        val label = if (state.isSameEmulatorDifferentGame) {
                            "Continue Anyway"
                        } else {
                            "Continue & Keep Running"
                        }
                        ConsoleModalActionButton(
                            glyphButton = "X",
                            label = label,
                            icon = Icons.Rounded.PlayArrow,
                            accentColor = LauncherColors.FocusCyan,
                            focused = focused,
                            onClick = onContinueKeepRunning,
                            modifier = Modifier.testTag("switch_prompt_keep_running")
                        )
                    }
                    RunningEmulatorSwitchAction.CANCEL -> {
                        ConsoleModalActionButton(
                            glyphButton = "B",
                            label = "Cancel",
                            icon = null,
                            accentColor = LauncherColors.TextSecondary,
                            focused = focused,
                            onClick = onCancel,
                            modifier = Modifier.testTag("switch_prompt_cancel")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Legacy banner retained for binary compatibility; return auto-close is disabled.
 */
@Composable
fun ShizukuReturnGraceBanner(
    countdown: PendingAutoCloseCountdown,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(LauncherColors.BackgroundElevated.copy(alpha = 0.96f))
            .border(1.5.dp, LauncherColors.AccentAmber.copy(alpha = 0.85f), ConsolePlateShapes.Banner)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("shizuku_return_grace_banner"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                tint = LauncherColors.AccentAmber,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Closing ${countdown.session.displayName} in ${countdown.secondsRemaining}s",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${countdown.session.gameTitle} • Keep open if you plan to resume",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ConsoleActionPillButton(
                label = "Keep Running",
                accentColor = LauncherColors.AccentAmber,
                onClick = onCancel,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shizuku_cancel_auto_close_button")
            )
        }
        ConsoleSegmentedBar(
            progress = countdown.progressFraction,
            accentColor = LauncherColors.AccentAmber,
            segments = countdown.totalSeconds.coerceIn(5, 10),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Quiet, one-time post-reboot reminder shown ONLY to users who previously authorized Shizuku
 * when Wireless Debugging stopped after a device reboot.
 */
@Composable
fun ShizukuRebootReminderBanner(
    reminder: ShizukuRebootReminder,
    onOpenShizuku: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(LauncherColors.BackgroundElevated.copy(alpha = 0.95f))
            .border(1.dp, LauncherColors.FocusCyan.copy(alpha = 0.65f), ConsolePlateShapes.Banner)
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag("shizuku_reboot_reminder_banner"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = null,
            tint = LauncherColors.FocusCyan,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = reminder.message,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = LauncherColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        ConsoleActionPillButton(
            label = "Open Shizuku",
            accentColor = LauncherColors.FocusCyan,
            onClick = onOpenShizuku,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("shizuku_reboot_open_button")
        )
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(ConsolePlateShapes.Chip)
                .background(Color.White.copy(alpha = 0.06f))
                .consoleClickable(onClick = onDismiss)
                .padding(8.dp)
                .testTag("shizuku_reboot_dismiss_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss reminder",
                tint = LauncherColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
