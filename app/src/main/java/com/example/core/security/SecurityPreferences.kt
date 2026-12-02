package com.example.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tangaryDataStore: DataStore<Preferences> by preferencesDataStore(name = "tangary_security_prefs")

data class SecuritySettings(
    val isPinConfigured: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = false,
    val autoLockSeconds: Int = 120,
    val darkThemeOverride: Boolean? = null,
    val lastBackupEpochMillis: Long = 0L
)

class SecurityPreferences(private val context: Context) {
    private object Keys {
        val PIN_CONFIGURED = booleanPreferencesKey("pin_configured")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds")
        val DARK_THEME_MODE = stringPreferencesKey("dark_theme_mode") // SYSTEM, LIGHT, DARK
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
    }

    val settingsFlow: Flow<SecuritySettings> = context.tangaryDataStore.data.map { prefs ->
        val themeMode = when (prefs[Keys.DARK_THEME_MODE]) {
            "LIGHT" -> false
            "DARK" -> true
            else -> null
        }
        SecuritySettings(
            isPinConfigured = prefs[Keys.PIN_CONFIGURED] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SECONDS] ?: 120,
            darkThemeOverride = themeMode,
            lastBackupEpochMillis = prefs[Keys.LAST_BACKUP_MILLIS] ?: 0L
        )
    }

    suspend fun isPinConfiguredOnce(): Boolean {
        return context.tangaryDataStore.data.first()[Keys.PIN_CONFIGURED] ?: false
    }

    suspend fun savePin(pin: String) {
        val salt = SecurityManager.generateSaltBase64()
        val hash = SecurityManager.hashPin(pin, salt)
        context.tangaryDataStore.edit { prefs ->
            prefs[Keys.PIN_CONFIGURED] = true
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.tangaryDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        context.tangaryDataStore.edit { prefs ->
            prefs[Keys.AUTO_LOCK_SECONDS] = seconds
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.tangaryDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME_MODE] = mode
        }
    }

    suspend fun recordBackupTimestamp(epochMillis: Long = System.currentTimeMillis()) {
        context.tangaryDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_MILLIS] = epochMillis
        }
    }
}
