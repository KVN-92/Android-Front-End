package com.kvn92.arcds.ui.components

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
import androidx.compose.runtime.remember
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
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme

private val AppCardTileShape6 = RoundedCornerShape(6.dp)
private val AppCardIconShape8 = RoundedCornerShape(8.dp)
private val AppCardIconFrameShape14 = RoundedCornerShape(14.dp)
private val AppCardIconShape12 = RoundedCornerShape(12.dp)
private val AppCardBannerScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Black.copy(alpha = 0.06f),
        Color.Black.copy(alpha = 0.24f),
        Color.Black.copy(alpha = 0.84f)
    )
)

@Composable
fun AppShortcutCard(
    appInfo: InstalledAppInfo,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    tileHeight: Dp? = null,
    cleanConsoleTile: Boolean = false
) {
    PinpointTelemetry.recordRecomposition("AppShortcutCard")
    val theme = LocalConsoleTheme.current
    val accent = if (appInfo.shortcut.isGame) Color(0xFF2DD4BF) else LauncherColors.FocusCyan
    val iconBoxSize = if (tileHeight != null) (tileHeight * 0.50f).coerceIn(28.dp, 58.dp) else 52.dp
    val iconSize = iconBoxSize * 0.90f
    val elevatedBg = theme.backgroundElevated
    val surfaceVariantBg = theme.surfaceVariant
    val unfocusedCleanBg = remember(elevatedBg) { elevatedBg.copy(alpha = 0.88f) }
    val unfocusedStandardBg = remember(accent) { accent.copy(alpha = 0.04f) }
    val focusedCleanTileBgBrush = if (focused && cleanConsoleTile) {
        remember(accent, elevatedBg) {
            Brush.verticalGradient(
                colors = listOf(
                    accent.copy(alpha = 0.18f),
                    elevatedBg.copy(alpha = 0.88f)
                )
            )
        }
    } else null
    val focusedStandardTileBgBrush = if (focused && !cleanConsoleTile) {
        remember(accent) {
            Brush.verticalGradient(
                colors = listOf(
                    accent.copy(alpha = 0.15f),
                    Color.Transparent
                )
            )
        }
    } else null
    val focusedIconWellBgBrush = if (focused && !cleanConsoleTile) {
        remember(accent, surfaceVariantBg) {
            Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = 0.30f),
                    surfaceVariantBg
                )
            )
        }
    } else null

    FocusFrame(
        focused = focused,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        cornerRadius = if (cleanConsoleTile) 6.dp else 12.dp,
        accentColor = accent,
        surfaceColor = theme.surface
    ) {
        if (cleanConsoleTile) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (tileHeight != null) Modifier.height(tileHeight) else Modifier)
                    .then(
                        if (focusedCleanTileBgBrush != null) {
                            Modifier.background(focusedCleanTileBgBrush)
                        } else {
                            Modifier.background(unfocusedCleanBg)
                        }
                    )
                    .border(
                        width = 0.75.dp,
                        color = if (focused) accent.copy(alpha = 0.55f) else theme.glassRimLight.copy(alpha = 0.35f),
                        shape = AppCardTileShape6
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
                            .background(AppCardBannerScrimBrush)
                    )
                    Text(
                        text = appInfo.shortcut.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = if (tileHeight != null && tileHeight < 86.dp) 10.sp else 11.sp
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 5.dp, vertical = 4.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 5.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                    ) {
                        Box(
                            modifier = Modifier.size(iconBoxSize),
                            contentAlignment = Alignment.Center
                        ) {
                            if (appInfo.icon != null) {
                                Image(
                                    bitmap = appInfo.icon,
                                    contentDescription = appInfo.shortcut.label,
                                    modifier = Modifier
                                        .size(iconSize)
                                        .clip(AppCardIconShape8)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = LauncherColors.TextSecondary,
                                    modifier = Modifier.size(iconSize * 0.68f)
                                )
                            }
                        }

                        Text(
                            text = appInfo.shortcut.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = if (tileHeight != null && tileHeight < 86.dp) 10.sp else 11.sp
                            ),
                            color = if (focused) Color.White else LauncherColors.TextPrimary.copy(alpha = 0.88f),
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
                            .padding(3.5.dp)
                            .clip(ConsolePlateShapes.Badge)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(0.75.dp, accent.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
                            .padding(horizontal = 3.5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }

                if (appInfo.shortcut.isPinnedToHome) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.5.dp)
                            .clip(ConsolePlateShapes.Badge)
                            .background(if (appInfo.banner != null) Color.Black.copy(alpha = 0.60f) else Color.Transparent)
                            .padding(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (tileHeight != null) Modifier.height(tileHeight) else Modifier)
                    .then(
                        if (focusedStandardTileBgBrush != null) {
                            Modifier.background(focusedStandardTileBgBrush)
                        } else {
                            Modifier.background(unfocusedStandardBg)
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(iconBoxSize)
                        .clip(AppCardIconFrameShape14)
                        .then(
                            if (focusedIconWellBgBrush != null) {
                                Modifier.background(focusedIconWellBgBrush)
                            } else {
                                Modifier.background(surfaceVariantBg)
                            }
                        )
                        .border(
                            1.dp,
                            if (focused) accent.copy(alpha = 0.5f) else theme.glassBorder,
                            AppCardIconFrameShape14
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (appInfo.icon != null) {
                        Image(
                            bitmap = appInfo.icon,
                            contentDescription = appInfo.shortcut.label,
                            modifier = Modifier
                                .size(iconSize)
                                .clip(AppCardIconShape12)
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
                            .clip(ConsolePlateShapes.Badge)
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
