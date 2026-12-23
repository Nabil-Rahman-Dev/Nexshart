package com.nabil.nexshart.ui.screens

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.designsystem.GlassCard
import com.nabil.nexshart.core.designsystem.GlassPillButton
import com.nabil.nexshart.core.designsystem.LocalNexGlassColors
import com.nabil.nexshart.core.designsystem.NexEmptyState
import com.nabil.nexshart.core.designsystem.NexTopBar
import com.nabil.nexshart.core.intelligence.LocalIntelligence
import com.nabil.nexshart.domain.model.ApkMetadataInfo
import com.nabil.nexshart.domain.model.DeviceCapabilities
import com.nabil.nexshart.domain.model.DuplicateGroup
import com.nabil.nexshart.domain.model.FileCategory
import java.io.File

@Composable
fun FileManagerScreen(
    files: List<File>,
    duplicates: List<DuplicateGroup>,
    caps: DeviceCapabilities,
    onRefresh: () -> Unit,
    onScanDuplicates: () -> Unit,
    onOpenFile: (File) -> Unit,
    onQueueToSend: (File) -> Unit,
    onRenameFile: (File, String) -> Unit,
    onDeleteFile: (File) -> Unit,
    onCompressAll: (List<File>, String) -> Unit,
    onExtractZip: (File) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val glass = LocalNexGlassColors.current
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<FileCategory?>(null) }
    var sortBySize by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val filtered = remember(files, query, category, sortBySize) {
        files.filter { file ->
            val matchQuery = query.isBlank() || file.name.contains(query, ignoreCase = true)
            val matchCat = category == null || LocalIntelligence.categorize(file.name) == category
            matchQuery && matchCat
        }.let { list ->
            if (sortBySize) list.sortedByDescending { it.length() } else list.sortedByDescending { it.lastModified() }
        }
    }

    val usedRatio = if (caps.totalStorageBytes > 0) {
        ((caps.totalStorageBytes - caps.availableStorageBytes).toDouble() / caps.totalStorageBytes.toDouble()).toFloat().coerceIn(0f, 1f)
    } else 0f

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar(
            title = "File Manager",
            subtitle = "${files.size} received • ${Formatters.formatBytes(files.sumOf { it.length() })}",
            onBack = onBack,
            actions = {
                IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, "Refresh", tint = glass.accentTertiary) }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Storage Analyzer Card
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Storage Analyzer", style = MaterialTheme.typography.titleSmall)
                        Text("${Formatters.formatBytes(caps.availableStorageBytes)} free", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { usedRatio },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = glass.accentPrimary,
                        trackColor = glass.glassBorder
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPillButton("Scan Duplicates", onScanDuplicates, Modifier.weight(1f), Icons.Rounded.FindInPage, gradient = false)
                        GlassPillButton(
                            text = "Zip All",
                            icon = Icons.Rounded.FolderZip,
                            gradient = false,
                            enabled = files.isNotEmpty(),
                            onClick = { onCompressAll(files, "nexshart_bundle_${System.currentTimeMillis() % 10000}.zip") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Duplicate Scanner Results
            if (duplicates.isNotEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), borderColor = glass.warning.copy(alpha = 0.55f)) {
                        Text("${duplicates.size} Duplicate Group(s) Found", style = MaterialTheme.typography.titleSmall, color = glass.warning)
                        Spacer(Modifier.height(6.dp))
                        duplicates.take(3).forEach { grp ->
                            Text(
                                "• ${grp.files.size}× ${Formatters.formatBytes(grp.fileSizeBytes)} (${Formatters.formatShortHash(grp.sha256Hex)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Search & Filter
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text("Search received files...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("file_manager_search")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selected = sortBySize, onClick = { sortBySize = !sortBySize }, label = { Text(if (sortBySize) "Sort: Size" else "Sort: Date") })
                    }
                    item {
                        FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
                    }
                    items(FileCategory.entries) { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        NexEmptyState(
                            icon = Icons.Rounded.InsertDriveFile,
                            title = "No local files yet",
                            message = "Files received over NexShaRT are stored securely in app storage with SHA-256 verification and appear here."
                        )
                    }
                }
            } else {
                items(filtered, key = { it.absolutePath }) { file ->
                    val cat = LocalIntelligence.categorize(file.name)
                    GlassCard(
                        cornerRadius = 18.dp,
                        padding = PaddingValues(12.dp),
                        onClick = { onOpenFile(file) }
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(glass.accentPrimary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (cat) {
                                        FileCategory.APKS -> Icons.Rounded.Android
                                        FileCategory.ARCHIVES -> Icons.Rounded.Archive
                                        else -> Icons.Rounded.InsertDriveFile
                                    },
                                    contentDescription = cat.label,
                                    tint = glass.accentTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${cat.label} • ${Formatters.formatBytes(file.length())}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (file.extension.equals("zip", true)) {
                                IconButton(onClick = { onExtractZip(file) }) {
                                    Icon(Icons.Rounded.Unarchive, "Extract safely", tint = glass.accentTertiary, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onQueueToSend(file) }) {
                                Icon(Icons.Rounded.Send, "Send", tint = glass.accentPrimary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                renameTarget = file
                                renameDraft = file.name
                            }) {
                                Icon(Icons.Rounded.DriveFileRenameOutline, "Rename", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteFile(file) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = glass.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameFile(target, renameDraft)
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun FilePreviewScreen(
    file: File?,
    apkInfo: ApkMetadataInfo?,
    onQueueToSend: (File) -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar(file?.name ?: "File Preview", file?.let { Formatters.formatBytes(it.length()) }, onBack)
        if (file == null || !file.exists()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                NexEmptyState(Icons.Rounded.InsertDriveFile, "File unavailable", "The selected file could not be opened.")
            }
        } else {
            val cat = LocalIntelligence.categorize(file.name)
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (cat) {
                    FileCategory.IMAGES -> {
                        item {
                            val bmp = remember(file.absolutePath) {
                                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = file.name,
                                    modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(24.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                    }
                    FileCategory.VIDEOS -> {
                        item {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(Uri.fromFile(file))
                                        start()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(20.dp))
                            )
                        }
                    }
                    FileCategory.AUDIO -> {
                        item {
                            var playing by remember { mutableStateOf(false) }
                            val player = remember(file.absolutePath) {
                                runCatching { MediaPlayer().apply { setDataSource(file.absolutePath); prepare() } }.getOrNull()
                            }
                            DisposableEffect(player) {
                                onDispose { player?.release() }
                            }
                            GlassCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Audio Playback", style = MaterialTheme.typography.titleMedium)
                                    GlassPillButton(
                                        text = if (playing) "Pause" else "Play",
                                        icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        onClick = {
                                            player?.let {
                                                if (it.isPlaying) { it.pause(); playing = false } else { it.start(); playing = true }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    FileCategory.APKS -> {
                        item {
                            GlassCard(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Android, null, tint = glass.success)
                                    Spacer(Modifier.width(8.dp))
                                    Text("APK Inspector (Safe Read-Only)", style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(Modifier.height(8.dp))
                                if (apkInfo != null) {
                                    MetaRow("App Name", apkInfo.appName)
                                    MetaRow("Package", apkInfo.packageName)
                                    MetaRow("Version", "${apkInfo.versionName} (${apkInfo.versionCode})")
                                    MetaRow("SDK Range", "API ${apkInfo.minSdk} → ${apkInfo.targetSdk}")
                                    MetaRow("Permissions", "${apkInfo.permissionsCount} declared")
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "NexShaRT never silently installs or executes APK files.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.warning
                                    )
                                } else {
                                    Text("Could not parse APK metadata.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    FileCategory.CODE, FileCategory.DOCUMENTS -> {
                        if (file.length() < 256 * 1024 && !file.extension.equals("pdf", true)) {
                            item {
                                val textContent = remember(file.absolutePath) {
                                    runCatching { file.readText().take(4000) }.getOrDefault("Binary document")
                                }
                                GlassCard(Modifier.fillMaxWidth()) {
                                    Text(textContent, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    else -> Unit
                }

                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("File Metadata", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        MetaRow("Name", file.name)
                        MetaRow("Category", cat.label)
                        MetaRow("Size", Formatters.formatBytes(file.length()))
                        MetaRow("Modified", Formatters.formatTimestamp(file.lastModified()))
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                GlassPillButton("Share via NexShaRT", { onQueueToSend(file) }, Modifier.fillMaxWidth(), Icons.Rounded.Send)
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
