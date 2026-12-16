package io.github.aedev.flow.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.aedev.flow.AppContainer
import io.github.aedev.flow.data.local.DownloadEntity
import io.github.aedev.flow.data.local.FlowDatabase
import io.github.aedev.flow.data.local.FlowSettingsState
import io.github.aedev.flow.data.local.LikedItemEntity
import io.github.aedev.flow.data.local.SavedShortEntity
import io.github.aedev.flow.data.local.SubscriptionEntity
import io.github.aedev.flow.data.local.VideoNoteEntity
import io.github.aedev.flow.data.local.WatchHistoryEntity
import io.github.aedev.flow.data.model.Channel
import io.github.aedev.flow.data.model.Comment
import io.github.aedev.flow.data.model.FlowThemeMode
import io.github.aedev.flow.data.model.LyricsEntry
import io.github.aedev.flow.data.model.MusicArtist
import io.github.aedev.flow.data.model.MusicTrack
import io.github.aedev.flow.data.model.Playlist
import io.github.aedev.flow.data.model.SearchFilter
import io.github.aedev.flow.data.model.SponsorBlockAction
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.data.network.YouTubeClient
import io.github.aedev.flow.data.recommendation.InteractionType
import io.github.aedev.flow.data.recommendation.TasteProfileSummary
import io.github.aedev.flow.player.PlayerUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val selectedTopic: String = "All",
    val topics: List<String> = YouTubeClient.DEFAULT_TOPICS,
    val videos: List<Video> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val videoResults: List<Video> = emptyList(),
    val musicResults: List<MusicTrack> = emptyList(),
    val isSearching: Boolean = false,
)

data class MusicHubUiState(
    val speedDial: List<MusicTrack> = emptyList(),
    val rediscover: List<MusicTrack> = emptyList(),
    val artists: List<MusicArtist> = emptyList(),
    val quickPicks: List<MusicTrack> = emptyList(),
    val isLoading: Boolean = true,
)

data class WatchScreenUiState(
    val video: Video? = null,
    val relatedVideos: List<Video> = emptyList(),
    val comments: List<Comment> = emptyList(),
    val isLoading: Boolean = false,
    val whyRecommended: String = "",
    val dislikeCount: Long = 0L,
    val likeCount: Long = 0L,
)

data class ChannelUiState(
    val channel: Channel? = null,
    val videos: List<Video> = emptyList(),
    val isLoading: Boolean = true,
)

data class SubscriptionsUiState(
    val feedVideos: List<Video> = emptyList(),
    val selectedGroup: String = "All",
    val isRefreshing: Boolean = false,
    val lastRefreshedText: String = "Tap refresh to fetch RSS updates",
)

class FlowViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val prefs = container.preferences
    val playerManager = container.playerManager

    val settings: StateFlow<FlowSettingsState> =
        prefs.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FlowSettingsState())

    val playerState: StateFlow<PlayerUiState> = playerManager.state

    val continueWatching: StateFlow<List<Video>> =
        repo.continueWatching.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<WatchHistoryEntity>> =
        repo.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedVideos: StateFlow<List<LikedItemEntity>> =
        repo.likedVideos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedMusic: StateFlow<List<LikedItemEntity>> =
        repo.likedMusic.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedShorts: StateFlow<List<SavedShortEntity>> =
        repo.savedShorts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val subscriptions: StateFlow<List<SubscriptionEntity>> =
        repo.subscriptions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<Playlist>> =
        repo.playlistsWithItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> =
        repo.downloads.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val searchHistory: StateFlow<List<String>> =
        repo.searchHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _shortsFeed = MutableStateFlow<List<Video>>(emptyList())
    val shortsFeed: StateFlow<List<Video>> = _shortsFeed.asStateFlow()

    private val _musicHub = MutableStateFlow(MusicHubUiState())
    val musicHub: StateFlow<MusicHubUiState> = _musicHub.asStateFlow()

    private val _watchState = MutableStateFlow(WatchScreenUiState())
    val watchState: StateFlow<WatchScreenUiState> = _watchState.asStateFlow()

    private val _channelState = MutableStateFlow(ChannelUiState())
    val channelState: StateFlow<ChannelUiState> = _channelState.asStateFlow()

    private val _subsState = MutableStateFlow(SubscriptionsUiState())
    val subsState: StateFlow<SubscriptionsUiState> = _subsState.asStateFlow()

    private val _lyrics = MutableStateFlow<List<LyricsEntry>>(emptyList())
    val lyrics: StateFlow<List<LyricsEntry>> = _lyrics.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    private val _tasteSummary = MutableStateFlow(repo.neuro.getTasteSummary())
    val tasteSummary: StateFlow<TasteProfileSummary> = _tasteSummary.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        refreshHome("All")
        loadShorts()
        loadMusicHub()
        viewModelScope.launch {
            repo.neuro.brainFlow.collect {
                _tasteSummary.value = repo.neuro.getTasteSummary()
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun refreshHome(topic: String = _homeState.value.selectedTopic) {
        viewModelScope.launch {
            _homeState.update { it.copy(selectedTopic = topic, isLoading = true, error = null) }
            runCatching {
                repo.loadHomeFeed(topic, settings.value.deArrowEnabled)
            }.onSuccess { videos ->
                _homeState.update { it.copy(videos = videos, isLoading = false) }
            }.onFailure { err ->
                _homeState.update { it.copy(isLoading = false, error = err.message ?: "Unable to load feed") }
            }
        }
    }

    fun selectHomeTopic(topic: String) {
        if (topic == _homeState.value.selectedTopic && _homeState.value.videos.isNotEmpty()) return
        refreshHome(topic)
    }

    fun updateSearchQuery(q: String) {
        _searchState.update { it.copy(query = q) }
    }

    fun setSearchFilter(filter: SearchFilter) {
        _searchState.update { it.copy(filter = filter) }
    }

    fun executeSearch(query: String = _searchState.value.query) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _searchState.update { it.copy(query = trimmed, isSearching = true) }
            runCatching {
                val vids = repo.searchVideos(trimmed)
                val music = repo.searchMusic(trimmed)
                vids to music
            }.onSuccess { (vids, music) ->
                _searchState.update {
                    it.copy(videoResults = vids, musicResults = music, isSearching = false)
                }
            }.onFailure {
                _searchState.update { it.copy(isSearching = false) }
            }
        }
    }

    fun removeSearchHistoryQuery(q: String) {
        viewModelScope.launch { repo.removeSearchQuery(q) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { repo.clearSearchHistory() }
    }

    fun loadShorts() {
        viewModelScope.launch {
            runCatching { repo.loadShortsFeed() }
                .onSuccess { _shortsFeed.value = it }
        }
    }

    fun loadMusicHub() {
        viewModelScope.launch {
            _musicHub.update { it.copy(isLoading = true) }
            runCatching { repo.loadMusicHub() }
                .onSuccess { (speedDial, artists, quickPicks) ->
                    _musicHub.value =
                        MusicHubUiState(
                            speedDial = speedDial,
                            rediscover = quickPicks.reversed(),
                            artists = artists,
                            quickPicks = quickPicks,
                            isLoading = false,
                        )
                }
                .onFailure {
                    _musicHub.update { it.copy(isLoading = false) }
                }
        }
    }

    fun openVideo(video: Video) {
        viewModelScope.launch {
            val subs = subscriptions.value.map { it.channelId }.toSet()
            val explanation = repo.neuro.explainRecommendation(video, subs)
            _watchState.value =
                WatchScreenUiState(
                    video = video,
                    isLoading = true,
                    whyRecommended = explanation,
                    likeCount = video.likeCount,
                    dislikeCount = video.dislikeCount,
                )
            runCatching { repo.neuro.onVideoInteraction(video, InteractionType.CLICK, 0.1f) }
            runCatching {
                repo.loadWatchBundle(
                    video = video,
                    useRyd = settings.value.returnYouTubeDislikeEnabled,
                    useSponsorBlock = settings.value.sponsorBlockEnabled,
                )
            }.onSuccess { (bundle, rydVotes, segments) ->
                playerManager.playVideo(
                    video = bundle.video,
                    streamUrl = bundle.streamUrl,
                    resumeMs = video.lastPositionMs,
                    segments = segments,
                )
                _watchState.value =
                    WatchScreenUiState(
                        video = bundle.video.copy(
                            likeCount = rydVotes?.likes ?: bundle.video.likeCount,
                            dislikeCount = rydVotes?.dislikes ?: bundle.video.dislikeCount,
                        ),
                        relatedVideos = bundle.relatedVideos,
                        comments = bundle.comments,
                        isLoading = false,
                        whyRecommended = explanation,
                        likeCount = rydVotes?.likes ?: bundle.video.likeCount,
                        dislikeCount = rydVotes?.dislikes ?: bundle.video.dislikeCount,
                    )
            }.onFailure {
                _watchState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun playMusicTrack(track: MusicTrack, queue: List<MusicTrack> = listOf(track)) {
        viewModelScope.launch {
            val index = queue.indexOfFirst { it.videoId == track.videoId }.coerceAtLeast(0)
            runCatching {
                val url = repo.resolveMusicStream(track)
                playerManager.playMusicQueue(queue, index, url)
                repo.neuro.onVideoInteraction(track.toVideo(), InteractionType.CLICK, 0.5f)
            }
            loadLyricsFor(track)
        }
    }

    fun shuffleMusicHub() {
        val list = _musicHub.value.quickPicks
        if (list.isEmpty()) return
        val shuffled = list.shuffled()
        playMusicTrack(shuffled.first(), shuffled)
    }

    fun skipNextTrack() {
        playerManager.skipNext { repo.resolveMusicStream(it) }
        playerState.value.currentTrack?.let { loadLyricsFor(it) }
    }

    fun skipPreviousTrack() {
        playerManager.skipPrevious { repo.resolveMusicStream(it) }
        playerState.value.currentTrack?.let { loadLyricsFor(it) }
    }

    fun loadLyricsFor(track: MusicTrack) {
        viewModelScope.launch {
            _isLoadingLyrics.value = true
            runCatching { repo.fetchLyrics(track) }
                .onSuccess { _lyrics.value = it }
            _isLoadingLyrics.value = false
        }
    }

    fun openChannel(channelId: String, name: String, thumb: String) {
        viewModelScope.launch {
            _channelState.update { it.copy(isLoading = true) }
            runCatching { repo.loadChannel(channelId, name, thumb) }
                .onSuccess { (channel, videos) ->
                    _channelState.value = ChannelUiState(channel = channel, videos = videos, isLoading = false)
                }
                .onFailure {
                    _channelState.update { it.copy(isLoading = false) }
                }
        }
    }

    fun refreshSubscriptions() {
        viewModelScope.launch {
            _subsState.update { it.copy(isRefreshing = true) }
            runCatching { repo.refreshSubscriptionsFeed() }
                .onSuccess { videos ->
                    _subsState.update {
                        it.copy(
                            feedVideos = videos,
                            isRefreshing = false,
                            lastRefreshedText = "Last refreshed just now",
                        )
                    }
                }
                .onFailure {
                    _subsState.update { it.copy(isRefreshing = false) }
                }
        }
    }

    fun selectSubscriptionGroup(group: String) {
        _subsState.update { it.copy(selectedGroup = group) }
    }

    fun observeIsLiked(id: String): Flow<Boolean> = repo.observeIsLiked(id)
    fun observeIsShortSaved(id: String): Flow<Boolean> = repo.observeIsShortSaved(id)
    fun observeIsSubscribed(channelId: String): Flow<Boolean> = repo.observeIsSubscribed(channelId)
    fun observeNotes(videoId: String): Flow<List<VideoNoteEntity>> = repo.observeNotes(videoId)

    fun toggleLike(video: Video, currentlyLiked: Boolean) {
        viewModelScope.launch { repo.toggleLike(video, currentlyLiked) }
    }

    fun toggleSaveShort(video: Video, currentlySaved: Boolean) {
        viewModelScope.launch {
            repo.toggleSaveShort(video, currentlySaved)
            showStatus(if (currentlySaved) "Removed from Saved Shorts" else "Saved to Shorts")
        }
    }

    fun toggleSubscribe(channelId: String, name: String, thumb: String, currentlySubscribed: Boolean) {
        viewModelScope.launch {
            repo.toggleSubscribe(channelId, name, thumb, currentlySubscribed)
            showStatus(if (currentlySubscribed) "Unsubscribed from $name" else "Subscribed to $name")
        }
    }

    fun saveToWatchLater(video: Video) {
        viewModelScope.launch {
            repo.addToPlaylist(FlowDatabase.WATCH_LATER_ID, video)
            showStatus("Saved to Watch Later")
        }
    }

    fun addToPlaylist(playlistId: String, video: Video) {
        viewModelScope.launch {
            repo.addToPlaylist(playlistId, video)
            showStatus("Added to playlist")
        }
    }

    fun createPlaylist(name: String, description: String = "") {
        viewModelScope.launch {
            repo.createPlaylist(name, description)
            showStatus("Created playlist \"$name\"")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch { repo.deletePlaylist(playlistId) }
    }

    fun removeFromPlaylist(playlistId: String, videoId: String) {
        viewModelScope.launch { repo.removeFromPlaylist(playlistId, videoId) }
    }

    fun downloadMedia(video: Video, quality: String = settings.value.defaultQuality) {
        viewModelScope.launch {
            repo.saveOfflineRecord(video, quality)
            showStatus("Saved offline (${if (video.isMusic) "Audio" else quality})")
        }
    }

    fun deleteDownload(id: String) {
        viewModelScope.launch { repo.deleteDownload(id) }
    }

    fun addNote(videoId: String, timestampSec: Int, text: String) {
        viewModelScope.launch { repo.addNote(videoId, timestampSec, text) }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch { repo.deleteNote(noteId) }
    }

    fun markNotInterested(video: Video) {
        viewModelScope.launch {
            repo.neuro.suppressVideo(video.id)
            repo.neuro.onVideoInteraction(video, InteractionType.DISLIKED, 0f)
            _homeState.update { state -> state.copy(videos = state.videos.filterNot { it.id == video.id }) }
            showStatus("We'll show fewer videos like this")
        }
    }

    fun blockChannel(video: Video) {
        viewModelScope.launch {
            repo.neuro.blockChannel(video.channelId)
            _homeState.update { state -> state.copy(videos = state.videos.filterNot { it.channelId == video.channelId }) }
            showStatus("Blocked ${video.channelName}")
        }
    }

    fun completeOnboarding(topics: Set<String>) {
        viewModelScope.launch {
            repo.neuro.completeOnboarding(topics)
            prefs.setOnboardingCompleted(true)
            refreshHome("All")
        }
    }

    fun resetBrain() {
        viewModelScope.launch {
            repo.neuro.resetBrain()
            showStatus("FlowNeuro taste profile reset")
            refreshHome("All")
        }
    }

    fun exportBrainJson(): String = repo.neuro.exportBrainJson()

    fun importBrainJson(raw: String) {
        viewModelScope.launch {
            val ok = repo.neuro.importBrainJson(raw)
            showStatus(if (ok) "Taste profile imported" else "Invalid taste profile JSON")
        }
    }

    fun importNewPipeSubscriptions(jsonStr: String) {
        viewModelScope.launch {
            val count = repo.importNewPipeSubscriptionsJson(jsonStr)
            showStatus(if (count > 0) "Imported $count channels from NewPipe" else "No valid channels found in JSON")
        }
    }

    fun removeFromHistory(videoId: String) {
        viewModelScope.launch { repo.removeFromHistory(videoId) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            showStatus("Watch history cleared")
        }
    }

    fun setThemeMode(mode: FlowThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setSponsorBlockEnabled(enabled) }
    }

    fun setSponsorBlockAction(category: String, action: SponsorBlockAction) {
        viewModelScope.launch { prefs.setSponsorBlockAction(category, action) }
    }

    fun setDeArrowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setDeArrowEnabled(enabled)
            refreshHome()
        }
    }

    fun setReturnYouTubeDislikeEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setReturnYouTubeDislikeEnabled(enabled) }
    }

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setBackgroundPlaybackEnabled(enabled) }
    }

    fun setDefaultQuality(quality: String) {
        viewModelScope.launch {
            prefs.setDefaultQuality(quality)
            playerManager.setQualityLabel(quality)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch {
            prefs.setPlaybackSpeed(speed)
            playerManager.setPlaybackSpeed(speed)
        }
    }

    fun setCaptionsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setCaptionsEnabled(enabled) }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setEqualizerEnabled(enabled) }
    }

    fun setEqPresetId(id: String) {
        viewModelScope.launch { prefs.setEqPresetId(id) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FlowViewModel(container) as T
    }
}
