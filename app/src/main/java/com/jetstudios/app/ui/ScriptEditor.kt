package com.jetstudios.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors

data class ScriptTab(val id: String, val name: String, val source: String)

private val Token = Regex(
    """(--\[\[[\s\S]*?(\]\]|$)|--[^\n]*)""" + // 1, 2: comments
        """|("(\\.|[^"\\\n])*"?|'(\\.|[^'\\\n])*'?)""" + // 3: strings
        """|\b(and|break|continue|do|else|elseif|end|false|for|function|if|in|local|nil|not|or|repeat|return|then|true|until|while|type|export)\b""" + // 6: keywords
        """|\b(\d+(\.\d+)?)\b""" + // 7: numbers
        """|\b(print|warn|error|pairs|ipairs|tostring|tonumber|math|string|table|pcall|require|game|workspace|script|task)\b""", // 9: builtins
)

private val Highlight = VisualTransformation { text ->
    val builder = AnnotatedString.Builder(text.text)
    Token.findAll(text.text).forEach { match ->
        val color = when {
            match.groups[1] != null -> Color(0xFF6A7385)
            match.groups[3] != null -> Color(0xFF9FD48A)
            match.groups[6] != null -> Color(0xFFD58CF0)
            match.groups[7] != null -> Color(0xFFF5A055)
            else -> Color(0xFF66B7F5)
        }
        builder.addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
    }
    TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
}

@Composable
fun ScriptEditor(
    tabs: List<ScriptTab>,
    activeId: String,
    onSelect: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onChange: (String, String) -> Unit,
    onRun: (String) -> Unit,
) {
    val tab = tabs.firstOrNull { it.id == activeId } ?: return
    val style = TextStyle(
        color = ObsidianColors.TextPrimary,
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    )
    Column(Modifier.fillMaxSize().background(ObsidianColors.Canvas).pointerInput(Unit) {}) {
        Row(Modifier.fillMaxWidth().background(ObsidianColors.Panel), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                tabs.forEach {
                    Row(
                        Modifier.background(if (it.id == activeId) ObsidianColors.Selected else Color.Transparent)
                            .clickable { onSelect(it.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(it.name, color = ObsidianColors.TextPrimary, fontSize = 12.sp)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.clickable { onCloseTab(it.id) }) {
                            GlyphIcon(Glyph.Close, ObsidianColors.TextMuted, size = 12.dp)
                        }
                    }
                }
            }
            StudioButton("Run", Modifier.padding(4.dp), Glyph.Play) { onRun(tab.source) }
        }
        Row(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(8.dp)) {
            Text(
                (1..tab.source.count { it == '\n' } + 1).joinToString("\n"),
                style = style.copy(color = ObsidianColors.TextMuted),
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                BasicTextField(
                    value = tab.source,
                    onValueChange = { onChange(tab.id, it) },
                    textStyle = style,
                    cursorBrush = SolidColor(Color.White),
                    visualTransformation = Highlight,
                )
            }
        }
    }
}
