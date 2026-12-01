package com.sdaza.iptv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameRateTest {

    @Test
    fun measuredRatesAreTheStandardOnes() {
        assertEquals(25f, frameRateOf(LongArray(30) { 40_000 }), 0.0001f)
        assertEquals(50f, frameRateOf(LongArray(30) { 20_000 }), 0.0001f)
        assertEquals(24_000f / 1_001, frameRateOf(LongArray(30) { if (it % 2 == 0) 41_708 else 41_709 }), 0.0001f)
        assertEquals(24f, frameRateOf(LongArray(30) { if (it % 3 == 0) 41_666 else 41_667 }), 0.0001f)
        assertEquals(60_000f / 1_001, frameRateOf(LongArray(30) { 16_683 }), 0.0001f)
    }

    @Test
    fun droppedFramesDontChangeTheRate() {
        assertEquals(25f, frameRateOf(LongArray(30) { if (it % 5 == 0) 80_000 else 40_000 }), 0.0001f)
    }

    @Test
    fun theRefreshRateIsAMultipleOfTheFrameRate() {
        val tv = listOf(24_000f / 1_001, 24f, 25f, 30f, 50f, 60_000f / 1_001, 60f)
        assertEquals(50f, refreshRateFor(25f, tv))
        assertEquals(50f, refreshRateFor(50f, tv))
        assertEquals(24f, refreshRateFor(24f, tv))
        assertEquals(24_000f / 1_001, refreshRateFor(24_000f / 1_001, tv))
        assertEquals(60_000f / 1_001, refreshRateFor(30_000f / 1_001, tv))
        assertEquals(60f, refreshRateFor(30f, tv))
        assertEquals(60f, refreshRateFor(60f, tv))
    }

    @Test
    fun theTvStaysAtARateThatsNearlyAMultiple() {
        val tv = listOf(24_000f / 1_001, 24f, 25f, 30f, 50f, 60_000f / 1_001, 60f)
        assertEquals(60_000f / 1_001, refreshRateFor(30f, tv, current = 60_000f / 1_001))
        assertEquals(60_000f / 1_001, refreshRateFor(60f, tv, current = 60_000f / 1_001))
        assertEquals(60f, refreshRateFor(30_000f / 1_001, tv, current = 60f))
        assertEquals(50f, refreshRateFor(25f, tv, current = 50f))
        assertEquals(24f, refreshRateFor(24_000f / 1_001, tv, current = 24f))
        // Film or PAL on an NTSC rate judder enough to change.
        assertEquals(24_000f / 1_001, refreshRateFor(24_000f / 1_001, tv, current = 60_000f / 1_001))
        assertEquals(50f, refreshRateFor(25f, tv, current = 60_000f / 1_001))
        assertEquals(60_000f / 1_001, refreshRateFor(30_000f / 1_001, tv, current = 50f))
    }

    @Test
    fun noRefreshRateWhenNoneFits() {
        assertNull(refreshRateFor(24_000f / 1_001, listOf(50f, 60f)))
        assertNull(refreshRateFor(25f, listOf(60_000f / 1_001, 60f)))
    }

    @Test
    fun ratesReadTheWayTvsWriteThem() {
        assertEquals("50", rateLabel(50f))
        assertEquals("60", rateLabel(60.000004f))
        assertEquals("100", rateLabel(100f))
        assertEquals("59.94", rateLabel(60_000f / 1_001))
        assertEquals("29.97", rateLabel(30_000f / 1_001))
        assertEquals("23.976", rateLabel(24_000f / 1_001))
    }
}
