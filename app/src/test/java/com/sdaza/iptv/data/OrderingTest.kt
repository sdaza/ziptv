package com.sdaza.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderingTest {

    private data class Title(val name: String, val rating: Double?, val added: Long?)

    private val titles = listOf(
        Title("b", 7.0, 300),
        Title("C", null, 100),
        Title("a", 9.0, null),
        Title("d", 7.0, 200),
    )

    private fun sorted(sort: VodSort) = sortedVod(titles, sort, { it.name }, { it.rating }, { it.added }).map { it.name }

    @Test
    fun vodSortsKeepUnknownsLastInProviderOrder() {
        assertEquals(listOf("b", "C", "a", "d"), sorted(VodSort.Default))
        assertEquals(listOf("a", "b", "d", "C"), sorted(VodSort.Rating))
        assertEquals(listOf("b", "d", "C", "a"), sorted(VodSort.Added))
        assertEquals(listOf("a", "b", "C", "d"), sorted(VodSort.Name))
    }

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
    fun numbersCompareByValueWhateverTheirZeros() {
        val names = listOf("Box 10", "Box 007", "Box 0", "Box", "Box 9", "Box 00", "Box 1 4K", "Box 1")
        assertEquals(
            listOf("Box", "Box 0", "Box 00", "Box 1", "Box 1 4K", "Box 007", "Box 9", "Box 10"),
            sortedByName(names) { it },
        )
    }

    @Test
    fun nameRanksPlaceEachItemWhereSortingByNamePutsIt() {
        val names = listOf("Sport 10", "apple", "Sport 2", "Árbol")
        val ranks = nameRanks(names) { it }
        assertEquals(listOf(3, 0, 2, 1), ranks.toList())
        assertEquals(sortedByName(names) { it }, names.indices.sortedBy { ranks[it] }.map { names[it] })
        assertEquals(0, nameRanks(emptyList<String>()) { it }.size)
    }

    @Test
    fun channelsSortByRankKeepingTiesInOrder() {
        val channels = listOf("d", "a", "c", "b", "x").mapIndexed { i, name ->
            Channel(i, i + 1, name, "url$i", null, "News", null, null, null, null)
        }
        val ranks = intArrayOf(2, 0, 1, 0)
        assertEquals(listOf("a", "b", "c", "d", "x"), sortedByRank(channels, ranks).map { it.name })
        assertEquals(listOf("c", "d"), sortedByRank(listOf(channels[0], channels[2]), ranks).map { it.name })
        assertEquals(emptyList<Channel>(), sortedByRank(emptyList(), ranks))
    }
}
