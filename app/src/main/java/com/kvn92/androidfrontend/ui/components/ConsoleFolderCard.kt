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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle

/**
 * Sculpted Hardware Deck Plate for console platforms with dual-tone platform accents,
 * diagonal sheen, watermark monogram, optional hardware photo/logo slots, and ROM count pill.
 */
@Composable
fun ConsoleFolderCard(
    console: ConsoleInfo,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = ConsolePlatformPalette.forConsoleId(console.id)

    CompositionLocalProvider(LocalPlatformStyle provides style) {
        FocusFrame(
            focused = focused,
            onClick = onClick,
            modifier = modifier,
            cornerRadius = 15.dp,
            accentColor = style.primaryAccent,
            surfaceColor = LauncherColors.GlassSurface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Upper Hardware Showcase Stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    style.primaryAccent.copy(alpha = 0.32f),
                                    LauncherColors.SurfaceVariant,
                                    style.secondaryAccent.copy(alpha = 0.24f)
                                )
                            )
                        )
                ) {
                    // Geometric hardware trace & sheen lines
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.06f),
                            start = Offset(size.width * 0.12f, size.height),
                            end = Offset(size.width * 0.62f, 0f),
                            strokeWidth = 30.dp.toPx()
                        )
                        drawLine(
                            color = style.primaryAccent.copy(alpha = 0.25f),
                            start = Offset(0f, size.height * 0.85f),
                            end = Offset(size.width * 0.35f, size.height * 0.85f),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = style.secondaryAccent.copy(alpha = 0.22f),
                            radius = size.height * 0.56f,
                            center = Offset(size.width * 0.88f, size.height * 0.82f)
                        )
                    }

                    // Oversized embossed monogram watermark
                    Text(
                        text = style.monogram,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp
                        ),
                        color = Color.White.copy(alpha = if (focused) 0.18f else 0.10f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = 2.dp)
                    )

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
                                            Color.Black.copy(alpha = 0.45f),
                                            Color.Black.copy(alpha = 0.18f),
                                            Color.Black.copy(alpha = 0.65f)
                                        )
                                    )
                                )
                        )
                    }

                    // Top-left machined console emblem / logo slot
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(9.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(1.dp, style.primaryAccent.copy(alpha = 0.58f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!console.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = console.logoUrl,
                                contentDescription = console.shortName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .height(14.dp)
                                    .widthIn(max = 46.dp)
                            )
                        } else {
                            Text(
                                text = console.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = style.primaryAccent
                            )
                        }
                    }

                    // Top-right ROM count / SLOT pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(9.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(
                                1.dp,
                                if (console.isPreviewPlaceholder) LauncherColors.AccentAmber.copy(alpha = 0.65f)
                                else LauncherColors.GlassBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (console.isPreviewPlaceholder) "SLOT" else "${console.gameCount} ROMs",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (console.isPreviewPlaceholder) LauncherColors.AccentAmber else LauncherColors.TextPrimary
                        )
                    }

                    // Bottom-left era badge
                    Text(
                        text = if (console.releaseYear > 0) "${console.releaseYear}" else style.eraLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextPrimary.copy(alpha = 0.80f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                // Lower Metadata Plate
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .background(LauncherColors.BackgroundElevated.copy(alpha = 0.92f))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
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
                        style = MaterialTheme.typography.labelSmall,
                        color = style.primaryAccent.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
