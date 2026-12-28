package app.wavepulse.wifi

import app.wavepulse.wifi.domain.NetworkFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkFormattersTest {

    @Test
    fun validatesMacAndIpv4Properly() {
        assertTrue(NetworkFormatters.isValidMac("A4:83:E7:42:10:9F"))
        assertTrue(NetworkFormatters.isValidMac("aa-bb-cc-dd-ee-ff"))
        assertFalse(NetworkFormatters.isValidMac("not-a-mac"))
        assertTrue(NetworkFormatters.isValidIpv4("192.168.1.1"))
        assertFalse(NetworkFormatters.isValidIpv4("999.1.1.1"))
        assertEquals("192.168.1.", NetworkFormatters.subnetPrefix("192.168.1.42"))
    }

    @Test
    fun buildsEscapedWifiQrPayload() {
        val payload = NetworkFormatters.buildWifiQrPayload("Home;WiFi", "pass:123,4", "WPA3-SAE", false)
        assertEquals("WIFI:T:WPA;S:Home\\;WiFi;P:pass\\:123\\,4;H:false;;", payload)

        val openPayload = NetworkFormatters.buildWifiQrPayload("CafeFree", "", "Open", false)
        assertEquals("WIFI:T:nopass;S:CafeFree;P:;H:false;;", openPayload)
    }
}
