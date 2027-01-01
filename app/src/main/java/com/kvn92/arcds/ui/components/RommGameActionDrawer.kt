package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion

/**
 * Floating rounded right-side 34% frosted curved blade for RomM cloud games (opened via X).
 * Rows match RommViewModel.activateActionMenuRow (0..3) deterministically.
 */
@Composable
fun RommGameActionDrawer(
    game: GameItem,
    queueItem: DownloadQueueItem?,
    isInstalledLocally: Boolean,
    isBatchMode: Boolean,
    selectedBatchCount: Int,
    focusedIndex: Int,
    onActivateRow: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val bladeShape = remember { FloatingRightCurvedBladeShape() }
    val tokens = remember(theme.themePack, accent) {
        FrostedBladeVisualTokens.forTheme(theme, accent)
    }

    val slideAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit, reduceMotion) {
        if (reduceMotion) slideAnim.snapTo(1f) else slideAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
    }

    val primaryMeta: Triple<ImageVector, String, String> = when {
        queueItem != null && (queueItem.status == DownloadQueueStatus.DOWNLOADING || queueItem.status == DownloadQueueStatus.QUEUED) ->
            Triple(Icons.Rounded.Pause, "Pause Download", "Pause active RomM transfer in queue")
        queueItem != null && queueItem.status == DownloadQueueStatus.PAUSED ->
            Triple(Icons.Rounded.PlayArrow, "Resume Download", "Continue queued ROM transfer")
        isInstalledLocally || queueItem?.status == DownloadQueueStatus.COMPLETED ->
            Triple(Icons.Rounded.PlayArrow, "Play Installed ROM", "Launch directly from your local Library")
        else ->
            Triple(Icons.Rounded.CloudDownload, "Download ROM", "Queue this title from your RomM server")
    }

    val batchMeta: Triple<ImageVector, String, String> = if (isBatchMode && selectedBatchCount > 0) {
        Triple(Icons.Rounded.Download, "Download $selectedBatchCount Selected", "Queue all selected RomM games")
    } else {
        Triple(
            Icons.Rounded.Checklist,
            if (isBatchMode) "Exit Batch Multi-Select" else "Batch Multi-Select",
            if (isBatchMode) "Return to single-game browsing" else "Select multiple ROMs to download together"
        )
    }

    val rows = listOf(
        primaryMeta,
        batchMeta,
        Triple(Icons.Rounded.CloudSync, "Sync RomM Catalog", "Refresh platforms, metadata, and availability"),
        Triple(Icons.Rounded.Download, "Open Downloads Queue", "Jump to active downloads and transfers")
    )

    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.End)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.scrimColor.copy(alpha = tokens.scrimAlpha * slideAnim.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("romm_game_action_drawer_scrim"),
        contentAlignment = Alignment.CenterEnd
    ) {
        val verticalInsetDp = (maxHeight * RIGHT_FLOATING_BLADE_VERTICAL_INSET_FRAC).coerceIn(14.dp, 40.dp)
        Box(
            modifier = Modifier
                .padding(vertical = verticalInsetDp)
                .fillMaxHeight()
                .fillMaxWidth(SIDE_BLADE_OPEN_WIDTH_FRACTION)
                .widthIn(min = SIDE_BLADE_MIN_WIDTH_DP)
                .graphicsLayer {
                    translationX = size.width * (1f - slideAnim.value)
                }
                .shadow(
                    elevation = 16.dp,
                    shape = bladeShape,
                    ambientColor = tokens.scrimColor.copy(alpha = tokens.ambientShadowAlpha),
                    spotColor = tokens.scrimColor.copy(alpha = tokens.ambientShadowAlpha)
                )
                .clip(bladeShape)
                .background(Brush.verticalGradient(listOf(tokens.fillTop, tokens.fillBottom)))
                .drawWithContent {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(tokens.outerGlow, Color.Transparent),
                            center = Offset(size.width * 0.72f, size.height * 0.50f),
                            radius = maxOf(size.width, size.height) * 0.72f
                        )
                    )
                    drawContent()
                    drawFloatingRightBladeRim(tokens = tokens, accentColor = accent)
                }
                .pointerInput(onDismiss) {
                    var dragAccum = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = { if (dragAccum > 64f) onDismiss() }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("romm_game_action_drawer")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(safeInsets)
                    .padding(start = 28.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ROMM OPTIONS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            ),
                            color = accent
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = game.displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = theme.textStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("romm_action_drawer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close RomM options",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                ConsoleHairlineDivider(color = tokens.dividerColor)

                rows.forEachIndexed { index, (icon, label, subtitle) ->
                    ConsoleOpenOptionRow(
                        title = label,
                        description = subtitle,
                        alwaysShowSecondary = true,
                        icon = icon,
                        accentColor = accent,
                        isFocused = index == focusedIndex,
                        onClick = { onActivateRow(index) },
                        modifier = Modifier.testTag("romm_action_row_$index")
                    )
                }

                Spacer(modifier = Modifier.weight(1f))
                ConsoleHairlineDivider(color = tokens.dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControllerGlyph(button = "A", actionLabel = "Select", tint = accent, scale = 0.78f)
                    ControllerGlyph(button = "B", actionLabel = "Close", tint = accent, scale = 0.78f)
                }
            }
        }
    }
}
