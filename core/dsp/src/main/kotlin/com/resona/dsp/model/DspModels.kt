package com.resona.dsp.model

import kotlinx.serialization.Serializable
import kotlin.math.hypot

/**
 * Semantic grouping of procedural sound sources for UI browsing and presets.
 */
@Serializable
enum class SoundCategory {
    WEATHER,
    NATURE,
    NOISE,
    ACOUSTIC,
    BRAINWAVE,
    CUSTOM
}

/**
 * Declarative metadata for a single tunable DSP parameter.
 * Allows UI controls ("DSP Lab") to be driven dynamically without hardcoding per-source widgets.
 */
data class ParameterSpec(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    val defaultValue: Float,
    val unit: String = ""
) {
    fun clamp(value: Float): Float = value.coerceIn(min, max)
}

/**
 * Built-in 100% procedural sound sources.
 */
@Serializable
enum class SoundSourceType(
    val id: String,
    val displayName: String,
    val category: SoundCategory,
    val accentColorHex: Long,
    val isNativeStereo: Boolean = false,
    val parameterSpecs: List<ParameterSpec>
) {
    RAIN(
        id = "rain",
        displayName = "细雨",
        category = SoundCategory.WEATHER,
        accentColorHex = 0xFF4FC3F7,
        parameterSpecs = listOf(
            ParameterSpec("intensity", "雨势强度", 0.1f, 1.0f, 0.55f),
            ParameterSpec("dropletDensity", "雨滴密度", 0.0f, 1.0f, 0.45f),
            ParameterSpec("brightness", "明亮度", 0.1f, 1.0f, 0.50f)
        )
    ),
    WIND(
        id = "wind",
        displayName = "山风",
        category = SoundCategory.WEATHER,
        accentColorHex = 0xFF81C784,
        parameterSpecs = listOf(
            ParameterSpec("gustRate", "阵风频率", 0.05f, 1.0f, 0.30f),
            ParameterSpec("resonance", "风声共鸣", 0.1f, 1.0f, 0.55f),
            ParameterSpec("pitch", "风道音高", 0.1f, 1.0f, 0.40f)
        )
    ),
    THUNDER(
        id = "thunder",
        displayName = "远雷",
        category = SoundCategory.WEATHER,
        accentColorHex = 0xFF9575CD,
        parameterSpecs = listOf(
            ParameterSpec("frequency", "雷鸣频次", 0.05f, 1.0f, 0.30f),
            ParameterSpec("depth", "低频下潜", 0.2f, 1.0f, 0.70f)
        )
    ),
    OCEAN(
        id = "ocean",
        displayName = "海浪",
        category = SoundCategory.NATURE,
        accentColorHex = 0xFF26C6DA,
        parameterSpecs = listOf(
            ParameterSpec("waveCycle", "浪潮周期", 0.1f, 1.0f, 0.45f),
            ParameterSpec("foam", "浪花质感", 0.0f, 1.0f, 0.50f)
        )
    ),
    FIREPLACE(
        id = "fireplace",
        displayName = "壁炉",
        category = SoundCategory.NATURE,
        accentColorHex = 0xFFFF8A65,
        parameterSpecs = listOf(
            ParameterSpec("crackle", "木柴噼啪", 0.0f, 1.0f, 0.60f),
            ParameterSpec("warmth", "炉火暖度", 0.2f, 1.0f, 0.70f)
        )
    ),
    STREAM(
        id = "stream",
        displayName = "溪流",
        category = SoundCategory.NATURE,
        accentColorHex = 0xFF4DD0E1,
        parameterSpecs = listOf(
            ParameterSpec("flow", "流速", 0.1f, 1.0f, 0.50f),
            ParameterSpec("babble", "水花冒泡", 0.1f, 1.0f, 0.60f)
        )
    ),
    WHITE_NOISE(
        id = "white_noise",
        displayName = "白噪音",
        category = SoundCategory.NOISE,
        accentColorHex = 0xFFE0E0E0,
        parameterSpecs = listOf(
            ParameterSpec("tone", "高低频倾斜", 0.0f, 1.0f, 0.50f)
        )
    ),
    PINK_NOISE(
        id = "pink_noise",
        displayName = "粉红噪音",
        category = SoundCategory.NOISE,
        accentColorHex = 0xFFF48FB1,
        parameterSpecs = listOf(
            ParameterSpec("tone", "高频柔化", 0.0f, 1.0f, 0.50f)
        )
    ),
    BROWN_NOISE(
        id = "brown_noise",
        displayName = "布朗噪音",
        category = SoundCategory.NOISE,
        accentColorHex = 0xFFA1887F,
        parameterSpecs = listOf(
            ParameterSpec("depth", "低频厚度", 0.1f, 1.0f, 0.60f)
        )
    ),
    VINYL(
        id = "vinyl",
        displayName = "黑胶底噪",
        category = SoundCategory.ACOUSTIC,
        accentColorHex = 0xFFFFD54F,
        parameterSpecs = listOf(
            ParameterSpec("dust", "灰尘爆音", 0.0f, 1.0f, 0.40f),
            ParameterSpec("hiss", "磁带暖噪", 0.0f, 1.0f, 0.35f)
        )
    ),
    SINGING_BOWL(
        id = "singing_bowl",
        displayName = "藏式颂钵",
        category = SoundCategory.ACOUSTIC,
        accentColorHex = 0xFFFFB74D,
        parameterSpecs = listOf(
            ParameterSpec("baseFreq", "基频", 110f, 440f, 174f, "Hz"),
            ParameterSpec("strikeRate", "轻敲频率", 0.05f, 1.0f, 0.25f),
            ParameterSpec("shimmer", "泛音闪烁", 0.0f, 1.0f, 0.50f)
        )
    ),
    AMBIENT_PAD(
        id = "ambient_pad",
        displayName = "氛围和弦",
        category = SoundCategory.ACOUSTIC,
        accentColorHex = 0xFF7986CB,
        parameterSpecs = listOf(
            ParameterSpec("rootFreq", "根音频率", 65f, 220f, 110f, "Hz"),
            ParameterSpec("shimmer", "滤波呼吸", 0.1f, 1.0f, 0.45f)
        )
    ),
    BINAURAL_BEAT(
        id = "binaural_beat",
        displayName = "双耳节拍",
        category = SoundCategory.BRAINWAVE,
        accentColorHex = 0xFFBA68C8,
        isNativeStereo = true,
        parameterSpecs = listOf(
            ParameterSpec("carrierHz", "载波频率", 100f, 400f, 200f, "Hz"),
            ParameterSpec("beatHz", "脑波差频", 1f, 40f, 10f, "Hz")
        )
    ),
    CUSTOM_SYNTH(
        id = "custom_synth",
        displayName = "自制音源",
        category = SoundCategory.CUSTOM,
        accentColorHex = 0xFFF25A1C,
        isNativeStereo = false,
        parameterSpecs = CustomSynthParams.PARAMETER_SPECS
    );

    fun defaultParams(): Map<String, Float> = parameterSpecs.associate { it.key to it.defaultValue }

    companion object {
        fun fromId(id: String): SoundSourceType? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Normalized 2D coordinate on the acoustic soundstage.
 * Center (0, 0) is the listener.
 * x in [-1, 1] maps Left -> Right.
 * y in [-1, 1] maps Back -> Front.
 */
@Serializable
data class SpatialPosition(
    val x: Float = 0f,
    val y: Float = 0.25f
) {
    val clampedX: Float get() = x.coerceIn(-1f, 1f)
    val clampedY: Float get() = y.coerceIn(-1f, 1f)

    /** Euclidean distance from listener in [0, sqrt(2)]. */
    val distance: Float get() = hypot(clampedX, clampedY)

    companion object {
        val CENTER = SpatialPosition(0f, 0f)
    }
}

/**
 * Immutable configuration of a single active sound orb on the 2D soundstage.
 */
@Serializable
data class VoiceState(
    val id: String,
    val type: SoundSourceType,
    val position: SpatialPosition = SpatialPosition(),
    val gain: Float = 0.7f,
    val muted: Boolean = false,
    val params: Map<String, Float> = type.defaultParams(),
    val customName: String? = null,
    val customAccentHex: Long? = null,
    val customSourceId: String? = null
) {
    val effectiveGain: Float
        get() = if (muted) 0f else gain.coerceIn(0f, 1f)

    val displayLabel: String
        get() = customName?.takeIf { it.isNotBlank() } ?: type.displayName

    val effectiveAccentColorHex: Long
        get() = customAccentHex ?: type.accentColorHex
}

/**
 * Immutable atomic snapshot passed from the UI/control layer into the real-time DSP mixer.
 */
@Serializable
data class EngineSnapshot(
    val voices: List<VoiceState> = emptyList(),
    val masterGain: Float = 0.85f,
    val spatialEnabled: Boolean = true,
    val fadeGain: Float = 1.0f
) {
    val effectiveMasterGain: Float
        get() = (masterGain.coerceIn(0f, 1f) * fadeGain.coerceIn(0f, 1f))
}
