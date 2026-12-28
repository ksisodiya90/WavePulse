package app.wavepulse.wifi.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import app.wavepulse.wifi.model.ConfigAuditEntry
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.HeatmapPoint
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.RoamingEvent
import app.wavepulse.wifi.model.WifiSnapshotRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local-first SQLite history & inventory database (zero cloud, zero extra ORM bloat).
 * Stores Wi-Fi snapshots, roaming events, persistent device inventory, floor-plan heatmaps,
 * and router config audit/rollback records.
 */
class WavePulseDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE wifi_snapshots (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                ssid TEXT NOT NULL,
                bssid TEXT NOT NULL,
                rssi_dbm INTEGER NOT NULL,
                channel INTEGER NOT NULL,
                band TEXT NOT NULL,
                width_mhz INTEGER NOT NULL,
                standard TEXT NOT NULL,
                security TEXT NOT NULL,
                link_speed_mbps INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_snap_ts ON wifi_snapshots(timestamp_ms DESC)")

        db.execSQL(
            """
            CREATE TABLE roaming_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                ssid TEXT NOT NULL,
                from_bssid TEXT NOT NULL,
                to_bssid TEXT NOT NULL,
                from_rssi INTEGER NOT NULL,
                to_rssi INTEGER NOT NULL,
                from_channel INTEGER NOT NULL,
                to_channel INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE device_inventory (
                dev_key TEXT PRIMARY KEY,
                ip TEXT NOT NULL,
                mac TEXT NOT NULL,
                hostname TEXT NOT NULL,
                custom_label TEXT,
                notes TEXT NOT NULL DEFAULT '',
                os_fingerprint TEXT NOT NULL DEFAULT '',
                open_ports_csv TEXT NOT NULL DEFAULT '',
                vendor TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT 'UNKNOWN',
                discovered_via TEXT NOT NULL DEFAULT '',
                static_ip_note TEXT NOT NULL DEFAULT '',
                vlan_note TEXT NOT NULL DEFAULT '',
                is_trusted INTEGER NOT NULL DEFAULT 0,
                first_seen_ms INTEGER NOT NULL,
                last_seen_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE heatmap_points (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                floor_plan_name TEXT NOT NULL,
                x_frac REAL NOT NULL,
                y_frac REAL NOT NULL,
                ssid TEXT NOT NULL,
                bssid TEXT NOT NULL,
                rssi_dbm INTEGER NOT NULL,
                channel INTEGER NOT NULL,
                band TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE config_audit (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                adapter_name TEXT NOT NULL,
                summary TEXT NOT NULL,
                diff_text TEXT NOT NULL,
                previous_config_json TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial v1 schema
    }

    suspend fun insertSnapshot(row: WifiSnapshotRow) = withContext(Dispatchers.IO) {
        runCatching {
            val cv = ContentValues().apply {
                put("timestamp_ms", row.timestampMs)
                put("ssid", row.ssid)
                put("bssid", row.bssid)
                put("rssi_dbm", row.rssiDbm)
                put("channel", row.channel)
                put("band", row.band)
                put("width_mhz", row.widthMhz)
                put("standard", row.standard)
                put("security", row.security)
                put("link_speed_mbps", row.linkSpeedMbps)
            }
            writableDatabase.insert("wifi_snapshots", null, cv)
            // Keep latest 1,500 snapshots to keep DB lean
            writableDatabase.execSQL(
                "DELETE FROM wifi_snapshots WHERE id NOT IN (SELECT id FROM wifi_snapshots ORDER BY timestamp_ms DESC LIMIT 1500)"
            )
        }
    }

    suspend fun getRecentSnapshots(limit: Int = 120): List<WifiSnapshotRow> = withContext(Dispatchers.IO) {
        val out = mutableListOf<WifiSnapshotRow>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, timestamp_ms, ssid, bssid, rssi_dbm, channel, band, width_mhz, standard, security, link_speed_mbps FROM wifi_snapshots ORDER BY timestamp_ms DESC LIMIT ?",
                arrayOf(limit.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    out += WifiSnapshotRow(
                        id = c.getLong(0),
                        timestampMs = c.getLong(1),
                        ssid = c.getString(2),
                        bssid = c.getString(3),
                        rssiDbm = c.getInt(4),
                        channel = c.getInt(5),
                        band = c.getString(6),
                        widthMhz = c.getInt(7),
                        standard = c.getString(8),
                        security = c.getString(9),
                        linkSpeedMbps = c.getInt(10)
                    )
                }
            }
        }
        out
    }

    suspend fun insertRoamingEvent(ev: RoamingEvent) = withContext(Dispatchers.IO) {
        runCatching {
            val cv = ContentValues().apply {
                put("timestamp_ms", ev.timestampMs)
                put("ssid", ev.ssid)
                put("from_bssid", ev.fromBssid)
                put("to_bssid", ev.toBssid)
                put("from_rssi", ev.fromRssi)
                put("to_rssi", ev.toRssi)
                put("from_channel", ev.fromChannel)
                put("to_channel", ev.toChannel)
            }
            writableDatabase.insert("roaming_events", null, cv)
            writableDatabase.execSQL(
                "DELETE FROM roaming_events WHERE id NOT IN (SELECT id FROM roaming_events ORDER BY timestamp_ms DESC LIMIT 200)"
            )
        }
    }

    suspend fun getRoamingEvents(limit: Int = 50): List<RoamingEvent> = withContext(Dispatchers.IO) {
        val out = mutableListOf<RoamingEvent>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, timestamp_ms, ssid, from_bssid, to_bssid, from_rssi, to_rssi, from_channel, to_channel FROM roaming_events ORDER BY timestamp_ms DESC LIMIT ?",
                arrayOf(limit.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    out += RoamingEvent(
                        id = c.getLong(0),
                        timestampMs = c.getLong(1),
                        ssid = c.getString(2),
                        fromBssid = c.getString(3),
                        toBssid = c.getString(4),
                        fromRssi = c.getInt(5),
                        toRssi = c.getInt(6),
                        fromChannel = c.getInt(7),
                        toChannel = c.getInt(8)
                    )
                }
            }
        }
        out
    }

    suspend fun upsertDevice(device: NetworkDevice) = withContext(Dispatchers.IO) {
        runCatching {
            val key = device.mac.ifBlank { device.ip }
            if (key.isBlank()) return@runCatching
            val now = System.currentTimeMillis()
            val existingFirstSeen = getDeviceFirstSeen(key) ?: now
            val cv = ContentValues().apply {
                put("dev_key", key)
                put("ip", device.ip)
                put("mac", device.mac)
                put("hostname", device.name)
                put("custom_label", device.customNickname)
                put("notes", device.notes)
                put("os_fingerprint", device.osFingerprint)
                put("open_ports_csv", device.openPorts.joinToString(","))
                put("vendor", device.vendor)
                put("category", device.category.name)
                put("discovered_via", device.discoveredVia)
                put("static_ip_note", device.staticIpNote)
                put("vlan_note", device.vlanNote)
                put("is_trusted", if (device.isTrusted) 1 else 0)
                put("first_seen_ms", existingFirstSeen)
                put("last_seen_ms", now)
            }
            writableDatabase.insertWithOnConflict("device_inventory", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private fun getDeviceFirstSeen(key: String): Long? = runCatching {
        readableDatabase.rawQuery(
            "SELECT first_seen_ms FROM device_inventory WHERE dev_key = ?",
            arrayOf(key)
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
    }.getOrNull()

    suspend fun getAllInventory(): List<NetworkDevice> = withContext(Dispatchers.IO) {
        val out = mutableListOf<NetworkDevice>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT dev_key, ip, mac, hostname, custom_label, notes, os_fingerprint, open_ports_csv, vendor, category, discovered_via, static_ip_note, vlan_note, is_trusted, first_seen_ms, last_seen_ms FROM device_inventory ORDER BY last_seen_ms DESC",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val key = c.getString(0)
                    val portsCsv = c.getString(7)
                    val ports = if (portsCsv.isBlank()) emptyList() else portsCsv.split(",").mapNotNull { it.toIntOrNull() }
                    val cat = runCatching { DeviceCategory.valueOf(c.getString(9)) }.getOrDefault(DeviceCategory.UNKNOWN)
                    out += NetworkDevice(
                        id = "inv-$key",
                        ip = c.getString(1),
                        mac = c.getString(2),
                        name = c.getString(3),
                        customNickname = c.getString(4),
                        notes = c.getString(5),
                        osFingerprint = c.getString(6),
                        openPorts = ports,
                        vendor = c.getString(8),
                        category = cat,
                        discoveredVia = c.getString(10),
                        staticIpNote = c.getString(11),
                        vlanNote = c.getString(12),
                        isTrusted = c.getInt(13) == 1,
                        firstSeenMs = c.getLong(14),
                        lastSeenMs = c.getLong(15),
                        isOnline = false,
                        isDiscoveredLive = true
                    )
                }
            }
        }
        out
    }

    suspend fun deleteDeviceRecord(macOrIp: String) = withContext(Dispatchers.IO) {
        runCatching {
            writableDatabase.delete("device_inventory", "dev_key = ?", arrayOf(macOrIp))
        }
    }

    suspend fun insertHeatmapPoint(pt: HeatmapPoint) = withContext(Dispatchers.IO) {
        runCatching {
            val cv = ContentValues().apply {
                put("floor_plan_name", pt.floorPlanName)
                put("x_frac", pt.xFrac)
                put("y_frac", pt.yFrac)
                put("ssid", pt.ssid)
                put("bssid", pt.bssid)
                put("rssi_dbm", pt.rssiDbm)
                put("channel", pt.channel)
                put("band", pt.band)
                put("timestamp_ms", pt.timestampMs)
            }
            writableDatabase.insert("heatmap_points", null, cv)
        }
    }

    suspend fun getHeatmapPoints(floorPlanName: String? = null): List<HeatmapPoint> = withContext(Dispatchers.IO) {
        val out = mutableListOf<HeatmapPoint>()
        runCatching {
            val query = if (floorPlanName.isNullOrBlank()) {
                readableDatabase.rawQuery(
                    "SELECT id, floor_plan_name, x_frac, y_frac, ssid, bssid, rssi_dbm, channel, band, timestamp_ms FROM heatmap_points ORDER BY timestamp_ms ASC",
                    null
                )
            } else {
                readableDatabase.rawQuery(
                    "SELECT id, floor_plan_name, x_frac, y_frac, ssid, bssid, rssi_dbm, channel, band, timestamp_ms FROM heatmap_points WHERE floor_plan_name = ? ORDER BY timestamp_ms ASC",
                    arrayOf(floorPlanName)
                )
            }
            query.use { c ->
                while (c.moveToNext()) {
                    out += HeatmapPoint(
                        id = c.getLong(0),
                        floorPlanName = c.getString(1),
                        xFrac = c.getFloat(2),
                        yFrac = c.getFloat(3),
                        ssid = c.getString(4),
                        bssid = c.getString(5),
                        rssiDbm = c.getInt(6),
                        channel = c.getInt(7),
                        band = c.getString(8),
                        timestampMs = c.getLong(9)
                    )
                }
            }
        }
        out
    }

    suspend fun clearHeatmap(floorPlanName: String) = withContext(Dispatchers.IO) {
        runCatching {
            writableDatabase.delete("heatmap_points", "floor_plan_name = ?", arrayOf(floorPlanName))
        }
    }

    suspend fun insertConfigAudit(entry: ConfigAuditEntry) = withContext(Dispatchers.IO) {
        runCatching {
            val cv = ContentValues().apply {
                put("timestamp_ms", entry.timestampMs)
                put("adapter_name", entry.adapterName)
                put("summary", entry.summary)
                put("diff_text", entry.diffText)
                put("previous_config_json", entry.previousConfigJson)
            }
            writableDatabase.insert("config_audit", null, cv)
            writableDatabase.execSQL(
                "DELETE FROM config_audit WHERE id NOT IN (SELECT id FROM config_audit ORDER BY timestamp_ms DESC LIMIT 50)"
            )
        }
    }

    suspend fun getConfigAudit(): List<ConfigAuditEntry> = withContext(Dispatchers.IO) {
        val out = mutableListOf<ConfigAuditEntry>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, timestamp_ms, adapter_name, summary, diff_text, previous_config_json FROM config_audit ORDER BY timestamp_ms DESC LIMIT 30",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    out += ConfigAuditEntry(
                        id = c.getLong(0),
                        timestampMs = c.getLong(1),
                        adapterName = c.getString(2),
                        summary = c.getString(3),
                        diffText = c.getString(4),
                        previousConfigJson = c.getString(5)
                    )
                }
            }
        }
        out
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        runCatching {
            writableDatabase.delete("wifi_snapshots", null, null)
            writableDatabase.delete("roaming_events", null, null)
        }
    }

    companion object {
        private const val DB_NAME = "wavepulse_local.db"
        private const val DB_VERSION = 1
    }
}
