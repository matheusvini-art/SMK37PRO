package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.PadConfig
import com.smk37.companion.data.PadFxPreset
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

@Composable
fun PadEffectsSection(
    pads: List<PadConfig>,
    onChange: (Int, PadFxPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPad by rememberSaveable { mutableIntStateOf(0) }
    val currentPad = pads.firstOrNull { it.padIndex == selectedPad }
        ?: PadConfig(padIndex = selectedPad, label = "PAD \${selectedPad + 1}")
    val current = currentPad.effects
    val activeCount = listOf(
        current.delayMix > 0.001f,
        current.reverbMix > 0.001f,
        current.chorusMix > 0.001f,
        current.drive > 0.001f
    ).count { it }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("INSERT FX · DRUM PADS", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Cada pad WAV tem seu próprio delay, reverb e modulação.", color = SoftGray, fontSize = 13.sp)
                }
                Text("\${activeCount} ativos", color = LimeAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Text("SELECIONE O PAD", color = SoftGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                (0 until 16).forEach { index ->
                    FilterChip(
                        selected = selectedPad == index,
                        onClick = { selectedPad = index },
                        label = { Text("PAD \${index + 1}", maxLines = 1) }
                    )
                }
            }

            Text(
                "PAD \${selectedPad + 1} · \${currentPad.label}",
                color = PureWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onChange(selectedPad, current.copy(
                            delayMix = 0.20f, delayFeedback = 0.32f, delayTimeMs = 360,
                            reverbMix = 0.28f, reverbSize = 0.68f, reverbDamping = 0.48f,
                            chorusMix = 0.08f, chorusRate = 0.65f, drive = 0f, stereoWidth = 1.05f
                        ))
                    }
                ) { Text("AMBIENTE", color = LimeAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                TextButton(
                    modifier = Modifier.weight(1f),
                    onClick = { onChange(selectedPad, PadFxPreset()) }
                ) { Text("LIMPO", color = SoftGray, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }

            PadFxSlider("DELAY · MIX", current.delayMix, 0f..0.75f, "\${(current.delayMix * 100).toInt()}%") {
                onChange(selectedPad, current.copy(delayMix = it))
            }
            PadFxSlider("DELAY · FEEDBACK", current.delayFeedback, 0f..0.82f, "\${(current.delayFeedback * 100).toInt()}%") {
                onChange(selectedPad, current.copy(delayFeedback = it))
            }
            PadFxSlider("DELAY · TEMPO", current.delayTimeMs.toFloat(), 80f..900f, "\${current.delayTimeMs} ms") {
                onChange(selectedPad, current.copy(delayTimeMs = it.toInt()))
            }
            PadFxSlider("REVERB · MIX", current.reverbMix, 0f..0.65f, "\${(current.reverbMix * 100).toInt()}%") {
                onChange(selectedPad, current.copy(reverbMix = it))
            }
            PadFxSlider("REVERB · TAMANHO", current.reverbSize, 0f..1f, "\${(current.reverbSize * 100).toInt()}%") {
                onChange(selectedPad, current.copy(reverbSize = it))
            }
            PadFxSlider("REVERB · DAMPING", current.reverbDamping, 0f..1f, "\${(current.reverbDamping * 100).toInt()}%") {
                onChange(selectedPad, current.copy(reverbDamping = it))
            }
            PadFxSlider("CHORUS · MIX", current.chorusMix, 0f..0.5f, "\${(current.chorusMix * 100).toInt()}%") {
                onChange(selectedPad, current.copy(chorusMix = it))
            }
            PadFxSlider("CHORUS · VELOCIDADE", current.chorusRate, 0.10f..2.5f, String.format(java.util.Locale.US, "%.2f Hz", current.chorusRate)) {
                onChange(selectedPad, current.copy(chorusRate = it))
            }
            PadFxSlider("DRIVE", current.drive, 0f..0.75f, "\${(current.drive * 100).toInt()}%") {
                onChange(selectedPad, current.copy(drive = it))
            }
            Text(
                "O insert é processado no barramento exclusivo deste pad. Alterar o FX do teclado ou de outro pad não altera estes parâmetros. Os inserts atuam sobre samples WAV; kits que usam apenas o banco GM do SoundFont continuam no caminho GM.",
                color = SoftGray,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun PadFxSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = SoftGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(valueLabel, color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}
