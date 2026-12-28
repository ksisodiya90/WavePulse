package app.wavepulse.wifi.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.wavepulse.wifi.model.AppPreferences
import app.wavepulse.wifi.model.OutageEvent
import app.wavepulse.wifi.model.ParentalSchedule
import app.wavepulse.wifi.model.SavedWifiProfile
import app.wavepulse.wifi.model.SpeedTestResult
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

    private fun seedPreferences(): AppPreferences = AppPreferences(
        schedules = listOf(
            ParentalSchedule(
                id = "sched-bedtime",
                label = "Kids Bedtime Pause",
                deviceMacs = listOf("70:9E:29:AA:41:08", "B8:8A:EC:19:44:2C"),
                startHour = 21,
                startMinute = 30,
                endHour = 6,
                endMinute = 45,
                daysOfWeek = setOf(1, 2, 3, 4, 5, 7),
                enabled = true
            ),
            ParentalSchedule(
                id = "sched-focus",
                label = "Deep Work Window",
                deviceMacs = listOf("58:FD:B1:88:12:4C"),
                startHour = 9,
                startMinute = 0,
                endHour = 12,
                endMinute = 30,
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                enabled = false
            )
        ),
        speedHistory = listOf(
            SpeedTestResult(
                id = "spd-1",
                timestampMs = System.currentTimeMillis() - 86_400_000L * 2,
                downloadMbps = 342.4f,
                uploadMbps = 186.2f,
                pingMs = 14.1f,
                jitterMs = 2.6f,
                packetLossPercent = 0f,
                serverLabel = "Nearest Edge · Demo",
                isSimulated = true
            ),
            SpeedTestResult(
                id = "spd-2",
                timestampMs = System.currentTimeMillis() - 86_400_000L,
                downloadMbps = 378.9f,
                uploadMbps = 204.5f,
                pingMs = 11.8f,
                jitterMs = 1.9f,
                packetLossPercent = 0f,
                serverLabel = "Nearest Edge · Demo",
                isSimulated = true
            ),
            SpeedTestResult(
                id = "spd-3",
                timestampMs = System.currentTimeMillis() - 7_200_000L,
                downloadMbps = 412.3f,
                uploadMbps = 218.7f,
                pingMs = 10.4f,
                jitterMs = 1.4f,
                packetLossPercent = 0f,
                serverLabel = "Nearest Edge · Demo",
                isSimulated = true
            )
        ),
        outageLog = listOf(
            OutageEvent(
                id = "out-1",
                timestampMs = System.currentTimeMillis() - 43_200_000L,
                durationSec = 14,
                target = "1.1.1.1",
                note = "Brief ISP DHCP renewal drop"
            )
        ),
        savedWifiProfiles = listOf(
            SavedWifiProfile(
                id = "prof-home",
                ssid = "WavePulse-Home",
                password = "PulseMesh2026!",
                security = "WPA3"
            ),
            SavedWifiProfile(
                id = "prof-guest",
                ssid = "WavePulse-Guest",
                password = "WelcomeGuest26",
                security = "WPA2"
            )
        )
    )

    val preferencesFlow: Flow<AppPreferences> = context.waveDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            val raw = prefs[keyPrefs]
            val decoded = if (raw.isNullOrBlank()) {
                seedPreferences()
            } else {
                runCatching { json.decodeFromString<AppPreferences>(raw) }
                    .getOrElse { seedPreferences() }
            }
            decryptSecrets(decoded)
        }

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        context.waveDataStore.edit { prefs ->
            val currentRaw = prefs[keyPrefs]?.let {
                runCatching { json.decodeFromString<AppPreferences>(it) }.getOrNull()
            } ?: seedPreferences()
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
