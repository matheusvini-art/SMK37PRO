package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.audio.AudioOutputRoute
import com.smk37.companion.midi.MidiDeviceUi
import com.smk37.companion.ui.theme.CoralAlert
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.MidiOnline
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

/** Global instrument strip: connection state and the active scene live here, once. */
@Composable
fun TopConnectionBar(
    isMidiConnected: Boolean,
    isMidiConnecting: Boolean,
    midiConnectionStatus: String,
    usbMidiEnabled: Boolean,
    connectedDeviceName: String?,
    midiDevices: List<MidiDeviceUi>,
    onToggleUsbMidi: () -> Unit,
    onRetryMidiConnection: () -> Unit,
    onConnectDeviceById: (Int) -> Unit,
    presets: List<CompanionPreset>,
    activePreset: CompanionPreset,
    onSelectPreset: (String) -> Unit,
    onCreatePreset: (String, String) -> Unit,
    onDuplicatePreset: () -> Unit,
    onToggleFavorite: () -> Unit,
    audioOutputRoutes: List<AudioOutputRoute>,
    selectedAudioRouteId: Int?,
    audioRouteStatus: String,
    onSelectAudioRoute: (Int?) -> Unit,
    onTestAudioOutput: () -> Unit,
    modifier: Modifier = Modifier
) {
    var presetMenuExpanded by remember { mutableStateOf(false) }
    var deviceMenuExpanded by remember { mutableStateOf(false) }
    var audioRouteMenuExpanded by remember { mutableStateOf(false) }
    val selectedAudioRoute = audioOutputRoutes.firstOrNull { it.id == selectedAudioRouteId }
    var actionsExpanded by remember { mutableStateOf(false) }
    var showNewPresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var newPresetSetlist by remember { mutableStateOf("Culto") }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val phone = maxWidth < 600.dp
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (phone) 12.dp else 18.dp, vertical = if (phone) 4.dp else 7.dp),
            color = GraphiteSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, GraphiteBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = if (phone) 13.dp else 20.dp, vertical = if (phone) 9.dp else 13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = LimeAccent, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Piano, contentDescription = null, tint = LimeDarkText, modifier = Modifier.padding(9.dp).size(22.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("SMK37 STUDIO", color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                        Text("MIDI PERFORMANCE SYSTEM", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Box {
                        Surface(
                            onClick = { if (!usbMidiEnabled) onToggleUsbMidi() else deviceMenuExpanded = true },
                            color = if (isMidiConnected) MidiOnline.copy(alpha = 0.12f) else GraphiteCard,
                            contentColor = if (isMidiConnected) MidiOnline else if (isMidiConnecting) LimeAccent else if (usbMidiEnabled) CoralAlert else SoftGray,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (isMidiConnected) MidiOnline.copy(alpha = 0.42f) else GraphiteBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = if (phone) 10.dp else 13.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(if (isMidiConnected) MidiOnline else if (isMidiConnecting) LimeAccent else if (usbMidiEnabled) CoralAlert else SoftGray))
                                Icon(Icons.Default.Usb, contentDescription = "Conexão MIDI", modifier = Modifier.size(15.dp))
                                Text(
                                    when {
                                        isMidiConnecting -> "Conectando"
                                        isMidiConnected -> if (connectedDeviceName.isNullOrBlank()) "SMK-37" else connectedDeviceName
                                        usbMidiEnabled -> "Reconectar"
                                        else -> "Conectar"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        DropdownMenu(expanded = deviceMenuExpanded, onDismissRequest = { deviceMenuExpanded = false }) {
                            if (usbMidiEnabled) {
                                DropdownMenuItem(
                                    text = { Text(if (isMidiConnected) "Desconectar MIDI" else "Tentar conectar novamente") },
                                    onClick = { deviceMenuExpanded = false; if (isMidiConnected) onToggleUsbMidi() else onRetryMidiConnection() }
                                )
                                DropdownMenuItem(text = { Text("Desativar conexão MIDI") }, onClick = { deviceMenuExpanded = false; onToggleUsbMidi() })
                            } else {
                                DropdownMenuItem(text = { Text("Ativar conexão MIDI") }, onClick = { deviceMenuExpanded = false; onToggleUsbMidi() })
                            }
                            DropdownMenuItem(text = { Text(midiConnectionStatus, maxLines = 1, overflow = TextOverflow.Ellipsis) }, enabled = false, onClick = {})
                            midiDevices.forEach { device ->
                                DropdownMenuItem(
                                    text = { Text(device.name + " · " + device.transportType) },
                                    onClick = { deviceMenuExpanded = false; onConnectDeviceById(device.id) }
                                )
                            }
                            if (midiDevices.isEmpty()) DropdownMenuItem(text = { Text("Nenhum dispositivo MIDI encontrado") }, enabled = false, onClick = {})
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = { audioRouteMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            color = GraphiteCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GraphiteBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text("SAÍDA DE ÁUDIO", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    selectedAudioRoute?.label ?: "AUTOMÁTICA",
                                    color = LimeAccent,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = audioRouteMenuExpanded,
                            onDismissRequest = { audioRouteMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Automática · SMK / Android") },
                                onClick = { audioRouteMenuExpanded = false; onSelectAudioRoute(null) }
                            )
                            audioOutputRoutes.forEach { route ->
                                DropdownMenuItem(
                                    text = { Text(route.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = { audioRouteMenuExpanded = false; onSelectAudioRoute(route.id) }
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = onTestAudioOutput,
                        modifier = Modifier.sizeIn(minWidth = 72.dp, minHeight = 48.dp)
                    ) { Text("TESTAR", color = LimeAccent, fontWeight = FontWeight.Bold) }
                }
                Text(
                    audioRouteStatus + if (selectedAudioRoute?.label?.contains("Bluetooth", ignoreCase = true) == true ||
                        audioRouteStatus.contains("Bluetooth", ignoreCase = true)) {
                        " · Bluetooth pode ter atraso"
                    } else "",
                    color = SoftGray,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = { presetMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            color = GraphiteCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GraphiteBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("CENA ATIVA", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(activePreset.name, color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("⌄", color = LimeAccent, style = MaterialTheme.typography.titleMedium)
                                }
                            }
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
                    Surface(
                        onClick = onToggleFavorite,
                        color = if (activePreset.isFavorite) LimeAccent.copy(alpha = 0.14f) else GraphiteCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GraphiteBorder)
                    ) {
                        Text(if (activePreset.isFavorite) "★" else "☆", color = if (activePreset.isFavorite) LimeAccent else SoftGray, modifier = Modifier.padding(horizontal = 11.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    Box {
                        Surface(
                            onClick = { actionsExpanded = true },
                            color = GraphiteCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GraphiteBorder)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Ações da cena", tint = SoftGray, modifier = Modifier.padding(12.dp).size(17.dp))
                        }
                        DropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            DropdownMenuItem(text = { Text("Duplicar cena") }, onClick = { actionsExpanded = false; onDuplicatePreset() })
                            DropdownMenuItem(text = { Text("Criar nova cena") }, onClick = { actionsExpanded = false; newPresetName = ""; newPresetSetlist = "Culto"; showNewPresetDialog = true })
                        }
                    }
                    Surface(
                        onClick = { newPresetName = ""; newPresetSetlist = "Culto"; showNewPresetDialog = true },
                        color = LimeAccent,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Nova cena", tint = LimeDarkText, modifier = Modifier.padding(12.dp).size(17.dp))
                    }
                }
            }
        }
    }

    if (showNewPresetDialog) {
        AlertDialog(
            onDismissRequest = { showNewPresetDialog = false },
            containerColor = GraphiteCard,
            title = { Text("Nova cena", color = PureWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        singleLine = true,
                        placeholder = { Text("Ex.: Piano + Strings") },
                        label = { Text("Nome da cena") },
                        colors = TextFieldDefaults.colors(unfocusedContainerColor = GraphiteSurface, focusedContainerColor = GraphiteSurface)
                    )
                    TextField(
                        value = newPresetSetlist,
                        onValueChange = { newPresetSetlist = it },
                        singleLine = true,
                        placeholder = { Text("Ex.: Culto de domingo") },
                        label = { Text("Setlist / ocasião") },
                        colors = TextFieldDefaults.colors(unfocusedContainerColor = GraphiteSurface, focusedContainerColor = GraphiteSurface)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onCreatePreset(newPresetName, newPresetSetlist); showNewPresetDialog = false }, enabled = newPresetName.isNotBlank()) {
                    Text("Salvar cena", color = LimeAccent)
                }
            },
            dismissButton = { TextButton(onClick = { showNewPresetDialog = false }) { Text("Cancelar", color = SoftGray) } }
        )
    }
}
