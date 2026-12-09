@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example.milkinsideabagofmilkphotoeditor.ui.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.milkinsideabagofmilkphotoeditor.ui.editor.EditorRoute
import com.example.milkinsideabagofmilkphotoeditor.ui.home.HomeRoute
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.LocalSharedTransitionScope
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.NavTransitions
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.ProvideNavAnimatedScope

/**
 * App navigation. Wrapped in a [SharedTransitionLayout] so screens can morph elements into each
 * other (gallery thumbnail -> editor preview) via `Modifier.sharedBoundsIfAvailable`.
 */
@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavHost(
                navController = navController,
                startDestination = Destination.Home,
                enterTransition = NavTransitions.enter,
                exitTransition = NavTransitions.exit,
                popEnterTransition = NavTransitions.popEnter,
                popExitTransition = NavTransitions.popExit,
                predictivePopEnterTransition = NavTransitions.predictivePopEnter,
                predictivePopExitTransition = NavTransitions.predictivePopExit,
            ) {
                composable<Destination.Home> {
                    ProvideNavAnimatedScope(this) {
                        HomeRoute(onOpenProject = { id, key ->
                            navController.navigate(Destination.Editor(id, key)) { launchSingleTop = true }
                        })
                    }
                }
                composable<Destination.Editor> { entry ->
                    val route = entry.toRoute<Destination.Editor>()
                    ProvideNavAnimatedScope(this) {
                        EditorRoute(
                            projectId = route.projectId,
                            thumbnailKey = route.thumbnailKey,
                            onBack = { navController.popIfResumed() },
                        )
                    }
                }
            }
        }
    }
}

/** Ignores repeated back taps while a transition is running. */
private fun NavHostController.popIfResumed() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) popBackStack()
}
