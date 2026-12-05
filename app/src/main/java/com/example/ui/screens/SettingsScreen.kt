package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.AppSaverUiState

@Composable
fun SettingsScreen(
    uiState: AppSaverUiState,
    onRequestUsageAccess: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleAutoRestartOnBoot: (Boolean) -> Unit,
    onToggleNotifyOnExit: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val permissions = uiState.snapshot?.permissions

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Permissions & System Readiness",
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Rounded.QueryStats,
                title = "Usage Access (PACKAGE_USAGE_STATS)",
                description = "Required to detect when Free Fire or protected apps move between foreground and background.",
                isGranted = permissions?.hasUsageStatsAccess == true,
                buttonText = if (permissions?.hasUsageStatsAccess == true) "Granted" else "Grant Access",
                onClick = onRequestUsageAccess,
                testTag = "settings_usage_access_btn"
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Battery Optimization Exemption",
                description = "Exempts App Saver from Android Doze throttling so monitoring & recovery remain reliable.",
                isGranted = permissions?.isBatteryOptimizationIgnored == true,
                buttonText = if (permissions?.isBatteryOptimizationIgnored == true) "Unrestricted" else "Exempt App",
                onClick = onRequestBatteryExemption,
                testTag = "settings_battery_exempt_btn"
            )
        }

        item {
            PermissionRowCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "Notifications (${if (Build.VERSION.SDK_INT >= 33) "Android 13+" else "Enabled"})",
                description = "Displays the persistent protection & Game Bar status notification.",
                isGranted = permissions?.hasPostNotifications == true,
                buttonText = if (permissions?.hasPostNotifications == true) "Allowed" else "Allow",
                onClick = onRequestNotifications,
                testTag = "settings_notifications_btn"
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("System Diagnostics", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    DiagnosticRow("OS Version", permissions?.androidVersionLabel ?: "Android ${Build.VERSION.RELEASE}")
                    DiagnosticRow("App Standby Bucket", permissions?.standbyBucketLabel ?: "Checking...")
                    DiagnosticRow(
                        "Background Restricted",
                        if (permissions?.isBackgroundRestricted == true) "Yes (Restricted by OEM)" else "No (Allowed)"
                    )
                    DiagnosticRow(
                        "Doze Idle Mode",
                        if (uiState.snapshot?.battery?.isDozeIdle == true) "Active" else "Awake"
                    )
                    if (permissions?.isBackgroundRestricted == true) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open App Info to Lift OEM Restriction")
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Background Persistence", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Restart After Reboot", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Restart service after device boot (subject to Android 14/15 FGS boot rules)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = uiState.settings.autoRestartOnBoot,
                            onCheckedChange = onToggleAutoRestartOnBoot,
                            modifier = Modifier.testTag("auto_boot_switch")
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Memory & Recovery Alerts", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "Log and alert when system memory pressure or boot restrictions affect service",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = uiState.settings.notifyOnProcessExit,
                            onCheckedChange = onToggleNotifyOnExit,
                            modifier = Modifier.testTag("notify_exit_switch")
                        )
                    }
                }
            }
        }

        // Honest Android Limitations Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Platform Scope & Honest Disclosures",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "• No 3rd-party non-root app can override Android's kernel Low Memory Killer (lmkd) or guarantee 100% immunity from background termination.\n" +
                            "• App Saver implements all supported Android APIs: specialUse Foreground Service, WorkManager watchdog recovery, UsageStats transition tracking, battery exemption requests, Quick Settings Tile, and task-preserving resume intents.\n" +
                            "• Unsupported without root/system privileges: locking third-party app OOM_ADJ scores directly or bypassing Android 15 restricted-boot FGS limits silently.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    buttonText: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isGranted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(title, style = MaterialTheme.typography.titleSmall)
                }
                Icon(
                    imageVector = if (isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = if (isGranted) "Granted" else "Action needed",
                    tint = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag(testTag)
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
