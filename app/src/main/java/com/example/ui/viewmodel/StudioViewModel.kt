package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AssembledVideoResult
import com.example.core.ExportedMp4Result
import com.example.core.Mp4ExportCodec
import com.example.core.Mp4ResolutionTarget
import com.example.core.assembleVideoClips
import com.example.core.exportProjectToMp4
import com.example.core.extractVideoKeyframes
import com.example.data.ai.AiConnectionDiagnosticReport
import com.example.data.ai.AiFailureException
import com.example.data.ai.BlowUpAiService
import com.example.data.ai.classifyAiFailure
import com.example.data.model.AccountAuditResult
import com.example.data.model.AccountMetricsInput
import com.example.data.model.AnalysisMode
import com.example.data.model.CreatorProfile
import com.example.data.model.GenerationProgress
import com.example.data.model.LocalRecordedVideo
import com.example.data.model.MetricSource
import com.example.data.model.MultiPlatformCaptions
import com.example.data.model.ScriptSequence
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoAnalysis
import com.example.data.model.ViralScript
import com.example.data.repository.CreatorRepository
import com.example.seo.SeoSerpEngine
import com.example.seo.VideoSeoPack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiActionState<out T> {
    data object Idle : AiActionState<Nothing>
    data object Loading : AiActionState<Nothing>
    data class Success<T>(val data: T) : AiActionState<T>
    data class Error(val message: String) : AiActionState<Nothing>
}

sealed interface AssemblyUiState {
    data object Idle : AssemblyUiState
    data class Running(val progress: Float, val label: String) : AssemblyUiState
    data class Success(val result: AssembledVideoResult) : AssemblyUiState
    data class Error(val message: String) : AssemblyUiState
}

sealed interface Mp4ExportUiState {
    data object Idle : Mp4ExportUiState
    data class Running(val progress: Float, val label: String) : Mp4ExportUiState
    data class Success(val result: ExportedMp4Result) : Mp4ExportUiState
    data class Error(val message: String) : Mp4ExportUiState
}

class StudioViewModel(
    private val repository: CreatorRepository,
    private val aiService: BlowUpAiService,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<CreatorProfile?>> =
        repository.observeProfile(currentUserId)
            .map<CreatorProfile?, UiState<CreatorProfile?>> { UiState.Success(it) }
            .catch { error ->
                emit(unwrapStreamError(error, "Impossible de charger ton profil créateur."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val scriptsState: StateFlow<UiState<List<ViralScript>>> =
        repository.observeScripts(currentUserId)
            .map<List<ViralScript>, UiState<List<ViralScript>>> { UiState.Success(it) }
            .catch { error ->
                emit(unwrapStreamError(error, "Impossible de charger tes scripts."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val analysesState: StateFlow<UiState<List<VideoAnalysis>>> =
        repository.observeAnalyses(currentUserId)
            .map<List<VideoAnalysis>, UiState<List<VideoAnalysis>>> { UiState.Success(it) }
            .catch { error ->
                emit(unwrapStreamError(error, "Impossible de charger tes audits IA."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val accountAuditsState: StateFlow<UiState<List<AccountAuditResult>>> =
        repository.observeAccountAudits(currentUserId)
            .map<List<AccountAuditResult>, UiState<List<AccountAuditResult>>> { UiState.Success(it) }
            .catch { error ->
                emit(unwrapStreamError(error, "Impossible de charger tes audits de comptes."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _scriptGenState = MutableStateFlow<AiActionState<ViralScript>>(AiActionState.Idle)
    val scriptGenState: StateFlow<AiActionState<ViralScript>> = _scriptGenState.asStateFlow()

    private val _scriptGenProgress = MutableStateFlow<GenerationProgress?>(null)
    val scriptGenProgress: StateFlow<GenerationProgress?> = _scriptGenProgress.asStateFlow()

    private val _busySequenceKey = MutableStateFlow<String?>(null)
    val busySequenceKey: StateFlow<String?> = _busySequenceKey.asStateFlow()

    private val _coachState = MutableStateFlow<AiActionState<VideoAnalysis>>(AiActionState.Idle)
    val coachState: StateFlow<AiActionState<VideoAnalysis>> = _coachState.asStateFlow()

    private val _accountAuditActionState = MutableStateFlow<AiActionState<AccountAuditResult>>(AiActionState.Idle)
    val accountAuditActionState: StateFlow<AiActionState<AccountAuditResult>> = _accountAuditActionState.asStateFlow()

    private val _captionsState = MutableStateFlow<AiActionState<MultiPlatformCaptions>>(AiActionState.Idle)
    val captionsState: StateFlow<AiActionState<MultiPlatformCaptions>> = _captionsState.asStateFlow()

    private val _videoSeoState = MutableStateFlow<AiActionState<VideoSeoPack>>(AiActionState.Idle)
    val videoSeoState: StateFlow<AiActionState<VideoSeoPack>> = _videoSeoState.asStateFlow()

    private val _aiDiagnosticState = MutableStateFlow<AiActionState<AiConnectionDiagnosticReport>>(AiActionState.Idle)
    val aiDiagnosticState: StateFlow<AiActionState<AiConnectionDiagnosticReport>> = _aiDiagnosticState.asStateFlow()

    private val _assemblyState = MutableStateFlow<AssemblyUiState>(AssemblyUiState.Idle)
    val assemblyState: StateFlow<AssemblyUiState> = _assemblyState.asStateFlow()

    private val _mp4ExportState = MutableStateFlow<Mp4ExportUiState>(Mp4ExportUiState.Idle)
    val mp4ExportState: StateFlow<Mp4ExportUiState> = _mp4ExportState.asStateFlow()

    private var activeExportJob: Job? = null

    private val _activePrompterText = MutableStateFlow(
        "Arrête de scroller si tu veux enfin faire décoller tes vues.\n\n" +
            "Aujourd'hui je te montre la structure exacte en 3 étapes que les plus gros créateurs utilisent.\n\n" +
            "Enregistre cette vidéo et abonne-toi pour la suite !"
    )
    val activePrompterText: StateFlow<String> = _activePrompterText.asStateFlow()

    private val _activePrompterTitle = MutableStateFlow("Script de démonstration")
    val activePrompterTitle: StateFlow<String> = _activePrompterTitle.asStateFlow()

    private val _activePrompterScriptId = MutableStateFlow<String?>(null)
    val activePrompterScriptId: StateFlow<String?> = _activePrompterScriptId.asStateFlow()

    private val _recordedVideos = MutableStateFlow<List<LocalRecordedVideo>>(emptyList())
    val recordedVideos: StateFlow<List<LocalRecordedVideo>> = _recordedVideos.asStateFlow()

    private val _selectedPublishVideoUri = MutableStateFlow<String?>(null)
    val selectedPublishVideoUri: StateFlow<String?> = _selectedPublishVideoUri.asStateFlow()

    private val _selectedPublishCaption = MutableStateFlow("")
    val selectedPublishCaption: StateFlow<String> = _selectedPublishCaption.asStateFlow()

    private val _pendingScriptDraft = MutableStateFlow<Pair<String, SocialPlatform>?>(null)
    val pendingScriptDraft: StateFlow<Pair<String, SocialPlatform>?> = _pendingScriptDraft.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun setPendingScriptDraft(topic: String, platform: SocialPlatform) {
        _pendingScriptDraft.value = topic to platform
    }

    fun consumePendingScriptDraft() {
        _pendingScriptDraft.value = null
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun saveCreatorProfile(
        niche: String,
        platform: SocialPlatform,
        targetAudience: String?,
        tone: String?,
        weeklyGoal: Long?
    ) {
        viewModelScope.launch {
            val result = repository.saveProfile(
                userId = currentUserId,
                niche = niche,
                primaryPlatform = platform,
                targetAudience = targetAudience,
                creatorTone = tone,
                weeklyGoal = weeklyGoal
            )
            result.onSuccess {
                _snackbarMessage.value = "Profil créateur enregistré !"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Erreur lors de l'enregistrement du profil."
            }
        }
    }

    fun generateScript(
        niche: String,
        topic: String,
        platform: SocialPlatform,
        format: String,
        durationSec: Int,
        tone: String?,
        targetAudience: String?
    ) {
        if (topic.isBlank()) {
            _scriptGenState.value = AiActionState.Error("Décris d'abord le sujet de ta vidéo.")
            return
        }
        viewModelScope.launch {
            _scriptGenState.value = AiActionState.Loading
            _scriptGenProgress.value = null
            try {
                val generated = aiService.generateViralScript(
                    userId = currentUserId,
                    niche = niche.ifBlank { "Créateur polyvalent" },
                    topic = topic.trim(),
                    platform = platform,
                    format = format,
                    durationSec = durationSec.coerceIn(15, 600),
                    tone = tone,
                    targetAudience = targetAudience,
                    onProgress = { progress ->
                        _scriptGenProgress.value = progress
                    }
                )
                val saveRes = repository.saveScript(currentUserId, generated)
                val savedId = saveRes.getOrNull().orEmpty()
                val finalScript = if (savedId.isNotBlank()) generated.copy(id = savedId) else generated
                _scriptGenState.value = AiActionState.Success(finalScript)
                _scriptGenProgress.value = null
                if (saveRes.isFailure) {
                    _snackbarMessage.value = "Script généré, mais non sauvegardé sur l'appareil."
                } else {
                    _snackbarMessage.value = "Script & timeline (${finalScript.sequences.size} plan(s)) générés !"
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script generation timed out", e)
                _scriptGenProgress.value = null
                _scriptGenState.value = AiActionState.Error(formatAiFailureMessage(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script generation failed", e)
                _scriptGenProgress.value = null
                _scriptGenState.value = AiActionState.Error(formatAiFailureMessage(e))
            }
        }
    }

    fun extendScriptTimeline(script: ViralScript, addDurationSec: Int = 30) {
        val currentTotal = script.totalTimelineDurationSec()
        if (currentTotal >= 600) {
            _snackbarMessage.value = "Durée maximale atteinte : 10 minutes (600s)."
            return
        }
        val targetSeqDuration = addDurationSec.coerceAtMost(600 - currentTotal).coerceAtLeast(15)
        val nextIndex = script.sequences.size + 1
        val busyKey = "${script.id}:extend"
        viewModelScope.launch {
            _busySequenceKey.value = busyKey
            try {
                val newSeq = aiService.generateContinuationSequence(
                    script = script,
                    sequenceIndex = nextIndex,
                    targetDurationSec = targetSeqDuration,
                    isExtension = true
                )
                val updatedSequences = script.sequences + newSeq
                val updatedTotalSec = updatedSequences.sumOf { it.durationSec }.toLong().coerceIn(15L, 600L)
                val updatedBody = updatedSequences.joinToString("\n\n") { s ->
                    "[Séquence ${s.index} • ${s.durationSec}s — ${s.title}]\n${s.spokenText}"
                }.take(6000)
                val patched = script.copy(
                    sequences = updatedSequences,
                    durationSec = updatedTotalSec,
                    body = updatedBody
                )
                repository.saveScript(currentUserId, patched)
                if ((_scriptGenState.value as? AiActionState.Success)?.data?.id == script.id) {
                    _scriptGenState.value = AiActionState.Success(patched)
                }
                _snackbarMessage.value = "Séquence #$nextIndex ajoutée (${updatedTotalSec}s total) !"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Extend timeline failed", e)
                _snackbarMessage.value = formatAiFailureMessage(e)
            } finally {
                _busySequenceKey.value = null
            }
        }
    }

    fun regenerateScriptSequence(script: ViralScript, sequenceIndex: Int) {
        val targetSeq = script.sequences.getOrNull(sequenceIndex - 1) ?: return
        val busyKey = "${script.id}:$sequenceIndex"
        viewModelScope.launch {
            _busySequenceKey.value = busyKey
            try {
                val refreshed = aiService.generateContinuationSequence(
                    script = script,
                    sequenceIndex = sequenceIndex,
                    targetDurationSec = targetSeq.durationSec,
                    isExtension = false
                )
                val updatedSequences = script.sequences.map { seq ->
                    if (seq.index == sequenceIndex) refreshed else seq
                }
                val updatedBody = updatedSequences.joinToString("\n\n") { s ->
                    "[Séquence ${s.index} • ${s.durationSec}s — ${s.title}]\n${s.spokenText}"
                }.take(6000)
                val patched = script.copy(
                    sequences = updatedSequences,
                    body = updatedBody
                )
                repository.saveScript(currentUserId, patched)
                if ((_scriptGenState.value as? AiActionState.Success)?.data?.id == script.id) {
                    _scriptGenState.value = AiActionState.Success(patched)
                }
                _snackbarMessage.value = "Séquence #$sequenceIndex régénérée !"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sequence regenerate failed", e)
                _snackbarMessage.value = formatAiFailureMessage(e)
            } finally {
                _busySequenceKey.value = null
            }
        }
    }

    fun deleteScript(scriptId: String) {
        viewModelScope.launch {
            val res = repository.deleteScript(currentUserId, scriptId)
            res.onSuccess {
                _snackbarMessage.value = "Script supprimé."
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Suppression impossible."
            }
        }
    }

    fun toggleScriptFilmed(script: ViralScript) {
        if (script.id.isBlank()) return
        viewModelScope.launch {
            val res = repository.setScriptFilmed(currentUserId, script.id, !script.filmed)
            res.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Mise à jour impossible."
            }
        }
    }

    fun analyzeScriptIdea(
        title: String,
        scriptText: String,
        platform: SocialPlatform
    ) {
        if (scriptText.isBlank()) {
            _coachState.value = AiActionState.Error("Colle ton script, ton hook ou ton idée à analyser.")
            return
        }
        viewModelScope.launch {
            _coachState.value = AiActionState.Loading
            try {
                val result = aiService.analyzeVideoOrScript(
                    userId = currentUserId,
                    sourceTitle = title.ifBlank { scriptText.take(48) },
                    platform = platform,
                    mode = AnalysisMode.SCRIPT,
                    scriptOrContext = scriptText.trim(),
                    keyframes = emptyList(),
                    videoDurationSec = null
                )
                val saveRes = repository.saveAnalysis(currentUserId, result)
                val savedId = saveRes.getOrNull().orEmpty()
                _coachState.value = AiActionState.Success(
                    if (savedId.isNotBlank()) result.copy(id = savedId) else result
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script analysis timed out", e)
                _coachState.value = AiActionState.Error(formatAiFailureMessage(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script analysis failed", e)
                _coachState.value = AiActionState.Error(formatAiFailureMessage(e))
            }
        }
    }

    fun analyzeVideo(
        context: Context,
        videoUri: Uri,
        notes: String,
        platform: SocialPlatform
    ) {
        viewModelScope.launch {
            _coachState.value = AiActionState.Loading
            var extractedFrames: List<android.graphics.Bitmap> = emptyList()
            try {
                val summary = extractVideoKeyframes(context.applicationContext, videoUri)
                extractedFrames = summary.keyframes
                val result = aiService.analyzeVideoOrScript(
                    userId = currentUserId,
                    sourceTitle = summary.displayName,
                    platform = platform,
                    mode = AnalysisMode.VIDEO,
                    scriptOrContext = notes.trim(),
                    keyframes = extractedFrames,
                    videoDurationSec = summary.durationSec
                )
                val saveRes = repository.saveAnalysis(currentUserId, result)
                val savedId = saveRes.getOrNull().orEmpty()
                _coachState.value = AiActionState.Success(
                    if (savedId.isNotBlank()) result.copy(id = savedId) else result
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Video analysis timed out", e)
                _coachState.value = AiActionState.Error(formatAiFailureMessage(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video analysis failed", e)
                _coachState.value = AiActionState.Error(formatAiFailureMessage(e))
            } finally {
                extractedFrames.forEach { bmp ->
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
        }
    }

    fun deleteAnalysis(analysisId: String) {
        viewModelScope.launch {
            repository.deleteAnalysis(currentUserId, analysisId)
        }
    }

    fun analyzeSocialAccount(input: AccountMetricsInput) {
        if (input.accountInput.isBlank() && input.nicheOrTheme.isBlank()) {
            _accountAuditActionState.value = AiActionState.Error(
                "Entre un @identifiant, une URL de compte ou ta niche pour lancer l'audit."
            )
            return
        }
        viewModelScope.launch {
            _accountAuditActionState.value = AiActionState.Loading
            try {
                val result = aiService.analyzeSocialAccount(currentUserId, input)
                val saveRes = repository.saveAccountAudit(currentUserId, result)
                val savedId = saveRes.getOrNull().orEmpty()
                val finalAudit = if (savedId.isNotBlank()) result.copy(id = savedId) else result
                _accountAuditActionState.value = AiActionState.Success(finalAudit)
                _snackbarMessage.value = "Audit ${SocialPlatform.fromRaw(finalAudit.platform).shortLabel} prêt pour ${finalAudit.displayHandle} !"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Account audit timed out", e)
                _accountAuditActionState.value = AiActionState.Error(formatAiFailureMessage(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Account audit failed", e)
                _accountAuditActionState.value = AiActionState.Error(formatAiFailureMessage(e))
            }
        }
    }

    fun updateAccountAuditMetrics(
        audit: AccountAuditResult,
        followers: Long,
        avgViewsPerPost: Long,
        postsPerWeek: Int,
        engagementRatePercent: Double
    ) {
        if (audit.isDemoExample) {
            _snackbarMessage.value = "Passe sur 'Mon compte' pour enregistrer tes propres métriques."
            return
        }
        viewModelScope.launch {
            val updated = audit.copy(
                followers = followers.coerceAtLeast(0L),
                avgViewsPerPost = avgViewsPerPost.coerceAtLeast(100L),
                postsPerWeek = postsPerWeek.coerceIn(1, 14),
                engagementRatePercent = engagementRatePercent.coerceIn(0.2, 30.0),
                followersSource = MetricSource.USER_MEASURED.name,
                viewsSource = MetricSource.USER_MEASURED.name,
                frequencySource = MetricSource.USER_MEASURED.name,
                engagementSource = MetricSource.USER_MEASURED.name
            )
            repository.saveAccountAudit(currentUserId, updated).onSuccess { savedId ->
                val saved = updated.copy(id = savedId)
                if ((_accountAuditActionState.value as? AiActionState.Success)?.data?.id == audit.id) {
                    _accountAuditActionState.value = AiActionState.Success(saved)
                }
                _snackbarMessage.value = "Métriques réelles mises à jour !"
            }
        }
    }

    fun deleteAccountAudit(auditId: String) {
        viewModelScope.launch {
            repository.deleteAccountAudit(currentUserId, auditId)
            if ((_accountAuditActionState.value as? AiActionState.Success)?.data?.id == auditId) {
                _accountAuditActionState.value = AiActionState.Idle
            }
        }
    }

    fun loadScriptInPrompter(script: ViralScript) {
        _activePrompterTitle.value = script.title
        _activePrompterText.value = script.teleprompterText()
        _activePrompterScriptId.value = script.id.takeIf { it.isNotBlank() }
        _selectedPublishCaption.value = script.fullCaptionWithHashtags()
    }

    fun loadSequenceInPrompter(script: ViralScript, sequence: ScriptSequence) {
        _activePrompterTitle.value = "${script.title} • Plan ${sequence.index}"
        _activePrompterText.value = sequence.spokenText.ifBlank { sequence.title }
        _activePrompterScriptId.value = script.id.takeIf { it.isNotBlank() }
        _selectedPublishCaption.value = script.fullCaptionWithHashtags()
    }

    fun loadCustomPrompterText(title: String, text: String) {
        _activePrompterTitle.value = title
        _activePrompterText.value = text
        _activePrompterScriptId.value = null
    }

    fun onVideoRecorded(uri: Uri, durationMs: Long) {
        val item = LocalRecordedVideo(
            uriString = uri.toString(),
            title = _activePrompterTitle.value.ifBlank { "Prise BlowUp" },
            durationMs = durationMs,
            timestampMs = System.currentTimeMillis()
        )
        _recordedVideos.value = listOf(item) + _recordedVideos.value
        _selectedPublishVideoUri.value = uri.toString()

        val scriptId = _activePrompterScriptId.value
        if (!scriptId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.setScriptFilmed(currentUserId, scriptId, true)
            }
        }
        _snackbarMessage.value = "Vidéo enregistrée en 1 prise dans Films !"
    }

    fun assembleTimelineClips(context: Context, clipUris: List<Uri>) {
        if (clipUris.size < 2) {
            _assemblyState.value = AssemblyUiState.Error("Ajoute au moins 2 clips à la file pour assembler une vidéo.")
            return
        }
        viewModelScope.launch {
            _assemblyState.value = AssemblyUiState.Running(0.02f, "Préparation de l'assemblage...")
            try {
                val res = assembleVideoClips(
                    context = context.applicationContext,
                    clipUris = clipUris,
                    onProgress = { p, label ->
                        _assemblyState.value = AssemblyUiState.Running(p, label)
                    }
                )
                val assembledItem = LocalRecordedVideo(
                    uriString = res.uri.toString(),
                    title = "Assemblage Timeline (${res.clipCount} clips)",
                    durationMs = res.totalDurationMs,
                    timestampMs = System.currentTimeMillis()
                )
                _recordedVideos.value = listOf(assembledItem) + _recordedVideos.value
                _selectedPublishVideoUri.value = res.uri.toString()
                _assemblyState.value = AssemblyUiState.Success(res)
                _snackbarMessage.value = "Vidéo assemblée (${res.totalDurationMs / 1000L}s) prête à publier !"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Timeline assembly failed", e)
                _assemblyState.value = AssemblyUiState.Error(
                    e.localizedMessage ?: "Échec de l'assemblage vidéo."
                )
            }
        }
    }

    fun selectVideoForPublish(uriString: String) {
        _selectedPublishVideoUri.value = uriString
        if (_mp4ExportState.value !is Mp4ExportUiState.Running) {
            _mp4ExportState.value = Mp4ExportUiState.Idle
        }
    }

    fun exportSelectedVideoToMp4(
        context: Context,
        sourceUri: Uri,
        destinationSafUri: Uri?,
        outputFileName: String,
        codecChoice: Mp4ExportCodec,
        resolutionTarget: Mp4ResolutionTarget
    ) {
        activeExportJob?.cancel()
        activeExportJob = viewModelScope.launch {
            _mp4ExportState.value = Mp4ExportUiState.Running(0.02f, "Initialisation de l'export MP4...")
            try {
                val exported = exportProjectToMp4(
                    context = context.applicationContext,
                    sourceUri = sourceUri,
                    destinationSafUri = destinationSafUri,
                    outputFileName = outputFileName,
                    codecChoice = codecChoice,
                    resolutionTarget = resolutionTarget,
                    onProgress = { progress, label ->
                        _mp4ExportState.value = Mp4ExportUiState.Running(progress, label)
                    }
                )
                val exportedItem = LocalRecordedVideo(
                    uriString = exported.outputUri.toString(),
                    title = "Export MP4 (${exported.videoCodecUsed})",
                    durationMs = exported.durationMs,
                    timestampMs = System.currentTimeMillis()
                )
                _recordedVideos.value = listOf(exportedItem) + _recordedVideos.value
                _mp4ExportState.value = Mp4ExportUiState.Success(exported)
                _snackbarMessage.value = "MP4 enregistré : ${exported.fileName}"
            } catch (e: CancellationException) {
                _mp4ExportState.value = Mp4ExportUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MP4 export failed", e)
                _mp4ExportState.value = Mp4ExportUiState.Error(
                    e.localizedMessage ?: "Échec de l'export MP4 sur cet appareil."
                )
            } finally {
                activeExportJob = null
            }
        }
    }

    fun cancelMp4Export() {
        activeExportJob?.cancel()
        activeExportJob = null
        _mp4ExportState.value = Mp4ExportUiState.Idle
        _snackbarMessage.value = "Export MP4 annulé."
    }

    fun resetMp4ExportState() {
        if (_mp4ExportState.value !is Mp4ExportUiState.Running) {
            _mp4ExportState.value = Mp4ExportUiState.Idle
        }
    }

    fun updatePublishCaption(caption: String) {
        _selectedPublishCaption.value = caption
    }

    fun generateAllPlatformCaptions(topicOrScript: String, niche: String) {
        if (topicOrScript.isBlank()) {
            _captionsState.value = AiActionState.Error("Indique le sujet ou sélectionne un script d'abord.")
            return
        }
        viewModelScope.launch {
            _captionsState.value = AiActionState.Loading
            try {
                val result = aiService.generateMultiPlatformCaptions(topicOrScript, niche)
                _captionsState.value = AiActionState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Captions generation timed out", e)
                _captionsState.value = AiActionState.Error(formatAiFailureMessage(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Captions generation failed", e)
                _captionsState.value = AiActionState.Error(formatAiFailureMessage(e))
            }
        }
    }

    fun generateVideoSeoPack(
        topicOrScript: String,
        niche: String,
        domain: String = SeoSerpEngine.DEFAULT_DOMAIN
    ) {
        if (topicOrScript.isBlank()) {
            _videoSeoState.value = AiActionState.Error("Indique le sujet ou la légende de ta vidéo pour l'optimiser SEO.")
            return
        }
        viewModelScope.launch {
            _videoSeoState.value = AiActionState.Loading
            try {
                val pack = aiService.generateVideoSeoPack(
                    topicOrScript = topicOrScript,
                    niche = niche,
                    domain = domain
                )
                _videoSeoState.value = AiActionState.Success(pack)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Video SEO generation timed out", e)
                _videoSeoState.value = AiActionState.Error(formatAiFailureMessage(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video SEO generation failed", e)
                _videoSeoState.value = AiActionState.Error(formatAiFailureMessage(e))
            }
        }
    }

    fun runAiConnectionDiagnostic() {
        viewModelScope.launch {
            _aiDiagnosticState.value = AiActionState.Loading
            try {
                val report = aiService.testAiConnection()
                _aiDiagnosticState.value = AiActionState.Success(report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI connection diagnostic failed", e)
                _aiDiagnosticState.value = AiActionState.Error(formatAiFailureMessage(e))
            }
        }
    }

    fun resetAiDiagnostic() {
        _aiDiagnosticState.value = AiActionState.Idle
    }

    private fun formatAiFailureMessage(e: Throwable): String {
        val info = (e as? AiFailureException)?.failure ?: classifyAiFailure(e)
        return info.formatUserMessage()
    }

    private fun unwrapStreamError(error: Throwable, fallbackMsg: String): UiState.Error {
        if (error is CancellationException) throw error
        Log.w(TAG, "Local database stream error", error)
        return UiState.Error(error.localizedMessage ?: fallbackMsg)
    }

    private companion object {
        const val TAG = "StudioViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
