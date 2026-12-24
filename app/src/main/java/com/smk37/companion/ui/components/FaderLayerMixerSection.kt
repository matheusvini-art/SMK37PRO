package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.PerformanceLayerCatalog
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.PerformanceLayerColors
import com.smk37.companion.ui.theme.SoftGray

private val layerNames = listOf("PIANO ACÚSTICO", "SYNTH / PAD", "PIANO ELÉTRICO", "BAIXO", "CORDAS", "CORAL", "ÓRGÃO", "ATMOSFERA")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FaderLayerMixerSection(
    ccNumbers: List<Int?>,
    isMidiConnected: Boolean,
    faderLayerTargets: List<Int>,
    selectedBank: Int,
    onSelectBank: (Int) -> Unit,
    volumes: List<Float>,
    pans: List<Float>,
    mutes: List<Boolean>,
    solos: List<Boolean>,
    onLayerVolumeChange: (Int, Float) -> Unit,
    onLayerPanChange: (Int, Float) -> Unit,
    onLayerMuteChange: (Int, Boolean) -> Unit,
    onLayerSoloChange: (Int, Boolean) -> Unit,
    programs: List<Int>,
    octaveShifts: List<Int>,
    learningIndex: Int?,
    testingIndex: Int?,
    onLearn: (Int) -> Unit,
    onTest: (Int) -> Unit,
    onClearMapping: (Int) -> Unit,
    onSelectFaderLayer: (Int, Int) -> Unit,
    onSelectProgram: (Int, Int) -> Unit,
    onSelectOctave: (Int, Int) -> Unit,
    modulationEnabled: Boolean,
    modulationCcNumber: Int,
    modulationValue: Int,
    learningModulation: Boolean,
    onLearnModulation: () -> Unit,
    onModulationEnabledChange: (Boolean) -> Unit,
    patchModeEnabled: Boolean,
    patchTargetLayer: Int,
    lastPatchProgram: Int?,
    onPatchModeEnabledChange: (Boolean) -> Unit,
    onPatchTargetLayerChange: (Int) -> Unit,
    settingsOnly: Boolean = false,
    showControllerSections: Boolean = true,
    showFaderLearnControls: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("CONTROLADOR FÍSICO", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("4 faders físicos · 8 camadas independentes", color = SoftGray, fontSize = 12.sp)
                }
                Text("SMK-37 PRO", color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                "Alterne os bancos para controlar as oito camadas disponíveis com os quatro faders físicos.",
                color = SoftGray,
                fontSize = 12.sp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Banco 1" to "Camadas 1–4", "Banco 2" to "Camadas 5–8").forEachIndexed { index, pair ->
                    val active = selectedBank == index
                    Surface(
                        onClick = { onSelectBank(index) },
                        modifier = Modifier.weight(1f),
                        color = if (active) LimeAccent.copy(alpha = 0.14f) else GraphiteSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (active) LimeAccent else GraphiteBorder)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(pair.first, color = if (active) LimeAccent else PureWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text(pair.second, color = SoftGray, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth < 560.dp -> 1
                    maxWidth < 1040.dp -> 2
                    else -> 4
                }
                val totalGaps = 10.dp * (columns - 1)
                val faderCardWidth = (maxWidth - totalGaps) / columns
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
            repeat(4) { faderIndex ->
                val targetLayer = faderLayerTargets.getOrNull(faderIndex)?.coerceIn(0, 7) ?: listOf(0, 1, 2, 3)[faderIndex]
                val layerAccent = PerformanceLayerColors[targetLayer]
                val volume = volumes.getOrNull(targetLayer)?.coerceIn(0f, 1f) ?: 0f
                val pan = com.smk37.companion.data.LayerMixerRules.normalizePan(pans.getOrNull(targetLayer) ?: 0.5f)
                val muted = mutes.getOrNull(targetLayer) ?: false
                val solo = solos.getOrNull(targetLayer) ?: false
                val cc = ccNumbers.getOrNull(faderIndex)
                val program = programs.getOrNull(targetLayer) ?: PerformanceLayerCatalog.defaultPrograms[targetLayer]
                val octave = octaveShifts.getOrNull(targetLayer) ?: 0
                var targetMenuExpanded by remember(faderIndex) { mutableStateOf(false) }
                var toneMenuExpanded by remember(faderIndex) { mutableStateOf(false) }
                var octaveMenuExpanded by remember(faderIndex) { mutableStateOf(false) }
                val toneOptions = PerformanceLayerCatalog.tonesFor(targetLayer)
                val selectedTone = toneOptions.firstOrNull { it.program == program }?.label ?: "GM ${program + 1}"
                val selectedOctave = PerformanceLayerCatalog.octaveLabel(octave)

                Column(
                    modifier = Modifier.width(faderCardWidth)
                        .background(GraphiteSurface, RoundedCornerShape(16.dp))
                        .border(1.dp, GraphiteBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("FADER ${faderIndex + 1}", color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            Text(cc?.let { "ENTRADA MIDI · CC $it" } ?: "ENTRADA MIDI · NÃO VINCULADA", color = SoftGray, fontSize = 12.sp)
                        }
                        if (showControllerSections || showFaderLearnControls) {
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (showControllerSections) {
                                    TextButton(
                                        onClick = { onTest(faderIndex) },
                                        enabled = isMidiConnected,
                                        modifier = Modifier.heightIn(min = 40.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            when {
                                                !isMidiConnected -> "CONECTE MIDI"
                                                testingIndex == faderIndex -> "MOVA AGORA…"
                                                cc == null -> "TESTAR / VINCULAR"
                                                else -> "TESTAR"
                                            },
                                            color = LimeAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { onLearn(faderIndex) },
                                    enabled = isMidiConnected,
                                    modifier = Modifier.heightIn(min = 40.dp),
                                    color = if (learningIndex == faderIndex) LimeAccent else LimeAccent.copy(alpha = 0.14f),
                                    contentColor = if (learningIndex == faderIndex) GraphiteCard else LimeAccent,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, LimeAccent.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        if (learningIndex == faderIndex) "MOVA AGORA…" else "APRENDER",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (!settingsOnly) Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("INSTRUMENTO CONTROLADO", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Box {
                                TextButton(
                                    onClick = { targetMenuExpanded = true },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                                ) {
                                    Text(layerNames[targetLayer], color = layerAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                DropdownMenu(expanded = targetMenuExpanded, onDismissRequest = { targetMenuExpanded = false }) {
                                    layerNames.forEachIndexed { layer, name ->
                                        DropdownMenuItem(
                                            text = { Text(name, fontSize = 12.sp) },
                                            onClick = { targetMenuExpanded = false; onSelectFaderLayer(faderIndex, layer) }
                                        )
                                    }
                                }
                            }
                        }
                        if (cc != null) {
                            TextButton(onClick = { onClearMapping(faderIndex) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                                Text("DESVINCULAR", color = SoftGray, fontSize = 12.sp)
                            }
                        }
                    }

                    if (!settingsOnly) Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            TextButton(
                                onClick = { toneMenuExpanded = true },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                            ) {
                                Text("SOM · $selectedTone", color = PureWhite, fontSize = 12.sp, maxLines = 1)
                            }
                            DropdownMenu(expanded = toneMenuExpanded, onDismissRequest = { toneMenuExpanded = false }) {
                                toneOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label, fontSize = 12.sp) },
                                        onClick = { toneMenuExpanded = false; onSelectProgram(targetLayer, option.program) }
                                    )
                                }
                            }
                        }
                        Box {
                            TextButton(
                                onClick = { octaveMenuExpanded = true },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp, vertical = 0.dp)
                            ) {
                                Text("${selectedOctave}", color = SoftGray, fontSize = 12.sp, maxLines = 1)
                            }
                            DropdownMenu(expanded = octaveMenuExpanded, onDismissRequest = { octaveMenuExpanded = false }) {
                                PerformanceLayerCatalog.octaveOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label, fontSize = 12.sp) },
                                        onClick = { octaveMenuExpanded = false; onSelectOctave(targetLayer, option.shift) }
                                    )
                                }
                            }
                        }
                    }
                    if (!settingsOnly) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("VOLUME", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${(volume * 100).toInt()}%", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(value = volume, onValueChange = { onLayerVolumeChange(targetLayer, it) }, valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("PAN", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(com.smk37.companion.data.LayerMixerRules.panLabel(pan), color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(value = pan, onValueChange = { onLayerPanChange(targetLayer, it) }, valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onLayerMuteChange(targetLayer, !muted) }, modifier = Modifier.weight(1f).heightIn(min = 44.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Text(if (muted) "MUTE ATIVO" else "MUTE", color = if (muted) LimeAccent else SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { onLayerSoloChange(targetLayer, !solo) }, modifier = Modifier.weight(1f).heightIn(min = 44.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                                Text(if (solo) "SOLO ATIVO" else "SOLO", color = if (solo) LimeAccent else SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
                }
            }

            if (showControllerSections) Surface(color = GraphiteSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, GraphiteBorder)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("MODULAÇÃO", color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Roda física · MIDI CC $modulationCcNumber", color = SoftGray, fontSize = 12.sp)
                        }
                        TextButton(onClick = onLearnModulation, enabled = isMidiConnected, modifier = Modifier.heightIn(min = 44.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                            Text(if (learningModulation) "MOVA A RODA…" else "APRENDER", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Switch(checked = modulationEnabled, onCheckedChange = onModulationEnabledChange)
                    }
                    LinearProgressIndicator(
                        progress = (modulationValue.coerceIn(0, 127) / 127f),
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = LimeAccent,
                        trackColor = GraphiteBorder
                    )
                    Text(
                        if (modulationEnabled) "MOD WHEEL · ${(modulationValue * 100 / 127)}%" else "MOD WHEEL DESATIVADA",
                        color = SoftGray,
                        fontSize = 12.sp
                    )
                }
            }

            if (showControllerSections) Surface(color = GraphiteSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, GraphiteBorder)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("PATCH MIDI", color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Recebe MIDI Program Change", color = SoftGray, fontSize = 12.sp)
                        }
                        Switch(checked = patchModeEnabled, onCheckedChange = onPatchModeEnabledChange)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("INSTRUMENTO QUE RECEBE O PATCH", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            var patchLayerMenuExpanded by remember { mutableStateOf(false) }
                            Box {
                                TextButton(
                                    onClick = { patchLayerMenuExpanded = true },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                                ) {
                                    Text(layerNames[patchTargetLayer.coerceIn(0, 7)], color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                DropdownMenu(expanded = patchLayerMenuExpanded, onDismissRequest = { patchLayerMenuExpanded = false }) {
                                    layerNames.forEachIndexed { layer, name ->
                                        DropdownMenuItem(
                                            text = { Text(name, fontSize = 12.sp) },
                                            onClick = { patchLayerMenuExpanded = false; onPatchTargetLayerChange(layer) }
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            lastPatchProgram?.let { "ÚLTIMO · GM ${it + 1}" } ?: "AGUARDANDO PATCH",
                            color = if (lastPatchProgram == null) SoftGray else LimeAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        if (patchModeEnabled) "Ao receber Program Change MIDI, o aplicativo troca o timbre da camada selecionada. O botão PATCH físico só controla o aplicativo se o SMK enviar esse evento MIDI ao host." else "Recebimento de Program Change desativado. O Patch interno do teclado continua independente.",
                        color = SoftGray,
                        fontSize = 12.sp
                    )
                }
            }
    }
}
