package com.sdaza.iptv.data

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class XtreamApiTest {

    private val server = MockWebServer()
    private val http = OkHttpClient()
    private val base get() = server.url("/").toString().trimEnd('/')

    @After
    fun stop() = server.shutdown()

    /** Answers player_api.php by its `action`; the login call has none. */
    private fun serve(vararg replies: Pair<String?, MockResponse>) {
        val byAction = mapOf(*replies)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                byAction[request.requestUrl?.queryParameter("action")] ?: MockResponse().setResponseCode(404)
        }
    }

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    private fun serveLive(formats: String = """["ts"]""") = serve(
        null to json(
            """{"user_info":{"auth":1,"status":"Active","allowed_output_formats":$formats},"server_info":{"timezone":"Europe/Madrid"}}""",
        ),
        "get_live_categories" to json("""[{"category_id":"1","category_name":"News"}]"""),
        "get_live_streams" to json("""[{"num":1,"name":"News One","stream_id":10,"category_id":"1"}]"""),
    )

    private fun api(username: String = "me", password: String = "pw") =
        XtreamApi(http, PlaylistSource(SourceType.XTREAM, "x", server.url("/").toString(), username, password))

    @Test
    fun livePlaylistCallsTheApiWithTheLogin() {
        serveLive()
        val playlist = api(username = "me too", password = "p@ss").livePlaylist()

        val channel = playlist.channels.single()
        assertEquals("$base/live/me%20too/p%40ss/10.ts", channel.url)
        assertEquals("News", channel.group)
        assertEquals("Europe/Madrid", playlist.serverTimeZone)

        val login = server.takeRequest()
        assertEquals("/player_api.php?username=me+too&password=p%40ss", login.path)
        assertEquals(DEFAULT_USER_AGENT, login.getHeader("User-Agent"))
        assertEquals("/player_api.php?username=me+too&password=p%40ss&action=get_live_categories", server.takeRequest().path)
    }

    @Test
    fun liveStreamsAreTsUnlessTheAccountOnlyAllowsHls() {
        for ((formats, extension) in listOf("""["m3u8","ts"]""" to "ts", "[]" to "ts", """["m3u8"]""" to "m3u8")) {
            serveLive(formats)
            assertEquals(formats, "$base/live/me/pw/10.$extension", api().livePlaylist().channels.single().url)
        }
    }

    @Test
    fun refusedLoginsSayWhy() {
        serve(null to json("""{"user_info":{"auth":0}}"""))
        assertEquals(
            "Wrong username or password.",
            assertThrows(XtreamAuthException::class.java) { api().livePlaylist() }.message,
        )

        serve(null to json("""{"user_info":{"auth":0,"status":"Expired"}}"""))
        assertEquals(
            "Your subscription is expired.",
            assertThrows(XtreamAuthException::class.java) { api().account() }.message,
        )

        serve(null to MockResponse().setResponseCode(403))
        assertEquals(
            "Access denied (HTTP 403). Check your username, password and subscription.",
            assertThrows(XtreamAuthException::class.java) { api().account() }.message,
        )
    }

    /** Only a refused login keeps PlaylistRepository from trying the account's M3U link instead. */
    @Test
    fun otherFailuresAreNotLoginErrors() {
        serve(null to MockResponse().setBody("<html><body>It works!</body></html>"))
        val notXtream = assertThrows(IOException::class.java) { api().livePlaylist() }
        assertFalse(notXtream is XtreamAuthException)
        assertEquals("The server sent an unexpected response. Check the server address.", notXtream.message)

        serve(null to MockResponse().setResponseCode(500))
        val down = assertThrows(IOException::class.java) { api().account() }
        assertFalse(down is XtreamAuthException)
        assertEquals("Server returned HTTP 500", down.message)
    }

    @Test
    fun movieAndEpisodeUrlsCarryTheLoginAsPathSegments() {
        val api = api(username = "me too", password = "a+b/c")
        assertEquals("$base/movie/me%20too/a%2Bb%2Fc/7.mkv", api.movieUrl(Movie("7", "Film", null, null, "mkv", null)))
        assertEquals(
            "$base/series/me%20too/a%2Bb%2Fc/21.mp4",
            api.episodeUrl(Episode("21", 1, 1, "Pilot", "mp4", null, null, 0)),
        )
    }
}
