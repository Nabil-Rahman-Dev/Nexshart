package com.nabil.nexshart.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.database.TransferEntity
import com.nabil.nexshart.core.designsystem.ChunkMatrixBar
import com.nabil.nexshart.core.designsystem.GlassCard
import com.nabil.nexshart.core.designsystem.GlassPillButton
import com.nabil.nexshart.core.designsystem.GlassStatusBadge
import com.nabil.nexshart.core.designsystem.LiquidProgressRing
import com.nabil.nexshart.core.designsystem.LocalNexGlassColors
import com.nabil.nexshart.core.designsystem.MonoMetricLarge
import com.nabil.nexshart.core.designsystem.MonoMetricMedium
import com.nabil.nexshart.core.designsystem.NexEmptyState
import com.nabil.nexshart.core.designsystem.NexTopBar
import com.nabil.nexshart.core.designsystem.SpeedSparklineGraph
import com.nabil.nexshart.core.network.LocalHotspotInfo
import com.nabil.nexshart.core.security.PairingPayload
import com.nabil.nexshart.domain.model.ActiveTransferState
import com.nabil.nexshart.domain.model.PeerMessage
import com.nabil.nexshart.ui.navigation.Routes

@Composable
fun ReceiveScreen(
    isListening: Boolean,
    port: Int,
    qrPayload: PairingPayload?,
    qrBitmap: Bitmap?,
    hotspotInfo: LocalHotspotInfo?,
    messages: List<PeerMessage>,
    onToggleServer: () -> Unit,
    onRefreshQr: () -> Unit,
    onToggleHotspot: () -> Unit,
    onCopyPairingLink: () -> Unit,
    onCopyText: (String) -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar(
            title = "Receive Files",
            subtitle = if (isListening) "Server active on port $port" else "Offline receiver standby",
            onBack = onBack,
            actions = {
                IconButton(onClick = onRefreshQr, modifier = Modifier.testTag("receive_refresh_qr")) {
                    Icon(Icons.Rounded.Refresh, "Refresh QR", tint = glass.accentTertiary)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Receiver Toggle Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isListening) glass.success.copy(alpha = 0.55f) else null
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(if (isListening) "Ready to Receive" else "Server Paused", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Local IP: ${qrPayload?.hostIp ?: "Detecting..."}:$port",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.accentTertiary
                            )
                        }
                        Switch(
                            checked = isListening,
                            onCheckedChange = { onToggleServer() },
                            modifier = Modifier.testTag("receive_server_switch")
                        )
                    }
                }
            }

            // Real ZXing QR Code Display
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Pair by Scanning QR", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "One-time authenticated session token • expires automatically",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White)
                                .border(2.dp, glass.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "NexShaRT Pairing QR Code",
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.QrCode2, null, tint = Color.Black, modifier = Modifier.size(96.dp))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (qrPayload != null) {
                            Text(
                                text = "Fingerprint: ${qrPayload.fingerprint.uppercase().take(16).chunked(4).joinToString(" ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        GlassPillButton(
                            text = "Copy Local Pairing Link",
                            icon = Icons.Rounded.ContentCopy,
                            gradient = false,
                            onClick = onCopyPairingLink,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Local-Only Hotspot Control
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.WifiTethering, null, tint = glass.accentSecondary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Local-Only Hotspot", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = hotspotInfo?.let { "SSID: ${it.ssid} • Pass: ${it.passphrase}" }
                                        ?: "Create an offline hotspot when no Wi-Fi router is nearby",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onToggleHotspot) {
                            Text(if (hotspotInfo?.active == true) "Stop" else "Start", color = glass.accentTertiary)
                        }
                    }
                }
            }

            // Received Clipboard & Messages
            if (messages.isNotEmpty()) {
                item {
                    Text("Local Clipboard & Messages", style = MaterialTheme.typography.titleMedium)
                }
                items(messages.take(6), key = { it.id }) { msg ->
                    GlassCard(cornerRadius = 16.dp, padding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${msg.peerName} • ${if (msg.isClipboard) "Clipboard" else "Message"}", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = { onCopyText(msg.text) }) {
                                Icon(Icons.Rounded.ContentPaste, "Copy text", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveTransferScreen(
    state: ActiveTransferState?,
    onPauseResume: () -> Unit,
    onCancel: () -> Unit,
    onCompleteNavigate: () -> Unit,
    onFailNavigate: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    LaunchedEffect(state?.status) {
        when (state?.status) {
            "COMPLETED" -> onCompleteNavigate()
            "FAILED" -> onFailNavigate()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Active Transfer", state?.peerName ?: "NSTE Engine", onBack)

        if (state == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                NexEmptyState(
                    icon = Icons.Rounded.History,
                    title = "No active transfer",
                    message = "Start sending or receiving files to watch live speed, chunks, and SHA-256 verification.",
                    actionLabel = "Back Home",
                    onAction = onBack
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        GlassStatusBadge(
                            label = "${state.direction} • ${state.fileIndex}/${state.fileCount} • ${state.status} • ${if (state.encrypted) state.tlsProtocol else "Plain LAN"}",
                            dotColor = if (state.status == "PAUSED") glass.warning else glass.accentTertiary,
                            pulse = state.status == "ACTIVE"
                        )
                        Spacer(Modifier.height(16.dp))
                        LiquidProgressRing(
                            progress = state.progress,
                            modifier = Modifier.size(200.dp),
                            strokeWidth = 14.dp,
                            label = "${(state.progress * 100).toInt()}%",
                            sublabel = Formatters.formatSpeedMbps(state.currentSpeedBytesPerSec)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = state.fileName,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.formatBytes(state.bytesTransferred)} of ${Formatters.formatBytes(state.totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live Throughput Sparkline
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Live Throughput", style = MaterialTheme.typography.titleSmall)
                            Text("Peak ${Formatters.formatSpeedMbps(state.peakSpeedBytesPerSec)}", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                        }
                        Spacer(Modifier.height(8.dp))
                        SpeedSparklineGraph(
                            samplesMbps = state.speedHistoryMbps,
                            modifier = Modifier.fillMaxWidth().height(90.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Avg: ${Formatters.formatSpeedMbps(state.avgSpeedBytesPerSec)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("ETA: ${Formatters.formatDuration(state.etaSeconds)}", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                        }
                    }
                }

                // Chunk Verification Matrix
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Chunk Integrity Matrix", style = MaterialTheme.typography.titleSmall)
                            Text("${state.verifiedChunks}/${state.totalChunks} verified", style = MaterialTheme.typography.labelSmall, color = glass.success)
                        }
                        Spacer(Modifier.height(10.dp))
                        ChunkMatrixBar(
                            verifiedCount = state.verifiedChunks,
                            totalCount = state.totalChunks,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Chunk: ${Formatters.formatBytes(state.chunkSizeBytes.toLong())} • Streams: ${state.streamCount} • SHA-256 per chunk",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPillButton(
                    text = if (state.status == "PAUSED") "Resume" else "Pause",
                    icon = if (state.status == "PAUSED") Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    gradient = false,
                    onClick = onPauseResume,
                    modifier = Modifier.weight(1f),
                    testTag = "active_pause_button"
                )
                GlassPillButton(
                    text = "Cancel",
                    icon = Icons.Rounded.Close,
                    gradient = false,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    testTag = "active_cancel_button"
                )
            }
        }
    }
}

@Composable
fun TransferCompletionScreen(
    state: ActiveTransferState?,
    onDone: () -> Unit,
    onOpenFiles: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.CheckCircle, "Completed", tint = glass.success, modifier = Modifier.size(84.dp))
        Spacer(Modifier.height(16.dp))
        Text("Transfer Verified!", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            text = state?.fileName ?: "File transferred successfully",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        if (state != null) {
            GlassCard(Modifier.fillMaxWidth()) {
                CompletionMetric("Size", Formatters.formatBytes(state.totalBytes))
                CompletionMetric("Average Speed", Formatters.formatSpeedMbps(state.avgSpeedBytesPerSec))
                CompletionMetric("Peak Speed", Formatters.formatSpeedMbps(state.peakSpeedBytesPerSec))
                CompletionMetric("Duration", Formatters.formatDuration((state.durationMs / 1000L).coerceAtLeast(1L)))
                CompletionMetric("SHA-256", Formatters.formatShortHash(state.sha256Hex))
                CompletionMetric("Integrity", "VERIFIED ✓")
            }
        }
        Spacer(Modifier.height(24.dp))
        GlassPillButton("Open Received Files", onOpenFiles, Modifier.fillMaxWidth(), gradient = false)
        Spacer(Modifier.height(10.dp))
        GlassPillButton("Done", onDone, Modifier.fillMaxWidth())
    }
}

@Composable
private fun CompletionMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun TransferFailureScreen(
    state: ActiveTransferState?,
    onRetry: () -> Unit,
    onDiagnostics: () -> Unit,
    onHome: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.ErrorOutline, "Failed", tint = glass.danger, modifier = Modifier.size(84.dp))
        Spacer(Modifier.height(16.dp))
        Text("Transfer Interrupted", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        GlassCard(Modifier.fillMaxWidth(), borderColor = glass.danger.copy(alpha = 0.5f)) {
            Text("Reason", style = MaterialTheme.typography.labelSmall, color = glass.danger)
            Spacer(Modifier.height(4.dp))
            Text(state?.errorMessage ?: "Connection closed unexpectedly.", style = MaterialTheme.typography.bodyMedium)
            if (state != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Recovery: ${state.verifiedChunks}/${state.totalChunks} verified chunk(s) preserved in Room for resume.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        GlassPillButton("Retry Transfer", onRetry, Modifier.fillMaxWidth(), Icons.Rounded.Refresh)
        Spacer(Modifier.height(10.dp))
        GlassPillButton("Connection Diagnostics", onDiagnostics, Modifier.fillMaxWidth(), gradient = false)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onHome) {
            Text("Return Home", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun TransferQueueScreen(
    queue: List<TransferEntity>,
    activeTransfer: ActiveTransferState?,
    onOpenActive: () -> Unit,
    onCancelItem: (String) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Transfer Queue", "${queue.size} pending or active", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeTransfer != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), elevated = true, onClick = onOpenActive) {
                        Text("CURRENTLY ACTIVE", style = MaterialTheme.typography.labelSmall, color = LocalNexGlassColors.current.accentTertiary)
                        Text("${activeTransfer.fileName} (${(activeTransfer.progress * 100).toInt()}%)", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (queue.isEmpty() && activeTransfer == null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        NexEmptyState(Icons.Rounded.History, "Queue is clear", "Paused, scheduled, and active transfers appear here.")
                    }
                }
            } else {
                items(queue, key = { it.transferId }) { tx ->
                    GlassCard(cornerRadius = 16.dp, padding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tx.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${tx.status} • ${tx.verifiedChunks}/${tx.totalChunks} chunks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onCancelItem(tx.transferId) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = LocalNexGlassColors.current.danger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransferHistoryScreen(
    transfers: List<TransferEntity>,
    onDeleteRecord: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    var filter by remember { mutableStateOf("ALL") }
    val shown = when (filter) {
        "SEND" -> transfers.filter { it.direction == "SEND" }
        "RECEIVE" -> transfers.filter { it.direction == "RECEIVE" }
        "FAILED" -> transfers.filter { it.status == "FAILED" || it.status == "CANCELLED" }
        else -> transfers
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar(
            title = "Transfer History",
            subtitle = "${transfers.size} local Room record(s)",
            onBack = onBack,
            actions = {
                if (transfers.isNotEmpty()) {
                    IconButton(onClick = onClearAll) {
                        Icon(Icons.Rounded.DeleteOutline, "Clear History", tint = LocalNexGlassColors.current.danger)
                    }
                }
            }
        )
        Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL", "SEND", "RECEIVE", "FAILED").forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (shown.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        NexEmptyState(Icons.Rounded.Security, "No records yet", "Verified transfer logs are stored privately on this device only.")
                    }
                }
            } else {
                items(shown, key = { it.transferId }) { tx ->
                    GlassCard(cornerRadius = 18.dp, padding = PaddingValues(14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tx.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${tx.direction} • ${tx.peerDeviceName} • ${Formatters.formatBytes(tx.fileSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${Formatters.formatTimestamp(tx.createdAtMs)} • ${if (tx.hashVerified) "SHA-256 ✓" else tx.status}", style = MaterialTheme.typography.labelSmall, color = LocalNexGlassColors.current.accentTertiary)
                            }
                            IconButton(onClick = { onDeleteRecord(tx.transferId) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete record", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
