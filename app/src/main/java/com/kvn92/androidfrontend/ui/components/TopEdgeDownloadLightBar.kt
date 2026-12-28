package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion

data class ActiveTransferSignal(
    val itemKey: String,
    val progressFraction: Float,
    val isIndeterminate: Boolean = false
)

/**
 * Pure Kotlin resolver for the flush top-edge download light beam (zero Android imports).
 * Tracks one active item at a time in priority order:
 * 1) Active ROM downloads (DOWNLOADING first, then QUEUED)
 * 2) App update download
 * 3) Bulk artwork scrape queue
 */
object TopEdgeTransferResolver {

    fun resolveActive(
        downloadTasks: List<DownloadQueueItem>,
        updateState: UpdateFlowState,
        scrapeQueueState: BulkScrapeQueueState
    ): ActiveTransferSignal? {
        val activeRom = downloadTasks.firstOrNull { it.status == DownloadQueueStatus.DOWNLOADING }
            ?: downloadTasks.firstOrNull { it.status == DownloadQueueStatus.QUEUED }
        if (activeRom != null) {
            val isIndeterminate = activeRom.status == DownloadQueueStatus.QUEUED || activeRom.totalBytes <= 0L
            return ActiveTransferSignal(
                itemKey = "rom:${activeRom.id}",
                progressFraction = activeRom.progressFraction.coerceIn(0f, 1f),
                isIndeterminate = isIndeterminate
            )
        }

        if (updateState is UpdateFlowState.Downloading) {
            return ActiveTransferSignal(
                itemKey = "update:${updateState.versionName}",
                progressFraction = updateState.progressFraction.coerceIn(0f, 1f),
                isIndeterminate = false
            )
        }

        if (scrapeQueueState.isRunning) {
            return ActiveTransferSignal(
                itemKey = "scrape:${scrapeQueueState.mode.name}:${scrapeQueueState.total}",
                progressFraction = scrapeQueueState.progressFraction.coerceIn(0f, 1f),
                isIndeterminate = scrapeQueueState.total <= 0
            )
        }

        return null
    }

    /**
     * Returns true when a previously tracked active item has finished and should fire
     * the top-right corner emerald-white completion flare.
     */
    fun didItemComplete(
        previous: ActiveTransferSignal?,
        current: ActiveTransferSignal?,
        downloadTasks: List<DownloadQueueItem>,
        updateState: UpdateFlowState,
        scrapeQueueState: BulkScrapeQueueState
    ): Boolean {
        if (previous == null) return false
        if (current != null && current.itemKey == previous.itemKey) {
            return previous.progressFraction < 0.999f && current.progressFraction >= 0.999f
        }
        return when {
            previous.itemKey.startsWith("rom:") -> {
                val id = previous.itemKey.removePrefix("rom:")
                val task = downloadTasks.firstOrNull { it.id == id }
                task?.status == DownloadQueueStatus.COMPLETED || (task == null && previous.progressFraction >= 0.95f)
            }
            previous.itemKey.startsWith("update:") -> {
                updateState is UpdateFlowState.Verifying ||
                    updateState is UpdateFlowState.ReadyToInstall ||
                    updateState is UpdateFlowState.NeedsInstallPermission
            }
            previous.itemKey.startsWith("scrape:") -> {
                !scrapeQueueState.isRunning && !scrapeQueueState.wasCancelled && scrapeQueueState.total > 0
            }
            else -> false
        }
    }
}

private val BeamElectricCyan = Color(0xFF22D3EE)
private val BeamTipWhite = Color(0xFFECFEFF)
private val FlareEmeraldWhite = Color(0xFFECFDF5)
private val FlareEmeraldGlow = Color(0xFF34D399)

/**
 * Ultra-thin electric-cyan light beam anchored flush to the very top edge (y = 0) of the display.
 * Sweeps 0% -> 100% per active item with a white-hot leading tip spark, then flares emerald-white
 * at the top-right corner and slowly fades when complete.
 */
@Composable
fun TopEdgeDownloadLightBar(
    downloadTasks: List<DownloadQueueItem>,
    updateState: UpdateFlowState,
    scrapeQueueState: BulkScrapeQueueState,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val active = remember(downloadTasks, updateState, scrapeQueueState) {
        TopEdgeTransferResolver.resolveActive(downloadTasks, updateState, scrapeQueueState)
    }

    var previousSignal by remember { mutableStateOf<ActiveTransferSignal?>(null) }
    val flareExpand = remember { Animatable(0f) }
    val flareAlpha = remember { Animatable(0f) }
    var lastProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(active, downloadTasks, updateState, scrapeQueueState) {
        val prev = previousSignal
        val shouldFlare = TopEdgeTransferResolver.didItemComplete(
            previous = prev,
            current = active,
            downloadTasks = downloadTasks,
            updateState = updateState,
            scrapeQueueState = scrapeQueueState
        )
        previousSignal = active
        if (active != null) {
            lastProgress = active.progressFraction
        }
        if (shouldFlare) {
            if (reduceMotion) {
                flareExpand.snapTo(1f)
                flareAlpha.snapTo(0.8f)
                flareAlpha.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            } else {
                flareExpand.snapTo(0.1f)
                flareAlpha.snapTo(1f)
                flareExpand.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
                flareAlpha.animateTo(0f, tween(950, easing = FastOutSlowInEasing))
            }
        }
    }

    val isVisible = active != null || flareAlpha.value > 0.005f
    if (!isVisible) return

    val indeterminateShift by if (active?.isIndeterminate == true && !reduceMotion) {
        rememberInfiniteTransition(label = "topBeamSweep").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1150, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "topBeamSweepPos"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .testTag("top_edge_download_light_bar")
    ) {
        val w = size.width
        val beamHeightPx = 2.5.dp.toPx()
        val underGlowHeightPx = 6.5.dp.toPx()

        if (active != null) {
            if (active.isIndeterminate) {
                val segmentWidth = w * 0.28f
                val startX = (w + segmentWidth) * indeterminateShift - segmentWidth
                val clampedStart = startX.coerceIn(0f, w)
                val clampedEnd = (startX + segmentWidth).coerceIn(0f, w)
                if (clampedEnd > clampedStart) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, BeamElectricCyan, BeamTipWhite),
                            startX = clampedStart,
                            endX = clampedEnd
                        ),
                        topLeft = Offset(clampedStart, 0f),
                        size = Size(clampedEnd - clampedStart, beamHeightPx)
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(BeamElectricCyan.copy(alpha = 0.42f), Color.Transparent),
                            startY = 0f,
                            endY = underGlowHeightPx
                        ),
                        topLeft = Offset(clampedStart, beamHeightPx),
                        size = Size(clampedEnd - clampedStart, underGlowHeightPx)
                    )
                }
            } else {
                val fraction = active.progressFraction.coerceIn(0f, 1f)
                val tipX = (w * fraction).coerceAtLeast(2.dp.toPx())
                // Soft dark track hairline only while sweeping
                drawRect(
                    color = BeamElectricCyan.copy(alpha = 0.14f),
                    topLeft = Offset.Zero,
                    size = Size(w, 1.dp.toPx())
                )
                // Soft cyan under-glow below the beam
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(BeamElectricCyan.copy(alpha = 0.45f), Color.Transparent),
                        startY = 0f,
                        endY = underGlowHeightPx
                    ),
                    topLeft = Offset(0f, beamHeightPx),
                    size = Size(tipX, underGlowHeightPx)
                )
                // Signature electric-cyan beam flush against y = 0
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            BeamElectricCyan.copy(alpha = 0.72f),
                            BeamElectricCyan,
                            BeamTipWhite
                        ),
                        startX = 0f,
                        endX = tipX
                    ),
                    topLeft = Offset.Zero,
                    size = Size(tipX, beamHeightPx)
                )
                // White-hot leading tip spark
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BeamTipWhite,
                            BeamElectricCyan.copy(alpha = 0.78f),
                            Color.Transparent
                        ),
                        center = Offset(tipX, beamHeightPx * 0.5f),
                        radius = 10.dp.toPx()
                    ),
                    radius = 10.dp.toPx(),
                    center = Offset(tipX, beamHeightPx * 0.5f)
                )
                drawCircle(
                    color = BeamTipWhite,
                    radius = 2.2.dp.toPx(),
                    center = Offset(tipX, beamHeightPx * 0.5f)
                )
            }
        }

        // Emerald-white completion flare blooming out from the top-right corner
        val fa = flareAlpha.value
        if (fa > 0.005f) {
            val spread = (14.dp.toPx() + 42.dp.toPx() * flareExpand.value)
            drawRect(
                color = FlareEmeraldGlow.copy(alpha = 0.45f * fa),
                topLeft = Offset.Zero,
                size = Size(w, beamHeightPx * (1f + 0.4f * (1f - flareExpand.value)))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        FlareEmeraldWhite.copy(alpha = fa),
                        FlareEmeraldGlow.copy(alpha = 0.75f * fa),
                        BeamElectricCyan.copy(alpha = 0.35f * fa),
                        Color.Transparent
                    ),
                    center = Offset(w, 0f),
                    radius = spread
                ),
                radius = spread,
                center = Offset(w, 0f)
            )
        }
    }
}
