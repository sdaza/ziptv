package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedListsTest {
    private fun channel(name: String, group: String) =
        Channel(0, 0, name, "http://example.test/$name", null, group, null, null, null, null)

    @Test
    fun createsAListWithACleanName() {
        val lists = createList(emptyList(), "  Kids   TV ")
        assertEquals(listOf(ChannelList("Kids TV")), lists)
    }

    @Test
    fun rejectsEmptyTakenAndLongNames() {
        val lists = listOf(ChannelList("Kids"))
        assertNotNull(listNameError(lists, "   "))
        assertNotNull(listNameError(lists, "kids"))
        assertNotNull(listNameError(lists, "Favorites"))
        assertNotNull(listNameError(lists, "x".repeat(MAX_LIST_NAME + 1)))
        assertNull(listNameError(lists, "Sports"))
        assertEquals(lists, createList(lists, ""))
    }

    @Test
    fun addsAndRemovesChannels() {
        val key = channelListKey(channel("Cartoon Net ", "Kids"))
        assertEquals("Kids/cartoon net", key)
        var lists = createList(emptyList(), "Kids")
        lists = addToList(lists, "Kids", key)
        lists = addToList(lists, "Kids", key)
        assertEquals(listOf(key), lists.single().channels)
        lists = removeFromList(lists, "Kids", key)
        assertTrue(lists.single().channels.isEmpty())
    }

    @Test
    fun aChannelCanBeInTwoLists() {
        val key = channelListKey(channel("Disney", "Kids"))
        var lists = createList(createList(emptyList(), "Kids"), "Weekend")
        lists = addToList(addToList(lists, "Kids", key), "Weekend", key)
        assertEquals(listOf("Kids", "Weekend"), listsHolding(lists, key))
        lists = removeFromList(lists, "Kids", key)
        assertEquals(listOf("Weekend"), listsHolding(lists, key))
    }

    @Test
    fun deletingAListLeavesTheOthers() {
        val key = channelListKey(channel("Disney", "Kids"))
        val lists = addToList(createList(createList(emptyList(), "Kids"), "Weekend"), "Weekend", key)
        assertEquals(listOf(ChannelList("Weekend", listOf(key))), deleteList(lists, "Kids"))
    }

    @Test
    fun togglesSavedTitles() {
        val movie = SavedTitle(Section.Movies, "7", "Up", null)
        val show = SavedTitle(Section.Shows, "7", "Bluey", null)
        var saved = toggleSaved(emptyList(), movie)
        saved = toggleSaved(saved, show)
        assertEquals(listOf(show, movie), saved)
        assertEquals(listOf(show), toggleSaved(saved, movie))
    }
}
