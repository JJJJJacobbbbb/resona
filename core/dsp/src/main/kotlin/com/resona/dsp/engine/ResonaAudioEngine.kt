package com.resona.dsp.engine

import com.resona.dsp.filter.BiquadFilter
import com.resona.dsp.filter.DcBlocker
import com.resona.dsp.filter.ParameterSmoother
import com.resona.dsp.filter.SoftClipper
import com.resona.dsp.generator.GeneratorFactory
import com.resona.dsp.generator.SoundGenerator
import com.resona.dsp.generator.StereoSoundGenerator
import com.resona.dsp.model.EngineSnapshot
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.VoiceState
import com.resona.dsp.spatial.SpatialPanner
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time lock-free stereo DSP mixer for Resona.
 *
 * Threading contract:
 * - [updateSnapshot] and [triggerTransitionChime] may be called from any thread (UI / ViewModel).
 * - [renderInterleavedStereo] must be called exclusively from a single audio rendering thread.
 * - [readMeterSnapshot] may be called from the UI thread at 60/120Hz for orb visualization.
 */
class ResonaAudioEngine(
    val sampleRate: Float = 44100f,
    private val maxBlockFrames: Int = 2048
) {
    private class VoiceRuntime(
        val type: SoundSourceType,
        val generator: SoundGenerator,
        sampleRate: Float
    ) {
        val gainSmoother = ParameterSmoother(0f, timeConstantMs = 30f, sampleRate = sampleRate)
        val leftGainSmoother = ParameterSmoother(0.7071f, timeConstantMs = 25f, sampleRate = sampleRate)
        val rightGainSmoother = ParameterSmoother(0.7071f, timeConstantMs = 25f, sampleRate = sampleRate)
        val airFilter = BiquadFilter()
        var lastCutoffHz: Float = -1f
        var lastRms: Float = 0f
    }

    private val snapshotRef = AtomicReference(EngineSnapshot())
    private val meterRef = AtomicReference<Map<String, Float>>(emptyMap())
    private val chimeRequested = AtomicBoolean(false)

    // Audio-thread-only state
    private val activeVoices = LinkedHashMap<String, VoiceRuntime>()
    private val voiceIdBuffer = HashSet<String>()
    private val masterGainSmoother = ParameterSmoother(0.85f, timeConstantMs = 35f, sampleRate = sampleRate)
    private val dcBlockerL = DcBlocker()
    private val dcBlockerR = DcBlocker()

    // Pre-allocated scratch buffers (zero GC in render hot path)
    private val monoScratch = FloatArray(maxBlockFrames)
    private val leftScratch = FloatArray(maxBlockFrames)
    private val rightScratch = FloatArray(maxBlockFrames)
    private val mixLeft = FloatArray(maxBlockFrames)
    private val mixRight = FloatArray(maxBlockFrames)

    // Gentle transition chime state (used by Focus Pomodoro milestones)
    private var chimeEnv = 0f
    private var chimePhase1 = 0.0
    private var chimePhase2 = 0.0
    private var meterFrameAccumulator = 0
    private var seedCounter = 0

    fun updateSnapshot(snapshot: EngineSnapshot) {
        snapshotRef.set(snapshot)
    }

    fun triggerTransitionChime() {
        chimeRequested.set(true)
    }

    fun readMeterSnapshot(): Map<String, Float> = meterRef.get()

    /**
     * Renders [frameCount] stereo frames into [interleavedOut] (`size >= frameCount * 2`).
     * Output samples are guaranteed finite and soft-limited within `[-1.0f, 1.0f]`.
     */
    fun renderInterleavedStereo(interleavedOut: FloatArray, frameCount: Int) {
        require(interleavedOut.size >= frameCount * 2) {
            "interleavedOut size (${interleavedOut.size}) must be >= frameCount * 2 (${frameCount * 2})"
        }
        var offset = 0
        while (offset < frameCount) {
            val chunk = minOf(maxBlockFrames, frameCount - offset)
            renderChunk(interleavedOut, offset, chunk)
            offset += chunk
        }
    }

    private fun renderChunk(interleavedOut: FloatArray, frameOffset: Int, frames: Int) {
        val snapshot = snapshotRef.get()
        reconcileVoices(snapshot.voices)

        mixLeft.fill(0f, 0, frames)
        mixRight.fill(0f, 0, frames)

        for (vIndex in snapshot.voices.indices) {
            val voiceState = snapshot.voices[vIndex]
            val runtime = activeVoices[voiceState.id] ?: continue
            val targetVoiceGain = voiceState.effectiveGain

            val spatial = SpatialPanner.compute(voiceState.position, snapshot.spatialEnabled)

            if (runtime.generator is StereoSoundGenerator) {
                runtime.generator.generateStereo(leftScratch, rightScratch, frames, sampleRate, voiceState.params)
                var sumSq = 0f
                if (voiceState.type.isNativeStereo) {
                    for (i in 0 until frames) {
                        val g = runtime.gainSmoother.process(targetVoiceGain)
                        val l = leftScratch[i] * g
                        val r = rightScratch[i] * g
                        mixLeft[i] += l
                        mixRight[i] += r
                        sumSq += (l * l + r * r) * 0.5f
                    }
                } else {
                    // Spatialized stereo (Custom Synth): preserves stereo width & space tail while obeying 2D vinyl pan!
                    for (i in 0 until frames) {
                        val g = runtime.gainSmoother.process(targetVoiceGain)
                        val lg = runtime.leftGainSmoother.process(spatial.leftGain)
                        val rg = runtime.rightGainSmoother.process(spatial.rightGain)
                        val l = leftScratch[i] * g * lg
                        val r = rightScratch[i] * g * rg
                        mixLeft[i] += l
                        mixRight[i] += r
                        sumSq += (l * l + r * r) * 0.5f
                    }
                }
                runtime.lastRms = sqrt(sumSq / frames)
            } else {
                runtime.generator.generate(monoScratch, frames, sampleRate, voiceState.params)
                if (kotlin.math.abs(spatial.airAbsorptionCutoffHz - runtime.lastCutoffHz) > 15f) {
                    runtime.airFilter.configureLowPass(sampleRate, spatial.airAbsorptionCutoffHz, 0.7071f)
                    runtime.lastCutoffHz = spatial.airAbsorptionCutoffHz
                }
                var sumSq = 0f
                for (i in 0 until frames) {
                    val g = runtime.gainSmoother.process(targetVoiceGain)
                    val lPan = runtime.leftGainSmoother.process(spatial.leftGain)
                    val rPan = runtime.rightGainSmoother.process(spatial.rightGain)
                    val filtered = runtime.airFilter.process(monoScratch[i]) * g
                    mixLeft[i] += filtered * lPan
                    mixRight[i] += filtered * rPan
                    sumSq += filtered * filtered
                }
                runtime.lastRms = sqrt(sumSq / frames)
            }
        }

        // Optional gentle focus chime overlay
        if (chimeRequested.getAndSet(false)) {
            chimeEnv = 0.45f
            chimePhase1 = 0.0
            chimePhase2 = 0.0
        }
        val twoPiOverSr = (2.0 * PI) / sampleRate
        val targetMaster = snapshot.effectiveMasterGain

        for (i in 0 until frames) {
            var chimeSample = 0f
            if (chimeEnv > 0.0005f) {
                chimePhase1 += 528.0 * twoPiOverSr
                chimePhase2 += (528.0 * 2.756) * twoPiOverSr
                chimeSample = (sin(chimePhase1).toFloat() * 0.7f + sin(chimePhase2).toFloat() * 0.3f) * chimeEnv
                chimeEnv *= 0.99993f
            }

            val mGain = masterGainSmoother.process(targetMaster)
            val rawL = dcBlockerL.process(mixLeft[i] * mGain + chimeSample)
            val rawR = dcBlockerR.process(mixRight[i] * mGain + chimeSample)

            val outIdx = (frameOffset + i) * 2
            interleavedOut[outIdx] = SoftClipper.process(rawL)
            interleavedOut[outIdx + 1] = SoftClipper.process(rawR)
        }

        // Publish RMS meter frame at ~25Hz and skip allocation if levels are unchanged
        meterFrameAccumulator += frames
        if (meterFrameAccumulator >= (sampleRate / 25f).toInt()) {
            meterFrameAccumulator = 0
            val prev = meterRef.get()
            if (activeVoices.isEmpty()) {
                if (prev.isNotEmpty()) meterRef.set(emptyMap())
            } else {
                var changed = prev.size != activeVoices.size
                if (!changed) {
                    for ((id, rt) in activeVoices) {
                        val oldVal = prev[id]
                        if (oldVal == null || kotlin.math.abs(oldVal - rt.lastRms.coerceIn(0f, 1f)) > 0.006f) {
                            changed = true
                            break
                        }
                    }
                }
                if (changed) {
                    val map = HashMap<String, Float>(activeVoices.size)
                    for ((id, rt) in activeVoices) {
                        map[id] = rt.lastRms.coerceIn(0f, 1f)
                    }
                    meterRef.set(map)
                }
            }
        }
    }

    private fun reconcileVoices(desired: List<VoiceState>) {
        voiceIdBuffer.clear()
        for (i in desired.indices) {
            val v = desired[i]
            voiceIdBuffer.add(v.id)
            val existing = activeVoices[v.id]
            if (existing == null || existing.type != v.type) {
                seedCounter += 37
                activeVoices[v.id] = VoiceRuntime(
                    type = v.type,
                    generator = GeneratorFactory.create(v.type, seedCounter),
                    sampleRate = sampleRate
                )
            }
        }
        val iterator = activeVoices.keys.iterator()
        while (iterator.hasNext()) {
            if (!voiceIdBuffer.contains(iterator.next())) {
                iterator.remove()
            }
        }
    }

    fun reset() {
        activeVoices.values.forEach { it.generator.reset() }
        dcBlockerL.reset()
        dcBlockerR.reset()
        chimeEnv = 0f
    }
}
