package app.wavepulse.wifi.data

/**
 * Zero-cloud embedded IEEE OUI vendor lookup table (130+ common home/office/ISP prefixes).
 */
object OuiVendorLookup {
    private val prefixes = mapOf(
        // Apple
        "00:17:F2" to "Apple", "00:1B:63" to "Apple", "28:CF:E9" to "Apple",
        "3C:22:FB" to "Apple", "A4:83:E7" to "Apple", "D8:BB:C1" to "Apple",
        "F0:18:98" to "Apple", "14:7D:DA" to "Apple", "70:56:81" to "Apple",
        "AC:BC:32" to "Apple", "BC:52:B7" to "Apple", "DC:A9:04" to "Apple",
        "F4:5C:89" to "Apple", "04:0C:CE" to "Apple", "40:6C:8F" to "Apple",
        // Google
        "3C:5A:B4" to "Google", "54:60:09" to "Google", "F4:F5:D8" to "Google",
        "A4:77:33" to "Google", "D8:EB:46" to "Google", "48:D6:D5" to "Google",
        "F8:8F:CA" to "Google", "94:EB:2C" to "Google", "30:FD:38" to "Google",
        // Samsung
        "00:16:32" to "Samsung", "28:39:5E" to "Samsung", "88:32:9B" to "Samsung",
        "D0:03:DF" to "Samsung", "00:26:37" to "Samsung", "10:1D:C0" to "Samsung",
        "34:23:BA" to "Samsung", "50:CC:F8" to "Samsung", "78:47:1D" to "Samsung",
        "BC:20:A4" to "Samsung", "CC:07:AB" to "Samsung", "F4:42:8F" to "Samsung",
        // OnePlus / Oppo / Realme / Vivo / Xiaomi / Nothing / Motorola
        "48:A4:72" to "OnePlus", "64:A2:F9" to "OnePlus", "94:65:2D" to "OnePlus",
        "C0:EE:FB" to "OnePlus", "1C:4B:D6" to "OPPO", "70:9E:86" to "OPPO",
        "A8:2B:B9" to "Realme", "40:98:4E" to "vivo", "D4:9D:C0" to "vivo",
        "78:A5:04" to "Xiaomi", "64:90:C1" to "Xiaomi", "98:FA:E3" to "Xiaomi",
        "28:6C:07" to "Xiaomi / Roborock", "34:CE:00" to "Xiaomi", "50:64:2B" to "Xiaomi",
        "7C:1D:D9" to "Xiaomi", "8C:BE:BE" to "Xiaomi", "F8:A4:5F" to "Xiaomi",
        "2C:BE:EB" to "Nothing", "14:1A:A3" to "Motorola", "3C:BB:FD" to "Motorola",
        // Routers & Networking (TP-Link, ASUS, Netgear, D-Link, Ubiquiti, MikroTik, Huawei, ZTE, Nokia, Linksys, Cisco)
        "50:C7:BF" to "TP-Link", "AC:15:A2" to "TP-Link", "98:DA:C4" to "TP-Link",
        "14:CC:20" to "TP-Link", "30:B5:C2" to "TP-Link", "54:C8:0F" to "TP-Link",
        "60:32:B1" to "TP-Link", "B0:4E:26" to "TP-Link", "C0:06:C3" to "TP-Link",
        "D8:07:B6" to "TP-Link", "E8:48:B8" to "TP-Link", "F4:F2:6D" to "TP-Link",
        "04:D4:C4" to "ASUSTek", "08:60:6E" to "ASUSTek", "2C:FD:A1" to "ASUSTek",
        "38:D5:47" to "ASUSTek", "50:46:5D" to "ASUSTek", "70:8B:CD" to "ASUSTek",
        "00:14:6C" to "Netgear", "20:E5:2A" to "Netgear", "44:94:FC" to "Netgear",
        "9C:3D:CF" to "Netgear", "A0:40:A0" to "Netgear", "E0:91:F5" to "Netgear",
        "00:1B:11" to "D-Link", "1C:7E:E5" to "D-Link", "28:10:7B" to "D-Link",
        "B8:A3:86" to "D-Link", "C8:BE:19" to "D-Link",
        "18:E8:29" to "Ubiquiti", "74:83:C2" to "Ubiquiti", "24:5A:4C" to "Ubiquiti",
        "44:D9:E7" to "Ubiquiti", "80:2A:A8" to "Ubiquiti", "DC:9F:DB" to "Ubiquiti",
        "F0:9F:C2" to "Ubiquiti", "FC:EC:DA" to "Ubiquiti",
        "00:0C:42" to "MikroTik", "4C:5E:0C" to "MikroTik", "64:D1:54" to "MikroTik",
        "B8:69:F4" to "MikroTik", "CC:2D:E0" to "MikroTik", "DC:2C:6E" to "MikroTik",
        "00:18:82" to "Huawei", "00:E0:FC" to "Huawei", "48:DB:50" to "Huawei",
        "70:7B:E8" to "Huawei", "88:CF:98" to "Huawei", "E0:24:7F" to "Huawei",
        "18:44:E6" to "ZTE", "34:E0:CF" to "ZTE", "D0:15:4A" to "ZTE",
        "00:11:3F" to "Nokia / Alcatel", "40:68:26" to "Nokia", "A4:4C:C8" to "Nokia",
        "00:12:17" to "Cisco / Linksys", "14:91:82" to "Linksys", "C0:56:27" to "Linksys",
        "00:00:0C" to "Cisco", "00:1E:13" to "Cisco", "F8:C2:88" to "Cisco",
        "00:1A:2B" to "Ayecom", "B4:75:0E" to "Belkin", "E4:F4:C6" to "Aruba / HPE",
        // SBC / PC / Chips
        "DC:A6:32" to "Raspberry Pi", "B8:27:EB" to "Raspberry Pi", "E4:5F:01" to "Raspberry Pi",
        "2C:CF:67" to "Raspberry Pi", "D8:3A:DD" to "Raspberry Pi",
        "9C:B6:D0" to "Intel / Rivet", "94:DE:80" to "Intel", "AC:ED:5C" to "Intel",
        "00:15:00" to "Intel", "3C:F8:62" to "Intel", "A4:34:D9" to "Intel",
        "00:E0:4C" to "Realtek", "54:27:1E" to "AzureWave", "00:14:22" to "Dell",
        "D4:BE:D9" to "Dell", "E8:6A:64" to "Lenovo", "00:21:CC" to "Lenovo",
        "3C:D9:2B" to "HP", "00:1F:29" to "HP", "DC:4A:3E" to "HP",
        // Media / Consoles / NAS / Printers
        "FC:F1:52" to "Sony", "00:04:1F" to "Sony", "70:9E:29" to "Sony",
        "00:1E:75" to "LG Electronics", "AC:F1:08" to "LG Electronics",
        "58:FD:B1" to "LG Electronics", "B4:E6:2D" to "LG Electronics",
        "B8:8A:EC" to "Nintendo", "98:B6:E9" to "Nintendo", "00:22:4C" to "Nintendo",
        "00:50:F2" to "Microsoft", "28:18:78" to "Microsoft", "7C:1E:52" to "Microsoft",
        "34:7E:5C" to "Sonos", "78:28:CA" to "Sonos", "48:A6:B8" to "Sonos",
        "00:11:32" to "Synology", "24:5E:BE" to "QNAP",
        "00:1B:A9" to "Brother", "00:26:AB" to "Epson", "00:1E:8F" to "Canon",
        // IoT / Cameras / Smart Home
        "24:0A:C4" to "Espressif", "30:AE:A4" to "Espressif", "84:CC:A8" to "Espressif",
        "C4:4F:33" to "Espressif", "78:E3:6D" to "Espressif", "A4:CF:12" to "Espressif",
        "50:02:91" to "Espressif", "08:3A:F2" to "Espressif",
        "10:D5:61" to "Tuya", "50:8A:06" to "Tuya", "7C:F6:66" to "Tuya",
        "00:17:88" to "Philips Hue", "EC:B5:FA" to "Philips Hue",
        "44:65:0D" to "Amazon", "FC:A1:83" to "Amazon", "68:37:E9" to "Amazon",
        "B0:4A:39" to "Roborock", "2C:AA:8E" to "Wyze", "34:CE:00" to "Aqara / Xiaomi",
        "4C:11:BF" to "Dahua", "C0:56:E3" to "Hikvision", "44:19:B6" to "Hikvision",
        "54:E0:19" to "Ring"
    )

    fun lookup(mac: String): String {
        val clean = mac.trim().uppercase().replace("-", ":")
        if (clean.length < 8) return "Unknown Vendor"
        val key = clean.take(8)
        prefixes[key]?.let { return it }
        // Check IEEE locally administered (randomized MAC) bit (bit 1 of first octet)
        val firstOctet = clean.substring(0, 2).toIntOrNull(16)
        if (firstOctet != null && (firstOctet and 0x02) != 0) {
            return "Randomized MAC"
        }
        return "Unknown Vendor"
    }

    fun isRandomizedMac(mac: String): Boolean {
        val clean = mac.trim().uppercase().replace("-", ":")
        if (clean.length < 2) return false
        val firstOctet = clean.substring(0, 2).toIntOrNull(16) ?: return false
        return (firstOctet and 0x02) != 0
    }
}
