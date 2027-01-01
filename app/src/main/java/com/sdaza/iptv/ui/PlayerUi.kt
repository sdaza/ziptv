package com.sdaza.iptv.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.areSystemBarsVisible
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TimerOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.sdaza.iptv.R
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.player.TvPlayer
import com.sdaza.iptv.player.rateLabel
import com.sdaza.iptv.ui.theme.Palette
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * The player's picture. Without [hdr] it's drawn into the app's own window rather than on a layer of its own: HDR video
 * looks paler there, but doesn't switch a TV into HDR, which blanks the TV for a moment each time it switches in or out.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoSurface(
    tv: TvPlayer,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
    hdr: Boolean = true,
) {
    tv.castDevice?.let { device ->
        Column(
            modifier.background(Color.Black),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.CastConnected, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(8.dp))
            Text("Playing on $device", style = MaterialTheme.typography.bodyMedium, color = Color.White, textAlign = TextAlign.Center)
        }
        return
    }
    val player = tv.player
    Box(modifier) {
        key(hdr) {
            AndroidView(
                factory = { context ->
                    playerView(context, hdr).apply {
                        useController = false
                        // The remote's keys belong to the player's own controls.
                        isFocusable = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        setBackgroundColor(android.graphics.Color.BLACK)
                        // The last channel's picture stays up while the next one opens; see PlayerStatus.
                        setKeepContentOnPlayerReset(true)
                        keepScreenOn = true
                        this.player = player
                    }
                },
                update = { view ->
                    view.player = player
                    view.resizeMode = resizeMode
                },
                onRelease = { view -> view.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!tv.hasPicture) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            )
        }
    }
}

@SuppressLint("InflateParams")
private fun playerView(context: Context, hdr: Boolean): PlayerView =
    if (hdr) PlayerView(context) else LayoutInflater.from(context).inflate(R.layout.texture_player_view, null) as PlayerView

/** Plays on a Chromecast instead, when one is around. Not on a TV, which is what gets cast to. */
@Composable
fun CastButton(tv: TvPlayer, modifier: Modifier = Modifier) {
    if (!tv.canCast || isTelevision()) return
    AndroidView(
        factory = { context ->
            try {
                MediaRouteButton(ContextThemeWrapper(context, R.style.Theme_Iptv_Cast)).apply {
                    CastButtonFactory.setUpMediaRouteButton(context.applicationContext, this)
                }
            } catch (_: IllegalArgumentException) {
                // MediaRouter couldn't pick its colours; going without the button beats crashing the player.
                View(context)
            }
        },
        modifier = modifier,
    )
}

/** Floats the video in a picture-in-picture window; null where the device can't. */
val LocalPip = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
private fun PipButton() {
    val enter = LocalPip.current ?: return
    IconButton(onClick = enter) {
        Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = "Picture-in-picture", tint = Color.White)
    }
}

/**
 * The TV's refresh rate, on a TV that can change it. Choosing it keeps the TV at the rate that suits this channel as
 * channels change, until it's chosen again or playback stops; the TV goes dark for a moment changing rate.
 */
@Composable
private fun RefreshRateButton(vm: MainViewModel) {
    if (!isTelevision() || vm.tv.frameRate == null) return
    val rate = changeableRefreshRate() ?: return
    val pinned = vm.pinnedFrameRate != null
    TextButton(onClick = vm::togglePinnedFrameRate) {
        Icon(
            Icons.Outlined.SlowMotionVideo,
            contentDescription = if (pinned) "Back to the TV's usual refresh rate" else "Match the refresh rate to this channel",
            tint = if (pinned) Palette.Accent else Color.White,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text("${rateLabel(rate)} Hz", color = Color.White)
    }
}

/** The screen's refresh rate as it changes, while it has another at its resolution to change to; null if it hasn't. */
@Composable
private fun changeableRefreshRate(): Float? {
    val context = LocalContext.current
    fun read(): Float? {
        val display = ContextCompat.getDisplayOrDefault(context)
        val mode = display.mode
        val changeable = display.supportedModes.any {
            it.physicalWidth == mode.physicalWidth &&
                it.physicalHeight == mode.physicalHeight &&
                abs(it.refreshRate - mode.refreshRate) > 0.01f
        }
        return mode.refreshRate.takeIf { changeable }
    }
    var rate by remember { mutableStateOf(read()) }
    DisposableEffect(context) {
        val displays = context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(displayId: Int) {
                rate = read()
            }

            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit
        }
        displays.registerDisplayListener(listener, null)
        onDispose { displays.unregisterDisplayListener(listener) }
    }
    return rate
}

/**
 * Audio language and subtitles, when the stream offers a choice, or has sound this device can't play: that tells a
 * silent stream from a broken one. [onMenu] tells whether its menu is open.
 */
@Composable
private fun TracksButton(vm: MainViewModel, onMenu: (Boolean) -> Unit) {
    val audio = vm.tv.audioTracks
    val subtitles = vm.tv.subtitleTracks
    val audioShown = audio.size > 1 || audio.any { !it.supported }
    if (!audioShown && subtitles.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val show = { value: Boolean ->
        open = value
        onMenu(value)
    }
    Box {
        IconButton(onClick = { show(true) }) {
            Icon(Icons.Outlined.Subtitles, contentDescription = "Audio and subtitles", tint = Color.White)
        }
        DropdownMenu(expanded = open, onDismissRequest = { show(false) }) {
            if (audioShown) {
                MenuHeader("Audio")
                audio.forEach { track ->
                    TrackItem(track.label, track.selected, track.supported) {
                        show(false)
                        vm.chooseAudio(track)
                    }
                }
            }
            if (subtitles.isNotEmpty()) {
                if (audioShown) HorizontalDivider(color = Palette.Divider)
                MenuHeader("Subtitles")
                TrackItem("Off", subtitles.none { it.selected }, enabled = true) {
                    show(false)
                    vm.chooseSubtitles(null)
                }
                subtitles.forEach { track ->
                    TrackItem(track.label, track.selected, track.supported) {
                        show(false)
                        vm.chooseSubtitles(track)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackItem(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(if (enabled) label else "$label (not supported)") },
        leadingIcon = {
            Icon(
                if (selected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) Palette.Accent else Palette.TextMuted,
            )
        },
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text.uppercase(),
        style = sectionLabelStyle(),
        color = Palette.TextMuted,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Sets or shows the sleep timer; while it runs the button shows the minutes left. */
@Composable
private fun SleepButton(vm: MainViewModel, onMenu: (Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val show = { value: Boolean ->
        open = value
        onMenu(value)
    }
    val time = rememberTimeFormatter()
    val at = vm.sleepAt
    val active = at != null || vm.sleepAfterVideo
    Box {
        if (active) {
            val now = remember(vm.clock, at) { System.currentTimeMillis() }
            TextButton(onClick = { show(true) }) {
                Icon(Icons.Filled.Bedtime, contentDescription = "Sleep timer", tint = Palette.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (at != null) "${((at - now + 59_999) / 60_000).coerceAtLeast(1)} min" else "End", color = Color.White)
            }
        } else {
            IconButton(onClick = { show(true) }) {
                Icon(Icons.Outlined.Bedtime, contentDescription = "Sleep timer", tint = Color.White)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { show(false) }) {
            MenuHeader("Stop playback")
            SLEEP_MINUTES.forEach { minutes ->
                MenuItem("In ${sleepDuration(minutes)}", Icons.Outlined.Timer) {
                    show(false)
                    vm.sleepIn(minutes)
                }
            }
            val vod = vm.vodNow
            val end = when {
                vod?.programme != null -> "At the end of the programme"
                vod?.episode != null -> "At the end of the episode"
                vod != null -> "At the end of the movie"
                else -> vm.programmeEnd?.let { "When the programme ends (${time(it)})" }
            }
            if (end != null) {
                MenuItem(end, Icons.Outlined.HourglassBottom) {
                    show(false)
                    vm.sleepAtEnd()
                }
            }
            if (active) {
                HorizontalDivider(color = Palette.Divider)
                MenuItem("Turn off sleep timer", Icons.Outlined.TimerOff) {
                    show(false)
                    vm.cancelSleepTimer()
                }
            }
        }
    }
}

private val SLEEP_MINUTES = listOf(15, 30, 45, 60, 90, 120)

private fun sleepDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes minutes"
    minutes == 60 -> "1 hour"
    minutes % 60 == 0 -> "${minutes / 60} hours"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** All that fits in the floating window: the video, and the channel's name for a moment after it changes. */
@Composable
fun PipPlayer(vm: MainViewModel) {
    val channel = vm.current.takeIf { vm.vodNow == null }
    var nameShown by remember { mutableStateOf(false) }
    LaunchedEffect(channel?.index) {
        nameShown = channel != null
        delay(3_000)
        nameShown = false
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        VideoSurface(vm.tv, Modifier.fillMaxSize())
        val error = vm.tv.error
        val spinner = spinnerShown(vm.tv.buffering)
        when {
            error != null -> Text(
                error,
                Modifier
                    .align(Alignment.Center)
                    .padding(8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextSecondary,
                textAlign = TextAlign.Center,
            )
            spinner -> CircularProgressIndicator(
                Modifier
                    .align(Alignment.Center)
                    .size(24.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        }
        if (nameShown && channel != null) {
            Text(
                channel.label(),
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The live channel playing on at the bottom of screens that don't show it, out of the way of typing: selecting it
 * brings it back in full screen. Not on a TV, whose remote would only get to it past every row of a screen's lists: its
 * media keys work the channel instead (see [liveMediaKey]).
 */
@kotlin.OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
fun MiniPlayer(vm: MainViewModel, modifier: Modifier = Modifier) {
    val channel = vm.current
    if (channel == null || WindowInsets.isImeVisible || isTelevision()) return
    val tv = vm.tv
    Row(
        modifier
            .fillMaxWidth()
            .messagesAbove()
            .background(Palette.Surface)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Beside the buttons rather than around them: a remote's focus moves between things side by side, not into them.
        Row(
            Modifier
                .weight(1f)
                .focusProperties { left = FocusRequester.Cancel }
                .clickable(onClick = vm::expandLive)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .height(if (isTelevision()) 54.dp else 45.dp)
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                if (tv.casting) {
                    Icon(Icons.Filled.CastConnected, contentDescription = null, tint = Palette.Accent)
                } else {
                    VideoSurface(tv, Modifier.fillMaxSize())
                }
                if (spinnerShown(tv.buffering)) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(channel.label(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val error = tv.error
                val detail = error ?: tv.castDevice?.let { "Playing on $it" } ?: vm.nowFor(channel)?.title
                if (detail != null) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (error != null) Palette.Error else Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        LivePlayPause(vm, tint = Palette.TextSecondary)
        IconButton(onClick = vm::stopPlayback, modifier = Modifier.focusProperties { right = FocusRequester.Cancel }) {
            Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = Palette.TextSecondary)
        }
    }
}

/**
 * A remote's media keys on the live channel: when [act], does what [key] asks, the way [LivePlayPause] does. Tells
 * whether [key] is one of them.
 */
fun liveMediaKey(vm: MainViewModel, key: Key, act: Boolean): Boolean {
    val action: () -> Unit = when (key) {
        Key.MediaStop -> vm::stopPlayback
        Key.MediaPlay -> { { if (vm.tv.stalled) vm.retryPlayback() } }
        Key.MediaPause -> vm.tv::pause
        Key.MediaPlayPause -> { { if (vm.tv.stalled) vm.retryPlayback() else vm.tv.pause() } }
        else -> return false
    }
    if (act) action()
    return true
}

/** Pauses the live channel; paused, or failed, it plays again from now. */
@Composable
fun LivePlayPause(vm: MainViewModel, tint: Color, modifier: Modifier = Modifier) {
    val stalled = vm.tv.stalled
    IconButton(onClick = if (stalled) vm::retryPlayback else vm.tv::pause, modifier = modifier) {
        Icon(
            if (stalled) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            contentDescription = if (stalled) "Play" else "Pause",
            tint = tint,
        )
    }
}

/**
 * What the player is up to, over its video: the [error] it stopped at; or, while [tuning] to a channel, a small spinner
 * over the last one's picture, dimmed; or a spinner, once [buffering] lasts long enough to need one. Which try at
 * [reconnecting] it is goes beside either.
 */
@Composable
fun BoxScope.PlayerStatus(
    buffering: Boolean,
    error: String?,
    onRetry: () -> Unit,
    tuning: Boolean = false,
    reconnecting: String? = null,
) {
    val spinner = spinnerShown(buffering)
    when {
        error != null -> Column(
            Modifier
                .align(Alignment.Center)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = Palette.TextSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onRetry) { Text("Retry") }
        }
        tuning -> Box(
            Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            if (reconnecting != null) {
                Waiting(spinner, reconnecting)
            } else {
                CircularProgressIndicator(
                    Modifier.size(22.dp),
                    color = Color.White.copy(alpha = 0.8f),
                    strokeWidth = 2.dp,
                )
            }
        }
        reconnecting != null -> Waiting(spinner, reconnecting, Modifier.align(Alignment.Center))
        spinner -> CircularProgressIndicator(
            Modifier
                .align(Alignment.Center)
                .size(32.dp),
            color = Color.White,
            strokeWidth = 2.dp,
        )
    }
}

/**
 * The [spinner], in room kept for it whether or not it shows, so what's around stays put when it comes; and beside it,
 * not under, which try at [reconnecting] this is: a small player has no height to spare.
 */
@Composable
private fun Waiting(spinner: Boolean, reconnecting: String?, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp)) {
            if (spinner) CircularProgressIndicator(Modifier.fillMaxSize(), color = Color.White, strokeWidth = 2.dp)
        }
        if (reconnecting != null) {
            Text(
                reconnecting,
                modifier = Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
            )
        }
    }
}

/** [buffering], once it has gone on for a moment: a spinner for every short wait would only flicker. */
@Composable
private fun spinnerShown(buffering: Boolean): Boolean {
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(buffering) {
        if (buffering) delay(SPINNER_DELAY_MS)
        waited = buffering
    }
    return buffering && waited
}

private const val SPINNER_DELAY_MS = 400L

@OptIn(UnstableApi::class)
private val resizeModes = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Stretch",
)

/** How a player's picture fits the screen, [label] for its button, which goes to the [next] way. */
private class Resize(val mode: Int, val label: String, val next: () -> Unit)

/**
 * The player's [Resize] for [tv]'s picture in an [area], or null on a TV, which always shows the picture to fit. Stretch
 * is left out when it would change nothing: with a picture already the area's shape.
 */
@OptIn(UnstableApi::class)
@Composable
private fun rememberResize(tv: TvPlayer, area: IntSize): Resize? {
    if (isTelevision()) return null
    var chosen by rememberSaveable { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    val sameShape = tv.videoAspect > 0f && area.height > 0 &&
        abs(tv.videoAspect * area.height / area.width - 1) <= SAME_SHAPE
    val modes = if (sameShape) resizeModes.filter { it.first != AspectRatioFrameLayout.RESIZE_MODE_FILL } else resizeModes
    val (mode, label) = modes.firstOrNull { it.first == chosen } ?: modes.first()
    return Resize(mode, label) { chosen = modes[(modes.indexOfFirst { it.first == mode } + 1) % modes.size].first }
}

/** How far apart a picture's shape and the screen's can be with the player still showing it as is, in any mode. */
private const val SAME_SHAPE = 0.01f

/**
 * Where a remote's focus is in a player: on the video, where the arrows and the center button are shortcuts, or on the
 * controls once they're asked for. Touch doesn't move it.
 */
@Stable
private class RemoteFocus {
    val video = FocusRequester()
    val controls = FocusRequester()
    var onControls by mutableStateOf(false)
    var controlsWanted by mutableStateOf(false)
}

/**
 * Keeps [focus] where it belongs as the overlay comes and goes: on the controls when they were asked for, back on the
 * video when they hide.
 */
@Composable
private fun RemoteFocusEffects(focus: RemoteFocus, overlayVisible: Boolean) {
    LaunchedEffect(Unit) { focus.video.requestFocus() }
    LaunchedEffect(overlayVisible, focus.controlsWanted) {
        when {
            !overlayVisible -> focus.video.requestFocus()
            focus.controlsWanted -> {
                focus.controls.requestFocus()
                focus.controlsWanted = false
            }
        }
    }
}

/**
 * Remote and keyboard keys reaching the player; [handle] says whether it takes the key and, when `act`, does what the
 * key asks. A key held down acts once: every step can open a stream. Back on the controls puts them away rather than
 * leaving the player.
 */
private fun Modifier.remoteKeys(
    focus: RemoteFocus,
    hideControls: () -> Unit,
    handle: (key: Key, act: Boolean) -> Boolean,
): Modifier = this
    .onPreviewKeyEvent { event ->
        val act = event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0
        if (event.key == Key.Back && focus.onControls) {
            if (act) hideControls()
            true
        } else {
            handle(event.key, act)
        }
    }
    .focusRequester(focus.video)
    .focusable()

@OptIn(UnstableApi::class)
@Composable
fun FullscreenPlayer(vm: MainViewModel) {
    val channel = vm.zapTarget ?: vm.current ?: return
    var overlayVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val resize = rememberResize(vm.tv, area)
    val swipeThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    val zap by rememberUpdatedState<(Int) -> Unit>(vm::zap)
    val focus = remember { RemoteFocus() }

    BackHandler { vm.exitFullscreen() }
    RemoteFocusEffects(focus, overlayVisible)
    ImmersiveBars(overlayVisible) {
        overlayVisible = true
        interactions++
    }

    LaunchedEffect(channel.url) {
        overlayVisible = true
        interactions++
    }
    // A channel that's still starting shows what it is rather than a black screen.
    LaunchedEffect(overlayVisible, interactions, menuOpen, vm.tv.playing) {
        if (overlayVisible && !menuOpen && vm.tv.playing) {
            delay(4_000)
            overlayVisible = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .background(Color.Black)
            .remoteKeys(focus, hideControls = { overlayVisible = false }) { key, act ->
                fun run(action: () -> Unit): Boolean {
                    if (act) action()
                    return true
                }
                if (act && overlayVisible) interactions++
                fun showControls() {
                    overlayVisible = true
                    focus.controlsWanted = true
                }
                // Off the controls, so the center button after a channel change brings them up rather than pressing one.
                fun zapBy(step: Int) {
                    if (focus.onControls) focus.video.requestFocus()
                    zap(step)
                }
                when (key) {
                    // Wherever the focus is: the controls are along Left and Right.
                    Key.ChannelUp, Key.DirectionUp -> run { zapBy(1) }
                    Key.ChannelDown, Key.DirectionDown -> run { zapBy(-1) }
                    Key.LastChannel -> run(vm::playPrevious)
                    Key.Info -> run { overlayVisible = true }
                    else -> liveMediaKey(vm, key, act) || !focus.onControls && when (key) {
                        // Stopped short, the channel plays again rather than the controls coming up.
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter ->
                            run { if (vm.tv.stalled) vm.retryPlayback() else showControls() }
                        Key.DirectionLeft, Key.DirectionRight -> run(::showControls)
                        else -> false
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { overlayVisible = !overlayVisible })
            }
            .pointerInput(swipeThreshold) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        when {
                            total < -swipeThreshold -> zap(1)
                            total > swipeThreshold -> zap(-1)
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                    },
                )
            },
    ) {
        VideoSurface(vm.tv, Modifier.fillMaxSize(), resize?.mode ?: AspectRatioFrameLayout.RESIZE_MODE_FIT)
        PlayerStatus(
            vm.tv.buffering,
            vm.tv.error,
            onRetry = vm::retryPlayback,
            tuning = vm.tuningTo != null,
            reconnecting = vm.tv.reconnecting,
        )
        AnimatedVisibility(
            visible = overlayVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .onFocusChanged { focus.onControls = it.hasFocus },
        ) {
            FullscreenOverlay(
                vm = vm,
                channel = channel,
                controlsFocus = focus.controls,
                resizeLabel = resize?.label,
                onResize = {
                    resize?.next()
                    interactions++
                },
                onFavorite = {
                    vm.toggleFavorite(channel)
                    interactions++
                },
                onMenu = {
                    menuOpen = it
                    interactions++
                },
            )
        }
    }
}

@Composable
private fun FullscreenOverlay(
    vm: MainViewModel,
    channel: Channel,
    controlsFocus: FocusRequester,
    resizeLabel: String?,
    onResize: () -> Unit,
    onFavorite: () -> Unit,
    onMenu: (Boolean) -> Unit,
) {
    val time = rememberTimeFormatter()
    val clock = vm.clock
    val guide = if (channel.index == vm.current?.index) vm.currentGuide else emptyList()
    val now = guide.firstOrNull { it.start <= clock && it.stop > clock } ?: vm.nowFor(channel)
    val next = guide.firstOrNull { it.start >= (now?.stop ?: clock) }
    val restart = now?.takeIf { vm.canCatchUp(channel, it) }
    val favorite = vm.isFavorite(channel)
    // Up and Down change channel, so a remote gets to From start, under the controls, going right past Stop.
    val stopFocus = remember { FocusRequester() }
    val restartFocus = remember { FocusRequester() }

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = vm::exitFullscreen) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            vm.previousChannel?.let { previous ->
                TextButton(
                    onClick = vm::playPrevious,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 220.dp),
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Previous channel", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(previous.label(), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.weight(1f))
            if (vm.tv.videoHeight > 0) {
                Badge("${vm.tv.videoHeight}p${vm.tv.frameRate?.let(::rateLabel).orEmpty()}")
                Spacer(Modifier.width(4.dp))
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (favorite) "Remove from favorites" else "Add to favorites",
                    tint = if (favorite) Palette.Accent else Color.White,
                )
            }
            if (resizeLabel != null) {
                TextButton(onClick = onResize) {
                    Icon(Icons.Outlined.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(resizeLabel, color = Color.White)
                }
            }
            RefreshRateButton(vm)
            TracksButton(vm, onMenu)
            SleepButton(vm, onMenu)
            CastButton(vm.tv)
            PipButton()
            LivePlayPause(vm, tint = Color.White, modifier = Modifier.focusRequester(controlsFocus))
            IconButton(
                onClick = vm::stopPlayback,
                modifier = Modifier
                    .focusRequester(stopFocus)
                    .focusProperties { if (restart != null) right = restartFocus },
            ) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = Color.White)
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to Color.Black.copy(alpha = 0.75f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                )
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            ChannelLogo(channel, vm.guideLogo(channel), Modifier.size(width = 72.dp, height = 52.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        channel.label(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(time(clock), style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.8f))
                }
                if (now != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            now.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${time(now.start)} – ${time(now.stop)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.TextSecondary,
                        )
                    }
                    ThinProgress(
                        now.progress(clock),
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    )
                }
                if (next != null || restart != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            next?.let { "Next  ${time(it.start)}  ${it.title}" }.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (restart != null) {
                            TextButton(
                                onClick = { vm.playCatchup(channel, restart) },
                                modifier = Modifier
                                    .focusRequester(restartFocus)
                                    .focusProperties { left = stopFocus },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Icon(Icons.Filled.Replay, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("From start", color = Color.White)
                            }
                        }
                    }
                }
                if (now == null && next == null) {
                    Text(channel.group, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VodPlayer(vm: MainViewModel) {
    val now = vm.vodNow ?: return
    val tv = vm.tv
    var overlayVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val resize = rememberResize(tv, area)
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var skip by remember { mutableLongStateOf(vm.vodSkipMs()) }
    var scrub by remember(now.key) { mutableStateOf<Float?>(null) }
    val focus = remember { RemoteFocus() }
    val timeline = remember { FocusRequester() }
    var timelineWanted by remember { mutableStateOf(false) }
    var timelineFocused by remember { mutableStateOf(false) }

    LaunchedEffect(overlayVisible, timelineWanted) {
        if (overlayVisible && timelineWanted) {
            timeline.requestFocusWhenShown()
            timelineWanted = false
        }
    }

    BackHandler { vm.closeVod() }
    RemoteFocusEffects(focus, overlayVisible)
    ImmersiveBars(overlayVisible) {
        overlayVisible = true
        interactions++
    }

    LaunchedEffect(now.key) {
        overlayVisible = true
        interactions++
    }
    LaunchedEffect(overlayVisible, interactions, tv.playing, scrub, menuOpen, timelineFocused) {
        if (overlayVisible && tv.playing && scrub == null && !menuOpen && !timelineFocused) {
            delay(4_000)
            overlayVisible = false
        }
    }
    LaunchedEffect(now.key) {
        while (true) {
            position = vm.vodPositionMs()
            duration = vm.vodDurationMs()
            skip = vm.vodSkipMs()
            delay(500)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { area = it }
            .background(Color.Black)
            .remoteKeys(focus, hideControls = { scrub = null; overlayVisible = false }) { key, act ->
                fun run(action: () -> Unit): Boolean {
                    if (act) {
                        action()
                        overlayVisible = true
                        interactions++
                    }
                    return true
                }
                if (act && overlayVisible) interactions++
                when (key) {
                    Key.MediaPlayPause -> run(tv::togglePlayPause)
                    Key.MediaPlay -> run(tv::play)
                    Key.MediaPause -> run(tv.player::pause)
                    Key.MediaFastForward -> run { vm.seekVodBy(skip) }
                    Key.MediaRewind -> run { vm.seekVodBy(-skip) }
                    Key.MediaNext -> vm.nextEpisode() != null && run(vm::playNextEpisode)
                    Key.MediaStop -> run(vm::closeVod)
                    else -> !timelineFocused && !focus.onControls && when (key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> run(tv::togglePlayPause)
                        Key.DirectionLeft -> run { vm.seekVodBy(-skip) }
                        Key.DirectionRight -> run { vm.seekVodBy(skip) }
                        Key.DirectionUp -> run {
                            if (duration > 0) timelineWanted = true else focus.controlsWanted = true
                        }
                        Key.DirectionDown -> run { focus.controlsWanted = true }
                        else -> false
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { overlayVisible = !overlayVisible },
                    onDoubleTap = { offset ->
                        vm.seekVodBy(if (offset.x < size.width / 2) -skip else skip)
                        overlayVisible = true
                        interactions++
                    },
                )
            },
    ) {
        VideoSurface(tv, Modifier.fillMaxSize(), resize?.mode ?: AspectRatioFrameLayout.RESIZE_MODE_FIT)
        PlayerStatus(tv.buffering, tv.error, onRetry = vm::retryPlayback, reconnecting = tv.reconnecting)
        AnimatedVisibility(
            visible = overlayVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .onFocusChanged { focus.onControls = it.hasFocus }
                .focusGroup(),
        ) {
            VodOverlay(
                vm = vm,
                now = now,
                controlsFocus = focus.controls,
                timeline = timeline,
                timelineFocused = timelineFocused,
                onTimelineFocus = {
                    timelineFocused = it
                    if (!it) scrub = null
                },
                position = scrub?.let { (it * duration).toLong() } ?: position,
                duration = duration,
                fraction = scrub ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                skip = skip,
                onScrub = {
                    scrub = it
                    interactions++
                },
                onScrubEnd = {
                    scrub?.let {
                        if (duration > 0) {
                            val target = (it * duration).toLong()
                            vm.seekVodTo(target)
                            position = target
                        }
                    }
                    scrub = null
                },
                resizeLabel = resize?.label,
                onResize = { resize?.next() },
                onInteract = { interactions++ },
                onMenu = {
                    menuOpen = it
                    interactions++
                },
            )
        }
    }
}

internal fun seekPreviewFraction(position: Long, delta: Long, duration: Long, held: Boolean = false): Float {
    val step = if (held) delta + delta / 2 else delta
    return (position + step).coerceIn(0L, duration).toFloat() / duration
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VodOverlay(
    vm: MainViewModel,
    now: VodPlayback,
    controlsFocus: FocusRequester,
    timeline: FocusRequester,
    timelineFocused: Boolean,
    onTimelineFocus: (Boolean) -> Unit,
    position: Long,
    duration: Long,
    fraction: Float,
    skip: Long,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    resizeLabel: String?,
    onResize: () -> Unit,
    onInteract: () -> Unit,
    onMenu: (Boolean) -> Unit,
) {
    val tv = vm.tv
    val next = vm.nextEpisode()
    val minutes = skip >= 60_000

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = vm::closeVod) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    now.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                now.subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (tv.videoHeight > 0) {
                Badge("${tv.videoHeight}p")
                Spacer(Modifier.width(4.dp))
            }
            if (resizeLabel != null) {
                TextButton(
                    onClick = {
                        onResize()
                        onInteract()
                    },
                ) {
                    Icon(Icons.Outlined.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(resizeLabel, color = Color.White)
                }
            }
            TracksButton(vm, onMenu)
            SleepButton(vm, onMenu)
            CastButton(tv)
            PipButton()
        }

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.4f to Color.Black.copy(alpha = 0.7f),
                        1f to Color.Black.copy(alpha = 0.9f),
                    ),
                )
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(start = 16.dp, end = 16.dp, top = 36.dp, bottom = 8.dp),
        ) {
            Slider(
                value = fraction,
                onValueChange = onScrub,
                onValueChangeFinished = onScrubEnd,
                enabled = duration > 0,
                thumb = {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        if (timelineFocused) {
                            Box(Modifier.size(24.dp).background(Palette.Accent.copy(alpha = 0.55f), CircleShape))
                        }
                        Box(
                            Modifier.size(if (timelineFocused) 16.dp else 10.dp)
                                .background(if (timelineFocused) Color.White else Palette.Accent, CircleShape),
                        )
                    }
                },
                track = { state ->
                    Box(
                        Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.3f)),
                    ) {
                        Box(Modifier.fillMaxWidth(state.value.coerceIn(0f, 1f)).height(4.dp).background(Palette.Accent))
                    }
                },
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .focusRequester(timeline)
                    .onFocusChanged { onTimelineFocus(it.isFocused) }
                    .focusProperties { down = controlsFocus }
                    .onPreviewKeyEvent { event ->
                        if (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter) {
                            if (event.type == KeyEventType.KeyUp) {
                                onScrubEnd()
                                controlsFocus.requestFocus()
                            }
                            return@onPreviewKeyEvent true
                        }
                        val delta = when (event.key) {
                            Key.DirectionLeft -> -skip
                            Key.DirectionRight -> skip
                            else -> return@onPreviewKeyEvent false
                        }
                        if (event.type == KeyEventType.KeyDown && duration > 0) {
                            val held = event.nativeKeyEvent.repeatCount > 0 && now.programme == null
                            onScrub(seekPreviewFraction(position, delta, duration, held))
                        }
                        true
                    },
            )
            Row(
                Modifier.focusProperties { if (duration > 0) up = timeline },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (now.programme == null) {
                    val startOver = {
                        vm.seekVodTo(0L)
                        tv.play()
                        onInteract()
                    }
                    if (isTelevision()) {
                        TextButton(onClick = startOver) {
                            Icon(Icons.Filled.Replay, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Start over", color = Color.White)
                        }
                    } else {
                        IconButton(onClick = startOver) {
                            Icon(Icons.Filled.Replay, contentDescription = "Start over", tint = Color.White)
                        }
                    }
                }
                IconButton(
                    onClick = {
                        vm.seekVodBy(-skip)
                        onInteract()
                    },
                ) {
                    Icon(
                        if (minutes) Icons.Filled.FastRewind else Icons.Filled.Replay10,
                        contentDescription = if (minutes) "Back 1 minute" else "Back 10 seconds",
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = {
                        tv.togglePlayPause()
                        onInteract()
                    },
                    modifier = Modifier.focusRequester(controlsFocus),
                ) {
                    Icon(
                        if (tv.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (tv.playing) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }
                IconButton(
                    onClick = {
                        vm.seekVodBy(skip)
                        onInteract()
                    },
                ) {
                    Icon(
                        if (minutes) Icons.Filled.FastForward else Icons.Filled.Forward10,
                        contentDescription = if (minutes) "Forward 1 minute" else "Forward 10 seconds",
                        tint = Color.White,
                    )
                }
                IconButton(onClick = vm::closeVod) {
                    Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (duration > 0) "${formatClock(position)} / ${formatClock(duration)}" else formatClock(position),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
                Spacer(Modifier.weight(1f))
                if (now.channel != null) {
                    TextButton(onClick = vm::goLive) {
                        Icon(Icons.Filled.Circle, contentDescription = null, tint = Palette.Error, modifier = Modifier.size(10.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Go live", color = Color.White)
                    }
                } else if (next != null) {
                    TextButton(onClick = vm::playNextEpisode) {
                        Text("Next episode", color = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.SkipNext, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
    }
}

/**
 * Keeps the system bars in step with the player controls, and brings the controls up when the user
 * swipes the bars into view.
 */
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImmersiveBars(visible: Boolean, onBarsShown: () -> Unit) {
    val view = LocalView.current
    val window = LocalContext.current.findActivity()?.window
    LaunchedEffect(visible, window) {
        val controller = WindowCompat.getInsetsController(window ?: return@LaunchedEffect, view)
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    val barsVisible = WindowInsets.areSystemBarsVisible
    val shown by rememberUpdatedState(onBarsShown)
    LaunchedEffect(barsVisible) {
        if (barsVisible) shown()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
