package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.data.SongPart
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray
import java.util.UUID

@Composable
fun SongEditorSection(
    preset: CompanionPreset,
    onChange: (CompanionPreset) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxWidth(), color = GraphiteCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, GraphiteBorder)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("FICHA DA MÚSICA", color = LimeAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(preset.name + " · " + preset.bpm + " BPM", color = SoftGray, fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text("DESFAZER") }
                OutlinedButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text("REFAZER") }
            }
            OutlinedTextField(value = preset.songKey, onValueChange = { onChange(preset.copy(songKey = it.take(8))) }, modifier = Modifier.fillMaxWidth(), label = { Text("Tom da música") }, singleLine = true)
            OutlinedTextField(value = preset.chordSheet, onValueChange = { onChange(preset.copy(chordSheet = it.take(8000))) }, modifier = Modifier.fillMaxWidth(), label = { Text("Cifra / sequência de acordes") }, minLines = 3, maxLines = 8)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Transposição: \${preset.transposeSemitones} semitons", color = PureWhite, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Slider(value = preset.transposeSemitones.toFloat(), onValueChange = { onChange(preset.copy(transposeSemitones = it.toInt())) }, valueRange = -12f..12f, steps = 23)
                Text("A transposição é aplicada às notas do teclado; os pads mantêm suas notas originais.", color = SoftGray, fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("PARTES DA MÚSICA", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Associe cada parte a uma das oito camadas.", color = SoftGray, fontSize = 11.sp)
                }
                OutlinedButton(onClick = {
                    val next = SongPart(id = UUID.randomUUID().toString(), name = "Parte \${preset.songParts.size + 1}", layerIndex = 0)
                    onChange(preset.copy(songParts = preset.songParts + next))
                }, modifier = Modifier.heightIn(min = 44.dp)) { Text("ADICIONAR") }
            }
            preset.songParts.forEachIndexed { index, part ->
                Surface(color = GraphiteSurface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, GraphiteBorder)) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("PARTE \${index + 1}", color = LimeAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        OutlinedTextField(value = part.name, onValueChange = { value ->
                            val updated = preset.songParts.toMutableList().also { it[index] = part.copy(name = value.take(48)) }
                            onChange(preset.copy(songParts = updated))
                        }, modifier = Modifier.fillMaxWidth(), label = { Text("Nome da parte") }, singleLine = true)
                        OutlinedTextField(value = part.chordText, onValueChange = { value ->
                            val updated = preset.songParts.toMutableList().also { it[index] = part.copy(chordText = value.take(500)) }
                            onChange(preset.copy(songParts = updated))
                        }, modifier = Modifier.fillMaxWidth(), label = { Text("Acordes desta parte") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = {
                                val updated = preset.songParts.toMutableList().also { it[index] = part.copy(layerIndex = (part.layerIndex + 1) % 8) }
                                onChange(preset.copy(songParts = updated))
                            }, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text("CAMADA \${part.layerIndex + 1}") }
                            OutlinedButton(onClick = { onChange(preset.copy(songParts = preset.songParts.filterIndexed { i, _ -> i != index })) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("REMOVER") }
                        }
                    }
                }
            }
        }
    }
}
