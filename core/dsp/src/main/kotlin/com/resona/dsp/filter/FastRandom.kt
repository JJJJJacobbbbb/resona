package com.resona.dsp.filter

/**
 * Allocation-free XorShift32 pseudo-random number generator suitable for real-time audio threads.
 * Deterministic when initialized with an explicit non-zero seed, enabling repeatable unit tests.
 */
class FastRandom(seed: Int = 0x2F6E2B1) {
    private var state: Int = if (seed == 0) 0x2F6E2B1 else seed

    fun nextInt(): Int {
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        state = x
        return x
    }

    /** Uniform float in [0f, 1f). */
    fun nextFloat(): Float {
        return (nextInt() ushr 8) * (1f / 16777216f)
    }

    /** Uniform bipolar float in [-1f, 1f]. */
    fun nextBipolar(): Float {
        return nextFloat() * 2f - 1f
    }
}
