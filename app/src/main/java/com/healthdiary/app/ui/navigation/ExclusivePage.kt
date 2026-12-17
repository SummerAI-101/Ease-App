package com.healthdiary.app.ui.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.navigation.*
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState

/** Draw outgoing scenes only while their exit is in progress, never after a popped transition settles. */
internal fun NavGraphBuilder.exclusiveComposable(
    nav: NavController,
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    enterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    exitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    popEnterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = enterTransition,
    popExitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = exitTransition,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable(route, arguments, deepLinks, enterTransition, exitTransition, popEnterTransition, popExitTransition) { entry ->
        val current by nav.currentBackStackEntryAsState()
        val sceneTransition = transition
        // The Flow collector initially yields null even though NavController already
        // has a destination. Place that first frame immediately instead of a blank.
        val top = current ?: nav.currentBackStackEntry
        val visible = (if (top?.destination is FloatingWindow) nav.previousBackStackEntry else top)?.id == entry.id
        val scope = this
        Box(Modifier.fillMaxSize().clipToBounds()
            .then(if (visible) Modifier else Modifier.clearAndSetSemantics {})
            .drawWithContent {
                // Navigation owns both layers while entering/exiting. A route-only gate
                // hides the old page one frame before the new transition is placed.
                if ((sceneTransition.currentState != EnterExitState.PostExit ||
                    sceneTransition.targetState != EnterExitState.PostExit)) drawContent()
            }) { scope.content(entry) }
    }
}
