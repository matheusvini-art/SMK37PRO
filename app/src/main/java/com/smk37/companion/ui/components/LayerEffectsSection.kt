package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.LayerFxPreset
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray
import java.util.Locale

private val layerFxLabels = listOf(
    "PIANO", "SYNTH", "E.PIANO", "BAIXO",
    "CORDAS", "CORAL", "ÓRGÃO", "ATMOS."
)

private enum class LayerFxGroup(val label: String) {
    DELAY("Delay"),
    SPACE("Ambiência"),
    MOTION("Modulação"),
    TONE("Timbre")
}

@Composable
fun LayerEffectsSection(
    effects: List<LayerFxPreset>,
    onChange: (Int, LayerFxPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedLayer by rememberSaveable { mutableIntStateOf(0) }
    var selectedGroupName by rememberSaveable { mutableStateOf(LayerFxGroup.DELAY.name) }
    val selectedGroup = LayerFxGroup.values().firstOrNull { it.name == selectedGroupName }
        ?: LayerFxGroup.DELAY
    val current = effects.getOrNull(selectedLayer) ?: LayerFxPreset()
    val enabledFxCount = listOf(
        current.delayMix > 0.001f,
        current.reverbMix > 0.001f,
        current.chorusMix > 0.001f,
        current.drive > 0.001f,
        current.eqLowDb != 0f || current.eqMidDb != 0f || current.eqHighDb != 0f
    ).count { it }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = GraphiteCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        "INSERT FX",
                        color = LimeAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        "Efeitos exclusivos da camada selecionada.",
                        color = SoftGray,
                        fontSize = 13.sp
                    )
                }
                Surface(
                    color = GraphiteSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GraphiteBorder)
                ) {
                    Text(
                        "$enabledFxCount grupos ativos",
                        color = LimeAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "INSTRUMENTO",
                    color = SoftGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    layerFxLabels.forEachIndexed { layer, label ->
                        val active = selectedLayer == layer
                        Surface(
                            onClick = { selectedLayer = layer },
                            color = if (active) LimeAccent.copy(alpha = 0.16f) else GraphiteSurface,
                            contentColor = if (active) LimeAccent else PureWhite,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) LimeAccent else GraphiteBorder)
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                                color = if (active) LimeDarkText else PureWhite,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    "CAMADA ${selectedLayer + 1} · ${layerFxLabels[selectedLayer]}",
                    color = LimeAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "CATEGORIA DE EFEITOS",
                    color = SoftGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LayerFxGroup.values().forEach { group ->
                        FilterChip(
                            selected = selectedGroup == group,
                            onClick = { selectedGroupName = group.name },
                            label = { Text(group.label, maxLines = 1) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onChange(
                            selectedLayer,
                            LayerFxPreset(
                                delayMix = 0.22f,
                                delayFeedback = 0.36f,
                                delayTimeMs = 420,
                                reverbMix = 0.28f,
                                reverbSize = 0.72f,
                                reverbDamping = 0.48f,
                                chorusMix = 0.10f,
                                chorusRate = 0.65f,
                                drive = 0.08f,
                                stereoWidth = 1.08f
                            )
                        )
                    }
                ) { Text("WORSHIP", color = LimeAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                TextButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onChange(
                            selectedLayer,
                            LayerFxPreset(
                                delayMix = 0.34f,
                                delayFeedback = 0.48f,
                                delayTimeMs = 540,
                                reverbMix = 0.42f,
                                reverbSize = 0.90f,
                                reverbDamping = 0.55f,
                                chorusMix = 0.20f,
                                chorusRate = 0.45f,
                                stereoWidth = 1.18f
                            )
                        )
                    }
                ) { Text("AMBIENTE", color = LimeAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                TextButton(
                    modifier = Modifier.weight(1f),
                    onClick = { onChange(selectedLayer, LayerFxPreset()) }
                ) { Text("LIMPO", color = SoftGray, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }

            when (selectedGroup) {
                LayerFxGroup.DELAY -> {
                    FxSlider("MIX", current.delayMix, 0f..0.75f, "${(current.delayMix * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(delayMix = it))
                    }
                    FxSlider("FEEDBACK", current.delayFeedback, 0f..0.82f, "${(current.delayFeedback * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(delayFeedback = it))
                    }
                    FxSlider("TEMPO", current.delayTimeMs.toFloat(), 80f..900f, "${current.delayTimeMs} ms") {
                        onChange(selectedLayer, current.copy(delayTimeMs = it.toInt()))
                    }
                }
                LayerFxGroup.SPACE -> {
                    FxSlider("REVERB · MIX", current.reverbMix, 0f..0.65f, "${(current.reverbMix * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(reverbMix = it))
                    }
                    FxSlider("TAMANHO", current.reverbSize, 0f..1f, "${(current.reverbSize * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(reverbSize = it))
                    }
                    FxSlider("DAMPING", current.reverbDamping, 0f..1f, "${(current.reverbDamping * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(reverbDamping = it))
                    }
                }
                LayerFxGroup.MOTION -> {
                    FxSlider("CHORUS · MIX", current.chorusMix, 0f..0.5f, "${(current.chorusMix * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(chorusMix = it))
                    }
                    FxSlider(
                        "CHORUS · RATE",
                        current.chorusRate,
                        0.10f..2.50f,
                        String.format(Locale.US, "%.2f Hz", current.chorusRate)
                    ) {
                        onChange(selectedLayer, current.copy(chorusRate = it))
                    }
                    FxSlider("STEREO WIDTH", current.stereoWidth, 0.65f..1.35f, "${(current.stereoWidth * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(stereoWidth = it))
                    }
                }
                LayerFxGroup.TONE -> {
                    FxSlider("DRIVE", current.drive, 0f..0.75f, "${(current.drive * 100).toInt()}%") {
                        onChange(selectedLayer, current.copy(drive = it))
                    }
                    FxSlider("EQ · GRAVES", current.eqLowDb, -9f..9f, String.format(Locale.US, "%+.1f dB", current.eqLowDb)) {
                        onChange(selectedLayer, current.copy(eqLowDb = it))
                    }
                    FxSlider("EQ · MÉDIOS", current.eqMidDb, -9f..9f, String.format(Locale.US, "%+.1f dB", current.eqMidDb)) {
                        onChange(selectedLayer, current.copy(eqMidDb = it))
                    }
                    FxSlider("EQ · AGUDOS", current.eqHighDb, -9f..9f, String.format(Locale.US, "%+.1f dB", current.eqHighDb)) {
                        onChange(selectedLayer, current.copy(eqHighDb = it))
                    }
                }
            }
        }
    }
}

@Composable
private fun FxSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = SoftGray,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(valueText, color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
