package com.sdaza.iptv.data

/**
 * Providers often repeat a group's name in front of its channels: `LIVE | LA LIGA SHOW: LA LIGA 05` in the group
 * `LIVE | LA LIGA SHOW`, `❄ OnePlay Home Alone` in `24/7 | Christmas OnePlay ❄️`, or just a tag, as in `UK: News 3`,
 * `CHL: MEGA`, `ES| La 1` and `[ES] La 1`. Under the group's heading that's noise, and on a TV it's what pushes the
 * name off the row.
 *
 * What a name starts with is dropped, in two ways: the words of its group's name, or else a short tag before a
 * separator. It only happens for the names of a group when most of them start the same way: a channel called
 * `24/7: Bluey` keeps its name, because nothing else in its group starts that way.
 */
internal fun withShortNames(channels: List<Channel>): List<Channel> {
    val words = HashMap<String, Set<String>>()
    val cuts = ArrayList<Tag?>(channels.size)
    val byGroup = HashMap<String, MutableList<Tag?>>()
    for (channel in channels) {
        val groupWords = words.getOrPut(channel.group) { wordsOf(channel.group) }
        val cut = cutGroupWords(channel.name, groupWords) ?: splitTag(channel.name)
        cuts += cut
        byGroup.getOrPut(channel.group) { ArrayList() } += cut
    }
    val common = HashMap<String, String>()
    for ((group, found) in byGroup) {
        val counts = HashMap<String, Int>()
        for (cut in found) if (cut != null) counts.merge(cut.key, 1, Int::plus)
        val best = counts.maxByOrNull { it.value } ?: continue
        // At least two channels, and three in four of the group.
        if (best.value >= MIN_TAGGED && best.value * 4 >= found.size * 3) common[group] = best.key
    }
    if (common.isEmpty()) return channels
    return channels.mapIndexed { i, channel ->
        val cut = cuts[i]
        if (cut != null && common[channel.group] == cut.key) channel.copy(shortName = cut.rest) else channel
    }
}

/** [text] is what was cut off the front of a name, and [rest] what's left. */
internal class Tag(val text: String, val rest: String) {
    val key: String get() = text.lowercase()
}

/**
 * [name] without its leading words that are words of the group's name, and the separator after them: `La Liga 05:
 * Real Madrid` is `05: Real Madrid` in `LIVE | LA LIGA SHOW`. A colon after those words ends it, so what follows it
 * stays. Null when the name doesn't start with such a word, or nothing readable would be left.
 */
internal fun cutGroupWords(name: String, groupWords: Set<String>): Tag? {
    if (groupWords.isEmpty()) return null
    val used = ArrayList<String>()
    val ends = ArrayList<Int>()
    var i = 0
    val n = name.length
    while (i < n) {
        val c = name[i]
        if (!c.isLetterOrDigit()) {
            if (c == ':' && used.isNotEmpty()) break
            i++
            continue
        }
        var j = i
        while (j < n && name[j].isLetterOrDigit()) j++
        val word = name.substring(i, j).lowercase()
        if (word !in groupWords) break
        used += word
        ends += j
        i = j
    }
    // If too little is left (`UK News 3 SD` in `UK | News` would be `3 SD`), take back words until there's a name.
    var k = used.size
    while (k > 0) {
        val rest = name.substring(ends[k - 1]).trimStart { it.isWhitespace() || it in SEPARATORS }.trim()
        if (hasRealWord(rest)) return Tag(used.take(k).joinToString(" "), rest)
        k--
    }
    return null
}

/** The words of a group's name, lowercase, without the numbers (`24/7`). */
internal fun wordsOf(group: String): Set<String> {
    val found = HashSet<String>()
    var i = 0
    while (i < group.length) {
        if (!group[i].isLetterOrDigit()) {
            i++
            continue
        }
        var j = i
        while (j < group.length && group[j].isLetterOrDigit()) j++
        val word = group.substring(i, j).lowercase()
        if (word.any { it.isLetter() }) found += word
        i = j
    }
    return found
}

/** A name needs a word of three letters or more that isn't just a quality mark. */
private fun hasRealWord(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        if (!text[i].isLetter()) {
            i++
            continue
        }
        var j = i
        while (j < text.length && text[j].isLetter()) j++
        if (j - i >= 3 && text.substring(i, j).lowercase() !in QUALITY) return true
        i = j
    }
    return false
}

/**
 * The leading tag of [name] and what follows it, for `TAG: name`, `TAG| name`, `|TAG| name`, `[TAG] name` and
 * `TAG - name`. Null when it doesn't start that way, or the tag is long enough to be part of the name.
 */
internal fun splitTag(name: String): Tag? {
    if (name.isEmpty()) return null
    val open = name[0]
    val start = if (open == '|' || open == '[') 1 else 0
    val limit = minOf(name.length, start + MAX_TAG + 1)
    var end = -1
    var after = -1
    for (i in start until limit) {
        val c = name[i]
        if (c == ':' || c == '|' || (open == '[' && c == ']')) {
            end = i
            after = i + 1
            break
        }
        if (c == '-' && i > start && name[i - 1] == ' ' && i + 1 < name.length && name[i + 1] == ' ') {
            end = i - 1
            after = i + 2
            break
        }
    }
    if (end < 0) return null
    val text = name.substring(start, end).trim()
    val rest = name.substring(after).trim()
    if (text.isEmpty() || rest.isEmpty() || text.length > MAX_TAG) return null
    return Tag(text, rest)
}

private const val MAX_TAG = 12
private const val MIN_TAGGED = 2
private const val SEPARATORS = ":|-–—·•>/"
private val QUALITY = setOf("fhd", "uhd")
