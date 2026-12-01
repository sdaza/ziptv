package com.sdaza.iptv

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.sdaza.iptv.ui.MainViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Picture-in-picture: the video keeps playing in a small window over other apps, with a few buttons of its own. */
class Pip(private val activity: ComponentActivity, private val vm: MainViewModel) {

    val supported = activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(EXTRA_BUTTON, 0)) {
                PREVIOUS -> vm.zap(-1)
                NEXT -> vm.zap(1)
                REWIND -> vm.tv.seekBy(-SEEK_MS)
                PLAY_PAUSE -> vm.tv.togglePlayPause()
                FORWARD -> vm.tv.seekBy(SEEK_MS)
            }
        }
    }

    /** From onCreate: keeps the window's buttons, shape and auto-enter in step with what's playing. */
    fun attach() {
        if (!supported) return
        ContextCompat.registerReceiver(activity, receiver, IntentFilter(ACTION_BUTTON), ContextCompat.RECEIVER_NOT_EXPORTED)
        vm.inPip = activity.isInPictureInPictureMode
        activity.addOnPictureInPictureModeChangedListener { vm.inPip = it.isInPictureInPictureMode }
        activity.lifecycleScope.launch {
            snapshotFlow { state() }.collect { runCatching { activity.setPictureInPictureParams(params(it)) } }
        }
        // A floating window with nothing left to show (playback stopped by the sleep timer, say) closes itself.
        activity.lifecycleScope.launch {
            snapshotFlow { vm.inPip && !vm.hasVideo }.collect { empty -> if (empty) activity.moveTaskToBack(false) }
        }
    }

    fun detach() {
        if (supported) activity.unregisterReceiver(receiver)
    }

    /** The floating-window button: floats the video, or says why it can't. */
    fun enterFromButton() {
        if (!enter()) vm.showMessage("Picture-in-picture is turned off for this app in Android settings")
    }

    /** Android 12 and later float the video on their own when the user leaves (auto-enter); earlier ones need this. */
    fun onUserLeaveHint() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && vm.pipOnLeave) enter()
    }

    private fun enter(): Boolean =
        supported && runCatching { activity.enterPictureInPictureMode(params(state())) }.getOrDefault(false)

    private data class State(val live: Boolean, val playing: Boolean, val aspect: Float, val autoEnter: Boolean)

    private fun state() = State(
        live = vm.vodNow == null,
        playing = vm.tv.playing,
        aspect = vm.tv.videoAspect,
        autoEnter = vm.pipOnLeave,
    )

    private fun params(state: State): PictureInPictureParams {
        val aspect = state.aspect.takeIf { it > 0f }?.coerceIn(MIN_ASPECT, MAX_ASPECT) ?: DEFAULT_ASPECT
        val buttons = if (state.live) {
            listOf(
                button(PREVIOUS, R.drawable.ic_pip_previous, "Previous channel"),
                button(NEXT, R.drawable.ic_pip_next, "Next channel"),
            )
        } else {
            listOf(
                button(REWIND, R.drawable.ic_pip_rewind, "Back 10 seconds"),
                if (state.playing) {
                    button(PLAY_PAUSE, R.drawable.ic_pip_pause, "Pause")
                } else {
                    button(PLAY_PAUSE, R.drawable.ic_pip_play, "Play")
                },
                button(FORWARD, R.drawable.ic_pip_forward, "Forward 10 seconds"),
            )
        }
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational((aspect * 1000).roundToInt(), 1000))
            .setActions(buttons)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(state.autoEnter)
                    setSeamlessResizeEnabled(false)
                }
            }
            .build()
    }

    private fun button(id: Int, icon: Int, title: String) = RemoteAction(
        Icon.createWithResource(activity, icon),
        title,
        title,
        PendingIntent.getBroadcast(
            activity,
            id,
            Intent(ACTION_BUTTON).setPackage(activity.packageName).putExtra(EXTRA_BUTTON, id),
            PendingIntent.FLAG_IMMUTABLE,
        ),
    )

    private companion object {
        const val ACTION_BUTTON = "com.sdaza.iptv.PIP_BUTTON"
        const val EXTRA_BUTTON = "button"
        const val PREVIOUS = 1
        const val NEXT = 2
        const val REWIND = 3
        const val PLAY_PAUSE = 4
        const val FORWARD = 5
        const val SEEK_MS = 10_000L
        const val DEFAULT_ASPECT = 16f / 9f
        // The system refuses windows narrower than 1:2.39 or wider than 2.39:1.
        const val MIN_ASPECT = 0.5f
        const val MAX_ASPECT = 2.35f
    }
}
