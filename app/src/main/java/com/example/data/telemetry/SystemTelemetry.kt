package com.example.data.telemetry

data class RamStats(
    val totalMb: Long,
    val availableMb: Long,
    val usedMb: Long,
    val usedPercent: Int,
    val lowMemoryThresholdMb: Long,
    val isLowMemory: Boolean,
    val appSaverPssMb: Float
)

data class BatteryStats(
    val levelPercent: Int,
    val isCharging: Boolean,
    val chargingSource: String,
    val temperatureCelsius: Float,
    val voltageMv: Int,
    val healthLabel: String,
    val isPowerSaveMode: Boolean,
    val isDozeIdle: Boolean
)

data class NetworkStats(
    val isConnected: Boolean,
    val transportLabel: String,
    val isMetered: Boolean
)

data class PermissionStatus(
    val hasUsageStatsAccess: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val hasPostNotifications: Boolean,
    val isBackgroundRestricted: Boolean,
    val standbyBucketLabel: String,
    val androidVersionLabel: String
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isGame: Boolean,
    val isSystemApp: Boolean
)

data class ForegroundTransitionEvent(
    val packageName: String,
    val isForeground: Boolean,
    val timestamp: Long
)

data class SystemSnapshot(
    val ram: RamStats,
    val battery: BatteryStats,
    val network: NetworkStats,
    val permissions: PermissionStatus,
    val activeForegroundPackage: String?,
    val capturedAt: Long = System.currentTimeMillis()
)
