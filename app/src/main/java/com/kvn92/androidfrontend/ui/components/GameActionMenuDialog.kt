package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.LocalArtSlot
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.EmulatorOptionUi

/**
 * Pass 4A/4B Per-Game Action Menu modal opened via `X` or Companion Desk Options.
 * Dumb view forwarding all mutations upward via lambdas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameActionMenuDialog(
    game: GameItem,
    discCount: Int,
    emulatorOptions: List<EmulatorOptionUi>,
    retroArchCores: List<String>,
    collections: List<GameCollection>,
    onLaunch: () -> Unit,
    onChooseDisc: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSetPlayStatus: (GamePlayStatus) -> Unit = {},
    onSurpriseMe: () -> Unit = {},
    onSetEmulatorOverride: (profileId: String?, retroArchCore: String?) -> Unit,
    onToggleInCollection: (collectionId: String) -> Unit,
    onCreateCollectionClick: () -> Unit,
    onFetchCoverArt: () -> Unit,
    onAttachLocalGuide: () -> Unit,
    onPickLocalArt: (LocalArtSlot) -> Unit = {},
    onPickVideoSnap: () -> Unit = {},
    onResetCustomMedia: () -> Unit = {},
    onSaveCustomTitle: (String) -> Unit,
    onSaveRaGameId: (String) -> Unit,
    onSaveNotes: (String) -> Unit,
    onToggleHidden: () -> Unit,
    onDismiss: () -> Unit
) {
    val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
    var titleDraft by remember(game.id, game.customTitle) { mutableStateOf(game.customTitle ?: game.title) }
    var raIdDraft by remember(game.id, game.raGameIdOverride) { mutableStateOf(game.raGameIdOverride.orEmpty()) }
    var notesDraft by remember(game.id, game.notes) { mutableStateOf(game.notes) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .heightIn(max = 440.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(LauncherColors.GlassSurfaceStrong)
                .border(1.5.dp, style.primaryAccent.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                .clickable(onClick = {})
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${style.monogram} • ${if (game.isHidden) "Hidden" else "Visible"}${if (discCount > 1) " • $discCount Discs" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = style.primaryAccent
                    )
                }
                ControllerGlyph(button = "B", actionLabel = "Close", tint = style.primaryAccent)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Primary quick actions row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MenuPill(
                        label = if (game.romUri?.startsWith("romm://") == true) "Download & Play" else "Launch",
                        tint = style.primaryAccent,
                        highlighted = true,
                        onClick = onLaunch
                    )
                    if (discCount > 1) {
                        MenuPill(label = "Choose Disc ($discCount)", tint = LauncherColors.FocusCyan, onClick = onChooseDisc)
                    }
                    MenuPill(
                        label = if (game.isFavorite) "Unfavorite" else "Favorite",
                        tint = LauncherColors.AccentAmber,
                        highlighted = game.isFavorite,
                        onClick = onToggleFavorite
                    )
                    MenuPill(label = "Surprise Me", tint = LauncherColors.AccentAmber, onClick = onSurpriseMe)
                    MenuPill(label = "Fetch Art & Info", tint = LauncherColors.FocusCyan, onClick = onFetchCoverArt)
                    MenuPill(label = "Attach Local Guide", tint = style.primaryAccent, onClick = onAttachLocalGuide)
                    MenuPill(
                        label = if (game.isHidden) "Unhide Game" else "Hide Game",
                        tint = if (game.isHidden) LauncherColors.StatusGreen else LauncherColors.AccentAmber,
                        onClick = onToggleHidden
                    )
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                // Play status tag selector
                Text("PLAY STATUS", style = MaterialTheme.typography.labelSmall, color = style.primaryAccent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GamePlayStatus.entries.forEach { status ->
                        val selected = game.playStatusEnum == status
                        val tint = when (status) {
                            GamePlayStatus.PLAYING -> LauncherColors.StatusGreen
                            GamePlayStatus.BACKLOG -> LauncherColors.FocusCyan
                            GamePlayStatus.BEATEN -> LauncherColors.AccentAmber
                            GamePlayStatus.NONE -> LauncherColors.TextSecondary
                        }
                        MenuPill(
                            label = if (selected && status != GamePlayStatus.NONE) "✓ ${status.label}" else status.label,
                            tint = tint,
                            highlighted = selected,
                            onClick = { onSetPlayStatus(status) }
                        )
                    }
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                // Custom local artwork & video snap picker
                Text("CUSTOM MEDIA", style = MaterialTheme.typography.labelSmall, color = style.primaryAccent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MenuPill(
                        label = "Pick Box Art",
                        tint = style.primaryAccent,
                        onClick = { onPickLocalArt(LocalArtSlot.BOX_ART) }
                    )
                    MenuPill(
                        label = "Pick Hero Banner",
                        tint = style.primaryAccent,
                        onClick = { onPickLocalArt(LocalArtSlot.HERO_ART) }
                    )
                    MenuPill(
                        label = "Pick Clear Logo",
                        tint = style.primaryAccent,
                        onClick = { onPickLocalArt(LocalArtSlot.CLEAR_LOGO) }
                    )
                    MenuPill(
                        label = if (game.videoUriOverride != null) "Replace Video Snap" else "Pick Video Snap",
                        tint = LauncherColors.FocusCyan,
                        highlighted = game.videoUriOverride != null,
                        onClick = onPickVideoSnap
                    )
                    MenuPill(
                        label = "Reset Custom",
                        tint = LauncherColors.StatusRed,
                        onClick = onResetCustomMedia
                    )
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                // Emulator & RetroArch Core Override
                Text("EMULATOR OVERRIDE", style = MaterialTheme.typography.labelSmall, color = style.primaryAccent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MenuPill(
                        label = "System Default",
                        tint = style.primaryAccent,
                        highlighted = game.overrideEmulatorProfileId == null && game.overrideRetroArchCore == null,
                        onClick = { onSetEmulatorOverride(null, null) }
                    )
                    emulatorOptions.forEach { option ->
                        val selected = game.overrideEmulatorProfileId == option.profileId
                        val label = buildString {
                            append(option.displayName)
                            if (option.isCustom) append(" ★")
                            else if (!option.isInstalled) append(" (Missing)")
                        }
                        MenuPill(
                            label = label,
                            tint = if (option.isInstalled) LauncherColors.StatusGreen else LauncherColors.TextMuted,
                            highlighted = selected,
                            onClick = { onSetEmulatorOverride(option.profileId, game.overrideRetroArchCore) }
                        )
                    }
                }

                if (retroArchCores.isNotEmpty()) {
                    Text("RETROARCH CORE OVERRIDE", style = MaterialTheme.typography.labelSmall, color = style.primaryAccent)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MenuPill(
                            label = "Default Core",
                            tint = LauncherColors.TextSecondary,
                            highlighted = game.overrideRetroArchCore == null,
                            onClick = { onSetEmulatorOverride(game.overrideEmulatorProfileId, null) }
                        )
                        retroArchCores.forEach { core ->
                            MenuPill(
                                label = core,
                                tint = LauncherColors.FocusCyan,
                                highlighted = game.overrideRetroArchCore == core,
                                onClick = { onSetEmulatorOverride(game.overrideEmulatorProfileId, core) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                // Collections membership
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("COLLECTIONS", style = MaterialTheme.typography.labelSmall, color = style.primaryAccent)
                    TextButton(onClick = onCreateCollectionClick) {
                        Text("+ New Collection", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (collections.isEmpty()) {
                    Text(
                        text = "No custom collections yet. Tap + New Collection to create a playlist.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextMuted
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val itemKey = "game:${game.id}"
                        collections.forEach { col ->
                            val member = itemKey in col.itemKeys
                            MenuPill(
                                label = if (member) "✓ ${col.name}" else col.name,
                                tint = style.primaryAccent,
                                highlighted = member,
                                onClick = { onToggleInCollection(col.id) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = LauncherColors.GlassBorder)

                // Custom display title & RA ID
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Display Title") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onSaveCustomTitle(titleDraft) }) { Text("Save") }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = raIdDraft,
                        onValueChange = { raIdDraft = it },
                        label = { Text("RA Game ID Override (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onSaveRaGameId(raIdDraft) }) { Text("Save") }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    OutlinedTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it },
                        label = { Text("Scratchpad Notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onSaveNotes(notesDraft) }) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun MenuPill(
    label: String,
    tint: Color,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (highlighted) tint.copy(alpha = 0.24f) else LauncherColors.Surface)
            .border(
                width = 1.dp,
                color = if (highlighted) tint else LauncherColors.GlassBorder,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) LauncherColors.TextPrimary else tint,
            maxLines = 1
        )
    }
}
