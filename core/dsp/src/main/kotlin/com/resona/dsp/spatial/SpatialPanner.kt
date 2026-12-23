package com.resona.dsp.spatial

import com.resona.dsp.model.SpatialPosition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Computed psychoacoustic parameters for rendering a mono voice in 2D space.
 */
data class SpatialGains(
    val leftGain: Float,
    val rightGain: Float,
    val airAbsorptionCutoffHz: Float
)

/**
 * Maps a 2D [SpatialPosition] into constant-power stereo panning, inverse-distance rolloff,
 * and air-absorption low-pass cutoff (distant sources sound warmer and darker).
 */
object SpatialPanner {
    private const val MIN_CUTOFF_HZ = 1400f
    private const val MAX_CUTOFF_HZ = 18000f
    private const val HALF_PI = (PI * 0.5).toFloat()

    fun compute(position: SpatialPosition, spatialEnabled: Boolean): SpatialGains {
        if (!spatialEnabled) {
            return SpatialGains(
                leftGain = 0.7071f,
                rightGain = 0.7071f,
                airAbsorptionCutoffHz = MAX_CUTOFF_HZ
            )
        }

        val x = position.clampedX
        val y = position.clampedY
        val dist = position.distance.coerceIn(0f, 1.4142f)

        // Constant-power pan law: x in [-1, 1] -> angle in [0, pi/2]
        val panAngle = ((x + 1f) * 0.5f) * HALF_PI
        val panLeft = cos(panAngle)
        val panRight = sin(panAngle)

        // Smooth distance rolloff: 1.0 at center, ~0.28 at outer corner
        val distanceAttenuation = 1f / (1f + 1.8f * dist * dist)

        // Subtle rear attenuation (sources behind the listener at y < 0 sound slightly darker)
        val rearDarkening = if (y < 0f) 1f + 0.35f * y else 1f

        val normalizedDist = (dist / 1.4142f).coerceIn(0f, 1f)
        val cutoff = (MAX_CUTOFF_HZ * (1f - 0.88f * normalizedDist) * rearDarkening)
            .coerceIn(MIN_CUTOFF_HZ, MAX_CUTOFF_HZ)

        return SpatialGains(
            leftGain = panLeft * distanceAttenuation,
            rightGain = panRight * distanceAttenuation,
            airAbsorptionCutoffHz = cutoff
        )
    }
}
