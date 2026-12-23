package com.resona.dsp.generator

import com.resona.dsp.filter.BiquadFilter
import com.resona.dsp.filter.FastRandom
import kotlin.math.PI
import kotlin.math.sin

/**
 * Multi-layer procedural rain:
 * 1) Filtered pink-ish rainbed for ambient wash.
 * 2) Poisson-distributed damped droplet impulses through a resonant bandpass filter.
 */
class RainGenerator(seed: Int = 404) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val bedLp = BiquadFilter()
    private val bedHp = BiquadFilter()
    private val dropBp = BiquadFilter()

    private var pinkState = 0f
    private var dropEnv = 0f
    private var dropDecay = 0.985f
    private var lastBrightness = -1f

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val intensity = (params["intensity"] ?: 0.55f).coerceIn(0.1f, 1f)
        val density = (params["dropletDensity"] ?: 0.45f).coerceIn(0f, 1f)
        val brightness = (params["brightness"] ?: 0.5f).coerceIn(0.1f, 1f)

        if (brightness != lastBrightness) {
            bedLp.configureLowPass(sampleRate, 1800f + brightness * 6500f, 0.7f)
            bedHp.configureHighPass(sampleRate, 260f, 0.7f)
            dropBp.configureBandPass(sampleRate, 2200f + brightness * 2800f, 3.2f)
            lastBrightness = brightness
        }

        val dropProbability = (density * density * 0.0028f)
        val bedGain = 0.32f * (0.4f + 0.6f * intensity)

        for (i in 0 until frameCount) {
            val white = rng.nextBipolar()
            pinkState = 0.96f * pinkState + 0.04f * white
            val bed = bedHp.process(bedLp.process((white * 0.35f + pinkState * 1.8f) * bedGain))

            if (rng.nextFloat() < dropProbability) {
                dropEnv = 0.45f + rng.nextFloat() * 0.55f
                dropDecay = 0.972f + rng.nextFloat() * 0.02f
            }
            val droplet = if (dropEnv > 0.001f) {
                dropEnv *= dropDecay
                dropBp.process(rng.nextBipolar() * dropEnv * 1.4f)
            } else {
                0f
            }

            out[i] = bed + droplet
        }
    }

    override fun reset() {
        pinkState = 0f
        dropEnv = 0f
        bedLp.reset()
        bedHp.reset()
        dropBp.reset()
        lastBrightness = -1f
    }
}

/**
 * Organic mountain wind using dual LFO-modulated formant bandpass filters.
 */
class WindGenerator(seed: Int = 505) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val formant1 = BiquadFilter()
    private val formant2 = BiquadFilter()
    private var lfoPhase1 = 0.0
    private var lfoPhase2 = 1.7
    private var controlCounter = 0

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val gustRate = (params["gustRate"] ?: 0.3f).coerceIn(0.05f, 1f)
        val resonance = (params["resonance"] ?: 0.55f).coerceIn(0.1f, 1f)
        val pitch = (params["pitch"] ?: 0.4f).coerceIn(0.1f, 1f)

        val lfoInc1 = 2.0 * PI * (0.04 + gustRate * 0.22) / sampleRate
        val lfoInc2 = 2.0 * PI * (0.025 + gustRate * 0.13) / sampleRate
        val q1 = 1.5f + resonance * 6.0f
        val q2 = 2.0f + resonance * 5.0f
        val baseFreq = 180f + pitch * 420f

        for (i in 0 until frameCount) {
            lfoPhase1 += lfoInc1
            lfoPhase2 += lfoInc2
            if (lfoPhase1 > 2.0 * PI) lfoPhase1 -= 2.0 * PI
            if (lfoPhase2 > 2.0 * PI) lfoPhase2 -= 2.0 * PI

            // Update filter coefficients every 64 samples (~1.4ms) for CPU efficiency
            if ((controlCounter and 63) == 0) {
                val mod1 = (sin(lfoPhase1) * 0.5 + 0.5).toFloat()
                val mod2 = (sin(lfoPhase2) * 0.5 + 0.5).toFloat()
                formant1.configureBandPass(sampleRate, baseFreq * (0.7f + mod1 * 1.4f), q1)
                formant2.configureBandPass(sampleRate, baseFreq * (1.8f + mod2 * 1.8f), q2)
            }
            controlCounter++

            val noise = rng.nextBipolar() * 0.55f
            val env = (0.45f + 0.55f * (sin(lfoPhase1) * 0.5 + 0.5).toFloat())
            out[i] = (formant1.process(noise) + formant2.process(noise) * 0.45f) * env
        }
    }

    override fun reset() {
        formant1.reset()
        formant2.reset()
        lfoPhase1 = 0.0
        lfoPhase2 = 1.7
        controlCounter = 0
    }
}

/**
 * Physically inspired distant thunder synthesizer:
 * - Multi-segment lightning arrival clusters (5-7 irregular sub-bursts over ~0.1-2.8s)
 * - Dynamic 2-stage cascaded Butterworth low-pass sweep: starts open (~650-950Hz) on strike
 *   onset for immediate pressure impact, then darkens smoothly (~110-175Hz) via atmospheric
 *   high-frequency absorption as distant bolt segments & valley echoes arrive
 * - Built-in 4-tap diffused valley delay network (~4-6s natural reverberant tail, zero dry puffs)
 * - Zero resonant bandpass "tube" coloration and zero periodic sine LFO tremolo
 */
class ThunderGenerator(seed: Int = 606) : SoundGenerator {
    private val rng = FastRandom(seed)
    private val lpStage1 = BiquadFilter()
    private val lpStage2 = BiquadFilter()
    private val subHp = BiquadFilter()

    // Multi-segment bolt arrivals (up to 6 overlapping sub-bursts per thunderclap)
    private val burstDelay = IntArray(6) { -1 }
    private val burstAmp = FloatArray(6) { 0f }
    private val burstBright = FloatArray(6) { 0f }

    private var envFast = 0f
    private var envSlow = 0f
    private var cutoffBrightness = 0f // 0..1 sweeps LPF from dark rumble to strike onset

    // Pink/Brownian noise shaping (rich low-end density without harsh white fizz)
    private var p0 = 0f
    private var p1 = 0f
    private var p2 = 0f

    // Compact diffused valley reverb delay line (~0.48s at 48kHz, zero heap allocations in loop)
    private val delaySize = 24576
    private val delayBuf = FloatArray(delaySize)
    private var delayWriteIdx = 0
    private var fbLp = 0f

    private var controlCounter = 0
    private var samplesUntilNextStrike = 44100 // First distant roll arrives ~1s after start
    private var lastSampleRate = -1f

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        val frequency = (params["frequency"] ?: 0.3f).coerceIn(0.05f, 1f)
        val depth = (params["depth"] ?: 0.7f).coerceIn(0.2f, 1f)

        if (sampleRate != lastSampleRate) {
            subHp.configureHighPass(sampleRate, 34f, 0.7071f)
            lastSampleRate = sampleRate
        }

        // Mean interval between distant storms: ~5.5s (high freq) to ~22s (low freq)
        val meanIntervalSec = 22.0f - frequency * 16.5f
        val baseDarkCutoff = 115f + (1f - depth) * 115f   // 115..230 Hz warm rolling tail
        val peakStrikeCutoff = 540f + (1f - depth) * 420f // 540..960 Hz initial distant boom

        // Prime-ish valley reflection tap offsets (in samples, scaled to sampleRate)
        val tap1 = (0.083f * sampleRate).toInt().coerceIn(64, delaySize - 1)
        val tap2 = (0.179f * sampleRate).toInt().coerceIn(64, delaySize - 1)
        val tap3 = (0.311f * sampleRate).toInt().coerceIn(64, delaySize - 1)
        val tap4 = (0.467f * sampleRate).toInt().coerceIn(64, delaySize - 1)

        // Smooth sample-rate-invariant decay constants
        val fastDecay = kotlin.math.exp(-1.0 / (0.28 * sampleRate)).toFloat()
        val slowDecay = kotlin.math.exp(-1.0 / (1.85 * sampleRate)).toFloat()
        val brightDecay = kotlin.math.exp(-1.0 / (0.65 * sampleRate)).toFloat()
        val attackCoeff = (1.0 - kotlin.math.exp(-1.0 / (0.045 * sampleRate))).toFloat()

        for (i in 0 until frameCount) {
            samplesUntilNextStrike--
            if (samplesUntilNextStrike <= 0 && envSlow < 0.16f) {
                val mainStrength = 0.75f + rng.nextFloat() * 0.35f
                // Immediate primary arrival + 5 staggered irregular bolt/valley arrivals
                burstDelay[0] = 1
                burstAmp[0] = mainStrength * (0.85f + rng.nextFloat() * 0.25f)
                burstBright[0] = 0.85f + rng.nextFloat() * 0.15f

                var accTimeSec = 0.14f + rng.nextFloat() * 0.18f
                for (b in 1 until 6) {
                    burstDelay[b] = (accTimeSec * sampleRate).toInt()
                    val falloff = 1.0f - b * 0.14f
                    burstAmp[b] = mainStrength * falloff * (0.45f + rng.nextFloat() * 0.55f)
                    burstBright[b] = (0.65f - b * 0.11f).coerceAtLeast(0.08f) * (0.6f + rng.nextFloat() * 0.4f)
                    accTimeSec += 0.22f + rng.nextFloat() * 0.48f
                }

                val nextSec = (meanIntervalSec * (0.60f + rng.nextFloat() * 0.85f)).coerceAtLeast(5.0f)
                samplesUntilNextStrike = (nextSec * sampleRate).toInt()
            }

            // Trigger any due sub-burst arrivals smoothly
            for (b in 0 until 6) {
                if (burstDelay[b] > 0) {
                    burstDelay[b]--
                    if (burstDelay[b] == 0) {
                        envFast = (envFast + burstAmp[b] * 0.78f).coerceAtMost(1.35f)
                        envSlow = maxOf(envSlow, burstAmp[b] * 0.92f)
                        cutoffBrightness = maxOf(cutoffBrightness, burstBright[b])
                        burstDelay[b] = -1
                    }
                }
            }

            // Smooth attack/decay envelopes (zero digital click, long continuous valley roll)
            envFast *= fastDecay
            envSlow += (envFast - envSlow) * attackCoeff
            envSlow *= slowDecay
            cutoffBrightness *= brightDecay

            // Update cascaded Butterworth LPF every 64 samples (~1.4ms) for smooth atmospheric sweep
            if ((controlCounter and 63) == 0) {
                val fc = baseDarkCutoff + (peakStrikeCutoff - baseDarkCutoff) * cutoffBrightness * cutoffBrightness
                lpStage1.configureLowPass(sampleRate, fc, 0.7071f)
                lpStage2.configureLowPass(sampleRate, fc * 1.18f, 0.7071f)
            }
            controlCounter++

            // Paul Kellet-style 3-pole pink noise (warm, dense, natural thunder texture)
            val white = rng.nextBipolar()
            p0 = 0.99765f * p0 + white * 0.0990460f
            p1 = 0.96300f * p1 + white * 0.2965164f
            p2 = 0.57000f * p2 + white * 1.0526913f
            val pink = (p0 + p1 + p2 + white * 0.1848f) * 0.28f

            val env = (envSlow * 0.78f + envFast * 0.34f)
            val dry = lpStage2.process(lpStage1.process(pink * env * 2.8f))

            // 4-tap diffused valley reverb tail (turns dry noise into vast rolling open-sky thunder)
            val r1 = delayBuf[(delayWriteIdx - tap1 + delaySize) % delaySize]
            val r2 = delayBuf[(delayWriteIdx - tap2 + delaySize) % delaySize]
            val r3 = delayBuf[(delayWriteIdx - tap3 + delaySize) % delaySize]
            val r4 = delayBuf[(delayWriteIdx - tap4 + delaySize) % delaySize]
            val wet = (r1 * 0.34f - r2 * 0.28f + r3 * 0.24f - r4 * 0.18f)

            // Low-pass damp the reverb feedback so each valley echo gets deeper & farther
            fbLp = fbLp * 0.92f + (dry + wet * 0.62f) * 0.08f
            delayBuf[delayWriteIdx] = (dry * 0.72f + fbLp * 0.74f).coerceIn(-2.0f, 2.0f)
            delayWriteIdx = (delayWriteIdx + 1) % delaySize

            val combined = subHp.process(dry * 0.72f + wet * 0.85f)
            out[i] = kotlin.math.tanh((combined * 1.15f).toDouble()).toFloat() * 0.88f
        }
    }

    override fun reset() {
        for (b in 0 until 6) {
            burstDelay[b] = -1
            burstAmp[b] = 0f
            burstBright[b] = 0f
        }
        envFast = 0f
        envSlow = 0f
        cutoffBrightness = 0f
        p0 = 0f
        p1 = 0f
        p2 = 0f
        delayBuf.fill(0f)
        delayWriteIdx = 0
        fbLp = 0f
        controlCounter = 0
        samplesUntilNextStrike = 44100
        lpStage1.reset()
        lpStage2.reset()
        subHp.reset()
        lastSampleRate = -1f
    }
}
