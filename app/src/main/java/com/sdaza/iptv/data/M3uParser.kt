package com.sdaza.iptv.data

import java.io.BufferedReader
import java.net.URLDecoder

object M3uParser {

    fun parse(reader: BufferedReader, liveOnly: Boolean = true): Playlist {
        var epgUrl: String? = null
        var serverTimeZone: String? = null
        var header: Map<String, String> = emptyMap()
        val channels = ArrayList<Channel>()
        var info: ExtInf? = null
        var extGroup: String? = null
        var userAgent: String? = null
        var referrer: String? = null
        var firstLine = true

        while (true) {
            var line = reader.readLine() ?: break
            if (firstLine) {
                line = line.removePrefix("\uFEFF")
                firstLine = false
            }
            line = line.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#")) {
                when {
                    line.startsWith("#EXTM3U", ignoreCase = true) -> {
                        header = attributes(line)
                        epgUrl = header["url-tvg"] ?: header["x-tvg-url"] ?: header["tvg-url"]
                        serverTimeZone = header[SERVER_TIME_ZONE]?.takeIf { it.isNotBlank() }
                    }
                    line.startsWith("#EXTINF", ignoreCase = true) -> info = parseExtInf(line)
                    line.startsWith("#EXTGRP:", ignoreCase = true) -> extGroup = line.substring(8).trim()
                    line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                        val option = line.substring(11).trim()
                        val value = option.substringAfter('=', "").trim()
                        when (option.substringBefore('=').trim().lowercase()) {
                            "http-user-agent" -> userAgent = value
                            "http-referrer", "http-referer" -> referrer = value
                        }
                    }
                }
                continue
            }

            if (!line.contains("://")) continue

            var url = line
            var ua = userAgent
            var ref = referrer
            val pipe = url.indexOf('|')
            if (pipe > 0) {
                url.substring(pipe + 1).split('&').forEach { pair ->
                    val value = decode(pair.substringAfter('=', "").trim())
                    when (pair.substringBefore('=').trim().lowercase()) {
                        "user-agent" -> ua = value
                        "referer", "referrer" -> ref = value
                    }
                }
                url = url.substring(0, pipe).trim()
            }

            val attrs = info?.attrs.orEmpty()
            val keep = !(liveOnly && isVod(url))
            if (keep) {
                val tvgName = attrs["tvg-name"]?.takeIf { it.isNotBlank() }
                val name = info?.title?.takeIf { it.isNotBlank() }
                    ?: tvgName
                    ?: url.substringBefore('?').substringAfterLast('/')
                val group = attrs["group-title"]?.takeIf { it.isNotBlank() }
                    ?: extGroup?.takeIf { it.isNotBlank() }
                    ?: "Other"
                val index = channels.size
                val catchup = catchup(attrs, header)
                channels += Channel(
                    index = index,
                    number = attrs["tvg-chno"]?.toIntOrNull() ?: (index + 1),
                    name = name,
                    url = url,
                    logo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() },
                    group = group,
                    tvgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() },
                    tvgName = tvgName,
                    userAgent = ua ?: attrs["http-user-agent"] ?: attrs["user-agent"],
                    referrer = ref ?: attrs["http-referrer"] ?: attrs["http-referer"],
                    catchupDays = catchup?.days ?: 0,
                    catchupType = catchup?.type,
                    catchupSource = catchup?.source,
                )
            }

            info = null
            extGroup = null
            userAgent = null
            referrer = null
        }

        return Playlist(withShortNames(channels), epgUrl?.takeIf { it.isNotBlank() }, serverTimeZone)
    }

    /** The cache's note of the Xtream server's time zone; not something providers write. */
    const val SERVER_TIME_ZONE = "x-server-timezone"

    internal data class Catchup(val days: Int, val type: String?, val source: String?)

    /** A channel's archive, from its own attributes or else the playlist header's. */
    private fun catchup(attrs: Map<String, String>, header: Map<String, String>): Catchup? {
        fun value(vararg keys: String) =
            keys.firstNotNullOfOrNull { attrs[it]?.takeIf(String::isNotBlank) }
                ?: keys.firstNotNullOfOrNull { header[it]?.takeIf(String::isNotBlank) }
        val type = value("catchup", "catchup-type")?.lowercase()
        val source = value("catchup-source")
        if (type != null && type in OFF_CATCHUP) return null
        val days = value("catchup-days", "timeshift", "tvg-rec")?.toDoubleOrNull()?.toInt()
            ?: if (type != null || source != null) DEFAULT_CATCHUP_DAYS else return null
        if (days <= 0) return null
        return Catchup(days, type?.takeUnless { it == "1" || it == "true" }, source)
    }

    private const val DEFAULT_CATCHUP_DAYS = 3
    private val OFF_CATCHUP = setOf("0", "false", "none", "disabled", "vod")

    internal data class ExtInf(val attrs: Map<String, String>, val title: String)

    internal fun parseExtInf(line: String): ExtInf {
        val body = line.substringAfter(':', "")
        var inQuotes = false
        var split = -1
        for (i in body.indices) {
            val c = body[i]
            if (c == '"') {
                inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                split = i
                break
            }
        }
        if (split < 0) split = body.lastIndexOf(',')
        val attrPart = if (split >= 0) body.substring(0, split) else body
        val title = if (split >= 0) body.substring(split + 1).trim() else ""
        return ExtInf(attributes(attrPart), title)
    }

    /**
     * `key="value"` pairs, keys lowercased and values trimmed. By hand rather than with a regex: a channel list has
     * tens of thousands of these lines, and it's read every time the app opens.
     */
    private fun attributes(text: String): Map<String, String> {
        val map = HashMap<String, String>()
        val n = text.length
        var i = 0
        while (i < n) {
            if (!isKeyChar(text[i])) {
                i++
                continue
            }
            var end = i
            while (end < n && isKeyChar(text[end])) end++
            var p = end
            while (p < n && isSpace(text[p])) p++
            if (p < n && text[p] == '=') {
                p++
                while (p < n && isSpace(text[p])) p++
                if (p < n && text[p] == '"') {
                    val close = text.indexOf('"', p + 1)
                    if (close >= 0) {
                        map[text.substring(i, end).lowercase()] = text.substring(p + 1, close).trim()
                        i = close + 1
                        continue
                    }
                }
            }
            i = end
        }
        return map
    }

    /** What a regex's `\s` matches. */
    private fun isSpace(c: Char) = c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r'

    private fun isKeyChar(c: Char) = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_' || c == '-'

    private fun isVod(url: String): Boolean =
        url.contains("/movie/", ignoreCase = true) || url.contains("/series/", ignoreCase = true)

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
