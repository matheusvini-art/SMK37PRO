package com.smk37.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

@Composable
fun SynthSection(
    preset: CompanionPreset,
    soundFontPresets: List<String>,
    activeNotes: Set<Int>,
    onPickSoundFont: () -> Unit,
    onSelectSoundFontPreset: (Int) -> Unit,
    onOctaveChange: (Int) -> Unit,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
    onSelectRhythmPack: (String) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var sfMenuExpanded by remember { mutableStateOf(false) }
    var soundWorkspaceTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedCategory by rememberSaveable { mutableStateOf("Todos") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val selectedRhythmPack = preset.rhythmPackId
    val categories = listOf("Todos", "Piano", "Baixo", "Teclados", "Strings", "Synths")
    val filteredPresets = soundFontPresets.mapIndexed { index, name -> index to name }
        .filter { (index, name) -> presetMatchesCategory(name, selectedCategory) && name.contains(searchQuery, ignoreCase = true) && (!favoritesOnly || index in preset.favoriteSoundFontPrograms) }
    val activePack = rhythmPacks.firstOrNull { it.id == selectedRhythmPack }
        ?: rhythmPacks.firstOrNull { it.drumKitId == preset.padKitId }
        ?: rhythmPacks.first()
    val activeLayerNames = preset.layerPrograms
        .filter { it >= 0 }
        .mapNotNull { program -> soundFontPresets.getOrNull(program)?.substringAfter(':')?.trim()?.lowercase() }
        .toSet()
    val packPresets = soundFontPresets.mapIndexed { index, name -> index to name }
        .filter { (index, name) ->
            val cleanName = name.substringAfter(':', name).trim().lowercase()
            index !in preset.layerPrograms && cleanName !in activeLayerNames && activePack.keywords.any { cleanName.contains(it) }
        }
        .distinctBy { it.first }

    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("CATÁLOGO DE INSTRUMENTOS", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text("Escolha o som da sua sessão", color = PureWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("${soundFontPresets.size} timbres · ${preset.favoriteSoundFontPrograms.size} favoritos", color = SoftGray, style = MaterialTheme.typography.bodySmall)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Biblioteca", "Packs", "Teclado").forEachIndexed { index, label ->
                val active = soundWorkspaceTab == index
                androidx.compose.material3.Surface(
                    onClick = { soundWorkspaceTab = index },
                    modifier = Modifier.weight(1f),
                    color = if (active) LimeAccent else GraphiteSurface,
                    contentColor = if (active) com.smk37.companion.ui.theme.LimeDarkText else SoftGray,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (active) LimeAccent else GraphiteBorder)
                ) {
                    Text(
                        label,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 11.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = if (active) com.smk37.companion.ui.theme.LimeDarkText else SoftGray,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        when (soundWorkspaceTab) {
            0 -> {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
                text = "TECLADO & SOUNDFONT (.SF2)",
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            FilledTonalButton(
                onClick = onPickSoundFont,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(imageVector = Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(7.dp))
                Text("CARREGAR SOUNDFONT .SF2", style = MaterialTheme.typography.labelLarge)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SoftGray) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Limpar busca", tint = SoftGray)
                    }
                }
            },
            label = { androidx.compose.material3.Text("Buscar timbre") },
            placeholder = { androidx.compose.material3.Text("Piano, synth, strings…") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LimeAccent,
                unfocusedBorderColor = GraphiteBorder,
                focusedLabelColor = LimeAccent,
                cursorColor = LimeAccent,
                focusedTextColor = PureWhite,
                unfocusedTextColor = PureWhite
            )
        )
        FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { androidx.compose.material3.Text("Favoritos (${preset.favoriteSoundFontPrograms.size})") })

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LimeAccent,
                        selectedLabelColor = androidx.compose.ui.graphics.Color.Black
                    )
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(preset.soundFontLabel, style = MaterialTheme.typography.bodyMedium, color = SoftGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { if (soundFontPresets.isNotEmpty()) sfMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    enabled = soundFontPresets.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    val currentName = soundFontPresets.getOrNull(preset.soundFontPresetIndex) ?: "Timbre"
                    Text(text = currentName, maxLines = 1, overflow = TextOverflow.Ellipsis, color = PureWhite, style = MaterialTheme.typography.labelLarge)
                }
                DropdownMenu(expanded = sfMenuExpanded, onDismissRequest = { sfMenuExpanded = false }) {
                    filteredPresets.forEach { (index, name) ->
                        DropdownMenuItem(
                            text = { Text(text = name, fontWeight = if (index == preset.soundFontPresetIndex) FontWeight.Bold else FontWeight.Normal) },
                            onClick = { sfMenuExpanded = false; onSelectSoundFontPreset(index) }
                        )
                    }
                }
                }
                val selectedIndex = preset.soundFontPresetIndex
                IconButton(onClick = { onToggleFavorite(selectedIndex) }, modifier = Modifier.size(48.dp), enabled = soundFontPresets.indices.contains(selectedIndex)) {
                    Icon(
                        if (selectedIndex in preset.favoriteSoundFontPrograms) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (selectedIndex in preset.favoriteSoundFontPrograms) "Remover timbre dos favoritos" else "Adicionar timbre aos favoritos",
                        tint = if (selectedIndex in preset.favoriteSoundFontPrograms) LimeAccent else SoftGray
                    )
                }
            }
        }

        if (soundFontPresets.isNotEmpty() && filteredPresets.isEmpty()) {
            Text(
                "Nenhum timbre desta categoria foi encontrado no SoundFont carregado.",
                color = SoftGray,
                style = MaterialTheme.typography.bodySmall
            )
        }

            }
            1 -> {
        // Genre-based sound packs are curated from distinct instruments in the loaded SoundFont.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "PACOTES DE PERFORMANCE",
                style = MaterialTheme.typography.titleSmall,
                color = LimeAccent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Timbres selecionados por estilo musical · sem repetir os timbres das camadas atuais",
                style = MaterialTheme.typography.bodySmall,
                color = SoftGray
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rhythmPacks.forEach { pack ->
                    FilterChip(
                        selected = selectedRhythmPack == pack.id,
                        onClick = { onSelectRhythmPack(pack.id) },
                        label = { Text(pack.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LimeAccent,
                            selectedLabelColor = androidx.compose.ui.graphics.Color.Black
                        )
                    )
                }
            }
            Text(
                text = activePack.description,
                style = MaterialTheme.typography.bodySmall,
                color = SoftGray
            )
            Text(
                text = "DRUM PADS AUTOMÁTICOS · ${activePack.drumKitLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = LimeAccent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "FX AUTOMÁTICO · ${effectSceneLabel(activePack.effectSceneId)}",
                style = MaterialTheme.typography.labelSmall,
                color = SoftGray
            )
            if (packPresets.isEmpty()) {
                Text(
                    text = "Este pack não encontrou instrumentos correspondentes no SoundFont atual. Carregue outro .SF2 para ampliar a biblioteca.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftGray
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    packPresets.forEach { (index, name) ->
                        FilterChip(
                            selected = preset.soundFontPresetIndex == index,
                            onClick = { onSelectSoundFontPreset(index) },
                            label = {
                                Text(
                                    text = name.substringAfter(':', name).trim(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LimeAccent,
                                selectedLabelColor = androidx.compose.ui.graphics.Color.Black
                            )
                        )
                    }
                }
                Text(
                    text = "${packPresets.size} timbre(s) disponível(is) neste pack",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftGray
                )
            }
        }

            }
            2 -> {
        // Volume master is controlled only on TOCAR; avoid duplicate controls here.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Oitava",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftGray
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onOctaveChange(preset.octaveShift - 1) },
                        enabled = preset.octaveShift > -3,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Oitava -", tint = PureWhite)
                    }
                    Text(
                        text = if (preset.octaveShift >= 0) "+${preset.octaveShift}" else "${preset.octaveShift}",
                        style = MaterialTheme.typography.titleMedium,
                        color = LimeAccent,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = { onOctaveChange(preset.octaveShift + 1) },
                        enabled = preset.octaveShift < 3,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Oitava +", tint = PureWhite)
                    }
                }
            }
        }

        val baseNote = 48 + (preset.octaveShift * 12) // C3 default
        PianoKeyboardPreview(
            baseMidiNote = baseNote,
            activeNotes = activeNotes,
            onKeyDown = onKeyDown,
            onKeyUp = onKeyUp
        )
        }
    }
}

}

private fun presetMatchesCategory(rawName: String, category: String): Boolean {
    if (category == "Todos") return true
    val name = rawName.substringAfter(':', rawName).lowercase()
    val keywords = when (category) {
        "Piano" -> listOf("piano", "grand", "upright", "rhodes", "electric piano", "epiano")
        "Baixo" -> listOf("bass", "baixo", "finger", "pick", "synth bass", "upright bass")
        "Teclados" -> listOf("organ", "órgão", "clav", "harpsi", "keyboard", "accordion", "celesta")
        "Strings" -> listOf("string", "violin", "viola", "cello", "orchestra", "ensemble", "choir")
        "Synths" -> listOf("synth", "lead", "pad", "saw", "square", "analog", "arpeggio", "fx")
        else -> emptyList()
    }
    return keywords.any { name.contains(it) }
}


private data class RhythmSoundPack(
    val id: String,
    val name: String,
    val description: String,
    val keywords: List<String>,
    val drumKitId: String,
    val drumKitLabel: String,
    val effectSceneId: String
)

private fun effectSceneLabel(id: String): String = when (id) {
    "worship_wide" -> "Gospel amplo"
    "estacoes_live" -> "Ambiência ao vivo"
    "sertanejo" -> "Sertanejo"
    "urban" -> "Urban / Trap"
    "rock_drive" -> "Rock Drive"
    "funk_punch" -> "Funk Punch"
    "worship" -> "Gospel / Worship"
    "hall" -> "Hall"
    "ambient" -> "Ambiência"
    "vintage" -> "Clássico"
    else -> "Studio"
}

private val rhythmPacks = listOf(
    RhythmSoundPack("jazz", "Jazz", "Piano elétrico, vibrafone, sax e metais para jazz tradicional e fusion.", listOf("vibraphone", "jazz guitar", "muted trumpet", "trombone", "alto sax", "tenor sax", "baritone sax", "sax", "flugelhorn", "acoustic bass", "upright bass"), "jazz_live", "Virtuosity Jazz acústico", "studio"),
    RhythmSoundPack("groove", "Groove", "Órgãos, clavinet, guitarras limpas e metais para grooves modernos.", listOf("drawbar organ", "percussive organ", "rock organ", "clavinet", "clean guitar", "muted guitar", "guitar clean", "guitar muted", "brass section", "synth brass", "finger bass", "slap bass"), "house_core", "House Core", "studio"),
    RhythmSoundPack("gospel", "Gospel", "Órgãos, coros, strings e camadas de piano para gospel contemporâneo.", listOf("church organ", "pipe organ", "drawbar organ", "choir aahs", "voice oohs", "string ensemble", "synth strings", "warm pad", "halo pad", "slow strings", "concert choir", "orchestra hit"), "gm_room", "Room Studio", "worship"),
    RhythmSoundPack("worship", "Gospel / Worship", "Timbres de apoio para gospel e worship. Samples próprios ficam no Meu pack 1.", listOf("warm pad", "halo pad", "sweep pad", "atmosphere", "soundtrack", "echo drops", "slow strings", "synth strings", "string ensemble", "choir aahs", "voice oohs", "church organ", "pipe organ", "celesta"), "worship_morada", "Meu pack 1", "worship_wide"),
    RhythmSoundPack("estacoes", "Meu pack 2", "Slots vazios para samples próprios. Importe seus arquivos WAV.", listOf("acoustic grand piano", "bright acoustic piano", "warm pad", "halo pad", "saw lead", "square lead", "atmosphere", "soundtrack", "synth strings", "choir aahs"), "estacoes_dunamis", "Meu pack 2", "estacoes_live"),
    RhythmSoundPack("pop", "Pop", "Pianos elétricos, guitarras, synth brass e cordas para pop atual.", listOf("steel guitar", "clean guitar", "synth brass", "alto sax", "tenor sax", "flute", "choir aahs", "warm pad", "synth strings", "finger bass", "slap bass"), "gm_room", "Room Studio", "studio"),
    RhythmSoundPack("rock", "Rock", "Guitarras com drive, órgão rock e bateria de ataque forte.", listOf("overdriven guitar", "distortion guitar", "guitar harmonics", "rock organ", "synth brass", "saw lead", "power guitar"), "gm_power", "Power Rock", "rock_drive"),
    RhythmSoundPack("blues", "Blues", "Harmônica, guitarras e metais expressivos com bateria acústica.", listOf("harmonica", "jazz guitar", "muted trumpet", "clean guitar", "tenor sax", "sax", "drawbar organ", "acoustic bass"), "jazz_live", "Virtuosity Jazz acústico", "vintage"),
    RhythmSoundPack("soul-rnb", "Soul / R&B", "Órgãos, Rhodes, cordas, coros e synth bass para soul e R&B.", listOf("drawbar organ", "percussive organ", "brass section", "alto sax", "tenor sax", "choir aahs", "electric piano", "rhodes", "warm pad", "synth bass", "finger bass"), "gm_jazz", "Jazz Session", "vintage"),
    RhythmSoundPack("funk", "Funk", "Clavinet, guitarra abafada, órgão percussivo e baixo com presença.", listOf("clavinet", "muted guitar", "clean guitar", "synth brass", "brass section", "percussive organ", "slap bass", "finger bass"), "gm_dance", "Dance Floor", "funk_punch"),
    RhythmSoundPack("reggae", "Reggae", "Órgão, guitarra skank, steel drums e baixo redondo.", listOf("steel drums", "muted guitar", "flute", "harmonica", "drawbar organ", "percussive organ", "finger bass", "acoustic bass"), "gm_standard2", "Standard Studio 2", "studio"),
    RhythmSoundPack("latin", "Latin", "Marimba, steel drums, metais e instrumentos latinos.", listOf("steel drums", "marimba", "nylon guitar", "brass section", "trombone", "sax", "kalimba", "agogo", "timbale"), "gm_latin", "Latin Percussion", "studio"),
    RhythmSoundPack("country", "Country", "Banjo, fiddle, steel guitar, harmônica e violões.", listOf("banjo", "fiddle", "steel guitar", "harmonica", "acoustic guitar", "nylon guitar", "pedal steel"), "gm_brush", "Brush Kit", "sertanejo"),
    RhythmSoundPack("bossa-nova", "Bossa Nova", "Violão nylon, flauta, vibrafone e bateria acústica suave.", listOf("nylon guitar", "flute", "vibraphone", "jazz guitar", "electric piano", "rhodes", "acoustic bass"), "jazz_live", "Virtuosity Jazz acústico", "studio"),
    RhythmSoundPack("samba", "Samba", "Percussão brasileira, metais e timbres de apoio para samba.", listOf("brass section", "trombone", "trumpet", "flute", "marimba", "steel drums", "agogo", "timbale"), "gm_latin", "Latin Percussion", "studio"),
    RhythmSoundPack("forro", "Forró", "Acordeão, violão, flauta e percussão para forró e baião.", listOf("accordion", "acoustic guitar", "flute", "harmonica", "steel guitar", "nylon guitar"), "gm_latin", "Latin Percussion", "sertanejo"),
    RhythmSoundPack("sertanejo", "Sertanejo", "Viola, steel guitar, fiddle, acordeão e harmônica.", listOf("steel guitar", "fiddle", "banjo", "harmonica", "acoustic guitar", "accordion", "nylon guitar"), "gm_room", "Room Studio", "sertanejo"),
    RhythmSoundPack("sertanejo-gospel", "Sertanejo Gospel", "Viola, acordeão, violões, fiddle e bateria de banda para worship sertanejo.", listOf("steel guitar", "fiddle", "banjo", "harmonica", "acoustic guitar", "accordion", "nylon guitar", "warm pad", "string ensemble", "choir aahs"), "gm_room", "Room Studio", "sertanejo"),
    RhythmSoundPack("hip-hop", "Hip-Hop", "Sub synth bass, 808, leads escuros, stabs e efeitos de pitch.", listOf("synth bass 1", "synth bass 2", "bass & lead", "5th saw wave", "square lead", "saw lead", "polysynth", "sweep pad", "echo drops", "soundtrack", "synth brass", "distortion guitar", "muted guitar", "atmosphere"), "urban_808", "Urban 808 CC0", "urban"),
    RhythmSoundPack("trap", "Trap", "808 sub, synth bass, saw/square leads, pads escuros e efeitos.", listOf("synth bass 1", "synth bass 2", "bass & lead", "5th saw wave", "square lead", "saw lead", "polysynth", "sweep pad", "echo drops", "soundtrack", "synth brass", "metal pad", "atmosphere", "distortion guitar"), "urban_808", "Urban 808 CC0", "urban"),
    RhythmSoundPack("house", "House", "Órgãos, synth bass, piano elétrico, claps e bateria de pista.", listOf("drawbar organ", "percussive organ", "synth brass", "clean guitar", "string ensemble", "synth bass", "square lead", "saw lead", "electric piano", "rhodes", "warm pad"), "house_core", "House Core CC0", "studio"),
    RhythmSoundPack("techno", "Techno", "Synth bass, leads, pads de movimento e bateria eletrônica precisa.", listOf("synth bass", "saw lead", "square lead", "sweep pad", "polysynth", "echo drops", "soundtrack", "synth brass", "metal pad", "atmosphere", "taiko drum"), "house_core", "House Core CC0", "ambient"),
    RhythmSoundPack("disco", "Disco", "Cordas, metais, guitarra limpa e bateria dançante.", listOf("string ensemble", "brass section", "clean guitar", "synth brass", "drawbar organ", "electric piano", "rhodes", "finger bass"), "house_core", "House Core CC0", "vintage"),
    RhythmSoundPack("ska", "Ska", "Metais, órgão e guitarra abafada com levada de banda.", listOf("trombone", "trumpet", "drawbar organ", "rock organ", "muted guitar", "clean guitar", "brass section"), "gm_room", "Room Studio", "studio"),
    RhythmSoundPack("orquestral", "Orquestral", "Cordas, madeiras, harpa, metais e percussão sinfônica.", listOf("violin", "viola", "cello", "contrabass", "timpani", "oboe", "clarinet", "flute", "harp", "bassoon", "french horn", "tuba", "orchestra hit"), "gm_orchestral", "Orchestral Percussion", "hall"),
    RhythmSoundPack("eletronica", "Eletrônica", "Synth bass, leads, pads, stabs e percussão eletrônica.", listOf("synth bass", "synth brass", "synth drum", "taiko drum", "orchestra hit", "reverse cymbal", "saw lead", "square lead", "polysynth", "sweep pad"), "house_core", "House Core CC0", "ambient"),
    RhythmSoundPack("lofi", "Lo-fi", "Vibrafone, Rhodes, cordas suaves e bateria acústica com textura.", listOf("music box", "celesta", "vibraphone", "nylon guitar", "harmonica", "electric piano", "rhodes", "warm pad", "muted guitar"), "jazz_live", "Virtuosity Jazz acústico", "vintage"),
    RhythmSoundPack("world-afro", "World / Afro", "Kalimba, koto, sitar, marimba, steel drums e percussão latina.", listOf("kalimba", "koto", "shamisen", "sitar", "steel drums", "marimba", "bagpipe", "shanai", "agogo", "timbale"), "gm_latin", "Latin Percussion", "hall"),
    RhythmSoundPack("cinematic", "Cinemático", "Coros, cordas, impactos, timpanis e texturas de trilha.", listOf("choir aahs", "voice oohs", "string ensemble", "timpani", "orchestra hit", "celesta", "soundtrack", "atmosphere", "sweep pad", "metal pad"), "gm_orchestral", "Orchestral Percussion", "ambient")
)
