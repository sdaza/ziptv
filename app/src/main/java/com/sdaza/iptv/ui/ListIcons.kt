package com.sdaza.iptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sdaza.iptv.data.LIST_ICONS
import com.sdaza.iptv.ui.theme.Palette
import kotlinx.coroutines.delay

/** The drawing for a channel list's icon id; the plain list icon for null or an id this version doesn't know. */
fun listIconVector(id: String?): ImageVector = when (id) {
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

private fun listIconLabel(id: String?): String = when (id) {
    null -> "Plain list"
    "tv" -> "TV"
    else -> id.replaceFirstChar { it.uppercase() }
}

private const val ICON_COLUMNS = 5

/**
 * Picks the icon of the list [name]: arrows to move over the icons, OK to choose one. The first is the plain list icon,
 * and the one the list wears starts with the focus.
 */
@Composable
fun ListIconDialog(name: String, current: String?, onChoose: (String?) -> Unit, onDismiss: () -> Unit) {
    val choices = remember { listOf<String?>(null) + LIST_ICONS }
    val start = remember(name) { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Raised,
        title = { Text("Icon for “$name”", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.chunked(ICON_COLUMNS).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { id ->
                            val modifier = if (id == current) Modifier.focusRequester(start) else Modifier
                            IconChoice(id, chosen = id == current, modifier = modifier) { onChoose(id) }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    LaunchedEffect(name) {
        delay(150)
        runCatching { start.requestFocus() }
    }
}

@Composable
private fun IconChoice(id: String?, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .size(48.dp)
            .clip(shape)
            .background(
                when {
                    focused -> Palette.FocusLight
                    chosen -> Palette.SelectedChip
                    else -> Palette.Highlight
                },
                shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            listIconVector(id),
            contentDescription = listIconLabel(id),
            tint = if (focused) Palette.OnFocusLight else if (chosen) Palette.Accent else Palette.TextSecondary,
            modifier = Modifier.size(24.dp),
        )
    }
}
