package com.sdaza.iptv.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.sdaza.iptv.ui.theme.Palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Running on a TV, driven with a remote rather than by touch. */
@Composable
fun isTelevision(): Boolean = LocalConfiguration.current.isTelevision()

fun Context.isTelevision(): Boolean = resources.configuration.isTelevision()

private fun Configuration.isTelevision() = uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION

/**
 * On TV a text field's keyboard opens with the center button, not on every field the remote passes over. Compose's
 * text fields open it as they take the focus; this closes it again, unless it was open already, as when the keyboard's
 * Next moves along a form.
 */
fun Modifier.keyboardOnCenter(): Modifier = this then KeyboardOnCenterElement

private object KeyboardOnCenterElement : ModifierNodeElement<KeyboardOnCenterNode>() {
    override fun create() = KeyboardOnCenterNode()

    override fun update(node: KeyboardOnCenterNode) = Unit

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class KeyboardOnCenterNode : Modifier.Node(), FocusEventModifierNode, CompositionLocalConsumerModifierNode {
    private var focused = false

    override fun onFocusEvent(focusState: FocusState) {
        val arrived = focusState.isFocused && !focused
        focused = focusState.isFocused
        if (!arrived || !currentValueOf(LocalConfiguration).isTelevision()) return
        val insets = ViewCompat.getRootWindowInsets(currentValueOf(LocalView))
        if (insets?.isVisible(WindowInsetsCompat.Type.ime()) == true) return
        val keyboard = currentValueOf(LocalSoftwareKeyboardController) ?: return
        // The field opens the keyboard as its input session starts, which is after its focus.
        coroutineScope.launch {
            withFrameNanos { }
            if (focused) keyboard.hide()
        }
    }
}

/**
 * On TV the remote moves a focus around the screen, and it has to be plain to see from the couch: rows and cells fill
 * in behind their content, clipped to their own shape, and Material's buttons and menu items light up in a like tone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TvFocus(content: @Composable () -> Unit) {
    if (!isTelevision()) return content()
    CompositionLocalProvider(
        LocalIndication provides FocusFrame,
        LocalRippleConfiguration provides RippleConfiguration(TV_RIPPLE_COLOR, TV_RIPPLE),
        content = content,
    )
}

/** At its focused alpha over the background, this comes out as [Palette.Focus]. */
private val TV_RIPPLE_COLOR = Color(0xFFA7BAE7)
private val TV_RIPPLE = RippleAlpha(draggedAlpha = 0.16f, focusedAlpha = 0.35f, hoveredAlpha = 0.08f, pressedAlpha = 0.45f)

/**
 * The edges of a TV picture can fall outside the screen; text and controls stay inside these. Narrower than the 5%
 * Android suggests: most TVs show the whole picture, and on those that much is an empty border.
 */
val TV_SAFE_HORIZONTAL = 24.dp
val TV_SAFE_VERTICAL = 16.dp

const val FOCUS_MS = 130

/**
 * Holding a remote's center button (or Enter) as a long-press, as is its menu button where it has one. Compose's
 * clickables only know long-presses by touch; a held key would be a click. Put it before the clickable, which then
 * doesn't see these keys.
 */
fun Modifier.keyLongPress(onClick: () -> Unit, onLongPress: (() -> Unit)?): Modifier =
    if (onLongPress == null) this else this then KeyLongPressElement(onClick, onLongPress)

private data class KeyLongPressElement(val onClick: () -> Unit, val onLongPress: () -> Unit) :
    ModifierNodeElement<KeyLongPressNode>() {
    override fun create() = KeyLongPressNode(onClick, onLongPress)

    override fun update(node: KeyLongPressNode) {
        node.onClick = onClick
        node.onLongPress = onLongPress
    }
}

private class KeyLongPressNode(var onClick: () -> Unit, var onLongPress: () -> Unit) : Modifier.Node(), KeyInputModifierNode {
    private var pressed = false
    private var held = false

    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        if (event.key == Key.Menu) {
            if (event.type == KeyEventType.KeyUp) onLongPress()
            return true
        }
        if (!event.isConfirm) return false
        when (event.type) {
            KeyEventType.KeyDown -> when {
                event.nativeKeyEvent.repeatCount == 0 -> {
                    pressed = true
                    held = false
                }
                // A held key repeats; the first repeat comes once it has been down for a long-press.
                pressed && !held -> {
                    held = true
                    onLongPress()
                }
            }
            KeyEventType.KeyUp -> {
                if (pressed && !held) onClick()
                pressed = false
            }
        }
        return true
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false
}

private val KeyEvent.isConfirm: Boolean
    get() = key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter

/**
 * For a menu that holding the center button opens: the button is still down as it appears, and letting go would choose
 * whatever the menu focuses first. The rest of that press ends here; presses that start in the menu go through.
 */
fun Modifier.ignoreHeldPress(): Modifier = this then IgnoreHeldPressElement

private object IgnoreHeldPressElement : ModifierNodeElement<IgnoreHeldPressNode>() {
    override fun create() = IgnoreHeldPressNode()

    override fun update(node: IgnoreHeldPressNode) = Unit

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = System.identityHashCode(this)
}

private class IgnoreHeldPressNode : Modifier.Node(), KeyInputModifierNode {
    private val started = mutableSetOf<Key>()

    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        if (!event.isConfirm) return false
        return when (event.type) {
            KeyEventType.KeyDown -> {
                if (event.nativeKeyEvent.repeatCount == 0) started += event.key
                event.key !in started
            }
            KeyEventType.KeyUp -> !started.remove(event.key)
            else -> false
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false
}

/**
 * A remote's quicker way along a long list: rewind and fast-forward (or page and channel up and down, where a remote has
 * them) go a page up and down, and held, to the top and bottom. Give the list [onKey] and each of its items [item].
 */
@Stable
class ListJumps(private val state: LazyListState, private val scope: CoroutineScope) {
    private val focus = FocusRequester()
    private var target by mutableStateOf<Int?>(null)
    private var focused = -1

    /** For the item at [index]: where the focus lands on a jump to it. */
    fun item(index: Int): Modifier = Modifier
        // Unlike a focus change, a focus event comes again when a reorder moves the focused item to another index.
        .onFocusEvent { if (it.isFocused) focused = index }
        .then(if (index == target) Modifier.focusRequester(focus) else Modifier)

    fun isJump(event: KeyEvent): Boolean = step(event) != 0

    fun onKey(event: KeyEvent): Boolean {
        val step = step(event)
        if (step == 0) return false
        if (event.type != KeyEventType.KeyDown) return true
        val info = state.layoutInfo
        val last = info.totalItemsCount - 1
        if (last < 0) return true
        when (event.nativeKeyEvent.repeatCount) {
            0 -> {
                // The page turns: the focus stays where it is on the screen.
                val page = (info.visibleItemsInfo.size - 1).coerceAtLeast(1)
                val from = focused.takeIf { it in 0..last } ?: state.firstVisibleItemIndex
                focusOn((from + step * page).coerceIn(0, last), firstShown = state.firstVisibleItemIndex + step * page)
            }
            // A held key repeats; the first repeat comes once it has been down for a long-press.
            1 -> if (step < 0) focusOn(0, firstShown = 0) else focusOn(last, firstShown = last)
        }
        return true
    }

    /** Scrolls the list to show [firstShown] at the top, or as near as it goes, and moves the focus to [index]. */
    fun focusOn(index: Int, firstShown: Int = index - 3) {
        target = index
        scope.launch {
            state.scrollToItem(firstShown.coerceAtLeast(0))
            focus.requestFocusWhenShown()
        }
    }

    /** Moves the focus back to the item it was last on, if that's still on screen, or else to the first one that is. */
    fun refocus() {
        val shown = state.layoutInfo.visibleItemsInfo
        target = (shown.firstOrNull { it.index == focused } ?: shown.firstOrNull() ?: return).index
        scope.launch { focus.requestFocusWhenShown() }
    }

    private fun step(event: KeyEvent): Int = when (event.key) {
        Key.MediaRewind, Key.PageUp, Key.ChannelUp -> -1
        Key.MediaFastForward, Key.PageDown, Key.ChannelDown -> 1
        else -> 0
    }
}

@Composable
fun rememberListJumps(state: LazyListState): ListJumps {
    val scope = rememberCoroutineScope()
    return remember(state) { ListJumps(state, scope) }
}

/**
 * Starts the voice input the device comes with, which hands back what was said to [onSpoken]; null where it has none.
 * It listens through its own app, so this one doesn't need the microphone.
 */
@Composable
fun rememberSpeechInput(prompt: String, onSpoken: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val listen = remember(prompt) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
    }
    val available = remember(listen) { listen.resolveActivity(context.packageManager) != null }
    val spoken by rememberUpdatedState(onSpoken)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(spoken)
    }
    return if (available) ({ runCatching { launcher.launch(listen) } }) else null
}

/**
 * A remote's microphone button: the Search key, or the assistant's where the system lets it through. Left to the
 * system, it opens the assistant over the app instead of typing.
 */
val KeyEvent.isVoiceKey: Boolean
    get() = key == Key.Search || key == Key.VoiceAssist || key == Key.Assist

/** Takes the focus once the target is on screen, which can be a few frames after its list scrolls to it. */
suspend fun FocusRequester.requestFocusWhenShown(): Boolean {
    repeat(10) {
        withFrameNanos { }
        if (runCatching { requestFocus() }.isSuccess) return true
    }
    return false
}

/**
 * Where a screen's focus starts on TV: attach it to that item, and it takes the focus once [ready]. Once per visit to
 * the screen: hold it outside lazy items, which leave the composition as they scroll away and would take it again.
 */
@Composable
fun rememberStartFocus(ready: Boolean = true): FocusRequester {
    val focus = remember { FocusRequester() }
    if (isTelevision()) {
        LaunchedEffect(ready) { if (ready) focus.requestFocusWhenShown() }
    }
    return focus
}

/** For list rows, of which a screen has many: the row the remote is on fills in softer than a button does. */
@Composable
fun SoftFocus(content: @Composable () -> Unit) {
    if (!isTelevision()) return content()
    CompositionLocalProvider(LocalIndication provides SoftFocusFrame, content = content)
}

private data class FocusFrameFactory(val fill: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = FocusFrameNode(interactionSource, fill)
}

private val FocusFrame = FocusFrameFactory(Palette.Focus)
private val SoftFocusFrame = FocusFrameFactory(Palette.Focus.copy(alpha = 0.7f))

private class FocusFrameNode(
    private val interactionSource: InteractionSource,
    private val fill: Color,
) : Modifier.Node(), DrawModifierNode {
    private val pressedFill = lerp(fill, Color.White, 0.1f)
    private val shown = Animatable(0f)
    private var pressed = false

    override fun onAttach() {
        coroutineScope.launch {
            val focuses = mutableListOf<FocusInteraction.Focus>()
            val presses = mutableListOf<PressInteraction.Press>()
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focuses += interaction
                    is FocusInteraction.Unfocus -> focuses -= interaction.focus
                    is PressInteraction.Press -> presses += interaction
                    is PressInteraction.Release -> presses -= interaction.press
                    is PressInteraction.Cancel -> presses -= interaction.press
                }
                if (presses.isNotEmpty() != pressed) {
                    pressed = presses.isNotEmpty()
                    invalidateDraw()
                }
                val target = if (focuses.isNotEmpty() || pressed) 1f else 0f
                if (target != shown.targetValue) launch { shown.animateTo(target, tween(FOCUS_MS)) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val alpha = shown.value
        if (alpha > 0f) {
            val color = if (pressed) pressedFill else fill
            drawRect(color.copy(alpha = color.alpha * alpha))
        }
        drawContent()
    }
}
