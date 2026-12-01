package com.sdaza.iptv.data

import java.io.Writer

/** Writes a playlist back as M3U that [M3uParser] reads without loss; used as the on-device channel cache. */
object M3uWriter {

    fun write(playlist: Playlist, out: Writer) {
        out.append("#EXTM3U")
        playlist.epgUrl?.let { attribute(out, "url-tvg", it) }
        playlist.serverTimeZone?.let { attribute(out, M3uParser.SERVER_TIME_ZONE, it) }
        out.append('\n')
        for (c in playlist.channels) {
            out.append("#EXTINF:-1")
            attribute(out, "tvg-chno", c.number.toString())
            c.tvgId?.let { attribute(out, "tvg-id", it) }
            c.tvgName?.let { attribute(out, "tvg-name", it) }
            c.logo?.let { attribute(out, "tvg-logo", it) }
            attribute(out, "group-title", c.group)
            if (c.catchupDays > 0) {
                attribute(out, "catchup-days", c.catchupDays.toString())
                c.catchupType?.let { attribute(out, "catchup", it) }
                c.catchupSource?.let { attribute(out, "catchup-source", it) }
            }
            out.append(',').append(singleLine(c.name)).append('\n')
            c.userAgent?.let { out.append("#EXTVLCOPT:http-user-agent=").append(singleLine(it)).append('\n') }
            c.referrer?.let { out.append("#EXTVLCOPT:http-referrer=").append(singleLine(it)).append('\n') }
            out.append(singleLine(c.url)).append('\n')
        }
    }

    private fun attribute(out: Writer, key: String, value: String) {
        out.append(' ').append(key).append("=\"").append(singleLine(value).replace('"', '\'')).append('"')
    }

    private fun singleLine(value: String) = value.replace('\n', ' ').replace('\r', ' ')
}
