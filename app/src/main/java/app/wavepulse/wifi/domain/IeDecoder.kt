package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.DecodedIeInfo

/**
 * Pure Kotlin 802.11 Information Element (IE) decoder.
 * Decodes raw (id, bytes) tuples from Android ScanResult.informationElements (API 30+):
 * - IE 11:  BSS Load (connected station count + channel utilization 0..100%)
 * - IE 48:  RSN (group/pairwise ciphers TKIP/CCMP/GCMP, AKM SAE/PSK/FT/EAP, PMF/MFP bits)
 * - IE 54:  Mobility Domain (802.11r Fast BSS Transition)
 * - IE 70:  RM Enabled Capabilities (802.11k Radio Measurement)
 * - IE 127: Extended Capabilities (802.11v BSS Transition Management)
 * - IE 221: Vendor Specific (WPS OUI 00:50:F2:04)
 */
object IeDecoder {

    private const val IE_BSS_LOAD = 11
    private const val IE_RSN = 48
    private const val IE_MOBILITY_DOMAIN = 54
    private const val IE_RM_ENABLED = 70
    private const val IE_EXT_CAPS = 127
    private const val IE_VENDOR = 221

    fun decode(elements: List<Pair<Int, ByteArray>>): DecodedIeInfo {
        if (elements.isEmpty()) return DecodedIeInfo()
        val ids = elements.map { it.first }.distinct().sorted()
        val ciphers = mutableSetOf<String>()
        val akms = mutableSetOf<String>()
        var hasTkip = false
        var hasWps = false
        var pmfCapable = false
        var pmfRequired = false
        var has11k = false
        var has11v = false
        var has11r = false
        var staCount: Int? = null
        var chanUtilPct: Int? = null

        for ((id, raw) in elements) {
            when (id) {
                IE_BSS_LOAD -> if (raw.size >= 5) {
                    staCount = (raw[0].toInt() and 0xFF) or ((raw[1].toInt() and 0xFF) shl 8)
                    val utilRaw = raw[2].toInt() and 0xFF
                    chanUtilPct = ((utilRaw / 255.0) * 100.0).toInt().coerceIn(0, 100)
                }
                IE_MOBILITY_DOMAIN -> has11r = true
                IE_RM_ENABLED -> has11k = true
                IE_EXT_CAPS -> if (raw.size >= 3) {
                    // Byte 2, bit 3 (0x08) = BSS Transition Management (802.11v)
                    has11v = (raw[2].toInt() and 0x08) != 0
                }
                IE_VENDOR -> if (raw.size >= 4) {
                    // Microsoft WPS OUI: 00:50:F2 type 0x04
                    if ((raw[0].toInt() and 0xFF) == 0x00 &&
                        (raw[1].toInt() and 0xFF) == 0x50 &&
                        (raw[2].toInt() and 0xFF) == 0xF2 &&
                        (raw[3].toInt() and 0xFF) == 0x04
                    ) {
                        hasWps = true
                    }
                }
                IE_RSN -> if (raw.size >= 8) {
                    var pos = 2 // version (2 bytes)
                    if (pos + 4 <= raw.size) {
                        val groupCipher = decodeCipherSuite(raw, pos)
                        if (groupCipher != null) {
                            ciphers.add(groupCipher)
                            if (groupCipher == "TKIP") hasTkip = true
                        }
                        pos += 4
                    }
                    if (pos + 2 <= raw.size) {
                        val pairwiseCount = readLe16(raw, pos)
                        pos += 2
                        repeat(pairwiseCount.coerceAtMost(8)) {
                            if (pos + 4 <= raw.size) {
                                val c = decodeCipherSuite(raw, pos)
                                if (c != null) {
                                    ciphers.add(c)
                                    if (c == "TKIP") hasTkip = true
                                }
                                pos += 4
                            }
                        }
                    }
                    if (pos + 2 <= raw.size) {
                        val akmCount = readLe16(raw, pos)
                        pos += 2
                        repeat(akmCount.coerceAtMost(8)) {
                            if (pos + 4 <= raw.size) {
                                decodeAkmSuite(raw, pos)?.let { akm ->
                                    akms.add(akm)
                                    if (akm.startsWith("FT-")) has11r = true
                                }
                                pos += 4
                            }
                        }
                    }
                    if (pos + 2 <= raw.size) {
                        val rsnCaps = readLe16(raw, pos)
                        pmfRequired = (rsnCaps and 0x0040) != 0
                        pmfCapable = (rsnCaps and 0x0080) != 0 || pmfRequired
                    }
                }
            }
        }

        return DecodedIeInfo(
            ieIds = ids,
            cipherSuites = ciphers.toList(),
            akmSuites = akms.toList(),
            hasTkip = hasTkip,
            hasWps = hasWps,
            pmfCapable = pmfCapable,
            pmfRequired = pmfRequired,
            supports80211k = has11k,
            supports80211v = has11v,
            supports80211r = has11r,
            stationCount = staCount,
            channelUtilizationPct = chanUtilPct
        )
    }

    private fun readLe16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun isStandardOui(bytes: ByteArray, offset: Int): Boolean =
        (bytes[offset].toInt() and 0xFF) == 0x00 &&
            (bytes[offset + 1].toInt() and 0xFF) == 0x0F &&
            (bytes[offset + 2].toInt() and 0xFF) == 0xAC

    private fun decodeCipherSuite(bytes: ByteArray, offset: Int): String? {
        if (!isStandardOui(bytes, offset)) return null
        return when (bytes[offset + 3].toInt() and 0xFF) {
            1 -> "WEP-40"
            2 -> "TKIP"
            4 -> "CCMP-128"
            5 -> "WEP-104"
            8 -> "GCMP-128"
            9 -> "GCMP-256"
            10 -> "CCMP-256"
            else -> null
        }
    }

    private fun decodeAkmSuite(bytes: ByteArray, offset: Int): String? {
        if (!isStandardOui(bytes, offset)) return null
        return when (bytes[offset + 3].toInt() and 0xFF) {
            1 -> "802.1X"
            2 -> "PSK"
            3 -> "FT-802.1X"
            4 -> "FT-PSK"
            6 -> "PSK-SHA256"
            8 -> "SAE (WPA3)"
            9 -> "FT-SAE"
            18 -> "OWE"
            else -> null
        }
    }
}
