package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class CatchupTest {

    private fun millis(iso: String) = Instant.parse(iso).toEpochMilli()

    private fun channel(url: String, days: Int = 3, type: String? = null, source: String? = null) =
        Channel(0, 1, "News", url, null, "News", null, null, null, null, days, type, source)

    private val start = millis("2026-11-30T20:00:00Z")
    private val stop = millis("2026-11-30T21:00:00Z")
    private val now = millis("2026-11-30T22:30:00Z")

    @Test
    fun xtreamArchiveIsInTheServersZoneAndWholeMinutes() {
        val url = catchupUrl(channel("http://h:8080/live/us%40r/p+w/123.ts", type = "xc"), start, stop, now, ZoneId.of("America/New_York"))
        assertEquals("http://h:8080/timeshift/us%40r/p+w/60/2026-11-30:15-00/123.ts", url)
        assertEquals(
            "http://h/timeshift/u/p/61/2026-11-30:20-00/9.ts",
            catchupUrl(channel("http://h/u/p/9"), start, stop + 30_000, now),
        )
    }

    @Test
    fun tellsTheKindFromTheUrlWhenThePlaylistDoesNot() {
        assertEquals("xc", catchupKind(channel("http://h/u/p/9")))
        assertEquals("xc", catchupKind(channel("http://h:80/live/u/p/9.m3u8")))
        assertEquals("shift", catchupKind(channel("http://h/hls/news/index.m3u8")))
        assertEquals("default", catchupKind(channel("http://h/hls/news/index.m3u8", source = "http://h/arc/{utc}")))
        assertNull(catchupKind(channel("http://h/hls/news/index.m3u8", type = "xc")))
    }

    @Test
    fun shiftAddsStartAndNow() {
        assertEquals(
            "http://h/ch/index.m3u8?token=1&utc=${start / 1000}&lutc=${now / 1000}",
            catchupUrl(channel("http://h/ch/index.m3u8?token=1", type = "shift"), start, stop, now),
        )
    }

    @Test
    fun templatesFillEveryPlaceholder() {
        val source = "http://h/arc/{Y}/{m}/{d}/{H}-{M}-{S}.ts?s=\${start}&e={utcend}&d={duration:60}&o={offset:60}" +
            "&n={lutc}&f={utc:Ymd-HMS}&x={catchup-id}"
        assertEquals(
            "http://h/arc/2026/11/30/20-00-00.ts?s=${start / 1000}&e=${stop / 1000}&d=60&o=150" +
                "&n=${now / 1000}&f=20261130-200000&x={catchup-id}",
            catchupUrl(channel("http://h/live/1.ts", source = source), start, stop, now),
        )
        assertEquals(
            "http://h/live/1.m3u8?utc=${start / 1000}&lutc=${now / 1000}",
            catchupUrl(channel("http://h/live/1.m3u8", type = "append", source = "?utc={utc}&lutc={lutc}"), start, stop, now),
        )
    }

    @Test
    fun flussonicArchivePaths() {
        assertEquals(
            "http://f/ch1/index-${start / 1000}-3600.m3u8?token=t",
            catchupUrl(channel("http://f/ch1/index.m3u8?token=t", type = "flussonic"), start, stop, now),
        )
        assertEquals(
            "http://f/ch1/timeshift_abs-${start / 1000}.ts",
            catchupUrl(channel("http://f/ch1/mpegts", type = "flussonic-ts"), start, stop, now),
        )
    }

    @Test
    fun archiveHoldsStartedProgrammesWithinItsDays() {
        val ch = channel("http://h/live/u/p/1.ts", days = 2)
        assertTrue(ch.archiveHolds(now - 60_000, now))
        assertTrue(ch.archiveHolds(now - 2 * DAY_MS + 60_000, now))
        assertFalse(ch.archiveHolds(now - 2 * DAY_MS - 60_000, now))
        assertFalse(ch.archiveHolds(now + 60_000, now))
        assertFalse(channel("http://h/live/u/p/1.ts", days = 0).archiveHolds(now - 60_000, now))
        assertNull(catchupUrl(channel("http://h/live/u/p/1.ts", days = 0), start, stop, now))
    }

    @Test
    fun loginComesFromXtreamUrls() {
        assertEquals(XtreamLogin("http://h:8080", "us@r", "p+w"), xtreamLogin("http://h:8080/live/us%40r/p+w/123.ts"))
        assertNull(xtreamLogin("http://h/hls/a/b/c/1.m3u8"))
    }
}
