package com.smk37.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

private data class GlobalKnobInfo(val name: String, val function: String)

private val globalKnobs = listOf(
    GlobalKnobInfo("K1", "Volume geral"),
    GlobalKnobInfo("K2", "Reverb master"),
    GlobalKnobInfo("K3", "Ambiência ON / OFF"),
    GlobalKnobInfo("K4", "Delay master"),
    GlobalKnobInfo("K5", "Volume · Piano acústico"),
    GlobalKnobInfo("K6", "Volume · Synth / Pad"),
    GlobalKnobInfo("K7", "Volume · Piano elétrico"),
    GlobalKnobInfo("K8", "Volume · Baixo")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalKnobControlSection(
    midiBindings: List<String?>,
    masterVolume: Float,
    reverbMix: Float,
    delayMix: Float,
    faderVolumes: List<Float>,
    ambienceEnabled: Boolean,
    lastMidiInputMessage: String,
    learningIndex: Int?,
    onLearn: (Int) -> Unit,
    onClear: (Int) -> Unit,
    onAmbienceChange: (Boolean) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("KNOBS DE CONTROLE GLOBAL", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("K1–K8", color = SoftGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                if (learningIndex != null) "Mova somente o knob K${learningIndex + 1} no SMK-37 para vinculá-lo."
                else "APRENDER reconhece CC, Aftertouch, Pitch Bend e eventos de nota. Configure um CC diferente para cada knob no MIDI Suite quando possível.",
                color = SoftGray,
                fontSize = 12.sp
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val itemWidth = if (maxWidth < 700.dp) maxWidth else (maxWidth - 10.dp) / 2
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
            globalKnobs.forEachIndexed { index, knob ->
                val binding = midiBindings.getOrNull(index)
                val bindingLabel = binding?.let {
                    when {
                        it.startsWith("CC:") -> {
                            val parts = it.split(':')
                            when (parts.size) {
                                3 -> "CC ${parts[2]} · CH ${(parts[1].toIntOrNull() ?: -1) + 1}"
                                4 -> "CC ${parts[3]} · CH ${(parts[2].toIntOrNull() ?: -1) + 1} · P${(parts[1].toIntOrNull() ?: -1) + 1}"
                                else -> "CC ${parts.getOrNull(1) ?: "?"}"
                            }
                        }
                        it.startsWith("AT:") -> "AFTERTOUCH CH ${it.substringAfter(':').toIntOrNull()?.plus(1) ?: "?"}"
                        it.startsWith("PAT:") -> "POLY AT CH ${it.substringAfter(':').toIntOrNull()?.plus(1) ?: "?"}"
                        it.startsWith("PB:") -> "PITCH BEND CH ${it.substringAfter(':').toIntOrNull()?.plus(1) ?: "?"}"
                        it.startsWith("NOTE:") -> {
                            val parts = it.split(':')
                            "NOTA ${parts.getOrNull(2) ?: "?"} · CH ${(parts.getOrNull(1)?.toIntOrNull()?.plus(1)) ?: "?"}"
                        }
                        else -> "SINAL NÃO RECONHECIDO"
                    }
                } ?: "SEM SINAL"
                Column(
                    modifier = Modifier.width(itemWidth)
                        .background(GraphiteSurface, RoundedCornerShape(14.dp))
                        .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = LimeAccent.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, LimeAccent.copy(alpha = 0.38f))
                        ) {
                            Text(knob.name, color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(knob.function, color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(bindingLabel, color = if (binding == null) SoftGray else LimeAccent, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { onLearn(index) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            color = if (learningIndex == index) LimeAccent else LimeAccent.copy(alpha = 0.14f),
                            contentColor = if (learningIndex == index) GraphiteCard else LimeAccent,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, LimeAccent.copy(alpha = 0.55f))
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Text(
                                    if (learningIndex == index) "MOVA O K${index + 1} AGORA" else "APRENDER K${index + 1}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }
                        }
                        if (binding != null) {
                            TextButton(
                                onClick = { onClear(index) },
                                modifier = Modifier.heightIn(min = 40.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("LIMPAR", color = SoftGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    when (index) {
                        0 -> {
                            val level = (masterVolume / 1.5f).coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = level, modifier = Modifier.fillMaxWidth().height(5.dp), color = LimeAccent, trackColor = GraphiteBorder)
                            Text("${(level * 100).toInt()}%", color = SoftGray, fontSize = 12.sp)
                        }
                        1 -> {
                            val level = (reverbMix / 0.65f).coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = level, modifier = Modifier.fillMaxWidth().height(5.dp), color = LimeAccent, trackColor = GraphiteBorder)
                            Text("${(level * 100).toInt()}%", color = SoftGray, fontSize = 12.sp)
                        }
                        2 -> Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(if (ambienceEnabled) "AMBIÊNCIA LIGADA" else "AMBIÊNCIA DESLIGADA", color = if (ambienceEnabled) LimeAccent else SoftGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("Abaixo de 64 = OFF · 64 ou mais = ON", color = SoftGray, fontSize = 12.sp)
                            }
                            Switch(checked = ambienceEnabled, onCheckedChange = onAmbienceChange)
                        }
                        3 -> {
                            val level = (delayMix / 0.75f).coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = level, modifier = Modifier.fillMaxWidth().height(5.dp), color = LimeAccent, trackColor = GraphiteBorder)
                            Text("${(level * 100).toInt()}%", color = SoftGray, fontSize = 12.sp)
                        }
                        else -> {
                            val layerIndex = index - 4
                            val level = faderVolumes.getOrNull(layerIndex)?.coerceIn(0f, 1f) ?: 0f
                            LinearProgressIndicator(progress = level, modifier = Modifier.fillMaxWidth().height(5.dp), color = LimeAccent, trackColor = GraphiteBorder)
                            Text("${(level * 100).toInt()}%", color = SoftGray, fontSize = 12.sp)
                        }
                    }
                }
            }
                }
            }
            Text(lastMidiInputMessage, color = LimeAccent, style = MaterialTheme.typography.labelSmall)
            Text("COMO VINCULAR: toque em APRENDER no K desejado e, em seguida, gire somente esse knob físico. A entrada detectada fica salva para o próximo uso.", color = SoftGray, style = MaterialTheme.typography.labelSmall)
            Text("K1–K8 controlam parâmetros independentes. Para separar os knobs, configure CCs diferentes no MIDI Suite; Aftertouch e Pitch Bend também são reconhecidos.", color = SoftGray, style = MaterialTheme.typography.labelSmall)
        }
    }
}
