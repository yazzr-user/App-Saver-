package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ObservedProcessState {
    FOREGROUND,
    BACKGROUND_ALIVE,
    SESSION_RESTORABLE,
    UNKNOWN
}

@Entity(tableName = "protected_apps")
data class ProtectedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isGame: Boolean,
    val isProtected: Boolean = true,
    val preserveSession: Boolean = true,
    val addedAt: Long = System.currentTimeMillis(),
    val lastSeenForegroundAt: Long? = null,
    val lastMovedToBackgroundAt: Long? = null,
    val lastKnownState: ObservedProcessState = ObservedProcessState.UNKNOWN,
    val protectionCount: Int = 0
)
