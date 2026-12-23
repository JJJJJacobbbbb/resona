package com.resona.dsp.generator

/**
 * Contract for a single procedural mono sound generator.
 * Implementations must be stateful, self-contained, and allocation-free inside [generate].
 */
interface SoundGenerator {
    /**
     * Fills [out] indices `0 until frameCount` with mono PCM samples nominally in `[-1f, 1f]`.
     */
    fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>)

    /** Resets internal filter and oscillator state. */
    fun reset()
}

/**
 * Contract for sound sources whose physical effect requires independent Left/Right channels
 * (e.g. Binaural Beats where L and R carry slightly different carrier frequencies).
 */
interface StereoSoundGenerator : SoundGenerator {
    fun generateStereo(
        outLeft: FloatArray,
        outRight: FloatArray,
        frameCount: Int,
        sampleRate: Float,
        params: Map<String, Float>
    )

    override fun generate(out: FloatArray, frameCount: Int, sampleRate: Float, params: Map<String, Float>) {
        // Fallback mono mix if invoked as mono
        generateStereo(out, out, frameCount, sampleRate, params)
    }
}
