package com.example.data.ai

import com.google.firebase.ai.type.ThinkingLevel

data class AiModelSpec(
    val modelName: String,
    val defaultThinkingLevel: ThinkingLevel?,
    val timeoutMs: Long,
    val roleLabel: String
)

/**
 * Catalogue centralisé des modèles Firebase AI Logic utilisés par BlowUp Studio.
 * Chaîne de 3 modèles maximum vérifiée selon la documentation officielle Firebase AI Logic :
 * https://firebase.google.com/docs/ai-logic/models
 */
object AiModelCatalog {
    const val PRIMARY_MODEL = "gemini-4-hydrogen"
    const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    const val ULTIMATE_FALLBACK_MODEL = "gemini-3.8-flash"

    val MODEL_CHAIN: List<AiModelSpec> = listOf(
        AiModelSpec(
            modelName = PRIMARY_MODEL,
            defaultThinkingLevel = ThinkingLevel.LOW,
            timeoutMs = 25_000L,
            roleLabel = "Principal"
        ),
        AiModelSpec(
            modelName = FALLBACK_MODEL,
            defaultThinkingLevel = ThinkingLevel.MINIMAL,
            timeoutMs = 30_000L,
            roleLabel = "Secours"
        ),
        AiModelSpec(
            modelName = ULTIMATE_FALLBACK_MODEL,
            defaultThinkingLevel = ThinkingLevel.LOW,
            timeoutMs = 35_000L,
            roleLabel = "Ultime secours"
        )
    )
}
