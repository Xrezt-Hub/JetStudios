package com.jetstudios.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ObsidianColors {
    val Canvas = Color(0xFF08080A)
    val Panel = Color(0xFF0D0E12)
    val Card = Color(0xFF15161C)
    val Border = Color(0xFF23252D)
    val Selected = Color(0xFF1E2130)
    val Accent = Color(0xFF6C7BE0)
    val TextPrimary = Color(0xFFF1F2F6)
    val TextMuted = Color(0xFF8A8D99)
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
    surfaceContainer = ObsidianColors.Card,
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
