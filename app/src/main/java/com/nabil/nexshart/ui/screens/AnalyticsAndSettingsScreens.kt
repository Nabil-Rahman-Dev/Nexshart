package com.nabil.nexshart.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nabil.nexshart.R
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.database.AppSettingsEntity
import com.nabil.nexshart.core.database.TransferStatisticsEntity
import com.nabil.nexshart.core.database.TrustedDeviceEntity
import com.nabil.nexshart.core.designsystem.AccentPreset
import com.nabil.nexshart.core.designsystem.GlassCard
import com.nabil.nexshart.core.designsystem.GlassPillButton
import com.nabil.nexshart.core.designsystem.GlassStatusBadge
import com.nabil.nexshart.core.designsystem.LocalNexGlassColors
import com.nabil.nexshart.core.designsystem.MonoMetricMedium
import com.nabil.nexshart.core.designsystem.NexTopBar
import com.nabil.nexshart.core.designsystem.SpeedSparklineGraph
import com.nabil.nexshart.ui.LANGUAGE_BANGLA
import com.nabil.nexshart.ui.navigation.Routes

@Composable
fun PerformanceDashboardScreen(
    stats: List<TransferStatisticsEntity>,
    settings: AppSettingsEntity,
    isBenchmarking: Boolean,
    onRunStorageBenchmark: () -> Unit,
    onRunPeerBenchmark: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    val speedsMbps = stats.reversed().map { (it.avgSpeedBytesPerSec * 8.0) / 1_000_000.0 }
    val avgBps = if (stats.isNotEmpty()) stats.map { it.avgSpeedBytesPerSec }.average() else 0.0
    val peakBps = stats.maxOfOrNull { it.peakSpeedBytesPerSec } ?: 0.0
    val successRate = if (stats.isNotEmpty()) (stats.count { it.succeeded } * 100) / stats.size else 100

    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Performance Analytics", "Real measured telemetry only", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassCard(Modifier.weight(1f)) {
                        Text("AVG SPEED", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                        Text(Formatters.formatSpeedMbps(avgBps), style = MonoMetricMedium)
                    }
                    GlassCard(Modifier.weight(1f)) {
                        Text("PEAK SPEED", style = MaterialTheme.typography.labelSmall, color = glass.accentSecondary)
                        Text(Formatters.formatSpeedMbps(peakBps), style = MonoMetricMedium)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassCard(Modifier.weight(1f)) {
                        Text("SUCCESS RATE", style = MaterialTheme.typography.labelSmall, color = glass.success)
                        Text(if (stats.isEmpty()) "—" else "$successRate%", style = MonoMetricMedium)
                    }
                    GlassCard(Modifier.weight(1f)) {
                        Text("STORAGE WRITE", style = MaterialTheme.typography.labelSmall, color = glass.accentPrimary)
                        Text(
                            if (settings.lastStorageBenchmarkBytesPerSec > 0) Formatters.formatSpeedMBs(settings.lastStorageBenchmarkBytesPerSec) else "Not tested",
                            style = MonoMetricMedium
                        )
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Transfer Speed History (Mbps)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    if (speedsMbps.size >= 2) {
                        SpeedSparklineGraph(speedsMbps, Modifier.fillMaxWidth().height(120.dp))
                    } else {
                        Text(
                            "Complete 2 or more transfers to render a measured speed history graph.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Benchmarks", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    GlassPillButton(
                        text = if (isBenchmarking) "Benchmarking..." else "Run Storage Benchmark",
                        icon = Icons.Rounded.Speed,
                        enabled = !isBenchmarking,
                        onClick = onRunStorageBenchmark,
                        modifier = Modifier.fillMaxWidth(),
                        gradient = false
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassPillButton(
                        text = if (isBenchmarking) "Benchmarking..." else "Benchmark Connected Peer",
                        enabled = !isBenchmarking,
                        onClick = onRunPeerBenchmark,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsHubScreen(
    settings: AppSettingsEntity,
    onUpdateSettings: ((AppSettingsEntity) -> AppSettingsEntity) -> Unit,
    onNavigate: (String) -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Settings", "Themes, NSTE engine & security")
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    SwitchSettingRow("বাংলা", "মূল পাঠানো ও গ্রহণের লেখা বাংলায়", settings.languageLabel == LANGUAGE_BANGLA) { on ->
                        onUpdateSettings { it.copy(languageLabel = if (on) LANGUAGE_BANGLA else "English") }
                    }
                }
            }

            // Navigation entries to specialized settings screens
            item {
                GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(6.dp)) {
                    SettingsNavRow("Security Settings", "Encryption, consent & trusted devices", Icons.Rounded.Security) { onNavigate(Routes.SECURITY_SETTINGS) }
                    SettingsNavRow("Privacy Settings", "Visibility, alias & zero-cloud vault", Icons.Rounded.PrivacyTip) { onNavigate(Routes.PRIVACY_SETTINGS) }
                    SettingsNavRow("Performance Analytics", "Speed graphs & benchmarks", Icons.Rounded.Speed) { onNavigate(Routes.PERFORMANCE) }
                    SettingsNavRow("About NexShaRT", "Nabil Rahman • NexBrand • v1.0", Icons.Rounded.Info) { onNavigate(Routes.ABOUT) }
                }
            }

            // Theme Mode & Accent Presets
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, null, tint = glass.accentTertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Appearance & Liquid Glass", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("dark" to "Dark", "light" to "Light", "system" to "System").forEach { (id, label) ->
                            FilterChip(
                                selected = settings.themeMode == id,
                                onClick = { onUpdateSettings { it.copy(themeMode = id) } },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_mode_$id")
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Accent Preset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        AccentPreset.entries.forEach { preset ->
                            val selected = settings.accentPreset == preset.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onUpdateSettings { it.copy(accentPreset = preset.id) } }
                                    .padding(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else glass.glassBorder,
                                            shape = CircleShape
                                        )
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(preset.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // NSTE Engine Preferences
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("NSTE Transfer Engine", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    SwitchSettingRow("Dynamic Chunk Sizing", "Auto-scale 256 KB – 4 MB", settings.dynamicChunkSizing) { v ->
                        onUpdateSettings { it.copy(dynamicChunkSizing = v) }
                    }
                    SwitchSettingRow("Thermal Protection", "Throttle streams when device heats", settings.thermalProtection) { v ->
                        onUpdateSettings { it.copy(thermalProtection = v) }
                    }
                    SwitchSettingRow("Haptic Feedback", "Subtle tactile confirmation", settings.hapticFeedback) { v ->
                        onUpdateSettings { it.copy(hapticFeedback = v) }
                    }
                    SwitchSettingRow("Transfer Notifications", "Persistent foreground progress", settings.notificationsEnabled) { v ->
                        onUpdateSettings { it.copy(notificationsEnabled = v) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Parallel Streams: ${settings.parallelStreams}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = settings.parallelStreams.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(parallelStreams = v.toInt()) } },
                        valueRange = 1f..4f,
                        steps = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = LocalNexGlassColors.current.accentTertiary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SecuritySettingsScreen(
    settings: AppSettingsEntity,
    fingerprint: String,
    trustedDevices: List<TrustedDeviceEntity>,
    onUpdateSettings: ((AppSettingsEntity) -> AppSettingsEntity) -> Unit,
    onUntrust: (String) -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Security Settings", "Encryption, identity & consent", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Encryption: always on (TLS)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SwitchSettingRow("Require Receiver Consent", "Ask before saving any incoming file", settings.requireReceiverConsent) { v ->
                        onUpdateSettings { it.copy(requireReceiverConsent = v) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("QR Session Expiry: ${settings.sessionExpiryMinutes} min", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = settings.sessionExpiryMinutes.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(sessionExpiryMinutes = v.toInt()) } },
                        valueRange = 2f..30f
                    )
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Local Device Identity Fingerprint", style = MaterialTheme.typography.labelSmall, color = glass.accentTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(fingerprint, style = MaterialTheme.typography.labelMedium)
                }
            }
            item {
                Text("Trusted Devices (${trustedDevices.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(trustedDevices, key = { it.deviceId }) { d ->
                GlassCard(cornerRadius = 16.dp, padding = PaddingValues(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VerifiedUser, null, tint = glass.success, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(Formatters.formatShortHash(d.fingerprint), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onUntrust(d.deviceId) }) {
                            Icon(Icons.Rounded.DeleteOutline, "Remove trust", tint = glass.danger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(
    settings: AppSettingsEntity,
    onUpdateSettings: ((AppSettingsEntity) -> AppSettingsEntity) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    var alias by remember(settings.deviceAlias) { mutableStateOf(settings.deviceAlias) }
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("Privacy Settings", "100% offline • zero telemetry", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = alias,
                        onValueChange = { alias = it },
                        label = { Text("Device Display Alias") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassPillButton("Save Alias", { onUpdateSettings { it.copy(deviceAlias = alias.trim()) } }, Modifier.fillMaxWidth(), gradient = false)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    SwitchSettingRow("Visible to Nearby Peers", "Broadcast NSD LAN & BLE beacons", settings.discoveryVisible) { v ->
                        onUpdateSettings { it.copy(discoveryVisible = v) }
                    }
                    SwitchSettingRow("Privacy Mode", "Hide alias & require manual pairing", settings.privacyMode) { v ->
                        onUpdateSettings { it.copy(privacyMode = v) }
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Local Data Retention", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("All transfer logs live strictly inside this device's local Room database. Nothing is ever sent to cloud servers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    GlassPillButton("Clear History & Analytics", onClearHistory, Modifier.fillMaxWidth(), Icons.Rounded.DeleteOutline, gradient = false)
                }
            }
        }
    }
}

@Composable
fun AboutNexShaRTScreen(onBack: () -> Unit) {
    val glass = LocalNexGlassColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NexTopBar("About NexShaRT", "Brand, architecture & credits", onBack)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), elevated = true) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_art),
                            contentDescription = "NexShaRT Icon",
                            modifier = Modifier.size(80.dp).clip(RoundedCornerShape(22.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
                        Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        GlassStatusBadge("v1.0 • com.nabil.nexshart", glass.accentTertiary)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    AboutRow("Developer", stringResource(R.string.app_developer))
                    AboutRow("Owner", stringResource(R.string.app_developer))
                    AboutRow("Brand", stringResource(R.string.app_brand))
                    AboutRow("Package", "com.nabil.nexshart")
                    AboutRow("Engine", "NexShaRT Transfer Engine (NSTE)")
                    AboutRow("Protocol", "NXRT v1 Binary Framed TCP")
                    AboutRow("Security", "TLS + certificate pinning + SHA-256")
                    AboutRow("Cloud Dependency", "Zero (100% Offline)")
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Experimental Modules Notice", style = MaterialTheme.typography.titleSmall, color = glass.warning)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Multi-receiver parallel distribution, adaptive network switching during active transfers, and Wi-Fi 6E/7 tuning depend heavily on device radio hardware and Android OS policies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.app_copyright),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
