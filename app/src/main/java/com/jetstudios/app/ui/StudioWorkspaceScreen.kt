package com.jetstudios.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.engine.NativeBridge
import com.jetstudios.app.ui.theme.ObsidianColors
import kotlinx.coroutines.delay

private const val UI_SCALE = 0.75f // lower = smaller UI

@Composable
fun StudioWorkspaceScreen(
    viewModel: StudioViewModel,
    onNewPlace: () -> Unit,
    onOpenPlace: () -> Unit,
    onSavePlace: () -> Unit,
) {
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * UI_SCALE, base.fontScale)) {
        Workspace(viewModel, onNewPlace, onOpenPlace, onSavePlace)
    }
}

@Composable
private fun Workspace(
    viewModel: StudioViewModel,
    onNewPlace: () -> Unit,
    onOpenPlace: () -> Unit,
    onSavePlace: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    var splash by rememberSaveable { mutableStateOf(true) }
    var explorerWidth by rememberSaveable { mutableStateOf(190f) }
    var propsWidth by rememberSaveable { mutableStateOf(220f) }
    var showScript by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("print(\"Hello from JetStudios\")") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var search by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        delay(1200)
        splash = false
    }
    if (splash) {
        Column(
            Modifier.fillMaxSize().background(ObsidianColors.Canvas),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            JetStudiosLogoMark(size = 88.dp)
            Spacer(Modifier.height(12.dp))
            Text("JetStudios", color = ObsidianColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        return
    }

    Column(Modifier.fillMaxSize().background(ObsidianColors.Canvas)) {
        StudioBrandHeader(
            placeTitle = state.placeTitle,
            gpuBackend = state.gpuBackend,
            onNewPlace = onNewPlace,
            onOpenPlace = onOpenPlace,
            onSavePlace = onSavePlace,
            onInsertPart = viewModel::insertPart,
            onToggleExplorer = viewModel::toggleExplorer,
            onToggleProperties = viewModel::toggleProperties,
            onToggleOutput = viewModel::toggleOutput,
            showExplorer = state.showExplorer,
            showProperties = state.showProperties,
            showOutput = state.showOutput,
        )

        Row(Modifier.weight(1f).fillMaxWidth()) {
            if (state.showExplorer) {
                Column(
                    Modifier.width(explorerWidth.dp).fillMaxHeight()
                        .background(ObsidianColors.Panel)
                        .verticalScroll(rememberScrollState()).padding(8.dp),
                ) {
                    Title("🗂️ EXPLORER")
                    OutlinedTextField(
                        search, { search = it },
                        placeholder = { Text("🔍 Search") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.explorerNodes.filter { matches(it, search) }.forEach {
                        ExplorerRow(it, 0, search, state.selected?.id, viewModel::selectInstance)
                    }
                }
                PanelHandle { dx ->
                    explorerWidth = (explorerWidth + dx).coerceAtMost(320f)
                    if (explorerWidth < 120f) {
                        explorerWidth = 190f
                        viewModel.toggleExplorer()
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxHeight()) {
                ViewportSurfaceHost(
                    modifier = Modifier.fillMaxSize(),
                    onGpuStatus = viewModel::onGpuReady,
                    onGizmoDragEnd = viewModel::onGizmoDragEnd,
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Pill("✥ Move", state.gizmoMode == 1) { viewModel.setGizmoMode(1) }
                    Pill("⤢ Scale", state.gizmoMode == 2) { viewModel.setGizmoMode(2) }
                    Pill("🔄 Rotate", state.gizmoMode == 3) { viewModel.setGizmoMode(3) }
                    Pill("🚫 Off", state.gizmoMode == 0) { viewModel.setGizmoMode(0) }
                    Pill("🧲 Snap", state.snapEnabled) { viewModel.toggleSnap() }
                    Pill("↩️", enabled = state.canUndo) { viewModel.undo() }
                    Pill("↪️", enabled = state.canRedo) { viewModel.redo() }
                    Pill("📜 Script") { showScript = true }
                }
                Box(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    VirtualJoystickOverlay(onMove = { x, y ->
                        if (NativeBridge.isLoaded) NativeBridge.nativeCameraMove(x, y, 0f)
                    })
                }
                Column(
                    Modifier.align(Alignment.BottomEnd).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Pill("⬆️") { if (NativeBridge.isLoaded) NativeBridge.nativeCameraMove(0f, 0f, 0.65f) }
                    Pill("⬇️") { if (NativeBridge.isLoaded) NativeBridge.nativeCameraMove(0f, 0f, -0.65f) }
                }
                if (showScript) ScriptEditor(code, { code = it }, { showScript = false })
            }

            if (state.showProperties) {
                PanelHandle { dx ->
                    propsWidth = (propsWidth - dx).coerceAtMost(360f)
                    if (propsWidth < 140f) {
                        propsWidth = 220f
                        viewModel.toggleProperties()
                    }
                }
                Column(
                    Modifier.width(propsWidth.dp).fillMaxHeight()
                        .background(ObsidianColors.Panel)
                        .verticalScroll(rememberScrollState()).padding(8.dp),
                ) {
                    Title("⚙️ PROPERTIES")
                    val part = state.selected
                    if (part == null) {
                        Text("Select an instance in Explorer.", color = ObsidianColors.TextMuted, fontSize = 12.sp)
                    } else {
                        Properties(part, viewModel)
                    }
                }
            }
        }

        if (state.showOutput) {
            HorizontalDivider(color = ObsidianColors.Border)
            Column(
                Modifier.fillMaxWidth().height(90.dp)
                    .background(ObsidianColors.Panel).padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Info", "Warn", "Error").forEach { level ->
                        Pill(level, filter == level) { filter = level }
                    }
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(state.logs.filter { filter == "All" || levelOf(it) == filter }) { line ->
                        Text(
                            line,
                            color = when (levelOf(line)) {
                                "Error" -> Color(0xFFFF6B6B)
                                "Warn" -> Color(0xFFFFC857)
                                else -> ObsidianColors.TextPrimary
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

private fun levelOf(line: String) = when {
    line.startsWith("[Error]") || line.contains("ERR:") -> "Error"
    line.startsWith("[Warn]") -> "Warn"
    else -> "Info"
}

private fun matches(node: ExplorerNodeDto, query: String): Boolean =
    node.name.contains(query, ignoreCase = true) || node.children.any { matches(it, query) }

private fun emojiFor(className: String) = when (className) {
    "Workspace" -> "🌐"
    "Players" -> "👥"
    "Lighting" -> "💡"
    "ReplicatedStorage" -> "📦"
    "ServerScriptService", "Script" -> "📜"
    "LocalScript" -> "📃"
    "ModuleScript" -> "📘"
    "ServerStorage" -> "🗄️"
    "StarterGui", "ImageLabel" -> "🖼️"
    "StarterPack" -> "🎒"
    "StarterPlayer" -> "🎮"
    "SoundService" -> "🔊"
    "Sound" -> "🎵"
    "Teams" -> "🚩"
    "Chat", "TextChatService" -> "💬"
    "Camera" -> "🎥"
    "Terrain" -> "⛰️"
    "Part" -> "🧱"
    "SpawnLocation" -> "🏁"
    "MeshPart" -> "🔷"
    "WedgePart", "CornerWedgePart" -> "📐"
    "Seat", "VehicleSeat" -> "💺"
    "Model" -> "🧩"
    "Folder" -> "📁"
    "Tool" -> "🔧"
    "Humanoid" -> "🧍"
    "Decal", "Texture" -> "🎨"
    "PointLight", "SpotLight", "SurfaceLight" -> "🔦"
    "ParticleEmitter" -> "✨"
    "RemoteEvent", "RemoteFunction" -> "⚡"
    "ScreenGui" -> "🖥️"
    "Frame" -> "🔲"
    "TextLabel", "TextBox" -> "🔤"
    "TextButton", "ImageButton" -> "🔘"
    else -> "📄"
}

@Composable
private fun PanelHandle(onDrag: (Float) -> Unit) {
    val density = LocalDensity.current
    val drag = rememberDraggableState { px -> onDrag(with(density) { px.toDp().value }) }
    Box(
        Modifier.width(6.dp).fillMaxHeight()
            .background(ObsidianColors.Border)
            .draggable(drag, Orientation.Horizontal),
    )
}

@Composable
private fun Title(text: String) {
    Text(text, color = ObsidianColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Pill(label: String, active: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label,
        color = if (enabled) ObsidianColors.TextPrimary else ObsidianColors.TextMuted,
        fontSize = 11.sp,
        modifier = Modifier
            .background(if (active) ObsidianColors.Accent else Color(0xCC111319), RoundedCornerShape(8.dp))
            .border(1.dp, ObsidianColors.Border, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

@Composable
private fun ExplorerRow(
    node: ExplorerNodeDto,
    depth: Int,
    query: String,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    Text(
        "${emojiFor(node.className)}  ${node.name}",
        color = ObsidianColors.TextPrimary,
        fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth()
            .background(
                if (node.id == selectedId) ObsidianColors.Accent.copy(alpha = 0.24f) else Color.Transparent,
                RoundedCornerShape(6.dp),
            )
            .clickable { onSelect(node.id) }
            .padding(start = (6 + depth * 12).dp, top = 4.dp, bottom = 4.dp),
    )
    node.children.filter { matches(it, query) }
        .forEach { ExplorerRow(it, depth + 1, query, selectedId, onSelect) }
}

@Composable
private fun Properties(part: PartInspectorDto, viewModel: StudioViewModel) {
    var name by remember(part) { mutableStateOf(part.name) }
    val pos = remember(part) { List(3) { mutableStateOf(part.position.getOrElse(it) { 0f }.toString()) } }
    val size = remember(part) { List(3) { mutableStateOf(part.size.getOrElse(it) { 4f }.toString()) } }
    var anchored by remember(part) { mutableStateOf(part.anchored) }
    var hex by remember(part) {
        mutableStateOf(
            List(3) { (part.color.getOrElse(it) { 0.64f } * 255).toInt().coerceIn(0, 255) }
                .joinToString("") { "%02X".format(it) },
        )
    }

    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
    listOf("Position" to pos, "Size" to size).forEach { (label, values) ->
        Text("$label (X, Y, Z)", color = ObsidianColors.TextMuted, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            values.forEach { v ->
                OutlinedTextField(v.value, { v.value = it }, singleLine = true, modifier = Modifier.weight(1f))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(anchored, { anchored = it })
        Text("⚓ Anchored", color = ObsidianColors.TextPrimary, fontSize = 12.sp)
    }

    Text("🎨 Color", color = ObsidianColors.TextMuted, fontSize = 11.sp)
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf("A3ABB8", "E74C3C", "F39C12", "F1C40F", "2ECC71", "3498DB", "9B59B6", "FFFFFF", "222222")
            .forEach { swatch ->
                Box(
                    Modifier.size(28.dp)
                        .background(Color(0xFF000000 or swatch.toLong(16)), RoundedCornerShape(14.dp))
                        .border(1.dp, ObsidianColors.Border, RoundedCornerShape(14.dp))
                        .clickable { hex = swatch },
                )
            }
    }
    OutlinedTextField(hex, { hex = it.take(6) }, label = { Text("Hex") }, singleLine = true)

    Button(
        onClick = {
            val rgb = hex.takeIf { it.length == 6 }?.toIntOrNull(16)
            fun channel(i: Int, shift: Int) =
                rgb?.let { ((it shr shift) and 255) / 255f } ?: part.color.getOrElse(i) { 0.64f }
            fun num(s: MutableState<String>, fallback: Float) = s.value.toFloatOrNull() ?: fallback
            if (NativeBridge.isLoaded) {
                val ok = NativeBridge.nativeUpdateSelected(
                    name = name,
                    px = num(pos[0], 0f), py = num(pos[1], 0f), pz = num(pos[2], 0f),
                    sx = num(size[0], 4f), sy = num(size[1], 4f), sz = num(size[2], 4f),
                    cr = channel(0, 16), cg = channel(1, 8), cb = channel(2, 0),
                    anchored = anchored,
                )
                if (ok) {
                    viewModel.appendLog("[Properties] Updated $name.")
                    viewModel.refreshFromEngine()
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("✅ Apply Changes") }
}
