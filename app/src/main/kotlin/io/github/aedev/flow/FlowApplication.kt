package io.github.aedev.flow

import android.app.Application
import android.content.Context
import io.github.aedev.flow.data.local.FlowDatabase
import io.github.aedev.flow.data.local.FlowPreferences
import io.github.aedev.flow.data.network.DeArrowClient
import io.github.aedev.flow.data.network.LrcLibClient
import io.github.aedev.flow.data.network.ReturnYouTubeDislikeClient
import io.github.aedev.flow.data.network.SponsorBlockClient
import io.github.aedev.flow.data.network.YouTubeClient
import io.github.aedev.flow.data.network.YouTubeRssClient
import io.github.aedev.flow.data.recommendation.FlowNeuroEngine
import io.github.aedev.flow.data.repository.FlowRepository
import io.github.aedev.flow.player.FlowPlayerManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    val okHttpClient: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

    val database: FlowDatabase = FlowDatabase.create(appContext)
    val preferences: FlowPreferences = FlowPreferences(appContext)
    val neuroEngine: FlowNeuroEngine = FlowNeuroEngine(appContext)

    private val rssClient = YouTubeRssClient(okHttpClient)
    private val youTubeClient = YouTubeClient(okHttpClient, rssClient)
    private val sponsorBlockClient = SponsorBlockClient(okHttpClient)
    private val deArrowClient = DeArrowClient(okHttpClient)
    private val rydClient = ReturnYouTubeDislikeClient(okHttpClient)
    private val lrcLibClient = LrcLibClient(okHttpClient)

    val repository: FlowRepository =
        FlowRepository(
            dao = database.flowDao(),
            youTube = youTubeClient,
            rssClient = rssClient,
            sponsorBlock = sponsorBlockClient,
            deArrow = deArrowClient,
            ryd = rydClient,
            lrcLib = lrcLibClient,
            neuro = neuroEngine,
        )

    val playerManager: FlowPlayerManager =
        FlowPlayerManager(
            context = appContext,
            okHttpClient = okHttpClient,
            onProgressSaved = { video, pos, dur ->
                appScope.launch { runCatching { repository.saveProgress(video, pos, dur) } }
            },
        )

    init {
        appScope.launch {
            runCatching { neuroEngine.initialize() }
            runCatching { repository.ensureWatchLaterExists() }
        }
        appScope.launch(Dispatchers.Main.immediate) {
            preferences.settingsFlow.collect { s ->
                playerManager.updateSettings(
                    sponsorBlockEnabled = s.sponsorBlockEnabled,
                    sponsorBlockActions = s.sponsorBlockActions,
                    eqEnabled = s.equalizerEnabled,
                    eqPresetId = s.selectedEqPresetId,
                )
            }
        }
    }
}

class FlowApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.playerManager.release()
        super.onTerminate()
    }
}
