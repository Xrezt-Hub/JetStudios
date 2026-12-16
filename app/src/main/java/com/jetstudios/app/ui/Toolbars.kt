package com.jetstudios.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetstudios.app.ui.theme.ObsidianColors

data class Action(
    val label: String,
    val glyph: String,
    val tint: Color = ObsidianColors.TextPrimary,
    val active: Boolean = false,
    val enabled: Boolean = true,
    val run: () -> Unit,
)

/**
 * One compact header row (menus, quick actions, tabs) with a ribbon under it.
 * The chevron hides the ribbon to leave only the single row.
 */
@Composable
fun StudioHeader(
    placeTitle: String,
    menus: List<Pair<String, List<Action>>>,
    quick: List<Action>,
    tabs: List<String>,
    tab: String,
    onTab: (String) -> Unit,
    ribbonOpen: Boolean,
    onToggleRibbon: () -> Unit,
    ribbonLead: @Composable () -> Unit,
    ribbon: List<List<Action>>,
) {
    Column(Modifier.fillMaxWidth().background(ObsidianColors.Panel)) {
        Row(
            Modifier.fillMaxWidth().height(40.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Wordmark(22)
            menus.forEach { (name, actions) -> Menu(name, actions) }
            VerticalDivider(Modifier.height(20.dp), color = ObsidianColors.Border)
            quick.forEach { action ->
                Box(
                    Modifier.size(32.dp).clickable(enabled = action.enabled, onClick = action.run)
                        .alpha(if (action.enabled) 1f else 0.35f),
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(action.glyph, action.tint, size = 16.dp) }
            }
            VerticalDivider(Modifier.height(20.dp), color = ObsidianColors.Border)
            tabs.forEach { name ->
                Text(
                    name,
                    color = if (name == tab) ObsidianColors.TextPrimary else ObsidianColors.TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (name == tab) ObsidianColors.Selected else Color.Transparent)
                        .clickable { onTab(name) }.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Box(Modifier.size(32.dp).clickable(onClick = onToggleRibbon), contentAlignment = Alignment.Center) {
                GlyphIcon(if (ribbonOpen) Glyph.ChevronUp else Glyph.ChevronDown, ObsidianColors.TextMuted, size = 16.dp)
            }
            Spacer(Modifier.width(12.dp))
            Text(placeTitle, color = ObsidianColors.TextMuted, fontSize = 12.sp, maxLines = 1)
        }
        HorizontalDivider(color = ObsidianColors.Border)
        if (ribbonOpen) {
            Row(
                Modifier.fillMaxWidth().height(60.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ribbonLead()
                ribbon.forEach { group ->
                    VerticalDivider(Modifier.padding(horizontal = 6.dp).height(44.dp), color = ObsidianColors.Border)
                    group.forEach { RibbonButton(it) }
                }
            }
            HorizontalDivider(color = ObsidianColors.Border)
        }
    }
}

@Composable
private fun Menu(name: String, actions: List<Action>) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            name,
            color = ObsidianColors.TextPrimary,
            fontSize = 13.sp,
            modifier = Modifier.clickable { open = true }.padding(horizontal = 9.dp, vertical = 8.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label, fontSize = 13.sp) },
                    leadingIcon = { GlyphIcon(action.glyph, action.tint, size = 16.dp) },
                    enabled = action.enabled,
                    onClick = {
                        open = false
                        action.run()
                    },
                )
            }
        }
    }
}

@Composable
private fun RibbonButton(action: Action) {
    Column(
        Modifier.widthIn(min = 56.dp).clip(RoundedCornerShape(8.dp))
            .background(if (action.active) ObsidianColors.Selected else Color.Transparent)
            .clickable(enabled = action.enabled, onClick = action.run)
            .alpha(if (action.enabled) 1f else 0.35f)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GlyphIcon(action.glyph, action.tint, size = 22.dp)
        Text(action.label, color = ObsidianColors.TextPrimary, fontSize = 11.sp, maxLines = 1)
    }
}
