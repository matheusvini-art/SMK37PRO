package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.ui.MainUiState
import com.smk37.companion.audio.AudioOutputRoute
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

@Composable
fun DiagnosticsSection(
    uiState: MainUiState,
    onTestAudio: () -> Unit,
    onTestLed: () -> Unit,
    onTestFader: (Int) -> Unit,
    audioOutputRoutes: List<AudioOutputRoute>,
    selectedAudioRouteId: Int?,
    audioRouteStatus: String,
    onSelectAudioRoute: (Int?) -> Unit,
    onExportReport: () -> Unit,
    isMidiRecording: Boolean,
    midiRecordedEventCount: Int,
    onToggleMidiRecording: () -> Unit,
    onExportMidiRecording: () -> Unit,
    modifier: Modifier = Modifier
) {
    var routeMenuExpanded by remember { mutableStateOf(false) }
    val selectedRoute = audioOutputRoutes.firstOrNull { it.id == selectedAudioRouteId }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("DIAGNÓSTICO", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Verificação do app e do controlador conectado", color = PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            StatusLine("MIDI", if (uiState.isMidiConnected) "Conectado" else "Desconectado", uiState.isMidiConnected)
            StatusLine("Motor de áudio", if (uiState.audioEngineRunning) "Ativo" else "Inativo", uiState.audioEngineRunning)
            StatusLine("Controlador", uiState.connectedDeviceName ?: "Não identificado", uiState.isMidiConnected)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("ROTA DE ÁUDIO", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Escolha a saída física. A opção automática prioriza o USB identificado como SMK/M-VAVE e retorna ao Android quando ele não está presente.",
                    color = PureWhite,
                    fontSize = 12.sp
                )
                Box {
                    OutlinedButton(
                        onClick = { routeMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(selectedRoute?.label ?: "AUTOMÁTICA", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    DropdownMenu(expanded = routeMenuExpanded, onDismissRequest = { routeMenuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Automática · SMK USB / Android") },
                            onClick = { routeMenuExpanded = false; onSelectAudioRoute(null) }
                        )
                        audioOutputRoutes.forEach { route ->
                            DropdownMenuItem(
                                text = { Text(route.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = { routeMenuExpanded = false; onSelectAudioRoute(route.id) }
                            )
                        }
                    }
                }
                Text(audioRouteStatus, color = LimeAccent, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onTestAudio,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("TESTAR ÁUDIO", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = onTestLed,
                    enabled = uiState.isMidiConnected,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("TESTAR LED 1", fontSize = 12.sp) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("TESTE DOS FADERS", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Toque em um teste e mova o fader físico correspondente para gerar uma mensagem MIDI real.", color = SoftGray, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0..3).forEach { index ->
                        OutlinedButton(
                            onClick = { onTestFader(index) },
                            enabled = uiState.isMidiConnected,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("F" + (index + 1), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("ÚLTIMA MENSAGEM", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(uiState.lastMidiInputMessage, color = PureWhite, fontSize = 12.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("HISTÓRICO MIDI", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(uiState.midiEventLog.size.toString() + "/80", color = SoftGray, fontSize = 12.sp)
                }
                Surface(
                    color = GraphiteSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GraphiteBorder)
                ) {
                    if (uiState.midiEventLog.isEmpty()) {
                        Text(
                            "Ainda não chegaram mensagens MIDI. Conecte o SMK-37 e toque uma tecla ou mova um controle.",
                            color = SoftGray,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(uiState.midiEventLog.take(20)) { item ->
                                Text(
                                    item,
                                    color = PureWhite,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CAPTURA MIDI", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Grava as mensagens recebidas do controlador com tempo relativo e exporta um arquivo MIDI Standard (SMF).",
                    color = SoftGray,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onToggleMidiRecording,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(if (isMidiRecording) "PARAR CAPTURA" else "INICIAR CAPTURA", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = onExportMidiRecording,
                        enabled = !isMidiRecording && midiRecordedEventCount > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("EXPORTAR .MID", fontSize = 11.sp) }
                }
                Text(
                    (if (isMidiRecording) "GRAVANDO · " else "CAPTURA PARADA · ") + midiRecordedEventCount + " eventos",
                    color = if (isMidiRecording) LimeAccent else SoftGray,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = onExportReport,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("EXPORTAR RELATÓRIO DE DIAGNÓSTICO") }
            Text(
                "Os testes enviam sinais pelo app. Eles não comprovam, sozinhos, o som no P2, a cor física dos LEDs ou a latência. Confira cada resultado no teclado e no aparelho.",
                color = SoftGray,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().background(GraphiteSurface, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(label, color = SoftGray, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = if (ok) LimeAccent else PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
