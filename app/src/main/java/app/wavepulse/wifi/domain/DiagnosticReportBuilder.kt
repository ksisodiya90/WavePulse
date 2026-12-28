package app.wavepulse.wifi.domain

import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.HealthReport
import app.wavepulse.wifi.model.SpeedTestResult

/**
 * Pure-Kotlin helpers for Bufferbloat grading and privacy-safe plain-text diagnostic reports.
 * Never includes Wi-Fi passwords, router tokens, or private keys.
 */
object DiagnosticReportBuilder {

    /**
     * Grades bufferbloat (latency added under active load) on a standard A+ .. D scale.
     */
    fun gradeBufferbloat(idleMs: Float, loadedMs: Float): String {
        val delta = (loadedMs - idleMs).coerceAtLeast(0f)
        return when {
            delta < 5f -> "A+"
            delta < 20f -> "A"
            delta < 50f -> "B"
            delta < 100f -> "C"
            else -> "D"
        }
    }

    /**
     * Builds a shareable plain-text Wi-Fi diagnostics summary with zero secrets.
     */
    fun buildShareableReport(
        wifi: ConnectedWifiInfo?,
        health: HealthReport?,
        deviceCount: Int,
        nearbyCount: Int,
        recommendedChannel: String?,
        lastSpeed: SpeedTestResult?
    ): String = buildString {
        appendLine("WavePulse Wi-Fi Report")
        appendLine("======================")
        if (wifi == null) {
            appendLine("Status: Not connected to Wi-Fi")
            return@buildString
        }
        appendLine("Network: ${wifi.ssid}")
        appendLine("Status: ${if (wifi.internetValidated) "Online" else if (wifi.isCaptivePortal) "Sign-in needed" else "Local only"}")
        appendLine("Band & Channel: ${wifi.band.label} · Channel ${wifi.channel} (${wifi.channelWidthMhz} MHz)")
        appendLine("Wi-Fi Standard: ${wifi.wifiStandard}")
        appendLine("Signal: ${wifi.rssiDbm} dBm (${wifi.signalBars}/4 bars)")
        appendLine("Link Speed: Down ${wifi.rxSpeedMbps} Mbps / Up ${wifi.txSpeedMbps} Mbps")
        appendLine("Security: ${wifi.security}")
        appendLine("Local IP: ${wifi.localIp}/${wifi.prefixLength} · Router: ${wifi.gatewayIp}")
        appendLine("DNS: ${wifi.dnsServers.ifEmpty { listOf("Unknown") }.joinToString(", ")}")
        appendLine("Private DNS: ${if (wifi.isPrivateDnsActive) wifi.privateDnsServer ?: "Active (Automatic)" else "Off"}")
        appendLine("VPN Active: ${if (wifi.isVpnActive) "Yes" else "No"}")
        wifi.mtu?.let { appendLine("Link MTU: $it bytes") }
        if (wifi.mloLinks.isNotEmpty()) {
            appendLine("Wi-Fi 7 MLO Links: ${wifi.mloLinks.joinToString { "${it.bandLabel} Ch ${it.channel} (${it.rssiDbm} dBm, ${it.stateLabel})" }}")
        }
        if (health != null) {
            appendLine()
            appendLine("Health Score: ${health.overallScore}/100 (${health.grade.label})")
            health.recommendations.take(3).forEach { appendLine("- $it") }
        }
        appendLine()
        appendLine("Connected Devices Found: $deviceCount")
        appendLine("Nearby Networks Scanned: $nearbyCount")
        recommendedChannel?.let { appendLine("Suggested Channel: $it") }
        if (lastSpeed != null) {
            appendLine()
            appendLine("Last Speed Test (${lastSpeed.serverLabel}):")
            appendLine("  Download: ${NetworkFormatters.formatMbps(lastSpeed.downloadMbps)} · Upload: ${NetworkFormatters.formatMbps(lastSpeed.uploadMbps)}")
            val bloat = lastSpeed.loadedPingMs?.let { lp ->
                " · Loaded Ping: ${"%.0f".format(lp)} ms (Bufferbloat ${lastSpeed.bufferbloatGrade ?: gradeBufferbloat(lastSpeed.pingMs, lp)})"
            }.orEmpty()
            appendLine("  Ping: ${"%.1f".format(lastSpeed.pingMs)} ms · Jitter: ${"%.1f".format(lastSpeed.jitterMs)} ms$bloat")
        }
    }.trimEnd()
}
