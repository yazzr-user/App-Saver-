package com.example.data.telemetry

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import androidx.core.content.ContextCompat

class SystemTelemetryProvider(private val context: Context) {

    private val knownGamePackages = setOf(
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.tencent.ig",
        "com.pubg.imobile",
        "com.pubg.krmobile",
        "com.activision.callofduty.shooter",
        "com.mobile.legends",
        "com.miHoYo.GenshinImpact",
        "com.HoYoverse.hkrpgoversea",
        "com.supercell.clashofclans",
        "com.supercell.brawlstars",
        "com.roblox.client",
        "com.mojang.minecraftpe",
        "com.ea.gp.fifamobile",
        "com.innersloth.spacemafia"
    )

    fun captureSnapshot(sinceUsageMs: Long): Pair<SystemSnapshot, List<ForegroundTransitionEvent>> {
        val permissions = readPermissionStatus()
        val ram = readRamStats()
        val battery = readBatteryStats()
        val network = readNetworkStats()
        val transitions = if (permissions.hasUsageStatsAccess) {
            queryUsageTransitions(sinceUsageMs)
        } else {
            emptyList()
        }
        val activeForeground = transitions.lastOrNull { it.isForeground }?.packageName
            ?: if (permissions.hasUsageStatsAccess) inferCurrentForegroundPackage() else null

        val snapshot = SystemSnapshot(
            ram = ram,
            battery = battery,
            network = network,
            permissions = permissions,
            activeForegroundPackage = activeForeground
        )
        return snapshot to transitions
    }

    fun readRamStats(): RamStats {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val usedPercent = ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100)
        val thresholdMb = (memInfo.threshold / (1024L * 1024L)).coerceAtLeast(0L)

        val pssInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(pssInfo)
        val pssMb = pssInfo.totalPss / 1024f

        return RamStats(
            totalMb = totalMb,
            availableMb = availMb,
            usedMb = usedMb,
            usedPercent = usedPercent,
            lowMemoryThresholdMb = thresholdMb,
            isLowMemory = memInfo.lowMemory,
            appSaverPssMb = pssMb
        )
    }

    fun readBatteryStats(): BatteryStats {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (isCharging) "Charging" else "Battery"
        }

        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = rawTemp / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

        val health = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val healthLabel = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Normal"
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isPowerSave = powerManager.isPowerSaveMode
        val isDoze = powerManager.isDeviceIdleMode

        return BatteryStats(
            levelPercent = percent,
            isCharging = isCharging,
            chargingSource = source,
            temperatureCelsius = tempC,
            voltageMv = voltageMv,
            healthLabel = healthLabel,
            isPowerSaveMode = isPowerSave,
            isDozeIdle = isDoze
        )
    }

    fun readNetworkStats(): NetworkStats {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null
        val isConnected = caps != null && (
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            )
        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val isMetered = cm.isActiveNetworkMetered
        return NetworkStats(
            isConnected = isConnected,
            transportLabel = transport,
            isMetered = isMetered
        )
    }

    fun readPermissionStatus(): PermissionStatus {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        val hasUsageStats = if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isIgnoringBatteryOpt = powerManager.isIgnoringBatteryOptimizations(context.packageName)

        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val isBgRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            activityManager.isBackgroundRestricted
        } else {
            false
        }

        val standbyLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            when (usm.appStandbyBucket) {
                UsageStatsManager.STANDBY_BUCKET_ACTIVE -> "Active"
                UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> "Working Set"
                UsageStatsManager.STANDBY_BUCKET_FREQUENT -> "Frequent"
                UsageStatsManager.STANDBY_BUCKET_RARE -> "Rare"
                45 -> "Restricted"
                else -> "Standard"
            }
        } else {
            "N/A (< Android 9)"
        }

        val androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

        return PermissionStatus(
            hasUsageStatsAccess = hasUsageStats,
            isBatteryOptimizationIgnored = isIgnoringBatteryOpt,
            hasPostNotifications = hasNotifications,
            isBackgroundRestricted = isBgRestricted,
            standbyBucketLabel = standbyLabel,
            androidVersionLabel = androidVersionLabel
        )
    }

    fun queryUsageTransitions(sinceMs: Long): List<ForegroundTransitionEvent> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val start = if (sinceMs > 0L) sinceMs else (now - 10 * 60 * 1000L)
        val events = usm.queryEvents(start, now) ?: return emptyList()

        val result = mutableListOf<ForegroundTransitionEvent>()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == context.packageName) continue

            val type = event.eventType
            val isFg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                type == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                type == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val isBg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                type == UsageEvents.Event.ACTIVITY_PAUSED || type == UsageEvents.Event.ACTIVITY_STOPPED
            } else {
                @Suppress("DEPRECATION")
                type == UsageEvents.Event.MOVE_TO_BACKGROUND
            }

            if (isFg) {
                result.add(ForegroundTransitionEvent(pkg, true, event.timeStamp))
            } else if (isBg) {
                result.add(ForegroundTransitionEvent(pkg, false, event.timeStamp))
            }
        }
        return result
    }

    fun inferCurrentForegroundPackage(): String? {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000L, now)
            ?: return null
        return stats.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    fun loadInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val apps = mutableListOf<InstalledAppInfo>()

        for (resolveInfo in resolveInfos) {
            val appInfo = resolveInfo.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val label = resolveInfo.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            val isGame = isAppGame(appInfo, pkg, label)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            apps.add(
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    isGame = isGame,
                    isSystemApp = isSystem
                )
            )
        }

        return apps.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isGame }
                .thenBy { it.isSystemApp }
                .thenBy { it.appName.lowercase() }
        )
    }

    private fun isAppGame(appInfo: ApplicationInfo, packageName: String, label: String): Boolean {
        if (packageName in knownGamePackages) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            appInfo.category == ApplicationInfo.CATEGORY_GAME
        ) {
            return true
        }
        @Suppress("DEPRECATION")
        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
            return true
        }
        val lowerName = label.lowercase()
        return lowerName.contains("free fire") || lowerName.contains("pubg") || lowerName.contains("call of duty")
    }
}
