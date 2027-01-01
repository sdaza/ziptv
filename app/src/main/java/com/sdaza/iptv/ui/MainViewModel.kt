package com.sdaza.iptv.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.text.format.DateFormat
import android.util.LruCache
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaMetadata
import com.sdaza.iptv.BuildConfig
import com.sdaza.iptv.PlaybackService
import com.sdaza.iptv.data.AccountInfo
import com.sdaza.iptv.data.AppRelease
import com.sdaza.iptv.data.AppUpdates
import com.sdaza.iptv.data.Backup
import com.sdaza.iptv.data.BackupException
import com.sdaza.iptv.data.Category
import com.sdaza.iptv.data.Channel
import com.sdaza.iptv.data.ChannelList
import com.sdaza.iptv.data.ChannelListSel
import com.sdaza.iptv.data.ChannelSort
import com.sdaza.iptv.data.DAY_MS
import com.sdaza.iptv.data.DEFAULT_USER_AGENT
import com.sdaza.iptv.data.EpgRepository
import com.sdaza.iptv.data.Episode
import com.sdaza.iptv.data.FavoriteRef
import com.sdaza.iptv.data.GroupSel
import com.sdaza.iptv.data.LIST_ICONS
import com.sdaza.iptv.data.Movie
import com.sdaza.iptv.data.MovieInfo
import com.sdaza.iptv.data.Move
import com.sdaza.iptv.data.NewChannelList
import com.sdaza.iptv.data.Playlist
import com.sdaza.iptv.data.PlaylistChanges
import com.sdaza.iptv.data.PlaylistRepository
import com.sdaza.iptv.data.PlaylistSource
import com.sdaza.iptv.data.Prefs
import com.sdaza.iptv.data.Programme
import com.sdaza.iptv.data.SavedSel
import com.sdaza.iptv.data.SavedTitle
import com.sdaza.iptv.data.Section
import com.sdaza.iptv.data.Series
import com.sdaza.iptv.data.SeriesInfo
import com.sdaza.iptv.data.SourceType
import com.sdaza.iptv.data.VodRepository
import com.sdaza.iptv.data.VodSort
import com.sdaza.iptv.data.WatchEntry
import com.sdaza.iptv.data.addToList
import com.sdaza.iptv.data.applyOrder
import com.sdaza.iptv.data.archiveHolds
import com.sdaza.iptv.data.catchupUrl
import com.sdaza.iptv.data.changesBetween
import com.sdaza.iptv.data.channelListKey
import com.sdaza.iptv.data.cleanListName
import com.sdaza.iptv.data.createList
import com.sdaza.iptv.data.deleteList
import com.sdaza.iptv.data.friendlyMessage
import com.sdaza.iptv.data.groupKey
import com.sdaza.iptv.data.groupKeyName
import com.sdaza.iptv.data.isNewerVersion
import com.sdaza.iptv.data.listNameError
import com.sdaza.iptv.data.listsHolding
import com.sdaza.iptv.data.adultVodKeys
import com.sdaza.iptv.data.looksAdult
import com.sdaza.iptv.data.moveAmong
import com.sdaza.iptv.data.moveList
import com.sdaza.iptv.data.nameRanks
import com.sdaza.iptv.data.needsServerZone
import com.sdaza.iptv.data.placeAmong
import com.sdaza.iptv.data.readBackup
import com.sdaza.iptv.data.removeFromList
import com.sdaza.iptv.data.savedKey
import com.sdaza.iptv.data.setListIcon
import com.sdaza.iptv.data.sortedByName
import com.sdaza.iptv.data.sortedByRank
import com.sdaza.iptv.data.sortedVod
import com.sdaza.iptv.data.target
import com.sdaza.iptv.data.toggleSaved
import com.sdaza.iptv.data.xtreamLogin
import com.sdaza.iptv.player.RemoteControls
import com.sdaza.iptv.player.Stream
import com.sdaza.iptv.player.TrackChoice
import com.sdaza.iptv.player.TvPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.concurrent.TimeUnit

enum class Screen { Setup, Browse, Guide, Settings, Groups, Changes, MovieDetails, SeriesDetails }

class PinRequest(val title: String, val create: Boolean, val onSuccess: () -> Unit)

class Snack(val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)

/** Naming a new channel list; [channel], when given, goes in it. [show] opens the list once it's made. */
class ListNameRequest(val channel: Channel?, val show: Boolean)

/** Where Settings' look for a newer ziptv on GitHub has got to. */
sealed interface AppUpdate {
    data object Unchecked : AppUpdate
    data object Checking : AppUpdate
    data object Latest : AppUpdate
    data class Available(val release: AppRelease) : AppUpdate
    /** [percent] of the app file downloaded, or null until its size is known. */
    data class Downloading(val release: AppRelease, val percent: Int?) : AppUpdate
    /** Downloaded and handed to the system installer, which can be opened again if it was closed. */
    data class Downloaded(val release: AppRelease, val apk: File) : AppUpdate
}

/** A channel's place in the list its order is kept for; [inGroup] when that's its group, not the list on screen. */
class MovePosition(val index: Int, val last: Int, val inGroup: Boolean)

data class GroupItem(
    val selection: GroupSel,
    val title: String,
    val locked: Boolean,
    val groupKey: String? = null,
    /** The icon a channel list wears, an id of [LIST_ICONS]; null for the plain one. */
    val listIcon: String? = null,
) {
    val key: String = when (selection) {
        GroupSel.Favorites -> "\u0000favorites"
        GroupSel.Recent -> "\u0000recent"
        GroupSel.All -> "\u0000all"
        is GroupSel.Continue -> "\u0000continue:${selection.section.key}"
        is GroupSel.Named -> "group:${selection.name}"
        is GroupSel.Vod -> "vod:${selection.section.key}:${selection.id}"
        is ChannelListSel -> "\u0000list:${selection.name}"
        NewChannelList -> "\u0000newlist"
        is SavedSel -> "\u0000saved:${selection.section.key}"
    }

    /** What it's ordered by among its section's groups; null for the entries that always come first. */
    val orderName: String? = when (selection) {
        is GroupSel.Named -> selection.name
        is GroupSel.Vod -> selection.name
        else -> null
    }
}

/** A tile in the movie and show grids. */
data class Poster(
    val key: String,
    val title: String,
    val image: String?,
    val caption: String? = null,
    val rating: Double? = null,
    val progress: Float? = null,
    val movie: Movie? = null,
    val series: Series? = null,
    val entry: WatchEntry? = null,
    val saved: SavedTitle? = null,
)

/** The movie, episode or past programme shown in the fullscreen player. */
data class VodPlayback(
    val key: String,
    val title: String,
    val subtitle: String?,
    val image: String?,
    val stream: Stream,
    val extension: String,
    val categoryKey: String?,
    val series: Series? = null,
    val episode: Episode? = null,
    /** The live channel whose archive is playing [programme]. */
    val channel: Channel? = null,
    val programme: Programme? = null,
    /** Where in [programme] the archive stream begins. */
    val offsetMs: Long = 0,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val playlists = PlaylistRepository(app, http)
    private val guide = EpgRepository(app, http)
    private val vod = VodRepository(http)
    private val updates = AppUpdates(http)
    private val updatesDir = File(app.cacheDir, "updates")

    val tv = TvPlayer(app, prefs.audioPassthrough, prefs.growLiveBuffer)
    val channelListState = LazyListState()
    val reorderListState = LazyListState()
    val posterGridState = LazyGridState()
    /** The poster last opened, for a remote's focus to come back to. */
    var openedPosterKey: String? = null
        private set
    /** The TV guide's place, kept while a programme plays over it: its channel row and the time at its left edge. */
    val guideListState = LazyListState()
    var guideTime: Long? = null

    var source by mutableStateOf(prefs.source)
        private set
    var hidden by mutableStateOf(prefs.hiddenGroups)
        private set
    var blocked by mutableStateOf(prefs.blockedGroups)
        private set
    var favorites by mutableStateOf(prefs.favorites)
        private set
    var channelLists by mutableStateOf(prefs.channelLists)
        private set
    private var savedTitles by mutableStateOf(prefs.savedTitles)
    var listNameRequest by mutableStateOf<ListNameRequest?>(null)
        private set
    var hasPin by mutableStateOf(prefs.hasPin)
        private set
    /** What the last channel update that changed anything brought, for Settings to list. */
    var playlistChanges by mutableStateOf(prefs.playlistChanges)
        private set
    var playlistUpdatedAt by mutableLongStateOf(prefs.playlistUpdatedAt)
        private set
    var guideUpdatedAt by mutableLongStateOf(prefs.guideUpdatedAt)
        private set
    var autoRefresh by mutableStateOf(prefs.autoRefresh)
        private set
    var autoRefreshGuide by mutableStateOf(prefs.autoRefreshGuide)
        private set
    var shortNames by mutableStateOf(prefs.shortNames)
        private set
    var autoPip by mutableStateOf(prefs.autoPip)
        private set
    var backgroundAudio by mutableStateOf(prefs.backgroundAudio)
        private set
    var audioPassthrough by mutableStateOf(prefs.audioPassthrough)
        private set
    var growLiveBuffer by mutableStateOf(prefs.growLiveBuffer)
        private set
    /** Leaving the app left the sound playing, with the video off until the app is back. */
    private var playingInBackground = false
    var resumeLast by mutableStateOf(prefs.resumeLast)
        private set
    var matchFrameRate by mutableStateOf(prefs.matchFrameRate)
        private set
    var matchFrameRateLive by mutableStateOf(prefs.matchFrameRateLive)
        private set
    /**
     * A live channel's frame rate, chosen in the player, that the TV's refresh rate is kept suited to whatever the
     * settings say: channels changing don't change it, until it's chosen off or playback stops.
     */
    var pinnedFrameRate by mutableStateOf<Float?>(null)
        private set
    /** The video is playing in its floating (picture-in-picture) window; kept up to date by the activity. */
    var inPip by mutableStateOf(false)
    private var groupOrder by mutableStateOf(prefs.groupOrder)
    private var categoryOrder by mutableStateOf(prefs.categoryOrder)
    private var channelOrder by mutableStateOf(prefs.channelOrder)
    var channelSort by mutableStateOf(prefs.channelSort)
        private set
    var vodSort by mutableStateOf(prefs.vodSort)
        private set
    private var watched by mutableStateOf(prefs.watched)
    private var recent by mutableStateOf(prefs.recent)
    private var recentBeforeLast: List<FavoriteRef> = emptyList()
    private var recentSince = 0L
    /**
     * Recent as it was when the list on screen opened, for [ChannelSort.LastWatched]: sorted by Recent itself, each
     * channel tuned to would jump to the top of the list under the remote.
     */
    private var recentAtOpen by mutableStateOf(prefs.recent)

    var playlist by mutableStateOf<Playlist?>(null)
        private set
    var loadingPlaylist by mutableStateOf(false)
        private set
    var starting by mutableStateOf(false)
        private set
    private var lastPlaylistCheck = 0L
    var loadingGuide by mutableStateOf(false)
        private set
    var setupError by mutableStateOf<String?>(null)
        private set

    var screen by mutableStateOf(if (prefs.source == null) Screen.Setup else Screen.Browse)
        private set
    private val backStack = mutableListOf<Screen>()

    var section by mutableStateOf(Section.Live)
        private set
    var selection by mutableStateOf(decodeSelection(prefs.lastGroup))
        private set
    private var vodSelections by mutableStateOf<Map<Section, GroupSel>>(emptyMap())
    var searching by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
        private set
    var scrollRequest by mutableStateOf<Int?>(null)
    var gridScrollRequest by mutableStateOf(false)

    var current by mutableStateOf<Channel?>(null)
        private set
    /** The channel watched before the current one, to jump back to. */
    var previous by mutableStateOf<Channel?>(null)
        private set
    var fullscreen by mutableStateOf(false)
        private set
    private var zapList: List<Channel> = emptyList()
    private val zapBurst = ZapBurst<Channel>(ZAP_SETTLE_MS)
    private var zapJob: Job? = null
    /** The channel zapped to that full screen shows while more presses may follow, before it tunes. */
    val zapTarget: Channel? get() = zapBurst.pending
    /** The channel on its way, named over the last picture until its own shows. */
    val tuningTo: Channel? get() = zapTarget ?: current?.takeIf { tv.tuning && liveInPlayer }

    /** When the sleep timer stops playback, or null when it doesn't run on a clock. */
    var sleepAt by mutableStateOf<Long?>(null)
        private set
    /** The sleep timer stops playback when the movie or episode ends instead of going on to the next. */
    var sleepAfterVideo by mutableStateOf(false)
        private set
    private var sleepJob: Job? = null

    var clock by mutableLongStateOf(System.currentTimeMillis())
        private set
    private var guideKeys by mutableStateOf<Map<Int, String>>(emptyMap())
    private var guideIcons by mutableStateOf<Map<String, String>>(emptyMap())
    private var nowPlaying by mutableStateOf<Map<String, Programme>>(emptyMap())
    var currentGuide by mutableStateOf<List<Programme>>(emptyList())
        private set
    private var guideJob: Job? = null
    /** Goes up whenever the guide's programmes or their links to channels change, so the TV guide reloads. */
    var guideVersion by mutableIntStateOf(0)
        private set
    /** Whether it's known which channels the guide has: until then, one without programmes may yet have some. */
    var guideLinked by mutableStateOf(false)
        private set
    private val programmeCache = LruCache<String, List<Programme>>(PROGRAMME_CACHE_SIZE)

    var vodCategories by mutableStateOf<Map<Section, List<Category>>>(emptyMap())
        private set
    private val loadingCategories = mutableSetOf<Section>()
    private var vodMovies by mutableStateOf<List<Movie>>(emptyList())
    private var vodShows by mutableStateOf<List<Series>>(emptyList())
    private var vodItemsKey by mutableStateOf<String?>(null)
    var vodLoading by mutableStateOf(false)
        private set
    var vodError by mutableStateOf<String?>(null)
        private set
    private var vodJob: Job? = null
    private var allMovies by mutableStateOf<List<Movie>?>(null)
    private var allShows by mutableStateOf<List<Series>?>(null)
    private var loadingAll by mutableStateOf<Set<Section>>(emptySet())

    var movie by mutableStateOf<Movie?>(null)
        private set
    var movieInfo by mutableStateOf<MovieInfo?>(null)
        private set
    var series by mutableStateOf<Series?>(null)
        private set
    var seriesInfo by mutableStateOf<SeriesInfo?>(null)
        private set
    var season by mutableIntStateOf(0)
        private set
    var detailsLoading by mutableStateOf(false)
        private set
    var detailsError by mutableStateOf<String?>(null)
        private set
    private var detailsCategoryKey: String? = null
    private var detailsJob: Job? = null

    var vodNow by mutableStateOf<VodPlayback?>(null)
        private set
    private var vodTicker: Job? = null
    private var catchupJob: Job? = null
    private var serverZone: ZoneId? = null
    /** The live channel was fullscreen when its archive started, so leaving the archive goes back there. */
    private var catchupFromFullscreen = false

    var reordering by mutableStateOf(false)
        private set
    val reorderItems = mutableStateListOf<Channel>()

    private var openedLockedGroup by mutableStateOf<String?>(null)
    private var groupsAdminUnlocked = false
    var pinRequest by mutableStateOf<PinRequest?>(null)
        private set
    var snack by mutableStateOf<Snack?>(null)
        private set

    var account by mutableStateOf<AccountInfo?>(null)
        private set
    var accountLoading by mutableStateOf(false)
        private set
    var backupDialog by mutableStateOf(false)
        private set
    /** A backup file that was opened and waits for the viewer to confirm restoring it. */
    var pendingRestore by mutableStateOf<Backup?>(null)
        private set
    var appUpdate by mutableStateOf<AppUpdate>(AppUpdate.Unchecked)
        private set
    /** A newer release that was found and waits for the viewer to choose to install it. */
    var updateOffer by mutableStateOf<AppRelease?>(null)
        private set

    val hasVod: Boolean get() = source?.type == SourceType.XTREAM

    private val orderedGroups: List<String> by derivedStateOf {
        applyOrder(playlist?.groups.orEmpty(), groupOrder) { it }
    }

    private val orderedByGroup: Map<String, List<Channel>> by derivedStateOf {
        val p = playlist ?: return@derivedStateOf emptyMap()
        val order = channelOrder
        if (order.isEmpty()) {
            p.byGroup
        } else {
            p.byGroup.mapValues { (group, list) -> order[group]?.let { applyOrder(list, it, ::channelKey) } ?: list }
        }
    }

    private val orderedCategories: Map<Section, List<Category>> by derivedStateOf {
        vodCategories.mapValues { (s, categories) ->
            categoryOrder[s.key]?.let { order -> applyOrder(categories, order) { it.name } } ?: categories
        }
    }

    /** Group (TV) or category (movies, shows) names of [section] in the user's order, hidden ones included. */
    fun groupNames(section: Section): List<String> =
        if (section == Section.Live) orderedGroups else orderedCategories[section].orEmpty().map { it.name }.distinct()

    val visibleChannels: List<Channel> by derivedStateOf {
        orderedGroups.flatMap { g -> if (g in hidden || g in blocked) emptyList() else orderedByGroup[g].orEmpty() }
    }

    private val resolvedFavorites: List<Channel> by derivedStateOf {
        val p = playlist ?: return@derivedStateOf emptyList()
        favorites.mapNotNull { p.byUrl[it.url] ?: p.byName[it.name.lowercase()] }.distinctBy { it.index }
    }

    private val favoriteIndexes: Set<Int> by derivedStateOf {
        resolvedFavorites.mapTo(HashSet()) { it.index }
    }

    /** Saved channels stay visible even if their group is hidden; blocked groups still need the PIN. */
    val favoriteChannels: List<Channel> by derivedStateOf {
        resolvedFavorites.filter { it.group !in blocked }
    }

    private val byListKey: Map<String, Channel> by derivedStateOf {
        HashMap<String, Channel>().apply { playlist?.channels?.forEach { putIfAbsent(channelListKey(it), it) } }
    }

    /** The channels of the viewer's list [name]; like favorites, blocked groups' channels stay out. */
    private fun channelsOfList(name: String): List<Channel> =
        channelLists.firstOrNull { it.name == name }?.channels.orEmpty()
            .mapNotNull { byListKey[it] }
            .filter { it.group !in blocked }

    val recentChannels: List<Channel> by derivedStateOf {
        val p = playlist ?: return@derivedStateOf emptyList()
        recent.mapNotNull { p.byUrl[it.url] ?: p.byName[it.name.lowercase()] }
            .distinctBy { it.index }
            .filter { it.group !in blocked }
    }

    /** Where each channel comes in the whole playlist sorted by name, by [Channel.index]. */
    private val channelNameRanks: IntArray by derivedStateOf { nameRanks(playlist?.channels.orEmpty()) { nameOf(it) } }

    /** Addresses of the channels watched lately, latest first, as [recentAtOpen] has them. */
    private val lastWatchedOrder: List<String> by derivedStateOf {
        val p = playlist ?: return@derivedStateOf emptyList()
        recentAtOpen.mapNotNull { (p.byUrl[it.url] ?: p.byName[it.name.lowercase()])?.url }
    }

    /** [channels] in the order chosen for channel lists. */
    private fun sortedAsChosen(channels: List<Channel>): List<Channel> = when (channelSort) {
        ChannelSort.Default -> channels
        ChannelSort.Name -> sortedByRank(channels, channelNameRanks)
        ChannelSort.LastWatched -> applyOrder(channels, lastWatchedOrder) { it.url }
    }

    private val continueMovies: List<WatchEntry> by derivedStateOf {
        watched.values.filter { !it.isEpisode && entryAccessible(it) }.sortedByDescending { it.updatedAt }
    }

    private val continueShows: List<WatchEntry> by derivedStateOf {
        watched.values.filter { it.isEpisode && entryAccessible(it) }
            .groupBy { it.seriesId ?: it.key }
            .map { (_, entries) -> entries.maxBy { it.updatedAt } }
            .sortedByDescending { it.updatedAt }
    }

    private val categoryNames: Map<Section, Map<String, String>> by derivedStateOf {
        vodCategories.mapValues { (_, categories) -> categories.associate { it.id to it.name } }
    }

    val activeSelection: GroupSel
        get() = if (section == Section.Live) selection else vodSelections[section] ?: GroupSel.Continue(section)

    val groupItems: List<GroupItem> by derivedStateOf {
        when (val s = section) {
            Section.Live -> {
                if (playlist == null) return@derivedStateOf emptyList()
                buildList {
                    add(GroupItem(GroupSel.Favorites, "Favorites", locked = false))
                    channelLists.forEach { list ->
                        add(GroupItem(ChannelListSel(list.name), list.name, locked = false, listIcon = list.icon))
                    }
                    add(GroupItem(NewChannelList, "New list", locked = false))
                    if (recentChannels.isNotEmpty()) {
                        add(GroupItem(GroupSel.Recent, "Recent", locked = false))
                    }
                    add(GroupItem(GroupSel.All, "All channels", locked = false))
                    orderedGroups.forEach { g ->
                        if (g !in hidden) {
                            add(GroupItem(GroupSel.Named(g), g, g in blocked, groupKey = g))
                        }
                    }
                }
            }
            else -> buildList {
                if (continueEntries(s).isNotEmpty()) {
                    add(GroupItem(GroupSel.Continue(s), "Continue watching", locked = false))
                }
                add(GroupItem(SavedSel(s), "Saved", locked = false))
                orderedCategories[s].orEmpty().forEach { c ->
                    val key = groupKey(s, c.name)
                    if (key !in hidden) {
                        add(GroupItem(GroupSel.Vod(s, c.id, c.name), c.name, key in blocked, groupKey = key))
                    }
                }
            }
        }
    }

    val listChannels: List<Channel> by derivedStateOf {
        val q = query.trim()
        if (searching && q.isNotEmpty()) {
            sortedAsChosen(visibleChannels.filter { it.name.contains(q, ignoreCase = true) })
        } else {
            when (val s = selection) {
                GroupSel.Favorites -> sortedAsChosen(favoriteChannels)
                GroupSel.Recent -> recentChannels
                GroupSel.All -> sortedAsChosen(visibleChannels)
                is GroupSel.Named -> if (accessible(s.name)) sortedAsChosen(orderedByGroup[s.name].orEmpty()) else emptyList()
                is ChannelListSel -> sortedAsChosen(channelsOfList(s.name))
                else -> emptyList()
            }
        }
    }

    val posters: List<Poster> by derivedStateOf {
        val s = section
        val q = query.trim()
        val list = when {
            s == Section.Live -> emptyList()
            searching && (q.isEmpty() || vodCategories[s] == null) -> emptyList()
            searching && s == Section.Movies -> sortedPosters(
                allMovies.orEmpty()
                    .filter { it.name.contains(q, ignoreCase = true) && categoryAccessible(s, it.categoryId) }
                    .map(::moviePoster),
            )
            searching -> sortedPosters(
                allShows.orEmpty()
                    .filter { it.name.contains(q, ignoreCase = true) && categoryAccessible(s, it.categoryId) }
                    .map(::seriesPoster),
            )
            else -> when (val sel = activeSelection) {
                is GroupSel.Continue -> continueEntries(s).map(::entryPoster)
                is SavedSel -> savedOf(s).map(::savedPoster)
                is GroupSel.Vod -> when {
                    !accessible(groupKey(s, sel.name)) || vodItemsKey != itemsKey(sel) -> emptyList()
                    s == Section.Movies -> sortedPosters(vodMovies.map(::moviePoster))
                    else -> sortedPosters(vodShows.map(::seriesPoster))
                }
                else -> emptyList()
            }
        }
        list.distinctBy { it.key }
    }

    val searchLoading: Boolean get() = section in loadingAll

    val selectionTitle: String
        get() = when (val s = activeSelection) {
            GroupSel.Favorites -> "Favorites"
            GroupSel.Recent -> "Recent"
            GroupSel.All -> "All channels"
            is GroupSel.Continue -> "Continue watching"
            is GroupSel.Named -> s.name
            is GroupSel.Vod -> s.name
            is ChannelListSel -> s.name
            NewChannelList -> "New list"
            is SavedSel -> "Saved"
        }

    /** A category's titles, or search results, in the order chosen for movies and shows. */
    private fun sortedPosters(posters: List<Poster>): List<Poster> =
        sortedVod(posters, vodSort, { it.title }, { it.rating }, { it.movie?.added ?: it.series?.added })

    /** The sort button shows in categories; search follows its order, Continue watching and Saved keep their own. */
    val canSortVod: Boolean
        get() = section != Section.Live && !searching && activeSelection is GroupSel.Vod && posters.size > 1

    /** The channel list on screen follows [channelSort]: Recent always lists the latest first. */
    val canSortChannels: Boolean
        get() = section == Section.Live && !searching && selection != GroupSel.Recent && listChannels.size > 1

    val canReorder: Boolean
        get() = section == Section.Live && !searching && channelSort == ChannelSort.Default &&
            (selection == GroupSel.Favorites || selection is GroupSel.Named) && listChannels.size > 1

    /** Channels on screen can be dragged into a new order; in All channels each stays within its group. */
    val canDragChannels: Boolean
        get() = section == Section.Live && !searching && !reordering && listChannels.size > 1 &&
            channelSort == ChannelSort.Default &&
            (selection == GroupSel.All || selection == GroupSel.Favorites || selection is GroupSel.Named)

    init {
        tv.setTrackPreferences(prefs.audioLanguage, prefs.subtitleLanguage, prefs.subtitlesOff)
        PlaybackService.player = RemoteControls(tv.player, ::playFromRemote, ::skipFromRemote)
        viewModelScope.launch { snapshotFlow { nowShowing() }.collect(tv::setMetadata) }
        viewModelScope.launch { startup() }
        // The installer copies an update before it installs it, so the one downloaded last time isn't needed.
        viewModelScope.launch(Dispatchers.IO) { updatesDir.deleteRecursively() }
        viewModelScope.launch {
            while (isActive) {
                clock = System.currentTimeMillis()
                refreshNowPlaying()
                delay(TICK_MS - System.currentTimeMillis() % TICK_MS)
            }
        }
    }

    fun isFavorite(channel: Channel): Boolean = channel.index in favoriteIndexes

    fun nowFor(channel: Channel): Programme? =
        guideKeys[channel.index]?.let { nowPlaying[it] }?.takeIf { it.stop > clock }

    fun channelCount(group: String): Int = playlist?.byGroup?.get(group)?.size ?: 0

    // region Navigation

    fun open(target: Screen) {
        if (target == screen) return
        if (reordering) cancelReorder()
        if (screen == Screen.Browse && target != Screen.MovieDetails && target != Screen.SeriesDetails) {
            searching = false
            query = ""
        }
        backStack.add(screen)
        screen = target
    }

    fun back(): Boolean {
        if (screen == Screen.Groups) groupsAdminUnlocked = false
        if (backStack.isEmpty()) return false
        screen = backStack.removeAt(backStack.lastIndex)
        if (screen == Screen.Browse && section == Section.Live) returnToLive()
        return true
    }

    /** The live channel from the bar at the bottom, in full screen: over the TV guide, or else the channel list. */
    fun expandLive() {
        if (current == null) return
        if (screen != Screen.Guide) {
            groupsAdminUnlocked = false
            backStack.clear()
            screen = Screen.Browse
            selectSection(Section.Live)
        }
        returnToLive()
        if (current != null) fullscreen = true
    }

    fun openGuide() {
        if (section != Section.Live || playlist == null) return
        guideTime = null
        showPlayingInGuide()
        open(Screen.Guide)
    }

    /** Scrolls the guide to the channel that's on, two rows down from its top. */
    fun showPlayingInGuide() {
        val playing = current?.let { listChannels.positionOf(it) } ?: -1
        guideListState.requestScrollToItem((playing - 2).coerceAtLeast(0))
    }

    /** The live channel is on screen: in the channel list or the TV guide. */
    private val liveOnScreen: Boolean
        get() = section == Section.Live && (screen == Screen.Browse || screen == Screen.Guide)

    /**
     * The player has the live channel, playing or stopped, rather than a movie or nothing. It plays on while the app is
     * used to look around, in a bar at the bottom of the screens that don't show it.
     */
    val liveInPlayer: Boolean
        get() = vodNow == null && current?.url?.let { it == tv.streamUrl } == true

    val liveFullscreen: Boolean
        get() = fullscreen && current != null && liveOnScreen

    fun openSearch() {
        if (reordering) return
        searching = true
        query = ""
        if (section != Section.Live) loadAll(section)
    }

    fun closeSearch() {
        searching = false
        query = ""
        scrollRequest = 0
        gridScrollRequest = true
    }

    fun updateQuery(value: String) {
        query = value
        scrollRequest = 0
        gridScrollRequest = true
    }

    fun selectSection(target: Section) {
        if (target == section || reordering) return
        if (target != Section.Live && !hasVod) return
        searching = false
        query = ""
        section = target
        if (target == Section.Live) {
            returnToLive()
        } else {
            fullscreen = false
            ensureCategories(target)
        }
    }

    // endregion

    // region Playlist and guide

    fun saveSource(newSource: PlaylistSource) {
        if (loadingPlaylist) return
        viewModelScope.launch {
            setupError = null
            loadingPlaylist = true
            lastPlaylistCheck = SystemClock.elapsedRealtime()
            val fresh = try {
                playlists.download(newSource)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setupError = e.friendlyMessage()
                null
            } finally {
                loadingPlaylist = false
            }
            if (fresh == null) return@launch

            val firstSetup = source == null
            prefs.source = newSource
            source = newSource
            playlistChanges = null
            prefs.playlistChanges = null
            markPlaylistUpdated()
            prefs.guideUpdatedAt = 0
            guideUpdatedAt = 0
            stopPlayback()
            previous = null
            account = null
            serverZone = null
            resetVod()
            if (firstSetup) selection = GroupSel.All
            backStack.clear()
            screen = Screen.Browse
            adultSnack(applyPlaylist(fresh))?.let { snack = it }
            updateGuide(announce = false)
        }
    }

    fun refreshPlaylist() {
        viewModelScope.launch { if (updatePlaylist(announce = true)) updateGuide(announce = false) }
    }

    /** Quiet refresh for opening the app and pull-to-refresh; the guide only follows when it's stale. */
    fun refreshChannels() {
        viewModelScope.launch { if (updatePlaylist(announce = false)) updateGuideIfStale() }
    }

    fun toggleAutoRefresh() {
        autoRefresh = !autoRefresh
        prefs.autoRefresh = autoRefresh
    }

    fun toggleShortNames() {
        shortNames = !shortNames
        prefs.shortNames = shortNames
    }

    /** How [channel] is called on screen: without the tag its group starts with, unless that's turned off. */
    fun nameOf(channel: Channel): String = if (shortNames) channel.shortName else channel.name

    fun toggleAutoRefreshGuide() {
        autoRefreshGuide = !autoRefreshGuide
        prefs.autoRefreshGuide = autoRefreshGuide
    }

    fun toggleAutoPip() {
        autoPip = !autoPip
        prefs.autoPip = autoPip
    }

    fun toggleBackgroundAudio() {
        backgroundAudio = !backgroundAudio
        prefs.backgroundAudio = backgroundAudio
    }

    fun toggleAudioPassthrough() {
        audioPassthrough = !audioPassthrough
        prefs.audioPassthrough = audioPassthrough
        tv.setPassthrough(audioPassthrough)
    }

    fun toggleGrowLiveBuffer() {
        growLiveBuffer = !growLiveBuffer
        prefs.growLiveBuffer = growLiveBuffer
        tv.setLiveBufferGrowth(growLiveBuffer)
    }

    fun toggleResumeLast() {
        resumeLast = !resumeLast
        prefs.resumeLast = resumeLast
    }

    fun toggleMatchFrameRate() {
        matchFrameRate = !matchFrameRate
        prefs.matchFrameRate = matchFrameRate
    }

    fun toggleMatchFrameRateLive() {
        matchFrameRateLive = !matchFrameRateLive
        prefs.matchFrameRateLive = matchFrameRateLive
    }

    fun togglePinnedFrameRate() {
        pinnedFrameRate = if (pinnedFrameRate == null) tv.frameRate else null
    }

    fun loadAccount() {
        val src = source?.takeIf { it.type == SourceType.XTREAM } ?: return
        if (accountLoading) return
        viewModelScope.launch {
            accountLoading = true
            try {
                val info = vod.account(src)
                if (source == src) account = info
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (account == null) snack = Snack("Couldn't check the subscription: ${e.friendlyMessage()}")
            } finally {
                accountLoading = false
            }
        }
    }

    /** A video is on screen and playing, or about to. */
    private val videoPlaying: Boolean
        get() = (tv.playing || tv.buffering) && !tv.casting && (vodNow != null || liveInPlayer)

    /** Leaving the app should keep the video going in a floating window. */
    val pipOnLeave: Boolean
        get() = autoPip && videoPlaying

    fun refreshGuide() {
        viewModelScope.launch { updateGuide(announce = true) }
    }

    private suspend fun startup() {
        if (source == null) return
        starting = true
        try {
            prepareChannels()
        } finally {
            starting = false
        }
    }

    private suspend fun prepareChannels() {
        loadingPlaylist = true
        val cached = try {
            playlists.loadCached()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            // The channels, or the download that replaces missing ones, follow in the same frame.
            loadingPlaylist = false
        }
        var blockedNow = 0
        if (cached != null) {
            blockedNow = showPlaylist(cached)
            adultSnack(blockedNow)?.let { snack = it }
        }
        val outdated = prefs.cacheFormat < CACHE_FORMAT
        val age = System.currentTimeMillis() - playlistUpdatedAt
        val keepSaved = cached != null && !outdated && (!autoRefresh || age in 0 until REOPEN_REFRESH_MS)
        lastPlaylistCheck = SystemClock.elapsedRealtime()
        val downloaded = !keepSaved && updatePlaylist(announce = false, blockedBefore = blockedNow)
        // A changed playlist already linked its guide in applyPlaylist.
        if (cached != null && playlist === cached) linkGuide(cached)
        when {
            downloaded && outdated -> updateGuide(announce = false)
            keepSaved || downloaded -> updateGuideIfStale()
        }
        if (starting) resumeLastChannel()
    }

    fun useSavedGuide() {
        if (!starting || !loadingGuide) return
        starting = false
        resumeLastChannel()
    }

    /**
     * True when the channels were downloaded. Quiet updates only speak up when channels came or went in the groups the
     * viewer shows, new groups came, or adult groups were blocked; [blockedBefore] are those just blocked in the saved
     * channels, which this message would hide.
     */
    private suspend fun updatePlaylist(announce: Boolean, blockedBefore: Int = 0): Boolean {
        val src = source ?: return false
        if (loadingPlaylist) return false
        loadingPlaylist = true
        lastPlaylistCheck = SystemClock.elapsedRealtime()
        return try {
            downloadAndApplyPlaylist(src, announce, blockedBefore)
        } finally {
            loadingPlaylist = false
        }
    }

    private suspend fun downloadAndApplyPlaylist(src: PlaylistSource, announce: Boolean, blockedBefore: Int): Boolean {
        val fresh = try {
            playlists.download(src)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            snack = Snack("Couldn't update channels: ${e.friendlyMessage()}")
            return false
        }
        val previous = playlist
        markPlaylistUpdated()
        val (same, changes) = withContext(Dispatchers.Default) {
            when {
                previous == null -> false to null
                // Most refreshes bring the channels already shown; showing them again would rebuild every list.
                fresh.sameAs(previous) -> true to null
                else -> false to changesBetween(previous, fresh, System.currentTimeMillis()).takeUnless { it.isEmpty }
            }
        }
        if (changes != null) placeNewGroups(changes)
        val blockedNow = if (same) 0 else applyPlaylist(fresh)
        if (changes != null) {
            playlistChanges = changes
            prefs.playlistChanges = changes
        }
        val summary = when {
            changes != null -> changesSummary(changes, hidden, blocked)
                ?: "nothing changed in your groups".takeIf { announce }
            !announce -> null
            previous == null -> plural(fresh.channels.size, "channel")
            else -> "no channels added or removed"
        }
        if (summary != null || blockedNow > 0) {
            val message = adultSnack(blockedBefore + blockedNow, lead = summary?.let { "Channels updated · $it" })
            snack = when {
                message == null || changes == null || message.action != null -> message
                else -> changesSnack(message.text)
            }
        }
        return true
    }

    /** New groups start hidden, to show from the list of changes; a renamed one stays hidden or blocked if it was. */
    private fun placeNewGroups(changes: PlaylistChanges) {
        val hide = changes.newGroups.map { it.group } + changes.renamed.filterValues { it in hidden }.keys
        val block = changes.renamed.filterValues { it in blocked }.keys
        if (hide.isNotEmpty()) {
            hidden = hidden + hide
            prefs.hiddenGroups = hidden
        }
        if (block.isNotEmpty()) {
            blocked = blocked + block
            prefs.blockedGroups = blocked
        }
    }

    /** [text] about an update, with a way to the list of its changes: a button where one can be pressed, not on TV. */
    private fun changesSnack(text: String): Snack =
        if (getApplication<Application>().isTelevision()) {
            Snack("$text · more in Settings")
        } else {
            Snack(text, "See") { open(Screen.Changes) }
        }

    /** Live TV on [group], from the list of what changed. */
    fun openGroup(group: String) {
        backStack.clear()
        screen = Screen.Browse
        if (section == Section.Live) returnToLive() else selectSection(Section.Live)
        selectGroup(GroupSel.Named(group))
    }

    /** A guide in an old format, or none yet, is always updated; an old one only if Auto-refresh TV guide is on. */
    private suspend fun updateGuideIfStale() {
        val outdated = prefs.guideFormat < GUIDE_FORMAT || guideUpdatedAt == 0L
        val stale = System.currentTimeMillis() - guideUpdatedAt > GUIDE_MAX_AGE
        if (outdated || (autoRefreshGuide && stale)) updateGuide(announce = false)
    }

    private suspend fun updateGuide(announce: Boolean) {
        val src = source ?: return
        val p = playlist ?: return
        val urls = src.guideUrls(p.epgUrl)
        if (urls.isEmpty()) {
            if (announce) snack = Snack("No TV guide (EPG) URL configured")
            return
        }
        if (loadingGuide) return
        loadingGuide = true
        try {
            val count = guide.refresh(urls, src.effectiveUserAgent, p)
            val now = System.currentTimeMillis()
            prefs.guideUpdatedAt = now
            prefs.guideFormat = GUIDE_FORMAT
            guideUpdatedAt = now
            val (keys, icons) = withContext(Dispatchers.IO) { guide.channelKeys(p) to guide.icons() }
            guideKeys = keys
            guideIcons = icons
            guideLinked = true
            programmeCache.evictAll()
            guideVersion++
            refreshNowPlaying()
            loadCurrentGuide()
            if (announce) snack = Snack("TV guide updated · $count programmes")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (announce || guideKeys.isEmpty()) snack = Snack("Couldn't update TV guide: ${e.friendlyMessage()}")
        } finally {
            loadingGuide = false
        }
    }

    /** Returns how many adult groups it blocked. */
    private suspend fun applyPlaylist(p: Playlist): Int {
        val blockedNow = showPlaylist(p)
        linkGuide(p)
        return blockedNow
    }

    /** Returns how many adult groups it blocked. */
    private fun showPlaylist(p: Playlist): Int {
        playlist = p
        healFavorites(p)
        current = current?.let { p.byUrl[it.url] ?: it }
        previous = previous?.let { p.byUrl[it.url] ?: p.byName[it.name.lowercase()] }
        zapList = emptyList()
        val blockedNow = blockAdult(p.groups)
        validateSelection()
        return blockedNow
    }

    /**
     * Groups and categories that read as adult start out blocked, each only once: one unblocked since stays so.
     * Returns how many it blocked, for the message that follows to mention.
     */
    private fun blockAdult(keys: Collection<String>): Int {
        val handled = prefs.autoBlocked
        if (!prefs.adultVodHidden) {
            hidden = hidden + adultVodKeys(handled intersect blocked)
            prefs.hiddenGroups = hidden
            prefs.adultVodHidden = true
        }
        val found = keys.filter { it !in handled && looksAdult(groupKeyName(it)) }.toSet()
        if (found.isEmpty()) return 0
        prefs.autoBlocked = handled + found
        val vod = adultVodKeys(found)
        if (vod.isNotEmpty()) {
            hidden = hidden + vod
            prefs.hiddenGroups = hidden
        }
        val newly = found - blocked
        if (newly.isEmpty()) return 0
        blocked = blocked + newly
        prefs.blockedGroups = blocked
        if (current?.group?.let { it in newly } == true) stopPlayback()
        return newly.size
    }

    /** [lead], then the adult groups just blocked; until there's a PIN to lock them with, it offers to set one. */
    private fun adultSnack(blockedNow: Int, lead: String? = null): Snack? {
        val text = listOfNotNull(lead, "${plural(blockedNow, "adult group")} blocked".takeIf { blockedNow > 0 })
            .joinToString(" · ")
        return when {
            text.isEmpty() -> null
            blockedNow == 0 || hasPin -> Snack(text)
            else -> Snack("$text · set a PIN in Settings to lock ${if (blockedNow == 1) "it" else "them"}", "Set PIN", ::changePin)
        }
    }

    private suspend fun linkGuide(p: Playlist) {
        val (keys, icons) = withContext(Dispatchers.IO) {
            runCatching { guide.channelKeys(p) to guide.icons() }.getOrDefault(emptyMap<Int, String>() to emptyMap())
        }
        guideKeys = keys
        guideIcons = icons
        guideLinked = true
        guideVersion++
        refreshNowPlaying()
        loadCurrentGuide()
    }

    fun hasGuide(channel: Channel): Boolean = guideKeys.containsKey(channel.index)

    /** The TV guide's picture of [channel], for when the channel has no logo of its own or it won't load. */
    fun guideLogo(channel: Channel): String? = guideKeys[channel.index]?.let { guideIcons[it] }

    /** What the TV guide already has for [channel], to show without waiting. */
    fun cachedProgrammes(channel: Channel): List<Programme>? = guideKeys[channel.index]?.let { programmeCache[it] }

    /**
     * Everything the guide keeps for [channel], oldest first, without descriptions: a week of them for each of the
     * rows kept would take a lot of memory. [descriptionOf] reads the one on screen.
     */
    suspend fun programmesFor(channel: Channel): List<Programme> {
        val key = guideKeys[channel.index] ?: return emptyList()
        programmeCache[key]?.let { return it }
        val list = withContext(Dispatchers.IO) {
            runCatching { guide.programmes(key, 0, Long.MAX_VALUE, descriptions = false) }.getOrDefault(emptyList())
        }
        programmeCache.put(key, list)
        return list
    }

    /** [programme]'s description, read from the guide when the list it came from left it out. */
    suspend fun descriptionOf(channel: Channel, programme: Programme): String? {
        programme.description?.let { return it }
        val key = guideKeys[channel.index] ?: return null
        return withContext(Dispatchers.IO) { runCatching { guide.description(key, programme.start) }.getOrNull() }
    }

    /** How many days back the guide can go: as far as the longest archive, or just today. */
    val guideDaysBack: Int
        get() = (playlist?.catchupDays ?: 0).coerceAtMost(MAX_GUIDE_DAYS_BACK)

    /** Re-links favorites whose stream URL changed (new server, password or provider format) by channel name. */
    private fun healFavorites(p: Playlist) {
        var changed = false
        val healed = favorites.map { ref ->
            if (p.byUrl.containsKey(ref.url)) {
                ref
            } else {
                p.byName[ref.name.lowercase()]?.let {
                    changed = true
                    FavoriteRef(it.url, it.name)
                } ?: ref
            }
        }
        if (changed) {
            favorites = healed.distinctBy { it.url }
            prefs.favorites = favorites
        }
    }

    private suspend fun refreshNowPlaying() {
        if (guideKeys.isEmpty()) {
            nowPlaying = emptyMap()
            return
        }
        val now = System.currentTimeMillis()
        val playing = withContext(Dispatchers.IO) {
            runCatching { guide.current(now) }.getOrDefault(emptyMap())
        }
        // A new map with the same programmes would still redraw every channel row.
        if (playing != nowPlaying) nowPlaying = playing
        if (currentGuide.firstOrNull()?.let { it.stop <= now } == true) loadCurrentGuide()
    }

    private fun loadCurrentGuide() {
        guideJob?.cancel()
        val key = current?.let { guideKeys[it.index] }
        if (key == null) {
            currentGuide = emptyList()
            return
        }
        guideJob = viewModelScope.launch {
            currentGuide = withContext(Dispatchers.IO) {
                runCatching { guide.upcoming(key, System.currentTimeMillis()) }.getOrDefault(emptyList())
            }
        }
    }

    private fun markPlaylistUpdated() {
        val now = System.currentTimeMillis()
        prefs.playlistUpdatedAt = now
        prefs.cacheFormat = CACHE_FORMAT
        playlistUpdatedAt = now
    }

    // endregion

    // region Movies and shows

    fun ensureCategories(target: Section) {
        val src = source ?: return
        if (target == Section.Live || !hasVod) return
        if (vodCategories[target] != null) {
            ensureVodSelection(target)
            return
        }
        if (!loadingCategories.add(target)) return
        if (target == section) {
            vodLoading = true
            vodError = null
        }
        viewModelScope.launch {
            try {
                val categories = vod.categories(src, target).distinctBy { it.id }
                vodCategories = vodCategories + (target to categories)
                adultSnack(blockAdult(categories.map { groupKey(target, it.name) }))?.let { snack = it }
                if (target == section) vodLoading = false
                ensureVodSelection(target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (target == section) {
                    vodError = e.friendlyMessage()
                    vodLoading = false
                } else {
                    snack = Snack("Couldn't load ${target.title.lowercase()}: ${e.friendlyMessage()}")
                }
            } finally {
                loadingCategories.remove(target)
            }
        }
    }

    fun retryVod() {
        if (vodCategories[section] == null) ensureCategories(section) else loadVodItems(force = true)
    }

    private fun ensureVodSelection(target: Section) {
        val categories = orderedCategories[target] ?: return
        val valid = when (val s = vodSelections[target]) {
            is GroupSel.Continue -> continueEntries(target).isNotEmpty()
            is GroupSel.Vod -> categories.any { it.id == s.id } && accessible(groupKey(target, s.name))
            is SavedSel -> true
            else -> false
        }
        if (!valid) {
            val first = categories.firstOrNull { groupKey(target, it.name).let { k -> k !in hidden && k !in blocked } }
            val next = when {
                continueEntries(target).isNotEmpty() -> GroupSel.Continue(target)
                first != null -> GroupSel.Vod(target, first.id, first.name)
                else -> null
            }
            vodSelections = if (next == null) vodSelections - target else vodSelections + (target to next)
            gridScrollRequest = true
        }
        if (target == section) loadVodItems()
    }

    private fun loadVodItems(force: Boolean = false) {
        val src = source ?: return
        val s = activeSelection as? GroupSel.Vod
        if (s == null) {
            vodJob?.cancel()
            vodLoading = false
            vodError = null
            return
        }
        val key = itemsKey(s)
        if (!force && key == vodItemsKey && vodError == null) return
        vodJob?.cancel()
        vodError = null
        vodLoading = true
        vodJob = viewModelScope.launch {
            try {
                if (s.section == Section.Movies) vodMovies = vod.movies(src, s.id) else vodShows = vod.shows(src, s.id)
                vodItemsKey = key
                vodLoading = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vodError = e.friendlyMessage()
                vodLoading = false
            }
        }
    }

    private fun loadAll(target: Section) {
        val src = source ?: return
        val loaded = if (target == Section.Movies) allMovies != null else allShows != null
        if (loaded || target in loadingAll) return
        ensureCategories(target)
        loadingAll = loadingAll + target
        viewModelScope.launch {
            try {
                if (target == Section.Movies) allMovies = vod.movies(src, null) else allShows = vod.shows(src, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snack = Snack("Couldn't search ${target.title.lowercase()}: ${e.friendlyMessage()}")
            } finally {
                loadingAll = loadingAll - target
            }
        }
    }

    private fun resetVod() {
        if (vodNow != null) closeVod()
        section = Section.Live
        vodJob?.cancel()
        vodCategories = emptyMap()
        vodSelections = emptyMap()
        vodMovies = emptyList()
        vodShows = emptyList()
        vodItemsKey = null
        vodLoading = false
        vodError = null
        allMovies = null
        allShows = null
    }

    fun openPoster(poster: Poster) {
        openedPosterKey = poster.key
        when {
            poster.saved != null -> openSaved(poster.saved)
            poster.movie != null -> openMovie(poster.movie)
            poster.series != null -> openSeries(poster.series)
            poster.entry != null -> openEntry(poster.entry)
        }
    }

    private fun openEntry(entry: WatchEntry) {
        if (entry.isEpisode) {
            val id = entry.seriesId ?: return
            val show = Series(id, entry.seriesName ?: entry.title, entry.image, null, null, null, null, null)
            openSeries(show, focusEpisode = entry.itemId, categoryKey = entry.categoryKey)
        } else {
            openMovie(Movie(entry.itemId, entry.title, entry.image, null, entry.extension, null), entry.categoryKey)
        }
    }

    private fun openSaved(saved: SavedTitle) {
        if (saved.section == Section.Shows) {
            openSeries(savedSeries(saved), categoryKey = saved.categoryKey)
        } else {
            openMovie(savedMovie(saved), saved.categoryKey)
        }
    }

    private fun savedMovie(s: SavedTitle) = Movie(s.id, s.title, s.image, s.rating, s.extension, s.categoryId)

    private fun savedSeries(s: SavedTitle) = Series(s.id, s.title, s.image, null, null, null, s.rating, s.categoryId)

    fun isSaved(section: Section, id: String): Boolean = savedTitles.any { it.key == savedKey(section, id) }

    fun toggleSavedMovie(target: Movie) =
        toggleSavedTitle(savedTitleOf(target, movieInfo?.rating, detailsCategoryKey))

    fun toggleSavedShow(target: Series) =
        toggleSavedTitle(savedTitleOf(target, seriesInfo?.rating, detailsCategoryKey))

    /** What saving [poster] from a grid would keep, or null for a tile that isn't a movie or show. */
    private fun savedTitleOf(poster: Poster): SavedTitle? {
        poster.saved?.let { return it }
        poster.movie?.let { return savedTitleOf(it, null, categoryKeyFor(Section.Movies, it.categoryId)) }
        poster.series?.let { return savedTitleOf(it, null, categoryKeyFor(Section.Shows, it.categoryId)) }
        val entry = poster.entry ?: return null
        return if (entry.isEpisode) {
            val id = entry.seriesId ?: return null
            val show = Series(id, entry.seriesName ?: entry.title, entry.image, null, null, null, null, null)
            savedTitleOf(show, null, entry.categoryKey)
        } else {
            val movie = Movie(entry.itemId, entry.title, entry.image, null, entry.extension, null)
            savedTitleOf(movie, null, entry.categoryKey)
        }
    }

    private fun savedTitleOf(target: Movie, rating: Double?, categoryKey: String?) = SavedTitle(
        section = Section.Movies,
        id = target.id,
        title = target.name,
        image = target.poster,
        rating = target.rating ?: rating,
        extension = target.extension,
        categoryId = target.categoryId,
        categoryKey = categoryKey,
        savedAt = System.currentTimeMillis(),
    )

    private fun savedTitleOf(target: Series, rating: Double?, categoryKey: String?) = SavedTitle(
        section = Section.Shows,
        id = target.id,
        title = target.name,
        image = target.cover,
        rating = target.rating ?: rating,
        categoryId = target.categoryId,
        categoryKey = categoryKey,
        savedAt = System.currentTimeMillis(),
    )

    /** Whether [poster] is in Saved; null if it can't be saved. */
    fun posterSaved(poster: Poster): Boolean? =
        savedTitleOf(poster)?.let { title -> savedTitles.any { it.key == title.key } }

    /** Saves [poster] without opening it, or takes it out of Saved. */
    fun toggleSavedPoster(poster: Poster) {
        savedTitleOf(poster)?.let(::toggleSavedTitle)
    }

    private fun toggleSavedTitle(title: SavedTitle) {
        val before = savedTitles
        savedTitles = toggleSaved(before, title)
        prefs.savedTitles = savedTitles
        val removed = savedTitles.size < before.size
        snack = Snack(if (removed) "Removed from Saved" else "Added to Saved", if (removed) "Undo" else null) {
            savedTitles = before
            prefs.savedTitles = before
        }
    }

    fun removeSaved(title: SavedTitle) {
        if (savedTitles.any { it.key == title.key }) toggleSavedTitle(title)
    }

    fun openMovie(target: Movie, categoryKey: String? = null) {
        movie = target
        detailsCategoryKey = categoryKeyFor(Section.Movies, target.categoryId) ?: categoryKey
        open(Screen.MovieDetails)
        loadMovieInfo(target)
    }

    fun openSeries(target: Series, focusEpisode: String? = null, categoryKey: String? = null) {
        series = target
        detailsCategoryKey = categoryKeyFor(Section.Shows, target.categoryId) ?: categoryKey
        open(Screen.SeriesDetails)
        loadSeriesInfo(target, focusEpisode)
    }

    fun retryDetails() {
        when (screen) {
            Screen.MovieDetails -> movie?.let(::loadMovieInfo)
            Screen.SeriesDetails -> series?.let { loadSeriesInfo(it, null) }
            else -> Unit
        }
    }

    private fun loadMovieInfo(target: Movie) {
        val src = source ?: return
        detailsJob?.cancel()
        movieInfo = null
        detailsError = null
        detailsLoading = true
        detailsJob = viewModelScope.launch {
            try {
                movieInfo = vod.movieInfo(src, target.id)
                detailsLoading = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                detailsError = e.friendlyMessage()
                detailsLoading = false
            }
        }
    }

    private fun loadSeriesInfo(target: Series, focusEpisode: String?) {
        val src = source ?: return
        detailsJob?.cancel()
        seriesInfo = null
        season = 0
        detailsError = null
        detailsLoading = true
        detailsJob = viewModelScope.launch {
            try {
                val info = vod.showInfo(src, target.id)
                val focus = focusEpisode ?: lastWatchedEpisode(target.id)?.itemId
                season = info.episodes.entries.firstOrNull { (_, episodes) -> episodes.any { it.id == focus } }?.key
                    ?: info.episodes.keys.firstOrNull() ?: 0
                seriesInfo = info
                detailsLoading = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                detailsError = e.friendlyMessage()
                detailsLoading = false
            }
        }
    }

    fun selectSeason(value: Int) {
        season = value
    }

    fun movieEntry(target: Movie): WatchEntry? = watched[WatchEntry.MOVIE_PREFIX + target.id]

    fun episodeEntry(episode: Episode): WatchEntry? = watched[WatchEntry.EPISODE_PREFIX + episode.id]

    /** The most recently watched, unfinished episode of a show. */
    fun lastWatchedEpisode(seriesId: String): WatchEntry? =
        watched.values.filter { it.isEpisode && it.seriesId == seriesId }.maxByOrNull { it.updatedAt }

    fun removeWatched(entry: WatchEntry) {
        val removed = if (entry.isEpisode && entry.seriesId != null) {
            watched.filterValues { it.seriesId == entry.seriesId }
        } else {
            mapOf(entry.key to entry)
        }
        watched = watched - removed.keys
        prefs.watched = watched
        validateSelection()
        snack = Snack("Removed from Continue watching", "Undo") {
            watched = watched + removed
            prefs.watched = watched
        }
    }

    fun playMovie(target: Movie, fromStart: Boolean = false) {
        val src = source ?: return
        val key = WatchEntry.MOVIE_PREFIX + target.id
        val entry = watched[key]
        val info = movieInfo?.takeIf { movie?.id == target.id }
        val year = movieYear(target, info)
        startVod(
            VodPlayback(
                key = key,
                title = movieTitle(target, year),
                subtitle = listOfNotNull(year, info?.duration).joinToString(" · ").ifEmpty { null },
                image = target.poster,
                stream = Stream(vod.movieUrl(src, target), live = false),
                extension = target.extension,
                categoryKey = categoryKeyFor(Section.Movies, target.categoryId) ?: entry?.categoryKey ?: detailsCategoryKey,
            ),
            startMs = if (fromStart) 0 else entry?.position ?: 0,
        )
    }

    fun playEpisode(show: Series, episode: Episode, fromStart: Boolean = false) {
        val src = source ?: return
        val key = WatchEntry.EPISODE_PREFIX + episode.id
        val entry = watched[key]
        startVod(
            VodPlayback(
                key = key,
                title = show.name,
                subtitle = episodeLabel(show, episode),
                image = show.cover ?: episode.image,
                stream = Stream(vod.episodeUrl(src, episode), live = false),
                extension = episode.extension,
                categoryKey = categoryKeyFor(Section.Shows, show.categoryId) ?: entry?.categoryKey ?: detailsCategoryKey,
                series = show,
                episode = episode,
            ),
            startMs = if (fromStart) 0 else entry?.position ?: 0,
        )
    }

    fun nextEpisode(): Episode? {
        val now = vodNow ?: return null
        val episode = now.episode ?: return null
        val info = seriesInfo?.takeIf { series?.id == now.series?.id } ?: return null
        val all = info.episodes.values.flatten()
        val i = all.indexOfFirst { it.id == episode.id }
        return if (i >= 0) all.getOrNull(i + 1) else null
    }

    fun playNextEpisode() {
        val show = vodNow?.series ?: return
        val next = nextEpisode() ?: return
        playEpisode(show, next, fromStart = true)
    }

    /** Leaves the player; a past programme gives way to the live channel that was on before it. */
    fun closeVod() {
        val catchup = vodNow?.programme != null
        endVod()
        if (catchup) {
            fullscreen = catchupFromFullscreen && current != null
            resumeLive()
        }
    }

    private fun endVod() {
        cancelSleepTimer()
        saveVodProgress()
        catchupJob?.cancel()
        vodTicker?.cancel()
        tv.onEnded = null
        tv.stop()
        vodNow = null
    }

    private fun startVod(playback: VodPlayback, startMs: Long) {
        dropZap()
        saveVodProgress()
        fullscreen = false
        vodNow = playback
        tv.onEnded = ::onVodEnded
        tv.play(playback.stream, userAgent, startMs, nowShowing())
        vodTicker?.cancel()
        vodTicker = viewModelScope.launch {
            while (isActive) {
                delay(SAVE_PROGRESS_MS)
                saveVodProgress()
                followProgramme()
            }
        }
    }

    private fun onVodEnded() {
        val now = vodNow ?: return
        if (now.programme != null) {
            onArchiveEnded(now)
            return
        }
        finishVod(now)
        val show = now.series
        val next = nextEpisode()
        when {
            sleepAfterVideo -> fallAsleep()
            show != null && next != null -> playEpisode(show, next, fromStart = true)
            else -> closeVod()
        }
    }

    private fun saveVodProgress() {
        val now = vodNow?.takeIf { it.programme == null } ?: return
        val duration = tv.durationMs
        val position = tv.positionMs
        if (duration <= 0 || position < MIN_RESUME_MS) return
        if (position >= duration * FINISHED_FRACTION) {
            finishVod(now)
            return
        }
        watched = watched + (
            now.key to WatchEntry(
                key = now.key,
                position = position,
                duration = duration,
                updatedAt = System.currentTimeMillis(),
                title = if (now.episode != null) now.subtitle.orEmpty() else now.title,
                image = now.image,
                extension = now.extension,
                seriesId = now.series?.id,
                seriesName = now.series?.name,
                categoryKey = now.categoryKey,
            )
            )
        prefs.watched = watched
    }

    /** Takes a finished movie or episode out of Continue watching; a show stays there with its next episode. */
    private fun finishVod(now: VodPlayback) {
        var updated = watched - now.key
        val show = now.series
        val next = nextEpisode()
        if (show != null && next != null) {
            val key = WatchEntry.EPISODE_PREFIX + next.id
            val time = System.currentTimeMillis()
            val entry = updated[key]?.copy(updatedAt = time) ?: WatchEntry(
                key = key,
                position = 0,
                duration = 0,
                updatedAt = time,
                title = episodeLabel(show, next),
                image = show.cover ?: next.image,
                extension = next.extension,
                seriesId = show.id,
                seriesName = show.name,
                categoryKey = now.categoryKey,
            )
            updated = updated + (key to entry)
        }
        watched = updated
        prefs.watched = watched
    }

    private fun continueEntries(target: Section): List<WatchEntry> = when (target) {
        Section.Movies -> continueMovies
        Section.Shows -> continueShows
        Section.Live -> emptyList()
    }

    private fun savedOf(target: Section): List<SavedTitle> =
        savedTitles.filter { it.section == target && it.categoryKey?.let(::accessible) ?: true }

    private fun entryAccessible(entry: WatchEntry): Boolean = entry.categoryKey?.let(::accessible) ?: true

    private fun categoryAccessible(target: Section, categoryId: String?): Boolean =
        categoryKeyFor(target, categoryId)?.let(::accessible) ?: true

    private fun categoryKeyFor(target: Section, categoryId: String?): String? =
        categoryId?.let { categoryNames[target]?.get(it) }?.let { groupKey(target, it) }

    private fun itemsKey(selection: GroupSel.Vod) = "${selection.section.key}:${selection.id}"

    private fun moviePoster(m: Movie) = Poster(
        key = WatchEntry.MOVIE_PREFIX + m.id,
        title = m.name,
        image = m.poster,
        rating = m.rating,
        progress = watched[WatchEntry.MOVIE_PREFIX + m.id]?.progress(),
        movie = m,
    )

    private fun seriesPoster(s: Series) = Poster(
        key = "series:${s.id}",
        title = s.name,
        image = s.cover,
        caption = yearOf(s.releaseDate),
        rating = s.rating,
        series = s,
    )

    private fun entryPoster(e: WatchEntry) = Poster(
        key = e.key,
        title = e.seriesName ?: e.title,
        image = e.image,
        caption = if (e.isEpisode) e.title.substringBefore(" · ") else "${((e.duration - e.position) / 60_000).coerceAtLeast(1)} min left",
        progress = e.progress().takeIf { e.position > 0 },
        entry = e,
    )

    private fun savedPoster(s: SavedTitle) = Poster(
        key = "saved:${s.key}",
        title = s.title,
        image = s.image,
        rating = s.rating,
        progress = if (s.section == Section.Movies) watched[WatchEntry.MOVIE_PREFIX + s.id]?.progress() else null,
        saved = s,
    )

    // endregion

    // region Groups, favorites, order and parental lock

    /** Shows [target], which the app reopens in next time if [keep]: not a group passed on the way out of the app. */
    fun selectGroup(target: GroupSel, keep: Boolean = true) {
        if (reordering) return
        if (target == NewChannelList) {
            requestNewList()
            return
        }
        searching = false
        query = ""
        val key = lockKey(target)
        if (key != null && key in blocked && key != openedLockedGroup) {
            requirePin("Enter PIN to open “${groupKeyName(key)}”") { showGroup(target, keep) }
            return
        }
        showGroup(target, keep)
    }

    /** Shows [target] as the remote rests on it in the group menu. A blocked group waits for OK and its PIN. */
    fun previewGroup(target: GroupSel) {
        if (reordering || searching || target == activeSelection || target == NewChannelList) return
        val key = lockKey(target)
        if (key != null && key in blocked && key != openedLockedGroup) return
        showGroup(target)
    }

    private fun showGroup(target: GroupSel, keep: Boolean = true) {
        val key = lockKey(target)
        val locked = key != null && key in blocked
        openedLockedGroup = if (locked) key else null
        when (target) {
            is GroupSel.Vod -> showVodGroup(target.section, target)
            is GroupSel.Continue -> showVodGroup(target.section, target)
            is SavedSel -> showVodGroup(target.section, target)
            else -> {
                selection = target
                recentAtOpen = recent
                scrollRequest = 0
                if (keep && !locked) prefs.lastGroup = encodeSelection(target)
            }
        }
        validateSelection()
    }

    private fun showVodGroup(target: Section, group: GroupSel) {
        vodSelections = vodSelections + (target to group)
        gridScrollRequest = true
        if (target == section) loadVodItems()
    }

    private fun lockKey(target: GroupSel): String? = when (target) {
        is GroupSel.Named -> target.name
        is GroupSel.Vod -> groupKey(target.section, target.name)
        else -> null
    }

    fun hideGroup(key: String) {
        setHidden(listOf(key), hide = true)
        snack = Snack("“${groupKeyName(key)}” hidden", "Undo") { setHidden(listOf(key), hide = false) }
    }

    fun setHidden(keys: Collection<String>, hide: Boolean) {
        hidden = if (hide) hidden + keys else hidden - keys.toSet()
        prefs.hiddenGroups = hidden
        validateSelection()
    }

    fun setHiddenBulk(keys: Collection<String>, hide: Boolean) {
        val before = hidden
        setHidden(keys, hide)
        val changed = if (hide) (hidden - before).size else (before - hidden).size
        if (changed == 0) return
        snack = Snack("${if (hide) "Hid" else "Showing"} $changed groups", "Undo") {
            hidden = before
            prefs.hiddenGroups = before
            validateSelection()
        }
    }

    fun setBlocked(key: String, block: Boolean) {
        val name = groupKeyName(key)
        when {
            block && !prefs.hasPin -> pinRequest = PinRequest("Create a PIN to block groups", create = true) {
                groupsAdminUnlocked = true
                applyBlocked(key, block = true)
            }
            block -> applyBlocked(key, block = true)
            screen == Screen.Groups && groupsAdminUnlocked -> applyBlocked(key, block = false)
            else -> requirePin("Enter PIN to unblock “$name”") {
                if (screen == Screen.Groups) groupsAdminUnlocked = true
                applyBlocked(key, block = false)
            }
        }
    }

    private fun applyBlocked(key: String, block: Boolean) {
        blocked = if (block) blocked + key else blocked - key
        prefs.blockedGroups = blocked
        if (openedLockedGroup == key) openedLockedGroup = null
        if (block && current?.group == key) stopPlayback()
        validateSelection()
        snack = Snack(if (block) "“${groupKeyName(key)}” blocked" else "“${groupKeyName(key)}” unblocked")
    }

    fun toggleFavorite(channel: Channel) {
        val p = playlist
        val existing = favorites.firstOrNull { it.url == channel.url }
            ?: favorites.firstOrNull {
                p?.byUrl?.containsKey(it.url) != true && it.name.equals(channel.name, ignoreCase = true)
            }
        favorites = if (existing != null) favorites - existing else favorites + FavoriteRef(channel.url, channel.name)
        prefs.favorites = favorites
        snack = Snack(if (existing != null) "Removed from favorites" else "Added to favorites")
    }

    fun listSize(name: String): Int = channelsOfList(name).size

    /** Names of the viewer's lists that hold [channel]. */
    fun listsOf(channel: Channel): List<String> = listsHolding(channelLists, channelListKey(channel))

    fun requestNewList(channel: Channel? = null, show: Boolean = channel == null && screen == Screen.Browse) {
        listNameRequest = ListNameRequest(channel, show)
    }

    fun cancelListName() {
        listNameRequest = null
    }

    /** Makes the list [raw] names, or says why it can't. */
    fun submitListName(raw: String): String? {
        val request = listNameRequest ?: return null
        listNameError(channelLists, raw)?.let { return it }
        val name = cleanListName(raw)
        listNameRequest = null
        channelLists = createList(channelLists, name)
        val channel = request.channel
        if (channel != null) channelLists = addToList(channelLists, name, channelListKey(channel))
        prefs.channelLists = channelLists
        if (request.show) {
            if (section != Section.Live) selectSection(Section.Live)
            selectGroup(ChannelListSel(name))
        }
        snack = Snack(if (channel != null) "Added to “$name”" else "“$name” created")
        return null
    }

    fun toggleInList(channel: Channel, name: String) {
        val key = channelListKey(channel)
        val inList = channelLists.firstOrNull { it.name == name }?.channels?.contains(key) ?: return
        channelLists = if (inList) removeFromList(channelLists, name, key) else addToList(channelLists, name, key)
        prefs.channelLists = channelLists
        snack = Snack(if (inList) "Removed from “$name”" else "Added to “$name”")
    }

    /** Moves the list one step, or to an end, in the order every screen shows the lists in. */
    fun moveChannelList(name: String, move: Move) {
        val moved = moveList(channelLists, name, move)
        if (moved == channelLists) return
        channelLists = moved
        prefs.channelLists = moved
    }

    /** Whose icon is being picked, or null when no picker is open. */
    var listIconRequest by mutableStateOf<String?>(null)
        private set

    fun requestListIcon(name: String) {
        if (channelLists.any { it.name == name }) listIconRequest = name
    }

    fun cancelListIcon() {
        listIconRequest = null
    }

    /** Gives the list the icon [icon] of [LIST_ICONS], or the plain one for null. */
    fun chooseListIcon(name: String, icon: String?) {
        listIconRequest = null
        val changed = setListIcon(channelLists, name, icon)
        if (changed == channelLists) return
        channelLists = changed
        prefs.channelLists = changed
    }

    /** Deletes the list, not its channels, which stay in the playlist. */
    fun deleteChannelList(name: String) {
        val before = channelLists
        if (before.none { it.name == name }) return
        channelLists = deleteList(before, name)
        prefs.channelLists = channelLists
        validateSelection()
        snack = Snack("“$name” deleted", "Undo") {
            channelLists = before
            prefs.channelLists = before
        }
    }

    fun chooseVodSort(sort: VodSort) {
        if (sort == vodSort) return
        vodSort = sort
        prefs.vodSort = sort
        gridScrollRequest = true
    }

    fun chooseChannelSort(sort: ChannelSort) {
        if (sort == channelSort) return
        channelSort = sort
        prefs.channelSort = sort
        recentAtOpen = recent
        scrollRequest = 0
        // Zapping from the channel that's on follows the list in its new order.
        current?.let { playing -> if (listChannels.any { it.index == playing.index }) zapList = listChannels }
    }

    fun startReorder() {
        if (!canReorder) return
        reorderItems.clear()
        reorderItems.addAll(listChannels)
        reorderListState.requestScrollToItem(channelListState.firstVisibleItemIndex)
        reordering = true
    }

    fun dragReorderItem(from: Int, to: Int) {
        if (from !in reorderItems.indices || to !in reorderItems.indices) return
        reorderItems.add(to, reorderItems.removeAt(from))
    }

    fun moveReorderItem(index: Int, move: Move) {
        val to = move.target(index, reorderItems.lastIndex)
        if (to == index) return
        reorderListState.holdPositionFor(index)
        dragReorderItem(index, to)
    }

    fun sortReorderItems(byName: Boolean) {
        val sorted = if (byName) sortedByName(reorderItems.toList()) { it.name } else reorderItems.sortedBy { it.number }
        reorderItems.clear()
        reorderItems.addAll(sorted)
        reorderListState.requestScrollToItem(0)
    }

    fun cancelReorder() {
        reordering = false
        reorderItems.clear()
    }

    fun finishReorder() {
        saveOrder(selection, reorderItems.toList())
        channelListState.requestScrollToItem(reorderListState.firstVisibleItemIndex)
        cancelReorder()
        snack = Snack("Order saved")
    }

    /** Where [channel] sits in the list its order is kept for, or null when it can't be moved from this view. */
    fun movePosition(channel: Channel): MovePosition? {
        val (_, list) = orderScope(channel) ?: return null
        return MovePosition(list.indexOfFirst { it.index == channel.index }, list.lastIndex, selection == GroupSel.All)
    }

    fun moveChannel(channel: Channel, move: Move) {
        val (scope, list) = orderScope(channel) ?: return
        val from = list.indexOfFirst { it.index == channel.index }
        val to = move.target(from, list.lastIndex)
        if (to == from) return
        channelListState.holdPositionFor(listChannels.positionOf(channel))
        val undo = saveOrder(scope, list.toMutableList().apply { add(to, removeAt(from)) })
        val end = when (move) {
            Move.Top -> "top"
            Move.Bottom -> "bottom"
            else -> return
        }
        val ofGroup = if (scope != selection) " of ${channel.group}" else ""
        snack = Snack("Moved to $end$ofGroup", "Undo") {
            channelListState.holdPositionFor(listChannels.positionOf(channel))
            undo()
        }
    }

    /** Saves the order a drag left [list] in; in All channels only [channel]'s own group can have changed. */
    fun dropChannel(channel: Channel, list: List<Channel>) {
        val (scope, _) = orderScope(channel) ?: return
        saveOrder(scope, if (scope is GroupSel.Named) list.filter { it.group == scope.name } else list)
    }

    /** All channels is the groups one after another, so there a channel moves within its own group. */
    private fun orderScope(channel: Channel): Pair<GroupSel, List<Channel>>? {
        if (section != Section.Live || searching || reordering || channelSort != ChannelSort.Default) return null
        val scope = when (val s = selection) {
            GroupSel.All -> GroupSel.Named(channel.group)
            GroupSel.Favorites, is GroupSel.Named -> s
            else -> return null
        }
        val list = if (scope is GroupSel.Named) orderedByGroup[scope.name].orEmpty() else favoriteChannels
        return if (list.size > 1 && list.any { it.index == channel.index }) scope to list else null
    }

    /** Saves [ordered] as the order of [scope] and returns what puts the previous order back. */
    private fun saveOrder(scope: GroupSel, ordered: List<Channel>): () -> Unit {
        when (scope) {
            GroupSel.Favorites -> {
                val before = favorites
                val refs = ordered.mapNotNull(::favoriteRefFor).distinct()
                favorites = refs + favorites.filter { it !in refs }
                prefs.favorites = favorites
                return { favorites = before; prefs.favorites = before }
            }
            is GroupSel.Named -> {
                val before = channelOrder
                val keys = ordered.map(::channelKey)
                val original = playlist?.byGroup?.get(scope.name).orEmpty().map(::channelKey)
                channelOrder = if (keys == original) channelOrder - scope.name else channelOrder + (scope.name to keys)
                prefs.channelOrder = channelOrder
                return { channelOrder = before; prefs.channelOrder = before }
            }
            else -> return {}
        }
    }

    private fun favoriteRefFor(channel: Channel): FavoriteRef? =
        favorites.firstOrNull { it.url == channel.url }
            ?: favorites.firstOrNull { it.name.equals(channel.name, ignoreCase = true) }

    private fun savedGroupOrder(section: Section): List<String> =
        if (section == Section.Live) groupOrder else categoryOrder[section.key].orEmpty()

    fun hasGroupOrder(section: Section): Boolean = savedGroupOrder(section).isNotEmpty()

    /** The provider's own order is kept as no order at all, so groups the provider adds later land in place too. */
    private fun saveGroupOrder(section: Section, order: List<String>) {
        val original = if (section == Section.Live) {
            playlist?.groups.orEmpty()
        } else {
            vodCategories[section].orEmpty().map { it.name }.distinct()
        }
        val saved = if (order == original) emptyList() else order
        if (section == Section.Live) {
            groupOrder = saved
            prefs.groupOrder = saved
        } else {
            categoryOrder = if (saved.isEmpty()) categoryOrder - section.key else categoryOrder + (section.key to saved)
            prefs.categoryOrder = categoryOrder
        }
    }

    /** Groups that aren't listed (hidden ones, unless they're shown too as in Manage groups) keep their places. */
    private fun listedGroup(section: Section, includeHidden: Boolean): (String) -> Boolean =
        { includeHidden || groupKey(section, it) !in hidden }

    fun groupPosition(section: Section, name: String, includeHidden: Boolean = false): MovePosition? {
        val listed = groupNames(section).filter(listedGroup(section, includeHidden))
        val index = listed.indexOf(name)
        return if (index >= 0 && listed.size > 1) MovePosition(index, listed.lastIndex, inGroup = false) else null
    }

    fun moveGroup(section: Section, name: String, move: Move, includeHidden: Boolean = false) {
        val before = savedGroupOrder(section)
        val order = moveAmong(groupNames(section), name, move, listedGroup(section, includeHidden)) ?: return
        saveGroupOrder(section, order)
        val place = when (move) {
            Move.Top -> "first"
            Move.Bottom -> "last"
            else -> return
        }
        snack = Snack("“$name” is now $place", "Undo") { saveGroupOrder(section, before) }
    }

    /** Saves the order a drag left the listed groups in. */
    fun dropGroups(section: Section, listed: List<String>, includeHidden: Boolean = false) {
        val order = placeAmong(groupNames(section), listed.distinct(), listedGroup(section, includeHidden)) ?: return
        saveGroupOrder(section, order)
    }

    fun resetGroupOrder(section: Section) {
        val before = savedGroupOrder(section)
        saveGroupOrder(section, emptyList())
        val noun = if (section == Section.Live) "Group" else "Category"
        snack = Snack("$noun order reset", "Undo") { saveGroupOrder(section, before) }
    }

    fun changePin() {
        val choose = {
            pinRequest = PinRequest("Choose a new PIN", create = true) { snack = Snack("PIN saved") }
        }
        if (prefs.hasPin) pinRequest = PinRequest("Enter current PIN", create = false) { choose() } else choose()
    }

    fun submitPin(pin: String): Boolean {
        val request = pinRequest ?: return false
        if (request.create) {
            prefs.setPin(pin)
            hasPin = true
        } else if (!prefs.checkPin(pin)) {
            return false
        }
        pinRequest = null
        request.onSuccess()
        return true
    }

    fun cancelPin() {
        pinRequest = null
    }

    private fun requirePin(title: String, action: () -> Unit) {
        if (prefs.hasPin) pinRequest = PinRequest(title, create = false, onSuccess = action) else action()
    }

    private fun accessible(key: String): Boolean =
        key !in hidden && (key !in blocked || key == openedLockedGroup)

    private fun validateSelection() {
        val p = playlist
        val gone = when (val s = selection) {
            is GroupSel.Named -> p != null && (s.name !in p.byGroup || !accessible(s.name))
            GroupSel.Recent -> p != null && recentChannels.isEmpty()
            is ChannelListSel -> channelLists.none { it.name == s.name }
            else -> false
        }
        if (gone) {
            selection = GroupSel.All
            scrollRequest = 0
        }
        for (target in VOD_SECTIONS) {
            val ok = when (val v = vodSelections[target] ?: continue) {
                is GroupSel.Vod -> accessible(groupKey(target, v.name))
                is GroupSel.Continue -> continueEntries(target).isNotEmpty()
                else -> true
            }
            if (!ok) {
                vodSelections = vodSelections - target
                ensureVodSelection(target)
            }
        }
    }

    // endregion

    // region Backup

    val backupFileName: String get() = "ziptv-backup-${LocalDate.now()}.json"

    fun startBackup() = requirePin("Enter PIN to back up settings") { backupDialog = true }

    fun dismissBackup() {
        backupDialog = false
    }

    fun saveBackup(uri: Uri, includeLogin: Boolean) {
        val text = prefs.backup(includeLogin, BuildConfig.VERSION_NAME)
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            snack = try {
                withContext(Dispatchers.IO) {
                    val out = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: resolver.openOutputStream(uri)
                        ?: throw IOException("The file couldn't be opened")
                    out.bufferedWriter().use { it.write(text) }
                }
                Snack("Backup saved")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Snack("Couldn't save the backup: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun openBackup(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    val input = resolver.openInputStream(uri) ?: throw IOException("The file couldn't be opened")
                    input.use { stream ->
                        val bytes = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val n = stream.read(buffer)
                            if (n < 0) break
                            bytes.write(buffer, 0, n)
                            if (bytes.size() > MAX_BACKUP_BYTES) throw BackupException("This file is too big to be a backup.")
                        }
                        bytes.toString(Charsets.UTF_8.name())
                    }
                }
                pendingRestore = readBackup(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                snack = Snack(e.message.orEmpty())
            } catch (e: Exception) {
                snack = Snack("Couldn't read the file: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun dismissRestore() {
        pendingRestore = null
    }

    fun confirmRestore() {
        val backup = pendingRestore ?: return
        pendingRestore = null
        requirePin("Enter PIN to restore a backup") { viewModelScope.launch { restore(backup) } }
    }

    private suspend fun restore(backup: Backup) {
        val before = source
        prefs.restore(backup)
        val newPlaylist = prefs.source != before
        if (newPlaylist) {
            playlists.clearCache()
            prefs.playlistUpdatedAt = 0
            prefs.guideUpdatedAt = 0
            prefs.playlistChanges = null
        }
        source = prefs.source
        hidden = prefs.hiddenGroups
        blocked = prefs.blockedGroups
        favorites = prefs.favorites
        channelLists = prefs.channelLists
        savedTitles = prefs.savedTitles
        recent = prefs.recent
        recentBeforeLast = emptyList()
        recentSince = 0L
        recentAtOpen = recent
        hasPin = prefs.hasPin
        playlistChanges = prefs.playlistChanges
        playlistUpdatedAt = prefs.playlistUpdatedAt
        guideUpdatedAt = prefs.guideUpdatedAt
        autoRefresh = prefs.autoRefresh
        autoRefreshGuide = prefs.autoRefreshGuide
        shortNames = prefs.shortNames
        autoPip = prefs.autoPip
        backgroundAudio = prefs.backgroundAudio
        audioPassthrough = prefs.audioPassthrough
        tv.setPassthrough(audioPassthrough)
        growLiveBuffer = prefs.growLiveBuffer
        tv.setLiveBufferGrowth(growLiveBuffer)
        resumeLast = prefs.resumeLast
        matchFrameRate = prefs.matchFrameRate
        matchFrameRateLive = prefs.matchFrameRateLive
        groupOrder = prefs.groupOrder
        categoryOrder = prefs.categoryOrder
        channelOrder = prefs.channelOrder
        channelSort = prefs.channelSort
        vodSort = prefs.vodSort
        watched = prefs.watched
        selection = decodeSelection(prefs.lastGroup)
        scrollRequest = 0
        openedLockedGroup = null
        groupsAdminUnlocked = false
        tv.setTrackPreferences(prefs.audioLanguage, prefs.subtitleLanguage, prefs.subtitlesOff)
        var blockedNow = 0
        if (newPlaylist) {
            stopPlayback()
            previous = null
            account = null
            playlist = null
            guideKeys = emptyMap()
            guideIcons = emptyMap()
            guideLinked = false
            nowPlaying = emptyMap()
            resetVod()
            backStack.clear()
            screen = if (source == null) Screen.Setup else Screen.Browse
            viewModelScope.launch { startup() }
        } else {
            blockedNow += playlist?.let { blockAdult(it.groups) } ?: 0
            vodCategories.forEach { (s, categories) -> blockedNow += blockAdult(categories.map { groupKey(s, it.name) }) }
            validateSelection()
        }
        snack = adultSnack(blockedNow, lead = "Backup restored")
    }

    // endregion

    // region App updates

    fun selectAppUpdate() {
        when (val update = appUpdate) {
            AppUpdate.Unchecked, AppUpdate.Latest -> checkForUpdate()
            is AppUpdate.Available -> updateOffer = update.release
            is AppUpdate.Downloaded -> openInstaller(update.apk)
            AppUpdate.Checking, is AppUpdate.Downloading -> Unit
        }
    }

    private fun checkForUpdate() {
        appUpdate = AppUpdate.Checking
        viewModelScope.launch {
            appUpdate = try {
                val release = withContext(Dispatchers.IO) { updates.latest() }
                if (release != null && isNewerVersion(release.version, BuildConfig.VERSION_NAME)) {
                    updateOffer = release
                    AppUpdate.Available(release)
                } else {
                    AppUpdate.Latest
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snack = Snack("Couldn't check for updates: ${e.friendlyMessage()}")
                AppUpdate.Unchecked
            }
        }
    }

    /** Android lets this app install updates; until then the installer asks the viewer to allow it first. */
    val canInstallUpdates: Boolean
        get() = getApplication<Application>().packageManager.canRequestPackageInstalls()

    fun dismissUpdateOffer() {
        updateOffer = null
    }

    fun installUpdate() {
        val release = updateOffer ?: return
        updateOffer = null
        appUpdate = AppUpdate.Downloading(release, null)
        viewModelScope.launch {
            appUpdate = try {
                val apk = withContext(Dispatchers.IO) {
                    updatesDir.deleteRecursively()
                    updatesDir.mkdirs()
                    File(updatesDir, "ziptv-${release.version}.apk").also { file ->
                        updates.download(release, file) { percent -> appUpdate = AppUpdate.Downloading(release, percent) }
                    }
                }
                openInstaller(apk)
                AppUpdate.Downloaded(release, apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snack = Snack("Couldn't download the update: ${e.friendlyMessage()}")
                AppUpdate.Available(release)
            }
        }
    }

    private fun openInstaller(apk: File) {
        val app = getApplication<Application>()
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(FileProvider.getUriForFile(app, "${app.packageName}.updates", apk), APK_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            snack = Snack("This device has no installer to open the update with.")
        }
    }

    // endregion

    // region Live playback

    fun isPlaying(channel: Channel) = current?.index == channel.index

    fun onChannelClick(channel: Channel, list: List<Channel>) {
        if (reordering) return
        if (isPlaying(channel) && tv.error == null && tv.streamUrl == channel.url) {
            enterFullscreen()
            return
        }
        play(channel, list)
    }

    /** Watches [channel] live in fullscreen, as from the TV guide. */
    fun watchLive(channel: Channel) {
        if (reordering) return
        if (isPlaying(channel) && tv.error == null && tv.streamUrl == channel.url) {
            enterFullscreen()
            return
        }
        play(channel, listFor(channel))
        fullscreen = true
    }

    fun zap(step: Int) {
        val from = zapBurst.pending ?: current ?: return
        val list = zapList.ifEmpty { listChannels }
        if (list.isEmpty()) return
        val i = list.positionOf(from)
        val next = if (i < 0) list.first() else list[Math.floorMod(i + step, list.size)]
        if (zapBurst.press(next, SystemClock.elapsedRealtime())) {
            tune(next, list)
            return
        }
        zapJob?.cancel()
        zapJob = viewModelScope.launch {
            delay(ZAP_SETTLE_MS)
            zapBurst.settle()?.let { tune(it, list) }
        }
    }

    /** The live channel fills the screen, playing: paused or failed, it starts again from now. */
    fun enterFullscreen() {
        if (current == null || section != Section.Live) return
        if (tv.stalled) tv.resume()
        fullscreen = true
    }

    fun exitFullscreen() {
        zapBurst.pending?.let { play(it, zapList) }
        fullscreen = false
        current?.let(::scrollTo)
    }

    /** Scrolls the channel list to [channel], where it's in the list, for the remote to start on it there. */
    private fun scrollTo(channel: Channel) {
        val index = listChannels.positionOf(channel)
        if (index >= 0) scrollRequest = index
    }

    private fun List<Channel>.positionOf(channel: Channel): Int =
        indexOfFirst { it.index == channel.index }.takeIf { it >= 0 }
            ?: indexOfFirst { it.url == channel.url }

    fun retryPlayback() = tv.resume()

    fun onAppStart() {
        tv.onScreen = true
        val fromBackground = playingInBackground
        if (fromBackground) {
            playingInBackground = false
            tv.setVideoEnabled(true)
        }
        val vod = vodNow
        when {
            fromBackground && tv.loaded && (vod != null || tv.player.playWhenReady) -> Unit
            vod?.programme != null -> resumeArchive(vod)
            vod != null -> tv.resume(playWhenReady = false)
            liveInPlayer -> resumeLive()
        }
        val due = SystemClock.elapsedRealtime() - lastPlaylistCheck >= REOPEN_REFRESH_MS
        if (!starting && playlist != null && due) {
            when {
                autoRefresh && System.currentTimeMillis() - playlistUpdatedAt !in 0 until REOPEN_REFRESH_MS -> refreshChannels()
                autoRefreshGuide -> viewModelScope.launch { updateGuideIfStale() }
            }
        }
    }

    fun onAppStop(screenOff: Boolean) {
        dropZap()
        // Closing the floating window also stops the app, and should stop the sound with it.
        playingInBackground = backgroundAudio && (!inPip || screenOff) && videoPlaying
        tv.onScreen = false
        saveVodProgress()
        if (playingInBackground) {
            tv.setVideoEnabled(false)
        } else if (!tv.casting) {
            cancelSleepTimer()
            if (vodNow?.programme != null) archiveStoppedAt = vodPositionMs()
            tv.stop()
        }
        groupsAdminUnlocked = false
        if (openedLockedGroup != null) {
            openedLockedGroup = null
            validateSelection()
        }
        val playing = current
        if (playing != null && playing.group in blocked) stopPlayback()
        if (vodNow?.categoryKey?.let { it in blocked } == true) endVod()
        val detailsLocked = detailsCategoryKey?.let { it in blocked } == true
        if (detailsLocked && (screen == Screen.MovieDetails || screen == Screen.SeriesDetails)) {
            backStack.clear()
            screen = Screen.Browse
        }
    }

    private fun play(channel: Channel, list: List<Channel>) {
        dropZap()
        tune(channel, list)
    }

    private fun tune(channel: Channel, list: List<Channel>) {
        val leaving = current
        if (leaving != null && leaving.index != channel.index) previous = leaving
        current = channel
        zapList = list
        // Until its own guide loads, the last channel's would show.
        if (leaving?.index != channel.index) currentGuide = emptyList()
        tv.play(channel.stream(), userAgent, metadata = nowShowing())
        loadCurrentGuide()
        rememberRecent(channel, leaving)
    }

    private fun dropZap() {
        zapJob?.cancel()
        zapBurst.drop()
    }

    /** The previous channel, unless its group has been locked again since. */
    val previousChannel: Channel?
        get() = previous?.takeIf { it.group !in blocked || it.group == openedLockedGroup }

    fun playPrevious() {
        val target = previousChannel ?: return
        play(target, listFor(target))
    }

    /** Zapping after jumping to [channel] goes on through the list it was in, or else through its group. */
    private fun listFor(channel: Channel): List<Channel> =
        zapList.takeIf { list -> list.any { it.index == channel.index } }
            ?: listChannels.takeIf { list -> list.any { it.index == channel.index } }
            ?: sortedAsChosen(orderedByGroup[channel.group].orEmpty())

    private fun resumeLastChannel() {
        if (!resumeLast || current != null || vodNow != null || screen != Screen.Browse || section != Section.Live) return
        val last = recentChannels.firstOrNull() ?: return
        play(last, listFor(last))
        scrollTo(last)
    }

    /** Puts [channel] first in Recent; a channel that was only zapped past leaves Recent as it was before. */
    private fun rememberRecent(channel: Channel, leaving: Channel?) {
        val now = SystemClock.elapsedRealtime()
        val zappedPast = leaving != null && now - recentSince < BRIEF_WATCH_MS
        val base = if (zappedPast) recentBeforeLast else recent
        recentBeforeLast = base
        recent = (listOf(FavoriteRef(channel.url, channel.name)) + base.filterNot { it.pointsTo(channel) }).take(MAX_RECENT)
        recentSince = now
        prefs.recent = recent
    }

    fun removeRecent(channel: Channel) {
        recent = recent.filterNot { it.pointsTo(channel) }
        recentBeforeLast = recentBeforeLast.filterNot { it.pointsTo(channel) }
        prefs.recent = recent
        validateSelection()
    }

    private fun FavoriteRef.pointsTo(channel: Channel): Boolean =
        url == channel.url || (playlist?.byUrl?.containsKey(url) != true && name.equals(channel.name, ignoreCase = true))

    fun chooseAudio(choice: TrackChoice) {
        tv.selectAudio(choice)
        choice.language?.let { prefs.audioLanguage = it }
    }

    fun chooseSubtitles(choice: TrackChoice?) {
        tv.selectSubtitles(choice)
        prefs.subtitlesOff = choice == null
        choice?.language?.let { prefs.subtitleLanguage = it }
    }

    /** Something is on the video surface, or about to be. */
    val hasVideo: Boolean
        get() = vodNow != null || liveInPlayer

    /** Back where the live channel shows; one that played on meanwhile stays as it is. */
    private fun returnToLive() {
        val playing = current ?: return
        val allowed = playing.group !in blocked || playing.group == openedLockedGroup
        if (!allowed || !tv.holds(playing.url)) resumeLive()
    }

    private fun resumeLive() {
        val playing = current ?: return
        if (playing.group in blocked && playing.group != openedLockedGroup) {
            stopPlayback()
            return
        }
        if (tv.streamUrl == playing.url) tv.resume() else tv.play(playing.stream(), userAgent, metadata = nowShowing())
    }

    fun stopPlayback() {
        dropZap()
        cancelSleepTimer()
        tv.clear()
        guideJob?.cancel()
        current = null
        fullscreen = false
        currentGuide = emptyList()
        pinnedFrameRate = null
    }

    private val userAgent: String get() = source?.effectiveUserAgent ?: DEFAULT_USER_AGENT

    private fun Channel.stream() =
        Stream(url, userAgent, referrer, live = true, number = number, channelKey = "$group/${channelKey(this)}")

    // endregion

    // region Media notification, lock screen and headphones

    /** The movie or episode, or else the channel and what's on it. */
    private fun nowShowing(): MediaMetadata {
        val vod = vodNow
        val channel = current
        val showing = MediaMetadata.Builder()
        when {
            vod != null -> showing.setTitle(vod.title).setArtist(vod.subtitle).setArtworkUri(vod.image?.let(Uri::parse))
            channel != null -> showing.setTitle(nameOf(channel))
                .setArtist(currentGuide.firstOrNull { it.start <= clock && it.stop > clock }?.title)
                .setArtworkUri(channel.logo?.let(Uri::parse))
        }
        return showing.build()
    }

    /** Live TV rejoins the broadcast rather than playing on from where it was paused. */
    private fun playFromRemote() {
        when {
            vodNow != null -> tv.play()
            liveInPlayer && !(tv.loaded && tv.player.playWhenReady) -> resumeLive()
        }
    }

    /** Next and previous change channel on live TV, and skip in movies, episodes and recordings. */
    private fun skipFromRemote(forward: Boolean) {
        when {
            vodNow != null -> seekVodBy(if (forward) vodSkipMs() else -vodSkipMs())
            liveInPlayer -> zap(if (forward) 1 else -1)
        }
    }

    // endregion

    // region Catch-up

    /** Where the last archive stream that ended had got to, so one that keeps dropping isn't reopened forever. */
    private var archiveReached = Long.MIN_VALUE
    private var archiveStoppedAt: Long? = null

    /** [programme] has started and is still in [channel]'s archive. */
    fun canCatchUp(channel: Channel, programme: Programme): Boolean =
        channel.archiveHolds(programme.start, System.currentTimeMillis())

    /** Plays [programme] from [channel]'s archive, [fromMs] into it. */
    fun playCatchup(channel: Channel, programme: Programme, fromMs: Long = 0) {
        archiveReached = Long.MIN_VALUE
        openArchive(channel, programme, fromMs)
    }

    private fun openArchive(channel: Channel, programme: Programme, fromMs: Long) {
        if (vodNow?.programme == null) catchupFromFullscreen = fullscreen
        archiveStoppedAt = null
        catchupJob?.cancel()
        catchupJob = viewModelScope.launch {
            val zone = serverZoneFor(channel)
            val wanted = programme.start + fromMs.coerceAtLeast(0)
            val begin = if (needsServerZone(channel)) wanted - Math.floorMod(wanted, MINUTE_MS) else wanted
            val url = catchupUrl(channel, begin, programme.stop, System.currentTimeMillis(), zone)
            if (url == null) {
                snack = Snack("${nameOf(channel)} can't be watched back")
                return@launch
            }
            startVod(
                VodPlayback(
                    key = catchupKey(channel, programme),
                    title = programme.title,
                    subtitle = "${nameOf(channel)} · ${programmeTime(programme)}",
                    image = channel.logo,
                    stream = Stream(url, channel.userAgent, channel.referrer, live = false),
                    extension = "ts",
                    categoryKey = channel.group,
                    channel = channel,
                    programme = programme,
                    offsetMs = begin - programme.start,
                ),
                // A start position in a stream that can't seek makes the player connect twice, which servers
                // allowing one connection may refuse.
                startMs = if (tv.seekable) wanted - begin else 0,
            )
        }
    }

    private fun catchupKey(channel: Channel, programme: Programme) = "catchup:${channel.url}@${programme.start}"

    private fun programmeTime(p: Programme): String {
        val time = DateFormat.getTimeFormat(getApplication())
        return "${dayName(p.start)} ${time.format(Date(p.start))}–${time.format(Date(p.stop))}"
    }

    /** Xtream servers read archive times in their own zone; M3U lists from one don't say which, so the server is asked. */
    private suspend fun serverZoneFor(channel: Channel): ZoneId {
        if (!needsServerZone(channel)) return ZoneOffset.UTC
        playlist?.serverTimeZone?.let(::zoneOf)?.let { return it }
        serverZone?.let { return it }
        val src = source ?: return ZoneOffset.UTC
        val login = xtreamLogin(channel.url) ?: return ZoneOffset.UTC
        val reported = try {
            vod.timeZone(src.copy(type = SourceType.XTREAM, url = login.server, username = login.username, password = login.password))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }?.let(::zoneOf)
        if (reported != null) serverZone = reported
        return reported ?: ZoneOffset.UTC
    }

    private fun zoneOf(id: String): ZoneId? = runCatching { ZoneId.of(id.trim()) }.getOrNull()

    /** Leaves the archive for what the channel is showing now. */
    fun goLive() {
        val channel = vodNow?.channel ?: return
        endVod()
        play(channel, listFor(channel))
        fullscreen = true
    }

    /** Where the player is in the movie, episode or programme. */
    fun vodPositionMs(): Long {
        val now = vodNow ?: return 0
        return if (now.programme != null) (now.offsetMs + tv.positionMs).coerceAtLeast(0) else tv.positionMs
    }

    fun vodDurationMs(): Long = vodNow?.programme?.let { it.stop - it.start } ?: tv.durationMs

    /** How far the skip buttons jump; archive streams that can't seek are reopened instead, a minute at a time. */
    fun vodSkipMs(): Long = if (vodNow?.programme != null && !tv.seekable) MINUTE_MS else SKIP_MS

    fun seekVodTo(positionMs: Long) {
        val now = vodNow ?: return
        val programme = now.programme
        val channel = now.channel
        if (programme == null || channel == null) {
            tv.seekTo(positionMs)
            return
        }
        val latest = minOf(programme.stop, System.currentTimeMillis() - LIVE_EDGE_MS) - programme.start
        val target = positionMs.coerceIn(0, latest.coerceAtLeast(0))
        val inStream = target - now.offsetMs
        if (tv.seekable && inStream in 0..tv.durationMs) tv.seekTo(inStream) else playCatchup(channel, programme, target)
    }

    fun seekVodBy(deltaMs: Long) = seekVodTo(vodPositionMs() + deltaMs)

    /** An archive stream that runs on past the programme's end carries on into the next one, and the title follows. */
    private suspend fun followProgramme() {
        val now = vodNow ?: return
        val programme = now.programme ?: return
        val channel = now.channel ?: return
        if (vodPositionMs() < programme.stop - programme.start) return
        if (sleepAfterVideo) {
            fallAsleep()
            return
        }
        val next = programmeAt(channel, programme.stop) ?: return
        if (vodNow !== now || next.start <= programme.start) return
        vodNow = now.copy(
            key = catchupKey(channel, next),
            title = next.title,
            subtitle = "${nameOf(channel)} · ${programmeTime(next)}",
            programme = next,
            offsetMs = now.offsetMs - (next.start - programme.start),
        )
    }

    /** The programme on [channel] at [time], or else the next one after it. */
    private suspend fun programmeAt(channel: Channel, time: Long): Programme? {
        val key = guideKeys[channel.index] ?: return null
        return withContext(Dispatchers.IO) {
            runCatching { guide.programmes(key, time, time + DAY_MS) }.getOrDefault(emptyList())
        }.firstOrNull { it.stop > time }
    }

    /** The archive stream ended: carry on from there, or go live once it has caught up with the broadcast. */
    private fun onArchiveEnded(now: VodPlayback) {
        val channel = now.channel ?: return closeVod()
        val programme = now.programme ?: return closeVod()
        if (sleepAfterVideo) return fallAsleep()
        val reached = programme.start + now.offsetMs + tv.positionMs
        val time = System.currentTimeMillis()
        if (reached >= time - LIVE_EDGE_MS) return goLive()
        if (reached < archiveReached + MIN_ARCHIVE_PROGRESS_MS) {
            closeVod()
            snack = Snack("The recording stopped playing")
            return
        }
        archiveReached = reached
        catchupJob?.cancel()
        catchupJob = viewModelScope.launch {
            val next = programmeAt(channel, reached)
            if (next != null && channel.archiveHolds(next.start, System.currentTimeMillis())) {
                openArchive(channel, next, (reached - next.start).coerceAtLeast(0))
            } else {
                closeVod()
            }
        }
    }

    /** Archive streams that can't seek start over when reopened, so they're reopened where they were left. */
    private fun resumeArchive(now: VodPlayback) {
        val stoppedAt = archiveStoppedAt
        val channel = now.channel
        val programme = now.programme
        if (stoppedAt == null || channel == null || programme == null || tv.seekable) {
            tv.resume(playWhenReady = false)
        } else {
            openArchive(channel, programme, stoppedAt)
        }
    }

    // endregion

    // region Sleep timer

    fun sleepIn(minutes: Int) {
        sleepAfterVideo = false
        startSleepClock(System.currentTimeMillis() + minutes * 60_000L)
    }

    /** When the programme on the live channel ends, if the guide knows. */
    val programmeEnd: Long?
        get() = currentGuide.firstOrNull { it.start <= clock && it.stop > clock }?.stop

    /** Stops when the movie or episode ends, or when the programme on the live channel does. */
    fun sleepAtEnd() {
        if (vodNow != null) {
            cancelSleepTimer()
            sleepAfterVideo = true
        } else {
            val end = programmeEnd ?: return
            sleepAfterVideo = false
            startSleepClock(end)
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        sleepAt = null
        sleepAfterVideo = false
    }

    private fun startSleepClock(at: Long) {
        sleepJob?.cancel()
        sleepAt = at
        sleepJob = viewModelScope.launch {
            val warnIn = at - SLEEP_WARNING_MS - System.currentTimeMillis()
            if (warnIn > 0) {
                delay(warnIn)
                snack = Snack("Playback stops in 1 minute", "Add 15 min") {
                    sleepAt?.let { startSleepClock(it + 15 * 60_000L) }
                }
            }
            delay(at - System.currentTimeMillis())
            sleepJob = null
            fallAsleep()
        }
    }

    private fun fallAsleep() {
        when {
            vodNow?.programme != null -> {
                endVod()
                stopPlayback()
            }
            vodNow != null -> closeVod()
            else -> stopPlayback()
        }
        cancelSleepTimer()
        snack = Snack("Sleep timer stopped playback")
    }

    // endregion

    fun snackShown(shown: Snack) {
        if (snack === shown) snack = null
    }

    fun showMessage(text: String) {
        snack = Snack(text)
    }

    override fun onCleared() {
        saveVodProgress()
        PlaybackService.player = null
        tv.release()
    }

    private fun decodeSelection(value: String?): GroupSel = when {
        value == "favorites" -> GroupSel.Favorites
        value == "recent" -> GroupSel.Recent
        value != null && value.startsWith("group:") -> GroupSel.Named(value.removePrefix("group:"))
        value != null && value.startsWith("list:") -> ChannelListSel(value.removePrefix("list:"))
            .takeIf { s -> prefs.channelLists.any { it.name == s.name } } ?: GroupSel.All
        else -> GroupSel.All
    }

    private fun encodeSelection(selection: GroupSel): String = when (selection) {
        GroupSel.Favorites -> "favorites"
        GroupSel.Recent -> "recent"
        is GroupSel.Named -> "group:${selection.name}"
        is ChannelListSel -> "list:${selection.name}"
        else -> "all"
    }

    private companion object {
        const val REOPEN_REFRESH_MS = 15 * 60_000L
        const val GUIDE_MAX_AGE = 12 * 3_600_000L
        const val TICK_MS = 30_000L
        const val SAVE_PROGRESS_MS = 10_000L
        const val MIN_RESUME_MS = 30_000L
        const val FINISHED_FRACTION = 0.95
        const val MAX_RECENT = 20
        const val BRIEF_WATCH_MS = 10_000L
        const val ZAP_SETTLE_MS = 400L
        const val SLEEP_WARNING_MS = 60_000L
        const val MAX_BACKUP_BYTES = 5_000_000
        const val APK_TYPE = "application/vnd.android.package-archive"
        const val CACHE_FORMAT = 2
        const val GUIDE_FORMAT = 2
        const val MINUTE_MS = 60_000L
        const val SKIP_MS = 10_000L
        /** Archives can't reach the last moments of the broadcast; this close to it, live takes over. */
        const val LIVE_EDGE_MS = 60_000L
        /** An archive that keeps dropping and is reopened on the minute still moves on; one that moves less is stuck. */
        const val MIN_ARCHIVE_PROGRESS_MS = 10_000L
        const val PROGRAMME_CACHE_SIZE = 300
        const val MAX_GUIDE_DAYS_BACK = 7
        val VOD_SECTIONS = listOf(Section.Movies, Section.Shows)
    }
}

/** Order key for a channel inside its group; names survive server and password changes, URLs don't. */
private fun channelKey(channel: Channel): String = channel.name.trim().lowercase()
private val episodeCode = Regex("""^[\s\-–|:.]*S\d+\s*E\d+[\s\-–|:.]*""", RegexOption.IGNORE_CASE)

/** Episode title without the show name and "S01E02" prefix most providers put in front of it. */
fun episodeTitle(show: Series, episode: Episode): String {
    var title = episode.title.trim()
    if (title.startsWith(show.name, ignoreCase = true)) title = title.substring(show.name.length)
    title = title.replace(episodeCode, "").trim(' ', '-', '–', '|', ':', '.')
    return title.ifEmpty { "Episode ${episode.number}" }
}

fun episodeLabel(show: Series, episode: Episode): String =
    "S${episode.season} E${episode.number} · ${episodeTitle(show, episode)}"

private val yearPattern = Regex("""(?<!\d)(?:19|20)\d{2}(?!\d)""")
private val trailingYear = Regex("""\s*\(((?:19|20)\d{2})\)\s*$""")

/** Year from the date formats providers send ("1997-06-15", "15/06/1997", "June 15, 1997"). */
fun yearOf(date: String?): String? = date?.let { yearPattern.find(it)?.value }

/** Release year from the details, or from the "(1997)" most providers append to movie names. */
fun movieYear(movie: Movie, info: MovieInfo?): String? =
    yearOf(info?.releaseDate) ?: trailingYear.find(movie.name)?.groupValues?.get(1)

/** Movie name without its trailing "(1997)" when that year is already shown beside it. */
fun movieTitle(movie: Movie, year: String?): String {
    val match = trailingYear.find(movie.name)?.takeIf { it.groupValues[1] == year } ?: return movie.name
    return movie.name.removeRange(match.range).ifBlank { movie.name }
}
