package com.jetstudios.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.engine.NativeBridge
import com.jetstudios.app.ui.theme.ObsidianColors

@Composable
fun StudioWorkspaceScreen(
    viewModel: StudioViewModel,
    onOpenPlace: () -> Unit,
    onSavePlace: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.Canvas),
    ) {
        // Top Studio Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .background(ObsidianColors.Panel)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "JetStudios",
                color = ObsidianColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Text(
                text = "· ${state.placeTitle}",
                color = ObsidianColors.TextMuted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.weight(1f))

            ToolbarChip("Open", onOpenPlace)
            ToolbarChip("Save .rbxl", onSavePlace)
            ToolbarChip("+ Part", viewModel::insertPart, accent = true)
            ToolbarChip("Explorer", viewModel::toggleExplorer, active = state.showExplorer)
            ToolbarChip("Props", viewModel::toggleProperties, active = state.showProperties)
            ToolbarChip("Output", viewModel::toggleOutput, active = state.showOutput)
        }
        HorizontalDivider(color = ObsidianColors.Border)

        // Main Workspace Row
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.showExplorer) {
                ExplorerPanel(
                    nodes = state.explorerNodes,
                    selectedId = state.selected?.id,
                    onSelect = viewModel::selectInstance,
                    modifier = Modifier
                        .width(210.dp)
                        .fillMaxHeight()
                        .background(ObsidianColors.Panel)
                        .border(1.dp, ObsidianColors.Border),
                )
            }

            // Center 3D Viewport + Touch Joystick
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                ViewportSurfaceHost(
                    modifier = Modifier.fillMaxSize(),
                    onGpuStatus = viewModel::onGpuReady,
                )

                Text(
                    text = state.gpuBackend,
                    color = ObsidianColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .background(Color(0xAA0B0E14), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )

                VirtualJoystickOverlay(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    onMove = { sx, fy ->
                        if (NativeBridge.isLoaded) {
                            NativeBridge.nativeCameraMove(sx, fy, 0f)
                        }
                    },
                )
            }

            if (state.showProperties) {
                PropertiesPanel(
                    selected = state.selected,
                    onApply = viewModel::updateSelected,
                    modifier = Modifier
                        .width(235.dp)
                        .fillMaxHeight()
                        .background(ObsidianColors.Panel)
                        .border(1.dp, ObsidianColors.Border),
                )
            }
        }

        // Bottom Output Console
        if (state.showOutput) {
            HorizontalDivider(color = ObsidianColors.Border)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(ObsidianColors.Panel)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "OUTPUT",
                    color = ObsidianColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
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
private fun ToolbarChip(
    label: String,
    onClick: () -> Unit,
    accent: Boolean = false,
    active: Boolean = false,
) {
    val bg = when {
        accent -> ObsidianColors.Accent
        active -> ObsidianColors.Card
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(8.dp))
            .border(1.dp, if (accent) ObsidianColors.Accent else ObsidianColors.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (accent || active) Color.White else ObsidianColors.TextMuted,
            fontSize = 12.sp,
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
        Text(
            text = "EXPLORER",
            color = ObsidianColors.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            nodes.forEach { node ->
                ExplorerRow(node = node, depth = 0, selectedId = selectedId, onSelect = onSelect)
            }
        }
    }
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
                if (isSelected) ObsidianColors.Accent.copy(alpha = 0.25f) else Color.Transparent,
                RoundedCornerShape(6.dp),
            )
            .clickable { onSelect(node.id) }
            .padding(start = (6 + depth * 12).dp, top = 5.dp, bottom = 5.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = node.name,
            color = if (isSelected) Color.White else ObsidianColors.TextPrimary,
            fontSize = 12.sp,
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
        Text(
            text = "PROPERTIES",
            color = ObsidianColors.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (selected == null) {
            Text(
                text = "Select an instance in Explorer to inspect its properties.",
                color = ObsidianColors.TextMuted,
                fontSize = 12.sp,
            )
            return
        }

        var name by remember(selected.id) { mutableStateOf(selected.name) }
        var px by remember(selected.id) { mutableStateOf(selected.position.getOrElse(0) { 0f }.toString()) }
        var py by remember(selected.id) { mutableStateOf(selected.position.getOrElse(1) { 0f }.toString()) }
        var pz by remember(selected.id) { mutableStateOf(selected.position.getOrElse(2) { 0f }.toString()) }
        var sx by remember(selected.id) { mutableStateOf(selected.size.getOrElse(0) { 4f }.toString()) }
        var sy by remember(selected.id) { mutableStateOf(selected.size.getOrElse(1) { 4f }.toString()) }
        var sz by remember(selected.id) { mutableStateOf(selected.size.getOrElse(2) { 4f }.toString()) }
        var anchored by remember(selected.id) { mutableStateOf(selected.anchored) }

        Text(text = selected.className, color = ObsidianColors.Accent, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(6.dp))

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
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Apply Changes", fontSize = 12.sp)
        }
    }
}
