package com.jetstudios.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ObsidianColors {
    val Canvas = Color(0xFF07080B)
    val Panel = Color(0xFF111319)
    val Card = Color(0xFF171A23)
    val Border = Color(0xFF252A37)
    val Accent = Color(0xFF2F7CF6)
    val TextPrimary = Color(0xFFF2F5FA)
    val TextMuted = Color(0xFF9AA4B6)
    val Success = Color(0xFF42C774)
    val Danger = Color(0xFFE05263)
}

private val JetDarkScheme = darkColorScheme(
    primary = ObsidianColors.Accent,
    onPrimary = Color.White,
    background = ObsidianColors.Canvas,
    onBackground = ObsidianColors.TextPrimary,
    surface = ObsidianColors.Panel,
    onSurface = ObsidianColors.TextPrimary,
    surfaceVariant = ObsidianColors.Card,
    onSurfaceVariant = ObsidianColors.TextMuted,
    outline = ObsidianColors.Border,
    error = ObsidianColors.Danger,
)

@Composable
fun JetStudiosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JetDarkScheme,
        content = content,
    )
}
