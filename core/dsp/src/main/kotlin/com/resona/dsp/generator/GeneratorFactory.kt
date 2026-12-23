package com.resona.dsp.generator

import com.resona.dsp.model.SoundSourceType

/**
 * Pure factory decoupling [com.resona.dsp.engine.ResonaAudioEngine] from concrete generator classes.
 */
object GeneratorFactory {
    fun create(type: SoundSourceType, seedOffset: Int = 0): SoundGenerator = when (type) {
        SoundSourceType.RAIN -> RainGenerator(404 + seedOffset)
        SoundSourceType.WIND -> WindGenerator(505 + seedOffset)
        SoundSourceType.THUNDER -> ThunderGenerator(606 + seedOffset)
        SoundSourceType.OCEAN -> OceanWavesGenerator(707 + seedOffset)
        SoundSourceType.FIREPLACE -> FireplaceGenerator(808 + seedOffset)
        SoundSourceType.STREAM -> StreamGenerator(909 + seedOffset)
        SoundSourceType.WHITE_NOISE -> WhiteNoiseGenerator(101 + seedOffset)
        SoundSourceType.PINK_NOISE -> PinkNoiseGenerator(202 + seedOffset)
        SoundSourceType.BROWN_NOISE -> BrownNoiseGenerator(303 + seedOffset)
        SoundSourceType.VINYL -> VinylCrackleGenerator(1001 + seedOffset)
        SoundSourceType.SINGING_BOWL -> SingingBowlGenerator(1102 + seedOffset)
        SoundSourceType.AMBIENT_PAD -> AmbientPadGenerator()
        SoundSourceType.BINAURAL_BEAT -> BinauralBeatGenerator()
        SoundSourceType.CUSTOM_SYNTH -> CustomSynthGenerator(1203 + seedOffset)
    }
}
