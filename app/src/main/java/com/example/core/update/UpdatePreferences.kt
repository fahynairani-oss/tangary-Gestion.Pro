package com.example.core.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(name = "tangary_update_prefs")

data class UpdateSettings(
    val manifestUrl: String = "",
    val autoCheckEnabled: Boolean = true,
    val lastCheckEpochMillis: Long = 0L,
    val lastKnownAvailableVersionCode: Int = 0,
    val lastKnownAvailableVersionName: String = "",
    val lastKnownReleaseNotes: String = ""
)

class UpdatePreferences(private val context: Context) {
    private object Keys {
        val MANIFEST_URL = stringPreferencesKey("manifest_url")
        val AUTO_CHECK_ENABLED = booleanPreferencesKey("auto_check_enabled")
        val LAST_CHECK_MILLIS = longPreferencesKey("last_check_millis")
        val LAST_AVAIL_VERSION_CODE = androidx.datastore.preferences.core.intPreferencesKey("last_avail_version_code")
        val LAST_AVAIL_VERSION_NAME = stringPreferencesKey("last_avail_version_name")
        val LAST_RELEASE_NOTES = stringPreferencesKey("last_release_notes")
    }

    val settingsFlow: Flow<UpdateSettings> = context.updateDataStore.data.map { prefs ->
        UpdateSettings(
            manifestUrl = prefs[Keys.MANIFEST_URL] ?: "",
            autoCheckEnabled = prefs[Keys.AUTO_CHECK_ENABLED] ?: true,
            lastCheckEpochMillis = prefs[Keys.LAST_CHECK_MILLIS] ?: 0L,
            lastKnownAvailableVersionCode = prefs[Keys.LAST_AVAIL_VERSION_CODE] ?: 0,
            lastKnownAvailableVersionName = prefs[Keys.LAST_AVAIL_VERSION_NAME] ?: "",
            lastKnownReleaseNotes = prefs[Keys.LAST_RELEASE_NOTES] ?: ""
        )
    }

    suspend fun setManifestUrl(url: String) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.MANIFEST_URL] = url.trim()
        }
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.AUTO_CHECK_ENABLED] = enabled
        }
    }

    suspend fun recordCheckResult(
        epochMillis: Long,
        availCode: Int,
        availName: String,
        notes: String
    ) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.LAST_CHECK_MILLIS] = epochMillis
            prefs[Keys.LAST_AVAIL_VERSION_CODE] = availCode
            prefs[Keys.LAST_AVAIL_VERSION_NAME] = availName
            prefs[Keys.LAST_RELEASE_NOTES] = notes
        }
    }
}
