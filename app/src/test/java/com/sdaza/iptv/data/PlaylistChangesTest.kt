package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistChangesTest {

    private fun playlist(vararg channels: Pair<String, String>) = Playlist(
        channels.mapIndexed { i, (group, url) ->
            Channel(i, i + 1, "Ch $url", url, null, group, null, null, null, null)
        },
        epgUrl = null,
    )

    @Test
    fun channelsThatCameAndWentAreListedByGroupAndNewGroupsApart() {
        val old = playlist("News" to "n1", "News" to "n2", "Sports" to "s1")
        val new = playlist("News" to "n1", "News" to "n3", "Sports" to "s1", "Kids" to "k1", "Kids" to "k2")

        val changes = changesBetween(old, new, at = 5)

        assertEquals(listOf(GroupChange("Kids", listOf("Ch k1", "Ch k2"))), changes.newGroups)
        assertEquals(listOf(GroupChange("News", listOf("Ch n3"))), changes.added)
        assertEquals(listOf(GroupChange("News", listOf("Ch n2"))), changes.removed)
        assertTrue(changes.renamed.isEmpty())
    }

    @Test
    fun aGroupWithMostOfAGoneGroupsChannelsIsThatGroupRenamed() {
        val old = playlist("España | General" to "e1", "España | General" to "e2", "España | General" to "e3")
        val new = playlist("ES | General" to "e1", "ES | General" to "e2", "ES | General" to "e4")

        val changes = changesBetween(old, new, at = 5)

        assertEquals(mapOf("ES | General" to "España | General"), changes.renamed)
        assertTrue(changes.newGroups.isEmpty())
        assertEquals(listOf(GroupChange("ES | General", listOf("Ch e4"))), changes.added)
        assertEquals(listOf(GroupChange("ES | General", listOf("Ch e3"))), changes.removed)
    }

    @Test
    fun aGroupTakingChannelsFromOneStillThereIsNew() {
        val old = playlist("Sports" to "s1", "Sports" to "s2", "Sports" to "s3")
        val new = playlist("Sports" to "s1", "Sports 4K" to "s2", "Sports 4K" to "s3")

        val changes = changesBetween(old, new, at = 5)

        assertEquals(listOf("Sports 4K"), changes.newGroups.map { it.group })
        assertTrue(changes.renamed.isEmpty())
        assertTrue(changes.added.isEmpty())
        assertTrue(changes.removed.isEmpty())
    }

    @Test
    fun theSameChannelsChangeNothing() {
        val old = playlist("News" to "n1", "Sports" to "s1")
        assertTrue(changesBetween(old, playlist("News" to "n1", "Sports" to "s1"), at = 5).isEmpty)
    }

    @Test
    fun changesKeepThroughJson() {
        val changes = PlaylistChanges(
            at = 1_700_000_000_000,
            newGroups = listOf(GroupChange("Kids", listOf("Clan"), count = 12)),
            renamed = mapOf("ES | General" to "España | General"),
            added = listOf(GroupChange("News", listOf("24h", "BBC"))),
            removed = listOf(GroupChange("News", listOf("CNN"))),
        )
        assertEquals(changes, playlistChangesFromJson(playlistChangesToJson(changes)))
        assertNull(playlistChangesFromJson(null))
        assertNull(playlistChangesFromJson("not json"))
    }
}
