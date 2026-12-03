package com.sdaza.iptv.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.data.MAX_LIST_NAME
import com.sdaza.iptv.data.Move
import com.sdaza.iptv.ui.theme.Palette
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableCollectionItemScope
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date

/**
 * The channel's logo, or where it has none or it won't load, the TV guide's icon for the channel ([guideLogo]). A logo
 * sits straight on the row; without one a tile names the channel. The tile stays empty while a logo loads, so the name
 * doesn't flash up first.
 */
@Composable
fun ChannelLogo(channel: Channel, guideLogo: String?, modifier: Modifier = Modifier) {
    val sources = remember(channel.logo, guideLogo) { logoSources(channel.logo, guideLogo) }
    var tried by remember(sources) { mutableIntStateOf(0) }
    var loaded by remember(sources) { mutableStateOf(false) }
    val source = sources.getOrNull(tried)
    BoxWithConstraints(
        modifier
            .clip(LogoShape)
            .then(if (loaded) Modifier else Modifier.background(Palette.LogoTile).border(1.dp, LogoHairline, LogoShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (source != null) {
            AsyncImage(
                model = source,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                onError = { tried++ },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp),
            )
        } else {
            val label = remember(channel.name) { logoLabel(channel.name).uppercase() }
            if (label.isEmpty()) {
                Icon(
                    Icons.Outlined.Tv,
                    contentDescription = null,
                    tint = Palette.TextSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(minOf(maxHeight * 0.55f, 24.dp)),
                )
            } else {
                val tv = isTelevision()
                Text(
                    label,
                    fontSize = if (tv) 13.sp else 12.sp,
                    lineHeight = if (tv) 15.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    color = Palette.TextSecondary,
                    textAlign = TextAlign.Center,
                    // In pixels: a tile 34dp tall, rounded to whole pixels, can measure just under 34dp.
                    maxLines = if (constraints.maxHeight >= with(LocalDensity.current) { 34.dp.roundToPx() }) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 3.dp),
                )
            }
        }
    }
}

private val LogoShape = RoundedCornerShape(8.dp)
private val LogoHairline = Color.White.copy(alpha = 0.06f)

/** The pictures to try for a channel, in order: its own logo, then the guide's icon. */
fun logoSources(logo: String?, guideLogo: String?): List<String> =
    listOfNotNull(logo?.takeIf { it.isNotBlank() }, guideLogo?.takeIf { it.isNotBlank() }).distinct()

/**
 * A channel's name as its logo tile shows it, without the country prefixes, quality tags and bracketed notes that
 * providers wrap names in: "UK: News 3 SD" is "News 3". Empty when nothing else is left.
 */
fun logoLabel(name: String): String {
    var s = labelEdges.replace(labelMarks.replace(labelBracketed.replace(name, " "), " "), "")
    while (true) {
        val next = labelEdges.replace(labelPrefix.replace(s, ""), "")
        if (next == s) break
        s = next
    }
    return labelEdges.replace(labelSpaces.replace(labelTags.replace(s, " "), " "), "")
}

// Escaped throughout: Android's regex engine is stricter than the JVM's the unit tests run on.
private val labelBracketed = Regex("""\[[^\]]*\]|\([^)]*\)|\{[^}]*\}""")
private val labelMarks = Regex("[\u1D00-\u1DBF\u2070-\u209F]+")
private val labelPrefix = Regex("""^\p{Lu}{2,3}\s*(?:[|:]|[-–—]\s)\s*""")
private val labelTags = Regex("""(?i)\b(?:sd|hd|fhd|uhd|qhd|4k|8k|hevc|h\.?26[45]|hdr|\d{3,4}p|\d{2}fps)\b\+?""")
private val labelEdges = Regex("""^[\s|:\-–—·•#*=~_.]+|[\s|:\-–—·•#*=~_.]+$""")
private val labelSpaces = Regex("""\s+""")

@Composable
fun ThinProgress(fraction: Float, modifier: Modifier = Modifier) {
    val height = 2.dp
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(ProgressTrack),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(Palette.Accent),
        )
    }
}

val ProgressTrack = Color.White.copy(alpha = 0.12f)

@Composable
fun SimpleTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(4.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
fun rememberTimeFormatter(): (Long) -> String {
    val context = LocalContext.current
    return remember(context) {
        val format = DateFormat.getTimeFormat(context)
        val formatter: (Long) -> String = { millis -> format.format(Date(millis)) }
        formatter
    }
}

/** Media position as "12:34" or "1:02:03". */
fun formatClock(millis: Long): String {
    val total = (millis / 1000).coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

fun plural(count: Int, noun: String): String = "$count ${if (count == 1) noun else noun + "s"}"

/** "Today", "Yesterday", "Tomorrow", or else a short date such as "Mon 23 Nov". */
fun dayName(time: Long, today: LocalDate = LocalDate.now()): String {
    val day = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (ChronoUnit.DAYS.between(today, day)) {
        0L -> "Today"
        -1L -> "Yesterday"
        1L -> "Tomorrow"
        else -> day.format(shortDay)
    }
}

private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM")

@Composable
fun PinDialog(request: PinRequest, onSubmit: (String) -> Boolean, onDismiss: () -> Unit) {
    var pin by remember(request) { mutableStateOf("") }
    var confirm by remember(request) { mutableStateOf("") }
    var error by remember(request) { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }

    fun submit() {
        when {
            pin.length < 4 -> error = "Use at least 4 digits"
            request.create && pin != confirm -> error = "PINs don't match"
            !onSubmit(pin) -> {
                error = "Wrong PIN"
                pin = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Raised,
        title = { Text(request.title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField(
                    value = pin,
                    onValueChange = {
                        pin = it
                        error = null
                    },
                    label = if (request.create) "New PIN" else "PIN",
                    imeAction = if (request.create) ImeAction.Next else ImeAction.Done,
                    onDone = ::submit,
                    modifier = Modifier.focusRequester(focus),
                )
                if (request.create) {
                    PinField(
                        value = confirm,
                        onValueChange = {
                            confirm = it
                            error = null
                        },
                        label = "Confirm PIN",
                        imeAction = ImeAction.Done,
                        onDone = ::submit,
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = ::submit) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    LaunchedEffect(request) {
        delay(150)
        runCatching { focus.requestFocus() }
    }
}

/** Names a new channel list. On TV the keyboard opens with the center button, as on the other text fields. */
@Composable
fun ListNameDialog(request: ListNameRequest, onSubmit: (String) -> String?, onDismiss: () -> Unit) {
    var name by remember(request) { mutableStateOf("") }
    var error by remember(request) { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val createFocus = remember { FocusRequester() }

    fun submit() {
        error = onSubmit(name)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Raised,
        title = { Text("New list", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { v ->
                        if (v.length <= MAX_LIST_NAME) {
                            name = v
                            error = null
                        }
                    },
                    label = { Text("Name") },
                    placeholder = { Text("Kids", color = Palette.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .keyboardOnCenter()
                        // A text field keeps the remote's Down for its cursor; here it goes on to Create.
                        .onPreviewKeyEvent { event ->
                            val down = event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown
                            if (down) runCatching { createFocus.requestFocus() }
                            down
                        },
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit, modifier = Modifier.focusRequester(createFocus)) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    LaunchedEffect(request) {
        delay(150)
        runCatching { focus.requestFocus() }
    }
}

@Composable
private fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    imeAction: ImeAction,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 8 && v.all(Char::isDigit)) onValueChange(v) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        action()
    }
}

@Composable
fun SegmentedToggle(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    selectedFocus: FocusRequester? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Palette.Surface, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            PillChip(
                label,
                selected = active,
                press = Modifier.clickable { onSelect(index) },
                padding = if (compact) 4.dp else 20.dp,
                modifier = Modifier
                    .weight(1f)
                    .then(if (active && selectedFocus != null) Modifier.focusRequester(selectedFocus) else Modifier),
            )
        }
    }
}

/**
 * A chip that picks one of a row: seasons, groups, a toggle's options. [press] is what pressing it does, a clickable or
 * one of its kind. Selected, it fills in grey; focused on TV it turns light, as Google TV's do.
 */
@Composable
fun PillChip(
    text: String,
    selected: Boolean,
    press: Modifier,
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    dragging: Boolean = false,
    icon: ImageVector? = null,
    trailing: @Composable (color: Color) -> Unit = {},
) {
    Pill(
        fill = if (selected) Palette.SelectedChip else Color.Transparent,
        content = if (selected) Palette.TextPrimary else Palette.TextSecondary,
        press = press,
        padding = padding,
        dragging = dragging,
        modifier = modifier,
    ) { color ->
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp),
        )
        trailing(color)
    }
}

/** A secondary action, in grey rather than the accent; [accent] marks the one main action of a screen. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
) {
    Pill(
        fill = if (accent) Palette.Accent else Palette.SelectedChip,
        content = if (accent) Palette.OnFocusLight else Palette.TextPrimary,
        press = Modifier.clickable(onClick = onClick),
        padding = if (icon != null) 16.dp else 20.dp,
        modifier = modifier,
    ) { color ->
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A round button of [size] over a video, in [fill]; focused on TV, it turns light like the pills. */
@Composable
fun PillIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    fill: Color = Color.Black.copy(alpha = 0.5f),
) {
    Pill(
        fill = fill,
        content = Color.White,
        press = Modifier.clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        padding = 0.dp,
        height = size,
        modifier = modifier.width(size),
    ) { color ->
        Icon(icon, contentDescription = description, tint = color, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Pill(
    fill: Color,
    content: Color,
    press: Modifier,
    padding: Dp,
    modifier: Modifier,
    dragging: Boolean = false,
    height: Dp? = null,
    body: @Composable RowScope.(Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val background by animateColorAsState(
        when {
            focused -> Palette.FocusLight
            dragging -> Palette.Highlight
            else -> fill
        },
        tween(FOCUS_MS),
        label = "pill",
    )
    val color by animateColorAsState(if (focused) Palette.OnFocusLight else content, tween(FOCUS_MS), label = "pill text")
    val scale by animateFloatAsState(
        when {
            pressed -> 0.97f
            focused -> 1.06f
            else -> 1f
        },
        tween(FOCUS_MS),
        label = "pill scale",
    )
    Row(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.hasFocus
                if (!focused) pressed = false
            }
            .pressedState { pressed = it }
            .height(height ?: if (isTelevision()) 44.dp else 40.dp)
            .then(if (dragging) Modifier.shadow(8.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .then(press)
            .background(background)
            .padding(horizontal = padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        body(color)
    }
}

/** Follows whether the element is held down, by a finger or by the center button, without taking the press from it. */
private fun Modifier.pressedState(onChange: (Boolean) -> Unit): Modifier = this
    .onPreviewKeyEvent { event ->
        if (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter) {
            onChange(event.type == KeyEventType.KeyDown)
        }
        false
    }
    .pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onChange(true)
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
            }
            onChange(false)
        }
    }

/**
 * Posters, thumbnails and the preview video show the remote's focus on the picture alone, leaving a title beside it
 * be: it grows by [scale] in a light frame. Lists and grids around it need room at their edges for it to grow into.
 */
@Composable
fun Modifier.pictureFocus(focused: Boolean, shape: Shape, scale: Float = 1.08f): Modifier {
    val grown by animateFloatAsState(if (focused) scale else 1f, tween(FOCUS_MS), label = "picture scale")
    val frame by animateColorAsState(
        if (focused) Palette.FocusLight else Palette.FocusLight.copy(alpha = 0f),
        tween(FOCUS_MS),
        label = "picture frame",
    )
    return graphicsLayer {
        scaleX = grown
        scaleY = grown
    }.border(3.dp, frame, shape)
}

/** Heads a list's section or a menu, in small capitals. */
@Composable
fun sectionLabelStyle(): TextStyle =
    if (isTelevision()) {
        MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
    } else {
        MaterialTheme.typography.labelSmall
    }

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = sectionLabelStyle(),
        color = Palette.TextMuted,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp),
    )
}

@Composable
fun Badge(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Palette.TextPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Palette.Highlight)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun MenuItem(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick,
    )
}

/**
 * Move actions for the item at [index] of a list ending at [last]; [horizontal] words them for a row of chips. On TV,
 * [onPickUp] takes the place of moving a step at a time: the item is picked up for the arrows to move.
 */
@Composable
fun MoveMenuItems(
    index: Int,
    last: Int,
    inGroup: Boolean = false,
    horizontal: Boolean = false,
    onPickUp: (() -> Unit)? = null,
    onMove: (Move) -> Unit,
) {
    val back = index > 0
    val forward = index < last
    val pickUp = onPickUp.takeIf { isTelevision() }
    if (pickUp != null) {
        MenuItem("Move…", if (horizontal) Icons.Filled.SwapHoriz else Icons.Filled.SwapVert, enabled = back || forward) {
            pickUp()
        }
    }
    if (horizontal) {
        MenuItem("Move to start", Icons.Filled.FirstPage, enabled = back) { onMove(Move.Top) }
        if (pickUp == null) {
            MenuItem("Move left", Icons.AutoMirrored.Filled.ArrowBack, enabled = back) { onMove(Move.Up) }
            MenuItem("Move right", Icons.AutoMirrored.Filled.ArrowForward, enabled = forward) { onMove(Move.Down) }
        }
        MenuItem("Move to end", Icons.AutoMirrored.Filled.LastPage, enabled = forward) { onMove(Move.Bottom) }
    } else {
        val ofGroup = if (inGroup) " of group" else ""
        MenuItem("Move to top$ofGroup", Icons.Filled.VerticalAlignTop, enabled = back) { onMove(Move.Top) }
        if (pickUp == null) {
            MenuItem("Move up", Icons.Filled.ArrowUpward, enabled = back) { onMove(Move.Up) }
            MenuItem("Move down", Icons.Filled.ArrowDownward, enabled = forward) { onMove(Move.Down) }
        }
        MenuItem("Move to bottom$ofGroup", Icons.Filled.VerticalAlignBottom, enabled = forward) { onMove(Move.Bottom) }
    }
}

/**
 * Lists keep their first visible row in place when items move. Pin by index instead when that row is the one
 * moving (the list would follow it away) or the list is at the very top (so a row moved there shows up).
 */
fun LazyListState.holdPositionFor(movedIndex: Int) {
    val first = firstVisibleItemIndex
    val offset = firstVisibleItemScrollOffset
    if (movedIndex == first || (first == 0 && offset == 0)) requestScrollToItem(first, offset)
}

/** A list showing its very top keeps showing it through the next change of its items. */
fun LazyListState.holdTop() {
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) requestScrollToItem(0)
}

/** A list's order while one of its items is dragged around; [items] is what's on screen until the drop is saved. */
@Stable
class DragOrder<T>(private val source: List<T>) {
    var items by mutableStateOf(source)
        private set

    /** The item being dragged, if any. */
    var dragged by mutableStateOf<T?>(null)
        private set

    /** The item was picked up with a remote, whose keys move it; see [keyDrag]. */
    var byKeys by mutableStateOf(false)
        private set
    private var moved = false

    fun move(from: Int, to: Int) {
        if (from == to || from !in items.indices || to !in items.indices) return
        items = items.toMutableList().apply { add(to, removeAt(from)) }
        moved = true
    }

    fun pickUp(item: T, byKeys: Boolean = false) {
        dragged = item
        this.byKeys = byKeys
        moved = false
    }

    fun movingByKeys(item: T): Boolean = byKeys && dragged == item

    /** Ends the drag with the new order, or null if nothing moved. The list shows the old order until it's saved. */
    fun letGo(): List<T>? {
        val result = items.takeIf { moved }
        dragged = null
        byKeys = false
        items = source
        return result
    }
}

/**
 * [keyDrag] for [item] of [order], at [index] of the list in [listState]: it moves past the neighbours [canPass]
 * allows, and its drop is saved with [onDrop]. Cancelled, the list goes back to how it was when the item was picked up.
 */
@Composable
fun <T> DragOrder<T>.keyDragOf(
    item: T,
    index: Int,
    listState: LazyListState,
    horizontal: Boolean = false,
    canPass: (T) -> Boolean = { true },
    onDrop: (List<T>) -> Unit,
): Modifier {
    val moving = movingByKeys(item)
    val pickedUpAt = remember { IntArray(2) }
    LaunchedEffect(moving) {
        if (moving) {
            pickedUpAt[0] = listState.firstVisibleItemIndex
            pickedUpAt[1] = listState.firstVisibleItemScrollOffset
        }
    }
    return keyDrag(
        moving = moving,
        index = index,
        horizontal = horizontal,
        onStep = { step ->
            val from = items.indexOf(item)
            val to = from + step
            if (from >= 0 && to in items.indices && canPass(items[to])) {
                listState.holdPositionFor(from)
                move(from, to)
            }
        },
        onDrop = { letGo()?.let(onDrop) },
        onCancel = {
            letGo()
            // Otherwise the list keeps the rows it shows now, and the item can land out of sight.
            listState.requestScrollToItem(pickedUpAt[0], pickedUpAt[1])
        },
    )
}

/**
 * A remote's drag: while [moving] the item now at [index], up and down (left and right when [horizontal]) move it a
 * place at a time with [onStep], OK puts it down with [onDrop] and back with [onCancel]. It keeps the focus, and its
 * list scrolls to keep it on screen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun keyDrag(
    moving: Boolean,
    index: Int,
    horizontal: Boolean = false,
    onStep: (Int) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit,
): Modifier {
    val bringIntoView = remember { BringIntoViewRequester() }
    val focus = remember { FocusRequester() }
    val attached = Modifier
        .bringIntoViewRequester(bringIntoView)
        .focusRequester(focus)
    if (!moving) return attached
    BackHandler(onBack = onCancel)
    LaunchedEffect(Unit) { focus.requestFocusWhenShown() }
    LaunchedEffect(index) {
        withFrameNanos { }
        bringIntoView.bringIntoView()
    }
    val back = if (horizontal) Key.DirectionLeft else Key.DirectionUp
    val forward = if (horizontal) Key.DirectionRight else Key.DirectionDown
    val lastStep = remember { LongArray(1) }
    return attached.onPreviewKeyEvent { event ->
        when (event.key) {
            back, forward -> {
                // Held, the key repeats: the item keeps going, slower than the repeats so it can be stopped in place.
                val native = event.nativeKeyEvent
                if (event.type == KeyEventType.KeyDown &&
                    (native.repeatCount == 0 || native.eventTime - lastStep[0] >= HELD_STEP_MS)
                ) {
                    lastStep[0] = native.eventTime
                    onStep(if (event.key == back) -1 else 1)
                }
                true
            }
            Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> true
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                if (event.type == KeyEventType.KeyUp) onDrop()
                true
            }
            else -> false
        }
    }
}

private const val HELD_STEP_MS = 120L

fun moveHint(horizontal: Boolean = false): String =
    "${if (horizontal) "Left and right" else "Up and down"} to move it · OK to put it there · Back to cancel"

/** On the item being moved, beside its name. */
@Composable
fun MovingMark(horizontal: Boolean = false) {
    Icon(
        if (horizontal) Icons.Filled.SwapHoriz else Icons.Filled.SwapVert,
        contentDescription = "Moving",
        tint = Palette.Accent,
        modifier = Modifier.size(18.dp),
    )
}

/**
 * The [DragOrder] of [source], shown in [listState]. When the order changes from elsewhere (a reset, an undo) while
 * the list shows its start, it keeps showing the start rather than following its old first row down the list.
 */
@Composable
fun <T> rememberDragOrder(source: List<T>, listState: LazyListState): DragOrder<T> {
    val order = remember(source) { DragOrder(source) }
    val shown = remember { ShownOrder() }
    SideEffect {
        if (shown.order != null && shown.order !== order) listState.holdTop()
        shown.order = order
    }
    return order
}

private class ShownOrder {
    var order: DragOrder<*>? = null
}

/** Neighbours slide aside while an item is dragged; at other times the list changes without animation. */
fun LazyItemScope.dragAnimation(order: DragOrder<*>): Modifier =
    if (order.dragged != null) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null) else Modifier

/** A list row's shape, which its focus fills; rows sit inset from the list's edges. */
val RowShape = RoundedCornerShape(14.dp)

/**
 * The bar on the leading edge of the row that's on, such as the playing channel. It goes after the row's clickable, or
 * the focus fills in over it.
 */
fun Modifier.selectedMark(): Modifier = drawBehind {
    val height = 20.dp.toPx()
    drawRoundRect(
        Palette.Accent,
        topLeft = Offset(0f, (size.height - height) / 2),
        size = Size(3.dp.toPx(), height),
        cornerRadius = CornerRadius(1.5.dp.toPx()),
    )
}

/** [resting] normally; while [dragging], one look for every picked-up item so it stands out whatever it was. */
fun Modifier.dragBackground(dragging: Boolean, resting: Color, shape: Shape = RectangleShape): Modifier =
    if (dragging) shadow(8.dp, shape).background(Palette.Highlight, shape) else background(resting, shape)

/**
 * Tap calls [onClick] and long-press [onLongPress]. When [draggable] on a touch screen, long-press picks [item] up
 * instead so it can be dragged to a new place, saved with [onDrop]; letting it go without moving the finger counts as
 * the long-press. Keys can't drag, so holding the center button or Enter is always [onLongPress].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> ReorderableCollectionItemScope.dragOrPress(
    order: DragOrder<T>,
    item: T,
    draggable: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    onDrop: (List<T>) -> Unit,
): Modifier {
    val keys = Modifier.keyLongPress(onClick, onLongPress)
    if (!draggable || isTelevision()) return keys.combinedClickable(onClick = onClick, onLongClick = onLongPress)
    val haptics = LocalHapticFeedback.current
    val slop = LocalViewConfiguration.current.touchSlop
    val travel = remember { PressTravel() }
    return keys
        .then(travel.modifier)
        .combinedClickable(onClick = onClick)
        .semantics { if (onLongPress != null) onLongClick { onLongPress(); true } }
        // Inside the clickable, so after a long-press the handle consumes the release before it can count as a tap.
        .longPressDraggableHandle(
            onDragStarted = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                order.pickUp(item)
            },
            onDragStopped = {
                val dropped = order.letGo()
                when {
                    dropped != null -> onDrop(dropped)
                    travel.lifted && travel.distance <= slop -> onLongPress?.invoke()
                }
            },
        )
}

/** How far the current press has gone across the screen; a dragged item moves along, so its own coordinates won't do. */
private class PressTravel {
    private var coordinates: LayoutCoordinates? = null
    var distance = 0f
        private set

    /** The press ended with the finger lifting, rather than being taken over by the system (which arrives consumed). */
    var lifted = false
        private set

    val modifier: Modifier = Modifier
        .onGloballyPositioned { coordinates = it }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                distance = 0f
                lifted = false
                val start = coordinates?.localToRoot(down.position) ?: return@awaitEachGesture
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    val at = coordinates?.localToRoot(change.position) ?: break
                    distance = maxOf(distance, (at - start).getDistance())
                    if (!change.pressed) {
                        lifted = !change.isConsumed
                        break
                    }
                }
            }
        }
}
