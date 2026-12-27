package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HaloDao {
    @Query("SELECT * FROM paired_devices ORDER BY lastConnectedAt DESC")
    fun observePairedDevices(): Flow<List<PairedDeviceEntity>>

    @Query("SELECT * FROM paired_devices WHERE address = :address LIMIT 1")
    suspend fun getPairedDevice(address: String): PairedDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPairedDevice(device: PairedDeviceEntity)

    @Query("DELETE FROM paired_devices WHERE address = :address")
    suspend fun deletePairedDevice(address: String)

    @Query("SELECT * FROM telemetry_records WHERE metricType = :metricType ORDER BY recordedAt DESC LIMIT 200")
    fun observeTelemetryByType(metricType: String): Flow<List<TelemetryRecordEntity>>

    @Query("SELECT * FROM telemetry_records ORDER BY recordedAt DESC LIMIT 100")
    fun observeAllTelemetry(): Flow<List<TelemetryRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTelemetry(record: TelemetryRecordEntity)

    @Query("SELECT * FROM activity_records ORDER BY dateKey DESC, recordedAt DESC LIMIT 60")
    fun observeActivityRecords(): Flow<List<ActivityRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityRecord(record: ActivityRecordEntity)

    @Query("SELECT * FROM custom_watch_faces ORDER BY createdAt DESC")
    fun observeCustomWatchFaces(): Flow<List<CustomWatchFaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomWatchFace(face: CustomWatchFaceEntity)

    @Query("DELETE FROM custom_watch_faces WHERE id = :id")
    suspend fun deleteCustomWatchFace(id: String)

    @Query("SELECT * FROM sync_logs ORDER BY createdAt DESC LIMIT 50")
    fun observeSyncLogs(): Flow<List<SyncLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncLog(log: SyncLogEntity)

    @Query("DELETE FROM telemetry_records")
    suspend fun clearTelemetry()

    @Query("DELETE FROM sync_logs")
    suspend fun clearSyncLogs()
}
