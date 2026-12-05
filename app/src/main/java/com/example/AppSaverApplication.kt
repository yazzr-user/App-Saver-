package com.example

import android.app.Application
import com.example.data.db.AppSaverDatabase
import com.example.data.preferences.AppSaverPreferences
import com.example.data.repository.AppSaverRepository
import com.example.data.telemetry.SystemTelemetryProvider
import com.example.service.NotificationHelper

class AppContainer(application: Application) {
    val database: AppSaverDatabase by lazy { AppSaverDatabase.getInstance(application) }
    val preferences: AppSaverPreferences by lazy { AppSaverPreferences(application) }
    val telemetryProvider: SystemTelemetryProvider by lazy { SystemTelemetryProvider(application) }
    val repository: AppSaverRepository by lazy {
        AppSaverRepository(
            context = application,
            dao = database.appSaverDao(),
            preferences = preferences,
            telemetryProvider = telemetryProvider
        )
    }
}

class AppSaverApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createNotificationChannels(this)
    }
}
