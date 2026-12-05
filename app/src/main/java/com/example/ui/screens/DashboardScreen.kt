package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ObservedProcessState
import com.example.data.db.ProtectedAppEntity
import com.example.ui.AppSaverUiState
import com.example.ui.components.AppIconImage
import com.example.ui.components.GameBarCard
import com.example.ui.components.StatusPill
import com.example.ui.components.stateLabel
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: AppSaverUiState,
    onToggleProtection: (Boolean) -> Unit,
    onToggleGamingMode: (Boolean) -> Unit,
    onResumeApp: (ProtectedAppEntity) -> Unit,
    onOpenAppBatteryInfo: (ProtectedAppEntity) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = uiState.snapshot
    val permissions = snapshot?.permissions
    val protectedList = uiState.protectedApps.filter { it.isProtected }
    val priorityGame = protectedList.firstOrNull {
        it.isGame && (it.lastKnownState == ObservedProcessState.FOREGROUND ||
            it.lastKnownState == ObservedProcessState.BACKGROUND_ALIVE)
    } ?: protectedList.firstOrNull { it.isGame }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // 1. Hero One-Tap Protection Card
        item {
            val glowColor = if (uiState.serviceState.isRunning) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            }
            val surfaceBg = MaterialTheme.colorScheme.surfaceContainer

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = surfaceBg,
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (uiState.serviceState.isRunning) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(glowColor, surfaceBg.copy(alpha = 0f)),
                                    center = Offset(size.width * 0.85f, size.height * 0.2f),
                                    radius = size.width * 0.65f
                                )
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (uiState.serviceState.isRunning) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (uiState.serviceState.isRunning) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (uiState.serviceState.isRunning) {
                                            "Protection Active"
                                        } else {
                                            "Protection Paused"
                                        },
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(
                                            text = if (uiState.serviceState.isRunning) {
                                                "FGS RUNNING"
                                            } else {
                                                "SERVICE IDLE"
                                            },
                                            isActive = uiState.serviceState.isRunning
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${protectedList.size} protected",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onRefreshTelemetry,
                                modifier = Modifier.testTag("refresh_telemetry_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh_telemetry)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = if (uiState.serviceState.isRunning) {
                                "Foreground persistence & WorkManager watchdog active. Protected apps & games are monitored without killing processes or clearing cache."
                            } else {
                                "Start App Saver's lightweight foreground service to monitor app transitions, maintain Game Shield status, and preserve sessions."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = { onToggleProtection(!uiState.settings.protectionEnabled) },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.settings.protectionEnabled) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = if (uiState.settings.protectionEnabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("protection_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = stringResource(R.string.cd_protection_toggle)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (uiState.settings.protectionEnabled) {
                                    "Pause Background Protection"
                                } else {
                                    "Start One-Tap Protection"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 2. Permission Action Card (only shown when critical permissions are missing)
        if (permissions != null && (!permissions.hasUsageStatsAccess || !permissions.isBatteryOptimizationIgnored)) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Setup Needed for Real Detection",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Grant Usage Access so App Saver can detect when Free Fire or other apps move to background, and exempt App Saver from battery killing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!permissions.hasUsageStatsAccess) {
                                OutlinedButton(
                                    onClick = onRequestUsageAccess,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("grant_usage_access_btn")
                                ) {
                                    Text("Usage Access")
                                }
                            }
                            if (!permissions.isBatteryOptimizationIgnored) {
                                OutlinedButton(
                                    onClick = onRequestBatteryExemption,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("grant_battery_exempt_btn")
                                ) {
                                    Text("Battery Exempt")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Compact Low-RAM Game Bar
        item {
            GameBarCard(
                gamingModeEnabled = uiState.settings.gamingModeEnabled,
                protectionEnabled = uiState.settings.protectionEnabled,
                activeGame = priorityGame,
                snapshot = snapshot,
                onToggleGamingMode = onToggleGamingMode,
                onResumeGame = onResumeApp,
                onOpenGameBatteryInfo = onOpenAppBatteryInfo,
                onPickGamesClick = onNavigateToApps
            )
        }

        // 4. Real RAM & Battery Telemetry Grid
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // RAM Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "RAM STATUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        val usedPct = snapshot?.ram?.usedPercent ?: 0
                        val progress by animateFloatAsState(
                            targetValue = usedPct / 100f,
                            label = "ramProgress"
                        )
                        Text(
                            text = snapshot?.let { "${it.ram.availableMb} MB free" } ?: "-- MB",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = snapshot?.let {
                                "${it.ram.usedMb} / ${it.ram.totalMb} MB ($usedPct%)"
                            } ?: "Reading memory...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            strokeCap = StrokeCap.Round,
                            color = if (snapshot?.ram?.isLowMemory == true) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = snapshot?.let {
                                "App Saver: ${String.format(Locale.US, "%.1f", it.ram.appSaverPssMb)} MB"
                            } ?: "App Saver: --",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                // Battery Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (snapshot?.battery?.isPowerSaveMode == true) {
                                    Icons.Rounded.BatteryAlert
                                } else {
                                    Icons.Rounded.BatteryChargingFull
                                },
                                contentDescription = null,
                                tint = if (snapshot?.battery?.isPowerSaveMode == true) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "BATTERY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = snapshot?.let { "${it.battery.levelPercent}%" } ?: "--%",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = snapshot?.let {
                                "${it.battery.chargingSource} • ${String.format(Locale.US, "%.1f", it.battery.temperatureCelsius)}°C"
                            } ?: "Reading battery...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        val batProgress by animateFloatAsState(
                            targetValue = (snapshot?.battery?.levelPercent ?: 0) / 100f,
                            label = "batProgress"
                        )
                        LinearProgressIndicator(
                            progress = { batProgress },
                            strokeCap = StrokeCap.Round,
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                snapshot?.battery?.isPowerSaveMode == true -> "OS Battery Saver: ON"
                                permissions?.isBatteryOptimizationIgnored == true -> "Exemption: Unrestricted"
                                else -> "Exemption: Optimized"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (permissions?.isBatteryOptimizationIgnored == true) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }
                }
            }
        }

        // 5. Protected Apps Section Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Protected Applications",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(
                    onClick = onNavigateToApps,
                    modifier = Modifier.testTag("manage_apps_link")
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Manage")
                }
            }
        }

        if (protectedList.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToApps() }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No apps protected yet",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap Manage to add Free Fire, games, or apps you want to monitor and resume without restarts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(protectedList, key = { it.packageName }) { app ->
                ProtectedAppQuickCard(
                    app = app,
                    onResume = { onResumeApp(app) },
                    onBatterySettings = { onOpenAppBatteryInfo(app) }
                )
            }
        }

        // 6. Honest Android Guarantee Note
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Honest Android Behavior",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Android does not allow non-root apps to force-lock another app's process forever. App Saver uses every legitimate persistence tool (Foreground Service, WorkManager, UsageStats, Battery Exemption, and task-preserving resume) and never kills or clears Free Fire.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = onNavigateToSettings,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("View System Readiness & Limits")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtectedAppQuickCard(
    app: ProtectedAppEntity,
    onResume: () -> Unit,
    onBatterySettings: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AppIconImage(
                    packageName = app.packageName,
                    appName = app.appName,
                    size = 42.dp
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (app.isGame) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "GAME",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = stateLabel(app.lastKnownState),
                        style = MaterialTheme.typography.labelSmall,
                        color = when (app.lastKnownState) {
                            ObservedProcessState.FOREGROUND -> MaterialTheme.colorScheme.primary
                            ObservedProcessState.BACKGROUND_ALIVE -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBatterySettings,
                    modifier = Modifier.testTag("battery_info_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = stringResource(R.string.cd_app_battery_settings, app.appName),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onResume,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("resume_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_resume_app, app.appName),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Resume", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
