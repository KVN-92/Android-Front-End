package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

/**
 * Sculpted Hardware Deck Plate for console platforms with dual-tone platform accents,
 * etched hardware line-art emblem, optional hardware photo/logo slots, and HUD ROM counter.
 */
@Composable
fun ConsoleFolderCard(
    console: ConsoleInfo,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileHeight: Dp = 138.dp,
    stageHeight: Dp = 96.dp,
    footerHeight: Dp = 42.dp
) {
    val style = ConsolePlatformPalette.forConsoleId(console.id)
    val theme = LocalConsoleTheme.current

    CompositionLocalProvider(LocalPlatformStyle provides style) {
        FocusFrame(
            focused = focused,
            onClick = onClick,
            modifier = modifier,
            cornerRadius = 15.dp,
            accentColor = style.primaryAccent,
            surfaceColor = theme.glassSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(tileHeight)
            ) {
                // Upper Hardware Showcase Stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stageHeight)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    style.primaryAccent.copy(alpha = 0.28f),
                                    theme.surfaceVariant,
                                    style.secondaryAccent.copy(alpha = 0.20f)
                                )
                            )
                        )
                ) {
                    // Geometric hardware trace & diagonal sheen lines
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.05f),
                            start = Offset(size.width * 0.12f, size.height),
                            end = Offset(size.width * 0.62f, 0f),
                            strokeWidth = 28.dp.toPx()
                        )
                        drawLine(
                            color = style.primaryAccent.copy(alpha = 0.28f),
                            start = Offset(0f, size.height * 0.88f),
                            end = Offset(size.width * 0.42f, size.height * 0.88f),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = style.secondaryAccent.copy(alpha = 0.16f),
                            radius = size.height * 0.56f,
                            center = Offset(size.width * 0.84f, size.height * 0.78f)
                        )
                    }

                    if (!console.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = console.photoUrl,
                            contentDescription = console.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.46f),
                                            Color.Black.copy(alpha = 0.20f),
                                            Color.Black.copy(alpha = 0.70f)
                                        )
                                    )
                                )
                        )
                    } else {
                        // Subtle embossed monogram watermark behind etched line-art
                        Text(
                            text = style.monogram,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp
                            ),
                            color = Color.White.copy(alpha = if (focused) 0.13f else 0.07f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, bottom = 14.dp)
                        )
                    }

                    // Etched hardware silhouette emblem
                    ConsoleHardwareEmblem(
                        consoleId = console.id,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = if (!console.photoUrl.isNullOrBlank()) {
                            if (focused) 0.65f else 0.36f
                        } else {
                            if (focused) 0.96f else 0.64f
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp, top = 16.dp, bottom = 4.dp)
                            .size(width = 76.dp, height = (stageHeight * 0.66f).coerceIn(38.dp, 60.dp))
                    )

                    // Top-left machined console emblem / logo slot
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.64f))
                            .border(1.dp, style.primaryAccent.copy(alpha = 0.58f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!console.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = console.logoUrl,
                                contentDescription = console.shortName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .height(13.dp)
                                    .widthIn(max = 44.dp)
                            )
                        } else {
                            Text(
                                text = console.shortName,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = style.primaryAccent,
                                maxLines = 1
                            )
                        }
                    }

                    // Top-right tabular ROM count pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.64f))
                            .border(1.dp, theme.glassBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${console.gameCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextPrimary,
                            maxLines = 1
                        )
                    }

                    // Bottom-left era / year badge
                    Text(
                        text = if (console.releaseYear > 0) "${console.releaseYear}" else style.eraLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = LauncherColors.TextPrimary.copy(alpha = 0.80f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                // Lower Metadata Plate
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(footerHeight)
                        .background(theme.backgroundElevated.copy(alpha = 0.94f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = console.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (console.releaseYear > 0) {
                            "${console.manufacturer} • ${style.eraLabel}"
                        } else {
                            console.manufacturer
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = style.primaryAccent.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
