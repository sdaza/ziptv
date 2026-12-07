package com.sdaza.iptv.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupException(message: String) : Exception(message)

/** A backup file that was read and checked, ready to restore. */
class Backup internal constructor(val exportedAt: Long, internal val values: Map<String, Any>) {
    val hasLogin: Boolean get() = LOGIN_KEY in values
}

internal const val LOGIN_KEY = "source"

/** Settings that describe what this phone has downloaded rather than the viewer's choices. */
internal val DEVICE_KEYS =
    setOf("playlistUpdatedAt", "guideUpdatedAt", "cacheFormat", "guideFormat", "playlistChanges")

private const val APP = "com.sdaza.iptv"
private const val FORMAT = 1
private const val NOT_A_BACKUP = "This file isn't a backup from this app."

internal fun writeBackup(values: Map<String, *>, includeLogin: Boolean, appVersion: String, now: Long): String {
    val out = JSONObject()
    for ((key, value) in values.toSortedMap()) {
        if (key in DEVICE_KEYS || (key == LOGIN_KEY && !includeLogin)) continue
        val typed = when (value) {
            is String -> JSONObject().put("string", value)
            is Boolean -> JSONObject().put("boolean", value)
            is Int -> JSONObject().put("int", value)
            is Long -> JSONObject().put("long", value)
            is Float -> JSONObject().put("float", value.toDouble())
            is Set<*> -> JSONObject().put("strings", JSONArray(value.map { it.toString() }.sorted()))
            else -> continue
        }
        out.put(key, typed)
    }
    return JSONObject()
        .put("app", APP)
        .put("format", FORMAT)
        .put("appVersion", appVersion)
        .put("exportedAt", now)
        .put("values", out)
        .toString(2)
}

internal fun readBackup(text: String): Backup {
    val root = try {
        JSONObject(text)
    } catch (e: JSONException) {
        throw BackupException(NOT_A_BACKUP)
    }
    val format = root.optInt("format")
    if (root.optString("app") != APP || format < 1) throw BackupException(NOT_A_BACKUP)
    if (format > FORMAT) throw BackupException("This backup comes from a newer version of the app. Update the app first.")
    val values = root.optJSONObject("values") ?: throw BackupException(NOT_A_BACKUP)
    val restored = LinkedHashMap<String, Any>()
    for (key in values.keys()) {
        if (key in DEVICE_KEYS) continue
        val typed = values.optJSONObject(key) ?: continue
        restored[key] = when {
            typed.has("string") -> typed.getString("string")
            typed.has("boolean") -> typed.getBoolean("boolean")
            typed.has("int") -> typed.getInt("int")
            typed.has("long") -> typed.getLong("long")
            typed.has("float") -> typed.getDouble("float").toFloat()
            typed.has("strings") -> typed.getJSONArray("strings").let { a -> List(a.length()) { a.getString(it) }.toSet() }
            else -> continue
        }
    }
    return Backup(root.optLong("exportedAt"), restored)
}
