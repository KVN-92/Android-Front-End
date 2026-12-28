package com.kvn92.androidfrontend.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import kotlinx.coroutines.flow.SharedFlow

private data class CreditEntry(
    val section: String,
    val title: String,
    val creators: String,
    val license: String,
    val details: String,
    val source: String? = null
)

/**
 * Full-screen controller-friendly Artwork & Open-Source Credits page accessible from
 * Settings -> Updates & About. Zero pill boxes; uses clean squared slightly-rounded cards.
 */
@Composable
fun ArtworkCreditsDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardBg = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.86f)
    val listState = rememberLazyListState()

    val entries = remember {
        listOf(
            CreditEntry(
                section = "CONSOLE ARTWORK & VECTOR LOGOS",
                title = "Szymon Kulak — NSO-Inspired Hardware Art",
                creators = "Szymon Kulak (es-de-moderntheme-nsoicons)",
                license = "MIT License",
                details = "Human-crafted studio hardware illustrations shown on console cards inside the 3D Cover-Flow deck.",
                source = "github.com/szymon-kulak/es-de-moderntheme-nsoicons"
            ),
            CreditEntry(
                section = "CONSOLE ARTWORK & VECTOR LOGOS",
                title = "ES-DE Linear Theme",
                creators = "Northwestern Software AB, Leon Styhre & Weestuarty",
                license = "MIT License",
                details = "Curated console system artwork and vector logo packaging based on ESonline, prepared offline as trimmed WebP assets for smooth 60fps rendering.",
                source = "gitlab.com/es-de/emulationstation-de"
            ),
            CreditEntry(
                section = "CONSOLE ARTWORK & VECTOR LOGOS",
                title = "Dan Patrick — Console System Logos",
                creators = "Dan Patrick",
                license = "MIT (via ES-DE Linear)",
                details = "Carefully redrawn vector console logos adapted for crisp white rendering beneath each system illustration.",
                source = null
            ),
            CreditEntry(
                section = "CONSOLE ARTWORK & VECTOR LOGOS",
                title = "Nintendo Switch 2 Hardware Photo",
                creators = "Crisco 1492 (Wikimedia Commons)",
                license = "CC BY-SA 4.0",
                details = "Cropped, downscaled handheld photograph bundled offline for the Nintendo Switch 2 folder card.",
                source = "commons.wikimedia.org/wiki/File:Nintendo_Switch_2_in_Handheld_Mode.png"
            ),
            CreditEntry(
                section = "MONOCHROME HARDWARE BADGES & CONTROLLER VECTORS",
                title = "RetroArch Assets — XMB Monochrome Icons",
                creators = "Libretro, Kivutar & community contributors",
                license = "CC BY 4.0",
                details = "Crisp white silhouette hardware icons used in Emulator Profiles, Downloads, RomM, compact headers, and the etched real-world controller vectors in the Floating Controllers animated background.",
                source = "github.com/libretro/retroarch-assets"
            ),
            CreditEntry(
                section = "OPEN-SOURCE LIBRARIES & ICONS",
                title = "AndroidX, Jetpack Compose, Material Icons & Coil",
                creators = "Google & Coil contributors",
                license = "Apache License 2.0",
                details = "UI toolkit, system icons, and image decoding pipeline powering the dual-screen launcher.",
                source = null
            ),
            CreditEntry(
                section = "TRADEMARK NOTICE",
                title = "Console & Brand Trademarks",
                creators = "Respective Hardware Manufacturers",
                license = "Notice",
                details = "All platform names, logos, and trademarks belong to their respective owners (Nintendo, Sony Interactive Entertainment, Sega, Atari, SNK, NEC, Bandai, Commodore, Panasonic, Mattel, Coleco, Microsoft, and Lexaloffle). Console Front-End is an independent launcher with no manufacturer affiliation.",
                source = null
            )
        )
    }

    LaunchedEffect(subPageCommands, entries.size) {
        subPageCommands?.collect { cmd ->
            when (cmd) {
                ControllerCommand.MOVE_UP -> {
                    val target = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                    onHapticTick()
                    listState.animateScrollToItem(target)
                }
                ControllerCommand.MOVE_DOWN -> {
                    val target = (listState.firstVisibleItemIndex + 1).coerceAtMost(entries.lastIndex)
                    onHapticTick()
                    listState.animateScrollToItem(target)
                }
                ControllerCommand.CONFIRM,
                ControllerCommand.BACK -> {
                    onHapticConfirm()
                    onDismiss()
                }
                else -> Unit
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .consoleClickable { /* trap clicks behind overlay */ }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("artwork_credits_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StylizedPageTitle(
            title = "Artwork & Credits",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Close",
                    accentColor = accent,
                    primary = true,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("artwork_credits_close_button")
                )
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 780.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp, end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(entries) { idx, entry ->
                    val showSectionHeader = idx == 0 || entries[idx - 1].section != entry.section
                    val sectionAccent = when (entry.section) {
                        "CONSOLE ARTWORK & VECTOR LOGOS" -> accent
                        "MONOCHROME HARDWARE BADGES" -> LauncherColors.FocusCyan
                        "OPEN-SOURCE LIBRARIES & ICONS" -> LauncherColors.StatusGreen
                        else -> LauncherColors.AccentAmber
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showSectionHeader) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (idx == 0) 2.dp else 10.dp, bottom = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = entry.section,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = sectionAccent
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    sectionAccent.copy(alpha = 0.65f),
                                                    sectionAccent.copy(alpha = 0.12f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ConsolePlateShapes.Control)
                                .background(cardBg)
                                .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(sectionAccent.copy(alpha = 0.18f))
                                        .border(0.8.dp, sectionAccent.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = entry.license,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = sectionAccent
                                    )
                                }
                            }
                            Text(
                                text = entry.creators,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = LauncherColors.TextPrimary.copy(alpha = 0.90f)
                            )
                            Text(
                                text = entry.details,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = LauncherColors.TextSecondary
                            )
                            if (!entry.source.isNullOrBlank()) {
                                Text(
                                    text = entry.source,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 10.sp
                                    ),
                                    color = accent.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
            ConsoleLazyColumnScrollbar(
                state = listState,
                accentColor = accent,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerLegendBar(
                items = listOf(
                    "▲▼" to "Scroll",
                    "A" to "Close",
                    "B" to "Back"
                )
            )
            Box(
                modifier = Modifier.size(1.dp)
            )
        }
    }
}
