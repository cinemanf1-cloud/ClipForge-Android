package com.clipforge.app.media

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.RgbMatrix
import com.clipforge.app.data.MainClip
import com.clipforge.app.data.OverlayItem
import java.nio.ByteBuffer
import java.nio.ByteOrder

// ------------------------------------------------------------------ colour

/** Row-major 4x4 colour matrix helper. */
class Mat4(val m: FloatArray = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) {
    operator fun times(o: Mat4): Mat4 {
        val r = FloatArray(16)
        for (i in 0 until 4) for (j in 0 until 4) {
            var s = 0f
            for (k in 0 until 4) s += m[i * 4 + k] * o.m[k * 4 + j]
            r[i * 4 + j] = s
        }
        return Mat4(r)
    }

    /** Column-major copy, as Media3 expects. */
    fun toColumnMajor(): FloatArray = FloatArray(16) { idx -> m[(idx % 4) * 4 + idx / 4] }

    companion object {
        fun scaleOffset(sr: Float, sg: Float, sb: Float, or: Float = 0f, og: Float = 0f, ob: Float = 0f) = Mat4(
            floatArrayOf(sr, 0f, 0f, or, 0f, sg, 0f, og, 0f, 0f, sb, ob, 0f, 0f, 0f, 1f)
        )

        fun saturation(s: Float): Mat4 {
            val lr = 0.2126f; val lg = 0.7152f; val lb = 0.0722f
            val i = 1 - s
            return Mat4(floatArrayOf(
                i * lr + s, i * lg, i * lb, 0f,
                i * lr, i * lg + s, i * lb, 0f,
                i * lr, i * lg, i * lb + s, 0f,
                0f, 0f, 0f, 1f,
            ))
        }

        fun contrast(c: Float): Mat4 {
            val f = (1 + c) / (1.0001f - c)
            val o = (1 - f) / 2
            return scaleOffset(f, f, f, o, o, o)
        }

        fun rows3(a: FloatArray) = Mat4(floatArrayOf(
            a[0], a[1], a[2], 0f, a[3], a[4], a[5], 0f, a[6], a[7], a[8], 0f, 0f, 0f, 0f, 1f,
        ))
    }
}

fun presetMatrix(name: String): Mat4 = when (name) {
    "bw" -> Mat4.saturation(0f)
    "warm" -> Mat4.scaleOffset(1.08f, 1.0f, 0.86f, 0.02f, 0.01f, 0f)
    "cool" -> Mat4.scaleOffset(0.9f, 1.0f, 1.12f, 0f, 0f, 0.02f)
    "vivid" -> Mat4.contrast(0.08f) * Mat4.saturation(1.45f)
    "sepia" -> Mat4.rows3(floatArrayOf(.393f, .769f, .189f, .349f, .686f, .168f, .272f, .534f, .131f))
    "vintage" -> Mat4.scaleOffset(0.9f, 0.88f, 0.8f, 0.06f, 0.05f, 0.04f) *
        Mat4.rows3(floatArrayOf(.7f + .3f * .393f, .3f * .769f, .3f * .189f, .3f * .349f, .7f + .3f * .686f, .3f * .168f,
            .3f * .272f, .3f * .534f, .7f + .3f * .131f))
    "film" -> Mat4.scaleOffset(1f, 1f, 1f, 0f, 0.005f, 0.03f) * Mat4.contrast(0.15f) * Mat4.saturation(0.85f)
    "fade" -> Mat4.scaleOffset(0.8f, 0.8f, 0.8f, 0.12f, 0.12f, 0.12f) * Mat4.saturation(0.8f)
    "negative" -> Mat4.scaleOffset(-1f, -1f, -1f, 1f, 1f, 1f)
    else -> Mat4()
}

fun clipColorMatrix(c: MainClip): FloatArray? {
    if (c.filter == "none" && c.brightness == 0f && c.contrast == 0f && c.saturation == 0f) return null
    val m = presetMatrix(c.filter) *
        Mat4.contrast(c.contrast) *
        Mat4.scaleOffset(1f, 1f, 1f, c.brightness, c.brightness, c.brightness) *
        Mat4.saturation(1f + c.saturation)
    return m.toColumnMajor()
}

class StaticColorEffect(private val matrix: FloatArray) : RgbMatrix {
    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray = matrix
}

// ------------------------------------------------------------------ transitions

data class Boundary(val atUs: Long, val durUs: Long, val type: String)

private val IDENTITY4 = Mat4().toColumnMajor()

/** Dip-to-black / flash-white around each cut. Uses composition time. */
class TransitionColorEffect(private val bounds: List<Boundary>) : RgbMatrix {
    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray {
        for (b in bounds) {
            if (b.type != "fade_black" && b.type != "fade_white") continue
            val half = b.durUs / 2f
            val dist = kotlin.math.abs(presentationTimeUs - b.atUs).toFloat()
            if (dist < half) {
                val x = dist / half
                val k = x * x * (3 - 2 * x)
                return if (b.type == "fade_black") Mat4.scaleOffset(k, k, k).toColumnMajor()
                else Mat4.scaleOffset(k, k, k, 1 - k, 1 - k, 1 - k).toColumnMajor()
            }
        }
        return IDENTITY4
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int) = false
}

/** Zoom / slide in at the start of a clip. Uses composition time. */
class TransitionMotionEffect(private val bounds: List<Boundary>) : MatrixTransformation {
    override fun getMatrix(presentationTimeUs: Long): Matrix {
        val m = Matrix()
        for (b in bounds) {
            if (presentationTimeUs < b.atUs || presentationTimeUs >= b.atUs + b.durUs) continue
            val p = (presentationTimeUs - b.atUs).toFloat() / b.durUs
            val e = motionEase(p)
            when (b.type) {
                "zoom_in" -> { val s = 1.35f - 0.35f * e; m.setScale(s, s) }
                "zoom_out" -> { val s = 0.7f + 0.3f * e; m.setScale(s, s) }
                "slide_left" -> m.setTranslate(2f * (1 - e), 0f)
                "slide_right" -> m.setTranslate(-2f * (1 - e), 0f)
                "slide_up" -> m.setTranslate(0f, -2f * (1 - e))
            }
            return m
        }
        return m
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int) = false
}

fun motionEase(p: Float): Float {
    val q = 1 - p.coerceIn(0f, 1f)
    return 1 - q * q * q
}

// ------------------------------------------------------------------ overlays

/** A text/sticker bitmap shown only during its time window, with its animation. */
class TimedOverlay(
    private val item: OverlayItem,
    private val bitmap: Bitmap,
    private val frameW: Int,
    private val frameH: Int,
) : BitmapOverlay() {
    override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val tMs = presentationTimeUs / 1000
        if (tMs < item.startMs || tMs >= item.endMs) {
            return OverlaySettings.Builder().setAlphaScale(0f).build()
        }
        val a = animState(item, tMs)
        val cx = item.x + a.dx
        val cy = item.y + a.dy
        val nx = (cx * 2f - 1f).coerceIn(-1f, 1f)
        val ny = (1f - cy * 2f).coerceIn(-1f, 1f)
        return OverlaySettings.Builder()
            .setAlphaScale(a.alpha.coerceIn(0f, 1f))
            .setBackgroundFrameAnchor(nx, ny)
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(a.scale, a.scale)
            .setRotationDegrees(-item.rotation)
            .build()
    }
}

// ------------------------------------------------------------------ audio

class ConstantSpeed(private val speed: Float) : SpeedProvider {
    override fun getSpeed(timeUs: Long): Float = speed
    override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
}

/** Volume with fade-in / fade-out (used for the music track on export). */
class VolumeEnvelopeProcessor(
    private val volume: Float,
    private val fadeInUs: Long,
    private val fadeOutUs: Long,
    private val totalUs: Long,
) : BaseAudioProcessor() {
    private var framePos = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    private fun gain(tUs: Long): Float {
        var g = volume
        if (fadeInUs > 0 && tUs < fadeInUs) g *= tUs.toFloat() / fadeInUs
        if (fadeOutUs > 0 && tUs > totalUs - fadeOutUs) g *= ((totalUs - tUs).toFloat() / fadeOutUs).coerceAtLeast(0f)
        return g
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val fmt = inputAudioFormat
        inputBuffer.order(ByteOrder.nativeOrder())
        val bytesPerSample = if (fmt.encoding == C.ENCODING_PCM_16BIT) 2 else 4
        val frameBytes = bytesPerSample * fmt.channelCount
        val remaining = inputBuffer.remaining()
        val out = replaceOutputBuffer(remaining)
        val frames = remaining / frameBytes
        for (i in 0 until frames) {
            val g = gain(framePos * 1_000_000L / fmt.sampleRate)
            for (ch in 0 until fmt.channelCount) {
                if (bytesPerSample == 2) {
                    val s = inputBuffer.short
                    out.putShort((s * g).toInt().coerceIn(-32768, 32767).toShort())
                } else {
                    out.putFloat(inputBuffer.float * g)
                }
            }
            framePos++
        }
        while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        out.flip()
    }

    override fun onReset() {
        framePos = 0
    }
}
