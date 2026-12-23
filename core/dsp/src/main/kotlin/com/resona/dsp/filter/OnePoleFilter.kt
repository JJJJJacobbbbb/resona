package com.resona.dsp.filter

import kotlin.math.exp
import kotlin.math.tanh

/**
 * Exponential one-pole parameter smoother to eliminate zipper noise during UI drags.
 */
class ParameterSmoother(
    initialValue: Float = 0f,
    timeConstantMs: Float = 25f,
    sampleRate: Float = 44100f
) {
    private var current: Float = initialValue
    private val coeff: Float = exp(-1.0 / (timeConstantMs * 0.001 * sampleRate)).toFloat()

    fun setImmediate(value: Float) {
        current = value
    }

    fun process(target: Float): Float {
        current = target + coeff * (current - target)
        return current
    }

    val value: Float get() = current
}

/**
 * High-pass DC offset blocker (y[n] = x[n] - x[n-1] + R * y[n-1]) to keep PCM centered at 0.
 */
class DcBlocker(private val r: Float = 0.995f) {
    private var prevIn = 0f
    private var prevOut = 0f

    fun process(input: Float): Float {
        val out = input - prevIn + r * prevOut
        prevIn = input
        prevOut = if (out > -1e-20f && out < 1e-20f) 0f else out
        return out
    }

    fun reset() {
        prevIn = 0f
        prevOut = 0f
    }
}

/**
 * Smooth hyperbolic-tangent soft limiter preventing harsh digital clipping when summing many voices.
 */
object SoftClipper {
    fun process(sample: Float): Float {
        if (!sample.isFinite()) return 0f
        // Linear near zero, saturates smoothly toward +/- 1.0f
        return tanh(sample.toDouble()).toFloat()
    }
}
