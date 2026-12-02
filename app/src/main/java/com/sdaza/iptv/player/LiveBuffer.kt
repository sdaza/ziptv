package com.sdaza.iptv.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.upstream.DefaultAllocator
import kotlin.math.min

/**
 * How much video a live channel waits for before it plays, after [rebuffers] stalls once it was playing; null for the
 * player's usual short buffer. Only with [enabled], and only past one stall: a single dropout is no reason to make the
 * channel slower to start.
 */
internal fun liveBufferMs(enabled: Boolean, rebuffers: Int): Int? = when {
    !enabled || rebuffers <= 1 -> null
    rebuffers == 2 -> MEDIUM_LIVE_BUFFER_MS
    else -> MAX_LIVE_BUFFER_MS
}

internal const val MEDIUM_LIVE_BUFFER_MS = 8_000
internal const val MAX_LIVE_BUFFER_MS = 15_000

/**
 * [DefaultLoadControl] that, with [bufferMs] set, also waits for that much video before playing, at the start and after
 * a stall. Unset, it's [DefaultLoadControl] as built.
 */
@OptIn(UnstableApi::class)
internal class LiveBufferControl(
    startBufferMs: Int,
    restartBufferMs: Int,
) : DefaultLoadControl(
    DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    DEFAULT_MIN_BUFFER_MS,
    DEFAULT_MAX_BUFFER_MS,
    startBufferMs,
    restartBufferMs,
    DEFAULT_TARGET_BUFFER_BYTES,
    DEFAULT_PRIORITIZE_TIME_OVER_SIZE_THRESHOLDS,
    DEFAULT_BACK_BUFFER_DURATION_MS,
    DEFAULT_RETAIN_BACK_BUFFER_FROM_KEYFRAME,
) {
    /** Set on the main thread, read on the player's. */
    @Volatile
    var bufferMs: Int? = null

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean {
        if (!super.shouldStartPlayback(parameters)) return false
        val wanted = bufferMs ?: return true
        var wantedUs = Util.msToUs(wanted.toLong())
        // As the default does: a stream that keeps close to its live edge never has more than half its offset in.
        if (parameters.targetLiveOffsetUs != C.TIME_UNSET) wantedUs = min(wantedUs, parameters.targetLiveOffsetUs / 2)
        val speed = parameters.playbackSpeed
        return Util.getPlayoutDurationForMediaDuration(parameters.bufferedDurationUs, speed) >= wantedUs
    }
}
