package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.telemetry.SystemSnapshot
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameBarCard(
    gamingModeEnabled: Boolean,
    protectionEnabled: Boolean,
    activeGame: ProtectedAppEntity?,
    snapshot: SystemSnapshot?,
    onToggleGamingMode: (Boolean) -> Unit,
    onResumeGame: (ProtectedAppEntity) -> Unit,
    onOpenGameBatteryInfo: (ProtectedAppEntity) -> Unit,
    onPickGamesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (gamingModeEnabled) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.outline
        },
        label = "gameBarBorder"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.2.dp, borderColor),
        tonalElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceContainer,
                            if (gamingModeEnabled) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f)
                            }
                        )
                    )
                )
                .padding(16.dp)
        ) {
            // Top Game Bar Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (gamingModeEnabled) {
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = if (gamingModeEnabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "GAME BAR",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (gamingModeEnabled) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPill(
                                text = if (gamingModeEnabled) "SHIELD ON" else "STANDBY",
                                isActive = gamingModeEnabled
                            )
                        }
                        Text(
                            text = if (protectionEnabled) {
                                "Zero-kill mode • Anti-cheat & cache untouched"
                            } else {
                                "Enable protection to keep game sessions tracked"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val cdToggle = stringResource(R.string.cd_game_mode_toggle)
                Switch(
                    checked = gamingModeEnabled,
                    onCheckedChange = onToggleGamingMode,
                    modifier = Modifier
                        .testTag("gaming_mode_toggle")
                        .semantics { contentDescription = cdToggle }
                )
            }

            Spacer(Modifier.height(12.dp))

            // Compact Low-RAM Live HUD Metrics Strip
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HudMetricChip(
                    icon = Icons.Rounded.Memory,
                    label = "RAM FREE",
                    value = snapshot?.let { "${it.ram.availableMb} MB" } ?: "-- MB"
                )
                HudMetricChip(
                    icon = Icons.Rounded.Shield,
                    label = "APP SAVER",
                    value = snapshot?.let {
                        String.format(Locale.US, "%.1f MB", it.ram.appSaverPssMb)
                    } ?: "-- MB"
                )
                HudMetricChip(
                    icon = Icons.Rounded.BatteryChargingFull,
                    label = "BATTERY",
                    value = snapshot?.let {
                        "${it.battery.levelPercent}% • ${String.format(Locale.US, "%.1f", it.battery.temperatureCelsius)}°C"
                    } ?: "--%"
                )
                HudMetricChip(
                    icon = Icons.Rounded.Wifi,
                    label = "NET",
                    value = snapshot?.network?.transportLabel ?: "--"
                )
            }

            Spacer(Modifier.height(12.dp))

            // Active Game Target Bar
            if (activeGame != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            AppIconImage(
                                packageName = activeGame.packageName,
                                appName = activeGame.appName,
                                size = 38.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = activeGame.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stateLabel(activeGame.lastKnownState),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (activeGame.lastKnownState) {
                                        ObservedProcessState.FOREGROUND -> MaterialTheme.colorScheme.primary
                                        ObservedProcessState.BACKGROUND_ALIVE -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onOpenGameBatteryInfo(activeGame) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("game_bar_battery_btn")
                            ) {
                                Text("Battery", style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = { onResumeGame(activeGame) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("game_bar_resume_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_resume_app, activeGame.appName),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Resume", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onPickGamesClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("game_bar_select_games_btn")
                ) {
                    Icon(Icons.Rounded.SportsEsports, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Select Free Fire or Games to Protect")
                }
            }
        }
    }
}

@Composable
fun StatusPill(text: String, isActive: Boolean) {
    val bgColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    if (isActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
fun HudMetricChip(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

fun stateLabel(state: ObservedProcessState): String = when (state) {
    ObservedProcessState.FOREGROUND -> "Process Active • Foreground"
    ObservedProcessState.BACKGROUND_ALIVE -> "Background Alive • Process Preserved"
    ObservedProcessState.SESSION_RESTORABLE -> "Session Restorable • OS Reclaimed RAM"
    ObservedProcessState.UNKNOWN -> "Tracked • Waiting for Transition"
}
