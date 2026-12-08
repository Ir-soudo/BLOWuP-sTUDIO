package com.example

import com.example.data.ai.AiFailureException
import com.example.data.ai.AiFailureInfo
import com.example.data.ai.AiFailureType
import com.example.data.ai.AiModelCatalog
import com.example.data.ai.classifyAiFailure
import com.example.data.ai.isThinkingConfigUnsupportedError
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AiFailureClassifierTest {

    @Test
    fun `app check 403 error classifies as APP_CHECK and never tells user to update app`() {
        val cause = IllegalStateException("HTTP 403 Firebase App Check token is invalid")
        val wrapped = RuntimeException("Request rejected during attestation", cause)

        val classified = classifyAiFailure(wrapped)

        assertEquals(AiFailureType.APP_CHECK, classified.type)
        assertEquals(403, classified.httpStatus)
        val userMsg = classified.formatUserMessage()
        assertTrue(userMsg.contains("Code : APP_CHECK / 403"))
        assertFalse(userMsg.contains("Mets l'application à jour", ignoreCase = true))
    }

    @Test
    fun `permission denied 403 without app check classifies as PERMISSION_DENIED_403`() {
        val err = RuntimeException("HTTP 403 PERMISSION_DENIED: API key not valid for Firebase AI")
        val classified = classifyAiFailure(err)

        assertEquals(AiFailureType.PERMISSION_DENIED_403, classified.type)
        assertEquals(403, classified.httpStatus)
        assertTrue(classified.formatUserMessage().contains("Code : PERMISSION_DENIED_403 / 403"))
    }

    @Test
    fun `404 error classifies as MODEL_NOT_FOUND_404 with attempted models`() {
        val err = RuntimeException("HTTP 404 models/gemini-x is not found for API version")
        val attempted = listOf(
            AiModelCatalog.PRIMARY_MODEL,
            AiModelCatalog.FALLBACK_MODEL,
            AiModelCatalog.ULTIMATE_FALLBACK_MODEL
        )

        val classified = classifyAiFailure(err, attempted)

        assertEquals(AiFailureType.MODEL_NOT_FOUND_404, classified.type)
        assertEquals(404, classified.httpStatus)
        assertEquals(attempted, classified.attemptedModels)
        val msg = classified.formatUserMessage()
        assertTrue(msg.contains(AiModelCatalog.PRIMARY_MODEL))
        assertTrue(msg.contains("Code : MODEL_NOT_FOUND_404 / 404"))
    }

    @Test
    fun `network failure classifies as NETWORK`() {
        val err = RuntimeException("Transport failed", UnknownHostException("firebasevertexai.googleapis.com"))
        val classified = classifyAiFailure(err)

        assertEquals(AiFailureType.NETWORK, classified.type)
        assertTrue(classified.formatUserMessage().contains("Code : NETWORK / N/A"))
    }

    @Test
    fun `quota 429 classifies as QUOTA_429`() {
        val err = RuntimeException("HTTP 429 RESOURCE_EXHAUSTED: Quota exceeded for requests per minute")
        val classified = classifyAiFailure(err)

        assertEquals(AiFailureType.QUOTA_429, classified.type)
        assertEquals(429, classified.httpStatus)
        assertTrue(classified.formatUserMessage().contains("Code : QUOTA_429 / 429"))
    }

    @Test
    fun `firebase init error keeps update app advice only for FIREBASE_INIT`() {
        val err = IllegalStateException("Default FirebaseApp is not initialized in this process")
        val classified = classifyAiFailure(err)

        assertEquals(AiFailureType.FIREBASE_INIT, classified.type)
        val msg = classified.formatUserMessage()
        assertTrue(msg.contains("Mets l'application à jour", ignoreCase = true))
        assertTrue(msg.contains("Code : FIREBASE_INIT / N/A"))
    }

    @Test
    fun `json and timeout errors classify cleanly`() {
        val jsonErr = classifyAiFailure(JSONException("Unterminated string"))
        assertEquals(AiFailureType.INVALID_JSON, jsonErr.type)

        val timeoutErr = classifyAiFailure(SocketTimeoutException("Read timed out"))
        assertEquals(AiFailureType.TIMEOUT, timeoutErr.type)
    }

    @Test
    fun `existing AiFailureException preserves type when unwrapped`() {
        val existing = AiFailureException(
            AiFailureInfo(
                type = AiFailureType.APP_CHECK,
                httpStatus = 403,
                technicalMessage = "Token refresh failed"
            )
        )
        val classified = classifyAiFailure(RuntimeException("outer", existing), listOf("gemini-4-hydrogen"))
        assertEquals(AiFailureType.APP_CHECK, classified.type)
        assertEquals(403, classified.httpStatus)
        assertEquals(listOf("gemini-4-hydrogen"), classified.attemptedModels)
    }

    @Test
    fun `isThinkingConfigUnsupportedError matches HTTP 400 thinking level rejections`() {
        val err = RuntimeException("HTTP 400 InvalidArgument: thinking_level MINIMAL is not supported")
        assertTrue(isThinkingConfigUnsupportedError(err))

        val unrelated = RuntimeException("HTTP 403 App Check token rejected")
        assertFalse(isThinkingConfigUnsupportedError(unrelated))
    }

    @Test
    fun `model catalog maintains at most 3 distinct supported models`() {
        val chain = AiModelCatalog.MODEL_CHAIN
        assertTrue(chain.size in 1..3)
        assertEquals(chain.map { it.modelName }.distinct().size, chain.size)
        assertEquals("gemini-4-hydrogen", chain.first().modelName)
    }
}
