package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ProtectionEventType {
    PROTECTION_ENABLED,
    PROTECTION_DISABLED,
    MOVED_FOREGROUND,
    MOVED_BACKGROUND,
    GAME_SHIELD_ACTIVE,
    GAME_BACKGROUND_DETECTED,
    PROCESS_EXITED_OR_RECLAIMED,
    SERVICE_STARTED,
    SERVICE_RECOVERED,
    BOOT_RESTART_ATTEMPT,
    BOOT_RESTART_DEFERRED,
    LOW_MEMORY_PRESSURE,
    APP_RESUMED_BY_USER
}

@Entity(tableName = "protection_events")
data class ProtectionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val eventType: ProtectionEventType,
    val details: String,
    val ramFreeMb: Long,
    val batteryPercent: Int,
    val timestamp: Long = System.currentTimeMillis()
)
