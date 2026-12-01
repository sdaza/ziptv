package com.sdaza.iptv.player

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * Sound in [mimeType] may go to the audio output as it is: decoded sound always, and with [passthrough] on Dolby and DTS
 * too, for an AV receiver or soundbar to decode. Otherwise it's decoded here, as a TV's own speakers may take neither.
 */
internal fun outputTakes(mimeType: String?, passthrough: Boolean): Boolean = passthrough || mimeType == MimeTypes.AUDIO_RAW

/**
 * The device's own decoders, then FFmpeg's for the sound they can't decode: many TV boxes, the Shield among them, have
 * no Dolby or DTS decoder. Sound goes out undecoded only while [passthrough] is on. Video gets a new decoder for a
 * picture of another size.
 */
@OptIn(UnstableApi::class)
internal class Renderers(context: Context, private val passthrough: () -> Boolean) : DefaultRenderersFactory(context) {
    init {
        setEnableDecoderFallback(true)
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink? = super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)
        ?.let { PassthroughGate(it, passthrough) }

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        super.buildAudioRenderers(
            context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, out,
        )
        // In Media3 1.5 an audio renderer takes over its sink's listener, so FFmpeg's can't share the platform one's.
        out += FfmpegAudioRenderer(eventHandler, eventListener, DefaultAudioSink.Builder(context).build())
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out,
        )
        val platform = out.indexOfFirst { it is MediaCodecVideoRenderer }
        if (platform < 0) return
        out[platform] = FreshDecoderVideoRenderer(
            context,
            codecAdapterFactory,
            mediaCodecSelector,
            allowedVideoJoiningTimeMs,
            enableDecoderFallback,
            eventHandler,
            eventListener,
        )
    }
}

/** An audio output that takes only what [outputTakes] allows; the decoders get the rest. */
@OptIn(UnstableApi::class)
internal class PassthroughGate(sink: AudioSink, private val passthrough: () -> Boolean) : ForwardingAudioSink(sink) {
    override fun supportsFormat(format: Format): Boolean = getFormatSupport(format) != AudioSink.SINK_FORMAT_UNSUPPORTED

    override fun getFormatSupport(format: Format): Int =
        if (outputTakes(format.sampleMimeType, passthrough())) super.getFormatSupport(format) else AudioSink.SINK_FORMAT_UNSUPPORTED
}

/**
 * Picks the tracks again on [reselect]. Media3 does so by itself as the stream or the viewer's choices change, but not as
 * passthrough does, which changes which renderer can play a track.
 */
@OptIn(UnstableApi::class)
internal class TrackPicker(context: Context) : DefaultTrackSelector(context) {
    fun reselect() = invalidate()
}
