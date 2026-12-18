package com.sdaza.iptv.data

import java.text.Normalizer

/**
 * Sorts [items] by the user's saved [order] of keys. Items the order doesn't mention (for example
 * channels the provider added later) keep their original relative order after the ordered ones.
 */
fun <T> applyOrder(items: List<T>, order: List<String>, key: (T) -> String): List<T> {
    if (order.isEmpty() || items.isEmpty()) return items
    val rank = HashMap<String, Int>(order.size * 2)
    order.forEachIndexed { i, k -> rank.putIfAbsent(k, i) }
    val (known, unknown) = items.partition { key(it) in rank }
    return known.sortedBy { rank.getValue(key(it)) } + unknown
}

enum class Move { Top, Up, Down, Bottom }

/** Index an item at [from] lands on in a list whose last index is [last]. */
fun Move.target(from: Int, last: Int): Int = when (this) {
    Move.Top -> 0
    Move.Up -> from - 1
    Move.Down -> from + 1
    Move.Bottom -> last
}.coerceIn(0, maxOf(last, 0))

/**
 * Moves [item] among the entries of [all] that are [listed] (for example the groups on screen); the others keep
 * their places. Returns null when the item can't move that way.
 */
fun <T> moveAmong(all: List<T>, item: T, move: Move, listed: (T) -> Boolean = { true }): List<T>? {
    val shown = all.filter(listed)
    val from = shown.indexOf(item)
    if (from < 0) return null
    val to = move.target(from, shown.lastIndex)
    if (to == from) return null
    return placeAmong(all, shown.toMutableList().apply { add(to, removeAt(from)) }, listed)
}

/**
 * Puts [shown], a new order of the entries of [all] that are [listed], back among the others, which keep their places.
 * Returns null when [shown] isn't exactly those entries (the list changed meanwhile).
 */
fun <T> placeAmong(all: List<T>, shown: List<T>, listed: (T) -> Boolean = { true }): List<T>? {
    val slots = all.filter(listed)
    if (slots.size != shown.size || slots.toSet() != shown.toSet()) return null
    val next = shown.iterator()
    return all.map { if (listed(it)) next.next() else it }
}

/** How channel lists are sorted: as the provider or the viewer ordered them, by name, or the latest watched first. */
enum class ChannelSort { Default, Name, LastWatched }

/** How movies and shows are sorted: as the provider listed them, best rated first, newest first, or by name. */
enum class VodSort { Default, Rating, Added, Name }

/** [items] sorted as [sort] says. Titles without a rating or date go last, in the provider's order. */
fun <T> sortedVod(
    items: List<T>,
    sort: VodSort,
    name: (T) -> String,
    rating: (T) -> Double?,
    added: (T) -> Long?,
): List<T> = when (sort) {
    VodSort.Default -> items
    VodSort.Rating -> items.sortedByDescending { rating(it) ?: Double.NEGATIVE_INFINITY }
    VodSort.Added -> items.sortedByDescending { added(it) ?: Long.MIN_VALUE }
    VodSort.Name -> sortedByName(items, name)
}

/** Sorts by name the way people read lists: ignoring case and accents, numbers by value ("Sport 2" before "Sport 10"). */
fun <T> sortedByName(items: List<T>, name: (T) -> String): List<T> =
    items.map { it to foldName(name(it)) }
        .sortedWith { a, b -> compareNatural(a.second, b.second) }
        .map { it.first }

/** Where each of [items] comes when they're sorted by name, by its place in [items]. */
fun <T> nameRanks(items: List<T>, name: (T) -> String): IntArray {
    val ranks = IntArray(items.size)
    sortedByName(items.indices.toList()) { name(items[it]) }.forEachIndexed { rank, i -> ranks[i] = rank }
    return ranks
}

/**
 * Sorts [channels] by their [ranks], by [Channel.index], keeping the order of equal ones; channels without a rank go
 * last. Packed into plain numbers, thousands of channels sort without a comparator or boxing.
 */
fun sortedByRank(channels: List<Channel>, ranks: IntArray): List<Channel> {
    val keys = LongArray(channels.size) { i ->
        (ranks.getOrElse(channels[i].index) { Int.MAX_VALUE }.toLong() shl 32) or i.toLong()
    }
    keys.sort()
    return List(keys.size) { channels[keys[it].toInt()] }
}

private val accents = Regex("""\p{Mn}+""")

private fun foldName(name: String): String {
    val trimmed = name.trim()
    if (trimmed.all { it < '\u0080' }) return trimmed.lowercase()
    return Normalizer.normalize(trimmed, Normalizer.Form.NFD).replace(accents, "").lowercase()
}

private fun compareNatural(a: String, b: String): Int {
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        if (a[i].isAsciiDigit() && b[j].isAsciiDigit()) {
            while (i < a.length && a[i] == '0') i++
            while (j < b.length && b[j] == '0') j++
            val startA = i
            val startB = j
            while (i < a.length && a[i].isAsciiDigit()) i++
            while (j < b.length && b[j].isAsciiDigit()) j++
            val lengthA = i - startA
            if (lengthA != j - startB) return lengthA - (j - startB)
            for (k in 0 until lengthA) {
                if (a[startA + k] != b[startB + k]) return a[startA + k] - b[startB + k]
            }
        } else {
            if (a[i] != b[j]) return a[i] - b[j]
            i++
            j++
        }
    }
    return (a.length - i) - (b.length - j)
}

private fun Char.isAsciiDigit() = this in '0'..'9'
