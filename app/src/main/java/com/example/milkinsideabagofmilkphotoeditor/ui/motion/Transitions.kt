@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example.milkinsideabagofmilkphotoeditor.ui.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry

/** Navigation transitions between screens. */
object NavTransitions {
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        fadeIn(MotionTokens.enter(MotionTokens.Duration.MEDIUM)) +
            scaleIn(MotionTokens.enter(MotionTokens.Duration.LONG), initialScale = 0.94f)
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        fadeOut(MotionTokens.exit(MotionTokens.Duration.SHORT))
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        fadeIn(MotionTokens.enter(MotionTokens.Duration.MEDIUM))
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        fadeOut(MotionTokens.exit(MotionTokens.Duration.SHORT)) +
            scaleOut(MotionTokens.exit(MotionTokens.Duration.MEDIUM), targetScale = 0.94f)
    }

    /** Back swipe from the screen edge: the finger scrubs this transition. */
    val predictivePopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> EnterTransition = {
        fadeIn(tween(MotionTokens.Duration.MEDIUM, easing = LinearEasing))
    }

    /**
     * Fade only. Navigation's default shrinks the screen, which looks detached from the photo
     * morphing back into its gallery tile on its own. Linear so the fade follows the finger.
     */
    val predictivePopExit: AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> ExitTransition = {
        fadeOut(tween(MotionTokens.Duration.MEDIUM, easing = LinearEasing))
    }
}

/** Keys of elements that morph between screens. */
object SharedKeys {
    fun projectImage(projectId: String) = "project-image-$projectId"
}

/** Provided by the nav host so any screen can opt into shared element transitions. */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun ProvideNavAnimatedScope(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimatedScope provides scope, content = content)
}

private val SmoothBounds = BoundsTransform { _, _ -> MotionTokens.smooth() }

/**
 * Morphs this element's bounds with the element that has the same [key] on the other screen.
 * No-op when there is no transition scope (previews, tests).
 */
@Composable
fun Modifier.sharedBoundsIfAvailable(key: Any): Modifier {
    val transitionScope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = LocalNavAnimatedScope.current ?: return this
    return with(transitionScope) {
        this@sharedBoundsIfAvailable.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animatedScope,
            boundsTransform = SmoothBounds,
        )
    }
}
