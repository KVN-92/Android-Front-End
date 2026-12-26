package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvn92.androidfrontend.R
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.ui.components.AlphabetFastScrollBar
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsolePulsingLoader
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.ServiceSplitLoginPage
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.androidfrontend.viewmodel.RommUiState
import com.kvn92.androidfrontend.viewmodel.ServiceLoginFocusSlot

@Composable
fun RommScreen(
    uiState: RommUiState,
    onSyncClick: () -> Unit,
    onGameClick: (Int) -> Unit,
    onSelectSystemFilter: (String?) -> Unit = {},
    onToggleBatchMode: () -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onDownloadSelectedBatch: () -> Unit = {},
    onSelectAlphabetBucket: (Char) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onConnectRomm: (String, String) -> Unit = { _, _ -> },
    onLoginFocusSlotChange: (ServiceLoginFocusSlot) -> Unit = {},
    modifier: Modifier = Modifier,
    showFloatingPrompts: Boolean = true
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val theme = LocalConsoleTheme.current

    if (!uiState.isConfigured) {
        ServiceSplitLoginPage(
            illustrationResId = R.drawable.img_romm_login_art_1798170912484,
            illustrationContentDescription = "RomM dark neon cloud vault illustration",
            serviceBadge = "RomM Cloud Vault",
            artHeadline = "Your Self-Hosted ROM Vault",
            artTagline = "Browse cloud platforms, sync offline covers, and download games straight to your handheld.",
            formTitle = "Connect to RomM Server",
            formSubtitle = "Sign in directly with your server address and client API token.",
            primaryFieldLabel = "Server URL",
            primaryFieldPlaceholder = "https://romm.example.com",
            primaryFieldIcon = Icons.Rounded.Cloud,
            initialPrimaryValue = uiState.serverUrl,
            primaryKeyboardMode = ConsoleKeyboardInputMode.SERVER_URL,
            secretFieldLabel = "Client API Token",
            secretFieldPlaceholder = "Paste your read-only RomM token",
            secretFieldIcon = Icons.Rounded.Key,
            secretKeyboardMode = ConsoleKeyboardInputMode.SECRET_TOKEN,
            setupHint = "Tip: Generate a read-only token in RomM → Settings → API Tokens.",
            connectButtonLabel = "Connect Server",
            accentColor = accent,
            isBusy = uiState.isSyncing,
            statusError = uiState.statusMessage.takeIf { it.isNotBlank() && !uiState.isSyncing },
            testTagPrefix = "romm",
            onConnect = onConnectRomm,
            focusedSlot = uiState.loginFocusSlot,
            activationPulse = uiState.loginActivationPulse,
            activatedSlot = uiState.loginActivatedSlot,
            onFocusSlotChanged = onLoginFocusSlotChange,
            modifier = modifier
        )
        return
    }

    val columns = GamesGridLayoutMath.COLUMNS
    val rows = GamesGridLayoutMath.VISIBLE_ROWS
    val totalPages = GamesGridLayoutMath.pageCount(uiState.cloudGames.size)
    val focusedPage = GamesGridLayoutMath.pageForIndex(uiState.focusedIndex).coerceIn(0, totalPages - 1)
    val startIndex = GamesGridLayoutMath.pageStartIndex(focusedPage)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = if (uiState.alphabetBar.visible) 6.dp else 16.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        StylizedPageTitle(
            title = "RomM",
            accentColor = accent,
            modifier = Modifier.padding(end = if (uiState.alphabetBar.visible) 10.dp else 0.dp),
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.cloudGames.isNotEmpty() || uiState.isBatchMode) {
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Chip)
                                .background(
                                    if (uiState.isBatchMode) accent.copy(alpha = 0.24f)
                                    else theme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (uiState.isBatchMode) accent else theme.glassBorder,
                                    ConsolePlateShapes.Chip
                                )
                                .consoleClickable(onClick = onToggleBatchMode)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Checklist,
                                null,
                                tint = if (uiState.isBatchMode) accent else LauncherColors.TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (uiState.isBatchMode) "Done" else "Select",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.isBatchMode) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                            )
                        }
                    }
                    if (uiState.isConfigured) {
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Chip)
                                .background(accent.copy(alpha = 0.20f))
                                .border(1.dp, accent.copy(alpha = 0.7f), ConsolePlateShapes.Chip)
                                .consoleClickable(onClick = onSyncClick)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isSyncing) {
                                ConsolePulsingLoader(accentColor = accent, compact = true)
                            } else {
                                Icon(Icons.Rounded.CloudSync, null, tint = accent, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = if (uiState.isSyncing) "Syncing..." else "Sync",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextPrimary
                            )
                        }
                    }
                    val dlLabel = if (uiState.activeQueueCount > 0) {
                        "Queue (${uiState.activeQueueCount})"
                    } else {
                        "Queue"
                    }
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .background(
                                if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan.copy(alpha = 0.18f)
                                else theme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan.copy(alpha = 0.65f)
                                else theme.glassBorder,
                                ConsolePlateShapes.Chip
                            )
                            .consoleClickable(onClick = onOpenDownloads)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            null,
                            tint = if (uiState.activeQueueCount > 0) LauncherColors.FocusCyan else LauncherColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            dlLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.activeQueueCount > 0) LauncherColors.TextPrimary else LauncherColors.TextSecondary
                        )
                    }
                }
            }
        )

        // Compact Storefront Spotlight Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            theme.glassSurfaceStrong
                        )
                    )
                )
                .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = if (uiState.isConfigured) uiState.serverUrl else "RomM Server Not Connected",
                    style = MaterialTheme.typography.labelLarge,
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = uiState.statusMessage.ifBlank {
                        if (uiState.isConfigured) {
                            "Browse synced cloud covers and queue direct ROM transfers to your library."
                        } else {
                            "Connect your self-hosted RomM address and read-only API token in Settings."
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (uiState.isConfigured) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StorefrontStatChip(label = "SYS", value = "${uiState.platformCount}", accent = accent)
                    StorefrontStatChip(label = "CLOUD", value = "${uiState.totalCloudCount}", accent = accent)
                    StorefrontStatChip(label = "LOCAL", value = "${uiState.localGamesCount}", accent = LauncherColors.StatusGreen)
                    if (totalPages > 1) {
                        Box(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Badge)
                                .background(theme.backgroundElevated)
                                .border(1.dp, theme.glassBorder, ConsolePlateShapes.Badge)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "PG ${focusedPage + 1}/$totalPages",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.sp
                                ),
                                color = LauncherColors.TextSecondary
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Control)
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent, ConsolePlateShapes.Control)
                        .consoleClickable(onClick = onOpenSettings)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Settings, null, tint = accent, modifier = Modifier.size(14.dp))
                    Text("Configure", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextPrimary)
                }
            }
        }

        // Live active download bar
        val activeItem = uiState.activeDownloadItem
        if (activeItem != null) {
            val waitingCount = (uiState.activeQueueCount - 1).coerceAtLeast(0)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .consoleClickable(onClick = onOpenDownloads)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("DL: ${activeItem.title}")
                        if (waitingCount > 0) append(" (+$waitingCount)")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.45f)
                )
                ConsoleSegmentedBar(
                    progress = activeItem.progressFraction.coerceIn(0f, 1f),
                    accentColor = accent,
                    segments = 16,
                    height = 6.dp,
                    modifier = Modifier.weight(0.45f)
                )
                Text(
                    text = "${(activeItem.progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = accent
                )
            }
        }

        // Single-row System Filter strip (LB / RB)
        if (uiState.systemFilters.size >= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "LB", tint = accent)
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(uiState.systemFilters, key = { it.consoleId ?: "__all__" }) { opt ->
                        val selected = opt.consoleId == uiState.selectedConsoleId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) accent.copy(alpha = 0.24f) else theme.glassSurface)
                                .border(
                                    1.dp,
                                    if (selected) accent else theme.glassBorder,
                                    RoundedCornerShape(8.dp)
                                )
                                .consoleClickable { onSelectSystemFilter(opt.consoleId) }
                                .padding(horizontal = 9.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = "${opt.label} (${opt.count})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
                ControllerGlyph(button = "RB", tint = accent)
            }
        }

        // Compact Batch Download Bar
        if (uiState.isBatchMode) {
            val allVisibleSelected = uiState.cloudGames.isNotEmpty() &&
                uiState.cloudGames.all { it.id in uiState.selectedGameIds }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.selectedGameIds.size} selected",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (allVisibleSelected) "Clear Visible" else "Select All",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .consoleClickable(onClick = onToggleSelectAll)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Row(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Chip)
                            .background(
                                if (uiState.selectedGameIds.isNotEmpty()) accent.copy(alpha = 0.28f)
                                else theme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (uiState.selectedGameIds.isNotEmpty()) accent else theme.glassBorder,
                                ConsolePlateShapes.Chip
                            )
                            .consoleClickable(enabled = uiState.selectedGameIds.isNotEmpty(), onClick = onDownloadSelectedBatch)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudDownload, null, tint = LauncherColors.TextPrimary, modifier = Modifier.size(13.dp))
                        Text(
                            text = "Download (${uiState.selectedGameIds.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherColors.TextPrimary
                        )
                    }
                }
            }
        }

        if (uiState.cloudGames.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        uiState.totalCloudCount > 0 -> "No cloud ROMs match this system filter."
                        uiState.isConfigured -> "No cloud ROMs synced yet. Press Sync (or Y) to pull your RomM library."
                        else -> "Set up RomM in Settings to browse and download your cloud ROMs here."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val metrics = GamesGridLayoutMath.computeMetrics(
                        viewportHeightDp = maxHeight.value,
                        spacingDp = 8f,
                        innerPaddingDp = 4f,
                        footerHeightDp = 34f
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (rowIdx in 0 until rows) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (colIdx in 0 until columns) {
                                    val absoluteIdx = startIndex + rowIdx * columns + colIdx
                                    val game = uiState.cloudGames.getOrNull(absoluteIdx)
                                    if (game != null) {
                                        RommStorefrontCard(
                                            game = game,
                                            queueItem = uiState.queueStatusesByGameId[game.id],
                                            focused = absoluteIdx == uiState.focusedIndex && !uiState.alphabetBar.isFocused,
                                            isBatchMode = uiState.isBatchMode,
                                            isSelected = game.id in uiState.selectedGameIds,
                                            footerHeightDp = metrics.footerHeightDp,
                                            onClick = { onGameClick(absoluteIdx) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    } else {
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight())
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.alphabetBar.visible) {
                    AlphabetFastScrollBar(
                        state = uiState.alphabetBar,
                        accentColor = accent,
                        onSelectBucket = onSelectAlphabetBucket,
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun StorefrontStatChip(
    label: String,
    value: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = LauncherColors.TextMuted
        )
    }
}

@Composable
private fun RommStorefrontCard(
    game: GameItem,
    queueItem: DownloadQueueItem?,
    focused: Boolean,
    isBatchMode: Boolean,
    isSelected: Boolean,
    footerHeightDp: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val style = ConsolePlatformPalette.forConsoleId(game.consoleId)
    val cardAccent = if (isSelected) LauncherColors.StatusGreen else style.primaryAccent
    val artUrl = game.boxArtUrl?.takeIf { it.isNotBlank() }
        ?: game.heroArtUrl?.takeIf { it.isNotBlank() }

    val (badgeText, badgeColor) = when (queueItem?.status) {
        DownloadQueueStatus.DOWNLOADING -> "${(queueItem.progressFraction * 100).toInt()}%" to LauncherColors.FocusCyan
        DownloadQueueStatus.QUEUED -> "QUEUED" to LauncherColors.TextSecondary
        DownloadQueueStatus.PAUSED -> "PAUSED" to LauncherColors.AccentAmber
        DownloadQueueStatus.FAILED -> "RETRY" to LauncherColors.AccentAmber
        DownloadQueueStatus.COMPLETED -> "SAVED" to LauncherColors.StatusGreen
        else -> "CLOUD" to style.primaryAccent
    }

    FocusFrame(
        focused = focused,
        onClick = onClick,
        cornerRadius = 11.dp,
        accentColor = cardAccent,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.02f,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                style.primaryAccent.copy(alpha = 0.14f),
                                theme.backgroundElevated
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (artUrl != null) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = game.displayTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    ConsoleHardwareEmblem(
                        consoleId = game.consoleId,
                        primaryAccent = style.primaryAccent,
                        secondaryAccent = style.secondaryAccent,
                        strokeAlpha = 0.65f,
                        modifier = Modifier.size(44.dp)
                    )
                }

                // Top status badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(0.8.dp, badgeColor.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = badgeColor,
                        maxLines = 1
                    )
                }

                if (isBatchMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = if (isSelected) LauncherColors.StatusGreen else LauncherColors.TextPrimary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(footerHeightDp.dp)
                    .background(theme.glassSurfaceStrong.copy(alpha = 0.94f))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = game.displayTitle,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(style.monogram, game.releaseYear?.toString()).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 8.5.sp
                    ),
                    color = style.primaryAccent,
                    maxLines = 1
                )
            }

            if (queueItem?.status == DownloadQueueStatus.DOWNLOADING) {
                ConsoleSegmentedBar(
                    progress = queueItem.progressFraction.coerceIn(0f, 1f),
                    accentColor = LauncherColors.FocusCyan,
                    segments = 12,
                    height = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
