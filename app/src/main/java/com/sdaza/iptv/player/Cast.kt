package com.sdaza.iptv.player

import android.content.Context
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions
import com.google.android.gms.cast.framework.media.NotificationOptions
import com.sdaza.iptv.MainActivity

/** Casting goes to Google's default receiver, which plays a stream from its URL. */
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions = CastOptions.Builder()
        .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
        .setCastMediaOptions(
            CastMediaOptions.Builder()
                .setNotificationOptions(
                    NotificationOptions.Builder().setTargetActivityClassName(MainActivity::class.java.name).build(),
                )
                .build(),
        )
        .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

/**
 * The URL a Chromecast plays [url] from. It plays HLS but not a bare MPEG-TS stream, and Xtream servers give live
 * channels and recordings as either, from the same path.
 */
internal fun castUrl(url: String): String {
    val m = XTREAM_TS.matchEntire(url) ?: return url
    return "${m.groupValues[1]}.m3u8${m.groupValues[2]}"
}

/** The MIME type a Chromecast is told the stream at [url] has. */
internal fun castContentType(url: String): String =
    when (url.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "").lowercase()) {
        "m3u8", "m3u" -> "application/x-mpegURL"
        "mpd" -> "application/dash+xml"
        "ts" -> "video/mp2t"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "mp3" -> "audio/mpeg"
        "aac" -> "audio/aac"
        else -> "video/mp4"
    }

private val XTREAM_TS = Regex("""^(.+/(?:live|timeshift)/.+)\.ts(\?.*)?$""", RegexOption.IGNORE_CASE)
