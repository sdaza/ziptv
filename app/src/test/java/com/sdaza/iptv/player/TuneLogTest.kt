package com.sdaza.iptv.player

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(UnstableApi::class)
class TuneLogTest {
    private var now = 0L
    private val lines = mutableListOf<String>()
    private val tuneLog = TuneLog(clock = { now }, log = { lines += it })

    @Test
    fun aChannelChangeIsTimedFromTheRequest() {
        now = 1_000
        tuneLog.start(12)
        tuneLog.opened(tuneLog.session, at = 1_300)
        now = 1_800
        tuneLog.firstFrame()
        assertTrue(lines.isEmpty())
        now = 1_850
        tuneLog.audioPlaying()
        assertEquals(listOf("tune ch=12 opened=300ms frame=800ms audio=850ms"), lines)
    }

    @Test
    fun whatNeverCameIsLoggedAsNoneOnLeaving() {
        tuneLog.start(7)
        now = 900
        tuneLog.audioPlaying()
        now = 5_000
        tuneLog.leave()
        assertEquals(
            listOf("tune ch=7 opened=none frame=none audio=900ms", "leave ch=7 after=5000ms stalls=0 stalled=0ms dropped=0"),
            lines,
        )
    }

    @Test
    fun stallsCountOnceTheChannelHasPlayedButNotPauses() {
        tuneLog.start(5)
        tuneLog.state(Player.STATE_BUFFERING, playWhenReady = true)
        now = 1_000
        tuneLog.state(Player.STATE_READY, playWhenReady = true)
        now = 5_000
        tuneLog.state(Player.STATE_BUFFERING, playWhenReady = true)
        now = 6_500
        tuneLog.state(Player.STATE_READY, playWhenReady = true)
        // Paused, then started again from now.
        now = 7_000
        tuneLog.state(Player.STATE_BUFFERING, playWhenReady = false)
        now = 7_500
        tuneLog.state(Player.STATE_READY, playWhenReady = true)
        // The server dropped the stream, and it was reopened.
        now = 9_000
        tuneLog.state(Player.STATE_ENDED, playWhenReady = true)
        now = 9_400
        tuneLog.state(Player.STATE_BUFFERING, playWhenReady = true)
        now = 9_600
        tuneLog.state(Player.STATE_READY, playWhenReady = true)
        now = 20_000
        tuneLog.leave()
        assertEquals("leave ch=5 after=20000ms stalls=2 stalled=2100ms dropped=0", lines.last())
    }

    @Test
    fun aStallStillGoingCountsUntilTheChannelIsLeft() {
        tuneLog.start(3)
        tuneLog.state(Player.STATE_READY, playWhenReady = true)
        now = 2_000
        tuneLog.state(Player.STATE_BUFFERING, playWhenReady = true)
        now = 2_700
        tuneLog.start(4)
        assertEquals("leave ch=3 after=2700ms stalls=1 stalled=700ms dropped=0", lines.last())
    }

    @Test
    fun reportsAboutTheLastChannelDontCountForTheNext() {
        tuneLog.start(1)
        val first = tuneLog.session
        val counters = DecoderCounters()
        tuneLog.videoEnabled(counters)
        counters.droppedBufferCount = 4
        tuneLog.start(2)
        assertEquals("leave ch=1 after=0ms stalls=0 stalled=0ms dropped=4", lines.last())
        tuneLog.opened(first, at = 100)
        tuneLog.videoDisabled(counters)
        now = 300
        tuneLog.leave()
        assertEquals("tune ch=2 opened=none frame=none audio=none", lines[lines.size - 2])
        assertEquals("leave ch=2 after=300ms stalls=0 stalled=0ms dropped=0", lines.last())
    }

    @Test
    fun droppedFramesAddUpOverTheDecodersAChannelUsed() {
        tuneLog.start(9)
        val before = DecoderCounters()
        tuneLog.videoEnabled(before)
        before.droppedBufferCount = 2
        tuneLog.videoDisabled(before)
        val after = DecoderCounters()
        tuneLog.videoEnabled(after)
        after.droppedBufferCount = 5
        tuneLog.leave()
        assertEquals("leave ch=9 after=0ms stalls=0 stalled=0ms dropped=7", lines.last())
    }

    @Test
    fun onlyLiveChannelsAreTimed() {
        tuneLog.start(null)
        tuneLog.firstFrame()
        tuneLog.audioPlaying()
        tuneLog.failed("Playback failed")
        tuneLog.leave()
        assertTrue(lines.isEmpty())
    }

    @Test
    fun aFailureIsTimedFromTheRequest() {
        now = 10_000
        tuneLog.start(404)
        tuneLog.retry(1, 3)
        now = 10_450
        tuneLog.failed("Stream unavailable (HTTP 404)")
        assertEquals(
            listOf(
                "retry ch=404 attempt=1/3 at=0ms",
                "tune ch=404 opened=none frame=none audio=none",
                "error ch=404 at=450ms \"Stream unavailable (HTTP 404)\"",
            ),
            lines,
        )
    }

    @Test
    fun aReplacedOrStuckDecoderIsTimedFromTheRequest() {
        now = 2_000
        tuneLog.start(1009)
        now = 2_120
        tuneLog.newDecoder("640x360 to 480x360")
        now = 6_000
        tuneLog.stuck("no frame with 2500ms in: new decoder")
        assertEquals(
            listOf(
                "decoder ch=1009 at=120ms new: 640x360 to 480x360",
                "stuck ch=1009 at=4000ms no frame with 2500ms in: new decoder",
            ),
            lines,
        )
    }
}
