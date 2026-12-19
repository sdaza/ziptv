package com.sdaza.iptv.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * The on-device copy of the channels, read at every start. It keeps each channel as the app holds it, short names
 * included, so opening the app only reads the fields back instead of parsing M3U text and working the names out
 * again. Bump [VERSION] whenever what it stores, or how short names are made, changes: an older file is then ignored
 * and the channels are downloaded again.
 */
object ChannelCache {

    private const val MAGIC = 0x7A747663 // "ztvc"
    private const val VERSION = 1
    private const val MAX_STRING = 1 shl 20

    fun write(playlist: Playlist, out: DataOutputStream) {
        out.writeInt(MAGIC)
        out.writeInt(VERSION)
        out.writeNullable(playlist.epgUrl)
        out.writeNullable(playlist.serverTimeZone)
        // Groups repeat across thousands of channels: each is written once and referred to by its place.
        val groups = playlist.groups
        val groupIndex = groups.withIndex().associate { (i, g) -> g to i }
        out.writeInt(groups.size)
        groups.forEach { out.writeString(it) }
        out.writeInt(playlist.channels.size)
        for (c in playlist.channels) {
            out.writeInt(c.number)
            out.writeString(c.name)
            out.writeString(c.url)
            out.writeNullable(c.logo)
            out.writeInt(groupIndex.getValue(c.group))
            out.writeNullable(c.tvgId)
            out.writeNullable(c.tvgName)
            out.writeNullable(c.userAgent)
            out.writeNullable(c.referrer)
            out.writeInt(c.catchupDays)
            out.writeNullable(c.catchupType)
            out.writeNullable(c.catchupSource)
            out.writeNullable(c.shortName.takeIf { it != c.name })
        }
    }

    /** The playlist [write] stored, or null when the file is from another version of the app. */
    fun read(input: DataInputStream): Playlist? {
        if (input.readInt() != MAGIC || input.readInt() != VERSION) return null
        val epgUrl = input.readNullable()
        val serverTimeZone = input.readNullable()
        val groups = Array(input.readInt()) { input.readString() }
        val count = input.readInt()
        val channels = ArrayList<Channel>(count)
        for (index in 0 until count) {
            val number = input.readInt()
            val name = input.readString()
            channels += Channel(
                index = index,
                number = number,
                name = name,
                url = input.readString(),
                logo = input.readNullable(),
                group = groups.getOrNull(input.readInt()) ?: throw IOException("Damaged channel cache"),
                tvgId = input.readNullable(),
                tvgName = input.readNullable(),
                userAgent = input.readNullable(),
                referrer = input.readNullable(),
                catchupDays = input.readInt(),
                catchupType = input.readNullable(),
                catchupSource = input.readNullable(),
                shortName = input.readNullable() ?: name,
            )
        }
        return Playlist(channels, epgUrl, serverTimeZone)
    }

    // writeUTF stops at 64 KB, which a provider's URL could in theory pass; these take any length.
    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataOutputStream.writeNullable(value: String?) {
        if (value == null) writeInt(-1) else writeString(value)
    }

    private fun DataInputStream.readString(): String = readNullable() ?: throw IOException("Damaged channel cache")

    private fun DataInputStream.readNullable(): String? {
        val size = readInt()
        if (size < 0) return null
        if (size > MAX_STRING) throw IOException("Damaged channel cache")
        val bytes = ByteArray(size)
        readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }
}
