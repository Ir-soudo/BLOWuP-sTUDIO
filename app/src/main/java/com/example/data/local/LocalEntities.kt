package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.data.model.AccountAuditResult
import com.example.data.model.CreatorProfile
import com.example.data.model.MetricSource
import com.example.data.model.ScriptSequence
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoAnalysis
import com.example.data.model.ViralScript
import org.json.JSONArray
import org.json.JSONObject

class StringListConverter {
    @TypeConverter
    fun fromList(items: List<String>?): String {
        val array = JSONArray()
        items.orEmpty().forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun toList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { idx ->
                array.optString(idx).takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

class ScriptSequenceListConverter {
    @TypeConverter
    fun fromSequenceList(items: List<ScriptSequence>?): String {
        val array = JSONArray()
        items.orEmpty().forEach { seq ->
            array.put(
                JSONObject().apply {
                    put("index", seq.index)
                    put("title", seq.title)
                    put("durationSec", seq.durationSec)
                    put("visualDirection", seq.visualDirection)
                    put("spokenText", seq.spokenText)
                    put("filmed", seq.filmed)
                }
            )
        }
        return array.toString()
    }

    @TypeConverter
    fun toSequenceList(raw: String?): List<ScriptSequence> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                ScriptSequence(
                    index = obj.optInt("index", idx + 1),
                    title = obj.optString("title", ""),
                    durationSec = obj.optInt("durationSec", 30).coerceIn(5, 180),
                    visualDirection = obj.optString("visualDirection", ""),
                    spokenText = obj.optString("spokenText", ""),
                    filmed = obj.optBoolean("filmed", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Entity(
    tableName = "user_accounts",
    indices = [Index(value = ["identifierNormalized"], unique = true)]
)
data class UserAccountEntity(
    @PrimaryKey val uid: String,
    val identifierNormalized: String,
    val emailOrUsername: String,
    val displayName: String,
    val passwordSaltBase64: String,
    val passwordHashBase64: String,
    val createdAtMs: Long
)

@Entity(tableName = "creator_profiles")
data class CreatorProfileEntity(
    @PrimaryKey val userId: String,
    val niche: String,
    val primaryPlatform: String,
    val targetAudience: String?,
    val creatorTone: String?,
    val weeklyGoal: Long?,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): CreatorProfile = CreatorProfile(
        id = userId,
        userId = userId,
        niche = niche,
        primaryPlatform = primaryPlatform,
        targetAudience = targetAudience,
        creatorTone = creatorTone,
        weeklyGoal = weeklyGoal,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}

@Entity(
    tableName = "viral_scripts",
    indices = [Index(value = ["userId", "createdAtMs"])]
)
data class ViralScriptEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val niche: String,
    val platform: String,
    val format: String,
    val durationSec: Long,
    val hooks: List<String>,
    val body: String,
    val cta: String,
    val filmingTips: String,
    val caption: String,
    val hashtags: List<String>,
    val sequences: List<ScriptSequence> = emptyList(),
    val viralScore: Long,
    val filmed: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): ViralScript = ViralScript(
        id = id,
        userId = userId,
        title = title,
        niche = niche,
        platform = platform,
        format = format,
        durationSec = durationSec,
        hooks = hooks,
        body = body,
        cta = cta,
        filmingTips = filmingTips,
        caption = caption,
        hashtags = hashtags,
        sequences = sequences,
        viralScore = viralScore,
        filmed = filmed,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}

@Entity(
    tableName = "video_analyses",
    indices = [Index(value = ["userId", "createdAtMs"])]
)
data class VideoAnalysisEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val sourceTitle: String,
    val platform: String,
    val analysisMode: String,
    val overallScore: Long,
    val hookScore: Long,
    val retentionScore: Long,
    val shareScore: Long,
    val strengths: List<String>,
    val improvements: List<String>,
    val rewrittenHook: String,
    val optimizedCaption: String,
    val hashtags: List<String>,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): VideoAnalysis = VideoAnalysis(
        id = id,
        userId = userId,
        sourceTitle = sourceTitle,
        platform = platform,
        analysisMode = analysisMode,
        overallScore = overallScore,
        hookScore = hookScore,
        retentionScore = retentionScore,
        shareScore = shareScore,
        strengths = strengths,
        improvements = improvements,
        rewrittenHook = rewrittenHook,
        optimizedCaption = optimizedCaption,
        hashtags = hashtags,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}

@Entity(
    tableName = "social_account_audits",
    indices = [Index(value = ["userId", "createdAtMs"])]
)
data class SocialAccountAuditEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val platform: String,
    val accountIdentifier: String,
    val displayHandle: String,
    val accountUrl: String?,
    val nicheOrTheme: String,
    val handleSource: String,
    val followers: Long,
    val avgViewsPerPost: Long,
    val postsPerWeek: Int,
    val engagementRatePercent: Double,
    val dominantFormats: List<String>,
    val followersSource: String,
    val viewsSource: String,
    val frequencySource: String,
    val engagementSource: String,
    val overallScore: Int,
    val hookRetentionScore: Int,
    val formatFitScore: Int,
    val consistencyScore: Int,
    val conversionScore: Int,
    val projectedPostAuditScore: Int,
    val strengths: List<String>,
    val growthBlockers: List<String>,
    val platformOpportunities: List<String>,
    val recommendedFormats: List<String>,
    val recommendedCadencePerWeek: Int,
    val editorialAngles: List<String>,
    val priorityActionPlan: List<String>,
    val beforeSummary: String,
    val afterSummary: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): AccountAuditResult = AccountAuditResult(
        id = id,
        userId = userId,
        platform = SocialPlatform.fromRaw(platform).name,
        accountIdentifier = accountIdentifier,
        displayHandle = displayHandle,
        accountUrl = accountUrl,
        nicheOrTheme = nicheOrTheme,
        isDemoExample = false,
        handleSource = MetricSource.fromRaw(handleSource).name,
        followers = followers,
        avgViewsPerPost = avgViewsPerPost,
        postsPerWeek = postsPerWeek,
        engagementRatePercent = engagementRatePercent,
        dominantFormats = dominantFormats,
        followersSource = MetricSource.fromRaw(followersSource).name,
        viewsSource = MetricSource.fromRaw(viewsSource).name,
        frequencySource = MetricSource.fromRaw(frequencySource).name,
        engagementSource = MetricSource.fromRaw(engagementSource).name,
        overallScore = overallScore,
        hookRetentionScore = hookRetentionScore,
        formatFitScore = formatFitScore,
        consistencyScore = consistencyScore,
        conversionScore = conversionScore,
        projectedPostAuditScore = projectedPostAuditScore,
        strengths = strengths,
        growthBlockers = growthBlockers,
        platformOpportunities = platformOpportunities,
        recommendedFormats = recommendedFormats,
        recommendedCadencePerWeek = recommendedCadencePerWeek,
        editorialAngles = editorialAngles,
        priorityActionPlan = priorityActionPlan,
        beforeSummary = beforeSummary,
        afterSummary = afterSummary,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}
