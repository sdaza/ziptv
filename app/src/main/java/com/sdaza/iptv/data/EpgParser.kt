package com.sdaza.iptv.data

import org.xmlpull.v1.XmlPullParser
import java.time.LocalDateTime
import java.time.ZoneOffset

interface EpgSink {
    val programmes: Int
    fun channel(id: String, names: List<String>, icon: String?)
    fun programme(channel: String, start: Long, stop: Long, title: String, description: String?)
}

/** Keeps programmes between [from] and [to], reaching back to [archiveFrom] for the channels with an archive. */
class EpgParser(
    private val wantedIds: Set<String>,
    private val wantedNames: Set<String>,
    private val from: Long,
    private val to: Long,
    private val archiveIds: Set<String> = emptySet(),
    private val archiveNames: Set<String> = emptySet(),
    private val archiveFrom: Long = from,
) {
    private val accepted = HashSet(wantedIds)
    private val archived = HashSet(archiveIds)
    private val declared = HashSet<String>()

    fun parse(parser: XmlPullParser, sink: EpgSink) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> readChannel(parser, sink)
                    "programme" -> readProgramme(parser, sink)
                }
            }
            event = parser.next()
        }
    }

    private fun readChannel(p: XmlPullParser, sink: EpgSink) {
        val id = p.getAttributeValue(null, "id")?.trim()?.lowercase()
        val names = ArrayList<String>()
        var icon: String? = null
        val depth = p.depth
        while (true) {
            val event = p.next()
            if (event == XmlPullParser.END_DOCUMENT) break
            if (event == XmlPullParser.END_TAG && p.depth == depth) break
            if (event == XmlPullParser.START_TAG) {
                when (p.name) {
                    "display-name" -> names += readText(p)
                    "icon" -> if (icon == null) icon = p.getAttributeValue(null, "src")?.trim()?.ifEmpty { null }
                }
            }
        }
        if (id.isNullOrEmpty() || id in declared) return
        val normalized = names.map(::normalizeName).filter { it.isNotEmpty() }.distinct()
        if (id in wantedIds || normalized.any { it in wantedNames }) {
            accepted += id
            declared += id
            if (normalized.any { it in archiveNames }) archived += id
            sink.channel(id, normalized, icon)
        }
    }

    private fun readProgramme(p: XmlPullParser, sink: EpgSink) {
        val channel = p.getAttributeValue(null, "channel")?.trim()?.lowercase()
        val start = parseXmltvTime(p.getAttributeValue(null, "start"))
        val stop = parseXmltvTime(p.getAttributeValue(null, "stop"))
        val wanted = channel != null && channel in accepted &&
            start > 0 && stop > start && stop > (if (channel in archived) archiveFrom else from) && start < to

        var title: String? = null
        var description: String? = null
        val depth = p.depth
        while (true) {
            val event = p.next()
            if (event == XmlPullParser.END_DOCUMENT) break
            if (event == XmlPullParser.END_TAG && p.depth == depth) break
            if (wanted && event == XmlPullParser.START_TAG && p.depth == depth + 1) {
                when (p.name) {
                    "title" -> readText(p).let { if (title.isNullOrEmpty()) title = it }
                    "desc" -> readText(p).let { if (description.isNullOrEmpty()) description = it }
                }
            }
        }

        val programmeTitle = title
        if (!wanted || programmeTitle.isNullOrEmpty()) return
        if (declared.add(channel)) sink.channel(channel, emptyList(), null)
        sink.programme(channel, start, stop, programmeTitle, description?.take(MAX_DESCRIPTION))
    }

    private fun readText(p: XmlPullParser): String {
        val depth = p.depth
        val text = StringBuilder()
        while (true) {
            val event = p.next()
            if (event == XmlPullParser.TEXT) text.append(p.text)
            else if (event == XmlPullParser.END_DOCUMENT) break
            else if (event == XmlPullParser.END_TAG && p.depth == depth) break
        }
        return text.toString().trim()
    }

    private companion object {
        const val MAX_DESCRIPTION = 600
    }
}

/** Parses XMLTV timestamps such as `20241129100000 +0100`; returns epoch millis or -1. */
fun parseXmltvTime(value: String?): Long {
    val s = value?.trim() ?: return -1
    if (s.length < 12 || !s.substring(0, 12).all(Char::isDigit)) return -1
    return try {
        val second = if (s.length >= 14 && s[12].isDigit() && s[13].isDigit()) s.substring(12, 14).toInt() else 0
        val local = LocalDateTime.of(
            s.substring(0, 4).toInt(),
            s.substring(4, 6).toInt(),
            s.substring(6, 8).toInt(),
            s.substring(8, 10).toInt(),
            s.substring(10, 12).toInt(),
            second,
        )
        var offsetSeconds = 0
        val sign = s.indexOfAny(charArrayOf('+', '-'), startIndex = 12)
        if (sign >= 0) {
            val digits = s.substring(sign + 1).filter(Char::isDigit)
            if (digits.length >= 4) {
                val magnitude = digits.substring(0, 2).toInt() * 3600 + digits.substring(2, 4).toInt() * 60
                offsetSeconds = if (s[sign] == '-') -magnitude else magnitude
            }
        }
        (local.toEpochSecond(ZoneOffset.UTC) - offsetSeconds) * 1000
    } catch (e: RuntimeException) {
        -1
    }
}

private val QUALITY_TAGS = arrayOf("hd", "fhd", "uhd", "sd", "4k", "hevc", "h265", "1080p", "720p", "50fps", "60fps")

/**
 * A channel name as guides and playlists agree on it: lowercase letters and digits, without notes in brackets, a
 * country prefix ("UK: ", "US | ") or quality tags. Every channel goes through this at each start, so it walks the
 * name by hand: the regular expressions it used took longer than reading the whole playlist.
 */
fun normalizeName(name: String): String {
    val s = withoutBrackets(name.lowercase()).trim()
    val start = countryPrefixEnd(s)
    val out = StringBuilder(s.length - start)
    var i = start
    while (i < s.length) {
        val tag = qualityTagAt(s, i, start)
        if (tag > 0) {
            i += tag
            continue
        }
        val c = s[i]
        if (c in 'a'..'z' || c in '0'..'9') out.append(c)
        i++
    }
    return out.toString()
}

/** [s] with each `[…]` and `(…)` turned into a space. */
private fun withoutBrackets(s: String): String {
    if (s.indexOf('[') < 0 && s.indexOf('(') < 0) return s
    val out = StringBuilder(s.length)
    var i = 0
    while (i < s.length) {
        val c = s[i]
        val end = when (c) {
            '[' -> closing(s, i + 1, ']')
            '(' -> closing(s, i + 1, ')')
            else -> -1
        }
        if (end >= 0) {
            out.append(' ')
            i = end + 1
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

private fun closing(s: String, from: Int, close: Char): Int {
    for (j in from until s.length) {
        val c = s[j]
        if (c == close) return j
        if (c == '\n' || c == '\r' || c == '\u0085' || c == '\u2028' || c == '\u2029') return -1
    }
    return -1
}

/** Where the name starts after a prefix of two or three letters and `:`, `|` or `- `, such as "uk: "; 0 without one. */
private fun countryPrefixEnd(s: String): Int {
    for (letters in 3 downTo 2) {
        if (s.length < letters || (0 until letters).any { s[it] !in 'a'..'z' }) continue
        var i = letters
        while (i < s.length && isSpace(s[i])) i++
        when {
            i < s.length && (s[i] == '|' || s[i] == ':') -> i++
            i + 1 < s.length && s[i] == '-' && isSpace(s[i + 1]) -> i += 2
            else -> continue
        }
        while (i < s.length && isSpace(s[i])) i++
        return i
    }
    return 0
}

/** The length of the quality tag that is a whole word at [i] in [s], whose text starts at [start]; 0 if none is. */
private fun qualityTagAt(s: String, i: Int, start: Int): Int {
    if (i > start && isWordChar(s[i - 1])) return 0
    for (tag in QUALITY_TAGS) {
        val end = i + tag.length
        if (s.startsWith(tag, i) && (end == s.length || !isWordChar(s[end]))) return tag.length
    }
    return 0
}

private fun isSpace(c: Char) = c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\u000C' || c == '\r'

private fun isWordChar(c: Char) = c.isLetterOrDigit() || c == '_'
