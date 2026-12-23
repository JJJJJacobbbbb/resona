package com.resona.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment

/**
 * Restrained motion-token scale for Resona, aligned with transitions.dev principles:
 * - Single calm smooth-out easing (`cubic-bezier(0.22, 1, 0.36, 1)`) for surfaces, swaps, and slides
 * - Asymmetric open/close timing (enters ~220–250ms, exits ~130–150ms, never bouncing a close)
 * - Automatic zero-duration degradation when OS Animator Duration Scale is 0 (Reduce Motion)
 */
object ResonaMotion {
    val EaseSmoothOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    const val DurationQuick = 140
    const val DurationSwap = 190
    const val DurationOpen = 240
    const val DurationExpand = 220

    fun tabSwitch(reduced: Boolean): ContentTransform {
        if (reduced) return EnterTransition.None togetherWith ExitTransition.None
        return (fadeIn(tween(210, easing = EaseSmoothOut)) +
            scaleIn(initialScale = 0.986f, animationSpec = tween(210, easing = EaseSmoothOut))) togetherWith
            fadeOut(tween(130, easing = EaseSmoothOut))
    }

    fun textSwap(direction: Int, travelPx: Int, reduced: Boolean): ContentTransform {
        if (reduced) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
        val offset = if (direction >= 0) travelPx else -travelPx
        return ContentTransform(
            targetContentEnter = fadeIn(tween(DurationOpen, easing = EaseSmoothOut)) +
                slideInVertically(tween(DurationOpen, easing = EaseSmoothOut)) { offset },
            initialContentExit = fadeOut(tween(DurationQuick, easing = EaseSmoothOut)) +
                slideOutVertically(tween(DurationQuick, easing = EaseSmoothOut)) { -offset / 2 },
            sizeTransform = null
        )
    }

    fun subtitleSwap(reduced: Boolean): ContentTransform {
        if (reduced) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
        return ContentTransform(
            targetContentEnter = fadeIn(tween(170, easing = EaseSmoothOut)),
            initialContentExit = fadeOut(tween(110, easing = EaseSmoothOut)),
            sizeTransform = null
        )
    }

    fun iconSwap(reduced: Boolean): ContentTransform {
        if (reduced) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
        return ContentTransform(
            targetContentEnter = fadeIn(tween(180, easing = EaseSmoothOut)) +
                scaleIn(initialScale = 0.82f, animationSpec = tween(180, easing = EaseSmoothOut)),
            initialContentExit = fadeOut(tween(110, easing = EaseSmoothOut)) +
                scaleOut(targetScale = 0.86f, animationSpec = tween(110, easing = EaseSmoothOut)),
            sizeTransform = null
        )
    }

    fun sideBySide(forward: Boolean, travelPx: Int, reduced: Boolean): ContentTransform {
        if (reduced) return ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)
        val dir = if (forward) 1 else -1
        return ContentTransform(
            targetContentEnter = fadeIn(tween(DurationOpen, easing = EaseSmoothOut)) +
                slideInHorizontally(tween(DurationOpen, easing = EaseSmoothOut)) { dir * travelPx },
            initialContentExit = fadeOut(tween(DurationQuick, easing = EaseSmoothOut)) +
                slideOutHorizontally(tween(DurationQuick, easing = EaseSmoothOut)) { -dir * (travelPx / 2) },
            sizeTransform = null
        )
    }

    fun inlinePanelEnter(reduced: Boolean): EnterTransition {
        if (reduced) return EnterTransition.None
        return expandVertically(
            animationSpec = tween(DurationExpand, easing = EaseSmoothOut),
            expandFrom = Alignment.Top
        ) + fadeIn(tween(DurationSwap, easing = EaseSmoothOut))
    }

    fun inlinePanelExit(reduced: Boolean): ExitTransition {
        if (reduced) return ExitTransition.None
        return shrinkVertically(
            animationSpec = tween(DurationQuick, easing = EaseSmoothOut),
            shrinkTowards = Alignment.Top
        ) + fadeOut(tween(110, easing = EaseSmoothOut))
    }

    fun subtlePopEnter(reduced: Boolean): EnterTransition {
        if (reduced) return EnterTransition.None
        return fadeIn(tween(DurationSwap, easing = EaseSmoothOut)) +
            scaleIn(initialScale = 0.93f, animationSpec = tween(DurationSwap, easing = EaseSmoothOut))
    }

    fun subtlePopExit(reduced: Boolean): ExitTransition {
        if (reduced) return ExitTransition.None
        return fadeOut(tween(120, easing = EaseSmoothOut)) +
            scaleOut(targetScale = 0.95f, animationSpec = tween(120, easing = EaseSmoothOut))
    }
}

val LocalResonaReducedMotion = staticCompositionLocalOf { false }

fun readSystemReducedMotion(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
}

@Composable
fun rememberResonaReducedMotion(): Boolean = LocalResonaReducedMotion.current
