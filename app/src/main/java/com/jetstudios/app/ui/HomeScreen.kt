package com.jetstudios.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors

data class RecentFile(val name: String, val uri: String)

@Composable
fun HomeScreen(
    recent: List<RecentFile>,
    error: String?,
    onTemplate: (Template) -> Unit,
    onOpenFile: () -> Unit,
    onOpenRecent: (RecentFile) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    var page by rememberSaveable { mutableStateOf("Home") }

    Column(Modifier.fillMaxSize().background(ObsidianColors.Canvas)) {
        Row(
            Modifier.fillMaxWidth().background(ObsidianColors.Panel).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Wordmark(28)
            Spacer(Modifier.weight(1f))
            StudioField(search, { search = it }, Modifier.width(260.dp), hint = "Search")
        }
        HorizontalDivider(color = ObsidianColors.Border)

        Row(Modifier.weight(1f)) {
            Column(
                Modifier.width(220.dp).fillMaxHeight().background(ObsidianColors.Panel)
                    .verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StudioButton("New Experience", Modifier.fillMaxWidth(), Glyph.Plus, filled = true) {
                    onTemplate(Templates.first())
                }
                StudioButton("Open from File…", Modifier.fillMaxWidth(), Glyph.File, onClick = onOpenFile)
                Text("JUMP TO", color = ObsidianColors.TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp, start = 4.dp))
                SideItem("Home", Glyph.Home, page == "Home") { page = "Home" }
                SideItem("Recent Files", Glyph.Clock, page == "Recent") { page = "Recent" }
                Text("JetStudios 0.2.0", color = ObsidianColors.TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 16.dp, start = 4.dp))
            }
            VerticalDivider(color = ObsidianColors.Border)

            Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                Text(
                    if (page == "Home") "Home" else "Recent Files",
                    color = ObsidianColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                if (error != null) Text(error, color = ObsidianColors.Danger, fontSize = 12.sp)

                if (page == "Recent") {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (recent.isEmpty()) {
                            Text("Files you open or save appear here.", color = ObsidianColors.TextMuted, fontSize = 13.sp)
                        }
                        recent.filter { it.name.contains(search, ignoreCase = true) }.forEach { file ->
                            StudioButton(file.name, Modifier.fillMaxWidth(), Glyph.File) { onOpenRecent(file) }
                        }
                    }
                } else {
                    val shown = Templates.filter {
                        (category == "All" || it.category == category) && it.title.contains(search, ignoreCase = true)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("All", "Blank", "Gameplay", "Themed").forEach { name ->
                                    val active = name == category
                                    Text(
                                        name,
                                        color = if (active) Color.Black else ObsidianColors.TextMuted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                            .background(if (active) ObsidianColors.TextPrimary else Color.Transparent)
                                            .clickable { category = name }
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                        items(shown, key = { it.id }) { template ->
                            Card(template.title, template.category, { onTemplate(template) }) {
                                TemplateArt(template.id, Modifier.size(100.dp).clip(RoundedCornerShape(8.dp)))
                            }
                        }
                        item {
                            Card("Add template", "From a place file…", onOpenFile) {
                                GlyphIcon(Glyph.Plus, ObsidianColors.TextPrimary, size = 36.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideItem(label: String, glyph: String, active: Boolean, onClick: () -> Unit) {
    val color = if (active) Color(0xFF0B0C10) else ObsidianColors.TextMuted
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (active) ObsidianColors.TextPrimary else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(glyph, color, size = 16.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, color = color, fontSize = 13.sp)
    }
}

@Composable
private fun Card(title: String, subtitle: String, onClick: () -> Unit, art: @Composable () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).background(ObsidianColors.Card)
            .border(1.dp, ObsidianColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(116.dp), contentAlignment = Alignment.Center) { art() }
        Column(Modifier.fillMaxWidth().background(ObsidianColors.Panel).padding(10.dp)) {
            Text(title, color = ObsidianColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = ObsidianColors.TextMuted, fontSize = 11.sp, maxLines = 1)
        }
    }
}
