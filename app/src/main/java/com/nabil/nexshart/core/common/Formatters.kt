package com.nabil.nexshart.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe < 1024L) return "$safe B"
        val kb = safe / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        if (gb < 1024.0) return String.format(Locale.US, "%.2f GB", gb)
        val tb = gb / 1024.0
        return String.format(Locale.US, "%.2f TB", tb)
    }

    fun formatSpeedMbps(bytesPerSec: Double): String {
        val mbps = (bytesPerSec.coerceAtLeast(0.0) * 8.0) / 1_000_000.0
        return when {
            mbps >= 1000.0 -> String.format(Locale.US, "%.2f Gbps", mbps / 1000.0)
            mbps >= 10.0 -> String.format(Locale.US, "%.1f Mbps", mbps)
            mbps >= 0.1 -> String.format(Locale.US, "%.2f Mbps", mbps)
            else -> "0.0 Mbps"
        }
    }

    fun formatSpeedMBs(bytesPerSec: Double): String {
        val mbs = bytesPerSec.coerceAtLeast(0.0) / (1024.0 * 1024.0)
        return when {
            mbs >= 1024.0 -> String.format(Locale.US, "%.2f GB/s", mbs / 1024.0)
            mbs >= 10.0 -> String.format(Locale.US, "%.1f MB/s", mbs)
            mbs >= 0.01 -> String.format(Locale.US, "%.2f MB/s", mbs)
            else -> "0.0 MB/s"
        }
    }

    fun formatDuration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0L)
        val hours = s / 3600
        val mins = (s % 3600) / 60
        val secs = s % 60
        return when {
            hours > 0 -> String.format(Locale.US, "%dh %02dm", hours, mins)
            mins > 0 -> String.format(Locale.US, "%dm %02ds", mins, secs)
            else -> "${secs}s"
        }
    }

    fun formatEtaRange(lowSec: Long, highSec: Long): String {
        val low = lowSec.coerceAtLeast(0L)
        val high = highSec.coerceAtLeast(low)
        if (abs(high - low) <= 2L) {
            return formatDuration(low)
        }
        return "${formatDuration(low)} – ${formatDuration(high)}"
    }

    fun formatTimestamp(epochMs: Long): String {
        val sdf = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
        return sdf.format(Date(epochMs))
    }

    fun formatShortHash(hash: String): String {
        if (hash.length <= 16) return hash
        return "${hash.take(8)}…${hash.takeLast(8)}"
    }
}
