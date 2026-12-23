package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.ui.theme.LauncherColors

@Composable
fun AppShortcutCard(
    appInfo: InstalledAppInfo,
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
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LauncherColors.SurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (appInfo.icon != null) {
                    Image(
                        bitmap = appInfo.icon,
                        contentDescription = appInfo.shortcut.label,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = appInfo.shortcut.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (appInfo.shortcut.isGame) "GAME" else "APP",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (appInfo.shortcut.isGame) LauncherColors.FocusCyan else LauncherColors.TextMuted
                )
            }
        }
    }
}
