package com.smk37.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.unit.dp
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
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
    var selectedProcessorGroup by rememberSaveable { mutableStateOf("Todos") }
    Column(
        modifier = modifier.fillMaxWidth()
            .background(GraphiteCard, RoundedCornerShape(20.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ESTÚDIO DE EFEITOS", style = MaterialTheme.typography.titleSmall, color = PureWhite)
            Text("6 MÓDULOS", style = MaterialTheme.typography.labelSmall, color = LimeAccent, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
        Text("CENAS DE REFERÊNCIA", color = SoftGray, style = MaterialTheme.typography.labelMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "clean" to "Limpo", "studio" to "Studio", "hall" to "Hall",
                "worship" to "Gospel", "worship_wide" to "Ambiência ampla", "estacoes_live" to "Palco amplo",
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

        Text("PROCESSADORES", color = SoftGray, style = MaterialTheme.typography.labelMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todos", "Espaço", "Movimento", "Dinâmica", "Equalização").forEach { group ->
                FilterChip(
                    selected = selectedProcessorGroup == group,
                    onClick = { selectedProcessorGroup = group },
                    label = { Text(group, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LimeAccent,
                        selectedLabelColor = androidx.compose.ui.graphics.Color.Black
                    )
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val groupWidth = if (maxWidth < 720.dp) maxWidth else (maxWidth - 10.dp) / 2
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
        if (selectedProcessorGroup == "Todos" || selectedProcessorGroup == "Espaço") {
        FxGroup("01  DELAY", "Eco estéreo ping-pong", modifier = Modifier.width(groupWidth)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FxSlider("Mix", "${(delayMix * 100).roundToInt()}%", delayMix, 0f..0.75f, onDelayChange, Modifier.fillMaxWidth(), defaultValue = 0.28f)
                FxSlider("Retorno", "${(delayFeedback * 100).roundToInt()}%", delayFeedback, 0f..0.82f, onDelayFeedbackChange, Modifier.fillMaxWidth(), defaultValue = 0.25f)
            }
            FxSlider("Tempo do Delay", "$delayTimeMs ms", delayTimeMs.toFloat(), 80f..900f,
                { onDelayTimeChange(it.roundToInt()) }, Modifier.fillMaxWidth(), defaultValue = 360f)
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

        }
        if (selectedProcessorGroup == "Todos" || selectedProcessorGroup == "Espaço") {
        FxGroup("02  REVERB", "Tamanho e brilho do ambiente", modifier = Modifier.width(groupWidth)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FxSlider("Mix", "${(reverbMix * 100).roundToInt()}%", reverbMix, 0f..0.65f, onReverbChange, Modifier.fillMaxWidth(), defaultValue = 0.22f)
                FxSlider("Tamanho", "${(reverbSize * 100).roundToInt()}%", reverbSize, 0f..1f, onReverbSizeChange, Modifier.fillMaxWidth(), defaultValue = 0.6f)
            }
            FxSlider("Amortecimento", "${(reverbDamping * 100).roundToInt()}%", reverbDamping, 0f..1f,
                onReverbDampingChange, Modifier.fillMaxWidth(), defaultValue = 0.45f)
        }

        }
        if (selectedProcessorGroup == "Todos" || selectedProcessorGroup == "Movimento") {
        FxGroup("03  CHORUS", "Largura e movimento estéreo", modifier = Modifier.width(groupWidth)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FxSlider("Mix", "${(chorusMix * 100).roundToInt()}%", chorusMix, 0f..0.5f, onChorusChange, Modifier.fillMaxWidth(), defaultValue = 0.12f)
                FxSlider("Velocidade", "${"%.2f".format(chorusRate)} Hz", chorusRate, 0.1f..2.5f, onChorusRateChange, Modifier.fillMaxWidth(), defaultValue = 0.6f)
            }
        }

        }
        if (selectedProcessorGroup == "Todos" || selectedProcessorGroup == "Dinâmica") {
        FxGroup("04  DRIVE", "Saturação harmônica para dar presença", modifier = Modifier.width(groupWidth)) {
            FxSlider("Drive", "${(drive * 100).roundToInt()}%", drive, 0f..0.75f,
                onDriveChange, Modifier.fillMaxWidth(), defaultValue = 0f)
        }

        }
        if (selectedProcessorGroup == "Todos" || selectedProcessorGroup == "Espaço") {
        FxGroup("05  LARGURA ESTÉREO", "Controle da abertura sem deslocar o centro", modifier = Modifier.width(groupWidth)) {
            FxSlider("Largura", "${(stereoWidth * 100).roundToInt()}%", stereoWidth, 0.65f..1.35f,
                onStereoWidthChange, Modifier.fillMaxWidth(), defaultValue = 1f)
        }

        }
        if (selectedProcessorGroup == "Todos" || selectedProcessorGroup == "Equalização") {
        FxGroup("06  EQUALIZAÇÃO MASTER", "Ajuste tonal global com ganho limitado a ±9 dB", modifier = Modifier.width(groupWidth)) {
            FxSlider("Graves", "${if (eqLowDb > 0) "+" else ""}${"%.1f".format(eqLowDb)} dB", eqLowDb, -9f..9f, onEqLowChange, Modifier.fillMaxWidth(), defaultValue = 0f)
            FxSlider("Médios", "${if (eqMidDb > 0) "+" else ""}${"%.1f".format(eqMidDb)} dB", eqMidDb, -9f..9f, onEqMidChange, Modifier.fillMaxWidth(), defaultValue = 0f)
            FxSlider("Agudos", "${if (eqHighDb > 0) "+" else ""}${"%.1f".format(eqHighDb)} dB", eqHighDb, -9f..9f, onEqHighChange, Modifier.fillMaxWidth(), defaultValue = 0f)
        }
        }
            }
        }
        Text("FX em tempo real • também incluídos na gravação digital.", color = SoftGray, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun FxGroup(title: String, subtitle: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth()
            .background(GraphiteSurface, RoundedCornerShape(14.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
    modifier: Modifier = Modifier,
    defaultValue: Float = range.start
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).pointerInput(defaultValue) {
                detectTapGestures(onDoubleTap = { onChange(defaultValue.coerceIn(range.start, range.endInclusive)) })
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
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
