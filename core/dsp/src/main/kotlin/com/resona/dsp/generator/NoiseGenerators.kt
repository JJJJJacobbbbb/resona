package com.resona.dsp.generator

import com.resona.dsp.filter.BiquadFilter
import com.resona.dsp.filter.FastRandom

/**
 * Broadband white noise with a smooth tone low-pass filter.
 */
class WhiteNoiseGenerator(seed: Int = 101) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val toneFilter = BiquadFilter()
    private var lastTone = -1f

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val tone = (params["tone"] ?: 0.5f).coerceIn(0f, 1f)
        if (tone != lastTone) {
            val cutoff = 800f + tone * tone * 15000f
            toneFilter.configureLowPass(sampleRate, cutoff, 0.7071f)
            lastTone = tone
        }
        for (i in 0 until frameCount) {
            out[i] = toneFilter.process(rng.nextBipolar() * 0.35f)
        }
    }

    override fun reset() {
        toneFilter.reset()
        lastTone = -1f
    }
}

/**
 * Paul Kellet 7-stage -3dB/octave pink noise approximation.
 */
class PinkNoiseGenerator(seed: Int = 202) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val toneFilter = BiquadFilter()
    private var lastTone = -1f

    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var b3 = 0f
    private var b4 = 0f
    private var b5 = 0f
    private var b6 = 0f

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val tone = (params["tone"] ?: 0.5f).coerceIn(0f, 1f)
        if (tone != lastTone) {
            val cutoff = 1200f + tone * tone * 14000f
            toneFilter.configureLowPass(sampleRate, cutoff, 0.7071f)
            lastTone = tone
        }
        for (i in 0 until frameCount) {
            val white = rng.nextBipolar()
            b0 = 0.99886f * b0 + white * 0.0555179f
            b1 = 0.99332f * b1 + white * 0.0750759f
            b2 = 0.96900f * b2 + white * 0.1538520f
            b3 = 0.86650f * b3 + white * 0.3104856f
            b4 = 0.55000f * b4 + white * 0.5329522f
            b5 = -0.7616f * b5 - white * 0.0168980f
            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362f) * 0.06f
            b6 = white * 0.115926f
            out[i] = toneFilter.process(pink)
        }
    }

    override fun reset() {
        b0 = 0f; b1 = 0f; b2 = 0f; b3 = 0f; b4 = 0f; b5 = 0f; b6 = 0f
        toneFilter.reset()
        lastTone = -1f
    }
}

/**
 * -6dB/octave Brownian (red) noise via leaky integration + high-pass DC protection.
 */
class BrownNoiseGenerator(seed: Int = 303) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val lpFilter = BiquadFilter()
    private val hpFilter = BiquadFilter()
    private var lastDepth = -1f
    private var integrator = 0f

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val depth = (params["depth"] ?: 0.6f).coerceIn(0.1f, 1f)
        if (depth != lastDepth) {
            val lpCutoff = 250f + (1f - depth) * 1800f
            lpFilter.configureLowPass(sampleRate, lpCutoff, 0.7071f)
            hpFilter.configureHighPass(sampleRate, 32f, 0.7071f)
            lastDepth = depth
        }
        for (i in 0 until frameCount) {
            val white = rng.nextBipolar()
            integrator = (integrator + white * 0.04f) * 0.992f
            integrator = integrator.coerceIn(-1f, 1f)
            out[i] = hpFilter.process(lpFilter.process(integrator * 1.4f))
        }
    }

    override fun reset() {
        integrator = 0f
        lpFilter.reset()
        hpFilter.reset()
        lastDepth = -1f
    }
}
