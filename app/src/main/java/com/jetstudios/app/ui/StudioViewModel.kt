package com.jetstudios.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetstudios.app.engine.NativeBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val material: Int = 256,
    @SerialName("is_part") val isPart: Boolean = false,
)

enum class Screen { Home, Editor }

data class StudioUiState(
    val screen: Screen = Screen.Home,
    val recent: List<RecentFile> = emptyList(),
    val error: String? = null,
    val placeTitle: String = "Baseplate",
    val gpuBackend: String = "GPU starting…",
    val explorerNodes: List<ExplorerNodeDto> = emptyList(),
    val selected: PartInspectorDto? = null,
    val logs: List<String> = listOf("[JetStudios] Workspace ready."),
    // 0 = Select, 1 = Move, 2 = Scale, 3 = Rotate
    val gizmoMode: Int = 1,
    val snapEnabled: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val scripts: List<ScriptTab> = emptyList(),
    val activeScript: String? = null,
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
                logs = (it.logs + "[GPU] $status").takeLast(200),
            )
        }
        refreshFromEngine()
    }

    fun showHome() = _state.update { it.copy(screen = Screen.Home, error = null) }

    fun setRecent(files: List<RecentFile>) = _state.update { it.copy(recent = files) }

    fun newFromTemplate(template: Template) {
        if (!NativeBridge.isLoaded) {
            _state.update { it.copy(error = "The native engine did not load.") }
            return
        }
        NativeBridge.nativeNewFromTemplate(template.id)
        openEditor(template.title)
        appendLog("[Scene] Created ${template.title}.")
    }

    private fun openEditor(title: String) {
        _state.update {
            it.copy(screen = Screen.Editor, placeTitle = title, error = null, scripts = emptyList(), activeScript = null)
        }
        refreshFromEngine()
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

    fun applyPart(part: PartInspectorDto) {
        if (!NativeBridge.isLoaded || !part.isPart) return
        val ok = NativeBridge.nativeUpdateSelected(
            name = part.name,
            px = part.position[0], py = part.position[1], pz = part.position[2],
            sx = part.size[0], sy = part.size[1], sz = part.size[2],
            cr = part.color[0], cg = part.color[1], cb = part.color[2],
            anchored = part.anchored,
            material = part.material,
        )
        if (ok) {
            appendLog("[Properties] Updated ${part.name}.")
            refreshFromEngine()
        }
    }

    fun delete() {
        if (NativeBridge.isLoaded && NativeBridge.nativeDeleteSelected()) {
            appendLog("[Edit] Deleted.")
            refreshFromEngine()
            pruneScripts()
        }
    }

    fun duplicate() {
        if (NativeBridge.isLoaded && NativeBridge.nativeDuplicateSelected()) {
            appendLog("[Edit] Duplicated.")
            refreshFromEngine()
        }
    }

    fun tapSelect(x: Float, y: Float) {
        if (!NativeBridge.isLoaded) return
        NativeBridge.nativePick(x, y)
        refreshFromEngine()
    }

    fun setSnapSteps(move: String, rotate: String) {
        if (!NativeBridge.isLoaded) return
        NativeBridge.nativeSetSnapSteps(move.toFloatOrNull() ?: 1f, rotate.toFloatOrNull() ?: 15f)
    }

    fun setView(yaw: Float, pitch: Float) {
        if (NativeBridge.isLoaded) NativeBridge.nativeSetView(yaw, pitch)
    }

    // ----- Scripts -----

    fun openNode(node: ExplorerNodeDto) {
        selectInstance(node.id)
        if (node.className.endsWith("Script")) openScript(node.id, node.name)
    }

    private fun openScript(id: String, name: String) {
        _state.update { s ->
            val tabs = if (s.scripts.any { it.id == id }) s.scripts
            else s.scripts + ScriptTab(id, name, NativeBridge.nativeGetScriptSource(id))
            s.copy(scripts = tabs, activeScript = id)
        }
    }

    fun newScript(className: String) {
        if (!NativeBridge.isLoaded) return
        val id = NativeBridge.nativeCreateScript(className)
        refreshFromEngine()
        openScript(id, className)
    }

    fun showScript(id: String) = _state.update { it.copy(activeScript = id) }

    fun closeScript(id: String) = _state.update { s ->
        val tabs = s.scripts.filterNot { it.id == id }
        s.copy(scripts = tabs, activeScript = if (s.activeScript == id) tabs.lastOrNull()?.id else s.activeScript)
    }

    /** Edits are written into the place immediately, so saving the file keeps them. */
    fun editScript(id: String, source: String) {
        NativeBridge.nativeSetScriptSource(id, source)
        _state.update { s -> s.copy(scripts = s.scripts.map { if (it.id == id) it.copy(source = source) else it }) }
    }

    /** Closes tabs whose script is no longer in the place (deleted or undone). */
    private fun pruneScripts() {
        fun ids(nodes: List<ExplorerNodeDto>): List<String> = nodes.flatMap { listOf(it.id) + ids(it.children) }
        val alive = ids(_state.value.explorerNodes).toSet()
        _state.value.scripts.filterNot { it.id in alive }.forEach { closeScript(it.id) }
    }

    fun runScript(source: String) = runLuau { NativeBridge.nativeRunLuau(source) }

    fun runAllScripts() = runLuau { NativeBridge.nativeRunAllScripts() }

    private fun runLuau(block: () -> String) {
        if (!NativeBridge.isLoaded) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { block() }
            if (result.isEmpty()) appendLog("[Luau] Finished with no output.")
            else result.lines().forEach { appendLog(it) }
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
            pruneScripts()
        }
    }

    fun redo() {
        if (!NativeBridge.isLoaded) return
        if (NativeBridge.nativeRedo()) {
            appendLog("[Edit] Redo.")
            refreshFromEngine()
            pruneScripts()
        }
    }

    fun loadPlaceBytes(title: String, bytes: ByteArray): Boolean {
        if (!NativeBridge.isLoaded) return false
        val res = NativeBridge.nativeLoadPlace(title, bytes)
        if (res != "OK") {
            appendLog("[Error] $res")
            _state.update { it.copy(error = "Could not open $title.") }
            return false
        }
        openEditor(title)
        appendLog("[File] Loaded $title (${bytes.size} bytes).")
        return true
    }

    fun exportPlaceBytes(xml: Boolean = false): ByteArray {
        if (!NativeBridge.isLoaded) return ByteArray(0)
        val bytes = NativeBridge.nativeSavePlace(xml)
        appendLog("[File] Exported ${if (xml) ".rbxlx" else ".rbxl"} (${bytes.size} bytes).")
        return bytes
    }

    fun clearLog() = _state.update { it.copy(logs = emptyList()) }

    fun appendLog(line: String) {
        _state.update { it.copy(logs = (it.logs + line).takeLast(200)) }
    }

    private fun countNodes(node: ExplorerNodeDto): Int =
        1 + node.children.sumOf { countNodes(it) }
}
