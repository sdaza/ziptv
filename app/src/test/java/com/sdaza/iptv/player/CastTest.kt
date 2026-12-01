package com.sdaza.iptv.player

import org.junit.Assert.assertEquals
import org.junit.Test

class CastTest {

    @Test
    fun xtreamLiveAndRecordingsAreCastAsHls() {
        assertEquals("http://host:8080/live/u/p/42.m3u8", castUrl("http://host:8080/live/u/p/42.ts"))
        assertEquals(
            "http://host:8080/timeshift/u/p/60/2026-11-30:20-00/42.m3u8",
            castUrl("http://host:8080/timeshift/u/p/60/2026-11-30:20-00/42.ts"),
        )
        assertEquals("http://host/live/u/p/42.m3u8?token=x", castUrl("http://host/live/u/p/42.TS?token=x"))
    }

    @Test
    fun otherStreamsAreCastAsTheyAre() {
        listOf(
            "http://host:8080/movie/u/p/7.mp4",
            "http://host:8080/live/u/p/42.m3u8",
            "http://cdn.example.com/channel/stream.ts",
            "http://host:8080/u/p/42",
        ).forEach { assertEquals(it, castUrl(it)) }
    }

    @Test
    fun contentTypeFollowsTheExtension() {
        assertEquals("application/x-mpegURL", castContentType("http://host/live/u/p/42.m3u8?token=x"))
        assertEquals("video/x-matroska", castContentType("http://host/series/u/p/9.MKV"))
        assertEquals("video/mp2t", castContentType("http://cdn.example.com/a.b/stream.ts"))
        assertEquals("video/mp4", castContentType("http://host/movie/u/p/7.mp4"))
        assertEquals("video/mp4", castContentType("http://host.example.com/u/p/42"))
    }
}
