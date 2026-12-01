package com.sdaza.iptv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DragOrderTest {

    @Test
    fun lettingGoAfterAMoveGivesTheNewOrder() {
        val order = DragOrder(listOf("a", "b", "c"))
        order.pickUp("c")
        order.move(2, 0)
        assertEquals(listOf("c", "a", "b"), order.items)
        assertEquals(listOf("c", "a", "b"), order.letGo())
        assertEquals(listOf("a", "b", "c"), order.items)
        assertNull(order.dragged)
    }

    @Test
    fun lettingGoInPlaceIsNotADrop() {
        val order = DragOrder(listOf("a", "b"))
        order.pickUp("a")
        order.move(0, 5)
        assertNull(order.letGo())
        order.pickUp("b")
        assertNull(order.letGo())
    }
}
