package app.wavepulse.wifi.data

import android.content.Context
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterProfile

class RouterAdapterFactory {
    private val demoAdapter = DemoRouterAdapter()

    fun create(profile: RouterProfile): RouterAdapter = when (profile.mode) {
        RouterAdapterMode.DEMO -> demoAdapter
        RouterAdapterMode.OPENWRT -> OpenWrtRouterAdapter(profile)
        RouterAdapterMode.CUSTOM_REST -> GenericRestRouterAdapter(profile)
    }
}

class WifiRepository(context: Context) {
    val prefs = PreferencesStore(context)
    val wifiMonitor = AndroidWifiMonitor(context)
    val lanScanner = LanScanner()
    private val adapterFactory = RouterAdapterFactory()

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
