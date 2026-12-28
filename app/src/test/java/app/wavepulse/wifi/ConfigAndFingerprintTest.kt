package app.wavepulse.wifi

import app.wavepulse.wifi.domain.ConfigDiffEngine
import app.wavepulse.wifi.domain.DeviceFingerprinter
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.RouterWifiConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigAndFingerprintTest {

    @Test
    fun generatesDryRunDiffAndOpenWrtTemplate() {
        val before = RouterWifiConfig(ssid = "Home", channel24 = 6, channel5 = 36, txPowerPercent = 100)
        val after = before.copy(ssid = "Home-6E", channel24 = 11, channel5 = 149, txPowerPercent = 75)
        val diffs = ConfigDiffEngine.diff(before, after)
        assertEquals(4, diffs.size)
        val template = ConfigDiffEngine.formatOpenWrtTemplate(after)
        assertTrue(template.contains("uci set wireless.default_radio0.ssid='Home-6E'"))
        assertTrue(template.contains("uci set wireless.radio1.channel='149'"))
        assertTrue(template.contains("uci commit wireless && wifi reload"))
    }

    @Test
    fun fingerprintsDevicesFromPortsAndBanners() {
        val (ios, iosCat) = DeviceFingerprinter.fingerprint(listOf(62078))
        assertEquals("Apple iOS / iPadOS", ios)
        assertEquals(DeviceCategory.PHONE, iosCat)

        val (gw, gwCat) = DeviceFingerprinter.fingerprint(listOf(80, 443), banner = "LuCI - OpenWrt", isGateway = true)
        assertEquals("OpenWrt / Linux Router", gw)
        assertEquals(DeviceCategory.SERVER, gwCat)

        val (cam, camCat) = DeviceFingerprinter.fingerprint(listOf(554))
        assertEquals("IP Camera (RTSP)", cam)
        assertEquals(DeviceCategory.IOT, camCat)
    }

    @Test
    fun redactsSecretsAndEscapesOpenWrtSsid() {
        val sensitive = RouterWifiConfig(
            ssid = "Bob's\nWiFi",
            password = "super-secret-password",
            guestPassword = "guest-secret-password"
        )
        val redacted = ConfigDiffEngine.redactSecrets(sensitive)
        assertEquals("", redacted.password)
        assertEquals("", redacted.guestPassword)

        val jsonTemplate = ConfigDiffEngine.formatJsonTemplate(sensitive)
        assertTrue(!jsonTemplate.contains("super-secret-password"))
        assertTrue(!jsonTemplate.contains("guest-secret-password"))
        assertTrue(jsonTemplate.contains("<redacted>"))

        val diffs = ConfigDiffEngine.diff(sensitive, sensitive.copy(guestPassword = "new-guest-password"))
        assertEquals(1, diffs.size)
        assertEquals("Guest Password", diffs.first().field)
        assertTrue(!diffs.first().after.contains("new-guest-password"))

        val uci = ConfigDiffEngine.formatOpenWrtTemplate(sensitive)
        assertTrue(uci.contains("uci set wireless.default_radio0.ssid='Bob'\\''sWiFi'"))
    }
}
