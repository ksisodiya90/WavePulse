package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.ChannelScore
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.WifiBand
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure domain analyzer for 2.4 GHz overlapping channels and 5 GHz spectrum.
 */
object ChannelAnalyzer {

    val nonOverlapping24 = listOf(1, 6, 11)
    val standard5Channels = listOf(36, 40, 44, 48, 149, 153, 157, 161, 165)

    fun analyze24Ghz(networks: List<NearbyNetwork>): List<ChannelScore> {
        val peers = networks.filter { it.band == WifiBand.BAND_2_4 && !it.isCurrent }
        val rawScores = (1..13).map { ch ->
            var interference = 0.0
            var overlapCount = 0
            peers.forEach { ap ->
                val distance = abs(ap.channel - ch)
                val halfWidth = if (ap.channelWidthMhz >= 40) 6 else 4
                if (distance <= halfWidth) {
                    val weight = 1.0 - (distance.toDouble() / (halfWidth + 1))
                    val signalPower = ((ap.rssiDbm + 100).coerceIn(5, 65)) / 65.0
                    interference += weight * signalPower * 42.0
                    overlapCount++
                }
            }
            val congestion = interference.roundToInt().coerceIn(4, 100)
            val stars = starsFromCongestion(congestion)
            ChannelScore(
                channel = ch,
                band = WifiBand.BAND_2_4,
                congestionPercent = congestion,
                ratingStars = stars,
                overlappingNetworks = overlapCount
            )
        }
        val bestNonOverlap = rawScores
            .filter { it.channel in nonOverlapping24 }
            .minByOrNull { it.congestionPercent }
            ?.channel
        return rawScores.map { it.copy(isRecommended = it.channel == bestNonOverlap) }
    }

    fun analyze5Ghz(networks: List<NearbyNetwork>): List<ChannelScore> {
        val peers = networks.filter { it.band == WifiBand.BAND_5 && !it.isCurrent }
        val rawScores = standard5Channels.map { ch ->
            var interference = 0.0
            var overlapCount = 0
            peers.forEach { ap ->
                val distance = abs(ap.channel - ch)
                val spread = when {
                    ap.channelWidthMhz >= 160 -> 28
                    ap.channelWidthMhz >= 80 -> 12
                    ap.channelWidthMhz >= 40 -> 6
                    else -> 2
                }
                if (distance <= spread) {
                    val weight = max(0.25, 1.0 - distance.toDouble() / (spread + 4))
                    val signalPower = ((ap.rssiDbm + 100).coerceIn(5, 65)) / 65.0
                    interference += weight * signalPower * 38.0
                    overlapCount++
                }
            }
            val congestion = interference.roundToInt().coerceIn(3, 100)
            ChannelScore(
                channel = ch,
                band = WifiBand.BAND_5,
                congestionPercent = congestion,
                ratingStars = starsFromCongestion(congestion),
                overlappingNetworks = overlapCount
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
