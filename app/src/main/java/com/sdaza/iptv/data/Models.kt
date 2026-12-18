package com.sdaza.iptv.data

import java.net.URI
import java.net.URLEncoder

const val DEFAULT_USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20"

data class Channel(
    val index: Int,
    val number: Int,
    val name: String,
    val url: String,
    val logo: String?,
    val group: String,
    val tvgId: String?,
    val tvgName: String?,
    val userAgent: String?,
    val referrer: String?,
    /** Days of past programmes the provider keeps to watch again; 0 when it keeps none. */
    val catchupDays: Int = 0,
    /** How archive URLs are made (`xc`, `shift`, `append`, `default`, `flussonic`); null to tell from the URL. */
    val catchupType: String? = null,
    /** The provider's archive URL template, for the `default` and `append` types. */
    val catchupSource: String? = null,
    /** [name] without the tag its whole group starts with (`UK: News 3` is `News 3`); the same when there's none. */
    val shortName: String = name,
)

/** [serverTimeZone] is the Xtream server's own zone, which its archive URLs are written in. */
class Playlist(val channels: List<Channel>, val epgUrl: String?, val serverTimeZone: String? = null) {
    val byGroup: Map<String, List<Channel>> = channels.groupBy { it.group }
    val groups: List<String> = byGroup.keys.toList()
    val byUrl: Map<String, Channel> = HashMap<String, Channel>().apply {
        channels.forEach { putIfAbsent(it.url, it) }
    }
    val byName: Map<String, Channel> = HashMap<String, Channel>().apply {
        channels.forEach { putIfAbsent(it.name.lowercase(), it) }
    }
    /** The longest archive any channel keeps, in days. */
    val catchupDays: Int = channels.maxOfOrNull { it.catchupDays } ?: 0

    /** The same channels, in the same order, with the same guide link and server zone as [other]. */
    fun sameAs(other: Playlist): Boolean =
        channels == other.channels && epgUrl == other.epgUrl && serverTimeZone == other.serverTimeZone
}

data class Programme(
    val start: Long,
    val stop: Long,
    val title: String,
    val description: String? = null,
) {
    fun progress(now: Long): Float =
        if (stop <= start) 0f else ((now - start).toFloat() / (stop - start)).coerceIn(0f, 1f)
}

enum class Section(val key: String, val title: String) {
    Live("live", "TV"),
    Movies("movies", "Movies"),
    Shows("shows", "Shows"),
}

data class Category(val id: String, val name: String)

data class Movie(
    val id: String,
    val name: String,
    val poster: String?,
    val rating: Double?,
    val extension: String,
    val categoryId: String?,
    /** When the provider added it, in seconds since 1970. */
    val added: Long? = null,
)

data class MovieInfo(
    val plot: String?,
    val genre: String?,
    val releaseDate: String?,
    val duration: String?,
    val director: String?,
    val cast: String?,
    val rating: Double? = null,
)

data class Series(
    val id: String,
    val name: String,
    val cover: String?,
    val plot: String?,
    val genre: String?,
    val releaseDate: String?,
    val rating: Double?,
    val categoryId: String?,
    /** When the provider last changed it (a new episode, usually), in seconds since 1970. */
    val added: Long? = null,
)

data class Episode(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val extension: String,
    val plot: String?,
    val image: String?,
    val durationSecs: Int,
)

data class SeriesInfo(
    val plot: String?,
    val genre: String?,
    val releaseDate: String?,
    val cast: String?,
    val episodes: Map<Int, List<Episode>>,
    val rating: Double? = null,
)

/** Where a movie or episode was left off, with enough detail to show it under "Continue watching". */
data class WatchEntry(
    val key: String,
    val position: Long,
    val duration: Long,
    val updatedAt: Long,
    val title: String,
    val image: String?,
    val extension: String,
    val seriesId: String? = null,
    val seriesName: String? = null,
    val categoryKey: String? = null,
) {
    val isEpisode: Boolean get() = key.startsWith(EPISODE_PREFIX)
    val itemId: String get() = key.substringAfter(':')

    fun progress(): Float = if (duration <= 0) 0f else (position.toFloat() / duration).coerceIn(0f, 1f)

    companion object {
        const val MOVIE_PREFIX = "movie:"
        const val EPISODE_PREFIX = "episode:"
    }
}

enum class SourceType { M3U, XTREAM }

data class PlaylistSource(
    val type: SourceType,
    val name: String,
    val url: String,
    val username: String = "",
    val password: String = "",
    val epgUrl: String = "",
    val userAgent: String = "",
    val liveOnly: Boolean = true,
) {
    val playlistUrl: String
        get() = when (type) {
            SourceType.M3U -> normalizeUrl(url)
            SourceType.XTREAM -> "$serverUrl/get.php?username=${enc(username)}&password=${enc(password)}&type=m3u_plus&output=ts"
        }

    val effectiveUserAgent: String
        get() = userAgent.ifBlank { DEFAULT_USER_AGENT }

    fun guideUrls(playlistHeaderUrl: String?): List<String> {
        val raw = epgUrl.ifBlank {
            if (type == SourceType.XTREAM) "$serverUrl/xmltv.php?username=${enc(username)}&password=${enc(password)}"
            else playlistHeaderUrl.orEmpty()
        }
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map(::normalizeUrl)
    }

    val host: String
        get() = runCatching { URI(normalizeUrl(url)).host }.getOrNull() ?: url

    val serverUrl: String
        get() = normalizeUrl(url).trimEnd('/')

    private fun enc(value: String) = URLEncoder.encode(value.trim(), "UTF-8")
}

/** What an Xtream provider reports about the subscription. */
data class AccountInfo(
    val status: String?,
    /** Null when the subscription doesn't expire. */
    val expiresAt: Long?,
    val activeConnections: Int?,
    val maxConnections: Int?,
    val trial: Boolean,
)

data class FavoriteRef(val url: String, val name: String)

sealed interface GroupSel {
    data object Favorites : GroupSel
    data object Recent : GroupSel
    data object All : GroupSel
    data class Named(val name: String) : GroupSel
    data class Vod(val section: Section, val id: String, val name: String) : GroupSel
    data class Continue(val section: Section) : GroupSel
}

/** Key used to hide or block a group; live groups keep their plain name. */
fun groupKey(section: Section, name: String): String =
    if (section == Section.Live) name else "${section.key}:$name"

fun groupKeyName(key: String): String {
    val prefix = Section.entries.firstOrNull { it != Section.Live && key.startsWith("${it.key}:") }
    return if (prefix == null) key else key.removePrefix("${prefix.key}:")
}

fun normalizeUrl(value: String): String {
    val v = value.trim()
    return if (v.contains("://")) v else "http://$v"
}
