package com.sdaza.iptv.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(UnstableApi::class)
class AudioTest {
    private val dolbyAndDts = listOf(
        MimeTypes.AUDIO_AC3,
        MimeTypes.AUDIO_E_AC3,
        MimeTypes.AUDIO_E_AC3_JOC,
        MimeTypes.AUDIO_AC4,
        MimeTypes.AUDIO_TRUEHD,
        MimeTypes.AUDIO_DTS,
        MimeTypes.AUDIO_DTS_HD,
    )

    @Test
    fun decodedSoundAlwaysGoesOut() {
        assertTrue(outputTakes(MimeTypes.AUDIO_RAW, passthrough = false))
        assertTrue(outputTakes(MimeTypes.AUDIO_RAW, passthrough = true))
    }

    @Test
    fun dolbyAndDtsGoOutUndecodedOnlyWithPassthrough() {
        for (mime in dolbyAndDts) {
            assertFalse(mime, outputTakes(mime, passthrough = false))
            assertTrue(mime, outputTakes(mime, passthrough = true))
        }
        assertFalse(outputTakes(null, passthrough = false))
    }

    @Test
    fun theGateFollowsPassthroughAsItChanges() {
        var passthrough = false
        val gate = PassthroughGate(outputTakingEverything(), passthrough = { passthrough })
        val ac3 = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AC3).setChannelCount(6).setSampleRate(48_000).build()
        val pcm = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setPcmEncoding(C.ENCODING_PCM_16BIT)
            .setChannelCount(6)
            .setSampleRate(48_000)
            .build()

        assertFalse(gate.supportsFormat(ac3))
        assertEquals(AudioSink.SINK_FORMAT_UNSUPPORTED, gate.getFormatSupport(ac3))
        assertTrue(gate.supportsFormat(pcm))
        assertEquals(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY, gate.getFormatSupport(pcm))

        passthrough = true
        assertTrue(gate.supportsFormat(ac3))
        assertEquals(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY, gate.getFormatSupport(ac3))
        assertTrue(gate.supportsFormat(pcm))
    }

    private fun outputTakingEverything(): AudioSink =
        Proxy.newProxyInstance(AudioSink::class.java.classLoader, arrayOf(AudioSink::class.java)) { _, method, _ ->
            when (method.name) {
                "getFormatSupport" -> AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY
                "supportsFormat" -> true
                else -> null
            }
        } as AudioSink
}
