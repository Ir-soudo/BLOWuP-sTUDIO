package com.example.ui.screens

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.media.CamcorderProfile
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Build
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.core.content.ContextCompat
import com.example.data.model.CameraQualityPreset
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class CameraDeviceOption(
    val cameraId: String,
    val lensFacing: Int,
    val label: String,
    val maxResolution: Size?,
    val supportsUhd4k: Boolean,
    val supports8k: Boolean,
    val hasVideoEncoderProfiles: Boolean,
    val maxFps: Int
)

data class CameraTelemetry(
    val activeCameraLabel: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val codecLabel: String,
    val isCappedBelow8k: Boolean,
    val canRecordVideo: Boolean,
    val capNotice: String?
)

private val CHECKED_PROFILE_QUALITIES = intArrayOf(
    CamcorderProfile.QUALITY_LOW,
    CamcorderProfile.QUALITY_HIGH,
    CamcorderProfile.QUALITY_480P,
    CamcorderProfile.QUALITY_720P,
    CamcorderProfile.QUALITY_1080P,
    CamcorderProfile.QUALITY_2160P
)

suspend fun awaitCameraProvider(context: Context): ProcessCameraProvider =
    suspendCancellableCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(context.applicationContext)
        future.addListener(
            {
                try {
                    val provider = future.get()
                    if (cont.isActive) cont.resume(provider)
                } catch (e: Exception) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

@OptIn(ExperimentalCamera2Interop::class)
@Suppress("DEPRECATION")
private fun collectValidatedVideoSizes(
    cam2: Camera2CameraInfo?,
    cameraId: String
): List<Size> {
    val camIdInt = cameraId.toIntOrNull()
    val streamMap = try {
        cam2?.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
    } catch (_: Exception) {
        null
    }
    val recorderOutputSizes = try {
        streamMap?.getOutputSizes(MediaRecorder::class.java)?.toSet().orEmpty()
    } catch (_: Exception) {
        emptySet()
    }
    if (recorderOutputSizes.isEmpty()) return emptyList()

    val validSizes = mutableListOf<Size>()
    if (camIdInt == null) {
        // Caméra externe non numérique : s'appuie sur les tailles MediaRecorder déclarées
        return recorderOutputSizes.toList()
    }

    for (q in CHECKED_PROFILE_QUALITIES) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val all = CamcorderProfile.getAll(cameraId, q) ?: continue
                for (vp in all.videoProfiles) {
                    val mime = vp.mediaType
                    val isSupportedMime = mime.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) ||
                        mime.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true)
                    val size = Size(vp.width, vp.height)
                    if (isSupportedMime && vp.width >= 320 && vp.height >= 240 && size in recorderOutputSizes) {
                        validSizes.add(size)
                    }
                }
            } else if (CamcorderProfile.hasProfile(camIdInt, q)) {
                val p = CamcorderProfile.get(camIdInt, q)
                val isSupportedCodec = p.videoCodec == MediaRecorder.VideoEncoder.H264 ||
                    p.videoCodec == MediaRecorder.VideoEncoder.HEVC
                val size = Size(p.videoFrameWidth, p.videoFrameHeight)
                if (isSupportedCodec && p.videoFrameWidth >= 320 && p.videoFrameHeight >= 240 && size in recorderOutputSizes) {
                    validSizes.add(size)
                }
            }
        } catch (_: Exception) {
        }
    }
    return validSizes.distinct()
}

@OptIn(ExperimentalCamera2Interop::class)
fun enumerateCameraDevices(cameraProvider: ProcessCameraProvider): List<CameraDeviceOption> {
    return cameraProvider.availableCameraInfos.mapIndexed { index, info ->
        val cam2 = try {
            Camera2CameraInfo.from(info)
        } catch (_: Exception) {
            null
        }
        val camId = cam2?.cameraId ?: index.toString()

        val facing = info.lensFacing
        val facingTitle = when (facing) {
            CameraSelector.LENS_FACING_FRONT -> "Caméra Avant"
            CameraSelector.LENS_FACING_BACK -> "Caméra Arrière"
            CameraSelector.LENS_FACING_EXTERNAL -> "Caméra Externe USB"
            else -> "Caméra $camId"
        }

        // Validation directe via Camera2 + CamcorderProfile sans appeler Recorder.getVideoCapabilities()
        // afin d'éviter l'erreur logcat CapabilitiesByQuality sur les caméras sans EncoderProfiles valides.
        val validVideoSizes = collectValidatedVideoSizes(cam2, camId)

        val cam2MaxPreviewSize = try {
            val map = cam2?.getCameraCharacteristic(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            map?.getOutputSizes(SurfaceTexture::class.java)
                ?.maxByOrNull { it.width * it.height }
        } catch (_: Exception) {
            null
        }

        val maxVideoSize = validVideoSizes.maxByOrNull { it.width * it.height }
        val maxRes = maxVideoSize ?: cam2MaxPreviewSize
        val maxFps = try {
            info.supportedFrameRateRanges.maxOfOrNull { it.upper } ?: 30
        } catch (_: Exception) {
            30
        }
        val supports8k = validVideoSizes.any { it.width >= 7680 || it.height >= 4320 }
        val supports4k = validVideoSizes.any { it.width >= 3840 || it.height >= 2160 }

        val resTag = maxRes?.let { "${it.width}×${it.height}" } ?: "Auto"
        CameraDeviceOption(
            cameraId = camId,
            lensFacing = facing,
            label = "$facingTitle (#$camId • $resTag)",
            maxResolution = maxRes,
            supportsUhd4k = supports4k,
            supports8k = supports8k,
            hasVideoEncoderProfiles = validVideoSizes.isNotEmpty(),
            maxFps = maxFps
        )
    }
}

@OptIn(ExperimentalCamera2Interop::class)
fun buildCameraSelectorForId(cameraId: String?): CameraSelector {
    if (cameraId.isNullOrBlank()) return CameraSelector.DEFAULT_FRONT_CAMERA
    return CameraSelector.Builder()
        .addCameraFilter { infos: List<CameraInfo> ->
            val matched = infos.filter { info ->
                try {
                    Camera2CameraInfo.from(info).cameraId == cameraId
                } catch (_: Exception) {
                    false
                }
            }
            matched.ifEmpty { infos.take(1) }
        }
        .build()
}

fun buildQualitySelectorForPreset(preset: CameraQualityPreset): QualitySelector {
    val ordered = when (preset) {
        CameraQualityPreset.AUTO_MAX,
        CameraQualityPreset.ULTRA_8K -> listOf(
            Quality.HIGHEST,
            Quality.UHD,
            Quality.FHD,
            Quality.HD,
            Quality.SD
        )
        CameraQualityPreset.UHD_4K -> listOf(
            Quality.UHD,
            Quality.FHD,
            Quality.HD,
            Quality.SD
        )
        CameraQualityPreset.FHD_1080 -> listOf(
            Quality.FHD,
            Quality.HD,
            Quality.SD
        )
        CameraQualityPreset.HD_720 -> listOf(
            Quality.HD,
            Quality.SD
        )
    }
    return QualitySelector.fromOrderedList(
        ordered,
        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
    )
}
