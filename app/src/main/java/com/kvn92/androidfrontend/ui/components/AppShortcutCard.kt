package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme

@Composable
fun AppShortcutCard(
    appInfo: InstalledAppInfo,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileHeight: Dp? = null,
    cleanConsoleTile: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val accent = if (appInfo.shortcut.isGame) Color(0xFF2DD4BF) else LauncherColors.FocusCyan
    val iconBoxSize = if (tileHeight != null) (tileHeight * 0.48f).coerceIn(32.dp, 68.dp) else 54.dp
    val iconSize = iconBoxSize * 0.84f

    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 13.dp,
        accentColor = accent,
        surfaceColor = theme.glassSurface
    ) {
        if (cleanConsoleTile) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (tileHeight != null) Modifier.height(tileHeight) else Modifier)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = if (focused) 0.16f else 0.05f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                if (appInfo.banner != null) {
                    Image(
                        bitmap = appInfo.banner,
                        contentDescription = appInfo.shortcut.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.10f),
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Black.copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )
                    Text(
                        text = appInfo.shortcut.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = if (tileHeight != null && tileHeight < 100.dp) 10.5.sp else 12.sp
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(iconBoxSize)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            accent.copy(alpha = if (focused) 0.30f else 0.14f),
                                            theme.surfaceVariant
                                        )
                                    )
                                )
                                .border(
                                    1.dp,
                                    if (focused) accent.copy(alpha = 0.5f) else theme.glassBorder,
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (appInfo.icon != null) {
                                Image(
                                    bitmap = appInfo.icon,
                                    contentDescription = appInfo.shortcut.label,
                                    modifier = Modifier
                                        .size(iconSize)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = LauncherColors.TextSecondary,
                                    modifier = Modifier.size(iconSize * 0.62f)
                                )
                            }
                        }

                        Text(
                            text = appInfo.shortcut.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (tileHeight != null && tileHeight < 100.dp) 11.sp else 12.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                appInfo.shortcut.preferredScreen.shortBadge?.let { badge ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(0.8.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }

                if (appInfo.shortcut.isPinnedToHome) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (appInfo.banner != null) Color.Black.copy(alpha = 0.58f) else Color.Transparent)
                            .padding(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (tileHeight != null) Modifier.height(tileHeight) else Modifier)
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
                        .size(iconBoxSize)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (focused) 0.30f else 0.14f),
                                    theme.surfaceVariant
                                )
                            )
                        )
                        .border(
                            1.dp,
                            if (focused) accent.copy(alpha = 0.5f) else theme.glassBorder,
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (appInfo.icon != null) {
                        Image(
                            bitmap = appInfo.icon,
                            contentDescription = appInfo.shortcut.label,
                            modifier = Modifier
                                .size(iconSize)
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
}
