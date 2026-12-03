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

    private fun lists(vararg names: String) = names.fold(emptyList<ChannelList>()) { all, n -> createList(all, n) }

    private fun List<ChannelList>.names() = map { it.name }

    @Test
    fun movesAListUpAndDown() {
        val all = lists("Kids", "Sports", "News")
        assertEquals(listOf("Sports", "Kids", "News"), moveList(all, "Sports", Move.Up).names())
        assertEquals(listOf("Kids", "News", "Sports"), moveList(all, "Sports", Move.Down).names())
        assertEquals(listOf("News", "Kids", "Sports"), moveList(all, "News", Move.Top).names())
        assertEquals(listOf("Sports", "News", "Kids"), moveList(all, "Kids", Move.Bottom).names())
        assertEquals(all, moveList(all, "Kids", Move.Up))
        assertEquals(all, moveList(all, "News", Move.Down))
        assertEquals(all, moveList(all, "Missing", Move.Up))
    }

    @Test
    fun twoListsCanSwapAndKeepWhatTheyHold() {
        val key = channelListKey(channel("Disney", "Kids"))
        var all = addToList(setListIcon(lists("Kids", "Sports"), "Kids", "kids"), "Kids", key)
        all = moveList(all, "Kids", Move.Down)
        assertEquals(listOf("Sports", "Kids"), all.names())
        assertEquals(ChannelList("Kids", listOf(key), "kids"), all.last())
        all = moveList(all, "Kids", Move.Up)
        assertEquals(listOf("Kids", "Sports"), all.names())
    }

    @Test
    fun deletingAListKeepsTheOthersInOrderWithTheirIcons() {
        val all = setListIcon(setListIcon(lists("A", "B", "C", "D"), "B", "film"), "D", "music")
        val moved = moveList(all, "D", Move.Top)
        assertEquals(listOf("D", "A", "B", "C"), moved.names())
        val left = deleteList(moved, "A")
        assertEquals(listOf("D", "B", "C"), left.names())
        assertEquals(listOf("music", "film", null), left.map { it.icon })
    }

    @Test
    fun anIconIsKeptOrClearedAndOnlyKnownOnesTake() {
        var all = setListIcon(lists("Kids"), "Kids", "heart")
        assertEquals("heart", all.single().icon)
        assertEquals(all, setListIcon(all, "Other", "film"))
        all = setListIcon(all, "Kids", "not-an-icon")
        assertNull(all.single().icon)
        all = setListIcon(setListIcon(all, "Kids", "sports"), "Kids", null)
        assertNull(all.single().icon)
        assertTrue(LIST_ICONS.isNotEmpty() && LIST_ICONS.distinct() == LIST_ICONS)
    }

    @Test
    fun addingAndRemovingChannelsKeepsOrderAndIcon() {
        val key = channelListKey(channel("Disney", "Kids"))
        var all = setListIcon(lists("Kids", "Sports"), "Sports", "sports")
        all = moveList(all, "Sports", Move.Top)
        all = removeFromList(addToList(all, "Kids", key), "Kids", key)
        assertEquals(listOf("Sports", "Kids"), all.names())
        assertEquals("sports", all.first().icon)
    }

    @Test
    fun orderAndIconsRoundTripThroughThePreferences() {
        val key = channelListKey(channel("Disney", "Kids"))
        var all = setListIcon(setListIcon(lists("Kids", "Sports", "News"), "Kids", "kids"), "News", "news")
        all = moveList(addToList(all, "Kids", key), "News", Move.Top)
        val back = channelListsFromJson(channelListsToJson(all))
        assertEquals(all, back)
        assertEquals(listOf("News", "Kids", "Sports"), back.names())
        assertEquals(listOf("news", "kids", null), back.map { it.icon })
    }

    @Test
    fun listsSavedBeforeIconsStillLoadInOrder() {
        val old = """[{"name":"Kids","channels":["Kids/a"]},{"name":"Sports","channels":[]}]"""
        assertEquals(listOf(ChannelList("Kids", listOf("Kids/a")), ChannelList("Sports")), channelListsFromJson(old))
        assertEquals(emptyList<ChannelList>(), channelListsFromJson(null))
        assertEquals(emptyList<ChannelList>(), channelListsFromJson("not json"))
        assertNull(channelListsFromJson("""[{"name":"A","icon":"gone"}]""").single().icon)
    }

    @Test
    fun orderAndIconsSurviveABackup() {
        val all = setListIcon(moveList(lists("Kids", "Sports"), "Sports", Move.Up), "Sports", "sports")
        val text = writeBackup(mapOf("channelLists" to channelListsToJson(all)), false, "3.8.1", 0L)
        val restored = readBackup(text).values["channelLists"] as String
        assertEquals(all, channelListsFromJson(restored))
    }
}
