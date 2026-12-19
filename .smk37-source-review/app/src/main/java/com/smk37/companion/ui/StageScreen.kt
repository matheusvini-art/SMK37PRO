package com.smk37.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.ui.components.DrumPadGrid
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.ui.components.EffectsSection
import com.smk37.companion.ui.components.FaderLayerMixerSection
import com.smk37.companion.ui.components.GlobalKnobControlSection
import com.smk37.companion.ui.components.SynthSection
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

@Composable
fun StageScreen(
    uiState: MainUiState,
    onPickSoundFont: () -> Unit,
    onSelectSoundFontPreset: (Int) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onOctaveChange: (Int) -> Unit,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
    onTriggerPad: (Int) -> Unit,
    onReleasePad: (Int) -> Unit,
    onUpdatePadSettings: (Int, String, Float, Float, Boolean) -> Unit,
    onPickWavForPad: (Int) -> Unit,
    onImportWavPack: () -> Unit,
    onPadVolumeChange: (Int, Float) -> Unit,
    onClearFaderMapping: (Int) -> Unit,
    onClearGlobalControl: (Int) -> Unit,
    onSelectPreset: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onDelaySyncChange: (Boolean) -> Unit,
    onDelayDivisionChange: (String) -> Unit,
    padMidiChannel: Int,
    padBaseNote: Int,
    onSelectPadKit: (String) -> Unit,
    onSelectRhythmPack: (String) -> Unit,
    onPadMidiChannelChange: (Int) -> Unit,
    onPadBaseNoteChange: (Int) -> Unit,
    delayMix: Float,
    delayFeedback: Float,
    delayTimeMs: Int,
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
    effectSceneId: String,
    onDelayChange: (Float) -> Unit,
    onDelayFeedbackChange: (Float) -> Unit,
    onDelayTimeChange: (Int) -> Unit,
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
    onApplyEffectScene: (String) -> Unit,
    faderCcNumbers: List<Int?>,
    faderVolumes: List<Float>,
    learningFaderIndex: Int?,
    onLearnFader: (Int) -> Unit,
    onSelectLayerProgram: (Int, Int) -> Unit,
    onSelectLayerOctave: (Int, Int) -> Unit,
    globalMidiBindings: List<String?>,
    learningGlobalControlIndex: Int?,
    onLearnGlobalControl: (Int) -> Unit,
    ambienceEnabled: Boolean,
    onAmbienceEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = uiState.activePreset
    var mobileSection by remember { mutableStateOf("PADS") }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val landscape = maxWidth >= 600.dp
        if (landscape) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StageWelcomeCard(preset.name, uiState.isMidiConnected)
                StageQuickAccessBar(
                    presets = uiState.presets,
                    activePresetId = preset.id,
                    onSelectPreset = onSelectPreset,
                    onToggleFavorite = onToggleFavorite
                )
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1.02f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        StageSectionLabel("01", "PERFORMANCE MIXER", "4 camadas independentes")
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            item {
                                StagePanel {
                                    FaderLayerMixerSection(
                                        ccNumbers = faderCcNumbers,
                                        volumes = faderVolumes,
                                        programs = preset.layerPrograms,
                                        octaveShifts = preset.layerOctaves,
                                        learningIndex = learningFaderIndex,
                                        onLearn = onLearnFader,
                                        onClearMapping = onClearFaderMapping,
                                        onSelectProgram = onSelectLayerProgram,
                                        onSelectOctave = onSelectLayerOctave
                                    )
                                }
                            }
                            item {
                                StagePanel {
                                    GlobalKnobControlSection(
                                        midiBindings = globalMidiBindings,
                                        masterVolume = preset.masterVolume,
                                        reverbMix = reverbMix,
                                        delayMix = delayMix,
                                        faderVolumes = faderVolumes,
                                        ambienceEnabled = ambienceEnabled,
                                        lastMidiInputMessage = uiState.lastMidiInputMessage,
                                        learningIndex = learningGlobalControlIndex,
                                        onLearn = onLearnGlobalControl,
                                        onClear = onClearGlobalControl,
                                        onAmbienceChange = onAmbienceEnabledChange
                                    )
                                }
                            }
                            item {
                                StageSectionLabel("02", "SOUND DESIGN", "Instrumentos e efeitos")
                                StagePanel {
                                    SynthSection(
                                        preset = preset,
                                        soundFontPresets = uiState.soundFontPresets,
                                        activeNotes = uiState.activeNotes,
                                        onPickSoundFont = onPickSoundFont,
                                        onSelectSoundFontPreset = onSelectSoundFontPreset,
                                        onMasterVolumeChange = onMasterVolumeChange,
                                        onOctaveChange = onOctaveChange,
                                        onKeyDown = onKeyDown,
                                        onKeyUp = onKeyUp,
                                        onSelectRhythmPack = onSelectRhythmPack
                                    )
                                }
                            }
                            item {
                                StagePanel {
                                    EffectsSection(
                                        delayMix = delayMix,
                                        delayFeedback = delayFeedback,
                                        delayTimeMs = delayTimeMs,
                                        eqLowDb = eqLowDb, eqMidDb = eqMidDb, eqHighDb = eqHighDb,
                                        bpm = preset.bpm,
                                        delaySyncEnabled = preset.delaySyncEnabled,
                                        delayDivision = preset.delayDivision,
                                        reverbMix = reverbMix,
                                        reverbSize = reverbSize,
                                        reverbDamping = reverbDamping,
                                        chorusMix = chorusMix,
                                        chorusRate = chorusRate,
                                        drive = drive,
                                        stereoWidth = stereoWidth,
                                        sceneId = effectSceneId,
                                        onDelayChange = onDelayChange,
                                        onDelayFeedbackChange = onDelayFeedbackChange,
                                        onDelayTimeChange = onDelayTimeChange,
                                        onEqLowChange = onEqLowChange, onEqMidChange = onEqMidChange, onEqHighChange = onEqHighChange,
                                        onDelaySyncChange = onDelaySyncChange,
                                        onDelayDivisionChange = onDelayDivisionChange,
                                        onReverbChange = onReverbChange,
                                        onReverbSizeChange = onReverbSizeChange,
                                        onReverbDampingChange = onReverbDampingChange,
                                        onChorusChange = onChorusChange,
                                        onChorusRateChange = onChorusRateChange,
                                        onDriveChange = onDriveChange,
                                        onStereoWidthChange = onStereoWidthChange,
                                        onApplyScene = onApplyEffectScene
                                    )
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(0.98f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        StageSectionLabel("03", "PAD MATRIX", "Dispare samples e performances")
                        StagePanel(Modifier.weight(1f).fillMaxWidth()) {
                            DrumPadGrid(
                                pads = preset.pads,
                                lastTriggeredPad = uiState.lastTriggeredPad,
                                animatedPadIndex = uiState.animatedPadIndex,
                                padMidiChannel = padMidiChannel,
                                padBaseNote = padBaseNote,
                                padKitId = preset.padKitId,
                                padPackLabels = preset.padPackSamples.filter { it.kitId == preset.padKitId }.associate { it.padIndex to it.label },
                                loadedPackSampleCount = preset.padPackSamples.count { it.kitId == preset.padKitId },
                                onSelectPadKit = onSelectPadKit,
                                onPadMidiChannelChange = onPadMidiChannelChange,
                                onPadBaseNoteChange = onPadBaseNoteChange,
                                onTriggerPad = onTriggerPad,
                                onReleasePad = onReleasePad,
                                onUpdatePadSettings = onUpdatePadSettings,
                                onPickWavForPad = onPickWavForPad,
                                onImportWavPack = onImportWavPack,
                                onPadVolumeChange = onPadVolumeChange,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                StageQuickAccessBar(
                    presets = uiState.presets,
                    activePresetId = preset.id,
                    onSelectPreset = onSelectPreset,
                    onToggleFavorite = onToggleFavorite
                )
                StageWelcomeCard(preset.name, uiState.isMidiConnected, compact = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("MIXER", "TIMBRES", "EFEITOS", "PADS").forEach { section ->
                        MobileStageTab(
                            label = section,
                            selected = mobileSection == section,
                            modifier = Modifier.weight(1f),
                            onClick = { mobileSection = section }
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (mobileSection) {
                        "MIXER" -> {
                            item {
                                StageSectionLabel("01", "MIXER DE PERFORMANCE", "Quatro camadas independentes")
                                StagePanel {
                                    FaderLayerMixerSection(
                                        ccNumbers = faderCcNumbers,
                                        volumes = faderVolumes,
                                        programs = preset.layerPrograms,
                                        octaveShifts = preset.layerOctaves,
                                        learningIndex = learningFaderIndex,
                                        onLearn = onLearnFader,
                                        onClearMapping = onClearFaderMapping,
                                        onSelectProgram = onSelectLayerProgram,
                                        onSelectOctave = onSelectLayerOctave
                                    )
                                }
                            }
                            item {
                                StageSectionLabel("02", "CONTROLES GLOBAIS", "Master, knobs e ambiência")
                                StagePanel {
                                    GlobalKnobControlSection(
                                        midiBindings = globalMidiBindings,
                                        masterVolume = preset.masterVolume,
                                        reverbMix = reverbMix,
                                        delayMix = delayMix,
                                        faderVolumes = faderVolumes,
                                        ambienceEnabled = ambienceEnabled,
                                        lastMidiInputMessage = uiState.lastMidiInputMessage,
                                        learningIndex = learningGlobalControlIndex,
                                        onLearn = onLearnGlobalControl,
                                        onClear = onClearGlobalControl,
                                        onAmbienceChange = onAmbienceEnabledChange
                                    )
                                }
                            }
                        }
                        "TIMBRES" -> item {
                            StageSectionLabel("03", "TIMBRES", "Instrumentos, camadas e teclado")
                            StagePanel {
                                SynthSection(
                                    preset = preset,
                                    soundFontPresets = uiState.soundFontPresets,
                                    activeNotes = uiState.activeNotes,
                                    onPickSoundFont = onPickSoundFont,
                                    onSelectSoundFontPreset = onSelectSoundFontPreset,
                                    onMasterVolumeChange = onMasterVolumeChange,
                                    onOctaveChange = onOctaveChange,
                                    onKeyDown = onKeyDown,
                                    onKeyUp = onKeyUp,
                                    onSelectRhythmPack = onSelectRhythmPack
                                )
                            }
                        }
                        "EFEITOS" -> item {
                            StageSectionLabel("04", "FX STUDIO", "Efeitos e equalização")
                            StagePanel {
                                EffectsSection(
                                    delayMix = delayMix,
                                    delayFeedback = delayFeedback,
                                    delayTimeMs = delayTimeMs,
                                    eqLowDb = eqLowDb, eqMidDb = eqMidDb, eqHighDb = eqHighDb,
                                    bpm = preset.bpm,
                                    delaySyncEnabled = preset.delaySyncEnabled,
                                    delayDivision = preset.delayDivision,
                                    reverbMix = reverbMix,
                                    reverbSize = reverbSize,
                                    reverbDamping = reverbDamping,
                                    chorusMix = chorusMix,
                                    chorusRate = chorusRate,
                                    drive = drive,
                                    stereoWidth = stereoWidth,
                                    sceneId = effectSceneId,
                                    onDelayChange = onDelayChange,
                                    onDelayFeedbackChange = onDelayFeedbackChange,
                                    onDelayTimeChange = onDelayTimeChange,
                                    onEqLowChange = onEqLowChange, onEqMidChange = onEqMidChange, onEqHighChange = onEqHighChange,
                                    onDelaySyncChange = onDelaySyncChange,
                                    onDelayDivisionChange = onDelayDivisionChange,
                                    onReverbChange = onReverbChange,
                                    onReverbSizeChange = onReverbSizeChange,
                                    onReverbDampingChange = onReverbDampingChange,
                                    onChorusChange = onChorusChange,
                                    onChorusRateChange = onChorusRateChange,
                                    onDriveChange = onDriveChange,
                                    onStereoWidthChange = onStereoWidthChange,
                                    onApplyScene = onApplyEffectScene
                                )
                            }
                        }
                        else -> item {
                            StageSectionLabel("05", "DRUM PADS", "16 pads em matriz 4 × 4")
                            StagePanel {
                                DrumPadGrid(
                                    pads = preset.pads,
                                    lastTriggeredPad = uiState.lastTriggeredPad,
                                    animatedPadIndex = uiState.animatedPadIndex,
                                    padMidiChannel = padMidiChannel,
                                    padBaseNote = padBaseNote,
                                    padKitId = preset.padKitId,
                                    padPackLabels = preset.padPackSamples.filter { it.kitId == preset.padKitId }.associate { it.padIndex to it.label },
                                    loadedPackSampleCount = preset.padPackSamples.count { it.kitId == preset.padKitId },
                                    onSelectPadKit = onSelectPadKit,
                                    onPadMidiChannelChange = onPadMidiChannelChange,
                                    onPadBaseNoteChange = onPadBaseNoteChange,
                                    onTriggerPad = onTriggerPad,
                                    onReleasePad = onReleasePad,
                                    onUpdatePadSettings = onUpdatePadSettings,
                                    onPickWavForPad = onPickWavForPad,
                                    onImportWavPack = onImportWavPack,
                                    onPadVolumeChange = onPadVolumeChange,
                                    modifier = Modifier.fillMaxWidth().height(600.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun MobileStageTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        color = if (selected) LimeAccent else Color(0xFF18222E),
        contentColor = if (selected) Color(0xFF101720) else SoftGray,
        shape = RoundedCornerShape(11.dp),
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF29394A))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
private fun StageQuickAccessBar(
    presets: List<CompanionPreset>,
    activePresetId: String,
    onSelectPreset: (String) -> Unit,
    onToggleFavorite: () -> Unit
) {
    val favorites = presets.filter { it.isFavorite }
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF111A24), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF29394A), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("SETLISTS", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (favorites.isEmpty()) {
                Text("Favorite presets for one-touch stage changes", color = SoftGray, style = MaterialTheme.typography.labelSmall)
            } else {
                favorites.forEach { favorite ->
                    Surface(
                        onClick = { onSelectPreset(favorite.id) },
                        color = if (favorite.id == activePresetId) LimeAccent else Color(0xFF202D3A),
                        contentColor = if (favorite.id == activePresetId) Color(0xFF101720) else PureWhite,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        androidx.compose.foundation.layout.Column(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            Text(favorite.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(favorite.setlistName.uppercase(), style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        TextButton(onClick = onToggleFavorite, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
            Text(if (presets.firstOrNull { it.id == activePresetId }?.isFavorite == true) "★ SALVO" else "☆ FAVORITAR", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StagePanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .background(Color(0xFF101720), RoundedCornerShape(19.dp))
            .border(1.dp, Color(0xFF29394A), RoundedCornerShape(19.dp))
            .padding(9.dp)
    ) { content() }
}

@Composable
private fun StageSectionLabel(number: String, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier.size(36.dp)
                .background(Color(0xFF202D3A), RoundedCornerShape(11.dp))
                .border(1.dp, LimeAccent.copy(alpha = 0.30f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            val sectionIcon = when (number) {
                "01" -> Icons.Default.Equalizer
                "02", "03" -> Icons.Default.Piano
                else -> Icons.Default.GridView
            }
            Icon(sectionIcon, contentDescription = title, tint = LimeAccent, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(title, color = PureWhite, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, letterSpacing = 0.6.sp)
            Text(subtitle, color = SoftGray, style = MaterialTheme.typography.bodySmall)
        }
        Box(Modifier.width(34.dp).height(2.dp).background(LimeAccent.copy(alpha = 0.75f), RoundedCornerShape(2.dp)))
    }
}

@Composable
private fun StageWelcomeCard(presetName: String, isMidiConnected: Boolean, compact: Boolean = false) {
    if (compact) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(Color(0xFF121B27), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF35465A), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(40.dp).background(LimeAccent, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Piano, contentDescription = "SMK37", tint = Color(0xFF101720), modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("SMK37 PRO", color = LimeAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                Text(presetName, color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val statusColor = if (isMidiConnected) Color(0xFF52D6A0) else Color(0xFFFF718B)
            Row(Modifier.background(statusColor.copy(alpha = 0.10f), RoundedCornerShape(50))
                .border(1.dp, statusColor.copy(alpha = 0.38f), RoundedCornerShape(50))
                .padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(7.dp).background(statusColor, CircleShape))
                Text(if (isMidiConnected) "MIDI OK" else "MIDI OFF", color = statusColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF121B27), RoundedCornerShape(20.dp))
            .border(1.dp, Color(0xFF35465A), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(48.dp)
                .background(LimeAccent, RoundedCornerShape(15.dp))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Piano, contentDescription = "SMK37", tint = Color(0xFF101720), modifier = Modifier.size(26.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("SMK37 PRO  /  PERFORMANCE CONSOLE", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
            Text(presetName, color = PureWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("PRO AUDIO CONTROL SURFACE", color = SoftGray, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.4f.sp)
        }
        val statusColor = if (isMidiConnected) Color(0xFF52D6A0) else Color(0xFFFF718B)
        Row(
            modifier = Modifier
                .background(statusColor.copy(alpha = 0.10f), RoundedCornerShape(50))
                .border(1.dp, statusColor.copy(alpha = 0.38f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(Modifier.size(8.dp).background(statusColor, CircleShape))
            Text(if (isMidiConnected) "MIDI CONNECTED" else "MIDI STANDBY", color = statusColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}
