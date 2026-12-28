package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.ChannelScore
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.WifiBand
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Multi-band spectrum analyzer for 2.4 GHz, 5 GHz, and 6 GHz (PSC) channels.
 * Distinguishes co-channel interference (CCI) from adjacent-channel overlap (ACI)
 * and integrates real BSS Load (IE 11) channel utilization when broadcast by APs.
 */
object ChannelAnalyzer {

    val nonOverlapping24 = listOf(1, 6, 11)
    val standard5Channels = listOf(36, 40, 44, 48, 149, 153, 157, 161, 165)
    val psc6Channels = listOf(5, 21, 37, 53, 69, 85, 101, 117, 133, 149, 165, 181, 197, 213)

    fun analyze24Ghz(networks: List<NearbyNetwork>): List<ChannelScore> {
        val peers = networks.filter { it.band == WifiBand.BAND_2_4 && !it.isCurrent }
        val rawScores = (1..13).map { ch ->
            var interference = 0.0
            var cci = 0
            var aci = 0
            val bssUtils = mutableListOf<Int>()
            peers.forEach { ap ->
                val distance = abs(ap.channel - ch)
                val halfWidth = if (ap.channelWidthMhz >= 40) 6 else 4
                if (distance == 0) {
                    cci++
                    ap.ieInfo.channelUtilizationPct?.let { bssUtils.add(it) }
                }
                if (distance <= halfWidth) {
                    if (distance > 0) aci++
                    val weight = 1.0 - (distance.toDouble() / (halfWidth + 1))
                    val signalPower = ((ap.rssiDbm + 100).coerceIn(5, 65)) / 65.0
                    interference += weight * signalPower * 42.0
                }
            }
            val reportedUtil = if (bssUtils.isNotEmpty()) bssUtils.average().roundToInt() else null
            val baseCongestion = interference.roundToInt().coerceIn(4, 100)
            val congestion = if (reportedUtil != null) max(baseCongestion, reportedUtil) else baseCongestion
            ChannelScore(
                channel = ch,
                band = WifiBand.BAND_2_4,
                congestionPercent = congestion,
                ratingStars = starsFromCongestion(congestion),
                overlappingNetworks = cci + aci,
                coChannelCount = cci,
                adjacentChannelCount = aci,
                reportedUtilizationPct = reportedUtil
            )
        }
        val bestNonOverlap = rawScores
            .filter { it.channel in nonOverlapping24 }
            .minByOrNull { it.congestionPercent }
            ?.channel
        return rawScores.map { it.copy(isRecommended = it.channel == bestNonOverlap) }
    }

    fun analyze5Ghz(networks: List<NearbyNetwork>): List<ChannelScore> =
        analyzeWideBand(networks, WifiBand.BAND_5, standard5Channels)

    fun analyze6Ghz(networks: List<NearbyNetwork>): List<ChannelScore> =
        analyzeWideBand(networks, WifiBand.BAND_6, psc6Channels)

    private fun analyzeWideBand(
        networks: List<NearbyNetwork>,
        band: WifiBand,
        channels: List<Int>
    ): List<ChannelScore> {
        val peers = networks.filter { it.band == band && !it.isCurrent }
        val rawScores = channels.map { ch ->
            var interference = 0.0
            var cci = 0
            var aci = 0
            val bssUtils = mutableListOf<Int>()
            peers.forEach { ap ->
                val distance = abs(ap.channel - ch)
                val spread = when {
                    ap.channelWidthMhz >= 320 -> 56
                    ap.channelWidthMhz >= 160 -> 28
                    ap.channelWidthMhz >= 80 -> 12
                    ap.channelWidthMhz >= 40 -> 6
                    else -> 2
                }
                if (distance == 0) {
                    cci++
                    ap.ieInfo.channelUtilizationPct?.let { bssUtils.add(it) }
                }
                if (distance <= spread) {
                    if (distance > 0) aci++
                    val weight = max(0.25, 1.0 - distance.toDouble() / (spread + 4))
                    val signalPower = ((ap.rssiDbm + 100).coerceIn(5, 65)) / 65.0
                    interference += weight * signalPower * 38.0
                }
            }
            val reportedUtil = if (bssUtils.isNotEmpty()) bssUtils.average().roundToInt() else null
            val baseCongestion = interference.roundToInt().coerceIn(3, 100)
            val congestion = if (reportedUtil != null) max(baseCongestion, reportedUtil) else baseCongestion
            ChannelScore(
                channel = ch,
                band = band,
                congestionPercent = congestion,
                ratingStars = starsFromCongestion(congestion),
                overlappingNetworks = cci + aci,
                coChannelCount = cci,
                adjacentChannelCount = aci,
                reportedUtilizationPct = reportedUtil
            )
        }
        val best = rawScores.minByOrNull { it.congestionPercent }?.channel
        return rawScores.map { it.copy(isRecommended = it.channel == best) }
    }

    fun frequencyToChannel(freqMhz: Int): Int = when {
        freqMhz == 2484 -> 14
        freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
        freqMhz in 5170..5825 -> (freqMhz - 5000) / 5
        freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
        else -> 0
    }

    fun frequencyToBand(freqMhz: Int): WifiBand = when {
        freqMhz >= 5925 -> WifiBand.BAND_6
        freqMhz >= 4900 -> WifiBand.BAND_5
        else -> WifiBand.BAND_2_4
    }

    private fun starsFromCongestion(congestion: Int): Int = when {
        congestion <= 18 -> 5
        congestion <= 35 -> 4
        congestion <= 55 -> 3
        congestion <= 75 -> 2
        else -> 1
    }
}
