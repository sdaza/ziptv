package com.sdaza.iptv

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Background audio: keeps the sound going with the app out of sight, with a media notification and lock-screen and
 * headphone controls. It runs while the setting is on and plays the app's own player.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private var settling: MediaSession? = null
    private val settle = Runnable {
        val session = settling ?: return@Runnable
        settling = null
        val player = session.player
        val playing = player.playWhenReady &&
            (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)
        super.onUpdateNotification(session, playing)
    }

    override fun onCreate() {
        super.onCreate()
        val player = player ?: return stopSelf()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_notification) },
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .setCallback(object : MediaSession.Callback {
                // Other apps don't get to see or control what's playing; the system (notification, lock screen,
                // Bluetooth) does.
                override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
                    if (controller.packageName == packageName || controller.isTrusted || session.isMediaNotificationController(controller)) {
                        super.onConnect(session, controller)
                    } else {
                        MediaSession.ConnectionResult.reject()
                    }
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    // A stream that drops is reopened within seconds. Leaving the foreground in between could be for good: Android
    // doesn't let an app that's out of sight bring its service back to the foreground.
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        handler.removeCallbacks(settle)
        val holding = !startInForegroundRequired && isPlaybackOngoing
        super.onUpdateNotification(session, startInForegroundRequired || holding)
        if (holding) {
            settling = session
            handler.postDelayed(settle, SETTLE_MS)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        pauseAllPlayersAndStopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(settle)
        session?.release()
        session = null
        super.onDestroy()
    }

    companion object {
        /** The app's player as the notification and headphones control it, set while the app is open. */
        var player: Player? = null

        private const val SETTLE_MS = 10_000L
    }
}
