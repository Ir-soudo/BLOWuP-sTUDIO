package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.CamcorderProfile
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.camera.core.CameraSelector
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs

private const val CAM2_TAG = "Camera2Fallback"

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
            val supports4k = previewSizes.any { it.width >= 3840 || it.height >= 2160 }
            val supports8k = previewSizes.any { it.width >= 7680 || it.height >= 4320 }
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
 * Session Camera2 directe vers un TextureView utilisée en dernier recours lorsque
 * CameraX ne parvient pas à initialiser ou binder une caméra virtuelle / émulateur.
 */
class Camera2DirectSession(
    private val context: Context
) {
    private var handlerThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewSurface: Surface? = null
    @Volatile
    private var closed = false

    @SuppressLint("MissingPermission")
    suspend fun open(
        cameraId: String,
        textureView: TextureView,
        onStreamActive: (Size) -> Unit
    ): Result<Size> {
        closed = false
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return Result.failure(IllegalStateException("CameraManager indisponible."))

        val thread = HandlerThread("BlowUpCam2").apply { start() }
        handlerThread = thread
        val handler = Handler(thread.looper)
        cameraHandler = handler

        val chars = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
        val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSizes = map?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
        val sensorOrientation = chars?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val viewW = textureView.width.coerceAtLeast(720)
        val viewH = textureView.height.coerceAtLeast(1280)
        val chosenSize = chooseOptimalTexturePreviewSize(previewSizes, viewW, viewH)

        val surfaceTexture = awaitSurfaceTexture(textureView)
            ?: return Result.failure(IllegalStateException("Surface TextureView indisponible."))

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
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { previewSurface?.release() }
        previewSurface = null
        runCatching { handlerThread?.quitSafely() }
        handlerThread = null
        cameraHandler = null
    }
}
