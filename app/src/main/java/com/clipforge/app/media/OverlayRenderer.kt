package com.clipforge.app.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.clipforge.app.data.OverlayItem
import com.clipforge.app.data.OverlayType
import kotlin.math.ceil
import kotlin.math.max

/**
 * Draws text and sticker layers to bitmaps. The same bitmaps are shown in the preview and
 * burned into the export, so what you see is what you get (Arabic shaping included).
 */
object OverlayRenderer {

    /** Bitmap for an overlay, sized for an output whose short side is [shortSide] pixels. */
    fun render(item: OverlayItem, shortSide: Int): Bitmap =
        if (item.type == OverlayType.TEXT) renderText(item, shortSide) else renderSticker(item, shortSide)

    private fun renderText(o: OverlayItem, shortSide: Int): Bitmap {
        val px = (o.size * shortSide / 1080f * o.scale).coerceAtLeast(6f)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = px
            typeface = Typeface.create(Typeface.DEFAULT, if (o.bold) Typeface.BOLD else Typeface.NORMAL)
            color = o.color
        }
        val text = o.text.ifEmpty { " " }
        val maxW = (shortSide * 3).coerceAtLeast(10)
        val natural = text.split("\n").maxOf { ceil(paint.measureText(it)).toInt() }.coerceIn(1, maxW)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, natural)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(true)
            .build()
        val stroke = if (o.outline) max(1f, px * 0.08f) else 0f
        val padX = if (o.box) px * 0.35f else px * 0.12f
        val padY = if (o.box) px * 0.18f else px * 0.08f
        val w = ceil(layout.width + 2 * padX + 2 * stroke).toInt() + 2
        val h = ceil(layout.height + 2 * padY + 2 * stroke).toInt() + 2
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(2), h.coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (o.box) {
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = o.boxColor }
            c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), px * 0.22f, px * 0.22f, bp)
        }
        c.save()
        c.translate((w - layout.width) / 2f, padY + stroke)
        if (stroke > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke * 2
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = o.outlineColor
            layout.draw(c)
            paint.style = Paint.Style.FILL
            paint.color = o.color
        }
        layout.draw(c)
        c.restore()
        return bmp
    }

    private fun renderSticker(o: OverlayItem, shortSide: Int): Bitmap {
        val size = (shortSide * 0.35f * o.scale).toInt().coerceIn(16, shortSide * 3)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size * 0.8f
            textAlign = Paint.Align.CENTER
        }
        val fm = paint.fontMetrics
        val y = size / 2f - (fm.ascent + fm.descent) / 2f
        c.drawText(o.emoji, size / 2f, y, paint)
        return bmp
    }
}

/** Shared animation maths for preview and export. Returns (dxFrac, dyFrac, alpha, scale). */
data class AnimState(val dx: Float, val dy: Float, val alpha: Float, val scale: Float)

private val SLIDE = mapOf(
    "slide_up" to (0f to 0.18f),
    "slide_down" to (0f to -0.18f),
    "slide_left" to (0.25f to 0f),
    "slide_right" to (-0.25f to 0f),
)

fun animState(o: OverlayItem, tMs: Long): AnimState {
    val d = minOf(o.animDurMs, o.durMs / 2).coerceAtLeast(50).toFloat()
    var dx = 0f
    var dy = 0f
    var alpha = 1f
    var scale = 1f
    if (o.animIn != "none") {
        val p = ((tMs - o.startMs) / d).coerceIn(0f, 1f)
        alpha *= p
        val q = (1 - p) * (1 - p)
        SLIDE[o.animIn]?.let { dx += it.first * q; dy += it.second * q }
        if (o.animIn == "pop") scale *= 0.4f + 0.6f * (1 - q) + 0.12f * kotlin.math.sin(p * Math.PI).toFloat()
    }
    if (o.animOut != "none") {
        val p = ((o.endMs - tMs) / d).coerceIn(0f, 1f)
        alpha *= p
        val q = (1 - p) * (1 - p)
        SLIDE[o.animOut]?.let { dx += it.first * q; dy += it.second * q }
        if (o.animOut == "pop") scale *= 0.4f + 0.6f * (1 - q)
    }
    return AnimState(dx, dy, alpha, scale)
}
