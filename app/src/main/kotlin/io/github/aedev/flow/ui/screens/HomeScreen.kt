package io.github.aedev.flow.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.ui.FlowViewModel
import io.github.aedev.flow.ui.components.ContinueWatchingSection
import io.github.aedev.flow.ui.components.FlowTopBar
import io.github.aedev.flow.ui.components.SaveToPlaylistDialog
import io.github.aedev.flow.ui.components.VideoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: FlowViewModel,
    onOpenSearch: () -> Unit,
    onOpenTaste: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVideo: (Video) -> Unit,
    onOpenChannel: (String, String, String) -> Unit,
    onOpenHistory: () -> Unit,
) {
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    var playlistTargetVideo by remember { mutableStateOf<Video?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        FlowTopBar(
            title = "FLOW",
            showLogoBadge = true,
            onSearchClick = onOpenSearch,
            onTasteClick = onOpenTaste,
            onSettingsClick = onOpenSettings,
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(homeState.topics) { topic ->
                val selected = topic == homeState.selectedTopic
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectHomeTopic(topic) },
                    label = { Text(topic) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.testTag("home_topic_chip_$topic"),
                )
            }
        }

        if (homeState.isLoading && homeState.videos.isEmpty()) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        PullToRefreshBox(
            isRefreshing = homeState.isLoading,
            onRefresh = { viewModel.refreshHome() },
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                ) {
                    if (continueWatching.isNotEmpty() && homeState.selectedTopic == "All") {
                        item(key = "continue_watching") {
                            ContinueWatchingSection(
                                videos = continueWatching,
                                onVideoClick = onOpenVideo,
                                onRemove = { viewModel.removeFromHistory(it.id) },
                                onSeeAllClick = onOpenHistory,
                            )
                        }
                    }

                    items(homeState.videos, key = { it.id }) { video ->
                        VideoCard(
                            video = video,
                            onClick = { onOpenVideo(video) },
                            onChannelClick = {
                                onOpenChannel(video.channelId, video.channelName, video.channelThumbnailUrl)
                            },
                            onWatchLater = { viewModel.saveToWatchLater(video) },
                            onSaveToPlaylist = { playlistTargetVideo = video },
                            onDownload = { viewModel.downloadMedia(video) },
                            onNotInterested = { viewModel.markNotInterested(video) },
                            onBlockChannel = { viewModel.blockChannel(video) },
                        )
                    }

                    if (!homeState.isLoading && homeState.videos.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "No videos match this filter yet.",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Pull down to refresh your FlowNeuro feed.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    playlistTargetVideo?.let { target ->
        SaveToPlaylistDialog(
            video = target,
            playlists = playlists,
            onSelectPlaylist = { pid -> viewModel.addToPlaylist(pid, target) },
            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
            onDismiss = { playlistTargetVideo = null },
        )
    }
}
