package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.kvn92.androidfrontend.data.model.ConsoleMediaFormat
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.RaHashVerificationStatus
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import kotlin.math.max

internal const val GAME_THUMB_TARGET_WIDTH = 280
internal const val GAME_THUMB_TARGET_HEIGHT = 360
internal const val GAME_LOW_RES_WIDTH = 104
internal const val GAME_LOW_RES_HEIGHT = 136

internal object GameBoxArtZoomMath {
    const val FOCUSED_UNZOOMED_SCALE = 0.93f

    fun computeFillScale(boxWidth: Float, boxHeight: Float, imageAspect: Float): Float {
        if (boxWidth > 1f && boxHeight > 1f && imageAspect > 0.05f) {
            val boxAspect = boxWidth / boxHeight
            val ratio = max(boxAspect / imageAspect, imageAspect / boxAspect)
            return (ratio * 1.03f).coerceIn(1.04f, 4.0f)
        }
        return 1.22f
    }

    fun interpolateScale(fillScale: Float, zoomFraction: Float): Float =
        FOCUSED_UNZOOMED_SCALE + (fillScale - FOCUSED_UNZOOMED_SCALE) * zoomFraction.coerceIn(0f, 1f)
}

/**
 * Streamlined Box-Art Poster Card for the 4x3 Games Grid.
 * Clean edge-to-edge cover art without case spines or excess corner clutter;
 * always surfaces live states (RUNNING badge, active downloads, batch checkbox, SD offline),
 * while revealing secondary metadata pips cleanly on focus.
 */
@Composable
fun GameBoxArtCard(
    game: GameItem,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    discCount: Int = 1,
    isBatchSelected: Boolean = false,
    showBatchCheckbox: Boolean = false,
    artHeight: Dp = 148.dp,
    footerHeight: Dp = 44.dp,
    tileHeight: Dp = artHeight + footerHeight,
    hasRetroAchievements: Boolean = false,
    raVerificationStatus: RaHashVerificationStatus? = null,
    consoleBadgeText: String? = null,
    downloadQueueItem: DownloadQueueItem? = null,
    isInstalledLocally: Boolean = false,
    isRunning: Boolean = false,
    highResArtUrl: String? = null,
    allowHighResUpgrade: Boolean = false,
    isHighResPreCached: Boolean = false,
    onLowResLoaded: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val pageStyle = LocalPlatformStyle.current
    val consoleStyle = ConsolePlatformPalette.forConsoleId(game.consoleId)
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val mediaFormat = ConsoleMediaFormat.forConsoleId(game.consoleId)
    val labelTitle = game.displayTitle
    val isCloud = game.romUri?.startsWith("romm://") == true

    val hoverInteractionSource = remember { MutableInteractionSource() }
    val isHovered by hoverInteractionSource.collectIsHoveredAsState()
    val isHighlighted = focused || isHovered

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var imageAspect by remember(game.id, game.boxArtUrl) { mutableFloatStateOf(0f) }
    val fillZoomFactor = remember(boxSize, imageAspect) {
        GameBoxArtZoomMath.computeFillScale(
            boxWidth = boxSize.width.toFloat(),
            boxHeight = boxSize.height.toFloat(),
            imageAspect = imageAspect
        )
    }
    val zoomFractionState = if (reduceMotion) {
        rememberUpdatedState(if (isHighlighted) 0f else 1f)
    } else {
        animateFloatAsState(
            targetValue = if (isHighlighted) 0f else 1f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            label = "boxArtZoomFill"
        )
    }
    val cardBackgroundBrush = remember(
        pageStyle.primaryAccent,
        pageStyle.secondaryAccent,
        theme.backgroundElevated
    ) {
        Brush.linearGradient(
            colors = listOf(
                pageStyle.primaryAccent.copy(alpha = 0.16f),
                theme.backgroundElevated,
                pageStyle.secondaryAccent.copy(alpha = 0.10f)
            )
        )
    }
    FocusFrame(
        focused = focused || isBatchSelected,
        onClick = onClick,
        modifier = modifier.hoverable(hoverInteractionSource),
        cornerRadius = 9.dp,
        accentColor = when {
            isBatchSelected -> LauncherColors.StatusGreen
            isRunning -> LauncherColors.StatusGreen
            else -> pageStyle.primaryAccent
        },
        surfaceColor = theme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(tileHeight)
                .background(cardBackgroundBrush)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(7.dp))
                    .onSizeChanged { boxSize = it }
                    .graphicsLayer { alpha = if (game.isStorageOffline) 0.48f else 1f }
            ) {
                val boxArtUrl = game.boxArtUrl
                if (!boxArtUrl.isNullOrBlank()) {
                    val useTwoStageProgressive = isCloud && !isHighResPreCached && !highResArtUrl.isNullOrBlank()
                    val zoomPaddingModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = GameBoxArtZoomMath.interpolateScale(fillZoomFactor, zoomFractionState.value)
                            scaleX = s
                            scaleY = s
                        }

                    if (!useTwoStageProgressive) {
                        val targetUrl = if (isHighResPreCached && !highResArtUrl.isNullOrBlank()) {
                            highResArtUrl
                        } else {
                            boxArtUrl
                        }
                        val artRequest = remember(targetUrl, context) {
                            ImageRequest.Builder(context)
                                .data(targetUrl)
                                .size(GAME_THUMB_TARGET_WIDTH, GAME_THUMB_TARGET_HEIGHT)
                                .precision(Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = artRequest,
                            contentDescription = labelTitle,
                            contentScale = ContentScale.Fit,
                            onSuccess = { state ->
                                val intrinsic = state.painter.intrinsicSize
                                if (intrinsic.width > 0f && intrinsic.height > 0f) {
                                    imageAspect = intrinsic.width / intrinsic.height
                                }
                            },
                            modifier = zoomPaddingModifier
                        )
                    } else {
                        var lowResLoaded by remember(game.id, boxArtUrl) { mutableStateOf(false) }
                        var highResLoaded by remember(game.id, highResArtUrl) { mutableStateOf(false) }
                        val highResAlphaState = if (reduceMotion) {
                            rememberUpdatedState(if (highResLoaded) 1f else 0f)
                        } else {
                            animateFloatAsState(
                                targetValue = if (highResLoaded) 1f else 0f,
                                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                label = "rommHighResBlend"
                            )
                        }
                        val showLowRes by remember {
                            derivedStateOf { highResAlphaState.value < 0.995f }
                        }
                        val lowResRequest = remember(boxArtUrl, context) {
                            ImageRequest.Builder(context)
                                .data(boxArtUrl)
                                .size(GAME_LOW_RES_WIDTH, GAME_LOW_RES_HEIGHT)
                                .precision(Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(false)
                                .build()
                        }
                        Box(modifier = zoomPaddingModifier) {
                            if (showLowRes) {
                                AsyncImage(
                                    model = lowResRequest,
                                    contentDescription = labelTitle,
                                    contentScale = ContentScale.Fit,
                                    onSuccess = { state ->
                                        if (!lowResLoaded) {
                                            lowResLoaded = true
                                            onLowResLoaded?.invoke()
                                        }
                                        if (imageAspect <= 0f) {
                                            val intrinsic = state.painter.intrinsicSize
                                            if (intrinsic.width > 0f && intrinsic.height > 0f) {
                                                imageAspect = intrinsic.width / intrinsic.height
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (allowHighResUpgrade && (lowResLoaded || highResLoaded)) {
                                val highResRequest = remember(highResArtUrl, context) {
                                    ImageRequest.Builder(context)
                                        .data(highResArtUrl)
                                        .size(GAME_THUMB_TARGET_WIDTH, GAME_THUMB_TARGET_HEIGHT)
                                        .precision(Precision.INEXACT)
                                        .allowRgb565(true)
                                        .crossfade(false)
                                        .build()
                                }
                                AsyncImage(
                                    model = highResRequest,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    onSuccess = { state ->
                                        highResLoaded = true
                                        val intrinsic = state.painter.intrinsicSize
                                        if (intrinsic.width > 0f && intrinsic.height > 0f) {
                                            imageAspect = intrinsic.width / intrinsic.height
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = highResAlphaState.value }
                                )
                            }
                        }
                    }
                    ArtworkDebugTagOverlay(
                        imageKey = if (isHighResPreCached && !highResArtUrl.isNullOrBlank()) highResArtUrl else boxArtUrl,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                } else {
                    PhysicalMediaFallbackFace(
                        title = labelTitle,
                        consoleId = game.consoleId,
                        monogram = consoleStyle.monogram,
                        mediaFormat = mediaFormat,
                        primaryAccent = consoleStyle.primaryAccent,
                        secondaryAccent = consoleStyle.secondaryAccent
                    )
                }
            }

            // Top-Left — Live essential states only (RUNNING, active download, SD offline; secondary icons on focus)
            when {
                isRunning -> {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(ConsolePlateShapes.Badge)
                            .background(Color(0xE0071710))
                            .border(1.dp, LauncherColors.StatusGreen.copy(alpha = 0.90f), ConsolePlateShapes.Badge)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("game_running_badge_${game.id}"),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(LauncherColors.StatusGreen)
                        )
                        Text(
                            text = "RUNNING",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = LauncherColors.StatusGreen,
                            maxLines = 1
                        )
                    }
                }
                downloadQueueItem?.status == DownloadQueueStatus.DOWNLOADING -> {
                    CornerTextBadge(
                        text = "${(downloadQueueItem.progressFraction * 100).toInt()}%",
                        tint = LauncherColors.FocusCyan,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
                downloadQueueItem?.status == DownloadQueueStatus.QUEUED -> {
                    CornerTextBadge(
                        text = "QUEUED",
                        tint = LauncherColors.FocusCyan,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
                downloadQueueItem?.status == DownloadQueueStatus.PAUSED -> {
                    CornerTextBadge(
                        text = "PAUSED",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
                downloadQueueItem?.status == DownloadQueueStatus.FAILED -> {
                    CornerTextBadge(
                        text = "RETRY",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
                game.isStorageOffline -> {
                    CornerIconPip(
                        icon = Icons.Rounded.Storage,
                        contentDescription = "SD Offline",
                        tint = LauncherColors.AccentAmber,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
                isHighlighted && (isInstalledLocally || downloadQueueItem?.status == DownloadQueueStatus.COMPLETED) -> {
                    CornerIconPip(
                        icon = Icons.Rounded.Check,
                        contentDescription = "On Device",
                        tint = LauncherColors.StatusGreen,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
                isHighlighted && isCloud -> {
                    CornerIconPip(
                        icon = Icons.Rounded.CloudDownload,
                        contentDescription = "Cloud ROM",
                        tint = LauncherColors.FocusCyan,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
            }

            // Top-Right — Batch checkbox (always when in batch mode) or Favorite star (on focus)
            if (showBatchCheckbox) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(ConsolePlateShapes.Badge)
                        .background(if (isBatchSelected) LauncherColors.StatusGreen else Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, if (isBatchSelected) LauncherColors.StatusGreen else theme.glassBorder, ConsolePlateShapes.Badge),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBatchSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = theme.background,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            } else if (isHighlighted && game.isFavorite) {
                CornerIconPip(
                    icon = Icons.Rounded.Star,
                    contentDescription = "Favorite",
                    tint = LauncherColors.AccentAmber,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                )
            }

            // Bottom-Left — Console monogram (only on multi-console views when focused) & multi-disc pip (on focus)
            if (isHighlighted && (discCount >= 2 || !consoleBadgeText.isNullOrBlank())) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!consoleBadgeText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Badge)
                                .background(Color.Black.copy(alpha = 0.80f))
                                .border(0.75.dp, consoleStyle.primaryAccent.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
                                .padding(horizontal = 4.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = consoleBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.3.sp
                                ),
                                color = consoleStyle.primaryAccent,
                                maxLines = 1
                            )
                        }
                    }
                    if (discCount >= 2) {
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Badge)
                                .background(Color.Black.copy(alpha = 0.74f))
                                .border(0.75.dp, consoleStyle.primaryAccent.copy(alpha = 0.65f), ConsolePlateShapes.Badge)
                                .padding(horizontal = 4.dp, vertical = 1.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = "Multi-disc",
                                tint = consoleStyle.primaryAccent,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = "$discCount",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                color = consoleStyle.primaryAccent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Bottom-Right — Compact RA Verification / Trophy pip (revealed cleanly on focus)
            if (isHighlighted) {
                when {
                    raVerificationStatus == RaHashVerificationStatus.VERIFIED -> {
                        CornerIconPip(
                            icon = Icons.Rounded.Verified,
                            contentDescription = "RA Verified ROM",
                            tint = LauncherColors.StatusGreen,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                        )
                    }
                    raVerificationStatus == RaHashVerificationStatus.MISMATCH -> {
                        CornerIconPip(
                            icon = Icons.Rounded.WarningAmber,
                            contentDescription = "ROM Hash Mismatch",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                        )
                    }
                    hasRetroAchievements || raVerificationStatus == RaHashVerificationStatus.SET_MATCHED_BY_TITLE -> {
                        CornerIconPip(
                            icon = Icons.Rounded.EmojiEvents,
                            contentDescription = "RetroAchievements",
                            tint = LauncherColors.AccentAmber,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                        )
                    }
                }
            }
            if (downloadQueueItem?.status == DownloadQueueStatus.DOWNLOADING) {
                ConsoleSegmentedBar(
                    progress = downloadQueueItem.progressFraction.coerceIn(0f, 1f),
                    accentColor = LauncherColors.FocusCyan,
                    segments = 12,
                    height = 3.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CornerTextBadge(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(ConsolePlateShapes.Badge)
            .background(Color.Black.copy(alpha = 0.78f))
            .border(0.75.dp, tint.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun CornerIconPip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(ConsolePlateShapes.Badge)
            .background(Color.Black.copy(alpha = 0.72f))
            .border(0.75.dp, tint.copy(alpha = 0.68f), ConsolePlateShapes.Badge),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(9.5.dp)
        )
    }
}

@Composable
private fun PhysicalMediaFallbackFace(
    title: String,
    consoleId: String,
    monogram: String,
    mediaFormat: ConsoleMediaFormat,
    primaryAccent: Color,
    secondaryAccent: Color
) {
    val theme = LocalConsoleTheme.current
    when (mediaFormat) {
        ConsoleMediaFormat.OPTICAL_DISC -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(theme.surfaceVariant, theme.backgroundElevated)
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.44f
                    val r = size.minDimension * 0.36f
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                primaryAccent.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.08f),
                                secondaryAccent.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.04f),
                                primaryAccent.copy(alpha = 0.24f)
                            ),
                            center = Offset(cx, cy)
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = primaryAccent.copy(alpha = 0.48f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.6f)
                    )
                    drawCircle(
                        color = theme.backgroundElevated,
                        radius = r * 0.28f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = secondaryAccent.copy(alpha = 0.52f),
                        radius = r * 0.28f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.4f)
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = monogram,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = primaryAccent,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(0.7.dp, primaryAccent.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, lineHeight = 14.sp),
                            color = LauncherColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        ConsoleMediaFormat.CARTRIDGE,
        ConsoleMediaFormat.GAME_CARD,
        ConsoleMediaFormat.ARCADE_OR_DISK -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(theme.surfaceVariant, theme.backgroundElevated)
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top molded grip ridges (cartridge) or marquee rail (arcade/disk/card)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(8.dp)
                ) {
                    for (row in 0..2) {
                        val y = size.height * (0.20f + row * 0.30f)
                        drawLine(
                            color = Color.White.copy(alpha = if (mediaFormat == ConsoleMediaFormat.CARTRIDGE) 0.16f else 0.10f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.4f,
                            cap = StrokeCap.Round
                        )
                    }
                }
                // Recessed printed label plate with colored console header stripe
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(
                            RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 6.dp,
                                bottomStart = 6.dp,
                                bottomEnd = if (mediaFormat == ConsoleMediaFormat.GAME_CARD) 14.dp else 6.dp
                            )
                        )
                        .background(Color.Black.copy(alpha = 0.44f))
                        .border(
                            0.9.dp,
                            primaryAccent.copy(alpha = 0.45f),
                            RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 6.dp,
                                bottomStart = 6.dp,
                                bottomEnd = if (mediaFormat == ConsoleMediaFormat.GAME_CARD) 14.dp else 6.dp
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(primaryAccent.copy(alpha = 0.85f), secondaryAccent.copy(alpha = 0.70f))
                                )
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = monogram,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                            color = Color.Black,
                            maxLines = 1
                        )
                        ConsoleHardwareEmblem(
                            consoleId = consoleId,
                            primaryAccent = Color.Black,
                            strokeAlpha = 0.72f,
                            modifier = Modifier.size(width = 18.dp, height = 12.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, lineHeight = 14.sp),
                            color = LauncherColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
