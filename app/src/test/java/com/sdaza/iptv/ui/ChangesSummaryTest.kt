package com.sdaza.iptv.ui

import com.sdaza.iptv.data.GroupChange
import com.sdaza.iptv.data.PlaylistChanges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChangesSummaryTest {

    private val changes = PlaylistChanges(
        at = 0,
        newGroups = listOf(GroupChange("Live | Champions", listOf("UCL 1"), count = 12)),
        added = listOf(GroupChange("News", listOf("24h", "BBC")), GroupChange("Argentina", listOf("TN"))),
        removed = listOf(GroupChange("News", listOf("CNN")), GroupChange("Argentina", listOf("C5N", "A24"))),
    )

    @Test
    fun onlyTheGroupsShownCount() {
        assertEquals(
            "2 new, 1 removed in your groups · 1 new group, hidden",
            changesSummary(changes, hidden = setOf("Argentina", "Live | Champions"), blocked = emptySet()),
        )
    }

    @Test
    fun blockedGroupsAreNotTheViewers() {
        assertEquals(
            "1 new, 2 removed in your groups · 1 new group",
            changesSummary(changes, hidden = emptySet(), blocked = setOf("News")),
        )
    }

    @Test
    fun changesOnlyInHiddenGroupsAreNothingToTell() {
        val hidden = setOf("News", "Argentina")
        assertNull(changesSummary(changes.copy(newGroups = emptyList()), hidden, blocked = emptySet()))
    }
}
