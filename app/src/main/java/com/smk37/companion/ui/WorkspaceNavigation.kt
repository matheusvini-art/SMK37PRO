package com.smk37.companion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

/**
 * Canonical workspace order shared with the Windows companion.
 * Phones expose four frequent destinations and group Effects, RGB and System under More.
 * Tablets expose all destinations in the expanded navigation rail.
 */
enum class WorkspaceSection(val label: String, val shortLabel: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    TOCAR("Palco", "Palco", Icons.Default.Home),
    SONS("Timbres", "Sons", Icons.Default.LibraryMusic),
    PADS("Pads", "Pads", Icons.Default.GridView),
    MIXER_E_FX("Mixer", "Mixer", Icons.Default.GraphicEq),
    EFEITOS("Efeitos", "FX", Icons.Default.Tune),
    RGB("RGB", "RGB", Icons.Default.Piano),
    AJUSTES("Sistema", "Sistema", Icons.Default.Settings)
}

@Composable
fun WorkspaceNavigationRail(
    selected: WorkspaceSection,
    onSelect: (WorkspaceSection) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxHeight().padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
        color = GraphiteSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(
            modifier = Modifier.width(88.dp).padding(horizontal = 7.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Surface(color = LimeAccent.copy(alpha = 0.16f), shape = RoundedCornerShape(13.dp)) {
                Icon(Icons.Default.Piano, contentDescription = "SMK37 Studio", tint = LimeAccent, modifier = Modifier.padding(10.dp).size(24.dp))
            }
            Text("SMK37", color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
            Text("STUDIO", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.padding(bottom = 5.dp))
            WorkspaceSection.values().forEach { section ->
                val active = selected == section
                Surface(
                    onClick = { onSelect(section) },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (active) LimeAccent.copy(alpha = 0.14f) else GraphiteSurface,
                    shape = RoundedCornerShape(15.dp),
                    border = if (active) BorderStroke(1.dp, LimeAccent.copy(alpha = 0.55f)) else null
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(section.icon, contentDescription = section.label, tint = if (active) LimeAccent else SoftGray, modifier = Modifier.size(21.dp))
                        Text(section.shortLabel, color = if (active) LimeAccent else SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
fun WorkspaceNavigationBar(
    selected: WorkspaceSection,
    onSelect: (WorkspaceSection) -> Unit
) {
    var moreExpanded by remember { mutableStateOf(false) }
    // Keep the phone bar readable on compact devices.
    // Secondary workspaces remain one tap away in the expanded menu.
    val primary = listOf(
        WorkspaceSection.TOCAR,
        WorkspaceSection.SONS,
        WorkspaceSection.PADS,
        WorkspaceSection.MIXER_E_FX
    )
    val secondary = listOf(WorkspaceSection.EFEITOS, WorkspaceSection.RGB, WorkspaceSection.AJUSTES)
    val moreSelected = selected in secondary

    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        color = GraphiteSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, GraphiteBorder),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            primary.forEach { section ->
                val active = selected == section
                Surface(
                    onClick = { onSelect(section) },
                    modifier = Modifier.weight(1f),
                    color = if (active) LimeAccent.copy(alpha = 0.14f) else GraphiteSurface,
                    shape = RoundedCornerShape(13.dp),
                    border = if (active) BorderStroke(1.dp, LimeAccent.copy(alpha = 0.45f)) else null
                ) {
                    Column(
                        modifier = Modifier.heightIn(min = 52.dp).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(9.dp))
                                .background(if (active) LimeAccent else GraphiteCard),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(section.icon, contentDescription = section.label, tint = if (active) LimeDarkText else SoftGray, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            section.shortLabel,
                            color = if (active) LimeAccent else SoftGray,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    onClick = { moreExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (moreSelected) LimeAccent.copy(alpha = 0.14f) else GraphiteSurface,
                    shape = RoundedCornerShape(13.dp),
                    border = if (moreSelected) BorderStroke(1.dp, LimeAccent.copy(alpha = 0.45f)) else null
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(9.dp))
                                .background(if (moreSelected) LimeAccent else GraphiteCard),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MoreHoriz, contentDescription = "Mais áreas", tint = if (moreSelected) LimeDarkText else SoftGray, modifier = Modifier.size(18.dp))
                        }
                        Text("Mais", color = if (moreSelected) LimeAccent else SoftGray, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, fontWeight = if (moreSelected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
                DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                    secondary.forEach { section ->
                        DropdownMenuItem(
                            text = { Text(when (section) { WorkspaceSection.EFEITOS -> "Efeitos"; WorkspaceSection.RGB -> "Iluminação RGB"; else -> "Sistema" }) },
                            leadingIcon = { Icon(section.icon, contentDescription = null) },
                            onClick = {
                                moreExpanded = false
                                onSelect(section)
                            }
                        )
                    }
                }
            }
        }
    }
}
