package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSaverDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_saver_prefs"
)

data class AppSaverSettings(
    val protectionEnabled: Boolean = false,
    val gamingModeEnabled: Boolean = false,
    val autoGamingMode: Boolean = true,
    val autoRestartOnBoot: Boolean = true,
    val notifyOnProcessExit: Boolean = true,
    val showGameBarNotification: Boolean = true,
    val lastUsageEventQueryTime: Long = 0L
)

class AppSaverPreferences(private val context: Context) {

    private object Keys {
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val GAMING_MODE_ENABLED = booleanPreferencesKey("gaming_mode_enabled")
        val AUTO_GAMING_MODE = booleanPreferencesKey("auto_gaming_mode")
        val AUTO_RESTART_ON_BOOT = booleanPreferencesKey("auto_restart_on_boot")
        val NOTIFY_ON_PROCESS_EXIT = booleanPreferencesKey("notify_on_process_exit")
        val SHOW_GAME_BAR_NOTIFICATION = booleanPreferencesKey("show_game_bar_notification")
        val LAST_USAGE_QUERY_TIME = longPreferencesKey("last_usage_query_time")
    }

    val settingsFlow: Flow<AppSaverSettings> = context.appSaverDataStore.data.map { prefs ->
        AppSaverSettings(
            protectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: false,
            gamingModeEnabled = prefs[Keys.GAMING_MODE_ENABLED] ?: false,
            autoGamingMode = prefs[Keys.AUTO_GAMING_MODE] ?: true,
            autoRestartOnBoot = prefs[Keys.AUTO_RESTART_ON_BOOT] ?: true,
            notifyOnProcessExit = prefs[Keys.NOTIFY_ON_PROCESS_EXIT] ?: true,
            showGameBarNotification = prefs[Keys.SHOW_GAME_BAR_NOTIFICATION] ?: true,
            lastUsageEventQueryTime = prefs[Keys.LAST_USAGE_QUERY_TIME] ?: 0L
        )
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        context.appSaverDataStore.edit { it[Keys.PROTECTION_ENABLED] = enabled }
    }

    suspend fun setGamingModeEnabled(enabled: Boolean) {
        context.appSaverDataStore.edit { it[Keys.GAMING_MODE_ENABLED] = enabled }
    }

    suspend fun setAutoGamingMode(enabled: Boolean) {
        context.appSaverDataStore.edit { it[Keys.AUTO_GAMING_MODE] = enabled }
    }

    suspend fun setAutoRestartOnBoot(enabled: Boolean) {
        context.appSaverDataStore.edit { it[Keys.AUTO_RESTART_ON_BOOT] = enabled }
    }

    suspend fun setNotifyOnProcessExit(enabled: Boolean) {
        context.appSaverDataStore.edit { it[Keys.NOTIFY_ON_PROCESS_EXIT] = enabled }
    }

    suspend fun setShowGameBarNotification(enabled: Boolean) {
        context.appSaverDataStore.edit { it[Keys.SHOW_GAME_BAR_NOTIFICATION] = enabled }
    }

    suspend fun setLastUsageEventQueryTime(timestamp: Long) {
        context.appSaverDataStore.edit { it[Keys.LAST_USAGE_QUERY_TIME] = timestamp }
    }
}
