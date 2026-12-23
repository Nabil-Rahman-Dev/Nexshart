package com.nabil.nexshart.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfers ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE status IN ('ACTIVE', 'PAUSED', 'QUEUED') ORDER BY priority DESC, createdAtMs ASC")
    fun observeQueue(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE transferId = :transferId LIMIT 1")
    fun observeById(transferId: String): Flow<TransferEntity?>

    @Query("SELECT * FROM transfers WHERE transferId = :transferId LIMIT 1")
    suspend fun getById(transferId: String): TransferEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TransferEntity)

    @Update
    suspend fun update(entity: TransferEntity)

    @Query("UPDATE transfers SET status = :status, errorMessage = :error WHERE transferId = :transferId")
    suspend fun updateStatus(transferId: String, status: String, error: String? = null)

    @Query("DELETE FROM transfers WHERE transferId = :transferId")
    suspend fun deleteById(transferId: String)

    @Query("DELETE FROM transfers WHERE status IN ('COMPLETED', 'CANCELLED', 'FAILED')")
    suspend fun clearCompletedHistory()
}

@Dao
interface TransferChunkDao {
    @Query("SELECT * FROM transfer_chunks WHERE transferId = :transferId ORDER BY chunkIndex ASC")
    fun observeForTransfer(transferId: String): Flow<List<TransferChunkEntity>>

    @Query("SELECT chunkIndex FROM transfer_chunks WHERE transferId = :transferId AND verified = 1")
    suspend fun getVerifiedChunkIndices(transferId: String): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chunks: List<TransferChunkEntity>)

    @Query("UPDATE transfer_chunks SET verified = 1, sha256Hex = :hash, updatedAtMs = :now WHERE transferId = :transferId AND chunkIndex = :chunkIndex")
    suspend fun markVerified(transferId: String, chunkIndex: Int, hash: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM transfer_chunks WHERE transferId = :transferId")
    suspend fun deleteForTransfer(transferId: String)
}

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY lastSeenMs DESC")
    fun observeAll(): Flow<List<DeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: DeviceEntity)

    @Query("DELETE FROM devices WHERE lastSeenMs < :olderThanMs AND isTrusted = 0")
    suspend fun pruneStale(olderThanMs: Long)
}

@Dao
interface TrustedDeviceDao {
    @Query("SELECT * FROM trusted_devices ORDER BY lastConnectedMs DESC")
    fun observeAll(): Flow<List<TrustedDeviceEntity>>

    @Query("SELECT * FROM trusted_devices WHERE deviceId = :deviceId LIMIT 1")
    suspend fun getById(deviceId: String): TrustedDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: TrustedDeviceEntity)

    @Query("DELETE FROM trusted_devices WHERE deviceId = :deviceId")
    suspend fun deleteById(deviceId: String)
}

@Dao
interface TransferSessionDao {
    @Query("SELECT * FROM transfer_sessions ORDER BY createdAtMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<TransferSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: TransferSessionEntity)
}

@Dao
interface FileMetadataDao {
    @Query("SELECT * FROM file_metadata ORDER BY lastModifiedMs DESC")
    fun observeAll(): Flow<List<FileMetadataEntity>>

    @Query("SELECT * FROM file_metadata WHERE isReceived = 1 ORDER BY lastModifiedMs DESC")
    fun observeReceived(): Flow<List<FileMetadataEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FileMetadataEntity)

    @Query("DELETE FROM file_metadata WHERE uriOrPath = :uriOrPath")
    suspend fun deleteByPath(uriOrPath: String)
}

@Dao
interface TransferStatisticsDao {
    @Query("SELECT * FROM transfer_statistics ORDER BY recordedAtMs DESC LIMIT 100")
    fun observeAll(): Flow<List<TransferStatisticsEntity>>

    @Query("SELECT AVG(avgSpeedBytesPerSec) FROM transfer_statistics WHERE succeeded = 1 AND avgSpeedBytesPerSec > 0")
    suspend fun getHistoricalAvgSpeed(): Double?

    @Insert
    suspend fun insert(stat: TransferStatisticsEntity)

    @Query("DELETE FROM transfer_statistics")
    suspend fun clearAll()
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)
}
