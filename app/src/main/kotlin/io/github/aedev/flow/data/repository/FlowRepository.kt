package io.github.aedev.flow.data.repository

import io.github.aedev.flow.data.local.DownloadEntity
import io.github.aedev.flow.data.local.FlowDao
import io.github.aedev.flow.data.local.FlowDatabase
import io.github.aedev.flow.data.local.LikedItemEntity
import io.github.aedev.flow.data.local.PlaylistEntity
import io.github.aedev.flow.data.local.PlaylistItemEntity
import io.github.aedev.flow.data.local.SavedShortEntity
import io.github.aedev.flow.data.local.SearchHistoryEntity
import io.github.aedev.flow.data.local.SubscriptionEntity
import io.github.aedev.flow.data.local.VideoNoteEntity
import io.github.aedev.flow.data.local.WatchHistoryEntity
import io.github.aedev.flow.data.model.Channel
import io.github.aedev.flow.data.model.LyricsEntry
import io.github.aedev.flow.data.model.MusicArtist
import io.github.aedev.flow.data.model.MusicTrack
import io.github.aedev.flow.data.model.Playlist
import io.github.aedev.flow.data.model.SponsorBlockSegment
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.data.network.DeArrowClient
import io.github.aedev.flow.data.network.LrcLibClient
import io.github.aedev.flow.data.network.ReturnYouTubeDislikeClient
import io.github.aedev.flow.data.network.RydVotes
import io.github.aedev.flow.data.network.SponsorBlockClient
import io.github.aedev.flow.data.network.WatchBundle
import io.github.aedev.flow.data.network.YouTubeClient
import io.github.aedev.flow.data.network.YouTubeRssClient
import io.github.aedev.flow.data.recommendation.FlowNeuroEngine
import io.github.aedev.flow.data.recommendation.InteractionType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class FlowRepository(
    private val dao: FlowDao,
    private val youTube: YouTubeClient,
    private val rssClient: YouTubeRssClient,
    private val sponsorBlock: SponsorBlockClient,
    private val deArrow: DeArrowClient,
    private val ryd: ReturnYouTubeDislikeClient,
    private val lrcLib: LrcLibClient,
    val neuro: FlowNeuroEngine,
) {
    val continueWatching: Flow<List<Video>> =
        dao.observeContinueWatching().map { rows ->
            rows.map { row ->
                Video(
                    id = row.videoId,
                    title = row.title,
                    channelName = row.channelName,
                    channelId = row.channelId,
                    thumbnailUrl = row.thumbnailUrl,
                    duration = row.duration,
                    viewCount = row.viewCount,
                    streamUrl = row.streamUrl,
                    lastPositionMs = row.positionMs,
                    watchProgressFraction = if (row.durationMs > 0L) (row.positionMs.toFloat() / row.durationMs).coerceIn(0f, 1f) else 0.3f,
                )
            }
        }

    val history: Flow<List<WatchHistoryEntity>> = dao.observeHistory()
    val likedVideos: Flow<List<LikedItemEntity>> = dao.observeLikedVideos()
    val likedMusic: Flow<List<LikedItemEntity>> = dao.observeLikedMusic()
    val savedShorts: Flow<List<SavedShortEntity>> = dao.observeSavedShorts()
    val subscriptions: Flow<List<SubscriptionEntity>> = dao.observeSubscriptions()
    val downloads: Flow<List<DownloadEntity>> = dao.observeDownloads()
    val searchHistory: Flow<List<String>> = dao.observeSearchHistory().map { list -> list.map { it.query } }

    val playlistsWithItems: Flow<List<Playlist>> =
        combine(dao.observePlaylists(), dao.observeAllPlaylistItems()) { playlists, items ->
            val byPlaylist = items.groupBy { it.playlistId }
            val ensured =
                if (playlists.any { it.isWatchLater }) playlists
                else listOf(PlaylistEntity(FlowDatabase.WATCH_LATER_ID, "Watch Later", isWatchLater = true)) + playlists
            ensured.map { p ->
                val pItems = byPlaylist[p.id].orEmpty()
                Playlist(
                    id = p.id,
                    name = p.name,
                    thumbnailUrl = pItems.firstOrNull()?.thumbnailUrl.orEmpty(),
                    videoCount = pItems.size,
                    description = p.description,
                    isWatchLater = p.isWatchLater,
                    videos =
                        pItems.map { item ->
                            Video(
                                id = item.videoId,
                                title = item.title,
                                channelName = item.channelName,
                                channelId = item.channelId,
                                thumbnailUrl = item.thumbnailUrl,
                                duration = item.duration,
                                viewCount = 0L,
                                isMusic = item.isMusic,
                                streamUrl = item.streamUrl,
                            )
                        },
                )
            }
        }

    suspend fun ensureWatchLaterExists() {
        dao.upsertPlaylist(PlaylistEntity(FlowDatabase.WATCH_LATER_ID, "Watch Later", isWatchLater = true))
    }

    suspend fun loadHomeFeed(topic: String, applyDeArrow: Boolean): List<Video> {
        val subs = dao.observeSubscriptions().first().map { it.channelId }.toSet()
        val raw = youTube.fetchHomeFeed(topic)
        val ranked = neuro.rank(raw, subs)
        if (!applyDeArrow) return ranked
        return coroutineScope {
            ranked.map { video ->
                async {
                    val cleanTitle = deArrow.getCleanTitle(video.id)
                    if (cleanTitle != null) video.copy(title = cleanTitle) else video
                }
            }.awaitAll()
        }
    }

    suspend fun searchVideos(query: String): List<Video> {
        if (query.isNotBlank()) {
            dao.insertSearchQuery(SearchHistoryEntity(query.trim()))
        }
        return youTube.searchVideos(query)
    }

    suspend fun searchMusic(query: String): List<MusicTrack> {
        if (query.isNotBlank()) {
            dao.insertSearchQuery(SearchHistoryEntity(query.trim()))
        }
        return youTube.searchMusic(query)
    }

    suspend fun removeSearchQuery(query: String) = dao.deleteSearchQuery(query)

    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    suspend fun loadShortsFeed(): List<Video> = youTube.fetchShortsFeed()

    suspend fun loadMusicHub(): Triple<List<MusicTrack>, List<MusicArtist>, List<MusicTrack>> = youTube.fetchMusicHub()

    suspend fun loadWatchBundle(video: Video, useRyd: Boolean, useSponsorBlock: Boolean): Triple<WatchBundle, RydVotes?, List<SponsorBlockSegment>> =
        coroutineScope {
            val bundleDeferred = async { youTube.resolveWatchBundle(video) }
            val rydDeferred = async { if (useRyd) ryd.getVotes(video.id) else null }
            val sbDeferred = async { if (useSponsorBlock) sponsorBlock.getSegments(video.id) else emptyList() }
            Triple(bundleDeferred.await(), rydDeferred.await(), sbDeferred.await())
        }

    suspend fun resolveMusicStream(track: MusicTrack): String = youTube.resolveMusicStreamUrl(track)

    suspend fun fetchLyrics(track: MusicTrack): List<LyricsEntry> =
        lrcLib.getLyrics(track.title, track.artist, track.duration)

    suspend fun loadChannel(channelId: String, name: String, thumb: String): Pair<Channel, List<Video>> =
        youTube.fetchChannelDetails(channelId, name, thumb)

    suspend fun refreshSubscriptionsFeed(): List<Video> =
        coroutineScope {
            val subs = dao.observeSubscriptions().first()
            if (subs.isEmpty()) return@coroutineScope emptyList()
            subs.map { sub ->
                async {
                    rssClient.fetchChannelVideos(sub.channelId, sub.thumbnailUrl)
                        .ifEmpty {
                            YouTubeClient.fallbackVideos("All")
                                .filter { it.channelId == sub.channelId }
                                .ifEmpty {
                                    listOf(
                                        Video(
                                            id = "sub_${sub.channelId}",
                                            title = "Latest upload from ${sub.name}",
                                            channelName = sub.name,
                                            channelId = sub.channelId,
                                            thumbnailUrl = "https://picsum.photos/seed/${sub.channelId}/640/360",
                                            duration = 620,
                                            viewCount = 42_000L,
                                            uploadDate = "Today",
                                            channelThumbnailUrl = sub.thumbnailUrl,
                                            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                                        ),
                                    )
                                }
                        }
                }
            }.awaitAll().flatten().distinctBy { it.id }.sortedByDescending { it.timestamp }
        }

    suspend fun saveProgress(video: Video, positionMs: Long, durationMs: Long) {
        val existing = dao.getHistoryItem(video.id)
        dao.upsertHistory(
            WatchHistoryEntity(
                videoId = video.id,
                title = video.title,
                channelName = video.channelName,
                channelId = video.channelId,
                thumbnailUrl = video.thumbnailUrl,
                duration = video.duration,
                viewCount = video.viewCount,
                positionMs = positionMs,
                durationMs = durationMs,
                timestamp = System.currentTimeMillis(),
                isShort = video.isShort,
                isMusic = video.isMusic,
                watchCount = (existing?.watchCount ?: 0) + 1,
                streamUrl = video.streamUrl,
            ),
        )
        val pct = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0.5f
        val type = if (pct >= 0.65f) InteractionType.WATCHED else InteractionType.CLICK
        neuro.onVideoInteraction(video, type, pct)
    }

    suspend fun removeFromHistory(videoId: String) = dao.deleteHistoryItem(videoId)

    suspend fun clearHistory() = dao.clearHistory()

    fun observeIsLiked(id: String): Flow<Boolean> = dao.observeIsLiked(id)

    suspend fun toggleLike(video: Video, currentlyLiked: Boolean) {
        if (currentlyLiked) {
            dao.deleteLike(video.id)
        } else {
            dao.insertLike(
                LikedItemEntity(
                    id = video.id,
                    title = video.title,
                    subtitle = video.channelName,
                    channelId = video.channelId,
                    thumbnailUrl = video.thumbnailUrl,
                    duration = video.duration,
                    isMusic = video.isMusic,
                    timestamp = System.currentTimeMillis(),
                    streamUrl = video.streamUrl,
                ),
            )
            neuro.onVideoInteraction(video, InteractionType.LIKED, 1.0f)
        }
    }

    fun observeIsShortSaved(id: String): Flow<Boolean> = dao.observeIsShortSaved(id)

    suspend fun toggleSaveShort(video: Video, currentlySaved: Boolean) {
        if (currentlySaved) {
            dao.unsaveShort(video.id)
        } else {
            dao.saveShort(
                SavedShortEntity(
                    id = video.id,
                    title = video.title,
                    channelName = video.channelName,
                    channelId = video.channelId,
                    thumbnailUrl = video.thumbnailUrl,
                    duration = video.duration,
                    timestamp = System.currentTimeMillis(),
                    streamUrl = video.streamUrl,
                ),
            )
            neuro.onVideoInteraction(video, InteractionType.SAVED, 1.0f)
        }
    }

    fun observeIsSubscribed(channelId: String): Flow<Boolean> = dao.observeIsSubscribed(channelId)

    suspend fun toggleSubscribe(channelId: String, name: String, thumbnail: String, currentlySubscribed: Boolean, groupName: String = "All") {
        if (currentlySubscribed) {
            dao.unsubscribe(channelId)
        } else {
            dao.subscribe(SubscriptionEntity(channelId = channelId, name = name, thumbnailUrl = thumbnail, groupName = groupName))
        }
    }

    suspend fun createPlaylist(name: String, description: String = "") {
        if (name.isBlank()) return
        dao.upsertPlaylist(PlaylistEntity(id = UUID.randomUUID().toString(), name = name.trim(), description = description.trim()))
    }

    suspend fun deletePlaylist(playlistId: String) = dao.deletePlaylist(playlistId)

    suspend fun addToPlaylist(playlistId: String, video: Video) {
        ensureWatchLaterExists()
        dao.insertPlaylistItem(
            PlaylistItemEntity(
                playlistId = playlistId,
                videoId = video.id,
                title = video.title,
                channelName = video.channelName,
                channelId = video.channelId,
                thumbnailUrl = video.thumbnailUrl,
                duration = video.duration,
                isMusic = video.isMusic,
                streamUrl = video.streamUrl,
            ),
        )
        neuro.onVideoInteraction(video, InteractionType.SAVED, 1.0f)
    }

    suspend fun removeFromPlaylist(playlistId: String, videoId: String) = dao.removePlaylistItem(playlistId, videoId)

    suspend fun saveOfflineRecord(video: Video, quality: String) {
        dao.insertDownload(
            DownloadEntity(
                id = video.id,
                title = video.title,
                channelName = video.channelName,
                thumbnailUrl = video.thumbnailUrl,
                duration = video.duration,
                isMusic = video.isMusic,
                quality = quality,
                localUri = video.streamUrl.ifBlank { "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4" },
            ),
        )
        neuro.onVideoInteraction(video, InteractionType.SAVED, 1.0f)
    }

    suspend fun deleteDownload(id: String) = dao.deleteDownload(id)

    fun observeNotes(videoId: String): Flow<List<VideoNoteEntity>> = dao.observeNotesForVideo(videoId)

    suspend fun addNote(videoId: String, timestampSec: Int, text: String) {
        if (text.isBlank()) return
        dao.insertNote(VideoNoteEntity(videoId = videoId, timestampSeconds = timestampSec, text = text.trim()))
    }

    suspend fun deleteNote(noteId: Long) = dao.deleteNote(noteId)

    suspend fun importNewPipeSubscriptionsJson(jsonStr: String): Int =
        runCatching {
            val root = JSONObject(jsonStr)
            val arr = root.optJSONArray("subscriptions") ?: JSONArray()
            var count = 0
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val url = item.optString("url")
                val name = item.optString("name").ifBlank { "Creator" }
                val id = url.substringAfter("/channel/").substringBefore("/").ifBlank { "UC_np_$i" }
                dao.subscribe(SubscriptionEntity(channelId = id, name = name, thumbnailUrl = "https://picsum.photos/seed/$id/200/200"))
                count++
            }
            count
        }.getOrDefault(0)
}
