package com.jetstudios.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.jetstudios.app.ui.RecentFile
import com.jetstudios.app.ui.StudioViewModel
import com.jetstudios.app.ui.StudioWorkspaceScreen
import com.jetstudios.app.ui.theme.JetStudiosTheme

class MainActivity : ComponentActivity() {
    private val viewModel: StudioViewModel by viewModels()
    private var saveAsXml = false

    private val openPlaceLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                open(uri)
            }
        }

    private val savePlaceLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri == null) return@registerForActivityResult
            val bytes = viewModel.exportPlaceBytes(xml = saveAsXml)
            if (bytes.isNotEmpty()) {
                contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                viewModel.appendLog("[File] Saved place to storage.")
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                remember(queryFileName(uri) ?: "Place", uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.setRecent(readRecent())
        setContent {
            JetStudiosTheme {
                StudioWorkspaceScreen(
                    viewModel = viewModel,
                    onOpenPlace = { openPlaceLauncher.launch(arrayOf("*/*")) },
                    onSavePlace = { xml ->
                        saveAsXml = xml
                        val title = viewModel.state.value.placeTitle.removeSuffix(".rbxl").removeSuffix(".rbxlx")
                        savePlaceLauncher.launch(title + if (xml) ".rbxlx" else ".rbxl")
                    },
                    onOpenRecent = { open(Uri.parse(it.uri)) },
                )
            }
        }
    }

    private fun open(uri: Uri) {
        runCatching {
            val name = queryFileName(uri) ?: "Place.rbxl"
            val bytes = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            if (viewModel.loadPlaceBytes(name, bytes)) remember(name, uri)
        }.onFailure { viewModel.appendLog("[Error] Could not read the file: ${it.message}") }
    }

    private fun prefs() = getSharedPreferences("recent", MODE_PRIVATE)

    private fun readRecent(): List<RecentFile> =
        prefs().getString("files", "").orEmpty().lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size == 2) RecentFile(parts[0], parts[1]) else null
        }

    private fun remember(name: String, uri: Uri) {
        val files = (listOf(RecentFile(name, uri.toString())) + readRecent()).distinctBy { it.uri }.take(10)
        prefs().edit().putString("files", files.joinToString("\n") { "${it.name}\t${it.uri}" }).apply()
        viewModel.setRecent(files)
    }

    private fun queryFileName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        return null
    }
}
