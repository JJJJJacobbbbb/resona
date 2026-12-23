package com.resona.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.resona.data.model.ThemePreference
import com.resona.data.model.UserPreferences
import com.resona.dsp.model.EngineSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.resonaDataStore: DataStore<Preferences> by preferencesDataStore(name = "resona_prefs")

class UserPreferencesRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    // Ultra-fast synchronous boot mirror so cold-start frame 0 matches Dark/Light with zero flash
    private val bootPrefs = context.getSharedPreferences("resona_boot_prefs", Context.MODE_PRIVATE)

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val ONBOARDED = booleanPreferencesKey("has_completed_onboarding")
        val FOCUS_MINS = intPreferencesKey("default_focus_mins")
        val BREAK_MINS = intPreferencesKey("default_break_mins")
        val LAST_SCENE_NAME = stringPreferencesKey("last_scene_name")
        val LAST_SNAPSHOT = stringPreferencesKey("last_snapshot_json")
        val PLAY_PAUSE_FADE_MS = intPreferencesKey("play_pause_fade_ms")
        val SWITCH_FADE_MS = intPreferencesKey("switch_fade_ms")
        val UNIFIED_VOLUME = booleanPreferencesKey("unified_volume_enabled")
        val AUTO_SWITCH_ENABLED = booleanPreferencesKey("auto_switch_enabled")
        val AUTO_SWITCH_INTERVAL_MINS = intPreferencesKey("auto_switch_interval_mins")
        val SHUFFLE_MODE = booleanPreferencesKey("shuffle_mode_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val TURNTABLE_SURROUND_ENABLED = booleanPreferencesKey("turntable_surround_enabled")
    }

    fun getCachedThemeSync(): ThemePreference {
        val raw = bootPrefs.getString("theme", null)
        return raw?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
            ?: ThemePreference.SYSTEM
    }

    fun getCachedLastStageSync(): Pair<String, EngineSnapshot>? {
        val name = bootPrefs.getString("last_scene_name", null) ?: return null
        val snapJson = bootPrefs.getString("last_snapshot_json", null) ?: return null
        val snap = decodeSnapshot(snapJson) ?: return null
        return name to snap
    }

    val preferences: Flow<UserPreferences> = context.resonaDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
            ?: getCachedThemeSync()
        // Keep boot mirror synced for existing installs upgrading to this version
        val lastSceneName = prefs[Keys.LAST_SCENE_NAME] ?: "深夜雨夜书房"
        val lastSnapJson = prefs[Keys.LAST_SNAPSHOT]
        if (bootPrefs.getString("theme", null) != theme.name ||
            bootPrefs.getString("last_scene_name", null) != lastSceneName ||
            (lastSnapJson != null && bootPrefs.getString("last_snapshot_json", null) != lastSnapJson)
        ) {
            bootPrefs.edit()
                .putString("theme", theme.name)
                .putString("last_scene_name", lastSceneName)
                .apply {
                    if (lastSnapJson != null) putString("last_snapshot_json", lastSnapJson)
                }
                .apply()
        }
        UserPreferences(
            theme = theme,
            hasCompletedOnboarding = prefs[Keys.ONBOARDED] ?: false,
            defaultFocusMinutes = prefs[Keys.FOCUS_MINS] ?: 25,
            defaultBreakMinutes = prefs[Keys.BREAK_MINS] ?: 5,
            lastSceneName = prefs[Keys.LAST_SCENE_NAME] ?: "深夜雨夜书房",
            lastSnapshotJson = prefs[Keys.LAST_SNAPSHOT],
            playPauseFadeMs = (prefs[Keys.PLAY_PAUSE_FADE_MS] ?: 500).coerceIn(0, 5000),
            switchFadeMs = (prefs[Keys.SWITCH_FADE_MS] ?: 800).coerceIn(0, 5000),
            unifiedVolumeEnabled = prefs[Keys.UNIFIED_VOLUME] ?: true,
            autoSwitchEnabled = prefs[Keys.AUTO_SWITCH_ENABLED] ?: false,
            autoSwitchIntervalMinutes = (prefs[Keys.AUTO_SWITCH_INTERVAL_MINS] ?: 10).coerceIn(1, 180),
            shuffleModeEnabled = prefs[Keys.SHUFFLE_MODE] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            turntableSurroundEnabled = prefs[Keys.TURNTABLE_SURROUND_ENABLED] ?: true
        )
    }

    suspend fun setTheme(theme: ThemePreference) {
        bootPrefs.edit().putString("theme", theme.name).apply()
        context.resonaDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setPlayPauseFadeMs(ms: Int) {
        context.resonaDataStore.edit { it[Keys.PLAY_PAUSE_FADE_MS] = ms.coerceIn(0, 5000) }
    }

    suspend fun setSwitchFadeMs(ms: Int) {
        context.resonaDataStore.edit { it[Keys.SWITCH_FADE_MS] = ms.coerceIn(0, 5000) }
    }

    suspend fun setUnifiedVolumeEnabled(enabled: Boolean) {
        context.resonaDataStore.edit { it[Keys.UNIFIED_VOLUME] = enabled }
    }

    suspend fun setAutoSwitchEnabled(enabled: Boolean) {
        context.resonaDataStore.edit { it[Keys.AUTO_SWITCH_ENABLED] = enabled }
    }

    suspend fun setAutoSwitchIntervalMinutes(minutes: Int) {
        context.resonaDataStore.edit { it[Keys.AUTO_SWITCH_INTERVAL_MINS] = minutes.coerceIn(1, 180) }
    }

    suspend fun setShuffleModeEnabled(enabled: Boolean) {
        context.resonaDataStore.edit { it[Keys.SHUFFLE_MODE] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.resonaDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setTurntableSurroundEnabled(enabled: Boolean) {
        context.resonaDataStore.edit { it[Keys.TURNTABLE_SURROUND_ENABLED] = enabled }
    }

    suspend fun markOnboardingCompleted() {
        context.resonaDataStore.edit { it[Keys.ONBOARDED] = true }
    }

    suspend fun saveLastStage(sceneName: String, snapshot: EngineSnapshot) {
        val encoded = json.encodeToString(snapshot)
        bootPrefs.edit()
            .putString("last_scene_name", sceneName)
            .putString("last_snapshot_json", encoded)
            .apply()
        context.resonaDataStore.edit {
            it[Keys.LAST_SCENE_NAME] = sceneName
            it[Keys.LAST_SNAPSHOT] = encoded
        }
    }

    fun decodeSnapshot(rawJson: String?): EngineSnapshot? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<EngineSnapshot>(rawJson) }.getOrNull()
    }
}
