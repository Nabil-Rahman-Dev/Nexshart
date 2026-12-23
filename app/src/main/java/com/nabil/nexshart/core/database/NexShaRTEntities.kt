package com.nabil.nexshart.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transfers",
    indices = [Index("sessionId"), Index("status"), Index("createdAtMs")]
)
data class TransferEntity(
    @PrimaryKey val transferId: String,
    val sessionId: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val mimeType: String,
    val category: String,
    val direction: String, // "SEND" or "RECEIVE"
    val status: String, // "QUEUED", "ACTIVE", "PAUSED", "COMPLETED", "FAILED", "CANCELLED"
    val peerDeviceId: String,
    val peerDeviceName: String,
    val transport: String, // "WIFI_LAN", "WIFI_DIRECT", "HOTSPOT", "BLE_HANDOFF", "MANUAL_IP"
    val bytesTransferred: Long = 0L,
    val totalChunks: Int = 1,
    val verifiedChunks: Int = 0,
    val chunkSizeBytes: Int = 1024 * 1024,
    val avgSpeedBytesPerSec: Double = 0.0,
    val peakSpeedBytesPerSec: Double = 0.0,
    val sha256Expected: String = "",
    val sha256Actual: String = "",
    val hashVerified: Boolean = false,
    val localUriOrPath: String = "",
    val tempPartPath: String = "",
    val encrypted: Boolean = true,
    val priority: Int = 0,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val completedAtMs: Long? = null,
    val durationMs: Long = 0L
)

@Entity(
    tableName = "transfer_chunks",
    primaryKeys = ["transferId", "chunkIndex"]
)
data class TransferChunkEntity(
    val transferId: String,
    val chunkIndex: Int,
    val offsetBytes: Long,
    val sizeBytes: Int,
    val sha256Hex: String = "",
    val verified: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val deviceId: String,
    val displayName: String,
    val model: String = "",
    val androidVersion: String = "",
    val hostIp: String = "",
    val port: Int = 45889,
    val transport: String = "WIFI_LAN",
    val signalQuality: Int = 0, // 0-100
    val fingerprint: String = "",
    val isTrusted: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "trusted_devices")
data class TrustedDeviceEntity(
    @PrimaryKey val deviceId: String,
    val displayName: String,
    val fingerprint: String,
    val trustLevel: String = "VERIFIED",
    val trustedAtMs: Long = System.currentTimeMillis(),
    val lastConnectedMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "transfer_sessions")
data class TransferSessionEntity(
    @PrimaryKey val sessionId: String,
    val peerDeviceId: String,
    val peerDeviceName: String,
    val transport: String,
    val tlsProtocol: String,
    val fileCount: Int,
    val totalBytes: Long,
    val status: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = System.currentTimeMillis() + 600_000L
)

@Entity(
    tableName = "file_metadata",
    indices = [Index("category"), Index("sha256Hex")]
)
data class FileMetadataEntity(
    @PrimaryKey val uriOrPath: String,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: String,
    val lastModifiedMs: Long,
    val sha256Hex: String = "",
    val isReceived: Boolean = false
)

@Entity(tableName = "transfer_statistics")
data class TransferStatisticsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transferId: String,
    val transport: String,
    val chunkSizeBytes: Int,
    val streamCount: Int,
    val avgSpeedBytesPerSec: Double,
    val peakSpeedBytesPerSec: Double,
    val storageWriteBytesPerSec: Double,
    val estimatedSeconds: Long,
    val actualSeconds: Long,
    val succeeded: Boolean,
    val recordedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val onboardingCompleted: Boolean = false,
    val deviceAlias: String = "",
    val themeMode: String = "dark", // "dark", "light", "system"
    val accentPreset: String = "electric_blue",
    val languageLabel: String = "English",
    val tlsEnabled: Boolean = true,
    val requireReceiverConsent: Boolean = true,
    val privacyMode: Boolean = false,
    val discoveryVisible: Boolean = true,
    val sessionExpiryMinutes: Int = 10,
    val dynamicChunkSizing: Boolean = true,
    val defaultChunkSizeKb: Int = 1024, // 1 MB
    val parallelStreams: Int = 2,
    val thermalProtection: Boolean = true,
    val hapticFeedback: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val listeningPort: Int = 45889,
    val lastStorageBenchmarkBytesPerSec: Double = 0.0,
    val lastNetworkBenchmarkBytesPerSec: Double = 0.0,
    val autoHistoryCleanupDays: Int = 30
)
