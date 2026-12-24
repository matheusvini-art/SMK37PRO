package com.smk37.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.smk37.companion.audio.AudioOutputRoute
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.data.LayerFxPreset
import com.smk37.companion.ui.components.DrumPadGrid
import com.smk37.companion.ui.components.DiagnosticsSection
import com.smk37.companion.ui.components.EffectsSection
import com.smk37.companion.ui.components.FaderLayerMixerSection
import com.smk37.companion.ui.components.LayerEffectsSection
import com.smk37.companion.ui.components.GlobalKnobControlSection
import com.smk37.companion.ui.components.PianoKeyboardPreview
import com.smk37.companion.ui.components.PadKitLibrarySection
import com.smk37.companion.ui.components.PerformanceToolsSection
import com.smk37.companion.ui.components.ShowModeSection
import com.smk37.companion.ui.components.StudioPreferencesSection
import com.smk37.companion.ui.components.SongEditorSection
import com.smk37.companion.ui.components.RhythmTrainingSection
import com.smk37.companion.data.StudioPreferences
import com.smk37.companion.ui.components.SynthSection
import com.smk37.companion.ui.theme.CyanAccent
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.MidiOnline
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray
import kotlin.math.roundToInt

@Composable
fun StageScreen(
    uiState: MainUiState,
    onPickSoundFont: () -> Unit,
    onSelectSoundFontPreset: (Int) -> Unit,
    onToggleSoundFontFavorite: (Int) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onOctaveChange: (Int) -> Unit,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
    onTriggerPad: (Int) -> Unit,
    onReleasePad: (Int) -> Unit,
    onUpdatePadSettings: (Int, String, Float, Float, Boolean, LayerFxPreset) -> Unit,
    onPickWavForPad: (Int) -> Unit,
    onImportWavPack: () -> Unit,
    onPadVolumeChange: (Int, Float) -> Unit,
    onLoadOptionalEagleSample: (Int) -> Unit,
    onClearFaderMapping: (Int) -> Unit,
    onClearGlobalControl: (Int) -> Unit,
    onSelectPreset: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onPanicStop: () -> Unit,
    onRestartAudio: () -> Unit,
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
    faderLayerTargets: List<Int>,
    faderBank: Int,
    faderVolumes: List<Float>,
    faderPans: List<Float>,
    faderMutes: List<Boolean>,
    faderSolos: List<Boolean>,
    layerEffects: List<LayerFxPreset>,
    onLayerEffectsChange: (Int, LayerFxPreset) -> Unit,
    onLayerVolumeChange: (Int, Float) -> Unit,
    onLayerPanChange: (Int, Float) -> Unit,
    onLayerMuteChange: (Int, Boolean) -> Unit,
    onLayerSoloChange: (Int, Boolean) -> Unit,
    learningFaderIndex: Int?,
    testingFaderIndex: Int?,
    onLearnFader: (Int) -> Unit,
    onTestFader: (Int) -> Unit,
    onSelectFaderLayer: (Int, Int) -> Unit,
    onSelectFaderBank: (Int) -> Unit,
    onSelectLayerProgram: (Int, Int) -> Unit,
    onSelectLayerOctave: (Int, Int) -> Unit,
    modulationEnabled: Boolean,
    modulationCcNumber: Int,
    modulationValue: Int,
    learningModulation: Boolean,
    onLearnModulation: () -> Unit,
    onModulationEnabledChange: (Boolean) -> Unit,
    patchModeEnabled: Boolean,
    patchTargetLayer: Int,
    lastPatchProgram: Int?,
    onPatchModeEnabledChange: (Boolean) -> Unit,
    onPatchTargetLayerChange: (Int) -> Unit,
    globalMidiBindings: List<String?>,
    learningGlobalControlIndex: Int?,
    onLearnGlobalControl: (Int) -> Unit,
    ambienceEnabled: Boolean,
    onAmbienceEnabledChange: (Boolean) -> Unit,
    onSelectRgbMode: (com.smk37.companion.midi.RgbLightingMode) -> Unit,
    onToggleRgbFavorite: (com.smk37.companion.midi.RgbLightingMode) -> Unit,
    rgbFavoriteModeIds: Set<String>,
    onSelectPadColor: (Int, Color) -> Unit,
    onApplyColorToAll: (Color) -> Unit,
    onPushRgbNow: () -> Unit,
    onStartupSoundEnabledChange: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenStudio: () -> Unit,
    onMovePresetInSetlist: (String, Int) -> Unit,
    onArpeggiatorEnabled: (Boolean) -> Unit,
    onArpeggiatorMode: (String) -> Unit,
    onArpeggiatorDivision: (String) -> Unit,
    onArpeggiatorOctaves: (Int) -> Unit,
    onArpeggiatorSwing: (Int) -> Unit,
    onArpeggiatorHold: (Boolean) -> Unit,
    onClearArpeggiatorHold: () -> Unit,
    onNoteRepeatEnabled: (Boolean) -> Unit,
    onNoteRepeatDivision: (String) -> Unit,
    onScaleEnabled: (Boolean) -> Unit,
    onScaleRoot: (Int) -> Unit,
    onScaleType: (String) -> Unit,
    onChordType: (String) -> Unit,
    onSelectSequencerPattern: (Int) -> Unit,
    onCopySequencerPattern: () -> Unit,
    onToggleSequencerStep: (Int, Int) -> Unit,
    onClearSequencerPattern: () -> Unit,
    onToggleSequencerPlayback: () -> Unit,
    onTestAudioOutput: () -> Unit,
    audioOutputRoutes: List<AudioOutputRoute>,
    selectedAudioRouteId: Int?,
    audioRouteStatus: String,
    onSelectAudioRoute: (Int?) -> Unit,
    onTestLedOutput: () -> Unit,
    onExportDiagnostics: () -> Unit,
    isMidiRecording: Boolean,
    midiRecordedEventCount: Int,
    onToggleMidiRecording: () -> Unit,
    onExportMidiRecording: () -> Unit,
    studioPreferences: StudioPreferences,
    onStudioPreferencesChange: (StudioPreferences) -> Unit,
    onUpdateSongPreset: (CompanionPreset) -> Unit,
    onRegisterRhythmTap: () -> Unit,
    onUndoPreset: () -> Unit,
    onRedoPreset: () -> Unit,
    modifier: Modifier = Modifier,
    section: WorkspaceSection = WorkspaceSection.TOCAR,
    onNavigate: (WorkspaceSection) -> Unit = {}
) {
    val preset = uiState.activePreset
    var stageWorkspaceTab by rememberSaveable { mutableIntStateOf(0) }
    var effectsWorkspaceTab by rememberSaveable { mutableIntStateOf(0) }
    var padWorkspaceTab by rememberSaveable { mutableIntStateOf(0) }
    var systemWorkspaceTab by rememberSaveable { mutableIntStateOf(0) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val phone = maxWidth < 600.dp
        val tabletPortrait = maxWidth >= 600.dp && maxWidth < 900.dp && maxHeight > maxWidth
        val landscapeLayout = maxWidth > maxHeight
        val horizontalInset = when {
            phone -> 12.dp
            tabletPortrait -> 18.dp
            else -> 24.dp
        }
        val contentWidth = when {
            phone -> maxWidth
            tabletPortrait -> 860.dp
            else -> 1280.dp
        }
        val padHeight = when {
            phone -> (maxHeight * 0.48f).coerceIn(250.dp, 420.dp)
            tabletPortrait -> (maxHeight * 0.46f).coerceIn(320.dp, 500.dp)
            else -> (maxHeight * 0.54f).coerceIn(300.dp, 560.dp)
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = horizontalInset, vertical = if (phone) 8.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (phone) 10.dp else 16.dp)
        ) {
            ScreenHeading(section = section, phone = phone)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().widthIn(max = contentWidth).align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(if (phone) 12.dp else 18.dp)
            ) {
                when (section) {
                    WorkspaceSection.TOCAR -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                SectionIntro(
                                    "CENTRAL DE PERFORMANCE",
                                    "Acesse a apresentação ou abra as ferramentas avançadas sem misturar os controles."
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (if (studioPreferences.interfaceMode == "ADVANCED") listOf("APRESENTAÇÃO", "FERRAMENTAS") else listOf("APRESENTAÇÃO")).forEachIndexed { index, label ->
                                        val active = stageWorkspaceTab == index
                                        Surface(
                                            onClick = { stageWorkspaceTab = index },
                                            color = if (active) LimeAccent.copy(alpha = 0.14f) else GraphiteSurface,
                                            contentColor = if (active) LimeAccent else SoftGray,
                                            shape = RoundedCornerShape(12.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                if (active) 1.5.dp else 1.dp,
                                                if (active) LimeAccent else GraphiteBorder
                                            )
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
                        }
                        if (stageWorkspaceTab == 0 || studioPreferences.interfaceMode == "SIMPLE") {
                            item {
                                ShowModeSection(
                                    presets = uiState.presets,
                                    activePresetId = uiState.activePresetId,
                                    onSelectPreset = onSelectPreset,
                                    onMovePreset = onMovePresetInSetlist
                                )
                            }
                            item {
                                PerformanceHome(
                                    uiState = uiState,
                                    onKeyDown = onKeyDown,
                                    onKeyUp = onKeyUp,
                                    onBpmChange = onBpmChange,
                                    onMasterVolumeChange = onMasterVolumeChange,
                                    onPanicStop = onPanicStop,
                                    onRestartAudio = onRestartAudio,
                                    onNavigate = onNavigate,
                                    onOpenStudio = onOpenStudio,
                                    phone = phone
                                )
                            }
                        } else {
                            item {
                                SectionIntro(
                                    "FERRAMENTAS MUSICAIS",
                                    "Arpejador, repetição de notas, escala, acordes e sequenciador."
                                )
                                PerformanceToolsSection(
                                    preset = preset,
                                    bpm = preset.bpm,
                                    onBpmChange = onBpmChange,
                                    sequencerPlaying = uiState.sequencerPlaying,
                                    sequencerStep = uiState.sequencerStep,
                                    onArpeggiatorEnabled = onArpeggiatorEnabled,
                                    onArpeggiatorMode = onArpeggiatorMode,
                                    onArpeggiatorDivision = onArpeggiatorDivision,
                                    onArpeggiatorOctaves = onArpeggiatorOctaves,
                                    onArpeggiatorSwing = onArpeggiatorSwing,
                                    onArpeggiatorHold = onArpeggiatorHold,
                                    onClearArpeggiatorHold = onClearArpeggiatorHold,
                                    onNoteRepeatEnabled = onNoteRepeatEnabled,
                                    onNoteRepeatDivision = onNoteRepeatDivision,
                                    onScaleEnabled = onScaleEnabled,
                                    onScaleRoot = onScaleRoot,
                                    onScaleType = onScaleType,
                                    onChordType = onChordType,
                                    onSelectSequencerPattern = onSelectSequencerPattern,
                                    onCopySequencerPattern = onCopySequencerPattern,
                                    onToggleSequencerStep = onToggleSequencerStep,
                                    onClearSequencerPattern = onClearSequencerPattern,
                                    onToggleSequencerPlayback = onToggleSequencerPlayback
                                )
                            }
                            item { SongEditorSection(preset = preset, onChange = onUpdateSongPreset, canUndo = uiState.canUndoPreset, canRedo = uiState.canRedoPreset, onUndo = onUndoPreset, onRedo = onRedoPreset) }
                            item {
                                RhythmTrainingSection(
                                    bpm = preset.bpm,
                                    tapCount = uiState.rhythmTapCount,
                                    accuracyPercent = uiState.rhythmAccuracyPercent,
                                    averageErrorMs = uiState.rhythmAverageErrorMs,
                                    onTap = onRegisterRhythmTap
                                )
                            }
                        }
                    }
                    WorkspaceSection.SONS -> {
                        item {
                            SynthSection(
                                preset = preset,
                                soundFontPresets = uiState.soundFontPresets,
                                activeNotes = uiState.activeNotes,
                                onPickSoundFont = onPickSoundFont,
                                onSelectSoundFontPreset = onSelectSoundFontPreset,
                                onToggleFavorite = onToggleSoundFontFavorite,
                                onOctaveChange = onOctaveChange,
                                onKeyDown = onKeyDown,
                                onKeyUp = onKeyUp,
                                onSelectRhythmPack = onSelectRhythmPack
                            )
                        }
                    }
                    WorkspaceSection.PADS -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                SectionIntro(
                                    "PAD STATION",
                                    "Escolha entre tocar na matriz 4×4 ou administrar kits e samples personalizados."
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf("MATRIZ DE PERFORMANCE", "KITS E SAMPLES").forEachIndexed { index, label ->
                                        val active = padWorkspaceTab == index
                                        Surface(
                                            onClick = { padWorkspaceTab = index },
                                            color = if (active) LimeAccent.copy(alpha = 0.14f) else GraphiteSurface,
                                            contentColor = if (active) LimeAccent else SoftGray,
                                            shape = RoundedCornerShape(12.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                if (active) 1.5.dp else 1.dp,
                                                if (active) LimeAccent else GraphiteBorder
                                            )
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
                                if (padWorkspaceTab == 0) {
                                    SectionIntro("16 PADS FÍSICOS", "Toque nos pads da tela ou no controlador. A resposta visual acompanha os disparos recebidos.")
                                        DrumPadGrid(
                                            landscapeLayout = landscapeLayout,
                                            showKitManagement = false,
                                            showPadEditor = true,
                                            pads = preset.pads,
                                            lastTriggeredPad = uiState.lastTriggeredPad,
                                            activePadFlashes = uiState.activePadFlashes,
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
                                            modifier = Modifier.fillMaxWidth().height(padHeight).padding(10.dp)
                                        )
                                } else {
                                    SectionIntro("BIBLIOTECA DE KITS", "Selecione um kit, importe packs WAV e personalize os sons atribuídos aos pads.")
                                    PadKitLibrarySection(
                                        selectedKitId = preset.padKitId,
                                        loadedSampleCount = preset.padPackSamples.count { it.kitId == preset.padKitId },
                                        onSelectKit = onSelectPadKit,
                                        onImportPack = onImportWavPack,
                                        onImportPad = onPickWavForPad,
                                        onLoadOptionalEagle = onLoadOptionalEagleSample
                                    )
                                }
                            }
                        }
                    }
                    WorkspaceSection.MIXER_E_FX -> {
                        item {
                            SectionIntro(
                                "MIXER DE CAMADAS",
                                "Controle seus oito instrumentos, alterne os bancos físicos e ajuste cada parte da performance."
                            )
                            FaderLayerMixerSection(
                                ccNumbers = faderCcNumbers,
                                isMidiConnected = uiState.isMidiConnected,
                                faderLayerTargets = faderLayerTargets,
                                selectedBank = faderBank,
                                onSelectBank = onSelectFaderBank,
                                volumes = faderVolumes,
                                pans = faderPans,
                                mutes = faderMutes,
                                solos = faderSolos,
                                onLayerVolumeChange = onLayerVolumeChange,
                                onLayerPanChange = onLayerPanChange,
                                onLayerMuteChange = onLayerMuteChange,
                                onLayerSoloChange = onLayerSoloChange,
                                programs = preset.layerPrograms,
                                octaveShifts = preset.layerOctaves,
                                learningIndex = learningFaderIndex,
                                testingIndex = testingFaderIndex,
                                onLearn = onLearnFader,
                                onTest = onTestFader,
                                onClearMapping = onClearFaderMapping,
                                onSelectFaderLayer = onSelectFaderLayer,
                                onSelectProgram = onSelectLayerProgram,
                                onSelectOctave = onSelectLayerOctave,
                                modulationEnabled = modulationEnabled,
                                modulationCcNumber = modulationCcNumber,
                                modulationValue = modulationValue,
                                learningModulation = learningModulation,
                                onLearnModulation = onLearnModulation,
                                onModulationEnabledChange = onModulationEnabledChange,
                                patchModeEnabled = patchModeEnabled,
                                patchTargetLayer = patchTargetLayer,
                                lastPatchProgram = lastPatchProgram,
                                onPatchModeEnabledChange = onPatchModeEnabledChange,
                                onPatchTargetLayerChange = onPatchTargetLayerChange,
                                showControllerSections = false
                            )
                        }
                    }
                    WorkspaceSection.EFEITOS -> {
                        item {
                            SectionIntro(
                                "CENTRAL DE EFEITOS",
                                "Configure efeitos por instrumento ou o processamento master sem misturar com o mixer."
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf("FX POR CAMADA", "FX MASTER").forEachIndexed { index, label ->
                                    FilterChip(
                                        selected = effectsWorkspaceTab == index,
                                        onClick = { effectsWorkspaceTab = index },
                                        label = { Text(label, maxLines = 1) }
                                    )
                                }
                            }
                        }
                        when (effectsWorkspaceTab) {
                            0 -> item {
                                SectionIntro(
                                    "FX POR INSTRUMENTO",
                                    "Cada timbre tem seus próprios efeitos, independentes e salvos no preset."
                                )
                                LayerEffectsSection(
                                    effects = layerEffects,
                                    onChange = onLayerEffectsChange
                                )
                            }
                            else -> item {
                                SectionIntro(
                                    "EFEITOS MASTER",
                                    "Processamento global aplicado à soma final dos instrumentos e pads."
                                )
                                EffectsSection(
                                    delayMix = delayMix, delayFeedback = delayFeedback, delayTimeMs = delayTimeMs,
                                    eqLowDb = eqLowDb, eqMidDb = eqMidDb, eqHighDb = eqHighDb,
                                    bpm = preset.bpm, delaySyncEnabled = preset.delaySyncEnabled, delayDivision = preset.delayDivision,
                                    reverbMix = reverbMix, reverbSize = reverbSize, reverbDamping = reverbDamping,
                                    chorusMix = chorusMix, chorusRate = chorusRate, drive = drive, stereoWidth = stereoWidth,
                                    sceneId = effectSceneId,
                                    onDelayChange = onDelayChange, onDelayFeedbackChange = onDelayFeedbackChange,
                                    onDelayTimeChange = onDelayTimeChange, onEqLowChange = onEqLowChange,
                                    onEqMidChange = onEqMidChange, onEqHighChange = onEqHighChange,
                                    onDelaySyncChange = onDelaySyncChange, onDelayDivisionChange = onDelayDivisionChange,
                                    onReverbChange = onReverbChange, onReverbSizeChange = onReverbSizeChange,
                                    onReverbDampingChange = onReverbDampingChange, onChorusChange = onChorusChange,
                                    onChorusRateChange = onChorusRateChange, onDriveChange = onDriveChange,
                                    onStereoWidthChange = onStereoWidthChange, onApplyScene = onApplyEffectScene
                                )
                            }
                        }
                    }
                    WorkspaceSection.RGB -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                SectionIntro(
                                    "ILUMINAÇÃO RGB",
                                    "Pré-visualize animações, personalize as cores dos 16 pads e envie a configuração ao teclado."
                                )
                                RgbControlScreen(
                                    uiState = uiState,
                                    onSelectMode = onSelectRgbMode,
                                    favoriteModeIds = rgbFavoriteModeIds,
                                    onToggleFavorite = onToggleRgbFavorite,
                                    onBpmChange = onBpmChange,
                                    onSelectPadColor = onSelectPadColor,
                                    onApplyColorToAll = onApplyColorToAll,
                                    onPushRgbNow = onPushRgbNow,
                                    onStartupSoundEnabledChange = onStartupSoundEnabledChange,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 520.dp, max = 880.dp)
                                )
                            }
                        }
                    }
                    WorkspaceSection.AJUSTES -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                SectionIntro("CENTRAL DO SISTEMA", "Configurações organizadas por função. Cada área abre somente os controles relacionados.")
                                SystemSettingsTabs(selected = systemWorkspaceTab, onSelect = { systemWorkspaceTab = it }, compact = phone)
                                when (systemWorkspaceTab) {
                                    0 -> {
                                        SectionIntro("CONEXÃO E ÁUDIO", "Estado do MIDI, motor de áudio, saída física e ferramentas de diagnóstico.")
                                        DiagnosticsSection(
                                            uiState = uiState,
                                            onTestAudio = onTestAudioOutput,
                                            onTestLed = onTestLedOutput,
                                            onTestFader = onTestFader,
                                            audioOutputRoutes = audioOutputRoutes,
                                            selectedAudioRouteId = selectedAudioRouteId,
                                            audioRouteStatus = audioRouteStatus,
                                            onSelectAudioRoute = onSelectAudioRoute,
                                            onExportReport = onExportDiagnostics,
                                            isMidiRecording = isMidiRecording,
                                            midiRecordedEventCount = midiRecordedEventCount,
                                            onToggleMidiRecording = onToggleMidiRecording,
                                            onExportMidiRecording = onExportMidiRecording
                                        )
                                    }
                                    1 -> {
                                        SectionIntro("CONTROLADORES MIDI", "Vincule faders e knobs, configure a roda de modulação e o roteamento dos pads.")
                                        FaderLayerMixerSection(
                                            ccNumbers = faderCcNumbers,
                                            isMidiConnected = uiState.isMidiConnected,
                                            faderLayerTargets = faderLayerTargets,
                                            selectedBank = faderBank,
                                            onSelectBank = onSelectFaderBank,
                                            volumes = faderVolumes,
                                            pans = faderPans,
                                            mutes = faderMutes,
                                            solos = faderSolos,
                                            onLayerVolumeChange = onLayerVolumeChange,
                                            onLayerPanChange = onLayerPanChange,
                                            onLayerMuteChange = onLayerMuteChange,
                                            onLayerSoloChange = onLayerSoloChange,
                                            programs = preset.layerPrograms,
                                            octaveShifts = preset.layerOctaves,
                                            learningIndex = learningFaderIndex,
                                            testingIndex = testingFaderIndex,
                                            onLearn = onLearnFader,
                                            onTest = onTestFader,
                                            onClearMapping = onClearFaderMapping,
                                            onSelectFaderLayer = onSelectFaderLayer,
                                            onSelectProgram = onSelectLayerProgram,
                                            onSelectOctave = onSelectLayerOctave,
                                            modulationEnabled = modulationEnabled,
                                            modulationCcNumber = modulationCcNumber,
                                            modulationValue = modulationValue,
                                            learningModulation = learningModulation,
                                            onLearnModulation = onLearnModulation,
                                            onModulationEnabledChange = onModulationEnabledChange,
                                            patchModeEnabled = patchModeEnabled,
                                            patchTargetLayer = patchTargetLayer,
                                            lastPatchProgram = lastPatchProgram,
                                            onPatchModeEnabledChange = onPatchModeEnabledChange,
                                            onPatchTargetLayerChange = onPatchTargetLayerChange,
                                            settingsOnly = true,
                                            showControllerSections = true
                                        )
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
                                        PadRoutingSettings(
                                            channel = padMidiChannel,
                                            baseNote = padBaseNote,
                                            onChannelChange = onPadMidiChannelChange,
                                            onBaseNoteChange = onPadBaseNoteChange
                                        )
                                    }
                                    2 -> {
                                        SectionIntro("DADOS E LICENÇAS", "Proteja suas cenas, restaure configurações e consulte os créditos dos recursos incluídos.")
                                        PresetBackupSection(onExport = onExportBackup, onImport = onImportBackup)
                                        LicenseInfoSection()
                                    }
                                    else -> {
                                        SectionIntro("PREFERÊNCIAS DO ESTÚDIO", "Ajuste controles de performance, prepare o palco e confira a ajuda disponível sem internet.")
                                        StudioPreferencesSection(preferences = studioPreferences, onChange = onStudioPreferencesChange)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemSettingsTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    compact: Boolean
) {
    val labels = listOf("Áudio", "MIDI", "Dados", "Estúdio")
    val details = listOf("Conexão e diagnóstico", "Faders, knobs e pads", "Backup e licenças", "Preferências e checklist")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.indices.forEach { index ->
            SystemSettingsTab(
                index = index,
                title = labels[index],
                description = details[index],
                selected = selected == index,
                compact = compact,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(index) }
            )
        }
    }
}

@Composable
private fun SystemSettingsTab(
    index: Int,
    title: String,
    description: String,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (compact) 68.dp else 84.dp),
        color = if (selected) LimeAccent.copy(alpha = 0.14f) else GraphiteCard,
        contentColor = PureWhite,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) LimeAccent else GraphiteBorder
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text("0${index + 1}  /  ${title.uppercase()}", color = if (selected) LimeAccent else SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
            if (!compact) Text(description, color = if (selected) PureWhite else SoftGray, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PadRoutingSettings(
    channel: Int,
    baseNote: Int,
    onChannelChange: (Int) -> Unit,
    onBaseNoteChange: (Int) -> Unit
) {
    var channelMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var noteMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Surface(color = GraphiteCard, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ROTEAMENTO DOS PADS", color = PureWhite, fontWeight = FontWeight.Bold)
            Text("Canal e nota-base enviados pelo teclado controlador.", color = SoftGray, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    Button(onClick = { channelMenu = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Canal MIDI $channel") }
                    androidx.compose.material3.DropdownMenu(expanded = channelMenu, onDismissRequest = { channelMenu = false }) {
                        (1..16).forEach { value -> androidx.compose.material3.DropdownMenuItem(text = { Text("Canal $value") }, onClick = { channelMenu = false; onChannelChange(value) }) }
                    }
                }
                Box {
                    Button(onClick = { noteMenu = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Nota base $baseNote") }
                    androidx.compose.material3.DropdownMenu(expanded = noteMenu, onDismissRequest = { noteMenu = false }) {
                        (0..112).forEach { value -> androidx.compose.material3.DropdownMenuItem(text = { Text("Nota $value") }, onClick = { noteMenu = false; onBaseNoteChange(value) }) }
                    }
                }
            }
        }
    }
}


@Composable
private fun PresetBackupSection(onExport: () -> Unit, onImport: () -> Unit) {
    Surface(color = GraphiteCard, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("BACKUP DE PRESETS", color = LimeAccent, fontWeight = FontWeight.Bold)
            Text("Guarda presets, mapeamentos e configurações. O arquivo não inclui os WAVs e SoundFonts externos: mantenha esses arquivos e suas permissões originais.", color = SoftGray, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onExport, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Exportar") }
                androidx.compose.material3.OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Importar") }
            }
        }
    }
}

@Composable
private fun LicenseInfoSection() {
    var showLicenses by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Surface(color = GraphiteCard, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("LICENÇAS", color = LimeAccent, fontWeight = FontWeight.Bold)
            Text("Consulte as atribuições e os termos dos bancos de sons distribuídos com o aplicativo.", color = SoftGray, style = MaterialTheme.typography.bodySmall)
            androidx.compose.material3.OutlinedButton(
                onClick = { showLicenses = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Ver licenças e créditos") }
        }
    }
    if (showLicenses) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Licenças e créditos") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("GeneralUser GS", fontWeight = FontWeight.Bold, color = LimeAccent)
                    Text("SoundFont de S. Christian Collins. Os termos de uso e a licença acompanham o arquivo GeneralUser-GS.sf2 distribuído no aplicativo.", style = MaterialTheme.typography.bodySmall)
                    Text("Kits de bateria", fontWeight = FontWeight.Bold, color = LimeAccent)
                    Text("Os kits marcados como CC0 são identificados nos arquivos SOURCES.txt de cada pacote, com os dados de origem disponíveis no próprio app.", style = MaterialTheme.typography.bodySmall)
                    Text("Sample opcional de águia", fontWeight = FontWeight.Bold, color = LimeAccent)
                    Text("Golden eagle.ogg — autor Bubulcus — Creative Commons Attribution 3.0 (CC BY 3.0). Atribuição: https://commons.wikimedia.org/wiki/File:Golden_eagle.ogg. O áudio convertido em WAV é opcional e não integra o kit principal.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showLicenses = false }) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun ScreenHeading(section: WorkspaceSection, phone: Boolean) {
    val title = when (section) {
        WorkspaceSection.TOCAR -> "Palco"
        WorkspaceSection.SONS -> "Biblioteca de timbres"
        WorkspaceSection.PADS -> "Drum Pads"
        WorkspaceSection.MIXER_E_FX -> "Mixer de camadas"
        WorkspaceSection.EFEITOS -> "Central de efeitos"
        WorkspaceSection.RGB -> "Iluminação RGB"
        WorkspaceSection.AJUSTES -> "Sistema"
    }
    val subtitle = when (section) {
        WorkspaceSection.TOCAR -> "Performance, cenas e ferramentas musicais."
        WorkspaceSection.SONS -> "Instrumentos, categorias e bancos de som."
        WorkspaceSection.PADS -> "Matriz de 16 pads, kits e samples."
        WorkspaceSection.MIXER_E_FX -> "Oito camadas e os quatro faders físicos."
        WorkspaceSection.EFEITOS -> "Processamento independente por instrumento."
        WorkspaceSection.RGB -> "Animações, cores e resposta dos 16 LEDs físicos."
        WorkspaceSection.AJUSTES -> "Conexão, controladores, backup e licenças."
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = if (phone) 2.dp else 6.dp, bottom = 4.dp),
        color = GraphiteCard,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (phone) 15.dp else 20.dp, vertical = if (phone) 13.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("STUDIO  /  " + section.label.uppercase(), color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Text(title, color = PureWhite, style = if (phone) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = SoftGray, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(color = LimeAccent.copy(alpha = 0.13f), shape = RoundedCornerShape(15.dp)) {
                Icon(section.icon, contentDescription = section.label, tint = LimeAccent, modifier = Modifier.padding(if (phone) 11.dp else 14.dp).size(if (phone) 23.dp else 27.dp))
            }
        }
    }
}

private fun studioTitleCase(value: String): String = value.lowercase().split(" ").joinToString(" ") { word ->
    when (word) {
        "fx" -> "FX"
        "midi" -> "MIDI"
        "rgb" -> "RGB"
        "sf2" -> "SF2"
        else -> word.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun SectionIntro(title: String, description: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(22.dp).height(3.dp).background(LimeAccent, RoundedCornerShape(99.dp)))
            Text("MÓDULO", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        }
        Text(studioTitleCase(title), color = PureWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(description, color = SoftGray, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PerformanceHome(
    uiState: MainUiState,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
    onBpmChange: (Int) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onPanicStop: () -> Unit,
    onRestartAudio: () -> Unit,
    onNavigate: (WorkspaceSection) -> Unit,
    onOpenStudio: () -> Unit,
    phone: Boolean
) {
    val preset = uiState.activePreset
    val selectedTimbre = uiState.soundFontPresets.getOrNull(preset.soundFontPresetIndex) ?: "Nenhum timbre selecionado"
    val displayTimbre = selectedTimbre.substringAfter(':', selectedTimbre).trim()
    Column(verticalArrangement = Arrangement.spacedBy(if (phone) 13.dp else 17.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = GraphiteCard,
            shape = RoundedCornerShape(25.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)
        ) {
            Column(modifier = Modifier.padding(if (phone) 17.dp else 23.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("CENA DE PERFORMANCE", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.25.sp)
                    Spacer(Modifier.weight(1f))
                    Surface(
                        color = if (uiState.audioEngineRunning) MidiOnline.copy(alpha = 0.13f) else GraphiteSurface,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            if (uiState.audioEngineRunning) "ÁUDIO PRONTO" else "INICIANDO",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            color = if (uiState.audioEngineRunning) MidiOnline else SoftGray,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("INSTRUMENTO PRINCIPAL", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(displayTimbre, color = PureWhite, style = if (phone) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(preset.name + "  ·  " + preset.soundFontLabel, color = SoftGray, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    HomeMetric("08", "CAMADAS", Modifier.weight(1f))
                    HomeMetric("16", "DRUM PADS", Modifier.weight(1f))
                    HomeMetric(if (uiState.isMidiConnected) "ONLINE" else "OFFLINE", "MIDI", Modifier.weight(1f))
                }
                Surface(color = GraphiteSurface, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        "ACORDE DETECTADO · ${uiState.detectedChordLabel ?: "—"}",
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        color = if (uiState.detectedChordLabel != null) LimeAccent else SoftGray,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ACESSO RÁPIDO", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                HomeAction("Timbres", "Biblioteca de sons", Icons.Default.Piano, Modifier.weight(1f)) { onNavigate(WorkspaceSection.SONS) }
                HomeAction("Drum Pads", "Kits e samples", Icons.Default.GridView, Modifier.weight(1f)) { onNavigate(WorkspaceSection.PADS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                HomeAction("Mixer", "Oito camadas", Icons.Default.Tune, Modifier.weight(1f)) { onNavigate(WorkspaceSection.MIXER_E_FX) }
                HomeAction("Efeitos", "FX por camada e master", Icons.Default.GraphicEq, Modifier.weight(1f)) { onNavigate(WorkspaceSection.EFEITOS) }
            }
        }

        Surface(color = GraphiteCard, shape = RoundedCornerShape(22.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
            Column(Modifier.fillMaxWidth().padding(if (phone) 15.dp else 19.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { onMasterVolumeChange(0.8f) })
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("SAÍDA PRINCIPAL", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("Volume master", color = PureWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text((preset.masterVolume * 100).roundToInt().toString() + "%", color = LimeAccent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Slider(value = preset.masterVolume.coerceIn(0f, 1.5f), onValueChange = onMasterVolumeChange, valueRange = 0f..1.5f)
                Button(
                    onClick = onOpenStudio,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LimeAccent, contentColor = LimeDarkText),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text("GRAVAR VÍDEO + ÁUDIO INTERNO", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        PerformanceTransport(
            bpm = preset.bpm,
            audioRunning = uiState.audioEngineRunning,
            onBpmChange = onBpmChange,
            onPanicStop = onPanicStop,
            onRestartAudio = onRestartAudio
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)
        ) {
            Column(modifier = Modifier.padding(if (phone) 13.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("TECLADO VIRTUAL", color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Teste o timbre selecionado", color = SoftGray, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("37 TECLAS", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                PianoKeyboardPreview(
                    baseMidiNote = 48 + (preset.octaveShift * 12),
                    activeNotes = uiState.activeNotes,
                    onKeyDown = onKeyDown,
                    onKeyUp = onKeyUp
                )
            }
        }
    }
}

@Composable
private fun HomeMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = GraphiteSurface, shape = RoundedCornerShape(13.dp)) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, color = LimeAccent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PerformanceTransport(
    bpm: Int,
    audioRunning: Boolean,
    onBpmChange: (Int) -> Unit,
    onPanicStop: () -> Unit,
    onRestartAudio: () -> Unit
) {
    Surface(color = GraphiteSurface, shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("TEMPO", color = SoftGray, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(bpm.toString() + " BPM", color = PureWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Button(onClick = { onBpmChange((bpm - 1).coerceAtLeast(40)) }, colors = ButtonDefaults.buttonColors(containerColor = GraphiteCard, contentColor = PureWhite), shape = RoundedCornerShape(11.dp), contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)) { Text("−", style = MaterialTheme.typography.titleMedium) }
            Button(onClick = { onBpmChange((bpm + 1).coerceAtMost(240)) }, colors = ButtonDefaults.buttonColors(containerColor = GraphiteCard, contentColor = PureWhite), shape = RoundedCornerShape(11.dp), contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)) { Text("+", style = MaterialTheme.typography.titleMedium) }
            Button(onClick = onPanicStop, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF743744), contentColor = PureWhite), shape = RoundedCornerShape(11.dp), contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp)) { Text("STOP", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
            Button(onClick = onRestartAudio, colors = ButtonDefaults.buttonColors(containerColor = GraphiteCard, contentColor = if (audioRunning) MidiOnline else LimeAccent), shape = RoundedCornerShape(11.dp), contentPadding = PaddingValues(horizontal = 9.dp, vertical = 9.dp)) { Text("ÁUDIO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun HomeAction(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.heightIn(min = 104.dp).clickable(onClick = onClick),
        color = GraphiteCard,
        shape = RoundedCornerShape(19.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = LimeAccent.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp)) {
                    Icon(icon, contentDescription = null, tint = LimeAccent, modifier = Modifier.padding(9.dp).size(21.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("↗", color = SoftGray, style = MaterialTheme.typography.titleMedium)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = PureWhite, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = SoftGray, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
