package com.example

import com.example.auth.Base64Codec
import com.example.auth.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class AuthHasherTest {

    private val jvmCodec = object : Base64Codec {
        override fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
        override fun decode(encoded: String): ByteArray = Base64.getDecoder().decode(encoded)
    }

    @Test
    fun `selectAlgorithm picks SHA1 on Android 7 and SHA256 on Android 8 plus`() {
        assertEquals("PBKDF2WithHmacSHA1", PasswordHasher.selectAlgorithm(24))
        assertEquals("PBKDF2WithHmacSHA1", PasswordHasher.selectAlgorithm(25))
        assertEquals("PBKDF2WithHmacSHA256", PasswordHasher.selectAlgorithm(26))
        assertEquals("PBKDF2WithHmacSHA256", PasswordHasher.selectAlgorithm(36))
    }

    @Test
    fun `hashPassword and verifyPassword work for SHA256 and Android 7 SHA1 fallback`() {
        val salt = ByteArray(16) { it.toByte() }
        val sha256Encoded = PasswordHasher.hashPassword(
            password = "MySecretPass2026",
            salt = salt,
            preferredAlg = "PBKDF2WithHmacSHA256",
            codec = jvmCodec
        )
        assertTrue(sha256Encoded.startsWith("v2\$PBKDF2WithHmacSHA256\$"))
        assertTrue(PasswordHasher.verifyPassword("MySecretPass2026", salt, sha256Encoded, jvmCodec))
        assertFalse(PasswordHasher.verifyPassword("WrongPass", salt, sha256Encoded, jvmCodec))

        val sha1Encoded = PasswordHasher.hashPassword(
            password = "MySecretPass2026",
            salt = salt,
            preferredAlg = "PBKDF2WithHmacSHA1",
            codec = jvmCodec
        )
        assertTrue(sha1Encoded.startsWith("v2\$PBKDF2WithHmacSHA1\$"))
        assertTrue(PasswordHasher.verifyPassword("MySecretPass2026", salt, sha1Encoded, jvmCodec))
        assertFalse(PasswordHasher.verifyPassword("WrongPass", salt, sha1Encoded, jvmCodec))
    }

    @Test
    fun `verifyPassword remains backward compatible with legacy 10000 iteration hashes`() {
        val salt = ByteArray(16) { (it + 3).toByte() }
        val spec = PBEKeySpec("LegacyPass99".toCharArray(), salt, PasswordHasher.LEGACY_ITERATIONS, 256)
        val rawBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val legacyBase64 = jvmCodec.encode(rawBytes)

        assertTrue(PasswordHasher.verifyPassword("LegacyPass99", salt, legacyBase64, jvmCodec))
        assertFalse(PasswordHasher.verifyPassword("OtherPass", salt, legacyBase64, jvmCodec))
    }
}
