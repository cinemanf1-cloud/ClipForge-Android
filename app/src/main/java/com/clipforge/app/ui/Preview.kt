package com.clipforge.app.ui

import android.view.LayoutInflater
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.clipforge.app.EditorViewModel
import com.clipforge.app.R
import com.clipforge.app.Sel
import com.clipforge.app.data.OverlayType
import com.clipforge.app.data.aspectRatio
import com.clipforge.app.media.OverlayRenderer
import com.clipforge.app.media.animState
import com.clipforge.app.t
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PreviewArea(vm: EditorViewModel, modifier: Modifier = Modifier) {
    val project = vm.project
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.fillMaxWidth().background(Color(0xFF060607)), contentAlignment = Alignment.Center) {
            val ar = aspectRatio(project.aspect)
            val bw = if (maxWidth / maxHeight > ar) maxHeight * ar else maxWidth
            val bh = if (maxWidth / maxHeight > ar) maxHeight else maxWidth / ar
            Box(Modifier.size(bw, bh).clipToBounds().background(Color.Black)) {
                val player = vm.player
                if (player != null) {
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(R.layout.player_view, null) as PlayerView)
                        },
                        update = { it.player = vm.player },
                        onRelease = { it.player = null },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (project.clips.isEmpty()) {
                    Text(t("empty_timeline"), color = CF.Muted, modifier = Modifier.align(Alignment.Center))
                }
                OverlayLayer(vm, bw.value, bh.value)
            }
        }
    }
}

@Composable
private fun OverlayLayer(vm: EditorViewModel, wDp: Float, hDp: Float) {
    val density = LocalDensity.current
    val wPx = with(density) { wDp.dp.toPx() }
    val hPx = with(density) { hDp.dp.toPx() }
    val shortPx = min(wPx, hPx).roundToInt().coerceAtLeast(16)
    val t = vm.playheadMs
    val project = vm.project
    val rects = remember { mutableMapOf<String, Rect>() }
    val selectedId = (vm.sel as? Sel.Overlay)?.id

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(wPx, hPx) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val hit = rects.entries.reversed().firstOrNull { it.value.inflate(12f).contains(down.position) }?.key
                    if (hit == null) {
                        // tap on the video: deselect overlay or play/pause
                        var moved = false
                        do {
                            val ev = awaitPointerEvent()
                            if (ev.changes.any { abs(it.position.x - down.position.x) + abs(it.position.y - down.position.y) > 20 }) moved = true
                        } while (ev.changes.any { it.pressed })
                        if (!moved) {
                            if (vm.sel is Sel.Overlay) vm.sel = Sel.None else vm.togglePlay()
                        }
                        return@awaitEachGesture
                    }
                    vm.pause()
                    vm.sel = Sel.Overlay(hit)
                    vm.beginDrag()
                    down.consume()
                    do {
                        val ev = awaitPointerEvent()
                        val pan = ev.calculatePan()
                        val zoom = ev.calculateZoom()
                        val rot = ev.calculateRotation()
                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                            vm.updateOverlayLive(hit) { o ->
                                var nx = o.x + pan.x / wPx
                                var ny = o.y + pan.y / hPx
                                if (abs(nx - 0.5f) < 0.015f) nx = 0.5f
                                if (abs(ny - 0.5f) < 0.015f) ny = 0.5f
                                val lo = if (o.type == OverlayType.TEXT) 0.2f else 0.1f
                                o.copy(
                                    x = nx.coerceIn(-0.2f, 1.2f),
                                    y = ny.coerceIn(-0.2f, 1.2f),
                                    scale = (o.scale * zoom).coerceIn(lo, 6f),
                                    rotation = ((o.rotation + rot + 540f) % 360f) - 180f,
                                )
                            }
                        }
                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                    } while (ev.changes.any { it.pressed })
                    vm.endDrag()
                }
            }
    ) {
        rects.clear()
        for (o in project.overlays) {
            if (t < o.startMs || t >= o.endMs) continue
            key(o.id) {
                val bmp = remember(o.type, o.text, o.emoji, o.size, o.color, o.bold, o.outline, o.outlineColor,
                    o.box, o.boxColor, o.scale, shortPx) {
                    OverlayRenderer.render(o, shortPx).asImageBitmap()
                }
                val a = animState(o, t)
                val cx = (o.x + a.dx) * wPx
                val cy = (o.y + a.dy) * hPx
                val bwPx = bmp.width.toFloat()
                val bhPx = bmp.height.toFloat()
                rects[o.id] = Rect(cx - bwPx / 2, cy - bhPx / 2, cx + bwPx / 2, cy + bhPx / 2)
                val sel = o.id == selectedId
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    modifier = Modifier
                        .absoluteOffset { IntOffset((cx - bwPx / 2).roundToInt(), (cy - bhPx / 2).roundToInt()) }
                        .size(with(density) { bwPx.toDp() }, with(density) { bhPx.toDp() })
                        .graphicsLayer {
                            rotationZ = o.rotation
                            alpha = a.alpha.coerceIn(0f, 1f)
                            scaleX = a.scale
                            scaleY = a.scale
                        }
                        .then(if (sel) Modifier.border(1.5.dp, CF.Accent) else Modifier),
                )
            }
        }
    }
}
