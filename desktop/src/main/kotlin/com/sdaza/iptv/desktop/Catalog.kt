package com.sdaza.iptv.desktop

import com.sdaza.iptv.data.EpgParser
import com.sdaza.iptv.data.EpgSink
import com.sdaza.iptv.data.M3uParser
import com.sdaza.iptv.data.M3uWriter
import com.sdaza.iptv.data.Playlist
import com.sdaza.iptv.data.PlaylistSource
import com.sdaza.iptv.data.Programme
import com.sdaza.iptv.data.SourceType
import com.sdaza.iptv.data.XtreamApi
import com.sdaza.iptv.data.XtreamAuthException
import com.sdaza.iptv.data.normalizeName
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.net.ssl.SSLException

class Catalog(val http: OkHttpClient) {

    fun load(source: PlaylistSource): Playlist {
        val playlist = when (source.type) {
            SourceType.M3U -> loadM3u(source)
            SourceType.XTREAM -> try {
                XtreamApi(http, source).livePlaylist().takeIf { it.channels.isNotEmpty() }
                    ?: downloadM3u(source.playlistUrl, source)
            } catch (e: XtreamAuthException) {
                throw e
            } catch (e: IOException) {
                runCatching { downloadM3u(source.playlistUrl, source) }.getOrElse { throw e }
            }
        }
        if (playlist.channels.isEmpty()) throw IOException("No channels found. Check the address or your sign-in.")
        return playlist
    }

    fun guide(urls: List<String>, userAgent: String, playlist: Playlist): GuideMem {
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
            wantedIds,
            wantedNames,
            now - 3 * HOUR,
            now + 48 * HOUR,
            archiveIds = archive.mapNotNullTo(HashSet()) { it.tvgId?.lowercase() },
            archiveNames = archive.flatMapTo(HashSet()) { ch ->
                listOfNotNull(ch.name, ch.tvgName).map(::normalizeName)
            } - "",
            archiveFrom = minOf(now - 3 * HOUR, now - archiveDays * DAY_MS),
        )
        val sink = GuideMem()
        var succeeded = 0
        var lastError: Exception? = null
        for (url in urls) {
            val before = sink.programmes
            try {
                open(url, userAgent) { input -> parser.parse(xmlParser(input), sink) }
                succeeded++
            } catch (e: Exception) {
                lastError = e
                if (sink.programmes > before) succeeded++
            }
        }
        if (succeeded == 0) throw lastError ?: IOException("No guide data")
        sink.finish()
        return sink
    }

    private fun loadM3u(source: PlaylistSource): Playlist {
        val local = localFile(source.url)
        if (local != null) return local.bufferedReader().use { M3uParser.parse(it, source.liveOnly) }
        return downloadM3u(source.playlistUrl, source)
    }

    private fun downloadM3u(url: String, source: PlaylistSource): Playlist {
        val request = Request.Builder().url(url).header("User-Agent", source.effectiveUserAgent).build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Server returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response from server")
            body.charStream().buffered(BUFFER).use { M3uParser.parse(it, source.liveOnly) }
        }
    }

    private fun open(url: String, userAgent: String, block: (InputStream) -> Unit) {
        val request = Request.Builder().url(url).header("User-Agent", userAgent).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Guide server returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty guide response")
            val input = BufferedInputStream(body.byteStream(), BUFFER)
            input.mark(2)
            val gzipped = input.read() == 0x1f && input.read() == 0x8b
            input.reset()
            (if (gzipped) GZIPInputStream(input, BUFFER) else input).use(block)
        }
    }

    companion object {
        const val HOUR = 3_600_000L
        const val DAY_MS = 24 * HOUR
        const val BUFFER = 1 shl 16
        const val MAX_ARCHIVE_DAYS = 7

        fun client(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.MINUTES)
            .followRedirects(true)
            .build()

        fun localFile(url: String): File? {
            val path = when {
                url.startsWith("file:") -> runCatching { File(URI(url)) }.getOrNull()
                url.contains("://") -> null
                else -> File(url)
            } ?: return null
            return path.takeIf { it.isFile }
        }
    }
}

/** Programmes kept in memory for the channels in the playlist. Built off the UI thread, then swapped in. */
class GuideMem : EpgSink {
    override var programmes: Int = 0
        private set

    private val knownIds = HashSet<String>()
    private val idByName = HashMap<String, String>()
    val icons = HashMap<String, String>()
    private val byChannel = HashMap<String, ArrayList<Programme>>()

    override fun channel(id: String, names: List<String>, icon: String?) {
        knownIds += id
        for (name in names) if (name.isNotEmpty()) idByName.putIfAbsent(name, id)
        if (icon != null) icons[id] = icon
    }

    override fun programme(channel: String, start: Long, stop: Long, title: String, description: String?) {
        byChannel.getOrPut(channel) { ArrayList() }.add(Programme(start, stop, title, description))
        programmes++
    }

    fun finish() {
        for (list in byChannel.values) list.sortBy { it.start }
    }

    fun channelKeys(playlist: Playlist): Map<Int, String> {
        if (knownIds.isEmpty()) return emptyMap()
        val keys = HashMap<Int, String>()
        for (ch in playlist.channels) {
            val id = ch.tvgId?.lowercase()
            val key = if (id != null && id in knownIds) id
            else idByName[normalizeName(ch.tvgName ?: ch.name)] ?: idByName[normalizeName(ch.name)]
            if (key != null) keys[ch.index] = key
        }
        return keys
    }

    fun current(now: Long): Map<String, Programme> {
        val out = HashMap<String, Programme>(byChannel.size)
        for ((id, list) in byChannel) {
            val programme = list.currentAt(now) ?: continue
            out[id] = programme
        }
        return out
    }

    fun upcoming(key: String, now: Long, limit: Int): List<Programme> =
        byChannel[key].orEmpty().asSequence().filter { it.stop > now }.take(limit).toList()

    fun programmes(key: String, from: Long, to: Long): List<Programme> =
        byChannel[key].orEmpty().filter { it.start < to && it.stop > from }

    /** Saves the guide, so the next launch shows it at once. [sourceKey] tells which guide addresses it came from. */
    fun write(file: File, savedAt: Long, sourceKey: String) {
        val partial = File(file.path + ".tmp")
        DataOutputStream(BufferedOutputStream(GZIPOutputStream(FileOutputStream(partial), BUFFER))).use { out ->
            out.writeInt(GUIDE_FORMAT)
            out.writeLong(savedAt)
            out.writeText(sourceKey)
            out.writeStrings(knownIds)
            out.writeMap(idByName)
            out.writeMap(icons)
            out.writeInt(byChannel.size)
            for ((id, list) in byChannel) {
                out.writeText(id)
                out.writeInt(list.size)
                for (p in list) {
                    out.writeLong(p.start)
                    out.writeLong(p.stop)
                    out.writeText(p.title)
                    out.writeBoolean(p.description != null)
                    p.description?.let { out.writeText(it) }
                }
            }
        }
        if (!partial.renameTo(file)) {
            partial.copyTo(file, overwrite = true)
            partial.delete()
        }
    }

    companion object {
        private const val GUIDE_FORMAT = 1
        private const val BUFFER = 1 shl 16

        /** The guide [write] saved, or null when there's none or it can't be read. */
        fun read(file: File): SavedGuide? = runCatching {
            if (!file.isFile) return null
            DataInputStream(BufferedInputStream(GZIPInputStream(file.inputStream(), BUFFER))).use { input ->
                if (input.readInt() != GUIDE_FORMAT) return null
                val savedAt = input.readLong()
                val sourceKey = input.readText()
                val mem = GuideMem()
                mem.knownIds += input.readStrings()
                mem.idByName += input.readMap()
                mem.icons += input.readMap()
                repeat(input.readInt()) {
                    val id = input.readText()
                    val count = input.readInt()
                    val list = ArrayList<Programme>(count)
                    repeat(count) {
                        val start = input.readLong()
                        val stop = input.readLong()
                        val title = input.readText()
                        val description = if (input.readBoolean()) input.readText() else null
                        list += Programme(start, stop, title, description)
                    }
                    mem.byChannel[id] = list
                    mem.programmes += count
                }
                SavedGuide(mem, savedAt, sourceKey)
            }
        }.getOrNull()
    }
}

class SavedGuide(val guide: GuideMem, val savedAt: Long, val sourceKey: String)

// Length-prefixed UTF-8, since writeUTF stops at 64 KB and a long description could pass that.
private fun DataOutputStream.writeText(value: String) {
    val bytes = value.toByteArray(Charsets.UTF_8)
    writeInt(bytes.size)
    write(bytes)
}

private fun DataInputStream.readText(): String {
    val bytes = ByteArray(readInt())
    readFully(bytes)
    return String(bytes, Charsets.UTF_8)
}

private fun DataOutputStream.writeStrings(values: Collection<String>) {
    writeInt(values.size)
    values.forEach { writeText(it) }
}

private fun DataInputStream.readStrings(): List<String> = List(readInt()) { readText() }

private fun DataOutputStream.writeMap(values: Map<String, String>) {
    writeInt(values.size)
    for ((key, value) in values) {
        writeText(key)
        writeText(value)
    }
}

private fun DataInputStream.readMap(): Map<String, String> = HashMap<String, String>().apply {
    repeat(readInt()) { put(readText(), readText()) }
}

private fun List<Programme>.currentAt(now: Long): Programme? {
    var lo = 0
    var hi = lastIndex
    var found = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (this[mid].start <= now) {
            found = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    var i = found
    while (i >= 0 && this[i].stop > now) {
        if (this[i].start <= now) return this[i]
        i--
    }
    return null
}

private fun xmlParser(input: InputStream): XmlPullParser = org.kxml2.io.KXmlParser().apply {
    setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    runCatching { setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true) }
    setInput(input, null)
}

fun writeCache(playlist: Playlist, file: File) {
    val partial = File(file.path + ".tmp")
    partial.bufferedWriter().use { M3uWriter.write(playlist, it) }
    if (!partial.renameTo(file)) {
        partial.copyTo(file, overwrite = true)
        partial.delete()
    }
}

fun Throwable.friendly(): String = when (this) {
    is XtreamAuthException -> message ?: "Sign-in failed."
    is UnknownHostException -> "Server not found. Check the address and your connection."
    is SocketTimeoutException -> "The server took too long to respond."
    is ConnectException -> "Couldn't connect to the server."
    is SSLException -> "Secure connection failed."
    is IllegalArgumentException -> "That address doesn't look right."
    else -> message?.takeIf { it.isNotBlank() } ?: "Something went wrong."
}
