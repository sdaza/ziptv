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

private val bracketed = Regex("""\[.*?]|\(.*?\)""")
private val countryPrefix = Regex("""^[a-z]{2,3}\s*(?:[|:]|-\s)\s*""")
private val qualityTags = Regex("""\b(hd|fhd|uhd|sd|4k|hevc|h265|1080p|720p|50fps|60fps)\b""")
private val nonAlphanumeric = Regex("[^a-z0-9]")

fun normalizeName(name: String): String {
    var s = name.lowercase()
    s = bracketed.replace(s, " ")
    s = countryPrefix.replace(s.trim(), "")
    s = qualityTags.replace(s, " ")
    return nonAlphanumeric.replace(s, "")
}
