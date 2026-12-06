package com.example.auth

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.util.Base64
import android.util.Patterns
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.BlowUpDatabase
import com.example.data.local.CreatorProfileDao
import com.example.data.local.CreatorProfileEntity
import com.example.data.local.UserAccountDao
import com.example.data.local.UserAccountEntity
import com.example.data.model.SocialPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.sessionDataStore by preferencesDataStore(name = "blowup_session")
private val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
private val HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding_v1")

data class LocalUserSession(
    val uid: String,
    val emailOrUsername: String,
    val displayName: String
)

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data class SignedIn(val user: LocalUserSession) : SessionState
}

class LocalAuthManager(
    context: Context,
    private val userDao: UserAccountDao,
    private val profileDao: CreatorProfileDao
) {
    private val appContext = context.applicationContext

    constructor(context: Context) : this(
        context = context.applicationContext,
        userDao = BlowUpDatabase.getInstance(context).userAccountDao(),
        profileDao = BlowUpDatabase.getInstance(context).creatorProfileDao()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val sessionStateFlow: Flow<SessionState> = appContext.sessionDataStore.data
        .map { prefs -> prefs[ACTIVE_USER_ID] }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) {
                flowOf(SessionState.SignedOut)
            } else {
                userDao.observeByUid(uid).map { entity ->
                    if (entity == null) {
                        SessionState.SignedOut
                    } else {
                        SessionState.SignedIn(
                            LocalUserSession(
                                uid = entity.uid,
                                emailOrUsername = entity.emailOrUsername,
                                displayName = entity.displayName
                            )
                        )
                    }
                }
            }
        }

    val hasSeenOnboardingFlow: Flow<Boolean> = appContext.sessionDataStore.data
        .map { prefs -> prefs[HAS_SEEN_ONBOARDING] ?: false }
        .distinctUntilChanged()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        appContext.sessionDataStore.edit { prefs ->
            prefs[HAS_SEEN_ONBOARDING] = completed
        }
    }

    suspend fun register(
        identifier: String,
        password: String,
        displayName: String? = null
    ): Result<LocalUserSession> {
        return try {
            val cleanIdentifier = identifier.trim()
            if (cleanIdentifier.length < 3 || cleanIdentifier.length > 120) {
                return Result.failure(
                    IllegalArgumentException("Entre un e-mail ou un nom d'utilisateur (3 à 120 caractères).")
                )
            }
            if ('@' in cleanIdentifier && !Patterns.EMAIL_ADDRESS.matcher(cleanIdentifier).matches()) {
                return Result.failure(
                    IllegalArgumentException("Adresse e-mail invalide.")
                )
            }
            if (password.length < 4 || password.length > 128) {
                return Result.failure(
                    IllegalArgumentException("Le mot de passe doit contenir au moins 4 caractères.")
                )
            }

            val normalized = cleanIdentifier.lowercase(Locale.ROOT)
            val resolvedName = displayName?.trim()?.take(60)?.takeIf { it.isNotBlank() }
                ?: cleanIdentifier.substringBefore("@").ifBlank { cleanIdentifier }.take(60)

            val session = withContext(Dispatchers.Default) {
                val existing = userDao.findByNormalizedIdentifier(normalized)
                if (existing != null) {
                    throw IllegalStateException("Cet e-mail ou nom d'utilisateur est déjà utilisé.")
                }

                val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
                val hash = pbkdf2(password, salt)
                val now = System.currentTimeMillis()
                val uid = UUID.randomUUID().toString()

                val account = UserAccountEntity(
                    uid = uid,
                    identifierNormalized = normalized,
                    emailOrUsername = cleanIdentifier,
                    displayName = resolvedName,
                    passwordSaltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                    passwordHashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
                    createdAtMs = now
                )
                userDao.insertAccount(account)

                if (profileDao.getProfileOnce(uid) == null) {
                    profileDao.upsertProfile(
                        CreatorProfileEntity(
                            userId = uid,
                            niche = "Créateur Lifestyle & Astuces",
                            primaryPlatform = SocialPlatform.TIKTOK.name,
                            targetAudience = null,
                            creatorTone = null,
                            weeklyGoal = 5L,
                            createdAtMs = now,
                            updatedAtMs = now
                        )
                    )
                }

                LocalUserSession(
                    uid = uid,
                    emailOrUsername = cleanIdentifier,
                    displayName = resolvedName
                )
            }

            appContext.sessionDataStore.edit { prefs ->
                prefs[ACTIVE_USER_ID] = session.uid
            }

            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteConstraintException) {
            Result.failure(IllegalStateException("Cet e-mail ou nom d'utilisateur est déjà utilisé."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signIn(
        identifier: String,
        password: String
    ): Result<LocalUserSession> {
        return try {
            val cleanIdentifier = identifier.trim()
            if (cleanIdentifier.isEmpty() || password.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Renseigne ton identifiant et ton mot de passe.")
                )
            }
            val normalized = cleanIdentifier.lowercase(Locale.ROOT)

            val session = withContext(Dispatchers.Default) {
                val account = userDao.findByNormalizedIdentifier(normalized)
                    ?: throw IllegalArgumentException("Identifiant ou mot de passe incorrect.")

                val salt = Base64.decode(account.passwordSaltBase64, Base64.NO_WRAP)
                val expectedHash = Base64.decode(account.passwordHashBase64, Base64.NO_WRAP)
                val actualHash = pbkdf2(password, salt)

                if (!MessageDigest.isEqual(actualHash, expectedHash)) {
                    throw IllegalArgumentException("Identifiant ou mot de passe incorrect.")
                }

                LocalUserSession(
                    uid = account.uid,
                    emailOrUsername = account.emailOrUsername,
                    displayName = account.displayName
                )
            }

            appContext.sessionDataStore.edit { prefs ->
                prefs[ACTIVE_USER_ID] = session.uid
            }

            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signOut() {
        appContext.sessionDataStore.edit { prefs ->
            prefs.remove(ACTIVE_USER_ID)
        }
    }

    private fun pbkdf2(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        const val SALT_BYTES = 16
        const val PBKDF2_ITERATIONS = 10_000
        const val HASH_BITS = 256
    }
}
