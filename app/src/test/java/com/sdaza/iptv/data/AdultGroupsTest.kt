package com.sdaza.iptv.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdultGroupsTest {
    @Test
    fun hideAdultMoviesAndShowsWithoutChangingLiveVisibility() {
        val vod = listOf(groupKey(Section.Movies, "18+"), groupKey(Section.Shows, "18+"))
        org.junit.Assert.assertEquals(vod, adultVodKeys(vod + groupKey(Section.Live, "18+")))
    }


    @Test
    fun adultGroupsAreRecognized() {
        listOf(
            "XXX",
            "18+ Nutflix",
            "NUTFLIX",
            "Adults 18+",
            "ADULTOS",
            "VOD_ADULT",
            "+18 Movies",
            "XXX | Brazzers",
            "Erótico",
            "Erotik",
            "Sexy TV",
            "ДЛЯ ВЗРОСЛЫХ",
            "Dla dorosłych",
        ).forEach { assertTrue(it, looksAdult(it)) }
    }

    @Test
    fun ordinaryGroupsAreLeftAlone() {
        listOf(
            "Adult Swim",
            "Adult Animation",
            "BBC Sussex",
            "Essex",
            "UK | Sports",
            "Kids",
            "Movies 2018",
            "2018+ Hits",
            "U18 Football",
            "Netflix Series",
            "Documentaries",
        ).forEach { assertFalse(it, looksAdult(it)) }
    }
}
