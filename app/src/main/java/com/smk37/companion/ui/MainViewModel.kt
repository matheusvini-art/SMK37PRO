package com.smk37.companion.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smk37.companion.audio.SharedAudioEngine
import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.data.DrumKitCatalog
import com.smk37.companion.data.PadConfig
import com.smk37.companion.data.PadPackSample
import com.smk37.companion.data.PerformanceLayerCatalog
import com.smk37.companion.data.PresetDataStore
import com.smk37.companion.data.FaderLayerAssignments
import com.smk37.companion.data.LayerMixerRules
import com.smk37.companion.data.LayerFxPreset
import com.smk37.companion.data.StudioPreferences
import com.smk37.companion.data.FaderCurve
import com.smk37.companion.data.PedalAction
import com.smk37.companion.data.StudioFeatureLogic
import com.smk37.companion.data.SongPart
import com.smk37.companion.midi.MidiController
import com.smk37.companion.midi.MidiControlBinding
import com.smk37.companion.midi.MidiDeviceUi
import com.smk37.companion.midi.MidiEvent
import com.smk37.companion.midi.MidiPerformanceRouting
import com.smk37.companion.midi.RgbLightingMode
import com.smk37.companion.midi.Smk37RgbProtocol
import com.smk37.companion.performance.PerformanceNoteProcessor
import com.smk37.companion.recording.MidiTakeRecorder
import com.smk37.companion.recording.StandardMidiFileEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlin.random.Random

enum class CompanionRoute {
    STAGE,
    RGB_CONTROL
}

data class MainUiState(
    val route: CompanionRoute = CompanionRoute.STAGE,
    val presets: List<CompanionPreset> = emptyList(),
    val activePresetId: String = "default-1",
    val soundFontPresets: List<String> = emptyList(),
    val activeNotes: Set<Int> = emptySet(),
    val lastTriggeredPad: Int? = null,
    val activePadFlashes: Set<Int> = emptySet(),
    val animatedPadIndex: Int? = null,
    val startupSoundEnabled: Boolean = false,
    val startupSoundPreferenceLoaded: Boolean = false,
    val isMidiConnected: Boolean = false,
    val isMidiConnecting: Boolean = false,
    val midiConnectionStatus: String = "Desconectado",
    val usbMidiEnabled: Boolean = false,
    val usbMidiPreferenceLoaded: Boolean = false,
    val connectedDeviceName: String? = null,
    val midiDevices: List<MidiDeviceUi> = emptyList(),
    val audioEngineRunning: Boolean = false,
    val delayMix: Float = 0.0f,
    val delayFeedback: Float = 0.28f,
    val delayTimeMs: Int = 360,
    val reverbMix: Float = 0.0f,
    val reverbSize: Float = 0.55f,
    val reverbDamping: Float = 0.45f,
    val chorusMix: Float = 0.0f,
    val chorusRate: Float = 0.65f,
    val drive: Float = 0.0f,
    val stereoWidth: Float = 1.0f,
    val effectSceneId: String = "clean",
    val statusMessage: String? = null,
    val padMidiChannel: Int = 10,
    val padBaseNote: Int = 36,
    val faderCcNumbers: List<Int?> = listOf(null, null, null, null),
    val faderLayerTargets: List<Int> = listOf(0, 1, 2, 3),
    val faderBank: Int = 0,
    val faderVolumes: List<Float> = listOf(0.85f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    val faderPans: List<Float> = List(8) { 0.5f },
    val faderMutes: List<Boolean> = List(8) { false },
    val faderSolos: List<Boolean> = List(8) { false },
    val learningFaderIndex: Int? = null,
    val testingFaderIndex: Int? = null,
    val globalMidiBindings: List<String?> = List(8) { null },
    val lastMidiInputMessage: String = "Nenhuma mensagem MIDI recebida ainda",
    val learningGlobalControlIndex: Int? = null,
    val ambienceEnabled: Boolean = true,
    val modulationEnabled: Boolean = true,
    val modulationCcNumber: Int = 1,
    val modulationValue: Int = 0,
    val learningModulation: Boolean = false,
    val patchModeEnabled: Boolean = true,
    val patchTargetLayer: Int = 0,
    val lastPatchProgram: Int? = null,
    val rgbPreviewFrames: List<Set<Int>> = emptyList(),
    val rgbPreviewColorFrames: List<Map<Int, Long>> = emptyList(),
    val rgbFavoriteModeIds: Set<String> = emptySet(),
    val onboardingComplete: Boolean = false,
    val sequencerPlaying: Boolean = false,
    val sequencerStep: Int = -1,
    val midiEventLog: List<String> = emptyList(),
    val isMidiRecording: Boolean = false,
    val midiRecordedEventCount: Int = 0,
    val studioPreferences: StudioPreferences = StudioPreferences(),
    val detectedChordLabel: String? = null,
    val rhythmTapCount: Int = 0,
    val rhythmAccuracyPercent: Int? = null,
    val rhythmAverageErrorMs: Long? = null,
    val canUndoPreset: Boolean = false,
    val canRedoPreset: Boolean = false
) {
    val activePreset: CompanionPreset
        get() = presets.firstOrNull { it.id == activePresetId }
            ?: presets.firstOrNull()
            ?: CompanionPreset(id = "default-1", name = "Padrão de palco")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private data class HeldPerformanceNote(val channel: Int, val note: Int, val velocity: Int)
    private val heldPerformanceNotes = linkedMapOf<Pair<Int, Int>, HeldPerformanceNote>()
    private val performanceNotesLock = Any()
    private val chordNotesByInput = mutableMapOf<Pair<Int, Int>, List<Int>>()
    @Volatile private var activeArpeggioNote: HeldPerformanceNote? = null
    private var appArpeggiatorJob: Job? = null
    private var sequencerJob: Job? = null

    private val midiTakeRecorder = MidiTakeRecorder()
    private var midiTakeBpm: Int = 120
    private val dataStore = PresetDataStore(application)
    private val audioEngine = SharedAudioEngine.instance
    private val midiController: MidiController

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val padFlashJobs = mutableMapOf<Int, Job>()
    private val heldPadFlashes = mutableSetOf<Int>()
    private val loopingPadFlashes = mutableSetOf<Int>()
    private val physicalPadFlashJobs = mutableMapOf<Int, Job>()
    private val heldPhysicalPadFlashes = mutableSetOf<Int>()
    private var masterMidiPersistJob: Job? = null
    private var studioPreferencesPersistJob: Job? = null
    private var songMetadataPersistJob: Job? = null
    private val rhythmTapTimes = mutableListOf<Long>()
    private val presetHistoryLock = Any()
    private val presetUndo = ArrayDeque<CompanionPreset>()
    private val presetRedo = ArrayDeque<CompanionPreset>()
    private var lastPresetHistoryAt = 0L
    private var restoringPresetHistory = false
    private var layerMixPersistJob: Job? = null
    private var effectPersistJob: Job? = null
    private var sceneTransitionJob: Job? = null
    private var lastAudibleScenePreset: CompanionPreset? = null
    private var padKitLoadJob: Job? = null
    private var padKitLoadKey: String? = null
    private var padKitLoadedKey: String? = null
    private var startupRgbJob: Job? = null
    private var rgbAnimationJob: Job? = null
    private var audioRestartJob: Job? = null
    private var startupAnimationDoneForConnection = false
    @Volatile private var physicalHighlightedPads: Set<Int> = emptySet()
    @Volatile private var physicalHighlightMode: RgbLightingMode = RgbLightingMode.STATIC
    private val rgbWriteQueue = Channel<ByteArray>(Channel.UNLIMITED)

    init {
        val started = audioEngine.start()
        audioEngine.setPadMidiConfig(9, 36)
        audioEngine.setAmbientEnabled(true)
        _uiState.update { it.copy(audioEngineRunning = started) }

        midiController = MidiController(application) { event ->
            handleMidiEvent(event)
        }

        // SMK-37 Pro v15 drops rapid RGB configuration writes: serialize each
        // component and leave ~100 ms between packets, as measured on hardware.
        viewModelScope.launch(Dispatchers.IO) {
            for (message in rgbWriteQueue) {
                if (_uiState.value.isMidiConnected) {
                    if (midiController.sendMidiBytes(message)) delay(100L)
                }
            }
        }

        viewModelScope.launch {
            midiController.isConnected.collectLatest { connected ->
                _uiState.update { it.copy(isMidiConnected = connected) }
                if (connected) {
                    maybeStartStartupRgbAnimation()
                } else {
                    // Do not leave notes detuned if the controller is unplugged
                    // while its pitch wheel is away from the neutral position.
                    audioEngine.setPitchBend(StudioFeatureLogic.combinedPitchBend(8192, _uiState.value.studioPreferences.tuningReferenceHz))
                    audioEngine.resetAftertouch()
                    startupAnimationDoneForConnection = false
                    stopRgbAnimations(clearQueue = true)
                }
            }
        }

        viewModelScope.launch {
            midiController.isConnecting.collectLatest { connecting ->
                _uiState.update { it.copy(isMidiConnecting = connecting) }
            }
        }

        viewModelScope.launch {
            midiController.connectionStatus.collectLatest { status ->
                _uiState.update { it.copy(midiConnectionStatus = status) }
            }
        }

        viewModelScope.launch {
            midiController.connectedDeviceName.collectLatest { name ->
                _uiState.update { it.copy(connectedDeviceName = name) }
            }
        }

        viewModelScope.launch {
            midiController.devices.collectLatest { list ->
                _uiState.update { it.copy(midiDevices = list) }
            }
        }

        viewModelScope.launch {
            dataStore.rgbFavoriteModeIdsFlow.collectLatest { ids ->
                _uiState.update { it.copy(rgbFavoriteModeIds = ids) }
            }
        }
        viewModelScope.launch {
            dataStore.onboardingCompleteFlow.collectLatest { complete ->
                _uiState.update { it.copy(onboardingComplete = complete) }
            }
        }

        viewModelScope.launch {
            dataStore.studioPreferencesFlow.collectLatest { preferences ->
                _uiState.update { it.copy(studioPreferences = preferences.normalized()) }
            }
        }

        viewModelScope.launch {
            dataStore.startupSoundEnabledFlow.collectLatest { enabled ->
                _uiState.update {
                    it.copy(startupSoundEnabled = enabled, startupSoundPreferenceLoaded = true)
                }
            }
        }

        // Load the USB MIDI toggle before connecting so a saved OFF state is respected.
        viewModelScope.launch {
            dataStore.usbMidiEnabledFlow.collectLatest { enabled ->
                val current = _uiState.value
                if (!current.usbMidiPreferenceLoaded || current.usbMidiEnabled != enabled) {
                    _uiState.update {
                        it.copy(usbMidiEnabled = enabled, usbMidiPreferenceLoaded = true)
                    }
                    midiController.setConnectionEnabled(enabled)
                }
            }
        }

        viewModelScope.launch {
            dataStore.controlMidiMappingsFlow.collectLatest { (faders, globals) ->
                _uiState.update { state ->
                    state.copy(faderCcNumbers = faders, globalMidiBindings = globals)
                }
            }
        }

        viewModelScope.launch {
            dataStore.faderLayerTargetsFlow.collectLatest { targets ->
                val bank = if (targets == listOf(4, 5, 6, 7)) 1 else 0
                _uiState.update { it.copy(faderLayerTargets = targets, faderBank = bank) }
            }
        }

        viewModelScope.launch {
            dataStore.modulationEnabledFlow.collectLatest { enabled ->
                _uiState.update { it.copy(modulationEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            dataStore.modulationCcFlow.collectLatest { controller ->
                _uiState.update { it.copy(modulationCcNumber = controller) }
            }
        }

        viewModelScope.launch {
            dataStore.patchModeEnabledFlow.collectLatest { enabled ->
                _uiState.update { it.copy(patchModeEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            dataStore.patchTargetLayerFlow.collectLatest { layer ->
                _uiState.update { it.copy(patchTargetLayer = layer) }
            }
        }

        viewModelScope.launch {
            dataStore.ambienceEnabledFlow.collectLatest { enabled ->
                audioEngine.setAmbientEnabled(enabled)
                _uiState.update { it.copy(ambienceEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            combine(dataStore.padMidiChannelFlow, dataStore.padBaseNoteFlow) { channel, baseNote ->
                channel to baseNote
            }.collectLatest { (channel, baseNote) ->
                _uiState.update { it.copy(padMidiChannel = channel, padBaseNote = baseNote) }
                audioEngine.setPadMidiConfig(channel - 1, baseNote)
            }
        }

        viewModelScope.launch {
            combine(dataStore.presetsFlow, dataStore.activePresetIdFlow) { presets, activeId ->
                presets to activeId
            }.collectLatest { (presets, activeId) ->
                val resolvedId = if (presets.any { it.id == activeId }) activeId else (presets.firstOrNull()?.id ?: "default-1")
                val resolvedPreset = presets.firstOrNull { it.id == resolvedId }
                val previewMode = resolvedPreset?.rgbMode ?: RgbLightingMode.STATIC
                val previewFrames = if (previewMode.isAnimated && !previewMode.usesColorFrames) framesForMode(previewMode) else emptyList()
                val previewColorFrames = if (previewMode.usesColorFrames) framesForColorMode(previewMode) else emptyList()
                _uiState.update { it.copy(
                    presets = presets,
                    activePresetId = resolvedId,
                    rgbPreviewFrames = previewFrames,
                    rgbPreviewColorFrames = previewColorFrames
                ) }
                applyPresetToEngine(resolvedPreset)
                maybeStartStartupRgbAnimation()
            }
        }

    }

    private fun applyPresetToEngine(preset: CompanionPreset?) {
        if (preset == null) return
        audioEngine.setMasterVolume(preset.masterVolume)
        audioEngine.setOctaveShift(preset.octaveShift)
        applyEffectsToEngine(preset)
        _uiState.update { state -> state.copy(
            faderVolumes = List(8) { index -> preset.layerVolumes.getOrNull(index)?.coerceIn(0f, 1f) ?: if (index == 0) 0.85f else 0f },
            faderPans = List(8) { index -> LayerMixerRules.normalizePan(preset.layerPans.getOrNull(index) ?: 0.5f) },
            faderMutes = List(8) { index -> preset.layerMutes.getOrNull(index) ?: false },
            faderSolos = List(8) { index -> preset.layerSolos.getOrNull(index) ?: false },
            delayMix = preset.delayMix,
            delayFeedback = preset.delayFeedback,
            delayTimeMs = preset.delayTimeMs,
            reverbMix = preset.reverbMix,
            reverbSize = preset.reverbSize,
            reverbDamping = preset.reverbDamping,
            chorusMix = preset.chorusMix,
            chorusRate = preset.chorusRate,
            drive = preset.drive,
            stereoWidth = preset.stereoWidth,
            effectSceneId = preset.effectSceneId
        ) }
        val presetLayerVolumes = List(8) { index ->
            preset.layerVolumes.getOrNull(index)?.coerceIn(0f, 1f) ?: if (index == 0) 0.85f else 0f
        }
        presetLayerVolumes.forEachIndexed { index, volume -> audioEngine.setLayerVolume(index, volume) }
        for (index in 0 until PerformanceLayerCatalog.LAYER_COUNT) {
            audioEngine.setLayerPan(index, LayerMixerRules.normalizePan(preset.layerPans.getOrNull(index) ?: 0.5f))
            audioEngine.setLayerMute(index, preset.layerMutes.getOrNull(index) ?: false)
            audioEngine.setLayerSolo(index, preset.layerSolos.getOrNull(index) ?: false)
        }
        for (index in 0 until PerformanceLayerCatalog.LAYER_COUNT) {
            val program = preset.layerPrograms.getOrNull(index)
                ?: PerformanceLayerCatalog.defaultPrograms[index]
            val octave = preset.layerOctaves.getOrNull(index)
                ?: PerformanceLayerCatalog.defaultOctaves[index]
            audioEngine.setLayerProgram(index, program)
            audioEngine.setLayerOctaveShift(index, octave)
        }

        preset.pads.forEach { pad ->
            audioEngine.setPadVolume(pad.padIndex, pad.volume)
            audioEngine.setPadPlaybackMode(pad.padIndex, pad.playbackMode.toNativePadMode())
            audioEngine.setPadTrim(pad.padIndex, pad.trimStart, pad.trimEnd)
            audioEngine.setPadNormalize(pad.padIndex, pad.normalize)
            audioEngine.setPadEffects(pad.padIndex, pad.effects.normalized())
        }
        schedulePadKitLoad(preset)

        val savedSoundFont = preset.soundFontUriString
        if (!savedSoundFont.isNullOrBlank()) {
            val uri = Uri.parse(savedSoundFont)
            if (audioEngine.loadSoundFontFromUri(getApplication(), uri)) {
                refreshSoundFontPresets(preset.soundFontPresetIndex)
            }
        } else if (audioEngine.getPresetCount() == 0) {
            viewModelScope.launch(Dispatchers.IO) {
                val loaded = audioEngine.loadSoundFontFromAsset(getApplication(), "GeneralUser-GS.sf2")
                if (loaded) {
                    withContext(Dispatchers.Main) { refreshSoundFontPresets(0) }
                }
            }
        }

        if (_uiState.value.isMidiConnected) {
            if (!startupAnimationDoneForConnection) {
                maybeStartStartupRgbAnimation()
            } else if (isAnimatedRgbMode(_uiState.value.activePreset.rgbMode)) {
                startRgbModeAnimation()
            } else {
                pushCurrentRgbStateToDevice()
            }
        }
    }

    private fun refreshSoundFontPresets(selectedIndex: Int = 0) {
        val count = audioEngine.getPresetCount()
        val names = List(count) { idx ->
            val raw = audioEngine.getPresetName(idx)
            if (raw.isBlank()) "Preset ${idx + 1}" else "$idx: $raw"
        }
        val safeIdx = if (count > 0) selectedIndex.coerceIn(0, count - 1) else 0
        if (count > 0) {
            audioEngine.selectPreset(safeIdx)
            val active = _uiState.value.activePreset
            for (layer in 0 until PerformanceLayerCatalog.LAYER_COUNT) {
                audioEngine.setLayerProgram(
                    layer,
                    active.layerPrograms.getOrNull(layer) ?: PerformanceLayerCatalog.defaultPrograms[layer]
                )
                audioEngine.setLayerOctaveShift(
                    layer,
                    active.layerOctaves.getOrNull(layer) ?: PerformanceLayerCatalog.defaultOctaves[layer]
                )
            }
        }
        _uiState.update {
            it.copy(
                soundFontPresets = names,
                activePresetId = it.activePresetId
            )
        }
    }

    fun selectRoute(route: CompanionRoute) {
        _uiState.update { it.copy(route = route) }
    }

    fun toggleUsbMidiConnection() {
        val currentState = _uiState.value
        if (!currentState.usbMidiPreferenceLoaded) {
            _uiState.update { it.copy(statusMessage = "Carregando as preferências de conexão…") }
            return
        }
        val enabled = !currentState.usbMidiEnabled
        _uiState.update { it.copy(usbMidiEnabled = enabled) }
        midiController.setConnectionEnabled(enabled)
        viewModelScope.launch { dataStore.saveUsbMidiEnabled(enabled) }
        _uiState.update {
            it.copy(statusMessage = if (enabled) "USB MIDI ativado. Procurando o SMK-37…" else "USB MIDI desconectado pelo aplicativo.")
        }
    }

    fun connectMidi() {
        if (!_uiState.value.usbMidiEnabled) {
            toggleUsbMidiConnection()
        } else {
            midiController.connectFirstOrRefresh()
        }
    }

    fun connectMidiDevice(deviceId: Int) {
        midiController.connectById(deviceId)
    }

    fun refreshMidiDevices() {
        midiController.refreshDevices()
    }

    fun selectPreset(presetId: String) {
        val current = _uiState.value
        if (current.presets.none { it.id == presetId }) return
        if (current.activePresetId != presetId) {
            synchronized(presetHistoryLock) {
                presetUndo.clear()
                presetRedo.clear()
                lastPresetHistoryAt = 0L
                _uiState.update { it.copy(canUndoPreset = false, canRedoPreset = false) }
            }
            sceneTransitionJob?.cancel()
            sceneTransitionJob = null
            lastAudibleScenePreset = null
            stopAppArpeggiator(clearHeld = true)
            sequencerJob?.cancel()
            sequencerJob = null
            _uiState.update { it.copy(sequencerPlaying = false, sequencerStep = -1) }
        }
        _uiState.update { it.copy(activePresetId = presetId) }
        persistCurrentState()
        applyPresetToEngine(_uiState.value.activePreset)
    }

    fun movePresetInSetlist(presetId: String, direction: Int) {
        if (direction !in -1..1 || direction == 0) return
        val state = _uiState.value
        val selected = state.presets.firstOrNull { it.id == presetId } ?: return
        val group = state.presets.filter { it.setlistName == selected.setlistName }
        val ordered = group.sortedWith(compareBy<CompanionPreset> { it.showOrder }.thenBy { state.presets.indexOf(it) })
        val from = ordered.indexOfFirst { it.id == presetId }
        val to = (from + direction).coerceIn(0, ordered.lastIndex)
        if (from < 0 || from == to) return
        val reordered = ordered.toMutableList().also { list ->
            val item = list.removeAt(from)
            list.add(to, item)
        }.mapIndexed { index, preset -> preset.copy(showOrder = index) }
        val replacement = reordered.associateBy { it.id }
        val updated = state.presets.map { replacement[it.id] ?: it }
        _uiState.update { it.copy(presets = updated) }
        persistCurrentState()
    }

    fun setArpeggiatorEnabled(enabled: Boolean) {
        updateActivePreset { it.copy(arpeggiatorEnabled = enabled) }
        persistCurrentState()
        refreshAppPerformancePlayback()
    }

    fun setArpeggiatorMode(mode: String) {
        val safe = mode.uppercase().takeIf { it in setOf("UP", "DOWN", "UP_DOWN", "RANDOM") } ?: "UP"
        updateActivePreset { it.copy(arpeggiatorMode = safe) }
        persistCurrentState()
    }

    fun setArpeggiatorDivision(division: String) {
        val safe = division.takeIf { it in setOf("1/4", "1/8", "1/8T", "1/16", "1/16T", "1/32") } ?: "1/8"
        updateActivePreset { it.copy(arpeggiatorDivision = safe) }
        persistCurrentState()
    }

    fun setArpeggiatorOctaves(octaves: Int) {
        updateActivePreset { it.copy(arpeggiatorOctaves = octaves.coerceIn(1, 4)) }
        persistCurrentState()
    }

    fun setArpeggiatorSwing(swing: Int) {
        updateActivePreset { it.copy(arpeggiatorSwing = swing.coerceIn(0, 50)) }
        persistCurrentState()
    }

    fun setArpeggiatorHold(enabled: Boolean) {
        updateActivePreset { it.copy(arpeggiatorHold = enabled) }
        if (!enabled) clearArpeggiatorHold()
        persistCurrentState()
    }

    fun clearArpeggiatorHold() {
        synchronized(performanceNotesLock) { heldPerformanceNotes.clear() }
        stopAppArpeggiator(clearHeld = false)
    }

    fun setNoteRepeatEnabled(enabled: Boolean) {
        updateActivePreset { it.copy(noteRepeatEnabled = enabled) }
        persistCurrentState()
        refreshAppPerformancePlayback()
    }

    fun setNoteRepeatDivision(division: String) {
        val safe = division.takeIf { it in setOf("1/4", "1/8", "1/8T", "1/16", "1/16T", "1/32") } ?: "1/16"
        updateActivePreset { it.copy(noteRepeatDivision = safe) }
        persistCurrentState()
    }

    fun setScaleEnabled(enabled: Boolean) {
        updateActivePreset { it.copy(scaleEnabled = enabled) }
        persistCurrentState()
    }

    fun setScaleRoot(root: Int) {
        updateActivePreset { it.copy(scaleRoot = root.coerceIn(0, 11)) }
        persistCurrentState()
    }

    fun setScaleType(type: String) {
        val safe = type.uppercase().takeIf { it in setOf("MAJOR", "MINOR", "PENTATONIC", "BLUES", "DORIAN", "MIXOLYDIAN") } ?: "MAJOR"
        updateActivePreset { it.copy(scaleType = safe) }
        persistCurrentState()
    }

    fun setChordType(type: String) {
        val safe = type.uppercase().takeIf { it in setOf("OFF", "MAJOR", "MINOR", "DIMINISHED", "AUGMENTED", "SUS2", "SUS4", "DOM7", "MAJ7", "MIN7") } ?: "OFF"
        updateActivePreset { it.copy(chordType = safe) }
        persistCurrentState()
    }

    fun setActiveSequencerPattern(index: Int) {
        updateActivePreset { it.copy(activeSequencerPattern = index.coerceIn(0, 7)) }
        persistCurrentState()
    }

    fun toggleSequencerStep(stepIndex: Int, padIndex: Int) {
        if (stepIndex !in 0..63 || padIndex !in 0..15) return
        updateActivePreset { preset ->
            val patterns = preset.sequencerPatterns.toMutableList().also {
                while (it.size < 8) it += com.smk37.companion.data.SequencerPattern(name = "Padrão ${it.size + 1}")
            }
            val patternIndex = preset.activeSequencerPattern.coerceIn(0, 7)
            val pattern = patterns[patternIndex]
            val steps = pattern.steps.map { it.toMutableList() }.toMutableList()
            while (steps.size < 64) steps += MutableList(16) { 0 }
            while (steps[stepIndex].size < 16) steps[stepIndex].add(0)
            steps[stepIndex][padIndex] = if (steps[stepIndex][padIndex] > 0) 0 else 100
            patterns[patternIndex] = pattern.copy(steps = steps.map { it.toList() })
            preset.copy(sequencerPatterns = patterns)
        }
        persistCurrentState()
    }

    fun copySequencerPatternToNext() {
        updateActivePreset { preset ->
            val patterns = preset.sequencerPatterns.toMutableList().also {
                while (it.size < 8) it += com.smk37.companion.data.SequencerPattern(name = "Padrão ${it.size + 1}")
            }
            val source = preset.activeSequencerPattern.coerceIn(0, 7)
            val destination = (source + 1) % 8
            patterns[destination] = patterns[source].copy(
                name = "Padrão ${destination + 1}",
                steps = patterns[source].steps.map { row -> row.toList() }
            )
            preset.copy(sequencerPatterns = patterns, activeSequencerPattern = destination)
        }
        persistCurrentState()
    }

    fun clearSequencerPattern() {
        updateActivePreset { preset ->
            val patterns = preset.sequencerPatterns.toMutableList().also {
                while (it.size < 8) it += com.smk37.companion.data.SequencerPattern(name = "Padrão ${it.size + 1}")
            }
            val index = preset.activeSequencerPattern.coerceIn(0, 7)
            patterns[index] = patterns[index].copy(steps = com.smk37.companion.data.SequencerPattern.emptyStepMatrix())
            preset.copy(sequencerPatterns = patterns)
        }
        persistCurrentState()
    }

    private fun triggerSequencerPad(padIndex: Int, velocity: Int) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val channel = state.padMidiChannel - 1
        val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
        val configuredMode = state.activePreset.pads.firstOrNull { it.padIndex == padIndex }?.playbackMode ?: "ONE_SHOT"
        val nativeMode = when (configuredMode) {
            "HOLD" -> 1
            "LOOP" -> 2
            else -> 0
        }
        // A sequencer step is a one-shot event; it must not toggle a user's held/looping pad state.
        audioEngine.setPadPlaybackMode(padIndex, 0)
        audioEngine.noteOn(channel, note, velocity.coerceIn(1, 127))
        audioEngine.setPadPlaybackMode(padIndex, nativeMode)
        viewModelScope.launch(Dispatchers.Main.immediate) {
            flashPadVisual(padIndex, hold = false)
            if (state.rgbModeIsTouchReactive() && state.isMidiConnected) {
                flashPhysicalPad(padIndex, hold = false)
            }
        }
    }

    fun toggleSequencerPlayback() {
        if (_uiState.value.sequencerPlaying) {
            sequencerJob?.cancel()
            sequencerJob = null
            _uiState.update { it.copy(sequencerPlaying = false, sequencerStep = -1) }
            return
        }
        if (sequencerJob?.isActive == true) return
        _uiState.update { it.copy(sequencerPlaying = true, sequencerStep = -1) }
        sequencerJob = viewModelScope.launch(Dispatchers.Default) {
            var step = 0
            try {
                while (isActive && _uiState.value.sequencerPlaying) {
                    val preset = _uiState.value.activePreset
                    val pattern = preset.sequencerPatterns.getOrNull(preset.activeSequencerPattern)
                    _uiState.update { it.copy(sequencerStep = step) }
                    for (pad in 0 until 16) {
                        val velocity = pattern?.steps?.getOrNull(step)?.getOrNull(pad) ?: 0
                        if (velocity > 0) triggerSequencerPad(pad, velocity.coerceIn(1, 127))
                    }
                    delay(PerformanceNoteProcessor.stepDurationMs(preset.bpm, "1/16"))
                    step = (step + 1) % 64
                }
            } finally {
                _uiState.update { it.copy(sequencerPlaying = false, sequencerStep = -1) }
            }
        }
    }

    private fun refreshAppPerformancePlayback() {
        val preset = _uiState.value.activePreset
        if (preset.arpeggiatorEnabled || preset.noteRepeatEnabled) {
            if (synchronized(performanceNotesLock) { heldPerformanceNotes.isNotEmpty() }) startAppArpeggiator()
        } else {
            stopAppArpeggiator(clearHeld = true)
        }
    }

    private fun startAppArpeggiator() {
        if (appArpeggiatorJob?.isActive == true) return
        appArpeggiatorJob = viewModelScope.launch(Dispatchers.Default) {
            var cursor = 0
            var playing: HeldPerformanceNote? = null
            try {
                while (isActive) {
                    val preset = _uiState.value.activePreset
                    if (!preset.arpeggiatorEnabled && !preset.noteRepeatEnabled) break
                    val held = synchronized(performanceNotesLock) {
                        heldPerformanceNotes.values.toList().sortedBy { it.note }
                    }
                    if (held.isEmpty()) break
                    val chordNotes = held.flatMap { PerformanceNoteProcessor.chordNotes(it.note, preset.chordType) }
                    val sequence = PerformanceNoteProcessor.arpeggioSequence(
                        notes = chordNotes,
                        mode = if (preset.arpeggiatorEnabled) preset.arpeggiatorMode else "UP",
                        octaves = if (preset.arpeggiatorEnabled) preset.arpeggiatorOctaves else 1
                    )
                    if (sequence.isEmpty()) break
                    val index = if (preset.arpeggiatorMode == "RANDOM" && preset.arpeggiatorEnabled) {
                        Random.nextInt(sequence.size)
                    } else cursor % sequence.size
                    val current = HeldPerformanceNote(
                        channel = held.first().channel,
                        note = sequence[index],
                        velocity = held.getOrNull(index % held.size)?.velocity ?: held.last().velocity
                    )
                    val previous = playing
                    previous?.let { audioEngine.noteOff(it.channel, it.note) }
                    if (previous != null) {
                        _uiState.update { it.copy(activeNotes = it.activeNotes - previous.note) }
                    }
                    audioEngine.noteOn(current.channel, current.note, current.velocity)
                    playing = current
                    activeArpeggioNote = current
                    _uiState.update { it.copy(activeNotes = it.activeNotes + current.note) }
                    val division = if (preset.arpeggiatorEnabled) preset.arpeggiatorDivision else preset.noteRepeatDivision
                    val baseDelay = PerformanceNoteProcessor.stepDurationMs(preset.bpm, division)
                    val swingOffset = baseDelay * preset.arpeggiatorSwing.coerceIn(0, 50) / 100
                    val swungDelay = if (cursor % 2 == 0) baseDelay + swingOffset else baseDelay - swingOffset
                    delay(swungDelay.coerceAtLeast(20L))
                    cursor++
                }
            } finally {
                val toRelease = playing
                if (toRelease != null && activeArpeggioNote == toRelease) {
                    activeArpeggioNote = null
                    audioEngine.noteOff(toRelease.channel, toRelease.note)
                }
                if (toRelease != null) {
                    _uiState.update { it.copy(activeNotes = it.activeNotes - toRelease.note) }
                }
            }
        }
    }

    private fun stopAppArpeggiator(clearHeld: Boolean) {
        if (clearHeld) synchronized(performanceNotesLock) { heldPerformanceNotes.clear() }
        appArpeggiatorJob?.cancel()
        appArpeggiatorJob = null
        val previous = activeArpeggioNote
        activeArpeggioNote = null
        if (previous != null) {
            audioEngine.noteOff(previous.channel, previous.note)
            _uiState.update { it.copy(activeNotes = it.activeNotes - previous.note) }
        }
    }

    private fun performanceNoteOn(channel: Int, note: Int, velocity: Int) {
        val preset = _uiState.value.activePreset
        val mapped = PerformanceNoteProcessor.quantize(note, preset.scaleEnabled, preset.scaleRoot, preset.scaleType)
        val key = channel to note
        if (preset.arpeggiatorEnabled || preset.noteRepeatEnabled) {
            synchronized(performanceNotesLock) { heldPerformanceNotes[key] = HeldPerformanceNote(channel, mapped, velocity.coerceIn(1, 127)) }
            startAppArpeggiator()
        } else {
            val chord = PerformanceNoteProcessor.chordNotes(mapped, preset.chordType)
            chordNotesByInput[key] = chord
            chord.forEach { audioEngine.noteOn(channel, it, velocity) }
            _uiState.update { it.copy(activeNotes = it.activeNotes + chord) }
        }
        updateDetectedChord()
    }

    private fun performanceNoteOff(channel: Int, note: Int) {
        val preset = _uiState.value.activePreset
        val key = channel to note
        // Release the exact chord created at Note On, even if a new preset was selected meanwhile.
        val storedChord = chordNotesByInput.remove(key)
        if (storedChord != null) {
            storedChord.forEach { audioEngine.noteOff(channel, it) }
            _uiState.update { state -> state.copy(activeNotes = state.activeNotes - storedChord.toSet()) }
        } else if (preset.arpeggiatorEnabled || preset.noteRepeatEnabled) {
            val empty = synchronized(performanceNotesLock) {
                if (!preset.arpeggiatorHold) heldPerformanceNotes.remove(key)
                heldPerformanceNotes.isEmpty()
            }
            if (empty) stopAppArpeggiator(clearHeld = false)
        } else {
            audioEngine.noteOff(channel, note)
            _uiState.update { it.copy(activeNotes = it.activeNotes - note) }
        }
        updateDetectedChord()
    }

    private fun updateDetectedChord() {
        val state = _uiState.value
        val heldNotes = synchronized(performanceNotesLock) { heldPerformanceNotes.values.map { it.note } }
        val detected = StudioFeatureLogic.recognizeChord(state.activeNotes + heldNotes)?.label
        _uiState.update { it.copy(detectedChordLabel = detected) }
    }

    /** Creates an independent copy of the current performance, including pads and effects. */
    fun duplicateActivePreset() {
        stopAppArpeggiator(clearHeld = true)
        sequencerJob?.cancel()
        sequencerJob = null
        val source = _uiState.value.activePreset
        val baseName = "${source.name} (cópia)"
        val existingNames = _uiState.value.presets.map { it.name }.toSet()
        var candidate = baseName
        var suffix = 2
        while (candidate in existingNames) {
            candidate = "$baseName $suffix"
            suffix++
        }
        val copy = source.copy(
            id = "preset-${System.currentTimeMillis()}",
            name = candidate,
            isFavorite = false
        )
        _uiState.update { state ->
            state.copy(
                presets = state.presets + copy,
                activePresetId = copy.id,
                statusMessage = "Preset duplicado: ${copy.name}"
            )
        }
        persistCurrentState()
        applyPresetToEngine(copy)
    }

    fun toggleActivePresetFavorite() {
        updateActivePreset { it.copy(isFavorite = !it.isFavorite) }
        val active = _uiState.value.activePreset
        _uiState.update { it.copy(statusMessage = if (active.isFavorite) "${active.name} adicionado aos favoritos" else "${active.name} removido dos favoritos") }
        persistCurrentState()
    }

    private data class RhythmPackProfile(val drumKitId: String, val effectSceneId: String)

    private val rhythmPackProfiles = mapOf(
        "jazz" to RhythmPackProfile("jazz_live", "studio"),
        "groove" to RhythmPackProfile("house_core", "studio"),
        "gospel" to RhythmPackProfile("gm_room", "worship"),
        "worship" to RhythmPackProfile("gm_room", "worship_wide"),
        "estacoes" to RhythmPackProfile("stage_drums", "estacoes_live"),
        "pop" to RhythmPackProfile("gm_room", "studio"),
        "rock" to RhythmPackProfile("gm_power", "rock_drive"),
        "blues" to RhythmPackProfile("jazz_live", "vintage"),
        "soul-rnb" to RhythmPackProfile("gm_jazz", "vintage"),
        "funk" to RhythmPackProfile("gm_dance", "funk_punch"),
        "reggae" to RhythmPackProfile("gm_standard2", "studio"),
        "latin" to RhythmPackProfile("gm_latin", "studio"),
        "country" to RhythmPackProfile("gm_brush", "sertanejo"),
        "bossa-nova" to RhythmPackProfile("jazz_live", "studio"),
        "samba" to RhythmPackProfile("gm_latin", "studio"),
        "forro" to RhythmPackProfile("gm_latin", "sertanejo"),
        "sertanejo" to RhythmPackProfile("gm_room", "sertanejo"),
        "sertanejo-gospel" to RhythmPackProfile("gm_room", "sertanejo"),
        "hip-hop" to RhythmPackProfile("urban_808", "urban"),
        "trap" to RhythmPackProfile("urban_808", "urban"),
        "house" to RhythmPackProfile("house_core", "studio"),
        "techno" to RhythmPackProfile("house_core", "ambient"),
        "disco" to RhythmPackProfile("house_core", "vintage"),
        "ska" to RhythmPackProfile("gm_room", "studio"),
        "orquestral" to RhythmPackProfile("gm_orchestral", "hall"),
        "eletronica" to RhythmPackProfile("house_core", "ambient"),
        "lofi" to RhythmPackProfile("jazz_live", "vintage"),
        "world-afro" to RhythmPackProfile("gm_latin", "hall"),
        "cinematic" to RhythmPackProfile("gm_orchestral", "ambient")
    )

    fun selectRhythmPack(packId: String) {
        val profile = rhythmPackProfiles[packId] ?: return
        val stateBefore = _uiState.value
        val kit = DrumKitCatalog.byId(profile.drumKitId)
        val kitChanged = stateBefore.activePreset.padKitId != kit.id
        val nextLayerPrograms = when {
            packId == "estacoes" -> listOf(0, 89, 81, 80)
            stateBefore.activePreset.rhythmPackId == "estacoes" -> PerformanceLayerCatalog.defaultPrograms
            else -> stateBefore.activePreset.layerPrograms
        }

        updateActivePreset { current ->
            current.copy(padKitId = kit.id, rhythmPackId = packId, layerPrograms = nextLayerPrograms)
        }
        if (kitChanged) {
            latchedChromaticPads.clear()
            audioEngine.allNotesOff()
            schedulePadKitLoad(_uiState.value.activePreset, announce = "Pack ${packId.uppercase()} + ${kit.name}")
        }
        if (packId == "estacoes" || stateBefore.activePreset.rhythmPackId == "estacoes") {
            nextLayerPrograms.forEachIndexed { index, program -> audioEngine.setLayerProgram(index, program) }
        }
        applyEffectScene(profile.effectSceneId)
        _uiState.update { current -> current.copy(
            statusMessage = "Estilo ${packId.uppercase()} ativado · Drum Pads ${kit.name} · FX ${profile.effectSceneId.uppercase()}"
        ) }
        persistCurrentState()
    }

    fun selectPadKit(kitId: String) {
        val kit = DrumKitCatalog.byId(kitId)
        if (_uiState.value.activePreset.padKitId == kit.id) return
        val previousPack = _uiState.value.activePreset.rhythmPackId
        val matchingPack = when (kit.id) {
            "worship_morada" -> "worship"
            "estacoes_dunamis" -> "estacoes"
            else -> "custom"
        }
        val nextLayerPrograms = when {
            matchingPack == "estacoes" -> listOf(0, 89, 81, 80)
            previousPack == "estacoes" -> PerformanceLayerCatalog.defaultPrograms
            else -> _uiState.value.activePreset.layerPrograms
        }
        updateActivePreset {
            it.copy(padKitId = kit.id, rhythmPackId = matchingPack, layerPrograms = nextLayerPrograms)
        }
        persistCurrentState()
        if (matchingPack == "estacoes" || previousPack == "estacoes") {
            nextLayerPrograms.forEachIndexed { index, program -> audioEngine.setLayerProgram(index, program) }
        }
        when (matchingPack) {
            "estacoes" -> applyEffectScene("estacoes_live")
            "worship" -> applyEffectScene("worship_wide")
        }
        latchedChromaticPads.clear()
        audioEngine.allNotesOff()
        schedulePadKitLoad(_uiState.value.activePreset, announce = "Pacote ${kit.name} carregado")
    }

    private fun schedulePadKitLoad(preset: CompanionPreset, announce: String? = null) {
        val loadKey = "${preset.id}:${preset.padKitId}"
        if (padKitLoadKey == loadKey && (padKitLoadJob?.isActive == true || padKitLoadedKey == loadKey)) return
        padKitLoadJob?.cancel()
        padKitLoadKey = loadKey
        padKitLoadJob = viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val kit = DrumKitCatalog.byId(preset.padKitId)
            coroutineContext.ensureActive()
            audioEngine.loadBuiltinPadKit(kit.nativeKitId)
            var loadedSamples = if (kit.nativeKitId in 1..6) 16 else 0

            // Curated genre kits use bundled, license-cleared WAV samples over their SoundFont fallback.
            val assetDirectory = kit.assetDirectory
            if (assetDirectory != null) {
                kit.sampleFiles.forEachIndexed { padIndex, fileName ->
                    coroutineContext.ensureActive()
                    if (audioEngine.loadPadWavFromAsset(app, padIndex, "$assetDirectory/$fileName")) loadedSamples++
                }
            }

            // Eagle call assets are optional licensed samples and are never loaded automatically.

            // WAVs imported for one named bank only load when that bank is selected.
            preset.padPackSamples.filter { it.kitId == kit.id }.forEach { sample ->
                coroutineContext.ensureActive()
                val loaded = audioEngine.loadPadWavFromUri(app, sample.padIndex, Uri.parse(sample.wavUriString))
                if (loaded) loadedSamples++
            }

            // Individual user-imported WAVs remain overrides on top of the selected kit.
            for (pad in preset.pads) {
                coroutineContext.ensureActive()
                val uriString = pad.wavUriString
                if (!uriString.isNullOrBlank()) {
                    val loaded = if (uriString.startsWith("asset://")) {
                        audioEngine.loadPadWavFromAsset(app, pad.padIndex, uriString.removePrefix("asset://"))
                    } else {
                        audioEngine.loadPadWavFromUri(app, pad.padIndex, Uri.parse(uriString))
                    }
                    if (loaded) loadedSamples++
                }
            }
            padKitLoadedKey = loadKey

            if (announce != null) {
                val loadSummary = when {
                    kit.assetDirectory != null -> "$loadedSamples samples"
                    kit.nativeKitId == 0 || kit.nativeKitId in 7..17 -> "SoundFont drumkit"
                    else -> "$loadedSamples samples"
                }
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(statusMessage = "$announce · $loadSummary") }
                }
            }
        }
    }

    fun createNewPreset(name: String, setlistName: String = "Geral") {
        val trimmed = name.trim().ifEmpty { "Preset ${_uiState.value.presets.size + 1}" }
        val safeSetlist = setlistName.trim().ifEmpty { "Geral" }.take(24)
        val newPreset = CompanionPreset(
            id = "preset-${System.currentTimeMillis()}",
            name = trimmed,
            setlistName = safeSetlist
        )
        _uiState.update {
            it.copy(
                presets = it.presets + newPreset,
                activePresetId = newPreset.id,
                soundFontPresets = emptyList(),
                statusMessage = "Preset '$trimmed' criado na lista '$safeSetlist'"
            )
        }
        persistCurrentState()
    }

    fun loadSoundFont(uri: Uri, displayName: String) {
        val loaded = audioEngine.loadSoundFontFromUri(getApplication(), uri)
        if (!loaded) {
            _uiState.update { it.copy(statusMessage = "Falha ao carregar SoundFont (.sf2)") }
            return
        }
        refreshSoundFontPresets(0)
        updateActivePreset {
            it.copy(
                soundFontUriString = uri.toString(),
                soundFontLabel = displayName,
                soundFontPresetIndex = 0
            )
        }
        persistCurrentState()
        _uiState.update { it.copy(statusMessage = "SoundFont carregado: $displayName") }
    }

    fun selectSoundFontPreset(index: Int) {
        audioEngine.selectPreset(index)
        audioEngine.setLayerProgram(0, -1)
        updateActivePreset {
            val programs = it.layerPrograms.toMutableList().also {
                while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(PerformanceLayerCatalog.defaultPrograms[it.size])
            }
            programs[0] = -1
            it.copy(soundFontPresetIndex = index, layerPrograms = programs)
        }
        persistCurrentState()
    }

    private fun applyPhysicalPatch(layerIndex: Int, programNumber: Int, midiChannel: Int) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT || programNumber !in 0..127) return
        if (!audioEngine.setLayerProgram(layerIndex, programNumber)) {
            _uiState.update {
                it.copy(lastMidiInputMessage = "Patch GM ${programNumber + 1} indisponível no SoundFont atual · CH ${midiChannel + 1}")
            }
            return
        }
        updateActivePreset { preset ->
            val programs = preset.layerPrograms.toMutableList().also {
                while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(PerformanceLayerCatalog.defaultPrograms[it.size])
            }
            programs[layerIndex] = programNumber
            preset.copy(layerPrograms = programs)
        }
        _uiState.update {
            it.copy(
                lastPatchProgram = programNumber,
                lastMidiInputMessage = "PATCH recebido · GM ${programNumber + 1} · ${layerDisplayName(layerIndex)} · CH ${midiChannel + 1}"
            )
        }
        persistCurrentState()
    }

    fun selectLayerProgram(layerIndex: Int, programNumber: Int) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        if (PerformanceLayerCatalog.tonesFor(layerIndex).none { it.program == programNumber }) return
        if (!audioEngine.setLayerProgram(layerIndex, programNumber)) {
            _uiState.update { it.copy(statusMessage = "Esse timbre não está disponível no SoundFont carregado.") }
            return
        }
        updateActivePreset {
            val programs = it.layerPrograms.toMutableList().also {
                while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(PerformanceLayerCatalog.defaultPrograms[it.size])
            }
            programs[layerIndex] = programNumber
            it.copy(layerPrograms = programs)
        }
        persistCurrentState()
    }

    fun selectLayerOctave(layerIndex: Int, octaves: Int) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT || octaves !in -2..2) return
        audioEngine.setLayerOctaveShift(layerIndex, octaves)
        updateActivePreset {
            val shifts = it.layerOctaves.toMutableList().also {
                while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(0)
            }
            shifts[layerIndex] = octaves
            it.copy(layerOctaves = shifts)
        }
        persistCurrentState()
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1.5f)
        audioEngine.setMasterVolume(clamped)
        updateActivePreset { it.copy(masterVolume = clamped) }
        persistCurrentState()
    }

    fun learnFader(index: Int) {
        if (index !in 0..3) return
        if (!_uiState.value.isMidiConnected) {
            _uiState.update { it.copy(statusMessage = "Conecte o SMK-37 por USB MIDI antes de aprender um fader.") }
            return
        }
        _uiState.update { state ->
            state.copy(
                learningFaderIndex = if (state.learningFaderIndex == index) null else index,
                learningGlobalControlIndex = null,
                learningModulation = false,
                testingFaderIndex = null
            )
        }
    }

    /** Configure a physical fader to control one of the four independent sound layers. */
    fun setFaderLayerTarget(faderIndex: Int, targetLayer: Int) {
        if (faderIndex !in 0..3 || targetLayer !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        val targets = FaderLayerAssignments.assign(_uiState.value.faderLayerTargets, faderIndex, targetLayer)
        val bank = if (targets == listOf(4, 5, 6, 7)) 1 else 0
        _uiState.update { it.copy(faderLayerTargets = targets, faderBank = bank, statusMessage = "Fader ${faderIndex + 1} agora controla ${layerDisplayName(targetLayer)}") }
        viewModelScope.launch { dataStore.saveFaderLayerTargets(targets) }
    }

    fun setFaderLayerBank(bank: Int) {
        if (bank !in 0..1) return
        val targets = List(4) { index -> index + (bank * 4) }
        _uiState.update { it.copy(faderLayerTargets = targets, faderBank = bank, statusMessage = if (bank == 0) "Banco de faders 1–4 ativado" else "Banco de faders 5–8 ativado") }
        viewModelScope.launch { dataStore.saveFaderLayerTargets(targets) }
    }

    private fun layerDisplayName(layer: Int): String = when (layer) {
        0 -> "Piano acústico"
        1 -> "Synth / Pad"
        2 -> "Piano elétrico"
        3 -> "Baixo"
        4 -> "Cordas"
        5 -> "Coral"
        6 -> "Órgão"
        7 -> "Atmosfera"
        else -> "Camada ${layer + 1}"
    }

    /** Starts a live hardware check; an unassigned fader is learned on its first movement. */
    fun testFader(index: Int) {
        if (index !in 0..3) return
        if (!_uiState.value.isMidiConnected) {
            _uiState.update { it.copy(statusMessage = "Conecte o SMK-37 por USB MIDI para testar o fader.") }
            return
        }
        val state = _uiState.value
        val needsLearning = state.faderCcNumbers.getOrNull(index) == null
        _uiState.update {
            it.copy(
                learningFaderIndex = if (needsLearning) index else null,
                learningGlobalControlIndex = null,
                learningModulation = false,
                testingFaderIndex = index,
                statusMessage = if (needsLearning) "Teste do Fader ${index + 1}: mova o controle físico para identificar e vincular o CC." else "Teste do Fader ${index + 1}: mova o controle físico para confirmar a resposta."
            )
        }
    }

    fun setModulationEnabled(enabled: Boolean) {
        val controller = _uiState.value.modulationCcNumber
        _uiState.update { it.copy(modulationEnabled = enabled, modulationValue = if (enabled) it.modulationValue else 0) }
        if (!enabled) audioEngine.controlChange(0, 1, 0)
        viewModelScope.launch { dataStore.saveModulationEnabled(enabled) }
    }

    /** Captures the CC sent by the physical modulation wheel; default is standard CC1. */
    fun learnModulation() {
        if (!_uiState.value.isMidiConnected) {
            _uiState.update { it.copy(statusMessage = "Conecte o SMK-37 por USB MIDI antes de aprender a roda MOD.") }
            return
        }
        val currentlyLearning = _uiState.value.learningModulation
        _uiState.update {
            it.copy(
                learningModulation = !currentlyLearning,
                learningFaderIndex = null,
                testingFaderIndex = null,
                learningGlobalControlIndex = null,
                statusMessage = if (!currentlyLearning) "MIDI Learn da modulação: mova somente a roda MOD do SMK-37." else "Aprendizado da modulação cancelado."
            )
        }
    }

    fun setPatchModeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(patchModeEnabled = enabled) }
        viewModelScope.launch { dataStore.savePatchModeEnabled(enabled) }
    }

    fun setPatchTargetLayer(layer: Int) {
        if (layer !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        _uiState.update { it.copy(patchTargetLayer = layer) }
        viewModelScope.launch { dataStore.savePatchTargetLayer(layer) }
    }

    fun learnGlobalControl(index: Int) {
        if (index !in 0..7) return
        if (!_uiState.value.isMidiConnected) {
            _uiState.update { it.copy(statusMessage = "Conecte o SMK-37 por USB MIDI antes de aprender um knob.") }
            return
        }
        val cancelling = _uiState.value.learningGlobalControlIndex == index
        _uiState.update { state ->
            state.copy(
                learningGlobalControlIndex = if (cancelling) null else index,
                learningFaderIndex = null,
                testingFaderIndex = null,
                learningModulation = false,
                statusMessage = if (cancelling) "Aprendizado do K${index + 1} cancelado" else
                    "Mova somente o knob K${index + 1}. Aguardando sinal MIDI (CC, Aftertouch, Pitch Bend ou nota)…"
            )
        }
    }

    fun clearGlobalControl(index: Int) {
        if (index !in 0..7) return
        val globals = _uiState.value.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
        globals[index] = null
        _uiState.update { it.copy(globalMidiBindings = globals, learningGlobalControlIndex = null, statusMessage = "K${index + 1} desvinculado") }
        viewModelScope.launch { dataStore.saveControlMidiMappings(_uiState.value.faderCcNumbers, globals) }
    }

    fun clearFaderMapping(index: Int) {
        if (index !in 0..3) return
        val faders = _uiState.value.faderCcNumbers.toMutableList().also { while (it.size < 4) it.add(null) }
        faders[index] = null
        _uiState.update { it.copy(faderCcNumbers = faders, learningFaderIndex = null, testingFaderIndex = null, statusMessage = "Fader ${index + 1} desvinculado") }
        viewModelScope.launch { dataStore.saveControlMidiMappings(faders, _uiState.value.globalMidiBindings) }
    }

    fun setAmbienceEnabled(enabled: Boolean) {
        if (_uiState.value.ambienceEnabled == enabled) return
        audioEngine.setAmbientEnabled(enabled)
        _uiState.update { it.copy(ambienceEnabled = enabled) }
        viewModelScope.launch { dataStore.saveAmbienceEnabled(enabled) }
    }

    private fun applyGlobalControlValue(index: Int, rawValue: Int) {
        val normalized = rawValue.coerceIn(0, 127) / 127f
        when (index) {
            0 -> {
                val volume = (normalized * 1.5f).coerceIn(0f, 1.5f)
                audioEngine.setMasterVolume(volume)
                updateActivePreset { it.copy(masterVolume = volume) }
                masterMidiPersistJob?.cancel()
                masterMidiPersistJob = viewModelScope.launch {
                    delay(550L)
                    persistCurrentState()
                }
            }
            1 -> setReverbMix(normalized * 0.65f)
            2 -> setAmbienceEnabled(rawValue >= 64)
            3 -> setDelayMix(normalized * 0.75f)
            4 -> setPerformanceLayerVolume(0, rawValue) // Piano acústico
            5 -> setPerformanceLayerVolume(1, rawValue) // Synth / pad
            6 -> setPerformanceLayerVolume(2, rawValue) // Piano elétrico
            7 -> setPerformanceLayerVolume(3, rawValue) // Baixo
        }
    }

    private fun setPerformanceLayerVolume(index: Int, rawValue: Int) {
        if (index !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        val volume = rawValue.coerceIn(0, 127) / 127f
        audioEngine.setLayerVolume(index, volume)
        _uiState.update { state ->
            val updated = List(PerformanceLayerCatalog.LAYER_COUNT) { slot ->
                if (slot == index) volume else state.faderVolumes.getOrNull(slot) ?: 0f
            }
            state.copy(faderVolumes = updated)
        }
        updateActivePreset { preset ->
            val levels = List(PerformanceLayerCatalog.LAYER_COUNT) { slot -> if (slot == index) volume else preset.layerVolumes.getOrNull(slot) ?: 0f }
            preset.copy(layerVolumes = levels)
        }
        masterMidiPersistJob?.cancel()
        masterMidiPersistJob = viewModelScope.launch { delay(500L); persistCurrentState() }
    }

    /** Volume strip shares the 0..127 level path used by the hardware faders. */
    fun setLayerMixerVolume(layerIndex: Int, volume: Float) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        setPerformanceLayerVolume(layerIndex, (volume.coerceIn(0f, 1f) * 127f).toInt())
    }

    fun setLayerPan(layerIndex: Int, pan: Float) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        val safePan = LayerMixerRules.normalizePan(pan)
        audioEngine.setLayerPan(layerIndex, safePan)
        val pans = _uiState.value.activePreset.layerPans.toMutableList().also { while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(0.5f); it[layerIndex] = safePan }
        updateActivePreset { it.copy(layerPans = pans) }
        _uiState.update { it.copy(faderPans = pans) }
        scheduleLayerMixPersistence()
    }

    fun setLayerMute(layerIndex: Int, muted: Boolean) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        audioEngine.setLayerMute(layerIndex, muted)
        val values = _uiState.value.activePreset.layerMutes.toMutableList().also { while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(false); it[layerIndex] = muted }
        updateActivePreset { it.copy(layerMutes = values) }
        _uiState.update { it.copy(faderMutes = values) }
        scheduleLayerMixPersistence()
    }

    fun setLayerSolo(layerIndex: Int, solo: Boolean) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        audioEngine.setLayerSolo(layerIndex, solo)
        val values = _uiState.value.activePreset.layerSolos.toMutableList().also { while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(false); it[layerIndex] = solo }
        updateActivePreset { it.copy(layerSolos = values) }
        _uiState.update { it.copy(faderSolos = values) }
        scheduleLayerMixPersistence()
    }

    fun setLayerEffects(layerIndex: Int, effects: LayerFxPreset) {
        if (layerIndex !in 0 until PerformanceLayerCatalog.LAYER_COUNT) return
        val safe = effects.copy(
            delayMix = effects.delayMix.coerceIn(0f, 0.75f),
            delayFeedback = effects.delayFeedback.coerceIn(0f, 0.82f),
            delayTimeMs = effects.delayTimeMs.coerceIn(80, 900),
            reverbMix = effects.reverbMix.coerceIn(0f, 0.65f),
            reverbSize = effects.reverbSize.coerceIn(0f, 1f),
            reverbDamping = effects.reverbDamping.coerceIn(0f, 1f),
            chorusMix = effects.chorusMix.coerceIn(0f, 0.5f),
            chorusRate = effects.chorusRate.coerceIn(0.10f, 2.5f),
            drive = effects.drive.coerceIn(0f, 0.75f),
            stereoWidth = effects.stereoWidth.coerceIn(0.65f, 1.35f),
            eqLowDb = effects.eqLowDb.coerceIn(-9f, 9f),
            eqMidDb = effects.eqMidDb.coerceIn(-9f, 9f),
            eqHighDb = effects.eqHighDb.coerceIn(-9f, 9f)
        )
        audioEngine.setLayerEffects(
            layerIndex, safe.delayMix, safe.delayFeedback, safe.delayTimeMs,
            safe.reverbMix, safe.reverbSize, safe.reverbDamping,
            safe.chorusMix, safe.chorusRate, safe.drive, safe.stereoWidth,
            safe.eqLowDb, safe.eqMidDb, safe.eqHighDb
        )
        val values = _uiState.value.activePreset.layerEffects.toMutableList().also {
            while (it.size < PerformanceLayerCatalog.LAYER_COUNT) it.add(LayerFxPreset())
            it[layerIndex] = safe
        }
        updateActivePreset { it.copy(layerEffects = values) }
        scheduleLayerMixPersistence()
    }

    private fun scheduleLayerMixPersistence() {
        layerMixPersistJob?.cancel()
        layerMixPersistJob = viewModelScope.launch { delay(350L); persistCurrentState() }
    }

    private fun applyEffectsToEngine(preset: CompanionPreset) {
        audioEngine.setDelayMix(preset.delayMix)
        audioEngine.setDelayFeedback(preset.delayFeedback)
        audioEngine.setDelayTimeMs(preset.delayTimeMs)
        audioEngine.setReverbMix(preset.reverbMix)
        audioEngine.setReverbSize(preset.reverbSize)
        audioEngine.setReverbDamping(preset.reverbDamping)
        audioEngine.setChorusMix(preset.chorusMix)
        audioEngine.setChorusRate(preset.chorusRate)
        audioEngine.setDrive(preset.drive)
        audioEngine.setStereoWidth(preset.stereoWidth)
        audioEngine.setEqualizer(preset.eqLowDb, preset.eqMidDb, preset.eqHighDb)
        for (layer in 0 until PerformanceLayerCatalog.LAYER_COUNT) {
            val fx = preset.layerEffects.getOrNull(layer) ?: LayerFxPreset()
            audioEngine.setLayerEffects(
                layer, fx.delayMix, fx.delayFeedback, fx.delayTimeMs,
                fx.reverbMix, fx.reverbSize, fx.reverbDamping,
                fx.chorusMix, fx.chorusRate, fx.drive, fx.stereoWidth,
                fx.eqLowDb, fx.eqMidDb, fx.eqHighDb
            )
        }
    }

    private fun updateEffects(transform: (CompanionPreset) -> CompanionPreset) {
        updateActivePreset { current -> transform(current).copy(effectSceneId = "custom") }
        val preset = _uiState.value.activePreset
        applyEffectsToEngine(preset)
        _uiState.update { state -> state.copy(
            faderVolumes = List(8) { index -> preset.layerVolumes.getOrNull(index)?.coerceIn(0f, 1f) ?: if (index == 0) 0.85f else 0f },
            delayMix = preset.delayMix,
            delayFeedback = preset.delayFeedback,
            delayTimeMs = preset.delayTimeMs,
            reverbMix = preset.reverbMix,
            reverbSize = preset.reverbSize,
            reverbDamping = preset.reverbDamping,
            chorusMix = preset.chorusMix,
            chorusRate = preset.chorusRate,
            drive = preset.drive,
            stereoWidth = preset.stereoWidth,
            effectSceneId = "custom"
        ) }
        effectPersistJob?.cancel()
        effectPersistJob = viewModelScope.launch {
            delay(500L)
            persistCurrentState()
        }
    }

    fun setDelayMix(mix: Float) = updateEffects { it.copy(delayMix = mix.coerceIn(0f, 0.75f)) }
    fun setDelayFeedback(value: Float) = updateEffects { it.copy(delayFeedback = value.coerceIn(0f, 0.82f)) }
    fun setDelayTimeMs(value: Int) = updateEffects { it.copy(delayTimeMs = value.coerceIn(80, 900), delaySyncEnabled = false) }

    fun setDelaySyncEnabled(enabled: Boolean) {
        val current = _uiState.value.activePreset
        val nextTime = if (enabled) delayTimeForBpm(current.bpm, current.delayDivision) else current.delayTimeMs
        updateEffects { it.copy(delaySyncEnabled = enabled, delayTimeMs = nextTime) }
        _uiState.update { it.copy(statusMessage = if (enabled) "Delay sincronizado a ${current.bpm} BPM" else "Delay em tempo manual") }
    }

    fun setDelayDivision(division: String) {
        val current = _uiState.value.activePreset
        val safeDivision = division.takeIf { it in setOf("1/4", "1/8", "1/8D", "1/4D", "1/16") } ?: "1/4"
        val nextTime = if (current.delaySyncEnabled) delayTimeForBpm(current.bpm, safeDivision) else current.delayTimeMs
        updateEffects { it.copy(delayDivision = safeDivision, delayTimeMs = nextTime) }
    }

    private fun delayTimeForBpm(bpm: Int, division: String): Int {
        val beatMs = 60_000f / bpm.coerceIn(40, 240)
        val multiplier = when (division) { "1/8" -> 0.5f; "1/8D" -> 0.75f; "1/4D" -> 1.5f; "1/16" -> 0.25f; else -> 1f }
        return (beatMs * multiplier).toInt().coerceIn(80, 900)
    }
    fun setReverbMix(mix: Float) = updateEffects { it.copy(reverbMix = mix.coerceIn(0f, 0.65f)) }
    fun setReverbSize(value: Float) = updateEffects { it.copy(reverbSize = value.coerceIn(0f, 1f)) }
    fun setReverbDamping(value: Float) = updateEffects { it.copy(reverbDamping = value.coerceIn(0f, 1f)) }
    fun setChorusMix(value: Float) = updateEffects { it.copy(chorusMix = value.coerceIn(0f, 0.5f)) }
    fun setChorusRate(value: Float) = updateEffects { it.copy(chorusRate = value.coerceIn(0.1f, 2.5f)) }
    fun setDrive(value: Float) = updateEffects { it.copy(drive = value.coerceIn(0f, 0.75f)) }
    fun setStereoWidth(value: Float) = updateEffects { it.copy(stereoWidth = value.coerceIn(0.65f, 1.35f)) }
    fun setEqLow(value: Float) = updateEffects { it.copy(eqLowDb = value.coerceIn(-9f, 9f)) }
    fun setEqMid(value: Float) = updateEffects { it.copy(eqMidDb = value.coerceIn(-9f, 9f)) }
    fun setEqHigh(value: Float) = updateEffects { it.copy(eqHighDb = value.coerceIn(-9f, 9f)) }

    fun applyEffectScene(sceneId: String) {
        val current = lastAudibleScenePreset ?: _uiState.value.activePreset
        val next = when (sceneId) {
            "studio" -> current.copy(delayMix = 0.12f, delayFeedback = 0.22f, delayTimeMs = 300,
                reverbMix = 0.20f, reverbSize = 0.35f, reverbDamping = 0.62f,
                chorusMix = 0.08f, chorusRate = 0.45f, drive = 0.03f, stereoWidth = 1.02f, effectSceneId = "studio")
            "hall" -> current.copy(delayMix = 0.16f, delayFeedback = 0.30f, delayTimeMs = 430,
                reverbMix = 0.48f, reverbSize = 0.88f, reverbDamping = 0.40f,
                chorusMix = 0.06f, chorusRate = 0.35f, drive = 0.02f, stereoWidth = 1.14f, effectSceneId = "hall")
            "worship" -> current.copy(delayMix = 0.26f, delayFeedback = 0.43f, delayTimeMs = 520,
                reverbMix = 0.42f, reverbSize = 0.95f, reverbDamping = 0.30f,
                chorusMix = 0.12f, chorusRate = 0.38f, drive = 0.025f, stereoWidth = 1.18f, effectSceneId = "worship")
            "rock_drive" -> current.copy(delayMix = 0.10f, delayFeedback = 0.26f, delayTimeMs = 285,
                reverbMix = 0.20f, reverbSize = 0.48f, reverbDamping = 0.54f,
                chorusMix = 0.07f, chorusRate = 0.52f, drive = 0.48f, stereoWidth = 1.06f, effectSceneId = "rock_drive")
            "funk_punch" -> current.copy(delayMix = 0.08f, delayFeedback = 0.18f, delayTimeMs = 230,
                reverbMix = 0.14f, reverbSize = 0.32f, reverbDamping = 0.70f,
                chorusMix = 0.14f, chorusRate = 0.62f, drive = 0.34f, stereoWidth = 1.12f, effectSceneId = "funk_punch")
            "vintage" -> current.copy(delayMix = 0.18f, delayFeedback = 0.39f, delayTimeMs = 310,
                reverbMix = 0.25f, reverbSize = 0.55f, reverbDamping = 0.72f,
                chorusMix = 0.34f, chorusRate = 0.42f, drive = 0.24f, stereoWidth = 1.02f, effectSceneId = "vintage")
            "ambient" -> current.copy(delayMix = 0.35f, delayFeedback = 0.63f, delayTimeMs = 720,
                reverbMix = 0.56f, reverbSize = 1.0f, reverbDamping = 0.32f,
                chorusMix = 0.28f, chorusRate = 0.25f, drive = 0.035f, stereoWidth = 1.30f, effectSceneId = "ambient")
            "worship_wide" -> current.copy(delayMix = 0.28f, delayFeedback = 0.44f, delayTimeMs = 560,
                reverbMix = 0.52f, reverbSize = 0.98f, reverbDamping = 0.30f,
                chorusMix = 0.20f, chorusRate = 0.28f, drive = 0.025f, stereoWidth = 1.34f, effectSceneId = "worship_wide")
            "estacoes_live" -> current.copy(delayMix = 0.24f, delayFeedback = 0.38f, delayTimeMs = 395,
                reverbMix = 0.40f, reverbSize = 0.90f, reverbDamping = 0.34f,
                chorusMix = 0.17f, chorusRate = 0.32f, drive = 0.025f, stereoWidth = 1.28f, effectSceneId = "estacoes_live")
            "sertanejo" -> current.copy(delayMix = 0.10f, delayFeedback = 0.22f, delayTimeMs = 270,
                reverbMix = 0.22f, reverbSize = 0.38f, reverbDamping = 0.66f,
                chorusMix = 0.05f, chorusRate = 0.55f, drive = 0.055f, stereoWidth = 1.06f, effectSceneId = "sertanejo")
            "urban" -> current.copy(delayMix = 0.16f, delayFeedback = 0.32f, delayTimeMs = 420,
                reverbMix = 0.14f, reverbSize = 0.26f, reverbDamping = 0.76f,
                chorusMix = 0.08f, chorusRate = 0.22f, drive = 0.42f, stereoWidth = 1.16f, effectSceneId = "urban")
            else -> current.copy(delayMix = 0f, delayFeedback = 0.28f, delayTimeMs = 360,
                reverbMix = 0f, reverbSize = 0.55f, reverbDamping = 0.45f,
                chorusMix = 0f, chorusRate = 0.65f, drive = 0f, stereoWidth = 1.0f, effectSceneId = "clean")
        }
        val eqPreset = when (sceneId) {
            "worship", "worship_wide" -> next.copy(eqLowDb = 0.8f, eqMidDb = -0.8f, eqHighDb = 1.6f)
            "estacoes_live" -> next.copy(eqLowDb = 0.4f, eqMidDb = -0.4f, eqHighDb = 1.3f)
            "hall" -> next.copy(eqLowDb = 0.5f, eqMidDb = -0.6f, eqHighDb = 0.2f)
            "rock_drive", "funk_punch" -> next.copy(eqLowDb = 1.0f, eqMidDb = 1.2f, eqHighDb = 0.4f)
            "urban" -> next.copy(eqLowDb = 1.4f, eqMidDb = 0.2f, eqHighDb = 0.8f)
            "ambient" -> next.copy(eqLowDb = 0.7f, eqMidDb = -1.0f, eqHighDb = 1.8f)
            "vintage" -> next.copy(eqLowDb = 0.8f, eqMidDb = 0.4f, eqHighDb = -1.2f)
            else -> next.copy(eqLowDb = 0f, eqMidDb = 0f, eqHighDb = 0f)
        }
        val scenePreset = if (current.delaySyncEnabled) eqPreset.copy(delayTimeMs = delayTimeForBpm(current.bpm, current.delayDivision)) else eqPreset
        sceneTransitionJob?.cancel()
        updateActivePreset { scenePreset }
        val from = current
        sceneTransitionJob = viewModelScope.launch {
            val steps = 16
            for (step in 1..steps) {
                val t = step.toFloat() / steps
                val frame = scenePreset.copy(
                    delayMix = StudioFeatureLogic.interpolate(from.delayMix, scenePreset.delayMix, t),
                    delayFeedback = StudioFeatureLogic.interpolate(from.delayFeedback, scenePreset.delayFeedback, t),
                    delayTimeMs = StudioFeatureLogic.interpolate(from.delayTimeMs.toFloat(), scenePreset.delayTimeMs.toFloat(), t).toInt(),
                    reverbMix = StudioFeatureLogic.interpolate(from.reverbMix, scenePreset.reverbMix, t),
                    reverbSize = StudioFeatureLogic.interpolate(from.reverbSize, scenePreset.reverbSize, t),
                    reverbDamping = StudioFeatureLogic.interpolate(from.reverbDamping, scenePreset.reverbDamping, t),
                    chorusMix = StudioFeatureLogic.interpolate(from.chorusMix, scenePreset.chorusMix, t),
                    chorusRate = StudioFeatureLogic.interpolate(from.chorusRate, scenePreset.chorusRate, t),
                    drive = StudioFeatureLogic.interpolate(from.drive, scenePreset.drive, t),
                    stereoWidth = StudioFeatureLogic.interpolate(from.stereoWidth, scenePreset.stereoWidth, t),
                    eqLowDb = StudioFeatureLogic.interpolate(from.eqLowDb, scenePreset.eqLowDb, t),
                    eqMidDb = StudioFeatureLogic.interpolate(from.eqMidDb, scenePreset.eqMidDb, t),
                    eqHighDb = StudioFeatureLogic.interpolate(from.eqHighDb, scenePreset.eqHighDb, t)
                )
                lastAudibleScenePreset = frame
                applyEffectsToEngine(frame)
                _uiState.update { state -> state.copy(
                    delayMix = frame.delayMix, delayFeedback = frame.delayFeedback, delayTimeMs = frame.delayTimeMs,
                    reverbMix = frame.reverbMix, reverbSize = frame.reverbSize, reverbDamping = frame.reverbDamping,
                    chorusMix = frame.chorusMix, chorusRate = frame.chorusRate,
                    drive = frame.drive, stereoWidth = frame.stereoWidth,
                    effectSceneId = scenePreset.effectSceneId,
                    statusMessage = if (step == steps) "Cena FX ${sceneId.uppercase()} aplicada" else "Transição FX · ${sceneId.uppercase()}"
                ) }
                if (step != steps) delay(25L)
            }
            lastAudibleScenePreset = scenePreset
            effectPersistJob?.cancel()
            effectPersistJob = launch { delay(150L); persistCurrentState() }
        }
    }

    fun setOctaveShift(octaves: Int) {
        val clamped = octaves.coerceIn(-3, 3)
        audioEngine.setOctaveShift(clamped)
        updateActivePreset { it.copy(octaveShift = clamped) }
        persistCurrentState()
    }

    fun loadPadWav(padIndex: Int, uri: Uri, displayName: String) {
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val ok = audioEngine.loadPadWavFromUri(getApplication(), padIndex, uri)
        if (!ok) {
            _uiState.update { it.copy(statusMessage = "WAV inválido no Pad ${padIndex + 1}") }
            return
        }
        updatePad(padIndex) {
            it.copy(wavUriString = uri.toString(), label = displayName.substringBeforeLast('.').take(12))
        }
        persistCurrentState()
        _uiState.update { it.copy(statusMessage = "Sample carregado no Pad ${padIndex + 1}") }
    }

    /** Imports a WAV pack into the selected named kit, preserving its samples independently from other kits. */
    fun loadPadWavPack(kitId: String, files: List<Pair<Uri, String>>) {
        if (files.isEmpty()) return
        val kit = DrumKitCatalog.byId(kitId)
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val assigned = linkedMapOf<Int, PadPackSample>()
            val failed = mutableListOf<String>()
            val skipped = mutableListOf<String>()
            val ordered = files.take(64)
            ordered.forEach { (uri, displayName) ->
                coroutineContext.ensureActive()
                val suggested = DrumKitCatalog.suggestedPadIndexForFile(kitId, displayName)
                val padIndex = suggested?.takeIf { it !in assigned }
                    ?: (0 until 16).firstOrNull { it !in assigned }
                if (padIndex == null) {
                    skipped += displayName
                    return@forEach
                }
                runCatching {
                    app.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val loaded = audioEngine.loadPadWavFromUri(app, padIndex, uri)
                if (!loaded) {
                    failed += displayName
                    return@forEach
                }
                val label = displayName.substringBeforeLast('.').trim().ifBlank { "PAD ${padIndex + 1}" }
                    .uppercase().take(16)
                assigned[padIndex] = PadPackSample(kitId, padIndex, label, uri.toString())
            }
            if (assigned.isNotEmpty()) {
                updateActivePreset { current ->
                    val kept = current.padPackSamples.filterNot { it.kitId == kitId }
                    current.copy(padPackSamples = kept + assigned.values.toList())
                }
                persistCurrentState()
            }
            withContext(Dispatchers.Main) {
                val summary = buildString {
                    append("${assigned.size} WAV(s) importados para ${kit.name}")
                    if (failed.isNotEmpty()) append(" · ${failed.size} arquivo(s) inválido(s)")
                    if (skipped.isNotEmpty()) append(" · ${skipped.size} ignorado(s)")
                    if (assigned.isEmpty()) append(" · nenhum WAV compatível foi carregado")
                }
                _uiState.update { it.copy(statusMessage = summary) }
            }
        }
    }

    fun setPadVolume(padIndex: Int, volume: Float) {
        val clamped = volume.coerceIn(0f, 1.5f)
        audioEngine.setPadVolume(padIndex, clamped)
        updatePad(padIndex) { it.copy(volume = clamped) }
        persistCurrentState()
    }

    fun setPadPlaybackMode(padIndex: Int, mode: String) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val safeMode = mode.takeIf { it in setOf("ONE_SHOT", "HOLD", "LOOP") } ?: "ONE_SHOT"
        audioEngine.setPadPlaybackMode(padIndex, safeMode.toNativePadMode())
        updatePad(padIndex) { it.copy(playbackMode = safeMode) }
        persistCurrentState()
        _uiState.update { it.copy(statusMessage = "Pad ${padIndex + 1}: ${safeMode.padModeLabel()}") }
    }

    fun setPadTrimRange(padIndex: Int, start: Float, end: Float) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val safeStart = start.coerceIn(0f, 0.94f)
        val safeEnd = end.coerceIn(safeStart + 0.05f, 1f)
        audioEngine.setPadTrim(padIndex, safeStart, safeEnd)
        updatePad(padIndex) { it.copy(trimStart = safeStart, trimEnd = safeEnd) }
        persistCurrentState()
    }

    fun updatePadSettings(
        padIndex: Int,
        mode: String,
        start: Float,
        end: Float,
        normalize: Boolean,
        effects: LayerFxPreset
    ) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val safeMode = mode.takeIf { it in setOf("ONE_SHOT", "HOLD", "LOOP") } ?: "ONE_SHOT"
        val safeStart = start.coerceIn(0f, 0.94f)
        val safeEnd = end.coerceIn(safeStart + 0.05f, 1f)
        val safeEffects = effects.normalized()
        audioEngine.setPadPlaybackMode(padIndex, safeMode.toNativePadMode())
        audioEngine.setPadTrim(padIndex, safeStart, safeEnd)
        audioEngine.setPadNormalize(padIndex, normalize)
        audioEngine.setPadEffects(padIndex, safeEffects)
        updatePad(padIndex) {
            it.copy(
                playbackMode = safeMode,
                trimStart = safeStart,
                trimEnd = safeEnd,
                normalize = normalize,
                effects = safeEffects
            )
        }
        persistCurrentState()
        _uiState.update { it.copy(statusMessage = "FX individuais salvos no Pad ${padIndex + 1}") }
    }

    fun releasePad(padIndex: Int) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIndex } ?: return
        // Chromatic pads and LOOP pads intentionally latch until the next tap.
        if (state.activePreset.padKitId != "chromatic_pad" && pad.playbackMode == "HOLD") {
            val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
            audioEngine.noteOff(state.padMidiChannel - 1, note)
            releasePadFeedback(padIndex)
        }
    }

    /** Immediately releases all local synth voices and latched chromatic pads. */

    /** Reopens the Oboe stream after Android/USB route changes while preserving the loaded synth and samples. */
    fun testAudioOutput() {
        val note = (84 downTo 76).firstOrNull { it !in _uiState.value.activeNotes } ?: 84
        _uiState.update { it.copy(statusMessage = "Enviando tom de teste pela saída selecionada…") }
        viewModelScope.launch(Dispatchers.IO) {
            val started = runCatching { audioEngine.start() }.getOrDefault(false)
            if (!started) {
                _uiState.update { it.copy(audioEngineRunning = false, statusMessage = "Motor de áudio indisponível. Use REABRIR ÁUDIO e tente novamente.") }
                return@launch
            }
            audioEngine.noteOn(0, note, 100)
            _uiState.update { it.copy(audioEngineRunning = true, statusMessage = "Tom de teste enviado. Confirme se ouviu na saída selecionada.") }
            delay(320L)
            audioEngine.noteOff(0, note)
        }
    }

    fun testLedOutput() {
        val state = _uiState.value
        if (!state.isMidiConnected) {
            _uiState.update { it.copy(statusMessage = "Conecte o SMK-37 por MIDI antes de testar os LEDs físicos.") }
            return
        }
        val original = Color(state.activePreset.pads.firstOrNull { it.padIndex == 0 }?.colorHex ?: 0xFFF2B968)
        val testColor = Color(0xFF4DA3FF)
        Smk37RgbProtocol.buildPadColorMessages(0, testColor).forEach { message ->
            rgbWriteQueue.trySend(message)
        }
        _uiState.update { it.copy(statusMessage = "Teste RGB enviado ao PAD 1. A cor será restaurada automaticamente.") }
        viewModelScope.launch {
            delay(850L)
            Smk37RgbProtocol.buildPadColorMessages(0, original).forEach { message ->
                rgbWriteQueue.trySend(message)
            }
        }
    }

    fun buildDiagnosticsReport(): String {
        val state = _uiState.value
        val preset = state.activePreset
        val generatedAt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        return buildString {
            appendLine("SMK37 COMPANION — RELATÓRIO DE DIAGNÓSTICO")
            appendLine("Gerado em: $generatedAt")
            appendLine("Versão: 4.0.2 (versionCode 38)")
            appendLine()
            appendLine("[CONEXÃO MIDI]")
            appendLine("Conectado: ${state.isMidiConnected}")
            appendLine("Dispositivo: ${state.connectedDeviceName ?: "Não identificado"}")
            appendLine("USB MIDI habilitado: ${state.usbMidiEnabled}")
            appendLine("Última mensagem: ${state.lastMidiInputMessage}")
            appendLine()
            appendLine("[ÁUDIO]")
            appendLine("Motor ativo: ${state.audioEngineRunning}")
            appendLine("Rota automática: saída USB identificada como SMK/M-VAVE quando presente; caso contrário, rota padrão do Android.")
            appendLine("Confirmação física da saída/P2: requer teste manual.")
            appendLine()
            appendLine("[PRESET E CONTROLES]")
            appendLine("Preset: ${preset.name}")
            appendLine("Kit de pads: ${preset.padKitId}")
            appendLine("Pads configurados: ${preset.pads.size}")
            appendLine("Canal MIDI dos pads: ${state.padMidiChannel}")
            appendLine("Nota-base dos pads: ${state.padBaseNote}")
            appendLine("Programas das camadas: ${preset.layerPrograms}")
            appendLine("Volumes das camadas: ${preset.layerVolumes}")
            appendLine("Faders CC: ${state.faderCcNumbers}")
            appendLine("Knobs K1-K8: ${state.globalMidiBindings}")
            appendLine("Modo sequenciador ativo: ${preset.activeSequencerPattern + 1}")
            appendLine()
            appendLine("[HISTÓRICO MIDI — EVENTOS REAIS]")
            if (state.midiEventLog.isEmpty()) appendLine("Nenhum evento recebido nesta sessão.")
            else state.midiEventLog.forEach(::appendLine)
            appendLine()
            appendLine("[LIMITES DESTE RELATÓRIO]")
            appendLine("O relatório registra o estado interno e os eventos MIDI observados pelo aplicativo.")
            appendLine("Não mede latência acústica, não confirma o áudio no conector P2, nem confirma LEDs ou controles físicos sem teste no teclado.")
        }
    }

    fun restartAudioEngine() {
        if (audioRestartJob?.isActive == true) return
        _uiState.update { it.copy(audioEngineRunning = false, statusMessage = "Recuperando a saída de áudio…") }
        audioRestartJob = viewModelScope.launch(Dispatchers.IO) {
            audioEngine.allNotesOff()
            audioEngine.stop()
            val started = audioEngine.start()
            if (started) {
                val state = _uiState.value
                applyPresetToEngine(state.activePreset)
                audioEngine.setPadMidiConfig(state.padMidiChannel - 1, state.padBaseNote)
                audioEngine.setAmbientEnabled(state.ambienceEnabled)
            }
            _uiState.update {
                it.copy(
                    audioEngineRunning = started,
                    statusMessage = if (started) "Saída de áudio reaberta. O SoundFont e os kits carregados foram preservados." else "Não foi possível reabrir o áudio. Verifique a saída USB e o áudio do Android."
                )
            }
        }
    }

    fun panicStop() {
        stopAppArpeggiator(clearHeld = true)
        sequencerJob?.cancel()
        sequencerJob = null
        _uiState.update { it.copy(sequencerPlaying = false, sequencerStep = -1) }
        chordNotesByInput.clear()
        audioEngine.allNotesOff()
        latchedChromaticPads.clear()
        loopingPadFlashes.toList().forEach(::releasePadFeedback)
        heldPadFlashes.toList().forEach(::releasePadFeedback)
        _uiState.update { it.copy(activeNotes = emptySet(), statusMessage = "Pânico executado · todas as notas foram interrompidas") }
    }

    fun triggerVirtualKeyDown(midiNote: Int, velocity: Int = 105) {
        performanceNoteOn(0, midiNote, velocity)
    }

    fun triggerVirtualKeyUp(midiNote: Int) {
        performanceNoteOff(0, midiNote)
    }

    private val latchedChromaticPads = mutableSetOf<Int>()

    fun triggerPad(padIndex: Int, velocity: Int = 115) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val channel = state.padMidiChannel - 1
        val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
        val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIndex }
        val playbackMode = pad?.playbackMode ?: "ONE_SHOT"
        val chromatic = state.activePreset.padKitId == "chromatic_pad"
        if (chromatic) {
            if (latchedChromaticPads.remove(padIndex)) {
                audioEngine.noteOff(channel, note)
                releasePadFeedback(padIndex)
                return
            } else {
                audioEngine.noteOn(channel, note, velocity)
                latchedChromaticPads.add(padIndex)
                flashPadVisual(padIndex, hold = true)
                if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIndex, hold = true)
                return
            }
        }

        audioEngine.noteOn(channel, note, velocity)
        if (playbackMode == "LOOP") {
            if (loopingPadFlashes.remove(padIndex)) {
                releasePadFeedback(padIndex)
            } else {
                loopingPadFlashes.add(padIndex)
                flashPadVisual(padIndex, hold = true)
                if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIndex, hold = true)
            }
        } else {
            val hold = playbackMode == "HOLD"
            flashPadVisual(padIndex, hold = hold)
            if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIndex, hold = hold)
        }
    }

    fun setPadMidiChannel(channel: Int) {
        val value = channel.coerceIn(1, 16)
        val state = _uiState.value
        _uiState.update { it.copy(padMidiChannel = value) }
        audioEngine.setPadMidiConfig(value - 1, state.padBaseNote)
        viewModelScope.launch { dataStore.savePadMidiConfig(value, state.padBaseNote) }
    }

    fun setPadBaseNote(note: Int) {
        val value = note.coerceIn(0, 112)
        val state = _uiState.value
        _uiState.update { it.copy(padBaseNote = value) }
        audioEngine.setPadMidiConfig(state.padMidiChannel - 1, value)
        viewModelScope.launch { dataStore.savePadMidiConfig(state.padMidiChannel, value) }
    }

    fun setRgbMode(mode: RgbLightingMode) {
        stopRgbAnimations(clearQueue = true)
        val previewFrames = if (mode.isAnimated && !mode.usesColorFrames) framesForMode(mode) else emptyList()
        val previewColorFrames = if (mode.usesColorFrames) framesForColorMode(mode) else emptyList()
        updateActivePreset { it.copy(rgbMode = mode) }
        _uiState.update { it.copy(rgbPreviewFrames = previewFrames, rgbPreviewColorFrames = previewColorFrames) }
        persistCurrentState()
        if (isAnimatedRgbMode(mode)) {
            startRgbModeAnimation()
        } else {
            pushCurrentRgbStateToDevice()
        }
    }

    fun setStudioPreferences(preferences: StudioPreferences) {
        val normalized = preferences.normalized()
        val previous = _uiState.value.studioPreferences
        if (previous == normalized) return
        _uiState.update { it.copy(studioPreferences = normalized) }
        studioPreferencesPersistJob?.cancel()
        studioPreferencesPersistJob = viewModelScope.launch {
            delay(300L)
            dataStore.saveStudioPreferences(normalized)
        }
        if (previous.tuningReferenceHz != normalized.tuningReferenceHz) {
            audioEngine.setPitchBend(StudioFeatureLogic.combinedPitchBend(8192, normalized.tuningReferenceHz))
        }
        if (!previous.energySaver && normalized.energySaver) {
            stopRgbAnimations(clearQueue = true)
            if (_uiState.value.isMidiConnected) pushCurrentRgbStateToDevice()
        } else if (previous.energySaver && !normalized.energySaver) {
            if (_uiState.value.isMidiConnected && isAnimatedRgbMode(_uiState.value.activePreset.rgbMode)) startRgbModeAnimation()
        }
    }

    private fun setPhysicalFaderVolume(faderIndex: Int, rawValue: Int) {
        if (faderIndex !in 0..3) return
        val state = _uiState.value
        val targetLayer = state.faderLayerTargets.getOrNull(faderIndex) ?: faderIndex
        val curve = state.studioPreferences.faderCurves.getOrNull(faderIndex) ?: FaderCurve.LINEAR
        val shaped = FaderCurve.apply(rawValue, curve)
        setPerformanceLayerVolume(targetLayer, (shaped * 127f).toInt().coerceIn(0, 127))
    }

    private fun applyConfiguredPedal(channel: Int, rawValue: Int) {
        val preferences = _uiState.value.studioPreferences
        val value = rawValue.coerceIn(0, 127)
        when (preferences.pedalAction) {
            PedalAction.SUSTAIN -> audioEngine.controlChange(channel, 64, value)
            PedalAction.MASTER_VOLUME -> setMasterVolume(value / 127f)
            PedalAction.MODULATION -> {
                audioEngine.controlChange(channel, 1, value)
                _uiState.update { it.copy(modulationValue = value, lastMidiInputMessage = "Pedal · modulação $value/127") }
            }
            PedalAction.AMBIENCE -> setAmbienceEnabled(value >= 64)
            PedalAction.LAYER_VOLUME -> setPerformanceLayerVolume(_uiState.value.patchTargetLayer, value)
        }
        if (preferences.pedalAction != PedalAction.MODULATION) {
            _uiState.update { it.copy(lastMidiInputMessage = "Pedal · CC ${preferences.pedalCcNumber} · ${preferences.pedalAction} · $value/127") }
        }
    }

    fun updateSongPreset(updatedPreset: CompanionPreset) {
        val safe = updatedPreset.copy(
            songKey = updatedPreset.songKey.take(8),
            chordSheet = updatedPreset.chordSheet.take(8000),
            transposeSemitones = updatedPreset.transposeSemitones.coerceIn(-12, 12),
            songParts = updatedPreset.songParts.take(16).map { part ->
                part.copy(name = part.name.take(48), layerIndex = part.layerIndex.coerceIn(0, 7), chordText = part.chordText.take(500))
            }
        )
        if (safe.id != _uiState.value.activePresetId) return
        updateActivePreset { current -> if (current.id == safe.id) safe else current }
        songMetadataPersistJob?.cancel()
        songMetadataPersistJob = viewModelScope.launch { delay(350L); persistCurrentState() }
    }

    fun registerRhythmTap() {
        val bpm = _uiState.value.activePreset.bpm.coerceIn(40, 240)
        val now = SystemClock.elapsedRealtime()
        val taps = synchronized(rhythmTapTimes) {
            val last = rhythmTapTimes.lastOrNull()
            if (last != null && now - last > (60_000.0 / bpm * 2.5).toLong()) rhythmTapTimes.clear()
            rhythmTapTimes += now
            while (rhythmTapTimes.size > 12) rhythmTapTimes.removeAt(0)
            rhythmTapTimes.toList()
        }
        val assessment = StudioFeatureLogic.rhythmAssessment(taps, bpm)
        _uiState.update { it.copy(rhythmTapCount = taps.size, rhythmAccuracyPercent = assessment?.accuracyPercent, rhythmAverageErrorMs = assessment?.averageErrorMs) }
    }

    fun setBpm(bpm: Int) {
        synchronized(rhythmTapTimes) { rhythmTapTimes.clear() }
        _uiState.update { it.copy(rhythmTapCount = 0, rhythmAccuracyPercent = null, rhythmAverageErrorMs = null) }
        val clamped = bpm.coerceIn(40, 240)
        val current = _uiState.value.activePreset
        val syncedDelay = if (current.delaySyncEnabled) delayTimeForBpm(clamped, current.delayDivision) else current.delayTimeMs
        updateActivePreset { it.copy(bpm = clamped, delayTimeMs = syncedDelay) }
        if (current.delaySyncEnabled) audioEngine.setDelayTimeMs(syncedDelay)
        persistCurrentState()
        // The BPM animation loop reads the latest tempo on each step; do not restart
        // or pile up pending USB packets while the slider is being dragged.
    }

    fun toggleSoundFontFavorite(programIndex: Int) {
        if (programIndex !in 0..4095) return
        updateActivePreset { preset ->
            val favorites = preset.favoriteSoundFontPrograms.toMutableSet()
            if (!favorites.add(programIndex)) favorites.remove(programIndex)
            preset.copy(favoriteSoundFontPrograms = favorites.sorted())
        }
        persistCurrentState()
    }

    fun toggleRgbFavorite(mode: RgbLightingMode) {
        val ids = _uiState.value.rgbFavoriteModeIds.toMutableSet()
        if (!ids.add(mode.name)) ids.remove(mode.name)
        _uiState.update { it.copy(rgbFavoriteModeIds = ids) }
        viewModelScope.launch { dataStore.saveRgbFavoriteModeIds(ids) }
    }

    fun completeOnboarding() {
        _uiState.update { it.copy(onboardingComplete = true) }
        viewModelScope.launch { dataStore.saveOnboardingComplete(true) }
    }

    suspend fun exportBackupJson(): String = dataStore.exportBackupJson()

    suspend fun importBackupJson(rawJson: String) {
        runCatching { dataStore.importBackupJson(rawJson) }
            .onSuccess { _uiState.update { it.copy(statusMessage = "Backup importado. Presets e configurações restaurados.") } }
            .onFailure { error ->
                android.util.Log.e("SMK37Backup", "Backup import failed", error)
                _uiState.update { it.copy(statusMessage = "Não foi possível importar este backup. Confira se o arquivo é do SMK37 Companion.") }
            }
    }

    fun loadOptionalEagleSample(padIndex: Int) {
        if (padIndex !in listOf(10, 11)) return
        val relativePath = if (padIndex == 10) "drumkits/eagle_call.wav" else "drumkits/eagle_call_reverb.wav"
        val loaded = runCatching { audioEngine.loadPadWavFromAsset(getApplication(), padIndex, relativePath) }.getOrDefault(false)
        if (!loaded) {
            _uiState.update { it.copy(statusMessage = "Não foi possível carregar o sample opcional. Verifique o arquivo e o espaço disponível.") }
            return
        }
        updatePad(padIndex) { it.copy(wavUriString = "asset://$relativePath", label = "Águia · CC BY 3.0") }
        persistCurrentState()
        _uiState.update { it.copy(statusMessage = "Sample opcional carregado no Pad ${padIndex + 1}. Crédito: Bubulcus · CC BY 3.0.") }
    }

    fun setStartupSoundEnabled(enabled: Boolean) {
        _uiState.update { it.copy(startupSoundEnabled = enabled) }
        viewModelScope.launch { dataStore.saveStartupSoundEnabled(enabled) }
    }

    fun setPadColor(padIndex: Int, color: Color) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val argb = color.toArgb().toLong() and 0xFFFFFFFFL
        updatePad(padIndex) { it.copy(colorHex = argb) }
        persistCurrentState()
        enqueuePadColor(padIndex, color)
    }

    fun applyPaletteToAllPads(color: Color) {
        val argb = color.toArgb().toLong() and 0xFFFFFFFFL
        updateActivePreset { preset ->
            preset.copy(pads = preset.pads.map { it.copy(colorHex = argb) })
        }
        persistCurrentState()
        for (i in 0 until Smk37RgbProtocol.PAD_COUNT) enqueuePadColor(i, color)
    }

    private data class LedAccent(val component: Int, val originalValue: Int, val highlightValue: Int)

    private fun isAnimatedRgbMode(mode: RgbLightingMode): Boolean = mode.isAnimated

    private fun maybeStartStartupRgbAnimation() {
        if (_uiState.value.studioPreferences.energySaver) return
        if (!_uiState.value.isMidiConnected || _uiState.value.presets.isEmpty()) return
        if (startupAnimationDoneForConnection || startupRgbJob?.isActive == true) return
        startupAnimationDoneForConnection = true
        startStartupRgbAnimation()
    }

    /** One-byte LED accent keeps each hardware write inside the measured 100 ms safety window. */
    private fun accentForPad(padIndex: Int, mode: RgbLightingMode): LedAccent {
        val pad = _uiState.value.activePreset.pads.firstOrNull { it.padIndex == padIndex }
        val color = Color(pad?.colorHex ?: 0xFFF2B968)
        val values = intArrayOf(
            (color.red * 255f).toInt().coerceIn(0, 255),
            (color.green * 255f).toInt().coerceIn(0, 255),
            (color.blue * 255f).toInt().coerceIn(0, 255)
        )
        val component = when (mode) {
            RgbLightingMode.RAINBOW -> padIndex % 3
            RgbLightingMode.BPM_PULSE -> (padIndex + 1) % 3
            else -> (0..2).maxByOrNull { channel ->
                val value = values[channel]
                if (value < 128) 255 - value else value
            } ?: 1
        }
        val original = values[component]
        val highlight = if (original < 128) 255 else 0
        return LedAccent(component, original, highlight)
    }

    private fun enqueuePadColorComponent(padIndex: Int, component: Int, value: Int) {
        if (!_uiState.value.isMidiConnected || padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        rgbWriteQueue.trySend(Smk37RgbProtocol.buildPadComponentMessage(padIndex, component, value))
    }

    private fun startStartupRgbAnimation() {
        if (!_uiState.value.isMidiConnected) return
        startupRgbJob?.cancel()
        rgbAnimationJob?.cancel()
        val originalColors = currentPresetColors()
        val welcomeFrames = framesForColorMode(RgbLightingMode.HEART_DUOTONE)
        startupRgbJob = viewModelScope.launch(Dispatchers.IO) {
            val displayed = originalColors.toMutableMap()
            physicalHighlightMode = RgbLightingMode.HEART_DUOTONE

            // Abertura cinematográfica: primeiro deixa a matriz inteira realmente preta,
            // depois desenha o coração de duas cores, alterna as cores e restaura o preset.
            applyColorFrame(displayed, emptyMap(), originalColors, holdMs = 300L)
            if (!isActive || !_uiState.value.isMidiConnected) return@launch
            applyColorFrame(displayed, welcomeFrames[1], originalColors, holdMs = 850L)
            if (!isActive || !_uiState.value.isMidiConnected) return@launch
            applyColorFrame(displayed, welcomeFrames[2], originalColors, holdMs = 900L)
            if (!isActive || !_uiState.value.isMidiConnected) return@launch
            applyColorFrame(displayed, originalColors, originalColors, holdMs = 180L)

            physicalHighlightedPads = emptySet()
            _uiState.update { it.copy(animatedPadIndex = null) }
            if (isActive && _uiState.value.isMidiConnected) startRgbModeAnimation()
        }
    }

    private fun currentPresetColors(): Map<Int, Long> =
        _uiState.value.activePreset.pads.associate { it.padIndex to it.colorHex }

    /**
     * Sends only RGB components whose values actually change. Each byte still travels
     * through the serialized 100 ms USB queue used by the stock Pro v15 protocol.
     */
    private fun enqueueRgbColorDiff(padIndex: Int, fromArgb: Long, toArgb: Long): Int {
        val from = intArrayOf(
            ((fromArgb ushr 16) and 0xFF).toInt(),
            ((fromArgb ushr 8) and 0xFF).toInt(),
            (fromArgb and 0xFF).toInt()
        )
        val to = intArrayOf(
            ((toArgb ushr 16) and 0xFF).toInt(),
            ((toArgb ushr 8) and 0xFF).toInt(),
            (toArgb and 0xFF).toInt()
        )
        var packets = 0
        for (component in 0..2) {
            if (from[component] != to[component]) {
                enqueuePadColorComponent(padIndex, component, to[component])
                packets++
            }
        }
        return packets
    }

    /**
     * Applies a full 2x8 colour frame. Omitted pads are set to pure black, not restored
     * to their preset colours. The returned wait includes the full USB queue budget.
     */
    private suspend fun applyColorFrame(
        displayedColors: MutableMap<Int, Long>,
        targetColors: Map<Int, Long>,
        originalColors: Map<Int, Long>,
        holdMs: Long
    ) {
        val black = 0xFF000000L
        var queuedPackets = 0
        for (padIndex in 0 until Smk37RgbProtocol.PAD_COUNT) {
            val from = displayedColors[padIndex] ?: originalColors[padIndex] ?: 0xFFF2B968L
            val target = targetColors[padIndex] ?: black
            if (from != target) {
                queuedPackets += enqueueRgbColorDiff(padIndex, from, target)
                displayedColors[padIndex] = target
            }
        }
        physicalHighlightedPads = (0 until Smk37RgbProtocol.PAD_COUNT)
            .filter { displayedColors[it] != (originalColors[it] ?: 0xFFF2B968L) }
            .toSet()
        _uiState.update { it.copy(animatedPadIndex = targetColors.keys.firstOrNull()) }
        delay(holdMs + queuedPackets * 112L + 35L)
    }

    /** Explicit colour maps for the real two-row-by-eight-pad hardware layout. */
    private fun framesForColorMode(mode: RgbLightingMode): List<Map<Int, Long>> {
        val white = 0xFFFFFFFFL
        val blue = 0xFF159EFFL
        val deepBlue = 0xFF0757D5L
        val yellow = 0xFFFFC928L
        val blackFrame = emptyMap<Int, Long>()
        val heartTop = listOf(1, 2, 5, 6)
        val heartBottom = listOf(10, 11, 12, 13)

        fun heart(topColor: Long, bottomColor: Long): Map<Int, Long> = buildMap {
            heartTop.forEach { put(it, topColor) }
            heartBottom.forEach { put(it, bottomColor) }
        }

        fun binaryFrame(topMask: Int, bottomMask: Int): Map<Int, Long> = buildMap {
            for (column in 0..7) {
                if ((topMask and (1 shl column)) != 0) put(column, blue)
                if ((bottomMask and (1 shl column)) != 0) put(column + 8, white)
            }
        }

        val checker = (0 until 16).associate { index ->
            val row = index / 8
            val column = index % 8
            index to if ((row + column) % 2 == 0) yellow else blue
        }
        val inverseChecker = checker.mapValues { (_, color) -> if (color == yellow) blue else yellow }

        return when (mode) {
            RgbLightingMode.HEART_STENCIL -> listOf(
                blackFrame, heart(white, white), blackFrame, heart(white, white), blackFrame
            )
            RgbLightingMode.HEART_DUOTONE -> listOf(
                blackFrame, heart(blue, yellow), heart(yellow, blue), blackFrame
            )
            RgbLightingMode.HEART_PULSE_COLOR -> listOf(
                heart(white, white), blackFrame, heart(yellow, blue), blackFrame,
                heart(white, white), blackFrame
            )
            RgbLightingMode.CODE_RAIN -> (0..7).map { column ->
                mapOf(column to white, column + 8 to blue)
            } + (6 downTo 0).map { column -> mapOf(column to white, column + 8 to blue) } +
                listOf(blackFrame)
            RgbLightingMode.CODE_BINARY -> listOf(
                binaryFrame(0b10101010, 0b01010101),
                binaryFrame(0b11001100, 0b00110011),
                blackFrame,
                binaryFrame(0b11110000, 0b00001111),
                binaryFrame(0b00001111, 0b11110000),
                blackFrame
            )
            RgbLightingMode.DUAL_COLOR_WAVE -> (0..7).map { column ->
                buildMap {
                    put(column, white)
                    put(column + 8, blue)
                    if (column > 0) {
                        put(column - 1, blue)
                        put(column + 7, white)
                    }
                }
            } + (6 downTo 0).map { column ->
                buildMap {
                    put(column, white)
                    put(column + 8, blue)
                    if (column < 7) {
                        put(column + 1, blue)
                        put(column + 9, white)
                    }
                }
            } + listOf(blackFrame)
            RgbLightingMode.GOLD_BLUE_CHECKER -> listOf(
                blackFrame, checker, inverseChecker, blackFrame
            )
            RgbLightingMode.WHITE_SCANNER -> (0 until 16).map { pad -> mapOf(pad to white) } +
                (14 downTo 1).map { pad -> mapOf(pad to white) } + listOf(blackFrame)
            RgbLightingMode.MATRIX_CODE -> listOf(
                binaryFrame(0b10010010, 0b00101101),
                binaryFrame(0b01001001, 0b10010110),
                binaryFrame(0b00100100, 0b01011011),
                binaryFrame(0b11100001, 0b00011110),
                blackFrame
            )
            else -> listOf(blackFrame)
        }
    }

    private fun startColorFrameAnimation(mode: RgbLightingMode) {
        val originalColors = currentPresetColors()
        val frames = _uiState.value.rgbPreviewColorFrames.ifEmpty { framesForColorMode(mode) }
        rgbAnimationJob = viewModelScope.launch(Dispatchers.IO) {
            val displayed = originalColors.toMutableMap()
            var frameIndex = 0
            physicalHighlightMode = mode
            while (isActive && _uiState.value.isMidiConnected && _uiState.value.activePreset.rgbMode == mode) {
                applyColorFrame(displayed, frames[frameIndex % frames.size], originalColors, holdMs = 180L)
                frameIndex = (frameIndex + 1) % frames.size
            }
            _uiState.update { it.copy(animatedPadIndex = null) }
        }
    }

    /**
     * Builds short physical LED frames. The frame changes are intentionally sparse: the
     * stock Pro v15 accepts RGB component writes at roughly 100 ms intervals, so each
     * animation waits for enough time for its changed pads to leave the USB queue.
     */
    private fun framesForMode(mode: RgbLightingMode): List<Set<Int>> {
        val forward = (0 until Smk37RgbProtocol.PAD_COUNT).toList()
        val bounce = forward + (14 downTo 1).toList()
        val top = (0..7).toList()
        val bottom = (8..15).toList()
        val columns = (0..7).map { setOf(it, it + 8) }
        val evenColumns = (0..7).filter { it % 2 == 0 }.flatMap { listOf(it, it + 8) }.toSet()
        val oddColumns = (0..7).filter { it % 2 == 1 }.flatMap { listOf(it, it + 8) }.toSet()
        val checker = (0 until 16).filter { index ->
            val row = index / 8
            val col = index % 8
            (row + col) % 2 == 0
        }.toSet()
        val inverseChecker = (0 until 16).toSet() - checker
        val centerOut = (0..7).map { distance -> setOf(7 - distance, 8 + distance) }
        val centerExpansion = (0..3).map { radius ->
            val left = 3 - radius
            val right = 4 + radius
            (left..right).flatMap { column -> listOf(column, column + 8) }.toSet()
        }
        val corners = setOf(0, 7, 8, 15)
        val center = setOf(3, 4, 11, 12)
        val outerColumns = setOf(0, 7, 8, 15)
        val innerColumns = setOf(3, 4, 11, 12)
        val zigzag = buildList {
            for (column in 0..7) {
                if (column % 2 == 0) {
                    add(column)
                    add(column + 8)
                } else {
                    add(column + 8)
                    add(column)
                }
            }
        }
        val perimeter = top + (15 downTo 8).toList()
        val random = Random(System.nanoTime())
        val allPads = (0 until Smk37RgbProtocol.PAD_COUNT).toSet()
        val nightfall = (0 until Smk37RgbProtocol.PAD_COUNT).map { count ->
            (0..count).toSet()
        } + listOf(allPads, allPads) + (14 downTo 0).map { lastDarkPad ->
            (0..lastDarkPad).toSet()
        } + listOf(emptySet())

        fun singles(order: List<Int>): List<Set<Int>> = order.map { setOf(it) }
        fun doubleTail(order: List<Int>, length: Int): List<Set<Int>> = order.indices.map { i ->
            (0 until length).map { tail -> order[(i - tail).mod(order.size)] }.toSet()
        }

        return when (mode) {
            RgbLightingMode.WAVE, RgbLightingMode.BPM_PULSE, RgbLightingMode.BPM_DOUBLE,
            RgbLightingMode.BPM_HALF -> singles(bounce)
            RgbLightingMode.RAINBOW -> singles(forward + forward.reversed())
            RgbLightingMode.CHASE_FORWARD -> singles(forward)
            RgbLightingMode.CHASE_REVERSE -> singles(forward.reversed())
            RgbLightingMode.DOUBLE_CHASE -> (0 until 16).map { setOf(it, (it + 8) % 16) }
            RgbLightingMode.DUAL_BOUNCE -> (0..7).map { setOf(it, 15 - it) } + (6 downTo 1).map { setOf(it, 15 - it) }
            RgbLightingMode.CENTER_OUT -> centerOut
            RgbLightingMode.CENTER_IN -> centerOut.reversed()
            RgbLightingMode.TOP_ROW -> singles(top + top.reversed())
            RgbLightingMode.BOTTOM_ROW -> singles(bottom + bottom.reversed())
            RgbLightingMode.COLUMN_SCAN -> columns + columns.reversed()
            RgbLightingMode.SNAKE -> singles(top + bottom.reversed())
            RgbLightingMode.ZIGZAG -> singles(zigzag)
            RgbLightingMode.ORBIT -> singles(perimeter)
            RgbLightingMode.ORBIT_REVERSE -> singles(perimeter.reversed())
            RgbLightingMode.COMET -> doubleTail(forward, 3)
            RgbLightingMode.ROW_ALTERNATE -> listOf(top.toSet(), bottom.toSet())
            RgbLightingMode.COLUMN_ALTERNATE -> listOf(evenColumns, oddColumns)
            RgbLightingMode.CHECKERBOARD -> listOf(checker, inverseChecker)
            RgbLightingMode.CORNERS -> listOf(corners, emptySet(), center, emptySet())
            RgbLightingMode.DIAGONAL -> (0..7).map { col -> setOf(col, 8 + (7 - col)) }
            RgbLightingMode.CROSS -> listOf(center, emptySet(), setOf(1, 6, 9, 14), emptySet())
            RgbLightingMode.EDGES -> listOf(outerColumns, innerColumns)
            RgbLightingMode.INSIDE_OUT -> centerExpansion
            RgbLightingMode.OUTSIDE_IN -> centerExpansion.reversed()
            RgbLightingMode.STARFIELD -> List(24) {
                setOf(random.nextInt(16), random.nextInt(16)).toSet()
            }
            RgbLightingMode.GLOW_TRAIL -> doubleTail(perimeter, 4)
            RgbLightingMode.RIPPLE -> centerOut + centerOut.reversed()
            RgbLightingMode.SPARKLE -> List(32) { if (it % 2 == 0) setOf(random.nextInt(16)) else emptySet() }
            RgbLightingMode.RANDOM_SPARK -> List(32) {
                if (random.nextBoolean()) setOf(random.nextInt(16)) else setOf(random.nextInt(16), random.nextInt(16))
            }
            RgbLightingMode.METEOR -> doubleTail((0..7).flatMap { col -> listOf(col, col + 8) }, 3)
            RgbLightingMode.WATERFALL -> columns + columns.reversed()
            RgbLightingMode.FIRE -> List(24) { setOf(8 + random.nextInt(8)) }
            RgbLightingMode.HEARTBEAT -> listOf(center, emptySet(), center, emptySet(), emptySet())
            RgbLightingMode.ALTERNATE_STROBE -> listOf(checker, inverseChecker)
            RgbLightingMode.DIAGONAL_STROBE -> listOf(
                (0..7).filter { it % 2 == 0 }.flatMap { listOf(it, 8 + (7 - it)) }.toSet(),
                (0..7).filter { it % 2 == 1 }.flatMap { listOf(it, 8 + (7 - it)) }.toSet()
            )
            RgbLightingMode.DRUM_ROLL -> singles(zigzag + zigzag.reversed())
            RgbLightingMode.BLACKOUT_CHASE -> singles(forward + forward.reversed())
            RgbLightingMode.BLACKOUT_BOUNCE -> singles(bounce)
            RgbLightingMode.BLACKOUT_SNAKE -> singles(zigzag + zigzag.reversed())
            RgbLightingMode.BLACKOUT_ORBIT -> singles(perimeter + perimeter.reversed())
            RgbLightingMode.BLACKOUT_DOUBLE -> (0..7).map { setOf(it, it + 8) } +
                (7 downTo 0).map { setOf(it, it + 8) }
            RgbLightingMode.BLACKOUT_SPARK -> List(36) {
                if (it % 2 == 0) setOf(random.nextInt(16)) else emptySet()
            }
            RgbLightingMode.BLACKOUT_RANDOM -> List(36) {
                if (random.nextBoolean()) setOf(random.nextInt(16)) else emptySet()
            }
            RgbLightingMode.BLACKOUT_HEARTBEAT -> listOf(
                setOf(3), emptySet(), setOf(4), emptySet(),
                setOf(11), emptySet(), setOf(12), emptySet(), emptySet()
            )
            RgbLightingMode.NIGHTFALL -> nightfall
            RgbLightingMode.HEART_STENCIL, RgbLightingMode.HEART_DUOTONE,
            RgbLightingMode.HEART_PULSE_COLOR, RgbLightingMode.CODE_RAIN,
            RgbLightingMode.CODE_BINARY, RgbLightingMode.DUAL_COLOR_WAVE,
            RgbLightingMode.GOLD_BLUE_CHECKER, RgbLightingMode.WHITE_SCANNER,
            RgbLightingMode.MATRIX_CODE -> emptyList()
            RgbLightingMode.STATIC, RgbLightingMode.TOUCH_REACTIVE -> emptyList()
        }.ifEmpty { listOf(emptySet()) }
    }

    private fun frameDelayMs(mode: RgbLightingMode, changedPads: Int): Long {
        val bpm = _uiState.value.activePreset.bpm.coerceIn(40, 240)
        val beatMs = 60_000L / bpm
        val requested = when (mode) {
            RgbLightingMode.BPM_PULSE -> beatMs / 2L
            RgbLightingMode.BPM_DOUBLE -> beatMs / 4L
            RgbLightingMode.BPM_HALF -> beatMs
            RgbLightingMode.HEARTBEAT -> 150L
            RgbLightingMode.DRUM_ROLL -> 140L
            else -> 210L
        }
        // One component packet per changed pad; leave headroom beyond the measured 100 ms.
        val packetsPerPad = if (mode.usesFullBlackouts) 3L else 1L
        val queueBudget = changedPads.coerceAtLeast(1) * packetsPerPad * 112L + 35L
        return maxOf(requested, queueBudget)
    }

    private fun startRgbModeAnimation() {
        if (_uiState.value.studioPreferences.energySaver) return
        if (!_uiState.value.isMidiConnected) return
        val mode = _uiState.value.activePreset.rgbMode
        if (!isAnimatedRgbMode(mode)) return
        startupRgbJob?.cancel()
        rgbAnimationJob?.cancel()
        if (mode.usesColorFrames) {
            startColorFrameAnimation(mode)
            return
        }
        val frames = _uiState.value.rgbPreviewFrames.ifEmpty { framesForMode(mode) }
        rgbAnimationJob = viewModelScope.launch(Dispatchers.IO) {
            var activePads = physicalHighlightedPads
            var frameIndex = 0
            physicalHighlightMode = mode
            while (isActive && _uiState.value.isMidiConnected && _uiState.value.activePreset.rgbMode == mode) {
                val desiredPads = frames[frameIndex % frames.size]
                val changedPads = (activePads union desiredPads).filter { (it in activePads) != (it in desiredPads) }.sorted()
                changedPads.forEach { padIndex ->
                    if (mode.usesFullBlackouts) {
                        val originalHex = _uiState.value.activePreset.pads
                            .firstOrNull { it.padIndex == padIndex }?.colorHex ?: 0xFFF2B968
                        val targetColor = if (padIndex in desiredPads) Color.Black else Color(originalHex)
                        // Three paced component writes guarantee the LED is fully dark,
                        // not merely shifted to another color channel.
                        enqueuePadColor(padIndex, targetColor)
                    } else {
                        val accent = accentForPad(padIndex, mode)
                        val value = if (padIndex in desiredPads) accent.highlightValue else accent.originalValue
                        enqueuePadColorComponent(padIndex, accent.component, value)
                    }
                }
                activePads = desiredPads
                physicalHighlightedPads = desiredPads
                _uiState.update { it.copy(animatedPadIndex = desiredPads.firstOrNull()) }
                delay(frameDelayMs(mode, changedPads.size))
                frameIndex = (frameIndex + 1) % frames.size
            }
            _uiState.update { it.copy(animatedPadIndex = null) }
        }
    }

    private fun flashPhysicalPad(padIndex: Int, hold: Boolean = false) {
        val state = _uiState.value
        if (!state.isMidiConnected || !state.rgbModeIsTouchReactive()) return
        physicalPadFlashJobs.remove(padIndex)?.cancel()
        val accent = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
        enqueuePadColorComponent(padIndex, accent.component, accent.highlightValue)
        if (hold) {
            heldPhysicalPadFlashes.add(padIndex)
            return
        }
        heldPhysicalPadFlashes.remove(padIndex)
        physicalPadFlashJobs[padIndex] = viewModelScope.launch {
            delay(420L)
            physicalPadFlashJobs.remove(padIndex)
            if (padIndex !in heldPhysicalPadFlashes) restorePhysicalPad(padIndex)
        }
    }

    private fun restorePhysicalPad(padIndex: Int) {
        if (!_uiState.value.isMidiConnected || !_uiState.value.rgbModeIsTouchReactive()) return
        val restored = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
        enqueuePadColorComponent(padIndex, restored.component, restored.originalValue)
    }

    private fun releasePhysicalPad(padIndex: Int) {
        physicalPadFlashJobs.remove(padIndex)?.cancel()
        if (heldPhysicalPadFlashes.remove(padIndex)) restorePhysicalPad(padIndex)
    }

    private fun releasePadFeedback(padIndex: Int) {
        padFlashJobs.remove(padIndex)?.cancel()
        heldPadFlashes.remove(padIndex)
        loopingPadFlashes.remove(padIndex)
        _uiState.update { state ->
            val active = state.activePadFlashes - padIndex
            state.copy(activePadFlashes = active, lastTriggeredPad = active.lastOrNull())
        }
        releasePhysicalPad(padIndex)
    }

    private fun stopRgbAnimations(clearQueue: Boolean) {
        startupRgbJob?.cancel()
        rgbAnimationJob?.cancel()
        startupRgbJob = null
        rgbAnimationJob = null
        if (clearQueue) {
            while (rgbWriteQueue.tryReceive().isSuccess) { /* Drop stale animation writes. */ }
        }
        val highlighted = physicalHighlightedPads
        val mode = physicalHighlightMode
        physicalHighlightedPads = emptySet()
        if (_uiState.value.isMidiConnected) {
            highlighted.sorted().forEach { padIndex ->
                if (mode.usesFullBlackouts) {
                    val originalHex = _uiState.value.activePreset.pads
                        .firstOrNull { it.padIndex == padIndex }?.colorHex ?: 0xFFF2B968
                    enqueuePadColor(padIndex, Color(originalHex))
                } else {
                    val accent = accentForPad(padIndex, mode)
                    enqueuePadColorComponent(padIndex, accent.component, accent.originalValue)
                }
            }
        }
        _uiState.update { it.copy(animatedPadIndex = null) }
    }

    private fun enqueuePadColor(padIndex: Int, color: Color) {
        if (!_uiState.value.isMidiConnected || padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        Smk37RgbProtocol.buildPadColorMessages(padIndex, color).forEach { message ->
            rgbWriteQueue.trySend(message)
        }
    }

    fun pushCurrentRgbStateToDevice() {
        if (!_uiState.value.isMidiConnected) return
        _uiState.value.activePreset.pads.sortedBy { it.padIndex }.forEach { pad ->
            enqueuePadColor(pad.padIndex, Color(pad.colorHex))
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun toggleMidiRecording() {
        val state = _uiState.value
        if (state.isMidiRecording) {
            midiTakeRecorder.stop()
            _uiState.update {
                it.copy(
                    isMidiRecording = false,
                    midiRecordedEventCount = midiTakeRecorder.eventCount(),
                    statusMessage = "Captura MIDI parada · " + midiTakeRecorder.eventCount() + " eventos."
                )
            }
        } else {
            midiTakeBpm = state.activePreset.bpm.coerceIn(20, 300)
            midiTakeRecorder.start(SystemClock.elapsedRealtimeNanos())
            _uiState.update {
                it.copy(
                    isMidiRecording = true,
                    midiRecordedEventCount = 0,
                    statusMessage = "Captura MIDI iniciada."
                )
            }
        }
    }

    fun exportMidiTake(): ByteArray? {
        midiTakeRecorder.stop()
        val events = midiTakeRecorder.snapshot()
        if (events.isEmpty()) {
            _uiState.update { it.copy(isMidiRecording = false, statusMessage = "Não há eventos MIDI para exportar.") }
            return null
        }
        return runCatching { StandardMidiFileEncoder.encode(events, midiTakeBpm) }
            .onSuccess {
                _uiState.update {
                    it.copy(
                        isMidiRecording = false,
                        midiRecordedEventCount = events.size,
                        statusMessage = "Arquivo MIDI pronto · " + events.size + " eventos."
                    )
                }
            }
            .onFailure { error ->
                _uiState.update {
                    it.copy(isMidiRecording = false, statusMessage = "Falha ao gerar MIDI: " + (error.message ?: "erro desconhecido"))
                }
            }
            .getOrNull()
    }

    private fun recordMidiEvent(event: MidiEvent) {
        val sourcePortIndex = when (event) {
            is MidiEvent.NoteOn -> event.sourcePortIndex
            is MidiEvent.NoteOff -> event.sourcePortIndex
            is MidiEvent.ControlChange -> event.sourcePortIndex
            is MidiEvent.ProgramChange -> event.sourcePortIndex
            is MidiEvent.ChannelAftertouch -> event.sourcePortIndex
            is MidiEvent.PolyAftertouch -> event.sourcePortIndex
            is MidiEvent.PitchBend -> event.sourcePortIndex
        }
        val source = "PORTA ${sourcePortIndex + 1}"
        val message = when (event) {
            is MidiEvent.NoteOn -> "NOTE ON · nota ${event.note} · vel ${event.velocity} · CH ${event.channel + 1} · $source"
            is MidiEvent.NoteOff -> "NOTE OFF · nota ${event.note} · CH ${event.channel + 1} · $source"
            is MidiEvent.ControlChange -> "CC ${event.controller} · valor ${event.value} · CH ${event.channel + 1} · $source"
            is MidiEvent.ProgramChange -> "PROGRAM CHANGE · programa ${event.program + 1} · CH ${event.channel + 1} · $source"
            is MidiEvent.ChannelAftertouch -> "AFTERTOUCH · pressão ${event.pressure} · CH ${event.channel + 1} · $source"
            is MidiEvent.PolyAftertouch -> "POLY AFTERTOUCH · nota ${event.note} · pressão ${event.pressure} · CH ${event.channel + 1} · $source"
            is MidiEvent.PitchBend -> "PITCH BEND · valor ${event.value} · CH ${event.channel + 1} · $source"
        }
        val timestamp = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.getDefault()).format(java.util.Date())
        val accepted = midiTakeRecorder.record(event, SystemClock.elapsedRealtimeNanos())
        _uiState.update { state ->
            state.copy(
                lastMidiInputMessage = message,
                midiEventLog = (listOf("$timestamp  $message") + state.midiEventLog).take(80),
                midiRecordedEventCount = if (accepted) midiTakeRecorder.eventCount() else state.midiRecordedEventCount,
                isMidiRecording = midiTakeRecorder.isRecording()
            )
        }
    }

    private fun handleMidiEvent(event: MidiEvent) {
        recordMidiEvent(event)
        when (event) {
            is MidiEvent.NoteOn -> {
                val state = _uiState.value
                val calibratedVelocity = StudioFeatureLogic.calibrateVelocity(event.velocity, state.studioPreferences.velocitySensitivity, state.studioPreferences.velocityOffset)
                val performanceNote = StudioFeatureLogic.transposeMidiNote(event.note, state.activePreset.transposeSemitones)
                val binding = MidiControlBinding.note(event.sourcePortIndex, event.channel, event.note)
                val legacyBinding = "NOTE:${event.channel}:${event.note}"
                val assignedGlobalIndex = findGlobalBindingIndex(state.globalMidiBindings, binding, legacyBinding)
                _uiState.update { it.copy(lastMidiInputMessage = "Nota ON ${event.note} · CH ${event.channel + 1} · vel ${event.velocity}") }
                when {
                    state.learningGlobalControlIndex != null -> handleAssignableControl(
                        binding = binding,
                        rawValue = event.velocity,
                        displayName = "Nota ${event.note} · CH ${event.channel + 1}",
                        legacyBinding = legacyBinding
                    )
                    assignedGlobalIndex >= 0 -> applyGlobalControlValue(assignedGlobalIndex, event.velocity)
                    else -> {
                        val padIdx = if (event.channel == state.padMidiChannel - 1)
                            Smk37RgbProtocol.padIndexForMidiNote(event.note, state.padBaseNote) else -1
                        if (padIdx in 0 until Smk37RgbProtocol.PAD_COUNT) {
                            audioEngine.noteOn(event.channel, event.note, calibratedVelocity)
                            val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIdx }
                            val mode = pad?.playbackMode ?: "ONE_SHOT"
                            if (mode == "LOOP") {
                                if (loopingPadFlashes.remove(padIdx)) releasePadFeedback(padIdx)
                                else {
                                    loopingPadFlashes.add(padIdx)
                                    flashPadVisual(padIdx, hold = true)
                                    if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIdx, hold = true)
                                }
                            } else {
                                val hold = mode == "HOLD" || state.activePreset.padKitId == "chromatic_pad"
                                flashPadVisual(padIdx, hold = hold)
                                if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIdx, hold = hold)
                            }
                        } else {
                            performanceNoteOn(event.channel, performanceNote, calibratedVelocity)
                        }
                    }
                }
            }
            is MidiEvent.NoteOff -> {
                val state = _uiState.value
                val binding = MidiControlBinding.note(event.sourcePortIndex, event.channel, event.note)
                val legacyBinding = "NOTE:${event.channel}:${event.note}"
                _uiState.update { it.copy(lastMidiInputMessage = "Nota OFF ${event.note} · CH ${event.channel + 1}") }
                if (state.learningGlobalControlIndex != null) {
                    handleAssignableControl(
                        binding = binding,
                        rawValue = 0,
                        displayName = "Nota ${event.note} · CH ${event.channel + 1}",
                        legacyBinding = legacyBinding
                    )
                } else {
                    val assignedIndex = findGlobalBindingIndex(state.globalMidiBindings, binding, legacyBinding)
                    if (assignedIndex >= 0) {
                        applyGlobalControlValue(assignedIndex, 0)
                    } else {
                        val padIdx = if (event.channel == state.padMidiChannel - 1)
                            Smk37RgbProtocol.padIndexForMidiNote(event.note, state.padBaseNote) else -1
                        if (padIdx in 0 until Smk37RgbProtocol.PAD_COUNT) {
                            audioEngine.noteOff(event.channel, event.note)
                            val mode = state.activePreset.pads.firstOrNull { it.padIndex == padIdx }?.playbackMode ?: "ONE_SHOT"
                            if (mode == "HOLD" || state.activePreset.padKitId == "chromatic_pad") releasePadFeedback(padIdx)
                        } else {
                            val performanceNote = StudioFeatureLogic.transposeMidiNote(event.note, state.activePreset.transposeSemitones)
                            performanceNoteOff(event.channel, performanceNote)
                        }
                    }
                }
            }
            is MidiEvent.ControlChange -> {
                val current = _uiState.value
                if (event.controller == current.studioPreferences.pedalCcNumber) {
                    applyConfiguredPedal(event.channel, event.value)
                    return
                }
                // Preserve standard MIDI sustain when the configurable pedal uses a different CC.
                if (MidiPerformanceRouting.shouldForwardControlChange(event.controller)) {
                    audioEngine.controlChange(event.channel, event.controller, event.value)
                }
                val portLabel = "PORTA ${event.sourcePortIndex + 1}"
                val ccBinding = "CC:${event.sourcePortIndex}:${event.channel}:${event.controller}"
                val legacyCcBinding = "CC:${event.controller}"

                if (current.learningModulation) {
                    val faders = current.faderCcNumbers.map { if (it == event.controller) null else it }
                    val globals = current.globalMidiBindings.map { if (it == ccBinding) null else it }
                    _uiState.update {
                        it.copy(
                            modulationCcNumber = event.controller,
                            modulationValue = if (it.modulationEnabled) event.value else 0,
                            learningModulation = false,
                            faderCcNumbers = faders,
                            globalMidiBindings = globals,
                            lastMidiInputMessage = "MOD aprendida · CC ${event.controller} · CH ${event.channel + 1} · $portLabel",
                            statusMessage = "Roda MOD vinculada ao CC ${event.controller}."
                        )
                    }
                    viewModelScope.launch {
                        dataStore.saveModulationCc(event.controller)
                        dataStore.saveControlMidiMappings(faders, globals)
                    }
                    if (current.modulationEnabled) audioEngine.controlChange(event.channel, 1, event.value)
                    return
                }

                // K1-K8 learn the exact hardware source. The SMK can expose
                // mirrored ports or reuse a CC number on another channel; a plain
                // CC-only binding made those knobs ambiguous and could route them
                // into a fader instead.
                val learningKnob = current.learningGlobalControlIndex
                if (learningKnob != null) {
                    val globals = current.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
                    globals.indices.forEach { index ->
                        if (index != learningKnob && globals[index] == ccBinding) globals[index] = null
                    }
                    globals[learningKnob] = ccBinding
                    _uiState.update {
                        it.copy(
                            globalMidiBindings = globals,
                            learningGlobalControlIndex = null,
                            lastMidiInputMessage = "K${learningKnob + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel",
                            statusMessage = "K${learningKnob + 1} vinculado ao CC ${event.controller} · CH ${event.channel + 1} · ${portLabel.lowercase()}."
                        )
                    }
                    viewModelScope.launch { dataStore.saveControlMidiMappings(current.faderCcNumbers, globals) }
                    applyGlobalControlValue(learningKnob, event.value)
                    return
                }

                // Faders keep their proven CC-based mapping. A fader Learn must
                // not erase a K assignment made on a different port/channel.
                val learningFader = current.learningFaderIndex
                if (learningFader != null) {
                    val faders = current.faderCcNumbers.toMutableList().also { while (it.size < 4) it.add(null) }
                    val globals = current.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
                    faders.indices.forEach { index -> if (index != learningFader && faders[index] == event.controller) faders[index] = null }
                    if (learningFader in faders.indices) faders[learningFader] = event.controller
                    globals.indices.forEach { index -> if (globals[index] == legacyCcBinding) globals[index] = null }
                    _uiState.update {
                        it.copy(
                            faderCcNumbers = faders,
                            globalMidiBindings = globals,
                            learningFaderIndex = null,
                            testingFaderIndex = null,
                            lastMidiInputMessage = "Fader ${learningFader + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel",
                            statusMessage = "Fader ${learningFader + 1} vinculado ao CC ${event.controller}."
                        )
                    }
                    viewModelScope.launch { dataStore.saveControlMidiMappings(faders, globals) }
                    setPhysicalFaderVolume(learningFader, event.value)
                    return
                }

                // Exact K binding takes precedence over a legacy CC-only entry or
                // a fader that happens to use the same controller number.
                val globalIndex = current.globalMidiBindings.indexOf(ccBinding)
                    .takeIf { it >= 0 } ?: current.globalMidiBindings.indexOf(legacyCcBinding).takeIf { it >= 0 }
                if (globalIndex != null) {
                    _uiState.update { it.copy(lastMidiInputMessage = "K${globalIndex + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel") }
                    applyGlobalControlValue(globalIndex, event.value)
                    return
                }

                val faderIndex = current.faderCcNumbers.indexOf(event.controller)
                if (faderIndex >= 0) {
                    _uiState.update { it.copy(lastMidiInputMessage = "Fader ${faderIndex + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel") }
                    setPhysicalFaderVolume(faderIndex, event.value)
                    return
                }

                if (event.controller == current.modulationCcNumber) {
                    val enabled = current.modulationEnabled
                    if (enabled) audioEngine.controlChange(event.channel, 1, event.value)
                    _uiState.update {
                        it.copy(
                            modulationValue = if (enabled) event.value else 0,
                            lastMidiInputMessage = "Modulação · CC ${event.controller} · CH ${event.channel + 1} · $portLabel · ${if (enabled) event.value else 0}/127"
                        )
                    }
                    return
                }

                _uiState.update { it.copy(lastMidiInputMessage = "CC ${event.controller} · CH ${event.channel + 1} · $portLabel · valor ${event.value}") }
            }
            is MidiEvent.ProgramChange -> {
                val state = _uiState.value
                if (!state.patchModeEnabled) {
                    _uiState.update { it.copy(lastMidiInputMessage = "Patch ignorado · modo Patch desligado") }
                } else {
                    applyPhysicalPatch(state.patchTargetLayer, event.program, event.channel)
                }
            }
            is MidiEvent.ChannelAftertouch -> {
                audioEngine.setChannelAftertouch(event.channel, event.pressure)
                _uiState.update { it.copy(lastMidiInputMessage = "Aftertouch · CH ${event.channel + 1} · valor ${event.pressure}") }
                handleAssignableControl(
                binding = MidiControlBinding.channelAftertouch(event.sourcePortIndex, event.channel),
                rawValue = event.pressure,
                displayName = "Aftertouch CH ${event.channel + 1}",
                legacyBinding = "AT:${event.channel}"
                )
            }
            is MidiEvent.PolyAftertouch -> {
                MidiPerformanceRouting.padIndexForNote(event.channel, event.note)?.let { padIndex ->
                    audioEngine.setPadAftertouch(padIndex, event.pressure)
                }
                _uiState.update { it.copy(lastMidiInputMessage = "Poly Aftertouch · CH ${event.channel + 1} · nota ${event.note} · valor ${event.pressure}") }
                handleAssignableControl(
                binding = MidiControlBinding.polyAftertouch(event.sourcePortIndex, event.channel, event.note),
                rawValue = event.pressure,
                displayName = "Poly Aftertouch CH ${event.channel + 1} · nota ${event.note}",
                legacyBinding = "PAT:${event.channel}"
                )
            }
            is MidiEvent.PitchBend -> {
                val pitchBend = StudioFeatureLogic.combinedPitchBend(
                    MidiPerformanceRouting.normalizePitchBend(event.value),
                    _uiState.value.studioPreferences.tuningReferenceHz
                )
                audioEngine.setPitchBend(pitchBend)
                _uiState.update {
                    it.copy(lastMidiInputMessage = "Pitch Bend · CH ${event.channel + 1} · valor $pitchBend/16383")
                }
                handleAssignableControl(
                    binding = MidiControlBinding.pitchBend(event.sourcePortIndex, event.channel),
                    rawValue = (pitchBend * 127f / 16383f).toInt().coerceIn(0, 127),
                    displayName = "Pitch Bend CH ${event.channel + 1}",
                    legacyBinding = "PB:${event.channel}"
                )
            }
        }
    }

    private fun findGlobalBindingIndex(bindings: List<String?>, binding: String, legacyBinding: String): Int {
        val exactIndex = bindings.indexOf(binding)
        return if (exactIndex >= 0) exactIndex else bindings.indexOf(legacyBinding)
    }

    private fun handleAssignableControl(
        binding: String,
        rawValue: Int,
        ccNumber: Int? = null,
        midiChannel: Int = 0,
        displayName: String,
        legacyBinding: String? = null
    ) {
        val state = _uiState.value
        val globalLearningIndex = state.learningGlobalControlIndex
        val faderLearningIndex = state.learningFaderIndex

        if (globalLearningIndex != null) {
            val globalAssignments = state.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
            val faderAssignments = state.faderCcNumbers.toMutableList().also { while (it.size < 4) it.add(null) }
            val previousOwner = (globalAssignments.indexOf(binding).takeIf { it >= 0 }
                ?: legacyBinding?.let { globalAssignments.indexOf(it).takeIf { owner -> owner >= 0 } })
                ?.takeIf { it != globalLearningIndex }
            globalAssignments.indices.forEach { index ->
                if (index != globalLearningIndex && (globalAssignments[index] == binding || (legacyBinding != null && globalAssignments[index] == legacyBinding))) {
                    globalAssignments[index] = null
                }
            }
            val displacedFader = if (ccNumber != null) faderAssignments.indexOf(ccNumber).takeIf { it >= 0 } else null
            if (ccNumber != null) {
                faderAssignments.indices.forEach { index ->
                    if (faderAssignments[index] == ccNumber) faderAssignments[index] = null
                }
            }
            globalAssignments[globalLearningIndex] = binding
            val status = when {
                previousOwner != null -> "${displayName} já estava no K${previousOwner + 1}; agora ficou no K${globalLearningIndex + 1}."
                displacedFader != null -> "K${globalLearningIndex + 1} aprendeu $displayName. O Fader ${displacedFader + 1} foi desvinculado para evitar conflito."
                else -> "K${globalLearningIndex + 1} aprendido: $displayName e salvo."
            }
            _uiState.update {
                it.copy(
                    globalMidiBindings = globalAssignments,
                    faderCcNumbers = faderAssignments,
                    learningGlobalControlIndex = null,
                    statusMessage = status
                )
            }
            viewModelScope.launch {
                dataStore.saveControlMidiMappings(faderAssignments, globalAssignments)
            }
            applyGlobalControlValue(globalLearningIndex, rawValue)
            return
        }

        if (faderLearningIndex != null) {
            if (ccNumber == null || ccNumber !in 0..119) {
                _uiState.update { it.copy(statusMessage = "O fader precisa enviar MIDI CC. Configure-o como CC no MIDI Suite e tente novamente.") }
                return
            }
            val globalAssignments = state.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
            val faderAssignments = state.faderCcNumbers.toMutableList().also { while (it.size < 4) it.add(null) }
            faderAssignments.indices.forEach { index ->
                if (index != faderLearningIndex && faderAssignments[index] == ccNumber) faderAssignments[index] = null
            }
            val displacedGlobal = globalAssignments.indexOf(binding).takeIf { it >= 0 }
            globalAssignments.indices.forEach { index ->
                if (globalAssignments[index] == binding) globalAssignments[index] = null
            }
            faderAssignments[faderLearningIndex] = ccNumber
            val learnStatus = if (displacedGlobal != null) {
                "Fader ${faderLearningIndex + 1} aprendeu CC $ccNumber. K${displacedGlobal + 1} foi desvinculado para evitar conflito."
            } else {
                "Fader ${faderLearningIndex + 1} aprendido: CC $ccNumber e salvo."
            }
            val targetLayer = state.faderLayerTargets.getOrNull(faderLearningIndex) ?: faderLearningIndex
            _uiState.update {
                it.copy(
                    faderCcNumbers = faderAssignments,
                    globalMidiBindings = globalAssignments,
                    learningFaderIndex = null,
                    testingFaderIndex = null,
                    statusMessage = "${learnStatus} · ${layerDisplayName(targetLayer)} vinculado ao Fader ${faderLearningIndex + 1}."
                )
            }
            viewModelScope.launch {
                dataStore.saveControlMidiMappings(faderAssignments, globalAssignments)
            }
            setPerformanceLayerVolume(targetLayer, rawValue)
            return
        }

        if (ccNumber != null) {
            val faderIndex = state.faderCcNumbers.indexOf(ccNumber)
            if (faderIndex >= 0) {
                val targetLayer = state.faderLayerTargets.getOrNull(faderIndex) ?: faderIndex
                if (state.testingFaderIndex == faderIndex) {
                    _uiState.update {
                        it.copy(
                            testingFaderIndex = null,
                            statusMessage = "Fader ${faderIndex + 1} testado com sucesso · CC $ccNumber · ${rawValue}/127"
                        )
                    }
                }
                setPhysicalFaderVolume(faderIndex, rawValue)
                return
            }
        }

        val globalIndex = state.globalMidiBindings.indexOf(binding).takeIf { it >= 0 }
            ?: legacyBinding?.let { state.globalMidiBindings.indexOf(it).takeIf { index -> index >= 0 } }
        if (globalIndex != null) {
            applyGlobalControlValue(globalIndex, rawValue)
            return
        }
        if (ccNumber != null) {
            audioEngine.controlChange(midiChannel, ccNumber, rawValue)
        }
    }

    private fun flashPadVisual(padIndex: Int, hold: Boolean = false) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        padFlashJobs.remove(padIndex)?.cancel()
        if (hold) heldPadFlashes.add(padIndex) else heldPadFlashes.remove(padIndex)
        _uiState.update { state ->
            val active = state.activePadFlashes + padIndex
            state.copy(activePadFlashes = active, lastTriggeredPad = padIndex)
        }
        if (!hold) {
            padFlashJobs[padIndex] = viewModelScope.launch {
                delay(420L)
                padFlashJobs.remove(padIndex)
                if (padIndex !in heldPadFlashes) {
                    _uiState.update { state ->
                        val active = state.activePadFlashes - padIndex
                        state.copy(activePadFlashes = active, lastTriggeredPad = active.lastOrNull())
                    }
                }
            }
        }
    }

    private fun updateActivePreset(transform: (CompanionPreset) -> CompanionPreset) {
        synchronized(presetHistoryLock) {
            val state = _uiState.value
            val current = state.presets.firstOrNull { it.id == state.activePresetId } ?: return
            val updated = transform(current)
            if (updated == current) return
            if (!restoringPresetHistory) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastPresetHistoryAt > 400L || presetUndo.isEmpty()) {
                    if (presetUndo.size >= 30) presetUndo.removeFirst()
                    presetUndo.addLast(current)
                } else {
                    if (presetUndo.isNotEmpty()) {
                        val last = presetUndo.removeLast()
                        presetUndo.addLast(last)
                    }
                }
                lastPresetHistoryAt = now
                presetRedo.clear()
            }
            val updatedList = state.presets.map { p -> if (p.id == state.activePresetId) updated else p }
            _uiState.value = state.copy(
                presets = updatedList,
                canUndoPreset = presetUndo.isNotEmpty(),
                canRedoPreset = presetRedo.isNotEmpty()
            )
        }
    }

    fun undoPresetChange() {
        synchronized(presetHistoryLock) {
            val state = _uiState.value
            val current = state.presets.firstOrNull { it.id == state.activePresetId } ?: return
            if (presetUndo.isEmpty()) return
            if (presetRedo.size >= 30) presetRedo.removeFirst()
            presetRedo.addLast(current)
            val previous = presetUndo.removeLast()
            _uiState.value = state.copy(
                presets = state.presets.map { if (it.id == state.activePresetId) previous else it },
                canUndoPreset = presetUndo.isNotEmpty(),
                canRedoPreset = presetRedo.isNotEmpty(),
                statusMessage = "Alteração desfeita"
            )
        }
        persistCurrentState()
    }

    fun redoPresetChange() {
        synchronized(presetHistoryLock) {
            val state = _uiState.value
            val current = state.presets.firstOrNull { it.id == state.activePresetId } ?: return
            if (presetRedo.isEmpty()) return
            if (presetUndo.size >= 30) presetUndo.removeFirst()
            presetUndo.addLast(current)
            val next = presetRedo.removeLast()
            _uiState.value = state.copy(
                presets = state.presets.map { if (it.id == state.activePresetId) next else it },
                canUndoPreset = presetUndo.isNotEmpty(),
                canRedoPreset = presetRedo.isNotEmpty(),
                statusMessage = "Alteração refeita"
            )
        }
        persistCurrentState()
    }

    private fun updatePad(padIndex: Int, transform: (PadConfig) -> PadConfig) {
        updateActivePreset { preset ->
            val updatedPads = preset.pads.map { pad ->
                if (pad.padIndex == padIndex) transform(pad) else pad
            }
            preset.copy(pads = updatedPads)
        }
    }

    private fun persistCurrentState() {
        val state = _uiState.value
        viewModelScope.launch {
            dataStore.savePresets(state.presets, state.activePresetId)
        }
    }

    override fun onCleared() {
        padFlashJobs.values.forEach { it.cancel() }
        physicalPadFlashJobs.values.forEach { it.cancel() }
        masterMidiPersistJob?.cancel()
        studioPreferencesPersistJob?.cancel()
        songMetadataPersistJob?.cancel()
        effectPersistJob?.cancel()
        sceneTransitionJob?.cancel()
        padKitLoadJob?.cancel()
        appArpeggiatorJob?.cancel()
        sequencerJob?.cancel()
        stopRgbAnimations(clearQueue = true)
        rgbWriteQueue.close()
        midiController.release()
        audioEngine.release()
        super.onCleared()
    }
}

private fun MainUiState.rgbModeIsTouchReactive(): Boolean =
    activePreset.rgbMode == RgbLightingMode.TOUCH_REACTIVE

private fun String.toNativePadMode(): Int = when (this) { "HOLD" -> 1; "LOOP" -> 2; else -> 0 }
private fun String.padModeLabel(): String = when (this) { "HOLD" -> "HOLD / pressionado"; "LOOP" -> "LOOP / toque para parar"; else -> "ONE SHOT" }
