package com.smk37.companion.ui

import android.app.Application
import android.net.Uri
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
import com.smk37.companion.midi.MidiController
import com.smk37.companion.midi.MidiDeviceUi
import com.smk37.companion.midi.MidiEvent
import com.smk37.companion.midi.RgbLightingMode
import com.smk37.companion.midi.Smk37RgbProtocol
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    val animatedPadIndex: Int? = null,
    val startupSoundEnabled: Boolean = true,
    val startupSoundPreferenceLoaded: Boolean = false,
    val isMidiConnected: Boolean = false,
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
    val faderVolumes: List<Float> = listOf(0.85f, 0f, 0f, 0f),
    val learningFaderIndex: Int? = null,
    val globalMidiBindings: List<String?> = List(8) { null },
    val lastMidiInputMessage: String = "Nenhuma mensagem MIDI recebida ainda",
    val learningGlobalControlIndex: Int? = null,
    val ambienceEnabled: Boolean = true
) {
    val activePreset: CompanionPreset
        get() = presets.firstOrNull { it.id == activePresetId }
            ?: presets.firstOrNull()
            ?: CompanionPreset(id = "default-1", name = "Stage Default")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val dataStore = PresetDataStore(application)
    private val audioEngine = SharedAudioEngine.instance
    private val midiController: MidiController

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var padFlashJob: Job? = null
    private var masterMidiPersistJob: Job? = null
    // Serialize expensive SF2 parsing and avoid reloading the same file on every preset change.
    private val soundFontLoadMutex = Mutex()
    private var soundFontLoadJob: Job? = null
    @Volatile private var loadedSoundFontSource: String? = null
    @Volatile private var requestedSoundFontSource: String? = null
    @Volatile private var lastMidiStatusUpdateNanos: Long = 0L
    private var effectPersistJob: Job? = null
    private var padKitLoadJob: Job? = null
    private var padKitLoadKey: String? = null
    private var padKitLoadedKey: String? = null
    private var startupRgbJob: Job? = null
    private var rgbAnimationJob: Job? = null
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
                    startupAnimationDoneForConnection = false
                    stopRgbAnimations(clearQueue = true)
                }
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
                _uiState.update { it.copy(presets = presets, activePresetId = resolvedId) }
                applyPresetToEngine(presets.firstOrNull { it.id == resolvedId })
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
            faderVolumes = List(4) { index -> preset.layerVolumes.getOrNull(index)?.coerceIn(0f, 1f) ?: if (index == 0) 0.85f else 0f },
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
        val presetLayerVolumes = List(4) { index ->
            preset.layerVolumes.getOrNull(index)?.coerceIn(0f, 1f) ?: if (index == 0) 0.85f else 0f
        }
        presetLayerVolumes.forEachIndexed { index, volume -> audioEngine.setLayerVolume(index, volume) }
        for (index in 0 until 4) {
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
        }
        schedulePadKitLoad(preset)

        val savedSoundFont = preset.soundFontUriString
        if (!savedSoundFont.isNullOrBlank()) {
            val source = "uri:$savedSoundFont"
            if (loadedSoundFontSource == source) {
                // Same SF2: switch only the preset index, without parsing/replacing
                // the large SoundFont while the musician is playing.
                audioEngine.selectPreset(preset.soundFontPresetIndex)
            } else if (requestedSoundFontSource != source) {
                requestSoundFontLoad(
                    source = source,
                    selectedIndex = { _uiState.value.activePreset.soundFontPresetIndex },
                    loader = { audioEngine.loadSoundFontFromUri(getApplication(), Uri.parse(savedSoundFont)) }
                )
            }
        } else if (audioEngine.getPresetCount() == 0 &&
            loadedSoundFontSource != "asset:GeneralUser-GS.sf2" &&
            requestedSoundFontSource != "asset:GeneralUser-GS.sf2"
        ) {
            requestSoundFontLoad(
                source = "asset:GeneralUser-GS.sf2",
                selectedIndex = { 0 },
                loader = { audioEngine.loadSoundFontFromAsset(getApplication(), "GeneralUser-GS.sf2") }
            )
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
            for (layer in 0 until 4) {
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

    private fun requestSoundFontLoad(
        source: String,
        selectedIndex: () -> Int,
        loader: () -> Boolean,
        onLoaded: (() -> Unit)? = null
    ) {
        if (loadedSoundFontSource == source) {
            onLoaded?.invoke()
            return
        }
        if (requestedSoundFontSource == source) return

        requestedSoundFontSource = source
        soundFontLoadJob?.cancel()
        soundFontLoadJob = viewModelScope.launch {
            soundFontLoadMutex.withLock {
                if (loadedSoundFontSource == source) {
                    if (requestedSoundFontSource == source) requestedSoundFontSource = null
                    onLoaded?.invoke()
                    return@withLock
                }

                _uiState.update { it.copy(statusMessage = "Carregando SoundFont…") }
                val loaded = withContext(Dispatchers.IO) { loader() }
                if (requestedSoundFontSource == source) requestedSoundFontSource = null

                if (loaded) {
                    loadedSoundFontSource = source
                    refreshSoundFontPresets(selectedIndex())
                    onLoaded?.invoke()
                } else {
                    _uiState.update { it.copy(statusMessage = "Falha ao carregar SoundFont (.sf2)") }
                }
            }
        }
    }

    fun selectRoute(route: CompanionRoute) {
        _uiState.update { it.copy(route = route) }
    }

    fun toggleUsbMidiConnection() {
        val enabled = !_uiState.value.usbMidiEnabled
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
        _uiState.update { it.copy(activePresetId = presetId) }
        persistCurrentState()
        applyPresetToEngine(_uiState.value.activePreset)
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
        "worship" to RhythmPackProfile("worship_morada", "worship_wide"),
        "estacoes" to RhythmPackProfile("estacoes_dunamis", "estacoes_live"),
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

            // The Worship Atmos kit includes a real Golden Eagle call and a processed echo variant.
            if (kit.nativeKitId == 3) {
                if (audioEngine.loadPadWavFromAsset(app, 10, "drumkits/eagle_call.wav")) loadedSamples++
                if (audioEngine.loadPadWavFromAsset(app, 11, "drumkits/eagle_call_reverb.wav")) loadedSamples++
            }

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
                    val loaded = audioEngine.loadPadWavFromUri(app, pad.padIndex, Uri.parse(uriString))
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
        requestSoundFontLoad(
            source = "uri:$uri",
            selectedIndex = { 0 },
            loader = { audioEngine.loadSoundFontFromUri(getApplication(), uri) },
            onLoaded = {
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
        )
    }

    fun selectSoundFontPreset(index: Int) {
        audioEngine.selectPreset(index)
        audioEngine.setLayerProgram(0, -1)
        updateActivePreset {
            val programs = it.layerPrograms.toMutableList().also {
                while (it.size < 4) it.add(PerformanceLayerCatalog.defaultPrograms[it.size])
            }
            programs[0] = -1
            it.copy(soundFontPresetIndex = index, layerPrograms = programs)
        }
        persistCurrentState()
    }

    fun selectLayerProgram(layerIndex: Int, programNumber: Int) {
        if (layerIndex !in 0..3) return
        if (PerformanceLayerCatalog.tonesFor(layerIndex).none { it.program == programNumber }) return
        if (!audioEngine.setLayerProgram(layerIndex, programNumber)) {
            _uiState.update { it.copy(statusMessage = "Esse timbre não está disponível no SoundFont carregado.") }
            return
        }
        updateActivePreset {
            val programs = it.layerPrograms.toMutableList().also {
                while (it.size < 4) it.add(PerformanceLayerCatalog.defaultPrograms[it.size])
            }
            programs[layerIndex] = programNumber
            it.copy(layerPrograms = programs)
        }
        persistCurrentState()
    }

    fun selectLayerOctave(layerIndex: Int, octaves: Int) {
        if (layerIndex !in 0..3 || octaves !in -2..2) return
        audioEngine.setLayerOctaveShift(layerIndex, octaves)
        updateActivePreset {
            val shifts = it.layerOctaves.toMutableList().also {
                while (it.size < 4) it.add(0)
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
        _uiState.update { state ->
            state.copy(learningFaderIndex = if (state.learningFaderIndex == index) null else index, learningGlobalControlIndex = null)
        }
    }

    fun learnGlobalControl(index: Int) {
        if (index !in 0..7) return
        val cancelling = _uiState.value.learningGlobalControlIndex == index
        _uiState.update { state ->
            state.copy(
                learningGlobalControlIndex = if (cancelling) null else index,
                learningFaderIndex = null,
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
        _uiState.update { it.copy(faderCcNumbers = faders, learningFaderIndex = null, statusMessage = "Fader ${index + 1} desvinculado") }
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
        if (index !in 0..3) return
        val volume = rawValue.coerceIn(0, 127) / 127f
        audioEngine.setLayerVolume(index, volume)
        _uiState.update { state ->
            val updated = List(4) { slot ->
                if (slot == index) volume else state.faderVolumes.getOrNull(slot) ?: 0f
            }
            state.copy(faderVolumes = updated)
        }
        updateActivePreset { preset ->
            val levels = List(4) { slot -> if (slot == index) volume else preset.layerVolumes.getOrNull(slot) ?: 0f }
            preset.copy(layerVolumes = levels)
        }
        masterMidiPersistJob?.cancel()
        masterMidiPersistJob = viewModelScope.launch { delay(500L); persistCurrentState() }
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
    }

    private fun updateEffects(transform: (CompanionPreset) -> CompanionPreset) {
        updateActivePreset { current -> transform(current).copy(effectSceneId = "custom") }
        val preset = _uiState.value.activePreset
        applyEffectsToEngine(preset)
        _uiState.update { state -> state.copy(
            faderVolumes = List(4) { index -> preset.layerVolumes.getOrNull(index)?.coerceIn(0f, 1f) ?: if (index == 0) 0.85f else 0f },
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
        val current = _uiState.value.activePreset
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
        updateActivePreset { scenePreset }
        applyEffectsToEngine(scenePreset)
        _uiState.update { state -> state.copy(
            delayMix = scenePreset.delayMix, delayFeedback = scenePreset.delayFeedback, delayTimeMs = scenePreset.delayTimeMs,
            reverbMix = scenePreset.reverbMix, reverbSize = scenePreset.reverbSize, reverbDamping = scenePreset.reverbDamping,
            chorusMix = scenePreset.chorusMix, chorusRate = scenePreset.chorusRate,
            drive = scenePreset.drive, stereoWidth = scenePreset.stereoWidth,
            effectSceneId = scenePreset.effectSceneId,
            statusMessage = "Cena FX ${sceneId.uppercase()} aplicada"
        ) }
        effectPersistJob?.cancel()
        effectPersistJob = viewModelScope.launch { delay(150L); persistCurrentState() }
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
                if (kitId == "estacoes_dunamis" && suggested == null &&
                    listOf("click", "guide", "guia", "vocal", "voz", "backing", "coral").any { token -> displayName.lowercase().contains(token) }) {
                    skipped += displayName
                    return@forEach
                }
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

    fun updatePadSettings(padIndex: Int, mode: String, start: Float, end: Float, normalize: Boolean) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val safeMode = mode.takeIf { it in setOf("ONE_SHOT", "HOLD", "LOOP") } ?: "ONE_SHOT"
        val safeStart = start.coerceIn(0f, 0.94f)
        val safeEnd = end.coerceIn(safeStart + 0.05f, 1f)
        audioEngine.setPadPlaybackMode(padIndex, safeMode.toNativePadMode())
        audioEngine.setPadTrim(padIndex, safeStart, safeEnd)
        audioEngine.setPadNormalize(padIndex, normalize)
        updatePad(padIndex) { it.copy(playbackMode = safeMode, trimStart = safeStart, trimEnd = safeEnd, normalize = normalize) }
        persistCurrentState()
        _uiState.update { it.copy(statusMessage = "Configurações do Pad ${padIndex + 1} salvas") }
    }

    fun releasePad(padIndex: Int) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIndex } ?: return
        if (pad.playbackMode == "HOLD") {
            val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
            audioEngine.noteOff(state.padMidiChannel - 1, note)
        }
    }

    fun triggerVirtualKeyDown(midiNote: Int, velocity: Int = 105) {
        audioEngine.noteOn(0, midiNote, velocity)
        _uiState.update { it.copy(activeNotes = it.activeNotes + midiNote) }
    }

    fun triggerVirtualKeyUp(midiNote: Int) {
        audioEngine.noteOff(0, midiNote)
        _uiState.update { it.copy(activeNotes = it.activeNotes - midiNote) }
    }

    private val latchedChromaticPads = mutableSetOf<Int>()

    fun triggerPad(padIndex: Int, velocity: Int = 115) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val channel = state.padMidiChannel - 1
        val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
        if (state.activePreset.padKitId == "chromatic_pad") {
            if (latchedChromaticPads.remove(padIndex)) {
                audioEngine.noteOff(channel, note)
            } else {
                audioEngine.noteOn(channel, note, velocity)
                latchedChromaticPads.add(padIndex)
            }
        } else {
            audioEngine.noteOn(channel, note, velocity)
        }
        flashPadVisual(padIndex)

        if (state.rgbModeIsTouchReactive() && state.isMidiConnected) {
            flashPhysicalPad(padIndex)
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
        updateActivePreset { it.copy(rgbMode = mode) }
        persistCurrentState()
        if (isAnimatedRgbMode(mode)) {
            startRgbModeAnimation()
        } else {
            pushCurrentRgbStateToDevice()
        }
    }

    fun setBpm(bpm: Int) {
        val clamped = bpm.coerceIn(40, 240)
        val current = _uiState.value.activePreset
        val syncedDelay = if (current.delaySyncEnabled) delayTimeForBpm(clamped, current.delayDivision) else current.delayTimeMs
        updateActivePreset { it.copy(bpm = clamped, delayTimeMs = syncedDelay) }
        if (current.delaySyncEnabled) audioEngine.setDelayTimeMs(syncedDelay)
        persistCurrentState()
        // The BPM animation loop reads the latest tempo on each step; do not restart
        // or pile up pending USB packets while the slider is being dragged.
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
        if (!_uiState.value.isMidiConnected || _uiState.value.presets.isEmpty()) return
        if (startupAnimationDoneForConnection || startupRgbJob?.isActive == true) return
        startupAnimationDoneForConnection = true
        startStartupRgbAnimation()
    }

    /** One-byte LED accent keeps each hardware write inside the measured 100 ms safety window. */
    private fun accentForPad(padIndex: Int, mode: RgbLightingMode): LedAccent {
        val pad = _uiState.value.activePreset.pads.firstOrNull { it.padIndex == padIndex }
        val color = Color(pad?.colorHex ?: 0xFFB7EF00)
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
            val from = displayedColors[padIndex] ?: originalColors[padIndex] ?: 0xFFB7EF00L
            val target = targetColors[padIndex] ?: black
            if (from != target) {
                queuedPackets += enqueueRgbColorDiff(padIndex, from, target)
                displayedColors[padIndex] = target
            }
        }
        physicalHighlightedPads = (0 until Smk37RgbProtocol.PAD_COUNT)
            .filter { displayedColors[it] != (originalColors[it] ?: 0xFFB7EF00L) }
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
        val frames = framesForColorMode(mode)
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
        if (!_uiState.value.isMidiConnected) return
        val mode = _uiState.value.activePreset.rgbMode
        if (!isAnimatedRgbMode(mode)) return
        startupRgbJob?.cancel()
        rgbAnimationJob?.cancel()
        if (mode.usesColorFrames) {
            startColorFrameAnimation(mode)
            return
        }
        val frames = framesForMode(mode)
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
                            .firstOrNull { it.padIndex == padIndex }?.colorHex ?: 0xFFB7EF00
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

    private fun flashPhysicalPad(padIndex: Int) {
        val accent = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
        enqueuePadColorComponent(padIndex, accent.component, accent.highlightValue)
        viewModelScope.launch {
            delay(420L)
            val restored = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
            enqueuePadColorComponent(padIndex, restored.component, restored.originalValue)
        }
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
                        .firstOrNull { it.padIndex == padIndex }?.colorHex ?: 0xFFB7EF00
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

    private fun updateMidiStatus(message: String) {
        // MIDI knobs and aftertouch can send dense event streams. Do not force a
        // Compose update for every diagnostic string while live audio is running.
        val now = System.nanoTime()
        if (now - lastMidiStatusUpdateNanos >= 80_000_000L) {
            lastMidiStatusUpdateNanos = now
            _uiState.update { it.copy(lastMidiInputMessage = message) }
        }
    }

    private fun handleMidiEvent(event: MidiEvent) {
        when (event) {
            is MidiEvent.NoteOn -> {
                val state = _uiState.value
                val binding = "NOTE:${event.channel}:${event.note}"
                when {
                    state.learningGlobalControlIndex != null -> {
                        updateMidiStatus("Nota ON ${event.note} · CH ${event.channel + 1} · vel ${event.velocity}")
                        handleAssignableControl(
                            binding = binding,
                            rawValue = event.velocity,
                            displayName = "Nota ${event.note} · CH ${event.channel + 1}"
                        )
                    }
                    state.globalMidiBindings.indexOf(binding) >= 0 -> {
                        updateMidiStatus("Nota ON ${event.note} · CH ${event.channel + 1} · vel ${event.velocity}")
                        applyGlobalControlValue(state.globalMidiBindings.indexOf(binding), event.velocity)
                    }
                    else -> {
                        // Send the note to the native engine before UI diagnostics,
                        // active-key state, and the physical-pad RGB feedback.
                        audioEngine.noteOn(event.channel, event.note, event.velocity)
                        updateMidiStatus("Nota ON ${event.note} · CH ${event.channel + 1} · vel ${event.velocity}")
                        if (event.channel == state.padMidiChannel - 1) {
                            val padIdx = Smk37RgbProtocol.padIndexForMidiNote(event.note, state.padBaseNote)
                            if (padIdx in 0 until Smk37RgbProtocol.PAD_COUNT) {
                                flashPadVisual(padIdx)
                                if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIdx)
                            }
                        } else {
                            _uiState.update { it.copy(activeNotes = it.activeNotes + event.note) }
                        }
                    }
                }
            }
            is MidiEvent.NoteOff -> {
                val state = _uiState.value
                val binding = "NOTE:${event.channel}:${event.note}"
                if (state.learningGlobalControlIndex != null) {
                    updateMidiStatus("Nota OFF ${event.note} · CH ${event.channel + 1}")
                    handleAssignableControl(
                        binding = binding,
                        rawValue = 0,
                        displayName = "Nota ${event.note} · CH ${event.channel + 1}"
                    )
                } else {
                    val assignedIndex = state.globalMidiBindings.indexOf(binding)
                    if (assignedIndex >= 0) {
                        updateMidiStatus("Nota OFF ${event.note} · CH ${event.channel + 1}")
                        applyGlobalControlValue(assignedIndex, 0)
                    } else {
                        audioEngine.noteOff(event.channel, event.note)
                        updateMidiStatus("Nota OFF ${event.note} · CH ${event.channel + 1}")
                        if (event.channel != state.padMidiChannel - 1) {
                            _uiState.update { it.copy(activeNotes = it.activeNotes - event.note) }
                        }
                    }
                }
            }
            is MidiEvent.ControlChange -> {
                updateMidiStatus("CC ${event.controller} · CH ${event.channel + 1} · valor ${event.value}")
                handleAssignableControl(
                    binding = "CC:${event.controller}",
                    rawValue = event.value,
                    ccNumber = event.controller,
                    midiChannel = event.channel,
                    displayName = "CC ${event.controller}"
                )
            }
            is MidiEvent.ChannelAftertouch -> {
                updateMidiStatus("Aftertouch · CH ${event.channel + 1} · valor ${event.pressure}")
                handleAssignableControl(
                    binding = "AT:${event.channel}",
                    rawValue = event.pressure,
                    displayName = "Aftertouch CH ${event.channel + 1}"
                )
            }
            is MidiEvent.PolyAftertouch -> {
                updateMidiStatus("Poly Aftertouch · CH ${event.channel + 1} · nota ${event.note} · valor ${event.pressure}")
                handleAssignableControl(
                    binding = "PAT:${event.channel}",
                    rawValue = event.pressure,
                    displayName = "Poly Aftertouch CH ${event.channel + 1}"
                )
            }
            is MidiEvent.PitchBend -> {
                updateMidiStatus("Pitch Bend · CH ${event.channel + 1} · valor ${event.value}")
                handleAssignableControl(
                    binding = "PB:${event.channel}",
                    rawValue = (event.value * 127f / 16383f).toInt().coerceIn(0, 127),
                    displayName = "Pitch Bend CH ${event.channel + 1}"
                )
            }
        }
    }

    private fun handleAssignableControl(
        binding: String,
        rawValue: Int,
        ccNumber: Int? = null,
        midiChannel: Int = 0,
        displayName: String
    ) {
        val state = _uiState.value
        val globalLearningIndex = state.learningGlobalControlIndex
        val faderLearningIndex = state.learningFaderIndex

        if (globalLearningIndex != null) {
            val globalAssignments = state.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
            val faderAssignments = state.faderCcNumbers.toMutableList().also { while (it.size < 4) it.add(null) }
            val previousOwner = globalAssignments.indexOf(binding).takeIf { it >= 0 && it != globalLearningIndex }
            globalAssignments.indices.forEach { index ->
                if (index != globalLearningIndex && globalAssignments[index] == binding) globalAssignments[index] = null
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
            _uiState.update {
                it.copy(
                    faderCcNumbers = faderAssignments,
                    globalMidiBindings = globalAssignments,
                    learningFaderIndex = null,
                    statusMessage = learnStatus
                )
            }
            viewModelScope.launch {
                dataStore.saveControlMidiMappings(faderAssignments, globalAssignments)
            }
            setPerformanceLayerVolume(faderLearningIndex, rawValue)
            return
        }

        if (ccNumber != null) {
            val layerIndex = state.faderCcNumbers.indexOf(ccNumber)
            if (layerIndex >= 0) {
                setPerformanceLayerVolume(layerIndex, rawValue)
                return
            }
        }

        val globalIndex = state.globalMidiBindings.indexOf(binding)
        if (globalIndex >= 0) {
            applyGlobalControlValue(globalIndex, rawValue)
            return
        }
        if (ccNumber != null) {
            audioEngine.controlChange(midiChannel, ccNumber, rawValue)
        }
    }

    private fun flashPadVisual(padIndex: Int) {
        padFlashJob?.cancel()
        _uiState.update { it.copy(lastTriggeredPad = padIndex) }
        padFlashJob = viewModelScope.launch {
            delay(180L)
            _uiState.update { it.copy(lastTriggeredPad = null) }
        }
    }

    private fun updateActivePreset(transform: (CompanionPreset) -> CompanionPreset) {
        _uiState.update { state ->
            val updatedList = state.presets.map { p ->
                if (p.id == state.activePresetId) transform(p) else p
            }
            state.copy(presets = updatedList)
        }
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
        padFlashJob?.cancel()
        masterMidiPersistJob?.cancel()
        effectPersistJob?.cancel()
        padKitLoadJob?.cancel()
        stopRgbAnimations(clearQueue = true)
        rgbWriteQueue.close()
        midiController.release()
        // SharedAudioEngine is process-wide and is also used by StudioRecorderActivity.
        // A ViewModel must not destroy its native handle when this Activity is recreated.
        super.onCleared()
    }
}

private fun MainUiState.rgbModeIsTouchReactive(): Boolean =
    activePreset.rgbMode == RgbLightingMode.TOUCH_REACTIVE

private fun String.toNativePadMode(): Int = when (this) { "HOLD" -> 1; "LOOP" -> 2; else -> 0 }
private fun String.padModeLabel(): String = when (this) { "HOLD" -> "HOLD / pressionado"; "LOOP" -> "LOOP / toque para parar"; else -> "ONE SHOT" }
