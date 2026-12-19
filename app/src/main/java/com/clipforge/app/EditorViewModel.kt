package com.clipforge.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.transformer.CompositionPlayer
import com.clipforge.app.data.ClipKind
import com.clipforge.app.data.MIN_MS
import com.clipforge.app.data.MainClip
import com.clipforge.app.data.MusicTrack
import com.clipforge.app.data.OverlayItem
import com.clipforge.app.data.OverlayType
import com.clipforge.app.data.Project
import com.clipforge.app.data.ProjectStore
import com.clipforge.app.data.TEXT_PRESETS
import com.clipforge.app.data.newId
import com.clipforge.app.media.CompositionFactory
import com.clipforge.app.media.Exporter
import com.clipforge.app.media.MediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Sel {
    data object None : Sel
    data class Clip(val id: String) : Sel
    data class Overlay(val id: String) : Sel
    data object Music : Sel
}

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    val store = ProjectStore(ctx)

    var project by mutableStateOf(Project())
        private set
    var sel by mutableStateOf<Sel>(Sel.None)
    var playheadMs by mutableLongStateOf(0L)
        private set
    var playing by mutableStateOf(false)
        private set
    var dpPerSecond by mutableFloatStateOf(70f)
    var player by mutableStateOf<CompositionPlayer?>(null)
        private set
    var busy by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    val thumbs = mutableStateMapOf<String, ImageBitmap>()
    private val pendingThumbs = mutableSetOf<String>()

    private val undo = ArrayDeque<Project>()
    private val redo = ArrayDeque<Project>()
    private var lastMergeKey: String? = null
    private var lastMergeTime = 0L
    private var previewKey: String? = null
    private var safePreview = false
    private var rebuildJob: Job? = null
    private var saveJob: Job? = null
    private var dragSnapshot: Project? = null
    private var exporter: Exporter? = null

    private var tickJob: Job? = null

    /** Follows the player position only while playing (no busy loop when idle). */
    private fun updatePlaying(isPlaying: Boolean) {
        playing = isPlaying
        tickJob?.cancel()
        if (isPlaying) {
            tickJob = viewModelScope.launch {
                while (isActive) {
                    player?.let { playheadMs = it.currentPosition.coerceIn(0, project.totalMs) }
                    delay(33)
                }
            }
        }
    }

    // ============================================================ projects
    fun openProject(id: String?) {
        releasePlayer()
        undo.clear(); redo.clear(); updateUndoFlags()
        sel = Sel.None
        playheadMs = 0
        safePreview = false
        project = id?.let { store.load(it) } ?: Project()
        previewKey = null
        val missing = (project.clips.map { it.uri } + listOfNotNull(project.music?.uri))
            .any { !MediaUtils.canRead(ctx, it) }
        if (missing) toast = S.get("missing_file", lang)
        rebuildPlayerSoon(0)
    }

    var lang = "ar"

    fun closeProject() {
        saveNow()
        releasePlayer()
    }

    private fun saveNow() {
        val p = project
        if (p.clips.isNotEmpty() || p.overlays.isNotEmpty()) store.save(p)
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(800)
            val p = project
            withContext(Dispatchers.IO) { if (p.clips.isNotEmpty() || p.overlays.isNotEmpty()) store.save(p) }
        }
    }

    // ============================================================ history
    private fun commit(p: Project, recordUndo: Boolean = true, mergeKey: String? = null) {
        if (recordUndo) {
            val now = System.currentTimeMillis()
            val merge = mergeKey != null && mergeKey == lastMergeKey && now - lastMergeTime < 1200
            if (!merge) {
                undo.addLast(project)
                if (undo.size > 100) undo.removeFirst()
                redo.clear()
            }
            lastMergeKey = mergeKey
            lastMergeTime = now
        }
        project = p.copy(updatedAt = System.currentTimeMillis())
        if (playheadMs > project.totalMs) playheadMs = project.totalMs
        updateUndoFlags()
        scheduleSave()
        rebuildPlayerSoon()
    }

    private fun updateUndoFlags() {
        canUndo = undo.isNotEmpty()
        canRedo = redo.isNotEmpty()
    }

    fun undo() {
        val prev = undo.removeLastOrNull() ?: return
        redo.addLast(project)
        lastMergeKey = null
        project = prev
        fixSelection()
        updateUndoFlags(); scheduleSave(); rebuildPlayerSoon()
    }

    fun redo() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(project)
        lastMergeKey = null
        project = next
        fixSelection()
        updateUndoFlags(); scheduleSave(); rebuildPlayerSoon()
    }

    private fun fixSelection() {
        val s = sel
        if (s is Sel.Clip && project.clips.none { it.id == s.id }) sel = Sel.None
        if (s is Sel.Overlay && project.overlays.none { it.id == s.id }) sel = Sel.None
        if (s is Sel.Music && project.music == null) sel = Sel.None
    }

    /** For drags: remember the state once, apply many live updates, record one undo step. */
    fun beginDrag() {
        dragSnapshot = project
    }

    fun dragUpdate(p: Project) {
        project = p
        if (playheadMs > project.totalMs) playheadMs = project.totalMs
    }

    fun endDrag() {
        val snap = dragSnapshot ?: return
        dragSnapshot = null
        if (snap == project) return
        undo.addLast(snap)
        redo.clear()
        lastMergeKey = null
        updateUndoFlags()
        commit(project, recordUndo = false)
    }

    // ============================================================ player
    private fun previewKeyOf(p: Project): String =
        p.aspect + "|" + p.clips.joinToString(";") + "|" + p.music.toString() + "|" + safePreview

    private fun rebuildPlayerSoon(delayMs: Long = 250) {
        val key = previewKeyOf(project)
        if (key == previewKey && player != null) return
        rebuildJob?.cancel()
        rebuildJob = viewModelScope.launch {
            delay(delayMs)
            rebuildPlayer()
        }
    }

    private fun rebuildPlayer() {
        val p = project
        val key = previewKeyOf(p)
        val wasPlaying = playing
        releasePlayer()
        previewKey = key
        if (p.clips.isEmpty()) return
        val usable = p.copy(clips = p.clips.filter { MediaUtils.canRead(ctx, it.uri) },
            music = p.music?.takeIf { MediaUtils.canRead(ctx, it.uri) })
        if (usable.clips.isEmpty()) return
        try {
            val comp = CompositionFactory.build(ctx, usable, 720, forExport = false, withSpeed = !safePreview)
            val cp = CompositionPlayer.Builder(ctx).build()
            cp.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    updatePlaying(isPlaying)
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) {
                        updatePlaying(false)
                        playheadMs = project.totalMs
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    updatePlaying(false)
                    if (!safePreview && project.clips.any { it.speed != 1f }) {
                        safePreview = true
                        toast = S.get("preview_safe", lang)
                        rebuildPlayerSoon(0)
                    } else {
                        toast = error.errorCodeName
                    }
                }
            })
            cp.setComposition(comp)
            cp.seekTo(playheadMs.coerceAtMost((usable.totalMs - 1).coerceAtLeast(0)))
            cp.prepare()
            if (wasPlaying) cp.play()
            player = cp
        } catch (e: Exception) {
            toast = e.message ?: e.toString()
        }
    }

    private fun releasePlayer() {
        val p = player ?: return
        player = null
        updatePlaying(false)
        try { p.release() } catch (_: Exception) {}
    }

    fun togglePlay() {
        val p = player ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            if (playheadMs >= project.totalMs - 50) seekTo(0)
            p.play()
        }
    }

    fun pause() {
        player?.pause()
    }

    fun seekTo(ms: Long) {
        val v = ms.coerceIn(0, project.totalMs)
        if (v == playheadMs && !playing) return
        playheadMs = v
        player?.seekTo(v.coerceAtMost((project.totalMs - 1).coerceAtLeast(0)))
    }

    // ============================================================ thumbnails
    fun requestThumb(uri: String, isImage: Boolean, timeMs: Long): ImageBitmap? {
        val key = "$uri@${if (isImage) 0 else timeMs}"
        thumbs[key]?.let { return it }
        if (!pendingThumbs.add(key)) return null
        viewModelScope.launch {
            val b = withContext(Dispatchers.IO) { MediaUtils.thumbnail(ctx, uri, isImage, timeMs, 140) }
            if (b != null) thumbs[key] = b.asImageBitmap()
        }
        return null
    }

    // ============================================================ adding things
    fun addMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        busy = true
        viewModelScope.launch {
            val clips = withContext(Dispatchers.IO) {
                uris.mapNotNull { u ->
                    MediaUtils.persist(ctx, u)
                    val info = MediaUtils.probe(ctx, u) ?: return@mapNotNull null
                    when (info.kind) {
                        "image" -> MainClip(uri = u.toString(), kind = ClipKind.IMAGE, name = info.name, srcDurationMs = 0,
                            width = info.width, height = info.height, hasAudio = false, outMs = 0)
                        "video" -> MainClip(uri = u.toString(), kind = ClipKind.VIDEO, name = info.name,
                            srcDurationMs = info.durationMs, width = info.width, height = info.height, hasAudio = info.hasAudio)
                        else -> null
                    }
                }
            }
            busy = false
            if (clips.isNotEmpty()) {
                val insertAt = (project.clipIndexAtOrEnd(playheadMs))
                val list = project.clips.toMutableList()
                list.addAll(insertAt, clips)
                commit(project.copy(clips = list))
                sel = Sel.Clip(clips.first().id)
            }
        }
    }

    private fun Project.clipIndexAtOrEnd(ms: Long): Int {
        if (clips.isEmpty() || ms >= totalMs - 1) return clips.size
        val i = clipIndexAt(ms)
        val start = clipStartMs(i)
        return if (ms - start < clips[i].durationMs / 2) i else i + 1
    }

    fun setMusic(uri: Uri) {
        busy = true
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) {
                MediaUtils.persist(ctx, uri)
                MediaUtils.probe(ctx, uri)
            }
            busy = false
            if (info == null || info.durationMs <= 0) return@launch
            val old = project.music
            val m = MusicTrack(uri = uri.toString(), name = info.name, srcDurationMs = info.durationMs,
                volume = old?.volume ?: 0.8f, fadeInMs = old?.fadeInMs ?: 0, fadeOutMs = old?.fadeOutMs ?: 1000)
            commit(project.copy(music = m))
            sel = Sel.Music
        }
    }

    fun addText(preset: String, text: String) {
        val base = OverlayItem(type = OverlayType.TEXT, text = text, startMs = playheadMs.coerceAtMost(
            (project.totalMs - 500).coerceAtLeast(0)), y = 0.75f)
        val o = TEXT_PRESETS[preset]?.invoke(base) ?: base
        commit(project.copy(overlays = project.overlays + o))
        sel = Sel.Overlay(o.id)
    }

    fun addSticker(emoji: String) {
        val o = OverlayItem(type = OverlayType.STICKER, emoji = emoji, startMs = playheadMs.coerceAtMost(
            (project.totalMs - 500).coerceAtLeast(0)), y = 0.35f, animIn = "pop", animOut = "fade", outline = false)
        commit(project.copy(overlays = project.overlays + o))
        sel = Sel.Overlay(o.id)
    }

    // ============================================================ editing
    fun selectedClip(): MainClip? = (sel as? Sel.Clip)?.let { s -> project.clips.firstOrNull { it.id == s.id } }
    fun selectedOverlay(): OverlayItem? = (sel as? Sel.Overlay)?.let { s -> project.overlays.firstOrNull { it.id == s.id } }

    fun updateClip(id: String, mergeKey: String? = null, f: (MainClip) -> MainClip) {
        commit(project.copy(clips = project.clips.map { if (it.id == id) f(it) else it }), mergeKey = mergeKey?.let { "$id:$it" })
    }

    fun updateOverlay(id: String, mergeKey: String? = null, f: (OverlayItem) -> OverlayItem) {
        commit(project.copy(overlays = project.overlays.map { if (it.id == id) f(it) else it }), mergeKey = mergeKey?.let { "$id:$it" })
    }

    fun updateOverlayLive(id: String, f: (OverlayItem) -> OverlayItem) {
        dragUpdate(project.copy(overlays = project.overlays.map { if (it.id == id) f(it) else it }))
    }

    fun updateMusic(mergeKey: String? = null, f: (MusicTrack) -> MusicTrack) {
        val m = project.music ?: return
        commit(project.copy(music = f(m)), mergeKey = mergeKey?.let { "music:$it" })
    }

    fun applyTransitionToAll(type: String, durMs: Long) {
        commit(project.copy(clips = project.clips.mapIndexed { i, c ->
            if (i == 0) c else c.copy(transition = type, transDurMs = durMs)
        }))
    }

    fun setAspect(a: String) {
        if (a != project.aspect) commit(project.copy(aspect = a))
    }

    fun rename(name: String) = commit(project.copy(name = name.trim()))

    fun split() {
        val t = playheadMs
        when (val s = sel) {
            is Sel.Overlay -> {
                val o = project.overlays.firstOrNull { it.id == s.id } ?: return
                if (t <= o.startMs + MIN_MS || t >= o.endMs - MIN_MS) return
                val left = o.copy(durMs = t - o.startMs, animOut = "none")
                val right = o.copy(id = newId(), startMs = t, durMs = o.endMs - t, animIn = "none")
                commit(project.copy(overlays = project.overlays.flatMap { if (it.id == o.id) listOf(left, right) else listOf(it) }))
            }
            else -> {
                if (project.clips.isEmpty()) return
                val idx = (sel as? Sel.Clip)?.let { c -> project.clips.indexOfFirst { it.id == c.id } }?.takeIf { it >= 0 }
                    ?: project.clipIndexAt(t)
                val c = project.clips[idx]
                val start = project.clipStartMs(idx)
                val local = t - start
                if (local <= MIN_MS || local >= c.durationMs - MIN_MS) return
                val (l, r) = if (c.kind == ClipKind.IMAGE) {
                    c.copy(imageDurMs = local) to c.copy(id = newId(), imageDurMs = c.imageDurMs - local, transition = "none")
                } else {
                    val cut = c.inMs + (local * c.speed).toLong()
                    c.copy(outMs = cut) to c.copy(id = newId(), inMs = cut, transition = "none")
                }
                val list = project.clips.toMutableList()
                list[idx] = l
                list.add(idx + 1, r)
                commit(project.copy(clips = list))
                sel = Sel.Clip(r.id)
            }
        }
    }

    fun deleteSelected() {
        when (val s = sel) {
            is Sel.Clip -> {
                val list = project.clips.filter { it.id != s.id }.toMutableList()
                if (list.isNotEmpty() && list[0].transition != "none") list[0] = list[0].copy(transition = "none")
                commit(project.copy(clips = list))
            }
            is Sel.Overlay -> commit(project.copy(overlays = project.overlays.filter { it.id != s.id }))
            Sel.Music -> commit(project.copy(music = null))
            Sel.None -> return
        }
        sel = Sel.None
    }

    fun duplicateSelected() {
        when (val s = sel) {
            is Sel.Clip -> {
                val i = project.clips.indexOfFirst { it.id == s.id }.takeIf { it >= 0 } ?: return
                val d = project.clips[i].copy(id = newId())
                val list = project.clips.toMutableList().apply { add(i + 1, d) }
                commit(project.copy(clips = list))
                sel = Sel.Clip(d.id)
            }
            is Sel.Overlay -> {
                val o = project.overlays.firstOrNull { it.id == s.id } ?: return
                val d = o.copy(id = newId(), startMs = o.endMs)
                commit(project.copy(overlays = project.overlays + d))
                sel = Sel.Overlay(d.id)
            }
            else -> {}
        }
    }

    fun moveSelectedClip(delta: Int) {
        val s = sel as? Sel.Clip ?: return
        val i = project.clips.indexOfFirst { it.id == s.id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= project.clips.size) return
        val list = project.clips.toMutableList()
        val c = list.removeAt(i)
        list.add(j, c)
        if (list[0].transition != "none") list[0] = list[0].copy(transition = "none")
        commit(project.copy(clips = list))
    }

    // ============================================================ export
    fun export(shortSide: Int, onProgress: (Int) -> Unit, onDone: (Uri) -> Unit, onError: (String) -> Unit) {
        pause()
        saveNow()
        val e = Exporter(ctx)
        exporter = e
        e.start(project, shortSide, onProgress, { exporter = null; onDone(it) }, { exporter = null; onError(it) })
    }

    fun cancelExport() {
        exporter?.cancel()
        exporter = null
    }

    override fun onCleared() {
        saveNow()
        releasePlayer()
        super.onCleared()
    }
}
