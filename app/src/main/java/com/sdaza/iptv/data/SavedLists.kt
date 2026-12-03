package com.sdaza.iptv.data

// The desktop app compiles Models.kt without this file, so the groups below stay out of its `when`s over GroupSel.

/** One of the viewer's own channel lists. */
data class ChannelListSel(val name: String) : GroupSel

/** The group menu's entry that names a new channel list rather than showing one. */
data object NewChannelList : GroupSel

/** The movies or shows saved from their details. */
data class SavedSel(val section: Section) : GroupSel

/** A channel list the viewer made, holding [channels] by [channelListKey], in the order they were added. */
data class ChannelList(val name: String, val channels: List<String> = emptyList())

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
