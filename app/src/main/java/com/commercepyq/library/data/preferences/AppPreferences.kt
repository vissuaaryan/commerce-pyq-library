package com.commercepyq.library.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "commerce_pyq_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val USE_SYSTEM_THEME = booleanPreferencesKey("use_system_theme")
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_MODE] ?: false
    }

    val useSystemTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.USE_SYSTEM_THEME] ?: true
    }

    val isAdminPinConfigured: Flow<Boolean> = context.dataStore.data.map { prefs ->
        !prefs[Keys.ADMIN_PIN_HASH].isNullOrBlank()
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_SYSTEM_THEME] = false
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun setUseSystemTheme(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_SYSTEM_THEME] = enabled
        }
    }

    suspend fun setAdminPin(pin: String) {
        val hash = sha256(pin.trim())
        context.dataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN_HASH] = hash
        }
    }

    suspend fun verifyAdminPin(pin: String): Boolean {
        val storedHash = context.dataStore.data.first()[Keys.ADMIN_PIN_HASH]
        if (storedHash.isNullOrBlank()) {
            // Default first-time PIN is 1234 until admin configures a custom PIN
            return pin.trim() == DEFAULT_ADMIN_PIN
        }
        return storedHash == sha256(pin.trim())
    }

    companion object {
        const val DEFAULT_ADMIN_PIN = "1234"

        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
