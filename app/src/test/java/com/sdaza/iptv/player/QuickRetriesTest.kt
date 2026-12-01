package com.sdaza.iptv.player

import java.io.IOException
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickRetriesTest {
    @Test
    fun aStreamTheServerSaysIsntThereIsNotTriedAgain() {
        for (status in listOf(400, 401, 403, 404, 410, 499)) {
            assertNull("HTTP $status", quickRetryDelayMs(errorCount = 1, httpStatus = status, timedOut = false))
        }
    }

    @Test
    fun aServerErrorIsTriedAgainOnceAndQuickly() {
        assertEquals(500L, quickRetryDelayMs(errorCount = 1, httpStatus = 503, timedOut = false))
        assertNull(quickRetryDelayMs(errorCount = 2, httpStatus = 503, timedOut = false))
    }

    @Test
    fun aDroppedConnectionIsTriedAgainOnceAndQuickly() {
        assertEquals(500L, quickRetryDelayMs(errorCount = 1, httpStatus = null, timedOut = false))
        assertNull(quickRetryDelayMs(errorCount = 2, httpStatus = null, timedOut = false))
    }

    @Test
    fun aStreamThatDidntAnswerInTimeIsNotTriedAgain() {
        assertNull(quickRetryDelayMs(errorCount = 1, httpStatus = null, timedOut = true))
    }

    @Test
    fun aTimeoutCountsWhereverItIsAmongTheCauses() {
        assertTrue(timedOut(SocketTimeoutException("Read timed out")))
        assertTrue(timedOut(IOException(IOException(SocketTimeoutException()))))
        assertFalse(timedOut(IOException("Connection reset")))
    }
}
