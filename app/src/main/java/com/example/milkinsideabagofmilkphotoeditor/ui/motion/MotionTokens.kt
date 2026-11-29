package com.example.milkinsideabagofmilkphotoeditor.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Single source of truth for motion. Every animation in the app takes its duration, easing or
 * spring from here, so the whole "feel" can be retuned in one place.
 */
object MotionTokens {

    object Duration {
        const val QUICK = 120
        const val SHORT = 200
        const val MEDIUM = 320
        const val LONG = 480
        const val EXTRA_LONG = 700

        /** Glitch/pixel transition in the preview when switching filter (0 = off). */
        const val FILTER_TRANSITION = 520
    }

    object Easings {
        val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
        val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
        val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    }

    /** Playful overshoot (selection, press release). */
    fun <T> bouncy(): SpringSpec<T> = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

    /** No overshoot, organic (layout, shared bounds). */
    fun <T> smooth(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

    /** Fast and tight (slider thumb, indicators). */
    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)

    fun <T> emphasized(durationMillis: Int = Duration.MEDIUM, delayMillis: Int = 0): TweenSpec<T> =
        tween(durationMillis, delayMillis, Easings.Emphasized)

    fun <T> enter(durationMillis: Int = Duration.MEDIUM, delayMillis: Int = 0): TweenSpec<T> =
        tween(durationMillis, delayMillis, Easings.EmphasizedDecelerate)

    fun <T> exit(durationMillis: Int = Duration.SHORT): TweenSpec<T> =
        tween(durationMillis, 0, Easings.EmphasizedAccelerate)
}
