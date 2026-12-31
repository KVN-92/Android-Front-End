package com.kvn92.arcds.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.ChangelogCategory
import com.kvn92.arcds.core.system.ChangelogEntry
import com.kvn92.arcds.core.system.ChangelogParser
import com.kvn92.arcds.core.system.ReleaseSummaryDigest
import com.kvn92.arcds.ui.components.ArcDsWordmark
import com.kvn92.arcds.ui.components.ConsoleActionPillButton
import com.kvn92.arcds.ui.components.ConsoleDarkTextField
import com.kvn92.arcds.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.arcds.ui.components.ConsoleModalActionButton
import com.kvn92.arcds.ui.components.ConsoleModalFrame
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.ControllerLegendBar
import com.kvn92.arcds.ui.components.KeepListItemVisible
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.viewmodel.AboutArcDsSection
import com.kvn92.arcds.viewmodel.BackupRestorePreview
import com.kvn92.arcds.viewmodel.DeveloperGroupSheet
import com.kvn92.arcds.viewmodel.DeveloperSheetItemPresentation
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsRowIconKey
import com.kvn92.arcds.viewmodel.SettingsSearchResult
import com.kvn92.arcds.viewmodel.SettingsSubSectionId
import com.kvn92.arcds.viewmodel.SettingsUiState
import kotlinx.coroutines.flow.SharedFlow

internal fun resolveSettingsCategoryIcon(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.APPEARANCE -> Icons.Rounded.Palette
    SettingsCategory.DISPLAY -> Icons.Rounded.DisplaySettings
    SettingsCategory.AUDIO -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsCategory.CONTROLS -> Icons.Rounded.SportsEsports
    SettingsCategory.LIBRARY_MEDIA -> Icons.Rounded.FolderSpecial
    SettingsCategory.EMULATORS -> Icons.Rounded.Memory
    SettingsCategory.SERVICES -> Icons.Rounded.CloudSync
    SettingsCategory.SYSTEM -> Icons.Rounded.SystemUpdate
    SettingsCategory.DEVELOPER -> Icons.Rounded.BugReport
}

internal fun resolveSettingsSubSectionIcon(sectionId: SettingsSubSectionId): ImageVector = when (sectionId) {
    SettingsSubSectionId.THEME_AND_MOTION -> Icons.Rounded.Palette
    SettingsSubSectionId.SCREEN_AND_REFRESH -> Icons.Rounded.DisplaySettings
    SettingsSubSectionId.LIBRARY_LAYOUT -> Icons.Rounded.ViewCarousel
    SettingsSubSectionId.DUAL_SCREEN_EXPERIENCE -> Icons.Rounded.PhonelinkSetup
    SettingsSubSectionId.SOUND_AND_MUSIC -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsSubSectionId.GAMEPAD_AND_FEEDBACK -> Icons.Rounded.SportsEsports
    SettingsSubSectionId.STICK_SHORTCUTS_AND_GUIDE -> Icons.Rounded.Shortcut
    SettingsSubSectionId.ROM_FOLDERS_SCANNING -> Icons.Rounded.FolderSpecial
    SettingsSubSectionId.ARTWORK_CACHE -> Icons.Rounded.PhotoLibrary
    SettingsSubSectionId.EMULATOR_CORES -> Icons.Rounded.Memory
    SettingsSubSectionId.EMULATOR_LAUNCH_AUTOCLOSE -> Icons.Rounded.Bolt
    SettingsSubSectionId.CONNECTED_ACCOUNTS -> Icons.Rounded.CloudSync
    SettingsSubSectionId.PERFORMANCE_AND_READINESS -> Icons.Rounded.Speed
    SettingsSubSectionId.BACKUP_AND_RESTORE -> Icons.Rounded.SettingsBackupRestore
    SettingsSubSectionId.UPDATES_AND_ABOUT -> Icons.Rounded.SystemUpdate
    SettingsSubSectionId.DEV_DIAGNOSTICS_SIMULATION -> Icons.Rounded.BugReport
    SettingsSubSectionId.DEV_TRACERS_OVERLAYS -> Icons.Rounded.Radar
    SettingsSubSectionId.DEV_MAINTENANCE_VISIBILITY -> Icons.Rounded.Build
}

internal fun resolveSettingsRowIcon(key: SettingsRowIconKey): ImageVector = when (key) {
    SettingsRowIconKey.PALETTE -> Icons.Rounded.Palette
    SettingsRowIconKey.AUTO_AWESOME -> Icons.Rounded.AutoAwesome
    SettingsRowIconKey.MOTION -> Icons.Rounded.Animation
    SettingsRowIconKey.DISPLAY -> Icons.Rounded.DisplaySettings
    SettingsRowIconKey.FULLSCREEN -> Icons.Rounded.Fullscreen
    SettingsRowIconKey.SPEED -> Icons.Rounded.Speed
    SettingsRowIconKey.VIEW_CAROUSEL -> Icons.Rounded.ViewCarousel
    SettingsRowIconKey.VIEW_DENSITY -> Icons.Rounded.GridView
    SettingsRowIconKey.ROUTING -> Icons.Rounded.PhonelinkSetup
    SettingsRowIconKey.BRIGHTNESS_DIM -> Icons.Rounded.BrightnessLow
    SettingsRowIconKey.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsRowIconKey.MUSIC -> Icons.Rounded.MusicNote
    SettingsRowIconKey.GAMEPAD -> Icons.Rounded.SportsEsports
    SettingsRowIconKey.VIBRATION -> Icons.Rounded.Vibration
    SettingsRowIconKey.SHORTCUT -> Icons.Rounded.Shortcut
    SettingsRowIconKey.HELP_GUIDE -> Icons.AutoMirrored.Rounded.HelpOutline
    SettingsRowIconKey.FOLDER -> Icons.Rounded.FolderSpecial
    SettingsRowIconKey.SD_CARD -> Icons.Rounded.SdStorage
    SettingsRowIconKey.SYNC -> Icons.Rounded.Sync
    SettingsRowIconKey.ARTWORK -> Icons.Rounded.PhotoLibrary
    SettingsRowIconKey.KEY -> Icons.Rounded.Key
    SettingsRowIconKey.CLEANUP -> Icons.Rounded.CleaningServices
    SettingsRowIconKey.EMULATOR -> Icons.Rounded.Memory
    SettingsRowIconKey.POWER_BOLT -> Icons.Rounded.Bolt
    SettingsRowIconKey.CLOUD_SERVER -> Icons.Rounded.CloudSync
    SettingsRowIconKey.TROPHY -> Icons.Rounded.EmojiEvents
    SettingsRowIconKey.MEMORY_PERF -> Icons.Rounded.QueryStats
    SettingsRowIconKey.SHIELD_CHECK -> Icons.Rounded.VerifiedUser
    SettingsRowIconKey.BACKUP_EXPORT -> Icons.Rounded.Backup
    SettingsRowIconKey.BACKUP_RESTORE -> Icons.Rounded.SettingsBackupRestore
    SettingsRowIconKey.SYSTEM_UPDATE -> Icons.Rounded.SystemUpdate
    SettingsRowIconKey.INFO_ABOUT -> Icons.Rounded.Info
    SettingsRowIconKey.BUG_REPORT -> Icons.Rounded.BugReport
    SettingsRowIconKey.DUAL_SIMULATOR -> Icons.Rounded.PhonelinkSetup
    SettingsRowIconKey.RADAR_TRACERS -> Icons.Rounded.Radar
    SettingsRowIconKey.HUD_OVERLAYS -> Icons.Rounded.Widgets
    SettingsRowIconKey.BUILD_TOOLS -> Icons.Rounded.Build
    SettingsRowIconKey.VISIBILITY_OFF -> Icons.Rounded.VisibilityOff
}

/**
 * Quick Settings Search (`Y`) modal jumping directly to any visible setting or relocated sub-option.
 */
@Composable
internal fun SettingsQuickSearchModal(
    query: String,
    results: List<SettingsSearchResult>,
    focusedIndex: Int,
    keyboardPulse: Long,
    accent: Color,
    onQueryChange: (String) -> Unit,
    onFocusResult: (Int) -> Unit,
    onSelectResult: (SettingsRow) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val safeFocus = if (results.isEmpty()) 0 else focusedIndex.coerceIn(0, results.lastIndex)

    if (results.isNotEmpty()) {
        KeepListItemVisible(
            state = listState,
            focusedIndex = safeFocus
        )
    }

    ConsoleModalFrame(
        title = "Search Settings",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        modifier = Modifier.testTag("settings_quick_search_modal"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerLegendBar(
                    items = buildList {
                        add("▲▼" to "Select")
                        add("A" to "Jump to Option")
                        add("Y" to "Keyboard")
                        if (query.isNotEmpty()) add("X" to "Clear")
                        add("B" to "Close")
                    }
                )
                Text(
                    text = "${results.size} ${if (results.size == 1) "match" else "matches"}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextMuted
                )
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ConsoleDarkTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = "Search settings, logo style, battery saver, downloads, credits…",
                keyboardTitle = "Search Settings",
                accentColor = accent,
                singleLine = true,
                clearable = true,
                controllerFocused = false,
                openKeyboardPulse = keyboardPulse,
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        results.getOrNull(safeFocus)?.let { onSelectResult(it.row) }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_quick_search_input")
            )

            if (results.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.cardSurface)
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = LauncherColors.TextMuted,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "No matching settings for \"$query\"",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextPrimary
                    )
                    Text(
                        text = "Try terms like theme, carousel, audio, controller, backup, RomM, or Shizuku.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextSecondary
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 330.dp)
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(end = 10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(
                            items = results,
                            key = { _, item -> "search_${item.row.name}" }
                        ) { idx, item ->
                            val isFocused = idx == safeFocus
                            val rowShape = RoundedCornerShape(11.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .clip(rowShape)
                                    .background(
                                        if (isFocused) accent.copy(alpha = 0.16f) else theme.cardSurface
                                    )
                                    .border(
                                        width = if (isFocused) 1.75.dp else 1.dp,
                                        color = if (isFocused) accent else theme.glassBorder,
                                        shape = rowShape
                                    )
                                    .consoleClickable {
                                        onFocusResult(idx)
                                        onSelectResult(item.row)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("settings_search_result_${item.row.name.lowercase()}"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(accent.copy(alpha = if (isFocused) 0.24f else 0.12f))
                                        .border(
                                            width = 1.dp,
                                            color = accent.copy(alpha = if (isFocused) 0.65f else 0.28f),
                                            shape = RoundedCornerShape(9.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = resolveSettingsRowIcon(item.iconKey),
                                        contentDescription = null,
                                        tint = if (isFocused) Color.White else accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = CollectorDisplayFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = LauncherColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.category.label} • ${item.sectionTitle}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontSize = 9.5.sp
                                            ),
                                            color = accent.copy(alpha = 0.90f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val subLine = item.matchedAliasHint ?: item.subtitle
                                    if (!subLine.isNullOrBlank()) {
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = if (item.matchedAliasHint != null) {
                                                LauncherColors.FocusCyan
                                            } else {
                                                LauncherColors.TextSecondary
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(theme.cardSurfaceStrong)
                                        .border(1.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = item.valueLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = LauncherColors.TextPrimary,
                                        maxLines = 1
                                    )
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
            }
        }
    }
}

/**
 * Condensed Developer multi-toggle or maintenance action sheet (`SUBSYSTEM_TRACERS`,
 * `DEBUG_OVERLAYS`, `MAINTENANCE_SUITE`).
 */
@Composable
internal fun DeveloperCondensedGroupSheet(
    sheet: DeveloperGroupSheet,
    items: List<DeveloperSheetItemPresentation>,
    focusedIndex: Int,
    accent: Color,
    onFocusItem: (Int) -> Unit,
    onActivateItem: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val safeFocus = if (items.isEmpty()) 0 else focusedIndex.coerceIn(0, items.lastIndex)
    val sheetIcon = when (sheet) {
        DeveloperGroupSheet.SUBSYSTEM_TRACERS -> Icons.Rounded.Radar
        DeveloperGroupSheet.DEBUG_OVERLAYS -> Icons.Rounded.Widgets
        DeveloperGroupSheet.MAINTENANCE_SUITE -> Icons.Rounded.Build
    }

    ConsoleModalFrame(
        title = sheet.title,
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 600.dp,
        modifier = Modifier.testTag("settings_developer_group_sheet_${sheet.name.lowercase()}"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = sheetIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerLegendBar(
                    items = listOf(
                        "▲▼" to "Select",
                        "A" to if (sheet == DeveloperGroupSheet.MAINTENANCE_SUITE) "Run Tool" else "Toggle",
                        "B" to "Done"
                    )
                )
                ConsoleActionPillButton(
                    label = "Done",
                    accentColor = accent,
                    primary = true,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_developer_sheet_done_button")
                )
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = sheet.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = LauncherColors.TextSecondary
            )

            items.forEachIndexed { idx, item ->
                val isFocused = idx == safeFocus
                val rowShape = RoundedCornerShape(11.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(rowShape)
                        .background(if (isFocused) accent.copy(alpha = 0.15f) else theme.cardSurface)
                        .border(
                            width = if (isFocused) 1.75.dp else 1.dp,
                            color = if (isFocused) accent else theme.glassBorder,
                            shape = rowShape
                        )
                        .consoleClickable {
                            onFocusItem(idx)
                            onActivateItem(idx)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("settings_dev_sheet_item_${item.id}"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            ),
                            color = LauncherColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (item.isToggle) {
                        val onTextColor = theme.onAccentColor(accent)
                        Box(
                            modifier = Modifier
                                .width(66.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(if (item.checked) accent else theme.cardSurfaceStrong)
                                .border(
                                    width = 1.dp,
                                    color = if (item.checked) accent else theme.glassBorder,
                                    shape = RoundedCornerShape(15.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (item.checked) "ON" else "OFF",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (item.checked) onTextColor else LauncherColors.TextMuted
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = item.actionBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = accent
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Validated SAF Backup Restore preview & confirmation dialog.
 */
@Composable
internal fun ConfirmBackupRestoreDialog(
    preview: BackupRestorePreview,
    focusedIndex: Int,
    accent: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val safeFocus = focusedIndex.coerceIn(0, 1)

    ConsoleModalFrame(
        title = "Restore Launcher Backup?",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 520.dp,
        modifier = Modifier.testTag("settings_confirm_backup_restore_dialog"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SettingsBackupRestore,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ConsoleModalActionButton(
                    glyphButton = "B",
                    label = "Cancel",
                    accentColor = LauncherColors.TextSecondary,
                    focused = safeFocus == 0,
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_confirm_backup_restore_cancel")
                )
                ConsoleModalActionButton(
                    glyphButton = "A",
                    label = "Restore Backup",
                    accentColor = accent,
                    focused = safeFocus == 1,
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_confirm_backup_restore_confirm")
                )
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Apply preferences, custom emulator cores, and collections from this snapshot?",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = LauncherColors.TextSecondary
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(theme.cardSurface)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(11.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BackupPreviewMetaLine("Backup Version", "ArcDS v${preview.appVersionName}", accent)
                BackupPreviewMetaLine("Exported", preview.exportedAtIso, LauncherColors.TextPrimary)
                BackupPreviewMetaLine(
                    "Contents",
                    "${preview.gamesCount} games • ${preview.collectionsCount} collections • ${preview.customEmulatorsCount} custom cores",
                    LauncherColors.FocusCyan
                )
            }

            Text(
                text = "Secret API keys and passwords (RomM, RetroAchievements, SteamGridDB) are never overwritten during restore.",
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                color = LauncherColors.StatusGreen
            )
        }
    }
}

@Composable
private fun BackupPreviewMetaLine(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp
            ),
            color = LauncherColors.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Custom folder override reset confirmation dialog.
 */
@Composable
internal fun ConfirmFolderResetDialog(
    row: SettingsRow,
    uiState: SettingsUiState,
    focusedIndex: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LauncherColors.AccentAmber
    val safeFocus = focusedIndex.coerceIn(0, 1)

    val (title, body, confirmLabel) = when (row) {
        SettingsRow.ROM_FOLDER -> Triple(
            "Reset ROM Folder?",
            "Stop using the custom ROM folder and return to ${uiState.storageState.defaultRomsDisplayPath}. Your game files will not be deleted.",
            "Reset"
        )
        SettingsRow.SECONDARY_ROM_FOLDER -> Triple(
            "Disconnect SD Card Folder?",
            "Remove the linked SD card or extra ROM folder and re-scan your library. Play time, favorites, and notes are kept, and files will not be deleted.",
            "Disconnect"
        )
        SettingsRow.ARTWORK_FOLDER -> Triple(
            "Reset Game Art Folder?",
            "Stop using the custom artwork folder and return to ${uiState.storageState.defaultGameArtDisplayPath}. Existing images will not be deleted.",
            "Reset"
        )
        else -> Triple(
            "Reset Folder Override?",
            "Return this folder setting to its default location. Your files will not be deleted.",
            "Reset"
        )
    }

    BackHandler(enabled = true) { onDismiss() }

    ConsoleModalFrame(
        title = title,
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 490.dp,
        modifier = Modifier.testTag("settings_confirm_folder_reset_dialog"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ConsoleModalActionButton(
                    glyphButton = "B",
                    label = "Cancel",
                    accentColor = LauncherColors.FocusCyan,
                    focused = safeFocus == 0,
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_confirm_folder_reset_cancel")
                )
                ConsoleModalActionButton(
                    glyphButton = "A",
                    label = confirmLabel,
                    accentColor = accent,
                    focused = safeFocus == 1,
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_confirm_folder_reset_confirm")
                )
            }
        }
    ) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = LauncherColors.TextSecondary
        )
    }
}

private data class AboutCreditEntry(
    val section: String,
    val title: String,
    val creators: String,
    val license: String,
    val details: String,
    val source: String? = null
)

private val ABOUT_ARCDS_CREDITS: List<AboutCreditEntry> = listOf(
    AboutCreditEntry(
        section = "CONSOLE ARTWORK & VECTOR LOGOS",
        title = "Szymon Kulak — NSO-Inspired Hardware Art",
        creators = "Szymon Kulak (es-de-moderntheme-nsoicons)",
        license = "MIT License",
        details = "Human-crafted studio hardware illustrations shown on console cards inside the 3D Cover-Flow deck.",
        source = "github.com/szymon-kulak/es-de-moderntheme-nsoicons"
    ),
    AboutCreditEntry(
        section = "CONSOLE ARTWORK & VECTOR LOGOS",
        title = "ES-DE Linear Theme",
        creators = "Northwestern Software AB, Leon Styhre & Weestuarty",
        license = "MIT License",
        details = "Curated console system artwork and vector logo packaging based on ESonline, prepared offline as trimmed WebP assets for smooth 60fps rendering.",
        source = "gitlab.com/es-de/emulationstation-de"
    ),
    AboutCreditEntry(
        section = "CONSOLE ARTWORK & VECTOR LOGOS",
        title = "Dan Patrick — Console System Logos",
        creators = "Dan Patrick",
        license = "MIT (via ES-DE Linear)",
        details = "Carefully redrawn vector console logos adapted for crisp white rendering beneath each system illustration."
    ),
    AboutCreditEntry(
        section = "CONSOLE ARTWORK & VECTOR LOGOS",
        title = "Nintendo Switch 2 Hardware Photo",
        creators = "Crisco 1492 (Wikimedia Commons)",
        license = "CC BY-SA 4.0",
        details = "Cropped, downscaled handheld photograph bundled offline for the Nintendo Switch 2 folder card.",
        source = "commons.wikimedia.org/wiki/File:Nintendo_Switch_2_in_Handheld_Mode.png"
    ),
    AboutCreditEntry(
        section = "MONOCHROME HARDWARE BADGES & CONTROLLER VECTORS",
        title = "RetroArch Assets — XMB Monochrome Icons",
        creators = "Libretro, Kivutar & community contributors",
        license = "CC BY 4.0",
        details = "Crisp white silhouette hardware icons used in Emulator Profiles, Downloads, RomM, compact headers, and the etched controller vectors in animated backgrounds.",
        source = "github.com/libretro/retroarch-assets"
    ),
    AboutCreditEntry(
        section = "OPEN-SOURCE LIBRARIES & ICONS",
        title = "AndroidX, Jetpack Compose, Material Icons & Coil",
        creators = "Google & Coil contributors",
        license = "Apache License 2.0",
        details = "UI toolkit, system icons, and image decoding pipeline powering the dual-screen launcher."
    ),
    AboutCreditEntry(
        section = "TRADEMARK NOTICE",
        title = "Console & Brand Trademarks",
        creators = "Respective Hardware Manufacturers",
        license = "Notice",
        details = "All platform names, logos, and trademarks belong to their respective owners. ArcDS is an independent launcher with no manufacturer affiliation."
    )
)

/**
 * Unified About ArcDS full-screen modal combining What's New Changelog and Artwork & Open-Source Credits.
 */
@Composable
internal fun AboutArcDsFullScreenModal(
    versionName: String,
    versionCode: Int,
    hardwareLabel: String,
    activeSection: AboutArcDsSection,
    changelogDigest: ReleaseSummaryDigest?,
    subPageCommands: SharedFlow<ControllerCommand>,
    onSelectSection: (AboutArcDsSection) -> Unit,
    onDismiss: () -> Unit,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    var historyIndex by remember { mutableIntStateOf(0) }
    var showFullNotes by remember { mutableStateOf(false) }

    val historySections = changelogDigest?.historySections.orEmpty()
    val safeHistoryIdx = historyIndex.coerceIn(0, (historySections.size - 1).coerceAtLeast(0))
    val activeChangelogEntries: List<ChangelogEntry> = remember(changelogDigest, safeHistoryIdx, showFullNotes) {
        if (changelogDigest == null) {
            emptyList()
        } else {
            val section = historySections.getOrNull(safeHistoryIdx)
            val entries = section?.let { ChangelogParser.parseEntries(it) } ?: changelogDigest.allEntries
            if (showFullNotes) entries else ChangelogParser.pickBalancedHighlights(entries, 8)
        }
    }
    val activeVersionTag = historySections.getOrNull(safeHistoryIdx)?.versionTag
        ?: changelogDigest?.currentVersionTag
        ?: "v$versionName"

    LaunchedEffect(activeSection, safeHistoryIdx, showFullNotes) {
        listState.scrollToItem(0)
    }

    LaunchedEffect(subPageCommands, activeSection, activeChangelogEntries.size) {
        subPageCommands.collect { cmd ->
            when (cmd) {
                ControllerCommand.MOVE_UP -> {
                    val target = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                    onHapticTick()
                    listState.animateScrollToItem(target)
                }
                ControllerCommand.MOVE_DOWN -> {
                    val maxIdx = if (activeSection == AboutArcDsSection.WHATS_NEW) {
                        (activeChangelogEntries.size - 1).coerceAtLeast(0)
                    } else {
                        ABOUT_ARCDS_CREDITS.lastIndex
                    }
                    val target = (listState.firstVisibleItemIndex + 1).coerceAtMost(maxIdx)
                    onHapticTick()
                    listState.animateScrollToItem(target)
                }
                ControllerCommand.CONFIRM -> {
                    if (activeSection == AboutArcDsSection.WHATS_NEW && changelogDigest != null) {
                        showFullNotes = !showFullNotes
                        onHapticConfirm()
                    } else {
                        onHapticConfirm()
                        onDismiss()
                    }
                }
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.pageBackground)
            .consoleClickable { /* absorb backdrop taps */ }
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .navigationBarsPadding()
            .testTag("about_arcds_fullscreen_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StylizedPageTitle(
            title = "About ArcDS",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Close",
                    accentColor = accent,
                    primary = true,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("about_arcds_close_button")
                )
            }
        )

        // Brand Summary + Segmented Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(theme.cardSurface)
                .border(1.dp, theme.glassBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArcDsWordmark(
                    showTagline = false,
                    emblemSize = 30.dp,
                    titleSize = 18.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "v$versionName (build $versionCode)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                    Text(
                        text = hardwareLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "LB", tint = accent, scale = 0.80f)
                AboutArcDsSection.entries.forEach { section ->
                    val selected = section == activeSection
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) accent.copy(alpha = 0.22f) else theme.cardSurfaceStrong)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else theme.glassBorder,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .consoleClickable {
                                onSelectSection(section)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("about_arcds_tab_${section.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = section.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (selected) Color.White else LauncherColors.TextSecondary
                        )
                    }
                }
                ControllerGlyph(button = "RB", tint = accent, scale = 0.80f)
            }
        }

        if (activeSection == AboutArcDsSection.WHATS_NEW && changelogDigest != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RELEASE $activeVersionTag",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        ),
                        color = accent
                    )
                    if (historySections.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(theme.cardSurface)
                                    .border(1.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                                    .consoleClickable(enabled = safeHistoryIdx > 0) {
                                        historyIndex = (safeHistoryIdx - 1).coerceAtLeast(0)
                                        onHapticTick()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("◄ Newer", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(theme.cardSurface)
                                    .border(1.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                                    .consoleClickable(enabled = safeHistoryIdx < historySections.lastIndex) {
                                        historyIndex = (safeHistoryIdx + 1).coerceAtMost(historySections.lastIndex)
                                        onHapticTick()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Older ►", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .consoleClickable {
                            showFullNotes = !showFullNotes
                            onHapticConfirm()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("about_arcds_toggle_full_notes")
                ) {
                    Text(
                        text = if (showFullNotes) "Showing Full Notes" else "Showing Highlights (Tap for All)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                }
            }
        }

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
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(top = 2.dp, bottom = 16.dp, end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeSection == AboutArcDsSection.WHATS_NEW) {
                    if (activeChangelogEntries.isEmpty()) {
                        item(key = "no_changelog") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(theme.cardSurface)
                                    .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                                    .padding(18.dp)
                            ) {
                                Text(
                                    text = "ArcDS v$versionName release notes are up to date.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LauncherColors.TextSecondary
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = activeChangelogEntries,
                            key = { idx, entry -> "chg_${idx}_${entry.headline}" }
                        ) { _, entry ->
                            val badgeColor = when (entry.category) {
                                ChangelogCategory.ADDED -> LauncherColors.StatusGreen
                                ChangelogCategory.IMPROVED -> accent
                                ChangelogCategory.FIXED -> LauncherColors.FocusCyan
                                ChangelogCategory.REMOVED -> LauncherColors.AccentAmber
                                ChangelogCategory.OTHER -> LauncherColors.TextSecondary
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(theme.cardSurface)
                                    .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(badgeColor.copy(alpha = 0.16f))
                                            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = entry.category.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = badgeColor
                                        )
                                    }
                                    Text(
                                        text = entry.headline,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = CollectorDisplayFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                val bodyText = if (showFullNotes) {
                                    ChangelogParser.stripMarkdown(entry.detail)
                                } else {
                                    entry.summary
                                }
                                if (bodyText.isNotBlank() && bodyText != entry.headline) {
                                    Text(
                                        text = bodyText,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = ABOUT_ARCDS_CREDITS,
                        key = { idx, item -> "credit_${idx}_${item.title}" }
                    ) { idx, entry ->
                        val showHeader = idx == 0 || ABOUT_ARCDS_CREDITS[idx - 1].section != entry.section
                        val sectionAccent = when (entry.section) {
                            "CONSOLE ARTWORK & VECTOR LOGOS" -> accent
                            "MONOCHROME HARDWARE BADGES & CONTROLLER VECTORS" -> LauncherColors.FocusCyan
                            "OPEN-SOURCE LIBRARIES & ICONS" -> LauncherColors.StatusGreen
                            else -> LauncherColors.AccentAmber
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showHeader) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = if (idx == 0) 2.dp else 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = entry.section,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = CollectorHudMonoFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.1.sp
                                        ),
                                        color = sectionAccent
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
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
                                    .background(theme.cardSurface)
                                    .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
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
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(sectionAccent.copy(alpha = 0.18f))
                                            .border(1.dp, sectionAccent.copy(alpha = 0.60f), RoundedCornerShape(5.dp))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = entry.license,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = sectionAccent
                                        )
                                    }
                                }
                                Text(
                                    text = entry.creators,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = LauncherColors.TextPrimary.copy(alpha = 0.92f)
                                )
                                Text(
                                    text = entry.details,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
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
            }
            ConsoleLazyColumnScrollbar(
                state = listState,
                accentColor = accent,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        ControllerLegendBar(
            items = buildList {
                add("LB/RB" to "Section")
                add("▲▼" to "Scroll")
                if (activeSection == AboutArcDsSection.WHATS_NEW) {
                    add("A" to if (showFullNotes) "Highlights" else "Full Notes")
                }
                add("B" to "Close")
            }
        )
    }
}
