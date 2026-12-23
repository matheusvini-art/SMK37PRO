package com.smk37.companion.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import com.smk37.companion.data.DrumKitCatalog
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

@Composable
fun PadKitLibrarySection(
    selectedKitId: String,
    loadedSampleCount: Int,
    onSelectKit: (String) -> Unit,
    onImportPack: () -> Unit,
    onImportPad: (Int) -> Unit,
    onLoadOptionalEagle: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("KITS E SAMPLES", color = LimeAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        DrumKitCatalog.kits.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { kit ->
                    val selected = kit.id == selectedKitId
                    Surface(
                        onClick = { onSelectKit(kit.id) },
                        modifier = Modifier.weight(1f),
                        color = if (selected) LimeAccent.copy(alpha = 0.12f) else GraphiteCard,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) LimeAccent else GraphiteBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(kit.name, color = PureWhite, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(kit.description, color = SoftGray, fontSize = 12.sp, maxLines = 2)
                            Text(if (selected) "SELECIONADO" else "SELECIONAR", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (row.size == 1) Surface(Modifier.weight(1f), color = GraphiteSurface, shape = RoundedCornerShape(14.dp)) {}
            }
        }
        Surface(color = GraphiteCard, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Meu pack 1 e Meu pack 2", color = PureWhite, fontWeight = FontWeight.Bold)
                Text("Os dois bancos começam vazios. Importe somente arquivos WAV que você tenha direito de usar.", color = SoftGray, fontSize = 12.sp)
                Text("${loadedSampleCount}/16 samples no kit selecionado", color = LimeAccent, fontSize = 12.sp)
                OutlinedButton(onClick = onImportPack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Importar samples WAV")
                    Text("Importar samples WAV")
                }
            }
        }
        Text("SLOTS DO KIT ATUAL", color = PureWhite, fontWeight = FontWeight.Bold)
        val kit = DrumKitCatalog.byId(selectedKitId)
        (0 until 16).chunked(2).forEach { indices ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                indices.forEach { index ->
                    Surface(Modifier.weight(1f), color = GraphiteCard, shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = LimeAccent)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Pad ${index + 1}", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(kit.padLabels.getOrElse(index) { "PAD ${index + 1}" }, color = SoftGray, fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(onClick = { onImportPad(index) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("WAV", fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
        Surface(color = GraphiteSurface, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Sample opcional · Águia", color = PureWhite, fontWeight = FontWeight.Bold)
                Text("Áudio de Bubulcus, licença CC BY 3.0. O sample não é carregado automaticamente; use somente quando quiser e mantenha a atribuição.", color = SoftGray, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onLoadOptionalEagle(10) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Carregar no pad 11") }
                    OutlinedButton(onClick = { onLoadOptionalEagle(11) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Carregar no pad 12") }
                }
            }
        }
    }
}
