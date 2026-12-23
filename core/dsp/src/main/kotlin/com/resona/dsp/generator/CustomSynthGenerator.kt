package com.resona.dsp.generator

import com.resona.dsp.filter.BiquadFilter
import com.resona.dsp.filter.DcBlocker
import com.resona.dsp.filter.FastRandom
import com.resona.dsp.filter.SoftClipper
import com.resona.dsp.model.CustomSynthParams
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 100% real-time, zero-allocation 5-block modular ambient synthesizer for Resona's DSP Workshop:
 * 1. Dual Source (White/Pink/Brown noise + Sine/Tri/SoftSquare oscillators, semitone offset, detune)
 * 2. Multi-mode Biquad Filter (LP/BP/HP/Notch) + Resonant Comb/Formant cavity
 * 3. Dual LFO (Sine/Tri/Smooth-Random amplitude breath + filter/pitch drift)
 * 4. 4-voice polyphonic Poisson scatter event layer (droplets / crackle / gentle pings)
 * 5. Analog tanh warmth + vinyl dust crackle + stereo diffused space delay + stereo width
 */
class CustomSynthGenerator(seed: Int = 1203) : StereoSoundGenerator {
    private val rng = FastRandom(seed)
    private val biquad = BiquadFilter()
    private val dcBlockerL = DcBlocker()
    private val dcBlockerR = DcBlocker()

    // Paul Kellet pink noise state (primary & secondary)
    private var pk0 = 0f
    private var pk1 = 0f
    private var pk2 = 0f
    private var pk3 = 0f
    private var pk4 = 0f
    private var pk5 = 0f
    private var pk6 = 0f
    private var brownState = 0f

    // Dual oscillator phases (main + detuned companion for primary & secondary)
    private var pPhaseA = 0.0
    private var pPhaseB = 0.0
    private var sPhaseA = 0.0
    private var sPhaseB = 0.0

    // Dual LFO states
    private var ampLfoPhase = 0.0
    private var ampRandTarget = 0f
    private var ampRandSmooth = 0f
    private var driftLfoPhase = 0.0

    // Pre-allocated comb/formant & stereo diffused space delay buffers (zero GC in hot path)
    private val combBuf = FloatArray(COMB_BUF_SIZE)
    private var combWrite = 0
    private val spaceBufL = FloatArray(SPACE_BUF_SIZE)
    private val spaceBufR = FloatArray(SPACE_BUF_SIZE)
    private var spaceWrite = 0

    // 4-voice polyphonic Poisson scatter engine
    private val scEnv = FloatArray(SCATTER_VOICES)
    private val scDecay = FloatArray(SCATTER_VOICES)
    private val scPhase = DoubleArray(SCATTER_VOICES)
    private val scInc = DoubleArray(SCATTER_VOICES)
    private val scPanL = FloatArray(SCATTER_VOICES)
    private val scPanR = FloatArray(SCATTER_VOICES)
    private var scNextSlot = 0

    // Vinyl dust crackle impulse envelope
    private var crackleEnv = 0f
    private var crackleSign = 1f

    // Sub-block filter update counter (every 64 samples)
    private var controlCountdown = 0

    override fun generateStereo(
        outLeft: FloatArray,
        outRight: FloatArray,
        frameCount: Int,
        sampleRate: Float,
        params: Map<String, Float>
    ) {
        val sr = sampleRate.coerceAtLeast(8000f)
        val twoPiOverSr = (2.0 * PI) / sr

        val pWave = (params[CustomSynthParams.PRIMARY_WAVE] ?: 1f).roundToInt().coerceIn(0, 5)
        val sWave = (params[CustomSynthParams.SECONDARY_WAVE] ?: 3f).roundToInt().coerceIn(0, 5)
        val sMix = (params[CustomSynthParams.SECONDARY_MIX] ?: 0.25f).coerceIn(0f, 1f)
        val baseFreq = (params[CustomSynthParams.BASE_FREQ_HZ] ?: 174f).coerceIn(55f, 660f)
        val semiOffset = (params[CustomSynthParams.SECONDARY_SEMITONES] ?: 7f).coerceIn(-24f, 24f)
        val detuneCents = (params[CustomSynthParams.DETUNE_CENTS] ?: 8f).coerceIn(0f, 35f)

        val filterMode = (params[CustomSynthParams.FILTER_MODE] ?: 0f).roundToInt().coerceIn(0, 3)
        val baseCutoff = (params[CustomSynthParams.CUTOFF_HZ] ?: 1400f).coerceIn(80f, sr * 0.42f)
        val resQ = (params[CustomSynthParams.RESONANCE_Q] ?: 1.4f).coerceIn(0.5f, 12f)
        val combAmt = (params[CustomSynthParams.COMB_AMOUNT] ?: 0.15f).coerceIn(0f, 0.75f)
        val combDelaySamples = ((params[CustomSynthParams.COMB_DELAY_MS] ?: 7.5f).coerceIn(1.5f, 24f) * sr * 0.001f)
            .toInt().coerceIn(4, COMB_BUF_SIZE - 2)

        val ampLfoWave = (params[CustomSynthParams.AMP_LFO_WAVE] ?: 0f).roundToInt().coerceIn(0, 2)
        val ampLfoRate = (params[CustomSynthParams.AMP_LFO_RATE] ?: 0.22f).coerceIn(0.03f, 4f)
        val ampLfoDepth = (params[CustomSynthParams.AMP_LFO_DEPTH] ?: 0.28f).coerceIn(0f, 0.85f)
        val driftRate = (params[CustomSynthParams.DRIFT_LFO_RATE] ?: 0.18f).coerceIn(0.04f, 3f)
        val driftDepth = (params[CustomSynthParams.DRIFT_LFO_DEPTH] ?: 0.25f).coerceIn(0f, 0.85f)

        val scatterDensity = (params[CustomSynthParams.SCATTER_DENSITY] ?: 0f).coerceIn(0f, 1f)
        val scatterSpan = (params[CustomSynthParams.SCATTER_PITCH_SPAN] ?: 0.5f).coerceIn(0f, 1f)
        val scatterDecayMs = (params[CustomSynthParams.SCATTER_DECAY_MS] ?: 90f).coerceIn(15f, 320f)
        val scatterBright = (params[CustomSynthParams.SCATTER_BRIGHTNESS] ?: 0.5f).coerceIn(0f, 1f)

        val warmth = (params[CustomSynthParams.WARMTH] ?: 0.25f).coerceIn(0f, 1f)
        val crackleAmt = (params[CustomSynthParams.CRACKLE] ?: 0f).coerceIn(0f, 1f)
        val spaceDelayMs = (params[CustomSynthParams.SPACE_DELAY_MS] ?: 110f).coerceIn(25f, 260f)
        val spaceMix = (params[CustomSynthParams.SPACE_MIX] ?: 0.22f).coerceIn(0f, 0.65f)
        val stereoWidth = (params[CustomSynthParams.STEREO_WIDTH] ?: 0.55f).coerceIn(0f, 1f)

        val detuneRatio = 2.0.pow(detuneCents / 1200.0)
        val secFreq = baseFreq * 2.0.pow(semiOffset / 12.0).toFloat()
        val ampLfoInc = ampLfoRate / sr
        val driftLfoInc = driftRate / sr
        val scatterProbPerSample = if (scatterDensity > 0.005f) {
            (scatterDensity * scatterDensity * 16f) / sr
        } else {
            0f
        }
        val crackleProb = if (crackleAmt > 0.005f) (crackleAmt * crackleAmt * 22f) / sr else 0f
        val spaceSamplesL = (spaceDelayMs * sr * 0.001f).toInt().coerceIn(32, SPACE_BUF_SIZE - 4)
        val spaceSamplesR = ((spaceDelayMs * (1.0f + 0.14f * stereoWidth)) * sr * 0.001f)
            .toInt().coerceIn(32, SPACE_BUF_SIZE - 4)
        val spaceFeedback = (0.28f + spaceMix * 0.52f).coerceAtMost(0.68f)

        for (i in 0 until frameCount) {
            // Advance LFOs
            ampLfoPhase += ampLfoInc
            if (ampLfoPhase >= 1.0) {
                ampLfoPhase -= 1.0
                if (ampLfoWave == 2) {
                    ampRandTarget = (rng.nextFloat() * 2f - 1f)
                }
            }
            val ampLfoVal = when (ampLfoWave) {
                0 -> sin(ampLfoPhase * 2.0 * PI).toFloat()
                1 -> (1.0 - 4.0 * abs(ampLfoPhase - 0.5)).toFloat()
                else -> {
                    ampRandSmooth += (ampRandTarget - ampRandSmooth) * (6f * ampLfoRate / sr).coerceIn(0.0001f, 0.05f)
                    ampRandSmooth
                }
            }
            driftLfoPhase += driftLfoInc
            if (driftLfoPhase >= 1.0) driftLfoPhase -= 1.0
            val driftVal = sin(driftLfoPhase * 2.0 * PI).toFloat()

            // Control-rate biquad update every 64 samples (smooth, low-CPU, zipper-free)
            if (controlCountdown <= 0) {
                controlCountdown = 64
                val modCutoff = (baseCutoff * 2.0.pow((driftVal * driftDepth * 1.15f).toDouble()).toFloat())
                    .coerceIn(55f, sr * 0.43f)
                when (filterMode) {
                    0 -> biquad.configureLowPass(sr, modCutoff, resQ)
                    1 -> biquad.configureBandPass(sr, modCutoff, resQ)
                    2 -> biquad.configureHighPass(sr, modCutoff, resQ)
                    else -> biquad.configureNotch(sr, modCutoff, resQ)
                }
            } else {
                controlCountdown--
            }

            // Shared white / pink / brown noise primitives per sample
            val white = (rng.nextFloat() * 2f - 1f)
            val pink = nextPink(white)
            brownState = (brownState * 0.992f + white * 0.065f).coerceIn(-1f, 1f)
            val brown = brownState * 1.85f

            val pitchDriftMul = 1.0 + driftVal * driftDepth * 0.012
            val pIncA = baseFreq * pitchDriftMul * twoPiOverSr
            val pIncB = baseFreq * detuneRatio * pitchDriftMul * twoPiOverSr
            pPhaseA = wrapPhase(pPhaseA + pIncA)
            pPhaseB = wrapPhase(pPhaseB + pIncB)

            val sIncA = secFreq * pitchDriftMul * twoPiOverSr
            val sIncB = secFreq * detuneRatio * pitchDriftMul * twoPiOverSr
            sPhaseA = wrapPhase(sPhaseA + sIncA)
            sPhaseB = wrapPhase(sPhaseB + sIncB)

            val primarySample = sampleWave(pWave, white, pink, brown, pPhaseA, pPhaseB, detuneCents > 0.5f)
            val secondarySample = if (sMix > 0.002f) {
                sampleWave(sWave, white, pink, brown, sPhaseA, sPhaseB, detuneCents > 0.5f)
            } else {
                0f
            }
            val rawSrc = primarySample * (1f - sMix * 0.55f) + secondarySample * (sMix * 0.72f)

            // Filter + Resonant Comb/Formant cavity
            var shaped = biquad.process(rawSrc)
            if (combAmt > 0.005f) {
                val readIdx = (combWrite - combDelaySamples + COMB_BUF_SIZE) and COMB_BUF_MASK
                val delayed = combBuf[readIdx]
                val combOut = shaped + delayed * combAmt
                combBuf[combWrite] = (shaped + delayed * combAmt * 0.72f).coerceIn(-2f, 2f)
                combWrite = (combWrite + 1) and COMB_BUF_MASK
                shaped = combOut * (1f / (1f + combAmt * 0.55f))
            }

            // Breathing amplitude LFO
            val ampMod = (1f - ampLfoDepth * 0.5f) + ampLfoVal * (ampLfoDepth * 0.5f)
            var core = shaped * ampMod

            // Analog tanh warmth
            if (warmth > 0.01f) {
                val drive = 1f + warmth * 2.6f
                core = tanh((core * drive).toDouble()).toFloat() / (1f + warmth * 0.45f)
            }

            // Vinyl dust crackle
            if (crackleProb > 0f && rng.nextFloat() < crackleProb) {
                crackleEnv = 0.25f + rng.nextFloat() * 0.55f * crackleAmt
                crackleSign = if (rng.nextFloat() < 0.5f) 1f else -1f
            }
            var dust = 0f
            if (crackleEnv > 0.0005f) {
                dust = crackleEnv * crackleSign
                crackleEnv *= 0.84f
            }

            // 4-voice polyphonic Poisson scatter events
            if (scatterProbPerSample > 0f && rng.nextFloat() < scatterProbPerSample) {
                val slot = scNextSlot
                scNextSlot = (scNextSlot + 1) % SCATTER_VOICES
                val pitchMin = (240f + scatterBright * 520f)
                val pitchHz = pitchMin * 2.0.pow((rng.nextFloat() * scatterSpan * 2.6f).toDouble()).toFloat()
                    .coerceAtMost(sr * 0.36f)
                scInc[slot] = pitchHz * twoPiOverSr
                scPhase[slot] = 0.0
                scEnv[slot] = 0.22f + rng.nextFloat() * 0.34f
                val decaySamples = (scatterDecayMs * (0.55f + rng.nextFloat() * 0.9f) * sr * 0.001f).coerceAtLeast(32f)
                scDecay[slot] = (0.001f).pow(1f / decaySamples)
                val pan = ((rng.nextFloat() * 2f - 1f) * stereoWidth * 0.75f).coerceIn(-0.85f, 0.85f)
                scPanL[slot] = (0.707f - pan * 0.35f).coerceIn(0.2f, 1f)
                scPanR[slot] = (0.707f + pan * 0.35f).coerceIn(0.2f, 1f)
            }

            var scL = 0f
            var scR = 0f
            for (v in 0 until SCATTER_VOICES) {
                val e = scEnv[v]
                if (e > 0.0004f) {
                    val ph = scPhase[v] + scInc[v]
                    scPhase[v] = if (ph > TWO_PI) ph - TWO_PI else ph
                    val ping = sin(ph).toFloat() * (1f - scatterBright * 0.45f) +
                        white * (scatterBright * 0.55f)
                    val sOut = ping * e
                    scL += sOut * scPanL[v]
                    scR += sOut * scPanR[v]
                    scEnv[v] = e * scDecay[v]
                }
            }

            // Stereo diffused space tail + micro stereo width
            val dryL = core + dust * 0.7f + scL
            val dryR = core + dust * 0.7f + scR

            val readL = (spaceWrite - spaceSamplesL + SPACE_BUF_SIZE) and SPACE_BUF_MASK
            val readR = (spaceWrite - spaceSamplesR + SPACE_BUF_SIZE) and SPACE_BUF_MASK
            val wetL = spaceBufL[readL]
            val wetR = spaceBufR[readR]

            // Cross-coupled feedback for lush stereo diffusion
            val fbL = (dryL * 0.65f + wetR * spaceFeedback).coerceIn(-1.5f, 1.5f)
            val fbR = (dryR * 0.65f + wetL * spaceFeedback).coerceIn(-1.5f, 1.5f)
            spaceBufL[spaceWrite] = fbL
            spaceBufR[spaceWrite] = fbR
            spaceWrite = (spaceWrite + 1) and SPACE_BUF_MASK

            val mixL = dryL * (1f - spaceMix * 0.35f) + wetL * spaceMix
            val mixR = dryR * (1f - spaceMix * 0.35f) + wetR * spaceMix

            // Mid-Side width scaling
            val mid = (mixL + mixR) * 0.5f
            val side = (mixL - mixR) * 0.5f * (0.25f + stereoWidth * 1.15f)

            outLeft[i] = SoftClipper.process(dcBlockerL.process((mid + side) * 0.68f))
            outRight[i] = SoftClipper.process(dcBlockerR.process((mid - side) * 0.68f))
        }
    }

    private fun nextPink(white: Float): Float {
        pk0 = 0.99886f * pk0 + white * 0.0555179f
        pk1 = 0.99332f * pk1 + white * 0.0750759f
        pk2 = 0.96900f * pk2 + white * 0.1538520f
        pk3 = 0.86650f * pk3 + white * 0.3104856f
        pk4 = 0.55000f * pk4 + white * 0.5329522f
        pk5 = -0.7616f * pk5 - white * 0.0168980f
        val out = (pk0 + pk1 + pk2 + pk3 + pk4 + pk5 + pk6 + white * 0.5362f) * 0.11f
        pk6 = white * 0.115926f
        return out
    }

    private fun sampleWave(
        wave: Int,
        white: Float,
        pink: Float,
        brown: Float,
        phaseA: Double,
        phaseB: Double,
        detuned: Boolean
    ): Float {
        return when (wave) {
            0 -> white * 0.58f
            1 -> pink * 0.85f
            2 -> brown * 0.92f
            3 -> {
                val a = sin(phaseA).toFloat() * 0.78f + sin(phaseA * 2.0).toFloat() * 0.18f
                if (detuned) (a + sin(phaseB).toFloat() * 0.68f) * 0.55f else a * 0.72f
            }
            4 -> {
                val a = triangleWave(phaseA)
                if (detuned) (a + triangleWave(phaseB)) * 0.45f else a * 0.68f
            }
            else -> {
                val a = tanh((sin(phaseA) * 2.4)).toFloat()
                if (detuned) (a + tanh((sin(phaseB) * 2.4)).toFloat()) * 0.42f else a * 0.60f
            }
        }
    }

    private fun triangleWave(phase: Double): Float {
        val norm = phase / TWO_PI
        return (1.0 - 4.0 * abs(norm - 0.5)).toFloat()
    }

    private fun wrapPhase(phase: Double): Double = if (phase >= TWO_PI) phase - TWO_PI else phase

    override fun reset() {
        biquad.reset()
        dcBlockerL.reset()
        dcBlockerR.reset()
        pk0 = 0f; pk1 = 0f; pk2 = 0f; pk3 = 0f; pk4 = 0f; pk5 = 0f; pk6 = 0f
        brownState = 0f
        pPhaseA = 0.0; pPhaseB = 0.0; sPhaseA = 0.0; sPhaseB = 0.0
        ampLfoPhase = 0.0; ampRandTarget = 0f; ampRandSmooth = 0f; driftLfoPhase = 0.0
        combBuf.fill(0f); combWrite = 0
        spaceBufL.fill(0f); spaceBufR.fill(0f); spaceWrite = 0
        scEnv.fill(0f); crackleEnv = 0f
        controlCountdown = 0
    }

    companion object {
        private const val TWO_PI = 2.0 * PI
        private const val COMB_BUF_SIZE = 2048
        private const val COMB_BUF_MASK = COMB_BUF_SIZE - 1
        private const val SPACE_BUF_SIZE = 16384
        private const val SPACE_BUF_MASK = SPACE_BUF_SIZE - 1
        private const val SCATTER_VOICES = 4
    }
}
