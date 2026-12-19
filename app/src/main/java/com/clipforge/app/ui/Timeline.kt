package com.clipforge.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clipforge.app.EditorViewModel
import com.clipforge.app.Sel
import com.clipforge.app.data.ClipKind
import com.clipforge.app.data.MIN_MS
import com.clipforge.app.data.OverlayItem
import com.clipforge.app.data.OverlayType
import com.clipforge.app.t
import kotlin.math.abs
import kotlin.math.roundToInt

private val RULER_H = 18.dp
private val MAIN_H = 54.dp
private val LANE_H = 28.dp
private val MUSIC_H = 32.dp

@Composable
fun Timeline(
    vm: EditorViewModel,
    onAddMedia: () -> Unit,
    onAddMusic: () -> Unit,
    onTransitionTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val project = vm.project
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.fillMaxWidth().background(CF.Panel)) {
            val halfDp = maxWidth / 2
            val pxPerMs = with(density) { vm.dpPerSecond.dp.toPx() } / 1000f
            val totalMs = project.totalMs
            val contentPx = (totalMs * pxPerMs).roundToInt().coerceAtLeast(1)
            val contentDp = with(density) { contentPx.toDp() }
            val scroll = rememberScrollState()
            val lastSet = remember { mutableIntStateOf(-1) }

            // user scroll -> playhead
            LaunchedEffect(scroll, pxPerMs) {
                snapshotFlow { scroll.value }.collect { v ->
                    if (v != lastSet.intValue && scroll.isScrollInProgress) {
                        if (vm.playing) vm.pause()
                        vm.seekTo((v / pxPerMs).toLong())
                    }
                }
            }
            // playhead -> scroll
            LaunchedEffect(vm.playheadMs, pxPerMs, contentPx) {
                if (!scroll.isScrollInProgress || vm.playing) {
                    val target = (vm.playheadMs * pxPerMs).roundToInt()
                    if (abs(scroll.value - target) > 1) {
                        lastSet.intValue = target
                        scroll.scrollTo(target)
                    }
                }
            }

            Column(Modifier.horizontalScroll(scroll).padding(vertical = 6.dp)) {
                // ruler
                Row {
                    Spacer(Modifier.width(halfDp))
                    Canvas(Modifier.width(contentDp).height(RULER_H)) { drawRuler(pxPerMs, totalMs, measurer) }
                    Spacer(Modifier.width(halfDp))
                }
                Spacer(Modifier.height(4.dp))
                // main track
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(halfDp))
                    if (project.clips.isEmpty()) {
                        Box(
                            Modifier.size(MAIN_H).clip(RoundedCornerShape(10.dp)).background(CF.Panel2).clickable { onAddMedia() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Add, null, tint = CF.Accent) }
                    } else {
                        MainLane(vm, pxPerMs, contentDp, measurer, onTransitionTap)
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).clickable { onAddMedia() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Add, null, tint = Color.Black) }
                    }
                    Spacer(Modifier.width(halfDp))
                }
                Spacer(Modifier.height(5.dp))
                OverlayLaneRow(vm, OverlayType.TEXT, pxPerMs, contentDp, halfDp, measurer)
                Spacer(Modifier.height(4.dp))
                OverlayLaneRow(vm, OverlayType.STICKER, pxPerMs, contentDp, halfDp, measurer)
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(halfDp))
                    val m = project.music
                    if (m == null) {
                        Box(
                            Modifier.height(MUSIC_H).clip(RoundedCornerShape(8.dp)).background(CF.Panel2)
                                .clickable { onAddMusic() }.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(t("add_music"), color = CF.Muted, fontSize = 12.sp) }
                    } else {
                        val len = minOf(m.srcDurationMs - m.inMs, totalMs)
                        val sel = vm.sel is Sel.Music
                        Box(
                            Modifier.width(with(density) { (len * pxPerMs).toDp() }).height(MUSIC_H)
                                .clip(RoundedCornerShape(6.dp)).background(CF.ClipAudio)
                                .then(if (sel) Modifier.background(Color.White.copy(alpha = 0.12f)) else Modifier)
                                .clickable { vm.sel = if (sel) Sel.None else Sel.Music }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Canvas(Modifier.fillMaxWidth().height(MUSIC_H)) { drawFakeWave(m.uri.hashCode(), sel) }
                            Text("♪ ${m.name}", color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.width(halfDp))
                }
            }

            // centre playhead
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = 2.dp).width(2.dp).fillMaxHeight()
                    .background(Color.White)
            )
            Box(Modifier.align(Alignment.TopCenter).size(10.dp).clip(CircleShape).background(Color.White))

            // zoom buttons
            Row(Modifier.align(Alignment.BottomEnd).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = { vm.dpPerSecond = (vm.dpPerSecond / 1.4f).coerceAtLeast(8f) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.ZoomOut, null, tint = CF.Muted)
                }
                IconButton(onClick = { vm.dpPerSecond = (vm.dpPerSecond * 1.4f).coerceAtMost(400f) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.ZoomIn, null, tint = CF.Muted)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ main lane
private enum class Hit { NONE, BODY, TRIM_L, TRIM_R, TRANSITION }

@Composable
private fun MainLane(
    vm: EditorViewModel,
    pxPerMs: Float,
    contentDp: androidx.compose.ui.unit.Dp,
    measurer: androidx.compose.ui.text.TextMeasurer,
    onTransitionTap: (String) -> Unit,
) {
    val project = vm.project
    val selId = (vm.sel as? Sel.Clip)?.id
    val handlePx = with(LocalDensity.current) { 14.dp.toPx() }
    val currentOnTransitionTap by rememberUpdatedState(onTransitionTap)
    // ask for thumbnails (state reads keep the canvas fresh when they arrive)
    val thumbs: Map<String, ImageBitmap?> = project.clips.associate { c ->
        c.id to vm.requestThumb(c.uri, c.kind == ClipKind.IMAGE, c.inMs + 300)
    }
    Canvas(
        Modifier
            .width(contentDp)
            .height(MAIN_H)
            .pointerInput(pxPerMs) {
                handleMainGestures(vm, pxPerMs, handlePx) { id -> currentOnTransitionTap(id) }
            }
    ) {
        var x = 0f
        project.clips.forEachIndexed { i, c ->
            val w = c.durationMs * pxPerMs
            val r = CornerRadius(8.dp.toPx())
            val path = Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(x + 1f, 0f, x + w - 1f, size.height, r))
            }
            clipPath(path) {
                drawRect(if (c.kind == ClipKind.IMAGE) CF.ClipImage else CF.ClipVideo, Offset(x, 0f), Size(w, size.height))
                thumbs[c.id]?.let { img ->
                    val th = size.height
                    val tw = th * img.width / img.height.coerceAtLeast(1)
                    var tx = x
                    while (tx < x + w) {
                        drawImage(img, IntOffset.Zero, IntSize(img.width, img.height),
                            IntOffset(tx.roundToInt(), 0), IntSize(tw.roundToInt().coerceAtLeast(1), th.roundToInt()), alpha = 0.9f)
                        tx += tw
                    }
                }
                drawRect(Color.Black.copy(alpha = 0.45f), Offset(x, size.height - 16.dp.toPx()), Size(w, 16.dp.toPx()))
                val label = buildString {
                    if (c.speed != 1f) append("${c.speed}x  ")
                    if (c.filter != "none") append("✦ ")
                    append(fmtTime(c.durationMs))
                }
                safeText(measurer, label, Offset(x + 6.dp.toPx(), size.height - 15.dp.toPx()),
                    TextStyle(color = Color.White, fontSize = 10.sp), w - 8.dp.toPx())
            }
            if (c.id == selId) {
                drawRoundRect(Color.White, Offset(x + 1f, 1f), Size(w - 2f, size.height - 2f), r, style = Stroke(2.dp.toPx()))
                drawRoundRect(Color.White, Offset(x, 0f), Size(handlePx, size.height), CornerRadius(6f))
                drawRoundRect(Color.White, Offset(x + w - handlePx, 0f), Size(handlePx, size.height), CornerRadius(6f))
                drawRect(Color.DarkGray, Offset(x + handlePx / 2 - 1, size.height / 2 - 8), Size(2f, 16f))
                drawRect(Color.DarkGray, Offset(x + w - handlePx / 2 - 1, size.height / 2 - 8), Size(2f, 16f))
            }
            if (i > 0) {
                val s = 9.dp.toPx()
                val on = c.transition != "none"
                drawRoundRect(if (on) CF.Accent else Color.White, Offset(x - s, size.height / 2 - s), Size(2 * s, 2 * s), CornerRadius(4f))
                drawRect(Color.Black, Offset(x - s / 3, size.height / 2 - s / 3), Size(2 * s / 3, 2 * s / 3))
            }
            x += w
        }
    }
}

private suspend fun PointerInputScope.handleMainGestures(
    vm: EditorViewModel,
    pxPerMs: Float,
    handlePx: Float,
    onTransitionTap: (String) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val project = vm.project
        val selId = (vm.sel as? Sel.Clip)?.id
        val px = down.position.x
        var hit = Hit.NONE
        var hitIdx = -1
        var acc = 0f
        for ((i, c) in project.clips.withIndex()) {
            val w = c.durationMs * pxPerMs
            if (i > 0 && abs(px - acc) < handlePx * 0.9f && c.id != selId && project.clips[i - 1].id != selId) {
                hit = Hit.TRANSITION; hitIdx = i; break
            }
            if (px >= acc - handlePx && px <= acc + w + handlePx) {
                if (c.id == selId && px <= acc + handlePx * 1.6f && px >= acc - handlePx) { hit = Hit.TRIM_L; hitIdx = i; break }
                if (c.id == selId && px >= acc + w - handlePx * 1.6f && px <= acc + w + handlePx) { hit = Hit.TRIM_R; hitIdx = i; break }
                if (px >= acc && px <= acc + w) { hit = Hit.BODY; hitIdx = i; break }
            }
            acc += w
        }
        when (hit) {
            Hit.TRIM_L, Hit.TRIM_R -> {
                down.consume()
                vm.pause()
                vm.beginDrag()
                val orig = project.clips[hitIdx]
                var total = 0f
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    total += ch.position.x - ch.previousPosition.x
                    ch.consume()
                    val dMs = (total / pxPerMs).toLong()
                    val updated = if (orig.kind == ClipKind.IMAGE) {
                        if (hit == Hit.TRIM_R) orig.copy(imageDurMs = (orig.imageDurMs + dMs).coerceIn(MIN_MS, 60_000))
                        else orig.copy(imageDurMs = (orig.imageDurMs - dMs).coerceIn(MIN_MS, 60_000))
                    } else {
                        val d = (dMs * orig.speed).toLong()
                        val minLen = (MIN_MS * orig.speed).toLong()
                        if (hit == Hit.TRIM_R) orig.copy(outMs = (orig.outMs + d).coerceIn(orig.inMs + minLen, orig.srcDurationMs))
                        else orig.copy(inMs = (orig.inMs + d).coerceIn(0, orig.outMs - minLen))
                    }
                    vm.dragUpdate(vm.project.copy(clips = vm.project.clips.map { if (it.id == orig.id) updated else it }))
                }
                vm.endDrag()
            }
            Hit.TRANSITION -> {
                if (waitForUpOrCancellation() != null) onTransitionTap(project.clips[hitIdx].id)
            }
            Hit.BODY -> {
                if (waitForUpOrCancellation() != null) {
                    val id = project.clips[hitIdx].id
                    vm.sel = if (selId == id) Sel.None else Sel.Clip(id)
                }
            }
            Hit.NONE -> {
                if (waitForUpOrCancellation() != null) vm.sel = Sel.None
            }
        }
    }
}

// ------------------------------------------------------------------ overlay lanes
@Composable
private fun OverlayLaneRow(
    vm: EditorViewModel,
    type: OverlayType,
    pxPerMs: Float,
    contentDp: androidx.compose.ui.unit.Dp,
    halfDp: androidx.compose.ui.unit.Dp,
    measurer: androidx.compose.ui.text.TextMeasurer,
) {
    val items = vm.project.overlays.filter { it.type == type }
    val selId = (vm.sel as? Sel.Overlay)?.id
    val handlePx = with(LocalDensity.current) { 12.dp.toPx() }
    Row {
        Spacer(Modifier.width(halfDp))
        Canvas(
            Modifier
                .width(contentDp)
                .height(LANE_H)
                .pointerInput(type, pxPerMs) { handleOverlayGestures(vm, type, pxPerMs, handlePx) }
        ) {
            drawRoundRect(Color.White.copy(alpha = 0.03f), cornerRadius = CornerRadius(6f))
            for (o in items) {
                val x = o.startMs * pxPerMs
                val w = (o.durMs * pxPerMs).coerceAtLeast(4f)
                val color = if (type == OverlayType.TEXT) CF.ClipText else CF.ClipSticker
                drawRoundRect(color, Offset(x, 0f), Size(w, size.height), CornerRadius(6.dp.toPx()))
                val label = if (type == OverlayType.TEXT) "T  " + o.text.replace('\n', ' ') else o.emoji
                safeText(measurer, label, Offset(x + 6.dp.toPx(), 5.dp.toPx()), TextStyle(color = Color.White, fontSize = 11.sp),
                    w - 10.dp.toPx())
                if (o.id == selId) {
                    drawRoundRect(Color.White, Offset(x, 0f), Size(w, size.height), CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx()))
                    drawRoundRect(Color.White, Offset(x, 0f), Size(handlePx, size.height), CornerRadius(5f))
                    drawRoundRect(Color.White, Offset(x + w - handlePx, 0f), Size(handlePx, size.height), CornerRadius(5f))
                }
            }
        }
        Spacer(Modifier.width(halfDp))
    }
}

private suspend fun PointerInputScope.handleOverlayGestures(
    vm: EditorViewModel,
    type: OverlayType,
    pxPerMs: Float,
    handlePx: Float,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val items = vm.project.overlays.filter { it.type == type }
        val selId = (vm.sel as? Sel.Overlay)?.id
        val px = down.position.x
        var mode = Hit.NONE
        var target: OverlayItem? = null
        val sel = items.firstOrNull { it.id == selId }
        if (sel != null) {
            val x = sel.startMs * pxPerMs
            val w = sel.durMs * pxPerMs
            when {
                px in (x - handlePx)..(x + handlePx * 1.5f) -> { mode = Hit.TRIM_L; target = sel }
                px in (x + w - handlePx * 1.5f)..(x + w + handlePx) -> { mode = Hit.TRIM_R; target = sel }
                px in x..(x + w) -> { mode = Hit.BODY; target = sel }
            }
        }
        if (target == null) {
            target = items.lastOrNull { px >= it.startMs * pxPerMs && px <= it.endMs * pxPerMs }
            if (waitForUpOrCancellation() != null) {
                vm.sel = target?.let { Sel.Overlay(it.id) } ?: Sel.None
                target?.let { if (vm.playheadMs < it.startMs || vm.playheadMs >= it.endMs) vm.seekTo(it.startMs + 1) }
            }
            return@awaitEachGesture
        }
        val orig = target
        down.consume()
        vm.pause()
        vm.beginDrag()
        var total = 0f
        var moved = false
        val totalMs = vm.project.totalMs.coerceAtLeast(MIN_MS)
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) break
            total += ch.position.x - ch.previousPosition.x
            if (abs(total) > 6) moved = true
            ch.consume()
            val dMs = (total / pxPerMs).toLong()
            val updated = when (mode) {
                Hit.TRIM_L -> {
                    val ns = (orig.startMs + dMs).coerceIn(0, orig.endMs - MIN_MS)
                    orig.copy(startMs = ns, durMs = orig.endMs - ns)
                }
                Hit.TRIM_R -> orig.copy(durMs = (orig.durMs + dMs).coerceIn(MIN_MS, totalMs - orig.startMs + 60_000))
                else -> orig.copy(startMs = (orig.startMs + dMs).coerceIn(0, (totalMs - MIN_MS).coerceAtLeast(0)))
            }
            vm.updateOverlayLive(orig.id) { updated }
        }
        vm.endDrag()
        if (!moved && mode == Hit.BODY) vm.sel = Sel.None
    }
}

// ------------------------------------------------------------------ drawing helpers
/**
 * Draws one line of text. Measured with our own constraints so it never throws when the text
 * starts outside the canvas (DrawScope.drawText(String) crashes in that case).
 */
private fun DrawScope.safeText(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    topLeft: Offset,
    style: TextStyle,
    maxWidthPx: Float,
) {
    if (text.isEmpty() || maxWidthPx < 4f) return
    val layout = measurer.measure(
        text = text,
        style = style,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        maxLines = 1,
        constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxWidthPx.toInt()),
    )
    drawText(layout, topLeft = topLeft)
}
private fun DrawScope.drawRuler(pxPerMs: Float, totalMs: Long, measurer: androidx.compose.ui.text.TextMeasurer) {
    val steps = longArrayOf(250, 500, 1000, 2000, 5000, 10000, 15000, 30000, 60000)
    val major = steps.firstOrNull { it * pxPerMs >= 70.dp.toPx() } ?: 120000L
    val minor = major / 4
    var t = 0L
    while (t <= totalMs + major) {
        val x = t * pxPerMs
        if (x > size.width + 1) break
        if (t % major == 0L) {
            drawLine(CF.Muted, Offset(x, size.height - 6.dp.toPx()), Offset(x, size.height), 1.5f)
            val s = t / 1000
            val label = if (major < 1000) String.format(java.util.Locale.US, "%d.%d", s, (t % 1000) / 100)
            else String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60)
            safeText(measurer, label, Offset(x + 3, 0f), TextStyle(color = CF.Muted, fontSize = 9.sp), 200f)
        } else {
            drawLine(CF.Border, Offset(x, size.height - 3.dp.toPx()), Offset(x, size.height), 1f)
        }
        t += minor
    }
}

private fun DrawScope.drawFakeWave(seed: Int, selected: Boolean) {
    // decorative bars so the music track is easy to spot
    val rnd = java.util.Random(seed.toLong())
    var x = 0f
    val mid = size.height / 2
    val c = Color.White.copy(alpha = if (selected) 0.45f else 0.25f)
    while (x < size.width) {
        val h = (0.25f + rnd.nextFloat() * 0.6f) * mid
        drawLine(c, Offset(x, mid - h), Offset(x, mid + h), 2f)
        x += 5f
    }
}
