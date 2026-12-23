package com.resona.dsp.model

import kotlin.random.Random

/**
 * Parameter keys, curated starter templates, built-in derivation, and musical randomization
 * for Resona's 5-block modular real-time DSP Sound Workshop ([SoundSourceType.CUSTOM_SYNTH]).
 *
 * Every parameter is stored inside [VoiceState.params] as a plain Float, keeping custom voices
 * 100% compatible with [EngineSnapshot] JSON and [RecipeCodec] share codes.
 */
object CustomSynthParams {
    // 1. Dual Source
    const val PRIMARY_WAVE = "primaryWave"           // 0..5: White, Pink, Brown, Sine, Tri, SoftSquare
    const val SECONDARY_WAVE = "secondaryWave"       // 0..5
    const val SECONDARY_MIX = "secondaryMix"         // 0..1
    const val BASE_FREQ_HZ = "baseFreqHz"            // 55..660 Hz
    const val SECONDARY_SEMITONES = "secondarySemi"  // -24..24 semitones
    const val DETUNE_CENTS = "detuneCents"           // 0..35 cents

    // 2. Filter & Formant
    const val FILTER_MODE = "filterMode"             // 0=LP, 1=BP, 2=HP, 3=Notch
    const val CUTOFF_HZ = "cutoffHz"                 // 80..9000 Hz
    const val RESONANCE_Q = "resonanceQ"             // 0.5..12.0
    const val COMB_AMOUNT = "combAmount"             // 0..0.75
    const val COMB_DELAY_MS = "combDelayMs"          // 1.5..24.0 ms

    // 3. Dual LFO
    const val AMP_LFO_WAVE = "ampLfoWave"            // 0=Sine, 1=Tri, 2=RandomGust
    const val AMP_LFO_RATE = "ampLfoRate"            // 0.03..4.0 Hz
    const val AMP_LFO_DEPTH = "ampLfoDepth"          // 0..0.85
    const val DRIFT_LFO_RATE = "driftLfoRate"        // 0.04..3.0 Hz
    const val DRIFT_LFO_DEPTH = "driftLfoDepth"      // 0..0.85

    // 4. Poisson Scatter Events
    const val SCATTER_DENSITY = "scatterDensity"     // 0..1
    const val SCATTER_PITCH_SPAN = "scatterSpan"     // 0..1
    const val SCATTER_DECAY_MS = "scatterDecayMs"    // 15..320 ms
    const val SCATTER_BRIGHTNESS = "scatterBright"   // 0..1

    // 5. Texture & Space
    const val WARMTH = "warmth"                      // 0..1
    const val CRACKLE = "crackle"                    // 0..1
    const val SPACE_DELAY_MS = "spaceDelayMs"        // 25..260 ms
    const val SPACE_MIX = "spaceMix"                 // 0..0.65
    const val STEREO_WIDTH = "stereoWidth"           // 0..1

    val WAVE_LABELS = listOf("白噪", "粉噪", "棕噪", "正弦", "三角", "柔方")
    val FILTER_LABELS = listOf("低通", "带通", "高通", "陷波")
    val LFO_WAVE_LABELS = listOf("正弦", "三角", "阵风随机")

    val ACCENT_PALETTE: List<Long> = listOf(
        0xFFF25A1C, // 柿红
        0xFF0F8577, // 瓶绿
        0xFF8E2F6B, // 梅紫
        0xFFE3B505, // 柠黄
        0xFF2D55C9, // 钴蓝
        0xFF4FC3F7, // 晴空蓝
        0xFFFF8A65, // 暖橘
        0xFF81C784  // 苔绿
    )

    val PARAMETER_SPECS: List<ParameterSpec> = listOf(
        ParameterSpec(PRIMARY_WAVE, "主层波形", 0f, 5f, 1f),
        ParameterSpec(SECONDARY_WAVE, "副层波形", 0f, 5f, 3f),
        ParameterSpec(SECONDARY_MIX, "副层混合", 0f, 1f, 0.25f),
        ParameterSpec(BASE_FREQ_HZ, "基频", 55f, 660f, 174f, "Hz"),
        ParameterSpec(SECONDARY_SEMITONES, "副层音高偏移", -24f, 24f, 7f, "st"),
        ParameterSpec(DETUNE_CENTS, "微失谐厚度", 0f, 35f, 8f, "ct"),
        ParameterSpec(FILTER_MODE, "滤波模式", 0f, 3f, 0f),
        ParameterSpec(CUTOFF_HZ, "截止频率", 80f, 9000f, 1400f, "Hz"),
        ParameterSpec(RESONANCE_Q, "共振度 Q", 0.5f, 12f, 1.4f),
        ParameterSpec(COMB_AMOUNT, "共振腔染色", 0f, 0.75f, 0.15f),
        ParameterSpec(COMB_DELAY_MS, "共振腔长度", 1.5f, 24f, 7.5f, "ms"),
        ParameterSpec(AMP_LFO_WAVE, "呼吸波形", 0f, 2f, 0f),
        ParameterSpec(AMP_LFO_RATE, "呼吸速率", 0.03f, 4f, 0.22f, "Hz"),
        ParameterSpec(AMP_LFO_DEPTH, "呼吸深度", 0f, 0.85f, 0.28f),
        ParameterSpec(DRIFT_LFO_RATE, "漂移速率", 0.04f, 3f, 0.18f, "Hz"),
        ParameterSpec(DRIFT_LFO_DEPTH, "滤波/音高漂移", 0f, 0.85f, 0.25f),
        ParameterSpec(SCATTER_DENSITY, "事件密度", 0f, 1f, 0f),
        ParameterSpec(SCATTER_PITCH_SPAN, "音高跨度", 0f, 1f, 0.5f),
        ParameterSpec(SCATTER_DECAY_MS, "颗粒尾音", 15f, 320f, 90f, "ms"),
        ParameterSpec(SCATTER_BRIGHTNESS, "颗粒亮度", 0f, 1f, 0.5f),
        ParameterSpec(WARMTH, "磁带暖度", 0f, 1f, 0.25f),
        ParameterSpec(CRACKLE, "黑胶微尘", 0f, 1f, 0f),
        ParameterSpec(SPACE_DELAY_MS, "空间回响时长", 25f, 260f, 110f, "ms"),
        ParameterSpec(SPACE_MIX, "空间尾韵", 0f, 0.65f, 0.22f),
        ParameterSpec(STEREO_WIDTH, "立体声宽度", 0f, 1f, 0.55f)
    )

    fun defaults(): Map<String, Float> = PARAMETER_SPECS.associate { it.key to it.defaultValue }

    data class StarterTemplate(
        val name: String,
        val subtitle: String,
        val accentHex: Long,
        val params: Map<String, Float>
    )

    val STARTER_TEMPLATES: List<StarterTemplate> = listOf(
        StarterTemplate(
            name = "深海低涌",
            subtitle = "棕噪潜流 + 慢速潮汐呼吸",
            accentHex = 0xFF2D55C9,
            params = defaults() + mapOf(
                PRIMARY_WAVE to 2f,
                SECONDARY_WAVE to 3f,
                SECONDARY_MIX to 0.22f,
                BASE_FREQ_HZ to 72f,
                SECONDARY_SEMITONES to 0f,
                DETUNE_CENTS to 10f,
                FILTER_MODE to 0f,
                CUTOFF_HZ to 340f,
                RESONANCE_Q to 1.8f,
                COMB_AMOUNT to 0.28f,
                COMB_DELAY_MS to 16f,
                AMP_LFO_WAVE to 0f,
                AMP_LFO_RATE to 0.11f,
                AMP_LFO_DEPTH to 0.48f,
                DRIFT_LFO_RATE to 0.08f,
                DRIFT_LFO_DEPTH to 0.35f,
                SCATTER_DENSITY to 0.05f,
                SCATTER_DECAY_MS to 180f,
                WARMTH to 0.45f,
                SPACE_DELAY_MS to 190f,
                SPACE_MIX to 0.42f,
                STEREO_WIDTH to 0.72f
            )
        ),
        StarterTemplate(
            name = "管道风啸",
            subtitle = "带通共振峰 + 阵风随机漂移",
            accentHex = 0xFF0F8577,
            params = defaults() + mapOf(
                PRIMARY_WAVE to 1f,
                SECONDARY_WAVE to 0f,
                SECONDARY_MIX to 0.30f,
                FILTER_MODE to 1f,
                CUTOFF_HZ to 680f,
                RESONANCE_Q to 6.5f,
                COMB_AMOUNT to 0.42f,
                COMB_DELAY_MS to 5.4f,
                AMP_LFO_WAVE to 2f,
                AMP_LFO_RATE to 0.36f,
                AMP_LFO_DEPTH to 0.56f,
                DRIFT_LFO_RATE to 0.24f,
                DRIFT_LFO_DEPTH to 0.62f,
                SCATTER_DENSITY to 0f,
                WARMTH to 0.28f,
                SPACE_DELAY_MS to 145f,
                SPACE_MIX to 0.36f,
                STEREO_WIDTH to 0.80f
            )
        ),
        StarterTemplate(
            name = "壁炉火星",
            subtitle = "暖棕底火 + 泊松噼啪火星",
            accentHex = 0xFFF25A1C,
            params = defaults() + mapOf(
                PRIMARY_WAVE to 2f,
                SECONDARY_WAVE to 1f,
                SECONDARY_MIX to 0.18f,
                FILTER_MODE to 0f,
                CUTOFF_HZ to 520f,
                RESONANCE_Q to 1.1f,
                COMB_AMOUNT to 0.10f,
                AMP_LFO_WAVE to 2f,
                AMP_LFO_RATE to 0.85f,
                AMP_LFO_DEPTH to 0.32f,
                DRIFT_LFO_RATE to 0.42f,
                DRIFT_LFO_DEPTH to 0.28f,
                SCATTER_DENSITY to 0.62f,
                SCATTER_PITCH_SPAN to 0.85f,
                SCATTER_DECAY_MS to 32f,
                SCATTER_BRIGHTNESS to 0.82f,
                WARMTH to 0.65f,
                CRACKLE to 0.45f,
                SPACE_DELAY_MS to 65f,
                SPACE_MIX to 0.16f,
                STEREO_WIDTH to 0.45f
            )
        ),
        StarterTemplate(
            name = "温暖垫音",
            subtitle = "双音微失谐和弦 + 磁带微尘",
            accentHex = 0xFF8E2F6B,
            params = defaults() + mapOf(
                PRIMARY_WAVE to 4f,
                SECONDARY_WAVE to 3f,
                SECONDARY_MIX to 0.48f,
                BASE_FREQ_HZ to 146.8f,
                SECONDARY_SEMITONES to 7f,
                DETUNE_CENTS to 16f,
                FILTER_MODE to 0f,
                CUTOFF_HZ to 920f,
                RESONANCE_Q to 1.6f,
                COMB_AMOUNT to 0.18f,
                COMB_DELAY_MS to 11f,
                AMP_LFO_WAVE to 0f,
                AMP_LFO_RATE to 0.14f,
                AMP_LFO_DEPTH to 0.28f,
                DRIFT_LFO_RATE to 0.19f,
                DRIFT_LFO_DEPTH to 0.34f,
                SCATTER_DENSITY to 0f,
                WARMTH to 0.55f,
                CRACKLE to 0.22f,
                SPACE_DELAY_MS to 180f,
                SPACE_MIX to 0.48f,
                STEREO_WIDTH to 0.85f
            )
        ),
        StarterTemplate(
            name = "雨打纸窗",
            subtitle = "粉噪雨幕 + 细密敲窗水滴",
            accentHex = 0xFF4FC3F7,
            params = defaults() + mapOf(
                PRIMARY_WAVE to 1f,
                SECONDARY_WAVE to 0f,
                SECONDARY_MIX to 0.38f,
                FILTER_MODE to 1f,
                CUTOFF_HZ to 2200f,
                RESONANCE_Q to 0.95f,
                COMB_AMOUNT to 0.22f,
                COMB_DELAY_MS to 4.2f,
                AMP_LFO_WAVE to 2f,
                AMP_LFO_RATE to 0.25f,
                AMP_LFO_DEPTH to 0.22f,
                DRIFT_LFO_RATE to 0.16f,
                DRIFT_LFO_DEPTH to 0.24f,
                SCATTER_DENSITY to 0.72f,
                SCATTER_PITCH_SPAN to 0.75f,
                SCATTER_DECAY_MS to 48f,
                SCATTER_BRIGHTNESS to 0.76f,
                WARMTH to 0.18f,
                CRACKLE to 0.12f,
                SPACE_DELAY_MS to 95f,
                SPACE_MIX to 0.26f,
                STEREO_WIDTH to 0.68f
            )
        )
    )

    /**
     * Maps any built-in [SoundSourceType] (and its current tuned params) into a rich starting
     * workshop patch for "在工坊中衍生新音源".
     */
    fun deriveFromBuiltIn(type: SoundSourceType, params: Map<String, Float>): StarterTemplate {
        return when (type) {
            SoundSourceType.RAIN -> STARTER_TEMPLATES[4].copy(
                name = "定制细雨",
                params = STARTER_TEMPLATES[4].params + mapOf(
                    CUTOFF_HZ to (900f + (params["brightness"] ?: 0.5f) * 3200f),
                    SCATTER_DENSITY to (params["dropletDensity"] ?: 0.45f)
                )
            )
            SoundSourceType.WIND -> STARTER_TEMPLATES[1].copy(
                name = "定制山风",
                params = STARTER_TEMPLATES[1].params + mapOf(
                    CUTOFF_HZ to (280f + (params["pitch"] ?: 0.4f) * 1400f),
                    RESONANCE_Q to (2.5f + (params["resonance"] ?: 0.55f) * 7.5f),
                    AMP_LFO_RATE to (0.12f + (params["gustRate"] ?: 0.3f) * 0.9f)
                )
            )
            SoundSourceType.OCEAN -> STARTER_TEMPLATES[0].copy(
                name = "定制海浪",
                params = STARTER_TEMPLATES[0].params + mapOf(
                    PRIMARY_WAVE to 1f,
                    CUTOFF_HZ to (420f + (params["foam"] ?: 0.5f) * 1800f),
                    AMP_LFO_RATE to (0.06f + (params["waveCycle"] ?: 0.45f) * 0.25f),
                    AMP_LFO_DEPTH to 0.65f
                )
            )
            SoundSourceType.FIREPLACE -> STARTER_TEMPLATES[2].copy(
                name = "定制壁炉",
                params = STARTER_TEMPLATES[2].params + mapOf(
                    SCATTER_DENSITY to (params["crackle"] ?: 0.6f),
                    WARMTH to (params["warmth"] ?: 0.7f)
                )
            )
            SoundSourceType.SINGING_BOWL -> STARTER_TEMPLATES[3].copy(
                name = "定制颂钵",
                accentHex = type.accentColorHex,
                params = STARTER_TEMPLATES[3].params + mapOf(
                    PRIMARY_WAVE to 3f,
                    SECONDARY_WAVE to 3f,
                    BASE_FREQ_HZ to (params["baseFreq"] ?: 174f).coerceIn(55f, 660f),
                    SECONDARY_SEMITONES to 12f,
                    DETUNE_CENTS to 14f,
                    SCATTER_DENSITY to (params["strikeRate"] ?: 0.25f) * 0.35f,
                    SCATTER_DECAY_MS to 280f
                )
            )
            SoundSourceType.AMBIENT_PAD -> STARTER_TEMPLATES[3].copy(
                name = "定制和弦",
                accentHex = type.accentColorHex,
                params = STARTER_TEMPLATES[3].params + mapOf(
                    BASE_FREQ_HZ to (params["rootFreq"] ?: 110f).coerceIn(55f, 660f),
                    DRIFT_LFO_DEPTH to (params["shimmer"] ?: 0.45f)
                )
            )
            SoundSourceType.BINAURAL_BEAT -> STARTER_TEMPLATES[3].copy(
                name = "定制脑波",
                accentHex = type.accentColorHex,
                params = STARTER_TEMPLATES[3].params + mapOf(
                    PRIMARY_WAVE to 3f,
                    SECONDARY_WAVE to 3f,
                    SECONDARY_MIX to 0.5f,
                    BASE_FREQ_HZ to (params["carrierHz"] ?: 200f).coerceIn(55f, 660f),
                    SECONDARY_SEMITONES to 0f,
                    DETUNE_CENTS to 24f,
                    CUTOFF_HZ to 2400f,
                    CRACKLE to 0f
                )
            )
            SoundSourceType.WHITE_NOISE -> StarterTemplate(
                name = "定制白噪",
                subtitle = "衍生自白噪音",
                accentHex = type.accentColorHex,
                params = defaults() + mapOf(
                    PRIMARY_WAVE to 0f,
                    SECONDARY_MIX to 0f,
                    CUTOFF_HZ to (800f + (params["tone"] ?: 0.5f) * 6500f)
                )
            )
            SoundSourceType.PINK_NOISE -> StarterTemplate(
                name = "定制粉噪",
                subtitle = "衍生自粉红噪音",
                accentHex = type.accentColorHex,
                params = defaults() + mapOf(
                    PRIMARY_WAVE to 1f,
                    SECONDARY_MIX to 0f,
                    CUTOFF_HZ to (600f + (params["tone"] ?: 0.5f) * 4800f)
                )
            )
            SoundSourceType.BROWN_NOISE -> StarterTemplate(
                name = "定制棕噪",
                subtitle = "衍生自布朗噪音",
                accentHex = type.accentColorHex,
                params = defaults() + mapOf(
                    PRIMARY_WAVE to 2f,
                    SECONDARY_MIX to 0f,
                    CUTOFF_HZ to (240f + (1f - (params["depth"] ?: 0.6f)) * 900f)
                )
            )
            SoundSourceType.VINYL -> STARTER_TEMPLATES[2].copy(
                name = "定制黑胶",
                accentHex = type.accentColorHex,
                params = defaults() + mapOf(
                    PRIMARY_WAVE to 1f,
                    SECONDARY_MIX to 0f,
                    CUTOFF_HZ to 1800f,
                    CRACKLE to (params["dust"] ?: 0.4f),
                    WARMTH to (params["hiss"] ?: 0.35f)
                )
            )
            SoundSourceType.STREAM -> STARTER_TEMPLATES[4].copy(
                name = "定制溪流",
                accentHex = type.accentColorHex,
                params = STARTER_TEMPLATES[4].params + mapOf(
                    CUTOFF_HZ to 1600f,
                    SCATTER_DENSITY to (params["babble"] ?: 0.6f) * 0.7f,
                    SCATTER_DECAY_MS to 68f
                )
            )
            SoundSourceType.THUNDER -> STARTER_TEMPLATES[0].copy(
                name = "定制远雷",
                accentHex = type.accentColorHex,
                params = STARTER_TEMPLATES[0].params + mapOf(
                    CUTOFF_HZ to 240f,
                    AMP_LFO_WAVE to 2f,
                    AMP_LFO_RATE to (0.08f + (params["frequency"] ?: 0.3f) * 0.35f),
                    AMP_LFO_DEPTH to 0.72f
                )
            )
            SoundSourceType.CUSTOM_SYNTH -> StarterTemplate(
                name = "工坊衍生",
                subtitle = "衍生自自定义音源",
                accentHex = ACCENT_PALETTE.first(),
                params = defaults() + params
            )
        }
    }

    /** Generates a pleasing, non-harsh ambient synth patch for "随机灵感". */
    fun randomize(seed: Long = System.nanoTime()): Pair<Long, Map<String, Float>> {
        val rng = Random(seed)
        val isTonal = rng.nextFloat() < 0.42f
        val primaryWave = if (isTonal) rng.nextInt(3, 6) else rng.nextInt(0, 3)
        val secondaryWave = rng.nextInt(0, 6)
        val scaleFreqs = floatArrayOf(73.4f, 98f, 110f, 130.8f, 146.8f, 174.6f, 196f, 220f, 261.6f)
        val semitoneChoices = floatArrayOf(-12f, -5f, 0f, 5f, 7f, 12f)
        val accent = ACCENT_PALETTE[rng.nextInt(ACCENT_PALETTE.size)]

        val params = defaults() + mapOf(
            PRIMARY_WAVE to primaryWave.toFloat(),
            SECONDARY_WAVE to secondaryWave.toFloat(),
            SECONDARY_MIX to (0.12f + rng.nextFloat() * 0.45f),
            BASE_FREQ_HZ to scaleFreqs[rng.nextInt(scaleFreqs.size)],
            SECONDARY_SEMITONES to semitoneChoices[rng.nextInt(semitoneChoices.size)],
            DETUNE_CENTS to (rng.nextFloat() * 22f),
            FILTER_MODE to (if (isTonal) 0f else rng.nextInt(0, 2).toFloat()),
            CUTOFF_HZ to (260f + rng.nextFloat() * 2800f),
            RESONANCE_Q to (0.7f + rng.nextFloat() * 4.2f),
            COMB_AMOUNT to (if (rng.nextFloat() < 0.6f) rng.nextFloat() * 0.42f else 0f),
            COMB_DELAY_MS to (3.5f + rng.nextFloat() * 14f),
            AMP_LFO_WAVE to rng.nextInt(0, 3).toFloat(),
            AMP_LFO_RATE to (0.06f + rng.nextFloat() * 0.65f),
            AMP_LFO_DEPTH to (0.12f + rng.nextFloat() * 0.48f),
            DRIFT_LFO_RATE to (0.06f + rng.nextFloat() * 0.45f),
            DRIFT_LFO_DEPTH to (0.10f + rng.nextFloat() * 0.45f),
            SCATTER_DENSITY to (if (rng.nextFloat() < 0.55f) 0.15f + rng.nextFloat() * 0.55f else 0f),
            SCATTER_PITCH_SPAN to (0.25f + rng.nextFloat() * 0.7f),
            SCATTER_DECAY_MS to (28f + rng.nextFloat() * 180f),
            SCATTER_BRIGHTNESS to (0.3f + rng.nextFloat() * 0.6f),
            WARMTH to (0.15f + rng.nextFloat() * 0.5f),
            CRACKLE to (if (rng.nextFloat() < 0.35f) rng.nextFloat() * 0.35f else 0f),
            SPACE_DELAY_MS to (70f + rng.nextFloat() * 160f),
            SPACE_MIX to (0.15f + rng.nextFloat() * 0.38f),
            STEREO_WIDTH to (0.35f + rng.nextFloat() * 0.55f)
        )
        return accent to params
    }
}
