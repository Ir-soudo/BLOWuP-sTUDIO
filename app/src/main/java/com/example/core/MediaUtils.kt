package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

private const val TAG = "MediaUtils"
const val MAX_PROJECT_DURATION_MS = 10 * 60 * 1000L // 10 minutes = 600s

data class ExtractedVideoSummary(
    val displayName: String,
    val durationSec: Int,
    val keyframes: List<Bitmap>
)

data class AssembledVideoResult(
    val uri: Uri,
    val totalDurationMs: Long,
    val clipCount: Int
)

suspend fun extractVideoKeyframes(
    context: Context,
    videoUri: Uri,
    frameCount: Int = 5
): ExtractedVideoSummary = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    val frames = mutableListOf<Bitmap>()
    var durationSec = 0
    val displayName = resolveDisplayName(context, videoUri) ?: "Vidéo sélectionnée"

    try {
        retriever.setDataSource(context, videoUri)
        val durationMs = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        durationSec = (durationMs / 1000L).toInt().coerceAtLeast(1)

        val steps = if (durationMs > 500L) {
            (0 until frameCount).map { idx ->
                val fraction = (idx + 0.5) / frameCount.toDouble()
                (durationMs * fraction * 1000.0).toLong()
            }
        } else {
            listOf(0L)
        }

        for (timeUs in steps) {
            val rawFrame = retriever.getFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: continue
            frames.add(scaleBitmapMaxWidth(rawFrame, maxWidth = 512))
        }
    } catch (e: Exception) {
        Log.e(TAG, "Error extracting video keyframes", e)
        throw IllegalStateException("Impossible de lire cette vidéo. Essaie un autre fichier MP4.")
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }

    if (frames.isEmpty()) {
        throw IllegalStateException("Aucune image exploitable extraite de cette vidéo.")
    }

    ExtractedVideoSummary(
        displayName = displayName,
        durationSec = durationSec,
        keyframes = frames
    )
}

suspend fun queryVideoDurationMs(context: Context, videoUri: Uri): Long = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, videoUri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

/**
 * Assemble plusieurs clips MP4 compatibles en une seule vidéo continue (jusqu'à 10 minutes / 600s)
 * via MediaExtractor + MediaMuxer et enregistre le résultat dans Movies/BlowUpStudio.
 */
suspend fun assembleVideoClips(
    context: Context,
    clipUris: List<Uri>,
    onProgress: (Float, String) -> Unit
): AssembledVideoResult = withContext(Dispatchers.IO) {
    if (clipUris.size < 2) {
        throw IllegalArgumentException("Sélectionne au moins 2 clips à assembler.")
    }

    onProgress(0.04f, "Vérification des pistes audio/vidéo...")

    val tempFile = File(context.cacheDir, "blowup_mix_${System.currentTimeMillis()}.mp4")
    var muxer: MediaMuxer? = null
    var muxerStarted = false
    var totalDurationUs = 0L

    try {
        val firstExtractor = MediaExtractor()
        var videoFormat: MediaFormat? = null
        var audioFormat: MediaFormat? = null
        var orientationHint = 0

        try {
            firstExtractor.setDataSource(context, clipUris.first(), null)
            for (i in 0 until firstExtractor.trackCount) {
                val format = firstExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && videoFormat == null) {
                    videoFormat = format
                } else if (mime.startsWith("audio/") && audioFormat == null) {
                    audioFormat = format
                }
            }
        } finally {
            firstExtractor.release()
        }

        if (videoFormat == null) {
            throw IllegalStateException("Le premier clip ne contient aucune piste vidéo lisible.")
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, clipUris.first())
            orientationHint = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer.setOrientationHint(orientationHint)
        val outVideoTrack = muxer.addTrack(videoFormat)
        val outAudioTrack = audioFormat?.let { muxer.addTrack(it) } ?: -1
        muxer.start()
        muxerStarted = true

        val bufferSize = 2 * 1024 * 1024 // 2 MB sample buffer for high-bitrate 4K/8K frames
        val byteBuffer = ByteBuffer.allocate(bufferSize)
        val bufferInfo = MediaCodec.BufferInfo()
        val maxDurationUs = MAX_PROJECT_DURATION_MS * 1000L

        var videoOffsetUs = 0L
        var audioOffsetUs = 0L

        for ((clipIdx, clipUri) in clipUris.withIndex()) {
            coroutineContext.ensureActive()
            onProgress(
                0.08f + (0.82f * clipIdx / clipUris.size.toFloat()),
                "Assemblage du clip ${clipIdx + 1} / ${clipUris.size}..."
            )

            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, clipUri, null)
                var srcVideoTrack = -1
                var srcAudioTrack = -1
                for (t in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(t)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/") && srcVideoTrack < 0) {
                        val expectedMime = videoFormat.getString(MediaFormat.KEY_MIME)
                        val w1 = videoFormat.getIntegerOrDefault(MediaFormat.KEY_WIDTH, 0)
                        val h1 = videoFormat.getIntegerOrDefault(MediaFormat.KEY_HEIGHT, 0)
                        val w2 = fmt.getIntegerOrDefault(MediaFormat.KEY_WIDTH, 0)
                        val h2 = fmt.getIntegerOrDefault(MediaFormat.KEY_HEIGHT, 0)
                        if (mime != expectedMime || w1 != w2 || h1 != h2) {
                            throw IllegalStateException(
                                "Le clip ${clipIdx + 1} a une résolution différente (${w2}×${h2} vs ${w1}×${h1}). Filme les séquences avec la même caméra et qualité."
                            )
                        }
                        srcVideoTrack = t
                    } else if (mime.startsWith("audio/") && srcAudioTrack < 0 && outAudioTrack >= 0) {
                        srcAudioTrack = t
                    }
                }

                if (srcVideoTrack >= 0) {
                    extractor.selectTrack(srcVideoTrack)
                    var maxClipVideoPtsUs = 0L
                    var firstVideoPtsUs = -1L
                    while (true) {
                        coroutineContext.ensureActive()
                        byteBuffer.clear()
                        val sampleSize = extractor.readSampleData(byteBuffer, 0)
                        if (sampleSize < 0) break
                        val pts = extractor.sampleTime
                        if (firstVideoPtsUs < 0) firstVideoPtsUs = pts
                        val normalizedPts = (pts - firstVideoPtsUs).coerceAtLeast(0L)
                        val outPts = videoOffsetUs + normalizedPts
                        if (outPts > maxDurationUs) {
                            throw IllegalStateException("La durée totale dépasse la limite de 10 minutes (600s).")
                        }
                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = outPts
                        bufferInfo.flags = extractor.sampleFlags
                        muxer.writeSampleData(outVideoTrack, byteBuffer, bufferInfo)
                        if (normalizedPts > maxClipVideoPtsUs) maxClipVideoPtsUs = normalizedPts
                        extractor.advance()
                    }
                    extractor.unselectTrack(srcVideoTrack)
                    videoOffsetUs += maxClipVideoPtsUs + 33_333L
                }

                if (srcAudioTrack >= 0 && outAudioTrack >= 0) {
                    extractor.selectTrack(srcAudioTrack)
                    var maxClipAudioPtsUs = 0L
                    var firstAudioPtsUs = -1L
                    while (true) {
                        coroutineContext.ensureActive()
                        byteBuffer.clear()
                        val sampleSize = extractor.readSampleData(byteBuffer, 0)
                        if (sampleSize < 0) break
                        val pts = extractor.sampleTime
                        if (firstAudioPtsUs < 0) firstAudioPtsUs = pts
                        val normalizedPts = (pts - firstAudioPtsUs).coerceAtLeast(0L)
                        val outPts = audioOffsetUs + normalizedPts
                        if (outPts <= maxDurationUs) {
                            bufferInfo.offset = 0
                            bufferInfo.size = sampleSize
                            bufferInfo.presentationTimeUs = outPts
                            bufferInfo.flags = extractor.sampleFlags
                            muxer.writeSampleData(outAudioTrack, byteBuffer, bufferInfo)
                            if (normalizedPts > maxClipAudioPtsUs) maxClipAudioPtsUs = normalizedPts
                        }
                        extractor.advance()
                    }
                    extractor.unselectTrack(srcAudioTrack)
                    audioOffsetUs = maxOf(audioOffsetUs + maxClipAudioPtsUs + 21_000L, videoOffsetUs)
                } else {
                    audioOffsetUs = videoOffsetUs
                }
            } finally {
                extractor.release()
            }
        }

        totalDurationUs = maxOf(videoOffsetUs, audioOffsetUs)
        muxer.stop()
        muxerStarted = false
        muxer.release()
        muxer = null

        onProgress(0.94f, "Exportation vers la galerie Films...")
        val outName = "BlowUp_Timeline_${System.currentTimeMillis()}.mp4"
        val finalUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, outName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BlowUpStudio")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Impossible de créer le fichier vidéo final dans la galerie.")

            resolver.openOutputStream(insertedUri)?.use { out ->
                tempFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: throw IllegalStateException("Impossible d'écrire la vidéo finale.")

            val publishValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)
            insertedUri
        } else {
            val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            if (!moviesDir.exists()) moviesDir.mkdirs()
            val target = File(moviesDir, outName)
            tempFile.inputStream().use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            }
            getShareableFileUri(context, target)
        }

        onProgress(1f, "Assemblage terminé !")
        AssembledVideoResult(
            uri = finalUri,
            totalDurationMs = (totalDurationUs / 1000L).coerceAtLeast(1000L),
            clipCount = clipUris.size
        )
    } finally {
        try {
            if (muxerStarted) muxer?.stop()
        } catch (_: Exception) {
        }
        try {
            muxer?.release()
        } catch (_: Exception) {
        }
        tempFile.delete()
    }
}

private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int =
    if (containsKey(key)) getInteger(key) else default

private fun scaleBitmapMaxWidth(source: Bitmap, maxWidth: Int): Bitmap {
    if (source.width <= maxWidth) return source
    val ratio = maxWidth.toFloat() / source.width.toFloat()
    val targetHeight = (source.height * ratio).toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(source, maxWidth, targetHeight, true)
    if (scaled !== source) {
        source.recycle()
    }
    return scaled
}

fun resolveDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    } catch (_: Exception) {
        null
    }
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun getShareableFileUri(context: Context, file: File): Uri {
    return runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrElse {
        Uri.fromFile(file)
    }
}

fun ensureShareableUri(context: Context, uri: Uri): Uri {
    if (uri.scheme.equals("file", ignoreCase = true)) {
        val filePath = uri.path
        if (!filePath.isNullOrBlank()) {
            return getShareableFileUri(context, File(filePath))
        }
    }
    return uri
}

fun shareVideoToPlatform(
    context: Context,
    videoUri: Uri?,
    caption: String,
    platform: SocialPlatform?
): Boolean {
    if (caption.isNotBlank()) {
        copyTextToClipboard(context, "Légende BlowUp Studio", caption)
    }

    val safeUri = videoUri?.let { ensureShareableUri(context, it) }
    val baseIntent = Intent(Intent.ACTION_SEND).apply {
        if (safeUri != null) {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, safeUri)
            clipData = ClipData.newRawUri("Vidéo BlowUp Studio", safeUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            type = "text/plain"
        }
        if (caption.isNotBlank()) {
            putExtra(Intent.EXTRA_TEXT, caption)
        }
    }

    if (platform != null) {
        val pm = context.packageManager
        for (pkg in platform.packageNames) {
            val targeted = Intent(baseIntent).setPackage(pkg)
            if (targeted.resolveActivity(pm) != null) {
                context.startActivity(targeted)
                return true
            }
        }
    }

    val chooser = Intent.createChooser(baseIntent, "Publier avec BlowUp Studio")
    context.startActivity(chooser)
    return false
}

fun openVideoInPlayer(context: Context, videoUri: Uri) {
    val safeUri = ensureShareableUri(context, videoUri)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(safeUri, "video/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Lire la vidéo"))
    } catch (e: Exception) {
        Log.e(TAG, "Unable to open video player", e)
    }
}
