package com.smk37.companion

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smk37.companion.audio.SharedAudioEngine
import com.smk37.companion.audio.StartupChime
import com.smk37.companion.ui.CompanionRoute
import com.smk37.companion.ui.MainViewModel
import com.smk37.companion.ui.RgbControlScreen
import com.smk37.companion.ui.StageScreen
import com.smk37.companion.ui.components.TopConnectionBar
import com.smk37.companion.ui.theme.DeepBlack
import com.smk37.companion.ui.theme.SMK37CompanionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blePermissionsLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { /* Handled gracefully by MidiManager */ }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blePermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            )
        }

        setContent {
            SMK37CompanionTheme {
                SMK37CompanionApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // File pickers, camera/media apps and route changes can close or invalidate
        // an audio output stream. Reopen it when the instrument returns to foreground.
        SharedAudioEngine.instance.start()
    }
}

@Composable
private fun SMK37CompanionApp(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val startupChime = remember(context) { StartupChime(context) }
    var targetWavPadIndex by remember { mutableIntStateOf(0) }
    var targetWavPackKitId by remember { mutableStateOf("worship_morada") }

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
            val name = queryDisplayName(context, uri) ?: "SoundFont.sf2"
            viewModel.loadSoundFont(uri, name)
        }
    }

    val wavPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "Pad_${targetWavPadIndex + 1}.wav"
            viewModel.loadPadWav(targetWavPadIndex, uri, name)
        }
    }

    val wavPackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val files = uris.mapIndexed { index, uri ->
                uri to (queryDisplayName(context, uri) ?: "WAV_${index + 1}.wav")
            }
            viewModel.loadPadWavPack(targetWavPackKitId, files)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DeepBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TopConnectionBar(
                route = uiState.route,
                onSelectRoute = viewModel::selectRoute,
                isMidiConnected = uiState.isMidiConnected,
                usbMidiEnabled = uiState.usbMidiEnabled,
                connectedDeviceName = uiState.connectedDeviceName,
                midiDevices = uiState.midiDevices,
                onToggleUsbMidi = viewModel::toggleUsbMidiConnection,
                onConnectDeviceById = viewModel::connectMidiDevice,
                presets = uiState.presets,
                activePreset = uiState.activePreset,
                onSelectPreset = viewModel::selectPreset,
                onCreatePreset = viewModel::createNewPreset,
                onToggleFavorite = viewModel::toggleActivePresetFavorite,
                onOpenStudio = {
                    context.startActivity(Intent(context, StudioRecorderActivity::class.java))
                }
            )

            when (uiState.route) {
                CompanionRoute.STAGE -> {
                    StageScreen(
                        uiState = uiState,
                        onPickSoundFont = { sf2Picker.launch(arrayOf("*/*")) },
                        onSelectSoundFontPreset = viewModel::selectSoundFontPreset,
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
                        onClearFaderMapping = viewModel::clearFaderMapping,
                        onClearGlobalControl = viewModel::clearGlobalControl,
                        onSelectPreset = viewModel::selectPreset,
                        onToggleFavorite = viewModel::toggleActivePresetFavorite,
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
                        faderVolumes = uiState.faderVolumes,
                        learningFaderIndex = uiState.learningFaderIndex,
                        onLearnFader = viewModel::learnFader,
                        onSelectLayerProgram = viewModel::selectLayerProgram,
                        onSelectLayerOctave = viewModel::selectLayerOctave,
                        globalMidiBindings = uiState.globalMidiBindings,
                        learningGlobalControlIndex = uiState.learningGlobalControlIndex,
                        onLearnGlobalControl = viewModel::learnGlobalControl,
                        ambienceEnabled = uiState.ambienceEnabled,
                        onAmbienceEnabledChange = viewModel::setAmbienceEnabled
                    )
                }

                CompanionRoute.RGB_CONTROL -> {
                    RgbControlScreen(
                        uiState = uiState,
                        onSelectMode = viewModel::setRgbMode,
                        onBpmChange = viewModel::setBpm,
                        onSelectPadColor = viewModel::setPadColor,
                        onApplyColorToAll = viewModel::applyPaletteToAllPads,
                        onPushRgbNow = viewModel::pushCurrentRgbStateToDevice,
                        onStartupSoundEnabledChange = viewModel::setStartupSoundEnabled
                    )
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
