package com.kvn92.arcds.ui.components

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.kvn92.arcds.data.model.ActionDrawerTab
import com.kvn92.arcds.data.model.GameCollection
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.GameQuickDrawerRow
import com.kvn92.arcds.data.model.GameTextEditField
import com.kvn92.arcds.data.model.LocalArtSlot
import com.kvn92.arcds.data.model.RaHashVerificationStatus
import com.kvn92.arcds.data.model.RomRaVerificationResult
import com.kvn92.arcds.data.model.buildGameQuickDrawerRows
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.viewmodel.EmulatorOptionUi
import java.util.Locale

/**
 * Right-hand 2-tab (`LB`/`RB`: Quick / Details) slide-in Game Action Drawer.
 * 100% operable by controller using shared deterministic row lists from data/model.
 */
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
    onBrowseLaunchBoxMedia: () -> Unit = {},
    onAttachLocalGuide: () -> Unit,
    onPickLocalArt: (LocalArtSlot) -> Unit = {},
    onPickVideoSnap: () -> Unit = {},
    onResetCustomMedia: () -> Unit = {},
    onSaveCustomTitle: (String) -> Unit,
    onSaveRaGameId: (String) -> Unit,
    onSaveNotes: (String) -> Unit,
    onToggleHidden: () -> Unit,
    onDismiss: () -> Unit,
    activeTab: ActionDrawerTab = ActionDrawerTab.QUICK,
    focusedRowIndex: Int = 0,
    activeTextEditField: GameTextEditField? = null,
    textEditDraftValue: String? = null,
    onTextEditDraftChange: (String) -> Unit = {},
    textEditFocusedSlot: Int = 0,
    textEditKeyboardPulse: Long = 0L,
    onTextEditKeyboardDone: () -> Unit = {},
    onSelectTab: (ActionDrawerTab) -> Unit = {},
    onOpenTextEdit: (GameTextEditField) -> Unit = {},
    onDismissTextEdit: () -> Unit = {},
    raVerification: RomRaVerificationResult? = null,
    onOpenSupportedFiles: (String) -> Unit = {},
    runningEmulatorName: String? = null,
    onCloseRunningEmulator: () -> Unit = {},
    showScrim: Boolean = true,
    showTouchCloseButton: Boolean = false
) {
    val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
    val theme = LocalConsoleTheme.current
    val isCloud = game.romUri?.startsWith("romm://") == true
    val subtitle = buildString {
        append(style.monogram)
        if (game.isHidden) append(" • Hidden")
        if (isCloud) append(" • Cloud")
        else if (game.isStorageOffline) append(" • SD Offline")
        if (discCount > 1) append(" • $discCount Discs")
    }

    val quickRows = remember(discCount, retroArchCores.size, collections, runningEmulatorName) {
        buildGameQuickDrawerRows(
            discCount = discCount,
            hasRetroArchCores = retroArchCores.isNotEmpty(),
            collectionIds = collections.map { it.id },
            canCloseRunningEmulator = !runningEmulatorName.isNullOrBlank()
        )
    }

    val listState = rememberLazyListState()
    val headerOffset = if (activeTab == ActionDrawerTab.DETAILS) 1 else 0
    KeepListItemVisible(state = listState, focusedIndex = headerOffset + focusedRowIndex)

    Box(modifier = Modifier.fillMaxSize()) {
        ConsoleRightActionDrawer(
            title = game.displayTitle,
            subtitle = subtitle,
            accentColor = style.primaryAccent,
            activeTab = activeTab,
            onSelectTab = onSelectTab,
            onDismiss = onDismiss,
            showScrim = showScrim,
            showTouchCloseButton = showTouchCloseButton
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                when (activeTab) {
                    ActionDrawerTab.QUICK -> {
                        val collectionsById = collections.associateBy { it.id }
                        itemsIndexed(quickRows) { index, row ->
                            val focused = index == focusedRowIndex
                            when (row) {
                                GameQuickDrawerRow.Play -> DrawerActionRow(
                                    title = if (isCloud) "Download & Play" else "Play",
                                    subtitle = if (isCloud) "Add ROM to Downloads queue" else "Launch in selected emulator",
                                    valuePill = "A",
                                    accentColor = style.primaryAccent,
                                    focused = focused,
                                    highlighted = true,
                                    onClick = onLaunch
                                )
                                GameQuickDrawerRow.CloseRunningEmulator -> DrawerActionRow(
                                    title = "Close ${runningEmulatorName ?: "Running Emulator"}",
                                    subtitle = "Force-stop running emulator immediately via Shizuku",
                                    valuePill = "STOP",
                                    accentColor = LauncherColors.StatusRed,
                                    focused = focused,
                                    highlighted = true,
                                    onClick = onCloseRunningEmulator
                                )
                                GameQuickDrawerRow.ChooseDisc -> DrawerActionRow(
                                    title = "Choose Disc",
                                    subtitle = "Select which disc to launch",
                                    valuePill = "$discCount Discs",
                                    accentColor = LauncherColors.FocusCyan,
                                    focused = focused,
                                    onClick = onChooseDisc
                                )
                                GameQuickDrawerRow.Favorite -> DrawerSwitchRow(
                                    title = "Favorite",
                                    subtitle = "Pin star & include in Favorites",
                                    checked = game.isFavorite,
                                    accentColor = LauncherColors.AccentAmber,
                                    focused = focused,
                                    onToggle = onToggleFavorite
                                )
                                GameQuickDrawerRow.PlayStatus -> {
                                    val entries = GamePlayStatus.entries
                                    val currentIdx = entries.indexOf(game.playStatusEnum).coerceAtLeast(0)
                                    DrawerStepperRow(
                                        title = "Play Status",
                                        valueText = game.playStatusEnum.label,
                                        accentColor = when (game.playStatusEnum) {
                                            GamePlayStatus.PLAYING -> LauncherColors.StatusGreen
                                            GamePlayStatus.BACKLOG -> LauncherColors.FocusCyan
                                            GamePlayStatus.BEATEN -> LauncherColors.AccentAmber
                                            GamePlayStatus.NONE -> style.primaryAccent
                                        },
                                        focused = focused,
                                        onStepPrev = {
                                            val prev = entries[(currentIdx - 1 + entries.size) % entries.size]
                                            onSetPlayStatus(prev)
                                        },
                                        onStepNext = {
                                            val next = entries[(currentIdx + 1) % entries.size]
                                            onSetPlayStatus(next)
                                        }
                                    )
                                }
                                GameQuickDrawerRow.Emulator -> {
                                    val optionIds = listOf<String?>(null) + emulatorOptions.map { it.profileId }
                                    val currentIdx = optionIds.indexOf(game.overrideEmulatorProfileId).coerceAtLeast(0)
                                    val currentLabel = emulatorOptions
                                        .firstOrNull { it.profileId == game.overrideEmulatorProfileId }
                                        ?.displayName ?: "System Default"
                                    DrawerStepperRow(
                                        title = "Emulator",
                                        valueText = currentLabel,
                                        accentColor = style.primaryAccent,
                                        focused = focused,
                                        onStepPrev = {
                                            val prevId = optionIds[(currentIdx - 1 + optionIds.size) % optionIds.size]
                                            onSetEmulatorOverride(prevId, game.overrideRetroArchCore)
                                        },
                                        onStepNext = {
                                            val nextId = optionIds[(currentIdx + 1) % optionIds.size]
                                            onSetEmulatorOverride(nextId, game.overrideRetroArchCore)
                                        }
                                    )
                                }
                                GameQuickDrawerRow.RetroArchCore -> {
                                    val coreList = listOf<String?>(null) + retroArchCores
                                    val currentIdx = coreList.indexOf(game.overrideRetroArchCore).coerceAtLeast(0)
                                    DrawerStepperRow(
                                        title = "RetroArch Core",
                                        valueText = game.overrideRetroArchCore ?: "Default",
                                        accentColor = LauncherColors.FocusCyan,
                                        focused = focused,
                                        onStepPrev = {
                                            val prevCore = coreList[(currentIdx - 1 + coreList.size) % coreList.size]
                                            onSetEmulatorOverride(game.overrideEmulatorProfileId, prevCore)
                                        },
                                        onStepNext = {
                                            val nextCore = coreList[(currentIdx + 1) % coreList.size]
                                            onSetEmulatorOverride(game.overrideEmulatorProfileId, nextCore)
                                        }
                                    )
                                }
                                is GameQuickDrawerRow.Collection -> {
                                    val col = collectionsById[row.collectionId]
                                    if (col != null) {
                                        val member = "game:${game.id}" in col.itemKeys
                                        DrawerSwitchRow(
                                            title = col.name,
                                            subtitle = "Collection",
                                            checked = member,
                                            accentColor = style.primaryAccent,
                                            focused = focused,
                                            onLabel = "IN",
                                            offLabel = "ADD",
                                            onToggle = { onToggleInCollection(col.id) }
                                        )
                                    }
                                }
                                GameQuickDrawerRow.NewCollection -> DrawerActionRow(
                                    title = "+ New Collection",
                                    subtitle = "Create a custom playlist",
                                    accentColor = style.primaryAccent,
                                    focused = focused,
                                    onClick = onCreateCollectionClick
                                )
                                GameQuickDrawerRow.SurpriseMe -> DrawerActionRow(
                                    title = "Surprise Me",
                                    subtitle = "Roll a random playable game",
                                    accentColor = LauncherColors.AccentAmber,
                                    focused = focused,
                                    onClick = onSurpriseMe
                                )
                            }
                        }
                    }

                    ActionDrawerTab.DETAILS -> {
                        item(key = "game_details_summary") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.glassSurface)
                                    .border(0.8.dp, style.primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val meta = buildList {
                                    game.releaseYear?.takeIf { it > 0 }?.let { add(it.toString()) }
                                    game.developer?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    game.genre?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    game.players?.takeIf { it.isNotBlank() }?.let {
                                        add(if (it.all(Char::isDigit)) "${it}P" else it)
                                    }
                                    game.rating?.takeIf { it > 0f }?.let {
                                        add(String.format(Locale.US, "★ %.1f", it))
                                    }
                                }.joinToString(" • ").ifBlank { "${style.monogram} Library Title" }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = style.primaryAccent,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val storageLabel = when {
                                    isCloud -> "RomM Cloud"
                                    game.isStorageOffline -> "SD Card (Offline)"
                                    else -> "Local Storage"
                                }
                                val timeLabel = if (game.playTimeMinutes > 0) {
                                    val h = game.playTimeMinutes / 60
                                    val m = game.playTimeMinutes % 60
                                    if (h > 0) "${h}h ${m}m played" else "${m}m played"
                                } else {
                                    "Unplayed"
                                }
                                Text(
                                    text = "$storageLabel • $timeLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = LauncherColors.TextSecondary,
                                    maxLines = 1
                                )
                                if (game.description.isNotBlank()) {
                                    Text(
                                        text = game.description,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = LauncherColors.TextMuted,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (raVerification != null && raVerification.status != RaHashVerificationStatus.UNAVAILABLE) {
                                    val badgeColor = when (raVerification.status) {
                                        RaHashVerificationStatus.VERIFIED -> LauncherColors.StatusGreen
                                        RaHashVerificationStatus.MISMATCH -> LauncherColors.AccentAmber
                                        RaHashVerificationStatus.SET_MATCHED_BY_TITLE -> LauncherColors.FocusCyan
                                        else -> LauncherColors.TextMuted
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(badgeColor.copy(alpha = 0.14f))
                                            .border(0.9.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                            .testTag("game_details_ra_verification_card"),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = when (raVerification.status) {
                                                    RaHashVerificationStatus.VERIFIED -> Icons.Rounded.Verified
                                                    RaHashVerificationStatus.MISMATCH -> Icons.Rounded.WarningAmber
                                                    else -> Icons.Rounded.Verified
                                                },
                                                contentDescription = raVerification.status.label,
                                                tint = badgeColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = raVerification.status.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = badgeColor
                                            )
                                        }
                                        if (raVerification.hint.isNotBlank()) {
                                            Text(
                                                text = raVerification.hint,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = LauncherColors.TextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val supportedUrl = raVerification.supportedFilesUrl
                                        if (raVerification.status == RaHashVerificationStatus.MISMATCH && !supportedUrl.isNullOrBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .heightIn(min = 40.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(LauncherColors.AccentAmber.copy(alpha = 0.22f))
                                                    .border(1.dp, LauncherColors.AccentAmber.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                                    .consoleClickable { onOpenSupportedFiles(supportedUrl) }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    .testTag("game_details_supported_files_button"),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.OpenInNew,
                                                    contentDescription = "Supported Game Files",
                                                    tint = LauncherColors.AccentAmber,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Supported Game Files on RA",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = LauncherColors.AccentAmber
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Fixed 12 rows (indices 0..11) matching LibraryViewModel & GAME_DETAILS_DRAWER_ROW_COUNT
                        item(key = "detail_0") {
                            DrawerActionRow(
                                title = "Fetch Artwork & Info",
                                subtitle = "Refresh box art, banner & details",
                                accentColor = LauncherColors.FocusCyan,
                                focused = focusedRowIndex == 0,
                                onClick = onFetchCoverArt
                            )
                        }
                        item(key = "detail_1") {
                            DrawerActionRow(
                                title = "Browse LaunchBox Media",
                                subtitle = "Pick Front, Back, Spine, 3D Box & more",
                                valuePill = "LBDB",
                                accentColor = LauncherColors.FocusCyan,
                                focused = focusedRowIndex == 1,
                                onClick = onBrowseLaunchBoxMedia
                            )
                        }
                        item(key = "detail_2") {
                            DrawerActionRow(
                                title = "Pick Custom Box Art",
                                valuePill = "Image",
                                accentColor = style.primaryAccent,
                                focused = focusedRowIndex == 2,
                                onClick = { onPickLocalArt(LocalArtSlot.BOX_ART) }
                            )
                        }
                        item(key = "detail_3") {
                            DrawerActionRow(
                                title = "Pick Custom Hero Banner",
                                valuePill = "Image",
                                accentColor = style.primaryAccent,
                                focused = focusedRowIndex == 3,
                                onClick = { onPickLocalArt(LocalArtSlot.HERO_ART) }
                            )
                        }
                        item(key = "detail_4") {
                            DrawerActionRow(
                                title = "Pick Custom Clear Logo",
                                valuePill = "PNG",
                                accentColor = style.primaryAccent,
                                focused = focusedRowIndex == 4,
                                onClick = { onPickLocalArt(LocalArtSlot.CLEAR_LOGO) }
                            )
                        }
                        item(key = "detail_5") {
                            DrawerActionRow(
                                title = "Pick Preview Video Clip",
                                valuePill = if (game.videoUriOverride != null) "Custom" else "Auto",
                                accentColor = LauncherColors.FocusCyan,
                                focused = focusedRowIndex == 5,
                                onClick = onPickVideoSnap
                            )
                        }
                        item(key = "detail_6") {
                            DrawerActionRow(
                                title = "Attach Manual / Guide",
                                valuePill = if (!game.guideUriOverride.isNullOrBlank()) "Attached" else "Pick",
                                accentColor = style.primaryAccent,
                                focused = focusedRowIndex == 6,
                                onClick = onAttachLocalGuide
                            )
                        }
                        item(key = "detail_7") {
                            DrawerActionRow(
                                title = "Edit Display Title",
                                subtitle = game.displayTitle,
                                accentColor = style.primaryAccent,
                                focused = focusedRowIndex == 7,
                                onClick = { onOpenTextEdit(GameTextEditField.DISPLAY_TITLE) }
                            )
                        }
                        item(key = "detail_8") {
                            DrawerActionRow(
                                title = "RetroAchievements Game ID",
                                valuePill = game.raGameIdOverride?.takeIf { it.isNotBlank() }?.let { "#$it" } ?: "Auto",
                                accentColor = LauncherColors.AccentAmber,
                                focused = focusedRowIndex == 8,
                                onClick = { onOpenTextEdit(GameTextEditField.RA_GAME_ID) }
                            )
                        }
                        item(key = "detail_9") {
                            DrawerActionRow(
                                title = "Game Scratchpad Notes",
                                subtitle = game.notes.ifBlank { "Add passwords, clues, or reminders" },
                                accentColor = style.primaryAccent,
                                focused = focusedRowIndex == 9,
                                onClick = { onOpenTextEdit(GameTextEditField.NOTES) }
                            )
                        }
                        item(key = "detail_10") {
                            DrawerActionRow(
                                title = "Reset Custom Media",
                                subtitle = "Remove custom picked images & clip",
                                accentColor = LauncherColors.StatusRed,
                                focused = focusedRowIndex == 10,
                                destructive = true,
                                onClick = onResetCustomMedia
                            )
                        }
                        item(key = "detail_11") {
                            DrawerSwitchRow(
                                title = "Hide from Library",
                                subtitle = "Move to Hidden filter",
                                checked = game.isHidden,
                                accentColor = LauncherColors.AccentAmber,
                                focused = focusedRowIndex == 11,
                                onToggle = onToggleHidden
                            )
                        }
                    }
                }
                }
                ConsoleLazyColumnScrollbar(
                    state = listState,
                    accentColor = style.primaryAccent,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        if (activeTextEditField != null) {
            GameTextEditModal(
                field = activeTextEditField,
                initialValue = when (activeTextEditField) {
                    GameTextEditField.DISPLAY_TITLE -> game.customTitle ?: game.title
                    GameTextEditField.RA_GAME_ID -> game.raGameIdOverride.orEmpty()
                    GameTextEditField.NOTES -> game.notes
                },
                draftValue = textEditDraftValue,
                onDraftChange = onTextEditDraftChange,
                accentColor = style.primaryAccent,
                focusedSlot = textEditFocusedSlot,
                openKeyboardPulse = textEditKeyboardPulse,
                onKeyboardDone = onTextEditKeyboardDone,
                onSave = { value ->
                    when (activeTextEditField) {
                        GameTextEditField.DISPLAY_TITLE -> onSaveCustomTitle(value)
                        GameTextEditField.RA_GAME_ID -> onSaveRaGameId(value)
                        GameTextEditField.NOTES -> onSaveNotes(value)
                    }
                    onDismissTextEdit()
                },
                onDismiss = onDismissTextEdit
            )
        }
    }
}

@Composable
private fun GameTextEditModal(
    field: GameTextEditField,
    initialValue: String,
    accentColor: androidx.compose.ui.graphics.Color,
    draftValue: String? = null,
    onDraftChange: (String) -> Unit = {},
    focusedSlot: Int = 0,
    openKeyboardPulse: Long = 0L,
    onKeyboardDone: () -> Unit = {},
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(field, initialValue) { mutableStateOf(initialValue) }
    val displayedDraft = draftValue ?: draft
    val isNotes = field == GameTextEditField.NOTES

    ConsoleModalFrame(
        title = field.title,
        subtitle = when (field) {
            GameTextEditField.DISPLAY_TITLE -> "Clear to restore the default scanned title."
            GameTextEditField.RA_GAME_ID -> "Override automatic matching with a numeric ID."
            GameTextEditField.NOTES -> "Saved offline and mirrored on the Companion screen."
        },
        accentColor = accentColor,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConsoleModalActionButton(
                    glyphButton = "X",
                    label = "Clear",
                    accentColor = LauncherColors.AccentAmber,
                    focused = focusedSlot == 1,
                    onClick = { onSave("") },
                    modifier = Modifier.weight(1f)
                )
                ConsoleModalActionButton(
                    glyphButton = "B",
                    label = "Cancel",
                    accentColor = LauncherColors.TextSecondary,
                    focused = focusedSlot == 2,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                ConsoleModalActionButton(
                    glyphButton = "A",
                    label = "Save",
                    accentColor = accentColor,
                    focused = focusedSlot == 3,
                    onClick = { onSave(displayedDraft) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) {
        ConsoleDarkTextField(
            value = displayedDraft,
            onValueChange = {
                draft = it
                onDraftChange(it)
            },
            placeholder = when (field) {
                GameTextEditField.DISPLAY_TITLE -> "Display title..."
                GameTextEditField.RA_GAME_ID -> "e.g., 319"
                GameTextEditField.NOTES -> "Passwords, clues, or reminders..."
            },
            keyboardTitle = field.title,
            keyboardMode = when (field) {
                GameTextEditField.DISPLAY_TITLE -> com.kvn92.arcds.viewmodel.ConsoleKeyboardInputMode.GENERAL
                GameTextEditField.RA_GAME_ID -> com.kvn92.arcds.viewmodel.ConsoleKeyboardInputMode.NUMERIC_ID
                GameTextEditField.NOTES -> com.kvn92.arcds.viewmodel.ConsoleKeyboardInputMode.NOTES
            },
            accentColor = accentColor,
            singleLine = !isNotes,
            clearable = !isNotes,
            leading = { ControllerGlyph(button = "Y", tint = accentColor, scale = 0.80f) },
            controllerFocused = focusedSlot == 0,
            autoOpenOnMount = true,
            openKeyboardPulse = openKeyboardPulse,
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onDone = { onKeyboardDone() }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isNotes) Modifier.height(104.dp) else Modifier)
        )
    }
}
