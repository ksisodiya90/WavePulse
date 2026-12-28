package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.ConfigDiffItem
import app.wavepulse.wifi.model.RouterWifiConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Generates human-readable dry-run diffs before applying router config changes,
 * plus guided copyable OpenWrt UCI and REST JSON templates.
 */
object ConfigDiffEngine {

    private val prettyJson = Json { prettyPrint = true; encodeDefaults = true }

    fun diff(before: RouterWifiConfig, after: RouterWifiConfig): List<ConfigDiffItem> {
        val items = mutableListOf<ConfigDiffItem>()
        if (before.ssid != after.ssid) items += ConfigDiffItem("SSID", before.ssid, after.ssid)
        if (before.password != after.password) items += ConfigDiffItem("Password", mask(before.password), mask(after.password))
        if (before.security != after.security) items += ConfigDiffItem("Security", before.security, after.security)
        if (before.channel24 != after.channel24) items += ConfigDiffItem("2.4 GHz Channel", "Ch ${before.channel24}", "Ch ${after.channel24}")
        if (before.channel5 != after.channel5) items += ConfigDiffItem("5 GHz Channel", "Ch ${before.channel5}", "Ch ${after.channel5}")
        if (before.channel6 != after.channel6) items += ConfigDiffItem("6 GHz Channel", "Ch ${before.channel6}", "Ch ${after.channel6}")
        if (before.channelWidth5Mhz != after.channelWidth5Mhz) items += ConfigDiffItem("5 GHz Width", "${before.channelWidth5Mhz} MHz", "${after.channelWidth5Mhz} MHz")
        if (before.txPowerPercent != after.txPowerPercent) items += ConfigDiffItem("TX Power", "${before.txPowerPercent}%", "${after.txPowerPercent}%")
        if (before.dnsPrimary != after.dnsPrimary || before.dnsSecondary != after.dnsSecondary) {
            items += ConfigDiffItem("DNS", "${before.dnsPrimary}, ${before.dnsSecondary}", "${after.dnsPrimary}, ${after.dnsSecondary}")
        }
        if (before.bandSteering != after.bandSteering) items += ConfigDiffItem("Band Steering", onOff(before.bandSteering), onOff(after.bandSteering))
        if (before.hiddenSsid != after.hiddenSsid) items += ConfigDiffItem("Hidden SSID", onOff(before.hiddenSsid), onOff(after.hiddenSsid))
        if (before.wmmEnabled != after.wmmEnabled) items += ConfigDiffItem("WMM QoS", onOff(before.wmmEnabled), onOff(after.wmmEnabled))
        if (before.upnpEnabled != after.upnpEnabled) items += ConfigDiffItem("UPnP", onOff(before.upnpEnabled), onOff(after.upnpEnabled))
        if (before.guestEnabled != after.guestEnabled) items += ConfigDiffItem("Guest Wi-Fi", onOff(before.guestEnabled), onOff(after.guestEnabled))
        if (before.guestSsid != after.guestSsid) items += ConfigDiffItem("Guest SSID", before.guestSsid, after.guestSsid)
        if (before.guestPassword != after.guestPassword) items += ConfigDiffItem("Guest Password", mask(before.guestPassword), mask(after.guestPassword))
        if (before.guestIsolated != after.guestIsolated) items += ConfigDiffItem("Guest Isolation", onOff(before.guestIsolated), onOff(after.guestIsolated))
        if (before.guestLimitMbps != after.guestLimitMbps) items += ConfigDiffItem("Guest Cap", "${before.guestLimitMbps} Mbps", "${after.guestLimitMbps} Mbps")
        return items
    }

    /** Strips sensitive Wi-Fi passphrases before persisting audit snapshots to local SQLite. */
    fun redactSecrets(cfg: RouterWifiConfig): RouterWifiConfig = cfg.copy(
        password = "",
        guestPassword = ""
    )

    fun formatOpenWrtTemplate(cfg: RouterWifiConfig): String = buildString {
        appendLine("# WavePulse Guided OpenWrt UCI Template (review before running via SSH)")
        appendLine("uci set wireless.default_radio0.ssid='${shellSingleQuote(cfg.ssid)}'")
        appendLine("uci set wireless.radio0.channel='${cfg.channel24}'")
        appendLine("uci set wireless.radio1.channel='${cfg.channel5}'")
        appendLine("uci set wireless.radio1.htmode='HE${cfg.channelWidth5Mhz}'")
        appendLine("uci set wireless.default_radio0.hidden='${if (cfg.hiddenSsid) 1 else 0}'")
        appendLine("uci set wireless.default_radio0.encryption='${if ("WPA3" in cfg.security) "sae-mixed" else "psk2"}'")
        if (cfg.txPowerPercent < 100) {
            appendLine("# Adjust TX power (dBm) per local regulatory limits")
            appendLine("uci set wireless.radio1.txpower='${(cfg.txPowerPercent * 20) / 100}'")
        }
        appendLine("uci commit wireless && wifi reload")
    }

    fun formatJsonTemplate(cfg: RouterWifiConfig): String = prettyJson.encodeToString(
        cfg.copy(
            password = if (cfg.password.isNotEmpty()) "<redacted>" else "",
            guestPassword = if (cfg.guestPassword.isNotEmpty()) "<redacted>" else ""
        )
    )

    private fun shellSingleQuote(value: String): String =
        value.replace("\r", "").replace("\n", "").replace("'", "'\\''")

    private fun onOff(v: Boolean) = if (v) "On" else "Off"
    private fun mask(s: String) = if (s.isEmpty()) "(empty)" else "••••(${s.length})"
}
