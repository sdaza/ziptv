package com.sdaza.iptv.player

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * Video that gets a new decoder for a channel whose picture is another size than the last one's. Media3 keeps the
 * decoder and resizes it, which some leave decoding into the old size: on the emulator, a 4:3 channel after a 16:9 one
 * filled only the left of the picture, the last channel's frame still showing in the rest.
 */
@OptIn(UnstableApi::class)
internal class FreshDecoderVideoRenderer(
    context: Context,
    codecAdapterFactory: MediaCodecAdapter.Factory,
    mediaCodecSelector: MediaCodecSelector,
    allowedJoiningTimeMs: Long,
    enableDecoderFallback: Boolean,
    eventHandler: Handler?,
    eventListener: VideoRendererEventListener?,
) : MediaCodecVideoRenderer(
    context,
    codecAdapterFactory,
    mediaCodecSelector,
    allowedJoiningTimeMs,
    enableDecoderFallback,
    eventHandler,
    eventListener,
    DefaultRenderersFactory.MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY,
) {
    /** The next format is a new stream's first: another channel's, not this one's at another quality. */
    private var newStream = false

    override fun onStreamChanged(
        formats: Array<Format>,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId,
    ) {
        super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
        newStream = true
    }

    override fun onInputFormatChanged(formatHolder: FormatHolder): DecoderReuseEvaluation? =
        super.onInputFormatChanged(formatHolder).also { newStream = false }

    override fun canReuseCodec(codecInfo: MediaCodecInfo, oldFormat: Format, newFormat: Format): DecoderReuseEvaluation {
        val evaluation = super.canReuseCodec(codecInfo, oldFormat, newFormat)
        if (!replacesDecoder(newStream, evaluation.result, oldFormat, newFormat)) return evaluation
        return DecoderReuseEvaluation(
            codecInfo.name,
            oldFormat,
            newFormat,
            DecoderReuseEvaluation.REUSE_RESULT_NO,
            DecoderReuseEvaluation.DISCARD_REASON_APP_OVERRIDE,
        )
    }
}

/**
 * Whether the decoder for [old] is replaced for [new] though Media3 would keep it, as its [reuse] result says: for the
 * first format of a [newStream] with a picture of another size.
 */
@OptIn(UnstableApi::class)
internal fun replacesDecoder(newStream: Boolean, reuse: Int, old: Format, new: Format): Boolean =
    newStream && reuse != DecoderReuseEvaluation.REUSE_RESULT_NO && (old.width != new.width || old.height != new.height)
