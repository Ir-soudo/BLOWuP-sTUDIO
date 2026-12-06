package com.example.data.model

enum class SocialPlatform(
    val displayName: String,
    val shortLabel: String,
    val packageNames: List<String>
) {
    TIKTOK(
        displayName = "TikTok",
        shortLabel = "TikTok",
        packageNames = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
    ),
    YOUTUBE(
        displayName = "YouTube Shorts",
        shortLabel = "YouTube",
        packageNames = listOf("com.google.android.youtube")
    ),
    INSTAGRAM(
        displayName = "Instagram Reels",
        shortLabel = "Instagram",
        packageNames = listOf("com.instagram.android")
    ),
    FACEBOOK(
        displayName = "Facebook Reels",
        shortLabel = "Facebook",
        packageNames = listOf("com.facebook.katana")
    );

    companion object {
        fun fromRaw(raw: String?): SocialPlatform =
            entries.firstOrNull { it.name == raw } ?: TIKTOK
    }
}

enum class AnalysisMode {
    VIDEO,
    SCRIPT;

    companion object {
        fun fromRaw(raw: String?): AnalysisMode =
            entries.firstOrNull { it.name == raw } ?: SCRIPT
    }
}

enum class CameraQualityPreset(
    val label: String,
    val subtitle: String,
    val targetBitrateBps: Int?
) {
    AUTO_MAX(
        label = "Auto Max",
        subtitle = "Meilleure qualité détectée",
        targetBitrateBps = null
    ),
    ULTRA_8K(
        label = "Ultra / 8K",
        subtitle = "8K si supporté, sinon 4K/FHD",
        targetBitrateBps = 50_000_000
    ),
    UHD_4K(
        label = "4K UHD",
        subtitle = "3840×2160",
        targetBitrateBps = 35_000_000
    ),
    FHD_1080(
        label = "Full HD",
        subtitle = "1920×1080",
        targetBitrateBps = 16_000_000
    ),
    HD_720(
        label = "HD 720p",
        subtitle = "1280×720 léger",
        targetBitrateBps = 8_000_000
    )
}

data class ScriptSequence(
    val index: Int = 1,
    val title: String = "",
    val durationSec: Int = 30,
    val visualDirection: String = "",
    val spokenText: String = "",
    val filmed: Boolean = false
)

data class GenerationProgress(
    val completedSteps: Int,
    val totalSteps: Int,
    val stepLabel: String,
    val estimatedRemainingSec: Int
)

data class CreatorProfile(
    val id: String = "",
    val userId: String = "",
    val niche: String = "Créateur Lifestyle & Astuces",
    val primaryPlatform: String = SocialPlatform.TIKTOK.name,
    val targetAudience: String? = null,
    val creatorTone: String? = null,
    val weeklyGoal: Long? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class ViralScript(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val niche: String = "",
    val platform: String = SocialPlatform.TIKTOK.name,
    val format: String = "",
    val durationSec: Long = 45L,
    val hooks: List<String> = emptyList(),
    val body: String = "",
    val cta: String = "",
    val filmingTips: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val sequences: List<ScriptSequence> = emptyList(),
    val viralScore: Long = 80L,
    val filmed: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    fun teleprompterText(): String {
        val mainHook = hooks.firstOrNull().orEmpty()
        if (sequences.isNotEmpty()) {
            return buildString {
                if (mainHook.isNotBlank()) {
                    append(mainHook.trim())
                    append("\n\n")
                }
                sequences.forEachIndexed { idx, seq ->
                    if (seq.title.isNotBlank()) {
                        append("[Séquence ${idx + 1} • ${seq.durationSec}s — ${seq.title.trim()}]\n")
                    }
                    if (seq.spokenText.isNotBlank()) {
                        append(seq.spokenText.trim())
                        append("\n\n")
                    }
                }
                if (cta.isNotBlank()) {
                    append(cta.trim())
                }
            }.trim()
        }

        return buildString {
            if (mainHook.isNotBlank()) {
                append(mainHook.trim())
                append("\n\n")
            }
            append(body.trim())
            if (cta.isNotBlank()) {
                append("\n\n")
                append(cta.trim())
            }
        }
    }

    fun totalTimelineDurationSec(): Int =
        if (sequences.isNotEmpty()) sequences.sumOf { it.durationSec } else durationSec.toInt()

    fun fullCaptionWithHashtags(): String {
        val tags = hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" }
        return if (tags.isBlank()) caption else "$caption\n\n$tags"
    }
}

data class VideoAnalysis(
    val id: String = "",
    val userId: String = "",
    val sourceTitle: String = "",
    val platform: String = SocialPlatform.TIKTOK.name,
    val analysisMode: String = AnalysisMode.SCRIPT.name,
    val overallScore: Long = 0L,
    val hookScore: Long = 0L,
    val retentionScore: Long = 0L,
    val shareScore: Long = 0L,
    val strengths: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val rewrittenHook: String = "",
    val optimizedCaption: String = "",
    val hashtags: List<String> = emptyList(),
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    fun fullCaptionWithHashtags(): String {
        val tags = hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" }
        return if (tags.isBlank()) optimizedCaption else "$optimizedCaption\n\n$tags"
    }
}

data class LocalRecordedVideo(
    val uriString: String,
    val title: String,
    val durationMs: Long,
    val timestampMs: Long
)

data class MultiPlatformCaptions(
    val tiktok: String,
    val instagram: String,
    val youtubeTitle: String,
    val youtubeDesc: String,
    val facebook: String
)
