package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class AppSaverTypeConverters {
    @TypeConverter
    fun fromObservedState(state: ObservedProcessState): String = state.name

    @TypeConverter
    fun toObservedState(value: String): ObservedProcessState =
        runCatching { ObservedProcessState.valueOf(value) }.getOrDefault(ObservedProcessState.UNKNOWN)

    @TypeConverter
    fun fromEventType(type: ProtectionEventType): String = type.name

    @TypeConverter
    fun toEventType(value: String): ProtectionEventType =
        runCatching { ProtectionEventType.valueOf(value) }
            .getOrDefault(ProtectionEventType.MOVED_BACKGROUND)
}

@Database(
    entities = [ProtectedAppEntity::class, ProtectionEventEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(AppSaverTypeConverters::class)
abstract class AppSaverDatabase : RoomDatabase() {
    abstract fun appSaverDao(): AppSaverDao

    companion object {
        @Volatile
        private var INSTANCE: AppSaverDatabase? = null

        fun getInstance(context: Context): AppSaverDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppSaverDatabase::class.java,
                    "app_saver.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
