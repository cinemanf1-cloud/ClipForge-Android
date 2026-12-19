package com.clipforge.app.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clipforge.app.data.Project
import com.clipforge.app.data.ProjectStore
import com.clipforge.app.t
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(store: ProjectStore, onOpen: (String?) -> Unit, onToggleLang: () -> Unit) {
    var projects by remember { mutableStateOf(store.list()) }
    var toDelete by remember { mutableStateOf<Project?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("◆ ClipForge", color = CF.Accent, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onToggleLang) {
                Icon(Icons.Default.Language, null, tint = CF.Text)
                Spacer(Modifier.width(6.dp))
                Text(t("language"), color = CF.Text)
            }
        }
        Text(t("app_tagline"), color = CF.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF22D3EE), Color(0xFF6D28D9))))
                .clickable { onOpen(null) },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(36.dp))
                Spacer(Modifier.width(10.dp))
                Text(t("new_project"), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(t("my_projects"), color = CF.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        if (projects.isEmpty()) {
            Text(t("no_projects"), color = CF.Muted, modifier = Modifier.padding(top = 24.dp))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(projects, key = { it.id }) { p ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CF.Panel)
                        .clickable { onOpen(p.id) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(CF.Panel2),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Movie, null, tint = CF.Accent) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name.ifBlank { t("untitled") }, color = CF.Text, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${fmtTime(p.totalMs)} · ${p.aspect} · " +
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(p.updatedAt)),
                            color = CF.Muted, fontSize = 12.sp,
                        )
                    }
                    IconButton(onClick = { toDelete = p }) {
                        Icon(Icons.Default.DeleteOutline, null, tint = CF.Muted)
                    }
                }
            }
        }
    }

    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(t("delete_project_q")) },
            text = { Text(p.name.ifBlank { t("untitled") }) },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(p.id)
                    projects = store.list()
                    toDelete = null
                }) { Text(t("delete"), color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(t("cancel")) } },
            containerColor = CF.Panel,
        )
    }
}

fun fmtTime(ms: Long): String {
    val s = (ms.coerceAtLeast(0) / 1000)
    val tenth = (ms.coerceAtLeast(0) % 1000) / 100
    return String.format(java.util.Locale.US, "%02d:%02d.%d", s / 60, s % 60, tenth)
}
