package io.github.aedev.flow.data.network

import io.github.aedev.flow.data.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.time.OffsetDateTime

class YouTubeRssClient(private val client: OkHttpClient) {
    suspend fun fetchChannelVideos(
        channelId: String,
        channelThumbnail: String = "",
    ): List<Video> =
        withContext(Dispatchers.IO) {
            if (!channelId.startsWith("UC")) return@withContext emptyList()
            runCatching {
                val url = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
                client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val xml = resp.body?.string() ?: return@use emptyList()
                    parseFeed(xml, channelId, channelThumbnail)
                }
            }.getOrDefault(emptyList())
        }

    fun parseFeed(
        xml: String,
        channelId: String,
        channelThumbnail: String = "",
    ): List<Video> {
        val result = mutableListOf<Video>()
        runCatching {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
            var channelName = "Creator"
            var insideEntry = false
            var videoId: String? = null
            var title: String? = null
            var thumbnail: String? = null
            var description = ""
            var publishedAt = 0L
            var viewCount = 0L
            var isShort = false

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                val tag = parser.name
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        if (tag.equals("entry", ignoreCase = true)) {
                            insideEntry = true
                            videoId = null
                            title = null
                            thumbnail = null
                            description = ""
                            publishedAt = 0L
                            viewCount = 0L
                            isShort = false
                        } else if (insideEntry) {
                            when {
                                tag.equals("videoId", ignoreCase = true) -> videoId = parser.nextText()
                                tag.equals("title", ignoreCase = true) && title == null -> title = parser.nextText()
                                tag.equals("thumbnail", ignoreCase = true) && thumbnail == null ->
                                    thumbnail = parser.getAttributeValue(null, "url")
                                tag.equals("description", ignoreCase = true) && description.isEmpty() ->
                                    description = parser.nextText()
                                tag.equals("published", ignoreCase = true) && publishedAt == 0L ->
                                    publishedAt = runCatching { OffsetDateTime.parse(parser.nextText().trim()).toInstant().toEpochMilli() }.getOrDefault(0L)
                                tag.equals("statistics", ignoreCase = true) && viewCount == 0L ->
                                    viewCount = parser.getAttributeValue(null, "views")?.toLongOrNull() ?: 0L
                                tag.equals("link", ignoreCase = true) -> {
                                    val href = parser.getAttributeValue(null, "href").orEmpty()
                                    if (href.contains("/shorts/")) isShort = true
                                }
                            }
                        } else if (tag.equals("name", ignoreCase = true)) {
                            channelName = parser.nextText().ifBlank { channelName }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (tag.equals("entry", ignoreCase = true)) {
                            insideEntry = false
                            val id = videoId
                            val t = title
                            if (!id.isNullOrBlank() && !t.isNullOrBlank()) {
                                result += Video(
                                    id = id,
                                    title = t,
                                    channelName = channelName,
                                    channelId = channelId,
                                    thumbnailUrl = thumbnail ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                    duration = if (isShort) 45 else 600,
                                    viewCount = viewCount,
                                    uploadDate = formatRelativeTime(publishedAt),
                                    timestamp = if (publishedAt > 0L) publishedAt else System.currentTimeMillis(),
                                    description = description,
                                    channelThumbnailUrl = channelThumbnail,
                                    isShort = isShort,
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        }
        return result
    }

    private fun formatRelativeTime(publishedAt: Long): String {
        if (publishedAt <= 0L) return "Recent"
        val diffHours = ((System.currentTimeMillis() - publishedAt) / 3_600_000L).coerceAtLeast(0L)
        return when {
            diffHours < 1L -> "Just now"
            diffHours < 24L -> "${diffHours}h ago"
            diffHours < 24L * 7 -> "${diffHours / 24L}d ago"
            diffHours < 24L * 30 -> "${diffHours / (24L * 7)}w ago"
            else -> "${diffHours / (24L * 30)}mo ago"
        }
    }
}
