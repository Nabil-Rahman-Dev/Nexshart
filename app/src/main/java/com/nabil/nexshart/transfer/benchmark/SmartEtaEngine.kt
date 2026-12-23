package com.nabil.nexshart.transfer.benchmark

import android.content.Context
import com.nabil.nexshart.domain.model.DeviceCapabilities
import com.nabil.nexshart.domain.model.EtaConfidence
import com.nabil.nexshart.domain.model.SmartEtaEstimate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * NexShaRT Smart ETA Engine & real storage write speed benchmarker.
 * Never fabricates throughput — always distinguishes measured vs unmeasured baselines.
 */
object SmartEtaEngine {

    /**
     * Runs a genuine local storage write benchmark using a temporary 16 MB scratch file
     * in cacheDir (always deleted right after measurement).
     */
    suspend fun benchmarkStorageWriteBytesPerSec(
        context: Context,
        testSizeMb: Int = 16
    ): Double = withContext(Dispatchers.IO) {
        val scratch = File(context.cacheDir, "nste_bench_${System.currentTimeMillis()}.tmp")
        val block = ByteArray(256 * 1024)
        SecureRandom().nextBytes(block)
        val totalBlocks = (testSizeMb * 1024 * 1024) / block.size
        var writtenBytes = 0L
        val startNs = System.nanoTime()
        try {
            FileOutputStream(scratch).use { fos ->
                repeat(totalBlocks) {
                    fos.write(block)
                    writtenBytes += block.size
                }
                fos.fd.sync()
            }
            val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.001)
            writtenBytes / elapsedSec
        } finally {
            scratch.delete()
        }
    }

    /**
     * Selects an adaptive chunk size (256 KB – 4 MB) based on file size,
     * available RAM, and thermal throttling status.
     */
    fun chooseAdaptiveChunkSizeBytes(
        fileSizeBytes: Long,
        availableRamBytes: Long,
        thermalSeverity: Int,
        dynamicEnabled: Boolean,
        fallbackKb: Int
    ): Int {
        if (!dynamicEnabled) return (fallbackKb.coerceIn(64, 4096)) * 1024
        val baseBytes = when {
            fileSizeBytes >= 4L * 1024 * 1024 * 1024 -> 4 * 1024 * 1024 // 4 MB
            fileSizeBytes >= 500L * 1024 * 1024 -> 2 * 1024 * 1024       // 2 MB
            fileSizeBytes >= 50L * 1024 * 1024 -> 1024 * 1024            // 1 MB
            fileSizeBytes >= 5L * 1024 * 1024 -> 512 * 1024              // 512 KB
            else -> 256 * 1024                                           // 256 KB
        }
        val ramCap = if (availableRamBytes < 512L * 1024 * 1024) 512 * 1024 else baseBytes
        val thermalCap = if (thermalSeverity >= 2) minOf(ramCap, 512 * 1024) else ramCap
        return thermalCap.coerceIn(256 * 1024, 4 * 1024 * 1024)
    }

    fun chooseAdaptiveStreamCount(
        requestedStreams: Int,
        thermalSeverity: Int,
        availableRamBytes: Long
    ): Int {
        val base = requestedStreams.coerceIn(1, 4)
        return when {
            thermalSeverity >= 3 -> 1
            thermalSeverity >= 2 -> minOf(base, 2)
            availableRamBytes < 400L * 1024 * 1024 -> 1
            else -> base
        }
    }

    /**
     * Estimates transfer time using real measured peer throughput, historical speed,
     * storage write speed, encryption overhead, framing overhead, and SHA-256 verification time.
     * Never derives ETA purely from theoretical Wi-Fi link speed.
     */
    fun estimate(
        totalBytes: Long,
        measuredNetworkBytesPerSec: Double,
        historicalAvgBytesPerSec: Double,
        storageWriteBytesPerSec: Double,
        capabilities: DeviceCapabilities?,
        tlsEnabled: Boolean
    ): SmartEtaEstimate {
        if (totalBytes <= 0L) {
            return SmartEtaEstimate(
                totalBytes = 0L,
                effectiveBytesPerSec = 0.0,
                estimatedSecondsLow = 0L,
                estimatedSecondsHigh = 0L,
                confidence = EtaConfidence.UNMEASURED,
                networkBasisLabel = "No files selected",
                storageWriteBytesPerSec = storageWriteBytesPerSec,
                encryptionOverheadPercent = if (tlsEnabled) 6 else 0,
                protocolOverheadPercent = 3,
                verificationOverheadSeconds = 0L,
                isMeasured = false,
                explanation = "Select files to calculate Smart ETA."
            )
        }

        val (rawNetworkBps, basisLabel, confidence, isMeasured) = when {
            measuredNetworkBytesPerSec > 0.0 -> Quad(
                measuredNetworkBytesPerSec,
                "Measured peer throughput",
                EtaConfidence.HIGH,
                true
            )
            historicalAvgBytesPerSec > 0.0 -> Quad(
                historicalAvgBytesPerSec,
                "Historical NexShaRT average",
                EtaConfidence.MEDIUM,
                true
            )
            else -> {
                // Conservative unmeasured fallback using 25% of current link speed only as a rough guide
                // or 12 MB/s conservative LAN baseline — explicitly marked UNMEASURED!
                val roughBase = if ((capabilities?.wifiLinkSpeedMbps ?: 0) > 0) {
                    ((capabilities!!.wifiLinkSpeedMbps * 1_000_000.0) / 8.0) * 0.28
                } else {
                    12.0 * 1024 * 1024
                }
                Quad(
                    roughBase,
                    "No peer benchmark yet (conservative baseline)",
                    EtaConfidence.UNMEASURED,
                    false
                )
            }
        }

        val storageCap = if (storageWriteBytesPerSec > 0.0) storageWriteBytesPerSec else Double.MAX_VALUE
        val bottleneckBps = minOf(rawNetworkBps, storageCap)

        val encryptionOverheadPct = if (tlsEnabled) 6 else 0
        val protocolOverheadPct = 3
        val thermalPenaltyPct = when (capabilities?.thermalSeverity ?: 0) {
            2 -> 12
            in 3..6 -> 28
            else -> 0
        }
        val effectiveFactor = 1.0 - ((encryptionOverheadPct + protocolOverheadPct + thermalPenaltyPct) / 100.0)
        val effectiveBps = (bottleneckBps * effectiveFactor.coerceAtLeast(0.4)).coerceAtLeast(1024.0)

        // Streaming SHA-256 verification overhead (~350 MB/s on typical modern ARMv8 crypto cores, conservative 180 MB/s)
        val verifySeconds = ceil(totalBytes / (180.0 * 1024 * 1024)).toLong().coerceAtLeast(1L)
        val rawTransferSeconds = totalBytes / effectiveBps

        val variance = when (confidence) {
            EtaConfidence.HIGH -> 0.12
            EtaConfidence.MEDIUM -> 0.28
            EtaConfidence.LOW -> 0.40
            EtaConfidence.UNMEASURED -> 0.55
        }
        val lowSec = (rawTransferSeconds * (1.0 - variance) + verifySeconds * 0.5).roundToLong().coerceAtLeast(1L)
        val highSec = (rawTransferSeconds * (1.0 + variance) + verifySeconds * 1.2).roundToLong().coerceAtLeast(lowSec)

        val explanation = when {
            !isMeasured -> "Run a storage benchmark or connect to a peer for measured throughput. Shown as a wide estimate range."
            storageCap < rawNetworkBps -> "Limited by measured device storage write speed rather than Wi-Fi throughput."
            else -> "Calculated from $basisLabel with TLS ($encryptionOverheadPct%), protocol ($protocolOverheadPct%), and SHA-256 verification."
        }

        return SmartEtaEstimate(
            totalBytes = totalBytes,
            effectiveBytesPerSec = effectiveBps,
            estimatedSecondsLow = lowSec,
            estimatedSecondsHigh = highSec,
            confidence = confidence,
            networkBasisLabel = basisLabel,
            storageWriteBytesPerSec = storageWriteBytesPerSec,
            encryptionOverheadPercent = encryptionOverheadPct,
            protocolOverheadPercent = protocolOverheadPct,
            verificationOverheadSeconds = verifySeconds,
            isMeasured = isMeasured,
            explanation = explanation
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
