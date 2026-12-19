package com.smk37.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectsSection(
    delayMix: Float,
    delayFeedback: Float,
    delayTimeMs: Int,
    bpm: Int,
    delaySyncEnabled: Boolean,
    delayDivision: String,
    eqLowDb: Float,
    eqMidDb: Float,
    eqHighDb: Float,
    reverbMix: Float,
    reverbSize: Float,
    reverbDamping: Float,
    chorusMix: Float,
    chorusRate: Float,
    drive: Float,
    stereoWidth: Float,
    sceneId: String,
    onDelayChange: (Float) -> Unit,
    onDelayFeedbackChange: (Float) -> Unit,
    onDelayTimeChange: (Int) -> Unit,
    onDelaySyncChange: (Boolean) -> Unit,
    onDelayDivisionChange: (String) -> Unit,
    onEqLowChange: (Float) -> Unit,
    onEqMidChange: (Float) -> Unit,
    onEqHighChange: (Float) -> Unit,
    onReverbChange: (Float) -> Unit,
    onReverbSizeChange: (Float) -> Unit,
    onReverbDampingChange: (Float) -> Unit,
    onChorusChange: (Float) -> Unit,
    onChorusRateChange: (Float) -> Unit,
    onDriveChange: (Float) -> Unit,
    onStereoWidthChange: (Float) -> Unit,
    onApplyScene: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .background(GraphiteCard, RoundedCornerShape(14.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("FX STUDIO", style = MaterialTheme.typography.titleSmall, color = PureWhite)
            Text("6 PROCESSADORES", style = MaterialTheme.typography.labelSmall, color = LimeAccent)
        }
        Text("Cenas rápidas", color = SoftGray, style = MaterialTheme.typography.labelSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(
                "clean" to "Limpo", "studio" to "Studio", "hall" to "Hall",
                "worship" to "Gospel", "worship_wide" to "Worship Wide", "estacoes_live" to "Estações Live",
                "sertanejo" to "Sertanejo", "urban" to "Urban",
                "rock_drive" to "Rock Drive", "funk_punch" to "Funk Punch",
                "vintage" to "Vintage", "ambient" to "Ambient"
            ).forEach { (id, label) ->
                FilterChip(
                    selected = sceneId == id,
                    onClick = { onApplyScene(id) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LimeAccent,
                        selectedLabelColor = androidx.compose.ui.graphics.Color.Black
                    )
                )
            }
        }

        FxGroup("01  DELAY", "Eco estéreo ping-pong") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FxSlider("Mix", "${(delayMix * 100).roundToInt()}%", delayMix, 0f..0.75f, onDelayChange, Modifier.fillMaxWidth())
                FxSlider("Feedback", "${(delayFeedback * 100).roundToInt()}%", delayFeedback, 0f..0.82f, onDelayFeedbackChange, Modifier.fillMaxWidth())
            }
            FxSlider("Tempo / Time", "$delayTimeMs ms", delayTimeMs.toFloat(), 80f..900f,
                { onDelayTimeChange(it.roundToInt()) }, Modifier.fillMaxWidth())
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("SINCRONIZAR AO BPM", color = PureWhite, style = MaterialTheme.typography.labelSmall)
                    Text("${bpm.coerceIn(40, 240)} BPM · acompanha o tempo da música", color = SoftGray, style = MaterialTheme.typography.labelSmall)
                }
                Switch(checked = delaySyncEnabled, onCheckedChange = onDelaySyncChange)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("1/4", "1/8", "1/8D", "1/4D", "1/16").forEach { division ->
                    FilterChip(
                        selected = delayDivision == division,
                        onClick = { onDelayDivisionChange(division) },
                        enabled = delaySyncEnabled,
                        label = { Text(division, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        FxGroup("02  REVERB", "Tamanho e brilho do ambiente") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FxSlider("Mix", "${(reverbMix * 100).roundToInt()}%", reverbMix, 0f..0.65f, onReverbChange, Modifier.fillMaxWidth())
                FxSlider("Size", "${(reverbSize * 100).roundToInt()}%", reverbSize, 0f..1f, onReverbSizeChange, Modifier.fillMaxWidth())
            }
            FxSlider("Damping / Dark", "${(reverbDamping * 100).roundToInt()}%", reverbDamping, 0f..1f,
                onReverbDampingChange, Modifier.fillMaxWidth())
        }

        FxGroup("03  CHORUS", "Largura e movimento estéreo") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FxSlider("Mix", "${(chorusMix * 100).roundToInt()}%", chorusMix, 0f..0.5f, onChorusChange, Modifier.fillMaxWidth())
                FxSlider("Rate", "${"%.2f".format(chorusRate)} Hz", chorusRate, 0.1f..2.5f, onChorusRateChange, Modifier.fillMaxWidth())
            }
        }

        FxGroup("04  DRIVE", "Saturação harmônica para dar presença") {
            FxSlider("Drive", "${(drive * 100).roundToInt()}%", drive, 0f..0.75f,
                onDriveChange, Modifier.fillMaxWidth())
        }

        FxGroup("05  STEREO WIDTH", "Controle da abertura sem deslocar o centro") {
            FxSlider("Width", "${(stereoWidth * 100).roundToInt()}%", stereoWidth, 0.65f..1.35f,
                onStereoWidthChange, Modifier.fillMaxWidth())
        }

        FxGroup("06  MASTER EQ", "Ajuste tonal global com ganho limitado a ±9 dB") {
            FxSlider("Graves", "${if (eqLowDb > 0) "+" else ""}${"%.1f".format(eqLowDb)} dB", eqLowDb, -9f..9f, onEqLowChange, Modifier.fillMaxWidth())
            FxSlider("Médios", "${if (eqMidDb > 0) "+" else ""}${"%.1f".format(eqMidDb)} dB", eqMidDb, -9f..9f, onEqMidChange, Modifier.fillMaxWidth())
            FxSlider("Agudos", "${if (eqHighDb > 0) "+" else ""}${"%.1f".format(eqHighDb)} dB", eqHighDb, -9f..9f, onEqHighChange, Modifier.fillMaxWidth())
        }
        Text("FX em tempo real • também incluídos na gravação digital.", color = SoftGray, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun FxGroup(title: String, subtitle: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(androidx.compose.ui.graphics.Color(0xFF171A20), RoundedCornerShape(10.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(title, color = LimeAccent, style = MaterialTheme.typography.labelMedium)
        Text(subtitle, color = SoftGray, style = MaterialTheme.typography.labelSmall)
        content()
    }
}

@Composable
private fun FxSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = SoftGray, style = MaterialTheme.typography.labelSmall)
            Text(valueLabel, color = LimeAccent, style = MaterialTheme.typography.labelSmall)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = LimeAccent, activeTrackColor = LimeAccent)
        )
    }
}
