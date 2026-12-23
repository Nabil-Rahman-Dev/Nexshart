package com.nabil.nexshart.data.repository

import com.nabil.nexshart.core.database.AppSettingsEntity
import com.nabil.nexshart.core.database.DeviceEntity
import com.nabil.nexshart.core.database.FileMetadataEntity
import com.nabil.nexshart.core.database.NexShaRTDatabase
import com.nabil.nexshart.core.database.TransferChunkEntity
import com.nabil.nexshart.core.database.TransferEntity
import com.nabil.nexshart.core.database.TransferSessionEntity
import com.nabil.nexshart.core.database.TransferStatisticsEntity
import com.nabil.nexshart.core.database.TrustedDeviceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NexShaRTRepository(private val db: NexShaRTDatabase) {

    val transfers: Flow<List<TransferEntity>> = db.transferDao().observeAll()
    val queue: Flow<List<TransferEntity>> = db.transferDao().observeQueue()
    val devices: Flow<List<DeviceEntity>> = db.deviceDao().observeAll()
    val trustedDevices: Flow<List<TrustedDeviceEntity>> = db.trustedDeviceDao().observeAll()
    val sessions: Flow<List<TransferSessionEntity>> = db.transferSessionDao().observeRecent()
    val fileMetadata: Flow<List<FileMetadataEntity>> = db.fileMetadataDao().observeAll()
    val receivedFiles: Flow<List<FileMetadataEntity>> = db.fileMetadataDao().observeReceived()
    val statistics: Flow<List<TransferStatisticsEntity>> = db.transferStatisticsDao().observeAll()
    val settings: Flow<AppSettingsEntity> = db.appSettingsDao().observeSettings()
        .map { it ?: AppSettingsEntity() }

    suspend fun getSettingsOrDefault(): AppSettingsEntity =
        db.appSettingsDao().getSettings() ?: AppSettingsEntity()

    suspend fun saveSettings(settings: AppSettingsEntity) =
        db.appSettingsDao().saveSettings(settings)

    suspend fun saveTransfer(entity: TransferEntity) =
        db.transferDao().upsert(entity)

    suspend fun updateTransferStatus(transferId: String, status: String, error: String? = null) =
        db.transferDao().updateStatus(transferId, status, error)

    suspend fun deleteTransfer(transferId: String) =
        db.transferDao().deleteById(transferId)

    suspend fun clearHistory() {
        db.transferDao().clearCompletedHistory()
        db.transferStatisticsDao().clearAll()
    }

    suspend fun saveChunks(chunks: List<TransferChunkEntity>) =
        db.transferChunkDao().upsertAll(chunks)

    suspend fun getVerifiedChunkIndices(transferId: String): List<Int> =
        db.transferChunkDao().getVerifiedChunkIndices(transferId)

    suspend fun markChunkVerified(transferId: String, chunkIndex: Int, sha256: String) =
        db.transferChunkDao().markVerified(transferId, chunkIndex, sha256)

    suspend fun deleteChunks(transferId: String) =
        db.transferChunkDao().deleteForTransfer(transferId)

    suspend fun trustDevice(device: TrustedDeviceEntity) =
        db.trustedDeviceDao().upsert(device)

    suspend fun getTrustedDevice(deviceId: String): TrustedDeviceEntity? =
        db.trustedDeviceDao().getById(deviceId)

    suspend fun untrustDevice(deviceId: String) =
        db.trustedDeviceDao().deleteById(deviceId)

    suspend fun saveFileMetadata(meta: FileMetadataEntity) =
        db.fileMetadataDao().upsert(meta)

    suspend fun deleteFileMetadata(path: String) =
        db.fileMetadataDao().deleteByPath(path)

    suspend fun recordStatistic(stat: TransferStatisticsEntity) =
        db.transferStatisticsDao().insert(stat)

    suspend fun getHistoricalAvgSpeed(): Double =
        db.transferStatisticsDao().getHistoricalAvgSpeed() ?: 0.0
}
