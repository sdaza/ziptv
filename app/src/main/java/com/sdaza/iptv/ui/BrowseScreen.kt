package com.sdaza.iptv.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sdaza.iptv.R
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.data.ChannelListSel
import com.sdaza.iptv.data.ChannelSort
import com.sdaza.iptv.data.VodSort
import com.sdaza.iptv.data.GroupSel
import com.sdaza.iptv.data.Move
import com.sdaza.iptv.data.NewChannelList
import com.sdaza.iptv.data.Programme
import com.sdaza.iptv.data.SavedSel
import com.sdaza.iptv.data.Section
import com.sdaza.iptv.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
private fun StartupScreen(vm: MainViewModel) {
    val tv = isTelevision()
    val status = when {
        vm.loadingGuide -> "Updating TV guide…"
        vm.playlist == null -> "Loading channels…"
        vm.loadingPlaylist -> "Checking for channel changes…"
        else -> "Opening TV guide…"
    }
    val glow = remember {
        Brush.radialGradient(listOf(Palette.Accent.copy(alpha = 0.16f), Palette.Background))
    }
    Column(
        Modifier.fillMaxSize().background(glow).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                painterResource(R.drawable.ic_notification), contentDescription = null,
                modifier = Modifier.size(if (tv) 58.dp else 48.dp), tint = Palette.Accent,
            )
            Text(
                "ziptv", fontSize = if (tv) 48.sp else 40.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp, color = Palette.TextPrimary,
            )
        }
        Spacer(Modifier.height(32.dp))
        LinearProgressIndicator(
            modifier = Modifier.width(if (tv) 320.dp else 248.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = Palette.Accent, trackColor = Palette.TextPrimary.copy(alpha = 0.12f),
        )
        Spacer(Modifier.height(16.dp))
        Text(status, fontSize = if (tv) 20.sp else 17.sp, color = Palette.TextPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.heightIn(min = 80.dp)) {
            if (vm.starting && vm.loadingGuide) {
                val watch = remember { FocusRequester() }
                if (tv) LaunchedEffect(watch) { watch.requestFocusWhenShown() }
                Button(onClick = vm::useSavedGuide, modifier = Modifier.focusRequester(watch)) {
                    Text("Watch now", fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "The guide will keep updating in the background.",
                    color = Palette.TextSecondary, textAlign = TextAlign.Center,
                )
            } else if (vm.playlist == null) {
                TextButton(onClick = { vm.open(Screen.Setup) }) { Text("Edit playlist") }
            }
        }
    }
}

@Composable
fun BrowseScreen(vm: MainViewModel) {
    if (vm.fullscreen && vm.current != null && vm.section == Section.Live) {
        FullscreenPlayer(vm)
        return
    }
    if (vm.starting || vm.playlist == null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (vm.starting || vm.loadingPlaylist) {
                StartupScreen(vm)
            } else {
                EmptyState(
                    title = "Channels unavailable",
                    message = "Couldn't load your channels. Check your connection and try again.",
                ) {
                    Row {
                        TextButton(onClick = vm::refreshPlaylist) { Text("Retry") }
                        TextButton(onClick = { vm.open(Screen.Setup) }) { Text("Edit playlist") }
                    }
                }
            }
        }
        return
    }

    val start = remember { StartFocus() }
    val configuration = LocalConfiguration.current
    val wide = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || configuration.screenWidthDp >= 600
    if (wide) WideBrowse(vm, start) else CompactBrowse(vm, start)
}

/**
 * A remote's focus is placed once a visit to the browse screen, on the channel that's on or the title it comes back
 * from. Switching sections or groups leaves it where it is.
 */
private class StartFocus {
    var placed = false
}

@Composable
private fun CompactBrowse(vm: MainViewModel, start: StartFocus) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val live = vm.section == Section.Live
    LiveBackHandler(vm)
    BackHandler(enabled = !live) { vm.selectSection(Section.Live) }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = vm.searching && !drawerState.isOpen) { vm.closeSearch() }
    BackHandler(enabled = vm.reordering) { vm.cancelReorder() }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !vm.reordering,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Palette.Panel,
                drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
                modifier = Modifier.width(300.dp),
            ) {
                GroupPanel(vm, onDone = { scope.launch { drawerState.close() } })
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Palette.Background)
                .statusBarsPadding(),
        ) {
            if (live && vm.current != null) {
                PreviewPlayer(
                    vm,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )
            }
            BrowseTopBar(vm, onMenu = { scope.launch { drawerState.open() } })
            if (!vm.searching && !vm.reordering) GroupChips(vm)
            val bottom = if (vm.hasVod) PaddingValues() else WindowInsets.navigationBars.asPaddingValues()
            if (live) {
                ChannelList(vm, start, Modifier.weight(1f), bottom)
            } else {
                PosterGrid(vm, start, Modifier.weight(1f), bottom)
                if (vm.liveInPlayer) MiniPlayer(vm)
            }
            if (vm.hasVod && !vm.reordering) SectionBar(vm)
        }
    }
}

/** Where Back takes a remote's focus in the group menu: to the group that's on, then up to the menu's top. */
private class MenuFocus {
    val top = FocusRequester()
    var inGroups by mutableStateOf(false)
    var inSearch by mutableStateOf(false)
    var focusSelected: () -> Unit = {}
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WideBrowse(vm: MainViewModel, start: StartFocus) {
    LiveBackHandler(vm)
    BackHandler(enabled = vm.section != Section.Live) { vm.selectSection(Section.Live) }
    BackHandler(enabled = vm.searching) { vm.closeSearch() }
    BackHandler(enabled = vm.reordering) { vm.cancelReorder() }
    // A remote's Back climbs out of a long list to the group menu and up it before it goes on as above.
    val menuFocus = remember { MenuFocus() }
    var contentFocused by remember { mutableStateOf(false) }
    val climbing = isTelevision() && !vm.searching && !vm.reordering
    BackHandler(enabled = climbing && contentFocused) { menuFocus.focusSelected() }
    BackHandler(enabled = climbing && menuFocus.inGroups) { runCatching { menuFocus.top.requestFocus() } }
    val channelsEntry = remember { ChannelsEntry() }
    // On TV the panel runs to the screen's edges, keeping what's in it inside the safe area.
    val tv = isTelevision()
    Row(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .then(
                if (tv) {
                    Modifier
                } else {
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
                },
            ),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .background(Palette.Panel)
                .then(
                    if (tv) {
                        Modifier.padding(start = TV_SAFE_HORIZONTAL, top = TV_SAFE_VERTICAL, bottom = TV_SAFE_VERTICAL)
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                    },
                )
                // Providers' group names run long, and on TV the menu's text is larger.
                .width(if (tv) 300.dp else 220.dp)
                .focusProperties {
                    // From the groups, the channel list beside them rather than whatever is level with the group.
                    exit = { direction ->
                        val toList = direction == FocusDirection.Right && (menuFocus.inGroups || menuFocus.inSearch)
                        (if (toList) channelsEntry.target() else null) ?: FocusRequester.Default
                    }
                }
                .focusGroup(),
        ) {
            GroupPanel(vm, onDone = {}, inlineActions = true, menuFocus = menuFocus)
        }
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (tv) {
                        Modifier.padding(
                            start = 12.dp,
                            end = TV_SAFE_HORIZONTAL,
                            top = TV_SAFE_VERTICAL,
                            bottom = TV_SAFE_VERTICAL,
                        )
                    } else {
                        Modifier
                    },
                )
                .onFocusChanged { contentFocused = it.hasFocus },
        ) {
            WideContent(vm, start, onMenu = { menuFocus.focusSelected() }, channelsEntry = channelsEntry)
        }
    }
}

/**
 * On TV, a remote's way between the channel list and the preview beside it: Right from any row goes to the [video], and
 * Left from the video back to that row. Left to their own search, the arrows find nearer things: from a low row the
 * favorite star under the video, from the video the buttons over the list.
 */
internal class PreviewFocus {
    val video = FocusRequester()

    /** Takes the focus back to the row it left the list from, while the list is on screen. */
    var backToList: (() -> Unit)? = null
}

@Composable
private fun RowScope.WideContent(
    vm: MainViewModel,
    start: StartFocus,
    onMenu: () -> Unit,
    channelsEntry: ChannelsEntry,
) {
    if (vm.section != Section.Live) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            BrowseTopBar(vm, onMenu = null, search = false)
            PosterGrid(vm, start, Modifier.weight(1f), PaddingValues())
            if (vm.liveInPlayer) MiniPlayer(vm)
        }
        return
    }
    val tv = isTelevision()
    var guideOpen by rememberSaveable { mutableStateOf(false) }
    // Reordering drags rows of the list, and search results show in it.
    if (tv && guideOpen && !vm.reordering && !vm.searching) {
        GuideHome(
            vm,
            Modifier
                .weight(1f)
                .fillMaxHeight(),
            onMenu = onMenu,
            onClose = {
                guideOpen = false
                // Back on the list, the remote starts on the channel that's on again.
                start.placed = false
            },
        )
        return
    }
    val preview = remember { PreviewFocus() }.takeIf { tv && vm.current != null }
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight(),
    ) {
        // On TV the clock sits above the picture, leaving the group's name room beside the buttons.
        BrowseTopBar(vm, onMenu = null, clock = !tv, onGuide = if (tv) ({ guideOpen = true }) else null, search = false)
        ChannelList(vm, start, Modifier.weight(1f), preview = preview, entry = channelsEntry.takeIf { tv })
    }
    Column(
        Modifier
            // On TV the group's name needs the room in the list's header.
            .weight(if (tv) 0.76f else 0.85f)
            .fillMaxHeight()
            .then(if (tv) Modifier.padding(start = 20.dp) else Modifier.padding(12.dp)),
    ) {
        if (tv) {
            // As tall as the list's header, so the picture lines up with the channels.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                HeaderClock(vm.clock)
            }
        }
        if (vm.current != null) {
            PreviewPlayer(
                vm,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
                focus = preview,
            )
            ProgrammeInfo(vm, Modifier.weight(1f))
        } else {
            NoPreview(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
        }
    }
}

/** Where the preview goes while nothing's playing. */
@Composable
internal fun NoPreview(modifier: Modifier) {
    Box(modifier.background(Palette.Panel), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.LiveTv, contentDescription = null, tint = Palette.TextMuted)
            Spacer(Modifier.height(8.dp))
            Text("Pick a channel", color = Palette.TextMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val Section.icon: ImageVector
    get() = when (this) {
        Section.Live -> Icons.Outlined.LiveTv
        Section.Movies -> Icons.Outlined.Movie
        Section.Shows -> Icons.Outlined.VideoLibrary
    }

@Composable
private fun SectionBar(vm: MainViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .messagesAbove()
            .background(Palette.Panel)
            .navigationBarsPadding()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Section.entries.forEach { s ->
            val selected = vm.section == s
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { vm.selectSection(s) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    s.icon,
                    contentDescription = null,
                    tint = if (selected) Palette.Accent else Palette.TextMuted,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    s.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Palette.TextPrimary else Palette.TextMuted,
                )
            }
        }
    }
}

/**
 * Back from a group shows all channels, though the app reopens in the group; from there it takes a second press within
 * a few seconds to leave the app.
 */
@Composable
private fun LiveBackHandler(vm: MainViewModel) {
    var exitArmed by remember { mutableStateOf(false) }
    LaunchedEffect(exitArmed) {
        if (exitArmed) {
            delay(EXIT_CONFIRM_MS)
            exitArmed = false
        }
    }
    val showingAll = vm.selection == GroupSel.All
    BackHandler(enabled = vm.section == Section.Live && (!showingAll || !exitArmed)) {
        if (showingAll) {
            exitArmed = true
            vm.showMessage("Press back again to exit")
        } else {
            vm.selectGroup(GroupSel.All, keep = false)
        }
    }
}

private const val EXIT_CONFIRM_MS = 4_000L

/** Long enough that the remote can pass groups on its way down the menu without each one loading. */
private const val GROUP_PREVIEW_MS = 800L

@Composable
internal fun GroupChips(vm: MainViewModel) {
    val items = vm.groupItems
    if (items.isEmpty()) return
    val active = vm.activeSelection
    val selectedIndex = items.indexOfFirst { it.selection == active }
    val state = rememberLazyListState()
    val drag = rememberDragOrder(items, state)
    val reorder = rememberReorderableLazyListState(state) { from, to -> drag.move(from.index, to.index) }

    LaunchedEffect(active) {
        if (selectedIndex < 0) return@LaunchedEffect
        val layout = state.layoutInfo
        val chip = layout.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        val fullyVisible = chip != null && chip.offset >= layout.viewportStartOffset &&
            chip.offset + chip.size <= layout.viewportEndOffset
        if (!fullyVisible) state.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }

    // Room around the chips for the focused one to grow into.
    LazyRow(
        state = state,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(drag.items, key = { _, item -> item.key }) { index, item ->
            ReorderableGroup(
                vm = vm,
                reorder = reorder,
                drag = drag,
                listState = state,
                index = index,
                item = item,
                horizontal = true,
                onClick = { vm.selectGroup(item.selection) },
            ) { dragging, press ->
                GroupChip(item, selected = item.selection == active, dragging = dragging, press = press)
            }
        }
    }
}

/**
 * A group chip or side-menu row: long-press drags it to a new place, or opens its menu if it's let go in place. With a
 * remote, the menu picks it up for the arrows to move.
 */
@Composable
private fun LazyItemScope.ReorderableGroup(
    vm: MainViewModel,
    reorder: ReorderableLazyListState,
    drag: DragOrder<GroupItem>,
    listState: LazyListState,
    index: Int,
    item: GroupItem,
    horizontal: Boolean,
    onClick: () -> Unit,
    content: @Composable (dragging: Boolean, press: Modifier) -> Unit,
) {
    val movable = item.orderName != null
    ReorderableItem(reorder, key = item.key, enabled = movable, animateItemModifier = dragAnimation(drag)) { dragging ->
        var menuOpen by remember { mutableStateOf(false) }
        val drop = { order: List<GroupItem> -> vm.dropGroups(vm.section, order.mapNotNull { it.orderName }) }
        val press = drag.keyDragOf(item, index, listState, horizontal, canPass = { it.orderName != null }, onDrop = drop)
            .then(
                dragOrPress(
                    order = drag,
                    item = item,
                    draggable = movable,
                    onClick = onClick,
                    onLongPress = if (item.groupKey != null || item.selection is ChannelListSel) {
                        { menuOpen = true }
                    } else {
                        null
                    },
                    onDrop = drop,
                ),
            )
        content(dragging || drag.movingByKeys(item), press)
        GroupMenu(
            vm,
            item,
            menuOpen,
            onDismiss = { menuOpen = false },
            horizontal = horizontal,
            beforeMove = { listState.holdPositionFor(index) },
            onPickUp = {
                drag.pickUp(item, byKeys = true)
                vm.showMessage(moveHint(horizontal))
            },
        )
    }
}

/** Icons of the viewer's channel lists (the one each picked) and saved titles in the group menu. */
private val GroupItem.extraIcon: ImageVector?
    get() = when (selection) {
        is ChannelListSel -> listIconVector(listIcon)
        NewChannelList -> Icons.Filled.Add
        is SavedSel -> Icons.Filled.Bookmark
        else -> null
    }

@Composable
private fun GroupChip(item: GroupItem, selected: Boolean, dragging: Boolean, press: Modifier) {
    PillChip(
        item.title,
        selected = selected,
        press = press,
        dragging = dragging,
        icon = when (item.selection) {
            GroupSel.Favorites -> Icons.Filled.Star
            GroupSel.Recent, is GroupSel.Continue -> Icons.Outlined.History
            else -> item.extraIcon
        },
    ) { color ->
        if (item.locked) Icon(Icons.Filled.Lock, contentDescription = "Blocked", tint = color, modifier = Modifier.size(12.dp))
        if (dragging && isTelevision()) MovingMark(horizontal = true)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GroupPanel(
    vm: MainViewModel,
    onDone: () -> Unit,
    inlineActions: Boolean = false,
    menuFocus: MenuFocus? = null,
) {
    val sections = inlineActions && vm.hasVod
    Column(Modifier.fillMaxSize()) {
        Row(
            if (inlineActions) {
                Modifier.padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)
            } else {
                Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 10.dp)
            }
                // Nothing is above; a remote's up would go sideways, to the top bar beside the panel.
                .focusProperties { up = FocusRequester.Cancel },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                when {
                    vm.loadingGuide -> "Updating guide…"
                    vm.loadingPlaylist -> "Updating channels…"
                    else -> vm.source?.name.orEmpty().ifBlank { "ziptv" }
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (inlineActions) {
                IconButton(
                    onClick = { vm.open(Screen.Groups) },
                    // Nothing is to the left either; a remote's left would go down, to the sections below.
                    modifier = Modifier
                        .focusProperties { left = FocusRequester.Cancel }
                        .then(if (menuFocus != null && !sections) Modifier.focusRequester(menuFocus.top) else Modifier),
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Manage groups", tint = Palette.TextSecondary)
                }
                IconButton(onClick = { vm.open(Screen.Settings) }) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = Palette.TextSecondary)
                }
            }
        }
        if (sections) {
            SegmentedToggle(
                options = Section.entries.map { it.title },
                selected = vm.section.ordinal,
                onSelect = { vm.selectSection(Section.entries[it]) },
                compact = true,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
                selectedFocus = menuFocus?.top,
            )
        }
        SearchEntry(vm, docked = inlineActions, menuFocus = menuFocus, onDone = onDone)
        val items = vm.groupItems
        if (items.isEmpty() && vm.section != Section.Live && vm.vodLoading) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = Palette.TextMuted)
            }
        } else {
            val listState = rememberLazyListState()
            val drag = rememberDragOrder(items, listState)
            val reorder = rememberReorderableLazyListState(listState) { from, to -> drag.move(from.index, to.index) }
            val jumps = rememberListJumps(listState)
            if (menuFocus != null) {
                SideEffect {
                    menuFocus.focusSelected = {
                        jumps.focusOn(drag.items.indexOfFirst { it.selection == vm.activeSelection }.coerceAtLeast(0))
                    }
                }
            }
            // A remote going up and down the groups shows each one it stops on. Coming into the menu changes nothing.
            var browsing by remember { mutableStateOf(false) }
            var focused by remember { mutableStateOf<GroupSel?>(null) }
            LaunchedEffect(focused, browsing) {
                val target = focused
                if (target == null || !browsing) return@LaunchedEffect
                delay(GROUP_PREVIEW_MS)
                if (drag.dragged == null) vm.previewGroup(target)
            }
            LazyColumn(
                Modifier
                    .weight(1f)
                    .onFocusChanged {
                        menuFocus?.inGroups = it.hasFocus
                        if (!it.hasFocus) {
                            browsing = false
                            focused = null
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        val arrow = event.key == Key.DirectionUp || event.key == Key.DirectionDown
                        if (event.type == KeyEventType.KeyDown && (arrow || jumps.isJump(event))) browsing = true
                        drag.dragged == null && jumps.onKey(event)
                    },
                state = listState,
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                // Favorites, Recent and All come first, apart from the groups.
                val lastSpecial = drag.items.indexOfLast { it.orderName == null }.takeIf { it < drag.items.lastIndex }
                itemsIndexed(drag.items, key = { _, item -> item.key }) { index, item ->
                    ReorderableGroup(
                        vm = vm,
                        reorder = reorder,
                        drag = drag,
                        listState = listState,
                        index = index,
                        item = item,
                        horizontal = false,
                        onClick = {
                            vm.selectGroup(item.selection)
                            onDone()
                        },
                    ) { dragging, press ->
                        val selected = !vm.searching && item.selection == vm.activeSelection
                        Column {
                            GroupRow(
                                item,
                                selected = selected,
                                dragging = dragging,
                                press = Modifier
                                    .onFocusChanged { if (it.isFocused) focused = item.selection }
                                    .then(jumps.item(index))
                                    .then(press),
                            )
                            if (index == lastSpecial) {
                                HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = Palette.Divider)
                            }
                        }
                    }
                }
            }
        }
        if (!inlineActions) {
            HorizontalDivider(color = Palette.Divider)
            PanelAction(Icons.Outlined.Tune, "Manage groups") {
                onDone()
                vm.open(Screen.Groups)
            }
            PanelAction(Icons.Outlined.Settings, "Settings") {
                onDone()
                vm.open(Screen.Settings)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Search at the top of the group menu. Docked beside the list, the menu holds the search field too. */
@Composable
private fun SearchEntry(vm: MainViewModel, docked: Boolean, menuFocus: MenuFocus?, onDone: () -> Unit) {
    val row = remember { FocusRequester() }
    var started by remember { mutableStateOf(false) }
    if (docked && isTelevision()) {
        // Leaving search, the remote goes back to this row.
        LaunchedEffect(vm.searching) {
            when {
                vm.searching -> started = true
                started -> {
                    started = false
                    row.requestFocusWhenShown()
                }
            }
        }
    }
    val tracked = Modifier.onFocusChanged { menuFocus?.inSearch = it.hasFocus }
    if (docked && vm.searching) {
        Row(
            tracked
                .fillMaxWidth()
                .height(56.dp)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField(vm)
        }
        return
    }
    MenuRow(
        Icons.Filled.Search,
        "Search",
        selected = false,
        dragging = false,
        press = tracked
            .focusRequester(row)
            .clickable {
                vm.openSearch()
                onDone()
            },
    )
}

@Composable
private fun GroupRow(item: GroupItem, selected: Boolean, dragging: Boolean, press: Modifier) {
    val icon = when (item.selection) {
        GroupSel.Favorites -> Icons.Filled.Star
        GroupSel.All -> Icons.Outlined.Tv
        GroupSel.Recent, is GroupSel.Continue -> Icons.Outlined.History
        else -> item.extraIcon
    }
    MenuRow(icon, item.title, selected, dragging, press, locked = item.locked)
}

@Composable
private fun MenuRow(
    icon: ImageVector?,
    title: String,
    selected: Boolean,
    dragging: Boolean,
    press: Modifier,
    locked: Boolean = false,
) = SoftFocus {
    var focused by remember { mutableStateOf(false) }
    val quiet = if (focused) Palette.TextFocused else Palette.TextMuted
    val tv = isTelevision()
    Row(
        Modifier
            .fillMaxWidth()
            // As wide as the sections above, or Right from a row would find one of them before the channel list.
            .padding(horizontal = 8.dp, vertical = if (tv) 2.dp else 1.dp)
            .dragBackground(dragging, if (selected) Palette.Selected else Color.Transparent, RowShape)
            .clip(RowShape)
            .onFocusChanged { focused = it.hasFocus }
            .then(press)
            .then(if (selected) Modifier.selectedMark() else Modifier)
            .padding(
                start = if (tv) 12.dp else 8.dp,
                end = if (tv) 16.dp else 12.dp,
                top = if (tv) 9.dp else 11.dp,
                bottom = if (tv) 9.dp else 11.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // On TV a group's name, which has no icon, starts where the icons do: it needs the room.
        if (icon != null || !tv) {
            Box(Modifier.width(28.dp)) {
                if (icon != null) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (selected) Palette.Accent else quiet,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Text(
            title,
            style = if (tv) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            color = when {
                selected -> Palette.TextPrimary
                focused -> Palette.TextFocused
                else -> Palette.TextSecondary
            },
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
                .then(if (tv && focused) Modifier.basicMarquee() else Modifier),
        )
        if (locked) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = "Blocked",
                tint = quiet,
                modifier = Modifier.size(14.dp),
            )
        }
        if (dragging && isTelevision()) {
            Spacer(Modifier.width(6.dp))
            MovingMark()
        }
    }
}

@Composable
private fun GroupMenu(
    vm: MainViewModel,
    item: GroupItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
    horizontal: Boolean,
    beforeMove: () -> Unit,
    onPickUp: () -> Unit,
) {
    val list = item.selection as? ChannelListSel
    if (list != null) {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.ignoreHeldPress()) {
            val position = vm.channelLists.indexOfFirst { it.name == list.name }
            val last = vm.channelLists.lastIndex
            MoveMenuItems(position, last, horizontal = horizontal) { move ->
                onDismiss()
                beforeMove()
                vm.moveChannelList(list.name, move)
            }
            HorizontalDivider(color = Palette.Divider)
            MenuItem("Change icon…", listIconVector(item.listIcon)) {
                onDismiss()
                vm.requestListIcon(list.name)
            }
            MenuItem("Delete list", Icons.Outlined.Delete) {
                onDismiss()
                vm.deleteChannelList(list.name)
            }
        }
        return
    }
    val key = item.groupKey ?: return
    val noun = if (item.selection is GroupSel.Vod) "category" else "group"
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.ignoreHeldPress()) {
        val name = item.orderName
        val position = name?.let { vm.groupPosition(vm.section, it) }
        if (name != null && position != null) {
            MoveMenuItems(
                position.index,
                position.last,
                horizontal = horizontal,
                onPickUp = {
                    onDismiss()
                    onPickUp()
                },
            ) { move ->
                onDismiss()
                beforeMove()
                vm.moveGroup(vm.section, name, move)
            }
            HorizontalDivider(color = Palette.Divider)
        }
        MenuItem(
            if (item.locked) "Unblock $noun" else "Block $noun",
            if (item.locked) Icons.Outlined.LockOpen else Icons.Filled.Lock,
        ) {
            onDismiss()
            vm.setBlocked(key, !item.locked)
        }
        MenuItem("Hide $noun", Icons.Outlined.VisibilityOff) {
            onDismiss()
            vm.hideGroup(key)
        }
    }
}

@Composable
private fun PanelAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    // Lined up with the group rows above it.
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RowShape)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 12.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
    }
}

/**
 * [onGuide], when given, takes the guide button in place of opening the guide's own screen; [guideShown] marks it.
 * Without [search], search is left to the group menu beside the bar.
 */
@Composable
internal fun BrowseTopBar(
    vm: MainViewModel,
    onMenu: (() -> Unit)?,
    clock: Boolean = onMenu == null,
    onGuide: (() -> Unit)? = null,
    guideShown: Boolean = false,
    search: Boolean = true,
) {
    val searchButton = remember { FocusRequester() }
    val orderButton = remember { FocusRequester() }
    var started by remember { mutableStateOf<FocusRequester?>(null) }
    if (isTelevision()) {
        // Leaving search or reordering, the remote goes back to the button that started it.
        LaunchedEffect(vm.searching, vm.reordering) {
            when {
                vm.searching -> if (search) started = searchButton
                vm.reordering -> started = orderButton
                else -> started?.let {
                    started = null
                    it.requestFocusWhenShown()
                }
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            vm.reordering -> ReorderBar(vm)
            vm.searching && search -> SearchField(vm)
            else -> {
                if (onMenu != null) {
                    IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, contentDescription = "Groups") }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(enabled = onMenu != null) { onMenu?.invoke() }
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        vm.selectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            vm.section == Section.Live -> plural(vm.listChannels.size, "channel")
                            vm.vodLoading -> "Loading…"
                            else -> plural(vm.posters.size, "title")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.TextMuted,
                    )
                }
                if (clock) HeaderClock(vm.clock, Modifier.padding(horizontal = 8.dp))
                if (vm.canSortChannels) OrderButton(vm, Modifier.focusRequester(orderButton))
                if (vm.canSortVod) VodSortButton(vm)
                if (vm.section == Section.Live) {
                    IconButton(onClick = onGuide ?: vm::openGuide) {
                        Icon(
                            Icons.Outlined.ViewTimeline,
                            contentDescription = "TV guide",
                            tint = if (guideShown) Palette.Accent else LocalContentColor.current,
                        )
                    }
                }
                if (search) {
                    IconButton(onClick = vm::openSearch, modifier = Modifier.focusRequester(searchButton)) {
                        Icon(Icons.Filled.Search, contentDescription = "Search")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderClock(clock: Long, modifier: Modifier = Modifier) {
    val time = rememberTimeFormatter()
    Text(time(clock), style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary, modifier = modifier)
}

/** How channel lists are sorted; a list in its default order can also be put in an order of the viewer's own. */
@Composable
private fun OrderButton(vm: MainViewModel, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = modifier) {
            Icon(vm.channelSort.icon, contentDescription = "Channel order: ${vm.channelSort.label}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ChannelSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(sort.label) },
                    leadingIcon = {
                        if (sort == vm.channelSort) Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.Accent)
                    },
                    onClick = {
                        open = false
                        vm.chooseChannelSort(sort)
                    },
                )
            }
            if (vm.canReorder) {
                HorizontalDivider(color = Palette.Divider)
                MenuItem("Reorder list…", Icons.Outlined.SwapVert) {
                    open = false
                    vm.startReorder()
                }
            }
        }
    }
}

/** How the movies or shows on screen are sorted. */
@Composable
private fun VodSortButton(vm: MainViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(vm.vodSort.icon, contentDescription = "Sort: ${vm.vodSort.label}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            VodSort.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(sort.label) },
                    leadingIcon = {
                        if (sort == vm.vodSort) Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.Accent)
                    },
                    onClick = {
                        open = false
                        vm.chooseVodSort(sort)
                    },
                )
            }
        }
    }
}

private val VodSort.label: String
    get() = when (this) {
        VodSort.Default -> "Default order"
        VodSort.Rating -> "Top rated"
        VodSort.Added -> "Recently added"
        VodSort.Name -> "A–Z"
    }

private val VodSort.icon: ImageVector
    get() = when (this) {
        VodSort.Default -> Icons.AutoMirrored.Filled.Sort
        VodSort.Rating -> Icons.Filled.Star
        VodSort.Added -> Icons.Outlined.NewReleases
        VodSort.Name -> Icons.Filled.SortByAlpha
    }

private val ChannelSort.label: String
    get() = when (this) {
        ChannelSort.Default -> "Default order"
        ChannelSort.Name -> "A–Z"
        ChannelSort.LastWatched -> "Last watched"
    }

private val ChannelSort.icon: ImageVector
    get() = when (this) {
        ChannelSort.Default -> Icons.AutoMirrored.Filled.Sort
        ChannelSort.Name -> Icons.Filled.SortByAlpha
        ChannelSort.LastWatched -> Icons.Outlined.History
    }

@Composable
private fun RowScope.ReorderBar(vm: MainViewModel) {
    IconButton(onClick = vm::cancelReorder) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
    Column(Modifier.weight(1f)) {
        Text(
            vm.selectionTitle,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (isTelevision()) "Select a channel to move it" else "Drag, or tap a channel to move it",
            style = MaterialTheme.typography.labelSmall,
            color = Palette.TextMuted,
        )
    }
    Box {
        var sortOpen by remember { mutableStateOf(false) }
        IconButton(onClick = { sortOpen = true }) { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort") }
        DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
            MenuItem("Sort by name", Icons.Filled.SortByAlpha) {
                sortOpen = false
                vm.sortReorderItems(byName = true)
            }
            MenuItem("Sort by number", Icons.Filled.FormatListNumbered) {
                sortOpen = false
                vm.sortReorderItems(byName = false)
            }
        }
    }
    PillButton("Done", onClick = vm::finishReorder, modifier = Modifier.padding(start = 4.dp, end = 8.dp))
}

@Composable
private fun RowScope.SearchField(vm: MainViewModel) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val hint = when (vm.section) {
        Section.Live -> "Search channels"
        Section.Movies -> "Search movies"
        Section.Shows -> "Search shows"
    }
    val listen = rememberSpeechInput(hint) { said ->
        vm.updateQuery(said.trim())
        keyboard?.hide()
    }
    IconButton(onClick = vm::closeSearch) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search")
    }
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (vm.query.isEmpty()) {
            Text(hint, color = Palette.TextMuted, style = MaterialTheme.typography.bodyLarge)
        }
        BasicTextField(
            value = vm.query,
            onValueChange = vm::updateQuery,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Palette.TextPrimary),
            cursorBrush = SolidColor(Palette.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    if (listen == null || !event.isVoiceKey) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyUp) listen()
                    true
                },
        )
    }
    if (vm.query.isNotEmpty()) {
        IconButton(onClick = { vm.updateQuery("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ChannelList(
    vm: MainViewModel,
    start: StartFocus,
    modifier: Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    preview: PreviewFocus? = null,
    entry: ChannelsEntry? = null,
) {
    if (vm.reordering) {
        ReorderList(vm, modifier, contentPadding)
        return
    }
    val channels = vm.listChannels
    val listState = vm.channelListState
    val drag = rememberDragOrder(channels, listState)
    val reorder = rememberReorderableLazyListState(listState) { from, to -> drag.move(from.index, to.index) }

    LaunchedEffect(vm.scrollRequest) {
        val target = vm.scrollRequest ?: return@LaunchedEffect
        val visible = listState.layoutInfo.visibleItemsInfo
        val onScreen = visible.any { it.index == target } && visible.lastOrNull()?.index != target
        if (target == 0 || !onScreen) listState.scrollToItem((target - 2).coerceAtLeast(0))
        vm.scrollRequest = null
    }

    val tv = isTelevision()
    if (channels.isEmpty()) {
        val (title, message) = when {
            vm.searching && vm.query.isNotBlank() -> "No matches" to "No channel names contain “${vm.query.trim()}”."
            vm.searching -> "Search" to "Type a channel name."
            vm.selection == GroupSel.Favorites ->
                "No favorites yet" to "${if (tv) "Hold OK on" else "Long-press"} any channel to save it here."
            vm.selection is ChannelListSel -> "“${vm.selectionTitle}” is empty" to
                "${if (tv) "Hold OK on" else "Long-press"} any channel and add it to “${vm.selectionTitle}”."
            else -> "Nothing here" to "This group has no visible channels."
        }
        EmptyState(title, message, modifier)
        return
    }

    val draggable = vm.canDragChannels
    val withinGroups = vm.selection == GroupSel.All
    val onReorder: (() -> Unit)? = if (vm.canReorder) vm::startReorder else null
    val startFocus = remember { FocusRequester() }
    var startChannel by remember { mutableStateOf(vm.current?.index) }
    if (tv) {
        // The remote starts on the channel that's on, also when coming back from the full-screen player, or else at
        // the top of the list.
        LaunchedEffect(Unit) {
            if (start.placed) return@LaunchedEffect
            start.placed = true
            if (startChannel != null && startFocus.requestFocusWhenShown()) return@LaunchedEffect
            startChannel = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? Int ?: return@LaunchedEffect
            startFocus.requestFocusWhenShown()
        }
    }
    val jumps = rememberListJumps(listState)
    if (preview != null) {
        DisposableEffect(preview, jumps) {
            preview.backToList = jumps::refocus
            onDispose { preview.backToList = null }
        }
    }
    if (entry != null) {
        DisposableEffect(entry, jumps) {
            entry.target = {
                jumps.refocus()
                FocusRequester.Cancel
            }
            onDispose { entry.target = { null } }
        }
    }
    val platformScroll = LocalBringIntoViewSpec.current
    val rowScroll = remember(platformScroll, tv) { if (tv) OnlyIntoView(platformScroll) else platformScroll }
    val list: @Composable (Modifier) -> Unit = { listModifier ->
        CompositionLocalProvider(LocalBringIntoViewSpec provides rowScroll) {
            LazyColumn(
                listModifier.onPreviewKeyEvent { drag.dragged == null && jumps.onKey(it) },
                state = listState,
                contentPadding = contentPadding,
            ) {
                itemsIndexed(drag.items, key = { _, channel -> channel.index }) { index, channel ->
                    val picked = drag.dragged
                    ReorderableItem(
                        reorder,
                        key = channel.index,
                        enabled = picked == null || !withinGroups || picked.group == channel.group,
                        animateItemModifier = dragAnimation(drag),
                    ) { dragging ->
                        var menuOpen by remember { mutableStateOf(false) }
                        val drop = { order: List<Channel> -> vm.dropChannel(channel, order) }
                        ChannelRow(
                            channel = channel,
                            guideLogo = vm.guideLogo(channel),
                            playing = vm.isPlaying(channel),
                            favorite = vm.isFavorite(channel),
                            now = vm.nowFor(channel),
                            clock = vm.clock,
                            dragging = dragging || drag.movingByKeys(channel),
                            press = drag
                                .keyDragOf(
                                    channel,
                                    index,
                                    listState,
                                    canPass = { !withinGroups || it.group == channel.group },
                                    onDrop = drop,
                                )
                                .then(jumps.item(index))
                                .then(
                                    if (channel.index == startChannel) {
                                        Modifier.focusRequester(startFocus)
                                    } else {
                                        Modifier
                                    },
                                )
                                .focusProperties { if (preview != null) right = preview.video }
                                .then(
                                    dragOrPress(
                                        order = drag,
                                        item = channel,
                                        draggable = draggable,
                                        onClick = { vm.onChannelClick(channel, channels) },
                                        onLongPress = { menuOpen = true },
                                        onDrop = drop,
                                    ),
                                ),
                        )
                        ChannelMenu(
                            vm,
                            channel,
                            menuOpen,
                            onDismiss = { menuOpen = false },
                            onReorder = onReorder,
                            onPickUp = {
                                drag.pickUp(channel, byKeys = true)
                                vm.showMessage(moveHint())
                            },
                        )
                    }
                }
            }
        }
    }
    if (tv) {
        // Pulling takes a touch screen. On TV, a focused row near the top, which the list moves toward the middle but
        // can't, would count as a pull.
        list(modifier)
        return
    }
    val refreshState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = vm.loadingPlaylist,
        onRefresh = vm::refreshChannels,
        modifier = modifier,
        state = refreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = refreshState,
                isRefreshing = vm.loadingPlaylist,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = Palette.Raised,
                color = Palette.Accent,
            )
        },
    ) {
        list(Modifier.fillMaxSize())
    }
}

/**
 * On TV a list scrolls on every focus move to keep the focused row 30% of the way down, so the whole list shifts under
 * the remote. This leaves a row that's fully on screen where it is, and scrolls one that isn't only as far as it takes
 * to show all of it. It's asked again on every frame of the scroll, so once the row is in, it answers nothing.
 */
@OptIn(ExperimentalFoundationApi::class)
private class OnlyIntoView(private val platform: BringIntoViewSpec) : BringIntoViewSpec {
    override val scrollAnimationSpec: AnimationSpec<Float> get() = platform.scrollAnimationSpec

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val end = offset + size
        return when {
            offset >= 0f && end <= containerSize -> 0f
            offset < 0f || size > containerSize -> offset
            else -> end - containerSize
        }
    }
}

@Composable
private fun ReorderList(vm: MainViewModel, modifier: Modifier, contentPadding: PaddingValues) {
    val listState = vm.reorderListState
    val haptics = LocalHapticFeedback.current
    val state = rememberReorderableLazyListState(listState) { from, to -> vm.dragReorderItem(from.index, to.index) }
    val tv = isTelevision()
    val startFocus = remember { FocusRequester() }
    var startChannel by remember { mutableStateOf<Int?>(null) }
    if (tv) {
        // The remote starts on the first row on screen, ready to pick a channel to move.
        LaunchedEffect(Unit) {
            withFrameNanos { }
            startChannel = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? Int ?: return@LaunchedEffect
            startFocus.requestFocusWhenShown()
        }
    }
    // The channel the remote is moving, and where it was picked up.
    var picked by remember { mutableStateOf<Int?>(null) }
    var pickedFrom by remember { mutableIntStateOf(0) }

    LazyColumn(modifier, state = listState, contentPadding = contentPadding) {
        itemsIndexed(vm.reorderItems, key = { _, channel -> channel.index }) { index, channel ->
            ReorderableItem(state, key = channel.index) { dragging ->
                var menuOpen by remember { mutableStateOf(false) }
                val moving = picked == channel.index
                val pickUp = {
                    picked = channel.index
                    pickedFrom = index
                    vm.showMessage(moveHint())
                }
                val at = { vm.reorderItems.indexOfFirst { it.index == channel.index } }
                val moveTo = { to: Int ->
                    val from = at()
                    if (from != to && to in vm.reorderItems.indices) {
                        listState.holdPositionFor(from)
                        vm.dragReorderItem(from, to)
                    }
                }
                Box {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .dragBackground(dragging || moving, Palette.Background, RowShape)
                            .clip(RowShape)
                            .then(
                                keyDrag(
                                    moving,
                                    index,
                                    onStep = { step -> moveTo(at() + step) },
                                    onDrop = { picked = null },
                                    onCancel = {
                                        moveTo(pickedFrom)
                                        picked = null
                                    },
                                ),
                            )
                            .then(if (channel.index == startChannel) Modifier.focusRequester(startFocus) else Modifier)
                            .then(
                                if (tv) {
                                    Modifier
                                        .keyLongPress(onClick = pickUp, onLongPress = { menuOpen = true })
                                        .clickable(onClick = pickUp)
                                } else {
                                    Modifier.clickable { menuOpen = true }
                                },
                            )
                            .padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChannelLogo(channel, vm.guideLogo(channel), Modifier.size(width = 48.dp, height = 34.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            channel.label(),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (moving) MovingMark()
                        IconButton(onClick = { vm.moveReorderItem(index, Move.Top) }, enabled = index > 0) {
                            Icon(
                                Icons.Filled.VerticalAlignTop,
                                contentDescription = "Move to top",
                                tint = if (index > 0) Palette.TextSecondary else Palette.Divider,
                            )
                        }
                        Icon(
                            Icons.Filled.DragHandle,
                            contentDescription = "Drag to move",
                            tint = Palette.TextSecondary,
                            modifier = Modifier
                                .draggableHandle(
                                    onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                )
                                .padding(12.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        modifier = Modifier.ignoreHeldPress(),
                    ) {
                        MoveMenuItems(
                            index,
                            vm.reorderItems.lastIndex,
                            inGroup = false,
                            onPickUp = {
                                menuOpen = false
                                pickUp()
                            },
                        ) { move ->
                            menuOpen = false
                            vm.moveReorderItem(index, move)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterGrid(vm: MainViewModel, start: StartFocus, modifier: Modifier, contentPadding: PaddingValues) {
    val posters = vm.posters
    val gridState = vm.posterGridState
    val noun = if (vm.section == Section.Movies) "movies" else "shows"
    val openedFocus = remember { FocusRequester() }
    if (isTelevision()) {
        // The remote comes back to the title it opened.
        LaunchedEffect(Unit) {
            if (start.placed) return@LaunchedEffect
            start.placed = true
            openedFocus.requestFocusWhenShown()
        }
    }

    LaunchedEffect(vm.gridScrollRequest) {
        if (vm.gridScrollRequest) {
            gridState.scrollToItem(0)
            vm.gridScrollRequest = false
        }
    }

    val error = vm.vodError
    when {
        vm.searching && vm.searchLoading -> LoadingState("Loading all $noun…", modifier)
        vm.searching && vm.query.isBlank() -> EmptyState("Search", "Type a title to search all $noun.", modifier)
        posters.isEmpty() && vm.vodLoading && !vm.searching -> LoadingState(null, modifier)
        posters.isEmpty() && error != null && !vm.searching -> EmptyState("Couldn't load $noun", error, modifier) {
            TextButton(onClick = vm::retryVod) { Text("Retry") }
        }
        posters.isEmpty() && !vm.searching && vm.activeSelection is SavedSel -> EmptyState(
            "Nothing saved yet",
            "${if (isTelevision()) "Hold OK on" else "Long-press"} any of the $noun and choose Save to keep it here.",
            modifier,
        )
        posters.isEmpty() -> EmptyState(
            if (vm.searching) "No matches" else "Nothing here",
            if (vm.searching) "No titles contain “${vm.query.trim()}”." else "This category is empty.",
            modifier,
        )
        // The padding leaves room for the focused poster to grow into.
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(108.dp),
            state = gridState,
            modifier = modifier,
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = 16.dp + contentPadding.calculateBottomPadding(),
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(posters, key = { it.key }) { poster ->
                PosterTile(
                    poster = poster,
                    modifier = if (poster.key == vm.openedPosterKey) Modifier.focusRequester(openedFocus) else Modifier,
                    onClick = { vm.openPoster(poster) },
                    onRemove = poster.entry?.let { entry -> { vm.removeWatched(entry) } }
                        ?: poster.saved?.let { saved -> { vm.removeSaved(saved) } },
                    removeLabel = if (poster.saved != null) "Remove from Saved" else "Remove from Continue watching",
                    saved = if (poster.saved != null) null else vm.posterSaved(poster),
                    onToggleSave = { vm.toggleSavedPoster(poster) },
                )
            }
        }
    }
}

@Composable
private fun LoadingState(message: String?, modifier: Modifier) {
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp, color = Palette.Accent)
        if (message != null) {
            Spacer(Modifier.height(12.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    guideLogo: String?,
    playing: Boolean,
    favorite: Boolean,
    now: Programme?,
    clock: Long,
    dragging: Boolean,
    press: Modifier,
) = SoftFocus {
    var focused by remember { mutableStateOf(false) }
    val tv = isTelevision()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (tv) 12.dp else 8.dp, vertical = if (tv) 2.dp else 0.dp)
            .dragBackground(dragging, if (playing) Palette.Selected else Color.Transparent, RowShape)
            .clip(RowShape)
            .onFocusChanged { focused = it.hasFocus }
            .then(press)
            .then(if (playing) Modifier.selectedMark() else Modifier)
            .padding(
                start = if (tv) 16.dp else 12.dp,
                end = if (tv) 14.dp else 8.dp,
                top = if (tv) 9.dp else 8.dp,
                bottom = if (tv) 9.dp else 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(
            channel,
            guideLogo,
            Modifier.size(width = if (tv) 62.dp else 56.dp, height = if (tv) 38.dp else 40.dp),
        )
        Spacer(Modifier.width(if (tv) 14.dp else 12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    channel.label(),
                    // A notch smaller on TV so more channels fit, and a name too long for the row scrolls
                    // while it's focused instead of being cut off.
                    style = if (tv) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                    fontWeight = if (tv) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (playing || focused) Palette.TextPrimary else Palette.TextPrimary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .then(if (tv && focused) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier),
                )
                if (favorite) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favorite",
                        tint = Palette.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            if (now != null) {
                Spacer(Modifier.height(if (tv) 2.dp else 0.dp))
                Text(
                    now.title,
                    style = if (tv) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
                    fontWeight = if (tv) FontWeight.Normal else null,
                    color = if (focused) Palette.TextFocused else Palette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (tv && focused) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier,
                )
                Spacer(Modifier.height(if (tv) 6.dp else 5.dp))
                ThinProgress(now.progress(clock), Modifier.fillMaxWidth(if (tv) 0.45f else 0.6f))
            }
        }
        if (dragging && tv) {
            Spacer(Modifier.width(8.dp))
            MovingMark()
        }
    }
}

@Composable
private fun ChannelMenu(
    vm: MainViewModel,
    channel: Channel,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onReorder: (() -> Unit)?,
    onPickUp: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.ignoreHeldPress()) {
        val favorite = vm.isFavorite(channel)
        MenuItem(
            if (favorite) "Remove from favorites" else "Add to favorites",
            if (favorite) Icons.Outlined.StarBorder else Icons.Filled.Star,
        ) {
            onDismiss()
            vm.toggleFavorite(channel)
        }
        if (vm.selection == GroupSel.Recent && !vm.searching) {
            MenuItem("Remove from Recent", Icons.Outlined.HistoryToggleOff) {
                onDismiss()
                vm.removeRecent(channel)
            }
        }
        HorizontalDivider(color = Palette.Divider)
        ListMenuItems(vm, channel, onDismiss)
        val position = vm.movePosition(channel)
        if (position != null) {
            HorizontalDivider(color = Palette.Divider)
            MoveMenuItems(
                position.index,
                position.last,
                position.inGroup,
                onPickUp = {
                    onDismiss()
                    onPickUp()
                },
            ) { move ->
                onDismiss()
                vm.moveChannel(channel, move)
            }
        }
        if (onReorder != null) {
            MenuItem("Reorder list…", Icons.Outlined.SwapVert) {
                onDismiss()
                onReorder()
            }
        }
    }
}

/** Adds [channel] to each of the viewer's lists, or takes it off one that has it, and makes a new list for it. */
@Composable
private fun ListMenuItems(vm: MainViewModel, channel: Channel, onDismiss: () -> Unit) {
    val holding = vm.listsOf(channel)
    vm.channelLists.forEach { list ->
        val inList = list.name in holding
        MenuItem(
            if (inList) "Remove from “${list.name}”" else "Add to “${list.name}”",
            if (inList) Icons.AutoMirrored.Filled.PlaylistAddCheck else Icons.AutoMirrored.Filled.PlaylistAdd,
        ) {
            onDismiss()
            vm.toggleInList(channel, list.name)
        }
    }
    MenuItem("New list…", Icons.Filled.Add) {
        onDismiss()
        vm.requestNewList(channel)
    }
}

/**
 * The channel that's on, with no buttons over it: selecting it goes full screen. With [onLeft], the remote can stop on
 * the picture, and Left from it calls [onLeft].
 */
@Composable
internal fun PreviewPlayer(
    vm: MainViewModel,
    modifier: Modifier,
    focus: PreviewFocus? = null,
    onLeft: (() -> Unit)? = null,
) {
    var videoFocused by remember { mutableStateOf(false) }
    Box(modifier.background(Color.Black)) {
        // Browsing past an HDR channel shouldn't blank a TV going into HDR and out again: only full screen goes in.
        VideoSurface(vm.tv, Modifier.fillMaxSize(), hdr = !isTelevision())
        val left = focus?.backToList ?: onLeft
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (focus == null && onLeft == null) {
                        Modifier.clickable(onClick = vm::enterFullscreen)
                    } else {
                        Modifier
                            .pictureFocus(videoFocused, RectangleShape, scale = 1f)
                            .onFocusChanged { videoFocused = it.isFocused }
                            .then(if (focus != null) Modifier.focusRequester(focus.video) else Modifier)
                            .onPreviewKeyEvent { event ->
                                val handled = left != null && event.key == Key.DirectionLeft
                                if (handled && event.type == KeyEventType.KeyDown) left?.invoke()
                                handled
                            }
                            // A row's focus fill would hide the video.
                            .clickable(interactionSource = null, indication = null, onClick = vm::enterFullscreen)
                    },
                ),
        )
        PlayerStatus(
            vm.tv.buffering,
            vm.tv.error,
            onRetry = vm::retryPlayback,
            tuning = vm.tuningTo != null,
            reconnecting = vm.tv.reconnecting,
        )
    }
}

@Composable
internal fun ProgrammeInfo(vm: MainViewModel, modifier: Modifier) {
    val channel = vm.current ?: return
    val time = rememberTimeFormatter()
    val clock = vm.clock
    val now = vm.currentGuide.firstOrNull { it.start <= clock && it.stop > clock }
    val next = vm.currentGuide.firstOrNull { it.start >= (now?.stop ?: clock) }
    val favorite = vm.isFavorite(channel)
    val tv = isTelevision()

    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = if (tv) 20.dp else 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                channel.label(),
                style = MaterialTheme.typography.titleMedium,
                // On TV the column is narrow beside its two buttons.
                maxLines = if (tv) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vm.toggleFavorite(channel) }) {
                Icon(
                    if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (favorite) "Remove from favorites" else "Add to favorites",
                    tint = if (favorite) Palette.Accent else Palette.TextSecondary,
                )
            }
            Box {
                var listsOpen by remember { mutableStateOf(false) }
                val inAny = vm.listsOf(channel).isNotEmpty()
                IconButton(onClick = { listsOpen = true }) {
                    Icon(
                        if (inAny) Icons.AutoMirrored.Filled.PlaylistAddCheck
                        else Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Add to a list",
                        tint = if (inAny) Palette.Accent else Palette.TextSecondary,
                    )
                }
                DropdownMenu(
                    expanded = listsOpen,
                    onDismissRequest = { listsOpen = false },
                    modifier = Modifier.ignoreHeldPress(),
                ) {
                    ListMenuItems(vm, channel, onDismiss = { listsOpen = false })
                }
            }
        }
        if (now != null) {
            Spacer(Modifier.height(if (tv) 10.dp else 0.dp))
            Text(now.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(if (tv) 6.dp else 2.dp))
            Text(
                "${time(now.start)} – ${time(now.stop)}",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.TextMuted,
            )
            ThinProgress(
                now.progress(clock),
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (tv) 12.dp else 8.dp),
            )
            now.description?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    lineHeight = if (tv) 22.sp else TextUnit.Unspecified,
                    maxLines = if (tv) 4 else 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(channel.group, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted)
        }
        if (next != null) {
            Spacer(Modifier.height(if (tv) 24.dp else 14.dp))
            Text(
                "NEXT · ${time(next.start)}",
                style = sectionLabelStyle(),
                color = Palette.TextMuted,
            )
            Spacer(Modifier.height(if (tv) 4.dp else 0.dp))
            Text(
                next.title,
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
