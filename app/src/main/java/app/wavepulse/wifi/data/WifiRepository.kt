package app.wavepulse.wifi.data

import android.content.Context
import android.net.Network
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterProfile

class RouterAdapterFactory(private val wifiNetworkProvider: () -> Network? = { null }) {
    private val unlinkedAdapter = UnlinkedRouterAdapter()

    fun create(profile: RouterProfile): RouterAdapter = when (profile.mode) {
        RouterAdapterMode.NONE -> unlinkedAdapter
        RouterAdapterMode.JIOFIBER -> JioFiberRouterAdapter(profile, wifiNetworkProvider)
        RouterAdapterMode.OPENWRT -> OpenWrtRouterAdapter(profile)
        RouterAdapterMode.CUSTOM_REST -> GenericRestRouterAdapter(profile)
    }
}

class WifiRepository(context: Context) {
    val appContext: Context = context.applicationContext
    val prefs = PreferencesStore(appContext)
    val db = WavePulseDatabase(appContext)
    val wifiMonitor = AndroidWifiMonitor(appContext)
    val lanScanner = LanScanner()
    private val adapterFactory = RouterAdapterFactory { wifiMonitor.getWifiNetwork() }

    private var activeProfile: RouterProfile = RouterProfile()
    private var activeAdapter: RouterAdapter = adapterFactory.create(activeProfile)

    fun adapterFor(profile: RouterProfile): RouterAdapter {
        if (profile != activeProfile) {
            activeProfile = profile
            activeAdapter = adapterFactory.create(profile)
        }
        return activeAdapter
    }

    fun currentAdapter(): RouterAdapter = activeAdapter
}
