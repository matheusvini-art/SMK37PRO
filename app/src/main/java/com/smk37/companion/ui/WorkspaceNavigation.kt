package com.smk37.companion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smk37.companion.ui.theme.DesignTokens
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

enum class WorkspaceSection(val label: String, val icon: ImageVector) {
    TOCAR("Palco", Icons.Default.Home),
    SONS("Timbres", Icons.Default.LibraryMusic),
    PADS("Pads", Icons.Default.GridView),
    MIXER_E_FX("Mixer", Icons.Default.GraphicEq),
    EFEITOS("Efeitos", Icons.Default.Tune),
    AJUSTES("Sistema", Icons.Default.Settings)
}

@Composable
fun WorkspaceNavigationRail(
    selected: WorkspaceSection,
    onSelect: (WorkspaceSection) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxHeight().width(196.dp).padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("SMK37", color = PureWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Text("COMPANION", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        WorkspaceSection.values().forEach { section ->
            RailItem(section = section, selected = selected == section, onClick = { onSelect(section) })
        }
    }
}

@Composable
private fun RailItem(section: WorkspaceSection, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = if (selected) LimeAccent else GraphiteCard,
        contentColor = if (selected) LimeDarkText else SoftGray,
        shape = RoundedCornerShape(14.dp),
        border = if (selected) null else BorderStroke(1.dp, GraphiteBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = DesignTokens.Space16, vertical = DesignTokens.Space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(section.icon, contentDescription = section.label, modifier = Modifier.size(20.dp))
            Text(section.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun WorkspaceNavigationBar(selected: WorkspaceSection, onSelect: (WorkspaceSection) -> Unit) {
    Surface(
        color = GraphiteSurface,
        contentColor = PureWhite,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, GraphiteBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WorkspaceSection.values().forEach { section ->
                val active = selected == section
                Column(
                    modifier = Modifier.weight(1f).clickable { onSelect(section) }
                        .padding(vertical = DesignTokens.Space12),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(section.icon, contentDescription = section.label, tint = if (active) LimeAccent else SoftGray, modifier = Modifier.size(20.dp))
                    Text(
                        section.label,
                        color = if (active) LimeAccent else SoftGray,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
