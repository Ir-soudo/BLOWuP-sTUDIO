package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.media.CamcorderProfile
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import android.view.Display
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.camera.core.CameraSelector
import com.example.core.getShareableFileUri
import com.example.data.model.CameraQualityPreset
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.abs

private const val CAM2_TAG = "Camera2Fallback"

data class VideoDimension(val width: Int, val height: Int)

fun chooseOptimalMediaRecorderDimensions(
    availableSizes: List<VideoDimension>,
    preset: CameraQualityPreset
): VideoDimension {
    val valid = availableSizes.filter { it.width >= 320 && it.height >= 240 && it.width <= 7680 && it.height <= 4320 }
    if (valid.isEmpty()) return VideoDimension(1280, 720)

    val maxLongSide = when (preset) {
        CameraQualityPreset.HD_720 -> 1280
        CameraQualityPreset.FHD_1080 -> 1920
        CameraQualityPreset.AUTO_MAX -> 1920
        CameraQualityPreset.UHD_4K -> 3840
        CameraQualityPreset.ULTRA_8K -> 7680
    }

    val withinCap = valid.filter { maxOf(it.width, it.height) <= maxLongSide }
        .ifEmpty { listOf(valid.minByOrNull { it.width * it.height } ?: valid.first()) }

    val preferred16by9 = withinCap.filter { dim ->
        val longSide = maxOf(dim.width, dim.height).toDouble()
        val shortSide = minOf(dim.width, dim.height).toDouble()
        abs((longSide / shortSide) - (16.0 / 9.0)) <= 0.12
    }

    val pool = preferred16by9.ifEmpty { withinCap }
    return pool.maxWithOrNull(
        compareBy<VideoDimension> { it.width * it.height }
            .thenBy { -abs((maxOf(it.width, it.height).toDouble() / minOf(it.width, it.height).toDouble()) - (16.0 / 9.0)) }
    ) ?: withinCap.first()
}

fun chooseOptimalMediaRecorderSize(
    availableSizes: List<Size>,
    preset: CameraQualityPreset
): Size {
    val chosen = chooseOptimalMediaRecorderDimensions(
        availableSizes.map { VideoDimension(it.width, it.height) },
        preset
    )
    return Size(chosen.width, chosen.height)
}

fun computeMediaRecorderOrientationHint(
    sensorOrientation: Int,
    displayRotationDegrees: Int
): Int {
    val normalizedSensor = ((sensorOrientation % 360) + 360) % 360
    val normalizedDisplay = ((displayRotationDegrees % 360) + 360) % 360
    return (normalizedSensor - normalizedDisplay + 360) % 360
}

fun queryDisplayRotationDegrees(context: Context): Int {
    val rotation = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                ?.defaultDisplay?.rotation
        }
    }.getOrNull() ?: Surface.ROTATION_0
    return when (rotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }
}

fun hasCamera2MediaRecorderSupport(context: Context, cameraId: String): Boolean {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
    return runCatching {
        val chars = manager.getCameraCharacteristics(cameraId)
        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
        sizes.any { it.width >= 320 && it.height >= 240 }
    }.getOrDefault(false)
}

fun queryOptimalMediaRecorderSize(
    context: Context,
    cameraId: String,
    preset: CameraQualityPreset
): Size? {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
    return runCatching {
        val chars = manager.getCameraCharacteristics(cameraId)
        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
            .filter { it.width >= 320 && it.height >= 240 }
        if (sizes.isEmpty()) null else chooseOptimalMediaRecorderSize(sizes, preset)
    }.getOrNull()
}

@Suppress("DEPRECATION")
fun enumerateCamerasViaCameraManager(context: Context): List<CameraDeviceOption> {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
    val ids = runCatching { manager.cameraIdList }.getOrNull() ?: return emptyList()
    return ids.mapNotNull { camId ->
        runCatching {
            val chars = manager.getCameraCharacteristics(camId)
            val facing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
                CameraCharacteristics.LENS_FACING_FRONT -> CameraSelector.LENS_FACING_FRONT
                CameraCharacteristics.LENS_FACING_BACK -> CameraSelector.LENS_FACING_BACK
                CameraCharacteristics.LENS_FACING_EXTERNAL -> CameraSelector.LENS_FACING_EXTERNAL
                else -> CameraSelector.LENS_FACING_BACK
            }
            val facingTitle = when (facing) {
                CameraSelector.LENS_FACING_FRONT -> "Caméra Avant"
                CameraSelector.LENS_FACING_BACK -> "Caméra Arrière"
                CameraSelector.LENS_FACING_EXTERNAL -> "Caméra Externe USB"
                else -> "Caméra $camId"
            }

            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val previewSizes = map?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
            val recorderSizes = map?.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()

            val camIdInt = camId.toIntOrNull()
            var hasProfiles = false
            if (camIdInt != null) {
                hasProfiles = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        CamcorderProfile.getAll(camId, CamcorderProfile.QUALITY_HIGH) != null
                    } else {
                        CamcorderProfile.hasProfile(camIdInt, CamcorderProfile.QUALITY_HIGH) ||
                            CamcorderProfile.hasProfile(camIdInt, CamcorderProfile.QUALITY_LOW)
                    }
                }.getOrDefault(false)
            }

            val maxRes = recorderSizes.maxByOrNull { it.width * it.height }
                ?: previewSizes.maxByOrNull { it.width * it.height }
            val maxFps = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                ?.maxOfOrNull { it.upper } ?: 30
            val supports4k = recorderSizes.any { it.width >= 3840 || it.height >= 2160 } ||
                previewSizes.any { it.width >= 3840 || it.height >= 2160 }
            val supports8k = recorderSizes.any { it.width >= 7680 || it.height >= 4320 } ||
                previewSizes.any { it.width >= 7680 || it.height >= 4320 }
            val resTag = maxRes?.let { "${it.width}×${it.height}" } ?: "Auto"

            CameraDeviceOption(
                cameraId = camId,
                lensFacing = facing,
                label = "$facingTitle (#$camId • $resTag)",
                maxResolution = maxRes,
                supportsUhd4k = supports4k,
                supports8k = supports8k,
                hasVideoEncoderProfiles = hasProfiles || recorderSizes.isNotEmpty(),
                maxFps = maxFps
            )
        }.getOrNull()
    }
}

fun chooseOptimalTexturePreviewSize(
    availableSizes: List<Size>,
    targetWidth: Int,
    targetHeight: Int
): Size {
    if (availableSizes.isEmpty()) return Size(1280, 720)
    val safeTargetW = targetWidth.coerceAtLeast(320)
    val safeTargetH = targetHeight.coerceAtLeast(240)
    val targetRatio = safeTargetW.toDouble() / safeTargetH.toDouble()

    return availableSizes
        .filter { it.width in 320..1920 && it.height in 240..1920 }
        .ifEmpty { availableSizes }
        .minByOrNull { candidate ->
            val ratioDiff = abs((candidate.width.toDouble() / candidate.height.toDouble()) - targetRatio)
            val areaPenalty = abs((candidate.width * candidate.height) - 1280 * 720) / 1_000_000.0
            ratioDiff * 10.0 + areaPenalty
        } ?: availableSizes.first()
}

/**
 * Session Camera2 directe vers un TextureView avec support matériel MediaRecorder (H.264/AAC)
 * utilisée lorsque CameraX VideoCapture échoue sur des capteurs sans CamcorderProfile.
 */
class Camera2DirectSession(
    private val context: Context
) {
    private var handlerThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewSurface: Surface? = null
    private var activeCameraId: String? = null
    private var sensorOrientation: Int = 90
    private var recorderSizes: List<Size> = emptyList()

    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaRecorder: MediaRecorder? = null
    private var activeTempFile: File? = null
    private var recordingStartElapsedMs: Long = 0L
    private var statusTickerJob: Job? = null
    private var onRecordingFinished: ((Result<Uri>, Boolean) -> Unit)? = null
    private val recordingActive = AtomicBoolean(false)
    private val stoppingRecording = AtomicBoolean(false)

    @Volatile
    private var closed = false

    @SuppressLint("MissingPermission")
    suspend fun open(
        cameraId: String,
        textureView: TextureView,
        onStreamActive: (Size) -> Unit
    ): Result<Size> {
        closed = false
        activeCameraId = cameraId
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return Result.failure(IllegalStateException("CameraManager indisponible."))

        val thread = HandlerThread("BlowUpCam2").apply { start() }
        handlerThread = thread
        val handler = Handler(thread.looper)
        cameraHandler = handler

        val chars = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
        val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSizes = map?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
        recorderSizes = map?.getOutputSizes(MediaRecorder::class.java)?.toList().orEmpty()
            .filter { it.width >= 320 && it.height >= 240 }
        sensorOrientation = chars?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val viewW = textureView.width.coerceAtLeast(720)
        val viewH = textureView.height.coerceAtLeast(1280)
        val chosenSize = chooseOptimalTexturePreviewSize(previewSizes, viewW, viewH)

        val surfaceTexture = withTimeoutOrNull(2500L) {
            awaitSurfaceTexture(textureView)
        } ?: return Result.failure(IllegalStateException("Surface TextureView indisponible."))

        if (closed) {
            return Result.failure(IllegalStateException("Session annulée."))
        }

        surfaceTexture.setDefaultBufferSize(chosenSize.width, chosenSize.height)
        configureTextureTransform(textureView, chosenSize, sensorOrientation)
        val surface = Surface(surfaceTexture)
        previewSurface = surface

        return suspendCancellableCoroutine { cont ->
            var resumed = false
            fun safeResume(res: Result<Size>) {
                if (!resumed && cont.isActive) {
                    resumed = true
                    cont.resume(res)
                }
            }

            try {
                manager.openCamera(
                    cameraId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(device: CameraDevice) {
                            if (closed) {
                                device.close()
                                safeResume(Result.failure(IllegalStateException("Session fermée.")))
                                return
                            }
                            cameraDevice = device
                            try {
                                @Suppress("DEPRECATION")
                                device.createCaptureSession(
                                    listOf(surface),
                                    object : CameraCaptureSession.StateCallback() {
                                        override fun onConfigured(session: CameraCaptureSession) {
                                            if (closed) {
                                                session.close()
                                                safeResume(Result.failure(IllegalStateException("Session fermée.")))
                                                return
                                            }
                                            captureSession = session
                                            try {
                                                val reqBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                                    addTarget(surface)
                                                    set(
                                                        CaptureRequest.CONTROL_AF_MODE,
                                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                                                    )
                                                }
                                                session.setRepeatingRequest(reqBuilder.build(), null, handler)
                                                Handler(Looper.getMainLooper()).post {
                                                    onStreamActive(chosenSize)
                                                }
                                                safeResume(Result.success(chosenSize))
                                            } catch (e: Exception) {
                                                Log.e(CAM2_TAG, "setRepeatingRequest failed", e)
                                                safeResume(Result.failure(e))
                                            }
                                        }

                                        override fun onConfigureFailed(session: CameraCaptureSession) {
                                            safeResume(Result.failure(IllegalStateException("Configuration Camera2 refusée.")))
                                        }
                                    },
                                    handler
                                )
                            } catch (e: Exception) {
                                safeResume(Result.failure(e))
                            }
                        }

                        override fun onDisconnected(device: CameraDevice) {
                            device.close()
                            cameraDevice = null
                            safeResume(Result.failure(IllegalStateException("Caméra déconnectée.")))
                        }

                        override fun onError(device: CameraDevice, error: Int) {
                            device.close()
                            cameraDevice = null
                            safeResume(Result.failure(IllegalStateException("Erreur Camera2 (#$error).")))
                        }
                    },
                    handler
                )
            } catch (e: Exception) {
                safeResume(Result.failure(e))
            }

            cont.invokeOnCancellation {
                close()
            }
        }
    }

    suspend fun startMediaRecorderRecording(
        qualityPreset: CameraQualityPreset,
        recordAudio: Boolean,
        maxDurationSec: Int,
        displayRotationDegrees: Int,
        onStatus: (durationMs: Long, bytesWritten: Long) -> Unit,
        onFinished: (Result<Uri>, reachedLimit: Boolean) -> Unit
    ): Result<Size> {
        val device = cameraDevice
            ?: return Result.failure(IllegalStateException("Caméra Camera2 non ouverte."))
        val pSurface = previewSurface
            ?: return Result.failure(IllegalStateException("Surface aperçu indisponible."))
        val handler = cameraHandler
            ?: return Result.failure(IllegalStateException("Handler Camera2 indisponible."))
        if (closed || recordingActive.get()) {
            return Result.failure(IllegalStateException("Enregistrement déjà en cours ou session fermée."))
        }

        val candidateSizes = buildList {
            if (recorderSizes.isNotEmpty()) {
                val primary = chooseOptimalMediaRecorderSize(recorderSizes, qualityPreset)
                add(primary)
                val hdFallback = chooseOptimalMediaRecorderSize(recorderSizes, CameraQualityPreset.HD_720)
                if (hdFallback.width != primary.width || hdFallback.height != primary.height) {
                    add(hdFallback)
                }
                val smallest = recorderSizes.minByOrNull { it.width * it.height }
                if (smallest != null && none { it.width == smallest.width && it.height == smallest.height }) {
                    add(smallest)
                }
            } else {
                add(Size(1280, 720))
            }
        }

        var lastError: Throwable? = null
        for (targetSize in candidateSizes) {
            if (closed) break
            val attemptRes = tryStartMediaRecorderSession(
                device = device,
                pSurface = pSurface,
                handler = handler,
                videoSize = targetSize,
                qualityPreset = qualityPreset,
                recordAudio = recordAudio,
                maxDurationSec = maxDurationSec,
                displayRotationDegrees = displayRotationDegrees,
                onStatus = onStatus,
                onFinished = onFinished
            )
            if (attemptRes.isSuccess) {
                return attemptRes
            }
            lastError = attemptRes.exceptionOrNull()
            Log.w(CAM2_TAG, "MediaRecorder attempt failed for ${targetSize.width}x${targetSize.height}", lastError)
        }

        restartPreviewSession()
        return Result.failure(
            lastError ?: IllegalStateException("Impossible de démarrer l'encodeur matériel Camera2.")
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun tryStartMediaRecorderSession(
        device: CameraDevice,
        pSurface: Surface,
        handler: Handler,
        videoSize: Size,
        qualityPreset: CameraQualityPreset,
        recordAudio: Boolean,
        maxDurationSec: Int,
        displayRotationDegrees: Int,
        onStatus: (durationMs: Long, bytesWritten: Long) -> Unit,
        onFinished: (Result<Uri>, reachedLimit: Boolean) -> Unit
    ): Result<Size> {
        val tempFile = File(context.cacheDir, "blowup_cam2_${System.currentTimeMillis()}.mp4")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }

        try {
            if (recordAudio) {
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            }
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setOutputFile(tempFile.absolutePath)
            recorder.setVideoEncodingBitRate(computeVideoBitrate(videoSize, qualityPreset))
            recorder.setVideoFrameRate(30)
            recorder.setVideoSize(videoSize.width, videoSize.height)
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (recordAudio) {
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioEncodingBitRate(128_000)
                recorder.setAudioSamplingRate(44_100)
            }
            if (maxDurationSec > 0) {
                recorder.setMaxDuration(maxDurationSec * 1000)
            }
            recorder.setOrientationHint(
                computeMediaRecorderOrientationHint(sensorOrientation, displayRotationDegrees)
            )
            recorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    sessionScope.launch {
                        stopMediaRecorderRecording(reachedLimit = true)
                    }
                }
            }
            recorder.setOnErrorListener { _, what, _ ->
                Log.e(CAM2_TAG, "MediaRecorder runtime error: $what")
                sessionScope.launch {
                    stopMediaRecorderRecording(
                        reachedLimit = false,
                        runtimeError = IllegalStateException("L'encodeur matériel MediaRecorder a signalé une erreur (#$what).")
                    )
                }
            }
            recorder.prepare()
        } catch (e: Exception) {
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
            runCatching { tempFile.delete() }
            return Result.failure(e)
        }

        val recorderSurface = recorder.surface
        mediaRecorder = recorder
        activeTempFile = tempFile
        onRecordingFinished = onFinished
        stoppingRecording.set(false)

        val sessionRes = suspendCancellableCoroutine<Result<Size>> { cont ->
            var resumed = false
            fun safeResume(res: Result<Size>) {
                if (!resumed && cont.isActive) {
                    resumed = true
                    cont.resume(res)
                }
            }

            try {
                runCatching { captureSession?.stopRepeating() }
                runCatching { captureSession?.close() }
                captureSession = null

                device.createCaptureSession(
                    listOf(pSurface, recorderSurface),
                    object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            if (closed) {
                                session.close()
                                safeResume(Result.failure(IllegalStateException("Session fermée.")))
                                return
                            }
                            captureSession = session
                            try {
                                val reqBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                                    addTarget(pSurface)
                                    addTarget(recorderSurface)
                                    set(
                                        CaptureRequest.CONTROL_AF_MODE,
                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                                    )
                                }
                                session.setRepeatingRequest(reqBuilder.build(), null, handler)
                                recorder.start()
                                recordingStartElapsedMs = SystemClock.elapsedRealtime()
                                recordingActive.set(true)
                                safeResume(Result.success(videoSize))
                            } catch (e: Exception) {
                                safeResume(Result.failure(e))
                            }
                        }

                        override fun onConfigureFailed(session: CameraCaptureSession) {
                            safeResume(
                                Result.failure(
                                    IllegalStateException("Session Camera2 2 surfaces refusée pour ${videoSize.width}×${videoSize.height}.")
                                )
                            )
                        }
                    },
                    handler
                )
            } catch (e: Exception) {
                safeResume(Result.failure(e))
            }
        }

        if (sessionRes.isFailure) {
            recordingActive.set(false)
            mediaRecorder = null
            activeTempFile = null
            onRecordingFinished = null
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
            runCatching { tempFile.delete() }
            return sessionRes
        }

        statusTickerJob?.cancel()
        statusTickerJob = sessionScope.launch {
            while (isActive && recordingActive.get()) {
                val elapsed = (SystemClock.elapsedRealtime() - recordingStartElapsedMs).coerceAtLeast(0L)
                val sizeBytes = runCatching { activeTempFile?.length() ?: 0L }.getOrDefault(0L)
                onStatus(elapsed, sizeBytes)
                delay(200L)
            }
        }
        return sessionRes
    }

    fun stopMediaRecorderRecording(
        reachedLimit: Boolean = false,
        runtimeError: Throwable? = null
    ) {
        if (!recordingActive.get() || !stoppingRecording.compareAndSet(false, true)) {
            return
        }
        recordingActive.set(false)
        statusTickerJob?.cancel()
        statusTickerJob = null

        val recorder = mediaRecorder
        val tempFile = activeTempFile
        val callback = onRecordingFinished
        mediaRecorder = null
        activeTempFile = null
        onRecordingFinished = null

        sessionScope.launch {
            var stopFailure: Throwable? = runtimeError
            withContext(Dispatchers.IO) {
                runCatching { captureSession?.stopRepeating() }
                try {
                    recorder?.stop()
                } catch (e: Exception) {
                    if (stopFailure == null) {
                        stopFailure = IllegalStateException("Enregistrement trop court ou interrompu par l'encodeur matériel.")
                    }
                    Log.w(CAM2_TAG, "MediaRecorder.stop() threw", e)
                }
                runCatching { recorder?.reset() }
                runCatching { recorder?.release() }
            }

            if (!closed) {
                restartPreviewSession()
            }

            val finalResult: Result<Uri> = if (stopFailure != null || tempFile == null || !tempFile.exists() || tempFile.length() < 1024L) {
                runCatching { tempFile?.delete() }
                Result.failure(
                    stopFailure ?: IllegalStateException("Le fichier vidéo enregistré est vide ou incomplet.")
                )
            } else {
                withContext(Dispatchers.IO) {
                    saveTempMp4ToGallery(tempFile)
                }.also {
                    runCatching { tempFile.delete() }
                }
            }

            callback?.invoke(finalResult, reachedLimit)
        }
    }

    @Suppress("DEPRECATION")
    private fun restartPreviewSession() {
        val device = cameraDevice ?: return
        val pSurface = previewSurface ?: return
        val handler = cameraHandler ?: return
        if (closed || !pSurface.isValid) return

        runCatching {
            captureSession?.close()
            captureSession = null
            device.createCaptureSession(
                listOf(pSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (closed) {
                            session.close()
                            return
                        }
                        captureSession = session
                        runCatching {
                            val req = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(pSurface)
                                set(
                                    CaptureRequest.CONTROL_AF_MODE,
                                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                                )
                            }
                            session.setRepeatingRequest(req.build(), null, handler)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.w(CAM2_TAG, "Failed to restore Camera2 preview session after recording")
                    }
                },
                handler
            )
        }
    }

    private fun computeVideoBitrate(size: Size, preset: CameraQualityPreset): Int {
        preset.targetBitrateBps?.let { return it }
        val pixels = size.width * size.height
        return when {
            pixels >= 3840 * 2160 -> 28_000_000
            pixels >= 1920 * 1080 -> 12_000_000
            else -> 6_500_000
        }
    }

    private fun saveTempMp4ToGallery(tempFile: File): Result<Uri> = runCatching {
        val fileName = "BlowUp_${System.currentTimeMillis()}.mp4"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BlowUpStudio")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Impossible de créer le fichier vidéo dans la galerie.")

            resolver.openOutputStream(insertedUri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Impossible d'écrire la vidéo dans la galerie.")

            val publishValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)
            insertedUri
        } else {
            val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            if (!moviesDir.exists()) moviesDir.mkdirs()
            val target = File(moviesDir, fileName)
            tempFile.inputStream().use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            }
            getShareableFileUri(context, target)
        }
    }

    private suspend fun awaitSurfaceTexture(textureView: TextureView): SurfaceTexture? {
        if (textureView.isAvailable && textureView.surfaceTexture != null) {
            return textureView.surfaceTexture
        }
        return suspendCancellableCoroutine { cont: CancellableContinuation<SurfaceTexture?> ->
            val previous = textureView.surfaceTextureListener
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                    previous?.onSurfaceTextureAvailable(st, w, h)
                    textureView.surfaceTextureListener = previous
                    if (cont.isActive) cont.resume(st)
                }

                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                    previous?.onSurfaceTextureSizeChanged(st, w, h)
                }

                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                    return previous?.onSurfaceTextureDestroyed(st) ?: true
                }

                override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                    previous?.onSurfaceTextureUpdated(st)
                }
            }
            cont.invokeOnCancellation {
                Handler(Looper.getMainLooper()).post {
                    textureView.surfaceTextureListener = previous
                }
            }
        }
    }

    private fun configureTextureTransform(
        textureView: TextureView,
        bufferSize: Size,
        sensorOrientation: Int
    ) {
        Handler(Looper.getMainLooper()).post {
            val viewW = textureView.width.toFloat()
            val viewH = textureView.height.toFloat()
            if (viewW <= 0f || viewH <= 0f) return@post

            val matrix = Matrix()
            val centerX = viewW / 2f
            val centerY = viewH / 2f
            val rotated = sensorOrientation == 90 || sensorOrientation == 270
            val bufW = if (rotated) bufferSize.height.toFloat() else bufferSize.width.toFloat()
            val bufH = if (rotated) bufferSize.width.toFloat() else bufferSize.height.toFloat()

            val scale = maxOf(viewW / bufW, viewH / bufH)
            val scaleX = (bufW * scale) / viewW
            val scaleY = (bufH * scale) / viewH
            matrix.setScale(scaleX, scaleY, centerX, centerY)
            textureView.setTransform(matrix)
        }
    }

    fun close() {
        closed = true
        recordingActive.set(false)
        statusTickerJob?.cancel()
        statusTickerJob = null
        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { activeTempFile?.delete() }
        activeTempFile = null
        onRecordingFinished = null
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { previewSurface?.release() }
        previewSurface = null
        runCatching { handlerThread?.quitSafely() }
        handlerThread = null
        cameraHandler = null
        sessionScope.cancel()
    }
}

