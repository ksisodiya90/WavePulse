package app.wavepulse.wifi.domain

import kotlin.math.roundToInt

object NetworkFormatters {

    fun formatIntIp(ip: Int): String {
        if (ip == 0) return "—"
        return "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
    }

    fun formatMbps(value: Float): String = when {
        value >= 100f -> "${value.roundToInt()} Mbps"
        value >= 10f -> "${"%.1f".format(value)} Mbps"
        value >= 1f -> "${"%.2f".format(value)} Mbps"
        value > 0f -> "${(value * 1000f).roundToInt()} Kbps"
        else -> "0 Mbps"
    }

    fun formatSpeedLimit(limitMbps: Int?): String =
        if (limitMbps == null) "Unlimited" else "$limitMbps Mbps"

    fun formatRemainingTime(pausedUntilMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (pausedUntilMs == null || pausedUntilMs <= nowMs) return ""
        val totalSec = ((pausedUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return when {
            hours > 0 -> "${hours}h ${mins}m left"
            mins > 0 -> "${mins}m ${secs}s left"
            else -> "${secs}s left"
        }
    }

    fun buildWifiQrPayload(ssid: String, password: String, security: String, hidden: Boolean = false): String {
        val type = when {
            security.contains("WEP", ignoreCase = true) -> "WEP"
            security.contains("OPEN", ignoreCase = true) || security.contains("NONE", ignoreCase = true) || password.isEmpty() -> "nopass"
            else -> "WPA"
        }
        val escapedSsid = escapeWifiQr(ssid)
        val escapedPass = escapeWifiQr(password)
        return "WIFI:T:$type;S:$escapedSsid;P:$escapedPass;H:$hidden;;"
    }

    fun escapeWifiQr(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
            .replace("\"", "\\\"")

    fun isValidMac(mac: String): Boolean {
        val normalized = mac.trim().uppercase()
        return Regex("^([0-9A-F]{2}[:-]){5}([0-9A-F]{2})$").matches(normalized)
    }

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            val n = part.toIntOrNull() ?: return false
            n in 0..255
        }
    }

    fun subnetPrefix(localIp: String): String? {
        if (!isValidIpv4(localIp)) return null
        val parts = localIp.split(".")
        return "${parts[0]}.${parts[1]}.${parts[2]}."
    }

    fun formatScheduleTime(hour: Int, minute: Int): String =
        "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formatDataMb(mb: Int): String =
        if (mb >= 1024) "${"%.1f".format(mb / 1024f)} GB" else "$mb MB"
}
