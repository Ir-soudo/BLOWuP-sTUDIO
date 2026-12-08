package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.example.core.ensureFirebaseInitialized
import com.example.core.ensureValidAppCheckToken
import com.example.data.growth.GrowthProjectionEngine
import com.example.data.model.AccountAuditResult
import com.example.data.model.AccountMetricsInput
import com.example.data.model.AnalysisMode
import com.example.data.model.GenerationProgress
import com.example.data.model.MetricSource
import com.example.data.model.MultiPlatformCaptions
import com.example.data.model.ScriptSequence
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoAnalysis
import com.example.data.model.ViralScript
import com.example.seo.SeoSerpEngine
import com.example.seo.VideoSeoPack
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.ceil

private const val TAG = "BlowUpAiService"

class BlowUpAiService(
    private val appContext: Context? = null
) {

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy video title in the user's language"),
            "hooks" to Schema.array(
                items = Schema.string(),
                description = "3 distinct 3-second viral opening hooks in the user's language"
            ),
            "body" to Schema.string(description = "Spoken teleprompter script in the user's language with natural pacing"),
            "cta" to Schema.string(description = "Closing call to action encouraging comments and follows"),
            "filmingTips" to Schema.string(description = "Concise filming, framing, and editing directions in the user's language"),
            "caption" to Schema.string(description = "Ready-to-paste engaging caption in the user's language"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "5 to 8 relevant hashtags starting with #"
            ),
            "viralScore" to Schema.integer(description = "Estimated viral potential from 0 to 100")
        )
    )

    private val timelinePlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy video project title in the user's language"),
            "hooks" to Schema.array(
                items = Schema.string(),
                description = "3 distinct viral opening hooks in the user's language"
            ),
            "cta" to Schema.string(description = "Closing call to action in the user's language"),
            "filmingTips" to Schema.string(description = "Overall framing, lighting, and pacing tips in the user's language"),
            "caption" to Schema.string(description = "Ready-to-paste caption in the user's language"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "5 to 8 hashtags starting with #"
            ),
            "viralScore" to Schema.integer(description = "Estimated viral score 0 to 100"),
            "outline" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "1-based sequence index"),
                        "title" to Schema.string(description = "Short sequence title in the user's language"),
                        "durationSec" to Schema.integer(description = "Target sequence duration in seconds (20 to 50)"),
                        "angle" to Schema.string(description = "Key idea and visual plan for this sequence")
                    )
                ),
                description = "Ordered timeline plan of sequences summing to the total video duration"
            )
        )
    )

    private val sequenceBatchSchema = Schema.obj(
        properties = mapOf(
            "sequences" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "1-based sequence index matching the plan"),
                        "title" to Schema.string(description = "Sequence title in the user's language"),
                        "durationSec" to Schema.integer(description = "Target duration in seconds"),
                        "visualDirection" to Schema.string(description = "Shot framing, B-roll, or camera movement direction in the user's language"),
                        "spokenText" to Schema.string(description = "Natural teleprompter spoken lines in the user's language calibrated for durationSec (~2.3 words/sec)")
                    )
                )
            )
        )
    )

    private val singleSequenceSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Sequence title in the user's language"),
            "durationSec" to Schema.integer(description = "Target duration in seconds"),
            "visualDirection" to Schema.string(description = "Shot framing and visual direction in the user's language"),
            "spokenText" to Schema.string(description = "Natural teleprompter spoken lines in the user's language")
        )
    )

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "overallScore" to Schema.integer(description = "Overall viral score from 0 to 100"),
            "hookScore" to Schema.integer(description = "First 3 seconds hook strength from 0 to 100"),
            "retentionScore" to Schema.integer(description = "Pacing and retention potential from 0 to 100"),
            "shareScore" to Schema.integer(description = "Shareability and comment trigger score from 0 to 100"),
            "strengths" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concrete strengths observed in the user's language"
            ),
            "improvements" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 specific actionable improvements in the user's language"
            ),
            "rewrittenHook" to Schema.string(description = "High-retention rewritten opening hook in the user's language"),
            "optimizedCaption" to Schema.string(description = "Optimized social caption in the user's language"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "5 to 8 optimized hashtags starting with #"
            )
        )
    )

    private val captionsSchema = Schema.obj(
        properties = mapOf(
            "tiktok" to Schema.string(description = "Punchy TikTok caption + hashtags in the user's language"),
            "instagram" to Schema.string(description = "Engaging Instagram Reels caption + hashtags in the user's language"),
            "youtubeTitle" to Schema.string(description = "Curiosity-driven YouTube Shorts title under 75 chars in the user's language"),
            "youtubeDesc" to Schema.string(description = "YouTube Shorts description + #shorts and tags in the user's language"),
            "facebook" to Schema.string(description = "Conversational Facebook Reels caption + hashtags in the user's language")
        )
    )

    private val videoSeoSchema = Schema.obj(
        properties = mapOf(
            "seoTitle" to Schema.string(description = "Google SERP and YouTube Search optimized title between 45 and 60 characters in the user's language"),
            "metaDescription" to Schema.string(description = "Compelling SERP meta description between 130 and 158 characters in the user's language"),
            "primaryKeyword" to Schema.string(description = "Main high-intent search keyword phrase in the user's language"),
            "longTailKeywords" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 long-tail search queries users type on Google or YouTube in the user's language"
            ),
            "slug" to Schema.string(description = "Short lowercase URL slug with hyphens")
        )
    )

    private val accountAuditSchema = Schema.obj(
        properties = mapOf(
            "estimatedFollowers" to Schema.integer(description = "Realistic baseline followers estimate if not provided"),
            "estimatedAvgViews" to Schema.integer(description = "Realistic average views per post estimate if not provided"),
            "estimatedPostsPerWeek" to Schema.integer(description = "Realistic weekly cadence estimate if not provided"),
            "estimatedEngagementPercent" to Schema.double(description = "Realistic engagement rate % estimate if not provided"),
            "overallScore" to Schema.integer(description = "Current account audit score 0-100"),
            "hookRetentionScore" to Schema.integer(description = "Opening hook & retention score 0-100"),
            "formatFitScore" to Schema.integer(description = "Platform format alignment score 0-100"),
            "consistencyScore" to Schema.integer(description = "Posting cadence & consistency score 0-100"),
            "conversionScore" to Schema.integer(description = "Views-to-followers conversion score 0-100"),
            "projectedPostAuditScore" to Schema.integer(description = "Expected audit score 0-100 after applying BlowUp plan"),
            "strengths" to Schema.array(items = Schema.string(), description = "2 to 4 concrete strengths in the user's language"),
            "growthBlockers" to Schema.array(items = Schema.string(), description = "3 to 4 growth blockers specific to the platform in the user's language"),
            "platformOpportunities" to Schema.array(items = Schema.string(), description = "3 to 4 platform-specific algorithmic opportunities in the user's language"),
            "recommendedFormats" to Schema.array(items = Schema.string(), description = "3 recommended video/content formats in the user's language"),
            "recommendedCadencePerWeek" to Schema.integer(description = "Recommended weekly posting frequency (3 to 7)"),
            "editorialAngles" to Schema.array(items = Schema.string(), description = "3 concrete content/script angles ready to film in the user's language"),
            "priorityActionPlan" to Schema.array(items = Schema.string(), description = "3 to 4 ordered action steps in the user's language"),
            "beforeSummary" to Schema.string(description = "Concise summary of current 'Avant/Before BlowUp' situation in the user's language"),
            "afterSummary" to Schema.string(description = "Concise summary of expected 'Après/After BlowUp plan' setup in the user's language")
        )
    )

    private val creatorCoachInstruction = content {
        val defaultLang = java.util.Locale.getDefault().displayLanguage.ifBlank { "English" }
        text(
            "You are an international creative director and viral social video strategist expert in " +
                "TikTok, YouTube Shorts, Instagram Reels, and Facebook Reels algorithms. " +
                "Always reply strictly in the same language as the creator's topic, niche, or script " +
                "(if the input is language-neutral, use $defaultLang). " +
                "Your responses are direct, modern, punchy, natural to speak aloud, free of fluff, " +
                "and optimized for retention within the first 3 seconds."
        )
    }

    private fun buildModel(
        spec: AiModelSpec,
        schema: Schema?,
        includeThinking: Boolean,
        useSystemInstruction: Boolean = true
    ): GenerativeModel {
        val thinking = if (includeThinking) spec.defaultThinkingLevel else null
        return Firebase.ai.generativeModel(
            modelName = spec.modelName,
            generationConfig = generationConfig {
                if (schema != null) {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    maxOutputTokens = 8192
                } else {
                    maxOutputTokens = 128
                }
                if (thinking != null) {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = thinking
                    }
                }
            },
            systemInstruction = if (useSystemInstruction) creatorCoachInstruction else null
        )
    }

    private inner class LazyModelChain(private val schema: Schema) {
        private val modelsWithThinking: List<GenerativeModel> by lazy {
            AiModelCatalog.MODEL_CHAIN.map { spec ->
                buildModel(spec = spec, schema = schema, includeThinking = true)
            }
        }
        private val modelsWithoutThinking: List<GenerativeModel> by lazy {
            AiModelCatalog.MODEL_CHAIN.map { spec ->
                buildModel(spec = spec, schema = schema, includeThinking = false)
            }
        }

        fun get(index: Int, includeThinking: Boolean): GenerativeModel =
            if (includeThinking) modelsWithThinking[index] else modelsWithoutThinking[index]
    }

    private val scriptChain = LazyModelChain(scriptSchema)
    private val timelinePlanChain = LazyModelChain(timelinePlanSchema)
    private val sequenceBatchChain = LazyModelChain(sequenceBatchSchema)
    private val singleSequenceChain = LazyModelChain(singleSequenceSchema)
    private val analysisChain = LazyModelChain(analysisSchema)
    private val captionsChain = LazyModelChain(captionsSchema)
    private val videoSeoChain = LazyModelChain(videoSeoSchema)
    private val accountAuditChain = LazyModelChain(accountAuditSchema)

    private fun shouldFailoverToNextModel(failure: AiFailureInfo): Boolean =
        when (failure.type) {
            AiFailureType.MODEL_NOT_FOUND_404,
            AiFailureType.QUOTA_429,
            AiFailureType.SERVER_5XX,
            AiFailureType.TIMEOUT,
            AiFailureType.INVALID_JSON -> true

            AiFailureType.APP_CHECK,
            AiFailureType.PERMISSION_DENIED_403,
            AiFailureType.NETWORK,
            AiFailureType.FIREBASE_INIT,
            AiFailureType.UNKNOWN -> false
        }

    private suspend fun collectStreamText(
        model: GenerativeModel,
        input: Content
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString().trim()
    }

    private suspend fun collectJsonOnce(
        model: GenerativeModel,
        input: Content
    ): JSONObject {
        val raw = collectStreamText(model, input)
        if (raw.isBlank()) {
            throw JSONException("Empty JSON response from AI model")
        }
        return JSONObject(raw)
    }

    private suspend fun ensureFirebaseAndAppCheckReady() {
        val ctx = appContext ?: return
        ensureFirebaseInitialized(ctx).getOrElse { err ->
            Log.e(TAG, "Firebase initialization failed [${err::class.java.simpleName}]: ${err.message}", err)
            throw AiFailureException(
                failure = AiFailureInfo(
                    type = AiFailureType.FIREBASE_INIT,
                    technicalMessage = "${err::class.java.simpleName}: ${err.message.orEmpty()}"
                ),
                cause = err
            )
        }
        ensureValidAppCheckToken(ctx)
    }

    private suspend fun streamJson(
        chain: LazyModelChain,
        input: Content
    ): JSONObject {
        ensureFirebaseAndAppCheckReady()

        val attemptedModels = mutableListOf<String>()
        var lastError: Throwable? = null
        var lastFailure: AiFailureInfo? = null

        for ((index, spec) in AiModelCatalog.MODEL_CHAIN.withIndex()) {
            currentCoroutineContext().ensureActive()
            attemptedModels.add(spec.modelName)

            val attemptOutcome = runCatching {
                withTimeout(spec.timeoutMs) {
                    collectJsonOnce(chain.get(index, includeThinking = true), input)
                }
            }

            if (attemptOutcome.isSuccess) {
                return attemptOutcome.getOrThrow()
            }

            var error = attemptOutcome.exceptionOrNull()!!
            if (error is CancellationException && error !is TimeoutCancellationException) {
                throw error
            }

            if (spec.defaultThinkingLevel != null && isThinkingConfigUnsupportedError(error)) {
                currentCoroutineContext().ensureActive()
                Log.w(
                    TAG,
                    "Model ${spec.modelName} rejected thinkingConfig (400); retrying without thinkingConfig",
                    error
                )
                val retryNoThinking = runCatching {
                    withTimeout(spec.timeoutMs) {
                        collectJsonOnce(chain.get(index, includeThinking = false), input)
                    }
                }
                if (retryNoThinking.isSuccess) {
                    return retryNoThinking.getOrThrow()
                }
                error = retryNoThinking.exceptionOrNull()!!
                if (error is CancellationException && error !is TimeoutCancellationException) {
                    throw error
                }
            }

            currentCoroutineContext().ensureActive()
            Log.e(
                TAG,
                "Model ${spec.modelName} (${spec.roleLabel}) failed " +
                    "[${error::class.java.simpleName}] message=${error.message} cause=${error.cause}",
                error
            )

            val classified = classifyAiFailure(error, attemptedModels.toList())
            lastError = error
            lastFailure = classified

            val hasNext = index < AiModelCatalog.MODEL_CHAIN.lastIndex
            if (!hasNext || !shouldFailoverToNextModel(classified)) {
                throw AiFailureException(classified, error)
            }

            Log.w(
                TAG,
                "Failing over from ${spec.modelName} (${classified.type}) to next model in chain..."
            )
        }

        val finalFailure = (lastFailure ?: AiFailureInfo(
            type = AiFailureType.UNKNOWN,
            technicalMessage = lastError?.message ?: "No AI models could execute."
        )).copy(attemptedModels = attemptedModels.toList())
        throw AiFailureException(finalFailure, lastError)
    }

    /**
     * Teste l'état d'App Check puis envoie le mini-prompt « Réponds OK » à chaque modèle
     * de la chaîne pour diagnostiquer précisément la connexion IA.
     */
    suspend fun testAiConnection(): AiConnectionDiagnosticReport {
        var appCheckOk = true
        var appCheckDetail = "Jeton App Check valide"
        val ctx = appContext
        if (ctx != null) {
            try {
                val token = ensureValidAppCheckToken(ctx)
                appCheckDetail = "Jeton App Check obtenu (${token.length} car.)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appCheckOk = false
                val classified = classifyAiFailure(e)
                appCheckDetail = "${classified.type.name}: ${classified.technicalMessage}"
                Log.e(TAG, "Diagnostic App Check preflight failed: $appCheckDetail", e)
            }
        }

        val probeInput = content { text("Réponds OK") }
        val results = mutableListOf<ModelDiagnosticResult>()

        for (spec in AiModelCatalog.MODEL_CHAIN) {
            currentCoroutineContext().ensureActive()
            val startMs = SystemClock.elapsedRealtime()

            var outcome = runCatching {
                withTimeout(spec.timeoutMs) {
                    collectStreamText(
                        buildModel(
                            spec = spec,
                            schema = null,
                            includeThinking = true,
                            useSystemInstruction = false
                        ),
                        probeInput
                    )
                }
            }

            val firstErr = outcome.exceptionOrNull()
            if (firstErr is CancellationException && firstErr !is TimeoutCancellationException) {
                throw firstErr
            }
            if (firstErr != null && spec.defaultThinkingLevel != null && isThinkingConfigUnsupportedError(firstErr)) {
                outcome = runCatching {
                    withTimeout(spec.timeoutMs) {
                        collectStreamText(
                            buildModel(
                                spec = spec,
                                schema = null,
                                includeThinking = false,
                                useSystemInstruction = false
                            ),
                            probeInput
                        )
                    }
                }
            }

            val latencyMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
            val err = outcome.exceptionOrNull()
            if (err is CancellationException && err !is TimeoutCancellationException) {
                throw err
            }

            if (outcome.isSuccess) {
                val reply = outcome.getOrNull().orEmpty()
                results.add(
                    ModelDiagnosticResult(
                        modelName = spec.modelName,
                        roleLabel = spec.roleLabel,
                        success = reply.isNotBlank(),
                        latencyMs = latencyMs,
                        errorType = if (reply.isBlank()) AiFailureType.INVALID_JSON else null,
                        technicalMessage = if (reply.isNotBlank()) "Réponse reçue" else "Réponse vide du modèle",
                        responsePreview = reply.take(80).ifBlank { null }
                    )
                )
            } else {
                val safeErr = err!!
                Log.e(
                    TAG,
                    "Diagnostic probe failed on ${spec.modelName} [${safeErr::class.java.simpleName}]",
                    safeErr
                )
                val classified = classifyAiFailure(safeErr, listOf(spec.modelName))
                results.add(
                    ModelDiagnosticResult(
                        modelName = spec.modelName,
                        roleLabel = spec.roleLabel,
                        success = false,
                        latencyMs = latencyMs,
                        errorType = classified.type,
                        httpStatus = classified.httpStatus,
                        technicalMessage = classified.technicalMessage
                    )
                )
            }
        }

        return AiConnectionDiagnosticReport(
            appCheckOk = appCheckOk,
            appCheckDetail = appCheckDetail,
            modelResults = results
        )
    }

    /**
     * Génère un script court (<= 60s) en un appel, ou orchestre automatiquement une timeline
     * séquentielle structurée par plans jusqu'à 10 minutes (600 secondes).
     */
    suspend fun generateViralScript(
        userId: String,
        niche: String,
        topic: String,
        platform: SocialPlatform,
        format: String,
        durationSec: Int,
        tone: String?,
        targetAudience: String?,
        onProgress: (GenerationProgress) -> Unit = {}
    ): ViralScript {
        val boundedDuration = durationSec.coerceIn(15, 600)
        if (boundedDuration <= 60) {
            onProgress(
                GenerationProgress(
                    completedSteps = 0,
                    totalSteps = 1,
                    stepLabel = "Rédaction du script & des 3 hooks...",
                    estimatedRemainingSec = 5
                )
            )
            return generateShortScript(
                userId = userId,
                niche = niche,
                topic = topic,
                platform = platform,
                format = format,
                durationSec = boundedDuration,
                tone = tone,
                targetAudience = targetAudience
            )
        }

        // Mode Timeline longue durée (jusqu'à 10 min / 600s) par découpage en séquences
        val targetSequenceCount = when {
            boundedDuration <= 120 -> 4
            boundedDuration <= 180 -> 5
            boundedDuration <= 300 -> 8
            else -> 12 // 10 minutes => 12 séquences de ~50s (ou 30-50s)
        }
        val batchSize = 2
        val totalBatches = ceil(targetSequenceCount / batchSize.toDouble()).toInt()
        val totalSteps = 1 + totalBatches

        onProgress(
            GenerationProgress(
                completedSteps = 0,
                totalSteps = totalSteps,
                stepLabel = "Planification de la timeline ($targetSequenceCount séquences)...",
                estimatedRemainingSec = totalSteps * 5
            )
        )

        val planPrompt = buildString {
            append("Tu dois structurer une vidéo longue haute rétention de ").append(boundedDuration)
            append(" secondes (~").append(boundedDuration / 60).append(" min).\n")
            append("Niche : ").append(niche).append("\n")
            append("Sujet : ").append(topic).append("\n")
            append("Plateforme : ").append(platform.displayName).append("\n")
            append("Format : ").append(format).append("\n")
            if (!tone.isNullOrBlank()) append("Ton : ").append(tone).append("\n")
            if (!targetAudience.isNullOrBlank()) append("Audience : ").append(targetAudience).append("\n")
            append(
                "\nConsignes : Crée exactement $targetSequenceCount séquences progressives (outline) " +
                    "dont la somme des durationSec vaut environ $boundedDuration secondes, " +
                    "avec relances d'attention régulières pour éviter le décrochage, 3 hooks viraux, CTA, légende et hashtags."
            )
        }

        val planJson = streamJson(
            chain = timelinePlanChain,
            input = content { text(planPrompt) }
        )

        val title = planJson.optString("title", topic).take(160)
        val hooks = planJson.optStringList("hooks").take(3).ifEmpty { listOf(title) }
        val cta = planJson.optString("cta", "Abonne-toi et dis-moi ce que tu en penses en commentaire !").take(500)
        val filmingTips = planJson.optString("filmingTips", "Varie les angles toutes les 20 secondes et ajoute des B-rolls.").take(2000)
        val caption = planJson.optString("caption", topic).take(2200)
        val hashtags = planJson.optStringList("hashtags").take(10)
        val viralScore = planJson.optInt("viralScore", 86).toLong().coerceIn(0L, 100L)

        val rawOutline = planJson.optJSONArray("outline")
        val outlineItems = mutableListOf<Triple<Int, String, Pair<Int, String>>>()
        if (rawOutline != null && rawOutline.length() > 0) {
            for (i in 0 until rawOutline.length()) {
                val item = rawOutline.optJSONObject(i) ?: continue
                val idx = i + 1
                val seqTitle = item.optString("title", "Séquence $idx").take(120)
                val seqDur = item.optInt("durationSec", boundedDuration / targetSequenceCount).coerceIn(15, 90)
                val angle = item.optString("angle", topic).take(300)
                outlineItems.add(Triple(idx, seqTitle, seqDur to angle))
            }
        }
        if (outlineItems.isEmpty()) {
            val perSeq = (boundedDuration / targetSequenceCount).coerceIn(20, 60)
            for (i in 1..targetSequenceCount) {
                outlineItems.add(Triple(i, "Partie $i", perSeq to "$topic — étape $i"))
            }
        }

        val batches = outlineItems.chunked(batchSize)
        val allSequences = mutableListOf<ScriptSequence>()

        batches.forEachIndexed { batchIdx, batch ->
            currentCoroutineContext().ensureActive()
            val stepNum = batchIdx + 1
            onProgress(
                GenerationProgress(
                    completedSteps = stepNum,
                    totalSteps = 1 + batches.size,
                    stepLabel = "Écriture des séquences ${batch.first().first} à ${batch.last().first} / ${outlineItems.size}...",
                    estimatedRemainingSec = ((batches.size - batchIdx) * 5).coerceAtLeast(3)
                )
            )

            val batchPrompt = buildString {
                append("Projet vidéo : \"").append(title).append("\" (niche : ").append(niche).append(").\n")
                append("Format : ").append(format).append(". Plateforme : ").append(platform.displayName).append(".\n")
                if (!tone.isNullOrBlank()) append("Ton : ").append(tone).append(".\n")
                append("Rédige les séquences suivantes prêtes à lire à voix haute sur prompteur :\n")
                batch.forEach { (idx, seqTitle, durAndAngle) ->
                    append("- Séquence #").append(idx)
                        .append(" | Titre : ").append(seqTitle)
                        .append(" | Durée cible : ").append(durAndAngle.first).append("s")
                        .append(" | Angle : ").append(durAndAngle.second).append("\n")
                }
                append("\nPour chaque séquence, adapte la longueur de spokenText (~2.3 mots par seconde) à sa durationSec, et donne une indication visuelle claire (visualDirection).")
            }

            val batchJson = streamJson(
                chain = sequenceBatchChain,
                input = content { text(batchPrompt) }
            )

            val parsedArray = batchJson.optJSONArray("sequences")
            if (parsedArray != null && parsedArray.length() > 0) {
                for (i in 0 until parsedArray.length()) {
                    val obj = parsedArray.optJSONObject(i) ?: continue
                    val fallbackItem = batch.getOrNull(i)
                    allSequences.add(
                        ScriptSequence(
                            index = obj.optInt("index", fallbackItem?.first ?: (allSequences.size + 1)),
                            title = obj.optString("title", fallbackItem?.second ?: "Séquence").take(120),
                            durationSec = obj.optInt("durationSec", fallbackItem?.third?.first ?: 35).coerceIn(10, 120),
                            visualDirection = obj.optString("visualDirection", fallbackItem?.third?.second ?: "Plan face caméra dynamique").take(500),
                            spokenText = obj.optString("spokenText", "").take(3000),
                            filmed = false
                        )
                    )
                }
            } else {
                batch.forEach { (idx, seqTitle, durAndAngle) ->
                    allSequences.add(
                        ScriptSequence(
                            index = idx,
                            title = seqTitle,
                            durationSec = durAndAngle.first,
                            visualDirection = durAndAngle.second,
                            spokenText = durAndAngle.second,
                            filmed = false
                        )
                    )
                }
            }
        }

        val orderedSequences = allSequences
            .sortedBy { it.index }
            .mapIndexed { i, s -> s.copy(index = i + 1) }

        val combinedBody = orderedSequences.joinToString("\n\n") { seq ->
            "[Séquence ${seq.index} • ${seq.durationSec}s — ${seq.title}]\n${seq.spokenText}"
        }.take(24000)

        return ViralScript(
            userId = userId,
            title = title,
            niche = niche.take(120),
            platform = platform.name,
            format = format.take(80),
            durationSec = orderedSequences.sumOf { it.durationSec }.toLong().coerceIn(60L, 600L),
            hooks = hooks,
            body = combinedBody.ifBlank { title },
            cta = cta,
            filmingTips = filmingTips,
            caption = caption,
            hashtags = hashtags,
            sequences = orderedSequences,
            viralScore = viralScore,
            filmed = false
        )
    }

    private suspend fun generateShortScript(
        userId: String,
        niche: String,
        topic: String,
        platform: SocialPlatform,
        format: String,
        durationSec: Int,
        tone: String?,
        targetAudience: String?
    ): ViralScript {
        val promptText = buildString {
            append("Génère un script vidéo viral prêt à être filmé au prompteur.\n")
            append("Niche : ").append(niche).append("\n")
            append("Sujet demandé : ").append(topic).append("\n")
            append("Plateforme cible : ").append(platform.displayName).append("\n")
            append("Format narratif : ").append(format).append("\n")
            append("Durée cible : ").append(durationSec).append(" secondes\n")
            if (!tone.isNullOrBlank()) append("Ton du créateur : ").append(tone).append("\n")
            if (!targetAudience.isNullOrBlank()) append("Audience cible : ").append(targetAudience).append("\n")
            append(
                "\nConsignes : " +
                    "1) Donne exactement 3 hooks percutants (moins de 12 mots chacun) qui arrêtent le scroll. " +
                    "2) Écris le corps du script en phrases courtes, rythmées, prêtes à lire à voix haute sur prompteur (sans didascalies compliquées dans 'body'). " +
                    "3) Mets les conseils visuels/montage/son dans 'filmingTips'. " +
                    "4) Donne un CTA qui déclenche commentaires et abonnements. " +
                    "5) Donne une légende engageante et 6 hashtags pertinents."
            )
        }

        val json = streamJson(
            chain = scriptChain,
            input = content { text(promptText) }
        )

        val title = json.optString("title", topic).take(160)
        val hooks = json.optStringList("hooks").take(3).ifEmpty { listOf(title) }
        val hashtags = json.optStringList("hashtags").take(10)
        val body = json.optString("body", "").take(12000)
        val tips = json.optString("filmingTips", "Cadrage poitrine, bonne lumière, rythme dynamique.").take(2000)

        return ViralScript(
            userId = userId,
            title = title,
            niche = niche.take(120),
            platform = platform.name,
            format = format.take(80),
            durationSec = durationSec.toLong().coerceIn(5L, 600L),
            hooks = hooks,
            body = body,
            cta = json.optString("cta", "Abonne-toi pour ne pas manquer la suite !").take(500),
            filmingTips = tips,
            caption = json.optString("caption", topic).take(2200),
            hashtags = hashtags,
            sequences = listOf(
                ScriptSequence(
                    index = 1,
                    title = "Plan principal",
                    durationSec = durationSec,
                    visualDirection = tips,
                    spokenText = body,
                    filmed = false
                )
            ),
            viralScore = json.optInt("viralScore", 84).toLong().coerceIn(0L, 100L),
            filmed = false
        )
    }

    /**
     * Régénère une séquence précise ou crée une nouvelle séquence d'extension (dans la limite de 10 min).
     */
    suspend fun generateContinuationSequence(
        script: ViralScript,
        sequenceIndex: Int,
        targetDurationSec: Int,
        isExtension: Boolean
    ): ScriptSequence {
        val boundedSec = targetDurationSec.coerceIn(15, 90)
        val existingSeq = script.sequences.getOrNull(sequenceIndex - 1)
        val previousContext = script.sequences
            .take((sequenceIndex - 1).coerceAtLeast(0))
            .takeLast(2)
            .joinToString("\n") { "Séquence ${it.index} (${it.title}): ${it.spokenText.take(220)}" }

        val prompt = buildString {
            append("Projet : \"").append(script.title).append("\" | Niche : ").append(script.niche).append("\n")
            if (isExtension) {
                append("Ajoute une nouvelle séquence de suite (#").append(sequenceIndex)
                    .append(") d'environ ").append(boundedSec).append(" secondes pour prolonger naturellement le script.\n")
            } else {
                append("Réécris et améliore la séquence #").append(sequenceIndex)
                    .append(" (titre actuel : ").append(existingSeq?.title ?: "Séquence").append(") ")
                    .append("pour une durée d'environ ").append(boundedSec).append(" secondes.\n")
            }
            if (previousContext.isNotBlank()) {
                append("\nContexte précédent :\n").append(previousContext).append("\n")
            }
            append("\nDonne un titre court, une indication visuelle claire (visualDirection) et le texte prêt pour le prompteur (spokenText).")
        }

        val json = streamJson(
            chain = singleSequenceChain,
            input = content { text(prompt) }
        )

        return ScriptSequence(
            index = sequenceIndex,
            title = json.optString("title", existingSeq?.title ?: "Séquence $sequenceIndex").take(120),
            durationSec = json.optInt("durationSec", boundedSec).coerceIn(10, 120),
            visualDirection = json.optString("visualDirection", "Plan face caméra dynamique + texte à l'écran").take(500),
            spokenText = json.optString("spokenText", existingSeq?.spokenText ?: script.title).take(3000),
            filmed = false
        )
    }

    suspend fun analyzeVideoOrScript(
        userId: String,
        sourceTitle: String,
        platform: SocialPlatform,
        mode: AnalysisMode,
        scriptOrContext: String,
        keyframes: List<Bitmap>,
        videoDurationSec: Int?
    ): VideoAnalysis {
        val promptContent = content {
            keyframes.forEach { bitmap ->
                image(bitmap)
            }
            text(
                buildString {
                    append("Analyse cette création destinée à ").append(platform.displayName).append(".\n")
                    append("Mode : ").append(if (mode == AnalysisMode.VIDEO) "Vidéo (images clés extraites)" else "Script / Idée").append("\n")
                    if (videoDurationSec != null && videoDurationSec > 0) {
                        append("Durée de la vidéo : ").append(videoDurationSec).append(" secondes.\n")
                    }
                    if (scriptOrContext.isNotBlank()) {
                        append("Texte / contexte fourni par le créateur :\n").append(scriptOrContext).append("\n")
                    }
                    append(
                        "\nÉvalue honnêtement et concrètement ce qui fonctionne, puis dis exactement quoi améliorer " +
                            "(cadrage, visuels d'accroche, rythme, structure du hook, texte à l'écran, rétention, CTA). " +
                            "Réécris un hook d'ouverture irrésistible de moins de 15 mots et propose une légende + hashtags optimisés."
                    )
                }
            )
        }

        val json = streamJson(
            chain = analysisChain,
            input = promptContent
        )

        return VideoAnalysis(
            userId = userId,
            sourceTitle = sourceTitle.trim().take(160).ifBlank { "Audit créateur" },
            platform = platform.name,
            analysisMode = mode.name,
            overallScore = json.optInt("overallScore", 72).toLong().coerceIn(0L, 100L),
            hookScore = json.optInt("hookScore", 70).toLong().coerceIn(0L, 100L),
            retentionScore = json.optInt("retentionScore", 72).toLong().coerceIn(0L, 100L),
            shareScore = json.optInt("shareScore", 74).toLong().coerceIn(0L, 100L),
            strengths = json.optStringList("strengths").take(6),
            improvements = json.optStringList("improvements").take(6),
            rewrittenHook = json.optString("rewrittenHook", "Arrête de scroller : voici ce que personne ne te dit.").take(500),
            optimizedCaption = json.optString("optimizedCaption", sourceTitle).take(2200),
            hashtags = json.optStringList("hashtags").take(10)
        )
    }

    suspend fun generateMultiPlatformCaptions(
        topicOrScript: String,
        niche: String
    ): MultiPlatformCaptions {
        val prompt = buildString {
            append("À partir de ce contenu vidéo (niche : ").append(niche).append("), ")
            append("génère des légendes + hashtags adaptés aux codes de chaque plateforme :\n\n")
            append(topicOrScript.take(3000))
        }

        val json = streamJson(
            chain = captionsChain,
            input = content { text(prompt) }
        )

        return MultiPlatformCaptions(
            tiktok = json.optString("tiktok", ""),
            instagram = json.optString("instagram", ""),
            youtubeTitle = json.optString("youtubeTitle", ""),
            youtubeDesc = json.optString("youtubeDesc", ""),
            facebook = json.optString("facebook", "")
        )
    }

    suspend fun generateVideoSeoPack(
        topicOrScript: String,
        niche: String,
        domain: String = SeoSerpEngine.DEFAULT_DOMAIN
    ): VideoSeoPack {
        val prompt = buildString {
            append("Tu es un consultant SEO & Google SERP expert en vidéo sociale.\n")
            append("Niche : ").append(niche).append("\n")
            append("Contenu ou sujet vidéo :\n").append(topicOrScript.take(2500)).append("\n\n")
            append(
                "Génère les métadonnées SEO exactes pour viser le haut de la SERP Google et la recherche YouTube/TikTok : " +
                    "1) seoTitle (45-60 caractères avec le mot-clé principal au début), " +
                    "2) metaDescription (135-158 caractères orientée taux de clic), " +
                    "3) primaryKeyword, 4) 5 longTailKeywords tapées par les internautes, 5) slug URL propre."
            )
        }

        val json = streamJson(
            chain = videoSeoChain,
            input = content { text(prompt) }
        )

        val seoTitle = json.optString("seoTitle", topicOrScript.take(58)).trim().take(65)
        val metaDesc = json.optString("metaDescription", topicOrScript.take(155)).trim().take(165)
        val primaryKw = json.optString("primaryKeyword", niche).trim().take(80)
        val longTail = json.optStringList("longTailKeywords").take(6)
        val slug = SeoSerpEngine.slugify(json.optString("slug", seoTitle))

        return VideoSeoPack(
            seoTitle = seoTitle,
            metaDescription = metaDesc,
            primaryKeyword = primaryKw,
            longTailKeywords = longTail,
            slug = slug,
            jsonLdVideoObject = SeoSerpEngine.buildVideoObjectJsonLd(
                title = seoTitle,
                description = metaDesc,
                keywords = listOf(primaryKw) + longTail,
                domain = domain
            )
        )
    }

    suspend fun analyzeSocialAccount(
        userId: String,
        input: AccountMetricsInput
    ): AccountAuditResult {
        val parsed = GrowthProjectionEngine.parseSocialAccountInput(
            rawInput = input.accountInput,
            fallbackPlatform = input.platform
        )
        val effectivePlatform = parsed.platform
        val platformSignals = when (effectivePlatform) {
            SocialPlatform.TIKTOK -> "rétention 3s, accroche visuelle/sonore, rewatch/boucle, rythme de coupe"
            SocialPlatform.YOUTUBE -> "CTR titre/miniature, Watch Time moyen, synergie YouTube Shorts vs vidéos longues (3-10 min)"
            SocialPlatform.INSTAGRAM -> "partages en DM, taux de sauvegardes, carrousels éducatifs vs Reels d'acquisition"
            SocialPlatform.FACEBOOK -> "partages communautaires, vidéos natives (>1-4 min), commentaires/débats sans lien externe pénalisant"
        }

        val prompt = buildString {
            append("Réalise un audit stratégique complet du compte créateur suivant.\n")
            append("Plateforme cible : ").append(effectivePlatform.displayName).append("\n")
            append("Identifiant / @handle : ").append(parsed.handle).append("\n")
            if (!parsed.canonicalUrl.isNullOrBlank()) {
                append("URL du compte : ").append(parsed.canonicalUrl).append("\n")
            }
            if (input.nicheOrTheme.isNotBlank()) {
                append("Niche / Thématique : ").append(input.nicheOrTheme.trim()).append("\n")
            }
            append("\nMétriques fournies par le créateur :\n")
            append("- Abonnés actuels : ").append(input.followers?.toString() ?: "Non renseigné (propose une estimation de départ cohérente)").append("\n")
            append("- Vues moyennes par contenu : ").append(input.avgViewsPerPost?.toString() ?: "Non renseigné (estime de façon réaliste)").append("\n")
            append("- Fréquence actuelle (posts/semaine) : ").append(input.postsPerWeek?.toString() ?: "Non renseigné").append("\n")
            append("- Taux d'engagement (%) : ").append(input.engagementRatePercent?.toString() ?: "Non renseigné").append("\n")
            if (input.dominantFormats.isNotEmpty()) {
                append("- Formats dominants : ").append(input.dominantFormats.joinToString(", ")).append("\n")
            }
            append("\nSignaux prioritaires à évaluer pour ").append(effectivePlatform.shortLabel)
                .append(" : ").append(platformSignals).append(".\n")
            val targetLang = java.util.Locale.getDefault().displayLanguage.ifBlank { "English" }
            append(
                "Sois réaliste, structuré et actionnable dans la langue de la niche/thématique " +
                    "(ou en $targetLang si neutre) : identifie points forts, " +
                    "blocages précis, opportunités propres à ${effectivePlatform.shortLabel}, " +
                    "cadence recommandée (3 à 7/sem), 3 angles éditoriaux filmables immédiatement, " +
                    "plan d'action priorisé et résumé Avant / Après BlowUp Studio."
            )
        }

        val json = streamJson(
            chain = accountAuditChain,
            input = content { text(prompt) }
        )

        val followersVal = input.followers ?: json.optLong("estimatedFollowers", 1_500L).coerceAtLeast(100L)
        val avgViewsVal = input.avgViewsPerPost ?: json.optLong("estimatedAvgViews", 650L).coerceAtLeast(100L)
        val cadenceVal = (input.postsPerWeek ?: json.optInt("estimatedPostsPerWeek", 2)).coerceIn(1, 14)
        val engagementVal = (input.engagementRatePercent ?: json.optDouble("estimatedEngagementPercent", 3.1))
            .coerceIn(0.4, 25.0)

        val overall = json.optInt("overallScore", 62).coerceIn(15, 96)
        val projectedAfter = json.optInt("projectedPostAuditScore", overall)
            .coerceIn(0, 100)

        return AccountAuditResult(
            userId = userId,
            platform = effectivePlatform.name,
            accountIdentifier = input.accountInput.trim().ifBlank { parsed.handle },
            displayHandle = parsed.handle,
            accountUrl = parsed.canonicalUrl,
            nicheOrTheme = input.nicheOrTheme.trim().ifBlank { "Créateur ${effectivePlatform.shortLabel}" },
            isDemoExample = false,
            handleSource = parsed.handleSource.name,
            followers = followersVal,
            avgViewsPerPost = avgViewsVal,
            postsPerWeek = cadenceVal,
            engagementRatePercent = engagementVal,
            dominantFormats = input.dominantFormats.ifEmpty {
                GrowthProjectionEngine.availableFormatsFor(effectivePlatform).take(2)
            },
            followersSource = if (input.followers != null) MetricSource.USER_MEASURED.name else MetricSource.AI_ESTIMATED.name,
            viewsSource = if (input.avgViewsPerPost != null) MetricSource.USER_MEASURED.name else MetricSource.AI_ESTIMATED.name,
            frequencySource = if (input.postsPerWeek != null) MetricSource.USER_MEASURED.name else MetricSource.AI_ESTIMATED.name,
            engagementSource = if (input.engagementRatePercent != null) MetricSource.USER_MEASURED.name else MetricSource.AI_ESTIMATED.name,
            overallScore = overall,
            hookRetentionScore = json.optInt("hookRetentionScore", (overall - 6).coerceIn(10, 95)).coerceIn(0, 100),
            formatFitScore = json.optInt("formatFitScore", overall).coerceIn(0, 100),
            consistencyScore = json.optInt("consistencyScore", (cadenceVal * 14).coerceIn(20, 95)).coerceIn(0, 100),
            conversionScore = json.optInt("conversionScore", (overall - 4).coerceIn(10, 95)).coerceIn(0, 100),
            projectedPostAuditScore = projectedAfter,
            strengths = json.optStringList("strengths").take(5),
            growthBlockers = json.optStringList("growthBlockers").take(5),
            platformOpportunities = json.optStringList("platformOpportunities").take(5),
            recommendedFormats = json.optStringList("recommendedFormats").take(4),
            recommendedCadencePerWeek = json.optInt("recommendedCadencePerWeek", 5).coerceIn(3, 7),
            editorialAngles = json.optStringList("editorialAngles").take(4),
            priorityActionPlan = json.optStringList("priorityActionPlan").take(5),
            beforeSummary = json.optString(
                "beforeSummary",
                "Cadence de $cadenceVal/semaine et rétention perfectible sans structure d'accroche claire."
            ).take(400),
            afterSummary = json.optString(
                "afterSummary",
                "Plan priorisé à ${json.optInt("recommendedCadencePerWeek", 5)}/semaine avec formats natifs optimisés."
            ).take(400)
        )
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val array: JSONArray = optJSONArray(key) ?: return emptyList()
        return (0 until array.length())
            .mapNotNull { idx -> array.optString(idx).takeIf { it.isNotBlank() } }
    }
}
