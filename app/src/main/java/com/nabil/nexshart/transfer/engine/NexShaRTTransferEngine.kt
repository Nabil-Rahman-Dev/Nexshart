package com.nabil.nexshart.transfer.engine

import android.content.Context
import android.os.Build
import com.nabil.nexshart.core.common.DownloadsExporter
import com.nabil.nexshart.core.database.FileMetadataEntity
import com.nabil.nexshart.core.database.TransferChunkEntity
import com.nabil.nexshart.core.database.TransferEntity
import com.nabil.nexshart.core.database.TransferStatisticsEntity
import com.nabil.nexshart.core.intelligence.LocalIntelligence
import com.nabil.nexshart.core.network.DeviceTelemetry
import com.nabil.nexshart.core.security.HashVerifier
import com.nabil.nexshart.core.security.PathValidator
import com.nabil.nexshart.core.security.SessionSecurityManager
import com.nabil.nexshart.core.security.TlsSupport
import com.nabil.nexshart.data.repository.NexShaRTRepository
import com.nabil.nexshart.domain.model.ActiveTransferState
import com.nabil.nexshart.domain.model.DiscoveredPeer
import com.nabil.nexshart.domain.model.IncomingConsentRequest
import com.nabil.nexshart.domain.model.PeerMessage
import com.nabil.nexshart.domain.model.SelectedFileItem
import com.nabil.nexshart.domain.model.TransportMethod
import com.nabil.nexshart.transfer.benchmark.SmartEtaEngine
import com.nabil.nexshart.transfer.protocol.NexShaRTProtocol
import com.nabil.nexshart.transfer.protocol.NexShaRTProtocol.FrameType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil

/**
 * NexShaRT Transfer Engine (NSTE)
 *
 * Real, zero-mock TCP peer-to-peer chunked transfer engine supporting:
 * - Streaming I/O (never loads full files into RAM)
 * - Resumable verified chunks persisted in Room
 * - Per-chunk + full-file SHA-256 verification
 * - Atomic `.nxpart` completion + safe filename sanitization
 * - Receiver consent gating before saving any incoming file
 * - Pause, Resume, and Cancel controls
 * - Real-time sliding-window throughput & sparkline telemetry
 * - Offline peer messaging, clipboard sharing, and live peer benchmarking
 */
class NexShaRTTransferEngine(
    private val context: Context,
    private val repository: NexShaRTRepository,
    private val securityManager: SessionSecurityManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var listenerJob: Job? = null

    private val pauseRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)

    // Only one incoming file session at a time: transfer state and the consent dialog are shared.
    private val receiveLock = Mutex()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _activePort = MutableStateFlow(NexShaRTProtocol.DEFAULT_PORT)
    val activePort: StateFlow<Int> = _activePort.asStateFlow()

    private val _activeTransfer = MutableStateFlow<ActiveTransferState?>(null)
    val activeTransfer: StateFlow<ActiveTransferState?> = _activeTransfer.asStateFlow()

    private val _pendingConsent = MutableStateFlow<IncomingConsentRequest?>(null)
    val pendingConsent: StateFlow<IncomingConsentRequest?> = _pendingConsent.asStateFlow()

    private val _messages = MutableStateFlow<List<PeerMessage>>(emptyList())
    val messages: StateFlow<List<PeerMessage>> = _messages.asStateFlow()

    val receivedDirectory: File
        get() = File(context.filesDir, "NexShaRT_Received").apply { if (!exists()) mkdirs() }

    private val tempDirectory: File
        get() = File(context.cacheDir, "NexShaRT_Temp").apply { if (!exists()) mkdirs() }

    fun startReceiverServer(port: Int = NexShaRTProtocol.DEFAULT_PORT): Result<Int> {
        if (_isListening.value && serverSocket?.isClosed == false && _activePort.value == port) {
            return Result.success(port)
        }
        stopReceiverServer()
        return runCatching {
            val server = ServerSocket().apply {
                reuseAddress = true
                receiveBufferSize = 512 * 1024
                bind(InetSocketAddress(port))
            }
            serverSocket = server
            _activePort.value = server.localPort
            _isListening.value = true

            listenerJob = scope.launch {
                while (isActive && !server.isClosed) {
                    val client = try {
                        server.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch {
                        // A bad or dropped connection must not crash the app or stop the listener.
                        runCatching { handleIncomingConnection(client) }
                    }
                }
                if (serverSocket === server) _isListening.value = false
            }
            server.localPort
        }
    }

    fun stopReceiverServer() {
        _isListening.value = false
        listenerJob?.cancel()
        listenerJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    fun respondToConsent(allow: Boolean) {
        _pendingConsent.value?.responseDeferred?.complete(allow)
        _pendingConsent.value = null
    }

    fun togglePause() {
        val current = _activeTransfer.value ?: return
        if (current.status == "ACTIVE") {
            pauseRequested.set(true)
            _activeTransfer.value = current.copy(status = "PAUSED", currentSpeedBytesPerSec = 0.0)
        } else if (current.status == "PAUSED") {
            pauseRequested.set(false)
            _activeTransfer.value = current.copy(status = "ACTIVE")
        }
    }

    fun cancelActiveTransfer() {
        cancelRequested.set(true)
        pauseRequested.set(false)
        _activeTransfer.value = _activeTransfer.value?.copy(status = "CANCELLED", currentSpeedBytesPerSec = 0.0)
    }

    fun clearActiveTransfer() {
        _activeTransfer.value = null
    }

    /** Drops a previous COMPLETED/FAILED/CANCELLED state so screens do not react to it again. */
    fun clearFinishedTransfer() {
        val status = _activeTransfer.value?.status
        if (status == "COMPLETED" || status == "FAILED" || status == "CANCELLED") {
            _activeTransfer.value = null
        }
    }

    private suspend fun handleIncomingConnection(socket: Socket) {
        socket.use { plain ->
            plain.tcpNoDelay = true
            plain.soTimeout = 30_000
            plain.receiveBufferSize = 512 * 1024
            // Anything that does not speak TLS is dropped here.
            val sock = TlsSupport.wrapServer(securityManager.serverSslContext, plain)
            val batch = BatchConsent()
            val input = DataInputStream(BufferedInputStream(sock.getInputStream(), 64 * 1024))
            val output = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), 64 * 1024))

            val settings = repository.getSettingsOrDefault()
            val helloFrame = NexShaRTProtocol.readFrameOrNull(input) ?: return
            if (helloFrame.type != FrameType.HELLO) return

            val helloParts = NexShaRTProtocol.readText(helloFrame).split("|")
            val peerId = helloParts.getOrNull(0) ?: "unknown"
            val peerName = PathValidator.sanitizeFileName(helloParts.getOrNull(1) ?: "NexShaRT Peer")
            // Taken from the TLS certificate, not from what the sender claims.
            val peerFingerprint = TlsSupport.clientFingerprint(sock)
            val nonce = helloParts.getOrNull(3) ?: ""

            if (nonce.isNotBlank() && !securityManager.verifyAndConsumeNonce(nonce)) {
                NexShaRTProtocol.writeTextFrame(output, FrameType.ERROR, "Replay nonce rejected")
                return
            }

            val myAlias = settings.deviceAlias.ifBlank { Build.MODEL }
            NexShaRTProtocol.writeTextFrame(
                output,
                FrameType.AUTH_RESPONSE,
                "${securityManager.deviceId}|$myAlias|${securityManager.deviceFingerprint}"
            )

            // The sender hashes each file before offering it, which can take minutes for large files.
            sock.soTimeout = PAUSE_TIMEOUT_MS

            while (true) {
                val frame = NexShaRTProtocol.readFrameOrNull(input) ?: break
                when (frame.type) {
                    FrameType.BENCHMARK_PING -> {
                        NexShaRTProtocol.writeFrame(output, FrameType.BENCHMARK_PONG, frame.payload)
                    }
                    FrameType.CLIPBOARD_TEXT -> {
                        val text = NexShaRTProtocol.readText(frame)
                        _messages.value = listOf(
                            PeerMessage(
                                id = UUID.randomUUID().toString(),
                                peerName = peerName,
                                text = text,
                                isOutgoing = false,
                                isClipboard = true
                            )
                        ) + _messages.value.take(49)
                    }
                    FrameType.PEER_MESSAGE -> {
                        val text = NexShaRTProtocol.readText(frame)
                        _messages.value = listOf(
                            PeerMessage(
                                id = UUID.randomUUID().toString(),
                                peerName = peerName,
                                text = text,
                                isOutgoing = false,
                                isClipboard = false
                            )
                        ) + _messages.value.take(49)
                    }
                    FrameType.FILE_OFFER -> {
                        if (!receiveLock.tryLock()) {
                            NexShaRTProtocol.writeTextFrame(output, FrameType.FILE_REJECT, "Receiver is busy with another transfer")
                            break
                        }
                        try {
                            receiveFileSession(
                                input = input,
                                output = output,
                                offerText = NexShaRTProtocol.readText(frame),
                                peerId = peerId,
                                peerName = peerName,
                                peerFingerprint = peerFingerprint,
                                requireConsent = settings.requireReceiverConsent,
                                batch = batch
                            )
                        } finally {
                            receiveLock.unlock()
                        }
                    }
                    else -> break
                }
            }
            // The sender vanished between two files of a batch: do not leave the screen "active".
            if (batch.approvedRemaining > 0 || batch.midBatch) {
                _activeTransfer.value?.takeIf { it.direction == "RECEIVE" && it.status == "ACTIVE" }?.let {
                    _activeTransfer.value = it.copy(status = "FAILED", errorMessage = "Sender disconnected before all files arrived")
                }
            }
        }
    }

    private suspend fun receiveFileSession(
        input: DataInputStream,
        output: DataOutputStream,
        offerText: String,
        peerId: String,
        peerName: String,
        peerFingerprint: String,
        requireConsent: Boolean,
        batch: BatchConsent
    ) {
        val parts = offerText.split("|")
        if (parts.size < 6) {
            NexShaRTProtocol.writeTextFrame(output, FrameType.ERROR, "Malformed file offer")
            return
        }
        val transferId = parts[0]
        val rawFileName = parts[1]
        val fileSize = parts[2].toLongOrNull() ?: 0L
        val chunkSize = (parts[3].toIntOrNull() ?: (1024 * 1024)).coerceIn(64 * 1024, 4 * 1024 * 1024)
        val mimeType = parts[4]
        val expectedSha256 = parts[5]
        val fileIndex = parts.getOrNull(6)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val fileCount = parts.getOrNull(7)?.toIntOrNull()?.coerceAtLeast(fileIndex) ?: fileIndex

        // transferId becomes a file name and fileSize drives disk allocation: both come from the peer.
        if (!TRANSFER_ID_PATTERN.matches(transferId) || fileSize < 0L) {
            NexShaRTProtocol.writeTextFrame(output, FrameType.FILE_REJECT, "Malformed file offer")
            return
        }

        val folder = parts.getOrNull(8).orEmpty()
        val safeName = PathValidator.sanitizeFileName(rawFileName)
        val pathSafe = PathValidator.isSafeFileName(rawFileName)
        val totalChunks = ceil(fileSize.toDouble() / chunkSize.toDouble()).toInt().coerceAtLeast(1)

        // Check available storage
        val caps = DeviceTelemetry.collect(context, securityManager)
        // Android 10+ keeps a second copy in Downloads.
        val copies = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) 2 else 1
        if (fileSize > (caps.availableStorageBytes - (32L * 1024 * 1024)) / copies) {
            NexShaRTProtocol.writeTextFrame(output, FrameType.FILE_REJECT, "Insufficient storage on receiver")
            return
        }

        // Check receiver consent
        if (requireConsent && batch.approvedRemaining > 0) {
            batch.approvedRemaining--
        } else if (requireConsent) {
            val deferred = CompletableDeferred<Boolean>()
            _pendingConsent.value = IncomingConsentRequest(
                requestId = transferId,
                peerDeviceId = peerId,
                peerDeviceName = peerName,
                peerFingerprint = peerFingerprint,
                identityChanged = repository.getTrustedDevice(peerId)?.fingerprint
                    ?.let { it != "UNVERIFIED" && !peerFingerprint.startsWith(it) } ?: false,
                fileName = if (fileCount > fileIndex) "$safeName (+${fileCount - fileIndex} more)" else safeName,
                fileSizeBytes = fileSize,
                mimeType = mimeType,
                sha256Expected = expectedSha256,
                encrypted = true,
                pathSafe = pathSafe,
                responseDeferred = deferred
            )
            val allowed = withTimeoutOrNull(CONSENT_TIMEOUT_MS) { deferred.await() } ?: false
            _pendingConsent.value = null
            if (!allowed) {
                NexShaRTProtocol.writeTextFrame(output, FrameType.FILE_REJECT, "Declined by receiver")
                return
            }
            batch.approvedRemaining = fileCount - fileIndex
        }
        batch.midBatch = fileIndex < fileCount

        pauseRequested.set(false)
        cancelRequested.set(false)

        val tempFile = File(tempDirectory, "${transferId}.nxpart")
        // Recorded chunks are only usable while the matching partial file is still there.
        if (!tempFile.exists() || tempFile.length() != fileSize) repository.deleteChunks(transferId)
        val verifiedSet = repository.getVerifiedChunkIndices(transferId).toMutableSet()
        val speedSamples = mutableListOf<Double>()
        val startMs = System.currentTimeMillis()
        var lastTickMs = startMs
        var bytesSinceTick = 0L
        var bytesReceivedTotal = chunkBytesTotal(verifiedSet, chunkSize, fileSize)
        val resumedBytes = bytesReceivedTotal
        var peakBps = 0.0

        val entity = TransferEntity(
            transferId = transferId,
            sessionId = transferId,
            fileName = safeName,
            fileSizeBytes = fileSize,
            mimeType = mimeType,
            category = LocalIntelligence.categorize(safeName, mimeType).label,
            direction = "RECEIVE",
            status = "ACTIVE",
            peerDeviceId = peerId,
            peerDeviceName = peerName,
            transport = TransportMethod.WIFI_LAN.name,
            bytesTransferred = bytesReceivedTotal.coerceAtMost(fileSize),
            totalChunks = totalChunks,
            verifiedChunks = verifiedSet.size,
            chunkSizeBytes = chunkSize,
            sha256Expected = expectedSha256,
            tempPartPath = tempFile.absolutePath,
            encrypted = true
        )
        repository.saveTransfer(entity)

        _activeTransfer.value = ActiveTransferState(
            transferId = transferId,
            fileName = safeName,
            direction = "RECEIVE",
            peerName = peerName,
            transport = TransportMethod.WIFI_LAN,
            totalBytes = fileSize,
            bytesTransferred = bytesReceivedTotal.coerceAtMost(fileSize),
            totalChunks = totalChunks,
            verifiedChunks = verifiedSet.size,
            currentSpeedBytesPerSec = 0.0,
            avgSpeedBytesPerSec = 0.0,
            peakSpeedBytesPerSec = 0.0,
            speedHistoryMbps = emptyList(),
            etaSeconds = 0L,
            status = "ACTIVE",
            chunkSizeBytes = chunkSize,
            streamCount = 1,
            encrypted = true,
            tlsProtocol = "TLS",
            fileIndex = fileIndex,
            fileCount = fileCount
        )

        // Acknowledge acceptance and send already-verified chunk indices for resume
        NexShaRTProtocol.writeTextFrame(output, FrameType.FILE_ACCEPT, verifiedSet.joinToString(","))

        try {
            var senderFinished = false
            RandomAccessFile(tempFile, "rw").use { raf ->
                if (raf.length() != fileSize) {
                    raf.setLength(fileSize)
                }
                while (true) {
                    val frame = NexShaRTProtocol.readFrameOrNull(input) ?: break
                    when (frame.type) {
                        FrameType.TRANSFER_CANCEL -> {
                            repository.updateTransferStatus(transferId, "CANCELLED", "Cancelled by sender")
                            _activeTransfer.value = _activeTransfer.value?.copy(status = "CANCELLED")
                            return
                        }
                        FrameType.CHUNK_DATA -> {
                            while (pauseRequested.get() && !cancelRequested.get()) {
                                delay(150)
                            }
                            if (cancelRequested.get()) {
                                NexShaRTProtocol.writeTextFrame(output, FrameType.ERROR, "Cancelled by receiver")
                                repository.updateTransferStatus(transferId, "CANCELLED", "Cancelled by receiver")
                                return
                            }
                            val bb = ByteBuffer.wrap(frame.payload)
                            val chunkIndex = bb.int
                            val offset = bb.long
                            val expectedLen = bb.int
                            val hashBytes = ByteArray(64)
                            bb.get(hashBytes)
                            val expectedChunkHash = String(hashBytes, Charsets.UTF_8)
                            if (chunkIndex !in 0 until totalChunks ||
                                offset != chunkIndex.toLong() * chunkSize ||
                                expectedLen < 0 || expectedLen > bb.remaining() ||
                                offset + expectedLen > fileSize
                            ) {
                                throw SecurityException("Invalid chunk bounds")
                            }
                            val data = ByteArray(expectedLen)
                            bb.get(data)

                            val actualChunkHash = HashVerifier.sha256Hex(data)
                            if (!HashVerifier.constantTimeEquals(expectedChunkHash, actualChunkHash)) {
                                NexShaRTProtocol.writeTextFrame(output, FrameType.ERROR, "Chunk $chunkIndex SHA-256 mismatch")
                                throw SecurityException("Chunk $chunkIndex integrity check failed")
                            }

                            raf.seek(offset)
                            raf.write(data)
                            if (verifiedSet.add(chunkIndex)) bytesReceivedTotal += data.size
                            bytesSinceTick += data.size

                            repository.saveChunks(
                                listOf(TransferChunkEntity(transferId, chunkIndex, offset, data.size, actualChunkHash, true))
                            )
                            NexShaRTProtocol.writeTextFrame(output, FrameType.CHUNK_ACK, chunkIndex.toString())

                            val now = System.currentTimeMillis()
                            if (now - lastTickMs >= 250L || verifiedSet.size == totalChunks) {
                                val dt = ((now - lastTickMs) / 1000.0).coerceAtLeast(0.05)
                                val currentBps = bytesSinceTick / dt
                                val elapsedSec = ((now - startMs) / 1000.0).coerceAtLeast(0.05)
                                val avgBps = (bytesReceivedTotal - resumedBytes) / elapsedSec
                                if (currentBps > peakBps) peakBps = currentBps
                                speedSamples.add((currentBps * 8.0) / 1_000_000.0)
                                if (speedSamples.size > 32) speedSamples.removeAt(0)
                                val remaining = (fileSize - bytesReceivedTotal).coerceAtLeast(0L)
                                val eta = if (avgBps > 0) (remaining / avgBps).toLong() else 0L

                                _activeTransfer.value = _activeTransfer.value?.copy(
                                    bytesTransferred = bytesReceivedTotal.coerceAtMost(fileSize),
                                    verifiedChunks = verifiedSet.size,
                                    currentSpeedBytesPerSec = currentBps,
                                    avgSpeedBytesPerSec = avgBps,
                                    peakSpeedBytesPerSec = peakBps,
                                    speedHistoryMbps = speedSamples.toList(),
                                    etaSeconds = eta
                                )
                                bytesSinceTick = 0L
                                lastTickMs = now
                            }
                        }
                        FrameType.FILE_COMPLETE -> {
                            senderFinished = true
                            break
                        }
                        else -> break
                    }
                }
            }

            // A dropped connection keeps the partial file and is not reported as a hash mismatch.
            if (!senderFinished) throw java.io.IOException("Connection lost before the file was complete")

            _activeTransfer.value = _activeTransfer.value?.copy(status = "VERIFYING")
            val finalHash = HashVerifier.sha256File(tempFile)
            val hashMatches = expectedSha256.isBlank() || HashVerifier.constantTimeEquals(expectedSha256, finalHash)
            if (!hashMatches) {
                // Never resume from data that failed verification.
                tempFile.delete()
                repository.deleteChunks(transferId)
                NexShaRTProtocol.writeTextFrame(output, FrameType.HASH_RESULT, "MISMATCH|$finalHash")
                throw SecurityException("Final SHA-256 verification failed")
            }

            // An unsafe or blank folder falls back to the received root.
            val targetDir = PathValidator.resolveSafeChild(receivedDirectory, folder) ?: receivedDirectory
            targetDir.mkdirs()
            val finalFile = PathValidator.uniqueDestinationFile(targetDir, safeName)
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = false)
                tempFile.delete()
            }

            val durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val avgSpeed = fileSize / (durationMs / 1000.0)

            NexShaRTProtocol.writeTextFrame(output, FrameType.HASH_RESULT, "OK|$finalHash")

            repository.saveTransfer(
                entity.copy(
                    status = "COMPLETED",
                    bytesTransferred = fileSize,
                    verifiedChunks = totalChunks,
                    avgSpeedBytesPerSec = avgSpeed,
                    peakSpeedBytesPerSec = peakBps.coerceAtLeast(avgSpeed),
                    sha256Actual = finalHash,
                    hashVerified = true,
                    localUriOrPath = finalFile.absolutePath,
                    tempPartPath = "",
                    completedAtMs = System.currentTimeMillis(),
                    durationMs = durationMs
                )
            )
            repository.saveFileMetadata(
                FileMetadataEntity(
                    uriOrPath = finalFile.absolutePath,
                    displayName = finalFile.name,
                    sizeBytes = finalFile.length(),
                    mimeType = mimeType,
                    category = LocalIntelligence.categorize(finalFile.name, mimeType).label,
                    lastModifiedMs = finalFile.lastModified(),
                    sha256Hex = finalHash,
                    isReceived = true
                )
            )
            repository.recordStatistic(
                TransferStatisticsEntity(
                    transferId = transferId,
                    transport = TransportMethod.WIFI_LAN.name,
                    chunkSizeBytes = chunkSize,
                    streamCount = 1,
                    avgSpeedBytesPerSec = avgSpeed,
                    peakSpeedBytesPerSec = peakBps.coerceAtLeast(avgSpeed),
                    storageWriteBytesPerSec = repository.getSettingsOrDefault().lastStorageBenchmarkBytesPerSec,
                    estimatedSeconds = 0L,
                    actualSeconds = (durationMs / 1000L).coerceAtLeast(1L),
                    succeeded = true
                )
            )
            DownloadsExporter.export(
                context, finalFile, mimeType,
                finalFile.parentFile?.canonicalFile?.toRelativeString(receivedDirectory.canonicalFile).orEmpty()
            )
            _activeTransfer.value = _activeTransfer.value?.copy(
                // Screens move on at COMPLETED, so only the last file of a batch reports it.
                status = if (fileIndex >= fileCount) "COMPLETED" else "ACTIVE",
                bytesTransferred = fileSize,
                verifiedChunks = totalChunks,
                avgSpeedBytesPerSec = avgSpeed,
                peakSpeedBytesPerSec = peakBps.coerceAtLeast(avgSpeed),
                sha256Hex = finalHash,
                savedPath = finalFile.absolutePath,
                durationMs = durationMs
            )
        } catch (e: Exception) {
            repository.updateTransferStatus(transferId, "FAILED", e.message ?: "Receive failed")
            _activeTransfer.value = _activeTransfer.value?.copy(
                status = "FAILED",
                errorMessage = e.message ?: "Receive failed"
            )
        }
    }

    suspend fun sendFiles(
        peer: DiscoveredPeer,
        files: List<SelectedFileItem>,
        transferIdOverride: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (peer.hostIp.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Peer IP address is unavailable. Connect via Wi-Fi LAN, Hotspot, QR, or Manual IP."))
        }
        if (files.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Select at least one file to send."))
        }

        pauseRequested.set(false)
        cancelRequested.set(false)
        val settings = repository.getSettingsOrDefault()
        val caps = DeviceTelemetry.collect(context, securityManager)
        val myAlias = settings.deviceAlias.ifBlank { Build.MODEL }

        runCatching {
            TlsSupport.connect(peer.hostIp, peer.port, peer.fingerprint, 5000, PAUSE_TIMEOUT_MS, securityManager.keyManagers).first.use { sock ->
                val input = DataInputStream(BufferedInputStream(sock.getInputStream(), 64 * 1024))
                val output = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), 64 * 1024))

                val nonce = securityManager.generateNonce()
                NexShaRTProtocol.writeTextFrame(
                    output,
                    FrameType.HELLO,
                    "${securityManager.deviceId}|$myAlias|${securityManager.deviceFingerprint}|$nonce"
                )
                val authResp = NexShaRTProtocol.readFrame(input)
                if (authResp.type != FrameType.AUTH_RESPONSE) {
                    throw SecurityException("Peer rejected handshake: ${NexShaRTProtocol.readText(authResp)}")
                }

                for ((index, item) in files.withIndex()) {
                    sendSingleFile(
                        input = input,
                        output = output,
                        peer = peer,
                        item = item,
                        transferId = transferIdOverride,
                        fileIndex = index + 1,
                        fileCount = files.size,
                        settings = settings,
                        caps = caps
                    )
                    if (cancelRequested.get()) break
                }
            }
        }.onFailure { err ->
            val current = _activeTransfer.value
            if (current != null && current.status != "CANCELLED") {
                _activeTransfer.value = current.copy(
                    status = "FAILED",
                    errorMessage = err.message ?: "Connection failed"
                )
                repository.updateTransferStatus(current.transferId, "FAILED", err.message)
            }
        }
    }

    private suspend fun sendSingleFile(
        input: DataInputStream,
        output: DataOutputStream,
        peer: DiscoveredPeer,
        item: SelectedFileItem,
        transferId: String?,
        fileIndex: Int,
        fileCount: Int,
        settings: com.nabil.nexshart.core.database.AppSettingsEntity,
        caps: com.nabil.nexshart.domain.model.DeviceCapabilities
    ) {
        val chunkSize = SmartEtaEngine.chooseAdaptiveChunkSizeBytes(
            fileSizeBytes = item.sizeBytes,
            availableRamBytes = caps.availableRamBytes,
            thermalSeverity = caps.thermalSeverity,
            dynamicEnabled = settings.dynamicChunkSizing,
            fallbackKb = settings.defaultChunkSizeKb
        )
        val streamCount = SmartEtaEngine.chooseAdaptiveStreamCount(
            requestedStreams = settings.parallelStreams,
            thermalSeverity = caps.thermalSeverity,
            availableRamBytes = caps.availableRamBytes
        )
        val totalChunks = ceil(item.sizeBytes.toDouble() / chunkSize.toDouble()).toInt().coerceAtLeast(1)
        val safeName = PathValidator.sanitizeFileName(item.displayName)

        val expectedHash = item.sha256Hex.ifBlank {
            when {
                item.file != null -> HashVerifier.sha256File(item.file)
                item.uri != null -> HashVerifier.sha256Uri(context.contentResolver, item.uri)
                else -> ""
            }
        }
        // Same file to the same receiver gives the same id, which is what makes resume work.
        @Suppress("NAME_SHADOWING")
        val transferId = transferId ?: HashVerifier.sha256Hex(
            "${securityManager.deviceId}|${peer.fingerprint.ifBlank { peer.deviceId }.take(16)}|$safeName|${item.sizeBytes}|$chunkSize|$expectedHash"
                .toByteArray(Charsets.UTF_8)
        ).take(32)

        _activeTransfer.value = ActiveTransferState(
            transferId = transferId,
            fileName = safeName,
            direction = "SEND",
            peerName = peer.displayName,
            transport = peer.transport,
            totalBytes = item.sizeBytes,
            bytesTransferred = 0L,
            totalChunks = totalChunks,
            verifiedChunks = 0,
            currentSpeedBytesPerSec = 0.0,
            avgSpeedBytesPerSec = 0.0,
            peakSpeedBytesPerSec = 0.0,
            speedHistoryMbps = emptyList(),
            etaSeconds = 0L,
            status = "AWAITING_CONSENT",
            chunkSizeBytes = chunkSize,
            streamCount = streamCount,
            encrypted = true,
            tlsProtocol = "TLS",
            fileIndex = fileIndex,
            fileCount = fileCount
        )

        val offer = "$transferId|$safeName|${item.sizeBytes}|$chunkSize|${item.mimeType}|$expectedHash|$fileIndex|$fileCount|${item.relativePath.substringBeforeLast('/', "").replace('|', '_')}"
        NexShaRTProtocol.writeTextFrame(output, FrameType.FILE_OFFER, offer)

        val response = NexShaRTProtocol.readFrame(input)
        if (response.type != FrameType.FILE_ACCEPT) {
            val reason = NexShaRTProtocol.readText(response)
            throw IllegalStateException(reason.ifBlank { "Receiver declined transfer" })
        }

        val alreadyVerified = NexShaRTProtocol.readText(response)
            .split(",")
            .mapNotNull { it.toIntOrNull() }
            .toSet()

        val entity = TransferEntity(
            transferId = transferId,
            sessionId = transferId,
            fileName = safeName,
            fileSizeBytes = item.sizeBytes,
            mimeType = item.mimeType,
            category = item.category.label,
            direction = "SEND",
            status = "ACTIVE",
            peerDeviceId = peer.deviceId,
            peerDeviceName = peer.displayName,
            transport = peer.transport.name,
            bytesTransferred = 0L,
            totalChunks = totalChunks,
            verifiedChunks = alreadyVerified.size,
            chunkSizeBytes = chunkSize,
            sha256Expected = expectedHash,
            localUriOrPath = item.file?.absolutePath ?: item.uri?.toString() ?: "",
            encrypted = true
        )
        repository.saveTransfer(entity)

        val chunksToSeed = (0 until totalChunks).map { idx ->
            TransferChunkEntity(
                transferId = transferId,
                chunkIndex = idx,
                offsetBytes = idx.toLong() * chunkSize,
                sizeBytes = minOf(chunkSize.toLong(), item.sizeBytes - idx.toLong() * chunkSize).toInt().coerceAtLeast(0),
                verified = idx in alreadyVerified
            )
        }
        repository.saveChunks(chunksToSeed)

        if (!cancelRequested.get()) {
            _activeTransfer.value = _activeTransfer.value?.copy(status = "ACTIVE", verifiedChunks = alreadyVerified.size)
        }

        val startMs = System.currentTimeMillis()
        var lastTickMs = startMs
        var bytesSinceTick = 0L
        var bytesSentTotal = chunkBytesTotal(alreadyVerified, chunkSize, item.sizeBytes)
        val resumedBytes = bytesSentTotal
        var peakBps = 0.0
        val speedSamples = mutableListOf<Double>()
        var verifiedCount = alreadyVerified.size

        val stream = when {
            item.file != null -> FileInputStream(item.file)
            item.uri != null -> context.contentResolver.openInputStream(item.uri)
            else -> null
        } ?: throw IllegalStateException("Cannot open source file: $safeName")

        // Several chunks travel before the first acknowledgement is awaited.
        val window = (PIPELINE_BYTES / chunkSize).coerceIn(2, 16)
        val inFlight = ArrayDeque<Triple<Int, Int, String>>()

        suspend fun awaitAck() {
            val ack = NexShaRTProtocol.readFrame(input)
            if (ack.type != FrameType.CHUNK_ACK) {
                throw IllegalStateException(NexShaRTProtocol.readText(ack))
            }
            val (ackIndex, ackSize, ackHash) = inFlight.removeFirst()
            verifiedCount++
            bytesSentTotal += ackSize
            bytesSinceTick += ackSize
            repository.markChunkVerified(transferId, ackIndex, ackHash)

            val now = System.currentTimeMillis()
            if (now - lastTickMs >= 250L || verifiedCount == totalChunks) {
                val dt = ((now - lastTickMs) / 1000.0).coerceAtLeast(0.05)
                val currentBps = bytesSinceTick / dt
                val elapsedSec = ((now - startMs) / 1000.0).coerceAtLeast(0.05)
                val avgBps = (bytesSentTotal - resumedBytes) / elapsedSec
                if (currentBps > peakBps) peakBps = currentBps
                speedSamples.add((currentBps * 8.0) / 1_000_000.0)
                if (speedSamples.size > 32) speedSamples.removeAt(0)
                val remaining = (item.sizeBytes - bytesSentTotal).coerceAtLeast(0L)
                val eta = if (avgBps > 0) (remaining / avgBps).toLong() else 0L

                _activeTransfer.value = _activeTransfer.value?.copy(
                    bytesTransferred = bytesSentTotal.coerceAtMost(item.sizeBytes),
                    verifiedChunks = verifiedCount,
                    currentSpeedBytesPerSec = currentBps,
                    avgSpeedBytesPerSec = avgBps,
                    peakSpeedBytesPerSec = peakBps,
                    speedHistoryMbps = speedSamples.toList(),
                    etaSeconds = eta
                )
                bytesSinceTick = 0L
                lastTickMs = now
            }
        }

        stream.use { inputStream ->
            val chunkBuffer = ByteArray(chunkSize)
            for (chunkIndex in 0 until totalChunks) {
                while (pauseRequested.get() && !cancelRequested.get()) {
                    delay(150)
                }
                if (cancelRequested.get()) {
                    // Read outstanding replies first, so closing does not discard the cancel message.
                    while (inFlight.isNotEmpty()) awaitAck()
                    NexShaRTProtocol.writeTextFrame(output, FrameType.TRANSFER_CANCEL, transferId)
                    repository.updateTransferStatus(transferId, "CANCELLED", "Cancelled by user")
                    return
                }

                val offset = chunkIndex.toLong() * chunkSize
                val expectedLen = minOf(chunkSize.toLong(), (item.sizeBytes - offset).coerceAtLeast(0L)).toInt()

                if (chunkIndex in alreadyVerified) {
                    var skipped = 0L
                    while (skipped < expectedLen) {
                        val s = inputStream.skip(expectedLen - skipped)
                        if (s <= 0) break
                        skipped += s
                    }
                    continue
                }

                var readTotal = 0
                while (readTotal < expectedLen) {
                    val r = inputStream.read(chunkBuffer, readTotal, expectedLen - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }

                val chunkBytes = if (readTotal == chunkBuffer.size) chunkBuffer else chunkBuffer.copyOf(readTotal)
                val chunkHashBytes = HashVerifier.sha256Hex(chunkBytes).toByteArray(Charsets.UTF_8)
                val headerSize = 4 + 8 + 4 + 64
                val payload = ByteArray(headerSize + chunkBytes.size)
                val bb = ByteBuffer.wrap(payload)
                bb.putInt(chunkIndex)
                bb.putLong(offset)
                bb.putInt(chunkBytes.size)
                bb.put(chunkHashBytes, 0, 64)
                bb.put(chunkBytes)

                NexShaRTProtocol.writeFrame(output, FrameType.CHUNK_DATA, payload)
                inFlight.addLast(Triple(chunkIndex, chunkBytes.size, String(chunkHashBytes, Charsets.UTF_8)))
                if (inFlight.size >= window) awaitAck()
            }
            while (inFlight.isNotEmpty()) awaitAck()
        }

        _activeTransfer.value = _activeTransfer.value?.copy(status = "VERIFYING")
        NexShaRTProtocol.writeTextFrame(output, FrameType.FILE_COMPLETE, expectedHash)
        val resultFrame = NexShaRTProtocol.readFrame(input)
        val resultText = NexShaRTProtocol.readText(resultFrame)
        if (!resultText.startsWith("OK|")) {
            throw SecurityException("Receiver reported hash mismatch: $resultText")
        }

        val durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val avgSpeed = item.sizeBytes / (durationMs / 1000.0)

        repository.saveTransfer(
            entity.copy(
                status = "COMPLETED",
                bytesTransferred = item.sizeBytes,
                verifiedChunks = totalChunks,
                avgSpeedBytesPerSec = avgSpeed,
                peakSpeedBytesPerSec = peakBps.coerceAtLeast(avgSpeed),
                sha256Actual = expectedHash,
                hashVerified = true,
                completedAtMs = System.currentTimeMillis(),
                durationMs = durationMs
            )
        )
        repository.recordStatistic(
            TransferStatisticsEntity(
                transferId = transferId,
                transport = peer.transport.name,
                chunkSizeBytes = chunkSize,
                streamCount = streamCount,
                avgSpeedBytesPerSec = avgSpeed,
                peakSpeedBytesPerSec = peakBps.coerceAtLeast(avgSpeed),
                storageWriteBytesPerSec = settings.lastStorageBenchmarkBytesPerSec,
                estimatedSeconds = 0L,
                actualSeconds = (durationMs / 1000L).coerceAtLeast(1L),
                succeeded = true
            )
        )
        _activeTransfer.value = _activeTransfer.value?.copy(
            status = if (fileIndex >= fileCount) "COMPLETED" else "ACTIVE",
            bytesTransferred = item.sizeBytes,
            verifiedChunks = totalChunks,
            avgSpeedBytesPerSec = avgSpeed,
            peakSpeedBytesPerSec = peakBps.coerceAtLeast(avgSpeed),
            sha256Hex = expectedHash,
            durationMs = durationMs
        )
    }

    suspend fun sendPeerText(peer: DiscoveredPeer, text: String, isClipboard: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(peer.hostIp.isNotBlank()) { "Peer has no reachable IP address" }
                val settings = repository.getSettingsOrDefault()
                val myAlias = settings.deviceAlias.ifBlank { Build.MODEL }
                TlsSupport.connect(peer.hostIp, peer.port, peer.fingerprint, 3000, keyManagers = securityManager.keyManagers).first.use { sock ->
                    val input = DataInputStream(BufferedInputStream(sock.getInputStream()))
                    val output = DataOutputStream(BufferedOutputStream(sock.getOutputStream()))
                    val nonce = securityManager.generateNonce()
                    NexShaRTProtocol.writeTextFrame(
                        output,
                        FrameType.HELLO,
                        "${securityManager.deviceId}|$myAlias|${securityManager.deviceFingerprint}|$nonce"
                    )
                    NexShaRTProtocol.readFrame(input)
                    NexShaRTProtocol.writeTextFrame(
                        output,
                        if (isClipboard) FrameType.CLIPBOARD_TEXT else FrameType.PEER_MESSAGE,
                        text
                    )
                }
                _messages.value = listOf(
                    PeerMessage(
                        id = UUID.randomUUID().toString(),
                        peerName = peer.displayName,
                        text = text,
                        isOutgoing = true,
                        isClipboard = isClipboard
                    )
                ) + _messages.value.take(49)
            }
        }

    /** Consent given for a batch covers the remaining files on the same connection. */
    private class BatchConsent {
        var approvedRemaining = 0
        var midBatch = false
    }

    private fun chunkBytesTotal(chunks: Set<Int>, chunkSize: Int, fileSize: Long): Long =
        chunks.sumOf { (fileSize - it.toLong() * chunkSize).coerceIn(0L, chunkSize.toLong()) }

    private companion object {
        const val PIPELINE_BYTES = 8 * 1024 * 1024
        const val CONSENT_TIMEOUT_MS = 60_000L
        const val PAUSE_TIMEOUT_MS = 30 * 60_000
        val TRANSFER_ID_PATTERN = Regex("[A-Za-z0-9_-]{1,64}")
    }

    /**
     * Measures genuine peer round-trip throughput using 4 MB of echoed NXRT benchmark frames.
     */
    suspend fun runPeerBenchmark(peer: DiscoveredPeer): Result<Double> = withContext(Dispatchers.IO) {
        runCatching {
            require(peer.hostIp.isNotBlank()) { "Connect to a peer with an IP address first" }
            val settings = repository.getSettingsOrDefault()
            val myAlias = settings.deviceAlias.ifBlank { Build.MODEL }
            val payload = ByteArray(256 * 1024)
            val rounds = 8 // 2 MB sent + 2 MB echoed = 4 MB measured
            val startNs: Long
            TlsSupport.connect(peer.hostIp, peer.port, peer.fingerprint, 3000, keyManagers = securityManager.keyManagers).first.use { sock ->
                val input = DataInputStream(BufferedInputStream(sock.getInputStream(), 64 * 1024))
                val output = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), 64 * 1024))
                val nonce = securityManager.generateNonce()
                NexShaRTProtocol.writeTextFrame(
                    output,
                    FrameType.HELLO,
                    "${securityManager.deviceId}|$myAlias|${securityManager.deviceFingerprint}|$nonce"
                )
                NexShaRTProtocol.readFrame(input)
                startNs = System.nanoTime()
                repeat(rounds) {
                    NexShaRTProtocol.writeFrame(output, FrameType.BENCHMARK_PING, payload)
                    NexShaRTProtocol.readFrame(input)
                }
            }
            val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.001)
            val bytesPerSec = (payload.size.toLong() * rounds * 2L) / elapsedSec
            repository.saveSettings(settings.copy(lastNetworkBenchmarkBytesPerSec = bytesPerSec))
            bytesPerSec
        }
    }
}
