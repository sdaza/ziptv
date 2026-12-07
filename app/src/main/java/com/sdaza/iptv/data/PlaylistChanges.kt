package com.sdaza.iptv.data

import org.json.JSONArray
import org.json.JSONObject

/** Channels of [group], by name, that an update added or removed; [count] can be more than [names] keeps. */
data class GroupChange(val group: String, val names: List<String>, val count: Int = names.size)

/**
 * What a channel update brought, [at] when it came: [newGroups], groups [renamed] (new name to old), and the channels
 * [added] to and [removed] from the groups there were already, under their names now.
 */
data class PlaylistChanges(
    val at: Long,
    val newGroups: List<GroupChange> = emptyList(),
    val renamed: Map<String, String> = emptyMap(),
    val added: List<GroupChange> = emptyList(),
    val removed: List<GroupChange> = emptyList(),
) {
    val isEmpty: Boolean get() = newGroups.isEmpty() && renamed.isEmpty() && added.isEmpty() && removed.isEmpty()
}

/**
 * What [new] changes from [old], channels matched by stream URL. A group [old] didn't have is one of its groups renamed
 * when that group is gone and at least half of the new one's channels were in it.
 */
fun changesBetween(old: Playlist, new: Playlist, at: Long): PlaylistChanges {
    val renamed = LinkedHashMap<String, String>()
    val newGroups = ArrayList<GroupChange>()
    for ((group, channels) in new.byGroup) {
        if (group in old.byGroup) continue
        val from = channels.mapNotNull { old.byUrl[it.url]?.group }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
        if (from != null && from.key !in new.byGroup && from.value * 2 >= channels.size) {
            renamed[group] = from.key
        } else {
            newGroups += channels.change(group)
        }
    }
    val brandNew = newGroups.mapTo(HashSet()) { it.group }
    val nowCalled = renamed.entries.associate { (now, was) -> was to now }
    val added = new.channels.filter { it.url !in old.byUrl && it.group !in brandNew }.changes { it.group }
    val removed = old.channels.filter { it.url !in new.byUrl }.changes { nowCalled[it.group] ?: it.group }
    return PlaylistChanges(at, newGroups, renamed, added, removed)
}

private fun List<Channel>.change(group: String) = GroupChange(group, take(MAX_NAMES).map { it.name }, size)

private fun List<Channel>.changes(group: (Channel) -> String): List<GroupChange> =
    groupBy(group).map { (name, channels) -> channels.change(name) }

/** Names kept of each group's channels; the rest are only counted. */
private const val MAX_NAMES = 40

fun playlistChangesToJson(changes: PlaylistChanges): String = JSONObject()
    .put("at", changes.at)
    .put("newGroups", groupChangesToJson(changes.newGroups))
    .put("renamed", JSONObject(changes.renamed))
    .put("added", groupChangesToJson(changes.added))
    .put("removed", groupChangesToJson(changes.removed))
    .toString()

/** The changes [json] holds; null for none. */
fun playlistChangesFromJson(json: String?): PlaylistChanges? = runCatching {
    val o = JSONObject(json ?: return null)
    val renamed = o.optJSONObject("renamed")
    PlaylistChanges(
        at = o.getLong("at"),
        newGroups = groupChangesFromJson(o.optJSONArray("newGroups")),
        renamed = renamed?.let { r -> r.keys().asSequence().associateWith { r.getString(it) } }.orEmpty(),
        added = groupChangesFromJson(o.optJSONArray("added")),
        removed = groupChangesFromJson(o.optJSONArray("removed")),
    )
}.getOrNull()

private fun groupChangesToJson(changes: List<GroupChange>) = JSONArray().apply {
    changes.forEach { change ->
        put(JSONObject().put("group", change.group).put("names", JSONArray(change.names)).put("count", change.count))
    }
}

private fun groupChangesFromJson(array: JSONArray?): List<GroupChange> =
    if (array == null) {
        emptyList()
    } else {
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            val names = o.getJSONArray("names")
            GroupChange(o.getString("group"), List(names.length()) { names.getString(it) }, o.getInt("count"))
        }
    }
