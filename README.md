# WavePulse — Material 3 Expressive Live Wi-Fi Manager

[![Download APK](https://img.shields.io/badge/Download-APK%20v1.1.0%20(1.7%20MB)-006879?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.1.0.apk)
[![GitHub Release](https://img.shields.io/github/v/release/ksisodiya90/WavePulse?style=for-the-badge&color=4F54A6)](https://github.com/ksisodiya90/WavePulse/releases/tag/v1.1.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-006C51?style=for-the-badge&logo=android&logoColor=white)](#download--install)

A native Android Wi-Fi diagnostics, health monitoring, and local router management app crafted with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** (`androidx.compose.material3:material3:1.5.0-alpha18`).

**100% live data — zero demo/simulated fallbacks.** WavePulse reads your real connected Wi-Fi directly from Android OS APIs, discovers real devices on your LAN via mDNS, UPnP/SSDP, and subnet probing, runs real HTTPS speed tests, and connects to real router APIs when configured.

---

## Download & Install

| Build | File | Size | Signatures | SHA-256 |
| --- | --- | --- | --- | --- |
| **Latest Release APK (v1.1.0)** | [`WavePulse-v1.1.0.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.1.0.apk) | **1.65 MB** (`1,732,746` B) | v1 + v2 + v3 | `c3cf45ee6338ad34db43f956b27509b3c3201ecaaded4dabde9c244013e8400d` |

- **Direct APK Download**: [Download `WavePulse-v1.1.0.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.1.0.apk)
- **GitHub File View**: [`releases/WavePulse-v1.1.0.apk`](https://github.com/ksisodiya90/WavePulse/blob/main/releases/WavePulse-v1.1.0.apk)
- **Release Notes**: [WavePulse v1.1.0](https://github.com/ksisodiya90/WavePulse/releases/tag/v1.1.0)
- **Source Code ZIP**: [Download main branch ZIP](https://github.com/ksisodiya90/WavePulse/archive/refs/heads/main.zip)

### Important Android Setup (for real Wi-Fi SSID, BSSID & AP Scans)
1. Install `WavePulse-v1.1.0.apk` (upgrades cleanly over `v1.0.1` — uninstall `v1.0.0-debug` if you had it).
2. Grant **Precise Location** permission when prompted (`ACCESS_FINE_LOCATION` + `NEARBY_WIFI_DEVICES`).
3. Make sure your phone's **Location Services toggle** is turned **ON** — Android 10–16 hides SSID, BSSID, and nearby AP scan results whenever Location is off.

---

## What Changed in `v1.1.0` (Zero Demo Mode)

- **Removed all demo/simulated data & fallbacks**: Deleted `DemoRouterAdapter`, fake connected Wi-Fi fallback, fake nearby AP list, fake seeded speed tests/outages/schedules/passwords, and simulated ping/speed-test fallbacks.
- **Unredacted Live Wi-Fi Info (`AndroidWifiMonitor`)**: Uses `ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO)` on Android 12+ (API 31+) to receive live SSID, BSSID, RSSI, signal bars (`0–4`), Tx/Rx & max supported link speed, frequency, channel, band (2.4/5/6 GHz), Wi-Fi standard, security type, IPv4, IPv6, subnet mask/prefix length, gateway IP, DHCP server, lease duration, DNS servers, captive-portal/validation flags, and real channel width matched from live `ScanResult`s.
- **Fresh Scan Completion Receiver**: Listens for `WifiManager.SCAN_RESULTS_AVAILABLE_ACTION` and shows honest notices when Android throttles active scans (4 per 2 min) or when Location permission/toggle is off.
- **Real Multi-Protocol LAN Discovery (`LanScanner`)**: Combines Android **`NsdManager` (mDNS/DNS-SD)**, **UPnP/SSDP multicast (`239.255.255.250:1900`)** with SSRF-guarded XML descriptor parsing, concurrent **IPv4 subnet sweep + reverse DNS**, and a read-only **router gateway HTTP banner probe**. Never invents fake MAC addresses when Android 10+ hides `/proc/net/arp`.
- **Real HTTPS Speed Test & Ping**: Measures real latency/jitter against `1.1.1.1`, real **10 MB HTTPS download** (`speed.cloudflare.com/__down`), and real **3 MB HTTPS upload** (`speed.cloudflare.com/__up`). Reports real errors if offline.
- **Honest Router Control + `Open Router Admin`**: Defaults to **`No Router API` (`LOCAL`)** with a one-tap **Open Router Admin (`http://<gateway>`)** shortcut, plus optional real **OpenWrt (`ubus`)** and **Custom REST API** adapters for blocking, allowlisting, QoS limits, guest Wi-Fi, and router reboot.

---

## Security & Hardening Standards

- **TLS-by-default Network Security Config**: `usesCleartextTraffic="false"` globally with system CA trust anchors; HTTP allowed only for private LAN router gateways (`192.168.*`, `10.0.*`, `172.16.0.1`, `localhost`, `router.local`, `openwrt.lan`).
- **Encrypted Storage**: Router tokens and saved Wi-Fi profile passwords encrypted at rest in DataStore with **Android Keystore AES-256-GCM** (`CryptoHelper`).
- **No Secret Backups**: `android:allowBackup="false"` + `backup_rules.xml` & `data_extraction_rules.xml` excluding `datastore/` and `sharedpref/`.
- **Safe Clipboard & UI**: Android 13+ `ClipDescription.EXTRA_IS_SENSITIVE` flag on copied Wi-Fi keys; masked primary & Guest Wi-Fi passwords with reveal toggles.
- **Injection / SSRF Guards**: `kotlinx.serialization` JSON builders everywhere, strict host/URL/MAC validation, disabled redirects on authenticated requests, SSRF guard on SSDP `LOCATION` descriptors, and bounded HTTP reads.
- **Release Integrity**: **v1 + v2 + v3** RSA-2048 signatures (`debuggable=false`), R8 full-mode shrinking (**1.65 MB**), **16 KB page alignment** (`zipalign -c -P 16 4`), optional hardware features, and zero committed signing keys.

---

## Features Across 5 Screens

1. **Pulse**: Real Wi-Fi Health Score gauge, live RSSI pulse sparkline, 2×2 telemetry grid, smart tips, 6-factor wavy breakdown, full OS/DHCP/IPv6 details, and **Open Router Admin**.
2. **Devices**: Expressive `HorizontalFloatingToolbar` (`LAN Scan`, `Add`, `Sort`), real mDNS + UPnP + subnet discovery with source badges (`This Phone`, `Gateway`, `mDNS`, `UPnP`, `Subnet`, `OpenWrt`), search/filters, Wake-on-LAN (with valid MAC), port scan shortcut, custom nicknames, and router-backed blocking/QoS/pause controls.
3. **Analyze**: 2.4 GHz & 5 GHz switcher, overlapping RF bell-curve spectrum canvas, channel star ratings, best-channel recommender, live AP list, and scan-throttle/permission notices.
4. **Tools**: Real Cloudflare HTTPS download/upload speed test + history, continuous Ping/Jitter/Loss monitor with outage log, 20-port TCP scanner, DNS lookup, and saved Wi-Fi QR cards.
5. **Config**: Router bridge (`No Router API`, `OpenWrt ubus`, `Custom REST API`), Open Router Admin shortcut, Wi-Fi/Guest/Schedule config, Android system Wi-Fi shortcuts, and Theme/AMOLED/Dynamic Color/Haptics controls.

## Build & Test from Source

Requires **JDK 17+** and **Android SDK 35** (`compileSdk = 35`, `minSdk = 26`).

```bash
git clone https://github.com/ksisodiya90/WavePulse.git
cd WavePulse
./gradlew testDebugUnitTest assembleDebug

# Signed, R8-shrunk release APK (supply your own keystore):
WAVEPULSE_KEYSTORE_PATH=/path/to/release.jks \
WAVEPULSE_KEYSTORE_PASSWORD=... \
WAVEPULSE_KEY_ALIAS=... \
WAVEPULSE_KEY_PASSWORD=... \
./gradlew assembleRelease
```
