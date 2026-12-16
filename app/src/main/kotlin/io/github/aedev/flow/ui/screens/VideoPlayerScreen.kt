package io.github.aedev.flow.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import io.github.aedev.flow.R
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.data.model.formatCompactCount
import io.github.aedev.flow.data.model.formatDuration
import io.github.aedev.flow.data.model.formatMillis
import io.github.aedev.flow.ui.FlowViewModel
import io.github.aedev.flow.ui.components.SaveToPlaylistDialog
import io.github.aedev.flow.ui.components.VideoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    viewModel: FlowViewModel,
    onBack: () -> Unit,
    onOpenChannel: (String, String, String) -> Unit,
) {
    val watchState by viewModel.watchState.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val video = watchState.video ?: playerState.currentVideo ?: return
    val isLiked by viewModel.observeIsLiked(video.id).collectAsStateWithLifecycle(false)
    val isSubscribed by viewModel.observeIsSubscribed(video.channelId).collectAsStateWithLifecycle(false)
    val notes by viewModel.observeNotes(video.id).collectAsStateWithLifecycle(emptyList())

    var isDisliked by remember(video.id) { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var noteInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Video surface with custom Flow controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFullscreen) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = viewModel.playerManager.exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== viewModel.playerManager.exoPlayer) {
                        view.player = viewModel.playerManager.exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Top overlay controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("video_player_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Spacer(modifier = Modifier.weight(1f))
                Box {
                    TextButton(onClick = { showQualityMenu = true }) {
                        Text(playerState.selectedQuality, color = MaterialTheme.colorScheme.onBackground)
                    }
                    DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                        listOf("1080p", "720p", "480p", "360p").forEach { q ->
                            DropdownMenuItem(
                                text = { Text(q) },
                                onClick = {
                                    viewModel.setDefaultQuality(q)
                                    showQualityMenu = false
                                },
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { showSpeedMenu = true }) {
                        Icon(Icons.Filled.Speed, contentDescription = "Playback speed", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                            DropdownMenuItem(
                                text = { Text("${spd}x") },
                                onClick = {
                                    viewModel.setPlaybackSpeed(spd)
                                    showSpeedMenu = false
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = { isFullscreen = !isFullscreen }) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Center transport controls
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f)) {
                    IconButton(onClick = { viewModel.playerManager.seekRelative(-10_000L) }) {
                        Icon(Icons.Filled.FastRewind, contentDescription = "Rewind 10s", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.background.copy(alpha = 0.70f)) {
                    IconButton(
                        onClick = { viewModel.playerManager.togglePlayPause() },
                        modifier = Modifier.size(56.dp).testTag("video_player_play_pause"),
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f)) {
                    IconButton(onClick = { viewModel.playerManager.seekRelative(10_000L) }) {
                        Icon(Icons.Filled.FastForward, contentDescription = "Forward 10s", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }

            // SponsorBlock skipped badge
            androidx.compose.animation.AnimatedVisibility(
                visible = playerState.lastSkippedLabel != null,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.clickable { viewModel.playerManager.clearSkippedBanner() },
                ) {
                    Text(
                        text = stringResource(R.string.sponsorblock_skipped, playerState.lastSkippedLabel.orEmpty()),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Bottom seekbar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatMillis(playerState.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = formatMillis(playerState.durationMs.takeIf { it > 0L } ?: (video.duration * 1000L)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                val maxDur = (playerState.durationMs.takeIf { it > 0L } ?: (video.duration * 1000L)).coerceAtLeast(1L)
                Slider(
                    value = (playerState.positionMs.toFloat() / maxDur).coerceIn(0f, 1f),
                    onValueChange = { frac -> viewModel.playerManager.seekTo((frac * maxDur).toLong()) },
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                )
            }
        }

        if (!isFullscreen) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                // Title + metadata + expandable description & notes
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDescription = !showDescription }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${formatCompactCount(video.viewCount)} views • ${video.uploadDate} • ${if (showDescription) "less" else "...more"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (watchState.whyRecommended.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "FlowNeuro: ${watchState.whyRecommended}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            )
                        }
                        AnimatedVisibility(visible = showDescription) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                if (video.description.isNotBlank()) {
                                    Text(
                                        text = video.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                                if (playerState.sponsorSegments.isNotEmpty()) {
                                    Text(
                                        text = "SponsorBlock: ${playerState.sponsorSegments.size} segments detected",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                Text(
                                    text = "Timestamped Notes",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = noteInput,
                                        onValueChange = { noteInput = it },
                                        placeholder = { Text("Add note at ${formatMillis(playerState.positionMs)}") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            viewModel.addNote(video.id, (playerState.positionMs / 1000L).toInt(), noteInput)
                                            noteInput = ""
                                        },
                                    ) { Text("Add") }
                                }
                                notes.forEach { note ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.playerManager.seekTo(note.timestampSeconds * 1000L) }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${formatDuration(note.timestampSeconds)}  ${note.text}",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = { viewModel.deleteNote(note.noteId) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete note", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Channel row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChannel(video.channelId, video.channelName, video.channelThumbnailUrl) }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = video.channelThumbnailUrl.ifBlank { "https://picsum.photos/seed/${video.channelId}/120/120" },
                            contentDescription = video.channelName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp).clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.channelName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Creator channel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                viewModel.toggleSubscribe(video.channelId, video.channelName, video.channelThumbnailUrl, isSubscribed)
                            },
                            modifier = Modifier.testTag("video_subscribe_button"),
                        ) {
                            if (isSubscribed) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(if (isSubscribed) stringResource(R.string.subscribed) else stringResource(R.string.subscribe))
                        }
                    }
                }

                // Action pills row (Like / Dislike RYD / Save / Download / Share)
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            FilledTonalButton(
                                onClick = { viewModel.toggleLike(video, isLiked) },
                                modifier = Modifier.testTag("video_like_button"),
                            ) {
                                Icon(if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(formatCompactCount(watchState.likeCount + if (isLiked) 1 else 0))
                            }
                        }
                        if (settings.returnYouTubeDislikeEnabled) {
                            item {
                                FilledTonalButton(onClick = { isDisliked = !isDisliked }) {
                                    Icon(if (isDisliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown, contentDescription = "Dislike", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(formatCompactCount(watchState.dislikeCount + if (isDisliked) 1 else 0))
                                }
                            }
                        }
                        item {
                            FilledTonalButton(
                                onClick = { showPlaylistDialog = true },
                                modifier = Modifier.testTag("video_save_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.save))
                            }
                        }
                        item {
                            FilledTonalButton(
                                onClick = { viewModel.downloadMedia(video) },
                                modifier = Modifier.testTag("video_download_button"),
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.download))
                            }
                        }
                        item {
                            FilledTonalButton(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/watch?v=${video.id}")
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Video"))
                                },
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.share))
                            }
                        }
                    }
                }

                // Chapters strip
                if (video.chapters.isNotEmpty()) {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(video.chapters) { chapter ->
                                AssistChip(
                                    onClick = { viewModel.playerManager.seekTo(chapter.startSeconds * 1000L) },
                                    label = { Text("${formatDuration(chapter.startSeconds)} ${chapter.title}") },
                                )
                            }
                        }
                    }
                }

                // Comments preview card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clickable { showCommentsSheet = true }
                            .testTag("video_comments_card"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${stringResource(R.string.comments)} • ${watchState.comments.size}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Filled.ExpandMore, contentDescription = "Open comments")
                            }
                            watchState.comments.firstOrNull()?.let { top ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${top.author}: ${top.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Related videos
                items(watchState.relatedVideos, key = { "rel_${it.id}" }) { related ->
                    VideoCard(
                        video = related,
                        onClick = { viewModel.openVideo(related) },
                        onChannelClick = { onOpenChannel(related.channelId, related.channelName, related.channelThumbnailUrl) },
                        onWatchLater = { viewModel.saveToWatchLater(related) },
                        onSaveToPlaylist = { viewModel.saveToWatchLater(related) },
                        onDownload = { viewModel.downloadMedia(related) },
                        onNotInterested = { viewModel.markNotInterested(related) },
                        onBlockChannel = { viewModel.blockChannel(related) },
                    )
                }
            }
        }
    }

    if (showCommentsSheet) {
        ModalBottomSheet(onDismissRequest = { showCommentsSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Comments (${watchState.comments.size})", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                watchState.comments.forEach { comment ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        AsyncImage(
                            model = comment.authorThumbnail.ifBlank { "https://picsum.photos/seed/${comment.id}/80/80" },
                            contentDescription = comment.author,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(32.dp).clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${comment.author} • ${comment.publishedTime}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider()
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showPlaylistDialog) {
        SaveToPlaylistDialog(
            video = video,
            playlists = playlists,
            onSelectPlaylist = { pid -> viewModel.addToPlaylist(pid, video) },
            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
            onDismiss = { showPlaylistDialog = false },
        )
    }
}
