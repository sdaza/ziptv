package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistSourceTest {

    private fun m3u(url: String, epgUrl: String = "", userAgent: String = "") =
        PlaylistSource(SourceType.M3U, "m", url, epgUrl = epgUrl, userAgent = userAgent)

    @Test
    fun linksWithoutSchemeGetHttp() {
        assertEquals("http://lists.example/tv.m3u", m3u("  lists.example/tv.m3u ").playlistUrl)
        assertEquals("https://lists.example/tv.m3u", m3u("https://lists.example/tv.m3u").playlistUrl)
    }

    @Test
    fun m3uGuidesComeFromThePlaylistHeaderUnlessSet() {
        val source = m3u("lists.example/tv.m3u")
        assertEquals(
            listOf("https://epg.example/a.xml.gz", "http://epg.example/b.xml"),
            source.guideUrls("https://epg.example/a.xml.gz, epg.example/b.xml ,"),
        )
        assertTrue(source.guideUrls(null).isEmpty())
        assertEquals(
            listOf("http://own.example/guide.xml"),
            m3u("lists.example/tv.m3u", epgUrl = "own.example/guide.xml").guideUrls("https://epg.example/a.xml.gz"),
        )
    }

    @Test
    fun xtreamLoginIsEncodedSoACommaCantSplitTheGuideUrl() {
        val source = PlaylistSource(SourceType.XTREAM, "x", "provider.example:8080/", " me ", "a,b&c")
        assertEquals(
            listOf("http://provider.example:8080/xmltv.php?username=me&password=a%2Cb%26c"),
            source.guideUrls("https://ignored.example/epg.xml"),
        )
        assertEquals("http://provider.example:8080", source.serverUrl)
        assertEquals("provider.example", source.host)
    }

    @Test
    fun blankUserAgentMeansTheDefault() {
        assertEquals(DEFAULT_USER_AGENT, m3u("x", userAgent = " ").effectiveUserAgent)
        assertEquals("MyBox/1.0", m3u("x", userAgent = "MyBox/1.0").effectiveUserAgent)
    }
}
