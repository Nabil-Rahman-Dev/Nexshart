package com.nabil.nexshart.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import com.nabil.nexshart.core.network.ReceiverCheck
import com.nabil.nexshart.core.network.SendReadiness
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.database.AppSettingsEntity
import com.nabil.nexshart.core.designsystem.GlassCard
import com.nabil.nexshart.core.designsystem.GlassPillButton
import com.nabil.nexshart.core.designsystem.GlassStatusBadge
import com.nabil.nexshart.core.designsystem.LocalNexGlassColors
import com.nabil.nexshart.core.designsystem.MonoMetricLarge
import com.nabil.nexshart.core.designsystem.MonoMetricMedium
import com.nabil.nexshart.core.designsystem.NexEmptyState
import com.nabil.nexshart.core.designsystem.NexTopBar
import com.nabil.nexshart.domain.model.DiscoveredPeer
import com.nabil.nexshart.domain.model.EtaConfidence
import com.nabil.nexshart.domain.model.FileCategory
import com.nabil.nexshart.domain.model.SelectedFileItem
import com.nabil.nexshart.domain.model.SmartEtaEstimate
import com.nabil.nexshart.ui.navigation.Routes
import com.nabil.nexshart.ui.tr

@Composable
fun SendScreen(
    selectedFiles: List<SelectedFileItem>,
    selectedPeer: DiscoveredPeer?,
    etaEstimate: SmartEtaEstimate?,
    onAddUris: (List<android.net.Uri>) -> Unit,
    onAddFolder: (android.net.Uri) -> Unit,
    onRemoveFile: (String) -> Unit,
    onClearFiles: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    val totalBytes = selectedFiles.sumOf { it.sizeBytes }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> if (uris.isNotEmpty()) onAddUris(uris) }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) onAddUris(uris) }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) onAddFolder(uri) }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar(
            title = "Send Files",
            subtitle = "Zero-permission Photo Picker & SAF",
            onBack = onBack,
            actions = {
                if (selectedFiles.isNotEmpty()) {
                    TextButton(onClick = onClearFiles) {
                        Text("Clear", color = glass.danger)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Source Pickers
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassCard(
                        modifier = Modifier.weight(1f).testTag("pick_media_button"),
                        cornerRadius = 18.dp,
                        onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, null, tint = glass.accentTertiary)
                        Spacer(Modifier.height(6.dp))
                        Text("Photos & Video", style = MaterialTheme.typography.titleSmall)
                    }
                    GlassCard(
                        modifier = Modifier.weight(1f).testTag("pick_docs_button"),
                        cornerRadius = 18.dp,
                        onClick = { docPicker.launch(arrayOf("*/*")) }
                    ) {
                        Icon(Icons.Rounded.InsertDriveFile, null, tint = glass.accentPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("Any Files / APK", style = MaterialTheme.typography.titleSmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassCard(
                        modifier = Modifier.weight(1f).testTag("pick_folder_button"),
                        cornerRadius = 18.dp,
                        onClick = { folderPicker.launch(null) }
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, tint = glass.accentSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text("Select Folder", style = MaterialTheme.typography.titleSmall)
                    }
                    GlassCard(
                        modifier = Modifier.weight(1f).testTag("open_selection_button"),
                        cornerRadius = 18.dp,
                        onClick = { onNavigate(Routes.FILE_SELECTION) }
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = glass.success)
                        Spacer(Modifier.height(6.dp))
                        Text("Queue (${selectedFiles.size})", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            // Target Peer Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().testTag("send_peer_card"),
                    onClick = { onNavigate(Routes.NEARBY_DEVICES) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(glass.accentPrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Devices, null, tint = glass.accentTertiary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = selectedPeer?.displayName ?: "No Receiver Selected",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = selectedPeer?.let { "${it.transport.label} • ${it.hostIp.ifBlank { "Pairing required" }}" }
                                        ?: "Tap to discover nearby devices or scan QR",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onNavigate(Routes.QR_SCANNER) }) {
                            Icon(Icons.Rounded.QrCodeScanner, "Scan QR", tint = glass.accentTertiary)
                        }
                    }
                }
            }

            // Smart ETA preview card
            if (selectedFiles.isNotEmpty() && etaEstimate != null) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = glass.accentTertiary.copy(alpha = 0.45f),
                        onClick = { onNavigate(Routes.SMART_ETA) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("SMART ETA ESTIMATE", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                                Text(
                                    text = Formatters.formatEtaRange(etaEstimate.estimatedSecondsLow, etaEstimate.estimatedSecondsHigh),
                                    style = MonoMetricMedium
                                )
                            }
                            GlassStatusBadge(
                                label = etaEstimate.confidence.label,
                                dotColor = if (etaEstimate.isMeasured) glass.success else glass.warning
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${selectedFiles.size} file(s) • ${Formatters.formatBytes(totalBytes)} • Tap for breakdown",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (selectedFiles.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        NexEmptyState(
                            icon = Icons.Rounded.Send,
                            title = "Queue is empty",
                            message = "Choose photos, videos, APKs, documents, or an entire folder using Android's secure picker."
                        )
                    }
                }
            } else {
                items(selectedFiles.take(10), key = { it.id }) { item ->
                    SelectedFileRow(item = item, onRemove = { onRemoveFile(item.id) })
                }
            }
        }

        // Bottom CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            GlassPillButton(
                text = if (selectedPeer != null) "Review & Prepare Transfer" else "Choose Receiver Device",
                icon = Icons.Rounded.Send,
                enabled = selectedFiles.isNotEmpty() || selectedPeer == null,
                onClick = {
                    if (selectedPeer != null) onNavigate(Routes.TRANSFER_PREP)
                    else onNavigate(Routes.NEARBY_DEVICES)
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "send_prepare_button"
            )
        }
    }
}

@Composable
private fun SelectedFileRow(item: SelectedFileItem, onRemove: () -> Unit) {
    val glass = LocalNexGlassColors.current
    GlassCard(cornerRadius = 16.dp, padding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(glass.accentPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.InsertDriveFile, null, tint = glass.accentTertiary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${item.category.label} • ${Formatters.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, "Remove ${item.displayName}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FileSelectionScreen(
    selectedFiles: List<SelectedFileItem>,
    onAddUris: (List<android.net.Uri>) -> Unit,
    onRemoveFile: (String) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    var activeCat by remember { mutableStateOf<FileCategory?>(null) }
    val filtered = if (activeCat == null) selectedFiles else selectedFiles.filter { it.category == activeCat }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) onAddUris(it) }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("File Selection", "${selectedFiles.size} selected • ${Formatters.formatBytes(selectedFiles.sumOf { it.sizeBytes })}", onBack)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(selected = activeCat == null, onClick = { activeCat = null }, label = { Text("All") })
            }
            items(FileCategory.entries) { cat ->
                FilterChip(selected = activeCat == cat, onClick = { activeCat = cat }, label = { Text(cat.label) })
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        NexEmptyState(
                            icon = Icons.Rounded.InsertDriveFile,
                            title = "No files in this category",
                            message = "Add files using the Android Storage Access Framework picker.",
                            actionLabel = "Add Files",
                            onAction = { docPicker.launch(arrayOf("*/*")) }
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    SelectedFileRow(item) { onRemoveFile(item.id) }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassPillButton("Add More", { docPicker.launch(arrayOf("*/*")) }, Modifier.weight(1f), gradient = false)
            GlassPillButton("Confirm", onDone, Modifier.weight(1f))
        }
    }
}

@Composable
fun FolderSelectionScreen(
    folderName: String?,
    selectedFiles: List<SelectedFileItem>,
    onAddFolder: (android.net.Uri) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { if (it != null) onAddFolder(it) }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Folder Selection", folderName ?: "Choose a directory tree via SAF", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Folder, null, tint = glass.accentSecondary, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(folderName ?: "No folder selected", style = MaterialTheme.typography.titleMedium)
                            Text("${selectedFiles.size} file(s) • ${Formatters.formatBytes(selectedFiles.sumOf { it.sizeBytes })}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassPillButton("Pick Folder (SAF)", { folderPicker.launch(null) }, Modifier.fillMaxWidth(), Icons.Rounded.FolderOpen, gradient = false)
                }
            }
            items(selectedFiles.take(40), key = { it.id }) { item ->
                GlassCard(cornerRadius = 14.dp, padding = PaddingValues(12.dp)) {
                    Text(item.relativePath, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Formatters.formatBytes(item.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            GlassPillButton("Use Selected Folder", onContinue, Modifier.fillMaxWidth(), enabled = selectedFiles.isNotEmpty())
        }
    }
}

@Composable
fun TransferPreparationScreen(
    settings: AppSettingsEntity,
    selectedFiles: List<SelectedFileItem>,
    selectedPeer: DiscoveredPeer?,
    etaEstimate: SmartEtaEstimate?,
    onUpdateSettings: ((AppSettingsEntity) -> AppSettingsEntity) -> Unit,
    onOpenEta: () -> Unit,
    onStartTransfer: () -> Unit,
    onBack: () -> Unit,
    readiness: SendReadiness,
    myCode: String,
    onCheckReadiness: suspend () -> Unit,
    onChooseReceiver: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    val totalBytes = selectedFiles.sumOf { it.sizeBytes }

    // Re-checks while this screen is open, so turning Wi-Fi on updates the list by itself.
    LaunchedEffect(selectedPeer?.deviceId, selectedFiles.size) {
        while (true) {
            onCheckReadiness()
            delay(3000)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar(tr("Ready to Send", "পাঠানোর প্রস্তুতি"), tr("Complete the checklist, then send", "তালিকা পূরণ হলে পাঠান"), onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Payload Summary", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text("${selectedFiles.size} file(s) • ${Formatters.formatBytes(totalBytes)}", style = MaterialTheme.typography.titleLarge)
                    Text("Target: ${selectedPeer?.displayName ?: "Not selected"} (${selectedPeer?.hostIp ?: "—"})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (etaEstimate != null) {
                        Spacer(Modifier.height(8.dp))
                        GlassStatusBadge(
                            "ETA: ${Formatters.formatEtaRange(etaEstimate.estimatedSecondsLow, etaEstimate.estimatedSecondsHigh)} (${etaEstimate.confidence.label})",
                            if (etaEstimate.isMeasured) glass.success else glass.warning
                        )
                    }
                }
            }

            item {
                ReadinessCard(readiness, selectedFiles.size, selectedPeer?.displayName, myCode, onChooseReceiver)
            }

            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Dynamic Chunk Sizing", style = MaterialTheme.typography.titleSmall)
                            Text("Adapts 256 KB – 4 MB to RAM & thermal state", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.dynamicChunkSizing, onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicChunkSizing = v) } })
                    }
                    if (!settings.dynamicChunkSizing) {
                        Spacer(Modifier.height(8.dp))
                        Text("Chunk size: ${settings.defaultChunkSizeKb} KB", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = settings.defaultChunkSizeKb.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(defaultChunkSizeKb = v.toInt()) } },
                            valueRange = 256f..4096f,
                            steps = 5
                        )
                    }
                }
            }

            item {
                GlassPillButton("Inspect Smart ETA Breakdown", onOpenEta, Modifier.fillMaxWidth(), Icons.Rounded.Schedule, gradient = false)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            GlassPillButton(
                text = tr(
                    readiness.nextStep,
                    when {
                        !readiness.filesReady -> "ফাইল বাছুন"
                        !readiness.networkReady -> "Wi-Fi বা hotspot চালু করুন"
                        readiness.receiver == ReceiverCheck.NOT_SELECTED -> "প্রাপক বাছুন"
                        readiness.receiver == ReceiverCheck.NO_ADDRESS -> "প্রাপকের QR স্ক্যান করুন"
                        readiness.receiver == ReceiverCheck.CHECKING -> "প্রাপক খোঁজা হচ্ছে…"
                        readiness.receiver == ReceiverCheck.UNREACHABLE -> "প্রাপককে পাওয়া যাচ্ছে না"
                        else -> "নিরাপদে পাঠান"
                    }
                ),
                icon = Icons.Rounded.Lock,
                onClick = onStartTransfer,
                enabled = readiness.canSend,
                modifier = Modifier.fillMaxWidth(),
                testTag = "prep_start_transfer_button"
            )
        }
    }
}

@Composable
private fun ReadinessCard(
    readiness: SendReadiness,
    fileCount: Int,
    receiverName: String?,
    myCode: String,
    onChooseReceiver: () -> Unit
) {
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth(), elevated = true) {
        Text(tr("Before you send", "পাঠানোর আগে"), style = MaterialTheme.typography.titleMedium)
        ReadinessRow(readiness.filesReady, tr("Files", "ফাইল"), if (fileCount > 0) tr("$fileCount selected", "$fileCount টি বাছা হয়েছে") else tr("None selected yet", "এখনো কিছু বাছা হয়নি"))
        ReadinessRow(
            readiness.networkReady,
            tr("Wi-Fi or hotspot", "Wi-Fi বা hotspot"),
            if (readiness.networkReady) tr("Connected", "চালু আছে") else tr("Both phones must be on the same Wi-Fi or hotspot", "দুই ফোন একই Wi-Fi বা hotspot-এ থাকতে হবে")
        )
        if (!readiness.networkReady) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
                    runCatching { context.startActivity(Intent(action)) }
                }) { Text(tr("Turn on Wi-Fi", "Wi-Fi চালু করুন")) }
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent("android.settings.TETHER_SETTINGS")) }
                        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } }
                }) { Text(tr("Hotspot settings", "Hotspot সেটিংস")) }
            }
        }
        ReadinessRow(
            readiness.receiver == ReceiverCheck.REACHABLE,
            receiverName ?: tr("Receiver", "প্রাপক"),
            when (readiness.receiver) {
                ReceiverCheck.NOT_SELECTED -> tr("No device selected", "কোনো ডিভাইস বাছা হয়নি")
                ReceiverCheck.NO_ADDRESS -> tr("Scan the receiver's QR code to get its address", "প্রাপকের QR কোড স্ক্যান করুন")
                ReceiverCheck.CHECKING -> tr("Checking…", "দেখা হচ্ছে…")
                ReceiverCheck.REACHABLE -> tr("Ready and encrypted", "প্রস্তুত ও encrypted")
                ReceiverCheck.UNREACHABLE -> tr("Open Receive on that phone. ${readiness.detail}", "ওই ফোনে Receive খুলুন। ${readiness.detail}")
            }
        )
        if (readiness.receiver != ReceiverCheck.REACHABLE) {
            TextButton(onClick = onChooseReceiver) { Text(tr("Choose receiver", "প্রাপক বাছুন")) }
        } else {
            Text(
                tr("Receiver's code", "প্রাপকের কোড") + ": ${readiness.securityCode}\n" + tr("Your code", "আপনার কোড") + ": $myCode\n" +
                    tr("Both should match what the other phone shows.", "অন্য ফোনে দেখানো কোডের সাথে মিলিয়ে নিন।"),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun ReadinessRow(done: Boolean, title: String, subtitle: String) {
    val glass = LocalNexGlassColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (done) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
            contentDescription = if (done) "Done" else "Waiting",
            tint = if (done) glass.success else glass.warning
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SmartEtaScreen(
    etaEstimate: SmartEtaEstimate?,
    isBenchmarking: Boolean,
    onRunStorageBenchmark: () -> Unit,
    onRunPeerBenchmark: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Smart ETA Engine", "Measured throughput & bottleneck model", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    Modifier.fillMaxWidth(),
                    elevated = true,
                    borderColor = if (etaEstimate?.isMeasured == true) glass.success.copy(alpha = 0.5f) else glass.warning.copy(alpha = 0.5f)
                ) {
                    Text("ESTIMATED COMPLETION WINDOW", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (etaEstimate != null && etaEstimate.totalBytes > 0) {
                            Formatters.formatEtaRange(etaEstimate.estimatedSecondsLow, etaEstimate.estimatedSecondsHigh)
                        } else "Select files first",
                        style = MonoMetricLarge
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassStatusBadge(
                        label = etaEstimate?.confidence?.label ?: EtaConfidence.UNMEASURED.label,
                        dotColor = if (etaEstimate?.isMeasured == true) glass.success else glass.warning
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = etaEstimate?.explanation ?: "Run a benchmark to replace unmeasured baselines with device measurements.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (etaEstimate != null) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("Factor Breakdown", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        EtaRow("Total Payload", Formatters.formatBytes(etaEstimate.totalBytes))
                        EtaRow("Basis", etaEstimate.networkBasisLabel)
                        EtaRow("Effective Speed", Formatters.formatSpeedMbps(etaEstimate.effectiveBytesPerSec))
                        EtaRow(
                            "Storage Write",
                            if (etaEstimate.storageWriteBytesPerSec > 0) Formatters.formatSpeedMBs(etaEstimate.storageWriteBytesPerSec) else "Not measured"
                        )
                        EtaRow("Encryption Overhead", "${etaEstimate.encryptionOverheadPercent}%")
                        EtaRow("Protocol Framing", "${etaEstimate.protocolOverheadPercent}%")
                        EtaRow("SHA-256 Verify Time", "~${etaEstimate.verificationOverheadSeconds}s")
                    }
                }
            }

            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Run Real Benchmarks", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Storage benchmark writes & deletes a temporary 16 MB scratch file. Peer benchmark exchanges echoed NXRT frames.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassPillButton(
                        text = if (isBenchmarking) "Measuring..." else "Benchmark Storage Write",
                        icon = Icons.Rounded.Speed,
                        enabled = !isBenchmarking,
                        onClick = onRunStorageBenchmark,
                        modifier = Modifier.fillMaxWidth(),
                        gradient = false,
                        testTag = "eta_storage_benchmark_button"
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassPillButton(
                        text = if (isBenchmarking) "Measuring..." else "Benchmark Connected Peer",
                        icon = Icons.Rounded.Devices,
                        enabled = !isBenchmarking,
                        onClick = onRunPeerBenchmark,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "eta_peer_benchmark_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun EtaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun GroupSharingScreen(
    peers: List<DiscoveredPeer>,
    selectedReceiverIds: Set<String>,
    selectedFiles: List<SelectedFileItem>,
    onToggleReceiver: (String) -> Unit,
    onStartGroupSend: () -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Group Sharing", "Multi-receiver selective distribution", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Selected Files", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                            Text("${selectedFiles.size} file(s) • ${Formatters.formatBytes(selectedFiles.sumOf { it.sizeBytes })}", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = { onNavigate(Routes.SEND) }) {
                            Text("Edit", color = glass.accentPrimary)
                        }
                    }
                }
            }
            if (peers.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        NexEmptyState(
                            icon = Icons.Rounded.Group,
                            title = "No peers discovered",
                            message = "Open Nearby Devices or scan QR codes to add receivers for group sharing.",
                            actionLabel = "Discover Peers",
                            onAction = { onNavigate(Routes.NEARBY_DEVICES) }
                        )
                    }
                }
            } else {
                items(peers, key = { it.deviceId }) { peer ->
                    val checked = peer.deviceId in selectedReceiverIds
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (checked) glass.accentPrimary.copy(alpha = 0.7f) else null,
                        onClick = { onToggleReceiver(peer.deviceId) }
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { onToggleReceiver(peer.deviceId) })
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                Text("${peer.transport.label} • ${peer.hostIp.ifBlank { "Needs IP/QR" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (peer.isTrusted) {
                                Icon(Icons.Rounded.CheckCircle, "Trusted", tint = glass.success, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            GlassPillButton(
                text = "Send to ${selectedReceiverIds.size} Receiver(s)",
                icon = Icons.Rounded.Group,
                enabled = selectedReceiverIds.isNotEmpty() && selectedFiles.isNotEmpty(),
                onClick = onStartGroupSend,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
