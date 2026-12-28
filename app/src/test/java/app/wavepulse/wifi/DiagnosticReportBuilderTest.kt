package app.wavepulse.wifi

import app.wavepulse.wifi.domain.DiagnosticReportBuilder
import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.MloLinkInfo
import app.wavepulse.wifi.model.SpeedTestResult
import app.wavepulse.wifi.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportBuilderTest {

    @Test
    fun gradesBufferbloatAcrossDeltaThresholds() {
        assertEquals("A+", DiagnosticReportBuilder.gradeBufferbloat(12f, 15f))
        assertEquals("A", DiagnosticReportBuilder.gradeBufferbloat(12f, 25f))
        assertEquals("B", DiagnosticReportBuilder.gradeBufferbloat(12f, 45f))
        assertEquals("C", DiagnosticReportBuilder.gradeBufferbloat(12f, 80f))
        assertEquals("D", DiagnosticReportBuilder.gradeBufferbloat(12f, 150f))
    }

    @Test
    fun buildsShareableReportWithMloDnsAndBufferbloatWithoutSecrets() {
        val wifi = ConnectedWifiInfo(
            ssid = "StudioWiFi",
            bssid = "AA:BB:CC:DD:EE:FF",
            rssiDbm = -52,
            signalBars = 4,
            linkSpeedMbps = 2400,
            txSpeedMbps = 2400,
            rxSpeedMbps = 2400,
            frequencyMhz = 5180,
            channel = 36,
            band = WifiBand.BAND_5,
            wifiStandard = "Wi-Fi 7 (802.11be)",
            security = "WPA3-SAE",
            localIp = "192.168.1.42",
            subnetMask = "255.255.255.0",
            gatewayIp = "192.168.1.1",
            dnsServers = listOf("1.1.1.1"),
            isMetered = false,
            internetValidated = true,
            channelWidthMhz = 160,
            isPrivateDnsActive = true,
            privateDnsServer = "dns.quad9.net",
            mtu = 1500,
            isVpnActive = true,
            mloLinks = listOf(MloLinkInfo("5 GHz", 36, -52, "Active"))
        )
        val speed = SpeedTestResult(
            id = "s1",
            timestampMs = 0L,
            downloadMbps = 420f,
            uploadMbps = 180f,
            pingMs = 14f,
            jitterMs = 2f,
            packetLossPercent = 0f,
            serverLabel = "Cloudflare Edge (HTTPS)",
            loadedPingMs = 22f,
            bufferbloatGrade = "A"
        )
        val report = DiagnosticReportBuilder.buildShareableReport(
            wifi = wifi,
            health = null,
            deviceCount = 7,
            nearbyCount = 4,
            recommendedChannel = "5 GHz Channel 149",
            lastSpeed = speed
        )
        assertTrue(report.contains("StudioWiFi"))
        assertTrue(report.contains("dns.quad9.net"))
        assertTrue(report.contains("VPN Active: Yes"))
        assertTrue(report.contains("Link MTU: 1500 bytes"))
        assertTrue(report.contains("Wi-Fi 7 MLO Links: 5 GHz Ch 36"))
        assertTrue(report.contains("Bufferbloat A"))
        assertFalse(report.contains("password", ignoreCase = true))
    }
}
