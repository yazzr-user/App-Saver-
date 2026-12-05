package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.ObservedProcessState
import com.example.data.db.ProtectedAppEntity
import com.example.data.preferences.AppSaverSettings
import com.example.data.telemetry.SystemSnapshot

object NotificationHelper {
    const val CHANNEL_PROTECTION = "app_saver_protection_channel"
    const val CHANNEL_ALERTS = "app_saver_alerts_channel"
    const val NOTIFICATION_ID_FOREGROUND = 1001
    const val NOTIFICATION_ID_ALERT = 1002

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val protectionChannel = NotificationChannel(
                CHANNEL_PROTECTION,
                context.getString(R.string.channel_protection_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_protection_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_alerts_desc)
            }

            nm.createNotificationChannel(protectionChannel)
            nm.createNotificationChannel(alertsChannel)
        }
    }

    fun buildProtectionNotification(
        context: Context,
        settings: AppSaverSettings,
        protectedApps: List<ProtectedAppEntity>,
        snapshot: SystemSnapshot?
    ): Notification {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            10,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleGameIntent = Intent(context, AppSaverForegroundService::class.java).apply {
            action = AppSaverForegroundService.ACTION_TOGGLE_GAMING_MODE
        }
        val toggleGamePending = PendingIntent.getService(
            context,
            11,
            toggleGameIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, AppSaverForegroundService::class.java).apply {
            action = AppSaverForegroundService.ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(
            context,
            12,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeList = protectedApps.filter { it.isProtected }
        val activeGame = activeList.firstOrNull {
            it.isGame && (it.lastKnownState == ObservedProcessState.FOREGROUND ||
                it.lastKnownState == ObservedProcessState.BACKGROUND_ALIVE)
        } ?: activeList.firstOrNull { it.isGame }

        val title = when {
            settings.gamingModeEnabled && activeGame != null ->
                "Game Shield Active • ${activeGame.appName}"
            settings.gamingModeEnabled ->
                "Game Shield Active • ${activeList.size} Protected"
            else ->
                "App Saver Active • ${activeList.size} App${if (activeList.size == 1) "" else "s"} Tracked"
        }

        val ramText = snapshot?.let { "${it.ram.availableMb} MB free" } ?: "Telemetry ready"
        val batText = snapshot?.let {
            val ch = if (it.battery.isCharging) "+" else ""
            "${it.battery.levelPercent}%$ch"
        } ?: "--%"
        val netText = snapshot?.network?.transportLabel ?: "Network"

        val stateSummary = when {
            activeGame?.lastKnownState == ObservedProcessState.FOREGROUND ->
                "${activeGame.appName} in foreground • Untouched"
            activeGame?.lastKnownState == ObservedProcessState.BACKGROUND_ALIVE ->
                "${activeGame.appName} preserved in background"
            activeList.isNotEmpty() ->
                "Monitoring sessions • No cache/process kills"
            else ->
                "Select apps or games in App Saver"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_PROTECTION)
            .setSmallIcon(R.drawable.ic_shield_bolt)
            .setContentTitle(title)
            .setContentText("$ramText • Bat $batText • $netText")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$stateSummary\nRAM: $ramText • Battery: $batText • Net: $netText")
            )
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                R.drawable.ic_shield_bolt,
                if (settings.gamingModeEnabled) "Game Mode: ON" else "Game Mode: OFF",
                toggleGamePending
            )
            .addAction(
                R.drawable.ic_shield_bolt,
                "Pause",
                stopPending
            )

        // Optional quick Resume action for the primary protected game/app
        val resumeTarget = activeGame ?: activeList.firstOrNull()
        if (resumeTarget != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(resumeTarget.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT)
            }
            if (launchIntent != null) {
                val resumePending = PendingIntent.getActivity(
                    context,
                    13,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    R.drawable.ic_shield_bolt,
                    "Resume ${resumeTarget.appName.take(12)}",
                    resumePending
                )
            }
        }

        return builder.build()
    }

    fun showRecoveryAlert(context: Context, title: String, message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            20,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_shield_bolt)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ALERT, notification)
    }
}
