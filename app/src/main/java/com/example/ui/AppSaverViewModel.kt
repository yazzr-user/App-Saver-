package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppSaverApplication
import com.example.data.db.ProtectedAppEntity
import com.example.data.db.ProtectionEventEntity
import com.example.data.db.ProtectionEventType
import com.example.data.preferences.AppSaverSettings
import com.example.data.telemetry.InstalledAppInfo
import com.example.data.telemetry.SystemSnapshot
import com.example.service.AppSaverForegroundService
import com.example.service.AppSaverTileService
import com.example.service.AppSaverWatchdogWorker
import com.example.service.ServiceRuntimeState
import com.example.service.ServiceStatusHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppsFilter {
    ALL,
    GAMES,
    PROTECTED
}

data class AppSaverUiState(
    val settings: AppSaverSettings = AppSaverSettings(),
    val protectedApps: List<ProtectedAppEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val events: List<ProtectionEventEntity> = emptyList(),
    val serviceState: ServiceRuntimeState = ServiceRuntimeState(),
    val snapshot: SystemSnapshot? = null,
    val searchQuery: String = "",
    val appsFilter: AppsFilter = AppsFilter.ALL,
    val showSystemApps: Boolean = false,
    val isLoadingApps: Boolean = true,
    val statusBannerMessage: String? = null
)

class AppSaverViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as AppSaverApplication).container.repository

    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val snapshotFlow = MutableStateFlow<SystemSnapshot?>(null)
    private val searchQueryFlow = MutableStateFlow("")
    private val appsFilterFlow = MutableStateFlow(AppsFilter.ALL)
    private val showSystemAppsFlow = MutableStateFlow(false)
    private val isLoadingAppsFlow = MutableStateFlow(true)
    private val statusBannerFlow = MutableStateFlow<String?>(null)

    private val baseDataFlow = combine(
        repo.settingsFlow,
        repo.protectedAppsFlow,
        installedAppsFlow,
        repo.recentEventsFlow,
        ServiceStatusHolder.state
    ) { settings, protectedApps, installedApps, events, serviceState ->
        BaseDataTuple(settings, protectedApps, installedApps, events, serviceState)
    }

    private val uiFiltersFlow = combine(
        snapshotFlow,
        searchQueryFlow,
        appsFilterFlow,
        showSystemAppsFlow,
        isLoadingAppsFlow
    ) { snapshot, query, filter, showSystem, isLoading ->
        UiFiltersTuple(snapshot, query, filter, showSystem, isLoading)
    }

    val uiState: StateFlow<AppSaverUiState> = combine(
        baseDataFlow,
        uiFiltersFlow,
        statusBannerFlow
    ) { base, filters, banner ->
        AppSaverUiState(
            settings = base.settings,
            protectedApps = base.protectedApps,
            installedApps = base.installedApps,
            events = base.events,
            serviceState = base.serviceState,
            snapshot = base.serviceState.latestSnapshot ?: filters.snapshot,
            searchQuery = filters.searchQuery,
            appsFilter = filters.appsFilter,
            showSystemApps = filters.showSystemApps,
            isLoadingApps = filters.isLoadingApps,
            statusBannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSaverUiState()
    )

    init {
        refreshInstalledApps()
        startForegroundTelemetryLoop()
    }

    private fun startForegroundTelemetryLoop() {
        viewModelScope.launch {
            while (isActive) {
                val snap = repo.processTelemetryCycle()
                snapshotFlow.value = snap
                delay(3500L)
            }
        }
    }

    fun refreshTelemetryNow() {
        viewModelScope.launch {
            snapshotFlow.value = repo.processTelemetryCycle()
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            isLoadingAppsFlow.value = true
            installedAppsFlow.value = repo.getInstalledApps()
            isLoadingAppsFlow.value = false
        }
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setAppsFilter(filter: AppsFilter) {
        appsFilterFlow.value = filter
    }

    fun setShowSystemApps(show: Boolean) {
        showSystemAppsFlow.value = show
    }

    fun dismissBanner() {
        statusBannerFlow.value = null
    }

    fun toggleMasterProtection(enabled: Boolean) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            repo.preferences.setProtectionEnabled(enabled)
            if (enabled) {
                val result = AppSaverForegroundService.start(ctx)
                if (result.isFailure) {
                    statusBannerFlow.value =
                        "Could not start service: ${result.exceptionOrNull()?.localizedMessage ?: "Permission required"}"
                } else {
                    AppSaverWatchdogWorker.schedulePeriodic(ctx)
                    statusBannerFlow.value = "App Saver background persistence active"
                }
            } else {
                AppSaverWatchdogWorker.cancel(ctx)
                AppSaverForegroundService.stop(ctx)
                statusBannerFlow.value = "Background protection paused"
            }
            AppSaverTileService.requestTileRefresh(ctx)
        }
    }

    fun toggleGamingMode(enabled: Boolean) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            repo.preferences.setGamingModeEnabled(enabled)
            repo.recordEvent(
                packageName = ctx.packageName,
                appName = "Game Shield",
                eventType = ProtectionEventType.GAME_SHIELD_ACTIVE,
                details = if (enabled) {
                    "Gaming Protection Mode active — zero cache clear, zero process kills, network untouched"
                } else {
                    "Gaming Protection Mode turned off"
                }
            )
            if (uiState.value.settings.protectionEnabled) {
                AppSaverForegroundService.start(ctx, AppSaverForegroundService.ACTION_REFRESH_NOTIFICATION)
            }
            AppSaverTileService.requestTileRefresh(ctx)
        }
    }

    fun toggleAutoGamingMode(enabled: Boolean) {
        viewModelScope.launch { repo.preferences.setAutoGamingMode(enabled) }
    }

    fun toggleAutoRestartOnBoot(enabled: Boolean) {
        viewModelScope.launch { repo.preferences.setAutoRestartOnBoot(enabled) }
    }

    fun toggleNotifyOnExit(enabled: Boolean) {
        viewModelScope.launch { repo.preferences.setNotifyOnProcessExit(enabled) }
    }

    fun toggleAppProtection(app: InstalledAppInfo, protect: Boolean) {
        viewModelScope.launch {
            repo.addOrToggleProtectedApp(app, protect)
            if (uiState.value.settings.protectionEnabled) {
                AppSaverForegroundService.start(
                    getApplication(),
                    AppSaverForegroundService.ACTION_REFRESH_NOTIFICATION
                )
            }
        }
    }

    fun toggleProtectedEntity(entity: ProtectedAppEntity, protect: Boolean) {
        viewModelScope.launch {
            repo.addOrToggleProtectedApp(
                InstalledAppInfo(
                    packageName = entity.packageName,
                    appName = entity.appName,
                    isGame = entity.isGame,
                    isSystemApp = false
                ),
                protect
            )
            if (uiState.value.settings.protectionEnabled) {
                AppSaverForegroundService.start(
                    getApplication(),
                    AppSaverForegroundService.ACTION_REFRESH_NOTIFICATION
                )
            }
        }
    }

    fun setPreserveSession(packageName: String, preserve: Boolean) {
        viewModelScope.launch {
            repo.setPreserveSession(packageName, preserve)
        }
    }

    fun protectAllInstalledGames() {
        viewModelScope.launch {
            val games = installedAppsFlow.value.filter { it.isGame }
            for (game in games) {
                repo.addOrToggleProtectedApp(game, true)
            }
            statusBannerFlow.value = if (games.isNotEmpty()) {
                "Protected ${games.size} detected game${if (games.size == 1) "" else "s"}"
            } else {
                "No games detected yet — you can select any app manually"
            }
        }
    }

    fun setAllProtected(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAllProtected(enabled)
            if (uiState.value.settings.protectionEnabled) {
                AppSaverForegroundService.start(
                    getApplication(),
                    AppSaverForegroundService.ACTION_REFRESH_NOTIFICATION
                )
            }
        }
    }

    fun removeProtectedApp(packageName: String) {
        viewModelScope.launch { repo.removeApp(packageName) }
    }

    fun clearHistory() {
        viewModelScope.launch { repo.clearHistory() }
    }

    fun resumeProtectedApp(packageName: String, appName: String) {
        val ctx = getApplication<Application>()
        val launchIntent = repo.buildResumeIntent(packageName)
        if (launchIntent != null) {
            runCatching { ctx.startActivity(launchIntent) }
                .onSuccess {
                    viewModelScope.launch {
                        repo.recordEvent(
                            packageName = packageName,
                            appName = appName,
                            eventType = ProtectionEventType.APP_RESUMED_BY_USER,
                            details = "Resumed $appName via task-preserving launch intent"
                        )
                    }
                }
                .onFailure {
                    statusBannerFlow.value = "Unable to resume $appName on this device"
                }
        } else {
            statusBannerFlow.value = "$appName has no launchable activity"
        }
    }

    fun openAppBatterySettings(packageName: String) {
        val ctx = getApplication<Application>()
        val intent = repo.buildAppInfoIntent(packageName)
        runCatching { ctx.startActivity(intent) }
    }

    fun openUsageAccessSettings() {
        val ctx = getApplication<Application>()
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }.onFailure {
            openAppBatterySettings(ctx.packageName)
        }
    }

    fun requestBatteryOptimizationExemption() {
        val ctx = getApplication<Application>()
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${ctx.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(directIntent) }.onFailure {
            val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { ctx.startActivity(listIntent) }.onFailure {
                openAppBatterySettings(ctx.packageName)
            }
        }
    }

    fun openNotificationSettings() {
        val ctx = getApplication<Application>()
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            repo.buildAppInfoIntent(ctx.packageName)
        }
        runCatching { ctx.startActivity(intent) }
    }

    private data class BaseDataTuple(
        val settings: AppSaverSettings,
        val protectedApps: List<ProtectedAppEntity>,
        val installedApps: List<InstalledAppInfo>,
        val events: List<ProtectionEventEntity>,
        val serviceState: ServiceRuntimeState
    )

    private data class UiFiltersTuple(
        val snapshot: SystemSnapshot?,
        val searchQuery: String,
        val appsFilter: AppsFilter,
        val showSystemApps: Boolean,
        val isLoadingApps: Boolean
    )

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return AppSaverViewModel(application) as T
        }
    }
}
