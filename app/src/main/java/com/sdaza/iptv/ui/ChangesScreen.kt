package com.sdaza.iptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sdaza.iptv.data.GroupChange
import com.sdaza.iptv.data.PlaylistChanges
import com.sdaza.iptv.ui.theme.Palette
import java.text.DateFormat
import java.util.Date

/**
 * What [changes] did that matters to a viewer who shows only some groups: channels that came or went in the groups
 * neither [hidden] nor [blocked], groups renamed, and new groups. Null when it did nothing of that.
 */
internal fun changesSummary(changes: PlaylistChanges, hidden: Set<String>, blocked: Set<String>): String? {
    val yours = { group: String -> group !in hidden && group !in blocked }
    val added = changes.added.filter { yours(it.group) }.sumOf { it.count }
    val removed = changes.removed.filter { yours(it.group) }.sumOf { it.count }
    val renamed = changes.renamed.keys.count { it !in hidden }
    val newGroups = changes.newGroups
    val inYours = listOfNotNull("$added new".takeIf { added > 0 }, "$removed removed".takeIf { removed > 0 })
        .joinToString(", ")
        .ifEmpty { null }
        ?.let { "$it in your groups" }
    val brandNew = if (newGroups.isEmpty()) {
        null
    } else {
        plural(newGroups.size, "new group") + if (newGroups.all { it.group in hidden }) ", hidden" else ""
    }
    return listOfNotNull(inYours, "${plural(renamed, "group")} renamed".takeIf { renamed > 0 }, brandNew)
        .joinToString(" · ")
        .ifEmpty { null }
}

/**
 * The last channel update, the groups the viewer shows first: what came and went in them; then new groups, to show or
 * leave hidden; groups renamed; and last, how much changed in groups hidden or blocked. Channel names stay out of
 * blocked groups, which need the PIN.
 */
@Composable
fun ChangesScreen(vm: MainViewModel) {
    BackHandler { vm.back() }
    val changes = vm.playlistChanges
    // As the groups were when the screen opened: a group shown from here stays where it is.
    val hiddenBefore = remember { vm.hidden }
    val groups = vm.playlist?.byGroup.orEmpty()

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
            SimpleTopBar("What changed", onBack = { vm.back() })
            if (changes == null) {
                EmptyState("Nothing yet", "When a channel update adds or removes channels, they're listed here.")
                return@Column
            }
            val rows = remember(changes) { groupRows(changes) }
            val (yours, others) = rows.partition { it.group !in hiddenBefore && it.group !in vm.blocked }
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "Channels updated ${dateTime(changes.at)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.TextMuted,
                    modifier = Modifier.padding(start = 20.dp, end = 16.dp, bottom = 4.dp),
                )
                if (yours.isNotEmpty()) {
                    SectionLabel("In your groups")
                    yours.forEach { row ->
                        SettingRow(
                            icon = Icons.Outlined.LiveTv,
                            title = row.group,
                            subtitle = listOfNotNull(
                                row.added?.let { "New: ${names(it)}" },
                                row.removed?.let { "Removed: ${names(it)}" },
                            ).joinToString(" · "),
                            onClick = { if (row.group in groups) vm.openGroup(row.group) },
                        )
                    }
                }
                if (changes.newGroups.isNotEmpty()) {
                    SectionLabel("New groups")
                    changes.newGroups.forEach { group ->
                        val subtitle = plural(group.count, "channel") +
                            if (group.group in vm.blocked) " · blocked" else ": ${names(group, shown = 3)}"
                        ShowGroupRow(vm, group.group, Icons.Outlined.NewReleases, subtitle)
                    }
                }
                if (changes.renamed.isNotEmpty()) {
                    SectionLabel("Renamed")
                    changes.renamed.forEach { (now, was) ->
                        SettingRow(
                            icon = Icons.Outlined.DriveFileRenameOutline,
                            title = now,
                            subtitle = "Was “$was”",
                            onClick = { if (now in groups && now !in vm.hidden) vm.openGroup(now) },
                        )
                    }
                }
                if (others.isNotEmpty()) {
                    val anyBlocked = others.any { it.group !in hiddenBefore }
                    SectionLabel(if (anyBlocked) "In hidden or blocked groups" else "In groups you've hidden")
                    others.forEach { row ->
                        val icon = if (row.group in hiddenBefore) Icons.Outlined.VisibilityOff else Icons.Outlined.Lock
                        ShowGroupRow(vm, row.group, icon, counts(row))
                    }
                }
            }
        }
    }
}

/** A group that OK, or its switch, shows in the menu or hides again. */
@Composable
private fun ShowGroupRow(vm: MainViewModel, group: String, icon: ImageVector, subtitle: String) {
    val shown = group !in vm.hidden
    val toggle = { vm.setHidden(listOf(group), hide = shown) }
    SettingRow(
        icon = icon,
        title = group,
        subtitle = subtitle,
        onClick = toggle,
        trailing = { Switch(checked = shown, onCheckedChange = { toggle() }) },
    )
}

/** A group's channels that came and went in one update. */
private class GroupRow(val group: String, val added: GroupChange?, val removed: GroupChange?)

private fun groupRows(changes: PlaylistChanges): List<GroupRow> {
    val added = changes.added.associateBy { it.group }
    val removed = changes.removed.associateBy { it.group }
    return (added.keys + removed.keys).map { GroupRow(it, added[it], removed[it]) }
}

/** The first [shown] of [change]'s channel names, and how many more there are. */
private fun names(change: GroupChange, shown: Int = NAMES_SHOWN): String {
    val some = change.names.take(shown)
    val more = change.count - some.size
    return some.joinToString(", ") + if (more > 0) " and $more more" else ""
}

private fun counts(row: GroupRow): String =
    listOfNotNull(row.added?.let { "${it.count} new" }, row.removed?.let { "${it.count} removed" }).joinToString(" · ")

private fun dateTime(time: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))

private const val NAMES_SHOWN = 8
