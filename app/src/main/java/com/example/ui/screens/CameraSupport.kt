package com.example.ui.screens

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.media.CamcorderProfile
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Build
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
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
    val capNotice: String?,
    val hardwareErrorReason: String? = null
)

data class HardwareVideoSupport(
    val hasCameraEncoderProfiles: Boolean,
    val hasMediaCodecAvcEncoder: Boolean,
    val hasMediaCodecAacEncoder: Boolean,
    val avcEncoderName: String?,
    val isHardwareAcceleratedAvc: Boolean,
    val diagnosticReason: String?
)

private val CHECKED_PROFILE_QUALITIES = buildList {
    add(CamcorderProfile.QUALITY_LOW)
    add(CamcorderProfile.QUALITY_HIGH)
    add(CamcorderProfile.QUALITY_480P)
    add(CamcorderProfile.QUALITY_720P)
    add(CamcorderProfile.QUALITY_1080P)
    add(CamcorderProfile.QUALITY_2160P)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(CamcorderProfile.QUALITY_2K)
        add(CamcorderProfile.QUALITY_QHD)
        add(CamcorderProfile.QUALITY_4KDCI)
        add(CamcorderProfile.QUALITY_8KUHD)
    }
}.toIntArray()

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

    val validSizes = mutableListOf<Size>()
    for (q in CHECKED_PROFILE_QUALITIES) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val all = CamcorderProfile.getAll(cameraId, q) ?: continue
                for (vp in all.videoProfiles) {
                    val size = Size(vp.width, vp.height)
                    if (vp.width >= 320 && vp.height >= 240 &&
                        (recorderOutputSizes.isEmpty() || size in recorderOutputSizes)
                    ) {
                        validSizes.add(size)
                    }
                }
            } else if (camIdInt != null && CamcorderProfile.hasProfile(camIdInt, q)) {
                val p = CamcorderProfile.get(camIdInt, q)
                val size = Size(p.videoFrameWidth, p.videoFrameHeight)
                if (p.videoFrameWidth >= 320 && p.videoFrameHeight >= 240 &&
                    (recorderOutputSizes.isEmpty() || size in recorderOutputSizes)
                ) {
                    validSizes.add(size)
                }
            }
        } catch (_: Exception) {
        }
    }

    if (validSizes.isEmpty() && recorderOutputSizes.isNotEmpty()) {
        validSizes.addAll(recorderOutputSizes.filter { it.width >= 320 && it.height >= 240 })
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

        val validVideoSizes = collectValidatedVideoSizes(cam2, camId)
        val hasRecorderQualities = runCatching {
            Recorder.getVideoCapabilities(info).getSupportedQualities(DynamicRange.SDR).isNotEmpty()
        }.getOrDefault(false)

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
            hasVideoEncoderProfiles = hasRecorderQualities || validVideoSizes.isNotEmpty(),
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

@OptIn(ExperimentalCamera2Interop::class)
fun findCameraInfoById(
    cameraProvider: ProcessCameraProvider,
    cameraId: String
): CameraInfo? {
    return cameraProvider.availableCameraInfos.firstOrNull { info ->
        try {
            Camera2CameraInfo.from(info).cameraId == cameraId
        } catch (_: Exception) {
            false
        }
    }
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

fun orderCameraCandidates(
    cameras: List<CameraDeviceOption>,
    preferredCameraId: String?
): List<CameraDeviceOption> {
    if (cameras.isEmpty()) return emptyList()
    val preferred = cameras.firstOrNull { it.cameraId == preferredCameraId }
    val frontWithProfiles = cameras.filter {
        it.lensFacing == CameraSelector.LENS_FACING_FRONT && it.hasVideoEncoderProfiles
    }
    val anyWithProfiles = cameras.filter { it.hasVideoEncoderProfiles }
    val fronts = cameras.filter { it.lensFacing == CameraSelector.LENS_FACING_FRONT }
    return buildList {
        if (preferred != null) add(preferred)
        addAll(frontWithProfiles)
        addAll(anyWithProfiles)
        addAll(fronts)
        addAll(cameras)
    }.distinctBy { it.cameraId }
}

fun classifyEncoderSupport(
    hasCameraProfiles: Boolean,
    avcEncoders: List<Pair<String, Boolean>>,
    hasAacEncoder: Boolean
): HardwareVideoSupport {
    val preferredAvc = avcEncoders.firstOrNull { it.second } ?: avcEncoders.firstOrNull()
    val hasAvc = preferredAvc != null
    val diagnostic = when {
        !hasCameraProfiles && !hasAvc ->
            "CameraProvider n'expose aucun profil EncoderProfiles et aucun encodeur H.264 (MediaCodec) n'est présent."
        !hasCameraProfiles ->
            "Aucun profil CamcorderProfile/EncoderProfiles exposé par le capteur"
        !hasAvc ->
            "Aucun encodeur vidéo H.264 (MediaCodec) disponible sur cet appareil."
        else -> null
    }
    return HardwareVideoSupport(
        hasCameraEncoderProfiles = hasCameraProfiles,
        hasMediaCodecAvcEncoder = hasAvc,
        hasMediaCodecAacEncoder = hasAacEncoder,
        avcEncoderName = preferredAvc?.first,
        isHardwareAcceleratedAvc = preferredAvc?.second == true,
        diagnosticReason = diagnostic
    )
}

fun inspectHardwareVideoSupport(cameraInfo: CameraInfo?): HardwareVideoSupport {
    val hasCameraProfiles = if (cameraInfo != null) {
        runCatching {
            Recorder.getVideoCapabilities(cameraInfo).getSupportedQualities(DynamicRange.SDR).isNotEmpty()
        }.getOrDefault(false)
    } else {
        false
    }

    val codecInfos = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.toList()
    }.getOrDefault(emptyList())

    val avcEncoders = codecInfos.mapNotNull { info ->
        if (!info.isEncoder) return@mapNotNull null
        val supportsAvc = info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }
        if (!supportsAvc) return@mapNotNull null
        info.name to isHardwareCodec(info)
    }

    val hasAacEncoder = codecInfos.any { info ->
        info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) }
    }

    return classifyEncoderSupport(
        hasCameraProfiles = hasCameraProfiles,
        avcEncoders = avcEncoders,
        hasAacEncoder = hasAacEncoder
    )
}

private fun isHardwareCodec(info: MediaCodecInfo): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        info.isHardwareAccelerated
    } else {
        val name = info.name.lowercase()
        !name.startsWith("omx.google.") && !name.startsWith("c2.android.")
    }
}


