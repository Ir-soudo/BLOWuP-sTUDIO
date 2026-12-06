package com.example.data.repository

import android.content.Context
import com.example.data.local.BlowUpDatabase
import com.example.data.local.CreatorProfileDao
import com.example.data.local.CreatorProfileEntity
import com.example.data.local.SocialAccountAuditDao
import com.example.data.local.SocialAccountAuditEntity
import com.example.data.local.VideoAnalysisDao
import com.example.data.local.VideoAnalysisEntity
import com.example.data.local.ViralScriptDao
import com.example.data.local.ViralScriptEntity
import com.example.data.model.AccountAuditResult
import com.example.data.model.CreatorProfile
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoAnalysis
import com.example.data.model.ViralScript
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class CreatorRepository(
    private val profileDao: CreatorProfileDao,
    private val scriptDao: ViralScriptDao,
    private val analysisDao: VideoAnalysisDao,
    private val accountAuditDao: SocialAccountAuditDao
) {
    constructor(context: Context) : this(
        BlowUpDatabase.getInstance(context)
    )

    constructor(db: BlowUpDatabase) : this(
        profileDao = db.creatorProfileDao(),
        scriptDao = db.viralScriptDao(),
        analysisDao = db.videoAnalysisDao(),
        accountAuditDao = db.socialAccountAuditDao()
    )

    fun observeProfile(userId: String): Flow<CreatorProfile?> =
        profileDao.observeProfile(userId).map { it?.toDomain() }

    suspend fun saveProfile(
        userId: String,
        niche: String,
        primaryPlatform: SocialPlatform,
        targetAudience: String?,
        creatorTone: String?,
        weeklyGoal: Long?
    ): Result<Unit> {
        return try {
            require(userId.isNotBlank()) { "Session utilisateur invalide." }
            val cleanNiche = niche.trim().take(120).ifBlank { "Créateur" }
            val cleanAudience = targetAudience?.trim()?.take(200)?.takeIf { it.isNotBlank() }
            val cleanTone = creatorTone?.trim()?.take(80)?.takeIf { it.isNotBlank() }
            val boundedGoal = weeklyGoal?.coerceIn(1L, 30L)
            val now = System.currentTimeMillis()
            val existing = profileDao.getProfileOnce(userId)

            profileDao.upsertProfile(
                CreatorProfileEntity(
                    userId = userId,
                    niche = cleanNiche,
                    primaryPlatform = primaryPlatform.name,
                    targetAudience = cleanAudience,
                    creatorTone = cleanTone,
                    weeklyGoal = boundedGoal,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeScripts(userId: String): Flow<List<ViralScript>> =
        scriptDao.observeScripts(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveScript(userId: String, script: ViralScript): Result<String> {
        return try {
            require(userId.isNotBlank()) { "Session utilisateur invalide." }
            val id = script.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val existing = if (script.id.isNotBlank()) scriptDao.getScriptById(userId, id) else null
            val now = System.currentTimeMillis()

            val cleanTitle = script.title.trim().take(160).ifBlank { "Script viral" }
            val cleanNiche = script.niche.trim().take(120).ifBlank { "Général" }
            val cleanFormat = script.format.trim().take(80).ifBlank { "Storytelling" }
            val cleanDuration = script.durationSec.coerceIn(5L, 1200L)
            val cleanHooks = script.hooks.map { it.trim().take(400) }
                .filter { it.isNotBlank() }
                .take(5)
                .ifEmpty { listOf(cleanTitle) }
            val cleanBody = script.body.trim().take(6000).ifBlank { cleanTitle }
            val cleanCta = script.cta.trim().take(500).ifBlank { "Abonne-toi pour la suite !" }
            val cleanTips = script.filmingTips.trim().take(2000).ifBlank { "Regarde l'objectif et coupe les temps morts." }
            val cleanCaption = script.caption.trim().take(2200).ifBlank { cleanTitle }
            val cleanHashtags = script.hashtags.map { it.trim().take(60) }
                .filter { it.isNotBlank() }
                .take(20)
            val cleanScore = script.viralScore.coerceIn(0L, 100L)
            val cleanPlatform = SocialPlatform.fromRaw(script.platform).name
            val cleanSequences = script.sequences.take(30).mapIndexed { idx, seq ->
                seq.copy(
                    index = idx + 1,
                    title = seq.title.trim().take(120),
                    durationSec = seq.durationSec.coerceIn(5, 180),
                    visualDirection = seq.visualDirection.trim().take(500),
                    spokenText = seq.spokenText.trim().take(3000)
                )
            }

            scriptDao.upsertScript(
                ViralScriptEntity(
                    id = id,
                    userId = userId,
                    title = cleanTitle,
                    niche = cleanNiche,
                    platform = cleanPlatform,
                    format = cleanFormat,
                    durationSec = cleanDuration,
                    hooks = cleanHooks,
                    body = cleanBody,
                    cta = cleanCta,
                    filmingTips = cleanTips,
                    caption = cleanCaption,
                    hashtags = cleanHashtags,
                    sequences = cleanSequences,
                    viralScore = cleanScore,
                    filmed = script.filmed,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now
                )
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setScriptFilmed(userId: String, scriptId: String, filmed: Boolean): Result<Unit> {
        return try {
            require(userId.isNotBlank() && scriptId.isNotBlank())
            scriptDao.updateFilmedStatus(userId, scriptId, filmed, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteScript(userId: String, scriptId: String): Result<Unit> {
        return try {
            require(userId.isNotBlank() && scriptId.isNotBlank())
            scriptDao.deleteScript(userId, scriptId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAnalyses(userId: String): Flow<List<VideoAnalysis>> =
        analysisDao.observeAnalyses(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveAnalysis(userId: String, analysis: VideoAnalysis): Result<String> {
        return try {
            require(userId.isNotBlank()) { "Session utilisateur invalide." }
            val id = analysis.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val cleanTitle = analysis.sourceTitle.trim().take(160).ifBlank { "Audit vidéo" }

            analysisDao.insertAnalysis(
                VideoAnalysisEntity(
                    id = id,
                    userId = userId,
                    sourceTitle = cleanTitle,
                    platform = SocialPlatform.fromRaw(analysis.platform).name,
                    analysisMode = analysis.analysisMode,
                    overallScore = analysis.overallScore.coerceIn(0L, 100L),
                    hookScore = analysis.hookScore.coerceIn(0L, 100L),
                    retentionScore = analysis.retentionScore.coerceIn(0L, 100L),
                    shareScore = analysis.shareScore.coerceIn(0L, 100L),
                    strengths = analysis.strengths.map { it.trim().take(300) }.filter { it.isNotBlank() }.take(8),
                    improvements = analysis.improvements.map { it.trim().take(400) }.filter { it.isNotBlank() }.take(8),
                    rewrittenHook = analysis.rewrittenHook.trim().take(500).ifBlank { cleanTitle },
                    optimizedCaption = analysis.optimizedCaption.trim().take(2200).ifBlank { cleanTitle },
                    hashtags = analysis.hashtags.map { it.trim().take(60) }.filter { it.isNotBlank() }.take(20),
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAnalysis(userId: String, analysisId: String): Result<Unit> {
        return try {
            require(userId.isNotBlank() && analysisId.isNotBlank())
            analysisDao.deleteAnalysis(userId, analysisId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAccountAudits(userId: String): Flow<List<AccountAuditResult>> =
        accountAuditDao.observeAccountAudits(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveAccountAudit(userId: String, audit: AccountAuditResult): Result<String> {
        return try {
            require(userId.isNotBlank()) { "Session utilisateur invalide." }
            val id = audit.id.takeIf { it.isNotBlank() && !audit.isDemoExample } ?: UUID.randomUUID().toString()
            val now = System.currentTimeMillis()

            accountAuditDao.upsertAccountAudit(
                SocialAccountAuditEntity(
                    id = id,
                    userId = userId,
                    platform = SocialPlatform.fromRaw(audit.platform).name,
                    accountIdentifier = audit.accountIdentifier.trim().take(240),
                    displayHandle = audit.displayHandle.trim().take(120).ifBlank { "@createur" },
                    accountUrl = audit.accountUrl?.trim()?.take(400),
                    nicheOrTheme = audit.nicheOrTheme.trim().take(140).ifBlank { "Créateur vidéo" },
                    handleSource = audit.handleSource,
                    followers = audit.followers.coerceAtLeast(0L),
                    avgViewsPerPost = audit.avgViewsPerPost.coerceAtLeast(0L),
                    postsPerWeek = audit.postsPerWeek.coerceIn(1, 21),
                    engagementRatePercent = audit.engagementRatePercent.coerceIn(0.1, 35.0),
                    dominantFormats = audit.dominantFormats.take(8),
                    followersSource = audit.followersSource,
                    viewsSource = audit.viewsSource,
                    frequencySource = audit.frequencySource,
                    engagementSource = audit.engagementSource,
                    overallScore = audit.overallScore.coerceIn(0, 100),
                    hookRetentionScore = audit.hookRetentionScore.coerceIn(0, 100),
                    formatFitScore = audit.formatFitScore.coerceIn(0, 100),
                    consistencyScore = audit.consistencyScore.coerceIn(0, 100),
                    conversionScore = audit.conversionScore.coerceIn(0, 100),
                    projectedPostAuditScore = audit.projectedPostAuditScore.coerceIn(0, 100),
                    strengths = audit.strengths.take(6),
                    growthBlockers = audit.growthBlockers.take(6),
                    platformOpportunities = audit.platformOpportunities.take(6),
                    recommendedFormats = audit.recommendedFormats.take(6),
                    recommendedCadencePerWeek = audit.recommendedCadencePerWeek.coerceIn(1, 14),
                    editorialAngles = audit.editorialAngles.take(6),
                    priorityActionPlan = audit.priorityActionPlan.take(6),
                    beforeSummary = audit.beforeSummary.trim().take(400),
                    afterSummary = audit.afterSummary.trim().take(400),
                    createdAtMs = audit.createdAtMs.takeIf { it > 0L } ?: now,
                    updatedAtMs = now
                )
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAudit(userId: String, auditId: String): Result<Unit> {
        return try {
            require(userId.isNotBlank() && auditId.isNotBlank())
            accountAuditDao.deleteAccountAudit(userId, auditId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
