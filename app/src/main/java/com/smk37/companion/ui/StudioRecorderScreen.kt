package com.smk37.companion.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.SystemClock
import android.os.StatFs
import android.provider.MediaStore
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.smk37.companion.audio.SharedAudioEngine
import com.smk37.companion.recording.CameraVideoRecorder
import com.smk37.companion.recording.StudioMediaMuxer
import com.smk37.companion.ui.theme.CoralAlert
import com.smk37.companion.ui.theme.DeepBlack
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.GraphiteSurface
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.LimeDarkText
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class RecorderMode { IDLE, AUDIO, VIDEO, PAUSED_AUDIO, PAUSED_VIDEO, FINALIZING }

@Composable
fun StudioRecorderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(context.mainLooper) }
    val engine = remember { SharedAudioEngine.instance }
    val cameraRecorder = remember { CameraVideoRecorder(context) }

    var textureView by remember { mutableStateOf<TextureView?>(null) }
    var textureAvailable by remember { mutableStateOf(false) }
    var cameraPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var previewReady by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(RecorderMode.IDLE) }
    var status by remember { mutableStateOf("O vídeo recebe a imagem da câmera e o áudio digital da engine SMK37.") }
    var audioFile by remember { mutableStateOf<File?>(null) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var audioOffsetUs by remember { mutableStateOf(0L) }
    var savedUri by remember { mutableStateOf<Uri?>(null) }
    var savedIsVideo by remember { mutableStateOf(false) }

    fun recordingDirectory(minimumFreeBytes: Long): File? {
        val musicDirectory = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
            ?: context.filesDir
        val dir = File(musicDirectory, "SMK37-recordings")
        if (!dir.exists() && !dir.mkdirs()) return null
        val freeBytes = runCatching { StatFs(dir.absolutePath).availableBytes }.getOrDefault(0L)
        if (freeBytes < minimumFreeBytes) return null
        return dir
    }

    fun newTempFile(directory: File, prefix: String, extension: String): File =
        File(directory, "${prefix}_${System.currentTimeMillis()}.$extension")

    fun postToMain(action: () -> Unit) {
        mainHandler.post(action)
    }

    fun startAudioOnly() {
        val directory = recordingDirectory(32L * 1024L * 1024L)
        if (directory == null) {
            status = "Espaço insuficiente ou armazenamento indisponível. Libere espaço e tente novamente."
            return
        }
        if (!engine.start()) {
            status = "A engine de áudio não conseguiu iniciar."
            return
        }
        val wav = newTempFile(directory, "SMK37_Audio", "wav")
        if (!engine.startInternalRecording(wav.absolutePath)) {
            status = "Não foi possível iniciar a gravação do áudio digital."
            wav.delete()
            return
        }
        audioFile = wav
        mode = RecorderMode.AUDIO
        savedUri = null
        savedIsVideo = false
        status = "Gravando a mixagem digital estéreo do aplicativo."
    }

    fun startVideoNow() {
        val directory = recordingDirectory(160L * 1024L * 1024L)
        if (directory == null) {
            status = "Vídeo exige pelo menos 160 MB livres. Libere espaço e tente novamente."
            return
        }
        val preview = textureView
        if (!cameraPermissionGranted) {
            status = "Ative a permissão da câmera para continuar."
            return
        }
        if (!previewReady || preview == null || !preview.isAvailable) {
            status = "A câmera está iniciando. Aguarde a prévia aparecer."
            return
        }
        if (!engine.start()) {
            status = "A engine de áudio não conseguiu iniciar."
            return
        }

        val wav = newTempFile(directory, "SMK37_Studio_Audio", "wav")
        val mp4 = newTempFile(directory, "SMK37_Studio_Video", "mp4")
        audioFile = wav
        videoFile = mp4
        savedUri = null
        savedIsVideo = true
        status = "Preparando vídeo e sincronização de áudio..."

        cameraRecorder.startRecording(
            outputFile = mp4,
            onStarted = { videoStartNs ->
                postToMain {
                    val audioStartNs = SystemClock.elapsedRealtimeNanos()
                    val started = engine.startInternalRecording(wav.absolutePath)
                    val offset = ((audioStartNs - videoStartNs) / 1_000L).coerceAtLeast(0L)
                    if (started) {
                        audioOffsetUs = offset
                        mode = RecorderMode.VIDEO
                        status = "REC · vídeo e som interno do app em gravação."
                    } else {
                        cameraRecorder.stop()
                        wav.delete()
                        mp4.delete()
                        mode = RecorderMode.IDLE
                        status = "A câmera abriu, mas a captura do áudio digital falhou."
                    }
                }
            },
            reportError = { message ->
                postToMain {
                    mode = RecorderMode.IDLE
                    status = when {
                        message.contains("permiss", true) -> "Permissão da câmera negada. Libere-a nas configurações do Android."
                        message.contains("space", true) || message.contains("no space", true) -> "Espaço insuficiente para gravar. Libere armazenamento e tente novamente."
                        else -> "Não foi possível iniciar a gravação de vídeo. Verifique a câmera e tente novamente."
                    }
                    android.util.Log.e("SMK37Recorder", "Video recording failed: $message")
                    wav.delete()
                    mp4.delete()
                }
            }
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraPermissionGranted = granted
        if (!granted) status = "A permissão da câmera é necessária para exibir a prévia e gravar."
    }

    fun requestCameraAccess() {
        if (cameraPermissionGranted) {
            if (!previewReady) status = "Iniciando câmera do aparelho..."
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(cameraPermissionGranted, textureAvailable, useFrontCamera) {
        val view = textureView
        if (cameraPermissionGranted && textureAvailable && view != null) {
            previewReady = false
            cameraRecorder.startPreview(
                textureView = view,
                useFrontCamera = useFrontCamera,
                onReady = {
                    postToMain {
                        previewReady = true
                        status = "Câmera pronta · o áudio será capturado diretamente do SMK37."
                    }
                },
                reportError = { message ->
                    postToMain {
                        previewReady = false
                        status = when {
                            message.contains("permiss", true) -> "Permissão da câmera negada. Libere-a nas configurações do Android."
                            message.contains("câmera", true) || message.contains("camera", true) -> "Não foi possível iniciar a câmera. Feche outros apps que possam estar usando-a e tente novamente."
                            else -> "A prévia da câmera não ficou disponível. Tente novamente."
                        }
                        android.util.Log.e("SMK37Recorder", "Camera preview failed: $message")
                    }
                }
            )
        } else {
            previewReady = false
        }
    }

    fun stopAndSave() {
        val finishingMode = mode
        if (finishingMode != RecorderMode.AUDIO && finishingMode != RecorderMode.VIDEO &&
            finishingMode != RecorderMode.PAUSED_AUDIO && finishingMode != RecorderMode.PAUSED_VIDEO
        ) return

        mode = RecorderMode.FINALIZING
        status = "Finalizando e salvando a gravação..."
        val wav = audioFile

        if (finishingMode == RecorderMode.VIDEO || finishingMode == RecorderMode.PAUSED_VIDEO) {
            val videoStopped = cameraRecorder.stop()
            val audioStopped = engine.stopInternalRecording()
            if (!videoStopped || !audioStopped || wav == null) {
                mode = RecorderMode.IDLE
                status = "A gravação foi interrompida antes de concluir o arquivo. Tente novamente."
                videoFile?.delete()
                wav?.delete()
                return
            }

            val sourceVideo = videoFile
            scope.launch {
                try {
                    val finalFile = newTempFile(sourceVideo?.parentFile ?: wav.parentFile ?: context.filesDir, "SMK37_Studio_Final", "mp4")
                    withContext(Dispatchers.IO) {
                        StudioMediaMuxer.createVideoWithInternalAudio(
                            requireNotNull(sourceVideo), requireNotNull(wav), finalFile, audioOffsetUs
                        )
                    }
                    val uri = withContext(Dispatchers.IO) { saveToGallery(context, finalFile, true) }
                    withContext(Dispatchers.Main) {
                        mode = RecorderMode.IDLE
                        savedUri = uri
                        savedIsVideo = true
                        status = if (uri != null) {
                            "Vídeo salvo em Movies/SMK37 Pro com áudio digital do app."
                        } else {
                            "Arquivo finalizado, mas não foi possível salvar na galeria."
                        }
                    }
                    finalFile.delete()
                    sourceVideo?.delete()
                    wav.delete()
                } catch (e: Exception) {
                    sourceVideo?.delete()
                    wav.delete()
                    withContext(Dispatchers.Main) {
                        mode = RecorderMode.IDLE
                        android.util.Log.e("SMK37Recorder", "Final video mux failed", e)
                        status = "Não foi possível finalizar o vídeo com o áudio. Verifique o espaço livre e tente novamente."
                    }
                }
            }
        } else {
            val audioStopped = engine.stopInternalRecording()
            if (!audioStopped || wav == null) {
                mode = RecorderMode.IDLE
                status = "Não foi possível concluir o arquivo de áudio."
                wav?.delete()
                return
            }
            scope.launch {
                val uri = withContext(Dispatchers.IO) { saveToGallery(context, wav, false) }
                withContext(Dispatchers.Main) {
                    mode = RecorderMode.IDLE
                    savedUri = uri
                    savedIsVideo = false
                    status = if (uri != null) {
                        "Áudio WAV salvo em Music/SMK37 Pro."
                    } else {
                        "Áudio gravado, mas não foi possível salvar na galeria."
                    }
                }
                wav.delete()
            }
        }
    }

    fun pauseOrResume() {
        when (mode) {
            RecorderMode.AUDIO -> {
                engine.setInternalRecordingPaused(true)
                mode = RecorderMode.PAUSED_AUDIO
                status = "Gravação de áudio pausada."
            }
            RecorderMode.VIDEO -> {
                if (cameraRecorder.pause()) {
                    engine.setInternalRecordingPaused(true)
                    mode = RecorderMode.PAUSED_VIDEO
                    status = "Vídeo e áudio pausados."
                } else status = "Este dispositivo não conseguiu pausar o vídeo."
            }
            RecorderMode.PAUSED_AUDIO -> {
                engine.setInternalRecordingPaused(false)
                mode = RecorderMode.AUDIO
                status = "Gravando o áudio interno do app."
            }
            RecorderMode.PAUSED_VIDEO -> {
                if (cameraRecorder.resume()) {
                    engine.setInternalRecordingPaused(false)
                    mode = RecorderMode.VIDEO
                    status = "Vídeo e áudio sincronizados retomados."
                } else status = "Não foi possível retomar o vídeo."
            }
            else -> Unit
        }
    }

    val latestMode by rememberUpdatedState(mode)
    DisposableEffect(Unit) {
        onDispose {
            if (latestMode == RecorderMode.VIDEO || latestMode == RecorderMode.PAUSED_VIDEO) {
                cameraRecorder.stop()
                engine.stopInternalRecording()
            } else if (latestMode == RecorderMode.AUDIO || latestMode == RecorderMode.PAUSED_AUDIO) {
                engine.stopInternalRecording()
            }
            cameraRecorder.release()
        }
    }

    val isRecording = mode == RecorderMode.AUDIO || mode == RecorderMode.VIDEO ||
        mode == RecorderMode.PAUSED_AUDIO || mode == RecorderMode.PAUSED_VIDEO
    val isPaused = mode == RecorderMode.PAUSED_AUDIO || mode == RecorderMode.PAUSED_VIDEO

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = mode == RecorderMode.IDLE) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Voltar", tint = PureWhite)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "SMK37 STUDIO",
                    color = PureWhite,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp
                )
                Text("ESTÚDIO  ·  ÁUDIO INTERNO", color = SoftGray, style = MaterialTheme.typography.labelSmall)
            }
            Surface(
                color = if (isRecording && !isPaused) CoralAlert.copy(alpha = 0.16f) else GraphiteCard,
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (isRecording && !isPaused) CoralAlert else LimeAccent))
                    Text(
                        when {
                            isPaused -> "PAUSADO"
                            isRecording -> "REC"
                            mode == RecorderMode.FINALIZING -> "EXPORTANDO"
                            else -> "READY"
                        },
                        color = if (isRecording && !isPaused) CoralAlert else LimeAccent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = GraphiteSurface)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("ENTRADA DE CÂMERA", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text("Câmera do aparelho", color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        enabled = mode == RecorderMode.IDLE && cameraPermissionGranted
                    ) {
                        Icon(Icons.Default.FlipCameraAndroid, contentDescription = null, tint = LimeAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (useFrontCamera) "Frontal" else "Traseira", color = LimeAccent)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(GraphiteCard, DeepBlack, GraphiteSurface)
                            )
                        )
                        .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { view ->
                                textureView = view
                                view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                                        textureAvailable = true
                                    }

                                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                        textureAvailable = false
                                        return true
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (!cameraPermissionGranted || !previewReady) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.VideoCameraBack, contentDescription = null, tint = LimeAccent, modifier = Modifier.size(34.dp))
                            Text(
                                when {
                                    !cameraPermissionGranted -> "Ative a câmera para ver a prévia"
                                    !textureAvailable -> "Preparando visualização..."
                                    else -> "Conectando à câmera..."
                                },
                                color = PureWhite,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (!cameraPermissionGranted) {
                                Button(
                                    onClick = { requestCameraAccess() },
                                    colors = ButtonDefaults.buttonColors(containerColor = LimeAccent, contentColor = LimeDarkText)
                                ) { Text("ATIVAR CÂMERA") }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(if (previewReady) LimeAccent else SoftGray))
                            Text(if (previewReady) "LIVE PREVIEW" else "CAMERA OFF", color = PureWhite, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeatureTag("H.264", "VIDEO")
                    FeatureTag("30 FPS", "CAPTURE")
                    FeatureTag("NO MIC", "SOURCE")
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = GraphiteCard)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("PAINEL DE GRAVAÇÃO", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text("Capture sua performance", color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    }
                    Icon(Icons.Default.Mic, contentDescription = null, tint = LimeAccent, modifier = Modifier.size(22.dp))
                }

                Text(
                    status,
                    color = if (status.startsWith("Falha") || status.contains("não foi possível", true)) CoralAlert else SoftGray,
                    style = MaterialTheme.typography.bodySmall
                )

                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { startAudioOnly() },
                        enabled = mode == RecorderMode.IDLE,
                        modifier = Modifier.weight(0.88f).height(52.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GraphiteSurface, contentColor = LimeAccent)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Áudio WAV", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            if (!cameraPermissionGranted) requestCameraAccess()
                            else startVideoNow()
                        },
                        enabled = mode == RecorderMode.IDLE,
                        modifier = Modifier.weight(1.12f).height(52.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LimeAccent, contentColor = LimeDarkText)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Vídeo + som", fontWeight = FontWeight.Bold)
                    }
                }

                if (isRecording) {
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { pauseOrResume() },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPaused) "Retomar" else "Pausar")
                        }
                        Button(
                            onClick = { stopAndSave() },
                            modifier = Modifier.weight(1.25f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Parar e salvar")
                        }
                    }
                }

                if (mode == RecorderMode.FINALIZING) {
                    Text("Renderizando vídeo MP4 com áudio AAC do motor de áudio…", color = LimeAccent, style = MaterialTheme.typography.labelMedium)
                }

                if (savedUri != null) {
                    Surface(color = GraphiteSurface, shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("GRAVAÇÃO SALVA", color = LimeAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(if (savedIsVideo) "MP4 · vídeo + mixagem interna" else "WAV · mixagem interna", color = PureWhite, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(
                                onClick = { savedUri?.let { shareRecording(context, it, if (savedIsVideo) "video/mp4" else "audio/wav") } }
                            ) { Text("Compartilhar", color = LimeAccent) }
                        }
                    }
                }
            }
        }

        Text(
            "A captura usa a câmera integrada do Android. A faixa de áudio é gerada dentro do SMK37 (SoundFont, pads, Delay e Reverb) e sincronizada ao MP4; o microfone do celular não é usado.",
            color = SoftGray.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun FeatureTag(value: String, caption: String) {
    Surface(color = GraphiteCard, shape = RoundedCornerShape(9.dp)) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(value, color = PureWhite, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(caption, color = SoftGray, style = MaterialTheme.typography.labelSmall, fontSize = 12.sp)
        }
    }
}

private fun saveToGallery(context: Context, source: File, isVideo: Boolean): Uri? {
    val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
        put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "audio/wav")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, if (isVideo) "Movies/SMK37 Pro" else "Music/SMK37 Pro")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }
    val uri = context.contentResolver.insert(collection, values) ?: return null
    return try {
        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
        } ?: throw IllegalStateException("Não foi possível abrir o arquivo de destino")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            context.contentResolver.update(uri, ready, null, null)
        }
        uri
    } catch (_: Exception) {
        context.contentResolver.delete(uri, null, null)
        null
    }
}

private fun shareRecording(context: Context, uri: Uri, mimeType: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartilhar gravação"))
}
