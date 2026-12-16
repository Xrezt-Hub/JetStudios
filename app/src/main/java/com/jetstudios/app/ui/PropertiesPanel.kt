package com.jetstudios.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors
import kotlin.math.roundToInt

/** Editor material names with their Roblox Enum.Material values. */
val Materials = listOf("Smooth" to 272, "Studded" to 256, "Metallic" to 1088, "Matte" to 1312)

val Swatches = listOf("A3A2A5", "E74C3C", "F39C12", "F1C40F", "2ECC71", "3498DB", "9B59B6", "FFFFFF", "222222")

fun rgbOf(color: List<Float>): List<Int> =
    List(3) { (color.getOrElse(it) { 0.64f } * 255).roundToInt().coerceIn(0, 255) }

private fun hexOf(rgb: List<Int>) = rgb.joinToString("") { "%02X".format(it) }

@Composable
fun PropertiesPanel(part: PartInspectorDto?, onApply: (PartInspectorDto) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (part == null) {
            Text("Tap a part or pick it in the Explorer.", color = ObsidianColors.TextMuted, fontSize = 12.sp)
            return@Column
        }
        Text("${part.className} \"${part.name}\"", color = ObsidianColors.TextPrimary, fontSize = 12.sp)
        if (!part.isPart) return@Column

        var name by remember(part) { mutableStateOf(part.name) }
        var pos by remember(part) { mutableStateOf(part.position.map { it.toString() }) }
        var size by remember(part) { mutableStateOf(part.size.map { it.toString() }) }
        var anchored by remember(part) { mutableStateOf(part.anchored) }
        var material by remember(part) { mutableStateOf(part.material) }
        var rgb by remember(part) { mutableStateOf(rgbOf(part.color).map { it.toString() }) }
        var hex by remember(part) { mutableStateOf(hexOf(rgbOf(part.color))) }

        fun channels() = rgb.map { (it.toIntOrNull() ?: 0).coerceIn(0, 255) }

        fun apply() = onApply(
            part.copy(
                name = name,
                position = pos.mapIndexed { i, v -> v.toFloatOrNull() ?: part.position[i] },
                size = size.mapIndexed { i, v -> v.toFloatOrNull() ?: part.size[i] },
                color = channels().map { it / 255f },
                anchored = anchored,
                material = material,
            ),
        )

        Label("Name")
        StudioField(name, { name = it }, Modifier.fillMaxWidth())
        Label("Position (X, Y, Z)")
        VectorRow(pos) { pos = it }
        Label("Size (X, Y, Z)")
        VectorRow(size) { size = it }

        Label("Material")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Materials.forEach { (label, value) ->
                Chip(label, material == value) {
                    material = value
                    apply()
                }
            }
        }

        Label("Color")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Swatches.forEach { swatch ->
                Box(
                    Modifier.size(26.dp).clip(CircleShape)
                        .background(Color(0xFF000000 or swatch.toLong(16)))
                        .border(1.dp, ObsidianColors.Border, CircleShape)
                        .clickable {
                            hex = swatch
                            rgb = swatch.chunked(2).map { it.toInt(16).toString() }
                            apply()
                        },
                )
            }
        }
        Label("RGB (0 to 255)")
        VectorRow(rgb) {
            rgb = it
            hex = hexOf(it.map { v -> (v.toIntOrNull() ?: 0).coerceIn(0, 255) })
        }
        Label("Hex")
        StudioField(hex, { typed ->
            hex = typed.take(6).uppercase()
            val value = hex.takeIf { it.length == 6 }?.toIntOrNull(16)
            if (value != null) rgb = listOf(16, 8, 0).map { ((value shr it) and 255).toString() }
        }, Modifier.fillMaxWidth())

        Chip(if (anchored) "Anchored: on" else "Anchored: off", anchored) {
            anchored = !anchored
            apply()
        }
        StudioButton("Apply Changes", Modifier.fillMaxWidth(), filled = true) { apply() }
    }
}

@Composable
private fun Label(text: String) = Text(text, color = ObsidianColors.TextMuted, fontSize = 11.sp)

@Composable
private fun VectorRow(values: List<String>, onChange: (List<String>) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        values.forEachIndexed { i, v ->
            StudioField(v, { typed -> onChange(values.toMutableList().also { it[i] = typed }) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Chip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = ObsidianColors.TextPrimary,
        fontSize = 11.sp,
        modifier = Modifier.clip(RoundedCornerShape(7.dp))
            .background(if (active) ObsidianColors.Accent else ObsidianColors.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    )
}
