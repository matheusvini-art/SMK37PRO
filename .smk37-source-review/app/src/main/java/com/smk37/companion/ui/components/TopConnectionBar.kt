package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.midi.MidiDeviceUi
import com.smk37.companion.ui.CompanionRoute
import com.smk37.companion.ui.theme.CoralAlert
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

/** Single-row console header: designed for the app's locked landscape layout. */
@Composable
fun TopConnectionBar(
    route: CompanionRoute,
    onSelectRoute: (CompanionRoute) -> Unit,
    isMidiConnected: Boolean,
    usbMidiEnabled: Boolean,
    connectedDeviceName: String?,
    midiDevices: List<MidiDeviceUi>,
    onToggleUsbMidi: () -> Unit,
    onConnectDeviceById: (Int) -> Unit,
    presets: List<CompanionPreset>,
    activePreset: CompanionPreset,
    onSelectPreset: (String) -> Unit,
    onCreatePreset: (String, String) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var presetMenuExpanded by remember { mutableStateOf(false) }
    var deviceMenuExpanded by remember { mutableStateOf(false) }
    var showNewPresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var newPresetSetlist by remember { mutableStateOf("Culto") }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val phoneLayout = maxWidth < 620.dp
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GraphiteSurface)
                .border(1.dp, GraphiteBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = if (phoneLayout) 9.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (phoneLayout) 8.dp else 0.dp)
        ) {
            if (phoneLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(LimeAccent),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Piano, contentDescription = null, tint = LimeDarkText, modifier = Modifier.size(23.dp)) }
                        androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("SMK37 PRO", color = PureWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, maxLines = 1)
                            Text("COMPANION", color = SoftGray, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    Box {
                        Surface(
                            onClick = {
                                val wasDisabled = !usbMidiEnabled
                                onToggleUsbMidi()
                                if (wasDisabled && midiDevices.size > 1) deviceMenuExpanded = true
                            },
                            color = if (isMidiConnected) ColorHex.greenPanel else GraphiteCard,
                            contentColor = if (usbMidiEnabled) LimeAccent else PureWhite,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, if (usbMidiEnabled) LimeAccent.copy(alpha = 0.35f) else GraphiteBorder)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(if (isMidiConnected) LimeAccent else if (usbMidiEnabled) CoralAlert else SoftGray))
                                Spacer(Modifier.width(7.dp))
                                Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when { !usbMidiEnabled -> "USB MIDI OFF"; isMidiConnected -> "MIDI CONECTADO"; else -> "USB ATIVO" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        DropdownMenu(expanded = deviceMenuExpanded, onDismissRequest = { deviceMenuExpanded = false }) {
                            midiDevices.forEach { device ->
                                DropdownMenuItem(
                                    text = { Text("${device.name} · ${device.transportType}") },
                                    onClick = { deviceMenuExpanded = false; onConnectDeviceById(device.id) }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { presetMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Text("PRESET  ·  ${activePreset.name}", color = PureWhite, style = MaterialTheme.typography.labelLarge,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = presetMenuExpanded, onDismissRequest = { presetMenuExpanded = false }) {
                            presets.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.name, fontWeight = if (preset.id == activePreset.id) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = { presetMenuExpanded = false; onSelectPreset(preset.id) }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = if (activePreset.isFavorite) LimeAccent else SoftGray)
                    ) { Text(if (activePreset.isFavorite) "★" else "☆", style = MaterialTheme.typography.titleLarge) }
                    OutlinedButton(
                        onClick = { newPresetName = ""; newPresetSetlist = "Culto"; showNewPresetDialog = true },
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) { Icon(Icons.Default.Add, contentDescription = "Novo preset", tint = LimeAccent, modifier = Modifier.size(20.dp)) }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.weight(1f)) {
                        HeaderNavAction("PALCO", route == CompanionRoute.STAGE, { Icon(Icons.Default.Piano, null, modifier = Modifier.size(16.dp)) }, Modifier.fillMaxWidth()) {
                            onSelectRoute(CompanionRoute.STAGE)
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        HeaderNavAction("RGB", route == CompanionRoute.RGB_CONTROL, { Icon(Icons.Default.Palette, null, modifier = Modifier.size(16.dp)) }, Modifier.fillMaxWidth()) {
                            onSelectRoute(CompanionRoute.RGB_CONTROL)
                        }
                    }
                    Button(
                        onClick = onOpenStudio,
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LimeAccent, contentColor = LimeDarkText),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("STUDIO", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(LimeAccent),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Piano, contentDescription = null, tint = LimeDarkText, modifier = Modifier.size(21.dp)) }
                        androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("SMK37", color = PureWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, maxLines = 1)
                            Text("COMPANION PRO", color = SoftGray, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    Box {
                        Surface(
                            onClick = {
                                val wasDisabled = !usbMidiEnabled
                                onToggleUsbMidi()
                                if (wasDisabled && midiDevices.size > 1) deviceMenuExpanded = true
                            },
                            color = if (isMidiConnected) ColorHex.greenPanel else GraphiteCard,
                            contentColor = if (usbMidiEnabled) LimeAccent else PureWhite,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (usbMidiEnabled) LimeAccent.copy(alpha = 0.35f) else GraphiteBorder)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(if (isMidiConnected) LimeAccent else if (usbMidiEnabled) CoralAlert else SoftGray))
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(when { !usbMidiEnabled -> "USB MIDI OFF"; isMidiConnected -> "USB MIDI ON"; else -> "USB ATIVO" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        DropdownMenu(expanded = deviceMenuExpanded, onDismissRequest = { deviceMenuExpanded = false }) {
                            midiDevices.forEach { device -> DropdownMenuItem(text = { Text("${device.name} · ${device.transportType}") }, onClick = { deviceMenuExpanded = false; onConnectDeviceById(device.id) }) }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { presetMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                            Text("PRESET  ·  ${activePreset.name}", color = PureWhite, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = presetMenuExpanded, onDismissRequest = { presetMenuExpanded = false }) {
                            presets.forEach { preset -> DropdownMenuItem(text = { Text(preset.name, fontWeight = if (preset.id == activePreset.id) FontWeight.Bold else FontWeight.Normal) }, onClick = { presetMenuExpanded = false; onSelectPreset(preset.id) }) }
                        }
                    }
                    OutlinedButton(onClick = onToggleFavorite, modifier = Modifier.size(40.dp), shape = RoundedCornerShape(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = if (activePreset.isFavorite) LimeAccent else SoftGray)) {
                        Text(if (activePreset.isFavorite) "★" else "☆", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(onClick = { newPresetName = ""; newPresetSetlist = "Culto"; showNewPresetDialog = true }, modifier = Modifier.size(40.dp), shape = RoundedCornerShape(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Novo preset", tint = LimeAccent, modifier = Modifier.size(18.dp))
                    }
                    HeaderNavAction("PALCO", route == CompanionRoute.STAGE, { Icon(Icons.Default.Piano, null, modifier = Modifier.size(15.dp)) }) { onSelectRoute(CompanionRoute.STAGE) }
                    HeaderNavAction("RGB", route == CompanionRoute.RGB_CONTROL, { Icon(Icons.Default.Palette, null, modifier = Modifier.size(15.dp)) }) { onSelectRoute(CompanionRoute.RGB_CONTROL) }
                    Button(onClick = onOpenStudio, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = LimeAccent, contentColor = LimeDarkText), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 11.dp, vertical = 9.dp)) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("STUDIO", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showNewPresetDialog) {
        AlertDialog(
            onDismissRequest = { showNewPresetDialog = false },
            containerColor = GraphiteCard,
            title = { Text("Novo Preset", color = PureWhite) },
            text = {
                androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newPresetName, onValueChange = { newPresetName = it }, singleLine = true,
                        placeholder = { Text("Ex.: Piano + Strings") }, label = { Text("Nome do preset") })
                    OutlinedTextField(value = newPresetSetlist, onValueChange = { newPresetSetlist = it }, singleLine = true,
                        placeholder = { Text("Ex.: Culto de domingo") }, label = { Text("Setlist / ocasião") })
                }
            },
            confirmButton = {
                Button(
                    onClick = { onCreatePreset(newPresetName, newPresetSetlist); showNewPresetDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = LimeAccent, contentColor = LimeDarkText)
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { showNewPresetDialog = false }) { Text("Cancelar", color = SoftGray) } }
        )
    }
}

@Composable
private fun HeaderNavAction(label: String, selected: Boolean, icon: @Composable () -> Unit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        color = if (selected) LimeAccent else GraphiteCard,
        contentColor = if (selected) LimeDarkText else SoftGray,
        shape = RoundedCornerShape(10.dp),
        border = if (selected) null else BorderStroke(1.dp, GraphiteBorder)
    ) {
        Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            icon()
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

private object ColorHex {
    val greenPanel = androidx.compose.ui.graphics.Color(0xFF1B2A22)
}
