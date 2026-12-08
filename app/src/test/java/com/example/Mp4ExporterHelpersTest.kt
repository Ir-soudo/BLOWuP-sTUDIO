package com.example

import android.media.MediaFormat
import androidx.camera.core.CameraSelector
import androidx.media3.common.MimeTypes
import com.example.core.FallbackMp4CameraRecorder
import com.example.core.Mp4ExportCodec
import com.example.core.Mp4ResolutionTarget
import com.example.core.SourceVideoInfo
import com.example.core.defaultMp4ExportFileName
import com.example.core.formatFileSizeMb
import com.example.core.shortCodecName
import com.example.ui.screens.CameraDeviceOption
import com.example.ui.screens.orderCameraCandidates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp4ExporterHelpersTest {

    @Test
    fun `shortCodecName maps common Android video and audio MIME types`() {
        assertEquals("H.264", shortCodecName(MediaFormat.MIMETYPE_VIDEO_AVC))
        assertEquals("H.265/HEVC", shortCodecName(MediaFormat.MIMETYPE_VIDEO_HEVC))
        assertEquals("VP9", shortCodecName(MediaFormat.MIMETYPE_VIDEO_VP9))
        assertEquals("AAC", shortCodecName(MediaFormat.MIMETYPE_AUDIO_AAC))
        assertEquals("Opus", shortCodecName(MediaFormat.MIMETYPE_AUDIO_OPUS))
        assertEquals("Inconnu", shortCodecName(null))
    }

    @Test
    fun `defaultMp4ExportFileName uses mp4 extension and prefix`() {
        val fileName = defaultMp4ExportFileName("BlowUp_Test")
        assertTrue(fileName.startsWith("BlowUp_Test_"))
        assertTrue(fileName.endsWith(".mp4"))
    }

    @Test
    fun `formatFileSizeMb formats zero small and large sizes cleanly`() {
        assertEquals("0 Mo", formatFileSizeMb(0L))
        assertEquals("2,5 Mo", formatFileSizeMb((2.5 * 1024 * 1024).toLong()))
        assertEquals("42 Mo", formatFileSizeMb(42L * 1024L * 1024L))
    }

    @Test
    fun `codec and resolution presets expose expected MIME types and heights`() {
        assertEquals(MimeTypes.VIDEO_H264, Mp4ExportCodec.H264_UNIVERSAL.videoMimeType)
        assertEquals(MimeTypes.VIDEO_H265, Mp4ExportCodec.HEVC_HIGH_EFFICIENCY.videoMimeType)
        assertNull(Mp4ExportCodec.FAST_REMUX_ORIGINAL.videoMimeType)

        assertNull(Mp4ResolutionTarget.ORIGINAL.targetHeightPx)
        assertEquals(1080, Mp4ResolutionTarget.FULL_HD_1080.targetHeightPx)
        assertEquals(720, Mp4ResolutionTarget.HD_720.targetHeightPx)
    }

    @Test
    fun `SourceVideoInfo codecSummary formats resolution video and audio codecs`() {
        val info = SourceVideoInfo(
            displayName = "clip.mp4",
            videoMime = MediaFormat.MIMETYPE_VIDEO_AVC,
            audioMime = MediaFormat.MIMETYPE_AUDIO_AAC,
            width = 1920,
            height = 1080,
            durationMs = 15_000L,
            bitrateBps = 8_000_000L,
            orientationDegrees = 0,
            isAndroidMp4Compatible = true
        )
        assertEquals("1920×1080 • H.264 / AAC", info.codecSummary())
    }

    @Test
    fun `FallbackMp4CameraRecorder aligns encoder dimensions to multiples of 16`() {
        val (w, h) = FallbackMp4CameraRecorder.computeAlignedEncoderSize(1080, 2340, maxDim = 720)
        assertEquals(0, w % 16)
        assertEquals(0, h % 16)
        assertTrue(w >= 320 && h >= 240)
        assertTrue(maxOf(w, h) <= 720)
    }

    @Test
    fun `orderCameraCandidates prioritizes preferred then front with profiles then remaining unique cameras`() {
        val backProfile = CameraDeviceOption("0", CameraSelector.LENS_FACING_BACK, "Back", null, false, false, true, 30)
        val frontNoProfile = CameraDeviceOption("1", CameraSelector.LENS_FACING_FRONT, "Front", null, false, false, false, 30)
        val extProfile = CameraDeviceOption("2", CameraSelector.LENS_FACING_EXTERNAL, "Ext", null, false, false, true, 30)

        val defaultOrder = orderCameraCandidates(listOf(frontNoProfile, backProfile, extProfile), preferredCameraId = null)
        assertEquals(listOf("0", "2", "1"), defaultOrder.map { it.cameraId })

        val preferredOrder = orderCameraCandidates(listOf(frontNoProfile, backProfile, extProfile), preferredCameraId = "1")
        assertEquals(listOf("1", "0", "2"), preferredOrder.map { it.cameraId })
    }

    @Test
    fun `classifyEncoderSupport detects hardware fallback and missing hardware encoder states`() {
        val fullHw = com.example.ui.screens.classifyEncoderSupport(
            hasCameraProfiles = true,
            avcEncoders = listOf("c2.qti.avc.encoder" to true, "c2.android.avc.encoder" to false),
            hasAacEncoder = true
        )
        assertTrue(fullHw.hasCameraEncoderProfiles)
        assertTrue(fullHw.hasMediaCodecAvcEncoder)
        assertTrue(fullHw.isHardwareAcceleratedAvc)
        assertEquals("c2.qti.avc.encoder", fullHw.avcEncoderName)
        assertNull(fullHw.diagnosticReason)

        val fallbackSw = com.example.ui.screens.classifyEncoderSupport(
            hasCameraProfiles = false,
            avcEncoders = listOf("c2.android.avc.encoder" to false),
            hasAacEncoder = true
        )
        assertTrue(!fallbackSw.hasCameraEncoderProfiles)
        assertTrue(fallbackSw.hasMediaCodecAvcEncoder)
        assertTrue(!fallbackSw.isHardwareAcceleratedAvc)
        assertTrue(fallbackSw.diagnosticReason != null)

        val noSupport = com.example.ui.screens.classifyEncoderSupport(
            hasCameraProfiles = false,
            avcEncoders = emptyList(),
            hasAacEncoder = false
        )
        assertTrue(!noSupport.hasCameraEncoderProfiles)
        assertTrue(!noSupport.hasMediaCodecAvcEncoder)
        assertNull(noSupport.avcEncoderName)
        assertTrue(noSupport.diagnosticReason?.contains("MediaCodec") == true)
    }

    @Test
    fun `chooseOptimalMediaRecorderDimensions selects 16by9 size within preset cap`() {
        val sizes = listOf(
            com.example.ui.screens.VideoDimension(640, 480),
            com.example.ui.screens.VideoDimension(1280, 720),
            com.example.ui.screens.VideoDimension(1920, 1080),
            com.example.ui.screens.VideoDimension(3840, 2160)
        )
        assertEquals(
            com.example.ui.screens.VideoDimension(1280, 720),
            com.example.ui.screens.chooseOptimalMediaRecorderDimensions(sizes, com.example.data.model.CameraQualityPreset.HD_720)
        )
        assertEquals(
            com.example.ui.screens.VideoDimension(1920, 1080),
            com.example.ui.screens.chooseOptimalMediaRecorderDimensions(sizes, com.example.data.model.CameraQualityPreset.FHD_1080)
        )
        assertEquals(
            com.example.ui.screens.VideoDimension(1920, 1080),
            com.example.ui.screens.chooseOptimalMediaRecorderDimensions(sizes, com.example.data.model.CameraQualityPreset.AUTO_MAX)
        )
        assertEquals(
            com.example.ui.screens.VideoDimension(3840, 2160),
            com.example.ui.screens.chooseOptimalMediaRecorderDimensions(sizes, com.example.data.model.CameraQualityPreset.UHD_4K)
        )
        assertEquals(
            com.example.ui.screens.VideoDimension(1280, 720),
            com.example.ui.screens.chooseOptimalMediaRecorderDimensions(emptyList(), com.example.data.model.CameraQualityPreset.AUTO_MAX)
        )
    }

    @Test
    fun `computeMediaRecorderOrientationHint handles front and back sensor rotations`() {
        assertEquals(90, com.example.ui.screens.computeMediaRecorderOrientationHint(90, 0))
        assertEquals(0, com.example.ui.screens.computeMediaRecorderOrientationHint(90, 90))
        assertEquals(270, com.example.ui.screens.computeMediaRecorderOrientationHint(90, 180))
        assertEquals(180, com.example.ui.screens.computeMediaRecorderOrientationHint(90, 270))

        assertEquals(270, com.example.ui.screens.computeMediaRecorderOrientationHint(270, 0))
        assertEquals(180, com.example.ui.screens.computeMediaRecorderOrientationHint(270, 90))
        assertEquals(90, com.example.ui.screens.computeMediaRecorderOrientationHint(270, 180))
        assertEquals(0, com.example.ui.screens.computeMediaRecorderOrientationHint(270, 270))
    }
}

