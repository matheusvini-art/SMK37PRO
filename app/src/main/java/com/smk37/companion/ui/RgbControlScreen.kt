package com.smk37.companion.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import com.smk37.companion.midi.RgbLightingMode
import com.smk37.companion.midi.RgbEffectGroup
import com.smk37.companion.ui.theme.DeepBlack
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

private val SWATCH_COLORS = listOf(
    Color(0xFFF2B968),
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
    favoriteModeIds: Set<String>,
    onToggleFavorite: (RgbLightingMode) -> Unit,
    onBpmChange: (Int) -> Unit,
    onSelectPadColor: (Int, Color) -> Unit,
    onApplyColorToAll: (Color) -> Unit,
    onPushRgbNow: () -> Unit,
    onStartupSoundEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = uiState.activePreset
    var rgbWorkspaceTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedEffectGroupName by rememberSaveable { mutableStateOf("Todos") }
    var selectedPadIndex by rememberSaveable { mutableIntStateOf(0) }
    var effectSearch by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val currentPad = preset.pads.firstOrNull { it.padIndex == selectedPadIndex } ?: preset.pads.first()
    val currentPadColor = Color(currentPad.colorHex)
    var customRed by remember(currentPadColor) { mutableFloatStateOf(currentPadColor.red * 255f) }
    var customGreen by remember(currentPadColor) { mutableFloatStateOf(currentPadColor.green * 255f) }
    var customBlue by remember(currentPadColor) { mutableFloatStateOf(currentPadColor.blue * 255f) }
    val customColor = Color(
        (customRed / 255f).coerceIn(0f, 1f),
        (customGreen / 255f).coerceIn(0f, 1f),
        (customBlue / 255f).coerceIn(0f, 1f)
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        val horizontalInset = when {
            compact -> 12.dp
            maxWidth < 900.dp -> 20.dp
            else -> 32.dp
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 1320.dp)
                .wrapContentWidth(Alignment.CenterHorizontally)
                .padding(horizontal = horizontalInset),
            contentPadding = PaddingValues(top = if (compact) 10.dp else 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp)
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("EFEITOS E ANIMAÇÕES", "CORES DOS PADS").forEachIndexed { index, label ->
                    val active = rgbWorkspaceTab == index
                    androidx.compose.material3.Surface(
                        onClick = { rgbWorkspaceTab = index },
                        color = if (active) LimeAccent.copy(alpha = 0.14f) else GraphiteSurface,
                        contentColor = if (active) LimeAccent else SoftGray,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (active) LimeAccent else GraphiteBorder)
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (rgbWorkspaceTab == 0) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteCard, RoundedCornerShape(20.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp),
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
                    text = "60 MODOS · 58 ANIMAÇÕES + 2 MODOS BÁSICOS",
                    style = MaterialTheme.typography.labelMedium,
                    color = LimeAccent
                )
                OutlinedTextField(
                    value = effectSearch,
                    onValueChange = { effectSearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Buscar efeito RGB") },
                    placeholder = { Text("Ex.: arco-íris, órbita, coração…") }
                )
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Somente favoritos (${favoriteModeIds.size})") })
                RgbHardwarePreview(mode = preset.rgbMode, bpm = preset.bpm, padColors = preset.pads.sortedBy { it.padIndex }.map { Color(it.colorHex) }, frames = uiState.rgbPreviewFrames, colorFrames = uiState.rgbPreviewColorFrames)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedEffectGroupName == "Todos",
                        onClick = { selectedEffectGroupName = "Todos" },
                        label = { Text("Todos") }
                    )
                    RgbEffectGroup.entries.forEach { group ->
                        FilterChip(
                            selected = selectedEffectGroupName == group.name,
                            onClick = { selectedEffectGroupName = group.name },
                            label = { Text(group.label) }
                        )
                    }
                    FilterChip(
                        selected = selectedEffectGroupName == "Básicos",
                        onClick = { selectedEffectGroupName = "Básicos" },
                        label = { Text("Básicos") }
                    )
                }
                RgbEffectGroup.entries.filter { selectedEffectGroupName == "Todos" || selectedEffectGroupName == it.name }.forEach { group ->
                    val groupModes = RgbLightingMode.entries.filter {
                        it.group == group && it.isAnimated && it.label.contains(effectSearch, ignoreCase = true) && (!favoritesOnly || it.name in favoriteModeIds)
                    }
                    if (groupModes.isNotEmpty()) {
                        Text(group.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = SoftGray)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            groupModes.forEach { mode ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilterChip(
                                        selected = preset.rgbMode == mode,
                                        onClick = { onSelectMode(mode) },
                                        label = { Text(mode.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = LimeAccent,
                                            selectedLabelColor = LimeDarkText
                                        )
                                    )
                                    IconButton(onClick = { onToggleFavorite(mode) }, modifier = Modifier.size(40.dp)) {
                                        Icon(if (mode.name in favoriteModeIds) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = if (mode.name in favoriteModeIds) "Remover ${mode.label} dos favoritos" else "Adicionar ${mode.label} aos favoritos", tint = if (mode.name in favoriteModeIds) LimeAccent else SoftGray)
                                    }
                                }
                            }
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedEffectGroupName == "Todos" || selectedEffectGroupName == "Básicos") {
                    RgbLightingMode.entries.filter {
                        it.group == null && it.label.contains(effectSearch, ignoreCase = true) && (!favoritesOnly || it.name in favoriteModeIds)
                    }.forEach { mode ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = preset.rgbMode == mode,
                                onClick = { onSelectMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LimeAccent,
                                    selectedLabelColor = LimeDarkText
                                )
                            )
                            IconButton(onClick = { onToggleFavorite(mode) }, modifier = Modifier.size(40.dp)) {
                                Icon(if (mode.name in favoriteModeIds) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = if (mode.name in favoriteModeIds) "Remover ${mode.label} dos favoritos" else "Adicionar ${mode.label} aos favoritos", tint = if (mode.name in favoriteModeIds) LimeAccent else SoftGray)
                            }
                        }
                    }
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
                    text = "O catálogo reúne 60 modos: 58 animações, Estático e Reativo ao Toque. Os efeitos de apagão desligam os LEDs e restauram as cores ao sair do quadro escuro. O envio é espaçado para respeitar a comunicação USB do SMK-37 Pro v15. Outros firmwares ainda precisam de validação.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftGray
                )
            }
        }
        }

        if (rgbWorkspaceTab == 1) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteCard, RoundedCornerShape(20.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "COR POR PAD (SELECIONE UM PAD)",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )

                for (row in 0 until 4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0 until 4) {
                            val idx = row * 4 + col
                            val pad = preset.pads.firstOrNull { it.padIndex == idx }
                            val c = Color(pad?.colorHex ?: 0xFFF2B968)
                            val isSelected = selectedPadIndex == idx

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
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

                Text("EDITOR DE COR PERSONALIZADA", color = LimeAccent, style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(customColor).border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp)))
                    Text(
                        text = "#%02X%02X%02X".format(customRed.roundToInt(), customGreen.roundToInt(), customBlue.roundToInt()),
                        color = PureWhite,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.weight(1f))
                    Text("PAD ${selectedPadIndex + 1}", color = SoftGray, style = MaterialTheme.typography.labelSmall)
                }
                listOf(
                    Triple("R", customRed, { value: Float -> customRed = value }),
                    Triple("G", customGreen, { value: Float -> customGreen = value }),
                    Triple("B", customBlue, { value: Float -> customBlue = value })
                ).forEach { (channel, value, onChange) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(channel, color = SoftGray, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(18.dp))
                        Slider(value = value, onValueChange = onChange, valueRange = 0f..255f, modifier = Modifier.weight(1f))
                        Text(value.roundToInt().toString(), color = PureWhite, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(32.dp))
                    }
                }
                Button(
                    onClick = { onSelectPadColor(selectedPadIndex, customColor) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = LimeAccent, contentColor = LimeDarkText),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("APLICAR COR AO PAD ${selectedPadIndex + 1}")
                }
                OutlinedButton(
                    onClick = { onApplyColorToAll(customColor) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Aplicar cor personalizada aos 16 pads", color = LimeAccent)
                }
            }
        }
        }

    }
}
}

@Composable
private fun RgbHardwarePreview(
    mode: RgbLightingMode,
    bpm: Int,
    padColors: List<Color>,
    frames: List<Set<Int>>,
    colorFrames: List<Map<Int, Long>>
) {
    val sequenceSize = when {
        mode.usesColorFrames -> colorFrames.size
        mode.isAnimated -> frames.size
        else -> 1
    }.coerceAtLeast(1)
    val transition = rememberInfiniteTransition(label = "rgb-hardware-frame")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = sequenceSize.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = ((60_000 / bpm.coerceIn(40, 240)) / 2).coerceIn(180, 850) * sequenceSize,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rgb-hardware-frame-index"
    )
    val frameIndex = phase.toInt().coerceIn(0, sequenceSize - 1)
    val activePads = frames.getOrNull(frameIndex).orEmpty()
    val colorFrame = colorFrames.getOrNull(frameIndex).orEmpty()
    val baseColors = List(16) { index -> padColors.getOrNull(index) ?: LimeAccent }

    fun previewAccent(index: Int, base: Color): Color {
        val channels = intArrayOf(
            (base.red * 255f).toInt().coerceIn(0, 255),
            (base.green * 255f).toInt().coerceIn(0, 255),
            (base.blue * 255f).toInt().coerceIn(0, 255)
        )
        val component = when (mode) {
            RgbLightingMode.RAINBOW -> index % 3
            RgbLightingMode.BPM_PULSE -> (index + 1) % 3
            else -> (0..2).maxByOrNull { channel ->
                val value = channels[channel]
                if (value < 128) 255 - value else value
            } ?: 1
        }
        channels[component] = if (channels[component] < 128) 255 else 0
        return Color(channels[0] / 255f, channels[1] / 255f, channels[2] / 255f)
    }

    val ledColors = List(16) { index ->
        when {
            mode.usesColorFrames -> colorFrame[index]?.let { Color(it) } ?: Color.Black
            mode.usesFullBlackouts && mode.isAnimated -> if (index in activePads) Color.Black else baseColors[index]
            index in activePads -> previewAccent(index, baseColors[index])
            else -> baseColors[index]
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth()
            .background(GraphiteSurface, RoundedCornerShape(15.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(15.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("MATRIZ REAL DO SMK-37", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                Text(mode.label, color = LimeAccent, style = MaterialTheme.typography.titleMedium)
            }
            Text("2 × 8 LEDs", color = SoftGray, style = MaterialTheme.typography.labelSmall)
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (row in 0 until 2) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (column in 0 until 8) {
                        val index = row * 8 + column
                        val ledColor = ledColors[index]
                        Box(
                            modifier = Modifier.weight(1f).height(36.dp)
                                .background(ledColor, RoundedCornerShape(8.dp))
                                .border(1.dp, ledColor.copy(alpha = if (ledColor == Color.Black) 0.45f else 0.95f), RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
        }
        Text(
            when {
                mode == RgbLightingMode.TOUCH_REACTIVE -> "Prévia em repouso. Ao tocar nos pads físicos, o LED correspondente reage."
                mode == RgbLightingMode.STATIC -> "Cores do preset atual. Toque em Enviar MIDI para aplicar ao teclado."
                else -> "Sequência de quadros compartilhada com o controlador MIDI. O ritmo real depende da fila USB e do firmware v15 validado."
            },
            color = SoftGray,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
