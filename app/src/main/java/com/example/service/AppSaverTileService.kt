package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.AppSaverApplication
import com.example.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppSaverTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val app = application as? AppSaverApplication ?: return@launch
            val settings = app.container.repository.settingsFlow.first()
            val active = ServiceStatusHolder.state.value.isRunning || settings.protectionEnabled
            val tile = qsTile ?: return@launch
            tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = when {
                    active && settings.gamingModeEnabled -> "Game Shield"
                    active -> "Monitoring"
                    else -> "Paused"
                }
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val app = application as? AppSaverApplication ?: return
        scope.launch {
            val repo = app.container.repository
            val settings = repo.settingsFlow.first()
            val shouldEnable = !(ServiceStatusHolder.state.value.isRunning || settings.protectionEnabled)
            if (shouldEnable) {
                repo.preferences.setProtectionEnabled(true)
                val result = AppSaverForegroundService.start(applicationContext)
                if (result.isFailure) {
                    val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        val pending = android.app.PendingIntent.getActivity(
                            applicationContext,
                            99,
                            launchIntent,
                            android.app.PendingIntent.FLAG_IMMUTABLE
                        )
                        startActivityAndCollapse(pending)
                    } else {
                        @Suppress("DEPRECATION")
                        startActivityAndCollapse(launchIntent)
                    }
                }
            } else {
                repo.preferences.setProtectionEnabled(false)
                AppSaverForegroundService.stop(applicationContext)
            }
            onStartListening()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun requestTileRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, AppSaverTileService::class.java)
                )
            }
        }
    }
}
