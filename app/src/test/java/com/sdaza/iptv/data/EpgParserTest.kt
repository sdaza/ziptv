package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.StringReader
import java.time.Instant

class EpgParserTest {

    private class ListSink : EpgSink {
        val channels = mutableMapOf<String, List<String>>()
        val icons = mutableMapOf<String, String?>()
        val items = mutableListOf<Pair<String, Programme>>()
        override val programmes: Int get() = items.size

        override fun channel(id: String, names: List<String>, icon: String?) {
            channels[id] = names
            icons[id] = icon
        }

        override fun programme(channel: String, start: Long, stop: Long, title: String, description: String?) {
            items += channel to Programme(start, stop, title, description)
        }
    }

    private fun millis(iso: String) = Instant.parse(iso).toEpochMilli()

    @Test
    fun parsesXmltvTimestamps() {
        assertEquals(millis("2024-11-29T09:00:00Z"), parseXmltvTime("20241129100000 +0100"))
        assertEquals(millis("2024-11-29T15:30:00Z"), parseXmltvTime("20241129103000 -0500"))
        assertEquals(millis("2024-11-29T10:30:00Z"), parseXmltvTime("202411291030"))
        assertEquals(-1L, parseXmltvTime("garbage"))
        assertEquals(-1L, parseXmltvTime(null))
    }

    @Test
    fun normalizesNamesForMatching() {
        assertEquals("bbcone", normalizeName("UK: BBC One HD"))
        assertEquals("bbcone", normalizeName("BBC One"))
        assertEquals("espn2", normalizeName("ESPN 2 [FHD] (backup)"))
        assertEquals("cnn", normalizeName("US | CNN"))
        assertEquals("tv5monde", normalizeName("TV-5 Monde"))
        assertEquals("", normalizeName("القناة"))
    }

    /** The regular expressions normalizeName replaced, which it must still agree with. */
    private fun normalizeWithRegex(name: String): String {
        var s = name.lowercase()
        s = Regex("""\[.*?]|\(.*?\)""").replace(s, " ")
        s = Regex("""^[a-z]{2,3}\s*(?:[|:]|-\s)\s*""").replace(s.trim(), "")
        s = Regex("""\b(hd|fhd|uhd|sd|4k|hevc|h265|1080p|720p|50fps|60fps)\b""").replace(s, " ")
        return Regex("[^a-z0-9]").replace(s, "")
    }

    @Test
    fun normalizesNamesAsTheRegularExpressionsDid() {
        val pieces = listOf(
            "UK", "us", "Fra", "abcd", ":", "|", "-", " - ", " ", "  ", "\t", "[", "]", "(", ")", "[FHD]", "(backup)",
            "HD", "fhd", "UHD", "sd", "4K", "hevc", "H265", "1080p", "720p", "50fps", "60FPS", "_", "é", "ñ", "2",
            "BBC", "One", "News", "x", "hdx", "xhd", "\n", "ü", "Ölü", "4k8",
        )
        val random = java.util.Random(7)
        repeat(20_000) {
            val name = buildString { repeat(1 + random.nextInt(8)) { append(pieces[random.nextInt(pieces.size)]) } }
            assertEquals(name, normalizeWithRegex(name), normalizeName(name))
        }
    }

    @Test
    fun keepsWantedChannelsAndProgrammesInsideWindow() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE tv SYSTEM "xmltv.dtd">
            <tv generator-info-name="test">
              <channel id="CNN.us"><display-name>CNN</display-name></channel>
              <channel id="bbc1.uk"><display-name lang="en">BBC One HD</display-name><icon src="x.png"/></channel>
              <channel id="other"><display-name>Other</display-name></channel>
              <programme start="20241129090000 +0000" stop="20241129100000 +0000" channel="CNN.us">
                <title lang="en">Morning News</title>
                <desc lang="en">Headlines &amp; weather</desc>
                <credits><actor>Someone</actor></credits>
              </programme>
              <programme start="20241129100000 +0000" stop="20241129110000 +0000" channel="bbc1.uk">
                <title><![CDATA[Doctor Who]]></title>
              </programme>
              <programme start="20241129100000 +0000" stop="20241129110000 +0000" channel="other">
                <title>Ignored</title>
              </programme>
              <programme start="20241125100000 +0000" stop="20241125110000 +0000" channel="CNN.us">
                <title>Too old</title>
              </programme>
              <programme start="20241129110000 +0000" stop="20241129120000 +0000" channel="undeclared">
                <title>Declared on the fly</title>
              </programme>
            </tv>
        """.trimIndent()

        val parser = KXmlParser().apply { setInput(StringReader(xml)) }
        val sink = ListSink()
        EpgParser(
            wantedIds = setOf("cnn.us", "undeclared"),
            wantedNames = setOf("bbcone"),
            from = millis("2024-11-29T00:00:00Z"),
            to = millis("2024-11-30T00:00:00Z"),
        ).parse(parser, sink)

        assertEquals(setOf("cnn.us", "bbc1.uk", "undeclared"), sink.channels.keys)
        assertEquals(listOf("bbcone"), sink.channels["bbc1.uk"])
        assertEquals(
            listOf("cnn.us" to "Morning News", "bbc1.uk" to "Doctor Who", "undeclared" to "Declared on the fly"),
            sink.items.map { it.first to it.second.title },
        )
        assertEquals("Headlines & weather", sink.items.first().second.description)
        assertTrue(sink.items.none { it.second.title == "Too old" })
        assertEquals(mapOf("cnn.us" to null, "bbc1.uk" to "x.png", "undeclared" to null), sink.icons)
    }

    @Test
    fun takesEachChannelsFirstIcon() {
        val xml = """
            <tv>
              <channel id="a"><icon src=" http://icons.test/a.png "/><display-name>A</display-name><icon src="second.png"/></channel>
              <channel id="b"><icon src=""/><icon src="http://icons.test/b.png"/><display-name>B</display-name></channel>
              <channel id="c"><display-name>C</display-name><icon/></channel>
            </tv>
        """.trimIndent()

        val parser = KXmlParser().apply { setInput(StringReader(xml)) }
        val sink = ListSink()
        EpgParser(wantedIds = setOf("a", "b", "c"), wantedNames = emptySet(), from = 0, to = 1).parse(parser, sink)

        assertEquals(
            mapOf("a" to "http://icons.test/a.png", "b" to "http://icons.test/b.png", "c" to null),
            sink.icons,
        )
    }

    @Test
    fun keepsMoreOfThePastForChannelsWithAnArchive() {
        val xml = """
            <tv>
              <channel id="arc"><display-name>Archive One</display-name></channel>
              <channel id="plain"><display-name>Plain</display-name></channel>
              <channel id="byname"><display-name>Named Archive</display-name></channel>
              <programme start="20241127100000 +0000" stop="20241127110000 +0000" channel="arc"><title>Old archived</title></programme>
              <programme start="20241127100000 +0000" stop="20241127110000 +0000" channel="plain"><title>Old plain</title></programme>
              <programme start="20241127100000 +0000" stop="20241127110000 +0000" channel="byname"><title>Old by name</title></programme>
              <programme start="20241129100000 +0000" stop="20241129110000 +0000" channel="plain"><title>Recent plain</title></programme>
            </tv>
        """.trimIndent()

        val parser = KXmlParser().apply { setInput(StringReader(xml)) }
        val sink = ListSink()
        EpgParser(
            wantedIds = setOf("arc", "plain"),
            wantedNames = setOf("namedarchive"),
            from = millis("2024-11-29T00:00:00Z"),
            to = millis("2024-11-30T00:00:00Z"),
            archiveIds = setOf("arc"),
            archiveNames = setOf("namedarchive"),
            archiveFrom = millis("2024-11-26T00:00:00Z"),
        ).parse(parser, sink)

        assertEquals(listOf("Old archived", "Old by name", "Recent plain"), sink.items.map { it.second.title })
    }
}
