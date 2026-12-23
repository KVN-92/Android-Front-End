package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.ui.theme.LauncherColors

/**
 * Testing-only virtual controller rendered at the bottom of SIMULATED_DUAL_PORTRAIT mode.
 * Emits the exact same ControllerCommand events as physical gamepad hardware.
 */
@Composable
fun VirtualControllerStrip(
    onCommand: (ControllerCommand) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherColors.Background)
            .border(width = 1.dp, color = LauncherColors.BorderSubtle)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Shoulder & System Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShoulderButton("LB") { onCommand(ControllerCommand.PREV_HUB) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SystemPill("HOME", Icons.Rounded.Home) { onCommand(ControllerCommand.HOME) }
                SystemPill("START", null) { onCommand(ControllerCommand.TOGGLE_QUICK_PANEL) }
            }
            ShoulderButton("RB") { onCommand(ControllerCommand.NEXT_HUB) }
        }

        // D-Pad (Left) and A/B Face Buttons (Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // D-Pad Cluster
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                DpadButton(
                    icon = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Up",
                    modifier = Modifier.align(Alignment.TopCenter)
                ) { onCommand(ControllerCommand.MOVE_UP) }
                DpadButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Down",
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) { onCommand(ControllerCommand.MOVE_DOWN) }
                DpadButton(
                    icon = Icons.Rounded.KeyboardArrowLeft,
                    contentDescription = "Left",
                    modifier = Modifier.align(Alignment.CenterStart)
                ) { onCommand(ControllerCommand.MOVE_LEFT) }
                DpadButton(
                    icon = Icons.Rounded.KeyboardArrowRight,
                    contentDescription = "Right",
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) { onCommand(ControllerCommand.MOVE_RIGHT) }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "SIMULATOR PAD",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = "A=Confirm • B=Back",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
            }

            // A / B Face Buttons (matches KEYCODE_BUTTON_A = Confirm, KEYCODE_BUTTON_B = Back)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FaceButton(
                    label = "B",
                    accent = LauncherColors.AccentAmber,
                    onClick = { onCommand(ControllerCommand.BACK) }
                )
                FaceButton(
                    label = "A",
                    accent = LauncherColors.FocusCyan,
                    onClick = { onCommand(ControllerCommand.CONFIRM) }
                )
            }
        }
    }
}

@Composable
private fun ShoulderButton(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .width(62.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(LauncherColors.SurfaceVariant)
            .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = LauncherColors.TextPrimary)
    }
}

@Composable
private fun SystemPill(label: String, icon: ImageVector?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(LauncherColors.Surface)
            .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(13.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = LauncherColors.FocusCyan,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
    }
}

@Composable
private fun DpadButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(LauncherColors.SurfaceVariant)
            .border(1.dp, LauncherColors.BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = LauncherColors.TextPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FaceButton(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.22f))
            .border(1.5.dp, accent, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = accent
        )
    }
}
