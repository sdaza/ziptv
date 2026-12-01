package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderingTest {

    @Test
    fun savedOrderComesFirstAndNewItemsKeepProviderOrder() {
        val provider = listOf("a", "b", "c", "d", "e")
        val ordered = applyOrder(provider, listOf("d", "b", "gone")) { it }
        assertEquals(listOf("d", "b", "a", "c", "e"), ordered)
    }

    @Test
    fun emptyOrderKeepsTheListAsIs() {
        val provider = listOf("x", "y")
        assertEquals(provider, applyOrder(provider, emptyList()) { it })
    }

    @Test
    fun duplicateKeysStayTogetherInStableOrder() {
        val items = listOf("A" to 1, "B" to 2, "A" to 3)
        val ordered = applyOrder(items, listOf("B", "A")) { it.first }
        assertEquals(listOf("B" to 2, "A" to 1, "A" to 3), ordered)
    }

    @Test
    fun movesStayInsideTheList() {
        assertEquals(0, Move.Top.target(3, 5))
        assertEquals(2, Move.Up.target(3, 5))
        assertEquals(0, Move.Up.target(0, 5))
        assertEquals(4, Move.Down.target(3, 5))
        assertEquals(5, Move.Down.target(5, 5))
        assertEquals(5, Move.Bottom.target(3, 5))
    }

    @Test
    fun movingAmongShownItemsKeepsHiddenOnesInPlace() {
        val all = listOf("A", "h1", "B", "C", "h2", "D")
        val shown = { s: String -> !s.startsWith("h") }
        assertEquals(listOf("D", "h1", "A", "B", "h2", "C"), moveAmong(all, "D", Move.Top, shown))
        assertEquals(listOf("B", "h1", "A", "C", "h2", "D"), moveAmong(all, "A", Move.Down, shown))
        assertEquals(listOf("A", "B", "C", "h2", "D", "h1"), moveAmong(all, "h1", Move.Bottom))
        assertNull(moveAmong(all, "A", Move.Up, shown))
        assertNull(moveAmong(all, "h1", Move.Top, shown))
    }

    @Test
    fun draggedOrderOfShownItemsKeepsHiddenOnesInPlace() {
        val all = listOf("A", "h1", "B", "C", "h2", "D")
        val shown = { s: String -> !s.startsWith("h") }
        assertEquals(listOf("D", "h1", "C", "B", "h2", "A"), placeAmong(all, listOf("D", "C", "B", "A"), shown))
        assertEquals(listOf("h2", "A", "B", "C", "h1", "D"), placeAmong(all, listOf("h2", "A", "B", "C", "h1", "D")))
        assertNull(placeAmong(all, listOf("D", "C", "B"), shown))
        assertNull(placeAmong(all, listOf("D", "C", "B", "X"), shown))
    }

    @Test
    fun namesSortByValueIgnoringCaseAndAccents() {
        val names = listOf("Sport 10", "sport 2", "Zeta", "Árbol", "Sport 1", "apple", "24h News", "Sport 02")
        assertEquals(
            listOf("24h News", "apple", "Árbol", "Sport 1", "sport 2", "Sport 02", "Sport 10", "Zeta"),
            sortedByName(names) { it },
        )
    }

    @Test
    fun playlistChangesAreCountedByUrl() {
        fun playlist(vararg urls: String) = Playlist(
            urls.mapIndexed { i, url -> Channel(i, i + 1, "Channel $i", url, null, "News", null, null, null, null) },
            epgUrl = null,
        )
        assertEquals(2 to 1, playlist("a", "b", "c", "d").changesSince(playlist("a", "b", "x")))
        assertEquals(0 to 0, playlist("a", "b").changesSince(playlist("b", "a")))
    }
}
