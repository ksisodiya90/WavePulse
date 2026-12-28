package app.wavepulse.wifi

import app.wavepulse.wifi.domain.RouterLoginGuide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterLoginGuideTest {

    @Test
    fun detectsOpenWrtAndEnablesDirectApi() {
        val hint = RouterLoginGuide.build("192.168.1.1", "LuCI - OpenWrt", null)
        assertEquals("OpenWrt / LuCI", hint.brandName)
        assertEquals("http://192.168.1.1", hint.adminUrl)
        assertEquals("root", hint.commonUsername)
        assertTrue(hint.supportsDirectApi)
        assertTrue(hint.steps.isNotEmpty())
    }

    @Test
    fun detectsJioFiberByGatewayOrBanner() {
        val hint = RouterLoginGuide.build("192.168.29.1", null, null)
        assertTrue(hint.brandName.contains("Jio", ignoreCase = true))
        assertEquals("http://192.168.29.1", hint.adminUrl)
        assertEquals("admin", hint.commonUsername)
        assertFalse(hint.supportsDirectApi)
    }

    @Test
    fun detectsTpLinkAndAirtelNokia() {
        val tp = RouterLoginGuide.build("192.168.0.1", "TP-Link Archer C6", null)
        assertTrue(tp.brandName.contains("TP-Link", ignoreCase = true))
        assertEquals("http://192.168.0.1", tp.adminUrl)

        val nokia = RouterLoginGuide.build("192.168.1.1", "Nokia G-2425G-A", null)
        assertTrue(nokia.brandName.contains("Nokia", ignoreCase = true))
    }

    @Test
    fun fallsBackSafelyOnInvalidGatewayIp() {
        val hint = RouterLoginGuide.build("not-an-ip", "", "")
        assertEquals("http://192.168.1.1", hint.adminUrl)
        assertTrue(hint.steps.isNotEmpty())
        assertTrue(hint.commonPasswordHint.isNotBlank())
    }

    @Test
    fun detectsGlInetAndUniFi() {
        val gl = RouterLoginGuide.build("192.168.8.1", null, null)
        assertTrue(gl.brandName.contains("GL.iNet", ignoreCase = true))
        assertTrue(gl.supportsDirectApi)

        val unifi = RouterLoginGuide.build("192.168.1.1", "Ubiquiti UniFi OS", null)
        assertEquals("https://192.168.1.1", unifi.adminUrl)
        assertTrue(unifi.supportsDirectApi)
    }
}
