package com.jetstudios.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors

@Composable
fun Wordmark(size: Int = 24) {
    Text(
        "JetStudios",
        color = ObsidianColors.TextPrimary,
        fontFamily = FontFamily.Cursive,
        fontStyle = FontStyle.Italic,
        fontSize = size.sp,
    )
}

/** Rounded button with an optional icon, as used on the home screen and toolbars. */
@Composable
fun StudioButton(
    label: String,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val foreground = if (filled) Color(0xFF0B0C10) else ObsidianColors.TextPrimary
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) ObsidianColors.TextPrimary else ObsidianColors.Card)
            .border(1.dp, ObsidianColors.Border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            GlyphIcon(glyph, foreground, size = 16.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = foreground, fontSize = 13.sp, maxLines = 1)
    }
}

/** Compact text input. */
@Composable
fun StudioField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianColors.Card)
            .border(1.dp, ObsidianColors.Border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        if (value.isEmpty()) Text(hint, color = ObsidianColors.TextMuted, fontSize = 12.sp, maxLines = 1)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = ObsidianColors.TextPrimary, fontSize = 12.sp),
            cursorBrush = SolidColor(Color.White),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
