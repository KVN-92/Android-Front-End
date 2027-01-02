package com.kvn92.arcds.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import androidx.compose.ui.graphics.graphicsLayer
import com.kvn92.arcds.core.input.RightStickVector
import com.kvn92.arcds.core.input.TriggerZoomVector
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.data.model.BoxCaseMaterial
import com.kvn92.arcds.data.model.ConsolePhysicalCatalog
import com.kvn92.arcds.data.model.GameCoverAspectCache
import com.kvn92.arcds.data.model.PhysicalBoxSpec
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Root-provided inspection controller bridging Right Analog Stick vectors, LT/RT zoom vectors,
 * and R3 reset pulses to the focused 6-sided 3D physical game box without adding Composable slots.
 */
@Immutable
data class Box3DInspectionState(
    val rightStickVectorFlow: StateFlow<RightStickVector>,
    val resetPulseFlow: StateFlow<Long>,
    val onRotatedStateChanged: (Boolean) -> Unit,
    val onDetentHaptic: () -> Unit,
    val triggerZoomVectorFlow: StateFlow<TriggerZoomVector> = MutableStateFlow(TriggerZoomVector())
)

val LocalBox3DInspectionState = staticCompositionLocalOf<Box3DInspectionState?> { null }

/**
 * Pure-Kotlin 6-sided 3D box projection, exact shared-vertex homography quads, backface culling,
 * Lambert diffuse shading, LT/RT zoom, and magnetic cardinal rest detents (zero Android imports for JVM tests).
 */
object PhysicalBox3DMath {
    const val YAW_SPEED_DEG_PER_SEC: Float = 175f
    const val PITCH_SPEED_DEG_PER_SEC: Float = 125f
    const val MAX_PITCH_DEG: Float = 52f
    const val STICK_DEADZONE: Float = 0.14f
    const val DETENT_CAPTURE_DEG: Float = 28f
    const val MIN_ZOOM: Float = 1.0f
    const val MAX_ZOOM: Float = 2.0f
    const val ZOOM_SPEED_PER_SEC: Float = 1.35f
    const val ZOOM_DEADZONE: Float = 0.08f
    private const val DEG_TO_RAD: Double = PI / 180.0

    private val CARDINAL_YAWS = floatArrayOf(-180f, -90f, 0f, 90f, 180f)

    // Normalized key light pointing toward top-front-left in view space (+X right, +Y down, +Z viewer).
    private const val LIGHT_X = 0.22f
    private const val LIGHT_Y = -0.52f
    private const val LIGHT_Z = 0.82f

    enum class BoxFace(
        val v0: Int,
        val v1: Int,
        val v2: Int,
        val v3: Int,
        val nx: Float,
        val ny: Float,
        val nz: Float
    ) {
        // Winding order keeps outward-facing quads positive signed area in screen space (+X right, +Y down).
        FRONT(0, 1, 2, 3, 0f, 0f, 1f),
        BACK(5, 4, 7, 6, 0f, 0f, -1f),
        LEFT_SPINE(4, 0, 3, 7, -1f, 0f, 0f),
        RIGHT_EDGE(1, 5, 6, 2, 1f, 0f, 0f),
        TOP_EDGE(4, 5, 1, 0, 0f, -1f, 0f),
        BOTTOM_EDGE(3, 2, 6, 7, 0f, 1f, 0f)
    }

    data class ProjectedFace(
        val face: BoxFace,
        val dst8: FloatArray,
        val avgZ: Float,
        val lightFactor: Float
    )

    data class InspectionAngleStep(
        val yawDeg: Float,
        val pitchDeg: Float,
        val snappedDetentDeg: Float?
    )

    fun wrap180(angleDeg: Float): Float {
        var a = angleDeg % 360f
        if (a > 180f) a -= 360f
        if (a <= -180f) a += 360f
        return a
    }

    fun shortestAngleDeltaDeg(fromDeg: Float, toDeg: Float): Float = wrap180(toDeg - fromDeg)

    fun isRotatedFromFront(yawDeg: Float, pitchDeg: Float): Boolean =
        abs(wrap180(yawDeg)) > 4f || abs(pitchDeg) > 4f

    fun isInspecting(yawDeg: Float, pitchDeg: Float, zoom: Float): Boolean =
        isRotatedFromFront(yawDeg, pitchDeg) || zoom > 1.02f

    fun stepInspectionZoom(currentZoom: Float, netTriggerInput: Float, dtSec: Float): Float {
        val safeZoom = currentZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (abs(netTriggerInput) <= ZOOM_DEADZONE) return safeZoom
        val safeDt = dtSec.coerceIn(0f, 0.05f)
        return (safeZoom + netTriggerInput.coerceIn(-1f, 1f) * ZOOM_SPEED_PER_SEC * safeDt)
            .coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    fun shouldContinueInspectionLoop(
        yawDeg: Float,
        pitchDeg: Float,
        zoom: Float,
        stickActive: Boolean,
        triggerActive: Boolean
    ): Boolean {
        if (stickActive || triggerActive) return true
        if (abs(pitchDeg) > 0.05f) return true
        val wrappedYaw = wrap180(yawDeg)
        val target = nearestCardinalYawDeg(wrappedYaw)
        val delta = abs(shortestAngleDeltaDeg(wrappedYaw, target))
        return delta <= DETENT_CAPTURE_DEG && delta > 0.05f
    }

    fun nearestCardinalYawDeg(yawDeg: Float): Float {
        val wrapped = wrap180(yawDeg)
        var best = 0f
        var bestDist = Float.MAX_VALUE
        for (c in CARDINAL_YAWS) {
            val d = abs(shortestAngleDeltaDeg(wrapped, c))
            if (d < bestDist) {
                bestDist = d
                best = if (c == -180f) 180f else c
            }
        }
        return best
    }

    /**
     * Smooth cubic response curve starting strictly at `0f` at [deadzone] so slight Right-Stick
     * nudges rotate gently from `0.0°` with zero abrupt jump or micro-drift jitter.
     */
    fun applyCubicStickResponse(raw: Float, deadzone: Float = STICK_DEADZONE): Float {
        val clamped = raw.coerceIn(-1f, 1f)
        val absVal = abs(clamped)
        if (absVal <= deadzone) return 0f
        val norm = ((absVal - deadzone) / (1f - deadzone).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        return sign(clamped) * (0.35f * norm + 0.65f * norm * norm * norm)
    }

    /**
     * Advances inspection rotation angles smoothly from Right Analog Stick input.
     * When released within ±28° of Front (0°), Spine/Side (±90°), or Back Cover (180°),
     * eases cleanly into that cardinal detent so the user can read the Back Cover hands-free.
     */
    fun stepInspectionAngles(
        yawDeg: Float,
        pitchDeg: Float,
        stickX: Float,
        stickY: Float,
        dtSec: Float
    ): InspectionAngleStep {
        val safeDt = dtSec.coerceIn(0f, 0.05f)
        val mag = hypot(stickX.toDouble(), stickY.toDouble()).toFloat()
        if (mag > STICK_DEADZONE) {
            val curvedMag = applyCubicStickResponse(mag.coerceAtMost(1f), STICK_DEADZONE)
            val ux = (stickX / mag) * curvedMag
            val uy = (stickY / mag) * curvedMag
            val nextYaw = wrap180(yawDeg + ux.coerceIn(-1f, 1f) * YAW_SPEED_DEG_PER_SEC * safeDt)
            val nextPitch = (pitchDeg + uy.coerceIn(-1f, 1f) * PITCH_SPEED_DEG_PER_SEC * safeDt)
                .coerceIn(-MAX_PITCH_DEG, MAX_PITCH_DEG)
            return InspectionAngleStep(nextYaw, nextPitch, null)
        }

        val ease = 1f - exp(-8.5f * safeDt)
        val nextPitch = if (abs(pitchDeg) < 0.15f) 0f else pitchDeg * (1f - ease)

        val wrappedYaw = wrap180(yawDeg)
        val target = nearestCardinalYawDeg(wrappedYaw)
        val delta = shortestAngleDeltaDeg(wrappedYaw, target)
        if (abs(delta) <= DETENT_CAPTURE_DEG) {
            val nextYaw = if (abs(delta) < 0.2f) target else wrap180(wrappedYaw + delta * ease)
            val snapped = if (abs(delta) >= 0.2f && abs(shortestAngleDeltaDeg(nextYaw, target)) < 0.2f) {
                target
            } else {
                null
            }
            return InspectionAngleStep(
                yawDeg = if (snapped != null) target else nextYaw,
                pitchDeg = nextPitch,
                snappedDetentDeg = snapped
            )
        }
        return InspectionAngleStep(wrappedYaw, nextPitch, null)
    }

    /**
     * Convenience wrapper allocating fresh arrays (used by JVM unit tests and inspection checks).
     */
    fun project(
        width: Float,
        height: Float,
        depth: Float,
        yawDeg: Float,
        pitchDeg: Float,
        cameraDist: Float,
        centerX: Float,
        centerY: Float
    ): List<ProjectedFace> {
        val vertsXY = FloatArray(16)
        val vertsZ = FloatArray(8)
        val outFaces = ArrayList<ProjectedFace>(6)
        projectVertices(width, height, depth, yawDeg, pitchDeg, cameraDist, centerX, centerY, vertsXY, vertsZ)
        val cosY = cos(yawDeg * DEG_TO_RAD).toFloat()
        val sinY = sin(yawDeg * DEG_TO_RAD).toFloat()
        val cosP = cos(pitchDeg * DEG_TO_RAD).toFloat()
        val sinP = sin(pitchDeg * DEG_TO_RAD).toFloat()
        for (face in BoxFace.entries) {
            val x0 = vertsXY[face.v0 * 2]
            val y0 = vertsXY[face.v0 * 2 + 1]
            val x1 = vertsXY[face.v1 * 2]
            val y1 = vertsXY[face.v1 * 2 + 1]
            val x2 = vertsXY[face.v2 * 2]
            val y2 = vertsXY[face.v2 * 2 + 1]
            val cross = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
            if (cross <= 0.01f) continue
            val avgZ = (vertsZ[face.v0] + vertsZ[face.v1] + vertsZ[face.v2] + vertsZ[face.v3]) * 0.25f
            val light = computeFaceLight(face, cosY, sinY, cosP, sinP)
            outFaces += ProjectedFace(
                face = face,
                dst8 = floatArrayOf(
                    x0, y0,
                    x1, y1,
                    x2, y2,
                    vertsXY[face.v3 * 2], vertsXY[face.v3 * 2 + 1]
                ),
                avgZ = avgZ,
                lightFactor = light
            )
        }
        outFaces.sortBy { it.avgZ }
        return outFaces
    }

    /**
     * Zero-allocation vertex projector writing exact shared 2D corners into [outXY] (len 16)
     * and rotated view-space depths into [outZ] (len 8). Adjacent faces read identical slots
     * for 0.0px seam gaps.
     */
    fun projectVertices(
        width: Float,
        height: Float,
        depth: Float,
        yawDeg: Float,
        pitchDeg: Float,
        cameraDist: Float,
        centerX: Float,
        centerY: Float,
        outXY: FloatArray,
        outZ: FloatArray
    ) {
        val hw = width * 0.5f
        val hh = height * 0.5f
        val hd = depth * 0.5f
        val cosY = cos(yawDeg * DEG_TO_RAD).toFloat()
        val sinY = sin(yawDeg * DEG_TO_RAD).toFloat()
        val cosP = cos(pitchDeg * DEG_TO_RAD).toFloat()
        val sinP = sin(pitchDeg * DEG_TO_RAD).toFloat()
        val safeCam = cameraDist.coerceAtLeast(maxOf(width, height) * 1.4f)

        for (i in 0 until 8) {
            val lx = if (i == 0 || i == 3 || i == 4 || i == 7) -hw else hw
            val ly = if (i == 0 || i == 1 || i == 4 || i == 5) -hh else hh
            val lz = if (i <= 3) hd else -hd

            val x1 = lx * cosY + lz * sinY
            val z1 = -lx * sinY + lz * cosY
            val y2 = ly * cosP - z1 * sinP
            val z2 = ly * sinP + z1 * cosP

            val persp = safeCam / (safeCam - z2).coerceAtLeast(safeCam * 0.25f)
            outXY[i * 2] = centerX + x1 * persp
            outXY[i * 2 + 1] = centerY + y2 * persp
            outZ[i] = z2
        }
    }

    fun computeFaceLight(
        face: BoxFace,
        cosY: Float,
        sinY: Float,
        cosP: Float,
        sinP: Float
    ): Float {
        val x1 = face.nx * cosY + face.nz * sinY
        val z1 = -face.nx * sinY + face.nz * cosY
        val y2 = face.ny * cosP - z1 * sinP
        val z2 = face.ny * sinP + z1 * cosP
        val ndotl = (x1 * LIGHT_X + y2 * LIGHT_Y + z2 * LIGHT_Z).coerceIn(0f, 1f)
        val facing = z2.coerceIn(0f, 1f)
        return (0.48f + ndotl * 0.42f + facing * 0.14f).coerceIn(0.42f, 1.04f)
    }
}

/**
 * Synchronously peeks Coil's memory cache for a software-drawable bitmap matching [url] so
 * Right-Stick 3D box takeover displays the real cover on Frame 0 with zero placeholder flash.
 */
fun peekCachedSoftwareBitmap(
    context: android.content.Context,
    url: String?
): Bitmap? {
    val cleanUrl = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val memCache = runCatching { Coil.imageLoader(context).memoryCache }.getOrNull() ?: return null
    return runCatching {
        for (key in memCache.keys) {
            if (key.key == cleanUrl || key.key.startsWith(cleanUrl) || cleanUrl.startsWith(key.key)) {
                val bmp = memCache[key]?.bitmap ?: continue
                if (bmp.isRecycled) continue
                val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    bmp.config == Bitmap.Config.HARDWARE
                if (!isHardware) {
                    if (bmp.width > 0 && bmp.height > 0) {
                        GameCoverAspectCache.put(cleanUrl, bmp.width.toFloat() / bmp.height.toFloat())
                    }
                    return@runCatching bmp
                }
            }
        }
        null
    }.getOrNull()
}

private suspend fun loadSoftwareBitmap(
    context: android.content.Context,
    url: String?,
    maxW: Int,
    maxH: Int
): Bitmap? {
    val cleanUrl = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return withContext(Dispatchers.IO) {
        runCatching {
            val req = ImageRequest.Builder(context)
                .data(cleanUrl)
                .size(maxW, maxH)
                .scale(Scale.FIT)
                .precision(Precision.INEXACT)
                .allowHardware(false)
                .crossfade(false)
                .build()
            val drawable = Coil.imageLoader(context).execute(req).drawable
            when (drawable) {
                is BitmapDrawable -> drawable.bitmap?.takeIf { !it.isRecycled }?.also { bmp ->
                    if (bmp.width > 0 && bmp.height > 0) {
                        GameCoverAspectCache.put(cleanUrl, bmp.width.toFloat() / bmp.height.toFloat())
                    }
                }
                else -> null
            }
        }.getOrNull()
    }
}

private fun buildProceduralFrontBitmap(item: ReelCardItem, w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bg: Int = item.boxSpec?.spineBackgroundArgb?.toInt() ?: 0xFF161C28.toInt()
    val accent: Int = item.boxSpec?.spineAccentArgb?.toInt() ?: 0xFF38BDF8.toInt()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bg, AndroidColor.rgb(
        (AndroidColor.red(bg) * 0.55f).toInt(),
        (AndroidColor.green(bg) * 0.55f).toInt(),
        (AndroidColor.blue(bg) * 0.55f).toInt()
    ), Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null
    paint.color = accent
    c.drawRect(0f, 0f, w.toFloat(), h * 0.08f, paint)
    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = w * 0.095f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val layout = StaticLayout.Builder.obtain(item.title, 0, item.title.length, tp, (w * 0.84f).toInt())
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setMaxLines(4)
        .build()
    c.save()
    c.translate(w * 0.08f, (h - layout.height) * 0.48f)
    layout.draw(c)
    c.restore()
    return bmp
}

private fun buildProceduralBackBitmap(item: ReelCardItem, screenshotBmp: Bitmap?, w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val spec = item.boxSpec
    val baseBg: Int = spec?.spineBackgroundArgb?.toInt() ?: 0xFF141923.toInt()
    val darkBg: Int = AndroidColor.rgb(
        (AndroidColor.red(baseBg) * 0.42f).toInt().coerceAtLeast(10),
        (AndroidColor.green(baseBg) * 0.42f).toInt().coerceAtLeast(12),
        (AndroidColor.blue(baseBg) * 0.42f).toInt().coerceAtLeast(18)
    )
    val accent: Int = spec?.spineAccentArgb?.toInt() ?: 0xFF38BDF8.toInt()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), baseBg, darkBg, Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null

    // Top console ribbon
    paint.color = accent
    c.drawRect(0f, 0f, w.toFloat(), h * 0.095f, paint)
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = w * 0.052f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    c.drawText(item.fallbackLabel.uppercase(), w * 0.06f, h * 0.062f, headerPaint)

    // Screenshot or matte preview frame
    val frameRect = RectF(w * 0.07f, h * 0.135f, w * 0.93f, h * 0.44f)
    paint.color = 0xAA080C12.toInt()
    c.drawRoundRect(frameRect, w * 0.025f, w * 0.025f, paint)
    if (screenshotBmp != null && !screenshotBmp.isRecycled) {
        c.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(frameRect, w * 0.025f, w * 0.025f, android.graphics.Path.Direction.CW)
        }
        c.clipPath(clipPath)
        c.drawBitmap(screenshotBmp, null, frameRect, Paint(Paint.FILTER_BITMAP_FLAG))
        c.restore()
    }
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2f
    paint.color = 0x55FFFFFF
    c.drawRoundRect(frameRect, w * 0.025f, w * 0.025f, paint)
    paint.style = Paint.Style.FILL

    // Game title + synopsis blurb
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = w * 0.058f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val titleLayout = StaticLayout.Builder.obtain(item.title, 0, item.title.length, titlePaint, (w * 0.86f).toInt())
        .setMaxLines(2)
        .build()
    c.save()
    c.translate(w * 0.07f, h * 0.47f)
    titleLayout.draw(c)
    val synTop = titleLayout.height + h * 0.018f
    val blurb = item.description.ifBlank {
        "Classic ${item.fallbackLabel} release presented in authentic physical box proportions. Rotate with the Right Stick or press R3 to return to the front cover."
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE2E8F0.toInt()
        textSize = w * 0.036f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val bodyLayout = StaticLayout.Builder.obtain(blurb, 0, blurb.length, bodyPaint, (w * 0.86f).toInt())
        .setMaxLines(5)
        .setLineSpacing(2f, 1.08f)
        .build()
    c.translate(0f, synTop)
    bodyLayout.draw(c)
    c.restore()

    // Spec table footer + barcode graphic
    val tableTop = h * 0.78f
    paint.color = 0x6606090F
    c.drawRect(0f, tableTop, w.toFloat(), h.toFloat(), paint)
    val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFCBD5E1.toInt()
        textSize = w * 0.033f
        typeface = Typeface.MONOSPACE
    }
    val yearLine = "YEAR: ${item.releaseYear?.toString() ?: "—"}   PLAYERS: ${item.players ?: "1P"}"
    val devLine = "DEV: ${item.developer?.take(22) ?: "—"}"
    val pubLine = "PUB: ${item.publisher?.take(22) ?: "—"}"
    c.drawText(yearLine, w * 0.06f, tableTop + h * 0.055f, metaPaint)
    c.drawText(devLine, w * 0.06f, tableTop + h * 0.10f, metaPaint)
    c.drawText(pubLine, w * 0.06f, tableTop + h * 0.145f, metaPaint)

    // Retail barcode on bottom right
    val bcLeft = w * 0.68f
    val bcRight = w * 0.94f
    val bcTop = tableTop + h * 0.055f
    val bcBottom = h * 0.96f
    paint.color = AndroidColor.WHITE
    c.drawRoundRect(RectF(bcLeft, bcTop, bcRight, bcBottom), 4f, 4f, paint)
    paint.color = AndroidColor.BLACK
    var bx = bcLeft + 6f
    var barIdx = 0
    val hash = item.title.hashCode()
    while (bx < bcRight - 6f) {
        val bw = if (((hash shr (barIdx % 16)) and 1) == 1) 3.2f else 1.6f
        c.drawRect(bx, bcTop + 5f, (bx + bw).coerceAtMost(bcRight - 5f), bcBottom - 8f, paint)
        bx += bw + if (barIdx % 3 == 0) 3.2f else 2.0f
        barIdx++
    }
    return bmp
}

private fun buildProceduralSpineBitmap(item: ReelCardItem, w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w.coerceAtLeast(36), h.coerceAtLeast(256), Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val spec = item.boxSpec
    val bg: Int = spec?.spineBackgroundArgb?.toInt() ?: 0xFF1E2532.toInt()
    val accent: Int = spec?.spineAccentArgb?.toInt() ?: 0xFF38BDF8.toInt()
    val textCol: Int = spec?.spineTextArgb?.toInt() ?: AndroidColor.WHITE
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = bg
    c.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), paint)
    paint.color = accent
    c.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height * 0.09f, paint)
    paint.color = textCol
    paint.textSize = (bmp.width * 0.44f).coerceIn(14f, 26f)
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    paint.textAlign = Paint.Align.CENTER
    c.save()
    c.translate(bmp.width * 0.5f, bmp.height * 0.54f)
    c.rotate(-90f)
    val label = if (item.title.length > 34) item.title.take(33) + "…" else item.title
    c.drawText(label, 0f, paint.textSize * 0.34f, paint)
    c.restore()
    return bmp
}

/**
 * Bounded LRU factory generating realistic, material-authentic procedural edge textures
 * for 3D retail game cases (`RIGHT_EDGE` opening side, `TOP_EDGE`, `BOTTOM_EDGE`).
 */
object PhysicalCaseEdgeTextureFactory {
    private const val MAX_CACHE_ENTRIES = 72
    private val cache = object : LinkedHashMap<String, Bitmap>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    @Synchronized
    fun getOrCreate(
        consoleId: String?,
        material: BoxCaseMaterial,
        face: PhysicalBox3DMath.BoxFace
    ): Bitmap? {
        if (face != PhysicalBox3DMath.BoxFace.RIGHT_EDGE &&
            face != PhysicalBox3DMath.BoxFace.TOP_EDGE &&
            face != PhysicalBox3DMath.BoxFace.BOTTOM_EDGE
        ) {
            return null
        }
        val normId = ConsolePhysicalCatalog.normalizeConsoleId(consoleId)
        val key = "$normId|${material.name}|${face.name}"
        val existing = cache[key]
        if (existing != null && !existing.isRecycled) return existing
        val created = buildEdgeBitmap(normId, material, face)
        cache[key] = created
        return created
    }

    private fun shadeColor(argb: Int, factor: Float): Int = AndroidColor.rgb(
        (AndroidColor.red(argb) * factor).roundToInt().coerceIn(0, 255),
        (AndroidColor.green(argb) * factor).roundToInt().coerceIn(0, 255),
        (AndroidColor.blue(argb) * factor).roundToInt().coerceIn(0, 255)
    )

    private fun mixColor(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return AndroidColor.rgb(
            (AndroidColor.red(a) + (AndroidColor.red(b) - AndroidColor.red(a)) * k).roundToInt().coerceIn(0, 255),
            (AndroidColor.green(a) + (AndroidColor.green(b) - AndroidColor.green(a)) * k).roundToInt().coerceIn(0, 255),
            (AndroidColor.blue(a) + (AndroidColor.blue(b) - AndroidColor.blue(a)) * k).roundToInt().coerceIn(0, 255)
        )
    }

    internal fun buildEdgeBitmap(
        consoleId: String,
        material: BoxCaseMaterial,
        face: PhysicalBox3DMath.BoxFace
    ): Bitmap {
        val isVertical = face == PhysicalBox3DMath.BoxFace.RIGHT_EDGE
        val w = if (isVertical) 64 else 384
        val h = if (isVertical) 384 else 64
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val base = ConsolePhysicalCatalog.authenticCasePlasticArgb(consoleId, material)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Base molded shell body
        paint.shader = if (isVertical) {
            LinearGradient(
                0f, 0f, w.toFloat(), 0f,
                intArrayOf(shadeColor(base, 1.18f), base, shadeColor(base, 0.72f), base, shadeColor(base, 1.10f)),
                floatArrayOf(0f, 0.24f, 0.50f, 0.76f, 1f),
                Shader.TileMode.CLAMP
            )
        } else {
            LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(shadeColor(base, 1.18f), base, shadeColor(base, 0.72f), base, shadeColor(base, 1.10f)),
                floatArrayOf(0f, 0.24f, 0.50f, 0.76f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null

        when (material) {
            BoxCaseMaterial.DVD_KEEP_CASE,
            BoxCaseMaterial.BLU_RAY_CASE,
            BoxCaseMaterial.SWITCH_CASE,
            BoxCaseMaterial.DS_CLAMSHELL -> {
                val lipColor = shadeColor(base, 1.24f)
                val channelDark = shadeColor(base, 0.34f)
                val paperEdge = mixColor(0xFFECE9E2.toInt(), base, 0.14f)
                val isGameCube = consoleId == "gc" || consoleId == "gamecube"

                if (isVertical) {
                    // Outer front & back molded polypropylene lips
                    paint.color = lipColor
                    c.drawRect(0f, 0f, 13f, h.toFloat(), paint)
                    c.drawRect(w - 13f, 0f, w.toFloat(), h.toFloat(), paint)
                    // Recessed inner cavity & parting seam
                    paint.color = channelDark
                    c.drawRect(13f, 0f, w - 13f, h.toFloat(), paint)
                    // Visible recessed paper sleeve edges flanking the molded cavity
                    paint.color = paperEdge
                    c.drawRect(13f, 10f, 16f, h - 10f, paint)
                    c.drawRect(w - 16f, 10f, w - 13f, h - 10f, paint)
                    // Crisp center clamshell parting channel
                    paint.color = shadeColor(base, 0.20f)
                    c.drawRect(w * 0.5f - 2.5f, 0f, w * 0.5f + 2.5f, h.toFloat(), paint)
                    // Top & bottom molded corner ribs
                    paint.color = shadeColor(base, 0.92f)
                    c.drawRect(16f, 18f, w - 16f, 28f, paint)
                    c.drawRect(16f, h - 28f, w - 16f, h - 18f, paint)
                    // Sculpted central thumb-pull opening scoop indent
                    val scoopTop = h * 0.36f
                    val scoopBot = h * 0.64f
                    paint.color = shadeColor(base, 0.18f)
                    c.drawRoundRect(RectF(8f, scoopTop, w - 8f, scoopBot), 14f, 18f, paint)
                    paint.color = shadeColor(base, 0.55f)
                    c.drawRoundRect(RectF(12f, scoopTop + 8f, 23f, scoopBot - 8f), 6f, 8f, paint)
                    c.drawRoundRect(RectF(w - 23f, scoopTop + 8f, w - 12f, scoopBot - 8f), 6f, 8f, paint)
                    // Dual internal snap-latch clasps
                    paint.color = shadeColor(base, 1.32f)
                    c.drawRoundRect(RectF(w * 0.5f - 5f, scoopTop + 30f, w * 0.5f + 5f, scoopTop + 50f), 2f, 2f, paint)
                    c.drawRoundRect(RectF(w * 0.5f - 5f, scoopBot - 50f, w * 0.5f + 5f, scoopBot - 30f), 2f, 2f, paint)
                    // Subtle GameCube lower lock notch
                    if (isGameCube) {
                        paint.color = shadeColor(base, 0.15f)
                        c.drawRoundRect(RectF(10f, h * 0.72f, w - 10f, h * 0.79f), 5f, 5f, paint)
                    }
                    // Specular plastic rim highlights
                    paint.color = 0x36FFFFFF
                    c.drawRect(2f, 0f, 5f, h.toFloat(), paint)
                    c.drawRect(w - 5f, 0f, w - 2f, h.toFloat(), paint)
                } else {
                    // Top / bottom molded polypropylene lips & rib channels
                    paint.color = lipColor
                    c.drawRect(0f, 0f, w.toFloat(), 13f, paint)
                    c.drawRect(0f, h - 13f, w.toFloat(), h.toFloat(), paint)
                    paint.color = channelDark
                    c.drawRect(0f, 13f, w.toFloat(), h - 13f, paint)
                    paint.color = paperEdge
                    c.drawRect(14f, 13f, w - 14f, 16f, paint)
                    c.drawRect(14f, h - 16f, w - 14f, h - 13f, paint)
                    // Center parting seam
                    paint.color = shadeColor(base, 0.22f)
                    c.drawRect(0f, h * 0.5f - 2f, w.toFloat(), h * 0.5f + 2f, paint)
                    // Molded reinforcement ribs across top/bottom channel
                    paint.color = shadeColor(base, 0.96f)
                    for (rx in 28 until w - 28 step 36) {
                        c.drawRect(rx.toFloat(), 17f, rx + 5f, h - 17f, paint)
                    }
                    paint.color = 0x32FFFFFF
                    c.drawRect(0f, 2f, w.toFloat(), 4.5f, paint)
                    c.drawRect(0f, h - 4.5f, w.toFloat(), h - 2f, paint)
                }
            }

            BoxCaseMaterial.JEWEL_CASE -> {
                val trayColor = 0xFF1D222B.toInt()
                val acrylicTint = 0xFFD9E6F2.toInt()
                if (isVertical) {
                    // Clear acrylic outer plates
                    paint.color = acrylicTint
                    c.drawRect(0f, 0f, 12f, h.toFloat(), paint)
                    c.drawRect(w - 12f, 0f, w.toFloat(), h.toFloat(), paint)
                    // Internal charcoal CD tray
                    paint.color = trayColor
                    c.drawRect(12f, 6f, w - 12f, h - 6f, paint)
                    // Serrated CD tray teeth ridges along opening side
                    paint.color = 0xFF475061.toInt()
                    val toothStep = 12
                    var y = 14
                    while (y < h - 18) {
                        c.drawRect(14f, y.toFloat(), w - 14f, (y + 5).toFloat(), paint)
                        y += toothStep
                    }
                    // Center finger-opening notch
                    paint.color = 0xFF0C1016.toInt()
                    c.drawRoundRect(RectF(10f, h * 0.42f, w - 10f, h * 0.58f), 8f, 12f, paint)
                    // Clear acrylic specular glints
                    paint.color = 0x92FFFFFF.toInt()
                    c.drawRect(2f, 0f, 6f, h.toFloat(), paint)
                    c.drawRect(w - 6f, 0f, w - 2f, h.toFloat(), paint)
                } else {
                    paint.color = acrylicTint
                    c.drawRect(0f, 0f, w.toFloat(), 12f, paint)
                    c.drawRect(0f, h - 12f, w.toFloat(), h.toFloat(), paint)
                    paint.color = trayColor
                    c.drawRect(6f, 12f, w - 6f, h - 12f, paint)
                    // Serrated horizontal acrylic teeth ridges
                    paint.color = 0xFF4C576A.toInt()
                    var x = 18
                    while (x < w - 20) {
                        c.drawRect(x.toFloat(), 14f, (x + 5).toFloat(), h - 14f, paint)
                        x += 12
                    }
                    // Hinge tabs near left side
                    paint.color = acrylicTint
                    c.drawRect(12f, 10f, 44f, h - 10f, paint)
                    paint.color = 0x8AFFFFFF.toInt()
                    c.drawRect(0f, 2f, w.toFloat(), 5f, paint)
                    c.drawRect(0f, h - 5f, w.toFloat(), h - 2f, paint)
                }
            }

            BoxCaseMaterial.UMD_CASE -> {
                val clearShell = 0xFFD5E1ED.toInt()
                val cradleWhite = 0xFFF2F5F9.toInt()
                if (isVertical) {
                    paint.color = clearShell
                    c.drawRect(0f, 0f, 15f, h.toFloat(), paint)
                    c.drawRect(w - 15f, 0f, w.toFloat(), h.toFloat(), paint)
                    // Open disc-access window groove
                    paint.color = 0xFF28313D.toInt()
                    c.drawRect(15f, 10f, w - 15f, h - 10f, paint)
                    // Inner white disc cradle rib
                    paint.color = cradleWhite
                    c.drawRect(w * 0.5f - 6f, 24f, w * 0.5f + 6f, h - 24f, paint)
                    paint.color = 0xFF1D242E.toInt()
                    c.drawRoundRect(RectF(14f, h * 0.34f, w - 14f, h * 0.66f), 8f, 12f, paint)
                    paint.color = 0x88FFFFFF.toInt()
                    c.drawRect(3f, 0f, 7f, h.toFloat(), paint)
                    c.drawRect(w - 7f, 0f, w - 3f, h.toFloat(), paint)
                } else {
                    paint.color = clearShell
                    c.drawRect(0f, 0f, w.toFloat(), 14f, paint)
                    c.drawRect(0f, h - 14f, w.toFloat(), h.toFloat(), paint)
                    paint.color = 0xFF28313D.toInt()
                    c.drawRect(8f, 14f, w - 8f, h - 14f, paint)
                    paint.color = cradleWhite
                    c.drawRect(24f, h * 0.5f - 5f, w - 24f, h * 0.5f + 5f, paint)
                    paint.color = 0x82FFFFFF.toInt()
                    c.drawRect(0f, 2.5f, w.toFloat(), 5.5f, paint)
                    c.drawRect(0f, h - 5.5f, w.toFloat(), h - 2.5f, paint)
                }
            }

            BoxCaseMaterial.CLAMSHELL,
            BoxCaseMaterial.SNAP_LOCK,
            BoxCaseMaterial.LONGBOX_PLASTIC -> {
                val lipColor = 0xFF242830.toInt()
                val deepCavity = 0xFF0A0C10.toInt()
                if (isVertical) {
                    // Thick grained black clamshell lips
                    paint.color = lipColor
                    c.drawRect(0f, 0f, 16f, h.toFloat(), paint)
                    c.drawRect(w - 16f, 0f, w.toFloat(), h.toFloat(), paint)
                    // Subtle pebble grain dots along lips
                    paint.color = 0x1AFFFFFF
                    var gy = 6
                    while (gy < h) {
                        c.drawRect(4f, gy.toFloat(), 8f, gy + 2f, paint)
                        c.drawRect(w - 8f, (gy + 3).toFloat(), w - 4f, gy + 5f, paint)
                        gy += 9
                    }
                    paint.color = deepCavity
                    c.drawRect(16f, 0f, w - 16f, h.toFloat(), paint)
                    // Overlapping snap-lock clasp tab across vertical center
                    paint.color = 0xFF2C313B.toInt()
                    c.drawRoundRect(RectF(6f, h * 0.35f, w - 6f, h * 0.65f), 6f, 8f, paint)
                    paint.color = 0xFF12151B.toInt()
                    c.drawRect(10f, h * 0.38f, w - 10f, h * 0.62f, paint)
                    paint.color = 0x26FFFFFF
                    c.drawRect(8f, h * 0.35f, w - 8f, h * 0.35f + 2f, paint)
                    c.drawRect(8f, h * 0.65f - 2f, w - 8f, h * 0.65f, paint)
                } else {
                    paint.color = lipColor
                    c.drawRect(0f, 0f, w.toFloat(), 15f, paint)
                    c.drawRect(0f, h - 15f, w.toFloat(), h.toFloat(), paint)
                    paint.color = deepCavity
                    c.drawRect(0f, 15f, w.toFloat(), h - 15f, paint)
                    paint.color = 0xFF2F3540.toInt()
                    c.drawRect(0f, h * 0.5f - 2f, w.toFloat(), h * 0.5f + 2f, paint)
                    paint.color = 0x1EFFFFFF
                    c.drawRect(0f, 2f, w.toFloat(), 4f, paint)
                }
            }

            BoxCaseMaterial.CARDBOARD,
            BoxCaseMaterial.LONGBOX_CARDBOARD -> {
                val kraftBase = 0xFF8C8478.toInt()
                val creaseDark = 0xFF3E3830.toInt()
                val fiberHighlight = 0x28FFFFFF
                c.drawColor(kraftBase)
                if (isVertical) {
                    // Glued overlapping paperboard side-seam step
                    paint.color = mixColor(kraftBase, 0xFF2C2721.toInt(), 0.25f)
                    c.drawRect(w * 0.5f, 0f, w.toFloat(), h.toFloat(), paint)
                    // Seam step line + paperboard crease
                    paint.color = creaseDark
                    c.drawRect(w * 0.5f - 1.5f, 0f, w * 0.5f + 1.5f, h.toFloat(), paint)
                    c.drawRect(2f, 0f, 4f, h.toFloat(), paint)
                    c.drawRect(w - 4f, 0f, w - 2f, h.toFloat(), paint)
                    // Folded corner tuck edges
                    paint.color = shadeColor(kraftBase, 0.72f)
                    c.drawRect(4f, 0f, w - 4f, 14f, paint)
                    c.drawRect(4f, h - 14f, w - 4f, h.toFloat(), paint)
                    paint.color = fiberHighlight
                    var fy = 8
                    while (fy < h) {
                        c.drawLine(0f, fy.toFloat(), w.toFloat(), fy + 3f, paint)
                        fy += 18
                    }
                } else {
                    // Die-cut folded paperboard tuck-flap & side dust-flap seams
                    paint.color = creaseDark
                    c.drawRect(0f, 3f, w.toFloat(), 5.5f, paint)
                    c.drawRect(0f, h - 5.5f, w.toFloat(), h - 3f, paint)
                    // Dust-flap seam steps near both left and right ends
                    paint.color = mixColor(kraftBase, 0xFF2C2721.toInt(), 0.30f)
                    c.drawRect(0f, 6f, 32f, h - 6f, paint)
                    c.drawRect(w - 32f, 6f, w.toFloat(), h - 6f, paint)
                    paint.color = creaseDark
                    c.drawRect(32f, 6f, 35f, h - 6f, paint)
                    c.drawRect(w - 35f, 6f, w - 32f, h - 6f, paint)
                    // Tuck-flap thumb cutout slit along center
                    c.drawRoundRect(RectF(w * 0.43f, h * 0.25f, w * 0.57f, h * 0.40f), 6f, 4f, paint)
                    paint.color = fiberHighlight
                    c.drawRect(0f, 1f, w.toFloat(), 3f, paint)
                }
            }
        }
        return bmp
    }
}

/**
 * Draws a true 6-sided physical retail game box using pre-allocated `Matrix.setPolyToPoly`
 * homographies sharing identical projected 2D vertices (`0.0px` seam gap, zero per-frame allocations).
 */
@Composable
fun PhysicalBox3DCanvas(
    item: ReelCardItem,
    spec: PhysicalBoxSpec,
    boxWidthPx: Float,
    boxHeightPx: Float,
    yawDeg: Float,
    pitchDeg: Float,
    cameraDistPx: Float,
    hintAlpha: Float = 0f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Synchronously seed from Coil MemoryCache on Frame 0 so slight Right-Stick nudges never flash placeholders.
    var frontBmp by remember(item.imageUrl) { mutableStateOf(peekCachedSoftwareBitmap(context, item.imageUrl)) }
    var backBmp by remember(item.backArtUrl) { mutableStateOf(peekCachedSoftwareBitmap(context, item.backArtUrl)) }
    var spineBmp by remember(item.spineArtUrl) { mutableStateOf(peekCachedSoftwareBitmap(context, item.spineArtUrl)) }
    var screenshotBmp by remember(item.screenshotUrl) { mutableStateOf(peekCachedSoftwareBitmap(context, item.screenshotUrl)) }

    val needBackTexture = abs(PhysicalBox3DMath.wrap180(yawDeg)) > 20f
    val needSpineTexture = abs(PhysicalBox3DMath.wrap180(yawDeg)) > 4f
    var backRequested by remember(item.id) { mutableStateOf(false) }
    var spineRequested by remember(item.id) { mutableStateOf(false) }
    if (needBackTexture && !backRequested) backRequested = true
    if (needSpineTexture && !spineRequested) spineRequested = true

    var frontLoadCompleted by remember(item.imageUrl) {
        mutableStateOf(frontBmp != null || item.imageUrl.isNullOrBlank())
    }

    LaunchedEffect(item.imageUrl) {
        if (frontBmp == null) {
            frontBmp = loadSoftwareBitmap(context, item.imageUrl, 768, 768)
        }
        frontLoadCompleted = true
    }
    LaunchedEffect(item.backArtUrl, backRequested) {
        if (backRequested && backBmp == null && !item.backArtUrl.isNullOrBlank()) {
            backBmp = loadSoftwareBitmap(context, item.backArtUrl, 768, 768)
        }
    }
    LaunchedEffect(item.spineArtUrl, spineRequested) {
        if (spineRequested && spineBmp == null && !item.spineArtUrl.isNullOrBlank()) {
            spineBmp = loadSoftwareBitmap(context, item.spineArtUrl, 384, 384)
        }
    }
    LaunchedEffect(item.screenshotUrl, item.backArtUrl, backRequested) {
        if (backRequested && item.backArtUrl.isNullOrBlank() && screenshotBmp == null) {
            screenshotBmp = loadSoftwareBitmap(context, item.screenshotUrl, 512, 340)
        }
    }

    // Lazily allocate procedural fallbacks only when their face is visible and real art is absent/failed,
    // and explicitly recycle them on item change or dispose to prevent unmanaged native heap growth.
    val fallbackFront = remember(item.id, item.title, frontBmp == null, frontLoadCompleted, item.imageUrl) {
        if (frontBmp == null && frontLoadCompleted) {
            buildProceduralFrontBitmap(
                item,
                320,
                (320f / spec.aspectRatio.coerceIn(0.55f, 1.65f)).roundToInt().coerceIn(220, 480)
            ).also { PinpointTelemetry.adjustPhysicalBoxBitmaps(+1) }
        } else {
            null
        }
    }
    DisposableEffect(fallbackFront) {
        onDispose {
            if (fallbackFront != null && !fallbackFront.isRecycled) {
                fallbackFront.recycle()
                PinpointTelemetry.adjustPhysicalBoxBitmaps(-1)
            }
        }
    }

    val proceduralBack = remember(item.id, item.title, item.description, screenshotBmp, backRequested, backBmp == null) {
        if (backRequested && backBmp == null) {
            buildProceduralBackBitmap(
                item = item,
                screenshotBmp = screenshotBmp,
                w = 480,
                h = (480f / spec.aspectRatio.coerceIn(0.55f, 1.65f)).roundToInt().coerceIn(300, 680)
            ).also { PinpointTelemetry.adjustPhysicalBoxBitmaps(+1) }
        } else {
            null
        }
    }
    DisposableEffect(proceduralBack) {
        onDispose {
            if (proceduralBack != null && !proceduralBack.isRecycled) {
                proceduralBack.recycle()
                PinpointTelemetry.adjustPhysicalBoxBitmaps(-1)
            }
        }
    }

    val proceduralSpine = remember(item.id, item.title, spineRequested, spineBmp == null) {
        if (spineRequested && spineBmp == null) {
            buildProceduralSpineBitmap(item, 88, 512).also { PinpointTelemetry.adjustPhysicalBoxBitmaps(+1) }
        } else {
            null
        }
    }
    DisposableEffect(proceduralSpine) {
        onDispose {
            if (proceduralSpine != null && !proceduralSpine.isRecycled) {
                proceduralSpine.recycle()
                PinpointTelemetry.adjustPhysicalBoxBitmaps(-1)
            }
        }
    }

    // Cache realistic material-authentic edge bitmaps once per console/material/face.
    val rightEdgeBmp = remember(item.consoleId, spec.consoleId, spec.material) {
        PhysicalCaseEdgeTextureFactory.getOrCreate(item.consoleId ?: spec.consoleId, spec.material, PhysicalBox3DMath.BoxFace.RIGHT_EDGE)
    }
    val topEdgeBmp = remember(item.consoleId, spec.consoleId, spec.material) {
        PhysicalCaseEdgeTextureFactory.getOrCreate(item.consoleId ?: spec.consoleId, spec.material, PhysicalBox3DMath.BoxFace.TOP_EDGE)
    }
    val bottomEdgeBmp = remember(item.consoleId, spec.consoleId, spec.material) {
        PhysicalCaseEdgeTextureFactory.getOrCreate(item.consoleId ?: spec.consoleId, spec.material, PhysicalBox3DMath.BoxFace.BOTTOM_EDGE)
    }

    val polyMatrix = remember { Matrix() }
    val bmpPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val lipHighlightPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val vertsXY = remember { FloatArray(16) }
    val vertsZ = remember { FloatArray(8) }
    val src8 = remember { FloatArray(8) }
    val dst8 = remember { FloatArray(8) }
    val sleeveDst8 = remember { FloatArray(8) }
    val faceOrder = remember { ArrayList<PhysicalBox3DMath.BoxFace>(6) }
    val faceAvgZ = remember { FloatArray(6) }
    val faceShade = remember { FloatArray(6) }
    val quadPath = remember { android.graphics.Path() }
    val srcRect = remember { Rect() }

    val hasPlasticLip = remember(spec.material) { ConsolePhysicalCatalog.hasOuterPlasticCaseLip(spec.material) }
    val plasticShellColor: Int = remember(item.consoleId, spec.consoleId, spec.material) {
        ConsolePhysicalCatalog.authenticCasePlasticArgb(item.consoleId ?: spec.consoleId, spec.material)
    }
    val depthPx = (boxHeightPx * spec.depthToHeightRatio).coerceIn(10f, boxHeightPx * 0.28f)
    val cosY = cos(yawDeg * PI / 180.0).toFloat()
    val sinY = sin(yawDeg * PI / 180.0).toFloat()
    val cosP = cos(pitchDeg * PI / 180.0).toFloat()
    val sinP = sin(pitchDeg * PI / 180.0).toFloat()

    // Bilinear interpolation helper mapping a sleeve inset rectangle inside a projected quad
    fun insetQuad(base8: FloatArray, out8: FloatArray, u0: Float, v0: Float, u1: Float, v1: Float) {
        fun lerpX(u: Float, v: Float): Float {
            val top = base8[0] + (base8[2] - base8[0]) * u
            val bot = base8[6] + (base8[4] - base8[6]) * u
            return top + (bot - top) * v
        }
        fun lerpY(u: Float, v: Float): Float {
            val top = base8[1] + (base8[3] - base8[1]) * u
            val bot = base8[7] + (base8[5] - base8[7]) * u
            return top + (bot - top) * v
        }
        out8[0] = lerpX(u0, v0); out8[1] = lerpY(u0, v0)
        out8[2] = lerpX(u1, v0); out8[3] = lerpY(u1, v0)
        out8[4] = lerpX(u1, v1); out8[5] = lerpY(u1, v1)
        out8[6] = lerpX(u0, v1); out8[7] = lerpY(u0, v1)
    }

    Box(modifier = modifier) {
        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            PhysicalBox3DMath.projectVertices(
                width = boxWidthPx,
                height = boxHeightPx,
                depth = depthPx,
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                cameraDist = cameraDistPx,
                centerX = cx,
                centerY = cy,
                outXY = vertsXY,
                outZ = vertsZ
            )

            faceOrder.clear()
            for (face in PhysicalBox3DMath.BoxFace.entries) {
                val x0 = vertsXY[face.v0 * 2]
                val y0 = vertsXY[face.v0 * 2 + 1]
                val x1 = vertsXY[face.v1 * 2]
                val y1 = vertsXY[face.v1 * 2 + 1]
                val x2 = vertsXY[face.v2 * 2]
                val y2 = vertsXY[face.v2 * 2 + 1]
                val cross = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
                if (cross <= 0.01f) continue
                val ord = face.ordinal
                faceAvgZ[ord] = (vertsZ[face.v0] + vertsZ[face.v1] + vertsZ[face.v2] + vertsZ[face.v3]) * 0.25f
                faceShade[ord] = PhysicalBox3DMath.computeFaceLight(face, cosY, sinY, cosP, sinP)
                faceOrder.add(face)
            }
            for (i in 1 until faceOrder.size) {
                val cur = faceOrder[i]
                val curZ = faceAvgZ[cur.ordinal]
                var j = i - 1
                while (j >= 0 && faceAvgZ[faceOrder[j].ordinal] > curZ) {
                    faceOrder[j + 1] = faceOrder[j]
                    j--
                }
                faceOrder[j + 1] = cur
            }

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                for (i in 0 until faceOrder.size) {
                    val face = faceOrder[i]
                    val light = faceShade[face.ordinal]
                    dst8[0] = vertsXY[face.v0 * 2]
                    dst8[1] = vertsXY[face.v0 * 2 + 1]
                    dst8[2] = vertsXY[face.v1 * 2]
                    dst8[3] = vertsXY[face.v1 * 2 + 1]
                    dst8[4] = vertsXY[face.v2 * 2]
                    dst8[5] = vertsXY[face.v2 * 2 + 1]
                    dst8[6] = vertsXY[face.v3 * 2]
                    dst8[7] = vertsXY[face.v3 * 2 + 1]

                    val drawBmp: Bitmap? = when (face) {
                        PhysicalBox3DMath.BoxFace.FRONT -> frontBmp ?: fallbackFront
                        PhysicalBox3DMath.BoxFace.BACK -> backBmp ?: proceduralBack
                        PhysicalBox3DMath.BoxFace.LEFT_SPINE -> spineBmp ?: proceduralSpine
                        PhysicalBox3DMath.BoxFace.RIGHT_EDGE -> rightEdgeBmp
                        PhysicalBox3DMath.BoxFace.TOP_EDGE -> topEdgeBmp
                        PhysicalBox3DMath.BoxFace.BOTTOM_EDGE -> bottomEdgeBmp
                    }

                    val isFrontOrBack = face == PhysicalBox3DMath.BoxFace.FRONT ||
                        face == PhysicalBox3DMath.BoxFace.BACK

                    if (isFrontOrBack && hasPlasticLip) {
                        // Draw authentic outer console-colored plastic shell framing the recessed sleeve
                        val r = (AndroidColor.red(plasticShellColor) * light).toInt().coerceIn(0, 255)
                        val g = (AndroidColor.green(plasticShellColor) * light).toInt().coerceIn(0, 255)
                        val b = (AndroidColor.blue(plasticShellColor) * light).toInt().coerceIn(0, 255)
                        fillPaint.color = AndroidColor.rgb(r, g, b)
                        quadPath.rewind()
                        quadPath.moveTo(dst8[0], dst8[1]); quadPath.lineTo(dst8[2], dst8[3])
                        quadPath.lineTo(dst8[4], dst8[5]); quadPath.lineTo(dst8[6], dst8[7]); quadPath.close()
                        nc.drawPath(quadPath, fillPaint)

                        // Top/bottom/opening-side molded plastic lip inset (hinge side stays flush!)
                        val u0 = if (face == PhysicalBox3DMath.BoxFace.BACK) 0.022f else 0.0f
                        val u1 = if (face == PhysicalBox3DMath.BoxFace.FRONT) 0.978f else 1.0f
                        val v0 = 0.017f
                        val v1 = 0.983f
                        insetQuad(dst8, sleeveDst8, u0, v0, u1, v1)

                        // Subtle inner specular plastic edge sheen
                        lipHighlightPaint.color = when (spec.material) {
                            BoxCaseMaterial.JEWEL_CASE,
                            BoxCaseMaterial.UMD_CASE -> 0x48FFFFFF
                            else -> 0x1EFFFFFF
                        }
                        quadPath.rewind()
                        quadPath.moveTo(dst8[0], dst8[1]); quadPath.lineTo(dst8[2], dst8[3])
                        quadPath.lineTo(sleeveDst8[2], sleeveDst8[3]); quadPath.lineTo(sleeveDst8[0], sleeveDst8[1])
                        quadPath.close()
                        nc.drawPath(quadPath, lipHighlightPaint)

                        if (drawBmp != null && !drawBmp.isRecycled) {
                            val bw = drawBmp.width.toFloat()
                            val bh = drawBmp.height.toFloat()
                            src8[0] = 0f; src8[1] = 0f
                            src8[2] = bw; src8[3] = 0f
                            src8[4] = bw; src8[5] = bh
                            src8[6] = 0f; src8[7] = bh
                            if (polyMatrix.setPolyToPoly(src8, 0, sleeveDst8, 0, 4)) {
                                nc.drawBitmap(drawBmp, polyMatrix, bmpPaint)
                                val shadeDark = (1f - light).coerceIn(0f, 0.56f)
                                if (shadeDark > 0.02f) {
                                    fillPaint.color = AndroidColor.argb((shadeDark * 255f).toInt(), 0, 0, 0)
                                    quadPath.rewind()
                                    quadPath.moveTo(sleeveDst8[0], sleeveDst8[1])
                                    quadPath.lineTo(sleeveDst8[2], sleeveDst8[3])
                                    quadPath.lineTo(sleeveDst8[4], sleeveDst8[5])
                                    quadPath.lineTo(sleeveDst8[6], sleeveDst8[7])
                                    quadPath.close()
                                    nc.drawPath(quadPath, fillPaint)
                                }
                            }
                        }
                    } else if (drawBmp != null && !drawBmp.isRecycled) {
                        val bw = drawBmp.width.toFloat()
                        val bh = drawBmp.height.toFloat()
                        src8[0] = 0f; src8[1] = 0f
                        src8[2] = bw; src8[3] = 0f
                        src8[4] = bw; src8[5] = bh
                        src8[6] = 0f; src8[7] = bh
                        if (polyMatrix.setPolyToPoly(src8, 0, dst8, 0, 4)) {
                            srcRect.set(0, 0, drawBmp.width, drawBmp.height)
                            nc.drawBitmap(drawBmp, polyMatrix, bmpPaint)
                            val shadeDark = (1f - light).coerceIn(0f, 0.56f)
                            if (shadeDark > 0.02f) {
                                fillPaint.color = AndroidColor.argb((shadeDark * 255f).toInt(), 0, 0, 0)
                                quadPath.rewind()
                                quadPath.moveTo(dst8[0], dst8[1]); quadPath.lineTo(dst8[2], dst8[3])
                                quadPath.lineTo(dst8[4], dst8[5]); quadPath.lineTo(dst8[6], dst8[7]); quadPath.close()
                                nc.drawPath(quadPath, fillPaint)
                            }
                        }
                    } else {
                        val r = (AndroidColor.red(plasticShellColor) * light).toInt().coerceIn(0, 255)
                        val g = (AndroidColor.green(plasticShellColor) * light).toInt().coerceIn(0, 255)
                        val b = (AndroidColor.blue(plasticShellColor) * light).toInt().coerceIn(0, 255)
                        fillPaint.color = AndroidColor.rgb(r, g, b)
                        quadPath.rewind()
                        quadPath.moveTo(dst8[0], dst8[1]); quadPath.lineTo(dst8[2], dst8[3])
                        quadPath.lineTo(dst8[4], dst8[5]); quadPath.lineTo(dst8[6], dst8[7]); quadPath.close()
                        nc.drawPath(quadPath, fillPaint)
                    }
                }
            }
        }

        if (hintAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .graphicsLayer { alpha = hintAlpha.coerceIn(0f, 1f) }
                    .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(10.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "R-Stick Rotate • LT/RT Zoom • R3 / B Reset",
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.92f)
                )
            }
        }
    }
}
