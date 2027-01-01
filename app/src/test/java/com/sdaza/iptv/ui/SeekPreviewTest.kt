package com.sdaza.iptv.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekPreviewTest {
    @Test
    fun heldArrowsMoveHalfAgainAsFar() {
        assertEquals(0.65f, seekPreviewFraction(50_000, 10_000, 100_000, held = true), 0.00001f)
        assertEquals(0.35f, seekPreviewFraction(50_000, -10_000, 100_000, held = true), 0.00001f)
    }

    @Test
    fun arrowsMovePreviewAndStopAtBothEnds() {
        assertEquals(0.6f, seekPreviewFraction(50_000, 10_000, 100_000), 0.00001f)
        assertEquals(0.4f, seekPreviewFraction(50_000, -10_000, 100_000), 0.00001f)
        assertEquals(0f, seekPreviewFraction(3_000, -10_000, 100_000), 0f)
        assertEquals(1f, seekPreviewFraction(95_000, 10_000, 100_000), 0f)
    }
}
