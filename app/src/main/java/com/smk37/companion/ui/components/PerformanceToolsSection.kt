package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray
import kotlin.math.roundToInt

@Composable
fun ShowModeSection(
    presets: List<CompanionPreset>,
    activePresetId: String,
    onSelectPreset: (String) -> Unit,
    onMovePreset: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = presets.firstOrNull { it.id == activePresetId } ?: presets.firstOrNull()
    val songs = presets.filter { it.setlistName == (active?.setlistName ?: "Geral") }
        .sortedWith(compareBy<CompanionPreset> { it.showOrder }.thenBy { presets.indexOf(it) })
    val activeIndex = songs.indexOfFirst { it.id == activePresetId }.coerceAtLeast(0)
    val previousSong = songs.getOrNull(activeIndex - 1)
    val nextSong = songs.getOrNull(activeIndex + 1)
    var editOrder by remember(active?.setlistName) { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("MODO SHOW", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(active?.setlistName ?: "Lista de músicas", color = PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(if (editOrder) "EDITANDO ORDEM" else "MODO PALCO · BLOQUEADO", color = if (editOrder) LimeAccent else SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Switch(checked = editOrder, onCheckedChange = { editOrder = it })
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GraphiteBorder)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${if (songs.isEmpty()) 0 else activeIndex + 1} / ${songs.size}", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(active?.name ?: "Nenhuma música selecionada", color = PureWhite, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${active?.bpm ?: 120} BPM", color = SoftGray, fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { previousSong?.let { onSelectPreset(it.id) } }, enabled = previousSong != null, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("← ANTERIOR", color = if (previousSong != null) PureWhite else SoftGray)
                        }
                        androidx.compose.material3.Button(onClick = { nextSong?.let { onSelectPreset(it.id) } }, enabled = nextSong != null, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("PRÓXIMA →", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                songs.forEachIndexed { index, song ->
                    Surface(
                        color = if (song.id == activePresetId) LimeAccent.copy(alpha = 0.18f) else GraphiteSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (song.id == activePresetId) LimeAccent else GraphiteBorder)
                    ) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { onSelectPreset(song.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${index + 1}. ${song.name}", color = if (song.id == activePresetId) LimeAccent else PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                    Text(song.soundFontLabel, color = SoftGray, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                }
                            }
                            if (editOrder) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onMovePreset(song.id, -1) }, enabled = index > 0, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text("↑", color = PureWhite) }
                                TextButton(onClick = { onMovePreset(song.id, 1) }, enabled = index < songs.lastIndex, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text("↓", color = PureWhite) }
                            }
                        }
                    }
                }
            }
            Text(
                if (editOrder) "Reordene as músicas com as setas. A troca de preset usa a cena salva; controles MIDI não documentados não são presumidos."
                else "Selecione uma música com um toque. A ordem fica protegida até ativar a edição.",
                color = SoftGray,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun PerformanceToolsSection(
    preset: CompanionPreset,
    bpm: Int,
    onBpmChange: (Int) -> Unit,
    sequencerPlaying: Boolean,
    sequencerStep: Int,
    onArpeggiatorEnabled: (Boolean) -> Unit,
    onArpeggiatorMode: (String) -> Unit,
    onArpeggiatorDivision: (String) -> Unit,
    onArpeggiatorOctaves: (Int) -> Unit,
    onArpeggiatorSwing: (Int) -> Unit,
    onArpeggiatorHold: (Boolean) -> Unit,
    onClearArpeggiatorHold: () -> Unit,
    onNoteRepeatEnabled: (Boolean) -> Unit,
    onNoteRepeatDivision: (String) -> Unit,
    onScaleEnabled: (Boolean) -> Unit,
    onScaleRoot: (Int) -> Unit,
    onScaleType: (String) -> Unit,
    onChordType: (String) -> Unit,
    onSelectSequencerPattern: (Int) -> Unit,
    onCopySequencerPattern: () -> Unit,
    onToggleSequencerStep: (Int, Int) -> Unit,
    onClearSequencerPattern: () -> Unit,
    onToggleSequencerPlayback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPad by remember(preset.id) { mutableIntStateOf(0) }
    var stepPage by remember(preset.id) { mutableIntStateOf(0) }
    var lastTapMs by remember(preset.id) { mutableStateOf(0L) }
    val pattern = preset.sequencerPatterns.getOrNull(preset.activeSequencerPattern)
    val divisions = listOf("1/4", "1/8", "1/8T", "1/16", "1/16T", "1/32")
    val scaleNames = listOf("MAJOR" to "Maior", "MINOR" to "Menor", "PENTATONIC" to "Pentatônica", "BLUES" to "Blues", "DORIAN" to "Dórico", "MIXOLYDIAN" to "Mixolídio")
    val chordNames = listOf("OFF" to "Desligado", "MAJOR" to "Maior", "MINOR" to "Menor", "DIMINISHED" to "Diminuto", "AUGMENTED" to "Aumentado", "SUS2" to "Sus2", "SUS4" to "Sus4", "DOM7" to "Dominante 7", "MAJ7" to "Maior 7", "MIN7" to "Menor 7")
    val roots = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("FUNÇÕES DE PERFORMANCE", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Processamento no aplicativo · independente de botões especiais do teclado", color = SoftGray, fontSize = 12.sp)
            }

            SettingLine(title = "ARPEGGIADOR", subtitle = "Transforma as notas seguradas em uma sequência") {
                Switch(checked = preset.arpeggiatorEnabled, onCheckedChange = onArpeggiatorEnabled)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingSelect(
                    label = "Modo", value = preset.arpeggiatorMode,
                    options = listOf("UP", "DOWN", "UP_DOWN", "RANDOM"),
                    display = { mapOf("UP" to "Subida", "DOWN" to "Descida", "UP_DOWN" to "Sobe e desce", "RANDOM" to "Aleatório")[it] ?: it },
                    onSelect = onArpeggiatorMode, modifier = Modifier.weight(1f), enabled = preset.arpeggiatorEnabled
                )
                SettingSelect(
                    label = "Divisão", value = preset.arpeggiatorDivision,
                    options = divisions, onSelect = onArpeggiatorDivision,
                    modifier = Modifier.weight(1f), enabled = preset.arpeggiatorEnabled
                )
            }
            SettingSlider("Oitavas", preset.arpeggiatorOctaves.toFloat(), 1f..4f, "${preset.arpeggiatorOctaves}", preset.arpeggiatorEnabled) {
                onArpeggiatorOctaves(it.roundToInt())
            }
            SettingSlider("Swing", preset.arpeggiatorSwing.toFloat(), 0f..50f, "${preset.arpeggiatorSwing}%", preset.arpeggiatorEnabled) {
                onArpeggiatorSwing(it.roundToInt())
            }
            SettingLine(title = "HOLD", subtitle = "Mantém notas no arpejador após soltar as teclas") {
                Switch(checked = preset.arpeggiatorHold, onCheckedChange = onArpeggiatorHold, enabled = preset.arpeggiatorEnabled)
            }
            TextButton(onClick = onClearArpeggiatorHold, enabled = preset.arpeggiatorHold) {
                Text("LIMPAR NOTAS PRESAS", color = LimeAccent)
            }

            HorizontalRule()
            SettingLine(title = "NOTE REPEAT", subtitle = "Repete as notas seguradas no andamento definido") {
                Switch(checked = preset.noteRepeatEnabled, onCheckedChange = onNoteRepeatEnabled)
            }
            SettingSelect(
                label = "Divisão do repeat", value = preset.noteRepeatDivision,
                options = divisions, onSelect = onNoteRepeatDivision, enabled = preset.noteRepeatEnabled
            )

            HorizontalRule()
            SettingLine(title = "SCALE", subtitle = "Ajusta as notas recebidas à escala selecionada") {
                Switch(checked = preset.scaleEnabled, onCheckedChange = onScaleEnabled)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingSelect(
                    label = "Tom", value = roots[preset.scaleRoot.coerceIn(0, 11)],
                    options = roots, onSelect = { onScaleRoot(roots.indexOf(it).coerceAtLeast(0)) },
                    modifier = Modifier.weight(1f), enabled = preset.scaleEnabled
                )
                SettingSelect(
                    label = "Escala", value = preset.scaleType,
                    options = scaleNames.map { it.first },
                    display = { key -> scaleNames.firstOrNull { it.first == key }?.second ?: key },
                    onSelect = onScaleType, modifier = Modifier.weight(1f), enabled = preset.scaleEnabled
                )
            }
            SettingSelect(
                label = "Acorde por tecla", value = preset.chordType,
                options = chordNames.map { it.first },
                display = { key -> chordNames.firstOrNull { it.first == key }?.second ?: key },
                onSelect = onChordType
            )

            HorizontalRule()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("SEQUENCIADOR DE DRUM PADS", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("8 padrões · 64 passos · 16 faixas de pad", color = SoftGray, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("BPM $bpm", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    TextButton(
                        onClick = {
                            val now = System.currentTimeMillis()
                            val delta = now - lastTapMs
                            if (delta in 250L..2000L) onBpmChange((60_000L / delta).toInt().coerceIn(40, 240))
                            lastTapMs = now
                        },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) { Text("TAP TEMPO", color = PureWhite, fontSize = 12.sp) }
                }
                Button(
                    onClick = onToggleSequencerPlayback,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sequencerPlaying) LimeAccent else GraphiteSurface,
                        contentColor = if (sequencerPlaying) LimeDarkText else PureWhite
                    )
                ) { Text(if (sequencerPlaying) "PARAR" else "PLAY") }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                (0 until 8).forEach { index ->
                    TextButton(onClick = { onSelectSequencerPattern(index) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("P${index + 1}", color = if (index == preset.activeSequencerPattern) LimeAccent else SoftGray, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCopySequencerPattern, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("COPIAR PARA O PRÓXIMO PADRÃO", color = LimeAccent, fontSize = 12.sp)
                }
            }
            SettingSelect(
                label = "Faixa de pad", value = "PAD ${selectedPad + 1}",
                options = (0 until 16).map { "PAD ${it + 1}" },
                onSelect = { selectedPad = (it.substringAfter("PAD ").toIntOrNull()?.minus(1) ?: 0).coerceIn(0, 15) }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PÁGINA", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                (0 until 4).forEach { page ->
                    TextButton(onClick = { stepPage = page }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text("${page + 1}", color = if (stepPage == page) LimeAccent else SoftGray, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClearSequencerPattern, modifier = Modifier.heightIn(min = 44.dp)) { Text("LIMPAR", color = SoftGray) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (0 until 4).forEach { column ->
                            val step = stepPage * 16 + row * 4 + column
                            val velocity = pattern?.steps?.getOrNull(step)?.getOrNull(selectedPad) ?: 0
                            val active = velocity > 0
                            val isCurrent = sequencerPlaying && sequencerStep == step
                            Button(
                                onClick = { onToggleSequencerStep(step, selectedPad) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = when { isCurrent -> PureWhite; active -> LimeAccent; else -> GraphiteSurface },
                                    contentColor = when { isCurrent -> GraphiteSurface; active -> LimeDarkText; else -> PureWhite }
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("${step + 1}", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        }
                    }
                }
            }
            Text("O sequenciador percorre os 64 passos em semicolcheias e dispara as faixas habilitadas. A edição é salva no preset.", color = SoftGray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingLine(
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = SoftGray, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    enabled: Boolean,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = SoftGray, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(valueLabel, color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, enabled = enabled)
    }
}

@Composable
private fun <T> SettingSelect(
    label: String,
    value: T,
    options: List<T>,
    display: (T) -> String = { it.toString() },
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var expanded by remember(label, value) { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(enabled = enabled) { expanded = true }
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, GraphiteBorder)
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(display(value), color = if (enabled) PureWhite else SoftGray, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("⌄", color = SoftGray, fontSize = 12.sp)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(display(option), fontSize = 12.sp) },
                        onClick = { expanded = false; onSelect(option) },
                        enabled = enabled
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalRule() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(GraphiteBorder))
}
