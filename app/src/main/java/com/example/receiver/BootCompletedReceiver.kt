package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.AppSaverApplication
import com.example.data.db.ProtectionEventType
import com.example.service.AppSaverForegroundService
import com.example.service.AppSaverWatchdogWorker
import com.example.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? AppSaverApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = app.container.repository
                val settings = repo.settingsFlow.first()
                if (settings.protectionEnabled && settings.autoRestartOnBoot) {
                    AppSaverWatchdogWorker.schedulePeriodic(context.applicationContext)

                    val startResult = AppSaverForegroundService.start(
                        context.applicationContext,
                        AppSaverForegroundService.ACTION_START_OR_UPDATE
                    )

                    if (startResult.isSuccess) {
                        repo.recordEvent(
                            packageName = context.packageName,
                            appName = "Boot Receiver",
                            eventType = ProtectionEventType.BOOT_RESTART_ATTEMPT,
                            details = "App Saver service restarted after device boot/update"
                        )
                    } else {
                        val reason = startResult.exceptionOrNull()?.javaClass?.simpleName ?: "System restriction"
                        repo.recordEvent(
                            packageName = context.packageName,
                            appName = "Boot Receiver",
                            eventType = ProtectionEventType.BOOT_RESTART_DEFERRED,
                            details = "Android ${Build.VERSION.RELEASE} restricted FGS launch from boot ($reason). WorkManager watchdog scheduled; tap notification to resume."
                        )
                        NotificationHelper.showRecoveryAlert(
                            context = context.applicationContext,
                            title = "Resume App Saver Protection",
                            message = "Device restarted. Tap to reactivate background protection & Game Shield."
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
