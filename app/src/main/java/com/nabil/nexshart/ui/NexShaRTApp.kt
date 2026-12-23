package com.nabil.nexshart.ui

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nabil.nexshart.core.common.Formatters
import com.nabil.nexshart.core.designsystem.LocalNexGlassColors
import com.nabil.nexshart.core.designsystem.NexAtmosphereBackground
import com.nabil.nexshart.core.designsystem.NexShaRTTheme
import com.nabil.nexshart.ui.navigation.Routes
import com.nabil.nexshart.ui.screens.AboutNexShaRTScreen
import com.nabil.nexshart.ui.screens.ActiveTransferScreen
import com.nabil.nexshart.ui.screens.DeviceInformationScreen
import com.nabil.nexshart.ui.screens.DevicePairingScreen
import com.nabil.nexshart.ui.screens.FileManagerScreen
import com.nabil.nexshart.ui.screens.FilePreviewScreen
import com.nabil.nexshart.ui.screens.FileSelectionScreen
import com.nabil.nexshart.ui.screens.FolderSelectionScreen
import com.nabil.nexshart.ui.screens.GroupSharingScreen
import com.nabil.nexshart.ui.screens.HomeDashboardScreen
import com.nabil.nexshart.ui.screens.NearbyDevicesScreen
import com.nabil.nexshart.ui.screens.OnboardingScreen
import com.nabil.nexshart.ui.screens.PerformanceDashboardScreen
import com.nabil.nexshart.ui.screens.PrivacySettingsScreen
import com.nabil.nexshart.ui.screens.QrScannerScreen
import com.nabil.nexshart.ui.screens.ReceiveScreen
import com.nabil.nexshart.ui.screens.SecuritySettingsScreen
import com.nabil.nexshart.ui.screens.SendScreen
import com.nabil.nexshart.ui.screens.SettingsHubScreen
import com.nabil.nexshart.ui.screens.SmartEtaScreen
import com.nabil.nexshart.ui.screens.SplashScreen
import com.nabil.nexshart.ui.screens.TransferCompletionScreen
import com.nabil.nexshart.ui.screens.TransferFailureScreen
import com.nabil.nexshart.ui.screens.TransferHistoryScreen
import com.nabil.nexshart.ui.screens.TransferPreparationScreen
import com.nabil.nexshart.ui.screens.TransferQueueScreen

private data class BottomDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopLevelDestinations = listOf(
    BottomDest(Routes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomDest(Routes.SEND, "Transfer", Icons.Rounded.SwapVert, Icons.Outlined.SwapVert),
    BottomDest(Routes.NEARBY_DEVICES, "Devices", Icons.Rounded.Devices, Icons.Outlined.Devices),
    BottomDest(Routes.FILE_MANAGER, "Files", Icons.Rounded.Folder, Icons.Outlined.Folder),
    BottomDest(Routes.APP_SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
)

@Composable
private fun navLabel(label: String): String = when (label) {
    "Home" -> tr(label, "হোম")
    "Transfer" -> tr(label, "পাঠান")
    "Devices" -> tr(label, "ডিভাইস")
    "Files" -> tr(label, "ফাইল")
    else -> tr(label, "সেটিংস")
}

@Composable
fun NexShaRTApp(
    viewModel: NexShaRTViewModel,
    initialPairUri: String? = null,
    initialSharedUris: List<Uri> = emptyList(),
    onPairUriHandled: () -> Unit = {},
    onSharedUrisHandled: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Incoming links and shares are handled only after splash/onboarding, once the nav graph exists.
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val navReady = route != null && route != Routes.SPLASH && route != Routes.ONBOARDING

    LaunchedEffect(initialPairUri, navReady) {
        if (navReady && !initialPairUri.isNullOrBlank()) {
            if (viewModel.handlePairingUri(initialPairUri)) {
                navController.navigate(Routes.DEVICE_PAIRING) { launchSingleTop = true }
            }
            onPairUriHandled()
        }
    }

    LaunchedEffect(initialSharedUris, navReady) {
        if (navReady && initialSharedUris.isNotEmpty()) {
            viewModel.addSelectedUris(initialSharedUris)
            navController.navigate(Routes.SEND) { launchSingleTop = true }
            onSharedUrisHandled()
        }
    }

    NexShaRTTheme(
        themeMode = settings.themeMode,
        accentPresetId = settings.accentPreset
    ) {
        CompositionLocalProvider(LocalBangla provides (settings.languageLabel == LANGUAGE_BANGLA)) {
        val glass = LocalNexGlassColors.current
        val navBackStack by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStack?.destination?.route ?: Routes.SPLASH
        val showChrome = currentRoute in TopLevelDestinations.map { it.route }

        val transfers by viewModel.transfers.collectAsStateWithLifecycle()
        val queue by viewModel.queue.collectAsStateWithLifecycle()
        val peers by viewModel.peers.collectAsStateWithLifecycle()
        val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
        val logs by viewModel.discoveryLogs.collectAsStateWithLifecycle()
        val hotspot by viewModel.hotspotInfo.collectAsStateWithLifecycle()
        val isListening by viewModel.isListening.collectAsStateWithLifecycle()
        val activePort by viewModel.activePort.collectAsStateWithLifecycle()
        val activeTransfer by viewModel.activeTransfer.collectAsStateWithLifecycle()
        val pendingConsent by viewModel.pendingConsent.collectAsStateWithLifecycle()
        val messages by viewModel.messages.collectAsStateWithLifecycle()
        val selectedFiles by viewModel.selectedFiles.collectAsStateWithLifecycle()
        val selectedFolderName by viewModel.selectedFolderName.collectAsStateWithLifecycle()
        val selectedPeer by viewModel.selectedPeer.collectAsStateWithLifecycle()
        val groupIds by viewModel.groupReceiverIds.collectAsStateWithLifecycle()
        val caps by viewModel.deviceCaps.collectAsStateWithLifecycle()
        val qrPayload by viewModel.qrPayload.collectAsStateWithLifecycle()
        val qrBitmap by viewModel.qrBitmap.collectAsStateWithLifecycle()
        val isBenchmarking by viewModel.isBenchmarking.collectAsStateWithLifecycle()
        val localFiles by viewModel.localFiles.collectAsStateWithLifecycle()
        val duplicates by viewModel.duplicates.collectAsStateWithLifecycle()
        val previewFile by viewModel.previewFile.collectAsStateWithLifecycle()
        val previewApk by viewModel.previewApkInfo.collectAsStateWithLifecycle()
        val etaEstimate by viewModel.etaEstimate.collectAsStateWithLifecycle()
        val readiness by viewModel.readiness.collectAsStateWithLifecycle()
        val trusted by viewModel.trustedDevices.collectAsStateWithLifecycle()
        val stats by viewModel.statistics.collectAsStateWithLifecycle()

        NexAtmosphereBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showChrome && !useRail) {
                            NavigationBar(
                                containerColor = glass.glassFillElevated,
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .border(
                                        width = 1.dp,
                                        color = glass.glassBorder,
                                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                                    )
                            ) {
                                TopLevelDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(Routes.HOME) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = navLabel(dest.label)
                                            )
                                        },
                                        label = { Text(navLabel(dest.label), maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = glass.accentTertiary,
                                            selectedTextColor = glass.accentTertiary,
                                            indicatorColor = glass.accentPrimary.copy(alpha = 0.22f),
                                            unselectedIconColor = glass.textMuted,
                                            unselectedTextColor = glass.textMuted
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showChrome && useRail) {
                            NavigationRail(containerColor = glass.glassFillElevated) {
                                TopLevelDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(Routes.HOME) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, navLabel(dest.label)) },
                                        label = { Text(navLabel(dest.label)) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(navController = navController, startDestination = Routes.SPLASH) {
                                composable(Routes.SPLASH) {
                                    SplashScreen(settings.onboardingCompleted) { goHome ->
                                        navController.navigate(if (goHome) Routes.HOME else Routes.ONBOARDING) {
                                            popUpTo(Routes.SPLASH) { inclusive = true }
                                        }
                                    }
                                }
                                composable(Routes.ONBOARDING) {
                                    OnboardingScreen {
                                        viewModel.completeOnboarding()
                                        navController.navigate(Routes.HOME) {
                                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                                        }
                                    }
                                }
                                composable(Routes.HOME) {
                                    HomeDashboardScreen(
                                        deviceAlias = settings.deviceAlias.ifBlank { Build.MODEL },
                                        isListening = isListening,
                                        peerCount = peers.size,
                                        caps = caps,
                                        activeTransfer = activeTransfer,
                                        recentTransfers = transfers,
                                        onNavigate = { route ->
                                            if (route == Routes.RECEIVE) viewModel.startReceiverAndQr()
                                            navController.navigate(route) { launchSingleTop = true }
                                        }
                                    )
                                }
                                composable(Routes.SEND) {
                                    SendScreen(
                                        selectedFiles = selectedFiles,
                                        selectedPeer = selectedPeer,
                                        etaEstimate = etaEstimate,
                                        onAddUris = viewModel::addSelectedUris,
                                        onAddFolder = viewModel::addSelectedFolder,
                                        onRemoveFile = viewModel::removeSelectedFile,
                                        onClearFiles = viewModel::clearSelectedFiles,
                                        onNavigate = { navController.navigate(it) { launchSingleTop = true } },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.RECEIVE) {
                                    ReceiveScreen(
                                        isListening = isListening,
                                        port = activePort,
                                        qrPayload = qrPayload,
                                        qrBitmap = qrBitmap,
                                        hotspotInfo = hotspot,
                                        messages = messages,
                                        onToggleServer = viewModel::toggleReceiverServer,
                                        onRefreshQr = { viewModel.refreshQrCode() },
                                        onToggleHotspot = {
                                            if (hotspot?.active == true) viewModel.stopLocalHotspot()
                                            else viewModel.startLocalHotspot()
                                        },
                                        onCopyPairingLink = {
                                            qrPayload?.let { viewModel.copyToClipboard("NexShaRT Pair", it.toUriString()) }
                                        },
                                        onCopyText = { viewModel.copyToClipboard("NexShaRT Clipboard", it) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.NEARBY_DEVICES) {
                                    NearbyDevicesScreen(
                                        peers = peers,
                                        isScanning = isScanning,
                                        logs = logs,
                                        onStartScan = viewModel::startDiscovery,
                                        onStopScan = viewModel::stopDiscovery,
                                        onSelectPeer = viewModel::selectPeer,
                                        onManualConnect = viewModel::connectManualIp,
                                        onNavigate = { navController.navigate(it) { launchSingleTop = true } }
                                    )
                                }
                                composable(Routes.DEVICE_PAIRING) {
                                    DevicePairingScreen(
                                        peer = selectedPeer,
                                        myFingerprint = viewModel.security.formatFingerprintGrouped(),
                                        messages = messages,
                                        onTrustPeer = viewModel::trustPeer,
                                        onUntrustPeer = viewModel::untrustDevice,
                                        onSendMessage = viewModel::sendPeerMessage,
                                        onReadClipboard = viewModel::readFromClipboard,
                                        onSendFiles = { navController.navigate(Routes.SEND) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.QR_SCANNER) {
                                    QrScannerScreen(
                                        onPairingDecoded = viewModel::handlePairingUri,
                                        onReadClipboard = viewModel::readFromClipboard,
                                        onPairedSuccess = {
                                            navController.navigate(Routes.DEVICE_PAIRING) {
                                                popUpTo(Routes.QR_SCANNER) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.FILE_SELECTION) {
                                    FileSelectionScreen(
                                        selectedFiles = selectedFiles,
                                        onAddUris = viewModel::addSelectedUris,
                                        onRemoveFile = viewModel::removeSelectedFile,
                                        onDone = { navController.popBackStack() },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.FOLDER_SELECTION) {
                                    FolderSelectionScreen(
                                        folderName = selectedFolderName,
                                        selectedFiles = selectedFiles,
                                        onAddFolder = viewModel::addSelectedFolder,
                                        onContinue = { navController.navigate(Routes.TRANSFER_PREP) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.TRANSFER_PREP) {
                                    TransferPreparationScreen(
                                        settings = settings,
                                        selectedFiles = selectedFiles,
                                        selectedPeer = selectedPeer,
                                        etaEstimate = etaEstimate,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onOpenEta = { navController.navigate(Routes.SMART_ETA) },
                                        onStartTransfer = {
                                            viewModel.startSending {
                                                navController.navigate(Routes.ACTIVE_TRANSFER)
                                            }
                                        },
                                        onBack = { navController.popBackStack() },
                                        readiness = readiness,
                                        myCode = viewModel.security.deviceFingerprint.uppercase().take(16).chunked(4).joinToString(" "),
                                        onCheckReadiness = { viewModel.checkReadiness() },
                                        onChooseReceiver = { navController.navigate(Routes.NEARBY_DEVICES) }
                                    )
                                }
                                composable(Routes.SMART_ETA) {
                                    SmartEtaScreen(
                                        etaEstimate = etaEstimate,
                                        isBenchmarking = isBenchmarking,
                                        onRunStorageBenchmark = viewModel::runStorageBenchmark,
                                        onRunPeerBenchmark = viewModel::runPeerBenchmark,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.ACTIVE_TRANSFER) {
                                    ActiveTransferScreen(
                                        state = activeTransfer,
                                        onPauseResume = viewModel::togglePause,
                                        onCancel = viewModel::cancelTransfer,
                                        onCompleteNavigate = {
                                            navController.navigate(Routes.TRANSFER_COMPLETE) {
                                                popUpTo(Routes.ACTIVE_TRANSFER) { inclusive = true }
                                            }
                                        },
                                        onFailNavigate = {
                                            navController.navigate(Routes.TRANSFER_FAILURE) {
                                                popUpTo(Routes.ACTIVE_TRANSFER) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.TRANSFER_COMPLETE) {
                                    TransferCompletionScreen(
                                        state = activeTransfer,
                                        onDone = {
                                            viewModel.clearActiveTransfer()
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.HOME) { inclusive = false }
                                            }
                                        },
                                        onOpenFiles = {
                                            viewModel.refreshLocalFiles()
                                            viewModel.clearActiveTransfer()
                                            navController.navigate(Routes.FILE_MANAGER)
                                        }
                                    )
                                }
                                composable(Routes.TRANSFER_FAILURE) {
                                    TransferFailureScreen(
                                        state = activeTransfer,
                                        onRetry = {
                                            viewModel.startSending {
                                                navController.navigate(Routes.ACTIVE_TRANSFER) {
                                                    popUpTo(Routes.TRANSFER_FAILURE) { inclusive = true }
                                                }
                                            }
                                        },
                                        onDiagnostics = { navController.navigate(Routes.DEVICE_INFO) },
                                        onHome = {
                                            viewModel.clearActiveTransfer()
                                            navController.navigate(Routes.HOME)
                                        }
                                    )
                                }
                                composable(Routes.TRANSFER_QUEUE) {
                                    TransferQueueScreen(
                                        queue = queue,
                                        activeTransfer = activeTransfer,
                                        onOpenActive = { navController.navigate(Routes.ACTIVE_TRANSFER) },
                                        onCancelItem = viewModel::deleteTransferRecord,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.TRANSFER_HISTORY) {
                                    TransferHistoryScreen(
                                        transfers = transfers,
                                        onDeleteRecord = viewModel::deleteTransferRecord,
                                        onClearAll = viewModel::clearHistory,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.FILE_MANAGER) {
                                    FileManagerScreen(
                                        files = localFiles,
                                        duplicates = duplicates,
                                        caps = caps,
                                        onRefresh = viewModel::refreshLocalFiles,
                                        onScanDuplicates = viewModel::scanDuplicates,
                                        onOpenFile = { f ->
                                            viewModel.openPreview(f)
                                            navController.navigate(Routes.FILE_PREVIEW)
                                        },
                                        onQueueToSend = { f ->
                                            viewModel.addLocalFileToSend(f)
                                            navController.navigate(Routes.SEND)
                                        },
                                        onRenameFile = viewModel::renameLocalFile,
                                        onDeleteFile = viewModel::deleteLocalFile,
                                        onCompressAll = viewModel::compressLocalFiles,
                                        onExtractZip = viewModel::extractZipFile
                                    )
                                }
                                composable(Routes.FILE_PREVIEW) {
                                    FilePreviewScreen(
                                        file = previewFile,
                                        apkInfo = previewApk,
                                        onQueueToSend = { f ->
                                            viewModel.addLocalFileToSend(f)
                                            navController.navigate(Routes.SEND)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.DEVICE_INFO) {
                                    DeviceInformationScreen(
                                        caps = caps,
                                        fingerprint = viewModel.security.formatFingerprintGrouped(),
                                        onRefresh = viewModel::refreshCapabilities,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.GROUP_SHARING) {
                                    GroupSharingScreen(
                                        peers = peers,
                                        selectedReceiverIds = groupIds,
                                        selectedFiles = selectedFiles,
                                        onToggleReceiver = viewModel::toggleGroupReceiver,
                                        onStartGroupSend = {
                                            viewModel.startGroupSending {
                                                navController.navigate(Routes.ACTIVE_TRANSFER)
                                            }
                                        },
                                        onNavigate = { navController.navigate(it) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.PERFORMANCE) {
                                    PerformanceDashboardScreen(
                                        stats = stats,
                                        settings = settings,
                                        isBenchmarking = isBenchmarking,
                                        onRunStorageBenchmark = viewModel::runStorageBenchmark,
                                        onRunPeerBenchmark = viewModel::runPeerBenchmark,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.SECURITY_SETTINGS) {
                                    SecuritySettingsScreen(
                                        settings = settings,
                                        fingerprint = viewModel.security.formatFingerprintGrouped(),
                                        trustedDevices = trusted,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onUntrust = viewModel::untrustDevice,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.PRIVACY_SETTINGS) {
                                    PrivacySettingsScreen(
                                        settings = settings,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onClearHistory = viewModel::clearHistory,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(Routes.APP_SETTINGS) {
                                    SettingsHubScreen(
                                        settings = settings,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onNavigate = { navController.navigate(it) { launchSingleTop = true } }
                                    )
                                }
                                composable(Routes.ABOUT) {
                                    AboutNexShaRTScreen(onBack = { navController.popBackStack() })
                                }
                            }
                        }
                    }
                }

                // Global Receiver Consent Security Dialog
                pendingConsent?.let { req ->
                    AlertDialog(
                        onDismissRequest = { viewModel.respondToConsent(false) },
                        icon = { Icon(Icons.Rounded.Security, null, tint = glass.accentTertiary) },
                        title = { Text(tr("Incoming file", "ফাইল আসছে")) },
                        text = {
                            val code = req.peerFingerprint.uppercase().take(16).chunked(4).joinToString(" ")
                            Text(
                                (if (req.identityChanged) tr(
                                    "WARNING: this trusted device has a different security code.\n\n",
                                    "সতর্কতা: এই trusted ডিভাইসের security code বদলে গেছে।\n\n"
                                ) else "") +
                                    "${req.peerDeviceName} ${tr("wants to send:", "পাঠাতে চাচ্ছে:")}\n\n" +
                                    "${req.fileName}\n${Formatters.formatBytes(req.fileSizeBytes)}\n\n" +
                                    "${tr("Sender's security code", "প্রেরকের security code")}: $code\n" +
                                    if (req.pathSafe) "" else tr("The file name was cleaned.", "ফাইলের নাম পরিষ্কার করা হয়েছে।")
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                viewModel.respondToConsent(true)
                                navController.navigate(Routes.ACTIVE_TRANSFER)
                            }) {
                                Text(tr("Allow", "অনুমতি দিন"), color = glass.success)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.respondToConsent(false) }) {
                                Text(tr("Decline", "বাতিল"), color = glass.danger)
                            }
                        }
                    )
                }
            }
        }
        }
    }
}
