package app.wavepulse.wifi.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.wavepulse.wifi.model.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.waveDataStore: DataStore<Preferences> by preferencesDataStore(name = "wavepulse_prefs")

class PreferencesStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val keyPrefs = stringPreferencesKey("app_preferences_json")

    val preferencesFlow: Flow<AppPreferences> = context.waveDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            val raw = prefs[keyPrefs]
            val decoded = if (raw.isNullOrBlank()) {
                AppPreferences()
            } else {
                runCatching { json.decodeFromString<AppPreferences>(raw) }
                    .getOrElse { AppPreferences() }
            }
            decryptSecrets(decoded)
        }

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        context.waveDataStore.edit { prefs ->
            val currentRaw = prefs[keyPrefs]?.let {
                runCatching { json.decodeFromString<AppPreferences>(it) }.getOrNull()
            } ?: AppPreferences()
            val updated = transform(decryptSecrets(currentRaw))
            prefs[keyPrefs] = json.encodeToString(encryptSecrets(updated))
        }
    }

    private fun encryptSecrets(prefs: AppPreferences): AppPreferences = prefs.copy(
        routerProfile = prefs.routerProfile.copy(
            apiToken = CryptoHelper.encrypt(prefs.routerProfile.apiToken)
        ),
        savedWifiProfiles = prefs.savedWifiProfiles.map { p ->
            p.copy(password = CryptoHelper.encrypt(p.password))
        }
    )

    private fun decryptSecrets(prefs: AppPreferences): AppPreferences = prefs.copy(
        routerProfile = prefs.routerProfile.copy(
            apiToken = CryptoHelper.decrypt(prefs.routerProfile.apiToken)
        ),
        savedWifiProfiles = prefs.savedWifiProfiles.map { p ->
            p.copy(password = CryptoHelper.decrypt(p.password))
        }
    )
}
