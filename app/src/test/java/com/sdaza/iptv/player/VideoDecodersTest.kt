package com.sdaza.iptv.player

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation.REUSE_RESULT_NO
import androidx.media3.exoplayer.DecoderReuseEvaluation.REUSE_RESULT_YES_WITHOUT_RECONFIGURATION
import androidx.media3.exoplayer.DecoderReuseEvaluation.REUSE_RESULT_YES_WITH_RECONFIGURATION
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(UnstableApi::class)
class VideoDecodersTest {
    private fun video(width: Int, height: Int) =
        Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).setWidth(width).setHeight(height).build()

    @Test
    fun aChannelWithAPictureOfAnotherSizeGetsANewDecoder() {
        assertTrue(replacesDecoder(true, REUSE_RESULT_YES_WITH_RECONFIGURATION, video(640, 360), video(480, 360)))
        assertTrue(replacesDecoder(true, REUSE_RESULT_YES_WITH_RECONFIGURATION, video(1920, 1080), video(1280, 720)))
    }

    @Test
    fun aChannelWithAPictureOfTheSameSizeKeepsTheDecoder() {
        assertFalse(replacesDecoder(true, REUSE_RESULT_YES_WITHOUT_RECONFIGURATION, video(1280, 720), video(1280, 720)))
        assertFalse(replacesDecoder(true, REUSE_RESULT_YES_WITH_RECONFIGURATION, video(1280, 720), video(1280, 720)))
    }

    @Test
    fun aStreamChangingQualityKeepsTheDecoder() {
        assertFalse(replacesDecoder(false, REUSE_RESULT_YES_WITH_RECONFIGURATION, video(1920, 1080), video(1280, 720)))
    }

    @Test
    fun aDecoderMedia3ReplacesAnywayIsLeftToIt() {
        assertFalse(replacesDecoder(true, REUSE_RESULT_NO, video(640, 360), video(480, 360)))
    }
}
