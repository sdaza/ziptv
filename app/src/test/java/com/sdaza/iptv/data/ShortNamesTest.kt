package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ShortNamesTest {

    private fun channel(name: String, group: String, index: Int = 0) = Channel(
        index = index, number = index + 1, name = name, url = "http://x/$index", logo = null, group = group,
        tvgId = null, tvgName = null, userAgent = null, referrer = null,
    )

    private fun shortened(group: String, vararg names: String) =
        withShortNames(names.mapIndexed { i, n -> channel(n, group, i) }).map { it.shortName }

    @Test
    fun dropsTheTagAWholeGroupStartsWith() {
        assertEquals(
            listOf("News 3 SD", "News 1 SD", "Market Update"),
            shortened("UK | News", "UK: News 3 SD", "UK: News 1 SD", "uk: Market Update"),
        )
        assertEquals(listOf("La 1", "La 2"), shortened("España", "ES| La 1", "ES| La 2"))
        assertEquals(listOf("La 1", "La 2"), shortened("España", "|ES| La 1", "|ES| La 2"))
        assertEquals(listOf("La 1", "La 2"), shortened("España", "[ES] La 1", "[ES] La 2"))
        assertEquals(listOf("MEGA", "T13"), shortened("Chile", "CHL - MEGA", "CHL - T13"))
    }

    @Test
    fun dropsTheWordsOfTheGroupsNameFromItsChannels() {
        // A colon after the group's words ends the cut: what follows it is the channel.
        assertEquals(
            listOf("LA LIGA 05", "LA LIGA 06"),
            shortened("LIVE | LA LIGA SHOW", "LIVE | LA LIGA SHOW: LA LIGA 05", "LIVE | LA LIGA SHOW: LA LIGA 06"),
        )
        assertEquals(
            listOf("05: En Español-Real Sociedad vs. Getafe CF", "06: Real Sociedad vs. Getafe CF"),
            shortened(
                "LIVE | LA LIGA SHOW",
                "La Liga 05: En Español-Real Sociedad vs. Getafe CF",
                "La Liga 06: Real Sociedad vs. Getafe CF",
            ),
        )
        assertEquals(
            listOf("Home Alone ᴴᴰ", "Xmas-Premiere 1 ᴴᴰ", "Xmas-Movie 2 ᴴᴰ"),
            shortened(
                "24/7 | Christmas OnePlay ❄️",
                "❄ OnePlay Home Alone ᴴᴰ", "❄ OnePlay Xmas-Premiere 1 ᴴᴰ", "❄ OnePlay Xmas-Movie 2 ᴴᴰ",
            ),
        )
    }

    @Test
    fun keepsWhatMakesAChannelDifferentFromTheOthers() {
        // `UK News 3 SD` without the group's words would be `3 SD`: one word is taken back.
        assertEquals(listOf("News 3 SD", "News 1 SD"), shortened("UK | News", "UK News 3 SD", "UK News 1 SD"))
        // Names that start like the group but not all alike stay as they are.
        assertEquals(listOf("Chile Visión", "Mega"), shortened("Chile", "Chile Visión", "Mega"))
    }

    @Test
    fun keepsANameNothingElseInItsGroupSharesATagWith() {
        assertEquals(listOf("24/7: Bluey"), shortened("Kids", "24/7: Bluey"))
        assertEquals(listOf("UK: News", "CHL: MEGA"), shortened("Mixed", "UK: News", "CHL: MEGA"))
    }

    @Test
    fun keepsTheNamesThatDontCarryTheGroupsTag() {
        // Four of five carry the tag: the one that doesn't keeps its own name.
        assertEquals(listOf("A", "B", "C", "D", "Plain"), shortened("G", "UK: A", "UK: B", "UK: C", "UK: D", "Plain"))
        // Two of three is under three in four: nothing is dropped.
        assertEquals(listOf("UK: A", "UK: B", "Plain"), shortened("G", "UK: A", "UK: B", "Plain"))
    }

    @Test
    fun judgesEachGroupOnItsOwn() {
        val channels = listOf(
            channel("UK: A", "UK", 0), channel("UK: B", "UK", 1),
            channel("FR: A", "FR", 2), channel("FR: B", "FR", 3),
            channel("X: Lone", "Other", 4),
        )
        assertEquals(listOf("A", "B", "A", "B", "X: Lone"), withShortNames(channels).map { it.shortName })
    }

    @Test
    fun leavesTheRealNameAlone() {
        val result = withShortNames(listOf(channel("UK: A", "UK", 0), channel("UK: B", "UK", 1)))
        assertEquals(listOf("UK: A", "UK: B"), result.map { it.name })
    }

    @Test
    fun readsTagsOnlyAtTheStartAndNotTooLong() {
        assertNull(splitTag("News 3"))
        assertNull(splitTag("Something Very Long Indeed: Name"))
        assertNull(splitTag("UK:"))
        assertNull(splitTag(": Name"))
        assertNull(splitTag(""))
        assertNotNull(splitTag("Sky Sports: F1"))
        assertEquals("Sky Sports", splitTag("Sky Sports: F1")?.text)
        assertEquals("F1: Live", splitTag("Sky Sports: F1: Live")?.rest)
    }

    @Test
    fun parsedPlaylistsComeWithShortNames() {
        val playlist = M3uParser.parse(
            java.io.BufferedReader(
                java.io.StringReader(
                    """
                    #EXTM3U
                    #EXTINF:-1 group-title="Chile",CHL: MEGA
                    http://example.com/1.ts
                    #EXTINF:-1 group-title="Chile",CHL: T13
                    http://example.com/2.ts
                    """.trimIndent()
                )
            )
        )
        assertEquals(listOf("MEGA", "T13"), playlist.channels.map { it.shortName })
        assertEquals(listOf("CHL: MEGA", "CHL: T13"), playlist.channels.map { it.name })
    }
}
