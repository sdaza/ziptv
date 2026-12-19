package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

class ChannelCacheTest {

    private fun bytes(playlist: Playlist): ByteArray =
        ByteArrayOutputStream().also { out -> DataOutputStream(out).use { ChannelCache.write(playlist, it) } }.toByteArray()

    private fun read(bytes: ByteArray): Playlist? = DataInputStream(ByteArrayInputStream(bytes)).use { ChannelCache.read(it) }

    @Test
    fun keepsEveryFieldOfEveryChannel() {
        val original = Playlist(
            listOf(
                Channel(0, 101, "UK: News, Live", "http://s/live/u/p/1.ts", "http://logo/1.png", "UK", "news.id", "News HD", null, null, shortName = "News, Live"),
                Channel(1, 7, "Say \"Hi\"\nthere", "http://s/live/u/p/2.ts", null, "Kids: Fun", null, null, "Agent/1.0", "http://ref/"),
                Channel(2, 1, "Xtream", "http://s/live/u/p/3.ts", null, "UK", null, null, null, null, 7, "xc", null),
                Channel(3, 2, "Template", "http://s/b.m3u8", null, "Ελληνικά", null, null, null, null, 2, "default", "http://s/arc?s={utc}"),
            ),
            "http://epg/guide.xml",
            "America/New_York",
        )
        val copy = read(bytes(original))!!

        assertEquals(original.channels, copy.channels)
        assertEquals(original.epgUrl, copy.epgUrl)
        assertEquals(original.serverTimeZone, copy.serverTimeZone)
        assertTrue(copy.sameAs(original))
    }

    @Test
    fun aFileFromAnotherVersionIsIgnored() {
        val data = bytes(Playlist(listOf(Channel(0, 1, "A", "http://a", null, "G", null, null, null, null)), null))
        data[7] = 99
        assertNull(read(data))
    }

    @Test(expected = IOException::class)
    fun aCutOffFileIsAnError() {
        val data = bytes(Playlist(listOf(Channel(0, 1, "A", "http://a", null, "G", null, null, null, null)), null))
        read(data.copyOf(data.size - 3))
    }
}
