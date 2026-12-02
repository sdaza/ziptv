package com.sdaza.iptv.data

import com.google.gson.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class AppUpdatesTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val http = OkHttpClient()
    private val apk = ByteArray(300_000) { (it % 251).toByte() }
    private val apkSha = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }

    @After
    fun stop() = server.shutdown()

    private fun updates() = AppUpdates(http, server.url("/repos/sdaza/ziptv/releases/latest").toString())

    private fun url(path: String) = server.url(path).toString()

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    /** A release as the release workflow publishes it. */
    private fun releaseJson(
        assets: String = """
            {"name":"ziptv.apk","size":${apk.size},"browser_download_url":"${url("/download/ziptv.apk")}"},
            {"name":"ziptv.apk.sha256","size":76,"browser_download_url":"${url("/download/ziptv.apk.sha256")}"}
        """,
    ) = """{"tag_name":"v3.1","body":${JsonPrimitive(NOTES)},"assets":[$assets]}"""

    private fun serve(latest: MockResponse = json(releaseJson()), checksum: String = "$apkSha  ziptv.apk\n") {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when (request.requestUrl?.encodedPath) {
                "/repos/sdaza/ziptv/releases/latest" -> latest
                "/download/ziptv.apk" -> MockResponse().setBody(Buffer().write(apk))
                "/download/ziptv.apk.sha256" -> MockResponse().setBody(checksum)
                else -> MockResponse().setResponseCode(404)
            }
        }
    }

    @Test
    fun newerVersionsCompareNumberByNumber() {
        assertTrue(isNewerVersion("3.0.1", "3.0"))
        assertTrue(isNewerVersion("v3.1", "3.0.1"))
        assertTrue(isNewerVersion("3.10", "3.9"))
        assertFalse(isNewerVersion("3.0.1", "3.0.1"))
        assertFalse(isNewerVersion("v3.0", "3.0.0"))
        assertFalse(isNewerVersion("2.9.2", "3.0"))
    }

    @Test
    fun latestReleaseHasItsAppFileChecksumAndChanges() {
        serve()
        val release = updates().latest()!!
        assertEquals("3.1", release.version)
        assertEquals(url("/download/ziptv.apk"), release.apkUrl)
        assertEquals(apk.size.toLong(), release.apkSize)
        assertEquals(url("/download/ziptv.apk.sha256"), release.checksumUrl)
        assertEquals(listOf("Check for updates in Settings", "Catch-up goes by the channels' frame-rate setting"), release.changes)
        assertEquals("application/vnd.github+json", server.takeRequest().getHeader("Accept"))
    }

    @Test
    fun noReleaseOrNoAppFileIsNoUpdate() {
        serve(latest = MockResponse().setResponseCode(404))
        assertNull(updates().latest())
        serve(latest = json(releaseJson(assets = """{"name":"notes.txt","browser_download_url":"${url("/notes.txt")}"}""")))
        assertNull(updates().latest())
    }

    @Test
    fun refusedOrUnreadableChecksSayWhy() {
        serve(latest = MockResponse().setResponseCode(403))
        assertTrue(assertThrows(IOException::class.java) { updates().latest() }.message!!.contains("Try again later"))
        serve(latest = MockResponse().setResponseCode(500))
        assertEquals("GitHub returned HTTP 500", assertThrows(IOException::class.java) { updates().latest() }.message)
        serve(latest = json("<html>Unicorn!</html>"))
        assertEquals("GitHub's answer couldn't be read.", assertThrows(IOException::class.java) { updates().latest() }.message)
    }

    @Test
    fun downloadsTheAppFileMatchingItsChecksum() {
        serve()
        val file = File(folder.root, "ziptv.apk")
        val progress = mutableListOf<Int>()
        updates().download(updates().latest()!!, file) { progress += it }
        assertArrayEquals(apk, file.readBytes())
        assertEquals(100, progress.last())
        assertEquals(progress.sorted().distinct(), progress)
    }

    @Test
    fun downloadsThatDontMatchTheChecksumAreDeleted() {
        serve(checksum = "${"0".repeat(64)}  ziptv.apk\n")
        val file = File(folder.root, "ziptv.apk")
        val release = updates().latest()!!
        assertEquals("The download was damaged. Try again.", assertThrows(IOException::class.java) { updates().download(release, file) {} }.message)
        assertFalse(file.exists())

        serve(checksum = "Not Found")
        assertEquals(
            "The release's checksum couldn't be read.",
            assertThrows(IOException::class.java) { updates().download(release, file) {} }.message,
        )
        assertFalse(file.exists())
    }

    @Test
    fun checksumsAreReadAsSha256sumWritesThem() {
        assertEquals(apkSha, parseChecksum("${apkSha.uppercase()}  ziptv.apk\n"))
        assertEquals(apkSha, parseChecksum(apkSha))
        assertNull(parseChecksum(""))
        assertNull(parseChecksum("abc123  ziptv.apk"))
    }

    private companion object {
        val NOTES = """
            Install **ziptv.apk** on an Android TV, phone or tablet with Android 8.0 or later ([how to install](https://github.com/sdaza/ziptv#install)).
            It updates an earlier ziptv release in place and keeps its settings.

            ## Changes

            - Check for updates in Settings
            - Catch-up goes by the channels' frame-rate setting
            - Version 3.1 (26)

            APK SHA-256: `0123`
            Signing certificate SHA-256: `4567`
        """.trimIndent()
    }
}
