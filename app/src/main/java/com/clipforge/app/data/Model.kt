package com.clipforge.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().take(10)

const val MIN_MS = 200L

enum class ClipKind { VIDEO, IMAGE }
enum class OverlayType { TEXT, STICKER }

data class MainClip(
    val id: String = newId(),
    val uri: String,
    val kind: ClipKind,
    val name: String,
    val srcDurationMs: Long,
    val width: Int,
    val height: Int,
    val hasAudio: Boolean,
    val inMs: Long = 0,
    val outMs: Long = srcDurationMs,
    val imageDurMs: Long = 3000,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val filter: String = "none",
    val brightness: Float = 0f,   // -0.5 .. 0.5
    val contrast: Float = 0f,     // -0.5 .. 0.5
    val saturation: Float = 0f,   // -1 .. 1
    val fill: String = "fit",     // fit | fill
    val transition: String = "none",
    val transDurMs: Long = 600,
) {
    val durationMs: Long
        get() = if (kind == ClipKind.IMAGE) imageDurMs.coerceAtLeast(MIN_MS)
        else ((outMs - inMs) / speed).toLong().coerceAtLeast(MIN_MS)
}

data class OverlayItem(
    val id: String = newId(),
    val type: OverlayType,
    val text: String = "",
    val emoji: String = "",
    val startMs: Long = 0,
    val durMs: Long = 3000,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val size: Float = 80f,            // text px at a 1080 short side
    val color: Int = 0xFFFFFFFF.toInt(),
    val bold: Boolean = true,
    val outline: Boolean = true,
    val outlineColor: Int = 0xFF000000.toInt(),
    val box: Boolean = false,
    val boxColor: Int = 0xB0000000.toInt(),
    val animIn: String = "fade",
    val animOut: String = "fade",
    val animDurMs: Long = 400,
) {
    val endMs get() = startMs + durMs
}

data class MusicTrack(
    val uri: String,
    val name: String,
    val srcDurationMs: Long,
    val inMs: Long = 0,
    val volume: Float = 0.8f,
    val fadeInMs: Long = 0,
    val fadeOutMs: Long = 1000,
)

data class Project(
    val id: String = newId(),
    val name: String = "",
    val aspect: String = "9:16",
    val clips: List<MainClip> = emptyList(),
    val overlays: List<OverlayItem> = emptyList(),
    val music: MusicTrack? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val totalMs: Long get() = clips.sumOf { it.durationMs }

    fun clipStartMs(index: Int): Long = clips.take(index).sumOf { it.durationMs }

    fun clipIndexAt(ms: Long): Int {
        var acc = 0L
        clips.forEachIndexed { i, c ->
            if (ms < acc + c.durationMs) return i
            acc += c.durationMs
        }
        return clips.lastIndex
    }
}

val ASPECTS = listOf("9:16", "16:9", "1:1", "4:5")

fun aspectRatio(aspect: String): Float {
    val (a, b) = aspect.split(":").map { it.toFloat() }
    return a / b
}

/** Output size with the given short side (always even). */
fun canvasSize(aspect: String, shortSide: Int): Pair<Int, Int> {
    val (a, b) = aspect.split(":").map { it.toFloat() }
    fun even(v: Float) = (Math.round(v / 2f) * 2)
    return if (a <= b) Pair(even(shortSide.toFloat()), even(shortSide * b / a))
    else Pair(even(shortSide * a / b), even(shortSide.toFloat()))
}

// ------------------------------------------------------------------ JSON
object ProjectJson {
    fun toJson(p: Project): JSONObject = JSONObject().apply {
        put("version", 1)
        put("id", p.id); put("name", p.name); put("aspect", p.aspect); put("updatedAt", p.updatedAt)
        put("clips", JSONArray().apply { p.clips.forEach { put(clip(it)) } })
        put("overlays", JSONArray().apply { p.overlays.forEach { put(overlay(it)) } })
        p.music?.let { m ->
            put("music", JSONObject().apply {
                put("uri", m.uri); put("name", m.name); put("srcDurationMs", m.srcDurationMs)
                put("inMs", m.inMs); put("volume", m.volume.toDouble())
                put("fadeInMs", m.fadeInMs); put("fadeOutMs", m.fadeOutMs)
            })
        }
    }

    private fun clip(c: MainClip) = JSONObject().apply {
        put("id", c.id); put("uri", c.uri); put("kind", c.kind.name); put("name", c.name)
        put("srcDurationMs", c.srcDurationMs); put("width", c.width); put("height", c.height)
        put("hasAudio", c.hasAudio); put("inMs", c.inMs); put("outMs", c.outMs); put("imageDurMs", c.imageDurMs)
        put("speed", c.speed.toDouble()); put("volume", c.volume.toDouble()); put("filter", c.filter)
        put("brightness", c.brightness.toDouble()); put("contrast", c.contrast.toDouble())
        put("saturation", c.saturation.toDouble()); put("fill", c.fill)
        put("transition", c.transition); put("transDurMs", c.transDurMs)
    }

    private fun overlay(o: OverlayItem) = JSONObject().apply {
        put("id", o.id); put("type", o.type.name); put("text", o.text); put("emoji", o.emoji)
        put("startMs", o.startMs); put("durMs", o.durMs); put("x", o.x.toDouble()); put("y", o.y.toDouble())
        put("scale", o.scale.toDouble()); put("rotation", o.rotation.toDouble()); put("size", o.size.toDouble())
        put("color", o.color); put("bold", o.bold); put("outline", o.outline); put("outlineColor", o.outlineColor)
        put("box", o.box); put("boxColor", o.boxColor); put("animIn", o.animIn); put("animOut", o.animOut)
        put("animDurMs", o.animDurMs)
    }

    fun fromJson(j: JSONObject): Project {
        val clips = mutableListOf<MainClip>()
        j.optJSONArray("clips")?.let { a ->
            for (i in 0 until a.length()) {
                val c = a.getJSONObject(i)
                clips += MainClip(
                    id = c.getString("id"), uri = c.getString("uri"), kind = ClipKind.valueOf(c.getString("kind")),
                    name = c.optString("name"), srcDurationMs = c.getLong("srcDurationMs"),
                    width = c.optInt("width"), height = c.optInt("height"), hasAudio = c.optBoolean("hasAudio"),
                    inMs = c.optLong("inMs"), outMs = c.optLong("outMs"), imageDurMs = c.optLong("imageDurMs", 3000),
                    speed = c.optDouble("speed", 1.0).toFloat(), volume = c.optDouble("volume", 1.0).toFloat(),
                    filter = c.optString("filter", "none"), brightness = c.optDouble("brightness", 0.0).toFloat(),
                    contrast = c.optDouble("contrast", 0.0).toFloat(), saturation = c.optDouble("saturation", 0.0).toFloat(),
                    fill = c.optString("fill", "fit"), transition = c.optString("transition", "none"),
                    transDurMs = c.optLong("transDurMs", 600),
                )
            }
        }
        val overlays = mutableListOf<OverlayItem>()
        j.optJSONArray("overlays")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                overlays += OverlayItem(
                    id = o.getString("id"), type = OverlayType.valueOf(o.getString("type")),
                    text = o.optString("text"), emoji = o.optString("emoji"), startMs = o.optLong("startMs"),
                    durMs = o.optLong("durMs", 3000), x = o.optDouble("x", .5).toFloat(), y = o.optDouble("y", .5).toFloat(),
                    scale = o.optDouble("scale", 1.0).toFloat(), rotation = o.optDouble("rotation", 0.0).toFloat(),
                    size = o.optDouble("size", 80.0).toFloat(), color = o.optInt("color", -1), bold = o.optBoolean("bold", true),
                    outline = o.optBoolean("outline"), outlineColor = o.optInt("outlineColor", 0xFF000000.toInt()),
                    box = o.optBoolean("box"), boxColor = o.optInt("boxColor", 0xB0000000.toInt()),
                    animIn = o.optString("animIn", "fade"), animOut = o.optString("animOut", "fade"),
                    animDurMs = o.optLong("animDurMs", 400),
                )
            }
        }
        val music = j.optJSONObject("music")?.let { m ->
            MusicTrack(
                uri = m.getString("uri"), name = m.optString("name"), srcDurationMs = m.getLong("srcDurationMs"),
                inMs = m.optLong("inMs"), volume = m.optDouble("volume", 0.8).toFloat(),
                fadeInMs = m.optLong("fadeInMs"), fadeOutMs = m.optLong("fadeOutMs", 1000),
            )
        }
        return Project(
            id = j.getString("id"), name = j.optString("name"), aspect = j.optString("aspect", "9:16"),
            clips = clips, overlays = overlays, music = music, updatedAt = j.optLong("updatedAt"),
        )
    }
}

/** Text style presets (same as the desktop app). */
val TEXT_PRESETS: Map<String, (OverlayItem) -> OverlayItem> = linkedMapOf(
    "title" to { o: OverlayItem -> o.copy(size = 84f, color = 0xFFFFFFFF.toInt(), bold = true, outline = true, outlineColor = 0xFF000000.toInt(), box = false) },
    "subtitle" to { o: OverlayItem -> o.copy(size = 54f, color = 0xFFFFFFFF.toInt(), bold = false, outline = false, box = true, boxColor = 0xB0000000.toInt()) },
    "neon" to { o: OverlayItem -> o.copy(size = 80f, color = 0xFF22D3EE.toInt(), bold = true, outline = true, outlineColor = 0xFF0B3B4A.toInt(), box = false) },
    "yellow" to { o: OverlayItem -> o.copy(size = 76f, color = 0xFFFFE14D.toInt(), bold = true, outline = true, outlineColor = 0xFF000000.toInt(), box = false) },
    "boxed" to { o: OverlayItem -> o.copy(size = 64f, color = 0xFF111111.toInt(), bold = true, outline = false, box = true, boxColor = 0xFFFFFFFF.toInt()) },
    "red" to { o: OverlayItem -> o.copy(size = 66f, color = 0xFFFFFFFF.toInt(), bold = true, outline = false, box = true, boxColor = 0xFFE11D48.toInt()) },
)
