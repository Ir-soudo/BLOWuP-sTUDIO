package com.example.core

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val EXPORTER_TAG = "Mp4Exporter"

enum class Mp4ExportCodec(
    val label: String,
    val subtitle: String,
    val videoMimeType: String?
) {
    H264_UNIVERSAL(
        label = "MP4 Universel (H.264)",
        subtitle = "Compatibilité maximale Android, WhatsApp & réseaux",
        videoMimeType = MimeTypes.VIDEO_H264
    ),
    HEVC_HIGH_EFFICIENCY(
        label = "MP4 Compact (H.265 / HEVC)",
        subtitle = "Haute efficacité pour vidéos 4K / longue durée",
        videoMimeType = MimeTypes.VIDEO_H265
    ),
    FAST_REMUX_ORIGINAL(
        label = "Copie rapide MP4",
        subtitle = "Sans ré-encodage si déjà H.264/HEVC + AAC",
        videoMimeType = null
    )
}

enum class Mp4ResolutionTarget(
    val label: String,
    val subtitle: String,
    val targetHeightPx: Int?
) {
    ORIGINAL(
        label = "Originale",
        subtitle = "Conserve la résolution source",
        targetHeightPx = null
    ),
    FULL_HD_1080(
        label = "1080p Full HD",
        subtitle = "Format optimal TikTok, Reels & Shorts",
        targetHeightPx = 1080
    ),
    HD_720(
        label = "720p Léger",
        subtitle = "Export rapide & poids réduit",
        targetHeightPx = 720
    )
}

data class DeviceCodecCapabilities(
    val supportsH264Encoder: Boolean,
    val supportsHevcEncoder: Boolean,
    val supportsAacEncoder: Boolean,
    val h264EncoderName: String?,
    val hevcEncoderName: String?
)

data class SourceVideoInfo(
    val displayName: String,
    val videoMime: String?,
    val audioMime: String?,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bitrateBps: Long,
    val orientationDegrees: Int,
    val isAndroidMp4Compatible: Boolean
) {
    fun codecSummary(): String {
        val vLabel = shortCodecName(videoMime)
        val aLabel = if (audioMime == null) "Sans audio" else shortCodecName(audioMime)
        val res = if (width > 0 && height > 0) "${width}×${height}" else "Résolution auto"
        return "$res • $vLabel / $aLabel"
    }
}

data class ExportedMp4Result(
    val outputUri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val videoCodecUsed: String,
    val audioCodecUsed: String,
    val savedLocationLabel: String
)

fun shortCodecName(mime: String?): String = when (mime?.lowercase(Locale.ROOT)) {
    MediaFormat.MIMETYPE_VIDEO_AVC -> "H.264"
    MediaFormat.MIMETYPE_VIDEO_HEVC -> "H.265/HEVC"
    MediaFormat.MIMETYPE_VIDEO_VP9 -> "VP9"
    MediaFormat.MIMETYPE_VIDEO_VP8 -> "VP8"
    MediaFormat.MIMETYPE_VIDEO_AV1 -> "AV1"
    MediaFormat.MIMETYPE_AUDIO_AAC -> "AAC"
    MediaFormat.MIMETYPE_AUDIO_OPUS -> "Opus"
    MediaFormat.MIMETYPE_AUDIO_MPEG -> "MP3"
    null, "" -> "Inconnu"
    else -> mime.substringAfter('/').uppercase(Locale.ROOT)
}

fun defaultMp4ExportFileName(prefix: String = "BlowUp_Export"): String {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    return "${prefix}_$stamp.mp4"
}

fun inspectDeviceCodecs(): DeviceCodecCapabilities {
    return try {
        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        var h264Name: String? = null
        var hevcName: String? = null
        var hasAac = false

        for (info in codecs) {
            if (!info.isEncoder) continue
            for (type in info.supportedTypes) {
                when {
                    type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) && h264Name == null -> {
                        h264Name = info.name
                    }
                    type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) && hevcName == null -> {
                        hevcName = info.name
                    }
                    type.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true) -> {
                        hasAac = true
                    }
                }
            }
        }
        DeviceCodecCapabilities(
            supportsH264Encoder = h264Name != null,
            supportsHevcEncoder = hevcName != null,
            supportsAacEncoder = hasAac,
            h264EncoderName = h264Name,
            hevcEncoderName = hevcName
        )
    } catch (e: Exception) {
        Log.w(EXPORTER_TAG, "Unable to inspect device codecs; assuming standard Android support", e)
        DeviceCodecCapabilities(
            supportsH264Encoder = true,
            supportsHevcEncoder = false,
            supportsAacEncoder = true,
            h264EncoderName = null,
            hevcEncoderName = null
        )
    }
}

suspend fun inspectSourceVideo(context: Context, uri: Uri): SourceVideoInfo = withContext(Dispatchers.IO) {
    val displayName = resolveDisplayName(context, uri) ?: "Projet BlowUp.mp4"
    val extractor = MediaExtractor()
    var videoMime: String? = null
    var audioMime: String? = null
    var width = 0
    var height = 0

    try {
        extractor.setDataSource(context, uri, null)
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("video/") && videoMime == null) {
                videoMime = mime
                if (fmt.containsKey(MediaFormat.KEY_WIDTH)) width = fmt.getInteger(MediaFormat.KEY_WIDTH)
                if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) height = fmt.getInteger(MediaFormat.KEY_HEIGHT)
            } else if (mime.startsWith("audio/") && audioMime == null) {
                audioMime = mime
            }
        }
    } catch (e: Exception) {
        Log.w(EXPORTER_TAG, "MediaExtractor failed to inspect source tracks", e)
    } finally {
        try {
            extractor.release()
        } catch (_: Exception) {
        }
    }

    var durationMs = 0L
    var bitrateBps = 0L
    var rotation = 0
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
        rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (width <= 0) {
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        }
        if (height <= 0) {
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        }
    } catch (_: Exception) {
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }

    val videoOk = videoMime.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) ||
        videoMime.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true)
    val audioOk = audioMime == null || audioMime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true)

    SourceVideoInfo(
        displayName = displayName,
        videoMime = videoMime,
        audioMime = audioMime,
        width = width,
        height = height,
        durationMs = durationMs,
        bitrateBps = bitrateBps,
        orientationDegrees = rotation,
        isAndroidMp4Compatible = videoOk && audioOk
    )
}

/**
 * Exporte un projet ou enregistrement vidéo en fichier MP4 compatible Android (H.264/HEVC + AAC)
 * vers la galerie (Movies/BlowUpStudio) ou un emplacement choisi par l'utilisateur via SAF.
 */
@OptIn(UnstableApi::class)
suspend fun exportProjectToMp4(
    context: Context,
    sourceUri: Uri,
    destinationSafUri: Uri?,
    outputFileName: String,
    codecChoice: Mp4ExportCodec,
    resolutionTarget: Mp4ResolutionTarget,
    onProgress: (Float, String) -> Unit
): ExportedMp4Result {
    val appContext = context.applicationContext
    onProgress(0.03f, "Analyse des codecs source et appareil...")

    val deviceCodecs = withContext(Dispatchers.Default) { inspectDeviceCodecs() }
    val sourceInfo = inspectSourceVideo(appContext, sourceUri)
    if (sourceInfo.videoMime == null) {
        throw IllegalStateException("Aucune piste vidéo valide trouvée dans le fichier source.")
    }

    val cleanFileName = outputFileName
        .trim()
        .ifBlank { defaultMp4ExportFileName() }
        .let { if (it.endsWith(".mp4", ignoreCase = true)) it else "$it.mp4" }

    val tempFile = File(appContext.cacheDir, "blowup_export_${System.currentTimeMillis()}.mp4")
    var actualVideoCodec = "H.264"
    var actualAudioCodec = "AAC"

    try {
        val canDirectRemux = codecChoice == Mp4ExportCodec.FAST_REMUX_ORIGINAL &&
            sourceInfo.isAndroidMp4Compatible &&
            resolutionTarget == Mp4ResolutionTarget.ORIGINAL

        if (canDirectRemux) {
            onProgress(0.10f, "Copie rapide sans perte en conteneur MP4...")
            remuxToMp4(
                context = appContext,
                sourceUri = sourceUri,
                outputFile = tempFile,
                orientationDegrees = sourceInfo.orientationDegrees,
                expectedDurationMs = sourceInfo.durationMs,
                onProgress = onProgress
            )
            actualVideoCodec = shortCodecName(sourceInfo.videoMime)
            actualAudioCodec = if (sourceInfo.audioMime == null) "Sans audio" else shortCodecName(sourceInfo.audioMime)
        } else {
            val targetVideoMime = when {
                codecChoice == Mp4ExportCodec.HEVC_HIGH_EFFICIENCY && deviceCodecs.supportsHevcEncoder ->
                    MimeTypes.VIDEO_H265
                deviceCodecs.supportsH264Encoder -> MimeTypes.VIDEO_H264
                deviceCodecs.supportsHevcEncoder -> MimeTypes.VIDEO_H265
                else -> MimeTypes.VIDEO_H264
            }
            actualVideoCodec = shortCodecName(targetVideoMime)
            actualAudioCodec = if (sourceInfo.audioMime == null) "Sans audio" else "AAC"

            onProgress(0.08f, "Encodage MP4 ($actualVideoCodec / $actualAudioCodec)...")
            transcodeWithMedia3(
                appContext = appContext,
                sourceUri = sourceUri,
                outputFile = tempFile,
                targetVideoMime = targetVideoMime,
                targetHeightPx = resolutionTarget.targetHeightPx,
                sourceHeightPx = sourceInfo.height,
                onProgress = onProgress
            )
        }

        if (!tempFile.exists() || tempFile.length() == 0L) {
            throw IllegalStateException("Le fichier MP4 exporté est vide.")
        }

        val exportedInfo = inspectSourceVideo(appContext, tempFile.toUri())
        val fileSize = tempFile.length()

        onProgress(0.95f, "Enregistrement sur le stockage de l'appareil...")
        val (savedUri, savedLocationLabel) = writeTempMp4ToDeviceStorage(
            context = appContext,
            tempFile = tempFile,
            fileName = cleanFileName,
            destinationSafUri = destinationSafUri
        )
        onProgress(1.0f, "Export MP4 terminé !")

        return ExportedMp4Result(
            outputUri = savedUri,
            fileName = cleanFileName,
            fileSizeBytes = fileSize,
            durationMs = exportedInfo.durationMs.takeIf { it > 0L } ?: sourceInfo.durationMs,
            width = exportedInfo.width.takeIf { it > 0 } ?: sourceInfo.width,
            height = exportedInfo.height.takeIf { it > 0 } ?: sourceInfo.height,
            videoCodecUsed = actualVideoCodec,
            audioCodecUsed = actualAudioCodec,
            savedLocationLabel = savedLocationLabel
        )
    } finally {
        tempFile.delete()
    }
}

private suspend fun remuxToMp4(
    context: Context,
    sourceUri: Uri,
    outputFile: File,
    orientationDegrees: Int,
    expectedDurationMs: Long,
    onProgress: (Float, String) -> Unit
) = withContext(Dispatchers.IO) {
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    var muxerStarted = false

    try {
        extractor.setDataSource(context, sourceUri, null)
        muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        if (orientationDegrees != 0) {
            muxer.setOrientationHint(orientationDegrees)
        }

        val trackMapping = mutableMapOf<Int, Int>()
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                val outIndex = muxer.addTrack(fmt)
                trackMapping[i] = outIndex
                extractor.selectTrack(i)
            }
        }

        if (trackMapping.isEmpty()) {
            throw IllegalStateException("Aucune piste compatible pour le remux MP4.")
        }

        muxer.start()
        muxerStarted = true

        val buffer = ByteBuffer.allocate(2 * 1024 * 1024)
        val bufferInfo = MediaCodec.BufferInfo()
        val totalUs = (expectedDurationMs.coerceAtLeast(1000L) * 1000L).toDouble()

        while (true) {
            coroutineContext.ensureActive()
            val sampleTrack = extractor.sampleTrackIndex
            if (sampleTrack < 0) break

            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val outTrack = trackMapping[sampleTrack]
            if (outTrack != null) {
                val pts = extractor.sampleTime.coerceAtLeast(0L)
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = pts
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(outTrack, buffer, bufferInfo)

                val pct = ((pts / totalUs) * 0.80).toFloat().coerceIn(0.02f, 0.82f)
                onProgress(0.10f + pct, "Copie des flux MP4...")
            }
            extractor.advance()
        }

        muxer.stop()
        muxerStarted = false
    } finally {
        try {
            if (muxerStarted) muxer?.stop()
        } catch (_: Exception) {
        }
        try {
            muxer?.release()
        } catch (_: Exception) {
        }
        try {
            extractor.release()
        } catch (_: Exception) {
        }
    }
}

@OptIn(UnstableApi::class)
private suspend fun transcodeWithMedia3(
    appContext: Context,
    sourceUri: Uri,
    outputFile: File,
    targetVideoMime: String,
    targetHeightPx: Int?,
    sourceHeightPx: Int,
    onProgress: (Float, String) -> Unit
) {
    val mainHandler = Handler(Looper.getMainLooper())
    suspendCancellableCoroutine { cont ->
        mainHandler.post {
            if (!cont.isActive) return@post

            val videoEffects = if (targetHeightPx != null && (sourceHeightPx <= 0 || sourceHeightPx > targetHeightPx)) {
                listOf(Presentation.createForHeight(targetHeightPx))
            } else {
                emptyList()
            }

            val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
                .apply {
                    if (videoEffects.isNotEmpty()) {
                        setEffects(Effects(emptyList(), videoEffects))
                    }
                }
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(appContext)
                .setEnableFallback(true)
                .build()

            lateinit var transformer: Transformer
            val progressHolder = ProgressHolder()
            val progressPollRunnable = object : Runnable {
                override fun run() {
                    if (!cont.isActive) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        val frac = (progressHolder.progress.coerceIn(0, 100) / 100f)
                        onProgress(0.10f + frac * 0.82f, "Encodage MP4 (${progressHolder.progress}%)...")
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        mainHandler.postDelayed(this, 250L)
                    }
                }
            }

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    mainHandler.removeCallbacks(progressPollRunnable)
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    mainHandler.removeCallbacks(progressPollRunnable)
                    Log.e(EXPORTER_TAG, "Media3 Transformer export failed", exportException)
                    if (cont.isActive) {
                        cont.resumeWithException(
                            IllegalStateException(
                                "Échec de l'encodage MP4 (${exportException.errorCodeName}) : ${exportException.localizedMessage ?: "codec incompatible"}"
                            )
                        )
                    }
                }
            }

            transformer = Transformer.Builder(appContext)
                .setVideoMimeType(targetVideoMime)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()

            cont.invokeOnCancellation {
                mainHandler.post {
                    mainHandler.removeCallbacks(progressPollRunnable)
                    try {
                        transformer.cancel()
                    } catch (_: Exception) {
                    }
                }
            }

            try {
                transformer.start(editedItem, outputFile.absolutePath)
                mainHandler.postDelayed(progressPollRunnable, 200L)
            } catch (e: Exception) {
                mainHandler.removeCallbacks(progressPollRunnable)
                if (cont.isActive) cont.resumeWithException(e)
            }
        }
    }
}

private suspend fun writeTempMp4ToDeviceStorage(
    context: Context,
    tempFile: File,
    fileName: String,
    destinationSafUri: Uri?
): Pair<Uri, String> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver

    if (destinationSafUri != null) {
        resolver.openOutputStream(destinationSafUri, "wt")?.use { out ->
            tempFile.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("Impossible d'écrire à l'emplacement sélectionné.")
        return@withContext destinationSafUri to "Dossier choisi ($fileName)"
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BlowUpStudio")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val mediaUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Impossible de créer le fichier MP4 dans la galerie.")

        try {
            resolver.openOutputStream(mediaUri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Flux d'écriture indisponible.")

            val publishValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(mediaUri, publishValues, null, null)
            return@withContext mediaUri to "Galerie • Movies/BlowUpStudio/$fileName"
        } catch (e: Exception) {
            try {
                resolver.delete(mediaUri, null, null)
            } catch (_: Exception) {
            }
            throw e
        }
    } else {
        val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        if (!moviesDir.exists()) moviesDir.mkdirs()
        val target = File(moviesDir, fileName)
        tempFile.inputStream().use { input ->
            target.outputStream().use { out -> input.copyTo(out) }
        }
        return@withContext getShareableFileUri(context, target) to "Stockage App • Movies/$fileName"
    }
}

fun formatFileSizeMb(bytes: Long): String {
    if (bytes <= 0L) return "0 Mo"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 10.0) {
        String.format(Locale.FRANCE, "%.0f Mo", mb)
    } else {
        String.format(Locale.FRANCE, "%.1f Mo", mb)
    }
}
