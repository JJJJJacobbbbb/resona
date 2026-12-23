package com.resona.dsp.generator

import com.resona.dsp.filter.BiquadFilter
import com.resona.dsp.filter.FastRandom
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ocean surf generator: asymmetric slow wave swell + breaking foam hiss.
 */
class OceanWavesGenerator(seed: Int = 707) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val swellLp = BiquadFilter()
    private val foamBp = BiquadFilter()
    private var phase = 0.0
    private var controlCounter = 0

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val waveCycle = (params["waveCycle"] ?: 0.45f).coerceIn(0.1f, 1f)
        val foam = (params["foam"] ?: 0.5f).coerceIn(0f, 1f)

        // Wave period between ~5s and ~14s
        val periodSec = 14.0 - waveCycle * 9.0
        val phaseInc = 2.0 * PI / (periodSec * sampleRate)

        for (i in 0 until frameCount) {
            phase += phaseInc
            if (phase > 2.0 * PI) phase -= 2.0 * PI

            // Asymmetric wave shape: sharper crest, slower retreat
            val rawWave = (sin(phase) * 0.5 + 0.5).toFloat()
            val swellEnv = rawWave.pow(1.6f)
            val foamEnv = rawWave.pow(3.2f)

            if ((controlCounter and 63) == 0) {
                swellLp.configureLowPass(sampleRate, 180f + swellEnv * 950f, 0.8f)
                foamBp.configureBandPass(sampleRate, 1600f + foamEnv * 2200f, 0.9f)
            }
            controlCounter++

            val noise = rng.nextBipolar()
            val body = swellLp.process(noise) * (0.25f + 0.75f * swellEnv) * 0.85f
            val spray = foamBp.process(noise) * foamEnv * foam * 0.55f
            out[i] = body + spray
        }
    }

    override fun reset() {
        phase = 0.0
        controlCounter = 0
        swellLp.reset()
        foamBp.reset()
    }
}

/**
 * Cozy fireplace: warm low-frequency flame rumble + stochastic sharp wood crackles.
 */
class FireplaceGenerator(seed: Int = 808) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val flameLp = BiquadFilter()
    private val crackleHp = BiquadFilter()
    private var brown = 0f
    private var crackleEnv = 0f
    private var flameLfo = 0.0
    private var lastWarmth = -1f

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val crackle = (params["crackle"] ?: 0.6f).coerceIn(0f, 1f)
        val warmth = (params["warmth"] ?: 0.7f).coerceIn(0.2f, 1f)

        if (warmth != lastWarmth) {
            flameLp.configureLowPass(sampleRate, 140f + (1f - warmth) * 260f, 0.75f)
            crackleHp.configureHighPass(sampleRate, 2400f, 0.9f)
            lastWarmth = warmth
        }

        val crackleProb = crackle * crackle * 0.0014f
        val lfoInc = 2.0 * PI * 3.1 / sampleRate

        for (i in 0 until frameCount) {
            flameLfo += lfoInc
            if (flameLfo > 2.0 * PI) flameLfo -= 2.0 * PI

            val white = rng.nextBipolar()
            brown = ((brown + white * 0.045f) * 0.99f).coerceIn(-1f, 1f)
            val flicker = 0.72f + 0.28f * sin(flameLfo).toFloat()
            val hearth = flameLp.process(brown) * flicker * 1.35f

            if (rng.nextFloat() < crackleProb) {
                crackleEnv = 0.5f + rng.nextFloat() * 0.7f
            }
            val pop = if (crackleEnv > 0.002f) {
                crackleEnv *= 0.92f
                crackleHp.process(rng.nextBipolar() * crackleEnv * 1.2f)
            } else {
                0f
            }

            out[i] = hearth + pop
        }
    }

    override fun reset() {
        brown = 0f
        crackleEnv = 0f
        flameLfo = 0.0
        flameLp.reset()
        crackleHp.reset()
        lastWarmth = -1f
    }
}

/**
 * Forest stream: continuous water flow + bubbly frequency-sweeping resonant droplets.
 */
class StreamGenerator(seed: Int = 909) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val flowBp = BiquadFilter()
    private val bubbleBp = BiquadFilter()
    private var bubbleEnv = 0f
    private var bubbleFreq = 900f
    private var controlCounter = 0

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val flow = (params["flow"] ?: 0.5f).coerceIn(0.1f, 1f)
        val babble = (params["babble"] ?: 0.6f).coerceIn(0.1f, 1f)

        val bubbleProb = babble * 0.0025f

        for (i in 0 until frameCount) {
            if (rng.nextFloat() < bubbleProb && bubbleEnv < 0.1f) {
                bubbleEnv = 0.45f + rng.nextFloat() * 0.45f
                bubbleFreq = 650f + rng.nextFloat() * 1400f
            }
            if ((controlCounter and 31) == 0) {
                flowBp.configureBandPass(sampleRate, 600f + flow * 1200f, 0.75f)
                bubbleBp.configureBandPass(sampleRate, bubbleFreq, 6.5f)
                bubbleFreq = (bubbleFreq * 1.035f).coerceAtMost(3600f)
            }
            controlCounter++

            val noise = rng.nextBipolar()
            val rush = flowBp.process(noise) * (0.28f + flow * 0.35f)
            val bubble = if (bubbleEnv > 0.002f) {
                bubbleEnv *= 0.992f
                bubbleBp.process(noise) * bubbleEnv * 1.3f
            } else {
                0f
            }
            out[i] = rush + bubble
        }
    }

    override fun reset() {
        bubbleEnv = 0f
        bubbleFreq = 900f
        controlCounter = 0
        flowBp.reset()
        bubbleBp.reset()
    }
}
