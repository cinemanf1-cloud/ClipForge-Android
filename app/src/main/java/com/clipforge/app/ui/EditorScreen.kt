package com.clipforge.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.KeyboardDoubleArrowLeft
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clipforge.app.EditorViewModel
import com.clipforge.app.LocalLang
import com.clipforge.app.Sel
import com.clipforge.app.data.ClipKind
import com.clipforge.app.data.OverlayType
import com.clipforge.app.t

private data class Tool(val key: String, val icon: ImageVector, val action: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: EditorViewModel, onBack: () -> Unit, onToggleLang: () -> Unit) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    var sheet by remember { mutableStateOf<String?>(null) }
    var showExport by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        vm.addMedia(uris)
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { vm.setMusic(it) }
    }
    val addMedia = { pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
    val addMusic = { pickAudio.launch(arrayOf("audio/*")) }

    LaunchedEffect(vm.toast) {
        vm.toast?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_LONG).show()
            vm.toast = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        // ---------------------------------------------------------------- top bar
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = CF.Text) }
            Text(
                vm.project.name.ifBlank { t("untitled") },
                color = CF.Text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clickable { showRename = true },
            )
            IconButton(onClick = vm::undo, enabled = vm.canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, null, tint = if (vm.canUndo) CF.Text else CF.Border)
            }
            IconButton(onClick = vm::redo, enabled = vm.canRedo) {
                Icon(Icons.AutoMirrored.Filled.Redo, null, tint = if (vm.canRedo) CF.Text else CF.Border)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null, tint = CF.Text) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(t("rename")) }, onClick = { menu = false; showRename = true },
                        leadingIcon = { Icon(Icons.Default.Edit, null) })
                    DropdownMenuItem(text = { Text(t("language")) }, onClick = { menu = false; onToggleLang() },
                        leadingIcon = { Icon(Icons.Default.Language, null) })
                }
            }
            Button(onClick = {
                if (vm.project.clips.isEmpty()) vm.toast = t_(lang, "need_clips") else showExport = true
            }, modifier = Modifier.padding(end = 6.dp)) {
                Icon(Icons.Default.FileUpload, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(t("export"), fontWeight = FontWeight.Bold)
            }
        }

        // ---------------------------------------------------------------- preview
        PreviewArea(vm, Modifier.weight(1f))

        // ---------------------------------------------------------------- transport
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${fmtTime(vm.playheadMs)} / ${fmtTime(vm.project.totalMs)}", color = CF.Text, fontSize = 13.sp,
                modifier = Modifier.weight(1f))
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color.White).clickable { vm.togglePlay() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (vm.playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.Black)
            }
            Spacer(Modifier.weight(1f))
            if (vm.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }

        // ---------------------------------------------------------------- timeline
        Timeline(
            vm = vm,
            onAddMedia = addMedia,
            onAddMusic = addMusic,
            onTransitionTap = { id -> vm.sel = Sel.Clip(id); sheet = "transition" },
            modifier = Modifier.height(212.dp),
        )

        // ---------------------------------------------------------------- tools
        val tools = buildTools(vm, addMedia, addMusic) { sheet = it }
        LazyRow(
            Modifier.fillMaxWidth().background(CF.Bg).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(tools, key = { it.key }) { tool ->
                Column(
                    Modifier.width(66.dp).clip(RoundedCornerShape(10.dp)).clickable { tool.action() }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tool.icon, null, tint = if (tool.key == "delete") Color(0xFFFF7A7A) else CF.Text)
                    Spacer(Modifier.height(3.dp))
                    Text(t(tool.key), color = CF.Muted, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
        }
    }

    sheet?.let { s -> ToolSheet(vm, s) { sheet = null } }

    if (showExport) ExportDialog(vm) { showExport = false }

    if (showRename) {
        var name by remember { mutableStateOf(vm.project.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(t("rename")) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.rename(name); showRename = false }) { Text(t("ok")) } },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text(t("cancel")) } },
            containerColor = CF.Panel,
        )
    }
}

private fun t_(lang: String, key: String) = com.clipforge.app.S.get(key, lang)

@Composable
private fun buildTools(
    vm: EditorViewModel,
    addMedia: () -> Unit,
    addMusic: () -> Unit,
    open: (String) -> Unit,
): List<Tool> {
    val lang = LocalLang.current
    return when (val s = vm.sel) {
        is Sel.Clip -> {
            val c = vm.project.clips.firstOrNull { it.id == s.id } ?: return emptyList()
            val idx = vm.project.clips.indexOf(c)
            buildList {
                add(Tool("split", Icons.Default.ContentCut) { vm.split() })
                if (c.kind == ClipKind.VIDEO) add(Tool("speed", Icons.Default.SlowMotionVideo) { open("speed") })
                if (c.kind == ClipKind.IMAGE) add(Tool("duration", Icons.Default.Timer) { open("image_dur") })
                if (c.kind == ClipKind.VIDEO && c.hasAudio) add(Tool("volume", Icons.AutoMirrored.Filled.VolumeUp) { open("volume") })
                add(Tool("filters", Icons.Default.FilterVintage) { open("filters") })
                add(Tool("adjust", Icons.Default.Tune) { open("adjust") })
                add(Tool("transition", Icons.Default.AutoAwesome) {
                    if (idx == 0) vm.toast = t_(lang, "first_clip_no_trans") else open("transition")
                })
                add(Tool("fill", Icons.Default.Crop) { open("fill") })
                add(Tool("move_back", Icons.Default.KeyboardDoubleArrowLeft) { vm.moveSelectedClip(-1) })
                add(Tool("move_fwd", Icons.Default.KeyboardDoubleArrowRight) { vm.moveSelectedClip(1) })
                add(Tool("duplicate", Icons.Default.ContentCopy) { vm.duplicateSelected() })
                add(Tool("delete", Icons.Default.Delete) { vm.deleteSelected() })
            }
        }
        is Sel.Overlay -> {
            val o = vm.project.overlays.firstOrNull { it.id == s.id } ?: return emptyList()
            buildList {
                if (o.type == OverlayType.TEXT) {
                    add(Tool("edit", Icons.Default.Edit) { open("text_edit") })
                    add(Tool("style", Icons.Default.Palette) { open("text_style") })
                } else {
                    add(Tool("stickers", Icons.Default.EmojiEmotions) { open("sticker_replace") })
                }
                add(Tool("animation", Icons.Default.Movie) { open("animation") })
                add(Tool("split", Icons.Default.ContentCut) { vm.split() })
                add(Tool("duplicate", Icons.Default.ContentCopy) { vm.duplicateSelected() })
                add(Tool("delete", Icons.Default.Delete) { vm.deleteSelected() })
            }
        }
        Sel.Music -> listOf(
            Tool("volume", Icons.AutoMirrored.Filled.VolumeUp) { open("music") },
            Tool("replace", Icons.Default.SwapHoriz) { addMusic() },
            Tool("delete", Icons.Default.Delete) { vm.deleteSelected() },
        )
        Sel.None -> listOf(
            Tool("add_media", Icons.Default.AddPhotoAlternate) { addMedia() },
            Tool("text", Icons.Default.TextFields) { open("text_new") },
            Tool("stickers", Icons.Default.EmojiEmotions) { open("stickers") },
            Tool("music", Icons.Default.LibraryMusic) { addMusic() },
            Tool("ratio", Icons.Default.AspectRatio) { open("ratio") },
            Tool("filters", Icons.Default.FilterVintage) {
                vm.project.clips.getOrNull(vm.project.clipIndexAt(vm.playheadMs))?.let { vm.sel = Sel.Clip(it.id); open("filters") }
            },
        )
    }
}

@Composable
private fun ExportDialog(vm: EditorViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    var stage by remember { mutableStateOf("choose") } // choose | running | done | failed
    var progress by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf("") }
    var quality by remember { mutableIntStateOf(1080) }

    AlertDialog(
        onDismissRequest = { if (stage != "running") onClose() },
        containerColor = CF.Panel,
        title = { Text(t("export")) },
        text = {
            Column {
                when (stage) {
                    "choose" -> {
                        Text(t("quality"), color = CF.Muted)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(720, 1080).forEach { q ->
                                Chip("${q}p", quality == q) { quality = q }
                            }
                        }
                    }
                    "running" -> {
                        Text("${t("exporting")} $progress%")
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    "done" -> Text(t("export_done"))
                    else -> Text("${t("export_failed")}\n$error")
                }
            }
        },
        confirmButton = {
            when (stage) {
                "choose" -> TextButton(onClick = {
                    stage = "running"
                    vm.export(quality, { progress = it }, { result = it; stage = "done" }, { error = it; stage = "failed" })
                }) { Text(t("export")) }
                "done" -> TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, result)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(send, t_(lang, "share")))
                }) { Text(t("share")) }
                else -> {}
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (stage == "running") vm.cancelExport()
                onClose()
            }) { Text(if (stage == "running" || stage == "choose") t("cancel") else t("close")) }
        },
    )
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) CF.Accent else CF.Panel2)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Color(0xFF031A1F) else CF.Text, fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}
