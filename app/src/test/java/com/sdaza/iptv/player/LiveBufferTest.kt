package com.sdaza.iptv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveBufferTest {
    @Test
    fun offLeavesTheBufferAsItIsHoweverOftenAChannelStalls() {
        for (rebuffers in 0..20) assertNull("$rebuffers stalls", liveBufferMs(enabled = false, rebuffers = rebuffers))
    }

    @Test
    fun onAChannelThatStalledAtMostOnceKeepsTheShortBuffer() {
        assertNull(liveBufferMs(enabled = true, rebuffers = 0))
        assertNull(liveBufferMs(enabled = true, rebuffers = 1))
    }

    @Test
    fun onAChannelThatKeepsStallingGoesToEightSecondsThenFifteen() {
        assertEquals(8_000, liveBufferMs(enabled = true, rebuffers = 2))
        assertEquals(15_000, liveBufferMs(enabled = true, rebuffers = 3))
    }

    @Test
    fun theBufferNeverGrowsPastFifteenSeconds() {
        for (rebuffers in 0..1_000) {
            val ms = liveBufferMs(enabled = true, rebuffers = rebuffers) ?: continue
            assertTrue("$rebuffers stalls: $ms ms", ms <= 15_000)
        }
        assertEquals(15_000, liveBufferMs(enabled = true, rebuffers = Int.MAX_VALUE))
    }
}
