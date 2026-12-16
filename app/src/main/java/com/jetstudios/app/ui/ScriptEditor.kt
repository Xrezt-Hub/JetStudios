package com.jetstudios.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors

@Composable
fun ScriptEditor(code: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    val style = TextStyle(
        color = ObsidianColors.TextPrimary,
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    )
    Column(Modifier.fillMaxSize().background(ObsidianColors.Canvas).pointerInput(Unit) {}) {
        Row(
            Modifier.fillMaxWidth().background(ObsidianColors.Panel).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Script.luau", style = style)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close") }
        }
        Row(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(8.dp)) {
            Text(
                (1..code.count { it == '\n' } + 1).joinToString("\n"),
                style = style.copy(color = ObsidianColors.TextMuted),
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                BasicTextField(
                    value = code,
                    onValueChange = onChange,
                    textStyle = style,
                    cursorBrush = SolidColor(Color.White),
                )
            }
        }
    }
}
