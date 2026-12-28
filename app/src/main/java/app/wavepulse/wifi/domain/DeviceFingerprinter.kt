package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.DeviceCategory

/**
 * Pure local zero-cloud OS & device-type fingerprinting from open TCP ports,
 * mDNS/UPnP banners, and vendor strings.
 */
object DeviceFingerprinter {

    fun fingerprint(
        openPorts: Collection<Int>,
        banner: String = "",
        vendor: String = "",
        isGateway: Boolean = false
    ): Pair<String, DeviceCategory> {
        val ports = openPorts.toSet()
        val text = "$banner $vendor".lowercase()

        if (isGateway) {
            val os = when {
                "openwrt" in text || "luci" in text -> "OpenWrt / Linux Router"
                "mikrotik" in text || "routeros" in text -> "MikroTik RouterOS"
                "ubiquiti" in text || "unifi" in text -> "UniFi OS Gateway"
                "asus" in text -> "ASUSWRT Router"
                "tp-link" in text || "archer" in text || "deco" in text -> "TP-Link Router"
                "jio" in text -> "Jio Centrum Gateway"
                "airtel" in text -> "Airtel Fiber Gateway"
                else -> "Network Gateway / Router"
            }
            return os to DeviceCategory.SERVER
        }

        return when {
            62078 in ports -> "Apple iOS / iPadOS" to DeviceCategory.PHONE
            8123 in ports || "home assistant" in text -> "Home Assistant OS" to DeviceCategory.SERVER
            554 in ports || "hikvision" in text || "dahua" in text || "camera" in text -> "IP Camera (RTSP)" to DeviceCategory.IOT
            631 in ports || 9100 in ports || "brother" in text || "epson" in text || "laserjet" in text -> "Network Printer (IPP/JetDirect)" to DeviceCategory.IOT
            8008 in ports || 8009 in ports || "chromecast" in text || "google cast" in text -> "Google Cast / Android TV" to DeviceCategory.TV_MEDIA
            3389 in ports -> "Windows (RDP)" to DeviceCategory.LAPTOP
            445 in ports && 139 in ports -> "Windows / Samba NAS" to DeviceCategory.LAPTOP
            "synology" in text || "qnap" in text -> "Linux NAS Appliance" to DeviceCategory.SERVER
            "sonos" in text -> "Sonos Audio" to DeviceCategory.TV_MEDIA
            "playstation" in text -> "PlayStation Console" to DeviceCategory.GAMING
            "xbox" in text -> "Xbox Console" to DeviceCategory.GAMING
            "nintendo" in text -> "Nintendo Console" to DeviceCategory.GAMING
            "espressif" in text || "tuya" in text || "hue" in text || "roborock" in text -> "Embedded IoT (RTOS/ESP)" to DeviceCategory.IOT
            "raspberry" in text -> "Linux (Raspberry Pi)" to DeviceCategory.SERVER
            "airplay" in text || ("apple" in text && 5000 in ports) -> "macOS / Apple TV" to DeviceCategory.TV_MEDIA
            22 in ports && (80 in ports || 443 in ports) -> "Linux / Embedded Server" to DeviceCategory.SERVER
            22 in ports -> "Linux / Unix (SSH)" to DeviceCategory.SERVER
            1883 in ports -> "IoT / MQTT Broker" to DeviceCategory.IOT
            else -> "" to DeviceCategory.UNKNOWN
        }
    }
}
