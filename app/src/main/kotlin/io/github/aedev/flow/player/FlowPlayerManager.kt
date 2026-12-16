package io.github.aedev.flow.player

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import io.github.aedev.flow.data.audio.EqEngine
import io.github.aedev.flow.data.model.MusicTrack
import io.github.aedev.flow.data.model.SponsorBlockAction
import io.github.aedev.flow.data.model.SponsorBlockCategories
import io.github.aedev.flow.data.model.SponsorBlockSegment
import io.github.aedev.flow.data.model.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

enum class PlaybackKind { NONE, VIDEO, MUSIC }

enum class RepeatMode { OFF, ALL, ONE }

data class PlayerUiState(
    val kind: PlaybackKind = PlaybackKind.NONE,
    val currentVideo: Video? = null,
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sponsorSegments: List<SponsorBlockSegment> = emptyList(),
    val lastSkippedLabel: String? = null,
    val selectedQuality: String = "1080p",
)

@OptIn(UnstableApi::class)
class FlowPlayerManager(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val onProgressSaved: (Video, Long, Long) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val eqEngine = EqEngine()
    private val skippedSegmentIds = mutableSetOf<String>()

    private var eqEnabled = false
    private var eqPresetId = "builtin:flat"
    private var sponsorBlockEnabled = true
    private var sponsorBlockActions: Map<String, SponsorBlockAction> = emptyMap()

    private var _exoPlayer: ExoPlayer? = null
    val exoPlayer: ExoPlayer
        get() {
            val existing = _exoPlayer
            if (existing != null) return existing
            val created =
                ExoPlayer.Builder(context)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(okHttpClient)))
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                            .setUsage(C.USAGE_MEDIA)
                            .build(),
                        true,
                    )
                    .build()
            created.addListener(
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                        if (isPlaying) startTicker() else stopTicker()
                        saveCurrentProgress()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        _state.update {
                            it.copy(
                                isBuffering = playbackState == Player.STATE_BUFFERING,
                                durationMs = created.duration.coerceAtLeast(0L),
                            )
                        }
                        if (playbackState == Player.STATE_READY) {
                            eqEngine.attach(created.audioSessionId, eqEnabled, eqPresetId)
                        } else if (playbackState == Player.STATE_ENDED) {
                            handleTrackEnded()
                        }
                    }
                },
            )
            created.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
            _exoPlayer = created
            return created
        }

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var positionTickerJob: Job? = null

    fun updateSettings(
        sponsorBlockEnabled: Boolean,
        sponsorBlockActions: Map<String, SponsorBlockAction>,
        eqEnabled: Boolean,
        eqPresetId: String,
    ) {
        this.sponsorBlockEnabled = sponsorBlockEnabled
        this.sponsorBlockActions = sponsorBlockActions
        this.eqEnabled = eqEnabled
        this.eqPresetId = eqPresetId
        val activePlayer = _exoPlayer ?: return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            eqEngine.attach(activePlayer.audioSessionId, eqEnabled, eqPresetId)
        } else {
            scope.launch {
                _exoPlayer?.let { eqEngine.attach(it.audioSessionId, eqEnabled, eqPresetId) }
            }
        }
    }

    fun playVideo(video: Video, streamUrl: String, resumeMs: Long = 0L, segments: List<SponsorBlockSegment> = emptyList()) {
        if (streamUrl.isBlank()) return
        skippedSegmentIds.clear()
        val item =
            MediaItem.Builder()
                .setMediaId(video.id)
                .setUri(streamUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(video.title)
                        .setArtist(video.channelName)
                        .build(),
                )
                .build()
        _state.update {
            it.copy(
                kind = PlaybackKind.VIDEO,
                currentVideo = video.copy(streamUrl = streamUrl),
                currentTrack = null,
                positionMs = resumeMs,
                durationMs = video.duration * 1000L,
                sponsorSegments = segments,
                lastSkippedLabel = null,
            )
        }
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        if (resumeMs > 3_000L) exoPlayer.seekTo(resumeMs)
        exoPlayer.playWhenReady = true
    }

    fun updateSponsorSegments(segments: List<SponsorBlockSegment>) {
        _state.update { it.copy(sponsorSegments = segments) }
    }

    fun playMusicQueue(tracks: List<MusicTrack>, startIndex: Int, resolvedStreamUrl: String) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        val track = tracks[index]
        startBackgroundService()
        val item =
            MediaItem.Builder()
                .setMediaId(track.videoId)
                .setUri(resolvedStreamUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .build(),
                )
                .build()
        _state.update {
            it.copy(
                kind = PlaybackKind.MUSIC,
                currentTrack = track.copy(streamUrl = resolvedStreamUrl),
                currentVideo = null,
                queue = tracks,
                queueIndex = index,
                positionMs = 0L,
                durationMs = track.duration * 1000L,
                sponsorSegments = emptyList(),
                lastSkippedLabel = null,
            )
        }
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekRelative(deltaMs: Long) {
        val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
        seekTo(target)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.0f)
        _exoPlayer?.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setQualityLabel(quality: String) {
        _state.update { it.copy(selectedQuality = quality) }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next =
                when (it.repeatMode) {
                    RepeatMode.OFF -> RepeatMode.ALL
                    RepeatMode.ALL -> RepeatMode.ONE
                    RepeatMode.ONE -> RepeatMode.OFF
                }
            it.copy(repeatMode = next)
        }
    }

    fun skipNext(resolveUrl: suspend (MusicTrack) -> String) {
        val s = _state.value
        if (s.kind != PlaybackKind.MUSIC || s.queue.isEmpty()) return
        val nextIndex =
            if (s.shuffleEnabled && s.queue.size > 1) {
                (s.queue.indices - s.queueIndex).random()
            } else if (s.queueIndex + 1 < s.queue.size) {
                s.queueIndex + 1
            } else if (s.repeatMode == RepeatMode.ALL) {
                0
            } else {
                return
            }
        val nextTrack = s.queue[nextIndex]
        scope.launch {
            val url = resolveUrl(nextTrack)
            playMusicQueue(s.queue, nextIndex, url)
        }
    }

    fun skipPrevious(resolveUrl: suspend (MusicTrack) -> String) {
        val s = _state.value
        if (s.kind != PlaybackKind.MUSIC || s.queue.isEmpty()) return
        if (exoPlayer.currentPosition > 3_000L) {
            seekTo(0L)
            return
        }
        val prevIndex = if (s.queueIndex > 0) s.queueIndex - 1 else s.queue.lastIndex
        val prevTrack = s.queue[prevIndex]
        scope.launch {
            val url = resolveUrl(prevTrack)
            playMusicQueue(s.queue, prevIndex, url)
        }
    }

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        _state.update { state ->
            if (fromIndex !in state.queue.indices || toIndex !in state.queue.indices) return@update state
            val mutable = state.queue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            val updatedIdx =
                when (state.queueIndex) {
                    fromIndex -> toIndex
                    in (minOf(fromIndex, toIndex)..maxOf(fromIndex, toIndex)) ->
                        if (fromIndex < toIndex) state.queueIndex - 1 else state.queueIndex + 1
                    else -> state.queueIndex
                }
            state.copy(queue = mutable, queueIndex = updatedIdx)
        }
    }

    fun clearSkippedBanner() {
        _state.update { it.copy(lastSkippedLabel = null) }
    }

    fun stopPlayback() {
        saveCurrentProgress()
        _exoPlayer?.stop()
        _state.update { PlayerUiState() }
    }

    private fun handleTrackEnded() {
        val s = _state.value
        if (s.kind == PlaybackKind.MUSIC) {
            if (s.repeatMode == RepeatMode.ONE) {
                exoPlayer.seekTo(0L)
                exoPlayer.play()
            } else if (s.queue.isNotEmpty() && (s.queueIndex + 1 < s.queue.size || s.repeatMode == RepeatMode.ALL)) {
                skipNext { it.streamUrl.ifBlank { "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3" } }
            }
        }
    }

    private fun startTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob =
            scope.launch {
                while (true) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    checkSponsorBlock(pos)
                    delay(350L)
                }
            }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun checkSponsorBlock(posMs: Long) {
        if (!sponsorBlockEnabled) return
        val s = _state.value
        if (s.kind != PlaybackKind.VIDEO || s.sponsorSegments.isEmpty()) return
        val posSec = posMs / 1000f
        for (seg in s.sponsorSegments) {
            val action = sponsorBlockActions[seg.category] ?: SponsorBlockAction.SKIP
            if (action == SponsorBlockAction.SKIP &&
                posSec >= seg.startSeconds &&
                posSec < seg.endSeconds - 0.5f &&
                seg.uuid !in skippedSegmentIds
            ) {
                skippedSegmentIds += seg.uuid
                exoPlayer.seekTo((seg.endSeconds * 1000f).toLong())
                _state.update { it.copy(lastSkippedLabel = SponsorBlockCategories.displayName(seg.category)) }
                break
            }
        }
    }

    private fun saveCurrentProgress() {
        val player = _exoPlayer ?: return
        val s = _state.value
        val video = s.currentVideo ?: s.currentTrack?.toVideo() ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.coerceAtLeast(video.duration * 1000L)
        if (pos > 1_000L) {
            onProgressSaved(video, pos, dur)
        }
    }

    private fun startBackgroundService() {
        runCatching {
            val intent = Intent(context, FlowPlaybackService::class.java)
            context.startService(intent)
        }
    }

    fun release() {
        stopTicker()
        eqEngine.release()
        _exoPlayer?.release()
        _exoPlayer = null
    }
}
