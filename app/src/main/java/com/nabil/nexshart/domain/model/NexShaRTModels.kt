package com.nabil.nexshart.domain.model

import android.net.Uri
import java.io.File

enum class FileCategory(val label: String) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    APKS("APKs"),
    ARCHIVES("Archives"),
    CODE("Code"),
    OTHER("Other")
}

enum class TransportMethod(val label: String, val priorityRank: Int) {
    WIFI_LAN("Wi-Fi LAN", 1),
    WIFI_DIRECT("Wi-Fi Direct", 2),
    HOTSPOT("Local Hotspot", 3),
    MANUAL_IP("Manual IP", 4),
    BLE_DISCOVERY("BLE Discovery", 5)
}

enum class EtaConfidence(val label: String) {
    HIGH("High confidence"),
    MEDIUM("Moderate confidence"),
    LOW("Low confidence"),
    UNMEASURED("Unmeasured baseline")
}

data class DiscoveredPeer(
    val deviceId: String,
    val displayName: String,
    val hostIp: String,
    val port: Int,
    val transport: TransportMethod,
    val model: String = "",
    val androidVersion: String = "",
    val signalQuality: Int = 75,
    val fingerprint: String = "",
    val isTrusted: Boolean = false,
    val sessionToken: String = "",
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class SelectedFileItem(
    val id: String,
    val uri: Uri?,
    val file: File?,
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: FileCategory,
    val lastModifiedMs: Long = System.currentTimeMillis(),
    val sha256Hex: String = ""
)

data class DeviceCapabilities(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val availableStorageBytes: Long,
    val totalStorageBytes: Long,
    val availableRamBytes: Long,
    val totalRamBytes: Long,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val thermalStatusLabel: String,
    val thermalSeverity: Int, // 0 normal, 1 light, 2 moderate, 3 severe+
    val wifiStandardLabel: String,
    val wifiFrequencyMhz: Int,
    val wifiLinkSpeedMbps: Int,
    val localIpv4Addresses: List<String>,
    val supportsWifiDirect: Boolean,
    val supportsBle: Boolean,
    val supportsLocalHotspot: Boolean,
    val supportsTls13: Boolean
)

data class SmartEtaEstimate(
    val totalBytes: Long,
    val effectiveBytesPerSec: Double,
    val estimatedSecondsLow: Long,
    val estimatedSecondsHigh: Long,
    val confidence: EtaConfidence,
    val networkBasisLabel: String,
    val storageWriteBytesPerSec: Double,
    val encryptionOverheadPercent: Int,
    val protocolOverheadPercent: Int,
    val verificationOverheadSeconds: Long,
    val isMeasured: Boolean,
    val explanation: String
)

data class ActiveTransferState(
    val transferId: String,
    val fileName: String,
    val direction: String,
    val peerName: String,
    val transport: TransportMethod,
    val totalBytes: Long,
    val bytesTransferred: Long,
    val totalChunks: Int,
    val verifiedChunks: Int,
    val currentSpeedBytesPerSec: Double,
    val avgSpeedBytesPerSec: Double,
    val peakSpeedBytesPerSec: Double,
    val speedHistoryMbps: List<Double>,
    val etaSeconds: Long,
    val status: String, // "CONNECTING", "AWAITING_CONSENT", "ACTIVE", "PAUSED", "VERIFYING", "COMPLETED", "FAILED", "CANCELLED"
    val chunkSizeBytes: Int,
    val streamCount: Int,
    val encrypted: Boolean,
    val tlsProtocol: String,
    val errorMessage: String? = null,
    val sha256Hex: String = "",
    val savedPath: String = "",
    val durationMs: Long = 0L,
    val fileIndex: Int = 1,
    val fileCount: Int = 1
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

data class IncomingConsentRequest(
    val identityChanged: Boolean = false,
    val requestId: String,
    val peerDeviceId: String,
    val peerDeviceName: String,
    val peerFingerprint: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val mimeType: String,
    val sha256Expected: String,
    val encrypted: Boolean,
    val pathSafe: Boolean,
    val responseDeferred: kotlinx.coroutines.CompletableDeferred<Boolean>
)

data class PeerMessage(
    val id: String,
    val peerName: String,
    val text: String,
    val isOutgoing: Boolean,
    val isClipboard: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ApkMetadataInfo(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissionsCount: Int,
    val sizeBytes: Long
)

data class DuplicateGroup(
    val sha256Hex: String,
    val fileSizeBytes: Long,
    val files: List<File>
)
