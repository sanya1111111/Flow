package io.github.aedev.flow.data.network

import io.github.aedev.flow.data.model.SponsorBlockCategories
import io.github.aedev.flow.data.model.SponsorBlockSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest

@Serializable
private data class HashedVideoSegments(
    @SerialName("videoID") val videoId: String = "",
    val segments: List<HashedFullSegment> = emptyList(),
)

@Serializable
private data class HashedFullSegment(
    val category: String = "",
    val segment: List<Float> = emptyList(),
    @SerialName("UUID") val uuid: String = "",
    val actionType: String = "skip",
)

class SponsorBlockClient(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getSegments(videoId: String): List<SponsorBlockSegment> =
        withContext(Dispatchers.IO) {
            if (videoId.isBlank()) return@withContext emptyList()
            runCatching {
                val hashPrefix = sha256Prefix(videoId)
                val url =
                    "https://sponsor.ajay.app/api/skipSegments/$hashPrefix"
                        .toHttpUrl()
                        .newBuilder()
                        .apply {
                            SponsorBlockCategories.all.forEach { addQueryParameter("category", it) }
                            addQueryParameter("actionType", "skip")
                            addQueryParameter("actionType", "mute")
                        }
                        .build()
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList()
                    val body = response.body?.string() ?: return@use emptyList()
                    val parsed = json.decodeFromString<List<HashedVideoSegments>>(body)
                    parsed
                        .firstOrNull { it.videoId == videoId }
                        ?.segments
                        ?.mapNotNull { seg ->
                            if (seg.segment.size < 2) null
                            else SponsorBlockSegment(
                                category = seg.category,
                                startSeconds = seg.segment[0],
                                endSeconds = seg.segment[1],
                                uuid = seg.uuid,
                                actionType = seg.actionType,
                            )
                        }
                        ?: emptyList()
                }
            }.getOrDefault(emptyList())
        }

    private fun sha256Prefix(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(4)
    }
}
