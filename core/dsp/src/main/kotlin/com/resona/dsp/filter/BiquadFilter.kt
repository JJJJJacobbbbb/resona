package com.resona.dsp.filter

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Direct Form II Transposed Biquad Filter (Robert Bristow-Johnson Audio EQ Cookbook).
 * Zero allocations during [process]; safe for continuous real-time sample rendering.
 */
class BiquadFilter {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f

    private var z1 = 0f
    private var z2 = 0f

    fun configureLowPass(sampleRate: Float, cutoffHz: Float, q: Float = 0.7071f) {
        val fc = cutoffHz.coerceIn(20f, sampleRate * 0.45f)
        val safeQ = q.coerceIn(0.1f, 20f)
        val w0 = (2.0 * PI * fc / sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)

        val a0 = 1.0 + alpha
        b0 = ((1.0 - cosW0) * 0.5 / a0).toFloat()
        b1 = ((1.0 - cosW0) / a0).toFloat()
        b2 = b0
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun configureHighPass(sampleRate: Float, cutoffHz: Float, q: Float = 0.7071f) {
        val fc = cutoffHz.coerceIn(20f, sampleRate * 0.45f)
        val safeQ = q.coerceIn(0.1f, 20f)
        val w0 = (2.0 * PI * fc / sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)

        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW0) * 0.5 / a0).toFloat()
        b1 = (-(1.0 + cosW0) / a0).toFloat()
        b2 = b0
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun configureBandPass(sampleRate: Float, centerHz: Float, q: Float = 1.0f) {
        val fc = centerHz.coerceIn(20f, sampleRate * 0.45f)
        val safeQ = q.coerceIn(0.1f, 30f)
        val w0 = (2.0 * PI * fc / sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)

        val a0 = 1.0 + alpha
        b0 = (alpha / a0).toFloat()
        b1 = 0f
        b2 = (-alpha / a0).toFloat()
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun configureNotch(sampleRate: Float, centerHz: Float, q: Float = 1.0f) {
        val fc = centerHz.coerceIn(20f, sampleRate * 0.45f)
        val safeQ = q.coerceIn(0.1f, 30f)
        val w0 = (2.0 * PI * fc / sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * safeQ)

        val a0 = 1.0 + alpha
        b0 = (1.0 / a0).toFloat()
        b1 = ((-2.0 * cosW0) / a0).toFloat()
        b2 = (1.0 / a0).toFloat()
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun process(input: Float): Float {
        val output = b0 * input + z1
        z1 = b1 * input - a1 * output + z2
        z2 = b2 * input - a2 * output
        // Flush denormals to avoid CPU stalls on ARM processors
        if (z1 > -1e-20f && z1 < 1e-20f) z1 = 0f
        if (z2 > -1e-20f && z2 < 1e-20f) z2 = 0f
        return output
    }

    fun reset() {
        z1 = 0f
        z2 = 0f
    }
}
