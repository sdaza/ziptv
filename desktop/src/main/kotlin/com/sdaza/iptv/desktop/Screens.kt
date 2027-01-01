package com.sdaza.iptv.desktop

import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Theaters
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import com.sdaza.iptv.data.Move
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.data.ChannelListSel
import com.sdaza.iptv.data.ChannelSort
import com.sdaza.iptv.data.GroupChange
import com.sdaza.iptv.data.LIST_ICONS
import com.sdaza.iptv.data.VodSort
import com.sdaza.iptv.data.DEFAULT_USER_AGENT
import com.sdaza.iptv.data.GroupSel
import com.sdaza.iptv.data.PlaylistSource
import com.sdaza.iptv.data.Programme
import com.sdaza.iptv.data.Section
import com.sdaza.iptv.data.groupKey
import com.sdaza.iptv.data.SourceType
import kotlinx.coroutines.delay
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.isActive
import java.awt.Desktop
import java.net.URI
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val day: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

internal fun formatTime(epoch: Long): String =
    Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).format(clock)

internal fun formatDay(epoch: Long): String =
    Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).format(day)

private fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
fun StartupScreen(model: DesktopModel) {
    val status = when {
        model.guideBusy -> "Updating TV guide…"
        model.playlist == null -> "Loading channels…"
        model.busy -> "Checking for channel changes…"
        else -> "Opening TV guide…"
    }
    val glow = Brush.radialGradient(listOf(Palette.Accent.copy(alpha = 0.16f), Palette.Background))
    Column(
        Modifier.fillMaxSize().background(Palette.Background).background(glow),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource("ziptv.png"), contentDescription = null, modifier = Modifier.size(52.dp))
            Text("ziptv", fontSize = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, color = Palette.TextPrimary)
        }
        Spacer(Modifier.height(32.dp))
        LinearProgressIndicator(
            Modifier.width(280.dp).height(4.dp).clip(CircleShape),
            color = Palette.Accent, trackColor = Palette.TextPrimary.copy(alpha = 0.12f),
        )
        Spacer(Modifier.height(16.dp))
        Text(status, fontSize = 17.sp, color = Palette.TextPrimary)
        Column(Modifier.height(104.dp).padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (model.guideBusy && model.playlist != null) {
                Button(onClick = model::watchNow, modifier = Modifier.hand()) { Text("Watch now") }
                Text("The guide will keep updating in the background.", color = Palette.TextSecondary)
            }
        }
    }
}

@Composable
fun Shell(model: DesktopModel) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.key != Key.Escape || !model.theater) false
                else {
                    model.theater = false
                    true
                }
            },
    ) {
        if (!model.theater) TopBar(model)
        if (model.busy || model.guideBusy) {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Palette.Accent, trackColor = Palette.Divider)
        }
        model.banner?.let { Banner(it, onUndo = model.bannerUndo?.let { { model.undoBanner() } }) }
        model.error?.takeIf { model.playlist != null }?.let { Banner(it, error = true) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                model.theater -> PlayerPane(model, Modifier.fillMaxSize(), expanded = true)
                model.page == Page.Settings -> SettingsScreen(model)
                model.page == Page.Movies -> VodScreen(model, Section.Movies)
                model.page == Page.Shows -> VodScreen(model, Section.Shows)
                else -> LiveLayout(model, guide = model.page == Page.Guide)
            }
        }
        model.pinPrompt?.let { PinDialog(model) }
        if (model.newListOpen) NewListDialog(model)
        model.listIconFor?.let { ListIconDialog(model, it) }
    }
}

@Composable
private fun TopBar(model: DesktopModel) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).background(Palette.Panel).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("ziptv", fontWeight = FontWeight.SemiBold, color = Palette.TextPrimary)
        Spacer(Modifier.width(16.dp))
        PageChip(Icons.Outlined.LiveTv, "TV", model.page == Page.Live || model.page == Page.Guide) {
            if (model.page != Page.Guide) model.showPage(Page.Live)
        }
        if (model.hasVod) {
            PageChip(Icons.Outlined.Movie, "Movies", model.page == Page.Movies) { model.showPage(Page.Movies) }
            PageChip(Icons.Outlined.VideoLibrary, "Shows", model.page == Page.Shows) { model.showPage(Page.Shows) }
        }
        // The guide belongs to live TV: it shows only there, not over Movies, Shows or Settings.
        if (model.page == Page.Live || model.page == Page.Guide) {
            Spacer(Modifier.width(12.dp))
            Segmented2("Channels" to (model.page == Page.Live), "Guide" to (model.page == Page.Guide)) { guide ->
                model.showPage(if (guide) Page.Guide else Page.Live)
            }
        }
        Spacer(Modifier.weight(1f))
        val vodSection = when (model.page) {
            Page.Movies -> Section.Movies
            Page.Shows -> Section.Shows
            else -> null
        }
        if (model.page == Page.Live || model.page == Page.Guide || vodSection != null) {
            SearchPill(
                value = if (vodSection != null) model.vodQuery else model.query,
                placeholder = if (vodSection != null) "Search ${vodSection.title.lowercase()}" else "Search channels",
            ) { if (vodSection != null) model.searchVod(vodSection, it) else model.query = it }
            Spacer(Modifier.width(6.dp))
        }
        IconButton(onClick = { model.refresh() }, modifier = Modifier.size(36.dp).hand()) {
            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp), tint = Palette.TextSecondary)
        }
        IconButton(onClick = { model.showPage(Page.Settings) }, modifier = Modifier.size(36.dp).hand()) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = "Settings",
                modifier = Modifier.size(18.dp),
                tint = if (model.page == Page.Settings) Palette.Accent else Palette.TextSecondary,
            )
        }
    }
}

/** A slim rounded search box: no outline until it has the focus, and then only a soft one. */
@Composable
private fun SearchPill(value: String, placeholder: String, onValue: (String) -> Unit) {
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    Row(
        Modifier.width(220.dp).height(32.dp).clip(RoundedCornerShape(16.dp)).background(Palette.Raised)
            .border(1.dp, if (focused) Palette.TextMuted.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(16.dp))
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = Palette.TextMuted)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, color = Palette.TextMuted, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValue,
                singleLine = true,
                interactionSource = focus,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Palette.TextPrimary),
                cursorBrush = SolidColor(Palette.Accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Clear search",
                modifier = Modifier.size(16.dp).hand().clickable { onValue("") },
                tint = Palette.TextMuted,
            )
        }
    }
}

@Composable
private fun PageChip(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Palette.Highlight else Color.Transparent)
            .hand()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (selected) Palette.Accent else Palette.TextSecondary)
        Spacer(Modifier.width(6.dp))
        Text(label, color = if (selected) Palette.TextPrimary else Palette.TextSecondary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Banner(text: String, error: Boolean = false, onUndo: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().background(if (error) Color(0xFF3A1C1C) else Palette.Raised).padding(horizontal = 16.dp, vertical = 4.dp)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.weight(1f).padding(vertical = 4.dp),
            color = if (error) Palette.Error else Palette.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        if (onUndo != null) {
            Text(
                "Undo",
                Modifier.hand().clickable(onClick = onUndo).padding(horizontal = 8.dp, vertical = 4.dp),
                color = Palette.Accent,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun LiveLayout(model: DesktopModel, guide: Boolean) {
    Row(Modifier.fillMaxSize()) {
        GroupsColumn(model, Modifier.width(260.dp).fillMaxHeight())
        if (guide) GuideColumn(model, Modifier.weight(1f).fillMaxHeight())
        else ChannelColumn(model, Modifier.width(420.dp).fillMaxHeight())
        PlayerPane(model, Modifier.weight(if (guide) 0.7f else 1f).fillMaxHeight().widthIn(min = 360.dp), expanded = false)
    }
}

@Composable
private fun GroupsColumn(model: DesktopModel, modifier: Modifier) {
    val shown = model.namedGroups()
    // The order while dragging; saved when the drag ends.
    var groups by remember(shown) { mutableStateOf(shown) }
    val topShown = model.topItems()
    var tops by remember(topShown) { mutableStateOf(topShown) }
    val listState = rememberLazyListState()
    // The top entries and the groups are two blocks: each moves within its own.
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        val a = tops.indexOf(fromKey)
        val b = tops.indexOf(toKey)
        if (a >= 0 && b >= 0) {
            tops = tops.toMutableList().apply { add(b, removeAt(a)) }
            return@rememberReorderableLazyListState
        }
        val c = groups.indexOf(fromKey)
        val d = groups.indexOf(toKey)
        if (c >= 0 && d >= 0) groups = groups.toMutableList().apply { add(d, removeAt(c)) }
    }
    LazyColumn(modifier.background(Palette.Panel), state = listState, contentPadding = PaddingValues(vertical = 6.dp)) {
        items(tops, key = { it }) { id ->
            val list = if (id.startsWith(TOP_LIST)) model.channelLists.firstOrNull { it.name == id.removePrefix(TOP_LIST) } else null
            val (label, icon, target) = when (id) {
                TOP_FAVORITES -> Triple("Favorites", Icons.Filled.Star, GroupSel.Favorites)
                TOP_RECENT -> Triple("Recent", Icons.Outlined.History, GroupSel.Recent)
                TOP_ALL -> Triple("All", Icons.Outlined.Tv, GroupSel.All)
                else -> Triple(list?.name ?: id.removePrefix(TOP_LIST), listIconVector(list?.icon), ChannelListSel(id.removePrefix(TOP_LIST)))
            }
            ReorderableItem(reorder, key = id) { dragging ->
                ContextMenuArea(items = {
                    listOf(
                        ContextMenuItem("Move up") { model.moveTop(id, Move.Up) },
                        ContextMenuItem("Move down") { model.moveTop(id, Move.Down) },
                    ) + if (list == null) emptyList() else listOf(
                        ContextMenuItem("Change icon…") { model.listIconFor = list.name },
                        ContextMenuItem("Delete list") { model.deleteChannelList(list.name) },
                    )
                }) {
                    MenuRow(
                        label,
                        model.group == target,
                        strong = true,
                        icon = icon,
                        dragging = dragging,
                        dragHandle = Modifier.draggableHandle(onDragStopped = { model.dropTops(tops) }),
                    ) { model.selectGroup(target) }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().hand().clickable { model.openNewList(null) }.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = Palette.TextMuted)
                Spacer(Modifier.width(6.dp))
                Text("New list", color = Palette.TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        item { HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(vertical = 6.dp)) }
        items(groups, key = { it }) { name ->
            ReorderableItem(reorder, key = name) { dragging ->
                ContextMenuArea(items = {
                    listOf(
                        ContextMenuItem("Move to top") { model.moveGroup(name, Move.Top) },
                        ContextMenuItem("Move up") { model.moveGroup(name, Move.Up) },
                        ContextMenuItem("Move down") { model.moveGroup(name, Move.Down) },
                        ContextMenuItem("Move to bottom") { model.moveGroup(name, Move.Bottom) },
                        ContextMenuItem("Hide group") { model.hideGroup(name) },
                    )
                }) {
                    MenuRow(
                        name,
                        (model.group as? GroupSel.Named)?.name == name,
                        locked = model.groupLocked(name),
                        onHide = { model.hideGroup(name) },
                        dragging = dragging,
                        dragHandle = Modifier.draggableHandle(onDragStopped = { model.dropGroups(groups) }),
                    ) {
                        model.selectGroup(GroupSel.Named(name))
                    }
                }
            }
        }
    }
}

/** The drawing for a channel list's icon id, as on Android; the plain list icon for null or an unknown id. */
internal fun listIconVector(id: String?): ImageVector = when (id) {
    "kids" -> Icons.Outlined.ChildCare
    "sports" -> Icons.Outlined.SportsSoccer
    "news" -> Icons.Outlined.Newspaper
    "film" -> Icons.Outlined.Movie
    "music" -> Icons.Outlined.MusicNote
    "star" -> Icons.Outlined.StarOutline
    "heart" -> Icons.Outlined.Favorite
    "tv" -> Icons.Outlined.Tv
    "pets" -> Icons.Outlined.Pets
    "food" -> Icons.Outlined.Restaurant
    "travel" -> Icons.Outlined.Public
    "games" -> Icons.Outlined.SportsEsports
    "school" -> Icons.Outlined.School
    "home" -> Icons.Outlined.Home
    "nature" -> Icons.Outlined.Park
    "theater" -> Icons.Outlined.Theaters
    else -> Icons.AutoMirrored.Outlined.List
}

@Composable
private fun ListIconDialog(model: DesktopModel, name: String) {
    val current = model.channelLists.firstOrNull { it.name == name }?.icon
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { model.listIconFor = null }, contentAlignment = Alignment.Center) {
        Column(Modifier.consumeClick().clip(RoundedCornerShape(12.dp)).background(Palette.Surface).padding(20.dp)) {
            Text("Icon for “$name”", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
            (listOf<String?>(null) + LIST_ICONS).chunked(6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    row.forEach { id ->
                        val chosen = id == current
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (chosen) Palette.Selected else Palette.Raised)
                                .hand().clickable { model.chooseListIcon(name, id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(listIconVector(id), contentDescription = id ?: "Plain list", tint = if (chosen) Palette.Accent else Palette.TextSecondary)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { model.listIconFor = null }) { Text("Cancel") }
            }
        }
    }
}

/** The side menus' text: a size smaller than body text, so long group lists stay calm. */
private val MenuText = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)

/** Scrolls text too long for its place while [active] (the pointer is on its row), as the TV app does for the focused row. */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.scrollWhen(active: Boolean): Modifier =
    if (active) basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 600, repeatDelayMillis = 1_500) else this

@Composable
private fun MenuRow(
    label: String,
    selected: Boolean,
    strong: Boolean = false,
    locked: Boolean = false,
    icon: ImageVector? = null,
    onHide: (() -> Unit)? = null,
    dragging: Boolean = false,
    dragHandle: Modifier? = null,
    onClick: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp).clip(RoundedCornerShape(6.dp))
            .background(if (dragging) Palette.Highlight else if (selected) Palette.Selected else Color.Transparent)
            .hoverable(hover).hand().clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (selected) Palette.Accent else Palette.TextMuted)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            label,
            Modifier.weight(1f).scrollWhen(hovered),
            maxLines = 1,
            overflow = if (hovered) TextOverflow.Clip else TextOverflow.Ellipsis,
            color = if (selected || strong) Palette.TextPrimary else Palette.TextSecondary,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            style = MenuText,
        )
        if (hovered || dragging) {
            if (onHide != null) {
                Icon(
                    Icons.Outlined.VisibilityOff,
                    contentDescription = "Hide $label",
                    modifier = Modifier.size(16.dp).hand().clickable(onClick = onHide),
                    tint = Palette.TextMuted,
                )
            }
            if (dragHandle != null) DragHandle(dragHandle)
        }
        if (locked && !hovered && !dragging) {
            Icon(Icons.Filled.Lock, contentDescription = "Locked", modifier = Modifier.size(12.dp), tint = Palette.TextMuted)
        }
    }
}

/** The grip to drag a row by, shown while the pointer is on the row. */
@Composable
private fun DragHandle(modifier: Modifier) {
    Icon(
        Icons.Filled.DragIndicator,
        contentDescription = "Drag to move",
        modifier = modifier.padding(start = 6.dp).size(16.dp).pointerHoverIcon(PointerIcon.Crosshair),
        tint = Palette.TextMuted,
    )
}

@Composable
private fun ChannelColumn(model: DesktopModel, modifier: Modifier) {
    val visible = model.visibleChannels()
    // The order while dragging; saved when the drag ends.
    var channels by remember(visible) { mutableStateOf(visible) }
    val movable = model.canMoveChannels()
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = channels.indexOfFirst { it.index == from.key }
        val b = channels.indexOfFirst { it.index == to.key }
        // In All, a channel moves only within its own group.
        if (a < 0 || b < 0 || (model.group == GroupSel.All && channels[a].group != channels[b].group)) return@rememberReorderableLazyListState
        channels = channels.toMutableList().apply { add(b, removeAt(a)) }
    }
    val current = remember(model.guide, model.now, model.guideKeys) { model.guide?.current(model.now).orEmpty() }
    Column(modifier.background(Palette.Background)) {
        if (model.playlist == null && model.busy) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Accent) }
            return
        }
        ChannelListHeader(model, channels.size)
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            items(channels, key = { it.index }) { channel ->
                ReorderableItem(reorder, key = channel.index, enabled = movable) { dragging ->
                    val handle = if (movable) Modifier.draggableHandle(onDragStopped = { model.dropChannels(channel, channels) }) else null
                    ChannelRow(model, channel, current[model.guideKey(channel)], channel.url == model.selectedUrl, dragging, handle)
                }
            }
        }
    }
}

/** The list's name and size, with the sort menu on the right, as the Android app has above its channel list. */
@Composable
private fun ChannelListHeader(model: DesktopModel, count: Int) {
    val title = when {
        model.query.isNotBlank() -> "Search"
        else -> when (val g = model.group) {
            GroupSel.Favorites -> "Favorites"
            GroupSel.Recent -> "Recent"
            GroupSel.All -> "All channels"
            is GroupSel.Named -> g.name
            is ChannelListSel -> g.name
            else -> ""
        }
    }
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(40.dp).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        Text("  $count", color = Palette.TextMuted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.weight(1f))
        Box {
            Row(
                Modifier.clip(RoundedCornerShape(6.dp)).hand().clickable { open = true }.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp), tint = Palette.TextMuted)
                Spacer(Modifier.width(6.dp))
                Text(
                    when (model.sort) {
                        ChannelSort.Default -> "Provider"
                        ChannelSort.Name -> "A–Z"
                        ChannelSort.LastWatched -> "Last watched"
                    },
                    color = Palette.TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.background(Palette.Surface)) {
                listOf(
                    ChannelSort.Default to "Provider's order, or as you moved them",
                    ChannelSort.Name to "A–Z",
                    ChannelSort.LastWatched to "Last watched first",
                ).forEach { (sort, label) ->
                    DropdownMenuItem(
                        text = { Text(label, color = if (model.sort == sort) Palette.TextPrimary else Palette.TextSecondary) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (model.sort == sort) Palette.Accent else Color.Transparent,
                            )
                        },
                        onClick = {
                            model.chooseSort(sort)
                            open = false
                        },
                    )
                }
            }
        }
    }
}

/** Shows which lists the playing channel is in, and adds it to or takes it out of them. */
@Composable
private fun ListsButton(model: DesktopModel, channel: Channel) {
    var open by remember { mutableStateOf(false) }
    val holding = model.listsOf(channel)
    val inList = holding.isNotEmpty()
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = true }.hand().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (inList) Icons.AutoMirrored.Filled.PlaylistAddCheck else Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = "Lists",
                tint = if (inList) Palette.Accent else Palette.TextSecondary,
            )
            if (inList) {
                Text(
                    holding.joinToString(", "),
                    color = Palette.Accent,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp).widthIn(max = 160.dp),
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            model.channelLists.forEach { list ->
                val on = list.name in holding
                DropdownMenuItem(
                    text = { Text(list.name) },
                    leadingIcon = { Icon(listIconVector(list.icon), contentDescription = null) },
                    trailingIcon = { if (on) Icon(Icons.Filled.Check, contentDescription = "In this list", tint = Palette.Accent) },
                    onClick = { model.toggleInList(list.name, channel) },
                )
            }
            DropdownMenuItem(
                text = { Text("New list…") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                onClick = { open = false; model.openNewList(channel) },
            )
        }
    }
}

@Composable
private fun ChannelRow(
    model: DesktopModel,
    channel: Channel,
    programme: Programme?,
    selected: Boolean,
    dragging: Boolean,
    dragHandle: Modifier?,
) {
    ContextMenuArea(items = {
        val holding = model.listsOf(channel)
        val moves = if (dragHandle == null) emptyList() else listOf(
            ContextMenuItem("Move to top") { model.moveChannel(channel, Move.Top) },
            ContextMenuItem("Move up") { model.moveChannel(channel, Move.Up) },
            ContextMenuItem("Move down") { model.moveChannel(channel, Move.Down) },
            ContextMenuItem("Move to bottom") { model.moveChannel(channel, Move.Bottom) },
        )
        moves + model.channelLists.map { list ->
            val inList = list.name in holding
            ContextMenuItem(if (inList) "Remove from ${list.name}" else "Add to ${list.name}") { model.toggleInList(list.name, channel) }
        } + ContextMenuItem("New list with this channel…") { model.openNewList(channel) } +
            ContextMenuItem(if (channel.url in model.favorites) "Remove from Favorites" else "Add to Favorites") { model.toggleFavorite(channel) } +
            ContextMenuItem("Hide channel") { model.hideChannel(channel) }
    }) {
        ChannelRowContent(model, channel, programme, selected, dragging, dragHandle)
    }
}

@Composable
private fun ChannelRowContent(
    model: DesktopModel,
    channel: Channel,
    programme: Programme?,
    selected: Boolean,
    dragging: Boolean,
    dragHandle: Modifier?,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth()
            .background(if (dragging) Palette.Highlight else if (selected) Palette.Selected else Color.Transparent)
            .hoverable(hover).hand()
            .clickable { model.clickChannel(channel) }.padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        model.posters.Image(model.logo(channel), Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                model.nameOf(channel),
                Modifier.scrollWhen(hovered),
                maxLines = 1,
                overflow = if (hovered) TextOverflow.Clip else TextOverflow.Ellipsis,
                color = Palette.TextPrimary,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium,
            )
            val subtitle = programme?.let { "${formatTime(it.start)}  ${it.title}" } ?: channel.group
            Text(
                subtitle,
                Modifier.scrollWhen(hovered),
                maxLines = 1,
                overflow = if (hovered) TextOverflow.Clip else TextOverflow.Ellipsis,
                color = Palette.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            if (programme != null) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { programme.progress(model.now) },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = Palette.Accent,
                    trackColor = Palette.Divider,
                )
            }
        }
        if (hovered || dragging) {
            IconButton(onClick = { model.hideChannel(channel) }, modifier = Modifier.hand()) {
                Icon(Icons.Outlined.VisibilityOff, contentDescription = "Hide channel", tint = Palette.TextMuted)
            }
            if (dragHandle != null) DragHandle(dragHandle)
        }
        IconButton(onClick = { model.toggleFavorite(channel) }, modifier = Modifier.hand()) {
            val on = channel.url in model.favorites
            Icon(
                if (on) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = if (on) "Remove favorite" else "Favorite",
                tint = if (on) Palette.Accent else Palette.TextMuted,
            )
        }
    }
}

/** How wide a minute is in the guide. */
private const val GUIDE_DP_PER_MIN = 5f

@Composable
private fun GuideColumn(model: DesktopModel, modifier: Modifier) {
    val channels = model.visibleChannels()
    // The window starts on the half hour before the last half hour, so times read 10:00, 10:30, … not 09:47.
    val halfHour = 30 * 60_000L
    val start = (model.now - halfHour) / halfHour * halfHour
    val end = start + 4 * 60 * 60_000L
    val spanMinutes = (end - start) / 60_000f
    val timeline = (spanMinutes * GUIDE_DP_PER_MIN).dp
    val nowX = ((model.now - start) / 60_000f * GUIDE_DP_PER_MIN).dp
    val scroll = rememberScrollState()
    Column(modifier.background(Palette.Background)) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Today",
                Modifier.width(GUIDE_CHANNEL_WIDTH).padding(start = 16.dp),
                color = Palette.TextSecondary,
                style = MaterialTheme.typography.labelLarge,
            )
            Box(Modifier.weight(1f).fillMaxHeight().horizontalScroll(scroll)) {
                Box(Modifier.width(timeline).fillMaxHeight()) {
                    var at = start
                    while (at < end) {
                        val x = ((at - start) / 60_000f * GUIDE_DP_PER_MIN).dp
                        Text(
                            formatTime(at),
                            Modifier.offset(x = x + 6.dp).align(Alignment.CenterStart),
                            color = Palette.TextMuted,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        at += halfHour
                    }
                    Text(
                        formatTime(model.now),
                        Modifier.offset(x = nowX - 20.dp).align(Alignment.CenterStart).clip(RoundedCornerShape(6.dp))
                            .background(Palette.Accent).padding(horizontal = 6.dp, vertical = 2.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        HorizontalDivider(color = Palette.Divider)
        LazyColumn(Modifier.fillMaxSize()) {
            items(channels, key = { it.index }) { channel ->
                val key = model.guideKey(channel)
                val programmes = if (key == null) emptyList() else model.guide?.programmes(key, start, end).orEmpty()
                GuideRow(model, channel, programmes, start, end, timeline, nowX, scroll)
            }
        }
    }
}

private val GUIDE_CHANNEL_WIDTH = 200.dp

@Composable
private fun GuideRow(
    model: DesktopModel,
    channel: Channel,
    programmes: List<Programme>,
    windowStart: Long,
    windowEnd: Long,
    timeline: androidx.compose.ui.unit.Dp,
    nowX: androidx.compose.ui.unit.Dp,
    scroll: androidx.compose.foundation.ScrollState,
) {
    val selected = channel.url == model.selectedUrl
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(if (selected) Palette.Selected else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.width(GUIDE_CHANNEL_WIDTH).fillMaxHeight().hoverable(hover).hand().clickable { model.clickChannel(channel) }
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            model.posters.Image(model.logo(channel), Modifier.size(28.dp).clip(RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(10.dp))
            Text(
                model.nameOf(channel),
                Modifier.scrollWhen(hovered),
                maxLines = 1,
                overflow = if (hovered) TextOverflow.Clip else TextOverflow.Ellipsis,
                color = if (selected) Palette.TextPrimary else Palette.TextSecondary,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Box(Modifier.weight(1f).fillMaxHeight().horizontalScroll(scroll)) {
            Box(Modifier.width(timeline).fillMaxHeight().clipToBounds()) {
                if (programmes.isEmpty()) {
                    Text(
                        "No guide for this channel",
                        Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                        color = Palette.TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                programmes.forEach { programme ->
                    // A programme that began before the window starts at its edge, so its title stays readable.
                    val from = maxOf(programme.start, windowStart)
                    val to = minOf(programme.stop, windowEnd)
                    if (to <= from) return@forEach
                    val x = ((from - windowStart) / 60_000f * GUIDE_DP_PER_MIN).dp
                    val w = ((to - from) / 60_000f * GUIDE_DP_PER_MIN).dp
                    val now = model.now
                    val current = programme.start <= now && now < programme.stop
                    val past = programme.stop <= now
                    Column(
                        Modifier.offset(x = x).padding(vertical = 4.dp).padding(end = 2.dp).width((w - 2.dp).coerceAtLeast(2.dp)).fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    current -> Palette.Accent.copy(alpha = 0.16f)
                                    past -> Palette.Panel
                                    else -> Palette.Surface
                                },
                            )
                            .hand()
                            .clickable { model.playProgramme(channel, programme) }
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            programme.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (past) Palette.TextMuted else Palette.TextPrimary,
                            fontWeight = if (current) FontWeight.Medium else FontWeight.Normal,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (w > 90.dp) {
                            Text(
                                "${formatTime(programme.start)}–${formatTime(programme.stop)}",
                                maxLines = 1,
                                color = Palette.TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                Box(Modifier.offset(x = nowX).width(1.dp).fillMaxHeight().background(Palette.Accent.copy(alpha = 0.7f)))
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PlayerPane(model: DesktopModel, modifier: Modifier, expanded: Boolean) {
    val status = model.playback
    var keyPreview by remember(status.title) { mutableStateOf<Long?>(null) }
    val seekKeys = if (status.live || status.durationMs <= 0) Modifier else Modifier.onPreviewKeyEvent { event ->
        val direction = when (event.key) {
            Key.DirectionLeft -> -1
            Key.DirectionRight -> 1
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) {
            val step = if (keyPreview == null) 10_000L else 15_000L
            keyPreview = ((keyPreview ?: status.positionMs) + direction * step).coerceIn(0L, status.durationMs)
        } else if (event.type == KeyEventType.KeyUp) {
            // Seek once on release so held arrows don't restart the decoder on every repeat.
            keyPreview?.let(model.player::seek)
            keyPreview = null
        }
        true
    }
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        while (isActive) {
            val next = model.player.frame.get()
            val busy = model.playback.busy
            frame = when {
                busy && next == null -> null
                next != null -> next
                else -> frame
            }
            // Wait for the display's next refresh, not a fixed 40 ms, so 50 and 60 fps channels stay smooth.
            withFrameNanos { }
        }
    }
    Column(modifier.background(Palette.Panel).then(seekKeys)) {
        val picture = if (expanded) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        Box(
            picture.background(Color.Black).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { model.clickPicture() },
            contentAlignment = Alignment.Center,
        ) {
            when {
                frame != null && status.title != null -> Image(frame!!, contentDescription = status.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                status.busy -> CircularProgressIndicator(color = Palette.Accent)
                status.error != null -> Text(status.error, Modifier.padding(24.dp), color = Palette.TextSecondary)
                model.player.backendName.isEmpty() -> Text(PlayerEngine.missingPlayerMessage(), Modifier.padding(24.dp), color = Palette.TextSecondary)
                else -> Text("Choose a channel", color = Palette.TextMuted)
            }
        }
        if (status.title != null) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(status.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                val channel = model.playlist?.byUrl?.get(model.selectedUrl.orEmpty())
                val programme = channel?.let { model.guideKey(it)?.let { key -> model.guide?.current(model.now)?.get(key) } }
                if (programme != null && status.live) {
                    Text(
                        "${formatTime(programme.start)}–${formatTime(programme.stop)}  ${programme.title}",
                        color = Palette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!status.live && status.durationMs > 0) {
                    var scrub by remember(status.title) { mutableStateOf<Float?>(null) }
                    val timeline = remember { FocusRequester() }
                    var focused by remember { mutableStateOf(false) }
                    val position = scrub?.toLong() ?: keyPreview ?: status.positionMs
                    LaunchedEffect(expanded, status.title) { if (expanded) timeline.requestFocus() }
                    Slider(
                        value = position.toFloat(),
                        onValueChange = { scrub = it },
                        onValueChangeFinished = {
                            scrub?.let { model.player.seek(it.toLong()) }
                            scrub = null
                        },
                        valueRange = 0f..status.durationMs.toFloat().coerceAtLeast(1f),
                        modifier = Modifier.fillMaxWidth().hand().focusRequester(timeline)
                            .onFocusChanged { focused = it.isFocused },
                        thumb = {
                            val active = focused || scrub != null || keyPreview != null
                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                if (active) Box(Modifier.size(24.dp).background(Palette.Accent.copy(alpha = 0.55f), CircleShape))
                                Box(Modifier.size(if (active) 16.dp else 10.dp).background(if (active) Color.White else Palette.Accent, CircleShape))
                            }
                        },
                        track = {
                            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                                val fraction = (position.toFloat() / status.durationMs).coerceIn(0f, 1f)
                                Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(Palette.Accent))
                            }
                        },
                    )
                    Text("${formatClock(position)} / ${formatClock(status.durationMs)}", color = Palette.TextMuted, style = MaterialTheme.typography.labelSmall)
                } else if (status.live) {
                    Text("Live", color = Palette.Accent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (status.live) {
                IconButton(onClick = { model.zap(-1) }, modifier = Modifier.hand()) { Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous") }
            } else {
                TextButton(onClick = {
                    keyPreview = null
                    model.player.seek(0L)
                    model.player.resume()
                }, modifier = Modifier.hand()) {
                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start over")
                }
            }
            IconButton(onClick = { model.player.togglePause() }, modifier = Modifier.hand()) {
                Icon(if (status.paused || status.title == null) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = "Play or pause")
            }
            if (status.live) {
                IconButton(onClick = { model.zap(1) }, modifier = Modifier.hand()) { Icon(Icons.Filled.SkipNext, contentDescription = "Next") }
            }
            val selected = model.playlist?.byUrl?.get(model.selectedUrl.orEmpty())
            if (selected != null) {
                IconButton(onClick = { model.toggleFavorite(selected) }, modifier = Modifier.hand()) {
                    val on = selected.url in model.favorites
                    Icon(if (on) Icons.Filled.Star else Icons.Outlined.StarBorder, contentDescription = "Favorite", tint = if (on) Palette.Accent else Palette.TextSecondary)
                }
                ListsButton(model, selected)
            }
            Icon(
                if (model.volume == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = "Volume",
                modifier = Modifier.padding(start = 8.dp, end = 8.dp).size(18.dp),
                tint = Palette.TextSecondary,
            )
            SlimSlider(
                value = model.volume.toFloat(),
                onValueChange = { model.changeVolume(it.toInt()) },
                valueRange = 0f..100f,
                modifier = Modifier.width(110.dp),
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { model.theater = !expanded }, modifier = Modifier.hand()) {
                Icon(if (expanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull, contentDescription = "Full screen")
            }
        }
    }
}

@Composable
private fun VodScreen(model: DesktopModel, section: Section) {
    val detailMovie = model.movieDetail.takeIf { section == Section.Movies }
    val detailSeries = model.seriesDetail.takeIf { section == Section.Shows }
    Row(Modifier.fillMaxSize()) {
        CategoryColumn(model, section, Modifier.width(260.dp).fillMaxHeight())
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val searching = model.vodQuery.isNotBlank()
            when {
                detailMovie != null -> MovieDetail(model, detailMovie)
                detailSeries != null -> SeriesDetail(model, detailSeries)
                searching && model.vodSearchBusy ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Palette.Accent)
                            Spacer(Modifier.height(12.dp))
                            Text("Loading every title to search…", color = Palette.TextSecondary)
                        }
                    }
                !searching && model.vodBusy && (if (section == Section.Movies) model.movies else model.shows).isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Palette.Accent) }
                else -> Column(Modifier.fillMaxSize()) {
                    if (model.canSortVod(section)) VodSortRow(model)
                    VodGrid(model, section)
                }
            }
        }
    }
}

@Composable
private fun CategoryColumn(model: DesktopModel, section: Section, modifier: Modifier) {
    val categories = model.visibleCategories(section)
    val selected = if (section == Section.Movies) model.movieCategoryId else model.showCategoryId
    LazyColumn(modifier.background(Palette.Panel), contentPadding = PaddingValues(vertical = 8.dp)) {
        val resume = model.continueFor(section)
        if (resume.isNotEmpty()) {
            item {
                Text("Continue", Modifier.padding(horizontal = 14.dp, vertical = 8.dp), color = Palette.TextMuted, style = MaterialTheme.typography.labelMedium)
            }
            items(resume, key = { it.key }) { entry ->
                Text(
                    entry.title,
                    Modifier.fillMaxWidth().hand().clickable { model.resumeEntry(entry) }.padding(horizontal = 14.dp, vertical = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = Palette.TextPrimary,
                )
            }
        }
        item(key = SAVED_CATEGORY) {
            MenuRow("Saved", selected == SAVED_CATEGORY && model.vodQuery.isBlank(), strong = true, icon = Icons.Filled.Bookmark) {
                model.selectCategory(section, SAVED_CATEGORY)
            }
        }
        item { HorizontalDivider(color = Palette.Divider, modifier = Modifier.padding(vertical = 6.dp)) }
        items(categories, key = { it.id }) { category ->
            val key = groupKey(section, category.name)
            ContextMenuArea(items = { listOf(ContextMenuItem("Hide category") { model.hideGroup(key) }) }) {
                MenuRow(category.name, category.id == selected && model.vodQuery.isBlank(), onHide = { model.hideGroup(key) }) {
                    model.selectCategory(section, category.id)
                }
            }
        }
    }
}

@Composable
private fun VodSortRow(model: DesktopModel) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SortChip("Recently added", model.vodSort == VodSort.Added) { model.chooseVodSort(VodSort.Added) }
        SortChip("Top rated", model.vodSort == VodSort.Rating) { model.chooseVodSort(VodSort.Rating) }
        SortChip("A–Z", model.vodSort == VodSort.Name) { model.chooseVodSort(VodSort.Name) }
        SortChip("Provider", model.vodSort == VodSort.Default) { model.chooseVodSort(VodSort.Default) }
    }
}

@Composable
private fun VodGrid(model: DesktopModel, section: Section) {
    val empty = when {
        model.vodQuery.isNotBlank() -> "Nothing matches “${model.vodQuery.trim()}”."
        (if (section == Section.Movies) model.movieCategoryId else model.showCategoryId) == SAVED_CATEGORY ->
            "Nothing saved yet. Save a title from its details, or right-click a poster."
        else -> null
    }
    if (section == Section.Movies) {
        val movies = model.shownMovies()
        if (movies.isEmpty() && empty != null) return EmptyNote(empty)
        LazyVerticalGrid(GridCells.Adaptive(150.dp), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(movies, key = { it.id }) { movie ->
                val saved = model.isSaved(Section.Movies, movie.id)
                PosterTile(model, movie.poster, movie.name, saved, onSave = { model.toggleSavedMovie(movie) }) { model.openMovie(movie) }
            }
        }
    } else {
        val shows = model.shownShows()
        if (shows.isEmpty() && empty != null) return EmptyNote(empty)
        LazyVerticalGrid(GridCells.Adaptive(150.dp), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shows, key = { it.id }) { series ->
                val saved = model.isSaved(Section.Shows, series.id)
                PosterTile(model, series.cover, series.name, saved, onSave = { model.toggleSavedShow(series) }) { model.openSeries(series) }
            }
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Palette.TextSecondary)
    }
}

@Composable
private fun PosterTile(model: DesktopModel, image: String?, title: String, saved: Boolean, onSave: () -> Unit, onOpen: () -> Unit) {
    ContextMenuArea(items = { listOf(ContextMenuItem(if (saved) "Remove from Saved" else "Save", onSave)) }) {
        val hover = remember { MutableInteractionSource() }
        val hovered by hover.collectIsHoveredAsState()
        Column(Modifier.hoverable(hover).hand().clickable(onClick = onOpen)) {
            Box {
                model.posters.Image(image, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(8.dp)), ContentScale.Crop)
                if (saved) {
                    Icon(
                        Icons.Filled.Bookmark,
                        contentDescription = "Saved",
                        tint = Palette.Accent,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                title,
                Modifier.scrollWhen(hovered),
                maxLines = 1,
                overflow = if (hovered) TextOverflow.Clip else TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SaveButton(saved: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (saved) "Saved" else "Save")
    }
}

@Composable
private fun MovieDetail(model: DesktopModel, movie: com.sdaza.iptv.data.Movie) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        TextButton(onClick = { model.movieDetail = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null); Text("Back") }
        Row {
            model.posters.Image(movie.poster, Modifier.width(180.dp).height(260.dp).clip(RoundedCornerShape(8.dp)), ContentScale.Crop)
            Spacer(Modifier.width(20.dp))
            Column {
                Text(movie.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                movie.rating?.let { Text("%.1f".format(it), color = Palette.TextSecondary) }
                Spacer(Modifier.height(8.dp))
                Text(model.movieInfo?.plot ?: "Loading details…", color = Palette.TextSecondary)
                Spacer(Modifier.height(12.dp))
                Row {
                    TextButton(onClick = { model.playMovie(movie) }) { Text("Play") }
                    SaveButton(model.isSaved(Section.Movies, movie.id)) { model.toggleSavedMovie(movie) }
                }
            }
        }
    }
}

@Composable
private fun SeriesDetail(model: DesktopModel, series: com.sdaza.iptv.data.Series) {
    val info = model.seriesInfo
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        TextButton(onClick = { model.seriesDetail = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null); Text("Back") }
        Text(series.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        SaveButton(model.isSaved(Section.Shows, series.id)) { model.toggleSavedShow(series) }
        Spacer(Modifier.height(8.dp))
        Text(info?.plot ?: series.plot ?: "Loading episodes…", color = Palette.TextSecondary)
        Spacer(Modifier.height(16.dp))
        info?.episodes?.toSortedMap()?.forEach { (season, episodes) ->
            Text("Season $season", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 8.dp))
            episodes.forEach { episode ->
                Row(
                    Modifier.fillMaxWidth().hand().clickable { model.playEpisode(series, episode) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${episode.number}.  ${episode.title.ifBlank { "Episode ${episode.number}" }}", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (episode.durationSecs > 0) Text(formatClock(episode.durationSecs * 1000L), color = Palette.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun NewListDialog(model: DesktopModel) {
    var name by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }
    val error = model.newListError(name)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { model.newListOpen = false }, contentAlignment = Alignment.Center) {
        Column(Modifier.consumeClick().clip(RoundedCornerShape(12.dp)).background(Palette.Surface).padding(20.dp).width(340.dp)) {
            Text("New list", fontWeight = FontWeight.SemiBold)
            Text(
                model.newListChannel?.let { "With ${model.nameOf(it)} in it." } ?: "Add channels from their right-click menu.",
                color = Palette.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                        tried = true
                        model.createChannelList(name)
                        true
                    } else false
                },
                singleLine = true,
                placeholder = { Text("Kids, Football, News…", color = Palette.TextMuted) },
                colors = fieldColors(),
            )
            if (tried && error != null) Text(error, color = Palette.Error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { model.newListOpen = false }) { Text("Cancel") }
                TextButton(onClick = {
                    tried = true
                    model.createChannelList(name)
                }) { Text("Create") }
            }
        }
    }
}

@Composable
internal fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.padding(end = 8.dp, top = 8.dp).clip(RoundedCornerShape(8.dp)).background(if (selected) Palette.Highlight else Palette.Surface)
            .hand().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        color = if (selected) Palette.TextPrimary else Palette.TextSecondary,
    )
}

@Composable
fun SetupScreen(model: DesktopModel) {
    val existing = model.source
    var type by remember { mutableStateOf(existing?.type ?: SourceType.M3U) }
    var m3u by remember { mutableStateOf(existing?.takeIf { it.type == SourceType.M3U }?.url.orEmpty()) }
    var server by remember { mutableStateOf(existing?.takeIf { it.type == SourceType.XTREAM }?.url.orEmpty()) }
    var username by remember { mutableStateOf(existing?.username.orEmpty()) }
    var password by remember { mutableStateOf(existing?.password.orEmpty()) }
    var showPassword by remember { mutableStateOf(false) }
    var epg by remember { mutableStateOf(existing?.epgUrl.orEmpty()) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var userAgent by remember { mutableStateOf(existing?.userAgent.orEmpty()) }
    var liveOnly by remember { mutableStateOf(existing?.liveOnly ?: true) }
    var advanced by remember { mutableStateOf(false) }
    val canSubmit = !model.busy && when (type) {
        SourceType.M3U -> m3u.isNotBlank() || Catalog.localFile(m3u) != null
        SourceType.XTREAM -> server.isNotBlank() && username.isNotBlank() && password.isNotBlank()
    }
    Box(Modifier.fillMaxSize().background(Palette.Background), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .padding(top = 36.dp, bottom = 28.dp)
                .width(440.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (existing != null) {
                IconButton(onClick = { model.page = Page.Live }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            }
            Icon(Icons.Outlined.LiveTv, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(36.dp))
            Text(
                if (existing == null) "Add your playlist" else "Edit playlist",
                color = Palette.TextPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Paste the M3U link from your IPTV provider, or sign in with Xtream Codes.",
                color = Palette.TextSecondary,
            )
            Segmented(listOf("M3U link", "Xtream Codes"), type.ordinal) { type = SourceType.entries[it] }
            when (type) {
                SourceType.M3U -> Field("Playlist URL", m3u, { m3u = it }, "http://provider.example/playlist.m3u")
                SourceType.XTREAM -> {
                    Field("Server", server, { server = it }, "http://provider.example:8080")
                    Field("Username", username, { username = it.filter { ch -> !ch.isWhitespace() } })
                    Field(
                        "Password",
                        password,
                        { password = it },
                        visual = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailing = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Show password",
                                    tint = Palette.TextSecondary,
                                )
                            }
                        },
                    )
                }
            }
            Field(
                "TV guide (EPG) URL · optional",
                epg,
                { epg = it },
                if (type == SourceType.XTREAM) "Detected automatically" else "Uses the playlist's guide if empty",
            )
            TextButton(onClick = { advanced = !advanced }, contentPadding = PaddingValues(0.dp)) {
                Text(if (advanced) "Hide advanced options" else "Advanced options", color = Palette.Accent)
            }
            if (advanced) {
                Field("Name", name, { name = it }, "My IPTV")
                Field("User agent", userAgent, { userAgent = it }, DEFAULT_USER_AGENT)
                if (type == SourceType.M3U) {
                    Row(Modifier.hand().clickable { liveOnly = !liveOnly }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = liveOnly, onCheckedChange = { liveOnly = it })
                        Column(Modifier.padding(start = 8.dp)) {
                            Text("Live TV only", color = Palette.TextPrimary)
                            Text("Skip movies and series in the playlist", color = Palette.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            model.error?.let { Text(it, color = Palette.Error) }
            Button(
                onClick = {
                    val draft = PlaylistSource(
                        type = type,
                        name = name.trim(),
                        url = (if (type == SourceType.M3U) m3u else server).trim(),
                        username = if (type == SourceType.XTREAM) username.trim() else "",
                        password = if (type == SourceType.XTREAM) password else "",
                        epgUrl = epg.trim(),
                        userAgent = userAgent.trim(),
                        liveOnly = liveOnly,
                    )
                    model.saveSource(draft)
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Palette.Accent,
                    contentColor = Color.White,
                    disabledContainerColor = Palette.Raised,
                    disabledContentColor = Palette.TextMuted,
                ),
            ) {
                if (model.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                else Text("Load channels")
            }
        }
    }
}

@Composable
internal fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Palette.Raised, RoundedCornerShape(10.dp)).padding(4.dp)) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) Palette.Highlight else Color.Transparent)
                    .hand().clickable { onSelect(index) }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) Palette.TextPrimary else Palette.TextSecondary, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
internal fun Field(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    placeholder: String = "",
    visual: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = Palette.TextSecondary, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder, color = Palette.TextMuted) },
            singleLine = true,
            visualTransformation = visual,
            trailingIcon = trailing,
            shape = RoundedCornerShape(8.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (visual is PasswordVisualTransformation) KeyboardType.Password else KeyboardType.Text,
            ),
            colors = fieldColors(),
        )
    }
}

@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Palette.TextPrimary,
    unfocusedTextColor = Palette.TextPrimary,
    disabledTextColor = Palette.TextMuted,
    focusedLabelColor = Palette.Accent,
    unfocusedLabelColor = Palette.TextSecondary,
    cursorColor = Palette.Accent,
    focusedBorderColor = Palette.Accent,
    unfocusedBorderColor = Palette.TextMuted,
    focusedContainerColor = Palette.Background,
    unfocusedContainerColor = Palette.Background,
    focusedTrailingIconColor = Palette.TextSecondary,
    unfocusedTrailingIconColor = Palette.TextSecondary,
)

@Composable
private fun PinDialog(model: DesktopModel) {
    var entered by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { model.cancelPin() }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.consumeClick().clip(RoundedCornerShape(12.dp)).background(Palette.Surface).padding(20.dp).width(320.dp),
        ) {
            Text(model.pinPrompt.orEmpty(), fontWeight = FontWeight.SemiBold)
            Text(
                if (model.settingNewPin) "Choose a PIN of at least 4 characters. Blocked groups will ask for it." else "Enter your PIN.",
                color = Palette.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                value = entered,
                onValueChange = { entered = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { model.cancelPin() }) { Text("Cancel") }
                TextButton(onClick = { model.submitPin(entered) }) { Text("Unlock") }
            }
        }
    }
}
