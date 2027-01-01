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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.shizuku.ShizukuInstallState
import com.kvn92.arcds.core.shizuku.ShizukuPowerFeature
import com.kvn92.arcds.core.shizuku.ShizukuStatusSnapshot
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.components.ConsoleActionPillButton
import com.kvn92.arcds.ui.components.ConsoleHairlineDivider
import com.kvn92.arcds.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.arcds.ui.components.ConsoleMechanicalSwitch
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.KeepListItemVisible
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.viewmodel.ShizukuExcludedEmulatorUi
import com.kvn92.arcds.viewmodel.ShizukuGuideChapter
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@Immutable
data class ShizukuGuideActions(
    val onDismiss: () -> Unit = {},
    val onSelectChapter: (ShizukuGuideChapter) -> Unit = {},
    val onToggleMasterEnabled: () -> Unit = {},
    val onToggleFeature: (ShizukuPowerFeature) -> Unit = {},
    val onToggleExcludedPackage: (String) -> Unit = {},
    val onGetShizuku: () -> Unit = {},
    val onOpenShizukuApp: () -> Unit = {},
    val onOpenDeveloperOptions: () -> Unit = {},
    val onOpenAboutPhone: () -> Unit = {},
    val onRequestPermission: () -> Unit = {},
    val onRefreshStatus: () -> Unit = {},
    val onTestConnection: () -> Unit = {},
    val onAutoGrantPermissions: () -> Unit = {},
    val onCopyAdbCommand: () -> Unit = {}
)

private data class ShizukuComparisonRow(
    val capability: String,
    val withoutShizuku: String,
    val withShizuku: String,
    val withShizukuSingleScreen: String = withShizuku,
    val dualScreenOnly: Boolean = false
)

private val SHIZUKU_COMPARISON_ROWS = listOf(
    ShizukuComparisonRow(
        capability = "Launching & switching games",
        withoutShizuku = "Works normally. Emulators stay suspended in Android's background until you close them manually; clicking the same running game resumes it.",
        withShizuku = "Keeps your game alive when returning home, shows a RUNNING badge on active cards, and asks whether to close/restart background emulators for more resources when launching another game (Screen 2 is never closed).",
        withShizukuSingleScreen = "Keeps your game alive when returning home, shows a RUNNING badge on active cards, and asks whether to close/restart background emulators for more resources when launching another game."
    ),
    ShizukuComparisonRow(
        capability = "Stopping a running emulator",
        withoutShizuku = "Swipe the emulator away from Android Recents.",
        withShizuku = "Optional instant Stop inside the X Game Action menu and a two-tap Stop guard on the Companion bottom strip.",
        withShizukuSingleScreen = "Optional instant Stop inside the X Game Action menu."
    ),
    ShizukuComparisonRow(
        capability = "Live running status",
        withoutShizuku = "Tracks the last game launched by this frontend.",
        withShizuku = "Verifies live emulator process state so RUNNING badges and Stop controls only appear when an emulator is genuinely running."
    ),
    ShizukuComparisonRow(
        capability = "Dual-screen launch routing",
        withoutShizuku = "Uses standard Android display targeting for Screen 1 / Screen 2.",
        withShizuku = "Optional force-launch fallback helps stubborn emulators open on the chosen display while never auto-closing an emulator active on the other screen.",
        dualScreenOnly = true
    ),
    ShizukuComparisonRow(
        capability = "Android 12+ Game Mode",
        withoutShizuku = "Uses your device's default performance profile.",
        withShizuku = "Optional per-emulator Game Mode Performance boost right before launching a game."
    ),
    ShizukuComparisonRow(
        capability = "Launcher setup permissions",
        withoutShizuku = "Guided 8-permission checklist opens each Android settings screen for you.",
        withShizuku = "Optional one-tap Auto-Grant applies supported launcher permissions automatically."
    ),
    ShizukuComparisonRow(
        capability = "App updates from GitHub",
        withoutShizuku = "Downloads the APK and opens Android's standard Package Installer confirmation.",
        withShizuku = "Optional silent one-tap install directly from the verified update APK (falls back automatically if unavailable)."
    ),
    ShizukuComparisonRow(
        capability = "Quick Panel Wi-Fi control",
        withoutShizuku = "Opens Android's quick Wi-Fi sheet.",
        withShizuku = "Optional direct one-tap Wi-Fi on/off toggle right inside the Quick Android Panel."
    )
)

@Composable
fun ShizukuGuideFullScreenPage(
    status: ShizukuStatusSnapshot,
    preferences: LauncherPreferences,
    activeChapter: ShizukuGuideChapter,
    excludedEmulators: List<ShizukuExcludedEmulatorUi>,
    testResultMessage: String,
    isTestingConnection: Boolean,
    buttonGlyphStyle: ButtonGlyphStyle,
    swapFaceButtons: Boolean,
    hasDualScreen: Boolean = true,
    subPageCommands: SharedFlow<ControllerCommand>,
    actions: ShizukuGuideActions,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = actions.onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val pageBackground = theme.pageBackground
    val cardFill = theme.cardSurface
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var focusedItemIndex by remember(activeChapter) { mutableIntStateOf(0) }

    val comparisonRows = remember(hasDualScreen) {
        SHIZUKU_COMPARISON_ROWS
            .filter { hasDualScreen || !it.dualScreenOnly }
            .map { row ->
                if (hasDualScreen) row else row.copy(withShizuku = row.withShizukuSingleScreen)
            }
    }

    val individualFeatures = remember(hasDualScreen) {
        ShizukuPowerFeature.entries.filter { feature ->
            feature != ShizukuPowerFeature.MASTER_ENABLED &&
                feature != ShizukuPowerFeature.CLOSE_ON_GAME_SWITCH &&
                (hasDualScreen || feature != ShizukuPowerFeature.DUAL_SCREEN_FORCE_LAUNCH)
        }
    }

    val itemCountForChapter = when (activeChapter) {
        ShizukuGuideChapter.WITH_VS_WITHOUT -> 4 + comparisonRows.size
        ShizukuGuideChapter.STATUS_CONTROLS -> 3 + individualFeatures.size
        ShizukuGuideChapter.SETUP_TUTORIAL -> 7
        ShizukuGuideChapter.EXCLUDED_EMULATORS -> (1 + excludedEmulators.size).coerceAtLeast(2)
        ShizukuGuideChapter.TROUBLESHOOTING -> if (hasDualScreen) 4 else 3
    }

    LaunchedEffect(activeChapter) {
        focusedItemIndex = 0
        listState.scrollToItem(0)
    }

    LaunchedEffect(subPageCommands, activeChapter, status, preferences, excludedEmulators) {
        subPageCommands.collect { cmd ->
            val chapters = ShizukuGuideChapter.entries
            val chapterIdx = chapters.indexOf(activeChapter).coerceAtLeast(0)
            when (cmd) {
                ControllerCommand.PREV_HUB, ControllerCommand.MOVE_LEFT -> {
                    val prevIdx = (chapterIdx - 1).coerceAtLeast(0)
                    if (prevIdx == chapterIdx) {
                        onHapticBoundary()
                    } else {
                        onHapticTick()
                        actions.onSelectChapter(chapters[prevIdx])
                    }
                }
                ControllerCommand.NEXT_HUB, ControllerCommand.MOVE_RIGHT -> {
                    val nextIdx = (chapterIdx + 1).coerceAtMost(chapters.lastIndex)
                    if (nextIdx == chapterIdx) {
                        onHapticBoundary()
                    } else {
                        onHapticTick()
                        actions.onSelectChapter(chapters[nextIdx])
                    }
                }
                ControllerCommand.MOVE_UP -> {
                    val prev = (focusedItemIndex - 1).coerceAtLeast(0)
                    if (prev == focusedItemIndex) {
                        onHapticBoundary()
                    } else {
                        onHapticTick()
                        focusedItemIndex = prev
                    }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (focusedItemIndex + 1).coerceAtMost((itemCountForChapter - 1).coerceAtLeast(0))
                    if (next == focusedItemIndex) {
                        onHapticBoundary()
                    } else {
                        onHapticTick()
                        focusedItemIndex = next
                    }
                }
                ControllerCommand.ACTION_Y -> {
                    onHapticConfirm()
                    actions.onRefreshStatus()
                }
                ControllerCommand.CONFIRM -> {
                    onHapticConfirm()
                    when (activeChapter) {
                        ShizukuGuideChapter.STATUS_CONTROLS -> {
                            when (focusedItemIndex) {
                                0 -> triggerPrimaryStatusAction(status, actions)
                                1 -> actions.onToggleMasterEnabled()
                                in 2 until (2 + individualFeatures.size) -> {
                                    val feature = individualFeatures[focusedItemIndex - 2]
                                    actions.onToggleFeature(feature)
                                }
                                else -> actions.onAutoGrantPermissions()
                            }
                        }
                        ShizukuGuideChapter.SETUP_TUTORIAL -> {
                            when (focusedItemIndex) {
                                1 -> actions.onGetShizuku()
                                2 -> actions.onOpenAboutPhone()
                                3 -> actions.onOpenDeveloperOptions()
                                4 -> actions.onCopyAdbCommand()
                                5 -> triggerPrimaryStatusAction(status, actions)
                                else -> actions.onRefreshStatus()
                            }
                        }
                        ShizukuGuideChapter.EXCLUDED_EMULATORS -> {
                            val emu = excludedEmulators.getOrNull(focusedItemIndex - 1)
                            if (emu != null) {
                                actions.onToggleExcludedPackage(emu.packageName)
                            }
                        }
                        ShizukuGuideChapter.WITH_VS_WITHOUT -> {
                            if (focusedItemIndex == 0) {
                                actions.onSelectChapter(ShizukuGuideChapter.SETUP_TUTORIAL)
                            } else {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(
                                        (focusedItemIndex + 1).coerceAtMost((itemCountForChapter - 1).coerceAtLeast(0))
                                    )
                                }
                            }
                        }
                        ShizukuGuideChapter.TROUBLESHOOTING -> {
                            when (focusedItemIndex) {
                                0 -> actions.onOpenShizukuApp()
                                1 -> actions.onOpenDeveloperOptions()
                                else -> actions.onRefreshStatus()
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    KeepListItemVisible(state = listState, focusedIndex = focusedItemIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("shizuku_guide_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StylizedPageTitle(
                    title = "Shizuku (Optional)",
                    accentColor = accent
                )
                Text(
                    text = "Everything works without Shizuku. Add it anytime for silent emulator control & power shortcuts.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            StatusBadgeChip(
                status = status,
                masterEnabled = preferences.shizukuEnabled
            )
            Spacer(modifier = Modifier.width(8.dp))
            ConsoleActionPillButton(
                label = "Refresh",
                accentColor = accent,
                onClick = actions.onRefreshStatus,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shizuku_refresh_button")
            )
        }

        // Two-pane body: Left chapter rail + Right chapter content
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Open Left Chapter Rail
            Column(
                modifier = Modifier
                    .width(214.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = "CHAPTERS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = LauncherColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
                ConsoleHairlineDivider()
                ShizukuGuideChapter.entries.forEachIndexed { idx, chapter ->
                    val selected = chapter == activeChapter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .background(
                                if (selected) {
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.04f))
                                    )
                                } else {
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(Color.Transparent, Color.Transparent)
                                    )
                                }
                            )
                            .consoleClickable {
                                onHapticTick()
                                actions.onSelectChapter(chapter)
                            }
                            .padding(end = 10.dp)
                            .testTag("shizuku_chapter_${chapter.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(36.dp)
                                .background(if (selected) accent else Color.Transparent)
                        )
                        Icon(
                            imageVector = chapterIcon(chapter),
                            contentDescription = null,
                            tint = if (selected) accent else LauncherColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = chapter.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) theme.textStrong else LauncherColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = chapter.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                color = LauncherColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (idx < ShizukuGuideChapter.entries.lastIndex) {
                        ConsoleHairlineDivider()
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(theme.hairlineBorder)
            )

            // Right Content Pane
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(end = 10.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeChapter) {
                        ShizukuGuideChapter.WITH_VS_WITHOUT -> {
                            item(key = "intro_optional") {
                                ShizukuInfoCard(
                                    title = "Optional Enhancement — Zero Pressure",
                                    subtitle = "The launcher works completely fine without Shizuku.",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 0,
                                    icon = Icons.Rounded.Info,
                                    actionLabel = if (status.isReady) null else "Open Setup Guide",
                                    onAction = if (status.isReady) null else { { actions.onSelectChapter(ShizukuGuideChapter.SETUP_TUTORIAL) } }
                                ) {
                                    Text(
                                        text = "Shizuku is a trusted open-source Android bridge that grants temporary ADB-level permissions without rooting your handheld. If you never install it, this launcher stays 100% functional with standard Android APIs and zero nags.",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                            itemsIndexed(
                                items = comparisonRows,
                                key = { idx, _ -> "cmp_$idx" }
                            ) { idx, row ->
                                ComparisonCard(
                                    row = row,
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == idx + 1
                                )
                            }
                            item(key = "privacy_guarantees") {
                                ShizukuInfoCard(
                                    title = "Strict Privacy & Safety Scope",
                                    subtitle = "Exact actions this app can request — nothing else.",
                                    accentColor = LauncherColors.StatusGreen,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 1 + comparisonRows.size,
                                    icon = Icons.Rounded.Shield
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        BulletLine("Emulators only: Auto-close never stops native Android apps, streaming clients (Moonlight, GeForce NOW, Xbox), SystemUI, or Shizuku itself.")
                                        if (hasDualScreen) {
                                            BulletLine("Dual-screen isolation: Never auto-closes an emulator intentionally active on your opposite screen.")
                                        }
                                        BulletLine("No save tampering: Never reads, edits, or deletes your game saves, ROMs, or personal files.")
                                        BulletLine("Revoke anytime: Toggle off any feature below or revoke access inside the Shizuku app.")
                                    }
                                }
                            }
                            item(key = "save_safety_tips") {
                                ShizukuInfoCard(
                                    title = "RetroArch SaveRAM & Emulator Save Safety",
                                    subtitle = "Recommended emulator settings before enabling Auto-Close.",
                                    accentColor = LauncherColors.AccentAmber,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 2 + comparisonRows.size,
                                    icon = Icons.Rounded.WarningAmber
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        BulletLine("RetroArch (Important): By default RetroArch only flushes battery saves (.srm) on clean exit. Open RetroArch → Settings → Saving → set SaveRAM Autosave Interval to 10 seconds, and optionally enable Auto Save State / Auto Load State.")
                                        BulletLine("Dolphin / DuckStation / PPSSPP / ARMSX2: Memory cards flush automatically after in-game saves, but always wait 2 seconds after the save icon finishes before switching games.")
                                        BulletLine("Prefer manual exit for a specific emulator? Add it to Excluded Emulators so auto-close always skips it.")
                                    }
                                }
                            }
                            item(key = "deferred_backup_note") {
                                ShizukuInfoCard(
                                    title = "Coming Later: Android/data Save Sync",
                                    subtitle = "Planned for a dedicated Save Manager pass.",
                                    accentColor = LauncherColors.TextSecondary,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 3 + comparisonRows.size,
                                    icon = Icons.Rounded.Security
                                ) {
                                    Text(
                                        text = "Backing up locked Android/data emulator save folders via Shizuku is intentionally deferred to a future Save Manager update so this release stays focused on fast, rock-solid emulator control.",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                        }

                        ShizukuGuideChapter.STATUS_CONTROLS -> {
                            item(key = "live_status_hero") {
                                LiveStatusHeroCard(
                                    status = status,
                                    masterEnabled = preferences.shizukuEnabled,
                                    testResultMessage = testResultMessage,
                                    isTestingConnection = isTestingConnection,
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 0,
                                    onPrimaryAction = { triggerPrimaryStatusAction(status, actions) },
                                    onOpenSetup = { actions.onSelectChapter(ShizukuGuideChapter.SETUP_TUTORIAL) }
                                )
                            }
                            item(key = "master_toggle") {
                                FeatureToggleRowCard(
                                    title = "Enable Shizuku Power Features",
                                    description = "Master switch. Turn off to temporarily pause all Shizuku actions while keeping your settings and authorization intact.",
                                    checked = preferences.shizukuEnabled,
                                    enabled = true,
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 1,
                                    testTag = "shizuku_master_switch",
                                    onToggle = actions.onToggleMasterEnabled
                                )
                            }
                            itemsIndexed(
                                items = individualFeatures,
                                key = { _, feature -> "feat_${feature.name}" }
                            ) { idx, feature ->
                                val isChecked = isFeatureEnabled(preferences, feature)
                                FeatureToggleRowCard(
                                    title = feature.title,
                                    description = feature.subtitle,
                                    checked = isChecked,
                                    enabled = preferences.shizukuEnabled,
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == idx + 2,
                                    testTag = "shizuku_feature_${feature.name.lowercase()}",
                                    onToggle = { actions.onToggleFeature(feature) }
                                )
                            }
                            item(key = "auto_grant_permissions_card") {
                                ShizukuInfoCard(
                                    title = "One-Tap Auto-Grant Launcher Permissions",
                                    subtitle = "Applies supported Android permissions for this launcher without clicking through Settings.",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 2 + individualFeatures.size,
                                    icon = Icons.Rounded.Bolt,
                                    actionLabel = if (status.isReady) "Auto-Grant Now" else "Requires Active Shizuku",
                                    onAction = if (status.isReady) actions.onAutoGrantPermissions else null
                                ) {
                                    Text(
                                        text = "Grants Storage, Notifications, Usage Access, Display Overlay, Write Settings, and Bluetooth permissions for this app only. Does not modify permissions of any other app.",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                        }

                        ShizukuGuideChapter.SETUP_TUTORIAL -> {
                            item(key = "setup_checklist_summary") {
                                SetupReadinessStrip(
                                    status = status,
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 0
                                )
                            }
                            item(key = "step_1_install") {
                                TutorialStepCard(
                                    stepNumber = 1,
                                    title = "Install the Shizuku App",
                                    completed = status.installState != ShizukuInstallState.NOT_INSTALLED,
                                    body = "Install Shizuku from Obtainium or the official GitHub Releases page (moe.shizuku.privileged.api). Avoid third-party mirror sites.",
                                    actionLabel = "Get Shizuku",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 1,
                                    testTag = "shizuku_step_install_btn",
                                    onAction = actions.onGetShizuku
                                )
                            }
                            item(key = "step_2_dev_opts") {
                                TutorialStepCard(
                                    stepNumber = 2,
                                    title = "Enable Android Developer Options",
                                    completed = status.installState == ShizukuInstallState.RUNNING_NO_PERMISSION || status.isReady,
                                    body = "Open Settings → About handheld / About phone and tap Build number 7 times until \"You are now a developer!\" appears.",
                                    actionLabel = "Open About Phone",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 2,
                                    testTag = "shizuku_step_about_btn",
                                    onAction = actions.onOpenAboutPhone
                                )
                            }
                            item(key = "step_3_wireless_debug") {
                                TutorialStepCard(
                                    stepNumber = 3,
                                    title = "Start Shizuku via Wireless Debugging (Android 11+, No PC)",
                                    completed = status.installState == ShizukuInstallState.RUNNING_NO_PERMISSION || status.isReady,
                                    body = "1. Connect to Wi-Fi and open Shizuku → Pairing → Notification options.\n" +
                                        "2. Open Developer Options → enable Wireless debugging → tap Pair device with pairing code.\n" +
                                        "3. Enter the 6-digit code into the Shizuku notification.\n" +
                                        "4. Return to Shizuku and tap Start. (Handheld tip: on AYN Thor or dual-screen devices, keep Shizuku on Screen 1 and Developer Options on Screen 2 to enter the pairing code effortlessly.)",
                                    actionLabel = "Open Developer Options",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 3,
                                    testTag = "shizuku_step_dev_opts_btn",
                                    onAction = actions.onOpenDeveloperOptions
                                )
                            }
                            item(key = "step_4_usb_or_root") {
                                TutorialStepCard(
                                    stepNumber = 4,
                                    title = "Alternative: USB ADB (PC) or Root",
                                    completed = status.isReady,
                                    body = "Prefer USB over Wi-Fi? Enable USB Debugging and run this command from a PC:\n" +
                                        "adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh\n" +
                                        "On rooted handhelds (Magisk / KernelSU), simply tap Start for Root inside Shizuku — it auto-starts on every boot.",
                                    actionLabel = "Copy ADB Command",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 4,
                                    testTag = "shizuku_step_copy_adb_btn",
                                    onAction = actions.onCopyAdbCommand
                                )
                            }
                            item(key = "step_5_authorize") {
                                val ctaLabel = when (status.installState) {
                                    ShizukuInstallState.READY -> "Test Live Connection"
                                    ShizukuInstallState.RUNNING_NO_PERMISSION -> "Grant Permission"
                                    ShizukuInstallState.INSTALLED_STOPPED -> "Open Shizuku"
                                    ShizukuInstallState.NOT_INSTALLED -> "Get Shizuku"
                                }
                                TutorialStepCard(
                                    stepNumber = 5,
                                    title = "Authorize This Launcher & Verify",
                                    completed = status.isReady,
                                    body = "Once Shizuku shows \"Shizuku is running\", tap Grant Permission below and choose \"Allow all the time\". Then tap Test Live Connection to confirm the scoped UserService responds.",
                                    actionLabel = ctaLabel,
                                    accentColor = if (status.isReady) LauncherColors.StatusGreen else accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 5,
                                    testTag = "shizuku_step_authorize_btn",
                                    onAction = { triggerPrimaryStatusAction(status, actions) }
                                )
                            }
                            item(key = "step_6_next") {
                                ShizukuInfoCard(
                                    title = "Ready to Fine-Tune?",
                                    subtitle = "Every power feature has its own independent switch.",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 6,
                                    icon = Icons.Rounded.Tune,
                                    actionLabel = "Open Status & Controls",
                                    onAction = { actions.onSelectChapter(ShizukuGuideChapter.STATUS_CONTROLS) }
                                ) {
                                    Text(
                                        text = "Switch to Status & Controls to pick exactly which Shizuku helpers you want enabled, or open Excluded Emulators to protect any emulator from automatic closing.",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                        }

                        ShizukuGuideChapter.EXCLUDED_EMULATORS -> {
                            item(key = "unsaved_progress_advisory") {
                                ShizukuInfoCard(
                                    title = "Unsaved Progress Protection",
                                    subtitle = "Force-stopping an emulator ends it immediately like swiping it from Recents.",
                                    accentColor = LauncherColors.AccentAmber,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 0,
                                    icon = Icons.Rounded.WarningAmber
                                ) {
                                    Text(
                                        text = if (hasDualScreen) {
                                            "Excluded emulators are ALWAYS skipped by the game-switch close prompt (just like emulators running on Screen 2). You can still close them manually from the Companion strip or X menu if needed."
                                        } else {
                                            "Excluded emulators are ALWAYS skipped by the game-switch close prompt. You can still close them manually from the Game Options menu if needed."
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                            if (excludedEmulators.isEmpty()) {
                                item(key = "no_emulators_detected") {
                                    ShizukuInfoCard(
                                        title = "No Emulators Installed Yet",
                                        subtitle = "Installed emulators and custom emulator profiles appear here automatically.",
                                        accentColor = LauncherColors.TextSecondary,
                                        cardFill = cardFill,
                                        focused = focusedItemIndex == 1,
                                        icon = Icons.Rounded.Info
                                    ) {
                                        Text(
                                            text = "Once you install an emulator (such as RetroArch, Dolphin, PPSSPP, DuckStation, or ARMSX2), come back here anytime to exclude it from auto-closing.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LauncherColors.TextSecondary
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = excludedEmulators,
                                    key = { _, emu -> "excl_${emu.packageName}" }
                                ) { idx, emu ->
                                    FeatureToggleRowCard(
                                        title = emu.displayName,
                                        description = "${emu.consoleHint} • ${emu.packageName}",
                                        checked = emu.isExcluded,
                                        enabled = true,
                                        accentColor = LauncherColors.AccentAmber,
                                        cardFill = cardFill,
                                        focused = focusedItemIndex == idx + 1,
                                        badgeText = if (emu.isExcluded) "EXCLUDED" else "AUTO-CLOSE OK",
                                        testTag = "shizuku_exclude_${emu.packageName}",
                                        onToggle = { actions.onToggleExcludedPackage(emu.packageName) }
                                    )
                                }
                            }
                        }

                        ShizukuGuideChapter.TROUBLESHOOTING -> {
                            item(key = "faq_reboots") {
                                ShizukuInfoCard(
                                    title = "Why Does Non-Rooted Shizuku Stop After a Reboot?",
                                    subtitle = "Android resets Wireless Debugging ADB authorization on every full reboot.",
                                    accentColor = accent,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 0,
                                    icon = Icons.Rounded.Refresh,
                                    actionLabel = if (status.installState != ShizukuInstallState.NOT_INSTALLED) "Open Shizuku" else null,
                                    onAction = if (status.installState != ShizukuInstallState.NOT_INSTALLED) actions.onOpenShizukuApp else null
                                ) {
                                    Text(
                                        text = "You do NOT need to re-pair after a reboot! Just toggle Wireless Debugging ON, open Shizuku, and tap Start (takes ~10 seconds). If you previously authorized Shizuku, this launcher shows one quiet banner with an Open Shizuku button after reboot.",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = LauncherColors.TextSecondary
                                    )
                                }
                            }
                            item(key = "faq_battery") {
                                ShizukuInfoCard(
                                    title = "Service Disconnecting While Playing?",
                                    subtitle = "Prevent aggressive handheld battery savers from killing Shizuku.",
                                    accentColor = LauncherColors.AccentAmber,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == 1,
                                    icon = Icons.Rounded.Settings,
                                    actionLabel = "Open Developer Options",
                                    onAction = actions.onOpenDeveloperOptions
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        BulletLine("Set Shizuku's Battery usage to Unrestricted in Android App Info.")
                                        BulletLine("Keep \"Disable adb authorization timeout\" enabled in Developer Options if your ROM supports it.")
                                        BulletLine("If Shizuku disconnects mid-session, this launcher automatically falls back to normal Android behavior without errors.")
                                    }
                                }
                            }
                            if (hasDualScreen) {
                                item(key = "faq_dual_screen") {
                                    ShizukuInfoCard(
                                        title = "Dual-Screen Handheld Behavior",
                                        subtitle = "Safe browsing while an emulator runs on the other display.",
                                        accentColor = LauncherColors.StatusGreen,
                                        cardFill = cardFill,
                                        focused = focusedItemIndex == 2,
                                        icon = Icons.Rounded.Shield
                                    ) {
                                        Text(
                                            text = "When an emulator is intentionally running on your opposite display (for example, top screen playing while you browse the bottom screen), Auto-Close on Return will NEVER close it. Only launching a new game or tapping manual Stop will close it.",
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                            color = LauncherColors.TextSecondary
                                        )
                                    }
                                }
                            }
                            item(key = "faq_fallback") {
                                ShizukuInfoCard(
                                    title = "Zero-Failure Automatic Fallback",
                                    subtitle = "Nothing breaks if Shizuku is uninstalled, stopped, or revoked.",
                                    accentColor = LauncherColors.TextSecondary,
                                    cardFill = cardFill,
                                    focused = focusedItemIndex == if (hasDualScreen) 3 else 2,
                                    icon = Icons.Rounded.CheckCircle
                                ) {
                                    Text(
                                        text = "Every Shizuku capability wraps a standard Android fallback: game launching falls back to standard ActivityOptions, self-updates fall back to Android's Package Installer, and Quick Panel Wi-Fi falls back to Android's Wi-Fi panel.",
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                        color = LauncherColors.TextSecondary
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
        }

        // Persistent Controller Legend Footer
        ConsoleHairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendHint(button = "LB/RB", label = "Chapters", style = buttonGlyphStyle, swap = swapFaceButtons, accent = accent)
            LegendHint(button = "A", label = "Toggle / Action", style = buttonGlyphStyle, swap = swapFaceButtons, accent = accent)
            LegendHint(button = "Y", label = "Refresh Status", style = buttonGlyphStyle, swap = swapFaceButtons, accent = accent)
            Spacer(modifier = Modifier.weight(1f))
            LegendHint(button = "B", label = "Back to Settings", style = buttonGlyphStyle, swap = swapFaceButtons, accent = accent)
        }
    }
}

private fun triggerPrimaryStatusAction(
    status: ShizukuStatusSnapshot,
    actions: ShizukuGuideActions
) {
    when (status.installState) {
        ShizukuInstallState.NOT_INSTALLED -> actions.onGetShizuku()
        ShizukuInstallState.INSTALLED_STOPPED -> actions.onOpenShizukuApp()
        ShizukuInstallState.RUNNING_NO_PERMISSION -> actions.onRequestPermission()
        ShizukuInstallState.READY -> actions.onTestConnection()
    }
}

private fun isFeatureEnabled(prefs: LauncherPreferences, feature: ShizukuPowerFeature): Boolean = when (feature) {
    ShizukuPowerFeature.MASTER_ENABLED -> prefs.shizukuEnabled
    ShizukuPowerFeature.SEAMLESS_AUTO_CLOSE_ON_SWITCH -> prefs.seamlessAutoCloseEmulatorsOnSwitch
    ShizukuPowerFeature.CLOSE_ON_GAME_SWITCH -> prefs.shizukuCloseOnGameSwitch
    ShizukuPowerFeature.LIVE_PROCESS_CHECK -> prefs.shizukuLiveProcessCheck
    ShizukuPowerFeature.DUAL_SCREEN_FORCE_LAUNCH -> prefs.shizukuDualScreenForceLaunch
    ShizukuPowerFeature.GAME_MODE_PERFORMANCE -> prefs.shizukuGameModePerformance
    ShizukuPowerFeature.SILENT_SELF_UPDATE -> prefs.shizukuSilentSelfUpdate
    ShizukuPowerFeature.DIRECT_WIFI_TOGGLE -> prefs.shizukuDirectWifiToggle
}

private fun chapterIcon(chapter: ShizukuGuideChapter): ImageVector = when (chapter) {
    ShizukuGuideChapter.WITH_VS_WITHOUT -> Icons.Rounded.Info
    ShizukuGuideChapter.STATUS_CONTROLS -> Icons.Rounded.Tune
    ShizukuGuideChapter.SETUP_TUTORIAL -> Icons.Rounded.Bolt
    ShizukuGuideChapter.EXCLUDED_EMULATORS -> Icons.Rounded.Shield
    ShizukuGuideChapter.TROUBLESHOOTING -> Icons.Rounded.Refresh
}

@Composable
private fun StatusBadgeChip(
    status: ShizukuStatusSnapshot,
    masterEnabled: Boolean
) {
    val label = status.settingsSummaryPill(masterEnabled)
    val badgeColor = when {
        status.isReady && masterEnabled -> LauncherColors.StatusGreen
        status.installState == ShizukuInstallState.RUNNING_NO_PERMISSION -> LauncherColors.AccentAmber
        else -> LauncherColors.TextSecondary
    }
    Row(
        modifier = Modifier
            .clip(ConsolePlateShapes.Chip)
            .background(badgeColor.copy(alpha = 0.14f))
            .border(1.dp, badgeColor.copy(alpha = 0.45f), ConsolePlateShapes.Chip)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("shizuku_status_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(badgeColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = badgeColor
        )
    }
}

@Composable
private fun LiveStatusHeroCard(
    status: ShizukuStatusSnapshot,
    masterEnabled: Boolean,
    testResultMessage: String,
    isTestingConnection: Boolean,
    accentColor: Color,
    cardFill: Color,
    focused: Boolean,
    onPrimaryAction: () -> Unit,
    onOpenSetup: () -> Unit
) {
    val statusColor = when {
        status.isReady && masterEnabled -> LauncherColors.StatusGreen
        status.installState == ShizukuInstallState.RUNNING_NO_PERMISSION -> LauncherColors.AccentAmber
        else -> accentColor
    }
    val headline = when (status.installState) {
        ShizukuInstallState.NOT_INSTALLED -> "Shizuku Not Installed (Optional)"
        ShizukuInstallState.INSTALLED_STOPPED -> "Shizuku Installed — Service Stopped"
        ShizukuInstallState.RUNNING_NO_PERMISSION -> "Shizuku Running — Waiting for Permission"
        ShizukuInstallState.READY -> if (masterEnabled) "Shizuku Active & Ready" else "Shizuku Connected (Paused)"
    }
    val privLabel = status.privilegeLabel ?: "ADB Shell"
    val detail = when (status.installState) {
        ShizukuInstallState.NOT_INSTALLED ->
            "Your launcher works great without Shizuku. Install it anytime from the Setup Guide to unlock silent emulator closing and power shortcuts."
        ShizukuInstallState.INSTALLED_STOPPED ->
            "Open the Shizuku app and tap Start (via Wireless Debugging, USB ADB, or Root) to activate background emulator controls."
        ShizukuInstallState.RUNNING_NO_PERMISSION ->
            "Shizuku is running ($privLabel). Grant permission so this launcher can bind its scoped emulator control service."
        ShizukuInstallState.READY ->
            "Connected via $privLabel" +
                (status.shizukuVersion?.let { " • Binder v$it" } ?: "") +
                (if (status.lastPingMs != null) " • Control Service Verified" else " • On-Demand Binding Ready")
    }
    val ctaLabel = when (status.installState) {
        ShizukuInstallState.NOT_INSTALLED -> "Get Shizuku"
        ShizukuInstallState.INSTALLED_STOPPED -> "Open Shizuku"
        ShizukuInstallState.RUNNING_NO_PERMISSION -> "Grant Permission"
        ShizukuInstallState.READY -> if (isTestingConnection) "Testing..." else "Test Connection"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(cardFill)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) statusColor else statusColor.copy(alpha = 0.35f),
                shape = ConsolePlateShapes.Banner
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (status.isReady) Icons.Rounded.CheckCircle else Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = LauncherColors.TextSecondary
                )
            }
        }
        if (testResultMessage.isNotBlank()) {
            Text(
                text = testResultMessage,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    color = if (testResultMessage.startsWith("Connected")) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                )
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConsoleActionPillButton(
                label = ctaLabel,
                accentColor = statusColor,
                onClick = onPrimaryAction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shizuku_primary_cta_button")
            )
            if (!status.isReady) {
                ConsoleActionPillButton(
                    label = "5-Step Setup Guide",
                    accentColor = LauncherColors.TextSecondary,
                    onClick = onOpenSetup,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shizuku_open_setup_cta")
                )
            }
        }
    }
}

@Composable
private fun FeatureToggleRowCard(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    accentColor: Color,
    cardFill: Color,
    focused: Boolean,
    badgeText: String? = null,
    testTag: String,
    onToggle: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(
                    if (focused) {
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(accentColor.copy(alpha = 0.22f), accentColor.copy(alpha = 0.04f))
                        )
                    } else {
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.Transparent)
                        )
                    }
                )
                .consoleClickable(enabled = enabled, onClick = onToggle)
                .padding(end = 12.dp)
                .testTag(testTag),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(40.dp)
                    .background(if (focused) accentColor else Color.Transparent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (enabled) theme.textStrong else LauncherColors.TextMuted
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (checked) accentColor else LauncherColors.TextMuted
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp, fontSize = 11.5.sp),
                    color = if (enabled) LauncherColors.TextSecondary else LauncherColors.TextMuted
                )
            }
            ConsoleMechanicalSwitch(
                checked = checked,
                accentColor = accentColor
            )
        }
        ConsoleHairlineDivider()
    }
}

@Composable
private fun ComparisonCard(
    row: ShizukuComparisonRow,
    accentColor: Color,
    cardFill: Color,
    focused: Boolean
) {
    val theme = LocalConsoleTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(if (focused) accentColor.copy(alpha = 0.08f) else cardFill)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accentColor else theme.hairlineBorder,
                shape = ConsolePlateShapes.Banner
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = row.capability,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = CollectorDisplayFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = theme.textStrong
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ConsolePlateShapes.Control)
                    .background(theme.subtleFillColor())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "WITHOUT SHIZUKU (DEFAULT)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = row.withoutShizuku,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                    color = LauncherColors.TextSecondary
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(ConsolePlateShapes.Control)
                    .background(accentColor.copy(alpha = 0.07f))
                    .border(1.dp, accentColor.copy(alpha = 0.22f), ConsolePlateShapes.Control)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "WITH SHIZUKU (OPTIONAL)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accentColor
                )
                Text(
                    text = row.withShizuku,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                    color = theme.textStrong
                )
            }
        }
    }
}

@Composable
private fun SetupReadinessStrip(
    status: ShizukuStatusSnapshot,
    accentColor: Color,
    cardFill: Color,
    focused: Boolean
) {
    val theme = LocalConsoleTheme.current
    val installed = status.installState != ShizukuInstallState.NOT_INSTALLED
    val running = status.installState == ShizukuInstallState.RUNNING_NO_PERMISSION || status.isReady
    val authorized = status.isReady

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(cardFill)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accentColor else theme.hairlineBorder,
                shape = ConsolePlateShapes.Banner
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReadinessMilestone("1. Installed", installed)
        ReadinessMilestone("2. Service Running", running)
        ReadinessMilestone("3. Authorized", authorized)
    }
}

@Composable
private fun ReadinessMilestone(label: String, done: Boolean) {
    val color = if (done) LauncherColors.StatusGreen else LauncherColors.TextMuted
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = if (done) FontWeight.Bold else FontWeight.Medium
            ),
            color = color
        )
    }
}

@Composable
private fun TutorialStepCard(
    stepNumber: Int,
    title: String,
    completed: Boolean,
    body: String,
    actionLabel: String,
    accentColor: Color,
    cardFill: Color,
    focused: Boolean,
    testTag: String,
    onAction: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val stepColor = if (completed) LauncherColors.StatusGreen else accentColor
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(if (focused) stepColor.copy(alpha = 0.09f) else cardFill)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) stepColor else theme.hairlineBorder,
                shape = ConsolePlateShapes.Banner
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(stepColor.copy(alpha = 0.18f))
                    .border(1.dp, stepColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (completed) "✓" else stepNumber.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = stepColor
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            ConsoleActionPillButton(
                label = actionLabel,
                accentColor = stepColor,
                onClick = onAction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            )
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = LauncherColors.TextSecondary
        )
    }
}

@Composable
private fun ShizukuInfoCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    cardFill: Color,
    focused: Boolean,
    icon: ImageVector,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ConsolePlateShapes.Banner)
            .background(if (focused) accentColor.copy(alpha = 0.09f) else cardFill)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = if (focused) accentColor else accentColor.copy(alpha = 0.28f),
                shape = ConsolePlateShapes.Banner
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = LauncherColors.TextMuted
                )
            }
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                ConsoleActionPillButton(
                    label = actionLabel,
                    accentColor = accentColor,
                    onClick = onAction,
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }
        content()
    }
}

@Composable
private fun BulletLine(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = LauncherColors.TextSecondary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
            color = LauncherColors.TextSecondary
        )
    }
}

@Composable
private fun LegendHint(
    button: String,
    label: String,
    style: ButtonGlyphStyle,
    swap: Boolean,
    accent: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ControllerGlyph(
            button = button,
            actionLabel = label,
            tint = accent
        )
    }
}
