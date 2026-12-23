package com.nabil.nexshart.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.designsystem.GlassCard
import com.nabil.nexshart.core.designsystem.GlassPillButton
import com.nabil.nexshart.core.designsystem.GlassStatusBadge
import com.nabil.nexshart.core.designsystem.LocalNexGlassColors
import com.nabil.nexshart.core.designsystem.NexEmptyState
import com.nabil.nexshart.core.designsystem.NexTopBar
import com.nabil.nexshart.core.network.QrCodeEngine
import com.nabil.nexshart.domain.model.DeviceCapabilities
import com.nabil.nexshart.domain.model.DiscoveredPeer
import com.nabil.nexshart.domain.model.PeerMessage
import com.nabil.nexshart.ui.navigation.Routes
import java.util.concurrent.Executors

@Composable
fun NearbyDevicesScreen(
    peers: List<DiscoveredPeer>,
    isScanning: Boolean,
    logs: List<String>,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onSelectPeer: (DiscoveredPeer) -> Unit,
    onManualConnect: (String, String, String) -> Unit,
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val glass = LocalNexGlassColors.current
    val context = LocalContext.current
    var manualIp by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("45889") }
    var showManual by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
            }
        }.toTypedArray()
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onStartScan()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar(
            title = "Nearby Devices",
            subtitle = "LAN mDNS • Wi-Fi Direct • BLE",
            onBack = onBack,
            actions = {
                IconButton(onClick = { onNavigate(Routes.QR_SCANNER) }, modifier = Modifier.testTag("nearby_scan_qr_button")) {
                    Icon(Icons.Rounded.QrCodeScanner, "Scan QR", tint = glass.accentTertiary)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            GlassStatusBadge(
                                label = if (isScanning) "SCANNING OFFLINE" else "SCAN STANDBY",
                                dotColor = if (isScanning) glass.success else glass.textMuted,
                                pulse = isScanning
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${peers.size} peer(s) discovered",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        GlassPillButton(
                            text = if (isScanning) "Stop" else "Scan",
                            icon = Icons.Rounded.Radar,
                            onClick = {
                                if (isScanning) onStopScan() else permLauncher.launch(requiredPermissions)
                            },
                            testTag = "nearby_scan_toggle_button"
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showManual = !showManual }) {
                            Text(if (showManual) "Hide Manual IP" else "Manual IP Connect", color = glass.accentTertiary)
                        }
                        TextButton(onClick = { onNavigate(Routes.QR_SCANNER) }) {
                            Text("Pair with QR", color = glass.accentPrimary)
                        }
                    }
                    if (showManual) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = manualIp,
                                onValueChange = { manualIp = it },
                                label = { Text("IPv4 Address") },
                                placeholder = { Text("192.168.1.42") },
                                singleLine = true,
                                modifier = Modifier.weight(2f)
                            )
                            OutlinedTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it },
                                label = { Text("Port") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        GlassPillButton(
                            text = "Connect via TCP",
                            onClick = { onManualConnect(manualIp, manualPort, "") },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "manual_connect_button"
                        )
                    }
                }
            }

            if (peers.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        NexEmptyState(
                            icon = Icons.Rounded.Devices,
                            title = "No nearby devices yet",
                            message = "Open NexShaRT Receive on the other Android device connected to the same Wi-Fi, hotspot, or scan its QR code.",
                            actionLabel = "Scan QR Code",
                            onAction = { onNavigate(Routes.QR_SCANNER) }
                        )
                    }
                }
            } else {
                items(peers, key = { it.deviceId }) { peer ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (peer.isTrusted) glass.success.copy(alpha = 0.55f) else null,
                        onClick = {
                            onSelectPeer(peer)
                            onNavigate(Routes.DEVICE_PAIRING)
                        }
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(glass.accentPrimary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Wifi, null, tint = glass.accentTertiary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(peer.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (peer.isTrusted) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Rounded.CheckCircle, "Trusted", tint = glass.success, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = "${peer.transport.label} • ${peer.hostIp.ifBlank { "Needs IP / QR" }}:${peer.port}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("${peer.signalQuality}%", style = MaterialTheme.typography.labelMedium, color = glass.accentTertiary)
                        }
                    }
                }
            }

            if (logs.isNotEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("Discovery Diagnostics", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        logs.take(5).forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DevicePairingScreen(
    peer: DiscoveredPeer?,
    myFingerprint: String,
    messages: List<PeerMessage>,
    onTrustPeer: (DiscoveredPeer) -> Unit,
    onUntrustPeer: (String) -> Unit,
    onSendMessage: (String, Boolean) -> Unit,
    onReadClipboard: () -> String,
    onSendFiles: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    var draftMessage by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Device Pairing", peer?.displayName ?: "Peer details", onBack)
        if (peer == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                NexEmptyState(Icons.Rounded.Devices, "No peer selected", "Choose a device from Nearby Devices or scan a QR code.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), elevated = true) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(peer.displayName, style = MaterialTheme.typography.headlineSmall)
                                Text("${peer.transport.label} • ${peer.hostIp}:${peer.port}", style = MaterialTheme.typography.labelMedium, color = glass.accentTertiary)
                            }
                            GlassStatusBadge(
                                label = if (peer.isTrusted) "TRUSTED" else "SESSION",
                                dotColor = if (peer.isTrusted) glass.success else glass.warning
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Peer Identity Fingerprint", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (peer.fingerprint.isNotBlank()) peer.fingerprint.uppercase().take(24).chunked(4).joinToString(" • ") else "Verify via QR scan",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Your Fingerprint", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(myFingerprint, style = MaterialTheme.typography.labelMedium, color = glass.accentTertiary)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                text = if (peer.isTrusted) "Remove Trust" else "Trust Device",
                                icon = Icons.Rounded.Shield,
                                gradient = false,
                                onClick = { if (peer.isTrusted) onUntrustPeer(peer.deviceId) else onTrustPeer(peer) },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPillButton(
                                text = "Send Files",
                                icon = Icons.Rounded.Send,
                                onClick = onSendFiles,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Offline Clipboard Sharing & Direct Messaging
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("Offline Clipboard & Peer Chat", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = draftMessage,
                            onValueChange = { draftMessage = it },
                            label = { Text("Type a message for ${peer.displayName}") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillButton(
                                text = "Share Clipboard",
                                icon = Icons.Rounded.ContentPaste,
                                gradient = false,
                                onClick = {
                                    val clip = onReadClipboard()
                                    if (clip.isNotBlank()) onSendMessage(clip, true)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPillButton(
                                text = "Send Note",
                                icon = Icons.Rounded.Send,
                                onClick = {
                                    onSendMessage(draftMessage, false)
                                    draftMessage = ""
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                items(messages.take(10), key = { it.id }) { msg ->
                    GlassCard(cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                        Text(
                            "${if (msg.isOutgoing) "You" else msg.peerName} • ${if (msg.isClipboard) "Clipboard" else "Note"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentTertiary
                        )
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun QrScannerScreen(
    onPairingDecoded: (String) -> Boolean,
    onReadClipboard: () -> String,
    onPairedSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pastedLink by remember { mutableStateOf("") }
    var handled by remember { mutableStateOf(false) }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }
    val qrImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    val text = bmp?.let { QrCodeEngine.decodeFromBitmap(it) }
                    if (text != null && onPairingDecoded(text)) {
                        onPairedSuccess()
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("QR Pairing Scanner", "Live CameraX • Photo • Pairing Link", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(glass.glassFill)
                        .border(1.5.dp, glass.accentTertiary.copy(alpha = 0.6f), RoundedCornerShape(28.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission) {
                        val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                        DisposableEffect(Unit) {
                            onDispose { cameraExecutor.shutdown() }
                        }
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    runCatching {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val reader = MultiFormatReader()
                                        val analysis = ImageAnalysis.Builder()
                                            .setTargetResolution(Size(640, 480))
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                            .also { useCase ->
                                                useCase.setAnalyzer(cameraExecutor) { image ->
                                                    if (!handled) {
                                                        val plane = image.planes[0]
                                                        val data = ByteArray(plane.buffer.remaining())
                                                        plane.buffer.get(data)
                                                        val source = PlanarYUVLuminanceSource(
                                                            data, plane.rowStride, image.height, 0, 0, image.width, image.height, false
                                                        )
                                                        val bitmap = BinaryBitmap(HybridBinarizer(source))
                                                        runCatching {
                                                            val result = reader.decodeWithState(bitmap).text
                                                            if (result.startsWith("nexshart://")) {
                                                                handled = true
                                                                previewView.post {
                                                                    if (onPairingDecoded(result)) onPairedSuccess()
                                                                    else handled = false
                                                                }
                                                            }
                                                        }
                                                    }
                                                    image.close()
                                                }
                                            }
                                        provider.unbindAll()
                                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(Icons.Rounded.QrCodeScanner, null, tint = glass.accentTertiary, modifier = Modifier.size(54.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("Grant camera access to scan a peer's QR code live.", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(12.dp))
                            GlassPillButton("Enable Camera", { camPermLauncher.launch(Manifest.permission.CAMERA) }, testTag = "qr_enable_camera_button")
                        }
                    }
                }
            }

            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Alternative Pairing Options", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    GlassPillButton(
                        text = "Pick QR Screenshot",
                        icon = Icons.Rounded.PhotoLibrary,
                        gradient = false,
                        onClick = { qrImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pastedLink,
                        onValueChange = { pastedLink = it },
                        label = { Text("Paste nexshart://pair link") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPillButton(
                            text = "Paste",
                            icon = Icons.Rounded.ContentPaste,
                            gradient = false,
                            onClick = { pastedLink = onReadClipboard() },
                            modifier = Modifier.weight(1f)
                        )
                        GlassPillButton(
                            text = "Connect",
                            onClick = { if (onPairingDecoded(pastedLink)) onPairedSuccess() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceInformationScreen(
    caps: DeviceCapabilities,
    fingerprint: String,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Device Intelligence", "Real hardware & network capabilities", onBack, actions = {
            TextButton(onClick = onRefresh) { Text("Refresh", color = glass.accentTertiary) }
        })
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Memory, null, tint = glass.accentTertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Hardware & OS", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Device", "${caps.manufacturer} ${caps.model}")
                    InfoRow("Android", "${caps.androidVersion} (API ${caps.sdkInt})")
                    InfoRow("Available RAM", "${Formatters.formatBytes(caps.availableRamBytes)} / ${Formatters.formatBytes(caps.totalRamBytes)}")
                    InfoRow("Storage Free", "${Formatters.formatBytes(caps.availableStorageBytes)} / ${Formatters.formatBytes(caps.totalStorageBytes)}")
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BatteryChargingFull, null, tint = glass.success)
                        Spacer(Modifier.width(8.dp))
                        Text("Power & Thermal", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Battery", "${caps.batteryPercent}%${if (caps.isCharging) " (Charging)" else ""}")
                    InfoRow("Thermal Status", caps.thermalStatusLabel)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Wifi, null, tint = glass.accentPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Radio & Transport Support", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Wi-Fi Standard", caps.wifiStandardLabel)
                    InfoRow("Link Speed", if (caps.wifiLinkSpeedMbps > 0) "${caps.wifiLinkSpeedMbps} Mbps (${caps.wifiFrequencyMhz} MHz)" else "Not connected")
                    InfoRow("Local IPv4", caps.localIpv4Addresses.joinToString(", ").ifBlank { "Offline" })
                    InfoRow("Wi-Fi Direct", if (caps.supportsWifiDirect) "Supported ✓" else "Not reported")
                    InfoRow("Bluetooth LE", if (caps.supportsBle) "Supported ✓" else "Not reported")
                    InfoRow("Local Hotspot", if (caps.supportsLocalHotspot) "Supported ✓" else "Requires API 26+")
                    InfoRow("TLS 1.3 Provider", if (caps.supportsTls13) "Available ✓" else "TLS 1.2 fallback")
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("NexShaRT Device Fingerprint", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(fingerprint, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
