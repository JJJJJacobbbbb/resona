package com.resona.dsp

import com.resona.dsp.engine.ResonaAudioEngine
import com.resona.dsp.model.CustomSynthParams
import com.resona.dsp.model.EngineSnapshot
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.SpatialPosition
import com.resona.dsp.model.VoiceState
import com.resona.dsp.spatial.SpatialPanner
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ResonaDspTest {

    @Test
    fun allGeneratorsProduceFiniteNonSilentBoundedAudio() {
        val sampleRate = 44100f
        val frames = 22050 // 0.5 seconds
        val buffer = FloatArray(frames * 2)

        for (type in SoundSourceType.entries) {
            val engine = ResonaAudioEngine(sampleRate = sampleRate)
            engine.updateSnapshot(
                EngineSnapshot(
                    voices = listOf(
                        VoiceState(
                            id = "test-${type.id}",
                            type = type,
                            position = SpatialPosition(0f, 0.2f),
                            gain = 0.85f
                        )
                    ),
                    masterGain = 0.9f
                )
            )
            engine.renderInterleavedStereo(buffer, frames)

            var maxAbs = 0f
            for (sample in buffer) {
                assertTrue("${type.id} produced non-finite sample", sample.isFinite())
                val a = abs(sample)
                if (a > maxAbs) maxAbs = a
            }
            assertTrue("${type.id} exceeded soft-limiter bounds: $maxAbs", maxAbs <= 1.0f)
            // Thunder is stochastic and may be quiet in a 0.5s window; all continuous sources must have energy
            if (type != SoundSourceType.THUNDER) {
                assertTrue("${type.id} was unexpectedly silent", maxAbs > 0.001f)
            }
        }
    }

    @Test
    fun customSynthAllTemplatesAndWaveFilterMatrixStayFiniteAndBounded() {
        val sampleRate = 48000f
        val frames = 12000 // 0.25s per test case
        val buffer = FloatArray(frames * 2)

        // 1. All 5 curated starter templates
        for (tpl in CustomSynthParams.STARTER_TEMPLATES) {
            val engine = ResonaAudioEngine(sampleRate = sampleRate)
            engine.updateSnapshot(
                EngineSnapshot(
                    voices = listOf(
                        VoiceState(
                            id = "tpl-${tpl.name}",
                            type = SoundSourceType.CUSTOM_SYNTH,
                            position = SpatialPosition(0.3f, -0.2f),
                            gain = 0.9f,
                            params = tpl.params,
                            customName = tpl.name,
                            customAccentHex = tpl.accentHex
                        )
                    ),
                    masterGain = 0.95f
                )
            )
            engine.renderInterleavedStereo(buffer, frames)
            var maxAbs = 0f
            for (s in buffer) {
                assertTrue("Template ${tpl.name} produced non-finite sample", s.isFinite())
                val a = abs(s)
                if (a > maxAbs) maxAbs = a
            }
            assertTrue("Template ${tpl.name} exceeded [-1, 1]: $maxAbs", maxAbs <= 1.0f)
            assertTrue("Template ${tpl.name} was silent", maxAbs > 0.005f)
        }

        // 2. All 6 waveforms x 4 filter modes + extreme resonance/comb/scatter/warmth/space stress
        for (wave in 0..5) {
            for (filterMode in 0..3) {
                val extremeParams = CustomSynthParams.defaults() + mapOf(
                    CustomSynthParams.PRIMARY_WAVE to wave.toFloat(),
                    CustomSynthParams.SECONDARY_WAVE to ((wave + 3) % 6).toFloat(),
                    CustomSynthParams.SECONDARY_MIX to 0.5f,
                    CustomSynthParams.FILTER_MODE to filterMode.toFloat(),
                    CustomSynthParams.CUTOFF_HZ to 800f,
                    CustomSynthParams.RESONANCE_Q to 12.0f,
                    CustomSynthParams.COMB_AMOUNT to 0.75f,
                    CustomSynthParams.SCATTER_DENSITY to 1.0f,
                    CustomSynthParams.WARMTH to 1.0f,
                    CustomSynthParams.CRACKLE to 1.0f,
                    CustomSynthParams.SPACE_MIX to 0.65f,
                    CustomSynthParams.STEREO_WIDTH to 1.0f
                )
                val engine = ResonaAudioEngine(sampleRate = sampleRate)
                engine.updateSnapshot(
                    EngineSnapshot(
                        voices = listOf(
                            VoiceState(
                                id = "stress-$wave-$filterMode",
                                type = SoundSourceType.CUSTOM_SYNTH,
                                gain = 1.0f,
                                params = extremeParams
                            )
                        ),
                        masterGain = 1.0f
                    )
                )
                engine.renderInterleavedStereo(buffer, frames)
                for (s in buffer) {
                    assertTrue("Stress w=$wave f=$filterMode produced non-finite sample", s.isFinite())
                    assertTrue("Stress w=$wave f=$filterMode out of bounds: $s", s >= -1.0f && s <= 1.0f)
                }
            }
        }
    }

    @Test
    fun allVoicesSimultaneouslyAtMaxGainStayWithinClipperBounds() {
        val engine = ResonaAudioEngine()
        val voices = SoundSourceType.entries.mapIndexed { idx, type ->
            VoiceState(
                id = "v-$idx",
                type = type,
                position = SpatialPosition(0f, 0f),
                gain = 1.0f
            )
        }
        engine.updateSnapshot(EngineSnapshot(voices = voices, masterGain = 1.0f))

        val frames = 8192
        val out = FloatArray(frames * 2)
        engine.renderInterleavedStereo(out, frames)

        for (s in out) {
            assertTrue("Overload sample must remain finite", s.isFinite())
            assertTrue("Overload sample must stay in [-1, 1], got $s", s >= -1.0f && s <= 1.0f)
        }
    }

    @Test
    fun spatialPannerFollowsPanningAndDistancePhysics() {
        val center = SpatialPanner.compute(SpatialPosition(0f, 0f), spatialEnabled = true)
        val hardLeft = SpatialPanner.compute(SpatialPosition(-1f, 0f), spatialEnabled = true)
        val hardRight = SpatialPanner.compute(SpatialPosition(1f, 0f), spatialEnabled = true)
        val farFront = SpatialPanner.compute(SpatialPosition(0f, 1f), spatialEnabled = true)

        assertTrue("Center should be balanced", abs(center.leftGain - center.rightGain) < 0.001f)
        assertTrue("Hard left should favor left ear", hardLeft.leftGain > hardLeft.rightGain * 10f)
        assertTrue("Hard right should favor right ear", hardRight.rightGain > hardRight.leftGain * 10f)
        assertTrue("Far source should be quieter than center", farFront.leftGain < center.leftGain)
        assertTrue(
            "Far source should have lower air-absorption cutoff",
            farFront.airAbsorptionCutoffHz < center.airAbsorptionCutoffHz
        )
    }

    @Test
    fun binauralBeatsMaintainIndependentLeftRightChannels() {
        val engine = ResonaAudioEngine()
        engine.updateSnapshot(
            EngineSnapshot(
                voices = listOf(
                    VoiceState(
                        id = "binaural",
                        type = SoundSourceType.BINAURAL_BEAT,
                        gain = 0.8f,
                        params = mapOf("carrierHz" to 200f, "beatHz" to 12f)
                    )
                ),
                masterGain = 1.0f
            )
        )
        val frames = 4096
        val out = FloatArray(frames * 2)
        engine.renderInterleavedStereo(out, frames)

        var diffSum = 0f
        for (i in 0 until frames) {
            diffSum += abs(out[i * 2] - out[i * 2 + 1])
        }
        assertTrue("Left and right binaural channels must diverge in phase", diffSum > 10f)
    }
}
