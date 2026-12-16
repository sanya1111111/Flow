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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import io.github.aedev.flow.R
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.data.model.formatCompactCount
import io.github.aedev.flow.ui.FlowViewModel
import io.github.aedev.flow.ui.components.FlowTopBar
import io.github.aedev.flow.ui.components.VideoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    viewModel: FlowViewModel,
    onOpenSearch: () -> Unit,
    onOpenTaste: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVideo: (Video) -> Unit,
    onOpenChannel: (String, String, String) -> Unit,
) {
    val subs by viewModel.subscriptions.collectAsStateWithLifecycle()
    val subsState by viewModel.subsState.collectAsStateWithLifecycle()

    LaunchedEffect(subs.size) {
        if (subs.isNotEmpty() && subsState.feedVideos.isEmpty()) {
            viewModel.refreshSubscriptions()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FlowTopBar(
            title = stringResource(R.string.subscriptions),
            onSearchClick = onOpenSearch,
            onTasteClick = onOpenTaste,
            onSettingsClick = onOpenSettings,
            extraAction = {
                IconButton(
                    onClick = { viewModel.refreshSubscriptions() },
                    modifier = Modifier.testTag("subs_refresh_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh RSS feed")
                }
            },
        )

        if (subs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No subscriptions yet", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Subscribe to any channel in Flow to get private RSS updates here—no Google account required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            viewModel.toggleSubscribe(
                                channelId = "UCSMOQeBJ2RAnuFungnQOxLg",
                                name = "Blender",
                                thumb = "https://picsum.photos/seed/blender/160/160",
                                currentlySubscribed = false,
                            )
                        },
                    ) {
                        Text("Subscribe to Blender")
                    }
                }
            }
            return
        }

        PullToRefreshBox(
            isRefreshing = subsState.isRefreshing,
            onRefresh = { viewModel.refreshSubscriptions() },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item {
                    Column(modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            text = stringResource(R.string.quick_access),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(subs, key = { it.channelId }) { sub ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable { onOpenChannel(sub.channelId, sub.name, sub.thumbnailUrl) },
                                ) {
                                    AsyncImage(
                                        model = sub.thumbnailUrl.ifBlank { "https://picsum.photos/seed/${sub.channelId}/160/160" },
                                        contentDescription = sub.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(56.dp).clip(CircleShape),
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = sub.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val groups = listOf("All") + subs.map { it.groupName }.distinct().filter { it != "All" }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(groups) { group ->
                            val selected = subsState.selectedGroup == group
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectSubscriptionGroup(group) },
                                label = { Text(group) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null) }
                                } else null,
                            )
                        }
                    }
                    Text(
                        text = subsState.lastRefreshedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                val filteredVideos =
                    if (subsState.selectedGroup == "All") subsState.feedVideos
                    else {
                        val allowedIds = subs.filter { it.groupName == subsState.selectedGroup }.map { it.channelId }.toSet()
                        subsState.feedVideos.filter { it.channelId in allowedIds }
                    }

                items(filteredVideos, key = { "sub_${it.id}" }) { video ->
                    VideoCard(
                        video = video,
                        onClick = { onOpenVideo(video) },
                        onChannelClick = { onOpenChannel(video.channelId, video.channelName, video.channelThumbnailUrl) },
                        onWatchLater = { viewModel.saveToWatchLater(video) },
                        onSaveToPlaylist = { viewModel.saveToWatchLater(video) },
                        onDownload = { viewModel.downloadMedia(video) },
                        onNotInterested = { viewModel.markNotInterested(video) },
                        onBlockChannel = { viewModel.blockChannel(video) },
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelScreen(
    viewModel: FlowViewModel,
    channelId: String,
    initialName: String,
    initialThumb: String,
    onBack: () -> Unit,
    onOpenVideo: (Video) -> Unit,
) {
    val channelState by viewModel.channelState.collectAsStateWithLifecycle()
    val isSubscribed by viewModel.observeIsSubscribed(channelId).collectAsStateWithLifecycle(false)

    LaunchedEffect(channelId) {
        viewModel.openChannel(channelId, initialName, initialThumb)
    }

    val channel = channelState.channel

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = channel?.name ?: initialName,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (channelState.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (channel?.bannerUrl?.isNotBlank() == true) {
                        AsyncImage(
                            model = channel.bannerUrl,
                            contentDescription = "Channel banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = (channel?.thumbnailUrl ?: initialThumb).ifBlank { "https://picsum.photos/seed/$channelId/180/180" },
                            contentDescription = initialName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = channel?.name ?: initialName,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                if (channel?.isVerified == true) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.Filled.Verified, contentDescription = "Verified", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = "${channel?.handle.orEmpty()} • ${formatCompactCount(channel?.subscriberCount ?: 0L)} subscribers",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        FilledTonalButton(
                            onClick = {
                                viewModel.toggleSubscribe(
                                    channelId = channelId,
                                    name = channel?.name ?: initialName,
                                    thumb = channel?.thumbnailUrl ?: initialThumb,
                                    currentlySubscribed = isSubscribed,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isSubscribed) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(if (isSubscribed) stringResource(R.string.subscribed) else stringResource(R.string.subscribe))
                        }
                    }
                    if (!channel?.description.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                        ) {
                            Text(
                                text = channel?.description.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            items(channelState.videos, key = { "ch_${it.id}" }) { video ->
                VideoCard(
                    video = video,
                    onClick = { onOpenVideo(video) },
                    onChannelClick = {},
                    onWatchLater = { viewModel.saveToWatchLater(video) },
                    onSaveToPlaylist = { viewModel.saveToWatchLater(video) },
                    onDownload = { viewModel.downloadMedia(video) },
                    onNotInterested = { viewModel.markNotInterested(video) },
                    onBlockChannel = { viewModel.blockChannel(video) },
                )
            }
        }
    }
}
