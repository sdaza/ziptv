package com.sdaza.iptv.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.GsonBuilder
import com.sdaza.iptv.data.AccountInfo
import com.sdaza.iptv.data.Category
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.data.ChannelList
import com.sdaza.iptv.data.ChannelListSel
import com.sdaza.iptv.data.ChannelSort
import com.sdaza.iptv.data.NewChannelList
import com.sdaza.iptv.data.PlaylistChanges
import com.sdaza.iptv.data.SavedSel
import com.sdaza.iptv.data.SavedTitle
import com.sdaza.iptv.data.VodSort
import com.sdaza.iptv.data.addToList
import com.sdaza.iptv.data.changesBetween
import com.sdaza.iptv.data.channelListKey
import com.sdaza.iptv.data.cleanListName
import com.sdaza.iptv.data.createList
import com.sdaza.iptv.data.deleteList
import com.sdaza.iptv.data.listNameError
import com.sdaza.iptv.data.listsHolding
import com.sdaza.iptv.data.playlistChangesFromJson
import com.sdaza.iptv.data.playlistChangesToJson
import com.sdaza.iptv.data.removeFromList
import com.sdaza.iptv.data.savedKey
import com.sdaza.iptv.data.setListIcon
import com.sdaza.iptv.data.sortedVod
import com.sdaza.iptv.data.Move
import com.sdaza.iptv.data.applyOrder
import com.sdaza.iptv.data.moveAmong
import com.sdaza.iptv.data.moveList
import com.sdaza.iptv.data.placeAmong
import com.sdaza.iptv.data.target
import com.sdaza.iptv.data.groupKey
import com.sdaza.iptv.data.groupKeyName
import com.sdaza.iptv.data.DEFAULT_USER_AGENT
import com.sdaza.iptv.data.GroupSel
import com.sdaza.iptv.data.M3uParser
import com.sdaza.iptv.data.Movie
import com.sdaza.iptv.data.MovieInfo
import com.sdaza.iptv.data.Playlist
import com.sdaza.iptv.data.PlaylistSource
import com.sdaza.iptv.data.Programme
import com.sdaza.iptv.data.Section
import com.sdaza.iptv.data.Series
import com.sdaza.iptv.data.SeriesInfo
import com.sdaza.iptv.data.SourceType
import com.sdaza.iptv.data.WatchEntry
import com.sdaza.iptv.data.XtreamApi
import com.sdaza.iptv.data.catchupUrl
import com.sdaza.iptv.data.looksAdult
import com.sdaza.iptv.data.sortedByName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.time.ZoneId
import java.time.ZoneOffset

data class LaunchArgs(val playlist: String? = null, val save: Boolean = true)

fun parseArgs(args: Array<String>): LaunchArgs {
    var playlist: String? = null
    var save = true
    var i = 0
    while (i < args.size) {
        when (args[i]) {
            "--playlist" -> playlist = args.getOrNull(++i)
            "--no-save" -> save = false
            else -> if (!args[i].startsWith("-") && playlist == null) playlist = args[i]
        }
        i++
    }
    return LaunchArgs(playlist, save)
}

enum class Page { Live, Guide, Movies, Shows, Settings, Setup }

/** The Movies or Shows category that lists what was saved from details, not one of the provider's. */
const val SAVED_CATEGORY = "\u0000saved"

class DesktopModel(private val scope: CoroutineScope, private val launch: LaunchArgs) {
    private val catalog = Catalog(Catalog.client())
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val movieCache = HashMap<String, List<Movie>>()
    private val showCache = HashMap<String, List<Series>>()
    private var saveEnabled = launch.save
    private var playlistGen = 0
    private var ticks = 0
    private var lastChannelUrl: String? = null

    var booted by mutableStateOf(false)
    var starting by mutableStateOf(false)
        private set
    var page by mutableStateOf(Page.Live)
    var source by mutableStateOf<PlaylistSource?>(null)
    var playlist by mutableStateOf<Playlist?>(null)
    var guide by mutableStateOf<GuideMem?>(null)
    var guideKeys by mutableStateOf<Map<Int, String>>(emptyMap())
    var busy by mutableStateOf(false)
    var guideBusy by mutableStateOf(false)
    var vodBusy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var banner by mutableStateOf<String?>(null)
    var query by mutableStateOf("")
    var group by mutableStateOf<GroupSel>(GroupSel.All)
    var sort by mutableStateOf(ChannelSort.Default)
    var selectedUrl by mutableStateOf<String?>(null)
    var favorites by mutableStateOf<List<String>>(emptyList())
    var recent by mutableStateOf<List<String>>(emptyList())
    var hidden by mutableStateOf<Set<String>>(emptySet())
    /** Channels hidden one by one, by [channelListKey], so they stay hidden when the provider changes their address. */
    var hiddenChannels by mutableStateOf<Set<String>>(emptySet())
    /** The viewer's order of the groups, and of each group's channels by [channelKey]; empty for the provider's. */
    var groupOrder by mutableStateOf<List<String>>(emptyList())
    var channelOrder by mutableStateOf<Map<String, List<String>>>(emptyMap())
    var topOrder by mutableStateOf<List<String>>(emptyList())
    /** Float video when leaving the app: off until turned on, as on Android. */
    var floatOnLeave by mutableStateOf(false)
    /** True while the mini window is up: the app lost the focus with something playing. */
    var floating by mutableStateOf(false)
    var bannerUndo by mutableStateOf<(() -> Unit)?>(null)
    /** The PIN, hashed as the Android app keeps it, so a backup carries it between devices. */
    private var pinHash by mutableStateOf<String?>(null)
    val hasPin: Boolean get() = pinHash != null
    /** Groups that ask for the PIN; adult ones are blocked once, automatically, and can be unblocked. */
    var blocked by mutableStateOf<Set<String>>(emptySet())
    private var autoBlocked: Set<String> = emptySet()
    /** Adult channels hidden automatically, so one the viewer shows again stays shown. */
    private var autoHiddenChannels: Set<String> = emptySet()
    private var adultHidden = false
    /** What the PIN dialog runs once the PIN is right (or set). */
    private var pinThen: (() -> Unit)? = null
    var pinChangeOpen by mutableStateOf(false)

    var autoRefresh by mutableStateOf(true)
    var resumeLast by mutableStateOf(true)
    var growLiveBuffer by mutableStateOf(false)
    var playlistUpdatedAt by mutableStateOf(0L)
    var guideUpdatedAt by mutableStateOf(0L)
    private var guideSourceKey: String? = null
    private var lastStaleCheck = 0L
    private val vodFetched = mutableSetOf<Section>()
    private var resumePending = false
    var pendingRestore by mutableStateOf<com.sdaza.iptv.data.Backup?>(null)
    var adultUnlocked by mutableStateOf(false)
    var pinPrompt by mutableStateOf<String?>(null)
    var settingNewPin by mutableStateOf(false)
    var account by mutableStateOf<AccountInfo?>(null)
    var now by mutableStateOf(System.currentTimeMillis())
    var theater by mutableStateOf(false)
    var playback by mutableStateOf(PlaybackStatus())
    var volume by mutableStateOf(100)

    var movieCategories by mutableStateOf<List<Category>>(emptyList())
    var showCategories by mutableStateOf<List<Category>>(emptyList())
    var movieCategoryId by mutableStateOf<String?>(null)
    var showCategoryId by mutableStateOf<String?>(null)
    var movies by mutableStateOf<List<Movie>>(emptyList())
    var shows by mutableStateOf<List<Series>>(emptyList())
    var movieDetail by mutableStateOf<Movie?>(null)
    var movieInfo by mutableStateOf<MovieInfo?>(null)
    var seriesDetail by mutableStateOf<Series?>(null)
    var seriesInfo by mutableStateOf<SeriesInfo?>(null)
    var continueWatching by mutableStateOf<List<WatchEntry>>(emptyList())
    var vodSort by mutableStateOf(VodSort.Default)
    var vodQuery by mutableStateOf("")
    var vodSearchBusy by mutableStateOf(false)
    private var allMovies by mutableStateOf<List<Movie>?>(null)
    private var allShows by mutableStateOf<List<Series>?>(null)
    var savedTitles by mutableStateOf<List<SavedTitle>>(emptyList())

    var channelLists by mutableStateOf<List<ChannelList>>(emptyList())
    /** Set while the New list dialog is open; [newListChannel] is the channel it adds, if any. */
    var newListOpen by mutableStateOf(false)
    var newListChannel by mutableStateOf<Channel?>(null)
    /** The list whose icon is being chosen, while that dialog is open. */
    var listIconFor by mutableStateOf<String?>(null)
    var shortNames by mutableStateOf(true)
    var changes by mutableStateOf<PlaylistChanges?>(null)
    private var keyIndex: Pair<Playlist, Map<String, Channel>>? = null

    val posters = Posters(catalog.http) { source?.effectiveUserAgent ?: DEFAULT_USER_AGENT }
    val hasVod: Boolean get() = source?.type == SourceType.XTREAM

    private var activeWatchKey: String? = null
    private var activeWatchImage: String? = null
    private var activeSeriesId: String? = null
    private var activeSeriesName: String? = null

    val player = PlayerEngine { status ->
        scope.launch(Dispatchers.Main.immediate) { playback = status }
    }

    suspend fun startup() {
        if (launch.playlist == null) restore()
        launch.playlist?.let { path ->
            source = PlaylistSource(
                type = SourceType.M3U,
                name = File(path).nameWithoutExtension.ifBlank { "Playlist" },
                url = path,
                liveOnly = false,
            )
        }
        if (source == null) {
            page = Page.Setup
            booted = true
            return
        }
        if (launch.playlist == null) {
            playlist = withContext(Dispatchers.IO) { readCache() }
            readVodCache()
        }
        val cachedKeys = playlist?.let { adultChannelKeys(it) }.orEmpty()
        starting = true
        booted = true
        playlist?.let { blockAdultGroups(it, cachedKeys) }
        blockAdultCategories(Section.Movies, movieCategories)
        blockAdultCategories(Section.Shows, showCategories)
        player.volume = volume / 100f
        resumePending = resumeLast
        lastStaleCheck = System.currentTimeMillis()
        scope.launch {
            // The saved guide shows at once; a fresh one only downloads when it's old.
            if (launch.playlist == null) {
                val saved = withContext(Dispatchers.IO) { GuideMem.read(guideFile()) }
                if (saved != null && guide == null) {
                    guide = saved.guide
                    guideUpdatedAt = saved.savedAt
                    guideSourceKey = saved.sourceKey
                    rebind()
                }
            }
            val cached = playlist
            val src = source ?: return@launch
            val age = System.currentTimeMillis() - playlistUpdatedAt
            if (cached == null || (autoRefresh && age !in 0 until BACK_CHANNELS_MAX_AGE)) {
                refresh(manual = false)
            } else {
                refreshGuideIfStale(playlistGen, src, cached)
                if (!guideBusy) watchNow()
                if (src.type == SourceType.XTREAM) loadAccount(src)
            }
        }
    }

    /**
     * Keeps a long-open app current without a click: channels when they're older than [maxChannelAge] (and
     * Auto-refresh channels is on), the guide when it's over 12 hours old.
     */
    private fun refreshIfStale(maxChannelAge: Long) {
        val src = source ?: return
        val pl = playlist ?: return
        val now = System.currentTimeMillis()
        // Startup does its own refresh, and a window flicking in and out of focus shouldn't pile up checks.
        if (!booted || starting || busy || guideBusy || launch.playlist != null || now - lastStaleCheck < MIN_STALE_GAP_MS) return
        lastStaleCheck = now
        if (autoRefresh && now - playlistUpdatedAt > maxChannelAge) refresh(manual = false)
        else refreshGuideIfStale(playlistGen, src, pl)
    }

    /** Plays the last channel once the channels are there, when Play last channel on start is on. */
    fun watchNow() {
        starting = false
        if (!resumePending) return
        val pl = playlist ?: return
        resumePending = false
        val channel = lastChannelUrl?.let { pl.byUrl[it] } ?: return
        if (!groupLocked(channel.group)) playChannel(channel)
    }

    /**
     * Adult groups are blocked and hidden the first time they're seen, new ones from a refresh too, and so are adult
     * channels in other groups. One the viewer shows or unblocks afterwards stays that way.
     */
    private suspend fun adultChannelKeys(pl: Playlist) =
        withContext(Dispatchers.Default) {
            pl.channels.filter { !looksAdult(it.group) && looksAdult(it.name) }.map(::channelListKey)
        }

    private fun blockAdultGroups(pl: Playlist, keys: List<String>) {
        val adult = pl.groups.filter { looksAdult(it) && it !in autoBlocked }
        hideAdult(adult)
        // Earlier versions only blocked adult groups; hide those once too.
        if (!adultHidden) {
            hidden = hidden + autoBlocked.filter { it in blocked }
            adultHidden = true
        }
        val channels = keys.filter { it !in autoHiddenChannels }
        if (channels.isNotEmpty()) {
            hiddenChannels = hiddenChannels + channels
            autoHiddenChannels = autoHiddenChannels + channels
        }
        if (adult.isNotEmpty() || channels.isNotEmpty()) save()
    }

    /** Blocks and hides the groups or categories [keys] (see [groupKey]) and remembers that it did. */
    private fun hideAdult(keys: List<String>) {
        if (keys.isEmpty()) return
        blocked = blocked + keys
        hidden = hidden + keys
        autoBlocked = autoBlocked + keys
    }

    /** Adult movie and show categories, the same as live groups. */
    private fun blockAdultCategories(section: Section, categories: List<Category>) {
        val keys = categories.map { groupKey(section, it.name) }.filter { looksAdult(it) && it !in autoBlocked }
        if (keys.isEmpty()) return
        hideAdult(keys)
        save()
    }

    fun refreshGuideNow() {
        val src = source ?: return
        val pl = playlist ?: return
        if (src.guideUrls(pl.epgUrl).isEmpty()) {
            banner("No TV guide (EPG) URL configured.")
            return
        }
        refreshGuide(playlistGen, src, pl)
    }

    val hasGuideUrl: Boolean
        get() {
            val pl = playlist ?: return false
            return source?.guideUrls(pl.epgUrl)?.isNotEmpty() == true
        }

    fun toggleAutoRefresh() { autoRefresh = !autoRefresh; save() }
    fun toggleResumeLast() { resumeLast = !resumeLast; save() }
    fun toggleGrowLiveBuffer() { growLiveBuffer = !growLiveBuffer; save() }

    fun shutdown() {
        noteProgress(player.positionNow(), playback.durationMs)
        save()
        player.shutdown()
    }

    fun tick() {
        now = System.currentTimeMillis()
        if (now - lastStaleCheck > STALE_CHECK_MS) refreshIfStale(OPEN_CHANNELS_MAX_AGE)
        val status = playback
        if (status.title == null || status.paused || status.live) return
        val position = player.positionNow()
        playback = status.copy(positionMs = position)
        ticks++
        if (ticks % 15 == 0) noteProgress(position, status.durationMs)
    }

    fun saveSource(draft: PlaylistSource) {
        source = draft.copy(name = draft.name.ifBlank { draft.host })
        playlist = null
        guide = null
        guideKeys = emptyMap()
        account = null
        clearVod()
        forgetSavedData()
        page = Page.Live
        error = null
        player.stop()
        save()
        refresh()
    }

    /** The saved guide and movie and show categories belong to the playlist that's being replaced. */
    private fun forgetSavedData() {
        guideUpdatedAt = 0L
        guideSourceKey = null
        guideFile().delete()
        vodFile().delete()
    }

    fun forget() {
        player.stop()
        source = null
        playlist = null
        guide = null
        guideKeys = emptyMap()
        account = null
        clearVod()
        forgetSavedData()
        page = Page.Setup
        File(supportDir(), "channels.m3u").delete()
        save()
    }

    /** [manual] is a click on refresh: the guide downloads too. Otherwise it only does when it's old. */
    fun refresh(manual: Boolean = true) {
        val src = source ?: return
        val gen = ++playlistGen
        busy = true
        guideBusy = false
        scope.launch {
            error = null
            try {
                val loaded = withContext(Dispatchers.IO) { catalog.load(src) }
                if (gen != playlistGen) return@launch
                val previous = playlist
                val found = withContext(Dispatchers.Default) {
                    if (previous == null || loaded.sameAs(previous)) null
                    else changesBetween(previous, loaded, System.currentTimeMillis()).takeUnless { it.isEmpty }
                }
                val keys = adultChannelKeys(loaded)
                if (gen != playlistGen) return@launch
                if (found != null) {
                    placeNewGroups(found)
                    changes = found
                    banner("Channels updated · ${changesSummary(found)} · more in Settings")
                }
                playlist = loaded
                playlistUpdatedAt = System.currentTimeMillis()
                blockAdultGroups(loaded, keys)
                if (saveEnabled) withContext(Dispatchers.IO) { writeCache(loaded, File(supportDir(), "channels.m3u")) }
                rebind()
                if (gen != playlistGen) return@launch
                save()
                selectedUrl = selectedUrl?.takeIf { it in loaded.byUrl } ?: lastChannelUrl?.takeIf { it in loaded.byUrl }
                busy = false
                if (manual) refreshGuide(gen, src, loaded) else refreshGuideIfStale(gen, src, loaded)
                if (!guideBusy) watchNow()
                if (src.type == SourceType.XTREAM) loadAccount(src)
            } catch (e: Exception) {
                if (gen != playlistGen) return@launch
                error = e.friendly()
                busy = false
                if (playlist == null) page = Page.Setup
                watchNow()
            }
        }
    }

    fun showPage(next: Page) {
        if (next != page) vodQuery = ""
        page = next
        if (next != Page.Live && next != Page.Guide) theater = false
        when (next) {
            Page.Movies -> ensureVod(Section.Movies)
            Page.Shows -> ensureVod(Section.Shows)
            else -> Unit
        }
    }

    fun selectGroup(next: GroupSel) {
        if (next is GroupSel.Named && groupLocked(next.name)) {
            askPin(next.name)
            return
        }
        group = next
        query = ""
    }

    private var visibleMemo: Pair<List<Any?>, List<Channel>>? = null

    /** The channels on screen. The same list comes back until something it depends on changes, so screens can tell. */
    fun visibleChannels(): List<Channel> {
        val inputs = listOf(
            playlist, query, group, sort, favorites, recent, hidden, hiddenChannels,
            channelLists, groupOrder, channelOrder, adultUnlocked,
        )
        visibleMemo?.let { (was, list) -> if (was.size == inputs.size && was.indices.all { was[it] == inputs[it] }) return list }
        val list = computeVisible()
        visibleMemo = inputs to list
        return list
    }

    private fun computeVisible(): List<Channel> {
        val pl = playlist ?: return emptyList()
        val q = query.trim()
        val base = if (q.isNotEmpty()) {
            pl.channels.filter { it.name.contains(q, ignoreCase = true) && !channelBlocked(it) && !channelHidden(it) }
        } else when (val selected = group) {
            GroupSel.Favorites -> favorites.mapNotNull { pl.byUrl[it] }
            GroupSel.Recent -> recent.mapNotNull { pl.byUrl[it] }.filterNot(::channelHidden)
            GroupSel.All -> orderedGroups().filter { it !in hidden && !groupLocked(it) }
                .flatMap { groupChannels(it) }.filterNot(::channelHidden)
            is GroupSel.Named -> groupChannels(selected.name).filterNot(::channelHidden)
            is ChannelListSel -> listChannels(selected.name)
            is GroupSel.Vod, is GroupSel.Continue, is SavedSel, NewChannelList -> emptyList()
        }
        return order(base)
    }

    /** The playlist's groups in the order the viewer moved them to; groups added later go last. */
    fun orderedGroups(): List<String> = applyOrder(playlist?.groups.orEmpty(), groupOrder) { it }

    /** [group]'s channels in the order the viewer moved them to. */
    private fun groupChannels(group: String): List<Channel> {
        val list = playlist?.byGroup?.get(group).orEmpty()
        return channelOrder[group]?.let { applyOrder(list, it, ::channelKey) } ?: list
    }

    /** Whether channels can be moved now: in the provider's order, not searching, in a group, All, Favorites or a list. */
    fun canMoveChannels(): Boolean = sort == ChannelSort.Default && query.isBlank() && when (group) {
        GroupSel.All, GroupSel.Favorites, is GroupSel.Named, is ChannelListSel -> true
        else -> false
    }

    /** Moves [channel] within what's on screen; in All, within its own group. */
    fun moveChannel(channel: Channel, move: Move) {
        val shown = visibleChannels()
        val scope = if (group == GroupSel.All) shown.filter { it.group == channel.group } else shown
        val from = scope.indexOfFirst { it.index == channel.index }
        if (from < 0) return
        val to = move.target(from, scope.lastIndex)
        if (to == from) return
        dropChannels(channel, scope.toMutableList().apply { add(to, removeAt(from)) })
    }

    /** Saves the order [ordered] shows, after a drag or a move of [channel]. */
    fun dropChannels(channel: Channel, ordered: List<Channel>) {
        when (val scope = group) {
            GroupSel.Favorites -> {
                val urls = ordered.map { it.url }
                favorites = urls + favorites.filter { it !in urls }
            }
            is ChannelListSel -> {
                val keys = ordered.map(::channelListKey)
                channelLists = channelLists.map { list ->
                    if (list.name == scope.name) list.copy(channels = keys + list.channels.filter { it !in keys }) else list
                }
            }
            GroupSel.All, is GroupSel.Named -> {
                val name = channel.group
                val keys = ordered.filter { it.group == name }.map(::channelKey)
                val all = groupChannels(name).map(::channelKey)
                // Hidden channels keep their places among the ones that moved.
                val merged = placeAmong(all, keys.distinct()) { it in keys } ?: keys + all.filter { it !in keys }
                val original = playlist?.byGroup?.get(name).orEmpty().map(::channelKey)
                channelOrder = if (merged == original) channelOrder - name else channelOrder + (name to merged)
            }
            else -> return
        }
        save()
    }

    /** Moves the group [name] among the groups on show; hidden ones keep their places. */
    fun moveGroup(name: String, move: Move) {
        val next = moveAmong(orderedGroups(), name, move) { it !in hidden } ?: return
        groupOrder = next
        save()
    }

    /** Saves [shown], the groups on show in their new order after a drag. */
    fun dropGroups(shown: List<String>) {
        val next = placeAmong(orderedGroups(), shown) { it !in hidden } ?: return
        groupOrder = next
        save()
    }

    /** Favorites, Recent, All and the viewer's lists, by [TOP_FAVORITES]-style ids, in the order the viewer put them. */
    fun topItems(): List<String> =
        applyOrder(listOf(TOP_FAVORITES, TOP_RECENT, TOP_ALL) + channelLists.map { TOP_LIST + it.name }, topOrder) { it }

    fun moveTop(id: String, move: Move) {
        val items = topItems()
        val from = items.indexOf(id)
        if (from < 0) return
        val to = move.target(from, items.lastIndex)
        if (to != from) dropTops(items.toMutableList().apply { add(to, removeAt(from)) })
    }

    /** Saves [ordered] as the order of the top of the menu; the lists follow it in Settings too. */
    fun dropTops(ordered: List<String>) {
        topOrder = ordered
        val names = ordered.filter { it.startsWith(TOP_LIST) }.map { it.removePrefix(TOP_LIST) }
        val byName = channelLists.associateBy { it.name }
        channelLists = names.mapNotNull(byName::get) + channelLists.filter { it.name !in names }
        save()
    }

    /** Puts the provider's order back for the groups and every group's channels. */
    fun resetOrder() {
        val groups = groupOrder
        val channels = channelOrder
        groupOrder = emptyList()
        channelOrder = emptyMap()
        save()
        banner("Groups and channels are back in the provider's order.") {
            groupOrder = groups
            channelOrder = channels
            save()
        }
    }

    /** How [channel] is named on screen: without its group's tag when Shorter channel names is on. */
    fun nameOf(channel: Channel): String = if (shortNames) channel.shortName else channel.name

    fun toggleFloatOnLeave() {
        floatOnLeave = !floatOnLeave
        if (!floatOnLeave) floating = false
        save()
    }

    /** Where the floating window was dragged to, so it opens there next time (until ziptv quits). */
    var miniLocation: java.awt.Point? = null

    /** The main window lost the focus (another app came forward, or it was minimized). */
    fun leftApp() {
        if (floatOnLeave && playback.title != null && !playback.paused && playback.error == null) floating = true
    }

    fun cameBack() {
        floating = false
        refreshIfStale(BACK_CHANNELS_MAX_AGE)
    }

    fun toggleShortNames() {
        shortNames = !shortNames
        save()
    }

    /** The channels of the list [name] that the playlist still has, in the order they were added. */
    fun listChannels(name: String): List<Channel> {
        val pl = playlist ?: return emptyList()
        val keys = channelLists.firstOrNull { it.name == name }?.channels ?: return emptyList()
        val index = keyIndex?.takeIf { it.first === pl }?.second
            ?: HashMap<String, Channel>().apply { pl.channels.forEach { putIfAbsent(channelListKey(it), it) } }
                .also { keyIndex = pl to it }
        return keys.mapNotNull { index[it] }
    }

    fun listsOf(channel: Channel): List<String> = listsHolding(channelLists, channelListKey(channel))

    fun toggleInList(name: String, channel: Channel) {
        val key = channelListKey(channel)
        val inList = channelLists.firstOrNull { it.name == name }?.channels?.contains(key) ?: return
        channelLists = if (inList) removeFromList(channelLists, name, key) else addToList(channelLists, name, key)
        banner(if (inList) "Removed from $name" else "Added to $name")
        save()
    }

    fun openNewList(channel: Channel?) {
        newListChannel = channel
        newListOpen = true
    }

    fun newListError(raw: String): String? = listNameError(channelLists, raw)

    /** Makes the list [raw] with [newListChannel] in it; false when the name can't be used. */
    fun createChannelList(raw: String): Boolean {
        if (listNameError(channelLists, raw) != null) return false
        val name = cleanListName(raw)
        channelLists = createList(channelLists, name)
        newListChannel?.let { channelLists = addToList(channelLists, name, channelListKey(it)) }
        newListOpen = false
        newListChannel = null
        group = ChannelListSel(name)
        query = ""
        save()
        return true
    }

    fun chooseListIcon(name: String, icon: String?) {
        channelLists = setListIcon(channelLists, name, icon)
        listIconFor = null
        save()
    }

    fun deleteChannelList(name: String) {
        channelLists = deleteList(channelLists, name)
        if ((group as? ChannelListSel)?.name == name) group = GroupSel.All
        save()
    }

    fun namedGroups(): List<String> = orderedGroups().filter { it !in hidden }

    fun groupLocked(name: String): Boolean = name in blocked && !adultUnlocked

    /** Blocks or unblocks the group [key]; blocking first sets a PIN, unblocking asks for it. */
    fun setBlocked(key: String, block: Boolean) {
        val apply = {
            blocked = if (block) blocked + key else blocked - key
            val selected = group
            if (block && selected is GroupSel.Named && selected.name == key) group = GroupSel.All
            save()
        }
        when {
            block && !hasPin -> requirePin("Set a PIN to block groups", apply)
            block || adultUnlocked -> apply()
            else -> requirePin("Enter the PIN to unblock “${groupKeyName(key)}”", apply)
        }
    }

    /** Opens the PIN dialog with [title]; [then] runs once the PIN is right, or set when there's none yet. */
    fun requirePin(title: String, then: () -> Unit) {
        pinPrompt = title
        settingNewPin = !hasPin
        pinThen = then
    }

    /** Why [new] can't be the PIN, or null after changing it; [current] must match when there's one. */
    fun changePin(current: String, new: String): String? {
        if (hasPin && hashPin(current) != pinHash) return "That isn't the current PIN."
        if (new.length < 4) return "Use at least 4 characters."
        pinHash = hashPin(new)
        pinChangeOpen = false
        save()
        banner("PIN saved.")
        return null
    }

    fun logo(channel: Channel): String? {
        if (!channel.logo.isNullOrBlank()) return channel.logo
        val key = guideKeys[channel.index] ?: return null
        return guide?.icons?.get(key)
    }

    fun guideKey(channel: Channel): String? = guideKeys[channel.index]

    fun playChannel(channel: Channel) {
        if (groupLocked(channel.group)) {
            askPin(channel.group)
            return
        }
        selectedUrl = channel.url
        recent = (listOf(channel.url) + recent.filter { it != channel.url }).take(40)
        lastChannelUrl = channel.url
        save()
        start(
            PlayRequest(
                url = channel.url,
                userAgent = channel.userAgent ?: source?.effectiveUserAgent ?: DEFAULT_USER_AGENT,
                referrer = channel.referrer,
                title = nameOf(channel),
                live = true,
                cachingMs = if (growLiveBuffer) 6_000 else 1_500,
            ),
        )
    }

    private var lastClick: Pair<String, Long>? = null

    /** A click plays [channel] at once; a second click on it soon after opens the big screen. */
    fun clickChannel(channel: Channel) {
        val now = System.currentTimeMillis()
        val previous = lastClick
        lastClick = channel.url to now
        if (previous != null && previous.first == channel.url && now - previous.second < DOUBLE_CLICK_MS) {
            if (selectedUrl == channel.url) theater = true
            return
        }
        playChannel(channel)
    }

    /** A double click on the picture opens or leaves the big screen. */
    fun clickPicture() {
        val now = System.currentTimeMillis()
        val previous = lastClick
        lastClick = PICTURE to now
        if (previous != null && previous.first == PICTURE && now - previous.second < DOUBLE_CLICK_MS) {
            lastClick = null
            if (playback.title != null || theater) theater = !theater
        }
    }

    fun playProgramme(channel: Channel, programme: Programme) {
        if (programme.stop > System.currentTimeMillis()) {
            playChannel(channel)
            return
        }
        val pl = playlist ?: return
        val zone = pl.serverTimeZone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneOffset.UTC
        val url = catchupUrl(channel, programme.start, programme.stop, System.currentTimeMillis(), zone)
        if (url == null) {
            banner("No archive for that programme.")
            return
        }
        selectedUrl = channel.url
        start(
            PlayRequest(
                url = url,
                userAgent = channel.userAgent ?: source?.effectiveUserAgent ?: DEFAULT_USER_AGENT,
                referrer = channel.referrer,
                title = "${nameOf(channel)} · ${programme.title}",
                live = false,
                durationMs = (programme.stop - programme.start).coerceAtLeast(0),
            ),
        )
    }

    fun zap(delta: Int) {
        val list = visibleChannels()
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.url == selectedUrl }
        val next = if (index < 0) 0 else index + delta
        playChannel(list[floorMod(next, list.size)])
    }

    fun toggleFavorite(channel: Channel) {
        favorites = if (channel.url in favorites) favorites.filter { it != channel.url } else favorites + channel.url
        save()
    }

    /** Hides the group or category [key] (see [groupKey]), with Undo. */
    fun hideGroup(key: String) {
        setHidden(listOf(key), hide = true)
        banner("“${groupKeyName(key)}” hidden", undo = { setHidden(listOf(key), hide = false) })
    }

    fun unhide(key: String) = setHidden(listOf(key), hide = false)

    fun setHidden(keys: Collection<String>, hide: Boolean) {
        hidden = if (hide) hidden + keys else hidden - keys.toSet()
        val selected = group
        if (selected is GroupSel.Named && selected.name in hidden) group = GroupSel.All
        if (movieCategoryName()?.let { groupKey(Section.Movies, it) in hidden } == true) movieCategoryId = SAVED_CATEGORY
        if (showCategoryName()?.let { groupKey(Section.Shows, it) in hidden } == true) showCategoryId = SAVED_CATEGORY
        save()
    }

    private fun movieCategoryName() = movieCategories.firstOrNull { it.id == movieCategoryId }?.name
    private fun showCategoryName() = showCategories.firstOrNull { it.id == showCategoryId }?.name

    /** Every group of [section], hidden ones too: the playlist's for TV, the provider's categories otherwise. */
    fun allGroups(section: Section): List<String> = when (section) {
        Section.Live -> orderedGroups()
        Section.Movies -> movieCategories.map { it.name }
        Section.Shows -> showCategories.map { it.name }
    }

    fun visibleCategories(section: Section): List<Category> =
        (if (section == Section.Movies) movieCategories else showCategories).filter { groupKey(section, it.name) !in hidden }

    /** Loads the categories of Movies or Shows if they aren't yet, so they can be hidden from Settings. */
    fun loadCategories(section: Section) {
        if (section != Section.Live && hasVod) ensureVod(section, open = false)
    }

    fun channelHidden(channel: Channel): Boolean = hiddenChannels.isNotEmpty() && channelListKey(channel) in hiddenChannels

    /** The hidden channels, named as on screen with their group; ones the playlist no longer has show their saved key. */
    fun hiddenChannelRows(): List<Pair<String, String>> {
        val byKey = playlist?.channels?.filter { channelHidden(it) }?.associateBy(::channelListKey).orEmpty()
        return hiddenChannels.map { key ->
            key to (byKey[key]?.let { "${nameOf(it)} · ${it.group}" } ?: key)
        }.sortedBy { it.second.lowercase() }
    }

    fun hideChannel(channel: Channel) {
        val key = channelListKey(channel)
        hiddenChannels = hiddenChannels + key
        save()
        banner("“${nameOf(channel)}” hidden", undo = { showChannel(key) })
    }

    fun showChannel(key: String) {
        hiddenChannels = hiddenChannels - key
        save()
    }

    /** New groups start hidden, to show from What changed; a renamed group stays hidden if it was. */
    private fun placeNewGroups(found: PlaylistChanges) {
        val hide = found.newGroups.map { it.group } + found.renamed.filterValues { it in hidden }.keys
        if (hide.isNotEmpty()) hidden = hidden + hide
    }

    /** One line on what an update changed, counting only channels in the groups on show. */
    fun changesSummary(found: PlaylistChanges): String {
        val added = found.added.filter { it.group !in hidden }.sumOf { it.count }
        val removed = found.removed.filter { it.group !in hidden }.sumOf { it.count }
        val inYours = listOfNotNull("$added new".takeIf { added > 0 }, "$removed removed".takeIf { removed > 0 })
            .joinToString(", ").takeIf { it.isNotEmpty() }?.let { "$it in your groups" }
        val renamed = found.renamed.size.takeIf { it > 0 }?.let { plural(it, "group") + " renamed" }
        val brandNew = found.newGroups.size.takeIf { it > 0 }?.let { plural(it, "new group") + ", hidden" }
        return listOfNotNull(inYours, renamed, brandNew).joinToString(" · ").ifEmpty { "nothing changed in your groups" }
    }

    fun chooseSort(next: ChannelSort) {
        sort = next
        save()
    }

    fun changeVolume(percent: Int) {
        volume = percent.coerceIn(0, 150)
        player.setVolume(volume)
        save()
    }

    fun askPin(groupName: String) = requirePin("“$groupName” is blocked") {
        group = GroupSel.Named(groupName)
        query = ""
    }

    fun submitPin(entered: String) {
        if (pinPrompt == null) return
        if (settingNewPin) {
            if (entered.length < 4) {
                banner("Use at least 4 characters.")
                return
            }
            pinHash = hashPin(entered)
            save()
        } else if (hashPin(entered) != pinHash) {
            banner("Wrong PIN.")
            return
        }
        adultUnlocked = true
        pinPrompt = null
        pinThen?.invoke()
        pinThen = null
    }

    fun cancelPin() {
        pinPrompt = null
        pinThen = null
    }

    /** Writes a backup in the Android app's format, so it restores on a phone or TV too, and the other way round. */
    fun exportBackup(file: File, includeLogin: Boolean) {
        val text = com.sdaza.iptv.data.writeBackup(backupValues(), includeLogin, appVersion(), System.currentTimeMillis())
        runCatching { file.writeText(text) }
            .onSuccess { banner("Backup saved to ${file.name}.") }
            .onFailure { banner("Couldn't save the backup: ${it.message}") }
    }

    /** Reads [file]; a good backup waits in [pendingRestore] for the viewer to confirm. */
    fun openBackup(file: File) {
        runCatching { com.sdaza.iptv.data.readBackup(file.readText()) }
            .onSuccess { pendingRestore = it }
            .onFailure { banner(it.message ?: "That file isn't a backup.") }
    }

    fun confirmRestore() {
        val backup = pendingRestore ?: return
        pendingRestore = null
        applyBackup(backup.values, backup.hasLogin)
        save()
        banner("Backup restored.")
        if (backup.hasLogin) saveSource(source ?: return) else refresh()
    }

    private fun backupValues(): Map<String, Any> {
        val pl = playlist
        fun refs(urls: List<String>) = org.json.JSONArray().apply {
            urls.forEach { url -> put(org.json.JSONObject().put("url", url).put("name", pl?.byUrl?.get(url)?.name.orEmpty())) }
        }.toString()
        val values = LinkedHashMap<String, Any>()
        source?.let { s ->
            values["source"] = org.json.JSONObject()
                .put("type", s.type.name).put("name", s.name).put("url", s.url)
                .put("username", s.username).put("password", s.password)
                .put("epgUrl", s.epgUrl).put("userAgent", s.userAgent).put("liveOnly", s.liveOnly)
                .toString()
        }
        values["hiddenGroups"] = hidden
        values["blockedGroups"] = blocked
        values["autoBlocked"] = autoBlocked
        values["favorites"] = refs(favorites)
        values["recent"] = refs(recent)
        values["channelLists"] = com.sdaza.iptv.data.channelListsToJson(channelLists)
        values["savedTitles"] = org.json.JSONArray().apply {
            savedTitles.forEach { t ->
                put(
                    org.json.JSONObject().put("section", t.section.key).put("id", t.id).put("title", t.title)
                        .put("image", t.image.orEmpty()).apply { t.rating?.let { put("rating", it) } }
                        .put("extension", t.extension).put("categoryId", t.categoryId.orEmpty())
                        .put("categoryKey", t.categoryKey.orEmpty()).put("savedAt", t.savedAt),
                )
            }
        }.toString()
        values["groupOrder"] = org.json.JSONArray(groupOrder).toString()
        values["channelOrder"] = org.json.JSONObject().apply { channelOrder.forEach { (g, keys) -> put(g, org.json.JSONArray(keys)) } }.toString()
        values["channelSort"] = sort.name
        values["vodSort"] = vodSort.name
        values["watched"] = org.json.JSONArray().apply {
            continueWatching.forEach { e ->
                put(
                    org.json.JSONObject().put("key", e.key).put("position", e.position).put("duration", e.duration)
                        .put("updatedAt", e.updatedAt).put("title", e.title).put("image", e.image.orEmpty())
                        .put("extension", e.extension).put("seriesId", e.seriesId.orEmpty())
                        .put("seriesName", e.seriesName.orEmpty()).put("categoryKey", e.categoryKey.orEmpty()),
                )
            }
        }.toString()
        values["autoRefresh"] = autoRefresh
        values["shortNames"] = shortNames
        values["autoPip"] = floatOnLeave
        values["growLiveBuffer"] = growLiveBuffer
        values["resumeLast"] = resumeLast
        pinHash?.let { values["pinHash"] = it }
        // Only the Mac app reads these; Android keeps them untouched.
        values["macHiddenChannels"] = hiddenChannels
        values["macAutoHiddenChannels"] = autoHiddenChannels
        values["macTopOrder"] = org.json.JSONArray(topOrder).toString()
        return values
    }

    private fun applyBackup(v: Map<String, Any>, withLogin: Boolean) {
        val pl = playlist
        fun str(key: String) = v[key] as? String
        fun set(key: String) = (v[key] as? Set<*>)?.map { it.toString() }?.toSet().orEmpty()
        fun bool(key: String, default: Boolean) = v[key] as? Boolean ?: default
        fun strings(json: String?) = runCatching { org.json.JSONArray(json ?: "[]").let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList())
        // A favorite keeps its address when the playlist has it, otherwise it's found by name, as on Android.
        fun urls(json: String?) = runCatching {
            val a = org.json.JSONArray(json ?: "[]")
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                val url = o.getString("url")
                if (pl == null || url in pl.byUrl) url else pl.byName[o.optString("name").lowercase()]?.url ?: url
            }.distinct()
        }.getOrDefault(emptyList())
        if (withLogin) str("source")?.let { json ->
            runCatching {
                val o = org.json.JSONObject(json)
                source = PlaylistSource(
                    type = SourceType.valueOf(o.getString("type")), name = o.optString("name"), url = o.getString("url"),
                    username = o.optString("username"), password = o.optString("password"), epgUrl = o.optString("epgUrl"),
                    userAgent = o.optString("userAgent"), liveOnly = o.optBoolean("liveOnly", true),
                )
            }
        }
        hidden = set("hiddenGroups")
        blocked = set("blockedGroups")
        autoBlocked = set("autoBlocked")
        favorites = urls(str("favorites"))
        recent = urls(str("recent"))
        channelLists = com.sdaza.iptv.data.channelListsFromJson(str("channelLists"))
        savedTitles = runCatching {
            val a = org.json.JSONArray(str("savedTitles") ?: "[]")
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                SavedTitle(
                    section = Section.entries.first { it.key == o.getString("section") }, id = o.getString("id"),
                    title = o.optString("title"), image = o.optString("image").ifEmpty { null },
                    rating = o.optDouble("rating").takeIf { !it.isNaN() }, extension = o.optString("extension", "mp4"),
                    categoryId = o.optString("categoryId").ifEmpty { null }, categoryKey = o.optString("categoryKey").ifEmpty { null },
                    savedAt = o.optLong("savedAt"),
                )
            }
        }.getOrDefault(emptyList())
        groupOrder = strings(str("groupOrder"))
        channelOrder = runCatching {
            val o = org.json.JSONObject(str("channelOrder") ?: "{}")
            o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { a -> List(a.length()) { a.getString(it) } } }
        }.getOrDefault(emptyMap())
        sort = ChannelSort.entries.firstOrNull { it.name == str("channelSort") } ?: ChannelSort.Default
        vodSort = VodSort.entries.firstOrNull { it.name == str("vodSort") } ?: VodSort.Added
        continueWatching = runCatching {
            val a = org.json.JSONArray(str("watched") ?: "[]")
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                WatchEntry(
                    key = o.getString("key"), position = o.getLong("position"), duration = o.optLong("duration"),
                    updatedAt = o.optLong("updatedAt"), title = o.optString("title"), image = o.optString("image").ifEmpty { null },
                    extension = o.optString("extension", "mp4"), seriesId = o.optString("seriesId").ifEmpty { null },
                    seriesName = o.optString("seriesName").ifEmpty { null }, categoryKey = o.optString("categoryKey").ifEmpty { null },
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
        autoRefresh = bool("autoRefresh", true)
        shortNames = bool("shortNames", true)
        floatOnLeave = bool("autoPip", false)
        growLiveBuffer = bool("growLiveBuffer", false)
        resumeLast = bool("resumeLast", true)
        pinHash = str("pinHash")
        hiddenChannels = set("macHiddenChannels")
        autoHiddenChannels = set("macAutoHiddenChannels")
        // A backup from a phone or TV knows nothing of hiding adult groups; this Mac hides them again on the next load.
        adultHidden = false
        topOrder = strings(str("macTopOrder"))
        adultUnlocked = false
    }

    fun backupFileName(): String = "ziptv-backup-${java.time.LocalDate.now()}.json"

    /** Shows [text] for a few seconds; with [undo], an Undo button beside it. */
    fun banner(text: String, undo: (() -> Unit)? = null) {
        banner = text
        bannerUndo = undo
        scope.launch {
            delay(if (undo != null) 7_000 else 4_500)
            if (banner == text) {
                banner = null
                bannerUndo = null
            }
        }
    }

    fun undoBanner() {
        bannerUndo?.invoke()
        banner = null
        bannerUndo = null
    }

    fun selectCategory(section: Section, id: String) {
        if (id != SAVED_CATEGORY) {
            val key = categoryKey(section, id) ?: return
            if (key in hidden) return
            if (groupLocked(key)) {
                requirePin("Enter the PIN to open “${groupKeyName(key)}”") { selectCategory(section, id) }
                return
            }
        }
        vodQuery = ""
        if (section == Section.Movies) {
            movieCategoryId = id
            movieDetail = null
        } else {
            showCategoryId = id
            seriesDetail = null
        }
        if (id == SAVED_CATEGORY) return
        val cachedMovies = movieCache[id]
        val cachedShows = showCache[id]
        if (section == Section.Movies && cachedMovies != null) {
            movies = cachedMovies
            return
        }
        if (section == Section.Shows && cachedShows != null) {
            shows = cachedShows
            return
        }
        val src = source ?: return
        scope.launch {
            vodBusy = true
            try {
                if (section == Section.Movies) {
                    val loaded = withContext(Dispatchers.IO) { XtreamApi(catalog.http, src).movies(id) }
                    movieCache[id] = loaded
                    if (movieCategoryId == id) movies = loaded
                } else {
                    val loaded = withContext(Dispatchers.IO) { XtreamApi(catalog.http, src).shows(id) }
                    showCache[id] = loaded
                    if (showCategoryId == id) shows = loaded
                }
            } catch (e: Exception) {
                banner(e.friendly())
            } finally {
                vodBusy = false
            }
        }
    }

    /** The movies on screen: search results, Saved, or the category's, in the order chosen. */
    fun shownMovies(): List<Movie> {
        val q = vodQuery.trim()
        val base = when {
            q.isNotEmpty() -> {
                val allowed = allowedCategories(Section.Movies)
                allMovies.orEmpty().filter { it.categoryId in allowed && it.name.contains(q, ignoreCase = true) }
            }
            movieCategoryId == SAVED_CATEGORY -> return saved(Section.Movies).map {
                Movie(it.id, it.title, it.image, it.rating, it.extension, it.categoryId)
            }
            else -> movies
        }
        return sortedVod(base, vodSort, { it.name }, { it.rating }, { it.added })
    }

    fun shownShows(): List<Series> {
        val q = vodQuery.trim()
        val base = when {
            q.isNotEmpty() -> {
                val allowed = allowedCategories(Section.Shows)
                allShows.orEmpty().filter { it.categoryId in allowed && it.name.contains(q, ignoreCase = true) }
            }
            showCategoryId == SAVED_CATEGORY -> return saved(Section.Shows).map {
                Series(it.id, it.title, it.image, null, null, null, it.rating, it.categoryId)
            }
            else -> shows
        }
        return sortedVod(base, vodSort, { it.name }, { it.rating }, { it.added })
    }

    private fun categoryKey(section: Section, id: String?): String? =
        (if (section == Section.Movies) movieCategories else showCategories)
            .firstOrNull { it.id == id }?.let { groupKey(section, it.name) }

    private fun allowedCategories(section: Section) = visibleCategories(section)
        .filterNot { groupLocked(groupKey(section, it.name)) }.mapTo(HashSet()) { it.id }

    private fun accessible(key: String?) = key == null || (key !in hidden && !groupLocked(key))

    fun saved(section: Section): List<SavedTitle> = savedTitles.filter {
        it.section == section && accessible(it.categoryKey) && accessible(categoryKey(section, it.categoryId))
    }

    /** Sorting applies to a category or search; Saved keeps the order titles were saved in. */
    fun canSortVod(section: Section): Boolean =
        vodQuery.isNotBlank() || (if (section == Section.Movies) movieCategoryId else showCategoryId) != SAVED_CATEGORY

    fun chooseVodSort(next: VodSort) {
        vodSort = next
        save()
    }

    /** Searches every movie or show; the first search of a section downloads all its titles. */
    fun searchVod(section: Section, text: String) {
        vodQuery = text
        if (section == Section.Movies) movieDetail = null else seriesDetail = null
        if (text.isBlank() || vodSearchBusy) return
        if ((if (section == Section.Movies) allMovies else allShows) != null) return
        val src = source ?: return
        scope.launch {
            vodSearchBusy = true
            try {
                withContext(Dispatchers.IO) {
                    val api = XtreamApi(catalog.http, src)
                    if (section == Section.Movies) allMovies = api.movies(null) else allShows = api.shows(null)
                }
            } catch (e: Exception) {
                banner(e.friendly())
            } finally {
                vodSearchBusy = false
            }
        }
    }

    fun isSaved(section: Section, id: String): Boolean = savedTitles.any { it.key == savedKey(section, id) }

    fun toggleSavedMovie(movie: Movie) = toggleSavedTitle(
        SavedTitle(Section.Movies, movie.id, movie.name, movie.poster, movie.rating, movie.extension, movie.categoryId, savedAt = System.currentTimeMillis()),
    )

    fun toggleSavedShow(series: Series) = toggleSavedTitle(
        SavedTitle(Section.Shows, series.id, series.name, series.cover, series.rating, categoryId = series.categoryId, savedAt = System.currentTimeMillis()),
    )

    private fun toggleSavedTitle(title: SavedTitle) {
        val removed = savedTitles.any { it.key == title.key }
        savedTitles = com.sdaza.iptv.data.toggleSaved(savedTitles, title)
        banner(if (removed) "Removed from Saved" else "Added to Saved")
        save()
    }

    fun openMovie(movie: Movie) {
        movieDetail = movie
        movieInfo = null
        val src = source ?: return
        scope.launch {
            movieInfo = runCatching {
                withContext(Dispatchers.IO) { XtreamApi(catalog.http, src).movieInfo(movie.id) }
            }.getOrNull()
        }
    }

    fun openSeries(series: Series) {
        seriesDetail = series
        seriesInfo = null
        val src = source ?: return
        scope.launch {
            seriesInfo = runCatching {
                withContext(Dispatchers.IO) { XtreamApi(catalog.http, src).showInfo(series.id) }
            }.getOrNull()
        }
    }

    fun playMovie(movie: Movie) {
        val src = source ?: return
        val url = XtreamApi(catalog.http, src).movieUrl(movie)
        val key = "${WatchEntry.MOVIE_PREFIX}${movie.id}"
        val resume = continueWatching.find { it.key == key }
        start(
            PlayRequest(
                url = url,
                userAgent = src.effectiveUserAgent,
                title = movie.name,
                live = false,
                seekMs = resume?.position ?: 0,
                durationMs = parseDuration(movieInfo?.duration),
                watchKey = key,
                categoryKey = categoryKey(Section.Movies, movie.categoryId),
                artwork = movie.poster,
            ),
        )
        theater = true
    }

    fun playEpisode(series: Series, episode: com.sdaza.iptv.data.Episode) {
        val src = source ?: return
        val url = XtreamApi(catalog.http, src).episodeUrl(episode)
        val key = "${WatchEntry.EPISODE_PREFIX}${episode.id}"
        val resume = continueWatching.find { it.key == key }
        start(
            PlayRequest(
                url = url,
                userAgent = src.effectiveUserAgent,
                title = "${series.name} · ${episode.title.ifBlank { "Episode ${episode.number}" }}",
                live = false,
                seekMs = resume?.position ?: 0,
                durationMs = episode.durationSecs * 1000L,
                watchKey = key,
                categoryKey = categoryKey(Section.Shows, series.categoryId),
                artwork = episode.image ?: series.cover,
                seriesId = series.id,
                seriesName = series.name,
            ),
        )
        theater = true
    }

    fun continueFor(section: Section): List<WatchEntry> = continueWatching.filter {
        accessible(it.categoryKey) && it.isEpisode == (section == Section.Shows)
    }

    fun resumeEntry(entry: WatchEntry) {
        val src = source ?: return
        if (entry.key.startsWith(WatchEntry.MOVIE_PREFIX)) {
            val id = entry.itemId
            val movie = movies.find { it.id == id }
                ?: Movie(id, entry.title, entry.image, null, entry.extension.ifBlank { "mp4" }, null)
            playMovie(movie)
            return
        }
        start(
            PlayRequest(
                url = entryUrl(src, entry),
                userAgent = src.effectiveUserAgent,
                title = entry.title,
                live = false,
                seekMs = entry.position,
                durationMs = entry.duration,
                watchKey = entry.key,
                artwork = entry.image,
                seriesId = entry.seriesId,
                seriesName = entry.seriesName,
            ),
        )
        theater = true
    }

    private fun entryUrl(src: PlaylistSource, entry: WatchEntry): String {
        val api = XtreamApi(catalog.http, src)
        return if (entry.key.startsWith(WatchEntry.MOVIE_PREFIX)) {
            api.movieUrl(Movie(entry.itemId, entry.title, entry.image, null, entry.extension.ifBlank { "mp4" }, null))
        } else {
            api.episodeUrl(
                com.sdaza.iptv.data.Episode(
                    id = entry.itemId,
                    season = 0,
                    number = 0,
                    title = entry.title,
                    extension = entry.extension.ifBlank { "mp4" },
                    plot = null,
                    image = entry.image,
                    durationSecs = (entry.duration / 1000).toInt(),
                ),
            )
        }
    }

    private var activeCategoryKey: String? = null

    private fun start(request: PlayRequest) {
        activeCategoryKey = request.categoryKey
        activeWatchKey = request.watchKey
        activeWatchImage = request.artwork
        activeSeriesId = request.seriesId
        activeSeriesName = request.seriesName
        if (request.durationMs > 0) playback = playback.copy(durationMs = request.durationMs)
        player.play(request)
    }

    private fun noteProgress(position: Long, duration: Long) {
        val key = activeWatchKey ?: return
        if (position < 5_000) return
        if (duration > 0 && position > duration * 0.95) {
            continueWatching = continueWatching.filter { it.key != key }
            save()
            return
        }
        val existing = continueWatching.find { it.key == key }
        val entry = WatchEntry(
            key = key,
            position = position,
            duration = duration.takeIf { it > 0 } ?: existing?.duration ?: 0,
            updatedAt = System.currentTimeMillis(),
            title = playback.title ?: existing?.title.orEmpty(),
            image = activeWatchImage ?: existing?.image,
            extension = existing?.extension.orEmpty(),
            seriesId = activeSeriesId ?: existing?.seriesId,
            seriesName = activeSeriesName ?: existing?.seriesName,
            categoryKey = activeCategoryKey ?: existing?.categoryKey,
        )
        continueWatching = (listOf(entry) + continueWatching.filter { it.key != key }).take(40)
        save()
    }

    /**
     * Opens Movies or Shows. Categories saved from last time show at once and update quietly in the background,
     * once per session.
     */
    private fun ensureVod(section: Section, open: Boolean = true) {
        val existing = if (section == Section.Movies) movieCategories else showCategories
        if (existing.isNotEmpty()) {
            val current = if (section == Section.Movies) movieCategoryId else showCategoryId
            if (open && current == null) visibleCategories(section).firstOrNull()?.let { selectCategory(section, it.id) }
            if (section !in vodFetched) fetchCategories(section, open = false, quiet = true)
            return
        }
        fetchCategories(section, open, quiet = false)
    }

    private fun fetchCategories(section: Section, open: Boolean, quiet: Boolean) {
        val src = source ?: return
        vodFetched += section
        scope.launch {
            if (!quiet) vodBusy = true
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val api = XtreamApi(catalog.http, src)
                    if (section == Section.Movies) api.movieCategories() else api.showCategories()
                }
                if (src != source) return@launch
                blockAdultCategories(section, loaded)
                if (section == Section.Movies) movieCategories = loaded else showCategories = loaded
                writeVodCache()
                if (open) visibleCategories(section).firstOrNull()?.let { selectCategory(section, it.id) }
            } catch (e: Exception) {
                vodFetched -= section
                if (!quiet) banner(e.friendly())
            } finally {
                if (!quiet) vodBusy = false
            }
        }
    }

    private suspend fun readVodCache() {
        if (source?.type != SourceType.XTREAM) return
        val saved = withContext(Dispatchers.IO) {
            runCatching { gson.fromJson(vodFile().readText(), SavedVod::class.java) }.getOrNull()
        } ?: return
        movieCategories = saved.movies.orEmpty().filter { it.id != null && it.name != null }
        showCategories = saved.shows.orEmpty().filter { it.id != null && it.name != null }
    }

    private fun writeVodCache() {
        if (!saveEnabled) return
        val json = gson.toJson(SavedVod(movieCategories, showCategories))
        scope.launch(Dispatchers.IO) {
            val file = vodFile()
            val tmp = File(file.path + ".tmp")
            runCatching {
                tmp.writeText(json)
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }

    private class SavedVod(val movies: List<Category>? = null, val shows: List<Category>? = null)

    private fun refreshGuideIfStale(gen: Int, src: PlaylistSource, pl: Playlist) {
        val urls = src.guideUrls(pl.epgUrl)
        val old = System.currentTimeMillis() - guideUpdatedAt > GUIDE_MAX_AGE
        if (guide == null || old || guideSourceKey != sourceKey(urls)) refreshGuide(gen, src, pl)
    }

    private fun refreshGuide(gen: Int, src: PlaylistSource, pl: Playlist) {
        val urls = src.guideUrls(pl.epgUrl)
        if (urls.isEmpty() || guideBusy) return
        guideBusy = true
        scope.launch {
            try {
                val mem = withContext(Dispatchers.IO) { catalog.guide(urls, src.effectiveUserAgent, pl) }
                if (gen != playlistGen) return@launch
                val savedAt = System.currentTimeMillis()
                val key = sourceKey(urls)
                guide = mem
                guideUpdatedAt = savedAt
                guideSourceKey = key
                rebind()
                if (saveEnabled) withContext(Dispatchers.IO) { runCatching { mem.write(guideFile(), savedAt, key) } }
            } catch (e: Exception) {
                if (gen == playlistGen && guide == null) banner("No guide. ${e.friendly()}")
            } finally {
                if (gen == playlistGen) {
                    guideBusy = false
                    if (starting) watchNow()
                }
            }
        }
    }

    private fun loadAccount(src: PlaylistSource) {
        scope.launch {
            account = runCatching { withContext(Dispatchers.IO) { XtreamApi(catalog.http, src).account() } }.getOrNull()
        }
    }

    private suspend fun rebind() {
        val pl = playlist
        val current = guide
        val keys = withContext(Dispatchers.Default) {
            if (pl != null && current != null) current.channelKeys(pl) else emptyMap()
        }
        if (playlist === pl && guide === current) guideKeys = keys
    }

    private fun order(channels: List<Channel>): List<Channel> = when (sort) {
        ChannelSort.Name -> sortedByName(channels) { it.name }
        ChannelSort.LastWatched -> {
            val rank = recent.withIndex().associate { it.value to it.index }
            channels.sortedBy { rank[it.url] ?: Int.MAX_VALUE }
        }
        ChannelSort.Default -> channels
    }

    private fun channelBlocked(channel: Channel): Boolean = channel.group in hidden || groupLocked(channel.group)

    private fun clearVod() {
        vodFetched.clear()
        movieCache.clear()
        showCache.clear()
        movieCategories = emptyList()
        showCategories = emptyList()
        movies = emptyList()
        shows = emptyList()
        allMovies = null
        allShows = null
        vodQuery = ""
        movieDetail = null
        seriesDetail = null
    }

    private fun readCache(): Playlist? {
        val file = File(supportDir(), "channels.m3u")
        if (!file.isFile || file.length() == 0L) return null
        return runCatching { file.bufferedReader().use { M3uParser.parse(it, liveOnly = false) } }.getOrNull()
            ?.takeIf { it.channels.isNotEmpty() }
    }

    private suspend fun restore() {
        val saved = withContext(Dispatchers.IO) {
            val file = File(supportDir(), "state.json")
            runCatching { gson.fromJson(file.readText(), Saved::class.java) }.getOrNull()
        } ?: return
        source = saved.source
        favorites = saved.favorites.orEmpty()
        recent = saved.recent.orEmpty()
        hidden = saved.hiddenGroups.orEmpty().toSet()
        hiddenChannels = saved.hiddenChannels.orEmpty().toSet()
        groupOrder = saved.groupOrder.orEmpty()
        channelOrder = saved.channelOrder.orEmpty()
        topOrder = saved.topOrder.orEmpty()
        floatOnLeave = saved.floatOnLeave ?: false
        // Earlier versions kept the PIN itself; it's kept hashed now.
        pinHash = saved.pinHash ?: saved.pin?.takeIf { it.isNotBlank() }?.let(::hashPin)
        blocked = saved.blockedGroups?.toSet() ?: emptySet()
        autoBlocked = saved.autoBlocked?.toSet() ?: emptySet()
        autoHiddenChannels = saved.autoHiddenChannels?.toSet() ?: emptySet()
        adultHidden = saved.adultHidden ?: false
        autoRefresh = saved.autoRefresh ?: true
        resumeLast = saved.resumeLast ?: true
        growLiveBuffer = saved.growLiveBuffer ?: false
        playlistUpdatedAt = saved.playlistUpdatedAt ?: 0L
        sort = runCatching { ChannelSort.valueOf(saved.sort ?: "Default") }.getOrDefault(ChannelSort.Default)
        continueWatching = saved.continueWatching.orEmpty()
        lastChannelUrl = saved.lastChannelUrl
        selectedUrl = saved.lastChannelUrl
        volume = (saved.volume ?: 100).coerceIn(0, 150)
        vodSort = runCatching { VodSort.valueOf(saved.vodSort ?: "Added") }.getOrDefault(VodSort.Added)
        savedTitles = saved.savedTitles.orEmpty().filter { it.section != null && it.id != null }
        channelLists = saved.channelLists.orEmpty().map { it.copy(channels = it.channels.orEmpty()) }
        shortNames = saved.shortNames ?: true
        changes = playlistChangesFromJson(saved.changes)
    }

    @Synchronized
    private fun save() {
        if (!saveEnabled || !booted) return
        val saved = Saved(
            source = source,
            favorites = favorites,
            recent = recent,
            hiddenGroups = hidden.toList(),
            hiddenChannels = hiddenChannels.toList(),
            groupOrder = groupOrder,
            channelOrder = channelOrder,
            topOrder = topOrder,
            floatOnLeave = floatOnLeave,
            pinHash = pinHash,
            blockedGroups = blocked.toList(),
            autoBlocked = autoBlocked.toList(),
            autoHiddenChannels = autoHiddenChannels.toList(),
            adultHidden = adultHidden,
            autoRefresh = autoRefresh,
            resumeLast = resumeLast,
            growLiveBuffer = growLiveBuffer,
            playlistUpdatedAt = playlistUpdatedAt,
            sort = sort.name,
            continueWatching = continueWatching,
            lastChannelUrl = lastChannelUrl,
            volume = volume,
            vodSort = vodSort.name,
            savedTitles = savedTitles,
            channelLists = channelLists,
            shortNames = shortNames,
            changes = changes?.let(::playlistChangesToJson),
        )
        val file = File(supportDir(), "state.json")
        val tmp = File(file.path + ".tmp")
        runCatching {
            tmp.writeText(gson.toJson(saved))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            Files.setPosixFilePermissions(
                file.toPath(),
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
        }
    }

    private data class Saved(
        val source: PlaylistSource? = null,
        val favorites: List<String>? = null,
        val recent: List<String>? = null,
        val hiddenGroups: List<String>? = null,
        val hiddenChannels: List<String>? = null,
        val groupOrder: List<String>? = null,
        val channelOrder: Map<String, List<String>>? = null,
        val topOrder: List<String>? = null,
        val floatOnLeave: Boolean? = null,
        /** Only read, from versions that kept the PIN itself. */
        val pin: String? = null,
        val pinHash: String? = null,
        val blockedGroups: List<String>? = null,
        val autoBlocked: List<String>? = null,
        val autoHiddenChannels: List<String>? = null,
        val adultHidden: Boolean? = null,
        val autoRefresh: Boolean? = null,
        val resumeLast: Boolean? = null,
        val growLiveBuffer: Boolean? = null,
        val playlistUpdatedAt: Long? = null,
        val sort: String? = null,
        val continueWatching: List<WatchEntry>? = null,
        val lastChannelUrl: String? = null,
        val volume: Int? = null,
        val vodSort: String? = null,
        val savedTitles: List<SavedTitle>? = null,
        val channelLists: List<ChannelList>? = null,
        val shortNames: Boolean? = null,
        val changes: String? = null,
    )
}

fun supportDir(): File {
    val home = File(System.getProperty("user.home"))
    val dir = if (System.getProperty("os.name").contains("Mac", ignoreCase = true)) {
        File(home, "Library/Application Support/ziptv")
    } else {
        File(home, ".ziptv")
    }
    dir.mkdirs()
    return dir
}

private fun floorMod(value: Int, size: Int): Int = ((value % size) + size) % size

/** Keeps a channel's place in its group by name, as the Android app does, across address and password changes. */
private fun channelKey(channel: Channel): String = channel.name.trim().lowercase()

// Ids of the menu's top entries; the leading NUL keeps them apart from any group name.
const val TOP_FAVORITES = "\u0000favorites"
const val TOP_RECENT = "\u0000recent"
const val TOP_ALL = "\u0000all"
const val TOP_LIST = "\u0000list:"

private const val DOUBLE_CLICK_MS = 400L

/** The phone and TV apps update the guide when it's this old. */
private const val GUIDE_MAX_AGE = 12 * 3_600_000L

/** Opening or returning to the app reuses recently updated channels. */
private const val BACK_CHANNELS_MAX_AGE = 15 * 60_000L

/** An app left open and in front refreshes channels older than this. */
private const val OPEN_CHANNELS_MAX_AGE = 12 * 3_600_000L

private const val STALE_CHECK_MS = 10 * 60_000L

private const val MIN_STALE_GAP_MS = 60_000L

private fun guideFile() = File(supportDir(), "guide.bin")

private fun vodFile() = File(supportDir(), "categories.json")

/** Which guide addresses a saved guide came from. Hashed, since Xtream addresses carry the password. */
private fun sourceKey(urls: List<String>): String =
    java.security.MessageDigest.getInstance("SHA-256").digest(urls.joinToString("\n").toByteArray())
        .joinToString("") { "%02x".format(it) }

/** Stands for the picture in [DesktopModel.clickPicture]'s double-click tracking, which no channel URL can equal. */
private const val PICTURE = "\u0000picture"

/** The PIN as the Android app hashes it, so the same PIN works after a backup moves between devices. */
private fun hashPin(pin: String): String =
    java.security.MessageDigest.getInstance("SHA-256").digest("iptv-pin:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

fun appVersion(): String = System.getProperty("ziptv.version") ?: ""

fun plural(count: Int, noun: String): String = "$count ${if (count == 1) noun else noun + "s"}"

private fun parseDuration(value: String?): Long {
    val text = value?.trim().orEmpty()
    if (text.isEmpty()) return 0
    text.toLongOrNull()?.let { if (it > 0) return it * 1000 }
    val parts = text.split(':').mapNotNull { it.toLongOrNull() }
    val seconds = when (parts.size) {
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        2 -> parts[0] * 60 + parts[1]
        else -> return 0
    }
    return seconds * 1000
}
