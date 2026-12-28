package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.shizuku.PendingAutoCloseCountdown
import com.kvn92.androidfrontend.core.shizuku.ShizukuRebootReminder
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Non-blocking 5-second grace timer banner shown on return to launcher when Shizuku
 * Auto-Close on Return is enabled. Lets players cancel an accidental Home tap immediately.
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
