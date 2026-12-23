package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.StreamShortcut
import com.kvn92.androidfrontend.ui.theme.LauncherColors

@Composable
fun StreamShortcutCard(
    shortcut: StreamShortcut,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 12.dp,
        surfaceColor = LauncherColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (shortcut.isInstalled) LauncherColors.FocusCyanSoft
                            else LauncherColors.SurfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cast,
                        contentDescription = null,
                        tint = if (shortcut.isInstalled) LauncherColors.FocusCyan else LauncherColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (shortcut.isInstalled) LauncherColors.StatusGreen.copy(alpha = 0.18f)
                            else LauncherColors.AccentAmberSoft
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (shortcut.isInstalled) "READY" else "SLOT",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (shortcut.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                    )
                }
            }

            Text(
                text = shortcut.label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = shortcut.hostHint,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
