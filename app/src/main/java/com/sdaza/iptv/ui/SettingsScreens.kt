package com.sdaza.iptv.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sdaza.iptv.BuildConfig
import com.sdaza.iptv.data.AccountInfo
import com.sdaza.iptv.data.Move
import com.sdaza.iptv.data.Section
import com.sdaza.iptv.data.SourceType
import com.sdaza.iptv.data.groupKey
import com.sdaza.iptv.ui.theme.Palette
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(vm: MainViewModel) {
    BackHandler { vm.back() }
    val source = vm.source
    val playlist = vm.playlist
    val hiddenCount = playlist?.groups?.count { it in vm.hidden } ?: vm.hidden.size
    val blockedCount = playlist?.groups?.count { it in vm.blocked } ?: vm.blocked.size
    var includeLogin by rememberSaveable { mutableStateOf(false) }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.saveBackup(uri, includeLogin)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.openBackup(uri)
    }
    LaunchedEffect(source) { vm.loadAccount() }
    val tv = isTelevision()

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            SimpleTopBar("Settings", onBack = { vm.back() })
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                SectionLabel("Playlist")
                SettingRow(
                    icon = Icons.Outlined.LiveTv,
                    title = source?.name.orEmpty().ifBlank { "Playlist" },
                    subtitle = if (source == null) {
                        "Not configured"
                    } else {
                        when (source.type) {
                            SourceType.XTREAM -> "Xtream Codes · ${source.host}"
                            SourceType.M3U -> "M3U · ${source.host}"
                        }
                    },
                    onClick = { vm.open(Screen.Setup) },
                )
                if (source?.type == SourceType.XTREAM) {
                    val account = vm.account
                    SettingRow(
                        icon = Icons.Outlined.AccountCircle,
                        title = "Subscription",
                        subtitle = when {
                            account != null -> subscriptionText(account, System.currentTimeMillis())
                            vm.accountLoading -> "Checking…"
                            else -> "Couldn't check · ${if (tv) "select" else "tap"} to try again"
                        },
                        busy = vm.accountLoading,
                        onClick = vm::loadAccount,
                    )
                }
                SettingRow(
                    icon = Icons.Outlined.Refresh,
                    title = "Refresh channels",
                    subtitle = buildString {
                        append("Updated ${ago(vm.playlistUpdatedAt)}")
                        if (playlist != null) append(" · ${plural(playlist.channels.size, "channel")}")
                    },
                    busy = vm.loadingPlaylist,
                    onClick = vm::refreshPlaylist,
                )
                SettingRow(
                    icon = Icons.Outlined.NewReleases,
                    title = "What changed",
                    subtitle = vm.playlistChanges?.let { changes ->
                        "${ago(changes.at)} · " +
                            (changesSummary(changes, vm.hidden, vm.blocked) ?: "nothing in your groups")
                    } ?: "Nothing yet: the next update that adds or removes channels shows here",
                    onClick = { vm.open(Screen.Changes) },
                )
                SettingRow(
                    icon = Icons.Outlined.Autorenew,
                    title = "Auto-refresh channels",
                    subtitle = when {
                        vm.autoRefresh -> "On opening, unless updated in the last 15 minutes"
                        tv -> "Only when you choose Refresh channels"
                        else -> "Pull down the channel list to refresh"
                    },
                    onClick = vm::toggleAutoRefresh,
                    trailing = { Switch(checked = vm.autoRefresh, onCheckedChange = { vm.toggleAutoRefresh() }) },
                )
                SettingRow(
                    icon = Icons.Outlined.DateRange,
                    title = "Refresh TV guide",
                    subtitle = if (source != null && playlist != null && source.guideUrls(playlist.epgUrl).isEmpty()) {
                        "No EPG URL configured"
                    } else {
                        "Updated ${ago(vm.guideUpdatedAt)}"
                    },
                    busy = vm.loadingGuide,
                    onClick = vm::refreshGuide,
                )
                SettingRow(
                    icon = Icons.Outlined.Autorenew,
                    title = "Auto-refresh TV guide",
                    subtitle = if (vm.autoRefreshGuide) {
                        "When you open the app and the guide is over 12 hours old"
                    } else {
                        "Only when you choose Refresh TV guide: opens faster"
                    },
                    onClick = vm::toggleAutoRefreshGuide,
                    trailing = { Switch(checked = vm.autoRefreshGuide, onCheckedChange = { vm.toggleAutoRefreshGuide() }) },
                )
                SettingRow(
                    icon = Icons.Outlined.LiveTv,
                    title = "Shorter channel names",
                    subtitle = if (vm.shortNames) {
                        "Leaves out the tag a group's channels all start with: “UK: News 3” shows as “News 3”"
                    } else {
                        "Names show as the provider wrote them"
                    },
                    onClick = vm::toggleShortNames,
                    trailing = { Switch(checked = vm.shortNames, onCheckedChange = { vm.toggleShortNames() }) },
                )

                SectionLabel("Playback")
                SettingRow(
                    icon = Icons.Outlined.PlayCircleOutline,
                    title = "Play last channel on start",
                    subtitle = if (vm.resumeLast) {
                        "Opening the app plays the channel you watched last"
                    } else {
                        "Nothing plays until you pick a channel"
                    },
                    onClick = vm::toggleResumeLast,
                    trailing = { Switch(checked = vm.resumeLast, onCheckedChange = { vm.toggleResumeLast() }) },
                )
                if (tv) {
                    SettingRow(
                        icon = Icons.Outlined.SlowMotionVideo,
                        title = "Match frame rate",
                        subtitle = if (vm.matchFrameRate) {
                            "Smoother motion: the TV switches to each video's frame rate, going dark for a moment as it does"
                        } else {
                            "The TV stays at its own refresh rate"
                        },
                        onClick = vm::toggleMatchFrameRate,
                        trailing = { Switch(checked = vm.matchFrameRate, onCheckedChange = { vm.toggleMatchFrameRate() }) },
                    )
                    if (vm.matchFrameRate) {
                        SettingRow(
                            icon = Icons.Outlined.LiveTv,
                            title = "Live channels too",
                            subtitle = if (vm.matchFrameRateLive) {
                                "In full screen, a channel with another frame rate turns the TV dark for a moment"
                            } else {
                                "Only movies and episodes switch it; channels, and programmes watched back, change without going dark unless you choose the Hz button in the player"
                            },
                            onClick = vm::toggleMatchFrameRateLive,
                            trailing = {
                                Switch(checked = vm.matchFrameRateLive, onCheckedChange = { vm.toggleMatchFrameRateLive() })
                            },
                        )
                    }
                }
                val pipSupported = LocalPip.current != null
                SettingRow(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    title = "Float video when leaving the app",
                    subtitle = when {
                        !pipSupported -> "This device doesn't support picture-in-picture"
                        vm.autoPip -> "Keeps playing in a small window when you go to the home screen"
                        vm.backgroundAudio -> "Only the sound keeps playing when you leave the app"
                        else -> "Playback stops when you leave the app"
                    },
                    onClick = vm::toggleAutoPip.takeIf { pipSupported },
                    trailing = if (pipSupported) {
                        { Switch(checked = vm.autoPip, onCheckedChange = { vm.toggleAutoPip() }) }
                    } else {
                        null
                    },
                )
                SettingRow(
                    icon = Icons.Outlined.Headphones,
                    title = "Background audio",
                    subtitle = if (vm.backgroundAudio) {
                        "The sound keeps playing with the screen off or in other apps"
                    } else {
                        "Playback stops when the screen turns off"
                    },
                    onClick = vm::toggleBackgroundAudio,
                    trailing = { Switch(checked = vm.backgroundAudio, onCheckedChange = { vm.toggleBackgroundAudio() }) },
                )
                SettingRow(
                    icon = Icons.Outlined.SurroundSound,
                    title = "Audio passthrough",
                    subtitle = "Sends Dolby and DTS undecoded to an AV receiver or soundbar. Leave off for TV speakers.",
                    onClick = vm::toggleAudioPassthrough,
                    trailing = { Switch(checked = vm.audioPassthrough, onCheckedChange = { vm.toggleAudioPassthrough() }) },
                )
                SettingRow(
                    icon = Icons.Outlined.HourglassTop,
                    title = "Larger buffer for channels that stall",
                    subtitle = "Off until you turn it on · only channels that keep stalling wait for more video, " +
                        "up to 15 seconds",
                    onClick = vm::toggleGrowLiveBuffer,
                    trailing = { Switch(checked = vm.growLiveBuffer, onCheckedChange = { vm.toggleGrowLiveBuffer() }) },
                )

                SectionLabel("Groups")
                SettingRow(
                    icon = Icons.Outlined.Tune,
                    title = "Manage groups",
                    subtitle = "$hiddenCount hidden · $blockedCount blocked",
                    onClick = { vm.open(Screen.Groups) },
                )

                SectionLabel("Channel lists")
                vm.channelLists.forEachIndexed { index, list ->
                    // Keyed by name, so the remote stays on a list's buttons as it moves.
                    key(list.name) {
                        SettingRow(
                            icon = listIconVector(list.icon),
                            title = list.name,
                            subtitle = plural(vm.listSize(list.name), "channel") + " · OK to change the icon",
                            onClick = { vm.requestListIcon(list.name) },
                            trailing = {
                                IconButton(onClick = { vm.moveChannelList(list.name, Move.Up) }, enabled = index > 0) {
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move “${list.name}” up")
                                }
                                IconButton(
                                    onClick = { vm.moveChannelList(list.name, Move.Down) },
                                    enabled = index < vm.channelLists.lastIndex,
                                ) {
                                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move “${list.name}” down")
                                }
                                IconButton(onClick = { vm.deleteChannelList(list.name) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete “${list.name}”")
                                }
                            },
                        )
                    }
                }
                SettingRow(
                    icon = Icons.Filled.Add,
                    title = "New list",
                    subtitle = "Your own list of channels, such as Kids, next to Favorites in the menu",
                    onClick = { vm.requestNewList() },
                )

                SectionLabel("Parental control")
                SettingRow(
                    icon = Icons.Outlined.Lock,
                    title = if (vm.hasPin) "Change PIN" else "Set PIN",
                    subtitle = "Blocked groups ask for this PIN",
                    onClick = vm::changePin,
                )

                SectionLabel("Backup")
                SettingRow(
                    icon = Icons.Outlined.SaveAlt,
                    title = "Back up settings",
                    subtitle = "Save favorites, lists, channel order, groups and viewing progress to a file",
                    onClick = vm::startBackup,
                )
                SettingRow(
                    icon = Icons.Outlined.SettingsBackupRestore,
                    title = "Restore from backup",
                    subtitle = "Bring them back on this device or a new one",
                    onClick = { openBackup.launch(arrayOf("*/*")) },
                )

                SectionLabel("About")
                SettingRow(
                    icon = Icons.Outlined.Info,
                    title = "Version ${BuildConfig.VERSION_NAME}",
                    subtitle = if (tv) {
                        "Hold OK or press the menu button on a channel or group for more options · rewind and " +
                            "fast-forward page through long lists"
                    } else {
                        "Long-press and drag a channel or group to move it · long-press and let go for more " +
                            "options · pull down the channel list to refresh"
                    },
                )
                val update = vm.appUpdate
                SettingRow(
                    icon = Icons.Outlined.SystemUpdateAlt,
                    title = when (update) {
                        is AppUpdate.Available -> "Update to ${update.release.version}"
                        is AppUpdate.Downloading -> "Downloading ${update.release.version}"
                        is AppUpdate.Downloaded -> "Install ${update.release.version}"
                        else -> "Check for updates"
                    },
                    subtitle = when (update) {
                        AppUpdate.Unchecked -> "Looks for a newer ziptv on GitHub"
                        AppUpdate.Checking -> "Checking…"
                        AppUpdate.Latest -> "You have the latest version"
                        is AppUpdate.Available -> "A newer ziptv is out · ${if (tv) "select" else "tap"} to see what's new"
                        is AppUpdate.Downloading -> update.percent?.let { "$it% downloaded" } ?: "Starting the download…"
                        is AppUpdate.Downloaded -> "${if (tv) "Select" else "Tap"} to open the installer again"
                    },
                    busy = update == AppUpdate.Checking || update is AppUpdate.Downloading,
                    onClick = vm::selectAppUpdate,
                )
            }
        }
    }

    if (vm.backupDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissBackup,
            containerColor = Palette.Raised,
            title = { Text("Back up settings", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Saves your favorites, channel and group order, hidden and blocked groups, PIN, viewing " +
                            "progress and settings to a file you choose.",
                        color = Palette.TextSecondary,
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RowShape)
                            .clickable { includeLogin = !includeLogin },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = includeLogin, onCheckedChange = { includeLogin = it })
                        Text("Include playlist login")
                    }
                    if (includeLogin) {
                        Text(
                            "Anyone who gets the file can read your username and password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.Error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.dismissBackup()
                        saveBackup.launch(vm.backupFileName)
                    },
                ) { Text("Choose file") }
            },
            dismissButton = { TextButton(onClick = vm::dismissBackup) { Text("Cancel") } },
        )
    }

    vm.pendingRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = vm::dismissRestore,
            containerColor = Palette.Raised,
            title = { Text("Restore backup?", style = MaterialTheme.typography.titleMedium) },
            text = {
                val saved = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(backup.exportedAt))
                Text(
                    "Your favorites, channel and group order, hidden and blocked groups, PIN, viewing progress and " +
                        "settings are replaced with the ones saved on $saved. " +
                        if (backup.hasLogin) "The playlist login is replaced too." else "Your playlist login stays as it is.",
                    color = Palette.TextSecondary,
                )
            },
            confirmButton = { TextButton(onClick = vm::confirmRestore) { Text("Restore") } },
            dismissButton = { TextButton(onClick = vm::dismissRestore) { Text("Cancel") } },
        )
    }

    vm.updateOffer?.let { release ->
        AlertDialog(
            onDismissRequest = vm::dismissUpdateOffer,
            containerColor = Palette.Raised,
            title = { Text("ziptv ${release.version} is out", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    release.changes.take(MAX_CHANGES).forEach { change ->
                        Text("• $change", color = Palette.TextSecondary)
                    }
                    if (release.changes.size > MAX_CHANGES) {
                        Text("…and ${plural(release.changes.size - MAX_CHANGES, "more change")}", color = Palette.TextSecondary)
                    }
                    Text(
                        buildString {
                            append("It installs over this version and keeps your channels and settings.")
                            if (!vm.canInstallUpdates) {
                                append(" The first time, Android asks you to let ziptv install apps: turn that on and go back")
                                append(if (tv) ", then select Install again." else ".")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
            },
            confirmButton = { TextButton(onClick = vm::installUpdate) { Text("Install") } },
            dismissButton = { TextButton(onClick = vm::dismissUpdateOffer) { Text("Not now") } },
        )
    }
}

private const val MAX_CHANGES = 6

private fun subscriptionText(info: AccountInfo, now: Long): String {
    val status = info.status?.takeUnless { it.equals("Active", ignoreCase = true) }
    val expires = info.expiresAt
    val state = when {
        status != null -> status.replaceFirstChar { it.titlecase() }
        expires == null -> "Active · doesn't expire"
        expires <= now -> "Expired on ${date(expires)}"
        else -> when (val days = ((expires - now) / DateUtils.DAY_IN_MILLIS).toInt()) {
            0 -> "Expires in less than a day"
            1 -> "Expires tomorrow"
            in 2 until 14 -> "Expires in $days days"
            else -> "Active until ${date(expires)}"
        }
    }
    val parts = mutableListOf(state)
    if (info.trial) parts += "trial"
    val max = info.maxConnections
    if (max != null) {
        parts += info.activeConnections?.let { "$it of ${plural(max, "connection")} in use" } ?: plural(max, "connection")
    }
    return parts.joinToString(" · ")
}

private fun date(time: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(time))

@Composable
internal fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    busy: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val secondary = if (focused) Palette.TextFocused else Palette.TextSecondary
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RowShape)
            .onFocusChanged { focused = it.hasFocus }
            // Disabled while busy, the row would lose a remote's focus to the top of the screen.
            .clickable(enabled = onClick != null) { if (!busy) onClick?.invoke() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = secondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            // Titles wrap like their subtitles: on a phone, cutting one short can leave the setting unclear.
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = secondary)
            }
        }
        if (busy) {
            Spacer(Modifier.width(12.dp))
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Palette.Accent)
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

private fun ago(time: Long): String =
    if (time <= 0L) "never"
    else DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

@Composable
fun GroupsScreen(vm: MainViewModel) {
    BackHandler { vm.back() }
    var filter by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(vm.section) }
    LaunchedEffect(tab) { vm.ensureCategories(tab) }

    val categories = vm.vodCategories[tab]
    val names = vm.groupNames(tab)
    val filtered = remember(names, filter) {
        val q = filter.trim()
        if (q.isEmpty()) names else names.filter { it.contains(q, ignoreCase = true) }
    }
    val keyOf = { name: String -> groupKey(tab, name) }
    val hiddenCount = names.count { keyOf(it) in vm.hidden }
    val blockedCount = names.count { keyOf(it) in vm.blocked }
    val (noun, nouns) = if (tab == Section.Live) "group" to "groups" else "category" to "categories"

    // Down from the buttons that show and hide them all, a remote lands on the top group's own show or hide button.
    val visibility = remember { FocusRequester() }
    val listShown = (tab == Section.Live || categories != null) && (if (filter.isBlank()) names else filtered).isNotEmpty()

    // A remote can't reach the snackbar's Undo, so on TV these ask first.
    val tv = isTelevision()
    var confirm by remember { mutableStateOf<Confirmation?>(null) }
    fun showOrHideAll(hide: Boolean) {
        val keys = filtered.map(keyOf)
        val count = keys.count { (it in vm.hidden) != hide }
        val what = "$count ${if (count == 1) noun else nouns}"
        val confirmation = Confirmation(
            title = if (hide) "Hide $what?" else "Show $what?",
            text = if (hide) "They stay listed here, to show again later." else "They come back to the menu.",
            button = if (hide) "Hide" else "Show",
        ) { vm.setHiddenBulk(keys, hide) }
        if (tv && count > 0) confirm = confirmation else confirmation.action()
    }
    fun resetOrder() {
        val confirmation = Confirmation("Reset the order?", "The $nouns go back to the playlist's order.", "Reset") {
            vm.resetGroupOrder(tab)
        }
        if (tv) confirm = confirmation else confirmation.action()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            SimpleTopBar("Groups", onBack = { vm.back() }) {
                if (vm.hasGroupOrder(tab)) {
                    PillButton("Reset order", onClick = ::resetOrder, modifier = Modifier.padding(end = 8.dp))
                }
            }
            Column(Modifier.fillMaxWidth()) {
                if (vm.hasVod) {
                    SegmentedToggle(
                        options = Section.entries.map { it.title },
                        selected = tab.ordinal,
                        onSelect = {
                            tab = Section.entries[it]
                            filter = ""
                        },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    )
                }
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text(if (tab == Section.Live) "Filter groups" else "Filter categories", color = Palette.TextMuted) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .keyboardOnCenter(),
                )
                Row(
                    Modifier.padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${names.size - hiddenCount} shown · $hiddenCount hidden · $blockedCount blocked",
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    val toList = Modifier.focusProperties { if (listShown) down = visibility }
                    PillButton("Show all", onClick = { showOrHideAll(hide = false) }, modifier = toList)
                    Spacer(Modifier.width(8.dp))
                    PillButton("Hide all", onClick = { showOrHideAll(hide = true) }, modifier = toList)
                }
                if (tv && filter.isBlank()) {
                    Text(
                        "OK on a $noun moves it · press right for the buttons that show, hide and block it",
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.TextMuted,
                        modifier = Modifier.padding(start = 20.dp, end = 16.dp, bottom = 8.dp),
                    )
                }
                when {
                    tab != Section.Live && categories == null -> Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = Palette.Accent)
                    }
                    filter.isBlank() -> key(tab) { ReorderableGroups(vm, tab, names, visibility) }
                    else -> {
                        val listState = rememberLazyListState()
                        LazyColumn(state = listState, contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                            itemsIndexed(filtered, key = { _, name -> name }) { index, name ->
                                val key = keyOf(name)
                                GroupSettingRow(
                                    name = name,
                                    count = if (tab == Section.Live) vm.channelCount(name) else null,
                                    hidden = key in vm.hidden,
                                    blocked = key in vm.blocked,
                                    onToggleHidden = { vm.setHidden(listOf(key), hide = key !in vm.hidden) },
                                    onToggleBlocked = { vm.setBlocked(key, block = key !in vm.blocked) },
                                    visibilityFocus = visibility.takeIf { index == listState.firstVisibleItemIndex },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    confirm?.let { confirmation ->
        val cancel = rememberStartFocus()
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Palette.Raised,
            title = { Text(confirmation.title, style = MaterialTheme.typography.titleMedium) },
            text = { Text(confirmation.text, color = Palette.TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = null
                        confirmation.action()
                    },
                ) { Text(confirmation.button) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }, modifier = Modifier.focusRequester(cancel)) { Text("Cancel") }
            },
        )
    }
}

private class Confirmation(val title: String, val text: String, val button: String, val action: () -> Unit)

/**
 * Every group of [section], hidden ones too: drag a row (or its handle) to move it, or long-press it for move actions.
 * With a remote, OK on a row picks it up for the arrows to move; the buttons beside it hide and block it.
 */
@Composable
private fun ReorderableGroups(vm: MainViewModel, section: Section, groups: List<String>, visibility: FocusRequester) {
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val drag = rememberDragOrder(groups, listState)
    val state = rememberReorderableLazyListState(listState) { from, to -> drag.move(from.index, to.index) }
    val drop = { order: List<String> -> vm.dropGroups(section, order, includeHidden = true) }
    val tv = isTelevision()
    val jumps = rememberListJumps(listState)

    LazyColumn(
        Modifier.onPreviewKeyEvent { drag.dragged == null && jumps.onKey(it) },
        state = listState,
        contentPadding = WindowInsets.navigationBars.asPaddingValues(),
    ) {
        itemsIndexed(drag.items, key = { _, group -> group }) { index, group ->
            ReorderableItem(state, key = group) { dragging ->
                val key = groupKey(section, group)
                val toggleHidden = { vm.setHidden(listOf(key), hide = key !in vm.hidden) }
                val pickUp = {
                    drag.pickUp(group, byKeys = true)
                    vm.showMessage(moveHint())
                }
                var menuOpen by remember { mutableStateOf(false) }
                GroupSettingRow(
                    name = group,
                    count = if (section == Section.Live) vm.channelCount(group) else null,
                    hidden = key in vm.hidden,
                    blocked = key in vm.blocked,
                    onToggleHidden = toggleHidden,
                    onToggleBlocked = { vm.setBlocked(key, block = key !in vm.blocked) },
                    press = drag.keyDragOf(group, index, listState, onDrop = drop).then(jumps.item(index)).then(
                        dragOrPress(
                            order = drag,
                            item = group,
                            draggable = true,
                            onClick = if (tv) pickUp else toggleHidden,
                            onLongPress = { menuOpen = true },
                            onDrop = drop,
                        ),
                    ),
                    dragging = dragging || drag.movingByKeys(group),
                    visibilityFocus = visibility.takeIf { index == listState.firstVisibleItemIndex },
                    handle = {
                        Icon(
                            Icons.Filled.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = Palette.TextMuted,
                            modifier = Modifier
                                .draggableHandle(
                                    onDragStarted = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        drag.pickUp(group)
                                    },
                                    onDragStopped = { drag.letGo()?.let(drop) },
                                )
                                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                        )
                    },
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.ignoreHeldPress(),
                ) {
                    MoveMenuItems(
                        index,
                        drag.items.lastIndex,
                        onPickUp = {
                            menuOpen = false
                            pickUp()
                        },
                    ) { move ->
                        menuOpen = false
                        listState.holdPositionFor(index)
                        vm.moveGroup(section, group, move, includeHidden = true)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GroupSettingRow(
    name: String,
    count: Int?,
    hidden: Boolean,
    blocked: Boolean,
    onToggleHidden: () -> Unit,
    onToggleBlocked: () -> Unit,
    press: Modifier? = null,
    dragging: Boolean = false,
    visibilityFocus: FocusRequester? = null,
    handle: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val quiet = if (focused) Palette.TextFocused else Palette.TextMuted
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .dragBackground(dragging, Palette.Background, RowShape)
            .padding(start = if (handle != null) 0.dp else 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        handle?.invoke()
        // Beside the buttons rather than around them: a remote's focus moves between things side by side, not into them.
        // Past the row's ends it would jump to the top of the screen.
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RowShape)
                .onFocusChanged { focused = it.hasFocus }
                .focusProperties { left = FocusRequester.Cancel }
                .then(press ?: Modifier.clickable(onClick = onToggleHidden))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (hidden) quiet else Palette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                count?.let { Text(plural(it, "channel"), style = MaterialTheme.typography.labelSmall, color = quiet) }
            }
            if (dragging && isTelevision()) MovingMark()
        }
        IconButton(onClick = onToggleHidden, modifier = visibilityFocus?.let { Modifier.focusRequester(it) } ?: Modifier) {
            Icon(
                if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (hidden) "Show $name" else "Hide $name",
                tint = if (hidden) Palette.TextMuted else Palette.TextSecondary,
            )
        }
        IconButton(onClick = onToggleBlocked, modifier = Modifier.focusProperties { right = FocusRequester.Cancel }) {
            Icon(
                if (blocked) Icons.Filled.Lock else Icons.Outlined.LockOpen,
                contentDescription = if (blocked) "Unblock $name" else "Block $name",
                tint = if (blocked) Palette.Accent else Palette.TextMuted,
            )
        }
    }
}
