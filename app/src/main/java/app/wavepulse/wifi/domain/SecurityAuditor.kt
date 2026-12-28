package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.SecurityFinding
import app.wavepulse.wifi.model.SecuritySeverity

/**
 * Pure local security & roaming auditor:
 * - Flags Open, WEP, and TKIP weak encryption
 * - Flags WPS exposure detected via Vendor Specific IE 221
 * - Flags missing PMF/MFP on connected/peer networks
 * - Flags possible Rogue AP / Evil Twin (same SSID with mismatched security or unexpected OUI vendor)
 * - Flags Sticky Client / slow handoff when another AP of the same SSID is >= 10 dB stronger
 */
object SecurityAuditor {

    fun audit(
        connected: ConnectedWifiInfo?,
        nearby: List<NearbyNetwork>
    ): List<SecurityFinding> {
        val findings = mutableListOf<SecurityFinding>()

        // 1. Connected AP encryption & sticky-client check
        if (connected != null) {
            val secUpper = connected.security.uppercase()
            if ("WEP" in secUpper) {
                findings += SecurityFinding(
                    id = "sec-wep-current",
                    title = "Connected network uses WEP",
                    detail = "WEP is trivially crackable. Switch your router to WPA2-AES or WPA3-SAE immediately.",
                    severity = SecuritySeverity.HIGH,
                    target = connected.ssid
                )
            } else if ("OPEN" in secUpper && "OWE" !in secUpper) {
                findings += SecurityFinding(
                    id = "sec-open-current",
                    title = "Connected to an unencrypted Open Wi-Fi",
                    detail = "Traffic on this SSID is unencrypted at the radio layer. Use a VPN or switch to WPA2/WPA3.",
                    severity = SecuritySeverity.HIGH,
                    target = connected.ssid
                )
            }

            if (!connected.ssidRedacted && connected.rssiDbm <= -72) {
                val betterPeer = nearby
                    .filter { !it.isCurrent && it.ssid.equals(connected.ssid, false) }
                    .maxByOrNull { it.rssiDbm }
                if (betterPeer != null && betterPeer.rssiDbm - connected.rssiDbm >= 10) {
                    findings += SecurityFinding(
                        id = "roam-sticky",
                        title = "Sticky client detected",
                        detail = "Current AP is ${connected.rssiDbm} dBm, while ${betterPeer.bssid} (Ch ${betterPeer.channel}) is ${betterPeer.rssiDbm} dBm (+${betterPeer.rssiDbm - connected.rssiDbm} dB stronger). Consider lowering minimum RSSI or enabling 802.11k/v.",
                        severity = SecuritySeverity.MEDIUM,
                        target = connected.ssid
                    )
                }
            }
        }

        // 2. Weak encryption, TKIP, WPS on current / scanned APs
        nearby.forEach { ap ->
            if (ap.ieInfo.hasTkip) {
                findings += SecurityFinding(
                    id = "tkip-${ap.bssid}",
                    title = "Deprecated TKIP cipher advertised",
                    detail = "${ap.ssid} (${ap.bssid}) offers TKIP alongside/instead of AES-CCMP. Disable TKIP on your AP.",
                    severity = if (ap.isCurrent) SecuritySeverity.HIGH else SecuritySeverity.MEDIUM,
                    target = ap.ssid
                )
            }
            if (ap.ieInfo.hasWps && ap.isCurrent) {
                findings += SecurityFinding(
                    id = "wps-${ap.bssid}",
                    title = "WPS is enabled on your AP",
                    detail = "Wi-Fi Protected Setup (WPS) exposes routers to PIN brute-force attacks. Disable WPS in router settings.",
                    severity = SecuritySeverity.MEDIUM,
                    target = ap.ssid
                )
            }
            if (ap.isCurrent && ap.ieInfo.ieIds.isNotEmpty() && !ap.ieInfo.pmfCapable && !ap.security.contains("Open", true)) {
                findings += SecurityFinding(
                    id = "pmf-${ap.bssid}",
                    title = "Protected Management Frames (PMF) off",
                    detail = "Enabling 802.11w PMF helps protect against deauthentication spoofing frames.",
                    severity = SecuritySeverity.LOW,
                    target = ap.ssid
                )
            }
        }

        // 3. Rogue AP / Evil Twin check across same SSID
        val bySsid = nearby
            .filter { it.ssid.isNotBlank() && it.ssid != "Hidden Network" }
            .groupBy { it.ssid }
        bySsid.forEach { (ssid, aps) ->
            if (aps.size >= 2) {
                val secTypes = aps.map { it.security.substringBefore(" ") }.distinct()
                if (secTypes.size >= 2) {
                    findings += SecurityFinding(
                        id = "rogue-sec-$ssid",
                        title = "Mixed security on SSID \"$ssid\"",
                        detail = "Multiple BSSIDs advertise different security (${secTypes.joinToString(" vs ")}) — check for a misconfigured extender or possible rogue AP / evil twin.",
                        severity = SecuritySeverity.HIGH,
                        target = ssid
                    )
                }
                val vendors = aps.map { it.vendor }.filter { it.isNotBlank() && it != "Unknown Vendor" }.distinct()
                if (vendors.size >= 2) {
                    findings += SecurityFinding(
                        id = "rogue-vendor-$ssid",
                        title = "Multiple hardware vendors on \"$ssid\"",
                        detail = "BSSIDs for \"$ssid\" come from different OUI vendors (${vendors.joinToString(", ")}). Confirm all nodes belong to your mesh.",
                        severity = SecuritySeverity.LOW,
                        target = ssid
                    )
                }
            }
        }

        return findings.distinctBy { it.id }.sortedBy { it.severity.ordinal }
    }
}
