# WavePulse — Material 3 Expressive Wi-Fi Manager

[![Download APK](https://img.shields.io/badge/Download-APK%20v1.0.0-006879?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.0.0-debug.apk)
[![GitHub Release](https://img.shields.io/github/v/release/ksisodiya90/WavePulse?style=for-the-badge&color=4F54A6)](https://github.com/ksisodiya90/WavePulse/releases/tag/v1.0.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-006C51?style=for-the-badge&logo=android&logoColor=white)](#download--install)

A native Android Wi-Fi diagnostics, health monitoring, and local router management app crafted with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** (`androidx.compose.material3:material3:1.5.0-alpha18`).

---

## Download & Install

| Build | File | Size | SHA-256 |
| --- | --- | --- | --- |
| **Latest Debug APK (v1.0.0)** | [`WavePulse-v1.0.0-debug.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.0.0-debug.apk) | ~20 MB | `76fa8909ec733e22c12eb537de2e2c27e804e1f41dee02d16d680e50a6c5b7b4` |

- **Direct APK Download**: [Download `WavePulse-v1.0.0-debug.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v1.0.0-debug.apk)
- **GitHub File View**: [`releases/WavePulse-v1.0.0-debug.apk`](https://github.com/ksisodiya90/WavePulse/blob/main/releases/WavePulse-v1.0.0-debug.apk)
- **Release Notes**: [WavePulse v1.0.0](https://github.com/ksisodiya90/WavePulse/releases/tag/v1.0.0)
- **Source Code ZIP**: [Download main branch ZIP](https://github.com/ksisodiya90/WavePulse/archive/refs/heads/main.zip)

### How to install on Android
1. Tap the **Download APK** button above on your Android phone (Android 8.0 / API 26 or newer).
2. Open the downloaded `WavePulse-v1.0.0-debug.apk` file.
3. If prompted, allow **Install unknown apps** for your browser or file manager.
4. Launch **WavePulse** and grant **Location / Nearby Wi-Fi Devices** permission when prompted so Android can expose your live SSID, BSSID, and nearby access points.

> **Note:** This APK is signed with the standard Android debug key for easy testing and sideloading.

---

## Design & UX Highlights

- **Material 3 Expressive Design System**
  - `MaterialExpressiveTheme` paired with `MotionScheme.expressive()` spring physics.
  - Dynamic Color (**Material You**) on Android 12+ with **System**, **Light**, **Dark**, and pure-black **AMOLED** theme modes.
  - Expressive components: `MaterialShapes` morphing avatars/badges (`Cookie9Sided`, `Sunny`, `Gem`, `Pill`, `ClamShell`, `Diamond`), `CircularWavyProgressIndicator`, `LinearWavyProgressIndicator`, `LoadingIndicator`, and `HorizontalFloatingToolbar`.
- **Floating Top Bar & Floating Navigation Bar**
  - Translucent pill-shaped **Floating Top Bar** displaying live SSID, band/channel/dBm, clickable `LIVE` / `HYBRID` / `DEMO` badge, quick theme toggle, and spring-animated refresh.
  - Capsule **Floating Navigation Bar** with bouncy pill indicators, press-scale spring animations, and unread device indicator.
- **Interactive Tactile Haptics (`WaveHaptics`)**
  - Supports **Off**, **Subtle**, and **Expressive** intensity modes.
  - Uses Android `VibrationEffect` compositions on navigation selections, switches, speed-limit slider detents, speed test waves, scans, and block/remove alerts.

---

## Features Across 5 Screens

1. **Pulse (Wi-Fi Health Dashboard)**
   - Weighted **0–100 Health Score** hero gauge with 6-factor wavy breakdown (Signal Strength, Latency & Jitter, Channel Airwave, Link Throughput, Packet Stability, Security).
   - Live RSSI pulse sparkline, 2×2 telemetry grid, smart optimization recommendations, and full link info (IP, gateway, subnet, DNS, BSSID, standard).
2. **Devices (Connected Client Manager)**
   - Expressive `HorizontalFloatingToolbar` for **LAN Scan**, **Add Device**, and **Traffic / A–Z Sort**.
   - Real local subnet discovery + ARP/OUI vendor identification (Apple, Google, Samsung, Sony, Raspberry Pi, TP-Link, Espressif, LG, Nintendo, Sonos, Roborock, Ubiquiti, etc.).
   - Add / allow / remove / block individual devices, search & filter chips (`All`, `Online`, `Limited`, `Paused`, `Blocked`, `Guest`).
   - **Per-device Download & Upload speed limit sliders (QoS)** with haptic detents and quick presets (`Unlimited`, `5`, `15`, `25`, `50`, `100` Mbps).
   - Focus / parental pause timers (`15m`, `30m`, `1h`, `2h`), custom nicknames, **Wake-on-LAN** magic packets, and one-tap port scan.
3. **Analyze (Channel & Spectrum Analyzer)**
   - Interactive **2.4 GHz & 5 GHz** band switcher.
   - Custom Canvas **overlapping RF bell-curve spectrum visualizer**.
   - Channel congestion star ratings (accounting for overlapping channel bleed across 2.4 GHz channels) + **Best-Channel Recommender** with one-tap router apply.
   - Nearby AP list with dBm signal bars, width (`20/40/80/160 MHz`), BSSID, and security status.
4. **Tools (Diagnostics & QR Sharing)**
   - **Speed Test**: Animated wavy speedometer, live HTTP probe with offline simulation fallback, waveform sparkline, and persisted history.
   - **Ping & Jitter Monitor**: Continuous RTT bar graph (`1.1.1.1`, `8.8.8.8`, gateway, or custom host), packet loss calculation, and automatic **Outage Log**.
   - **TCP Port Scanner**: Scans 20 common LAN services with open/closed status and latency.
   - **DNS Lookup**: Measures resolver timing and displays IPv4/IPv6 answers.
   - **Saved Wi-Fi QR Profiles**: Generates real scannable `WIFI:T:...;S:...;P:...;;` QR codes via ZXing.
5. **Config (Connected Wi-Fi & Router Control)**
   - Router Adapter switcher (`Demo Simulator`, `OpenWrt ubus`, `Custom REST API`).
   - Connected Wi-Fi configuration: SSID, password reveal, security (`WPA3-SAE / WPA2`, `WPA2-PSK`, `Open`), 2.4/5 GHz channel & width, TX power slider, DNS presets (Cloudflare/Google/Quad9), Band Steering, hidden SSID, WMM, UPnP, and router reboot.
   - **Guest Wi-Fi** toggle, isolation, speed cap, and Guest QR sharing.
   - **Parental Pause Schedules** (persisted nightly/focus schedules).
   - Android System Wi-Fi/Network settings shortcuts + Appearance & Haptics controls.

---

## Hybrid Control Architecture

Stock non-rooted Android prevents apps from directly disconnecting other LAN devices, enforcing per-client bandwidth limits, or rewriting router SSID/channel settings. WavePulse solves this transparently via a pluggable `RouterAdapter`:

| Adapter Mode | Badge | Behavior |
| --- | --- | --- |
| **Demo Simulator** | `DEMO` | Fully interactive stateful router simulation with 10 devices, live traffic drift, MAC allow/block, QoS caps, pause timers, guest Wi-Fi, and config persistence. |
| **OpenWrt (`ubus`)** | `OPENWRT` | Real HTTP JSON-RPC `ubus` client targeting `http://<router>/ubus` for host hints, firewall MAC block rules, wireless read, and reboot. |
| **Custom REST API** | `API` | Connects to any local bridge (UniFi proxy, ASUS Merlin, Home Assistant, Python/Node agent) implementing the contract below. |

When running on a physical Android phone with location/nearby Wi-Fi permissions granted, WavePulse reads **real live OS telemetry** (`WifiManager`, `ConnectivityManager`, nearby AP scans, subnet probes, Wake-on-LAN, port scans, DNS lookups, and HTTP speed test).

### Custom REST Bridge Contract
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

---

## Build & Test from Source

Requires **JDK 17+** and **Android SDK 35** (`compileSdk = 35`, `minSdk = 26`).

```bash
git clone https://github.com/ksisodiya90/WavePulse.git
cd WavePulse
./gradlew testDebugUnitTest assembleDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

### Verified Unit Tests (8 passing)
- `HealthScoreCalculatorTest` — weighted scoring and recommendation tips
- `ChannelAnalyzerTest` — 2.4 GHz overlap scoring & frequency-to-band mapping
- `NetworkFormattersTest` — MAC/IPv4 validation & Wi-Fi QR escaping
- `DemoRouterAdapterTest` — device CRUD, speed limits, pause timers, blocking & config updates
