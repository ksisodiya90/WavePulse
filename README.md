# WavePulse — Local-First Material 3 Expressive Wi-Fi Manager

[![Download APK](https://img.shields.io/badge/Download-APK%20v2.0.0%20(1.72%20MB)-006879?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v2.0.0.apk)
[![GitHub Release](https://img.shields.io/github/v/release/ksisodiya90/WavePulse?style=for-the-badge&color=4F54A6)](https://github.com/ksisodiya90/WavePulse/releases/tag/v2.0.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-006C51?style=for-the-badge&logo=android&logoColor=white)](#download--install)

A native, local-first Android Wi-Fi diagnostics, RF analysis, LAN inventory, and router management workbench built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** (`androidx.compose.material3:material3:1.5.0-alpha18`).

**100% live data — zero demo/simulated fallbacks.** WavePulse reads your connected Wi-Fi directly from Android OS APIs, stores snapshots/heatmaps/inventory locally in SQLite, discovers LAN devices via mDNS/UPnP/subnet probing, and connects to real router APIs when configured. Cloud speed testing (`speed.cloudflare.com`) is strictly opt-in.

---

## Download & Install

| Build | File | Size | Signatures | SHA-256 |
| --- | --- | --- | --- | --- |
| **Latest Release APK (v2.0.0)** | [`WavePulse-v2.0.0.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v2.0.0.apk) | **1.72 MB** (`1,798,427` B) | v1 + v2 + v3 | `ea924f39d8fdaa3e6117c04f7026a35e85a0c3fa13c58a283e60f1ebedca2257` |

- **Direct APK Download**: [Download `WavePulse-v2.0.0.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v2.0.0.apk)
- **GitHub File View**: [`releases/WavePulse-v2.0.0.apk`](https://github.com/ksisodiya90/WavePulse/blob/main/releases/WavePulse-v2.0.0.apk)
- **Release Notes**: [WavePulse v2.0.0](https://github.com/ksisodiya90/WavePulse/releases/tag/v2.0.0)
- **Source Code ZIP**: [Download main branch ZIP](https://github.com/ksisodiya90/WavePulse/archive/refs/heads/main.zip)

### Important Android Setup (for live SSID, BSSID & AP Scans)
1. Install `WavePulse-v2.0.0.apk` (`versionCode 4` — upgrades cleanly over `v1.0.1` and `v1.1.0`; uninstall `v1.0.0-debug` if previously installed).
2. Grant **Precise Location** permission when prompted (`ACCESS_FINE_LOCATION` + `NEARBY_WIFI_DEVICES`).
3. Keep your phone's **Location Services toggle** turned **ON** — Android 10–16 hides SSID, BSSID, and nearby AP scan results when Location is disabled.
4. Optional: in **Developer Options**, enable **Wi-Fi scan throttling** override for continuous local testing (shortcut included in **Analyze** and **Config**).

---

## What's New in `v2.0.0` (4-Pillar Local-First Workbench)

### 1. Local-First Architecture & Privacy
- **Native SQLite History (`WavePulseDatabase`)**: Offline tables for RSSI/SSID/BSSID snapshots (capped at 1,500), roaming handoff events (200), persistent device inventory, floor-plan heatmap pins, and config audit entries (50).
- **Passphrase-Encrypted Backup Export/Import (`EncryptedBackupManager`)**: Uses `PBKDF2WithHmacSHA256` (120,000 iterations, 16-byte random salt) + **AES-256-GCM** (`WAVEPULSE_ENC_V1`) via Android SAF document picker (`.wpb`), plus a one-tap **Clear Local History** action.
- **Expanded Offline OUI & Fingerprinting**: Bundled **130+ IEEE OUI** vendor prefixes with locally administered randomized MAC detection (`OuiVendorLookup`) and offline OS/device-type fingerprinting (`DeviceFingerprinter`) from open TCP ports, banners, and gateway state.
- **OS Permission & Throttle Awareness**: Surfaces live rolling 2-minute active scan budget (`X / 4`, countdown to next slot), Location permission/toggle status, and a direct **Developer Options** shortcut.

### 2. Wi-Fi Scanning & Diagnostics
- **Multi-Band & Modern PHY**: Live **2.4 GHz, 5 GHz, and 6 GHz** (PSC channel analysis) with `802.11be/ax/ac/n/legacy` standards and `20–320 MHz` channel widths.
- **RF, Interference & Information Elements (`IeDecoder`)**: Multi-AP **RSSI vs. Time** chart, separate **co-channel (CCI)** vs. **adjacent-channel (ACI)** overlap counts, **IE 11 BSS Load** channel utilization, and tap-to-inspect decoded 802.11 IEs (`RSN` ciphers/AKM/TKIP/PMF, `11r` Mobility Domain, `11k` RM Enabled, `11v` BSS Transition, and `IE 221` WPS).
- **Security & Roaming Audit (`SecurityAuditor`)**: Flags Open/WEP networks, TKIP, WPS exposure, missing PMF, mixed-security rogue AP/evil-twin candidates, multi-vendor SSIDs, sticky clients (≥10 dB stronger peer BSSID while RSSI ≤ −72 dBm), and logs roaming handoffs.
- **Floor-Plan Heatmap**: Interactive tap-to-pin signal strength canvas persisted in SQLite.
- **Local Throughput, Traceroute & Diagnostics**: Gateway HTTP and raw **TCP sink / mini-iPerf** LAN throughput tests without external speed-test servers, gateway-first Ping/Jitter/Loss monitor, TTL **Traceroute**, 20-port TCP scanner, and DNS lookup. External Cloudflare speed testing is **opt-in** and clearly labeled.

### 3. Configuring Local Wi-Fi Settings
- **Client / OS Controls**: One-tap Wi-Fi Panel (`Settings.Panel.ACTION_WIFI`), Wi-Fi Settings, Developer Options, and **`WifiNetworkSuggestion`** OS profile suggestions.
- **Router Config Workflows**: Least-congested channel recommender (`1/6/11` on 2.4 GHz, DFS-aware 5 GHz, PSC 6 GHz), **dry-run diff preview** before apply, copyable guided **OpenWrt UCI** CLI and **REST JSON** templates (passwords redacted, SSID shell-escaped), and **Config Audit & Rollback** history.

### 4. Configuring Connected Devices
- **Persistent Inventory & Metadata**: Combines mDNS (`NsdManager`), UPnP/SSDP multicast, and IPv4 subnet discovery with editable local SQLite nicknames, manual MAC overrides, notes, category icons, Trusted/Untrusted status, static DHCP notes, and VLAN notes.
- **Direct Actions**: Wake-on-LAN, open local Web UI, SSH, RTSP, and TCP port scanner.
- **Router-Backed Policies**: Pause internet, block unknown MACs, and bandwidth limits route through **OpenWrt (`ubus`)** or **Custom REST API** adapters when linked.

### Practical Reality Check
On unrooted Android 10–16 devices, the OS blocks `/proc/net/arp`, throttles Wi-Fi scans (`4 / 2 min`), hides SSID/BSSID when Location is off, and cannot directly kick clients, assign DHCP/VLANs, or shape bandwidth for other LAN devices. Those policy actions require linking a compatible gateway/router API (such as OpenWrt `ubus` or a Custom REST bridge). Consumer routers without APIs fall back to honest disclosures, guided UCI/JSON templates, and the **Open Router Admin** shortcut.

---

## Security & Hardening Standards

- **TLS-by-default Network Security Config**: `usesCleartextTraffic="false"` globally with system CA trust anchors; HTTP allowed only for private LAN router gateways (`192.168.*`, `10.0.*`, `172.16.0.1`, `localhost`, `router.local`, `openwrt.lan`).
- **Encrypted Credentials & Redacted Audit Log**: Router tokens and saved Wi-Fi keys are encrypted at rest in DataStore with **Android Keystore AES-256-GCM** (`CryptoHelper`). Config audit snapshots in SQLite redact `password` and `guestPassword` before saving (`ConfigDiffEngine.redactSecrets`), and rollback retains active in-memory credentials. Plaintext SQLite stores only RF/inventory/heatmap metadata; optional `.wpb` exports use PBKDF2 + AES-256-GCM.
- **No Secret Backups**: `android:allowBackup="false"` + `backup_rules.xml` & `data_extraction_rules.xml` excluding `datastore/` and `sharedpref/`.
- **Safe Clipboard, Templates & Parsing**: Android 13+ `EXTRA_IS_SENSITIVE` clipboard flag on Wi-Fi keys; masked primary & guest passwords; POSIX single-quote escaping + CR/LF stripping in generated OpenWrt UCI snippets; password redaction in JSON templates; `kotlinx.serialization` everywhere; SSRF guard on SSDP `LOCATION` XML fetches; bounded HTTP reads; and disabled redirects on authenticated requests.
- **Release Integrity**: **v1 + v2 + v3** RSA-2048 signatures (`debuggable=false`), R8 full-mode shrinking (**1.72 MB**, zero missing rules), **16 KB page alignment** (`zipalign -c -P 16 4`), optional hardware features, and zero committed signing keys or `.env` files.

---

## Features Across 5 Screens

1. **Pulse**: Real Wi-Fi Health Score gauge, live RSSI pulse sparkline, 2×2 telemetry grid, smart tips, 6-factor wavy breakdown, full OS/DHCP/IPv6 details, and **Open Router Admin**.
2. **Devices**: Expressive `HorizontalFloatingToolbar` (`LAN Scan`, `Add`, `Sort`), Trusted/Untrusted filters, mDNS + UPnP + subnet discovery with OS fingerprint/open-port/VLAN chips, Wake-on-LAN, Web UI/SSH/RTSP/Port actions, editable SQLite metadata, and router-backed access controls.
3. **Analyze**: 2.4 / 5 / 6 GHz tabs, OS scan-budget card + Dev Options shortcut, Security & Roaming Audit, multi-AP RSSI vs. Time chart, CCI/ACI + BSS Load channel ratings, tap-to-inspect IE modal, interactive tap-to-pin SQLite Heatmap, and Roaming Handoff Log.
4. **Tools**: Local LAN Throughput (Gateway HTTP / TCP Sink), gateway-first Ping/Jitter/Loss monitor, TTL Traceroute, 20-port TCP scanner, DNS lookup, opt-in Cloudflare HTTPS speed test, and saved Wi-Fi QR cards.
5. **Config**: Router bridge (`No Router API`, `OpenWrt ubus`, `Custom REST API`), Wi-Fi Panel / Settings / Dev Options shortcuts, `Suggest Profile to OS`, dry-run diff preview with UCI/JSON templates, Config Audit & Rollback, Encrypted Backup export/import (`.wpb`), and Theme/AMOLED/Dynamic Color/Haptics controls.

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
