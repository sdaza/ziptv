package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {

    private val settings: Map<String, Any> = mapOf(
        "source" to """{"type":"XTREAM","url":"http://tv.example","username":"me","password":"secret"}""",
        "favorites" to """[{"url":"http://tv.example/1.ts","name":"News"}]""",
        "hiddenGroups" to setOf("Sports", "Kids"),
        "autoPip" to false,
        "count" to 3,
        "watchedAt" to 1_700_000_000_000L,
        "volume" to 0.1f,
        "playlistUpdatedAt" to 1_700_000_000_000L,
        "guideUpdatedAt" to 1_700_000_000_000L,
    )

    @Test
    fun roundTripKeepsTypesAndSkipsDownloadTimes() {
        val backup = readBackup(writeBackup(settings, includeLogin = true, appVersion = "1.7", now = 42L))
        assertEquals(42L, backup.exportedAt)
        assertTrue(backup.hasLogin)
        assertEquals(settings - DEVICE_KEYS, backup.values)
    }

    @Test
    fun loginIsLeftOutUnlessAsked() {
        val text = writeBackup(settings, includeLogin = false, appVersion = "1.7", now = 42L)
        assertFalse(text.contains("secret"))
        assertFalse(readBackup(text).hasLogin)
    }

    @Test
    fun rejectsOtherFiles() {
        val notOurs = listOf("", "hello", "[1, 2]", """{"app":"other","format":1,"values":{}}""", """{"app":"com.sdaza.iptv"}""")
        notOurs.forEach { text ->
            val error = assertThrows(BackupException::class.java) { readBackup(text) }
            assertEquals("This file isn't a backup from this app.", error.message)
        }
        val newer = assertThrows(BackupException::class.java) {
            readBackup("""{"app":"com.sdaza.iptv","format":99,"values":{}}""")
        }
        assertTrue(newer.message!!.contains("newer version"))
    }
}
