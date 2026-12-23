package com.smk37.companion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    val shape = RoundedCornerShape(22.dp)
    NavigationRail(
        modifier = Modifier
            .fillMaxHeight()
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, GraphiteBorder), shape),
        containerColor = GraphiteSurface,
        contentColor = PureWhite,
        header = {
            Column(
                modifier = Modifier.padding(top = 18.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                androidx.compose.material3.Surface(
                    color = LimeAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        Icons.Default.Piano,
                        contentDescription = "SMK37 Companion",
                        tint = LimeAccent,
                        modifier = Modifier.padding(10.dp).size(24.dp)
                    )
                }
                Text("SMK37", color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                Text("STUDIO", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.2f)
            }
        }
    ) {
        WorkspaceSection.values().forEach { section ->
            val active = selected == section
            NavigationRailItem(
                selected = active,
                onClick = { onSelect(section) },
                icon = {
                    Icon(
                        section.icon,
                        contentDescription = section.label,
                        modifier = Modifier.size(21.dp)
                    )
                },
                label = {
                    Text(
                        section.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = LimeAccent,
                    selectedTextColor = LimeAccent,
                    indicatorColor = LimeAccent.copy(alpha = 0.14f),
                    unselectedIconColor = SoftGray,
                    unselectedTextColor = SoftGray
                )
            )
        }
    }
}

@Composable
fun WorkspaceNavigationBar(
    selected: WorkspaceSection,
    onSelect: (WorkspaceSection) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    NavigationBar(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, GraphiteBorder), shape),
        containerColor = GraphiteSurface,
        contentColor = PureWhite,
        tonalElevation = 0.dp
    ) {
        WorkspaceSection.values().forEach { section ->
            val active = selected == section
            NavigationBarItem(
                selected = active,
                onClick = { onSelect(section) },
                icon = {
                    Icon(
                        section.icon,
                        contentDescription = section.label,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        section.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = LimeAccent,
                    selectedTextColor = LimeAccent,
                    indicatorColor = LimeAccent.copy(alpha = 0.14f),
                    unselectedIconColor = SoftGray,
                    unselectedTextColor = SoftGray
                )
            )
        }
    }
}
