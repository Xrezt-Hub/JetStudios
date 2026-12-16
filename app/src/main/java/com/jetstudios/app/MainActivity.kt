package com.jetstudios.app

import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.jetstudios.app.ui.StudioViewModel
import com.jetstudios.app.ui.StudioWorkspaceScreen
import com.jetstudios.app.ui.theme.JetStudiosTheme

class MainActivity : ComponentActivity() {
    private val viewModel: StudioViewModel by viewModels()

    private val openPlaceLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            val name = queryFileName(uri) ?: "Place.rbxl"
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                viewModel.loadPlaceBytes(name, bytes)
            }
        }

    private val savePlaceLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri == null) return@registerForActivityResult
            val bytes = viewModel.exportPlaceBytes(xml = false)
            if (bytes.isNotEmpty()) {
                contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                viewModel.appendLog("[File] Saved place to storage.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            JetStudiosTheme {
                StudioWorkspaceScreen(
                    viewModel = viewModel,
                    onNewPlace = { viewModel.newBaseplate() },
                    onOpenPlace = { openPlaceLauncher.launch(arrayOf("*/*")) },
                    onSavePlace = { savePlaceLauncher.launch("${viewModel.state.value.placeTitle}.rbxl") },
                )
            }
        }
    }

    private fun queryFileName(uri: android.net.Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0)
        }
        return null
    }
}
