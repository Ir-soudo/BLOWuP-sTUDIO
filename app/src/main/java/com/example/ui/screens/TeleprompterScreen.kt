package com.example.ui.screens

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.FallbackMp4CameraRecorder
import com.example.core.ensureShareableUri
import com.example.core.openVideoInPlayer
import com.example.data.model.CameraQualityPreset
import com.example.data.model.ViralScript
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioBadge
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralCoral
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "TeleprompterScreen"
private val RECORD_DURATION_LIMITS_SEC = listOf(60, 180, 300, 600) // Jusqu'à 10 minutes (600s)

@Composable
fun TeleprompterScreen(
    prompterTitle: String,
    prompterText: String,
    scriptsState: UiState<List<ViralScript>>,
    onUpdateCustomText: (String, String) -> Unit,
    onSelectScript: (ViralScript) -> Unit,
    onVideoSaved: (Uri, Long) -> Unit,
    onGoToPublish: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    fun checkPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var hasCameraPermission by remember {
        mutableStateOf(checkPermission(Manifest.permission.CAMERA))
    }
    var hasAudioPermission by remember {
        mutableStateOf(checkPermission(Manifest.permission.RECORD_AUDIO))
    }
    var hasRequestedPermissions by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = checkPermission(Manifest.permission.CAMERA)
                hasAudioPermission = checkPermission(Manifest.permission.RECORD_AUDIO)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasRequestedPermissions = true
        hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
            checkPermission(Manifest.permission.CAMERA)
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            checkPermission(Manifest.permission.RECORD_AUDIO)
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    if (!hasCameraPermission) {
        PermissionRequestPane(
            showSettingsButton = hasRequestedPermissions,
            onRequestPermissions = {
                hasRequestedPermissions = true
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
            },
            onOpenSettings = ::openAppSettings
        )
        return
    }

    var availableCameras by remember { mutableStateOf<List<CameraDeviceOption>>(emptyList()) }
    var selectedCameraId by rememberSaveable { mutableStateOf<String?>(null) }
    var qualityPreset by rememberSaveable { mutableStateOf(CameraQualityPreset.AUTO_MAX) }
    var maxRecordDurationSec by rememberSaveable { mutableIntStateOf(600) } // 10 min par défaut
    var cameraRetryNonce by remember { mutableIntStateOf(0) }

    var isStreamReady by remember { mutableStateOf(false) }
    var useCamera2Fallback by remember { mutableStateOf(false) }
    var cam2SupportsMediaRecorder by remember { mutableStateOf(false) }
    var cameraErrorMessage by remember { mutableStateOf<String?>(null) }
    var dismissCameraErrorOverlay by remember { mutableStateOf(false) }
    var telemetry by remember { mutableStateOf<CameraTelemetry?>(null) }

    var isRecording by remember { mutableStateOf(false) }
    var activeCam2Recording by remember { mutableStateOf(false) }
    var countdownValue by remember { mutableIntStateOf(0) }
    var recordedDurationMs by remember { mutableLongStateOf(0L) }
    var recordedBytes by remember { mutableLongStateOf(0L) }
    var lastRecordedUri by remember { mutableStateOf<Uri?>(null) }

    var isScrolling by remember { mutableStateOf(false) }
    var scrollSpeed by remember { mutableFloatStateOf(1.6f) }
    var fontSizeSp by remember { mutableFloatStateOf(22f) }
    var overlayAlpha by remember { mutableFloatStateOf(0.62f) }
    var mirrorText by remember { mutableStateOf(false) }
    var showTunePanel by remember { mutableStateOf(false) }
    var showCameraSettingsDialog by remember { mutableStateOf(false) }
    var showScriptPicker by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showNoAudioConfirmDialog by remember { mutableStateOf(false) }
    var recordingErrorDialogMessage by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var boundUseCases by remember { mutableStateOf<List<UseCase>>(emptyList()) }
    var camera2SessionRef by remember { mutableStateOf<Camera2DirectSession?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var activeFallbackRecorder by remember { mutableStateOf<FallbackMp4CameraRecorder?>(null) }

    // TextureView (COMPATIBLE) évite les artefacts graphiques SurfaceView sous Compose et permet l'enregistrement de secours
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val fallbackTextureView = remember(context) { TextureView(context) }

    // Observe l'état réel de streaming vidéo avant de déclarer l'aperçu prêt
    DisposableEffect(previewView, lifecycleOwner) {
        val observer = Observer<PreviewView.StreamState> { streamState ->
            if (!useCamera2Fallback) {
                isStreamReady = streamState == PreviewView.StreamState.STREAMING
            }
        }
        isStreamReady = previewView.previewStreamState.value == PreviewView.StreamState.STREAMING
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose {
            previewView.previewStreamState.removeObserver(observer)
        }
    }

    // Initialisation & repli multi-niveaux (CameraX VideoCapture -> Camera2 + MediaRecorder -> CameraX/Camera2 + MP4 secours)
    LaunchedEffect(selectedCameraId, qualityPreset, cameraRetryNonce) {
        cameraErrorMessage = null
        dismissCameraErrorOverlay = false
        isStreamReady = false
        useCamera2Fallback = false
        cam2SupportsMediaRecorder = false
        videoCapture = null

        try {
            if (isRecording) {
                runCatching { activeRecording?.stop() }
                if (activeCam2Recording) {
                    runCatching { camera2SessionRef?.stopMediaRecorderRecording() }
                    activeCam2Recording = false
                }
                runCatching { activeFallbackRecorder?.stop() }
            }
            runCatching { camera2SessionRef?.close() }
            camera2SessionRef = null

            var lastFailure: Throwable? = null
            var boundViaCameraX = false
            var boundViaCamera2 = false

            suspend fun openCamera2Candidate(cam: CameraDeviceOption, requireMediaRecorder: Boolean): Boolean {
                val mrSupported = hasCamera2MediaRecorderSupport(context, cam.cameraId)
                if (requireMediaRecorder && !mrSupported) return false

                runCatching { cameraProviderRef?.unbindAll() }
                boundUseCases = emptyList()
                videoCapture = null
                useCamera2Fallback = true
                delay(80L) // Laisse AndroidView monter fallbackTextureView

                val mrSize = if (mrSupported) {
                    queryOptimalMediaRecorderSize(context, cam.cameraId, qualityPreset)
                } else {
                    null
                }
                val cam2HwSupport = inspectHardwareVideoSupport(null)
                val cam2CanRecord = mrSupported || cam2HwSupport.hasMediaCodecAvcEncoder
                val cam2CodecLabel = when {
                    mrSupported -> "MP4 Matériel Camera2 (H.264/AAC)"
                    cam2CanRecord && cam2HwSupport.isHardwareAcceleratedAvc -> "MP4 Secours (Camera2 + H.264)"
                    cam2CanRecord -> "MP4 Secours (Camera2 + logiciel)"
                    else -> "Aperçu seul (aucun encodeur)"
                }
                val cam2HwError = if (cam2CanRecord) {
                    null
                } else {
                    "Enregistrement impossible : CameraProvider a échoué et aucun encodeur vidéo H.264 (MediaCodec) n'est disponible sur cet appareil."
                }

                val session = Camera2DirectSession(context)
                camera2SessionRef = session
                val openRes = session.open(cam.cameraId, fallbackTextureView) { previewSize ->
                    val displayW = mrSize?.width ?: previewSize.width
                    val displayH = mrSize?.height ?: previewSize.height
                    val cappedBelow8k = (qualityPreset == CameraQualityPreset.ULTRA_8K || qualityPreset == CameraQualityPreset.AUTO_MAX) &&
                        displayW < 7680 && displayH < 7680
                    val capNotice = when {
                        !cam2CanRecord -> "Aucun encodeur vidéo supporté — mode aperçu seul"
                        mrSupported && qualityPreset == CameraQualityPreset.ULTRA_8K && cappedBelow8k ->
                            "Mode matériel Camera2 (${displayW}×${displayH} — 8K indisponible ici)"
                        mrSupported -> "Enregistrement matériel Camera2 actif (${displayW}×${displayH})"
                        else -> "Mode compatibilité Camera2 actif"
                    }
                    isStreamReady = true
                    telemetry = CameraTelemetry(
                        activeCameraLabel = cam.label.substringBefore(" ("),
                        width = displayW,
                        height = displayH,
                        fps = if (mrSupported) 30 else cam.maxFps.coerceAtMost(60),
                        codecLabel = cam2CodecLabel,
                        isCappedBelow8k = cappedBelow8k,
                        canRecordVideo = cam2CanRecord,
                        capNotice = capNotice,
                        hardwareErrorReason = cam2HwError
                    )
                }

                if (openRes.isSuccess) {
                    val previewSize = openRes.getOrThrow()
                    val displayW = mrSize?.width ?: previewSize.width
                    val displayH = mrSize?.height ?: previewSize.height
                    val cappedBelow8k = (qualityPreset == CameraQualityPreset.ULTRA_8K || qualityPreset == CameraQualityPreset.AUTO_MAX) &&
                        displayW < 7680 && displayH < 7680
                    val capNotice = when {
                        !cam2CanRecord -> "Aucun encodeur vidéo supporté — mode aperçu seul"
                        mrSupported && qualityPreset == CameraQualityPreset.ULTRA_8K && cappedBelow8k ->
                            "Mode matériel Camera2 (${displayW}×${displayH} — 8K indisponible ici)"
                        mrSupported -> "Enregistrement matériel Camera2 actif (${displayW}×${displayH})"
                        else -> "Mode compatibilité Camera2 actif"
                    }
                    cam2SupportsMediaRecorder = mrSupported
                    if (selectedCameraId != cam.cameraId) {
                        selectedCameraId = cam.cameraId
                    }
                    isStreamReady = true
                    telemetry = CameraTelemetry(
                        activeCameraLabel = cam.label.substringBefore(" ("),
                        width = displayW,
                        height = displayH,
                        fps = if (mrSupported) 30 else cam.maxFps.coerceAtMost(60),
                        codecLabel = cam2CodecLabel,
                        isCappedBelow8k = cappedBelow8k,
                        canRecordVideo = cam2CanRecord,
                        capNotice = capNotice,
                        hardwareErrorReason = cam2HwError
                    )
                    return true
                } else {
                    lastFailure = openRes.exceptionOrNull()
                    session.close()
                    camera2SessionRef = null
                    useCamera2Fallback = false
                    cam2SupportsMediaRecorder = false
                    return false
                }
            }

            // Étape 1 : Tentative CameraX (avec 1 retry transitoire si le fournisseur/HAL est occupé)
            val provider: ProcessCameraProvider? = try {
                awaitCameraProvider(context)
            } catch (e: CancellationException) {
                throw e
            } catch (firstErr: Exception) {
                Log.w(TAG, "First ProcessCameraProvider attempt failed; retrying once", firstErr)
                delay(320L)
                try {
                    awaitCameraProvider(context)
                } catch (e: CancellationException) {
                    throw e
                } catch (secondErr: Exception) {
                    lastFailure = secondErr
                    null
                }
            }

            if (provider != null) {
                cameraProviderRef = provider
                val discovered = runCatching { enumerateCameraDevices(provider) }
                    .onFailure { lastFailure = it }
                    .getOrDefault(emptyList())
                if (discovered.isNotEmpty()) {
                    availableCameras = discovered
                }
                val candidates = orderCameraCandidates(discovered, selectedCameraId)

                fun freshPreview(use16by9Selector: Boolean): Preview {
                    val builder = Preview.Builder()
                    if (use16by9Selector) {
                        builder.setResolutionSelector(
                            ResolutionSelector.Builder()
                                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                                .build()
                        )
                    }
                    return builder.build().also { it.surfaceProvider = previewView.surfaceProvider }
                }

                fun bindCameraXCandidate(cam: CameraDeviceOption, includePreviewOnlyFallback: Boolean): Boolean {
                    val selector = buildCameraSelectorForId(cam.cameraId)
                    var fallbackNotice: String? = null
                    var videoCaptureBindError: String? = null
                    var boundPreview: Preview? = null
                    var boundCapture: VideoCapture<Recorder>? = null

                    val videoAttempts = listOf<() -> Pair<Preview, VideoCapture<Recorder>?>>(
                        {
                            val p = freshPreview(use16by9Selector = true)
                            val rb = Recorder.Builder()
                                .setQualitySelector(buildQualitySelectorForPreset(qualityPreset))
                            qualityPreset.targetBitrateBps?.let { bitrate ->
                                rb.setTargetVideoEncodingBitRate(bitrate)
                            }
                            val c = VideoCapture.withOutput(rb.build())
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, p, c)
                            p to c
                        },
                        {
                            val p = freshPreview(use16by9Selector = true)
                            val c = VideoCapture.withOutput(
                                Recorder.Builder()
                                    .setQualitySelector(
                                        QualitySelector.fromOrderedList(
                                            listOf(Quality.HIGHEST, Quality.FHD, Quality.HD, Quality.SD, Quality.LOWEST),
                                            FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST)
                                        )
                                    )
                                    .build()
                            )
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, p, c)
                            if (qualityPreset != CameraQualityPreset.AUTO_MAX) {
                                fallbackNotice = "Contrainte ${qualityPreset.label} ajustée automatiquement sur ce capteur."
                            }
                            p to c
                        },
                        {
                            // Repli pour appareils LEGACY/LIMITED où Preview 16:9 + VideoCapture FHD échoue
                            val p = freshPreview(use16by9Selector = false)
                            val c = VideoCapture.withOutput(
                                Recorder.Builder()
                                    .setQualitySelector(
                                        QualitySelector.fromOrderedList(
                                            listOf(Quality.HD, Quality.SD, Quality.LOWEST),
                                            FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST)
                                        )
                                    )
                                    .build()
                            )
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, p, c)
                            fallbackNotice = "Qualité vidéo adaptée au profil matériel du capteur."
                            p to c
                        }
                    )

                    val previewOnlyAttempts = listOf<() -> Pair<Preview, VideoCapture<Recorder>?>>(
                        {
                            val p = freshPreview(use16by9Selector = true)
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, p)
                            p to null
                        },
                        {
                            val p = freshPreview(use16by9Selector = false)
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, p)
                            p to null
                        }
                    )

                    val attemptsToRun = if (includePreviewOnlyFallback) {
                        videoAttempts + previewOnlyAttempts
                    } else {
                        videoAttempts
                    }

                    for ((idx, attempt) in attemptsToRun.withIndex()) {
                        val isVideoAttempt = idx < videoAttempts.size
                        val res = runCatching { attempt() }
                        if (res.isSuccess) {
                            val (p, c) = res.getOrThrow()
                            boundPreview = p
                            boundCapture = c
                            break
                        } else {
                            val err = res.exceptionOrNull()
                            lastFailure = err
                            if (isVideoAttempt && videoCaptureBindError == null) {
                                videoCaptureBindError = err?.localizedMessage?.take(120)
                                    ?: err?.javaClass?.simpleName
                            }
                        }
                    }

                    val activePreview = boundPreview ?: return false
                    boundUseCases = listOfNotNull(activePreview, boundCapture)
                    videoCapture = boundCapture
                    cam2SupportsMediaRecorder = false
                    if (selectedCameraId != cam.cameraId) {
                        selectedCameraId = cam.cameraId
                    }

                    val matchedInfo = findCameraInfoById(provider, cam.cameraId)
                    val hwSupport = inspectHardwareVideoSupport(matchedInfo)
                    val canRecord = boundCapture != null || hwSupport.hasMediaCodecAvcEncoder

                    val negotiatedSize = boundCapture?.resolutionInfo?.resolution
                        ?: activePreview.resolutionInfo?.resolution
                        ?: cam.maxResolution
                    val width = negotiatedSize?.width ?: 1280
                    val height = negotiatedSize?.height ?: 720
                    val cappedBelow8k = (qualityPreset == CameraQualityPreset.ULTRA_8K || qualityPreset == CameraQualityPreset.AUTO_MAX) &&
                        width < 7680 && height < 7680

                    val codecLabel = when {
                        boundCapture != null -> "MP4 Matériel (H.264/AAC)"
                        hwSupport.hasMediaCodecAvcEncoder && hwSupport.isHardwareAcceleratedAvc ->
                            "MP4 Secours (H.264 matériel)"
                        hwSupport.hasMediaCodecAvcEncoder ->
                            "MP4 Secours (H.264 logiciel)"
                        else -> "Aperçu seul (aucun encodeur)"
                    }

                    val hardwareErrorReason = if (!canRecord) {
                        val causeDetail = videoCaptureBindError
                            ?: hwSupport.diagnosticReason
                            ?: "aucun profil matériel"
                        "Enregistrement impossible : CameraProvider n'expose aucun profil vidéo ($causeDetail) et aucun encodeur H.264 (MediaCodec) n'est présent sur cet appareil."
                    } else {
                        null
                    }

                    val capMessage = when {
                        !canRecord -> "Aucun encodeur vidéo supporté — mode aperçu seul"
                        boundCapture == null ->
                            "Encodeur CameraProvider indisponible — mode MP4 de secours actif"
                        fallbackNotice != null -> fallbackNotice
                        qualityPreset == CameraQualityPreset.ULTRA_8K && cappedBelow8k ->
                            "Capteur/encodeur plafonné à ${width}×${height} (8K indisponible ici)"
                        else -> null
                    }
                    telemetry = CameraTelemetry(
                        activeCameraLabel = cam.label.substringBefore(" ("),
                        width = width,
                        height = height,
                        fps = cam.maxFps.coerceAtMost(60),
                        codecLabel = codecLabel,
                        isCappedBelow8k = cappedBelow8k,
                        canRecordVideo = canRecord,
                        capNotice = capMessage,
                        hardwareErrorReason = hardwareErrorReason
                    )
                    return true
                }

                for (cam in candidates) {
                    // Niveau 1 : CameraX Preview + VideoCapture
                    if (bindCameraXCandidate(cam, includePreviewOnlyFallback = false)) {
                        boundViaCameraX = true
                        break
                    }
                    if (lastFailure?.message?.contains("busy", ignoreCase = true) == true ||
                        lastFailure?.message?.contains("in use", ignoreCase = true) == true
                    ) {
                        delay(380L)
                        if (bindCameraXCandidate(cam, includePreviewOnlyFallback = false)) {
                            boundViaCameraX = true
                            break
                        }
                    }

                    // Niveau 2 : Camera2 + MediaRecorder matériel direct si CameraX VideoCapture a échoué
                    if (openCamera2Candidate(cam, requireMediaRecorder = true)) {
                        boundViaCamera2 = true
                        break
                    }

                    // Niveau 3 : CameraX Preview-only + FallbackMp4CameraRecorder en dernier recours
                    if (bindCameraXCandidate(cam, includePreviewOnlyFallback = true)) {
                        boundViaCameraX = true
                        break
                    }
                }
            }

            if (boundViaCamera2) {
                return@LaunchedEffect
            }

            if (boundViaCameraX) {
                // Débloque l'overlay si le HAL virtuel diffuse déjà sans émettre StreamState.STREAMING rapidement
                delay(2200L)
                if (!useCamera2Fallback && cameraErrorMessage == null && !isStreamReady) {
                    isStreamReady = true
                }
                return@LaunchedEffect
            }

            // Étape 2 : Repli Camera2 direct sur TextureView (contourne CameraValidator / CameraX sur émulateur)
            runCatching { cameraProviderRef?.unbindAll() }
            boundUseCases = emptyList()
            val cam2Devices = enumerateCamerasViaCameraManager(context)
            if (cam2Devices.isNotEmpty()) {
                availableCameras = cam2Devices
                val cam2Candidates = orderCameraCandidates(cam2Devices, selectedCameraId)
                for (cam in cam2Candidates) {
                    if (openCamera2Candidate(cam, requireMediaRecorder = false)) {
                        return@LaunchedEffect
                    }
                }
                useCamera2Fallback = false
            }

            // Étape 3 : Diagnostic exact si aucune caméra matérielle/virtuelle n'est disponible
            val cause = lastFailure?.localizedMessage?.take(140)
            cameraErrorMessage = if (cam2Devices.isEmpty()) {
                "Aucune caméra matérielle ou virtuelle n'est exposée par ce système Android (0 capteur détecté). Tu peux tout de même utiliser le prompteur en mode texte."
            } else if (cause?.contains("busy", ignoreCase = true) == true ||
                cause?.contains("in use", ignoreCase = true) == true
            ) {
                "La caméra est déjà utilisée par une autre application. Ferme l'autre app puis réessaie."
            } else {
                "Impossible d'ouvrir la caméra${if (!cause.isNullOrBlank()) " ($cause)" else "."}"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Camera initialization failed", e)
            cameraErrorMessage = "Impossible d'ouvrir la caméra (${e.localizedMessage ?: "erreur matérielle"})."
        }
    }

    // Libération propre de l'enregistrement et des pistes caméra à la fermeture de l'écran
    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
            runCatching { activeFallbackRecorder?.release() }
            runCatching { camera2SessionRef?.close() }
            runCatching {
                val cases = boundUseCases
                if (cases.isNotEmpty()) {
                    cameraProviderRef?.unbind(*cases.toTypedArray())
                } else {
                    cameraProviderRef?.unbindAll()
                }
            }
        }
    }

    LaunchedEffect(isScrolling, scrollSpeed) {
        while (isScrolling) {
            scrollState.scrollBy(scrollSpeed * 1.4f)
            delay(16L)
        }
    }

    fun startFallbackBitmapRecorder() {
        isScrolling = true
        isRecording = true
        recordedDurationMs = 0L
        recordedBytes = 0L
        val recorder = FallbackMp4CameraRecorder(
            context = context,
            sourceWidthProvider = { if (useCamera2Fallback) fallbackTextureView.width else previewView.width },
            sourceHeightProvider = { if (useCamera2Fallback) fallbackTextureView.height else previewView.height },
            captureBitmap = { if (useCamera2Fallback) fallbackTextureView.bitmap else previewView.bitmap },
            recordAudio = hasAudioPermission,
            maxDurationSec = maxRecordDurationSec,
            onStatus = { durMs, bytes ->
                recordedDurationMs = durMs
                recordedBytes = bytes
            },
            onFinished = { result, reachedLimit ->
                isRecording = false
                isScrolling = false
                activeFallbackRecorder = null
                result.onSuccess { savedUri ->
                    lastRecordedUri = savedUri
                    onVideoSaved(savedUri, recordedDurationMs)
                    if (reachedLimit) {
                        onNotify("Limite de ${maxRecordDurationSec / 60} min atteinte : vidéo sauvegardée !")
                    }
                }.onFailure { err ->
                    val detail = err.localizedMessage
                        ?: "Aucun encodeur vidéo matériel ou compatible n'est disponible sur cet appareil."
                    recordingErrorDialogMessage = detail
                    onNotify("Erreur d'enregistrement vidéo : $detail")
                }
            }
        )
        activeFallbackRecorder = recorder
        recorder.start()
    }

    fun startActualRecording() {
        val capture = videoCapture
        if (capture == null) {
            val cam2Session = camera2SessionRef
            if (useCamera2Fallback && cam2SupportsMediaRecorder && cam2Session != null) {
                isScrolling = true
                isRecording = true
                activeCam2Recording = true
                recordedDurationMs = 0L
                recordedBytes = 0L

                scope.launch {
                    val startRes = cam2Session.startMediaRecorderRecording(
                        qualityPreset = qualityPreset,
                        recordAudio = hasAudioPermission,
                        maxDurationSec = maxRecordDurationSec,
                        displayRotationDegrees = queryDisplayRotationDegrees(context),
                        onStatus = { durMs, bytes ->
                            recordedDurationMs = durMs
                            recordedBytes = bytes
                        },
                        onFinished = { result, reachedLimit ->
                            isRecording = false
                            isScrolling = false
                            activeCam2Recording = false
                            result.onSuccess { savedUri ->
                                lastRecordedUri = savedUri
                                onVideoSaved(savedUri, recordedDurationMs)
                                if (reachedLimit) {
                                    onNotify("Limite de ${maxRecordDurationSec / 60} min atteinte : vidéo sauvegardée !")
                                }
                            }.onFailure { err ->
                                val detail = err.localizedMessage
                                    ?: "L'encodeur matériel Camera2 a interrompu l'enregistrement."
                                recordingErrorDialogMessage = detail
                                onNotify("Erreur d'enregistrement vidéo : $detail")
                            }
                        }
                    )

                    if (startRes.isSuccess) {
                        val activeSize = startRes.getOrThrow()
                        telemetry = telemetry?.copy(
                            width = activeSize.width,
                            height = activeSize.height,
                            fps = 30
                        )
                    } else {
                        activeCam2Recording = false
                        cam2SupportsMediaRecorder = false
                        val hwSupport = inspectHardwareVideoSupport(null)
                        if (hwSupport.hasMediaCodecAvcEncoder) {
                            Log.w(TAG, "Camera2 MediaRecorder start failed; falling back to Tier 3 recorder", startRes.exceptionOrNull())
                            startFallbackBitmapRecorder()
                        } else {
                            isRecording = false
                            isScrolling = false
                            val detail = startRes.exceptionOrNull()?.localizedMessage
                                ?: "Aucun encodeur vidéo matériel ou compatible n'est disponible sur cet appareil."
                            recordingErrorDialogMessage = detail
                            onNotify("Erreur d'enregistrement vidéo : $detail")
                        }
                    }
                }
                return
            }

            startFallbackBitmapRecorder()
            return
        }

        val fileName = "BlowUp_${System.currentTimeMillis()}.mp4"
        var pending = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BlowUpStudio")
            }
            val mediaStoreOptions = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )
                .setContentValues(contentValues)
                .setDurationLimitMillis(maxRecordDurationSec * 1000L)
                .build()
            capture.output.prepareRecording(context, mediaStoreOptions)
        } else {
            val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            if (!moviesDir.exists()) moviesDir.mkdirs()
            val outputFile = File(moviesDir, fileName)
            val fileOptions = FileOutputOptions.Builder(outputFile)
                .setDurationLimitMillis(maxRecordDurationSec * 1000L)
                .build()
            capture.output.prepareRecording(context, fileOptions)
        }
        if (hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }

        isScrolling = true
        isRecording = true
        recordedDurationMs = 0L
        recordedBytes = 0L

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Status -> {
                    recordedDurationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                    recordedBytes = event.recordingStats.numBytesRecorded
                }
                is VideoRecordEvent.Finalize -> {
                    isRecording = false
                    isScrolling = false
                    activeRecording = null
                    val reachedLimit = event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                    if (!event.hasError() || reachedLimit) {
                        val savedUri = ensureShareableUri(context, event.outputResults.outputUri)
                        lastRecordedUri = savedUri
                        onVideoSaved(savedUri, recordedDurationMs)
                        if (reachedLimit) {
                            onNotify("Limite de ${maxRecordDurationSec / 60} min atteinte : vidéo sauvegardée !")
                        }
                    } else {
                        Log.e(TAG, "Video recording error: ${event.error}", event.cause)
                        recordingErrorDialogMessage =
                            "L'encodeur vidéo matériel a interrompu l'enregistrement (code ${event.error}). Essaie une résolution inférieure (720p) ou un autre capteur."
                        onNotify("Erreur d'enregistrement vidéo (${event.error}).")
                    }
                }
            }
        }
    }

    fun launchCountdownAndRecord() {
        scope.launch {
            for (c in 3 downTo 1) {
                countdownValue = c
                delay(850L)
            }
            countdownValue = 0
            scrollState.scrollTo(0)
            startActualRecording()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        if (useCamera2Fallback) {
            AndroidView(
                factory = { fallbackTextureView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Overlay propre pendant l'initialisation ou en cas d'erreur caméra (avec mode prompteur seul si 0 caméra)
        if (cameraErrorMessage != null && !dismissCameraErrorOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian.copy(alpha = 0.92f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, ViralCoral.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = ViralCoral,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Accès caméra interrompu",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = cameraErrorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        GradientActionButton(
                            text = "Réessayer la caméra",
                            icon = Icons.Rounded.Refresh,
                            onClick = { cameraRetryNonce++ }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = ::openAppSettings,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Paramètres", maxLines = 1)
                            }
                            TextButton(
                                onClick = { dismissCameraErrorOverlay = true },
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text("Prompteur seul", color = BlowPink, maxLines = 1)
                            }
                        }
                    }
                }
            }
        } else if (cameraErrorMessage == null && !isStreamReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = BlowPink)
                    Text(
                        text = "Synchronisation du flux vidéo...",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        // Top controls bar + real resolution/FPS telemetry
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showScriptPicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = "Choisir un script",
                            tint = BlowPink,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = prompterTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isRecording) {
                    val limitMs = maxRecordDurationSec * 1000L
                    val mbRecorded = recordedBytes / (1024f * 1024f)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ViralCoral.copy(alpha = 0.92f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "REC ${formatDuration(recordedDurationMs)} / ${formatDuration(limitMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = String.format("%.1f Mo", mbRecorded),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallGlassIconButton(
                            icon = Icons.Rounded.Hd,
                            contentDescription = "Caméra & Qualité 4K/8K",
                            onClick = { showCameraSettingsDialog = true }
                        )
                        SmallGlassIconButton(
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Éditer le texte",
                            onClick = { showEditDialog = true }
                        )
                        SmallGlassIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "Réglages prompteur",
                            onClick = { showTunePanel = !showTunePanel }
                        )
                        SmallGlassIconButton(
                            icon = Icons.Rounded.Cameraswitch,
                            contentDescription = "Changer de caméra",
                            onClick = {
                                if (availableCameras.size > 1) {
                                    val idx = availableCameras.indexOfFirst { it.cameraId == selectedCameraId }
                                    val next = availableCameras[(idx + 1) % availableCameras.size]
                                    selectedCameraId = next.cameraId
                                } else {
                                    onNotify("Une seule caméra détectée sur cet appareil.")
                                }
                            }
                        )
                    }
                }
            }

            // Real-time stream telemetry bar
            val info = telemetry
            if (info != null) {
                val hasHwWarning = !info.canRecordVideo || !info.hardwareErrorReason.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(
                        1.dp,
                        if (hasHwWarning) ViralCoral.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isRecording) {
                            if (!info.hardwareErrorReason.isNullOrBlank()) {
                                recordingErrorDialogMessage = info.hardwareErrorReason
                            } else {
                                showCameraSettingsDialog = true
                            }
                        }
                        .testTag("camera_telemetry_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${info.activeCameraLabel} • ${info.width}×${info.height} @ ${info.fps} fps",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isStreamReady) ViralEmerald else ViralAmber
                            )
                            Text(
                                text = "Max ${maxRecordDurationSec / 60} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = BlowPink
                            )
                        }
                        Text(
                            text = info.capNotice ?: info.codecLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                !info.canRecordVideo -> ViralCoral
                                !info.capNotice.isNullOrBlank() -> ViralAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (isRecording) {
                            val progress = (recordedDurationMs.toFloat() / (maxRecordDurationSec * 1000f)).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                color = ViralCoral,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }

            if (!hasAudioPermission) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ViralAmber.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, ViralAmber.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isRecording) {
                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        }
                        .testTag("mic_permission_warning_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MicOff,
                            contentDescription = "Micro désactivé",
                            tint = ViralAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Micro refusé : la vidéo sera filmée sans son. Appuie ici pour l'autoriser.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ViralAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Teleprompter glass box positioned below telemetry bar
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = overlayAlpha),
            border = BorderStroke(1.dp, BlowPink.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 114.dp)
                .heightIn(min = 155.dp, max = 235.dp)
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Text(
                    text = prompterText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.38f).sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .graphicsLayer {
                            scaleX = if (mirrorText) -1f else 1f
                        }
                )
            }
        }

        if (countdownValue > 0) {
            Surface(
                shape = CircleShape,
                color = BlowPink.copy(alpha = 0.92f),
                modifier = Modifier
                    .size(96.dp)
                    .align(Alignment.Center)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$countdownValue",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color(0xFF1B0617)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showTunePanel) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = StudioSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, StudioOutline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Vitesse défilement : ${String.format("%.1fx", scrollSpeed)}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = scrollSpeed,
                            onValueChange = { scrollSpeed = it },
                            valueRange = 0.5f..4.0f,
                            colors = SliderDefaults.colors(thumbColor = BlowPink, activeTrackColor = BlowPink)
                        )
                        Text(
                            text = "Taille texte : ${fontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = fontSizeSp,
                            onValueChange = { fontSizeSp = it },
                            valueRange = 16f..34f,
                            colors = SliderDefaults.colors(thumbColor = BlowViolet, activeTrackColor = BlowViolet)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Opacité fond : ${(overlayAlpha * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium
                            )
                            TextButton(onClick = { mirrorText = !mirrorText }) {
                                Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (mirrorText) "Miroir ON" else "Miroir OFF")
                            }
                        }
                        Slider(
                            value = overlayAlpha,
                            onValueChange = { overlayAlpha = it },
                            valueRange = 0.2f..0.9f
                        )
                    }
                }
            }

            if (lastRecordedUri != null && !isRecording) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioSurface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioBadge(text = "Prise OK", accent = ViralEmerald)
                        OutlinedButton(
                            onClick = { lastRecordedUri?.let { openVideoInPlayer(context, it) } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Voir")
                        }
                        Button(
                            onClick = onGoToPublish,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BlowPink,
                                contentColor = Color(0xFF1B0617)
                            ),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Publier", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    IconButton(
                        onClick = {
                            isScrolling = false
                            scope.launch { scrollState.scrollTo(0) }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = "Remettre le prompteur au début",
                            tint = Color.White
                        )
                    }

                    IconButton(onClick = { isScrolling = !isScrolling }) {
                        Icon(
                            imageVector = if (isScrolling) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isScrolling) "Pause prompteur" else "Démarrer prompteur",
                            tint = BlowPink
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = when {
                            isRecording -> ViralCoral
                            cameraErrorMessage != null || telemetry?.canRecordVideo == false ->
                                Color.White.copy(alpha = 0.35f)
                            else -> Color.White
                        },
                        border = BorderStroke(3.dp, if (isRecording) Color.White else BlowPink),
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable(enabled = countdownValue == 0) {
                                if (cameraErrorMessage != null) {
                                    dismissCameraErrorOverlay = false
                                } else if (isRecording) {
                                    activeRecording?.stop()
                                    if (activeCam2Recording) {
                                        camera2SessionRef?.stopMediaRecorderRecording()
                                    }
                                    activeFallbackRecorder?.stop()
                                } else if (telemetry?.canRecordVideo == false) {
                                    recordingErrorDialogMessage = telemetry?.hardwareErrorReason
                                        ?: "Aucun encodeur vidéo matériel ou H.264 compatible n'est disponible sur cet appareil."
                                } else if (!hasAudioPermission) {
                                    showNoAudioConfirmDialog = true
                                } else {
                                    launchCountdownAndRecord()
                                }
                            }
                            .testTag("record_video_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                contentDescription = if (isRecording) "Arrêter l'enregistrement" else "Filmer en 1 prise",
                                tint = if (isRecording) Color.White else ViralCoral,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCameraSettingsDialog) {
        CameraSettingsDialog(
            cameras = availableCameras,
            selectedCameraId = selectedCameraId,
            selectedQuality = qualityPreset,
            selectedMaxDurationSec = maxRecordDurationSec,
            onSelectCamera = { selectedCameraId = it },
            onSelectQuality = { qualityPreset = it },
            onSelectDuration = { maxRecordDurationSec = it },
            onDismiss = { showCameraSettingsDialog = false }
        )
    }

    if (showScriptPicker) {
        val scripts = (scriptsState as? UiState.Success)?.data.orEmpty()
        AlertDialog(
            onDismissRequest = { showScriptPicker = false },
            containerColor = StudioSurface,
            title = { Text("Charger un script au prompteur") },
            text = {
                if (scripts.isEmpty()) {
                    Text(
                        text = "Aucun script sauvegardé. Génère-en un dans l'onglet Scripts IA ou édite ton texte manuellement.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(scripts, key = { it.id }) { s ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StudioSurfaceElevated,
                                border = BorderStroke(1.dp, StudioOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectScript(s)
                                        showScriptPicker = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(text = s.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${formatDuration(s.totalTimelineDurationSec() * 1000L)} • ${s.niche}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showScriptPicker = false }) {
                    Text("Fermer", color = BlowPink)
                }
            }
        )
    }

    if (showEditDialog) {
        var draftTitle by remember(prompterTitle) { mutableStateOf(prompterTitle) }
        var draftBody by remember(prompterText) { mutableStateOf(prompterText) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = StudioSurface,
            title = { Text("Modifier le texte du prompteur") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Titre") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftBody,
                        onValueChange = { draftBody = it },
                        label = { Text("Texte à lire") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateCustomText(draftTitle.ifBlank { "Script personnalisé" }, draftBody)
                        showEditDialog = false
                    }
                ) {
                    Text("Appliquer", color = BlowPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Annuler", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showNoAudioConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showNoAudioConfirmDialog = false },
            containerColor = StudioSurface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.MicOff,
                    contentDescription = null,
                    tint = ViralAmber
                )
            },
            title = { Text("Micro non autorisé") },
            text = {
                Text(
                    text = "Sans accès au microphone, cette prise vidéo sera enregistrée sans aucun son. Veux-tu autoriser le micro avant de filmer ?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNoAudioConfirmDialog = false
                        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    }
                ) {
                    Text("Autoriser le micro", color = BlowPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNoAudioConfirmDialog = false
                        launchCountdownAndRecord()
                    }
                ) {
                    Text("Filmer sans son", color = ViralAmber)
                }
            }
        )
    }

    if (recordingErrorDialogMessage != null) {
        AlertDialog(
            onDismissRequest = { recordingErrorDialogMessage = null },
            containerColor = StudioSurface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = ViralCoral
                )
            },
            title = { Text("Support vidéo matériel absent") },
            text = {
                Text(
                    text = recordingErrorDialogMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { recordingErrorDialogMessage = null }) {
                    Text("Fermer", color = BlowPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        recordingErrorDialogMessage = null
                        showCameraSettingsDialog = true
                    }
                ) {
                    Text("Paramètres caméra", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraSettingsDialog(
    cameras: List<CameraDeviceOption>,
    selectedCameraId: String?,
    selectedQuality: CameraQualityPreset,
    selectedMaxDurationSec: Int,
    onSelectCamera: (String) -> Unit,
    onSelectQuality: (CameraQualityPreset) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Caméra, Qualité & Durée", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Capteur vidéo détecté", style = MaterialTheme.typography.labelLarge, color = BlowPink)
                cameras.forEach { cam ->
                    val chosen = cam.cameraId == selectedCameraId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) BlowPink.copy(alpha = 0.16f) else StudioSurfaceElevated,
                        border = BorderStroke(1.dp, if (chosen) BlowPink else StudioOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCamera(cam.cameraId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = cam.label, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = buildString {
                                        append("Max ${cam.maxFps} fps")
                                        if (cam.supports8k) append(" • 8K prête")
                                        else if (cam.supportsUhd4k) append(" • 4K UHD prête")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (chosen) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = BlowPink)
                            }
                        }
                    }
                }

                Text("Résolution cible", style = MaterialTheme.typography.labelLarge, color = BlowViolet)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CameraQualityPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = preset == selectedQuality,
                            onClick = { onSelectQuality(preset) },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BlowViolet.copy(alpha = 0.24f),
                                selectedLabelColor = BlowViolet
                            )
                        )
                    }
                }
                Text(
                    text = selectedQuality.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Durée maximale d'enregistrement", style = MaterialTheme.typography.labelLarge, color = ViralEmerald)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RECORD_DURATION_LIMITS_SEC.forEach { sec ->
                        FilterChip(
                            selected = sec == selectedMaxDurationSec,
                            onClick = { onSelectDuration(sec) },
                            label = { Text("${sec / 60}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ViralEmerald.copy(alpha = 0.22f),
                                selectedLabelColor = ViralEmerald
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Valider", color = BlowPink, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun PermissionRequestPane(
    showSettingsButton: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = StudioSurface,
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = BlowPink,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Filme en 1 prise avec le prompteur",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Autorise la caméra et le micro pour lire ton script face objectif et enregistrer jusqu'à 10 minutes en haute qualité.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                GradientActionButton(
                    text = "Autoriser Caméra & Micro",
                    onClick = onRequestPermissions
                )
                if (showSettingsButton) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ouvrir les paramètres de l'app")
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallGlassIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%02d:%02d", min, sec)
}
