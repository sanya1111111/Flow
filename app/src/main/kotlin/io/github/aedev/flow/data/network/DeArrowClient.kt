package io.github.aedev.flow.data.network

import io.github.aedev.flow.data.model.DeArrowContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class DeArrowClient(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = LinkedHashMap<String, String?>(256, 0.75f, true)

    suspend fun getCleanTitle(videoId: String): String? =
        withContext(Dispatchers.IO) {
            if (videoId.isBlank()) return@withContext null
            synchronized(cache) {
                if (cache.containsKey(videoId)) return@withContext cache[videoId]
            }
            val result =
                runCatching {
                    val url =
                        "https://sponsor.ajay.app/api/branding"
                            .toHttpUrl()
                            .newBuilder()
                            .addQueryParameter("videoID", videoId)
                            .build()
                    client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val bodyStr = response.body?.string() ?: return@use null
                        val content = json.decodeFromString<DeArrowContent>(bodyStr)
                        content.titles
                            .firstOrNull { it.votes >= 0 && it.title.isNotBlank() }
                            ?.title
                            ?.replace(">", "")
                            ?.trim()
                    }
                }.getOrNull()
            synchronized(cache) {
                if (cache.size > 256) cache.remove(cache.keys.first())
                cache[videoId] = result
            }
            result
        }
}
