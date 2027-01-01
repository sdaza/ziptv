package com.sdaza.iptv.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat
import java.io.File
import java.io.InputStream
import java.net.ServerSocket
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread

data class PlayRequest(
    val url: String,
    val userAgent: String,
    val referrer: String? = null,
    val title: String,
    val live: Boolean = true,
    val seekMs: Long = 0,
    val durationMs: Long = 0,
    val watchKey: String? = null,
    val categoryKey: String? = null,
    val artwork: String? = null,
    val seriesId: String? = null,
    val seriesName: String? = null,
    /** How much video VLC keeps ahead, in milliseconds; more rides out a stalling stream. */
    val cachingMs: Int = 1_500,
)

data class PlaybackStatus(
    val title: String? = null,
    val paused: Boolean = false,
    val live: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val backend: String = "",
)

/**
 * Plays a stream into [frame]. VLC draws into memory when it is installed. Otherwise ffmpeg,
 * if it is on the Mac, decodes one connection into video frames and PCM audio.
 */
class PlayerEngine(
    private val onStatus: (PlaybackStatus) -> Unit,
) {
    val frame = AtomicReference<ImageBitmap?>(null)
    /** Counts frames as they arrive, so the screen redraws only when there's a new one. */
    val frameCount = java.util.concurrent.atomic.AtomicLong()

    @Volatile var volume: Float = 1f

    private val backend: Backend = when {
        vlcLib() != null && nativeVlc() -> Backend.Vlc
        findTool("ffmpeg") != null -> Backend.Ffmpeg
        else -> Backend.None
    }

    val backendName: String = when (backend) {
        Backend.Vlc -> "VLC"
        Backend.Ffmpeg -> "ffmpeg"
        Backend.None -> ""
    }

    private var status = PlaybackStatus(backend = backendName)
    private var request: PlayRequest? = null
    private var generation = 0
    private var ffmpeg: Process? = null
    private val audioPump = AtomicReference<AudioPump?>(null)
    private var vlcFactory: MediaPlayerFactory? = null
    private var vlc: EmbeddedMediaPlayer? = null
    private var pausedAt = 0L
    private var pausedAccum = 0L
    private var startedAt = 0L

    fun play(next: PlayRequest) {
        stopPlayback()
        request = next
        frame.set(null)
        startedAt = System.nanoTime()
        pausedAccum = 0
        pausedAt = 0
        val gen = generation
        update(
            PlaybackStatus(
                title = next.title,
                live = next.live,
                busy = true,
                positionMs = next.seekMs,
                durationMs = next.durationMs,
                backend = backendName,
            ),
        )
        when (backend) {
            Backend.None -> update(status.copy(busy = false, error = missingPlayerMessage()))
            Backend.Vlc -> startVlc(gen, next)
            Backend.Ffmpeg -> thread(name = "ffmpeg-play", isDaemon = true) { runFfmpeg(gen, next, withAudio = true) }
        }
    }

    fun pause() {
        val req = request ?: return
        if (status.paused || status.error != null) return
        pausedAt = System.nanoTime()
        when (backend) {
            Backend.Vlc -> if (!status.paused) vlc?.controls()?.pause()
            Backend.Ffmpeg -> signalFfmpeg("STOP")
            Backend.None -> return
        }
        update(status.copy(paused = true, positionMs = positionNow()))
    }

    fun resume() {
        val req = request ?: return
        if (!status.paused) return
        if (pausedAt != 0L) pausedAccum += System.nanoTime() - pausedAt
        pausedAt = 0
        when (backend) {
            Backend.Vlc -> if (status.paused) vlc?.controls()?.pause()
            Backend.Ffmpeg -> signalFfmpeg("CONT")
            Backend.None -> return
        }
        update(status.copy(paused = false))
    }

    fun togglePause() {
        if (status.paused) resume() else pause()
    }

    fun setVolume(percent: Int) {
        volume = (percent / 100f).coerceIn(0f, 1.5f)
        vlc?.audio()?.setVolume(percent.coerceIn(0, 150))
    }

    fun seek(ms: Long) {
        val req = request ?: return
        if (req.live) return
        val at = ms.coerceAtLeast(0)
        when (backend) {
            Backend.Vlc -> {
                val player = vlc ?: return
                player.controls().setTime(at)
                update(status.copy(positionMs = at))
            }
            Backend.Ffmpeg -> play(req.copy(seekMs = at))
            Backend.None -> Unit
        }
    }

    fun positionNow(): Long {
        val req = request ?: return 0
        if (backend == Backend.Vlc) return vlc?.status()?.time()?.coerceAtLeast(0) ?: status.positionMs
        return position(req)
    }

    fun stop() {
        stopPlayback()
        request = null
        frame.set(null)
        update(PlaybackStatus(backend = backendName))
    }

    fun shutdown() {
        stop()
        vlc?.release()
        vlc = null
        vlcFactory?.release()
        vlcFactory = null
    }

    private fun position(req: PlayRequest): Long {
        val running = if (pausedAt != 0L) pausedAt else System.nanoTime()
        return req.seekMs + (running - startedAt - pausedAccum).coerceAtLeast(0) / 1_000_000
    }

    private fun stopPlayback() {
        generation++
        signalFfmpeg("CONT")
        ffmpeg?.destroyForcibly()
        ffmpeg = null
        audioPump.getAndSet(null)?.close()
        vlc?.controls()?.stop()
    }

    private fun update(next: PlaybackStatus) {
        status = next
        onStatus(next)
    }

    private fun startVlc(gen: Int, req: PlayRequest) {
        try {
            val player = mediaPlayer()
            val options = mutableListOf(":http-user-agent=${req.userAgent}", ":network-caching=${req.cachingMs}")
            if (!req.referrer.isNullOrBlank()) options += ":http-referrer=${req.referrer}"
            if (req.seekMs > 0) options += ":start-time=${req.seekMs / 1000.0}"
            player.media().play(req.url, *options.toTypedArray())
            if (gen != generation) player.controls().stop()
        } catch (e: Throwable) {
            if (gen == generation) update(status.copy(busy = false, error = e.message ?: "VLC couldn't play that."))
        }
    }

    private fun mediaPlayer(): EmbeddedMediaPlayer {
        vlc?.let { return it }
        val factory = MediaPlayerFactory("--no-video-title-show", "--quiet")
        vlcFactory = factory
        val player = factory.mediaPlayers().newEmbeddedMediaPlayer()
        val surface = factory.videoSurfaces().newVideoSurface(VlcFormat(), VlcRender(), true)
        player.videoSurface().set(surface)
        player.audio().setVolume((volume * 100).toInt().coerceIn(0, 150))
        vlc = player
        return player
    }

    private inner class VlcFormat : BufferFormatCallback {
        override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat = RV32BufferFormat(sourceWidth, sourceHeight)
        override fun newFormatSize(bufferWidth: Int, bufferHeight: Int, displayWidth: Int, displayHeight: Int) = Unit
        override fun allocatedBuffers(buffers: Array<java.nio.ByteBuffer>) = Unit
    }

    private inner class VlcRender : RenderCallback {
        override fun lock(mediaPlayer: MediaPlayer) = Unit
        override fun unlock(mediaPlayer: MediaPlayer) = Unit
        // One reused array: Skia copies it into the image, so nothing big is allocated per frame.
        private var scratch = ByteArray(0)

        override fun display(mediaPlayer: MediaPlayer, buffers: Array<java.nio.ByteBuffer>, format: BufferFormat, displayWidth: Int, displayHeight: Int) {
            val size = format.width * format.height * 4
            if (scratch.size != size) scratch = ByteArray(size)
            val image = rv32Image(buffers[0], format.width, format.height, scratch) ?: return
            frame.set(image)
            frameCount.incrementAndGet()
            if (status.busy) update(status.copy(busy = false))
        }
    }

    private fun runFfmpeg(gen: Int, req: PlayRequest, withAudio: Boolean) {
        val ffmpeg = findTool("ffmpeg")
        if (ffmpeg == null) {
            if (gen == generation) update(status.copy(busy = false, error = missingPlayerMessage()))
            return
        }
        var audio: AudioPump? = null
        try {
            audio = if (withAudio) AudioPump(volumeProvider = { volume }) else null
            audioPump.set(audio)
            // Listening starts before ffmpeg so its audio connection is accepted immediately.
            audio?.listen()
            val command = ffmpegCommand(ffmpeg, req, audio?.port, VIDEO_W, VIDEO_H)
            val process = ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.PIPE)
                .redirectError(ProcessBuilder.Redirect.PIPE)
                .start()
            if (gen != generation) {
                process.destroyForcibly()
                audio?.close()
                return
            }
            this.ffmpeg = process
            val errors = StringBuilder()
            val errThread = thread(name = "ffmpeg-err", isDaemon = true) {
                errors.append(process.errorStream.reader().readText().take(4_000))
            }
            // A live stream arrives in bursts. Frames wait in a short queue and are shown one by one at the
            // stream's pace, timed by the sound card when there's sound, so video plays as smoothly as audio.
            val size = VIDEO_W * VIDEO_H * 4
            val free = java.util.concurrent.ArrayBlockingQueue<ByteArray>(FRAME_QUEUE)
            val ready = java.util.concurrent.ArrayBlockingQueue<ByteArray>(FRAME_QUEUE)
            val shown = java.util.concurrent.atomic.AtomicLong() // frames shown or skipped: the video clock
            val reading = java.util.concurrent.atomic.AtomicBoolean(true)
            val startNanos = java.util.concurrent.atomic.AtomicLong()
            val presenter = thread(name = "ffmpeg-present", isDaemon = true) {
                // Wall time until the sound starts, then the sound's clock, shifted so the switch doesn't jump.
                var audioOffset: Double? = null
                while (reading.get() && gen == generation) {
                    val started = startNanos.get()
                    if (started == 0L) {
                        Thread.sleep(4)
                        continue
                    }
                    val wall = (System.nanoTime() - started) / 1e9
                    val sound = audio?.clockSeconds()
                    val clock = if (sound == null) wall else sound + (audioOffset ?: (wall - sound).also { audioOffset = it })
                    var latest: ByteArray? = null
                    while (ready.isNotEmpty() && shown.get() / OUTPUT_FPS <= clock + 0.02) {
                        val next = ready.poll() ?: break
                        latest?.let { free.offer(it) }
                        latest = next
                        shown.incrementAndGet()
                    }
                    if (latest != null) {
                        frame.set(bgraImage(latest, VIDEO_W, VIDEO_H))
                        free.offer(latest)
                        if (status.busy) update(status.copy(busy = false, error = null))
                    }
                    Thread.sleep(4)
                }
            }
            val video = process.inputStream
            while (gen == generation) {
                // When the queue is full the oldest frame is skipped, so ffmpeg (and the sound) never waits on video.
                val buffer = free.poll() ?: (if (ready.remainingCapacity() == 0) ready.poll()?.also { shown.incrementAndGet() } else null)
                    ?: ByteArray(size)
                if (!readFully(video, buffer)) break
                startNanos.compareAndSet(0L, System.nanoTime())
                ready.offer(buffer)
            }
            reading.set(false)
            runCatching { presenter.join(500) }
            val code = runCatching { process.waitFor() }.getOrDefault(-1)
            runCatching { errThread.join(1_000) }
            audio?.close()
            if (gen == generation && frame.get() == null) {
                val message = errors.toString().trim()
                val noAudio = withAudio && (
                    message.contains("does not contain any stream", ignoreCase = true) ||
                        message.contains("matches no streams", ignoreCase = true) ||
                        message.contains("Nothing was written", ignoreCase = true)
                    )
                if (noAudio) {
                    runFfmpeg(gen, req, withAudio = false)
                    return
                }
                update(
                    status.copy(
                        busy = false,
                        error = message.lineSequence().lastOrNull { it.isNotBlank() }
                            ?: "Playback stopped${if (code == 0) "" else " ($code)"}.",
                    ),
                )
            }
        } catch (e: Exception) {
            audio?.close()
            if (gen == generation) update(status.copy(busy = false, error = e.message ?: "Playback failed."))
        }
    }

    private fun signalFfmpeg(signal: String) {
        val pid = ffmpeg?.pid() ?: return
        runCatching { ProcessBuilder("/bin/kill", "-$signal", pid.toString()).start() }
    }

    private enum class Backend { Vlc, Ffmpeg, None }

    private class AudioPump(private val volumeProvider: () -> Float) {
        private val server = ServerSocket(0)
        val port: Int = server.localPort
        private var client: java.net.Socket? = null
        private var line: SourceDataLine? = null
        @Volatile private var closed = false

        fun listen() {
            // close() unblocks accept if playback stops before ffmpeg connects.
            thread(name = "ffmpeg-audio", isDaemon = true) {
                try {
                    val socket = server.accept()
                    if (closed) {
                        socket.close()
                        return@thread
                    }
                    client = socket
                    val format = AudioFormat(48_000f, 16, 2, true, false)
                    val speaker = AudioSystem.getSourceDataLine(format)
                    speaker.open(format, 48_000 * 2 * 2 / 5)
                    speaker.start()
                    line = speaker
                    val input = socket.getInputStream()
                    val buf = ByteArray(8_192)
                    while (!closed) {
                        val n = input.read(buf)
                        if (n < 0) break
                        applyVolume(buf, n, volumeProvider())
                        speaker.write(buf, 0, n)
                    }
                } catch (_: Exception) {
                    // Video keeps going when the stream has no audio or the device is busy.
                } finally {
                    close()
                }
            }
        }

        /** Seconds of sound played so far, the clock video follows; null until the sound starts. */
        fun clockSeconds(): Double? {
            val speaker = line ?: return null
            return speaker.microsecondPosition / 1e6
        }

        fun close() {
            closed = true
            runCatching { client?.close() }
            runCatching { server.close() }
            runCatching {
                line?.stop()
                line?.close()
            }
            line = null
        }
    }

    companion object {
        /** ffmpeg makes this many frames a second, whatever the channel sends, so pacing them is simple. */
        const val OUTPUT_FPS = 25.0
        /** About two-thirds of a second of video waiting to be shown. */
        const val FRAME_QUEUE = 16
        const val VIDEO_W = 1280
        const val VIDEO_H = 720

        fun missingPlayerMessage(): String =
            "Install VLC, or install ffmpeg (brew install ffmpeg), to play channels."

        fun findTool(name: String): String? {
            val home = System.getProperty("user.home")
            val candidates = mutableListOf(
                "/opt/homebrew/bin/$name",
                "/usr/local/bin/$name",
                "$home/homebrew/bin/$name",
                "/opt/local/bin/$name",
            )
            System.getenv("PATH")?.split(':')?.forEach { dir ->
                if (dir.isNotBlank()) candidates += "${dir.trimEnd('/')}/$name"
            }
            return candidates.distinct().firstOrNull { File(it).canExecute() }
        }

        private fun vlcLib(): File? {
            val home = System.getProperty("user.home")
            return listOf(
                File("/Applications/VLC.app/Contents/MacOS/lib"),
                File(home, "Applications/VLC.app/Contents/MacOS/lib"),
            ).firstOrNull { File(it, "libvlc.dylib").isFile }
        }

        private fun nativeVlc(): Boolean {
            val lib = vlcLib() ?: return false
            System.setProperty("jna.library.path", lib.absolutePath)
            return runCatching { NativeDiscovery().discover() }.getOrDefault(false)
        }
    }
}

private fun ffmpegCommand(ffmpeg: String, req: PlayRequest, audioPort: Int?, width: Int, height: Int): List<String> {
    val cmd = mutableListOf(
        ffmpeg, "-hide_banner", "-loglevel", "error", "-nostdin",
        "-user_agent", req.userAgent,
        "-tls_verify", "0",
        "-reconnect", "1",
        "-reconnect_streamed", "1",
        "-reconnect_on_network_error", "1",
        "-reconnect_delay_max", "5",
    )
    if (!req.referrer.isNullOrBlank()) cmd += listOf("-headers", "Referer: ${req.referrer}\r\n")
    if (req.seekMs > 0) cmd += listOf("-ss", java.lang.String.format(java.util.Locale.US, "%.3f", req.seekMs / 1000.0))
    if (req.live) cmd += listOf("-fflags", "nobuffer", "-flags", "low_delay")
    cmd += listOf("-i", req.url)
    cmd += listOf(
        "-map", "0:v:0",
        "-vf", "fps=${PlayerEngine.OUTPUT_FPS.toInt()},scale=$width:$height:force_original_aspect_ratio=decrease,pad=$width:$height:(ow-iw)/2:(oh-ih)/2:color=black",
        "-pix_fmt", "bgra",
        "-f", "rawvideo",
        "pipe:1",
    )
    if (audioPort != null) {
        cmd += listOf("-map", "0:a:0?", "-ac", "2", "-ar", "48000", "-f", "s16le", "tcp://127.0.0.1:$audioPort")
    }
    return cmd
}

private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
    var offset = 0
    while (offset < buffer.size) {
        val n = input.read(buffer, offset, buffer.size - offset)
        if (n < 0) return false
        offset += n
    }
    return true
}

private fun applyVolume(buf: ByteArray, length: Int, volume: Float) {
    if (volume >= 0.99f) return
    val gain = volume.coerceIn(0f, 1f)
    var i = 0
    while (i + 1 < length) {
        val sample = ((buf[i + 1].toInt() shl 8) or (buf[i].toInt() and 0xFF)).toShort().toInt()
        val scaled = (sample * gain).toInt().coerceIn(-32768, 32767)
        buf[i] = scaled.toByte()
        buf[i + 1] = (scaled shr 8).toByte()
        i += 2
    }
}

/** Skia copies [bytes] into the image it makes, so the caller may reuse the array. */
private fun bgraImage(bytes: ByteArray, width: Int, height: Int): ImageBitmap {
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
    return Image.makeRaster(info, bytes, width * 4).toComposeImageBitmap()
}

/**
 * VLC's RV32 callback buffer is 0xAARRGGBB ints in native order. On a little-endian Mac those are already B, G, R, A
 * bytes, which is what Skia's BGRA wants, so the frame is one bulk copy instead of a loop over every pixel.
 */
private fun rv32Image(buffer: java.nio.ByteBuffer, width: Int, height: Int, scratch: ByteArray): ImageBitmap? {
    if (width <= 0 || height <= 0) return null
    val size = width * height * 4
    val source = buffer.duplicate()
    source.rewind()
    if (source.remaining() < size) return null
    if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN) {
        source.get(scratch, 0, size)
    } else {
        val ints = source.order(ByteOrder.nativeOrder()).asIntBuffer()
        var o = 0
        for (i in 0 until width * height) {
            val px = ints.get(i)
            scratch[o++] = (px and 0xFF).toByte()
            scratch[o++] = ((px shr 8) and 0xFF).toByte()
            scratch[o++] = ((px shr 16) and 0xFF).toByte()
            scratch[o++] = 0xFF.toByte()
        }
    }
    return bgraImage(scratch, width, height)
}
