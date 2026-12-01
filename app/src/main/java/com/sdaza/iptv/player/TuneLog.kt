package com.sdaza.iptv.player

import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters

/**
 * Times channel changes for `adb logcat -s IptvPerf`: how long a channel took to open its stream, show its first frame
 * and play its sound, and on leaving it how often and how long it stalled and the frames it dropped. Channels go by
 * number only: stream URLs hold the login.
 */
@OptIn(UnstableApi::class)
internal class TuneLog(
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val log: (String) -> Unit = { Log.i(TAG, it) },
) {
    /** Goes up with every channel, for what a stream's loading thread reports to be put down to the right one. */
    var session = 0
        private set
    private var channel: Int? = null
    private var startedAt = 0L
    private var openedAt: Long? = null
    private var frameAt: Long? = null
    private var audioAt: Long? = null
    private var timesLogged = false
    private var played = false
    private var stalledSince: Long? = null
    private var stalls = 0
    private var stalledMs = 0L
    private var droppedEarlier = 0
    private var videoCounters: DecoderCounters? = null

    /** A live channel is being timed. */
    val active: Boolean get() = channel != null

    /** The live channel numbered [channel] was asked for; null for anything else, which isn't timed. */
    fun start(channel: Int?) {
        leave()
        session++
        this.channel = channel
        startedAt = clock()
        openedAt = null
        frameAt = null
        audioAt = null
        timesLogged = false
        played = false
        stalledSince = null
        stalls = 0
        stalledMs = 0
        droppedEarlier = 0
        videoCounters = null
    }

    /** A stream opened for [session] answered, [at] on [clock]. */
    fun opened(session: Int, at: Long) {
        if (session != this.session || channel == null || openedAt != null) return
        openedAt = at
    }

    fun firstFrame() {
        if (channel == null || frameAt != null) return
        frameAt = clock()
        if (audioAt != null) logTimes()
    }

    fun audioPlaying() {
        if (channel == null || audioAt != null) return
        audioAt = clock()
        if (frameAt != null) logTimes()
    }

    /** Leaving [Player.STATE_READY] once it has played is a stall, unless it was paused. */
    fun state(state: Int, playWhenReady: Boolean) {
        if (channel == null) return
        if (state == Player.STATE_READY) {
            played = true
            endStall()
        } else if (played && playWhenReady && stalledSince == null) {
            stalls++
            stalledSince = clock()
        }
    }

    fun videoEnabled(counters: DecoderCounters) {
        if (channel != null) videoCounters = counters
    }

    fun videoDisabled(counters: DecoderCounters) {
        if (counters !== videoCounters) return
        droppedEarlier += counters.droppedBufferCount
        videoCounters = null
    }

    fun retry(attempt: Int, of: Int) {
        val number = channel ?: return
        log("retry ch=$number attempt=$attempt/$of at=${elapsed()}ms")
    }

    /** The viewer was told the channel failed, with [message]. */
    fun failed(message: String) {
        val number = channel ?: return
        endStall()
        played = false
        logTimes()
        log("error ch=$number at=${elapsed()}ms \"$message\"")
    }

    /** No first frame came, so the player was rebuilt; what it says is logged. */
    fun stuck(detail: String) {
        val number = channel ?: return
        log("stuck ch=$number at=${elapsed()}ms $detail")
    }

    /** The video decoder was replaced rather than kept for the channel; [detail] says what for. */
    fun newDecoder(detail: String) {
        val number = channel ?: return
        log("decoder ch=$number at=${elapsed()}ms new: $detail")
    }

    /** The channel is left: stopped, or another one asked for. */
    fun leave() {
        val number = channel ?: return
        endStall()
        logTimes()
        val dropped = droppedEarlier + (videoCounters?.let { it.ensureUpdated(); it.droppedBufferCount } ?: 0)
        log("leave ch=$number after=${elapsed()}ms stalls=$stalls stalled=${stalledMs}ms dropped=$dropped")
        channel = null
        videoCounters = null
    }

    private fun endStall() {
        val since = stalledSince ?: return
        stalledMs += clock() - since
        stalledSince = null
    }

    private fun logTimes() {
        val number = channel ?: return
        if (timesLogged) return
        timesLogged = true
        log("tune ch=$number opened=${ms(openedAt)} frame=${ms(frameAt)} audio=${ms(audioAt)}")
    }

    private fun ms(at: Long?): String = at?.let { "${it - startedAt}ms" } ?: "none"

    private fun elapsed(): Long = clock() - startedAt

    private companion object {
        const val TAG = "IptvPerf"
    }
}
