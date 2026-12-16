package com.jetstudios.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.engine.NativeBridge
import com.jetstudios.app.ui.theme.ObsidianColors
import kotlinx.coroutines.delay

private const val UI_SCALE = 0.75f // lower = smaller UI

@Composable
fun StudioWorkspaceScreen(
    viewModel: StudioViewModel,
    onOpenPlace: () -> Unit,
    onSavePlace: (xml: Boolean) -> Unit,
    onOpenRecent: (RecentFile) -> Unit,
) {
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * UI_SCALE, base.fontScale)) {
        val state by viewModel.state.collectAsState()
        if (state.screen == Screen.Home) {
            HomeScreen(state.recent, state.error, viewModel::newFromTemplate, onOpenPlace, onOpenRecent)
        } else {
            BackHandler { viewModel.showHome() }
            Editor(viewModel, state, onOpenPlace, onSavePlace)
        }
    }
}

@Composable
private fun Editor(
    viewModel: StudioViewModel,
    state: StudioUiState,
    onOpenPlace: () -> Unit,
    onSavePlace: (Boolean) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf("Home") }
    var ribbonOpen by rememberSaveable { mutableStateOf(true) }
    var explorer by rememberSaveable { mutableStateOf(true) }
    var properties by rememberSaveable { mutableStateOf(false) }
    var output by rememberSaveable { mutableStateOf(false) }
    var floating by rememberSaveable { mutableStateOf(false) }
    var explorerWidth by rememberSaveable { mutableStateOf(230f) }
    var propsWidth by rememberSaveable { mutableStateOf(240f) }
    var moveStep by rememberSaveable { mutableStateOf("1") }
    var rotateStep by rememberSaveable { mutableStateOf("15") }

    // Camera position, part count and the live drag value come from the engine.
    var info by remember { mutableStateOf(listOf(0f, 0f, 0f, 0f, 0f, 0f)) }
    var readout by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            if (NativeBridge.isLoaded) {
                info = NativeBridge.nativeSceneInfo().split(",").map { it.toFloatOrNull() ?: 0f }
                readout = NativeBridge.nativeDragReadout()
            }
            delay(100)
        }
    }

    val selected = state.selected
    val isPart = selected?.isPart == true
    val muted = ObsidianColors.TextPrimary

    fun editSelected(change: (PartInspectorDto) -> PartInspectorDto) {
        if (selected != null) viewModel.applyPart(change(selected))
    }

    val insertPart = Action("Part", Glyph.Cube, Color(0xFFB58CF0)) { viewModel.insertPart() }
    val newScript = Action("Script", Glyph.Script, Color(0xFFC3E06A)) { viewModel.newScript("Script") }
    val duplicate = Action("Duplicate", Glyph.Copy, enabled = selected != null) { viewModel.duplicate() }
    val delete = Action("Delete", Glyph.Trash, ObsidianColors.Danger, enabled = selected != null) { viewModel.delete() }
    val undo = Action("Undo", Glyph.Undo, enabled = state.canUndo) { viewModel.undo() }
    val redo = Action("Redo", Glyph.Redo, enabled = state.canRedo) { viewModel.redo() }
    val runAll = Action("Run", Glyph.Play, ObsidianColors.Success) {
        output = true
        viewModel.runAllScripts()
    }
    val explorerToggle = Action("Explorer", Glyph.Explorer, active = explorer) { explorer = !explorer }
    val propsToggle = Action("Properties", Glyph.Sliders, active = properties) { properties = !properties }
    val outputToggle = Action("Output", Glyph.Terminal, active = output) { output = !output }
    val tools = listOf("Select" to Glyph.Cursor, "Move" to Glyph.Move, "Scale" to Glyph.Scale, "Rotate" to Glyph.Rotate)
        .mapIndexed { mode, (label, glyph) ->
            Action(label, glyph, active = state.gizmoMode == mode) { viewModel.setGizmoMode(mode) }
        }

    val material = Materials.indexOfFirst { it.second == selected?.material }
    val colorIndex = Swatches.indexOf(selected?.let { p -> rgbOf(p.color).joinToString("") { "%02X".format(it) } })
    val look = listOf(
        Action(Materials.getOrNull(material)?.first ?: "Material", Glyph.Stripes, muted, enabled = isPart) {
            editSelected { it.copy(material = Materials[(material + 1) % Materials.size].second) }
        },
        Action("Color", Glyph.Palette, muted, enabled = isPart) {
            val next = Swatches[(colorIndex + 1) % Swatches.size]
            editSelected { it.copy(color = next.chunked(2).map { c -> c.toInt(16) / 255f }) }
        },
        Action("Anchor", Glyph.Anchor, muted, active = isPart && selected?.anchored == true, enabled = isPart) {
            editSelected { it.copy(anchored = !it.anchored) }
        },
    )

    val ribbon = when (tab) {
        "Model" -> listOf(tools, listOf(duplicate, delete), look)
        "Script" -> listOf(
            listOf(
                newScript,
                Action("Local", Glyph.Script, Color(0xFF5B9DF9)) { viewModel.newScript("LocalScript") },
                Action("Module", Glyph.Module, Color(0xFFB58CF0)) { viewModel.newScript("ModuleScript") },
            ),
            listOf(runAll, outputToggle),
        )
        else -> listOf(tools, listOf(insertPart, newScript), look, listOf(explorerToggle, propsToggle, outputToggle))
    }

    Column(Modifier.fillMaxSize().background(ObsidianColors.Canvas)) {
        StudioHeader(
            placeTitle = state.placeTitle,
            menus = listOf(
                "File" to listOf(
                    Action("Home", Glyph.Home) { viewModel.showHome() },
                    Action("Open…", Glyph.Folder) { onOpenPlace() },
                    Action("Save as .rbxl", Glyph.Download) { onSavePlace(false) },
                    Action("Save as .rbxlx", Glyph.Download) { onSavePlace(true) },
                ),
                "Edit" to listOf(undo, redo, duplicate, delete),
                "View" to listOf(explorerToggle, propsToggle, outputToggle),
            ),
            quick = listOf(runAll, undo, redo, duplicate, delete),
            tabs = listOf("Home", "Model", "Script"),
            tab = tab,
            onTab = {
                tab = it
                ribbonOpen = true
            },
            ribbonOpen = ribbonOpen,
            onToggleRibbon = { ribbonOpen = !ribbonOpen },
            ribbonLead = {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SnapRow(Glyph.Move, moveStep, "studs", state.snapEnabled, viewModel::toggleSnap) {
                        moveStep = it
                        viewModel.setSnapSteps(moveStep, rotateStep)
                    }
                    SnapRow(Glyph.Rotate, rotateStep, "°", state.snapEnabled, viewModel::toggleSnap) {
                        rotateStep = it
                        viewModel.setSnapSteps(moveStep, rotateStep)
                    }
                }
            },
            ribbon = ribbon,
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            // Docked panels take space beside the viewport; floating ones sit on top of it.
            val left = if (explorer && !floating) explorerWidth.dp + 6.dp else 0.dp
            val right = if (properties && !floating) propsWidth.dp + 6.dp else 0.dp

            Box(Modifier.fillMaxSize().padding(start = left, end = right)) {
                ViewportSurfaceHost(
                    modifier = Modifier.fillMaxSize(),
                    onGpuStatus = viewModel::onGpuReady,
                    onGizmoDragEnd = viewModel::onGizmoDragEnd,
                    onTap = viewModel::tapSelect,
                )
                Box(Modifier.align(Alignment.TopEnd).padding(8.dp).padding(end = if (properties && floating) propsWidth.dp else 0.dp)) {
                    ViewCube(info.getOrElse(4) { 0f }, info.getOrElse(5) { 0f }, viewModel::setView)
                }
                if (readout.isNotEmpty()) {
                    Text(
                        readout,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
                            .background(Color(0xDD15161C), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Box(Modifier.align(Alignment.BottomStart).padding(10.dp).padding(start = if (explorer && floating) explorerWidth.dp else 0.dp)) {
                    VirtualJoystickOverlay(onMove = { x, y ->
                        if (NativeBridge.isLoaded) NativeBridge.nativeCameraMove(x, y, 0f)
                    })
                }
                Column(
                    Modifier.align(Alignment.BottomEnd).padding(10.dp).padding(end = if (properties && floating) propsWidth.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(Glyph.ChevronUp to 0.65f, Glyph.ChevronDown to -0.65f).forEach { (glyph, step) ->
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xCC15161C))
                                .clickable { if (NativeBridge.isLoaded) NativeBridge.nativeCameraMove(0f, 0f, step) },
                            contentAlignment = Alignment.Center,
                        ) { GlyphIcon(glyph, ObsidianColors.TextPrimary) }
                    }
                }
                if (state.activeScript != null) {
                    ScriptEditor(
                        state.scripts,
                        state.activeScript,
                        viewModel::showScript,
                        viewModel::closeScript,
                        viewModel::editScript,
                    ) {
                        output = true
                        viewModel.runScript(it)
                    }
                }
            }

            if (explorer) {
                Drawer(
                    "Explorer", Glyph.Explorer, explorerWidth.dp, floating,
                    onFloat = { floating = !floating },
                    onClose = { explorer = false },
                    onResize = { explorerWidth = (explorerWidth + it).coerceIn(150f, 360f) },
                    isLeft = true,
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    ExplorerPanel(state.explorerNodes, selected?.id, viewModel::openNode)
                }
            }
            if (properties) {
                Drawer(
                    "Properties", Glyph.Sliders, propsWidth.dp, floating,
                    onFloat = { floating = !floating },
                    onClose = { properties = false },
                    onResize = { propsWidth = (propsWidth - it).coerceIn(170f, 380f) },
                    isLeft = false,
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    PropertiesPanel(selected, viewModel::applyPart)
                }
            }
        }

        if (output) Output(state.logs, viewModel::clearLog)

        HorizontalDivider(color = ObsidianColors.Border)
        Row(
            Modifier.fillMaxWidth().background(ObsidianColors.Panel).horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                "${tools.getOrNull(state.gizmoMode)?.label ?: "Select"} tool",
                "${if (selected == null) 0 else 1} selected",
                "${info.getOrElse(0) { 0f }.toInt()} parts",
                "Camera %.1f, %.1f, %.1f".format(info.getOrElse(1) { 0f }, info.getOrElse(2) { 0f }, info.getOrElse(3) { 0f }),
                if (state.snapEnabled) "Snap on" else "Snap off",
                state.gpuBackend,
            ).forEach { Text(it, color = ObsidianColors.TextMuted, fontSize = 11.sp, maxLines = 1) }
            Box(Modifier.clickable { output = !output }.padding(4.dp)) {
                GlyphIcon(Glyph.Terminal, ObsidianColors.TextMuted, size = 16.dp)
            }
        }
    }
}

@Composable
private fun SnapRow(
    glyph: String,
    value: String,
    unit: String,
    checked: Boolean,
    onCheck: () -> Unit,
    onValue: (String) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.size(16.dp).clip(RoundedCornerShape(4.dp))
                .background(if (checked) ObsidianColors.Accent else ObsidianColors.Card)
                .clickable(onClick = onCheck),
        )
        GlyphIcon(glyph, ObsidianColors.TextMuted, size = 14.dp)
        StudioField(value, onValue, Modifier.width(54.dp).height(25.dp))
        Text(unit, color = ObsidianColors.TextMuted, fontSize = 10.sp, modifier = Modifier.width(30.dp))
    }
}

@Composable
private fun Drawer(
    title: String,
    glyph: String,
    width: Dp,
    floating: Boolean,
    onFloat: () -> Unit,
    onClose: () -> Unit,
    onResize: (Float) -> Unit,
    isLeft: Boolean,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val drag = rememberDraggableState { px -> onResize(with(density) { px.toDp().value }) }
    val handle: @Composable () -> Unit = {
        Box(
            Modifier.width(6.dp).fillMaxHeight().draggable(drag, Orientation.Horizontal),
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.width(3.dp).height(28.dp).background(ObsidianColors.Border)) }
    }
    Row(modifier.fillMaxHeight().padding(vertical = if (floating) 8.dp else 0.dp)) {
        if (!isLeft) handle()
        Column(
            Modifier.width(width).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                .background(if (floating) ObsidianColors.Panel.copy(alpha = 0.92f) else ObsidianColors.Panel),
                // Stops touches from falling through to the viewport underneath.
                .pointerInput(Unit) {},
        ) {
            Row(
                Modifier.fillMaxWidth().background(ObsidianColors.Card).padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlyphIcon(glyph, ObsidianColors.TextPrimary, size = 14.dp)
                Spacer(Modifier.width(7.dp))
                Text(title, color = ObsidianColors.TextPrimary, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.clickable(onClick = onFloat).padding(9.dp)) {
                    GlyphIcon(Glyph.PopOut, if (floating) ObsidianColors.Accent else ObsidianColors.TextMuted, size = 14.dp)
                }
                Box(Modifier.clickable(onClick = onClose).padding(9.dp)) {
                    GlyphIcon(Glyph.Close, ObsidianColors.TextMuted, size = 14.dp)
                }
            }
            content()
        }
        if (isLeft) handle()
    }
}

@Composable
private fun Output(logs: List<String>, onClear: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf("All") }
    val shown = logs.filter { filter == "All" || levelOf(it) == filter }
    val list = rememberLazyListState()
    LaunchedEffect(shown.size) {
        if (shown.isNotEmpty()) list.scrollToItem(shown.lastIndex)
    }
    HorizontalDivider(color = ObsidianColors.Border)
    Column(Modifier.fillMaxWidth().height(100.dp).background(ObsidianColors.Panel).padding(horizontal = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("All", "Info", "Warn", "Error", "Clear").forEach { name ->
                Text(
                    name,
                    color = if (name == filter) ObsidianColors.Accent else ObsidianColors.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { if (name == "Clear") onClear() else filter = name }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            items(shown) { line ->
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

private fun levelOf(line: String) = when {
    line.startsWith("[Error]") || line.contains("ERR:") -> "Error"
    line.startsWith("[Warn]") -> "Warn"
    else -> "Info"
}
