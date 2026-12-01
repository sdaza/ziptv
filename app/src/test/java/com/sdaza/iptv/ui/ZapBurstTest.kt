package com.sdaza.iptv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZapBurstTest {

    @Test
    fun aPressOnItsOwnTunesAtOnce() {
        val burst = ZapBurst<Int>(400)
        assertTrue(burst.press(1, 0))
        assertNull(burst.pending)
        assertTrue(burst.press(2, 1_000))
        assertNull(burst.settle())
    }

    @Test
    fun pressesInQuickSuccessionWaitAndTheLastOneTunes() {
        val burst = ZapBurst<Int>(400)
        assertTrue(burst.press(1, 0))
        assertFalse(burst.press(2, 150))
        assertEquals(2, burst.pending)
        assertFalse(burst.press(3, 500))
        assertEquals(3, burst.pending)
        assertEquals(3, burst.settle())
        assertNull(burst.pending)
        assertNull(burst.settle())
    }

    @Test
    fun theWaitCountsFromTheLastPress() {
        val burst = ZapBurst<Int>(400)
        assertTrue(burst.press(1, 0))
        assertFalse(burst.press(2, 399))
        assertFalse(burst.press(3, 798))
        assertTrue(burst.press(4, 1_198))
        assertNull(burst.pending)
    }

    @Test
    fun droppingForgetsTheWaitingChannelAndTheBurst() {
        val burst = ZapBurst<Int>(400)
        burst.press(1, 0)
        assertFalse(burst.press(2, 100))
        burst.drop()
        assertNull(burst.pending)
        assertNull(burst.settle())
        assertTrue(burst.press(3, 200))
    }
}
