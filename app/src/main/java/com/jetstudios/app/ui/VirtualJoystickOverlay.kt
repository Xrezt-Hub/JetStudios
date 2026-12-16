package com.jetstudios.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.jetstudios.app.ui.theme.ObsidianColors
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun VirtualJoystickOverlay(
    modifier: Modifier = Modifier,
    onMove: (strafe: Float, forward: Float) -> Unit,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }
    val maxRadiusPx = 96f

    LaunchedEffect(active) {
        while (active) {
            val sx = (knobOffset.x / maxRadiusPx).coerceIn(-1f, 1f)
            val fy = (-knobOffset.y / maxRadiusPx).coerceIn(-1f, 1f)
            if (hypot(sx.toDouble(), fy.toDouble()) > 0.08) {
                onMove(sx, fy)
            }
            delay(16L)
        }
    }

    Box(
        modifier = modifier
            .size(116.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { active = true },
                    onDragEnd = {
                        active = false
                        knobOffset = Offset.Zero
                    },
                    onDragCancel = {
                        active = false
                        knobOffset = Offset.Zero
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = knobOffset + dragAmount
                        val dist = hypot(next.x.toDouble(), next.y.toDouble()).toFloat()
                        knobOffset = if (dist > maxRadiusPx) {
                            Offset(next.x / dist * maxRadiusPx, next.y / dist * maxRadiusPx)
                        } else {
                            next
                        }
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.44f
            drawCircle(
                color = Color(0xAA111319),
                radius = outerR,
                center = center,
            )
            drawCircle(
                color = ObsidianColors.Border,
                radius = outerR,
                center = center,
                style = Stroke(width = 2.5f),
            )
            drawCircle(
                color = if (active) ObsidianColors.Accent else Color(0xCC9AA4B6),
                radius = outerR * 0.36f,
                center = center + knobOffset * 0.52f,
            )
        }
    }
}
