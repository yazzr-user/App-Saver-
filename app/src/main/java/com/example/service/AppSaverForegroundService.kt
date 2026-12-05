package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.AppSaverApplication
import com.example.data.db.ProtectionEventType
import com.example.data.telemetry.SystemSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ServiceRuntimeState(
    val isRunning: Boolean = false,
    val startedAt: Long? = null,
    val lastCycleAt: Long? = null,
    val latestSnapshot: SystemSnapshot? = null,
    val lastError: String? = null
)

object ServiceStatusHolder {
    private val _state = MutableStateFlow(ServiceRuntimeState())
    val state: StateFlow<ServiceRuntimeState> = _state.asStateFlow()

    fun update(transform: (ServiceRuntimeState) -> ServiceRuntimeState) {
        _state.value = transform(_state.value)
    }
}

class AppSaverForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as AppSaverApplication
        val repo = app.container.repository

        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                serviceScope.launch {
                    repo.preferences.setProtectionEnabled(false)
                    repo.recordEvent(
                        packageName = packageName,
                        appName = "App Saver",
                        eventType = ProtectionEventType.SERVICE_STARTED,
                        details = "Protection paused from persistent notification"
                    )
                    AppSaverWatchdogWorker.cancel(applicationContext)
                    stopForegroundAndSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_GAMING_MODE -> {
                serviceScope.launch {
                    val current = repo.settingsFlow.first()
                    val next = !current.gamingModeEnabled
                    repo.preferences.setGamingModeEnabled(next)
                    repo.recordEvent(
                        packageName = packageName,
                        appName = "Game Shield",
                        eventType = ProtectionEventType.GAME_SHIELD_ACTIVE,
                        details = if (next) "Gaming Mode enabled from notification bar" else "Gaming Mode disabled from notification bar"
                    )
                    refreshNotificationNow()
                }
                return START_STICKY
            }
        }

        startForegroundSafely()
        ServiceStatusHolder.update {
            it.copy(
                isRunning = true,
                startedAt = it.startedAt ?: System.currentTimeMillis(),
                lastError = null
            )
        }

        serviceScope.launch {
            repo.preferences.setProtectionEnabled(true)
            AppSaverWatchdogWorker.schedulePeriodic(applicationContext)
            if (intent?.action != ACTION_REFRESH_NOTIFICATION) {
                repo.recordEvent(
                    packageName = packageName,
                    appName = "App Saver",
                    eventType = ProtectionEventType.SERVICE_STARTED,
                    details = "Persistent foreground service active (${Build.VERSION.RELEASE})"
                )
            }
            AppSaverTileService.requestTileRefresh(applicationContext)
        }

        startMonitorLoop()
        return START_STICKY
    }

    private fun startForegroundSafely() {
        val app = application as AppSaverApplication
        val initialSnapshot = app.container.telemetryProvider.captureSnapshot(0L).first
        val initialNotification = NotificationHelper.buildProtectionNotification(
            context = this,
            settings = com.example.data.preferences.AppSaverSettings(protectionEnabled = true),
            protectedApps = emptyList(),
            snapshot = initialSnapshot
        )

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

        ServiceCompat.startForeground(
            this,
            NotificationHelper.NOTIFICATION_ID_FOREGROUND,
            initialNotification,
            fgsType
        )
    }

    private fun startMonitorLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            val repo = (application as AppSaverApplication).container.repository
            var cycleIndex = 0
            while (isActive) {
                try {
                    val settings = repo.settingsFlow.first()
                    if (!settings.protectionEnabled) {
                        stopForegroundAndSelf()
                        break
                    }

                    val snapshot = repo.processTelemetryCycle()
                    ServiceStatusHolder.update {
                        it.copy(
                            isRunning = true,
                            lastCycleAt = System.currentTimeMillis(),
                            latestSnapshot = snapshot,
                            lastError = null
                        )
                    }

                    // Update notification every 3 cycles (~10-12s) or on first cycle to stay ultra-lightweight
                    if (cycleIndex % 3 == 0) {
                        val apps = repo.protectedAppsFlow.first()
                        val notification = NotificationHelper.buildProtectionNotification(
                            context = this@AppSaverForegroundService,
                            settings = settings,
                            protectedApps = apps,
                            snapshot = snapshot
                        )
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                        nm.notify(NotificationHelper.NOTIFICATION_ID_FOREGROUND, notification)
                    }
                    cycleIndex++

                    val intervalMs = if (settings.gamingModeEnabled) 2500L else 4500L
                    delay(intervalMs)
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    ServiceStatusHolder.update { it.copy(lastError = t.message ?: "Telemetry error") }
                    delay(5000L)
                }
            }
        }
    }

    private suspend fun refreshNotificationNow() {
        val repo = (application as AppSaverApplication).container.repository
        val settings = repo.settingsFlow.first()
        val apps = repo.protectedAppsFlow.first()
        val snapshot = ServiceStatusHolder.state.value.latestSnapshot
            ?: repo.telemetryProvider.captureSnapshot(0L).first
        val notification = NotificationHelper.buildProtectionNotification(
            context = this,
            settings = settings,
            protectedApps = apps,
            snapshot = snapshot
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NotificationHelper.NOTIFICATION_ID_FOREGROUND, notification)
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        ServiceStatusHolder.update { it.copy(isRunning = false, startedAt = null) }
        AppSaverTileService.requestTileRefresh(applicationContext)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Schedule WorkManager watchdog if user swiped App Saver from Recents while protection is ON
        AppSaverWatchdogWorker.scheduleOneTimeRecovery(applicationContext)
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        ServiceStatusHolder.update { it.copy(isRunning = false) }
        AppSaverTileService.requestTileRefresh(applicationContext)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_OR_UPDATE = "com.example.action.START_OR_UPDATE"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"
        const val ACTION_TOGGLE_GAMING_MODE = "com.example.action.TOGGLE_GAMING_MODE"
        const val ACTION_REFRESH_NOTIFICATION = "com.example.action.REFRESH_NOTIFICATION"

        fun start(context: Context, action: String = ACTION_START_OR_UPDATE): Result<Unit> {
            return runCatching {
                val intent = Intent(context, AppSaverForegroundService::class.java).apply {
                    this.action = action
                }
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AppSaverForegroundService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            runCatching { context.startService(intent) }
        }
    }
}
