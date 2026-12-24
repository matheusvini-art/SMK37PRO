package com.smk37.companion.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smk37.companion.data.PadConfig
import com.smk37.companion.data.LayerFxPreset
import com.smk37.companion.data.DrumKitCatalog
import com.smk37.companion.ui.theme.DeepBlack
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray
import kotlin.math.roundToInt

/** Compact 2x8 stage grid, designed for the SMK-37's landscape workflow. */
@Composable
fun DrumPadGrid(
    pads: List<PadConfig>,
    lastTriggeredPad: Int?,
    activePadFlashes: Set<Int> = emptySet(),
    animatedPadIndex: Int?,
    padMidiChannel: Int,
    padBaseNote: Int,
    padKitId: String,
    padPackLabels: Map<Int, String> = emptyMap(),
    loadedPackSampleCount: Int = 0,
    onSelectPadKit: (String) -> Unit,
    onPadMidiChannelChange: (Int) -> Unit,
    onPadBaseNoteChange: (Int) -> Unit,
    onTriggerPad: (Int) -> Unit,
    onReleasePad: (Int) -> Unit,
    onUpdatePadSettings: (Int, String, Float, Float, Boolean, LayerFxPreset) -> Unit,
    onPickWavForPad: (Int) -> Unit,
    onImportWavPack: () -> Unit,
    onPadVolumeChange: (Int, Float) -> Unit,
    landscapeLayout: Boolean = false,
    showKitManagement: Boolean = true,
    showPadEditor: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orderedPads = remember(pads) {
        (0 until 16).map { idx -> pads.firstOrNull { it.padIndex == idx } ?: PadConfig(idx, "PAD ${idx + 1}") }
    }
    var selectedPad by remember { mutableIntStateOf(0) }
    var channelMenu by remember { mutableStateOf(false) }
    var noteMenu by remember { mutableStateOf(false) }
    var kitMenu by remember { mutableStateOf(false) }
    var padEditorOpen by remember { mutableStateOf(false) }
    val selected = orderedPads[selectedPad]
    var draftMode by remember(selectedPad, selected.playbackMode) { mutableStateOf(selected.playbackMode) }
    var draftTrimStart by remember(selectedPad, selected.trimStart) { mutableStateOf(selected.trimStart) }
    var draftTrimEnd by remember(selectedPad, selected.trimEnd) { mutableStateOf(selected.trimEnd) }
    var draftNormalize by remember(selectedPad, selected.normalize) { mutableStateOf(selected.normalize) }
    var draftEffects by remember(selectedPad, selected.effects) { mutableStateOf(selected.effects.normalized()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(GraphiteCard)
            .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("MATRIZ DE PADS", color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${DrumKitCatalog.byId(padKitId).name} · 16 pads", color = SoftGray, style = MaterialTheme.typography.labelSmall)
            }
            if (showPadEditor && !showKitManagement) {
                TextButton(onClick = { padEditorOpen = true }) {
                    Text("EDITAR PAD / FX", color = LimeAccent, fontWeight = FontWeight.Bold)
                }
            }
            if (showKitManagement) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    RoutingChip(label = "CANAL $padMidiChannel", onClick = { channelMenu = true })
                    DropdownMenu(expanded = channelMenu, onDismissRequest = { channelMenu = false }) {
                        (1..16).forEach { channel ->
                            DropdownMenuItem(
                                text = { Text("Canal MIDI $channel") },
                                onClick = { channelMenu = false; onPadMidiChannelChange(channel) }
                            )
                        }
                    }
                }
                Box {
                    RoutingChip(label = "NOTA $padBaseNote", onClick = { noteMenu = true })
                    DropdownMenu(expanded = noteMenu, onDismissRequest = { noteMenu = false }) {
                        (0..112).forEach { note ->
                            DropdownMenuItem(
                                text = { Text("Nota base $note") },
                                onClick = { noteMenu = false; onPadBaseNoteChange(note) }
                            )
                        }
                    }
                }
            }
        }

        }
        if (showKitManagement) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.weight(1f)) {
                Text("PACOTE DE SONS", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(DrumKitCatalog.byId(padKitId).description, color = SoftGray, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { kitMenu = true },
                modifier = Modifier.heightIn(min = 42.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("PACOTE: ${DrumKitCatalog.byId(padKitId).name.uppercase()}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            if (kitMenu) {
                AlertDialog(
                    onDismissRequest = { kitMenu = false },
                    title = { Text("PACOTES DE PADS", fontWeight = FontWeight.ExtraBold) },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DrumKitCatalog.kits.forEach { kit ->
                                Surface(
                                    onClick = { kitMenu = false; onSelectPadKit(kit.id) },
                                    color = if (kit.id == padKitId) LimeAccent.copy(alpha = 0.16f) else GraphiteCard,
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (kit.id == padKitId) LimeAccent else GraphiteBorder)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(kit.name, color = PureWhite, fontWeight = FontWeight.Bold)
                                        Text(kit.description, color = SoftGray, style = MaterialTheme.typography.bodySmall)
                                        if (kit.id == padKitId) Text("PACOTE SELECIONADO", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { kitMenu = false }) { Text("FECHAR") } }
                )
            }
        }

        }

        if (showKitManagement) BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val phoneControls = maxWidth < 600.dp
            val needsSourcePack = padKitId == "worship_morada" || padKitId == "estacoes_dunamis"
            val packStatus = if (needsSourcePack && loadedPackSampleCount == 0) "SEM SAMPLES · IMPORTAR SAMPLES" else "AMOSTRAS DO PACOTE · $loadedPackSampleCount/16"
            if (phoneControls) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(packStatus, color = if (loadedPackSampleCount > 0) LimeAccent else SoftGray,
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    OutlinedButton(
                        onClick = onImportWavPack,
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text("IMPORTAR SAMPLES", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(packStatus, color = if (loadedPackSampleCount > 0) LimeAccent else SoftGray,
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    OutlinedButton(onClick = onImportWavPack, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 3.dp)) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("IMPORTAR SAMPLES", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 5.dp))
                    }
                }
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            // Use the physical workspace orientation rather than a device-width
            // guess: portrait keeps a tactile 4x4 matrix; landscape uses a 2x8 bank.
            val landscapeGrid = landscapeLayout
            val rowCount = if (landscapeGrid) 2 else 4
            val columnCount = if (landscapeGrid) 8 else 4
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (landscapeGrid) 6.dp else 7.dp)) {
            for (row in 0 until rowCount) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (landscapeGrid) 5.dp else 7.dp)
                ) {
                    for (col in 0 until columnCount) {
                        val padIndex = row * columnCount + col
                        val pad = orderedPads[padIndex]
                        val kitLabels = DrumKitCatalog.byId(padKitId).padLabels
                        val packLabel = padPackLabels[padIndex]
                        val displayLabel = when {
                            !pad.wavUriString.isNullOrBlank() -> pad.label
                            !packLabel.isNullOrBlank() -> packLabel
                            padKitId != "gm" -> kitLabels.getOrElse(padIndex) { pad.label }
                            else -> pad.label
                        }
                        val padColor = Color(pad.colorHex)
                        val isFlashing = padIndex in activePadFlashes || lastTriggeredPad == padIndex
                        val isAnimated = animatedPadIndex == padIndex
                        val isSelected = selectedPad == padIndex
                        val hasWav = !pad.wavUriString.isNullOrBlank()
                        val hasPackWav = !packLabel.isNullOrBlank()
                        val animatedPadColor by animateColorAsState(
                            targetValue = if (isAnimated) Color.White else padColor,
                            animationSpec = tween(durationMillis = 160),
                            label = "pad-rgb-animation-$padIndex"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isFlashing -> padColor.copy(alpha = 0.5f)
                                        isAnimated -> animatedPadColor.copy(alpha = 0.30f)
                                        isSelected -> Color(0xFF202A2C)
                                        else -> DeepBlack.copy(alpha = 0.72f)
                                    }
                                )
                                .border(
                                    width = if (isSelected || isFlashing) 1.6.dp else 1.dp,
                                    color = if (isFlashing) PureWhite else if (isAnimated) animatedPadColor else if (isSelected) LimeAccent else padColor.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .pointerInput(padIndex) {
                                    detectTapGestures(onPress = {
                                        selectedPad = padIndex
                                        onTriggerPad(padIndex)
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            onReleasePad(padIndex)
                                        }
                                    })
                                }
                                .padding(horizontal = 3.dp, vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${padIndex + 1}".padStart(2, '0'), color = if (isAnimated) animatedPadColor else padColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    if (showKitManagement) {
                                        IconButton(onClick = { selectedPad = padIndex; onPickWavForPad(padIndex) }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Default.FolderOpen, contentDescription = "Importar WAV para pad ${padIndex + 1}", tint = if (hasWav) LimeAccent else SoftGray, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Text(displayLabel, color = PureWhite, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    when { hasWav -> "WAV PERSONALIZADO"; hasPackWav -> "WAV DO PACOTE"; padKitId == "gm" -> "SF2"; else -> "WAV DO KIT" },
                                    color = if (hasWav || hasPackWav || padKitId != "gm") LimeAccent else SoftGray,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        if (showKitManagement) Box(modifier = Modifier.fillMaxWidth()) {
            if (!landscapeLayout) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("PAD ${selectedPad + 1} · ${padPackLabels[selectedPad] ?: selected.label}", color = PureWhite, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("VOLUME ${(selected.volume * 100).roundToInt()}%", color = SoftGray, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = { padEditorOpen = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("EDITAR PAD", color = LimeAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Surface(color = Color(0xFF263326), shape = RoundedCornerShape(8.dp)) {
                            Text("MIDI", color = LimeAccent, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                        }
                    }
                    Slider(
                        value = selected.volume.coerceIn(0f, 1.5f),
                        onValueChange = { onPadVolumeChange(selectedPad, it) },
                        valueRange = 0f..1.5f,
                        modifier = Modifier.fillMaxWidth().height(32.dp),
                        colors = SliderDefaults.colors(thumbColor = LimeAccent, activeTrackColor = LimeAccent)
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("PAD ${selectedPad + 1} · ${padPackLabels[selectedPad] ?: selected.label}", color = PureWhite, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("VOLUME ${(selected.volume * 100).roundToInt()}%", color = SoftGray, style = MaterialTheme.typography.labelSmall)
                    }
                    Slider(value = selected.volume.coerceIn(0f, 1.5f), onValueChange = { onPadVolumeChange(selectedPad, it) }, valueRange = 0f..1.5f,
                        modifier = Modifier.weight(1.4f).height(28.dp), colors = SliderDefaults.colors(thumbColor = LimeAccent, activeTrackColor = LimeAccent))
                    TextButton(onClick = { padEditorOpen = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
                        Text("EDITAR", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Surface(color = Color(0xFF263326), shape = RoundedCornerShape(8.dp)) {
                        Text("MIDI USB", color = LimeAccent, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                }
            }
        }
    }

    if (padEditorOpen) {
        AlertDialog(
            onDismissRequest = { padEditorOpen = false },
            containerColor = GraphiteCard,
            title = { Text("EDITAR PAD ${selectedPad + 1}", color = PureWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("MODO DE DISPARO", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("ONE_SHOT" to "Disparo único", "HOLD" to "Sustentar", "LOOP" to "Repetição").forEach { (id, label) ->
                            FilterChip(selected = draftMode == id, onClick = { draftMode = id }, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Text("INÍCIO · ${(draftTrimStart * 100).roundToInt()}%", color = PureWhite, style = MaterialTheme.typography.labelSmall)
                    Slider(value = draftTrimStart, onValueChange = {
                        draftTrimStart = it.coerceIn(0f, 0.94f)
                        if (draftTrimEnd < draftTrimStart + 0.05f) draftTrimEnd = (draftTrimStart + 0.05f).coerceAtMost(1f)
                    }, valueRange = 0f..0.94f)
                    Text("FINAL · ${(draftTrimEnd * 100).roundToInt()}%", color = PureWhite, style = MaterialTheme.typography.labelSmall)
                    Slider(value = draftTrimEnd, onValueChange = { draftTrimEnd = it.coerceIn(draftTrimStart + 0.05f, 1f) }, valueRange = (draftTrimStart + 0.05f)..1f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NORMALIZAR VOLUME", color = PureWhite, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("Ajuste automático de ganho para nivelar o sample", color = SoftGray, style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(checked = draftNormalize, onCheckedChange = { draftNormalize = it })
                    }
                    Text("Sustentar mantém o som enquanto o pad estiver pressionado. Repetição continua até tocar no mesmo pad novamente.", color = SoftGray, style = MaterialTheme.typography.labelSmall)
                    Text("FX EXCLUSIVOS DESTE PAD", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    PadEffectSlider("Delay", draftEffects.delayMix, 0f..0.75f) { draftEffects = draftEffects.copy(delayMix = it) }
                    PadEffectSlider("Feedback", draftEffects.delayFeedback, 0f..0.82f) { draftEffects = draftEffects.copy(delayFeedback = it) }
                    PadEffectSlider("Tempo do delay", draftEffects.delayTimeMs.toFloat(), 80f..900f) { draftEffects = draftEffects.copy(delayTimeMs = it.toInt()) }
                    PadEffectSlider("Reverb", draftEffects.reverbMix, 0f..0.65f) { draftEffects = draftEffects.copy(reverbMix = it) }
                    PadEffectSlider("Tamanho do reverb", draftEffects.reverbSize, 0f..1f) { draftEffects = draftEffects.copy(reverbSize = it) }
                    PadEffectSlider("Amortecimento", draftEffects.reverbDamping, 0f..1f) { draftEffects = draftEffects.copy(reverbDamping = it) }
                    PadEffectSlider("Chorus", draftEffects.chorusMix, 0f..0.5f) { draftEffects = draftEffects.copy(chorusMix = it) }
                    PadEffectSlider("Velocidade do chorus", draftEffects.chorusRate, 0.10f..2.50f) { draftEffects = draftEffects.copy(chorusRate = it) }
                    PadEffectSlider("Drive", draftEffects.drive, 0f..0.75f) { draftEffects = draftEffects.copy(drive = it) }
                    PadEffectSlider("Largura estéreo", draftEffects.stereoWidth, 0.65f..1.35f) { draftEffects = draftEffects.copy(stereoWidth = it) }
                    PadEffectSlider("EQ graves", draftEffects.eqLowDb, -9f..9f) { draftEffects = draftEffects.copy(eqLowDb = it) }
                    PadEffectSlider("EQ médios", draftEffects.eqMidDb, -9f..9f) { draftEffects = draftEffects.copy(eqMidDb = it) }
                    PadEffectSlider("EQ agudos", draftEffects.eqHighDb, -9f..9f) { draftEffects = draftEffects.copy(eqHighDb = it) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePadSettings(selectedPad, draftMode, draftTrimStart, draftTrimEnd, draftNormalize, draftEffects.normalized())
                    padEditorOpen = false
                }) { Text("SALVAR") }
            },
            dismissButton = { TextButton(onClick = { padEditorOpen = false }) { Text("CANCELAR", color = SoftGray) } }
        )
    }
}

@Composable
private fun PadEffectSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = PureWhite, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            val displayValue = when {
                label == "Tempo do delay" -> "${value.toInt()} ms"
                label == "Velocidade do chorus" -> "${"%.2f".format(value)} Hz"
                label.startsWith("EQ ") -> "${if (value > 0f) "+" else ""}${"%.1f".format(value)} dB"
                else -> "${(value * 100).roundToInt()}%"
            }
            Text(
                displayValue,
                color = SoftGray,
                style = MaterialTheme.typography.labelSmall
            )
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun RoutingChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color(0xFF263326),
        contentColor = LimeAccent,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, LimeAccent.copy(alpha = 0.28f))
    ) {
        Text(label, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}
