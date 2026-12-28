# WavePulse — Material 3 Expressive Wi-Fi Manager

[![Download APK](https://img.shields.io/badge/Download-APK%20v1.0.1%20(1.7%20MB)-006879?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.0.1.apk)
[![GitHub Release](https://img.shields.io/github/v/release/ksisodiya90/WavePulse?style=for-the-badge&color=4F54A6)](https://github.com/ksisodiya90/WavePulse/releases/tag/v1.0.1)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-006C51?style=for-the-badge&logo=android&logoColor=white)](#download--install)

A native Android Wi-Fi diagnostics, health monitoring, and local router management app crafted with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** (`androidx.compose.material3:material3:1.5.0-alpha18`).

---

## Download & Install

| Build | File | Size | Signatures | SHA-256 |
| --- | --- | --- | --- | --- |
| **Latest Release APK (v1.0.1)** | [`WavePulse-v1.0.1.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.0.1.apk) | **1.65 MB** (`1,732,576` B) | v1 + v2 + v3 | `ef2de3c1a9c12a2dee1bf727afcd44255edb0835245e283fc5a3d3e413807b69` |

- **Direct APK Download**: [Download `WavePulse-v1.0.1.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.0.1.apk)
- **GitHub File View**: [`releases/WavePulse-v1.0.1.apk`](https://github.com/ksisodiya90/WavePulse/blob/main/releases/WavePulse-v1.0.1.apk)
- **Release Notes**: [WavePulse v1.0.1](https://github.com/ksisodiya90/WavePulse/releases/tag/v1.0.1)
- **Source Code ZIP**: [Download main branch ZIP](https://github.com/ksisodiya90/WavePulse/archive/refs/heads/main.zip)

> **What changed in `v1.0.1`:** Switched from an unminified 20.8 MB debug APK (`v2`-only debug cert, 41 MB `classes.dex`) to a **1.65 MB (−91.7%)** R8 full-mode shrunk, resource-shrunk, `zipalign` 16 KB page-aligned **release APK** signed with **v1 + v2 + v3** schemes (`versionCode 2`, `debuggable=false`), fixing `"App not installed"` on stricter OEM Android installers and hardening security across the app.

### How to install on Android
1. Uninstall any older `WavePulse` debug build first (if installed), since release builds use a different signing certificate.
2. Tap **Download APK** above on your Android phone (Android 8.0 / API 26 or newer).
3. Open `WavePulse-v1.0.1.apk` and approve **Install unknown apps** if prompted.
4. Launch **WavePulse** and grant **Location / Nearby Wi-Fi Devices** permission when prompted so Android can expose your live SSID, BSSID, and nearby access points.

---

## Security & Hardening Standards

- **TLS-by-default Network Security Config**: `usesCleartextTraffic="false"` globally with system CA trust anchors; cleartext HTTP is permitted only for local private LAN router gateways (`192.168.x.1`, `10.0.x.1`, `172.16.0.1`, `localhost`, `router.local`, `openwrt.lan`).
- **Encrypted Credential Storage**: Router API tokens/passwords and saved Wi-Fi profile keys are encrypted at rest in DataStore using hardware-backed **Android Keystore AES-256-GCM** (`CryptoHelper`).
- **No Cloud Backup of Secrets**: `android:allowBackup="false"` plus explicit `backup_rules.xml` and `data_extraction_rules.xml` excluding `datastore/` and `sharedpref/`.
- **Safe Clipboard Handling**: Copied Wi-Fi keys set `ClipDescription.EXTRA_IS_SENSITIVE` on Android 13+ so passwords remain masked in clipboard previews. Guest and primary Wi-Fi passwords are masked by default with reveal toggles.
- **Injection & SSRF Guards**: Eliminated raw JSON string interpolation in favor of `kotlinx.serialization` builders; validated router hosts, HTTP(S) URLs (no embedded userinfo, no non-LAN HTTP), and MAC addresses; disabled redirect following (`instanceFollowRedirects = false`) on authenticated requests; capped HTTP response reads at 512 KB.
- **Release Integrity & Compatibility**: Signed with **v1 + v2 + v3** schemes (RSA-2048), `debuggable=false`, **R8 full-mode** shrinking & resource optimization, **16 KB ELF & ZIP page alignment** verified (`zipalign -c -P 16 4`), optional hardware feature flags (`wifi`, `location`, `gps`, `network`), and API-level guards checked by Android Lint (`PRIMITIVE_LOW_TICK` guarded at API 31+).
- **Zero Committed Secrets**: Release signing keys are read exclusively from environment variables (`WAVEPULSE_KEYSTORE_PATH`, `WAVEPULSE_KEYSTORE_PASSWORD`, `WAVEPULSE_KEY_ALIAS`, `WAVEPULSE_KEY_PASSWORD`) and never committed to git.

---

## Lossless Size Optimization (`20.8 MB → 1.65 MB`)

| Metric | `v1.0.0` (debug) | `v1.0.1` (release) | Reduction |
| --- | --- | --- | --- |
| **APK Size** | 20.84 MB | **1.65 MB** (`1,732,576` B) | **−91.7%** |
| **DEX Payload** | 11 files (66.1 MB raw) | **1 file (`3.11 MB` raw)** | **−95.3%** |
| **`resources.arsc`** | 488 KB | **20.7 KB** | **−95.7%** |
| **Packaged Entries** | 148 | **66** | **−55.4%** |

Optimizations applied with zero visual/functional loss: R8 full-mode dead-code stripping (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), `resourceConfigurations += listOf("en")`, stripping duplicate `META-INF` licenses/version metadata & `DebugProbesKt.bin`, and `optimizeReleaseResources` + 16 KB `zipalign`.

---

## Design & UX Highlights

- **Material 3 Expressive Design System**: `MaterialExpressiveTheme`, `MotionScheme.expressive()` spring physics, dynamic color (Material You) with **System / Light / Dark / AMOLED** modes, `MaterialShapes` morphing badges (`Cookie9Sided`, `Sunny`, `Gem`, `Pill`, `ClamShell`, `Diamond`), `CircularWavyProgressIndicator`, `LinearWavyProgressIndicator`, `LoadingIndicator`, and `HorizontalFloatingToolbar`.
- **Floating Top Bar & Floating Navigation Bar**: Translucent pill chrome with live SSID/band/dBm, `LIVE`/`HYBRID`/`DEMO` badge, theme cycle, spring-animated refresh, and press-scale haptic navigation.
- **Interactive Tactile Haptics (`WaveHaptics`)**: `Off`, `Subtle`, and `Expressive` modes with Android `VibrationEffect` compositions on navigation, switches, slider detents, speed test waves, scans, and block/remove alerts.

## Features Across 5 Screens

1. **Pulse**: Weighted 0–100 Wi-Fi Health Score gauge, live RSSI sparkline, 2×2 telemetry grid, smart optimization tips, 6-factor wavy breakdown, and link details.
2. **Devices**: Expressive `HorizontalFloatingToolbar` (`LAN Scan`, `Add`, `Sort`), live subnet host discovery & OUI vendor lookup, add/allow/remove/block, **per-device Download/Upload speed limit sliders (QoS)** with haptic detents & presets, parental pause timers, custom nicknames, Wake-on-LAN, and one-tap port scan.
3. **Analyze**: 2.4 GHz & 5 GHz switcher, overlapping RF bell-curve spectrum canvas, channel congestion star ratings, best-channel recommender with one-tap apply, and nearby AP list.
4. **Tools**: Animated speed test gauge (live HTTP probe + offline simulation fallback) with history, continuous Ping/Jitter/Loss monitor with outage log, 20-port TCP scanner, DNS lookup, and saved Wi-Fi QR cards.
5. **Config**: Pluggable Router Adapter (`Demo Simulator`, `OpenWrt ubus`, `Custom REST API`), connected Wi-Fi settings, Guest Wi-Fi + QR, parental pause schedules, system Wi-Fi shortcuts, and Theme/AMOLED/Dynamic Color/Haptics controls.

## Hybrid Control Architecture & REST Bridge Contract

| Adapter Mode | Badge | Behavior |
| --- | --- | --- |
| **Demo Simulator** | `DEMO` | Interactive stateful local router simulation (10 clients, traffic drift, blocking, QoS caps, pause timers, guest Wi-Fi, config). |
| **OpenWrt (`ubus`)** | `OPENWRT` | JSON-RPC `ubus` client for host hints, firewall MAC block rules, wireless read, and reboot. |
| **Custom REST API** | `API` | Connects to any local LAN bridge implementing the endpoints below. |

```http
GET    /health                   -> 200 OK
GET    /clients                  -> NetworkDevice[]
POST   /clients                  -> { "name": "...", "mac": "...", "category": "PHONE", "isGuest": false }
DELETE /clients/{mac}            -> 200 OK
POST   /clients/{mac}/block      -> { "blocked": true }
POST   /clients/{mac}/limit      -> { "downloadMbps": 25, "uploadMbps": 10 }
POST   /clients/{mac}/pause      -> { "minutes": 30 }
GET    /wifi/config              -> RouterWifiConfig
PUT    /wifi/config              -> RouterWifiConfig
POST   /router/reboot            -> 200 OK
```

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

### Verified Checks
- **Unit tests:** 9/9 passed (`HealthScoreCalculatorTest`, `ChannelAnalyzerTest`, `NetworkFormattersTest`, `DemoRouterAdapterTest`).
- **Lint:** `lintDebug` (0 errors) and `lintVitalRelease` passed.
- **Signatures & alignment:** `apksigner verify --min-sdk-version 21` (v1 + v2 + v3 verified) and `zipalign -c -P 16 4` passed.
