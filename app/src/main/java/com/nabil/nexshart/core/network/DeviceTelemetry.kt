package com.nabil.nexshart.core.network

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.nabil.nexshart.core.security.SessionSecurityManager
import com.nabil.nexshart.domain.model.DeviceCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

object DeviceTelemetry {

    fun collect(context: Context, securityManager: SessionSecurityManager): DeviceCapabilities {
        val appContext = context.applicationContext
        val statFs = StatFs(Environment.getDataDirectory().path)
        val availStorage = statFs.availableBytes
        val totalStorage = statFs.totalBytes

        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val (thermalLabel, thermalSeverity) = readThermalStatus(appContext)
        val (wifiStd, freqMhz, linkMbps) = readWifiInfo(appContext)
        val ips = getLocalIpv4Addresses()

        val pm = appContext.packageManager
        val hasWifiDirect = pm.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT)
        val hasBle = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val hasHotspot = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && pm.hasSystemFeature(PackageManager.FEATURE_WIFI)

        return DeviceCapabilities(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            availableStorageBytes = availStorage,
            totalStorageBytes = totalStorage,
            availableRamBytes = memInfo.availMem,
            totalRamBytes = memInfo.totalMem,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            thermalStatusLabel = thermalLabel,
            thermalSeverity = thermalSeverity,
            wifiStandardLabel = wifiStd,
            wifiFrequencyMhz = freqMhz,
            wifiLinkSpeedMbps = linkMbps,
            localIpv4Addresses = ips,
            supportsWifiDirect = hasWifiDirect,
            supportsBle = hasBle,
            supportsLocalHotspot = hasHotspot,
            supportsTls13 = securityManager.supportedTlsProtocol() == "TLSv1.3"
        )
    }

    private fun readThermalStatus(context: Context): Pair<String, Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Not reported (API < 29)" to 0
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Cool (Nominal)" to 0
                PowerManager.THERMAL_STATUS_LIGHT -> "Warm (Light)" to 1
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Throttle" to 2
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe Throttle" to 3
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical Heat" to 4
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency" to 5
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Thermal Shutdown" to 6
                else -> "Unknown" to 0
            }
        } catch (_: Exception) {
            "Unavailable" to 0
        }
    }

    @Suppress("DEPRECATION")
    private fun readWifiInfo(context: Context): Triple<String, Int, Int> {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return Triple("Unavailable", 0, 0)
            val info = wm.connectionInfo ?: return Triple("Disconnected", 0, 0)
            val freq = info.frequency
            val linkSpeed = info.linkSpeed.coerceAtLeast(0)
            val standardLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                when (info.wifiStandard) {
                    ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                    ScanResult.WIFI_STANDARD_11AX -> if (freq >= 5925) "Wi-Fi 6E (6 GHz)" else "Wi-Fi 6 (802.11ax)"
                    ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                    ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                    ScanResult.WIFI_STANDARD_LEGACY -> "Legacy Wi-Fi"
                    else -> if (linkSpeed > 0) "Wi-Fi" else "Offline / Disconnected"
                }
            } else {
                when {
                    freq >= 5000 -> "Wi-Fi 5 GHz"
                    freq >= 2400 -> "Wi-Fi 2.4 GHz"
                    else -> "Disconnected"
                }
            }
            Triple(standardLabel, freq, linkSpeed)
        } catch (_: Exception) {
            Triple("Permission limited", 0, 0)
        }
    }

    fun getLocalIpv4Addresses(): List<String> {
        val result = mutableListOf<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (!result.contains(ip)) {
                            // Prioritize Wi-Fi / Hotspot LAN ranges
                            if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                                result.add(0, ip)
                            } else {
                                result.add(ip)
                            }
                        }
                    }
                }
            }
        }
        return result
    }

    fun primaryLocalIp(): String = getLocalIpv4Addresses().firstOrNull() ?: "127.0.0.1"
}
