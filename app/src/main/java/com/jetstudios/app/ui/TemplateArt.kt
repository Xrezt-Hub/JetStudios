package com.jetstudios.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

data class Template(val id: String, val title: String, val category: String)

val Templates = listOf(
    Template("baseplate", "Baseplate", "Blank"),
    Template("classic", "Classic Baseplate", "Blank"),
    Template("flat", "Flat Terrain", "Blank"),
    Template("platformer", "Platformer", "Gameplay"),
    Template("lasertag", "Laser Tag", "Gameplay"),
    Template("obby", "Classic Obby", "Gameplay"),
    Template("racing", "Racing", "Gameplay"),
    Template("village", "Village", "Themed"),
    Template("castle", "Castle", "Themed"),
    Template("suburban", "Suburban", "Themed"),
    Template("island", "Pirate Island", "Themed"),
    Template("starting", "Starting Place", "Themed"),
)

/** Small flat illustration for a template card. Coordinates are in a 100x100 box. */
@Composable
fun TemplateArt(id: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.width / 100f
        fun box(x: Float, y: Float, w: Float, h: Float, c: Color) =
            drawRect(c, Offset(x * u, y * u), Size(w * u, h * u))
        fun poly(c: Color, vararg p: Float) {
            val path = Path().apply {
                moveTo(p[0] * u, p[1] * u)
                for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
                close()
            }
            drawPath(path, c)
        }

        drawRect(Brush.verticalGradient(listOf(Color(0xFF4A9BD4), Color(0xFFBBD9E6))))
        val ground = when (id) {
            "baseplate" -> Color(0xFF7C8490)
            "classic" -> Color(0xFF6B6669)
            "lasertag" -> Color(0xFF8A8D94)
            "platformer" -> Color(0xFF2A2C36)
            "obby" -> Color(0xFFC9CDD4)
            "island" -> Color(0xFF2486B5)
            else -> Color(0xFF5E8C3A)
        }
        box(0f, 55f, 100f, 45f, ground)

        fun house(x: Float, y: Float, w: Float, wall: Color) {
            box(x, y, w, w * 0.7f, wall)
            poly(Color(0xFF8C332A), x - 3, y, x + w / 2, y - w * 0.45f, x + w + 3, y)
            box(x + w * 0.4f, y + w * 0.35f, w * 0.2f, w * 0.35f, Color(0xFF5A3A20))
        }
        fun tree(x: Float, y: Float) {
            box(x - 1.5f, y, 3f, 10f, Color(0xFF6B4423))
            poly(Color(0xFF235C2E), x - 9, y + 2, x, y - 22, x + 9, y + 2)
        }

        when (id) {
            "baseplate" -> {
                poly(Color(0xFFD5D8E0), 50f, 64f, 70f, 73f, 50f, 82f, 30f, 73f)
                drawCircle(Color(0xFF15161C), 4f * u, Offset(50f * u, 73f * u))
            }
            "classic" -> for (x in 0..9) for (y in 0..4) {
                drawCircle(Color(0x33FFFFFF), 2.2f * u, Offset((x * 10 + 5) * u, (y * 9 + 60) * u))
            }
            "flat" -> for (x in 0..24) box(x * 4f, 52f + (x % 3), 1f, 5f, Color(0xFF497A2C))
            "platformer" -> {
                box(10f, 74f, 30f, 7f, Color(0xFF7A42B3))
                box(42f, 58f, 24f, 7f, Color(0xFF1F9E99))
                box(68f, 40f, 24f, 7f, Color(0xFF7A42B3))
                box(20f, 62f, 8f, 12f, Color(0xFFF1F2F6))
            }
            "lasertag" -> {
                box(8f, 45f, 18f, 30f, Color(0xFFCC2E2E))
                box(74f, 45f, 18f, 30f, Color(0xFF2966D9))
                box(40f, 66f, 22f, 14f, Color.White)
                box(26f, 58f, 48f, 2f, Color(0xFFFF4FD8))
            }
            "obby" -> for (i in 0..5) {
                val w = 46f - i * 6f
                box(50f - w / 2, 82f - i * 11f, w, 5f, if (i % 2 == 0) Color(0xFF7A42B3) else Color(0xFF9AA0AC))
            }
            "racing" -> {
                poly(Color(0xFF25272E), 36f, 55f, 64f, 55f, 96f, 100f, 4f, 100f)
                box(34f, 70f, 32f, 11f, Color(0xFF2966D9))
                box(42f, 63f, 16f, 8f, Color(0xFF8FB8F5))
                box(30f, 76f, 9f, 11f, Color(0xFF101115))
                box(61f, 76f, 9f, 11f, Color(0xFF101115))
            }
            "village" -> {
                house(12f, 52f, 32f, Color(0xFFD4C29E))
                house(58f, 62f, 24f, Color(0xFFD4C29E))
                tree(90f, 50f)
            }
            "castle" -> {
                val stone = Color(0xFF85858A)
                box(24f, 44f, 52f, 32f, stone)
                box(12f, 30f, 16f, 46f, stone)
                box(72f, 30f, 16f, 46f, stone)
                for (x in listOf(12f, 22f, 72f, 82f)) box(x, 24f, 6f, 7f, stone)
                box(42f, 58f, 16f, 18f, Color(0xFF4A2F1A))
                box(0f, 80f, 100f, 10f, Color(0xFF1F74B3))
                box(42f, 76f, 16f, 18f, Color(0xFF73492A))
            }
            "suburban" -> {
                house(14f, 46f, 30f, Color.White)
                tree(70f, 48f)
                box(0f, 74f, 100f, 20f, Color(0xFF25272E))
                for (x in 0..5) box(x * 18f + 4, 83f, 9f, 2f, Color(0xFFF2CC33))
                box(52f, 70f, 30f, 10f, Color.White)
                box(58f, 63f, 16f, 8f, Color(0xFFBBD9E6))
            }
            "island" -> {
                poly(Color(0xFFDBC280), 6f, 72f, 24f, 56f, 52f, 60f, 62f, 72f)
                tree(30f, 46f)
                poly(Color(0xFF73492A), 56f, 70f, 94f, 70f, 86f, 82f, 64f, 82f)
                box(74f, 30f, 2f, 40f, Color(0xFF73492A))
                poly(Color.White, 76f, 32f, 92f, 60f, 76f, 60f)
            }
            else -> {
                house(30f, 50f, 36f, Color(0xFF73492A))
                for (x in 0..8) box(x * 12f + 2, 80f, 3f, 12f, Color(0xFF73492A))
                box(0f, 83f, 100f, 2f, Color(0xFF73492A))
                tree(14f, 52f)
            }
        }
    }
}
