package com.sdaza.iptv.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var source: PlaylistSource?
        get() = sp.getString("source", null)?.let { json ->
            runCatching {
                val o = JSONObject(json)
                PlaylistSource(
                    type = SourceType.valueOf(o.getString("type")),
                    name = o.optString("name"),
                    url = o.getString("url"),
                    username = o.optString("username"),
                    password = o.optString("password"),
                    epgUrl = o.optString("epgUrl"),
                    userAgent = o.optString("userAgent"),
                    liveOnly = o.optBoolean("liveOnly", true),
                )
            }.getOrNull()
        }
        set(value) = sp.edit {
            if (value == null) {
                remove("source")
            } else {
                putString(
                    "source",
                    JSONObject()
                        .put("type", value.type.name)
                        .put("name", value.name)
                        .put("url", value.url)
                        .put("username", value.username)
                        .put("password", value.password)
                        .put("epgUrl", value.epgUrl)
                        .put("userAgent", value.userAgent)
                        .put("liveOnly", value.liveOnly)
                        .toString(),
                )
            }
        }

    var hiddenGroups: Set<String>
        get() = sp.getStringSet("hiddenGroups", null)?.toSet().orEmpty()
        set(value) = sp.edit { putStringSet("hiddenGroups", HashSet(value)) }

    var blockedGroups: Set<String>
        get() = sp.getStringSet("blockedGroups", null)?.toSet().orEmpty()
        set(value) = sp.edit { putStringSet("blockedGroups", HashSet(value)) }

    /** Adult groups and categories already blocked once, so that one unblocked since stays unblocked. */
    var autoBlocked: Set<String>
        get() = sp.getStringSet("autoBlocked", null)?.toSet().orEmpty()
        set(value) = sp.edit { putStringSet("autoBlocked", HashSet(value)) }

    var adultVodHidden: Boolean
        get() = sp.getBoolean("adultVodHidden", false)
        set(value) = sp.edit { putBoolean("adultVodHidden", value) }

    var favorites: List<FavoriteRef>
        get() = refs("favorites")
        set(value) = putRefs("favorites", value)

    /** Channels watched lately, latest first. */
    var recent: List<FavoriteRef>
        get() = refs("recent")
        set(value) = putRefs("recent", value)

    var channelLists: List<ChannelList>
        get() = channelListsFromJson(sp.getString("channelLists", null))
        set(value) = sp.edit { putString("channelLists", channelListsToJson(value)) }

    /** What the last channel update that changed anything brought. */
    var playlistChanges: PlaylistChanges?
        get() = playlistChangesFromJson(sp.getString("playlistChanges", null))
        set(value) = sp.edit {
            if (value == null) remove("playlistChanges") else putString("playlistChanges", playlistChangesToJson(value))
        }

    /** Movies and shows saved from their details, latest first. */
    var savedTitles: List<SavedTitle>
        get() = runCatching {
            val array = JSONArray(sp.getString("savedTitles", "[]"))
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                SavedTitle(
                    section = Section.entries.first { it.key == o.getString("section") },
                    id = o.getString("id"),
                    title = o.optString("title"),
                    image = o.optString("image").ifEmpty { null },
                    rating = o.optDouble("rating").takeIf { !it.isNaN() },
                    extension = o.optString("extension", "mp4"),
                    categoryId = o.optString("categoryId").ifEmpty { null },
                    categoryKey = o.optString("categoryKey").ifEmpty { null },
                    savedAt = o.optLong("savedAt"),
                )
            }
        }.getOrDefault(emptyList())
        set(value) = sp.edit {
            val array = JSONArray()
            value.forEach { t ->
                array.put(
                    JSONObject()
                        .put("section", t.section.key)
                        .put("id", t.id)
                        .put("title", t.title)
                        .put("image", t.image.orEmpty())
                        .apply { t.rating?.let { put("rating", it) } }
                        .put("extension", t.extension)
                        .put("categoryId", t.categoryId.orEmpty())
                        .put("categoryKey", t.categoryKey.orEmpty())
                        .put("savedAt", t.savedAt),
                )
            }
            putString("savedTitles", array.toString())
        }

    var groupOrder: List<String>
        get() = runCatching { JSONArray(sp.getString("groupOrder", "[]")).strings() }.getOrDefault(emptyList())
        set(value) = sp.edit { putString("groupOrder", JSONArray(value).toString()) }

    /** Channel keys in order, per group. */
    var channelOrder: Map<String, List<String>>
        get() = stringLists("channelOrder")
        set(value) = putStringLists("channelOrder", value)

    var channelSort: ChannelSort
        get() = ChannelSort.entries.firstOrNull { it.name == sp.getString("channelSort", null) } ?: ChannelSort.Default
        set(value) = sp.edit { putString("channelSort", value.name) }

    var vodSort: VodSort
        get() = VodSort.entries.firstOrNull { it.name == sp.getString("vodSort", null) } ?: VodSort.Default
        set(value) = sp.edit { putString("vodSort", value.name) }

    /** Movie and show category names in order, per section key. */
    var categoryOrder: Map<String, List<String>>
        get() = stringLists("categoryOrder")
        set(value) = putStringLists("categoryOrder", value)

    var watched: Map<String, WatchEntry>
        get() = runCatching {
            val array = JSONArray(sp.getString("watched", "[]"))
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                WatchEntry(
                    key = o.getString("key"),
                    position = o.getLong("position"),
                    duration = o.optLong("duration"),
                    updatedAt = o.optLong("updatedAt"),
                    title = o.optString("title"),
                    image = o.optString("image").ifEmpty { null },
                    extension = o.optString("extension", "mp4"),
                    seriesId = o.optString("seriesId").ifEmpty { null },
                    seriesName = o.optString("seriesName").ifEmpty { null },
                    categoryKey = o.optString("categoryKey").ifEmpty { null },
                )
            }.associateBy { it.key }
        }.getOrDefault(emptyMap())
        set(value) = sp.edit {
            val array = JSONArray()
            value.values.sortedByDescending { it.updatedAt }.take(MAX_WATCHED).forEach { e ->
                array.put(
                    JSONObject()
                        .put("key", e.key)
                        .put("position", e.position)
                        .put("duration", e.duration)
                        .put("updatedAt", e.updatedAt)
                        .put("title", e.title)
                        .put("image", e.image.orEmpty())
                        .put("extension", e.extension)
                        .put("seriesId", e.seriesId.orEmpty())
                        .put("seriesName", e.seriesName.orEmpty())
                        .put("categoryKey", e.categoryKey.orEmpty()),
                )
            }
            putString("watched", array.toString())
        }

    var lastGroup: String?
        get() = sp.getString("lastGroup", null)
        set(value) = sp.edit { putString("lastGroup", value) }

    var playlistUpdatedAt: Long
        get() = sp.getLong("playlistUpdatedAt", 0)
        set(value) = sp.edit { putLong("playlistUpdatedAt", value) }

    var guideUpdatedAt: Long
        get() = sp.getLong("guideUpdatedAt", 0)
        set(value) = sp.edit { putLong("guideUpdatedAt", value) }

    /** Which app version's format the saved channel list is in; older lists lack details later versions read. */
    var cacheFormat: Int
        get() = sp.getInt("cacheFormat", 0)
        set(value) = sp.edit { putInt("cacheFormat", value) }

    /** The same for the saved TV guide. */
    var guideFormat: Int
        get() = sp.getInt("guideFormat", 0)
        set(value) = sp.edit { putInt("guideFormat", value) }

    var autoRefresh: Boolean
        get() = sp.getBoolean("autoRefresh", true)
        set(value) = sp.edit { putBoolean("autoRefresh", value) }

    /** Channel names show without the tag their whole group starts with, like the `UK:` of `UK: News 3`. */
    var shortNames: Boolean
        get() = sp.getBoolean("shortNames", true)
        set(value) = sp.edit { putBoolean("shortNames", value) }

    /** Opening the app updates a TV guide that's over half a day old; off, only Refresh TV guide does. */
    var autoRefreshGuide: Boolean
        get() = sp.getBoolean("autoRefreshGuide", true)
        set(value) = sp.edit { putBoolean("autoRefreshGuide", value) }

    /** Leaving the app with a video playing floats it in a small window over the next screen. */
    var autoPip: Boolean
        get() = sp.getBoolean("autoPip", false)
        set(value) = sp.edit { putBoolean("autoPip", value) }

    var backgroundAudio: Boolean
        get() = sp.getBoolean("backgroundAudio", false)
        set(value) = sp.edit { putBoolean("backgroundAudio", value) }

    /** Dolby and DTS go undecoded to the TV's audio output, for an AV receiver or soundbar to decode. */
    var audioPassthrough: Boolean
        get() = sp.getBoolean("audioPassthrough", false)
        set(value) = sp.edit { putBoolean("audioPassthrough", value) }

    /** Live channels that keep stalling wait for more video before playing, up to 15 seconds. */
    var growLiveBuffer: Boolean
        get() = sp.getBoolean("growLiveBuffer", false)
        set(value) = sp.edit { putBoolean("growLiveBuffer", value) }

    var resumeLast: Boolean
        get() = sp.getBoolean("resumeLast", true)
        set(value) = sp.edit { putBoolean("resumeLast", value) }

    /** On a TV: switch its refresh rate to the video's frame rate. */
    var matchFrameRate: Boolean
        get() = sp.getBoolean("matchFrameRate", true)
        set(value) = sp.edit { putBoolean("matchFrameRate", value) }

    /**
     * [matchFrameRate] for live channels, and their programmes watched back, as well as movies and episodes: every
     * channel change can black the TV out.
     */
    var matchFrameRateLive: Boolean
        get() = sp.getBoolean("matchFrameRateLive", false)
        set(value) = sp.edit { putBoolean("matchFrameRateLive", value) }

    var audioLanguage: String?
        get() = sp.getString("audioLanguage", null)
        set(value) = sp.edit { putString("audioLanguage", value) }

    var subtitleLanguage: String?
        get() = sp.getString("subtitleLanguage", null)
        set(value) = sp.edit { putString("subtitleLanguage", value) }

    var subtitlesOff: Boolean
        get() = sp.getBoolean("subtitlesOff", false)
        set(value) = sp.edit { putBoolean("subtitlesOff", value) }

    val hasPin: Boolean
        get() = sp.contains("pinHash")

    fun setPin(pin: String) = sp.edit { putString("pinHash", hash(pin)) }

    fun checkPin(pin: String): Boolean = sp.getString("pinHash", null) == hash(pin)

    fun backup(includeLogin: Boolean, appVersion: String): String =
        writeBackup(sp.all, includeLogin, appVersion, System.currentTimeMillis())

    /** Replaces the viewer's choices with the backup's; the saved login stays when the backup has none. */
    fun restore(backup: Backup) = sp.edit(commit = true) {
        sp.all.keys.filter { it !in DEVICE_KEYS && (it != LOGIN_KEY || backup.hasLogin) }.forEach { remove(it) }
        for ((key, value) in backup.values) {
            when (value) {
                is String -> putString(key, value)
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
                is Set<*> -> putStringSet(key, value.mapTo(HashSet()) { it.toString() })
            }
        }
    }

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("iptv-pin:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun JSONArray.strings(): List<String> = List(length()) { getString(it) }

    private fun refs(key: String): List<FavoriteRef> = runCatching {
        val array = JSONArray(sp.getString(key, "[]"))
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            FavoriteRef(o.getString("url"), o.optString("name"))
        }
    }.getOrDefault(emptyList())

    private fun putRefs(key: String, value: List<FavoriteRef>) = sp.edit {
        val array = JSONArray()
        value.forEach { array.put(JSONObject().put("url", it.url).put("name", it.name)) }
        putString(key, array.toString())
    }

    private fun stringLists(key: String): Map<String, List<String>> = runCatching {
        val o = JSONObject(sp.getString(key, "{}") ?: "{}")
        o.keys().asSequence().associateWith { o.getJSONArray(it).strings() }
    }.getOrDefault(emptyMap())

    private fun putStringLists(key: String, value: Map<String, List<String>>) = sp.edit {
        val o = JSONObject()
        value.forEach { (name, items) -> o.put(name, JSONArray(items)) }
        putString(key, o.toString())
    }

    private companion object {
        const val MAX_WATCHED = 200
    }
}
