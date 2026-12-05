package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.example.data.db.AppSaverDao
import com.example.data.db.ObservedProcessState
import com.example.data.db.ProtectedAppEntity
import com.example.data.db.ProtectionEventEntity
import com.example.data.db.ProtectionEventType
import com.example.data.preferences.AppSaverPreferences
import com.example.data.preferences.AppSaverSettings
import com.example.data.telemetry.InstalledAppInfo
import com.example.data.telemetry.SystemSnapshot
import com.example.data.telemetry.SystemTelemetryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class AppSaverRepository(
    private val context: Context,
    private val dao: AppSaverDao,
    val preferences: AppSaverPreferences,
    val telemetryProvider: SystemTelemetryProvider
) {

    val protectedAppsFlow: Flow<List<ProtectedAppEntity>> = dao.observeProtectedApps()
    val recentEventsFlow: Flow<List<ProtectionEventEntity>> = dao.observeRecentEvents()
    val settingsFlow: Flow<AppSaverSettings> = preferences.settingsFlow

    suspend fun getInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        telemetryProvider.loadInstalledLaunchableApps()
    }

    suspend fun addOrToggleProtectedApp(app: InstalledAppInfo, protect: Boolean) = withContext(Dispatchers.IO) {
        val existing = dao.getProtectedApp(app.packageName)
        val snapshot = telemetryProvider.captureSnapshot(0L).first
        if (existing == null) {
            dao.upsertProtectedApp(
                ProtectedAppEntity(
                    packageName = app.packageName,
                    appName = app.appName,
                    isGame = app.isGame,
                    isProtected = protect,
                    preserveSession = true
                )
            )
        } else {
            dao.setAppProtected(app.packageName, protect)
        }

        logEvent(
            packageName = app.packageName,
            appName = app.appName,
            eventType = if (protect) ProtectionEventType.PROTECTION_ENABLED else ProtectionEventType.PROTECTION_DISABLED,
            details = if (protect) {
                if (app.isGame) "Added to Game Shield (no cache clear, no process kill)"
                else "Added to background session protection"
            } else {
                "Protection paused for ${app.appName}"
            },
            snapshot = snapshot
        )
    }

    suspend fun setAllProtected(enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.setAllAppsProtected(enabled)
        val snapshot = telemetryProvider.captureSnapshot(0L).first
        logEvent(
            packageName = context.packageName,
            appName = "All Selected Apps",
            eventType = if (enabled) ProtectionEventType.PROTECTION_ENABLED else ProtectionEventType.PROTECTION_DISABLED,
            details = if (enabled) "Enabled protection for all tracked apps" else "Paused protection for all tracked apps",
            snapshot = snapshot
        )
    }

    suspend fun setPreserveSession(packageName: String, preserve: Boolean) = withContext(Dispatchers.IO) {
        dao.setPreserveSession(packageName, preserve)
    }

    suspend fun removeApp(packageName: String) = withContext(Dispatchers.IO) {
        dao.removeProtectedApp(packageName)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clearEvents()
    }

    suspend fun processTelemetryCycle(): SystemSnapshot = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val now = System.currentTimeMillis()
        val since = if (settings.lastUsageEventQueryTime > 0L) {
            settings.lastUsageEventQueryTime
        } else {
            now - 120_000L
        }

        val (snapshot, transitions) = telemetryProvider.captureSnapshot(since)
        if (snapshot.permissions.hasUsageStatsAccess) {
            preferences.setLastUsageEventQueryTime(now)
        }

        val trackedApps = dao.getActiveProtectedApps().associateBy { it.packageName }

        // Handle real foreground/background transitions for protected apps
        for (transition in transitions) {
            val tracked = trackedApps[transition.packageName] ?: continue
            if (transition.isForeground) {
                if (tracked.lastKnownState != ObservedProcessState.FOREGROUND) {
                    val updated = tracked.copy(
                        lastKnownState = ObservedProcessState.FOREGROUND,
                        lastSeenForegroundAt = transition.timestamp,
                        protectionCount = tracked.protectionCount + 1
                    )
                    dao.updateProtectedApp(updated)
                    logEvent(
                        packageName = tracked.packageName,
                        appName = tracked.appName,
                        eventType = ProtectionEventType.MOVED_FOREGROUND,
                        details = if (tracked.isGame && settings.autoGamingMode) {
                            "Game active in foreground — Auto Gaming Shield engaged"
                        } else {
                            "App resumed in foreground"
                        },
                        snapshot = snapshot
                    )
                    if (tracked.isGame && settings.autoGamingMode && !settings.gamingModeEnabled) {
                        preferences.setGamingModeEnabled(true)
                        logEvent(
                            packageName = tracked.packageName,
                            appName = tracked.appName,
                            eventType = ProtectionEventType.GAME_SHIELD_ACTIVE,
                            details = "Auto Gaming Mode activated for ${tracked.appName}",
                            snapshot = snapshot
                        )
                    }
                }
            } else {
                if (tracked.lastKnownState == ObservedProcessState.FOREGROUND ||
                    tracked.lastKnownState == ObservedProcessState.UNKNOWN
                ) {
                    val updated = tracked.copy(
                        lastKnownState = ObservedProcessState.BACKGROUND_ALIVE,
                        lastMovedToBackgroundAt = transition.timestamp
                    )
                    dao.updateProtectedApp(updated)
                    logEvent(
                        packageName = tracked.packageName,
                        appName = tracked.appName,
                        eventType = if (tracked.isGame) {
                            ProtectionEventType.GAME_BACKGROUND_DETECTED
                        } else {
                            ProtectionEventType.MOVED_BACKGROUND
                        },
                        details = if (tracked.isGame) {
                            "Game moved to background — keeping process untouched & cache intact"
                        } else {
                            "Moved to background — process preserved while Android memory allows"
                        },
                        snapshot = snapshot
                    )
                }
            }
        }

        // Honest low-memory / potential reclamation tracking
        if (snapshot.ram.isLowMemory) {
            val bgApps = dao.getActiveProtectedApps().filter {
                it.lastKnownState == ObservedProcessState.BACKGROUND_ALIVE
            }
            for (bgApp in bgApps) {
                val updated = bgApp.copy(lastKnownState = ObservedProcessState.SESSION_RESTORABLE)
                dao.updateProtectedApp(updated)
                logEvent(
                    packageName = bgApp.packageName,
                    appName = bgApp.appName,
                    eventType = ProtectionEventType.PROCESS_EXITED_OR_RECLAIMED,
                    details = "Device entered low-memory state (${snapshot.ram.availableMb} MB free). Android LMKD may reclaim cached background processes; returning restores saved session if supported.",
                    snapshot = snapshot
                )
            }
        }

        snapshot
    }

    suspend fun recordEvent(
        packageName: String,
        appName: String,
        eventType: ProtectionEventType,
        details: String
    ) = withContext(Dispatchers.IO) {
        val ram = telemetryProvider.readRamStats()
        val battery = telemetryProvider.readBatteryStats()
        dao.insertEvent(
            ProtectionEventEntity(
                packageName = packageName,
                appName = appName,
                eventType = eventType,
                details = details,
                ramFreeMb = ram.availableMb,
                batteryPercent = battery.levelPercent
            )
        )
        dao.trimOldEvents()
    }

    private suspend fun logEvent(
        packageName: String,
        appName: String,
        eventType: ProtectionEventType,
        details: String,
        snapshot: SystemSnapshot
    ) {
        dao.insertEvent(
            ProtectionEventEntity(
                packageName = packageName,
                appName = appName,
                eventType = eventType,
                details = details,
                ramFreeMb = snapshot.ram.availableMb,
                batteryPercent = snapshot.battery.levelPercent
            )
        )
        dao.trimOldEvents()
    }

    fun buildResumeIntent(packageName: String): Intent? {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return null
        // Bring existing task to front WITHOUT clearing task or recreating root activity
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT
        )
        return launchIntent
    }

    fun buildAppInfoIntent(packageName: String): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
