package com.example.core

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import com.example.data.ai.AiFailureException
import com.example.data.ai.AiFailureInfo
import com.example.data.ai.AiFailureType
import com.example.data.ai.collectThrowableChain
import com.example.data.ai.extractHttpStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
internal const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val appCheckLock = Any()

@Volatile
private var lastInstalledConfigSignature: String? = null

internal fun resolveDebugAppCheckToken(
    intentToken: String?,
    buildConfigToken: String? = BuildConfig.APPCHECK_DEBUG_TOKEN
): String? {
    val fromIntent = intentToken?.trim().orEmpty()
    if (fromIntent.isNotEmpty()) return fromIntent
    val fromBuildConfig = buildConfigToken?.trim().orEmpty()
    return fromBuildConfig.ifEmpty { null }
}

internal fun persistDebugTokenIfPresent(
    prefs: SharedPreferences,
    intentToken: String?,
    buildConfigToken: String? = BuildConfig.APPCHECK_DEBUG_TOKEN
): String? {
    val debugToken = resolveDebugAppCheckToken(intentToken, buildConfigToken) ?: return null
    // CRITICAL: MUST use commit() instead of apply() so the secret is written
    // synchronously before DebugAppCheckProviderFactory reads it.
    prefs.edit()
        .putString(DEBUG_SECRET_KEY, debugToken)
        .commit()
    return debugToken
}

fun ensureFirebaseInitialized(context: Context): Result<FirebaseApp> {
    val appContext = context.applicationContext ?: context
    return runCatching {
        val existing = FirebaseApp.getApps(appContext).firstOrNull()
        if (existing != null) {
            return@runCatching existing
        }

        val options = FirebaseOptions.fromResource(appContext)
            ?: throw IllegalStateException(
                "Configuration Firebase absente dans cet APK (app/google-services.json manquant lors du build). " +
                    "Ajoute app/google-services.json puis recompile l'application."
            )

        FirebaseApp.initializeApp(appContext, options)
            ?: FirebaseApp.getApps(appContext).firstOrNull()
            ?: throw IllegalStateException(
                "Impossible d'initialiser FirebaseApp sur cet appareil (options Firebase invalides)."
            )
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    synchronized(appCheckLock) {
        try {
            val firebaseApp = ensureFirebaseInitialized(appContext).getOrElse { err ->
                Log.e(TAG, "FirebaseApp initialization failed during configureAppCheck", err)
                return
            }

            if (BuildConfig.DEBUG) {
                val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                val resolvedToken = resolveDebugAppCheckToken(
                    intentToken = intentToken,
                    buildConfigToken = BuildConfig.APPCHECK_DEBUG_TOKEN
                )
                val targetSignature = "DEBUG:${resolvedToken ?: "AUTO"}"
                if (lastInstalledConfigSignature == targetSignature) {
                    return
                }

                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                val persistedToken = persistDebugTokenIfPresent(
                    prefs = prefs,
                    intentToken = intentToken,
                    buildConfigToken = BuildConfig.APPCHECK_DEBUG_TOKEN
                )
                if (persistedToken != null) {
                    val source = if (!intentToken.isNullOrBlank()) "Intent extra" else "BuildConfig"
                    Log.d(TAG, "App Check debug secret configured successfully from $source.")
                } else {
                    Log.w(
                        TAG,
                        "Aucun jeton debug configuré (Intent extra et BuildConfig.APPCHECK_DEBUG_TOKEN vides). " +
                            "En build debug sur appareil réel, le jeton debug généré dans Logcat " +
                            "(tag DebugAppCheckProvider) doit être enregistré dans la console Firebase " +
                            "(App Check -> Applications -> Gérer les jetons de débogage)."
                    )
                }

                val appCheck = FirebaseAppCheck.getInstance()
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheck.setTokenAutoRefreshEnabled(true)
                lastInstalledConfigSignature = targetSignature
                Log.d(TAG, "DebugAppCheckProviderFactory installed with auto-refresh enabled.")
            } else {
                val resId = appContext.resources.getIdentifier(
                    RECAPTCHA_SITE_KEY_RES,
                    "string",
                    appContext.packageName
                )
                if (resId == 0) {
                    Log.e(
                        TAG,
                        "recaptcha_site_key string resource not found in package. App Check release attestation disabled."
                    )
                    return
                }
                val siteKey = appContext.getString(resId).trim()
                if (siteKey.isEmpty()) {
                    Log.e(
                        TAG,
                        "recaptcha_site_key resource string is blank. App Check release attestation disabled."
                    )
                    return
                }
                val targetSignature = "RELEASE:$siteKey"
                if (lastInstalledConfigSignature == targetSignature) {
                    return
                }
                val appCheck = FirebaseAppCheck.getInstance()
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                appCheck.setTokenAutoRefreshEnabled(true)
                lastInstalledConfigSignature = targetSignature
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed with auto-refresh enabled.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Firebase App Check (${e::class.java.simpleName})", e)
        }
    }
}

private suspend fun awaitAppCheckToken(forceRefresh: Boolean): String =
    suspendCancellableCoroutine { cont ->
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(forceRefresh)
            .addOnSuccessListener { result ->
                if (cont.isActive) {
                    val token = result?.token.orEmpty()
                    if (token.isNotBlank()) {
                        cont.resume(token)
                    } else {
                        cont.resumeWithException(
                            IllegalStateException("App Check returned an empty token (forceRefresh=$forceRefresh).")
                        )
                    }
                }
            }
            .addOnFailureListener { exc ->
                if (cont.isActive) {
                    cont.resumeWithException(exc)
                }
            }
    }

/**
 * Vérifie l'initialisation Firebase et force l'obtention d'un jeton App Check valide
 * avant le premier appel IA (tentative getAppCheckToken(false), puis secours getAppCheckToken(true)).
 */
suspend fun ensureValidAppCheckToken(context: Context): String {
    val appContext = context.applicationContext ?: context
    ensureFirebaseInitialized(appContext).getOrElse { err ->
        Log.e(TAG, "FirebaseApp unavailable before App Check token retrieval", err)
        throw AiFailureException(
            failure = AiFailureInfo(
                type = AiFailureType.FIREBASE_INIT,
                technicalMessage = "${err::class.java.simpleName}: ${err.message.orEmpty()}"
            ),
            cause = err
        )
    }

    if (lastInstalledConfigSignature == null) {
        configureAppCheck(appContext, null)
    }

    return try {
        awaitAppCheckToken(forceRefresh = false)
    } catch (firstErr: CancellationException) {
        throw firstErr
    } catch (firstErr: Exception) {
        Log.w(
            TAG,
            "getAppCheckToken(false) failed (${firstErr::class.java.simpleName}: ${firstErr.message}); retrying with forceRefresh=true",
            firstErr
        )
        try {
            awaitAppCheckToken(forceRefresh = true)
        } catch (retryErr: CancellationException) {
            throw retryErr
        } catch (retryErr: Exception) {
            val detail = collectThrowableChain(retryErr).joinToString(" <- ") {
                "${it::class.java.simpleName}: ${it.message.orEmpty()}"
            }.take(500)
            Log.e(TAG, "getAppCheckToken(true) failed: $detail", retryErr)
            throw AiFailureException(
                failure = AiFailureInfo(
                    type = AiFailureType.APP_CHECK,
                    httpStatus = extractHttpStatus(detail) ?: 403,
                    technicalMessage = detail
                ),
                cause = retryErr
            )
        }
    }
}
