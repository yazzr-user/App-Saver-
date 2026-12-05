package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSaverDao {

    @Query("SELECT * FROM protected_apps ORDER BY isProtected DESC, isGame DESC, appName ASC")
    fun observeProtectedApps(): Flow<List<ProtectedAppEntity>>

    @Query("SELECT * FROM protected_apps WHERE isProtected = 1")
    suspend fun getActiveProtectedApps(): List<ProtectedAppEntity>

    @Query("SELECT * FROM protected_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getProtectedApp(packageName: String): ProtectedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProtectedApp(app: ProtectedAppEntity)

    @Update
    suspend fun updateProtectedApp(app: ProtectedAppEntity)

    @Query("UPDATE protected_apps SET isProtected = :enabled WHERE packageName = :packageName")
    suspend fun setAppProtected(packageName: String, enabled: Boolean)

    @Query("UPDATE protected_apps SET isProtected = :enabled")
    suspend fun setAllAppsProtected(enabled: Boolean)

    @Query("UPDATE protected_apps SET preserveSession = :preserve WHERE packageName = :packageName")
    suspend fun setPreserveSession(packageName: String, preserve: Boolean)

    @Query("DELETE FROM protected_apps WHERE packageName = :packageName")
    suspend fun removeProtectedApp(packageName: String)

    @Query("SELECT * FROM protection_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 150): Flow<List<ProtectionEventEntity>>

    @Insert
    suspend fun insertEvent(event: ProtectionEventEntity)

    @Query("DELETE FROM protection_events")
    suspend fun clearEvents()

    @Query("DELETE FROM protection_events WHERE id NOT IN (SELECT id FROM protection_events ORDER BY timestamp DESC LIMIT 250)")
    suspend fun trimOldEvents()
}
