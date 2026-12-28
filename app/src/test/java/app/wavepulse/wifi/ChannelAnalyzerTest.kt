package app.wavepulse.wifi

import app.wavepulse.wifi.domain.ChannelAnalyzer
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelAnalyzerTest {

    @Test
    fun recommendsCleanestNonOverlapping24Channel() {
        val networks = listOf(
            NearbyNetwork("Crowded1A", "11:11:11:11:11:01", -52, 2412, 1, WifiBand.BAND_2_4, 20, "WPA2"),
            NearbyNetwork("Crowded1B", "11:11:11:11:11:02", -58, 2417, 2, WifiBand.BAND_2_4, 20, "WPA2"),
            NearbyNetwork("Crowded6A", "11:11:11:11:11:03", -54, 2437, 6, WifiBand.BAND_2_4, 40, "WPA2")
        )
        val scores = ChannelAnalyzer.analyze24Ghz(networks)
        val recommended = scores.firstOrNull { it.isRecommended }
        assertEquals(11, recommended?.channel)
        assertTrue(recommended!!.congestionPercent < scores.first { it.channel == 1 }.congestionPercent)
    }

    @Test
    fun mapsFrequenciesToCorrectBandsAndChannels() {
        assertEquals(1, ChannelAnalyzer.frequencyToChannel(2412))
        assertEquals(11, ChannelAnalyzer.frequencyToChannel(2462))
        assertEquals(36, ChannelAnalyzer.frequencyToChannel(5180))
        assertEquals(149, ChannelAnalyzer.frequencyToChannel(5745))
        assertEquals(WifiBand.BAND_2_4, ChannelAnalyzer.frequencyToBand(2437))
        assertEquals(WifiBand.BAND_5, ChannelAnalyzer.frequencyToBand(5200))
        assertEquals(WifiBand.BAND_6, ChannelAnalyzer.frequencyToBand(6115))
    }
}
