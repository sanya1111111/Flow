package io.github.aedev.flow.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.aedev.flow.R
import io.github.aedev.flow.data.local.FlowDatabase
import io.github.aedev.flow.data.model.MusicTrack
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.data.model.formatDuration
import io.github.aedev.flow.ui.FlowViewModel
import io.github.aedev.flow.ui.components.FlowTopBar

enum class LibraryCollectionKind(val title: String) {
    HISTORY("History"),
    PLAYLISTS("Playlists"),
    WATCH_LATER("Watch Later"),
    LIKED_VIDEOS("Liked videos"),
    LIKED_MUSIC("Liked music"),
    DOWNLOADS("Downloads"),
    SAVED_SHORTS("Saved Shorts"),
}

@Composable
fun LibraryScreen(
    viewModel: FlowViewModel,
    onOpenTaste: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecap: () -> Unit,
    onOpenCollection: (LibraryCollectionKind) -> Unit,
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val likedVideos by viewModel.likedVideos.collectAsStateWithLifecycle()
    val likedMusic by viewModel.likedMusic.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val savedShorts by viewModel.savedShorts.collectAsStateWithLifecycle()

    val watchLaterCount = playlists.firstOrNull { it.id == FlowDatabase.WATCH_LATER_ID }?.videoCount ?: 0

    Column(modifier = Modifier.fillMaxSize()) {
        FlowTopBar(
            title = stringResource(R.string.nav_library),
            onTasteClick = onOpenTaste,
            onSettingsClick = onOpenSettings,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Flow Recap banner matching Assets/Library.jpeg
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenRecap)
                        .testTag("library_recap_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.background,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.flow_recap),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = stringResource(R.string.flow_recap_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.your_content),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }

            item {
                LibraryRowItem(
                    icon = Icons.Filled.History,
                    title = stringResource(R.string.history),
                    subtitle = if (history.isEmpty()) "No history yet" else "${history.size} items",
                    onClick = { onOpenCollection(LibraryCollectionKind.HISTORY) },
                    testTag = "library_history_row",
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                    title = stringResource(R.string.playlists),
                    subtitle = "${playlists.size} playlists",
                    onClick = { onOpenCollection(LibraryCollectionKind.PLAYLISTS) },
                    testTag = "library_playlists_row",
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.watch_later),
                    subtitle = if (watchLaterCount == 0) "No videos saved" else "$watchLaterCount videos",
                    onClick = { onOpenCollection(LibraryCollectionKind.WATCH_LATER) },
                    testTag = "library_watch_later_row",
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.Filled.ThumbUp,
                    title = stringResource(R.string.liked_videos),
                    subtitle = if (likedVideos.isEmpty()) "No liked videos" else "${likedVideos.size} videos",
                    onClick = { onOpenCollection(LibraryCollectionKind.LIKED_VIDEOS) },
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.Filled.FavoriteBorder,
                    title = stringResource(R.string.liked_music),
                    subtitle = if (likedMusic.isEmpty()) "No liked songs" else "${likedMusic.size} songs",
                    onClick = { onOpenCollection(LibraryCollectionKind.LIKED_MUSIC) },
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.Filled.Download,
                    title = stringResource(R.string.downloads),
                    subtitle = if (downloads.isEmpty()) "No downloads yet" else "${downloads.size} items",
                    onClick = { onOpenCollection(LibraryCollectionKind.DOWNLOADS) },
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.Filled.Bookmark,
                    title = stringResource(R.string.saved_shorts),
                    subtitle = "${savedShorts.size} Shorts",
                    onClick = { onOpenCollection(LibraryCollectionKind.SAVED_SHORTS) },
                )
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Settings & Data",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.Filled.Psychology,
                    title = stringResource(R.string.your_taste),
                    subtitle = "FlowNeuro transparency dashboard & profile",
                    onClick = onOpenTaste,
                    testTag = "library_taste_row",
                )
            }
            item {
                LibraryRowItem(
                    icon = Icons.Filled.Settings,
                    title = stringResource(R.string.settings),
                    subtitle = "Themes, SponsorBlock, DeArrow, Playback & Data",
                    onClick = onOpenSettings,
                    testTag = "library_settings_row",
                )
            }
        }
    }
}

@Composable
private fun LibraryRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String = "",
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(46.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LibraryCollectionScreen(
    kind: LibraryCollectionKind,
    viewModel: FlowViewModel,
    onBack: () -> Unit,
    onOpenVideo: (Video) -> Unit,
    onPlayMusic: (MusicTrack, List<MusicTrack>) -> Unit,
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val likedVideos by viewModel.likedVideos.collectAsStateWithLifecycle()
    val likedMusic by viewModel.likedMusic.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val savedShorts by viewModel.savedShorts.collectAsStateWithLifecycle()

    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(kind.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (kind == LibraryCollectionKind.HISTORY && history.isNotEmpty()) {
                TextButton(onClick = { viewModel.clearHistory() }) { Text("Clear all") }
            }
            if (kind == LibraryCollectionKind.PLAYLISTS) {
                IconButton(onClick = { showNewPlaylistDialog = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Create playlist")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (kind) {
                LibraryCollectionKind.HISTORY -> {
                    if (history.isEmpty()) item { EmptyCollectionNotice("Your watch history is empty.") }
                    items(history, key = { it.videoId }) { h ->
                        val v = Video(
                            id = h.videoId, title = h.title, channelName = h.channelName, channelId = h.channelId,
                            thumbnailUrl = h.thumbnailUrl, duration = h.duration, viewCount = h.viewCount,
                            isShort = h.isShort, isMusic = h.isMusic, streamUrl = h.streamUrl, lastPositionMs = h.positionMs,
                        )
                        MediaItemRow(
                            title = h.title,
                            subtitle = "${h.channelName} • ${formatDuration(h.duration)}",
                            thumb = h.thumbnailUrl,
                            onClick = { onOpenVideo(v) },
                            onDelete = { viewModel.removeFromHistory(h.videoId) },
                        )
                    }
                }
                LibraryCollectionKind.PLAYLISTS -> {
                    items(playlists, key = { it.id }) { p ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().clickable {
                                p.videos.firstOrNull()?.let { onOpenVideo(it) }
                            },
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${p.videoCount} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!p.isWatchLater) {
                                    IconButton(onClick = { viewModel.deletePlaylist(p.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                                    }
                                }
                            }
                        }
                    }
                }
                LibraryCollectionKind.WATCH_LATER -> {
                    val wl = playlists.firstOrNull { it.id == FlowDatabase.WATCH_LATER_ID }?.videos.orEmpty()
                    if (wl.isEmpty()) item { EmptyCollectionNotice("No videos saved to Watch Later.") }
                    items(wl, key = { it.id }) { v ->
                        MediaItemRow(
                            title = v.title,
                            subtitle = "${v.channelName} • ${formatDuration(v.duration)}",
                            thumb = v.thumbnailUrl,
                            onClick = { onOpenVideo(v) },
                            onDelete = { viewModel.removeFromPlaylist(FlowDatabase.WATCH_LATER_ID, v.id) },
                        )
                    }
                }
                LibraryCollectionKind.LIKED_VIDEOS -> {
                    if (likedVideos.isEmpty()) item { EmptyCollectionNotice("No liked videos yet.") }
                    items(likedVideos, key = { it.id }) { item ->
                        val v = Video(
                            id = item.id, title = item.title, channelName = item.subtitle, channelId = item.channelId,
                            thumbnailUrl = item.thumbnailUrl, duration = item.duration, viewCount = 0L, streamUrl = item.streamUrl,
                        )
                        MediaItemRow(
                            title = item.title,
                            subtitle = item.subtitle,
                            thumb = item.thumbnailUrl,
                            onClick = { onOpenVideo(v) },
                            onDelete = { viewModel.toggleLike(v, true) },
                        )
                    }
                }
                LibraryCollectionKind.LIKED_MUSIC -> {
                    if (likedMusic.isEmpty()) item { EmptyCollectionNotice("No liked music tracks yet.") }
                    val tracks = likedMusic.map {
                        MusicTrack(it.id, it.title, it.subtitle, it.thumbnailUrl, it.duration, channelId = it.channelId, streamUrl = it.streamUrl)
                    }
                    items(tracks, key = { it.videoId }) { track ->
                        MediaItemRow(
                            title = track.title,
                            subtitle = track.artist,
                            thumb = track.thumbnailUrl,
                            onClick = { onPlayMusic(track, tracks) },
                            onDelete = { viewModel.toggleLike(track.toVideo(), true) },
                        )
                    }
                }
                LibraryCollectionKind.DOWNLOADS -> {
                    if (downloads.isEmpty()) item { EmptyCollectionNotice("No offline downloads saved yet.") }
                    items(downloads, key = { it.id }) { d ->
                        val v = Video(
                            id = d.id, title = d.title, channelName = d.channelName, channelId = "",
                            thumbnailUrl = d.thumbnailUrl, duration = d.duration, viewCount = 0L,
                            isMusic = d.isMusic, streamUrl = d.localUri,
                        )
                        MediaItemRow(
                            title = d.title,
                            subtitle = "${d.channelName} • ${d.quality}",
                            thumb = d.thumbnailUrl,
                            onClick = { onOpenVideo(v) },
                            onDelete = { viewModel.deleteDownload(d.id) },
                        )
                    }
                }
                LibraryCollectionKind.SAVED_SHORTS -> {
                    if (savedShorts.isEmpty()) item { EmptyCollectionNotice("No saved Shorts yet.") }
                    items(savedShorts, key = { it.id }) { s ->
                        val v = Video(
                            id = s.id, title = s.title, channelName = s.channelName, channelId = s.channelId,
                            thumbnailUrl = s.thumbnailUrl, duration = s.duration, viewCount = 0L,
                            isShort = true, streamUrl = s.streamUrl,
                        )
                        MediaItemRow(
                            title = s.title,
                            subtitle = s.channelName,
                            thumb = s.thumbnailUrl,
                            onClick = { onOpenVideo(v) },
                            onDelete = { viewModel.toggleSaveShort(v, true) },
                        )
                    }
                }
            }
        }
    }

    if (showNewPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createPlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showNewPlaylistDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewPlaylistDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MediaItemRow(
    title: String,
    subtitle: String,
    thumb: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = thumb,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 104.dp, height = 60.dp).clip(MaterialTheme.shapes.small),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyCollectionNotice(message: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
