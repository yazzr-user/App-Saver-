package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AppSaverApplication
import com.example.data.db.ProtectionEventType
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class AppSaverWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AppSaverApplication ?: return Result.success()
        val repo = app.container.repository
        val settings = repo.settingsFlow.first()

        if (!settings.protectionEnabled) {
            return Result.success()
        }

        if (!ServiceStatusHolder.state.value.isRunning) {
            val startResult = AppSaverForegroundService.start(
                applicationContext,
                AppSaverForegroundService.ACTION_START_OR_UPDATE
            )
            if (startResult.isSuccess) {
                repo.recordEvent(
                    packageName = applicationContext.packageName,
                    appName = "App Saver Watchdog",
                    eventType = ProtectionEventType.SERVICE_RECOVERED,
                    details = "WorkManager watchdog recovered App Saver foreground service"
                )
            } else {
                val reason = startResult.exceptionOrNull()?.javaClass?.simpleName ?: "Restricted"
                repo.recordEvent(
                    packageName = applicationContext.packageName,
                    appName = "App Saver Watchdog",
                    eventType = ProtectionEventType.BOOT_RESTART_DEFERRED,
                    details = "Android background FGS restriction ($reason) prevented auto-restart; tap notification to resume."
                )
                NotificationHelper.showRecoveryAlert(
                    context = applicationContext,
                    title = "App Saver Paused by System",
                    message = "Android blocked background service restart ($reason). Tap to resume protection."
                )
            }
        } else {
            // Keep telemetry fresh if service is already running
            repo.processTelemetryCycle()
        }

        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "app_saver_watchdog_periodic"
        private const val RECOVERY_WORK_NAME = "app_saver_watchdog_recovery"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<AppSaverWatchdogWorker>(
                15, TimeUnit.MINUTES
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun scheduleOneTimeRecovery(context: Context) {
            val request = OneTimeWorkRequestBuilder<AppSaverWatchdogWorker>()
                .setInitialDelay(3, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                RECOVERY_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(RECOVERY_WORK_NAME)
        }
    }
}
