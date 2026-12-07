package com.example.core

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import androidx.camera.view.PreviewView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

private const val FALLBACK_REC_TAG = "FallbackMp4Recorder"

class HardwareEncoderUnavailableException(
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * Enregistreur MP4 de secours basé sur PreviewView/TextureView + MediaCodec H.264/AAC + MediaMuxer.
 * Permet de filmer un vrai fichier MP4 même sur une caméra virtuelle ou un appareil
 * dont CameraProvider n'expose aucun profil matériel pour VideoCapture.
 */
class FallbackMp4CameraRecorder(
    private val context: Context,
    private val sourceWidthProvider: () -> Int,
    private val sourceHeightProvider: () -> Int,
    private val captureBitmap: () -> Bitmap?,
    private val recordAudio: Boolean,
    private val maxDurationSec: Int,
    private val onStatus: (durationMs: Long, bytesWritten: Long) -> Unit,
    private val onFinished: (Result<Uri>, reachedLimit: Boolean) -> Unit
) {
    constructor(
        context: Context,
        previewView: PreviewView,
        recordAudio: Boolean,
        maxDurationSec: Int,
        onStatus: (durationMs: Long, bytesWritten: Long) -> Unit,
        onFinished: (Result<Uri>, reachedLimit: Boolean) -> Unit
    ) : this(
        context = context,
        sourceWidthProvider = { previewView.width },
        sourceHeightProvider = { previewView.height },
        captureBitmap = { previewView.bitmap },
        recordAudio = recordAudio,
        maxDurationSec = maxDurationSec,
        onStatus = onStatus,
        onFinished = onFinished
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val running = AtomicBoolean(false)
    private val stopRequested = AtomicBoolean(false)
    private val reachedLimitFlag = AtomicBoolean(false)
    private val bytesCounter = AtomicLong(0L)
    private var mainJob: Job? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return

        val previewW = sourceWidthProvider().coerceAtLeast(360)
        val previewH = sourceHeightProvider().coerceAtLeast(640)
        val (encW, encH) = computeAlignedEncoderSize(previewW, previewH)

        mainJob = scope.launch {
            val appContext = context.applicationContext
            val stamp = System.currentTimeMillis()
            val rawVideoFile = File(appContext.cacheDir, "blowup_fb_vid_$stamp.mp4")
            val rawAudioFile = File(appContext.cacheDir, "blowup_fb_aud_$stamp.mp4")
            val mergedFile = File(appContext.cacheDir, "blowup_fb_out_$stamp.mp4")

            var audioJob: Job? = null
            var hasValidAudioTrack = false

            try {
                if (recordAudio) {
                    audioJob = launch(Dispatchers.IO) {
                        hasValidAudioTrack = recordAudioTrackToMp4(rawAudioFile)
                    }
                }

                encodePreviewFramesToMp4(
                    targetFile = rawVideoFile,
                    width = encW,
                    height = encH
                )

                audioJob?.join()

                val finalTempFile = if (hasValidAudioTrack && rawAudioFile.exists() && rawAudioFile.length() > 1024L) {
                    if (muxVideoAndAudio(rawVideoFile, rawAudioFile, mergedFile)) {
                        mergedFile
                    } else {
                        rawVideoFile
                    }
                } else {
                    rawVideoFile
                }

                if (!finalTempFile.exists() || finalTempFile.length() == 0L) {
                    throw IllegalStateException("Aucune image vidéo capturée.")
                }

                val savedUri = saveTempMp4ForTeleprompter(appContext, finalTempFile, "BlowUp_$stamp.mp4")
                withContext(Dispatchers.Main) {
                    onFinished(Result.success(savedUri), reachedLimitFlag.get())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(FALLBACK_REC_TAG, "Fallback MP4 recording failed", e)
                withContext(Dispatchers.Main) {
                    onFinished(Result.failure(e), false)
                }
            } finally {
                running.set(false)
                rawVideoFile.delete()
                rawAudioFile.delete()
                mergedFile.delete()
            }
        }
    }

    fun stop() {
        stopRequested.set(true)
    }

    fun release() {
        stopRequested.set(true)
        mainJob?.cancel()
        scope.cancel()
    }

    private suspend fun encodePreviewFramesToMp4(
        targetFile: File,
        width: Int,
        height: Int
    ) = withContext(Dispatchers.Default) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_800_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, 24)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val (encoder, inputSurface) = openConfiguredAvcEncoder(format)
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1

        try {
            encoder.start()

            muxer = MediaMuxer(targetFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            val startMs = System.currentTimeMillis()
            val maxDurationMs = maxDurationSec * 1000L
            val destRect = Rect(0, 0, width, height)

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    runCatching { encoder.signalEndOfInputStream() }
                }
                val timeoutUs = if (endOfStream) 10_000L else 0L
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(encoder.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = encoder.getOutputBuffer(outIdx)
                            if (encoded != null) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    bufferInfo.size = 0
                                }
                                if (bufferInfo.size > 0 && muxerStarted && trackIndex >= 0) {
                                    encoded.position(bufferInfo.offset)
                                    encoded.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                                    bytesCounter.addAndGet(bufferInfo.size.toLong())
                                }
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            while (isActive && !stopRequested.get()) {
                val elapsedMs = System.currentTimeMillis() - startMs
                if (elapsedMs >= maxDurationMs) {
                    reachedLimitFlag.set(true)
                    break
                }

                val frameBitmap: Bitmap? = withContext(Dispatchers.Main) {
                    runCatching { captureBitmap() }.getOrNull()
                }

                if (frameBitmap != null) {
                    try {
                        val canvas = inputSurface.lockCanvas(null)
                        try {
                            canvas.drawBitmap(frameBitmap, null, destRect, null)
                        } finally {
                            inputSurface.unlockCanvasAndPost(canvas)
                        }
                    } finally {
                        frameBitmap.recycle()
                    }
                }

                drainEncoder(endOfStream = false)

                val currentBytes = bytesCounter.get()
                withContext(Dispatchers.Main) {
                    onStatus(elapsedMs, currentBytes)
                }

                delay(42L) // ~24 fps
            }

            drainEncoder(endOfStream = true)
        } finally {
            runCatching {
                if (muxerStarted) muxer?.stop()
            }
            runCatching { muxer?.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
        }
    }

    private fun openConfiguredAvcEncoder(format: MediaFormat): Pair<MediaCodec, Surface> {
        var lastError: Throwable? = null
        try {
            val defaultEnc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            try {
                defaultEnc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val surface = defaultEnc.createInputSurface()
                return defaultEnc to surface
            } catch (e: Exception) {
                lastError = e
                runCatching { defaultEnc.release() }
            }
        } catch (e: Exception) {
            lastError = e
        }

        val candidates = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { info ->
                info.isEncoder && info.supportedTypes.any {
                    it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)
                }
            }
        }.getOrDefault(emptyList())

        for (codecInfo in candidates) {
            val codec = runCatching { MediaCodec.createByCodecName(codecInfo.name) }.getOrNull() ?: continue
            try {
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val surface = codec.createInputSurface()
                return codec to surface
            } catch (e: Exception) {
                lastError = e
                runCatching { codec.release() }
            }
        }

        throw HardwareEncoderUnavailableException(
            message = "Aucun encodeur vidéo H.264 matériel ou logiciel compatible n'est disponible sur cet appareil" +
                (lastError?.localizedMessage?.let { " ($it)." } ?: "."),
            cause = lastError
        )
    }

    @SuppressLint("MissingPermission")
    private fun recordAudioTrackToMp4(targetAudioFile: File): Boolean {
        val sampleRate = 44_100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val audioRecord = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull() ?: return false

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { audioRecord.release() }
            return false
        }

        val audioFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            sampleRate,
            1
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 2)
        }

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var wroteSample = false

        try {
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            muxer = MediaMuxer(targetAudioFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            audioRecord.startRecording()

            val pcmBuffer = ByteArray(minBuf)
            val bufferInfo = MediaCodec.BufferInfo()
            var totalSamplesWritten = 0L

            fun drainAudio(endOfStream: Boolean) {
                val timeoutUs = if (endOfStream) 10_000L else 0L
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(encoder.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = encoder.getOutputBuffer(outIdx)
                            if (encoded != null) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    bufferInfo.size = 0
                                }
                                if (bufferInfo.size > 0 && muxerStarted && trackIndex >= 0) {
                                    encoded.position(bufferInfo.offset)
                                    encoded.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                                    wroteSample = true
                                }
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            while (!stopRequested.get() && running.get()) {
                val readBytes = audioRecord.read(pcmBuffer, 0, pcmBuffer.size)
                if (readBytes <= 0) continue

                val inIdx = encoder.dequeueInputBuffer(5_000L)
                if (inIdx >= 0) {
                    val inputBuf = encoder.getInputBuffer(inIdx)
                    if (inputBuf != null) {
                        inputBuf.clear()
                        val copyLen = minOf(readBytes, inputBuf.remaining())
                        inputBuf.put(pcmBuffer, 0, copyLen)
                        val ptsUs = (totalSamplesWritten * 1_000_000L) / sampleRate
                        totalSamplesWritten += copyLen / 2L
                        encoder.queueInputBuffer(inIdx, 0, copyLen, ptsUs, 0)
                    }
                }
                drainAudio(endOfStream = false)
            }

            val eosIdx = encoder.dequeueInputBuffer(10_000L)
            if (eosIdx >= 0) {
                val ptsUs = (totalSamplesWritten * 1_000_000L) / sampleRate
                encoder.queueInputBuffer(eosIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainAudio(endOfStream = true)
            return wroteSample
        } catch (e: Exception) {
            Log.w(FALLBACK_REC_TAG, "Fallback audio track unavailable; keeping video track", e)
            return false
        } finally {
            runCatching { audioRecord.stop() }
            runCatching { audioRecord.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
        }
    }

    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outFile: File): Boolean {
        val vExtractor = MediaExtractor()
        val aExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        return try {
            vExtractor.setDataSource(videoFile.absolutePath)
            aExtractor.setDataSource(audioFile.absolutePath)
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            var vSrc = -1
            var vDst = -1
            for (i in 0 until vExtractor.trackCount) {
                val fmt = vExtractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                    vSrc = i
                    vDst = muxer.addTrack(fmt)
                    vExtractor.selectTrack(i)
                    break
                }
            }
            var aSrc = -1
            var aDst = -1
            for (i in 0 until aExtractor.trackCount) {
                val fmt = aExtractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    aSrc = i
                    aDst = muxer.addTrack(fmt)
                    aExtractor.selectTrack(i)
                    break
                }
            }
            if (vSrc < 0) return false
            muxer.start()
            muxerStarted = true

            val buf = ByteBuffer.allocate(1024 * 1024)
            val info = MediaCodec.BufferInfo()

            fun copyTrack(extractor: MediaExtractor, dstTrack: Int) {
                while (true) {
                    buf.clear()
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) break
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buf, info)
                    extractor.advance()
                }
            }

            copyTrack(vExtractor, vDst)
            if (aSrc >= 0 && aDst >= 0) {
                copyTrack(aExtractor, aDst)
            }
            true
        } catch (e: Exception) {
            Log.w(FALLBACK_REC_TAG, "Unable to merge fallback audio track; keeping video-only MP4", e)
            false
        } finally {
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { vExtractor.release() }
            runCatching { aExtractor.release() }
        }
    }

    private suspend fun saveTempMp4ForTeleprompter(
        appContext: Context,
        tempFile: File,
        fileName: String
    ): Uri = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BlowUpStudio")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = appContext.contentResolver
            val mediaUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Impossible d'enregistrer la vidéo dans la galerie.")
            resolver.openOutputStream(mediaUri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Flux MediaStore indisponible.")
            val publish = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(mediaUri, publish, null, null)
            mediaUri
        } else {
            val moviesDir = appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: appContext.filesDir
            if (!moviesDir.exists()) moviesDir.mkdirs()
            val target = File(moviesDir, fileName)
            tempFile.inputStream().use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            }
            getShareableFileUri(appContext, target)
        }
    }

    companion object {
        fun computeAlignedEncoderSize(srcWidth: Int, srcHeight: Int, maxDim: Int = 720): Pair<Int, Int> {
            val safeW = srcWidth.coerceAtLeast(320)
            val safeH = srcHeight.coerceAtLeast(240)
            val scale = if (maxOf(safeW, safeH) > maxDim) {
                maxDim.toFloat() / maxOf(safeW, safeH).toFloat()
            } else {
                1f
            }
            val w = (((safeW * scale).roundToInt()) / 16) * 16
            val h = (((safeH * scale).roundToInt()) / 16) * 16
            return w.coerceAtLeast(320) to h.coerceAtLeast(240)
        }
    }
}
