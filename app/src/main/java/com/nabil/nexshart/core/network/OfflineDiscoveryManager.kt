package com.nabil.nexshart.core.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import com.nabil.nexshart.core.security.SessionSecurityManager
import com.nabil.nexshart.domain.model.DiscoveredPeer
import com.nabil.nexshart.domain.model.TransportMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

data class LocalHotspotInfo(
    val ssid: String,
    val passphrase: String,
    val active: Boolean
)

/**
 * Unified offline peer discovery manager combining:
 * - Local Wi-Fi LAN (NSD / mDNS _nexshart._tcp.)
 * - Wi-Fi Direct (WifiP2pManager)
 * - Bluetooth Low Energy (BLE advertiser & scanner)
 * - Local-Only Wi-Fi Hotspot (API 26+)
 * - Manual IP TCP probe
 */
class OfflineDiscoveryManager(
    private val context: Context,
    private val securityManager: SessionSecurityManager
) {
    private val appContext = context.applicationContext
    private val tag = "NexShaRTDiscovery"

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _statusMessages = MutableStateFlow<List<String>>(emptyList())
    val statusMessages: StateFlow<List<String>> = _statusMessages.asStateFlow()

    private val _hotspotInfo = MutableStateFlow<LocalHotspotInfo?>(null)
    val hotspotInfo: StateFlow<LocalHotspotInfo?> = _hotspotInfo.asStateFlow()

    private var nsdManager: NsdManager? = null
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var nsdRegistrationListener: NsdManager.RegistrationListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private var p2pManager: WifiP2pManager? = null
    private var p2pChannel: WifiP2pManager.Channel? = null
    private var p2pReceiver: BroadcastReceiver? = null

    private var bleScanCallback: ScanCallback? = null
    private var bleAdvertiseCallback: AdvertiseCallback? = null
    private var hotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null

    private fun logStatus(message: String) {
        val current = _statusMessages.value.toMutableList()
        current.add(0, message)
        _statusMessages.value = current.take(12)
    }

    private fun upsertPeer(peer: DiscoveredPeer) {
        if (peer.deviceId == securityManager.deviceId) return
        val current = _peers.value.toMutableList()
        val idx = current.indexOfFirst {
            it.deviceId == peer.deviceId || (it.hostIp.isNotBlank() && it.hostIp == peer.hostIp && it.port == peer.port)
        }
        if (idx >= 0) {
            // Adaptive transport preference: keep higher-priority transport if already reachable
            val existing = current[idx]
            val winner = if (peer.transport.priorityRank <= existing.transport.priorityRank || existing.hostIp.isBlank()) {
                peer
            } else {
                existing.copy(lastSeenMs = System.currentTimeMillis(), signalQuality = maxOf(existing.signalQuality, peer.signalQuality))
            }
            current[idx] = winner
        } else {
            current.add(peer)
        }
        _peers.value = current.sortedWith(compareBy<DiscoveredPeer> { !it.isTrusted }.thenBy { it.transport.priorityRank }.thenByDescending { it.signalQuality })
    }

    fun startAllDiscovery(deviceAlias: String, listeningPort: Int, visible: Boolean) {
        _isScanning.value = true
        if (visible) {
            registerNsdService(deviceAlias, listeningPort)
            startBleAdvertising()
        }
        startNsdDiscovery()
        startWifiDirectDiscovery()
        startBleScanning()
    }

    fun stopAllDiscovery() {
        _isScanning.value = false
        stopNsd()
        stopWifiDirect()
        stopBle()
    }

    fun clearPeers() {
        _peers.value = emptyList()
    }

    private fun registerNsdService(deviceAlias: String, port: Int) {
        runCatching {
            val mgr = nsdManager ?: (appContext.getSystemService(Context.NSD_SERVICE) as NsdManager).also {
                nsdManager = it
            }
            val safeAlias = deviceAlias.ifBlank { Build.MODEL }.take(24)
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = "NexShaRT-$safeAlias-${securityManager.deviceId.take(4)}"
                serviceType = SERVICE_TYPE
                setPort(port)
                setAttribute("id", securityManager.deviceId)
                setAttribute("name", safeAlias)
                setAttribute("fp", securityManager.deviceFingerprint.take(16))
                setAttribute("os", Build.VERSION.RELEASE ?: "")
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {
                    logStatus("LAN beacon active: ${info.serviceName}")
                }
                override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                    logStatus("LAN beacon failed (code $errorCode)")
                }
                override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
                override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
            }
            nsdRegistrationListener = listener
            mgr.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            logStatus("LAN beacon unavailable: ${it.message}")
        }
    }

    private fun startNsdDiscovery() {
        runCatching {
            val wm = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (multicastLock == null) {
                multicastLock = wm?.createMulticastLock("nexshart_mdns")?.apply {
                    setReferenceCounted(true)
                }
            }
            multicastLock?.acquire()

            val mgr = nsdManager ?: (appContext.getSystemService(Context.NSD_SERVICE) as NsdManager).also {
                nsdManager = it
            }
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    logStatus("Wi-Fi LAN discovery started")
                }

                override fun onServiceFound(service: NsdServiceInfo) {
                    if (service.serviceType.contains("nexshart")) {
                        runCatching {
                            mgr.resolveService(service, object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                                override fun onServiceResolved(info: NsdServiceInfo) {
                                    val hostIp = info.host?.hostAddress ?: return
                                    val attrs = info.attributes
                                    val id = attrs["id"]?.toString(Charsets.UTF_8) ?: info.serviceName
                                    val name = attrs["name"]?.toString(Charsets.UTF_8) ?: info.serviceName
                                    val fp = attrs["fp"]?.toString(Charsets.UTF_8) ?: ""
                                    val os = attrs["os"]?.toString(Charsets.UTF_8) ?: ""
                                    upsertPeer(
                                        DiscoveredPeer(
                                            deviceId = id,
                                            displayName = name,
                                            hostIp = hostIp,
                                            port = info.port,
                                            transport = TransportMethod.WIFI_LAN,
                                            androidVersion = os,
                                            signalQuality = 90,
                                            fingerprint = fp
                                        )
                                    )
                                }
                            })
                        }
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    logStatus("LAN discovery unavailable (code $errorCode)")
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            }
            nsdDiscoveryListener = listener
            mgr.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            logStatus("LAN discovery error: ${it.message}")
        }
    }

    private fun stopNsd() {
        runCatching { nsdDiscoveryListener?.let { nsdManager?.stopServiceDiscovery(it) } }
        runCatching { nsdRegistrationListener?.let { nsdManager?.unregisterService(it) } }
        runCatching { if (multicastLock?.isHeld == true) multicastLock?.release() }
        nsdDiscoveryListener = null
        nsdRegistrationListener = null
    }

    @SuppressLint("MissingPermission")
    private fun startWifiDirectDiscovery() {
        runCatching {
            val mgr = p2pManager ?: (appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager)?.also {
                p2pManager = it
            } ?: run {
                logStatus("Wi-Fi Direct not supported on this device")
                return
            }
            val channel = p2pChannel ?: mgr.initialize(appContext, appContext.mainLooper, null)?.also {
                p2pChannel = it
            } ?: return

            if (p2pReceiver == null) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (intent?.action == WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION) {
                            runCatching {
                                mgr.requestPeers(channel) { deviceList: WifiP2pDeviceList ->
                                    deviceList.deviceList.forEach { d ->
                                        upsertPeer(
                                            DiscoveredPeer(
                                                deviceId = "p2p_${d.deviceAddress}",
                                                displayName = d.deviceName.ifBlank { "Wi-Fi Direct Peer" },
                                                hostIp = "",
                                                port = 45889,
                                                transport = TransportMethod.WIFI_DIRECT,
                                                signalQuality = 82
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                p2pReceiver = receiver
                val filter = IntentFilter(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    appContext.registerReceiver(receiver, filter)
                }
            }

            mgr.discoverPeers(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    logStatus("Wi-Fi Direct discovery active")
                }
                override fun onFailure(reason: Int) {
                    logStatus("Wi-Fi Direct unavailable (reason $reason)")
                }
            })
        }.onFailure {
            logStatus("Wi-Fi Direct permission required")
        }
    }

    private fun stopWifiDirect() {
        runCatching { p2pReceiver?.let { appContext.unregisterReceiver(it) } }
        p2pReceiver = null
        runCatching {
            val ch = p2pChannel
            if (ch != null) p2pManager?.stopPeerDiscovery(ch, null)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBleAdvertising() {
        runCatching {
            val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
            val adapter = bm.adapter ?: return
            if (!adapter.isEnabled) {
                logStatus("Bluetooth is off (BLE beacon paused)")
                return
            }
            val advertiser = adapter.bluetoothLeAdvertiser ?: return
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setConnectable(false)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                .build()
            val data = AdvertiseData.Builder()
                .addServiceUuid(ParcelUuid(BLE_SERVICE_UUID))
                .setIncludeDeviceName(false)
                .build()
            val cb = object : AdvertiseCallback() {
                override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
                    logStatus("BLE proximity beacon active")
                }
                override fun onStartFailure(errorCode: Int) {
                    logStatus("BLE beacon skipped (code $errorCode)")
                }
            }
            bleAdvertiseCallback = cb
            advertiser.startAdvertising(settings, data, cb)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBleScanning() {
        runCatching {
            val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
            val adapter = bm.adapter ?: return
            if (!adapter.isEnabled) return
            val scanner = adapter.bluetoothLeScanner ?: return
            val filter = ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(BLE_SERVICE_UUID))
                .build()
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val name = result.scanRecord?.deviceName ?: "Nearby NexShaRT (BLE)"
                    val rssiQuality = ((result.rssi + 100) * 1.4).toInt().coerceIn(10, 99)
                    upsertPeer(
                        DiscoveredPeer(
                            deviceId = "ble_${result.device.address}",
                            displayName = name,
                            hostIp = "",
                            port = 45889,
                            transport = TransportMethod.BLE_DISCOVERY,
                            signalQuality = rssiQuality
                        )
                    )
                }
            }
            bleScanCallback = cb
            scanner.startScan(listOf(filter), settings, cb)
            logStatus("BLE scan active")
        }.onFailure {
            Log.d(tag, "BLE scan unavailable: ${it.message}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopBle() {
        runCatching {
            val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
            val adapter = bm.adapter ?: return
            bleScanCallback?.let { adapter.bluetoothLeScanner?.stopScan(it) }
            bleAdvertiseCallback?.let { adapter.bluetoothLeAdvertiser?.stopAdvertising(it) }
        }
        bleScanCallback = null
        bleAdvertiseCallback = null
    }

    @SuppressLint("MissingPermission")
    fun startLocalOnlyHotspot(onResult: (Result<LocalHotspotInfo>) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onResult(Result.failure(UnsupportedOperationException("Local-only hotspot requires Android 8.0+")))
            return
        }
        runCatching {
            val wm = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wm.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                    hotspotReservation = reservation
                    val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        reservation.softApConfiguration.ssid ?: "NexShaRT-Direct"
                    } else {
                        @Suppress("DEPRECATION")
                        reservation.wifiConfiguration?.SSID ?: "NexShaRT-Direct"
                    }
                    val pass = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        reservation.softApConfiguration.passphrase ?: ""
                    } else {
                        @Suppress("DEPRECATION")
                        reservation.wifiConfiguration?.preSharedKey ?: ""
                    }
                    val info = LocalHotspotInfo(ssid, pass, true)
                    _hotspotInfo.value = info
                    logStatus("Local hotspot active: $ssid")
                    onResult(Result.success(info))
                }

                override fun onStopped() {
                    hotspotReservation = null
                    _hotspotInfo.value = null
                    logStatus("Local hotspot stopped")
                }

                override fun onFailed(reason: Int) {
                    hotspotReservation = null
                    onResult(Result.failure(IllegalStateException("Hotspot failed (code $reason). Ensure Wi-Fi is enabled.")))
                }
            }, null)
        }.onFailure {
            onResult(Result.failure(it))
        }
    }

    fun stopLocalOnlyHotspot() {
        runCatching { hotspotReservation?.close() }
        hotspotReservation = null
        _hotspotInfo.value = null
    }

    suspend fun probeManualPeer(ip: String, port: Int, customName: String = ""): Result<DiscoveredPeer> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmedIp = ip.trim()
                require(trimmedIp.isNotBlank()) { "Enter a valid IP address" }
                require(port in 1..65535) { "Port must be between 1 and 65535" }
                val startNs = System.nanoTime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(trimmedIp, port), 2500)
                }
                val rttMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                val signal = (100 - rttMs.toInt() / 2).coerceIn(20, 99)
                val peer = DiscoveredPeer(
                    deviceId = "manual_${trimmedIp}_$port",
                    displayName = customName.ifBlank { "Peer ($trimmedIp)" },
                    hostIp = trimmedIp,
                    port = port,
                    transport = TransportMethod.MANUAL_IP,
                    signalQuality = signal
                )
                upsertPeer(peer)
                logStatus("Manual peer reachable: $trimmedIp:$port (${rttMs}ms)")
                peer
            }
        }

    fun addPairedPeer(peer: DiscoveredPeer) {
        upsertPeer(peer)
    }

    companion object {
        const val SERVICE_TYPE = "_nexshart._tcp."
        val BLE_SERVICE_UUID: UUID = UUID.fromString("0000F9E1-0000-1000-8000-00805F9B34FB")
    }
}
