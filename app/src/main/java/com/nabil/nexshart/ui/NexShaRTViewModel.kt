package com.nabil.nexshart.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nabil.nexshart.AppContainer
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.database.AppSettingsEntity
import com.nabil.nexshart.core.database.FileMetadataEntity
import com.nabil.nexshart.core.database.TransferEntity
import com.nabil.nexshart.core.database.TransferStatisticsEntity
import com.nabil.nexshart.core.database.TrustedDeviceEntity
import com.nabil.nexshart.core.intelligence.LocalIntelligence
import com.nabil.nexshart.core.network.DeviceTelemetry
import com.nabil.nexshart.core.network.LocalHotspotInfo
import com.nabil.nexshart.core.network.QrCodeEngine
import com.nabil.nexshart.core.network.ReceiverCheck
import com.nabil.nexshart.core.network.SendReadiness
import com.nabil.nexshart.core.security.TlsSupport
import com.nabil.nexshart.core.security.PairingPayload
import com.nabil.nexshart.core.security.PathValidator
import com.nabil.nexshart.domain.model.ActiveTransferState
import com.nabil.nexshart.domain.model.ApkMetadataInfo
import com.nabil.nexshart.domain.model.DeviceCapabilities
import com.nabil.nexshart.domain.model.DiscoveredPeer
import com.nabil.nexshart.domain.model.DuplicateGroup
import com.nabil.nexshart.domain.model.FileCategory
import com.nabil.nexshart.domain.model.IncomingConsentRequest
import com.nabil.nexshart.domain.model.PeerMessage
import com.nabil.nexshart.domain.model.SelectedFileItem
import com.nabil.nexshart.domain.model.SmartEtaEstimate
import com.nabil.nexshart.domain.model.TransportMethod
import com.nabil.nexshart.transfer.benchmark.SmartEtaEngine
import com.nabil.nexshart.transfer.service.NexShaRTTransferService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class NexShaRTViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext
    private val repo = container.repository
    val security = container.securityManager
    private val discovery = container.discoveryManager
    private val engine = container.transferEngine

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvent = _toastEvent.asSharedFlow()

    val settings: StateFlow<AppSettingsEntity> = repo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettingsEntity())

    val transfers: StateFlow<List<TransferEntity>> = repo.transfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val queue: StateFlow<List<TransferEntity>> = repo.queue
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trustedDevices: StateFlow<List<TrustedDeviceEntity>> = repo.trustedDevices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statistics: StateFlow<List<TransferStatisticsEntity>> = repo.statistics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val peers: StateFlow<List<DiscoveredPeer>> = combine(discovery.peers, trustedDevices) { livePeers, trusted ->
        val trustedIds = trusted.associateBy { it.deviceId }
        livePeers.map { peer ->
            val t = trustedIds[peer.deviceId]
            if (t != null) peer.copy(isTrusted = true, fingerprint = t.fingerprint.takeIf { it != "UNVERIFIED" } ?: peer.fingerprint) else peer
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isScanning: StateFlow<Boolean> = discovery.isScanning
    val discoveryLogs: StateFlow<List<String>> = discovery.statusMessages
    val hotspotInfo: StateFlow<LocalHotspotInfo?> = discovery.hotspotInfo

    val isListening: StateFlow<Boolean> = engine.isListening
    val activePort: StateFlow<Int> = engine.activePort
    val activeTransfer: StateFlow<ActiveTransferState?> = engine.activeTransfer
    val pendingConsent: StateFlow<IncomingConsentRequest?> = engine.pendingConsent
    val messages: StateFlow<List<PeerMessage>> = engine.messages

    private val _selectedFiles = MutableStateFlow<List<SelectedFileItem>>(emptyList())
    val selectedFiles: StateFlow<List<SelectedFileItem>> = _selectedFiles.asStateFlow()

    private val _selectedFolderName = MutableStateFlow<String?>(null)
    val selectedFolderName: StateFlow<String?> = _selectedFolderName.asStateFlow()

    private val _selectedPeer = MutableStateFlow<DiscoveredPeer?>(null)
    val selectedPeer: StateFlow<DiscoveredPeer?> = _selectedPeer.asStateFlow()

    private val _groupReceiverIds = MutableStateFlow<Set<String>>(emptySet())
    val groupReceiverIds: StateFlow<Set<String>> = _groupReceiverIds.asStateFlow()

    private val _deviceCaps = MutableStateFlow(DeviceTelemetry.collect(context, security))
    val deviceCaps: StateFlow<DeviceCapabilities> = _deviceCaps.asStateFlow()

    private val _qrPayload = MutableStateFlow<PairingPayload?>(null)
    val qrPayload: StateFlow<PairingPayload?> = _qrPayload.asStateFlow()

    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrBitmap.asStateFlow()

    private val _isBenchmarking = MutableStateFlow(false)
    val isBenchmarking: StateFlow<Boolean> = _isBenchmarking.asStateFlow()

    private val _localFiles = MutableStateFlow<List<File>>(emptyList())
    val localFiles: StateFlow<List<File>> = _localFiles.asStateFlow()

    private val _duplicates = MutableStateFlow<List<DuplicateGroup>>(emptyList())
    val duplicates: StateFlow<List<DuplicateGroup>> = _duplicates.asStateFlow()

    private val _previewFile = MutableStateFlow<File?>(null)
    val previewFile: StateFlow<File?> = _previewFile.asStateFlow()

    private val _previewApkInfo = MutableStateFlow<ApkMetadataInfo?>(null)
    val previewApkInfo: StateFlow<ApkMetadataInfo?> = _previewApkInfo.asStateFlow()

    private val _etaEstimate = MutableStateFlow<SmartEtaEstimate?>(null)
    val etaEstimate: StateFlow<SmartEtaEstimate?> = _etaEstimate.asStateFlow()

    private val _lastNavigationTarget = MutableStateFlow<String?>(null)
    val lastNavigationTarget: StateFlow<String?> = _lastNavigationTarget.asStateFlow()

    init {
        refreshLocalFiles()
        refreshCapabilities()
        recalculateEta()
    }

    fun emitToast(msg: String) {
        _toastEvent.tryEmit(msg)
    }

    fun refreshCapabilities() {
        _deviceCaps.value = DeviceTelemetry.collect(context, security)
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            val s = repo.getSettingsOrDefault()
            repo.saveSettings(s.copy(onboardingCompleted = true))
        }
    }

    fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        viewModelScope.launch {
            val updated = transform(repo.getSettingsOrDefault())
            repo.saveSettings(updated)
            recalculateEta()
        }
    }

    fun startDiscovery() {
        val s = settings.value
        val alias = s.deviceAlias.ifBlank { Build.MODEL }
        discovery.startAllDiscovery(alias, s.listeningPort, s.discoveryVisible)
        emitToast("Scanning local LAN, Wi-Fi Direct & BLE")
    }

    fun stopDiscovery() {
        discovery.stopAllDiscovery()
    }

    fun toggleReceiverServer() {
        if (isListening.value) {
            engine.stopReceiverServer()
            runCatching {
                context.stopService(Intent(context, NexShaRTTransferService::class.java))
            }
            emitToast("Receiver server stopped")
        } else {
            startReceiverAndQr()
        }
    }

    fun startReceiverAndQr() {
        val s = settings.value
        val result = engine.startReceiverServer(s.listeningPort)
        result.onSuccess { port ->
            runCatching {
                val intent = Intent(context, NexShaRTTransferService::class.java)
                ContextCompat.startForegroundService(context, intent)
            }
            refreshQrCode(port)
            refreshCapabilities()
            emitToast("Listening on port $port (offline LAN)")
        }.onFailure { err ->
            emitToast("Could not start server: ${err.message}")
        }
    }

    fun refreshQrCode(portOverride: Int? = null) {
        viewModelScope.launch(Dispatchers.Default) {
            val s = settings.value
            val port = portOverride ?: activePort.value
            val ip = DeviceTelemetry.primaryLocalIp()
            val payload = security.createPairingPayload(
                deviceName = s.deviceAlias.ifBlank { Build.MODEL },
                hostIp = ip,
                port = port,
                ttlMinutes = s.sessionExpiryMinutes,
                tlsEnabled = true
            )
            val bmp = QrCodeEngine.generateQrBitmap(payload.toUriString(), 640)
            _qrPayload.value = payload
            _qrBitmap.value = bmp
        }
    }

    fun startLocalHotspot() {
        discovery.startLocalOnlyHotspot { result ->
            result.onSuccess {
                refreshCapabilities()
                refreshQrCode()
                emitToast("Local hotspot ready: ${it.ssid}")
            }.onFailure {
                emitToast(it.message ?: "Local hotspot unavailable")
            }
        }
    }

    fun stopLocalHotspot() {
        discovery.stopLocalOnlyHotspot()
        emitToast("Local hotspot stopped")
    }

    fun connectManualIp(ip: String, portText: String, alias: String = "") {
        val port = portText.toIntOrNull() ?: 45889
        viewModelScope.launch {
            val res = discovery.probeManualPeer(ip, port, alias)
            res.onSuccess { peer ->
                _selectedPeer.value = peer
                emitToast("Connected to ${peer.displayName} (${peer.hostIp})")
            }.onFailure { err ->
                emitToast("Unreachable: ${err.message}")
            }
        }
    }

    fun handlePairingUri(raw: String): Boolean {
        val payload = PairingPayload.parse(raw) ?: run {
            emitToast("Invalid NexShaRT pairing QR code")
            return false
        }
        if (payload.isExpired) {
            emitToast("Pairing session expired. Refresh QR on receiver.")
            return false
        }
        val peer = DiscoveredPeer(
            deviceId = payload.deviceId,
            displayName = payload.deviceName,
            hostIp = payload.hostIp,
            port = payload.port,
            transport = TransportMethod.WIFI_LAN,
            fingerprint = payload.fingerprint,
            sessionToken = payload.sessionToken,
            signalQuality = 95
        )
        discovery.addPairedPeer(peer)
        _selectedPeer.value = peer
        emitToast("Paired with ${peer.displayName}")
        return true
    }

    fun selectPeer(peer: DiscoveredPeer) {
        _selectedPeer.value = peer
    }

    fun toggleGroupReceiver(deviceId: String) {
        val current = _groupReceiverIds.value.toMutableSet()
        if (!current.add(deviceId)) current.remove(deviceId)
        _groupReceiverIds.value = current
    }

    fun trustPeer(peer: DiscoveredPeer) {
        viewModelScope.launch {
            repo.trustDevice(
                TrustedDeviceEntity(
                    deviceId = peer.deviceId,
                    displayName = peer.displayName,
                    fingerprint = peer.fingerprint.ifBlank { "UNVERIFIED" }
                )
            )
            emitToast("${peer.displayName} added to Trusted Devices")
        }
    }

    fun untrustDevice(deviceId: String) {
        viewModelScope.launch {
            repo.untrustDevice(deviceId)
            emitToast("Removed from Trusted Devices")
        }
    }

    fun respondToConsent(allow: Boolean) {
        if (allow) engine.clearFinishedTransfer()
        engine.respondToConsent(allow)
    }

    fun addSelectedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val resolver = context.contentResolver
            val additions = uris.mapNotNull { uri ->
                runCatching {
                    var name = "shared_file"
                    var size = 0L
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                            if (sizeIdx >= 0) size = c.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                    val mime = resolver.getType(uri) ?: "application/octet-stream"
                    val safeName = PathValidator.sanitizeFileName(name)
                    SelectedFileItem(
                        id = uri.toString(),
                        uri = uri,
                        file = null,
                        displayName = safeName,
                        relativePath = safeName,
                        sizeBytes = size,
                        mimeType = mime,
                        category = LocalIntelligence.categorize(safeName, mime)
                    )
                }.getOrNull()
            }
            val merged = (_selectedFiles.value + additions).distinctBy { it.id }
            _selectedFiles.value = merged
            recalculateEta()
            emitToast("Added ${additions.size} file(s)")
        }
    }

    fun addSelectedFolder(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@launch
            val items = mutableListOf<SelectedFileItem>()
            fun walk(dir: DocumentFile, prefix: String) {
                if (items.size >= 500) return
                for (child in dir.listFiles()) {
                    if (child.isDirectory) {
                        val nextPrefix = if (prefix.isBlank()) (child.name ?: "dir") else "$prefix/${child.name}"
                        walk(child, nextPrefix)
                    } else if (child.isFile) {
                        val name = PathValidator.sanitizeFileName(child.name ?: "file")
                        val mime = child.type ?: "application/octet-stream"
                        val rel = if (prefix.isBlank()) name else "$prefix/$name"
                        items.add(
                            SelectedFileItem(
                                id = child.uri.toString(),
                                uri = child.uri,
                                file = null,
                                displayName = name,
                                relativePath = rel,
                                sizeBytes = child.length().coerceAtLeast(0L),
                                mimeType = mime,
                                category = LocalIntelligence.categorize(name, mime),
                                lastModifiedMs = child.lastModified()
                            )
                        )
                    }
                }
            }
            walk(root, "")
            _selectedFolderName.value = root.name ?: "Selected Folder"
            _selectedFiles.value = (_selectedFiles.value + items).distinctBy { it.id }
            recalculateEta()
            emitToast("Loaded ${items.size} file(s) from ${_selectedFolderName.value}")
        }
    }

    fun addLocalFileToSend(file: File) {
        if (!file.exists() || !file.isFile) return
        val mime = guessMime(file.name)
        val item = SelectedFileItem(
            id = file.absolutePath,
            uri = null,
            file = file,
            displayName = PathValidator.sanitizeFileName(file.name),
            relativePath = PathValidator.sanitizeFileName(file.name),
            sizeBytes = file.length(),
            mimeType = mime,
            category = LocalIntelligence.categorize(file.name, mime),
            lastModifiedMs = file.lastModified()
        )
        _selectedFiles.value = (_selectedFiles.value + item).distinctBy { it.id }
        recalculateEta()
        emitToast("Queued ${file.name}")
    }

    fun removeSelectedFile(id: String) {
        _selectedFiles.value = _selectedFiles.value.filterNot { it.id == id }
        recalculateEta()
    }

    fun clearSelectedFiles() {
        _selectedFiles.value = emptyList()
        _selectedFolderName.value = null
        recalculateEta()
    }

    fun recalculateEta() {
        viewModelScope.launch {
            val total = _selectedFiles.value.sumOf { it.sizeBytes }
            val s = settings.value
            val histAvg = repo.getHistoricalAvgSpeed()
            val estimate = SmartEtaEngine.estimate(
                totalBytes = total,
                measuredNetworkBytesPerSec = s.lastNetworkBenchmarkBytesPerSec,
                historicalAvgBytesPerSec = histAvg,
                storageWriteBytesPerSec = s.lastStorageBenchmarkBytesPerSec,
                capabilities = _deviceCaps.value,
                tlsEnabled = true
            )
            _etaEstimate.value = estimate
        }
    }

    fun runStorageBenchmark() {
        if (_isBenchmarking.value) return
        viewModelScope.launch {
            _isBenchmarking.value = true
            runCatching {
                val bps = SmartEtaEngine.benchmarkStorageWriteBytesPerSec(context, 16)
                val s = repo.getSettingsOrDefault()
                repo.saveSettings(s.copy(lastStorageBenchmarkBytesPerSec = bps))
                recalculateEta()
                emitToast("Storage write speed: ${Formatters.formatSpeedMBs(bps)}")
            }.onFailure {
                emitToast("Benchmark failed: ${it.message}")
            }
            _isBenchmarking.value = false
        }
    }

    fun runPeerBenchmark() {
        val peer = _selectedPeer.value ?: run {
            emitToast("Select a connected peer first")
            return
        }
        if (_isBenchmarking.value) return
        viewModelScope.launch {
            _isBenchmarking.value = true
            val res = engine.runPeerBenchmark(peer)
            res.onSuccess { bps ->
                recalculateEta()
                emitToast("Peer throughput: ${Formatters.formatSpeedMbps(bps)}")
            }.onFailure {
                emitToast("Peer benchmark failed: ${it.message}")
            }
            _isBenchmarking.value = false
        }
    }

    private val _readiness = MutableStateFlow(SendReadiness())
    val readiness: StateFlow<SendReadiness> = _readiness.asStateFlow()
    private var sendStarting = false

    /** Checks network, files and receiver (a real TLS handshake with the receiver). */
    suspend fun checkReadiness(): SendReadiness {
        val peer = _selectedPeer.value
        val network = withContext(Dispatchers.IO) { SendReadiness.hasLocalNetwork() }
        var result = SendReadiness(
            networkReady = network,
            filesReady = _selectedFiles.value.isNotEmpty(),
            receiver = when {
                peer == null -> ReceiverCheck.NOT_SELECTED
                peer.hostIp.isBlank() -> ReceiverCheck.NO_ADDRESS
                else -> ReceiverCheck.CHECKING
            }
        )
        if (peer != null && network && result.receiver == ReceiverCheck.CHECKING) {
            // A trusted device must present the certificate it was trusted with.
            val pinned = trustedDevices.value.firstOrNull { it.deviceId == peer.deviceId }
                ?.fingerprint?.takeIf { it != "UNVERIFIED" } ?: peer.fingerprint
            val probe = withContext(Dispatchers.IO) {
                runCatching {
                    val (socket, seen) = TlsSupport.connect(peer.hostIp, peer.port, pinned, 2500, keyManagers = security.keyManagers)
                    socket.close()
                    seen
                }
            }
            result = probe.fold(
                onSuccess = { seen ->
                    // Remember the certificate for this session so it cannot change before sending.
                    if (_selectedPeer.value?.deviceId == peer.deviceId) {
                        _selectedPeer.value = peer.copy(fingerprint = seen)
                    }
                    result.copy(receiver = ReceiverCheck.REACHABLE, securityCode = seen.uppercase().take(16).chunked(4).joinToString(" "))
                },
                onFailure = {
                    result.copy(receiver = ReceiverCheck.UNREACHABLE, detail = it.message ?: "No response")
                }
            )
        }
        _readiness.value = result
        return result
    }

    private fun isTransferRunning(): Boolean =
        activeTransfer.value?.status in setOf("ACTIVE", "PAUSED", "AWAITING_CONSENT", "VERIFYING")

    fun startSending(onStarted: () -> Unit) {
        if (sendStarting || isTransferRunning()) {
            emitToast("A transfer is already running")
            return
        }
        sendStarting = true
        viewModelScope.launch {
            try {
                val ready = checkReadiness()
                val peer = _selectedPeer.value
                val files = _selectedFiles.value
                if (!ready.canSend || peer == null) {
                    emitToast(ready.nextStep)
                    return@launch
                }
                if (!isListening.value) {
                    runCatching {
                        ContextCompat.startForegroundService(context, Intent(context, NexShaRTTransferService::class.java))
                    }
                }
                engine.clearFinishedTransfer()
                onStarted()
                launch {
                    engine.sendFiles(peer, files).onFailure { emitToast(it.message ?: "Transfer failed") }
                }
            } finally {
                sendStarting = false
            }
        }
    }

    fun startGroupSending(onStarted: () -> Unit) {
        val selectedIds = _groupReceiverIds.value
        val targets = peers.value.filter { it.deviceId in selectedIds && it.hostIp.isNotBlank() }
        val files = _selectedFiles.value
        if (isTransferRunning()) {
            emitToast("A transfer is already running")
            return
        }
        if (!SendReadiness.hasLocalNetwork()) {
            emitToast("Turn on Wi-Fi or hotspot first")
            return
        }
        if (targets.isEmpty()) {
            emitToast("Select at least one reachable receiver")
            return
        }
        if (files.isEmpty()) {
            emitToast("Select files to share with the group")
            return
        }
        engine.clearFinishedTransfer()
        onStarted()
        viewModelScope.launch {
            for (peer in targets) {
                emitToast("Distributing to ${peer.displayName}...")
                engine.sendFiles(peer, files)
            }
        }
    }

    fun togglePause() = engine.togglePause()
    fun cancelTransfer() = engine.cancelActiveTransfer()
    fun clearActiveTransfer() = engine.clearActiveTransfer()

    fun sendPeerMessage(text: String, isClipboard: Boolean) {
        val peer = _selectedPeer.value ?: run {
            emitToast("Select a paired peer first")
            return
        }
        if (text.isBlank()) return
        viewModelScope.launch {
            engine.sendPeerText(peer, text, isClipboard)
                .onSuccess { emitToast(if (isClipboard) "Clipboard sent to ${peer.displayName}" else "Message sent") }
                .onFailure { emitToast("Send failed: ${it.message}") }
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        emitToast("Copied to clipboard")
    }

    fun readFromClipboard(): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        return cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }

    fun refreshLocalFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = engine.receivedDirectory
            val list = dir.walkTopDown().filter { it.isFile }.sortedByDescending { it.lastModified() }.toList()
            _localFiles.value = list
        }
    }

    fun scanDuplicates() {
        viewModelScope.launch {
            val found = LocalIntelligence.findDuplicates(_localFiles.value)
            _duplicates.value = found
            emitToast(if (found.isEmpty()) "No duplicate files found" else "Found ${found.size} duplicate group(s)")
        }
    }

    fun openPreview(file: File) {
        _previewFile.value = file
        _previewApkInfo.value = if (file.extension.lowercase() == "apk") {
            LocalIntelligence.inspectApk(context, file)
        } else null
    }

    fun renameLocalFile(file: File, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val safe = PathValidator.sanitizeFileName(newName)
            val target = PathValidator.uniqueDestinationFile(file.parentFile ?: engine.receivedDirectory, safe)
            if (file.renameTo(target)) {
                repo.deleteFileMetadata(file.absolutePath)
                repo.saveFileMetadata(
                    FileMetadataEntity(
                        uriOrPath = target.absolutePath,
                        displayName = target.name,
                        sizeBytes = target.length(),
                        mimeType = guessMime(target.name),
                        category = LocalIntelligence.categorize(target.name).label,
                        lastModifiedMs = target.lastModified(),
                        isReceived = true
                    )
                )
                refreshLocalFiles()
                emitToast("Renamed to ${target.name}")
            } else {
                emitToast("Rename failed")
            }
        }
    }

    fun deleteLocalFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            if (file.delete()) {
                repo.deleteFileMetadata(file.absolutePath)
                refreshLocalFiles()
                emitToast("Deleted ${file.name}")
            }
        }
    }

    fun compressLocalFiles(files: List<File>, archiveName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val safeName = PathValidator.sanitizeFileName(archiveName.ifBlank { "nexshart_archive" }).let {
                if (it.endsWith(".zip", true)) it else "$it.zip"
            }
            val dest = PathValidator.uniqueDestinationFile(engine.receivedDirectory, safeName)
            LocalIntelligence.compressToZip(files, dest)
                .onSuccess {
                    refreshLocalFiles()
                    emitToast("Created ${it.name}")
                }
                .onFailure {
                    emitToast("Compression failed: ${it.message}")
                }
        }
    }

    fun extractZipFile(zipFile: File) {
        viewModelScope.launch(Dispatchers.IO) {
            val outDir = PathValidator.uniqueDestinationFile(
                engine.receivedDirectory,
                PathValidator.sanitizeFileName(zipFile.nameWithoutExtension)
            )
            LocalIntelligence.extractZipSafely(zipFile, outDir)
                .onSuccess {
                    refreshLocalFiles()
                    emitToast("Extracted ${it.size} file(s) safely")
                }
                .onFailure {
                    emitToast("Extraction blocked: ${it.message}")
                }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            emitToast("Transfer history & analytics cleared")
        }
    }

    fun deleteTransferRecord(transferId: String) {
        val active = activeTransfer.value
        if (active?.transferId == transferId && (active.status == "ACTIVE" || active.status == "PAUSED")) {
            engine.cancelActiveTransfer()
        }
        viewModelScope.launch {
            repo.deleteTransfer(transferId)
        }
    }

    fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "pdf" -> "application/pdf"
        "zip" -> "application/zip"
        "apk" -> "application/vnd.android.package-archive"
        "txt", "md", "log", "json", "xml", "kt", "java" -> "text/plain"
        else -> "application/octet-stream"
    }

    override fun onCleared() {
        discovery.stopAllDiscovery()
        discovery.stopLocalOnlyHotspot()
        super.onCleared()
    }
}
