package io.github.aedev.flow.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.aedev.flow.data.model.FlowThemeMode
import io.github.aedev.flow.data.model.SponsorBlockAction
import io.github.aedev.flow.data.model.SponsorBlockCategories
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.flowPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "flow_preferences")

data class FlowSettingsState(
    val themeMode: FlowThemeMode = FlowThemeMode.OLED_BLACK,
    val sponsorBlockEnabled: Boolean = true,
    val sponsorBlockActions: Map<String, SponsorBlockAction> = SponsorBlockCategories.all.associateWith {
        if (it == SponsorBlockCategories.FILLER) SponsorBlockAction.SHOW_ONLY else SponsorBlockAction.SKIP
    },
    val deArrowEnabled: Boolean = true,
    val returnYouTubeDislikeEnabled: Boolean = true,
    val backgroundPlaybackEnabled: Boolean = true,
    val defaultQuality: String = "1080p",
    val playbackSpeed: Float = 1.0f,
    val captionsEnabled: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val selectedEqPresetId: String = "builtin:flat",
    val onboardingCompleted: Boolean = false,
)

class FlowPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SPONSORBLOCK_ENABLED = booleanPreferencesKey("sponsorblock_enabled")
        val DEARROW_ENABLED = booleanPreferencesKey("dearrow_enabled")
        val RYD_ENABLED = booleanPreferencesKey("ryd_enabled")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val CAPTIONS_ENABLED = booleanPreferencesKey("captions_enabled")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_ID = stringPreferencesKey("eq_preset_id")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        fun sbCategory(cat: String) = stringPreferencesKey("sb_cat_$cat")
    }

    val settingsFlow: Flow<FlowSettingsState> =
        context.flowPrefsDataStore.data.map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: FlowThemeMode.OLED_BLACK.name
            val theme = FlowThemeMode.entries.firstOrNull { it.name == themeName } ?: FlowThemeMode.OLED_BLACK
            val sbMap = SponsorBlockCategories.all.associateWith { cat ->
                val saved = prefs[Keys.sbCategory(cat)]
                SponsorBlockAction.entries.firstOrNull { it.name == saved }
                    ?: if (cat == SponsorBlockCategories.FILLER) SponsorBlockAction.SHOW_ONLY else SponsorBlockAction.SKIP
            }
            FlowSettingsState(
                themeMode = theme,
                sponsorBlockEnabled = prefs[Keys.SPONSORBLOCK_ENABLED] ?: true,
                sponsorBlockActions = sbMap,
                deArrowEnabled = prefs[Keys.DEARROW_ENABLED] ?: true,
                returnYouTubeDislikeEnabled = prefs[Keys.RYD_ENABLED] ?: true,
                backgroundPlaybackEnabled = prefs[Keys.BACKGROUND_PLAY] ?: true,
                defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: "1080p",
                playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
                captionsEnabled = prefs[Keys.CAPTIONS_ENABLED] ?: false,
                equalizerEnabled = prefs[Keys.EQ_ENABLED] ?: false,
                selectedEqPresetId = prefs[Keys.EQ_PRESET_ID] ?: "builtin:flat",
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            )
        }

    suspend fun setThemeMode(mode: FlowThemeMode) {
        context.flowPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        context.flowPrefsDataStore.edit { it[Keys.SPONSORBLOCK_ENABLED] = enabled }
    }

    suspend fun setSponsorBlockAction(category: String, action: SponsorBlockAction) {
        context.flowPrefsDataStore.edit { it[Keys.sbCategory(category)] = action.name }
    }

    suspend fun setDeArrowEnabled(enabled: Boolean) {
        context.flowPrefsDataStore.edit { it[Keys.DEARROW_ENABLED] = enabled }
    }

    suspend fun setReturnYouTubeDislikeEnabled(enabled: Boolean) {
        context.flowPrefsDataStore.edit { it[Keys.RYD_ENABLED] = enabled }
    }

    suspend fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        context.flowPrefsDataStore.edit { it[Keys.BACKGROUND_PLAY] = enabled }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.flowPrefsDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.flowPrefsDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun setCaptionsEnabled(enabled: Boolean) {
        context.flowPrefsDataStore.edit { it[Keys.CAPTIONS_ENABLED] = enabled }
    }

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        context.flowPrefsDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqPresetId(presetId: String) {
        context.flowPrefsDataStore.edit { it[Keys.EQ_PRESET_ID] = presetId }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.flowPrefsDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
