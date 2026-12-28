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

    @Test
    fun validatesRouterHostAndHttpUrlsSafely() {
        assertTrue(NetworkFormatters.isSafeRouterHost("192.168.1.1"))
        assertTrue(NetworkFormatters.isSafeRouterHost("openwrt.lan:8080"))
        assertFalse(NetworkFormatters.isSafeRouterHost("http://192.168.1.1/ubus"))
        assertFalse(NetworkFormatters.isSafeRouterHost("192.168.1.1@evil.com"))
        assertFalse(NetworkFormatters.isSafeRouterHost("router..lan"))

        assertTrue(NetworkFormatters.isSafeHttpUrl("https://router.example.com/api"))
        assertTrue(NetworkFormatters.isSafeHttpUrl("http://192.168.1.1:8080/api"))
        assertFalse(NetworkFormatters.isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(NetworkFormatters.isSafeHttpUrl("http://user:pass@192.168.1.1/api"))

        assertTrue(NetworkFormatters.isPrivateLanHost("http://192.168.1.1:8080/api"))
        assertTrue(NetworkFormatters.isPrivateLanHost("10.0.0.1"))
        assertTrue(NetworkFormatters.isPrivateLanHost("172.16.0.1"))
        assertFalse(NetworkFormatters.isPrivateLanHost("http://example.com/api"))
        assertFalse(NetworkFormatters.isPrivateLanHost("172.32.0.1"))
    }
}
