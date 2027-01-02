package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.BulkScrapeQueueState
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LaunchBoxCandidateGame
import com.kvn92.arcds.data.model.LaunchBoxMediaSlot
import com.kvn92.arcds.data.model.LaunchBoxRegionPriority
import com.kvn92.arcds.data.model.LaunchBoxResolvedMedia
import com.kvn92.arcds.data.model.LaunchBoxScraperConfig
import com.kvn92.arcds.data.model.ScraperProviderOrder
import com.kvn92.arcds.data.remote.impl.LaunchBoxCatalogIndexer
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import kotlinx.coroutines.flow.SharedFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class LaunchBoxOptionRowItem(
    val id: String,
    val title: String,
    val description: String,
    val valueText: String,
    val isToggle: Boolean = false,
    val isChecked: Boolean = false,
    val isAction: Boolean = false
)

/**
 * Full-screen controller-friendly LaunchBox GamesDB Scraper Options page exposing:
 * - Zero-key catalog sync status + live progress bar + Sync Now trigger
 * - Provider Priority & Region Priority steppers
 * - Individual toggles for every LaunchBox media type and fallback mode
 */
@Composable
fun LaunchBoxScraperOptionsModal(
    config: LaunchBoxScraperConfig,
    lastSyncEpochMs: Long,
    indexedGamesCount: Int,
    queueState: BulkScrapeQueueState,
    onUpdateConfig: (LaunchBoxScraperConfig) -> Unit,
    onSyncCatalogNow: () -> Unit,
    onDismiss: () -> Unit,
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val pageBg = if (theme.isOled) Color.Black else theme.background.copy(alpha = 0.98f)

    val rows = remember(config, queueState.isRunning) {
        buildList {
            add(
                LaunchBoxOptionRowItem(
                    id = "sync_now",
                    title = if (queueState.isRunning) "Syncing Database..." else "Sync LaunchBox Database Now",
                    description = "Downloads Metadata.zip (zero API key required) and indexes your active consoles locally.",
                    valueText = if (queueState.isRunning) "${(queueState.progressFraction * 100f).toInt()}%" else "Sync",
                    isAction = true
                )
            )
            add(
                LaunchBoxOptionRowItem(
                    id = "provider",
                    title = "Provider Priority",
                    description = config.providerOrder.summary,
                    valueText = config.providerOrder.label
                )
            )
            add(
                LaunchBoxOptionRowItem(
                    id = "region",
                    title = "Region Priority",
                    description = "Preferred region when multiple covers or logos exist on LaunchBox.",
                    valueText = config.regionPriority.label
                )
            )
            add(LaunchBoxOptionRowItem("auto_sync", "Auto-Sync Missing Consoles", "Automatically index uncached consoles before bulk scrapes.", if (config.autoSyncCatalog) "On" else "Off", true, config.autoSyncCatalog))
            add(LaunchBoxOptionRowItem("box_front", "Box - Front", "Flat 2D front cover art wrapped onto the 3D game box.", if (config.boxFront) "On" else "Off", true, config.boxFront))
            add(LaunchBoxOptionRowItem("box_recon", "Reconstructed Fallback", "Allow community-reconstructed covers when official scans are missing.", if (config.boxReconstructedFallback) "On" else "Off", true, config.boxReconstructedFallback))
            add(LaunchBoxOptionRowItem("box_fanart", "Fanart Box Fallback", "Allow fanart box covers as a final fallback for Front/Back.", if (config.boxFanartFallback) "On" else "Off", true, config.boxFanartFallback))
            add(LaunchBoxOptionRowItem("box_back", "Box - Back Cover", "Rear retail cover rendered on the rotatable 3D game box back face.", if (config.boxBack) "On" else "Off", true, config.boxBack))
            add(LaunchBoxOptionRowItem("box_spine", "Box - Spine", "Side spine strip wrapped cleanly onto the 3D game box left edge.", if (config.boxSpine) "On" else "Off", true, config.boxSpine))
            add(LaunchBoxOptionRowItem("box_full", "Box - Full Wrap Auto-Slice", "Automatically slice Back & Spine from full retail wraps when missing.", if (config.boxFullWrapAutoSlice) "On" else "Off", true, config.boxFullWrapAutoSlice))
            add(LaunchBoxOptionRowItem("box_3d", "Box - 3D Render", "Pre-rendered angled 3D box art used in Grid and List modes.", if (config.box3d) "On" else "Off", true, config.box3d))
            add(LaunchBoxOptionRowItem("clear_logo", "Clear Logo & Arcade Marquee", "Transparent title logos pinned above the 3D Carousel.", if (config.clearLogoAndMarquee) "On" else "Off", true, config.clearLogoAndMarquee))
            add(LaunchBoxOptionRowItem("cart_disc", "Cartridge & Disc Art (2D/3D)", "Physical cart, UMD, or disc scans from LaunchBox.", if (config.cartAndDisc) "On" else "Off", true, config.cartAndDisc))
            add(LaunchBoxOptionRowItem("fanart_bg", "Fanart Background", "Wide backdrop wallpaper for detail views.", if (config.fanartBackground) "On" else "Off", true, config.fanartBackground))
            add(LaunchBoxOptionRowItem("gameplay_ss", "Gameplay Screenshots", "In-game screenshots shown in Details and Back-of-Box fallback.", if (config.gameplayScreenshot) "On" else "Off", true, config.gameplayScreenshot))
            add(LaunchBoxOptionRowItem("title_ss", "Title Screen Screenshots", "Authentic title screen captures.", if (config.titleScreenshot) "On" else "Off", true, config.titleScreenshot))
            add(LaunchBoxOptionRowItem("video_preview", "Video Previews", "Gameplay video previews & trailers played muted after 2 seconds idle.", if (config.videoPreview) "On" else "Off", true, config.videoPreview))
            add(LaunchBoxOptionRowItem("direct_videos_only", "Direct Videos Only (Low-RAM)", "Skip YouTube WebView trailers and play only local ES-DE / MP4 clips (~220 MB less RAM).", if (config.directVideosOnlyLowRam) "On" else "Off", true, config.directVideosOnlyLowRam))
            add(LaunchBoxOptionRowItem("banner_flyer", "Banners & Arcade Flyers", "Supplemental cabinet flyers and horizontal banners.", if (config.bannerAndFlyer) "On" else "Off", true, config.bannerAndFlyer))
            add(LaunchBoxOptionRowItem("rich_meta", "Rich Text Metadata", "Overview, release year, developer, publisher, genres, players & rating.", if (config.richTextMetadata) "On" else "Off", true, config.richTextMetadata))
        }
    }

    var focusedIndex by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    KeepListItemVisible(state = listState, focusedIndex = focusedIndex)

    fun applyRow(id: String, delta: Int) {
        when (id) {
            "sync_now" -> if (!queueState.isRunning) {
                onHapticConfirm()
                onSyncCatalogNow()
            } else {
                onHapticBoundary()
            }
            "provider" -> {
                val all = ScraperProviderOrder.entries
                val next = all[(all.indexOf(config.providerOrder) + delta + all.size) % all.size]
                onHapticTick()
                onUpdateConfig(config.copy(providerOrder = next))
            }
            "region" -> {
                val all = LaunchBoxRegionPriority.entries
                val next = all[(all.indexOf(config.regionPriority) + delta + all.size) % all.size]
                onHapticTick()
                onUpdateConfig(config.copy(regionPriority = next))
            }
            "auto_sync" -> onUpdateConfig(config.copy(autoSyncCatalog = !config.autoSyncCatalog)).also { onHapticConfirm() }
            "box_front" -> onUpdateConfig(config.copy(boxFront = !config.boxFront)).also { onHapticConfirm() }
            "box_recon" -> onUpdateConfig(config.copy(boxReconstructedFallback = !config.boxReconstructedFallback)).also { onHapticConfirm() }
            "box_fanart" -> onUpdateConfig(config.copy(boxFanartFallback = !config.boxFanartFallback)).also { onHapticConfirm() }
            "box_back" -> onUpdateConfig(config.copy(boxBack = !config.boxBack)).also { onHapticConfirm() }
            "box_spine" -> onUpdateConfig(config.copy(boxSpine = !config.boxSpine)).also { onHapticConfirm() }
            "box_full" -> onUpdateConfig(config.copy(boxFullWrapAutoSlice = !config.boxFullWrapAutoSlice)).also { onHapticConfirm() }
            "box_3d" -> onUpdateConfig(config.copy(box3d = !config.box3d)).also { onHapticConfirm() }
            "clear_logo" -> onUpdateConfig(config.copy(clearLogoAndMarquee = !config.clearLogoAndMarquee)).also { onHapticConfirm() }
            "cart_disc" -> onUpdateConfig(config.copy(cartAndDisc = !config.cartAndDisc)).also { onHapticConfirm() }
            "fanart_bg" -> onUpdateConfig(config.copy(fanartBackground = !config.fanartBackground)).also { onHapticConfirm() }
            "gameplay_ss" -> onUpdateConfig(config.copy(gameplayScreenshot = !config.gameplayScreenshot)).also { onHapticConfirm() }
            "title_ss" -> onUpdateConfig(config.copy(titleScreenshot = !config.titleScreenshot)).also { onHapticConfirm() }
            "video_preview" -> onUpdateConfig(config.copy(videoPreview = !config.videoPreview)).also { onHapticConfirm() }
            "direct_videos_only" -> onUpdateConfig(config.copy(directVideosOnlyLowRam = !config.directVideosOnlyLowRam)).also { onHapticConfirm() }
            "banner_flyer" -> onUpdateConfig(config.copy(bannerAndFlyer = !config.bannerAndFlyer)).also { onHapticConfirm() }
            "rich_meta" -> onUpdateConfig(config.copy(richTextMetadata = !config.richTextMetadata)).also { onHapticConfirm() }
        }
    }

    LaunchedEffect(subPageCommands, config, queueState.isRunning) {
        subPageCommands?.collect { command ->
            when (command) {
                ControllerCommand.MOVE_UP, ControllerCommand.RIGHT_STICK_UP -> {
                    if (focusedIndex > 0) {
                        focusedIndex -= 1; onHapticTick()
                    } else onHapticBoundary()
                }
                ControllerCommand.MOVE_DOWN, ControllerCommand.RIGHT_STICK_DOWN -> {
                    if (focusedIndex < rows.lastIndex) {
                        focusedIndex += 1; onHapticTick()
                    } else onHapticBoundary()
                }
                ControllerCommand.MOVE_LEFT -> rows.getOrNull(focusedIndex)?.let { applyRow(it.id, -1) }
                ControllerCommand.MOVE_RIGHT -> rows.getOrNull(focusedIndex)?.let { applyRow(it.id, +1) }
                ControllerCommand.CONFIRM -> rows.getOrNull(focusedIndex)?.let { applyRow(it.id, +1) }
                else -> Unit
            }
        }
    }

    val lastSyncLabel = remember(lastSyncEpochMs) {
        if (lastSyncEpochMs <= 0L) "Not synced yet"
        else SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(lastSyncEpochMs))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("launchbox_options_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StylizedPageTitle(
            title = "LaunchBox & Scraper Options",
            accentColor = accent,
            trailing = {
                ConsoleActionPillButton(
                    label = "Back",
                    accentColor = accent,
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.backgroundElevated.copy(alpha = 0.85f))
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "LAUNCHBOX INDEX",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = accent
                        )
                    }
                    Text(
                        text = if (indexedGamesCount > 0) "$indexedGamesCount titles indexed" else "Catalog not downloaded yet",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = theme.textStrong
                    )
                    Text(
                        text = "Last sync: $lastSyncLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = theme.textMuted
                    )
                    ConsoleSegmentedBar(
                        progress = if (queueState.isRunning) queueState.progressFraction else if (indexedGamesCount > 0) 1f else 0f,
                        accentColor = accent,
                        segments = 16,
                        height = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (queueState.statusMessage.isNotBlank()) {
                        Text(
                            text = queueState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "${config.enabledMediaCount}/12 media categories active • Zero API key required for LaunchBox GamesDB. Full Wrap covers automatically slice Back & Spine artwork.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                    color = theme.textMuted
                )
            }

            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(theme.hairlineBorder)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(0.64f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                itemsIndexed(rows, key = { _, r -> r.id }) { idx, item ->
                    val isFocused = idx == focusedIndex
                    ConsoleOpenOptionRow(
                        title = item.title,
                        description = if (isFocused) item.description else null,
                        accentColor = accent,
                        isFocused = isFocused,
                        onClick = {
                            focusedIndex = idx
                            applyRow(item.id, +1)
                        },
                        trailing = {
                            when {
                                item.isToggle -> Text(
                                    text = item.valueText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (item.isChecked) accent else theme.textMuted
                                )
                                item.isAction -> Text(
                                    text = item.valueText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = accent
                                )
                                else -> Text(
                                    text = "◀ ${item.valueText} ▶",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (isFocused) accent else theme.textSecondary
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Per-game LaunchBox Media Picker modal letting users browse matched candidates, preview
 * every scraped media slot (Front, Back, Spine, Full Wrap, 3D Box, Clear Logo, Cart/Disc,
 * Background, Screenshots, Banners), and apply either a single slot or Apply All.
 */
@Composable
fun LaunchBoxGameMediaPickerModal(
    game: GameItem,
    candidates: List<LaunchBoxCandidateGame>,
    config: LaunchBoxScraperConfig,
    isLoading: Boolean,
    statusMessage: String,
    onApplySingleSlot: (LaunchBoxMediaSlot, String, Int) -> Unit,
    onApplyAll: (LaunchBoxResolvedMedia) -> Unit,
    onSyncCatalogIfMissing: () -> Unit,
    onDismiss: () -> Unit,
    subPageCommands: SharedFlow<ControllerCommand>? = null,
    onHapticTick: () -> Unit = {},
    onHapticConfirm: () -> Unit = {},
    onHapticBoundary: () -> Unit = {}
) {
    BackHandler(onBack = onDismiss)
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val context = LocalContext.current
    val pageBg = if (theme.isOled) Color.Black else theme.background.copy(alpha = 0.98f)

    var selectedCandidateIdx by remember(candidates) {
        val pre = candidates.indexOfFirst { it.databaseId == game.launchboxDbId }.coerceAtLeast(0)
        mutableIntStateOf(pre)
    }
    var focusedPane by remember { mutableIntStateOf(0) } // 0 = candidates, 1 = media slots
    var focusedSlotIdx by remember(selectedCandidateIdx) { mutableIntStateOf(0) }
    val candidatesListState = rememberLazyListState()
    val slotsListState = rememberLazyListState()

    val selected = candidates.getOrNull(selectedCandidateIdx)
    val resolved = remember(selected, game.title, config) {
        selected?.let {
            LaunchBoxCatalogIndexer.selectBestMediaForConfig(
                entry = it,
                romNameHint = game.romUri?.substringAfterLast('/') ?: game.title,
                config = config
            )
        }
    }

    val slots = remember(resolved) {
        if (resolved == null) emptyList()
        else listOfNotNull(
            resolved.boxFrontUrl?.let { LaunchBoxMediaSlot.BOX_FRONT to it },
            resolved.boxBackUrl?.let { LaunchBoxMediaSlot.BOX_BACK to it },
            resolved.boxSpineUrl?.let { LaunchBoxMediaSlot.BOX_SPINE to it },
            resolved.boxFullUrl?.let { LaunchBoxMediaSlot.BOX_FULL to it },
            resolved.box3dUrl?.let { LaunchBoxMediaSlot.BOX_3D to it },
            resolved.clearLogoUrl?.let { LaunchBoxMediaSlot.CLEAR_LOGO to it },
            resolved.cartDiscUrl?.let { LaunchBoxMediaSlot.CART_DISC to it },
            resolved.heroBackgroundUrl?.let { LaunchBoxMediaSlot.HERO_BG to it },
            resolved.screenshotUrl?.let { LaunchBoxMediaSlot.SCREENSHOT to it },
            resolved.titleScreenUrl?.let { LaunchBoxMediaSlot.TITLE_SCREEN to it },
            resolved.bannerUrl?.let { LaunchBoxMediaSlot.BANNER to it },
            resolved.videoPreviewUrl?.let { LaunchBoxMediaSlot.VIDEO_PREVIEW to it }
        )
    }

    KeepListItemVisible(state = candidatesListState, focusedIndex = selectedCandidateIdx)
    KeepListItemVisible(state = slotsListState, focusedIndex = focusedSlotIdx)

    LaunchedEffect(subPageCommands, candidates, slots, resolved, isLoading) {
        subPageCommands?.collect { command ->
            if (isLoading) return@collect
            if (candidates.isEmpty()) {
                if (command == ControllerCommand.CONFIRM) {
                    onHapticConfirm()
                    onSyncCatalogIfMissing()
                }
                return@collect
            }
            when (command) {
                ControllerCommand.MOVE_UP, ControllerCommand.RIGHT_STICK_UP -> {
                    if (focusedPane == 0) {
                        if (selectedCandidateIdx > 0) {
                            selectedCandidateIdx -= 1; onHapticTick()
                        } else onHapticBoundary()
                    } else {
                        if (focusedSlotIdx > 0) {
                            focusedSlotIdx -= 1; onHapticTick()
                        } else onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_DOWN, ControllerCommand.RIGHT_STICK_DOWN -> {
                    if (focusedPane == 0) {
                        if (selectedCandidateIdx < candidates.lastIndex) {
                            selectedCandidateIdx += 1; onHapticTick()
                        } else onHapticBoundary()
                    } else {
                        if (focusedSlotIdx < slots.lastIndex) {
                            focusedSlotIdx += 1; onHapticTick()
                        } else onHapticBoundary()
                    }
                }
                ControllerCommand.MOVE_RIGHT -> {
                    if (focusedPane == 0 && slots.isNotEmpty()) {
                        focusedPane = 1
                        focusedSlotIdx = focusedSlotIdx.coerceIn(0, slots.lastIndex)
                        onHapticTick()
                    } else onHapticBoundary()
                }
                ControllerCommand.MOVE_LEFT -> {
                    if (focusedPane == 1) {
                        focusedPane = 0
                        onHapticTick()
                    } else onHapticBoundary()
                }
                ControllerCommand.CONFIRM -> {
                    if (focusedPane == 0) {
                        if (slots.isNotEmpty()) {
                            focusedPane = 1
                            focusedSlotIdx = 0
                            onHapticConfirm()
                        } else onHapticBoundary()
                    } else {
                        val target = slots.getOrNull(focusedSlotIdx)
                        if (target != null && selected != null) {
                            onHapticConfirm()
                            onApplySingleSlot(target.first, target.second, selected.databaseId)
                        } else onHapticBoundary()
                    }
                }
                ControllerCommand.ACTION_Y -> {
                    if (resolved != null) {
                        onHapticConfirm()
                        onApplyAll(resolved)
                    } else onHapticBoundary()
                }
                else -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("launchbox_game_media_picker"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StylizedPageTitle(
            title = "LaunchBox Media • ${game.displayTitle}",
            accentColor = accent,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (resolved != null) {
                        ConsoleActionPillButton(
                            label = "Apply All (Y)",
                            accentColor = accent,
                            primary = true,
                            onClick = { onApplyAll(resolved) }
                        )
                    }
                    ConsoleActionPillButton(
                        label = "Back",
                        accentColor = accent,
                        onClick = onDismiss
                    )
                }
            }
        )

        if (isLoading) {
            Text(
                text = statusMessage.ifBlank { "Searching local LaunchBox catalog..." },
                style = MaterialTheme.typography.bodyMedium,
                color = theme.textSecondary
            )
            return@Column
        }

        if (candidates.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = theme.textMuted, modifier = Modifier.size(36.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusMessage.ifBlank { "No LaunchBox matches found for ${game.displayTitle}." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                ConsoleActionPillButton(
                    label = "Sync LaunchBox Database",
                    accentColor = accent,
                    primary = true,
                    onClick = onSyncCatalogIfMissing
                )
            }
            return@Column
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LazyColumn(
                state = candidatesListState,
                modifier = Modifier
                    .weight(0.35f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(candidates, key = { _, c -> c.databaseId }) { idx, candidate ->
                    val isSel = idx == selectedCandidateIdx
                    val isFocused = isSel && focusedPane == 0
                    val totalMediaCount = candidate.images.size + (if (!candidate.videoUrl.isNullOrBlank()) 1 else 0)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isFocused -> accent.copy(alpha = 0.24f)
                                    isSel -> accent.copy(alpha = 0.14f)
                                    else -> theme.backgroundElevated.copy(alpha = 0.55f)
                                }
                            )
                            .border(
                                width = if (isFocused) 2.dp else if (isSel) 1.4.dp else 1.dp,
                                color = if (isFocused) accent else if (isSel) accent.copy(alpha = 0.6f) else theme.glassBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                focusedPane = 0
                                selectedCandidateIdx = idx
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = candidate.name,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSel) theme.textStrong else theme.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(candidate.releaseYear?.toString(), "$totalMediaCount media").joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily, fontSize = 9.5.sp),
                                color = theme.textMuted
                            )
                        }
                        if (candidate.databaseId == game.launchboxDbId) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            LazyColumn(
                state = slotsListState,
                modifier = Modifier
                    .weight(0.65f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                itemsIndexed(slots, key = { _, pair -> pair.first.name }) { idx, (slot, url) ->
                    val isFocused = focusedPane == 1 && idx == focusedSlotIdx
                    val isVideo = slot == LaunchBoxMediaSlot.VIDEO_PREVIEW
                    val thumbData = if (isVideo) {
                        com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.youTubeThumbnailUrl(url)
                            ?: resolved?.screenshotUrl
                            ?: game.screenshotUrl
                    } else {
                        url
                    }
                    val subtitleText = if (isVideo) {
                        com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.extractYouTubeVideoId(url)
                            ?.let { "YouTube • $it" }
                            ?: url.substringAfterLast('/')
                    } else {
                        url.substringAfterLast('/')
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isFocused) accent.copy(alpha = 0.20f)
                                else theme.backgroundElevated.copy(alpha = 0.72f)
                            )
                            .border(
                                width = if (isFocused) 2.dp else 1.dp,
                                color = if (isFocused) accent else theme.glassBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                focusedPane = 1
                                focusedSlotIdx = idx
                                if (selected != null) onApplySingleSlot(slot, url, selected.databaseId)
                            }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 72.dp, height = 56.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!thumbData.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context).data(thumbData).crossfade(true).build(),
                                    contentDescription = slot.label,
                                    contentScale = if (isVideo) ContentScale.Crop else ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (isVideo) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.Black.copy(alpha = 0.68f))
                                        .border(1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(999.dp))
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "Video Preview",
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = slot.label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = theme.textStrong
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily, fontSize = 9.5.sp),
                                color = theme.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
