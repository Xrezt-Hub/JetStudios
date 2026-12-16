package com.jetstudios.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cube
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.engine.NativeBridge
import com.jetstudios.app.ui.theme.ObsidianColors

@Composable
fun StudioWorkspaceScreen(
    viewModel: StudioViewModel,
    onNewPlace: () -> Unit,
    onOpenPlace: () -> Unit,
    onSavePlace: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.Canvas),
    ) {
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
        HorizontalDivider(color = ObsidianColors.Border)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.showExplorer) {
                ExplorerPanel(
                    nodes = state.explorerNodes,
                    selectedId = state.selected?.id,
                    onSelect = viewModel::selectInstance,
                    modifier = Modifier
                        .width(215.dp)
                        .fillMaxHeight()
                        .background(ObsidianColors.Panel)
                        .border(1.dp, ObsidianColors.Border),
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ViewportSurfaceHost(
                    modifier = Modifier.fillMaxSize(),
                    onGpuStatus = viewModel::onGpuReady,
                    onGizmoDragEnd = viewModel::onGizmoDragEnd,
                )

                // Top toolbar: gizmo mode, snap, undo / redo
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolPill("Move", active = state.gizmoMode == 1) { viewModel.setGizmoMode(1) }
                    ToolPill("Scale", active = state.gizmoMode == 2) { viewModel.setGizmoMode(2) }
                    ToolPill("Rotate", active = state.gizmoMode == 3) { viewModel.setGizmoMode(3) }
                    ToolPill("Off", active = state.gizmoMode == 0) { viewModel.setGizmoMode(0) }
                    Spacer(modifier = Modifier.width(6.dp))
                    ToolPill("Snap", active = state.snapEnabled) { viewModel.toggleSnap() }
                    Spacer(modifier = Modifier.width(6.dp))
                    ToolPill("Undo", enabled = state.canUndo) { viewModel.undo() }
                    ToolPill("Redo", enabled = state.canRedo) { viewModel.redo() }
                }

                // Bottom-left camera joystick + quick vertical fly controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VerticalStepButton("Up (+Y)") {
                            if (NativeBridge.isLoaded) NativeBridge.nativeCameraMove(0f, 0f, 0.65f)
                        }
                        VerticalStepButton("Down (-Y)") {
                            if (NativeBridge.isLoaded) NativeBridge.nativeCameraMove(0f, 0f, -0.65f)
                        }
                    }
                    VirtualJoystickOverlay(
                        onMove = { sx, fy ->
                            if (NativeBridge.isLoaded) {
                                NativeBridge.nativeCameraMove(sx, fy, 0f)
                            }
                        },
                    )
                }
            }

            if (state.showProperties) {
                PropertiesPanel(
                    selected = state.selected,
                    onApply = viewModel::updateSelected,
                    modifier = Modifier
                        .width(245.dp)
                        .fillMaxHeight()
                        .background(ObsidianColors.Panel)
                        .border(1.dp, ObsidianColors.Border),
                )
            }
        }

        if (state.showOutput) {
            HorizontalDivider(color = ObsidianColors.Border)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(ObsidianColors.Panel)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = ObsidianColors.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "OUTPUT CONSOLE",
                        color = ObsidianColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${state.logs.size} lines",
                        color = ObsidianColors.TextMuted,
                        fontSize = 10.5.sp,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(state.logs) { line ->
                        Text(
                            text = line,
                            color = ObsidianColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolPill(
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg = if (active) ObsidianColors.Accent.copy(alpha = 0.85f) else Color(0xCC111319)
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(8.dp))
            .border(1.dp, ObsidianColors.Border, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (enabled) ObsidianColors.TextPrimary else ObsidianColors.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun VerticalStepButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(Color(0xCC111319), RoundedCornerShape(8.dp))
            .border(1.dp, ObsidianColors.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            color = ObsidianColors.TextPrimary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ExplorerPanel(
    nodes: List<ExplorerNodeDto>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.AccountTree,
                contentDescription = null,
                tint = ObsidianColors.Accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "EXPLORER",
                color = ObsidianColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            nodes.forEach { node ->
                ExplorerRow(node = node, depth = 0, selectedId = selectedId, onSelect = onSelect)
            }
        }
    }
}

private fun classIcon(className: String): ImageVector = when (className) {
    "Workspace", "DataModel" -> Icons.Outlined.Layers
    "Part", "SpawnLocation", "WedgePart", "CornerWedgePart", "MeshPart" -> Icons.Outlined.Cube
    else -> Icons.Outlined.AccountTree
}

@Composable
private fun ExplorerRow(
    node: ExplorerNodeDto,
    depth: Int,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    val isSelected = node.id == selectedId
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) ObsidianColors.Accent.copy(alpha = 0.24f) else Color.Transparent,
                RoundedCornerShape(6.dp),
            )
            .clickable { onSelect(node.id) }
            .padding(start = (6 + depth * 12).dp, top = 5.dp, bottom = 5.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = classIcon(node.className),
            contentDescription = null,
            tint = if (isSelected) ObsidianColors.Accent else ObsidianColors.TextMuted,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = node.name,
            color = if (isSelected) Color.White else ObsidianColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = node.className,
            color = ObsidianColors.TextMuted,
            fontSize = 10.sp,
        )
    }
    node.children.forEach { child ->
        ExplorerRow(node = child, depth = depth + 1, selectedId = selectedId, onSelect = onSelect)
    }
}

@Composable
private fun PropertiesPanel(
    selected: PartInspectorDto?,
    onApply: (String, Triple<Float, Float, Float>, Triple<Float, Float, Float>, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(8.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = ObsidianColors.Accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "PROPERTIES",
                color = ObsidianColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (selected == null) {
            Text(
                text = "Select an instance in Explorer to inspect its properties.",
                color = ObsidianColors.TextMuted,
                fontSize = 12.sp,
            )
            return
        }

        // Keyed on the whole selection so the fields refresh after gizmo drags and undo/redo.
        var name by remember(selected) { mutableStateOf(selected.name) }
        var px by remember(selected) { mutableStateOf(selected.position.getOrElse(0) { 0f }.toString()) }
        var py by remember(selected) { mutableStateOf(selected.position.getOrElse(1) { 0f }.toString()) }
        var pz by remember(selected) { mutableStateOf(selected.position.getOrElse(2) { 0f }.toString()) }
        var sx by remember(selected) { mutableStateOf(selected.size.getOrElse(0) { 4f }.toString()) }
        var sy by remember(selected) { mutableStateOf(selected.size.getOrElse(1) { 4f }.toString()) }
        var sz by remember(selected) { mutableStateOf(selected.size.getOrElse(2) { 4f }.toString()) }
        var anchored by remember(selected) { mutableStateOf(selected.anchored) }

        Box(
            modifier = Modifier
                .background(ObsidianColors.Card, RoundedCornerShape(6.dp))
                .border(1.dp, ObsidianColors.Border, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(text = selected.className, color = ObsidianColors.Accent, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(6.dp))

        Text("Position (X, Y, Z)", color = ObsidianColors.TextMuted, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(value = px, onValueChange = { px = it }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = py, onValueChange = { py = it }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = pz, onValueChange = { pz = it }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(6.dp))

        Text("Size (X, Y, Z)", color = ObsidianColors.TextMuted, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(value = sx, onValueChange = { sx = it }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = sy, onValueChange = { sy = it }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = sz, onValueChange = { sz = it }, singleLine = true, modifier = Modifier.weight(1f))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = anchored, onCheckedChange = { anchored = it })
            Text("Anchored", color = ObsidianColors.TextPrimary, fontSize = 12.sp)
        }

        Button(
            onClick = {
                onApply(
                    name,
                    Triple(px.toFloatOrNull() ?: 0f, py.toFloatOrNull() ?: 0f, pz.toFloatOrNull() ?: 0f),
                    Triple(sx.toFloatOrNull() ?: 4f, sy.toFloatOrNull() ?: 4f, sz.toFloatOrNull() ?: 4f),
                    anchored,
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = ObsidianColors.Accent),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(imageVector = Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Apply Changes", fontSize = 12.sp)
        }
    }
}
