package io.github.aedev.flow.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class RydVotes(
    val id: String = "",
    val likes: Long = 0L,
    val dislikes: Long = 0L,
    val viewCount: Long = 0L,
)

class ReturnYouTubeDislikeClient(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getVotes(videoId: String): RydVotes? =
        withContext(Dispatchers.IO) {
            if (videoId.isBlank()) return@withContext null
            runCatching {
                val request =
                    Request.Builder()
                        .url("https://returnyoutubedislikeapi.com/votes?videoId=$videoId")
                        .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string() ?: return@use null
                    json.decodeFromString<RydVotes>(body)
                }
            }.getOrNull()
        }
}
