package com.sdaza.iptv

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.os.PowerManager
import android.view.Display
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.sdaza.iptv.player.refreshRateFor
import com.sdaza.iptv.ui.AppRoot
import com.sdaza.iptv.ui.LocalPip
import com.sdaza.iptv.ui.MainViewModel
import com.sdaza.iptv.ui.TvFocus
import com.sdaza.iptv.ui.isTelevision
import com.sdaza.iptv.ui.theme.IptvTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// A fragment activity: the cast button picks its device in a fragment dialog.
class MainActivity : FragmentActivity() {

    private val vm: MainViewModel by viewModels()
    private val pip by lazy { Pip(this, vm) }
    private var playbackService: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // With the default behavior the back gesture still works while the bars are hidden;
        // the transient-bars behavior spends the first swipe on revealing them.
        WindowCompat.getInsetsController(window, window.decorView).systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_DEFAULT

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> vm.onAppStart()
                    Lifecycle.Event.ON_STOP -> vm.onAppStop(screenOff = !getSystemService(PowerManager::class.java).isInteractive)
                    else -> Unit
                }
            },
        )
        pip.attach()
        lifecycleScope.launch {
            snapshotFlow { vm.backgroundAudio }.collect { on -> if (on) connectPlaybackService() else stopPlaybackService() }
        }
        if (this.isTelevision()) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    snapshotFlow {
                        // A channel's programme watched back is the channel's: it goes by the channels' setting and pin.
                        val archive = vm.vodNow?.channel != null
                        val movie = vm.vodNow != null && !archive
                        RateSource(
                            on = vm.matchFrameRate,
                            fps = vm.tv.frameRate,
                            follows = movie || (vm.liveFullscreen || archive) && vm.matchFrameRateLive,
                            channels = vm.matchFrameRateLive,
                            pinned = vm.pinnedFrameRate?.takeIf { vm.liveInPlayer || archive },
                        )
                    }.collectLatest { source ->
                        when {
                            !source.on && source.pinned == null -> matchRefreshRate(null)
                            // Nothing plays for a moment between two videos: the TV shouldn't go dark switching away
                            // and back.
                            source.fps == null -> {
                                delay(REFRESH_RATE_HOLD_MS)
                                matchRefreshRate(null)
                            }
                            source.pinned != null -> matchRefreshRate(source.pinned)
                            source.follows -> matchRefreshRate(source.fps)
                            !source.channels -> matchRefreshRate(null)
                            // The TV goes dark changing rate: a channel in the preview keeps the one full screen chose.
                            else -> Unit
                        }
                    }
                }
            }
        }

        setContent {
            IptvTheme {
                val fullscreen = vm.liveFullscreen || vm.vodNow != null
                LaunchedEffect(fullscreen) { applyFullscreen(fullscreen) }
                CompositionLocalProvider(LocalPip provides if (pip.supported) pip::enterFromButton else null) {
                    TvFocus { AppRoot(vm) }
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        pip.onUserLeaveHint()
    }

    override fun onDestroy() {
        pip.detach()
        if (isChangingConfigurations) playbackService?.let(MediaController::releaseFuture) else stopPlaybackService()
        super.onDestroy()
    }

    /** Connecting starts the service, which takes over the sound once the app is out of sight. */
    private fun connectPlaybackService() {
        if (playbackService != null) return
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        playbackService = MediaController.Builder(this, token).buildAsync()
    }

    private fun stopPlaybackService() {
        playbackService?.let(MediaController::releaseFuture)
        playbackService = null
        stopService(Intent(this, PlaybackService::class.java))
    }

    /** The players hide and show the system bars together with their own controls. */
    private fun applyFullscreen(enabled: Boolean) {
        if (enabled) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    /** The TV's mode at its resolution that shows [fps] video smoothest; with null, the TV's own choice again. */
    private fun matchRefreshRate(fps: Float?) {
        val display = ContextCompat.getDisplayOrDefault(this)
        val current = display.mode
        val modes = display.supportedModes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        val rate = fps?.let { refreshRateFor(it, modes.map(Display.Mode::getRefreshRate), current.refreshRate) }
        val modeId = modes.firstOrNull { it.refreshRate == rate }?.modeId ?: 0
        if (window.attributes.preferredDisplayModeId == modeId) return
        window.attributes = window.attributes.apply { preferredDisplayModeId = modeId }
    }
}

private const val REFRESH_RATE_HOLD_MS = 5_000L

/**
 * What the TV's refresh rate goes by: a live channel's rate [pinned] in the player, or as its programmes are watched
 * back, before anything; or else the video's [fps] when the rate [follows] it, and whether [channels] ever set it.
 */
private data class RateSource(
    val on: Boolean,
    val fps: Float?,
    val follows: Boolean,
    val channels: Boolean,
    val pinned: Float?,
)
