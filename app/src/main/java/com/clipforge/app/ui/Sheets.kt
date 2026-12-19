package com.clipforge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clipforge.app.EditorViewModel
import com.clipforge.app.Labels
import com.clipforge.app.LocalLang
import com.clipforge.app.STICKERS
import com.clipforge.app.S
import com.clipforge.app.data.ASPECTS
import com.clipforge.app.data.TEXT_PRESETS
import com.clipforge.app.t

private val PALETTE = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFF22D3EE, 0xFFFFE14D, 0xFFFF4D6D, 0xFFE11D48, 0xFF22C55E,
    0xFF3B82F6, 0xFFA855F7, 0xFFF97316, 0xFFEC4899, 0xFF94A3B8,
).map { it.toInt() }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ToolSheet(vm: EditorViewModel, kind: String, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = CF.Panel) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
                .navigationBarsPadding()
        ) {
            when (kind) {
                "speed" -> SpeedSheet(vm)
                "volume" -> VolumeSheet(vm)
                "image_dur" -> ImageDurSheet(vm)
                "filters" -> FilterSheet(vm)
                "adjust" -> AdjustSheet(vm)
                "transition" -> TransitionSheet(vm)
                "fill" -> FillSheet(vm)
                "ratio" -> RatioSheet(vm)
                "stickers" -> StickerSheet { vm.addSticker(it); onDismiss() }
                "sticker_replace" -> StickerSheet { e -> vm.selectedOverlay()?.let { o -> vm.updateOverlay(o.id) { it.copy(emoji = e) } }; onDismiss() }
                "text_new" -> TextNewSheet(vm, onDismiss)
                "text_edit" -> TextEditSheet(vm, onDismiss)
                "text_style" -> TextStyleSheet(vm)
                "animation" -> AnimationSheet(vm)
                "music" -> MusicSheet(vm)
            }
        }
    }
}

@Composable
private fun Title(key: String) {
    Text(t(key), color = CF.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = CF.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(display, color = CF.Text, fontSize = 13.sp)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

// ------------------------------------------------------------------ clip sheets
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedSheet(vm: EditorViewModel) {
    val c = vm.selectedClip() ?: return
    Title("speed")
    LabeledSlider(t("speed"), c.speed, 0.25f..4f, String.format(java.util.Locale.US, "%.2fx", c.speed)) { v ->
        val snapped = (Math.round(v * 20) / 20f)
        vm.updateClip(c.id, "speed") { it.copy(speed = snapped) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 3f, 4f).forEach { s ->
            Chip("${s}x", c.speed == s) { vm.updateClip(c.id) { it.copy(speed = s) } }
        }
    }
}

@Composable
private fun VolumeSheet(vm: EditorViewModel) {
    val c = vm.selectedClip() ?: return
    Title("volume")
    LabeledSlider(t("volume"), c.volume, 0f..2f, "${(c.volume * 100).toInt()}%") { v ->
        vm.updateClip(c.id, "volume") { it.copy(volume = v) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t("mute"), color = CF.Text, modifier = Modifier.weight(1f))
        Switch(checked = c.volume == 0f, onCheckedChange = { m -> vm.updateClip(c.id) { it.copy(volume = if (m) 0f else 1f) } })
    }
}

@Composable
private fun ImageDurSheet(vm: EditorViewModel) {
    val c = vm.selectedClip() ?: return
    Title("duration")
    LabeledSlider(t("duration"), c.imageDurMs / 1000f, 0.5f..15f, String.format(java.util.Locale.US, "%.1fs", c.imageDurMs / 1000f)) { v ->
        vm.updateClip(c.id, "dur") { it.copy(imageDurMs = (v * 10).toLong() * 100) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(vm: EditorViewModel) {
    val c = vm.selectedClip() ?: return
    val lang = LocalLang.current
    Title("filters")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Labels.filters.keys.forEach { k ->
            Chip(Labels.of(Labels.filters, k, lang), c.filter == k) { vm.updateClip(c.id) { it.copy(filter = k) } }
        }
    }
}

@Composable
private fun AdjustSheet(vm: EditorViewModel) {
    val c = vm.selectedClip() ?: return
    Title("adjust")
    LabeledSlider(t("brightness"), c.brightness, -0.5f..0.5f, "${(c.brightness * 200).toInt()}") { v ->
        vm.updateClip(c.id, "bri") { it.copy(brightness = v) }
    }
    LabeledSlider(t("contrast"), c.contrast, -0.5f..0.5f, "${(c.contrast * 200).toInt()}") { v ->
        vm.updateClip(c.id, "con") { it.copy(contrast = v) }
    }
    LabeledSlider(t("saturation"), c.saturation, -1f..1f, "${(c.saturation * 100).toInt()}") { v ->
        vm.updateClip(c.id, "sat") { it.copy(saturation = v) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransitionSheet(vm: EditorViewModel) {
    val c = vm.selectedClip() ?: return
    val lang = LocalLang.current
    Title("transition")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Labels.transitions.keys.forEach { k ->
            Chip(Labels.of(Labels.transitions, k, lang), c.transition == k) { vm.updateClip(c.id) { it.copy(transition = k) } }
        }
    }
    Spacer(Modifier.height(10.dp))
    LabeledSlider(t("trans_len"), c.transDurMs / 1000f, 0.2f..2f, String.format(java.util.Locale.US, "%.1fs", c.transDurMs / 1000f)) { v ->
        vm.updateClip(c.id, "tdur") { it.copy(transDurMs = (v * 10).toLong() * 100) }
    }
    TextButton(onClick = { vm.applyTransitionToAll(c.transition, c.transDurMs) }) { Text(t("apply_all")) }
}

@Composable
private fun FillSheet(vm: EditorViewModel) {
    val c = vm.selectedClip() ?: return
    Title("fill")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(t("fit"), c.fill == "fit") { vm.updateClip(c.id) { it.copy(fill = "fit") } }
        Chip(t("fill_crop"), c.fill == "fill") { vm.updateClip(c.id) { it.copy(fill = "fill") } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RatioSheet(vm: EditorViewModel) {
    val lang = LocalLang.current
    Title("ratio")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ASPECTS.forEach { a -> Chip(Labels.of(Labels.aspects, a, lang), vm.project.aspect == a) { vm.setAspect(a) } }
    }
}

// ------------------------------------------------------------------ overlays
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StickerSheet(onPick: (String) -> Unit) {
    Title("stickers")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        STICKERS.forEach { e ->
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(CF.Panel2).clickable { onPick(e) },
                contentAlignment = Alignment.Center,
            ) { Text(e, fontSize = 28.sp) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextNewSheet(vm: EditorViewModel, onDismiss: () -> Unit) {
    val lang = LocalLang.current
    var text by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf("title") }
    Title("text")
    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(t("type_text")) },
        modifier = Modifier.fillMaxWidth(), minLines = 2)
    Spacer(Modifier.height(12.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Labels.presets.keys.forEach { k -> Chip(Labels.of(Labels.presets, k, lang), preset == k) { preset = k } }
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = {
            vm.addText(preset, text.ifBlank { S.get("default_text", lang) })
            onDismiss()
        }) { Text(t("ok"), fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun TextEditSheet(vm: EditorViewModel, onDismiss: () -> Unit) {
    val o = vm.selectedOverlay() ?: return
    var text by remember { mutableStateOf(o.text) }
    Title("edit")
    OutlinedTextField(value = text, onValueChange = { v ->
        text = v
        vm.updateOverlay(o.id, "text") { it.copy(text = v) }
    }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onDismiss) { Text(t("ok")) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextStyleSheet(vm: EditorViewModel) {
    val o = vm.selectedOverlay() ?: return
    val lang = LocalLang.current
    Title("style")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Labels.presets.keys.forEach { k ->
            Chip(Labels.of(Labels.presets, k, lang), false) { vm.updateOverlay(o.id) { TEXT_PRESETS[k]!!.invoke(it) } }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(t("color"), color = CF.Muted, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    ColorRow(o.color) { col -> vm.updateOverlay(o.id) { it.copy(color = col) } }
    LabeledSlider(t("size"), o.size, 20f..240f, "${o.size.toInt()}") { v -> vm.updateOverlay(o.id, "size") { it.copy(size = v) } }
    ToggleRow(t("bold"), o.bold) { b -> vm.updateOverlay(o.id) { it.copy(bold = b) } }
    ToggleRow(t("outline"), o.outline) { b -> vm.updateOverlay(o.id) { it.copy(outline = b) } }
    if (o.outline) ColorRow(o.outlineColor) { col -> vm.updateOverlay(o.id) { it.copy(outlineColor = col) } }
    ToggleRow(t("box"), o.box) { b -> vm.updateOverlay(o.id) { it.copy(box = b) } }
    if (o.box) ColorRow(o.boxColor) { col -> vm.updateOverlay(o.id) { it.copy(boxColor = col) } }
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = CF.Text, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(current: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp)) {
        PALETTE.forEach { col ->
            val sel = (col or 0xFF000000.toInt()) == (current or 0xFF000000.toInt())
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(col))
                    .border(if (sel) 3.dp else 1.dp, if (sel) CF.Accent else CF.Border, CircleShape)
                    .clickable {
                        // keep the current transparency (useful for text backgrounds)
                        val alpha = current ushr 24
                        onPick((col and 0x00FFFFFF) or ((if (alpha == 0) 0xFF else alpha) shl 24))
                    }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimationSheet(vm: EditorViewModel) {
    val o = vm.selectedOverlay() ?: return
    val lang = LocalLang.current
    Title("animation")
    Text(t("anim_in"), color = CF.Muted, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Labels.anims.keys.forEach { k -> Chip(Labels.of(Labels.anims, k, lang), o.animIn == k) { vm.updateOverlay(o.id) { it.copy(animIn = k) } } }
    }
    Spacer(Modifier.height(12.dp))
    Text(t("anim_out"), color = CF.Muted, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Labels.anims.keys.forEach { k -> Chip(Labels.of(Labels.anims, k, lang), o.animOut == k) { vm.updateOverlay(o.id) { it.copy(animOut = k) } } }
    }
    Spacer(Modifier.height(8.dp))
    LabeledSlider(t("anim_len"), o.animDurMs / 1000f, 0.1f..2f, String.format(java.util.Locale.US, "%.1fs", o.animDurMs / 1000f)) { v ->
        vm.updateOverlay(o.id, "adur") { it.copy(animDurMs = (v * 10).toLong() * 100) }
    }
}

@Composable
private fun MusicSheet(vm: EditorViewModel) {
    val m = vm.project.music ?: return
    Title("music")
    Text(m.name, color = CF.Muted, fontSize = 12.sp)
    LabeledSlider(t("volume"), m.volume, 0f..2f, "${(m.volume * 100).toInt()}%") { v -> vm.updateMusic("vol") { it.copy(volume = v) } }
    LabeledSlider(t("fade_in"), m.fadeInMs / 1000f, 0f..5f, String.format(java.util.Locale.US, "%.1fs", m.fadeInMs / 1000f)) { v ->
        vm.updateMusic("fin") { it.copy(fadeInMs = (v * 10).toLong() * 100) }
    }
    LabeledSlider(t("fade_out"), m.fadeOutMs / 1000f, 0f..5f, String.format(java.util.Locale.US, "%.1fs", m.fadeOutMs / 1000f)) { v ->
        vm.updateMusic("fout") { it.copy(fadeOutMs = (v * 10).toLong() * 100) }
    }
    val maxStart = ((m.srcDurationMs - 1000).coerceAtLeast(0)) / 1000f
    if (maxStart > 0f) {
        LabeledSlider(
            if (LocalLang.current == "ar") "تبدأ الأغنية من" else "Song starts at",
            m.inMs / 1000f, 0f..maxStart, fmtTime(m.inMs),
        ) { v -> vm.updateMusic("in") { it.copy(inMs = (v * 1000).toLong()) } }
    }
}
