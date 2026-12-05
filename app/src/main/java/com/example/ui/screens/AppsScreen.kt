package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ObservedProcessState
import com.example.data.db.ProtectedAppEntity
import com.example.data.telemetry.InstalledAppInfo
import com.example.ui.AppSaverUiState
import com.example.ui.AppsFilter
import com.example.ui.components.AppIconImage
import com.example.ui.components.stateLabel

@Composable
fun AppsScreen(
    uiState: AppSaverUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (AppsFilter) -> Unit,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onToggleAppProtection: (InstalledAppInfo, Boolean) -> Unit,
    onSetPreserveSession: (String, Boolean) -> Unit,
    onProtectAllGames: () -> Unit,
    onSetAllProtected: (Boolean) -> Unit,
    onResumeApp: (String, String) -> Unit,
    onOpenAppBatterySettings: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val protectedByPkg = remember(uiState.protectedApps) {
        uiState.protectedApps.associateBy { it.packageName }
    }

    val filteredApps = remember(
        uiState.installedApps,
        protectedByPkg,
        uiState.searchQuery,
        uiState.appsFilter,
        uiState.showSystemApps
    ) {
        val q = uiState.searchQuery.trim().lowercase()
        uiState.installedApps.filter { app ->
            val entity = protectedByPkg[app.packageName]
            val isProtected = entity?.isProtected == true

            val matchesSystem = uiState.showSystemApps || !app.isSystemApp || app.isGame || isProtected
            val matchesFilter = when (uiState.appsFilter) {
                AppsFilter.ALL -> true
                AppsFilter.GAMES -> app.isGame
                AppsFilter.PROTECTED -> isProtected
            }
            val matchesQuery = q.isEmpty() ||
                app.appName.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)

            matchesSystem && matchesFilter && matchesQuery
        }.sortedWith(
            compareByDescending<InstalledAppInfo> { protectedByPkg[it.packageName]?.isProtected == true }
                .thenByDescending { it.isGame }
                .thenBy { it.appName.lowercase() }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search Free Fire, games, or apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apps_search_input")
            )

            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = uiState.appsFilter == AppsFilter.ALL,
                    onClick = { onFilterChange(AppsFilter.ALL) },
                    label = { Text("All") },
                    modifier = Modifier.testTag("filter_all")
                )
                FilterChip(
                    selected = uiState.appsFilter == AppsFilter.GAMES,
                    onClick = { onFilterChange(AppsFilter.GAMES) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Games") },
                    modifier = Modifier.testTag("filter_games")
                )
                FilterChip(
                    selected = uiState.appsFilter == AppsFilter.PROTECTED,
                    onClick = { onFilterChange(AppsFilter.PROTECTED) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Protected") },
                    modifier = Modifier.testTag("filter_protected")
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onProtectAllGames,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("protect_all_games_btn")
                    ) {
                        Text("Protect Games", style = MaterialTheme.typography.labelMedium)
                    }
                    if (uiState.protectedApps.isNotEmpty()) {
                        val allActive = uiState.protectedApps.all { it.isProtected }
                        TextButton(
                            onClick = { onSetAllProtected(!allActive) },
                            modifier = Modifier.testTag("protect_all_button")
                        ) {
                            Text(if (allActive) "Pause All" else "Protect All")
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "System",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = uiState.showSystemApps,
                        onCheckedChange = onToggleShowSystemApps
                    )
                }
            }
        }

        if (uiState.isLoadingApps) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("Scanning installed apps & games...", style = MaterialTheme.typography.bodyMedium)
            }
        } else if (filteredApps.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "No matching apps found",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Try clearing filters or enabling System apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val entity = protectedByPkg[app.packageName]
                    AppProtectionRow(
                        app = app,
                        entity = entity,
                        onToggleProtection = { enabled -> onToggleAppProtection(app, enabled) },
                        onTogglePreserveSession = { preserve ->
                            onSetPreserveSession(app.packageName, preserve)
                        },
                        onResume = { onResumeApp(app.packageName, app.appName) },
                        onOpenBatteryInfo = { onOpenAppBatterySettings(app.packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppProtectionRow(
    app: InstalledAppInfo,
    entity: ProtectedAppEntity?,
    onToggleProtection: (Boolean) -> Unit,
    onTogglePreserveSession: (Boolean) -> Unit,
    onResume: () -> Unit,
    onOpenBatteryInfo: () -> Unit
) {
    val isProtected = entity?.isProtected == true
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isProtected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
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
                    AppIconImage(
                        packageName = app.packageName,
                        appName = app.appName,
                        size = 44.dp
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
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "GAME",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = isProtected,
                    onCheckedChange = onToggleProtection,
                    modifier = Modifier.testTag("app_toggle_${app.packageName}")
                )
            }

            if (entity != null && isProtected) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stateLabel(entity.lastKnownState),
                        style = MaterialTheme.typography.labelSmall,
                        color = when (entity.lastKnownState) {
                            ObservedProcessState.FOREGROUND -> MaterialTheme.colorScheme.primary
                            ObservedProcessState.BACKGROUND_ALIVE -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                    )
                    TextButton(
                        onClick = { onTogglePreserveSession(!entity.preserveSession) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (entity.preserveSession) "Session Restore: ON" else "Session Restore: OFF",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onOpenBatteryInfo,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = stringResource(R.string.cd_app_battery_settings, app.appName),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Unrestricted Battery", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = onResume,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_resume_app, app.appName),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Resume State", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
