package com.example.auth

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.os.Build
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
import java.security.NoSuchAlgorithmException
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

internal interface Base64Codec {
    fun encode(bytes: ByteArray): String
    fun decode(encoded: String): ByteArray
}

internal object AndroidBase64Codec : Base64Codec {
    override fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    override fun decode(encoded: String): ByteArray = Base64.decode(encoded, Base64.NO_WRAP)
}

internal object PasswordHasher {
    private const val HASH_VERSION_PREFIX = "v2"
    private const val ALG_SHA256 = "PBKDF2WithHmacSHA256"
    private const val ALG_SHA1 = "PBKDF2WithHmacSHA1"
    const val LEGACY_ITERATIONS = 10_000
    const val CURRENT_ITERATIONS = 120_000
    private const val HASH_BITS = 256

    fun selectAlgorithm(sdkInt: Int = Build.VERSION.SDK_INT): String {
        // Sur Android 7.0 / 7.1 (API 24-25), PBKDF2WithHmacSHA256 est absent : repli sur SHA1.
        // sdkInt == 0 correspond aux tests JVM purs où SHA256 est disponible.
        return if (sdkInt == 0 || sdkInt >= Build.VERSION_CODES.O) ALG_SHA256 else ALG_SHA1
    }

    fun hashPassword(
        password: String,
        salt: ByteArray,
        preferredAlg: String = selectAlgorithm(),
        iterations: Int = CURRENT_ITERATIONS,
        codec: Base64Codec = AndroidBase64Codec
    ): String {
        val (effectiveAlg, derived) = deriveWithFallback(password, salt, preferredAlg, iterations)
        val encoded = codec.encode(derived)
        return "$HASH_VERSION_PREFIX$$effectiveAlg$$iterations$$encoded"
    }

    fun verifyPassword(
        password: String,
        salt: ByteArray,
        storedHash: String,
        codec: Base64Codec = AndroidBase64Codec
    ): Boolean {
        if (storedHash.startsWith("$HASH_VERSION_PREFIX$")) {
            val parts = storedHash.split("$")
            if (parts.size != 4) return false
            val alg = parts[1]
            val iterations = parts[2].toIntOrNull()?.takeIf { it in 1_000..1_000_000 } ?: return false
            val expectedBytes = runCatching { codec.decode(parts[3]) }.getOrNull()
                ?: return false
            val actualBytes = runCatching {
                deriveExact(password, salt, alg, iterations)
            }.getOrNull() ?: return false
            return MessageDigest.isEqual(actualBytes, expectedBytes)
        }

        val expectedLegacy = runCatching { codec.decode(storedHash) }.getOrNull()
            ?: return false
        val actualLegacy = deriveWithFallback(
            password = password,
            salt = salt,
            preferredAlg = selectAlgorithm(),
            iterations = LEGACY_ITERATIONS
        ).second
        return MessageDigest.isEqual(actualLegacy, expectedLegacy)
    }

    private fun deriveWithFallback(
        password: String,
        salt: ByteArray,
        preferredAlg: String,
        iterations: Int
    ): Pair<String, ByteArray> {
        return try {
            preferredAlg to deriveExact(password, salt, preferredAlg, iterations)
        } catch (_: NoSuchAlgorithmException) {
            ALG_SHA1 to deriveExact(password, salt, ALG_SHA1, iterations)
        }
    }

    private fun deriveExact(
        password: String,
        salt: ByteArray,
        algorithm: String,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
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
                val encodedHash = PasswordHasher.hashPassword(password, salt)
                val now = System.currentTimeMillis()
                val uid = UUID.randomUUID().toString()

                val account = UserAccountEntity(
                    uid = uid,
                    identifierNormalized = normalized,
                    emailOrUsername = cleanIdentifier,
                    displayName = resolvedName,
                    passwordSaltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                    passwordHashBase64 = encodedHash,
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
                if (!PasswordHasher.verifyPassword(password, salt, account.passwordHashBase64)) {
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

    private companion object {
        const val SALT_BYTES = 16
    }
}
