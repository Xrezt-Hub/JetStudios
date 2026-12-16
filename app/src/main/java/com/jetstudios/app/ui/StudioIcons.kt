package com.jetstudios.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Line icons drawn for JetStudios on a 24x24 grid. */
object Glyph {
    const val Globe = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0 M3 12h18 M12 3c-5 5 -5 13 0 18 M12 3c5 5 5 13 0 18"
    const val Users = "M6 8a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0 M3 20c0 -8 13 -8 13 0 M16 5c3 1 3 5 0 6 M18 14c2 1 3 3 3 6"
    const val Bulb = "M8 15c-5 -4 -2 -12 4 -12s9 8 4 12v2h-8z M9 21h6"
    const val Stripes = "M4 10l6 -6 M4 16l12 -12 M6 20l14 -14 M12 20l8 -8 M18 20l2 -2"
    const val Download = "M9 4h6 M9 8h6v4h4l-7 8l-7 -8h4z"
    const val Cubes = "M12 3l4 2.3v4.6l-4 2.3l-4 -2.3v-4.6z M7 12l4 2.3v4.4l-4 2.3l-4 -2.3v-4.4z M17 12l4 2.3v4.4l-4 2.3l-4 -2.3v-4.4z"
    const val Server = "M4 4h16v7h-16z M4 13h16v7h-16z M8 7.5h.1 M8 16.5h.1"
    const val ServerScript = "M4 4h16v7h-16z M12 20h-8v-7h9 M8 7.5h.1 M8 16.5h.1 M16 16l2 2l4 -4"
    const val Dashboard = "M4 4h7v9h-7z M13 4h7v5h-7z M13 11h7v9h-7z M4 15h7v5h-7z"
    const val Backpack = "M5 10c0 -8 14 -8 14 0v11h-14z M9 4c0 -2 6 -2 6 0 M8 21v-7h8v7 M8 17h8"
    const val UserCog = "M6 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0 M3 21c0 -5 4 -7 8 -6 M15 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0 M18 13v2 M18 21v2"
    const val Team = "M9 7a3 3 0 1 0 6 0a3 3 0 1 0 -6 0 M7 21c0 -8 10 -8 10 0 M2 18c0 -4 3 -5 5 -4 M22 18c0 -4 -3 -5 -5 -4 M3 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0 M17 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0"
    const val Speaker = "M4 9h4l5 -5v16l-5 -5h-4z M16 8c3 2 3 6 0 8 M19 5c5 4 5 10 0 14"
    const val Chat = "M3 4h12v10h-8l-4 4z M18 9h3v12l-4 -3h-8v-2"
    const val Cube = "M12 3l8 4.5v9l-8 4.5l-8 -4.5v-9z M4 7.5l8 4.5l8 -4.5 M12 12v9"
    const val Flag = "M5 21v-17 M5 4h13l-3 4.5l3 4.5h-13"
    const val Script = "M6 3h9l4 4v14h-13z M14 3v5h5 M10 12l-2 2.5l2 2.5 M14 12l2 2.5l-2 2.5"
    const val Module = "M4 4h16v16h-16z M9 9h6v6h-6z"
    const val Folder = "M3 6h6l2 2.5h10v11h-18z"
    const val Model = "M4 4h7v7h-7z M13 13h7v7h-7z M13 7h4v4 M7 13v4h4"
    const val File = "M6 3h9l4 4v14h-13z M14 3v5h5"
    const val Camera = "M3 7h13v11h-13z M16 11l5 -3v9l-5 -3"
    const val Mountain = "M2 20l7 -14l5 10l3 -5l5 9z"

    const val Plus = "M12 5v14 M5 12h14"
    const val Minus = "M5 12h14"
    const val Close = "M6 6l12 12 M18 6l-12 12"
    const val Home = "M4 11l8 -8l8 8v10h-5v-7h-6v7h-5z"
    const val Clock = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0 M12 7v5l3 2"
    const val Search = "M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0 M20 20l-4 -4"
    const val Play = "M8 5l11 7l-11 7z"
    const val Undo = "M9 7l-5 5l5 5 M4 12h10c8 0 8 8 1 8"
    const val Redo = "M15 7l5 5l-5 5 M20 12h-10c-8 0 -8 8 -1 8"
    const val Copy = "M9 9h11v11h-11z M5 15h-1v-11h11v1"
    const val Trash = "M4 7h16 M9 7v-3h6v3 M6 7l1 14h10l1 -14 M10 11v6 M14 11v6"
    const val Cursor = "M5 3l14 8l-6 2l-2 7z"
    const val Move = "M12 3v18 M3 12h18 M9 6l3 -3l3 3 M9 18l3 3l3 -3 M6 9l-3 3l3 3 M18 9l3 3l-3 3"
    const val Scale = "M4 14h6v6h-6z M10 14l10 -10 M13 4h7v7"
    const val Rotate = "M20 12a8 8 0 1 1 -3 -6.2 M17 2v4h-4"
    const val Palette = "M12 3c-12 0 -12 18 0 18c3 0 1 -4 3 -5s6 1 6 -4c0 -5 -4 -9 -9 -9z M8 9h.1 M12 7h.1 M16 9h.1 M7 14h.1"
    const val Anchor = "M10 5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0 M12 7v14 M8 11h8 M4 14c1 9 15 9 16 0"
    const val Explorer = "M4 6h.1 M8 6h12 M8 12h.1 M12 12h8 M8 18h.1 M12 18h8"
    const val Sliders = "M4 7h10 M18 7h2 M14 5v4 M4 17h4 M12 17h8 M8 15v4"
    const val Terminal = "M3 4h18v16h-18z M7 9l3 3l-3 3 M12 15h5"
    const val Magnet = "M5 4v9c0 10 14 10 14 0v-9h-5v9c0 3 -4 3 -4 0v-9z M5 8h5 M14 8h5"
    const val PopOut = "M10 5h-5v14h14v-5 M14 4h6v6 M20 4l-9 9"
    const val ChevronRight = "M9 6l6 6l-6 6"
    const val ChevronDown = "M6 9l6 6l6 -6"
    const val ChevronUp = "M6 15l6 -6l6 6"
}

private val Blue = Color(0xFF5B9DF9)
private val Green = Color(0xFF4FCB8D)
private val Yellow = Color(0xFFF7C948)
private val Orange = Color(0xFFF5A055)
private val Red = Color(0xFFF07178)
private val Purple = Color(0xFFB58CF0)
private val Pale = Color(0xFFC9CCD6)

/** Icon and colour used in the Explorer for a class name. */
fun classGlyph(className: String): Pair<String, Color> = when (className) {
    "Workspace" -> Glyph.Globe to Blue
    "Players" -> Glyph.Users to Green
    "Lighting" -> Glyph.Bulb to Yellow
    "MaterialService" -> Glyph.Stripes to Orange
    "ReplicatedFirst" -> Glyph.Download to Blue
    "ReplicatedStorage" -> Glyph.Cubes to Blue
    "ServerScriptService" -> Glyph.ServerScript to Green
    "ServerStorage" -> Glyph.Server to Green
    "StarterGui" -> Glyph.Dashboard to Orange
    "StarterPack" -> Glyph.Backpack to Yellow
    "StarterPlayer" -> Glyph.UserCog to Yellow
    "Teams" -> Glyph.Team to Red
    "SoundService", "Sound" -> Glyph.Speaker to Blue
    "TextChatService", "Chat" -> Glyph.Chat to Pale
    "Part", "MeshPart", "WedgePart", "CornerWedgePart", "Seat", "VehicleSeat" -> Glyph.Cube to Purple
    "SpawnLocation" -> Glyph.Flag to Green
    "Script" -> Glyph.Script to Green
    "LocalScript" -> Glyph.Script to Blue
    "ModuleScript" -> Glyph.Module to Purple
    "Folder" -> Glyph.Folder to Yellow
    "Model" -> Glyph.Model to Orange
    "Camera" -> Glyph.Camera to Pale
    "Terrain" -> Glyph.Mountain to Green
    else -> Glyph.File to Pale
}

@Composable
fun GlyphIcon(path: String, tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    val vector = remember(path, tint) {
        ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            stroke = SolidColor(tint),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }
    Image(rememberVectorPainter(vector), contentDescription = null, modifier = modifier.size(size))
}
