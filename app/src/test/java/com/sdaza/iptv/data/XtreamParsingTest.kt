package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringReader

class XtreamParsingTest {

    private fun reader(json: String) = StringReader(json.trimIndent())

    @Test
    fun accountReadsAuthAndOutputFormats() {
        val ok = parseAccount(
            reader(
                """
                {"user_info":{"username":"u","auth":1,"status":"Active","allowed_output_formats":["m3u8","ts","rtmp"]},
                 "server_info":{"url":"x","port":"80"}}
                """,
            ),
        )
        assertTrue(ok.authorized)
        assertEquals(listOf("m3u8", "ts", "rtmp"), ok.formats)

        val denied = parseAccount(reader("""{"user_info":{"auth":0}}"""))
        assertFalse(denied.authorized)
    }

    @Test
    fun accountReadsSubscriptionDetails() {
        val paid = parseAccount(
            reader(
                """
                {"user_info":{"auth":1,"status":"Active","exp_date":"1893456000","is_trial":"0","active_cons":"1",
                 "max_connections":"2"}}
                """,
            ),
        ).info
        assertEquals(AccountInfo("Active", 1_893_456_000_000L, 1, 2, trial = false), paid)

        val open = parseAccount(
            reader("""{"user_info":{"auth":1,"status":"Active","exp_date":null,"is_trial":1,"max_connections":"0"}}"""),
        ).info
        assertEquals(AccountInfo("Active", null, null, null, trial = true), open)
    }

    @Test
    fun liveStreamsTolerateMixedTypes() {
        val streams = parseLiveStreams(
            reader(
                """
                [
                  {"num":1,"name":"News One","stream_id":101,"stream_icon":"http://i/1.png","epg_channel_id":"news.one","category_id":"5"},
                  {"num":"2","name":" Kids ","stream_id":"102","stream_icon":"","epg_channel_id":null,"category_id":6,"tv_archive":0},
                  {"name":"No id"},
                  "garbage"
                ]
                """,
            ),
        )
        assertEquals(2, streams.size)
        assertEquals(LiveStream("101", 1, "News One", "http://i/1.png", "news.one", "5"), streams[0])
        assertEquals(LiveStream("102", 2, "Kids", null, null, "6"), streams[1])
    }

    @Test
    fun readsArchiveDaysAndServerZone() {
        val account = parseAccount(
            reader("""{"user_info":{"auth":1},"server_info":{"timezone":"Europe/London","time_now":"2026-11-30 08:00:00"}}"""),
        )
        assertEquals("Europe/London", account.timeZone)
        assertNull(parseAccount(reader("""{"user_info":{"auth":1},"server_info":[]}""")).timeZone)

        val streams = parseLiveStreams(
            reader(
                """
                [
                  {"name":"A","stream_id":1,"tv_archive":1,"tv_archive_duration":"5"},
                  {"name":"B","stream_id":2,"tv_archive":"1","tv_archive_duration":0},
                  {"name":"C","stream_id":3,"tv_archive":0,"tv_archive_duration":7}
                ]
                """,
            ),
        )
        assertEquals(listOf(5, 1, 0), streams.map { it.archiveDays })
        val playlist = buildLivePlaylist(emptyList(), streams, "Europe/London") { "http://s/live/u/p/$it.ts" }
        assertEquals("Europe/London", playlist.serverTimeZone)
        assertEquals(listOf("xc", "xc", null), playlist.channels.map { it.catchupType })
        assertEquals(5, playlist.catchupDays)
    }

    @Test
    fun livePlaylistFollowsCategoryOrder() {
        val categories = parseCategories(
            reader("""[{"category_id":"6","category_name":"Kids"},{"category_id":"5","category_name":"News"}]"""),
        )
        val streams = listOf(
            LiveStream("1", null, "News A", null, null, "5"),
            LiveStream("2", null, "Kids A", null, null, "6"),
            LiveStream("3", 30, "Orphan", null, null, "99"),
            LiveStream("4", null, "News B", null, null, "5"),
        )
        val playlist = buildLivePlaylist(categories, streams) { "http://s/live/u/p/$it.ts" }
        assertEquals(listOf("Kids A", "News A", "News B", "Orphan"), playlist.channels.map { it.name })
        assertEquals(listOf("Kids", "News", "Other"), playlist.groups)
        assertEquals("http://s/live/u/p/2.ts", playlist.channels[0].url)
        assertEquals(listOf(1, 2, 3, 30), playlist.channels.map { it.number })
        assertEquals(listOf(0, 1, 2, 3), playlist.channels.map { it.index })
    }

    @Test
    fun moviesReadRatingAndExtension() {
        val movies = parseMovies(
            reader(
                """
                [
                  {"stream_id":7,"name":"Film","stream_icon":"http://p/7.jpg","rating":"7.4","rating_5based":3.7,"container_extension":"mkv","category_id":"1","added":"1700000000"},
                  {"stream_id":"8","name":"Other","stream_icon":null,"rating":"","rating_5based":"4","container_extension":null,"category_id":"2"},
                  {"stream_id":9,"name":"Unrated","rating":0}
                ]
                """,
            ),
        )
        assertEquals(Movie("7", "Film", "http://p/7.jpg", 7.4, "mkv", "1", added = 1_700_000_000), movies[0])
        assertEquals(Movie("8", "Other", null, 8.0, "mp4", "2"), movies[1])
        assertNull(movies[2].rating)
        assertNull(movies[1].added)
    }

    @Test
    fun showsReadWhenTheyLastChanged() {
        val shows = parseSeries(
            reader(
                """
                [
                  {"series_id":1,"name":"A","last_modified":"1700000500","category_id":"1"},
                  {"series_id":2,"name":"B","added":1700000000},
                  {"series_id":3,"name":"C","last_modified":"0"}
                ]
                """,
            ),
        )
        assertEquals(listOf(1_700_000_500L, 1_700_000_000L, null), shows.map { it.added })
    }

    @Test
    fun nonArrayResponseMeansNoItems() {
        assertTrue(parseMovies(reader("""{"error":"nope"}""")).isEmpty())
        assertTrue(parseSeries(reader("")).isEmpty())
    }

    @Test
    fun movieInfoReadsNestedFields() {
        val info = parseMovieInfo(
            reader(
                """
                {"info":{"plot":"A plot.","genre":"Drama","releasedate":"2021-05-01","duration_secs":6300,
                         "duration":"01:45:00","director":"Someone","cast":"A, B","backdrop_path":["http://b/1.jpg"],
                         "rating":"","rating_5based":3.6},
                 "movie_data":{"stream_id":7,"container_extension":"mkv"}}
                """,
            ),
        )
        assertEquals("A plot.", info.plot)
        assertEquals("Drama", info.genre)
        assertEquals("2021-05-01", info.releaseDate)
        assertEquals("1h 45m", info.duration)
        assertEquals("Someone", info.director)
        assertEquals("A, B", info.cast)
        assertEquals(7.2, info.rating!!, 0.001)

        val empty = parseMovieInfo(reader("""{"info":[],"movie_data":{}}"""))
        assertNull(empty.plot)
        assertNull(empty.duration)
        assertNull(empty.rating)
    }

    @Test
    fun seriesInfoReadsSeasonsKeyedObject() {
        val info = parseSeriesInfo(
            reader(
                """
                {"seasons":[],"info":{"name":"Show","plot":"Story","genre":"Comedy","releaseDate":"2019","cast":"C","rating":"8.1"},
                 "episodes":{
                   "2":[{"id":"21","episode_num":1,"title":"Show - S02E01 - Return","container_extension":"mkv","season":2,
                         "info":{"duration_secs":1500,"plot":"Back","movie_image":"http://i/21.jpg"}}],
                   "1":[{"id":"12","episode_num":"2","title":"Two","container_extension":"mp4","season":1,"info":[]},
                        {"id":"11","episode_num":"1","title":"","container_extension":"mp4","season":"1","info":{"duration":"00:24:30"}}]
                 }}
                """,
            ),
        )
        assertEquals("Story", info.plot)
        assertEquals(8.1, info.rating!!, 0.001)
        assertEquals(listOf(1, 2), info.episodes.keys.toList())
        assertEquals(listOf("11", "12"), info.episodes.getValue(1).map { it.id })
        assertEquals("Episode 1", info.episodes.getValue(1)[0].title)
        assertEquals(1470, info.episodes.getValue(1)[0].durationSecs)
        val e21 = info.episodes.getValue(2).single()
        assertEquals("mkv", e21.extension)
        assertEquals(1500, e21.durationSecs)
        assertEquals("http://i/21.jpg", e21.image)
    }

    @Test
    fun seriesInfoReadsEpisodesAsArrayOfSeasons() {
        val info = parseSeriesInfo(
            reader(
                """
                {"info":[],"episodes":[[{"id":"1","episode_num":1,"season":1,"title":"A"}],[{"id":"2","episode_num":1,"season":2,"title":"B"}]]}
                """,
            ),
        )
        assertEquals(listOf(1, 2), info.episodes.keys.toList())
        assertNull(info.plot)
    }

    @Test
    fun episodeTitleDropsShowNameAndCode() {
        val show = Series("1", "Show", null, null, null, null, null, null)
        val episode = Episode("21", 2, 1, "Show - S02E01 - Return", "mkv", null, null, 0)
        assertEquals("Return", com.sdaza.iptv.ui.episodeTitle(show, episode))
        assertEquals(
            "Episode 3",
            com.sdaza.iptv.ui.episodeTitle(show, episode.copy(number = 3, title = "Show S02E03")),
        )
    }

    @Test
    fun movieYearComesFromDetailsOrName() {
        val movie = Movie("7", "The Midnight Signal (1997)", null, null, "mp4", null)
        assertEquals("1997", com.sdaza.iptv.ui.movieYear(movie, null))
        assertEquals("The Midnight Signal", com.sdaza.iptv.ui.movieTitle(movie, "1997"))
        assertEquals("The Midnight Signal (1997)", com.sdaza.iptv.ui.movieTitle(movie, "1998"))
        assertEquals("1999", com.sdaza.iptv.ui.yearOf("15/06/1999"))
        assertEquals("2004", com.sdaza.iptv.ui.yearOf("June 5, 2004"))
        assertEquals("2021", com.sdaza.iptv.ui.yearOf("2021-03-01"))
        assertNull(com.sdaza.iptv.ui.yearOf("n/a"))
    }

    @Test
    fun groupKeysSeparateSections() {
        assertEquals("News", groupKey(Section.Live, "News"))
        assertEquals("movies:Action", groupKey(Section.Movies, "Action"))
        assertEquals("Action", groupKeyName("movies:Action"))
        assertEquals("shows:Kids", groupKey(Section.Shows, "Kids"))
        assertEquals("News", groupKeyName("News"))
    }
}
