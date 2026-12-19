package com.sdaza.iptv.data

import android.content.Context
import android.os.Process
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import javax.net.ssl.SSLException

class PlaylistRepository(context: Context, private val http: OkHttpClient) {

    private val cache = File(context.filesDir, "channels.bin")
    /** The cache as M3U text, which versions before 3.20 kept; read until the next download replaces it. */
    private val m3uCache = File(context.filesDir, "channels.m3u")
    private val legacyFiles = listOf(File(context.filesDir, "playlist.m3u"), File(context.filesDir, "playlist.m3u.tmp"))

    suspend fun loadCached(): Playlist? = withContext(Dispatchers.IO) {
        legacyFiles.forEach { it.delete() }
        when {
            cache.length() > 0L -> try {
                DataInputStream(cache.inputStream().buffered(BUFFER)).use { ChannelCache.read(it) }
            } catch (e: IOException) {
                null
            }
            m3uCache.length() > 0L -> m3uCache.bufferedReader().use { M3uParser.parse(it, liveOnly = false) }
            else -> null
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        cache.delete()
        m3uCache.delete()
    }

    /** Downloads and parses the channel list; the cached copy is only replaced if the new one has channels. */
    suspend fun download(source: PlaylistSource): Playlist = inBackground {
        val playlist = when (source.type) {
            SourceType.M3U -> downloadM3u(source.playlistUrl, source)
            SourceType.XTREAM -> try {
                XtreamApi(http, source).livePlaylist().takeIf { it.channels.isNotEmpty() }
                    ?: downloadM3u(source.playlistUrl, source)
            } catch (e: XtreamAuthException) {
                throw e
            } catch (e: IOException) {
                runCatching { downloadM3u(source.playlistUrl, source) }.getOrElse { throw e }
            }
        }
        if (playlist.channels.isEmpty()) throw IOException("No channels found. Check the URL or your credentials.")
        val partial = File(cache.path + ".tmp")
        DataOutputStream(partial.outputStream().buffered(BUFFER)).use { ChannelCache.write(playlist, it) }
        if (!partial.renameTo(cache)) {
            partial.copyTo(cache, overwrite = true)
            partial.delete()
        }
        m3uCache.delete()
        playlist
    }

    private fun downloadM3u(url: String, source: PlaylistSource): Playlist {
        val request = Request.Builder().url(url).header("User-Agent", source.effectiveUserAgent).build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Server returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response from server")
            body.charStream().buffered(BUFFER).use { M3uParser.parse(it, source.liveOnly) }
        }
    }

    private companion object {
        const val BUFFER = 1 shl 16
    }
}

/** Movies and shows from an Xtream account, cached in memory for the session. */
class VodRepository(private val http: OkHttpClient) {

    private var api: Pair<PlaylistSource, XtreamApi>? = null
    private val categories = ConcurrentHashMap<Section, List<Category>>()
    private val movies = ConcurrentHashMap<String, List<Movie>>()
    private val shows = ConcurrentHashMap<String, List<Series>>()
    private val showInfo = ConcurrentHashMap<String, SeriesInfo>()

    @Synchronized
    private fun api(source: PlaylistSource): XtreamApi {
        api?.let { (cached, client) -> if (cached == source) return client }
        categories.clear()
        movies.clear()
        shows.clear()
        showInfo.clear()
        return XtreamApi(http, source).also { api = source to it }
    }

    suspend fun account(source: PlaylistSource): AccountInfo = withContext(Dispatchers.IO) { api(source).account() }

    /** The zone an Xtream server reports; [source] may be a login read from a stream URL, so it isn't cached. */
    suspend fun timeZone(source: PlaylistSource): String? = withContext(Dispatchers.IO) { XtreamApi(http, source).timeZone() }

    suspend fun categories(source: PlaylistSource, section: Section): List<Category> = withContext(Dispatchers.IO) {
        val client = api(source)
        categories[section] ?: when (section) {
            Section.Movies -> client.movieCategories()
            Section.Shows -> client.showCategories()
            Section.Live -> emptyList()
        }.also { categories[section] = it }
    }

    suspend fun movies(source: PlaylistSource, categoryId: String?): List<Movie> = withContext(Dispatchers.IO) {
        val client = api(source)
        movies[categoryId.orEmpty()] ?: client.movies(categoryId).also { movies[categoryId.orEmpty()] = it }
    }

    suspend fun shows(source: PlaylistSource, categoryId: String?): List<Series> = withContext(Dispatchers.IO) {
        val client = api(source)
        shows[categoryId.orEmpty()] ?: client.shows(categoryId).also { shows[categoryId.orEmpty()] = it }
    }

    suspend fun movieInfo(source: PlaylistSource, id: String): MovieInfo = withContext(Dispatchers.IO) {
        api(source).movieInfo(id)
    }

    suspend fun showInfo(source: PlaylistSource, id: String): SeriesInfo = withContext(Dispatchers.IO) {
        val client = api(source)
        showInfo[id] ?: client.showInfo(id).also { showInfo[id] = it }
    }

    fun movieUrl(source: PlaylistSource, movie: Movie): String = api(source).movieUrl(movie)

    fun episodeUrl(source: PlaylistSource, episode: Episode): String = api(source).episodeUrl(episode)
}

class EpgRepository(context: Context, http: OkHttpClient) {

    private val db = EpgDatabase(context)
    private val http = http.newBuilder().readTimeout(3, TimeUnit.MINUTES).build()

    suspend fun refresh(urls: List<String>, userAgent: String, playlist: Playlist): Int = inBackground {
        val wantedIds = playlist.channels.mapNotNullTo(HashSet()) { it.tvgId?.lowercase() }
        val wantedNames = HashSet<String>().apply {
            playlist.channels.forEach { ch ->
                add(normalizeName(ch.name))
                ch.tvgName?.let { add(normalizeName(it)) }
            }
            remove("")
        }
        val now = System.currentTimeMillis()
        val archive = playlist.channels.filter { it.catchupDays > 0 }
        val archiveDays = archive.maxOfOrNull { it.catchupDays }?.coerceAtMost(MAX_ARCHIVE_DAYS) ?: 0
        val parser = EpgParser(
            wantedIds, wantedNames, now - 3 * HOUR, now + 48 * HOUR,
            archiveIds = archive.mapNotNullTo(HashSet()) { it.tvgId?.lowercase() },
            archiveNames = archive.flatMapTo(HashSet()) { ch -> listOfNotNull(ch.name, ch.tvgName).map(::normalizeName) } - "",
            archiveFrom = minOf(now - 3 * HOUR, now - archiveDays * DAY_MS),
        )

        db.replaceAll { sink ->
            var succeeded = 0
            var lastError: Exception? = null
            for (url in urls) {
                val before = sink.programmes
                try {
                    open(url, userAgent) { input -> parser.parse(newXmlParser(input), sink) }
                    succeeded++
                } catch (e: Exception) {
                    lastError = e
                    if (sink.programmes > before) succeeded++
                }
            }
            if (succeeded == 0) throw lastError ?: IOException("No guide data")
        }
    }

    fun channelKeys(playlist: Playlist): Map<Int, String> {
        val rows = db.channels()
        if (rows.isEmpty()) return emptyMap()
        val ids = HashSet<String>()
        val byName = HashMap<String, String>()
        rows.forEach { (id, name) ->
            ids += id
            if (name.isNotEmpty()) byName.putIfAbsent(name, id)
        }
        val keys = HashMap<Int, String>()
        for (ch in playlist.channels) {
            val id = ch.tvgId?.lowercase()
            val key = if (id != null && id in ids) id
            else byName[normalizeName(ch.tvgName ?: ch.name)] ?: byName[normalizeName(ch.name)]
            if (key != null) keys[ch.index] = key
        }
        return keys
    }

    /** The guide's own pictures of its channels, by the keys [channelKeys] gives. */
    fun icons(): Map<String, String> = db.icons()

    fun current(now: Long): Map<String, Programme> = db.current(now)

    fun upcoming(key: String, now: Long, limit: Int = 3): List<Programme> = db.upcoming(key, now, limit)

    /** The programmes on [key] that overlap [from]..[to]; [descriptions] false leaves them out. */
    fun programmes(key: String, from: Long, to: Long, descriptions: Boolean = true): List<Programme> =
        db.programmes(key, from, to, descriptions)

    fun description(key: String, start: Long): String? = db.description(key, start)

    private fun <T> open(url: String, userAgent: String, block: (InputStream) -> T): T {
        val request = Request.Builder().url(url).header("User-Agent", userAgent).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Guide server returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty guide response")
            val input = BufferedInputStream(body.byteStream(), BUFFER)
            input.mark(2)
            val gzipped = input.read() == 0x1f && input.read() == 0x8b
            input.reset()
            return block(if (gzipped) GZIPInputStream(input, BUFFER) else input)
        }
    }

    private fun newXmlParser(input: InputStream): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        runCatching { setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true) }
        setInput(input, null)
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val BUFFER = 1 shl 16
        const val MAX_ARCHIVE_DAYS = 7
    }
}

/**
 * Runs [block] on an IO thread at background priority: downloading and reading a whole playlist or guide shouldn't take
 * the CPU from the screen and the video. [block] doesn't suspend, so the thread it lowers is the one it runs on.
 */
private suspend fun <T> inBackground(block: () -> T): T = withContext(Dispatchers.IO) {
    val priority = Process.getThreadPriority(Process.myTid())
    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
    try {
        block()
    } finally {
        Process.setThreadPriority(priority)
    }
}

fun Throwable.friendlyMessage(): String = when (this) {
    is UnknownHostException -> "Server not found. Check the URL and your connection."
    is SocketTimeoutException -> "The server took too long to respond."
    is ConnectException -> "Couldn't connect to the server."
    is SSLException -> "Secure connection failed."
    is IllegalArgumentException -> "That URL doesn't look right."
    else -> message ?: javaClass.simpleName
}
