package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.ui.theme.LauncherColors

@Composable
fun AppShortcutCard(
    appInfo: InstalledAppInfo,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (appInfo.shortcut.isGame) Color(0xFF2DD4BF) else LauncherColors.FocusCyan

    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 13.dp,
        accentColor = accent,
        surfaceColor = LauncherColors.GlassSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (focused) 0.14f else 0.05f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (focused) 0.30f else 0.14f),
                                LauncherColors.SurfaceVariant
                            )
                        )
                    )
                    .border(
                        1.dp,
                        if (focused) accent.copy(alpha = 0.5f) else LauncherColors.GlassBorder,
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (appInfo.icon != null) {
                    Image(
                        bitmap = appInfo.icon,
                        contentDescription = appInfo.shortcut.label,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = appInfo.shortcut.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            when {
                                appInfo.shortcut.isPinnedToHome -> LauncherColors.AccentAmber.copy(alpha = 0.18f)
                                appInfo.shortcut.isGame -> accent.copy(alpha = 0.16f)
                                else -> accent.copy(alpha = 0.08f)
                            }
                        )
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = when {
                            appInfo.shortcut.isPinnedToHome -> "PINNED"
                            appInfo.shortcut.isGame -> "GAME"
                            else -> "APP"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = when {
                            appInfo.shortcut.isPinnedToHome -> LauncherColors.AccentAmber
                            appInfo.shortcut.isGame -> accent
                            else -> LauncherColors.TextMuted
                        }
                    )
                }
            }
        }
    }
}
