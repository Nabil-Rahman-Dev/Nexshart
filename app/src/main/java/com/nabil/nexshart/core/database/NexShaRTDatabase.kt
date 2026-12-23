package com.nabil.nexshart.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TransferEntity::class,
        TransferChunkEntity::class,
        DeviceEntity::class,
        TrustedDeviceEntity::class,
        TransferSessionEntity::class,
        FileMetadataEntity::class,
        TransferStatisticsEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NexShaRTDatabase : RoomDatabase() {
    abstract fun transferDao(): TransferDao
    abstract fun transferChunkDao(): TransferChunkDao
    abstract fun deviceDao(): DeviceDao
    abstract fun trustedDeviceDao(): TrustedDeviceDao
    abstract fun transferSessionDao(): TransferSessionDao
    abstract fun fileMetadataDao(): FileMetadataDao
    abstract fun transferStatisticsDao(): TransferStatisticsDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: NexShaRTDatabase? = null

        fun getInstance(context: Context): NexShaRTDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexShaRTDatabase::class.java,
                    "nexshart_local.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
