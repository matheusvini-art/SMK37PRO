package com.smk37.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.smk37.companion.midi.RgbLightingMode
import com.smk37.companion.midi.RgbEffectGroup
import com.smk37.companion.ui.theme.DeepBlack
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

private val SWATCH_COLORS = listOf(
    Color(0xFFB7EF00),
    Color(0xFF00E5FF),
    Color(0xFFFF3D71),
    Color(0xFFFFB800),
    Color(0xFF9D4EDD),
    Color(0xFF00F59B),
    Color(0xFFFF6B35),
    Color(0xFFFFFFFF)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RgbControlScreen(
    uiState: MainUiState,
    onSelectMode: (RgbLightingMode) -> Unit,
    onBpmChange: (Int) -> Unit,
    onSelectPadColor: (Int, Color) -> Unit,
    onApplyColorToAll: (Color) -> Unit,
    onPushRgbNow: () -> Unit,
    onStartupSoundEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = uiState.activePreset
    var selectedPadIndex by remember { mutableIntStateOf(0) }
    val currentPad = preset.pads.firstOrNull { it.padIndex == selectedPadIndex } ?: preset.pads.first()
    val currentPadColor = Color(currentPad.colorHex)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteCard, RoundedCornerShape(12.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RGB · PAD HARDWARE",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Button(
                        onClick = onPushRgbNow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LimeAccent,
                            contentColor = LimeDarkText
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enviar MIDI", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Text(
                    text = "58 ANIMAÇÕES FÍSICAS · ESCOLHA UM EFEITO",
                    style = MaterialTheme.typography.labelMedium,
                    color = LimeAccent
                )
                RgbEffectGroup.entries.forEach { group ->
                    val groupModes = RgbLightingMode.entries.filter { it.group == group && it.isAnimated }
                    if (groupModes.isNotEmpty()) {
                        Text(group.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = SoftGray)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            groupModes.forEach { mode ->
                                FilterChip(
                                    selected = preset.rgbMode == mode,
                                    onClick = { onSelectMode(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = LimeAccent,
                                        selectedLabelColor = LimeDarkText
                                    )
                                )
                            }
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RgbLightingMode.entries.filter { it.group == null }.forEach { mode ->
                        FilterChip(
                            selected = preset.rgbMode == mode,
                            onClick = { onSelectMode(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LimeAccent,
                                selectedLabelColor = LimeDarkText
                            )
                        )
                    }
                }

                Column {
                    Text(
                        text = "BPM (Pulso / Sincronia): ${preset.bpm} BPM",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftGray
                    )
                    Slider(
                        value = preset.bpm.toFloat(),
                        onValueChange = { onBpmChange(it.toInt()) },
                        valueRange = 40f..240f,
                        colors = SliderDefaults.colors(
                            thumbColor = LimeAccent,
                            activeTrackColor = LimeAccent
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Som ao abrir o aplicativo", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                        Text("Melodia de boas-vindas estendida", color = SoftGray, style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(
                        checked = uiState.startupSoundEnabled,
                        onCheckedChange = onStartupSoundEnabledChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = LimeDarkText, checkedTrackColor = LimeAccent)
                    )
                }

                Text(
                    text = "49 efeitos para os 16 pads. A nova categoria Apagões envia RGB zero nos três canais para apagar o LED por completo e restaura a cor original em seguida. Os envios são espaçados para respeitar a comunicação USB do SMK-37 Pro v15; efeitos com vários pads mudando ao mesmo tempo podem ser mais lentos. Compatibilidade experimental: outros firmwares ainda precisam de validação.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftGray
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteCard, RoundedCornerShape(12.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "COR POR PAD (SELECIONE UM PAD)",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )

                for (row in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0 until 8) {
                            val idx = row * 8 + col
                            val pad = preset.pads.firstOrNull { it.padIndex == idx }
                            val c = Color(pad?.colorHex ?: 0xFFB7EF00)
                            val isSelected = selectedPadIndex == idx

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .background(c.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) PureWhite else c,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedPadIndex = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Paleta para PAD ${selectedPadIndex + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftGray
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SWATCH_COLORS.forEach { swatch ->
                        val isCurrent = currentPadColor.value == swatch.value
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (isCurrent) 3.dp else 1.dp,
                                    color = if (isCurrent) PureWhite else DeepBlack,
                                    shape = CircleShape
                                )
                                .clickable { onSelectPadColor(selectedPadIndex, swatch) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { onApplyColorToAll(currentPadColor) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Aplicar cor do PAD ${selectedPadIndex + 1} em todos os 16 pads", color = LimeAccent)
                }
            }
        }
    }
}
