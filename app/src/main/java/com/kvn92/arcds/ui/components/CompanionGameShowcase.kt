package com.kvn92.arcds.ui.components

import android.annotation.SuppressLint
import android.content.MutableContextWrapper
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.kvn92.arcds.ArcDsApp
import com.kvn92.arcds.R
import com.kvn92.arcds.core.system.DeveloperTelemetryHub
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.StressTestSafetyGuard
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalBatterySaver
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalDirectVideosOnly
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Pure-Kotlin media fallback model for Screen 2's top-left game preview frame.
 */
sealed interface CompanionPrimaryMedia {
    data class Video(
        val uri: String,
        val posterUrl: String?
    ) : CompanionPrimaryMedia

    data class Screenshot(val url: String) : CompanionPrimaryMedia

    data class FanArt(val url: String) : CompanionPrimaryMedia

    data class ConsoleEmblem(val consoleId: String?) : CompanionPrimaryMedia
}

/**
 * Color-coded Metacritic tier following standard Metascore thresholds.
 */
enum class MetacriticTier {
    GREEN,
    AMBER,
    RED;

    companion object {
        fun fromScore(score: Int): MetacriticTier = when {
            score >= 75 -> GREEN
            score >= 50 -> AMBER
            else -> RED
        }
    }
}

/**
 * Rating badge displayed on Screen 2's top-right metadata block.
 */
sealed interface CompanionRatingBadge {
    data class Metacritic(
        val score: Int,
        val tier: MetacriticTier
    ) : CompanionRatingBadge

    data class General(
        val formattedScore: String,
        val outOfFive: Float
    ) : CompanionRatingBadge

    data object None : CompanionRatingBadge
}

/**
 * Pure-Kotlin layout constants, media fallback order, rating resolver, and marquee timing
 * for the Dual Screen Screen 2 game showcase. Free of Android/Compose imports for JVM unit testing.
 */
object CompanionShowcaseLogic {
    const val TOP_HALF_WEIGHT: Float = 0.56f
    const val BOTTOM_HALF_WEIGHT: Float = 0.44f
    const val TOP_LEFT_MEDIA_WEIGHT: Float = 0.56f
    const val TOP_RIGHT_META_WEIGHT: Float = 0.44f

    const val OUTER_HORIZONTAL_PADDING_DP: Float = 10f
    const val OUTER_TOP_PADDING_DP: Float = 10f
    const val OUTER_BOTTOM_PADDING_DP: Float = 8f
    const val SECTION_SPACING_DP: Float = 8f
    const val TOP_ROW_GAP_DP: Float = 12f

    const val VIDEO_SETTLE_DELAY_MS: Long = 2_000L
    /** Hold static screenshot while YouTube's initial title overlay auto-hides (~2.6s). */
    const val YOUTUBE_CHROME_HIDE_WARMUP_MS: Long = 2_600L
    /** Loop YouTube early before ENDED so pause/replay chrome and end-cards never flash. */
    const val YOUTUBE_EARLY_LOOP_MARGIN_SEC: Double = 0.65
    /** Require active playback time past 0.62s AND advancing across polls before revealing WebView. */
    const val YOUTUBE_MIN_ADVANCE_SEC: Double = 0.62
    const val MARQUEE_TOP_PAUSE_MS: Long = 2200L
    const val MARQUEE_BOTTOM_PAUSE_MS: Long = 2000L
    const val TOUCH_RESUME_PAUSE_MS: Long = 8_000L
    const val MARQUEE_SPEED_DP_PER_SEC: Float = 18f
    const val MARQUEE_RESET_DURATION_MS: Int = 650

    /**
     * Computes `TextureView` fit-inside `(scaleX, scaleY)` factors so 100% of the video frame
     * stays visible with zero crop/zoom over solid `#000000` letterbox/pillarbox bars.
     * Both scale components are strictly within `(0f, 1f]`.
     */
    fun computeFitInsideScale(
        viewWidth: Int,
        viewHeight: Int,
        videoWidth: Int,
        videoHeight: Int
    ): Pair<Float, Float> {
        if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) {
            return 1f to 1f
        }
        val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
        val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
        return if (videoRatio > viewRatio) {
            1f to (viewRatio / videoRatio).coerceIn(0.05f, 1f)
        } else {
            (videoRatio / viewRatio).coerceIn(0.05f, 1f) to 1f
        }
    }

    /**
     * Resolves Screen 2's top-left media source in strict priority order:
     * 1) Gameplay Video (`videoUriOverride ?: videoPreviewUrl`)
     * 2) Gameplay Screenshot (`screenshotUrl`)
     * 3) Fan Art / Hero Banner (`heroArtUrl`)
     * 4) Stylized Console Hardware Emblem (`consoleId`)
     */
    fun resolvePrimaryMedia(
        videoUri: String?,
        screenshotUrl: String?,
        heroArtUrl: String?,
        consoleId: String?
    ): CompanionPrimaryMedia {
        val cleanVideo = videoUri?.trim()?.takeIf { it.isNotEmpty() }
        val cleanScreenshot = screenshotUrl?.trim()?.takeIf { it.isNotEmpty() }
        val cleanFanArt = heroArtUrl?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            cleanVideo != null -> CompanionPrimaryMedia.Video(
                uri = cleanVideo,
                posterUrl = cleanScreenshot ?: cleanFanArt
            )
            cleanScreenshot != null -> CompanionPrimaryMedia.Screenshot(cleanScreenshot)
            cleanFanArt != null -> CompanionPrimaryMedia.FanArt(cleanFanArt)
            else -> CompanionPrimaryMedia.ConsoleEmblem(consoleId?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    /**
     * Resolves a color-coded Metacritic badge when a valid 1..100 Metascore is present,
     * otherwise falls back cleanly to a general 0.1..5.0 rating badge, or [CompanionRatingBadge.None].
     */
    fun resolveRatingBadge(
        metacriticScore: Int?,
        generalRating: Float?
    ): CompanionRatingBadge {
        if (metacriticScore != null && metacriticScore in 1..100) {
            return CompanionRatingBadge.Metacritic(
                score = metacriticScore,
                tier = MetacriticTier.fromScore(metacriticScore)
            )
        }
        val raw = generalRating ?: return CompanionRatingBadge.None
        if (!raw.isFinite() || raw <= 0f) return CompanionRatingBadge.None
        val outOfFive = when {
            raw <= 5f -> raw
            raw <= 10f -> raw / 2f
            else -> (raw / 20f).coerceAtMost(5f)
        }.coerceIn(0.1f, 5f)
        val rounded = (kotlin.math.round(outOfFive * 10f) / 10f)
        return CompanionRatingBadge.General(
            formattedScore = String.format(Locale.US, "%.1f", rounded),
            outOfFive = rounded
        )
    }

    /**
     * Computes smooth marquee scroll duration (in ms) for a given vertical overflow distance in dp.
     */
    fun computeMarqueeDurationMs(scrollDistanceDp: Float): Int {
        if (!scrollDistanceDp.isFinite() || scrollDistanceDp <= 0f) return 0
        return ((scrollDistanceDp / MARQUEE_SPEED_DP_PER_SEC) * 1000f)
            .roundToInt()
            .coerceIn(1400, 45_000)
    }
}

/**
 * Immutable showcase payload for Screen 2's redesigned game dossier.
 */
data class CompanionGameShowcaseData(
    val gameKey: String,
    val title: String,
    val clearLogoUrl: String?,
    val videoUri: String?,
    val screenshotUrl: String?,
    val heroArtUrl: String?,
    val boxArtUrl: String? = null,
    val consoleId: String?,
    val developer: String?,
    val publisher: String?,
    val releaseYear: Int?,
    val genre: String?,
    val metacriticScore: Int?,
    val generalRating: Float?,
    val playTimeMinutes: Int,
    val discCount: Int,
    val hasRa: Boolean,
    val description: String,
    val downloadItem: DownloadQueueItem?,
    val accent: Color
)

private val CompanionFrameShape14 = RoundedCornerShape(14.dp)
private val CompanionBoxCardShape8 = RoundedCornerShape(8.dp)

/**
 * Redesigned Screen 2 Game Showcase for Dual Screen mode:
 * - Top Half (~52%): Top-Left muted auto-play video preview (2s settle, tap to unmute,
 *   fallback Video -> Screenshot -> Fan Art -> Box Art -> Console Emblem, plus Box Art card overlay) +
 *   Top-Right Logo/Title, Developer, Release Year, Genre, and color-coded Metacritic / General rating badge.
 * - Bottom Half (~48%): Dedicated game description with slow automatic marquee scroll
 *   after a brief pause (manual touch scroll supported; pauses under Reduce Motion / Battery Saver).
 */
@Composable
fun CompanionGameShowcasePane(
    data: CompanionGameShowcaseData,
    modifier: Modifier = Modifier,
    descriptionScrollEvents: kotlinx.coroutines.flow.SharedFlow<Int>? = null
) {
    PinpointTelemetry.recordRecomposition("CompanionGameShowcase")
    val reduceMotion = LocalReduceMotion.current
    val batterySaver = LocalBatterySaver.current

    var settledData by remember { mutableStateOf(data) }
    var lastKeyChangeAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(data.gameKey) {
        if (data.gameKey == settledData.gameKey) {
            settledData = data
            return@LaunchedEffect
        }
        val now = SystemClock.uptimeMillis()
        val prev = lastKeyChangeAtMs
        lastKeyChangeAtMs = now
        if (prev == 0L || now - prev >= 160L) {
            settledData = data
        } else {
            delay(110L)
            settledData = data
        }
    }
    LaunchedEffect(data) {
        if (data.gameKey == settledData.gameKey) {
            settledData = data
        }
    }

    val dividerBrush = remember(settledData.accent) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.18f to Color.White.copy(alpha = 0.14f),
            0.50f to settledData.accent.copy(alpha = 0.50f),
            0.82f to Color.White.copy(alpha = 0.14f),
            1.00f to Color.Transparent
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = CompanionShowcaseLogic.OUTER_HORIZONTAL_PADDING_DP.dp,
                end = CompanionShowcaseLogic.OUTER_HORIZONTAL_PADDING_DP.dp,
                top = CompanionShowcaseLogic.OUTER_TOP_PADDING_DP.dp,
                bottom = CompanionShowcaseLogic.OUTER_BOTTOM_PADDING_DP.dp
            )
            .testTag("companion_game_art_metadata_pane"),
        verticalArrangement = Arrangement.spacedBy(CompanionShowcaseLogic.SECTION_SPACING_DP.dp)
    ) {
        // TOP HALF (~56%): Top-Left Video/Screenshot/FanArt Preview + Top-Right Structured Metadata
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(CompanionShowcaseLogic.TOP_HALF_WEIGHT),
            horizontalArrangement = Arrangement.spacedBy(CompanionShowcaseLogic.TOP_ROW_GAP_DP.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompanionMediaPreviewFrame(
                gameKey = settledData.gameKey,
                title = settledData.title,
                videoUri = settledData.videoUri,
                screenshotUrl = settledData.screenshotUrl,
                heroArtUrl = settledData.heroArtUrl,
                boxArtUrl = settledData.boxArtUrl,
                consoleId = settledData.consoleId,
                accent = settledData.accent,
                disableAutoPlay = reduceMotion || batterySaver,
                modifier = Modifier
                    .weight(CompanionShowcaseLogic.TOP_LEFT_MEDIA_WEIGHT)
                    .fillMaxHeight()
            )

            CompanionMetadataDossierColumn(
                data = settledData,
                modifier = Modifier
                    .weight(CompanionShowcaseLogic.TOP_RIGHT_META_WEIGHT)
                    .fillMaxHeight()
            )
        }

        // Subtle console-accent divider between top media/metadata row and bottom description half.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerBrush)
        )

        // BOTTOM HALF (~48%): Dedicated Game Description with slow auto-marquee scroll.
        CompanionMarqueeDescriptionPane(
            gameKey = settledData.gameKey,
            rawDescription = settledData.description,
            accent = settledData.accent,
            disableAutoScroll = reduceMotion || batterySaver,
            descriptionScrollEvents = descriptionScrollEvents,
            modifier = Modifier
                .fillMaxWidth()
                .weight(CompanionShowcaseLogic.BOTTOM_HALF_WEIGHT)
        )
    }
}

@Composable
private fun CompanionMediaPreviewFrame(
    gameKey: String,
    title: String,
    videoUri: String?,
    screenshotUrl: String?,
    heroArtUrl: String?,
    boxArtUrl: String? = null,
    consoleId: String?,
    accent: Color,
    disableAutoPlay: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val theme = LocalConsoleTheme.current
    val perfConfig = com.kvn92.arcds.ui.theme.LocalPerformanceConfig.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val frameShape = CompanionFrameShape14

    val effectiveDisableAutoPlay = disableAutoPlay || !perfConfig.videoAutoPlayAllowed
    val effectiveSettleDelayMs = maxOf(perfConfig.videoSettleDelayMs, CompanionShowcaseLogic.VIDEO_SETTLE_DELAY_MS)

    val primaryMedia = remember(videoUri, screenshotUrl, heroArtUrl, consoleId) {
        CompanionShowcaseLogic.resolvePrimaryMedia(
            videoUri = videoUri,
            screenshotUrl = screenshotUrl,
            heroArtUrl = heroArtUrl,
            consoleId = consoleId
        )
    }

    var screenshotFailed by remember(gameKey, screenshotUrl) { mutableStateOf(false) }
    var fanArtFailed by remember(gameKey, heroArtUrl) { mutableStateOf(false) }
    var boxArtFailed by remember(gameKey, boxArtUrl) { mutableStateOf(false) }
    var videoFailed by remember(gameKey, videoUri) { mutableStateOf(false) }
    var videoSettled by remember(gameKey, videoUri, effectiveDisableAutoPlay) { mutableStateOf(false) }
    var isVideoRendering by remember(gameKey, videoUri) { mutableStateOf(false) }
    var isMuted by remember(gameKey, videoUri) { mutableStateOf(true) }
    var isLifecycleResumed by remember { mutableStateOf(true) }

    val validBoxArtUrl = boxArtUrl?.trim()?.takeIf { it.isNotEmpty() && !boxArtFailed }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeVideoUri = (primaryMedia as? CompanionPrimaryMedia.Video)
        ?.uri
        ?.takeIf { !videoFailed && !effectiveDisableAutoPlay }

    // Adaptive settle timer so rapid scrolling stays 60 FPS and never thrashes MediaPlayer.
    LaunchedEffect(activeVideoUri, isLifecycleResumed, effectiveSettleDelayMs) {
        videoSettled = false
        isVideoRendering = false
        if (activeVideoUri != null && isLifecycleResumed) {
            delay(effectiveSettleDelayMs)
            videoSettled = true
        }
    }

    val effectiveStaticArtUrl = remember(screenshotUrl, screenshotFailed, heroArtUrl, fanArtFailed) {
        val ss = screenshotUrl?.trim()?.takeIf { it.isNotEmpty() && !screenshotFailed }
        val fan = heroArtUrl?.trim()?.takeIf { it.isNotEmpty() && !fanArtFailed }
        ss ?: fan
    }

    val glassRim = remember(accent) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.32f),
                Color.White.copy(alpha = 0.12f),
                accent.copy(alpha = 0.44f)
            )
        )
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (videoSettled && isVideoRendering && !videoFailed) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "companionVideoFadeIn"
    )

    val containerModifier = modifier
        .shadow(
            elevation = 16.dp,
            shape = frameShape,
            ambientColor = accent.copy(alpha = 0.32f),
            spotColor = accent.copy(alpha = 0.50f),
            clip = false
        )
        .clip(frameShape)
        .background(
            Brush.verticalGradient(
                listOf(
                    accent.copy(alpha = 0.18f),
                    theme.glassSurfaceStrong.copy(alpha = 0.94f),
                    Color(0xFF07090F)
                )
            )
        )
        .border(1.dp, glassRim, frameShape)
        .then(
            if (activeVideoUri != null) {
                Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(
                        onClickLabel = stringResource(
                            if (isMuted) R.string.companion_preview_unmute else R.string.companion_preview_mute
                        ),
                        onClick = { isMuted = !isMuted }
                    )
            } else {
                Modifier
            }
        )
        .testTag("companion_media_preview_frame")

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        // Hardware-clipped TextureView / reused YouTube player once settled (2s idle), fit 100% over solid #000000 bars.
        // Layered BEHIND the opaque static poster shield so YouTube's red play button can never flash before advancing frames.
        if (activeVideoUri != null && videoSettled && isLifecycleResumed) {
            val telemetryHub = remember(context) {
                (context.applicationContext as? ArcDsApp)?.container?.developerTelemetryHub
            }
            val fallbackName = when {
                !screenshotUrl.isNullOrBlank() && !screenshotFailed -> "SCREENSHOT"
                !heroArtUrl.isNullOrBlank() && !fanArtFailed -> "FAN_ART"
                !validBoxArtUrl.isNullOrBlank() -> "BOX_ART"
                else -> "CONSOLE_EMBLEM"
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .background(Color.Black.copy(alpha = videoAlpha))
            ) {
                CompanionTextureVideoPlayer(
                    gameTitle = title,
                    videoUri = activeVideoUri,
                    isMuted = isMuted,
                    telemetryHub = telemetryHub,
                    fallbackTargetName = fallbackName,
                    isVisible = videoSettled && isVideoRendering && !videoFailed,
                    onRenderingStarted = { isVideoRendering = true },
                    onError = {
                        isVideoRendering = false
                        videoFailed = true
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(videoAlpha)
                        .testTag("companion_video_surface")
                )
            }
        }

        // Opaque poster shield sitting ABOVE the video WebView until advancing frames confirm playback.
        val shieldAlpha = if (activeVideoUri != null && videoSettled && isVideoRendering && !videoFailed) {
            (1f - videoAlpha).coerceIn(0f, 1f)
        } else {
            1f
        }
        if (shieldAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
                    .graphicsLayer { alpha = shieldAlpha }
                    .background(Color(0xFF07090F))
            ) {
                when {
                    effectiveStaticArtUrl != null -> {
                        val posterReq = remember(effectiveStaticArtUrl, context) {
                            ImageRequest.Builder(context)
                                .data(effectiveStaticArtUrl)
                                .size(720, 440)
                                .scale(Scale.FIT)
                                .precision(Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = posterReq,
                            contentDescription = "$title preview",
                            contentScale = ContentScale.Crop,
                            onError = {
                                if (effectiveStaticArtUrl == screenshotUrl?.trim()) {
                                    screenshotFailed = true
                                } else {
                                    fanArtFailed = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("companion_media_poster_image")
                        )
                    }
                    validBoxArtUrl != null -> {
                        val boxReq = remember(validBoxArtUrl, context) {
                            ImageRequest.Builder(context)
                                .data(validBoxArtUrl)
                                .size(512, 512)
                                .scale(Scale.FIT)
                                .precision(Precision.INEXACT)
                                .allowRgb565(true)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = boxReq,
                            contentDescription = "$title box art",
                            contentScale = ContentScale.Fit,
                            onError = { boxArtFailed = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                                .testTag("companion_media_box_art_primary")
                        )
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .testTag("companion_media_emblem_fallback"),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!consoleId.isNullOrBlank()) {
                                ConsoleHardwareEmblem(
                                    consoleId = consoleId,
                                    primaryAccent = accent,
                                    strokeAlpha = 0.88f,
                                    modifier = Modifier.size(64.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Crisp uncropped Box Art card overlaid bottom-left whenever video or screenshot/fan-art is active.
        val hasPrimaryMediaLayer = effectiveStaticArtUrl != null ||
            (activeVideoUri != null && videoSettled && isVideoRendering)
        if (hasPrimaryMediaLayer && validBoxArtUrl != null) {
            val boxCardShape = CompanionBoxCardShape8
            val overlayBoxReq = remember(validBoxArtUrl, context) {
                ImageRequest.Builder(context)
                    .data(validBoxArtUrl)
                    .size(512, 512)
                    .scale(Scale.FIT)
                    .precision(Precision.INEXACT)
                    .allowRgb565(true)
                    .crossfade(false)
                    .build()
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .zIndex(4f)
                    .padding(8.dp)
                    .fillMaxHeight(0.62f)
                    .aspectRatio(0.72f)
                    .shadow(
                        elevation = 10.dp,
                        shape = boxCardShape,
                        ambientColor = Color.Black.copy(alpha = 0.72f),
                        spotColor = Color.Black.copy(alpha = 0.80f),
                        clip = false
                    )
                    .clip(boxCardShape)
                    .background(Color(0xFF0A0D14))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), boxCardShape)
                    .testTag("companion_media_box_art_overlay")
            ) {
                AsyncImage(
                    model = overlayBoxReq,
                    contentDescription = "$title box art",
                    contentScale = ContentScale.Fit,
                    onError = { boxArtFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Corner audio status badge whenever a video preview is active (tap frame to toggle sound).
        if (activeVideoUri != null && videoSettled && isVideoRendering) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .zIndex(4f)
                    .padding(8.dp)
                    .clip(ConsolePlateShapes.Badge)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .border(
                        width = 1.dp,
                        color = if (isMuted) Color.White.copy(alpha = 0.24f) else accent.copy(alpha = 0.78f),
                        shape = ConsolePlateShapes.Badge
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("companion_video_mute_badge")
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = stringResource(
                        if (isMuted) R.string.companion_preview_muted else R.string.companion_preview_sound_on
                    ),
                    tint = if (isMuted) LauncherColors.TextSecondary else accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(
                        if (isMuted) R.string.companion_preview_tap_sound else R.string.companion_preview_sound_on
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LauncherColors.TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Reusable 2-second idle muted looping video overlay shared between Dual-Screen Screen 2
 * and Single-Screen preview panes. Displays nothing until the game settles idle for at least
 * [CompanionShowcaseLogic.VIDEO_SETTLE_DELAY_MS] (2s), then crossfades in muted with tap-to-unmute.
 */
@Composable
fun IdleGameVideoPreviewLayer(
    gameKey: String,
    title: String,
    videoUri: String,
    accent: Color,
    disableAutoPlay: Boolean,
    modifier: Modifier = Modifier,
    fallbackTargetName: String = "BOX_ART"
) {
    val context = LocalContext.current
    val perfConfig = com.kvn92.arcds.ui.theme.LocalPerformanceConfig.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val effectiveDisableAutoPlay = disableAutoPlay || !perfConfig.videoAutoPlayAllowed
    val effectiveSettleDelayMs = maxOf(perfConfig.videoSettleDelayMs, CompanionShowcaseLogic.VIDEO_SETTLE_DELAY_MS)

    var videoFailed by remember(gameKey, videoUri) { mutableStateOf(false) }
    var videoSettled by remember(gameKey, videoUri, effectiveDisableAutoPlay) { mutableStateOf(false) }
    var isVideoRendering by remember(gameKey, videoUri) { mutableStateOf(false) }
    var isMuted by remember(gameKey, videoUri) { mutableStateOf(true) }
    var isLifecycleResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(videoUri, effectiveDisableAutoPlay, isLifecycleResumed, effectiveSettleDelayMs) {
        videoSettled = false
        isVideoRendering = false
        if (!effectiveDisableAutoPlay && !videoFailed && isLifecycleResumed && videoUri.isNotBlank()) {
            delay(effectiveSettleDelayMs)
            videoSettled = true
        }
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (videoSettled && isVideoRendering && !videoFailed) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "idleGameVideoFadeIn"
    )

    if (videoFailed || effectiveDisableAutoPlay || !videoSettled || !isLifecycleResumed) return

    val telemetryHub = remember(context) {
        (context.applicationContext as? ArcDsApp)?.container?.developerTelemetryHub
    }

    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = videoAlpha))
            .clickable(
                onClickLabel = stringResource(
                    if (isMuted) R.string.companion_preview_unmute else R.string.companion_preview_mute
                ),
                onClick = { isMuted = !isMuted }
            )
    ) {
        CompanionTextureVideoPlayer(
            gameTitle = title,
            videoUri = videoUri,
            isMuted = isMuted,
            telemetryHub = telemetryHub,
            fallbackTargetName = fallbackTargetName,
            isVisible = videoSettled && isVideoRendering && !videoFailed,
            onRenderingStarted = { isVideoRendering = true },
            onError = {
                isVideoRendering = false
                videoFailed = true
            },
            modifier = Modifier
                .fillMaxSize()
                .alpha(videoAlpha)
                .testTag("idle_game_video_surface")
        )
        if (isVideoRendering) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(ConsolePlateShapes.Badge)
                    .background(Color.Black.copy(alpha = 0.66f))
                    .border(
                        width = 1.dp,
                        color = if (isMuted) Color.White.copy(alpha = 0.24f) else accent.copy(alpha = 0.8f),
                        shape = ConsolePlateShapes.Badge
                    )
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isMuted) "Muted" else "Sound On",
                    tint = if (isMuted) LauncherColors.TextSecondary else accent,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun CompanionTextureVideoPlayer(
    gameTitle: String,
    videoUri: String,
    isMuted: Boolean,
    telemetryHub: DeveloperTelemetryHub?,
    fallbackTargetName: String,
    isVisible: Boolean,
    onRenderingStarted: () -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val directVideosOnly = LocalDirectVideosOnly.current
    val youTubeVideoId = remember(videoUri) {
        com.kvn92.arcds.data.model.LaunchBoxVideoUrlParser.extractYouTubeVideoId(videoUri)
    }
    if (youTubeVideoId != null) {
        if (directVideosOnly || StressTestSafetyGuard.isActive) {
            LaunchedEffect(youTubeVideoId, directVideosOnly) {
                onError()
            }
            return
        }
        CompanionYouTubeEmbedPlayer(
            youTubeVideoId = youTubeVideoId,
            gameTitle = gameTitle,
            isMuted = isMuted,
            isVisible = isVisible,
            telemetryHub = telemetryHub,
            fallbackTargetName = fallbackTargetName,
            onRenderingStarted = onRenderingStarted,
            onError = onError,
            modifier = modifier
        )
        return
    }

    val holder = remember(videoUri) { VideoPlayerHolder(telemetryHub) }

    LaunchedEffect(isMuted, holder) {
        holder.setMuted(isMuted)
    }

    DisposableEffect(videoUri, holder) {
        onDispose {
            holder.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        holder.attachAndStart(
                            context = ctx,
                            gameTitle = gameTitle,
                            textureView = this@apply,
                            surfaceTexture = surfaceTexture,
                            videoUri = videoUri,
                            muted = isMuted,
                            viewWidth = width,
                            viewHeight = height,
                            fallbackTargetName = fallbackTargetName,
                            onRenderingStarted = onRenderingStarted,
                            onError = onError
                        )
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        holder.updateTransform(this@apply, width, height)
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        holder.release()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
            }
        },
        update = {
            holder.setMuted(isMuted)
        },
        modifier = modifier
    )
}

/**
 * Single process-wide reused YouTube `WebView` host so switching between games swaps videos via
 * `player.loadVideoById` with zero repeated Chromium startup hitches or memory churn.
 *
 * Chrome-free configuration:
 * - Desktop Chrome User-Agent + `controls: 0` suppresses mobile touch pause/scrubber bars.
 * - `100%`-fit `#player` over solid `#000000` (zero `124%` zoom/crop).
 * - Holds the static screenshot visible during a `2.6s` muted warmup after `PLAYING` until
 *   YouTube's initial title header auto-hides, then crossfades in.
 * - Early seamless loop (`0.65s` before video duration) prevents `ENDED` end-cards and pause bars.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility", "StaticFieldLeak")
private object ArcDsYouTubeWebViewHost {
    interface Callback {
        fun onVideoPlaying(videoId: String)
        fun onVideoError(videoId: String, code: Int)
    }

    private const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val tokenCounter = AtomicLong(1L)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var sharedWebView: WebView? = null
    private var contextWrapper: MutableContextWrapper? = null
    private var shellReady: Boolean = false
    private var activeToken: Long = 0L
    private var activeVideoId: String = ""
    private var activeMuted: Boolean = true
    private var activeCallback: Callback? = null

    private val SHELL_HTML: String = """
        <!doctype html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no"/>
          <style>
            html, body {
              margin:0; padding:0; width:100%; height:100%; overflow:hidden;
              background:#000000;
            }
            #stage {
              position:fixed; inset:0; width:100%; height:100%;
              display:flex; align-items:center; justify-content:center;
              background:#000000; pointer-events:none;
            }
            #player, #stage iframe {
              width:100%; height:100%; border:0; pointer-events:none; background:#000000;
            }
          </style>
        </head>
        <body>
          <div id="stage"><div id="player"></div></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var apiReady = false;
            var player = null;
            var playerReady = false;
            var activeVideoId = '';
            var wantMuted = true;
            var notifiedPlaying = false;
            var warmupTimer = null;
            var readyPoller = null;
            var loopTimer = null;
            var lastPlayingTime = -1;
            var WARMUP_MS = ${CompanionShowcaseLogic.YOUTUBE_CHROME_HIDE_WARMUP_MS};
            var EARLY_LOOP_SEC = ${CompanionShowcaseLogic.YOUTUBE_EARLY_LOOP_MARGIN_SEC};
            var MIN_ADVANCE_SEC = ${CompanionShowcaseLogic.YOUTUBE_MIN_ADVANCE_SEC};

            function clearTimers() {
              if (warmupTimer) { clearTimeout(warmupTimer); warmupTimer = null; }
              if (readyPoller) { clearInterval(readyPoller); readyPoller = null; }
              if (loopTimer) { clearInterval(loopTimer); loopTimer = null; }
              lastPlayingTime = -1;
            }

            function startReadyPoller(capturedId) {
              if (readyPoller) clearInterval(readyPoller);
              var nudgeCount = 0;
              readyPoller = setInterval(function() {
                try {
                  if (activeVideoId !== capturedId || !player || !playerReady || notifiedPlaying) {
                    if (readyPoller) { clearInterval(readyPoller); readyPoller = null; }
                    return;
                  }
                  var st = player.getPlayerState ? player.getPlayerState() : -1;
                  if (st === 5 || st === -1) {
                    nudgeCount++;
                    if (nudgeCount <= 6) {
                      if (wantMuted) player.mute();
                      player.playVideo();
                    }
                    lastPlayingTime = -1;
                    return;
                  }
                  if (st === 1) {
                    var cur = player.getCurrentTime ? player.getCurrentTime() : 0;
                    if (lastPlayingTime >= 0 && cur >= MIN_ADVANCE_SEC && cur > lastPlayingTime + 0.08) {
                      clearInterval(readyPoller);
                      readyPoller = null;
                      if (!warmupTimer) {
                        warmupTimer = setTimeout(function() {
                          warmupTimer = null;
                          try {
                            if (activeVideoId === capturedId && player && player.getPlayerState && player.getPlayerState() === 1) {
                              var tNow = player.getCurrentTime ? player.getCurrentTime() : 0;
                              if (tNow >= MIN_ADVANCE_SEC) {
                                notifiedPlaying = true;
                                if (window.ArcDsYt) window.ArcDsYt.onVideoPlaying(capturedId);
                              }
                            }
                          } catch (_) {}
                        }, WARMUP_MS);
                      }
                    } else if (lastPlayingTime < 0 || cur > lastPlayingTime) {
                      lastPlayingTime = cur;
                    }
                  }
                } catch (_) {}
              }, 200);
            }

            function startLoopWatcher() {
              if (loopTimer) clearInterval(loopTimer);
              loopTimer = setInterval(function() {
                try {
                  if (!player || !playerReady || !activeVideoId) return;
                  var dur = player.getDuration ? player.getDuration() : 0;
                  var cur = player.getCurrentTime ? player.getCurrentTime() : 0;
                  if (dur > 2.0 && cur >= dur - EARLY_LOOP_SEC) {
                    player.seekTo(0.15, true);
                    player.playVideo();
                  }
                } catch (_) {}
              }, 250);
            }

            function createOrLoadPlayer(videoId) {
              if (!videoId) return;
              if (!apiReady) return;
              startReadyPoller(videoId);
              if (!player) {
                try {
                  player = new YT.Player('player', {
                    videoId: videoId,
                    host: 'https://www.youtube-nocookie.com',
                    playerVars: {
                      controls: 0,
                      autoplay: 1,
                      mute: 1,
                      playsinline: 1,
                      modestbranding: 1,
                      rel: 0,
                      iv_load_policy: 3,
                      disablekb: 1,
                      fs: 0,
                      showinfo: 0,
                      enablejsapi: 1,
                      origin: 'https://www.youtube-nocookie.com'
                    },
                    events: {
                      onReady: function(e) {
                        playerReady = true;
                        try {
                          if (wantMuted) e.target.mute(); else e.target.unMute();
                          if (activeVideoId) {
                            e.target.playVideo();
                            startReadyPoller(activeVideoId);
                          }
                        } catch (_) {}
                      },
                      onStateChange: function(e) {
                        if (e.data === 1) {
                          startLoopWatcher();
                          if (!notifiedPlaying && activeVideoId) {
                            startReadyPoller(activeVideoId);
                          }
                        } else if (e.data === 5 || e.data === -1) {
                          try {
                            if (activeVideoId) {
                              if (wantMuted) e.target.mute();
                              e.target.playVideo();
                            }
                          } catch (_) {}
                        } else if (e.data === 0) {
                          try {
                            if (activeVideoId) {
                              e.target.seekTo(0.15, true);
                              e.target.playVideo();
                            }
                          } catch (_) {}
                        }
                      },
                      onError: function(e) {
                        clearTimers();
                        if (window.ArcDsYt && activeVideoId) {
                          window.ArcDsYt.onVideoError(activeVideoId, e.data || -1);
                        }
                      }
                    }
                  });
                } catch (err) {
                  if (window.ArcDsYt && activeVideoId) {
                    window.ArcDsYt.onVideoError(activeVideoId, -2);
                  }
                }
              } else if (playerReady) {
                try {
                  if (wantMuted) player.mute(); else player.unMute();
                  player.loadVideoById({ videoId: videoId, startSeconds: 0 });
                  player.playVideo();
                } catch (err) {
                  if (window.ArcDsYt) window.ArcDsYt.onVideoError(videoId, -3);
                }
              }
            }

            function onYouTubeIframeAPIReady() {
              apiReady = true;
              if (activeVideoId) {
                createOrLoadPlayer(activeVideoId);
              }
            }

            window.__arcdsLoadVideo = function(videoId, muted) {
              clearTimers();
              activeVideoId = videoId || '';
              wantMuted = !!muted;
              notifiedPlaying = false;
              createOrLoadPlayer(activeVideoId);
            };

            window.__arcdsSetMuted = function(muted) {
              wantMuted = !!muted;
              try {
                if (player && playerReady && typeof player.mute === 'function') {
                  if (wantMuted) player.mute(); else player.unMute();
                }
              } catch (_) {}
            };

            window.__arcdsStopVideo = function() {
              clearTimers();
              activeVideoId = '';
              notifiedPlaying = false;
              try {
                if (player && playerReady) {
                  player.mute();
                  player.pauseVideo();
                }
              } catch (_) {}
            };
          </script>
        </body>
        </html>
    """.trimIndent()

    fun nextToken(): Long = tokenCounter.incrementAndGet()

    fun acquire(
        context: android.content.Context,
        ownerToken: Long,
        videoId: String,
        muted: Boolean,
        callback: Callback
    ): WebView {
        activeToken = ownerToken
        activeVideoId = videoId
        activeMuted = muted
        activeCallback = callback

        val existing = sharedWebView
        val wv = if (existing != null) {
            contextWrapper?.baseContext = context.applicationContext
            (existing.parent as? ViewGroup)?.removeView(existing)
            existing.alpha = 0f
            existing
        } else {
            val wrapper = MutableContextWrapper(context.applicationContext)
            contextWrapper = wrapper
            PinpointTelemetry.markWebViewLoaded(reusedSingleton = true)
            val bridge = object {
                @JavascriptInterface
                fun onVideoPlaying(id: String) {
                    mainHandler.post {
                        if (id == activeVideoId) {
                            activeCallback?.onVideoPlaying(id)
                        }
                    }
                }

                @JavascriptInterface
                fun onVideoError(id: String, code: Int) {
                    mainHandler.post {
                        if (id == activeVideoId) {
                            activeCallback?.onVideoError(id, code)
                        }
                    }
                }
            }
            object : WebView(wrapper) {
                override fun onTouchEvent(event: MotionEvent?): Boolean = false
                override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false
                override fun performClick(): Boolean = super.performClick()
            }.apply {
                alpha = 0f
                isFocusable = false
                isFocusableInTouchMode = false
                isClickable = false
                isLongClickable = false
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.userAgentString = DESKTOP_CHROME_UA
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val host = request?.url?.host?.lowercase().orEmpty()
                        val allowed = host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com")
                        return !allowed
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        shellReady = true
                        val pendingId = activeVideoId
                        if (pendingId.isNotEmpty() && view != null) {
                            dispatchLoad(view, pendingId, activeMuted)
                        }
                    }
                }
                addJavascriptInterface(bridge, "ArcDsYt")
                loadDataWithBaseURL(
                    "https://www.youtube-nocookie.com",
                    SHELL_HTML,
                    "text/html",
                    "UTF-8",
                    null
                )
            }.also { sharedWebView = it }
        }

        if (shellReady) {
            dispatchLoad(wv, videoId, muted)
        }
        return wv
    }

    fun setMuted(ownerToken: Long, muted: Boolean) {
        if (activeToken != ownerToken) return
        activeMuted = muted
        val wv = sharedWebView ?: return
        if (shellReady) {
            runCatching {
                wv.evaluateJavascript("window.__arcdsSetMuted && window.__arcdsSetMuted($muted);", null)
            }
        }
    }

    fun release(ownerToken: Long) {
        if (activeToken != ownerToken) return
        activeCallback = null
        activeVideoId = ""
        val wv = sharedWebView ?: return
        runCatching {
            wv.alpha = 0f
            if (shellReady) {
                wv.evaluateJavascript("window.__arcdsStopVideo && window.__arcdsStopVideo();", null)
            }
            (wv.parent as? ViewGroup)?.removeView(wv)
        }
    }

    private fun dispatchLoad(webView: WebView, videoId: String, muted: Boolean) {
        webView.alpha = 0f
        val safeId = videoId.replace("'", "")
        runCatching {
            webView.evaluateJavascript(
                "window.__arcdsLoadVideo && window.__arcdsLoadVideo('$safeId', $muted);",
                null
            )
        }
    }
}

/**
 * Sandboxed HTTPS YouTube embed player backed by the single reused [ArcDsYouTubeWebViewHost].
 * Strictly non-focusable and touch-passthrough so D-Pad navigation and parent tap-to-mute keep
 * working identically to local `TextureView` snaps.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun CompanionYouTubeEmbedPlayer(
    youTubeVideoId: String,
    gameTitle: String,
    isMuted: Boolean,
    isVisible: Boolean,
    telemetryHub: DeveloperTelemetryHub?,
    fallbackTargetName: String,
    onRenderingStarted: () -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnRenderingStarted by rememberUpdatedState(onRenderingStarted)
    val currentOnError by rememberUpdatedState(onError)
    val ownerToken = remember(youTubeVideoId) { ArcDsYouTubeWebViewHost.nextToken() }
    var hasStartedPlaying by remember(youTubeVideoId) { mutableStateOf(false) }
    var failed by remember(youTubeVideoId) { mutableStateOf(false) }
    val disposedFlag = remember(youTubeVideoId) { booleanArrayOf(false) }

    val webView = remember(youTubeVideoId, ownerToken) {
        ArcDsYouTubeWebViewHost.acquire(
            context = context,
            ownerToken = ownerToken,
            videoId = youTubeVideoId,
            muted = isMuted,
            callback = object : ArcDsYouTubeWebViewHost.Callback {
                override fun onVideoPlaying(videoId: String) {
                    if (!disposedFlag[0]) {
                        hasStartedPlaying = true
                        telemetryHub?.traceVideoEvent(
                            event = "YOUTUBE_PLAYING",
                            gameTitle = gameTitle,
                            uriScheme = "youtube",
                            detail = "id=$videoId reusedSingleton=true"
                        )
                        currentOnRenderingStarted()
                    }
                }

                override fun onVideoError(videoId: String, code: Int) {
                    if (!disposedFlag[0]) {
                        failed = true
                        telemetryHub?.traceVideoEvent(
                            event = "YOUTUBE_ERROR",
                            gameTitle = gameTitle,
                            uriScheme = "youtube",
                            whatCode = code,
                            fallbackTarget = fallbackTargetName,
                            detail = "id=$videoId"
                        )
                        currentOnError()
                    }
                }
            }
        )
    }

    LaunchedEffect(youTubeVideoId, isMuted, ownerToken) {
        if (!failed) {
            ArcDsYouTubeWebViewHost.setMuted(ownerToken, isMuted)
        }
    }

    LaunchedEffect(youTubeVideoId, ownerToken) {
        delay(12_000L)
        if (!hasStartedPlaying && !failed && !disposedFlag[0]) {
            failed = true
            telemetryHub?.traceVideoEvent(
                event = "YOUTUBE_TIMEOUT",
                gameTitle = gameTitle,
                uriScheme = "youtube",
                fallbackTarget = fallbackTargetName,
                detail = "id=$youTubeVideoId"
            )
            currentOnError()
        }
    }

    DisposableEffect(ownerToken) {
        onDispose {
            disposedFlag[0] = true
            ArcDsYouTubeWebViewHost.release(ownerToken)
        }
    }

    AndroidView(
        factory = {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.alpha = if (isVisible && hasStartedPlaying && !failed) 1f else 0f
            webView
        },
        update = { wv ->
            wv.alpha = if (isVisible && hasStartedPlaying && !failed) 1f else 0f
            if (!failed) {
                ArcDsYouTubeWebViewHost.setMuted(ownerToken, isMuted)
            }
        },
        modifier = modifier
    )
}

private class VideoPlayerHolder(
    private val telemetryHub: DeveloperTelemetryHub?
) {
    private var mediaPlayer: MediaPlayer? = null
    private var surface: Surface? = null
    private var videoWidth: Int = 0
    private var videoHeight: Int = 0
    private var released: Boolean = false
    private var currentMuted: Boolean = true
    private var prepareStartElapsedMs: Long = 0L
    private var currentTitle: String = ""
    private var currentScheme: String = "unknown"

    fun attachAndStart(
        context: android.content.Context,
        gameTitle: String,
        textureView: TextureView,
        surfaceTexture: SurfaceTexture,
        videoUri: String,
        muted: Boolean,
        viewWidth: Int,
        viewHeight: Int,
        fallbackTargetName: String,
        onRenderingStarted: () -> Unit,
        onError: () -> Unit
    ) {
        release()
        released = false
        currentMuted = muted
        currentTitle = gameTitle
        currentScheme = runCatching { Uri.parse(videoUri).scheme?.lowercase() ?: "file" }.getOrDefault("unknown")
        prepareStartElapsedMs = SystemClock.elapsedRealtime()
        val nextSurface = Surface(surfaceTexture)
        surface = nextSurface
        val player = MediaPlayer()
        mediaPlayer = player

        telemetryHub?.traceVideoEvent(
            event = "PREPARE_ASYNC",
            gameTitle = currentTitle,
            uriScheme = currentScheme,
            detail = "muted=$muted view=${viewWidth}x${viewHeight}"
        )

        runCatching {
            player.setSurface(nextSurface)
            player.isLooping = true
            val vol = if (currentMuted) 0f else 1f
            player.setVolume(vol, vol)
            player.setOnVideoSizeChangedListener { _, w, h ->
                videoWidth = w
                videoHeight = h
                updateTransform(textureView, textureView.width.takeIf { it > 0 } ?: viewWidth, textureView.height.takeIf { it > 0 } ?: viewHeight)
            }
            player.setOnInfoListener { _, what, extra ->
                when (what) {
                    MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                        if (!released) {
                            val firstFrameMs = (SystemClock.elapsedRealtime() - prepareStartElapsedMs).coerceAtLeast(0L)
                            telemetryHub?.traceVideoEvent(
                                event = "FIRST_FRAME",
                                gameTitle = currentTitle,
                                uriScheme = currentScheme,
                                prepareMs = firstFrameMs,
                                videoWidth = videoWidth,
                                videoHeight = videoHeight
                            )
                            onRenderingStarted()
                        }
                    }
                    MediaPlayer.MEDIA_INFO_BUFFERING_START,
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                        telemetryHub?.traceVideoEvent(
                            event = if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) "BUFFERING_START" else "BUFFERING_END",
                            gameTitle = currentTitle,
                            uriScheme = currentScheme,
                            detail = "what=$what extra=$extra"
                        )
                    }
                }
                false
            }
            player.setOnPreparedListener { mp ->
                if (released) {
                    runCatching { mp.release() }
                    return@setOnPreparedListener
                }
                val prepMs = (SystemClock.elapsedRealtime() - prepareStartElapsedMs).coerceAtLeast(0L)
                telemetryHub?.traceVideoEvent(
                    event = "PREPARED",
                    gameTitle = currentTitle,
                    uriScheme = currentScheme,
                    prepareMs = prepMs,
                    videoWidth = mp.videoWidth,
                    videoHeight = mp.videoHeight,
                    detail = "durationMs=${mp.duration}"
                )
                val v = if (currentMuted) 0f else 1f
                runCatching { mp.setVolume(v, v) }
                runCatching { mp.start() }
                onRenderingStarted()
            }
            player.setOnErrorListener { _, what, extra ->
                if (!released) {
                    val elapsed = (SystemClock.elapsedRealtime() - prepareStartElapsedMs).coerceAtLeast(0L)
                    telemetryHub?.traceVideoEvent(
                        event = "MEDIA_PLAYER_ERROR",
                        gameTitle = currentTitle,
                        uriScheme = currentScheme,
                        prepareMs = elapsed,
                        whatCode = what,
                        extraCode = extra,
                        fallbackTarget = fallbackTargetName
                    )
                    release()
                    onError()
                }
                true
            }
            if (videoUri.startsWith("http://", ignoreCase = true) ||
                videoUri.startsWith("https://", ignoreCase = true)
            ) {
                player.setDataSource(videoUri)
            } else {
                player.setDataSource(context, Uri.parse(videoUri))
            }
            player.prepareAsync()
        }.onFailure { err ->
            telemetryHub?.traceVideoEvent(
                event = "SET_DATA_SOURCE_EXCEPTION",
                gameTitle = currentTitle,
                uriScheme = currentScheme,
                whatCode = -1,
                extraCode = -1,
                fallbackTarget = fallbackTargetName,
                detail = "${err.javaClass.simpleName}: ${err.message}"
            )
            release()
            onError()
        }
    }

    fun setMuted(muted: Boolean) {
        currentMuted = muted
        val vol = if (muted) 0f else 1f
        runCatching { mediaPlayer?.setVolume(vol, vol) }
    }

    fun updateTransform(textureView: TextureView, viewWidth: Int, viewHeight: Int) {
        if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
        val (scaleX, scaleY) = CompanionShowcaseLogic.computeFitInsideScale(
            viewWidth = viewWidth,
            viewHeight = viewHeight,
            videoWidth = videoWidth,
            videoHeight = videoHeight
        )
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
        }
        textureView.setTransform(matrix)
    }

    fun release() {
        released = true
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            telemetryHub?.watchForLeak(mp, "PreviewMediaPlayer")
            runCatching {
                mp.setOnPreparedListener(null)
                mp.setOnErrorListener(null)
                mp.setOnInfoListener(null)
                mp.setOnVideoSizeChangedListener(null)
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        val s = surface
        surface = null
        if (s != null) {
            runCatching { s.release() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompanionMetadataDossierColumn(
    data: CompanionGameShowcaseData,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    AnimatedContent(
        targetState = data,
        transitionSpec = {
            fadeIn(tween(150)).togetherWith(fadeOut(tween(100)))
        },
        contentKey = { it.gameKey },
        modifier = modifier.testTag("companion_metadata_dossier"),
        label = "companionMetadataCrossfade"
    ) { target ->
        val developerLabel = remember(target.developer, target.publisher) {
            val dev = target.developer?.trim()?.takeIf { it.isNotEmpty() }
            val pub = target.publisher?.trim()?.takeIf { it.isNotEmpty() }
            when {
                dev != null -> "DEVELOPER" to dev
                pub != null -> "PUBLISHER" to pub
                else -> null
            }
        }
        val releaseYearText = remember(target.releaseYear) {
            target.releaseYear?.takeIf { it > 1950 }?.toString()
        }
        val genreText = remember(target.genre) {
            target.genre?.trim()?.takeIf { it.isNotEmpty() }
        }
        val ratingBadge = remember(target.metacriticScore, target.generalRating) {
            CompanionShowcaseLogic.resolveRatingBadge(
                metacriticScore = target.metacriticScore,
                generalRating = target.generalRating
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val logoCapHeightDp = (maxHeight.value * 0.50f).coerceIn(54f, 112f)
            val logoCapWidthDp = maxWidth.value.coerceAtLeast(120f)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Large Game Clear Logo filling the upper ~50% of Screen 2's top-right dossier pane.
                NormalizedGameClearLogo(
                    logoUrl = target.clearLogoUrl,
                    contentDescription = "${target.title} logo",
                    preset = GameClearLogoPreset.COMPANION_DOSSIER,
                    alignment = Alignment.Center,
                    fillSlotWidth = true,
                    reserveSlotHeight = true,
                    maxWidthCapDp = logoCapWidthDp,
                    maxHeightCapDp = logoCapHeightDp,
                    imageTestTag = "companion_dossier_clear_logo",
                    fallback = {
                        Text(
                            text = target.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 27.sp
                            ),
                            color = LauncherColors.TextPrimary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("companion_dossier_title")
                        )
                    }
                )

                // Compact 2-tier metadata beneath the big logo:
                // Tier 1: Developer • Release Year
                val tierOneParts = listOfNotNull(
                    developerLabel?.second,
                    releaseYearText
                )
                if (tierOneParts.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tierOneParts.joinToString("  •  "),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Tier 2: Genre + Metacritic / General Rating + optional Disc / RA tags
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (genreText != null) {
                        ShowcaseMiniTag(
                            text = genreText.uppercase(),
                            color = target.accent
                        )
                    }
                    when (ratingBadge) {
                        is CompanionRatingBadge.Metacritic -> {
                            MetacriticScoreBadge(
                                score = ratingBadge.score,
                                tier = ratingBadge.tier
                            )
                        }
                        is CompanionRatingBadge.General -> {
                            GeneralRatingFallbackBadge(
                                formattedScore = ratingBadge.formattedScore
                            )
                        }
                        CompanionRatingBadge.None -> Unit
                    }

                    if (target.discCount > 1) {
                        ShowcaseMiniTag(
                            text = "${target.discCount} DISCS",
                            color = LauncherColors.FocusCyan
                        )
                    }
                    if (target.hasRa) {
                        ShowcaseMiniTag(
                            text = "RA",
                            color = LauncherColors.AccentAmber
                        )
                    }
                }

                // Optional inline RomM download progress card if a transfer is active.
                val downloadItem = target.downloadItem
                if (downloadItem != null) {
                    val pct = (downloadItem.progressFraction * 100f).toInt().coerceIn(0, 100)
                    val dlColor = when (downloadItem.status) {
                        DownloadQueueStatus.FAILED -> LauncherColors.StatusRed
                        DownloadQueueStatus.PAUSED -> LauncherColors.AccentAmber
                        DownloadQueueStatus.COMPLETED -> LauncherColors.StatusGreen
                        else -> target.accent
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.glassSurfaceStrong.copy(alpha = 0.85f))
                            .border(1.dp, dlColor.copy(alpha = 0.48f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = downloadItem.status.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = dlColor
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.TextPrimary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { downloadItem.progressFraction.coerceIn(0f, 1f) },
                            color = dlColor,
                            trackColor = LauncherColors.Surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetacriticScoreBadge(
    score: Int,
    tier: MetacriticTier
) {
    val badgeBg = when (tier) {
        MetacriticTier.GREEN -> Color(0xFF66CC33)
        MetacriticTier.AMBER -> Color(0xFFFFCC33)
        MetacriticTier.RED -> Color(0xFFFF3B30)
    }
    val scoreTextColor = when (tier) {
        MetacriticTier.GREEN, MetacriticTier.AMBER -> Color(0xFF0A0D10)
        MetacriticTier.RED -> Color.White
    }
    val pillShape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .clip(pillShape)
            .background(badgeBg.copy(alpha = 0.14f))
            .border(1.dp, badgeBg.copy(alpha = 0.56f), pillShape)
            .padding(start = 3.dp, end = 9.dp, top = 3.dp, bottom = 3.dp)
            .testTag("companion_metacritic_badge")
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = scoreTextColor,
                maxLines = 1
            )
        }
        Text(
            text = stringResource(R.string.companion_rating_metacritic),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            ),
            color = LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun GeneralRatingFallbackBadge(
    formattedScore: String
) {
    val amber = LauncherColors.AccentAmber
    val pillShape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(pillShape)
            .background(amber.copy(alpha = 0.16f))
            .border(1.dp, amber.copy(alpha = 0.52f), pillShape)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag("companion_general_rating_badge")
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = stringResource(R.string.companion_rating_general),
            tint = amber,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "$formattedScore / 5.0",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = LauncherColors.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun ShowcaseMiniTag(
    text: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.50f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun CompanionMarqueeDescriptionPane(
    gameKey: String,
    rawDescription: String,
    accent: Color,
    disableAutoScroll: Boolean,
    descriptionScrollEvents: kotlinx.coroutines.flow.SharedFlow<Int>? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val sanitized = remember(rawDescription) {
        SingleScreenListLogic.sanitizeSynopsis(rawDescription)
    }
    val scrollState = rememberScrollState()
    var isUserDragging by remember(gameKey) { mutableStateOf(false) }
    var lastManualInteractionToken by remember(gameKey) { mutableLongStateOf(0L) }
    var hasManualScrollSinceReset by remember(gameKey) { mutableStateOf(false) }

    // Reset strictly when switching games — NEVER when lifting a finger after touch-scrolling.
    LaunchedEffect(gameKey) {
        scrollState.scrollTo(0)
        hasManualScrollSinceReset = false
    }

    LaunchedEffect(scrollState.interactionSource, gameKey) {
        scrollState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDragging = true
                    hasManualScrollSinceReset = true
                    lastManualInteractionToken++
                }
                is DragInteraction.Stop,
                is DragInteraction.Cancel -> {
                    isUserDragging = false
                    lastManualInteractionToken++
                }
            }
        }
    }

    // Right Stick Up/Down scrolls long game descriptions manually and triggers the 8s resume cooldown.
    LaunchedEffect(descriptionScrollEvents, gameKey) {
        descriptionScrollEvents?.collect { direction ->
            if (scrollState.maxValue <= 0) return@collect
            hasManualScrollSinceReset = true
            lastManualInteractionToken++
            val stepPx = with(density) { 76.dp.toPx() }.toInt().coerceAtLeast(48)
            val target = (scrollState.value + direction * stepPx).coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(target, tween(durationMillis = 120, easing = FastOutSlowInEasing))
        }
    }

    // Automatic vertical marquee that preserves manual touch position, waits 8s after touch/fling/stick stops,
    // and gently resumes scrolling downward from the user's current offset.
    LaunchedEffect(gameKey, sanitized, disableAutoScroll, isUserDragging, lastManualInteractionToken, scrollState.maxValue) {
        if (isUserDragging) return@LaunchedEffect
        val maxScrollPx = scrollState.maxValue
        if (maxScrollPx <= 4 || disableAutoScroll || sanitized == null) {
            return@LaunchedEffect
        }
        // Let touch fling inertia settle completely before starting the 8s cooldown.
        while (scrollState.isScrollInProgress) {
            delay(100L)
        }
        if (hasManualScrollSinceReset) {
            delay(CompanionShowcaseLogic.TOUCH_RESUME_PAUSE_MS)
        } else {
            delay(CompanionShowcaseLogic.MARQUEE_TOP_PAUSE_MS)
        }
        while (!isUserDragging && scrollState.maxValue > 4) {
            val currentMax = scrollState.maxValue
            val remainingPx = (currentMax - scrollState.value).coerceAtLeast(0)
            if (remainingPx > 4) {
                val remDp = with(density) { remainingPx.toDp().value }
                val remDurationMs = CompanionShowcaseLogic.computeMarqueeDurationMs(remDp)
                scrollState.animateScrollTo(
                    value = currentMax,
                    animationSpec = tween(durationMillis = remDurationMs, easing = LinearEasing)
                )
            }
            if (isUserDragging) break
            delay(CompanionShowcaseLogic.MARQUEE_BOTTOM_PAUSE_MS)
            if (isUserDragging) break
            scrollState.animateScrollTo(
                value = 0,
                animationSpec = tween(
                    durationMillis = CompanionShowcaseLogic.MARQUEE_RESET_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
            hasManualScrollSinceReset = false
            delay(CompanionShowcaseLogic.MARQUEE_TOP_PAUSE_MS)
        }
    }

    val edgeFadeBrush = remember {
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.08f to Color.Black,
            0.88f to Color.Black,
            1.00f to Color.Transparent
        )
    }

    Column(
        modifier = modifier.testTag("companion_description_bottom_half"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.companion_description_header),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = accent.copy(alpha = 0.85f),
            maxLines = 1
        )

        if (sanitized != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = if (scrollState.maxValue > 4) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        if (scrollState.maxValue > 4) {
                            drawRect(
                                brush = edgeFadeBrush,
                                blendMode = BlendMode.DstIn
                            )
                        }
                    }
            ) {
                Text(
                    text = sanitized,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 21.5.sp
                    ),
                    color = LauncherColors.TextSecondary.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(vertical = 2.dp)
                        .testTag("companion_marquee_description_text")
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = stringResource(R.string.companion_description_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextMuted
                )
            }
        }
    }
}
