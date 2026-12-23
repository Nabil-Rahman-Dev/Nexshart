# NexShaRT — Ultra-Fast Offline File Transfer

- **Application Name:** NexShaRT
- **Package Name:** `com.nabil.nexshart`
- **Developer / Owner:** Nabil Rahman
- **Brand:** NexBrand
- **Copyright:** © 2026 Nabil Rahman. All Rights Reserved.

## Overview
NexShaRT is a privacy-first, 100% offline peer-to-peer Android file transfer application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room Database**, **CameraX + ZXing**, and the **NexShaRT Transfer Engine (NSTE)** over the **NXRT v1** framed binary TCP protocol.

No cloud servers, accounts, mobile data, or Internet access are required. All file payloads travel directly between local peers with explicit receiver consent and SHA-256 verification.

## Architecture
- `com.nabil.nexshart.core.designsystem` — Liquid Glass dark/light theme, dynamic accent presets, bundled typography (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`), progress ring, sparkline graph, chunk matrix visualizer.
- `com.nabil.nexshart.core.database` — Local-only Room database (`TransferEntity`, `TransferChunkEntity`, `DeviceEntity`, `TrustedDeviceEntity`, `TransferSessionEntity`, `FileMetadataEntity`, `TransferStatisticsEntity`, `AppSettingsEntity`).
- `com.nabil.nexshart.core.security` — `PathValidator` (traversal & Zip Slip protection), `HashVerifier` (streaming SHA-256), `SessionSecurityManager` (ECDSA fingerprint, `SecureRandom` tokens, replay nonce window, TLS with certificate pinning).
- `com.nabil.nexshart.core.network` — `OfflineDiscoveryManager` (NSD/mDNS `_nexshart._tcp.`, Wi-Fi Direct, BLE advertiser/scanner, Local-Only Hotspot, Manual IP probe), `DeviceTelemetry`, `QrCodeEngine`.
- `com.nabil.nexshart.core.intelligence` — Deterministic offline file categorization, duplicate scanner (size + SHA-256), safe read-only APK inspector, and Zip-Slip-safe archive compression/extraction.
- `com.nabil.nexshart.transfer.protocol` — NXRT v1 framed binary TCP protocol with CRC32 checksum verification.
- `com.nabil.nexshart.transfer.engine` — Streaming chunked TCP transfer engine with pause/resume/cancel, receiver consent gating, atomic `.nxpart` completion, offline peer messaging, clipboard sharing, and live peer benchmarking.
- `com.nabil.nexshart.transfer.benchmark` — Smart ETA Engine with genuine local storage write benchmarking and adaptive chunk/stream sizing.
- `com.nabil.nexshart.transfer.service` — `dataSync` Foreground Service with persistent progress notifications and Pause/Resume/Cancel controls.
- `com.nabil.nexshart.ui` — Complete 26-screen adaptive Jetpack Compose UI (`NavigationBar` on phones, `NavigationRail` on wide screens).

## Permissions
- **Local Networking:** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` (local sockets & mDNS only — zero cloud dependency).
- **Nearby Radios:** `NEARBY_WIFI_DEVICES` (`neverForLocation`, API 33+), `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT`/`BLUETOOTH_ADVERTISE` (API 31+), legacy `ACCESS_FINE_LOCATION` (capped at `maxSdkVersion="32"`).
- **QR Pairing Camera:** `CAMERA` (optional hardware, requested strictly on QR Scanner).
- **Background Transfers:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS`, `WAKE_LOCK`.
- **Zero Broad Storage Permissions:** Files and media are selected exclusively via Android Photo Picker and Storage Access Framework (SAF). No `REQUEST_INSTALL_PACKAGES` or `QUERY_ALL_PACKAGES` is declared.

## GitHub Actions
Every push builds a debug APK. Download it from the Actions tab, under the run's artifacts (`nexshart-debug-apk`).

## Experimental Notes
- Multi-receiver group distribution executes sequentially across selected peers.
- Wi-Fi 6/6E/7 link capability reporting and Local-Only Hotspot behavior vary across Android OEMs and OS versions.
- Actual throughput depends on device radio hardware, interference, storage speed, and thermal state; Smart ETA always marks unmeasured baselines explicitly.

## Build & Test
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
