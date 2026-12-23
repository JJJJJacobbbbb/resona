package com.resona.app.ui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

/**
 * Hardware linear-motor tactile engine using Android VibrationEffect.Composition primitives
 * (PRIMITIVE_CLICK, PRIMITIVE_LOW_TICK, PRIMITIVE_THUD, PRIMITIVE_QUICK_RISE) for crisp,
 * nuanced physical feedback on X-axis linear motors, with graceful fallbacks on older devices.
 */
object ResonaHapticsConfig {
    @Volatile
    var enabled: Boolean = true
}

class ResonaHaptics(
    private val view: View,
    context: Context
) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val hasVibrator: Boolean = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)

    private fun playPrimitive(
        primitiveId: Int,
        scale: Float,
        fallbackDurationMs: Long,
        fallbackAmplitude: Int,
        fallbackViewFlag: Int
    ) {
        if (!ResonaHapticsConfig.enabled) return
        val v = vibrator
        if (hasVibrator && v != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val played = runCatching {
                if (v.areAllPrimitivesSupported(primitiveId)) {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(primitiveId, scale.coerceIn(0.1f, 1f))
                        .compose()
                    v.vibrate(effect)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (played) return
        }

        if (hasVibrator && v != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val played = runCatching {
                v.vibrate(VibrationEffect.createOneShot(fallbackDurationMs, fallbackAmplitude))
                true
            }.getOrDefault(false)
            if (played) return
        }

        @Suppress("DEPRECATION")
        view.performHapticFeedback(
            fallbackViewFlag,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
        )
    }

    /** Ultra-crisp 5ms mechanical micro-click on touch-down. */
    fun pressDown() {
        val prim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            VibrationEffect.Composition.PRIMITIVE_CLICK
        } else {
            0
        }
        playPrimitive(
            primitiveId = prim,
            scale = 0.52f,
            fallbackDurationMs = 8L,
            fallbackAmplitude = 72,
            fallbackViewFlag = HapticFeedbackConstants.KEYBOARD_TAP
        )
    }

    /** Fine mechanical detent tick for the 89-tick groove scrubber & axis crossings. */
    fun tick() {
        val prim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            VibrationEffect.Composition.PRIMITIVE_TICK
        } else {
            0
        }
        playPrimitive(
            primitiveId = prim,
            scale = 0.42f,
            fallbackDurationMs = 5L,
            fallbackAmplitude = 48,
            fallbackViewFlag = HapticFeedbackConstants.CLOCK_TICK
        )
    }

    /** Decisive mechanical click for Play/Pause, vinyl swipe swap, and save. */
    fun confirm() {
        val prim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            VibrationEffect.Composition.PRIMITIVE_CLICK
        } else {
            0
        }
        playPrimitive(
            primitiveId = prim,
            scale = 0.85f,
            fallbackDurationMs = 14L,
            fallbackAmplitude = 135,
            fallbackViewFlag = HapticFeedbackConstants.CONTEXT_CLICK
        )
    }

    /** Magnetic unstick pulse when lifting a sound orb off the vinyl. */
    fun dragStart() {
        val prim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            VibrationEffect.Composition.PRIMITIVE_TICK
        } else {
            0
        }
        playPrimitive(
            primitiveId = prim,
            scale = 0.56f,
            fallbackDurationMs = 10L,
            fallbackAmplitude = 90,
            fallbackViewFlag = HapticFeedbackConstants.LONG_PRESS
        )
    }

    /** Deep, weighted touchdown thump when an orb lands back onto the vinyl platter. */
    fun dragEnd() {
        val prim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect.Composition.PRIMITIVE_THUD
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            VibrationEffect.Composition.PRIMITIVE_CLICK
        } else {
            0
        }
        playPrimitive(
            primitiveId = prim,
            scale = 0.68f,
            fallbackDurationMs = 14L,
            fallbackAmplitude = 110,
            fallbackViewFlag = HapticFeedbackConstants.CLOCK_TICK
        )
    }

    /** Soft liquid-fusion pop when two orbs enter metaball attraction range. */
    fun metaballSnap() {
        val prim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            VibrationEffect.Composition.PRIMITIVE_TICK
        } else {
            0
        }
        playPrimitive(
            primitiveId = prim,
            scale = 0.48f,
            fallbackDurationMs = 7L,
            fallbackAmplitude = 64,
            fallbackViewFlag = HapticFeedbackConstants.CONTEXT_CLICK
        )
    }
}

@Composable
fun rememberResonaHaptics(): ResonaHaptics {
    val view = LocalView.current
    val context = LocalContext.current
    return remember(view, context) { ResonaHaptics(view, context) }
}
