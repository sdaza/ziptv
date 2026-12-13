package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader

class M3uParserTest {

    private fun parse(text: String, liveOnly: Boolean = true): Playlist =
        M3uParser.parse(BufferedReader(StringReader(text.trimIndent())), liveOnly)

    @Test
    fun readsHeaderAttributesAndTitle() {
        val playlist = parse(
            """
            #EXTM3U url-tvg="http://epg.example/guide.xml.gz"
            #EXTINF:-1 tvg-id="CNN.us" tvg-name="CNN" tvg-logo="http://logo/cnn.png" group-title="News",CNN International, HD
            http://example.com/live/user/pass/1.ts
            """
        )
        assertEquals("http://epg.example/guide.xml.gz", playlist.epgUrl)
        val channel = playlist.channels.single()
        assertEquals("CNN International, HD", channel.name)
        assertEquals("CNN.us", channel.tvgId)
        assertEquals("CNN", channel.tvgName)
        assertEquals("http://logo/cnn.png", channel.logo)
        assertEquals("News", channel.group)
        assertEquals(1, channel.number)
    }

    @Test
    fun commaInsideQuotedAttributeDoesNotSplitTitle() {
        val channel = parse(
            """
            #EXTM3U
            #EXTINF:-1 group-title="News, Weather" tvg-chno="42",Weather Now
            http://example.com/weather.m3u8
            """
        ).channels.single()
        assertEquals("News, Weather", channel.group)
        assertEquals("Weather Now", channel.name)
        assertEquals(42, channel.number)
    }

    @Test
    fun skipsMoviesAndSeriesOnlyWhenLiveOnly() {
        val text = """
            #EXTM3U
            #EXTINF:-1 group-title="Sports",Sport 1
            http://host:8080/live/u/p/1.ts
            #EXTINF:-1 group-title="Movies",Some Movie
            http://host:8080/movie/u/p/2.mkv
            #EXTINF:-1 group-title="Series",Some Show S01E01
            http://host:8080/series/u/p/3.mp4
        """
        assertEquals(listOf("Sport 1"), parse(text, liveOnly = true).channels.map { it.name })
        assertEquals(3, parse(text, liveOnly = false).channels.size)
    }

    @Test
    fun readsExtGrpAndVlcOptions() {
        val channel = parse(
            """
            #EXTM3U
            #EXTINF:-1,Local Channel
            #EXTGRP:Regional
            #EXTVLCOPT:http-user-agent=MyAgent/1.0
            #EXTVLCOPT:http-referrer=http://ref.example/
            http://example.com/local.m3u8
            """
        ).channels.single()
        assertEquals("Regional", channel.group)
        assertEquals("MyAgent/1.0", channel.userAgent)
        assertEquals("http://ref.example/", channel.referrer)
    }

    @Test
    fun readsKodiStyleHeadersAfterPipe() {
        val channel = parse(
            """
            #EXTM3U
            #EXTINF:-1,Piped
            http://example.com/stream.m3u8|User-Agent=Agent%2F2.0&Referer=http://r.example/
            """
        ).channels.single()
        assertEquals("http://example.com/stream.m3u8", channel.url)
        assertEquals("Agent/2.0", channel.userAgent)
        assertEquals("http://r.example/", channel.referrer)
    }

    @Test
    fun handlesBomMissingGroupAndOptionsResetBetweenEntries() {
        val playlist = parse(
            "\uFEFF#EXTM3U\n" +
                "#EXTINF:-1 tvg-name=\"Fallback Name\",\n" +
                "#EXTVLCOPT:http-user-agent=OnlyFirst\n" +
                "http://example.com/a.ts\n" +
                "#EXTINF:-1,Second\n" +
                "http://example.com/b.ts\n"
        )
        val (first, second) = playlist.channels
        assertEquals("Fallback Name", first.name)
        assertEquals("Other", first.group)
        assertEquals("OnlyFirst", first.userAgent)
        assertNull(second.userAgent)
        assertEquals(2, second.number)
        assertNull(playlist.epgUrl)
    }

    @Test
    fun groupsKeepPlaylistOrder() {
        val playlist = parse(
            """
            #EXTM3U
            #EXTINF:-1 group-title="B",b1
            http://x/1
            #EXTINF:-1 group-title="A",a1
            http://x/2
            #EXTINF:-1 group-title="B",b2
            http://x/3
            """
        )
        assertEquals(listOf("B", "A"), playlist.groups)
        assertEquals(listOf("b1", "b2"), playlist.byGroup.getValue("B").map { it.name })
    }

    @Test
    fun readsCatchupFromChannelsOrTheHeader() {
        val playlist = parse(
            """
            #EXTM3U catchup="shift" catchup-days="5" x-server-timezone="Europe/Madrid"
            #EXTINF:-1 tvg-id="a",Inherits header
            http://s/a.m3u8
            #EXTINF:-1 catchup="default" catchup-source="http://s/arc?s={utc}" catchup-days="2",Own template
            http://s/b.m3u8
            #EXTINF:-1 timeshift="0",No archive
            http://s/c.m3u8
            #EXTINF:-1 catchup="disabled",Disabled
            http://s/d.m3u8
            """
        )
        assertEquals("Europe/Madrid", playlist.serverTimeZone)
        val (inherits, own, none, disabled) = playlist.channels
        assertEquals(Triple(5, "shift", null), Triple(inherits.catchupDays, inherits.catchupType, inherits.catchupSource))
        assertEquals(Triple(2, "default", "http://s/arc?s={utc}"), Triple(own.catchupDays, own.catchupType, own.catchupSource))
        assertEquals(0, none.catchupDays)
        assertEquals(0, disabled.catchupDays)
        assertEquals(5, playlist.catchupDays)

        val bare = parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-rec="3",Days only
            http://s/u/p/1
            #EXTINF:-1 catchup="xc",Type only
            http://s/u/p/2
            #EXTINF:-1,Plain
            http://s/u/p/3
            """
        )
        assertNull(bare.serverTimeZone)
        assertEquals(listOf(3, 3, 0), bare.channels.map { it.catchupDays })
        assertEquals(listOf(null, "xc", null), bare.channels.map { it.catchupType })
    }

    @Test
    fun readsAttributesWithOddSpacingAndCase() {
        val attrs = M3uParser.parseExtInf(
            """#EXTINF:-1 TVG-ID = " cnn.us "  group-title="News"junk tvg-logo="" lone key2="a=b" broken="open,Name"""
        ).attrs
        assertEquals("cnn.us", attrs["tvg-id"])
        assertEquals("News", attrs["group-title"])
        assertEquals("", attrs["tvg-logo"])
        assertEquals("a=b", attrs["key2"])
        assertNull(attrs["lone"])
        assertNull(attrs["broken"])
    }

    @Test
    fun buildsXtreamUrls() {
        val source = PlaylistSource(
            type = SourceType.XTREAM,
            name = "x",
            url = "provider.com:8080/",
            username = "me",
            password = "p@ss word",
        )
        assertEquals(
            "http://provider.com:8080/get.php?username=me&password=p%40ss+word&type=m3u_plus&output=ts",
            source.playlistUrl,
        )
        assertEquals(
            listOf("http://provider.com:8080/xmltv.php?username=me&password=p%40ss+word"),
            source.guideUrls(null),
        )
    }
}
