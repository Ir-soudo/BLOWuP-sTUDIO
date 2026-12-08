package com.example

import android.content.SharedPreferences
import com.example.core.DEBUG_SECRET_KEY
import com.example.core.persistDebugTokenIfPresent
import com.example.core.resolveDebugAppCheckToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCheckHelperTest {

    @Test
    fun `resolveDebugAppCheckToken prioritizes intent extra over BuildConfig token`() {
        val chosen = resolveDebugAppCheckToken(
            intentToken = "intent-token-123",
            buildConfigToken = "build-config-token-456"
        )
        assertEquals("intent-token-123", chosen)
    }

    @Test
    fun `resolveDebugAppCheckToken falls back to BuildConfig token when intent extra is missing or blank`() {
        assertEquals(
            "build-config-token-456",
            resolveDebugAppCheckToken(intentToken = null, buildConfigToken = "build-config-token-456")
        )
        assertEquals(
            "build-config-token-456",
            resolveDebugAppCheckToken(intentToken = "   ", buildConfigToken = "  build-config-token-456  ")
        )
    }

    @Test
    fun `resolveDebugAppCheckToken returns null when both sources are empty`() {
        assertNull(resolveDebugAppCheckToken(intentToken = null, buildConfigToken = ""))
        assertNull(resolveDebugAppCheckToken(intentToken = "   ", buildConfigToken = "   "))
    }

    @Test
    fun `persistDebugTokenIfPresent writes nothing when both sources are empty`() {
        val fakePrefs = FakeSharedPreferences()
        val persisted = persistDebugTokenIfPresent(
            prefs = fakePrefs,
            intentToken = null,
            buildConfigToken = ""
        )
        assertNull(persisted)
        assertFalse(fakePrefs.editCalled)
        assertFalse(fakePrefs.commitCalled)
        assertNull(fakePrefs.getString(DEBUG_SECRET_KEY, null))
    }

    @Test
    fun `persistDebugTokenIfPresent commits intent token ahead of BuildConfig token`() {
        val fakePrefs = FakeSharedPreferences()
        val persisted = persistDebugTokenIfPresent(
            prefs = fakePrefs,
            intentToken = "intent-secret",
            buildConfigToken = "ci-secret"
        )
        assertEquals("intent-secret", persisted)
        assertTrue(fakePrefs.editCalled)
        assertTrue(fakePrefs.commitCalled)
        assertEquals("intent-secret", fakePrefs.getString(DEBUG_SECRET_KEY, null))
    }

    private class FakeSharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()
        var editCalled = false
        var commitCalled = false

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        override fun edit(): SharedPreferences.Editor {
            editCalled = true
            val pending = mutableMapOf<String, Any?>()
            var clearAll = false
            val removed = mutableSetOf<String>()

            return object : SharedPreferences.Editor {
                override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                    if (key != null) {
                        removed.remove(key)
                        pending[key] = value
                    }
                }
                override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                    if (key != null) {
                        removed.remove(key)
                        pending[key] = values?.toMutableSet()
                    }
                }
                override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                    if (key != null) pending[key] = value
                }
                override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                    if (key != null) pending[key] = value
                }
                override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                    if (key != null) pending[key] = value
                }
                override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                    if (key != null) pending[key] = value
                }
                override fun remove(key: String?): SharedPreferences.Editor = apply {
                    if (key != null) {
                        pending.remove(key)
                        removed.add(key)
                    }
                }
                override fun clear(): SharedPreferences.Editor = apply {
                    pending.clear()
                    clearAll = true
                }
                override fun commit(): Boolean {
                    commitCalled = true
                    apply()
                    return true
                }
                override fun apply() {
                    if (clearAll) data.clear()
                    removed.forEach { data.remove(it) }
                    data.putAll(pending)
                }
            }
        }
    }
}
