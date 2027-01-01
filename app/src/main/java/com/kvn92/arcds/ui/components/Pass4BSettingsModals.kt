package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.data.model.BulkScrapeQueueState
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.SaveFolderEntry
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.viewmodel.SaveFoldersNavState
import com.kvn92.arcds.viewmodel.SaveFoldersPageNavigator
import com.kvn92.arcds.viewmodel.SaveFoldersPane
import kotlinx.coroutines.flow.SharedFlow

/**
 * Full-screen Artwork Scrape Queue page:
 * - Left 42%: live segmented progress bar, counters, and offline cache summary.
 * - Right 58%: controller-focusable scrape actions (Missing Only, Refresh All, or Cancel Active Queue).
 */
@Composable
fun ScraperQueueModal(
    queueState: BulkScrapeQueueState,
    cacheLabel: String,
    onStartQueue: (ScrapeQueueMode) -> Unit,
    onCancelQueue: () -> Unit,
    onDismiss: () -> Unit,
    scrapeVideoPreviews: Boolean = true,
    onToggleVideoPreviews: () -> Unit = {},
    onOpenLaunchBoxOptions: () -> Unit = {},
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val isOled = theme.isOled
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardBg = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.86f)
    val dividerColor = if (isOled) {
        LauncherColors.TextPrimary.copy(alpha = 0.48f)
    } else {
        LauncherColors.TextPrimary.copy(alpha = 0.36f)
    }

    var focusedActionIndex by remember(queueState.isRunning) { mutableIntStateOf(0) }
    val actionCount = if (queueState.isRunning) 1 else 4
    val actionListState = rememberLazyListState()
    KeepListItemVisible(state = actionListState, focusedIndex = focusedActionIndex)

    LaunchedEffect(subPageCommands, queueState.isRunning) {
        subPageCommands?.collect { command ->
            when (command) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    if (focusedActionIndex > 0) {
                        focusedActionIndex -= 1
                        onHapticTick()
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    if (focusedActionIndex < actionCount - 1) {
                        focusedActionIndex += 1
                        onHapticTick()
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.MOVE_RIGHT -> {
                    if (!queueState.isRunning && focusedActionIndex == 2) {
                        onHapticConfirm()
                        onToggleVideoPreviews()
                    }
                }
                ControllerCommand.CONFIRM -> {
                    onHapticConfirm()
                    if (queueState.isRunning) {
                        onCancelQueue()
                    } else when (focusedActionIndex) {
                        0 -> onStartQueue(ScrapeQueueMode.MISSING_ONLY)
                        1 -> onStartQueue(ScrapeQueueMode.REFRESH_ALL)
                        2 -> onToggleVideoPreviews()
                        else -> onOpenLaunchBoxOptions()
                    }
                }
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("scraper_queue_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StylizedPageTitle(
            title = "Artwork Scrape Queue",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Back",
                    accentColor = accent,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("scraper_queue_back_button")
                )
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Left 42%: Live Progress & Offline Cache Summary
            Column(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Downloads box art, hero banners, snaps, clear logos, and video previews across your library. Custom picked media is never overwritten.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = LauncherColors.TextSecondary
                )

                // Offline Cache Stat Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "OFFLINE ART CACHE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = LauncherColors.TextMuted
                    )
                    Text(
                        text = cacheLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accent
                    )
                }

                // Live Queue Telemetry Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(
                            width = 1.dp,
                            color = if (queueState.isRunning) accent.copy(alpha = 0.65f) else theme.glassBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (queueState.isRunning) "QUEUE RUNNING" else "QUEUE STATUS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.9.sp
                            ),
                            color = if (queueState.isRunning) accent else LauncherColors.TextMuted
                        )
                        if (queueState.isRunning) {
                            ConsolePulsingLoader(accentColor = accent, compact = true)
                        }
                    }

                    ConsoleSegmentedBar(
                        progress = if (queueState.total > 0) queueState.progressFraction else 0f,
                        accentColor = accent,
                        segments = 20,
                        height = 9.dp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = queueState.statusMessage.ifBlank { "Idle — select a scrape mode on the right to begin." },
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.TextPrimary
                    )

                    if (queueState.total > 0) {
                        Text(
                            text = "Updated ${queueState.updated}  •  Custom kept ${queueState.skippedCustom}  •  Failed ${queueState.failed}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.5.sp
                            ),
                            color = LauncherColors.TextMuted
                        )
                    }
                }
            }

            // Crisp 2dp Solid Dividing Edge
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(dividerColor)
            )

            // Right 58%: Action Cards
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SCRAPE ACTIONS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )

                LazyColumn(
                    state = actionListState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    if (queueState.isRunning) {
                        item(key = "cancel_queue") {
                            SettingsSubPageActionCard(
                                title = "Cancel Active Queue",
                                description = "Stops remaining artwork downloads safely while preserving everything already cached.",
                                icon = Icons.Rounded.Cancel,
                                focused = focusedActionIndex == 0,
                                accent = LauncherColors.StatusRed,
                                isOled = isOled,
                                badge = "STOP",
                                onClick = {
                                    focusedActionIndex = 0
                                    onCancelQueue()
                                },
                                modifier = Modifier.testTag("scraper_queue_cancel_button")
                            )
                        }
                    } else {
                        item(key = "missing_only") {
                            SettingsSubPageActionCard(
                                title = "Missing Artwork Only",
                                description = "Recommended. Scans only games missing box art, hero art, logos, or video previews and fills gaps fast.",
                                icon = Icons.Rounded.AutoAwesome,
                                focused = focusedActionIndex == 0,
                                accent = accent,
                                isOled = isOled,
                                badge = "RECOMMENDED",
                                onClick = {
                                    focusedActionIndex = 0
                                    onStartQueue(ScrapeQueueMode.MISSING_ONLY)
                                },
                                modifier = Modifier.testTag("scraper_queue_missing_button")
                            )
                        }
                        item(key = "refresh_all") {
                            SettingsSubPageActionCard(
                                title = "Refresh All Metadata & Art",
                                description = "Re-queries LaunchBox GamesDB, ScreenScraper, SteamGridDB, and Libretro while keeping custom overrides intact.",
                                icon = Icons.Rounded.Refresh,
                                focused = focusedActionIndex == 1,
                                accent = accent,
                                isOled = isOled,
                                badge = "FULL SCAN",
                                onClick = {
                                    focusedActionIndex = 1
                                    onStartQueue(ScrapeQueueMode.REFRESH_ALL)
                                },
                                modifier = Modifier.testTag("scraper_queue_refresh_all_button")
                            )
                        }
                        item(key = "toggle_video_previews") {
                            SettingsSubPageActionCard(
                                title = "Scrape Video Previews",
                                description = "Scrape gameplay video previews from LaunchBox GamesDB & configured providers during queue runs.",
                                icon = Icons.Rounded.Videocam,
                                focused = focusedActionIndex == 2,
                                accent = accent,
                                isOled = isOled,
                                badge = if (scrapeVideoPreviews) "ON" else "OFF",
                                onClick = {
                                    focusedActionIndex = 2
                                    onToggleVideoPreviews()
                                },
                                modifier = Modifier.testTag("scraper_queue_video_preview_toggle")
                            )
                        }
                        item(key = "launchbox_options") {
                            SettingsSubPageActionCard(
                                title = "LaunchBox & Media Options",
                                description = "Choose provider & region priority, sync LaunchBox DB, and toggle 3D box faces, backs, spines, video previews & flyers.",
                                icon = Icons.Rounded.AutoAwesome,
                                focused = focusedActionIndex == 3,
                                accent = accent,
                                isOled = isOled,
                                badge = "OPTIONS",
                                onClick = {
                                    focusedActionIndex = 3
                                    onOpenLaunchBoxOptions()
                                },
                                modifier = Modifier.testTag("scraper_queue_launchbox_options_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Emulator Save Folders & ZIP Snapshots page:
 * - Left 42%: Snapshot summary + Bundle Launcher JSON switch + Export/Restore ZIP actions.
 * - Right 58%: + Add Save Folder CTA + scrollable registered save directories with Remove actions.
 */
@Composable
fun SaveFoldersModal(
    folders: List<SaveFolderEntry>,
    bundleWithBackup: Boolean,
    statusText: String,
    onAddFolder: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onToggleBundleBackup: () -> Unit,
    onExportSnapshot: () -> Unit,
    onRestoreSnapshot: () -> Unit,
    onDismiss: () -> Unit,
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val isOled = theme.isOled
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardBg = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.86f)
    val dividerColor = if (isOled) {
        LauncherColors.TextPrimary.copy(alpha = 0.48f)
    } else {
        LauncherColors.TextPrimary.copy(alpha = 0.36f)
    }

    var navState by remember { mutableStateOf(SaveFoldersNavState()) }
    val folderListState = rememberLazyListState()

    if (navState.pane == SaveFoldersPane.FOLDERS_LIST && navState.rightIndex > 0 && folders.isNotEmpty()) {
        KeepListItemVisible(
            state = folderListState,
            focusedIndex = (navState.rightIndex - 1).coerceIn(0, folders.lastIndex)
        )
    }

    LaunchedEffect(subPageCommands, folders) {
        subPageCommands?.collect { command ->
            val step = SaveFoldersPageNavigator.step(
                current = navState,
                command = command,
                folderCount = folders.size
            )
            if (step.activated) {
                onHapticConfirm()
                when (navState.pane) {
                    SaveFoldersPane.SUMMARY_ACTIONS -> when (navState.leftIndex) {
                        0 -> onToggleBundleBackup()
                        1 -> onExportSnapshot()
                        2 -> onRestoreSnapshot()
                    }
                    SaveFoldersPane.FOLDERS_LIST -> if (navState.rightIndex == 0) {
                        onAddFolder()
                    } else {
                        val folder = folders.getOrNull(navState.rightIndex - 1)
                        if (folder != null) {
                            onRemoveFolder(folder.id)
                            navState = navState.copy(
                                rightIndex = (navState.rightIndex - 1).coerceAtLeast(0)
                            )
                        }
                    }
                }
            } else if (step.nextState != navState) {
                navState = step.nextState
                onHapticTick()
            } else if (step.hitBoundary) {
                onHapticBoundary()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("save_folders_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StylizedPageTitle(
            title = "Emulator Save Folders",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Back",
                    accentColor = accent,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("save_folders_back_button")
                )
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Left 42%: Snapshot Summary, Bundle Switch & ZIP Export/Restore
            val leftActive = navState.pane == SaveFoldersPane.SUMMARY_ACTIONS
            Column(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Register save directories (RetroArch/saves, DuckStation memcards, Dolphin GC/Wii) for timestamped ZIP snapshots.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.5.sp),
                    color = LauncherColors.TextSecondary
                )

                if (statusText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                    }
                }

                // Left 0: Bundle Launcher JSON toggle
                val toggleFocused = leftActive && navState.leftIndex == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (toggleFocused) accent.copy(alpha = 0.16f) else cardBg)
                        .border(
                            width = if (toggleFocused) 2.dp else 1.dp,
                            color = if (toggleFocused) accent else theme.glassBorder,
                            shape = RoundedCornerShape(11.dp)
                        )
                        .consoleClickable {
                            navState = navState.copy(pane = SaveFoldersPane.SUMMARY_ACTIONS, leftIndex = 0)
                            onToggleBundleBackup()
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("save_folders_bundle_switch"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Include launcher backup JSON inside ZIP",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LauncherColors.TextPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    ConsoleMechanicalSwitch(
                        checked = bundleWithBackup,
                        accentColor = accent
                    )
                }

                // Left 1: Export ZIP Snapshot
                SettingsSubPageActionCard(
                    title = "Export Save Snapshot ZIP",
                    description = "Archives ${folders.size} registered folder${if (folders.size == 1) "" else "s"} into a timestamped ZIP file.",
                    icon = Icons.Rounded.Backup,
                    focused = leftActive && navState.leftIndex == 1,
                    accent = accent,
                    isOled = isOled,
                    onClick = {
                        navState = navState.copy(pane = SaveFoldersPane.SUMMARY_ACTIONS, leftIndex = 1)
                        onExportSnapshot()
                    },
                    modifier = Modifier.testTag("save_folders_export_button")
                )

                // Left 2: Restore ZIP Snapshot
                SettingsSubPageActionCard(
                    title = "Restore Save Snapshot ZIP",
                    description = "Extracts a previously saved snapshot back into your linked emulator folders.",
                    icon = Icons.Rounded.Restore,
                    focused = leftActive && navState.leftIndex == 2,
                    accent = accent,
                    isOled = isOled,
                    onClick = {
                        navState = navState.copy(pane = SaveFoldersPane.SUMMARY_ACTIONS, leftIndex = 2)
                        onRestoreSnapshot()
                    },
                    modifier = Modifier.testTag("save_folders_restore_button")
                )
            }

            // Crisp 2dp Solid Dividing Edge
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(dividerColor)
            )

            // Right 58%: Add Folder CTA + Scrollable Registered Save Folders
            val rightActive = navState.pane == SaveFoldersPane.FOLDERS_LIST
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "REGISTERED FOLDERS (${folders.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        ),
                        color = accent
                    )
                    Text(
                        text = "◄ Snapshot Tools  •  A Select",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = LauncherColors.TextMuted
                    )
                }

                // Right 0: + Add Save Folder
                val addFocused = rightActive && navState.rightIndex == 0
                val buttonTextColor = if (accent.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent)
                        .border(
                            width = if (addFocused) 2.5.dp else 0.dp,
                            color = if (addFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(11.dp)
                        )
                        .consoleClickable {
                            navState = navState.copy(pane = SaveFoldersPane.FOLDERS_LIST, rightIndex = 0)
                            onAddFolder()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("save_folders_add_button"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = buttonTextColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Add Emulator Save Folder",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = buttonTextColor
                    )
                }

                if (folders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg)
                            .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderSpecial,
                                contentDescription = null,
                                tint = LauncherColors.TextMuted,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "No save folders registered yet.",
                                style = MaterialTheme.typography.titleSmall,
                                color = LauncherColors.TextSecondary
                            )
                            Text(
                                text = "Select Add Emulator Save Folder above to link a RetroArch, Dolphin, or DuckStation saves directory.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LauncherColors.TextMuted
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LazyColumn(
                            state = folderListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp, end = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            itemsIndexed(folders, key = { _, item -> item.id }) { idx, folder ->
                                val isFocused = rightActive && navState.rightIndex == idx + 1
                                val shape = RoundedCornerShape(10.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clip(shape)
                                        .background(if (isFocused) accent.copy(alpha = 0.16f) else cardBg)
                                        .border(
                                            width = if (isFocused) 2.dp else 1.dp,
                                            color = if (isFocused) accent else theme.glassBorder,
                                            shape = shape
                                        )
                                        .consoleClickable {
                                            navState = navState.copy(
                                                pane = SaveFoldersPane.FOLDERS_LIST,
                                                rightIndex = idx + 1
                                            )
                                            onRemoveFolder(folder.id)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                        .testTag("save_folder_row_${folder.id}"),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderSpecial,
                                        contentDescription = null,
                                        tint = if (isFocused) accent else LauncherColors.TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.label,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = CollectorDisplayFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = LauncherColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = StorageUriUtils.friendlyFolderName(folder.treeUri),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontSize = 10.5.sp
                                            ),
                                            color = LauncherColors.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(LauncherColors.StatusRed.copy(alpha = 0.14f))
                                            .border(1.dp, LauncherColors.StatusRed.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                            .consoleClickable { onRemoveFolder(folder.id) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove save folder",
                                            tint = LauncherColors.StatusRed,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Remove",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = LauncherColors.StatusRed
                                        )
                                    }
                                }
                            }
                        }
                        ConsoleLazyColumnScrollbar(
                            state = folderListState,
                            accentColor = accent,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Custom Fallback Wallpaper page:
 * - Left 55%: Large framed live preview of the selected wallpaper (or active theme canvas).
 * - Right 45%: Status readout + controller-focusable Pick Image & Reset to Theme Canvas controls.
 */
@Composable
fun CustomWallpaperModal(
    currentWallpaperUri: String?,
    onPickImage: () -> Unit,
    onClearWallpaper: () -> Unit,
    onDismiss: () -> Unit,
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)

    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current
    val isOled = theme.isOled
    val pageBg = if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.98f)
    val cardBg = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.86f)
    val hasWallpaper = !currentWallpaperUri.isNullOrBlank()
    val actionCount = if (hasWallpaper) 2 else 1

    var focusedActionIndex by remember(hasWallpaper) { mutableIntStateOf(0) }

    LaunchedEffect(subPageCommands, hasWallpaper) {
        subPageCommands?.collect { command ->
            when (command) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> {
                    if (focusedActionIndex > 0) {
                        focusedActionIndex -= 1
                        onHapticTick()
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> {
                    if (focusedActionIndex < actionCount - 1) {
                        focusedActionIndex += 1
                        onHapticTick()
                    } else {
                        onHapticBoundary()
                    }
                }
                ControllerCommand.CONFIRM -> {
                    onHapticConfirm()
                    if (focusedActionIndex == 0) {
                        onPickImage()
                    } else if (hasWallpaper) {
                        onClearWallpaper()
                    }
                }
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("custom_wallpaper_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StylizedPageTitle(
            title = "Custom Fallback Wallpaper",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Back",
                    accentColor = accent,
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("custom_wallpaper_back_button")
                )
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left 55%: Large Live Wallpaper Preview Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.5.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .testTag("custom_wallpaper_preview_box")
            ) {
                if (hasWallpaper) {
                    AsyncImage(
                        model = currentWallpaperUri,
                        contentDescription = "Fallback wallpaper preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(maxWidth)
                            .height(maxHeight)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xCC04060A))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xB804060A))
                            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "ACTIVE CUSTOM WALLPAPER",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = LauncherColors.TextPrimary
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        theme.background,
                                        accent.copy(alpha = 0.18f),
                                        theme.backgroundElevated
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = null,
                                tint = accent.copy(alpha = 0.85f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Active Console Theme Canvas",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.TextPrimary
                            )
                            Text(
                                text = "Pick any photo from your handheld to replace the default canvas whenever a game has no hero art.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LauncherColors.TextSecondary
                            )
                        }
                    }
                }
            }

            // Right 45%: Pick Image & Clear Controls
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = "WALLPAPER CONTROLS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )
                Text(
                    text = "Shown softly behind your Library whenever a focused console or game does not have its own hero backdrop.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.5.sp),
                    color = LauncherColors.TextSecondary
                )

                SettingsSubPageActionCard(
                    title = if (hasWallpaper) "Choose Different Image" else "Pick Image from Device",
                    description = "Opens the Android Photo Picker — zero broad storage permissions required.",
                    icon = Icons.Rounded.Collections,
                    focused = focusedActionIndex == 0,
                    accent = accent,
                    isOled = isOled,
                    badge = "PHOTO PICKER",
                    onClick = {
                        focusedActionIndex = 0
                        onPickImage()
                    },
                    modifier = Modifier.testTag("custom_wallpaper_pick_button")
                )

                if (hasWallpaper) {
                    SettingsSubPageActionCard(
                        title = "Reset to Theme Canvas",
                        description = "Removes your custom image and restores the dynamic per-console atmosphere.",
                        icon = Icons.Rounded.DeleteOutline,
                        focused = focusedActionIndex == 1,
                        accent = LauncherColors.StatusRed,
                        isOled = isOled,
                        badge = "RESET",
                        onClick = {
                            focusedActionIndex = 1
                            onClearWallpaper()
                        },
                        modifier = Modifier.testTag("custom_wallpaper_clear_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSubPageActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    focused: Boolean,
    accent: Color,
    isOled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null
) {
    val theme = LocalConsoleTheme.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .background(
                    if (focused) {
                        Brush.horizontalGradient(
                            listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.04f))
                        )
                    } else {
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
                .consoleClickable(onClick = onClick)
                .padding(end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(44.dp)
                    .background(if (focused) accent else Color.Transparent)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) accent else theme.textSecondary,
                modifier = Modifier.size(21.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = theme.textStrong,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                    if (!badge.isNullOrBlank()) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = accent
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                    color = if (focused) theme.textStrong.copy(alpha = 0.85f) else LauncherColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Clip
                )
            }
        }
        ConsoleHairlineDivider()
    }
}
