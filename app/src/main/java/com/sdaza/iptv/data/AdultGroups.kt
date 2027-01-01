package com.sdaza.iptv.data

/** Words that mark a group or category as adult. "Sex" and "adult" only as words: not Sussex, Adult Swim. */
private val ADULT = Regex(
    listOf(
        "xxx",
        "porn",
        "nutflix",
        "playboy",
        "hustler",
        "brazzers",
        "dorcel",
        "only\\s*fans",
        "hentai",
        "nsfw",
        "er[oó]ti[ck]",
        "(?<!\\p{L})adult(?!\\s*(swim|anim))",
        "(?<!\\p{L})sex[oy]?(?!\\p{L})",
        "(?<![\\d+])18\\s*\\+",
        "\\+\\s*18(?!\\d)",
        "erwachsen",
        "doros[łl]",
        "yeti[sş]kin",
        "взросл",
        "эрот",
    ).joinToString("|"),
    RegexOption.IGNORE_CASE,
)

/** Adult groups and categories start out blocked. */
fun looksAdult(name: String): Boolean = ADULT.containsMatchIn(name)

/** Live groups keep their existing visibility when adult categories are hidden. */
fun adultVodKeys(adultKeys: Collection<String>) = adultKeys.filter { groupKeyName(it) != it }
