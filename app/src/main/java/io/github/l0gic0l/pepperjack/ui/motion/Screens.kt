package io.github.l0gic0l.pepperjack.ui.motion

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import io.github.l0gic0l.pepperjack.ui.adaptive.LocalScreenSettled

/** The app's screens. A new one comes in from the side and leaves to it again, with the spring chosen in Settings. */
@Composable
fun Screens(nav: NavHostController, start: Any, build: NavGraphBuilder.() -> Unit) {
    val moves = decorativeMotion()
    val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val come = fadeIn(tween(220, 60))
    val go = fadeOut(tween(90))
    NavHost(
        nav, start,
        // A solid background, so that screens never show through each other on the way.
        Modifier.background(MaterialTheme.colorScheme.background),
        enterTransition = { if (moves) slideInHorizontally(slide) { it / 3 } + fadeIn(fade) else come },
        exitTransition = { if (moves) slideOutHorizontally(slide) { -it / 3 } + fadeOut(fade) else go },
        popEnterTransition = { if (moves) slideInHorizontally(slide) { -it / 3 } + fadeIn(fade) else come },
        popExitTransition = { if (moves) slideOutHorizontally(slide) { it / 3 } + fadeOut(fade) else go },
        builder = build,
    )
}

/** A screen that knows when it has come to rest, for layouts that follow the hinge. */
inline fun <reified T : Any> NavGraphBuilder.screen(noinline content: @Composable (NavBackStackEntry) -> Unit) = composable<T> { entry ->
    CompositionLocalProvider(LocalScreenSettled provides (transition.currentState == transition.targetState)) { content(entry) }
}
