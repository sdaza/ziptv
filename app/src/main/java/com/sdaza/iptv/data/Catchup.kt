package com.sdaza.iptv.data

import java.net.URLDecoder
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

const val DAY_MS = 24 * 60 * 60 * 1000L

/** True when [start] (epoch milliseconds) is in the past but recent enough for the channel's archive. */
fun Channel.archiveHolds(start: Long, now: Long): Boolean =
    catchupDays > 0 && start < now && start >= now - catchupDays * DAY_MS && catchupKind(this) != null

/** The Xtream server and login a channel's stream URL belongs to, if it's an Xtream live URL. */
data class XtreamLogin(val server: String, val username: String, val password: String)

fun xtreamLogin(url: String): XtreamLogin? =
    xtreamLive.matchEntire(url)?.let { m -> XtreamLogin(m.groupValues[1], pathText(m.groupValues[2]), pathText(m.groupValues[3])) }

private fun pathText(segment: String): String =
    runCatching { URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8") }.getOrDefault(segment)

/** Archive URLs built from the Xtream login need the server's time zone. */
fun needsServerZone(channel: Channel): Boolean = catchupKind(channel) == "xc"

/**
 * Where to watch [channel]'s archive from [start] to [stop] (epoch milliseconds), or null when it keeps none
 * or its URL can't be worked out. Xtream servers read the start in their own zone, [serverZone].
 */
fun catchupUrl(channel: Channel, start: Long, stop: Long, now: Long, serverZone: ZoneId = ZoneOffset.UTC): String? {
    if (channel.catchupDays <= 0) return null
    val url = channel.url
    val source = channel.catchupSource?.trim().orEmpty()
    return when (catchupKind(channel)) {
        "xc" -> xtreamLive.matchEntire(url)?.let { m ->
            val (server, user, pass, id) = m.destructured
            val minutes = ((stop - start + 59_999) / 60_000).coerceAtLeast(1)
            val at = xtreamTime.format(Instant.ofEpochMilli(start).atZone(serverZone))
            "$server/timeshift/$user/$pass/$minutes/$at/$id.ts"
        }
        "flussonic" -> flussonicHls.matchEntire(url)?.let { m ->
            "${m.groupValues[1]}/${m.groupValues[2]}-${start / 1000}-${(stop - start) / 1000}.m3u8${m.groupValues[3]}"
        } ?: flussonicTs.matchEntire(url)?.let { m ->
            "${m.groupValues[1]}/timeshift_abs-${start / 1000}.ts${m.groupValues[2]}"
        }
        "shift" -> url + (if ('?' in url) "&" else "?") + "utc=${start / 1000}&lutc=${now / 1000}"
        "append" -> url + expand(source, start, stop, now)
        "default" -> expand(source, start, stop, now)
        else -> null
    }
}

internal fun catchupKind(channel: Channel): String? {
    val type = channel.catchupType?.trim()?.lowercase().orEmpty()
    val hasSource = !channel.catchupSource.isNullOrBlank()
    return when {
        type == "xc" -> "xc".takeIf { xtreamLive.matches(channel.url) }
        type in flussonicTypes -> "flussonic"
        type == "shift" || type == "timeshift" -> "shift"
        type == "append" && hasSource -> "append"
        hasSource -> "default"
        xtreamLive.matches(channel.url) -> "xc"
        else -> "shift"
    }
}

/** Fills in the placeholders IPTV players share: `{utc}`, `${start}`, `{duration:60}`, `{Y}-{m}-{d}`, `{utc:YmdHMS}`… */
internal fun expand(template: String, start: Long, stop: Long, now: Long): String =
    placeholder.replace(template) { m ->
        val name = m.groupValues[1]
        val arg = m.groupValues[2].ifEmpty { null }
        val seconds = when (name.lowercase()) {
            "utc", "start" -> start / 1000
            "utcend", "end" -> stop / 1000
            "lutc", "now", "timestamp" -> now / 1000
            "duration" -> return@replace ((stop - start) / 1000 / divisor(arg)).toString()
            "offset" -> return@replace ((now - start) / 1000 / divisor(arg)).toString()
            else -> return@replace utcField(name, start) ?: m.value
        }
        if (arg != null) utcFormat(arg, seconds * 1000) else seconds.toString()
    }

private fun divisor(arg: String?): Long = arg?.toLongOrNull()?.takeIf { it > 0 } ?: 1

private fun utcField(name: String, time: Long): String? {
    val t = Instant.ofEpochMilli(time).atZone(ZoneOffset.UTC)
    return when (name) {
        "Y" -> t.year.toString().padStart(4, '0')
        "m" -> t.monthValue.toString().padStart(2, '0')
        "d" -> t.dayOfMonth.toString().padStart(2, '0')
        "H" -> t.hour.toString().padStart(2, '0')
        "M" -> t.minute.toString().padStart(2, '0')
        "S" -> t.second.toString().padStart(2, '0')
        else -> null
    }
}

private fun utcFormat(format: String, time: Long): String =
    format.map { c -> utcField(c.toString(), time) ?: c.toString() }.joinToString("")

private val xtreamLive = Regex("""^(https?://[^/]+)(?:/live)?/([^/]+)/([^/]+)/(\d+)(?:\.\w+)?$""", RegexOption.IGNORE_CASE)
private val xtreamTime = DateTimeFormatter.ofPattern("yyyy-MM-dd:HH-mm", Locale.US)
private val flussonicHls = Regex("""^(.*)/([^/?]+)\.m3u8(\?.*)?$""", RegexOption.IGNORE_CASE)
private val flussonicTs = Regex("""^(.*)/mpegts(?:\.ts)?(\?.*)?$""", RegexOption.IGNORE_CASE)
private val flussonicTypes = setOf("flussonic", "flussonic-hls", "flussonic-ts", "fs")
private val placeholder = Regex("""\$?\{([A-Za-z]+)(?::([^\}]*))?\}""")
