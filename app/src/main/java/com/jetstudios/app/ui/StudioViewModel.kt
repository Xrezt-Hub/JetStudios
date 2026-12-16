package com.jetstudios.app.ui

import androidx.lifecycle.ViewModel
import com.jetstudios.app.engine.NativeBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ExplorerNodeDto(
    val id: String,
    val name: String,
    @SerialName("class_name") val className: String,
    val children: List<ExplorerNodeDto> = emptyList(),
)

@Serializable
data class PartInspectorDto(
    val id: String,
    val name: String,
    @SerialName("class_name") val className: String,
    val position: List<Float>,
    val size: List<Float>,
    val color: List<Float>,
    val anchored: Boolean,
)

data class StudioUiState(
    val placeTitle: String = "Baseplate",
    val gpuBackend: String = "Initializing GPU…",
    val explorerNodes: List<ExplorerNodeDto> = emptyList(),
    val selected: PartInspectorDto? = null,
    val showExplorer: Boolean = true,
    val showProperties: Boolean = true,
    val showOutput: Boolean = true,
    val logs: List<String> = listOf("[JetStudios] Phase 1 clean-room workspace ready."),
    // Gizmo mode: 0 = off, 1 = Move, 2 = Scale, 3 = Rotate (engine defaults to Move + snap on)
    val gizmoMode: Int = 1,
    val snapEnabled: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
)

class StudioViewModel : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(StudioUiState())
    val state: StateFlow<StudioUiState> = _state.asStateFlow()

    init {
        refreshFromEngine()
    }

    fun onGpuReady(status: String) {
        val label = if (status.startsWith("OK:")) status.removePrefix("OK:") else status
        _state.update {
            it.copy(
                gpuBackend = label,
                logs = (it.logs + "[GPU] $status").takeLast(60),
            )
        }
        refreshFromEngine()
    }

    fun newBaseplate() {
        if (!NativeBridge.isLoaded) return
        val emptyDocBytes = "<roblox version=\"4\"><Item class=\"Workspace\"><Properties><string name=\"Name\">Workspace</string></Properties></Item></roblox>".toByteArray()
        val res = NativeBridge.nativeLoadPlace("Baseplate", emptyDocBytes)
        if (res == "OK") {
            _state.update { it.copy(placeTitle = "Baseplate") }
            appendLog("[Scene] Reset to fresh Baseplate.")
            refreshFromEngine()
        }
    }

    fun refreshFromEngine() {
        if (!NativeBridge.isLoaded) {
            appendLog("[Warn] libjetstudios_core.so not loaded (build rust-core with cargo-ndk).")
            return
        }
        val nodes = runCatching {
            json.decodeFromString<List<ExplorerNodeDto>>(NativeBridge.nativeGetExplorerJson())
        }.getOrDefault(emptyList())

        val selectedRaw = NativeBridge.nativeGetSelectedJson()
        val selected = if (selectedRaw == "null" || selectedRaw.isBlank()) {
            null
        } else {
            runCatching { json.decodeFromString<PartInspectorDto>(selectedRaw) }.getOrNull()
        }

        val flags = NativeBridge.nativeHistoryFlags()
        _state.update {
            it.copy(
                explorerNodes = nodes,
                selected = selected,
                canUndo = (flags and 1) != 0,
                canRedo = (flags and 2) != 0,
            )
        }
    }

    fun selectInstance(id: String) {
        if (!NativeBridge.isLoaded) return
        if (NativeBridge.nativeSelectInstance(id)) {
            refreshFromEngine()
        }
    }

    fun insertPart() {
        if (!NativeBridge.isLoaded) return
        val count = _state.value.explorerNodes.sumOf { countNodes(it) } + 1
        val name = "Part_$count"
        NativeBridge.nativeInsertPart(name)
        appendLog("[Scene] Inserted $name into Workspace.")
        refreshFromEngine()
    }

    fun updateSelected(
        name: String,
        pos: Triple<Float, Float, Float>,
        size: Triple<Float, Float, Float>,
        anchored: Boolean,
    ) {
        if (!NativeBridge.isLoaded) return
        val color = _state.value.selected?.color ?: listOf(0.64f, 0.67f, 0.72f)
        val ok = NativeBridge.nativeUpdateSelected(
            name = name,
            px = pos.first,
            py = pos.second,
            pz = pos.third,
            sx = size.first,
            sy = size.second,
            sz = size.third,
            cr = color.getOrElse(0) { 0.64f },
            cg = color.getOrElse(1) { 0.67f },
            cb = color.getOrElse(2) { 0.72f },
            anchored = anchored,
        )
        if (ok) {
            appendLog("[Properties] Updated $name.")
            refreshFromEngine()
        }
    }

    // ----- Gizmos + undo/redo -----

    fun setGizmoMode(mode: Int) {
        if (!NativeBridge.isLoaded) return
        NativeBridge.nativeSetGizmoMode(mode)
        _state.update { it.copy(gizmoMode = mode) }
    }

    fun toggleSnap() {
        if (!NativeBridge.isLoaded) return
        val next = !_state.value.snapEnabled
        NativeBridge.nativeSetSnap(next)
        _state.update { it.copy(snapEnabled = next) }
        appendLog("[Gizmo] Snap ${if (next) "on" else "off"}.")
    }

    fun onGizmoDragEnd() {
        appendLog("[Gizmo] Transform applied.")
        refreshFromEngine()
    }

    fun undo() {
        if (!NativeBridge.isLoaded) return
        if (NativeBridge.nativeUndo()) {
            appendLog("[Edit] Undo.")
            refreshFromEngine()
        }
    }

    fun redo() {
        if (!NativeBridge.isLoaded) return
        if (NativeBridge.nativeRedo()) {
            appendLog("[Edit] Redo.")
            refreshFromEngine()
        }
    }

    fun loadPlaceBytes(title: String, bytes: ByteArray) {
        if (!NativeBridge.isLoaded) return
        val res = NativeBridge.nativeLoadPlace(title, bytes)
        if (res == "OK") {
            _state.update { it.copy(placeTitle = title) }
            appendLog("[File] Loaded $title (${bytes.size} bytes).")
            refreshFromEngine()
        } else {
            appendLog("[Error] $res")
        }
    }

    fun exportPlaceBytes(xml: Boolean = false): ByteArray {
        if (!NativeBridge.isLoaded) return ByteArray(0)
        val bytes = NativeBridge.nativeSavePlace(xml)
        appendLog("[File] Exported ${if (xml) ".rbxlx" else ".rbxl"} (${bytes.size} bytes).")
        return bytes
    }

    fun toggleExplorer() = _state.update { it.copy(showExplorer = !it.showExplorer) }
    fun toggleProperties() = _state.update { it.copy(showProperties = !it.showProperties) }
    fun toggleOutput() = _state.update { it.copy(showOutput = !it.showOutput) }

    fun appendLog(line: String) {
        _state.update { it.copy(logs = (it.logs + line).takeLast(60)) }
    }

    private fun countNodes(node: ExplorerNodeDto): Int =
        1 + node.children.sumOf { countNodes(it) }
}
