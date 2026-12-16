package io.github.aedev.flow.data.model

import kotlinx.serialization.Serializable

@Serializable
data class VideoChapter(
    val title: String,
    val startSeconds: Int,
)

@Serializable
data class Video(
    val id: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val thumbnailUrl: String,
    val duration: Int,
    val viewCount: Long,
    val likeCount: Long = 0L,
    val dislikeCount: Long = 0L,
    val uploadDate: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val description: String = "",
    val channelThumbnailUrl: String = "",
    val tags: List<String> = emptyList(),
    val category: String? = null,
    val isMusic: Boolean = false,
    val isLive: Boolean = false,
    val isShort: Boolean = false,
    val streamUrl: String = "",
    val audioStreamUrl: String = "",
    val chapters: List<VideoChapter> = emptyList(),
    val badges: List<String> = emptyList(),
    val watchProgressFraction: Float = 0f,
    val lastPositionMs: Long = 0L,
)

@Serializable
data class Channel(
    val id: String,
    val name: String,
    val thumbnailUrl: String,
    val bannerUrl: String = "",
    val subscriberCount: Long = 0L,
    val description: String = "",
    val handle: String = "",
    val isSubscribed: Boolean = false,
    val isVerified: Boolean = false,
    val videoCount: Int = 0,
)

@Serializable
data class Comment(
    val id: String,
    val author: String,
    val authorThumbnail: String,
    val text: String,
    val likeCount: Int,
    val publishedTime: String,
    val isPinned: Boolean = false,
    val isHearted: Boolean = false,
    val replyCount: Int = 0,
)

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val thumbnailUrl: String = "",
    val videoCount: Int = 0,
    val description: String = "",
    val videos: List<Video> = emptyList(),
    val isWatchLater: Boolean = false,
)

@Serializable
data class MusicTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val duration: Int,
    val views: Long = 0L,
    val album: String = "",
    val channelId: String = "",
    val isExplicit: Boolean = false,
    val streamUrl: String = "",
) {
    fun toVideo(): Video =
        Video(
            id = videoId,
            title = title,
            channelName = artist,
            channelId = channelId,
            thumbnailUrl = thumbnailUrl,
            duration = duration,
            viewCount = views,
            uploadDate = album,
            isMusic = true,
            streamUrl = streamUrl,
        )
}

@Serializable
data class MusicArtist(
    val id: String,
    val name: String,
    val thumbnailUrl: String,
    val monthlyListeners: String = "",
    val topTracks: List<MusicTrack> = emptyList(),
)

@Serializable
data class LyricsEntry(
    val time: Long,
    val text: String,
) : Comparable<LyricsEntry> {
    override fun compareTo(other: LyricsEntry): Int = time.compareTo(other.time)
}

@Serializable
data class SponsorBlockSegment(
    val category: String,
    val startSeconds: Float,
    val endSeconds: Float,
    val uuid: String = "",
    val actionType: String = "skip",
)

enum class SponsorBlockAction(val label: String) {
    SKIP("Auto-skip"),
    SHOW_ONLY("Show on bar"),
    OFF("Disabled"),
}

object SponsorBlockCategories {
    const val SPONSOR = "sponsor"
    const val INTRO = "intro"
    const val OUTRO = "outro"
    const val SELF_PROMO = "selfpromo"
    const val INTERACTION = "interaction"
    const val MUSIC_OFF_TOPIC = "music_offtopic"
    const val FILLER = "filler"

    val all: List<String> = listOf(SPONSOR, INTRO, OUTRO, SELF_PROMO, INTERACTION, MUSIC_OFF_TOPIC, FILLER)

    fun displayName(category: String): String =
        when (category) {
            SPONSOR -> "Sponsor"
            INTRO -> "Intro / Intermission"
            OUTRO -> "Outro / Credits"
            SELF_PROMO -> "Self-Promotion"
            INTERACTION -> "Like & Subscribe Reminder"
            MUSIC_OFF_TOPIC -> "Non-Music Section"
            FILLER -> "Filler / Tangent"
            else -> category.replaceFirstChar { it.uppercase() }
        }
}

@Serializable
data class DeArrowTitle(
    val title: String = "",
    val votes: Int = 0,
    val locked: Boolean = false,
)

@Serializable
data class DeArrowThumbnail(
    val timestamp: Double? = null,
    val votes: Int = 0,
)

@Serializable
data class DeArrowContent(
    val titles: List<DeArrowTitle> = emptyList(),
    val thumbnails: List<DeArrowThumbnail> = emptyList(),
)

@Serializable
data class SubscriptionGroup(
    val id: String,
    val name: String,
    val channelIds: Set<String> = emptySet(),
)

enum class SearchFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    CHANNELS("Channels"),
    PLAYLISTS("Playlists"),
}

enum class FlowThemeMode(val displayName: String) {
    OLED_BLACK("OLED Black"),
    DARK("Dark"),
    LIGHT("Light"),
    OCEAN_BLUE("Ocean Blue"),
    FOREST_GREEN("Forest Green"),
    SUNSET_ORANGE("Sunset Orange"),
    PURPLE_NEBULA("Purple Nebula"),
    MIDNIGHT_BLACK("Midnight Black"),
    ROSE_GOLD("Rose Gold"),
    ARCTIC_ICE("Arctic Ice"),
    CRIMSON_RED("Crimson Red"),
}

fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "0:00"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatMillis(ms: Long): String = formatDuration((ms / 1000L).toInt().coerceAtLeast(0))

fun formatCompactCount(count: Long): String {
    if (count < 1_000L) return count.toString()
    if (count < 1_000_000L) return "%.1fK".format(count / 1_000.0).replace(".0K", "K")
    if (count < 1_000_000_000L) return "%.1fM".format(count / 1_000_000.0).replace(".0M", "M")
    return "%.1fB".format(count / 1_000_000_000.0).replace(".0B", "B")
}
