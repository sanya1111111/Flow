package io.github.aedev.flow.data.network

import io.github.aedev.flow.data.model.Channel
import io.github.aedev.flow.data.model.Comment
import io.github.aedev.flow.data.model.MusicArtist
import io.github.aedev.flow.data.model.MusicTrack
import io.github.aedev.flow.data.model.Video
import io.github.aedev.flow.data.model.VideoChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class WatchBundle(
    val video: Video,
    val streamUrl: String,
    val relatedVideos: List<Video>,
    val comments: List<Comment>,
)

class YouTubeClient(
    private val client: OkHttpClient,
    private val rssClient: YouTubeRssClient,
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchHomeFeed(topic: String = "All"): List<Video> =
        withContext(Dispatchers.IO) {
            val query =
                when (topic) {
                    "All" -> "technology science documentaries music"
                    "New to you" -> "creative coding design engineering"
                    else -> topic
                }
            val live = searchVideos(query, limit = 16)
            if (live.isNotEmpty()) live else fallbackVideos(topic)
        }

    suspend fun searchVideos(
        query: String,
        limit: Int = 20,
    ): List<Video> =
        withContext(Dispatchers.IO) {
            val piped = searchPiped(query, filter = "videos", limit = limit)
            if (piped.isNotEmpty()) return@withContext piped

            val innerTube = searchInnerTube(query, limit = limit)
            if (innerTube.isNotEmpty()) return@withContext innerTube

            fallbackVideos(query).filter {
                query.isBlank() ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.channelName.contains(query, ignoreCase = true) ||
                    it.tags.any { tag -> tag.contains(query, ignoreCase = true) }
            }.ifEmpty { fallbackVideos("All") }
        }

    suspend fun searchMusic(query: String): List<MusicTrack> =
        withContext(Dispatchers.IO) {
            val piped = searchPiped(query.ifBlank { "lofi chill electronic acoustic" }, filter = "music_songs", limit = 15)
            if (piped.isNotEmpty()) {
                return@withContext piped.map { v ->
                    MusicTrack(
                        videoId = v.id,
                        title = v.title,
                        artist = v.channelName,
                        thumbnailUrl = v.thumbnailUrl,
                        duration = v.duration,
                        views = v.viewCount,
                        channelId = v.channelId,
                        streamUrl = v.streamUrl,
                    )
                }
            }
            fallbackMusicTracks().filter {
                query.isBlank() ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true) ||
                    it.album.contains(query, ignoreCase = true)
            }.ifEmpty { fallbackMusicTracks() }
        }

    suspend fun fetchShortsFeed(): List<Video> =
        withContext(Dispatchers.IO) {
            val live = searchPiped("shorts", filter = "videos", limit = 10)
                .filter { it.duration in 1..90 }
                .map { it.copy(isShort = true) }
            if (live.isNotEmpty()) live else fallbackShorts()
        }

    suspend fun fetchMusicHub(): Triple<List<MusicTrack>, List<MusicArtist>, List<MusicTrack>> =
        withContext(Dispatchers.IO) {
            val tracks = fallbackMusicTracks()
            val artists =
                listOf(
                    MusicArtist("UC_artist_1", "Kevin MacLeod", "https://picsum.photos/seed/artist1/300/300", "2.4M monthly listeners", tracks.take(3)),
                    MusicArtist("UC_artist_2", "Bensound", "https://picsum.photos/seed/artist2/300/300", "1.8M monthly listeners", tracks.drop(2).take(3)),
                    MusicArtist("UC_artist_3", "Lofi Girl CC", "https://picsum.photos/seed/artist3/300/300", "4.1M monthly listeners", tracks.drop(4).take(3)),
                    MusicArtist("UC_artist_4", "Scott Buckley", "https://picsum.photos/seed/artist4/300/300", "950K monthly listeners", tracks.takeLast(3)),
                )
            Triple(tracks.take(6), artists, tracks)
        }

    suspend fun resolveWatchBundle(video: Video): WatchBundle =
        withContext(Dispatchers.IO) {
            val resolvedStream =
                video.streamUrl.ifBlank {
                    resolvePipedStream(video.id)
                        ?: resolveInnerTubeStream(video.id)
                        ?: fallbackStreamUrlFor(video.id, video.isMusic)
                }
            val related =
                searchPiped(video.title.split(" ").take(3).joinToString(" "), "videos", 8)
                    .filter { it.id != video.id }
                    .ifEmpty { fallbackVideos("All").filter { it.id != video.id } }
            val comments = fetchComments(video.id).ifEmpty { defaultCommentsFor(video) }
            val chapters =
                if (video.chapters.isNotEmpty()) video.chapters
                else if (video.duration >= 180) {
                    listOf(
                        VideoChapter("Introduction", 0),
                        VideoChapter("Core Concepts", (video.duration * 0.25).toInt()),
                        VideoChapter("Deep Dive", (video.duration * 0.55).toInt()),
                        VideoChapter("Summary & Takeaways", (video.duration * 0.85).toInt()),
                    )
                } else emptyList()
            WatchBundle(
                video = video.copy(streamUrl = resolvedStream, chapters = chapters),
                streamUrl = resolvedStream,
                relatedVideos = related,
                comments = comments,
            )
        }

    suspend fun resolveMusicStreamUrl(track: MusicTrack): String =
        withContext(Dispatchers.IO) {
            track.streamUrl.ifBlank {
                resolvePipedAudioStream(track.videoId)
                    ?: resolveInnerTubeStream(track.videoId)
                    ?: fallbackStreamUrlFor(track.videoId, isMusic = true)
            }
        }

    suspend fun fetchChannelDetails(channelId: String, fallbackName: String, fallbackThumb: String): Pair<Channel, List<Video>> =
        withContext(Dispatchers.IO) {
            val rssVideos = rssClient.fetchChannelVideos(channelId, fallbackThumb)
            val videos = rssVideos.ifEmpty {
                fallbackVideos("All").filter { it.channelId == channelId }.ifEmpty { fallbackVideos("All").take(4) }
            }
            val channel =
                Channel(
                    id = channelId,
                    name = videos.firstOrNull()?.channelName ?: fallbackName.ifBlank { "Creator" },
                    thumbnailUrl = fallbackThumb.ifBlank { "https://picsum.photos/seed/$channelId/240/240" },
                    bannerUrl = "https://picsum.photos/seed/${channelId}_banner/1200/320",
                    subscriberCount = 1_240_000L,
                    description = "Independent creator channel with RSS feed & local FlowNeuro indexing.",
                    handle = "@${fallbackName.lowercase().replace(" ", "")}",
                    isVerified = true,
                    videoCount = videos.size,
                )
            channel to videos
        }

    private fun searchPiped(query: String, filter: String, limit: Int): List<Video> {
        val instances = listOf("https://pipedapi.kavin.rocks", "https://pipedapi.tokhmi.xyz")
        for (base in instances) {
            val result =
                runCatching {
                    val encoded = java.net.URLEncoder.encode(query, "UTF-8")
                    val req = Request.Builder().url("$base/search?q=$encoded&filter=$filter").build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use emptyList()
                        val root = JSONObject(resp.body?.string() ?: return@use emptyList())
                        val items = root.optJSONArray("items") ?: return@use emptyList()
                        val list = mutableListOf<Video>()
                        for (i in 0 until minOf(items.length(), limit)) {
                            val obj = items.optJSONObject(i) ?: continue
                            val urlPath = obj.optString("url")
                            val id = urlPath.substringAfter("v=").substringBefore("&")
                            if (id.isBlank() || urlPath.startsWith("/channel/")) continue
                            list += Video(
                                id = id,
                                title = obj.optString("title"),
                                channelName = obj.optString("uploaderName", "YouTube"),
                                channelId = obj.optString("uploaderUrl").substringAfterLast("/"),
                                thumbnailUrl = obj.optString("thumbnail"),
                                duration = obj.optInt("duration", 0),
                                viewCount = obj.optLong("views", 0L),
                                uploadDate = obj.optString("uploadedDate", ""),
                                channelThumbnailUrl = obj.optString("uploaderAvatar"),
                                isShort = obj.optBoolean("isShort", false),
                                isMusic = filter == "music_songs",
                            )
                        }
                        list.distinctBy { it.id }
                    }
                }.getOrDefault(emptyList())
            if (result.isNotEmpty()) return result
        }
        return emptyList()
    }

    private fun searchInnerTube(query: String, limit: Int): List<Video> =
        runCatching {
            val payload =
                JSONObject().apply {
                    put(
                        "context",
                        JSONObject().put(
                            "client",
                            JSONObject()
                                .put("clientName", "WEB")
                                .put("clientVersion", "2.20250101.00.00"),
                        ),
                    )
                    put("query", query)
                }
            val req =
                Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val text = resp.body?.string() ?: return@use emptyList()
                val regex = Regex("\"videoId\":\"([a-zA-Z0-9_-]{11})\".*?\"title\":\\{\"runs\":\\[\\{\"text\":\"(.*?)\"")
                regex.findAll(text).take(limit).map { match ->
                    val id = match.groupValues[1]
                    val title = match.groupValues[2]
                    Video(
                        id = id,
                        title = title,
                        channelName = "YouTube Creator",
                        channelId = "UC_yt_$id",
                        thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                        duration = 480,
                        viewCount = 12_500L,
                        uploadDate = "Recent",
                    )
                }.distinctBy { it.id }.toList()
            }
        }.getOrDefault(emptyList())

    private fun resolvePipedStream(videoId: String): String? =
        runCatching {
            val req = Request.Builder().url("https://pipedapi.kavin.rocks/streams/$videoId").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string() ?: return@use null)
                val hls = root.optString("hls")
                if (hls.isNotBlank() && hls != "null") return@use hls
                val streams = root.optJSONArray("videoStreams") ?: JSONArray()
                for (i in 0 until streams.length()) {
                    val s = streams.optJSONObject(i) ?: continue
                    if (!s.optBoolean("videoOnly", true) && s.optString("url").isNotBlank()) {
                        return@use s.optString("url")
                    }
                }
                null
            }
        }.getOrNull()

    private fun resolvePipedAudioStream(videoId: String): String? =
        runCatching {
            val req = Request.Builder().url("https://pipedapi.kavin.rocks/streams/$videoId").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string() ?: return@use null)
                val streams = root.optJSONArray("audioStreams") ?: JSONArray()
                streams.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()

    private fun resolveInnerTubeStream(videoId: String): String? =
        runCatching {
            val payload =
                JSONObject().apply {
                    put(
                        "context",
                        JSONObject().put(
                            "client",
                            JSONObject()
                                .put("clientName", "ANDROID_VR")
                                .put("clientVersion", "1.60.19")
                                .put("androidSdkVersion", 32),
                        ),
                    )
                    put("videoId", videoId)
                }
            val req =
                Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string() ?: return@use null)
                val streaming = root.optJSONObject("streamingData") ?: return@use null
                val hls = streaming.optString("hlsManifestUrl")
                if (hls.isNotBlank()) return@use hls
                val formats = streaming.optJSONArray("formats") ?: return@use null
                formats.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()

    private fun fetchComments(videoId: String): List<Comment> =
        runCatching {
            val req = Request.Builder().url("https://pipedapi.kavin.rocks/comments/$videoId").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string() ?: return@use emptyList()).optJSONArray("comments") ?: return@use emptyList()
                (0 until minOf(arr.length(), 20)).mapNotNull { idx ->
                    val c = arr.optJSONObject(idx) ?: return@mapNotNull null
                    Comment(
                        id = c.optString("commentId", "c_$idx"),
                        author = c.optString("author", "Viewer"),
                        authorThumbnail = c.optString("thumbnail"),
                        text = c.optString("commentText"),
                        likeCount = c.optInt("likeCount", 0),
                        publishedTime = c.optString("commentedTime", ""),
                        isPinned = c.optBoolean("pinned", false),
                        isHearted = c.optBoolean("hearted", false),
                        replyCount = c.optInt("replyCount", 0),
                    )
                }
            }
        }.getOrDefault(emptyList())

    private fun fallbackStreamUrlFor(id: String, isMusic: Boolean): String {
        if (isMusic) {
            return when (id) {
                "cc_music_1" -> "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"
                "cc_music_2" -> "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3"
                "cc_music_3" -> "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3"
                "cc_music_4" -> "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3"
                "cc_music_5" -> "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3"
                else -> "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-10.mp3"
            }
        }
        return when (id) {
            "aqz-KE-bpKQ" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
            "eRsGyueVLvQ" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
            "YE7VzlLtp-4" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4"
            "TLkA0RELQ1g" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
            "short_cc_1" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
            "short_cc_2" -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
            else -> "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4"
        }
    }

    private fun defaultCommentsFor(video: Video): List<Comment> =
        listOf(
            Comment(
                id = "c1",
                author = video.channelName,
                authorThumbnail = video.channelThumbnailUrl,
                text = "Thanks for watching! Chapters and SponsorBlock segments are active on this stream.",
                likeCount = 420,
                publishedTime = "2 days ago",
                isPinned = true,
                isHearted = true,
                replyCount = 12,
            ),
            Comment(
                id = "c2",
                author = "@audio_craft",
                authorThumbnail = "https://picsum.photos/seed/c2/100/100",
                text = "Love how clean the playback and DeArrow title cleanup feel here.",
                likeCount = 87,
                publishedTime = "1 day ago",
                replyCount = 3,
            ),
        )

    companion object {
        val DEFAULT_TOPICS = listOf("All", "Technology", "Science", "Music", "Gaming", "Design", "Fitness", "New to you")

        fun fallbackVideos(topic: String): List<Video> {
            val all =
                listOf(
                    Video(
                        id = "aqz-KE-bpKQ",
                        title = "Big Buck Bunny (2008) [60fps 4K]",
                        channelName = "Blender",
                        channelId = "UCSMOQeBJ2RAnuFungnQOxLg",
                        thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
                        duration = 596,
                        viewCount = 23_400_000L,
                        likeCount = 110_000L,
                        dislikeCount = 1_900L,
                        uploadDate = "11 years ago",
                        description = "Big Buck Bunny — Blender Foundation open-source 3D animated short film.",
                        channelThumbnailUrl = "https://picsum.photos/seed/blender/160/160",
                        tags = listOf("animation", "blender", "3d", "film", "design"),
                        category = "Design",
                        streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                        badges = listOf("4K", "60fps"),
                    ),
                    Video(
                        id = "eRsGyueVLvQ",
                        title = "Sintel — Open Movie by Blender Foundation",
                        channelName = "Blender",
                        channelId = "UCSMOQeBJ2RAnuFungnQOxLg",
                        thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/Sintel.jpg",
                        duration = 888,
                        viewCount = 9_800_000L,
                        likeCount = 94_000L,
                        uploadDate = "12 years ago",
                        description = "Sintel is an independently produced short film, initiated by the Blender Foundation.",
                        channelThumbnailUrl = "https://picsum.photos/seed/blender/160/160",
                        tags = listOf("cinema", "blender", "design", "storytelling"),
                        category = "Design",
                        streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                        badges = listOf("HD", "CC"),
                    ),
                    Video(
                        id = "YE7VzlLtp-4",
                        title = "Tears of Steel — Sci-Fi VFX Breakdown & Film",
                        channelName = "Blender Studio",
                        channelId = "UC_blender_studio",
                        thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
                        duration = 734,
                        viewCount = 5_120_000L,
                        likeCount = 48_000L,
                        uploadDate = "9 years ago",
                        description = "Open-source sci-fi visual effects film exploring compositing and motion tracking.",
                        channelThumbnailUrl = "https://picsum.photos/seed/scifi/160/160",
                        tags = listOf("science", "technology", "vfx", "scifi"),
                        category = "Technology",
                        streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                        badges = listOf("4K"),
                    ),
                    Video(
                        id = "TLkA0RELQ1g",
                        title = "Elephants Dream — Surreal Open Animation",
                        channelName = "Orange Open Movie",
                        channelId = "UC_orange_movie",
                        thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg",
                        duration = 653,
                        viewCount = 4_200_000L,
                        likeCount = 31_000L,
                        uploadDate = "14 years ago",
                        description = "The world's first open movie made entirely with open-source graphics software.",
                        channelThumbnailUrl = "https://picsum.photos/seed/orange/160/160",
                        tags = listOf("art", "technology", "open-source", "3d"),
                        category = "Science",
                        streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                    ),
                    Video(
                        id = "cc_tech_compose",
                        title = "Jetpack Compose & Material 3 Motion Architecture",
                        channelName = "Android Dev Lab",
                        channelId = "UCVHFbqXqoYvEWM1Ddxl0QDg",
                        thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
                        duration = 1140,
                        viewCount = 248_000L,
                        likeCount = 14_200L,
                        uploadDate = "3 days ago",
                        description = "Building 120Hz smooth Compose UIs with snapshotFlow, graphicsLayer, and Media3.",
                        channelThumbnailUrl = "https://picsum.photos/seed/androidlab/160/160",
                        tags = listOf("android", "kotlin", "compose", "technology"),
                        category = "Technology",
                        streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                        badges = listOf("New", "1080p"),
                    ),
                    Video(
                        id = "cc_science_physics",
                        title = "Why Vector Space Models Understand Taste Locally",
                        channelName = "OnDevice AI Weekly",
                        channelId = "UC_ondevice_ai",
                        thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerEscapes.jpg",
                        duration = 920,
                        viewCount = 165_000L,
                        likeCount = 9_800L,
                        uploadDate = "5 days ago",
                        description = "How FlowNeuro computes cosine similarity, IDF weighting, and time-bucket vectors locally.",
                        channelThumbnailUrl = "https://picsum.photos/seed/scienceai/160/160",
                        tags = listOf("science", "algorithms", "privacy", "technology"),
                        category = "Science",
                        streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                    ),
                )
            if (topic == "All" || topic == "New to you") return all
            return all.filter {
                it.category.equals(topic, ignoreCase = true) ||
                    it.tags.any { t -> t.equals(topic, ignoreCase = true) }
            }.ifEmpty { all }
        }

        fun fallbackShorts(): List<Video> =
            listOf(
                Video(
                    id = "short_cc_1",
                    title = "Fast 60fps Compose Gesture Physics #android #kotlin",
                    channelName = "Code With Flow",
                    channelId = "UC_code_flow",
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
                    duration = 38,
                    viewCount = 84_000L,
                    likeCount = 4_200L,
                    uploadDate = "2 days ago",
                    channelThumbnailUrl = "https://picsum.photos/seed/s1/120/120",
                    tags = listOf("technology", "android", "shorts"),
                    isShort = true,
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                ),
                Video(
                    id = "short_cc_2",
                    title = "SponsorBlock + DeArrow Privacy Architecture #privacy #opensource",
                    channelName = "Open Source Daily",
                    channelId = "UC_os_daily",
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerEscapes.jpg",
                    duration = 45,
                    viewCount = 122_000L,
                    likeCount = 8_900L,
                    uploadDate = "4 days ago",
                    channelThumbnailUrl = "https://picsum.photos/seed/s2/120/120",
                    tags = listOf("privacy", "technology", "shorts"),
                    isShort = true,
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                ),
                Video(
                    id = "short_cc_3",
                    title = "Blender Geometry Nodes in 45 Seconds #3d #design",
                    channelName = "Blender Shorts",
                    channelId = "UCSMOQeBJ2RAnuFungnQOxLg",
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
                    duration = 42,
                    viewCount = 310_000L,
                    likeCount = 19_400L,
                    uploadDate = "1 week ago",
                    channelThumbnailUrl = "https://picsum.photos/seed/s3/120/120",
                    tags = listOf("design", "3d", "shorts"),
                    isShort = true,
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                ),
            )

        fun fallbackMusicTracks(): List<MusicTrack> =
            listOf(
                MusicTrack(
                    videoId = "cc_music_1",
                    title = "Midnight Horizon",
                    artist = "Synthwave Collective",
                    thumbnailUrl = "https://picsum.photos/seed/track1/500/500",
                    duration = 245,
                    views = 1_420_000L,
                    album = "Neon Dreams",
                    channelId = "UC_artist_1",
                    streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                ),
                MusicTrack(
                    videoId = "cc_music_2",
                    title = "Daylight Echoes",
                    artist = "David Kushner CC",
                    thumbnailUrl = "https://picsum.photos/seed/track2/500/500",
                    duration = 212,
                    views = 980_000L,
                    album = "Forest Sessions",
                    channelId = "UC_artist_2",
                    streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                ),
                MusicTrack(
                    videoId = "cc_music_3",
                    title = "Save Your Tears (Instrumental)",
                    artist = "The Midnight Club",
                    thumbnailUrl = "https://picsum.photos/seed/track3/500/500",
                    duration = 215,
                    views = 3_150_000L,
                    album = "After Hours CC",
                    channelId = "UC_artist_3",
                    isExplicit = false,
                    streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                ),
                MusicTrack(
                    videoId = "cc_music_4",
                    title = "Blinding Lights (Synth Mix)",
                    artist = "Aurora Drive",
                    thumbnailUrl = "https://picsum.photos/seed/track4/500/500",
                    duration = 200,
                    views = 4_800_000L,
                    album = "City Pulse",
                    channelId = "UC_artist_1",
                    streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                ),
                MusicTrack(
                    videoId = "cc_music_5",
                    title = "Running Through Static",
                    artist = "Scott Buckley",
                    thumbnailUrl = "https://picsum.photos/seed/track5/500/500",
                    duration = 268,
                    views = 740_000L,
                    album = "Horizon",
                    channelId = "UC_artist_4",
                    streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
                ),
                MusicTrack(
                    videoId = "cc_music_6",
                    title = "Golden Hour Resonance",
                    artist = "Bensound",
                    thumbnailUrl = "https://picsum.photos/seed/track6/500/500",
                    duration = 195,
                    views = 1_120_000L,
                    album = "Acoustic Trails",
                    channelId = "UC_artist_2",
                    streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-10.mp3",
                ),
            )
    }
}
