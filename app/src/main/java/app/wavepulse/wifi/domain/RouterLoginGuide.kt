package app.wavepulse.wifi.domain

import app.wavepulse.wifi.data.OuiVendorLookup

data class RouterLoginHint(
    val brandName: String,
    val adminUrl: String,
    val commonUsername: String,
    val commonPasswordHint: String,
    val supportsDirectApi: Boolean,
    val suggestedApiModeLabel: String,
    val steps: List<String>,
    val note: String
)

/**
 * Generates accurate, local-only router admin login guidance from the live gateway IP,
 * optional HTTP banner/title, and BSSID OUI vendor. Always tells users to verify credentials
 * against the sticker on their router since ISPs and owners often change defaults.
 */
object RouterLoginGuide {

    fun build(
        gatewayIp: String?,
        gatewayBanner: String?,
        bssid: String?
    ): RouterLoginHint {
        val cleanIp = gatewayIp?.trim()?.takeIf { NetworkFormatters.isValidIpv4(it) }
        val url = cleanIp?.let { "http://$it" } ?: "http://192.168.1.1"
        val vendor = if (!bssid.isNullOrBlank()) OuiVendorLookup.lookup(bssid) else ""
        val hay = "${gatewayBanner.orEmpty()} $vendor".lowercase()

        return when {
            "openwrt" in hay || "luci" in hay -> RouterLoginHint(
                brandName = "OpenWrt / LuCI",
                adminUrl = url,
                commonUsername = "root",
                commonPasswordHint = "Password set during setup (blank on fresh flash)",
                supportsDirectApi = true,
                suggestedApiModeLabel = "OpenWrt API (Full In-App Control)",
                steps = listOf(
                    "Stay connected to this Wi-Fi network.",
                    "Enter your router password in Direct Login below (username: root) to manage devices, Wi-Fi, and guest networks right inside WavePulse.",
                    "Or tap Open Admin Portal to open LuCI ($url) inside the app."
                ),
                note = "OpenWrt supports live device blocking, Wi-Fi changes, guest toggle, and reboot directly inside WavePulse."
            )
            "gl.inet" in hay || "glinet" in hay || cleanIp == "192.168.8.1" -> RouterLoginHint(
                brandName = "GL.iNet Router",
                adminUrl = url,
                commonUsername = "root",
                commonPasswordHint = "Admin password set on first launch",
                supportsDirectApi = true,
                suggestedApiModeLabel = "OpenWrt API (Full In-App Control)",
                steps = listOf(
                    "Stay connected to your GL.iNet Wi-Fi.",
                    "Use Direct Login (username: root) with your admin password for in-app OpenWrt control.",
                    "Or tap Open Admin Portal to load $url inside WavePulse."
                ),
                note = "GL.iNet runs OpenWrt underneath — LuCI/ubus direct login unlocks in-app controls."
            )
            "jio" in hay || cleanIp == "192.168.29.1" -> RouterLoginHint(
                brandName = "JioFiber / JioAirFiber",
                adminUrl = cleanIp?.let { "http://$it" } ?: "http://192.168.29.1",
                commonUsername = "admin",
                commonPasswordHint = "Check your router sticker (older units: Jiocentrum)",
                supportsDirectApi = true,
                suggestedApiModeLabel = "Direct JioFiber Login (Devices, Wi-Fi Name/Password, Rename, Reboot)",
                steps = listOf(
                    "Stay connected to your JioFiber Wi-Fi (not mobile data).",
                    "Enter your router username (admin) and password in Direct Login above — WavePulse talks directly to your router on the local LAN.",
                    "Manage live devices, rename devices, change Wi-Fi name/password, and reboot natively inside WavePulse.",
                    "For MAC Filter, speed profiles, or channels that Jio's local API locks, use the quick shortcut buttons to jump straight to that exact page."
                ),
                note = "Credentials stay encrypted on your phone via Android Keystore and are never sent to any cloud server."
            )
            "airtel" in hay || "nokia" in hay || "huawei" in hay || "zte" in hay -> RouterLoginHint(
                brandName = when {
                    "nokia" in hay -> "Nokia / Airtel Xstream"
                    "huawei" in hay -> "Huawei ONT"
                    "zte" in hay -> "ZTE ONT"
                    else -> "Airtel Xstream Router"
                },
                adminUrl = url,
                commonUsername = "admin",
                commonPasswordHint = "Check the label on the back/bottom of the router",
                supportsDirectApi = false,
                suggestedApiModeLabel = "In-App Admin Portal (Built-in Browser)",
                steps = listOf(
                    "Stay connected to this Wi-Fi network.",
                    "Tap Open Admin Portal to open $url inside WavePulse.",
                    "Enter the User ID & Password printed on the router label (commonly admin / admin or a unique device password).",
                    "Open Network → WLAN / Guest Wi-Fi or Security → MAC Filter to control devices."
                ),
                note = "ISP-supplied Nokia/Huawei/ZTE gateways often use unique per-unit passwords printed on the sticker."
            )
            "tp-link" in hay || "tplink" in hay || "archer" in hay || "deco" in hay || "mercusys" in hay -> RouterLoginHint(
                brandName = "TP-Link / Mercusys",
                adminUrl = url,
                commonUsername = "admin (or your TP-Link password)",
                commonPasswordHint = "Password created during setup (older units: admin)",
                supportsDirectApi = false,
                suggestedApiModeLabel = "In-App Admin Portal (Built-in Browser)",
                steps = listOf(
                    "Stay connected to your TP-Link Wi-Fi.",
                    "Tap Open Admin Portal to open $url inside WavePulse.",
                    "Log in using your admin password (newer models ask only for password; older models use admin / admin).",
                    "Use Clients, Wireless, Guest Network, and QoS menus inside the portal."
                ),
                note = "TP-Link Deco mesh units are primarily managed via the Deco mobile app or web portal."
            )
            "netgear" in hay || "orbi" in hay || "nighthawk" in hay -> RouterLoginHint(
                brandName = "Netgear",
                adminUrl = url,
                commonUsername = "admin",
                commonPasswordHint = "Unique password on sticker (older units: password)",
                supportsDirectApi = false,
                suggestedApiModeLabel = "In-App Admin Portal (Built-in Browser)",
                steps = listOf(
                    "Stay connected to your Netgear Wi-Fi.",
                    "Tap Open Admin Portal to open $url inside WavePulse.",
                    "Enter username admin and the password printed on your router label.",
                    "Manage Attached Devices, Guest Network, and Wireless settings inside the portal."
                ),
                note = "If changed during setup, use your custom Netgear admin password."
            )
            "d-link" in hay || "dlink" in hay -> RouterLoginHint(
                brandName = "D-Link",
                adminUrl = url,
                commonUsername = "admin",
                commonPasswordHint = "Printed on router label (older units: blank or admin)",
                supportsDirectApi = false,
                suggestedApiModeLabel = "In-App Admin Portal (Built-in Browser)",
                steps = listOf(
                    "Stay connected to your D-Link Wi-Fi.",
                    "Tap Open Admin Portal to open $url inside WavePulse.",
                    "Sign in with username admin and your label/custom password.",
                    "Go to Management / Wi-Fi / Guest Zone to manage devices and speeds."
                ),
                note = "Check the bottom sticker of your D-Link router if admin/blank is rejected."
            )
            "tenda" in hay -> RouterLoginHint(
                brandName = "Tenda",
                adminUrl = url,
                commonUsername = "(password only)",
                commonPasswordHint = "Password set during setup (older units: admin)",
                supportsDirectApi = false,
                suggestedApiModeLabel = "In-App Admin Portal (Built-in Browser)",
                steps = listOf(
                    "Stay connected to your Tenda Wi-Fi.",
                    "Tap Open Admin Portal to open $url inside WavePulse.",
                    "Enter your router login password.",
                    "Open Attached Devices to limit bandwidth or block devices, and Wi-Fi Settings for Guest Wi-Fi."
                ),
                note = "Tenda routers typically put per-device speed limits right inside the Attached Devices page."
            )
            "asus" in hay -> RouterLoginHint(
                brandName = "ASUS Router",
                adminUrl = url,
                commonUsername = "admin (or custom username)",
                commonPasswordHint = "Password set during initial ASUS setup",
                supportsDirectApi = false,
                suggestedApiModeLabel = "In-App Admin Portal (Built-in Browser)",
                steps = listOf(
                    "Stay connected to your ASUS Wi-Fi.",
                    "Tap Open Admin Portal to open $url inside WavePulse.",
                    "Sign in with the admin username and password you created.",
                    "Use Network Map, Guest Network, Adaptive QoS, and Wireless menus."
                ),
                note = "Running ASUSWRT-Merlin with a Custom REST bridge unlocks direct in-app API control."
            )
            "unifi" in hay || "ubiquiti" in hay -> RouterLoginHint(
                brandName = "Ubiquiti UniFi",
                adminUrl = cleanIp?.let { "https://$it" } ?: url,
                commonUsername = "Local admin username",
                commonPasswordHint = "UniFi Console / Network admin password",
                supportsDirectApi = true,
                suggestedApiModeLabel = "Custom REST Bridge or Admin Portal",
                steps = listOf(
                    "Stay connected to your UniFi network.",
                    "Open the Admin Portal below or link a local REST bridge for direct device/bandwidth controls.",
                    "Sign in with your UniFi local admin account."
                ),
                note = "UniFi uses HTTPS with a local certificate on port 443 or 8443."
            )
            else -> RouterLoginHint(
                brandName = gatewayBanner?.take(36)?.takeIf { it.isNotBlank() }
                    ?: vendor.takeIf { it.isNotBlank() && it != "Unknown" && !it.contains("Randomized", true) }
                    ?: "Local Wi-Fi Router",
                adminUrl = url,
                commonUsername = "admin",
                commonPasswordHint = "Check the sticker on the back/bottom of your router",
                supportsDirectApi = false,
                suggestedApiModeLabel = "In-App Admin Portal (or OpenWrt/REST API)",
                steps = listOf(
                    "Make sure your phone is connected to this Wi-Fi network.",
                    "Tap Open Admin Portal below to open $url inside WavePulse.",
                    "Check the sticker on your router for the exact User ID and Password (commonly admin).",
                    "If your router runs OpenWrt or a Custom API, switch to Direct API Login for native in-app controls."
                ),
                note = "Most home routers don't expose a public API, so the built-in portal lets you manage every setting without leaving WavePulse."
            )
        }
    }
}
