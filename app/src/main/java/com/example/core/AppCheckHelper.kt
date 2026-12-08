package com.example.core

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
internal const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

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
    try {
        val firebaseApp = ensureFirebaseInitialized(appContext).getOrElse { err ->
            Log.e(TAG, "FirebaseApp initialization failed during configureAppCheck", err)
            return
        }

        if (BuildConfig.DEBUG) {
            val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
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
                Log.w(TAG, "No debug token found in Intent extra or BuildConfig.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val appCheck = FirebaseAppCheck.getInstance()
            val resId = appContext.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appContext.packageName
            )
            if (resId != 0) {
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheck.setTokenAutoRefreshEnabled(true)
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed with auto-refresh enabled.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank. App Check release attestation disabled.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package. App Check release attestation disabled.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

