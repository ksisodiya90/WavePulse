package app.wavepulse.wifi

import app.wavepulse.wifi.domain.SecurityAuditor
import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.DecodedIeInfo
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.SecuritySeverity
import app.wavepulse.wifi.model.WifiBand
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAuditorTest {

    @Test
    fun flagsStickyClientMixedSecurityTkipAndWps() {
        val current = ConnectedWifiInfo(
            ssid = "CorpMesh",
            bssid = "AA:BB:CC:00:00:01",
            rssiDbm = -78,
            linkSpeedMbps = 120,
            txSpeedMbps = 120,
            rxSpeedMbps = 120,
            frequencyMhz = 5180,
            channel = 36,
            band = WifiBand.BAND_5,
            wifiStandard = "Wi-Fi 6",
            security = "WPA2-PSK",
            localIp = "192.168.1.50",
            subnetMask = "255.255.255.0",
            gatewayIp = "192.168.1.1",
            dnsServers = listOf("192.168.1.1"),
            isMetered = false
        )
        val nearby = listOf(
            NearbyNetwork(
                ssid = "CorpMesh", bssid = "AA:BB:CC:00:00:01", rssiDbm = -78,
                frequencyMhz = 5180, channel = 36, band = WifiBand.BAND_5,
                channelWidthMhz = 80, security = "WPA2-PSK", vendor = "TP-Link",
                ieInfo = DecodedIeInfo(hasTkip = true, hasWps = true, ieIds = listOf(48, 221)),
                isCurrent = true
            ),
            NearbyNetwork(
                ssid = "CorpMesh", bssid = "DD:EE:FF:00:00:02", rssiDbm = -52,
                frequencyMhz = 5745, channel = 149, band = WifiBand.BAND_5,
                channelWidthMhz = 80, security = "Open", vendor = "Espressif",
                isCurrent = false
            )
        )

        val findings = SecurityAuditor.audit(current, nearby)
        assertTrue(findings.any { it.id == "roam-sticky" })
        assertTrue(findings.any { it.title.contains("TKIP") && it.severity == SecuritySeverity.HIGH })
        assertTrue(findings.any { it.title.contains("WPS") })
        assertTrue(findings.any { it.title.contains("Mixed security") })
        assertTrue(findings.any { it.title.contains("Multiple hardware vendors") })
    }
}
