package com.sdaza.iptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.sdaza.iptv.data.Episode
import com.sdaza.iptv.data.Section
import com.sdaza.iptv.data.Series
import com.sdaza.iptv.data.WatchEntry
import com.sdaza.iptv.data.formatDuration
import com.sdaza.iptv.ui.theme.Palette

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PosterTile(
    poster: Poster,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
    removeLabel: String = "Remove from Continue watching",
    saved: Boolean? = null,
    onToggleSave: () -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    val openMenu = if (onRemove != null || saved != null) ({ menuOpen = true }) else null
    var focused by remember { mutableStateOf(false) }
    val tv = isTelevision()
    Box(modifier) {
        Column(
            Modifier
                .onFocusChanged { focused = it.hasFocus }
                .then(if (tv) Modifier else Modifier.clip(PosterShape))
                .keyLongPress(onClick, openMenu)
                .combinedClickable(
                    interactionSource = null,
                    // On TV the poster itself shows the focus.
                    indication = if (tv) null else LocalIndication.current,
                    onClick = onClick,
                    onLongClick = openMenu,
                ),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .pictureFocus(focused, PosterShape)
                    .clip(PosterShape)
                    .background(Palette.Surface),
            ) {
                PosterImage(poster.image, poster.title, Modifier.fillMaxSize())
                poster.rating?.let {
                    Text(
                        "★ %.1f".format(it),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (saved == true) {
                    Icon(
                        Icons.Filled.Bookmark,
                        contentDescription = "Saved",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(2.dp)
                            .size(16.dp),
                    )
                }
                poster.progress?.let { ProgressStrip(it, Modifier.align(Alignment.BottomCenter)) }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                poster.title,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            poster.caption?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted, maxLines = 1)
            }
        }
        if (openMenu != null) {
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                modifier = Modifier.ignoreHeldPress(),
            ) {
                if (saved != null) {
                    DropdownMenuItem(
                        text = { Text(if (saved) "Remove from Saved" else "Save") },
                        leadingIcon = {
                            Icon(
                                if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleSave()
                        },
                    )
                }
                if (onRemove != null) {
                    DropdownMenuItem(
                        text = { Text(removeLabel) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

private val PosterShape = RoundedCornerShape(8.dp)
private val ThumbnailShape = RoundedCornerShape(6.dp)

@Composable
private fun PosterImage(url: String?, title: String, modifier: Modifier) {
    var failed by remember(url) { mutableStateOf(url.isNullOrBlank()) }
    Box(modifier, contentAlignment = Alignment.Center) {
        if (failed) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = Palette.TextMuted,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(8.dp),
            )
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ProgressStrip(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(3.dp)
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

@Composable
fun MovieDetailsScreen(vm: MainViewModel) {
    BackHandler { vm.back() }
    val movie = vm.movie ?: return
    val info = vm.movieInfo
    val entry = vm.movieEntry(movie)
    val year = movieYear(movie, info)
    val playFocus = rememberStartFocus()

    DetailsScaffold(onBack = { vm.back() }) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Row {
                PosterBox(movie.poster, movie.name)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    DetailsTitle(movieTitle(movie, year))
                    Facts(listOfNotNull(year, info?.duration, (movie.rating ?: info?.rating)?.let { "★ %.1f".format(it) }))
                    info?.genre?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted, maxLines = 2) }
                    Spacer(Modifier.height(16.dp))
                    val save = @Composable {
                        SaveButton(vm.isSaved(Section.Movies, movie.id)) { vm.toggleSavedMovie(movie) }
                    }
                    if (entry != null) {
                        PlayRow(save) {
                            PlayButton("Resume from ${formatClock(entry.position)}", playFocus) { vm.playMovie(movie) }
                        }
                        ThinProgress(
                            entry.progress(),
                            Modifier
                                .widthIn(max = 220.dp)
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp),
                        )
                        PillButton(
                            "Start over",
                            onClick = { vm.playMovie(movie, fromStart = true) },
                            icon = Icons.Filled.Replay,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    } else {
                        PlayRow(save) { PlayButton("Play", playFocus) { vm.playMovie(movie) } }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            DetailsStatus(vm)
            info?.plot?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary) }
            info?.director?.let { Credit("Director", it) }
            info?.cast?.let { Credit("Cast", it) }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SeriesDetailsScreen(vm: MainViewModel) {
    BackHandler { vm.back() }
    val show = vm.series ?: return
    val info = vm.seriesInfo
    val seasons = info?.episodes?.keys?.toList().orEmpty()
    val episodes = info?.episodes?.get(vm.season).orEmpty().distinctBy { it.id }
    val allEpisodes = info?.episodes?.values?.flatten().orEmpty()
    val resumeEntry = vm.lastWatchedEpisode(show.id)
    val resume = resumeEntry?.let { e -> allEpisodes.firstOrNull { it.id == e.itemId } }
    val resumeVerb = if ((resumeEntry?.position ?: 0L) > 0L) "Resume" else "Play"
    val first = allEpisodes.firstOrNull()
    val playFocus = rememberStartFocus(ready = resume != null || first != null)

    DetailsScaffold(onBack = { vm.back() }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "header") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Row {
                        PosterBox(show.cover, show.name)
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            DetailsTitle(show.name)
                            Facts(
                                listOfNotNull(
                                    yearOf(info?.releaseDate) ?: yearOf(show.releaseDate),
                                    (show.rating ?: info?.rating)?.let { "★ %.1f".format(it) },
                                    seasons.size.takeIf { it > 0 }?.let { if (it == 1) "1 season" else "$it seasons" },
                                ),
                            )
                            (info?.genre ?: show.genre)?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextMuted, maxLines = 2)
                            }
                            Spacer(Modifier.height(16.dp))
                            PlayRow({ SaveButton(vm.isSaved(Section.Shows, show.id)) { vm.toggleSavedShow(show) } }) {
                                when {
                                    resume != null ->
                                        PlayButton("$resumeVerb S${resume.season} E${resume.number}", playFocus) {
                                            vm.playEpisode(show, resume)
                                        }
                                    first != null -> PlayButton("Play S${first.season} E${first.number}", playFocus) {
                                        vm.playEpisode(show, first)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    (info?.plot ?: show.plot)?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSecondary,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    info?.cast?.let { Credit("Cast", it) }
                    Spacer(Modifier.height(12.dp))
                    DetailsStatus(vm)
                }
            }
            if (seasons.isNotEmpty()) {
                item(key = "seasons") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(seasons) { i, s ->
                            PillChip(
                                if (s == 0) "Specials" else "Season $s",
                                selected = s == vm.season,
                                press = Modifier.clickable { vm.selectSeason(s) },
                                // At the row's ends a remote's arrows stop, rather than going to what's beside it.
                                modifier = Modifier.focusProperties {
                                    if (i == 0) left = FocusRequester.Cancel
                                    if (i == seasons.lastIndex) right = FocusRequester.Cancel
                                },
                            )
                        }
                    }
                }
            }
            items(episodes, key = { it.id }) { episode ->
                EpisodeRow(show, episode, vm.episodeEntry(episode)) { vm.playEpisode(show, episode) }
            }
            if (info != null && allEpisodes.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No episodes available yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.TextMuted,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(show: Series, episode: Episode, entry: WatchEntry?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.hasFocus }
            .clickable(
                interactionSource = null,
                // On TV the thumbnail shows the focus.
                indication = if (isTelevision()) null else LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(128.dp)
                .aspectRatio(16f / 9f)
                .pictureFocus(focused, ThumbnailShape)
                .clip(ThumbnailShape)
                .background(Palette.Surface),
            contentAlignment = Alignment.Center,
        ) {
            if (episode.image != null) {
                AsyncImage(
                    model = episode.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(4.dp),
            )
            entry?.takeIf { it.position > 0 }?.let { ProgressStrip(it.progress(), Modifier.align(Alignment.BottomCenter)) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${episode.number}. ${episodeTitle(show, episode)}",
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                formatDuration(episode.durationSecs),
                entry?.takeIf { it.position > 0 }?.let { "Stopped at ${formatClock(it.position)}" },
            )
            if (meta.isNotEmpty()) {
                Text(meta.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = Palette.TextMuted)
            }
            episode.plot?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DetailsScaffold(onBack: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
        ) {
            SimpleTopBar("", onBack = onBack)
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun DetailsTitle(text: String) {
    Text(
        text,
        style = if (isTelevision()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun PosterBox(image: String?, title: String) {
    Box(
        Modifier
            .width(128.dp)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.Surface),
    ) {
        PosterImage(image, title, Modifier.fillMaxSize())
    }
}

@Composable
private fun Facts(facts: List<String>) {
    if (facts.isEmpty()) return
    Text(
        facts.joinToString("  ·  "),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextSecondary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun PlayButton(label: String, focus: FocusRequester, onClick: () -> Unit) {
    PillButton(label, onClick, Modifier.focusRequester(focus), icon = Icons.Filled.PlayArrow, accent = true)
}

/** The main play button with [save] to its right. */
@Composable
private fun PlayRow(save: @Composable () -> Unit, play: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        play()
        save()
    }
}

/** Puts the title in Saved, or takes it out; on a phone just the icon, so it fits beside Play. */
@Composable
private fun SaveButton(saved: Boolean, onClick: () -> Unit) {
    val icon = if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
    if (isTelevision()) {
        PillButton(if (saved) "Saved" else "Save", onClick = onClick, icon = icon)
    } else {
        PillIconButton(
            icon,
            description = if (saved) "Remove from Saved" else "Save",
            onClick = onClick,
            size = 40.dp,
            fill = Palette.SelectedChip,
        )
    }
}

@Composable
private fun Credit(label: String, value: String) {
    Text(
        "$label: $value",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextMuted,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 10.dp),
    )
}

@Composable
private fun DetailsStatus(vm: MainViewModel) {
    val error = vm.detailsError
    when {
        vm.detailsLoading -> CircularProgressIndicator(
            Modifier
                .padding(bottom = 12.dp)
                .size(22.dp),
            strokeWidth = 2.dp,
            color = Palette.Accent,
        )
        error != null -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Couldn't load details: $error",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextMuted,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = vm::retryDetails) { Text("Retry") }
        }
    }
}
