package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.PerformanceLayerCatalog
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

private val layerNames = listOf("FADER 1 · PIANO", "FADER 2 · SYNTH", "FADER 3 · PIANO ELÉTRICO", "FADER 4 · BAIXO")

@Composable
fun FaderLayerMixerSection(
    ccNumbers: List<Int?>,
    volumes: List<Float>,
    programs: List<Int>,
    octaveShifts: List<Int>,
    learningIndex: Int?,
    onLearn: (Int) -> Unit,
    onClearMapping: (Int) -> Unit,
    onSelectProgram: (Int, Int) -> Unit,
    onSelectOctave: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteCard,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "MIXER DOS 4 FADERS",
                    color = LimeAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text("CAMADAS MIDI", color = SoftGray, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                if (learningIndex != null) "Mova o fader físico ${learningIndex + 1} no SMK-37 para vinculá-lo."
                else "Escolha o timbre e a região; use APRENDER para associar cada fader físico.",
                color = SoftGray,
                fontSize = 10.sp
            )
            layerNames.forEachIndexed { index, layerName ->
                val volume = volumes.getOrNull(index)?.coerceIn(0f, 1f) ?: 0f
                val cc = ccNumbers.getOrNull(index)
                val program = programs.getOrNull(index) ?: PerformanceLayerCatalog.defaultPrograms[index]
                val octave = octaveShifts.getOrNull(index) ?: 0
                var toneMenuExpanded by remember(index) { mutableStateOf(false) }
                var octaveMenuExpanded by remember(index) { mutableStateOf(false) }
                val toneOptions = PerformanceLayerCatalog.tonesFor(index)
                val selectedTone = toneOptions.firstOrNull { it.program == program }?.label ?: "GM $program"
                val selectedOctave = PerformanceLayerCatalog.octaveLabel(octave)

                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(androidx.compose.ui.graphics.Color(0xFF171F29), RoundedCornerShape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(layerName, color = PureWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box {
                                    TextButton(onClick = { toneMenuExpanded = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                                        Text("SOM: $selectedTone", color = LimeAccent, fontSize = 10.sp, maxLines = 1)
                                    }
                                    DropdownMenu(expanded = toneMenuExpanded, onDismissRequest = { toneMenuExpanded = false }) {
                                        toneOptions.forEach { option ->
                                            DropdownMenuItem(text = { Text(option.label, fontSize = 12.sp) }, onClick = { toneMenuExpanded = false; onSelectProgram(index, option.program) })
                                        }
                                    }
                                }
                                Box {
                                    TextButton(onClick = { octaveMenuExpanded = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
                                        Text("${selectedOctave}", color = SoftGray, fontSize = 9.sp, maxLines = 1)
                                    }
                                    DropdownMenu(expanded = octaveMenuExpanded, onDismissRequest = { octaveMenuExpanded = false }) {
                                        PerformanceLayerCatalog.octaveOptions.forEach { option ->
                                            DropdownMenuItem(text = { Text(option.label, fontSize = 12.sp) }, onClick = { octaveMenuExpanded = false; onSelectOctave(index, option.shift) })
                                        }
                                    }
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text(cc?.let { "CC $it" } ?: "SEM CC", color = SoftGray, fontSize = 9.sp)
                            TextButton(onClick = { onLearn(index) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
                                Text(if (learningIndex == index) "AGUARDANDO…" else "APRENDER", color = LimeAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                    LinearProgressIndicator(progress = volume, modifier = Modifier.fillMaxWidth().height(5.dp), color = LimeAccent, trackColor = GraphiteBorder)
                    Text("VOLUME ${(volume * 100).toInt()}%", color = SoftGray, fontSize = 9.sp)
                }
            }
        }
    }
}
