# WavePulse — Local-First Material 3 Expressive Wi-Fi Manager

[![Download APK](https://img.shields.io/badge/Download-APK%20v2.7.1%20(1.84%20MB)-00E5FF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v2.7.1.apk)
[![GitHub Release](https://img.shields.io/github/v/release/ksisodiya90/WavePulse?style=for-the-badge&color=FF2E9F)](https://github.com/ksisodiya90/WavePulse/releases/tag/v2.7.1)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-006C51?style=for-the-badge&logo=android&logoColor=white)](#download--install)

A native, local-first Android Wi-Fi diagnostics, RF analysis, LAN inventory, and router management workbench built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** (`androidx.compose.material3:material3:1.5.0-alpha18`).

**100% live data — zero demo/simulated fallbacks.** WavePulse reads your connected Wi-Fi directly from Android OS APIs, stores snapshots/heatmaps/inventory locally in SQLite, discovers LAN devices via mDNS/UPnP/subnet probing, and connects to real router APIs when configured. Cloud speed testing (`speed.cloudflare.com`) is strictly opt-in.

---

## Download & Install

| Build | File | Size | Signatures | SHA-256 |
| --- | --- | --- | --- | --- |
| **Latest Release APK (v2.7.1)** | [`WavePulse-v2.7.1.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v2.7.1.apk) | **1.84 MB** (`1,929,442` B) | v1 + v2 + v3 | `ff8ba59e879f481fd7433259e53c83473ade5031feffbc40c6f2a83ace5a465b` |

- **Direct APK Download**: [Download `WavePulse-v2.7.1.apk`](https://github.com/ksisodiya90/WavePulse/raw/refs/heads/main/releases/WavePulse-v2.7.1.apk)
- **GitHub File View**: [`releases/WavePulse-v2.7.1.apk`](https://github.com/ksisodiya90/WavePulse/blob/main/releases/WavePulse-v2.7.1.apk)
- **Release Notes**: [WavePulse v2.7.1](https://github.com/ksisodiya90/WavePulse/releases/tag/v2.7.1)
- **Source Code ZIP**: [Download main branch ZIP](https://github.com/ksisodiya90/WavePulse/archive/refs/heads/main.zip)

### Important Android Setup (for live SSID, BSSID & AP Scans)
1. Install `WavePulse-v2.7.1.apk` (`versionCode 13` — upgrades cleanly over `v1.0.1`–`v2.7.0`; uninstall `v1.0.0-debug` if previously installed).
2. Grant **Precise Location** permission when prompted (`ACCESS_FINE_LOCATION` + `NEARBY_WIFI_DEVICES`).
3. Keep your phone's **Location Services toggle** turned **ON** — Android 10–16 hides SSID, BSSID, and nearby AP scan results when Location is disabled.
4. Optional: in **Developer Options**, enable **Wi-Fi scan throttling** override for continuous local testing (shortcut included in **Channels** and **Settings**).

---

## What's New in `v2.7.1` (JioFiber Connectivity & Diagnostic Fix)

- **Wi-Fi Interface Binding (`AndroidWifiMonitor.getWifiNetwork()`):** Binds all local JioFiber HTTP requests and TCP diagnostic probes directly to the connected `TRANSPORT_WIFI` `Network`, preventing mobile data, dual-network optimization, or Private DNS from misrouting local `192.168.x.x` traffic.
- **Smart Gateway IP Sync & Quick Chips:** Displays live `Phone IP` and `Detected Router IP`, automatically keeps unlinked `Router IP` synced to your real gateway (fixing stale `192.168.1.1`), adds 1-tap chips (`Detected`, `192.168.29.1`, `192.168.31.1`, `192.168.1.1`), and shows an amber warning with **`Use <gateway>`** whenever the entered IP doesn't match your phone's network.
- **Resilient Embedded HTTP Handling & Fallback:** Sends explicit `Content-Length` (`setFixedLengthStreamingMode`) with `Connection: close` instead of chunked encoding, strips pasted `http(s)://` URL prefixes (`normalizeHost`), adds `192.168.29.254` / `192.168.31.254` to the private LAN cleartext allowlist, falls back from `/SET_CGI` to `/platform.cgi` on dropped connections or HTTP `400/403/404/405/500/501`, and reports exact redirect targets or network exception causes.
- **Built-In `Test Connection (Diagnostic)` Panel:** Runs unauthenticated TCP `80`/`443` + `GET /`, `/platform.cgi`, and `/SET_CGI` checks (auto-run on JioFiber reachability failure) with a 1-tap **Copy** button and zero credentials included.
- **Tests:** **31/31** unit tests passing (`JioFiberRouterAdapterTest` expanded to 6 tests).

---

## Included from `v2.7.0` (Direct Native JioFiber Login)

- **Native `JioFiberRouterAdapter` (`GET_CGI` / `SET_CGI` + `platform.cgi` fallback):** Sign in right inside **Router → Login** using your JioFiber router IP (`192.168.29.1` auto-filled), username (`admin`), and password — no browser login required. Automatically handles `409 Active Session` conflicts via `ForcedLogin` and falls back to `platform.cgi` client tables on firmware builds without JSON CGI.
- **Real In-App JioFiber Controls:** View live connected devices across CAP & Mesh nodes (`Topology` with band & signal), rename devices directly on the router (`Rename`), read and update Wi-Fi Name & Password (`SSIDGet` / `SSIDPSKSet`), and reboot your router (`factoryDefault.html` CSRF flow). Credentials stay encrypted at rest via Android Keystore (`CryptoHelper`) and are only sent to your private LAN gateway — zero Jio cloud requests.
- **Direct Login First + Honest Shortcuts:** Moved **Direct Router Login** (`JioFiber` · `OpenWrt` · `Custom API`) straight to the top of **Router → Login** with inline progress and error feedback, only persisting credentials after a verified login. Because JioFiber's local JSON API does not expose MAC Filter, per-device speed caps, channel width, or guest AP on/off toggles, added 1-tap deep-link shortcuts right into the exact built-in router pages (`accessPoints.html`, `bandwidthProfiles.html`, `radioBasicConfig24GHz.html`, `radioBasicConfig5GHz.html`, `lanDhcpLeasedClients.html`).
- **Tests & Polish:** Added `JioFiberRouterAdapterTest` (**30/30** unit tests passing), fixed `Logout` icon deprecation (`AutoMirrored`), and ensured `pollSnapshot()` treats any successful router response as online.

---

## Included from `v2.6.0` (Unified Router Control Center)

- **One Main `Router` Tab (`[ Home · Router · Channels · Tools ] ( Speed )`):** Consolidated router login, connected devices, Wi-Fi settings, guest Wi-Fi blocking, pause schedules, and reboot controls into one clean tab with 4 focused sub-sections (**`Login` · `Devices` · `Wi-Fi` · `Guest`**), live device count badge, and a prominent **Manage Router** tile on **Home**. Duplicate forms removed from **Settings**.
- **Smart Router Login Guide (`RouterLoginGuide`):** Auto-detects router brand from live gateway IP, HTTP banner, and BSSID OUI (including **JioFiber**, **Airtel/Nokia/Huawei/ZTE**, **TP-Link**, **Netgear**, **D-Link**, **Tenda**, **ASUS**, **OpenWrt/LuCI**, **GL.iNet**, **UniFi**), showing exact admin URL, copyable common User ID, router-sticker password hint, and step-by-step login instructions.
- **Hardened Built-In Admin Portal (`RouterWebPortalDialog`):** Opens your router's real admin page **right inside WavePulse** with 1-tap copy helper chips (`Copy URL`, `Copy User`, `Open in Browser`). Strictly locked to the connected private LAN gateway host — blocks external sites, disables file/content/geo access, and never silently bypasses TLS certificate errors.
- **Real OpenWrt & REST API Upgrades:** Added real `updateWifiConfig` (auto-discovers `wifi-iface` / radio / guest sections via `ubus`) and `setGuestWifiEnabled` for **OpenWrt** and **Custom REST** bridges (`POST /wifi/guest`), plus **Disconnect/Reconnect**, **Pause**, **Speed Limits**, **Wake-on-LAN**, and **Auto-Pick Least-Crowded Channel** — hiding unnecessary technical clutter behind collapsible toggles.

---

## Included from `v2.5.1` (Hotfix: Cyber Theme & HUD/Console Crash Fix)

- **Fixed Negative Corner-Radius Crash:** Switching from **Rounded** (`22–30.dp`) to **HUD** / **Console** (`2–8.dp` / `0.dp` pressed) caused M3 Expressive's underdamped `fastSpatialSpec` (`dampingRatio = 0.6f`, `9.48%` overshoot) to drive animated corner radii below `0.dp`, throwing `IllegalArgumentException: Corner size in Px can't be negative`. Replaced all animated corner/elevation/padding springs with critically damped (`Spring.DampingRatioNoBouncy`) springs and explicit `.coerceAtLeast(0.dp)` clamping.
- **Fixed Cold-Start Theme Flash & Relaunch Crash Loop:** Added `preferencesLoaded` gating so the UI renders straight into your saved theme and layout once DataStore emits instead of starting on default `Expressive / Rounded` and springing on every boot.
- **Smoother, Safer Theme Switching:** Memoized `styleConfig` and `typography` inside `WavePulseTheme` to cut per-frame GC/recomposition churn during color cross-fades; automatically clears `neonBorderGlow` when returning to **Expressive**; guarded HUD corner bracket lengths and `ScanlinesOverlay` canvas bounds/alpha; added 4 regression tests in `ThemeStyleStabilityTest` (**20/20** unit tests passing).

---

## Included from `v2.5.0` (Cyber / Neon Themes, HUD & Console Styles)

- **7 Visual Color Themes** in **Settings → Look, Themes & Cyber Style** (horizontal obsidian swatch gallery with smooth animated color cross-fades):
  - **Expressive** (default Material You / Light / Dark / Pure Black)
  - **Neon Pink** (synthwave magenta `#FF2E9F` & electric cyan `#00FFF0` on midnight indigo)
  - **Watchdog** (ctOS cyan `#00E5FF` & breach coral `#FF3B6B` on deep obsidian)
  - **Terminal Green** (classic phosphor `#00FF41` & acid lime `#A9FF00`)
  - **Amber CRT** (IBM 3278 monochrome amber `#FFB000` glow)
  - **Red Alert** (tactical crimson `#FF2A4B` & acid hazard yellow `#FFE600`)
  - **Ghost Blue** (arctic ice `#40C4FF` & ultraviolet `#7C4DFF`)
- **3 Switchable Interface Styles**: **`Rounded`** (soft M3 Expressive pills & curves), **`HUD`** (sharp tactical frames, corner reticle brackets, radar-ticked gauge, uppercase monospace headers), and **`Console`** (compact full-monospace CLI layout).
- **Cyber FX Toggles & Real Watchdog Live Console**: Optional non-blocking **CRT Scanlines Overlay**, **Neon Border Glow** hairline borders across cards/bars/docks, and a **Watchdog Live Console** on **Home** showing real timestamped Wi-Fi, AP scan, LAN discovery, DNS benchmark, speed test, port scan, Wake-on-LAN, and router events — zero fake telemetry.

---

## Included from `v2.4.0` (Detached Circular Speed Button & Circular Reveal)

- **4-Tab Floating Pill + Big Circular Speed Button**: Bottom dock now floats **`Home` · `Devices` · `Channels` · `Tools`** inside a sleek pill on the left, with a detached **62 dp circular primary Speed button** as the last button on the right (with live spinner when a test runs and spring press feedback).
- **True Circular Reveal & Collapse Animation**: Tapping the circular Speed button expands a full-page **Speed Test** overlay outward from that **exact button's center coordinates** (`CircularRevealShape`, `primary` liquid color morphing into `background`), covering the entire screen. Tapping **Back** (or using Android's system Back gesture) collapses the whole page right back into the exact same circle.
- **All-in-One Full-Page `SpeedTestScreen`**: Shows the primary **Internet Speed Test** + **Bufferbloat** grade (**A+ – D**), **Other Speed Tests** (**Local Wi-Fi Speed Test**, **DNS Speed Test** comparing Current/Cloudflare/Google/Quad9, **Quick Ping Test**, **Recent Speed Tests**), and full live **Connection Details** with 1-tap **Share Report**.

---

## Included from `v2.3.0` (Top-Bar Settings, Prime Speed Tab & Expressive Motion)

- **Settings Moved to Floating Top Bar**: Replaced the separate Settings bottom tab with an animated rotating **Settings** morph button right inside the floating top bar alongside **Refresh**. Tapping it again (or pressing **Back**) smoothly returns to your previous tab.
- **Dedicated `Speed` Prime Center Action**: Symmetric 5-slot floating bottom bar (**`Home` · `Devices` · `Speed` · `Channels` · `Tools`**) keeping identical sizing across all 5 buttons while highlighting **Speed** with Material 3 Expressive `primary` / `primaryContainer` styling, morphing squircle press feedback, and a live spinner when a test runs.
- **Dedicated `SpeedTestScreen`**: Animated **`Internet` / `Local Wi-Fi`** mode switcher, rotating `Cookie9Sided` hero gauge with `CircularWavyProgressIndicator`, 2×2 Download/Upload/Ping/Jitter tiles, Bufferbloat grade card (**A+ – D**), morphing **`Start Speed Test`** CTA, Recent Speed Tests, and zero-internet Router/iPerf LAN testing.
- **Expressive Animations & Haptics Everywhere**: Directional slide + fade + scale transitions between tabs, vertical drop transition for top-bar **Settings**, smooth cross-fade **color transitions** when changing Theme/Look (`System / Light / Dark / Pure Black` or `Match Phone Colors`), corner-radius morphing & spring bounce on cards/buttons, and tactile haptics on every interaction.

---

## Included from `v2.2.0` (Scroll-Hiding Bars, Cleaner UI & Go-To Features)

- **Scroll-to-Hide Floating Bars**: Smooth spring-animated `NestedScrollConnection` slides and fades the floating top bar up and the floating navigation bar + pinned Scan button down as you scroll down, then immediately brings them back when you scroll up, return to the top, or switch tabs (`graphicsLayer`, zero layout jump).
- **Cleaner Visual Hierarchy**: Softened card borders and elevation (`ExpressiveCard`), replaced 4 loud pastel Quick Action slabs on **Home** with calm bordered tiles and tinted icon badges, and surfaced live **Private DNS**, **VPN**, and **MLO** chips inside the hero card.
- **Walk-Around Signal Finder (`SignalFinderSheet`)**: Live full-focus dBm meter, zone guidance, session Lowest/Average/Best tracking, sparkline, and optional **Pulse Vibration** (faster ticks as signal strengthens). Launch from **Home** or **Channels**.
- **Bufferbloat (Loaded Latency) Grade**: Measures real latency under load concurrently during the Internet Speed Test and assigns a color-coded **A+ – D** bufferbloat grade.
- **DNS Resolver Speed Comparison**: Pure RFC-1035 UDP port-53 race comparing **Current DNS**, **Cloudflare (`1.1.1.1`)**, **Google (`8.8.8.8`)**, and **Quad9 (`9.9.9.9`)** with ranked latency bars and a **Fastest** badge.
- **Private DNS, VPN, MTU, Proxy & Wi-Fi 7 MLO**: Reads real `LinkProperties.isPrivateDnsActive`, `privateDnsServerName`, `mtu`, `httpProxy`, `TRANSPORT_VPN`, and Android 14+ `WifiInfo.affiliatedMloLinks`.
- **1-Tap Share Wi-Fi Report (`DiagnosticReportBuilder`)**: Shares a clean plain-text diagnostics summary via Android's share sheet with **zero passwords or tokens** (available on **Home** and **Settings**).

---

## Included from `v2.1.0` (Simplified, Easier-to-Read UI)

- **Clearer Tab Names & Icons**: Renamed to **`Home` · `Devices` · `Channels` · `Tools` · `Settings`** with familiar Material icons, outlined active pill highlight, stronger contrast, and a numeric device-count badge on **Devices**.
- **Better Scan Placement**: Added a pinned thumb-zone **Scan Devices** / **Scan Networks** floating button above the navigation bar on **Devices** and **Channels**, a prominent **Scan Wi-Fi** button inside the **Home** hero card, and a cleaner top bar with a larger tonal refresh button (removed the cramped scrolling toolbar on **Devices** and the tiny theme toggle from the top bar).
- **Larger, Higher-Contrast Typography & Cards**: Raised font sizes across the board (`labelSmall` 10 → 12 sp, `bodySmall` 12 → 13.5 sp, `bodyMedium` 13 → 15 sp, `labelLarge` 13 → 14 sp) and strengthened card borders and elevation.
- **Plain-English Labels & Less Clutter**: Replaced technical shorthand (`CCI/ACI/BSS Load`, `TX/RX`, `IE 48`, `Rollback`, `Draft`, `THIS`, `Untrusted`) with everyday wording, added clear headers at the top of every screen, grouped **Tools** with filter chips (`All · Speed · Stability · Scanner`), defaulted **Channels** to your currently connected Wi-Fi band, moved **Display & Vibration** to the top of **Settings**, and placed advanced IP/DHCP details behind a **Show Technical Details** toggle on **Home**.

---

## Included from `v2.0.0` (4-Pillar Local-First Workbench)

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

1. **Home**: Wi-Fi Health Score gauge, live signal sparkline, **Scan Wi-Fi** & **Share QR** hero buttons, spacious 2×2 Quick Actions grid, 2×2 metrics, plain-English tips, health breakdown, and Connection Details with collapsible Technical Details.
2. **Devices**: Pinned **Scan Devices** floating button, inline **Add Device** & **Sort** bar, **Total / Online / Trusted / Unknown** badges, search & filter chips, Wake-on-LAN, Web Page/SSH/Camera/Port actions, editable SQLite details, and router-backed access controls.
3. **Channels**: Pinned **Scan Networks** floating button, 3-column **2.4 / 5 / 6 GHz** picker (defaults to your connected band), scan-limit status, **Best Channel** recommendation with **Use Channel**, Security Warnings, Channel Overlap chart, plain-English Channel Ratings, tap-to-inspect **Network Details**, Signal Over Time, Floor-Plan Signal Map, and Network Switching Log.
4. **Tools**: Filter chips (**All · Speed · Stability · Scanner**), Local Network Speed (Router Test / iPerf Server), opt-in Internet Speed Test (Cloudflare), Connection Stability (Ping), Route Trace, Port Scanner, DNS Lookup, and Saved Wi-Fi QR Codes.
5. **Settings**: **Display & Vibration** (Theme / Match Phone Colors / Touch Vibration), Phone Wi-Fi Controls, Router Connection (**Not Connected / OpenWrt Router / Custom API**), Wi-Fi Network Settings with **Preview & Save**, **Restart**, **Save to Phone**, and **Guest QR**, Change History with **Undo**, Saved Data & `.wpb` Encrypted Backup, and Wi-Fi Pause Schedules.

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
