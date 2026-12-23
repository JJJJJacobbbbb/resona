package com.resona.dsp.generator

import com.resona.dsp.filter.BiquadFilter
import com.resona.dsp.filter.FastRandom
import kotlin.math.PI
import kotlin.math.sin

/**
 * Vintage vinyl noise: warm subtle tape hiss + sparse dust ticks.
 */
class VinylCrackleGenerator(seed: Int = 1001) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val hissBp = BiquadFilter()
    private val tickHp = BiquadFilter()
    private var initialized = false
    private var tickEnv = 0f

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val dust = (params["dust"] ?: 0.4f).coerceIn(0f, 1f)
        val hiss = (params["hiss"] ?: 0.35f).coerceIn(0f, 1f)

        if (!initialized) {
            hissBp.configureBandPass(sampleRate, 1800f, 0.7f)
            tickHp.configureHighPass(sampleRate, 3200f, 0.8f)
            initialized = true
        }

        val tickProb = dust * dust * 0.00075f
        for (i in 0 until frameCount) {
            val white = rng.nextBipolar()
            val bed = hissBp.process(white) * hiss * 0.18f

            if (rng.nextFloat() < tickProb) {
                tickEnv = 0.45f + rng.nextFloat() * 0.55f
            }
            val tick = if (tickEnv > 0.002f) {
                tickEnv *= 0.80f
                tickHp.process(white * tickEnv * 1.1f)
            } else {
                0f
            }
            out[i] = bed + tick
        }
    }

    override fun reset() {
        initialized = false
        tickEnv = 0f
        hissBp.reset()
        tickHp.reset()
    }
}

/**
 * Tibetan singing bowl via additive synthesis of authentic inharmonic metallic partials
 * with slow beating and gentle periodic re-excitation.
 */
class SingingBowlGenerator(seed: Int = 1102) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val partialRatios = doubleArrayOf(1.0, 2.756, 5.404, 8.933)
    private val partialAmps = floatArrayOf(0.55f, 0.28f, 0.12f, 0.05f)
    private val phases = DoubleArray(4)
    private val beatPhases = DoubleArray(4)
    private var env = 0.65f
    private var strikeSamplesLeft = 0

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val baseFreq = (params["baseFreq"] ?: 174f).coerceIn(110f, 440f).toDouble()
        val strikeRate = (params["strikeRate"] ?: 0.25f).coerceIn(0.05f, 1f)
        val shimmer = (params["shimmer"] ?: 0.5f).coerceIn(0f, 1f)

        val twoPiOverSr = (2.0 * PI) / sampleRate
        val meanStrikeSamples = ((18f - strikeRate * 14f) * sampleRate).toInt().coerceAtLeast(sampleRate.toInt() * 3)

        for (i in 0 until frameCount) {
            if (strikeSamplesLeft <= 0) {
                env = 1.0f
                strikeSamplesLeft = (meanStrikeSamples * (0.7f + rng.nextFloat() * 0.6f)).toInt()
            } else {
                strikeSamplesLeft--
            }
            env = (env * 0.999965f).coerceAtLeast(0.18f)

            var sample = 0f
            for (p in 0 until 4) {
                val freq = baseFreq * partialRatios[p]
                phases[p] += freq * twoPiOverSr
                if (phases[p] > 2.0 * PI) phases[p] -= 2.0 * PI

                // Subtle acoustic beating on upper partials
                beatPhases[p] += (0.35 + p * 0.45 * shimmer) * twoPiOverSr
                if (beatPhases[p] > 2.0 * PI) beatPhases[p] -= 2.0 * PI

                val beatMod = 1f - 0.35f * shimmer + 0.35f * shimmer * sin(beatPhases[p]).toFloat()
                sample += sin(phases[p]).toFloat() * partialAmps[p] * beatMod
            }
            out[i] = sample * env * 0.45f
        }
    }

    override fun reset() {
        phases.fill(0.0)
        beatPhases.fill(0.0)
        env = 0.65f
        strikeSamplesLeft = 0
    }
}

/**
 * Warm ambient harmonic pad: root + fifth + ninth detuned sine/triangle blend through breathing LPF.
 */
class AmbientPadGenerator : SoundGenerator {
    private val ratios = doubleArrayOf(1.0, 1.4983, 2.003, 2.2449, 2.9966) // Root, 5th, Oct+detune, 9th, 12th
    private val phases = DoubleArray(ratios.size)
    private val lpFilter = BiquadFilter()
    private var lfoPhase = 0.0
    private var controlCounter = 0

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val rootFreq = (params["rootFreq"] ?: 110f).coerceIn(65f, 220f).toDouble()
        val shimmer = (params["shimmer"] ?: 0.45f).coerceIn(0.1f, 1f)

        val twoPiOverSr = (2.0 * PI) / sampleRate
        val lfoInc = (2.0 * PI * (0.04 + shimmer * 0.14)) / sampleRate

        for (i in 0 until frameCount) {
            lfoPhase += lfoInc
            if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI

            if ((controlCounter and 63) == 0) {
                val breath = (sin(lfoPhase) * 0.5 + 0.5).toFloat()
                lpFilter.configureLowPass(sampleRate, 280f + breath * (650f + shimmer * 1600f), 0.85f)
            }
            controlCounter++

            var sum = 0f
            for (k in ratios.indices) {
                phases[k] += rootFreq * ratios[k] * twoPiOverSr
                if (phases[k] > 2.0 * PI) phases[k] -= 2.0 * PI
                val s = sin(phases[k]).toFloat()
                // Soft harmonic warmth via slight cubic wave-shaping
                sum += (s + 0.15f * s * s * s)
            }
            out[i] = lpFilter.process(sum * 0.14f)
        }
    }

    override fun reset() {
        phases.fill(0.0)
        lfoPhase = 0.0
        controlCounter = 0
        lpFilter.reset()
    }
}

/**
 * True stereo Binaural Beat synthesizer:
 * Left ear receives (carrierHz - beatHz/2), Right ear receives (carrierHz + beatHz/2).
 */
class BinauralBeatGenerator : StereoSoundGenerator {
    private var phaseLeft = 0.0
    private var phaseRight = 0.0

    override fun generateStereo(
        outLeft: FloatArray,
        outRight: FloatArray,
        frameCount: Int,
        sampleRate: Float,
        params: Map<String, Float>
    ) {
        val carrierHz = (params["carrierHz"] ?: 200f).coerceIn(100f, 400f).toDouble()
        val beatHz = (params["beatHz"] ?: 10f).coerceIn(1f, 40f).toDouble()

        val freqLeft = (carrierHz - beatHz * 0.5).coerceAtLeast(40.0)
        val freqRight = carrierHz + beatHz * 0.5
        val twoPiOverSr = (2.0 * PI) / sampleRate
        val incL = freqLeft * twoPiOverSr
        val incR = freqRight * twoPiOverSr

        for (i in 0 until frameCount) {
            phaseLeft += incL
            phaseRight += incR
            if (phaseLeft > 2.0 * PI) phaseLeft -= 2.0 * PI
            if (phaseRight > 2.0 * PI) phaseRight -= 2.0 * PI

            outLeft[i] = sin(phaseLeft).toFloat() * 0.35f
            outRight[i] = sin(phaseRight).toFloat() * 0.35f
        }
    }

    override fun reset() {
        phaseLeft = 0.0
        phaseRight = 0.0
    }
}
