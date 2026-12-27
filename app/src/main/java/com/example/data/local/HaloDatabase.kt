package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PairedDeviceEntity::class,
        TelemetryRecordEntity::class,
        ActivityRecordEntity::class,
        CustomWatchFaceEntity::class,
        SyncLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class HaloDatabase : RoomDatabase() {
    abstract fun haloDao(): HaloDao

    companion object {
        @Volatile
        private var INSTANCE: HaloDatabase? = null

        fun getInstance(context: Context): HaloDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HaloDatabase::class.java,
                    "halo_companion.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
