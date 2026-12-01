package com.sdaza.iptv.player

import android.media.MediaFormat
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Film, PAL and NTSC frame rates and their doubles. */
private val STANDARD_RATES = floatArrayOf(
    24_000f / 1_001, 24f, 25f, 30_000f / 1_001, 30f, 48f, 50f, 60_000f / 1_001, 60f, 100f, 120_000f / 1_001, 120f,
)

/** [fps] as the standard rate it's within a measuring error of. */
internal fun standardFrameRate(fps: Float): Float {
    val nearest = STANDARD_RATES.minBy { abs(it - fps) }
    return if (abs(nearest - fps) < nearest * 0.002f) nearest else fps
}

/** The frame rate from the gaps between frames, in microseconds: their median, which frames dropped don't move. */
internal fun frameRateOf(gapsUs: LongArray): Float = standardFrameRate(1_000_000f / gapsUs.sorted()[gapsUs.size / 2])

/** A frame or refresh rate the way TVs write it: 50, 59.94, 23.976. */
fun rateLabel(rate: Float): String = String.format(Locale.ROOT, "%.3f", rate).trimEnd('0').trimEnd('.')

/**
 * Of a TV's [refreshRates], the one that shows [fps] video smoothest: a whole multiple of it, so that every frame stays
 * on screen as long. Film keeps its own rate, 25 and 30 frames a second go to 50 and 60 Hz. The TV's [current] rate
 * stays when it's nearly one, as changing rate blanks the screen. Null when none is.
 */
fun refreshRateFor(fps: Float, refreshRates: List<Float>, current: Float? = null): Float? {
    if (current != null && isMultiple(current, fps, NEARLY)) return current
    val ideal = if (fps < 40f && abs(fps - 24f) > 0.5f) fps * 2 else fps
    return refreshRates.filter { isMultiple(it, fps, EXACTLY) }.minByOrNull { abs(it - ideal) }
}

private fun isMultiple(rate: Float, fps: Float, tolerance: Float): Boolean {
    val ratio = rate / fps
    val whole = ratio.roundToInt()
    return whole >= 1 && abs(ratio - whole) < whole * tolerance
}

// 59.94 isn't 60: off by a frame every 17 seconds, which shows as a hitch...
private const val EXACTLY = 0.0005f

// ...but a smaller one than the TV going dark for a few seconds to change from one to the other.
private const val NEARLY = 0.002f

/** Measures each stream's frame rate once, from its first frames; live streams don't say what it is. */
@OptIn(UnstableApi::class)
internal class FrameRateMeter(private val onMeasured: (Float) -> Unit) : VideoFrameMetadataListener {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var generation = 0
    // The rest is the playback thread's, which shows the frames.
    private var measured = -1
    private var counting = -1
    private val gaps = LongArray(SAMPLES)
    private var count = 0
    private var lastUs = 0L

    /** Measures again, from the next frames shown. */
    fun restart() {
        generation++
    }

    override fun onVideoFrameAboutToBeRendered(
        presentationTimeUs: Long,
        releaseTimeNs: Long,
        format: Format,
        mediaFormat: MediaFormat?,
    ) {
        val current = generation
        if (measured == current) return
        if (format.frameRate > 0) return report(current, standardFrameRate(format.frameRate))
        if (counting != current) {
            counting = current
            count = 0
        } else {
            val gap = presentationTimeUs - lastUs
            if (gap in 1..MAX_GAP_US) gaps[count++] = gap
        }
        lastUs = presentationTimeUs
        if (count == SAMPLES) report(current, frameRateOf(gaps))
    }

    private fun report(generation: Int, fps: Float) {
        measured = generation
        main.post { if (generation == this.generation) onMeasured(fps) }
    }

    private companion object {
        const val SAMPLES = 30
        /** Longer is a jump in the stream: the slowest video shows a frame every 42 ms. */
        const val MAX_GAP_US = 100_000L
    }
}
