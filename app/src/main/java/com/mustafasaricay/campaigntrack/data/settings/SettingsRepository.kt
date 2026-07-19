package com.mustafasaricay.campaigntrack.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.mustafasaricay.campaigntrack.data.ai.AiProvider
import com.mustafasaricay.campaigntrack.data.db.Bank
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "campaign_track_settings")

/**
 * Holds two kinds of settings with different sensitivity:
 *  - one API key per [AiProvider] (Claude, Gemini), which the user types in on the
 *    Settings screen and which lives in EncryptedSharedPreferences (never bundled in the
 *    APK, never logged);
 *  - everything else (which provider is active, refresh cadence, which banks to track),
 *    in plain DataStore.
 */
class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext

    private val encryptedPrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            "campaign_track_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun getApiKey(provider: String): String? =
        encryptedPrefs.getString(apiKeyPrefName(provider), null)?.takeIf { it.isNotBlank() }

    fun setApiKey(provider: String, value: String) {
        encryptedPrefs.edit().putString(apiKeyPrefName(provider), value).apply()
    }

    fun clearApiKey(provider: String) {
        encryptedPrefs.edit().remove(apiKeyPrefName(provider)).apply()
    }

    private fun apiKeyPrefName(provider: String) = "api_key_$provider"

    val selectedProvider: Flow<String> = appContext.dataStore.data.map {
        it[SELECTED_PROVIDER] ?: AiProvider.CLAUDE
    }

    suspend fun setProvider(provider: String) {
        appContext.dataStore.edit { it[SELECTED_PROVIDER] = provider }
    }

    val refreshIntervalHours: Flow<Int> = appContext.dataStore.data.map {
        it[REFRESH_INTERVAL_HOURS] ?: DEFAULT_REFRESH_INTERVAL_HOURS
    }

    suspend fun setRefreshIntervalHours(hours: Int) {
        appContext.dataStore.edit { it[REFRESH_INTERVAL_HOURS] = hours }
    }

    val worldEnabled: Flow<Boolean> = appContext.dataStore.data.map { it[WORLD_ENABLED] ?: true }
    val bankkartEnabled: Flow<Boolean> = appContext.dataStore.data.map { it[BANKKART_ENABLED] ?: true }

    suspend fun setBankEnabled(bank: String, enabled: Boolean) {
        appContext.dataStore.edit {
            when (bank) {
                Bank.WORLD -> it[WORLD_ENABLED] = enabled
                Bank.BANKKART -> it[BANKKART_ENABLED] = enabled
            }
        }
    }

    companion object {
        const val DEFAULT_REFRESH_INTERVAL_HOURS = 24

        private val SELECTED_PROVIDER = stringPreferencesKey("selected_ai_provider")
        private val REFRESH_INTERVAL_HOURS = intPreferencesKey("refresh_interval_hours")
        private val WORLD_ENABLED = booleanPreferencesKey("world_enabled")
        private val BANKKART_ENABLED = booleanPreferencesKey("bankkart_enabled")
    }
}
