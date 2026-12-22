package com.sdaza.iptv.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.ShortText
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sdaza.iptv.data.GroupChange
import com.sdaza.iptv.data.Move
import com.sdaza.iptv.data.Section
import com.sdaza.iptv.data.SourceType
import com.sdaza.iptv.data.groupKey
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI

private enum class SettingsPage(val title: String) {
    Main("Settings"),
    Groups("Manage groups"),
    Changes("What changed"),
    HiddenChannels("Hidden channels"),
}

/**
 * Settings in the Android app's order (playlist, playback, groups, channel lists, parental control, backup, about),
 * as cards of rows: an icon, a title, a line saying what it does now, and a switch or an arrow.
 */
@Composable
fun SettingsScreen(model: DesktopModel) {
    var page by remember { mutableStateOf(SettingsPage.Main) }
    var backupOpen by remember { mutableStateOf(false) }
    var confirmForget by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Palette.Background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                    if (page != SettingsPage.Main) {
                        IconButton(onClick = { page = SettingsPage.Main }, modifier = Modifier.hand()) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Palette.TextSecondary)
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(page.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
                when (page) {
                    SettingsPage.Main -> MainSettings(model, open = { page = it }, onBackup = { backupOpen = true }, onForget = { confirmForget = true }, onResetOrder = { confirmReset = true })
                    SettingsPage.Groups -> ManageGroups(model)
                    SettingsPage.Changes -> ChangesPage(model)
                    SettingsPage.HiddenChannels -> HiddenChannelsPage(model)
                }
            }
        }
        if (model.pinChangeOpen) PinChangeDialog(model)
        if (backupOpen) BackupDialog(model) { backupOpen = false }
        if (model.pendingRestore != null) RestoreDialog(model)
        if (confirmForget) {
            ConfirmDialog(
                title = "Remove the playlist?",
                text = "ziptv forgets the playlist and its channels on this Mac. Favorites and settings stay.",
                action = "Remove",
                danger = true,
                onConfirm = { confirmForget = false; model.forget() },
                onDismiss = { confirmForget = false },
            )
        }
        if (confirmReset) {
            ConfirmDialog(
                title = "Use the provider's order?",
                text = "Groups and channels you moved go back to where the provider lists them.",
                action = "Reset order",
                danger = true,
                onConfirm = { confirmReset = false; model.resetOrder() },
                onDismiss = { confirmReset = false },
            )
        }
    }
}

@Composable
private fun MainSettings(
    model: DesktopModel,
    open: (SettingsPage) -> Unit,
    onBackup: () -> Unit,
    onForget: () -> Unit,
    onResetOrder: () -> Unit,
) {
    val source = model.source
    val playlist = model.playlist
    SettingsSection("Playlist") {
        SettingRow(
            Icons.Outlined.LiveTv,
            source?.name?.ifBlank { null } ?: "Playlist",
            when {
                source == null -> "None yet"
                source.type == SourceType.XTREAM -> "Xtream Codes · ${source.host}"
                else -> source.url
            },
            onClick = { model.page = Page.Setup },
            trailing = { Chevron() },
        )
        model.account?.let { account ->
            val expires = account.expiresAt?.let { " · until ${formatDay(it)}" }.orEmpty()
            val connections = if (account.activeConnections != null && account.maxConnections != null) {
                " · ${account.activeConnections} of ${account.maxConnections} connections in use"
            } else ""
            SettingRow(Icons.Outlined.AccountCircle, "Subscription", "${account.status ?: "Active"}$expires$connections")
        }
        SettingRow(
            Icons.Outlined.Refresh,
            "Refresh channels",
            listOfNotNull(
                model.playlistUpdatedAt.takeIf { it > 0 }?.let { "Updated ${ago(it, model.now)}" },
                playlist?.let { plural(it.channels.size, "channel") },
            ).joinToString(" · ").ifEmpty { "Download the channels again" },
            onClick = { model.refresh() },
            trailing = { if (model.busy) Spinner() },
        )
        SettingRow(
            Icons.Outlined.History,
            "What changed",
            model.changes?.let { "${formatDay(it.at)} · ${model.changesSummary(it)}" } ?: "Nothing yet",
            onClick = { open(SettingsPage.Changes) },
            trailing = { Chevron() },
        )
        SwitchRow(
            Icons.Outlined.Sync,
            "Auto-refresh channels",
            if (model.autoRefresh) "When you open the app, and when you come back after a few hours" else "Only when you refresh them",
            model.autoRefresh,
            model::toggleAutoRefresh,
        )
        SettingRow(
            Icons.Outlined.ViewTimeline,
            "Refresh TV guide",
            when {
                !model.hasGuideUrl -> "No TV guide (EPG) URL"
                model.guideUpdatedAt > 0 -> "Updated ${ago(model.guideUpdatedAt, model.now)} · updates when it's over 12 hours old"
                else -> "Updates when it's over 12 hours old"
            },
            onClick = { model.refreshGuideNow() },
            trailing = { if (model.guideBusy) Spinner() },
        )
        SwitchRow(
            Icons.Outlined.ShortText,
            "Shorter channel names",
            if (model.shortNames) "UK: News 3 shows as News 3" else "Names show as the provider wrote them",
            model.shortNames,
            model::toggleShortNames,
        )
    }
    SettingsSection("Playback") {
        SwitchRow(
            Icons.Outlined.PlayCircle,
            "Play last channel on start",
            if (model.resumeLast) "Opening the app plays the channel you watched last" else "Opening the app waits for you to choose",
            model.resumeLast,
            model::toggleResumeLast,
        )
        SwitchRow(
            Icons.Outlined.PictureInPictureAlt,
            "Float video when leaving the app",
            if (model.floatOnLeave) "Keeps playing in a small window over other apps when you switch away or minimize"
            else "Playback stays in the ziptv window",
            model.floatOnLeave,
            model::toggleFloatOnLeave,
        )
        SwitchRow(
            Icons.Outlined.Speed,
            "Larger buffer for channels that stall",
            if (model.growLiveBuffer) "Live channels keep 6 seconds of video ahead: fewer stalls, a slower start"
            else "Off · live channels start fast with 1.5 seconds ahead",
            model.growLiveBuffer,
            model::toggleGrowLiveBuffer,
        )
        val engine = model.player.backendName
        SettingRow(
            Icons.Outlined.Info,
            "Player",
            if (engine.isEmpty()) PlayerEngine.missingPlayerMessage() else "Playing with $engine",
            onClick = if (engine.isEmpty()) ({ runCatching { Desktop.getDesktop().browse(URI("https://www.videolan.org/vlc/")) } }) else null,
        )
    }
    SettingsSection("Groups and channels") {
        val groups = playlist?.groups.orEmpty()
        SettingRow(
            Icons.Outlined.Layers,
            "Manage groups",
            "${groups.count { it in model.hidden }} hidden · ${groups.count { it in model.blocked }} blocked",
            onClick = { open(SettingsPage.Groups) },
            trailing = { Chevron() },
        )
        SettingRow(
            Icons.Outlined.VisibilityOff,
            "Hidden channels",
            if (model.hiddenChannels.isEmpty()) "None · hover over a channel and click the crossed-out eye to hide it"
            else plural(model.hiddenChannels.size, "channel"),
            onClick = { open(SettingsPage.HiddenChannels) },
            trailing = { Chevron() },
        )
        SettingRow(
            Icons.Outlined.SwapVert,
            "Provider's order",
            if (model.groupOrder.isEmpty() && model.channelOrder.isEmpty()) "Groups and channels are in the provider's order · drag them in the menu to move them"
            else "Put groups and channels back as the provider lists them",
            onClick = if (model.groupOrder.isEmpty() && model.channelOrder.isEmpty()) null else onResetOrder,
        )
    }
    SettingsSection("Channel lists") {
        model.channelLists.forEachIndexed { index, list ->
            SettingRow(
                listIconVector(list.icon),
                list.name,
                plural(model.listChannels(list.name).size, "channel") + " · click to change the icon",
                onClick = { model.listIconFor = list.name },
                trailing = {
                    Row {
                        SmallIcon(Icons.Filled.ArrowUpward, "Move up", enabled = index > 0) { model.moveTop(TOP_LIST + list.name, Move.Up) }
                        SmallIcon(Icons.Filled.ArrowDownward, "Move down", enabled = index < model.channelLists.lastIndex) {
                            model.moveTop(TOP_LIST + list.name, Move.Down)
                        }
                        SmallIcon(Icons.Outlined.Delete, "Delete ${list.name}") { model.deleteChannelList(list.name) }
                    }
                },
            )
        }
        SettingRow(
            Icons.Outlined.Add,
            "New list",
            "Your own list of channels, such as Kids, next to Favorites in the menu",
            onClick = { model.openNewList(null) },
        )
    }
    SettingsSection("Parental control") {
        SettingRow(
            Icons.Outlined.Password,
            if (model.hasPin) "Change PIN" else "Set PIN",
            "Blocked groups ask for this PIN · block one from Manage groups",
            onClick = { model.pinChangeOpen = true },
        )
    }
    SettingsSection("Backup") {
        SettingRow(
            Icons.Outlined.Upload,
            "Back up settings",
            "Save favorites, lists, channel order, groups and viewing progress to a file",
            onClick = onBackup,
        )
        SettingRow(
            Icons.Outlined.Download,
            "Restore from backup",
            "From this Mac or from the Android app on a phone or TV",
            onClick = {
                chooseFile(FileDialog.LOAD, null)?.let(model::openBackup)
            },
        )
    }
    SettingsSection("About") {
        SettingRow(
            Icons.Outlined.Info,
            "Version ${appVersion()} for Mac",
            "Settings are stored in ${supportDir().path}",
        )
        SettingRow(
            Icons.Outlined.Delete,
            "Remove playlist",
            "Forget the playlist and its channels on this Mac",
            onClick = onForget,
            danger = true,
        )
    }
}

/** Every group of TV, Movies or Shows: hide or show each, block or unblock it, or all of those filtered at once. */
@Composable
private fun ManageGroups(model: DesktopModel) {
    var tab by remember { mutableStateOf(Section.Live) }
    var filter by remember { mutableStateOf("") }
    LaunchedEffect(tab) { model.loadCategories(tab) }
    val names = model.allGroups(tab)
    val filtered = filter.trim().let { q -> if (q.isEmpty()) names else names.filter { it.contains(q, ignoreCase = true) } }
    val hiddenCount = names.count { groupKey(tab, it) in model.hidden }
    val blockedCount = names.count { groupKey(tab, it) in model.blocked }
    if (model.hasVod) {
        Segmented(Section.entries.map { it.title }, tab.ordinal) {
            tab = Section.entries[it]
            filter = ""
        }
        Spacer(Modifier.height(12.dp))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (tab == Section.Live) "Filter groups" else "Filter categories", color = Palette.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors(),
            )
        }
        TextButton(onClick = { model.setHidden(filtered.map { groupKey(tab, it) }, hide = false) }) { Text("Show all") }
        TextButton(onClick = { model.setHidden(filtered.map { groupKey(tab, it) }, hide = true) }) { Text("Hide all") }
    }
    Text(
        "${names.size - hiddenCount} shown · $hiddenCount hidden · $blockedCount blocked",
        color = Palette.TextMuted,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(vertical = 8.dp),
    )
    if (names.isEmpty()) {
        Text(if (tab == Section.Live) "No channels yet." else "Loading…", color = Palette.TextMuted)
        return
    }
    Card {
        filtered.forEachIndexed { index, name ->
            val key = groupKey(tab, name)
            val isHidden = key in model.hidden
            val isBlocked = key in model.blocked
            Row(
                Modifier.fillMaxWidth().background(Palette.Panel).padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    name,
                    Modifier.weight(1f),
                    color = if (isHidden) Palette.TextMuted else Palette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SmallIcon(
                    if (isBlocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    if (isBlocked) "Unblock $name" else "Block $name",
                    tint = if (isBlocked) Palette.Accent else Palette.TextMuted,
                ) { model.setBlocked(key, block = !isBlocked) }
                SmallIcon(
                    if (isHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    if (isHidden) "Show $name" else "Hide $name",
                    tint = if (isHidden) Palette.TextMuted else Palette.TextSecondary,
                ) { model.setHidden(listOf(key), hide = !isHidden) }
            }
        }
    }
}

@Composable
private fun HiddenChannelsPage(model: DesktopModel) {
    val rows = model.hiddenChannelRows()
    if (rows.isEmpty()) {
        Text("None. Hover over a channel and click the crossed-out eye, or right-click it, to hide it.", color = Palette.TextMuted)
        return
    }
    Card {
        rows.forEachIndexed { index, (key, label) ->
            Row(Modifier.fillMaxWidth().background(Palette.Panel).padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { model.showChannel(key) }) { Text("Show") }
            }
        }
    }
}

/** What the latest channel update added, removed and renamed; new groups start hidden and can be shown from here. */
@Composable
private fun ChangesPage(model: DesktopModel) {
    val changes = model.changes
    if (changes == null) {
        Text("Nothing yet. When a channel update adds or removes channels, they're listed here.", color = Palette.TextMuted)
        return
    }
    Text(
        "Channels updated ${formatDay(changes.at)}, ${formatTime(changes.at)} · ${model.changesSummary(changes)}",
        color = Palette.TextSecondary,
        style = MaterialTheme.typography.bodySmall,
    )
    if (changes.newGroups.isNotEmpty()) {
        SectionLabel("New groups")
        Card {
            changes.newGroups.forEachIndexed { index, change ->
                    Row(Modifier.fillMaxWidth().background(Palette.Panel).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(change.group)
                        Subtitle("${plural(change.count, "channel")}: ${names(change)}")
                    }
                    if (change.group in model.hidden) TextButton(onClick = { model.unhide(change.group) }) { Text("Show") }
                    else Subtitle("Shown")
                }
            }
        }
    }
    if (changes.renamed.isNotEmpty()) {
        SectionLabel("Renamed")
        Card {
            changes.renamed.entries.forEachIndexed { index, (now, was) ->
                    Column(Modifier.fillMaxWidth().background(Palette.Panel).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(now)
                    Subtitle("Was “$was”")
                }
            }
        }
    }
    val groups = (changes.added.map { it.group } + changes.removed.map { it.group }).distinct()
    if (groups.isNotEmpty()) {
        SectionLabel("Channels added and removed")
        Card {
            groups.forEachIndexed { index, group ->
                    val added = changes.added.firstOrNull { it.group == group }
                val removed = changes.removed.firstOrNull { it.group == group }
                Column(Modifier.fillMaxWidth().background(Palette.Panel).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(group + if (group in model.hidden) " · hidden" else "")
                    Subtitle(listOfNotNull(added?.let { "New: ${names(it)}" }, removed?.let { "Removed: ${names(it)}" }).joinToString(" · "))
                }
            }
        }
    }
}

private fun names(change: GroupChange, shown: Int = 5): String {
    val some = change.names.take(shown)
    val more = change.count - some.size
    return some.joinToString(", ") + if (more > 0) " and $more more" else ""
}

// Building blocks.

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    SectionLabel(title)
    Card(content)
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        title.uppercase(),
        color = Palette.TextMuted,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
    )
}

/** Rows in one rounded panel; the 1 pt gaps between them show the divider color behind. */
@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Palette.Divider),
        verticalArrangement = Arrangement.spacedBy(1.dp),
        content = content,
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    danger: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().background(Palette.Panel)
            .then(if (onClick != null) Modifier.hand().clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = if (danger) Palette.Error else Palette.TextSecondary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = if (danger) Palette.Error else Palette.TextPrimary, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank()) Subtitle(subtitle)
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    SettingRow(icon, title, subtitle, onClick = onToggle) {
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedTrackColor = Palette.Accent,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = Palette.Raised,
                uncheckedThumbColor = Palette.TextMuted,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun Subtitle(text: String) {
    Text(text, color = Palette.TextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
}

@Composable
private fun Chevron() {
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Palette.TextMuted)
}

@Composable
private fun Spinner() {
    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Palette.Accent)
}

@Composable
private fun SmallIcon(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    tint: Color = Palette.TextSecondary,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(36.dp).hand()) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp), tint = if (enabled) tint else Palette.Divider)
    }
}

/** "5 minutes ago", "3 hours ago", "2 days ago". */
private fun ago(at: Long, now: Long): String {
    val minutes = ((now - at) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${plural(minutes.toInt(), "minute")} ago"
        minutes < 48 * 60 -> "${plural((minutes / 60).toInt(), "hour")} ago"
        else -> "${plural((minutes / (24 * 60)).toInt(), "day")} ago"
    }
}

private fun chooseFile(mode: Int, suggested: String?): File? {
    val dialog = FileDialog(null as Frame?, if (mode == FileDialog.SAVE) "Save backup" else "Open backup", mode)
    suggested?.let { dialog.file = it }
    dialog.isVisible = true
    val name = dialog.file ?: return null
    return File(dialog.directory, name)
}

// Dialogs.

@Composable
private fun DialogFrame(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
        Column(
            Modifier.consumeClick().clip(RoundedCornerShape(14.dp)).background(Palette.Surface).padding(24.dp).width(380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, action: String, danger: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    DialogFrame(onDismiss) {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Text(text, color = Palette.TextSecondary)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = onConfirm) { Text(action, color = if (danger) Palette.Error else Palette.Accent) }
        }
    }
}

@Composable
private fun PinChangeDialog(model: DesktopModel) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    DialogFrame({ model.pinChangeOpen = false }) {
        Text(if (model.hasPin) "Change PIN" else "Set PIN", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Text("Blocked groups ask for it. Use at least 4 characters.", color = Palette.TextSecondary, style = MaterialTheme.typography.bodySmall)
        if (model.hasPin) PinField("Current PIN", current) { current = it }
        PinField("New PIN", next) { next = it }
        error?.let { Text(it, color = Palette.Error, style = MaterialTheme.typography.bodySmall) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { model.pinChangeOpen = false }) { Text("Cancel") }
            TextButton(onClick = { error = model.changePin(current, next) }) { Text("Save") }
        }
    }
}

@Composable
private fun PinField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        colors = fieldColors(),
    )
}

@Composable
private fun BackupDialog(model: DesktopModel, onDismiss: () -> Unit) {
    var includeLogin by remember { mutableStateOf(false) }
    DialogFrame(onDismiss) {
        Text("Back up settings", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Text(
            "Saves favorites, lists, channel and group order, hidden and blocked groups, PIN, viewing progress and settings. " +
                "The Android app on a phone or TV can restore it too.",
            color = Palette.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        Row(Modifier.hand().clickable { includeLogin = !includeLogin }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = includeLogin, onCheckedChange = { includeLogin = it })
            Text("Include the playlist login")
        }
        if (includeLogin) {
            Text("Anyone who gets the file can read your username and password.", color = Palette.Error, style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = {
                onDismiss()
                chooseFile(FileDialog.SAVE, model.backupFileName())?.let { model.exportBackup(it, includeLogin) }
            }) { Text("Choose file") }
        }
    }
}

@Composable
private fun RestoreDialog(model: DesktopModel) {
    val backup = model.pendingRestore ?: return
    ConfirmDialog(
        title = "Restore backup?",
        text = "Your favorites, lists, channel and group order, hidden and blocked groups, PIN, viewing progress and settings " +
            "are replaced with the ones saved on ${formatDay(backup.exportedAt)}. " +
            if (backup.hasLogin) "The playlist login is replaced too." else "Your playlist login stays as it is.",
        action = "Restore",
        onConfirm = model::confirmRestore,
        onDismiss = { model.pendingRestore = null },
    )
}
