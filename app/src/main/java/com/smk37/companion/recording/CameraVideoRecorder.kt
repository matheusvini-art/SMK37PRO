package com.smk37.companion.recording

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import java.io.File

/**
 * Camera2 preview/recording pipeline. The camera records a silent H.264 track;
 * StudioMediaMuxer later adds the PCM mix captured directly from the SMK37 engine.
 * No microphone source is configured in MediaRecorder.
 */
class CameraVideoRecorder(private val context: Context) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var mediaRecorder: MediaRecorder? = null
    private var previewSurface: Surface? = null
    private var recorderSurface: Surface? = null
    private var currentCameraId: String? = null
    private var currentTextureView: TextureView? = null
    private var isRecording = false

    fun startPreview(
        textureView: TextureView,
        useFrontCamera: Boolean,
        onReady: () -> Unit,
        reportError: (String) -> Unit
    ) {
        if (!textureView.isAvailable) {
            reportError("A prévia da câmera ainda não está pronta")
            return
        }

        startThread()
        val requestedCameraId = findCameraId(useFrontCamera)
        if (requestedCameraId == null) {
            reportError("Nenhuma câmera compatível foi encontrada")
            return
        }

        if (cameraDevice != null && currentCameraId == requestedCameraId &&
            currentTextureView === textureView && captureSession != null && !isRecording
        ) {
            onReady()
            return
        }

        closeCameraResources()
        currentCameraId = requestedCameraId
        currentTextureView = textureView

        val texture: SurfaceTexture = textureView.surfaceTexture ?: run {
            reportError("Não foi possível acessar a superfície da câmera")
            return
        }
        texture.setDefaultBufferSize(1280, 720)
        previewSurface = Surface(texture)

        try {
            cameraManager.openCamera(requestedCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (currentCameraId != requestedCameraId) {
                        camera.close()
                        return
                    }
                    cameraDevice = camera
                    createPreviewSession(camera, onReady, reportError)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    if (cameraDevice === camera) cameraDevice = null
                    reportError("A câmera foi desconectada")
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    if (cameraDevice === camera) cameraDevice = null
                    Log.e(TAG, "Camera open error: $error")
                    reportError("O Android não conseguiu abrir a câmera")
                }
            }, cameraHandler)
        } catch (e: SecurityException) {
            reportError("A permissão da câmera não foi concedida")
        } catch (e: Exception) {
            Log.e(TAG, "Unable to open camera", e)
            reportError("Não foi possível abrir a câmera")
        }
    }

    fun startRecording(
        outputFile: File,
        onStarted: (Long) -> Unit,
        reportError: (String) -> Unit
    ) {
        val camera = cameraDevice
        val preview = previewSurface
        if (camera == null || preview == null || isRecording) {
            reportError("A câmera ainda não está pronta para gravar")
            return
        }

        val recorder = try {
            MediaRecorder().apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(outputFile.absolutePath)
                setVideoEncodingBitRate(8_000_000)
                setVideoFrameRate(30)
                setVideoSize(1280, 720)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setOrientationHint(getVideoOrientation(currentCameraId))
                prepare()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to prepare video recording", e)
            reportError("Não foi possível preparar a gravação de vídeo")
            releaseRecorder()
            return
        }

        mediaRecorder = recorder
        recorderSurface = recorder.surface
        closeCaptureSession()

        try {
            camera.createCaptureSession(
                listOfNotNull(preview, recorderSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice !== camera) {
                            session.close()
                            return
                        }
                        captureSession = session
                        try {
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                                addTarget(preview)
                                addTarget(requireNotNull(recorderSurface))
                                set(
                                    CaptureRequest.CONTROL_AF_MODE,
                                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                                )
                                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                            }.build()
                            session.setRepeatingRequest(request, null, cameraHandler)
                            recorder.start()
                            isRecording = true
                            onStarted(SystemClock.elapsedRealtimeNanos())
                        } catch (e: Exception) {
                            Log.e(TAG, "Unable to start camera capture", e)
                            reportError("Não foi possível iniciar a gravação de vídeo")
                            releaseRecorder()
                            createPreviewSession(camera, {}, reportError)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        session.close()
                        reportError("O celular não aceitou a configuração da gravação")
                        releaseRecorder()
                        createPreviewSession(camera, {}, reportError)
                    }
                },
                cameraHandler
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unable to configure camera recording session", e)
            reportError("Não foi possível configurar a gravação de vídeo")
            releaseRecorder()
            createPreviewSession(camera, {}, reportError)
        }
    }

    fun pause(): Boolean {
        if (!isRecording || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        return runCatching {
            mediaRecorder?.pause()
            true
        }.getOrDefault(false)
    }

    fun resume(): Boolean {
        if (!isRecording || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        return runCatching {
            mediaRecorder?.resume()
            true
        }.getOrDefault(false)
    }

    /** Stops the video encoder and restores the live camera preview. */
    fun stop(): Boolean {
        val hadRecording = isRecording
        isRecording = false
        runCatching { captureSession?.stopRepeating() }
        runCatching { captureSession?.abortCaptures() }
        val stopped = if (hadRecording) {
            runCatching { mediaRecorder?.stop(); true }.getOrDefault(false)
        } else false
        releaseRecorder()
        val camera = cameraDevice
        if (camera != null && previewSurface != null) {
            createPreviewSession(camera, {}, {})
        }
        return stopped
    }

    fun release() {
        if (isRecording) {
            runCatching { mediaRecorder?.stop() }
        }
        isRecording = false
        closeCameraResources()
        cameraThread?.quitSafely()
        runCatching { cameraThread?.join(500) }
        cameraThread = null
        cameraHandler = null
        currentTextureView = null
        currentCameraId = null
    }

    private fun createPreviewSession(
        camera: CameraDevice,
        onReady: () -> Unit,
        reportError: (String) -> Unit
    ) {
        val preview = previewSurface ?: run {
            reportError("A superfície da prévia não está disponível")
            return
        }
        closeCaptureSession()
        try {
            camera.createCaptureSession(
                listOf(preview),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice !== camera) {
                            session.close()
                            return
                        }
                        captureSession = session
                        try {
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(preview)
                                set(
                                    CaptureRequest.CONTROL_AF_MODE,
                                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                                )
                                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                            }.build()
                            session.setRepeatingRequest(request, null, cameraHandler)
                            onReady()
                        } catch (e: Exception) {
                            Log.e(TAG, "Camera preview configuration failed", e)
                            reportError("Não foi possível iniciar a prévia da câmera")
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        session.close()
                        reportError("O celular não conseguiu iniciar a prévia da câmera")
                    }
                },
                cameraHandler
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unable to configure camera preview", e)
            reportError("Não foi possível configurar a prévia da câmera")
        }
    }

    private fun findCameraId(useFrontCamera: Boolean): String? = try {
        cameraManager.cameraIdList.firstOrNull { id ->
            val facing = cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.LENS_FACING)
            if (useFrontCamera) facing == CameraCharacteristics.LENS_FACING_FRONT
            else facing == CameraCharacteristics.LENS_FACING_BACK
        } ?: cameraManager.cameraIdList.firstOrNull()
    } catch (_: Exception) {
        null
    }

    private fun getVideoOrientation(cameraId: String?): Int {
        if (cameraId == null) return 0
        return runCatching {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
            val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
            val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: Surface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
            }
            val degrees = when (rotation) {
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }
            if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                (sensorOrientation + degrees) % 360
            } else {
                (sensorOrientation - degrees + 360) % 360
            }
        }.getOrDefault(0)
    }

    private fun closeCaptureSession() {
        runCatching { captureSession?.stopRepeating() }
        runCatching { captureSession?.abortCaptures() }
        runCatching { captureSession?.close() }
        captureSession = null
    }

    private fun releaseRecorder() {
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { recorderSurface?.release() }
        recorderSurface = null
    }

    private fun closeCameraResources() {
        closeCaptureSession()
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        releaseRecorder()
        runCatching { previewSurface?.release() }
        previewSurface = null
    }

    private fun startThread() {
        if (cameraThread != null) return
        cameraThread = HandlerThread("SMK37CameraRecorder").also { it.start() }
        cameraHandler = Handler(cameraThread!!.looper)
    }

    private companion object {
        const val TAG = "SMK37Camera"
    }
}
