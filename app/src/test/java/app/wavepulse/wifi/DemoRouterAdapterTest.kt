package app.wavepulse.wifi

import app.wavepulse.wifi.data.AdapterResult
import app.wavepulse.wifi.data.DemoRouterAdapter
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.RouterWifiConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoRouterAdapterTest {

    @Test
    fun addsLimitsBlocksPausesAndRemovesDevice() = runTest {
        val adapter = DemoRouterAdapter()
        val addRes = adapter.addAllowedDevice("Test Tablet", "AA:BB:CC:11:22:33", DeviceCategory.PHONE, false)
        assertTrue(addRes is AdapterResult.Success)

        val limitRes = adapter.setBandwidthLimit("AA:BB:CC:11:22:33", downMbps = 15, upMbps = 5)
        assertTrue(limitRes is AdapterResult.Success)

        val pauseRes = adapter.pauseDevice("AA:BB:CC:11:22:33", 30)
        assertTrue(pauseRes is AdapterResult.Success)

        val clientsAfterLimit = (adapter.fetchClients() as AdapterResult.Success).data
        val tablet = clientsAfterLimit.firstOrNull { it.mac == "AA:BB:CC:11:22:33" }
        assertNotNull(tablet)
        assertEquals(15, tablet!!.downloadLimitMbps)
        assertEquals(5, tablet.uploadLimitMbps)
        assertTrue(tablet.isPaused)
        assertEquals(0f, tablet.downloadMbpsNow)

        val blockRes = adapter.setDeviceBlocked("AA:BB:CC:11:22:33", true)
        assertTrue(blockRes is AdapterResult.Success)

        val removeRes = adapter.removeDevice("AA:BB:CC:11:22:33")
        assertTrue(removeRes is AdapterResult.Success)
    }

    @Test
    fun updatesRouterWifiConfig() = runTest {
        val adapter = DemoRouterAdapter()
        val newCfg = RouterWifiConfig(ssid = "StudioMesh-6E", channel5 = 149, guestEnabled = true, guestLimitMbps = 20)
        adapter.updateWifiConfig(newCfg)
        val fetched = (adapter.fetchWifiConfig() as AdapterResult.Success).data
        assertEquals("StudioMesh-6E", fetched.ssid)
        assertEquals(149, fetched.channel5)
        assertTrue(fetched.guestEnabled)
        assertEquals(20, fetched.guestLimitMbps)
    }
}
