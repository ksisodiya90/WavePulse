package app.wavepulse.wifi

import app.wavepulse.wifi.data.AdapterResult
import app.wavepulse.wifi.data.UnlinkedRouterAdapter
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.RouterWifiConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlinkedRouterAdapterTest {

    @Test
    fun reportsHonestFailureInsteadOfSimulatingMutations() = runTest {
        val adapter = UnlinkedRouterAdapter()
        assertFalse(adapter.isConfigured)

        val clients = adapter.fetchClients()
        assertTrue(clients is AdapterResult.Success && clients.data.isEmpty())

        assertTrue(adapter.testConnection() is AdapterResult.Failure)
        assertTrue(adapter.setDeviceBlocked("AA:BB:CC:11:22:33", true) is AdapterResult.Failure)
        assertTrue(adapter.addAllowedDevice("Phone", "AA:BB:CC:11:22:33", DeviceCategory.PHONE, false) is AdapterResult.Failure)
        assertTrue(adapter.removeDevice("AA:BB:CC:11:22:33") is AdapterResult.Failure)
        assertTrue(adapter.setBandwidthLimit("AA:BB:CC:11:22:33", 25, 10) is AdapterResult.Failure)
        assertTrue(adapter.pauseDevice("AA:BB:CC:11:22:33", 30) is AdapterResult.Failure)
        assertTrue(adapter.fetchWifiConfig() is AdapterResult.Failure)
        assertTrue(adapter.updateWifiConfig(RouterWifiConfig(ssid = "Test")) is AdapterResult.Failure)
        assertTrue(adapter.rebootRouter() is AdapterResult.Failure)
    }
}
