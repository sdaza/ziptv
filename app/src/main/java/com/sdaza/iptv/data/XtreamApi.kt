package com.sdaza.iptv.data

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.MalformedJsonException
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.EOFException
import java.io.IOException
import java.io.Reader
import java.net.URLEncoder

class XtreamAuthException(message: String) : IOException(message)

class XtreamApi(private val http: OkHttpClient, private val source: PlaylistSource) {

    private val base = source.serverUrl
    private val user = pathSegment(source.username)
    private val pass = pathSegment(source.password)

    fun livePlaylist(): Playlist {
        val account = authorizedAccount()
        val extension = if ("ts" in account.formats || "m3u8" !in account.formats) "ts" else "m3u8"
        val categories = call("get_live_categories", ::parseCategories)
        val streams = call("get_live_streams", ::parseLiveStreams)
        return buildLivePlaylist(categories, streams, account.timeZone) { id -> "$base/live/$user/$pass/$id.$extension" }
    }

    /** The zone the server reads archive times in, as it reports it. */
    fun timeZone(): String? = call(null, ::parseAccount).timeZone

    fun movieCategories(): List<Category> = call("get_vod_categories", ::parseCategories)

    fun movies(categoryId: String?): List<Movie> = call("get_vod_streams", ::parseMovies, categoryParam(categoryId))

    fun movieInfo(id: String): MovieInfo = call("get_vod_info", ::parseMovieInfo, "&vod_id=${query(id)}")

    fun showCategories(): List<Category> = call("get_series_categories", ::parseCategories)

    fun shows(categoryId: String?): List<Series> = call("get_series", ::parseSeries, categoryParam(categoryId))

    fun showInfo(id: String): SeriesInfo = call("get_series_info", ::parseSeriesInfo, "&series_id=${query(id)}")

    fun movieUrl(movie: Movie): String = "$base/movie/$user/$pass/${movie.id}.${movie.extension}"

    fun episodeUrl(episode: Episode): String = "$base/series/$user/$pass/${episode.id}.${episode.extension}"

    fun account(): AccountInfo = authorizedAccount().info

    private fun authorizedAccount(): XtreamAccount {
        val account = call(null, ::parseAccount)
        if (!account.authorized) {
            val status = account.info.status?.takeUnless { it.equals("Active", ignoreCase = true) }
            throw XtreamAuthException(
                if (status != null) "Your subscription is ${status.lowercase()}." else "Wrong username or password.",
            )
        }
        return account
    }

    private fun categoryParam(categoryId: String?) = categoryId?.let { "&category_id=${query(it)}" }.orEmpty()

    private fun <T> call(action: String?, parse: (Reader) -> T, extra: String = ""): T {
        val url = buildString {
            append(base).append("/player_api.php?username=").append(query(source.username))
            append("&password=").append(query(source.password))
            if (action != null) append("&action=").append(action)
            append(extra)
        }
        val request = Request.Builder().url(url).header("User-Agent", source.effectiveUserAgent).build()
        http.newCall(request).execute().use { response ->
            if (response.code == 401 || response.code == 403) {
                throw XtreamAuthException("Access denied (HTTP ${response.code}). Check your username, password and subscription.")
            }
            if (!response.isSuccessful) throw IOException("Server returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response from server")
            return try {
                parse(body.charStream())
            } catch (e: MalformedJsonException) {
                throw IOException("The server sent an unexpected response. Check the server address.")
            } catch (e: IllegalStateException) {
                throw IOException("The server sent an unexpected response. Check the server address.")
            } catch (e: EOFException) {
                throw IOException("The connection was interrupted. Try again.")
            }
        }
    }

    private fun query(value: String) = URLEncoder.encode(value.trim(), "UTF-8")

    private fun pathSegment(value: String) = URLEncoder.encode(value.trim(), "UTF-8").replace("+", "%20")
}

internal class XtreamAccount(
    val authorized: Boolean,
    val formats: List<String>,
    val info: AccountInfo,
    val timeZone: String? = null,
)

internal data class LiveStream(
    val streamId: String,
    val number: Int?,
    val name: String,
    val icon: String?,
    val epgId: String?,
    val categoryId: String?,
    val archiveDays: Int = 0,
)

internal fun buildLivePlaylist(
    categories: List<Category>,
    streams: List<LiveStream>,
    timeZone: String? = null,
    url: (String) -> String,
): Playlist {
    val names = categories.associate { it.id to it.name }
    val rank = HashMap<String, Int>().apply { categories.forEachIndexed { i, c -> putIfAbsent(c.id, i) } }
    val ordered = streams.withIndex()
        .sortedWith(compareBy({ rank[it.value.categoryId] ?: Int.MAX_VALUE }, { it.index }))
        .map { it.value }
    val channels = ordered.mapIndexed { i, s ->
        Channel(
            index = i,
            number = s.number ?: (i + 1),
            name = s.name,
            url = url(s.streamId),
            logo = s.icon,
            group = names[s.categoryId] ?: "Other",
            tvgId = s.epgId,
            tvgName = null,
            userAgent = null,
            referrer = null,
            catchupDays = s.archiveDays,
            catchupType = "xc".takeIf { s.archiveDays > 0 },
        )
    }
    return Playlist(withShortNames(channels), null, timeZone)
}

internal fun parseAccount(reader: Reader): XtreamAccount {
    val json = reader.json()
    var user: Map<String, String> = emptyMap()
    var server: Map<String, String> = emptyMap()
    if (json.peekOrNull() != JsonToken.BEGIN_OBJECT) {
        throw IOException("The server sent an unexpected response. Check the server address.")
    }
    json.beginObject()
    while (json.hasNext()) {
        val name = json.nextName()
        when {
            json.peek() != JsonToken.BEGIN_OBJECT -> json.skipValue()
            name == "user_info" -> user = json.readFlat()
            name == "server_info" -> server = json.readFlat()
            else -> json.skipValue()
        }
    }
    json.endObject()
    val formats = user.filterKeys { it == "allowed_output_formats" || it.startsWith("allowed_output_formats#") }
        .values.map { it.lowercase() }
    val info = AccountInfo(
        status = user["status"].nonBlank(),
        expiresAt = user["exp_date"]?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 }?.let { it * 1000 },
        activeConnections = user["active_cons"]?.toDoubleOrNull()?.toInt(),
        maxConnections = user["max_connections"]?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 },
        trial = user["is_trial"].isTrue(),
    )
    return XtreamAccount(user["auth"].isTrue(), formats, info, server["timezone"].nonBlank())
}

private fun String?.isTrue(): Boolean = this == "1" || equals("true", ignoreCase = true)

internal fun parseCategories(reader: Reader): List<Category> = reader.json().readObjects { m ->
    val id = m["category_id"] ?: return@readObjects null
    Category(id, m["category_name"]?.trim().orEmpty().ifEmpty { "Other" })
}

internal fun parseLiveStreams(reader: Reader): List<LiveStream> = reader.json().readObjects { m ->
    val id = m["stream_id"] ?: return@readObjects null
    LiveStream(
        streamId = id,
        number = m["num"]?.toDoubleOrNull()?.toInt(),
        name = m["name"]?.trim().orEmpty().ifEmpty { "Channel $id" },
        icon = m["stream_icon"].nonBlank(),
        epgId = m["epg_channel_id"].nonBlank(),
        categoryId = m["category_id"],
        archiveDays = if (m["tv_archive"].isTrue()) m["tv_archive_duration"]?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 } ?: 1 else 0,
    )
}

internal fun parseMovies(reader: Reader): List<Movie> = reader.json().readObjects { m ->
    val id = m["stream_id"] ?: return@readObjects null
    Movie(
        id = id,
        name = m["name"]?.trim().orEmpty().ifEmpty { "Movie $id" },
        poster = m["stream_icon"].nonBlank() ?: m["cover"].nonBlank(),
        rating = rating(m),
        extension = m["container_extension"].nonBlank() ?: "mp4",
        categoryId = m["category_id"],
        added = timestamp(m["added"]),
    )
}

internal fun parseSeries(reader: Reader): List<Series> = reader.json().readObjects { m ->
    val id = m["series_id"] ?: return@readObjects null
    Series(
        id = id,
        name = m["name"]?.trim().orEmpty().ifEmpty { "Series $id" },
        cover = m["cover"].nonBlank(),
        plot = m["plot"].nonBlank(),
        genre = m["genre"].nonBlank(),
        releaseDate = m["releaseDate"].nonBlank() ?: m["release_date"].nonBlank(),
        rating = rating(m),
        categoryId = m["category_id"],
        added = timestamp(m["last_modified"]) ?: timestamp(m["added"]),
    )
}

internal fun parseMovieInfo(reader: Reader): MovieInfo {
    val json = reader.json()
    val m = if (json.peekOrNull() == JsonToken.BEGIN_OBJECT) json.readFlat() else emptyMap()
    val seconds = m["info.duration_secs"]?.toDoubleOrNull()?.toInt()
    return MovieInfo(
        plot = m["info.plot"].nonBlank() ?: m["info.description"].nonBlank(),
        genre = m["info.genre"].nonBlank(),
        releaseDate = m["info.releasedate"].nonBlank() ?: m["info.release_date"].nonBlank(),
        duration = formatDuration(seconds?.takeIf { it > 0 } ?: clockSeconds(m["info.duration"])),
        director = m["info.director"].nonBlank(),
        cast = m["info.cast"].nonBlank() ?: m["info.actors"].nonBlank(),
        rating = rating(m, prefix = "info."),
    )
}

internal fun parseSeriesInfo(reader: Reader): SeriesInfo {
    val json = reader.json()
    var info: Map<String, String> = emptyMap()
    val episodes = sortedMapOf<Int, MutableList<Episode>>()
    if (json.peekOrNull() == JsonToken.BEGIN_OBJECT) {
        json.beginObject()
        while (json.hasNext()) {
            when (json.nextName()) {
                "info" -> info = json.readFlat()
                "episodes" -> json.readEpisodes(episodes)
                else -> json.skipValue()
            }
        }
        json.endObject()
    }
    return SeriesInfo(
        plot = info["plot"].nonBlank(),
        genre = info["genre"].nonBlank(),
        releaseDate = info["releaseDate"].nonBlank() ?: info["release_date"].nonBlank(),
        cast = info["cast"].nonBlank(),
        episodes = episodes.mapValues { (_, list) -> list.sortedBy(Episode::number) },
        rating = rating(info),
    )
}

private fun JsonReader.readEpisodes(out: MutableMap<Int, MutableList<Episode>>) {
    when (peek()) {
        JsonToken.BEGIN_OBJECT -> {
            beginObject()
            while (hasNext()) {
                val season = nextName().toIntOrNull()
                readEpisodeArray(season, out)
            }
            endObject()
        }
        JsonToken.BEGIN_ARRAY -> {
            beginArray()
            while (hasNext()) {
                if (peek() == JsonToken.BEGIN_ARRAY) readEpisodeArray(null, out) else addEpisode(readFlat(), null, out)
            }
            endArray()
        }
        else -> skipValue()
    }
}

private fun JsonReader.readEpisodeArray(season: Int?, out: MutableMap<Int, MutableList<Episode>>) {
    if (peek() != JsonToken.BEGIN_ARRAY) {
        skipValue()
        return
    }
    beginArray()
    while (hasNext()) addEpisode(readFlat(), season, out)
    endArray()
}

private fun addEpisode(m: Map<String, String>, seasonHint: Int?, out: MutableMap<Int, MutableList<Episode>>) {
    val id = m["id"] ?: return
    val season = m["season"]?.toDoubleOrNull()?.toInt() ?: seasonHint ?: 1
    val list = out.getOrPut(season) { ArrayList() }
    val number = m["episode_num"]?.toDoubleOrNull()?.toInt() ?: (list.size + 1)
    list += Episode(
        id = id,
        season = season,
        number = number,
        title = m["title"]?.trim().orEmpty().ifEmpty { "Episode $number" },
        extension = m["container_extension"].nonBlank() ?: "mp4",
        plot = m["info.plot"].nonBlank(),
        image = m["info.movie_image"].nonBlank(),
        durationSecs = m["info.duration_secs"]?.toDoubleOrNull()?.toInt() ?: clockSeconds(m["info.duration"]) ?: 0,
    )
}

private fun timestamp(value: String?): Long? = value?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 }

private fun rating(m: Map<String, String>, prefix: String = ""): Double? =
    m["${prefix}rating"]?.toDoubleOrNull()?.takeIf { it > 0 }
        ?: m["${prefix}rating_5based"]?.toDoubleOrNull()?.takeIf { it > 0 }?.times(2)

private fun String?.nonBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

private fun clockSeconds(value: String?): Int? {
    val parts = value?.trim()?.split(':')?.map { it.toIntOrNull() ?: return null } ?: return null
    if (parts.size !in 2..3) return null
    return parts.fold(0) { total, part -> total * 60 + part }.takeIf { it > 0 }
}

internal fun formatDuration(seconds: Int?): String? {
    if (seconds == null || seconds <= 0) return null
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes.coerceAtLeast(1)}m"
    }
}

private fun Reader.json(): JsonReader = JsonReader(this).apply { strictness = Strictness.LENIENT }

private fun JsonReader.peekOrNull(): JsonToken? = try {
    peek()
} catch (e: EOFException) {
    null
}

private inline fun <T> JsonReader.readObjects(map: (Map<String, String>) -> T?): List<T> {
    if (peekOrNull() != JsonToken.BEGIN_ARRAY) return emptyList()
    val out = ArrayList<T>()
    beginArray()
    while (hasNext()) {
        if (peek() == JsonToken.BEGIN_OBJECT) map(readFlat())?.let(out::add) else skipValue()
    }
    endArray()
    return out
}

/**
 * Reads an object into dotted keys (`info.plot`). Only the first scalar of an array is kept under the
 * array's key; later ones get a `#n` suffix so callers that need every value can still find them.
 */
private fun JsonReader.readFlat(prefix: String = "", into: MutableMap<String, String> = LinkedHashMap()): Map<String, String> {
    if (peek() != JsonToken.BEGIN_OBJECT) {
        skipValue()
        return into
    }
    beginObject()
    while (hasNext()) {
        val key = prefix + nextName()
        when (peek()) {
            JsonToken.BEGIN_OBJECT -> readFlat("$key.", into)
            JsonToken.BEGIN_ARRAY -> {
                beginArray()
                var n = 0
                while (hasNext()) {
                    val value = scalar() ?: continue
                    into[if (n == 0) key else "$key#$n"] = value
                    n++
                }
                endArray()
            }
            else -> scalar()?.let { into[key] = it }
        }
    }
    endObject()
    return into
}

private fun JsonReader.scalar(): String? = when (peek()) {
    JsonToken.STRING, JsonToken.NUMBER -> nextString()
    JsonToken.BOOLEAN -> nextBoolean().toString()
    JsonToken.NULL -> {
        nextNull()
        null
    }
    else -> {
        skipValue()
        null
    }
}
