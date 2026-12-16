package com.jetstudios.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Orientation indicator: the world axes as the camera sees them, plus view shortcuts. */
@Composable
fun ViewCube(yaw: Float, pitch: Float, onView: (yaw: Float, pitch: Float) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Canvas(Modifier.size(64.dp)) {
            val center = Offset(size.width / 2, size.height / 2)
            val length = size.width * 0.42f
            val sy = sin(yaw)
            val cy = cos(yaw)
            val sp = sin(pitch)
            val cp = cos(pitch)
            // Camera right and up vectors in world space.
            val right = floatArrayOf(-sy, 0f, cy)
            val up = floatArrayOf(-cy * sp, cp, -sy * sp)
            listOf(Color(0xFFF2594F), Color(0xFF4FE06A), Color(0xFF4C8BFF)).forEachIndexed { axis, color ->
                val end = center + Offset(right[axis] * length, -up[axis] * length)
                drawLine(color, center, end, strokeWidth = 5f)
                drawCircle(color, 6f, end)
            }
        }
        val half = (PI / 2).toFloat()
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Face("Top") { onView(-half, -1.45f) }
            Face("Front") { onView(-half, -0.25f) }
            Face("Left") { onView(0f, -0.25f) }
        }
    }
}

@Composable
private fun Face(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color(0xFF15161C),
        fontSize = 10.sp,
        modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xCCE6E9F0))
            .clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 3.dp),
    )
}
