package com.example.data.ai

import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.IdentityHashMap

enum class AiFailureType {
    APP_CHECK,
    PERMISSION_DENIED_403,
    MODEL_NOT_FOUND_404,
    QUOTA_429,
    SERVER_5XX,
    NETWORK,
    FIREBASE_INIT,
    INVALID_JSON,
    TIMEOUT,
    UNKNOWN
}

data class AiFailureInfo(
    val type: AiFailureType,
    val httpStatus: Int? = null,
    val technicalMessage: String,
    val attemptedModels: List<String> = emptyList()
) {
    fun formatUserMessage(includeDiagnosticCode: Boolean = true): String {
        val base = when (type) {
            AiFailureType.FIREBASE_INIT ->
                "Configuration Firebase absente ou invalide sur cet appareil. Mets l'application à jour ou réessaie plus tard."

            AiFailureType.APP_CHECK ->
                "Vérification de sécurité App Check refusée par Firebase. Assure-toi d'utiliser la version officielle signée ou réessaie."

            AiFailureType.PERMISSION_DENIED_403 ->
                "Accès refusé par le service IA (autorisation ou clé API non autorisée pour ce projet)."

            AiFailureType.MODEL_NOT_FOUND_404 -> {
                if (attemptedModels.isNotEmpty()) {
                    "Modèle IA introuvable sur le serveur (essayés : ${attemptedModels.joinToString(" -> ")})."
                } else {
                    "Modèle IA introuvable sur le serveur."
                }
            }

            AiFailureType.QUOTA_429 ->
                "Quota ou limite de requêtes IA temporairement atteinte. Patiente quelques secondes puis réessaie."

            AiFailureType.SERVER_5XX ->
                "Le service Firebase AI rencontre une surcharge temporaire. Réessaie dans un instant."

            AiFailureType.NETWORK ->
                "Connexion internet indisponible ou instable. Vérifie ton réseau puis réessaie."

            AiFailureType.INVALID_JSON ->
                "La réponse reçue de l'IA est incomplète ou mal structurée. Réessaie."

            AiFailureType.TIMEOUT ->
                "Le service IA met trop de temps à répondre (délai dépassé). Réessaie."

            AiFailureType.UNKNOWN ->
                "Une erreur inattendue est survenue lors de l'appel IA. Réessaie."
        }
        return if (includeDiagnosticCode) {
            val httpLabel = httpStatus?.toString() ?: "N/A"
            "$base\nCode : ${type.name} / $httpLabel"
        } else {
            base
        }
    }
}

class AiFailureException(
    val failure: AiFailureInfo,
    cause: Throwable? = null
) : IllegalStateException(failure.formatUserMessage(), cause)

data class ModelDiagnosticResult(
    val modelName: String,
    val roleLabel: String,
    val success: Boolean,
    val latencyMs: Long,
    val errorType: AiFailureType? = null,
    val httpStatus: Int? = null,
    val technicalMessage: String,
    val responsePreview: String? = null
)

data class AiConnectionDiagnosticReport(
    val appCheckOk: Boolean,
    val appCheckDetail: String,
    val modelResults: List<ModelDiagnosticResult>
)

private val HTTP_STATUS_REGEX = Regex("\\b(400|401|403|404|429|500|502|503|504)\\b")

internal fun collectThrowableChain(root: Throwable): List<Throwable> {
    val visited = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
    val chain = mutableListOf<Throwable>()
    var current: Throwable? = root
    while (current != null && visited.add(current)) {
        chain.add(current)
        current = current.cause
    }
    return chain
}

internal fun extractHttpStatus(combinedMessage: String): Int? =
    HTTP_STATUS_REGEX.findAll(combinedMessage)
        .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
        .firstOrNull()

internal fun isThinkingConfigUnsupportedError(throwable: Throwable): Boolean {
    val chain = collectThrowableChain(throwable)
    val combined = chain.joinToString(" | ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }.lowercase()
    val status = extractHttpStatus(combined)
    val mentionsThinking = "thinking" in combined ||
        "thinking_level" in combined ||
        "thinkinglevel" in combined ||
        "thinking_config" in combined ||
        "thinkingconfig" in combined
    return mentionsThinking && (status == 400 || "invalid" in combined || "unsupported" in combined || "not supported" in combined)
}

fun classifyAiFailure(
    throwable: Throwable,
    attemptedModels: List<String> = emptyList()
): AiFailureInfo {
    val chain = collectThrowableChain(throwable)

    chain.filterIsInstance<AiFailureException>().firstOrNull()?.let { existing ->
        val mergedModels = if (attemptedModels.isNotEmpty()) {
            (existing.failure.attemptedModels + attemptedModels).distinct()
        } else {
            existing.failure.attemptedModels
        }
        return existing.failure.copy(attemptedModels = mergedModels)
    }

    val technicalDetail = chain.joinToString(" <- ") { node ->
        val cls = node::class.java.simpleName
        val msg = node.message?.trim().orEmpty()
        if (msg.isNotEmpty()) "$cls: $msg" else cls
    }.take(600)

    val combinedLower = technicalDetail.lowercase()
    val httpStatus = extractHttpStatus(combinedLower)

    val type = when {
        "default firebaseapp is not initialized" in combinedLower ||
            "firebaseapp" in combinedLower && ("not initialized" in combinedLower || "non initialis" in combinedLower) ||
            "configuration firebase absente" in combinedLower ||
            "google-services.json" in combinedLower ->
            AiFailureType.FIREBASE_INIT

        "app check" in combinedLower ||
            "appcheck" in combinedLower ||
            "app_check" in combinedLower ||
            "firebaseappcheck" in combinedLower ||
            "x-firebase-appcheck" in combinedLower ||
            "attestation" in combinedLower ||
            "recaptcha" in combinedLower ->
            AiFailureType.APP_CHECK

        httpStatus == 403 || httpStatus == 401 ||
            "permission_denied" in combinedLower ||
            "permission denied" in combinedLower ||
            "api_key_invalid" in combinedLower ||
            "api key not valid" in combinedLower ||
            "forbidden" in combinedLower ||
            "unauthorized" in combinedLower ->
            AiFailureType.PERMISSION_DENIED_403

        httpStatus == 404 ||
            "model not found" in combinedLower ||
            "unknown model" in combinedLower ||
            ("not found" in combinedLower && ("model" in combinedLower || "gemini" in combinedLower)) ||
            "is not found for api version" in combinedLower ->
            AiFailureType.MODEL_NOT_FOUND_404

        chain.any { it is QuotaExceededException } ||
            httpStatus == 429 ||
            "resource_exhausted" in combinedLower ||
            "resource exhausted" in combinedLower ||
            "quota" in combinedLower ||
            "rate limit" in combinedLower ||
            "too many requests" in combinedLower ->
            AiFailureType.QUOTA_429

        chain.any { it is TimeoutCancellationException || it is RequestTimeoutException || it is SocketTimeoutException } ||
            httpStatus == 504 ||
            "deadline exceeded" in combinedLower ||
            "deadline_exceeded" in combinedLower ||
            "timed out" in combinedLower ->
            AiFailureType.TIMEOUT

        chain.any { it is UnknownHostException || it is ConnectException || it is NoRouteToHostException } ||
            "unable to resolve host" in combinedLower ||
            "failed to connect" in combinedLower ||
            "network is unreachable" in combinedLower ||
            "network error" in combinedLower ||
            "software caused connection abort" in combinedLower ->
            AiFailureType.NETWORK

        chain.any { it is JSONException } ||
            "empty json response" in combinedLower ->
            AiFailureType.INVALID_JSON

        httpStatus in listOf(500, 502, 503) ||
            chain.any { it is ServerException } ||
            "overloaded" in combinedLower ||
            "unavailable" in combinedLower ||
            "high demand" in combinedLower ||
            "internal error" in combinedLower ->
            AiFailureType.SERVER_5XX

        else -> AiFailureType.UNKNOWN
    }

    val normalizedStatus = httpStatus ?: when (type) {
        AiFailureType.PERMISSION_DENIED_403 -> 403
        AiFailureType.MODEL_NOT_FOUND_404 -> 404
        AiFailureType.QUOTA_429 -> 429
        else -> null
    }

    return AiFailureInfo(
        type = type,
        httpStatus = normalizedStatus,
        technicalMessage = technicalDetail,
        attemptedModels = attemptedModels.distinct()
    )
}
