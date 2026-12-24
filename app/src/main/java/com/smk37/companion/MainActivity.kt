package com.smk37.companion

import android.Manifest
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.BatteryManager
import android.net.Uri
import android.os.Build
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smk37.companion.audio.StartupChime
import com.smk37.companion.audio.InstrumentAudioFocus
import com.smk37.companion.audio.SharedInstrumentAudioFocus
import com.smk37.companion.ui.CompanionRoute
import com.smk37.companion.ui.MainViewModel
import com.smk37.companion.ui.MainUiState
import com.smk37.companion.ui.StageScreen
import com.smk37.companion.ui.WorkspaceNavigationBar
import com.smk37.companion.ui.WorkspaceNavigationRail
import com.smk37.companion.ui.WorkspaceSection
import com.smk37.companion.ui.components.TopConnectionBar
import com.smk37.companion.ui.theme.DeepBlack
import com.smk37.companion.ui.theme.SMK37CompanionTheme

class MainActivity : ComponentActivity() {
    private lateinit var instrumentAudioFocus: InstrumentAudioFocus

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        instrumentAudioFocus = SharedInstrumentAudioFocus.get(this)

        setContent {
            SMK37CompanionApp(instrumentAudioFocus)
        }
    }

    override fun onResume() {
        super.onResume()
        instrumentAudioFocus.request()
    }

    override fun onPause() {
        instrumentAudioFocus.abandon()
        super.onPause()
    }

    override fun onDestroy() {
        if (isFinishing) SharedInstrumentAudioFocus.release()
        super.onDestroy()
    }
}

@Composable
private fun SMK37CompanionApp(audioFocus: InstrumentAudioFocus) {
    val viewModel: MainViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsState()
    SMK37CompanionTheme {
        SMK37CompanionAppContent(audioFocus, viewModel, uiState)
    }
}

@Composable
private fun SMK37CompanionAppContent(
    audioFocus: InstrumentAudioFocus,
    viewModel: MainViewModel,
    uiState: MainUiState
) {
    val audioOutputRoutes by audioFocus.availableRoutes.collectAsState()
    val selectedAudioRoute by audioFocus.selectedRoute.collectAsState()
    val audioRouteStatus by audioFocus.routeStatus.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var pendingMidiDeviceId by remember { mutableStateOf<Int?>(null) }
    val startupChime = remember(context) { StartupChime(context) }
    var targetWavPadIndex by remember { mutableIntStateOf(0) }
    var targetWavPackKitId by remember { mutableStateOf("worship_morada") }
    var workspaceSection by remember { mutableStateOf(WorkspaceSection.TOCAR) }
    var onboardingStep by remember { mutableIntStateOf(0) }
    var exportBackupContents by remember { mutableStateOf<String?>(null) }
    var pendingDiagnosticsReport by remember { mutableStateOf("") }
    var pendingMidiExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingBackupImport by remember { mutableStateOf<String?>(null) }
    var phoneBatteryPercent by remember { mutableIntStateOf(-1) }
    var phoneBatteryCharging by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: android.content.Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) phoneBatteryPercent = (level * 100 / scale).coerceIn(0, 100)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                phoneBatteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val openStudio = {
        context.startActivity(Intent(context, StudioRecorderActivity::class.java))
    }
    val selectWorkspaceSection: (WorkspaceSection) -> Unit = { destination ->
        workspaceSection = destination
        viewModel.selectRoute(CompanionRoute.STAGE)
    }

    val blePermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            val selectedDeviceId = pendingMidiDeviceId
            pendingMidiDeviceId = null
            if (selectedDeviceId != null) viewModel.connectMidiDevice(selectedDeviceId)
            else viewModel.toggleUsbMidiConnection()
        } else {
            pendingMidiDeviceId = null
            coroutineScope.launch { snackbarHostState.showSnackbar("Permissão Bluetooth negada. Você pode liberar em Ajustes do Android.") }
        }
    }
    val bluetoothPermissionMissing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
    )
    val toggleMidiConnection = {
        viewModel.toggleUsbMidiConnection()
    }
    val connectMidiDevice = { deviceId: Int ->
        val selectedTransport = uiState.midiDevices.firstOrNull { it.id == deviceId }?.transportType
        if (selectedTransport == "BLE" && bluetoothPermissionMissing) {
            pendingMidiDeviceId = deviceId
            blePermissionsLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
        } else {
            viewModel.connectMidiDevice(deviceId)
        }
    }

    DisposableEffect(startupChime) {
        onDispose { startupChime.release() }
    }

    LaunchedEffect(uiState.startupSoundPreferenceLoaded) {
        if (uiState.startupSoundPreferenceLoaded && uiState.startupSoundEnabled) {
            startupChime.play()
        }
    }

    val sf2Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = queryDisplayName(context, uri) ?: "SoundFont.sf2"
            viewModel.loadSoundFont(uri, name)
        }
    }

    val wavPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = queryDisplayName(context, uri) ?: "Pad_${targetWavPadIndex + 1}.wav"
            viewModel.loadPadWav(targetWavPadIndex, uri, name)
        }
    }

    val wavPackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            val files = uris.mapIndexed { index, uri ->
                uri to (queryDisplayName(context, uri) ?: "WAV_${index + 1}.wav")
            }
            viewModel.loadPadWavPack(targetWavPackKitId, files)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            val payload = exportBackupContents
            coroutineScope.launch(Dispatchers.IO) {
                runCatching {
                    require(!payload.isNullOrBlank())
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(payload) }
                        ?: error("Não foi possível criar o arquivo")
                }.onSuccess {
                    withContext(Dispatchers.Main) { snackbarHostState.showSnackbar("Backup exportado com sucesso.") }
                }.onFailure {
                    android.util.Log.e("SMK37Backup", "Backup export failed", it)
                    withContext(Dispatchers.Main) { snackbarHostState.showSnackbar("Não foi possível salvar o backup.") }
                }
            }
        }
    }
    val diagnosticsExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            val payload = pendingDiagnosticsReport
            coroutineScope.launch(Dispatchers.IO) {
                runCatching {
                    require(payload.isNotBlank())
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(payload) }
                        ?: error("Não foi possível criar o relatório")
                }.onSuccess {
                    withContext(Dispatchers.Main) { snackbarHostState.showSnackbar("Relatório de diagnóstico exportado.") }
                }.onFailure {
                    android.util.Log.e("SMK37Diagnostics", "Diagnostics report export failed", it)
                    withContext(Dispatchers.Main) { snackbarHostState.showSnackbar("Não foi possível exportar o relatório.") }
                }
            }
        }
    }
    val midiExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/midi")
    ) { uri: Uri? ->
        val payload = pendingMidiExportBytes
        pendingMidiExportBytes = null
        if (uri != null && payload != null) {
            coroutineScope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(payload) }
                        ?: error("Não foi possível criar o arquivo MIDI")
                }.onSuccess {
                    withContext(Dispatchers.Main) { snackbarHostState.showSnackbar("Arquivo MIDI exportado.") }
                }.onFailure {
                    android.util.Log.e("SMK37Midi", "MIDI export failed", it)
                    withContext(Dispatchers.Main) { snackbarHostState.showSnackbar("Não foi possível salvar o arquivo MIDI.") }
                }
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                val contents = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Arquivo indisponível")
                }.getOrElse {
                    android.util.Log.e("SMK37Backup", "Backup read failed", it)
                    null
                }
                withContext(Dispatchers.Main) {
                    if (contents.isNullOrBlank()) snackbarHostState.showSnackbar("Não foi possível ler o backup.")
                    else pendingBackupImport = contents
                }
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    if (!uiState.onboardingComplete) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(when (onboardingStep) { 0 -> "1 de 3 · Conectar"; 1 -> "2 de 3 · Testar um Pad"; else -> "3 de 3 · Escolher um Kit" }) },
            text = {
                Text(when (onboardingStep) {
                    0 -> "Ative a sessão MIDI e conecte o SMK-37 por USB ou Bluetooth. O status da conexão fica visível no topo."
                    1 -> "Toque no botão abaixo para ouvir um som de teste. O áudio é gerado pelo próprio SMK37 Companion."
                    else -> "Abra a biblioteca de kits, escolha um banco e importe os seus próprios samples WAV quando necessário."
                })
            },
            confirmButton = {
                Button(onClick = {
                    when (onboardingStep) {
                        0 -> {
                            if (!uiState.usbMidiEnabled) toggleMidiConnection() else viewModel.refreshMidiDevices()
                            onboardingStep = 1
                        }
                        1 -> {
                            coroutineScope.launch {
                                viewModel.triggerPad(0)
                                delay(700)
                                viewModel.releasePad(0)
                            }
                            onboardingStep = 2
                        }
                        else -> { workspaceSection = WorkspaceSection.SONS; viewModel.completeOnboarding() }
                    }
                }) { Text(when (onboardingStep) { 0 -> "Procurar SMK-37"; 1 -> "Ouvir Pad 1"; else -> "Abrir biblioteca de kits" }) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.completeOnboarding() }) { Text("Configurar depois") }
            }
        )
    }

    if (pendingBackupImport != null) {
        AlertDialog(
            onDismissRequest = { pendingBackupImport = null },
            title = { Text("Substituir presets e configurações?") },
            text = { Text("A importação substituirá os presets e mapeamentos atuais deste app. Exporte um backup antes de continuar.") },
            confirmButton = {
                Button(onClick = {
                    val payload = pendingBackupImport
                    pendingBackupImport = null
                    if (payload != null) coroutineScope.launch { viewModel.importBackupJson(payload) }
                }) { Text("Importar e substituir") }
            },
            dismissButton = { TextButton(onClick = { pendingBackupImport = null }) { Text("Cancelar") } }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DeepBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            val wideWorkspace = maxWidth >= 900.dp
            Column(modifier = Modifier.fillMaxSize()) {
                if (phoneBatteryPercent in 0..15 && !phoneBatteryCharging) {
                    Surface(color = Color(0xFF4A251F), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(
                            "BATERIA DO APARELHO EM ${phoneBatteryPercent}% · conecte à energia ou ative a economia do Android. O áudio pode ser afetado se o sistema limitar o app.",
                            color = Color(0xFFFFD6CC), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                TopConnectionBar(
                    isMidiConnected = uiState.isMidiConnected,
                    isMidiConnecting = uiState.isMidiConnecting,
                    midiConnectionStatus = uiState.midiConnectionStatus,
                    usbMidiEnabled = uiState.usbMidiEnabled,
                    connectedDeviceName = uiState.connectedDeviceName,
                    midiDevices = uiState.midiDevices,
                    onToggleUsbMidi = toggleMidiConnection,
                    onRetryMidiConnection = viewModel::connectMidi,
                    onConnectDeviceById = connectMidiDevice,
                    presets = uiState.presets,
                    activePreset = uiState.activePreset,
                    onSelectPreset = viewModel::selectPreset,
                    onCreatePreset = viewModel::createNewPreset,
                    onDuplicatePreset = viewModel::duplicateActivePreset,
                    onToggleFavorite = viewModel::toggleActivePresetFavorite
                )

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (wideWorkspace) {
                        WorkspaceNavigationRail(
                            selected = workspaceSection,
                            onSelect = selectWorkspaceSection
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                StageScreen(
                                    uiState = uiState,
                                    onPickSoundFont = { sf2Picker.launch(arrayOf("*/*")) },
                                    onSelectSoundFontPreset = viewModel::selectSoundFontPreset,
                                    onToggleSoundFontFavorite = viewModel::toggleSoundFontFavorite,
                                    onMasterVolumeChange = viewModel::setMasterVolume,
                                    onOctaveChange = viewModel::setOctaveShift,
                                    onKeyDown = viewModel::triggerVirtualKeyDown,
                                    onKeyUp = viewModel::triggerVirtualKeyUp,
                                    onTriggerPad = viewModel::triggerPad,
                                    onReleasePad = viewModel::releasePad,
                                    onUpdatePadSettings = viewModel::updatePadSettings,
                                    onPickWavForPad = { padIdx ->
                                        targetWavPadIndex = padIdx
                                        wavPicker.launch(arrayOf("audio/wav", "audio/x-wav", "*/*"))
                                    },
                                    onImportWavPack = {
                                        targetWavPackKitId = uiState.activePreset.padKitId
                                        wavPackPicker.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*"))
                                    },
                                    onPadVolumeChange = viewModel::setPadVolume,
                                    onLoadOptionalEagleSample = viewModel::loadOptionalEagleSample,
                                    onClearFaderMapping = viewModel::clearFaderMapping,
                                    onClearGlobalControl = viewModel::clearGlobalControl,
                                    onSelectPreset = viewModel::selectPreset,
                                    onToggleFavorite = viewModel::toggleActivePresetFavorite,
                                    onBpmChange = viewModel::setBpm,
                                    onPanicStop = viewModel::panicStop,
                                    onRestartAudio = viewModel::restartAudioEngine,
                                    onDelaySyncChange = viewModel::setDelaySyncEnabled,
                                    onDelayDivisionChange = viewModel::setDelayDivision,
                                    padMidiChannel = uiState.padMidiChannel,
                                    padBaseNote = uiState.padBaseNote,
                                    onSelectPadKit = viewModel::selectPadKit,
                                    onSelectRhythmPack = viewModel::selectRhythmPack,
                                    onPadMidiChannelChange = viewModel::setPadMidiChannel,
                                    onPadBaseNoteChange = viewModel::setPadBaseNote,
                                    delayMix = uiState.delayMix,
                                    delayFeedback = uiState.delayFeedback,
                                    delayTimeMs = uiState.delayTimeMs,
                                    eqLowDb = uiState.activePreset.eqLowDb,
                                    eqMidDb = uiState.activePreset.eqMidDb,
                                    eqHighDb = uiState.activePreset.eqHighDb,
                                    reverbMix = uiState.reverbMix,
                                    reverbSize = uiState.reverbSize,
                                    reverbDamping = uiState.reverbDamping,
                                    chorusMix = uiState.chorusMix,
                                    chorusRate = uiState.chorusRate,
                                    drive = uiState.drive,
                                    stereoWidth = uiState.stereoWidth,
                                    effectSceneId = uiState.effectSceneId,
                                    onDelayChange = viewModel::setDelayMix,
                                    onDelayFeedbackChange = viewModel::setDelayFeedback,
                                    onDelayTimeChange = viewModel::setDelayTimeMs,
                                    onEqLowChange = viewModel::setEqLow,
                                    onEqMidChange = viewModel::setEqMid,
                                    onEqHighChange = viewModel::setEqHigh,
                                    onReverbChange = viewModel::setReverbMix,
                                    onReverbSizeChange = viewModel::setReverbSize,
                                    onReverbDampingChange = viewModel::setReverbDamping,
                                    onChorusChange = viewModel::setChorusMix,
                                    onChorusRateChange = viewModel::setChorusRate,
                                    onDriveChange = viewModel::setDrive,
                                    onStereoWidthChange = viewModel::setStereoWidth,
                                    onApplyEffectScene = viewModel::applyEffectScene,
                                    faderCcNumbers = uiState.faderCcNumbers,
                                    faderLayerTargets = uiState.faderLayerTargets,
                                    faderBank = uiState.faderBank,
                                    faderVolumes = uiState.faderVolumes,
                                    faderPans = uiState.faderPans,
                                    faderMutes = uiState.faderMutes,
                                    faderSolos = uiState.faderSolos,
                                    layerEffects = uiState.activePreset.layerEffects,
                                    onLayerEffectsChange = viewModel::setLayerEffects,
                                    onLayerVolumeChange = viewModel::setLayerMixerVolume,
                                    onLayerPanChange = viewModel::setLayerPan,
                                    onLayerMuteChange = viewModel::setLayerMute,
                                    onLayerSoloChange = viewModel::setLayerSolo,
                                    learningFaderIndex = uiState.learningFaderIndex,
                                    testingFaderIndex = uiState.testingFaderIndex,
                                    onLearnFader = viewModel::learnFader,
                                    onTestFader = viewModel::testFader,
                                    onSelectFaderLayer = viewModel::setFaderLayerTarget,
                                    onSelectFaderBank = viewModel::setFaderLayerBank,
                                    onSelectLayerProgram = viewModel::selectLayerProgram,
                                    onSelectLayerOctave = viewModel::selectLayerOctave,
                                    modulationEnabled = uiState.modulationEnabled,
                                    modulationCcNumber = uiState.modulationCcNumber,
                                    modulationValue = uiState.modulationValue,
                                    learningModulation = uiState.learningModulation,
                                    onLearnModulation = viewModel::learnModulation,
                                    onModulationEnabledChange = viewModel::setModulationEnabled,
                                    patchModeEnabled = uiState.patchModeEnabled,
                                    patchTargetLayer = uiState.patchTargetLayer,
                                    lastPatchProgram = uiState.lastPatchProgram,
                                    onPatchModeEnabledChange = viewModel::setPatchModeEnabled,
                                    onPatchTargetLayerChange = viewModel::setPatchTargetLayer,
                                    globalMidiBindings = uiState.globalMidiBindings,
                                    learningGlobalControlIndex = uiState.learningGlobalControlIndex,
                                    onLearnGlobalControl = viewModel::learnGlobalControl,
                                    ambienceEnabled = uiState.ambienceEnabled,
                                    onAmbienceEnabledChange = viewModel::setAmbienceEnabled,
                                    onSelectRgbMode = viewModel::setRgbMode,
                                    onToggleRgbFavorite = viewModel::toggleRgbFavorite,
                                    onSelectPadColor = viewModel::setPadColor,
                                    onApplyColorToAll = viewModel::applyPaletteToAllPads,
                                    onPushRgbNow = viewModel::pushCurrentRgbStateToDevice,
                                    rgbFavoriteModeIds = uiState.rgbFavoriteModeIds,
                                    onStartupSoundEnabledChange = viewModel::setStartupSoundEnabled,
                                    onExportBackup = {
                                        coroutineScope.launch {
                                            exportBackupContents = runCatching { viewModel.exportBackupJson() }.getOrElse {
                                                android.util.Log.e("SMK37Backup", "Backup create failed", it)
                                                snackbarHostState.showSnackbar("Não foi possível preparar o backup.")
                                                null
                                            }
                                            if (!exportBackupContents.isNullOrBlank()) backupExportLauncher.launch("smk37-backup.json")
                                        }
                                    },
                                    onImportBackup = { backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                    onOpenStudio = openStudio,
                                    onMovePresetInSetlist = viewModel::movePresetInSetlist,
                                    onArpeggiatorEnabled = viewModel::setArpeggiatorEnabled,
                                    onArpeggiatorMode = viewModel::setArpeggiatorMode,
                                    onArpeggiatorDivision = viewModel::setArpeggiatorDivision,
                                    onArpeggiatorOctaves = viewModel::setArpeggiatorOctaves,
                                    onArpeggiatorSwing = viewModel::setArpeggiatorSwing,
                                    onArpeggiatorHold = viewModel::setArpeggiatorHold,
                                    onClearArpeggiatorHold = viewModel::clearArpeggiatorHold,
                                    onNoteRepeatEnabled = viewModel::setNoteRepeatEnabled,
                                    onNoteRepeatDivision = viewModel::setNoteRepeatDivision,
                                    onScaleEnabled = viewModel::setScaleEnabled,
                                    onScaleRoot = viewModel::setScaleRoot,
                                    onScaleType = viewModel::setScaleType,
                                    onChordType = viewModel::setChordType,
                                    onSelectSequencerPattern = viewModel::setActiveSequencerPattern,
                                    onCopySequencerPattern = viewModel::copySequencerPatternToNext,
                                    onToggleSequencerStep = viewModel::toggleSequencerStep,
                                    onClearSequencerPattern = viewModel::clearSequencerPattern,
                                    onToggleSequencerPlayback = viewModel::toggleSequencerPlayback,
                                    onTestAudioOutput = viewModel::testAudioOutput,
                                    audioOutputRoutes = audioOutputRoutes,
                                    selectedAudioRouteId = selectedAudioRoute?.id,
                                    audioRouteStatus = audioRouteStatus,
                                    onSelectAudioRoute = audioFocus::selectOutputRoute,
                                    onTestLedOutput = viewModel::testLedOutput,
                                    onExportDiagnostics = {
                                        pendingDiagnosticsReport = viewModel.buildDiagnosticsReport() +
                                            "\nRota de áudio selecionada: " + audioRouteStatus + "\n"
                                        diagnosticsExportLauncher.launch("SMK37-Diagnostico-${System.currentTimeMillis()}.txt")
                                    },
                                    isMidiRecording = uiState.isMidiRecording,
                                    midiRecordedEventCount = uiState.midiRecordedEventCount,
                                    onToggleMidiRecording = viewModel::toggleMidiRecording,
                                    onExportMidiRecording = {
                                        pendingMidiExportBytes = viewModel.exportMidiTake()
                                        if (pendingMidiExportBytes != null) midiExportLauncher.launch("SMK37-Captura-" + System.currentTimeMillis() + ".mid")
                                    },
                                    studioPreferences = uiState.studioPreferences,
                                    onStudioPreferencesChange = viewModel::setStudioPreferences,
                                    onUpdateSongPreset = viewModel::updateSongPreset,
                                    onRegisterRhythmTap = viewModel::registerRhythmTap,
                                    onUndoPreset = viewModel::undoPresetChange,
                                    onRedoPreset = viewModel::redoPresetChange,
                                    modifier = Modifier.fillMaxSize(),
                                    section = workspaceSection,
                                    onNavigate = selectWorkspaceSection
                                )
                    }
                }

                if (!wideWorkspace) {
                    WorkspaceNavigationBar(
                        selected = workspaceSection,
                        onSelect = selectWorkspaceSection
                    )
                }
            }

            if (uiState.studioPreferences.showModeLocked) {
                Box(
                    modifier = Modifier.fillMaxSize().background(DeepBlack.copy(alpha = 0.97f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                    ) {
                        Text("MODO PALCO BLOQUEADO", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
                        Text("Os controles estão protegidos contra toques acidentais.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                        Button(onClick = {
                            viewModel.setStudioPreferences(uiState.studioPreferences.copy(showModeLocked = false))
                        }) { Text("DESBLOQUEAR") }
                    }
                }
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }.getOrNull()
}
