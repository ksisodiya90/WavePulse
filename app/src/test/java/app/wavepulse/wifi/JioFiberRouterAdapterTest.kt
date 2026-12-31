package app.wavepulse.wifi

import app.wavepulse.wifi.data.AdapterResult
import app.wavepulse.wifi.data.JioFiberParser
import app.wavepulse.wifi.data.JioFiberRouterAdapter
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.WifiBand
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JioFiberRouterAdapterTest {

    private val sampleTopologyJson = """
        {
          "Response_Code": "200",
          "Result": "OK",
          "Topology": [
            {
              "Device_Type": "CAP",
              "Device_ModelNumber": "JCO4032",
              "Device_Name": "My Jio Fiber",
              "Device_MAC": "AA:BB:CC:11:22:33",
              "WiFi_Enable": "1",
              "Mesh_Enable": "0",
              "Device": {
                "Device_FWVersion": "SRCMTF1_JCO4032_R2.30",
                "Device_IPv4Address": "192.168.29.1"
              },
              "Common": {
                "radios": [
                  { "radio_type": "radio_24", "base_mac": "aa:bb:cc:11:22:34", "AP_Name": "0", "WiFi_AP_Enable": "True" },
                  { "radio_type": "radio_5", "base_mac": "aa:bb:cc:11:22:38", "AP_Name": "3", "WiFi_AP_Enable": "True" }
                ]
              },
              "Clients": [
                {
                  "MAC": "10:20:30:40:50:60",
                  "IPv4Address": "192.168.29.2",
                  "Device_NickName": "Living Room TV",
                  "Connection Type": "wireless",
                  "SignalStrength": "-58",
                  "Common": { "radios": [ { "radio_type": "radio_5" } ] }
                },
                {
                  "MAC": "10-20-30-40-50-77",
                  "IPv4Address": "192.168.29.9",
                  "Device_NickName": "",
                  "Connection Type": "wired",
                  "SignalStrength": "0",
                  "Common": { "radios": [] }
                }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesTopologyMetaAndClients() {
        val obj = JioFiberParser.parseJsonObject(sampleTopologyJson)!!
        val meta = JioFiberParser.parseTopologyMeta(obj)!!
        assertEquals("JCO4032", meta.modelNumber)
        assertEquals("SRCMTF1_JCO4032_R2.30", meta.firmwareVersion)
        assertEquals("AA:BB:CC:11:22:33", meta.deviceMac)
        assertTrue(meta.wifiEnabled)
        assertFalse(meta.meshEnabled)
        assertEquals(2, meta.clientCount)
        assertEquals("3", meta.radioIndexByBaseMac["AA:BB:CC:11:22:38"])

        val clients = JioFiberParser.parseTopologyClients(obj)
        assertEquals(2, clients.size)
        val tv = clients.first { it.ip == "192.168.29.2" }
        assertEquals("Living Room TV", tv.name)
        assertEquals(WifiBand.BAND_5, tv.band)
        assertEquals(-58, tv.signalDbm)
        assertEquals("JioFiber Wi-Fi", tv.discoveredVia)

        val wired = clients.first { it.ip == "192.168.29.9" }
        assertEquals("10:20:30:40:50:77", wired.mac)
        assertEquals("JioFiber LAN", wired.discoveredVia)
        assertNull(wired.signalDbm)
    }

    @Test
    fun parsesSsidSlotsWithTopologyIndexMapping() {
        val metaObj = JioFiberParser.parseJsonObject(sampleTopologyJson)!!
        val meta = JioFiberParser.parseTopologyMeta(metaObj)!!
        val ssidJson = """
            {
              "Device_MAC": "AA:BB:CC:11:22:33",
              "Response_Code": "200",
              "Result": "OK",
              "WIFISON_SSID": [
                {
                  "Common": { "radios": [ { "radio_type": "radio_24", "base_mac": "AA:BB:CC:11:22:34" } ] },
                  "WiFi_AP_SSID": "HomeJio",
                  "WiFi_AP_Password": "Password123",
                  "WiFi_AP_Enable": "True",
                  "WiFi_BSS_Type": "FH"
                },
                {
                  "Common": { "radios": [ { "radio_type": "radio_5", "base_mac": "AA:BB:CC:11:22:38" } ] },
                  "WiFi_AP_SSID": "HomeJio",
                  "WiFi_AP_Password": "Password123",
                  "WiFi_AP_Enable": "True",
                  "WiFi_BSS_Type": "FH"
                },
                {
                  "Common": { "radios": [ { "radio_type": "radio_24", "base_mac": "AA:BB:CC:11:22:35" } ] },
                  "WiFi_AP_SSID": "HomeJio-Guest",
                  "WiFi_AP_Password": "GuestPass12",
                  "WiFi_AP_Enable": "False",
                  "WiFi_BSS_Type": "FH"
                }
              ]
            }
        """.trimIndent()
        val (mac, slots) = JioFiberParser.parseSsidSlots(
            JioFiberParser.parseJsonObject(ssidJson)!!,
            meta.radioIndexByBaseMac
        )
        assertEquals("AA:BB:CC:11:22:33", mac)
        assertEquals(3, slots.size)
        assertEquals("0", slots[0].apIndex)
        assertEquals("3", slots[1].apIndex)
        assertTrue(slots[0].enabled)
        assertFalse(slots[2].enabled)
        assertEquals("HomeJio-Guest", slots[2].ssid)
    }

    @Test
    fun detectsLoginStatusCookiesTokensAndErrors() {
        val conflict = JioFiberParser.parseJsonObject("""{"Response_Code":"409","Result":"Conflict","Error_Message":"An Active Session already exists for the User"}""")!!
        assertTrue(JioFiberParser.isConflictResponse(conflict))
        assertFalse(JioFiberParser.isOkResponse(conflict))

        val authErr = JioFiberParser.parseJsonObject("""{"Result":"Error-Auth","Response_Code":"401","Error_Message":"Error-Auth"}""")!!
        assertTrue(JioFiberParser.isAuthError(200, authErr))

        val cookie = JioFiberParser.extractCookieValue(
            listOf("other=1; Path=/", "TeamF1Login=abc123def; Path=/; HttpOnly"),
            "TeamF1Login"
        )
        assertEquals("abc123def", cookie)

        val token = JioFiberParser.extractTeamF1Token("""<input type="hidden" name="token" value="XYZ987_ab">""")
        assertEquals("XYZ987_ab", token)

        assertNotNull(JioFiberParser.parsePlatformLoginError("<h1 class=\"unAuthorised\">Unauthorized</h1>"))
        assertNotNull(JioFiberParser.parsePlatformLoginError("An Active Session already exists for the User 'admin'."))
        assertNull(JioFiberParser.parsePlatformLoginError("<form><input type=\"hidden\" name=\"token\" value=\"ok123\"></form>"))
    }

    @Test
    fun parsesPlatformFallbackClientTables() {
        val apHtml = """<table><tr class="gradeA"><td>Enabled</td><td>ap1</td><td>HomeJio-5G</td></tr></table>"""
        val wlHtml = """<table><tr class="gradeA"><td>ap1</td><td>11:22:33:44:55:66</td><td>WPA2</td></tr></table>"""
        val dhcpHtml = """<table><tr class="gradeA"><td>192.168.29.45</td><td>MyLaptop</td><td>11:22:33:44:55:66</td></tr></table>"""
        val clients = JioFiberParser.parsePlatformClients(dhcpHtml, wlHtml, apHtml)
        assertEquals(1, clients.size)
        assertEquals("192.168.29.45", clients[0].ip)
        assertEquals("MyLaptop", clients[0].name)
        assertEquals(WifiBand.BAND_5, clients[0].band)
    }

    @Test
    fun refusesPublicHostAndReturnsHonestUnsupportedResults() = runBlocking {
        val publicAdapter = JioFiberRouterAdapter(
            RouterProfile(mode = RouterAdapterMode.JIOFIBER, host = "example.com", username = "admin", apiToken = "secret")
        )
        assertTrue(publicAdapter.testConnection() is AdapterResult.Failure)

        val lanAdapter = JioFiberRouterAdapter(
            RouterProfile(mode = RouterAdapterMode.JIOFIBER, host = "192.168.29.1", username = "admin", apiToken = "secret")
        )
        assertTrue(lanAdapter.setDeviceBlocked("11:22:33:44:55:66", true) is AdapterResult.Failure)
        assertTrue(lanAdapter.setBandwidthLimit("11:22:33:44:55:66", 10, 5) is AdapterResult.Failure)
        assertTrue(lanAdapter.setGuestWifiEnabled(false) is AdapterResult.Failure)
        assertTrue(lanAdapter.addAllowedDevice("Test", "11:22:33:44:55:66", DeviceCategory.PHONE, false) is AdapterResult.Failure)
    }

    @Test
    fun normalizesHostsChecksSubnetAndDescribesNetworkErrors() {
        assertEquals("192.168.29.1", JioFiberParser.normalizeHost("http://192.168.29.1/"))
        assertEquals("192.168.31.1", JioFiberParser.normalizeHost("HTTPS://192.168.31.1/platform.cgi?page=index.html"))
        assertEquals("192.168.1.1", JioFiberParser.normalizeHost(" 192.168.1.1 "))

        assertTrue(JioFiberParser.isSameSubnet24("192.168.29.42", "192.168.29.1"))
        assertFalse(JioFiberParser.isSameSubnet24("192.168.29.42", "192.168.1.1"))

        assertTrue(JioFiberParser.isStreamDropError(java.io.EOFException("unexpected end")))
        assertTrue(JioFiberParser.isStreamDropError(java.net.SocketException("reset")))
        assertFalse(JioFiberParser.isStreamDropError(java.net.SocketTimeoutException("timeout")))

        assertTrue(JioFiberParser.describeNetworkError("192.168.1.1", java.net.SocketTimeoutException()).contains("Timed out"))
        assertTrue(JioFiberParser.describeNetworkError("192.168.1.1", java.net.ConnectException()).contains("refused"))
        assertTrue(JioFiberParser.describeNetworkError("192.168.1.1", java.net.UnknownServiceException()).contains("security policy"))
        assertEquals("Jio Centrum", JioFiberParser.extractHtmlTitle("<html><head><title>Jio Centrum</title></head></html>"))
    }
}
