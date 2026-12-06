package com.example.data.model

enum class MetricSource(
    val badgeLabel: String,
    val detailLabel: String
) {
    USER_MEASURED(
        badgeLabel = "Saisie réelle",
        detailLabel = "Donnée saisie ou confirmée par toi"
    ),
    URL_PARSED(
        badgeLabel = "Détecté URL",
        detailLabel = "Extrait automatiquement de l'URL ou du @handle"
    ),
    AI_ESTIMATED(
        badgeLabel = "Estimation IA",
        detailLabel = "Estimé par l'IA faute de donnée publique/saisie"
    ),
    DEMO_SIMULATED(
        badgeLabel = "Exemple démo",
        detailLabel = "Jeu de données simulé à titre d'illustration"
    );

    companion object {
        fun fromRaw(raw: String?): MetricSource =
            entries.firstOrNull { it.name == raw } ?: AI_ESTIMATED
    }
}

enum class GrowthScenario(
    val label: String,
    val subtitle: String
) {
    CONSERVATIVE(
        label = "Conservateur",
        subtitle = "Progression prudente sans pic viral"
    ),
    REALISTIC(
        label = "Réaliste",
        subtitle = "Application régulière du plan BlowUp"
    ),
    DYNAMIC(
        label = "Dynamique",
        subtitle = "Forte rétention + effet boule de neige"
    )
}

data class AccountMetricsInput(
    val platform: SocialPlatform,
    val accountInput: String,
    val nicheOrTheme: String,
    val followers: Long?,
    val avgViewsPerPost: Long?,
    val postsPerWeek: Int?,
    val engagementRatePercent: Double?,
    val dominantFormats: List<String>
)

data class ParsedAccountIdentity(
    val platform: SocialPlatform,
    val handle: String,
    val canonicalUrl: String?,
    val platformAutoDetected: Boolean,
    val handleSource: MetricSource
)

data class AccountAuditResult(
    val id: String = "",
    val userId: String = "",
    val platform: String = SocialPlatform.TIKTOK.name,
    val accountIdentifier: String = "",
    val displayHandle: String = "",
    val accountUrl: String? = null,
    val nicheOrTheme: String = "",
    val isDemoExample: Boolean = false,
    val handleSource: String = MetricSource.USER_MEASURED.name,
    val followers: Long = 0L,
    val avgViewsPerPost: Long = 0L,
    val postsPerWeek: Int = 3,
    val engagementRatePercent: Double = 3.2,
    val dominantFormats: List<String> = emptyList(),
    val followersSource: String = MetricSource.AI_ESTIMATED.name,
    val viewsSource: String = MetricSource.AI_ESTIMATED.name,
    val frequencySource: String = MetricSource.AI_ESTIMATED.name,
    val engagementSource: String = MetricSource.AI_ESTIMATED.name,
    val overallScore: Int = 65,
    val hookRetentionScore: Int = 60,
    val formatFitScore: Int = 62,
    val consistencyScore: Int = 55,
    val conversionScore: Int = 58,
    val projectedPostAuditScore: Int = 86,
    val strengths: List<String> = emptyList(),
    val growthBlockers: List<String> = emptyList(),
    val platformOpportunities: List<String> = emptyList(),
    val recommendedFormats: List<String> = emptyList(),
    val recommendedCadencePerWeek: Int = 5,
    val editorialAngles: List<String> = emptyList(),
    val priorityActionPlan: List<String> = emptyList(),
    val beforeSummary: String = "",
    val afterSummary: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class GrowthHorizonPoint(
    val day: Int,
    val projectedFollowers: Long,
    val projectedCumulativeViews: Long,
    val projectedAvgViewsPerPost: Long
)

data class ScenarioProjection(
    val scenario: GrowthScenario,
    val points: List<GrowthHorizonPoint>,
    val followersAt7d: Long,
    val followersAt30d: Long,
    val followersAt90d: Long,
    val cumulativeViewsAt7d: Long,
    val cumulativeViewsAt30d: Long,
    val cumulativeViewsAt90d: Long,
    val avgViewsPerPostAt90d: Long,
    val weeklyFollowerGain: Long,
    val monthlyFollowerGain: Long,
    val weeklyViewsGain: Long,
    val viewsGainPerPost: Long,
    val nextMilestoneFollowers: Long,
    val estimatedDaysToMilestone: Int?
)

data class VelocityLever(
    val title: String,
    val impactLabel: String,
    val speedMultiplierLabel: String,
    val description: String
)

data class GrowthProjectionSummary(
    val platform: SocialPlatform,
    val startingFollowers: Long,
    val startingAvgViews: Long,
    val postsPerWeek: Int,
    val executionQualityPercent: Int,
    val scenarios: List<ScenarioProjection>,
    val topLevers: List<VelocityLever>,
    val disclaimer: String
)
