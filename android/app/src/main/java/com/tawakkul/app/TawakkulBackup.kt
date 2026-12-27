package com.tawakkul.app

import android.app.backup.BackupManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Failsafe persistence & backup layer ensuring prayer logs, cleared (blank) cells,
 * tracking start date, and user preferences survive app updates, crashes, and reinstalls.
 */
object TawakkulBackup {
    private const val SCHEMA_VERSION = 1
    private const val BACKUP_FILENAME = "tawakkul_backup_v1.json"
    private const val TEMP_FILENAME = "tawakkul_backup_v1.json.tmp"
    const val KEY_TRACKING_START = "tracking_start_date"
    const val BLANK_SENTINEL = "BLANK"

    private val PREF_STRING_KEYS = listOf(
        "theme_mode", "color_source", "custom_palette", "calc_method", "madhab",
        "city_name", "location_mode", "alert_mode", "notif_tone", KEY_TRACKING_START
    )
    private val PREF_BOOL_KEYS = listOf("lang_bn", "respect_ringer", "reminder_enabled")
    private val PREF_INT_KEYS = listOf("rem_min")
    private val PREF_FLOAT_KEYS = listOf("font_scale", "lat", "lng")
    private val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** Persists today's date as the start of tracking on first install (never overwrites an existing date). */
    fun ensureTrackingStartDate(prefs: SharedPreferences, todayDateKey: String): String {
        val existing = prefs.getString(KEY_TRACKING_START, null)
        if (!existing.isNullOrBlank()) return existing
        prefs.edit().putString(KEY_TRACKING_START, todayDateKey).apply()
        return todayDateKey
    }

    /** Builds a versioned JSON snapshot of all prayer logs, cleared cells, and settings. */
    fun buildSnapshotJson(prefs: SharedPreferences): JSONObject {
        val logsObj = JSONObject()
        val clearedArr = JSONArray()
        prefs.all.forEach { (k, v) ->
            if (k.startsWith("log_") && v is String) {
                val entryKey = k.removePrefix("log_")
                if (v == BLANK_SENTINEL) {
                    clearedArr.put(entryKey)
                } else {
                    logsObj.put(entryKey, v)
                }
            }
        }

        val settingsObj = JSONObject()
        PREF_STRING_KEYS.forEach { key ->
            prefs.getString(key, null)?.let { settingsObj.put(key, it) }
        }
        PREF_BOOL_KEYS.forEach { key ->
            if (prefs.contains(key)) settingsObj.put(key, prefs.getBoolean(key, false))
        }
        PREF_INT_KEYS.forEach { key ->
            if (prefs.contains(key)) settingsObj.put(key, prefs.getInt(key, 0))
        }
        PREF_FLOAT_KEYS.forEach { key ->
            if (prefs.contains(key)) settingsObj.put(key, prefs.getFloat(key, 0f).toDouble())
        }

        val webLogObj = JSONObject()
        logsObj.keys().forEach { entryKey ->
            val sep = entryKey.lastIndexOf('_')
            if (sep > 0) {
                val dateKey = entryKey.substring(0, sep)
                val waqtLower = entryKey.substring(sep + 1).lowercase()
                val rawStatus = logsObj.optString(entryKey, "")
                val webStatus = when (rawStatus) {
                    "In Time" -> "in_time"
                    "Qaza" -> "qaza"
                    "Missed" -> "missed"
                    else -> ""
                }
                if (webStatus.isNotEmpty()) {
                    val dayObj = webLogObj.optJSONObject(dateKey) ?: JSONObject().also { webLogObj.put(dateKey, it) }
                    dayObj.put(waqtLower, webStatus)
                }
            }
        }
        for (i in 0 until clearedArr.length()) {
            val entryKey = clearedArr.optString(i, "")
            val sep = entryKey.lastIndexOf('_')
            if (sep > 0) {
                val dateKey = entryKey.substring(0, sep)
                val waqtLower = entryKey.substring(sep + 1).lowercase()
                val dayObj = webLogObj.optJSONObject(dateKey) ?: JSONObject().also { webLogObj.put(dateKey, it) }
                dayObj.put(waqtLower, "blank")
            }
        }

        return JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("updatedAtMs", System.currentTimeMillis())
            put("trackingStartDate", prefs.getString(KEY_TRACKING_START, "") ?: "")
            put("logs", logsObj)
            put("cleared", clearedArr)
            put("log", webLogObj)
            put("settings", settingsObj)
        }
    }

    /** Writes an atomic shadow snapshot to durable internal filesDir off the main thread and notifies Android BackupManager. */
    fun saveSnapshot(context: Context, prefs: SharedPreferences) {
        val appCtx = context.applicationContext
        val snapshotJson = try {
            buildSnapshotJson(prefs).toString()
        } catch (_: Exception) {
            return
        }
        ioExecutor.execute {
            try {
                val dir = appCtx.filesDir
                val tmp = File(dir, TEMP_FILENAME)
                val target = File(dir, BACKUP_FILENAME)
                tmp.writeText(snapshotJson, Charsets.UTF_8)
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                runCatching { BackupManager(appCtx).dataChanged() }
            } catch (_: Exception) {
            }
        }
    }

    /** Restores from durable shadow snapshot if SharedPreferences is empty/missing logs after an update. */
    fun restoreIfNeeded(context: Context, prefs: SharedPreferences): Boolean {
        return try {
            val hasAnyLog = prefs.all.keys.any { it.startsWith("log_") }
            val hasStartDate = !prefs.getString(KEY_TRACKING_START, null).isNullOrBlank()
            if (hasAnyLog && hasStartDate) return false

            val file = File(context.filesDir, BACKUP_FILENAME)
            if (!file.exists() || file.length() == 0L) return false

            val json = JSONObject(file.readText(Charsets.UTF_8))
            applySnapshot(prefs, json, overwriteExisting = false)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Merges a JSON backup into SharedPreferences safely without clobbering existing entries unless overwriteExisting is true. */
    fun applySnapshot(
        prefs: SharedPreferences,
        json: JSONObject,
        overwriteExisting: Boolean = false
    ): Int {
        var restoredEntries = 0
        val countedKeys = mutableSetOf<String>()
        val editor = prefs.edit()

        val startDate = json.optString("trackingStartDate", "")
        if (startDate.isNotBlank() && (overwriteExisting || prefs.getString(KEY_TRACKING_START, null).isNullOrBlank())) {
            editor.putString(KEY_TRACKING_START, startDate)
        }

        val logsObj = json.optJSONObject("logs")
        if (logsObj != null) {
            val keys = logsObj.keys()
            while (keys.hasNext()) {
                val entryKey = keys.next()
                val prefKey = "log_$entryKey"
                val statusStr = logsObj.optString(entryKey, "")
                if (statusStr.isNotBlank() && (overwriteExisting || !prefs.contains(prefKey))) {
                    editor.putString(prefKey, statusStr)
                    if (countedKeys.add(prefKey)) restoredEntries++
                }
            }
        }

        val clearedArr = json.optJSONArray("cleared")
        if (clearedArr != null) {
            for (i in 0 until clearedArr.length()) {
                val entryKey = clearedArr.optString(i, "")
                val prefKey = "log_$entryKey"
                if (entryKey.isNotBlank() && (overwriteExisting || !prefs.contains(prefKey))) {
                    editor.putString(prefKey, BLANK_SENTINEL)
                    if (countedKeys.add(prefKey)) restoredEntries++
                }
            }
        }

        // Also accept web-native nested `log: { "YYYY-MM-DD": { "fajr": "in_time" | "blank" } }`
        val webLogObj = json.optJSONObject("log")
        if (webLogObj != null) {
            val dateKeys = webLogObj.keys()
            while (dateKeys.hasNext()) {
                val dateKey = dateKeys.next()
                val dayObj = webLogObj.optJSONObject(dateKey) ?: continue
                val waqts = dayObj.keys()
                while (waqts.hasNext()) {
                    val waqt = waqts.next()
                    val statusRaw = dayObj.optString(waqt, "")
                    val mapped = when (statusRaw.lowercase()) {
                        "in_time" -> "In Time"
                        "qaza" -> "Qaza"
                        "missed" -> "Missed"
                        "blank" -> BLANK_SENTINEL
                        else -> ""
                    }
                    val prefKey = "log_${dateKey}_${waqt.uppercase()}"
                    if (mapped.isNotEmpty() && (overwriteExisting || (!prefs.contains(prefKey) && prefKey !in countedKeys))) {
                        editor.putString(prefKey, mapped)
                        if (countedKeys.add(prefKey)) restoredEntries++
                    }
                }
            }
        }

        val settingsObj = json.optJSONObject("settings")
        if (settingsObj != null) {
            PREF_STRING_KEYS.forEach { key ->
                if (settingsObj.has(key) && (overwriteExisting || !prefs.contains(key))) {
                    val v = settingsObj.optString(key, "")
                    if (v.isNotBlank()) editor.putString(key, v)
                }
            }
            PREF_BOOL_KEYS.forEach { key ->
                if (settingsObj.has(key) && (overwriteExisting || !prefs.contains(key))) {
                    editor.putBoolean(key, settingsObj.optBoolean(key, false))
                }
            }
            PREF_INT_KEYS.forEach { key ->
                if (settingsObj.has(key) && (overwriteExisting || !prefs.contains(key))) {
                    editor.putInt(key, settingsObj.optInt(key, 0))
                }
            }
            PREF_FLOAT_KEYS.forEach { key ->
                if (settingsObj.has(key) && (overwriteExisting || !prefs.contains(key))) {
                    editor.putFloat(key, settingsObj.optDouble(key, 0.0).toFloat())
                }
            }
        }

        editor.apply()
        return restoredEntries
    }

    /** Exports backup JSON to a user-chosen document URI (survives full uninstalls and device changes). */
    fun exportToUri(context: Context, prefs: SharedPreferences, uri: Uri): Result<Int> = runCatching {
        val snapshot = buildSnapshotJson(prefs)
        val count = (snapshot.optJSONObject("logs")?.length() ?: 0) + (snapshot.optJSONArray("cleared")?.length() ?: 0)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(snapshot.toString(2).toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: throw IllegalStateException("Could not open backup destination")
        saveSnapshot(context, prefs)
        count
    }

    /** Imports and merges backup JSON from a user-chosen document URI. */
    fun importFromUri(context: Context, prefs: SharedPreferences, uri: Uri): Result<Int> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: throw IllegalStateException("Could not read backup file")
        val json = JSONObject(text)
        val count = applySnapshot(prefs, json, overwriteExisting = true)
        saveSnapshot(context, prefs)
        count
    }
}
