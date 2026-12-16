package io.github.aedev.flow.data.recommendation

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.aedev.flow.data.model.Video
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.sqrt

private val Context.neuroDataStore: DataStore<Preferences> by preferencesDataStore(name = "flow_neuro_brain")

enum class TimeBucket(val label: String) {
    WEEKDAY_MORNING("Weekday Morning"),
    WEEKDAY_AFTERNOON("Weekday Afternoon"),
    WEEKDAY_EVENING("Weekday Evening"),
    WEEKDAY_NIGHT("Weekday Night"),
    WEEKEND_MORNING("Weekend Morning"),
    WEEKEND_AFTERNOON("Weekend Afternoon"),
    WEEKEND_EVENING("Weekend Evening"),
    WEEKEND_NIGHT("Weekend Night"),
    ;

    companion object {
        fun current(): TimeBucket {
            val now = LocalDateTime.now()
            val isWeekend = now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY
            val h = now.hour
            return when {
                isWeekend && h in 6..11 -> WEEKEND_MORNING
                isWeekend && h in 12..17 -> WEEKEND_AFTERNOON
                isWeekend && h in 18..23 -> WEEKEND_EVENING
                isWeekend -> WEEKEND_NIGHT
                h in 6..11 -> WEEKDAY_MORNING
                h in 12..17 -> WEEKDAY_AFTERNOON
                h in 18..23 -> WEEKDAY_EVENING
                else -> WEEKDAY_NIGHT
            }
        }
    }
}

enum class InteractionType {
    CLICK,
    WATCHED,
    LIKED,
    SAVED,
    SKIPPED,
    DISLIKED,
}

enum class FlowPersona(
    val title: String,
    val description: String,
) {
    INITIATE("The Initiate", "Just getting started. Watch a few videos so Flow learns your rhythm."),
    AUDIOPHILE("The Audiophile", "Music-first listener drawn to rhythm, mixes, and sonic craft."),
    NIGHT_OWL("The Night Owl", "Most active after dark, exploring calm or thought-provoking picks."),
    BINGER("The Binger", "Long-form sessions and deep series marathons."),
    SCHOLAR("The Scholar", "Curious mind gravitating toward tutorials, science, and explainers."),
    DEEP_DIVER("The Deep Diver", "Prefers detailed 15+ minute breakdowns over quick clips."),
    SKIMMER("The Skimmer", "Fast-paced browser sampling diverse highlights and Shorts."),
    SPECIALIST("The Specialist", "Loyal to a focused set of topics and favorite creators."),
    EXPLORER("The Explorer", "Chaotic and beautiful. A bit of everything."),
}

@Serializable
data class ContentVector(
    val topics: Map<String, Double> = emptyMap(),
    val duration: Double = 0.5,
    val pacing: Double = 0.5,
    val complexity: Double = 0.5,
)

@Serializable
data class UserBrain(
    val globalVector: ContentVector = ContentVector(),
    val timeVectors: Map<String, ContentVector> = emptyMap(),
    val channelScores: Map<String, Double> = emptyMap(),
    val blockedChannels: Set<String> = emptySet(),
    val suppressedVideoIds: Set<String> = emptySet(),
    val preferredTopics: Set<String> = emptySet(),
    val totalInteractions: Int = 0,
    val consecutiveSkips: Int = 0,
    val musicInteractions: Int = 0,
    val hasCompletedOnboarding: Boolean = false,
)

data class TasteProfileSummary(
    val persona: FlowPersona,
    val maturityPercent: Int,
    val profileAxes: List<Float>, // [Pacing, Complexity, Duration, Focus, Exploration]
    val nowAxes: List<Float>,
    val topTopics: List<Pair<String, Double>>,
    val topChannels: List<Pair<String, Double>>,
    val currentTimeBucket: TimeBucket,
    val totalInteractions: Int,
)

class FlowNeuroEngine(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val brainKey = stringPreferencesKey("user_brain_json")
    private val _brain = MutableStateFlow(UserBrain())
    val brainFlow: StateFlow<UserBrain> = _brain.asStateFlow()

    suspend fun initialize() {
        val raw = context.neuroDataStore.data.first()[brainKey]
        if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<UserBrain>(raw) }
                .onSuccess { _brain.value = it }
        }
    }

    suspend fun completeOnboarding(selectedTopics: Set<String>) {
        val topicsMap = selectedTopics.associate { it.lowercase() to 0.75 }
        val updated =
            _brain.value.copy(
                preferredTopics = selectedTopics,
                hasCompletedOnboarding = true,
                globalVector = _brain.value.globalVector.copy(topics = _brain.value.globalVector.topics + topicsMap),
            )
        saveBrain(updated)
    }

    suspend fun onVideoInteraction(
        video: Video,
        type: InteractionType,
        percentWatched: Float = 0.5f,
    ) {
        val current = _brain.value
        val videoVec = extractVector(video)
        val bucket = TimeBucket.current().name
        val alpha =
            when (type) {
                InteractionType.LIKED -> 0.30
                InteractionType.SAVED -> 0.22
                InteractionType.WATCHED -> (0.12 + 0.20 * percentWatched.coerceIn(0f, 1f)).toDouble()
                InteractionType.CLICK -> 0.08
                InteractionType.SKIPPED -> -0.10
                InteractionType.DISLIKED -> -0.25
            }

        val newGlobal = adjustVector(current.globalVector, videoVec, alpha)
        val currentBucketVec = current.timeVectors[bucket] ?: current.globalVector
        val newBucketVec = adjustVector(currentBucketVec, videoVec, alpha * 1.15)
        val newTimeVectors = current.timeVectors + (bucket to newBucketVec)

        val prevChannel = current.channelScores[video.channelId] ?: 0.5
        val nextChannel = (prevChannel + alpha * 0.5).coerceIn(0.0, 1.0)
        val newChannels =
            if (video.channelId.isNotBlank()) current.channelScores + (video.channelId to nextChannel)
            else current.channelScores

        val newSkips = if (type == InteractionType.SKIPPED) current.consecutiveSkips + 1 else 0
        val newMusic = if (video.isMusic && alpha > 0) current.musicInteractions + 1 else current.musicInteractions

        val updated =
            current.copy(
                globalVector = newGlobal,
                timeVectors = newTimeVectors,
                channelScores = newChannels,
                totalInteractions = current.totalInteractions + 1,
                consecutiveSkips = newSkips,
                musicInteractions = newMusic,
            )
        saveBrain(updated)
    }

    suspend fun suppressVideo(videoId: String) {
        val current = _brain.value
        saveBrain(current.copy(suppressedVideoIds = current.suppressedVideoIds + videoId))
    }

    suspend fun blockChannel(channelId: String) {
        val current = _brain.value
        saveBrain(current.copy(blockedChannels = current.blockedChannels + channelId))
    }

    suspend fun unblockChannel(channelId: String) {
        val current = _brain.value
        saveBrain(current.copy(blockedChannels = current.blockedChannels - channelId))
    }

    fun rank(candidates: List<Video>, subscribedChannelIds: Set<String> = emptySet()): List<Video> {
        val brain = _brain.value
        val bucketVec = brain.timeVectors[TimeBucket.current().name] ?: brain.globalVector
        return candidates
            .filterNot { it.id in brain.suppressedVideoIds || it.channelId in brain.blockedChannels }
            .sortedByDescending { video ->
                scoreVideo(video, brain, bucketVec, subscribedChannelIds)
            }
    }

    fun explainRecommendation(video: Video, subscribedChannelIds: Set<String>): String {
        val brain = _brain.value
        if (video.channelId in subscribedChannelIds) return "From a channel you subscribe to"
        val channelAffinity = brain.channelScores[video.channelId] ?: 0.5
        if (channelAffinity > 0.65) return "You regularly enjoy ${video.channelName}"
        val videoTopics = extractTopics(video)
        val matched =
            videoTopics.keys
                .mapNotNull { t -> brain.globalVector.topics[t]?.let { t to it } }
                .maxByOrNull { it.second }
        if (matched != null && matched.second > 0.25) {
            return "Matches your interest in ${matched.first.replaceFirstChar { it.uppercase() }}"
        }
        if (brain.consecutiveSkips >= 3) return "Fresh topic pick to break repetition"
        return "Balanced for your ${TimeBucket.current().label.lowercase()} mood"
    }

    fun getTasteSummary(): TasteProfileSummary {
        val brain = _brain.value
        val bucket = TimeBucket.current()
        val nowVec = brain.timeVectors[bucket.name] ?: brain.globalVector
        val maturity = ((brain.totalInteractions / 30.0) * 100.0).toInt().coerceIn(8, 100)

        val topicValues = brain.globalVector.topics.values
        val focus =
            if (topicValues.size <= 1) 0.35f
            else {
                val maxTopic = topicValues.maxOrNull() ?: 0.5
                val avgTopic = topicValues.average()
                ((maxTopic - avgTopic) * 1.4).toFloat().coerceIn(0.15f, 0.95f)
            }
        val exploration = (1f - focus * 0.65f).coerceIn(0.20f, 0.95f)

        val profileAxes =
            listOf(
                brain.globalVector.pacing.toFloat().coerceIn(0.1f, 1f),
                brain.globalVector.complexity.toFloat().coerceIn(0.1f, 1f),
                brain.globalVector.duration.toFloat().coerceIn(0.1f, 1f),
                focus,
                exploration,
            )
        val nowAxes =
            listOf(
                nowVec.pacing.toFloat().coerceIn(0.1f, 1f),
                nowVec.complexity.toFloat().coerceIn(0.1f, 1f),
                nowVec.duration.toFloat().coerceIn(0.1f, 1f),
                (focus * 0.9f).coerceIn(0.1f, 1f),
                (exploration * 1.05f).coerceIn(0.1f, 1f),
            )

        val persona = determinePersona(brain, bucket, focus)
        val topTopics = brain.globalVector.topics.entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }
        val topChannels = brain.channelScores.entries.sortedByDescending { it.value }.take(6).map { it.key to it.value }

        return TasteProfileSummary(
            persona = persona,
            maturityPercent = maturity,
            profileAxes = profileAxes,
            nowAxes = nowAxes,
            topTopics = topTopics,
            topChannels = topChannels,
            currentTimeBucket = bucket,
            totalInteractions = brain.totalInteractions,
        )
    }

    fun exportBrainJson(): String = json.encodeToString(_brain.value)

    suspend fun importBrainJson(raw: String): Boolean =
        runCatching {
            val decoded = json.decodeFromString<UserBrain>(raw)
            saveBrain(decoded)
            true
        }.getOrDefault(false)

    suspend fun resetBrain() {
        saveBrain(UserBrain(hasCompletedOnboarding = _brain.value.hasCompletedOnboarding))
    }

    private suspend fun saveBrain(brain: UserBrain) {
        _brain.value = brain
        context.neuroDataStore.edit { it[brainKey] = json.encodeToString(brain) }
    }

    private fun determinePersona(brain: UserBrain, bucket: TimeBucket, focus: Float): FlowPersona =
        when {
            brain.totalInteractions < 3 && brain.preferredTopics.isEmpty() -> FlowPersona.INITIATE
            brain.musicInteractions > brain.totalInteractions * 0.5 -> FlowPersona.AUDIOPHILE
            bucket == TimeBucket.WEEKDAY_NIGHT || bucket == TimeBucket.WEEKEND_NIGHT -> FlowPersona.NIGHT_OWL
            brain.globalVector.complexity > 0.68 -> FlowPersona.SCHOLAR
            brain.globalVector.duration > 0.72 -> FlowPersona.DEEP_DIVER
            brain.globalVector.pacing > 0.72 -> FlowPersona.SKIMMER
            focus > 0.65f -> FlowPersona.SPECIALIST
            brain.totalInteractions >= 12 -> FlowPersona.BINGER
            else -> FlowPersona.EXPLORER
        }

    private fun scoreVideo(
        video: Video,
        brain: UserBrain,
        bucketVec: ContentVector,
        subscribedChannelIds: Set<String>,
    ): Double {
        val videoVec = extractVector(video)
        val topicCosine = cosineSimilarity(brain.globalVector.topics, videoVec.topics)
        val timeCosine = cosineSimilarity(bucketVec.topics, videoVec.topics)
        val durationFit = 1.0 - abs(brain.globalVector.duration - videoVec.duration)
        val channelBoost = (brain.channelScores[video.channelId] ?: 0.5) * 0.35
        val subBoost = if (video.channelId in subscribedChannelIds) 0.18 else 0.0
        val engagementBoost =
            if (video.viewCount > 0) (video.likeCount.toDouble() / video.viewCount).coerceIn(0.0, 0.12)
            else 0.04
        return topicCosine * 0.45 + timeCosine * 0.25 + durationFit * 0.15 + channelBoost + subBoost + engagementBoost
    }

    private fun extractVector(video: Video): ContentVector {
        val topics = extractTopics(video)
        val durNorm = (video.duration / 1800.0).coerceIn(0.05, 1.0)
        val pacing = if (video.isShort || video.duration in 1..180) 0.85 else (1.0 - durNorm * 0.6).coerceIn(0.2, 0.9)
        val lower = video.title.lowercase()
        val complexity =
            if (lower.contains("architecture") || lower.contains("science") || lower.contains("breakdown") || lower.contains("vector") || video.duration > 700) 0.78
            else 0.42
        return ContentVector(topics = topics, duration = durNorm, pacing = pacing, complexity = complexity)
    }

    private fun extractTopics(video: Video): Map<String, Double> {
        val tokens = mutableMapOf<String, Double>()
        video.category?.lowercase()?.takeIf { it.isNotBlank() }?.let { tokens[it] = 1.0 }
        video.tags.forEach { tag ->
            val clean = tag.trim().lowercase()
            if (clean.length > 2) tokens[clean] = (tokens[clean] ?: 0.0) + 0.8
        }
        val stopWords = setOf("the", "and", "for", "with", "this", "that", "from", "into", "your", "how", "why")
        video.title
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 4 && it !in stopWords }
            .take(5)
            .forEach { word -> tokens[word] = (tokens[word] ?: 0.0) + 0.5 }
        return tokens
    }

    private fun adjustVector(base: ContentVector, sample: ContentVector, alpha: Double): ContentVector {
        val updatedTopics = base.topics.toMutableMap()
        sample.topics.forEach { (k, v) ->
            val current = updatedTopics[k] ?: 0.0
            val next = (current + alpha * v).coerceIn(0.0, 1.0)
            if (next < 0.03) updatedTopics.remove(k) else updatedTopics[k] = next
        }
        val step = abs(alpha).coerceIn(0.02, 0.25)
        val dir = if (alpha >= 0) 1.0 else -1.0
        fun lerpClamped(a: Double, b: Double): Double = (a + dir * step * (b - a)).coerceIn(0.05, 0.95)
        return ContentVector(
            topics = updatedTopics.entries.sortedByDescending { it.value }.take(40).associate { it.key to it.value },
            duration = lerpClamped(base.duration, sample.duration),
            pacing = lerpClamped(base.pacing, sample.pacing),
            complexity = lerpClamped(base.complexity, sample.complexity),
        )
    }

    private fun cosineSimilarity(a: Map<String, Double>, b: Map<String, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.25
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        a.forEach { (k, v) ->
            magA += v * v
            b[k]?.let { dot += v * it }
        }
        b.values.forEach { magB += it * it }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom <= 0.0) 0.0 else (dot / denom).coerceIn(0.0, 1.0)
    }
}
