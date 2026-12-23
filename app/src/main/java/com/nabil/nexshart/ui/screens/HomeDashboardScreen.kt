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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nabil.nexshart.R
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.database.TransferEntity
import com.nabil.nexshart.core.designsystem.GlassCard
import com.nabil.nexshart.core.designsystem.GlassStatusBadge
import com.nabil.nexshart.core.designsystem.LocalNexGlassColors
import com.nabil.nexshart.core.designsystem.MonoMetricMedium
import com.nabil.nexshart.core.designsystem.NexEmptyState
import com.nabil.nexshart.domain.model.ActiveTransferState
import com.nabil.nexshart.domain.model.DeviceCapabilities
import com.nabil.nexshart.ui.navigation.Routes

@Composable
fun HomeDashboardScreen(
    deviceAlias: String,
    isListening: Boolean,
    peerCount: Int,
    caps: DeviceCapabilities,
    activeTransfer: ActiveTransferState?,
    recentTransfers: List<TransferEntity>,
    onNavigate: (String) -> Unit
) {
    val glass = LocalNexGlassColors.current
    val totalBytesMoved = recentTransfers.filter { it.status == "COMPLETED" }.sumOf { it.fileSizeBytes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isListening) "Receiver active • $peerCount peer(s) nearby" else "$deviceAlias • Ready offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { onNavigate(Routes.DEVICE_INFO) },
                    modifier = Modifier.testTag("home_device_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = "Device Info",
                        tint = glass.accentTertiary
                    )
                }
            }
        }

        // Hero Liquid Glass Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                glass.accentTertiary.copy(alpha = 0.55f),
                                glass.glassBorder,
                                glass.accentSecondary.copy(alpha = 0.4f)
                            )
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .clickable { onNavigate(Routes.NEARBY_DEVICES) }
                    .testTag("home_hero_card")
            ) {
                Image(
                    painter = painterResource(R.drawable.img_hero_radar),
                    contentDescription = "NexShaRT Offline Radar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE805060A),
                                    Color(0xAA05060A),
                                    Color(0x3305060A)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    GlassStatusBadge(
                        label = stringResource(R.string.offline_badge),
                        dotColor = if (isListening) glass.success else glass.accentTertiary,
                        pulse = isListening
                    )
                    Column {
                        Text(
                            text = if (caps.wifiLinkSpeedMbps > 0) caps.wifiStandardLabel else "Direct Peer Engine",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (caps.wifiLinkSpeedMbps > 0) {
                                "Link ${caps.wifiLinkSpeedMbps} Mbps • ${caps.wifiFrequencyMhz} MHz • ${if (caps.supportsTls13) "TLS 1.3" else "TLS 1.2"}"
                            } else {
                                "NSTE chunked TCP • SHA-256 verified • Zero cloud"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD0DCFF)
                        )
                    }
                }
            }
        }

        // Active transfer live banner
        if (activeTransfer != null && activeTransfer.status in setOf("ACTIVE", "PAUSED", "CONNECTING", "AWAITING_CONSENT", "VERIFYING")) {
            item {
                GlassCard(
                    elevated = true,
                    borderColor = glass.accentPrimary.copy(alpha = 0.7f),
                    onClick = { onNavigate(Routes.ACTIVE_TRANSFER) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_active_transfer_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${activeTransfer.direction} • ${activeTransfer.status}",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentTertiary
                            )
                            Text(
                                text = activeTransfer.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${(activeTransfer.progress * 100).toInt()}%",
                            style = MonoMetricMedium,
                            color = glass.accentTertiary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(glass.glassBorder)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(activeTransfer.progress)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(glass.accentPrimary, glass.accentTertiary)))
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${Formatters.formatSpeedMbps(activeTransfer.currentSpeedBytesPerSec)} • ${Formatters.formatBytes(activeTransfer.bytesTransferred)} / ${Formatters.formatBytes(activeTransfer.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Magnetic Primary Send / Receive Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PrimaryActionTile(
                    title = stringResource(R.string.action_send),
                    subtitle = "Files & folders",
                    icon = Icons.Rounded.ArrowUpward,
                    gradientColors = listOf(glass.accentPrimary, glass.accentSecondary),
                    onClick = { onNavigate(Routes.SEND) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_send_button")
                )
                PrimaryActionTile(
                    title = stringResource(R.string.action_receive),
                    subtitle = if (isListening) "Listening live" else "Open QR & server",
                    icon = Icons.Rounded.ArrowDownward,
                    gradientColors = listOf(Color(0xFF0091EA), glass.accentTertiary),
                    onClick = { onNavigate(Routes.RECEIVE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_receive_button")
                )
            }
        }

        // Quick Actions Grid
        item {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionChip("Scan QR", Icons.Rounded.QrCodeScanner, { onNavigate(Routes.QR_SCANNER) }, Modifier.weight(1f).testTag("qa_scan_qr"))
                QuickActionChip("Nearby", Icons.Rounded.Devices, { onNavigate(Routes.NEARBY_DEVICES) }, Modifier.weight(1f).testTag("qa_nearby"))
                QuickActionChip("Group", Icons.Rounded.Group, { onNavigate(Routes.GROUP_SHARING) }, Modifier.weight(1f).testTag("qa_group"))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionChip("Smart ETA", Icons.Rounded.Schedule, { onNavigate(Routes.SMART_ETA) }, Modifier.weight(1f).testTag("qa_eta"))
                QuickActionChip("Analytics", Icons.Rounded.Speed, { onNavigate(Routes.PERFORMANCE) }, Modifier.weight(1f).testTag("qa_analytics"))
                QuickActionChip("Queue", Icons.Rounded.Bolt, { onNavigate(Routes.TRANSFER_QUEUE) }, Modifier.weight(1f).testTag("qa_queue"))
            }
        }

        // Live Telemetry Strip
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_telemetry_card"),
                onClick = { onNavigate(Routes.PERFORMANCE) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TelemetryMiniMetric("Storage Free", Formatters.formatBytes(caps.availableStorageBytes))
                    TelemetryMiniMetric("Transferred", Formatters.formatBytes(totalBytesMoved))
                    TelemetryMiniMetric("Thermal", if (caps.thermalSeverity == 0) "Cool" else "Warm")
                }
            }
        }

        // Recent Activity Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = glass.accentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Recent Transfers",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                TextButton(onClick = { onNavigate(Routes.TRANSFER_HISTORY) }) {
                    Text("View All", color = glass.accentTertiary)
                }
            }
        }

        if (recentTransfers.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    NexEmptyState(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "No transfers yet",
                        message = "Tap Send or Receive to start your first verified offline peer-to-peer transfer.",
                        actionLabel = "Scan Peer QR",
                        onAction = { onNavigate(Routes.QR_SCANNER) }
                    )
                }
            }
        } else {
            items(recentTransfers.take(5), key = { it.transferId }) { tx ->
                TransferSummaryRow(tx = tx, onClick = { onNavigate(Routes.TRANSFER_HISTORY) })
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PrimaryActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNexGlassColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        padding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = glass.accentTertiary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TelemetryMiniMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoMetricMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun TransferSummaryRow(
    tx: TransferEntity,
    onClick: () -> Unit
) {
    val glass = LocalNexGlassColors.current
    val statusColor = when (tx.status) {
        "COMPLETED" -> glass.success
        "FAILED", "CANCELLED" -> glass.danger
        "PAUSED" -> glass.warning
        else -> glass.accentTertiary
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        padding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(statusColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        tx.status == "COMPLETED" -> Icons.Rounded.CheckCircle
                        tx.status == "FAILED" -> Icons.Rounded.ErrorOutline
                        tx.direction == "SEND" -> Icons.Rounded.ArrowUpward
                        else -> Icons.Rounded.ArrowDownward
                    },
                    contentDescription = tx.status,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tx.direction} • ${tx.peerDeviceName} • ${Formatters.formatBytes(tx.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = tx.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor
                )
                if (tx.avgSpeedBytesPerSec > 0) {
                    Text(
                        text = Formatters.formatSpeedMbps(tx.avgSpeedBytesPerSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
