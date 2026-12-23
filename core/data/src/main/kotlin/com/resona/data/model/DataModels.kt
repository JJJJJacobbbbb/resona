package com.resona.data.model

import com.resona.dsp.model.EngineSnapshot
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.SpatialPosition
import com.resona.dsp.model.VoiceState
import kotlinx.serialization.Serializable

@Serializable
data class ScenePreset(
    val id: String,
    val name: String,
    val description: String = "",
    val snapshot: EngineSnapshot,
    val isBuiltIn: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class CustomSoundSource(
    val id: String,
    val name: String,
    val accentColorHex: Long = 0xFFF25A1C,
    val params: Map<String, Float> = emptyMap(),
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class FocusSessionRecord(
    val id: Long = 0L,
    val sessionType: String, // "FOCUS" or "SLEEP"
    val durationMinutes: Int,
    val sceneName: String,
    val completedAtMillis: Long
)

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT
}

data class UserPreferences(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val hasCompletedOnboarding: Boolean = false,
    val defaultFocusMinutes: Int = 25,
    val defaultBreakMinutes: Int = 5,
    val lastSceneName: String = "深夜雨夜书房",
    val lastSnapshotJson: String? = null,
    val playPauseFadeMs: Int = 500,
    val switchFadeMs: Int = 800,
    val unifiedVolumeEnabled: Boolean = true,
    val autoSwitchEnabled: Boolean = false,
    val autoSwitchIntervalMinutes: Int = 10,
    val shuffleModeEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val turntableSurroundEnabled: Boolean = true
)

/**
 * Curated, zero-asset procedural soundscapes shipped out of the box.
 */
object CuratedPresets {
    val defaults: List<ScenePreset> = listOf(
        ScenePreset(
            id = "builtin_rainy_study",
            name = "深夜雨夜书房",
            description = "窗外细雨配壁炉微火与柔和黑胶底噪",
            isBuiltIn = true,
            snapshot = EngineSnapshot(
                masterGain = 0.85f,
                spatialEnabled = true,
                voices = listOf(
                    VoiceState(
                        id = "v_rain_1",
                        type = SoundSourceType.RAIN,
                        position = SpatialPosition(-0.55f, 0.45f),
                        gain = 0.72f,
                        params = mapOf("intensity" to 0.6f, "dropletDensity" to 0.5f, "brightness" to 0.45f)
                    ),
                    VoiceState(
                        id = "v_fire_1",
                        type = SoundSourceType.FIREPLACE,
                        position = SpatialPosition(0.55f, 0.25f),
                        gain = 0.62f,
                        params = mapOf("crackle" to 0.55f, "warmth" to 0.75f)
                    ),
                    VoiceState(
                        id = "v_vinyl_1",
                        type = SoundSourceType.VINYL,
                        position = SpatialPosition(0.08f, -0.56f),
                        gain = 0.35f,
                        params = mapOf("dust" to 0.3f, "hiss" to 0.25f)
                    )
                )
            )
        ),
        ScenePreset(
            id = "builtin_deep_flow",
            name = "α波深度心流",
            description = "10Hz 双耳节拍叠加温柔布朗噪音与氛围和弦",
            isBuiltIn = true,
            snapshot = EngineSnapshot(
                masterGain = 0.80f,
                spatialEnabled = true,
                voices = listOf(
                    VoiceState(
                        id = "v_binaural_1",
                        type = SoundSourceType.BINAURAL_BEAT,
                        position = SpatialPosition(-0.46f, 0.28f),
                        gain = 0.45f,
                        params = mapOf("carrierHz" to 180f, "beatHz" to 10f)
                    ),
                    VoiceState(
                        id = "v_brown_1",
                        type = SoundSourceType.BROWN_NOISE,
                        position = SpatialPosition(0f, 0.5f),
                        gain = 0.55f,
                        params = mapOf("depth" to 0.72f)
                    ),
                    VoiceState(
                        id = "v_pad_1",
                        type = SoundSourceType.AMBIENT_PAD,
                        position = SpatialPosition(0.14f, -0.54f),
                        gain = 0.42f,
                        params = mapOf("rootFreq" to 110f, "shimmer" to 0.35f)
                    )
                )
            )
        ),
        ScenePreset(
            id = "builtin_alpine_storm",
            name = "山谷雷雨夜",
            description = "阵风穿过松林，远方低沉雷鸣与大雨交织",
            isBuiltIn = true,
            snapshot = EngineSnapshot(
                masterGain = 0.85f,
                spatialEnabled = true,
                voices = listOf(
                    VoiceState(
                        id = "v_rain_2",
                        type = SoundSourceType.RAIN,
                        position = SpatialPosition(0.06f, 0.58f),
                        gain = 0.80f,
                        params = mapOf("intensity" to 0.85f, "dropletDensity" to 0.70f, "brightness" to 0.55f)
                    ),
                    VoiceState(
                        id = "v_wind_2",
                        type = SoundSourceType.WIND,
                        position = SpatialPosition(-0.65f, 0.20f),
                        gain = 0.58f,
                        params = mapOf("gustRate" to 0.45f, "resonance" to 0.55f, "pitch" to 0.38f)
                    ),
                    VoiceState(
                        id = "v_thunder_2",
                        type = SoundSourceType.THUNDER,
                        position = SpatialPosition(0.60f, 0.70f),
                        gain = 0.85f,
                        params = mapOf("frequency" to 0.45f, "depth" to 0.80f)
                    )
                )
            )
        ),
        ScenePreset(
            id = "builtin_zen_valley",
            name = "禅意颂钵溪谷",
            description = "林间清溪与藏式颂钵泛音，适合冥想与呼吸放松",
            isBuiltIn = true,
            snapshot = EngineSnapshot(
                masterGain = 0.82f,
                spatialEnabled = true,
                voices = listOf(
                    VoiceState(
                        id = "v_stream_3",
                        type = SoundSourceType.STREAM,
                        position = SpatialPosition(-0.45f, 0.30f),
                        gain = 0.65f,
                        params = mapOf("flow" to 0.45f, "babble" to 0.65f)
                    ),
                    VoiceState(
                        id = "v_bowl_3",
                        type = SoundSourceType.SINGING_BOWL,
                        position = SpatialPosition(0.52f, 0.22f),
                        gain = 0.58f,
                        params = mapOf("baseFreq" to 174f, "strikeRate" to 0.22f, "shimmer" to 0.55f)
                    ),
                    VoiceState(
                        id = "v_wind_3",
                        type = SoundSourceType.WIND,
                        position = SpatialPosition(0.0f, 0.75f),
                        gain = 0.30f,
                        params = mapOf("gustRate" to 0.20f, "resonance" to 0.35f, "pitch" to 0.30f)
                    )
                )
            )
        ),
        ScenePreset(
            id = "builtin_midnight_coast",
            name = "午夜海岸助眠",
            description = "舒缓海浪周期叠加轻柔粉红噪音，帮助快速入眠",
            isBuiltIn = true,
            snapshot = EngineSnapshot(
                masterGain = 0.80f,
                spatialEnabled = true,
                voices = listOf(
                    VoiceState(
                        id = "v_ocean_4",
                        type = SoundSourceType.OCEAN,
                        position = SpatialPosition(0.08f, 0.54f),
                        gain = 0.82f,
                        params = mapOf("waveCycle" to 0.32f, "foam" to 0.45f)
                    ),
                    VoiceState(
                        id = "v_pink_4",
                        type = SoundSourceType.PINK_NOISE,
                        position = SpatialPosition(-0.12f, -0.56f),
                        gain = 0.28f,
                        params = mapOf("tone" to 0.35f)
                    )
                )
            )
        )
    )
}
