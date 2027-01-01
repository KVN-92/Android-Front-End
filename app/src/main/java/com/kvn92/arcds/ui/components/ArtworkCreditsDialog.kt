package com.kvn92.arcds.ui.components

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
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
    val pageBg = theme.pageBackground
    val listState = rememberLazyListState()
    var focusedIndex by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }

    val entries = remember {
        listOf(
            CreditEntry(
                section = "CONSOLE ARTWORK & VECTOR LOGOS",
                title = "Evan Amos — Vanamo Online Game Museum",
                creators = "Evan Amos & Wikimedia Commons contributors",
                license = "Public Domain / CC0 / CC BY-SA",
                details = "Studio 3/4 console hardware and controller photographs trimmed offline to transparent WebP assets for Carousel pop-out slabs, Grid tiles, List rows, and Cylinder view.",
                source = "commons.wikimedia.org/wiki/User:Evan-Amos"
            ),
            CreditEntry(
                section = "CONSOLE ARTWORK & VECTOR LOGOS",
                title = "Szymon Kulak — NSO-Inspired Hardware Art",
                creators = "Szymon Kulak (es-de-moderntheme-nsoicons)",
                license = "MIT License",
                details = "Human-crafted studio hardware illustrations bundled for select systems (such as Arcade, Pokémon Mini, MSX, and PICO-8).",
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
                details = "All platform names, logos, and trademarks belong to their respective owners (Nintendo, Sony Interactive Entertainment, Sega, Atari, SNK, NEC, Bandai, Commodore, Panasonic, Mattel, Coleco, Microsoft, and Lexaloffle). ArcDS is an independent launcher with no manufacturer affiliation.",
                source = null
            )
        )
    }

    KeepListItemVisible(
        state = listState,
        focusedIndex = focusedIndex.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    )

    LaunchedEffect(subPageCommands, entries.size) {
        subPageCommands?.collect { cmd ->
            when (cmd) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    val next = (focusedIndex - 1).coerceAtLeast(0)
                    if (next != focusedIndex) {
                        focusedIndex = next
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    val next = (focusedIndex + 1).coerceAtMost(entries.lastIndex)
                    if (next != focusedIndex) {
                        focusedIndex = next
                        onHapticTick()
                    }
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
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(entries) { idx, entry ->
                    val isFocused = idx == focusedIndex
                    val showSectionHeader = idx == 0 || entries[idx - 1].section != entry.section
                    val sectionAccent = when (entry.section) {
                        "CONSOLE ARTWORK & VECTOR LOGOS" -> accent
                        "MONOCHROME HARDWARE BADGES" -> LauncherColors.FocusCyan
                        "OPEN-SOURCE LIBRARIES & ICONS" -> LauncherColors.StatusGreen
                        else -> LauncherColors.AccentAmber
                    }
                    val washAlpha = if (isFocused) (if (theme.isLight) 0.11f else 0.17f) else 0f

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showSectionHeader) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (idx == 0) 2.dp else 14.dp, bottom = 4.dp),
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

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (washAlpha > 0f) {
                                        Modifier.background(
                                            Brush.horizontalGradient(
                                                0.0f to sectionAccent.copy(alpha = washAlpha),
                                                0.82f to sectionAccent.copy(alpha = washAlpha * 0.2f),
                                                1.0f to Color.Transparent
                                            )
                                        )
                                    } else Modifier
                                )
                                .consoleClickable { focusedIndex = idx },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 3.dp, height = if (isFocused) 52.dp else 0.dp)
                                    .background(if (isFocused) sectionAccent else Color.Transparent)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                            fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold
                                        ),
                                        color = if (isFocused) theme.textStrong else theme.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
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
                                Text(
                                    text = entry.creators,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = theme.textPrimary.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = entry.details,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                    color = theme.textSecondary
                                )
                                if (!entry.source.isNullOrBlank()) {
                                    Text(
                                        text = entry.source,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 10.sp
                                        ),
                                        color = accent.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }
                        ConsoleHairlineDivider(insetStart = 15.dp)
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
                    "▲▼" to "Select",
                    "A" to "Close",
                    "B" to "Back"
                )
            )
            Text(
                text = "${focusedIndex + 1} / ${entries.size}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = theme.textMuted
            )
        }
    }
}
