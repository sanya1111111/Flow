package io.github.aedev.flow.data.network

import io.github.aedev.flow.data.model.LyricsEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import kotlin.math.abs

@Serializable
private data class LrcLibResult(
    val trackName: String? = null,
    val artistName: String? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
    val duration: Double? = null,
)

class LrcLibClient(private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSeconds: Int,
    ): List<LyricsEntry> =
        withContext(Dispatchers.IO) {
            val cleanArtist = artist.substringBefore(",").substringBefore("feat.").trim()
            val cleanTitle = title.replace(Regex("\\s*\\((Official|Lyric|Audio|Video).*?\\)", RegexOption.IGNORE_CASE), "").trim()

            val direct =
                runCatching {
                    val encArtist = URLEncoder.encode(cleanArtist, "UTF-8")
                    val encTitle = URLEncoder.encode(cleanTitle, "UTF-8")
                    val url =
                        if (durationSeconds > 0) {
                            "https://lrclib.net/api/get?artist_name=$encArtist&track_name=$encTitle&duration=$durationSeconds"
                        } else {
                            "https://lrclib.net/api/get?artist_name=$encArtist&track_name=$encTitle"
                        }
                    client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                        val body = if (resp.isSuccessful) resp.body?.string() else null
                        if (body != null) json.decodeFromString<LrcLibResult>(body) else null
                    }
                }.getOrNull()

            val picked =
                direct ?: runCatching {
                    val query = URLEncoder.encode("$cleanArtist $cleanTitle".trim(), "UTF-8")
                    client.newCall(Request.Builder().url("https://lrclib.net/api/search?q=$query").build()).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val body = resp.body?.string() ?: return@use null
                        val items = json.decodeFromString<List<LrcLibResult>>(body)
                        val filtered = items.filter {
                            durationSeconds <= 0 || it.duration == null || abs(it.duration - durationSeconds) <= 15
                        }
                        filtered.firstOrNull { !it.syncedLyrics.isNullOrBlank() } ?: filtered.firstOrNull()
                    }
                }.getOrNull()

            if (picked != null) {
                val synced = picked.syncedLyrics
                if (!synced.isNullOrBlank()) {
                    val parsed = parseLrc(synced)
                    if (parsed.isNotEmpty()) return@withContext parsed
                }
                val plain = picked.plainLyrics
                if (!plain.isNullOrBlank()) {
                    return@withContext plain.lines().filter { it.isNotBlank() }.mapIndexed { idx, line ->
                        LyricsEntry(time = idx * 4_000L, text = line.trim())
                    }
                }
            }
            emptyList()
        }

    companion object {
        private val TIME_TAG = Regex("\\[(\\d{1,2}):(\\d{2})[.:](\\d{2,3})\\]")

        fun parseLrc(raw: String): List<LyricsEntry> {
            val entries = mutableListOf<LyricsEntry>()
            raw.lines().forEach { line ->
                val matches = TIME_TAG.findAll(line).toList()
                if (matches.isNotEmpty()) {
                    val text = line.replace(TIME_TAG, "").trim()
                    if (text.isNotEmpty()) {
                        matches.forEach { m ->
                            val min = m.groupValues[1].toLongOrNull() ?: 0L
                            val sec = m.groupValues[2].toLongOrNull() ?: 0L
                            val fracStr = m.groupValues[3]
                            val ms =
                                if (fracStr.length == 2) (fracStr.toLongOrNull() ?: 0L) * 10L
                                else fracStr.toLongOrNull() ?: 0L
                            val totalMs = min * 60_000L + sec * 1_000L + ms
                            entries += LyricsEntry(time = totalMs, text = text)
                        }
                    }
                }
            }
            return entries.sorted()
        }
    }
}
