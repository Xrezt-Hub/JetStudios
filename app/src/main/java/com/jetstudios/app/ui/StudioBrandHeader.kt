package com.jetstudios.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors

/**
 * Clean-room geometric JetStudios emblem rendered via Compose Canvas
 * so it scales crisply at any DPI with zero raster blur.
 */
@Composable
fun JetStudiosLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1A2336), Color(0xFF0E131E)),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.26f, h * 0.26f),
        )

        val outerWing = Path().apply {
            moveTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.80f, h * 0.76f)
            lineTo(w * 0.50f, h * 0.61f)
            lineTo(w * 0.20f, h * 0.76f)
            close()
        }
        drawPath(
            path = outerWing,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF5A9CFF), ObsidianColors.Accent),
            ),
        )

        val rightFacet = Path().apply {
            moveTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.80f, h * 0.76f)
            lineTo(w * 0.50f, h * 0.61f)
            close()
        }
        drawPath(path = rightFacet, color = Color(0xFF82B7FF))

        val coreChevron = Path().apply {
            moveTo(w * 0.50f, h * 0.41f)
            lineTo(w * 0.60f, h * 0.54f)
            lineTo(w * 0.50f, h * 0.49f)
            lineTo(w * 0.40f, h * 0.54f)
            close()
        }
        drawPath(path = coreChevron, color = Color.White)
    }
}

@Composable
fun StudioBrandHeader(
    placeTitle: String,
    gpuBackend: String,
    onNewPlace: () -> Unit,
    onOpenPlace: () -> Unit,
    onSavePlace: () -> Unit,
    onInsertPart: () -> Unit,
    onToggleExplorer: () -> Unit,
    onToggleProperties: () -> Unit,
    onToggleOutput: () -> Unit,
    showExplorer: Boolean,
    showProperties: Boolean,
    showOutput: Boolean,
) {
    var activeGizmo by remember { mutableStateOf("Select") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianColors.Panel),
    ) {
        // Row 1: Brand mark, place name, live GPU badge, and project file actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            JetStudiosLogoMark(size = 26.dp)
            Text(
                text = "JetStudios",
                color = ObsidianColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Box(
                modifier = Modifier
                    .background(ObsidianColors.Card, RoundedCornerShape(6.dp))
                    .border(1.dp, ObsidianColors.Border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = placeTitle,
                    color = ObsidianColors.TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Box(
                modifier = Modifier
                    .background(Color(0x1E42C774), RoundedCornerShape(6.dp))
                    .border(1.dp, Color(0x5542C774), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = gpuBackend,
                    color = ObsidianColors.Success,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            ActionPill(icon = Icons.Outlined.Add, label = "New", onClick = onNewPlace)
            ActionPill(icon = Icons.Outlined.FolderOpen, label = "Open", onClick = onOpenPlace)
            ActionPill(icon = Icons.Outlined.Save, label = "Save", onClick = onSavePlace)
        }

        HorizontalDivider(color = ObsidianColors.Border.copy(alpha = 0.65f))

        // Row 2: Tool modes, part insertion, and dock panel toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Select", "Move", "Scale", "Rotate").forEach { mode ->
                val selected = activeGizmo == mode
                Box(
                    modifier = Modifier
                        .background(
                            if (selected) ObsidianColors.Accent.copy(alpha = 0.22f) else ObsidianColors.Card,
                            RoundedCornerShape(6.dp),
                        )
                        .border(
                            1.dp,
                            if (selected) ObsidianColors.Accent else ObsidianColors.Border,
                            RoundedCornerShape(6.dp),
                        )
                        .clickable { activeGizmo = mode }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = mode,
                        color = if (selected) Color.White else ObsidianColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }

            ActionPill(
                icon = Icons.Outlined.Add,
                label = "Part",
                onClick = onInsertPart,
                accent = true,
            )

            Spacer(modifier = Modifier.weight(1f))

            DockToggleChip(label = "Explorer", active = showExplorer, onClick = onToggleExplorer)
            DockToggleChip(label = "Props", active = showProperties, onClick = onToggleProperties)
            DockToggleChip(label = "Output", active = showOutput, onClick = onToggleOutput)
        }
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    accent: Boolean = false,
) {
    val bg = if (accent) ObsidianColors.Accent else ObsidianColors.Card
    val borderColor = if (accent) ObsidianColors.Accent else ObsidianColors.Border
    val fg = if (accent) Color.White else ObsidianColors.TextPrimary

    Row(
        modifier = Modifier
            .background(bg, RoundedCornerShape(7.dp))
            .border(1.dp, borderColor, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun DockToggleChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .background(
                if (active) Color(0xFF1D2638) else Color.Transparent,
                RoundedCornerShape(6.dp),
            )
            .border(
                1.dp,
                if (active) ObsidianColors.Accent.copy(alpha = 0.7f) else ObsidianColors.Border,
                RoundedCornerShape(6.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = if (active) ObsidianColors.TextPrimary else ObsidianColors.TextMuted,
            fontSize = 11.sp,
        )
    }
}
