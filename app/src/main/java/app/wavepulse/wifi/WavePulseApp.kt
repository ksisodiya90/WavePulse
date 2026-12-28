package app.wavepulse.wifi

import android.app.Application
import app.wavepulse.wifi.data.WifiRepository

class WavePulseApp : Application() {
    lateinit var repository: WifiRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = WifiRepository(this)
    }
}
