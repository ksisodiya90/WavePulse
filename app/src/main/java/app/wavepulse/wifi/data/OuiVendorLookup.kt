package app.wavepulse.wifi.data

/**
 * Lightweight embedded OUI prefix lookup for identifying common home/office LAN vendors offline.
 */
object OuiVendorLookup {
    private val prefixes = mapOf(
        "00:1A:2B" to "Ayecom",
        "00:17:F2" to "Apple",
        "3C:22:FB" to "Apple",
        "A4:83:E7" to "Apple",
        "F0:18:98" to "Apple",
        "D8:BB:C1" to "Apple",
        "28:CF:E9" to "Apple",
        "DC:A6:32" to "Raspberry Pi",
        "B8:27:EB" to "Raspberry Pi",
        "E4:5F:01" to "Raspberry Pi",
        "2C:CF:67" to "Raspberry Pi",
        "3C:5A:B4" to "Google",
        "54:60:09" to "Google",
        "F4:F5:D8" to "Google",
        "A4:77:33" to "Google",
        "9C:B6:D0" to "Rivet / Intel",
        "00:1B:63" to "Apple",
        "04:D4:C4" to "ASUSTek",
        "50:C7:BF" to "TP-Link",
        "AC:15:A2" to "TP-Link",
        "98:DA:C4" to "TP-Link",
        "24:0A:C4" to "Espressif",
        "30:AE:A4" to "Espressif",
        "84:CC:A8" to "Espressif",
        "C4:4F:33" to "Espressif",
        "78:E3:6D" to "Espressif",
        "00:1E:75" to "LG Electronics",
        "AC:F1:08" to "LG Electronics",
        "58:FD:B1" to "LG Electronics",
        "B4:E6:2D" to "LG Electronics",
        "00:16:32" to "Samsung",
        "28:39:5E" to "Samsung",
        "88:32:9B" to "Samsung",
        "D0:03:DF" to "Samsung",
        "FC:F1:52" to "Sony",
        "00:04:1F" to "Sony",
        "70:9E:29" to "Sony",
        "B8:8A:EC" to "Nintendo",
        "78:A5:04" to "Xiaomi",
        "64:90:C1" to "Xiaomi",
        "98:FA:E3" to "Xiaomi",
        "28:6C:07" to "Roborock / Xiaomi",
        "B0:4A:39" to "Roborock",
        "44:65:0D" to "Amazon",
        "FC:A1:83" to "Amazon",
        "00:17:88" to "Philips Hue",
        "34:7E:5C" to "Sonos",
        "78:28:CA" to "Sonos",
        "00:14:22" to "Dell",
        "3C:D9:2B" to "HP",
        "E8:6A:64" to "Lenovo",
        "94:DE:80" to "Intel",
        "AC:ED:5C" to "Intel",
        "48:A4:72" to "OnePlus",
        "64:A2:F9" to "OnePlus",
        "18:E8:29" to "Ubiquiti",
        "74:83:C2" to "Ubiquiti"
    )

    fun lookup(mac: String): String {
        val normalized = mac.trim().uppercase().replace("-", ":")
        val key = normalized.take(8)
        return prefixes[key] ?: "Unknown Vendor"
    }
}
