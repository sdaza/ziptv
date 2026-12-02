package com.sdaza.iptv.player

import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.CastState
import com.google.android.gms.cast.framework.CastStateListener
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import com.sdaza.iptv.data.DEFAULT_USER_AGENT
import java.util.Locale
import com.google.android.gms.cast.MediaMetadata as CastMetadata

data class Stream(
    val url: String,
    val userAgent: String? = null,
    val referrer: String? = null,
    val live: Boolean = true,
    /** The live channel's number, for the logs. */
    val number: Int? = null,
    /** The live channel as the app knows it across playlist refreshes, for what's remembered about it: not its URL. */
    val channelKey: String? = null,
)

/** An audio or subtitle track of the current stream. */
class TrackChoice internal constructor(
    val label: String,
    val language: String?,
    val selected: Boolean,
    val supported: Boolean,
    internal val group: TrackGroup,
    internal val index: Int,
)

@OptIn(UnstableApi::class)
class TvPlayer(
    private val context: Context,
    @Volatile private var passthrough: Boolean,
    private var growLiveBuffer: Boolean = false,
) {
    private val onTv =
        context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
    private val trackPicker = TrackPicker(context)
    // Less video in before starting than the defaults, for channels that start sooner; more after running dry, so a
    // stream that can't keep up doesn't stall again straight away.
    private val loadControl = LiveBufferControl(START_BUFFER_MS, RESTART_BUFFER_MS)

    val player: ExoPlayer = ExoPlayer.Builder(context, Renderers(context) { passthrough })
        .setTrackSelector(trackPicker)
        .setLoadControl(loadControl)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        // A TV's HDMI sound drops for a moment as it changes refresh rate, which would pause the video as unplugging
        // headphones does.
        .setHandleAudioBecomingNoisy(!onTv)
        .build()

    var buffering by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Which try at getting a stream back this is, as in "Reconnecting 1/3", until it plays again or gives up. */
    var reconnecting by mutableStateOf<String?>(null)
        private set
    /** The video surface shows this stream's picture, or the last one's while this one opens: not once stopped or failed. */
    var hasPicture by mutableStateOf(false)
        private set
    /** A stream is opening, or reopening: until its first frame, the picture is the one from before. */
    var tuning by mutableStateOf(false)
        private set
    var videoHeight by mutableIntStateOf(0)
        private set
    /** Width over height as shown, or 0 before the first frame. */
    var videoAspect by mutableFloatStateOf(0f)
        private set
    var playing by mutableStateOf(false)
        private set
    var ended by mutableStateOf(false)
        private set
    var audioTracks by mutableStateOf<List<TrackChoice>>(emptyList())
        private set
    var subtitleTracks by mutableStateOf<List<TrackChoice>>(emptyList())
        private set

    /** The Chromecast playing in this device's place, by name; null while it plays here. */
    var castDevice by mutableStateOf<String?>(null)
        private set
    val casting: Boolean get() = castDevice != null
    /** A Chromecast is around to play on. */
    var canCast by mutableStateOf(false)
        private set
    /** The app is on screen: a stream a Chromecast stops playing goes on here only then. */
    var onScreen = true
    /** The video's frame rate, once measured, for a TV to switch to; null while nothing plays here. */
    var frameRate by mutableStateOf<Float?>(null)
        private set

    var onEnded: (() -> Unit)? = null

    val streamUrl: String? get() = stream?.url
    val positionMs: Long
        get() = (remote?.approximateStreamPosition ?: player.currentPosition).coerceAtLeast(0)
    val durationMs: Long
        get() = (remote?.streamDuration ?: player.duration).takeIf { it != C.TIME_UNSET && it > 0 } ?: 0
    /** The stream can jump to a position; streams that can't start over from their beginning instead. */
    val seekable: Boolean
        get() = durationMs > 0 && if (casting) stream?.live == false else player.isCurrentMediaItemSeekable

    private var stream by mutableStateOf<Stream?>(null)
    private var playRequested by mutableStateOf(false)
    private val frameRateMeter = FrameRateMeter { frameRate = it }
    private val tuneLog = TuneLog()
    private var metadata = MediaMetadata.EMPTY
    private var userAgent = DEFAULT_USER_AGENT
    private var forceHls = false
    private var retries = 0
    private var retryPending = false
    private val handler = Handler(Looper.getMainLooper())
    private val retry = Runnable {
        retryPending = false
        val s = stream ?: return@Runnable
        if (s.live) prepare(s, 0) else player.prepare()
    }
    // Only a stream that keeps playing counts as recovered; one that plays for a moment and ends must not retry forever.
    private val resetRetries = Runnable { retries = 0 }
    private val firstFrameCheck = Runnable { checkFirstFrame() }
    /** A new decoder came for this stream already: one that shows nothing twice won't be helped by a third. */
    private var decoderReplaced = false
    /** The stream played since it last opened or jumped: buffering now is a stall, not its start. */
    private var playedSinceStart = false
    /** Stalls of each live channel this session, by [Stream.channelKey], for how much it buffers. */
    private val liveStalls = HashMap<String, Int>()

    private var castContext: CastContext? = null
    private var castSession: CastSession? = null
    private val remote: RemoteMediaClient? get() = castSession?.remoteMediaClient
    /** The stream sent to the Chromecast: only its end or failure there is this player's. */
    private var castStream: Stream? = null
    /** Where the Chromecast was as its session ended, for what it was playing to go on here from there. */
    private var handBackAt: Long? = null
    private val castState = CastStateListener { canCast = it != CastState.NO_DEVICES_AVAILABLE }
    private val remoteStatus = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() = updateFromRemote()
    }
    private val castSessions = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) = castOn(session)

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = castOn(session)

        override fun onSessionEnding(session: CastSession) {
            val client = session.remoteMediaClient ?: return
            // A stream stopped in the app stays stopped.
            handBackAt = client.approximateStreamPosition.takeIf { client.playerState != MediaStatus.PLAYER_STATE_IDLE }
        }

        override fun onSessionEnded(session: CastSession, error: Int) = castOff()

        override fun onSessionStarting(session: CastSession) = Unit

        override fun onSessionStartFailed(session: CastSession, error: Int) = Unit

        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit

        override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit

        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    private val extractors = DefaultExtractorsFactory()
        .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (casting) return
                buffering = playbackState == Player.STATE_BUFFERING || retryPending
                handler.removeCallbacks(resetRetries)
                when (playbackState) {
                    Player.STATE_READY -> {
                        error = null
                        reconnecting = null
                        playedSinceStart = true
                        handler.postDelayed(resetRetries, STABLE_MS)
                    }
                    Player.STATE_BUFFERING -> if (playedSinceStart) {
                        playedSinceStart = false
                        countStall()
                    }
                    Player.STATE_ENDED -> if (stream?.live == true) {
                        // Live HTTP streams "end" when the server drops the connection.
                        if (!scheduleRetry()) fail("The stream stopped. Try again in a moment.")
                    } else {
                        ended = true
                        onEnded?.invoke()
                    }
                    else -> Unit
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!casting) playing = isPlaying
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playRequested = playWhenReady
            }

            override fun onPlayerError(e: PlaybackException) {
                if (casting) return
                val s = stream
                when {
                    e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
                        player.seekToDefaultPosition()
                        player.prepare()
                    }
                    e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && !forceHls && s != null -> {
                        forceHls = true
                        prepare(s, if (s.live) 0 else player.currentPosition)
                    }
                    !scheduleRetry() -> {
                        buffering = false
                        fail(describe(e))
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoHeight = videoSize.height
                videoAspect = if (videoSize.height > 0) {
                    videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                } else {
                    0f
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                audioTracks = choices(tracks, C.TRACK_TYPE_AUDIO)
                subtitleTracks = choices(tracks, C.TRACK_TYPE_TEXT)
                logAudio(tracks)
                if (!tracks.isEmpty && !tracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) noPicture()
            }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                Log.i(TAG, "Audio decoder: $decoderName")
            }

            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                Log.i(TAG, "Video decoder: $decoderName (${initializationDurationMs} ms)")
            }

            override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
                tuneLog.state(state, player.playWhenReady)
            }

            override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                hasPicture = true
                tuning = false
                tuneLog.firstFrame()
            }

            override fun onVideoInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?,
            ) {
                val evaluation = decoderReuseEvaluation ?: return
                if (evaluation.discardReasons and DecoderReuseEvaluation.DISCARD_REASON_APP_OVERRIDE == 0) return
                val old = evaluation.oldFormat
                tuneLog.newDecoder("${old.width}x${old.height} to ${format.width}x${format.height}")
            }

            override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
                tuneLog.audioPlaying()
            }

            override fun onVideoEnabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
                tuneLog.videoEnabled(decoderCounters)
            }

            override fun onVideoDisabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
                tuneLog.videoDisabled(decoderCounters)
            }
        })
        Log.i(TAG, "Audio output: ${AudioCapabilities.getCapabilities(context, player.audioAttributes, null)}")
        player.setVideoFrameMetadataListener(frameRateMeter)
        // A TV is what gets cast to, not from. Without Google Play services there's no casting, and the task fails.
        if (!onTv) {
            runCatching { CastContext.getSharedInstance(context, ContextCompat.getMainExecutor(context)) }
                .getOrNull()
                ?.addOnSuccessListener(::castReady)
        }
    }

    /** Plays [stream], here or on the Chromecast; [metadata] is what it's shown as there and on the lock screen. */
    fun play(stream: Stream, defaultUserAgent: String, startPositionMs: Long = 0, metadata: MediaMetadata = this.metadata) {
        tuneLog.start(stream.number?.takeIf { stream.live && !casting })
        handler.removeCallbacks(retry)
        retryPending = false
        this.stream = stream
        this.metadata = metadata
        userAgent = defaultUserAgent
        forceHls = false
        retries = 0
        decoderReplaced = false
        error = null
        reconnecting = null
        ended = false
        videoHeight = 0
        videoAspect = 0f
        // The last stream's rate stands until this one's is measured: most channels share one, and the TV stays put.
        frameRateMeter.restart()
        // A track picked in one stream means nothing in the next; the remembered languages choose there.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().clearOverrides().build()
        if (casting) {
            // Here it waits, ready for when the casting ends.
            setSource(stream, startPositionMs)
            castLoad(stream, startPositionMs)
        } else {
            prepare(stream, startPositionMs)
        }
    }

    /** Languages picked in every stream that has them. */
    fun setTrackPreferences(audioLanguage: String?, subtitleLanguage: String?, subtitlesOff: Boolean) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(audioLanguage)
            .setPreferredTextLanguage(subtitleLanguage)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitlesOff)
            .build()
    }

    /** With passthrough on, Dolby and DTS go undecoded to the audio output, where it takes them. */
    fun setPassthrough(on: Boolean) {
        if (on == passthrough) return
        passthrough = on
        trackPicker.reselect()
    }

    /** With [on], a live channel that keeps stalling waits for more video before playing, for the session. */
    fun setLiveBufferGrowth(on: Boolean) {
        growLiveBuffer = on
        applyLiveBuffer()
    }

    fun selectAudio(choice: TrackChoice) {
        val params = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(choice.group, choice.index))
        choice.language?.let { params.setPreferredAudioLanguage(it) }
        player.trackSelectionParameters = params.build()
    }

    /** Shows [choice]'s subtitles, or none when it's null. */
    fun selectSubtitles(choice: TrackChoice?) {
        val params = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, choice == null)
        if (choice == null) {
            params.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            params.setOverrideForType(TrackSelectionOverride(choice.group, choice.index))
            choice.language?.let { params.setPreferredTextLanguage(it) }
        }
        player.trackSelectionParameters = params.build()
    }

    /** Restarts the current stream; live streams rejoin at the live edge, others continue where they stopped. */
    fun resume(playWhenReady: Boolean = true) {
        val s = stream ?: return
        handler.removeCallbacks(retry)
        retryPending = false
        retries = 0
        error = null
        reconnecting = null
        val client = remote
        when {
            client != null && playingThere(s) -> if (playWhenReady) client.play()
            client != null -> castLoad(s, if (s.live) 0 else positionMs.takeIf { it > 0 } ?: player.currentPosition)
            s.live -> {
                if (!tuneLog.active) tuneLog.start(s.number)
                prepare(s, 0)
            }
            else -> {
                player.prepare()
                player.playWhenReady = playWhenReady
            }
        }
    }

    fun togglePlayPause() {
        val client = remote
        when {
            client == null -> if (player.isPlaying) player.pause() else play()
            client.playerState == MediaStatus.PLAYER_STATE_IDLE -> play()
            else -> client.togglePlayback()
        }
    }

    fun pause() {
        val client = remote
        if (client != null) client.pause() else player.pause()
    }

    fun play() {
        val client = remote
        if (client != null) {
            val s = stream ?: return
            if (playingThere(s)) client.play() else castLoad(s, 0)
            return
        }
        if (ended) {
            player.seekTo(0)
            ended = false
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
    }

    /** A stream is loaded, playing or paused, rather than stopped or failed. */
    val loaded: Boolean get() = player.playbackState != Player.STATE_IDLE

    /** The stream doesn't play and isn't about to: it's paused, or failed with no retry to come. */
    val stalled: Boolean
        get() = if (casting) !playing && !buffering else error != null || !playRequested

    /** [url] is loaded, here or on the Chromecast: playing, paused or buffering rather than stopped or failed. */
    fun holds(url: String): Boolean {
        val s = stream ?: return false
        if (s.url != url || error != null) return false
        return if (remote != null) playingThere(s) else loaded
    }

    /** With the app out of sight there's nothing to show; skipping the video saves battery. */
    fun setVideoEnabled(enabled: Boolean) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
            .build()
    }

    /** What the media notification and lock screen show for the stream. */
    fun setMetadata(metadata: MediaMetadata) {
        if (metadata == this.metadata) return
        this.metadata = metadata
        val item = player.currentMediaItem ?: return
        player.replaceMediaItem(0, item.buildUpon().setMediaMetadata(metadata).build())
    }

    fun seekTo(positionMs: Long) {
        val duration = durationMs
        val target = if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0)
        // Buffering where the viewer jumped to isn't the stream stalling.
        playedSinceStart = false
        val client = remote
        if (client != null) client.seek(MediaSeekOptions.Builder().setPosition(target).build()) else player.seekTo(target)
        ended = false
    }

    fun seekBy(deltaMs: Long) = seekTo(positionMs + deltaMs)

    /** Stops playing, on the Chromecast too while casting. */
    fun stop() {
        tuneLog.leave()
        handler.removeCallbacks(retry)
        handler.removeCallbacks(resetRetries)
        handler.removeCallbacks(firstFrameCheck)
        retryPending = false
        reconnecting = null
        remote?.stop()
        castStream = null
        player.stop()
        buffering = false
        noVideoHere()
    }

    fun clear() {
        stop()
        player.clearMediaItems()
        stream = null
        error = null
        ended = false
        videoHeight = 0
        videoAspect = 0f
    }

    fun release() {
        handler.removeCallbacks(retry)
        handler.removeCallbacks(resetRetries)
        handler.removeCallbacks(firstFrameCheck)
        retryPending = false
        remote?.unregisterCallback(remoteStatus)
        castContext?.let {
            it.removeCastStateListener(castState)
            it.sessionManager.removeSessionManagerListener(castSessions, CastSession::class.java)
        }
        player.release()
    }

    /** Nothing shows here, stopped or on a Chromecast; what plays here next is measured afresh. */
    private fun noVideoHere() {
        frameRate = null
        frameRateMeter.restart()
        noPicture()
    }

    /** Whatever the video surface still holds isn't worth showing, even dimmed: it should look black. */
    private fun noPicture() {
        hasPicture = false
        tuning = false
    }

    private fun prepare(stream: Stream, startPositionMs: Long) {
        error = null
        buffering = true
        tuning = true
        playedSinceStart = false
        applyLiveBuffer()
        setSource(stream, startPositionMs)
        player.prepare()
        player.playWhenReady = true
        handler.removeCallbacks(firstFrameCheck)
        handler.postDelayed(firstFrameCheck, FIRST_FRAME_MS)
    }

    /**
     * Still no first frame, with seconds of video in and somewhere to show it: a decoder can take a stream and never
     * show it, as on the emulator with a TS channel after an MKV one. Stopping the player releases the decoder, and the
     * stream opens again with a new one.
     */
    private fun checkFirstFrame() {
        val s = stream ?: return
        if (casting || !tuning || error != null || retryPending || decoderReplaced) return
        val buffered = player.totalBufferedDuration
        val surface = player.surfaceSize
        if (buffered < STUCK_BUFFER_MS || surface.width <= 0 || !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) {
            handler.postDelayed(firstFrameCheck, FIRST_FRAME_RECHECK_MS)
            return
        }
        decoderReplaced = true
        tuneLog.stuck("no frame with ${buffered}ms in: new decoder")
        Log.w(TAG, "No first frame with $buffered ms buffered; starting over with a new decoder")
        val position = player.currentPosition
        player.stop()
        prepare(s, if (s.live) 0 else position)
    }

    /** The buffer the current stream waits for: deeper only for a live channel that stalled, with the setting on. */
    private fun applyLiveBuffer() {
        val s = stream
        val key = s?.channelKey?.takeIf { s.live }
        loadControl.bufferMs = key?.let { liveBufferMs(growLiveBuffer, liveStalls[it] ?: 0) }
    }

    private fun countStall() {
        val s = stream ?: return
        val key = s.channelKey?.takeIf { s.live && growLiveBuffer } ?: return
        val stalls = (liveStalls[key] ?: 0) + 1
        liveStalls[key] = stalls
        val before = loadControl.bufferMs
        applyLiveBuffer()
        val now = loadControl.bufferMs
        if (now != before) Log.i(TAG, "Channel ${s.number}: stalled $stalls times; now buffers $now ms before playing")
    }

    private fun setSource(stream: Stream, startPositionMs: Long) {
        val source = source(stream)
        if (stream.live) player.setMediaSource(source) else player.setMediaSource(source, startPositionMs)
    }

    private fun source(stream: Stream): MediaSource {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(stream.userAgent ?: userAgent)
            .setAllowCrossProtocolRedirects(true)
            // A live channel that doesn't answer is better retried soon; a movie's server may just be slow to seek.
            .setConnectTimeoutMs(if (stream.live) LIVE_CONNECT_TIMEOUT_MS else CONNECT_TIMEOUT_MS)
            .setReadTimeoutMs(if (stream.live) LIVE_READ_TIMEOUT_MS else READ_TIMEOUT_MS)
            .setTransferListener(openedListener(tuneLog.session))
        stream.referrer?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }

        val item = MediaItem.Builder()
            .setUri(stream.url)
            .setMediaMetadata(metadata)
            .apply { if (forceHls || looksLikeHls(stream.url)) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()
        return DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http), extractors)
            .setLoadErrorHandlingPolicy(QuickRetries())
            .createMediaSource(item)
    }

    /** Tells [tuneLog] when a stream opened for its [session] answers; it's called on the loading thread. */
    private fun openedListener(session: Int) = object : TransferListener {
        override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            val at = SystemClock.elapsedRealtime()
            handler.post { tuneLog.opened(session, at) }
        }

        override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

        override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) = Unit

        override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit
    }

    private fun castReady(cast: CastContext) {
        castContext = cast
        canCast = cast.castState != CastState.NO_DEVICES_AVAILABLE
        cast.addCastStateListener(castState)
        cast.sessionManager.addSessionManagerListener(castSessions, CastSession::class.java)
        cast.sessionManager.currentCastSession?.takeIf { it.isConnected }?.let(::castOn)
    }

    private fun castOn(session: CastSession) {
        val client = session.remoteMediaClient ?: return
        remote?.unregisterCallback(remoteStatus)
        castSession = session
        castDevice = session.castDevice?.friendlyName?.takeIf { it.isNotBlank() } ?: "Chromecast"
        handBackAt = null
        client.registerCallback(remoteStatus)
        handler.removeCallbacks(retry)
        handler.removeCallbacks(resetRetries)
        handler.removeCallbacks(firstFrameCheck)
        retryPending = false
        reconnecting = null
        val s = stream
        castStream = s?.takeIf(::playingThere)
        val wasPlaying = s != null && player.playbackState != Player.STATE_IDLE
        val position = player.currentPosition
        player.stop()
        noVideoHere()
        videoHeight = 0
        videoAspect = 0f
        audioTracks = emptyList()
        subtitleTracks = emptyList()
        // What plays here goes on there, unless it already is: a session the app comes back to.
        if (s != null && wasPlaying && !playingThere(s)) castLoad(s, if (s.live) 0 else position) else updateFromRemote()
    }

    private fun castOff() {
        remote?.unregisterCallback(remoteStatus)
        castSession = null
        castDevice = null
        castStream = null
        playing = false
        buffering = false
        error = null
        val s = stream
        val at = handBackAt
        handBackAt = null
        if (s == null || at == null) return
        if (!s.live) player.seekTo(at)
        if (onScreen) resume()
    }

    private fun playingThere(stream: Stream): Boolean {
        val client = remote ?: return false
        return client.playerState != MediaStatus.PLAYER_STATE_IDLE && client.mediaInfo?.contentId == castUrl(stream.url)
    }

    private fun castLoad(stream: Stream, startPositionMs: Long) {
        val client = remote ?: return
        val url = castUrl(stream.url)
        val details = CastMetadata(if (stream.live) CastMetadata.MEDIA_TYPE_GENERIC else CastMetadata.MEDIA_TYPE_MOVIE)
        metadata.title?.let { details.putString(CastMetadata.KEY_TITLE, it.toString()) }
        metadata.artist?.let { details.putString(CastMetadata.KEY_SUBTITLE, it.toString()) }
        metadata.artworkUri?.let { details.addImage(WebImage(it)) }
        val info = MediaInfo.Builder(url)
            .setStreamType(if (stream.live) MediaInfo.STREAM_TYPE_LIVE else MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(castContentType(url))
            .setMetadata(details)
            .build()
        val request = MediaLoadRequestData.Builder()
            .setMediaInfo(info)
            .setAutoplay(true)
            .setCurrentTime(if (stream.live) 0 else startPositionMs)
            .build()
        error = null
        ended = false
        buffering = true
        castStream = stream
        client.load(request).setResultCallback { result ->
            if (!result.status.isSuccess && casting && this.stream == stream) {
                buffering = false
                error = CAST_FAILED
            }
        }
    }

    private fun updateFromRemote() {
        val client = remote ?: return
        when (client.playerState) {
            MediaStatus.PLAYER_STATE_PLAYING -> {
                playing = true
                buffering = false
                error = null
            }
            MediaStatus.PLAYER_STATE_PAUSED -> {
                playing = false
                buffering = false
            }
            MediaStatus.PLAYER_STATE_BUFFERING, MediaStatus.PLAYER_STATE_LOADING -> buffering = true
            MediaStatus.PLAYER_STATE_IDLE -> {
                playing = false
                buffering = false
                when {
                    castStream == null || castStream != stream -> Unit
                    client.idleReason == MediaStatus.IDLE_REASON_ERROR -> error = CAST_FAILED
                    client.idleReason != MediaStatus.IDLE_REASON_FINISHED -> Unit
                    stream?.live == true -> error = "The stream stopped. Try again in a moment."
                    !ended -> {
                        ended = true
                        onEnded?.invoke()
                    }
                }
            }
        }
    }

    private fun scheduleRetry(): Boolean {
        if (stream == null || retries >= RETRY_DELAYS_MS.size) return false
        retries++
        retryPending = true
        buffering = true
        tuning = true
        reconnecting = "Reconnecting $retries/${RETRY_DELAYS_MS.size}"
        tuneLog.retry(retries, RETRY_DELAYS_MS.size)
        handler.removeCallbacks(retry)
        handler.postDelayed(retry, RETRY_DELAYS_MS[retries - 1])
        return true
    }

    private fun fail(message: String) {
        error = message
        reconnecting = null
        noPicture()
        tuneLog.failed(message)
    }

    /** Tracks of [type] the way the viewer tells them apart; ones that would read the same are listed once. */
    private fun choices(tracks: Tracks, type: Int): List<TrackChoice> {
        val all = ArrayList<TrackChoice>()
        for (group in tracks.groups) {
            if (group.type != type) continue
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                all += TrackChoice(
                    label = trackLabel(format, type, all.size + 1),
                    language = format.language?.takeUnless { it.isBlank() || it == C.LANGUAGE_UNDETERMINED },
                    selected = group.isTrackSelected(i),
                    supported = group.isTrackSupported(i),
                    group = group.mediaTrackGroup,
                    index = i,
                )
            }
        }
        return all.groupBy { it.label }.map { (_, same) -> same.firstOrNull { it.selected } ?: same.first() }
    }

    /** For `adb logcat -s TvPlayer` when a channel is silent: its sound tracks, and whether they play here. */
    private fun logAudio(tracks: Tracks) {
        val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (audio.isEmpty() && tracks.groups.any { it.type == C.TRACK_TYPE_VIDEO }) Log.i(TAG, "Audio track: none")
        for (group in audio) {
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                Log.i(
                    TAG,
                    "Audio track: ${format.sampleMimeType} ${format.channelCount}ch ${format.sampleRate}Hz " +
                        "supported=${group.isTrackSupported(i)} selected=${group.isTrackSelected(i)}",
                )
            }
        }
    }

    private fun trackLabel(format: Format, type: Int, number: Int): String {
        val language = languageName(format.language)
        val name = format.label?.trim()?.takeIf { it.isNotEmpty() }
        val title = when {
            name == null -> language ?: "Track $number"
            language == null || name.contains(language, ignoreCase = true) -> name
            else -> "$language · $name"
        }
        val details = if (type == C.TRACK_TYPE_AUDIO) {
            listOfNotNull(channelLayout(format.channelCount), audioCodec(format.sampleMimeType))
        } else {
            listOfNotNull(
                "Forced".takeIf { format.selectionFlags and C.SELECTION_FLAG_FORCED != 0 },
                "CC".takeIf { format.sampleMimeType == MimeTypes.APPLICATION_CEA608 || format.sampleMimeType == MimeTypes.APPLICATION_CEA708 },
            )
        }
        return (listOf(title) + details).joinToString(" · ")
    }

    private fun languageName(code: String?): String? {
        if (code.isNullOrBlank() || code == C.LANGUAGE_UNDETERMINED) return null
        val name = Locale.forLanguageTag(code).getDisplayName(Locale.getDefault())
        return if (name.isBlank() || name.equals(code, ignoreCase = true)) code else name.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

    private fun channelLayout(channels: Int): String? = when (channels) {
        Format.NO_VALUE, 0 -> null
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "$channels channels"
    }

    private fun audioCodec(mime: String?): String? = when (mime) {
        MimeTypes.AUDIO_AC3 -> "Dolby Digital"
        MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Digital Plus"
        MimeTypes.AUDIO_AC4 -> "Dolby AC-4"
        MimeTypes.AUDIO_TRUEHD -> "Dolby TrueHD"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_MPEG -> "MP3"
        MimeTypes.AUDIO_MPEG_L2 -> "MP2"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        else -> null
    }

    private fun looksLikeHls(url: String): Boolean {
        val path = url.substringBefore('?').lowercase()
        return path.endsWith(".m3u8") || path.endsWith(".m3u") || "m3u8" in url.lowercase()
    }

    private fun describe(e: PlaybackException): String {
        val http = generateSequence(e.cause) { it.cause }
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()
        return when {
            http != null -> "Stream unavailable (HTTP ${http.responseCode})"
            e.errorCode in 2000..2999 -> "Can't reach this stream. Check your connection."
            e.errorCode in 3000..3999 -> "This stream format isn't supported."
            e.errorCode in 4000..4999 -> "This device can't decode this stream."
            else -> "Playback failed (${e.errorCodeName})"
        }
    }

    private companion object {
        const val TAG = "TvPlayer"
        const val CAST_FAILED = "The Chromecast couldn't play this stream"
        /** How long the player waits before each try at getting a stream back. */
        val RETRY_DELAYS_MS = longArrayOf(500, 1_500, 3_000)
        const val STABLE_MS = 10_000L
        const val LIVE_CONNECT_TIMEOUT_MS = 8_000
        const val LIVE_READ_TIMEOUT_MS = 10_000
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 20_000
        const val START_BUFFER_MS = 1_000
        const val RESTART_BUFFER_MS = 2_500
        const val FIRST_FRAME_MS = 4_000L
        const val FIRST_FRAME_RECHECK_MS = 1_000L
        /** Twice what playback starts with: by then a working decoder has shown a frame. */
        const val STUCK_BUFFER_MS = 2 * START_BUFFER_MS
    }
}
