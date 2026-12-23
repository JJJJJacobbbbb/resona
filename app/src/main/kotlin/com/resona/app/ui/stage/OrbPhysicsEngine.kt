package com.resona.app.ui.stage

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Per-droplet real-time sessile surface-tension & planar inertia physical state:
 * - Droplets ALWAYS stay physically adhered (zHeight = 0) flush to the vinyl grooves:
 *   never floating or detaching when pressed, selected, or dragged.
 * - Touch/tap/release produce only subtle radial surface-tension capillary squash & viscous glide.
 */
internal class OrbPhysicsState(
    val phaseSeed: Float,
    initialSpawnScale: Float = 1f
) {
    var zHeight: Float = 0f
    var zVelocity: Float = 0f

    // Smooth surface-tension emergence scale when a user adds a brand-new droplet to the active vinyl
    var spawnScale: Float = initialSpawnScale
    var spawnScaleVelocity: Float = 0f

    var radialSquash: Float = 0f
    var radialSquashVelocity: Float = 0f

    // Planar glide velocity in normalized stage units per second (-1..1 space)
    var slideVelX: Float = 0f
    var slideVelY: Float = 0f
    // Smoothed live drag velocity for organic capillary elongation while sliding across vinyl
    var dragVelX: Float = 0f
    var dragVelY: Float = 0f

    var landingRipple: Float = 1f
    var landingRippleStrength: Float = 0f

    var smoothRms: Float = 0f
    var fluidEnergy: Float = 0f
    var fluidTime: Float = phaseSeed

    var isPressed: Boolean = false
    var isHeld: Boolean = false

    /** Subtle Frame-0 tactile capillary squash when a finger touches the droplet (stays flat on vinyl). */
    fun onTouchDown() {
        isPressed = true
        radialSquashVelocity += 1.4f
    }

    fun onPickUp() {
        isPressed = false
        isHeld = true
        slideVelX = 0f
        slideVelY = 0f
        radialSquashVelocity -= 1.0f
    }

    fun onDrop(releaseNormVelX: Float, releaseNormVelY: Float) {
        isPressed = false
        isHeld = false
        dragVelX = 0f
        dragVelY = 0f
        slideVelX = releaseNormVelX.coerceIn(-2.5f, 2.5f)
        slideVelY = releaseNormVelY.coerceIn(-2.5f, 2.5f)
    }

    fun onTapSelect() {
        isPressed = false
        radialSquashVelocity += 1.6f
    }

    fun onTapRelease() {
        isPressed = false
        radialSquashVelocity -= 1.0f
    }

    fun step(
        dt: Float,
        isPlaying: Boolean,
        isMuted: Boolean,
        isSelected: Boolean,
        rms: Float
    ): Boolean {
        val clampedDt = dt.coerceIn(0.001f, 0.033f)

        // Strictly adhered to the vinyl surface at all times (zero floating/levitation)
        zHeight = 0f
        zVelocity = 0f

        // Smooth surface-tension bloom for newly added droplets (already-present droplets stay at 1.0f)
        if (abs(1f - spawnScale) > 0.001f || abs(spawnScaleVelocity) > 0.002f) {
            val spawnAcc = (1f - spawnScale) * 210f - spawnScaleVelocity * 16.5f
            spawnScaleVelocity += spawnAcc * clampedDt
            spawnScale = (spawnScale + spawnScaleVelocity * clampedDt).coerceIn(0.04f, 1.08f)
            if (abs(1f - spawnScale) < 0.001f && abs(spawnScaleVelocity) < 0.002f) {
                spawnScale = 1f
                spawnScaleVelocity = 0f
            }
        }

        // Surface-tension radial squash-and-recover spring
        val squashStiffness = 220f
        val squashDamping = 16f
        val squashAcc = -radialSquash * squashStiffness - radialSquashVelocity * squashDamping
        radialSquashVelocity += squashAcc * clampedDt
        radialSquash = (radialSquash + radialSquashVelocity * clampedDt).coerceIn(-0.08f, 0.12f)
        if (abs(radialSquash) < 0.0005f && abs(radialSquashVelocity) < 0.001f) {
            radialSquash = 0f
            radialSquashVelocity = 0f
        }

        // Smoothly decay live drag velocity if finger holds still on a droplet
        if (isHeld && (abs(dragVelX) > 0.004f || abs(dragVelY) > 0.004f)) {
            val holdDecay = exp(-12f * clampedDt)
            dragVelX *= holdDecay
            dragVelY *= holdDecay
            if (hypot(dragVelX, dragVelY) < 0.01f) {
                dragVelX = 0f
                dragVelY = 0f
            }
        }

        // Viscous wet friction decay when sliding after release
        if (!isHeld && (abs(slideVelX) > 0.005f || abs(slideVelY) > 0.005f)) {
            val decay = exp(-7.2f * clampedDt)
            slideVelX *= decay
            slideVelY *= decay
            if (hypot(slideVelX, slideVelY) < 0.015f) {
                slideVelX = 0f
                slideVelY = 0f
            }
        }

        if (landingRipple < 1f) {
            landingRipple = (landingRipple + clampedDt * 1.75f).coerceAtMost(1f)
        }

        val targetRms = if (isPlaying && !isMuted) rms.coerceIn(0f, 1f) else 0f
        smoothRms += (targetRms - smoothRms) * (clampedDt * 7.0f).coerceAtMost(1f)
        if (targetRms == 0f && smoothRms < 0.003f) {
            smoothRms = 0f
        }

        val targetFluid = if (isPlaying && !isMuted) {
            (0.32f + smoothRms * 0.65f).coerceIn(0.28f, 0.95f)
        } else if (isSelected || isHeld) {
            0.34f
        } else {
            0f
        }
        fluidEnergy += (targetFluid - fluidEnergy) * (clampedDt * 4.5f).coerceAtMost(1f)
        if (targetFluid == 0f && fluidEnergy < 0.005f) {
            fluidEnergy = 0f
        }
        val timeRate = 0.22f + fluidEnergy * 0.95f
        fluidTime += clampedDt * timeRate

        return false
    }

    fun isSettled(isSelected: Boolean): Boolean {
        return !isHeld &&
            !isPressed &&
            !isSelected &&
            abs(1f - spawnScale) <= 0.001f &&
            abs(spawnScaleVelocity) <= 0.002f &&
            abs(radialSquash) < 0.0005f &&
            abs(radialSquashVelocity) < 0.001f &&
            abs(slideVelX) <= 0.005f &&
            abs(slideVelY) <= 0.005f &&
            landingRipple >= 1f &&
            fluidEnergy < 0.005f
    }
}
