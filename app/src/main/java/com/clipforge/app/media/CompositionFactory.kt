package com.clipforge.app.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.clipforge.app.data.ClipKind
import com.clipforge.app.data.Project
import com.clipforge.app.data.canvasSize

/**
 * Builds a Media3 [Composition] from a project.
 *
 * Preview: clips with colour, speed, volume, framing and transitions. Text and stickers are drawn
 * by the Compose preview on top, so they can be dragged live.
 * Export: the same, plus burned-in text/sticker overlays and music fades.
 */
object CompositionFactory {

    fun build(
        context: Context,
        project: Project,
        shortSide: Int,
        forExport: Boolean,
        withSpeed: Boolean = true,
    ): Composition {
        val (w, h) = canvasSize(project.aspect, shortSide)
        val items = project.clips.map { c ->
            val audio = mutableListOf<AudioProcessor>()
            val video = mutableListOf<Effect>()
            val mi: MediaItem
            if (c.kind == ClipKind.IMAGE) {
                mi = MediaItem.Builder().setUri(Uri.parse(c.uri)).setImageDurationMs(c.durationMs).build()
            } else {
                mi = MediaItem.Builder()
                    .setUri(Uri.parse(c.uri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(c.inMs)
                            .setEndPositionMs(c.outMs.coerceAtMost(c.srcDurationMs))
                            .build()
                    )
                    .build()
                if (withSpeed && c.speed != 1f) {
                    val pair = Effects.createExperimentalSpeedChangingEffect(ConstantSpeed(c.speed))
                    audio += pair.first
                    video += pair.second
                }
                if (c.volume != 1f) {
                    audio += VolumeEnvelopeProcessor(c.volume, 0, 0, c.durationMs * 1000)
                }
            }
            clipColorMatrix(c)?.let { video += StaticColorEffect(it) }
            video += Presentation.createForWidthAndHeight(
                w, h,
                if (c.fill == "fill") Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT,
            )
            val b = EditedMediaItem.Builder(mi).setEffects(Effects(audio, video))
            if (c.kind == ClipKind.IMAGE) {
                b.setDurationUs(c.durationMs * 1000).setFrameRate(30)
            } else {
                b.setDurationUs(c.srcDurationMs * 1000)
            }
            b.build()
        }

        val sequences = mutableListOf(EditedMediaItemSequence(items))

        val total = project.totalMs
        project.music?.let { m ->
            val len = minOf(m.srcDurationMs - m.inMs, total).coerceAtLeast(200)
            val mi = MediaItem.Builder()
                .setUri(Uri.parse(m.uri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(m.inMs)
                        .setEndPositionMs(m.inMs + len)
                        .build()
                )
                .build()
            val proc = if (forExport) VolumeEnvelopeProcessor(m.volume, m.fadeInMs * 1000, m.fadeOutMs * 1000, len * 1000)
            else VolumeEnvelopeProcessor(m.volume, 0, 0, len * 1000)
            val item = EditedMediaItem.Builder(mi)
                .setRemoveVideo(true)
                .setDurationUs(m.srcDurationMs * 1000)
                .setEffects(Effects(listOf<AudioProcessor>(proc), emptyList()))
                .build()
            sequences += EditedMediaItemSequence(listOf(item))
        }

        val compEffects = mutableListOf<Effect>()
        val bounds = mutableListOf<Boundary>()
        var acc = 0L
        project.clips.forEachIndexed { i, c ->
            if (i > 0 && c.transition != "none") {
                val d = minOf(c.transDurMs, c.durationMs, project.clips[i - 1].durationMs)
                bounds += Boundary(acc * 1000, d * 1000, c.transition)
            }
            acc += c.durationMs
        }
        if (bounds.any { it.type == "fade_black" || it.type == "fade_white" }) compEffects += TransitionColorEffect(bounds)
        if (bounds.any { it.type != "fade_black" && it.type != "fade_white" }) compEffects += TransitionMotionEffect(bounds)
        if (forExport) {
            val overlays = project.overlays
                .filter { it.startMs < total }
                .map { o -> TimedOverlay(o, OverlayRenderer.render(o, shortSide), w, h) as TextureOverlay }
            if (overlays.isNotEmpty()) compEffects += OverlayEffect(overlays)
        }

        return Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), compEffects))
            .experimentalSetForceAudioTrack(true)
            .build()
    }
}
