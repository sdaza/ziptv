package com.sdaza.iptv.data

import org.json.JSONArray
import org.json.JSONObject

// The desktop app compiles Models.kt without this file, so the groups below stay out of its `when`s over GroupSel.

/** One of the viewer's own channel lists. */
data class ChannelListSel(val name: String) : GroupSel

/** The group menu's entry that names a new channel list rather than showing one. */
data object NewChannelList : GroupSel

/** The movies or shows saved from their details. */
data class SavedSel(val section: Section) : GroupSel

/**
 * A channel list the viewer made, holding [channels] by [channelListKey], in the order they were added. [icon] is one
 * of [LIST_ICONS], or null for the plain list icon.
 */
data class ChannelList(
    val name: String,
    val channels: List<String> = emptyList(),
    val icon: String? = null,
)

/** The icons a list can wear, by the ids that are saved; the screens map them to drawings. */
val LIST_ICONS = listOf(
    "kids", "sports", "news", "film",
    "music", "star", "heart", "tv",
    "pets", "food", "travel", "games",
    "school", "home", "nature", "theater",
)

/** A movie or show saved for later. No stream address: the provider's login is part of it. */
data class SavedTitle(
    val section: Section,
    val id: String,
    val title: String,
    val image: String?,
    val rating: Double? = null,
    val extension: String = "mp4",
    val categoryId: String? = null,
    val categoryKey: String? = null,
    val savedAt: Long = 0,
) {
    val key: String get() = savedKey(section, id)
}

fun savedKey(section: Section, id: String): String = "${section.key}:$id"

const val MAX_LIST_NAME = 24

/** Names the group menu already has, which a list can't take. */
private val reservedNames = setOf("favorites", "recent", "all channels")

/** Keeps a channel in its lists while the provider changes addresses and passwords: its group and name. */
fun channelListKey(channel: Channel): String = "${channel.group}/${channel.name.trim().lowercase()}"

fun cleanListName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

/** Why [raw] can't name a new list among [lists], or null when it can. */
fun listNameError(lists: List<ChannelList>, raw: String): String? {
    val name = cleanListName(raw)
    return when {
        name.isEmpty() -> "Enter a name"
        name.length > MAX_LIST_NAME -> "Use at most $MAX_LIST_NAME characters"
        name.lowercase() in reservedNames -> "“$name” is already in the menu"
        lists.any { it.name.equals(name, ignoreCase = true) } -> "You already have a list called “$name”"
        else -> null
    }
}

/** [lists] with a new, empty one named [raw], or unchanged when that name can't be used. */
fun createList(lists: List<ChannelList>, raw: String): List<ChannelList> =
    if (listNameError(lists, raw) != null) lists else lists + ChannelList(cleanListName(raw))

fun deleteList(lists: List<ChannelList>, name: String): List<ChannelList> = lists.filterNot { it.name == name }

/** [lists] with [name] moved, the others keeping their order; unchanged when it can't move that way. */
fun moveList(lists: List<ChannelList>, name: String, move: Move): List<ChannelList> {
    val order = moveAmong(lists.map { it.name }, name, move) ?: return lists
    val byName = lists.associateBy { it.name }
    return order.map { byName.getValue(it) }
}

/** [lists] with [name] wearing [icon], an id of [LIST_ICONS], or the plain list icon for null or any other id. */
fun setListIcon(lists: List<ChannelList>, name: String, icon: String?): List<ChannelList> =
    lists.map { if (it.name == name) it.copy(icon = icon?.takeIf { id -> id in LIST_ICONS }) else it }

/** How the lists are kept in the preferences, and so in a backup: in the order they're shown. */
fun channelListsToJson(lists: List<ChannelList>): String {
    val array = JSONArray()
    lists.forEach { list ->
        val o = JSONObject().put("name", list.name).put("channels", JSONArray(list.channels))
        list.icon?.let { o.put("icon", it) }
        array.put(o)
    }
    return array.toString()
}

/** The lists [json] holds, in its order; a list saved before icons existed has none. */
fun channelListsFromJson(json: String?): List<ChannelList> = runCatching {
    val array = JSONArray(json ?: "[]")
    List(array.length()) { i ->
        val o = array.getJSONObject(i)
        val channels = o.optJSONArray("channels")
        ChannelList(
            name = o.getString("name"),
            channels = channels?.let { List(it.length()) { j -> it.getString(j) } }.orEmpty(),
            icon = o.optString("icon").takeIf { it in LIST_ICONS },
        )
    }
}.getOrDefault(emptyList())

fun addToList(lists: List<ChannelList>, name: String, key: String): List<ChannelList> =
    lists.map { if (it.name == name && key !in it.channels) it.copy(channels = it.channels + key) else it }

fun removeFromList(lists: List<ChannelList>, name: String, key: String): List<ChannelList> =
    lists.map { if (it.name == name) it.copy(channels = it.channels - key) else it }

/** Names of the lists holding [key]. */
fun listsHolding(lists: List<ChannelList>, key: String): List<String> =
    lists.filter { key in it.channels }.map { it.name }

/** [saved] with [title] taken off if it was on, or put first if it wasn't. */
fun toggleSaved(saved: List<SavedTitle>, title: SavedTitle): List<SavedTitle> =
    if (saved.any { it.key == title.key }) saved.filterNot { it.key == title.key } else listOf(title) + saved
