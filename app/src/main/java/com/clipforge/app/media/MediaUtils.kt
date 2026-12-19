package com.clipforge.app.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size

data class MediaInfo(
    val kind: String, // video | image | audio
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val hasAudio: Boolean,
    val name: String,
)

object MediaUtils {
    private val thumbCache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun persist(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
            // Not every provider supports persistable permissions; the file still works this session.
        }
    }

    fun canRead(context: Context, uri: String): Boolean = try {
        context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { true } ?: false
    } catch (_: Exception) {
        false
    }

    fun displayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: "media"
            }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment ?: "media"
    }

    fun probe(context: Context, uri: Uri): MediaInfo? {
        val type = context.contentResolver.getType(uri) ?: ""
        val name = displayName(context, uri)
        val lower = name.lowercase()
        val isImage = type.startsWith("image/") ||
            listOf(".jpg", ".jpeg", ".png", ".webp", ".heic", ".bmp", ".gif").any { lower.endsWith(it) }
        if (isImage) {
            return try {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                MediaInfo("image", 0, opts.outWidth, opts.outHeight, false, name)
            } catch (_: Exception) {
                null
            }
        }
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val hasVideo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val hasAudio = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            when {
                dur <= 0 -> null
                hasVideo -> MediaInfo("video", dur, w, h, hasAudio, name)
                hasAudio -> MediaInfo("audio", dur, 0, 0, true, name)
                else -> null
            }
        } catch (_: Exception) {
            null
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }

    /** Small frame for the timeline / library. Call from a background thread. */
    fun thumbnail(context: Context, uri: String, isImage: Boolean, timeMs: Long, heightPx: Int = 160): Bitmap? {
        val key = "$uri@$timeMs@$heightPx"
        thumbCache.get(key)?.let { return it }
        val bmp = try {
            if (isImage) {
                val src = ImageDecoder.createSource(context.contentResolver, Uri.parse(uri))
                ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                    val s = heightPx.toFloat() / info.size.height
                    dec.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), heightPx)
                    dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(context, Uri.parse(uri))
                    val f = r.getFrameAtTime(timeMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    f?.let {
                        val s = heightPx.toFloat() / it.height
                        Bitmap.createScaledBitmap(it, (it.width * s).toInt().coerceAtLeast(1), heightPx, true)
                    }
                } finally {
                    r.release()
                }
            }
        } catch (_: Exception) {
            null
        }
        if (bmp != null) thumbCache.put(key, bmp)
        return bmp
    }

    @Suppress("unused")
    fun sizeOf(w: Int, h: Int) = Size(w, h)
}
