package app.wavepulse.wifi

import app.wavepulse.wifi.domain.HealthScoreCalculator
import app.wavepulse.wifi.model.ChannelScore
import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.HealthGrade
import app.wavepulse.wifi.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthScoreCalculatorTest {

    private fun sampleWifi(
        rssi: Int = -45,
        linkSpeed: Int = 866,
        band: WifiBand = WifiBand.BAND_5,
        channel: Int = 36,
        security: String = "WPA3-SAE"
    ) = ConnectedWifiInfo(
        ssid = "TestNet",
        bssid = "00:11:22:33:44:55",
        rssiDbm = rssi,
        linkSpeedMbps = linkSpeed,
        txSpeedMbps = linkSpeed,
        rxSpeedMbps = linkSpeed,
        frequencyMhz = if (band == WifiBand.BAND_5) 5180 else 2462,
        channel = channel,
        band = band,
        wifiStandard = "Wi-Fi 6",
        security = security,
        localIp = "192.168.1.50",
        subnetMask = "255.255.255.0",
        gatewayIp = "192.168.1.1",
        dnsServers = listOf("1.1.1.1"),
        isMetered = false,
        isLiveFromOs = true
    )

    @Test
    fun excellentNetworkScoresHighWithZeroWarnings() {
        val report = HealthScoreCalculator.evaluate(
            wifiInfo = sampleWifi(rssi = -42, linkSpeed = 900, security = "WPA3-SAE"),
            latencyMs = 10f,
            jitterMs = 1.2f,
            packetLossPercent = 0f,
            channelScores = listOf(
                ChannelScore(36, WifiBand.BAND_5, congestionPercent = 12, ratingStars = 5, overlappingNetworks = 0, isRecommended = true)
            )
        )
        assertEquals(HealthGrade.EXCELLENT, report.grade)
        assertTrue(report.overallScore >= 90)
        assertEquals(6, report.factors.size)
    }

    @Test
    fun weakOpenCongestedNetworkScoresPoorWithActionableTips() {
        val report = HealthScoreCalculator.evaluate(
            wifiInfo = sampleWifi(rssi = -84, linkSpeed = 54, band = WifiBand.BAND_2_4, channel = 6, security = "Open"),
            latencyMs = 120f,
            jitterMs = 18f,
            packetLossPercent = 6f,
            channelScores = listOf(
                ChannelScore(6, WifiBand.BAND_2_4, congestionPercent = 88, ratingStars = 1, overlappingNetworks = 5),
                ChannelScore(11, WifiBand.BAND_2_4, congestionPercent = 18, ratingStars = 5, overlappingNetworks = 0, isRecommended = true)
            )
        )
        assertTrue(report.overallScore < 50)
        assertEquals(HealthGrade.POOR, report.grade)
        assertTrue(report.recommendations.any { it.contains("Ch 11") })
        assertTrue(report.recommendations.any { it.contains("WPA3") })
        assertTrue(report.recommendations.any { it.contains("packet loss") })
    }
}
