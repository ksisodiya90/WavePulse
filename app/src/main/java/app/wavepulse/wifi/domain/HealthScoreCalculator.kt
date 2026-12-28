package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.ChannelScore
import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.HealthFactor
import app.wavepulse.wifi.model.HealthGrade
import app.wavepulse.wifi.model.HealthReport
import app.wavepulse.wifi.model.WifiBand
import kotlin.math.roundToInt

/**
 * Pure domain calculator computing a weighted 0-100 Wi-Fi Health Score
 * and concrete optimization tips.
 */
object HealthScoreCalculator {

    fun evaluate(
        wifiInfo: ConnectedWifiInfo,
        latencyMs: Float?,
        jitterMs: Float?,
        packetLossPercent: Float?,
        channelScores: List<ChannelScore>
    ): HealthReport {
        val signalScore = scoreSignal(wifiInfo.rssiDbm)
        val linkScore = scoreLinkSpeed(wifiInfo.linkSpeedMbps, wifiInfo.band)
        val latencyScore = scoreLatency(latencyMs, jitterMs)
        val lossScore = scorePacketLoss(packetLossPercent)
        val congestion = channelScores.firstOrNull {
            it.band == wifiInfo.band && it.channel == wifiInfo.channel
        }?.congestionPercent ?: 28
        val channelScore = (100 - congestion).coerceIn(5, 100)
        val securityScore = scoreSecurity(wifiInfo.security)

        val weighted = (
            signalScore * 0.28 +
                latencyScore * 0.22 +
                channelScore * 0.18 +
                linkScore * 0.14 +
                lossScore * 0.10 +
                securityScore * 0.08
            ).roundToInt().coerceIn(0, 100)

        val grade = gradeFor(weighted)

        val factors = listOf(
            HealthFactor(
                title = "Signal Strength",
                score = signalScore,
                detail = "${wifiInfo.rssiDbm} dBm on ${wifiInfo.band.label}",
                status = gradeFor(signalScore)
            ),
            HealthFactor(
                title = "Latency & Jitter",
                score = latencyScore,
                detail = if (latencyMs != null) {
                    "${latencyMs.roundToInt()} ms avg · ${(jitterMs ?: 0f).roundToInt()} ms jitter"
                } else {
                    "Run ping monitor for live RTT"
                },
                status = gradeFor(latencyScore)
            ),
            HealthFactor(
                title = "Channel Airwave",
                score = channelScore,
                detail = "Ch ${wifiInfo.channel} · $congestion% congestion",
                status = gradeFor(channelScore)
            ),
            HealthFactor(
                title = "Link Throughput",
                score = linkScore,
                detail = "${wifiInfo.linkSpeedMbps} Mbps · ${wifiInfo.wifiStandard}",
                status = gradeFor(linkScore)
            ),
            HealthFactor(
                title = "Packet Stability",
                score = lossScore,
                detail = "${(packetLossPercent ?: 0f).roundToInt()}% loss",
                status = gradeFor(lossScore)
            ),
            HealthFactor(
                title = "Security",
                score = securityScore,
                detail = wifiInfo.security,
                status = gradeFor(securityScore)
            )
        )

        val tips = mutableListOf<String>()
        if (wifiInfo.rssiDbm < -70) {
            tips += "Signal is weak (${wifiInfo.rssiDbm} dBm). Move closer to the router or add a mesh node."
        }
        val bestChannel = channelScores
            .filter { it.band == wifiInfo.band }
            .minByOrNull { it.congestionPercent }
        if (bestChannel != null && bestChannel.channel != wifiInfo.channel &&
            congestion - bestChannel.congestionPercent >= 15
        ) {
            tips += "Switch ${wifiInfo.band.label} from Ch ${wifiInfo.channel} to Ch ${bestChannel.channel} for ${congestion - bestChannel.congestionPercent}% less overlap."
        }
        if (wifiInfo.band == WifiBand.BAND_2_4 && wifiInfo.rssiDbm > -65) {
            tips += "You have strong signal on 2.4 GHz—switch to 5 GHz or enable band steering for higher speed."
        }
        if (latencyMs != null && latencyMs > 45f) {
            tips += "Latency is elevated (${latencyMs.roundToInt()} ms). Limit heavy downloads in Devices or switch DNS to 1.1.1.1."
        }
        if (packetLossPercent != null && packetLossPercent > 2f) {
            tips += "Detected ${"%.1f".format(packetLossPercent)}% packet loss. Check WAN cable or channel interference."
        }
        if (securityScore < 80) {
            tips += "Upgrade router encryption from ${wifiInfo.security} to WPA3-SAE / WPA2 Transition."
        }
        if (tips.isEmpty()) {
            tips += "Your Wi-Fi airwaves, latency, and encryption are dialed in cleanly."
        }

        return HealthReport(
            overallScore = weighted,
            grade = grade,
            factors = factors,
            recommendations = tips
        )
    }

    fun scoreSignal(rssiDbm: Int): Int = when {
        rssiDbm >= -50 -> 100
        rssiDbm <= -90 -> 10
        else -> (((rssiDbm + 90) / 40.0) * 90.0 + 10.0).roundToInt().coerceIn(10, 100)
    }

    fun scoreLinkSpeed(speedMbps: Int, band: WifiBand): Int {
        val ideal = when (band) {
            WifiBand.BAND_2_4 -> 286f
            WifiBand.BAND_5 -> 866f
            WifiBand.BAND_6 -> 1600f
        }
        return ((speedMbps / ideal) * 100f).roundToInt().coerceIn(15, 100)
    }

    fun scoreLatency(latencyMs: Float?, jitterMs: Float?): Int {
        if (latencyMs == null) return 82
        val base = when {
            latencyMs <= 12f -> 100
            latencyMs <= 25f -> 94
            latencyMs <= 45f -> 80
            latencyMs <= 80f -> 62
            latencyMs <= 140f -> 40
            else -> 20
        }
        val jitterPenalty = ((jitterMs ?: 0f) * 0.9f).roundToInt().coerceIn(0, 25)
        return (base - jitterPenalty).coerceIn(10, 100)
    }

    fun scorePacketLoss(lossPercent: Float?): Int {
        val loss = lossPercent ?: 0f
        return when {
            loss <= 0.1f -> 100
            loss <= 1.0f -> 86
            loss <= 3.0f -> 65
            loss <= 8.0f -> 38
            else -> 15
        }
    }

    fun scoreSecurity(security: String): Int {
        val upper = security.uppercase()
        return when {
            "WPA3" in upper || "OWE" in upper -> 100
            "WPA2" in upper -> 84
            "WPA" in upper -> 55
            "WEP" in upper -> 25
            "OPEN" in upper || "NONE" in upper -> 15
            else -> 75
        }
    }

    fun gradeFor(score: Int): HealthGrade = when {
        score >= 85 -> HealthGrade.EXCELLENT
        score >= 70 -> HealthGrade.GOOD
        score >= 50 -> HealthGrade.FAIR
        else -> HealthGrade.POOR
    }
}
