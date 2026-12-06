package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader
import java.io.StringWriter

class M3uWriterTest {

    @Test
    fun cacheRoundTripKeepsEveryField() {
        val original = Playlist(
            listOf(
                Channel(0, 101, "News, Live", "http://s/live/u/p/1.ts", "http://logo/1.png", "News", "news.id", "News HD", null, null),
                Channel(1, 7, "Say \"Hi\"", "http://s/live/u/p/2.ts", null, "Kids: Fun", null, null, "Agent/1.0", "http://ref/"),
                Channel(2, 8, "Movie-like path", "http://s/hls/movie/stream.m3u8", null, "Other", null, null, null, null),
            ),
            "http://epg/guide.xml",
        )
        val text = StringWriter().also { M3uWriter.write(original, it) }.toString()
        val parsed = M3uParser.parse(BufferedReader(StringReader(text)), liveOnly = false)

        assertEquals(original.epgUrl, parsed.epgUrl)
        assertEquals(original.channels.size, parsed.channels.size)
        original.channels.zip(parsed.channels).forEach { (expected, actual) ->
            assertEquals(expected.number, actual.number)
            assertEquals(expected.url, actual.url)
            assertEquals(expected.logo, actual.logo)
            assertEquals(expected.group, actual.group)
            assertEquals(expected.tvgId, actual.tvgId)
            assertEquals(expected.tvgName, actual.tvgName)
            assertEquals(expected.userAgent, actual.userAgent)
            assertEquals(expected.referrer, actual.referrer)
        }
        assertEquals("News, Live", parsed.channels[0].name)
        assertEquals("Say \"Hi\"", parsed.channels[1].name)
    }

    @Test
    fun cacheKeepsCatchupAndServerZone() {
        val original = Playlist(
            listOf(
                Channel(0, 1, "Xtream", "http://s/live/u/p/1.ts", null, "News", null, null, null, null, 7, "xc", null),
                Channel(1, 2, "Template", "http://s/b.m3u8", null, "News", null, null, null, null, 2, "default", "http://s/arc?s={utc}&d={duration:60}"),
                Channel(2, 3, "Auto", "http://s/c.m3u8", null, "News", null, null, null, null, 3, null, null),
                Channel(3, 4, "None", "http://s/d.m3u8", null, "News", null, null, null, null),
            ),
            null,
            "America/New_York",
        )
        val text = StringWriter().also { M3uWriter.write(original, it) }.toString()
        val parsed = M3uParser.parse(BufferedReader(StringReader(text)), liveOnly = false)

        assertEquals("America/New_York", parsed.serverTimeZone)
        original.channels.zip(parsed.channels).forEach { (expected, actual) ->
            assertEquals(expected.catchupDays, actual.catchupDays)
            assertEquals(expected.catchupType, actual.catchupType)
            assertEquals(expected.catchupSource, actual.catchupSource)
        }
    }

    @Test
    fun cachedCopyIsTheSamePlaylistUntilAChannelChanges() {
        val news = Channel(
            0, 101, "News", "http://s/live/u/p/1.ts", "http://logo/1.png", "News", "news.id", null, null, null, 7, "xc",
        )
        val kids = Channel(1, 7, "Kids", "http://s/live/u/p/2.ts", null, "Kids", null, null, null, null)
        val original = Playlist(listOf(news, kids), null, "Europe/Madrid")
        val text = StringWriter().also { M3uWriter.write(original, it) }.toString()
        val parsed = M3uParser.parse(BufferedReader(StringReader(text)), liveOnly = false)

        assertTrue(parsed.sameAs(original))
        assertFalse(parsed.sameAs(Playlist(listOf(news, kids.copy(logo = "http://logo/2.png")), null, "Europe/Madrid")))
    }
}
