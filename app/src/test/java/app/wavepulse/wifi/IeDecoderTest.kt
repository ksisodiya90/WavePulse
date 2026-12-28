package app.wavepulse.wifi

import app.wavepulse.wifi.domain.IeDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IeDecoderTest {

    @Test
    fun decodesBssLoadWpsRoamingAndRsnTkipPmf() {
        val bssLoad = byteArrayOf(12, 0, 128.toByte(), 0, 0) // 12 clients, ~50% utilization
        val wpsVendor = byteArrayOf(0x00, 0x50, 0xF2.toByte(), 0x04, 0x10, 0x4A)
        val mobilityDomain = byteArrayOf(0x01, 0x02, 0x03) // 802.11r
        val rmEnabled = byteArrayOf(0x01, 0x00, 0x00, 0x00, 0x00) // 802.11k
        val extCaps = byteArrayOf(0x00, 0x00, 0x08) // 802.11v BSS Transition
        // RSN IE: version 1, group TKIP, 1 pairwise CCMP-128, 1 AKM SAE, PMF capable (0x0080)
        val rsn = byteArrayOf(
            0x01, 0x00,
            0x00, 0x0F, 0xAC.toByte(), 0x02,
            0x01, 0x00,
            0x00, 0x0F, 0xAC.toByte(), 0x04,
            0x01, 0x00,
            0x00, 0x0F, 0xAC.toByte(), 0x08,
            0x80.toByte(), 0x00
        )

        val decoded = IeDecoder.decode(
            listOf(
                11 to bssLoad,
                48 to rsn,
                54 to mobilityDomain,
                70 to rmEnabled,
                127 to extCaps,
                221 to wpsVendor
            )
        )
        assertEquals(12, decoded.stationCount)
        assertEquals(50, decoded.channelUtilizationPct)
        assertTrue(decoded.hasTkip)
        assertTrue(decoded.cipherSuites.contains("CCMP-128"))
        assertTrue(decoded.akmSuites.contains("SAE (WPA3)"))
        assertTrue(decoded.pmfCapable)
        assertFalse(decoded.pmfRequired)
        assertTrue(decoded.hasWps)
        assertTrue(decoded.supports80211k)
        assertTrue(decoded.supports80211v)
        assertTrue(decoded.supports80211r)
    }
}
