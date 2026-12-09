package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "netpulse_prefs")

data class MonitorSettings(
    val backgroundMonitoringEnabled: Boolean = true,
    val backgroundIntervalMinutes: Int = 15,
    val liveRefreshSeconds: Int = 30,
    val notifyOnRecovery: Boolean = true,
    val soundAndVibrate: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK
)

class MonitorPreferences(private val context: Context) {

    private object Keys {
        val BACKGROUND_ENABLED = booleanPreferencesKey("background_enabled")
        val BACKGROUND_INTERVAL_MIN = intPreferencesKey("background_interval_min")
        val LIVE_REFRESH_SEC = intPreferencesKey("live_refresh_sec")
        val NOTIFY_RECOVERY = booleanPreferencesKey("notify_recovery")
        val SOUND_VIBRATE = booleanPreferencesKey("sound_vibrate")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<MonitorSettings> = context.dataStore.data.map { prefs ->
        MonitorSettings(
            backgroundMonitoringEnabled = prefs[Keys.BACKGROUND_ENABLED] ?: true,
            backgroundIntervalMinutes = (prefs[Keys.BACKGROUND_INTERVAL_MIN] ?: 15).coerceAtLeast(15),
            liveRefreshSeconds = prefs[Keys.LIVE_REFRESH_SEC] ?: 30,
            notifyOnRecovery = prefs[Keys.NOTIFY_RECOVERY] ?: true,
            soundAndVibrate = prefs[Keys.SOUND_VIBRATE] ?: true,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK
        )
    }

    suspend fun getSettingsOnce(): MonitorSettings = settingsFlow.first()

    suspend fun setBackgroundMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_ENABLED] = enabled }
    }

    suspend fun setBackgroundIntervalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.BACKGROUND_INTERVAL_MIN] = minutes.coerceAtLeast(15) }
    }

    suspend fun setLiveRefreshSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.LIVE_REFRESH_SEC] = seconds }
    }

    suspend fun setNotifyOnRecovery(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_RECOVERY] = enabled }
    }

    suspend fun setSoundAndVibrate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_VIBRATE] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
