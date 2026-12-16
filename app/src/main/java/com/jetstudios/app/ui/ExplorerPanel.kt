package com.jetstudios.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors

private data class TreeRow(val node: ExplorerNodeDto, val depth: Int, val open: Boolean)

private fun matches(node: ExplorerNodeDto, query: String): Boolean =
    node.name.contains(query, ignoreCase = true) || node.children.any { matches(it, query) }

private fun containsId(node: ExplorerNodeDto, id: String): Boolean =
    node.children.any { it.id == id || containsId(it, id) }

@Composable
fun ExplorerPanel(
    nodes: List<ExplorerNodeDto>,
    selectedId: String?,
    onSelect: (ExplorerNodeDto) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(setOf<String>()) }

    // Open the parents of whatever gets selected, for example by tapping it in the viewport.
    LaunchedEffect(selectedId, nodes) {
        if (selectedId != null) {
            fun parents(list: List<ExplorerNodeDto>): List<String> =
                list.filter { containsId(it, selectedId) }.flatMap { listOf(it.id) + parents(it.children) }
            expanded = expanded + parents(nodes)
        }
    }

    val rows = buildList {
        fun walk(list: List<ExplorerNodeDto>, depth: Int) {
            list.filter { search.isBlank() || matches(it, search) }.forEach {
                val open = search.isNotBlank() || it.id in expanded
                add(TreeRow(it, depth, open))
                if (open) walk(it.children, depth + 1)
            }
        }
        walk(nodes, 0)
    }

    StudioField(search, { search = it }, Modifier.fillMaxWidth().padding(6.dp), hint = "Search")
    LazyColumn(Modifier.fillMaxSize()) {
        items(rows, key = { it.node.id }) { row ->
            val node = row.node
            val (glyph, tint) = classGlyph(node.className)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (node.id == selectedId) ObsidianColors.Accent.copy(alpha = 0.3f) else Color.Transparent)
                    .clickable { onSelect(node) }
                    .padding(start = (row.depth * 14).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(22.dp).clickable(enabled = node.children.isNotEmpty()) {
                        expanded = if (node.id in expanded) expanded - node.id else expanded + node.id
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (node.children.isNotEmpty()) {
                        GlyphIcon(if (row.open) Glyph.ChevronDown else Glyph.ChevronRight, ObsidianColors.TextMuted, size = 12.dp)
                    }
                }
                GlyphIcon(glyph, tint, size = 16.dp)
                Spacer(Modifier.width(7.dp))
                Text(node.name, color = ObsidianColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
