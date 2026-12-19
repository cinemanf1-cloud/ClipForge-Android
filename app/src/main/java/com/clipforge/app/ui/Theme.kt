package com.clipforge.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object CF {
    val Accent = Color(0xFF22D3EE)
    val Bg = Color(0xFF0E0E10)
    val Panel = Color(0xFF17171A)
    val Panel2 = Color(0xFF1F1F23)
    val Border = Color(0xFF2A2A30)
    val Text = Color(0xFFECECEF)
    val Muted = Color(0xFF8B8B95)
    val ClipVideo = Color(0xFF1E6F86)
    val ClipImage = Color(0xFF2F6B4F)
    val ClipText = Color(0xFF9A5B12)
    val ClipSticker = Color(0xFF8A2E6B)
    val ClipAudio = Color(0xFF5B3E99)
}

@Composable
fun ClipForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = CF.Accent,
            onPrimary = Color(0xFF031A1F),
            background = CF.Bg,
            surface = CF.Panel,
            surfaceVariant = CF.Panel2,
            onSurface = CF.Text,
            onBackground = CF.Text,
            outline = CF.Border,
            secondary = CF.Accent,
        ),
        content = content,
    )
}
