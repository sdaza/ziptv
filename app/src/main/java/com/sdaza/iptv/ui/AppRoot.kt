package com.sdaza.iptv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.ui.theme.Palette
import kotlinx.coroutines.delay

/** Long enough for a screen that places the focus itself to have done so. */
private const val FOCUS_SETTLE_MS = 300L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppRoot(vm: MainViewModel) {
    // rememberSaveable state (like the players' resize mode) would otherwise reset while the floating window replaces the screens.
    val screenState = rememberSaveableStateHolder()
    if (vm.inPip) {
        PipPlayer(vm)
        return
    }
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(vm.snack) {
        val snack = vm.snack ?: return@LaunchedEffect
        val result = snackbarHost.showSnackbar(
            message = snack.text,
            actionLabel = snack.action,
            duration = if (snack.action != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) snack.onAction?.invoke()
        vm.snackShown(snack)
    }

    // With a remote, something must have the focus or there's nothing for the arrows to move. A screen that doesn't
    // place it itself starts at its top.
    val tv = isTelevision()
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    if (tv) {
        LaunchedEffect(focused) {
            if (focused) return@LaunchedEffect
            delay(FOCUS_SETTLE_MS)
            focusManager.moveFocus(FocusDirection.Down)
        }
    }
    val mediaKeys = remember(vm) { LiveMediaKeys(vm) }
    val barAnchor = remember { BarAnchor() }
    var rootHeight by remember { mutableIntStateOf(0) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Palette.Background,
        contentColor = Palette.TextPrimary,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { rootHeight = it.height }
                .onFocusChanged { focused = it.hasFocus }
                .then(if (tv) Modifier.onKeyEvent(mediaKeys::onKeyEvent) else Modifier),
        ) {
            CompositionLocalProvider(LocalBarAnchor provides barAnchor, LocalShortNames provides vm.shortNames) {
                Screens(vm, tv, screenState)
            }
            val barTop = barAnchor.top
            // On a TV the bottom has the subtitles, the programme and the row the remote is on going down a list; on a
            // phone the top has the video.
            SnackbarHost(
                snackbarHost,
                Modifier
                    .align(if (tv) Alignment.TopCenter else Alignment.BottomCenter)
                    .then(
                        when {
                            tv -> Modifier.padding(horizontal = TV_SAFE_HORIZONTAL, vertical = TV_SAFE_VERTICAL)
                            barTop != null -> Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = with(LocalDensity.current) { (rootHeight - barTop).toDp() } + 12.dp,
                            )
                            else -> Modifier
                                .navigationBarsPadding()
                                .padding(16.dp)
                        },
                    )
                    .widthIn(max = 560.dp),
            ) { data -> AppSnackbar(data) }
            vm.pinRequest?.let { request ->
                PinDialog(request, onSubmit = vm::submitPin, onDismiss = vm::cancelPin)
            }
            vm.listNameRequest?.let { request ->
                ListNameDialog(request, onSubmit = vm::submitListName, onDismiss = vm::cancelListName)
            }
            vm.listIconRequest?.let { name ->
                ListIconDialog(
                    name,
                    current = vm.channelLists.firstOrNull { it.name == name }?.icon,
                    onChoose = { vm.chooseListIcon(name, it) },
                    onDismiss = vm::cancelListIcon,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Screens(vm: MainViewModel, tv: Boolean, screenState: SaveableStateHolder) {
    screenState.SaveableStateProvider("screens") {
        if (vm.vodNow != null) {
            VodPlayer(vm)
            return@SaveableStateProvider
        }
        // TVs can crop the edges of the picture; the players' video doesn't mind, the screens' text would. The channel
        // list keeps to the safe area itself, letting its group panel run to the edges.
        val inset = tv && !vm.liveFullscreen && vm.screen != Screen.Browse
        Box(if (inset) Modifier.padding(horizontal = TV_SAFE_HORIZONTAL, vertical = TV_SAFE_VERTICAL) else Modifier) {
            val bar = !tv && vm.liveInPlayer && !WindowInsets.isImeVisible && when (vm.screen) {
                // The channel list and the guide place the live channel's bar themselves.
                Screen.Browse, Screen.Guide -> false
                else -> true
            }
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(1f)
                        .then(if (bar) Modifier.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier),
                ) {
                    when (vm.screen) {
                        Screen.Setup -> SetupScreen(vm)
                        Screen.Browse -> BrowseScreen(vm)
                        Screen.Guide -> GuideScreen(vm)
                        Screen.Settings -> SettingsScreen(vm)
                        Screen.Groups -> GroupsScreen(vm)
                        Screen.Changes -> ChangesScreen(vm)
                        Screen.MovieDetails -> MovieDetailsScreen(vm)
                        Screen.SeriesDetails -> SeriesDetailsScreen(vm)
                    }
                }
                if (bar) {
                    MiniPlayer(
                        vm,
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppSnackbar(data: SnackbarData) {
    Snackbar(
        action = data.visuals.actionLabel?.let { label ->
            {
                TextButton(
                    onClick = data::performAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = Palette.TextPrimary),
                ) {
                    Text(label, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        shape = RoundedCornerShape(12.dp),
        containerColor = Palette.SelectedChip,
        contentColor = Palette.TextPrimary,
    ) {
        Text(data.visuals.message)
    }
}

/**
 * Where on screen the bars along a phone's bottom edge are (the live channel's, the sections'), for messages to come up
 * above the highest.
 */
@Stable
class BarAnchor {
    private val tops = mutableStateMapOf<Any, Float>()

    /** The highest bar's top edge, in pixels from the top of the app. */
    val top: Float? get() = tops.values.minOrNull()

    fun place(bar: Any, top: Float?) {
        when {
            top == null -> tops.remove(bar)
            tops[bar] != top -> tops[bar] = top
        }
    }
}

val LocalBarAnchor = staticCompositionLocalOf { BarAnchor() }

/** Whether channel names show without the tag their group starts with; see [Channel.shortName]. */
val LocalShortNames = staticCompositionLocalOf { true }

/** How a channel is called on screen. */
@Composable
@ReadOnlyComposable
fun Channel.label(): String = if (LocalShortNames.current) shortName else name

/** Marks a bar along the bottom of a phone's screen, for messages to come up above it. */
@Composable
fun Modifier.messagesAbove(): Modifier {
    val anchor = LocalBarAnchor.current
    val bar = remember { Any() }
    DisposableEffect(anchor) { onDispose { anchor.place(bar, null) } }
    return onGloballyPositioned { anchor.place(bar, it.positionInRoot().y) }
}

/**
 * On TV, the remote's media keys work the live channel playing on behind every screen, as they do in its full screen.
 * They come here last, after the players have had them. A press taken here, with its repeats and release, doesn't go on
 * to the media session, which would act on it a second time.
 */
private class LiveMediaKeys(private val vm: MainViewModel) {
    private val pressed = mutableSetOf<Key>()

    fun onKeyEvent(event: KeyEvent): Boolean = when (event.type) {
        KeyEventType.KeyDown -> {
            val taken = if (event.nativeKeyEvent.repeatCount > 0) {
                event.key in pressed
            } else {
                vm.liveInPlayer && liveMediaKey(vm, event.key, act = true)
            }
            if (taken) pressed += event.key else pressed -= event.key
            taken
        }
        KeyEventType.KeyUp -> pressed.remove(event.key)
        else -> false
    }
}
