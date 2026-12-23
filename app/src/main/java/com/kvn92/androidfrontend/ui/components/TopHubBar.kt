package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.ui.theme.LauncherColors

@Composable
fun TopHubBar(
    activeHub: LauncherHub,
    systemStatus: SystemStatusSnapshot,
    compact: Boolean,
    onSelectHub: (LauncherHub) -> Unit,
    onOpenQuickPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(LauncherColors.BackgroundElevated)
            .border(
                width = 0.5.dp,
                color = LauncherColors.BorderSubtle
            )
            .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 6.dp else 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                ShoulderHint("LB")
            }
            LauncherHub.entries.forEach { hub ->
                val selected = hub == activeHub
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (selected) LauncherColors.FocusCyanSoft
                            else LauncherColors.BackgroundElevated
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) LauncherColors.FocusCyan else LauncherColors.BorderSubtle.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable(interactionSource = interaction, indication = null) {
                            onSelectHub(hub)
                        }
                        .padding(horizontal = if (compact) 7.dp else 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = hub.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) LauncherColors.FocusCyan else LauncherColors.TextSecondary
                    )
                }
            }
            if (!compact) {
                ShoulderHint("RB")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (systemStatus.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery",
                        tint = if (systemStatus.isCharging) LauncherColors.StatusGreen else LauncherColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${systemStatus.batteryPercent}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Text(
                    text = systemStatus.clockText,
                    style = MaterialTheme.typography.labelMedium,
                    color = LauncherColors.TextPrimary
                )
            }

            val interaction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(LauncherColors.SurfaceVariant)
                    .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(8.dp))
                    .clickable(interactionSource = interaction, indication = null, onClick = onOpenQuickPanel)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Quick Panel",
                    tint = LauncherColors.FocusCyan,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (compact) "Quick" else "Quick [Start]",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun ShoulderHint(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(LauncherColors.SurfaceVariant)
            .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = LauncherColors.TextMuted
        )
    }
}
