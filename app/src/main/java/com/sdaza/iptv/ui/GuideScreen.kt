package com.sdaza.iptv.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.data.Programme
import com.sdaza.iptv.ui.theme.Palette
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private val HOUR_WIDTH = 150.dp
private val ROW_HEIGHT = 60.dp
private val PREVIEW_HEIGHT = 132.dp
private val HOME_PREVIEW_HEIGHT = 176.dp
private val HOME_ROW_HEIGHT = 56.dp
private val HOME_HOUR_WIDTH = 240.dp
private val LIST_ROW_HEIGHT = 56.dp
private val RULER_HEIGHT = 32.dp
/** Narrower than this, a programme's block shows no text: a few letters and "…" would only clutter the guide. */
private val MIN_TEXT_WIDTH = 56.dp
private val CellShape = RoundedCornerShape(6.dp)
private const val HOUR_MS = 3_600_000L
private const val HALF_HOUR_MS = HOUR_MS / 2

/** A programme tapped in the guide, shown in its details sheet. */
private class GuidePick(val channel: Channel, val programme: Programme)

/**
 * Where the remote is in the guide: on a programme, or [onName] on a channel's name with what's on it now, if
 * anything.
 */
private class GuideFocus(val channel: Channel, val programme: Programme?, val onName: Boolean)

/** The guide's time axis: [offset] is how far, in pixels, the left edge of the programmes is from [from]. */
@Stable
private class GuideTimeline(val from: Long, val to: Long, private val pxPerMs: Float, start: Long) {
    var offset by mutableFloatStateOf(0f)
        private set
    private var viewport by mutableIntStateOf(0)
    private val maxOffset: Float get() = ((to - from) * pxPerMs - viewport).coerceAtLeast(0f)

    val scrollState = ScrollableState { delta ->
        val old = offset
        val target = old - delta
        offset = target.coerceIn(0f, maxOffset)
        // Short of an end, all of it: a float's rounding would look like one, and stop a scroll to a focused programme.
        if (offset == target) delta else old - offset
    }

    init {
        offset = x(start).coerceAtLeast(0f)
    }

    fun x(time: Long): Float = (time - from) * pxPerMs

    fun timeAt(x: Float): Long = from + (x / pxPerMs).toLong()

    val leftTime: Long get() = timeAt(offset)

    val centerTime: Long get() = timeAt(offset + viewport / 2f)

    /** The stretch worth composing: what's on screen and an hour either side, moving in hour steps. */
    val window: LongRange by derivedStateOf {
        val hourPx = HOUR_MS * pxPerMs
        val first = from + ((offset / hourPx).toLong() - 1) * HOUR_MS
        first..(first + ((viewport / hourPx).toLong() + 3) * HOUR_MS)
    }

    fun resize(width: Int) {
        viewport = width
        offset = offset.coerceIn(0f, maxOffset)
    }

    suspend fun scrollTo(time: Long) {
        scrollState.animateScrollBy(offset - x(time).coerceIn(0f, maxOffset))
    }

    /** Turns back, if it has to, to show the last half hour of [p], or all of a shorter one. */
    suspend fun showEnd(p: Programme) {
        val from = p.stop - minOf(p.stop - p.start, HALF_HOUR_MS)
        if (from < leftTime) scrollTo(from)
    }
}

@Composable
fun GuideScreen(vm: MainViewModel) {
    val configuration = LocalConfiguration.current
    val wide = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || configuration.screenWidthDp >= 600
    val roomForPreview = configuration.screenHeightDp >= 600
    val zone = ZoneId.systemDefault()
    val today = remember(vm.clock / HOUR_MS) { LocalDate.now() }
    val timeline = rememberGuideTimeline(vm, today, zone, resume = true)
    var pick by remember { mutableStateOf<GuidePick?>(null) }

    if (vm.fullscreen && vm.current != null) {
        FullscreenPlayer(vm)
        return
    }
    BackHandler { vm.back() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        if (roomForPreview && vm.current != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(PREVIEW_HEIGHT)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
            ) {
                PreviewPlayer(
                    vm,
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(16f / 9f),
                )
                Spacer(Modifier.width(12.dp))
                ProgrammeInfo(vm, Modifier.weight(1f).fadeBottom())
            }
        }
        GuideTopBar(vm, timeline, today, zone)
        GroupChips(vm)
        Box(Modifier.weight(1f)) {
            GuideGrid(
                vm = vm,
                timeline = timeline,
                channelWidth = if (wide) 168.dp else 128.dp,
                onChannel = { channel ->
                    if (roomForPreview) vm.onChannelClick(channel, vm.listChannels) else vm.watchLive(channel)
                },
                onPick = { pick = it },
            )
        }
        if (!roomForPreview && vm.liveInPlayer) {
            MiniPlayer(vm, Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))
        }
    }
    pick?.let { ProgrammeSheet(vm, it, onDismiss = { pick = null }) }
}

/**
 * The guide's time axis, from as many days back as there's catch-up to the end of tomorrow. With [resume] it starts
 * where it was last left, or else half an hour ago.
 */
@Composable
private fun rememberGuideTimeline(
    vm: MainViewModel,
    today: LocalDate,
    zone: ZoneId,
    resume: Boolean,
    hourWidth: Dp = HOUR_WIDTH,
): GuideTimeline {
    val daysBack = vm.guideDaysBack
    val pxPerMs = with(LocalDensity.current) { hourWidth.toPx() } / HOUR_MS
    val timeline = remember(today, daysBack, pxPerMs) {
        GuideTimeline(
            from = today.minusDays(daysBack.toLong()).atStartOfDay(zone).toInstant().toEpochMilli(),
            to = today.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli(),
            pxPerMs = pxPerMs,
            start = vm.guideTime.takeIf { resume } ?: (System.currentTimeMillis() - HALF_HOUR_MS),
        )
    }
    if (resume) {
        DisposableEffect(timeline) {
            onDispose { vm.guideTime = timeline.leftTime }
        }
    }
    return timeline
}

/** Takes the remote from the group menu into the live channel list beside it, while the list is shown. */
internal class ChannelsEntry {
    var target: () -> FocusRequester? = { null }
}

/**
 * On TV, the live channel that's on: its picture, with the list's header beside it and what's on it now, over the
 * group's channels. The header's guide button shows the channels as a guide instead, with what the remote is on in it;
 * the button again, or Back, goes back to the list. With no channel on, there's only the guide. Left from the picture
 * or a channel's name calls [onMenu]; [entry] takes the remote into the list.
 */
@Composable
internal fun GuideHome(vm: MainViewModel, modifier: Modifier, onMenu: () -> Unit, entry: ChannelsEntry) {
    val zone = ZoneId.systemDefault()
    val today = remember(vm.clock / HOUR_MS) { LocalDate.now() }
    var pick by remember { mutableStateOf<GuidePick?>(null) }
    var open by remember { mutableStateOf(false) }
    var focus by remember { mutableStateOf<GuideFocus?>(null) }
    val guide = open || vm.current == null
    BackHandler(enabled = open && !vm.searching && vm.current != null) { open = false }
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(HOME_PREVIEW_HEIGHT),
        ) {
            val picture = Modifier
                .fillMaxHeight()
                .aspectRatio(16f / 9f)
            if (vm.current != null) {
                PreviewPlayer(vm, picture, buttonsWhenFocused = true, onLeft = onMenu)
            } else {
                NoPreview(picture)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BrowseTopBar(vm, onMenu = null, clock = false, onGuide = { open = !open }, guideShown = guide)
                FocusInfo(vm, focus.takeIf { guide }, today, zone, Modifier.weight(1f).fadeBottom())
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f)) {
            if (guide) {
                HomeGuide(vm, today, zone, onMenu, onPick = { pick = it }, onFocus = { focus = it })
            } else {
                ChannelColumn(vm, onMenu, entry)
            }
        }
    }
    pick?.let { ProgrammeSheet(vm, it, onDismiss = { pick = null }) }
}

@Composable
private fun HomeGuide(
    vm: MainViewModel,
    today: LocalDate,
    zone: ZoneId,
    onMenu: () -> Unit,
    onPick: (GuidePick) -> Unit,
    onFocus: (GuideFocus?) -> Unit,
) {
    val timeline = rememberGuideTimeline(vm, today, zone, resume = false, hourWidth = HOME_HOUR_WIDTH)
    // Each time it opens, the guide starts on the channel that's on.
    LaunchedEffect(Unit) { vm.showPlayingInGuide() }
    GuideGrid(
        vm = vm,
        timeline = timeline,
        channelWidth = 192.dp,
        onChannel = { vm.onChannelClick(it, vm.listChannels) },
        onPick = onPick,
        rowHeight = HOME_ROW_HEIGHT,
        titlesOnly = true,
        corner = { Today(vm.clock, zone) },
        onFocus = onFocus,
        onLeftEdge = onMenu,
    )
}

/**
 * The group's channels by name, starting by the one that's on, where the remote starts too. Selecting one plays it, or
 * shows the one that's on full screen; Left calls [onMenu], and [entry] comes back to the channel the remote was last
 * on, if it's in view, or else the one that's on.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelColumn(vm: MainViewModel, onMenu: () -> Unit, entry: ChannelsEntry) {
    val channels = vm.listChannels
    if (channels.isEmpty()) {
        EmptyState(title = "No channels", message = "There are no channels in this group.")
        return
    }
    val playingAt = channels.indexOfFirst { vm.isPlaying(it) }
    val listState = rememberLazyListState((playingAt - 1).coerceAtLeast(0))
    val rowFocus = remember { HashMap<Int, FocusRequester>() }
    var last by remember { mutableStateOf<Int?>(null) }
    val startFocus = rememberStartFocus()
    val startKey = (channels.getOrNull(playingAt) ?: channels.first()).index
    var shownSelection by remember { mutableStateOf(vm.activeSelection) }
    LaunchedEffect(vm.activeSelection) {
        if (vm.activeSelection != shownSelection) {
            shownSelection = vm.activeSelection
            last = null
            listState.scrollToItem((playingAt - 1).coerceAtLeast(0))
        }
    }
    SideEffect {
        entry.target = {
            val shown = listState.layoutInfo.visibleItemsInfo.map { it.key }
            val key = listOf(last, startKey).firstOrNull { it != null && it in shown } ?: shown.firstOrNull() as? Int
            key?.let { rowFocus[it] }
        }
    }
    DisposableEffect(entry) { onDispose { entry.target = { null } } }
    val rowPx = with(LocalDensity.current) { LIST_ROW_HEIGHT.toPx() }
    val platformScroll = LocalBringIntoViewSpec.current
    val rowScroll = remember(platformScroll, rowPx) { WholeRows(platformScroll, rowPx) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides rowScroll) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(channels, key = { it.index }) { channel ->
                ChannelCell(
                    channel,
                    guideLogo = vm.guideLogo(channel),
                    playing = vm.isPlaying(channel),
                    onClick = { vm.onChannelClick(channel, channels) },
                    onFocusChanged = { if (it) last = channel.index },
                    onLeft = onMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(LIST_ROW_HEIGHT)
                        .padding(bottom = 4.dp)
                        .focusRequester(rowFocus.getOrPut(channel.index) { FocusRequester() })
                        .then(if (channel.index == startKey) Modifier.focusRequester(startFocus) else Modifier),
                )
            }
        }
    }
}

/** What the remote is on in the guide or, while it's elsewhere, what's on the channel playing. */
@Composable
private fun FocusInfo(vm: MainViewModel, focus: GuideFocus?, today: LocalDate, zone: ZoneId, modifier: Modifier) {
    val time = rememberTimeFormatter()
    val clock = vm.clock
    val channel = focus?.channel ?: vm.current ?: return
    val p = if (focus != null) focus.programme else vm.currentGuide.firstOrNull { it.start <= clock && it.stop > clock }
    Column(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .padding(top = 4.dp),
    ) {
        Text(
            channel.name,
            style = MaterialTheme.typography.labelMedium,
            color = Palette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (p == null) {
            Text(channel.group, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
            return@Column
        }
        Text(
            p.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (vm.canCatchUp(channel, p)) {
                Icon(
                    Icons.Filled.Replay,
                    contentDescription = "Can be watched back",
                    tint = Palette.TextMuted,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            val day = if (localDate(p.start, zone) == today) "" else "${dayName(p.start, today)} · "
            Text(
                "$day${time(p.start)} – ${time(p.stop)}",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextMuted,
            )
            if (p.start <= clock && p.stop > clock) {
                ThinProgress(
                    p.progress(clock),
                    Modifier
                        .padding(horizontal = 8.dp)
                        .width(64.dp),
                )
                Text(
                    "${((p.stop - clock) / 60_000).coerceAtLeast(1)} min left",
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.TextMuted,
                )
            }
        }
        p.description?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Today(clock: Long, zone: ZoneId) {
    val time = rememberTimeFormatter()
    Text(
        "${Instant.ofEpochMilli(clock).atZone(zone).format(TodayFormat)} · ${time(clock)}",
        style = MaterialTheme.typography.labelMedium,
        color = Palette.Accent,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

private val TodayFormat = DateTimeFormatter.ofPattern("EEE d MMM")

@Composable
private fun GuideTopBar(vm: MainViewModel, timeline: GuideTimeline, today: LocalDate, zone: ZoneId) {
    val scope = rememberCoroutineScope()
    val shownDay by remember(timeline, today) {
        derivedStateOf { ChronoUnit.DAYS.between(today, localDate(timeline.centerTime, zone)) }
    }
    var dayMenu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { vm.back() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(Modifier.weight(1f)) {
            Text("TV guide", style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                vm.selectionTitle,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            PillButton(
                dayName(startOfDay(today.plusDays(shownDay), zone), today),
                onClick = { dayMenu = true },
                icon = Icons.Outlined.CalendarToday,
            )
            DropdownMenu(expanded = dayMenu, onDismissRequest = { dayMenu = false }) {
                for (days in -vm.guideDaysBack..1) {
                    DropdownMenuItem(
                        text = { Text(dayName(startOfDay(today.plusDays(days.toLong()), zone), today)) },
                        leadingIcon = {
                            if (days.toLong() == shownDay) Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.Accent)
                        },
                        onClick = {
                            dayMenu = false
                            val left = timeline.leftTime
                            val sinceMidnight = left - startOfDay(localDate(left, zone), zone)
                            scope.launch { timeline.scrollTo(startOfDay(today.plusDays(days.toLong()), zone) + sinceMidnight) }
                        },
                    )
                }
            }
        }
        PillButton(
            "Now",
            onClick = { scope.launch { timeline.scrollTo(System.currentTimeMillis() - HALF_HOUR_MS) } },
            modifier = Modifier.padding(start = 12.dp, end = 8.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GuideGrid(
    vm: MainViewModel,
    timeline: GuideTimeline,
    channelWidth: Dp,
    onChannel: (Channel) -> Unit,
    onPick: (GuidePick) -> Unit,
    rowHeight: Dp = ROW_HEIGHT,
    titlesOnly: Boolean = false,
    corner: @Composable () -> Unit = {},
    onFocus: (GuideFocus?) -> Unit = {},
    onLeftEdge: (() -> Unit)? = null,
) {
    val channels = vm.listChannels
    val listState = vm.guideListState
    val clock = vm.clock
    val channelPx = with(LocalDensity.current) { channelWidth.toPx() }
    val headerPx = with(LocalDensity.current) { (RULER_HEIGHT + DividerDefaults.Thickness).toPx() }
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val tv = isTelevision()
    val platformScroll = LocalBringIntoViewSpec.current
    val rowScroll = remember(platformScroll, rowPx, tv) { if (tv) WholeRows(platformScroll, rowPx) else platformScroll }
    val halfHourPx = timeline.x(timeline.from + HALF_HOUR_MS)
    val timeScroll = remember(platformScroll, channelPx, halfHourPx) {
        TimeScroll(platformScroll, channelPx, halfHourPx)
    }
    var shownSelection by remember { mutableStateOf(vm.activeSelection) }
    LaunchedEffect(vm.activeSelection) {
        if (vm.activeSelection != shownSelection) {
            shownSelection = vm.activeSelection
            listState.scrollToItem(0)
        }
    }
    // The remote starts on what's on now on the channel that's playing, or else on the first, once its programmes are
    // in.
    val startChannel = remember(channels) {
        (channels.firstOrNull { vm.isPlaying(it) } ?: channels.firstOrNull())?.index
    }
    var startShown by remember { mutableStateOf(false) }
    val startFocus = rememberStartFocus(ready = startShown)

    Column(
        Modifier
            .fillMaxSize()
            .onFocusChanged { if (!it.hasFocus) onFocus(null) }
            .scrollable(
                timeline.scrollState,
                Orientation.Horizontal,
                overscrollEffect = null,
                bringIntoViewSpec = timeScroll,
            )
            .drawWithContent {
                drawContent()
                val x = channelPx + timeline.x(clock) - timeline.offset
                if (x >= channelPx && x <= size.width) {
                    val lastRow = listState.layoutInfo.visibleItemsInfo.lastOrNull()
                    val bottom = (headerPx + (lastRow?.let { it.offset + it.size } ?: 0)).coerceAtMost(size.height)
                    drawLine(Palette.Accent, Offset(x, 0f), Offset(x, bottom), strokeWidth = 2.dp.toPx())
                }
            },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(RULER_HEIGHT),
        ) {
            Box(
                Modifier
                    .width(channelWidth)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterStart,
            ) {
                corner()
            }
            TimeRuler(
                timeline,
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onSizeChanged { timeline.resize(it.width) },
            )
        }
        HorizontalDivider(color = Palette.Divider)
        if (channels.isEmpty()) {
            EmptyState(title = "No channels", message = "There are no channels in this group.")
            return@Column
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides rowScroll) {
            LazyColumn(
                state = listState,
                contentPadding = WindowInsets.navigationBars.asPaddingValues(),
                modifier = Modifier.weight(1f),
            ) {
                items(channels, key = { it.index }) { channel ->
                    GuideRow(
                        vm,
                        channel,
                        timeline,
                        clock,
                        channelWidth,
                        rowHeight,
                        titlesOnly,
                        startFocus = startFocus.takeIf { channel.index == startChannel },
                        onStartShown = { startShown = true },
                        onFocus = {
                            timeScroll.onName = it.onName
                            onFocus(it)
                        },
                        onChannel = onChannel,
                        onPick = onPick,
                        onLeftEdge = onLeftEdge,
                    )
                }
            }
        }
    }
}

/**
 * Turns the timeline only when a focused programme is out of view, and only as far as it takes to bring it in: on TV
 * the platform would move every focused programme a third of the way in, and the times would shift with each press of
 * the remote, up and down the channels too. In view is [enoughPx] of a programme on at the left edge, or else one
 * that's all in view or starts in the first two-thirds. A channel's name never turns it: the names, [namesPx] wide,
 * don't move with the timeline.
 */
@OptIn(ExperimentalFoundationApi::class)
private class TimeScroll(
    private val platform: BringIntoViewSpec,
    private val namesPx: Float,
    private val enoughPx: Float,
) : BringIntoViewSpec {
    var onName = false

    override val scrollAnimationSpec: AnimationSpec<Float> get() = platform.scrollAnimationSpec

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (onName) return 0f
        val width = containerSize - namesPx
        val start = offset - namesPx
        val end = start + size
        // One on at the left edge is laid out from there (see ProgrammeStrip): this is all of it that's in view.
        if (start < 1f) return (minOf(end, width) - minOf(enoughPx, width)).coerceAtMost(0f)
        val far = width * 2 / 3
        return if (end <= width || start <= far) 0f else minOf(start - far, end - width)
    }
}

/**
 * On TV a list scrolls to keep the focused item 30% of the way down, which would leave the guide's top row cut off
 * under the time ruler: this scrolls the way [platform] does, but to the nearest whole number of rows down.
 */
@OptIn(ExperimentalFoundationApi::class)
private class WholeRows(private val platform: BringIntoViewSpec, private val rowPx: Float) : BringIntoViewSpec {
    override val scrollAnimationSpec: AnimationSpec<Float> get() = platform.scrollAnimationSpec

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val target = offset - platform.calculateScrollDistance(offset, size, containerSize)
        return offset - (target / rowPx).roundToInt() * rowPx
    }
}

// Lint doesn't see that the produceState below assigns its value.
@Suppress("ProduceStateDoesNotAssignValue")
@Composable
private fun GuideRow(
    vm: MainViewModel,
    channel: Channel,
    timeline: GuideTimeline,
    clock: Long,
    channelWidth: Dp,
    rowHeight: Dp,
    titlesOnly: Boolean,
    startFocus: FocusRequester?,
    onStartShown: () -> Unit,
    onFocus: (GuideFocus) -> Unit,
    onChannel: (Channel) -> Unit,
    onPick: (GuidePick) -> Unit,
    onLeftEdge: (() -> Unit)?,
) {
    val programmes by produceState(vm.cachedProgrammes(channel), channel.index, vm.guideVersion) {
        if (vm.guideLinked) value = vm.programmesFor(channel)
    }
    val playing = vm.isPlaying(channel)
    val now = programmes?.firstOrNull { it.start <= clock && it.stop > clock }
    // Where nothing's known to be on now, the remote starts on the channel.
    val onNow = programmes?.let { now != null }
    if (startFocus != null && onNow != null) LaunchedEffect(Unit) { onStartShown() }
    var nameFocused by remember { mutableStateOf(false) }
    // What's on now can come in, or change, while the remote stays on the name.
    if (nameFocused) LaunchedEffect(now) { onFocus(GuideFocus(channel, now, onName = true)) }
    Row(
        Modifier
            .fillMaxWidth()
            .height(rowHeight),
    ) {
        ChannelCell(
            channel,
            guideLogo = vm.guideLogo(channel),
            playing = playing,
            onClick = { onChannel(channel) },
            onFocusChanged = { focused ->
                nameFocused = focused
                if (focused) onFocus(GuideFocus(channel, now, onName = true))
            },
            onLeft = onLeftEdge,
            modifier = Modifier
                .width(channelWidth)
                .fillMaxHeight()
                .padding(end = 1.dp, bottom = 1.dp)
                .then(if (startFocus != null && onNow == false) Modifier.focusRequester(startFocus) else Modifier),
        )
        ProgrammeStrip(
            programmes = programmes,
            timeline = timeline,
            clock = clock,
            nowFocus = startFocus?.takeIf { onNow == true },
            titlesOnly = titlesOnly,
            canCatchUp = { vm.canCatchUp(channel, it) },
            onClick = { onPick(GuidePick(channel, it)) },
            onFocused = { onFocus(GuideFocus(channel, it, onName = false)) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun ChannelCell(
    channel: Channel,
    guideLogo: String?,
    playing: Boolean,
    onClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onLeft: (() -> Unit)?,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .pictureFocus(focused, CellShape, scale = 1f)
            .background(if (playing) Palette.Selected else Palette.Panel, CellShape)
            .clip(CellShape)
            .onFocusChanged {
                focused = it.hasFocus
                onFocusChanged(it.hasFocus)
            }
            .onPreviewKeyEvent { event ->
                val left = onLeft.takeIf { event.key == Key.DirectionLeft }
                if (left != null && event.type == KeyEventType.KeyDown) left()
                left != null
            }
            .clickable(onClick = onClick)
            .then(if (playing) Modifier.selectedMark() else Modifier)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(channel, guideLogo, Modifier.size(width = 48.dp, height = 34.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            channel.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * One channel's programmes, placed on the shared time axis; only those near the screen are composed. One on at the left
 * edge starts there, so a remote going up and down the guide finds it where it's seen. [nowFocus], when given, goes to
 * what's on now. With [titlesOnly], the blocks leave out times and marks that the guide shows elsewhere.
 */
@Composable
private fun ProgrammeStrip(
    programmes: List<Programme>?,
    timeline: GuideTimeline,
    clock: Long,
    nowFocus: FocusRequester?,
    titlesOnly: Boolean,
    canCatchUp: (Programme) -> Boolean,
    onClick: (Programme) -> Unit,
    onFocused: (Programme) -> Unit,
    modifier: Modifier,
) {
    val window = timeline.window
    val shown = remember(programmes, window) {
        programmes.orEmpty().filter { it.stop > window.first && it.start < window.last }
    }
    val empty = programmes != null && programmes.isEmpty()
    val scope = rememberCoroutineScope()
    val blockFocus = remember { HashMap<Long, FocusRequester>() }
    val goingBack = remember { arrayOfNulls<Job>(1) }
    Layout(
        content = {
            shown.forEachIndexed { i, p ->
                key(p.start) {
                    // Left goes back to what's on now before it goes to the channel's name, from off screen too: the
                    // guide turns to it first, as a programme that gets the focus out of view loses it as it comes in.
                    val back = shown.getOrNull(i - 1)?.takeIf { it.stop > clock - HALF_HOUR_MS }
                    val focus = Modifier
                        .focusRequester(blockFocus.getOrPut(p.start) { FocusRequester() })
                        .then(
                            if (back != null) {
                                Modifier.onPreviewKeyEvent { event ->
                                    if (event.key != Key.DirectionLeft) return@onPreviewKeyEvent false
                                    if (event.type == KeyEventType.KeyDown && goingBack[0]?.isActive != true) {
                                        goingBack[0] = scope.launch {
                                            timeline.showEnd(back)
                                            blockFocus[back.start]?.requestFocusWhenShown()
                                        }
                                    }
                                    true
                                }
                            } else {
                                Modifier
                            },
                        )
                        .then(
                            if (nowFocus != null && p.start <= clock && p.stop > clock) {
                                Modifier.focusRequester(nowFocus)
                            } else {
                                Modifier
                            },
                        )
                    ProgrammeBlock(
                        p,
                        clock,
                        catchup = !titlesOnly && canCatchUp(p),
                        titleOnly = titlesOnly,
                        focus = focus,
                        onClick = { onClick(p) },
                        onFocused = { onFocused(p) },
                    )
                }
            }
            if (empty) NoGuideBlock()
        },
        modifier = modifier.clipToBounds(),
    ) { measurables, constraints ->
        val height = constraints.maxHeight
        val offset = timeline.offset.roundToInt()
        val lefts = IntArray(measurables.size)
        val placeables = measurables.mapIndexed { i, measurable ->
            val p = shown.getOrNull(i)
                ?: return@mapIndexed measurable.measure(Constraints.fixed(constraints.maxWidth, height))
            val start = timeline.x(p.start).roundToInt() - offset
            val end = timeline.x(p.stop).roundToInt() - offset
            lefts[i] = if (start < 0 && end > 0) 0 else start
            measurable.measure(Constraints.fixed((end - lefts[i]).coerceAtLeast(1), height))
        }
        layout(constraints.maxWidth, height) {
            placeables.forEachIndexed { i, placeable -> placeable.place(lefts[i], 0) }
        }
    }
}

@Composable
private fun ProgrammeBlock(
    p: Programme,
    clock: Long,
    catchup: Boolean,
    titleOnly: Boolean,
    focus: Modifier,
    onClick: () -> Unit,
    onFocused: () -> Unit,
) {
    val time = rememberTimeFormatter()
    val past = p.stop <= clock
    val live = p.start <= clock && !past
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            .padding(end = 1.dp, bottom = 1.dp)
            // The focus's fill alone is near the shade of what's on now.
            .pictureFocus(focused, CellShape, scale = 1f)
            .background(
                when {
                    live -> Palette.SelectedChip
                    past -> Palette.Panel
                    else -> Palette.Surface
                },
                CellShape,
            )
            .clip(CellShape)
            .onFocusChanged {
                focused = it.hasFocus
                if (it.hasFocus) onFocused()
            }
            .then(focus)
            .clickable(onClick = onClick),
        contentAlignment = if (titleOnly) Alignment.CenterStart else Alignment.TopStart,
    ) {
        Column(
            Modifier
                .hiddenWhenNarrow()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (catchup) {
                    Icon(
                        Icons.Filled.Replay,
                        contentDescription = "Can be watched back",
                        tint = Palette.TextSecondary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    p.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (live) FontWeight.Medium else FontWeight.Normal,
                    color = when {
                        !past -> Palette.TextPrimary
                        focused -> Palette.TextFocused
                        else -> Palette.TextSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!titleOnly) {
                Text(
                    "${time(p.start)} – ${time(p.stop)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focused) Palette.TextFocused else Palette.TextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun Modifier.hiddenWhenNarrow(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    layout(constraints.maxWidth, placeable.height) {
        if (constraints.maxWidth >= MIN_TEXT_WIDTH.roundToPx()) placeable.place(0, 0)
    }
}

private fun Modifier.fadeBottom(): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(0.75f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

@Composable
private fun NoGuideBlock() {
    Box(
        Modifier
            .fillMaxSize()
            .padding(bottom = 1.dp)
            .background(Palette.Panel, CellShape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text("No programme information", style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted, maxLines = 1)
    }
}

@Composable
private fun TimeRuler(timeline: GuideTimeline, modifier: Modifier) {
    val time = rememberTimeFormatter()
    val window = timeline.window
    val marks = remember(window) {
        val first = timeline.from + Math.floorDiv(window.first - timeline.from + HALF_HOUR_MS - 1, HALF_HOUR_MS) * HALF_HOUR_MS
        generateSequence(first) { it + HALF_HOUR_MS }.takeWhile { it < window.last }.toList()
    }
    Layout(
        content = {
            marks.forEach { mark ->
                key(mark) { Text(time(mark), style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted, maxLines = 1) }
            }
        },
        modifier = modifier
            .clipToBounds()
            .drawBehind {
                marks.forEach { mark ->
                    val x = timeline.x(mark) - timeline.offset
                    drawLine(Palette.Divider, Offset(x, size.height * 0.55f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                }
            },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        val gap = 6.dp.roundToPx()
        layout(constraints.maxWidth, constraints.maxHeight) {
            val offset = timeline.offset.roundToInt()
            val starts = marks.map { timeline.x(it).roundToInt() - offset + gap }
            placeables.forEachIndexed { i, placeable ->
                val pushedBack = (starts.getOrNull(i + 1) ?: Int.MAX_VALUE) - placeable.width - 2 * gap
                val x = starts[i].coerceAtLeast(gap).coerceAtMost(pushedBack)
                placeable.placeWithLayer(x, (constraints.maxHeight - placeable.height) / 2) {
                    alpha = ((x + placeable.width).toFloat() / (placeable.width + gap)).coerceIn(0f, 1f)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgrammeSheet(vm: MainViewModel, pick: GuidePick, onDismiss: () -> Unit) {
    val channel = pick.channel
    val p = pick.programme
    val time = rememberTimeFormatter()
    val clock = vm.clock
    val live = p.start <= clock && p.stop > clock
    val past = p.stop <= clock
    val catchup = vm.canCatchUp(channel, p)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.Panel,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(channel, vm.guideLogo(channel), Modifier.size(width = 48.dp, height = 34.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        channel.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${dayName(p.start)} · ${time(p.start)} – ${time(p.stop)} · ${(p.stop - p.start) / 60_000} min",
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.TextMuted,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(p.title, style = MaterialTheme.typography.titleLarge)
            if (live) {
                ThinProgress(
                    p.progress(clock),
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                )
            }
            p.description?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    live -> {
                        Button(
                            onClick = {
                                onDismiss()
                                vm.watchLive(channel)
                            },
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Watch live")
                        }
                        if (catchup) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    vm.playCatchup(channel, p)
                                },
                            ) {
                                Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("From start")
                            }
                        }
                    }
                    catchup -> Button(
                        onClick = {
                            onDismiss()
                            vm.playCatchup(channel, p)
                        },
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play")
                    }
                    else -> Text(
                        when {
                            !past -> startsIn(p.start, clock, time)
                            channel.catchupDays > 0 -> "Older than the channel's ${plural(channel.catchupDays, "day")} of recordings"
                            else -> "This channel doesn't keep past programmes"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextMuted,
                    )
                }
            }
        }
    }
}

private fun startsIn(start: Long, now: Long, time: (Long) -> String): String {
    val minutes = (start - now + 59_999) / 60_000
    return when {
        minutes < 60 -> "Starts in $minutes min"
        dayName(start) == "Today" -> "Starts at ${time(start)}"
        else -> "${dayName(start)} at ${time(start)}"
    }
}

private fun localDate(time: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

private fun startOfDay(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()
